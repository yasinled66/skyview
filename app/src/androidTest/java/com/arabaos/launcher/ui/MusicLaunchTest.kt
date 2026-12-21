package com.arabaos.launcher.ui

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MusicLaunchTest {
    @Test fun carWithoutBrowserOrNativeMusicApp() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val context = object : ContextWrapper(inst.targetContext) {
            override fun startActivity(intent: Intent) {
                if (intent.component?.className != WebPlayerActivity::class.java.name)
                    throw ActivityNotFoundException()
                check(intent.getStringExtra("url") == "https://music.youtube.com/")
                super.startActivity(intent)
            }
        }
        val monitor = inst.addMonitor(WebPlayerActivity::class.java.name, null, false)
        try {
            inst.runOnMainSync { openYouTubeMusic(context) }
            val player = checkNotNull(inst.waitForMonitorWithTimeout(monitor, 15000))
            inst.waitForIdleSync()
            inst.runOnMainSync {
                check(!player.isFinishing)
                check(android.webkit.WebView.getCurrentWebViewPackage() != null)
                player.finish()
            }
        } finally {
            inst.removeMonitor(monitor)
        }
    }
}
