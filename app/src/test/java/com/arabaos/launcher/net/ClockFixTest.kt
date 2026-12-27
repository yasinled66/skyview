package com.arabaos.launcher.net

import org.junit.Assert.*
import org.junit.Test

class ClockFixTest {
    private val day = 86_400_000L
    private val build = 1_798_000_000_000L
    private val old = 1_655_000_000_000L // 2022

    @Test fun oldClockUsesGps() = assertEquals(build + day, ClockFix.target(old, build + day, build))
    @Test fun correctClockIsLeftAlone() = assertNull(ClockFix.target(build + day, build + 2 * day, build))
    @Test fun noGpsNoChange() = assertNull(ClockFix.target(old, null, build))
    @Test fun oldGpsIsRejected() = assertNull(ClockFix.target(old, old + day, build))
    @Test fun farFutureGpsIsRejected() = assertNull(ClockFix.target(old, build + 4000 * day, build))
}
