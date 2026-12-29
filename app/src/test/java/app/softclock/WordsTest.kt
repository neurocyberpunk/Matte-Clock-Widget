package app.softclock

import android.provider.Settings
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*

/** Dates, numbers and words of every language. */
@RunWith(RobolectricTestRunner::class)
class WordsTest : Base() {
    @Test
    fun forms() {
        for (line in ctx.resources.getStringArray(R.array.tongues)) {
            val (tag, name) = line.split('|')
            val c = speak(tag)
            val s = Say(c)
            val p = s.price(87512.4)
            val m = s.move(-1.64)
            println(
                "$tag | $name | ${s.code} | ${s.date(now)} | ${s.day(now)} ${s.number(now)} ${s.month(now)} | $p | $m | ${s.age(now - 7300000, now)} | ${s.age(now - 200000000, now)} | ${s.hour(now, "America/New_York")} | ${s.temp(-3.2, false)}"
            )
            assertTrue("$tag $p", p.startsWith("$") || p.endsWith("$"))
            assertEquals("$tag $p", "87512", p.filter { it.isDigit() })
            assertTrue(p.all { it in '0'..'9' || it == '$' || !it.isLetterOrDigit() })
            assertTrue("$tag $p", p.none { it in "\u200E\u200F\u061C" })
            assertEquals(s.dollarFirst, p[0] == '$')
            assertTrue(
                "$tag ${s.date(now)}",
                s.date(now).contains("25") && s.date(now).none { it.isDigit() && it !in '0'..'9' },
            )
            assertTrue("$tag $m", m.startsWith("−1") && m.endsWith("6%"))
            assertNull(s.age(now - 60000, now))
            assertNotNull(s.age(now - 3700000, now))
        }
    }

    /** The 12-hour clock: no zero before the hour, and the mark of the half of the day. */
    @Test
    fun twelve() {
        Settings.System.putString(ctx.contentResolver, Settings.System.TIME_12_24, "12")
        for (tag in listOf("en", "ru", "ko", "ar", "hi", "zh-CN")) {
            val s = Say(speak(tag))
            println(
                "$tag [${s.digits(now)}] ${s.clock(now)} ${s.half(now)} ${s.hour(now, "America/New_York")}"
            )
            assertEquals(" 941", s.digits(now))
            assertTrue(s.half(now).isNotEmpty())
        }
        assertEquals("1200", Say(ctx).digits(now - 9 * 3600000 - 41 * 60000))
        assertEquals("1200", Say(ctx).digits(now + 2 * 3600000 + 19 * 60000))
        for (k in Look.entries) for (z in listOf("large", "wide", "small")) show(
            "twelve-${k.name.lowercase()}-$z",
            k,
            sizes[z]!!.first,
            sizes[z]!!.second,
        )
    }

    /** What version 1.0 left on the phone still reads. */
    @Test
    fun old() {
        val p = ctx.getSharedPreferences("store", 0)
        val c = p.getString("coin", null)
        p.edit()
            .clear()
            .putBoolean("pale", true)
            .putInt("clear", 30)
            .putString("coin", c)
            .putString("place", """{"lat":40.71,"lon":-74.01,"name":"Рядом с вами","at":5}""")
            .putString(
                "weather",
                org.json
                    .JSONObject()
                    .put("raw", w)
                    .put("at", now)
                    .put("name", "Рядом с вами")
                    .toString(),
            )
            .putString("w7", """{"w":400,"h":430,"key":"1|true","h1":[0,"2"]}""")
            .commit()
        val s = Store(ctx)
        assertEquals("coal", s.theme.id)
        assertTrue(s.pale)
        assertEquals(30, s.clear)
        assertEquals("", s.place!!.name)
        assertEquals("ru", s.place!!.lang)
        assertEquals("", s.weather!!.name)
        assertTrue(s.weather!!.lat.isNaN())
        // The widget kept from 1.0 does not know its colours: it is drawn anew as a whole.
        assertNotEquals(Face.looks(s), s.shown(7).optString("look"))
        show(null, Look.DIAL, 400, 210)
    }

    /**
     * The widgets speak the language chosen in the app, also when the phone hands its own one to
     * the work in the background; the clock counts as the phone does.
     */
    @Test
    fun spoken() {
        val m = ctx.getSystemService(android.app.LocaleManager::class.java)
        fun word(c: android.content.Context) = Say(c)[R.string.bitcoin]
        RuntimeEnvironment.setQualifiers("+en-rUS")
        assertEquals("en-US", m.systemLocales[0].toLanguageTag())
        assertEquals("en", ctx.tongue.language)
        assertSame(ctx, ctx.spoken)
        m.applicationLocales = android.os.LocaleList.forLanguageTags("es")
        assertEquals("en", ctx.tongue.language)
        assertEquals("es", ctx.spoken.tongue.language)
        assertEquals(word(speak("es")), word(ctx.spoken))
        assertEquals("es", speak("ru").spoken.tongue.language)
        // Twelve hours as in the status bar of an American phone, though the app speaks Russian;
        // then the other way round.
        assertEquals(" 941", Say(speak("ru")).digits(now))
        RuntimeEnvironment.setQualifiers("+ru-rRU")
        assertEquals("2141", Say(speak("en-US")).digits(now))
        // Back to the language of the phone.
        m.applicationLocales = android.os.LocaleList.getEmptyLocaleList()
        assertEquals("ru", speak("es").spoken.tongue.language)
        assertSame(ctx, ctx.spoken)
    }
}
