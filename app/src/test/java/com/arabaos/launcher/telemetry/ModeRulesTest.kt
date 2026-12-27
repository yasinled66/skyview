package com.arabaos.launcher.telemetry

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModeRulesTest {
    @Test fun modesCloseOnlyWhenReallyMoving() {
        assertFalse(ModeRules.moving(null, null))
        assertFalse(ModeRules.moving(3, 0))
        assertTrue(ModeRules.moving(6, null))
        assertTrue(ModeRules.moving(0, 20))
    }

    @Test fun lowBatteryNeedsARealReading() {
        assertFalse(ModeRules.lowBattery(null))
        assertFalse(ModeRules.lowBattery(21))
        assertTrue(ModeRules.lowBattery(20))
    }
}
