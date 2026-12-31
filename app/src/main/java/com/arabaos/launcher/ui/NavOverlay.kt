package com.arabaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.drive.Navigator
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val ROUTE_SRC = "skyview-route"
private const val ROUTE_LAYER = "skyview-route-line"

/** Rota çizgisini haritaya çizer (points null ise siler) */
internal fun drawRoute(map: MapLibreMap, points: List<Pair<Double, Double>>?) {
    val style = map.style ?: return
    val json = if (points.isNullOrEmpty()) """{"type":"FeatureCollection","features":[]}"""
    else """{"type":"Feature","geometry":{"type":"LineString","coordinates":[""" +
        points.joinToString(",") { "[${it.first},${it.second}]" } + "]}}"
    val src = style.getSourceAs<GeoJsonSource>(ROUTE_SRC)
    if (src != null) { src.setGeoJson(json); return }
    style.addSource(GeoJsonSource(ROUTE_SRC, json))
    val line = LineLayer(ROUTE_LAYER, ROUTE_SRC).withProperties(
        PropertyFactory.lineColor("#1E88E5"),
        PropertyFactory.lineWidth(8f),
        PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
    )
    // Rota, konum noktasının ALTINDA kalsın (nokta örtülmesin)
    if (style.getLayer(ME_LAYER) != null) style.addLayerBelow(line, ME_LAYER) else style.addLayer(line)
}

private const val ME_SRC = "skyview-me"
private const val ME_LAYER = "skyview-me-dot"

private var lastDirection = 0f

internal fun drawMe(map: MapLibreMap, location: android.location.Location?) {
    val style = map.style ?: return
    if (location != null && location.hasBearing() && (!location.hasSpeed() || location.speed > 1.5f))
        lastDirection = location.bearing
    val json = if (location == null) """{"type":"FeatureCollection","features":[]}"""
    else """{"type":"Feature","geometry":{"type":"Point","coordinates":[${location.longitude},${location.latitude}]}}"""
    val source = style.getSourceAs<GeoJsonSource>(ME_SRC)
    if (source != null) {
        source.setGeoJson(json)
        style.getLayer(ME_LAYER)?.setProperties(PropertyFactory.iconRotate(lastDirection))
        return
    }
    style.addSource(GeoJsonSource(ME_SRC, json))
    style.addLayer(org.maplibre.android.style.layers.SymbolLayer(ME_LAYER, ME_SRC).withProperties(
        PropertyFactory.iconImage("skyview-car"),
        PropertyFactory.iconRotationAlignment("map"),
        PropertyFactory.iconPitchAlignment("viewport"),
        PropertyFactory.iconAllowOverlap(true),
        PropertyFactory.iconIgnorePlacement(true),
        PropertyFactory.iconRotate(lastDirection)
    ))
}

@Composable
internal fun NavOverlay(
    nav: Navigator.Nav?,
    preview: Navigator.Route?,
    error: String?,
    modifier: Modifier,
    onClear: () -> Unit,
) {
    val card = Modifier.widthIn(max = if (preview?.stop != null || nav?.stopAhead != null) 760.dp else 560.dp).clip(RoundedCornerShape(18.dp))
    when {
        nav != null -> Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val step = nav.next
            val voiceWarn by com.arabaos.launcher.voice.Speaker.status.collectAsState()
            voiceWarn?.takeIf { !it.startsWith("Ses hazırlanıyor") }?.let {
                Text("🔇 $it", fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 10.dp, vertical = 4.dp))
            }
            Row(
                card.background(Color0).padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(if (nav.arrived) "◉" else step?.icon ?: "↑", fontSize = 48.sp, color = androidx.compose.ui.graphics.Color.White)
                Column {
                    Text(if (nav.arrived) "Hedefe ulaştınız" else Navigator.km(nav.toNextM),
                        fontSize = 30.sp, fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color.White)
                    if (!nav.arrived) Text(step?.text ?: "", fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        color = androidx.compose.ui.graphics.Color.White)
                }
            }
            Row(
                card.background(MaterialTheme.colorScheme.surface).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val eta = SimpleDateFormat("HH:mm", Locale("tr")).format(Date(com.arabaos.launcher.net.SafeTime.displayNow() + (nav.remainingS * 1000).toLong()))
                Text("${Navigator.km(nav.remainingM)} · ${Navigator.mins(nav.remainingS)} · varış $eta" + if (nav.stopAhead != null) " + şarj" else "", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                nav.stopAhead?.let { s ->
                    Text("⚡ ${s.name.take(22)} · ${Navigator.km(nav.toStopM ?: 0.0)}", fontSize = 16.sp, maxLines = 1, color = SkyWarn, modifier = Modifier.weight(1f, false), overflow = TextOverflow.Ellipsis)
                    OutlinedButton(onClick = { Navigator.skipStop() }) { Text("Durağı atla") }
                }
                OutlinedButton(onClick = { Navigator.stop(); onClear() }) { Text("Bitir") }
            }
        }
        preview != null -> Row(
            modifier.then(card).background(MaterialTheme.colorScheme.surface).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val opts = Navigator.options.collectAsState().value
            val shortest = opts.minByOrNull { it.distanceM }
            val (soc, range) = liveRange()
            val charge by Navigator.charge.collectAsState()
            Column(Modifier.weight(1f, false), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                opts.forEachIndexed { i, r ->
                    val tag = if (r.stop != null) "" else listOfNotNull(if (i == 0) "en hızlı" else null, if (r === shortest && opts.size > 1) "en kısa" else null).joinToString(", ")
                    Text(
                        Navigator.km(r.distanceM) + " · " + Navigator.mins(r.durationS) + (if (tag.isNotEmpty()) "  ($tag)" else "") + (r.stop?.let { "\n⚡ ${Navigator.km(it.atM)} sonra ${it.label}" } ?: ""),
                        fontSize = if (r === preview) 19.sp else 15.sp,
                        fontWeight = if (r === preview) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { Navigator.select(r) }.padding(4.dp),
                    )
                }
                val reach = com.arabaos.launcher.drive.ChargeStop.reachM(soc, range)
                if (preview.stop == null && reach != null && preview.distanceM > reach) Text("Menzil bu yola yetmeyebilir", fontSize = 15.sp, color = SkyWarn)
                if (preview.stop != null && com.arabaos.launcher.drive.ChargeStop.oneIsEnough(soc, range, preview.afterStopM) == false) Text("Tek durak yetmeyebilir; yolda bir kez daha şarj gerekebilir", fontSize = 15.sp, color = SkyWarn)
                Text(charge ?: "Ücretsiz rota (OpenStreetMap) · trafik verisi yok", fontSize = 12.sp, color = if (charge == null) Muted else MaterialTheme.colorScheme.onSurface)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                Button(onClick = {
                    Navigator.destination?.let { d -> openExternalRoute(ctx, d.first, d.second, d.third, preferredYandex(ctx), preview.stop) }
                }) { Text("Yandex’te aç") }
                OutlinedButton(onClick = { SkyPrefs.saveMapMode("3d"); Navigator.start() }) { Text("Trafiksiz 3B") }
                if (preview.stop == null) OutlinedButton(onClick = { Navigator.addChargeStop(soc, range) }) { Text("⚡ Şarj duraklı") }
            }
            if (preview.stop == null) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val ctx2 = androidx.compose.ui.platform.LocalContext.current
                listOf("Ev" to "🏠 Ev yap", "İş 1" to "💼 İş 1", "İş 2" to "💼 İş 2", "Favori" to "★ Favori").forEach { (lbl, txt) ->
                    Text(txt, fontSize = 14.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                        Navigator.destination?.let { d ->
                            com.arabaos.launcher.data.Favorites.save(lbl, d.first, d.second, d.third)
                            android.widget.Toast.makeText(ctx2, "${d.first.substringBefore(',')}: $lbl olarak kaydedildi", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
            OutlinedButton(onClick = { Navigator.stop(); onClear() }) { Text("İptal") }
        }
        error != null -> Text(error, modifier.then(card).background(MaterialTheme.colorScheme.surface).padding(12.dp))
    }
}

/** Yalnızca canlı okunan yüzde ve menzil */
@Composable
internal fun liveRange(): Pair<Int?, Int?> {
    val v by com.arabaos.launcher.car.VehicleRepo.state.collectAsState()
    val st = vehicleStatus(v)
    fun live(x: Int?, f: String) = com.arabaos.launcher.telemetry.DriveSplit.live(x, com.arabaos.launcher.car.VehicleRepo.statusOf(v, f, st))
    return live(v.socPct, "soc") to live(v.rangeKm, "range")
}

/** Manevra kartı: vurgu renginin koyusu, üstünde her temada beyaz yazı okunur */
private val Color0 get() = androidx.compose.ui.graphics.Color(com.arabaos.launcher.settings.ThemeManager.mix(ThemeState.colors.accent, 0xFF000000, 0.60f))
