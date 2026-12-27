package com.arabaos.launcher.net

import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.arabaos.launcher.car.Adb
import com.arabaos.launcher.data.Prefs
import org.junit.Test
import org.junit.runner.RunWith

/** Android 9'un kendi kabuğuyla saat 2022'ye alınır; ClockFix iki kez geri düzeltmelidir. */
@RunWith(AndroidJUnit4::class)
class ClockFixDeviceTest {
    @Test fun returnsFrom2022() {
        val inst = InstrumentationRegistry.getInstrumentation()
        fun run(command: String) = android.os.ParcelFileDescriptor.AutoCloseInputStream(
            inst.uiAutomation.executeShellCommand(command)).use { String(it.readBytes()) }
        val start = System.currentTimeMillis(); val at = SystemClock.elapsedRealtime()
        fun real() = start + SystemClock.elapsedRealtime() - at
        fun fix() = Location(LocationManager.GPS_PROVIDER).apply { time = real(); elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos() }
        fun rewind() { run("cmd alarm set-time 1655000000000"); SystemClock.sleep(500); check(SafeTime.systemWrong()) }
        fun awaitFixed(ms: Long): Boolean {
            val end = SystemClock.elapsedRealtime() + ms
            while (SystemClock.elapsedRealtime() < end) {
                SafeTime.update(fix()); SystemClock.sleep(500)
                if (!SafeTime.systemWrong()) return true
            }
            return false
        }
        val original = ClockFix.shell
        ClockFix.shell = { _, command -> Adb.R.Out(run(command)) }
        try {
            ClockFix.init(inst.targetContext)
            ClockFix.set(false)
            rewind()
            check(!awaitFixed(3000)) { "changed the clock while switched off" }
            ClockFix.set(true)
            check(awaitFixed(5000)) { "clock not repaired" }
            check(Math.abs(System.currentTimeMillis() - real()) < 5000)
            rewind()
            check(awaitFixed(40000)) { "second rewind not repaired" }
        } finally {
            ClockFix.set(false); ClockFix.shell = original
            run("cmd alarm set-time ${real()}")
        }
    }

    /** GPS yokken (garaj) internet saatiyle düzelir; ayara hiç dokunulmadıysa açıktır */
    @Test fun repairsWithoutGpsByDefault() {
        val inst = InstrumentationRegistry.getInstrumentation()
        fun run(command: String) = android.os.ParcelFileDescriptor.AutoCloseInputStream(
            inst.uiAutomation.executeShellCommand(command)).use { String(it.readBytes()) }
        val start = System.currentTimeMillis(); val at = SystemClock.elapsedRealtime()
        fun real() = start + SystemClock.elapsedRealtime() - at
        val ctx = inst.targetContext
        Prefs.init(ctx)
        val saved = Prefs.getString("clock_fix")
        val shell = ClockFix.shell; val gps = ClockFix.gps; val network = ClockFix.network
        ClockFix.shell = { _, command -> Adb.R.Out(run(command)) }
        ClockFix.gps = { null }; ClockFix.network = { real() }
        try {
            ClockFix.init(ctx)
            ClockFix.set(false)
            run("cmd alarm set-time 1655000000000"); SystemClock.sleep(500); check(SafeTime.systemWrong())
            Prefs.putString("clock_fix", null)
            ClockFix.init(ctx)
            check(ClockFix.on.value) { "not on by default" }
            ClockFix.check()
            val end = SystemClock.elapsedRealtime() + 15000
            while (SafeTime.systemWrong() && SystemClock.elapsedRealtime() < end) SystemClock.sleep(500)
            check(Math.abs(System.currentTimeMillis() - real()) < 5000) { "not repaired from network time" }
        } finally {
            ClockFix.set(false); Prefs.putString("clock_fix", saved)
            ClockFix.shell = shell; ClockFix.gps = gps; ClockFix.network = network
            run("cmd alarm set-time ${real()}")
        }
    }
}
