package com.arabaos.launcher.net

import android.content.Context
import com.arabaos.launcher.BuildConfig
import com.arabaos.launcher.car.Adb
import com.arabaos.launcher.data.Prefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Araç saati 2022'ye döndüğünde sistem saatini GPS ya da internet saatine geri alır.
 * Kullanıcı kapatmadıkça açıktır ve kendisi 10 saniyede bir denetler. Uygulamanın saat değiştirme izni yoktur; kullanıcının araçta onayladığı
 * ADB kabuğunun izni kullanılır ve yalnızca "cmd alarm set-time" gönderilir. Doğru saate dokunulmaz.
 */
object ClockFix {
    private const val KEY = "clock_fix"
    private const val DAY = 86_400_000L
    private const val AGAIN_MS = 30_000L
    private const val FAILED_MS = 300_000L
    private const val WATCH_MS = 10_000L

    private var app: Context? = null
    private val busy = java.util.concurrent.atomic.AtomicBoolean(false)
    private val watching = java.util.concurrent.atomic.AtomicBoolean(false)
    @Volatile private var nextTry = 0L
    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status
    private val _on = MutableStateFlow(false)
    val on: StateFlow<Boolean> = _on

    /** Testte cihazın kendi kabuğu verilir */
    internal var shell: (Context, String) -> Adb.R = { c, command -> Adb.shell(c, command) }

    /** Testte saat kaynakları değiştirilir */
    internal var gps: () -> Long? = { SafeTime.gpsNow() }
    internal var network: () -> Long? = { NetTime.query() }

    fun init(context: Context) {
        app = context.applicationContext
        Prefs.init(context.applicationContext)
        _on.value = Prefs.getString(KEY) != "0" // hiç dokunulmadıysa açık
        if (watching.compareAndSet(false, true)) kotlin.concurrent.thread(isDaemon = true, name = "saat-izle") {
            while (true) { check(); Thread.sleep(WATCH_MS) }
        }
    }

    fun set(enabled: Boolean) {
        Prefs.putString(KEY, if (enabled) "1" else "0")
        _on.value = enabled
        nextTry = 0L
        _status.value = null
        check()
    }

    /** Yalnızca derleme gününden eski sistem saati, makul bir GPS ya da internet saatiyle düzeltilir */
    internal fun target(system: Long, gps: Long?, build: Long): Long? =
        gps?.takeIf { system < build - DAY && it >= build - DAY && it < build + 3650 * DAY }

    /** İzleyici ve her GPS konumu çağırır; saat doğruysa hiçbir şey yapmaz */
    fun check() {
        val c = app ?: return
        if (!_on.value || !SafeTime.systemWrong()) return
        if (android.os.SystemClock.elapsedRealtime() < nextTry || !busy.compareAndSet(false, true)) return
        kotlin.concurrent.thread(isDaemon = true, name = "saat-duzelt") {
            try { fix(c) } finally { busy.set(false) }
        }
    }

    /** Önce GPS, o yoksa (ör. garajda) internet saati; dönen işlev o anki doğru saati verir */
    private fun source(): (() -> Long)? {
        gps()?.let { first -> return { gps() ?: first } }
        val net = network() ?: return null
        val at = android.os.SystemClock.elapsedRealtime()
        return { net + android.os.SystemClock.elapsedRealtime() - at }
    }

    private fun fix(c: Context) {
        val clock = source()
        if (clock == null || target(System.currentTimeMillis(), clock(), BuildConfig.BUILD_TIME) == null) {
            nextTry = android.os.SystemClock.elapsedRealtime() + AGAIN_MS
            _status.value = "Doğru saat bekleniyor: internet ya da açık havada GPS gerekir."
            return
        }
        // Önce boş bir komut: bağlantı onayı beklenirken geçen süre saate yansımasın
        val ready = shell(c, "echo hazir")
        val now = target(System.currentTimeMillis(), clock(), BuildConfig.BUILD_TIME)
        if (ready is Adb.R.Out && now != null) shell(c, "cmd alarm set-time $now")
        // Komutun dönüş kodu Android 9'da başarıda da 255'tir; sonuç saatin kendisinden anlaşılır
        val fixed = !SafeTime.systemWrong()
        nextTry = android.os.SystemClock.elapsedRealtime() + if (fixed) AGAIN_MS else FAILED_MS
        _status.value = when {
            fixed -> "Araç saati düzeltildi. Yandex haritası boş kalırsa SkyView’u yeniden başlatın."
            ready == Adb.R.Approval -> "Araç ekranındaki ADB onayına izin verin. Beş dakika sonra yeniden denenecek."
            ready == Adb.R.Slow -> Adb.SLOW
            ready == Adb.R.Unreachable -> "Aracın ADB bağlantısı kapalı. Saat düzeltilemedi."
            else -> "Araç saat değişikliğini kabul etmedi."
        }
        android.util.Log.i("SKYA_DIAG", "saat düzeltme: ${_status.value}")
    }
}
