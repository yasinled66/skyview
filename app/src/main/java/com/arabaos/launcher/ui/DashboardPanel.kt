package com.arabaos.launcher.ui

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.car.VehicleRepo
import com.arabaos.launcher.telemetry.DashboardLayout as Layout
import com.arabaos.launcher.telemetry.DataStatus as Status
import com.arabaos.launcher.drive.SpeedRepo
import com.arabaos.launcher.drive.TripRepo
import com.arabaos.launcher.info.WeatherRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val TR = Locale("tr", "TR")

/** Kullanıcının kendi araç fotoğrafı. Seçilmezse araç simgesi gösterilir. */
object CarPhoto {
    var bitmap by mutableStateOf<ImageBitmap?>(null)
        private set

    private fun file(c: Context) = File(c.filesDir, "car_photo.jpg")

    fun load(c: Context) {
        val f = file(c)
        if (f.exists()) bitmap = decode(f)
    }

    suspend fun set(c: Context, uri: Uri) {
        val f = file(c)
        val bmp = withContext(Dispatchers.IO) {
            c.contentResolver.openInputStream(uri)?.use { input -> f.outputStream().use { input.copyTo(it) } }
            decode(f)
        }
        bitmap = bmp
    }

    private fun decode(f: File): ImageBitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        var sample = 1
        while (bounds.outWidth / sample > 1400) sample *= 2
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?.asImageBitmap()
    }
}

// Fresh readings already invalidate the UI. Only schedule a wake-up if they stop.
@Composable
internal fun vehicleStatus(veh: VehicleRepo.Vehicle): Status {
    var expired by androidx.compose.runtime.remember(veh) { androidx.compose.runtime.mutableStateOf(VehicleRepo.stale(veh)) }
    if (veh.status == "ok" && !expired) androidx.compose.runtime.LaunchedEffect(veh) {
        kotlinx.coroutines.delay((veh.readAt + 21000L - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(1L))
        expired = true
    }
    return VehicleRepo.dataStatus(veh)
}

@Composable
fun DashboardPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val speed by SpeedRepo.state.collectAsStateWithLifecycle()
    val trip by TripRepo.state.collectAsStateWithLifecycle()
    val veh by VehicleRepo.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            runCatching { CarPhoto.set(context, uri); SkyPrefs.usePhoto(true) }
                .onFailure { Toast.makeText(context, "Fotoğraf okunamadı", Toast.LENGTH_SHORT).show() }
        }
    }

    val sessions by com.arabaos.launcher.car.ChargeLog.sessions.collectAsStateWithLifecycle()
    val charging = isCharging(veh, sessions)

    val density = androidx.compose.ui.platform.LocalDensity.current
    FitHeight(modifier.skyCard(24.dp).padding(horizontal = 12.dp, vertical = 6.dp)) {
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density * 0.85f, density.fontScale)) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val hide = SkyPrefs.hiddenPanel
        val plugged = veh.chargePortConnected == true
        val st = vehicleStatus(veh)
        val socSt = VehicleRepo.statusOf(veh, "soc", st); val rangeSt = VehicleRepo.statusOf(veh, "range", st)
        val gearSt = VehicleRepo.statusOf(veh, "gear", st)
        val shows = Layout.showsValue(st)
        // Hız ve hız sınırı (GPS)
        if ("speed" !in hide) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            Text(
                speed.kmh?.toString() ?: "—", fontSize = Layout.SPEED_TEXT_SIZE_SP.sp, lineHeight = 66.sp, fontWeight = FontWeight.Bold,
                color = if (speed.over) androidx.compose.ui.graphics.Color(0xFFE53935) else MaterialTheme.colorScheme.onSurface,
            )
            Text(" km/sa", fontSize = 20.sp, modifier = Modifier.padding(top = 26.dp))
            Spacer(Modifier.weight(1f))
            LimitSign(speed.limit, 48)
        }
        val gear = Layout.displayGear(veh.gear, gearSt, maxOf(speed.kmh ?: 0, veh.speedKmh ?: 0))
        GearPill(gear, big = true)
        if (gear == null) Text("Vites okunamadı" + if (VehicleRepo.adbStatus == "bağlı") "" else " · araç ADB bağlantısı: " + VehicleRepo.adbStatus,
            fontSize = 11.sp, color = SkyWarn)
        Column(Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val car: @Composable (Modifier) -> Unit = { m -> Box(
            m.height(110.dp).clip(RoundedCornerShape(16.dp))
                .background(Brush.radialGradient(listOf(SkyCyan.copy(alpha = .16f), Color.Transparent), radius = with(androidx.compose.ui.platform.LocalDensity.current) { 135.dp.toPx() }))
                .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            contentAlignment = Alignment.Center) {
            val photo = CarPhoto.bitmap.takeIf { SkyPrefs.customPhoto }
            val image = photo ?: androidx.compose.runtime.remember(SkyPrefs.carModel, SkyPrefs.carView) {
                VehicleArt.bitmap(context, SkyPrefs.carModel, SkyPrefs.carView == "top").asImageBitmap()
            }
            Image(image, "Araç", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        } }
        val ring: @Composable () -> Unit = { SocRing(veh.socPct.takeIf { shows }, charging && shows, Modifier.size(138.dp), plugged && shows, socSt) }
        // Geniş panelde (harita ekranı) araç ve batarya yan yana, dar panelde alt alta
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 318.dp) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                if ("car" !in hide) car(Modifier.weight(1f))
                if ("battery" !in hide) ring()
            } else Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if ("car" !in hide) car(Modifier.fillMaxWidth())
                if ("battery" !in hide) ring()
            }
        }
        if ("range" !in hide) Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(SkyCyan.copy(alpha = .10f))
                .border(1.dp, SkyCyan.copy(alpha = .30f), RoundedCornerShape(15.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Route, null, tint = SkyCyan, modifier = Modifier.size(22.dp))
            Text(if (veh.rangeEstimated) "Tahmini menzil" else "Kalan menzil", Modifier.weight(1f), fontSize = 14.sp, maxLines = 1)
            Text(Layout.displayValue(veh.rangeKm?.let { if (veh.rangeEstimated) "≈$it km" else "$it km" }, rangeSt), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = SkyCyan, maxLines = 1)
        }
        if (plugged && !charging && shows) Text("Şarj kablosu takılı", fontSize = 13.sp)
        // Şarj bilgileri: yalnızca okunan değerler
        val kw = veh.chargeKw?.takeIf { shows && it > 0.05f }
        // Park hâlinde güç, üreticinin gerilim ve akımından hesaplanır; ham değerler araçta doğrulamak için altında yazılır
        val parked = veh.gear == "P" && (veh.speedKmh ?: 0) == 0 && !VehicleRepo.stale(veh)
        val pack = if (parked) com.arabaos.launcher.car.Pack.kw(veh.packV, veh.packRawA) else null
        InfoRow(Icons.Filled.Bolt, if (pack != null) "Batarya gücü" else "Şarj gücü",
            if (pack != null) "≈" + String.format(TR, "%.1f kW", pack) else Layout.displayValue(veh.chargeKw?.let { String.format(TR, "%.1f kW", it) }, st))
        if (parked && (veh.packV != null || veh.packRawA != null)) Text(
            "Ham: ${veh.packV ?: "—"} V · ${veh.packRawA ?: "—"} A · durum ${veh.chargeState ?: "—"} · soket ${veh.socket ?: "—"}",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val left = if (charging && kw != null && veh.socPct != null) {
            val h = (100 - veh.socPct!!).coerceAtLeast(0) / 100.0 * 86.0 / kw
            "≈${(h).toInt()} sa ${((h * 60) % 60).toInt()} dk"
        } else "—"
        if (charging && shows) InfoRow(Icons.Filled.Timer, "Kalan süre (%100)", left)
        // Yol sayaçları
        if ("trip" !in hide) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Tile("TRIP A", km(trip.tripAKm), Modifier.weight(1f), onReset = TripRepo::resetA)
            Tile("TRIP B", km(trip.tripBKm), Modifier.weight(1f), onReset = TripRepo::resetB)
            Tile("TOPLAM", Layout.displayValue(veh.odometerKm?.let { "%,d km".format(it).replace(',', '.') }, VehicleRepo.statusOf(veh, "km", st)), Modifier.weight(1f))
        }
        // Araç saati yanlışsa uyarı
        if (java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) < 2025) {
            val dctx = androidx.compose.ui.platform.LocalContext.current
            Text("Aracın tarihi yanlış (${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)}). Tarih ayarlarını aç",
                fontSize = 12.sp, color = androidx.compose.ui.graphics.Color(0xFFFF5252),
                modifier = Modifier.clickable { runCatching { dctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_DATE_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } })
            ClockFixOffer()
        }
        Text("Araç verisi: " + Layout.statusLabel(st), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = statusColor(st))
        if (st == Status.SIMULATED) Text(if (veh.real.isEmpty()) "Kaynak test aracı (Toy Vehicle): değerler gerçek araç verisi değildir"
            else "Vites, batarya gibi işaretsiz değerler üreticinin kendi verisidir; (TEST) yazanlar gerçek değildir", fontSize = 12.sp, color = statusColor(st), textAlign = TextAlign.Center)
        if (veh.status != "ok") Text(
            when (veh.status) {
                "bekliyor" -> "Araç verisi: ilk okuma bekleniyor"
                "izin-yok" -> "Araç verisi: sistem izni yok, ADB deneniyor"
                "adb-yok" -> "Araç verisi: ADB açık değil (5555)"
                "adb-onay" -> "Araç verisi: araç ekranındaki ADB onayını kabul edin"
                "veri-yok" -> "Araç verisi: bu araç bu değerleri vermiyor"
                else -> "Araç verisi: bu cihazda android.car yok"
            }, fontSize = 12.sp, color = Muted,
        )
        MediaPermissionChip()
        }
    }
    }
    }
}

/** İçerik alana sığmazsa küçültülür: panelde kaydırma yok, hiçbir şey dışarıda kalmaz */
@Composable
private fun FitHeight(modifier: Modifier, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content, modifier) { m, c ->
        val p = m.first().measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
        val s = if (p.height > c.maxHeight) c.maxHeight.toFloat() / p.height else 1f
        layout(c.maxWidth, c.maxHeight) {
            p.placeWithLayer(0, 0) { scaleX = s; scaleY = s; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f) }
        }
    }
}

@Composable
private fun InfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = SkyGreen, modifier = Modifier.size(22.dp))
        Text("  $label", fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier, onReset: (() -> Unit)? = null) {
    // Sıfırlama: kutucuğa dokunup ↺ ile (yer kaplamasın diye küçük)
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(vertical = 5.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            if (onReset != null) Text(" ↺", fontSize = 19.sp, color = SkyCyan, modifier = Modifier.clickable(onClick = onReset).padding(horizontal = 8.dp, vertical = 5.dp))
        }
        Text(value, fontSize = if (value.length > 8) 14.sp else 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center)
    }
}

private fun km(v: Double) = String.format(TR, "%.1f km", v)
private fun hm(sec: Long) = String.format(TR, "%d:%02d", sec / 3600, (sec / 60) % 60)

private fun weatherIcon(code: Int?): ImageVector = when (code) {
    null -> Icons.Filled.Cloud
    0, 1 -> Icons.Filled.WbSunny
    in 51..67, in 80..82 -> Icons.Filled.Umbrella
    in 71..77, 85, 86 -> Icons.Filled.AcUnit
    in 95..99 -> Icons.Filled.Thunderstorm
    else -> Icons.Filled.Cloud
}
