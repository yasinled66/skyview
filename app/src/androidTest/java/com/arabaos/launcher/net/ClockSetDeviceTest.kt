package com.arabaos.launcher.net

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Android 9'un kendi kabuğu saat dilimi ve saat komutlarını kabul ediyor mu? */
@RunWith(AndroidJUnit4::class)
class ClockSetDeviceTest {
    @Test fun changesZoneAndTime() {
        val inst = InstrumentationRegistry.getInstrumentation()
        fun run(command: String): String = android.os.ParcelFileDescriptor.AutoCloseInputStream(
            inst.uiAutomation.executeShellCommand(command)).use { String(it.readBytes()) }
        val zone = run("getprop persist.sys.timezone").trim()
        val start = System.currentTimeMillis(); val at = SystemClock.elapsedRealtime()
        fun real() = start + SystemClock.elapsedRealtime() - at
        try {
            assertEquals("Saat dilimi değiştirildi.", ClockSet.setZone(ClockSet.zoneFor(5), ::run))
            assertEquals("Saat dilimi değiştirildi.", ClockSet.setZone(ClockSet.TURKEY, ::run))
            assertEquals("Saat ayarlandı.", ClockSet.setTime(start + 3_600_000L, start, ::run))
        } finally {
            run("cmd alarm set-time ${real()}")
            if (zone.isNotEmpty()) run("cmd alarm set-timezone $zone")
        }
    }
}
