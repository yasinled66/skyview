package com.arabaos.launcher.apps

import android.content.Context
import android.content.Intent
import com.arabaos.launcher.car.ClickHelper
import com.arabaos.launcher.ui.WebPlayerActivity
import kotlinx.coroutines.delay

/**
 * Yandex Navigasyon/Haritalar ile müziği yan yana açar (Android'in bölünmüş ekranı).
 * Bölünmüş ekrana geçmeyi yalnızca erişilebilirlik hizmeti isteyebilir; o kapalıysa ya da araç
 * desteklemiyorsa ikisi sırayla açılır, navigasyon önde kalır.
 */
object SplitLauncher {
    val NAV = listOf("ru.yandex.yandexnavi" to "Yandex Navigasyon", "ru.yandex.yandexmaps" to "Yandex Haritalar")

    fun installedNav(c: Context): List<Pair<String, String>> = NAV.filter { AppRepo.isInstalled(c, it.first) }

    enum class Result(val message: String?) {
        SPLIT(null),
        NAV_ONLY_HELPER_OFF("Yan yana açmak için Ayarlar > Erişilebilirlik'ten SkyView yardımcısını açın. Şimdilik müzik arkada, navigasyon önde."),
        NAV_ONLY_UNSUPPORTED("Bu ekran yan yana açmayı kabul etmedi. Müzik arkada, navigasyon önde."),
        FAILED("Navigasyon uygulaması açılamadı"),
    }

    /** Sonuç yalnızca Android bölünmüş ekrana gerçekten geçtiyse SPLIT olur */
    suspend fun open(context: Context, nav: String): Result {
        if (!ClickHelper.enabled) {
            music(context, false); delay(1200)
            return if (AppLauncher.open(context, nav)) Result.NAV_ONLY_HELPER_OFF else Result.FAILED
        }
        val app = context.applicationContext
        if (!AppLauncher.open(app, nav)) return Result.FAILED
        delay(2500)
        if (!ClickHelper.isSplit()) { ClickHelper.toggleSplit(); delay(1500) }
        music(app, true)
        delay(2000)
        if (ClickHelper.isSplit()) return Result.SPLIT
        AppLauncher.open(app, nav)
        return Result.NAV_ONLY_UNSUPPORTED
    }

    /** YouTube Music kuruluysa uygulaması, değilse SkyView'un web oynatıcısı */
    private fun music(c: Context, adjacent: Boolean) {
        val i = c.packageManager.getLaunchIntentForPackage(AppRepo.YT_MUSIC) ?: WebPlayerActivity.intent(c, "https://music.youtube.com")
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (adjacent) i.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        runCatching { c.startActivity(i) }
    }
}
