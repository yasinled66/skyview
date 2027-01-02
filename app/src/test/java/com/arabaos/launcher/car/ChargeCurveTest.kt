package com.arabaos.launcher.car

import com.arabaos.launcher.telemetry.DataStatus
import org.junit.Assert.*
import org.junit.Test

class ChargeCurveTest {
    @Test fun recordsOnlyActualPluggedPowerAndKeepsGaps() {
        var s = CurveState()
        s = CurvePolicy.step(s, DataStatus.LIVE, true, 40, 52f)
        s = CurvePolicy.step(s, DataStatus.LIVE, true, 42, 48f)
        assertEquals(listOf(40,42), s.current.map { it.soc })
        assertEquals(s, CurvePolicy.step(s, DataStatus.SIMULATED, true, 41, 51f))
        assertEquals(s, CurvePolicy.step(s, DataStatus.LIVE, true, 41, Float.NaN))
        assertEquals(s, CurvePolicy.step(s, DataStatus.LIVE, null, 41, 50f))
    }
    @Test fun separateSessionsAfterVerifiedUnplug() {
        val a = CurvePolicy.step(CurveState(), DataStatus.LIVE, true, 70, 40f)
        val ended = CurvePolicy.step(a, DataStatus.LIVE, false, 70, null)
        assertFalse(ended.active)
        val b = CurvePolicy.step(ended, DataStatus.LIVE, true, 20, 55f)
        assertEquals(listOf(CurvePoint(70,40f)), b.previous)
        assertEquals(listOf(CurvePoint(20,55f)), b.current)
    }
}
