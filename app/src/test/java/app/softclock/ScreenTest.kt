package app.softclock

import android.app.LocaleManager
import android.view.*
import android.widget.*
import java.util.concurrent.TimeUnit
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowLooper

/** The screen of the app. */
abstract class Screen : Base() {
    /**
     * 20 pictures a second, by the clock of the test. Otherwise the library draws the next one at
     * once, and an endless animation never lets go.
     */
    @Before
    fun slow() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(50))
    }

    /** No answers from outside: they would change the numbers in the middle of a test. */
    private val way =
        listOf("https.proxyHost", "https.proxyPort").associateWith { System.getProperty(it) }

    @Before
    fun alone() {
        System.setProperty("https.proxyHost", "127.0.0.1")
        System.setProperty("https.proxyPort", "9")
    }

    @After
    fun back() {
        for ((k, v) in way) if (v == null) System.clearProperty(k) else System.setProperty(k, v)
    }

    private val open = mutableListOf<ActivityController<MainActivity>>()

    @After
    fun close() {
        open.forEach { it.pause().stop().destroy() }
        open.clear()
    }

    protected fun rest(n: Int = 25) =
        repeat(n) {
            Thread.sleep(25)
            ShadowLooper.idleMainLooper(60, TimeUnit.MILLISECONDS)
        }

    protected fun fresh() {
        val t = System.currentTimeMillis()
        val by = (t / 1000 - w.getJSONObject("current").getLong("time")) / 3600 * 3600
        for ((o, k) in
            listOf(
                "hourly" to "time",
                "daily" to "time",
                "daily" to "sunrise",
                "daily" to "sunset",
            )) {
            val a = w.getJSONObject(o).getJSONArray(k)
            for (i in 0 until a.length()) a.put(
                i,
                a.getLong(i) + if (o == "daily") by / 86400 * 86400 else by,
            )
        }
        Store(ctx).apply {
            weather = Weather.of(w, t, home)
            coin = Coin(hours.reversed(), t)
        }
    }

    protected fun open(): ActivityController<MainActivity> =
        Robolectric.buildActivity(MainActivity::class.java).create().start().resume().also {
            open += it
            rest()
        }

    protected fun shot(a: MainActivity, name: String, h: Int = 1700) {
        val v = a.findViewById<View>(android.R.id.content)
        size(v, 1344, h * 3)
        rest(12)
        hands(v, now)
        draw(v, 448, h, name)
    }

    /** What is written there. The digits of a number stand in cells of their own. */
    protected fun texts(v: View): List<String> =
        if (v is ViewGroup && v.id in setOf(R.id.temp, R.id.price, R.id.move))
            listOf("${v.contentDescription}")
        else if (v is TextView) listOf(v.text.toString())
        else if (v is ViewGroup) (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else emptyList()

    protected fun find(v: View, d: String): View? =
        if (v.contentDescription == d) v
        else if (v is ViewGroup)
            (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it), d) }
        else null

    protected fun sheet(d: android.app.Dialog, name: String) {
        val v = d.window!!.decorView
        size(v, 1344, 2991)
        draw(v, 448, 997, name)
    }
}

@RunWith(RobolectricTestRunner::class)
class ScreenLookTest : Screen() {
    @Test
    fun dark() {
        fresh()
        shot(open().get(), "app")
    }

    @Test
    fun light() {
        fresh()
        Store(ctx).apply {
            pale = true
            theme = Theme.all[1]
        }
        shot(open().get(), "app-light")
    }

    /** The page ends with those who give the numbers, and a touch leads to them. */
    @Test
    fun sources() {
        fresh()
        val a = open().get()
        val v = a.window.decorView
        shot(a, "app-end", 2150)
        val app = Shadows.shadowOf(RuntimeEnvironment.getApplication())
        for ((name, link) in
            listOf(
                "Погода: Open-Meteo.com" to "https://open-meteo.com/",
                "Город: GeoNames" to "https://www.geonames.org/",
                "Криптовалюта: Kraken" to "https://www.kraken.com/",
            )) {
            assertTrue(name, find(v, name)!!.performClick())
            assertEquals(link, app.nextStartedActivity.dataString)
        }
    }
}

@RunWith(RobolectricTestRunner::class)
class ScreenTongueTest : Screen() {
    /** Another language while the app is open: the same screen speaks it at once. */
    @Test
    fun change() {
        fresh()
        val a = open()
        assertTrue("Тема" in texts(a.get().window.decorView))
        val first = a.get()
        for (tag in listOf("es", "ar", "de", "hi", "ja")) {
            RuntimeEnvironment.setQualifiers("+$tag")
            a.configurationChange(ctx.resources.configuration)
            rest(16)
            assertSame(first, a.get())
            val want = speak(tag).getString(R.string.theme)
            assertTrue("$tag $want", want in texts(a.get().window.decorView))
            if (tag != "de") shot(a.get(), "app-$tag")
        }
    }
}

/** Languages written from the right, and the carousel of the designs. */
@RunWith(RobolectricTestRunner::class)
class ScreenSideTest : Screen() {
    @Test
    fun sheets() {
        RuntimeEnvironment.setQualifiers("+ar")
        fresh()
        val s = Store(ctx)
        s.main = Token.of(ctx, "SOL")
        val a = open().get()
        shot(a, "app-ar-open")
        CoinSheet(a, s.mood, s.main, null) {}
            .apply {
                show()
                rest(3)
                sheet(this, "coins-ar")
                dismiss()
            }
        LanguageSheet(a, s.mood).apply {
            show()
            rest(3)
            sheet(this, "languages-ar")
            dismiss()
        }
        CitySheet(a, s.mood, s) {}
            .apply {
                show()
                rest(3)
                sheet(this, "cities-ar")
                dismiss()
            }
    }

    /** It stops at whole cards: a slow move goes to the nearest one, a flick one card on. */
    @Test
    fun reel() {
        for (tag in listOf("ru", "ar")) {
            RuntimeEnvironment.setQualifiers("+$tag")
            val a = open().get()
            val v = a.window.decorView
            size(v, 1344, 5000)
            rest(5)
            fun reel(x: View): Reel? =
                x as? Reel
                    ?: (x as? ViewGroup)?.let {
                        (0 until it.childCount).firstNotNullOfOrNull { i -> reel(it.getChildAt(i)) }
                    }
            val r = reel(v)!!
            val back = tag == "ar"
            val end = r.getChildAt(0).width + r.paddingLeft + r.paddingRight - r.width
            fun at() = if (back) end - r.scrollX else r.scrollX
            fun swipe(by: Float, steps: Int, ms: Long) {
                val t0 = android.os.SystemClock.uptimeMillis()
                fun send(k: Int, x: Float) =
                    r.dispatchTouchEvent(
                        MotionEvent.obtain(t0, android.os.SystemClock.uptimeMillis(), k, x, 100f, 0)
                    )
                val way = if (back) -by else by
                send(MotionEvent.ACTION_DOWN, 672f)
                for (i in 1..steps) {
                    ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS)
                    send(MotionEvent.ACTION_MOVE, 672 + way * i / steps)
                }
                send(MotionEvent.ACTION_UP, 672 + way)
                repeat(12) {
                    ShadowLooper.idleMainLooper(60, TimeUnit.MILLISECONDS)
                    r.computeScroll()
                } // Nothing draws here, so nothing else moves it.
            }
            assertEquals("$tag start", 0, at())
            swipe(-240f, 5, 10)
            assertEquals("$tag flick", r.step, at())
            swipe(-240f, 5, 10)
            assertEquals("$tag second flick", 2 * r.step, at())
            swipe(240f, 5, 10)
            assertEquals("$tag back", r.step, at())
            swipe(-200f, 40, 40)
            assertEquals("$tag slow", r.step, at())
            swipe(-0.7f * r.step, 60, 40)
            assertEquals("$tag far", 2 * r.step, at())
            repeat(3) { swipe(-300f, 5, 10) }
            assertEquals("$tag last", end, at())
        }
    }
}

@RunWith(RobolectricTestRunner::class)
class ScreenChoiceTest : Screen() {
    /** The list of languages, and a choice from it. */
    @Test
    fun languages() {
        val a = open().get()
        assertTrue(find(a.window.decorView, ctx.getString(R.string.language))!!.performClick())
        rest(3)
        val d = ShadowDialog.getLatestDialog()
        val v = d.window!!.decorView
        assertEquals(37, texts(v).size)
        sheet(d, "languages")
        fun item(x: View): View? =
            if (x is TextView && x.text == "Español") x.parent as View
            else if (x is ViewGroup)
                (0 until x.childCount).firstNotNullOfOrNull { item(x.getChildAt(it)) }
            else null
        assertTrue(item(v)!!.performClick())
        assertFalse(d.isShowing)
        assertEquals(
            "es",
            ctx.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags(),
        )
    }

    /** A theme from the grid is kept and colours the screen. */
    @Test
    fun theme() {
        val a = open().get()
        assertEquals("coal", Store(ctx).theme.id)
        size(a.window.decorView, 1344, 5000)
        assertTrue(find(a.window.decorView, "Ван Гог")!!.performClick())
        rest(10)
        assertEquals("vangogh", Store(ctx).theme.id)
        assertTrue("The Starry Night · 1889" in texts(a.window.decorView))
    }

    /** A coin from the grid, and one from the list of all: it then stands in the grid. */
    @Test
    fun coin() {
        fresh()
        val s = Store(ctx)
        s.keep(Token.of(ctx, "SOL"), Coin(hours.map { it / 400 }, System.currentTimeMillis()))
        val a = open().get()
        val v = a.window.decorView
        size(v, 1344, 5000)
        assertEquals("BTC", s.main.code)
        assertTrue(find(v, "Solana")!!.performClick())
        rest(12)
        assertEquals("SOL", s.main.code)
        assertTrue(texts(v).toString(), Say(ctx).price(hours.last() / 400) in texts(v))
        assertTrue("Solana" in texts(v))
        assertNull(find(v, "Pepe"))
        assertTrue(find(v, "Все")!!.performClick())
        rest(3)
        val d = ShadowDialog.getLatestDialog() as CoinSheet
        sheet(d, "coins")
        d.field.setText("pepe")
        rest(2)
        sheet(d, "coins-found")
        d.field.setText("ъъъ")
        assertEquals(0, d.list.adapter.count)
        rest(2)
        sheet(d, "coins-none")
        d.field.setText("PEPE")
        d.list.performItemClick(View(ctx), 0, 0)
        rest(8)
        assertFalse(d.isShowing)
        assertEquals("PEPE", s.main.code)
        assertNotNull(find(v, "Pepe"))
        shot(a, "app-pepe")
    }

    /** Until the picture in new colours is there, nothing of them gets into the old one. */
    @Test
    fun mix() {
        fresh()
        Store(ctx).fahrenheit = false
        val a = open().get()
        val v = a.window.decorView
        size(v, 1344, 5000)
        fun cards(x: View): List<Preview> =
            if (x is Preview) listOf(x)
            else if (x is ViewGroup) (0 until x.childCount).flatMap { cards(x.getChildAt(it)) }
            else emptyList()
        fun tones(x: View): List<Int> =
            if (x is TextView) listOf(x.currentTextColor)
            else if (x is ViewGroup) (0 until x.childCount).flatMap { tones(x.getChildAt(it)) }
            else emptyList()
        for (i in 1..60) if (cards(v).any { tones(it).size < 4 }) rest(4) // Until all are drawn.
        val old = cards(v).map { tones(it) }
        assertEquals(4, old.size)
        assertTrue(old.all { it.size > 3 })
        val s = Store(ctx)
        val warm = Say(ctx).temp(s.weather!!.temp(System.currentTimeMillis()), false) + "C"
        assertTrue(warm in cards(v).flatMap { texts(it) })
        s.fahrenheit = true
        ShadowLooper.idleMainLooper(61, TimeUnit.SECONDS)
        val hot = Say(ctx).temp(s.weather!!.temp(System.currentTimeMillis()), true) + "F"
        assertTrue(hot in cards(v).flatMap { texts(it) })
        assertEquals(old, cards(v).map { tones(it) })
        s.pale = true
        s.fahrenheit = false
        ShadowLooper.idleMainLooper(61, TimeUnit.SECONDS)
        assertEquals(old, cards(v).map { tones(it) })
        // The switch itself brings the whole new picture.
        s.pale = false
        a.runOnUiThread {
            MainActivity::class
                .java
                .getDeclaredMethod("recolour")
                .apply { isAccessible = true }
                .let { m ->
                    s.pale = true
                    m.invoke(a)
                }
        }
        rest(40)
        assertNotEquals(old.map { it.toSet() }, cards(v).map { tones(it).toSet() })
    }
}
