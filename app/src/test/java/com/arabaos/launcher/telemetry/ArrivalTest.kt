package com.arabaos.launcher.telemetry

import org.junit.Assert.*
import org.junit.Test

class ArrivalTest {
    @Test fun eksikVeriyleTahminYapilmaz() {
        assertNull(Arrival.soc(null, 200, 1000.0)); assertNull(Arrival.soc(50, null, 1000.0))
        assertNull(Arrival.soc(50, 200, null)); assertNull(Arrival.soc(50, 0, 1000.0))
        assertNull(Arrival.soc(101, 200, 1000.0)); assertNull(Arrival.soc(50, 200, Double.NaN))
        assertNull(Arrival.soc(50, 200, -1.0))
    }

    @Test fun kalanMenzilleOrantili() {
        assertEquals(50, Arrival.soc(50, 200, 0.0))
        assertEquals(25, Arrival.soc(50, 200, 100_000.0))
        assertEquals(64, Arrival.soc(68, 285, 18_000.0))
        assertEquals(0, Arrival.soc(50, 200, 250_000.0))
    }

    @Test fun buzUyarisiUcDereceVeAltinda() {
        assertTrue(Arrival.icy(3)); assertTrue(Arrival.icy(-10)); assertFalse(Arrival.icy(4)); assertFalse(Arrival.icy(30))
    }

    @Test fun herSaatinGokyuzuVar() {
        assertEquals(SkyTone.NIGHT, SkyTone.at(0)); assertEquals(SkyTone.DAWN, SkyTone.at(6))
        assertEquals(SkyTone.DAY, SkyTone.at(12)); assertEquals(SkyTone.DUSK, SkyTone.at(18)); assertEquals(SkyTone.NIGHT, SkyTone.at(23))
    }
}
