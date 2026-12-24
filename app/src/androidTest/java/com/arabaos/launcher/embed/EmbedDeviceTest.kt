package com.arabaos.launcher.embed

import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.arabaos.launcher.MainActivity
import com.arabaos.launcher.settings.DashboardMode
import com.arabaos.launcher.settings.SkyUi
import org.junit.Test
import org.junit.runner.RunWith

/** Gerçek bir uygulama (Ayarlar) SkyView'un harita alanında açılır, dokunulur, gizlenir, geri gelir ve kapatılır. */
@RunWith(AndroidJUnit4::class)
class EmbedDeviceTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = "com.android.settings"
    private fun run(c: String) = android.os.ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand(c)).use { String(it.readBytes()) }
    private fun shot(n: String) { inst.uiAutomation.takeScreenshot()?.let { b -> java.io.File(inst.targetContext.getExternalFilesDir(null), "$n.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } } }
    private fun wait(s: Int, ok: () -> Boolean): Boolean { repeat(s * 2) { if (ok()) return true; SystemClock.sleep(500) }; return ok() }
    private fun line(pkg: String): String { val l = run("am stack list").lines(); val i = l.indexOfFirst { it.trim().startsWith("taskId=") && ": $pkg/" in it }; return if (i < 0) "" else l.take(i).last { it.startsWith("Stack id=") } + l[i] }

    /** Özelliği bildirmeyen araç: yine denenir, olmazsa nedeni yazılır ve bir daha denenmez. Özellik açıkken atlanır. */
    @Test fun saysWhyWhenTheCarRefuses() {
        if (Embed.declared(inst.targetContext)) return
        val adb = FakeAdb(inst)
        val a = inst.startActivitySync(Intent(inst.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        try {
            check(Embed.usable(inst.targetContext)) { "not tried" }
            SystemClock.sleep(16000)
            inst.runOnMainSync { SkyUi.embeddedNav = app; SkyUi.saveMode(DashboardMode.NAVIGATION) }
            check(wait(70) { Embed.state(Embed.NAV).value.let { it is Embed.State.Shown || it is Embed.State.Failed } })
            val s = Embed.state(Embed.NAV).value
            Log.i("SKYA_MUSIC", "refused " + s)
            check(s is Embed.State.Failed && s.why == EmbedServer.REFUSED && "ekran 0" in s.detail) { s.toString() }
            check(!Embed.usable(inst.targetContext)) { "would try again" }
        } finally { inst.runOnMainSync { SkyUi.embeddedNav = null; SkyUi.saveMode(DashboardMode.DRIVING); a.finish() }; adb.close() }
    }

    private fun find(v: android.view.View): android.view.View? = when {
        v is android.view.SurfaceView && v.isShown || v is android.view.TextureView && v.isShown -> v
        v is android.view.ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
        else -> null
    }

    @Test fun realAppRunsInsideSkyView() {
        check(Embed.declared(inst.targetContext)) { "feature missing" }
        // Yanlış anahtar reddedilmeli
        check(Embed.connected("yanlis", android.os.Binder()) == null)
        val adb = FakeAdb(inst)
        val a = inst.startActivitySync(Intent(inst.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        try {
            SystemClock.sleep(16000)
            inst.runOnMainSync { SkyUi.embeddedNav = app; SkyUi.saveMode(DashboardMode.NAVIGATION) }
            check(wait(70) { Embed.state(Embed.NAV).value.let { it is Embed.State.Shown || it is Embed.State.Failed } })
            Log.i("SKYA_MUSIC", "embed " + Embed.state(Embed.NAV).value)
            check(Embed.state(Embed.NAV).value is Embed.State.Shown) { Embed.state(Embed.NAV).value.toString() }
            SystemClock.sleep(4000); shot("e1")
            val at = line(app); check("displayId=0" !in at && "displayId=" in at) { at }
            check("displayId=0" in line("com.arabaos.launcher") && "visible=true" in line("com.arabaos.launcher")) { line("com.arabaos.launcher") }
            // Parmakla dokunur gibi: listedeki bir satıra gerçek dokunuş
            val home = "topActivity=ComponentInfo{com.android.settings/com.android.settings.Settings}"
            // Yerler gömülü alanın ekrandaki yerinden bulunur; ekran boyutu değişince de doğru yere dokunur
            val pane = IntArray(2)
            inst.runOnMainSync { find(a.window.decorView)!!.getLocationOnScreen(pane) }
            // Üstteki "Bağlı cihazlar" satırı, Bluetooth'u olmayan emülatörde Ayarlar'ı çökertir: "Ağ" satırına dokunulur. Yeri, üstteki öneri kartına göre 300 ya da 350
            var taps = 0
            while (taps < 4 && home in line(app)) { taps++; run("input tap ${pane[0] + 60} ${pane[1] + if (taps % 2 == 1) 300 else 350}"); if (!wait(4) { home !in line(app) }) { shot("bad$taps"); Log.i("SKYA_MUSIC", "tap $taps missed, pane ${pane[0]},${pane[1]}"); run("dumpsys input").lines().filter { l -> "TouchStates" in l || "down=" in l || "Focused" in l || "displayId=" in l && "touchableRegion" in l }.take(24).forEach { l -> Log.i("SKYA_MUSIC", "in " + l.trim().take(300)) } } }
            Log.i("SKYA_MUSIC", "taps=$taps"); SystemClock.sleep(1000); shot("e2")
            Log.i("SKYA_MUSIC", "after tap " + line(app))
            check("topActivity=ComponentInfo{com.android.settings/com.android.settings.Settings}" !in line(app)) { "tap did not reach the app: " + line(app) }
            run("input tap ${pane[0] + 30} ${pane[1] - 18}") // SkyView'daki "Geri" düğmesi
            check(wait(8) { "topActivity=ComponentInfo{com.android.settings/com.android.settings.Settings}" in line(app) }) { "back " + line(app) }
            inst.runOnMainSync { SkyUi.saveMode(DashboardMode.MULTIMEDIA) }; SystemClock.sleep(3000)
            check("displayId=0" !in line(app) && line(app).isNotEmpty()) { "left its display " + line(app) }
            inst.runOnMainSync { SkyUi.saveMode(DashboardMode.NAVIGATION) }; SystemClock.sleep(4000); shot("e3")
            check(Embed.state(Embed.NAV).value is Embed.State.Shown)
            inst.runOnMainSync { Embed.close(Embed.NAV); SkyUi.embeddedNav = null }
            check(wait(8) { line(app).isEmpty() || "displayId=0" !in line(app) }) { "jumped to the main screen " + line(app) }
            Log.i("SKYA_MUSIC", "embed ok")
        } finally { inst.runOnMainSync { SkyUi.embeddedNav = null; SkyUi.saveMode(DashboardMode.DRIVING); a.finish() }; adb.close() }
    }

    /** Yardımcı başlamazsa kullanılan yol: ekranı SkyView açar, uygulama ADB ile o ekranda başlar */
    @Test fun ownDisplayWorksWithoutHelper() {
        check(Embed.declared(inst.targetContext)) { "feature missing" }
        val adb = FakeAdb(inst); Embed.onlyOwn = true
        val a = inst.startActivitySync(Intent(inst.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        try {
            SystemClock.sleep(8000)
            inst.runOnMainSync { SkyUi.embeddedNav = app; SkyUi.saveMode(DashboardMode.NAVIGATION) }
            check(wait(70) { Embed.state(Embed.NAV).value.let { it is Embed.State.Shown || it is Embed.State.Failed } })
            val s = Embed.state(Embed.NAV).value; Log.i("SKYA_MUSIC", "own " + s)
            check(s is Embed.State.Shown) { s.toString() }
            SystemClock.sleep(4000); shot("e4")
            check("displayId=0" !in line(app) && "displayId=" in line(app)) { line(app) }
            inst.runOnMainSync { Embed.close(Embed.NAV); SkyUi.embeddedNav = null }
            check(wait(8) { line(app).isEmpty() || "displayId=0" !in line(app) }) { "jumped to the main screen " + line(app) }
        } finally { Embed.onlyOwn = false; inst.runOnMainSync { SkyUi.embeddedNav = null; SkyUi.saveMode(DashboardMode.DRIVING); a.finish() }; adb.close() }
    }
}
