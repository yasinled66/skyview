package com.arabaos.launcher.telemetry

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneTelemetryPolicyTest {
    @Test fun sameFreshnessBoundaryAsVehicleUi() {
        assertTrue(PhoneTelemetryPolicy.fresh("ok", 0))
        assertTrue(PhoneTelemetryPolicy.fresh("ok", 20_000))
        assertFalse(PhoneTelemetryPolicy.fresh("ok", 20_001))
        assertFalse(PhoneTelemetryPolicy.fresh("ok", -1))
        assertFalse(PhoneTelemetryPolicy.fresh("izin-yok", 1))
    }

    @Test fun onlyLiveFieldCanBeShared() {
        for (status in DataStatus.values()) {
            if (status == DataStatus.LIVE) assertTrue(PhoneTelemetryPolicy.share(status))
            else assertFalse(PhoneTelemetryPolicy.share(status))
        }
    }
}
