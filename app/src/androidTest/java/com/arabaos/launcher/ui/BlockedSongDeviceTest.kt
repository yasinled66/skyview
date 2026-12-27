package com.arabaos.launcher.ui

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.arabaos.launcher.MainActivity
import com.arabaos.launcher.media.MusicWeb
import com.arabaos.launcher.settings.DashboardMode
import com.arabaos.launcher.settings.SkyUi
import com.arabaos.launcher.update.CompanionApp
import org.junit.Test
import org.junit.runner.RunWith

/** YouTube oturum isteyince: seçenekler ekranda çıkmalı, aynı şarkı açılmalı, SkyView'da yarım oynatıcı kalmamalı. Ağ gerekmez. */
@RunWith(AndroidJUnit4::class)
class BlockedSongDeviceTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private fun wait(s: Int, ok: () -> Boolean): Boolean { repeat(s * 2) { if (ok()) return true; SystemClock.sleep(500) }; return ok() }
    private fun shows(text: String, n: AccessibilityNodeInfo? = inst.uiAutomation.rootInActiveWindow): Boolean =
        n != null && (n.text?.toString() == text || (0 until n.childCount).any { i -> n.getChild(i)?.let { shows(text, it) } == true })

    @Test fun blockedSongOpensElsewhere() {
        val a = inst.startActivitySync(Intent(inst.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        SystemClock.sleep(16000)
        val calls = mutableListOf<Intent>()
        val works = object : ContextWrapper(a) { override fun startActivity(intent: Intent) { calls.add(intent) } }
        val fails = object : ContextWrapper(a) { override fun startActivity(intent: Intent) { throw ActivityNotFoundException() } }
        try {
            inst.runOnMainSync { openMusicPane(a); MusicWeb.loadForTest(PAGE) }
            check(wait(20) { MusicWeb.state.value.let { it.blocked && it.blockedId == ID } }) { "state " + MusicWeb.state.value }
            check(MusicWeb.notice.value != null)
            for (t in BlockedSong.targets(a, ID, false)) check(wait(10) { shows(BlockedSong.label(a, t)) }) { "no button: " + BlockedSong.label(a, t) }

            inst.runOnMainSync {
                // Açılamazsa seçenekler kaybolmaz
                check(!BlockedSong.open(fails, BlockedSong.Target.App, ID, false))
                check(MusicWeb.started.value && MusicWeb.state.value.blocked)
                // Kurulum yolu tarayıcı açmaz
                check(BlockedSong.open(works, BlockedSong.Target.Install, ID, false))
                check(installRequest.value == CompanionApp.OPERA && calls.isEmpty())
                installRequest.value = null

                MediaNav.player = true
                check(BlockedSong.open(works, BlockedSong.Target.Browser("com.opera.browser"), ID, false))
                val call = calls.single()
                check(call.action == Intent.ACTION_VIEW && call.`package` == "com.opera.browser")
                check(call.dataString == "https://music.youtube.com/watch?v=$ID") { "address " + call.dataString }
                check(!MusicWeb.started.value && MusicWeb.current.value == null && !MusicWeb.state.value.blocked && MusicWeb.notice.value == null)
                check(!MediaNav.player && !MediaNav.nowPlaying)
            }
        } finally { inst.runOnMainSync { installRequest.value = null; MusicWeb.stop(); SkyUi.saveMode(DashboardMode.DRIVING); a.finish() } }
    }

    private companion object {
        const val ID = "9n3xmlI0vbE"
        /** YouTube'un oturum isteyen yanıtının aynısı, YouTube'dan bağımsız */
        const val PAGE = "<html><head><title>deneme</title></head><body><div id='movie_player'></div><video></video><script>" +
            "document.querySelector('#movie_player').getPlayerResponse=function(){return {playabilityStatus:{status:'LOGIN_REQUIRED'},videoDetails:{videoId:'$ID'}}}</script></body></html>"
    }
}
