package com.arabaos.launcher.drive

import kotlinx.coroutines.flow.first
import android.location.Location
import com.arabaos.launcher.info.httpGet
import com.arabaos.launcher.voice.Speaker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Ücretsiz navigasyon: rota OSRM'den (OpenStreetMap verisi, anahtar gerektirmez) alınır,
 * GPS'e göre sıradaki manevra takip edilir ve Türkçe sesli söylenir. Rotadan çıkınca yeniden hesaplar.
 */
object Navigator {
    data class Step(val text: String, val icon: String, val lat: Double, val lon: Double, val road: String)
    data class Route(
        val points: List<Pair<Double, Double>>, // (boylam, enlem)
        val steps: List<Step>,
        val distanceM: Double,
        val durationS: Double,
    )
    data class Nav(
        val destName: String,
        val route: Route,
        val stepIndex: Int,
        val toNextM: Double,
        val remainingM: Double,
        val remainingS: Double,
        val arrived: Boolean = false,
    ) {
        val next: Step? get() = route.steps.getOrNull(stepIndex)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _preview = MutableStateFlow<Route?>(null)
    /** Başlatılmadan önce seçili rota */
    val preview: StateFlow<Route?> = _preview
    private val _options = MutableStateFlow<List<Route>>(emptyList())
    /** Alternatif rotalar (en hızlı ilk sırada) */
    val options: StateFlow<List<Route>> = _options
    fun select(r: Route) { _preview.value = r }
    private val _nav = MutableStateFlow<Nav?>(null)
    val nav: StateFlow<Nav?> = _nav
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private var dest: Triple<String, Double, Double>? = null
    /** Seçili varış noktası (ad, enlem, boylam) */
    val destination: Triple<String, Double, Double>? get() = dest

    /** Hedefi trafik bilgili harici navigasyona gönder: Yandex Navigasyon, yoksa Google Haritalar */
    fun openExternal(context: android.content.Context): String {
        val d = dest ?: return "Hedef yok"
        val pm = context.packageManager
        val yandex = android.content.Intent(android.content.Intent.ACTION_VIEW,
            android.net.Uri.parse("yandexnavi://build_route_on_map?lat_to=${d.second}&lon_to=${d.third}"))
            .setPackage("ru.yandex.yandexnavi")
        val google = android.content.Intent(android.content.Intent.ACTION_VIEW,
            android.net.Uri.parse("google.navigation:q=${d.second},${d.third}"))
        val geo = android.content.Intent(android.content.Intent.ACTION_VIEW,
            android.net.Uri.parse("geo:${d.second},${d.third}?q=${d.second},${d.third}"))
        for ((i, name) in listOf(yandex to "Yandex Navigasyon", google to "Google Haritalar", geo to "harita uygulaması")) {
            if (i.resolveActivity(pm) != null) {
                context.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); return "$name açıldı"
            }
        }
        return "Yandex Navigasyon veya Google Haritalar kurulu değil"
    }
    /** Sesli tarif Ayarlar > Navigasyon'dan kapatılabilir; yazılı tarif hep görünür */
    private fun guide(text: String) { if (com.arabaos.launcher.ui.SkyPrefs.voiceGuide) Speaker.say(text) }
    private var follow: Job? = null
    private var offCount = 0
    private val announced = HashSet<String>()

    /** Konumdan hedefe rota hesapla ve önizle */
    fun plan(name: String, lat: Double, lon: Double) {
        dest = Triple(name, lat, lon)
        com.arabaos.launcher.data.Favorites.addRecent(name, lat, lon)
        _error.value = null
        scope.launch {
            var from = SpeedRepo.position.value
            if (from == null) {
                _error.value = "Konum bekleniyor (GPS)…"
                from = kotlinx.coroutines.withTimeoutOrNull(30_000) { SpeedRepo.position.first { it != null } }
                if (from == null) { _error.value = "GPS konumu alınamadı, rota çizilemedi"; return@launch }
                _error.value = null
            }
            runCatching { fetchAll(from.latitude, from.longitude, lat, lon) }
                .onSuccess { _options.value = it; _preview.value = it.first() }
                .onFailure { e -> _error.value = "Rota alınamadı: " + (e.javaClass.simpleName + " " + (e.message ?: "")).take(90) }
        }
    }

    /** Hedefe rota hesapla ve hazır olunca sesli yönlendirmeyi başlat (Yandex haritasında kullanılır) */
    fun planAndStart(name: String, lat: Double, lon: Double) {
        stop()
        plan(name, lat, lon)
        scope.launch {
            val r = kotlinx.coroutines.withTimeoutOrNull(45_000) { _preview.first { it != null } }
            if (r != null && _nav.value == null) start()
        }
    }

    /** Rotanın başladığı an (SafeTime, ms); rota yoksa null */
    @Volatile var startedAt: Long? = null; private set

    fun start() {
        val r = _preview.value ?: return
        val d = dest ?: return
        startedAt = com.arabaos.launcher.net.SafeTime.now()
        announced.clear(); offCount = 0
        _nav.value = Nav(d.first, r, 1.coerceAtMost(r.steps.lastIndex), 0.0, r.distanceM, r.durationS)
        _preview.value = null; _options.value = emptyList()
        guide("Rota başladı. ${d.first.substringBefore(',')}. ${km(r.distanceM)}.")
        follow?.cancel()
        follow = scope.launch { SpeedRepo.position.collect { it?.let(::onLocation) } }
    }

    fun stop() {
        follow?.cancel(); follow = null; startedAt = null
        _nav.value = null; _preview.value = null; _options.value = emptyList(); dest = null; _error.value = null
    }

    private fun onLocation(loc: Location) {
        val n = _nav.value ?: return
        if (n.arrived) return
        val r = n.route
        // Rotaya en yakın nokta ve kalan mesafe
        var best = Double.MAX_VALUE; var bestIdx = 0
        r.points.forEachIndexed { i, (lo, la) ->
            val d = dist(loc.latitude, loc.longitude, la, lo)
            if (d < best) { best = d; bestIdx = i }
        }
        if (best > 70) {
            if (++offCount >= 3) { offCount = 0; reroute(loc) }
            return
        }
        offCount = 0
        var remaining = 0.0
        for (i in bestIdx until r.points.lastIndex) {
            remaining += dist(r.points[i].second, r.points[i].first, r.points[i + 1].second, r.points[i + 1].first)
        }
        // Sıradaki manevra: önündeki ilk adım
        var idx = n.stepIndex
        while (idx < r.steps.lastIndex) {
            val s = r.steps[idx]
            if (dist(loc.latitude, loc.longitude, s.lat, s.lon) < 25) idx++ else break
        }
        val step = r.steps[idx]
        val toNext = dist(loc.latitude, loc.longitude, step.lat, step.lon)
        val arrived = idx == r.steps.lastIndex && toNext < 30
        val speed = r.distanceM / r.durationS.coerceAtLeast(1.0)
        _nav.value = n.copy(stepIndex = idx, toNextM = toNext, remainingM = remaining,
            remainingS = remaining / speed, arrived = arrived)
        if (arrived) { guide("Hedefe ulaştınız."); return }
        // Sesli uyarılar: 500 m, 150 m ve dönüş anında
        listOf(500 to "500 metre sonra", 150 to "150 metre sonra", 30 to "").forEach { (m, pre) ->
            val key = "$idx-$m"
            if (toNext <= m && key !in announced) {
                announced.add(key)
                if (m != 500 || toNext > 300) guide(if (pre.isEmpty()) step.text else "$pre ${step.text.replaceFirstChar { it.lowercase() }}")
                return
            }
        }
    }

    private fun reroute(loc: Location) {
        val d = dest ?: return
        scope.launch {
            runCatching { fetch(loc.latitude, loc.longitude, d.second, d.third) }.onSuccess { r ->
                announced.clear()
                _nav.value = Nav(d.first, r, 1.coerceAtMost(r.steps.lastIndex), 0.0, r.distanceM, r.durationS)
                guide("Rota yeniden hesaplandı.")
            }
        }
    }

    private suspend fun fetch(aLat: Double, aLon: Double, bLat: Double, bLon: Double): Route = fetchAll(aLat, aLon, bLat, bLon).first()

    /** OSRM en fazla 3 rota döner: en hızlısı ilk */
    private suspend fun fetchAll(aLat: Double, aLon: Double, bLat: Double, bLon: Double): List<Route> = withContext(Dispatchers.IO) {
        val q = "$aLon,$aLat;$bLon,$bLat?overview=full&geometries=geojson&steps=true&alternatives=3"
        var last: Throwable? = null
        for (base in listOf("https://routing.openstreetmap.de/routed-car/route/v1/driving/", "https://router.project-osrm.org/route/v1/driving/")) {
            val r = runCatching {
                val arr = JSONObject(httpGet(base + q)).getJSONArray("routes")
                (0 until arr.length()).map { parse(arr.getJSONObject(it)) }.also { require(it.isNotEmpty()) { "rota yok" } }
            }
            r.getOrNull()?.let { return@withContext it }
            last = r.exceptionOrNull(); android.util.Log.w("SkyAyca", "rota: $base", last)
        }
        throw last ?: IllegalStateException("rota yok")
    }

    private fun parse(route: JSONObject): Route {
        val coords = route.getJSONObject("geometry").getJSONArray("coordinates")
        val pts = (0 until coords.length()).map { coords.getJSONArray(it).let { c -> c.getDouble(0) to c.getDouble(1) } }
        val stepsJ = route.getJSONArray("legs").getJSONObject(0).getJSONArray("steps")
        val steps = (0 until stepsJ.length()).map { i ->
            val s = stepsJ.getJSONObject(i)
            val m = s.getJSONObject("maneuver")
            val loc = m.getJSONArray("location")
            val road = s.optString("name")
            val (text, icon) = instruction(m.optString("type"), m.optString("modifier"), road, m.optInt("exit", 0))
            Step(text, icon, loc.getDouble(1), loc.getDouble(0), road)
        }
        return Route(pts, steps, route.getDouble("distance"), route.getDouble("duration"))
    }

    /** OSRM manevrasını Türkçe cümleye ve ok işaretine çevir */
    private fun instruction(type: String, mod: String, road: String, exit: Int): Pair<String, String> {
        val dir = when (mod) {
            "left" -> "sola dönün" to "←"
            "right" -> "sağa dönün" to "→"
            "slight left" -> "hafif sola dönün" to "↖"
            "slight right" -> "hafif sağa dönün" to "↗"
            "sharp left" -> "keskin sola dönün" to "↰"
            "sharp right" -> "keskin sağa dönün" to "↱"
            "uturn" -> "U dönüşü yapın" to "↶"
            else -> "düz devam edin" to "↑"
        }
        val onto = if (road.isNotBlank()) ", $road" else ""
        return when (type) {
            "depart" -> "Yola çıkın$onto" to "↑"
            "arrive" -> "Hedefe ulaştınız" to "◉"
            "roundabout", "rotary" -> (if (exit > 0) "Dönel kavşaktan $exit. çıkıştan çıkın$onto" else "Dönel kavşağa girin$onto") to "⟳"
            "merge" -> "Yola katılın$onto" to dir.second
            "on ramp" -> "Bağlantı yoluna girin$onto" to dir.second
            "off ramp" -> "Bağlantı yolundan çıkın$onto" to dir.second
            "fork" -> (if (mod.contains("left")) "Ayrımda soldan devam edin" else "Ayrımda sağdan devam edin") + onto to dir.second
            "end of road" -> "Yolun sonunda ${dir.first}$onto" to dir.second
            "continue", "new name" -> "Düz devam edin$onto" to "↑"
            else -> "${dir.first.replaceFirstChar { it.uppercase() }}$onto" to dir.second
        }
    }

    fun km(m: Double): String = if (m >= 1000) String.format(java.util.Locale("tr"), "%.1f km", m / 1000) else "${(m / 10).toInt() * 10} m"
    fun mins(s: Double): String { val m = (s / 60).toInt(); return if (m >= 60) "${m / 60} sa ${m % 60} dk" else "$m dk" }

    private fun dist(aLat: Double, aLon: Double, bLat: Double, bLon: Double): Double {
        val r = FloatArray(1); Location.distanceBetween(aLat, aLon, bLat, bLon, r); return r[0].toDouble()
    }
}
