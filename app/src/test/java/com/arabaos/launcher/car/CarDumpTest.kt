package com.arabaos.launcher.car

import org.junit.Assert.*
import org.junit.Test

class CarDumpTest {
    private fun line(id: String, v: String, f: String = "") = "Property:0x$id,status: 0,timestamp: 5,zone:0x0,floatValues: [$f],int32Values: [$v],string: "
    /** Son olay satırı, listede sonra gelse de önce gelse de geçerlidir */
    @Test fun lastEventWins() {
        val old = line("11400460", "5"); val last = "lastEvent:" + line("11400460", "4")
        assertEquals(4, CarDump.parse(old + "\n" + last).ints[GearMap.LEVEL])
        assertEquals(4, CarDump.parse(last + "\n" + old).ints[GearMap.LEVEL])
    }
    @Test fun readsBatteryAndMake() {
        val d = CarDump.parse("lastEvent:" + line("1160031b", "", "66.0") + "\nProperty:0x11100101,string: Toy Vehicle")
        assertEquals(66f, d.floats[0x1160031b]!!, 0f); assertEquals("Toy Vehicle", d.make)
    }
    @Test fun emptyValueIsNotZero() { val d = CarDump.parse(line("11400460", "")); assertNull(d.ints[GearMap.LEVEL]); assertTrue(CarDump.parse("").ints.isEmpty()) }
}

class ParkRuleTest {
    @Test fun parkedCarPasses() { assertNull(ParkRule.block(true, "P", 0, null)); assertNull(ParkRule.block(true, "P", 0, 2)); assertNull(ParkRule.block(true, "P", null, 0)) }
    @Test fun anythingElseIsBlocked() {
        for (g in listOf("R", "N", "D", null)) assertNotNull(ParkRule.block(true, g, 0, 0))
        assertNotNull(ParkRule.block(false, "P", 0, 0)); assertNotNull(ParkRule.block(true, "P", 1, 0))
        assertNotNull(ParkRule.block(true, "P", 0, 4)); assertNotNull(ParkRule.block(true, "P", null, null))
    }
}

/** Test aracı gibi görünen araçta yalnızca üreticinin kendi verisi gerçek sayılır */
class RealFieldTest {
    @Test fun onlyMakerFieldsAreLive() {
        val s = com.arabaos.launcher.telemetry.DataStatus.values().associateBy { it.name }
        assertEquals(s["LIVE"], VehicleRepo.fieldStatus(real = true, stale = false)); assertEquals(s["STALE"], VehicleRepo.fieldStatus(real = true, stale = true))
        assertEquals(s["SIMULATED"], VehicleRepo.fieldStatus(real = false, stale = false))
    }
}
