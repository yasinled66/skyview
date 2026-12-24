package com.arabaos.launcher.apps

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.arabaos.launcher.car.Adb
import com.arabaos.launcher.car.ClickHelper
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Native apps only. A refused split must not open a browser over the navigation screen. */
object SplitLauncher {
    val NAV = listOf(SplitPolicy.NAVI to "Yandex Navigasyon", SplitPolicy.MAPS to "Yandex Haritalar")
    private val pending = AtomicBoolean(false)

    fun installedNav(c: Context) = NAV.filter { AppRepo.resolve(c, it.first) != null }

    fun preferredNav(c: Context, provider: String) =
        SplitPolicy.preferred(provider, installedNav(c).map { it.first }.toSet())

    enum class Result(val message: String?) {
        SPLIT(null),
        BUSY("Yan yana açma işlemi sürüyor."),
        HELPER_NEEDED("Park hâlindeyken listeden SkyView tıklama yardımcısını etkinleştirip yeniden deneyebilirsiniz."),
        NO_HELPER("Yan yana geçiş kullanılamıyor. Yandex’i ayrı açabilirsiniz."),
        UNSUPPORTED("İki uygulamanın yan yana açıldığı doğrulanamadı. Tablet bölünmüş ekranı desteklemiyor olabilir."),
        MUSIC_MISSING("YouTube Music açılamıyor. Uygulamalar bölümünden kurulumunu kontrol edin."),
        FAILED("Yandex uygulaması açılamadı. Uygulamalar bölümünden kurulumunu kontrol edin."),
    }

    private suspend fun waitFor(tries: Int, ready: () -> Boolean): Boolean {
        repeat(tries) {
            if (ready()) return true
            delay(200)
        }
        return ready()
    }

    suspend fun open(context: Context, nav: String): Result {
        if (!pending.compareAndSet(false, true)) return Result.BUSY
        try {
            val app = context.applicationContext
            if (NAV.none { it.first == nav } || AppRepo.resolve(app, nav) == null) return Result.FAILED
            if (AppRepo.resolve(app, AppRepo.YT_MUSIC) == null) return Result.MUSIC_MISSING
            if (!ClickHelper.enabled) {
                openWithAdb(app, nav)?.let { return it }
                val settings = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return if (runCatching { context.startActivity(settings) }.isSuccess) Result.HELPER_NEEDED else Result.NO_HELPER
            }
            if (ClickHelper.showsPair(nav, AppRepo.YT_MUSIC)) return Result.SPLIT
            if (!AppRepo.launch(app, nav)) return Result.FAILED
            // Never toggle the split on the launcher or on a different foreground app.
            if (!waitFor(25) { ClickHelper.foregroundIs(nav) }) return Result.UNSUPPORTED
            if (!ClickHelper.isSplit()) {
                if (!ClickHelper.foregroundIs(nav) || !ClickHelper.toggleSplit()) return Result.UNSUPPORTED
                if (!waitFor(12) { ClickHelper.isSplit() }) return Result.UNSUPPORTED
            }
            if (!AppRepo.launch(app, AppRepo.YT_MUSIC, adjacent = true)) return Result.MUSIC_MISSING
            if (waitFor(20) { ClickHelper.showsPair(nav, AppRepo.YT_MUSIC) }) return Result.SPLIT
            // Do not bring the navigation app over an unrelated user-selected screen.
            if (!ClickHelper.isSplit() && ClickHelper.foregroundIs(AppRepo.YT_MUSIC)) AppRepo.launch(app, nav)
            return Result.UNSUPPORTED
        } finally {
            pending.set(false)
        }
    }

    /** Keep the existing local, user-authorized Android 9 route. Do not change system settings. */
    private suspend fun openWithAdb(c: Context, nav: String): Result? = withContext(Dispatchers.IO) {
        val component = AppRepo.resolve(c, nav)?.flattenToString() ?: return@withContext Result.FAILED
        if (!component.matches(Regex("[a-zA-Z0-9_.$/]+"))) return@withContext Result.FAILED
        val started = Adb.shell(c, "am start -n '$component' --windowingMode 3") as? Adb.R.Out
            ?: return@withContext null
        if ("Error:" in started.text || "Exception" in started.text) return@withContext Result.UNSUPPORTED
        delay(2000)
        if (!AppRepo.launch(c, AppRepo.YT_MUSIC, adjacent = true)) return@withContext Result.MUSIC_MISSING
        delay(2000)
        val state = Adb.shell(c, "am stack list") as? Adb.R.Out
        if (state != null && SplitPolicy.confirmedStack(state.text, nav, AppRepo.YT_MUSIC)) Result.SPLIT
        else Result.UNSUPPORTED
    }
}
