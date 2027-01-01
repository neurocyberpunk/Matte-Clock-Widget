package app.softclock

import android.animation.*
import android.app.Activity
import android.graphics.drawable.*
import android.view.*
import android.widget.*
import java.time.Duration
import org.junit.Assert.*
import org.robolectric.Robolectric
import org.robolectric.shadows.*

/**
 * A home screen with one widget on it, which does what Android does: it merges each update into all
 * that came before, and then gives ALL of it to the widget again. What moves by that moves on the
 * phone too.
 */
class Host(whole: RemoteViews, private val w: Int, private val h: Int) {
    // The pictures lie outside the memory that Java watches.
    init {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(10))
        if (++made % 6 == 0) System.gc()
    }

    private val door = Robolectric.buildActivity(Activity::class.java).setup()
    private val room = door.get()
    private val home = FrameLayout(room).also { room.setContentView(it) }
    private val u = room.resources.displayMetrics.density
    private val sheet =
        android.graphics.Bitmap.createBitmap(60, 60, android.graphics.Bitmap.Config.ARGB_8888)
    /** All orders that the phone keeps for the widget. */
    val kept = RemoteViews(whole)
    var view: View = build()
        private set

    init {
        single(whole)
    }

    /** The home screen is no longer needed. */
    fun close() {
        home.removeAllViews()
        door.pause().stop().destroy()
    }

    /** The phone starts anew, and builds the widget from what it kept. */
    fun restart() {
        view = build()
    }

    private fun build(): View {
        home.removeAllViews()
        return RemoteViews(kept).apply(room, home).also {
            home.addView(it, FrameLayout.LayoutParams((w * u).toInt(), (h * u).toInt()))
            it.measure(exactly(w), exactly(h))
            it.layout(0, 0, (w * u).toInt(), (h * u).toInt())
            pass(60)
            it.draw(android.graphics.Canvas(sheet))
        }
    }

    private fun exactly(d: Int) =
        View.MeasureSpec.makeMeasureSpec((d * u).toInt(), View.MeasureSpec.EXACTLY)

    /** `seen`: the widget lies on the page of the home screen that is shown now. */
    fun send(up: RemoteViews, seen: Boolean = true) {
        single(up)
        merge.invoke(kept, up)
        RemoteViews(kept).reapply(room, view)
        view.measure(exactly(w), exactly(h))
        view.layout(0, 0, (w * u).toInt(), (h * u).toInt())
        if (seen) draw()
    }

    /** Lets time go by. The test clock draws one frame for each step. */
    fun pass(ms: Int, step: Long = 20) =
        repeat((ms / step).toInt()) {
            ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(step))
        }

    /**
     * Of two equal orders in one update the phone would keep the first for ever and undo and redo
     * it with each new update.
     */
    private fun single(v: RemoteViews) {
        val keys = orders(v).map { key.invoke(it) as String }
        val twice = keys.groupBy { it }.filter { it.value.size > 1 }.keys
        assertEquals("said twice: ${twice.map(::name)}", 0, twice.size)
    }

    /** A key ends or begins with the number of a view: put its name to it. */
    private fun name(k: String) =
        k +
            " " +
            Regex("\\d{6,}")
                .findAll(k)
                .mapNotNull { n ->
                    runCatching { room.resources.getResourceEntryName(n.value.toInt()) }.getOrNull()
                }
                .joinToString()

    val size
        get() = orders(kept).size

    /** The phone draws the widget: only that lets the strokes of the thin digits begin. */
    fun draw() =
        view.draw(android.graphics.Canvas(sheet).apply { scale(60 / (w * u), 60 / (h * u)) })

    /**
     * The widget as the phone draws it: with its own renderer, which also cuts round corners and
     * moves the weather.
     */
    fun photo(): android.graphics.Bitmap =
        android.graphics.Bitmap.createBitmap(
                view.width,
                view.height,
                android.graphics.Bitmap.Config.ARGB_8888,
            )
            .also { shoot.invoke(null, view, it) }

    /**
     * Starts what moves in the weather, as a home screen does that is seen. Here the clock of the
     * test moves it: the renderer that makes a picture ends with that picture, and all that it
     * moved with it. And Robolectric lets what is endless run only twice, unless it is told
     * otherwise.
     */
    fun live() {
        for (v in views(view)) if (
            v is ProgressBar &&
                (v.parent as View).let { p ->
                    generateSequence(p) { it.parent as? View }
                        .takeWhile { it !== home }
                        .all { it.visibility == View.VISIBLE }
                }
        )
            (v.indeterminateDrawable as? AnimatedVectorDrawable)
                ?.takeIf { it !in going || !it.isRunning }
                ?.let { d ->
                    going += d
                    runCatching { start(d) }
                        .onFailure {
                            throw IllegalStateException(
                                "${room.resources.getResourceEntryName(v.id)} runs already",
                                it,
                            )
                        }
                }
    }

    private val going = HashSet<Drawable>()

    /** Without the weather, which moves all the time: to compare what stands. */
    fun calm() {
        for (v in views(view)) if (v is ProgressBar) v.visibility = View.INVISIBLE
    }

    /** The boxes in which something moves now. */
    val moving: Set<String>
        get() =
            views(view)
                .filter { v ->
                    run(v.stateListAnimator) ||
                        (v.background as? AnimatedStateListDrawable)?.let { d ->
                            turning.get(d)?.let { t ->
                                (t.javaClass
                                        .getDeclaredField("mAvd")
                                        .apply { isAccessible = true }
                                        .get(t) as AnimatedVectorDrawable)
                                    .isRunning
                            }
                        } == true
                }
                .map { box(it) }
                .toSet()

    private fun run(s: StateListAnimator?) =
        s != null && (running.get(s) as Animator?)?.isStarted == true

    /** The box whose switch moves this view. */
    private fun box(v: View): String {
        var p = v.parent as View
        while (p.isDuplicateParentStateEnabled) p = p.parent as View
        return room.resources.getResourceEntryName(p.id)
    }

    fun views(v: View): List<View> =
        listOf(v) +
            if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) }
            else emptyList()

    /** The text on the side of a box that is seen. */
    fun text(id: Int): String {
        val b = view.findViewById<ViewGroup>(id)
        if (b.visibility != View.VISIBLE) return ""
        val t =
            (0 until b.childCount).map { b.getChildAt(it) as TextView }.filter { it.alpha > 0.99f }
        assertEquals("one side of ${room.resources.getResourceEntryName(id)}", 1, t.size)
        return t[0].text.toString()
    }

    companion object {
        private var made = 0

        private fun all(a: Animator): List<Animator> =
            if (a is AnimatorSet) a.childAnimations.flatMap(::all) else listOf(a)

        /** Lets a picture move with the clock of the test, without an end if it has none. */
        fun start(d: AnimatedVectorDrawable) {
            d.reset()
            force.invoke(d)
            for (a in all(set.get(play.get(d)) as Animator)) if (
                a is ValueAnimator && times.getInt(a) == 1
            )
                times.setInt(a, ValueAnimator.INFINITE)
            d.start()
        }

        private val shoot =
            Class.forName("org.robolectric.shadows.HardwareRenderingScreenshot")
                .getDeclaredMethod(
                    "takeScreenshot",
                    View::class.java,
                    android.graphics.Bitmap::class.java,
                )
                .apply { isAccessible = true }

        private fun field(c: String, n: String) =
            Class.forName(c).getDeclaredField(n).apply { isAccessible = true }

        private val force = AnimatedVectorDrawable::class.java.getMethod("forceAnimationOnUI")
        private val play = field("android.graphics.drawable.AnimatedVectorDrawable", "mAnimatorSet")
        private val set =
            field(
                "android.graphics.drawable.AnimatedVectorDrawable\$VectorDrawableAnimatorUI",
                "mSet",
            )
        private val times = field("android.animation.ValueAnimator", "mRepeatCount")
        private val merge =
            RemoteViews::class.java.getMethod("mergeRemoteViews", RemoteViews::class.java)
        private val list = field("android.widget.RemoteViews", "mActions")
        private val key =
            Class.forName("android.widget.RemoteViews\$Action").getMethod("getUniqueKey").apply {
                isAccessible = true
            }
        private val running = field("android.animation.StateListAnimator", "mRunningAnimator")
        private val turning =
            field("android.graphics.drawable.AnimatedStateListDrawable", "mTransition")

        fun orders(v: RemoteViews) = (list.get(v) as? List<*>).orEmpty().map { it!! }

        fun memory(v: RemoteViews) =
            RemoteViews::class.java.getMethod("estimateMemoryUsage").invoke(v) as Int

        /** What the phone allows: 6 bytes for each pixel of the screen. */
        const val LIMIT = 1344 * 2992 * 6
    }
}
