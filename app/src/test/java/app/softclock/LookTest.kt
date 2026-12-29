package app.softclock

import android.view.View
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.*

/**
 * Pictures to look at: every design in every size, as the phone draws it, some seconds after its
 * weather began to move.
 */
abstract class LookTest(private val k: Look) : Base() {
    protected fun photo(
        name: String,
        wd: Int,
        h: Int,
        at: Long,
        c: android.content.Context = ctx,
    ): View {
        val a =
            Host(
                k.face(c, Store(c), wd.toFloat(), h.toFloat(), at, org.json.JSONObject()).whole(),
                wd,
                h,
            )
        a.live()
        a.photo()
        a.pass(3700, 100)
        hands(a.view, at)
        save(a.photo(), name)
        whole(a.view, name)
        return a.view
    }

    @Test
    fun sizes() {
        for ((n, s) in sizes) photo("${k.name.lowercase()}-$n", s.first, s.second, now)
    }

    /** The pictures for the list of widgets on the phone; previews.py puts them into the app. */
    @Test
    fun previews() {
        val at = now - 11 * 3600000 - 32 * 60000
        w.getJSONObject("current")
            .put("weather_code", 2)
            .put("time", at / 1000)
            .put("temperature_2m", 24.0)
        for ((tag, place) in listOf("en" to "Sydney", "es" to "Sídney", "ru" to "Сидней")) {
            val c = speak(tag)
            Store(c).apply {
                weather = Weather.of(w, at, place)
                coin = Coin(hours.reversed(), at)
                fahrenheit = tag == "en"
            }
            photo("preview-$tag-${k.name.lowercase()}", 400, 210, at, c)
        }
    }
}

@RunWith(RobolectricTestRunner::class) class LookDialTest : LookTest(Look.DIAL)

@RunWith(RobolectricTestRunner::class) class LookPagesTest : LookTest(Look.PAGES)

@RunWith(RobolectricTestRunner::class) class LookGaugesTest : LookTest(Look.GAUGES)

@RunWith(RobolectricTestRunner::class) class LookHorizonTest : LookTest(Look.HORIZON)
