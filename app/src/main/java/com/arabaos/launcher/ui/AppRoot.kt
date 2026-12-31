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
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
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
import com.arabaos.launcher.settings.DashboardMode
import com.arabaos.launcher.telemetry.DriveSplit
import com.arabaos.launcher.settings.SkyUi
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
    var controls by remember { mutableStateOf(false) }
    SkyPrefs.load()
    remember { com.arabaos.launcher.media.MediaPackages.musicBrowser = MusicBrowser.used() }
    NativeInstallDialog()
    var welcome by rememberSaveable { mutableStateOf(SkyPrefs.playIntro) }
    LaunchedEffect(Unit) { com.arabaos.launcher.apps.AppRepo.prepareIcons(context.applicationContext) }

    // Launcher'da geri tuşu haritaya döner, uygulamadan çıkmaz.
    val setMode: (DashboardMode) -> Unit = { m -> SkyUi.saveMode(m); tab = Tab.Map; settingsOpen = false; radioOpen = false }
    // Medya sekmesi Multimedya modunu, Harita sekmesi (Multimedya'daysa) Sürüş modunu açar
    val openTab: (Tab) -> Unit = { t ->
        SkyUi.mapFull = false
        when (t) {
            Tab.Music -> setMode(DashboardMode.MULTIMEDIA)
            Tab.Map -> { if (SkyUi.mode == DashboardMode.MULTIMEDIA || SkyPrefs.simpleDrive && SkyUi.mode == DashboardMode.NAVIGATION) SkyUi.saveMode(DashboardMode.DRIVING); tab = Tab.Map }
            else -> tab = t
        }
    }
    BackHandler(enabled = true) { if (SkyUi.climatePane) SkyUi.climatePane = false else if (SkyUi.seatPane) SkyUi.seatPane = false else if (controls) controls = false else if (SkyUi.mapFull) SkyUi.mapFull = false else if (settingsOpen || radioOpen) { settingsOpen = false; radioOpen = false } else if (tab == Tab.Map && SkyUi.mode == DashboardMode.MULTIMEDIA) setMode(DashboardMode.DRIVING) else tab = Tab.Map }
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
            VoiceCommands.handle(context, heard) { openTab(it) }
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
            VoiceController.startWake(context, SkyPrefs.wakeName()) { heard -> VoiceCommands.handle(context, heard) { openTab(it) } }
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
    val locked = rememberDriveLock()
    androidx.compose.runtime.CompositionLocalProvider(LocalDriveLock provides locked) { BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        val showDashboard = maxWidth >= 900.dp
        val maxWidth0 = maxWidth
        val maxHeight0 = maxHeight
        // Medya paneli gerçek dp ile çizilir; ayrılan yer de gerçek ekran genişliğinin en çok %46'sı ve 640 dp
        val realWidth = maxWidth.value * androidx.compose.ui.platform.LocalDensity.current.density / context.resources.displayMetrics.density
        val mediaWidth = (realWidth * 0.46f).coerceIn(300f, com.arabaos.launcher.telemetry.DashboardLayout.MEDIA_MAX_WIDTH_DP.toFloat()).dp
        val mode = SkyUi.mode
        // Navigasyon modunda tam ekran harita: yalnızca harita ve üstündeki düğmeler
        val simple = DriveSplit.enabled(SkyPrefs.simpleDrive, maxWidth.value, maxHeight.value)
        val full = !simple && mode == DashboardMode.NAVIGATION && SkyUi.mapFull && tab == Tab.Map && !settingsOpen && !radioOpen
        val smallDash = (maxWidth * 0.235f).coerceIn(292.dp, 440.dp)
        // Sürüş modu: araç bilgisi %42 (Ayarlar'dan %33'e kadar daralır), kalan harita ve menü
        val dashWidth = if (tab == Tab.Map) ((maxWidth * SkyPrefs.panelWidth - 12.dp) * 0.85f).coerceAtLeast(250.dp) else smallDash
        val side = settingsOpen || radioOpen
        val overview = simple && !side && tab == Tab.Map && mode == DashboardMode.DRIVING &&
            !SkyUi.climatePane && !SkyUi.seatPane
        LaunchedEffect(overview) { if (!overview) controls = false }
        val parked = overview && rememberParked()
        val drivingWidth = DriveSplit.panel(maxWidth.value, SkyPrefs.panelWidth, false).dp
        val leftWidth = if (!simple) dashWidth else if (overview && !parked) drivingWidth else DriveSplit.panel(maxWidth.value, SkyPrefs.panelWidth, true).dp
        val left = Modifier.width(leftWidth).fillMaxHeight()
        val panelShown = showDashboard && !side && !(tab == Tab.Map && mode == DashboardMode.MULTIMEDIA)
        val openRadio = { radioOpen = true; settingsOpen = false; SkyUi.mapFull = false }
        val openMedia = { setMode(DashboardMode.MULTIMEDIA) }

        Column(Modifier.fillMaxSize()) {
            // Sürüşte SkyView ayarları kilitli olduğu için aracın kendi Wi-Fi ekranı açılır
            val connect = {
                if (!locked) { SettingsNav.request = "bag"; settingsOpen = true; radioOpen = false }
                else runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_WIFI_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            if (simple) SimpleTopBar(compact = maxHeight0 < 560.dp, wide = maxWidth0 >= 1000.dp, onConnect = { connect() }) { openMapHome(openTab) }
            else if (!full) TopBar(tab = tab, onTab = openTab, showGear = !panelShown && !(tab == Tab.Map && mode == DashboardMode.NAVIGATION && !side), onMode = setMode,
                onConnect = { connect() })

            Row(
                Modifier.weight(1f).padding(start = if (full) 0.dp else 8.dp, end = if (full) 0.dp else 8.dp, bottom = if (simple) 8.dp else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Araç paneli solda, harita ortada, menü çubuğu sağda
                when {
                    simple && SkyUi.climatePane -> ClimatePane(left) { SkyUi.climatePane = false }
                    simple && SkyUi.seatPane -> SeatPane(left) { SkyUi.seatPane = false }
                    settingsOpen -> SettingsPanel(onClose = { settingsOpen = false }, onOpenCar = { sub -> CarHubState.sub = sub; tab = Tab.Car; settingsOpen = false },
                        onMode = { m -> SkyUi.saveMode(m); tab = Tab.Map }, modifier = if (simple) left else Modifier.width(dashWidth.coerceAtLeast(640.dp).coerceAtMost(maxWidth0 - 110.dp)).fillMaxHeight())
                    radioOpen -> RadioPanel(onClose = { radioOpen = false }, modifier = if (simple) left else Modifier.width(dashWidth.coerceIn(380.dp, 520.dp)).fillMaxHeight())
                    simple && tab == Tab.Car -> Box(left) { Panel { if (CarHubState.sub == "klima") ClimatePanel() else CarHub() } }
                    simple && tab == Tab.Apps -> Box(left) { Panel { SimpleApps(onRadio = openRadio, onMusic = { openTab(Tab.Music); openMusicPane(context) },
                        onWideMap = { openTab(Tab.Map); SkyUi.saveMode(DashboardMode.NAVIGATION) }) } }
                    simple && tab == Tab.Radio -> Box(left) { RadioScreen(onBack = { tab = Tab.Map }) }
                    simple && mode == DashboardMode.MULTIMEDIA -> MultimediaScreen(left) { setMode(DashboardMode.DRIVING) }
                    full -> Unit
                    tab == Tab.Map && mode == DashboardMode.NAVIGATION -> NavVehicleColumn(Modifier.width(230.dp).fillMaxHeight()) { setMode(DashboardMode.DRIVING) }
                    tab == Tab.Map && mode == DashboardMode.MULTIMEDIA -> Unit
                    simple -> DriveOverview(
                        left, parked,
                        climate = { CarHubState.sub = "klima"; openTab(Tab.Car) },
                        battery = { CarHubState.sub = "rapor"; openTab(Tab.Car) },
                        media = openMedia, tools = { controls = !controls }, maintenance = { CarHubState.sub = "bakim"; openTab(Tab.Car) })
                    showDashboard -> DashboardPanel(Modifier.width(dashWidth).fillMaxHeight())
                }
                Box(Modifier.weight(1f).fillMaxHeight().clip(androidx.compose.foundation.shape.RoundedCornerShape(if (full) 0.dp else 20.dp))) {
                    // One stable map slot. Opening a left panel never disposes the navigation surface.
                    when (if (simple) Tab.Map else tab) {
                        Tab.Map -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { Box(Modifier.weight(0.55f).fillMaxHeight()) {
                            // Karşılama videosu oynarken harita başlatılmaz
                            // Sürüşte kurulu Yandex kendiliğinden açılır; SkyView haritası o zaman hiç başlatılmaz
                            // Kurulumdan dönünce de yeniden bakılır: Yandex sonradan kurulduysa SkyView'u yeniden başlatmak gerekmez
                            var visit by remember { androidx.compose.runtime.mutableIntStateOf(0) }
                            androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { visit++; onPauseOrDispose { } }
                            val auto = androidx.compose.runtime.remember(SkyPrefs.navProvider, SkyPrefs.yandexDrive, SkyUi.navClosed, visit) {
                                if (SkyPrefs.yandexDrive && !SkyUi.navClosed && com.arabaos.launcher.embed.Embed.usable(context)) com.arabaos.launcher.apps.SplitLauncher.preferredNav(context, SkyPrefs.navProvider) else null
                            }
                            val embedded = SkyUi.embeddedNav ?: auto
                            if (!welcome) androidx.compose.runtime.SideEffect { if (SkyUi.embeddedNav == null && auto != null && !SkyUi.navClosed) SkyUi.embeddedNav = auto }
                            if (!welcome) { if (embedded != null) androidx.compose.runtime.key(embedded) { EmbedPane(com.arabaos.launcher.embed.Embed.NAV, embedded, Modifier.fillMaxSize()) { SkyUi.navClosed = true; SkyUi.embeddedNav = null } }
                            else if (SkyPrefs.mapEngine == "yandex" && SkyPrefs.yandexKey.isNotBlank()) YandexMapFailure.current().let { why -> if (why == null) YandexMapScreen() else { MapScreen(showSpeed = (!showDashboard && !simple) || full); YandexFailureCard(why, Modifier.align(Alignment.TopStart).padding(start = 84.dp, top = 12.dp)) } }
                            else MapScreen(showSpeed = (!showDashboard && !simple) || full) }
                            if (!simple && mode == DashboardMode.NAVIGATION) {
                                Row(Modifier.align(Alignment.TopEnd).padding(top = if (full) 100.dp else if (embedded != null) 64.dp else 12.dp, end = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SquareButton(if (full) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen, if (full) "Tam ekrandan çık" else "Haritayı tam ekran yap") { SkyUi.mapFull = !SkyUi.mapFull; if (SkyUi.mapFull) { settingsOpen = false; radioOpen = false } }
                                    if (full) SquareButton(Icons.Filled.DirectionsCar, "Sürüş moduna dön") { setMode(DashboardMode.DRIVING) }
                                }
                                FloatingMediaPanel(onRadio = openRadio, onOpen = openMedia)
                            }
                        }
                            if (!simple && mode == DashboardMode.MULTIMEDIA) MultimediaScreen(Modifier.weight(1f).fillMaxHeight()) { setMode(DashboardMode.DRIVING) }
                        }
                        Tab.Radio -> RadioScreen(onBack = { tab = Tab.Map })
                        Tab.Music -> Unit // Multimedya moduna yönlenir (openTab)
                        Tab.Apps -> Panel { AppsScreen() }
                        Tab.Car -> Panel { CarHub() }
                    }
                    if (!simple && SkyUi.seatPane) SeatPane(Modifier.fillMaxSize()) { SkyUi.seatPane = false }
                    if (!simple && SkyUi.climatePane) ClimatePane(Modifier.fillMaxSize()) { SkyUi.climatePane = false }
                    VoiceOverlay(Modifier.align(Alignment.TopCenter).padding(16.dp))
                    CarNotice(Modifier.align(Alignment.BottomCenter).padding(16.dp))
                    com.arabaos.launcher.phone.CallOverlay(Modifier.align(Alignment.Center))
                    UpdateBanner(Modifier.align(Alignment.TopEnd).padding(16.dp), visible = tab != Tab.Car && !settingsOpen) // Araç ve Ayarlar kendi durumunu gösterir
                    PhoneRouteDialog(onShowMap = { openTab(Tab.Map) })
                }
                if (!full && !simple) NavRail(tab, { t ->
                    if (t == Tab.Radio) { radioOpen = !radioOpen; settingsOpen = false }
                    else { radioOpen = false; settingsOpen = false; openTab(t) }
                }, listening, onMic,
                    radioOpen = radioOpen, settingsOpen = settingsOpen, onSettings = { settingsOpen = !settingsOpen; radioOpen = false })
            }

            if (overview && controls) {
                QuickRow(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp), narrow = true)
            }
            if (simple) {
                val selected = when {
                    settingsOpen -> DockItem.SETTINGS
                    radioOpen || tab == Tab.Apps || tab == Tab.Radio -> DockItem.APPS
                    SkyUi.climatePane || tab == Tab.Car && CarHubState.sub == "klima" && !SkyUi.seatPane -> DockItem.CLIMATE
                    SkyUi.seatPane || tab == Tab.Car -> DockItem.CAR
                    mode == DashboardMode.MULTIMEDIA -> DockItem.MUSIC
                    SkyUi.embeddedNav != null -> DockItem.YANDEX
                    else -> DockItem.DRIVE
                }
                SkyDock(selected, drivingWidth, listening, onMic, Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) { item ->
                    val wasSettings = settingsOpen
                    SkyUi.seatPane = false; SkyUi.climatePane = false; radioOpen = false; settingsOpen = false
                    when (item) {
                        DockItem.DRIVE -> openMapHome(openTab)
                        DockItem.YANDEX -> openYandex(context, true, openTab)
                        DockItem.MUSIC -> openTab(Tab.Music)
                        DockItem.CLIMATE -> { CarHubState.sub = "klima"; openTab(Tab.Car) }
                        DockItem.CAR -> { if (CarHubState.sub == "klima") CarHubState.sub = "tele"; openTab(Tab.Car) }
                        DockItem.APPS -> openTab(Tab.Apps)
                        DockItem.SETTINGS -> settingsOpen = !wasSettings
                    }
                }
            }
            if (!full && !simple) {
                // Sürüş: solda medya paneli (en çok 640 dp), yanında kısayollar. Navigasyonda medya haritanın üstünde yüzer, kısayollar gizlenir.
                if (tab == Tab.Map && mode == DashboardMode.DRIVING) Row(Modifier.padding(start = 8.dp, end = 94.dp, top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    MediaPanel(Modifier.width(mediaWidth), onRadio = openRadio, onOpen = openMedia)
                    QuickRow(Modifier.weight(1f), narrow = true)
                } else if (tab != Tab.Map) QuickRow(Modifier.padding(start = 8.dp, end = 94.dp, top = 8.dp))
                ClimateBar(Modifier.padding(start = 8.dp, end = 94.dp, top = 8.dp, bottom = 8.dp)) { CarHubState.sub = "klima"; tab = Tab.Car }
            }
        }

        ModeOverlay()
        if (welcome) SkyViewSplash { welcome = false }
    } }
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
        kotlinx.coroutines.delay((n.second.length * 60L).coerceIn(3000L, 8000L)) // uzun yazı okunacak kadar kalır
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
