package app.softclock

import android.content.Context
import android.graphics.*
import kotlin.math.*

/** Draws the parts of the app out of one matte material. Light falls from the upper left. */
object Soft {
    val face: Typeface by lazy { Typeface.create("google-sans", Typeface.NORMAL) }
    val bold: Typeface by lazy { Typeface.create("google-sans", Typeface.BOLD) }

    fun paint(color: Int = Color.BLACK) =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG or Paint.FILTER_BITMAP_FLAG).also {
            it.color = color
        }

    fun text(size: Float, color: Int, face: Typeface = this.face) =
        paint(color).apply {
            textSize = size
            typeface = face
            fontFeatureSettings = "tnum"
        }

    fun line(color: Int, width: Float) =
        paint(color).apply {
            style = Paint.Style.STROKE
            strokeWidth = width
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

    private fun Paint.soft(blur: Float) = apply {
        maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
    }

    private fun blurred(color: Int, blur: Float) = paint(color).soft(blur)

    // ---- The digits: a type whose width and weight can be set, with round ends ----
    /** The height of a digit in parts of the type size. */
    const val CAP = 0.716f
    private val cuts = HashMap<Int, Typeface>()

    @Synchronized
    fun digits(ctx: Context, wide: Int, thick: Int): Typeface =
        cuts.getOrPut(wide * 10000 + thick) {
            Typeface.Builder(ctx.assets, "digits.ttf")
                .setFontVariationSettings("'wdth' $wide, 'wght' $thick, 'ROND' 100")
                .build() ?: bold
        }

    /** Digits as high as `h` that fill the width `w`: the type itself gets narrower or wider. */
    fun filled(
        ctx: Context,
        sample: String,
        w: Float,
        h: Float,
        thick: Int,
        color: Int,
        widest: Int = 135,
    ): Paint {
        val p =
            paint(color).apply {
                textSize = h / CAP
                textAlign = Paint.Align.CENTER
            }
        var low = 30
        var high = widest
        while (high - low > 3) {
            val mid = (low + high) / 2
            p.typeface = digits(ctx, mid, thick)
            if (p.measureText(sample) > w) high = mid else low = mid
        }
        p.typeface = digits(ctx, low, thick)
        val real = p.measureText(sample)
        if (real > w) p.textSize *= w / real
        return p
    }

    // ---- Relief ----
    /** A shape pushed out of the ground. */
    fun raised(c: Canvas, r: RectF, round: Float, far: Float, m: Mood) {
        c.save()
        c.translate(-far, -far)
        c.drawRoundRect(r, round, round, blurred(m.light, far * 2))
        c.restore()
        c.save()
        c.translate(far, far)
        c.drawRoundRect(r, round, round, blurred(m.dark, far * 2))
        c.restore()
        c.drawRoundRect(
            r,
            round,
            round,
            paint().apply {
                shader =
                    LinearGradient(
                        r.left,
                        r.top,
                        r.right,
                        r.bottom,
                        m.top,
                        m.low,
                        Shader.TileMode.CLAMP,
                    )
            },
        )
    }

    /**
     * A shape pressed into the ground: shade falls in from the upper left, light catches the lower
     * right lip.
     */
    fun sunken(c: Canvas, r: RectF, round: Float, far: Float, m: Mood) =
        sunken(c, Path().apply { addRoundRect(r, round, round, Path.Direction.CW) }, far, m)

    fun sunken(c: Canvas, shape: Path, far: Float, m: Mood) {
        val r = RectF()
        shape.computeBounds(r, true)
        c.save()
        c.clipPath(shape)
        c.drawColor(m.hollow)
        val around =
            Path().apply {
                addPath(shape)
                fillType = Path.FillType.EVEN_ODD
                addRect(
                    r.left - 60 * far,
                    r.top - 60 * far,
                    r.right + 60 * far,
                    r.bottom + 60 * far,
                    Path.Direction.CW,
                )
            }
        c.save()
        c.translate(-far * 0.8f, -far * 0.8f)
        c.drawPath(around, blurred(m.light, far * 1.6f))
        c.restore()
        c.save()
        c.translate(far, far)
        c.drawPath(around, blurred(m.dark, far * 2))
        c.restore()
        c.restore()
    }

    /** The dial: a deep round groove with a raised knob in it. */
    fun dial(c: Canvas, x: Float, y: Float, d: Float, m: Mood) {
        val far = d * 0.022f
        val k = knob(d)
        sunken(c, RectF(x, y, x + d, y + d), d / 2, far * 1.5f, m)
        c.save()
        c.clipPath(Path().apply { addOval(x, y, x + d, y + d, Path.Direction.CW) })
        raised(c, RectF(x + k, y + k, x + d - k, y + d - k), d / 2, far * 1.3f, m)
        c.restore()
    }

    fun knob(d: Float) = d * 0.13f

    /** The symbol of a coin around the point x, y; the first letter of its code if it has none. */
    fun sign(
        c: Canvas,
        sign: android.graphics.drawable.Drawable?,
        code: String,
        x: Float,
        y: Float,
        d: Float,
        color: Int,
    ) {
        if (sign != null) {
            val r = d / 2
            sign.setTint(color)
            sign.setBounds((x - r).toInt(), (y - r).toInt(), (x + r).toInt(), (y + r).toInt())
            sign.draw(c)
        } else {
            val p = text(d * 0.82f, color, bold).apply { textAlign = Paint.Align.CENTER }
            c.drawText(code.take(1), x, y + CAP * p.textSize / 2, p)
        }
    }

    // ---- Lights ----
    /** The bright arc in the groove, with its glow. The square has the side d. */
    fun arc(c: Canvas, d: Float, part: Float, m: Mood, thick: Float = 1f) {
        val i = knob(d) / 2
        val box = RectF(i, i, d - i, d - i)
        val sweep = (360 * part).coerceIn(0.5f, 360f)
        c.drawArc(
            box,
            -90f,
            sweep,
            false,
            line(m.glow, d * 0.034f * thick).soft(d * 0.028f).apply { alpha = 120 },
        )
        c.drawArc(box, -90f, sweep, false, line(m.glow, d * 0.026f * thick))
    }

    /** The second: a small light that runs round the groove. Drawn at 12 o'clock. */
    fun comet(c: Canvas, d: Float, m: Mood, y: Float = knob(d) / 2, r: Float = d * 0.013f) {
        c.drawCircle(d / 2, y, r * 1.9f, blurred(m.spot, r * 1.8f).apply { alpha = 130 })
        c.drawCircle(d / 2, y, r, paint(m.spot))
    }

    /** A light that runs along the groove, with a tail behind it: its head stands at 12 o'clock. */
    fun streak(c: Canvas, d: Float, m: Mood) {
        val i = knob(d) / 2
        val box = RectF(i, i, d - i, d - i)
        val color = if (m.pale) Color.WHITE else blend(m.glow, Color.WHITE, 0.72f)
        val tail = 74f
        fun fade(a: Int) =
            SweepGradient(
                    d / 2,
                    d / 2,
                    intArrayOf(color.alpha(0), color.alpha(a), color.alpha(0)),
                    floatArrayOf(0f, tail / 360, tail / 360 + 0.001f),
                )
                .apply { setLocalMatrix(Matrix().apply { setRotate(-90f - tail, d / 2, d / 2) }) }
        c.drawArc(
            box,
            -90f - tail,
            tail,
            false,
            line(color, d * 0.05f).soft(d * 0.02f).apply {
                strokeCap = Paint.Cap.BUTT
                shader = fade(130)
            },
        )
        c.drawArc(
            box,
            -90f - tail,
            tail,
            false,
            line(color, d * 0.022f).apply {
                strokeCap = Paint.Cap.BUTT
                shader = fade(255)
            },
        )
        c.drawCircle(d / 2, i, d * 0.03f, blurred(color, d * 0.022f).apply { alpha = 190 })
        c.drawCircle(d / 2, i, d * 0.013f, paint(color))
    }

    /** A smooth line through values, from x0 to x1; the highest stands at y0, the lowest at y1. */
    fun curve(
        data: List<Double>,
        x0: Float,
        x1: Float,
        y0: Float,
        y1: Float,
    ): Pair<Path, List<PointF>> {
        val low = data.min()
        val span = (data.max() - low).takeIf { it > 0 } ?: 1.0
        val at =
            data.mapIndexed { i, v ->
                PointF(
                    x0 + (x1 - x0) * i / (data.size - 1).coerceAtLeast(1),
                    y1 - ((v - low) / span).toFloat() * (y1 - y0),
                )
            }
        return Path().apply {
            moveTo(at[0].x, at[0].y)
            for (i in 1 until at.size) {
                val a = at[i - 1]
                val b = at[i]
                val mid = (a.x + b.x) / 2
                cubicTo(mid, a.y, mid, b.y, b.x, b.y)
            }
        } to at
    }

    /** A price as a line over some time. Returns the place of its last point. */
    fun spark(c: Canvas, w: Float, h: Float, data: List<Double>, color: Int, unit: Float): PointF {
        val pad = 7 * unit
        val (line, at) = curve(data, pad, w - pad, pad, h - pad)
        val under =
            Path(line).apply {
                lineTo(at.last().x, h)
                lineTo(at[0].x, h)
                close()
            }
        c.drawPath(
            under,
            paint().apply {
                shader =
                    LinearGradient(
                        0f,
                        0f,
                        0f,
                        h,
                        color.alpha(0x40),
                        color.alpha(0),
                        Shader.TileMode.CLAMP,
                    )
            },
        )
        c.drawPath(line, line(color, 2.4f * unit))
        c.drawCircle(at.last().x, at.last().y, 3.6f * unit, paint(color))
        return at.last()
    }

    // ---- The flip clock ----
    /**
     * A page with a number: two halves on a hinge. The lower one lies in the shade of the upper.
     */
    fun leaf(c: Canvas, w: Float, h: Float, round: Float, text: String, ink: Paint, m: Mood) {
        val lit = blend(m.top, m.light, if (m.pale) 0.6f else 0.42f)
        c.drawRoundRect(
            0f,
            0f,
            w,
            h,
            round,
            round,
            paint().apply {
                shader =
                    LinearGradient(
                        0f,
                        0f,
                        0f,
                        h,
                        intArrayOf(lit, m.top, m.low, blend(m.low, m.top, 0.75f)),
                        floatArrayOf(0f, 0.495f, 0.505f, 1f),
                        Shader.TileMode.CLAMP,
                    )
            },
        )
        c.drawText(text, w / 2, (h + CAP * ink.textSize) / 2, ink)
        c.save()
        c.clipRect(0f, h / 2, w, h)
        c.drawRoundRect(
            0f,
            0f,
            w,
            h,
            round,
            round,
            paint().apply {
                shader =
                    LinearGradient(
                        0f,
                        h / 2,
                        0f,
                        h * 0.8f,
                        m.dark.alpha(if (m.pale) 55 else 92),
                        m.dark.alpha(0),
                        Shader.TileMode.CLAMP,
                    )
            },
        )
        c.restore()
    }

    /**
     * The hinge over the middle of a page, h high: a dark gap with a lit lower lip and a pin on
     * each side.
     */
    fun hinge(c: Canvas, w: Float, h: Float, u: Float, m: Mood) {
        val y = h / 2
        c.drawRect(0f, y - 1.1f * u, w, y + 1.1f * u, paint(m.dark.alpha(if (m.pale) 190 else 235)))
        c.drawRect(
            0f,
            y + 1.1f * u,
            w,
            y + 1.9f * u,
            paint(m.light.alpha(if (m.pale) 200 else 110)),
        )
        for (x in floatArrayOf(-3 * u, w - 3 * u)) sunken(
            c,
            RectF(x, y - 6.5f * u, x + 6 * u, y + 6.5f * u),
            2.2f * u,
            0.9f * u,
            m,
        )
    }

    /**
     * The wheel of the seconds. It shows them at its left edge and turns by 6 degrees each second.
     */
    fun wheel(ctx: Context, c: Canvas, d: Float, u: Float, m: Mood) {
        val r = d / 2
        val p =
            paint(m.soft).apply {
                textSize = 11.5f * u
                textAlign = Paint.Align.CENTER
                typeface = digits(ctx, 90, 650)
            }
        for (k in 0 until 60) {
            c.save()
            c.rotate(-6f * k, r, r)
            if (k % 5 == 0)
                c.drawText(
                    "%02d".format(java.util.Locale.US, k),
                    11 * u,
                    r + CAP * p.textSize / 2,
                    p,
                )
            else c.drawLine(7.5f * u, r, 14.5f * u, r, line(m.soft.alpha(115), 1.4f * u))
            c.restore()
        }
    }

    /**
     * The glass over the slot of the wheel: dark where the wheel bends away, with a mark at the
     * present second.
     */
    fun lens(c: Canvas, w: Float, h: Float, u: Float, m: Mood) {
        val deep = m.hollow
        c.drawRect(
            0f,
            0f,
            w,
            h,
            paint().apply {
                shader =
                    LinearGradient(
                        0f,
                        0f,
                        0f,
                        h,
                        intArrayOf(
                            deep,
                            deep.alpha(120),
                            deep.alpha(0),
                            deep.alpha(0),
                            deep.alpha(120),
                            deep,
                        ),
                        floatArrayOf(0f, 0.16f, 0.36f, 0.64f, 0.84f, 1f),
                        Shader.TileMode.CLAMP,
                    )
            },
        )
        val y = h / 2
        for (s in floatArrayOf(1f, -1f)) {
            val x = if (s > 0) 0f else w
            c.drawPath(
                Path().apply {
                    moveTo(x, y - 4 * u)
                    lineTo(x + s * 4.6f * u, y)
                    lineTo(x, y + 4 * u)
                    close()
                },
                paint(m.glow),
            )
        }
    }

    // ---- The instruments ----
    private fun track(x: Float, y: Float, g: Float) =
        Path().also { out ->
            val i = g * 0.075f
            line(0, g * 0.105f)
                .getFillPath(
                    Path().apply { addArc(x + i, y + i, x + g - i, y + g - i, 135f, 270f) },
                    out,
                )
        }

    /** A gauge: a groove of 270 degrees, open below, round a raised knob. */
    fun gauge(c: Canvas, x: Float, y: Float, g: Float, m: Mood) {
        val k = g * 0.185f
        raised(c, RectF(x + k, y + k, x + g - k, y + g - k), g / 2, g * 0.024f, m)
        sunken(c, track(x, y, g), g * 0.014f, m)
    }

    /**
     * How far the gauge is filled, 0 to 1: a light that grows brighter toward its head. The square
     * has the side g.
     */
    fun level(c: Canvas, g: Float, part: Float, color: Int, m: Mood) {
        val i = g * 0.075f
        val box = RectF(i, i, g - i, g - i)
        val sweep = 270 * part.coerceIn(0.015f, 1f)
        val r = g / 2 - i
        val glow =
            SweepGradient(
                    g / 2,
                    g / 2,
                    intArrayOf(blend(m.hollow, color, 0.28f), color),
                    floatArrayOf(0f, sweep / 360),
                )
                .apply { setLocalMatrix(Matrix().apply { setRotate(135f, g / 2, g / 2) }) }
        // The round start would fall before the gradient begins, where its last colour shows: it is
        // drawn by itself.
        val a = Math.toRadians(135.0)
        c.drawCircle(
            g / 2 + r * cos(a).toFloat(),
            g / 2 + r * sin(a).toFloat(),
            g * 0.026f,
            paint(blend(m.hollow, color, 0.28f)),
        )
        c.drawArc(
            box,
            135f,
            sweep,
            false,
            line(color, g * 0.052f).apply {
                shader = glow
                strokeCap = Paint.Cap.BUTT
            },
        )
        val b = Math.toRadians(135.0 + sweep)
        val hx = g / 2 + r * cos(b).toFloat()
        val hy = g / 2 + r * sin(b).toFloat()
        c.drawCircle(hx, hy, g * 0.05f, blurred(color, g * 0.035f).apply { alpha = 150 })
        c.drawCircle(hx, hy, g * 0.044f, paint(color))
        c.drawCircle(hx, hy, g * 0.019f, paint(if (m.pale) m.top else m.base))
    }

    /** The marks of the hours on the knob of a dial of the size d. */
    fun ticks(c: Canvas, x: Float, y: Float, d: Float, m: Mood) {
        val r = d / 2 - knob(d) - d * 0.035f
        for (i in 0 until 12) {
            val a = Math.toRadians(i * 30.0)
            val long = i % 3 == 0
            val s = sin(a).toFloat()
            val k = -cos(a).toFloat()
            val e = r - d * if (long) 0.05f else 0.018f
            c.drawLine(
                x + d / 2 + r * s,
                y + d / 2 + r * k,
                x + d / 2 + e * s,
                y + d / 2 + e * k,
                line(if (long) m.ink else m.soft.alpha(170), d * if (long) 0.016f else 0.013f),
            )
        }
    }

    /**
     * A hand that points at 12 in a picture w x d that turns round its middle. Its shade is the
     * same on every side, for it turns too.
     */
    fun hand(
        c: Canvas,
        w: Float,
        d: Float,
        len: Float,
        tail: Float,
        thick: Float,
        color: Int,
        m: Mood,
    ) {
        val x = w / 2
        val y = d / 2
        c.drawLine(
            x,
            y + tail,
            x,
            y - len,
            line(m.dark.alpha(if (m.pale) 110 else 170), thick * 1.5f).soft(thick * 0.9f),
        )
        c.drawLine(x, y + tail, x, y - len, line(color, thick))
    }

    // ---- The horizon ----
    /**
     * The disc of the sun or the moon in the middle of a picture of the side d, with its light
     * round it.
     */
    fun orb(c: Canvas, d: Float, r: Float, m: Mood, moon: Boolean) {
        val x = d / 2
        val color = if (moon) m.night else m.sun
        c.drawCircle(
            x,
            x,
            x,
            paint().apply {
                shader =
                    RadialGradient(
                        x,
                        x,
                        x,
                        intArrayOf(
                            color.alpha(if (m.pale) 120 else 105),
                            color.alpha(if (m.pale) 44 else 38),
                            color.alpha(0),
                        ),
                        floatArrayOf(r / x * 0.8f, 0.56f, 1f),
                        Shader.TileMode.CLAMP,
                    )
            },
        )
        c.drawCircle(x, x, r * 1.62f, line(color.alpha(if (m.pale) 150 else 90), r * 0.045f))
        c.drawCircle(
            x + r * 0.1f,
            x + r * 0.14f,
            r,
            blurred(m.dark.alpha(if (m.pale) 90 else 150), r * 0.3f),
        )
        val lit = Color.WHITE
        c.drawCircle(
            x,
            x,
            r,
            paint().apply {
                shader =
                    LinearGradient(
                        x - r * 0.7f,
                        x - r * 0.7f,
                        x + r * 0.7f,
                        x + r * 0.7f,
                        blend(color, lit, if (moon) 0.35f else 0.22f),
                        blend(color, m.dark, 0.1f),
                        Shader.TileMode.CLAMP,
                    )
            },
        )
        if (moon)
            for ((a, b, s) in
                listOf(
                    Triple(-0.3f, -0.25f, 0.24f),
                    Triple(0.32f, 0.12f, 0.17f),
                    Triple(-0.12f, 0.45f, 0.13f),
                    Triple(0.28f, -0.46f, 0.1f),
                )) c.drawCircle(x + a * r, x + b * r, s * r, paint(blend(color, m.dark, 0.17f)))
    }

    /**
     * A hill: a sheet of its own that stands before what is behind it, with a lit edge. `line` is
     * its upper edge.
     */
    fun hill(
        c: Canvas,
        line: Path,
        w: Float,
        h: Float,
        y: Float,
        color: Int,
        m: Mood,
        u: Float,
        shine: Shader? = null,
    ) {
        val body =
            Path(line).apply {
                lineTo(w + 40 * u, h + 40 * u)
                lineTo(-40 * u, h + 40 * u)
                close()
            }
        c.drawPath(body, blurred(m.dark.alpha(if (m.pale) 125 else 200), 9 * u))
        c.drawPath(
            body,
            paint().apply {
                shader =
                    LinearGradient(
                        0f,
                        y,
                        0f,
                        h,
                        blend(color, m.light, 0.16f),
                        color,
                        Shader.TileMode.CLAMP,
                    )
            },
        )
        c.save()
        c.clipPath(body)
        c.drawPath(line, line(blend(color, m.light, 0.85f), 3.2f * u).soft(1.3f * u))
        if (shine != null)
            c.drawPath(line, line(Color.BLACK, 3.6f * u).soft(1.1f * u).apply { shader = shine })
        c.restore()
    }
}
