package com.arabaos.launcher.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WifiQrTest {
    @Test fun specialCharactersAreEscaped() {
        assertEquals("WIFI:T:WPA;S:Araba\\;1;P:a\\\\b\\:c\\,d\\\"e;;", WifiQr.text("Araba;1", "a\\b:c,d\"e"))
    }

    @Test fun openAndInvalid() {
        assertEquals("WIFI:T:nopass;S:Misafir;;", WifiQr.text("Misafir", ""))
        assertNull(WifiQr.text(" ", "12345678"))
        assertNull(WifiQr.text("Ag", "kisa"))
        assertNull(WifiQr.text("a".repeat(33), "12345678"))
    }
}
