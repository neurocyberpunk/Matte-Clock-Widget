package app.softclock

import android.appwidget.AppWidgetManager
import android.view.*
import android.widget.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.shadows.ShadowDialog

/**
 * What the person sets in the app: the time of the chart, the coin and the chart of each widget,
 * and the apps that a touch opens.
 */
@RunWith(RobolectricTestRunner::class)
class ScreenTapTest : Phone() {
    private fun tree(v: View): List<View> =
        listOf(v) +
            if (v is ViewGroup) (0 until v.childCount).flatMap { tree(v.getChildAt(it)) }
            else emptyList()

    private inline fun <reified T : View> every(v: View): List<T> = tree(v).filterIsInstance<T>()

    private fun word(v: View, t: String) =
        every<TextView>(v).first { it.text.toString().replace('\u00A0', ' ') == t }

    private fun plain(v: View) =
        "${v.contentDescription}".filterNot { it in "\u2068\u2069" }.replace('\u00A0', ' ')

    /** Older prices of the coin around this very moment, so that nothing is asked for. */
    private fun older(code: String, by: Double) {
        val t = Token.of(ctx, code)
        val at = System.currentTimeMillis()
        for (k in Span.entries.drop(1)) {
            val n = k.hours / k.candle
            Store(ctx)
                .keep(
                    t,
                    k,
                    Past(
                        at / 1000 - n * k.candle * 3600L,
                        k.candle,
                        List(n) {
                            hours.last() * by * (1 - 0.2 * k.ordinal * (1.0 - it.toDouble() / n))
                        },
                        at,
                    ),
                )
        }
    }

    private fun tick(v: SoftChoice) =
        every<TextView>(v).map { it.createAccessibilityNodeInfo().isChecked }.indexOf(true)

    @Test
    fun apps() {
        fresh()
        phone()
        val s = Store(ctx)
        val c = open()
        val a = c.get()
        val v = a.window.decorView
        size(v, 1344, 6900)
        rest(6)
        fun cards() = every<TapCard>(v)
        assertEquals(
            listOf("Часы: Выбрать", "Погода: Выбрать", "Курс: Выбрать"),
            cards().map(::plain),
        )
        fun choose(i: Int, name: String) {
            assertTrue(cards()[i].performClick())
            rest(6)
            val d = ShadowDialog.getLatestDialog() as AppSheet
            d.list.performItemClick(View(ctx), names(d).indexOf(name), 0)
            rest(6)
            assertFalse(d.isShowing)
        }
        choose(0, "Часы")
        choose(1, "Яндекс Погода")
        choose(2, "Binance")
        assertEquals(
            listOf("Часы: Часы", "Погода: Яндекс Погода", "Курс: Binance"),
            cards().map(::plain),
        )
        assertEquals(
            listOf("com.google.android.deskclock", "ru.yandex.weatherplugin", "com.binance.dev"),
            Zone.entries.map { s.tap(it)!!.substringBefore('/') },
        )
        shot(a, "app-taps", 2300)
        // Names of two lines make all three cards higher.
        choose(2, "Настройки виджета")
        assertEquals(Taps.COIN, s.tap(Zone.PRICE))
        shot(a, "app-taps-coin", 2300)
        assertEquals(1, cards().map { it.height }.toSet().size)
        // An app that was removed is asked for again.
        gone("ru.yandex.weatherplugin")
        c.pause().resume()
        rest(8)
        assertEquals(
            listOf("Часы: Часы", "Погода: Выбрать", "Курс: Настройки виджета"),
            cards().map(::plain),
        )
        assertNull(started())
    }

    @Test
    fun reach() {
        fresh()
        older("BTC", 1.0)
        older("SOL", 0.1)
        val s = Store(ctx)
        s.keep(Token.of(ctx, "SOL"), Coin(hours.map { it / 10 }, System.currentTimeMillis()))
        val a = open().get()
        val v = a.window.decorView
        size(v, 1344, 6900)
        val bar = every<SoftChoice>(v).single()
        assertEquals(0, tick(bar))
        val say = Say(ctx)
        fun change() = "${s.main.code} ${say.move(s.coin!!.move!!)}"
        val seen = mutableSetOf<String>()
        for ((k, t) in
            listOf(
                Span.WEEK to "7 дней",
                Span.YEAR to "1 год",
                Span.MONTH to "30 дней",
                Span.DAY to "1 день",
            )) {
            assertTrue(word(bar, t).performClick())
            rest(16)
            assertEquals(k, s.reach)
            assertEquals(k.ordinal, tick(bar))
            assertTrue("$k ${change()}", change() in texts(v))
            seen += change()
            if (k == Span.YEAR) shot(a, "app-year")
        }
        assertEquals(4, seen.size)
        word(bar, "30 дней").performClick()
        rest(16)
        assertTrue(find(v, "Solana")!!.performClick())
        rest(16)
        assertEquals(Span.MONTH, s.reach)
        assertTrue(change().startsWith("SOL"))
        assertTrue(change() in texts(v))
        // The designs in the app show the same time.
        assertTrue(
            every<Preview>(v)
                .filter { it.look != Look.GAUGES }
                .all { p ->
                    texts(p)
                        .map { it.replace('\u00A0', ' ') }
                        .let { "· \u206830 д\u2069" in it && say.move(s.coin!!.move!!) in it }
                }
        )
    }

    @Test
    fun placed() {
        fresh()
        older("BTC", 1.0)
        older("SOL", 0.1)
        Store(ctx)
            .keep(Token.of(ctx, "SOL"), Coin(hours.map { it / 10 }, System.currentTimeMillis()))
        val c = open()
        val v = c.get().window.decorView
        size(v, 1344, 6900)
        fun rows() = every<CoinRow>(v)
        fun seen(t: String) =
            generateSequence(word(v, t) as View) { it.parent as? View }
                .takeWhile { it !== v }
                .all { it.visibility == View.VISIBLE }
        assertTrue(rows().isEmpty())
        assertFalse(seen("На главном экране"))
        val m = Shadows.shadowOf(AppWidgetManager.getInstance(ctx))
        val (one, two) =
            listOf(ClockWidget::class.java, HorizonWidget::class.java).map {
                m.createWidget(it, R.layout.widget)
            }
        Store(ctx, two).own = Token.of(ctx, "SOL")
        c.pause().resume()
        rest(8)
        assertTrue(seen("На главном экране"))
        assertEquals(
            listOf("Циферблат, BTC · 1 день", "Горизонт, SOL · 1 день"),
            rows().map(::plain),
        )
        // The time in the app holds for both, until one gets its own.
        word(every<SoftChoice>(v).single(), "7 дней").performClick()
        rest(8)
        assertEquals(
            listOf("Циферблат, BTC · 7 дней", "Горизонт, SOL · 7 дней"),
            rows().map(::plain),
        )
        shot(c.get(), "app-placed", 2300)
        rows()[1].performClick()
        rest(6)
        val d = ShadowDialog.getLatestDialog() as CoinSheet
        sheet(d, "coins-widget")
        val bar = every<SoftChoice>(d.window!!.decorView).single()
        assertEquals(1, tick(bar))
        word(bar, "1 год").performClick()
        rest(8)
        assertTrue(d.isShowing)
        assertEquals(Span.YEAR, Store(ctx, two).ownReach)
        assertNull(Store(ctx, one).ownReach)
        assertEquals(Span.WEEK, Store(ctx).reach)
        assertEquals(
            listOf("Циферблат, BTC · 7 дней", "Горизонт, SOL · 1 год"),
            rows().map(::plain),
        )
        sheet(d, "coins-widget-year")
        d.list.performItemClick(View(ctx), 0, 0)
        rest(8)
        assertFalse(d.isShowing)
        assertNull(Store(ctx, two).own)
        assertEquals(
            listOf("Циферблат, BTC · 7 дней", "Горизонт, BTC · 1 год"),
            rows().map(::plain),
        )
        // Back to the time of the app: from then on it follows again.
        rows()[1].performClick()
        rest(6)
        val e = ShadowDialog.getLatestDialog() as CoinSheet
        word(every<SoftChoice>(e.window!!.decorView).single(), "7 дней").performClick()
        rest(6)
        e.dismiss()
        assertNull(Store(ctx, two).ownReach)
        word(every<SoftChoice>(v).single(), "30 дней").performClick()
        rest(8)
        assertEquals(
            listOf("Циферблат, BTC · 30 дней", "Горизонт, BTC · 30 дней"),
            rows().map(::plain),
        )
    }
}

/** The app and its sheets in all languages. */
abstract class ScreenWordsTest(private val part: Int) : Phone() {
    /** Nothing is cut in any language, on a wide and on a narrow phone. */
    @Test
    fun tongues() {
        phone()
        fresh()
        val s = Store(ctx)
        s.tap(Zone.CLOCK, "com.google.android.deskclock/com.google.android.deskclock.Main")
        s.tap(Zone.PRICE, Taps.COIN)
        val m = Shadows.shadowOf(AppWidgetManager.getInstance(ctx))
        val id = m.createWidget(PagesWidget::class.java, R.layout.widget)
        val a = open()
        val v = a.get().window.decorView
        ctx.resources
            .getStringArray(R.array.tongues)
            .map { it.substringBefore('|') }
            .filterIndexed { i, _ -> i % 4 == part }
            .forEachIndexed { i, tag ->
                for (wide in listOf(448, 360)) {
                    val (l, r) = tag.split('-').let { it[0] to it.getOrNull(1) }
                    RuntimeEnvironment.setQualifiers(
                        "+$l${if (r != null) "-r$r" else ""}-w${wide}dp"
                    )
                    a.configurationChange(ctx.resources.configuration)
                    rest(5)
                    size(v, wide * 3, 7500)
                    rest(1)
                    assertTrue("$tag $wide", speak(tag).getString(R.string.touch) in texts(v))
                    whole(v, "$tag $wide")
                    if (wide == 360 && i % 4 == 0) shot(a.get(), "app-$tag-360", 2500)
                    for (d in
                        listOf(
                            CoinSheet(a.get(), s.mood, s.main, s.main, Span.MONTH) {},
                            CoinSheet.of(a.get(), id, "x"),
                            AppSheet(a.get(), s, Zone.PRICE) {},
                            CitySheet(a.get(), s.mood, Store(ctx, id)) {},
                        )) {
                        d.show()
                        rest(2)
                        val x = d.window!!.decorView
                        size(x, wide * 3, 2991)
                        whole(x, "$tag $wide sheet")
                        d.dismiss()
                    }
                }
            }
    }
}

@RunWith(RobolectricTestRunner::class) class ScreenWordsATest : ScreenWordsTest(0)

@RunWith(RobolectricTestRunner::class) class ScreenWordsBTest : ScreenWordsTest(1)

@RunWith(RobolectricTestRunner::class) class ScreenWordsCTest : ScreenWordsTest(2)

@RunWith(RobolectricTestRunner::class) class ScreenWordsDTest : ScreenWordsTest(3)
