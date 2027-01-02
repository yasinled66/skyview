package com.arabaos.launcher.telemetry

/** Telefon paylaşımında doğrulanmış alanlar için ekranla aynı 20 saniyelik sınır. */
internal object PhoneTelemetryPolicy {
    fun fresh(status: String, ageMs: Long): Boolean =
        status == "ok" && ageMs in 0L..20_000L

    fun share(status: DataStatus): Boolean = status == DataStatus.LIVE
}
