package app.softclock

import android.graphics.Color
import kotlin.math.*

/**
 * A colour by lightness, strength and hue (OKLCH). Equal steps look equal in every hue, so one
 * relief fits every ground.
 */
class Tone(val l: Double, val c: Double, val h: Double) {
    /**
     * The colour for the screen. A strength that the screen cannot show is lowered until it can.
     */
    val color: Int
        get() {
            var k = c
            while (k > 0) {
                rgb(k)?.let {
                    return it
                }
                k -= 0.004
            }
            return rgb(0.0) ?: if (l > 0.5) Color.WHITE else Color.BLACK
        }

    private fun rgb(c: Double): Int? {
        val a = c * cos(h)
        val b = c * sin(h)
        val x = (l + 0.3963377774 * a + 0.2158037573 * b).pow(3)
        val y = (l - 0.1055613458 * a - 0.0638541728 * b).pow(3)
        val z = (l - 0.0894841775 * a - 1.2914855480 * b).pow(3)
        val p =
            doubleArrayOf(
                4.0767416621 * x - 3.3077115913 * y + 0.2309699292 * z,
                -1.2684380046 * x + 2.6097574011 * y - 0.3413193965 * z,
                -0.0041960863 * x - 0.7034186147 * y + 1.7076147010 * z,
            )
        if (p.any { it < -0.0005 || it > 1.0005 }) return null
        fun s(v: Double): Int {
            val t = v.coerceIn(0.0, 1.0)
            return ((if (t <= 0.0031308) 12.92 * t else 1.055 * t.pow(1 / 2.4) - 0.055) * 255)
                .roundToInt()
        }
        return Color.rgb(s(p[0]), s(p[1]), s(p[2]))
    }
}

val Int.tone: Tone
    get() {
        fun lin(v: Int): Double {
            val t = v / 255.0
            return if (t <= 0.04045) t / 12.92 else ((t + 0.055) / 1.055).pow(2.4)
        }
        val r = lin(Color.red(this))
        val g = lin(Color.green(this))
        val b = lin(Color.blue(this))
        val x = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val y = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val z = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        val a = 1.9779984951 * x - 2.4285922050 * y + 0.4505937099 * z
        val q = 0.0259040371 * x + 0.7827717662 * y - 0.8086757660 * z
        return Tone(
            0.2104542553 * x + 0.7936177850 * y - 0.0040720468 * z,
            hypot(a, q),
            atan2(q, a),
        )
    }

/** How much two colours differ for the eye, 1 to 21 (WCAG). */
fun contrast(a: Int, b: Int): Double {
    val x = Color.luminance(a)
    val y = Color.luminance(b)
    return (max(x, y) + 0.05) / (min(x, y) + 0.05)
}

/** The same hue, moved away from the grounds until type in it can be read on all of them. */
fun readable(color: Int, need: Double, vararg on: Int): Int {
    var t = color.tone
    val step = if (on[0].tone.l < 0.6) 0.01 else -0.01
    while (on.any { contrast(t.color, it) < need } && t.l in 0.03..0.98) t =
        Tone(t.l + step, t.c, t.h)
    return t.color
}

fun blend(a: Int, b: Int, t: Float): Int {
    fun part(s: Int): Int {
        val x = (a ushr s) and 255
        val y = (b ushr s) and 255
        return (x + (y - x) * t).roundToInt() shl s
    }
    return part(24) or part(16) or part(8) or part(0)
}

fun Int.alpha(a: Int) = this and 0xFFFFFF or (a shl 24)

/**
 * One matte material. Light falls from the upper left. base, top, low, hollow: the ground, a raised
 * face from its lit to its shaded corner, the bottom of a hollow; light, dark: the two shadows of
 * the relief. ink, soft: type; up, down: the move of the price. glow: the main colour of the theme;
 * mark: the same for small type; spot: the second colour. sun, moon, rain, cloud: the weather; wet:
 * rain where it has to differ from the sun; hill: the far ridge of the horizon.
 */
class Mood(
    val pale: Boolean,
    val base: Int,
    val top: Int,
    val low: Int,
    val hollow: Int,
    val light: Int,
    val dark: Int,
    val ink: Int,
    val soft: Int,
    val up: Int,
    val down: Int,
    val glow: Int,
    val mark: Int,
    val spot: Int,
    val sun: Int,
    val moon: Int,
    val rain: Int,
    val cloud: Int,
    val wet: Int,
    val hill: Int = glow,
) {
    /**
     * The moon as a disc in the sky of the horizon: nothing but its colour tells it from the sun.
     */
    val night
        get() =
            if (pale) blend(Color.WHITE, base, 0.12f)
            else if (moon == sun) blend(ink, cloud, 0.25f) else moon
}

private fun c(rgb: Int) = rgb or 0xFF000000.toInt()

/** Makes the relief of any ground in the way of the first, black one. */
private fun mood(
    base: Int,
    ink: Int,
    glow: Int,
    spot: Int,
    sun: Int,
    moon: Int,
    rain: Int,
    cloud: Int,
    hill: Int = glow,
): Mood {
    val g = c(base)
    val b = g.tone
    val pale = b.l > 0.6
    fun t(dl: Double, k: Double) = Tone((b.l + dl).coerceIn(0.0, 1.0), b.c * k, b.h).color
    val top = if (pale) t(0.026, 0.92) else t(0.032, 1.08)
    val low = if (pale) t(-0.02, 1.05) else t(-0.015, 1.0)
    val hollow = if (pale) t(-0.03, 1.1) else t(-0.03, 1.0)
    val light = if (pale) t(0.095, 0.35) else t(0.105, 1.15)
    val dark = if (pale) t(-0.165, 1.25) else t(-0.125, 0.75)
    val grounds = intArrayOf(g, top, hollow)
    return Mood(
        pale,
        g,
        top,
        low,
        hollow,
        light,
        dark,
        c(ink),
        readable(blend(g, c(ink), 0.58f), 4.8, *grounds),
        readable(Tone(if (pale) 0.52 else 0.82, 0.12, 2.72).color, 4.6, *grounds),
        readable(Tone(if (pale) 0.54 else 0.75, 0.16, 0.56).color, 4.6, *grounds),
        c(glow),
        readable(c(glow), 4.6, *grounds),
        c(spot),
        c(sun),
        c(moon),
        c(rain),
        c(cloud),
        c(rain),
        c(hill),
    )
}

/**
 * A colour scheme in a dark and a light form. `from` names the design it is taken from; the names
 * are the same in every language.
 */
class Theme(val id: String, val title: Int, val from: String, val dark: Mood, val light: Mood) {
    companion object {
        val all =
            listOf(
                // The look of the first version, unchanged.
                Theme(
                    "coal",
                    R.string.t0,
                    "Soft UI",
                    Mood(
                        false,
                        c(0x1B1C21),
                        c(0x22232A),
                        c(0x18191D),
                        c(0x16171B),
                        c(0x34363F),
                        c(0x050607),
                        c(0xF2F1EE),
                        c(0x9A9CA5),
                        c(0x8ED9B0),
                        c(0xFF8468),
                        CORAL,
                        CORAL,
                        c(0xF2F1EE),
                        CORAL,
                        CORAL,
                        CORAL,
                        c(0xB4B8C3),
                        c(0x86B6E8),
                    ),
                    Mood(
                        true,
                        c(0xE5E3DF),
                        c(0xEDEBE8),
                        c(0xDFDCD8),
                        c(0xDDDAD5),
                        c(0xFFFFFF),
                        c(0xB3AEA6),
                        c(0x24252A),
                        c(0x5C5D65),
                        c(0x176B41),
                        c(0xAE2F14),
                        CORAL,
                        c(0xAE2F14),
                        c(0x24252A),
                        CORAL,
                        CORAL,
                        CORAL,
                        c(0xA3A8B5),
                        c(0x3C82C4),
                    ),
                ),
                // Gray, turquoise and orange. The turquoise is near Aqua Splash, the Pantone colour
                // of 2027.
                Theme(
                    "lagoon",
                    R.string.t1,
                    "Pantone 2027 · Aqua Splash",
                    mood(
                        0x343A3E,
                        0xF3F6F5,
                        0x37CFC4,
                        0xFF9A2E,
                        0xFF9A2E,
                        0xFFE2B0,
                        0x85CED1,
                        0xBFC8CB,
                    ),
                    mood(
                        0xD9DEE0,
                        0x20282B,
                        0x0F9C92,
                        0xF07C12,
                        0xF28A1C,
                        0x7C93A0,
                        0x1B8FA0,
                        0x9AA7AC,
                    ),
                ),
                // The racing cars of Gulf: powder blue and orange.
                Theme(
                    "lemans",
                    R.string.t2,
                    "Gulf Racing · 1967",
                    mood(
                        0x1C3050,
                        0xF4F7FB,
                        0xFF7B24,
                        0xA9D6F0,
                        0xFF9445,
                        0xDCEBF7,
                        0x8CC8EC,
                        0xB3C6DB,
                        0x72B2E8,
                    ),
                    mood(
                        0xB2D3E7,
                        0x10213F,
                        0xE4560A,
                        0x17335F,
                        0xF26A1B,
                        0x4C76A3,
                        0x1F5FA6,
                        0x7F9DB6,
                        0x2E6FB0,
                    ),
                ),
                // Nord: the arctic palette of nordtheme.com.
                Theme(
                    "nord",
                    R.string.t3,
                    "Nord · nordtheme.com",
                    mood(
                        0x2E3440,
                        0xECEFF4,
                        0x88C0D0,
                        0xEBCB8B,
                        0xEBCB8B,
                        0xE5E9F0,
                        0x81A1C1,
                        0xB6C0D0,
                    ),
                    mood(
                        0xE2E7EF,
                        0x2E3440,
                        0x5E81AC,
                        0xD08770,
                        0xE0A23E,
                        0x7B8CA8,
                        0x5E81AC,
                        0xA2AFC2,
                    ),
                ),
                // Emerald and gold.
                Theme(
                    "deco",
                    R.string.t4,
                    "Art Deco · 1925",
                    mood(
                        0x12402F,
                        0xFAF3DF,
                        0xDDB645,
                        0xF6EBCB,
                        0xE9BE4C,
                        0xF3E9D2,
                        0x7FD3B8,
                        0xA9C4B2,
                        0x3DBB92,
                    ),
                    mood(
                        0xEBE3CF,
                        0x14322A,
                        0x0F7A5A,
                        0xC08A17,
                        0xD19A1E,
                        0x7A9A86,
                        0x1C8C6E,
                        0xA8AE97,
                    ),
                ),
                // The neon of the eighties: pink and turquoise on violet.
                Theme(
                    "miami",
                    R.string.t5,
                    "Miami Vice · 1984",
                    mood(
                        0x301F52,
                        0xFBF2FF,
                        0xFF4FA0,
                        0x3FE3E8,
                        0xFF9A62,
                        0xF6DCFF,
                        0x55D6F2,
                        0xB9A8DB,
                    ),
                    mood(
                        0xEFDCEC,
                        0x2C1A4B,
                        0xE0267F,
                        0x0A97A8,
                        0xF0703A,
                        0x9A7CC4,
                        0x0E96B4,
                        0xB4A0C6,
                    ),
                ),
                // Brown, caramel and cream around Mocha Mousse, the Pantone colour of 2025.
                Theme(
                    "mocha",
                    R.string.t6,
                    "Pantone 2025 · Mocha Mousse",
                    mood(
                        0x3A2A22,
                        0xFBF1E6,
                        0xE0A273,
                        0xF4E3CF,
                        0xF3B567,
                        0xF4E3CF,
                        0x9CC3CC,
                        0xC9B4A2,
                    ),
                    mood(
                        0xE4D4C3,
                        0x35231A,
                        0xA0623C,
                        0x5B3A28,
                        0xD67F2C,
                        0x9A8372,
                        0x4C8796,
                        0xAF9C8B,
                    ),
                ),
                // Burgundy, pink and lilac of the film by Wes Anderson.
                Theme(
                    "budapest",
                    R.string.t7,
                    "The Grand Budapest Hotel · 2014",
                    mood(
                        0x4C182B,
                        0xFFF0F1,
                        0xF7AABB,
                        0xC9A5EE,
                        0xFFC088,
                        0xFFE3E6,
                        0xC3B0F2,
                        0xD3A9B7,
                    ),
                    mood(
                        0xF1C6CF,
                        0x3C0F20,
                        0xB3183C,
                        0x6E3FA3,
                        0xD9561F,
                        0x9C5575,
                        0x6A54B0,
                        0xBE8D9B,
                    ),
                ),
                // Cobalt and the yellow of the stars; the light one is a field of wheat.
                Theme(
                    "vangogh",
                    R.string.t8,
                    "The Starry Night · 1889",
                    mood(
                        0x1F3A78,
                        0xF7F6EA,
                        0xFFD044,
                        0xA8CBF2,
                        0xFFC93A,
                        0xFFF0B8,
                        0x93C3F5,
                        0xAABEDF,
                        0x7FB4F4,
                    ),
                    mood(
                        0xF0DFA6,
                        0x172B57,
                        0x2356AE,
                        0xC4570F,
                        0xE08A00,
                        0x5D7FB8,
                        0x2A63B8,
                        0xA7A588,
                        0xCE8412,
                    ),
                ),
                // Moss, lime and cream.
                Theme(
                    "matcha",
                    R.string.t9,
                    "Matcha · 抹茶",
                    mood(
                        0x2E3A26,
                        0xF7F6E6,
                        0xC4E65A,
                        0xF3E7C4,
                        0xF5CB4F,
                        0xF3F0D2,
                        0x9AD3C2,
                        0xB4BFA2,
                    ),
                    mood(
                        0xDFE5CC,
                        0x25301A,
                        0x5E8F1C,
                        0xB4631C,
                        0xDB9012,
                        0x869A6C,
                        0x2F8A7C,
                        0xA0AC8B,
                    ),
                ),
            )
    }
}

private val CORAL = c(0xFF5A36)
