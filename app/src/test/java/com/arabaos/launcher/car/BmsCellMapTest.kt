package com.arabaos.launcher.car

import com.arabaos.launcher.telemetry.DataStatus
import org.junit.Assert.*
import org.junit.Test

class BmsCellMapTest {
    private val header = "cell;propertyId;areaId;unit\n"
    @Test fun parsesExplicitPartialMappingWithoutGuessingOtherCells() {
        val map = BmsCellMap.parse(header + "1;0x21600001;0x0;V\n96;0x21400002;0x0;mV")!!
        assertEquals(listOf(1, 96), map.map { it.cell })
        assertEquals(3300, BmsCellMap.value(3.3, false))
        assertEquals(3400, BmsCellMap.value(3400, true))
        assertNull(BmsCellMap.value(Float.NaN, false))
    }
    @Test fun duplicateSourcesAndInvalidTypesRejected() {
        assertNull(BmsCellMap.parse(header + "1;0x21600001;0x0;V\n2;0x21600001;0x0;V"))
        assertNull(BmsCellMap.parse(header + "97;0x21600001;0x0;V"))
        assertNull(BmsCellMap.parse(header + "1;0x21100001;0x0;V"))
        assertNull(BmsCellMap.parse(header + "1;0x21600001;0x0;kV"))
    }
    @Test fun manualReadingRequiresVerifiedParkAndExpires() {
        assertTrue(BmsCellMap.canRead(DataStatus.LIVE, "P", 0))
        assertFalse(BmsCellMap.canRead(DataStatus.SIMULATED, "P", 0))
        assertFalse(BmsCellMap.canRead(DataStatus.LIVE, "P", null))
        assertFalse(BmsCellMap.canRead(DataStatus.LIVE, "D", 0))
        assertEquals(3200, BmsCellMap.visible(3200, 20_000, true))
        assertNull(BmsCellMap.visible(3200, 20_001, true))
        assertNull(BmsCellMap.visible(3200, -1, true))
    }
}
