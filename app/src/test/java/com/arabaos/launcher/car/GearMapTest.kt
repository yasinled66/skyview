package com.arabaos.launcher.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GearMapTest {
    @Test fun factoryCodes() = assertEquals(listOf("R", "N", "D", "D", "P"), (1..5).map { GearMap.letter(GearMap.LEVEL, it) })
    @Test fun unknownFactoryCodeIsNotShown() { assertNull(GearMap.level(0)); assertNull(GearMap.level(6)); assertNull(GearMap.level(null)) }
    @Test fun standardCodesStay() = assertEquals(listOf("N", "R", "P", "D"), listOf(1, 2, 4, 8).map { GearMap.letter(GearMap.SELECTION, it) })
    /** Araçtaki durum: standart veriler P'de takılı, üretici verisi değişiyor */
    @Test fun stuckStandardValueIsIgnored() { assertEquals("D", GearMap.pick("lvl", "D", "P", "P", 0)); assertEquals("R", GearMap.pick("lvl", "R", "P", "P", 5)) }
    @Test fun missingFactoryValueIsNotReplacedByStuckP() = assertNull(GearMap.pick("lvl", null, "P", "P", 0))
    @Test fun noParkWhileMoving() = assertNull(GearMap.pick("lvl", "P", null, null, 20))
}
