package com.arabaos.launcher.data

import android.app.ActivityManager
import android.content.Context
import android.os.SystemClock
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * SkyView ekrandayken Java hatası olmadan kapanırsa (bellek yetmedi ya da harita gibi yerel kod çöktü) bunu bir sonraki
 * açılışta kaydeder; Android 9 uygulamaya kapanma nedenini söylemez. Kayıt yalnızca cihazda durur.
 */
object RunLog {
    /** Çalışırken 15 saniyede bir yazılan son durum */
    data class Beat(val boot: Int, val visible: Boolean, val crashed: Boolean, val upMs: Long, val freeMb: Long, val totalMb: Long, val low: Boolean, val trim: Int, val versionCode: Int) {
        fun encode() = listOf(boot, visible, crashed, upMs, freeMb, totalMb, low, trim, versionCode).joinToString("|")
        companion object {
            fun decode(s: String?): Beat? = runCatching {
                val p = s!!.trim().split("|"); require(p.size == 9)
                Beat(p[0].toInt(), p[1].toBooleanStrict(), p[2].toBooleanStrict(), p[3].toLong(), p[4].toLong(), p[5].toLong(), p[6].toBooleanStrict(), p[7].toInt(), p[8].toInt())
            }.getOrNull()
        }
    }

    private const val KEEP = 10
    private const val LOW_PERCENT = 12
    private var app: Context? = null
    @Volatile private var visible = false
    @Volatile private var crashed = false
    @Volatile private var trim = 0
    private val io = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "skyview-runlog").apply { isDaemon = true } }
    private fun beatFile(c: Context) = File(c.filesDir, "calisma.txt")
    private fun logFile(c: Context) = File(c.filesDir, "kapanmalar.txt")

    /** Önceki çalışma beklenmedik biçimde mi bitti? Cihaz yeniden başladıysa, sürüm değiştiyse ya da Java hatası kaydedildiyse null. */
    fun reason(last: Beat?, boot: Int, versionCode: Int, nativeCrash: Boolean): String? = when {
        last == null || !last.visible || last.crashed || last.boot != boot || last.versionCode != versionCode -> null
        nativeCrash -> "Harita gibi yerel bir bileşen çöktü"
        last.low || last.totalMb > 0 && last.freeMb * 100 / last.totalMb < LOW_PERCENT -> "Büyük olasılıkla bellek yetmedi"
        else -> "Android ya da başka bir uygulama SkyView'u kapattı"
    }

    fun start(context: Context) {
        if (app != null) return
        val c = context.applicationContext; app = c
        io.execute {
            runCatching {
                val last = Beat.decode(beatFile(c).takeIf { it.exists() }?.readText())
                // Yerel çökme izi yalnızca SkyView'un kendi kayıtlarından okunur
                val trace = if (last?.visible == true && !last.crashed) nativeTrace() else null
                reason(last, boot(c), com.arabaos.launcher.BuildConfig.VERSION_CODE, trace != null)?.let { why ->
                    val time = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date())
                    val line = "$time · $why · açık kaldığı süre ${last!!.upMs / 60_000} dk · boş bellek ${last.freeMb}/${last.totalMb} MB" + (trace?.let { " · $it" } ?: "")
                    logFile(c).writeText((listOf(line) + lines(c)).take(KEEP).joinToString("\n"))
                }
            }
            write()
        }
        io.scheduleWithFixedDelay({ if (visible) write() }, 15, 15, TimeUnit.SECONDS)
    }

    fun visible(context: Context, on: Boolean) { start(context); visible = on; io.execute { write() } }
    fun trim(level: Int) { trim = level }
    /** Java hatası CrashLog'a yazılır; burada ikinci kez sayılmaz */
    internal fun javaCrash() { crashed = true; write() }

    fun read(c: Context): List<String> = lines(c)
    fun clear(c: Context) { runCatching { logFile(c).delete() } }
    private fun lines(c: Context) = runCatching { logFile(c).readLines().filter { it.isNotBlank() } }.getOrDefault(emptyList())

    private fun boot(c: Context) = android.provider.Settings.Global.getInt(c.contentResolver, android.provider.Settings.Global.BOOT_COUNT, 0)

    @Synchronized private fun write() {
        val c = app ?: return
        runCatching {
            val m = ActivityManager.MemoryInfo().also { c.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
            val up = SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime()
            beatFile(c).writeText(Beat(boot(c), visible, crashed, up, m.availMem shr 20, m.totalMem shr 20, m.lowMemory, trim, com.arabaos.launcher.BuildConfig.VERSION_CODE).encode())
        }
    }

    /** Son yerel çökmenin kısa özeti: sinyal ve ilk kitaplık adları */
    private fun nativeTrace(): String? = runCatching {
        val p = ProcessBuilder("logcat", "-b", "crash", "-d", "-v", "raw", "-t", "200").redirectErrorStream(true).start()
        val text = p.inputStream.bufferedReader().use { it.readText() }
        p.destroy()
        summarize(text)
    }.getOrNull()

    internal fun summarize(text: String): String? {
        val all = text.lines()
        val at = all.indexOfLast { it.startsWith("signal ") }
        if (at < 0) return null
        val libs = all.drop(at).mapNotNull { Regex("#\\d+ pc \\S+\\s+\\S*/([\\w.-]+\\.so)").find(it)?.groupValues?.get(1) }.distinct().take(3)
        return (listOf(all[at].substringBefore(", code").trim()) + libs).joinToString(" ")
    }
}
