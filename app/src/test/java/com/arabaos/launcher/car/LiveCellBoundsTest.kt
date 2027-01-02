package com.arabaos.launcher.car

import com.arabaos.launcher.telemetry.DataStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveCellBoundsTest {
    @Test fun acceptsTwoLiveDistinctReadings() {
        assertEquals(3100 to 3400, LiveCellBounds.read(DataStatus.LIVE, 1, 2, 3.1f, 3.4f))
    }
    @Test fun neverInventsCellsOrUsesUnverifiedData() {
        assertNull(LiveCellBounds.read(DataStatus.SIMULATED, 1, 2, 3.1f, 3.4f))
        assertNull(LiveCellBounds.read(DataStatus.STALE, 1, 2, 3.1f, 3.4f))
        assertNull(LiveCellBounds.read(DataStatus.LIVE, 1, 1, 3.1f, 3.4f))
        assertNull(LiveCellBounds.read(DataStatus.LIVE, null, 2, 3.1f, 3.4f))
        assertNull(LiveCellBounds.read(DataStatus.LIVE, 1, 2, 3.4f, 3.1f))
        assertNull(LiveCellBounds.read(DataStatus.LIVE, 1, 2, Float.NaN, 3.4f))
    }
}
