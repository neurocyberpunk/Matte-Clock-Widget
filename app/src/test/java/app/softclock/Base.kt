package app.softclock

import android.content.Context
import android.content.res.Configuration
import android.graphics.*
import android.view.*
import android.widget.*
import java.io.File
import java.util.*
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.robolectric.*

/**
 * Draws the real widgets with the weather of a day (weather.json, from Open-Meteo) and with made-up
 * prices (price.json and others, see samples.py).
 */
abstract class Base {
    protected val ctx: Context
        get() = RuntimeEnvironment.getApplication()

    protected fun res(n: String) = javaClass.classLoader!!.getResource(n)!!.readText()

    protected lateinit var w: JSONObject
    protected lateinit var hours: List<Double>
    protected var now = 0L
    protected val out = File("build/look").apply { mkdirs() }
    protected val sizes =
        mapOf(
            "large" to (400 to 430),
            "wide" to (400 to 210),
            "high" to (400 to 540),
            "small" to (190 to 210),
            "tall" to (190 to 430),
            "flat" to (400 to 110),
            "least" to (180 to 110),
            "square" to (180 to 180),
        )

    /** With SHOW_LANG=en the pictures speak English, for the page of the project. */
    protected val english = System.getenv("SHOW_LANG") == "en"
    protected val home = if (english) "Sydney" else "Нью-Йорк"

    @Before
    fun set() {
        if (english) {
            RuntimeEnvironment.setQualifiers("+en-rUS")
            android.provider.Settings.System.putString(
                ctx.contentResolver,
                android.provider.Settings.System.TIME_12_24,
                "24",
            )
        }
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        w = JSONObject(res("weather.json"))
        now = w.getJSONObject("current").getLong("time") * 1000 + 11 * 60000
        hours =
            JSONArray(res("price.json"))
                .let { a -> List(a.length()) { a.getJSONArray(it).getDouble(4) } }
                .takeLast(25)
        Store(ctx).apply {
            weather = Weather.of(w, now, home)
            coin = Coin(hours, now)
            fahrenheit = true
            pale = false
            clear = 0
        }
    }

    /** The older prices of bitcoin for a week, a month and a year. */
    protected fun history() {
        val t = Token.of(ctx, "BTC")
        for ((k, f) in
            listOf(Span.WEEK to "price", Span.MONTH to "price-6", Span.YEAR to "price-24")) Store(
                ctx
            )
            .keep(
                t,
                k,
                Feed.past(
                    Feed.read(JSONArray(res("$f.json")), k.candle)!!.filter {
                        it.end <= now / 1000 + k.candle * 3600
                    },
                    k,
                    now,
                ),
            )
    }

    /** The app in another language. */
    protected fun speak(tag: String): Context =
        ctx.createConfigurationContext(
            Configuration(ctx.resources.configuration).apply {
                setLocale(Locale.forLanguageTag(tag))
            }
        )

    protected fun face(
        k: Look,
        wd: Int,
        h: Int,
        at: Long = now,
        shown: JSONObject = JSONObject(),
        c: Context = ctx,
    ) = k.face(c, Store(c), wd.toFloat(), h.toFloat(), at, shown)

    protected fun show(
        name: String?,
        k: Look,
        wd: Int,
        h: Int,
        at: Long = now,
        c: Context = ctx,
    ): View {
        val v = face(k, wd, h, at, c = c).whole().apply(c, FrameLayout(c))
        v.jumpDrawablesToCurrentState()
        hands(v, at)
        draw(v, wd, h, name)
        return v
    }

    protected fun picture(v: View, wd: Int, h: Int): Bitmap {
        val u = ctx.resources.displayMetrics.density
        val x = (wd * u).toInt()
        val y = (h * u).toInt()
        size(v, x, y)
        return Bitmap.createBitmap(x, y, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }
    }

    /**
     * The hands of a clock stand still in the test library: set them to the time of the picture.
     */
    protected fun hands(v: View, at: Long, sec: Float = 9f) {
        if (v is AnalogClock) {
            val c = Calendar.getInstance().apply { timeInMillis = at }
            val m = c[Calendar.MINUTE] + sec / 60
            for ((n, x) in
                mapOf(
                    "mSeconds" to sec,
                    "mMinutes" to m,
                    "mHour" to c[Calendar.HOUR_OF_DAY] % 12 + m / 60,
                )) AnalogClock::class
                .java
                .getDeclaredField(n)
                .apply { isAccessible = true }
                .setFloat(v, x)
            v.invalidate()
        }
        if (v is ViewGroup) for (i in 0 until v.childCount) hands(v.getChildAt(i), at, sec)
    }

    protected fun size(v: View, x: Int, y: Int) {
        v.measure(
            View.MeasureSpec.makeMeasureSpec(x, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(y, View.MeasureSpec.EXACTLY),
        )
        v.layout(0, 0, x, y)
    }

    protected fun save(b: Bitmap, name: String) =
        File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    protected fun draw(v: View, wd: Int, h: Int, name: String?) {
        val b = picture(v, wd, h)
        if (name != null) save(b, name)
        whole(v, name ?: "")
    }

    /**
     * The two look the same: the stroke of a thin digit that flowed into its place may differ by
     * the width of a hair from the one that was drawn there.
     */
    protected fun same(name: String, a: Bitmap, b: Bitmap) {
        if (a.sameAs(b)) return
        val k = 6
        val w = a.width
        val h = a.height
        fun dots(x: Bitmap) = IntArray(w * h).also { x.getPixels(it, 0, w, 0, 0, w, h) }
        val p = dots(a)
        val q = dots(b)
        var most = 0 // The mean of each square of k x k dots.
        for (y in 0 until h / k) for (x in 0 until w / k) for (s in listOf(0, 8, 16)) {
            var d = 0
            for (j in 0 until k) for (i in 0 until k) {
                val n = (y * k + j) * w + x * k + i
                d += (p[n] shr s and 255) - (q[n] shr s and 255)
            }
            most = maxOf(most, Math.abs(d) / (k * k))
        }
        println("$name differs by $most")
        if (most > 24) {
            save(a, name)
            save(b, "$name-want")
            fail("$name differs by $most")
        }
    }

    /** No text that is seen may be cut. */
    protected fun whole(v: View, at: String) {
        if (v.visibility != View.VISIBLE || v.alpha == 0f) return
        if (v is TextView && v.maxLines > 1) {
            val l = v.layout
            if (l != null && l.lineCount > 0) {
                assertEquals("$at cut: ${v.text}", 0, l.getEllipsisCount(l.lineCount - 1))
                assertTrue("$at low: ${v.text}", l.height <= v.height + 1)
            }
        } else if (v is TextView && v.text.isNotEmpty()) {
            val need = v.paint.measureText(v.text.toString())
            val cut = v.layout?.let { it.lineCount > 0 && it.getEllipsisCount(0) > 0 } ?: false
            assertFalse("$at cut: ${v.text} $need of ${v.width}", cut || need > v.width + 1)
            assertTrue(
                "$at low: ${v.text}",
                v.paint.run { descent() - ascent() } <= v.height * 1.25f,
            )
        }
        if (v is ViewGroup) for (i in 0 until v.childCount) whole(v.getChildAt(i), at)
    }

    /** Texts that are cut, or too small to read. The name of a place may end in dots. */
    protected val bad = mutableListOf<String>()

    protected fun check(v: View, at: String, scale: Float = 1f) {
        if (v.visibility != View.VISIBLE || v.alpha == 0f) return
        if (v is TextView && v.text.isNotEmpty()) {
            val dp = v.textSize * scale / ctx.resources.displayMetrics.density
            if (dp < 8.4f) bad += "$at small: ${v.text} $dp"
            if (v.id !in Ids.LINES.getValue(R.id.place) && v.id !in Ids.LINES.getValue(R.id.name)) {
                val cut = v.layout.lineCount > 0 && v.layout.getEllipsisCount(0) > 0
                if (cut || v.paint.measureText(v.text.toString()) > v.width + 1)
                    bad += "$at cut: ${v.text}"
            }
            if (v.paint.run { descent() - ascent() } > v.height * 1.25f) bad += "$at low: ${v.text}"
        }
        if (v is ViewGroup)
            for (i in 0 until v.childCount) check(v.getChildAt(i), at, scale * v.scaleX)
    }
}
