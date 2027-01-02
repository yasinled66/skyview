package com.arabaos.launcher.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.arabaos.launcher.MainActivity
import com.arabaos.launcher.car.VehicleRepo
import com.arabaos.launcher.drive.TripRepo
import com.arabaos.launcher.phone.CallRepo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class AndroidNineTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    /** Klavye, kumanda, yoğunluk ya da bölünmüş ekran değişince ekran kapanıp yeniden açılmamalı */
    @Test fun mainScreenIsNotRestartedByTheSystem() {
        val handled = ctx.packageManager.getActivityInfo(ComponentName(ctx, MainActivity::class.java), 0).configChanges
        mapOf("klavye" to ActivityInfo.CONFIG_KEYBOARD, "klavye gizli" to ActivityInfo.CONFIG_KEYBOARD_HIDDEN, "gezinme" to ActivityInfo.CONFIG_NAVIGATION,
            "dokunmatik" to ActivityInfo.CONFIG_TOUCHSCREEN, "boyut" to ActivityInfo.CONFIG_SCREEN_SIZE, "en küçük boyut" to ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE,
            "yoğunluk" to ActivityInfo.CONFIG_DENSITY, "düzen" to ActivityInfo.CONFIG_SCREEN_LAYOUT, "yön" to ActivityInfo.CONFIG_ORIENTATION,
            "gece" to ActivityInfo.CONFIG_UI_MODE, "yazı" to ActivityInfo.CONFIG_FONT_SCALE, "dil" to ActivityInfo.CONFIG_LOCALE, "sim" to ActivityInfo.CONFIG_MCC,
        ).forEach { (name, bit) -> assertTrue("$name değişince ekran yeniden başlıyor", handled and bit != 0) }
        assertEquals(Configuration.KEYBOARD_UNDEFINED, 0)
    }

    @Test fun callReceiverIsRegisteredOnce() {
        val app = shadowOf(ctx as android.app.Application)
        val before = app.registeredReceivers.size
        repeat(3) { CallRepo.start(ctx) }
        assertEquals(before + 1, app.registeredReceivers.size)
    }

    @Test fun screenIsNotRedrawnWhenOnlyTheReadTimeMoved() {
        val none = VehicleRepo.Vehicle(status = "api-yok", readAt = 1)
        assertFalse(VehicleRepo.changed(none, none.copy(readAt = 1001)))
        assertTrue(VehicleRepo.changed(none, none.copy(status = "ok")))
        val ok = none.copy(status = "ok", socPct = 50)
        assertTrue(VehicleRepo.changed(ok, ok.copy(readAt = 1001))) // tazelik için okuma anı gerekir
        assertTrue(VehicleRepo.changed(ok, none))
    }

    @Test fun tripIsSavedAtMostEveryTenSeconds() {
        assertTrue(TripRepo.saveDue(5, null)); assertFalse(TripRepo.saveDue(9_999, 0)); assertTrue(TripRepo.saveDue(10_000, 0))
    }

    @Test fun parkedGpsNoiseDoesNotMoveTheMap() {
        fun same(dLat: Double, v: Float?, dir: Float = 0f) = MapFix.same(40.88, 29.23, 0f, v, 40.88 + dLat, 29.23, dir, v)
        assertTrue(same(0.00001, 0f, 90f))   // ~1 m, araç duruyor
        assertFalse(same(0.0001, 0f))        // ~11 m: yer gerçekten değişti
        assertFalse(same(0.00001, 5f))       // araç gidiyor
        assertFalse(same(0.00001, null))
        assertFalse(MapFix.same(null, android.location.Location("gps")))
        assertTrue(MapFix.same(null, null))
    }
}
