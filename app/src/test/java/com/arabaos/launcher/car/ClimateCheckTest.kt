package com.arabaos.launcher.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClimateCheckTest {
    private val off = ClimateRepo.Climate(power = false, auto = false, compressor = false, frontDefrost = false, rearDefrost = false, setTemp = 22f, fan = 2, inside = 20f, outside = 10f)
    private val on = off.copy(power = true, compressor = true)

    @Test fun doesNotPressWhenAlreadyThere() {
        assertNotNull(ClimateCheck.already(CarCommand.AcPower(true), on))
        assertNotNull(ClimateCheck.already(CarCommand.ClimateAllOff, off))
        assertNull(ClimateCheck.already(CarCommand.AcPower(true), on.copy(compressor = false)))
        assertNull(ClimateCheck.already(CarCommand.AcPower(false), on))
        assertNull(ClimateCheck.already(CarCommand.AcPower(true), null))
    }
    @Test fun saysWhatChanged() {
        val v = ClimateCheck.verdict(CarCommand.FanStep(true), on, on.copy(fan = 3))
        assertTrue(v, v.startsWith("araç verisinde görüldü") && "fan 2 yerine 3" in v)
    }
    @Test fun wrongSettingIsReported() {
        val v = ClimateCheck.verdict(CarCommand.FanStep(true), on, on.copy(setTemp = 22.5f))
        assertTrue(v, "istenen değişmedi" in v && "22.0° yerine 22.5°" in v)
    }
    @Test fun nothingChangedIsNotSuccess() {
        assertTrue("değişmedi" in ClimateCheck.verdict(CarCommand.AcPower(true), off, off))
        // Kabin sıcaklığının oynaması komutun sonucu değildir
        assertTrue("araç verisi değişmedi" in ClimateCheck.verdict(CarCommand.TempStep(true), on, on.copy(inside = 21f)))
        assertTrue("istenen değişmedi" in ClimateCheck.verdict(CarCommand.TempStep(true), on, on.copy(setTemp = 21.5f)))
    }
    @Test fun unknownStaysUnknown() {
        assertTrue("bilinmiyor" in ClimateCheck.verdict(CarCommand.AcPower(true), null, on))
        assertTrue("okunamıyor" in ClimateCheck.verdict(CarCommand.FreshAir, on, on))
    }
    @Test fun switchingOffDoesNotTouchCoolingFirst() {
        assertFalse("a/c" in ClimateCheck.labels(CarCommand.AcPower(false), on)!!)
        assertEquals("a/c", ClimateCheck.labels(CarCommand.AcPower(true), on.copy(compressor = false))!!.first())
        assertFalse("a/c" == ClimateCheck.labels(CarCommand.AcPower(true), off)!!.first())
    }
    @Test fun bareSignsAreNeverPressed() {
        listOf(CarCommand.FanStep(true), CarCommand.FanStep(false), CarCommand.TempStep(true), CarCommand.TempStep(false)).forEach { c ->
            val l = ClimateCheck.labels(c, on)!!.map { Regex(it, RegexOption.IGNORE_CASE) }
            listOf("+", "-", "−").forEach { s -> assertTrue(l.none { it.matches(s) }) }
        }
        assertTrue(ClimateCheck.labels(CarCommand.FanStep(true), on)!!.none { Regex(it, RegexOption.IGNORE_CASE).matches("Sıcaklık +") })
        assertTrue(ClimateCheck.labels(CarCommand.TempStep(true), on)!!.any { Regex(it, RegexOption.IGNORE_CASE).matches("Sıcaklık +") })
    }
    @Test fun linkNamesAreOnlyNames() {
        assertEquals(listOf("com.x.tbox", "com.x.tsp.app"), LinkSnapshot.names(listOf("com.x.tsp.app", "com.android.settings", "com.x.tbox")))
        assertEquals("Mobil veri (eth1), internetsiz", LinkSnapshot.path("Mobil veri", "eth1", false))
    }
}
