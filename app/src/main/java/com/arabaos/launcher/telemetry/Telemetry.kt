package com.arabaos.launcher.telemetry

// 0.9.30 entegrasyon paketi (ChatGPT) · veri durumu, dönüşümler ve kaynak doğrulama. Android'e bağımlı değildir.

enum class DataStatus { LIVE, WAITING, UNAVAILABLE, SIMULATED, UNSUPPORTED, PERMISSION_DENIED, UNVERIFIED, STALE }

data class VehicleValue<T>(val value: T?, val status: DataStatus, val timestamp: Long) {
    /** [now] ve [timestamp] elapsedRealtime (ms). Süresi geçen canlı değer STALE olur. */
    fun currentStatus(now: Long, timeout: Long = 10_000L): DataStatus =
        if (status == DataStatus.LIVE && (now < timestamp || now - timestamp > timeout)) DataStatus.STALE else status
}

object VehiclePropertyIds {
    const val MAKE = 0x11100101
    const val EV_BATTERY_CAPACITY = 0x11600106
    const val EV_BATTERY_LEVEL = 0x11600309
    const val EV_CHARGE_RATE = 0x1160030C
    const val RANGE_REMAINING = 0x11600308
    const val VEHICLE_SPEED = 0x11600207
    const val ODOMETER = 0x11600204
    const val GEAR_SELECTION = 0x11400400
    const val CURRENT_GEAR = 0x11400401
    const val PARKING_BRAKE = 0x11200402
    const val NIGHT_MODE = 0x11200407
}

object GearDecoder {
    fun decode(value: Int?): String = when (value) {
        1 -> "N"; 2 -> "R"; 4 -> "P"; 8 -> "D"
        16 -> "1"; 32 -> "2"; 64 -> "3"; 128 -> "4"; 256 -> "5"; 512 -> "6"
        else -> "—"
    }
}

object VehicleCalculator {
    /** Seviye ve kapasite aynı birimde olmalıdır (Wh). Tutarsız değerde null. */
    fun batteryPercent(level: Double?, capacity: Double?): Double? {
        if (level == null || capacity == null || !level.isFinite() || !capacity.isFinite()) return null
        if (capacity <= 0 || level < 0 || level > capacity) return null
        return level / capacity * 100.0
    }

    /** m/s → km/sa */
    fun speedKmh(value: Double?): Double? = value?.takeIf { it.isFinite() }?.let { kotlin.math.abs(it) * 3.6 }

    /** m → km */
    fun rangeKm(value: Double?): Double? = value?.takeIf { it.isFinite() && it >= 0 }?.div(1000.0)

    /** Standart Car HAL'da zaten km */
    fun odometerKm(value: Double?): Double? = value?.takeIf { it.isFinite() && it >= 0 }

    /** mW → kW */
    fun chargePowerKw(value: Double?): Double? = value?.takeIf { it.isFinite() }?.div(1_000_000.0)
}

object VehicleSourceValidator {
    fun validate(vehicleMake: String?, independentlyVerified: Boolean): DataStatus {
        val name = vehicleMake?.trim()?.lowercase(java.util.Locale.ROOT) ?: ""
        return when {
            "toy vehicle" in name || "emulator" in name || "simulator" in name -> DataStatus.SIMULATED
            name.isBlank() || !independentlyVerified -> DataStatus.UNVERIFIED
            else -> DataStatus.LIVE
        }
    }
}
