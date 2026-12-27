package com.arabaos.launcher.car

import com.arabaos.launcher.telemetry.VehiclePropertyIds

/**
 * `dumpsys car_service` metninden özelliklerin son değerleri (saf fonksiyon, test edilir). Yalnızca okur.
 * Aynı özellik birden çok satırda geçerse "lastEvent" satırı (aracın gönderdiği son değer) geçerlidir.
 */
internal object CarDump {
    class Values(val floats: Map<Int, Float>, val ints: Map<Int, Int>, val make: String?)

    val ID = Regex("(?i)0x(11[0-9a-f]{6})")
    val FLOAT = Regex("floatValues:\\s*\\[\\s*(-?[0-9.]+(?:[eE][+-]?[0-9]+)?)")
    val INT = Regex("int32Values:\\s*\\[\\s*(-?\\d+)")
    val MVAL = Regex("mValue=(-?[0-9.]+(?:[eE][+-]?[0-9]+)?)")
    private val STR = Regex("string(?:Value)?\\s*[:=]\\s*\"?([^,\\]}\"]+)")

    fun parse(text: String): Values {
        val f = HashMap<Int, Float>(); val n = HashMap<Int, Int>(); val sure = HashSet<Int>(); var make: String? = null
        for (line in text.lineSequence()) {
            val id = ID.find(line)?.groupValues?.get(1)?.toLong(16)?.toInt() ?: continue
            val last = line.contains("lastEvent")
            val fv = FLOAT.find(line)?.groupValues?.get(1)?.toFloatOrNull()
            val iv = INT.find(line)?.groupValues?.get(1)?.toIntOrNull()
            if (id == VehiclePropertyIds.MAKE) { STR.find(line)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }?.let { make = it }; continue }
            if ((fv != null || iv != null) && (last || id !in sure)) {
                if (fv != null) f[id] = fv
                if (iv != null) n[id] = iv
                if (last) sure += id
            }
            if (id !in sure) MVAL.find(line)?.groupValues?.get(1)?.toFloatOrNull()?.let { f.putIfAbsent(id, it) }
        }
        return Values(f, n, make)
    }
}

/** Bagaj ve koltuk için park koşulu (saf fonksiyon, test edilir) */
internal object ParkRule {
    /**
     * Engel varsa nedeni, yoksa null. [gear]: üreticinin vites verisinden (ya da doğrulanmış kaynaktan) son 10 sn'de okunan harf.
     * Hız 0 okunmuş olmalı; araç hızı hiç yoksa GPS hızı aranır.
     */
    fun block(fresh: Boolean, gear: String?, carKmh: Int?, gpsKmh: Int?): String? = when {
        !fresh || gear == null -> "vites okunamıyor"
        gear != "P" -> "vites $gear konumunda, P olmalı"
        (carKmh ?: 0) > 0 || (gpsKmh ?: 0) > 3 -> "araç hareketli"
        carKmh == null && gpsKmh == null -> "hız okunamıyor"
        else -> null
    }
}

/** Test aracı gibi görünen araçta tek bir değerin durumu: üreticinin kendi özelliğinden geliyorsa gerçektir */
internal object MakerField {
    fun status(real: Boolean, stale: Boolean) = when {
        !real -> com.arabaos.launcher.telemetry.DataStatus.SIMULATED
        stale -> com.arabaos.launcher.telemetry.DataStatus.STALE
        else -> com.arabaos.launcher.telemetry.DataStatus.LIVE
    }
}
