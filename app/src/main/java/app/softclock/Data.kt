package app.softclock

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.icu.text.DateFormat
import android.icu.text.DecimalFormat
import android.icu.text.DecimalFormatSymbols
import android.icu.text.MeasureFormat
import android.icu.text.NumberFormat
import android.icu.text.RelativeDateTimeFormatter
import android.icu.util.Currency
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.icu.util.TimeZone
import android.icu.util.ULocale
import android.os.LocaleList
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

/** A coin that can be watched: its code, its name, and what Kraken calls its price in dollars. */
class Token(val code: String, val name: String, val pair: String) {
    /** Its symbol alone in a square picture. */
    fun picture(ctx: Context, size: Int, d: Float, color: Int): Bitmap =
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
            Soft.sign(Canvas(it), sign(ctx), code, size / 2f, size / 2f, d, color)
        }

    /** Its symbol, white; null if there is none. */
    fun sign(ctx: Context): Drawable? =
        ctx.resources
            .getIdentifier("coin_${code.lowercase(Locale.US)}", "drawable", ctx.packageName)
            .takeIf { it != 0 }
            ?.let { ctx.getDrawable(it)!!.mutate() }

    companion object {
        @Volatile private var list: List<Token>? = null

        /** The best known ones first, then all others by their codes. */
        fun all(ctx: Context): List<Token> =
            list
                ?: ctx.assets
                    .open("coins.txt")
                    .bufferedReader()
                    .useLines { rows ->
                        rows.map { it.split('|').let { (a, b, c) -> Token(a, b, c) } }.toList()
                    }
                    .also { list = it }

        fun of(ctx: Context, code: String?) =
            all(ctx).let { l -> l.firstOrNull { it.code == code } ?: l[0] }
    }
}

/**
 * How far back the line of a price goes: so many hours in so many steps, taken from candles of so
 * many hours, which are asked for again after `lasts` hours. `count` and `unit` name it.
 */
enum class Span(
    val hours: Int,
    val steps: Int,
    val candle: Int,
    val lasts: Int,
    val count: Int,
    val unit: MeasureUnit,
) {
    DAY(24, 24, 1, 0, 1, MeasureUnit.DAY),
    WEEK(168, 28, 1, 3, 7, MeasureUnit.DAY),
    MONTH(720, 30, 6, 6, 30, MeasureUnit.DAY),
    YEAR(8760, 52, 24, 12, 1, MeasureUnit.YEAR);

    companion object {
        fun of(name: String?) = entries.firstOrNull { it.name == name }
    }
}

/**
 * Everything the app remembers: the last answers, the place and the person's choices. With the
 * number of a widget, what that one shows.
 */
class Store(private val ctx: Context, val widget: Int = 0) {
    private val p = ctx.getSharedPreferences("store", Context.MODE_PRIVATE)
    /** The country of the phone decides this, not the language chosen in the app. */
    private val american by lazy {
        ctx.getSystemService(LocaleManager::class.java)
            ?.systemLocales
            ?.takeIf { it.size() > 0 }
            ?.get(0)
            ?.country == "US"
    }
    var pale
        get() = p.getBoolean("pale", false)
        set(v) = p.edit().putBoolean("pale", v).apply()

    var theme: Theme
        get() =
            p.getString("theme", null).let { id ->
                Theme.all.firstOrNull { it.id == id } ?: Theme.all[0]
            }
        set(v) = p.edit().putString("theme", v.id).apply()

    var clear
        get() = p.getInt("clear", 0)
        set(v) = p.edit().putInt("clear", v).apply()

    /** Does the weather move all over the widgets? */
    var alive
        get() = p.getBoolean("live", true)
        set(v) = p.edit().putBoolean("live", v).apply()

    var fahrenheit
        get() = p.getBoolean("f", american)
        set(v) = p.edit().putBoolean("f", v).apply()

    var place: Place?
        get() =
            read("place") {
                Place(
                    it.getDouble("lat"),
                    it.getDouble("lon"),
                    it.getString("name").takeIf { n -> n != "Рядом с вами" }.orEmpty(),
                    it.getLong("at"),
                    it.optString("lang", "ru"),
                )
            }
        set(v) =
            write(
                "place",
                v?.run {
                    JSONObject()
                        .put("lat", lat)
                        .put("lon", lon)
                        .put("name", name)
                        .put("at", at)
                        .put("lang", lang)
                },
            )

    /** Where the weather is from in the app, and in this widget alone; null: it follows the app. */
    var base: Spot
        get() = spot(p.getString("city", null)) ?: Spot.HERE
        set(v) {
            learn(v.city)
            p.edit().putString("city", v.id).apply()
        }

    var ownSpot: Spot?
        get() = spot(p.getString("city$widget", null))
        set(v) {
            learn(v?.city)
            p.edit().putString("city$widget", v?.id).apply()
        }

    val spot
        get() = (if (widget != 0) ownSpot else null) ?: base

    private fun spot(id: String?): Spot? =
        when (id) {
            null -> null
            Spot.HERE.id -> Spot.HERE
            else -> cities.firstOrNull { it.id == id }?.let(::Spot)
        }

    /** The cities that the person chose, the newest first. */
    var cities: List<City>
        get() =
            read("cities") { j ->
                    j.getJSONArray("list").let { a ->
                        List(a.length()) { City.of(a.getJSONObject(it)) }
                    }
                }
                .orEmpty()
        private set(v) = write("cities", JSONObject().put("list", JSONArray(v.map { it.json() })))

    /** A few stay on the list, and all that something shows. */
    private fun learn(c: City?) {
        if (c == null) return
        val used = p.all.filterKeys { it.startsWith("city") }.values
        cities =
            listOf(c) +
                cities.filter { it.id != c.id }.filterIndexed { i, o -> i < 7 || o.id in used }
    }

    /** The same city with its names in another language. */
    fun rename(c: City) {
        cities = cities.map { if (it.id == c.id) c else it }
    }

    /** The weather there. */
    fun sky(at: Spot): Weather? = air(name(at))

    private fun air(key: String): Weather? =
        read(key) {
            Weather.of(
                it.getJSONObject("raw"),
                it.getLong("at"),
                it.getString("name").takeIf { n -> n != "Рядом с вами" }.orEmpty(),
                it.optDouble("lat"),
                it.optDouble("lon"),
            )
        }

    fun keep(at: Spot, v: Weather?) =
        write(
            name(at),
            v?.run {
                JSONObject().put("raw", raw).put("at", this.at).put("name", name).apply {
                    if (!lat.isNaN()) put("lat", lat).put("lon", lon)
                }
            },
        )

    var weather: Weather?
        get() = sky(spot)
        set(v) = keep(spot, v)

    /**
     * What that place is called; empty if the phone does not know where it is, or how it is called.
     */
    val where: String
        get() = spot.city?.name ?: weather?.name.orEmpty()

    private fun name(at: Spot) = if (at.city == null) "weather" else "sky-${at.id}"

    /** The coin chosen in the app, and how far back its line goes. */
    var main: Token
        get() = Token.of(ctx, p.getString("token", null))
        set(v) = p.edit().putString("token", v.code).apply()

    var reach: Span
        get() = Span.of(p.getString("span", null)) ?: Span.DAY
        set(v) = p.edit().putString("span", v.name).apply()

    /** The same for this widget alone; null: it follows the app. */
    var own: Token?
        get() = p.getString("token$widget", null)?.let { Token.of(ctx, it) }
        set(v) = p.edit().putString("token$widget", v?.code).apply()

    var ownReach: Span?
        get() = Span.of(p.getString("span$widget", null))
        set(v) = p.edit().putString("span$widget", v?.name).apply()

    /** What a touch on a part of a widget opens, see Taps; null as long as nothing is chosen. */
    fun tap(z: Zone): String? = p.getString("tap-$z", null)

    fun tap(z: Zone, v: String?) = p.edit().putString("tap-$z", v).apply()

    val token
        get() = (if (widget != 0) own else null) ?: main

    val span
        get() = (if (widget != 0) ownReach else null) ?: reach

    var coin: Coin?
        get() = coin(token, span)
        set(v) = keep(token, v)

    /**
     * The price of a coin with its line over that time. As long as the older prices are not here
     * yet, it is the price alone.
     */
    fun coin(t: Token, k: Span = Span.DAY): Coin? {
        val day =
            read(name(t)) { j ->
                Coin(numbers(j, "hours"), j.getLong("at"), number(j, "low"), number(j, "high"))
            } ?: return null
        if (k == Span.DAY) return day
        val past = past(t, k) ?: return Coin(listOf(day.price), day.at)
        val id = name(t, k)
        lines[id]?.let { if (it.first === day && it.second === past) return it.third }
        return past.line(day, k).also { lines[id] = Triple(day, past, it) }
    }

    private val lines = HashMap<String, Triple<Coin, Past, Coin>>()

    fun keep(t: Token, v: Coin?) =
        write(
            name(t),
            v?.run {
                JSONObject()
                    .put("hours", JSONArray(line))
                    .put("at", at)
                    .put("low", low)
                    .put("high", high)
            },
        )

    fun past(t: Token, k: Span): Past? =
        read(name(t, k)) { j ->
            Past(
                j.getLong("from"),
                k.candle,
                numbers(j, "list"),
                j.getLong("at"),
                number(j, "low"),
                number(j, "high"),
            )
        }

    fun keep(t: Token, k: Span, v: Past?) =
        write(
            name(t, k),
            v?.run {
                JSONObject()
                    .put("from", from)
                    .put("list", JSONArray(list))
                    .put("at", at)
                    .put("low", low)
                    .put("high", high)
            },
        )

    /** The weather of cities that nothing shows any more goes after some hours. */
    fun tidy(shown: Set<Spot>, now: Long) {
        val keep = shown.map(::name)
        drop(
            p.all.keys.filter { k ->
                k.startsWith("sky-") && k !in keep && now - (air(k)?.at ?: 0) !in 0..10800000
            }
        )
    }

    private fun drop(keys: List<String>) {
        if (keys.isNotEmpty()) p.edit().apply { keys.forEach { remove(it) } }.apply()
    }

    /**
     * Older prices that nothing shows any more go as soon as they would have to be asked for again.
     */
    fun tidy(shown: Map<Token, Set<Span>>, now: Long) {
        val keep = shown.flatMap { (t, l) -> l.map { name(t, it) } }.toSet()
        drop(
            p.all.keys
                .filter { it.startsWith("past-") && it !in keep }
                .filter {
                    val (_, code, k) = it.split('-')
                    Span.of(k).let { s -> s == null || stale(Token.of(ctx, code), s, now) }
                }
        )
    }

    /** Must the older prices be asked for? */
    fun stale(t: Token, k: Span, now: Long) =
        k != Span.DAY && now - (past(t, k)?.at ?: 0) !in 0..k.lasts * 3600000L

    private fun name(t: Token) = if (t.code == "BTC") "coin" else "coin-${t.code}"

    private fun name(t: Token, k: Span) = "past-${t.code}-${k.name}"

    private fun number(j: JSONObject, key: String) = j.optDouble(key).takeIf { !it.isNaN() }

    private fun numbers(j: JSONObject, key: String) =
        j.getJSONArray(key).let { a -> List(a.length()) { a.getDouble(it) } }

    var asked
        get() = p.getLong("asked", 0)
        set(v) = p.edit().putLong("asked", v).apply()

    /** What each page of a widget shows now, so that only a page that changed is turned. */
    fun shown(id: Int): JSONObject = JSONObject(p.getString("w$id", "{}")!!)

    fun shown(id: Int, j: JSONObject) = p.edit().putString("w$id", j.toString()).apply()

    /** The widget is gone. */
    fun forget(id: Int) {
        p.edit()
            .remove("w$id")
            .remove("token$id")
            .remove("span$id")
            .remove("city$id")
            .remove("home$id")
            .remove("size$id")
            .apply()
        dropped -= id
    }

    /** The app whose home screen the widget is on; null: an older version did not note it. */
    fun home(id: Int): String? = p.getString("home$id", null)

    fun home(id: Int, pack: String) = p.edit().putString("home$id", pack).apply()

    /** The size in dp that the home screen told as it took the widget. */
    fun size(id: Int): Pair<Int, Int>? =
        p.getString("size$id", null)?.split('x')?.map { it.toInt() }?.let { (w, h) -> w to h }

    fun size(id: Int, w: Int, h: Int) = p.edit().putString("size$id", "${w}x$h").apply()

    /**
     * The phone may go on counting a widget that is nowhere to be seen. These the person took off
     * the list of the app.
     */
    var dropped: Set<Int>
        get() = p.getStringSet("dropped", null).orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
        set(v) {
            if (v != dropped) p.edit().putStringSet("dropped", v.map { "$it" }.toSet()).apply()
        }

    val mood
        get() = theme.let { if (pale) it.light else it.dark }

    /** The number of this version of the app. */
    val version: Long
        get() =
            made
                ?: ctx.packageManager.getPackageInfo(ctx.packageName, 0).longVersionCode.also {
                    made = it
                }

    private companion object {
        @Volatile var made: Long? = null
    }

    /** What was read last, so that the same text is not taken apart again and again. */
    private val seen = HashMap<String, Pair<String, Any?>>()

    @Suppress("UNCHECKED_CAST")
    private fun <T> read(key: String, make: (JSONObject) -> T): T? {
        val text = p.getString(key, null) ?: return null
        seen[key]?.let { if (it.first == text) return it.second as T? }
        return runCatching { make(JSONObject(text)) }.getOrNull().also { seen[key] = text to it }
    }

    private fun write(key: String, j: JSONObject?) = p.edit().putString(key, j?.toString()).apply()
}

/**
 * A place with its name in the language `lang`; the name is empty if the phone does not know it.
 */
class Place(val lat: Double, val lon: Double, val name: String, val at: Long, val lang: String)

class Day(
    val start: Long,
    val code: Int,
    val high: Double,
    val low: Double,
    val rise: Long,
    val set: Long,
)

class Weather(
    val raw: JSONObject,
    val at: Long,
    val name: String,
    val lat: Double,
    val lon: Double,
    val temp: Double,
    val code: Int,
    val hours: List<Triple<Long, Double, Int>>,
    val days: List<Day>,
    val zone: String,
) {
    /** Between two loads the forecast for the hour that has begun stands for "now". */
    private fun hour(now: Long) =
        if (now - at < 2400000) null
        else hours.lastOrNull { it.first <= now }?.takeIf { now - it.first < 3600000 }

    fun temp(now: Long) = hour(now)?.second ?: temp

    fun code(now: Long) = hour(now)?.third ?: code

    fun light(now: Long) = days.any { now >= it.rise && now < it.set }

    fun day(now: Long) = days.lastOrNull { it.start <= now }

    /** The hour that runs now and those after it. */
    fun next(now: Long, n: Int) = hours.filter { it.first > now - 3600000 }.take(n)

    companion object {
        fun of(
            j: JSONObject,
            at: Long,
            name: String,
            lat: Double = Double.NaN,
            lon: Double = Double.NaN,
        ): Weather {
            val c = j.getJSONObject("current")
            val h = j.getJSONObject("hourly")
            val d = j.getJSONObject("daily")
            fun JSONObject.l(k: String, i: Int) = getJSONArray(k).getLong(i) * 1000
            fun JSONObject.n(k: String, i: Int) = getJSONArray(k).optDouble(i, 0.0)
            return Weather(
                j,
                at,
                name,
                lat,
                lon,
                c.getDouble("temperature_2m"),
                c.getInt("weather_code"),
                List(h.getJSONArray("time").length()) {
                    Triple(
                        h.l("time", it),
                        h.n("temperature_2m", it),
                        h.n("weather_code", it).toInt(),
                    )
                },
                List(d.getJSONArray("time").length()) {
                    Day(
                        d.l("time", it),
                        d.n("weather_code", it).toInt(),
                        d.n("temperature_2m_max", it),
                        d.n("temperature_2m_min", it),
                        d.l("sunrise", it),
                        d.l("sunset", it),
                    )
                },
                j.getString("timezone"),
            )
        }
    }
}

/** The price of a coin over some time in equal steps; the last one is now. */
class Coin(val line: List<Double>, val at: Long, low: Double? = null, high: Double? = null) {
    val price
        get() = line.last()

    /** By how many percent it changed; null if only the price is known. */
    val move: Double?
        get() = if (line.size > 1) (price / line.first() - 1) * 100 else null

    /** The lowest and the highest price of all that time, also between the steps. */
    val low = min(low ?: line.min(), line.min())
    val high = max(high ?: line.max(), line.max())
}

/**
 * Older prices of a coin, `step` hours apart, with the lowest and the highest of that time. The
 * first one held at `from`, in seconds.
 */
class Past(
    val from: Long,
    private val step: Int,
    val list: List<Double>,
    val at: Long,
    low: Double? = null,
    high: Double? = null,
) {
    val low = low ?: list.min()
    val high = high ?: list.max()

    private fun price(t: Long) =
        list[((t - from) / (step * 3600.0)).roundToInt().coerceIn(list.indices)]

    /** The line of that time with the newest price at its end. A young coin has a shorter one. */
    fun line(day: Coin, k: Span): Coin {
        val end = day.at / 1000
        val start = max(end - k.hours * 3600L, from)
        val n = min(k.steps.toLong(), (end - start) / (step * 3600)).toInt()
        if (n < 1) return day
        return Coin(
            List(n) { price(start + (end - start) * it / n) } + day.price,
            day.at,
            min(low, day.low),
            max(high, day.high),
        )
    }
}

/**
 * The language of the words on the screen: the one chosen in the app, or that of the phone if the
 * app speaks it.
 */
val Context.tongue: Locale
    get() {
        val own = Locale.forLanguageTag(getString(R.string.tag))
        return resources.configuration.locales[0].takeIf { it.language == own.language } ?: own
    }

private fun Context.locales(l: LocaleList?) =
    if (l == null || l.isEmpty || l[0] == resources.configuration.locales[0]) this
    else createConfigurationContext(Configuration(resources.configuration).apply { setLocales(l) })

/**
 * The same context in the language chosen in the app. The phone gives that language to the screens
 * of the app, but not always to its work in the background.
 */
val Context.spoken: Context
    get() =
        getSystemService(LocaleManager::class.java).let { m ->
            locales(m?.applicationLocales?.takeIf { !it.isEmpty } ?: m?.systemLocales)
        }
/**
 * And in the language of the phone. By that one the phone counts the hours to 12 or to 24 if the
 * person did not choose: the widget does as the status bar does.
 */
val Context.phone: Context
    get() = locales(getSystemService(LocaleManager::class.java)?.systemLocales)

/** The words, numbers and dates of that language. The digits are 0 to 9 in all of them. */
class Say(private val ctx: Context) {
    private val loc: Locale =
        Locale.forLanguageTag(ctx.tongue.toLanguageTag().substringBefore("-u-") + "-u-nu-latn")
    private val signs = DecimalFormatSymbols.getInstance(loc)
    /**
     * Dollars as this language writes them, but always with the bare sign: "US$" would only take
     * room.
     */
    private val money by lazy {
        val usd = Currency.getInstance("USD")
        (NumberFormat.getCurrencyInstance(loc) as DecimalFormat).apply {
            currency = usd
            roundingMode = java.math.BigDecimal.ROUND_HALF_UP
            decimalFormatSymbols =
                decimalFormatSymbols.apply {
                    currency = usd
                    currencySymbol = "$"
                }
        }
    }

    operator fun get(id: Int): String = ctx.getString(id)

    /** The language in two letters. */
    val code
        get() = ctx.getString(R.string.tag).take(2).uppercase(Locale.US)

    fun temp(c: Double, f: Boolean) =
        (if (f) c * 1.8 + 32 else c).roundToInt().toString().replace('-', '−') + "°"

    /**
     * How many digits a price needs after the point: none from a thousand on, two for dollars, more
     * for parts of a cent.
     */
    fun places(v: Double): Int {
        if (v >= 999.995) return 0
        if (v >= 0.99995 || v <= 0) return 2
        val e = floor(log10(v)).toInt()
        return (if (e >= -2) 3 else 2) - e
    }

    /** The bare digits of a price, with a point where it belongs. */
    fun figure(v: Double): String = String.format(Locale.US, "%.${places(v)}f", v)

    /** The sign between dollars and cents. */
    val point
        get() = signs.monetaryDecimalSeparator.toString()

    /** With no marks of direction and with spaces that do not break. */
    fun price(v: Double, places: Int = places(v)): String =
        money
            .apply {
                maximumFractionDigits = places
                minimumFractionDigits = places
            }
            .format(v)
            .filterNot { it in "\u200E\u200F\u061C" }
            .replace(' ', '\u00A0')
            .replace('\u202F', '\u00A0')

    /** Does the sign stand before the number? */
    val dollarFirst
        get() = price(1.0)[0] == '$'

    /** The name of a time: "30 days", or as short as this language can say it. */
    fun span(k: Span, short: Boolean = false): String =
        MeasureFormat.getInstance(
                ULocale.forLocale(loc),
                if (short) MeasureFormat.FormatWidth.NARROW else MeasureFormat.FormatWidth.WIDE,
            )
            .format(Measure(k.count, k.unit))
            .replace(' ', '\u00A0')
            .replace('\u202F', '\u00A0')
            .let { if (short) it.trimEnd('.') else it }

    /** From a thousand percent on, whole ones are enough. */
    fun move(v: Double) =
        (if (v < 0) "−" else "+") +
            String.format(Locale.US, if (abs(v) < 999.95) "%.1f" else "%.0f", abs(v))
                .replace('.', signs.decimalSeparator) +
            "%"

    private fun form(skeleton: String, t: Long, z: String? = null): String =
        DateFormat.getInstanceForSkeleton(skeleton, loc)
            .apply { if (z != null) timeZone = TimeZone.getTimeZone(z) }
            .format(Date(t))
            .replace('\u202F', '\u00A0')
            .let { s ->
                // "25 дек." reads better without its last dot; "ธ.ค." and "25. 12." need theirs.
                val last = s.substringAfterLast(' ').substringAfterLast('\u00A0')
                if (
                    last.endsWith('.') &&
                        last.count { it == '.' } == 1 &&
                        last.any { it.isLetter() }
                )
                    s.dropLast(1)
                else s
            }

    fun date(now: Long) = form("EEEdMMM", now)

    fun day(t: Long, z: String? = null) = form("ccc", t, z)

    fun month(t: Long) = form("LLL", t)

    fun number(t: Long) =
        Calendar.getInstance().apply { timeInMillis = t }[Calendar.DAY_OF_MONTH].toString()

    private val phone by lazy { ctx.phone }
    private val whole
        get() = android.text.format.DateFormat.is24HourFormat(phone)

    /** A full hour of the forecast: 15 or 3 PM. */
    fun hour(t: Long, z: String): String =
        if (whole)
            Calendar.getInstance(java.util.TimeZone.getTimeZone(z))
                .apply { timeInMillis = t }[Calendar.HOUR_OF_DAY]
                .toString()
        else form("ha", t, z)

    /** Four places: hours and minutes. On the 12-hour clock a missing first digit is a space. */
    fun digits(now: Long): String {
        val c = Calendar.getInstance().apply { timeInMillis = now }
        val h = if (whole) c[Calendar.HOUR_OF_DAY] else (c[Calendar.HOUR_OF_DAY] + 11) % 12 + 1
        return (if (whole) "%02d" else "%2d").format(Locale.US, h) +
            "%02d".format(Locale.US, c[Calendar.MINUTE])
    }

    /** AM or PM; nothing on the 24-hour clock. */
    fun half(now: Long) = if (whole) "" else java.text.SimpleDateFormat("a", loc).format(Date(now))

    fun clock(now: Long) = digits(now).let { "${it.take(2).trim()}:${it.drop(2)}" }

    fun words(code: Int) =
        get(
            when (code) {
                0 -> R.string.w0
                1 -> R.string.w1
                2 -> R.string.w2
                3 -> R.string.w3
                45,
                48 -> R.string.w4
                in 51..57 -> R.string.w5
                in 61..67 -> R.string.w6
                in 71..77,
                85,
                86 -> R.string.w7
                in 80..82 -> R.string.w8
                in 95..99 -> R.string.w9
                else -> R.string.w2
            }
        )

    /** "2 h ago" once a number is an hour old. */
    fun age(at: Long, now: Long): String? {
        val m = (now - at) / 60000
        if (m < 60) return null
        val f =
            RelativeDateTimeFormatter.getInstance(
                ULocale.forLocale(loc),
                null,
                RelativeDateTimeFormatter.Style.SHORT,
                android.icu.text.DisplayContext.CAPITALIZATION_NONE,
            )
        return if (m < 1440)
            f.format(
                (m / 60).toDouble(),
                RelativeDateTimeFormatter.Direction.LAST,
                RelativeDateTimeFormatter.RelativeUnit.HOURS,
            )
        else
            f.format(
                (m / 1440).toDouble(),
                RelativeDateTimeFormatter.Direction.LAST,
                RelativeDateTimeFormatter.RelativeUnit.DAYS,
            )
    }
}
