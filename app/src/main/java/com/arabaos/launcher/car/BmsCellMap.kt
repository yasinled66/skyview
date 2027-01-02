package com.arabaos.launcher.car

import com.arabaos.launcher.telemetry.DataStatus
import kotlin.math.roundToInt

/** Read-only, operator-confirmed mapping. Never guessed from a UI or a min/max pair. */
internal data class CellSource(val cell: Int, val propertyId: Int, val areaId: Int, val millivolts: Boolean)
internal object BmsCellMap {
    fun parse(text: String): List<CellSource>? = runCatching {
        val lines = text.removePrefix("\uFEFF").lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        require(lines.firstOrNull() == "cell;propertyId;areaId;unit")
        require(lines.size in 2..97)
        fun hex(s: String): Int {
            require(s.matches(Regex("0x[0-9A-Fa-f]{1,8}")))
            return s.substring(2).toLong(16).also { require(it <= Int.MAX_VALUE) }.toInt()
        }
        val result = lines.drop(1).map { line ->
            val a = line.split(';').map { it.trim() }
            require(a.size == 4)
            val cell = a[0].toInt()
            val prop = hex(a[1])
            val area = hex(a[2])
            require(cell in 1..96 && (prop and 0xF0000000.toInt()) in setOf(0x10000000, 0x20000000))
            require((prop and 0x00ff0000) in setOf(0x00400000, 0x00600000))
            require(a[3] in setOf("mV", "V"))
            CellSource(cell, prop, area, a[3] == "mV")
        }
        require(result.map { it.cell }.distinct().size == result.size)
        require(result.map { it.propertyId to it.areaId }.distinct().size == result.size)
        result.sortedBy { it.cell }
    }.getOrNull()

    fun value(raw: Any?, millivolts: Boolean): Int? {
        val n = (raw as? Number)?.toDouble() ?: return null
        val mv = if (millivolts) n else n * 1000.0
        return mv.takeIf { it.isFinite() && it in 100.0..6000.0 }?.roundToInt()
    }

    fun canRead(status: DataStatus, gear: String?, speed: Int?): Boolean =
        status == DataStatus.LIVE && gear == "P" && speed == 0

    fun visible(value: Int?, ageMs: Long, allowed: Boolean): Int? =
        value?.takeIf { allowed && ageMs in 0L..20_000L }
}
