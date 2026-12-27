package com.arabaos.launcher.telemetry

import com.arabaos.launcher.telemetry.WifiList.Scan
import com.arabaos.launcher.telemetry.WifiList.Security
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiListTest {
    @Test fun securityIsReadFromCapabilities() {
        assertEquals(Security.OPEN, WifiList.security("[ESS]"))
        assertEquals(Security.WPA, WifiList.security("[WPA2-PSK-CCMP][ESS]"))
        assertEquals(Security.WPA, WifiList.security("[RSN-PSK+SAE-CCMP]"))
        assertEquals(Security.OTHER, WifiList.security("[WPA2-EAP-CCMP]"))
        assertEquals(Security.OTHER, WifiList.security("[WEP]"))
        assertEquals(Security.OTHER, WifiList.security("[RSN-SAE-CCMP]"))
    }

    @Test fun quotesAndUnknownNamesAreCleaned() {
        assertEquals("Ev", WifiList.clean("\"Ev\""))
        assertNull(WifiList.clean("<unknown ssid>"))
        assertNull(WifiList.clean(""))
        assertNull(WifiList.clean(null))
    }

    @Test fun sameNameIsListedOnceWithStrongestSignal() {
        val rows = WifiList.rows(listOf(Scan("Ev", -80, "[ESS]"), Scan("Ev", -50, "[ESS]"), Scan("", -40, "[ESS]")), emptySet(), null)
        assertEquals(1, rows.size)
        assertEquals(4, rows[0].bars)
    }

    @Test fun connectedComesFirstAndSavedOutOfRangeStaysListed() {
        val rows = WifiList.rows(listOf(Scan("Komsu", -40, "[ESS]"), Scan("Ev", -70, "[WPA2-PSK-CCMP]")), setOf("Ev", "Ofis"), "Ev")
        assertEquals(listOf("Ev", "Komsu", "Ofis"), rows.map { it.ssid })
        assertTrue(rows[0].connected); assertTrue(rows[0].saved)
        assertEquals(0, rows[2].bars)
    }

    @Test fun passwordLengthIsChecked() {
        assertFalse(WifiList.validPassword("1234567"))
        assertTrue(WifiList.validPassword("12345678"))
        assertTrue(WifiList.validPassword("a".repeat(64)))
        assertFalse(WifiList.validPassword("z".repeat(64)))
    }
}
