package app.softclock

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.*
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import kotlin.concurrent.thread

/** Finds coins by their code or name, also if the name is typed in other letters than ours. */
class Finder(private val all: List<Token>, bitcoin: String) {
    /** How else people call them. */
    private val also =
        mapOf(
            "BTC" to "$bitcoin биток",
            "ETH" to "ether эфир эфириум",
            "XRP" to "ripple рипл риппл",
            "DOGE" to "доги доге догикоин догекоин",
            "LTC" to "лайткоин лайт",
            "LINK" to "чейнлинк",
            "TON" to "тонкоин toncoin",
            "POL" to "matic матик",
            "XMR" to "монеро",
            "SHIB" to "шиба",
            "PAXG" to "gold золото",
        )
    private val latin by lazy {
        android.icu.text.Transliterator.getInstance("Any-Latin; Latin-ASCII; Lower")
    }

    private fun rank(t: Token, q: String): Int {
        val code = t.code.lowercase()
        val name = t.name.lowercase()
        val other = also[t.code]?.lowercase()?.split(' ').orEmpty()
        return when {
            code == q -> 0
            code.startsWith(q) || name.startsWith(q) || other.any { it.startsWith(q) } -> 1
            name.split(' ').any { it.startsWith(q) } -> 2
            q.length > 2 && name.contains(q) -> 3
            else -> 9
        }
    }

    fun find(text: String): List<Token> {
        val q = text.trim().lowercase()
        if (q.isEmpty()) return all
        // "кардано" becomes "kardano": k and c are the same here.
        val l = latin.transliterate(q).replace("'", "")
        val forms = listOf(q, l, l.replace('k', 'c'), l.replace("ks", "x")).distinct()
        return all.map { t -> t to forms.minOf { rank(t, it) } }
            .filter { it.second < 9 }
            .sortedBy { it.second }
            .map { it.first }
    }
}

/**
 * All coins. For a single widget it is the sheet of all its settings: `app` is the coin of the app,
 * to which the first line gives the choice back, and `span` tells how far back its chart goes: the
 * switch above the list changes that at once.
 */
class CoinSheet(
    ctx: Context,
    m: Mood,
    private val now: Token?,
    private val app: Token?,
    span: Span? = null,
    turn: (Span) -> Unit = {},
    private val pick: (Token?) -> Unit,
) : ListSheet<Token?>(ctx, m, ctx.getString(if (span == null) R.string.crypto else R.string.pair)) {
    private val finder = Finder(Token.all(ctx), ctx.getString(R.string.bitcoin))
    private val disc = ListRow.disc(m, u)

    init {
        if (span != null)
            body.addView(
                SoftChoice(ctx, Say(ctx).run { Span.entries.map { span(it) } }, m, span.ordinal) {
                    turn(Span.entries[it])
                },
                1,
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                    leftMargin = dp(8)
                    rightMargin = dp(8)
                },
            )
        renew { it?.code == now?.code }
    }

    /** A line above all this, which opens something else. */
    private fun above(v: View, go: () -> Unit) {
        v.foreground = ripple()
        v.isClickable = true
        v.isFocusable = true
        v.setOnClickListener { go() }
        body.addView(v, 1, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }

    override fun rows(q: String): List<Token?> =
        finder.find(q).let { if (app != null && q.isBlank()) listOf<Token?>(null) + it else it }

    override fun row(t: Token?, old: View?): View =
        ((old as? CoinRow) ?: CoinRow(context, m, disc)).apply {
            if (t == null)
                show(
                    app!!,
                    context.getString(R.string.same),
                    app.code,
                    if (now == null) ListRow.TICK else ListRow.NONE,
                )
            else show(t, t.code, t.name, if (t.code == now?.code) ListRow.TICK else ListRow.NONE)
        }

    override fun take(t: Token?) = pick(t)

    companion object {
        /**
         * The city, the chart and the coin of that widget. `changed` is called after each choice.
         * `name`: for the list of the app, where the settings of a widget that is gone can be
         * removed.
         */
        fun of(
            a: Activity,
            widget: Int,
            name: String? = null,
            changed: () -> Unit = {},
        ): CoinSheet {
            val s = Store(a, widget)
            val app = a.applicationContext
            val m = s.mood
            val sky = CityRow(a, m, ListRow.disc(m, a.resources.displayMetrics.density))
            fun where() =
                sky.show(
                    s.spot,
                    a.getString(R.string.weather),
                    listOfNotNull(
                            if (s.ownSpot == null) a.getString(R.string.same) else null,
                            s.spot.city?.name ?: a.getString(R.string.mine),
                        )
                        .joinToString(" · ") { "\u2068$it\u2069" },
                    ListRow.MORE,
                )
            // The job is for the case that the phone ends the app before the answer is here.
            fun show() {
                FeedJob.now(app, true)
                thread {
                    Widgets.fresh(app)
                    Feed.coins(app)
                    Widgets.fresh(app)
                }
                changed()
            }
            return CoinSheet(
                    a,
                    m,
                    s.own,
                    s.main,
                    s.span,
                    {
                        s.ownReach = it.takeIf { k -> k != s.reach }
                        show()
                    },
                ) {
                    s.own = it
                    show()
                }
                .apply {
                    if (name != null)
                        beside(a.getString(R.string.remove)) {
                            AlertDialog.Builder(a)
                                .setTitle(name)
                                .setMessage(a.getString(R.string.gone))
                                .setPositiveButton(a.getString(R.string.remove)) { _, _ ->
                                    dismiss()
                                    Widgets.drop(app, widget)
                                    changed()
                                }
                                .setNegativeButton(a.getString(R.string.later), null)
                                .show()
                        }
                    where()
                    above(sky) {
                        CitySheet.of(a, widget) {
                                where()
                                changed()
                            }
                            .show()
                    }
                }
        }
    }
}

/** A coin in a list: its symbol, its code and its name, or other words. */
class CoinRow(ctx: Context, m: Mood, disc: Bitmap) : ListRow(ctx, m, disc) {
    private var token: Token? = null
    private var sign: Drawable? = null

    fun show(t: Token, a: String, b: String, end: Int) {
        if (token !== t) {
            token = t
            sign = t.sign(context)
        }
        show(a, b, end)
    }

    override fun sign(c: Canvas, x: Float, y: Float) =
        Soft.sign(c, sign, token!!.code, x, y, 23 * u, if (end == TICK) m.mark else m.ink)
}

/**
 * The settings of a single widget. The phone opens them: touch and hold the widget, then tap the
 * pencil. So does a touch on the price, if the person chose that.
 */
class CoinActivity : Activity() {
    var sheet: CoinSheet? = null
        private set

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        if (id == 0) return finish()
        Widgets.back(this, id)
        sheet =
            CoinSheet.of(this, id).apply {
                setOnDismissListener { if (!isChangingConfigurations) finish() }
                show()
            }
    }

    override fun onRequestPermissionsResult(code: Int, p: Array<String>, r: IntArray) {
        super.onRequestPermissionsResult(code, p, r)
        Here.answered(this, code)
        if (Feed.may(this)) {
            val app = applicationContext
            thread {
                Feed.load(app)
                Widgets.fresh(app)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        sheet?.dismiss()
    }

    companion object {
        fun of(ctx: Context, widget: Int): Intent =
            Intent(ctx, CoinActivity::class.java)
                .setIdentifier("$widget")
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
