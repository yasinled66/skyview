package com.arabaos.launcher.ui

import com.arabaos.launcher.telemetry.DataStatus
import org.junit.Assert.*
import org.junit.Test

class OverviewTest {
    @Test fun missingInputDoesNotInventSpread() {
        assertNull(BatteryValues.spread(null, 3.9f))
        assertNull(BatteryValues.spread(3.9f, null))
        assertNull(BatteryValues.spread(3.9f, 3.8f))
        assertNull(BatteryValues.spread(Float.NaN, 3.7f))
    }
    @Test fun millivoltsAreRounded() {
        assertEquals(12, BatteryValues.spread(3.912f, 3.924f))
        assertEquals(0, BatteryValues.spread(3.8f, 3.8f))
    }
    @Test fun unknownAndTestSourcesAreExcluded() {
        for (s in DataStatus.entries.filter { it != DataStatus.LIVE }) {
            assertEquals("—", BatteryValues.shown("12 V", s))
            assertNull(BatteryValues.live(12f, s, 0f..20f))
        }
    }
    @Test fun invalidVoltagesAreExcluded() {
        assertNull(BatteryValues.live(Float.NaN, DataStatus.LIVE, 0f..20f))
        assertNull(BatteryValues.live(233f, DataStatus.LIVE, 0f..20f))
        assertEquals(12f, BatteryValues.live(12f, DataStatus.LIVE, 0f..20f))
    }
    @Test fun searchWorksWithoutTurkishKeyboard() {
        assertTrue(matchesSetting("gorunum", "Görünüm"))
        assertTrue(matchesSetting("baglanti wifi", "Bağlantılar ve Wi-Fi"))
        assertTrue(matchesSetting("ISITMA", "Koltuk ısıtma"))
        assertFalse(matchesSetting("navigasyon", "Ses"))
    }
}
