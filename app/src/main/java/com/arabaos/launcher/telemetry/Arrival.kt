package com.arabaos.launcher.telemetry

import kotlin.math.roundToInt

/** Varıştaki şarj tahmini. Yalnızca canlı batarya, canlı menzil ve etkin bir SkyView rotası varken hesaplanır. */
internal object Arrival {
    /** Varışta kalması beklenen yüzde; menzil yetmiyorsa 0. Veri eksikse null (tahmin uydurulmaz). */
    fun soc(soc: Int?, rangeKm: Int?, remainingM: Double?): Int? {
        if (soc == null || soc !in 0..100 || rangeKm == null || rangeKm <= 0) return null
        if (remainingM == null || !remainingM.isFinite() || remainingM < 0) return null
        return (soc * (1 - remainingM / 1000 / rangeKm)).roundToInt().coerceIn(0, soc)
    }

    /** Hava 3° ve altındaysa yolda buz olabilir (gölge ve köprülerde yol havadan soğuktur) */
    fun icy(outsideC: Int): Boolean = outsideC in -40..3
}

/** Araç resminin arkasındaki gökyüzü; saate göre değişir. */
internal enum class SkyTone(val top: Long, val horizon: Long, val hills: Long, val ground: Long) {
    DAWN(0xFF3B4F86, 0xFFF4B08E, 0xFF6C5F7C, 0xFF45465A),
    DAY(0xFF3F8FD2, 0xFFBFE0F2, 0xFF6F9C9A, 0xFF7F8B93),
    DUSK(0xFF3A2F66, 0xFFFF9A5C, 0xFF5A3F62, 0xFF35323F),
    NIGHT(0xFF0B1230, 0xFF31457A, 0xFF1B2745, 0xFF141924);

    companion object {
        fun at(hour: Int) = when (hour) {
            in 5..7 -> DAWN
            in 8..16 -> DAY
            in 17..19 -> DUSK
            else -> NIGHT
        }
    }
}
