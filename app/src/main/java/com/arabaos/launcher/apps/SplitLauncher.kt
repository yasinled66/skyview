package com.arabaos.launcher.apps

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.arabaos.launcher.car.Adb
import com.arabaos.launcher.car.ClickHelper
import com.arabaos.launcher.ui.WebPlayerActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Yandex Navigasyon/Haritalar ile müziği yan yana açar (Android'in bölünmüş ekranı).
 * Bölünmüş ekrana erişilebilirlik yardımcısıyla, o kapalıysa aracın ADB bağlantısıyla geçilir.
 * İkisi de olmazsa kullanıcıya yardımcının ayar ekranı açılır.
 */
object SplitLauncher {
    val NAV = listOf("ru.yandex.yandexnavi" to "Yandex Navigasyon", "ru.yandex.yandexmaps" to "Yandex Haritalar")

    fun installedNav(c: Context): List<Pair<String, String>> = NAV.filter { AppRepo.isInstalled(c, it.first) }

    enum class Result(val message: String?) {
        SPLIT(null),
        HELPER_NEEDED("Yan yana ekran için açılan listede \"SkyView tıklama yardımcısı\"nı açın, sonra düğmeye tekrar basın."),
        NAV_ONLY_HELPER_OFF("Bu ekranda erişilebilirlik ayarı açılamadı. Navigasyon önde, müzik arkada."),
        NAV_ONLY_UNSUPPORTED("Bu ekran yan yana açmayı kabul etmedi. Müzik arkada, navigasyon önde."),
        FAILED("Navigasyon uygulaması açılamadı"),
    }

    /** Sonuç yalnızca Android bölünmüş ekrana gerçekten geçtiyse SPLIT olur */
    suspend fun open(context: Context, nav: String): Result {
        val app = context.applicationContext
        if (!ClickHelper.enabled) {
            // Önce yardımcıya gerek kalmadan dene; olmazsa yardımcının ayar ekranını aç
            if (openWithAdb(app, nav)) return Result.SPLIT
            val settings = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(settings) }.isSuccess) return Result.HELPER_NEEDED
            music(app, false); delay(1200)
            return if (AppLauncher.open(app, nav)) Result.NAV_ONLY_HELPER_OFF else Result.FAILED
        }
        if (!AppLauncher.open(app, nav)) return Result.FAILED
        delay(2500)
        if (!ClickHelper.isSplit()) { ClickHelper.toggleSplit(); delay(1500) }
        music(app, true)
        delay(2000)
        if (ClickHelper.isSplit()) return Result.SPLIT
        AppLauncher.open(app, nav)
        return Result.NAV_ONLY_UNSUPPORTED
    }

    /**
     * Araçta kullanıcının zaten onayladığı ADB bağlantısıyla navigasyonu ekranın yarısında başlatır
     * (yalnızca uygulama açma komutu; araca ya da ayarlara bir şey yazılmaz). ADB yoksa false.
     */
    private suspend fun openWithAdb(c: Context, nav: String): Boolean = withContext(Dispatchers.IO) {
        val component = c.packageManager.getLaunchIntentForPackage(nav)?.component?.flattenToString()
            ?: return@withContext false
        if (Adb.shell(c, "am start -n '$component' --windowingMode 3") !is Adb.R.Out) return@withContext false
        delay(2000)
        music(c, true)
        delay(2000)
        val state = Adb.shell(c, "am stack list")
        state is Adb.R.Out && "split-screen-primary" in state.text
    }

    /** YouTube Music kuruluysa uygulaması, değilse SkyView'un web oynatıcısı */
    private fun music(c: Context, adjacent: Boolean) {
        val i = c.packageManager.getLaunchIntentForPackage(AppRepo.YT_MUSIC) ?: WebPlayerActivity.intent(c, "https://music.youtube.com")
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (adjacent) i.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        runCatching { c.startActivity(i) }
    }
}
