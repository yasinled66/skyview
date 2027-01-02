package com.arabaos.launcher.car

import android.content.Context
import com.arabaos.launcher.net.SafeTime
import com.arabaos.launcher.telemetry.DataStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** One comparable pair of extrema, never extrapolated to individual cells. */
internal data class CellSample(val day: LocalDate, val low: Int, val high: Int, val soc: Int?, val temperature: Float?) {
    val delta get() = high - low
    fun encode() = listOf(day, low, high, soc ?: "", temperature ?: "").joinToString("|")

    companion object {
        fun create(day: LocalDate, status: DataStatus, minV: Float?, maxV: Float?, soc: Int?, temp: Float?): CellSample? {
            if (status != DataStatus.LIVE || minV == null || maxV == null ||
                minV !in .1f..6f || maxV !in minV..6f) return null
            return CellSample(day, (minV * 1000).roundToInt(), (maxV * 1000).roundToInt(),
                soc?.takeIf { it in 0..100 }, temp?.takeIf { it in -50f..100f })
        }
        fun decode(line: String): CellSample? = runCatching {
            val f = line.split('|')
            require(f.size == 5)
            create(LocalDate.parse(f[0]), DataStatus.LIVE, f[1].toInt()/1000f, f[2].toInt()/1000f,
                f[3].toIntOrNull(), f[4].toFloatOrNull())
        }.getOrNull()
    }
}

internal object CellSeries {
    fun append(records: List<CellSample>, item: CellSample): List<CellSample> =
        (records + item).associateBy { it.day }.values.sortedBy { it.day }.takeLast(90)

    /** Missing dates stay empty. Each week uses the mean of the available daily observations. */
    fun points(records: List<CellSample>, today: LocalDate, weekly: Boolean): List<Pair<LocalDate, Int?>> {
        val span = if (weekly) 7 else 1
        val anchor = if (weekly) today.minusDays(today.dayOfWeek.value - 1L) else today
        return (if (weekly) 7 downTo 0 else 6 downTo 0).map { i ->
            val day = anchor.minusDays(i * span.toLong())
            val group = records.filter { it.day >= day && it.day < day.plusDays(span.toLong()) && it.day <= today }
            day to group.takeIf { it.isNotEmpty() }?.map { it.delta }?.average()?.roundToInt()
        }
    }
}

/** Anlık min/max yalnızca iki farklı atanmış ve doğrulanmış kaynaktan gelir. */
internal object LiveCellBounds {
    fun read(status: DataStatus, lowId: Int?, highId: Int?, low: Float?, high: Float?): Pair<Int, Int>? {
        if (status != DataStatus.LIVE || lowId == null || highId == null || lowId == highId ||
            low == null || high == null || low !in .1f..6f || high !in low..6f) return null
        return (low * 1000).roundToInt() to (high * 1000).roundToInt()
    }

    fun read(v: VehicleRepo.Vehicle): Pair<Int, Int>? = read(
        VehicleRepo.dataStatus(v), Telemetry.assigned["cell_min"]?.id, Telemetry.assigned["cell_max"]?.id,
        Telemetry.value(v, "cell_min"), Telemetry.value(v, "cell_max")
    )
}

internal object CellHistory {
    private const val KEY = "daily_v1"
    private val samples = MutableStateFlow<List<CellSample>>(emptyList())
    val history = samples.asStateFlow()
    private var lastAt = -1L
    private lateinit var storage: android.content.SharedPreferences

    fun init(context: Context) {
        storage = context.getSharedPreferences("cell_history", Context.MODE_PRIVATE)
        samples.value = storage.getString(KEY, null).orEmpty().lineSequence().take(90)
            .mapNotNull(CellSample::decode).distinctBy { it.day }.sortedBy { it.day }.toList()
    }

    fun today(): LocalDate? {
        if (SafeTime.systemWrong() && SafeTime.gpsNow() == null) return null
        return Instant.ofEpochMilli(SafeTime.now()).atZone(ZoneId.systemDefault()).toLocalDate()
    }

    fun onVehicle(v: VehicleRepo.Vehicle) {
        if (v.extra.isEmpty() || VehicleRepo.dataStatus(v) != DataStatus.LIVE) return
        val min = Telemetry.assigned["cell_min"] ?: return
        val max = Telemetry.assigned["cell_max"] ?: return
        if (min.id == max.id) return
        val day = today() ?: return
        val old = samples.value
        if (old.lastOrNull()?.day == day && lastAt >= 0 && v.readAt - lastAt < 900_000L) return
        val item = CellSample.create(day, DataStatus.LIVE, v.extra[min.id]?.times(min.scale),
            v.extra[max.id]?.times(max.scale), v.socPct, Telemetry.value(v, "bat_t")) ?: return
        lastAt = v.readAt
        val updated = CellSeries.append(old, item)
        if (updated == old) return
        storage.edit().putString(KEY, updated.joinToString("\n") { it.encode() }).apply()
        samples.value = updated
    }
}

/** A user-selected service measurement is distinct from live telemetry. */
internal data class ServiceCells(val date: LocalDate, val bms: String?, val mv: List<Int>) {
    companion object {
        fun parse(text: String): ServiceCells? = runCatching {
            val lines = text.removePrefix("\uFEFF").lineSequence().map { it.trim() }
                .filter { it.isNotEmpty() }.toList()
            require(lines.size == 98)
            val header = lines.first().split(';')
            require(header.size == 2 && lines[1] == "cell;mV")
            val date = LocalDate.parse(header[0], DateTimeFormatter.ISO_LOCAL_DATE)
            val version = header[1].trim().takeIf { it.isNotEmpty() && it != "-" }
            require(version == null || version.matches(Regex("[A-Za-z0-9._-]{1,24}")))
            val values = lines.drop(2).mapIndexed { i, line ->
                val pair = line.split(';')
                require(pair.size == 2 && pair[0].toInt() == i + 1)
                pair[1].toInt().also { require(it in 100..6000) }
            }
            ServiceCells(date, version, values)
        }.getOrNull()
    }
}
