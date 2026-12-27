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
            js("(function(){var e=document.querySelector('ytmusic-responsive-list-item-renderer ytmusic-play-button-renderer,ytmusic-two-row-item-renderer ytmusic-play-button-renderer');if(e)e.click()})()")
            wait(25) { MusicWeb.state.value.let { it.blocked || it.positionMs > 1500 } }
            note("real site " + MusicWeb.state.value + " notice=" + MusicWeb.notice.value); shot("m2")

            // Denetimler: aynı öğe adlarıyla, YouTube'dan bağımsız deneme sayfası
            inst.runOnMainSync { MusicWeb.loadForTest(PAGE) }
            check(wait(15) { MusicWeb.state.value.let { it.ready && it.title == "Deneme 1" && it.artist == "Sanatçı" && !it.blocked } }) { "state " + MusicWeb.state.value }
            check(MusicWeb.notice.value == null)
            inst.runOnMainSync { check(MusicWeb.play()) }
            check(wait(10) { MusicWeb.state.value.let { it.playing && it.positionMs > 1000 } }) { "play " + MusicWeb.state.value }
            shot("m3")
            inst.runOnMainSync { SkyUi.saveMode(DashboardMode.NAVIGATION) }
            SystemClock.sleep(1500); val p = MusicWeb.state.value.positionMs; SystemClock.sleep(5000)
            check(MusicWeb.state.value.let { it.playing && it.positionMs > p + 2000 }) { "stopped on the map " + p + " " + MusicWeb.state.value }
            shot("m4")
            inst.runOnMainSync { MusicWeb.pause() }; check(wait(6) { !MusicWeb.state.value.playing }) { "pause" }
            inst.runOnMainSync { MusicWeb.next() }; check(wait(6) { MusicWeb.state.value.title == "Deneme 2" }) { "next" }
            inst.runOnMainSync { MusicWeb.previous() }; check(wait(6) { MusicWeb.state.value.title == "Deneme 1" }) { "previous" }
            inst.runOnMainSync { SkyUi.saveMode(DashboardMode.MULTIMEDIA) }; SystemClock.sleep(2000)
            check(js("document.title") == "\"deneme\"") { "player lost after returning" }
            note("controls ok")
        } finally { inst.runOnMainSync { MusicWeb.stop(); SkyUi.saveMode(DashboardMode.DRIVING); a.finish() } }
    }

    private companion object {
        /** 60 saniyelik sessiz ses; düğmeler parça adını değiştirir */
        const val PAGE = "<html><head><title>deneme</title></head><body><video></video><ytmusic-player-bar><span class='title'>Deneme 1</span>" +
            "<span class='byline'>Sanatçı • Albüm</span><button class='previous-button'>o</button><button class='next-button'>s</button></ytmusic-player-bar><script>" +
            "var n=1;function g(d){n+=d;document.querySelector('.title').textContent='Deneme '+n}" +
            "document.querySelector('.next-button').onclick=function(){g(1)};document.querySelector('.previous-button').onclick=function(){g(-1)};" +
            "var r=8000,c=r*60,b=new ArrayBuffer(44+c),v=new DataView(b);function w(o,t){for(var i=0;i<t.length;i++)v.setUint8(o+i,t.charCodeAt(i))}" +
            "w(0,'RIFF');v.setUint32(4,36+c,true);w(8,'WAVEfmt ');v.setUint32(16,16,true);v.setUint16(20,1,true);v.setUint16(22,1,true);" +
            "v.setUint32(24,r,true);v.setUint32(28,r,true);v.setUint16(32,1,true);v.setUint16(34,8,true);w(36,'data');v.setUint32(40,c,true);" +
            "for(var i=0;i<c;i++)v.setUint8(44+i,128);document.querySelector('video').src=URL.createObjectURL(new Blob([b],{type:'audio/wav'}));</script></body></html>"
    }
}
