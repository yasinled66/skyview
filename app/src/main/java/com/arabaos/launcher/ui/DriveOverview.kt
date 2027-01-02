package com.arabaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arabaos.launcher.car.*
import com.arabaos.launcher.drive.SpeedRepo
import com.arabaos.launcher.info.WeatherRepo
import com.arabaos.launcher.telemetry.Arrival
import com.arabaos.launcher.telemetry.DashboardLayout
import com.arabaos.launcher.telemetry.DriveSplit
import com.arabaos.launcher.settings.MediaSource
import com.arabaos.launcher.settings.SkyUi

/**
 * Sade görünümün sol paneli. Sürerken hız öndedir; [parked] iken panel genişler, araç ve park işleri öne çıkar.
 * Harita her iki durumda da sağda, yerinde kalır.
 */
@Composable
internal fun DriveOverview(modifier: Modifier, parked: Boolean, battery: () -> Unit, media: () -> Unit, climate: () -> Unit, tools: () -> Unit, maintenance: () -> Unit = {}) {
    val hidden = SkyPrefs.hiddenPanel
    BoxWithConstraints(modifier.clip(dockShape).background(MaterialTheme.colorScheme.surface)) {
        val roomy = maxHeight >= 470.dp
        val scene = maxHeight >= 390.dp
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(if (roomy) 12.dp else 8.dp)) {
            StatusLine(parked, maintenance)
            if (!parked) SpeedLine(big = roomy)
            if (scene || parked) CarScene(rememberNow().hour, Modifier.weight(1f).fillMaxWidth()) else Spacer(Modifier.weight(1f))
            if ("battery" !in hidden || "range" !in hidden) Energy(battery)
            if (parked) ParkActions(climate, tools)
            if ("player" !in hidden) PlayerCard(Modifier.fillMaxWidth().height(68.dp), media)
        }
    }
}

/** Solda park hâlinde yaklaşan bakım, sağda vites. Saat ve sıcaklık üst çubuktadır. */
@Composable
private fun StatusLine(parked: Boolean, maintenance: () -> Unit) {
    val v by VehicleRepo.state.collectAsStateWithLifecycle()
    val speed by SpeedRepo.state.collectAsStateWithLifecycle()
    val items by Maintenance.items.collectAsStateWithLifecycle()
    val odo = DriveSplit.live(v.odometerKm, VehicleRepo.statusOf(v, "km", vehicleStatus(v)))
    val today = rememberNow().toLocalDate().takeIf { Maintenance.today() != null }
    val due = if (parked) remember(items, odo, today) { Maintenance.due(items, odo, today).firstOrNull { it.level <= Maintenance.Level.SOON } } else null
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            due?.let { Text("🔧 ${it.item.name}: ${it.text}", fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (it.level == Maintenance.Level.LATE) SkyDanger else SkyWarn,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = maintenance).padding(vertical = 4.dp)) }
        }
        Gears(shownGear(v, speed.kmh))
    }
}

@Composable
private fun shownGear(v: VehicleRepo.Vehicle, gps: Int?): String? =
    DashboardLayout.displayGear(v.gear, VehicleRepo.statusOf(v, "gear", vehicleStatus(v)), maxOf(gps ?: 0, v.speedKmh ?: 0))

/** Vites okunamıyorsa hiçbir harf yanmaz */
@Composable
private fun Gears(gear: String?) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.semantics(mergeDescendants = true) { contentDescription = if (gear == null) "Vites okunamıyor" else "Vites $gear" }) {
        listOf("P", "R", "N", "D").forEach { g ->
            val on = g == gear
            Text(g, fontSize = 19.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                color = if (on) colors.surface else colors.onSurfaceVariant.copy(alpha = if (gear == null) .5f else .8f),
                modifier = Modifier.width(36.dp).clip(RoundedCornerShape(9.dp)).background(if (on) colors.onSurface else Color.Transparent).padding(vertical = 3.dp))
        }
    }
}

@Composable
private fun SpeedLine(big: Boolean) {
    if ("speed" in SkyPrefs.hiddenPanel) return
    val v by VehicleRepo.state.collectAsStateWithLifecycle()
    val speed by SpeedRepo.state.collectAsStateWithLifecycle()
    val kmh = speed.kmh ?: DriveSplit.live(v.speedKmh, vehicleStatus(v), 0..300)
    val size = if (big) 108 else 72
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(kmh?.toString() ?: "—", fontSize = size.sp, lineHeight = (size * .88f).sp, letterSpacing = (-2).sp, maxLines = 1,
            color = if (speed.over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        Text("km/sa", Modifier.padding(start = 8.dp).align(Alignment.Bottom).padding(bottom = if (big) 12.dp else 8.dp), fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        if (speed.limit != null) LimitSign(speed.limit, if (big) 62 else 50)
    }
}

/** Şarj ve menzil. SkyView rotası etkinken varışta kalacak şarj da gösterilir. */
@Composable
private fun Energy(onOpen: () -> Unit) {
    val v by VehicleRepo.state.collectAsStateWithLifecycle()
    val nav by com.arabaos.launcher.drive.Navigator.nav.collectAsStateWithLifecycle()
    val status = vehicleStatus(v)
    val hidden = SkyPrefs.hiddenPanel
    val soc = DriveSplit.live(v.socPct, VehicleRepo.statusOf(v, "soc", status), 0..100)
    val km = DriveSplit.live(v.rangeKm, VehicleRepo.statusOf(v, "range", status))
    val arrival = Arrival.soc(soc, km.takeUnless { v.rangeEstimated }, nav?.takeIf { !it.arrived }?.let { it.toStopM ?: it.remainingM })
    val colors = MaterialTheme.colorScheme
    val fill = when { soc == null -> colors.surfaceVariant; soc <= 15 -> SkyDanger; else -> SkyGreen }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Batarya raporu", onClick = onOpen), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if ("battery" !in hidden) Text(soc?.let { "%$it" } ?: "—", fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold)
            arrival?.let {
                Text(if (it > 0) (if (nav?.stopAhead != null) "   Durakta ≈%$it" else "   Varışta ≈%$it") else if (nav?.stopAhead != null) "   Durağa yetmeyebilir" else "   Varışa yetmeyebilir", fontSize = 16.sp, maxLines = 1,
                    color = if (it > 10) colors.onSurfaceVariant else SkyWarn)
            }
            Spacer(Modifier.weight(1f))
            if ("range" !in hidden) Text(km?.let { (if (v.rangeEstimated) "≈" else "") + "$it km" } ?: "— km", fontSize = 24.sp, lineHeight = 28.sp, maxLines = 1)
        }
        if ("battery" !in hidden) Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(colors.surfaceVariant)) {
            if (soc != null) Box(Modifier.fillMaxHeight().fillMaxWidth(soc / 100f).clip(RoundedCornerShape(6.dp)).background(fill))
            if (arrival != null && arrival > 0) Box(Modifier.fillMaxHeight().fillMaxWidth(arrival / 100f)) {
                Box(Modifier.align(Alignment.CenterEnd).width(4.dp).fillMaxHeight().background(colors.onSurface))
            }
        }
    }
}

/** Yalnızca vites P iken. Bagaj ve koltuk komutlarının park denetimi ayrıca CarBridge içinde yapılır. */
@Composable
private fun ParkActions(climate: () -> Unit, tools: () -> Unit) {
    val ctx = LocalContext.current
    var trunk by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) {
            SkyTile("Bagaj", Modifier.fillMaxWidth(), Icons.Filled.Luggage) { trunk = true }
            DropdownMenu(trunk, { trunk = false }) {
                DropdownMenuItem({ Text("Bagajı aç") }, { trunk = false; CarBridge.send(ctx, CarCommand.TrunkOpen) })
                DropdownMenuItem({ Text("Bagajı kapat") }, { trunk = false; CarBridge.send(ctx, CarCommand.TrunkClose) })
            }
        }
        SkyTile("Koltuk", Modifier.weight(1f), Icons.Filled.EventSeat) { CarBridge.openSeat(ctx) }
        SkyTile("Klima", Modifier.weight(1f), Icons.Filled.AcUnit, onClick = climate)
        SkyTile("Diğer", Modifier.weight(1f), Icons.Filled.Tune, onClick = tools)
    }
}

/** Park görünümü: P birkaç saniye kararlı kalınca açılır, vites değişince hemen kapanır */
@Composable
internal fun rememberParked(): Boolean {
    val v by VehicleRepo.state.collectAsStateWithLifecycle()
    val speed by SpeedRepo.state.collectAsStateWithLifecycle()
    val inPark = SkyPrefs.parkView && shownGear(v, speed.kmh) == "P"
    var parked by remember { mutableStateOf(false) }
    LaunchedEffect(inPark) { if (inPark) { kotlinx.coroutines.delay(1500); parked = true } else parked = false }
    return parked && inPark
}

@Composable
private fun PlayerCard(modifier: Modifier, media: () -> Unit) {
    val m = rememberMedia(progress = false)
    val colors = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    Row(modifier.clip(RoundedCornerShape(16.dp)).background(colors.surfaceVariant).clickable(onClickLabel = "Müzik kaynağı seç") { picking = true }.padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            DropdownMenu(expanded = picking, onDismissRequest = { picking = false }) {
                listOf(MediaSource.BLUETOOTH, MediaSource.YTMUSIC, MediaSource.RADIO, MediaSource.USB, MediaSource.SPOTIFY).forEach { source ->
                    DropdownMenuItem(text = { Text(source.title) }, leadingIcon = { Icon(sourceIcon(source), null) }, onClick = {
                        picking = false
                        if (source == MediaSource.YTMUSIC) openMusicPane(ctx)
                        else {
                            MediaNav.show(youtube = false, player = false)
                            SkyUi.saveSource(source)
                        }
                        media()
                    })
                }
            }
            Text(mediaTitle(m), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(mediaSubtitle(m), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, color = colors.onSurfaceVariant)
        }
        MediaButtons(m, 52)
    }
}
