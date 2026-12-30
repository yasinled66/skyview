package com.arabaos.launcher.ui

import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arabaos.launcher.car.*
import com.arabaos.launcher.drive.SpeedRepo
import com.arabaos.launcher.info.WeatherRepo
import com.arabaos.launcher.telemetry.DashboardLayout
import com.arabaos.launcher.telemetry.DataStatus

/** Compact driving layout. The map stays mounted when an adjacent panel opens. */
@Composable
internal fun DriveOverview(modifier: Modifier, battery: () -> Unit, media: () -> Unit, tools: () -> Unit) {
    val ctx = LocalContext.current
    val v by VehicleRepo.state.collectAsStateWithLifecycle()
    val speed by SpeedRepo.state.collectAsStateWithLifecycle()
    val weather by WeatherRepo.state.collectAsStateWithLifecycle()
    val status = vehicleStatus(v)
    val hidden = SkyPrefs.hiddenPanel
    val gear = DashboardLayout.displayGear(v.gear, VehicleRepo.statusOf(v, "gear", status),
        maxOf(speed.kmh ?: 0, v.speedKmh ?: 0))
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    val now = rememberNow()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth().clip(shape).background(colors.surface).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (SkyPrefs.clock != "off") Text("%02d:%02d".format(now.hour, now.minute), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                weather.tempC?.let { Text("   $it°", fontSize = 16.sp, color = colors.onSurfaceVariant) }
                Spacer(Modifier.weight(1f))
                Text("SkyView", color = SkyCyan, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if ("car" !in hidden) {
                    val art = CarPhoto.bitmap.takeIf { SkyPrefs.customPhoto } ?: remember(SkyPrefs.carModel) {
                        VehicleArt.bitmap(ctx, SkyPrefs.carModel, true).asImageBitmap()
                    }
                    Image(art, null, Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit, alpha = .18f)
                }
                if ("speed" !in hidden) {
                    val size = (maxHeight.value * .46f).coerceIn(42f, 94f)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(speed.kmh?.toString() ?: "—", fontWeight = FontWeight.SemiBold,
                            fontSize = size.sp, lineHeight = (size + 4).sp, maxLines = 1,
                            color = if (speed.over) colors.error else colors.onSurface)
                        Text("km/sa", fontSize = 14.sp, color = colors.onSurfaceVariant)
                    }
                    Box(Modifier.align(Alignment.TopEnd)) { LimitSign(speed.limit, 42) }
                }
            }
            GearPill(gear)
            if ("battery" !in hidden || "range" !in hidden) {
                Spacer(Modifier.height(8.dp))
                val socStatus = VehicleRepo.statusOf(v, "soc", status)
                val rangeStatus = VehicleRepo.statusOf(v, "range", status)
                val soc = v.socPct?.takeIf { it in 0..100 && socStatus != DataStatus.SIMULATED }
                val km = v.rangeKm?.takeIf { it >= 0 && rangeStatus != DataStatus.SIMULATED }
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SkyCyan.copy(alpha = .10f))
                    .clickable(onClick = battery).padding(horizontal = 12.dp, vertical = 9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if ("range" !in hidden) Text(DashboardLayout.displayValue(km?.let {
                            (if (v.rangeEstimated) "≈" else "") + "$it km" }, rangeStatus),
                            fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                        else Spacer(Modifier.weight(1f))
                        if ("battery" !in hidden) Text(DashboardLayout.displayValue(soc?.let { "%$it" }, socStatus),
                            fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Icon(Icons.Filled.ChevronRight, "Batarya raporu", tint = SkyCyan)
                    }
                    if ("battery" !in hidden && soc != null && socStatus == DataStatus.LIVE) {
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(progress = { soc / 100f }, modifier = Modifier.fillMaxWidth(), color = SkyCyan)
                    }
                }
            }
        }
        OverviewClimate()
        val m = rememberMedia()
        Row(Modifier.fillMaxWidth().height(72.dp).clip(shape).background(colors.surface)
            .clickable(onClick = media).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(start = 6.dp)) {
                Text(mediaTitle(m), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(mediaSubtitle(m), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, color = colors.onSurfaceVariant)
            }
            MediaButtons(m, 48)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton({ CarBridge.openSeat(ctx) }, Modifier.weight(1f).height(50.dp), contentPadding = PaddingValues(4.dp)) {
                Icon(Icons.Filled.EventSeat, null); Text("  Koltuk")
            }
            FilledTonalButton(tools, Modifier.weight(1f).height(50.dp), contentPadding = PaddingValues(4.dp)) {
                Icon(Icons.Filled.Tune, null); Text("  Kontroller")
            }
        }
    }
}

@Composable
private fun OverviewClimate() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { ClimateRepo.start(ctx) }
    val c by ClimateRepo.state.collectAsStateWithLifecycle()
    val value = c?.setTemp?.takeIf { it in 5f..45f }
    val colors = MaterialTheme.colorScheme
    val desc = listOfNotNull(c?.inside?.let { "İç %.1f°".format(it) }, c?.fan?.let { "Fan $it" }).joinToString(" · ")
    Row(Modifier.fillMaxWidth().height(78.dp).clip(RoundedCornerShape(22.dp)).background(colors.surface)
        .padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ CarBridge.send(ctx, CarCommand.TempStep(false)) }, enabled = value != null) {
            Icon(Icons.Filled.Remove, "Sıcaklığı azalt")
        }
        Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { CarBridge.openClimate(ctx) }
            .padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value?.let { "Klima  %.1f°".format(java.util.Locale("tr"), it) } ?: "Klima ›",
                fontSize = 21.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(desc.ifEmpty { "Araç ekranını aç" }, fontSize = 14.sp, maxLines = 1, color = colors.onSurfaceVariant)
        }
        IconButton({ CarBridge.send(ctx, CarCommand.TempStep(true)) }, enabled = value != null) {
            Icon(Icons.Filled.Add, "Sıcaklığı artır")
        }
    }
}
