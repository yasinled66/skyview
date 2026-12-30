package com.arabaos.launcher.telemetry

import org.junit.Assert.*
import org.junit.Test

class DriveSplitTest {
    @Test fun respectsClassicAndSmallDevices() {
        assertFalse(DriveSplit.enabled(false, 1600f, 720f))
        assertFalse(DriveSplit.enabled(true, 720f, 1200f))
        assertFalse(DriveSplit.enabled(true, 1024f, 420f))
        assertTrue(DriveSplit.enabled(true, 800f, 440f))
    }

    @Test fun leavesRoomForNavigationAndRail() {
        for (width in 800..2560 step 8) for (fraction in listOf(.33f, .37f, .42f)) {
            val available = width - DriveSplit.CHROME
            val driving = DriveSplit.panel(width.toFloat(), fraction, false)
            val tools = DriveSplit.panel(width.toFloat(), fraction, true)
            assertTrue(driving >= 300 && available - driving > driving)
            assertTrue(tools >= driving && available - tools >= 330)
        }
    }

    @Test fun sideCardsFitAtTabletWidth() {
        assertTrue(DriveSplit.panel(1280f,.37f,false) >= DriveSplit.TWO_COLUMNS)
        assertTrue(DriveSplit.panel(900f,.37f,false) < DriveSplit.TWO_COLUMNS)
    }

    @Test fun noStaleOrSimulatedData() {
        DataStatus.values().filter { it != DataStatus.LIVE }.forEach {
            assertNull(DriveSplit.live(85,it,0..100))
        }
        assertNull(DriveSplit.live(null, DataStatus.LIVE))
        assertNull(DriveSplit.live(-1, DataStatus.LIVE))
        assertNull(DriveSplit.live(101, DataStatus.LIVE, 0..100))
        assertEquals(0,DriveSplit.live(0,DataStatus.LIVE,0..100))
    }
}
