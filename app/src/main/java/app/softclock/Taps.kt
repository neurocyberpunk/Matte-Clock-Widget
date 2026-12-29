package app.softclock

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.TextView
import java.text.Collator
import java.util.concurrent.Executors
import kotlin.concurrent.thread

/** The parts of a widget that open an app. Each stands in one place of the widget or in two. */
enum class Zone(val title: Int, val ids: List<Int>) {
    CLOCK(R.string.clock, listOf(R.id.tap_clock)),
    SKY(R.string.weather, listOf(R.id.tap_sky, R.id.tap_sky2)),
    PRICE(R.string.price, listOf(R.id.tap_price, R.id.tap_price2)),
}

/**
 * What a touch on them opens. The person chooses an app for each; as long as none is chosen, the
 * touch asks for it.
 */
object Taps {
    /** Not another app, but this one, or the settings of the widget. */
    const val SELF = "self"
    const val COIN = "coin"

    /** Into the chosen app, as with a touch on its icon; null if none is chosen or it is gone. */
    fun way(ctx: Context, s: Store, z: Zone): Intent? =
        when (val t = s.tap(z)) {
            null -> null
            SELF -> home(ctx)
            COIN -> CoinActivity.of(ctx, s.widget)
            else -> app(ctx, t)
        }

    /** The picture for these: the coin of the price, or the sign of a place for the weather. */
    fun mark(ctx: Context, s: Store, z: Zone, size: Int): Bitmap =
        if (z == Zone.PRICE) s.token.picture(ctx, size, size * 0.6f, s.mood.ink)
        else
            Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
                Soft.sign(
                    Canvas(it),
                    ctx.getDrawable(R.drawable.pin)!!.mutate(),
                    "",
                    size / 2f,
                    size / 2f,
                    size * 0.6f,
                    s.mood.ink,
                )
            }

    fun home(ctx: Context) =
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun app(ctx: Context, key: String): Intent? {
        val part = ComponentName.unflattenFromString(key) ?: return null
        val pm = ctx.packageManager
        // Some apps change their icon and with it the name of their first screen: then the phone
        // knows the new one.
        return if (runCatching { pm.getActivityInfo(part, 0).exported }.getOrDefault(false))
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(part)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                )
        else pm.getLaunchIntentForPackage(part.packageName)
    }

    fun go(ctx: Context, to: Intent): PendingIntent =
        PendingIntent.getActivity(
            ctx,
            0,
            to,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}

/** An app of the phone by its key: the name of its first screen. */
class App(val key: String, val name: String, val more: String = name) {
    val pack
        get() = key.substringBefore('/')
}

object Apps {
    /** Every app with an icon of its own, except this one, in the order of the letters. */
    fun all(ctx: Context): List<App> {
        val pm = ctx.packageManager
        val order = Collator.getInstance(ctx.tongue)
        return pm.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                0,
            )
            .map { it.activityInfo }
            .filter { it.packageName != ctx.packageName }
            .map {
                App(
                    ComponentName(it.packageName, it.name).flattenToString(),
                    it.loadLabel(pm).toString().trim(),
                )
            }
            .distinctBy { it.key }
            .sortedWith { a, b -> order.compare(a.name, b.name) }
    }

    /** The words by which the apps for a part are known. */
    private val words =
        mapOf(
            Zone.CLOCK to Regex("clock|alarm|calendar"),
            Zone.SKY to Regex("weather|meteo|forecast|pogoda|windy|rainviewer"),
            Zone.PRICE to
                Regex(
                    "bitcoin|crypto|coin(?!master)|binance|bybit|kraken|okinc|okx|kubi|bitget|bitkeep|gateio|mexc|huobi|bingx|bitfinex|bitstamp|whitebit|com\\.gemini\\.|tradingview|metamask|trustapp|org\\.toshi|co\\.mona\\.|app\\.phantom|exodus|ledger\\.live|blockchain|ton_keeper|tonkeeper|tonhub|getdelta|blockfolio|electrum|bitpay"
                ),
        )

    /** Those that suit the part, the surest first. */
    fun fitting(ctx: Context, z: Zone, all: List<App>): List<App> {
        fun by(i: Intent) =
            ctx.packageManager.queryIntentActivities(i, 0).map { it.activityInfo.packageName }
        fun kind(k: String) = by(Intent(Intent.ACTION_MAIN).addCategory(k))
        val sure =
            when (z) {
                Zone.CLOCK ->
                    by(Intent(AlarmClock.ACTION_SHOW_ALARMS)) + kind(Intent.CATEGORY_APP_CALENDAR)
                Zone.SKY -> kind(Intent.CATEGORY_APP_WEATHER)
                Zone.PRICE -> emptyList()
            }
        val name = ctx.getString(z.title).lowercase().takeIf { z != Zone.PRICE }
        return (sure.flatMap { p -> all.filter { it.pack == p } } +
                all.filter {
                    words[z]!!.containsMatchIn(it.pack.lowercase()) ||
                        name != null && it.name.lowercase().contains(name)
                })
            .distinct()
            .take(8)
    }

    /** What stands for a key; null if that app is gone. */
    fun of(ctx: Context, key: String?): App? =
        when (key) {
            null -> null
            Taps.SELF -> App(key, ctx.getString(R.string.app))
            Taps.COIN -> App(key, ctx.getString(R.string.pair))
            else -> {
                val pm = ctx.packageManager
                val part = ComponentName.unflattenFromString(key)
                runCatching {
                        val i =
                            runCatching { pm.getActivityInfo(part!!, 0) }
                                .getOrElse {
                                    pm.getActivityInfo(
                                        pm.getLaunchIntentForPackage(part!!.packageName)!!
                                            .component!!,
                                        0,
                                    )
                                }
                        App(
                            ComponentName(i.packageName, i.name).flattenToString(),
                            i.loadLabel(pm).toString().trim(),
                        )
                    }
                    .getOrNull()
            }
        }

    /** The icon in the shape that the phone gives to all icons. */
    fun icon(ctx: Context, a: App, size: Int): Bitmap? =
        runCatching {
                val d =
                    if (a.key == Taps.SELF) ctx.getDrawable(R.drawable.icon)!!
                    else
                        ctx.packageManager.getActivityIcon(
                            ComponentName.unflattenFromString(a.key)!!
                        )
                Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
                    d.setBounds(0, 0, size, size)
                    d.draw(Canvas(it))
                }
            }
            .getOrNull()
}

/** A disc with the icon of an app; without an app, a plus that asks for one. */
class AppDisc(ctx: Context, private var mood: Mood) : View(ctx) {
    private val u = resources.displayMetrics.density
    private var icon: Bitmap? = null
    private var plus = false
    private val p = Soft.paint()
    /** The size of the icon in it. */
    val inside = (44 * u).toInt()

    fun show(m: Mood, b: Bitmap?, none: Boolean) {
        mood = m
        icon = b
        plus = none
        invalidate()
    }

    override fun onMeasure(w: Int, h: Int) {
        val s = (68 * u).toInt()
        setMeasuredDimension(s, s)
    }

    override fun onDraw(c: Canvas) {
        val x = width / 2f
        val r = 24 * u
        val b = icon
        if (plus) {
            Soft.sunken(c, RectF(x - r, x - r, x + r, x + r), r, 2.2f * u, mood)
            val q = Soft.line(mood.mark, 2.6f * u)
            c.drawLine(x - 7 * u, x, x + 7 * u, x, q)
            c.drawLine(x, x - 7 * u, x, x + 7 * u, q)
        } else {
            Soft.raised(c, RectF(x - r, x - r, x + r, x + r), r, 2.4f * u, mood)
            if (b != null) c.drawBitmap(b, x - b.width / 2f, x - b.height / 2f, p)
        }
    }
}

/** A part of the widgets, and the app that a touch on it opens. */
class TapCard(ctx: Context, val zone: Zone, m: Mood) : SoftBox(ctx, false, 26f, m) {
    private val u = resources.displayMetrics.density
    private val disc = AppDisc(ctx, m)
    private val part = words(13f, Soft.face, 1)
    private val name = words(14f, Soft.bold, 3)
    val inside
        get() = disc.inside

    private var icon: Bitmap? = null
    private var none = true

    private fun words(sp: Float, face: Typeface, lines: Int) =
        TextView(context).apply {
            textSize = sp
            typeface = face
            includeFontPadding = false
            maxLines = lines
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            textAlignment = TEXT_ALIGNMENT_CENTER
        }

    init {
        val side = (8 * u).toInt()
        addView(
            LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(side, side * 2, side, side * 2)
                addView(part, MATCH_PARENT, WRAP_CONTENT)
                addView(disc)
                addView(name, MATCH_PARENT, WRAP_CONTENT)
            },
            MATCH_PARENT,
            WRAP_CONTENT,
        )
        part.text = ctx.getString(zone.title)
        isClickable = true
        isFocusable = true
    }

    fun show(a: App?, b: Bitmap?) {
        icon = b
        none = a == null
        name.text = a?.name ?: context.getString(R.string.choose)
        contentDescription = "${part.text}: ${name.text}"
        dress(mood)
    }

    override fun dress(m: Mood) {
        super.dress(m)
        part.setTextColor(m.soft)
        name.setTextColor(if (none) m.mark else m.ink)
        disc.show(m, icon, none)
    }
}

/** One line of the list of apps. */
class AppRow(ctx: Context, m: Mood, disc: Bitmap) : ListRow(ctx, m, disc) {
    var app: App? = null
    private var icon: Bitmap? = null
    private val p = Soft.paint()

    fun show(a: App, b: Bitmap?, chosen: Boolean) {
        app = a
        icon = b
        show(a.name, a.more, if (chosen) TICK else NONE)
    }

    fun put(b: Bitmap?) {
        icon = b
        invalidate()
    }

    override fun sign(c: Canvas, x: Float, y: Float) {
        icon?.let { c.drawBitmap(it, x - it.width / 2f, y - it.height / 2f, p) }
    }
}

/**
 * The apps of the phone: which one shall a touch on that part of the widgets open? This app comes
 * first, then those that suit the part, then all others. The price and the weather can also open
 * the settings of their widget.
 */
class AppSheet(
    ctx: Context,
    private val s: Store,
    private val z: Zone,
    private val pick: (String) -> Unit,
) : ListSheet<App?>(ctx, s.mood, ctx.getString(z.title), ctx.getString(R.string.touch)) {
    private val now = s.tap(z)
    private val self =
        listOfNotNull(
            if (z != Zone.CLOCK) App(Taps.COIN, ctx.getString(R.string.pair)) else null,
            App(Taps.SELF, ctx.getString(R.string.app)),
        )
    private var all = emptyList<App>()
    private var fit = emptyList<App>()
    private val icons = HashMap<String, Bitmap?>()
    private val asked = HashSet<String>()
    private val pool = Executors.newFixedThreadPool(2)
    private val hand = Handler(Looper.getMainLooper())
    private val disc = ListRow.disc(m, u)
    private val size = (38 * u).toInt()
    private val latin by lazy {
        android.icu.text.Transliterator.getInstance("Any-Latin; Latin-ASCII; Lower")
    }

    init {
        renew()
        thread {
            val a = Apps.all(ctx)
            val f = Apps.fitting(ctx, z, a)
            hand.post {
                all = a
                fit = f
                renew { it?.key == now && now != null }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        pool.shutdownNow()
    }

    override fun rows(q: String): List<App?> {
        if (q.isBlank())
            return self +
                fit +
                (if (all.isEmpty()) emptyList() else listOf(null)) +
                (all - fit.toSet())
        val a = q.trim().lowercase()
        val b = latin.transliterate(a)
        return (self + all).filter {
            it.name.lowercase().contains(a) || latin.transliterate(it.name).contains(b)
        }
    }

    override fun row(t: App?, old: View?): View {
        if (t == null) return Rule(context, m)
        val r = old as? AppRow ?: AppRow(context, m, disc)
        r.show(t, icons[t.key], t.key == now)
        if (t.key == Taps.COIN) r.put(icons.getOrPut(t.key) { Taps.mark(context, s, z, size) })
        else if (t.key !in icons && !pool.isShutdown && asked.add(t.key))
            pool.execute {
                val b = Apps.icon(context, t, size)
                hand.post {
                    icons[t.key] = b
                    for (i in 0 until list.childCount) (list.getChildAt(i) as? AppRow)
                        ?.takeIf { it.app?.key == t.key }
                        ?.put(b)
                }
            }
        return r
    }

    override fun real(t: App?) = t != null

    override fun take(t: App?) = pick(t!!.key)
}

/** Asks for the app when a part of a widget is touched for the first time, and then opens it. */
class TapActivity : Activity() {
    var sheet: AppSheet? = null
        private set

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val z =
            Zone.entries.firstOrNull { it.name == intent.getStringExtra("zone") } ?: return finish()
        val s = Store(this, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0))
        val app = applicationContext
        sheet =
            AppSheet(this, s, z) { key ->
                    // In case the phone ends the app before all widgets know.
                    s.tap(z, key)
                    FeedJob.now(app, true)
                    thread { Widgets.fresh(app) }
                    Taps.way(this, s, z)?.let { runCatching { startActivity(it) } }
                }
                .apply {
                    setOnDismissListener { if (!isChangingConfigurations) finish() }
                    show()
                }
    }

    override fun onDestroy() {
        super.onDestroy()
        sheet?.dismiss()
    }

    companion object {
        fun of(ctx: Context, z: Zone, widget: Int): Intent =
            Intent(ctx, TapActivity::class.java)
                .setIdentifier("$widget/$z")
                .putExtra("zone", z.name)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
