package app.softclock

import android.content.Context
import android.graphics.*
import android.view.Gravity
import kotlin.math.*
import org.json.JSONObject

/**
 * The flip clock: big pages for the hours and the minutes, a wheel with the seconds between them, a
 * leaf of the calendar and the price on small flaps.
 */
class PagesFace(ctx: Context, s: Store, w: Float, h: Float, now: Long, shown: JSONObject) :
    Face(ctx, s, w, h, now, shown, R.layout.pages) {
    private val tray: RectF
    private val hh: RectF
    private val mm: RectF
    private var drum: RectF? = null
    private var leaf: RectF? = null
    private val sky: RectF
    private val coin: RectF
    private val pad = if (h < 150 || w < 230) 6f else 8f
    private val stacked: Boolean
    private var parted = false
    private var ahead: RectF? = null

    init {
        val e = if (h < 150) 12f else 14f
        val iw = w - 2 * e
        val ih = h - 2 * e
        val broad = w > h * 1.3f
        fun row(
            x: Float,
            y: Float,
            tw: Float,
            th: Float,
            dw: Float,
            gap: Float,
        ): Pair<RectF, RectF> {
            if (dw > 0) drum = box(x + tw + gap, y, dw, th)
            return box(x, y, tw, th) to box(x + tw + 2 * gap + dw, y, tw, th)
        }
        if (broad && h >= 150) { // The tray across, the numbers in a row below it.
            val foot = (ih * 0.3f).coerceIn(44f, 120f)
            tray = box(e, e, iw, ih - foot - 11)
            val th = tray.height() - 2 * pad
            val dw = if (iw >= 260) 28f else 0f
            val gap = if (dw > 0) 6f else 4f
            val pw = if (iw >= 320) th * 0.7f else 0f
            val tw = (iw - 2 * pad - dw - 2 * gap - if (pw > 0) pw + 10 else 0f) / 2
            val (a, b) = row(e + pad, e + pad, tw, th, dw, gap)
            hh = a
            mm = b
            if (pw > 0) leaf = box(b.right + 10, e + pad, pw, th)
            sky = box(e, h - e - foot, iw * 0.45f, foot)
            coin = box(e + iw * 0.45f + 14, h - e - foot, iw * 0.55f - 14, foot)
            parted = true
            stacked = false
        } else if (broad) { // A low one, long or short.
            val long = w >= 280
            tray = box(e, e, iw * 0.56f, ih)
            val th = ih - 2 * pad
            val dw = if (long) 24f else 0f
            val gap = if (long) 5f else 2f
            val tw = (tray.width() - 2 * pad - dw - 2 * gap) / 2
            val (a, b) = row(e + pad, e + pad, tw, th, dw, gap)
            hh = a
            mm = b
            val x = tray.right + if (long) 14 else 10
            sky = box(x, e, w - e - x, ih * 0.46f)
            coin = box(x, e + ih * 0.5f, w - e - x, ih * 0.5f)
            stacked = false
        } else if (iw >= 230) { // The large one.
            val foot = (ih * if (h >= 470) 0.25f else 0.225f).coerceIn(70f, 140f)
            val dw = 32f
            val tw = (iw - 2 * pad - dw - 14) / 2
            val th = min(ih - 2 * foot - 28 - 2 * pad, tw * 1.24f)
            val gap = (ih - 2 * foot - th - 2 * pad) / 2
            tray = box(e, e, iw, th + 2 * pad)
            val (a, b) = row(e + pad, e + pad, tw, th, dw, 7f)
            hh = a
            mm = b
            val y = tray.bottom + gap
            val lw = foot * 0.74f
            leaf = box(e + 3, y + 2, lw, foot - 4)
            val x = e + lw + 14
            val rest = w - e - x
            val hw = if (rest >= 230) rest * 0.43f else 0f
            sky = box(x, y, rest - hw, foot)
            if (hw > 0) ahead = box(x + rest - hw, y, hw, foot)
            coin = box(e, y + foot + gap, iw, foot)
            stacked = false
        } else { // A narrow one: two pages side by side, or one above the other if it is tall.
            val tall = h > w * 1.6f
            val foot = if (tall) (ih * 0.2f).coerceIn(40f, 84f) else (ih * 0.17f).coerceIn(20f, 60f)
            val gap = if (tall) 10f else 5f
            tray = box(e, e, iw, ih - 2 * foot - gap - if (tall) 12 else 7)
            stacked = tall
            if (tall) {
                val th = (tray.height() - 3 * pad) / 2
                hh = box(e + pad, e + pad, iw - 2 * pad, th)
                mm = box(e + pad, e + 2 * pad + th, iw - 2 * pad, th)
            } else {
                val tw = (iw - 2 * pad - 4) / 2
                val (a, b) = row(e + pad, e + pad, tw, tray.height() - 2 * pad, 0f, 2f)
                hh = a
                mm = b
            }
            sky = box(e + 2, h - e - 2 * foot - gap, iw - 4, foot)
            coin = box(e + 2, h - e - foot, iw - 4, foot)
        }
    }

    override fun zones() =
        parts(
            tray,
            RectF(
                max(sky.left - 6, 4f),
                sky.top - 4,
                ahead?.right?.plus(6) ?: if (parted) sky.right + 6 else w - 8,
                sky.bottom + 4,
            ),
            RectF(max(coin.left - 6, 4f), coin.top - 4, w - 8, coin.bottom + 6),
        )

    private val round = min(hh.height() * 0.13f, 18f)
    private val ink =
        Soft.filled(ctx, "00", hh.width() * 0.8f * u, hh.height() * 0.64f * u, 640, m.ink)

    override fun ground(c: Canvas) {
        Soft.sunken(c, px(tray), (round + pad) * u, 3f * u, m)
        c.save()
        c.clipPath(
            Path().apply {
                addRoundRect(px(tray), (round + pad) * u, (round + pad) * u, Path.Direction.CW)
            }
        )
        for (r in listOfNotNull(hh, mm, leaf?.takeIf { it.top < tray.bottom })) {
            Soft.raised(c, px(r), round * u, 2.2f * u, m)
        }
        drum?.let { Soft.sunken(c, px(it), 7 * u, 2f * u, m) }
        c.restore()
        leaf?.takeIf { it.top > tray.bottom }?.let { Soft.raised(c, px(it), 14 * u, 2.6f * u, m) }
        if (parted) {
            val x = (sky.right + 5) * u
            val y0 = (sky.top + 6) * u
            val y1 = (sky.bottom - 6) * u
            c.drawLine(x, y0, x, y1, Soft.line(m.dark.alpha(150), 1.4f * u))
            c.drawLine(x + 1.4f * u, y0, x + 1.4f * u, y1, Soft.line(m.light.alpha(150), 1.2f * u))
        }
    }

    private fun leaf(
        all: Int,
        box: Int,
        ua: IntArray,
        ub: IntArray,
        la: IntArray,
        lb: IntArray,
        hinge: Int,
    ) =
        Leaf(
            all,
            box,
            intArrayOf(ua[0], ub[0]),
            intArrayOf(la[0], lb[0]),
            intArrayOf(ua[1], ub[1]),
            intArrayOf(la[1], lb[1]),
            intArrayOf(ua[2], ub[2]),
            intArrayOf(la[2], lb[2]),
            hinge,
        )

    private val hours =
        leaf(
            R.id.hh,
            R.id.hhl,
            intArrayOf(R.id.hhua, R.id.hhuap, R.id.hhuas),
            intArrayOf(R.id.hhub, R.id.hhubp, R.id.hhubs),
            intArrayOf(R.id.hhda, R.id.hhdap, R.id.hhdas),
            intArrayOf(R.id.hhdb, R.id.hhdbp, R.id.hhdbs),
            R.id.hhx,
        )
    private val mins =
        leaf(
            R.id.mm,
            R.id.mml,
            intArrayOf(R.id.mmua, R.id.mmuap, R.id.mmuas),
            intArrayOf(R.id.mmub, R.id.mmubp, R.id.mmubs),
            intArrayOf(R.id.mmda, R.id.mmdap, R.id.mmdas),
            intArrayOf(R.id.mmdb, R.id.mmdbp, R.id.mmdbs),
            R.id.mmx,
        )

    private fun half(text: String, upper: Boolean) =
        picture(hh.width(), hh.height() / 2) { c ->
            if (!upper) c.translate(0f, -hh.height() * u / 2)
            Soft.leaf(c, hh.width() * u, hh.height() * u, round * u, text, ink, m)
        }

    override fun fixed() {
        val tw = hh.width()
        val th = hh.height()
        val r = round * u
        fun shade(upper: Boolean) =
            picture(tw, th / 2, 0.34f) { c ->
                if (!upper) c.translate(0f, -th * u / 2)
                c.drawRoundRect(
                    0f,
                    0f,
                    tw * u,
                    th * u,
                    r,
                    r,
                    Soft.paint().apply {
                        shader =
                            LinearGradient(
                                0f,
                                0f,
                                0f,
                                th * u,
                                intArrayOf(
                                    m.dark.alpha(150),
                                    m.dark.alpha(215),
                                    m.dark.alpha(190),
                                    m.dark.alpha(90),
                                ),
                                floatArrayOf(0f, 0.499f, 0.501f, 1f),
                                Shader.TileMode.CLAMP,
                            )
                    },
                )
            }
        val up = shade(true)
        val low = shade(false)
        val lip =
            picture(tw + 6, 16f) { c ->
                c.translate(3 * u, 0f)
                Soft.hinge(c, tw * u, 16 * u, u, m)
            }
        for ((k, b) in listOf(hours to hh, mins to mm)) {
            over(k.all, b)
            views.setImageViewBitmap(k.hinge, lip)
            extent(k.hinge, tw, 16f)
            for (i in 0..1) { // Both halves turn round the hinge between them.
                for (id in intArrayOf(k.up[i], k.low[i])) {
                    extent(id, tw, th / 2)
                    views.setFloat(id, "setPivotX", tw * u / 2)
                }
                views.setFloat(k.up[i], "setPivotY", th * u / 2)
                views.setFloat(k.low[i], "setPivotY", 0f)
                views.setImageViewBitmap(k.upShade[i], up)
                views.setImageViewBitmap(k.lowShade[i], low)
            }
        }
        val d = drum
        hide(R.id.drum, d == null)
        if (d != null) {
            over(R.id.drum, d)
            val side = d.height() * 1.7f
            place(R.id.wheel, 3f, (d.height() - side) / 2, side, side)
            handOf(
                R.id.wheel,
                "setSecondHand",
                picture(side, side, (620 / (side * u)).coerceAtMost(1f)) {
                    Soft.wheel(ctx, it, side * u, u, m)
                },
            )
            views.setImageViewBitmap(
                R.id.lens,
                picture(d.width(), d.height()) {
                    Soft.lens(it, d.width() * u, d.height() * u, u, m)
                },
            )
        }
        leaf?.let { over(R.id.leaf, it) }
        hide(R.id.leaf, leaf == null)
    }

    override fun minutes() {
        val t = say.digits(now)
        flap("hh", hours, t.take(2).trim(), ::half)
        flap("mm", mins, t.drop(2), ::half)
        if (differs("clock", t)) views.setContentDescription(R.id.hh, say.clock(now))
        val half = say.half(now)
        val z = min(11f, hh.height() * 0.13f)
        if (differs("half", half)) {
            if (half.isEmpty() || fit(half, hh.width() / 2 - 1, z, true) < 8.4f) hide(R.id.half)
            else
                line(
                    R.id.half,
                    half,
                    hh.left + 9,
                    hh.bottom - z * 1.35f - 5,
                    hh.width() / 2,
                    z,
                    m.soft,
                    true,
                )
        }
    }

    override fun numbers() {
        weather(sky, true, if (stacked || w < 280) 2f else 6f, 34f)
        coin()
        hours(ahead, 3, if (h >= 470) 3 else 2, m.soft)
        leaf?.let { r ->
            listOf(say.day(now), say.number(now), say.month(now)).let { t ->
                turn("leaf", LEAF, "$t") { calendar(r, t) }
            }
        }
    }

    /** A leaf of the calendar: the day of the week on a bright strip, the date, the month. */
    private fun calendar(r: RectF, t: List<String>) =
        picture(r.width(), r.height()) { c ->
            val p = px(box(0f, 0f, r.width(), r.height()))
            val q = (if (r.top < tray.bottom) round else 14f) * u
            val strip = p.height() * 0.27f
            val on =
                if (contrast(m.glow, 0xFFFFFFFF.toInt()) >= 3.4) 0xFFFFFFFF.toInt()
                else blend(m.glow, 0xFF000000.toInt(), 0.82f)
            c.clipPath(Path().apply { addRoundRect(p, q, q, Path.Direction.CW) })
            c.drawRect(
                p,
                Soft.paint().apply {
                    shader =
                        LinearGradient(
                            0f,
                            0f,
                            p.right * 0.2f,
                            p.bottom,
                            blend(m.top, m.light, 0.35f),
                            m.low,
                            Shader.TileMode.CLAMP,
                        )
                },
            )
            c.drawRect(
                0f,
                0f,
                p.right,
                strip,
                Soft.paint().apply {
                    shader =
                        LinearGradient(
                            0f,
                            0f,
                            0f,
                            strip,
                            blend(m.glow, 0xFFFFFFFF.toInt(), 0.1f),
                            m.glow,
                            Shader.TileMode.CLAMP,
                        )
                },
            )
            fun put(text: String, y: Float, dp: Float, color: Int, bold: Boolean) {
                val z =
                    Soft.text(
                            fit(text, r.width() - 10, dp, bold) * u,
                            color,
                            if (bold) Soft.bold else Soft.face,
                        )
                        .apply { textAlign = Paint.Align.CENTER }
                c.drawText(text, p.centerX(), y - (z.ascent() + z.descent()) / 2, z)
            }
            put(t[0].uppercase(ctx.tongue), strip / 2, r.height() * 0.155f, on, true)
            put(t[2], p.height() * 0.86f, r.height() * 0.135f, m.soft, false)
            val z = Soft.filled(ctx, "26", p.width() * 0.62f, p.height() * 0.32f, 640, m.ink, 110)
            c.drawText(t[1], p.centerX(), p.height() * 0.545f + Soft.CAP * z.textSize / 2, z)
        }

    // ---- The price: each digit on a flap of its own ----
    private val flaps = coin.width() >= 150 && coin.height() >= 42
    private val split = coin.width() >= 300
    private val cellH = min(coin.height() * 0.58f, 42f)

    private fun coin() {
        val r = coin
        val b = s.coin
        val t = b?.let { say.figure(it.price) }
        val dot = t?.indexOf('.') ?: -1
        val n = t?.replace(".", "")
        val on = flaps && n != null && n.length <= Ids.FLAPS.size
        hide(R.id.cells, !on)
        hide(R.id.unit, !on)
        hide(R.id.flaps, !on)
        hide(R.id.price, on)
        val slim = r.height() < 40
        val small = min(13f, r.height() * 0.24f)
        if (!on) {
            val side = r.width() >= 120 && slim
            val big =
                fit(
                    price,
                    if (side) r.width() * 0.6f else r.width(),
                    min(24f, if (slim) r.height() * 0.62f else r.height() * 0.42f),
                    true,
                )
            val all = (if (slim) 0f else small * 1.35f + 1) + big * 1.24f
            var y = r.top + (r.height() - all) / 2
            if (!slim) {
                moved(move(r.width(), small), r.left, y, r.width(), small, tone)
                y += small * 1.35f + 1
            } else if (side) {
                val x = wide(price, big, true) + 8
                moved(
                    move(r.width() - x, 13f),
                    r.left + x,
                    r.top + (r.height() - 13 * 1.35f) / 2,
                    r.width() - x,
                    13f,
                    tone,
                    Gravity.END,
                )
            } else {
                hide(R.id.coin)
                hide(R.id.move)
                hide(R.id.tail)
            }
            priceText(r.left, y, big, m.ink)
            spark(null)
            return
        }
        // Digits in threes, with a little air between the thousands; or a point before the cents.
        n!!
        val room = if (split) r.width() * 0.52f else r.width()
        val first = say.dollarFirst
        val coinW = cellH * 0.5f
        val air = 3f
        val gap = if (dot > 0) 7f else 5f
        val breaks = if (dot > 0) 1 else (n.length - 1) / 3
        val cw =
            min(cellH * 0.8f, (room - coinW - 4 - (n.length - 1) * air - breaks * gap) / n.length)
        val all = n.length * cw + (n.length - 1) * air + breaks * gap
        val y = r.top + (r.height() - cellH - small * 1.35f - 5) / 2
        val cy = y + small * 1.35f + 5
        val x0 = r.left + if (first) coinW + 2 else 0f
        moved(move(room, small), r.left + if (first) 2f else 0f, y, room, small, tone)
        fun x(i: Int) =
            x0 +
                i * (cw + air) +
                gap * if (dot > 0) (if (i >= dot) 1 else 0) else breaks - (n.length - 1 - i) / 3
        if (differs("cells", "${n.length}|$first|$dot")) {
            over(R.id.cells, box(x0 - 4, cy - 4, all + 8, cellH + 8))
            views.setImageViewBitmap(
                R.id.cells,
                picture(all + 8, cellH + 8) { c ->
                    for (i in n.indices) {
                        val q = px(box(x(i) - x0 + 4, 4f, cw, cellH))
                        Soft.raised(c, q, 5 * u, 1.3f * u, m)
                    }
                    if (dot > 0) {
                        val p =
                            Soft.text(cellH * 0.66f * u, m.ink, Soft.bold).apply {
                                textAlign = Paint.Align.CENTER
                            }
                        c.drawText(
                            say.point,
                            (x(dot) - x0 + 4 - (gap + air) / 2) * u,
                            (4 + cellH / 2) * u - (p.ascent() + p.descent()) / 2,
                            p,
                        )
                    }
                },
            )
            line(
                R.id.unit,
                "$",
                if (first) r.left else x0 + all + 5,
                cy + cellH * (1 - 0.62f * 1.35f) / 2,
                coinW,
                cellH * 0.62f,
                m.soft,
                true,
            )
        }
        val fell = fell("p", b!!.price)
        Ids.FLAPS.forEachIndexed { i, k ->
            if (i < n.length)
                put(
                    "p$i",
                    k,
                    n.substring(i, i + 1),
                    x(i) + cw / 2,
                    cy + cellH / 2,
                    wide("0", cellH * 0.66f, true),
                    cellH * 0.66f,
                    m.ink,
                    fell ?: false,
                )
            else none("p$i", k)
        }
        if (fell != null) glow(box(x0, cy, all, cellH), fell)
        if (differs("price!", price)) views.setContentDescription(R.id.flaps, price)
        spark(
            if (split) RectF(r.left + r.width() * 0.55f, r.top + 2, r.right, r.bottom - 2) else null
        )
    }

    private companion object {
        val LEAF = intArrayOf(R.id.leaf, R.id.leafa, R.id.leafb)
    }
}
