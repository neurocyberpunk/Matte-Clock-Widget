package app.softclock

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.Icon
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.util.TypedValue.COMPLEX_UNIT_PX
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import kotlin.math.*
import org.json.JSONArray
import org.json.JSONObject

/**
 * One picture of a widget, w x h dp. `shown` says what each part shows now and is kept up to date
 * here.
 */
abstract class Face(
    protected val ctx: Context,
    protected val s: Store,
    protected val w: Float,
    protected val h: Float,
    protected val now: Long,
    private val shown: JSONObject,
    private val layout: Int,
) {
    protected val u = ctx.resources.displayMetrics.density
    protected val m = s.mood
    protected val say = Say(ctx)
    protected val code = s.token.code
    protected var views = RemoteViews(ctx.packageName, layout)
    protected var fresh = false

    /** Everything: for a new widget, another size or other colours. */
    fun whole(): RemoteViews {
        fresh = true
        shown.put("w", w).put("h", h).put("key", key(ctx, s, now))
        val at = zones()
        for (z in Zone.entries) z.ids.forEachIndexed { i, id ->
            val r = if (s.widget == 0) null else at[z]?.getOrNull(i)
            hide(id, r == null)
            if (r != null) {
                over(id, r)
                views.setContentDescription(id, say[z.title])
            }
        }
        taps()
        // The phone allows only so much memory for the pictures of a widget.
        views.setImageViewBitmap(
            R.id.plate,
            picture(w, h, sqrt(2.2e6f / (w * h * u * u)).coerceAtMost(1f)) {
                back(it)
                ground(it)
                rim(it)
            },
        )
        for (page in Sky.warm.indices) {
            if (Sky.warm[page] != 0) tint(Sky.warm[page], Sky.hue(page, m))
            if (Sky.cool[page] != 0) tint(Sky.cool[page], cool())
        }
        field()
        fixed()
        numbers()
        minutes()
        air()
        return sent()
    }

    /** New numbers on a widget that stands: only what changed moves. */
    fun news(): RemoteViews {
        shown.put("key", key(ctx, s, now))
        numbers()
        minutes()
        air()
        taps()
        return sent()
    }

    /** The next minute; null if this design has nothing to turn. */
    fun minute(): RemoteViews? {
        touched = false
        minutes()
        air()
        return if (touched) sent() else null
    }

    /**
     * What is seen and what is not is said once for each part, at the end: of two such orders in
     * one update the phone would keep the first one for ever.
     */
    private val seen = LinkedHashMap<Int, Boolean>()

    private fun sent(): RemoteViews {
        for ((id, gone) in seen) views.setViewVisibility(id, if (gone) View.GONE else View.VISIBLE)
        seen.clear()
        return views
    }

    /** Where the parts stand that open an app. A widget in the app itself has none. */
    protected abstract fun zones(): Map<Zone, List<RectF>>

    /**
     * Each opens the app that the person chose for it. What lies between them belongs to the clock.
     * The weather that still asks for the place leads to where that is allowed.
     */
    private fun taps() {
        if (s.widget == 0) return
        for (z in Zone.entries) {
            val go =
                Taps.go(
                    ctx,
                    if (z == Zone.SKY && s.weather == null && asks) Taps.home(ctx)
                    else Taps.way(ctx, s, z) ?: TapActivity.of(ctx, z, s.widget),
                )
            for (id in z.ids) views.setOnClickPendingIntent(id, go)
            if (z == Zone.CLOCK) views.setOnClickPendingIntent(android.R.id.background, go)
        }
    }

    /** Both high enough for a finger, and none over the other. */
    protected fun parts(
        clock: RectF,
        sky: RectF,
        price: RectF,
        sky2: RectF? = null,
        price2: RectF? = null,
    ): Map<Zone, List<RectF>> {
        val p = handy(price, h - 2)
        val below = p.top > sky.top && p.left < sky.right && p.right > sky.left
        return mapOf(
            Zone.CLOCK to listOf(clock),
            Zone.SKY to listOfNotNull(handy(sky, if (below) p.top else h - 2), sky2),
            Zone.PRICE to listOfNotNull(p, price2),
        )
    }

    /** A low place grows down first, as far as `end`, then up. */
    protected fun handy(r: RectF, end: Float): RectF {
        val t = RectF(r)
        t.bottom = min(max(t.bottom, t.top + 42), end)
        t.top = min(t.top, t.bottom - 42)
        return t
    }

    /** What is pressed into or stands on the ground. */
    protected abstract fun ground(c: Canvas)

    /** Sizes and colours of the parts. */
    protected abstract fun fixed()

    /** The weather, the price and the date. */
    protected abstract fun numbers()

    /** What changes with each minute. */
    protected abstract fun minutes()

    protected var touched = false

    // ---- Tools ----
    protected fun box(x: Float, y: Float, w: Float, h: Float) = RectF(x, y, x + w, y + h)

    protected fun px(r: RectF) = RectF(r.left * u, r.top * u, r.right * u, r.bottom * u)

    protected fun picture(
        w: Float,
        h: Float,
        q: Float = 1f,
        kind: Bitmap.Config = Bitmap.Config.ARGB_8888,
        draw: (Canvas) -> Unit,
    ): Bitmap =
        Bitmap.createBitmap(
                max(1, (w * u * q).roundToInt()),
                max(1, (h * u * q).roundToInt()),
                kind,
            )
            .also {
                it.density = (ctx.resources.displayMetrics.densityDpi * q).roundToInt()
                draw(Canvas(it).apply { scale(q, q) })
            }

    /** A picture in one colour, which is given to it later: it takes a quarter of the memory. */
    protected fun mask(w: Float, h: Float, q: Float = 1f, draw: (Canvas) -> Unit) =
        picture(w, h, q, Bitmap.Config.ALPHA_8, draw)

    private val round =
        ctx.resources.getDimension(android.R.dimen.system_app_widget_background_radius)

    private fun back(c: Canvas) {
        c.clipPath(
            Path().apply { addRoundRect(0f, 0f, w * u, h * u, round, round, Path.Direction.CW) }
        )
        c.drawColor(m.base.alpha(255 * (100 - s.clear) / 100))
    }

    /** A hair of light on the upper edge, as on a real plate. */
    protected fun rim(c: Canvas) =
        c.drawRoundRect(
            0.5f * u,
            0.5f * u,
            (w - 0.5f) * u,
            (h - 0.5f) * u,
            round,
            round,
            Soft.paint().apply {
                style = Paint.Style.STROKE
                strokeWidth = u
                shader =
                    LinearGradient(
                        0f,
                        0f,
                        w * u * 0.5f,
                        h * u,
                        m.light.alpha(0x90),
                        m.light.alpha(0),
                        Shader.TileMode.CLAMP,
                    )
            },
        )

    /** The outline of the widget, to cut what is drawn over its ground. */
    protected fun plate() =
        Path().apply { addRoundRect(0f, 0f, w * u, h * u, round, round, Path.Direction.CW) }

    protected fun tint(id: Int, color: Int) =
        views.setColorStateList(id, "setIndeterminateTintList", ColorStateList.valueOf(color))

    private fun dye(id: Int, color: Int) =
        views.setColorStateList(id, "setImageTintList", ColorStateList.valueOf(color))

    protected fun place(id: Int, x: Float, y: Float, w: Float? = null, h: Float? = null) {
        views.setViewLayoutMargin(id, RemoteViews.MARGIN_LEFT, x, COMPLEX_UNIT_DIP)
        views.setViewLayoutMargin(id, RemoteViews.MARGIN_TOP, y, COMPLEX_UNIT_DIP)
        extent(id, w, h)
    }

    protected fun extent(id: Int, w: Float?, h: Float?) {
        if (w != null) views.setViewLayoutWidth(id, w, COMPLEX_UNIT_DIP)
        if (h != null) views.setViewLayoutHeight(id, h, COMPLEX_UNIT_DIP)
    }

    protected fun over(id: Int, r: RectF) = place(id, r.left, r.top, r.width(), r.height())

    protected fun size(id: Int, dp: Float, color: Int) {
        views.setTextViewTextSize(id, COMPLEX_UNIT_PX, dp * u)
        views.setTextColor(id, color)
    }

    /**
     * A line of small type; it gets smaller where the room `w` is short. The long name of a place
     * is cut at last. Other words melt into those that stood there.
     */
    protected fun line(
        id: Int,
        text: String,
        x: Float,
        y: Float,
        w: Float,
        dp: Float,
        color: Int,
        bold: Boolean = false,
        align: Int = Gravity.START,
        name: Boolean = false,
    ) {
        val k = Ids.LINES.getValue(id)
        val n = ctx.resources.getResourceEntryName(id)
        val z = max(fit(text, w - 1, dp, bold), if (name) dp * 0.78f else 0f)
        if (differs("$n@", "$x|$y|$w|$z|$color|$align")) {
            place(id, x, y, w, dp * 1.35f)
            for (i in 1..2) {
                size(k[i], z, color)
                views.setInt(k[i], "setGravity", align or Gravity.CENTER_VERTICAL)
            }
        }
        turn(n, k, text)
        hide(id, false)
    }

    protected fun hide(id: Int, gone: Boolean = true) {
        seen[id] = gone
    }

    protected fun wide(text: String, dp: Float, bold: Boolean = false) =
        Soft.text(dp * u, 0, if (bold) Soft.bold else Soft.face).measureText(text) / u

    /** The largest type, up to `most`, in which the text fits. */
    protected fun fit(text: String, room: Float, most: Float, bold: Boolean): Float {
        var z = min(most, most * room / wide(text, most, bold).coerceAtLeast(1f))
        while (z > 6 && wide(text, z, bold) > room) z -=
            0.2f // The widths of small letters are rounded.
        return z.coerceAtLeast(6f)
    }

    // ---- What moves. Android gives a widget all its orders again with each update, so none of
    // them may start a motion: a box is switched to its other side, and only that does. See gen.py.
    // ----
    /**
     * Turns a box to its other side if what it shows is not what it should show. put(side, new,
     * old) fills the side that comes, and the one that goes with what stood there.
     */
    private fun over(name: String, box: Int, text: String, put: (Int, String, String?) -> Unit) {
        val old = shown.optJSONArray(name)
        val was = old?.getString(1)
        if (was == text && !fresh) return
        val to = if (old == null) 0 else if (was == text) old.getInt(0) else 1 - old.getInt(0)
        put(to, text, if (was == text) null else was)
        views.setBoolean(box, "setEnabled", to == 0)
        shown.put(name, JSONArray().put(to).put(text))
        touched = true
    }

    /**
     * A picture that turns into the next one when its state is another; `color`: for one of a
     * single colour.
     */
    protected fun turn(
        name: String,
        box: IntArray,
        state: String,
        color: Int? = null,
        draw: () -> Bitmap,
    ) =
        over(name, box[0], "$state|$color") { side, _, _ ->
            views.setImageViewBitmap(box[1 + side], draw())
            if (color != null) dye(box[1 + side], color)
        }

    /** Text that turns into other text. */
    protected fun turn(name: String, k: IntArray, text: String) =
        over(name, k[0], text) { side, now, old ->
            views.setTextViewText(k[1 + side], now)
            if (old != null) views.setTextViewText(k[2 - side], old)
        }

    /**
     * A thin digit whose stroke flows into the next one. The screen itself moves the stroke, and
     * only where the widget is seen. So the still digit that follows it is set as well.
     */
    protected fun flow(name: String, k: IntArray, digit: Char) =
        over(name, k[0], digit.toString()) { side, now, old ->
            val still = way("num_$now")
            val to =
                if (old.isNullOrEmpty()) 0
                else
                    way("to_${if (old == " ") "x" else old}${now}_${if (side == 0) "a" else "b"}")
            for (i in 1..2) {
                views.setInt(k[i], "setBackgroundResource", if (to == 0) still else to)
                views.setInt(k[i + 2 + 2 * side], "setBackgroundResource", still)
            }
        }

    private fun way(name: String) = ctx.resources.getIdentifier(name, "drawable", ctx.packageName)

    /** Lets something run that plays once at each change of its box. */
    protected fun play(name: String, box: Int) {
        val on = !shown.optBoolean(name, true)
        shown.put(name, on)
        views.setBoolean(box, "setEnabled", on)
        touched = true
    }

    /**
     * The parts of one number of the flip clock, see `tile` in gen.py: its box, the halves of both
     * sides with their pictures and shades, and the hinge.
     */
    protected class Leaf(
        val all: Int,
        val box: Int,
        val up: IntArray,
        val low: IntArray,
        val upPic: IntArray,
        val lowPic: IntArray,
        val upShade: IntArray,
        val lowShade: IntArray,
        val hinge: Int,
    )

    /**
     * Lets the upper half of the old number fall and the lower half of the new one land. half(text,
     * upper) draws them.
     */
    protected fun flap(name: String, k: Leaf, text: String, half: (String, Boolean) -> Bitmap) =
        over(name, k.box, text) { side, now, _ ->
            views.setImageViewBitmap(k.upPic[side], half(now, true))
            views.setImageViewBitmap(k.lowPic[side], half(now, false))
        }

    /**
     * A cell for one character with its middle at cx, cy. In it all is measured for type of 80 dp,
     * and then it is made as large as it should be: so one motion fits every size. `down`: it moves
     * the other way.
     */
    protected fun cell(
        k: IntArray,
        cx: Float,
        cy: Float,
        wide: Float,
        dp: Float,
        color: Int,
        down: Boolean = false,
    ) {
        val z = dp / UNIT
        val w = wide / z + 8
        place(k[0], cx - w / 2, cy - TALL / 2, w, TALL)
        views.setFloat(k[0], "setScaleX", z)
        views.setFloat(k[0], "setScaleY", if (down) -z else z)
        for (i in 1..2) {
            views.setFloat(k[i], "setScaleY", if (down) -1f else 1f)
            views.setTextColor(k[i], color)
        }
    }

    /**
     * The character `c` in the cell n of a row. It rolls if it is another one than before, upward
     * or downward.
     */
    protected fun put(
        n: String,
        k: IntArray,
        c: String,
        cx: Float,
        cy: Float,
        wide: Float,
        dp: Float,
        color: Int,
        down: Boolean,
    ) {
        val was = shown.optJSONArray(n)?.getString(1)
        val dir = if (was != null && was != c) down else shown.optBoolean("$n-", false)
        shown.put("$n-", dir)
        if (
            differs(
                "$n@",
                listOf(cx, cy, wide, dp).joinToString("|") { "${(it * 16).roundToInt()}" } +
                    "|$color|$dir",
            )
        )
            cell(k, cx, cy, wide, dp, color, dir)
        turn(n, k, c)
        hide(k[0], false)
    }

    /** No character in this cell: what stood there rolls away. */
    protected fun none(n: String, k: IntArray) {
        if (fresh && shown.optJSONArray(n)?.getString(1).isNullOrEmpty()) {
            shown.put(n, JSONArray().put(0).put(""))
            hide(k[0])
        } else turn(n, k, "")
    }

    /**
     * Did the number `worth` fall since it was shown last? null: it is the same or was not known.
     */
    protected fun fell(name: String, worth: Double?): Boolean? {
        val was = shown.optDouble("$name=", Double.NaN)
        if (worth == null) shown.remove("$name=") else shown.put("$name=", worth)
        return if (worth == null || was.isNaN() || was == worth) null else worth < was
    }

    private val type by lazy { Soft.text(UNIT * u, 0, Soft.bold) }

    /**
     * A number in one line, its left end at x. Every character has a cell of its own, and only
     * those roll that change: upward if the number grew, downward if it fell. Words stand in one
     * cell.
     */
    protected fun count(
        box: Int,
        name: String,
        cells: Array<IntArray>,
        text: String,
        x: Float,
        y: Float,
        dp: Float,
        color: Int,
        worth: Double?,
    ): Boolean? {
        val signs = text.filter { it !in MARKS }
        val parts =
            if (
                signs.length <= cells.size && signs.none { it.isLetter() && it != 'C' && it != 'F' }
            )
                signs.map { it.toString() }
            else listOf(text)
        val wide = parts.map { type.measureText(it) / u * dp / UNIT }
        var at = x + wide.sum()
        val fell = fell(name, worth)
        if (differs("$name!", text)) views.setContentDescription(box, text)
        hide(box, false)
        cells.forEachIndexed { i, k
            -> // From the end: so the ones stay the ones when the number grows longer.
            val p = parts.size - 1 - i
            if (p < 0) none("$name$i", k)
            else {
                at -= wide[p]
                put(
                    "$name$i",
                    k,
                    parts[p],
                    at + wide[p] / 2,
                    y + dp * 0.62f,
                    wide[p],
                    dp,
                    color,
                    fell ?: false,
                )
            }
        }
        return fell
    }

    /**
     * Shows some of these layers. One that has to go fades first; a later update takes it away, so
     * that nothing moves there unseen.
     */
    protected fun layers(name: String, all: List<Int>, on: Set<Int>) {
        val old = shown.optJSONObject(name)
        fun list(k: String) =
            old?.optJSONArray(k)
                ?.let { a -> List(a.length()) { a.getInt(it) } }
                .orEmpty()
                .mapNotNull { all.getOrNull(it) }
        val was = list("on")
        val leave = was - on
        val late = fresh || now - (old?.optLong("at") ?: 0) !in 0..3000
        val gone = list("off") - on
        if (!fresh && was.toSet() == on && (gone.isEmpty() || !late)) return
        val stay = (leave + if (late) emptyList() else gone).distinct()
        for (id in all) {
            val v = id in on
            if (fresh || v != (id in was)) views.setBoolean(id, "setEnabled", v)
            if (fresh || v != (id in was) || id in gone) hide(id, !v && id !in stay)
        }
        fun save(l: Collection<Int>) = JSONArray().apply { l.forEach { put(all.indexOf(it)) } }
        shown.put(
            name,
            JSONObject()
                .put("on", save(on))
                .put("off", save(stay))
                .put("at", if (leave.isEmpty()) old?.optLong("at") ?: 0 else now),
        )
        touched = true
    }

    /** Something else that was drawn by its state: true if it is another one now. */
    protected fun differs(name: String, state: Any): Boolean {
        if (!fresh && shown.opt(name) == state) return false
        shown.put(name, state)
        touched = true
        return true
    }

    // ---- The weather all over the widget ----
    /**
     * The layer of the sunlight: beams from the corner, or rays round a sun that stands somewhere
     * itself.
     */
    protected open val sun = "beams"

    /**
     * The size of its layers. They are drawn small and stretched: the phone paints them anew for
     * each frame, and what is soft or fast needs no fine dots.
     */
    private fun field() {
        val side = max(w, h)
        for ((k, id) in Ids.AIR) if (k != if (sun == "rays") "beams" else "rays") {
            val q =
                when (k) {
                    "rays" -> 8f
                    "cloud",
                    "fog",
                    "beams" -> 4f
                    "stars" -> 1.6f
                    else -> 2f
                }
            if (k == "rays") extent(id[0], 2 * side / q, 2 * side / q)
            else place(id[0], (w - side) / 2, if (k == "fog") h - side else 0f, side / q, side / q)
            views.setFloat(id[0], "setScaleX", q)
            views.setFloat(id[0], "setScaleY", q)
        }
    }

    private fun air() {
        val x = s.weather
        val on =
            if (x == null || !s.alive) emptyMap()
            else
                Sky.air(x.code(now), x.light(now), m, sun == "rays").mapKeys { (k, _) ->
                    if (k == "beams") sun else k
                }
        for ((k, color) in on) if (differs("air-$k", color)) tint(Ids.AIR.getValue(k)[1], color)
        layers("air", Ids.AIR.values.map { it[0] }, on.keys.map { Ids.AIR.getValue(it)[0] }.toSet())
    }

    // ---- The parts that several designs share ----
    protected val asks
        get() = s.spot.city == null && s.place == null && !Feed.may(ctx)

    protected val city
        get() =
            s.weather?.let { say.age(it.at, now) ?: s.where.ifEmpty { say[R.string.near] } }
                ?: s.where.ifEmpty { say[R.string.weather] }

    protected val degrees
        get() =
            s.weather?.let { say.temp(it.temp(now), s.fahrenheit) + if (s.fahrenheit) "F" else "C" }
                ?: if (asks) say[R.string.tap] else "…"

    protected val stale
        get() = s.coin?.let { say.age(it.at, now) }

    protected val tone
        get() =
            s.coin?.move.let {
                if (it == null || stale != null) m.soft else if (it < 0) m.down else m.up
            }

    protected val title
        get() = if (code == "BTC") say[R.string.bitcoin] else s.token.name

    protected val price
        get() = s.coin?.let { say.price(it.price) } ?: "…"

    private val percent
        get() = if (stale == null) s.coin?.move?.let(say::move) else null

    protected val change
        get() = s.coin?.let { stale ?: percent }.orEmpty()

    /** Within what time, in a few letters. A day goes without saying. */
    private val within
        get() =
            if (s.span == Span.DAY || stale != null || s.coin?.move == null) null
            else say.span(s.span, true)

    /** With that time behind it, if there is room for it. */
    protected fun timed(text: String, room: Float, dp: Float, bold: Boolean = false): String =
        within
            ?.let { "$text · \u2068$it\u2069" }
            ?.takeIf { text.isNotEmpty() && fit(it, room - 1, dp, bold) >= dp * 0.86f } ?: text

    /** The code of the coin and its change; only one of them where there is no room for both. */
    protected fun move(room: Float, dp: Float): String {
        if (s.coin == null) return title
        val both = "$code $change".trim()
        return timed(
            if (fit(both, room - 1, dp, true) >= min(dp, 9f)) both else change.ifEmpty { code },
            room,
            dp,
            true,
        )
    }

    /** The same as a line: the digits of the change roll, the words before and after it stay. */
    protected fun moved(
        text: String,
        x: Float,
        y: Float,
        w: Float,
        dp: Float,
        color: Int,
        align: Int = Gravity.START,
    ) {
        val n = percent
        val i = if (n == null) -1 else text.indexOf(n)
        if (n == null || i < 0) {
            line(R.id.coin, text, x, y, w, dp, color, true, align)
            hide(R.id.move)
            hide(R.id.tail)
            return
        }
        val z = fit(text, w - 1, dp, true)
        val a = text.take(i)
        val b = text.drop(i + n.length)
        val wa = wide(a, z, true)
        val wn = wide(n, z, true)
        val all = wide(text, z, true)
        val x0 =
            when (align) {
                Gravity.END -> x + w - all
                Gravity.CENTER_HORIZONTAL -> x + (w - all) / 2
                else -> x
            }
        if (a.isEmpty()) hide(R.id.coin)
        else line(R.id.coin, a.trimEnd(), x0, y, wa + 2, z, color, true)
        if (b.isEmpty()) hide(R.id.tail)
        else
            line(
                R.id.tail,
                b.trimStart(),
                x0 + all - wide(b.trimStart(), z, true),
                y,
                wide(b.trimStart(), z, true) + 2,
                z,
                color,
                true,
            )
        count(
            R.id.move,
            "c",
            Ids.MOVE,
            n,
            x0 + wa,
            y + z * (1.35f / 2 - 0.62f),
            z,
            color,
            s.coin?.move,
        )
    }

    /** The clouds of the icon. */
    protected open fun cool() = m.cloud

    /** The page of the weather icons for now. */
    protected fun weatherIcon(r: RectF) {
        val x = s.weather
        hide(R.id.sky, x == null || r.width() < 4)
        if (x == null) return
        val code = x.code(now)
        val page = Sky.page(code, x.light(now))
        if (differs("sky@", "$r")) over(R.id.sky, r)
        layers("page", Ids.PAGES.toList(), setOf(Ids.PAGES[page]))
        if (differs("sky!", code)) views.setContentDescription(R.id.sky, say.words(code))
    }

    /** How warm it is, its left end at x. */
    protected fun temp(x: Float, y: Float, dp: Float) {
        count(
            R.id.temp,
            "t",
            Ids.TEMP,
            degrees,
            x,
            y,
            dp,
            m.ink,
            s.weather?.temp(now)?.let { if (s.fahrenheit) it * 1.8 + 32 else it },
        )
    }

    /** Place, temperature, words and the moving icon, to the right of the words or to the left. */
    protected fun weather(
        r: RectF,
        left: Boolean = false,
        air: Float = min(18f, r.width() * 0.11f),
        most: Float = 28f,
    ) {
        val x = s.weather
        val slim = r.height() < if (left) 40 else 46
        val room = r.width() - 2 * air
        val lines = r.height() >= 88 && x != null
        val icon =
            min(r.height() * if (left) 0.78f else 0.62f, min(room * 0.34f, if (left) 72f else 52f))
                .let { if (room < 70 || x == null) 0f else it }
        val gap = if (left) 10f else 6f
        val text = if (icon > 0) room - icon - gap else room
        val tx = r.left + air + if (left && icon > 0) icon + gap else 0f
        val span = if (left) text else room
        val small = min(13f, r.height() * 0.24f)
        val big =
            fit(
                degrees,
                text,
                min(most, r.height() * if (!slim) 0.4f else if (left) 0.6f else 0.5f),
                true,
            )
        val all =
            (if (slim) 0f else small * 1.35f + 1) +
                big * 1.24f +
                if (lines) small * 1.35f + 1 else 0f
        var y = r.top + (r.height() - all) / 2
        if (!slim) {
            line(R.id.place, city, tx, y, text, small, m.soft, name = true)
            y += small * 1.35f + 1
        }
        temp(tx, y, big)
        y += big * 1.24f + 1
        if (lines) line(R.id.words, say.words(x!!.code(now)), tx, y, span, small, m.soft)
        else hide(R.id.words)
        // One line only: the place stands at its other end.
        if (slim) {
            val used = wide(degrees, big, true) + 10
            if (left && x != null && text - used >= 44)
                line(
                    R.id.place,
                    city,
                    tx + used,
                    r.centerY() - 9,
                    text - used,
                    min(13f, big * 0.8f),
                    m.soft,
                    align = Gravity.END,
                    name = true,
                )
            else hide(R.id.place)
        }
        weatherIcon(
            box(
                if (left) r.left + air else r.right - air - icon,
                r.top + (r.height() - icon) / 2,
                icon,
                icon,
            )
        )
    }

    /** The hours ahead side by side: when, what sky, how warm. `n` of them, `step` hours apart. */
    protected fun hours(r: RectF?, n: Int, step: Int, soft: Int) {
        val x = s.weather
        hide(R.id.hours, r == null || x == null)
        if (r == null || x == null) return
        if (differs("hours@", "$r")) over(R.id.hours, r)
        val k = r.width() / n
        val list =
            x.next(now, 1 + n * step)
                .drop(1)
                .filterIndexed { i, _ -> i % step == 0 }
                .take(n)
                .map { (t, deg, code) ->
                    Triple(
                        say.hour(t, x.zone),
                        Sky.page(code, x.light(t + 1800000)),
                        say.temp(deg, s.fahrenheit),
                    )
                }
        turn("hours", HOURS, "$list") {
            picture(r.width(), r.height()) { c ->
                list.forEachIndexed { i, (time, page, deg) ->
                    val cx = k * (i + 0.5f) * u
                    val y0 = (r.height() - 66) / 2
                    fun put(text: String, y: Float, dp: Float, color: Int, bold: Boolean) =
                        c.drawText(
                            text,
                            cx,
                            (y0 + y) * u,
                            Soft.text(
                                    fit(text, k - 4, dp, bold) * u,
                                    color,
                                    if (bold) Soft.bold else Soft.face,
                                )
                                .apply { textAlign = Paint.Align.CENTER },
                        )
                    put(time, 12f, 11.5f, soft, false)
                    val z = 12.5f * u
                    val cy = (y0 + 31) * u
                    Sky.icon(ctx, page, m).apply {
                        setBounds(
                            (cx - z).toInt(),
                            (cy - z).toInt(),
                            (cx + z).toInt(),
                            (cy + z).toInt(),
                        )
                        draw(c)
                    }
                    put(deg, 60f, 13.5f, m.ink, true)
                }
            }
        }
    }

    /**
     * The price for a narrow place: a very long one leaves out the sign of the dollar to stay
     * readable.
     */
    protected fun priceFor(room: Float, most: Float) =
        if (s.coin != null && fit(price, room, most, true) < min(most, 9.5f))
            price.replace("$", "").trim('\u00A0')
        else price

    /** The price in one line. */
    protected fun priceText(
        x: Float,
        y: Float,
        dp: Float,
        color: Int,
        centre: Float? = null,
        price: String = this.price,
    ) {
        val tw = wide(price, dp, true)
        val x0 = if (centre != null) centre - tw / 2 else x
        count(R.id.price, "q", Ids.PRICE, price, x0, y, dp, color, s.coin?.price)?.let {
            glow(box(x0, y, tw, dp * 1.24f), it)
        }
    }

    /** A light in the colour of the way it went shines up behind the new price. */
    protected fun glow(r: RectF, fell: Boolean) {
        if (fresh) return
        val a = r.height() * 0.9f
        over(R.id.glow, box(r.left - a, r.top - a * 0.6f, r.width() + 2 * a, r.height() + 1.2f * a))
        dye(R.id.glow0, (if (fell) m.down else m.up).alpha(if (m.pale) 105 else 95))
        play("glow", R.id.glow)
    }

    /** The prices of the time that the person chose, if they are here. */
    protected val trace
        get() = s.coin?.line?.takeIf { it.size > 1 }

    /** Their line in the box c, with a pulse at its end. */
    protected fun spark(c: RectF?) {
        val b = trace
        hide(R.id.spark, c == null || b == null)
        hide(R.id.pulse, c == null || b == null)
        if (c == null || b == null) return
        if (differs("pulse", tone)) tint(R.id.pulse0, tone)
        if (differs("spark@", "$c")) over(R.id.spark, c)
        turn("spark", SPARK, "$c|${b.hashCode()}", tone) {
            var end = PointF()
            mask(c.width(), c.height()) {
                    end = Soft.spark(it, c.width() * u, c.height() * u, b, tone, u)
                }
                .also {
                    place(R.id.pulse, c.left + end.x / u - 10, c.top + end.y / u - 10, 20f, 20f)
                }
        }
    }

    /** A picture for a hand of a clock that turns by itself. */
    protected fun handOf(id: Int, which: String, b: Bitmap) =
        views.setIcon(id, which, Icon.createWithBitmap(b))

    companion object {
        /** The type and the height of a cell for one character, see gen.py. */
        const val UNIT = 80f
        const val TALL = 100f
        /** Marks of direction, which take no room. */
        const val MARKS = "\u200E\u200F\u061C\u2066\u2067\u2068\u2069"
        private val HOURS = intArrayOf(R.id.hours, R.id.hoursa, R.id.hoursb)
        private val SPARK = intArrayOf(R.id.spark, R.id.sparka, R.id.sparkb)

        /** What the numbers of a widget depend on besides the minute. */
        fun key(ctx: Context, s: Store, now: Long): String {
            val local = now + java.util.TimeZone.getDefault().getOffset(now)
            return "${local / 3600000}|${s.weather?.light(now)}|${s.weather?.at}|${s.spot.id}|${s.where}|${s.token.code}|${s.span}|${s.coin?.line?.size}|${s.coin?.at}|${s.coin != null && now - s.coin!!.at > 3600000}|${s.fahrenheit}|${ctx.tongue}|${android.text.format.DateFormat.is24HourFormat(ctx.phone)}"
        }

        /**
         * Its colours: other ones need a new picture of everything. So does a new version of the
         * app, for the phone then forgets what stands on the home screen.
         */
        fun looks(s: Store) = "${s.theme.id}|${s.pale}|${s.clear}|${s.alive}|${s.version}"
    }
}

/**
 * The first design: a round groove with the minutes as an arc, the seconds as a light, and the time
 * in the middle.
 */
class DialFace(ctx: Context, s: Store, w: Float, h: Float, now: Long, shown: JSONObject) :
    Face(ctx, s, w, h, now, shown, R.layout.widget) {
    private val dial: RectF
    private val sky: RectF
    private val coin: RectF
    private var week: RectF? = null

    override fun zones() = parts(dial, sky, coin, week)

    init {
        val e = 16f
        val iw = w - 2 * e
        val ih = h - 2 * e
        if (w > h * 1.3f) {
            val d = min(ih, iw * 0.5f)
            val x = e + d + 16
            val p = (ih - 10) / 2
            dial = box(e, e + (ih - d) / 2, d, d)
            sky = box(x, e, w - e - x, p)
            coin = box(x, e + p + 10, w - e - x, p)
        } else {
            val side = iw >= 230
            val wk = if (h >= 470 && side) 100f else 0f
            val rest = ih - (if (wk > 0) wk + 14 else 0f)
            val p =
                if (side) (rest * 0.3f).coerceIn(56f, 116f)
                else (rest * if (h < 300) 0.17f else 0.23f).coerceIn(28f, 96f)
            val foot = if (side) p else 2 * p + 10
            val d = min(iw * (if (side) 0.86f else 1f), rest - foot - 14).coerceAtLeast(40f)
            val y = e + (rest - foot - 14 - d) / 2
            val fy = e + rest - foot
            dial = box(e + (iw - d) / 2, y, d, d)
            if (side) {
                val half = (iw - 12) / 2
                sky = box(e, fy, half, p)
                coin = box(e + half + 12, fy, half, p)
            } else {
                sky = box(e, fy, iw, p)
                coin = box(e, fy + p + 10, iw, p)
            }
            if (wk > 0) week = box(e, h - e - wk, iw, wk)
        }
    }

    override fun ground(c: Canvas) {
        Soft.dial(c, dial.left * u, dial.top * u, dial.width() * u, m)
        for (r in listOf(sky, coin)) Soft.sunken(
            c,
            px(r),
            min(26f, r.height() / 2) * u,
            3.4f * u,
            m,
        )
    }

    private val inner = (dial.width() - 2 * Soft.knob(dial.width())) * 0.84f
    private val dp = inner / 2.75f
    private val dated = dial.width() >= 130
    private val top =
        dial.top + dial.height() / 2 - dp * 0.62f + if (dated) dial.width() * 0.035f else 0f

    override fun fixed() {
        val d = dial.width()
        for (id in intArrayOf(R.id.comet, R.id.arc, R.id.glint)) over(id, dial)
        handOf(R.id.comet, "setSecondHand", picture(d, d) { Soft.comet(it, d * u, m) })
        views.setImageViewBitmap(R.id.glint0, picture(d, d, 0.5f) { Soft.streak(it, d * u, m) })
        size(R.id.colon, dp, m.ink)
        views.setViewPadding(R.id.colon, 0, 0, 0, (dp * 0.12f * u).toInt())
    }

    override fun minutes() {
        val t = say.digits(now)
        val alone = t[0] == ' '
        if (
            differs("row", alone)
        ) { // Each digit has its place and keeps it, whatever the others do.
            val cell = wide("0", dp, true) * 1.04f
            val gap = wide(":", dp, true) * 1.15f
            val tall = dp * 1.24f
            var x = dial.centerX() - (cell * (if (alone) 3 else 4) + gap) / 2
            Ids.TIME.forEachIndexed { i, k ->
                if (i == 2) {
                    place(R.id.colon, x, top, gap, tall)
                    x += gap
                }
                if (i > 0 || !alone) {
                    cell(k, x + cell / 2, top + tall / 2, cell, dp, m.ink)
                    x += cell
                }
            }
            hide(Ids.TIME[0][0], alone)
        }
        Ids.TIME.forEachIndexed { i, k -> turn("d$i", k, t.substring(i, i + 1)) }
        val min = Math.floorMod((now + java.util.TimeZone.getDefault().getOffset(now)) / 60000, 60)
        if (!differs("minute", min)) return
        views.setContentDescription(R.id.time, say.clock(now))
        val d = dial.width()
        turn("arc", ARC, "$min", m.glow) { mask(d, d) { Soft.arc(it, d * u, min / 60f, m) } }
        // A light runs along the ring into the head of the arc, which grows as it comes.
        views.setFloat(R.id.glint, "setRotation", min * 6f)
        if (!fresh) play("glint", R.id.glint)
    }

    override fun numbers() {
        hide(R.id.date, !dated)
        if (dated) {
            val z = (dial.width() * 0.066f).coerceIn(12f, 17f)
            line(
                R.id.date,
                say.date(now),
                dial.left + (dial.width() - inner) / 2,
                top - z * 1.3f,
                inner,
                z,
                m.soft,
                align = Gravity.CENTER_HORIZONTAL,
            )
        }
        weather(sky)
        coin()
        week()
    }

    private fun coin() {
        val r = coin
        val b = s.coin
        val slim = r.height() < 46
        val pad = min(18f, r.width() * if (slim && r.width() < 80) 0.09f else 0.11f)
        val room = r.width() - 2 * pad
        val side = b != null && r.width() >= 230
        val below = b != null && !side && r.height() >= 88
        val text = if (side) room * 0.5f else room
        val small = min(13f, r.height() * 0.24f)
        // One line only: the code of the coin stands at its other end, if the price stays readable.
        val end = wide(code, 11f, true) + 2
        val coded = slim && fit(price, text - end - 8, 20f, true) >= 11f
        val most =
            min(
                24f,
                if (slim) r.height() * 0.5f
                else if (below) r.height() * 0.22f else r.height() * 0.36f,
            )
        val own = if (coded) text - end - 8 else text
        val sum = priceFor(own, most)
        val big = fit(sum, own, most, true)
        val all = (if (slim) 0f else small * 1.35f + 1) + big * 1.24f
        var y = if (below) r.top + r.height() * 0.11f else r.top + (r.height() - all) / 2
        if (slim) {
            if (coded)
                line(
                    R.id.coin,
                    code,
                    r.left + pad + text - end,
                    r.centerY() - 8,
                    end,
                    11f,
                    m.soft,
                    true,
                    Gravity.END,
                )
            else hide(R.id.coin)
            hide(R.id.move)
            hide(R.id.tail)
        } else {
            moved(move(text, small), r.left + pad, y, text, small, tone)
            y += small * 1.35f + 1
        }
        priceText(r.left + pad, y, big, if (slim) tone else m.ink, price = sum)
        y += big * 1.24f
        spark(
            if (side)
                RectF(
                    r.left + pad + text + 8,
                    r.top + r.height() * 0.16f,
                    r.right - pad + 5,
                    r.bottom - r.height() * 0.16f,
                )
            else if (below)
                RectF(r.left + pad - 7, y + 1, r.right - pad + 7, r.bottom - r.height() * 0.09f)
            else null
        )
    }

    private fun week() {
        val r = week
        val x = s.weather
        val days = x?.days?.filter { it.start + 86400000 > now }.orEmpty()
        hide(R.id.week, r == null || days.isEmpty())
        if (r == null || x == null || days.isEmpty()) return
        // The picture reaches past the row so that the soft shadows are not cut.
        if (differs("week@", "$r"))
            place(R.id.week, r.left - 12, r.top - 12, r.width() + 24, r.height() + 24)
        val n = min(days.size, ((r.width() + 10) / 56).toInt())
        val k = (r.width() - (n - 1) * 10) / n
        turn(
            "week",
            WEEK,
            "$n|${ctx.tongue}|${s.fahrenheit}|" +
                days.take(n).joinToString { "${it.start} ${it.code} ${it.high} ${it.low}" },
        ) {
            picture(r.width() + 24, r.height() + 24) { c ->
                days.take(n).forEachIndexed { i, d ->
                    val b =
                        px(RectF(12 + i * (k + 10), 12f, 12 + i * (k + 10) + k, 12 + r.height()))
                    Soft.raised(c, b, 18 * u, 3 * u, m)
                    fun put(t: String, y: Float, color: Int, bold: Boolean) =
                        c.drawText(
                            t,
                            b.centerX(),
                            b.top + y * u,
                            Soft.text(
                                    fit(t, k - 6, 13f, bold) * u,
                                    color,
                                    if (bold) Soft.bold else Soft.face,
                                )
                                .apply { textAlign = Paint.Align.CENTER },
                        )
                    put(
                        say.day(d.start + 43200000, x.zone),
                        20f,
                        if (i == 0) m.mark else m.soft,
                        i == 0,
                    )
                    val z = 13 * u
                    val cy = b.top + 42 * u
                    Sky.icon(ctx, Sky.page(d.code, true), m).apply {
                        setBounds(
                            (b.centerX() - z).toInt(),
                            (cy - z).toInt(),
                            (b.centerX() + z).toInt(),
                            (cy + z).toInt(),
                        )
                        draw(c)
                    }
                    put(say.temp(d.high, s.fahrenheit), 73f, m.ink, true)
                    put(say.temp(d.low, s.fahrenheit), 90f, m.soft, false)
                }
            }
        }
        views.setContentDescription(
            R.id.week,
            days.take(n).joinToString {
                "${say.day(it.start + 43200000, x.zone)}: ${say.words(it.code)}, ${say.temp(it.high, s.fahrenheit)}"
            },
        )
    }

    private companion object {
        val ARC = intArrayOf(R.id.arc, R.id.arca, R.id.arcb)
        val WEEK = intArrayOf(R.id.week, R.id.weeka, R.id.weekb)
    }
}
