package app.softclock

import kotlin.math.abs
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*

/** The colours of every theme can be read and told apart. */
@RunWith(RobolectricTestRunner::class)
class ColourTest : Base() {
    private fun moods() =
        Theme.all.flatMap { listOf("${it.id} dark" to it.dark, "${it.id} light" to it.light) }

    @Test
    fun ten() {
        assertEquals(10, Theme.all.size)
        assertEquals(10, Theme.all.map { it.id }.toSet().size)
        for (t in Theme.all) {
            assertFalse(t.dark.pale)
            assertTrue(t.light.pale)
        }
    }

    @Test
    fun type() {
        val bad = mutableListOf<String>()
        for ((n, m) in moods()) for ((g, on) in
            mapOf("base" to m.base, "top" to m.top, "hollow" to m.hollow)) {
            fun need(what: String, c: Int, min: Double) {
                val k = contrast(c, on)
                if (k < min) bad += "$n: $what on $g %.2f < $min".format(k)
            }
            need("ink", m.ink, 7.0)
            need("soft", m.soft, 4.5)
            need("mark", m.mark, 4.5)
            need("up", m.up, 4.5)
            need("down", m.down, 4.5)
            need("glow", m.glow, if (m.pale) 2.0 else 3.0)
        }
        println(bad.joinToString("\n"))
        assertEquals(emptyList<String>(), bad)
    }

    /** The colours of the first version did not move. */
    @Test
    fun coal() {
        val m = Theme.all[0].dark
        assertEquals(
            "1b1c21 ff5a36 f2f1ee 9a9ca5",
            listOf(m.base, m.glow, m.ink, m.soft).joinToString(" ") {
                "%06x".format(it and 0xFFFFFF)
            },
        )
    }

    /** The relief is as strong in every theme as in the first one. */
    @Test
    fun relief() {
        for ((n, m) in moods()) {
            val b = m.base.tone.l
            assertTrue(n, m.light.tone.l - b > 0.05)
            assertTrue(n, b - m.dark.tone.l > 0.08)
            assertTrue(n, m.top.tone.l > m.low.tone.l && m.hollow.tone.l < b)
        }
    }

    @Test
    fun tones() {
        for (c in
            listOf(0xFFFF5A36, 0xFF1B1C21, 0xFF37CFC4, 0xFFFFFFFF, 0xFF000000).map {
                it.toInt()
            }) for (s in listOf(0, 8, 16)) assertTrue(
            abs(((c shr s) and 255) - ((c.tone.color shr s) and 255)) <= 1
        )
    }
}
