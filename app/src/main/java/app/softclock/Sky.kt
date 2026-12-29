package app.softclock

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable

/**
 * The weather icons: 9 pages of a warm layer (sun, moon, drops) under a cool one (clouds), coloured
 * by the theme.
 */
object Sky {
    const val SUN = 0
    const val MOON = 1

    /** The number of the page, in the order of gen.py. */
    fun page(code: Int, light: Boolean) =
        when (code) {
            0 -> if (light) SUN else MOON
            1,
            2 -> if (light) 2 else 3
            3 -> 4
            45,
            48 -> 5
            in 71..77,
            85,
            86 -> 7
            in 95..99 -> 8
            in 51..67,
            in 80..82 -> 6
            else -> 4
        }

    val warm =
        intArrayOf(R.id.s0h, R.id.s1h, R.id.s2h, R.id.s3h, 0, 0, R.id.s6h, R.id.s7h, R.id.s8h)
    val cool =
        intArrayOf(0, 0, R.id.s2c, R.id.s3c, R.id.s4c, R.id.s5c, R.id.s6c, R.id.s7c, R.id.s8c)
    private val warmPic =
        intArrayOf(
            R.drawable.sky_sun_h,
            R.drawable.sky_moon_h,
            R.drawable.sky_sun_cloud_h,
            R.drawable.sky_moon_cloud_h,
            0,
            0,
            R.drawable.sky_rain_h,
            R.drawable.sky_snow_h,
            R.drawable.sky_storm_h,
        )
    private val coolPic =
        intArrayOf(
            0,
            0,
            R.drawable.sky_part_c,
            R.drawable.sky_part_c,
            R.drawable.sky_cloud_c,
            R.drawable.sky_fog_c,
            R.drawable.sky_high_c,
            R.drawable.sky_high_c,
            R.drawable.sky_high_c,
        )

    /** The colour of the warm layer of a page. */
    fun hue(page: Int, m: Mood) =
        when (page) {
            1,
            3 -> m.moon
            6,
            7 -> m.rain
            else -> m.sun
        }

    /**
     * What moves all over a widget in this weather, layer by layer with its colour, see gen.py. All
     * of it stays pale enough for what is written over it, and so faint that a black widget stays
     * black; `wide`: over an open landscape there may be more.
     */
    fun air(code: Int, light: Boolean, m: Mood, wide: Boolean = false): Map<String, Int> {
        val white = Color.WHITE
        val pale = m.pale
        val r = HashMap<String, Int>()
        if (code <= 2 || code !in 0..99) {
            if (light)
                r["beams"] =
                    if (pale) blend(m.sun, white, 0.25f).alpha(175)
                    else blend(m.sun, white, if (wide) 0.3f else 0.2f).alpha(if (wide) 105 else 62)
            else
                r["stars"] =
                    if (pale) blend(m.ink, m.moon, 0.35f).alpha(150)
                    else blend(m.ink, white, 0.4f).alpha(215)
        }
        val sheet = if (pale) blend(m.cloud, white, 0.12f) else blend(m.cloud, white, 0.2f)
        if (code in 1..3 || code > 48)
            r["cloud"] =
                sheet.alpha(
                    when {
                        pale -> if (code < 3) 150 else 200
                        wide -> if (code < 3) 62 else 92
                        code < 3 -> 40
                        else -> 60
                    }
                )
        if (code == 45 || code == 48)
            r["fog"] = sheet.alpha(if (pale) 200 else if (wide) 82 else 70)
        val drop = if (pale) blend(m.wet, m.ink, 0.15f) else blend(m.wet, white, 0.3f)
        when (code) {
            in 51..57 -> r["drizzle"] = drop.alpha(if (pale) 170 else 165)
            61,
            63,
            66,
            80,
            81,
            95,
            96 -> r["rain"] = drop.alpha(if (pale) 170 else 170)
            65,
            67,
            82,
            99 -> r["pour"] = drop.alpha(if (pale) 170 else 170)
            in 71..77,
            85,
            86 -> r["snow"] = if (pale) blend(m.cloud, white, 0.3f) else white.alpha(200)
        }
        if (code >= 95)
            r["storm"] =
                if (pale) blend(m.sun, white, 0.55f) else blend(m.sun, white, 0.7f).alpha(225)
        return r
    }

    fun layers(ctx: Context, page: Int, m: Mood): List<Drawable> =
        listOfNotNull(
            warmPic[page]
                .takeIf { it != 0 }
                ?.let { ctx.getDrawable(it)!!.mutate().apply { setTint(hue(page, m)) } },
            coolPic[page]
                .takeIf { it != 0 }
                ?.let { ctx.getDrawable(it)!!.mutate().apply { setTint(m.cloud) } },
        )

    fun icon(ctx: Context, page: Int, m: Mood) = LayerDrawable(layers(ctx, page, m).toTypedArray())
}
