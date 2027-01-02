package com.arabaos.launcher.drive

import android.location.Location
import com.arabaos.launcher.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TripState(
    val tripAKm: Double = 0.0,   // Güncel: her açılışta sıfırdan başlar
    val tripBKm: Double = 0.0,   // Biriken: kalıcı, elle sıfırlanır
    val activeSec: Long = 0,     // hareket halinde geçen süre
    val parkSec: Long = 0,       // duran halde geçen süre
)

/**
 * Yol sayacı. Mesafe aracın kendi sayacından değil GPS'ten hesaplanır: tünelde ve kötü sinyalde
 * biraz eksik sayabilir.
 */
object TripRepo {
    private const val MOVING_KMH = 3
    private const val MAX_ACCURACY_M = 30f

    private val _state = MutableStateFlow(TripState())
    val state: StateFlow<TripState> = _state

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var ticker: Job? = null
    private var lastGood: Location? = null

    fun start() {
        flush() // ekran yenilenirken henüz yazılmamış kilometre kaybolmasın
        _state.value = _state.value.copy(tripBKm = Prefs.getDouble("tripB"))
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive) {
                delay(1000)
                val moving = (SpeedRepo.state.value.kmh ?: 0) >= MOVING_KMH
                if (!moving) flush()
                val s = _state.value
                _state.value = if (moving) s.copy(activeSec = s.activeSec + 1) else s.copy(parkSec = s.parkSec + 1)
            }
        }
    }

    fun stop() { ticker?.cancel() }

    internal fun onLocation(loc: Location, kmh: Int?) {
        if (loc.hasAccuracy() && loc.accuracy > MAX_ACCURACY_M) return
        val prev = lastGood
        lastGood = loc
        if (prev == null || (kmh ?: 0) < MOVING_KMH) return
        val km = prev.distanceTo(loc) / 1000.0
        // Sinyal sıçraması: iki konum arası 250 km/sa'ten hızlı gidilmiş gibi görünüyorsa sayma
        val hours = (loc.time - prev.time) / 3_600_000.0
        if (hours <= 0 || km / hours > 250.0) return
        val s = _state.value
        val newB = s.tripBKm + km
        _state.value = s.copy(tripAKm = s.tripAKm + km, tripBKm = newB)
        // Her konumda (saniyede iki kez) yazmak yavaş depolamada ekranı takıyordu; en çok 10 sn'de bir yazılır
        val now = android.os.SystemClock.elapsedRealtime()
        if (saveDue(now, savedAt)) { savedAt = now; Prefs.putDouble("tripB", newB) } else dirty = true
    }

    private const val SAVE_MS = 10_000L
    private var savedAt: Long? = null
    private var dirty = false
    internal fun saveDue(now: Long, last: Long?) = last == null || now - last >= SAVE_MS

    /** Bekleyen kilometreyi yazar: araç durunca ve ekran arkaya geçince */
    fun flush() {
        if (!dirty) return
        dirty = false; savedAt = android.os.SystemClock.elapsedRealtime()
        Prefs.putDouble("tripB", _state.value.tripBKm)
    }

    fun resetA() { _state.value = _state.value.copy(tripAKm = 0.0) }
    fun resetB() {
        _state.value = _state.value.copy(tripBKm = 0.0); dirty = false
        Prefs.putDouble("tripB", 0.0)
    }
    fun resetTimes() { _state.value = _state.value.copy(activeSec = 0, parkSec = 0) }
}
