package app.softclock

import android.content.Context
import android.graphics.*
import android.view.Gravity
import kotlin.math.*
import org.json.JSONObject

/**
 * The instruments: a clock with hands in a ring that shows the weather of the next 12 hours, a
 * gauge for the temperature between the low and the high of the day, and one for the price between
 * the low and the high of the time that the person chose.
 */
class GaugesFace(ctx: Context, s: Store, w: Float, h: Float, now: Long, shown: JSONObject) :
    Face(ctx, s, w, h, now, shown, R.layout.gauges) {
    private val clock: RectF
    private var one: RectF? = null
    private var two: RectF? = null
    /** Boxes for words: below or beside the gauges, or instead of them where there is no room. */
    private val left: RectF
    private val right: RectF
    private val kind: Int

    init {
        val e = if (h < 150) 12f else 14f
        val iw = w - 2 * e
        val ih = h - 2 * e
        val broad = w > h * 1.3f
        if (broad && h >= 150) { // The clock between two gauges, as in a car.
            val g = min(iw * 0.262f, ih - 38)
            val d = min(iw - 2 * g - 14, ih)
            val y = e + (ih - g - 38) / 2
            clock = box(w / 2 - d / 2, e + (ih - d) / 2, d, d)
            one = box(e, y, g, g)
            two = box(w - e - g, y, g, g)
            left = box(e - 6, y + g + 3, g + 12, 35f)
            right = box(w - e - g - 6, y + g + 3, g + 12, 35f)
            kind = BELOW
        } else if (broad && w >= 280) {
            clock = box(e, e, ih, ih)
            one = box(e + ih + 10, e, ih, ih)
            two = box(e + 2 * ih + 20, e, ih, ih)
            val x = e + 3 * ih + 32
            left = box(x, e, w - e - x, ih / 2)
            right = box(x, e + ih / 2, w - e - x, ih / 2)
            kind = BESIDE
        } else if (broad) {
            clock = box(e, e, ih, ih)
            val x = e + ih + 8
            left = box(x, e, w - e - x, ih / 2 - 2)
            right = box(x, e + ih / 2 + 2, w - e - x, ih / 2 - 2)
            kind = PLAIN
        } else if (iw >= 230) {
            val g = min(iw * 0.37f, ih * 0.335f)
            val d = min(iw * 0.8f, ih - g - 38 - 14)
            val gap = (ih - d - g - 38) / 2
            val y = e + gap * 0.4f + d + gap * 1.3f
            val off = iw * 0.25f
            clock = box(w / 2 - d / 2, e + gap * 0.3f, d, d)
            one = box(w / 2 - off - g / 2, y, g, g)
            two = box(w / 2 + off - g / 2, y, g, g)
            left = box(w / 2 - 2 * off, y + g + 2, 2 * off - 6, 36f)
            right = box(w / 2 + 6, y + g + 2, 2 * off - 6, 36f)
            kind = BELOW
        } else if (h > w * 1.6f) {
            val g = min(iw * 0.72f, (ih - iw - 60) / 2).coerceAtLeast(60f)
            val d = min(iw, ih - 2 * g - 56)
            val gap = (ih - d - 2 * g - 40) / 2
            val y = e + d + gap
            clock = box(w / 2 - d / 2, e, d, d)
            one = box(w / 2 - g / 2, y, g, g)
            two = box(w / 2 - g / 2, y + g + 20 + gap, g, g)
            left = box(e, y + g + 1, iw, 19f)
            right = box(e, y + 2 * g + 21 + gap, iw, 19f)
            kind = BELOW
        } else {
            val p = min(ih * 0.28f, 54f)
            val d = min(iw, ih - p - 9)
            val half = (iw - 8) / 2
            clock = box(w / 2 - d / 2, e, d, d)
            left = box(e, h - e - p, half, p)
            right = box(e + half + 8, h - e - p, half, p)
            kind = PILLS
        }
    }

    override fun zones(): Map<Zone, List<RectF>> {
        fun both(g: RectF?, r: RectF) = RectF(g ?: r).apply { if (kind == BELOW) union(r) }
        // Beside the gauges stand four lines: the date, two for the weather, and the limits of the
        // price.
        val y = clock.centerY()
        val lh = LINE * 1.45f
        fun lines(a: Float, b: Float) =
            if (kind == BESIDE) RectF(left.left - 6, a, w - 4, b) else null
        return parts(
            clock,
            both(one, left),
            both(two, right),
            lines(y - lh, y + lh),
            lines(y + lh, h - 4),
        )
    }

    override fun ground(c: Canvas) {
        Soft.dial(c, clock.left * u, clock.top * u, clock.width() * u, m)
        Soft.ticks(c, clock.left * u, clock.top * u, clock.width() * u, m)
        for (g in listOfNotNull(one, two)) Soft.gauge(c, g.left * u, g.top * u, g.width() * u, m)
        if (kind == PILLS)
            for (r in listOf(left, right)) Soft.sunken(
                c,
                px(r),
                min(18f, r.height() / 2) * u,
                2.8f * u,
                m,
            )
    }

    override fun fixed() {
        val d = clock.width()
        for (id in intArrayOf(R.id.hands, R.id.ring, R.id.cap, R.id.glint)) over(id, clock)
        val t = max(d * 0.042f, 4f)
        views.setImageViewBitmap(R.id.glint0, picture(d, d, 0.5f) { Soft.streak(it, d * u, m) })
        fun hand(which: String, len: Float, tail: Float, thick: Float, color: Int) {
            val hw = thick * 5
            handOf(
                R.id.hands,
                which,
                picture(hw, d) {
                    Soft.hand(it, hw * u, d * u, len * d * u, tail * d * u, thick * u, color, m)
                },
            )
        }
        hand("setHourHand", 0.166f, 0f, t, m.ink)
        hand("setMinuteHand", 0.28f, 0f, t * 0.72f, blend(m.ink, m.soft, 0.25f))
        hand(
            "setSecondHand",
            0.315f,
            0.075f,
            max(t * 0.27f, 1.5f),
            if (m.glow == m.spot) m.glow else m.spot.takeIf { it != m.ink } ?: m.glow,
        )
        views.setImageViewBitmap(
            R.id.cap,
            picture(d, d) { c ->
                val x = d * u / 2
                val r = d * u * 0.04f
                Soft.raised(c, RectF(x - r, x - r, x + r, x + r), r, r * 0.22f, m)
                c.drawCircle(x, x, r * 0.34f, Soft.paint(m.glow))
            },
        )
        if (kind == PLAIN || kind == PILLS) hide(R.id.name)
        one?.let { over(R.id.arc1, it) }
        two?.let { over(R.id.arc2, it) }
    }

    /**
     * The hands turn by themselves. With each minute a light runs once round the ring. The date
     * stands below the middle, or above it while the minute hand points down.
     */
    override fun minutes() {
        val min = Math.floorMod((now + java.util.TimeZone.getDefault().getOffset(now)) / 60000, 60)
        if (differs("minute", min)) {
            views.setContentDescription(R.id.hands, say.clock(now))
            if (!fresh) play("glint", R.id.glint)
        }
        val low = min !in 23..37
        if (differs("spot", low)) views.setBoolean(R.id.dates, "setEnabled", low)
    }

    override fun numbers() {
        val d = clock.width()
        val x = s.weather
        hide(R.id.dates, d < 120)
        if (d >= 120) {
            val z = (d * 0.062f).coerceIn(9.5f, 15f)
            if (differs("dates@", "")) over(R.id.dates, clock)
            for ((id, y) in listOf(R.id.date to 0.721f, R.id.date2 to 0.279f)) line(
                id,
                say.date(now),
                d * 0.24f,
                d * y - z * 0.675f,
                d * 0.52f,
                z,
                m.soft,
                align = Gravity.CENTER_HORIZONTAL,
            )
        }
        val ahead = ahead()
        turn("ring", RING, "$ahead") { picture(d, d, 0.66f) { ring(it, d * u, ahead) } }
        val b = s.coin
        val day = x?.day(now)
        val temp = x?.temp(now)
        one?.let { r ->
            val g = r.width()
            val low = if (day != null) min(day.low, temp!!) else 0.0
            val high = if (day != null) max(day.high, temp!!) else 1.0
            turn("arc1", ONE, "$temp|$low|$high|${s.fahrenheit}") {
                picture(g, g) { c ->
                    if (temp != null) {
                        Soft.level(
                            c,
                            g * u,
                            ((temp - low) / (high - low).coerceAtLeast(0.1)).toFloat(),
                            m.sun,
                            m,
                        )
                        ends(c, g, say.temp(low, s.fahrenheit), say.temp(high, s.fahrenheit))
                    }
                }
            }
            val z = fit(degrees, g * 0.52f, g * 0.2f, true)
            val icon = if (x == null) 0f else g * 0.27f
            weatherIcon(box(r.centerX() - icon / 2, r.top + g * 0.245f, icon, icon))
            temp(
                r.centerX() - wide(degrees, z, true) / 2,
                r.top + g * (if (icon > 0) 0.6f else 0.5f) - z * 0.62f,
                z,
            )
        }
        two?.let { r ->
            val g = r.width()
            turn("arc2", TWO, "$code|$tone|${b?.price}|${b?.low}|${b?.high}|${trace != null}") {
                picture(g, g) { c ->
                    if (b != null) {
                        if (trace != null)
                            Soft.level(
                                c,
                                g * u,
                                if (b.high > b.low) ((b.price - b.low) / (b.high - b.low)).toFloat()
                                else 0.5f,
                                tone,
                                m,
                            )
                        val z = fit(code, g * 0.36f, max(g * 0.094f, 9f), true)
                        c.drawText(
                            code,
                            g * u / 2,
                            g * 0.955f * u,
                            Soft.text(z * u, m.soft, Soft.bold).apply {
                                textAlign = Paint.Align.CENTER
                            },
                        )
                    }
                }
            }
            val sum = priceFor(g * 0.57f, g * 0.17f)
            val z = fit(sum, g * 0.57f, g * 0.17f, true)
            val y = 0.12f * g
            moved(
                if (trace == null) code else change,
                r.left + g * 0.23f,
                r.top + g * 0.31f,
                g * 0.54f,
                y,
                tone,
                Gravity.CENTER_HORIZONTAL,
            )
            priceText(0f, r.top + g * 0.55f - z * 0.62f, z, m.ink, r.centerX(), sum)
        }
        when (kind) {
            BELOW -> {
                val rows = if (left.height() >= 30) 2 else 1
                val lh = left.height() / rows
                val z = min(13f, lh * 0.76f)
                val mid = Gravity.CENTER_HORIZONTAL
                if (rows == 2) {
                    line(
                        R.id.place,
                        city,
                        left.left,
                        left.top,
                        left.width(),
                        z,
                        m.soft,
                        align = mid,
                        name = true,
                    )
                    line(
                        R.id.words,
                        x?.let { say.words(it.code(now)) }.orEmpty(),
                        left.left,
                        left.top + lh,
                        left.width(),
                        z,
                        m.soft,
                        align = mid,
                    )
                    line(
                        R.id.name,
                        timed(title, right.width(), z),
                        right.left,
                        right.top,
                        right.width(),
                        z,
                        m.soft,
                        align = mid,
                        name = true,
                    )
                    line(
                        R.id.range,
                        range(right.width(), z),
                        right.left,
                        right.top + lh,
                        right.width(),
                        z,
                        m.soft,
                        align = mid,
                    )
                } else {
                    line(
                        R.id.place,
                        city,
                        left.left,
                        left.top,
                        left.width(),
                        z,
                        m.soft,
                        align = mid,
                        name = true,
                    )
                    hide(R.id.words)
                    hide(R.id.range)
                    line(
                        R.id.name,
                        timed(title, right.width(), z),
                        right.left,
                        right.top,
                        right.width(),
                        z,
                        m.soft,
                        align = mid,
                        name = true,
                    )
                }
            }
            BESIDE -> {
                val z = LINE
                val lh = z * 1.45f
                val y = clock.centerY() - 2 * lh
                line(R.id.name, say.date(now), left.left, y, left.width(), z, m.ink, true)
                line(R.id.place, city, left.left, y + lh, left.width(), z, m.soft, name = true)
                line(
                    R.id.words,
                    x?.let { say.words(it.code(now)) }.orEmpty(),
                    left.left,
                    y + 2 * lh,
                    left.width(),
                    z,
                    m.soft,
                )
                line(
                    R.id.range,
                    timed(range(left.width(), z), left.width(), z),
                    left.left,
                    y + 3 * lh,
                    left.width(),
                    z,
                    m.soft,
                )
            }
            else -> { // Words in place of the gauges.
                hide(R.id.words)
                hide(R.id.range)
                weatherIcon(box(0f, 0f, 0f, 0f))
                val air = if (kind == PILLS) 9f else 0f
                fun pair(
                    r: RectF,
                    text: String,
                    head: (Float, Float, Float) -> Unit,
                    big: (Float, Float) -> Unit,
                ) {
                    val room = r.width() - 2 * air
                    val slim = r.height() < 34
                    val z = min(12f, r.height() * 0.27f)
                    val q = fit(text, room, min(20f, r.height() * if (slim) 0.56f else 0.42f), true)
                    val all = (if (slim) 0f else z * 1.35f) + q * 1.24f
                    var y = r.top + (r.height() - all) / 2
                    if (!slim) {
                        head(y, room, z)
                        y += z * 1.35f
                    }
                    big(y, q)
                }
                if (left.height() < 34)
                    for (id in intArrayOf(R.id.place, R.id.coin, R.id.move, R.id.tail)) hide(id)
                pair(
                    left,
                    degrees,
                    { y, room, z ->
                        line(R.id.place, city, left.left + air, y, room, z, m.soft, name = true)
                    },
                ) { y, q ->
                    temp(left.left + air, y, q)
                }
                pair(
                    right,
                    priceFor(right.width() - 2 * air, 20f),
                    { y, room, z -> moved(move(room, z), right.left + air, y, room, z, tone) },
                ) { y, q ->
                    priceText(
                        right.left + air,
                        y,
                        q,
                        m.ink,
                        price = priceFor(right.width() - 2 * air, 20f),
                    )
                }
            }
        }
    }

    /**
     * The low and the high of that time, without the sign of the dollar; nothing if it would be too
     * small to read.
     */
    private fun range(room: Float, dp: Float): String {
        val b = s.coin?.takeIf { trace != null } ?: return ""
        val n = say.places(b.price)
        return listOf(b.low, b.high)
            .joinToString(" – ") { say.price(it, n).replace("$", "").trim('\u00A0') }
            .takeIf { fit(it, room - 1, dp, false) >= 9.5f }
            .orEmpty()
    }

    private fun ends(c: Canvas, g: Float, low: String, high: String) {
        val p =
            Soft.text(max(g * 0.088f, 8.5f) * u, m.soft).apply { textAlign = Paint.Align.CENTER }
        c.drawText(low, g * 0.24f * u, g * 0.965f * u, p)
        c.drawText(high, g * 0.76f * u, g * 0.965f * u, p)
    }

    /**
     * The next 12 hours stand in the ring at their places on the dial. The colours tell the
     * weather; the present hour is lit in full.
     */
    private fun ring(c: Canvas, d: Float, ahead: List<Triple<Int, Int, Boolean>>) {
        val i = Soft.knob(d) / 2
        val box = RectF(i, i, d - i, d - i)
        ahead.forEachIndexed { n, (hour, page, light) ->
            val sun = if (light) m.sun else blend(m.hollow, m.moon, if (m.pale) 0.75f else 0.5f)
            val color =
                when (page) {
                    0,
                    1 -> sun
                    2,
                    3 -> blend(sun, m.cloud, 0.45f)
                    4 -> blend(m.hollow, m.cloud, 0.72f)
                    5 -> blend(m.hollow, m.cloud, 0.45f)
                    7 -> m.ink
                    8 -> m.glow
                    else -> m.wet
                }
            val p = Soft.line(color, d * 0.03f)
            val a = hour * 30f - 90 + 5.2f
            val sweep = 19.6f
            if (n == 0)
                c.drawArc(
                    box,
                    a,
                    sweep,
                    false,
                    Soft.line(color.alpha(110), d * 0.042f).apply {
                        maskFilter = BlurMaskFilter(d * 0.024f, BlurMaskFilter.Blur.NORMAL)
                    },
                )
            else p.alpha = 205
            c.drawArc(box, a, sweep, false, p)
        }
    }

    /** The hour on the dial, the sky, and whether it is light, 12 times. */
    private fun ahead(): List<Triple<Int, Int, Boolean>> {
        val x = s.weather ?: return emptyList()
        val cal = java.util.Calendar.getInstance()
        return x.next(now, 12).map { (t, _, code) ->
            val light = x.light(t + 1800000)
            Triple(
                cal.apply { timeInMillis = t }[java.util.Calendar.HOUR],
                Sky.page(code, light),
                light,
            )
        }
    }

    private companion object {
        val RING = intArrayOf(R.id.ring, R.id.ringa, R.id.ringb)
        val ONE = intArrayOf(R.id.arc1, R.id.arc1a, R.id.arc1b)
        val TWO = intArrayOf(R.id.arc2, R.id.arc2a, R.id.arc2b)
        const val BELOW = 0
        const val BESIDE = 1
        const val PLAIN = 2
        const val PILLS = 3
        const val LINE = 12.5f
    }
}
