package com.arabaos.launcher.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.apps.AppLauncher
import com.arabaos.launcher.apps.AppRepo
import com.arabaos.launcher.car.VehicleRepo
import com.arabaos.launcher.drive.Navigator
import com.arabaos.launcher.drive.SpeedRepo
import com.arabaos.launcher.media.MediaRepo
import com.arabaos.launcher.radio.RadioPlayer
import com.arabaos.launcher.settings.DashboardMode
import com.arabaos.launcher.settings.DriveLock
import com.arabaos.launcher.settings.MediaSource
import com.arabaos.launcher.settings.SkyUi
import com.arabaos.launcher.telemetry.BluetoothInfo
import com.arabaos.launcher.telemetry.DashboardLayout as Layout
import com.arabaos.launcher.telemetry.DataStatus

/** Araç hareket ederken true: ayarlar ve metin girişleri kapalı */
val LocalDriveLock = compositionLocalOf { false }

@Composable
fun rememberDriveLock(): Boolean {
    val gps by SpeedRepo.state.collectAsState()
    val veh by VehicleRepo.state.collectAsState()
    val car = veh.speedKmh?.takeIf { VehicleRepo.dataStatus(veh) == DataStatus.LIVE }
    val moving = DriveLock.moving(gps.kmh, car)
    var locked by remember { mutableStateOf(false) }
    // Kilit hemen kapanır, açılması için 3 sn durmak gerekir (dur-kalkta titremesin)
    LaunchedEffect(moving) { if (moving) locked = true else { kotlinx.coroutines.delay(3000); locked = false } }
    return locked && DriveLock.enabled
}

/** Araç verisi ve o anki durumu (eskiyen veri kendiliğinden "GÜNCEL DEĞİL" olur) */
@Composable
private fun rememberVehicle(): Pair<VehicleRepo.Vehicle, DataStatus> {
    val v by VehicleRepo.state.collectAsState()
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1000); tick++ } }
    return v to remember(tick, v) { VehicleRepo.dataStatus(v) }
}

/** Üst çubuktaki Sürüş / Navigasyon / Multimedya seçimi */
@Composable
fun ModeSwitch(onMode: (DashboardMode) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surface).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        DashboardMode.entries.forEach { m ->
            val on = SkyUi.mode == m
            val icon = when (m) { DashboardMode.DRIVING -> Icons.Filled.DirectionsCar; DashboardMode.NAVIGATION -> Icons.Filled.Map; else -> Icons.Filled.MusicNote }
            Row(Modifier.height(48.dp).clip(RoundedCornerShape(20.dp)).background(if (on) SkyCyan else androidx.compose.ui.graphics.Color.Transparent)
                .clickable { onMode(m) }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = if (on) OnAccent else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                Text(" " + m.title, fontSize = 15.sp, maxLines = 1, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, color = if (on) OnAccent else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun ColumnScope.Metric(label: String, value: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

fun eta(seconds: Double): String = java.text.SimpleDateFormat("HH:mm", java.util.Locale("tr"))
    .format(java.util.Date(com.arabaos.launcher.net.SafeTime.displayNow() + (seconds * 1000).toLong()))

/** Kalan mesafe ve varış: yalnızca SkyView'un kendi yönlendirmesi çalışıyorsa bilinir */
@Composable
private fun ColumnScope.RouteInfo() {
    val nav by Navigator.nav.collectAsState()
    val n = nav
    if (n == null) Metric("Rota", "Rota yok")
    else {
        Metric("Kalan mesafe", Navigator.km(n.remainingM))
        Metric("Varış", eta(n.remainingS) + " · " + Navigator.mins(n.remainingS))
    }
}

/** Navigasyon modunun solundaki dar araç sütunu */
@Composable
fun NavVehicleColumn(modifier: Modifier, onDriving: () -> Unit) {
    val gps by SpeedRepo.state.collectAsState()
    val (v, st) = rememberVehicle()
    Column(modifier.skyCard(24.dp).padding(10.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(gps.kmh?.toString() ?: "—", fontSize = 56.sp, lineHeight = 58.sp, fontWeight = FontWeight.Bold, color = if (gps.over) SkyDanger else MaterialTheme.colorScheme.onSurface)
                Text(if (gps.over) "Sınırı aştınız" else "km/sa", fontSize = 13.sp, color = if (gps.over) SkyDanger else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (gps.limit != null) { Spacer(Modifier.width(12.dp)); LimitSign(gps.limit, 48) }
        }
        GearPill(Layout.displayGear(v.gear, VehicleRepo.statusOf(v, "gear", st), maxOf(gps.kmh ?: 0, v.speedKmh ?: 0)))
        Metric("Batarya", Layout.displayValue(v.socPct?.let { "%$it" }, VehicleRepo.statusOf(v, "soc", st)))
        Metric(if (v.rangeEstimated) "Tahmini menzil" else "Menzil", Layout.displayValue(v.rangeKm?.let { "$it km" }, VehicleRepo.statusOf(v, "range", st)))
        RouteInfo()
        Text(Layout.statusLabel(st), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = statusColor(st))
        val ctx = LocalContext.current
        if (SkyPrefs.mapEngine == "yandex") FilledTonalButton(onClick = { Shortcut.NAV.open(ctx) }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Yandex uygulaması", fontSize = 16.sp, maxLines = 1) }
        FilledTonalButton(onClick = onDriving, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Sürüş modu", fontSize = 16.sp, maxLines = 1) }
    }
}

/** Multimedya modu: büyük kapak ve denetimler, kaynak ayrıntısı, sağda küçük araç ve navigasyon bilgisi */
@Composable
fun MultimediaScreen(onMap: () -> Unit) {
    val ctx = LocalContext.current
    val m = rememberMedia()
    // Görünen sekme: kullanıcının seçtiği kaynak; seçmediyse çalan kaynak, o da yoksa YouTube Music
    val shown = SkyUi.mediaSource.takeIf { it != MediaSource.NONE } ?: m.source.takeIf { it != MediaSource.NONE } ?: MediaSource.YTMUSIC
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1.05f).fillMaxHeight().skyCard(24.dp).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Cover(m, 300)
            Text(mediaTitle(m), fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 18.dp))
            Text(mediaSubtitle(m), fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
            m.state.album?.let { Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Album, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Text(" $it", fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } }
            Progress(m, Modifier.padding(top = 14.dp))
            val pos = m.state.positionMs; val dur = m.state.durationMs
            if (pos != null && dur != null) Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(mmss(pos), fontSize = 13.sp, modifier = Modifier.weight(1f)); Text(mmss(dur), fontSize = 13.sp)
            }
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) { MediaButtons(m, 72) }
            // Telefondaki şarkı (Bluetooth) araçta açılır; aynı saniyeden sürmesi kesin değildir
            val query = com.arabaos.launcher.media.ContinueHere.query(m.state.title, m.state.artist)
            if (query != null && (m.source == MediaSource.BLUETOOTH || m.source == MediaSource.OTHER)) FilledTonalButton(onClick = {
                val position = m.state.positionMs ?: 0L; val duration = m.state.durationMs ?: 0L
                if (m.state.isPlaying) m.hub.bridge(m.source)?.pause()
                continueOnCar(ctx, query, position, duration)
            }, modifier = Modifier.padding(top = 12.dp).height(56.dp)) { Text("Burada devam et", fontSize = 17.sp, maxLines = 1) }
            MediaPermissionChip(Modifier.padding(top = 12.dp))
        }
        Column(Modifier.weight(1.2f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(MediaSource.YTMUSIC, MediaSource.RADIO, MediaSource.BLUETOOTH, MediaSource.USB, MediaSource.OTHER, MediaSource.SPOTIFY).forEach { s ->
                    val on = s == shown
                    Column(Modifier.weight(1f).height(64.dp).skyCard(16.dp, on).clickable { SkyUi.saveSource(s) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(sourceIcon(s), null, tint = if (on) SkyCyan else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
                        Text(s.title, fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
            when (shown) {
                MediaSource.YTMUSIC -> YtMusicPane(Modifier.weight(1f).fillMaxWidth())
                MediaSource.RADIO -> { CarRadioCard(m); RadioPanel(onClose = null, modifier = Modifier.weight(1f).fillMaxWidth()) }
                else -> Column(Modifier.weight(1f).fillMaxWidth().skyCard(20.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (shown) {
                        MediaSource.BLUETOOTH -> BluetoothDetail(m)
                        MediaSource.SPOTIFY -> SpotifyDetail(m)
                        MediaSource.USB -> UsbSource()
                        else -> OtherSources()
                    }
                }
            }
        }
        Column(Modifier.width(230.dp).fillMaxHeight().skyCard(24.dp).padding(10.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val gps by SpeedRepo.state.collectAsState()
            val (v, st) = rememberVehicle()
            Metric("Hız", (gps.kmh?.toString() ?: "—") + " km/sa")
            Metric("Batarya", Layout.displayValue(v.socPct?.let { "%$it" }, VehicleRepo.statusOf(v, "soc", st)))
            Metric(if (v.rangeEstimated) "Tahmini menzil" else "Menzil", Layout.displayValue(v.rangeKm?.let { "$it km" }, VehicleRepo.statusOf(v, "range", st)))
            Text(Layout.statusLabel(st), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = statusColor(st))
            val nav by Navigator.nav.collectAsState()
            nav?.next?.let { s -> Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(s.icon, fontSize = 30.sp)
                Column(Modifier.padding(start = 8.dp)) {
                    Text(Navigator.km(nav!!.toNextM), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(s.text, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            } }
            RouteInfo()
            FilledTonalButton(onClick = onMap, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Icon(Icons.Filled.Navigation, null, modifier = Modifier.size(20.dp)); Text(" Haritayı aç", fontSize = 16.sp, maxLines = 1)
            }
        }
    }
}

@Composable
fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Aracın FM radyosu. SkyView tuneri yönetemez (sistem izni ister; doğrulanmamış MCU/CAN komutu gönderilmez):
 * frekans ve ad yalnızca radyo uygulaması yayınlıyorsa gösterilir, ayar için orijinal uygulama açılır.
 */
@Composable
private fun CarRadioCard(m: MediaUi) {
    val ctx = LocalContext.current
    val pkg = remember { AppLauncher.findRadio(ctx) }
    val fm = m.hub.radio.fmState()
    val last = remember(RadioPlayer.state.collectAsState().value.station) { RadioPlayer.lastStation() }
    Column(Modifier.fillMaxWidth().skyCard(20.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Aracın FM radyosu", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                val freq = m.hub.radio.fmFrequency()?.let { String.format(java.util.Locale("tr"), "%.1f MHz", it) }
                Text(when {
                    pkg == null -> "Radyo uygulaması bulunamadı"
                    !fm.connected -> "Frekans okunamıyor; ayar için radyo uygulamasını açın"
                    else -> listOfNotNull(freq ?: "Frekans okunamıyor", m.hub.radio.fmName()).joinToString(" · ")
                }, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            if (fm.canSkipPrevious) FilledTonalButton(onClick = { mediaCommand(ctx, m.hub.radio.fmPrevious()) }) { Text("‹") }
            if (fm.canSkipNext) FilledTonalButton(onClick = { mediaCommand(ctx, m.hub.radio.fmNext()) }) { Text("›") }
            FilledTonalButton(enabled = pkg != null, onClick = {
                if (pkg == null || !AppLauncher.open(ctx, pkg)) Toast.makeText(ctx, "Radyo uygulaması açılamadı", Toast.LENGTH_SHORT).show()
            }) { Text("Radyoyu aç") }
        }
        if (last != null && RadioPlayer.state.collectAsState().value.station == null)
            FilledTonalButton(onClick = { RadioPlayer.play(ctx, last) }, modifier = Modifier.fillMaxWidth()) { Text("Son istasyon: ${last.name}", maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

@Composable
private fun BluetoothDetail(m: MediaUi) {
    val ctx = LocalContext.current
    var info by remember { mutableStateOf(BluetoothInfo.read()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(3000); info = BluetoothInfo.read() } }
    fun yn(b: Boolean?, y: String, n: String) = when (b) { true -> y; false -> n; null -> "okunamadı" }
    Text("Bluetooth müzik", fontSize = 18.sp, fontWeight = FontWeight.Bold)
    InfoLine("Bluetooth", yn(info.enabled, "açık", "kapalı"))
    InfoLine("Telefon", yn(info.phoneConnected, "bağlı", "bağlı değil"))
    InfoLine("Medya bağlantısı", yn(info.mediaConnected, "bağlı", "bağlı değil"))
    val s = m.hub.bluetooth.getState()
    InfoLine("Oynatma", when { !MediaRepo.hasPermission(ctx) -> "bildirim erişimi izni yok"; s.isPlaying -> "çalıyor"; s.title != null -> "durdu"; else -> "müzik oturumu yok" })
    InfoLine("Bluetooth müzik uygulaması", if (remember { AppLauncher.isInstalled(ctx, "com.skyworth.car.carbtmusic") }) "yüklü" else "bu cihazda yok")
    InfoLine("Telefon görüşme uygulaması", if (remember { AppLauncher.isInstalled(ctx, "com.skyworth.car.skycommunication") }) "yüklü" else "bu cihazda yok")
    FilledTonalButton(onClick = { openBluetooth(ctx) }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Bluetooth müziği aç", fontSize = 16.sp) }
}

@Composable
private fun SpotifyDetail(m: MediaUi) {
    val ctx = LocalContext.current
    val installed = remember { AppLauncher.isInstalled(ctx, AppRepo.SPOTIFY) }
    Text("Spotify", fontSize = 18.sp, fontWeight = FontWeight.Bold)
    InfoLine("Uygulama", if (installed) "yüklü" else "bu cihazda yüklü değil")
    val s = m.hub.spotify.getState()
    InfoLine("Oynatma", when { !MediaRepo.hasPermission(ctx) -> "bildirim erişimi izni yok"; !s.connected -> "açık oturum yok"; s.isPlaying -> "çalıyor"; else -> "durdu" })
    if (installed) FilledTonalButton(onClick = { openSpotify(ctx) }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Spotify'ı aç", fontSize = 16.sp) }
    else FilledTonalButton(onClick = { WebPlayerActivity.open(ctx, "https://open.spotify.com") }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Spotify web oynatıcısı", fontSize = 16.sp) }
    Text("SkyView yalnızca Spotify'ın açık müzik oturumunu gösterir ve yönetir; hesabınıza erişmez. Bazı hesaplarda parça atlama Spotify tarafından kısıtlanır; o zaman düğme kapalı görünür.",
        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun OtherSources() {
    val ctx = LocalContext.current
    Text("Diğer müzik uygulamaları", fontSize = 18.sp, fontWeight = FontWeight.Bold)
    FilledTonalButton(onClick = { if (!AppLauncher.open(ctx, "ru.yandex.music")) WebPlayerActivity.open(ctx, "https://music.yandex.com") }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Yandex Music", fontSize = 16.sp) }
}
