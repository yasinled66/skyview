package com.arabaos.launcher.drive

import org.json.JSONObject
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot

/** Yol üstündeki şarj istasyonu. [atM]: rotanın başından uzaklığı. Doluluk ve arıza bilgisi yoktur. */
data class Station(val name: String, val lat: Double, val lon: Double, val kw: Int?, val ccs: Boolean, val atM: Double = 0.0, val offM: Double = 0.0) {
    val label get() = name + (kw?.let { " · $it kW" } ?: "") + if (ccs) " · CCS" else " · soketi belirsiz"
}

/** Şarj durağı seçimi. İstasyonlar OpenStreetMap'ten gelir; eksik ya da eski olabilir. */
internal object ChargeStop {
    const val RESERVE = 10 // durağa varınca kalması istenen yüzde
    private const val ROAD = 0.9 // otoyolda menzil göstergedekinden kısa kalır
    const val OFF_M = 2500.0

    /** Yüzde [RESERVE] kalana kadar gidilebilecek yol (m); veri eksikse null */
    fun reachM(soc: Int?, rangeKm: Int?): Double? {
        if (soc == null || soc !in 1..100 || rangeKm == null || rangeKm <= 0) return null
        return rangeKm * 1000.0 * ((soc - RESERVE).coerceAtLeast(0) / soc.toDouble()) * ROAD
    }

    /** Durakta %80'e şarj edilirse hedefe %[RESERVE] ile varılır mı; veri eksikse null */
    fun oneIsEnough(soc: Int?, rangeKm: Int?, afterStopM: Double): Boolean? =
        if (soc == null || soc !in 1..100 || rangeKm == null || rangeKm <= 0) null
        else afterStopM <= rangeKm * 1000.0 / soc * (80 - RESERVE) * ROAD

    private fun meters(aLat: Double, aLon: Double, bLat: Double, bLon: Double) =
        hypot((bLat - aLat) * 111_195, (bLon - aLon) * 111_195 * cos((aLat + bLat) / 2 * PI / 180))

    /** Rota noktalarının baştan uzaklıkları */
    fun along(points: List<Pair<Double, Double>>): DoubleArray {
        val d = DoubleArray(points.size)
        for (i in 1 until points.size) d[i] = d[i - 1] + meters(points[i - 1].second, points[i - 1].first, points[i].second, points[i].first)
        return d
    }

    /** Aranacak yol parçası: menzilin ilk üçte biri atlanır (kısa menzilde baştan aranır) */
    private fun from(reachM: Double) = if (reachM < 80_000) 0.0 else reachM * .33

    /** Overpass sorgusu: rota çizgisinin 3 km çevresi, yalnızca yetişilebilen parça */
    fun query(points: List<Pair<Double, Double>>, reachM: Double): String? {
        val d = along(points)
        val part = points.indices.filter { d[it] in from(reachM)..reachM }
        if (part.isEmpty()) return null
        val picked = ArrayList<Int>(); var last = -1e9
        for (i in part) if (d[i] - last >= 4000 || i == part.last()) { picked += i; last = d[i] }
        val line = picked.joinToString(",") { String.format(Locale.US, "%.5f,%.5f", points[it].second, points[it].first) }
        return "[out:json][timeout:25];nwr[amenity=charging_station](around:3000,$line);out center tags 500;"
    }

    fun parse(json: String): List<Station> {
        val a = JSONObject(json).optJSONArray("elements") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i); val c = o.optJSONObject("center") ?: o; val t = o.optJSONObject("tags") ?: return@mapNotNull null
            if (!c.has("lat") || !c.has("lon")) return@mapNotNull null
            fun tag(k: String) = t.optString(k)
            val sockets = t.keys().asSequence().filter { it.startsWith("socket:") && tag(it) != "no" }.toList()
            val ccs = sockets.any { it.startsWith("socket:type2_combo") } || tag("socket").contains("combo")
            val name = listOf("name", "brand", "operator").firstNotNullOfOrNull { tag(it).ifBlank { null } } ?: "Şarj istasyonu"
            val closed = tag("proposed") == "yes" || tag("access") in setOf("no", "private") || tag("motorcar") == "no" || tag("disused") == "yes" || "sandalye" in name.lowercase(Locale("tr"))
            // ET5 hızlı şarjda CCS2 kullanır; soketi yazılı olup CCS'i olmayan yavaş istasyon elenir
            if (closed || !ccs && (sockets.isNotEmpty() || tag("socket").isNotBlank())) return@mapNotNull null
            val kw = sockets.filter { it.startsWith("socket:type2_combo") && it.endsWith("output") }.mapNotNull { Regex("\\d+").find(tag(it))?.value?.toIntOrNull() }.maxOrNull()?.takeIf { it in 10..1000 }
            Station(name.take(40), c.getDouble("lat"), c.getDouble("lon"), kw, ccs)
        }
    }

    /**
     * En uygun [max] istasyon. Önce CCS'i bilinen ve en az 50 kW olanlar, sonra en geç durulan. Tesla, başka marka kabul edip
     * etmediği bilinmediği için sona kalır. Birbirine 5 km'den yakın olanlardan biri gösterilir.
     */
    fun choose(all: List<Station>, points: List<Pair<Double, Double>>, reachM: Double, max: Int = 3): List<Station> {
        if (points.size < 2) return emptyList()
        val d = along(points)
        val near = all.mapNotNull { s ->
            var best = Double.MAX_VALUE; var at = 0.0
            for (i in 1 until points.size) {
                val (ax, ay) = points[i - 1]; val (bx, by) = points[i]
                val k = cos(s.lat * PI / 180)
                val dx = (bx - ax) * k; val dy = by - ay; val len = dx * dx + dy * dy
                val t = if (len == 0.0) 0.0 else ((((s.lon - ax) * k) * dx + (s.lat - ay) * dy) / len).coerceIn(0.0, 1.0)
                val m = hypot((s.lon - ax) * k - t * dx, s.lat - ay - t * dy) * 111_195
                if (m < best) { best = m; at = d[i - 1] + t * (d[i] - d[i - 1]) }
            }
            s.copy(atM = at, offM = best).takeIf { best <= OFF_M && at + best <= reachM && at >= from(reachM) && at < d.last() - 2000 }
        }
        fun rank(s: Station) = when { s.name.contains("tesla", true) || s.name.contains("supercharger", true) -> 3; s.ccs && (s.kw ?: 0) >= 50 -> 0; s.ccs -> 1; else -> 2 }
        val out = ArrayList<Station>()
        for (s in near.sortedWith(compareBy({ rank(it) }, { -it.atM }))) {
            if (out.none { kotlin.math.abs(it.atM - s.atM) < 5000 }) out += s
            if (out.size == max) break
        }
        return out
    }
}
