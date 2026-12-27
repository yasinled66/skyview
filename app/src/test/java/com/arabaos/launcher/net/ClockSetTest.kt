package com.arabaos.launcher.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockSetTest {
    @Test fun zoneNamesHaveReversedSign() {
        assertEquals("Etc/GMT-3", ClockSet.zoneFor(3))
        assertEquals("Etc/GMT+5", ClockSet.zoneFor(-5))
        assertEquals("Etc/GMT", ClockSet.zoneFor(0))
        assertEquals("Etc/GMT-14", ClockSet.zoneFor(20))
        assertEquals(3 * 3_600_000, java.util.TimeZone.getTimeZone(ClockSet.zoneFor(3)).rawOffset)
    }

    @Test fun zoneIsReportedOnlyWhenTheCarShowsIt() {
        var zone = "Etc/GMT"
        val ok: (String) -> String? = { c -> if (c.startsWith("cmd alarm set-timezone ")) zone = c.substringAfterLast(' '); if (c.startsWith("getprop")) "$zone\n" else "" }
        assertEquals("Saat dilimi değiştirildi.", ClockSet.setZone(ClockSet.TURKEY, ok))
        assertEquals("Araç saat dilimini değiştirmedi.", ClockSet.setZone(ClockSet.TURKEY) { "Etc/GMT" })
        assertEquals(ClockSet.NO_ADB, ClockSet.setZone(ClockSet.TURKEY) { null })
    }

    @Test fun oldDatesAreNeverWritten() {
        val build = 1_790_000_000_000L
        val sent = mutableListOf<String>()
        assertTrue(ClockSet.setTime(build - 2 * 86_400_000L, build, { sent += it; "" }).contains("eski"))
        assertTrue(sent.isEmpty())
    }

    @Test fun timeIsVerifiedAgainstTheClock() {
        val build = 1_790_000_000_000L
        var clock = 0L
        val run: (String) -> String? = { c -> if (c.startsWith("cmd alarm set-time ")) clock = c.substringAfterLast(' ').toLong(); "" }
        assertEquals("Saat ayarlandı.", ClockSet.setTime(build + 1000, build, run) { clock })
        assertEquals("Araç saat değişikliğini kabul etmedi.", ClockSet.setTime(build + 1000, build, { "" }) { 0L })
    }
}
