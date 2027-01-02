package app.softclock

import android.app.Dialog
import android.app.LocaleManager
import android.content.Context
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.LocaleList
import android.text.Editable
import android.text.InputType
import android.text.TextPaint
import android.text.TextUtils
import android.text.TextWatcher
import android.view.*
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.widget.*
import kotlin.math.max

/**
 * A sheet that comes up from below over `part` of the screen, with a small line `over` its title.
 * The keyboard pushes it up.
 */
open class Sheet(
    ctx: Context,
    protected val m: Mood,
    title: String,
    part: Float,
    over: String? = null,
) : Dialog(ctx, R.style.Sheet) {
    protected val u = ctx.resources.displayMetrics.density

    protected fun dp(v: Number) = (v.toFloat() * u).toInt()

    protected val body =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            background =
                GradientDrawable().apply {
                    setColor(m.top)
                    val r = 28 * u
                    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                }
        }
    /** What scrolls: it keeps free of the bar at the foot of the screen. */
    protected var foot: ViewGroup? = null
    private val head: TextView

    init {
        val root =
            LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = ctx.resources.configuration.layoutDirection
            }
        root.addView(
            View(ctx).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                setOnClickListener { dismiss() }
            },
            LinearLayout.LayoutParams(MATCH_PARENT, 0, 1 - part),
        )
        root.addView(body, LinearLayout.LayoutParams(MATCH_PARENT, 0, part))
        if (over != null)
            body.addView(
                label(over, 13f, m.soft, false).apply { setPadding(dp(30), dp(22), dp(30), 0) }
            )
        head =
            label(title, 20f, m.ink, true).apply {
                setPadding(dp(30), dp(if (over == null) 24 else 4), dp(30), dp(8))
                isAccessibilityHeading = true
            }
        body.addView(head)
        root.setOnApplyWindowInsetsListener { _, i ->
            val bars =
                i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            val keys = i.getInsets(WindowInsets.Type.ime()).bottom
            root.setPadding(0, bars.top, 0, keys)
            foot?.apply {
                setPadding(
                    paddingLeft,
                    paddingTop,
                    paddingRight,
                    dp(16) + max(0, bars.bottom - keys),
                )
            }
            WindowInsets.CONSUMED
        }
        setContentView(root)
        window!!.apply {
            setLayout(MATCH_PARENT, MATCH_PARENT)
            setDecorFitsSystemWindows(false)
            isNavigationBarContrastEnforced = false
            setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
            )
            attributes =
                attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                }
        }
    }

    /** A word at the other end of the title's line, which does something. */
    fun beside(words: String, go: () -> Unit) {
        val back = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        fun TextView.room(start: Int, top: Int, end: Int, foot: Int) =
            if (back) setPadding(end, top, start, foot) else setPadding(start, top, end, foot)
        val at = body.indexOfChild(head)
        body.removeView(head)
        head.room(dp(30), head.paddingTop, 0, head.paddingBottom)
        body.addView(
            LinearLayout(context).apply {
                // Both words stand on one line.
                addView(head, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                addView(
                    label(words, 15f, m.mark, true).apply {
                        room(dp(16), head.paddingTop + dp(4), dp(30), dp(12))
                        foreground = ripple()
                        isClickable = true
                        isFocusable = true
                        setOnClickListener { go() }
                    },
                    LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
                )
            },
            at,
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT),
        )
    }

    override fun onStart() {
        super.onStart()
        window
            ?.insetsController
            ?.setSystemBarsAppearance(
                if (m.pale) WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS else 0,
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
            )
    }

    protected fun label(words: String, sp: Float, color: Int, bold: Boolean) =
        TextView(context).apply {
            text = words
            textSize = sp
            typeface = if (bold) Soft.bold else Soft.face
            setTextColor(color)
            includeFontPadding = false
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }

    protected fun ripple(): Drawable? =
        context.getDrawable(
            android.util
                .TypedValue()
                .also {
                    context.theme.resolveAttribute(
                        android.R.attr.selectableItemBackground,
                        it,
                        true,
                    )
                }
                .resourceId
        )
}

/** The languages of the app, and that of the phone. */
class LanguageSheet(ctx: Context, m: Mood) :
    Sheet(ctx, m, ctx.getString(R.string.language), 0.76f) {
    init {
        val lm = ctx.getSystemService(LocaleManager::class.java)
        val now = lm.applicationLocales.let { if (it.isEmpty) "" else it[0].toLanguageTag() }
        fun item(tag: String, name: String): View {
            val on = tag == now
            val t =
                label(name, 16f, m.ink, on).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setPaddingRelative(dp(18), 0, dp(10), 0)
                }
            val b: FrameLayout =
                if (on) SoftBox(ctx, true, 22f, m)
                else
                    FrameLayout(ctx).apply {
                        setPadding(dp(12), dp(12), dp(12), dp(12))
                        foreground = ripple()
                    }
            b.addView(t, MATCH_PARENT, dp(44))
            b.isSelected = on
            b.isClickable = true
            b.isFocusable = true
            b.setOnClickListener {
                dismiss()
                if (!on)
                    lm.applicationLocales =
                        if (tag.isEmpty()) LocaleList.getEmptyLocaleList()
                        else LocaleList.forLanguageTags(tag)
            }
            return b
        }
        val list =
            LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(8), 0, dp(8), 0)
            }
        list.addView(item("", ctx.getString(R.string.auto)), MATCH_PARENT, WRAP_CONTENT)
        for (two in
            ctx.resources.getStringArray(R.array.tongues).map { it.split('|') }.chunked(2)) list
            .addView(
                LinearLayout(ctx).apply {
                    for (k in 0..1) addView(
                        two.getOrNull(k)?.let { item(it[0], it[1]) } ?: View(ctx),
                        LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f),
                    )
                },
                MATCH_PARENT,
                dp(56),
            )
        val roll =
            ScrollView(ctx).apply {
                isVerticalScrollBarEnabled = false
                clipToPadding = false
                addView(list)
            }
        body.addView(roll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        foot = roll
    }
}

/** A sheet with a list and a field to search in it. */
abstract class ListSheet<T>(ctx: Context, m: Mood, title: String, over: String? = null) :
    Sheet(ctx, m, title, 0.88f, over) {
    protected var found: List<T> = emptyList()
        private set

    /** What stands in the list for the words in the field. */
    protected abstract fun rows(q: String): List<T>

    protected abstract fun row(t: T, old: View?): View

    /** The person chose it. */
    protected abstract fun take(t: T)

    /** Can it be chosen? */
    protected open fun real(t: T) = true

    private val adapter =
        object : BaseAdapter() {
            override fun getCount() = found.size

            override fun getItem(i: Int): Any? = found[i]

            override fun getItemId(i: Int) = i.toLong()

            override fun getView(i: Int, v: View?, g: ViewGroup) = row(found[i], v)

            override fun areAllItemsEnabled() = false

            override fun isEnabled(i: Int) = real(found[i])
        }
    val list =
        ListView(ctx).apply {
            divider = null
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            selector = ripple() ?: ColorDrawable(0)
            setPadding(0, dp(4), 0, dp(16))
            adapter = this@ListSheet.adapter
            setOnItemClickListener { _, _, i, _ ->
                val t = found[i]
                dismiss()
                take(t)
            }
        }
    val field =
        EditText(ctx).apply {
            background = null
            hint = ctx.getString(R.string.search)
            textSize = 16f
            typeface = Soft.face
            setTextColor(m.ink)
            setHintTextColor(m.soft)
            isSingleLine = true
            setPadding(dp(18), 0, dp(18), 0)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = EditorInfo.IME_ACTION_SEARCH or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            textCursorDrawable =
                GradientDrawable().apply {
                    setSize(dp(2), dp(20))
                    setColor(m.mark)
                }
            highlightColor = m.mark.alpha(90)
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            addTextChangedListener(
                object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}

                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}

                    override fun afterTextChanged(s: Editable?) = renew()
                }
            )
            setOnEditorActionListener { v, _, _ ->
                context
                    .getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                    .hideSoftInputFromWindow(v.windowToken, 0)
                true
            }
        }
    /** What stands there instead of an empty list. */
    protected val none =
        label(ctx.getString(R.string.none), 15f, m.soft, false).apply {
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            setPadding(dp(24), dp(40), dp(24), 0)
        }

    /**
     * Fills the list and goes to the first line that fits, with a few others above it; else to the
     * top.
     */
    protected fun renew(to: ((T) -> Boolean)? = null) {
        found = rows(field.text.toString())
        adapter.notifyDataSetChanged()
        val at = if (to == null) 0 else found.indexOfFirst(to)
        list.setSelection(if (at > 5) at - 2 else 0)
    }

    init {
        body.addView(
            SoftBox(ctx, true, 24f, m).apply { addView(field, MATCH_PARENT, dp(48)) },
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                leftMargin = dp(8)
                rightMargin = dp(8)
            },
        )
        body.addView(
            FrameLayout(ctx).apply {
                addView(list, MATCH_PARENT, MATCH_PARENT)
                addView(none, MATCH_PARENT, WRAP_CONTENT)
            },
            LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f),
        )
        list.emptyView = none
        foot = list
    }
}

/**
 * One line of a list: a picture on a raised disc, the words, and at its end a tick for the chosen
 * one or an arrow for one that opens more.
 */
abstract class ListRow(ctx: Context, protected val m: Mood, private val disc: Bitmap) : View(ctx) {
    protected val u = resources.displayMetrics.density
    private var first = ""
    private var second = ""
    protected var end = NONE
        private set

    private val big = Soft.text(16 * u, m.ink, Soft.bold)
    private val small = TextPaint(Soft.text(13.5f * u, m.soft))

    /** Draws the picture around the point x, y. */
    protected abstract fun sign(c: Canvas, x: Float, y: Float)

    fun show(a: String, b: String, end: Int) {
        first = a
        second = b
        this.end = end
        contentDescription = if (a == b) a else "$a, $b"
        invalidate()
    }

    override fun onInitializeAccessibilityNodeInfo(n: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(n)
        if (end != MORE) {
            n.isCheckable = true
            n.isChecked = end == TICK
        }
    }

    override fun onMeasure(w: Int, h: Int) =
        setMeasuredDimension(MeasureSpec.getSize(w), (62 * u).toInt())

    override fun onDraw(c: Canvas) {
        val back = layoutDirection == LAYOUT_DIRECTION_RTL
        val cy = height / 2f
        fun at(x: Float) = if (back) width - x else x
        val x = at(50 * u)
        c.drawBitmap(disc, x - disc.width / 2f, cy - disc.height / 2f, null)
        sign(c, x, cy)
        val side = if (back) Paint.Align.RIGHT else Paint.Align.LEFT
        big.textAlign = side
        small.textAlign = side
        val room = width - (88 + if (end == NONE) 24 else 62) * u
        fun cut(s: String, p: Paint) =
            TextUtils.ellipsize(s, TextPaint(p), room, TextUtils.TruncateAt.END).toString()
        if (first == second)
            c.drawText(cut(first, big), at(88 * u), cy - (big.ascent() + big.descent()) / 2, big)
        else {
            c.drawText(cut(first, big), at(88 * u), cy - 3 * u, big)
            c.drawText(cut(second, small), at(88 * u), cy + 16 * u, small)
        }
        val z = at(width - 38 * u)
        val way = if (back) -1 else 1
        if (end == TICK)
            c.drawPath(
                Path().apply {
                    moveTo(z - 8 * u, cy)
                    lineTo(z - 2.5f * u, cy + 5.5f * u)
                    lineTo(z + 8 * u, cy - 6 * u)
                },
                Soft.line(m.mark, 2.6f * u),
            )
        if (end == MORE)
            c.drawPath(
                Path().apply {
                    moveTo(z - way * 3 * u, cy - 6 * u)
                    lineTo(z + way * 3 * u, cy)
                    lineTo(z - way * 3 * u, cy + 6 * u)
                },
                Soft.line(m.soft, 2.2f * u),
            )
    }

    companion object {
        const val NONE = 0
        const val TICK = 1
        const val MORE = 2

        /** The empty disc, the same for all lines. */
        fun disc(m: Mood, u: Float): Bitmap {
            val s = 58 * u
            return Bitmap.createBitmap(s.toInt(), s.toInt(), Bitmap.Config.ARGB_8888).also {
                val i = 8 * u
                Soft.raised(Canvas(it), RectF(i, i, s - i, s - i), s, 2f * u, m)
            }
        }
    }
}

/** A pressed-in line between two parts of a list. */
class Rule(ctx: Context, private val m: Mood) : View(ctx) {
    private val u = resources.displayMetrics.density

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onMeasure(w: Int, h: Int) =
        setMeasuredDimension(MeasureSpec.getSize(w), (25 * u).toInt())

    override fun onDraw(c: Canvas) {
        val y = height / 2f
        c.drawLine(30 * u, y, width - 30 * u, y, Soft.line(m.dark.alpha(150), 1.4f * u))
        c.drawLine(
            30 * u,
            y + 1.4f * u,
            width - 30 * u,
            y + 1.4f * u,
            Soft.line(m.light.alpha(150), 1.2f * u),
        )
    }
}
