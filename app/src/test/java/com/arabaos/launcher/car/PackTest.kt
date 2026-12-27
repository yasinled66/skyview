package com.arabaos.launcher.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PackTest {
    @Test fun shiftedCurrentIsCorrected() = assertEquals(7.2f, Pack.kw(360f, 580f)!!, 0.01f)
    @Test fun plainCurrentIsKept() = assertEquals(7.2f, Pack.kw(360f, -20f)!!, 0.01f)
    @Test fun missingOrOddValuesGiveNothing() {
        assertNull(Pack.kw(null, 580f)); assertNull(Pack.kw(3600f, 580f)); assertNull(Pack.kw(360f, 5000f))
    }
}
