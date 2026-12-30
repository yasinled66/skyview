package com.arabaos.launcher.apps

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.media.MediaRepo

/**
 * Belleği rahatlatır: kullanıcının sonradan kurduğu ve arka planda boşta bekleyen uygulamaları kapatır
 * (Android'in kendi killBackgroundProcesses yolu; ekranda olan, müzik çalan ya da ön plan hizmeti olan kapanmaz).
 * Aracın kendi uygulamalarına dokunmaz.
 */
object Ram {
    data class Info(val freeMb: Long, val totalMb: Long, val low: Boolean) { val percent get() = if (totalMb > 0) (freeMb * 100 / totalMb).toInt() else 0 }

    fun info(c: Context): Info {
        val m = ActivityManager.MemoryInfo(); c.getSystemService(ActivityManager::class.java).getMemoryInfo(m)
        return Info(m.availMem shr 20, m.totalMem shr 20, m.lowMemory)
    }

    var auto: Boolean
        get() = Prefs.getBool("ram_auto", true)
        set(v) { Prefs.putBool("ram_auto", v) }

    /** Kapatılabilecek uygulamalar: sonradan kurulanlar, korunanlar hariç */
    internal fun victims(installed: List<Pair<String, Boolean>>, keep: Set<String>) = installed.filter { (pkg, system) -> !system && pkg !in keep }.map { it.first }

    /** Kapatılmayacaklar: SkyView, haritalar, seçili ve çalan müzik uygulaması, klavye */
    private fun keep(c: Context, also: String?): Set<String> = setOfNotNull(
        c.packageName, also, SplitPolicy.NAVI, SplitPolicy.MAPS, MediaRepo.nowPlaying.value?.sourcePackage,
        com.arabaos.launcher.ui.Shortcut.MUSIC.chosen(c)?.packageName, com.arabaos.launcher.ui.MusicBrowser.find(c),
        android.provider.Settings.Secure.getString(c.contentResolver, "default_input_method")?.substringBefore('/'),
    )

    /** Arka planı temizler; kazanılan yaklaşık MB döner. Ana iş parçacığında çağrılmaz. */
    fun clean(c: Context, also: String? = null, measure: Boolean = true): Long {
        val am = c.getSystemService(ActivityManager::class.java); val before = info(c).freeMb
        com.arabaos.launcher.media.ArtCache.clear()
        val apps = runCatching { c.packageManager.getInstalledApplications(0) }.getOrDefault(emptyList())
            .map { it.packageName to (it.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) }
        victims(apps, keep(c, also)).forEach { runCatching { am.killBackgroundProcesses(it) } }
        if (!measure) return 0L // Automatic cleanup must not stall the app launch for the memory gauge.
        Thread.sleep(700)
        val gain = (info(c).freeMb - before).coerceAtLeast(0)
        android.util.Log.i("SKYA_DIAG", "bellek temizlendi: +$gain MB, boş ${info(c).freeMb} MB")
        return gain
    }

    @Volatile private var last = 0L
    /** Harita ya da müzik uygulaması açılmadan önce, boş bellek azsa bir kez temizler */
    fun autoClean(c: Context, opening: String) {
        Prefs.init(c)
        val now = android.os.SystemClock.elapsedRealtime(); val i = info(c)
        if (!auto || !(i.low || i.percent < 35) || (last != 0L && now - last < 60_000)) return
        last = now; clean(c, opening, measure = false)
    }
}
