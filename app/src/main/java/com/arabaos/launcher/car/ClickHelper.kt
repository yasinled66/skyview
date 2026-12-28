package com.arabaos.launcher.car

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Tıklama yardımcısı (Erişilebilirlik hizmeti). Aracın kendi ekranında, kullanıcının basacağı
 * düğmeye onun yerine basar: önce ekranı açar, sonra yazısı eşleşen düğmeyi bulup tıklar.
 * Bulamazsa ekrandaki yazıları kaydeder (düğmenin gerçek adını öğrenmek için).
 * Kullanıcı bunu Ayarlar > Erişilebilirlik'ten kendisi açar.
 */
class ClickHelper : AccessibilityService() {
    override fun onServiceConnected() { instance = this }
    override fun onDestroy() { if (instance === this) instance = null; super.onDestroy() }
    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val job = pending ?: return
        if (android.os.SystemClock.elapsedRealtime() > job.deadline) { finish(job, null); return }
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() == packageName) return
        val target = find(root, job.labels) ?: return
        var n: AccessibilityNodeInfo? = target
        while (n != null && !n.isClickable) n = n.parent
        if ((n ?: target).performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            // Anahtar düğmeyse (ör. 220 V priz) basıldıktan sonra gerçek açık/kapalı durumunu ekrandan oku
            job.onState?.let { cb ->
                Handler(Looper.getMainLooper()).postDelayed({
                    val r = rootInActiveWindow
                    cb(r?.let { find(it, job.labels) }?.let { checkedNear(it) })
                }, 700)
            }
            finish(job, target.text?.toString() ?: target.contentDescription?.toString() ?: "?")
        }
    }

    /** Düğmenin kendisi, üstü ya da kardeşlerinden işaretlenebilir (switch/checkbox) olanın durumu; yoksa null */
    private fun checkedNear(node: AccessibilityNodeInfo): Boolean? {
        if (node.isCheckable) return node.isChecked
        var p: AccessibilityNodeInfo? = node.parent
        repeat(3) {
            val q = p ?: return null
            if (q.isCheckable) return q.isChecked
            for (i in 0 until q.childCount) q.getChild(i)?.let { c -> if (c.isCheckable) return c.isChecked }
            p = q.parent
        }
        return null
    }

    /** Etiketler öncelik sırasıyla aranır: listedeki ilk etiketin düğmesi önce seçilir */
    private fun find(node: AccessibilityNodeInfo, labels: List<Regex>): AccessibilityNodeInfo? {
        for (l in labels) findOne(node, l)?.let { return it }
        return null
    }

    private fun findOne(node: AccessibilityNodeInfo, label: Regex): AccessibilityNodeInfo? {
        val t = (node.text ?: node.contentDescription)?.toString()?.trim().orEmpty()
        if (t.isNotEmpty() && label.matches(t)) return node
        for (i in 0 until node.childCount) node.getChild(i)?.let { c -> findOne(c, label)?.let { return it } }
        return null
    }

    private fun texts(node: AccessibilityNodeInfo?, out: MutableList<String>) {
        node ?: return
        (node.text ?: node.contentDescription)?.toString()?.trim()?.takeIf { it.isNotEmpty() && it.length < 40 }?.let { out += it }
        for (i in 0 until node.childCount) texts(node.getChild(i), out)
    }

    private fun finish(job: Job, clicked: String?) {
        pending = null
        if (clicked != null) {
            CarBridge.say("${job.title}: aracın ekranında \"$clicked\" düğmesine basıldı")
            job.onPressed?.invoke()
            // Basıldıktan sonra SkyView'a geri dön
            Handler(Looper.getMainLooper()).postDelayed({
                packageManager.getLaunchIntentForPackage(packageName)?.let { runCatching { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)) } }
            }, 1_200)
        } else {
            val seen = mutableListOf<String>(); texts(rootInActiveWindow, seen)
            lastScreen.value = "${job.title} için düğme bulunamadı. Ekrandaki yazılar: " + seen.distinct().take(60).joinToString(" | ")
            CarBridge.say("${job.title}: düğme bulunamadı. Aracın ekranı açık, oradan basabilirsiniz; yazılar Teşhis'e kaydedildi")
        }
    }

    private data class Job(val title: String, val labels: List<Regex>, val deadline: Long, val onState: ((Boolean?) -> Unit)? = null, val onPressed: (() -> Unit)? = null)

    companion object {
        @Volatile private var instance: ClickHelper? = null
        @Volatile private var pending: Job? = null
        /** Son başarısız denemede görülen ekran yazıları (Araç ekranında gösterilir) */
        val lastScreen = MutableStateFlow<String?>(null)
        val screenText: StateFlow<String?> = lastScreen

        val enabled get() = instance != null

        /** Ekran şu an gerçekten ikiye bölünmüş mü (ayırıcı çizgi penceresi var mı) */
        fun isSplit(): Boolean = runCatching {
            instance?.windows?.any { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER } == true
        }.getOrDefault(false)
        // Check only the two requested packages. No text, window contents or identifiers are retained.
        fun foregroundIs(pkg: String): Boolean = runCatching {
            instance?.rootInActiveWindow?.packageName?.toString() == pkg
        }.getOrDefault(false)

        fun showsPair(first: String, second: String): Boolean = runCatching {
            val windows = instance?.windows ?: return false
            if (windows.none { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER }) return false
            var firstShown = false
            var secondShown = false
            for (w in windows) {
                if (w.type != android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION) continue
                when (w.root?.packageName?.toString()) {
                    first -> firstShown = true
                    second -> secondShown = true
                }
            }
            firstShown && secondShown
        }.getOrDefault(false)

        fun toggleSplit(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN) == true

        /** Ekranı açar ve yazısı labels'tan birine uyan düğmeye basar. Hizmet kapalıysa ayarını açar. */
        fun press(context: Context, title: String, open: Intent, labels: List<String>, onState: ((Boolean?) -> Unit)? = null, onPressed: (() -> Unit)? = null): Boolean {
            if (instance == null) {
                CarBridge.say("Önce Erişilebilirlik'te \"SkyView tıklama yardımcısı\"nı açın, sonra tekrar basın")
                runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                return false
            }
            val job = Job(title, labels.map { Regex(it, RegexOption.IGNORE_CASE) }, android.os.SystemClock.elapsedRealtime() + 7_000, onState, onPressed)
            pending = job
            if (runCatching { context.startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isFailure) {
                pending = null; CarBridge.say("$title: aracın ekranı açılamadı"); return false
            }
            // Ekran açıldıktan sonra olay gelmezse de bir kez dene, süre dolunca yazıları kaydet
            Handler(Looper.getMainLooper()).postDelayed({ instance?.onAccessibilityEvent(null) }, 1_500)
            Handler(Looper.getMainLooper()).postDelayed({ if (pending === job) instance?.finish(job, null) }, 7_200)
            return true
        }
    }
}
