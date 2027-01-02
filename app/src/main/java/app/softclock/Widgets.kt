package app.softclock

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import kotlin.concurrent.thread
import org.json.JSONObject

/** The four designs. `wide` x `high`: the size in dp in which the app shows them. */
enum class Look(val widget: Class<out SoftWidget>, val title: Int, val wide: Int, val high: Int) {
    DIAL(ClockWidget::class.java, R.string.dial, 400, 210),
    PAGES(PagesWidget::class.java, R.string.pages, 400, 210),
    GAUGES(GaugesWidget::class.java, R.string.gauges, 400, 210),
    HORIZON(HorizonWidget::class.java, R.string.horizon, 400, 210);

    fun face(ctx: Context, s: Store, w: Float, h: Float, now: Long, shown: JSONObject): Face =
        when (this) {
            DIAL -> DialFace(ctx, s, w, h, now, shown)
            PAGES -> PagesFace(ctx, s, w, h, now, shown)
            GAUGES -> GaugesFace(ctx, s, w, h, now, shown)
            HORIZON -> HorizonFace(ctx, s, w, h, now, shown)
        }
}

// The phone knows a placed widget by the name of its class, so these names must stay.
class ClockWidget : SoftWidget()

class PagesWidget : SoftWidget()

class GaugesWidget : SoftWidget()

class HorizonWidget : SoftWidget()

/** Takes the calls of the phone. Drawing is done off the main thread. */
abstract class SoftWidget : AppWidgetProvider() {
    override fun onReceive(ctx: Context, i: Intent) {
        val hold = goAsync()
        thread {
            try {
                answer(ctx, i)
            } finally {
                hold?.finish()
            }
        }
    }

    private fun answer(ctx: Context, i: Intent) {
        val id = i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        when (i.action) {
            Widgets.TICK -> Widgets.tick(ctx)
            AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED -> {
                Widgets.back(ctx, id) // It has a size, so it is there.
                Widgets.draw(ctx, id)
            }
            AppWidgetManager.ACTION_APPWIDGET_DELETED -> {
                Widgets.gone(ctx, id)
                Widgets.rest(ctx)
                Widgets.watcher?.invoke()
            }
            AppWidgetManager.ACTION_APPWIDGET_UPDATE -> {
                Widgets.beat(ctx)
                i.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)?.forEach {
                    Widgets.draw(ctx, it)
                }
                Widgets.run(ctx)
                Widgets.watcher?.invoke()
            }
            AppWidgetManager.ACTION_APPWIDGET_ENABLED,
            AppWidgetManager.ACTION_APPWIDGET_DISABLED -> Widgets.rest(ctx)
            Intent.ACTION_PACKAGE_FULLY_REMOVED ->
                Widgets.fresh(ctx) // A touch may have led to that app.
            // The phone started, the app is new, the clock or the language of the phone was
            // changed.
            else -> Widgets.start(ctx)
        }
    }
}

/** All placed widgets of the four designs. */
object Widgets {
    const val TICK = "app.softclock.TICK"

    /** The open app wants to know at once when a widget came or went. */
    @Volatile var watcher: (() -> Unit)? = null

    private fun manager(ctx: Context) = AppWidgetManager.getInstance(ctx)

    fun all(ctx: Context): Map<Int, Look> =
        Look.entries
            .flatMap { k ->
                manager(ctx).getAppWidgetIds(ComponentName(ctx, k.widget)).map { it to k }
            }
            .toMap()

    /**
     * Those that the app lists. The phone counts the widgets of every home screen that is
     * installed, also if the person uses another one now.
     */
    fun listed(ctx: Context): Map<Int, Look> {
        val s = Store(ctx)
        val dropped = s.dropped
        val home = home(ctx)
        return all(ctx).filterKeys {
            it !in dropped && (home == null || (s.home(it) ?: home) == home)
        }
    }

    /** The home screen in use; null: the phone asks each time. */
    fun home(ctx: Context): String? =
        ctx.packageManager
            .resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            ?.activityInfo
            ?.packageName
            ?.takeIf { it != "android" }

    /** Notes where the widget is, if it is a new one. */
    private fun greet(ctx: Context, id: Int) {
        val s = Store(ctx)
        if (!s.shown(id).has("look")) home(ctx)?.let { s.home(id, it) }
    }

    /**
     * Only the home screen can remove a widget. But the phone may still count one that is gone from
     * there: the person takes it off the list of the app, with all its settings.
     */
    fun drop(ctx: Context, id: Int) {
        val s = Store(ctx)
        s.forget(id)
        s.dropped += id
        watcher?.invoke()
    }

    /** The one that went last, and when. */
    @Volatile var left = 0 to 0L

    /** Waits for a drawing that is under way, or that would note the widget once more. */
    @Synchronized
    fun gone(ctx: Context, id: Int) {
        Store(ctx).forget(id)
        left = id to SystemClock.elapsedRealtime()
    }

    /** The largest number that a widget had so far: a new one always gets a larger one. */
    fun newest(ctx: Context) = maxOf(all(ctx).keys.maxOrNull() ?: 0, left.first)

    /** It was on the home screen after all. */
    fun back(ctx: Context, id: Int) {
        val s = Store(ctx)
        if (id !in s.dropped) return
        s.dropped -= id
        watcher?.invoke()
    }

    private fun ticker(ctx: Context) =
        PendingIntent.getBroadcast(
            ctx,
            0,
            Intent(ctx, ClockWidget::class.java).setAction(TICK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /** Every coin that is on show somewhere, and how far back its lines go. */
    fun watched(ctx: Context): Map<Token, Set<Span>> =
        (listOf(0) + all(ctx).keys)
            .map { Store(ctx, it) }
            .groupBy({ it.token }, { it.span })
            .mapValues { it.value.toSet() }

    /** And every place whose weather is. */
    fun spots(ctx: Context): Set<Spot> =
        (listOf(0) + all(ctx).keys).map { Store(ctx, it).spot }.toSet()

    fun start(ctx: Context) {
        beat(ctx)
        drawAll(ctx)
        run(ctx)
    }

    fun drawAll(ctx: Context) = all(ctx).keys.forEach { draw(ctx, it) }

    /** New numbers came: turn the pages that changed. */
    fun fresh(ctx: Context) =
        all(ctx).forEach { (id, look) -> renew(ctx, id, look, System.currentTimeMillis()) }

    /**
     * Orders the next minute. This comes before all that takes time: the phone may stop this app at
     * any moment once nobody looks at it, and then the clock would stand still.
     */
    fun beat(ctx: Context) {
        if (all(ctx).isNotEmpty()) plan(ctx)
    }

    /** Keeps time and numbers going while there is a widget. */
    fun run(ctx: Context) {
        if (all(ctx).isEmpty()) return
        plan(ctx)
        FeedJob.steady(ctx)
        hurry(ctx)
    }

    fun rest(ctx: Context) {
        if (all(ctx).isEmpty()) {
            FeedJob.stop(ctx)
            ctx.getSystemService(AlarmManager::class.java).cancel(ticker(ctx))
        }
    }

    /**
     * The next minute. RTC does not wake the phone: while it sleeps nothing runs, and the page
     * turns as the screen comes on.
     */
    private fun plan(ctx: Context) {
        val next = (System.currentTimeMillis() / 60000 + 1) * 60000
        ctx.getSystemService(AlarmManager::class.java).setExact(AlarmManager.RTC, next, ticker(ctx))
    }

    private fun hurry(ctx: Context) {
        val s = Store(ctx)
        val old = System.currentTimeMillis() - 300000
        if (
            ctx.getSystemService(PowerManager::class.java).isInteractive &&
                (spots(ctx).any {
                    (it.city != null || s.place != null || Feed.may(ctx)) &&
                        (s.sky(it)?.at ?: 0) < old
                } || watched(ctx).keys.any { (s.coin(it)?.at ?: 0) < old })
        )
            FeedJob.now(ctx)
    }

    private fun size(o: Bundle): Pair<Int, Int>? {
        val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        return if (w > 0 && h > 0) w to h else null
    }

    /**
     * Some home screens tell the size of a new widget only as they take it, and the phone learns it
     * when they start the next time.
     */
    fun sized(ctx: Context, id: Int, o: Bundle) {
        val (w, h) = size(o) ?: return
        Store(ctx).size(id, w, h)
        if (size(manager(ctx).getAppWidgetOptions(id)) == null) draw(ctx, id)
    }

    @Synchronized
    fun draw(ctx: Context, id: Int) {
        val look = all(ctx)[id] ?: return
        greet(ctx, id)
        val m = manager(ctx)
        val c = ctx.spoken
        val s = Store(ctx, id)
        // The dial is made for a square place, the others for a flat one.
        val (w, h) =
            size(m.getAppWidgetOptions(id))
                ?: s.size(id)
                ?: (360 to if (look == Look.DIAL) 360 else 200)
        val shown = s.shown(id).put("look", Face.looks(s))
        m.updateAppWidget(
            id,
            look.face(c, s, w.toFloat(), h.toFloat(), System.currentTimeMillis(), shown).whole(),
        )
        s.shown(id, shown)
    }

    @Synchronized
    private fun renew(ctx: Context, id: Int, look: Look, now: Long) {
        val s = Store(ctx, id)
        val shown = s.shown(id)
        if (!shown.has("w") || shown.optString("look") != Face.looks(s)) return draw(ctx, id)
        val f = face(ctx.spoken, s, look, now, shown)
        manager(ctx).partiallyUpdateAppWidget(id, f.news())
        s.shown(id, shown)
    }

    @Synchronized
    fun tick(ctx: Context) {
        val now = System.currentTimeMillis()
        val list = all(ctx)
        if (list.isNotEmpty()) plan(ctx)
        val c = ctx.spoken
        for ((id, look) in list) {
            val s = Store(ctx, id)
            val shown = s.shown(id)
            // The day, the hour's weather, the light, the language or the colours changed, or the
            // screen was off for long: the numbers too.
            if (
                shown.optString("key") != Face.key(c, s, now) ||
                    shown.optString("look") != Face.looks(s)
            )
                renew(ctx, id, look, now)
            else {
                val f = face(c, s, look, now, shown)
                f.minute()?.let { manager(ctx).partiallyUpdateAppWidget(id, it) }
                s.shown(id, shown)
            }
        }
        if (list.isNotEmpty()) hurry(ctx)
    }

    private fun face(ctx: Context, s: Store, look: Look, now: Long, shown: JSONObject) =
        look.face(
            ctx,
            s,
            shown.getDouble("w").toFloat(),
            shown.getDouble("h").toFloat(),
            now,
            shown,
        )
}
