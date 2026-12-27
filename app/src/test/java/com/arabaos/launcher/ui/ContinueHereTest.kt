package com.arabaos.launcher.ui

import com.arabaos.launcher.media.ContinueHere
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContinueHereTest {
    @Test fun queryNeedsATitle() {
        assertEquals("Parça Sanatçı", ContinueHere.query("Parça", "Sanatçı"))
        assertEquals("Parça", ContinueHere.query("Parça", " "))
        assertNull(ContinueHere.query(null, "Sanatçı"))
        assertNull(ContinueHere.query("  ", null))
    }

    @Test fun seeksOnlyInTheSameRecording() {
        assertEquals(62L, ContinueHere.seekSeconds(62_400, 200_000, 202_000))
        assertNull(ContinueHere.seekSeconds(62_400, 200_000, 260_000)) // başka sürüm
        assertNull(ContinueHere.seekSeconds(62_400, 0, 200_000)) // telefon süre vermedi
        assertNull(ContinueHere.seekSeconds(2_000, 200_000, 200_000)) // zaten başta
        assertNull(ContinueHere.seekSeconds(195_000, 200_000, 200_000)) // bitmek üzere
    }
}
