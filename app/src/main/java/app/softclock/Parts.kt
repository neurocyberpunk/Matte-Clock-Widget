package app.softclock

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.TypedValue
import android.view.*
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.RemoteViews
import android.widget.TextView
import java.util.Calendar
import java.util.Locale
import kotlin.math.*

val Ease = PathInterpolator(0.2f, 0f, 0f, 1f)

/** A soft box: raised or pressed in. A raised one sinks under the finger. */
open class SoftBox(
    ctx: Context,
    private val sunk: Boolean,
    private val round: Float,
    var mood: Mood,
) : FrameLayout(ctx) {
    private val u = resources.displayMetrics.density
    private val air = (12 * u).toInt()
    private var rest: Bitmap? = null
    private var down: Bitmap? = null
    private var press = 0f
    private var run: ValueAnimator? = null
    private val p = Soft.paint()

    init {
        setWillNotDraw(false)
        setPadding(air, air, air, air)
        clipToPadding = false
    }

    open fun dress(m: Mood) {
        mood = m
        rest = null
        down = null
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        rest = null
        down = null
    }

    private fun make(inward: Boolean) =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { b ->
            val r =
                RectF(air.toFloat(), air.toFloat(), width - air.toFloat(), height - air.toFloat())
            val o = min(round * u, r.height() / 2)
            if (inward) Soft.sunken(Canvas(b), r, o, 3.4f * u, mood)
            else Soft.raised(Canvas(b), r, o, 3.6f * u, mood)
        }

    override fun onDraw(c: Canvas) {
        val a = rest ?: make(sunk).also { rest = it }
        p.alpha = 255
        c.drawBitmap(a, 0f, 0f, p)
        if (press > 0) {
            val b = down ?: make(true).also { down = it }
            p.alpha = (255 * press).toInt()
            c.drawBitmap(b, 0f, 0f, p)
        }
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        if (sunk || !isClickable) return
        val to = if (isPressed) 1f else 0f
        run?.cancel()
        run =
            ValueAnimator.ofFloat(press, to).apply {
                duration = if (to > 0) 90 else 320
                interpolator = Ease
                addUpdateListener {
                    press = it.animatedValue as Float
                    getChildAt(0)?.let { v ->
                        v.scaleX = 1 - press * 0.03f
                        v.scaleY = v.scaleX
                    }
                    invalidate()
                }
                start()
            }
    }
}

/** A pressed-in switch with a raised thumb that slides, of 2 words or 2 icons. */
class SoftSwitch(
    ctx: Context,
    private val a: String,
    private val b: String,
    private var mood: Mood,
    on: Boolean,
    private val change: (Boolean) -> Unit,
) : View(ctx) {
    private val u = resources.displayMetrics.density
    private val air = 12 * u
    var on = on
        private set

    private var at = if (on) 1f else 0f

    init {
        isClickable = true
        isFocusable = true
        say()
        setOnClickListener {
            this.on = !this.on
            say()
            ValueAnimator.ofFloat(at, if (this.on) 1f else 0f).apply {
                duration = 420
                interpolator = Ease
                addUpdateListener {
                    at = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            change(this.on)
        }
    }

    private fun say() {
        contentDescription = "$a / $b"
        stateDescription = if (on) b else a
    }

    fun dress(m: Mood) {
        mood = m
        invalidate()
    }

    override fun onMeasure(w: Int, h: Int) =
        setMeasuredDimension((112 * u + 2 * air).toInt(), (44 * u + 2 * air).toInt())

    override fun onDraw(c: Canvas) {
        val r = RectF(air, air, width - air, height - air)
        val o = r.height() / 2
        Soft.sunken(c, r, o, 2.6f * u, mood)
        val g = 4 * u
        val half = r.width() / 2
        val t =
            RectF(r.left + g + half * at, r.top + g, r.left + half - g + half * at, r.bottom - g)
        c.save()
        c.clipPath(Path().apply { addRoundRect(r, o, o, Path.Direction.CW) })
        Soft.raised(c, t, t.height() / 2, 2.2f * u, mood)
        c.restore()
        listOf(a to 1 - at, b to at).forEachIndexed { i, (word, lit) ->
            val p =
                Soft.text(15 * u, blend(mood.soft, mood.ink, lit), Soft.bold).apply {
                    textAlign = Paint.Align.CENTER
                }
            c.drawText(
                word,
                r.left + half * (i + 0.5f),
                r.centerY() - (p.ascent() + p.descent()) / 2,
                p,
            )
        }
    }
}

/**
 * A line of words with a switch at its end: a groove with a raised thumb, and light in it while it
 * is on.
 */
class SoftToggle(
    ctx: Context,
    private val words: String,
    private var mood: Mood,
    on: Boolean,
    private val change: (Boolean) -> Unit,
) : View(ctx) {
    private val u = resources.displayMetrics.density
    private var at = if (on) 1f else 0f
    var on = on
        private set

    init {
        isClickable = true
        isFocusable = true
        contentDescription = words
        setOnClickListener {
            this.on = !this.on
            ValueAnimator.ofFloat(at, if (this.on) 1f else 0f).apply {
                duration = 420
                interpolator = Ease
                addUpdateListener {
                    at = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            change(this.on)
        }
    }

    override fun onInitializeAccessibilityNodeInfo(n: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(n)
        n.className = "android.widget.Switch"
        n.isCheckable = true
        n.isChecked = on
    }

    fun dress(m: Mood) {
        mood = m
        invalidate()
    }

    override fun onMeasure(w: Int, h: Int) =
        setMeasuredDimension(MeasureSpec.getSize(w), (56 * u).toInt())

    override fun onDraw(c: Canvas) {
        val back = layoutDirection == LAYOUT_DIRECTION_RTL
        val wide = 58 * u
        val o = 16 * u
        val cy = height / 2f
        val x = if (back) 24 * u else width - 24 * u - wide
        val r = RectF(x, cy - o, x + wide, cy + o)
        Soft.sunken(c, r, o, 2.6f * u, mood)
        val from = if (back) r.right - o else r.left + o
        val to = from + (wide - 2 * o) * at * if (back) -1 else 1
        val light = mood.glow.alpha((255 * at).toInt())
        c.save()
        c.clipPath(Path().apply { addRoundRect(r, o, o, Path.Direction.CW) })
        c.drawLine(
            from,
            cy,
            to,
            cy,
            Soft.line(light, 7 * u).apply {
                maskFilter = BlurMaskFilter(5 * u, BlurMaskFilter.Blur.NORMAL)
                alpha = (120 * at).toInt()
            },
        )
        c.drawLine(from, cy, to, cy, Soft.line(light, 5 * u))
        val k = o - 4 * u
        Soft.raised(c, RectF(to - k, cy - k, to + k, cy + k), k, 2.2f * u, mood)
        c.restore()
        val p =
            Soft.text(14 * resources.displayMetrics.scaledDensity, mood.soft).apply {
                textAlign = if (back) Paint.Align.RIGHT else Paint.Align.LEFT
            }
        val room = width - 48 * u - wide - 16 * u
        val w = p.measureText(words)
        if (w > room) p.textSize *= room / w
        c.drawText(
            words,
            if (back) width - 24 * u else 24 * u,
            cy - (p.ascent() + p.descent()) / 2,
            p,
        )
    }
}

/** A pressed-in row of words. A raised thumb lies under the chosen one and slides to the next. */
class SoftChoice(
    ctx: Context,
    private val words: List<String>,
    private var mood: Mood,
    on: Int,
    private val change: (Int) -> Unit,
) : LinearLayout(ctx) {
    private val u = resources.displayMetrics.density
    private var at = on.toFloat()
    private val pen = Soft.text(0f, 0, Soft.bold)
    var on = on
        private set

    private val cells =
        words.mapIndexed { i, word ->
            TextView(ctx).apply {
                text = word
                typeface = Soft.bold
                gravity = Gravity.CENTER
                textAlignment = TEXT_ALIGNMENT_CENTER
                maxLines = 1
                includeFontPadding = false
                isFocusable = true
                setOnClickListener { pick(i) }
                accessibilityDelegate =
                    object : AccessibilityDelegate() {
                        override fun onInitializeAccessibilityNodeInfo(
                            v: View,
                            n: AccessibilityNodeInfo,
                        ) {
                            super.onInitializeAccessibilityNodeInfo(v, n)
                            n.className = "android.widget.RadioButton"
                            n.isCheckable = true
                            n.isChecked = i == this@SoftChoice.on
                        }
                    }
            }
        }

    init {
        setWillNotDraw(false)
        (12 * u).toInt().let { setPadding(it, it, it, it) }
        for (c in cells) addView(c, LayoutParams(0, (44 * u).toInt(), 1f))
        dress(mood)
    }

    fun dress(m: Mood) {
        mood = m
        cells.forEachIndexed { i, c ->
            c.setTextColor(blend(m.soft, m.ink, 1 - abs(i - at).coerceAtMost(1f)))
        }
        invalidate()
    }

    private fun pick(i: Int) {
        if (i == on) return
        on = i
        ValueAnimator.ofFloat(at, i.toFloat()).apply {
            duration = 420
            interpolator = Ease
            addUpdateListener {
                at = it.animatedValue as Float
                dress(mood)
            }
            start()
        }
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        change(i)
    }

    /** The words get smaller together if one of them is too long. */
    override fun onMeasure(w: Int, h: Int) {
        val room = (MeasureSpec.getSize(w) - 24 * u) / words.size - 14 * u
        pen.textSize = 14.5f * resources.displayMetrics.scaledDensity
        val z = pen.textSize * (room / words.maxOf { pen.measureText(it) }).coerceIn(0.5f, 1f)
        for (c in cells) if (c.textSize != z) c.setTextSize(TypedValue.COMPLEX_UNIT_PX, z)
        super.onMeasure(w, h)
    }

    override fun onDraw(c: Canvas) {
        val air = 12 * u
        val r = RectF(air, air, width - air, height - air)
        val o = r.height() / 2
        val k = r.width() / words.size
        val x =
            r.left + k * if (layoutDirection == LAYOUT_DIRECTION_RTL) words.size - 1 - at else at
        val g = 4 * u
        Soft.sunken(c, r, o, 2.6f * u, mood)
        c.save()
        c.clipPath(Path().apply { addRoundRect(r, o, o, Path.Direction.CW) })
        RectF(x + g, r.top + g, x + k - g, r.bottom - g).let {
            Soft.raised(c, it, it.height() / 2, 2.2f * u, mood)
        }
        c.restore()
    }
}

/** A round thing to choose, with its name. A ring lies round the chosen one. */
abstract class Disc(
    ctx: Context,
    private val name: String,
    protected var mood: Mood,
    private var on: Boolean,
) : View(ctx) {
    protected val u = resources.displayMetrics.density
    private var at = if (on) 1f else 0f
    private var disc: Bitmap? = null
    private val d = 54 * u

    init {
        isClickable = true
        isFocusable = true
        contentDescription = name
        isSelected = on
    }

    protected abstract fun paint(c: Canvas, r: RectF)

    fun dress(m: Mood, now: Boolean) {
        mood = m
        disc = null
        invalidate()
        if (now == on) return
        on = now
        isSelected = now
        ValueAnimator.ofFloat(at, if (now) 1f else 0f).apply {
            duration = 420
            interpolator = Ease
            addUpdateListener {
                at = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onMeasure(w: Int, h: Int) =
        setMeasuredDimension(MeasureSpec.getSize(w), (d + 42 * u).toInt())

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        disc = null
    }

    private fun make() =
        Bitmap.createBitmap(width, (d + 20 * u).toInt(), Bitmap.Config.ARGB_8888).also { b ->
            val x = (width - d) / 2
            paint(Canvas(b), RectF(x, 10 * u, x + d, 10 * u + d))
        }

    override fun onDraw(c: Canvas) {
        c.drawBitmap(disc ?: make().also { disc = it }, 0f, 0f, null)
        val cx = width / 2f
        val cy = 10 * u + d / 2
        if (at > 0)
            c.drawCircle(
                cx,
                cy,
                d / 2 + (1.5f + 2.5f * at) * u,
                Soft.line(mood.mark.alpha((255 * at).toInt()), 2.2f * u),
            )
        val p =
            Soft.text(12.5f * u, blend(mood.soft, mood.ink, at), if (on) Soft.bold else Soft.face)
                .apply { textAlign = Paint.Align.CENTER }
        val w = p.measureText(name)
        if (w > width - 4 * u) p.textSize *= (width - 4 * u) / w
        c.drawText(name, cx, cy + d / 2 + 21 * u, p)
    }
}

/** A theme as a small dial in its own colours. */
class Swatch(ctx: Context, val theme: Theme, mood: Mood, on: Boolean) :
    Disc(ctx, ctx.getString(theme.title), mood, on) {
    override fun paint(c: Canvas, r: RectF) {
        val own = if (mood.pale) theme.light else theme.dark
        val i = 5 * u
        val k = r.width() - 2 * i
        Soft.raised(c, r, r.width() / 2, 2.4f * u, mood)
        c.drawOval(r, Soft.paint(own.base))
        Soft.dial(c, r.left + i, r.top + i, k, own)
        c.save()
        c.translate(r.left + i, r.top + i)
        Soft.arc(c, k, 0.62f, own, 2.1f)
        c.rotate(-58f, k / 2, k / 2)
        Soft.comet(c, k, own, r = k * 0.036f)
        c.restore()
        c.drawCircle(r.centerX(), r.centerY(), k * 0.085f, Soft.paint(own.ink))
    }
}

/** A coin with its symbol; without a coin, the glass that opens the list of all. */
class CoinDisc(ctx: Context, val token: Token?, name: String, mood: Mood, on: Boolean) :
    Disc(ctx, name, mood, on) {
    private val sign = token?.sign(ctx)

    override fun paint(c: Canvas, r: RectF) {
        Soft.raised(c, r, r.width() / 2, 2.4f * u, mood)
        val x = r.centerX()
        val y = r.centerY()
        if (token != null) Soft.sign(c, sign, token.code, x, y, 30 * u, mood.ink)
        else {
            val p = Soft.line(mood.mark, 2.8f * u)
            c.drawCircle(x - 2 * u, y - 2 * u, 7.5f * u, p)
            c.drawLine(x + 3.6f * u, y + 3.6f * u, x + 9 * u, y + 9 * u, p)
        }
    }
}

/** A row that stops at one card after another. */
class Reel(ctx: Context) : HorizontalScrollView(ctx) {
    var step = 1

    init {
        isHorizontalScrollBarEnabled = false
        clipChildren = false
        clipToPadding = false
        overScrollMode = OVER_SCROLL_NEVER
    }

    private var flung = false

    /**
     * Goes to a whole card: the next one in the direction of the finger, or the nearest. Languages
     * written from the right have the first card at the right end.
     */
    private fun rest(way: Int) {
        val end = max(0, getChildAt(0).width + paddingLeft + paddingRight - width)
        val back = layoutDirection == LAYOUT_DIRECTION_RTL
        val at = (if (back) end - scrollX else scrollX).toFloat() / step
        val on = if (back) -way else way
        val to = (if (on > 0) ceil(at) else if (on < 0) floor(at) else round(at)).toInt() * step
        smoothScrollTo((if (back) end - to else to).coerceIn(0, end), 0)
    }

    override fun fling(v: Int) {
        flung = true
        rest(if (abs(v) < 300) 0 else v.sign)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        flung = false
        val used = super.onTouchEvent(e)
        if (
            !flung &&
                (e.actionMasked == MotionEvent.ACTION_UP ||
                    e.actionMasked == MotionEvent.ACTION_CANCEL)
        )
            rest(0)
        return used
    }
}

/** A real widget inside the app, smaller than on the home screen. */
class Preview(ctx: Context, val look: Look, private val part: Float) : FrameLayout(ctx) {
    private val u = resources.displayMetrics.density
    private var face: View? = null

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }

    override fun onMeasure(w: Int, h: Int) {
        super.onMeasure(w, h)
        setMeasuredDimension((look.wide * part * u).toInt(), (look.high * part * u).toInt())
    }

    fun put(views: RemoteViews) {
        val old = face
        val v = views.apply(context, this)
        face = v
        v.pivotX = 0f
        v.pivotY = 0f
        v.scaleX = part
        v.scaleY = part
        addView(
            v,
            LayoutParams(
                (look.wide * u).toInt(),
                (look.high * u).toInt(),
                Gravity.TOP or Gravity.LEFT,
            ),
        )
        v.alpha = 0f
        v.animate()
            .alpha(1f)
            .setDuration(450)
            .setInterpolator(Ease)
            .withEndAction { if (old != null) removeView(old) }
            .start()
    }

    fun turn(views: RemoteViews) {
        face?.let { views.reapply(context, it) }
    }

    /** The widget as it looks now. */
    fun photo(): Bitmap? =
        face
            ?.takeIf { it.width > 0 }
            ?.let { f ->
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                    val c = Canvas(it)
                    c.scale(part, part)
                    f.draw(c)
                }
            }
}

/** The dial of the app: the same one as in the widget, but every motion is smooth. */
class DialView(ctx: Context, private var mood: Mood) : View(ctx) {
    private val u = resources.displayMetrics.density
    private var plate: Bitmap? = null
    private val say = Say(ctx)
    private var now = ""
    private var old = ""
    private var turned = 0L
    private var born = 0L
    private val cam = Camera()
    private val m = Matrix()

    fun dress(x: Mood) {
        mood = x
        plate = null
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        born = System.nanoTime()
    }

    override fun onMeasure(w: Int, h: Int) {
        val s = min(MeasureSpec.getSize(w), (300 * u).toInt())
        setMeasuredDimension(s, s)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        plate = null
    }

    override fun onDraw(c: Canvas) {
        val air = 8 * u
        val d = width - 2 * air
        val t = System.currentTimeMillis()
        c.drawBitmap(
            plate
                ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                    Soft.dial(Canvas(it), air, air, d, mood)
                    plate = it
                },
            0f,
            0f,
            null,
        )
        val cal = Calendar.getInstance()
        val sec = cal[Calendar.SECOND] + cal[Calendar.MILLISECOND] / 1000f
        // On opening, the arc runs from 12 o'clock to the present minute.
        val open = Ease.getInterpolation(((System.nanoTime() - born) / 1.4e9f).coerceIn(0f, 1f))
        c.save()
        c.translate(air, air)
        Soft.arc(c, d, (cal[Calendar.MINUTE] * 60 + sec) / 3600f * open, mood)
        c.save()
        c.rotate(sec * 6, d / 2, d / 2)
        Soft.comet(c, d, mood)
        c.restore()
        c.restore()
        val s = say.digits(t)
        if (s != now) {
            old = if (now.isEmpty()) s else now
            now = s
            turned = System.nanoTime()
            contentDescription = "${say.clock(t)}, ${say.date(t)}"
        }
        val size = (d - 2 * Soft.knob(d)) * 0.84f / 2.75f
        val p = Soft.text(size, mood.ink, Soft.bold).apply { textAlign = Paint.Align.CENTER }
        val cell = p.measureText("0") * 1.04f
        val gap = p.measureText(":") * 1.15f
        val lead = s[0] == ' '
        var x = width / 2f - (cell * (if (lead) 3 else 4) + gap) / 2
        val mid = height / 2f + d * 0.035f
        val go = ((System.nanoTime() - turned) / 6.2e8f)
        s.forEachIndexed { i, ch ->
            if (i == 2) {
                c.drawText(":", x + gap / 2, mid - (p.ascent() + p.descent()) / 2 - size * 0.06f, p)
                x += gap
            }
            if (i > 0 || !lead) {
                digit(
                    c,
                    p,
                    x + cell / 2,
                    mid,
                    old.getOrElse(i) { ch },
                    ch,
                    Ease.getInterpolation((go - i * 0.06f).coerceIn(0f, 1f)),
                )
                x += cell
            }
        }
        val z = Soft.text(d * 0.06f, mood.soft).apply { textAlign = Paint.Align.CENTER }
        val date = say.date(t)
        val room = (d - 2 * Soft.knob(d)) * 0.74f
        val wide = z.measureText(date)
        if (wide > room) z.textSize *= room / wide
        c.drawText(date, width / 2f, mid - size * 0.82f, z)
        val q = Soft.text(d * 0.062f, mood.mark, Soft.bold).apply { textAlign = Paint.Align.CENTER }
        c.drawText(
            "%02d".format(Locale.US, cal[Calendar.SECOND]),
            width / 2f,
            mid + size * 0.95f,
            q,
        )
        if (isShown) postInvalidateOnAnimation()
    }

    /** A sheet of a flip clock: the upper half falls, the lower half of the new one lands. */
    private fun digit(c: Canvas, p: Paint, x: Float, y: Float, a: Char, b: Char, t: Float) {
        val base = y - (p.ascent() + p.descent()) / 2
        val r = p.textSize
        fun half(ch: Char, upper: Boolean, turn: Float) {
            c.save()
            if (turn != 0f) {
                cam.save()
                cam.setLocation(0f, 0f, -14f)
                cam.rotateX(turn)
                cam.getMatrix(m)
                cam.restore()
                m.preTranslate(-x, -y)
                m.postTranslate(x, y)
                c.concat(m)
            }
            if (upper) c.clipRect(x - r, y - r, x + r, y) else c.clipRect(x - r, y, x + r, y + r)
            c.drawText(ch.toString(), x, base, p)
            c.restore()
        }
        if (a == b || t >= 1f) {
            c.drawText(b.toString(), x, base, p)
            return
        }
        half(b, true, 0f)
        half(a, false, 0f)
        if (t < 0.5f) half(a, true, -180f * t) else half(b, false, 180f * (1 - t))
    }
}

/** The price line of the app: it draws itself from left to right. */
class SparkView(ctx: Context) : View(ctx) {
    private var data: List<Double> = emptyList()
    private var color = 0
    private var part = 1f
    private val u = resources.displayMetrics.density

    fun show(d: List<Double>, tone: Int, play: Boolean) {
        data = d
        color = tone
        if (play)
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 1100
                interpolator = Ease
                addUpdateListener {
                    part = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        else invalidate()
    }

    override fun onDraw(c: Canvas) {
        if (data.size < 2) return
        c.clipRect(0f, 0f, width * part, height.toFloat())
        Soft.spark(c, width.toFloat(), height.toFloat(), data, color, u)
    }
}
