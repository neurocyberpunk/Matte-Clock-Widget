package app.softclock

import android.graphics.*
import android.graphics.drawable.*
import android.view.*
import java.time.Duration
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.shadows.*

/**
 * Every kind of weather by day and by night, with all that moves in it some seconds after it began,
 * and grounds that let the wallpaper through. SKY_THEMES: names of themes, a minus in front means
 * the light side. SKY_SIZE: one of the sizes in Base. SKY_CODES: only these kinds.
 */
abstract class SkyTest(private val k: Look) : Base() {
    @Test
    fun skies() {
        val noon = now - 9 * 3600000 - 25 * 60000
        val s = Store(ctx)
        s.fahrenheit = false
        val (x, y) = sizes.getValue(System.getenv("SKY_SIZE") ?: "wide")
        val codes =
            System.getenv("SKY_CODES")?.split(',')?.map { it.toInt() }
                ?: listOf(0, 2, 3, 45, 53, 61, 65, 73, 95)
        for (n in (System.getenv("SKY_THEMES") ?: "coal").split(',')) {
            s.theme = Theme.all.first { it.id == n.trimStart('-') }
            s.pale = n[0] == '-'
            for ((day, at) in listOf("day" to noon, "night" to now)) for (c in codes) {
                w.getJSONObject("current").put("weather_code", c).put("time", at / 1000)
                s.weather = Weather.of(w, at, "Санкт-Петербург")
                s.coin = Coin(hours, at)
                val a = Host(face(k, x, y, at).whole(), x, y)
                a.live()
                a.photo()
                a.pass(3700, 100)
                hands(a.view, at)
                save(
                    a.photo(),
                    "sky-${k.name.lowercase()}-${if (n == "coal") "" else "$n-"}$day-${"%02d".format(c)}",
                )
                whole(a.view, "$k $day $c")
            }
        }
    }

    @Test
    fun clear() {
        val s = Store(ctx)
        for (p in listOf(false, true)) {
            s.pale = p
            s.clear = 60
            show("clear-${k.name.lowercase()}-${if (p) "light" else "dark"}", k, 400, 210)
        }
    }
}

@RunWith(RobolectricTestRunner::class) class SkyDialTest : SkyTest(Look.DIAL)

@RunWith(RobolectricTestRunner::class) class SkyPagesTest : SkyTest(Look.PAGES)

@RunWith(RobolectricTestRunner::class) class SkyGaugesTest : SkyTest(Look.GAUGES)

@RunWith(RobolectricTestRunner::class) class SkyHorizonTest : SkyTest(Look.HORIZON)

/** No part of a weather icon moves out of its frame: it would be cut off there. */
@RunWith(RobolectricTestRunner::class)
class SkyFrameTest : Base() {
    @Test
    fun frames() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(10))
        val size = 144
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val all =
            R.drawable::class
                .java
                .fields
                .filter { it.name.startsWith("sky_") }
                .map { it.name to ctx.getDrawable(it.getInt(null)) }
                .filter { it.second is AnimatedVectorDrawable }
        assertEquals(13, all.size)
        for ((n, d) in all) {
            Host.start(d as AnimatedVectorDrawable)
            d.setBounds(0, 0, size, size)
            var far = 0
            repeat(75) {
                b.eraseColor(0)
                d.draw(c)
                far =
                    maxOf(
                        far,
                        (0 until size).maxOf { i ->
                            listOf(
                                    b.getPixel(i, 0),
                                    b.getPixel(i, size - 1),
                                    b.getPixel(0, i),
                                    b.getPixel(size - 1, i),
                                )
                                .maxOf(Color::alpha)
                        },
                    )
                ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(100))
            }
            assertTrue("$n is cut off: $far", far < 40)
            d.stop()
        }
    }
}
