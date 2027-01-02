package app.softclock

import android.Manifest.permission.*
import android.app.job.*
import android.content.*
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.*
import android.os.CancellationSignal
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.*
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import org.json.JSONArray
import org.json.JSONObject

/**
 * What was paid for a coin in some hours: when they end, the lowest and the highest price, and the
 * last one.
 */
class Candle(val end: Long, val low: Double, val high: Double, val last: Double)

/**
 * Finds where the phone is, and loads the weather there and in the chosen cities, and the prices of
 * the coins. Runs off the main thread.
 */
object Feed {
    fun may(ctx: Context) = ctx.checkSelfPermission(ACCESS_COARSE_LOCATION) == PERMISSION_GRANTED

    fun mayAlways(ctx: Context) =
        may(ctx) && ctx.checkSelfPermission(ACCESS_BACKGROUND_LOCATION) == PERMISSION_GRANTED

    /**
     * True if all came. The cities and the coins do not wait until the phone has found out where it
     * is; `soon` is called as soon as they are here.
     */
    fun load(ctx: Context, soon: () -> Unit = {}): Boolean {
        val far = towns(ctx)
        val money = coins(ctx)
        if (Spot.HERE !in Widgets.spots(ctx)) return far && money
        soon()
        return here(ctx) && far && money
    }

    /** The weather where the phone is. */
    @Synchronized
    private fun here(ctx: Context): Boolean {
        val s = Store(ctx)
        return runCatching {
                place(ctx, s)?.let { p ->
                    val w = s.sky(Spot.HERE)
                    if (!still(w, p.lat, p.lon)) s.keep(Spot.HERE, weather(p.lat, p.lon, p.name))
                    else if (w!!.name != p.name)
                        s.keep(Spot.HERE, Weather.of(w.raw, w.at, p.name, p.lat, p.lon))
                } != null
            }
            .getOrDefault(false)
    }

    private val away = Any()

    /** The weather of all cities that the app and the widgets show. */
    fun towns(ctx: Context): Boolean =
        synchronized(away) {
            val s = Store(ctx)
            val all = Widgets.spots(ctx)
            s.tidy(all, System.currentTimeMillis())
            all.mapNotNull { it.city }
                .map { c ->
                    runCatching {
                            if (!still(s.sky(Spot(c)), c.lat, c.lon))
                                s.keep(Spot(c), weather(c.lat, c.lon, ""))
                            // The app speaks another language now: so do the names of the cities.
                            val tag = ctx.spoken.getString(R.string.tag)
                            if (c.lang != tag)
                                (Cities.known(ctx.spoken).firstOrNull { it.id == c.id }
                                        ?: City.of(
                                            JSONObject(
                                                get(
                                                    "$ATLAS/get?id=${c.id}&language=${Cities.code(tag)}&format=json"
                                                )
                                            ),
                                            tag,
                                        ))
                                    .let { s.rename(it) }
                        }
                        .isSuccess
                }
                .all { it }
        }

    private const val ATLAS = "https://geocoding-api.open-meteo.com/v1"

    /**
     * Cities all over the world with that name, those that fit best first. The language of the app
     * is asked first; if it does not know the name, those of the phone and those that are written
     * in such letters.
     */
    fun cities(ctx: Context, name: String): List<City> {
        val forms = Cities.forms(name)
        for (tag in Cities.tongues(ctx, name)) {
            // The capitals of a country or a region first.
            var all = forms.flatMap { cities(it, tag) }
            if (forms.size > 1)
                all = all.sortedBy { !Regex("PPL[AC]").matches(it.optString("feature_code")) }
            if (all.isNotEmpty())
                return all.map { City.of(it, tag) }
                    .distinctBy { Triple(it.name, it.region, it.land) }
        }
        return emptyList()
    }

    private fun cities(name: String, tag: String): List<JSONObject> {
        val a =
            JSONObject(
                    get(
                        "$ATLAS/search?name=${URLEncoder.encode(name, "UTF-8")}&count=30&language=${Cities.code(tag)}&format=json"
                    )
                )
                .optJSONArray("results") ?: return emptyList()
        // PPL: where people live. The answer also has airports, islands and mountains of that name.
        val all = List(a.length()) { a.getJSONObject(it) }
        return all.filter { it.optString("feature_code").startsWith("PPL") }.ifEmpty { all }
    }

    private val till = Any()

    /**
     * The prices of all coins that the app and the widgets show; one that fails does not hold up
     * the others.
     */
    fun coins(ctx: Context): Boolean =
        synchronized(till) {
            val s = Store(ctx)
            val all = Widgets.watched(ctx)
            s.tidy(all, System.currentTimeMillis())
            all.map { (t, spans) -> runCatching { coin(s, t, spans) }.isSuccess }.all { it }
        }

    /**
     * The other times of the coin in the app, so that the switch there shows each of them at once.
     */
    fun ahead(ctx: Context) {
        synchronized(till) {
            val s = Store(ctx)
            runCatching { coin(s, s.main, Span.entries.toSet()) }
        }
    }

    /**
     * The answer by the hour brings the price, the day and the week. The older prices of a month
     * and of a year are asked for only now and then: the newest one always comes from the hours.
     */
    private fun coin(s: Store, t: Token, spans: Set<Span>) {
        val now = System.currentTimeMillis()
        val old = spans.filter { s.stale(t, it, now) }
        if (now - (s.coin(t)?.at ?: 0) !in 0..15000 || Span.WEEK in old) {
            val c = candles(t, Span.DAY)
            s.keep(t, day(c, now))
            if (Span.WEEK in spans) s.keep(t, Span.WEEK, past(c, Span.WEEK, now))
        }
        for (k in old) if (k != Span.WEEK) s.keep(t, k, past(candles(t, k), k, now))
    }

    /** The weather of the last 10 minutes at the same place still holds: no need to ask again. */
    private fun still(w: Weather?, lat: Double, lon: Double) =
        w != null && w.lat == lat && w.lon == lon && System.currentTimeMillis() - w.at < 600000

    private fun place(ctx: Context, s: Store): Place? {
        val old = s.place
        val now = System.currentTimeMillis()
        val lang = ctx.spoken.tongue.language
        if (!may(ctx)) return old
        val m = ctx.getSystemService(LocationManager::class.java)
        val by =
            listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER).firstOrNull {
                runCatching { m.isProviderEnabled(it) }.getOrDefault(false)
            } ?: return old
        val fix =
            try {
                val last = m.getLastKnownLocation(by)
                if (last != null && now - last.time < 600000) last
                else {
                    val wait = CompletableFuture<Location?>()
                    val stop = CancellationSignal()
                    m.getCurrentLocation(
                        by,
                        LocationRequest.Builder(0)
                            .setQuality(LocationRequest.QUALITY_LOW_POWER)
                            .build(),
                        stop,
                        Runnable::run,
                    ) {
                        wait.complete(it)
                    }
                    runCatching { wait.get(20, TimeUnit.SECONDS) }
                        .getOrNull()
                        .also { stop.cancel() } ?: last
                }
            } catch (e: SecurityException) {
                null
            } ?: return old
        // Two decimals, about 1 km: enough for the weather, and no exact address leaves the phone.
        val lat = Math.round(fix.latitude * 100) / 100.0
        val lon = Math.round(fix.longitude * 100) / 100.0
        // The same place keeps its name until the language changes.
        val same = old != null && old.lat == lat && old.lon == lon && old.name.isNotEmpty()
        if (same && old!!.lang == lang) return old
        val name = name(ctx, lat, lon)
        // With no answer the name in the former language is better than none.
        return if (name == null && same) old
        else Place(lat, lon, name.orEmpty(), now, lang).also { s.place = it }
    }

    private fun name(ctx: Context, lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        val wait = CompletableFuture<String?>()
        Geocoder(ctx, ctx.spoken.tongue)
            .getFromLocation(
                lat,
                lon,
                1,
                object : Geocoder.GeocodeListener {
                    override fun onGeocode(a: MutableList<Address>) {
                        wait.complete(
                            a.firstOrNull()?.run { locality ?: subAdminArea ?: adminArea }
                        )
                    }

                    override fun onError(e: String?) {
                        wait.complete(null)
                    }
                },
            )
        return runCatching { wait.get(8, TimeUnit.SECONDS) }.getOrNull()
    }

    fun weather(lat: Double, lon: Double, name: String) =
        Weather.of(
            JSONObject(
                get(
                    "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&hourly=temperature_2m,weather_code&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset&forecast_days=7&timezone=auto&timeformat=unixtime"
                )
            ),
            System.currentTimeMillis(),
            name,
            lat,
            lon,
        )

    /**
     * The candles of a coin, the oldest first. The answers hold 720 of them: by the hour they reach
     * back for a month.
     */
    fun candles(t: Token, k: Span): List<Candle> {
        val size = if (k == Span.YEAR) 24 else 1
        val r =
            JSONObject(
                    get("https://api.kraken.com/0/public/OHLC?pair=${t.pair}&interval=${size * 60}")
                )
                .getJSONObject("result")
        return read(
            r.getJSONArray(r.keys().asSequence().first { it != "last" }),
            size,
            System.currentTimeMillis(),
        )!!
    }

    /**
     * Reads candles of `size` hours: when it began, the first price, the highest, the lowest and
     * the last one. Null if there are none, or nothing was traded in the two days before `now`.
     */
    fun read(a: JSONArray, size: Int, now: Long? = null) =
        List(a.length()) { i ->
                a.getJSONArray(i).let {
                    Candle(
                        it.getLong(0) + size * 3600,
                        it.getDouble(3),
                        it.getDouble(2),
                        it.getDouble(4),
                    )
                }
            }
            .sortedBy { it.end }
            .takeIf { it.isNotEmpty() && (now == null || it.last().end > now / 1000 - 172800) }

    /**
     * Coins that are rarely traded have hours without a trade: the price before them still holds.
     */
    private fun at(c: List<Candle>, t: Long) = (c.lastOrNull { it.end <= t } ?: c.first()).last

    /**
     * The price at each of the last 24 full hours and now: the candle that runs closes with the
     * newest price.
     */
    fun day(c: List<Candle>, now: Long): Coin {
        val last = maxOf(now / 3600000 * 3600 + 3600, c.last().end)
        val from = last - 24 * 3600
        val own = c.filter { it.end > from }
        return Coin(
            List(25) { at(c, from + it * 3600) },
            now,
            own.minOfOrNull { it.low },
            own.maxOfOrNull { it.high },
        )
    }

    /**
     * The older prices for a line of that time, without the candle that still runs; null if the
     * coin is too young for them.
     */
    fun past(c: List<Candle>, k: Span, now: Long): Past? {
        val step = k.candle * 3600L
        val end = (c.last().end - 1) / step * step
        val n = minOf(k.hours / k.candle + 1L, (end - c[0].end) / step + 1).toInt()
        if (end < c[0].end) return null
        val from = end - (n - 1) * step
        val own = c.filter { it.end > now / 1000 - k.hours * 3600L }
        return Past(
            from,
            k.candle,
            List(n) { at(c, from + it * step) },
            now,
            own.minOfOrNull { it.low },
            own.maxOfOrNull { it.high },
        )
    }

    /** Asks the network. The tests give their own answers here. */
    @Volatile var ask: (String) -> String = ::web
    /** The last question did not get through: the phone has no connection. */
    @Volatile
    var cut = false
        private set

    private fun get(url: String) =
        try {
            ask(url).also { cut = false }
        } catch (e: java.io.IOException) {
            cut = true
            throw e
        }

    private fun web(url: String): String =
        (URL(url).openConnection() as HttpURLConnection).run {
            connectTimeout = 12000
            readTimeout = 12000
            setRequestProperty("User-Agent", "SoftClock/1.3.1 (Android)")
            try {
                if (responseCode != 200) error("HTTP $responseCode")
                inputStream.bufferedReader().readText()
            } finally {
                disconnect()
            }
        }
}

/**
 * Every 15 minutes in the background, and sooner when the phone is in use and the numbers are old.
 */
class FeedJob : JobService() {
    override fun onStartJob(p: JobParameters): Boolean {
        thread {
            Widgets.beat(this) // Should the chain of the minutes be broken, it goes on from here.
            Feed.load(this) { Widgets.fresh(this) }
            Widgets.fresh(this)
            jobFinished(p, false)
        }
        return true
    }

    override fun onStopJob(p: JobParameters) = true

    companion object {
        private const val STEADY = 1
        private const val NOW = 2

        private fun job(ctx: Context, id: Int) =
            JobInfo.Builder(id, ComponentName(ctx, FeedJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)

        fun steady(ctx: Context) {
            val s = ctx.getSystemService(JobScheduler::class.java)
            if (s.getPendingJob(STEADY) == null)
                s.schedule(job(ctx, STEADY).setPeriodic(900000).setPersisted(true).build())
        }

        /** Soon; not more often than every two minutes unless the person just chose something. */
        fun now(ctx: Context, chosen: Boolean = false) {
            val s = Store(ctx)
            if (!chosen && System.currentTimeMillis() - s.asked < 120000) return
            s.asked = System.currentTimeMillis()
            ctx.getSystemService(JobScheduler::class.java)
                .schedule(job(ctx, NOW).setOverrideDeadline(1000).build())
        }

        fun stop(ctx: Context) = ctx.getSystemService(JobScheduler::class.java).cancelAll()
    }
}
