package com.arabaos.launcher.telemetry

import android.os.SystemClock
import com.arabaos.launcher.car.LiveDiag
import com.arabaos.launcher.car.VehicleRepo
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Teşhis ekranı için sensör sensör salt okuma: ham değer, dönüştürülmüş değer, birim, okuma zamanı,
 * erişim durumu, kaynak ve hata. Kimlik (VIN), konum, anahtar ya da parola okunmaz ve yazılmaz.
 */
object SensorDiag {
    /** [timeoutMs]: sensörün güncelleme sıklığına göre. Sabit bilgiler (marka, kapasite) uzun süre geçerlidir. */
    class Def(val id: Int, val title: String, val rawUnit: String, val timeoutMs: Long, val convert: (Any) -> String?)

    data class Row(val def: Def, val value: VehicleValue<Any>, val status: DataStatus, val source: String, val error: String?)

    private val TR = Locale("tr", "TR")
    private fun num(x: Any) = (x as? Number)?.toDouble()
    private fun f(v: Double?, unit: String) = v?.let { String.format(TR, "%.1f %s", it, unit) }
    private fun onOff(x: Any) = when (x) { true, 1 -> "açık"; false, 0 -> "kapalı"; else -> null }

    private const val STATIC = 600_000L
    val DEFS = listOf(
        Def(VehiclePropertyIds.MAKE, "Araç markası", "metin", STATIC) { it.toString() },
        Def(VehicleRepo.ACTUAL_SOC, "Batarya yüzdesi (üretici)", "%", 30_000L) { x -> f(num(x)?.takeIf { it in 0.0..100.0 }, "%") },
        Def(VehiclePropertyIds.EV_BATTERY_LEVEL, "Batarya enerjisi", "Wh", 30_000L) { x -> f(num(x)?.takeIf { it.isFinite() }?.div(1000), "kWh") },
        Def(VehiclePropertyIds.EV_BATTERY_CAPACITY, "Batarya kapasitesi", "Wh", STATIC) { x -> f(num(x)?.takeIf { it.isFinite() }?.div(1000), "kWh") },
        Def(VehiclePropertyIds.EV_CHARGE_RATE, "Şarj gücü", "mW", 10_000L) { f(VehicleCalculator.chargePowerKw(num(it)), "kW") },
        Def(VehiclePropertyIds.RANGE_REMAINING, "Kalan menzil", "m", 30_000L) { f(VehicleCalculator.rangeKm(num(it)), "km") },
        Def(VehicleRepo.RESIDUAL_KM, "Kalan menzil (üretici)", "km", 30_000L) { x -> f(num(x)?.takeIf { it.isFinite() }, "km") },
        Def(VehiclePropertyIds.VEHICLE_SPEED, "Hız", "m/s", 10_000L) { f(VehicleCalculator.speedKmh(num(it)), "km/sa") },
        Def(VehiclePropertyIds.ODOMETER, "Toplam km", "km", 30_000L) { f(VehicleCalculator.odometerKm(num(it)), "km") },
        Def(com.arabaos.launcher.car.GearMap.LEVEL, "Vites (üretici, PRND göstergesi)", "kod", 10_000L) { com.arabaos.launcher.car.GearMap.level(num(it)?.toInt()) ?: "—" },
        Def(VehiclePropertyIds.GEAR_SELECTION, "Seçilen vites (yalnızca teşhis)", "kod", 10_000L) { GearDecoder.decode(num(it)?.toInt()) },
        Def(VehiclePropertyIds.CURRENT_GEAR, "Gerçek vites (yalnızca teşhis)", "kod", 10_000L) { GearDecoder.decode(num(it)?.toInt()) },
        Def(VehiclePropertyIds.PARKING_BRAKE, "Park freni", "açık/kapalı", 30_000L, ::onOff),
        Def(VehiclePropertyIds.NIGHT_MODE, "Gece modu", "açık/kapalı", 30_000L, ::onOff),
    )

    private val errors = ConcurrentHashMap<Int, String>()
    private val reader = ReadOnlyReader(VehicleRepo.backend, onError = { id, e -> errors[id] = LiveDiag.why(e) })

    /** Arka planda çağrılır (araç servisi yanıt verene kadar bekleyebilir) */
    fun snapshot(): List<Row> {
        val source = VehicleRepo.sourceStatus(VehicleRepo.state.value.make)
        return DEFS.map { d ->
            errors.remove(d.id)
            var v = reader.read(d.id, 0, source)
            var from = "android.car"
            if (v.value == null) VehicleRepo.adbRaw[d.id]?.let { (raw, at) -> v = VehicleValue(raw, source, at); from = "ADB (salt okunur)" }
            val now = SystemClock.elapsedRealtime()
            // Doğrulanmamış ve test değerleri de eskiyebilir: süresi geçen hiçbir değer güncel gösterilmez
            val old = v.value != null && now - v.timestamp > d.timeoutMs
            Row(d, v, if (old) DataStatus.STALE else v.currentStatus(now, d.timeoutMs), if (v.value == null) "yok" else from,
                errors[d.id] ?: if (v.value == null) "araç değer döndürmedi" else null)
        }
    }
}
