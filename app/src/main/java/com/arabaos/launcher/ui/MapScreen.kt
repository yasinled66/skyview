package com.arabaos.launcher.ui

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.horizontalScroll
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.arabaos.launcher.drive.SpeedRepo
import com.arabaos.launcher.info.Place
import com.arabaos.launcher.info.PlaceSearch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.Marker
import org.maplibre.android.annotations.MarkerOptions
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.ui.graphics.Color
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

// Ücretsiz, anahtarsız harita stilleri (OpenStreetMap verisi, OpenFreeMap sunucusu)
private const val STYLE_DAY = "https://tiles.openfreemap.org/styles/liberty"
private const val STYLE_NIGHT = "https://tiles.openfreemap.org/styles/dark"

private fun hasLocation(ctx: Context) =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

private fun enableLocation(ctx: Context, map: MapLibreMap, style: Style) {
    if (!hasLocation(ctx)) return
    style.addImage("skyview-car", VehicleArt.bitmap(ctx, SkyPrefs.carModel, top = true, marker = true))
    val route = com.arabaos.launcher.drive.Navigator.nav.value?.route ?: com.arabaos.launcher.drive.Navigator.preview.value
    drawRoute(map, route?.points)
    drawMe(map, SpeedRepo.position.value)
    if (com.arabaos.launcher.drive.Navigator.preview.value == null) applyMapMode(map)
}

/** Kamera aracı takip ediyor mu (elle kaydırınca durur, Konumum/20 sn sonra yeniden başlar) */
private object MapFollow { @Volatile var on = true; var bearing = 0.0 }

private fun applyMapMode(map: MapLibreMap, animate: Boolean = true) {
    // Kamera kütüphanenin takip modu yerine burada her konumda aracın üstüne taşınır (daha güvenilir)
    MapFollow.on = true
    followTo(map, SpeedRepo.position.value, if (animate) 800 else 0)
}

/** Takip açıksa kamerayı konuma, görünüme göre yön ve eğimle taşır */
private fun followTo(map: MapLibreMap, loc: android.location.Location?, ms: Int = 900) {
    if (!MapFollow.on || loc == null) return
    val mode = SkyPrefs.mapMode
    if (mode == "north") MapFollow.bearing = 0.0
    else if (loc.hasBearing() && (!loc.hasSpeed() || loc.speed > 1.5f)) MapFollow.bearing = loc.bearing.toDouble()
    val zoom = autoZoom(if (loc.hasSpeed()) loc.speed * 3.6f else null)?.toDouble() ?: if (map.cameraPosition.zoom < 12) 16.0 else map.cameraPosition.zoom
    val cp = CameraPosition.Builder().target(LatLng(loc.latitude, loc.longitude)).zoom(zoom)
        .tilt(if (mode == "3d") 55.0 else 0.0).bearing(MapFollow.bearing).build()
    runCatching { if (ms > 0) map.animateCamera(CameraUpdateFactory.newCameraPosition(cp), ms) else map.cameraPosition = cp }
}

// Ana harita yüklenemezse (internet/sertifika) kullanılan yedek: anahtarsız raster karolar
private fun fallbackStyle(night: Boolean): Style.Builder {
    val tiles = if (night) "https://a.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}.png" else "https://a.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}.png"
    val json = """{"version":8,"sources":{"r":{"type":"raster","tiles":["$tiles"],"tileSize":256,"attribution":"© OpenStreetMap © CARTO"}},"layers":[{"id":"r","type":"raster","source":"r"}]}"""
    return Style.Builder().fromJson(json)
}

@Composable
fun MapScreen(showSpeed: Boolean) {
    val context = LocalContext.current
    // MapLibre 11 OpenGL ES 3.0 ister; ES 2.0 veren cihazda yerel kodda çöker (yakalanamaz). Önceden denetlenir.
    if (!glEs3(context)) { NoGlMap(); return }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var granted by remember { mutableStateOf(hasLocation(context)) }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    // Haritada basılı tutulan nokta (Ev / İş / Favori menüsü için)
    var pressed by remember { mutableStateOf<Place?>(null) }
    var pressedMarker by remember { mutableStateOf<Marker?>(null) }
    var marker by remember { mutableStateOf<Marker?>(null) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var searchFocused by remember { mutableStateOf(false) }
    // Harita stili yüklenemediyse ekranda nedenini göster, yedeğe geç
    var mapError by remember { mutableStateOf<String?>(null) }
    var usingFallback by remember { mutableStateOf(false) }
    val night = ThemeState.night

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted = hasLocation(context) }

    val mapView = remember(context) {
        MapLibre.getInstance(context)
        // Harita karoları da GPS saatiyle doğrulansın (araç saati yanlışken)
        com.arabaos.launcher.net.TimeTrustManager.mapClient()
        // Android 9 uses the default GL surface to avoid TextureView teardown races.
        MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(android.os.Build.VERSION.SDK_INT > 28)).apply {
            onCreate(null)
            // Harita önbelleği en çok 80 MB
            runCatching { org.maplibre.android.offline.OfflineManager.getInstance(context).setMaximumAmbientCacheSize(80L * 1024 * 1024, null) }
            addOnDidFailLoadingMapListener { msg -> mapError = msg ?: "bilinmeyen hata" }
            // Elle kaydırınca takip durur
            getMapAsync { m -> m.addOnMoveListener(object : MapLibreMap.OnMoveListener {
                override fun onMoveBegin(d: org.maplibre.android.gestures.MoveGestureDetector) { MapFollow.on = false }
                override fun onMove(d: org.maplibre.android.gestures.MoveGestureDetector) {}
                override fun onMoveEnd(d: org.maplibre.android.gestures.MoveGestureDetector) {}
            }) }
            getMapAsync { map ->
                map.cameraPosition = CameraPosition.Builder()
                    .target(LatLng(39.0, 35.0)) // Konum gelene kadar Türkiye geneli
                    .zoom(5.0)
                    .build()
                map.uiSettings.isCompassEnabled = true
                // Takip kamerası sürekli hareket eder; eski tabletin ekran kartına nefes payı bırakılır
                if (android.os.Build.VERSION.SDK_INT <= 28) runCatching { setMaximumFps(30) }
                mapRef = map
                @Suppress("DEPRECATION")
                map.addOnMapLongClickListener { p ->
                    pressedMarker?.let { map.removeMarker(it) }
                    pressedMarker = map.addMarker(MarkerOptions().position(p))
                    pressed = Place("Adres bulunuyor…", p.latitude, p.longitude)
                    scope.launch {
                        val name = PlaceSearch.reverse(p.latitude, p.longitude)
                        if (pressed?.lat == p.latitude) pressed = Place(name, p.latitude, p.longitude)
                    }
                    true
                }
            }
        }
    }

    // Stil: gündüz/gece değişince yeniden yükle; konum izni gelince konumu aç
    LaunchedEffect(mapRef, night, granted, SkyPrefs.carModel) {
        val map = mapRef ?: return@LaunchedEffect
        mapError = null
        if (usingFallback) map.setStyle(fallbackStyle(night)) { style -> enableLocation(context, map, style) }
        else map.setStyle(if (night) STYLE_NIGHT else STYLE_DAY) { style -> enableLocation(context, map, style) }
    }
    // Ana stil yüklenemezse bir kez yedek haritaya geç
    LaunchedEffect(mapError) {
        val map = mapRef ?: return@LaunchedEffect
        if (mapError != null && !usingFallback) {
            android.util.Log.w("SkyAyca", "harita yüklenemedi: $mapError, yedek haritaya geçiliyor")
            usingFallback = true
            map.setStyle(fallbackStyle(night)) { style -> mapError = null; enableLocation(context, map, style) }
        }
    }
    // Harita görünümü ayarı değişince uygula
    LaunchedEffect(mapRef, SkyPrefs.mapMode) { mapRef?.let { applyMapMode(it) } }
    // Konumu takip etmeyi bırakmışsa (elle kaydırma, arama) 20 sn sonra yeniden aracı takip et
    LaunchedEffect(mapRef) {
        while (true) {
            kotlinx.coroutines.delay(20_000)
            val map = mapRef ?: continue
            val busy = results.isNotEmpty() || pressed != null || searchFocused ||
                (com.arabaos.launcher.drive.Navigator.preview.value != null && com.arabaos.launcher.drive.Navigator.nav.value == null)
            if (!busy && !MapFollow.on && SpeedRepo.position.value != null) applyMapMode(map)
        }
    }

    // GPS konumunu haritadaki ok işaretine ver; ilk konumda şehre yakınlaş
    LaunchedEffect(mapRef) {
        val map = mapRef ?: return@LaunchedEffect
        var zoomed = false
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            SpeedRepo.position.distinctUntilChanged(MapFix::same).collect { loc ->
                drawMe(map, loc)
                if (loc == null) return@collect
                if (!zoomed) { zoomed = true; MapFollow.on = true }
                followTo(map, loc)
            }
        }
    }

    val preview by com.arabaos.launcher.drive.Navigator.preview.collectAsStateWithLifecycle()
    val nav by com.arabaos.launcher.drive.Navigator.nav.collectAsStateWithLifecycle()
    val navError by com.arabaos.launcher.drive.Navigator.error.collectAsStateWithLifecycle()
    LaunchedEffect(mapRef, night, preview, nav?.route) {
        val map = mapRef ?: return@LaunchedEffect
        val pts = (nav?.route ?: preview)?.points
        // Stil tam yüklenince çiz (yüklenmeden çizilen rota görünmüyordu)
        map.getStyle { _ ->
            runCatching { drawRoute(map, pts) }.onFailure { android.util.Log.w("SkyAyca", "rota çizilemedi", it) }
            drawMe(map, SpeedRepo.position.value)
            // Önizlemede rotanın tamamı (konumum + varış) ekrana sığsın
            if (nav == null && !pts.isNullOrEmpty()) {
                MapFollow.on = false
                val b = org.maplibre.android.geometry.LatLngBounds.Builder()
                pts.forEach { b.include(LatLng(it.second, it.first)) }
                SpeedRepo.position.value?.let { b.include(LatLng(it.latitude, it.longitude)) }
                runCatching { map.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(), 90, 260, 90, 150), 1200) }
            }
        }
    }
    LaunchedEffect(mapRef, nav != null) {
        val map = mapRef ?: return@LaunchedEffect
        if (nav != null) {
            SkyPrefs.saveMapMode("3d")
            map.moveCamera(CameraUpdateFactory.zoomTo(17.0))
            applyMapMode(map)
        }
    }

    val session = remember(mapView) {
        MapSession(mapView::onStart, mapView::onResume, mapView::onPause, mapView::onStop, mapView::onDestroy)
    }
    DisposableEffect(mapView) { onDispose { session.close() } }
    DisposableEffect(lifecycle, mapView) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> session.onStart()
                Lifecycle.Event.ON_RESUME -> session.onResume()
                Lifecycle.Event.ON_PAUSE -> session.onPause()
                Lifecycle.Event.ON_STOP -> session.onStop()
                else -> {}
            }
        }
        // addObserver replays START and RESUME when the owner is already active.
        lifecycle.addObserver(obs)
        val mem = object : android.content.ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) { if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW && level != android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) mapView.onLowMemory() }
            override fun onConfigurationChanged(c: android.content.res.Configuration) {}
            @Deprecated("") override fun onLowMemory() { mapView.onLowMemory() }
        }
        context.applicationContext.registerComponentCallbacks(mem)
        onDispose {
            lifecycle.removeObserver(obs)
            context.applicationContext.unregisterComponentCallbacks(mem)
            session.onStop()
        }
    }

    var searchId by remember { mutableStateOf(0) }
    var searching by remember { mutableStateOf(false) }
    fun runSearch() {
        val q = query.trim()
        if (q.length < 2 || searching) return
        focus.clearFocus()
        val id = ++searchId
        searching = true
        results = emptyList()
        scope.launch {
            val result = runCatching { PlaceSearch.search(q) }
            if (id != searchId) return@launch
            searching = false
            result.onSuccess {
                results = it
                if (it.isEmpty()) Toast.makeText(context, "Sonuç bulunamadı", Toast.LENGTH_SHORT).show()
            }.onFailure { Toast.makeText(context, "Arama yapılamadı. İnterneti kontrol edin.", Toast.LENGTH_SHORT).show() }
        }
    }

    @Suppress("DEPRECATION") // MapLibre'nin basit işaretçi API'si; ileride sembol katmanına geçilecek
    fun goTo(p: Place) {
        val map = mapRef ?: return
        results = emptyList()
        query = p.name.substringBefore(',')
        searchId++; searching = false
        if (openExternalRoute(context, p.name, p.lat, p.lon)) return
        MapFollow.on = false
        marker?.let { map.removeMarker(it) }
        marker = map.addMarker(MarkerOptions().position(LatLng(p.lat, p.lon)).title(p.name))
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(p.lat, p.lon), 13.0), 1200)
        com.arabaos.launcher.drive.Navigator.plan(p.name, p.lat, p.lon)
    }

    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp))) {
        androidx.compose.runtime.key(mapView) { AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize()) }
        mapError?.let { e ->
            Text("Harita yüklenemedi: $e", fontSize = 13.sp, color = Color.White,
                modifier = Modifier.align(Alignment.Center).background(Color(0xCC000000), RoundedCornerShape(10.dp)).padding(10.dp))
        }
        // Yalnızca "konum var mı" izlenir; her GPS okumasında bütün ekran yeniden kurulmaz
        if (remember { SpeedRepo.position.map { it == null }.distinctUntilChanged() }.collectAsStateWithLifecycle(SpeedRepo.position.value == null).value) {
            Text("Konum bekleniyor (GPS)…", fontSize = 13.sp, color = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).background(Color(0x99000000), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 4.dp))
        }

        if (showSpeed) SpeedGauge(compact = true, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp))

        // Yakınlaştır / uzaklaştır / konumum
        Column(
            Modifier.align(Alignment.CenterStart).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SquareButton(Icons.Filled.Add, "Yakınlaştır") { mapRef?.animateCamera(CameraUpdateFactory.zoomIn()) }
            SquareButton(Icons.Filled.Remove, "Uzaklaştır") { mapRef?.animateCamera(CameraUpdateFactory.zoomOut()) }
            SquareButton(Icons.Filled.MyLocation, "Konumum") {
                val map = mapRef ?: return@SquareButton
                if (!granted) {
                    permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))
                } else if (SpeedRepo.position.value != null) {
                    map.animateCamera(CameraUpdateFactory.zoomTo(16.0))
                    applyMapMode(map)
                } else {
                    Toast.makeText(context, "Konum henüz alınamadı (GPS bekleniyor)", Toast.LENGTH_SHORT).show()
                }
            }
            SquareButton(Icons.Filled.ViewInAr, if (SkyPrefs.mapMode == "3d") "2B görünüm" else "3B görünüm", selected = SkyPrefs.mapMode == "3d") {
                SkyPrefs.saveMapMode(if (SkyPrefs.mapMode == "3d") "heading" else "3d")
            }
            // Görünüm: yön yukarı → kuzey yukarı → 3B
            SquareButton(Icons.Filled.Explore, "Harita görünümü") {
                SkyPrefs.saveMapMode(when (SkyPrefs.mapMode) { "heading" -> "north"; "north" -> "3d"; else -> "heading" })
                Toast.makeText(context, when (SkyPrefs.mapMode) { "north" -> "Kuzey yukarı"; "3d" -> "3B görünüm"; else -> "Yön yukarı" }, Toast.LENGTH_SHORT).show()
            }
        }

        NavOverlay(nav, preview, navError, Modifier.align(Alignment.TopCenter).padding(12.dp), onClear = {
            marker?.let { m -> mapRef?.removeMarker(m) }; marker = null; query = ""
        })

        // Basılı tutulan yer için seçenekler
        pressed?.let { p ->
            fun close() { pressedMarker?.let { mapRef?.removeMarker(it) }; pressedMarker = null; pressed = null }
            Column(
                Modifier.align(Alignment.Center).padding(16.dp).widthIn(max = 560.dp)
                    .shadow(12.dp, RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("📍 " + p.name, fontSize = 17.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Ev" to "🏠 Ev", "İş 1" to "💼 İş 1", "İş 2" to "💼 İş 2", "Favori" to "★ Favori").forEach { (lbl, txt) ->
                        androidx.compose.material3.FilledTonalButton(onClick = {
                            com.arabaos.launcher.data.Favorites.save(lbl, p.name, p.lat, p.lon)
                            Toast.makeText(context, "$txt olarak kaydedildi", Toast.LENGTH_SHORT).show()
                            close()
                        }) { Text(txt, fontSize = 16.sp) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.Button(onClick = { val t = p; close(); goTo(t) }) { Text("➜ Buraya git", fontSize = 16.sp) }
                    androidx.compose.material3.OutlinedButton(onClick = { close() }) { Text("Kapat", fontSize = 16.sp) }
                }
            }
        }

        // Varış noktası arama
        if (nav == null) Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp)) {
            // Arama kutusuna dokununca, henüz bir şey yazılmadıysa son gidilen yerler
            val recent by com.arabaos.launcher.data.Favorites.recent.collectAsStateWithLifecycle()
            if (searchFocused && query.isBlank() && results.isEmpty() && recent.isNotEmpty()) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface)
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Son gidilen yerler", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text("Temizle", fontSize = 14.sp, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { com.arabaos.launcher.data.Favorites.clearRecent() }.padding(6.dp))
                    }
                    recent.take(5).forEach { r ->
                        Text("🕘 " + r.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().clickable { focus.clearFocus(); goTo(Place(r.name, r.lat, r.lon)) }.padding(horizontal = 14.dp, vertical = 12.dp))
                    }
                }
            }
            if (results.isNotEmpty()) {
                LazyColumn(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    items(results) { p ->
                        Text(
                            p.name, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().clickable { goTo(p) }.padding(14.dp),
                        )
                    }
                }
            }
            val favs by com.arabaos.launcher.data.Favorites.list.collectAsStateWithLifecycle()
            Row(
                Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val slots = com.arabaos.launcher.data.Favorites.SLOTS
                val chips = slots.map { s -> favs.firstOrNull { it.label == s } ?: com.arabaos.launcher.data.Favorites.Fav(s, "", 0.0, 0.0) }
                    .filter { it.name.isNotEmpty() || it.label != "İş 2" } + favs.filter { it.label !in slots }
                chips.forEach { f ->
                    val icon = when (f.label) { "Ev" -> "🏠 Ev"; "İş 1", "İş 2" -> "💼 " + f.label; else -> "★ " + f.name.substringBefore(',').take(18) }
                    Text(
                        icon, fontSize = 16.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .pointerInput(f) {
                                detectTapGestures(
                                    onTap = {
                                        if (f.name.isEmpty()) Toast.makeText(context, "${f.label} kayıtlı değil: haritada yere parmağınızı basılı tutun ve \"${f.label}\" seçin", Toast.LENGTH_LONG).show()
                                        else goTo(Place(f.name, f.lat, f.lon))
                                    },
                                    onLongPress = {
                                        if (f.name.isNotEmpty()) { com.arabaos.launcher.data.Favorites.remove(f); Toast.makeText(context, "Silindi", Toast.LENGTH_SHORT).show() }
                                    },
                                )
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { searchId++; searching = false; results = emptyList(); query = it },
                enabled = !LocalDriveLock.current, singleLine = true,
                placeholder = { Text(if (LocalDriveLock.current) "Sürüşte yazı kapalı; kayıtlı yerleri ya da sesli komutu kullanın" else "Varış noktası ara") },
                leadingIcon = {
                    if (searching) androidx.compose.material3.CircularProgressIndicator(Modifier.size(22.dp))
                    else IconButton(onClick = { runSearch() }) { Icon(Icons.Filled.Search, "Ara") }
                },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = {
                        searchId++; searching = false; query = ""
                        results = emptyList()
                        marker?.let { m -> mapRef?.removeMarker(m) }
                        marker = null
                        com.arabaos.launcher.drive.Navigator.stop()
                    }) { Icon(Icons.Filled.Close, "Temizle") }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                ),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).onFocusChanged { searchFocused = it.isFocused },
            )
        }
    }
}

/** Cihaz OpenGL ES 3.0 destekliyor mu (MapLibre için gerekli) */
fun glEs3(context: android.content.Context): Boolean = runCatching {
    (context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager)
        .deviceConfigurationInfo.reqGlEsVersion >= 0x30000
}.getOrDefault(true)

@Composable
private fun NoGlMap() {
    androidx.compose.foundation.layout.Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("SkyView haritası bu cihazda açılamıyor", fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        Text("Cihazın grafik birimi OpenGL ES 2.0 veriyor; harita motoru (MapLibre) ES 3.0 istiyor. Uygulama kapanmasın diye harita başlatılmadı.",
            fontSize = 15.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text("Ayarlar > Harita ve canlı trafik bölümünden Yandex anahtarı girip Yandex haritasını seçebilirsiniz.", fontSize = 15.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}
