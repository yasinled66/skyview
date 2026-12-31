package com.arabaos.launcher.car

import com.arabaos.launcher.telemetry.DataStatus
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CellHistoryTest {
    private val day = LocalDate.of(2026, 12, 30)
    private val live = DataStatus.LIVE
    private val point = requireNotNull(CellSample.create(day,live,3.902f,3.925f,61,21f))

    @Test fun rejectsUnreliableInput() {
        DataStatus.values().filter { it != live }.forEach {
            assertNull(CellSample.create(day,it,3.7f,3.8f,45,null))
        }
        listOf(null, Float.NaN, 6.1f, 3.69f).forEach {
            assertNull(CellSample.create(day,live,3.7f,it,null,null))
        }
        assertNull(CellSample.decode("invalid"))
    }
    @Test fun roundTripIncludesRealZero() {
        assertEquals(23,point.delta)
        assertEquals(point, CellSample.decode(point.encode()))
        val p = CellSample.create(day,live,3.8f,3.8f,0,null)!!
        assertEquals(0,p.delta)
        assertEquals(p,CellSample.decode(p.encode()))
    }
    @Test fun keepsLastObservationForUpToNinetyDates() {
        var list = emptyList<CellSample>()
        repeat(100) { list = CellSeries.append(list, point.copy(day=day.minusDays(it.toLong()))) }
        list = CellSeries.append(list,point.copy(soc=70))
        assertEquals(90,list.size)
        assertEquals(70,list.last().soc)
        assertEquals(day.minusDays(89),list.first().day)
    }
    @Test fun weeklyMeanIgnoresMissingDaysAndFuture() {
        val list = listOf(point,point.copy(day=day.minusDays(2), high=3927),point.copy(day=day.plusDays(1),high=3999))
        val days = CellSeries.points(list,day,false)
        assertEquals(7,days.size)
        assertEquals(listOf(25,null,23),days.takeLast(3).map { it.second })
        val weeks = CellSeries.points(list,day,true)
        assertEquals(8,weeks.size)
        assertEquals(day.minusDays(2) to 24,weeks.last())
        assertTrue(weeks.dropLast(1).all { it.second == null })
    }
    private val report = "2026-12-30;B3.01\ncell;mV\n" + (1..96).joinToString("\n") { "$it;${3700 + it}" }
    @Test fun validServiceFileKeepsCellOrderAndVersion() {
        val data = ServiceCells.parse(report)!!
        assertEquals("B3.01",data.bms)
        assertEquals(3796,data.mv.last())
        assertEquals(96,data.mv.size)
        assertNull(ServiceCells.parse(report.replace("B3.01","-"))!!.bms)
    }
    @Test fun rejectsPartialDuplicateOrInvalidServiceMeasurements() {
        assertNull(ServiceCells.parse(report.substringBeforeLast("\n")))
        assertNull(ServiceCells.parse(report.replace("96;","95;")))
        assertNull(ServiceCells.parse(report.replace("3796","0")))
        assertNull(ServiceCells.parse(report.replace("12-30","02-30")))
    }
}
