package com.arabaos.launcher.drive

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

data class SpeedState(
    val kmh: Int? = null,      // null: GPS sinyali yok
    val limit: Int? = null,    // null: bu yolda sınır bilgisi yok
    val running: Boolean = false,
) {
    val over: Boolean get() = kmh != null && limit != null && kmh > limit + SpeedRepo.TOLERANCE_KMH
}

/** GPS'ten anlık hızı okur, OSM'den hız sınırını sorar, sınır aşılınca bir kez bip sesi çalar. */
object SpeedRepo {
    /** Sınırın bu kadar üstüne çıkınca uyarır (GPS ve gösterge farkı için pay). */
    const val TOLERANCE_KMH = 5

    private const val LIMIT_MIN_INTERVAL_MS = 15_000L
    private const val LIMIT_MIN_DISTANCE_M = 150f
    private const val FIX_TIMEOUT_MS = 5_000L

    private val _state = MutableStateFlow(SpeedState())
    val state: StateFlow<SpeedState> = _state

    /** Son GPS konumu (hava durumu ve harita araması kullanır). */
    private val _position = MutableStateFlow<Location?>(null)
    val position: StateFlow<Location?> = _position

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var manager: LocationManager? = null
    private var last: Location? = null
    private var lastQueryAt: Location? = null
    private var lastQueryTime = 0L
    private var limitJob: Job? = null
    private var fixTimeout: Job? = null
    private var wasOver = false
    private var tone: ToneGenerator? = null

    // minSdk 28'de LocationListener'ın tüm metotları zorunlu; lambda kullanılırsa eski Android'de çöker.
    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) { com.arabaos.launcher.net.SafeTime.update(location); onLocation(location) }
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) { setSpeed(null) }
    }

    // GPS yokken (kapalı otopark, ilk açılış) konumu ağdan/son bilinen konumdan al; yalnızca harita için, hız ve trip'e katılmaz
    private val coarse = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val gps = last
            if (gps == null || android.os.SystemClock.elapsedRealtime() - gps.elapsedRealtimeNanos / 1_000_000 > 10_000) _position.value = location
        }
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    fun hasPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun start(context: Context) {
        if (manager != null || !hasPermission(context)) return
        val lm = context.applicationContext.getSystemService(LocationManager::class.java) ?: return
        runCatching {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500L, 0f, listener, Looper.getMainLooper())
        }.onSuccess {
            manager = lm
            _state.value = _state.value.copy(running = true)
            // Açılışta son bilinen konumu hemen göster (harita, hava, yer adı); hız ve trip'e katılmaz
            if (_position.value == null) {
                runCatching { lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
                    ?.also { com.arabaos.launcher.net.SafeTime.update(it) }
                    ?.let { _position.value = it }
            }
            // Ek kaynaklar: ağ konumu ve pasif konum (GPS fix'i gelene kadar harita boş kalmasın)
            for (p in listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)) {
                runCatching {
                    if (lm.allProviders.contains(p)) {
                        lm.requestLocationUpdates(p, 5_000L, 0f, coarse, Looper.getMainLooper())
                        if (_position.value == null) lm.getLastKnownLocation(p)?.let { _position.value = it }
                    }
                }
            }
        }
    }

    fun stop() {
        manager?.removeUpdates(listener)
        runCatching { manager?.removeUpdates(coarse) }
        manager = null
        fixTimeout?.cancel()
        limitJob?.cancel()
        last = null
        _state.value = SpeedState()
        wasOver = false
    }

    private fun onLocation(loc: Location) {
        val prev = last
        last = loc
        val mps: Float? = when {
            loc.hasSpeed() -> loc.speed
            prev != null && loc.time > prev.time -> prev.distanceTo(loc) / ((loc.time - prev.time) / 1000f)
            else -> null
        }
        // 3 km/sa altını 0 göster: duran araçta GPS titremesini gizler.
        val kmh = mps?.let { (it * 3.6f).roundToInt() }?.let { if (it < 3) 0 else it }
        setSpeed(kmh)
        _position.value = loc
        TripRepo.onLocation(loc, kmh)

        fixTimeout?.cancel()
        fixTimeout = scope.launch {
            delay(FIX_TIMEOUT_MS)
            setSpeed(null)
        }
        maybeQueryLimit(loc)
    }

    private fun maybeQueryLimit(loc: Location) {
        if (limitJob?.isActive == true) return
        val now = SystemClock.elapsedRealtime()
        val q = lastQueryAt
        if (q != null && (now - lastQueryTime < LIMIT_MIN_INTERVAL_MS || q.distanceTo(loc) < LIMIT_MIN_DISTANCE_M)) return
        lastQueryAt = loc
        lastQueryTime = now
        limitJob = scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { OsmSpeedLimit.query(loc.latitude, loc.longitude) }
            }
            // Ağ hatasında eski sınırı koru; "bilgi yok" cevabında temizle.
            result.onSuccess { publish(_state.value.copy(limit = it)) }
        }
    }

    private fun setSpeed(kmh: Int?) = publish(_state.value.copy(kmh = kmh))

    private fun publish(s: SpeedState) {
        _state.value = s
        if (s.over && !wasOver) beep()
        wasOver = s.over
    }

    private fun beep() {
        runCatching {
            val t = tone ?: ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90).also { tone = it }
            t.startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
        }
    }
}
