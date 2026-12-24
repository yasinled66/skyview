package com.arabaos.launcher.car

import org.junit.Assert.assertEquals
import org.junit.Test

class SeatAssistTest {
    @Test fun heatingTurnsVentilationOffFirst() = assertEquals(
        listOf(
            """{"content":{"intention":"seat","car_module":"main_wind","number":0}}""",
            """{"content":{"intention":"seat","car_module":"main_warm","number":1}}""",
        ), SeatAssist.plan(driver = true, heat = true, on = true))

    @Test fun offTouchesOnlyThatFunction() = assertEquals(
        listOf("""{"content":{"intention":"seat","car_module":"vice_wind","number":0}}"""),
        SeatAssist.plan(driver = false, heat = false, on = false))
}
