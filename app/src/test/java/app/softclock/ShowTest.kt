package app.softclock

import android.Manifest.permission.*
import android.view.*
import android.widget.*
import java.io.File
import java.util.*
import org.json.*
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.shadows.ShadowDialog

/**
 * A film to show: one day goes by in twenty seconds, in all four designs at once. The weather and
 * the price change with it, and in the end the city. It is only made when it is asked for, with
 * SHOW=1; show.py puts the pictures together.
 */
abstract class ShowTest(private val k: Look) : Base() {
    /**
     * From the second `from` on: the time of the day in minutes, the weather, the degrees, the
     * price and the city.
     */
    private class Part(
        val from: Double,
        val time: Int,
        val code: Int,
        val temp: Double,
        val price: Double,
        val city: String,
    )

    private val far = if (english) "Moscow" else "Москва"
    private val parts =
        listOf(
            Part(0.0, 599, 0, 22.4, 48894.0, home),
            Part(2.4, 600, 0, 23.4, 49711.0, home),
            Part(6.2, 877, 63, 20.1, 49160.0, home),
            Part(9.8, 1025, 95, 18.4, 49287.0, home),
            Part(13.4, 1301, 0, 16.9, 50012.0, home),
            Part(17.0, 1335, 73, -7.2, 49954.0, far),
        )

    @Test
    fun show() {
        Assume.assumeTrue(System.getenv("SHOW") != null)
        val to = File("build/show").apply { mkdirs() }
        val s = Store(ctx)
        s.fahrenheit = false
        val shown = JSONObject()
        val day = w.getJSONObject("daily").getJSONArray("time").getLong(1) * 1000
        val step = 33
        fun at(p: Part) = day + p.time * 60000L
        fun set(p: Part) {
            val d = w.getJSONObject("daily")
            val moscow = p.city != home
            for ((n, v) in
                mapOf(
                    "temperature_2m_min" to if (moscow) -11.0 else 16.2,
                    "temperature_2m_max" to if (moscow) -4.0 else 24.4,
                )) d.getJSONArray(n).put(1, v)
            w.getJSONObject("current")
                .put("time", at(p) / 1000)
                .put("weather_code", p.code)
                .put("temperature_2m", p.temp)
            s.weather = Weather.of(w, at(p), p.city)
            s.coin = Coin(hours.dropLast(1) + p.price, at(p))
        }
        set(parts[0])
        val a = Host(face(k, 400, 210, at(parts[0]), shown).whole(), 400, 210)
        a.live()
        var part = 0
        var n = 0
        while (n * step < 20600) {
            val t = n * step / 1000.0
            if (part + 1 < parts.size && t >= parts[part + 1].from) {
                part++
                set(parts[part])
                a.send(face(k, 400, 210, at(parts[part]), shown).news())
                a.live()
            }
            // The hands do not jump from one part to the next, they run.
            val q = ((t - parts[part].from) / 1.1).coerceIn(0.0, 1.0).let { it * it * (3 - 2 * it) }
            val old = parts[maxOf(0, part - 1)].time
            turn(a.view, old + (parts[part].time - old) * q, (57.6 + t) % 60)
            File(to, "${k.name.lowercase()}-%04d.jpg".format(n++)).outputStream().use {
                a.photo().compress(android.graphics.Bitmap.CompressFormat.JPEG, 94, it)
            }
            a.pass(step, step.toLong())
        }
    }

    private fun turn(v: View, minutes: Double, sec: Double) {
        if (v is AnalogClock) {
            val m = minutes + if (minutes % 1 == 0.0) sec / 60 else 0.0
            for ((n, x) in
                mapOf(
                    "mSeconds" to sec,
                    "mMinutes" to m % 60,
                    "mHour" to m / 60 % 12,
                )) AnalogClock::class
                .java
                .getDeclaredField(n)
                .apply { isAccessible = true }
                .setFloat(v, x.toFloat())
            v.invalidate()
        }
        if (v is ViewGroup) for (i in 0 until v.childCount) turn(v.getChildAt(i), minutes, sec)
    }
}

@RunWith(RobolectricTestRunner::class) class ShowDialTest : ShowTest(Look.DIAL)

@RunWith(RobolectricTestRunner::class) class ShowPagesTest : ShowTest(Look.PAGES)

@RunWith(RobolectricTestRunner::class) class ShowGaugesTest : ShowTest(Look.GAUGES)

@RunWith(RobolectricTestRunner::class) class ShowHorizonTest : ShowTest(Look.HORIZON)

/**
 * Three pictures of how a city is chosen: the app, the list that the real search gives, and the app
 * again.
 */
@RunWith(RobolectricTestRunner::class)
class ShowCityTest : World() {
    @Test
    fun guide() {
        Assume.assumeTrue(System.getenv("SHOW") != null)
        Shadows.shadowOf(RuntimeEnvironment.getApplication())
            .grantPermissions(ACCESS_COARSE_LOCATION, ACCESS_BACKGROUND_LOCATION)
        fresh()
        val s = Store(ctx)
        s.fahrenheit = false
        val a = open().get()
        val v = a.window.decorView
        size(v, 1344, 5100)
        rest(8)
        shot(a, "guide-1")
        fun views(x: View): List<View> =
            listOf(x) +
                if (x is ViewGroup) (0 until x.childCount).flatMap { views(x.getChildAt(it)) }
                else emptyList()
        find(v, "Город: Моё местоположение")!!.performClick()
        rest(4)
        val d = ShadowDialog.getLatestDialog() as CitySheet
        size(d.window!!.decorView, 1344, 2991)
        back()
        val made = Feed.ask
        Feed.ask = { if ("/search?" in it) real(it) else made(it) }
        d.field.setText("Сан")
        d.field.setSelection(3)
        for (i in 1..150) if (d.list.adapter.count < 6) {
            Thread.sleep(100)
            rest(2)
        }
        rest(4)
        sheet(d, "guide-2")
        d.list.performItemClick(
            View(ctx),
            (0 until d.list.adapter.count).first {
                "Санкт" in "${d.list.adapter.getView(it, null, d.list).contentDescription}"
            },
            0,
        )
        for (i in 1..60) if (
            "-4°C".replace('-', '\u2212') !in
                views(v).filterIsInstance<TextView>().map { it.text.toString() }
        )
            rest(4)
        rest(24)
        shot(a, "guide-3")
    }
}

/**
 * Six kinds of weather in the four designs, each with a place and degrees that go with it. Of the
 * snow and the storm there are several, to choose from.
 */
@RunWith(RobolectricTestRunner::class)
class ShowSkyTest : Base() {
    private fun name(en: String, ru: String) = if (english) en else ru

    private class Scene(
        val name: String,
        val k: Look,
        val time: Int,
        val code: Int,
        val temp: Double,
        val low: Double,
        val high: Double,
        val city: String,
        val waits: List<Long> = listOf(3700),
    )

    @Test
    fun scenes() {
        Assume.assumeTrue(System.getenv("SHOW") != null)
        val s = Store(ctx)
        s.fahrenheit = false
        val d = w.getJSONObject("daily")
        val day = d.getJSONArray("time").getLong(1) * 1000
        for (c in
            listOf(
                Scene("sun", Look.DIAL, 736, 0, 27.0, 21.0, 28.0, home),
                Scene("rain", Look.PAGES, 877, 65, 9.0, 6.0, 11.0, name("London", "Лондон")),
                Scene(
                    "snow",
                    Look.GAUGES,
                    608,
                    73,
                    -7.0,
                    -11.0,
                    -4.0,
                    name("Moscow", "Москва"),
                    (0..11).map { 2500L + it * 240 },
                ),
                Scene(
                    "storm",
                    Look.HORIZON,
                    1301,
                    95,
                    22.0,
                    19.0,
                    27.0,
                    name("Orlando", "Орландо"),
                    (0..15).map { 1500L + it * 120 },
                ),
                Scene(
                    "fog",
                    Look.DIAL,
                    504,
                    45,
                    11.0,
                    8.0,
                    14.0,
                    name("San Francisco", "Сан-Франциско"),
                ),
                Scene(
                    "night",
                    Look.HORIZON,
                    1385,
                    0,
                    24.0,
                    21.0,
                    31.0,
                    name("Rio de Janeiro", "Рио-де-Жанейро"),
                ),
            )) {
            val at = day + c.time * 60000L + 8000
            d.getJSONArray("temperature_2m_min").put(1, c.low)
            d.getJSONArray("temperature_2m_max").put(1, c.high)
            w.getJSONObject("current")
                .put("time", at / 1000)
                .put("weather_code", c.code)
                .put("temperature_2m", c.temp)
            s.weather = Weather.of(w, at, c.city)
            s.coin = Coin(hours, at)
            val a = Host(face(c.k, 400, 210, at).whole(), 400, 210)
            a.live()
            a.photo()
            var t = 0L
            for ((i, x) in c.waits.withIndex()) {
                a.pass((x - t).toInt(), if (c.waits.size > 1) 40 else 100)
                t = x
                hands(a.view, at)
                save(a.photo(), "scene-${c.name}" + if (c.waits.size > 1) "-%02d".format(i) else "")
            }
        }
    }
}
