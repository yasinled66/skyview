package com.arabaos.launcher.telemetry

object DashboardLayout {
    /** Sol taraf (menü + araç paneli) ve harita; ekran genişliğine oran */
    const val VEHICLE_PANEL_WEIGHT = 0.42f
    const val MAP_PANEL_WEIGHT = 0.58f

    const val MEDIA_MAX_WIDTH_DP = 640
    const val MEDIA_HEIGHT_DP = 72

    const val GEAR_TEXT_SIZE_SP = 28
    const val SPEED_TEXT_SIZE_SP = 64
    const val BATTERY_TEXT_SIZE_SP = 32

    fun statusLabel(status: DataStatus): String = when (status) {
        DataStatus.LIVE -> "CANLI"
        DataStatus.WAITING -> "BEKLENİYOR"
        DataStatus.UNAVAILABLE -> "VERİ YOK"
        DataStatus.SIMULATED -> "TEST"
        DataStatus.UNSUPPORTED -> "DESTEKLENMİYOR"
        DataStatus.PERMISSION_DENIED -> "İZİN YOK"
        DataStatus.UNVERIFIED -> "DOĞRULANMADI"
        DataStatus.STALE -> "GÜNCEL DEĞİL"
    }

    /** Değerin ekranda gösterilebildiği durumlar; diğerlerinde "—" */
    fun displayGear(gear: String?, status: DataStatus, speedKmh: Int?): String? =
        gear?.takeIf { status == DataStatus.LIVE && it in listOf("P", "R", "N", "D") &&
            !(it == "P" && (speedKmh ?: 0) > 3) }

    fun showsValue(status: DataStatus) =
        status == DataStatus.LIVE || status == DataStatus.SIMULATED || status == DataStatus.UNVERIFIED

    /** Değer yoksa yalnızca "—" (yanına işaret konmaz) */
    fun displayValue(value: String?, status: DataStatus): String = when {
        value == null || !showsValue(status) -> "—"
        status == DataStatus.SIMULATED -> "$value (TEST)"
        status == DataStatus.UNVERIFIED -> "$value (?)"
        else -> value
    }
}
