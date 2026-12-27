package com.arabaos.launcher.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemStatsTest {
    @Test fun loadIsTheBusyShareBetweenTwoReadings() {
        val c = SystemStats.parse("cpu  100 0 100 800 0 0 0 0 0 0\ncpu  175 0 125 900 0 0 0 0 0 0\n")
        assertEquals(50, c.loadPercent)
    }

    @Test fun cpuSensorWinsAndMillidegreesAreScaled() {
        val c = SystemStats.parse("T battery 61000\nT cpu-thermal 48500\nT gpu 70000\n")
        assertEquals(48, c.tempC)
        assertTrue(c.cpuSensor)
    }

    @Test fun withoutCpuSensorTheHottestNonBatteryIsUsed() {
        val c = SystemStats.parse("T battery 61000\nT thermal_zone1 39\nT pa 420\n")
        assertEquals(42, c.tempC)
        assertFalse(c.cpuSensor)
    }

    @Test fun nothingReadableGivesNothing() {
        val c = SystemStats.parse("head: /proc/stat: Permission denied\nT  \nT cpu -40000\n")
        assertNull(c.loadPercent)
        assertNull(c.tempC)
    }
}
