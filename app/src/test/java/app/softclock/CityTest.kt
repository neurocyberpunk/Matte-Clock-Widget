package app.softclock

import android.appwidget.AppWidgetManager
import android.content.*
import android.os.Handler
import android.os.Looper
import android.view.*
import android.widget.*
import java.net.URLDecoder
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowAppWidgetManager
import org.robolectric.shadows.ShadowDialog

/**
 * The home screen: it takes whole updates and those of single parts, and puts them on its widgets
 * in its own thread, as a real one does.
 */
@Implements(AppWidgetManager::class)
class Desk : ShadowAppWidgetManager() {
    private fun main(go: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) go()
        else Handler(Looper.getMainLooper()).post { go() }
    }

    @Implementation
    public override fun updateAppWidget(id: Int, v: RemoteViews) {
        main { super.updateAppWidget(id, v) }
    }

    @Implementation
    fun partiallyUpdateAppWidget(id: Int, v: RemoteViews) {
        main { getViewFor(id)?.let { v.reapply(it.context, it) } }
    }
}

/** A small world with its own weather, in place of the network. */
@Config(shadows = [Desk::class])
abstract class World : Phone() {
    protected val asked: MutableList<String> =
        java.util.Collections.synchronizedList(mutableListOf())
    protected val real = Feed.ask
    @Volatile protected var cut = false

    /**
     * id, names in Russian and English, region, country, kind, place, degrees and weather there.
     */
    protected class Town(
        val id: Int,
        val ru: String,
        val en: String,
        val region: String,
        val land: String,
        val kind: String,
        val lat: Double,
        val lon: Double,
        val temp: Double,
        val code: Int,
    )

    protected val towns =
        listOf(
            Town(524901, "Москва", "Moscow", "Москва", "RU", "PPLC", 55.75222, 37.61556, -7.0, 73),
            Town(
                5601538,
                "Москва",
                "Moscow",
                "Айдахо",
                "US",
                "PPLA2",
                46.73239,
                -117.00017,
                3.0,
                3,
            ),
            Town(
                6300393,
                "Москва (аэропорт)",
                "Moscow Airport",
                "",
                "RU",
                "AIRP",
                55.4,
                37.9,
                0.0,
                0,
            ),
            Town(
                4167147,
                "Орландо",
                "Orlando",
                "Флорида",
                "US",
                "PPLA2",
                28.53834,
                -81.37924,
                24.0,
                95,
            ),
            Town(
                3451190,
                "Рио-де-Жанейро",
                "Rio de Janeiro",
                "Рио-де-Жанейро",
                "BR",
                "PPLA",
                -22.90642,
                -43.18223,
                31.0,
                0,
            ),
            Town(703448, "Киев", "Kyiv", "Город Киев", "UA", "PPLC", 50.45466, 30.5238, -2.0, 45),
            Town(
                498817,
                "Санкт-Петербург",
                "St Petersburg",
                "Санкт-Петербург",
                "RU",
                "PPLA",
                59.93863,
                30.31413,
                -4.0,
                73,
            ),
        )

    private fun json(t: Town, lang: String) =
        JSONObject()
            .put("id", t.id)
            .put("name", if (lang == "ru") t.ru else t.en)
            .put("admin1", t.region)
            .put("country_code", t.land)
            .put("latitude", t.lat)
            .put("longitude", t.lon)
            .put("feature_code", t.kind)

    private fun query(url: String) =
        url.substringAfter('?').split('&').associate {
            it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8")
        }

    @Before
    fun world() {
        Feed.ask = { url ->
            asked += url
            if (cut) throw java.io.IOException("cut off")
            val q = query(url)
            when {
                "/search?" in url -> {
                    val l = q["language"]!!
                    val n = q["name"]!!.lowercase()
                    val r =
                        towns.filter { (if (l == "ru") it.ru else it.en).lowercase().startsWith(n) }
                    JSONObject()
                        .apply {
                            if (r.isNotEmpty()) put("results", JSONArray(r.map { json(it, l) }))
                        }
                        .toString()
                }
                "/get?" in url ->
                    json(towns.first { "${it.id}" == q["id"] }, q["language"]!!).toString()
                "/forecast?" in url ->
                    sky(towns.firstOrNull { "${it.lat}" == q["latitude"] }).toString()
                else -> error("HTTP 503")
            }
        }
    }

    @After
    fun back2() {
        Feed.ask = real
    }

    /** The weather of New York as it is now, or that of a town made from it. */
    protected fun sky(t: Town?): JSONObject {
        val x = JSONObject(w.toString())
        if (t != null) {
            val by = t.temp - x.getJSONObject("current").getDouble("temperature_2m")
            x.getJSONObject("current").put("temperature_2m", t.temp).put("weather_code", t.code)
            for ((o, k) in
                listOf(
                    "hourly" to "temperature_2m",
                    "daily" to "temperature_2m_max",
                    "daily" to "temperature_2m_min",
                )) {
                val a = x.getJSONObject(o).getJSONArray(k)
                for (i in 0 until a.length()) a.put(i, a.getDouble(i) + by)
            }
            for (o in listOf("hourly", "daily")) {
                val a = x.getJSONObject(o).getJSONArray("weather_code")
                for (i in 0 until a.length()) a.put(i, t.code)
            }
        }
        return x
    }

    protected fun city(ru: String, land: String = "") =
        towns
            .first { it.ru == ru && land in it.land }
            .let { City("${it.id}", it.ru, it.region, it.land, it.lat, it.lon, "ru") }

    protected fun widget(k: Look): Int =
        Shadows.shadowOf(AppWidgetManager.getInstance(ctx)).createWidget(k.widget, R.layout.widget)
}

/** What is remembered, asked for and shown for the cities. */
@RunWith(RobolectricTestRunner::class)
class CityTest : World() {
    private val msk
        get() = city("Москва", "RU")

    private val rio
        get() = city("Рио-де-Жанейро")

    /**
     * At first all shows the weather where the phone is. A city in the app holds for every widget
     * without a place of its own.
     */
    @Test
    fun kept() {
        val a = widget(Look.DIAL)
        val b = widget(Look.PAGES)
        val s = Store(ctx)
        fun at(id: Int) = Store(ctx, id).spot.city?.name
        assertEquals(Spot.HERE, s.base)
        assertEquals(setOf(Spot.HERE), Widgets.spots(ctx))
        assertEquals("Нью-Йорк", s.where)
        assertNull(Store(ctx, a).ownSpot)
        val home = s.weather!!
        s.base = Spot(msk)
        assertEquals(listOf("Москва", "Москва"), listOf(at(a), at(b)))
        assertEquals("Москва", s.where)
        assertNull(s.weather)
        assertSame(home, s.sky(Spot.HERE))
        assertEquals(1, Widgets.spots(ctx).size)
        Store(ctx, b).ownSpot = Spot(rio)
        assertEquals(listOf("Москва", "Рио-де-Жанейро"), listOf(at(a), at(b)))
        Store(ctx, a).ownSpot = Spot.HERE
        assertNull(at(a))
        assertEquals("Нью-Йорк", Store(ctx, a).where)
        assertEquals(setOf(Spot(msk), Spot(rio), Spot.HERE), Widgets.spots(ctx))
        // Back to the place of the app, and gone.
        Store(ctx, a).ownSpot = null
        assertEquals("Москва", at(a))
        s.forget(b)
        assertEquals("Москва", at(b))
        s.base = Spot.HERE
        assertEquals(setOf(Spot.HERE), Widgets.spots(ctx))
        assertSame(home, s.weather)
        // The last ones stay on the list, and those that are in use.
        Store(ctx, b).ownSpot = Spot(rio)
        for (i in 1..12) s.base = Spot(City("$i", "Город $i", "", "RU", i.toDouble(), 0.0, "ru"))
        assertEquals((12 downTo 5).map { "$it" } + rio.id, s.cities.map { it.id })
        assertEquals("Рио-де-Жанейро", at(b))
        s.base = Spot(msk)
        s.base = Spot(rio)
        assertEquals(listOf(rio.id, msk.id), s.cities.take(2).map { it.id })
        assertEquals(s.cities.size, s.cities.distinct().size)
        // They are the same when the app starts again.
        s.cities[1].let {
            assertEquals(
                "Москва|Москва|RU|55.75222|37.61556|ru",
                "${it.name}|${it.region}|${it.land}|${it.lat}|${it.lon}|${it.lang}",
            )
        }
    }

    /**
     * Only what is on show is asked for, each city once in ten minutes, and never where the phone
     * is if nothing shows that.
     */
    @Test
    fun load() {
        val b = widget(Look.PAGES)
        val s = Store(ctx)
        s.base = Spot(msk)
        Store(ctx, b).ownSpot = Spot(rio)
        assertTrue(Feed.towns(ctx))
        assertEquals(2, asked.count { "/forecast?" in it })
        assertEquals(-7.0, s.weather!!.temp, 0.0)
        assertEquals(31.0, Store(ctx, b).weather!!.temp, 0.0)
        assertEquals("Рио-де-Жанейро", Store(ctx, b).where)
        asked.clear()
        Feed.load(ctx)
        assertEquals(emptyList<String>(), asked.filter { "open-meteo" in it })
        Store(ctx, b).ownSpot = Spot.HERE
        s.place = Place(40.71, -74.01, "Нью-Йорк", now, "ru")
        Feed.load(ctx)
        assertEquals(1, asked.count { "latitude=40.71&longitude=-74.01" in it })
        assertEquals(1, asked.count { "open-meteo" in it })
        // Without a connection the last answer stays.
        s.keep(
            Spot(msk),
            s.weather!!.let { Weather.of(it.raw, it.at - 3600000, "", it.lat, it.lon) },
        )
        cut = true
        assertFalse(Feed.towns(ctx))
        assertEquals(-7.0, s.weather!!.temp, 0.0)
        cut = false
        assertTrue(Feed.towns(ctx))
        assertTrue(System.currentTimeMillis() - s.weather!!.at < 5000)
        // What nothing shows any more goes after three hours, not at once.
        s.keep(
            Spot(rio),
            s.sky(Spot(rio))!!.let { Weather.of(it.raw, it.at - 10000000, "", it.lat, it.lon) },
        )
        Feed.towns(ctx)
        assertNotNull(s.sky(Spot(rio)))
        s.keep(
            Spot(rio),
            s.sky(Spot(rio))!!.let { Weather.of(it.raw, it.at - 1000000, "", it.lat, it.lon) },
        )
        Feed.towns(ctx)
        assertNull(s.sky(Spot(rio)))
        assertNotNull(s.weather)
    }

    /**
     * The app speaks another language: so do the names of its cities. The best known ones need no
     * network for that.
     */
    @Test
    fun tongue() {
        val s = Store(ctx)
        val b = widget(Look.PAGES)
        s.base = Spot(msk)
        Store(ctx, b).ownSpot = Spot(city("Орландо"))
        Feed.towns(ctx)
        assertEquals(emptyList<String>(), asked.filter { "geocoding" in it })
        RuntimeEnvironment.setQualifiers("+es")
        Feed.towns(ctx)
        assertEquals("Moscú", s.where)
        assertEquals("Orlando", Store(ctx, b).where)
        assertEquals(1, asked.count { "geocoding" in it && "id=4167147&language=es" in it })
        assertEquals(1, asked.count { "geocoding" in it })
        assertEquals("es", s.base.city!!.lang)
        RuntimeEnvironment.setQualifiers("+nb")
        Feed.towns(ctx)
        assertTrue(asked.last { "geocoding" in it }.contains("language=no"))
        assertEquals("nb", Store(ctx, b).spot.city!!.lang)
    }

    /**
     * The search: towns only, each once; a name in other letters than those of the app is found
     * too.
     */
    @Test
    fun search() {
        assertEquals(
            listOf("Москва, RU", "Москва, US"),
            Feed.cities(ctx, "Москва").map { "${it.name}, ${it.land}" },
        )
        assertEquals(1, asked.size)
        assertTrue(asked[0].contains("name=%D0%9C%D0%BE%D1%81%D0%BA%D0%B2%D0%B0&"))
        assertTrue(
            "${Cities.around(ctx, city("Москва", "US"))}",
            Cities.around(ctx, city("Москва", "US")) == "Айдахо, США",
        )
        assertEquals("Россия", Cities.around(ctx, msk))
        assertEquals("Бразилия", Cities.around(ctx, rio))
        asked.clear()
        val en = speak("en")
        assertEquals(listOf("Киев"), Feed.cities(en, "киев").map { it.name })
        assertEquals("en", asked[0].substringAfter("language=").substringBefore('&'))
        assertEquals("ru", asked.last().substringAfter("language=").substringBefore('&'))
        assertTrue(Feed.cities(ctx, "Orlando").single().lang == "en")
        assertEquals(emptyList<City>(), Feed.cities(ctx, "Нигде"))
        for ((name, want) in
            mapOf(
                "Αθήνα" to "el",
                "תל אביב" to "he",
                "القاهرة" to "ar",
                "दिल्ली" to "hi",
                "กรุงเทพ" to "th",
                "서울" to "ko",
                "とうきょう" to "ja",
                "上海" to "zh-CN",
                "Львів" to "uk",
                "Paris" to "en",
            )) assertTrue("$name ${Cities.tongues(en, name)}", want in Cities.tongues(en, name))
        assertEquals("en", Cities.tongues(en, "Paris")[0])
        assertEquals("no", Cities.code("nb"))
        assertEquals("zh", Cities.code("zh-CN"))
        assertEquals("zh-TW", Cities.code("zh-TW"))
    }

    /**
     * The phone knows the names of the best known cities and of their countries in all languages of
     * the app.
     */
    @Test
    fun names() {
        val tags = ctx.resources.getStringArray(R.array.tongues).map { it.substringBefore('|') }
        val all =
            tags.associateWith { t ->
                speak(t).let { c -> Cities.known(c).map { it.name to Cities.around(c, it) } }
            }
        for ((t, l) in all) {
            assertEquals(41, l.size)
            assertTrue(
                "$t $l",
                l.all { (a, b) ->
                    a.isNotBlank() &&
                        b.isNotBlank() &&
                        '/' !in a &&
                        '_' !in a &&
                        a.length < 26 &&
                        b.length < 40
                },
            )
            println("$t: " + l.take(12).joinToString { "${it.first} (${it.second})" })
        }
        assertTrue("Лос-Анджелес" to "США" in all["ru"]!!)
        assertTrue("Los Ángeles" to "EE. UU." in all["es"]!!)
        assertTrue(all["ja"]!!.any { it.first == "東京" })
        assertTrue(all["ar"]!!.any { it.first == "موسكو" })
        assertEquals(tags.size, all.values.map { l -> l.map { it.first } }.toSet().size)
        for (l in listOf("Мос", "mos", "лос", "анж", "los a", "Нью й")) println(
            "$l: " + Cities.known(ctx).filter { Cities.fits(it, l) }.map { it.name }
        )
        for (l in listOf("los a", "Нью й", "нью-й", "анд", "ЛОС")) assertEquals(
            l,
            1,
            Cities.known(ctx).count { Cities.fits(it, l) },
        )
        assertEquals(
            listOf("Москва"),
            Cities.known(ctx).filter { Cities.fits(it, "mos") }.map { it.name },
        )
        assertTrue(Cities.known(ctx).any { Cities.fits(it, "анд") && it.name == "Лос-Анджелес" })
        // "Сан" is not how Shanghai begins, though its first letter becomes an s when it loses its
        // mark.
        fun like(q: String) = Cities.known(ctx).filter { Cities.fits(it, q) }.map { it.name }
        assertEquals(listOf("Сан-Паулу"), like("Сан"))
        for (q in listOf("Шан", "sha", "shan")) assertEquals(q, listOf("Шанхай"), like(q))
        assertEquals(listOf("Чикаго"), like("chi"))
        assertEquals(listOf("Сан-Паулу"), like("san"))
    }

    /**
     * The widget: the name of the new city stands there at once, its weather follows; with a city
     * it asks for no place.
     */
    @Test
    fun face() {
        for (k in Look.entries) {
            val id = widget(k)
            val s = Store(ctx, id)
            s.fahrenheit = false
            s.place = null
            s.keep(Spot.HERE, null)
            s.keep(Spot(rio), null)
            fun made() =
                k.face(ctx, s, 400f, 210f, System.currentTimeMillis(), JSONObject())
                    .whole()
                    .apply(ctx, FrameLayout(ctx))
                    .also {
                        it.jumpDrawablesToCurrentState()
                        size(it, 1200, 630)
                    }
            fun temp(v: View) = v.findViewById<View>(R.id.temp).contentDescription
            fun name(v: View) = texts(v.findViewById(R.id.place)).filter { it.isNotEmpty() }
            assertEquals("$k", "Нажмите", temp(made()))
            val before = Face.key(ctx, s, now)
            s.ownSpot = Spot(rio)
            assertNotEquals(before, Face.key(ctx, s, now))
            made().let {
                assertEquals("$k", "…", temp(it))
                assertEquals("$k", listOf("Рио-де-Жанейро"), name(it))
            }
            Feed.towns(ctx)
            made().let {
                assertEquals("$k", "31°C", temp(it))
                assertEquals("$k", listOf("Рио-де-Жанейро"), name(it))
                draw(it, 400, 210, "city-$k")
            }
            s.forget(id)
        }
    }
}

/** The city is chosen on the screen of the app and in the settings of a widget. */
@RunWith(RobolectricTestRunner::class)
class ScreenCityTest : World() {
    private fun tree(v: View): List<View> =
        listOf(v) +
            if (v is ViewGroup) (0 until v.childCount).flatMap { tree(v.getChildAt(it)) }
            else emptyList()

    private inline fun <reified T : View> every(v: View): List<T> = tree(v).filterIsInstance<T>()

    private fun lines(d: ListSheet<*>) =
        (0 until d.list.adapter.count)
            .map { d.list.adapter.getView(it, null, d.list) }
            .map { "${it.contentDescription ?: "—"}".filterNot { c -> c in "\u2068\u2069" } }

    private fun top(): CitySheet {
        rest(4)
        return (ShadowDialog.getLatestDialog() as CitySheet).also {
            size(it.window!!.decorView, 1344, 2991)
        }
    }

    /** The work off the main thread takes its time. */
    private fun till(done: () -> Boolean) {
        for (i in 1..60) {
            if (done()) return
            rest(4)
        }
    }

    private fun take(d: ListSheet<*>, line: String) {
        val i = lines(d).indexOf(line)
        assertTrue("$line in ${lines(d)}", i >= 0)
        d.list.performItemClick(View(ctx), i, 0)
        rest(24)
        assertFalse(d.isShowing)
    }

    @Test
    fun app() {
        fresh()
        val s = Store(ctx)
        s.fahrenheit = false
        Shadows.shadowOf(RuntimeEnvironment.getApplication())
            .denyPermissions(android.Manifest.permission.ACCESS_COARSE_LOCATION)
        val a = open().get()
        val v = a.window.decorView
        size(v, 1344, 6900)
        rest(4)
        fun pill() = every<TextView>(v).first { it.text.toString() == s.where }
        fun seen(t: String) =
            every<TextView>(v)
                .filter { it.text.toString() == t }
                .any { x ->
                    generateSequence(x as View) { it.parent as? View }
                        .takeWhile { it !== v }
                        .all { it.visibility == View.VISIBLE }
                }
        assertTrue(seen("Показать погоду там, где я"))
        shot(a, "app-here")
        assertTrue(find(v, "Город: Моё местоположение")!!.performClick())
        val d = top()
        sheet(d, "cities")
        assertEquals(
            listOf("Моё местоположение, Нью-Йорк", "—", "Лондон, Великобритания", "Нью-Йорк, США"),
            lines(d).take(4),
        )
        assertEquals(43, lines(d).size)
        assertFalse(d.list.adapter.isEnabled(1))
        assertTrue(d.list.getChildAt(0).createAccessibilityNodeInfo().isChecked)
        // What is known stands there at once, the rest follows.
        d.field.setText("Моск")
        assertEquals(listOf("Москва, Россия"), lines(d))
        assertTrue(asked.none { "/search?" in it })
        rest(14)
        assertEquals(listOf("Москва, Россия", "Москва, Айдахо, США"), lines(d))
        sheet(d, "cities-found")
        assertEquals(1, asked.count { "/search?" in it })
        fun empty() = texts(d.window!!.decorView).last()
        d.field.setText("Ъъъ")
        assertEquals(ctx.getString(R.string.loading), empty())
        rest(14)
        assertEquals("Ничего не найдено", empty())
        cut = true
        d.field.setText("Орл")
        rest(14)
        assertEquals("Нет подключения к интернету", empty())
        sheet(d, "cities-off")
        cut = false
        d.field.setText("Орла")
        rest(14)
        take(d, "Орландо, Флорида, США")
        assertEquals("Орландо", s.where)
        till { seen("24°C") && every<Preview>(v).all { p -> "24°C" in texts(p) } }
        assertEquals(24.0, s.weather!!.temp, 0.0)
        assertTrue(seen("Орландо"))
        assertTrue(seen("24°C"))
        assertTrue(seen("Гроза"))
        assertFalse(seen("Показать погоду там, где я"))
        shot(a, "app-city")
        assertNotNull(find(v, "Город: Орландо"))
        assertEquals("Орландо", pill().text.toString())
        // The designs in the app show it too.
        assertTrue(every<Preview>(v).all { p -> "Орландо" in texts(p) })
        assertNull(Shadows.shadowOf(a).lastRequestedPermission)
        // The next time it stands on top, and the phone's own place needs the permission.
        find(v, "Город: Орландо")!!.performClick()
        val e = top()
        assertEquals(
            listOf(
                "Моё местоположение, Нью-Йорк",
                "—",
                "Орландо, Флорида, США",
                "—",
                "Лондон, Великобритания",
            ),
            lines(e).take(5),
        )
        sheet(e, "cities-recent")
        take(e, "Моё местоположение, Нью-Йорк")
        assertEquals(Spot.HERE, s.base)
        assertEquals("Нью-Йорк", s.where)
        assertTrue(seen("Показать погоду там, где я"))
        assertEquals(
            listOf(android.Manifest.permission.ACCESS_COARSE_LOCATION),
            Shadows.shadowOf(a).lastRequestedPermission.requestedPermissions.toList(),
        )
    }

    /**
     * Without a connection the app says so and does not promise to load for ever. When it is back
     * the weather comes.
     */
    @Test
    fun offline() {
        fresh()
        val s = Store(ctx)
        s.fahrenheit = false
        s.base = Spot(city("Орландо"))
        cut = true
        val c = open()
        val v = c.get().window.decorView
        size(v, 1344, 6900)
        fun seen(t: String) = every<TextView>(v).any { it.text.toString() == t }
        till { seen("Нет подключения к интернету") }
        assertTrue(seen("Нет подключения к интернету"))
        assertFalse(seen("Загружаю"))
        shot(c.get(), "app-cut", 700)
        cut = false
        c.pause().resume()
        till { seen("24°C") }
        assertTrue(seen("24°C"))
        assertTrue(seen("Гроза"))
        assertFalse(seen("Нет подключения к интернету"))
    }

    /** One widget with a city of its own, chosen in its settings, and back to that of the app. */
    @Test
    fun placed() {
        fresh()
        val one = widget(Look.DIAL)
        val two = widget(Look.HORIZON)
        val s = Store(ctx)
        s.base = Spot(city("Москва", "RU"))
        Feed.towns(ctx)
        val a = open().get()
        val v = a.window.decorView
        size(v, 1344, 6900)
        fun rows() =
            every<CoinRow>(v).map {
                "${it.contentDescription}"
                    .filterNot { c -> c in "\u2068\u2069" }
                    .replace('\u00A0', ' ')
            }
        assertEquals(listOf("Циферблат, BTC · 1 день", "Горизонт, BTC · 1 день"), rows())
        every<CoinRow>(v)[1].performClick()
        rest(6)
        val c = ShadowDialog.getLatestDialog() as CoinSheet
        val x = c.window!!.decorView
        size(x, 1344, 2991)
        fun sky() = every<CityRow>(x).first { it.parent !is ListView }
        fun line() = "${sky().contentDescription}".filterNot { it in "\u2068\u2069" }
        assertEquals("Погода, Как в приложении · Москва", line())
        sheet(c, "widget-settings")
        sky().performClick()
        val d = top()
        assertEquals(
            listOf(
                "Как в приложении, Москва",
                "Моё местоположение, Нью-Йорк",
                "—",
                "Москва, Россия",
                "—",
            ),
            lines(d).take(5),
        )
        assertTrue(d.list.getChildAt(0).createAccessibilityNodeInfo().isChecked)
        sheet(d, "cities-widget")
        d.field.setText("рио")
        rest(14)
        take(d, "Рио-де-Жанейро, Бразилия")
        assertTrue(c.isShowing)
        assertEquals("Погода, Рио-де-Жанейро", line())
        sheet(c, "widget-settings-own")
        assertEquals("Рио-де-Жанейро", Store(ctx, two).where)
        assertEquals("Москва", Store(ctx, one).where)
        assertEquals(
            listOf("Циферблат, BTC · 1 день", "Горизонт, BTC · 1 день · Рио-де-Жанейро"),
            rows(),
        )
        shot(a, "app-own", 2300)
        val m = Shadows.shadowOf(AppWidgetManager.getInstance(ctx))
        Widgets.drawAll(ctx)
        assertTrue("Рио-де-Жанейро" in texts(m.getViewFor(two)))
        assertTrue("Москва" in texts(m.getViewFor(one)))
        sky().performClick()
        take(top(), "Как в приложении, Москва")
        assertNull(Store(ctx, two).ownSpot)
        assertEquals("Погода, Как в приложении · Москва", line())
        assertEquals(listOf("Циферблат, BTC · 1 день", "Горизонт, BTC · 1 день"), rows())
        c.dismiss()
    }

    /**
     * The next minute is ordered as soon as the app is open, even if nothing has been drawn yet:
     * once the app is left the phone may stop it at any time.
     */
    @Test
    fun beat() {
        fresh()
        val m = Shadows.shadowOf(ctx.getSystemService(android.app.AlarmManager::class.java))
        val gate = java.util.concurrent.CountDownLatch(1)
        val painter =
            MainActivity::class.java.getDeclaredField("painter").apply { isAccessible = true }
        fun quick() {
            val a = Robolectric.buildActivity(MainActivity::class.java).create()
            (painter.get(a.get()) as java.util.concurrent.ExecutorService).execute { gate.await() }
            a.start().resume().pause().stop()
        }
        quick()
        assertNull(m.peekNextScheduledAlarm())
        // A new widget orders it too. The person stops the app in the settings of the phone: that
        // takes the order back.
        widget(Look.DIAL)
        till { m.peekNextScheduledAlarm() != null }
        rest(12)
        ctx.getSystemService(android.app.AlarmManager::class.java)
            .cancel(m.peekNextScheduledAlarm()!!.operation!!)
        assertNull(m.peekNextScheduledAlarm())
        quick()
        val next = m.peekNextScheduledAlarm()
        assertNotNull(next)
        assertEquals(0L, next!!.triggerAtMs % 60000)
        assertTrue(next.triggerAtMs - System.currentTimeMillis() in 0..60000)
        gate.countDown()
    }

    /** The settings that the home screen opens for a widget: the same, without the app. */
    @Test
    fun alone2() {
        fresh()
        val id = widget(Look.GAUGES)
        val a =
            Robolectric.buildActivity(
                    CoinActivity::class.java,
                    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
                )
                .create()
                .start()
                .resume()
                .get()
        val c = a.sheet!!
        rest(4)
        val x = c.window!!.decorView
        size(x, 1344, 2991)
        every<CityRow>(x).first { it.parent !is ListView }.performClick()
        val d = top()
        d.field.setText("Киев")
        rest(14)
        take(d, "Киев, Украина")
        assertFalse(a.isFinishing)
        assertTrue(c.isShowing)
        assertEquals("Киев", Store(ctx, id).where)
        till { Store(ctx, id).weather != null }
        assertEquals(-2.0, Store(ctx, id).weather!!.temp, 0.0)
        c.dismiss()
        rest(2)
        assertTrue(a.isFinishing)
    }

    /**
     * The switch for the moving weather: the layers go from the designs in the app and from the
     * home screen, and come back.
     */
    @Test
    fun live() {
        // One that was switched off fades, and is taken away with the next minute.
        fresh()
        val id = widget(Look.DIAL)
        val a = open().get()
        val v = a.window.decorView
        size(v, 1344, 7200)
        rest(4)
        val m = Shadows.shadowOf(AppWidgetManager.getInstance(ctx))
        fun air(x: View) =
            Ids.AIR.values.count { k ->
                x.findViewById<View>(k[0])?.let { it.visibility == View.VISIBLE && it.isEnabled } ==
                    true
            }
        Widgets.drawAll(ctx)
        val t = every<SoftToggle>(v).single()
        assertTrue(t.on)
        assertTrue(air(m.getViewFor(id)) > 0)
        assertEquals("Анимация погоды", t.contentDescription)
        t.createAccessibilityNodeInfo().let {
            assertTrue(it.isChecked)
            assertEquals("android.widget.Switch", it.className)
        }
        t.performClick()
        till { air(m.getViewFor(id)) == 0 }
        assertFalse(Store(ctx).alive)
        assertEquals(0, air(m.getViewFor(id)))
        assertTrue(every<Preview>(v).all { p -> air(p.getChildAt(p.childCount - 1)) == 0 })
        shot(a, "app-calm", 2400)
        t.performClick()
        till { air(m.getViewFor(id)) > 0 }
        assertTrue(air(m.getViewFor(id)) > 0)
        shot(a, "app-live", 2400)
    }
}
