package com.arabaos.launcher.ui

import android.content.ContextWrapper
import android.content.Intent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.arabaos.launcher.telemetry.DashboardLayout
import com.arabaos.launcher.telemetry.DataStatus
import com.arabaos.launcher.update.CompanionApp
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MusicLaunchTest {
    @Test fun missingAppsOfferInstallWithoutLaunchingBrowser() {
        val inst = InstrumentationRegistry.getInstrumentation()
        var started = false
        val context = object : ContextWrapper(inst.targetContext) {
            override fun startActivity(intent: Intent) { started = true }
        }
        inst.runOnMainSync {
            try {
                openYouTubeMusic(context)
                check(installRequest.value == CompanionApp.MUSIC)
                for (app in listOf(CompanionApp.NAVI, CompanionApp.MAPS)) {
                    check(openExternalRoute(context, "Pendik", 40.88, 29.23, checkNotNull(app.navKey)))
                    check(installRequest.value == app)
                }
                check(!started)
                check(!openExternalRoute(context, "Pendik", 40.88, 29.23, "skyayca"))
            } finally { installRequest.value = null }
        }
        check(CompanionApp.MAPS.supports(listOf("armeabi-v7a")))
        check(!CompanionApp.NAVI.supports(listOf("armeabi-v7a")))
        check(CompanionApp.MUSIC.supports(listOf("arm64-v8a")))
    }

    @Test fun boundIconsLaunchExplicitlyAndPersist() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val calls = mutableListOf<Intent>()
        val context = object : ContextWrapper(inst.targetContext) {
            override fun startActivity(intent: Intent) { calls.add(intent) }
        }
        val apps = kotlinx.coroutines.runBlocking {
            com.arabaos.launcher.apps.AppRepo.load(context, allIcons = true)
        }
        val settings = apps.first { it.packageName == "com.android.settings" }
        inst.runOnMainSync {
            for (slot in Shortcut.values()) {
                try {
                    slot.bind(context, settings)
                    check(slot.chosen(context) == settings.component)
                    calls.clear()
                    slot.open(context)
                    val call = calls.single()
                    check(call.action == Intent.ACTION_MAIN)
                    check(call.component == settings.component && call.data == null)
                    check(call.hasCategory(Intent.CATEGORY_LAUNCHER))
                    check(call.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
                } finally {
                    slot.bind(context, null)
                }
                check(slot.chosen(context) == null)
            }
        }
    }

    @Test fun welcomeVideoDecodes() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val media = android.media.MediaMetadataRetriever()
        try {
            ctx.resources.openRawResourceFd(com.arabaos.launcher.R.raw.skywell_welcome).use {
                media.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            check(media.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong() in 9900L..10100L)
            check(media.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH) == "854")
            check(media.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT) == "480")
            checkNotNull(media.getFrameAtTime(2000000L))
            checkNotNull(media.getFrameAtTime(9000000L, android.media.MediaMetadataRetriever.OPTION_CLOSEST))
        } finally { media.release() }
    }

    @Test fun panelAndNavigationArt() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        for (model in listOf("suv", "sedan")) {
            val side = VehicleArt.bitmap(ctx, model, false)
            val top = VehicleArt.bitmap(ctx, model, true, true)
            check(side.width > side.height && top.height > top.width)
            check(android.graphics.Color.alpha(top.getPixel(top.width/2, top.height/2)) > 200)
            check(android.graphics.Color.alpha(top.getPixel(0, 0)) < 30)
        }
    }

    @Test fun noSimulatedOrContradictoryGear() {
        for (status in DataStatus.values()) {
            if (status != DataStatus.LIVE) check(DashboardLayout.displayGear("P", status, 0) == null)
        }
        check(DashboardLayout.displayGear("P", DataStatus.LIVE, 25) == null)
        check(DashboardLayout.displayGear("P", DataStatus.LIVE, 0) == "P")
        check(DashboardLayout.displayGear("D", DataStatus.LIVE, 25) == "D")
    }
}
