package com.arabaos.launcher.ui

import android.content.Context
import com.yandex.mapkit.RequestPoint
import com.yandex.mapkit.RequestPointType
import com.yandex.mapkit.directions.DirectionsFactory
import com.yandex.mapkit.directions.driving.DrivingOptions
import com.yandex.mapkit.directions.driving.DrivingRoute
import com.yandex.mapkit.directions.driving.DrivingRouterType
import com.yandex.mapkit.directions.driving.DrivingSession
import com.yandex.mapkit.directions.driving.VehicleOptions
import com.yandex.mapkit.geometry.Geometry
import com.yandex.mapkit.geometry.Point
import com.yandex.mapkit.search.Response
import com.yandex.mapkit.search.SearchFactory
import com.yandex.mapkit.search.SearchManagerType
import com.yandex.mapkit.search.SearchOptions
import com.yandex.mapkit.search.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Yandex üzerinden gömülü rota (trafiğe göre süre, alternatifler) ve yer/şarj istasyonu arama.
 * Yalnızca kullanıcı Yandex anahtarını girip Yandex haritasını seçtiyse kullanılır.
 * Dönüş dönüş sesli yönlendirme Yandex'te ayrı (NaviKit) lisans ister; burada yok.
 */
object YandexNav {
    data class RouteInfo(val route: DrivingRoute, val km: String, val minutes: Int, val minutesTraffic: Int) {
        val delay get() = (minutesTraffic - minutes).coerceAtLeast(0)
    }
    data class Place(val name: String, val point: Point)

    private val _routes = MutableStateFlow<List<RouteInfo>>(emptyList())
    val routes: StateFlow<List<RouteInfo>> = _routes
    val selected = MutableStateFlow(0)
    val destName = MutableStateFlow<String?>(null)
    @Volatile var destPoint: Point? = null
    private val poiSessions = HashMap<String, Session>()

    /** Görünen bölgede yer araması (ör. "benzin istasyonu", "otopark") */
    fun poi(context: Context, query: String, area: Geometry, done: (List<Place>) -> Unit) {
        if (!init(context)) { done(emptyList()); return }
        val sm = SearchFactory.getInstance().createSearchManager(SearchManagerType.COMBINED)
        poiSessions[query] = sm.submit(query, area, SearchOptions().apply { resultPageSize = 30 }, listener(done))
    }
    val status = MutableStateFlow<String?>(null)

    // Oturumlar MapKit'te zayıf tutulur: iptal edilmesin diye burada saklanır
    private var drivingSession: DrivingSession? = null
    private var searchSession: Session? = null
    private var chargeSession: Session? = null
    private var inited = false

    private fun init(context: Context): Boolean {
        if (!YandexMapKit.ready) return false
        if (!inited) runCatching {
            // 4.x: MapKit başlatılınca rota ve arama da hazır; burada yalnızca erişilebilirlik denenir
            DirectionsFactory.getInstance(); SearchFactory.getInstance()
            inited = true
        }.onFailure { android.util.Log.w("SKYA_DIAG", "Yandex rota/arama başlatılamadı", it) }
        return inited
    }

    private fun failure(error: com.yandex.runtime.Error): String = when (error) {
        is com.yandex.runtime.network.UnauthorizedError, is com.yandex.runtime.network.ForbiddenError ->
            "Yandex erişimi reddetti. MapKit Mobile SDK hizmetini, paket iznini ve kotayı kontrol edin."
        is com.yandex.runtime.network.NetworkError ->
            if (com.arabaos.launcher.net.SafeTime.systemWrong()) "Android tarihi yanlış. Tarihi düzeltip yeniden deneyin."
            else "Yandex bağlantısı kurulamadı. Aracın internetini kontrol edin."
        else -> "Yandex isteği başarısız oldu (${error.javaClass.simpleName.removeSuffix("Impl")})."
    }

    fun route(context: Context, from: Point, to: Point, name: String) {
        if (!init(context)) { status.value = "Yandex rota servisi açılamadı"; return }
        clear()
        destName.value = name; destPoint = to; status.value = "Rota hesaplanıyor…"
        val router = DirectionsFactory.getInstance().createDrivingRouter(DrivingRouterType.COMBINED)
        val points = listOf(
            RequestPoint(from, RequestPointType.WAYPOINT, null, null, null),
            RequestPoint(to, RequestPointType.WAYPOINT, null, null, null),
        )
        val opts = DrivingOptions().apply { routesCount = 3 }
        drivingSession = router.requestRoutes(points, opts, VehicleOptions(), object : DrivingSession.DrivingRouteListener {
            override fun onDrivingRoutes(list: MutableList<DrivingRoute>) {
                _routes.value = list.map { r ->
                    val w = r.metadata.weight
                    RouteInfo(r, w.distance.text, Math.round(w.time.value / 60).toInt(), Math.round(w.timeWithTraffic.value / 60).toInt())
                }.sortedBy { it.route.metadata.weight.timeWithTraffic.value }
                selected.value = 0
                status.value = if (list.isEmpty()) "Rota bulunamadı" else null
            }
            override fun onDrivingRoutesError(error: com.yandex.runtime.Error) {
                status.value = failure(error)
            }
        })
    }

    fun clear() { drivingSession?.cancel(); drivingSession = null; destPoint = null; _routes.value = emptyList(); destName.value = null; status.value = null }

    /** Metinle yer arar (görünen bölgede ve çevresinde) */
    fun search(context: Context, text: String, area: Geometry, done: (List<Place>) -> Unit) {
        if (!init(context)) { done(emptyList()); return }
        val sm = SearchFactory.getInstance().createSearchManager(SearchManagerType.COMBINED)
        status.value = null
        searchSession = sm.submit(text, area, SearchOptions().apply { resultPageSize = 6 }, listener(done))
    }

    /** Görünen bölgedeki elektrikli araç şarj istasyonları */
    fun chargers(context: Context, area: Geometry, done: (List<Place>) -> Unit) {
        if (!init(context)) { done(emptyList()); return }
        val sm = SearchFactory.getInstance().createSearchManager(SearchManagerType.COMBINED)
        chargeSession = sm.submit("elektrikli araç şarj istasyonu", area, SearchOptions().apply { resultPageSize = 30 }, listener(done))
    }

    private fun listener(done: (List<Place>) -> Unit) = object : Session.SearchListener {
        override fun onSearchResponse(response: Response) {
            done(response.collection.children.mapNotNull { item ->
                val o = item.obj ?: return@mapNotNull null
                val p = o.geometry.firstOrNull()?.point ?: return@mapNotNull null
                Place(listOfNotNull(o.name, o.descriptionText).joinToString(", "), p)
            })
        }
        override fun onSearchError(error: com.yandex.runtime.Error) { status.value = failure(error); done(emptyList()) }
    }

    /** "Trafik durumunu söyle" sesli komutu */
    fun trafficReply(): String {
        val r = _routes.value.getOrNull(selected.value)
        return when {
            r != null -> "${destName.value ?: "Hedef"} için trafikle ${r.minutesTraffic} dakika" +
                (if (r.delay > 0) ", trafik gecikmesi ${r.delay} dakika" else ", gecikme yok") + ", ${r.km}"
            SkyPrefs.mapEngine == "yandex" && YandexMapKit.ready -> "Rota yok. Canlı trafik haritada renklerle gösteriliyor"
            else -> "Canlı trafik için Ayarlar'dan Yandex anahtarını girip Yandex haritasını seçin"
        }
    }
}
