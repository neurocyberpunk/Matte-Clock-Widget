package app.softclock

import android.appwidget.AppWidgetManager
import android.content.*
import android.graphics.Rect
import android.view.*
import android.widget.*
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*

/** A touch on the clock, the weather and the price opens the three apps that the person chose. */
@RunWith(RobolectricTestRunner::class)
class TapTest : Phone() {
    private fun made(k: Look, z: Pair<Int, Int>, s: Store = Store(ctx, 7)) =
        k.face(ctx, s, z.first.toFloat(), z.second.toFloat(), now, JSONObject())
            .whole()
            .apply(ctx, FrameLayout(ctx)) as ViewGroup

    /**
     * In every design and size each part leads to its own app, wherever it is touched; the places
     * are big enough and none hides another.
     */
    @Test
    fun places() {
        history()
        val s = Store(ctx, 7)
        val shib = Token.of(ctx, "SHIB")
        s.keep(shib, Coin(hours.map { it / hours.last() * 0.00000794 }, now))
        val own = Zone.entries.associateWith { app("com.${it.name.lowercase()}", it.name) }
        for ((z, c) in own) s.tap(z, c.flattenToString())
        val clock =
            listOf(
                R.id.time,
                R.id.hh,
                R.id.mm,
                R.id.drum,
                R.id.leaf,
                R.id.h1,
                R.id.h2,
                R.id.m1,
                R.id.m2,
                R.id.date,
            )
        val sky =
            listOf(R.id.temp, R.id.place, R.id.words, R.id.sky, R.id.week, R.id.hours, R.id.arc1)
        val price =
            listOf(R.id.price, R.id.cells, R.id.coin, R.id.spark, R.id.range, R.id.arc2, R.id.unit)
        for (k in Look.entries) for ((n, z) in sizes) for (t in listOf(null, shib)) for (r in
            listOf(Span.DAY, Span.YEAR)) {
            s.own = t
            s.ownReach = r
            val v = made(k, z)
            picture(v, z.first, z.second)
            val at = "$k $n ${t?.code} $r"
            fun bare(x: View) =
                Rect(0, 0, x.width, x.height).also { v.offsetDescendantRectToMyCoords(x, it) }
            // A number lies where its digits are, each in a cell that is drawn larger or smaller
            // around its middle.
            fun box(x: View): Rect {
                val cells =
                    mapOf(
                        R.id.time to Ids.TIME,
                        R.id.temp to Ids.TEMP,
                        R.id.price to Ids.PRICE,
                        R.id.move to Ids.MOVE,
                    )[x.id] ?: return bare(x)
                return cells
                    .mapNotNull { v.findViewById<ViewGroup>(it[0]) }
                    .filter { c ->
                        c.visibility == View.VISIBLE &&
                            (0 until c.childCount).any {
                                (c.getChildAt(it) as TextView).text.isNotEmpty()
                            }
                    }
                    .map { c ->
                        bare(c).also {
                            it.inset(
                                (c.width * (1 - c.scaleX) / 2).toInt(),
                                (c.height * (1 - Math.abs(c.scaleY)) / 2).toInt(),
                            )
                        }
                    }
                    .fold(Rect()) { a, b -> a.apply { union(b) } }
            }
            // The uppermost part under a point; the rest of the plate belongs to the clock.
            val parts =
                Zone.entries
                    .flatMap { o -> o.ids.map { v.findViewById<View>(it) to o } }
                    .filter { it.first.visibility == View.VISIBLE }
                    .sortedByDescending { v.indexOfChild(it.first) }
            fun hit(x: Int, y: Int) =
                parts.firstOrNull { box(it.first).contains(x, y) }?.second ?: Zone.CLOCK
            for ((p, o) in parts) {
                val b = box(p)
                val least = if (p.id == o.ids[0]) 41 else 30
                assertTrue(
                    "$at $o $b",
                    b.left >= 0 && b.top >= 0 && b.right <= v.width && b.bottom <= v.height,
                )
                assertTrue(
                    "$at $o ${b.width() / 3} x ${b.height() / 3}",
                    b.height() >= least * 3 && b.width() >= 41 * 3,
                )
            }
            assertEquals(at, Zone.entries.toSet(), parts.map { it.second }.toSet())
            for ((ids, o) in
                listOf(clock to Zone.CLOCK, sky to Zone.SKY, price to Zone.PRICE)) for (id in ids) {
                val x = v.findViewById<View>(id) ?: continue
                if (
                    generateSequence(x) { it.parent as? View }
                        .any { it.visibility != View.VISIBLE } || x.width < 6
                )
                    continue
                if (
                    k == Look.GAUGES && id == R.id.date ||
                        x is TextView && x.text.isEmpty() ||
                        box(x).isEmpty ||
                        x is ImageView && x.drawable == null
                )
                    continue // The first lies on the clock itself, the others are empty.
                val b = box(x)
                val inset =
                    if (id == R.id.week) 42
                    else 12 // The picture of the week is wider than its cards, for their shadows.
                if (b.width() <= 2 * inset || b.height() <= 2 * inset) continue
                // The clouds of the horizon fly behind the time and the price.
                val spots =
                    if (k == Look.HORIZON && id == R.id.sky) emptyList()
                    else
                        listOf(
                            b.centerX() to b.centerY(),
                            b.left + inset to b.centerY(),
                            b.right - inset to b.centerY(),
                        )
                for ((a, c) in spots) assertEquals(
                    "$at: ${ctx.resources.getResourceEntryName(id)} at ${a / 3}, ${c / 3}",
                    o,
                    hit(a, c),
                )
            }
            // The touch arrives at the chosen app, as from its icon.
            for ((p, o) in parts) {
                assertTrue(p.performClick())
                val i = started()!!
                assertEquals("$at $o", own[o], i.component)
                assertEquals(Intent.ACTION_MAIN, i.action)
                assertTrue(i.hasCategory(Intent.CATEGORY_LAUNCHER))
                assertTrue(i.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
            }
            assertTrue(v.findViewById<View>(android.R.id.background).performClick())
            assertEquals(at, own[Zone.CLOCK], started()!!.component)
        }
        // The same picture in the app has nothing to touch.
        for (k in Look.entries) {
            val v = made(k, sizes["wide"]!!, Store(ctx))
            for (o in Zone.entries) for (id in o.ids) assertEquals(
                View.GONE,
                v.findViewById<View>(id).visibility,
            )
            assertFalse(v.findViewById<View>(android.R.id.background).hasOnClickListeners())
        }
    }

    /** What a touch on the part opens now. */
    private fun touch(z: Zone, k: Look = Look.DIAL): Intent {
        val v = made(k, sizes["wide"]!!)
        assertTrue(v.findViewById<View>(z.ids[0]).performClick())
        return started()!!
    }

    /**
     * Until something is chosen the touch asks. An app that is gone asks again; one that changed
     * its icon still opens.
     */
    @Test
    fun ways() {
        val s = Store(ctx, 7)
        for (z in Zone.entries) {
            val i = touch(z)
            assertEquals(TapActivity::class.java.name, i.component!!.className)
            assertEquals(z.name, i.getStringExtra("zone"))
            assertEquals(7, i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0))
        }
        s.tap(Zone.CLOCK, Taps.SELF)
        assertEquals(MainActivity::class.java.name, touch(Zone.CLOCK).component!!.className)
        s.tap(Zone.PRICE, Taps.COIN)
        touch(Zone.PRICE).let {
            assertEquals(CoinActivity::class.java.name, it.component!!.className)
            assertEquals(7, it.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0))
        }
        val a = app("com.binance.dev", "Binance")
        s.tap(Zone.PRICE, a.flattenToString())
        assertEquals(a, touch(Zone.PRICE).component)
        assertEquals("Binance", Apps.of(ctx, s.tap(Zone.PRICE))!!.name)
        // Its first screen has another name now.
        s.tap(Zone.PRICE, ComponentName("com.binance.dev", "com.binance.dev.Old").flattenToString())
        assertEquals(a, touch(Zone.PRICE).component)
        assertEquals("Binance", Apps.of(ctx, s.tap(Zone.PRICE))!!.name)
        gone("com.binance.dev")
        assertEquals(TapActivity::class.java.name, touch(Zone.PRICE).component!!.className)
        assertNull(Apps.of(ctx, s.tap(Zone.PRICE)))
        // The weather that asks for the place leads to where that is allowed, whatever is chosen.
        val w = app("com.sky", "Sky")
        s.tap(Zone.SKY, w.flattenToString())
        assertEquals(w, touch(Zone.SKY).component)
        s.place = null
        s.weather = null
        assertEquals(MainActivity::class.java.name, touch(Zone.SKY).component!!.className)
        // A new choice reaches a widget that stands with the next numbers.
        s.weather = Weather.of(this.w, now, "Нью-Йорк")
        s.place = Place(40.71, -74.01, "Нью-Йорк", now, "ru")
        val shown = JSONObject()
        val v = Look.PAGES.face(ctx, s, 400f, 210f, now, shown).whole().apply(ctx, FrameLayout(ctx))
        val b = app("com.other", "Other")
        s.tap(Zone.SKY, b.flattenToString())
        Look.PAGES.face(ctx, s, 400f, 210f, now, shown).news().reapply(ctx, v)
        v.findViewById<View>(R.id.tap_sky).performClick()
        assertEquals(b, started()!!.component)
    }

    /**
     * The list: this app, those that suit the part, a line, all others by their letters; the
     * search; the tick.
     */
    @Test
    fun sheet() {
        phone()
        val s = Store(ctx, 7).apply { own = Token.of(ctx, "ETH") }
        val rest = listOf("Chrome", "Coin Master", "Google Play", "Spotify", "Telegram", "WhatsApp")
        fun open(z: Zone, now: String? = null, pick: (String) -> Unit = {}) =
            AppSheet(ctx, s.apply { tap(z, now) }, z, pick).also {
                it.show()
                rest()
                val v = it.window!!.decorView
                size(v, 1344, 2991)
                rest()
                draw(v, 448, 997, "apps-${z.name.lowercase()}")
            }
        val a = open(Zone.CLOCK)
        assertEquals(listOf("Матовые часы", "Часы", "Календарь", "—"), names(a).take(4))
        assertEquals(
            names(a).drop(4),
            names(a)
                .drop(4)
                .sortedWith(java.text.Collator.getInstance(java.util.Locale.forLanguageTag("ru"))),
        )
        assertEquals(11, names(a).drop(4).size)
        a.dismiss()
        val b =
            open(Zone.SKY, "com.google.android.apps.weather/com.google.android.apps.weather.Main")
        assertEquals(
            listOf("Настройки виджета", "Матовые часы", "Погода", "Яндекс Погода", "—"),
            names(b).take(5),
        )
        fun tick(i: Int) = b.list.getChildAt(i).createAccessibilityNodeInfo().isChecked
        assertTrue(tick(2))
        assertFalse(tick(3))
        b.dismiss()
        var got = ""
        val c = open(Zone.PRICE) { got = it }
        assertEquals(
            listOf("Настройки виджета", "Матовые часы", "Binance", "Coinbase", "TradingView", "—"),
            names(c).take(6),
        )
        assertEquals(rest, names(c).drop(6).filter { it in rest })
        // The line between the parts is nothing to choose.
        assertFalse(c.list.adapter.isEnabled(5))
        assertTrue(c.list.adapter.isEnabled(4))
        c.field.setText("погод")
        assertEquals(listOf("Погода", "Яндекс Погода"), names(c))
        c.field.setText("телеграм")
        assertEquals(listOf("Telegram"), names(c))
        c.field.setText("ъъъ")
        assertEquals(0, c.list.adapter.count)
        c.field.setText("bina")
        assertEquals(listOf("Binance"), names(c))
        c.list.performItemClick(View(ctx), 0, 0)
        assertEquals("com.binance.dev/com.binance.dev.Main", got)
        assertFalse(c.isShowing)
    }

    /**
     * The first touch on a part of a widget: the choice is kept, the app opens at once, and from
     * then on without asking.
     */
    @Test
    fun first() {
        phone()
        val m = Shadows.shadowOf(AppWidgetManager.getInstance(ctx))
        val id = m.createWidget(ClockWidget::class.java, R.layout.widget)
        val s = Store(ctx, id)
        s.weather = Weather.of(w, System.currentTimeMillis(), "Нью-Йорк")
        s.coin = Coin(hours, System.currentTimeMillis())
        Widgets.drawAll(ctx)
        fun click(z: Zone): Intent {
            assertTrue(m.getViewFor(id).findViewById<View>(z.ids[0]).performClick())
            return started()!!
        }
        fun ask(i: Intent, row: Int): TapActivity {
            val a =
                Robolectric.buildActivity(TapActivity::class.java, i)
                    .create()
                    .start()
                    .resume()
                    .get()
            rest()
            a.sheet!!.list.performItemClick(View(ctx), row, 0)
            rest()
            return a
        }
        val i = click(Zone.PRICE)
        assertEquals(TapActivity::class.java.name, i.component!!.className)
        val a = ask(i, 2)
        assertTrue(a.isFinishing)
        assertEquals("com.binance.dev/com.binance.dev.Main", s.tap(Zone.PRICE))
        assertEquals("com.binance.dev", started()!!.component!!.packageName)
        assertNull(s.tap(Zone.CLOCK))
        Widgets.drawAll(ctx) // The test library knows only whole updates.
        assertEquals("com.binance.dev", click(Zone.PRICE).component!!.packageName)
        val j = click(Zone.CLOCK)
        assertEquals("CLOCK", j.getStringExtra("zone"))
        ask(j, 1)
        assertEquals("com.google.android.deskclock", started()!!.component!!.packageName)
        Widgets.drawAll(ctx)
        assertEquals("com.google.android.deskclock", click(Zone.CLOCK).component!!.packageName)
        // The coin and the chart of the widget, as a touch on the price did before.
        ask(TapActivity.of(ctx, Zone.PRICE, id), 0)
        assertEquals(Taps.COIN, s.tap(Zone.PRICE))
        assertEquals(CoinActivity::class.java.name, started()!!.component!!.className)
        // Nonsense closes at once.
        assertTrue(
            Robolectric.buildActivity(TapActivity::class.java, Intent()).create().get().isFinishing
        )
    }
}
