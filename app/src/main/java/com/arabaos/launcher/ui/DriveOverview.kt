package com.arabaos.launcher.ui

import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.graphics.Brush
import com.arabaos.launcher.drive.TripRepo
import com.arabaos.launcher.telemetry.DriveSplit
import java.util.Locale
import com.arabaos.launcher.settings.MediaSource
import com.arabaos.launcher.settings.SkyUi

private val panelShape = RoundedCornerShape(20.dp)
private val tr = Locale("tr")
private val mint get() = if (ThemeState.night) Color(0xFF50E7BB) else Color(0xFF00755E)
private val ice get() = if (ThemeState.night) Color(0xFF74C9FF) else Color(0xFF105EB3)
private val lilac get() = if (ThemeState.night) Color(0xFFC4A1FF) else Color(0xFF653AAA)

@Composable
private fun Modifier.tintedCard(tone: Color): Modifier {
    val surface = MaterialTheme.colorScheme.surface
    return fillMaxWidth().clip(panelShape).background(surface)
        .background(Brush.linearGradient(listOf(tone.copy(alpha = if (ThemeState.night) .20f else .11f), tone.copy(alpha = .025f))))
        .border(1.dp, tone.copy(alpha = .23f), panelShape)
}

@Composable
internal fun DriveOverview(modifier: Modifier, battery: () -> Unit, media: () -> Unit, tools: () -> Unit) {
    val hidden = SkyPrefs.hiddenPanel
    val energy = "battery" !in hidden || "range" !in hidden
    val music = "player" !in hidden
    BoxWithConstraints(modifier) {
        val wide = maxWidth >= DriveSplit.TWO_COLUMNS.dp && maxHeight >= 406.dp
        val gap = Arrangement.spacedBy(8.dp)
        val cardsWidth = maxWidth * .45f
        val trips = maxHeight >= 590.dp && "trip" !in hidden
        if (wide) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = gap) {
                Instruments(Modifier.weight(1f).fillMaxHeight(), showTrip = "trip" !in hidden)
                Column(Modifier.width(cardsWidth).fillMaxHeight(), verticalArrangement = gap) {
                    if (energy) EnergyCard(Modifier.weight(1f), battery, true)
                    ClimateCard(Modifier.weight(1.08f), true)
                    if (music) PlayerCard(Modifier.weight(1.16f), media, true)
                    Actions(tools, true)
                }
            }
        } else {
            val short = maxHeight < 410.dp
            Column(Modifier.fillMaxSize(), verticalArrangement = gap) {
                Instruments(Modifier.weight(1f).fillMaxWidth(), showTrip = trips)
                if (energy) EnergyCard(Modifier.height(if (short) 48.dp else 58.dp), battery, false)
                if (!short) ClimateCard(Modifier.height(62.dp), false)
                if (music && !short) PlayerCard(Modifier.height(62.dp), media, false)
                Actions(tools, false)
            }
        }
    }
}

@Composable
private fun Instruments(modifier: Modifier, showTrip: Boolean) {
    val ctx = LocalContext.current
    val v by VehicleRepo.state.collectAsStateWithLifecycle()
    val speed by SpeedRepo.state.collectAsStateWithLifecycle()
    val weather by WeatherRepo.state.collectAsStateWithLifecycle()
    val status = vehicleStatus(v)
    val hidden = SkyPrefs.hiddenPanel
    val gear = DashboardLayout.displayGear(v.gear, VehicleRepo.statusOf(v, "gear", status),
        maxOf(speed.kmh ?: 0, v.speedKmh ?: 0))
    val colors = MaterialTheme.colorScheme
    val now = rememberNow()
    val kmh = speed.kmh ?: DriveSplit.live(v.speedKmh, status, 0..300)
    Column(modifier.clip(panelShape).background(colors.surface)
        .background(Brush.radialGradient(listOf(SkyCyan.copy(alpha = .22f), Color.Transparent)))
        .padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (SkyPrefs.clock != "off") Text("%02d:%02d".format(now.hour, now.minute), fontSize = 19.sp, fontWeight = FontWeight.Bold)
            weather.tempC?.let { Text("  $it°", fontSize = 15.sp, color = colors.onSurfaceVariant) }
            Spacer(Modifier.weight(1f))
            Text("SkyView", color = SkyCyan, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
        }
        Spacer(Modifier.height(6.dp))
        GearPill(gear)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if ("car" !in hidden) {
                val art = CarPhoto.bitmap.takeIf { SkyPrefs.customPhoto } ?: remember(SkyPrefs.carModel) {
                    VehicleArt.bitmap(ctx, SkyPrefs.carModel, true).asImageBitmap()
                }
                Image(art, null, Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit,
                    alpha = if ("speed" in hidden) .94f else if (ThemeState.night) .63f else .26f)
            }
            if ("speed" !in hidden) {
                val size = minOf(maxHeight.value * .40f, maxWidth.value * .36f).coerceIn(32f, 94f)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(kmh?.toString() ?: "—", fontWeight = FontWeight.Medium, fontSize = size.sp,
                        lineHeight = (size + 3).sp, maxLines = 1,
                        color = if (speed.over) colors.error else colors.onSurface)
                    Text("km/sa", fontSize = 14.sp, color = colors.onSurface)
                }
                if (speed.limit != null) Box(Modifier.align(Alignment.TopEnd)) { LimitSign(speed.limit, 40) }
            }
        }
        if (showTrip) TripLine()
    }
}

@Composable
private fun TripLine() {
    val trip by TripRepo.state.collectAsStateWithLifecycle()
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf("Trip A" to trip.tripAKm, "Trip B" to trip.tripBKm).forEach { (label, km) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (km > 0) "%.1f km".format(tr, km) else "—", fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

@Composable
private fun EnergyCard(modifier: Modifier, onOpen: () -> Unit, tall: Boolean) {
    val v by VehicleRepo.state.collectAsStateWithLifecycle()
    val status = vehicleStatus(v)
    val hidden = SkyPrefs.hiddenPanel
    val soc = DriveSplit.live(v.socPct, VehicleRepo.statusOf(v, "soc", status), 0..100)
    val km = DriveSplit.live(v.rangeKm, VehicleRepo.statusOf(v, "range", status))
    val colors = MaterialTheme.colorScheme
    Column(modifier.tintedCard(mint).clickable(onClick = onOpen)
        .padding(horizontal = 12.dp), verticalArrangement = Arrangement.Center) {
        if (tall) Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.BatteryFull, null, tint = mint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(4.dp))
            Text(if ("battery" in hidden) "Menzil" else "Batarya", fontSize = 15.sp, color = mint, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.ChevronRight, "Batarya raporu", tint = mint)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if ("battery" !in hidden) Text(soc?.let { "%$it" } ?: "—", fontSize = if (tall) 26.sp else 21.sp,
                fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.weight(1f))
            if ("range" !in hidden) Text(km?.let { (if (v.rangeEstimated) "≈" else "") + "$it km" } ?: "— km",
                fontSize = if (tall) 16.sp else 19.sp, maxLines = 1, fontWeight = FontWeight.Medium)
            if (!tall) Icon(Icons.Filled.ChevronRight, "Batarya raporu", tint = mint)
        }
        if ("battery" !in hidden && soc != null) {
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(panelShape).background(colors.surfaceVariant)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(soc / 100f).background(
                    Brush.horizontalGradient(listOf(ice, mint))))
            }
        }
    }
}

@Composable
private fun ClimateCard(modifier: Modifier, tall: Boolean) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { ClimateRepo.start(ctx) }
    val c by ClimateRepo.state.collectAsStateWithLifecycle()
    val value = c?.setTemp?.takeIf { it in 5f..45f }
    val colors = MaterialTheme.colorScheme
    val power = when (c?.raw?.get("power")?.toFloatOrNull()) {
        1f -> true
        0f -> false
        else -> null
    }
    val desc = listOfNotNull(c?.inside?.let { "İç %.1f°".format(tr, it) }, c?.fan?.let { "Fan $it" }).joinToString(" · ")
    Column(modifier.tintedCard(ice),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (tall && power != null) Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Klima", fontSize = 16.sp, color = ice, modifier = Modifier.weight(1f))
            ClimatePower(power)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (!tall && power != null) ClimatePower(power)
            IconButton({ CarBridge.send(ctx, CarCommand.TempStep(false)) }, enabled = value != null) {
                Icon(Icons.Filled.Remove, "Sıcaklığı azalt")
            }
            Box(Modifier.weight(1f).height(48.dp).clickable { CarBridge.openClimate(ctx) }, contentAlignment = Alignment.Center) {
                Text(value?.let { "%.1f°".format(tr, it) } ?: "Klima ›",
                    fontSize = 21.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            IconButton({ CarBridge.send(ctx, CarCommand.TempStep(true)) }, enabled = value != null) {
                Icon(Icons.Filled.Add, "Sıcaklığı artır")
            }
        }
        if (tall && power == null) Text("Klima paneli", fontSize = 14.sp, color = ice)
        if (tall && desc.isNotEmpty() && value != null && power == null) Text(desc, fontSize = 13.sp, maxLines = 1, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun ClimatePower(power: Boolean?) {
    val ctx = LocalContext.current
    TextButton(onClick = {
        if (power == null) CarBridge.openClimate(ctx)
        else CarBridge.send(ctx, CarCommand.AcPower(!power))
    }, modifier = Modifier.height(48.dp), contentPadding = PaddingValues(horizontal = 8.dp)) {
        Icon(Icons.Filled.PowerSettingsNew, null, modifier = Modifier.size(20.dp))
        Text(when (power) { true -> " Kapat"; false -> " Aç"; null -> " Klima ›" }, maxLines = 1)
    }
}

@Composable
private fun PlayerCard(modifier: Modifier, media: () -> Unit, tall: Boolean) {
    val m = rememberMedia(progress = false)
    val colors = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    val card = modifier.tintedCard(lilac).clickable { picking = true }
    @Composable fun title(width: Modifier) {
        Column(width.padding(horizontal = 12.dp)) {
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
    }
    if (tall) Column(card, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Badge(Icons.Filled.MusicNote, lilac, false, 30.dp, "Medya")
            title(Modifier.weight(1f))
        }
        Row { MediaButtons(m, 48) }
    } else Row(card, verticalAlignment = Alignment.CenterVertically) {
        title(Modifier.weight(1f))
        MediaButtons(m, 48)
    }
}

@Composable
private fun Actions(tools: () -> Unit, narrow: Boolean) {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton({ CarBridge.openSeat(ctx) }, Modifier.weight(1f).height(54.dp), contentPadding = PaddingValues(2.dp)) {
            Icon(Icons.Filled.EventSeat, "Koltuk ayarı", tint = lilac)
            if (!narrow) Text("  Koltuk")
        }
        FilledTonalButton(tools, Modifier.weight(1f).height(54.dp), contentPadding = PaddingValues(2.dp)) {
            Icon(Icons.Filled.Tune, "Kontroller", tint = ice)
            if (!narrow) Text("  Kontroller")
        }
    }
}
