package app.softclock

import android.graphics.*
import android.view.*
import android.widget.*
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*

/** The time of a chart: a day, a week, a month or a year. */
@RunWith(RobolectricTestRunner::class)
class SpanTest : Base() {
    private val btc
        get() = Token.of(ctx, "BTC")

    private val hour = 3600L
    private val day = 86400L

    private fun c(p: List<Pair<Long, Double>>) =
        p.sortedBy { it.first }.map { (t, v) -> Candle(t, v, v, v) }

    private fun c(vararg p: Pair<Long, Double>) = c(p.toList())

    /**
     * Older prices on even steps: gaps keep the price before them, the candle that runs is left
     * out, and no more is kept than the line needs.
     */
    @Test
    fun grid() {
        val z = 1800000000L / day * day // Midnight. The candle that runs closes an hour later.
        val p =
            Feed.past(
                c(
                    (1..30L)
                        .filter { it !in 4..6 }
                        .map { z + hour - (30 - it) * hour to it.toDouble() }
                ),
                Span.WEEK,
                5,
            )!!
        assertEquals(5, p.at)
        assertEquals(29, p.list.size)
        assertEquals(z - 28 * hour, p.from)
        assertEquals(listOf(1.0, 2.0, 3.0, 3.0, 3.0, 3.0, 7.0, 8.0), p.list.take(8))
        assertEquals(29.0, p.list.last(), 0.0)
        assertEquals(
            169,
            Feed.past(c((0..400L).map { z - it * hour to it.toDouble() }), Span.WEEK, 5)!!.list.size,
        )
        // From candles of an hour to steps of six, as for a month.
        val m =
            Feed.past(
                c((0..719L).map { z + 2 * hour - it * hour to it.toDouble() }),
                Span.MONTH,
                5,
            )!!
        assertEquals(0, m.from % (6 * hour))
        assertEquals(120, m.list.size)
        assertEquals(2.0, m.list.last(), 0.0)
        assertEquals(8.0, m.list[m.list.size - 2], 0.0)
        // Too young: only the candle that runs.
        assertNull(Feed.past(c(z + day to 1.0), Span.YEAR, 5))
        assertNull(Feed.past(c(z + hour to 1.0), Span.WEEK, 5))
        // A coin that nobody traded for a day keeps its last price.
        val old = Feed.past(c(z - 50 * hour to 1.0, z - 26 * hour to 2.0), Span.WEEK, 5)!!
        assertEquals(24, old.list.size)
        assertEquals(z - 27 * hour, old.from + 23 * hour)
    }

    /**
     * The first price is the one from so long ago, the last one is the newest; the limits know also
     * what lies between the steps.
     */
    @Test
    fun line() {
        val at = 1800000000L
        val now = Coin(List(25) { 100.0 + it }, at * 1000)
        for (k in listOf(Span.WEEK, Span.MONTH, Span.YEAR)) {
            val n = k.hours / k.candle + 1
            val from = at / 3600 / k.candle * 3600 * k.candle - (n - 1) * k.candle * hour
            val x = Past(from, k.candle, List(n) { it.toDouble() }, 5).line(now, k)
            assertEquals("$k", k.steps + 1, x.line.size)
            assertEquals("$k", 0.0, x.line[0], 1.0)
            assertEquals("$k", 124.0, x.price, 0.0)
            assertEquals(at * 1000, x.at)
            assertEquals("$k", max(n - 1.0, 124.0), x.high, 1.0)
            assertTrue("$k ${x.low}", x.low <= 1)
            assertTrue("$k rises", x.line.dropLast(1).zipWithNext().all { (a, b) -> b > a })
            // One high price between two steps counts for the limit.
            val peak =
                Past(from, k.candle, List(n) { if (it == n - 3) 999.0 else 50.0 }, 5).line(now, k)
            assertEquals("$k", 999.0, peak.high, 0.0)
            assertEquals("$k", 50.0, peak.low, 0.0)
            // Half as old as the line is long: it reaches back as far as there are prices.
            val half =
                Past(at - k.hours * 1800L, k.candle, List(n / 2) { 10.0 + it }, 5).line(now, k)
            assertEquals("$k", 10.0, half.line[0], 0.0)
            assertEquals("$k", k.steps + 1, half.line.size)
            // Three candles: three steps, none of them invented.
            val few =
                Past(at - 3 * k.candle * hour, k.candle, listOf(7.0, 8.0, 9.0), 5).line(now, k)
            assertEquals("$k", listOf(7.0, 8.0, 9.0, 124.0), few.line)
            // Younger than one step: the line of the day is all there is.
            assertSame(now, Past(at - k.candle * hour / 2, k.candle, listOf(7.0), 5).line(now, k))
        }
    }

    private fun max(a: Double, b: Double) = kotlin.math.max(a, b)

    /**
     * With a year of prices: each line begins with the price of that day in the list of the
     * exchange.
     */
    @Test
    fun real() {
        history()
        val s = Store(ctx)
        val all = Feed.read(JSONArray(res("price-24.json")), 24)!!
        val byDay = all.associate { it.end / day to it.last }
        val byHour = Feed.read(JSONArray(res("price.json")), 1)!!
        for (k in Span.entries) {
            s.reach = k
            val x = s.coin!!
            println(
                "$k ${x.line.size} from ${x.line[0]} to ${x.price}, ${x.low} to ${x.high}, ${Say(ctx).move(x.move!!)}"
            )
            assertEquals(hours.last(), x.price, 0.0)
            assertEquals(k.steps + 1, x.line.size)
            assertTrue(x.low <= x.line.min() && x.high >= x.line.max())
        }
        fun near(t: Long) = byHour.minBy { kotlin.math.abs(it.end - t) }.last
        assertEquals(near(now / 1000 - 7 * day), s.coin(btc, Span.WEEK)!!.line[0], 0.0)
        s.coin(btc, Span.MONTH)!!.line[0].let { a ->
            val d = (now / 1000 - 30 * day) / day
            assertTrue(
                "$a",
                a in listOf(d, d + 1).map { byDay[it]!! }.let { it.min() * 0.97..it.max() * 1.03 },
            )
        }
        val d = (now / 1000 - 365 * day)
        assertEquals(byDay[(d + day / 2) / day]!!, s.coin(btc, Span.YEAR)!!.line[0], 0.0)
        val year = all.filter { it.end > d }
        val x = s.coin(btc, Span.YEAR)!!
        assertEquals(year.maxOf { it.high }, x.high, 0.0)
        assertEquals(year.minOf { it.low }, x.low, 0.0)
        assertTrue(x.high > x.line.max() && x.low < x.line.min())
        // What lies within a longer time lies between its limits too.
        for ((a, b) in Span.entries.zipWithNext()) {
            assertTrue(
                "$a $b",
                s.coin(btc, b)!!.low <= s.coin(btc, a)!!.low &&
                    s.coin(btc, b)!!.high >= s.coin(btc, a)!!.high,
            )
        }
    }

    /** What the app keeps: the choice, for all and for one widget, and the prices of each time. */
    @Test
    fun store() {
        val s = Store(ctx)
        assertEquals(Span.DAY, s.reach)
        assertEquals(Span.DAY, s.span)
        val seven = Store(ctx, 7)
        assertNull(seven.ownReach)
        s.reach = Span.MONTH
        assertEquals(Span.MONTH, seven.span)
        seven.ownReach = Span.YEAR
        assertEquals(Span.YEAR, seven.span)
        assertEquals(Span.MONTH, s.span)
        assertEquals(Span.MONTH, Store(ctx, 8).span)
        // Before the older prices are here: the price without a line.
        assertEquals(listOf(hours.last()), s.coin!!.line)
        assertNull(s.coin!!.move)
        assertEquals(hours.last(), seven.coin!!.price, 0.0)
        assertEquals(25, s.coin(btc)!!.line.size)
        history()
        assertEquals(31, s.coin!!.line.size)
        assertEquals(53, seven.coin!!.line.size)
        assertSame(s.coin, s.coin)
        val old = s.coin!!
        // A new price: the line ends with it, though the older prices are the same.
        s.coin = Coin(hours.drop(1) + 77777.0, now + 900000)
        assertEquals(77777.0, s.coin!!.price, 0.0)
        assertEquals(77777.0, s.coin!!.high, 0.0)
        assertEquals(now + 900000, s.coin!!.at)
        assertNotSame(old, s.coin)
        assertEquals(77777.0, seven.coin!!.price, 0.0)
        // What nothing shows any more goes; what is shown stays.
        val p = ctx.getSharedPreferences("store", 0)
        fun past() = p.all.keys.filter { it.startsWith("past-") }.toSet()
        assertEquals(setOf("past-BTC-WEEK", "past-BTC-MONTH", "past-BTC-YEAR"), past())
        val shown = mapOf(btc to setOf(Span.DAY, Span.YEAR))
        s.tidy(shown, now + 3 * 3600000)
        assertEquals(3, past().size)
        s.tidy(shown, now + 3 * 3600000 + 1)
        assertEquals(setOf("past-BTC-MONTH", "past-BTC-YEAR"), past())
        s.tidy(shown, now + 7 * 3600000)
        assertEquals(setOf("past-BTC-YEAR"), past())
        s.tidy(shown, now + 99 * 3600000)
        assertEquals(setOf("past-BTC-YEAR"), past())
        assertNotNull(s.coin(btc))
        assertTrue(s.stale(btc, Span.WEEK, now))
        assertFalse(s.stale(btc, Span.YEAR, now))
        assertTrue(s.stale(btc, Span.YEAR, now + 13 * 3600000))
        assertFalse(s.stale(btc, Span.DAY, now))
        s.forget(7)
        assertNull(seven.ownReach)
        assertEquals(Span.MONTH, seven.span)
    }

    /**
     * The names of the times in every language: the long ones for the switch, the short ones for
     * the widgets.
     */
    @Test
    fun names() {
        for (line in ctx.resources.getStringArray(R.array.tongues)) {
            val tag = line.substringBefore('|')
            val s = Say(speak(tag))
            val long = Span.entries.map { s.span(it) }
            val short = Span.entries.map { s.span(it, true) }
            println("$tag | ${long.joinToString()} | ${short.joinToString()}")
            for (l in listOf(long, short)) {
                assertEquals("$tag $l", 4, l.toSet().size)
                assertTrue(
                    "$tag $l",
                    "7" in l[1] &&
                        "30" in l[2] &&
                        l.all { x -> x.all { !it.isDigit() || it in '0'..'9' } },
                )
            }
            assertTrue("$tag $short", short.all { it.length <= 8 })
        }
    }

    /** Every design in every size with every time, and with the price alone. */
    private fun looks(k: Look) {
        history()
        val s = Store(ctx)
        s.fahrenheit = false
        for (x in Span.entries) {
            s.reach = x
            for ((n, z) in sizes) check(
                show(
                    "span-${k.name.lowercase()}-$n-$x"
                        .takeIf { n in listOf("large", "wide", "flat", "small") },
                    k,
                    z.first,
                    z.second,
                ),
                "$k $x $n",
            )
        }
        s.tidy(emptyMap(), Long.MAX_VALUE)
        for ((n, z) in sizes) check(
            show(
                "span-${k.name.lowercase()}-$n-ALONE"
                    .takeIf { n in listOf("large", "wide", "flat", "small") },
                k,
                z.first,
                z.second,
            ),
            "$k alone $n",
        )
        assertEquals("", bad.joinToString("\n"))
    }

    @Test fun dial() = looks(Look.DIAL)

    @Test fun pages() = looks(Look.PAGES)

    @Test fun gauges() = looks(Look.GAUGES)

    @Test fun horizon() = looks(Look.HORIZON)
}
