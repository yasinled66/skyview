package com.arabaos.launcher.ui

import android.location.Location
import kotlin.math.cos
import kotlin.math.hypot

/** Duran araçta GPS titremesi haritayı yeniden çizdirmesin diye iki konumun harita için aynı sayılıp sayılmadığı. */
internal object MapFix {
    fun same(a: Location?, b: Location?): Boolean {
        if (a == null || b == null) return a == null && b == null
        return same(a.latitude, a.longitude, a.bearing, a.speed.takeIf { a.hasSpeed() }, b.latitude, b.longitude, b.bearing, b.speed.takeIf { b.hasSpeed() })
    }

    /** Hız metre/saniye. Hız bilinmiyorsa ya da araç hareketliyse her konum çizilir. */
    fun same(lat1: Double, lon1: Double, dir1: Float, v1: Float?, lat2: Double, lon2: Double, dir2: Float, v2: Float?): Boolean {
        if (v1 == null || v2 == null || v1 > STILL || v2 > STILL) return lat1 == lat2 && lon1 == lon2 && dir1 == dir2 && v1 == v2
        val y = (lat2 - lat1) * 111_320; val x = (lon2 - lon1) * 111_320 * cos(Math.toRadians(lat1))
        return hypot(x, y) < 4.0
    }
    private const val STILL = 0.8f
}
