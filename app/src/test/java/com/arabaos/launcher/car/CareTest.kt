package com.arabaos.launcher.car

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CareTest {
    private val today = LocalDate.of(2027, 1, 1)
    private fun item(n: String, km: Int? = null, d: LocalDate? = null) = Maintenance.Item(n, km, d)

    @Test fun mostUrgentFirstAndNothingInvented() {
        val l = Maintenance.due(listOf(item("a", 60000), item("b", 41000), item("c", d = today.plusDays(10)), item("d", d = today.minusDays(3))), 41230, today)
        assertEquals(setOf("b", "d"), l.take(2).map { it.item.name }.toSet())
        assertEquals("c", l[2].item.name); assertEquals(Maintenance.Level.OK, l[3].level)
        assertEquals("230 km geçti", l.first { it.item.name == "b" }.text)
        assertEquals("10 gün kaldı", l[2].text)
        // Km ya da saat okunamıyorsa kalan hesaplanmaz
        val u = Maintenance.due(listOf(item("a", 60000, today)), null, null).single()
        assertEquals(Maintenance.Level.UNKNOWN, u.level); assertEquals("km okunamıyor", u.text)
    }
    @Test fun inputAndStorage() {
        assertEquals(LocalDate.of(2027, 3, 5), Maintenance.parseDay("5.3.2027")); assertNull(Maintenance.parseDay("31.02.2027")); assertNull(Maintenance.parseDay("yarın"))
        assertEquals(45000, Maintenance.parseKm("45.000")); assertNull(Maintenance.parseKm("0"))
        val l = listOf(item("Bakım", 45000, today), item("Kasko", null, today), item("Lastik", 50000))
        assertEquals(l, Maintenance.decode(Maintenance.encode(l))); assertEquals(emptyList<Maintenance.Item>(), Maintenance.decode("bozuk"))
    }

    private val h = 3_600_000L
    private fun run(vararg s: List<Any?>): Pair<Park?, List<Park>> {
        var open: Park? = null; val done = ArrayList<Park>()
        s.forEach { (at, soc, km, moving, plug) -> ParkTrack.step(open, at as Long, soc as Int, km as Int?, moving as Boolean, plug as Boolean).let { n -> open = n.open; n.finished?.let(done::add) } }
        return open to done
    }
    @Test fun overnightLossSurvivesTheGap() {
        val (open, done) = run(listOf(0L, 70, 100, true, false), listOf(h, 70, 100, false, false), listOf(25 * h, 68, 100, false, false), listOf(25 * h + 60_000, 68, 100, true, false))
        assertNull(open); assertEquals(2, done.single().loss); assertEquals(2.0, done.single().perDay!!, .01)
    }
    @Test fun shortStopsChargingAndUnseenDrivesAreNotLoss() {
        assertEquals(0, run(listOf(0L, 70, 100, false, false), listOf(60_000L, 69, 100, true, false)).second.size)
        // Şarj: önceki kayıp korunur, şarj sonrası yeni park başlar
        val (open, done) = run(listOf(0L, 50, 1, false, false), listOf(5 * h, 49, 1, false, false), listOf(9 * h, 80, 1, false, false))
        assertEquals(1, done.single().loss); assertEquals(5 * h, done.single().end); assertEquals(80, open!!.startSoc)
        val plug = run(listOf(0L, 50, 1, false, false), listOf(5 * h, 49, 1, false, true))
        assertNull(plug.first); assertEquals(1, plug.second.single().loss)
        assertEquals(0, run(listOf(0L, 70, 100, false, false), listOf(9 * h, 50, 160, false, false)).second.size)
        assertEquals(0, run(listOf(9 * h, 70, 100, false, false), listOf(h, 60, 100, false, false)).second.size)
    }
    @Test fun parksAreStored() { val l = listOf(Park(1, 70, 2 * h, 69, null), Park(5, 60, 9, 60, 41230)); assertEquals(l, ParkLoss.decode(ParkLoss.encode(l))) }
}
