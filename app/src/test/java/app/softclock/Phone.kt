package app.softclock

import android.content.*
import android.content.pm.*
import android.graphics.drawable.GradientDrawable
import android.provider.AlarmClock
import org.robolectric.*

/** A phone with some apps on it. */
abstract class Phone : Screen() {
    private val pm
        get() = Shadows.shadowOf(ctx.packageManager)

    /** An app with the name, and what else it says it can do. */
    protected fun app(
        pack: String,
        name: String,
        vararg can: Pair<String, String?>,
    ): ComponentName {
        val c = ComponentName(pack, "$pack.Main")
        val info =
            ApplicationInfo().apply {
                packageName = pack
                nonLocalizedLabel = name
                flags = ApplicationInfo.FLAG_INSTALLED
            }
        pm.installPackage(
            PackageInfo().apply {
                packageName = pack
                applicationInfo = info
            }
        )
        pm.addOrUpdateActivity(
            ActivityInfo().apply {
                packageName = pack
                this.name = c.className
                nonLocalizedLabel = name
                applicationInfo = info
                exported = true
            }
        )
        for ((a, k) in listOf(Intent.ACTION_MAIN to Intent.CATEGORY_LAUNCHER, *can)) pm
            .addIntentFilterForActivity(
                c,
                IntentFilter(a).apply {
                    addCategory(Intent.CATEGORY_DEFAULT)
                    if (k != null) addCategory(k)
                },
            )
        pm.addActivityIcon(
            c,
            GradientDrawable().apply {
                cornerRadius = 999f
                setColor(
                    android.graphics.Color.HSVToColor(
                        floatArrayOf(Math.floorMod(pack.hashCode(), 360).toFloat(), 0.6f, 0.85f)
                    )
                )
            },
        )
        return c
    }

    protected fun gone(pack: String) {
        pm.deletePackage(pack)
    }

    protected fun phone() {
        app("com.google.android.deskclock", "Часы", AlarmClock.ACTION_SHOW_ALARMS to null)
        app(
            "com.google.android.calendar",
            "Календарь",
            Intent.ACTION_MAIN to Intent.CATEGORY_APP_CALENDAR,
        )
        app(
            "com.google.android.apps.weather",
            "Погода",
            Intent.ACTION_MAIN to Intent.CATEGORY_APP_WEATHER,
        )
        app("com.binance.dev", "Binance")
        app("com.coinbase.android", "Coinbase")
        app("com.moonactive.coinmaster", "Coin Master")
        app("com.tradingview.tradingviewapp", "TradingView")
        app("ru.yandex.weatherplugin", "Яндекс Погода")
        app("com.android.chrome", "Chrome")
        app("org.telegram.messenger", "Telegram")
        app("com.whatsapp", "WhatsApp")
        app("com.spotify.music", "Spotify")
        app("com.android.vending", "Google Play")
    }

    /** What was opened last. */
    protected fun started(): Intent? =
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity

    protected fun names(s: AppSheet) =
        (0 until s.list.adapter.count).map { (s.list.adapter.getItem(it) as App?)?.name ?: "—" }
}
