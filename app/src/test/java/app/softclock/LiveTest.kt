package app.softclock

import kotlin.math.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*

/** Live: the real services answer in the shape the app reads. */
@RunWith(RobolectricTestRunner::class)
class LiveTest : Base() {
    @Test
    fun weather() {
        val x =
            try {
                Feed.weather(40.71, -74.01, "Нью-Йорк")
            } catch (e: IllegalStateException) {
                Assume.assumeFalse("the daily limit of this address", e.message == "HTTP 429")
                throw e
            }
        assertEquals(7, x.days.size)
        assertEquals("America/New_York", x.zone)
        assertTrue(x.temp in -20.0..50.0)
        println("LIVE ${x.temp} ${Say(ctx).words(x.code)}")
    }

    /** Dear and cheap coins; each line of the day must hang together. */
    @Test
    fun coins() {
        val say = Say(ctx)
        for (c in
            listOf(
                "BTC",
                "ETH",
                "SOL",
                "TRX",
                "XMR",
                "TON",
                "DOGE",
                "SHIB",
                "PEPE",
                "HYPE",
                "CELO",
            )) {
            val t = Token.of(ctx, c)
            assertEquals(c, t.code)
            val now = System.currentTimeMillis()
            val x = Feed.day(Feed.candles(t, Span.DAY), now)
            println(
                "LIVE $c ${say.price(x.price)} ${say.move(x.move!!)} ${x.line.toSet().size} different hours"
            )
            assertEquals(25, x.line.size)
            assertTrue(
                x.line.all { it > 0 } && x.line.max() < x.line.min() * 3 && x.line.toSet().size > 5
            )
        }
    }

    /**
     * The search for a city: in the language of the app, by the name that it has at home, and in
     * other letters. And the names change with the language of the app.
     */
    @Test
    fun cities() {
        for ((tag, q, want) in
            listOf(
                Triple("ru", "Санкт-Петербург", "Санкт-Петербург RU"),
                Triple("ru", "орландо", "Орландо US"),
                Triple("ru", "Boston", "Бостон US"),
                Triple("es", "Nueva York", "Nueva York US"),
                Triple("en", "Новосибирск", "Новосибирск RU"),
                Triple("ja", "大阪", "大阪市 JP"),
                Triple("ja", "福岡", "福岡市 JP"),
                Triple("ko", "대구", "대구광역시 KR"),
                Triple("ko", "제주", "제주시 KR"),
                Triple("de", "Köln", "Köln DE"),
                Triple("zh-CN", "巴黎", "巴黎 FR"),
                Triple("zh-CN", "广州", "广州 CN"),
            )) {
            val c = speak(tag)
            val l = Feed.cities(c, q)
            println(
                "LIVE $tag $q: " +
                    l.take(4).joinToString(" | ") {
                        "${it.name}, ${Cities.around(c, it)} [${it.id}, ${it.lang}]"
                    }
            )
            assertTrue("$tag $q", l.isNotEmpty())
            assertEquals("$tag $q", want, "${l[0].name} ${l[0].land}")
        }
        assertEquals(emptyList<City>(), Feed.cities(ctx, "Щщщщщщ"))
        val s = Store(ctx)
        s.base = Spot(Feed.cities(ctx, "Санкт-Петербург")[0])
        s.keep(
            s.base,
            Weather.of(
                w.apply { getJSONObject("current").put("time", System.currentTimeMillis() / 1000) },
                System.currentTimeMillis(),
                "",
                s.base.city!!.lat,
                s.base.city!!.lon,
            ),
        )
        for ((tag, name) in
            listOf("en" to "St Petersburg", "es" to "San Petersburgo", "nb" to "St. Petersburg")) {
            RuntimeEnvironment.setQualifiers("+$tag")
            Feed.towns(ctx)
            println("LIVE $tag ${s.where}")
            assertEquals(tag, s.base.city!!.lang)
            assertEquals(name, s.where)
        }
    }

    private fun lines(t: Token): Map<Span, Coin> {
        val now = System.currentTimeMillis()
        val c = Feed.candles(t, Span.DAY)
        val day = Feed.day(c, now)
        return Span.entries.associateWith { k ->
            if (k == Span.DAY) day
            else Feed.past(if (k == Span.WEEK) c else Feed.candles(t, k), k, now)!!.line(day, k)
        }
    }

    /**
     * The lines of a week, a month and a year: they end with the same price, and one that is
     * contained in another agrees with it.
     */
    @Test
    fun spans() {
        val say = Say(ctx)
        for (c in listOf("BTC", "SOL", "XMR", "SHIB", "HYPE", "CELO")) {
            val x = lines(Token.of(ctx, c))
            for ((k, l) in x) println(
                "LIVE $c $k ${l.line.size} points, ${say.price(l.line[0])} to ${say.price(l.price)} ${say.move(l.move!!)}, ${say.price(l.low)} to ${say.price(l.high)}"
            )
            assertEquals(1, x.values.map { it.price }.toSet().size)
            for ((a, b) in Span.entries.zipWithNext()) {
                assertTrue("$c $a in $b", x[b]!!.low <= x[a]!!.low && x[b]!!.high >= x[a]!!.high)
            }
            for ((k, l) in x) {
                assertTrue(
                    "$c $k",
                    l.line.all { it > 0 } && l.low <= l.line.min() && l.high >= l.line.max(),
                )
                if (c != "HYPE") assertEquals("$c $k", k.steps + 1, l.line.size)
            }
        }
    }
}
