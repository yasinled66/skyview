package com.arabaos.launcher.embed

import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.Parcel
import android.os.SystemClock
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

/**
 * Gerçek uygulamaları SkyView'un içinde gösterir (yalnızca Android 9, onaylı ADB ile). İki yol vardır:
 * 1) ADB kabuğundaki yardımcı (EmbedServer): dokunuşlar anında iletilir.
 * 2) Yardımcı başlamazsa: sanal ekranı SkyView açar, uygulama ADB ile o ekranda başlatılır. Dokunma, aracın "input"
 *    komutu ekran numarası kabul ediyorsa çalışır; etmiyorsa bu açıkça yazılır.
 */
object Embed {
    const val NAV = "nav"
    const val MUSIC = "music"
    const val SEAT = "seat"
    const val CLIMATE = "climate"
    /** Aracın kendi koltuk ve klima ekranları: yalnızca dokunmayı anında ileten yol kullanılır */
    fun carSlot(slot: String) = slot == SEAT || slot == CLIMATE
    /** Paket adının önüne gelirse: o tarayıcı YouTube Music adresiyle açılır */
    const val WEB = "web:"
    private const val FEATURE = "android.software.activities_on_secondary_displays"
    /** Yavaş araçta yardımcının başlaması onlarca saniye sürebilir */
    private const val START_MS = 45_000L

    sealed interface State {
        data object Idle : State
        /** [step]: ekranda yazan aşama */
        data class Starting(val step: String = "Uygulama açılıyor") : State
        /** [hint]: uygulama açık ama eksik çalışan bir şey varsa */
        data class Shown(val hint: String = "") : State
        /** [retry]: geçici durum, ekran kendisi yeniden dener. [detail]: aracın verdiği teknik yanıt; ekranda küçük yazılır. [ask]: araç ekranında onay bekleniyor */
        data class Failed(val why: String, val detail: String = "", val retry: Boolean = false, val ask: Boolean = false) : State
    }

    private val states = java.util.concurrent.ConcurrentHashMap<String, MutableStateFlow<State>>()
    private fun flow(slot: String) = states.getOrPut(slot) { MutableStateFlow(State.Idle) }
    fun state(slot: String): StateFlow<State> = flow(slot)

    private val worker = Executors.newSingleThreadExecutor { Thread(it, "gomulu-uygulama").apply { isDaemon = true } }
    private val fingers = Executors.newSingleThreadExecutor { Thread(it, "gomulu-dokunma").apply { isDaemon = true } }
    private val me = Binder()
    @Volatile private var server: IBinder? = null
    @Volatile private var token: String? = null
    @Volatile private var ready: CountDownLatch? = null

    /** Yardımcıyı başlatır ve o bitene kadar bekler; çıktısı üçüncü parametreye gelir. Testte cihazın kendi kabuğu verilir. */
    internal var launch: (Context, String, (String) -> Unit) -> Adb.R = { c, command, out -> Adb.hold(c, command, out) }
    internal var shell: (Context, String) -> Adb.R = { c, command -> Adb.shell(c, command) }
    /** Yalnızca test: yardımcı denenmeden ikinci yol kullanılır */
    internal var onlyOwn = false

    /** Araç yazılımı bu özelliği bildiriyor mu. Bildirmeyen araçta da bir kez denenir; kesin sonuç denemeden çıkar. */
    fun declared(c: Context) = c.packageManager.hasSystemFeature(FEATURE)

    /** Gömme denenebilir mi: Android 9 ve bu sürümde araç daha önce reddetmemiş */
    fun usable(c: Context) = Build.VERSION.SDK_INT == 28 && (declared(c) || !refused(c))
    fun refused(c: Context): Boolean { Prefs.init(c); return Prefs.getString("embed_refused") == BuildConfig.VERSION_CODE.toString() }

    private fun user() = android.os.Process.myUid() / 100000
    private fun facts(c: Context) = "Android ${Build.VERSION.RELEASE} · ikinci ekran özelliği: ${if (declared(c)) "var" else "bildirilmemiş"} · kullanıcı ${user()}"

    internal fun connected(key: String?, s: IBinder): IBinder? {
        val want = token ?: return null
        if (key == null || !java.security.MessageDigest.isEqual(want.toByteArray(), key.toByteArray())) return null
        token = null
        runCatching { s.linkToDeath({ if (server === s) { server = null; states.forEach { (slot, f) -> if (f.value is State.Shown && !own.containsKey(slot)) f.value = State.Failed("Bağlantı koptu", retry = true) } } }, 0) }
            .onFailure { return null }
        server = s; ready?.countDown()
        return me
    }

    /** [fatal]: ikinci yol da ADB istediği için denenmez */
    private class Problem(val text: String, val fatal: Boolean, val retry: Boolean = false, val ask: Boolean = false)

    private fun connect(c: Context, step: (String) -> Unit): Problem? {
        if (onlyOwn) return Problem("Yardımcı atlandı (test)", false)
        if (server?.isBinderAlive == true) return null
        val key = java.util.UUID.randomUUID().toString().replace("-", "")
        val latch = CountDownLatch(1); ready = latch; token = key
        val command = "exec env CLASSPATH=${c.applicationInfo.sourceDir} app_process /system/bin ${EmbedServer::class.java.name} ${android.os.Process.myUid()} ${c.packageName}.embed $key 2>&1"
        val text = StringBuffer(); val end = java.util.concurrent.atomic.AtomicReference<Adb.R?>()
        val t0 = SystemClock.elapsedRealtime()
        // Bağlantı, yardımcı yaşadığı sürece bu iş parçacığında açık kalır
        Thread({ end.set(launch(c, command) { if (text.length < 4000) text.append(it) }) }, "gomulu-baglanti").apply { isDaemon = true }.start()
        while (!latch.await(500, TimeUnit.MILLISECONDS)) {
            val sec = (SystemClock.elapsedRealtime() - t0) / 1000
            when (end.get()) {
                Adb.R.Approval -> { token = null; return Problem("Araç ekranındaki ADB onayına izin verip yeniden deneyin.", true, ask = true) }
                Adb.R.Slow -> { token = null; return Problem(Adb.SLOW, true, retry = true) }
                Adb.R.Unreachable -> if (text.isEmpty()) { token = null; return Problem("Aracın ADB bağlantısı kapalı.", true) } else break
                is Adb.R.Out -> if (!latch.await(1, TimeUnit.SECONDS)) break else return null
                null -> Unit
            }
            if (sec * 1000 > START_MS) break
            step("Yardımcı başlatılıyor · $sec sn")
        }
        if (latch.count == 0L) return null
        token = null
        val sec = (SystemClock.elapsedRealtime() - t0) / 1000
        val log = (shell(c, "logcat -d -t 400 -s SKYA_EMBED:* AndroidRuntime:E 2>/dev/null | grep -v '^---' | tail -n 4") as? Adb.R.Out)?.text?.trim().orEmpty()
        return Problem("Yardımcı $sec sn'de başlamadı" + (if (end.get() != null) " (kapandı)" else "") + ": " + text.toString().replace(key, "…").trim().takeLast(400) + "\n" + log.replace(key, "…").take(300), false)
    }

    private fun send(code: Int, slot: String, oneWay: Boolean = false, fill: (Parcel) -> Unit = {}): String? {
        val s = server ?: return "Bağlantı yok"
        val a = Parcel.obtain(); val b = if (oneWay) null else Parcel.obtain()
        return try {
            a.writeString(slot); fill(a)
            if (!s.transact(code, a, b, if (oneWay) IBinder.FLAG_ONEWAY else 0)) "Yardımcı isteği kabul etmedi"
            else if (code == EmbedServer.OPEN || code == EmbedServer.ROUTE) { b!!.readException(); b.readString() } else ""
        } catch (e: Exception) { "Bağlantı koptu" } finally { a.recycle(); b?.recycle() }
    }

    private fun put(p: Parcel, w: Int, h: Int, dpi: Int, s: Surface?) {
        p.writeInt(w); p.writeInt(h); p.writeInt(dpi); p.writeInt(if (s != null) 1 else 0); s?.writeToParcel(p, 0)
    }

    /** Açılacak bileşen; "web:" ise o tarayıcının YouTube Music adresini açan ekranı */
    private fun target(c: Context, pkg: String): String? {
        if (!pkg.startsWith(WEB)) return AppRepo.resolve(c, pkg)?.flattenToString()
        if (EmbedText.direct(pkg.removePrefix(WEB))) AppRepo.resolve(c, pkg.removePrefix(WEB))?.let { return it.flattenToString() + EmbedText.WEB }
        val i = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://music.youtube.com")).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(pkg.removePrefix(WEB))
        return c.packageManager.resolveActivity(i, 0)?.activityInfo?.let { android.content.ComponentName(it.packageName, it.name).flattenToString() + EmbedText.WEB }
    }

    /** Yüzey hazır olduğunda çağrılır; uygulama zaten açıksa yalnızca görüntüsü geri gelir */
    fun show(context: Context, slot: String, pkg: String, w: Int, h: Int, dpi: Int, surface: Surface) {
        val c = context.applicationContext; val f = flow(slot)
        if (f.value !is State.Shown || opened[slot] != pkg) f.value = State.Starting()
        worker.execute {
            val component = target(c, pkg)
            val fresh = f.value !is State.Shown || opened[slot] != pkg
            opened[slot] = pkg
            if (fresh) { since[slot] = SystemClock.elapsedRealtime(); drawn.remove(slot) }
            // Tarayıcı ilk kez açılıyorsa beklenen şarkıyla açılır; ana sayfa boşuna yüklenmez
            val song = if (fresh && pkg.startsWith(WEB)) routes[slot]?.takeIf { it.pkg == pkg } else null
            f.value = when {
                Build.VERSION.SDK_INT != 28 -> State.Failed("Uygulamayı içeride gösterme yalnızca Android 9'da çalışır.")
                component == null -> State.Failed("Uygulama yüklü değil.")
                !surface.isValid -> return@execute
                own.containsKey(slot) -> openOwn(c, slot, component, song?.uri ?: "", w, h, dpi, surface)
                else -> {
                    if (server?.isBinderAlive != true || f.value !is State.Shown) com.arabaos.launcher.apps.Ram.autoClean(c, pkg.removePrefix(WEB))
                    val problem = connect(c) { f.value = State.Starting(it) }
                    if (problem == null) {
                        val error = send(EmbedServer.OPEN, slot) { it.writeString(component + (song?.uri ?: "")); put(it, w, h, dpi, surface) }
                        if (error.isNullOrEmpty()) State.Shown() else failed(c, error)
                    } else if (problem.fatal || carSlot(slot)) failed(c, problem.text.replaceFirst(": ", "\n")).copy(retry = problem.retry, ask = problem.ask) 
                    else {
                        android.util.Log.w("SKYA_EMBED", problem.text)
                        f.value = State.Starting("Yedek yöntem deneniyor")
                        openOwn(c, slot, component, song?.uri ?: "", w, h, dpi, surface).let { if (it is State.Failed) it.copy(detail = (it.detail + "\n" + problem.text).trim()) else it }
                    }
                }
            }
            val s = f.value
            if (s is State.Shown) { if (song != null) routes.remove(slot, song); pump(c, slot) }
            else if (s is State.Failed) routes[slot]?.let { r -> if (giveUp(s, SystemClock.elapsedRealtime() - r.at) && routes.remove(slot, r)) ui.post(r.onFail) }
        }
    }

    // ---- İçerideki Yandex'e rota, içerideki tarayıcıya şarkı ----
    private val ui by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
    /** Uygulamanın bu alanda açılmaya başladığı an ve ilk görüntüsünün geldiği an */
    private val since = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val drawn = java.util.concurrent.ConcurrentHashMap<String, Long>()
    /** Alana görüntü geldikçe çağrılır; yalnızca ilki tutulur */
    fun frame(slot: String) { if (!drawn.containsKey(slot)) drawn.putIfAbsent(slot, SystemClock.elapsedRealtime()) }

    /** Yeni açılan uygulama açılış ekranını geçmeden bağlantı kaybolabilir: ilk görüntüden 4 sn sonra, görüntü bilinmiyorsa 15 sn sonra gönderilir. 0: şimdi */
    internal fun waitMs(sinceOpen: Long, sinceDrawn: Long?): Long = if (sinceOpen >= 15_000 || (sinceDrawn ?: 0) >= 4_000) 0 else 700
    /** İçeride açılamayan uygulamanın rotası boşa beklemesin; tam ekranda açılır. Onay ya da kısa süreli yeniden deneme beklenirken tutulur. */
    internal fun giveUp(s: State.Failed, waited: Long) = !s.ask && (!s.retry || waited > 40_000)

    private fun pump(c: Context, slot: String) {
        val r = routes[slot] ?: return
        if (flow(slot).value !is State.Shown || opened[slot] != r.pkg) return
        val now = SystemClock.elapsedRealtime(); val wait = waitMs(now - (since[slot] ?: 0L), drawn[slot]?.let { now - it })
        if (wait > 0) ui.postDelayed({ worker.execute { pump(c, slot) } }, wait)
        else if (routes.remove(slot, r)) sendRoute(c, slot, r)
    }
    private class Route(val pkg: String, val uri: String, val onFail: () -> Unit) { val at = SystemClock.elapsedRealtime() }
    private val routes = java.util.concurrent.ConcurrentHashMap<String, Route>()

    /** Rotayı ya da ("web:" tarayıcısına) şarkıyı içerideki uygulamaya verir; uygulama henüz açılmadıysa açılınca gönderilir. Olmazsa [onFail] ana iş parçacığında çağrılır. */
    fun route(context: Context, slot: String, pkg: String, uri: String, onFail: () -> Unit) {
        val c = context.applicationContext; val r = Route(pkg, uri, onFail)
        if (!EmbedText.routeOk(pkg.removePrefix(WEB), uri, pkg.startsWith(WEB))) { onFail(); return }
        routes[slot] = r
        worker.execute { pump(c, slot) }
    }
    private val opened = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun sendRoute(c: Context, slot: String, r: Route) {
        val o = own[slot]
        val ok = if (o != null) (shell(c, if (r.pkg.startsWith(WEB)) EmbedText.song(user(), o.id, EmbedText.component(o.component), r.uri) else EmbedText.route(user(), o.id, r.pkg, r.uri)) as? Adb.R.Out)?.text?.let { "Starting" in it && "Error" !in it } == true
            else send(EmbedServer.ROUTE, slot) { it.writeString(r.uri) } == ""
        if (!ok) ui.post(r.onFail)
    }

    private fun failed(c: Context, error: String): State.Failed {
        if (error.startsWith(EmbedServer.REFUSED) && !declared(c)) { Prefs.init(c); Prefs.putString("embed_refused", BuildConfig.VERSION_CODE.toString()) }
        android.util.Log.w("SKYA_EMBED", "gömülemedi: $error · ${facts(c)}")
        return State.Failed(error.substringBefore('\n'), (error.substringAfter('\n', "") + "\n" + facts(c)).trim())
    }

    // ---- İkinci yol: sanal ekran SkyView'un kendisinde ----

    private class Own(val display: VirtualDisplay, val component: String, var touch: Boolean = false) { val id get() = display.display.displayId }
    private val own = java.util.concurrent.ConcurrentHashMap<String, Own>()

    private fun openOwn(c: Context, slot: String, component: String, song: String, w: Int, h: Int, dpi: Int, surface: Surface): State {
        own[slot]?.let { o ->
            if (o.component == component) { o.display.resize(w, h, dpi); o.display.surface = surface; return flow(slot).value.takeIf { it is State.Shown } ?: State.Shown(hint(o)) }
            own.remove(slot); o.display.release()
        }
        val web = component.endsWith(EmbedText.WEB); val name = component.removeSuffix(EmbedText.WEB); val pkg = name.substringBefore('/')
        val flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC or DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION or DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or
            256 // alan kapanınca uygulama ana ekrana atlamasın, kapansın
        val made = runCatching { c.getSystemService(DisplayManager::class.java).createVirtualDisplay("SkyView $slot", w, h, dpi, surface, flags) }
        val display = made.getOrNull() ?: return failed(c, "Sanal ekran açılamadı\n" + (made.exceptionOrNull()?.message ?: ""))
        val o = Own(display, component)
        fun text(cmd: String) = when (val r = shell(c, cmd)) { is Adb.R.Out -> r.text; Adb.R.Approval -> "ADB onayı yok"; Adb.R.Slow -> "yanıt gecikti"; Adb.R.Unreachable -> "ADB kapalı" }
        val page = EmbedText.page(component + song)
        var answer = ""; var stacks = ""
        // Tarayıcı ilk denemede kapatılmaz (oturumu yeni açılmış olabilir); ana ekrandaki kopyasında kalırsa kapatılıp yeniden açılır
        for (kill in if (EmbedText.vendor(pkg)) listOf(false) else if (web) listOf(false, true) else listOf(true)) {
            answer = text((if (kill) "am force-stop --user ${user()} $pkg; " else "") + EmbedText.start(user(), o.id, name, page) + " 2>&1").trim()
            for (i in 0 until 12) {
                Thread.sleep(600); stacks = text("am stack list")
                if (EmbedText.stackOf(stacks, pkg, o.id) >= 0) {
                    if (web) { Thread.sleep(2500); stacks = text("am stack list"); if (!EmbedText.only(stacks, pkg, o.id)) break }
                    o.touch = EmbedText.inputTakesDisplay(text("input 2>&1"))
                    own[slot] = o
                    android.util.Log.i("SKYA_EMBED", "yedek yöntemle açıldı, dokunma=${o.touch}")
                    return State.Shown(hint(o))
                }
            }
        }
        val at = EmbedText.displayOf(stacks, pkg)
        display.release()
        val why = if ("Error" in answer || "Exception" in answer) "Uygulama başlatılamadı" else if (at < 0) "Uygulama açıldıktan sonra kapandı" else if (web) EmbedText.ESCAPED else EmbedServer.REFUSED
        return failed(c, why + "\nekran ${o.id} istendi, uygulama " + (if (at < 0) "yok" else "ekran $at üzerinde") + " · " + answer.takeLast(400))
    }

    private fun hint(o: Own) = if (o.touch) "" else "Bu araçta içerideki uygulamaya dokunma iletilemiyor. Kullanmak için Tam ekran'a dokunun."

    private var downX = 0f; private var downY = 0f; private var downAt = 0L
    private fun touchOwn(c: Context, o: Own, e: MotionEvent) {
        if (!o.touch) return
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; downAt = e.eventTime }
            MotionEvent.ACTION_UP -> {
                val x0 = downX.toInt(); val y0 = downY.toInt(); val x = e.x.toInt(); val y = e.y.toInt(); val ms = (e.eventTime - downAt).coerceIn(50, 2000)
                val moved = Math.abs(x - x0) + Math.abs(y - y0) > 24
                val cmd = if (!moved && ms < 400) "input -d ${o.id} tap $x $y" else "input -d ${o.id} swipe $x0 $y0 ${if (moved) x else x0} ${if (moved) y else y0} $ms"
                fingers.execute { shell(c, cmd) }
            }
        }
    }

    /** Alan ekrandan kalkınca uygulama arkada sürer, yalnızca görüntüsü kesilir. Yüzey yok edilmeden önce biter. */
    fun hide(slot: String) { own[slot]?.let { it.display.surface = null; return }; if (server != null) send(EmbedServer.SURFACE, slot) { put(it, 0, 0, 0, null) } }
    fun touch(context: Context, slot: String, e: MotionEvent) {
        own[slot]?.let { touchOwn(context.applicationContext, it, e); return }
        if (e.actionMasked != MotionEvent.ACTION_MOVE) android.util.Log.i("SKYA_EMBED", "dokunma ${e.actionMasked} ${e.x.toInt()},${e.y.toInt()}")
        send(EmbedServer.TOUCH, slot, oneWay = true) { e.writeToParcel(it, 0) }
    }
    /** Gömülü alanı pencere odağı değişiminin dışında bırakır; boş dikdörtgen eski hâline döndürür */
    fun region(slot: String, window: IBinder?, r: android.graphics.Rect) {
        if (server == null || window == null) return
        send(EmbedServer.REGION, slot, oneWay = true) { it.writeStrongBinder(window); it.writeInt(r.left); it.writeInt(r.top); it.writeInt(r.width()); it.writeInt(r.height()) }
    }
    fun back(context: Context, slot: String) {
        val o = own[slot] ?: run { send(EmbedServer.BACK, slot, oneWay = true); return }
        if (o.touch) fingers.execute { shell(context.applicationContext, "input -d ${o.id} keyevent 4") }
    }
    fun close(slot: String) { routes.remove(slot); worker.execute { opened.remove(slot); own.remove(slot)?.display?.release() ?: send(EmbedServer.CLOSE, slot); flow(slot).value = State.Idle } }
}
