package app.softclock

import android.app.Activity
import android.app.AlertDialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.RemoteViews
import kotlin.concurrent.thread

/**
 * How a widget gets from the app to the home screen: that one asks the person, and then places it.
 * For this it has to be awake and in front, as when the person places a widget by hand. A home
 * screen that was stopped meanwhile throws away what it took before it starts anew, and one that
 * lies in the background may take a widget and never show it. So the app first goes there. From
 * then on the phone lets only a service ask.
 */
object Ask {
    /** Goes to the home screen, and closes what is open there. */
    val home: Intent
        get() =
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** The person wanted a widget. `newest`: the newest one until then. */
    class Wish(val look: Look, val at: Long, val newest: Int)

    @Volatile var wish: Wish? = null

    /** The widget that the home screen took last, and when. */
    @Volatile var taken = 0 to 0L

    private var photo: Bitmap? = null

    /** The widget looks as in the photo. */
    fun go(a: Activity, k: Look, photo: Bitmap?) {
        wish = Wish(k, SystemClock.elapsedRealtime(), Widgets.newest(a))
        this.photo = photo
        if (runCatching { a.startForegroundService(Intent(a, AskService::class.java)) }.isSuccess)
            a.startActivity(home)
        else request(a)
    }

    fun request(ctx: Context) {
        val k = wish?.look ?: return
        val look = Bundle()
        photo?.let { b ->
            look.putParcelable(
                AppWidgetManager.EXTRA_APPWIDGET_PREVIEW,
                RemoteViews(ctx.packageName, R.layout.sample).apply {
                    setImageViewBitmap(R.id.plate, b)
                },
            )
        }
        photo = null
        // The phone writes the number of the widget and its size into the answer.
        val answer =
            PendingIntent.getBroadcast(
                ctx,
                0,
                Intent(ctx, TakenReceiver::class.java),
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        // Should nothing come of it, the app has advice.
        runCatching {
            ctx.getSystemService(AppWidgetManager::class.java)
                .requestPinAppWidget(ComponentName(ctx, k.widget), look, answer)
        }
    }

    /** What the app says over the list of the widgets: for ten minutes, how the last wish went. */
    fun news(ctx: Context): Int {
        val now = SystemClock.elapsedRealtime()
        val w = wish?.takeIf { now - it.at < 600000 } ?: return R.string.own
        // Not every home screen gives an answer.
        val new = Widgets.newest(ctx)
        if (taken.second < w.at && new > w.newest) taken = new to now
        val (id, came) = taken
        val (gone, at) = Widgets.left
        return when {
            came < w.at -> R.string.missed
            // A large one gets a page of its own, behind all others.
            id in Widgets.all(ctx) -> R.string.added
            // Sooner than a hand can take it away: the home screen threw it out.
            id == gone && at - came < 6000 -> R.string.lost
            else -> R.string.own
        }
    }

    /**
     * Not every home screen takes a widget from an app. Some say so, others show no question at
     * all, or do not keep the widget. Then the person places it by hand.
     */
    fun guide(a: Activity, k: Look) {
        AlertDialog.Builder(a)
            .setTitle(a.getString(k.title))
            .setMessage(a.getString(R.string.byhand))
            .setPositiveButton(a.getString(R.string.screen)) { _, _ -> a.startActivity(home) }
            .setNegativeButton(a.getString(R.string.later), null)
            .show()
    }
}

/** Gives the home screen a moment to come to the front, asks, and is gone. */
class AskService : Service() {
    private val hand = Handler(Looper.getMainLooper())

    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        // The phone wants a notice from each such service. It would show it after ten seconds.
        val name = getString(R.string.widgets)
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(
                NotificationChannel("ask", name, NotificationManager.IMPORTANCE_LOW)
            )
        startForeground(
            1,
            Notification.Builder(this, "ask")
                .setSmallIcon(R.drawable.icon_one)
                .setContentTitle(name)
                .build(),
        )
        hand.removeCallbacksAndMessages(null)
        hand.postDelayed(
            {
                Ask.request(this)
                stopSelf()
            },
            1200,
        )
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        hand.removeCallbacksAndMessages(null)
    }
}

/** The home screen took the widget. */
class TakenReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val id = i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        if (id == 0) return
        Ask.taken = id to SystemClock.elapsedRealtime()
        val hold = goAsync()
        thread {
            try {
                i.extras?.let { Widgets.sized(ctx, id, it) }
            } finally {
                hold?.finish()
            }
        }
    }
}
