package app.softclock

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.*
import android.view.*
import android.widget.*
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.shadows.ShadowLooper

/**
 * The choice of the coin: the list, the prices of all sizes, the search, and a widget with a coin
 * of its own.
 */
@RunWith(RobolectricTestRunner::class)
class CoinTest : Base() {
    private fun token(c: String) = Token.of(ctx, c).also { assertEquals(c, it.code) }

    /** The curve of the day of bitcoin at another height. */
    private fun at(price: Double) = Coin(hours.map { it / hours.last() * price }, now)

    @Test
    fun list() {
        val all = Token.all(ctx)
        assertTrue("${all.size}", all.size > 250)
        assertEquals(all.size, all.map { it.code }.toSet().size)
        assertEquals("BTC", all[0].code)
        for (t in all) {
            assertTrue(
                t.code,
                t.name.isNotBlank() && t.pair.isNotEmpty() && t.code.matches(Regex("[A-Z0-9]+")),
            )
        }
        val signs = all.filter { it.sign(ctx) != null }
        println("coins ${all.size}, with a symbol ${signs.size}")
        assertTrue(signs.size > 150)
        // All symbols on one sheet, to look at.
        val m = Store(ctx).mood
        val u = 2f
        val disc = ListRow.disc(m, u)
        val n = 20
        val list = all.take(60) + all.drop(60).filter { it.sign(ctx) != null }
        val b =
            Bitmap.createBitmap(
                (n * 58 * u).toInt(),
                ((list.size + n - 1) / n * 74 * u).toInt(),
                Bitmap.Config.ARGB_8888,
            )
        val c = Canvas(b)
        c.drawColor(m.base)
        list.forEachIndexed { i, t ->
            val x = (i % n * 58 + 29) * u
            val y = (i / n * 74 + 29) * u
            c.drawBitmap(disc, x - disc.width / 2, y - disc.height / 2, null)
            Soft.sign(c, t.sign(ctx), t.code, x, y, 23 * u, m.ink)
            c.drawText(
                t.code,
                x,
                y + 34 * u,
                Soft.text(10 * u, m.soft).apply { textAlign = Paint.Align.CENTER },
            )
        }
        save(b, "signs")
    }

    @Test
    fun prices() {
        val want =
            mapOf(
                87512.4 to "87\u00A0512\u00A0$",
                3421.5 to "3422\u00A0$",
                999.996 to "1000\u00A0$",
                142.35 to "142,35\u00A0$",
                1.0 to "1,00\u00A0$",
                0.99996 to "1,00\u00A0$",
                0.7341 to "0,7341\u00A0$",
                0.12345 to "0,1235\u00A0$",
                0.05 to "0,05000\u00A0$",
                0.0012345 to "0,00123\u00A0$",
                0.00000794 to "0,00000794\u00A0$",
                5.242e-8 to "0,0000000524\u00A0$",
            )
        val s = Say(ctx)
        for ((v, t) in want) {
            println("$v ${s.price(v)} ${s.figure(v)}")
            assertEquals(t.replace("\u00A0", ""), s.price(v).replace("\u00A0", ""))
            assertEquals(s.price(v).filter { it.isDigit() }, s.figure(v).filter { it.isDigit() })
        }
        for (tag in listOf("en", "de", "ar", "hi", "tr", "ja")) {
            val x = Say(speak(tag))
            println("$tag " + want.keys.joinToString(" | ") { x.price(it) })
            for (v in want.keys) assertEquals(
                "$tag $v",
                x.figure(v).filter { it.isDigit() },
                x.price(v).filter { it.isDigit() },
            )
        }
        assertEquals("$0.1235", Say(speak("en")).price(0.12345))
        assertEquals("0,1235\u00A0$", Say(speak("de")).price(0.12345))
    }

    /**
     * Hours without a trade keep the price before them; a clock that runs wrong does not hide the
     * last price.
     */
    @Test
    fun gaps() {
        val h = now / 3600000 * 3600 + 3600
        fun c(vararg p: Pair<Int, Double>) =
            p.map { (t, v) -> Candle(h - t * 3600L, v, v, v) }.sortedBy { it.end }
        val d = Feed.day(c(30 to 1.0, 20 to 2.0, 3 to 3.0), now).line
        assertEquals(25, d.size)
        assertEquals(1.0, d[0], 0.0)
        assertEquals(1.0, d[3], 0.0)
        assertEquals(2.0, d[4], 0.0)
        assertEquals(3.0, d[21], 0.0)
        assertEquals(3.0, d.last(), 0.0)
        val fresh = Feed.day(c(2 to 5.0, 1 to 6.0, 0 to 7.0), now).line
        assertEquals(5.0, fresh[0], 0.0)
        assertEquals(7.0, fresh.last(), 0.0)
        assertEquals(7.0, Feed.day(c(2 to 5.0, 1 to 6.0, 0 to 7.0), now - 5 * 3600000).price, 0.0)
        val full = JSONArray(res("price.json"))
        val list = Feed.read(full, 1, now)!!
        val x = Feed.day(list, list.last().end * 1000 - 3540000)
        assertEquals(hours, x.line)
        assertNull(Feed.read(full, 1, list.last().end * 1000 + 3 * 86400000L))
        assertNull(Feed.read(JSONArray(), 1, now))
        // The limits are those of the last 24 candles, wider than the prices at the full hours.
        val rows = List(24) { full.getJSONArray(full.length() - 1 - it) }
        assertEquals(minOf(rows.minOf { it.getDouble(3) }, hours[0]), x.low, 0.0)
        assertEquals(maxOf(rows.maxOf { it.getDouble(2) }, hours[0]), x.high, 0.0)
        assertTrue(x.low < hours.min() && x.high > hours.max())
        // The numbers come as words: time, first, highest, lowest, last.
        val k =
            Feed.read(
                JSONArray(
                    """[[7200,"3.0","9.0","2.0","4.0","0","0",1],[3600,"5.0","6.5","1.5","3.0","0","0",1]]"""
                ),
                1,
            )!!
        assertEquals(listOf(7200L, 10800L), k.map { it.end })
        assertEquals(listOf(1.5, 2.0), k.map { it.low })
        assertEquals(listOf(6.5, 9.0), k.map { it.high })
        assertEquals(listOf(3.0, 4.0), k.map { it.last })
        // They are kept with the price; what an older version of the app kept has none, and then
        // the line gives them.
        val s = Store(ctx)
        s.coin = x
        assertEquals(x.low, Store(ctx).coin!!.low, 0.0)
        assertEquals(x.high, Store(ctx).coin!!.high, 0.0)
        ctx.getSharedPreferences("store", 0)
            .edit()
            .putString("coin", """{"hours":[1,3,2],"at":5}""")
            .commit()
        Store(ctx).coin!!.let {
            assertEquals(1.0, it.low, 0.0)
            assertEquals(3.0, it.high, 0.0)
            assertEquals(2.0, it.price, 0.0)
            assertEquals(5L, it.at)
        }
    }

    @Test
    fun search() {
        val f = Finder(Token.all(ctx), "Биткоин")
        fun top(q: String) = f.find(q).firstOrNull()?.code
        for ((q, c) in
            mapOf(
                "btc" to "BTC",
                "Биткоин" to "BTC",
                "эфир" to "ETH",
                "ethereum" to "ETH",
                "ether" to "ETH",
                " SOL " to "SOL",
                "солана" to "SOL",
                "кардано" to "ADA",
                "рипл" to "XRP",
                "доги" to "DOGE",
                "doge" to "DOGE",
                "лайткоин" to "LTC",
                "трон" to "TRX",
                "монеро" to "XMR",
                "тон" to "TON",
                "matic" to "POL",
                "полкадот" to "DOT",
                "шиба" to "SHIB",
                "золото" to "PAXG",
                "аваланч" to "AVAX",
                "сui" to "SUI",
                "зззз" to null,
            )) assertEquals(q, c, top(q))
        assertEquals(Token.all(ctx).size, f.find("  ").size)
        assertTrue(f.find("coin").size in 3..40)
    }

    /** Every design in every size with prices of all lengths. */
    private fun looks(k: Look) {
        val s = Store(ctx)
        s.fahrenheit = false
        for ((c, p) in
            listOf(
                "ETH" to 3421.56,
                "SOL" to 142.35,
                "DOGE" to 0.12344,
                "SHIB" to 0.00000794,
                "FARTCOIN" to 0.4321,
            )) {
            val t = token(c)
            s.main = t
            s.coin = at(p)
            for ((n, x) in sizes) check(
                show(
                    "coin-${k.name.lowercase()}-$c-$n"
                        .takeIf { n in listOf("wide", "small", "flat", "least") },
                    k,
                    x.first,
                    x.second,
                ),
                "$k $c $n",
            )
        }
        assertEquals("", bad.joinToString("\n"))
    }

    @Test fun dial() = looks(Look.DIAL)

    @Test fun pages() = looks(Look.PAGES)

    @Test fun gauges() = looks(Look.GAUGES)

    @Test fun horizon() = looks(Look.HORIZON)

    private fun texts(v: View): List<String> =
        if (v is TextView) listOf(v.text.toString())
        else if (v is ViewGroup) (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else emptyList()

    /**
     * Two widgets of one design: one follows the app, the other keeps its own coin, chosen in the
     * sheet that the home screen opens.
     */
    @Test
    fun own() {
        val m = Shadows.shadowOf(AppWidgetManager.getInstance(ctx))
        val a = m.createWidget(ClockWidget::class.java, R.layout.widget)
        val b = m.createWidget(ClockWidget::class.java, R.layout.widget)
        val t = System.currentTimeMillis()
        val s = Store(ctx)
        s.main = token("BTC")
        s.keep(token("BTC"), Coin(hours, t))
        s.keep(token("ETH"), Coin(hours.map { it / 14 }, t))
        s.keep(token("SOL"), Coin(hours.map { it / 400 }, t))
        assertEquals(listOf("BTC"), Widgets.watched(ctx).keys.map { it.code })
        Widgets.drawAll(ctx)
        val act =
            Robolectric.buildActivity(
                    CoinActivity::class.java,
                    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, b),
                )
                .create()
                .start()
                .resume()
                .get()
        val sheet = act.sheet!!
        assertTrue(sheet.isShowing)
        assertEquals(Token.all(ctx).size + 1, sheet.list.adapter.count)
        assertNull(sheet.list.adapter.getItem(0))
        sheet.field.setText("эфир")
        assertEquals("ETH", (sheet.list.adapter.getItem(0) as Token).code)
        sheet.list.performItemClick(View(ctx), 0, 0)
        ShadowLooper.idleMainLooper()
        assertFalse(sheet.isShowing)
        assertTrue(act.isFinishing)
        assertEquals(android.app.Activity.RESULT_OK, Shadows.shadowOf(act).resultCode)
        assertEquals("ETH", Store(ctx, b).token.code)
        assertEquals("BTC", Store(ctx, a).token.code)
        assertEquals(setOf("BTC", "ETH"), Widgets.watched(ctx).keys.map { it.code }.toSet())
        val pa = Say(ctx).price(hours.last())
        val pb = Say(ctx).price(hours.last() / 14)
        Thread.sleep(500)
        Widgets.drawAll(ctx) // The test library knows only whole updates.
        fun price(id: Int) = m.getViewFor(id).findViewById<View>(R.id.price).contentDescription
        assertEquals(pb, price(b))
        assertEquals("−1,6%", m.getViewFor(b).findViewById<View>(R.id.move).contentDescription)
        assertTrue("ETH" in texts(m.getViewFor(b)))
        assertEquals(pa, price(a))
        // Another coin in the app: only the widget without one of its own changes.
        s.main = token("SOL")
        Widgets.drawAll(ctx)
        assertEquals(Say(ctx).price(hours.last() / 400), price(a))
        assertEquals(pb, price(b))
        // Back to that of the app, and gone.
        Store(ctx, b).own = null
        Widgets.drawAll(ctx)
        assertEquals(Say(ctx).price(hours.last() / 400), price(b))
        Store(ctx, b).own = token("ETH")
        s.forget(b)
        assertEquals("SOL", Store(ctx, b).token.code)
    }
}
