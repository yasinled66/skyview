package com.arabaos.launcher.embed

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.arabaos.launcher.MainActivity
import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.media.MediaPackages
import com.arabaos.launcher.settings.DashboardMode
import com.arabaos.launcher.settings.SkyUi
import com.arabaos.launcher.ui.MediaNav
import com.arabaos.launcher.ui.MusicBrowser
import com.arabaos.launcher.ui.openMusicPane
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Kullanıcının araçtaki yolu, emülatördeki gerçek Chrome ile: tarayıcı önce tam ekran açılır (oturum açma), sonra YT Music'e dokununca
 * aynı tarayıcı SkyView'un içine gelir ve seçilen şarkı ona gider. Burada Google hesabı yoktur; oturum denenmez.
 */
@RunWith(AndroidJUnit4::class)
class BrowserEmbedDeviceTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val chrome = "com.android.chrome"
    private fun run(c: String) = android.os.ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand(c)).use { String(it.readBytes()) }
    private fun shot(n: String) { inst.uiAutomation.takeScreenshot()?.let { b -> java.io.File(inst.targetContext.getExternalFilesDir(null), "$n.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } } }
    private fun wait(s: Int, ok: () -> Boolean): Boolean { repeat(s * 2) { if (ok()) return true; SystemClock.sleep(500) }; return ok() }
    private fun facts() = Embed.state(Embed.MUSIC).value.toString() + "\n" + run("am stack list") + run("logcat -d -s SKYA_EMBED ActivityManager:I").lines().filter { "SKYA_EMBED" in it || "START u0" in it && "chrome" in it }.takeLast(25).joinToString("\n")
    private fun display() = EmbedText.displayOf(run("am stack list"), chrome)

    @Test fun signedInBrowserComesInside() {
        val c = inst.targetContext
        check(chrome in MusicBrowser.installed(c)) { "no Chrome: " + MusicBrowser.installed(c) }
        val adb = FakeAdb(inst)
        val a = inst.startActivitySync(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        try {
            SystemClock.sleep(16000)
            a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://music.youtube.com")).setPackage(chrome).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            check(wait(20) { display() == 0 }) { "Chrome did not open full screen " + display() }
            SystemClock.sleep(4000); shot("b1")
            inst.runOnMainSync { MusicBrowser.markUsed(chrome) }
            a.startActivity(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
            SystemClock.sleep(3000)

            inst.runOnMainSync { openMusicPane(a) }
            check(MediaNav.account) { "signed-in session was not chosen" }
            check(wait(80) { Embed.state(Embed.MUSIC).value.let { it is Embed.State.Shown || it is Embed.State.Failed } })
            Log.i("SKYA_MUSIC", "browser " + Embed.state(Embed.MUSIC).value + " display " + display())
            check(Embed.state(Embed.MUSIC).value is Embed.State.Shown) { facts() }
            SystemClock.sleep(3000); check(display() > 0) { "Chrome is not inside: " + facts() }
            SystemClock.sleep(8000); shot("b2")

            // Örnek izleme adresi aynı panelde kalmalı. Geçersiz kimlikle içerik oynatılmaz.
            var failed = false
            val testUri = "https://music.youtube.com/watch?v=SKY_TEST_01"
            check(EmbedText.songOk(testUri))
            inst.runOnMainSync { Embed.route(c, Embed.MUSIC, Embed.WEB + chrome, testUri) { failed = true } }
            SystemClock.sleep(20000); shot("b3")
            check(!failed) { "song was refused" }
            check(display() > 0) { "song left the pane: " + facts() }
            Log.i("SKYA_MUSIC", "browser ok")
        } finally {
            inst.runOnMainSync {
                Embed.close(Embed.MUSIC); Prefs.putString("music_browser_pkg", ""); MediaPackages.musicBrowser = null
                MediaNav.show(youtube = false, player = false); SkyUi.saveMode(DashboardMode.DRIVING); a.finish()
            }
            run("am force-stop $chrome"); adb.close()
        }
    }
}
