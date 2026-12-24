package com.arabaos.launcher.ui

import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.arabaos.launcher.MainActivity
import com.arabaos.launcher.media.MusicWeb
import com.arabaos.launcher.settings.DashboardMode
import com.arabaos.launcher.settings.SkyUi
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Oynatıcı SkyView ekranının içinde açılmalı. Çalma sonucu ağa bağlıdır; kayda yazılır. */
@RunWith(AndroidJUnit4::class)
class MusicPaneTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private fun js(code: String): String? {
        val done = CountDownLatch(1); var out: String? = null
        inst.runOnMainSync { MusicWeb.evaluate(code) { out = it; done.countDown() } }
        done.await(10, TimeUnit.SECONDS); return out
    }
    private fun shot(name: String) {
        val b = inst.uiAutomation.takeScreenshot() ?: return
        java.io.File(inst.targetContext.getExternalFilesDir(null), "$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun wait(s: Int, ok: () -> Boolean): Boolean { repeat(s * 2) { if (ok()) return true; SystemClock.sleep(500) }; return ok() }
    private fun note(m: String) { Log.i("SKYA_MUSIC", m) }

    @Test fun opensInsideTheMediaArea() {
        val a = inst.startActivitySync(Intent(inst.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        SystemClock.sleep(16000)
        try {
            inst.runOnMainSync { SkyUi.saveMode(DashboardMode.MULTIMEDIA) }
            SystemClock.sleep(2000); shot("m0")
            inst.runOnMainSync { openMusicPane(a) }
            check(MusicWeb.started.value && SkyUi.mode == DashboardMode.MULTIMEDIA)
            check(wait(60) { js("!!document.querySelector('ytmusic-app')") == "true" }) { "player page not loaded: " + MusicWeb.notice.value }
            SystemClock.sleep(8000); shot("m1")
            note("click " + js("(function(){var e=document.querySelector('ytmusic-responsive-list-item-renderer ytmusic-play-button-renderer,ytmusic-two-row-item-renderer ytmusic-play-button-renderer');if(!e)return 'none';e.click();return 'ok'})()"))
            val playing = wait(40) { MusicWeb.state.value.let { it.playing && it.positionMs > 1500 } }
            note("playing=$playing " + MusicWeb.state.value); shot("m2")
            if (playing) {
                val first = MusicWeb.state.value.title
                inst.runOnMainSync { SkyUi.saveMode(DashboardMode.NAVIGATION) }
                val p = MusicWeb.state.value.positionMs; SystemClock.sleep(5000)
                note("on map playing=" + MusicWeb.state.value.playing + " moved=" + (MusicWeb.state.value.positionMs - p)); shot("m3")
                inst.runOnMainSync { MusicWeb.pause() }; note("pause=" + wait(6) { !MusicWeb.state.value.playing })
                inst.runOnMainSync { MusicWeb.play() }; note("resume=" + wait(6) { MusicWeb.state.value.playing })
                inst.runOnMainSync { MusicWeb.next() }; note("next=" + wait(15) { MusicWeb.state.value.title.let { it != null && it != first } } + " " + MusicWeb.state.value.title)
                inst.runOnMainSync { SkyUi.saveMode(DashboardMode.MULTIMEDIA) }; SystemClock.sleep(3000); shot("m4")
            }
        } finally { inst.runOnMainSync { MusicWeb.stop(); SkyUi.saveMode(DashboardMode.DRIVING); a.finish() } }
    }
}
