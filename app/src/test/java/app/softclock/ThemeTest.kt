package app.softclock

import android.graphics.*
import android.view.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*

/** The ten themes: one sheet for each design, dark on the left and light on the right. */
abstract class ThemeTest : Base() {
    protected fun sheet(k: Look, name: String, at: Long, code: Int) {
        w.getJSONObject("current").put("weather_code", code).put("time", at / 1000)
        val s = Store(ctx)
        s.weather = Weather.of(w, at, home)
        s.coin = Coin(hours, at)
        s.fahrenheit = false
        val part = 0.5f
        val u = ctx.resources.displayMetrics.density * part
        val big =
            Bitmap.createBitmap(
                (424 * 2 * u).toInt(),
                (234 * 10 * u).toInt(),
                Bitmap.Config.ARGB_8888,
            )
        val c = Canvas(big)
        c.drawColor(0xFF6D717B.toInt())
        Theme.all.forEachIndexed { i, t ->
            for (p in 0..1) {
                s.theme = t
                s.pale = p == 1
                val v = Host(face(k, 400, 210, at).whole(), 400, 210)
                v.live()
                v.photo()
                v.pass(3300, 100)
                hands(v.view, at)
                val b = v.photo()
                c.save()
                c.translate((12 + p * 424) * u, (12 + i * 234) * u)
                c.scale(part, part)
                c.drawBitmap(b, 0f, 0f, Soft.paint())
                c.restore()
            }
        }
        save(big, name)
        s.theme = Theme.all[0]
    }

    protected val noon
        get() = now - 9 * 3600000 - 25 * 60000
}

@RunWith(RobolectricTestRunner::class)
class ThemeDialTest : ThemeTest() {
    @Test fun dial() = sheet(Look.DIAL, "themes-dial", noon, 2)
}

@RunWith(RobolectricTestRunner::class)
class ThemePagesTest : ThemeTest() {
    @Test fun pages() = sheet(Look.PAGES, "themes-pages", noon, 61)
}

@RunWith(RobolectricTestRunner::class)
class ThemeGaugesTest : ThemeTest() {
    @Test fun gauges() = sheet(Look.GAUGES, "themes-gauges", noon, 0)
}

@RunWith(RobolectricTestRunner::class)
class ThemeHorizonTest : ThemeTest() {
    @Test fun horizon() = sheet(Look.HORIZON, "themes-horizon", noon, 2)
}

@RunWith(RobolectricTestRunner::class)
class ThemeNightTest : ThemeTest() {
    @Test fun night() = sheet(Look.HORIZON, "themes-night", now, 0)
}
