package com.arabaos.launcher.info

import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.os.SystemClock
import com.arabaos.launcher.drive.SpeedRepo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt

data class Weather(val tempC: Int?, val code: Int?, val place: String?)

/** Sıcaklık (Open-Meteo, ücretsiz) ve bulunulan yerin adı. 30 dakikada veya 5 km'de bir yenilenir. */
object WeatherRepo {
    private const val REFRESH_MS = 30 * 60_000L
    private const val REFRESH_DISTANCE_M = 5_000f

    private val _state = MutableStateFlow(Weather(null, null, null))
    val state: StateFlow<Weather> = _state

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var lastAt: Location? = null
    private var lastTime = 0L

    fun start(context: Context) {
        if (job?.isActive == true) return
        val app = context.applicationContext
        // Son kaydedilen hava durumunu hemen göster (açılışta "--" kalmasın)
        com.arabaos.launcher.data.Prefs.getString("weather")?.let { s ->
            runCatching { JSONObject(s) }.getOrNull()?.let { o ->
                _state.value = Weather(o.optInt("t").takeIf { o.has("t") }, o.optInt("c").takeIf { o.has("c") }, o.optString("p").ifBlank { null })
            }
        }
        // GPS gelmeden önce: cihazın bildiği son konum, o da yoksa kaydedilmiş konum
        scope.launch {
            if (SpeedRepo.position.value != null) return@launch
            val loc = lastKnown(app) ?: savedLocation() ?: return@launch
            var wait = 30_000L
            while (lastAt == null) {
                if (refresh(app, loc)) { lastAt = loc; lastTime = SystemClock.elapsedRealtime(); break }
                kotlinx.coroutines.delay(wait); wait = (wait * 2).coerceAtMost(REFRESH_MS)
            }
        }
        job = scope.launch {
            SpeedRepo.position.filterNotNull().collect { loc ->
                val prev = lastAt
                val due = prev == null ||
                    SystemClock.elapsedRealtime() - lastTime > REFRESH_MS ||
                    prev.distanceTo(loc) > REFRESH_DISTANCE_M
                if (due) {
                    lastAt = loc
                    lastTime = SystemClock.elapsedRealtime()
                    refresh(app, loc)
                }
            }
        }
    }

    /** true: hava durumu alındı */
    private suspend fun refresh(context: Context, loc: Location): Boolean = withContext(Dispatchers.IO) {
        val weather = runCatching { fetchWeather(loc.latitude, loc.longitude) }.getOrNull()
        val place = runCatching { placeName(context, loc) }.getOrNull()
        val old = _state.value
        val w = Weather(
            tempC = weather?.first ?: old.tempC,
            code = weather?.second ?: old.code,
            place = place ?: old.place,
        )
        _state.value = w
        if (weather != null) {
            val o = JSONObject().put("p", w.place ?: "").put("lat", loc.latitude).put("lon", loc.longitude)
            w.tempC?.let { o.put("t", it) }; w.code?.let { o.put("c", it) }
            com.arabaos.launcher.data.Prefs.putString("weather", o.toString())
        }
        weather != null
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun lastKnown(context: Context): Location? = runCatching {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
        lm.getProviders(true).mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }.maxByOrNull { it.time }
    }.getOrNull()

    private fun savedLocation(): Location? = runCatching {
        val o = JSONObject(com.arabaos.launcher.data.Prefs.getString("weather") ?: return null)
        if (!o.has("lat")) return null
        Location("kayit").apply { latitude = o.getDouble("lat"); longitude = o.getDouble("lon") }
    }.getOrNull()

    private fun fetchWeather(lat: Double, lon: Double): Pair<Int, Int> {
        val url = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code",
            lat, lon,
        )
        val cur = JSONObject(httpGet(url)).getJSONObject("current")
        return cur.getDouble("temperature_2m").roundToInt() to cur.getInt("weather_code")
    }

    @Suppress("DEPRECATION")
    private fun placeName(context: Context, loc: Location): String? {
        // Önce cihazın kendi adres servisi; araçta yoksa OpenStreetMap
        if (Geocoder.isPresent()) {
            val a = runCatching {
                Geocoder(context, Locale("tr", "TR")).getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull()
            }.getOrNull()
            if (a != null) {
                val parts = listOfNotNull(a.subLocality, a.subAdminArea ?: a.locality).distinct()
                if (parts.isNotEmpty()) return parts.joinToString(" · ")
            }
        }
        val url = String.format(
            Locale.US,
            "https://nominatim.openstreetmap.org/reverse?lat=%.5f&lon=%.5f&format=json&zoom=14&accept-language=tr",
            loc.latitude, loc.longitude,
        )
        val addr = JSONObject(httpGet(url)).optJSONObject("address") ?: return null
        val area = addr.optString("suburb").ifBlank { addr.optString("neighbourhood") }.ifBlank { null }
        val town = addr.optString("town").ifBlank { addr.optString("city") }.ifBlank { addr.optString("county") }.ifBlank { null }
        return listOfNotNull(area, town).distinct().joinToString(" · ").ifBlank { null }
    }
}

internal fun httpGet(url: String): String {
    val c = URL(url).openConnection() as HttpURLConnection
    try {
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "SkyView/0.3 (kisisel arac launcher)")
        if (c.responseCode != 200) throw java.io.IOException("HTTP ${c.responseCode}")
        return c.inputStream.bufferedReader().use { it.readText() }
    } finally {
        c.disconnect()
    }
}
