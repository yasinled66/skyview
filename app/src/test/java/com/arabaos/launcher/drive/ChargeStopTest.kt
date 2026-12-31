package com.arabaos.launcher.drive

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ChargeStopTest {
    // 40. enlemde doğuya düz yol: 0,1° ≈ 8,5 km, toplam ≈ 426 km
    private val road = (0..50).map { 29.0 + it * .1 to 40.0 }
    private fun st(name: String, lon: Double, lat: Double = 40.0, kw: Int? = 120, ccs: Boolean = true) = Station(name, lat, lon, kw, ccs)

    @Test fun reachKeepsReserve() {
        assertEquals(225_000.0, ChargeStop.reachM(100 / 2, 500 / 2 + 62)!!, 2_000.0)
        assertEquals(0.0, ChargeStop.reachM(8, 40)!!, .0); assertNull(ChargeStop.reachM(null, 200)); assertNull(ChargeStop.reachM(50, null))
    }
    @Test fun secondStopIsAnnounced() {
        assertEquals(true, ChargeStop.oneIsEnough(50, 200, 200_000.0)); assertEquals(false, ChargeStop.oneIsEnough(50, 200, 300_000.0)); assertNull(ChargeStop.oneIsEnough(null, 200, 1.0))
    }
    @Test fun picksReachableStationsOnTheRoad() {
        val all = listOf(st("erken", 29.1), st("iyi", 31.0), st("uzak", 33.0), st("yolda değil", 30.9, 40.1), st("Tesla Supercharger", 31.2, kw = 250), st("bilinmiyor", 31.1, kw = null, ccs = false), st("orta", 30.5), st("yan", 30.98))
        val r = ChargeStop.choose(all, road, 200_000.0)
        assertEquals(listOf("iyi", "orta", "bilinmiyor"), r.map { it.name })
        assertEquals(170_000.0, r[0].atM, 1_500.0)
    }
    @Test fun stationBetweenDistantPointsIsFound() =
        assertEquals("orta", ChargeStop.choose(listOf(st("orta", 30.5)), listOf(29.0 to 40.0, 34.0 to 40.0), 200_000.0).single().name)
    @Test fun queryCoversOnlyReachablePart() {
        val q = ChargeStop.query(road, 200_000.0)!!
        assertTrue("around:3000," in q && "31.30000" in q && "31.40000" !in q && "29.00000" !in q)
        assertNull(ChargeStop.query(emptyList(), 1.0))
    }
    @Test fun readsOsmTags() {
        fun n(t: String) = """{"type":"node","lat":40.0,"lon":31.0,"tags":{$t}}"""
        val r = ChargeStop.parse("""{"elements":[
            ${n(""""name":"Trugo","socket:type2_combo":"yes","socket:type2_combo:output":"180 kW"""")},
            ${n(""""name":"AC","socket:type2":"1"""")}, ${n(""""name":"Tesla","proposed":"yes"""")}, ${n(""""name":"Tekerlekli Sandalye Şarj istasyonu"""")},
            ${n(""""operator":"ZES"""")}, {"type":"way","center":{"lat":40.1,"lon":31.1},"tags":{"brand":"Eşarj","socket:type2_combo":"2"}}]}""")
        assertEquals(listOf("Trugo", "ZES", "Eşarj"), r.map { it.name }); assertEquals(180, r[0].kw); assertFalse(r[1].ccs); assertEquals(40.1, r[2].lat, .0)
    }
    @Test fun routeThroughStationKeepsBothLegs() {
        fun s(type: String, lon: Double) = """{"name":"","maneuver":{"type":"$type","location":[$lon,40.0]}}"""
        val j = JSONObject("""{"distance":300000,"duration":9000,"geometry":{"coordinates":[[29,40],[31,40],[33,40]]},"legs":[
            {"distance":170000,"steps":[${s("depart", 29.0)},${s("arrive", 31.0)}]},{"distance":130000,"steps":[${s("depart", 31.0)},${s("arrive", 33.0)}]}]}""")
        val r = Navigator.parse(j, st("Trugo", 31.0))
        assertEquals(4, r.steps.size); assertEquals("Şarj durağı: Trugo", r.steps[1].text); assertEquals("Hedefe ulaştınız", r.steps[3].text)
        val n = Navigator.Nav("Ev", r, 1, 0.0, 300_000.0, 9000.0)
        assertEquals(170_000.0, n.toStopM!!, .0); assertNull(n.copy(stepIndex = 2).stopAhead); assertNull(n.copy(stepIndex = 2).toStopM)
        assertNull(Navigator.parse(j).stop)
    }
}
