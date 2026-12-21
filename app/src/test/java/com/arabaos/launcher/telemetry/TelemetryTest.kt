package com.arabaos.launcher.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TelemetryTest {
    // --- Entegrasyon paketindeki 19 kontrol ---
    @Test fun gearDecoder() {
        assertEquals("N", GearDecoder.decode(1)); assertEquals("R", GearDecoder.decode(2))
        assertEquals("P", GearDecoder.decode(4)); assertEquals("D", GearDecoder.decode(8))
        assertEquals("—", GearDecoder.decode(null)); assertEquals("—", GearDecoder.decode(99))
    }

    @Test fun batteryPercent() {
        assertEquals(50.0, VehicleCalculator.batteryPercent(75000.0, 150000.0)!!, 0.0)
        assertNull(VehicleCalculator.batteryPercent(0.0, 0.0))
        assertNull(VehicleCalculator.batteryPercent(200000.0, 150000.0))
        assertNull(VehicleCalculator.batteryPercent(Double.NaN, 150000.0))
    }

    @Test fun units() {
        assertEquals(36.0, VehicleCalculator.speedKmh(10.0)!!, 0.0)
        assertEquals(250.0, VehicleCalculator.rangeKm(250000.0)!!, 0.0)
        assertEquals(25000.0, VehicleCalculator.odometerKm(25000.0)!!, 0.0)
        assertEquals(6.0, VehicleCalculator.chargePowerKw(6000000.0)!!, 0.0)
    }

    @Test fun sourceValidation() {
        assertEquals(DataStatus.SIMULATED, VehicleSourceValidator.validate("Toy Vehicle", true))
        assertEquals(DataStatus.UNVERIFIED, VehicleSourceValidator.validate("Skywell", false))
        assertEquals(DataStatus.LIVE, VehicleSourceValidator.validate("Skywell", true))
    }

    @Test fun staleness() {
        val sample = VehicleValue(50, DataStatus.LIVE, 1000L)
        assertEquals(DataStatus.LIVE, sample.currentStatus(2000L))
        assertEquals(DataStatus.STALE, sample.currentStatus(20000L))
    }

    // --- Ek kontroller ---
    @Test fun missingMakeIsNeverLive() {
        assertEquals(DataStatus.UNVERIFIED, VehicleSourceValidator.validate(null, true))
        assertEquals(DataStatus.UNVERIFIED, VehicleSourceValidator.validate("  ", true))
        assertEquals(DataStatus.SIMULATED, VehicleSourceValidator.validate(" TOY VEHICLE ", true))
    }

    @Test fun displayValueNeverHidesTestLabel() {
        assertEquals("%50 (TEST)", DashboardLayout.displayValue("%50", DataStatus.SIMULATED))
        assertEquals("%50 (?)", DashboardLayout.displayValue("%50", DataStatus.UNVERIFIED))
        assertEquals("%50", DashboardLayout.displayValue("%50", DataStatus.LIVE))
        assertEquals("—", DashboardLayout.displayValue(null, DataStatus.LIVE))
        for (s in listOf(DataStatus.STALE, DataStatus.UNAVAILABLE, DataStatus.WAITING, DataStatus.UNSUPPORTED, DataStatus.PERMISSION_DENIED))
            assertEquals("—", DashboardLayout.displayValue("%50", s))
    }

    @Test fun readerMapsErrors() {
        fun read(b: (Int) -> Any?): VehicleValue<Any> {
            val backend = object : ReadOnlyVehicleBackend { override fun read(propertyId: Int, areaId: Int) = b(propertyId) }
            return ReadOnlyReader(backend, clock = { 5L }).read(1, 0, DataStatus.SIMULATED)
        }
        assertEquals(VehicleValue<Any>(7, DataStatus.SIMULATED, 5L), read { 7 })
        assertEquals(DataStatus.UNAVAILABLE, read { null }.status)
        assertEquals(DataStatus.PERMISSION_DENIED, read { throw SecurityException() }.status)
        assertEquals(DataStatus.UNSUPPORTED, read { throw UnsupportedOperationException() }.status)
        assertEquals(DataStatus.UNAVAILABLE, read { throw IllegalStateException() }.status)
    }
}
