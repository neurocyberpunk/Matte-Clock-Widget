package app.softclock

import android.view.*
import android.widget.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

/**
 * Every design in every size in every language: no text is cut or too small to read. A less dense
 * screen makes it faster and rounds the letters more.
 */
@Config(qualifiers = "ru-rUS-w448dp-h997dp-xhdpi")
abstract class TongueTest(private val k: Look) : Base() {
    private val codes = listOf(0, 1, 2, 3, 45, 53, 61, 73, 81, 95)

    @Test
    fun all() {
        for (line in ctx.resources.getStringArray(R.array.tongues)) {
            val tag = line.substringBefore('|')
            val c = speak(tag)
            val say = Say(c)
            assertEquals(tag, c.getString(R.string.tag))
            // The weather with the longest name in this language, and a place with a long name.
            val code = codes.maxBy { Soft.text(40f, 0).measureText(say.words(it)) }
            w.getJSONObject("current").put("weather_code", code)
            val s =
                Store(c).apply {
                    weather = Weather.of(w, now, "Santa Cruz de Tenerife")
                    main = Token.of(c, "BTC")
                    coin = Coin(hours.map { it * 2.6 }, now)
                    fahrenheit = false
                }
            // Then a coin with a long code and one with a very long price, where the room is
            // scarce.
            for ((coin, part) in
                listOf(
                    "BTC" to sizes,
                    "FARTCOIN" to
                        sizes.filterKeys { it in listOf("wide", "small", "flat", "least") },
                    "SHIB" to sizes.filterKeys { it in listOf("small", "least") },
                )) for ((n, s) in
                part.also {
                    if (coin != "BTC") {
                        s.main = Token.of(c, coin)
                        s.coin =
                            Coin(hours.map { it * if (coin == "SHIB") 1.62e-10 else 8.84e-6 }, now)
                    }
                }) {
                val v = face(k, s.first, s.second, c = c).whole().apply(c, FrameLayout(c))
                val u = c.resources.displayMetrics.density
                size(v, (s.first * u).toInt(), (s.second * u).toInt())
                check(v, "$tag $n $coin")
            }
        }
        println(bad.joinToString("\n"))
        assertEquals("", bad.joinToString("\n"))
    }

    /** What is read there. The digits of a number stand in cells of their own. */
    private fun seen(x: View): List<String> =
        if (x.visibility != View.VISIBLE || x.alpha == 0f) emptyList()
        else if (x.id in setOf(R.id.temp, R.id.price, R.id.move)) listOf("${x.contentDescription}")
        else if (x is TextView) listOf("${x.text}")
        else if (x is ViewGroup) (0 until x.childCount).flatMap { seen(x.getChildAt(it)) }
        else emptyList()

    /**
     * With the longest name of a time, and with a price that rose twelvefold: there the name of the
     * time is what goes first.
     */
    @Test
    fun month() {
        val none = mutableListOf<String>()
        for (line in ctx.resources.getStringArray(R.array.tongues)) {
            val tag = line.substringBefore('|')
            val c = speak(tag)
            val say = Say(c)
            val s =
                Store(c).apply {
                    reach = Span.MONTH
                    fahrenheit = false
                }
            for (by in listOf(1.1, 13.0)) {
                s.keep(
                    s.main,
                    Span.MONTH,
                    Past(
                        now / 1000 - 720 * 3600,
                        6,
                        List(120) { hours.last() / by * (1 + (by - 1) * it / 120) },
                        now,
                    ),
                )
                val move = say.move(s.coin!!.move!!)
                for ((n, z) in
                    sizes.filterKeys { it in listOf("large", "wide", "flat", "small", "least") }) {
                    val v = face(k, z.first, z.second, c = c).whole().apply(c, FrameLayout(c))
                    val u = c.resources.displayMetrics.density
                    size(v, (z.first * u).toInt(), (z.second * u).toInt())
                    check(v, "$tag $n $move")
                    val all = seen(v)
                    assertTrue(
                        "$tag $n $all",
                        n !in listOf("large", "wide") || all.any { move in it },
                    )
                    if (all.none { say.span(Span.MONTH, true) in it })
                        none += "$tag $n ×${by.toInt()}"
                }
            }
        }
        println(
            "no name of the time: ${none.groupBy { it.substringAfter(' ') }.map { (a, b) -> "$a: ${b.size} (${b.joinToString(" ") { it.substringBefore(' ') }})" }}"
        )
        println(bad.joinToString("\n"))
        assertEquals("", bad.joinToString("\n"))
        assertTrue(
            "$none",
            none.none {
                " wide ×1" == it.substring(it.indexOf(' ')) ||
                    " large ×1" == it.substring(it.indexOf(' '))
            },
        )
    }
}

@RunWith(RobolectricTestRunner::class) class TongueDialTest : TongueTest(Look.DIAL)

@RunWith(RobolectricTestRunner::class) class TonguePagesTest : TongueTest(Look.PAGES)

@RunWith(RobolectricTestRunner::class) class TongueGaugesTest : TongueTest(Look.GAUGES)

@RunWith(RobolectricTestRunner::class) class TongueHorizonTest : TongueTest(Look.HORIZON)
