package com.arabaos.launcher.ui

import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.arabaos.launcher.R
import com.arabaos.launcher.drive.SpeedRepo
import com.yandex.mapkit.Animation
import com.yandex.mapkit.MapKitFactory
import com.yandex.mapkit.geometry.Geometry
import com.yandex.mapkit.geometry.Point
import com.yandex.mapkit.map.CameraListener
import com.yandex.mapkit.map.CameraPosition
import com.yandex.mapkit.map.CameraUpdateReason
import com.yandex.mapkit.map.IconStyle
import com.yandex.mapkit.map.InputListener
import com.yandex.mapkit.map.MapObjectCollection
import com.yandex.mapkit.map.MapLoadedListener
import com.arabaos.launcher.net.SafeTime
import com.yandex.mapkit.map.PlacemarkMapObject
import com.yandex.mapkit.map.RotationType
import com.yandex.mapkit.map.VisibleRegionUtils
import com.yandex.mapkit.mapview.MapView
import com.yandex.mapkit.traffic.TrafficLayer
import com.yandex.runtime.image.ImageProvider

/**
 * Yandex MapKit: canlı trafikli harita. Yalnızca kullanıcı Ayarlar'a kendi anahtarını girdiyse açılır.
 * Anahtar koda gömülmez. Başlatma hatasında SkyView haritasına dönülür, uygulama kapanmaz.
 */
object YandexMapKit {
    @Volatile var ready = false
        private set
    private var keyUsed = ""

    /** MapKit'i bir kez başlatır; anahtar süreç başına bir kez verilebilir (değişirse yeniden başlatma gerekir) */
    @Synchronized fun init(context: Context, key: String): Boolean {
        if (ready) return true
        if (key.isBlank()) return false
        return runCatching {
            MapKitFactory.setApiKey(key)
            MapKitFactory.setLocale("tr_TR")
            MapKitFactory.initialize(context.applicationContext)
            keyUsed = key; ready = true
            true
        }.getOrElse { android.util.Log.w("SKYA_DIAG", "Yandex MapKit başlatılamadı: " + it.javaClass.simpleName); false }
    }

    fun keyChanged(key: String) = ready && key != keyUsed
}

private class YandexState {
    var follow = true
    var loaded by mutableStateOf(false)
    val loadedListener = MapLoadedListener { stats ->
        if (stats.renderObjectCount > 0 || stats.tileMemoryUsage > 0) loaded = true
    }
    var placemark: PlacemarkMapObject? = null
    var traffic: TrafficLayer? = null
    var routeLayer: MapObjectCollection? = null
    var chargeLayer: MapObjectCollection? = null
    var fuelLayer: MapObjectCollection? = null
    var parkLayer: MapObjectCollection? = null
    var onLongTap: (Point) -> Unit = {}
    // MapKit dinleyicileri zayıf referansla tutar: burada güçlü referans saklanır
    val cameraListener = CameraListener { _, _, reason, _ -> if (reason == CameraUpdateReason.GESTURES) follow = false }
    val cameraRef = java.lang.ref.WeakReference(cameraListener)
    val input = object : InputListener {
        override fun onMapTap(map: com.yandex.mapkit.map.Map, point: Point) {}
        override fun onMapLongTap(map: com.yandex.mapkit.map.Map, point: Point) = onLongTap(point)
    }
    val inputRef = java.lang.ref.WeakReference<InputListener>(input)
}

@Composable
fun YandexMapScreen() {
    val context = LocalContext.current
    if (!YandexMapKit.init(context, SkyPrefs.yandexKey)) {
        LaunchedEffect(Unit) {
            Toast.makeText(context, "Yandex haritası açılamadı; SkyView haritasına dönülüyor", Toast.LENGTH_LONG).show()
            SkyPrefs.saveMapEngine("maplibre")
        }
        return
    }
    val st = remember { YandexState() }
    // yandex_map: TextureView kullanır; ayrı yüzey (SurfaceView) bazı araç ekranlarında siyah kalıyor
    val mapView = remember { android.view.LayoutInflater.from(context).inflate(R.layout.yandex_map, null) as MapView }
    val night = ThemeState.night
    val routes by YandexNav.routes.collectAsStateWithLifecycle()
    val sel by YandexNav.selected.collectAsStateWithLifecycle()
    val dest by YandexNav.destName.collectAsStateWithLifecycle()
    val status by YandexNav.status.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<YandexNav.Place>>(emptyList()) }
    var chargersOn by remember { mutableStateOf(false) }
    var fuelOn by remember { mutableStateOf(false) }
    var parkOn by remember { mutableStateOf(false) }
    val navNow by com.arabaos.launcher.drive.Navigator.nav.collectAsStateWithLifecycle()

    fun routeTo(p: Point, name: String) {
        results = emptyList()
        if (openExternalRoute(context, name, p.latitude, p.longitude)) return
        val here = SpeedRepo.position.value
        if (here == null) { Toast.makeText(context, "Rota için konum bekleniyor (GPS)", Toast.LENGTH_SHORT).show(); return }
        YandexNav.route(context, Point(here.latitude, here.longitude), p, name)
    }
    st.onLongTap = { p -> routeTo(p, "Seçilen nokta") }

    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.lifecycle.compose.LifecycleStartEffect(mapView) {
        MapKitFactory.getInstance().onStart()
        mapView.onStart()
        onStopOrDispose { mapView.onStop(); MapKitFactory.getInstance().onStop() }
    }
    DisposableEffect(mapView) {
        val map = mapView.mapWindow.map
        map.setMapLoadedListener(java.lang.ref.WeakReference(st.loadedListener))
        map.addCameraListener(st.cameraRef)
        map.addInputListener(st.inputRef)
        st.traffic = MapKitFactory.getInstance().createTrafficLayer(mapView.mapWindow).apply { setTrafficVisible(SkyPrefs.traffic) }
        st.routeLayer = map.mapObjects.addCollection()
        st.chargeLayer = map.mapObjects.addCollection()
        st.fuelLayer = map.mapObjects.addCollection()
        st.parkLayer = map.mapObjects.addCollection()
        // 3B binalar: bu MapKit sürümünde varsa açılır (yoksa sessizce geçilir)
        runCatching { map.javaClass.getMethod("setModelsEnabled", Boolean::class.javaPrimitiveType).invoke(map, true) }
        st.placemark = map.mapObjects.addPlacemark().apply { isVisible = false }
        onDispose {
            map.removeCameraListener(st.cameraRef)
            map.removeInputListener(st.inputRef)
        }
    }
    LaunchedEffect(SkyPrefs.carModel) {
        val car = VehicleArt.bitmap(context, SkyPrefs.carModel, top = true, marker = true)
        st.placemark?.setIcon(ImageProvider.fromBitmap(car), IconStyle().setRotationType(RotationType.ROTATE)
            .setFlat(false).setScale(1f).setZIndex(20f))
    }
    LaunchedEffect(night) { mapView.mapWindow.map.isNightModeEnabled = night }
    LaunchedEffect(SkyPrefs.traffic) { st.traffic?.setTrafficVisible(SkyPrefs.traffic) }
    if (YandexMapKit.keyChanged(SkyPrefs.yandexKey)) LaunchedEffect(Unit) {
        Toast.makeText(context, "Yeni Yandex anahtarı SkyView yeniden başlatılınca kullanılır", Toast.LENGTH_LONG).show()
    }
    // Rotalar: seçili rota kalın camgöbeği, alternatifler gri
    val preview by com.arabaos.launcher.drive.Navigator.preview.collectAsStateWithLifecycle()
    // Rota çizilince harita bütün güzergâhı gösterir
    LaunchedEffect(routes, sel, preview) {
        if (navNow != null) return@LaunchedEffect
        val line = routes.getOrNull(sel)?.route?.geometry
            ?: preview?.points?.map { (lon, lat) -> Point(lat, lon) }?.takeIf { it.size >= 2 }?.let { com.yandex.mapkit.geometry.Polyline(it) }
            ?: return@LaunchedEffect
        st.follow = false
        val map = mapView.mapWindow.map
        runCatching {
            val c = map.cameraPosition(Geometry.fromPolyline(line))
            map.move(CameraPosition(c.target, c.zoom - 0.6f, 0f, 0f), Animation(Animation.Type.SMOOTH, 0.8f), null)
        }
    }
    LaunchedEffect(routes, sel, navNow?.route, preview) {
        val layer = st.routeLayer ?: return@LaunchedEffect
        layer.clear()
        val active = navNow?.route
        if (active != null) {
            val path = active.points.map { (lon, lat) -> Point(lat, lon) }
            if (path.size >= 2) layer.addPolyline(com.yandex.mapkit.geometry.Polyline(path)).apply {
                setStrokeColor(0xFF22C3E6.toInt()); strokeWidth = 7f; zIndex = 2f
            }
            return@LaunchedEffect
        }
        if (routes.isEmpty()) preview?.points?.map { (lon, lat) -> Point(lat, lon) }?.takeIf { it.size >= 2 }?.let {
            layer.addPolyline(com.yandex.mapkit.geometry.Polyline(it)).apply { setStrokeColor(0xFF22C3E6.toInt()); strokeWidth = 7f }
        }
        routes.forEachIndexed { i, r ->
            if (i != sel) layer.addPolyline(r.route.geometry).apply { setStrokeColor(0xAA8A96A3.toInt()); strokeWidth = 5f; zIndex = 1f }
        }
        routes.getOrNull(sel)?.let { r -> layer.addPolyline(r.route.geometry).apply { setStrokeColor(0xFF22C3E6.toInt()); strokeWidth = 7f; zIndex = 2f } }
    }

    // Konum: araç simgesi ve kamera takibi (yön yukarı / kuzey yukarı / 3B, Ayarlar'daki görünüme göre)
    LaunchedEffect(SkyPrefs.mapMode, lifecycle) {
        var bearing = 0f
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            SpeedRepo.position.distinctUntilChanged(MapFix::same).collect { loc ->
                if (loc == null) return@collect
                val p = Point(loc.latitude, loc.longitude)
                if (loc.hasBearing() && (!loc.hasSpeed() || loc.speed > 1.5f)) bearing = loc.bearing
                st.placemark?.apply { geometry = p; direction = bearing; isVisible = true }
                if (st.follow) moveTo(mapView, p, bearing, if (loc.hasSpeed()) loc.speed * 3.6f else null)
            }
        }
    }

    var slow by remember { mutableStateOf(false) }
    var dismiss by remember(SkyPrefs.yandexKey) { mutableStateOf(false) }
    LaunchedEffect(st.loaded) {
        if (!st.loaded) {
            kotlinx.coroutines.delay(12000)
            slow = true
        }
    }
    // Harita gelmezse ya da ekranda tek renk kalırsa siyah alan bırakılmaz: SkyView haritasına geçilir, nedeni yazılır
    LaunchedEffect(mapView, lifecycle) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            repeat(3) { i ->
                kotlinx.coroutines.delay(if (i == 0) 20_000 else 8_000)
                val blank = runCatching { YandexMapFailure.blank(mapView) }.getOrNull()
                if (st.loaded && blank != true) return@repeatOnLifecycle
                if (i == 2 || !st.loaded) { YandexMapFailure.set(context, drawn = st.loaded); return@repeatOnLifecycle }
            }
        }
    }
    fun area(): Geometry = VisibleRegionUtils.toPolygon(mapView.mapWindow.map.visibleRegion)
    var searching by remember { mutableStateOf(false) }
    fun submitSearch() {
        val q = query.trim()
        if (q.isBlank() || searching) return
        searching = true
        results = emptyList()
        YandexNav.search(context, q, area()) {
            searching = false
            if (q == query.trim()) {
                results = it
                if (it.isEmpty() && YandexNav.status.value == null)
                    Toast.makeText(context, "Bulunamadı", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView({ mapView }, Modifier.fillMaxSize())
        Column(Modifier.align(Alignment.CenterStart).padding(10.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MapBtn(Icons.Filled.Add, "Yakınlaş") { zoomBy(mapView, 1f) }
            MapBtn(Icons.Filled.Remove, "Uzaklaş") { zoomBy(mapView, -1f) }
            MapBtn(Icons.Filled.MyLocation, "Konumum") {
                st.follow = true
                val l = SpeedRepo.position.value
                if (l == null) Toast.makeText(context, "Konum bekleniyor (GPS)", Toast.LENGTH_SHORT).show()
                else moveTo(mapView, Point(l.latitude, l.longitude), st.placemark?.direction ?: 0f)
            }
            MapBtn(Icons.Filled.ViewInAr, if (SkyPrefs.mapMode == "3d") "2B görünüm" else "3B görünüm", on = SkyPrefs.mapMode == "3d") {
                SkyPrefs.saveMapMode(if (SkyPrefs.mapMode == "3d") "heading" else "3d"); st.follow = true
                SpeedRepo.position.value?.let { l -> moveTo(mapView, Point(l.latitude, l.longitude), st.placemark?.direction ?: 0f, null) }
            }
            MapBtn(Icons.Filled.Explore, "Görünüm") {
                val next = when (SkyPrefs.mapMode) { "heading" -> "north"; "north" -> "3d"; else -> "heading" }
                SkyPrefs.saveMapMode(next); st.follow = true
                Toast.makeText(context, when (next) { "north" -> "Kuzey yukarı"; "3d" -> "3B"; else -> "Yön yukarı" }, Toast.LENGTH_SHORT).show()
            }
            MapBtn(Icons.Filled.Traffic, if (SkyPrefs.traffic) "Trafiği gizle" else "Trafiği göster", on = SkyPrefs.traffic) { SkyPrefs.saveTraffic(!SkyPrefs.traffic) }
            MapBtn(Icons.Filled.EvStation, "Şarj istasyonları", on = chargersOn) {
                chargersOn = !chargersOn
                st.chargeLayer?.clear()
                if (chargersOn) YandexNav.chargers(context, area()) { list ->
                    val icon = ImageProvider.fromBitmap(chargerBitmap())
                    list.forEach { pl -> st.chargeLayer?.addPlacemark()?.apply { geometry = pl.point; setIcon(icon, IconStyle().setScale(0.9f)) } }
                    Toast.makeText(context, if (list.isEmpty()) "Bu bölgede şarj istasyonu bulunamadı" else "${list.size} şarj istasyonu", Toast.LENGTH_SHORT).show()
                }
            }
            MapBtn(Icons.Filled.LocalGasStation, "Benzinlikler", on = fuelOn) {
                fuelOn = !fuelOn; st.fuelLayer?.clear()
                if (fuelOn) YandexNav.poi(context, "benzin istasyonu", area()) { list ->
                    val icon = ImageProvider.fromBitmap(poiBitmap("⛽", 0xFFE65100.toInt()))
                    list.forEach { pl -> st.fuelLayer?.addPlacemark()?.apply { geometry = pl.point; setIcon(icon, IconStyle().setScale(0.9f)) } }
                    Toast.makeText(context, if (list.isEmpty()) "Bu bölgede benzinlik bulunamadı" else "${list.size} benzinlik", Toast.LENGTH_SHORT).show()
                }
            }
            MapBtn(Icons.Filled.LocalParking, "Otoparklar", on = parkOn) {
                parkOn = !parkOn; st.parkLayer?.clear()
                if (parkOn) YandexNav.poi(context, "otopark", area()) { list ->
                    val icon = ImageProvider.fromBitmap(poiBitmap("P", 0xFF1565C0.toInt()))
                    list.forEach { pl -> st.parkLayer?.addPlacemark()?.apply { geometry = pl.point; setIcon(icon, IconStyle().setScale(0.9f)) } }
                    Toast.makeText(context, if (list.isEmpty()) "Bu bölgede otopark bulunamadı" else "${list.size} otopark", Toast.LENGTH_SHORT).show()
                }
            }
            MapBtn(Icons.Filled.Map, "SkyView haritası") { SkyPrefs.saveMapEngine("maplibre") }
        }

        // Rota paneli: alternatifler, trafikli süre ve gecikme
        if (navNow == null && (routes.isNotEmpty() || status != null)) Column(
            Modifier.align(Alignment.TopEnd).padding(10.dp).width(300.dp).clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(dest ?: "Rota", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                IconButton(onClick = { YandexNav.clear() }, modifier = Modifier.size(32.dp)) { Icon(Icons.Filled.Close, "Rotayı kapat") }
            }
            status?.let { Text(it, fontSize = 13.sp) }
            routes.forEachIndexed { i, r ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .background(if (i == sel) SkyCyan.copy(alpha = 0.25f) else Color.Transparent)
                        .clickable { YandexNav.selected.value = i }.padding(8.dp),
                ) {
                    Text("${r.minutesTraffic} dk · ${r.km}" + if (i == 0) "" else "  (alternatif)", fontWeight = FontWeight.SemiBold)
                    Text(if (r.delay > 0) "Trafik gecikmesi +${r.delay} dk (trafiksiz ${r.minutes} dk)" else "Trafik gecikmesi yok",
                        fontSize = 12.sp, color = if (r.delay >= 5) Color(0xFFFF7043) else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (routes.isNotEmpty()) @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class) androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(onClick = {
                    st.follow = true; SkyPrefs.saveMapMode("3d")
                    com.arabaos.launcher.drive.Navigator.stop()
                    SpeedRepo.position.value?.let { loc ->
                        moveTo(mapView, Point(loc.latitude, loc.longitude), loc.bearing, null)
                    }
                }) { Text("Yandex 3B takip") }
                TextButton(onClick = {
                    routes.getOrNull(sel)?.route?.geometry?.points?.lastOrNull()?.let { p ->
                        openExternalRoute(context, dest ?: "Hedef", p.latitude, p.longitude, preferredYandex(context))
                    }
                }) { Text("Yandex’te aç") }
                var stopFor by remember { mutableStateOf<com.arabaos.launcher.info.Place?>(null) }
                TextButton(onClick = {
                    routes.getOrNull(sel)?.route?.geometry?.points?.lastOrNull()?.let { p -> stopFor = com.arabaos.launcher.info.Place(dest ?: "Hedef", p.latitude, p.longitude) }
                }) { Text("⚡ Şarj duraklı") }
                stopFor?.let { TargetDialog(it) { stopFor = null } }
            }
            if (routes.isNotEmpty()) Text("Seçilen Yandex rotası izlenir. Sesli tarif için Yandex Navigasyon uygulamasını açın.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Arama: yer adı, Ev/İş; haritaya uzun basınca o noktaya rota
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 80.dp, end = 12.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            results.forEach { pl ->
                Text(pl.name, maxLines = 1, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)).clickable { routeTo(pl.point, pl.name.substringBefore(',')) }.padding(10.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val favs by com.arabaos.launcher.data.Favorites.list.collectAsStateWithLifecycle()
                favs.take(3).forEach { f -> FilledTonalButton(onClick = { routeTo(Point(f.lat, f.lon), f.label) }) { Text(f.label) } }
                OutlinedTextField(query, { query = it; results = emptyList() }, enabled = !LocalDriveLock.current, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { submitSearch() }),
                    placeholder = { Text("Varış noktası ara (ya da haritaya uzun basın)") },
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)),
                    trailingIcon = {
                        if (searching) androidx.compose.material3.CircularProgressIndicator(Modifier.size(22.dp))
                        else IconButton(onClick = { submitSearch() }) {
                            Icon(Icons.Filled.Search, "Ara")
                        }
                    })
            }
        }
        if (!dismiss && !st.loaded && slow && routes.isEmpty() && status == null && navNow == null) {
            Column(Modifier.align(Alignment.TopEnd).padding(10.dp).width(360.dp)
                .clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
                .padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Yandex haritası gecikiyor", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { dismiss = true }) { Icon(Icons.Filled.Close, "Kapat") }
                }
                val clock = SafeTime.systemWrong()
                Text(when {
                    YandexMapKit.keyChanged(SkyPrefs.yandexKey) -> "Yeni anahtarı kullanmak için SkyView’u tamamen kapatıp açın."
                    clock -> "Android tarihi yanlış. Harita bağlantısı için sistem tarihini düzeltip SkyView’u yeniden başlatın."
                    else -> "İnternet bağlantısını ve Yandex panelinde MapKit Mobile SDK erişimini kontrol edin."
                }, fontSize = 14.sp)
                if (clock || com.arabaos.launcher.net.ClockFix.status.collectAsStateWithLifecycle().value != null) ClockFixOffer()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (clock) TextButton(onClick = {
                        runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_DATE_SETTINGS)) }
                            .onFailure { Toast.makeText(context, "Araç ayarlarından tarih ve saati düzeltin.", Toast.LENGTH_LONG).show() }
                    }) { Text("Tarih ve saat") }
                    FilledTonalButton(onClick = { SkyPrefs.saveMapEngine("maplibre") }) { Text("SkyView haritası") }
                }
            }
        }
        // Sesli yönlendirme açıkken sıradaki dönüş
        navNow?.let { n ->
            Row(Modifier.align(Alignment.TopCenter).padding(12.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xE6101820)).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.widthIn(max = 420.dp)) {
                    Text(n.next?.text ?: "Hedefe devam", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 2)
                    Text("${com.arabaos.launcher.drive.Navigator.km(n.toNextM)} sonra · SkyView · kalan ${com.arabaos.launcher.drive.Navigator.km(n.remainingM)}", color = Color(0xFFB0BEC5), fontSize = 13.sp)
                }
                IconButton(onClick = { com.arabaos.launcher.drive.Navigator.stop() }) { Icon(Icons.Filled.Close, "Yönlendirmeyi bitir", tint = Color.White) }
            }
        }
        if (SpeedRepo.position.value == null) Text(
            "Konum bekleniyor (GPS)…", fontSize = 13.sp, color = Color.White,
            modifier = Modifier.align(Alignment.TopCenter).padding(12.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xAA000000)).padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

/** Şarj istasyonu işareti: yeşil daire, beyaz şimşek */
/** Hıza göre yakınlaştırma: yavaşta yakın, otoyolda uzak. Hız bilinmiyorsa null (kullanıcının zoom'u kalır) */
internal fun autoZoom(kmh: Float?): Float? = when {
    kmh == null || !SkyPrefs.autoZoom -> null
    kmh < 25f -> 17f
    kmh < 55f -> 16.2f
    kmh < 85f -> 15.4f
    kmh < 110f -> 14.8f
    else -> 14.2f
}

private fun poiBitmap(sym: String, color: Int): Bitmap {
    val b = Bitmap.createBitmap(44, 44, Bitmap.Config.ARGB_8888); val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = 0xFF101820.toInt(); c.drawCircle(22f, 22f, 21f, p)
    p.color = color; c.drawCircle(22f, 22f, 18f, p)
    p.color = android.graphics.Color.WHITE; p.textSize = 24f; p.isFakeBoldText = true; p.textAlign = Paint.Align.CENTER
    c.drawText(sym, 22f, 30f, p)
    return b
}

private fun chargerBitmap(): Bitmap {
    val b = Bitmap.createBitmap(44, 44, Bitmap.Config.ARGB_8888)
    val c = Canvas(b)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = 0xFF1B5E20.toInt(); c.drawCircle(22f, 22f, 21f, p)
    p.color = 0xFF43D17A.toInt(); c.drawCircle(22f, 22f, 18f, p)
    p.color = android.graphics.Color.WHITE; p.textSize = 26f; p.textAlign = Paint.Align.CENTER
    c.drawText("⚡", 22f, 31f, p)
    return b
}

private fun moveTo(mapView: MapView, p: Point, bearing: Float, speedKmh: Float? = null) {
    val map = mapView.mapWindow.map
    val mode = SkyPrefs.mapMode
    val zoom = autoZoom(speedKmh) ?: map.cameraPosition.zoom.let { if (it < 12f) 16f else it }
    val cp = CameraPosition(p, zoom, if (mode == "north") 0f else bearing, if (mode == "3d") 55f else 0f)
    runCatching { map.move(cp, Animation(Animation.Type.SMOOTH, 0.8f), null) }
}

private fun zoomBy(mapView: MapView, d: Float) {
    val map = mapView.mapWindow.map
    val c = map.cameraPosition
    runCatching { map.move(CameraPosition(c.target, c.zoom + d, c.azimuth, c.tilt), Animation(Animation.Type.SMOOTH, 0.3f), null) }
}

@Composable
private fun MapBtn(icon: ImageVector, desc: String, on: Boolean = false, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(57.dp).clip(RoundedCornerShape(14.dp))
            .background(if (on) SkyCyan.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)),
    ) { Icon(icon, desc, Modifier.size(30.dp)) }
}
