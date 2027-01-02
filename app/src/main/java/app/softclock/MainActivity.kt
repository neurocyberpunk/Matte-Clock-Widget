package app.softclock

import android.Manifest.permission.*
import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.*
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.AnimatedVectorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.net.Uri
import android.os.*
import android.view.*
import android.view.ViewGroup.LayoutParams.*
import android.widget.*
import java.util.concurrent.Executors
import kotlin.concurrent.thread
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var store: Store
    private lateinit var say: Say
    private lateinit var page: LinearLayout
    private lateinit var root: FrameLayout
    private lateinit var scroll: ScrollView
    private lateinit var place: TextView
    private lateinit var temp: TextView
    private lateinit var words: TextView
    private lateinit var coin: TextView
    private lateinit var price: TextView
    private lateinit var from: TextView
    private lateinit var which: TextView
    private lateinit var icon: ImageView
    private lateinit var spark: SparkView
    private lateinit var here: SoftBox
    private lateinit var spot: SoftBox
    private lateinit var follow: SoftBox
    private lateinit var coins: LinearLayout
    private lateinit var placed: LinearLayout
    private lateinit var rows: LinearLayout
    private lateinit var tip: TextView
    private val cards = mutableListOf<TapCard>()
    private val discs = mutableListOf<CoinDisc>()
    private val previews = mutableListOf<Preview>()
    private var states: Map<Look, JSONObject> = emptyMap()
    private val dress = mutableListOf<(Mood) -> Unit>()
    private val u by lazy { resources.displayMetrics.density }
    private val hand = Handler(Looper.getMainLooper())
    private var icons = -1
    private val painter = Executors.newSingleThreadExecutor()
    @Volatile private var latest = 0

    private fun dp(v: Number) = (v.toFloat() * u).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.setDecorFitsSystemWindows(false)
        window.attributes =
            window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        store = Store(this)
        store.fahrenheit =
            store.fahrenheit // The unit that suits the phone stays if the language changes.
        build()
        redraw(false)
    }

    private companion object {
        val SOURCES =
            listOf(
                Triple(R.string.weather, "Open-Meteo.com", "https://open-meteo.com/"),
                Triple(R.string.city, "GeoNames", "https://www.geonames.org/"),
                Triple(R.string.crypto, "Kraken", "https://www.kraken.com/"),
            )
    }

    /** Another language: the same screen in other words. */
    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        val y = scroll.scrollY
        val old = photo()
        build()
        scroll.post { scroll.scrollTo(0, y) }
        melt(old)
        redraw(true)
        load()
    }

    private fun build() {
        dress.clear()
        previews.clear()
        cards.clear()
        icons = -1
        say = Say(this)
        val mood = store.mood
        root = FrameLayout(this).apply { layoutDirection = resources.configuration.layoutDirection }
        page =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                clipChildren = false
                clipToPadding = false
            }
        scroll =
            ScrollView(this).apply {
                isFillViewport = true
                isVerticalScrollBarEnabled = false
                clipToPadding = false
                addView(page)
            }
        root.addView(scroll)
        // Under the signs of the phone at the top the page fades out.
        val veil = View(this)
        root.addView(veil, FrameLayout.LayoutParams(MATCH_PARENT, 0, Gravity.TOP))
        dress += { m ->
            veil.background =
                GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(m.base, m.base.alpha(0xE0), m.base.alpha(0)),
                )
        }
        root.setOnApplyWindowInsetsListener { _, i ->
            val s = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            page.setPadding(dp(12), s.top + dp(4), dp(12), s.bottom + dp(12))
            veil.layoutParams = veil.layoutParams.apply { height = s.top + dp(4) }
            i
        }

        // The head: unit, language, dark or light.
        val head =
            row(Gravity.CENTER_VERTICAL).apply {
                clipChildren = false
                layoutDirection = View.LAYOUT_DIRECTION_LTR
            }
        head.addView(
            SoftSwitch(this, "°C", "°F", mood, store.fahrenheit) {
                    store.fahrenheit = it
                    numbers(false)
                    refresh()
                }
                .also { v -> dress += v::dress }
        )
        val code =
            text(15, true).apply {
                text = say.code
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                compoundDrawablePadding = dp(7)
                setCompoundDrawablesRelativeWithIntrinsicBounds(
                    getDrawable(R.drawable.globe)!!.mutate().apply {
                        setBounds(0, 0, dp(20), dp(20))
                    },
                    null,
                    null,
                    null,
                )
            }
        dress += { m ->
            code.setTextColor(m.ink)
            code.compoundDrawableTintList = ColorStateList.valueOf(m.mark)
        }
        val tongue =
            box(false, 22f) { b ->
                    b.addView(row(Gravity.CENTER).apply { addView(code) }, MATCH_PARENT, dp(44))
                    act(b) { languages() }
                }
                .apply { contentDescription = say[R.string.language] }
        head.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        head.addView(tongue, LinearLayout.LayoutParams(dp(112), WRAP_CONTENT))
        head.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        head.addView(
            SoftSwitch(this, "☾\uFE0E", "☀\uFE0E", mood, store.pale) {
                    store.pale = it
                    recolour()
                }
                .also { v ->
                    v.contentDescription = say[R.string.mode]
                    dress += v::dress
                }
        )
        page.addView(head, MATCH_PARENT, WRAP_CONTENT)
        page.addView(
            DialView(this, mood).also { v -> dress += v::dress },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                topMargin = dp(2)
                bottomMargin = dp(8)
            },
        )
        here = button(say[R.string.here]) { Here.ask(this) }
        page.addView(here)

        // The weather, with the place it is from, and the price. A touch on the first one chooses
        // that place.
        place =
            text(15, true).apply {
                gravity = Gravity.CENTER_VERTICAL
                compoundDrawablePadding = dp(7)
                setPaddingRelative(dp(13), 0, dp(12), 0)
            }
        spot =
            box(false, 20f) { b ->
                    b.addView(place, WRAP_CONTENT, dp(40))
                    act(b) { cities() }
                }
                .apply {
                    layoutParams =
                        LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                            marginStart = -dp(12)
                            topMargin = -dp(8)
                            bottomMargin = -dp(5)
                        }
                }
        temp = text(34, true).apply { textDirection = View.TEXT_DIRECTION_LTR }
        words = text(14, false)
        icon = ImageView(this)
        page.addView(
            box(true, 30f) {
                it.addView(
                    row(Gravity.CENTER_VERTICAL).apply {
                        setPaddingRelative(dp(22), dp(12), dp(18), dp(12))
                        addView(
                            col(spot, temp, words).apply { clipChildren = false },
                            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f),
                        )
                        clipChildren = false
                        clipToPadding = false
                        addView(icon, dp(72), dp(72))
                    }
                )
                it.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                it.setOnClickListener { spot.performClick() }
            }
        )
        coin = text(14, true).apply { textDirection = View.TEXT_DIRECTION_LTR }
        price = text(28, true).apply { textDirection = View.TEXT_DIRECTION_LTR }
        spark = SparkView(this)
        page.addView(
            box(true, 30f) {
                it.addView(
                    row(Gravity.CENTER_VERTICAL).apply {
                        setPaddingRelative(dp(22), dp(12), dp(12), dp(12))
                        addView(col(coin, price), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                        addView(spark, LinearLayout.LayoutParams(0, dp(66), 1f))
                    }
                )
            }
        )
        page.addView(
            SoftChoice(this, Span.entries.map { say.span(it) }, mood, store.reach.ordinal) {
                    reach(Span.entries[it])
                }
                .also { v -> dress += v::dress },
            MATCH_PARENT,
            WRAP_CONTENT,
        )

        // The coin whose price that is.
        which = text(13, false).apply { textDirection = View.TEXT_DIRECTION_LTR }
        title(R.string.crypto, which)
        coins = col().apply { clipChildren = false }
        page.addView(coins, MATCH_PARENT, WRAP_CONTENT)
        coinGrid()
        dress += { m -> discs.forEach { it.dress(m, it.token?.code == store.main.code) } }

        // Ten themes, each as a dial in its own colours.
        from = text(13, false).apply { textDirection = View.TEXT_DIRECTION_LTR }
        title(R.string.theme, from)
        for (five in Theme.all.chunked(5)) page.addView(
            row(Gravity.CENTER).apply {
                clipChildren = false
                for (t in five) addView(
                    Swatch(this@MainActivity, t, mood, t === store.theme).also { v ->
                        dress += { m -> v.dress(m, t === store.theme) }
                        v.setOnClickListener {
                            if (t !== store.theme) {
                                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                store.theme = t
                                recolour()
                            }
                        }
                    },
                    LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f),
                )
            },
            MATCH_PARENT,
            WRAP_CONTENT,
        )

        // The four designs, alive.
        title(R.string.widgets)
        val part = (resources.configuration.screenWidthDp - 92).coerceIn(200, 380) / 400f
        page.addView(
            Reel(this).apply {
                val list = row(Gravity.TOP).apply { clipChildren = false }
                for (k in Look.entries) list.addView(card(k, part))
                addView(list)
                step = (dp(400 * part) + dp(24))
            },
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                leftMargin = -dp(12)
                rightMargin = -dp(12)
            },
        )
        (page.getChildAt(page.childCount - 1) as Reel).setPadding(dp(12), 0, dp(12), 0)

        // Those on the home screen, each with its coin and its chart.
        placed = col()
        page.addView(placed, MATCH_PARENT, WRAP_CONTENT)
        title(R.string.placed, to = placed)
        rows = col().apply { setPadding(0, dp(5), 0, dp(5)) }
        tip =
            text(13, false).apply {
                maxLines = 6
                setLineSpacing(0f, 1.2f)
                setPadding(dp(24), dp(2), dp(24), dp(2))
            }
        dress += {
            list()
            tapped()
        }
        placed.addView(tip, MATCH_PARENT, WRAP_CONTENT)
        placed.addView(box(true, 30f) { it.addView(rows, MATCH_PARENT, WRAP_CONTENT) })

        // What a touch on their three parts opens.
        title(R.string.touch)
        page.addView(
            row(Gravity.TOP).apply {
                clipChildren = false
                for (z in Zone.entries) addView(
                    TapCard(this@MainActivity, z, mood).also { v ->
                        cards += v
                        dress += v::dress
                        v.setOnClickListener {
                            AppSheet(this@MainActivity, store, z) { k ->
                                    store.tap(z, k)
                                    tapped()
                                    refresh()
                                }
                                .show()
                        }
                    },
                    LinearLayout.LayoutParams(0, MATCH_PARENT, 1f),
                )
            },
            MATCH_PARENT,
            WRAP_CONTENT,
        )

        val see = text(14, false).apply { text = say[R.string.clear] }
        dress += { m -> see.setTextColor(m.soft) }
        val bar =
            SeekBar(this).apply {
                max = 70
                progress = store.clear
                contentDescription = see.text
                dress += { m ->
                    thumbTintList = ColorStateList.valueOf(m.glow)
                    progressTintList = thumbTintList
                    progressBackgroundTintList = ColorStateList.valueOf(m.soft)
                }
                setOnSeekBarChangeListener(
                    object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(s: SeekBar, p: Int, f: Boolean) {}

                        override fun onStartTrackingTouch(s: SeekBar) {}

                        override fun onStopTrackingTouch(s: SeekBar) {
                            store.clear = s.progress
                            redraw(true, false)
                        }
                    }
                )
            }
        page.addView(
            col(see, bar).apply { setPadding(dp(24), dp(14), dp(24), dp(6)) },
            MATCH_PARENT,
            WRAP_CONTENT,
        )
        bar.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(44))
        page.addView(
            SoftToggle(this, say[R.string.live], mood, store.alive) {
                    store.alive = it
                    redraw(true)
                }
                .also { v -> dress += v::dress },
            MATCH_PARENT,
            WRAP_CONTENT,
        )
        follow = button(say[R.string.follow]) { always() }
        page.addView(follow)
        // Who gives the numbers. Their licences ask for these names; a touch leads to their pages.
        page.addView(
            box(true, 30f) { b ->
                val list = col().apply { setPadding(0, dp(6), 0, dp(6)) }
                b.addView(list, MATCH_PARENT, WRAP_CONTENT)
                for ((word, name, link) in SOURCES) list.addView(
                    row(Gravity.CENTER_VERTICAL).apply {
                        val a = text(14, false).apply { text = say[word] }
                        val z =
                            text(14, true).apply {
                                text = name
                                textDirection = View.TEXT_DIRECTION_LTR
                            }
                        dress += { m ->
                            a.setTextColor(m.soft)
                            z.setTextColor(m.ink)
                        }
                        setPadding(dp(22), 0, dp(22), 0)
                        addView(a, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                        addView(z)
                        contentDescription = "${say[word]}: $name"
                        act(this) {
                            runCatching {
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
                            }
                        }
                    },
                    MATCH_PARENT,
                    dp(44),
                )
            }
        )

        dress += { m ->
            for (v in listOf(place, temp, price)) v.setTextColor(m.ink)
            for (v in listOf(words, from, which)) v.setTextColor(m.soft)
            from.text = store.theme.from
            root.setBackgroundColor(m.base)
            icons = -1
            window.insetsController?.setSystemBarsAppearance(if (m.pale) 24 else 0, 24)
            numbers(false)
        }
        setContentView(root)
        dress.forEach { it(mood) }
    }

    private fun text(sp: Int, bold: Boolean) =
        TextView(this).apply {
            textSize = sp.toFloat()
            typeface = if (bold) Soft.bold else Soft.face
            fontFeatureSettings = "tnum"
            includeFontPadding = false
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setPadding(0, dp(2), 0, dp(2))
        }

    private fun row(g: Int) = LinearLayout(this).apply { gravity = g }

    private fun col(vararg v: View) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            v.forEach { addView(it) }
        }

    private fun box(sunk: Boolean, round: Float, fill: (SoftBox) -> Unit) =
        SoftBox(this, sunk, round, store.mood).apply {
            fill(this)
            dress += ::dress
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        }

    private fun act(b: View, go: () -> Unit) {
        b.isClickable = true
        b.isFocusable = true
        b.setOnClickListener { go() }
    }

    private fun button(words: String, go: () -> Unit) =
        box(false, 28f) { b ->
            val t =
                text(16, true).apply {
                    text = words
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                    maxLines = 2
                    setPadding(dp(16), 0, dp(16), 0)
                }
            dress += { m -> t.setTextColor(m.ink) }
            b.addView(t, MATCH_PARENT, dp(56))
            act(b, go)
        }

    private fun title(id: Int, side: TextView? = null, to: LinearLayout = page) {
        val t =
            text(18, true).apply {
                text = say[id]
                isAccessibilityHeading = true
            }
        dress += { m -> t.setTextColor(m.ink) }
        to.addView(
            row(Gravity.CENTER_VERTICAL).apply {
                setPadding(dp(24), dp(14), dp(24), dp(2))
                addView(t)
                if (side != null)
                    addView(
                        side.apply { textAlignment = View.TEXT_ALIGNMENT_VIEW_END },
                        LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                            marginStart = dp(16)
                        },
                    )
            },
            MATCH_PARENT,
            WRAP_CONTENT,
        )
    }

    private fun card(k: Look, part: Float) =
        col(
                box(false, 30f) { it.addView(Preview(this, k, part).also { p -> previews += p }) }
                    .apply { layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT) },
                row(Gravity.CENTER_VERTICAL).apply {
                    clipChildren = false
                    setPaddingRelative(dp(24), 0, dp(4), 0)
                    val name = text(16, true).apply { text = say[k.title] }
                    dress += { m -> name.setTextColor(m.ink) }
                    addView(name, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                    addView(
                        box(false, 22f) { b ->
                                val t =
                                    text(15, true).apply {
                                        text = "＋ ${say[R.string.add]}".replace('＋', '+')
                                        setPadding(dp(20), 0, dp(20), 0)
                                        gravity = Gravity.CENTER
                                        textAlignment = View.TEXT_ALIGNMENT_CENTER
                                    }
                                dress += { m -> t.setTextColor(m.mark) }
                                b.addView(t, WRAP_CONTENT, dp(44))
                                act(b) { pin(k) }
                            }
                            .apply {
                                layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
                                contentDescription = "${say[R.string.add]}: ${say[k.title]}"
                            }
                    )
                },
            )
            .apply { clipChildren = false }

    // ---- Motion ----
    private fun photo(): Bitmap? =
        if (root.width == 0) null
        else
            Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also {
                root.draw(Canvas(it))
            }

    /** The old picture melts into the new one. */
    private fun melt(old: Bitmap?) {
        if (old == null) return
        val sheet = ImageView(this).apply { setImageBitmap(old) }
        root.addView(sheet, MATCH_PARENT, MATCH_PARENT)
        val on = root
        sheet
            .animate()
            .alpha(0f)
            .setDuration(650)
            .setInterpolator(Ease)
            .withEndAction { on.removeView(sheet) }
            .start()
    }

    private fun recolour() {
        val old = photo()
        dress.forEach { it(store.mood) }
        melt(old)
        redraw(true)
    }

    /** The old value folds away upward, the new one rises from below. */
    private fun turn(v: TextView, to: String) {
        if (v.text.toString() == to) return
        if (v.text.isEmpty()) {
            v.text = to
            return
        }
        v.animate()
            .alpha(0f)
            .translationY(-v.height * 0.35f)
            .scaleY(0.4f)
            .setDuration(170)
            .setInterpolator(Ease)
            .withEndAction {
                v.text = to
                v.translationY = v.height * 0.35f
                v.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .scaleY(1f)
                    .setDuration(380)
                    .setInterpolator(Ease)
                    .start()
            }
            .start()
    }

    private fun numbers(play: Boolean) {
        val now = System.currentTimeMillis()
        val m = store.mood
        val w = store.weather
        val t = store.main
        val c = store.coin
        val move = c?.move
        fun sign(id: Int, size: Int, color: Int) =
            getDrawable(id)!!.mutate().apply {
                setBounds(0, 0, dp(size), dp(size))
                setTint(color)
            }
        val town = store.spot.city
        place.setCompoundDrawablesRelative(
            sign(if (town == null) R.drawable.here else R.drawable.pin, 17, m.mark),
            null,
            sign(R.drawable.more, 15, m.soft),
            null,
        )
        turn(
            place,
            if (w == null && town == null) say[R.string.mine]
            else store.where.ifEmpty { say[R.string.near] },
        )
        spot.contentDescription =
            "${say[R.string.city]}: ${if (town == null) say[R.string.mine] else town.name}"
        turn(
            temp,
            w?.let { say.temp(it.temp(now), store.fahrenheit) + if (store.fahrenheit) "F" else "C" }
                ?: "…",
        )
        turn(
            words,
            w?.let {
                listOfNotNull(say.words(it.code(now)), say.age(it.at, now)).joinToString(" · ")
            }
                ?: say[
                    if (town == null && !Feed.may(this)) R.string.need
                    else if (Feed.cut) R.string.offline else R.string.loading],
        )
        if (w != null) {
            val k = Sky.page(w.code(now), w.light(now))
            if (k != icons) {
                icons = k
                val l = Sky.layers(this, k, m)
                icon.setImageDrawable(LayerDrawable(l.toTypedArray()))
                l.forEach { (it as AnimatedVectorDrawable).start() }
                icon.scaleX = 0.7f
                icon.scaleY = 0.7f
                icon.alpha = 0f
                icon
                    .animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(600)
                    .setInterpolator(Ease)
                    .start()
            }
        } else if (icons >= 0) {
            icons = -1
            icon.animate().alpha(0f).setDuration(250).start()
        }
        val tone =
            if (c == null || move == null || say.age(c.at, now) != null) m.soft
            else if (move < 0) m.down else m.up
        coin.setTextColor(tone)
        turn(
            coin,
            c?.let { "${t.code} ${say.age(it.at, now) ?: move?.let(say::move).orEmpty()}".trim() }
                ?: if (t.code == "BTC") say[R.string.bitcoin] else t.name,
        )
        turn(price, c?.let { say.price(it.price) } ?: "…")
        spark.show(c?.line.orEmpty(), tone, play)
        // Where the phone is matters only as long as something shows the weather there.
        val asks = Spot.HERE in Widgets.spots(this)
        here.visibility = if (asks && !Feed.may(this)) View.VISIBLE else View.GONE
        follow.visibility =
            if (asks && Feed.may(this) && !Feed.mayAlways(this)) View.VISIBLE else View.GONE
    }

    // ---- The city ----
    private fun cities() {
        CitySheet.of(this, 0) {
                if (!isDestroyed) {
                    numbers(false)
                    list()
                    flip(true)
                }
            }
            .show()
    }

    // ---- The coin ----
    /** The best known coins, the chosen one among them, and the way to all others. */
    private fun coinGrid() {
        coins.removeAllViews()
        discs.clear()
        val now = store.main
        val top =
            Token.all(this).take(9).let { l ->
                if (l.any { it.code == now.code }) l else l.dropLast(1) + now
            }
        for (t in top) discs +=
            CoinDisc(this, t, t.code, store.mood, t.code == now.code).apply {
                contentDescription = t.name
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    choose(t)
                }
            }
        discs +=
            CoinDisc(this, null, say[R.string.all], store.mood, false).apply {
                setOnClickListener {
                    CoinSheet(this@MainActivity, store.mood, store.main, null) { choose(it!!) }
                        .show()
                }
            }
        for (five in discs.chunked(5)) coins.addView(
            row(Gravity.CENTER).apply {
                clipChildren = false
                for (d in five) addView(d, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            },
            MATCH_PARENT,
            WRAP_CONTENT,
        )
        which.text = now.name
    }

    private fun choose(t: Token) {
        if (t.code == store.main.code) return
        store.main = t
        which.text = t.name
        if (discs.any { it.token?.code == t.code })
            discs.forEach { it.dress(store.mood, it.token?.code == t.code) }
        else coinGrid()
        tapped()
        ask()
    }

    /** How far back the chart goes. */
    private fun reach(k: Span) {
        store.reach = k
        ask()
    }

    /**
     * Shows at once what is known, then what is new. A line that stood there already does not draw
     * itself again.
     */
    private fun ask() {
        list()
        numbers(true)
        val had = (store.coin?.line?.size ?: 0) > 1
        refresh()
        thread {
            Feed.coins(this)
            hand.post { if (!isDestroyed) numbers(!had) }
            refresh()
            Feed.ahead(this)
        }
    }

    // ---- The widgets on the home screen ----
    private var listed: Map<Int, Look>? = null

    /**
     * While the app is open a widget may come or go: the home screen removes one only some seconds
     * after the person did, when it can no longer be undone.
     */
    private val count =
        object : Runnable {
            override fun run() {
                hand.removeCallbacks(this)
                if (!open || isDestroyed) return
                if (Widgets.listed(this@MainActivity) != listed) list()
                hand.postDelayed(this, 1500)
            }
        }
    private val look: () -> Unit = { hand.post(count) }
    private var open = false

    override fun onStart() {
        super.onStart()
        open = true
        Widgets.watcher = look
        hand.postDelayed(count, 1500)
    }

    override fun onStop() {
        super.onStop()
        open = false
        if (Widgets.watcher === look) Widgets.watcher = null
        hand.removeCallbacks(count)
    }

    /**
     * Each with its coin, the time of its chart, and its city if it has one of its own. A touch
     * opens the settings of that one.
     */
    private fun list() {
        val all = Widgets.listed(this)
        listed = all
        val word = Ask.news(this)
        val own = word == R.string.own
        tip.text = say[word]
        tip.setTextColor(store.mood.run { if (own) soft else mark })
        if (own) {
            tip.setOnClickListener(null)
            tip.isClickable = false
            tip.isFocusable = false
        } else act(tip) { Ask.guide(this, Ask.wish?.look ?: Look.DIAL) }
        placed.visibility = if (all.isEmpty() && own) View.GONE else View.VISIBLE
        (rows.parent as View).visibility = if (all.isEmpty()) View.GONE else View.VISIBLE
        rows.removeAllViews()
        val m = store.mood
        val disc = ListRow.disc(m, u)
        for ((id, look) in all) {
            val s = Store(this, id)
            rows.addView(
                CoinRow(this, m, disc).apply {
                    show(
                        s.token,
                        say[look.title],
                        listOfNotNull(
                                s.token.code,
                                say.span(s.span),
                                s.ownSpot?.let { it.city?.name ?: say[R.string.mine] },
                            )
                            .joinToString(" · ") { "\u2068$it\u2069" },
                        ListRow.MORE,
                    )
                    act(this) {
                        CoinSheet.of(this@MainActivity, id, say[look.title]) {
                                if (!isDestroyed) {
                                    list()
                                    numbers(false)
                                }
                            }
                            .show()
                    }
                },
                MATCH_PARENT,
                WRAP_CONTENT,
            )
        }
    }

    /** The apps that a touch on the parts of a widget opens, with their icons. */
    private fun tapped() {
        val all = cards.toList()
        thread {
            for (c in all) {
                val a = Apps.of(this, store.tap(c.zone))
                val b =
                    a?.let {
                        if (it.key == Taps.COIN) Taps.mark(this, store, c.zone, c.inside)
                        else Apps.icon(this, it, c.inside)
                    }
                hand.post { if (!isDestroyed) c.show(a, b) }
            }
        }
    }

    // ---- The widgets, in the app and on the home screen. Drawn off the main thread; only the
    // latest wish counts. ----
    private fun redraw(placed: Boolean, shown: Boolean = true) {
        val n = ++latest
        val list = previews.toList()
        later {
            val s = Store(this)
            val now = System.currentTimeMillis()
            if (shown) {
                val made = HashMap<Look, JSONObject>()
                for (p in list) {
                    if (n != latest) return@later
                    val j = JSONObject().put("look", dressed(s))
                    val v =
                        p.look
                            .face(this, s, p.look.wide.toFloat(), p.look.high.toFloat(), now, j)
                            .whole()
                    made[p.look] = j
                    hand.post {
                        if (n == latest && !isDestroyed) {
                            p.put(v)
                            states = states + (p.look to j)
                        }
                    }
                }
            }
            if (placed && n == latest) Widgets.drawAll(this)
        }
    }

    /** New numbers for all of them. */
    private fun refresh() = later {
        hand.post { flip(true) }
        Widgets.fresh(this)
    }

    /**
     * Work for the other thread; an answer from the network can come after the screen is closed.
     */
    private fun later(go: () -> Unit) {
        try {
            painter.execute(go)
        } catch (e: java.util.concurrent.RejectedExecutionException) {}
    }

    private fun dressed(s: Store) = "${s.theme.id}|${s.pale}|${s.alive}"

    private fun flip(all: Boolean) {
        if (isDestroyed) return
        val s = Store(this)
        val now = System.currentTimeMillis()
        // While a picture in other colours is on its way, the old one stays as it is.
        for (p in previews) {
            val j = states[p.look]?.takeIf { it.optString("look") == dressed(s) } ?: continue
            val f = p.look.face(this, s, p.look.wide.toFloat(), p.look.high.toFloat(), now, j)
            (if (all || j.optString("key") != Face.key(this, s, now)) f.news() else f.minute())
                ?.let { p.turn(it) }
        }
    }

    private val minute =
        object : Runnable {
            override fun run() {
                flip(false)
                hand.postDelayed(this, 60020 - System.currentTimeMillis() % 60000)
            }
        }

    // ---- Language ----
    private fun languages() {
        LanguageSheet(this, store.mood).show()
    }

    // ---- Place ----
    private fun always() {
        val name = packageManager.backgroundPermissionOptionLabel
        AlertDialog.Builder(this)
            .setTitle(say[R.string.ask])
            .setMessage(getString(R.string.why, name))
            .setPositiveButton(say[R.string.open]) { _, _ ->
                requestPermissions(arrayOf(ACCESS_BACKGROUND_LOCATION), 2)
            }
            .setNegativeButton(say[R.string.later], null)
            .show()
    }

    override fun onRequestPermissionsResult(code: Int, p: Array<String>, r: IntArray) {
        super.onRequestPermissionsResult(code, p, r)
        numbers(false)
        Here.answered(this, code)
        if (Feed.may(this)) load()
    }

    /** When the button may be touched again: twice would be one time too many. */
    private var ready = 0L

    /** The home screen asks whether to add the widget, and shows it there as it looks now. */
    private fun pin(k: Look) {
        if (!getSystemService(AppWidgetManager::class.java).isRequestPinAppWidgetSupported)
            return Ask.guide(this, k)
        val now = SystemClock.elapsedRealtime()
        if (now < ready) return
        ready = now + 1000
        Ask.go(this, k, previews.firstOrNull { it.look == k }?.photo())
    }

    private val again =
        object : Runnable {
            override fun run() {
                load()
                hand.postDelayed(this, 60000)
            }
        }

    private fun load() = thread {
        Feed.load(this)
        hand.post { if (!isDestroyed) numbers(true) }
        refresh()
        Feed.ahead(this)
    }

    override fun onResume() {
        super.onResume()
        Widgets.beat(this)
        list()
        tapped()
        numbers(true)
        later { Widgets.start(this) }
        hand.post(again)
        hand.removeCallbacks(minute)
        hand.post(minute)
    }

    override fun onPause() {
        super.onPause()
        hand.removeCallbacks(again)
        hand.removeCallbacks(minute)
    }

    override fun onDestroy() {
        super.onDestroy()
        painter.shutdown()
    }
}
