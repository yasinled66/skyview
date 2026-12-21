package com.arabaos.launcher.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.arabaos.launcher.car.CarBridge
import com.arabaos.launcher.drive.SpeedRepo
import com.arabaos.launcher.drive.TripRepo
import com.arabaos.launcher.info.WeatherRepo
import com.arabaos.launcher.voice.Speaker
import com.arabaos.launcher.voice.VoiceCommands
import com.arabaos.launcher.voice.VoiceController
import com.arabaos.launcher.voice.VoiceUi

/** Ortadaki büyük alanda ne gösterildiği. Harita varsayılan. */
enum class Tab { Map, Radio, Music, Apps, Car }

@Composable
fun AppRoot() {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(Tab.Map) }
    // Radyo listesi sol sütunda açılır; harita yerinde kalır
    var radioOpen by rememberSaveable { mutableStateOf(false) }
    // SkyView ayarları da sol sütunda açılır
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    SkyPrefs.load()

    // Launcher'da geri tuşu haritaya döner, uygulamadan çıkmaz.
    BackHandler(enabled = true) { tab = Tab.Map }
    LaunchedEffect(SkyPrefs.autoNight) {
        while (true) {
            val p = com.arabaos.launcher.drive.SpeedRepo.position.value
            runCatching { ThemeState.auto(p?.latitude, p?.longitude) }
            kotlinx.coroutines.delay(60_000)
        }
    }

    // --- Konum: hız, yol sayacı ve hava durumu için ---
    var locationGranted by remember { mutableStateOf(SpeedRepo.hasPermission(context)) }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { locationGranted = SpeedRepo.hasPermission(context) }
    LaunchedEffect(Unit) {
        Speaker.init(context)
        TripRepo.start()
        WeatherRepo.start(context)
        com.arabaos.launcher.phone.CallRepo.start(context)
        if (!locationGranted) locationLauncher.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }
    DisposableEffect(locationGranted) {
        if (locationGranted) SpeedRepo.start(context)
        onDispose { SpeedRepo.stop() }
    }

    // --- Sesli komut ---
    val startVoice = {
        VoiceController.toggle(context) { heard ->
            VoiceCommands.handle(context, heard) { tab = it }
        }
    }
    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { ok -> if (ok) startVoice() }
    val onMic = {
        val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (ok) startVoice() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
    // "Hey SkyView": ayardan açıldıysa ve mikrofon izni varsa dinlemeye başla
    LaunchedEffect(SkyPrefs.wake, SkyPrefs.brandName) {
        VoiceController.wakeWanted = SkyPrefs.wake
        if (SkyPrefs.wake) {
            VoiceController.startWake(context, SkyPrefs.wakeName()) { heard -> VoiceCommands.handle(context, heard) { tab = it } }
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else VoiceController.stopWake()
    }
    val voiceUi by VoiceController.ui.collectAsState()
    val listening = voiceUi is VoiceUi.Listening

    // Ekran boyutu ayarı: tüm düğme ve yazılar bu oranda küçülür/büyür
    val baseDensity = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(baseDensity.density * SkyPrefs.scale, baseDensity.fontScale)
    ) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        // Geniş ekranda (araç ekranı) solda gösterge paneli; dar ekranda sadece hız haritanın üstünde
        val showDashboard = maxWidth >= 900.dp
        val smallDash = (maxWidth * 0.235f).coerceIn(292.dp, 440.dp)
        // Harita sekmesinde harita ekranın %58'i; kalan %42 menü (78) + araç paneli + boşluklar (8+8+8)
        val dashWidth = if (tab == Tab.Map) (maxWidth * com.arabaos.launcher.telemetry.DashboardLayout.VEHICLE_PANEL_WEIGHT - 102.dp).coerceAtLeast(292.dp) else smallDash
        val mediaWidth = ((maxWidth - 102.dp) * 0.44f).coerceAtMost(com.arabaos.launcher.telemetry.DashboardLayout.MEDIA_MAX_WIDTH_DP.dp)
        val panelShown = showDashboard && !settingsOpen && !radioOpen

        Column(Modifier.fillMaxSize()) {
            TopBar(tab = tab, onTab = { tab = it }, showGear = !panelShown)

            Row(
                Modifier.weight(1f).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NavRail(tab, { t -> if (t == Tab.Radio) { radioOpen = !radioOpen; settingsOpen = false } else { tab = t; if (t == Tab.Map) { radioOpen = false; settingsOpen = false } } }, listening, onMic,
                    radioOpen = radioOpen, settingsOpen = settingsOpen, onSettings = { settingsOpen = !settingsOpen; radioOpen = false })
                if (settingsOpen) SettingsPanel(onClose = { settingsOpen = false }, modifier = Modifier.width(dashWidth.coerceAtLeast(400.dp)).fillMaxHeight())
                else if (radioOpen) RadioPanel(onClose = { radioOpen = false }, modifier = Modifier.width(dashWidth.coerceAtLeast(380.dp)).fillMaxHeight())
                else if (showDashboard) DashboardPanel(Modifier.width(dashWidth).fillMaxHeight())

                Box(Modifier.weight(1f).fillMaxHeight().clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))) {
                    when (tab) {
                        Tab.Map -> if (SkyPrefs.mapEngine == "yandex" && SkyPrefs.yandexKey.isNotBlank()) YandexMapScreen() else MapScreen(showSpeed = !showDashboard)
                        Tab.Radio -> RadioScreen(onBack = { tab = Tab.Map })
                        Tab.Music -> Panel { MusicScreen() }
                        Tab.Apps -> Panel { AppsScreen() }
                        Tab.Car -> Panel { CarHub() }
                    }
                    VoiceOverlay(Modifier.align(Alignment.TopCenter).padding(16.dp))
                    CarNotice(Modifier.align(Alignment.BottomCenter).padding(16.dp))
                    com.arabaos.launcher.phone.CallOverlay(Modifier.align(Alignment.Center))
                    UpdateBanner(Modifier.align(Alignment.TopEnd).padding(16.dp), visible = tab != Tab.Car) // Araç ekranında kendi kartı var
                    PhoneRouteDialog(onShowMap = { tab = Tab.Map })
                }
            }

            // Haritada: solda kısa medya çubuğu (en çok 640 dp), sağda tek sıra kısayol; diğer ekranlarda yalnızca kısayol
            if (tab == Tab.Map) androidx.compose.foundation.layout.Row(Modifier.padding(start = 94.dp, end = 8.dp, top = 6.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                MediaCard(Modifier.width(mediaWidth), onRadio = { radioOpen = true; settingsOpen = false }, onMusic = { tab = Tab.Music })
                QuickRow(Modifier.weight(1f), narrow = true)
            } else QuickRow(Modifier.padding(start = 94.dp, end = 8.dp, top = 8.dp))
            ClimateBar(Modifier.padding(start = 94.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) { CarHubState.sub = "klima"; tab = Tab.Car }
        }

        SkyViewSplash()
    }
    }
}

/** Açılışta 2 saniye görünen SkyView logosu ve yazısı, sonra yavaşça kaybolur */
@Composable
private fun SkyViewSplash() {
    var show by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(3000); show = false }
    androidx.compose.animation.AnimatedVisibility(
        visible = show,
        enter = androidx.compose.animation.EnterTransition.None,
        exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(600)),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            NatureScene()
            val shadow = androidx.compose.ui.graphics.Shadow(Color(0x99000000), androidx.compose.ui.geometry.Offset(0f, 4f), 12f)
            Column(Modifier.padding(top = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("SkyView", color = Color.White, fontSize = 64.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    style = androidx.compose.ui.text.TextStyle(shadow = shadow))
                Text("İyi yolculuklar", color = Color(0xFFFFF3E0), fontSize = 24.sp,
                    style = androidx.compose.ui.text.TextStyle(shadow = shadow))
                // SkyView logosu: kırpılmadan, oranı korunarak, beyaz çerçeveyle
                androidx.compose.foundation.Image(
                    androidx.compose.ui.res.painterResource(com.arabaos.launcher.R.mipmap.ic_skyview),
                    contentDescription = "SkyView logosu",
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier.padding(top = 18.dp).fillMaxHeight(0.62f)
                        .shadow(16.dp, androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                        .background(Color.White, androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                        .padding(8.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)),
                )
            }
        }
    }
}

/** Harita dışındaki ekranlar için beyaz/koyu yuvarlak köşeli zemin. */
@Composable
private fun Panel(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface, androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
    ) { content() }
}

/** Araç komutu gönderilemeyince haritanın üstünde 3 saniye görünen uyarı */
@Composable
private fun CarNotice(modifier: Modifier = Modifier) {
    val notice by CarBridge.notice.collectAsState()
    var visible by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(notice) {
        val n = notice ?: return@LaunchedEffect
        visible = n.second
        kotlinx.coroutines.delay(3000)
        visible = null
    }
    val text = visible ?: return
    Text(
        text,
        modifier.clip(RoundedCornerShape(14.dp))
            .background(Color(0xE6202124))
            .padding(horizontal = 22.dp, vertical = 14.dp),
        color = Color.White,
        fontSize = 18.sp,
    )
}
