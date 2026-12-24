package com.arabaos.launcher.embed

import android.content.Context
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.Parcel
import android.view.MotionEvent
import android.view.Surface
import com.arabaos.launcher.BuildConfig
import com.arabaos.launcher.apps.AppRepo
import com.arabaos.launcher.car.Adb
import com.arabaos.launcher.data.Prefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Gerçek uygulamaları SkyView'un içinde gösterir. ADB yardımcısı (EmbedServer) gerekir; yalnızca Android 9. */
object Embed {
    const val NAV = "nav"
    const val MUSIC = "music"
    private const val FEATURE = "android.software.activities_on_secondary_displays"

    sealed interface State {
        data object Idle : State
        data object Starting : State
        data object Shown : State
        /** [detail]: aracın verdiği teknik yanıt; ekranda küçük yazılır */
        data class Failed(val why: String, val detail: String = "") : State
    }

    private val states = java.util.concurrent.ConcurrentHashMap<String, MutableStateFlow<State>>()
    private fun flow(slot: String) = states.getOrPut(slot) { MutableStateFlow(State.Idle) }
    fun state(slot: String): StateFlow<State> = flow(slot)

    private val worker = Executors.newSingleThreadExecutor { Thread(it, "gomulu-uygulama").apply { isDaemon = true } }
    private val me = Binder()
    @Volatile private var server: IBinder? = null
    @Volatile private var token: String? = null
    @Volatile private var ready: CountDownLatch? = null

    /** Testte cihazın kendi kabuğu verilir */
    internal var launch: (Context, String) -> Adb.R = { c, command -> Adb.shell(c, "setsid nohup $command </dev/null >/dev/null 2>&1 & echo tamam") }

    /** Araç yazılımı bu özelliği bildiriyor mu. Bildirmeyen araçta da bir kez denenir; kesin sonuç denemeden çıkar. */
    fun declared(c: Context) = c.packageManager.hasSystemFeature(FEATURE)

    /** Gömme denenebilir mi: Android 9 ve bu sürümde araç daha önce reddetmemiş */
    fun usable(c: Context) = Build.VERSION.SDK_INT == 28 && (declared(c) || !refused(c))
    fun refused(c: Context): Boolean { Prefs.init(c); return Prefs.getString("embed_refused") == BuildConfig.VERSION_CODE.toString() }

    private fun facts(c: Context) = "Android ${Build.VERSION.RELEASE} · ikinci ekran özelliği: ${if (declared(c)) "var" else "bildirilmemiş"} · kullanıcı ${android.os.Process.myUid() / 100000}"

    internal fun connected(key: String?, s: IBinder): IBinder? {
        val want = token ?: return null
        if (key == null || !java.security.MessageDigest.isEqual(want.toByteArray(), key.toByteArray())) return null
        token = null
        runCatching { s.linkToDeath({ if (server === s) { server = null; states.values.forEach { if (it.value == State.Shown) it.value = State.Failed("Bağlantı koptu") } } }, 0) }
            .onFailure { return null }
        server = s; ready?.countDown()
        return me
    }

    private fun connect(c: Context): String? {
        if (server?.isBinderAlive == true) return null
        if (Build.VERSION.SDK_INT != 28) return "Uygulamayı içeride gösterme yalnızca Android 9'da çalışır."
        val key = java.util.UUID.randomUUID().toString().replace("-", "")
        val latch = CountDownLatch(1); ready = latch; token = key
        val command = "env CLASSPATH=${c.applicationInfo.sourceDir} app_process /system/bin ${EmbedServer::class.java.name} ${android.os.Process.myUid()} ${c.packageName}.embed $key"
        when (launch(c, command)) {
            Adb.R.Approval -> { token = null; return "Araç ekranındaki ADB onayına izin verip yeniden deneyin." }
            Adb.R.Unreachable -> { token = null; return "Aracın ADB bağlantısı kapalı." }
            else -> Unit
        }
        if (!latch.await(12, TimeUnit.SECONDS)) {
            token = null
            // Neden başlamadığı yardımcının kendi kaydından okunur
            val log = (Adb.shell(c, "logcat -d -t 400 -s SKYA_EMBED:* AndroidRuntime:E 2>/dev/null | grep -v '^---' | tail -n 4") as? Adb.R.Out)?.text?.trim().orEmpty()
            return "Yardımcı başlamadı.\n" + log.take(500)
        }
        return null
    }

    private fun send(code: Int, slot: String, oneWay: Boolean = false, fill: (Parcel) -> Unit = {}): String? {
        val s = server ?: return "Bağlantı yok"
        val a = Parcel.obtain(); val b = if (oneWay) null else Parcel.obtain()
        return try {
            a.writeString(slot); fill(a)
            if (!s.transact(code, a, b, if (oneWay) IBinder.FLAG_ONEWAY else 0)) "Yardımcı isteği kabul etmedi"
            else if (code == EmbedServer.OPEN) { b!!.readException(); b.readString() } else ""
        } catch (e: Exception) { "Bağlantı koptu" } finally { a.recycle(); b?.recycle() }
    }

    private fun put(p: Parcel, w: Int, h: Int, dpi: Int, s: Surface?) {
        p.writeInt(w); p.writeInt(h); p.writeInt(dpi); p.writeInt(if (s != null) 1 else 0); s?.writeToParcel(p, 0)
    }

    /** Yüzey hazır olduğunda çağrılır; uygulama zaten açıksa yalnızca görüntüsü geri gelir */
    fun show(context: Context, slot: String, pkg: String, w: Int, h: Int, dpi: Int, surface: Surface) {
        val c = context.applicationContext; val f = flow(slot)
        if (f.value != State.Shown) f.value = State.Starting
        worker.execute {
            val component = AppRepo.resolve(c, pkg)?.flattenToString()
            val error = if (component == null) "Uygulama yüklü değil." else if (!surface.isValid) "" else connect(c)
                ?: send(EmbedServer.OPEN, slot) { it.writeString(component); put(it, w, h, dpi, surface) }
            f.value = if (error.isNullOrEmpty()) State.Shown else {
                if (error.startsWith(EmbedServer.REFUSED) && !declared(c)) { Prefs.init(c); Prefs.putString("embed_refused", BuildConfig.VERSION_CODE.toString()) }
                android.util.Log.w("SKYA_EMBED", "gömülemedi: $error · ${facts(c)}")
                State.Failed(error.substringBefore('\n'), (error.substringAfter('\n', "") + "\n" + facts(c)).trim())
            }
        }
    }

    /** Alan ekrandan kalkınca uygulama arkada sürer, yalnızca görüntüsü kesilir. Yüzey yok edilmeden önce biter. */
    fun hide(slot: String) { if (server != null) send(EmbedServer.SURFACE, slot) { put(it, 0, 0, 0, null) } }
    fun touch(slot: String, e: MotionEvent) { send(EmbedServer.TOUCH, slot, oneWay = true) { e.writeToParcel(it, 0) } }
    fun back(slot: String) { send(EmbedServer.BACK, slot, oneWay = true) }
    fun close(slot: String) { worker.execute { send(EmbedServer.CLOSE, slot); flow(slot).value = State.Idle } }
}
