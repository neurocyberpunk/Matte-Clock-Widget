package app.softclock

import android.view.*
import android.widget.*
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*

/**
 * The minutes and new numbers on a widget that stands, as the phone does it: only what changed may
 * move, and it moves once.
 */
abstract class TurnTest(private val k: Look) : Base() {
    /** The boxes that a minute moves, by the digits that change. */
    private fun wanted(k: Look, old: String, new: String): Set<String> {
        val d = new.indices.filter { old[it] != new[it] }
        val m = new.substring(2).toInt()
        return when (k) {
            Look.DIAL -> d.map { "d$it" } + listOf("arc", "glint")
            Look.PAGES -> d.map { if (it < 2) "hhl" else "mml" }
            Look.HORIZON -> d.map { listOf("h1", "h2", "m1", "m2")[it] }
            Look.GAUGES ->
                listOf("glint") + if (m == 23 || m == 38) listOf("dates") else emptyList()
        }.toSet()
    }

    /**
     * 21:57 to 23:07: the right digits stand, only what changed turns, and the store of the phone
     * does not grow.
     */
    @Test
    fun minutes() {
        val x = 400
        val y = 430
        now += 15 * 60000
        val shown = JSONObject()
        val a = Host(face(k, x, y, now, shown).whole(), x, y)
        var t = now
        val counts = mutableListOf<Int>()
        var most = 0
        assertEquals("at first", emptySet<String>(), a.moving)
        repeat(70) {
            val old = Say(ctx).digits(t)
            t += 60000
            val new = Say(ctx).digits(t)
            a.send(face(k, x, y, t, shown).minute()!!)
            assertEquals("$old $new", wanted(k, old, new), a.moving)
            a.pass(2600, 40)
            assertEquals("$new rests", emptySet<String>(), a.moving)
            if (k == Look.DIAL)
                assertEquals(new.trim(), Ids.TIME.joinToString("") { a.text(it[0]) })
            counts += a.size
            most = maxOf(most, Host.memory(a.kept))
        }
        println(
            "$k actions ${counts[0]} ${counts[2]} ${counts[62]} ${counts.last()}, memory ${most / 1024} KB of ${Host.LIMIT / 1024} KB"
        )
        assertEquals(counts[62], counts.last())
        assertTrue(most < Host.LIMIT * 0.9)
        // The same again: nothing at all happens.
        assertNull(face(k, x, y, t, shown).minute())
        a.send(RemoteViews(ctx.packageName, a.kept.layoutId))
        assertEquals("again", emptySet<String>(), a.moving)
        // After a restart the phone builds the widget from what it kept: the time of the last
        // minute stands there, and nothing plays.
        a.calm()
        hands(a.view, t)
        val b = picture(a.view, x, y)
        a.restart()
        assertEquals("restart", emptySet<String>(), a.moving)
        a.calm()
        hands(a.view, t)
        val c = picture(a.view, x, y)
        same("kept-${k.name.lowercase()}", b, c)
    }

    private val name = k.name.lowercase()

    /**
     * A widget that stands got other numbers: when all has moved it looks like one that was drawn
     * anew, and nothing on it is cut.
     */
    private fun step(a: Host, shown: JSONObject, x: Int, y: Int, what: String, t: Long = now) {
        val s = Store(ctx)
        if (shown.getString("key") == Face.key(ctx, s, t)) fail("$k $what: nobody would notice")
        a.send(face(k, x, y, t, shown).news())
        a.pass(3000, 100)
        assertEquals("$k $what rests", emptySet<String>(), a.moving)
        // What had to go is taken away by a later update, and nothing moves by that.
        val z = t + 5000
        a.send(face(k, x, y, z, shown).news())
        assertEquals("$k $what again", emptySet<String>(), a.moving)
        val b = Host(face(k, x, y, z).whole(), x, y)
        for (h in listOf(a, b)) {
            h.calm()
            hands(h.view, z)
        }
        same("$name-$what", picture(a.view, x, y), picture(b.view, x, y))
        b.close()
        bad.clear()
        check(a.view, "$k $what")
        assertEquals("", bad.joinToString("\n"))
    }

    private fun sky(code: Int, temp: Double, at: Long, name: String = "Нью-Йорк") {
        w.getJSONObject("current")
            .put("weather_code", code)
            .put("temperature_2m", temp)
            .put("time", at / 1000)
        Store(ctx).weather = Weather.of(JSONObject("$w"), at, name)
    }

    /**
     * Three nights in a row, in every size: when the new day has come, its date lies on the widget
     * as on one that was drawn anew. (In 1.3.1 the leaf of the calendar stayed edge-on.)
     */
    @Test
    fun nights() {
        for ((n, z) in sizes) {
            val (x, y) = z
            var t =
                java.util.Calendar.getInstance()
                    .apply {
                        timeInMillis = now
                        set(java.util.Calendar.HOUR_OF_DAY, 23)
                        set(java.util.Calendar.MINUTE, 59)
                        set(java.util.Calendar.SECOND, 0)
                    }
                    .timeInMillis
            val shown = JSONObject()
            val a = Host(face(k, x, y, t, shown).whole(), x, y)
            repeat(3) {
                t += 60000
                face(k, x, y, t, shown).minute()?.let(a::send)
                a.pass(2600, 50)
                assertEquals("$k $n rests", emptySet<String>(), a.moving)
                a.send(face(k, x, y, t + 5000, shown).news())
                a.pass(2600, 50)
                flat(a.view, "$k $n night ${it + 1}")
                val b = Host(face(k, x, y, t + 5000).whole(), x, y)
                for (h in listOf(a, b)) {
                    h.calm()
                    hands(h.view, t + 5000)
                }
                same("$name-$n-night-$it", picture(a.view, x, y), picture(b.view, x, y))
                b.close()
                t += 86340000
                a.send(face(k, x, y, t, shown).news())
                a.pass(2600, 100)
            }
            a.close()
        }
    }

    /**
     * The widget lies on another page of the home screen while the hour changes, and is looked at
     * only later: then it shows the same as one that was drawn anew. (In 1.3.1 the thin digits
     * stayed as they were: 11:53 at 12:03.)
     */
    @Test
    fun unseen() {
        val (x, y) = 400 to 430
        for (h in listOf(8, 9, 12, 19, 23)) {
            var t =
                java.util.Calendar.getInstance()
                    .apply {
                        timeInMillis = now
                        set(java.util.Calendar.HOUR_OF_DAY, h)
                        set(java.util.Calendar.MINUTE, 58)
                        set(java.util.Calendar.SECOND, 0)
                    }
                    .timeInMillis
            val shown = JSONObject()
            val a = Host(face(k, x, y, t, shown).whole(), x, y)
            a.draw()
            for (i in 1..4) {
                t += 60000
                face(k, x, y, t, shown).minute()?.let { a.send(it, false) }
                a.pass(1500, 50)
                a.send(face(k, x, y, t + 5000, shown).news(), false)
                a.pass(1500, 50)
                if (i < 2) continue
                val b = Host(face(k, x, y, t + 5000).whole(), x, y)
                for (z in listOf(a, b)) {
                    z.calm()
                    hands(z.view, t + 5000)
                }
                same("$name-unseen-$h-$i", picture(a.view, x, y), picture(b.view, x, y))
                b.close()
            }
            a.close()
        }
    }

    /** All that can be seen lies flat: nothing stands on its edge or stayed turned. */
    private fun flat(v: View, what: String) {
        if (v.visibility != View.VISIBLE || v.alpha < 0.01f) return
        val id = if (v.id > 0) v.resources.getResourceEntryName(v.id) else "$v"
        assertEquals("$what: $id", 0f, v.rotationX, 0.01f)
        assertEquals("$what: $id", 0f, v.rotationY, 0.01f)
        if (v is ViewGroup) for (i in 0 until v.childCount) flat(v.getChildAt(i), what)
    }

    /**
     * In every size: colder, warmer, other weather, another place, a dearer and a cheaper coin, and
     * back again.
     */
    @Test
    fun news() {
        for ((n, z) in sizes) {
            val (x, y) = z
            val s = Store(ctx)
            s.fahrenheit = false
            sky(0, 9.4, now)
            s.coin = Coin(hours, now)
            val shown = JSONObject()
            val a = Host(face(k, x, y, now, shown).whole(), x, y)
            sky(63, -12.2, now + 1000, "Санкт-Петербург")
            s.coin = Coin(hours.dropLast(1) + 101234.0, now + 1000)
            step(a, shown, x, y, "$n-1")
            sky(95, 4.0, now + 2000, "Рим")
            s.coin = Coin(hours.dropLast(1) + 9876.5, now + 2000)
            step(a, shown, x, y, "$n-2")
            sky(0, 9.4, now)
            s.coin = Coin(hours, now)
            step(a, shown, x, y, "$n-3")
            a.close()
        }
    }

    /** From one coin to another: the flaps, the point between them and the line follow. */
    @Test
    fun coins() {
        val s = Store(ctx)
        fun token(c: String) = Token.of(ctx, c)
        fun at(p: Double) = Coin(hours.map { it / hours.last() * p }, now)
        s.keep(token("SOL"), at(142.35))
        s.keep(token("SHIB"), at(0.00000794))
        val shown = JSONObject()
        val a = Host(face(k, 400, 430, now, shown).whole(), 400, 430)
        for (c in listOf("SOL", "ETH", "BTC", "SHIB", "SOL")) {
            s.main = token(c)
            step(a, shown, 400, 430, "to-$c")
        }
    }

    /** From one time to another, also while the prices are still on their way. */
    @Test
    fun spans() {
        for (n in listOf("large", "wide", "flat")) {
            val (x, y) = sizes.getValue(n)
            val s = Store(ctx)
            s.reach = Span.DAY
            val shown = JSONObject()
            val a = Host(face(k, x, y, now, shown).whole(), x, y)
            s.tidy(emptyMap(), Long.MAX_VALUE)
            s.reach = Span.YEAR
            step(a, shown, x, y, "$n-year-without-prices")
            history()
            step(a, shown, x, y, "$n-year")
            s.reach = Span.WEEK
            step(a, shown, x, y, "$n-week")
            s.reach = Span.DAY
            step(a, shown, x, y, "$n-day")
            a.close()
        }
    }

    /** Nothing is known yet: then the first weather and the first price come. */
    @Test
    fun empty() {
        for ((n, z) in sizes) {
            val (x, y) = z
            val s = Store(ctx)
            s.weather = null
            s.coin = null
            val shown = JSONObject()
            val a = Host(face(k, x, y, now, shown).whole(), x, y)
            whole(a.view, "$k $n empty")
            if (n == "wide") save(a.photo(), "empty-$name")
            val t = now + 60000
            a.send(face(k, x, y, t, shown).minute()!!)
            a.pass(1500, 100)
            sky(2, 21.0, t)
            s.coin = Coin(hours, t)
            step(a, shown, x, y, "$n-first", t)
            a.close()
        }
    }

    /**
     * The largest widgets on this phone: Android takes one only up to a certain size in memory, and
     * both sides of all that turns count.
     */
    @Test
    fun memory() {
        history()
        Store(ctx).reach = Span.MONTH
        for ((x, y) in listOf(448 to 600, 420 to 900)) {
            val s = Store(ctx)
            val shown = JSONObject()
            val a = Host(face(k, x, y, now, shown).whole(), x, y)
            var t = now
            for (i in 1..3) {
                t += 3660000
                sky(listOf(0, 65, 95)[i - 1], 10.0 + i, t)
                s.coin = Coin(hours.dropLast(1) + (50000.0 + i), t)
                a.send(face(k, x, y, t, shown).news())
                a.send(face(k, x, y, t + 60000, shown).minute()!!)
                a.pass(200, 50)
            }
            val most = Host.memory(a.kept)
            println("$k $x x $y: ${most / 1024} KB of ${Host.LIMIT / 1024} KB")
            assertTrue("$k $most", most < Host.LIMIT * 0.9)
            a.close()
        }
    }
}

@RunWith(RobolectricTestRunner::class) class TurnDialTest : TurnTest(Look.DIAL)

@RunWith(RobolectricTestRunner::class) class TurnPagesTest : TurnTest(Look.PAGES)

@RunWith(RobolectricTestRunner::class) class TurnGaugesTest : TurnTest(Look.GAUGES)

@RunWith(RobolectricTestRunner::class) class TurnHorizonTest : TurnTest(Look.HORIZON)
