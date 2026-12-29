package app.softclock

import android.graphics.drawable.*
import android.view.*
import android.widget.*
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*

/**
 * 21:59 becomes 22:00, and the price and the temperature change: frame by frame, with the animators
 * of Android itself. FILM_STEP: milliseconds between two pictures. FILM_THEMES: names of themes,
 * for a film of them all; a minus in front means the light side. FILM_SIZE: one of the sizes in
 * Base. FILM_CODE: the weather. FILM_LEAD: pictures before the minute. FILM_FALL: the price falls
 * instead of rising.
 */
abstract class FilmTest(private val k: Look, private val turned: Set<String>) : Base() {
    private fun env(n: String) = System.getenv("FILM_$n")

    @Test
    fun film() {
        for (n in (env("THEMES") ?: "coal").split(',')) {
            Store(ctx).apply {
                theme = Theme.all.first { it.id == n.trimStart('-') }
                pale = n[0] == '-'
            }
            film(if (env("THEMES") == null) "$k" else "$k-$n")
        }
    }

    private fun film(to: String) {
        val (x, y) = sizes.getValue(env("SIZE") ?: "wide")
        val step = env("STEP")?.toLong() ?: 80L
        val s = Store(ctx)
        val t = now + 18 * 60000
        env("CODE")?.let { w.getJSONObject("current").put("weather_code", it.toInt()) }
        w.getJSONObject("current").put("time", t / 1000)
        s.weather = Weather.of(w, t, "Нью-Йорк")
        val (from, last) =
            listOf(hours, hours.dropLast(1) + 49711.0).let {
                if (env("FALL") == null) it else it.reversed()
            }
        s.coin = Coin(from, t)
        val shown = JSONObject()
        val a = Host(face(k, x, y, t, shown).whole(), x, y)
        var n = 0
        var at = 60000L - 1000L * (env("LEAD")?.toInt() ?: 0) * step / 1000
        a.live()
        fun shot() {
            hands(a.view, t, at / 1000f)
            save(a.photo(), "film-$to-%03d".format(n++))
        }
        shot()
        while (at < 60000) {
            a.pass(step.toInt(), step)
            at += step
            shot()
        }
        // The numbers come with the minute.
        w.getJSONObject("current")
            .put("temperature_2m", w.getJSONObject("current").getDouble("temperature_2m") + 1.2)
        s.weather = Weather.of(w, t + 60000, "Нью-Йорк")
        s.coin = Coin(last, t + 60000)
        a.send(face(k, x, y, t + 60000, shown).news())
        assertEquals(turned, a.moving)
        for (i in 1..(2400 / step).toInt()) {
            a.pass(step.toInt(), step)
            at += step
            shot()
        }
        // In the end the widget looks like one that was drawn anew.
        a.pass(1000)
        assertEquals(emptySet<String>(), a.moving)
        val b = Host(face(k, x, y, t + 60000).whole(), x, y)
        for (h in listOf(a, b)) {
            h.calm()
            hands(h.view, t, 1f)
        }
        same("end-$to", picture(a.view, x, y), picture(b.view, x, y))
    }
}

/** 47 to 48 degrees, -1.6 to +0.1 percent, 48 894 to 49 711 dollars: only these characters roll. */
private val NEW = setOf("t2", "c1", "c3", "c4", "glow")
private val PRICE = setOf("q2", "q3", "q4", "q6")

@RunWith(RobolectricTestRunner::class)
class FilmDialTest : FilmTest(Look.DIAL, setOf("d1", "d2", "d3", "arc", "glint") + NEW + PRICE)

@RunWith(RobolectricTestRunner::class)
class FilmPagesTest : FilmTest(Look.PAGES, setOf("hhl", "mml", "p1", "p2", "p3", "p4") + NEW)

@RunWith(RobolectricTestRunner::class)
class FilmGaugesTest :
    FilmTest(Look.GAUGES, setOf("glint", "ring", "arc1", "arc2", "range") + NEW + PRICE)

@RunWith(RobolectricTestRunner::class)
class FilmHorizonTest : FilmTest(Look.HORIZON, setOf("h2", "m1", "m2", "ridge") + NEW + PRICE)
