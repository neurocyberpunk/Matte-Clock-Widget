package app.softclock

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobParameters
import android.appwidget.AppWidgetManager
import android.content.*
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.os.*
import android.view.*
import android.widget.*
import java.util.Collections
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.*

/** A home screen from which widgets also go again. It notes which ones were drawn as a whole. */
@Implements(AppWidgetManager::class)
class Wall : ShadowAppWidgetManager() {
    private fun main(go: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) go()
        else Handler(Looper.getMainLooper()).post { go() }
    }

    @Implementation
    public override fun getAppWidgetIds(k: ComponentName): IntArray =
        super.getAppWidgetIds(k).filter { it !in gone && it <= last }.toIntArray()

    @Implementation
    public override fun updateAppWidget(id: Int, v: RemoteViews) {
        whole += id
        main { super.updateAppWidget(id, v) }
    }

    @Implementation
    fun partiallyUpdateAppWidget(id: Int, v: RemoteViews) {
        main { getViewFor(id)?.let { v.reapply(it.context, it) } }
    }

    @Implementation
    public override fun requestPinAppWidget(
        k: ComponentName,
        b: Bundle?,
        p: PendingIntent?,
    ): Boolean {
        asked++
        check(!far) { "Calling application must have a foreground activity" }
        return mute || super.requestPinAppWidget(k, b, p)
    }

    companion object {
        /** It says that it will ask the person, and does nothing. */
        @Volatile var mute = false

        /** The app is not in front any more. */
        @Volatile var far = false
        @Volatile var asked = 0
        val gone: MutableSet<Int> = Collections.synchronizedSet(mutableSetOf())

        /** Later ones are not there yet. */
        @Volatile var last = Int.MAX_VALUE
        val whole: MutableSet<Int> = Collections.synchronizedSet(mutableSetOf())
    }
}

/** The list of the widgets on the home screen follows them while the app is open. */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [Wall::class])
class ScreenListTest : Phone() {
    private val m
        get() = Shadows.shadowOf(AppWidgetManager.getInstance(ctx))

    @Before
    fun clean() {
        Wall.gone.clear()
        Wall.mute = false
        Wall.far = false
        Wall.asked = 0
        Wall.last = Int.MAX_VALUE
        Wall.whole.clear()
        // Here every test counts from 1 again.
        Widgets.left = 0 to 0L
        Ask.taken = 0 to 0L
        Ask.wish = null
        fresh()
    }

    private fun tree(v: View): List<View> =
        listOf(v) +
            if (v is ViewGroup) (0 until v.childCount).flatMap { tree(v.getChildAt(it)) }
            else emptyList()

    private inline fun <reified T : View> every(v: View): List<T> = tree(v).filterIsInstance<T>()

    private fun word(v: View, t: String) = every<TextView>(v).first { it.text.toString() == t }

    private fun plain(v: View) = "${v.contentDescription}".filterNot { it in "\u2068\u2069" }

    private fun rows(v: View) = every<CoinRow>(v).map { plain(it).substringBefore(',') }

    private fun tell(action: String, id: Int) {
        ClockWidget()
            .onReceive(ctx, Intent(action).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        // It waits for a drawing that is under way. The clock of the test stands still meanwhile.
        if (action == AppWidgetManager.ACTION_APPWIDGET_DELETED)
            for (i in 0..400) if (Widgets.left.first == id) break else Thread.sleep(25)
        rest(12)
    }

    /**
     * The phone counts a widget for some seconds after the person removed it, and the app may be
     * opened in this time. (In 1.3.2 its settings then stayed in the list.)
     */
    @Test
    fun follows() {
        val one = m.createWidget(ClockWidget::class.java, R.layout.widget)
        Store(ctx, one).own = Token.of(ctx, "SOL")
        val a = open()
        val v = a.get().window.decorView
        size(v, 1344, 6900)
        assertEquals(listOf("Циферблат"), rows(v))
        // It goes, and nobody tells the app.
        Wall.gone += one
        rest(50)
        assertEquals(emptyList<String>(), rows(v))
        // Another one comes.
        val two = m.createWidget(PagesWidget::class.java, R.layout.widget)
        rest(50)
        assertEquals(listOf("Страницы"), rows(v))
        // The phone tells it: then it shows at once, and the settings are forgotten.
        Store(ctx, two).own = Token.of(ctx, "ETH")
        Wall.gone += two
        tell(AppWidgetManager.ACTION_APPWIDGET_DELETED, two)
        assertEquals(emptyList<String>(), rows(v))
        assertNull(Store(ctx, two).own)
        // Out of sight the app does not look any more.
        a.pause().stop()
        assertNull(Widgets.watcher)
        m.createWidget(GaugesWidget::class.java, R.layout.widget)
        rest(50)
        assertEquals(emptyList<String>(), rows(v))
        a.restart().resume()
        rest(10)
        assertEquals(listOf("Приборы"), rows(v))
    }

    /** The phone still counts a widget that is nowhere: the person removes its settings. */
    @Test
    fun remove() {
        val one = m.createWidget(ClockWidget::class.java, R.layout.widget)
        m.createWidget(HorizonWidget::class.java, R.layout.widget)
        Store(ctx, one).own = Token.of(ctx, "SOL")
        val a = open()
        val v = a.get().window.decorView
        size(v, 1344, 6900)
        assertEquals(listOf("Циферблат", "Горизонт"), rows(v))
        every<CoinRow>(v)[0].performClick()
        rest(6)
        val d = ShadowDialog.getLatestDialog() as CoinSheet
        sheet(d, "coins-remove")
        word(d.window!!.decorView, "Убрать").performClick()
        rest(4)
        val ask = ShadowAlertDialog.getLatestAlertDialog()
        assertTrue(d.isShowing)
        ask.getButton(DialogInterface.BUTTON_NEGATIVE).performClick()
        rest(4)
        assertEquals(listOf("Циферблат", "Горизонт"), rows(v))
        word(d.window!!.decorView, "Убрать").performClick()
        rest(4)
        ShadowAlertDialog.getLatestAlertDialog()
            .getButton(DialogInterface.BUTTON_POSITIVE)
            .performClick()
        rest(10)
        assertFalse(d.isShowing)
        assertEquals(listOf("Горизонт"), rows(v))
        assertNull(Store(ctx, one).own)
        a.pause().stop().restart().resume()
        rest(50)
        assertEquals(listOf("Горизонт"), rows(v))
        // The home screen gives it a size: so it is there after all.
        tell(AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED, one)
        rest(10)
        assertEquals(listOf("Циферблат", "Горизонт"), rows(v))
    }

    /** From the home screen the settings of a widget open without that word. */
    @Test
    fun inPlace() {
        val one = m.createWidget(ClockWidget::class.java, R.layout.widget)
        val a = Robolectric.buildActivity(CoinActivity::class.java, CoinActivity.of(ctx, one))
        a.create().start().resume()
        rest(6)
        assertFalse("Убрать" in texts(a.get().sheet!!.window!!.decorView))
        a.pause().stop().destroy()
    }

    private fun home(a: ActivityController<MainActivity>) =
        assertTrue(
            Intent.CATEGORY_HOME in Shadows.shadowOf(a.get()).nextStartedActivity.categories
        )

    /**
     * The person presses the button. The app goes to the home screen, and a moment later a service
     * has that one ask.
     */
    private fun ask(a: ActivityController<MainActivity>, k: String) {
        val before = Wall.asked
        find(a.get().window.decorView, "Добавить: $k")!!.performClick()
        rest(2)
        home(a)
        val i = Shadows.shadowOf(a.get()).nextStartedService
        assertEquals(AskService::class.java.name, i.component!!.className)
        a.pause().stop()
        val s = Robolectric.buildService(AskService::class.java, i).create().startCommand(0, 1)
        assertNotNull(Shadows.shadowOf(s.get()).lastForegroundNotification)
        rest(17)
        assertEquals("not before the home screen is there", before, Wall.asked)
        rest(6)
        assertEquals(before + 1, Wall.asked)
        assertTrue(Shadows.shadowOf(s.get()).isStoppedBySelf)
        s.destroy()
        rest(10)
    }

    /** A widget added in the app stands in the list at once, with a word where to look for it. */
    @Test
    fun added() {
        m.createWidget(PagesWidget::class.java, R.layout.widget)
        val a = open()
        val v = a.get().window.decorView
        size(v, 1344, 6900)
        fun line(t: Int) = ctx.getString(t) in texts(v)
        assertTrue(line(R.string.own))
        // One that the person placed by hand needs no such word.
        m.createWidget(HorizonWidget::class.java, R.layout.widget)
        rest(50)
        assertEquals(listOf("Страницы", "Горизонт"), rows(v))
        assertTrue(line(R.string.own))
        m.setRequestPinAppWidgetSupported(true)
        // Nor does every home screen tell that it took one.
        for (tells in listOf(true, false)) {
            ask(a, "Циферблат")
            if (!tells) Ask.taken = 0 to 0L
            a.restart().resume()
            rest(10)
            assertEquals(listOf("Циферблат", "Страницы", "Горизонт"), rows(v))
            assertTrue(line(R.string.added))
            assertFalse(line(R.string.own))
            if (tells) shot(a.get(), "app-added", 2300)
            // A touch on the word tells how to place it by hand.
            word(v, ctx.getString(R.string.added)).performClick()
            rest(4)
            guide()!!.dismiss()
            // The word goes with the widget.
            Wall.gone += Widgets.all(ctx).filterValues { it == Look.DIAL }.keys
            rest(50)
            assertEquals(listOf("Страницы", "Горизонт"), rows(v))
            assertTrue(line(R.string.own))
        }
    }

    /** Some home screens take no widget from an app, and not all say so. */
    @Test
    fun asks() {
        val a = open()
        val v = a.get().window.decorView
        size(v, 1344, 6900)
        // It cannot: the app says at once what to do, and offers to go there.
        m.setRequestPinAppWidgetSupported(false)
        find(v, "Добавить: Приборы")!!.performClick()
        rest(4)
        guide()!!.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        rest(4)
        home(a)
        assertEquals(0, Wall.asked)
        m.setRequestPinAppWidgetSupported(true)
        // Two quick touches ask once.
        repeat(2) { find(v, "Добавить: Приборы")!!.performClick() }
        rest(20)
        assertNotNull(Shadows.shadowOf(a.get()).nextStartedService)
        assertNull(Shadows.shadowOf(a.get()).nextStartedService)
        home(a)
        // Nothing comes of it, or the phone does not let the app ask: then there is advice.
        for (no in listOf(false, true)) {
            Wall.mute = !no
            Wall.far = no
            ask(a, "Приборы")
            a.restart().resume()
            rest(10)
            assertEquals(emptyMap<Int, Look>(), Widgets.all(ctx))
            assertTrue(seen(v, R.string.placed))
            assertTrue(seen(v, R.string.missed))
            word(v, ctx.getString(R.string.missed)).performClick()
            rest(4)
            guide()!!.cancel()
        }
        size(v, 1344, 6900)
        shot(a.get(), "app-missed", 2300)
        // For a while.
        a.pause()
        ShadowSystemClock.advanceBy(java.time.Duration.ofMinutes(10))
        a.resume()
        rest(4)
        assertFalse(seen(v, R.string.placed))
    }

    private fun seen(v: View, t: Int) =
        every<TextView>(v)
            .firstOrNull { it.text.toString() == ctx.getString(t) }
            ?.let { w ->
                generateSequence(w as View) { it.parent as? View }
                    .takeWhile { it !== v }
                    .all { it.visibility == View.VISIBLE }
            } ?: false

    /**
     * A home screen that is just starting takes a new widget for one that was left over, and throws
     * it away. The app says so, and the next one stays.
     */
    @Test
    fun lost() {
        val a = open()
        val v = a.get().window.decorView
        size(v, 1344, 6900)
        fun away() {
            val id = Widgets.all(ctx).keys.max()
            Wall.gone += id
            tell(AppWidgetManager.ACTION_APPWIDGET_DELETED, id)
        }
        m.setRequestPinAppWidgetSupported(true)
        assertFalse(seen(v, R.string.placed))
        ask(a, "Циферблат")
        away()
        a.restart().resume()
        rest(10)
        assertEquals(emptyList<String>(), rows(v))
        assertTrue(seen(v, R.string.placed))
        assertTrue(seen(v, R.string.lost))
        size(v, 1344, 6900)
        shot(a.get(), "app-lost", 2300)
        ask(a, "Циферблат")
        a.restart().resume()
        rest(10)
        assertEquals(listOf("Циферблат"), rows(v))
        assertTrue(seen(v, R.string.added))
        // Later the person removes it.
        ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(20))
        away()
        assertEquals(emptyList<String>(), rows(v))
        assertFalse(seen(v, R.string.placed))
    }

    /** Some home screens tell the size of a new widget only as they take it. */
    @Test
    fun sizes() {
        val id = m.createWidget(ClockWidget::class.java, R.layout.widget)
        fun size(): Pair<Int, Int> {
            Widgets.draw(ctx, id)
            return Store(ctx).shown(id).run { getInt("w") to getInt("h") }
        }
        fun told(w: Int, h: Int) =
            Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h)
            }
        assertEquals(360 to 360, size())
        Wall.whole.clear()
        val i = Intent().putExtras(told(370, 388)).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        TakenReceiver().onReceive(ctx, i)
        rest(20)
        assertEquals("drawn anew at once", setOf(id), Wall.whole.toSet())
        assertEquals(370 to 388, size())
        // And later in the usual way.
        AppWidgetManager.getInstance(ctx).updateAppWidgetOptions(id, told(300, 200))
        assertEquals(300 to 200, size())
        Widgets.gone(ctx, id)
        assertNull(Store(ctx).size(id))
    }

    /** The person changes to another home screen. */
    private fun use(pack: String) {
        val pm = Shadows.shadowOf(ctx.packageManager)
        val way = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        for (p in listOf("home.one", "home.two")) pm.removeResolveInfosForIntent(way, p)
        val app = ApplicationInfo().apply { packageName = pack }
        pm.installPackage(
            PackageInfo().apply {
                packageName = pack
                applicationInfo = app
            }
        )
        pm.addResolveInfoForIntent(
            way,
            ResolveInfo().apply {
                activityInfo =
                    ActivityInfo().apply {
                        packageName = pack
                        name = "$pack.Home"
                        applicationInfo = app
                    }
            },
        )
    }

    /** The phone counts the widgets of all home screens; the list shows those of the one in use. */
    @Test
    fun homes() {
        fun place(k: Look): Int {
            val id = m.createWidget(k.widget, R.layout.widget)
            Widgets.draw(ctx, id)
            return id
        }
        // One that an older version of the app knew: it stays in the list.
        place(Look.HORIZON)
        assertNull(Store(ctx).home(1))
        use("home.one")
        assertEquals("home.one", Widgets.home(ctx))
        val one = place(Look.DIAL)
        assertEquals("home.one", Store(ctx).home(one))
        val a = open()
        val v = a.get().window.decorView
        size(v, 1344, 6900)
        assertEquals(listOf("Циферблат", "Горизонт"), rows(v))
        // The person changes to another home screen, which starts empty.
        use("home.two")
        rest(50)
        assertEquals(listOf("Горизонт"), rows(v))
        place(Look.PAGES)
        rest(50)
        assertEquals(listOf("Страницы", "Горизонт"), rows(v))
        // And back again: there the first one still is.
        use("home.one")
        rest(50)
        assertEquals(listOf("Циферблат", "Горизонт"), rows(v))
        // Drawing it anew does not move it.
        use("home.two")
        Widgets.drawAll(ctx)
        assertEquals("home.one", Store(ctx).home(one))
        tell(AppWidgetManager.ACTION_APPWIDGET_DELETED, one)
        assertNull(Store(ctx).home(one))
    }

    /** How to place a widget by hand, if the app just says so. */
    private fun guide() =
        ShadowAlertDialog.getLatestAlertDialog()?.takeIf {
            it.isShowing &&
                "${Shadows.shadowOf(it).message}" == ctx.getString(R.string.byhand)
        }

    /**
     * A new version of the app draws every widget on the home screen anew: when the phone tells
     * that it is there, and, should it not, with the next minute, the next numbers or as soon as
     * the app is opened.
     */
    @Test
    fun update() {
        val all = Look.entries.map { m.createWidget(it.widget, R.layout.widget) }
        fun look(id: Int) = Store(ctx, id).shown(id).optString("look")
        for (i in 0..99) if (all.all { look(it) != "" }) break else rest(4)
        rest(40)

        /** From here on they are as an older version left them, and nothing else happens. */
        fun old() {
            for (id in all) {
                val s = Store(ctx, id)
                s.shown(id, s.shown(id).put("look", look(id).substringBeforeLast('|') + "|6"))
            }
            Wall.whole.clear()
            rest(12)
            assertEquals(emptySet<Int>(), Wall.whole.toSet())
        }
        fun renewed(how: String) {
            assertEquals(how, all.toSet(), Wall.whole.toSet())
            for (id in all) assertEquals(how, Face.looks(Store(ctx, id)), look(id))
        }
        old()
        ClockWidget().onReceive(ctx, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
        rest(40)
        renewed("told")
        // Without a new version only what changed is sent.
        Wall.whole.clear()
        Widgets.tick(ctx)
        Widgets.fresh(ctx)
        assertEquals(emptySet<Int>(), Wall.whole.toSet())
        old()
        Widgets.tick(ctx)
        renewed("minute")
        old()
        Widgets.fresh(ctx)
        renewed("numbers")
        old()
        open()
        rest(40)
        renewed("opened")
    }

    /** Should the phone have lost the next minute, the job orders it again. */
    @Test
    fun job() {
        val id = m.createWidget(ClockWidget::class.java, R.layout.widget)
        // The new widget is drawn, and orders its minute itself.
        for (i in 0..99) if (Store(ctx, id).shown(id).has("look")) break else rest(4)
        rest(20)
        val alarms = Shadows.shadowOf(ctx.getSystemService(AlarmManager::class.java))
        fun next() = alarms.scheduledAlarms.map { it.triggerAtMs - System.currentTimeMillis() }
        assertEquals(1, next().size)
        while (alarms.nextScheduledAlarm != null) Unit // It takes the alarm away.
        rest(20)
        assertEquals(emptyList<Long>(), next())
        Robolectric.buildService(FeedJob::class.java)
            .create()
            .get()
            .onStartJob(org.robolectric.shadow.api.Shadow.newInstanceOf(JobParameters::class.java))
        rest(20)
        assertEquals(1, next().size)
        assertTrue("${next()}", next().single() in -2000..60000)
    }
}
