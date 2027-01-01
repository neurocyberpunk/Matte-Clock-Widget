package app.softclock

import android.content.Context
import android.graphics.*
import android.view.Gravity
import kotlin.math.*
import org.json.JSONObject

/**
 * The horizon: the far ridge is the price of the day, or of the time that the person chose, the
 * near one the temperature of the next 24. The sun stands where it is on its way from sunrise to
 * sunset, the moon in the night; a small light goes round them once a minute.
 */
class HorizonFace(ctx: Context, s: Store, w: Float, h: Float, now: Long, shown: JSONObject) :
    Face(ctx, s, w, h, now, shown, R.layout.horizon) {
    private val flat = h < 150
    private val broad = w > h * 1.3f
    private val stacked = !broad && h > w * 1.6f
    private val roomy = w >= 266
    private val e = if (flat) 16f else 18f
    private val iw = w - 2 * e

    // The time: thin digits, each one stroke of a pen that flows into the next, in one line or, on
    // a tall widget, in two. All sizes in parts of their height.
    private val colon = 0.4f
    private val cap =
        if (stacked) min(iw / (2 * ROOM.max()), h * 0.2f)
        else
            (4 * ROOM.max() + colon).let {
                if (flat) min(h * 0.34f, iw * (if (roomy) 0.42f else 0.56f) / it)
                else if (broad) min(h * 0.25f, iw * 0.52f / it) else min(iw / it, h * 0.23f)
            }
    private val tall = cap * 1.24f
    private val top = if (flat) 8f else 14f
    private val under = top + tall + if (stacked) cap * 1.2f else 0f
    /** The room that the widest time takes on the left. */
    private val side = e + cap * (4 * ROOM.max() + colon)

    private val hoursH = if (roomy && !broad && h >= 330) 68f else 0f
    private val infoH = if (flat) 22f else if (roomy) 42f else 48f
    private val infoY = h - (if (flat) 9f else 13f) - hoursH - infoH
    /** The heights between which the two ridges run. */
    private val nearH = if (flat) 0f else (h * 0.05f).coerceIn(7f, 26f)
    private val nearY = infoY - 7 - nearH
    private val farH = (h * 0.13f).coerceIn(14f, 74f)
    private val farY = nearY - (if (flat) 6f else h * 0.045f) - farH
    private val orb = (if (flat) 9f else min(iw * 0.047f, h * 0.075f)).coerceIn(9f, 20f)
    private val dateSize = (cap * 0.24f).coerceIn(12f, 17f)
    private val dated =
        !flat && (broad || farY + farH * 0.3f - under - dateSize * 1.35f > orb * 2.6f)
    /** The way of the sun: from the left to the right end of the horizon, over the top. */
    private val way: RectF = run {
        val x0 = (if (broad) side + 12 else e) + orb * 1.7f
        val x1 = w - (if (broad) 10f else e) - orb * 1.7f
        val low = farY + farH * 0.62f
        val y0 = (if (broad) 8f else under + if (dated) dateSize * 1.35f + 2 else 0f) + orb * 1.7f
        RectF(x0, max(min(y0, farY), low - (x1 - x0) * if (broad) 0.62f else 0.46f), x1, low)
    }

    private val far = if (m.pale) blend(m.base, m.hill, 0.36f) else blend(m.base, m.hill, 0.27f)
    private val near = if (m.pale) m.top else blend(m.top, m.glow, 0.045f)
    private val quiet = readable(m.soft, 4.6, near)

    /** The whole landscape is the weather. The clock and the price lie over it. */
    override fun zones() =
        mapOf(
            Zone.SKY to listOf(RectF(4f, 4f, w - 4, h - 4)),
            Zone.PRICE to listOf(handy(till, h - 2)),
            Zone.CLOCK to
                listOf(
                    RectF(
                        4f,
                        4f,
                        if (broad) side + 10 else w - 4,
                        max(46f, under + if (dated) dateSize * 1.35f + 4 else 2f),
                    )
                ),
        )

    private val till
        get() =
            if (flat)
                RectF(
                    gap().let { (a, b) ->
                        if (b - a < NAMES) min(w * 0.54f, b + 3) else a + (b - a) * 0.54f - 5
                    },
                    infoY - 14,
                    w - 4,
                    h - 4,
                )
            else if (roomy) box(w - e - iw * 0.42f - 8, infoY - 8, iw * 0.42f + 16, infoH + 14)
            else box(e - 8, infoY + infoH / 2 - 2, iw + 16, h - infoY - infoH / 2 - 2)

    /** On a flat widget all stands in one line, in letters of this size. */
    private val small = min(17f, iw * 0.09f)

    /**
     * What lies there between the temperature and the price: room for the names of the place and of
     * the coin.
     */
    private fun gap() = e + wide(degrees, small, true) + 9 to w - e - wide(price, small, true) - 9

    /** Where the sun or the moon is: x, y, and which of the two. */
    private fun orbAt(): Triple<Float, Float, Boolean> {
        val days =
            s.weather?.days?.takeIf { it.isNotEmpty() && it[0].start <= now && it.last().set > now }
        val day = 86400000.0
        val part: Double
        val moon: Boolean
        if (days == null) {
            val t =
                Math.floorMod(now + java.util.TimeZone.getDefault().getOffset(now), 86400000L) / day
            moon = t < 0.25 || t >= 0.75
            part = if (moon) ((t + 0.25) % 1) * 2 else (t - 0.25) * 2
        } else {
            val up = days.lastOrNull { it.rise <= now }
            moon = !(up != null && now < up.set)
            part =
                if (!moon) (now - up!!.rise).toDouble() / (up.set - up.rise)
                else {
                    val from = up?.set ?: (days[0].set - day.toLong())
                    val to =
                        days.firstOrNull { it.rise > now }?.rise
                            ?: (days.last().rise + day.toLong())
                    (now - from).toDouble() / (to - from)
                }
        }
        val a = Math.PI * part.coerceIn(0.0, 1.0)
        return Triple(
            way.centerX() - way.width() / 2 * cos(a).toFloat(),
            way.bottom - way.height() * sin(a).toFloat(),
            moon,
        )
    }

    override fun ground(c: Canvas) {
        // A little of the light of the theme lies over the horizon.
        c.drawRect(
            0f,
            0f,
            w * u,
            h * u,
            Soft.paint().apply {
                shader =
                    LinearGradient(
                        0f,
                        (way.bottom - h * 0.42f) * u,
                        0f,
                        way.bottom * u,
                        m.hill.alpha(0),
                        m.hill.alpha(if (m.pale) 42 else 26),
                        Shader.TileMode.CLAMP,
                    )
            },
        )
        // The way of the sun is pressed into the ground as a row of dots, 9 dp apart.
        val line =
            PathMeasure(
                Path().apply {
                    addArc(
                        px(RectF(way.left, way.top, way.right, way.bottom + way.height())),
                        180f,
                        180f,
                    )
                },
                false,
            )
        val n = (line.length / (9 * u)).toInt().coerceAtLeast(2)
        val p = FloatArray(2)
        val r = 1.25f * u
        for (i in 0..n) {
            line.getPosTan(line.length * i / n, p, null)
            c.drawCircle(
                p[0] + 0.7f * u,
                p[1] + 0.8f * u,
                r,
                Soft.paint(m.light.alpha(if (m.pale) 230 else 150)),
            )
            c.drawCircle(p[0], p[1], r, Soft.paint(m.dark.alpha(if (m.pale) 170 else 220)))
        }
    }

    override fun fixed() {
        hide(R.id.colon, stacked)
        views.setImageViewBitmap(
            R.id.colon,
            picture(colon * cap, tall) { c ->
                for (y in floatArrayOf(-0.21f, 0.21f)) c.drawCircle(
                    colon * cap * u / 2,
                    (tall / 2 + y * cap) * u,
                    cap * 0.07f * u,
                    Soft.paint(m.glow),
                )
            },
        )
        val d = orb * 2 * 1.62f + 10
        extent(R.id.orbit, d, d)
        handOf(
            R.id.orbit,
            "setSecondHand",
            picture(d, d) { Soft.comet(it, d * u, m, 5 * u, max(orb * 0.11f, 1.6f) * u) },
        )
        hide(R.id.hours, hoursH == 0f)
        for (k in Ids.THIN) {
            for (i in 1..5 step 2) {
                ink(k[i], m.dark.alpha(if (m.pale) 60 else 120))
                ink(k[i + 1], m.ink)
            }
        }
        // The sun and the moon of the icons: the picture has its own.
        for (i in 0..3) hide(Sky.warm[i])
        for (id in intArrayOf(R.id.s2s, R.id.s3s, R.id.s4s, R.id.s6s, R.id.s7s, R.id.s8s)) tint(
            id,
            m.dark,
        )
    }

    /**
     * The clouds are sheets of paper: light ones on a light ground, with a soft shade below them.
     */
    override fun cool() = if (m.pale) blend(m.cloud, 0xFFFFFFFF.toInt(), 0.78f) else m.cloud

    private fun ink(id: Int, color: Int) =
        views.setColorStateList(
            id,
            "setBackgroundTintList",
            android.content.res.ColorStateList.valueOf(color),
        )

    override val sun
        get() = "rays"

    override fun minutes() {
        val t = say.digits(now)
        if (
            differs("time", t)
        ) { // Each digit takes the room it needs, but the row starts where it would with digits of
            // a middle width: so none moves unless one before it changed too.
            val room = t.map { if (it == ' ') 0f else ROOM[it - '0'] * cap }
            val even = ROOM.average().toFloat() * cap
            val gap = if (stacked) 0f else colon * cap
            val rows = if (stacked) listOf(0..1, 2..3) else listOf(0..3)
            for ((r, row) in rows.withIndex()) {
                val y = top + r * cap * 1.2f
                var x =
                    if (broad) e - cap * 0.05f
                    else
                        (w -
                            gap -
                            row.sumOf {
                                    (if (it < 2 && !stacked) room[it]
                                        else if (stacked && it % 2 == 0) room[it] else even)
                                        .toDouble()
                                }
                                .toFloat()) / 2
                for (i in row) {
                    if (i == 2 && gap > 0) {
                        if (differs("colon@", x)) place(R.id.colon, x, y, gap, tall)
                        x += gap
                    }
                    if (differs("thin$i", x))
                        place(
                            Ids.THIN[i][0],
                            x - cap * 90 / 1432,
                            y + (tall - cap) / 2 - cap * 108 / 1432,
                            cap * 1330 / 1432,
                            cap * 1640 / 1432,
                        )
                    x += room[i]
                }
            }
            hide(R.id.h1, t[0] == ' ')
            views.setContentDescription(R.id.colon, say.clock(now))
        }
        Ids.THIN.forEachIndexed { i, k -> flow("n$i", k, t[i]) }
        // The clouds hang on the sun, on the side where there is more room. A cloud that rains,
        // snows or thunders keeps so high that all this falls above the ridge.
        val (x0, y0, moon) = orbAt()
        val x = half(x0)
        val y = half(y0)
        val code = s.weather?.code(now)
        val page = Sky.page(code ?: 0, !moon)
        val big = orb * if (page in 2..3) 7.4f else 6.8f
        val flip = x < way.centerX()
        val ax =
            when (page) {
                2,
                3 -> 32.9f
                4 -> 29f
                5 -> 24f
                else -> 31f
            } / 48
        val ay =
            when (page) {
                2,
                3 -> 14.9f
                4 -> 17f
                5 -> 22f
                else -> 12f
            } / 48
        val left = x - big * (if (flip) 1 - ax else ax)
        val high =
            if (page < 6) y - big * ay
            else
                min(
                    y - big * ay,
                    max(
                        way.top - big * ay,
                        ridge(left + big * 0.25f, left + big * 0.75f).min() - big * 0.95f,
                    ),
                )
        // A cloud that stands half behind the ridge sinks into a valley under it: else a dark gap
        // would show there.
        val foot = high + big * 40 / 48
        val below =
            if (page in 2..4)
                ridge(
                    left + big * if (flip) 0.34f else 0.25f,
                    left + big * if (flip) 0.75f else 0.66f,
                )
            else listOf(foot)
        val up =
            half(
                high +
                    if (below.min() < foot && below.max() > foot)
                        min(below.max() - foot + 1, big * 0.2f)
                    else 0f
            )
        if (!differs("orb", "$x|$y|$up|$moon|$code")) return
        val d = orb * 2 * 3.4f
        place(R.id.sun, x - d / 2, y - d / 2, d, d)
        place(R.id.glint, x - d / 2, y - d / 2, d, d)
        val far = max(w, h)
        place(R.id.a_rays, x - far, y - far)
        val o = orb * 2 * 1.62f + 10
        place(R.id.orbit, x - o / 2, y - o / 2)
        if (differs("moon", moon))
            views.setImageViewBitmap(
                R.id.sun,
                picture(d, d) { Soft.orb(it, d * u, orb * u, m, moon) },
            )
        weatherIcon(box(left, up, big, big))
        views.setFloat(R.id.sky, "setScaleX", if (flip) -1f else 1f)
    }

    override fun numbers() {
        ridges()
        val x = s.weather
        hide(R.id.date, !dated)
        if (dated)
            line(
                R.id.date,
                say.date(now),
                if (broad) e + 1 else e,
                under,
                if (broad) side - e else iw,
                dateSize,
                m.soft,
                align = if (broad) Gravity.START else Gravity.CENTER_HORIZONTAL,
            )
        val words = x?.let { say.words(it.code(now)) }.orEmpty()
        fun right(y: Float, dp: Float) = priceText(w - e - wide(price, dp, true), y, dp, m.ink)
        if (flat) {
            val q = small
            val y = infoY + (infoH - q * 1.24f) / 2
            temp(e, y, q)
            right(y, q)
            val (x, x1) = gap()
            val rest = x1 - x
            hide(R.id.words)
            if (rest < NAMES)
                for (id in intArrayOf(R.id.place, R.id.coin, R.id.move, R.id.tail)) hide(id)
            else {
                line(R.id.place, city, x, y + q * 0.1f, rest * 0.52f, 12.5f, quiet, name = true)
                moved(
                    move(rest * 0.46f, 12.5f),
                    x + rest * 0.54f,
                    y + q * 0.1f,
                    rest * 0.46f,
                    12.5f,
                    tone2,
                    Gravity.END,
                )
            }
        } else if (roomy) {
            val room = iw * 0.54f
            val tq = fit(degrees, room * 0.62f, 30f, true)
            temp(e, infoY + (infoH - tq * 1.24f) / 2, tq)
            val tx = e + wide(degrees, tq, true) + 9
            val tw = e + room - tx
            line(R.id.place, city, tx, infoY + 3, tw, 13f, quiet, name = true)
            line(R.id.words, words, tx, infoY + 21, tw, 13f, quiet)
            val pq = fit(price, iw * 0.42f, 23f, true)
            moved(
                move(iw * 0.42f, 13f),
                w - e - iw * 0.42f,
                infoY - 1,
                iw * 0.42f,
                13f,
                tone2,
                Gravity.END,
            )
            right(infoY + 15, pq)
        } else {
            val q = min(20f, iw * 0.13f)
            val lh = infoH / 2
            temp(e, infoY + (lh - q * 1.24f) / 2 - 1, q)
            val tw = wide(degrees, q, true) + 8
            line(
                R.id.place,
                city,
                e + tw,
                infoY + (lh - 16) / 2,
                iw - tw,
                12f,
                quiet,
                align = Gravity.END,
                name = true,
            )
            hide(R.id.words)
            val pq = min(18f, iw * 0.117f)
            priceText(e, infoY + lh + (lh - pq * 1.24f) / 2 + 1, pq, m.ink)
            val pw = wide(price, pq, true) + 8
            moved(
                move(iw - pw, 12f),
                e + pw,
                infoY + lh + (lh - 16) / 2 + 1,
                iw - pw,
                12f,
                tone2,
                Gravity.END,
            )
        }
        hours(
            if (hoursH > 0) box(e - 6, h - 8 - hoursH, iw + 12, 66f) else null,
            (iw / 54).toInt().coerceIn(4, 8),
            2,
            quiet,
        )
    }

    private val tone2
        get() = readable(tone, 4.6, near)

    /** Where the line of the price ends. */
    private val end = w - if (flat) 22f else 30f

    /** How high the far ridge stands between two places. */
    private fun ridge(x0: Float, x1: Float): List<Float> {
        val at = Soft.curve(trace ?: return listOf(farY), 0f, end, farY, farY + farH).second
        return at.indices
            .filter { at[min(it + 1, at.size - 1)].x >= x0 && at[max(it - 1, 0)].x <= x1 }
            .map { at[it].y }
            .ifEmpty { listOf(at.last().y) }
    }

    private fun ridges() {
        val y0 = farY - 26
        val b = trace
        val (ox, _, moon) = orbAt()
        val x = s.weather?.next(now, 25)?.map { it.second }
        if (differs("ridge@", "")) over(R.id.ridge, box(0f, y0, w, h - y0))
        hide(R.id.pulse, b == null)
        turn("ridge", RIDGE, "${b.hashCode()}|${x.hashCode()}|${(ox / 6).roundToInt()}|$moon") {
            picture(w, h - y0, sqrt(1.3e6f / (w * (h - y0) * u * u)).coerceAtMost(1f)) { c ->
                c.translate(0f, -y0 * u)
                c.clipPath(plate())
                val (line, at) =
                    Soft.curve(
                        b ?: List(9) { sin(it * 0.9) + sin(it * 0.43) },
                        0f,
                        end * u,
                        farY * u,
                        (farY + farH) * u,
                    )
                line.lineTo((w + 40) * u, at.last().y)
                val light = if (moon) m.night else m.sun
                Soft.hill(
                    c,
                    line,
                    w * u,
                    h * u,
                    farY * u,
                    far,
                    m,
                    u,
                    RadialGradient(
                        ox * u,
                        way.bottom * u,
                        max(way.width() * 0.42f, 40f) * u,
                        light,
                        light.alpha(0),
                        Shader.TileMode.CLAMP,
                    ),
                )
                if (b != null) {
                    val p = at.last()
                    c.drawCircle(p.x, p.y, 6.5f * u, Soft.paint(blend(far, m.dark, 0.35f)))
                    c.drawCircle(p.x, p.y, 3.8f * u, Soft.paint(m.ink))
                }
                val edge =
                    Soft.curve(
                            x?.takeIf { it.size > 2 } ?: List(9) { cos(it * 0.7) },
                            -4 * u,
                            (w + 4) * u,
                            if (flat) infoY * u - 3 * u else nearY * u,
                            if (flat) infoY * u - 1 * u else (nearY + nearH) * u,
                        )
                        .first
                Soft.hill(c, edge, w * u, h * u, nearY * u, near, m, u)
                rim(c)
                if (b != null)
                    place(R.id.pulse, at.last().x / u - 13, at.last().y / u - 13, 26f, 26f)
            }
        }
        if (differs("pulse", "")) tint(R.id.pulse0, m.ink)
    }

    /** It goes in steps of half a dp. */
    private fun half(v: Float) = (v * 2).roundToInt() / 2f

    /** The names need this much room. */
    private companion object {
        const val NAMES = 130
        val RIDGE = intArrayOf(R.id.ridge, R.id.ridgea, R.id.ridgeb)
        /** The room of each digit from 0 to 9, as in flow.json. */
        val ROOM =
            floatArrayOf(1150f, 860f, 984f, 1000f, 1080f, 1030f, 1040f, 930f, 1038f, 1048f).map {
                it / 1432
            }
    }
}
