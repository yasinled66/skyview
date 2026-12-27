package com.arabaos.launcher.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class UiBoostTest {
    @Test fun everySizeGrows15Percent() {
        assertEquals(0.8625f, UiBoost.scale(null, null), 1e-4f)
        assertEquals(1.035f, UiBoost.scale(null, 0.9f), 1e-4f)
        assertEquals(1.265f, UiBoost.scale(null, 1.1f), 1e-4f)
    }
    @Test fun newChoiceIsKept() = assertEquals(0.7f, UiBoost.scale(0.7f, 1.1f), 1e-4f)
}
