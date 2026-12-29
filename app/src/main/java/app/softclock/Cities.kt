package app.softclock

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.icu.text.DisplayContext
import android.icu.text.LocaleDisplayNames
import android.icu.text.TimeZoneNames
import android.icu.util.ULocale
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.View
import java.util.concurrent.Executors
import kotlin.concurrent.thread
import org.json.JSONObject

/**
 * A city as GeoNames knows it. Its name and that of its region are in the language `lang`; `land`
 * is the code of its country.
 */
class City(
    val id: String,
    val name: String,
    val region: String,
    val land: String,
    val lat: Double,
    val lon: Double,
    val lang: String,
) {
    fun json(): JSONObject =
        JSONObject()
            .put("id", id)
            .put("name", name)
            .put("admin1", region)
            .put("country_code", land)
            .put("latitude", lat)
            .put("longitude", lon)
            .put("lang", lang)

    override fun equals(other: Any?) = other is City && other.id == id

    override fun hashCode() = id.hashCode()

    /** Reads it from an answer of the search, or as it was kept. */
    companion object {
        fun of(j: JSONObject, lang: String = j.getString("lang")) =
            City(
                j.getString("id"),
                j.getString("name"),
                j.optString("admin1"),
                j.optString("country_code"),
                j.getDouble("latitude"),
                j.getDouble("longitude"),
                lang,
            )
    }
}

/** Where the weather is from: a city, or with none the place where the phone is. */
data class Spot(val city: City?) {
    val id
        get() = city?.id ?: "here"

    companion object {
        val HERE = Spot(null)
    }
}

object Cities {
    @Volatile private var list: Pair<String, List<City>>? = null

    /**
     * Some of the best known cities. The phone itself has their names in every language. The list
     * is made by towns.py.
     */
    fun known(ctx: Context): List<City> {
        val tag = ctx.getString(R.string.tag)
        list?.let { if (it.first == tag) return it.second }
        val names = TimeZoneNames.getInstance(ULocale.forLanguageTag(tag))
        return ctx.assets
            .open("cities.txt")
            .bufferedReader()
            .useLines { rows ->
                rows
                    .map {
                        it.split('|').let { (id, land, lat, lon, zone) ->
                            City(
                                id,
                                names.getExemplarLocationName(zone)
                                    ?: zone.substringAfterLast('/').replace('_', ' '),
                                "",
                                land,
                                lat.toDouble(),
                                lon.toDouble(),
                                tag,
                            )
                        }
                    }
                    .toList()
            }
            .also { list = tag to it }
    }

    /** The country of a city, as people say it: "USA", but not "UK". */
    fun land(ctx: Context, code: String): String =
        if (code.isEmpty()) ""
        else
            LocaleDisplayNames.getInstance(
                    ULocale.forLocale(ctx.tongue),
                    DisplayContext.CAPITALIZATION_FOR_UI_LIST_OR_MENU,
                    if (code == "GB") DisplayContext.LENGTH_FULL else DisplayContext.LENGTH_SHORT,
                )
                .regionDisplayName(code)
                .orEmpty()

    /** Where in the world: the region and the country. */
    fun around(ctx: Context, c: City): String =
        listOf(c.region, land(ctx, c.land))
            .filter { it.isNotEmpty() && !it.contains(c.name, true) }
            .distinct()
            .joinToString(", ")
            .ifEmpty { c.name }

    /** What the search calls a language of the app. */
    fun code(tag: String) =
        when (tag) {
            "nb" -> "no"
            "zh-CN" -> "zh"
            else -> tag
        }

    /**
     * The languages to look for that name in: that of the app, those of the phone, and those that
     * are written in such letters.
     */
    fun tongues(ctx: Context, name: String): List<String> {
        val own = ctx.resources.getStringArray(R.array.tongues).map { it.substringBefore('|') }
        val phone = ctx.getSystemService(LocaleManager::class.java)?.systemLocales
        val spoken =
            List(phone?.size() ?: 0) { phone!![it] }
                .mapNotNull { l ->
                    own.firstOrNull { it == l.toLanguageTag() }
                        ?: own.firstOrNull { it.substringBefore('-') == l.language }
                }
        val letters =
            name
                .codePoints()
                .toArray()
                .filter { Character.isLetter(it) }
                .map { Character.UnicodeScript.of(it) }
                .toSet()
                .flatMap {
                    when (it) {
                        Character.UnicodeScript.CYRILLIC -> listOf("ru", "uk", "bg", "sr")
                        Character.UnicodeScript.GREEK -> listOf("el")
                        Character.UnicodeScript.HEBREW -> listOf("he")
                        Character.UnicodeScript.ARABIC -> listOf("ar")
                        Character.UnicodeScript.DEVANAGARI -> listOf("hi")
                        Character.UnicodeScript.THAI -> listOf("th")
                        Character.UnicodeScript.HANGUL -> listOf("ko")
                        Character.UnicodeScript.HAN -> listOf("zh-CN", "zh-TW", "ja")
                        Character.UnicodeScript.HIRAGANA,
                        Character.UnicodeScript.KATAKANA -> listOf("ja")
                        else -> listOf("en")
                    }
                }
        return (listOf(ctx.getString(R.string.tag)) + spoken + letters).distinct()
    }

    /**
     * A name of two letters is only found if it is the whole name. Large cities of Japan, China and
     * Korea have one more word there: "city".
     */
    fun forms(name: String): List<String> {
        val q = name.trim()
        return listOf(q) +
            if (q.length != 2) emptyList()
            else
                when (Character.UnicodeScript.of(q.codePointAt(0))) {
                    Character.UnicodeScript.HAN -> listOf("$q\u5E02")
                    Character.UnicodeScript.HANGUL -> listOf("$q\uC2DC", "$q\uAD11\uC5ED\uC2DC")
                    else -> emptyList()
                }
    }

    private val latin by lazy {
        android.icu.text.Transliterator.getInstance("Any-Latin; Latin-ASCII; Lower")
    }
    /**
     * Without their marks these would read like other letters, and Shanghai would begin like Saint
     * Petersburg.
     */
    private val marked = mapOf('ш' to "sh", 'щ' to "shch", 'ж' to "zh", 'ч' to "ch")

    private fun plain(s: String): String =
        latin.transliterate(buildString { for (x in s) append(marked[x] ?: x) })

    /**
     * Does the name of the city, or a word of it, begin like that? Also if it is typed in other
     * letters.
     */
    fun fits(c: City, q: String): Boolean {
        val a = q.trim().lowercase()
        val name = c.name.lowercase()
        return begins(name, a) || begins(plain(name), plain(a))
    }

    private fun begins(name: String, q: String) =
        q.isNotEmpty() && " ${name.replace('-', ' ')}".contains(" ${q.replace('-', ' ')}")
}

/** Asks the person whether the phone may tell this app where it is. */
object Here {
    fun ask(a: Activity) {
        if (!Feed.may(a)) a.requestPermissions(arrayOf(ACCESS_COARSE_LOCATION), 1)
    }

    /**
     * The answer. After two refusals the phone does not ask any more: then only its settings help.
     */
    fun answered(a: Activity, code: Int) {
        if (
            code == 1 &&
                !Feed.may(a) &&
                !a.shouldShowRequestPermissionRationale(ACCESS_COARSE_LOCATION)
        )
            a.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${a.packageName}"),
                )
            )
    }
}

/**
 * A line about a place: the sign of the phone's own place, or a city with the code of its country.
 */
class CityRow(ctx: Context, m: Mood, disc: Bitmap) : ListRow(ctx, m, disc) {
    private var code = ""
    private val arrow = ctx.getDrawable(R.drawable.here)!!.mutate()

    fun show(at: Spot, a: String, b: String, end: Int) {
        code = at.city?.land.orEmpty()
        arrows = at.city == null
        show(a, b.ifEmpty { a }, end)
    }

    private var arrows = true

    override fun sign(c: Canvas, x: Float, y: Float) {
        val color = if (end == TICK) m.mark else m.ink
        if (arrows) Soft.sign(c, arrow, "", x, y, 21 * u, color)
        else {
            val p = Soft.text(13.5f * u, color, Soft.bold).apply { textAlign = Paint.Align.CENTER }
            c.drawText(code, x, y - (p.ascent() + p.descent()) / 2, p)
        }
    }
}

/**
 * The place whose weather is shown: where the phone is, or a city of the world. For a single widget
 * the first line gives the choice back to the app.
 */
class CitySheet(ctx: Context, m: Mood, private val s: Store, private val pick: (Spot?) -> Unit) :
    ListSheet<CitySheet.Line>(
        ctx,
        m,
        ctx.getString(R.string.city),
        ctx.getString(R.string.weather),
    ) {
    sealed interface Line {
        data object Same : Line

        data object Cut : Line

        class To(val spot: Spot) : Line
    }

    private val now = if (s.widget == 0) s.base else s.ownSpot
    private val disc = ListRow.disc(m, u)
    private val known = Cities.known(ctx)
    private val mine = s.cities
    private val pool = Executors.newSingleThreadExecutor()
    private val hand = Handler(Looper.getMainLooper())
    /** The words that were asked for, and what came. */
    private var asked = ""
    private var got: List<City>? = null
    private var cut = false

    init {
        field.hint = ctx.getString(R.string.type)
        field.inputType =
            InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_CAP_WORDS or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        renew { it is Line.To && it.spot == now }
    }

    override fun rows(q: String): List<Line> {
        val name = q.trim()
        if (name != asked) {
            asked = name
            got = null
            cut = false
            hand.removeCallbacksAndMessages(null)
            if (name.length > 1) hand.postDelayed({ search(name) }, 300)
        }
        none.setText(
            if (cut) R.string.offline
            else if (got == null && name.length > 1) R.string.loading else R.string.none
        )
        if (name.isEmpty())
            return listOfNotNull(Line.Same.takeIf { s.widget != 0 }, Line.To(Spot.HERE), Line.Cut) +
                mine.map(::to) +
                (if (mine.isEmpty()) emptyList() else listOf(Line.Cut)) +
                (known - mine.toSet()).map(::to)
        // What is known already stands there at once; what the search finds follows.
        val near = (mine + known).distinct().filter { Cities.fits(it, name) }
        return (near + got.orEmpty()).distinct().map(::to)
    }

    private fun to(c: City) = Line.To(Spot(c))

    private fun search(name: String) {
        if (!pool.isShutdown)
            pool.execute {
                val r = runCatching { Feed.cities(context, name) }
                hand.post {
                    if (name == asked) {
                        got = r.getOrDefault(emptyList())
                        cut = r.isFailure
                        renew()
                    }
                }
            }
    }

    override fun onStop() {
        super.onStop()
        hand.removeCallbacksAndMessages(null)
        pool.shutdownNow()
    }

    override fun row(t: Line, old: View?): View {
        if (t == Line.Cut) return Rule(context, m)
        val r = old as? CityRow ?: CityRow(context, m, disc)
        if (t is Line.To) {
            val c = t.spot.city
            r.show(
                t.spot,
                c?.name ?: context.getString(R.string.mine),
                if (c != null) Cities.around(context, c) else phone(),
                if (t.spot == now) ListRow.TICK else ListRow.NONE,
            )
        } else
            r.show(
                s.base,
                context.getString(R.string.same),
                s.base.city?.name ?: context.getString(R.string.mine),
                if (now == null) ListRow.TICK else ListRow.NONE,
            )
        return r
    }

    /** The name of the place where the phone is, if it is known. */
    private fun phone() =
        s.sky(Spot.HERE)?.name?.ifEmpty { null }
            ?: if (Feed.may(context)) "" else context.getString(R.string.need)

    override fun real(t: Line) = t != Line.Cut

    override fun take(t: Line) = pick((t as? Line.To)?.spot)

    companion object {
        /**
         * The choice for a widget, or with 0 for the app. `changed` is called at once and again as
         * soon as the weather there has come.
         */
        fun of(a: Activity, widget: Int, changed: () -> Unit): CitySheet {
            val s = Store(a, widget)
            val app = a.applicationContext
            val hand = Handler(Looper.getMainLooper())
            return CitySheet(a, s.mood, s) { at ->
                if (widget == 0) s.base = at!! else s.ownSpot = at
                // The job is for the case that the phone ends the app before the answer is here.
                FeedJob.now(app, true)
                changed()
                thread {
                    Widgets.fresh(app)
                    Feed.towns(app)
                    hand.post(changed)
                    Widgets.fresh(app)
                    if (s.spot == Spot.HERE) {
                        Feed.load(app)
                        hand.post(changed)
                        Widgets.fresh(app)
                    }
                }
                if (s.spot == Spot.HERE) Here.ask(a)
            }
        }
    }
}
