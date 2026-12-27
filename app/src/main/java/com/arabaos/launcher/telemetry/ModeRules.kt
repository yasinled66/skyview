package com.arabaos.launcher.telemetry

/** Uyku / Parti / Kamp modlarının saf kuralları */
internal object ModeRules {
    /** GPS'in park hâlinde gösterebildiği küçük sapma hareket sayılmaz */
    fun moving(gpsKmh: Int?, carKmh: Int?): Boolean = maxOf(gpsKmh ?: 0, carKmh ?: 0) > 5
    fun lowBattery(percent: Int?): Boolean = percent != null && percent <= 20
}
