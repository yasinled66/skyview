package com.arabaos.launcher.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdbKeepTest {
    private class Car(var prop: String = "", val shellMay: Boolean = true, val su: Boolean = false, val secure: String = "1") {
        val ran = mutableListOf<String>()
        fun run(c: String): String {
            ran += c
            if ("setprop" in c) {
                if (shellMay || (su && "su 0" in c)) prop = if (c.endsWith("''")) "" else "5555"
                return ""
            }
            return when (c) {
                AdbKeep.READ -> "$prop\n"
                "getprop ro.adb.secure" -> "$secure\n"
                "command -v su" -> if (su) "/system/xbin/su\n" else ""
                else -> ""
            }
        }
    }

    @Test fun shellIsEnough() {
        val car = Car(); val r = AdbKeep.set(true, car::run)
        assertTrue(r.ok); assertTrue(r.changed); assertEquals("5555", car.prop)
        assertFalse(car.ran.any { "su 0" in it })
    }

    @Test fun fallsBackToSu() {
        val car = Car(shellMay = false, su = true); val r = AdbKeep.set(true, car::run)
        assertTrue(r.ok); assertEquals("5555", car.prop)
    }

    @Test fun refusalIsReported() {
        val car = Car(shellMay = false); val r = AdbKeep.set(true, car::run)
        assertFalse(r.ok); assertFalse(r.changed); assertEquals("", car.prop)
    }

    @Test fun undoClears() {
        val car = Car(prop = "5555"); val r = AdbKeep.set(false, car::run)
        assertTrue(r.ok); assertEquals("", car.prop)
    }

    @Test fun alreadySetIsNotRewritten() {
        val car = Car(prop = "5555"); val r = AdbKeep.set(true, car::run)
        assertTrue(r.ok); assertFalse(r.changed); assertFalse(car.ran.any { "setprop" in it })
    }

    @Test fun unreachableAdbIsReported() = assertFalse(AdbKeep.set(true) { null }.ok)

    @Test fun warnsWhenTheCarAsksNoApproval() =
        assertTrue("onay istemiyor" in AdbKeep.set(true, Car(secure = "0")::run).message)
}
