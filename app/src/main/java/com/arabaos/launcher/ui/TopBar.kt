package com.arabaos.launcher.ui

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle

import androidx.compose.foundation.layout.statusBars
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.material.icons.filled.Layers
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.apps.AppEntry
import com.arabaos.launcher.apps.AppRepo
import com.arabaos.launcher.car.CarBridge
import com.arabaos.launcher.car.CarCommand
import com.arabaos.launcher.data.Prefs
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TR = Locale("tr", "TR")
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", TR)
private val dateFmt = DateTimeFormatter.ofPattern("d MMMM EEEE", TR)

/** Araç saati 2022'ye dönse de doğru saat (GPS) */
private fun safeNow(): LocalDateTime = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(com.arabaos.launcher.net.SafeTime.displayNow()), java.time.ZoneId.systemDefault())

@Composable
fun rememberNow(): LocalDateTime {
    var now by remember { mutableStateOf(safeNow()) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = safeNow()
            if (current.withSecond(0).withNano(0) != now.withSecond(0).withNano(0)) now = current
            delay(minOf(10000L, (60L - current.second) * 1000L))
        }
    }
    return now
}

private fun Context.open(action: String) {
    runCatching { startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { Toast.makeText(this, "Bu ayar ekranı araçta yok", Toast.LENGTH_SHORT).show() }
}

@Composable
fun TopBar(tab: Tab, onTab: (Tab) -> Unit, showGear: Boolean = true, onMode: (com.arabaos.launcher.settings.DashboardMode) -> Unit = {}, onConnect: () -> Unit = {}) {
    val context = LocalContext.current
    val now = rememberNow()
    var pickerFor by remember { mutableStateOf<String?>(null) }
    val weather by com.arabaos.launcher.info.WeatherRepo.state.collectAsStateWithLifecycle()
    val veh by com.arabaos.launcher.car.VehicleRepo.state.collectAsStateWithLifecycle()
    Row(
        Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Logo
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.clickable { onTab(Tab.Map) }) {
            // Program adı sabit: SkyView. Kullanıcı adı yanında küçük
            Text("Sky", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
            Text("View", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = SkyCyan, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
            if (SkyPrefs.brandName.isNotBlank()) Text(" " + SkyPrefs.brandName, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 4.dp))
            Text(" v" + com.arabaos.launcher.BuildConfig.VERSION_NAME.removePrefix("0.9.").removeSuffix("-a9"), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
        }
        BarDivider()
        // Saat: aracın kendi durum çubuğu görünüyorsa (o da saat gösterir) ikinci kez gösterilmez; Ayarlar'dan değişir.
        // Araç saati yanlışsa (ör. 2022) SkyView'un GPS'e göre düzelttiği saat yine gösterilir.
        val sysBar = androidx.compose.foundation.layout.WindowInsets.statusBars.getTop(androidx.compose.ui.platform.LocalDensity.current) > 0
        val showClock = when (SkyPrefs.clock) { "on" -> true; "off" -> false; else -> !sysBar || com.arabaos.launcher.net.SafeTime.systemWrong() }
        Column {
            if (showClock) Text(now.format(timeFmt), fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold)
            Text(now.format(dateFmt), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        BarDivider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(weatherIconFor(weather.code), null, tint = Color(0xFFFFC107), modifier = Modifier.size(34.dp))
            Column(Modifier.padding(start = 8.dp)) {
                Text(weather.tempC?.let { "$it°C" } ?: "--°C", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Text(weather.place ?: "Konum bekleniyor", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.widthIn(max = 130.dp))
            }
        }
        Spacer(Modifier.weight(1f))
        ModeSwitch(onMode)
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            // Küçük simge düğmeleri (yazısız): uzun basınca Android Auto / Mirror uygulaması seçilir
            IconBtn(Icons.Filled.Call, "Telefon") {
                context.packageManager.getLaunchIntentForPackage("com.skyworth.car.skycommunication")
                    ?.let { runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } } ?: context.open(Intent.ACTION_DIAL)
            }
            SlotIconBtn(Icons.Filled.Navigation, "Android Auto", "slot_aa") { pickerFor = "slot_aa" }
            SlotIconBtn(Icons.AutoMirrored.Filled.ScreenShare, "Mirror", "slot_mirror") { pickerFor = "slot_mirror" }
            IconBtn(Icons.Filled.Layers, "Yüzen çubuk", selected = Prefs.getBool("float_on", false)) {
                com.arabaos.launcher.overlay.FloatingBarService.toggle(context)
            }
            IconBtn(Icons.Filled.Bluetooth, "Bluetooth") { openBluetooth(context) }
            IconBtn(Icons.Filled.Wifi, "Wi-Fi") { onConnect() }
            IconBtn(Icons.Filled.GpsFixed, "GPS") { context.open(Settings.ACTION_LOCATION_SOURCE_SETTINGS) }
            IconBtn(if (ThemeState.night) Icons.Filled.DarkMode else Icons.Filled.LightMode, if (ThemeState.night) "Gece" else "Gündüz") {
                if (SkyPrefs.autoNight) Toast.makeText(context, "Otomatik gece/gündüz kapatıldı; Ayarlar > Görünüm'den açılır", Toast.LENGTH_LONG).show()
                ThemeState.toggle()
            }
        }
        // Vites normalde sol panelde büyük gösterilir; panel kapalıyken burada, durum yazılarının yerinde
        if (showGear) GearPill(com.arabaos.launcher.telemetry.DashboardLayout.displayGear(veh.gear,
            com.arabaos.launcher.car.VehicleRepo.statusOf(veh, "gear", vehicleStatus(veh)),
            maxOf(com.arabaos.launcher.drive.SpeedRepo.state.collectAsStateWithLifecycle().value.kmh ?: 0, veh.speedKmh ?: 0)))
        else StatusStrip(veh)
    }

    pickerFor?.let { key ->
        AppPickerDialog(
            onPick = { app ->
                Prefs.putString(key, app.packageName)
                pickerFor = null
                AppRepo.launch(context, app.packageName, app.component)
            },
            onDismiss = { pickerFor = null },
        )
    }
}

/** Sade görünümün üst çubuğu: SkyView ve kullanıcı adı, saat, sıcaklık ve konum; geniş ekranda kısayollar ve bağlantı durumu */
@Composable
internal fun SimpleTopBar(compact: Boolean, wide: Boolean, onConnect: () -> Unit, onHome: () -> Unit) {
    val context = LocalContext.current
    val now = rememberNow()
    val weather by com.arabaos.launcher.info.WeatherRepo.state.collectAsStateWithLifecycle()
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().height(if (compact) 44.dp else 60.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 16.dp)) {
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "Sürüş ekranı", onClick = onHome)) {
            val size = if (compact) 22.sp else 28.sp; val italic = androidx.compose.ui.text.font.FontStyle.Italic
            Text("Sky", fontSize = size, fontWeight = FontWeight.ExtraBold, fontStyle = italic, maxLines = 1)
            Text("View", fontSize = size, fontWeight = FontWeight.ExtraBold, color = SkyCyan, fontStyle = italic, maxLines = 1)
            if (SkyPrefs.brandName.isNotBlank()) Text(" " + SkyPrefs.brandName, fontSize = if (compact) 15.sp else 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(bottom = 2.dp))
            Text(" v" + com.arabaos.launcher.BuildConfig.VERSION_NAME.removePrefix("0.9.").removeSuffix("-a9"), fontSize = 13.sp, color = soft, maxLines = 1, modifier = Modifier.padding(bottom = 3.dp))
        }
        BarDivider()
        if (SkyPrefs.clock != "off") Text(now.format(timeFmt), fontSize = if (compact) 22.sp else 28.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(now.format(dateFmt), fontSize = if (compact) 13.sp else 15.sp, color = soft, maxLines = 1)
        BarDivider()
        val icy = weather.tempC?.let { com.arabaos.launcher.telemetry.Arrival.icy(it) } == true
        Icon(if (icy) Icons.Filled.AcUnit else weatherIconFor(weather.code), null, tint = if (icy) SkyWarn else Color(0xFFFFC107), modifier = Modifier.size(if (compact) 24.dp else 32.dp))
        Text(weather.tempC?.let { "$it°C" } ?: "--°C", fontSize = if (compact) 19.sp else 24.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text((weather.place ?: "Konum bekleniyor") + if (icy) " · buz olabilir" else "", fontSize = if (compact) 14.sp else 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (icy) SkyWarn else soft, modifier = Modifier.weight(1f))
        if (wide) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconBtn(Icons.Filled.Bluetooth, "Bluetooth") { openBluetooth(context) }
                IconBtn(Icons.Filled.Wifi, "Wi-Fi") { onConnect() }
                IconBtn(if (ThemeState.night) Icons.Filled.DarkMode else Icons.Filled.LightMode, if (ThemeState.night) "Gece" else "Gündüz") { ThemeState.toggle() }
            }
            val veh by com.arabaos.launcher.car.VehicleRepo.state.collectAsStateWithLifecycle()
            StatusStrip(veh)
        }
    }
}

/**
 * Üst durum paneli: Wi-Fi, internet, Bluetooth, araç veri kaynağı, T-Box. Yalnızca okunan durum yazılır.
 * İnternetin çalışması T-Box bağlantısının kanıtı değildir; doğrulanamadığı için "DOĞRULANMADI" yazar.
 */
@Composable
private fun StatusStrip(veh: com.arabaos.launcher.car.VehicleRepo.Vehicle) {
    val context = LocalContext.current
    var net by remember { mutableStateOf<com.arabaos.launcher.telemetry.NetworkState?>(null) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                net = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.arabaos.launcher.telemetry.NetworkDiagnostics.read(context)
                }
                delay(5000)
            }
        }
    }
    val st = vehicleStatus(veh)
    val warn = statusColor(com.arabaos.launcher.telemetry.DataStatus.UNVERIFIED)
    @Composable fun item(name: String, value: String, color: Color) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(color))
            Text(" $name ", fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, fontWeight = FontWeight.SemiBold)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item("Wi-Fi", if (net?.wifiActive == true) "bağlı" else "yok", if (net?.wifiActive == true) SkyGreen else Color.Gray)
            item("İnternet", if (net?.internetValidated == true) "var" else "yok", if (net?.internetValidated == true) SkyGreen else Color.Gray)
        }
        val source = if (veh.status != "ok") "" else if (veh.source == "adb") " · ADB" else " · android.car"
        item("Araç verisi", com.arabaos.launcher.telemetry.DashboardLayout.statusLabel(st) + source, statusColor(st))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item("T-Box", if (net?.tboxVerified == true) "bağlı" else "DOĞRULANMADI", if (net?.tboxVerified == true) SkyGreen else warn)
            item("BT", when (net?.bluetoothEnabled) { true -> "açık"; false -> "kapalı"; null -> "—" }, if (net?.bluetoothEnabled == true) SkyGreen else Color.Gray)
        }
    }
}

@Composable
fun SquareButton(icon: ImageVector, desc: String, selected: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .size(62.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon, contentDescription = desc, modifier = Modifier.size(34.dp),
            tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun QuickButton(icon: ImageVector, label: String, selected: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) =
    QuickButtonBase(icon, label, selected, modifier, Modifier.clickable(onClick = onClick))

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppSlotButton(icon: ImageVector, label: String, prefKey: String, modifier: Modifier = Modifier, onChoose: () -> Unit) {
    val context = LocalContext.current
    QuickButtonBase(
        icon, label, false, modifier,
        Modifier.combinedClickable(
            onClick = {
                val pkg = Prefs.getString(prefKey)
                if (pkg == null || !AppRepo.launch(context, pkg)) onChoose()
            },
            onLongClick = onChoose, // uzun basınca uygulamayı değiştir
        ),
    )
}

@Composable
private fun QuickButtonBase(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, click: Modifier) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Column(
        modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .then(click)
            .padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
        Text(label, color = fg, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun AppPickerDialog(onPick: (AppEntry) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    LaunchedEffect(Unit) { apps = AppRepo.load(context, allIcons = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bu düğme hangi uygulamayı açsın?") },
        text = {
            val list = apps
            if (list == null) {
                CircularProgressIndicator()
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(list, key = { it.component.flattenToString() }) { app ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(app) }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(app.icon, contentDescription = null, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(app.label, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("İptal") } },
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        iconContentColor = Color.Unspecified,
    )
}

/** Aracın Bluetooth müzik ekranı açıldıktan sonra müzik oturumu ona geçtiyse çalmayı başlat (AVRCP oynat komutu) */
private fun playBtSoon() {
    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
        val now = com.arabaos.launcher.media.MediaRepo.nowPlaying.value
        val p = now?.sourcePackage?.lowercase().orEmpty()
        if (now != null && !now.isPlaying && ("bt" in p || "bluetooth" in p)) com.arabaos.launcher.media.MediaRepo.play()
    }, 2_500)
}

/**
 * Telefon Bluetooth ile bağlıysa: SkyView radyosunu durdur, aracın Bluetooth Müzik ekranını aç (ses telefona geçer).
 * Bağlı değilse: aracın Bluetooth ayarlarını aç.
 */
internal fun openBluetooth(context: android.content.Context) {
    // Eşleşmiş olmak bağlı olmak değildir: yalnızca gerçek ses/telefon bağlantısı sayılır
    val connected = com.arabaos.launcher.telemetry.BluetoothInfo.read().phoneConnected == true
    val pm = context.packageManager
    fun launch(pkg: String) = pm.getLaunchIntentForPackage(pkg)?.let {
        runCatching { context.startActivity(it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    } ?: false
    // Telefon bağlıysa: radyoyu durdur, aracın Bluetooth müzik ekranını aç
    val btApps = pm.queryIntentActivities(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER), 0)
        .map { it.activityInfo.packageName }.distinct().filter { p -> val q = p.lowercase(); ("bt" in q && ("music" in q || "media" in q || "audio" in q)) || ("bluetooth" in q && "setting" !in q) }
    if (connected) {
        runCatching { com.arabaos.launcher.radio.RadioPlayer.stop() }
        for (p in listOf("com.skyworth.car.carbtmusic") + btApps) if (launch(p)) { playBtSoon(); return }
    }
    for (p in listOf("com.skyworth.car.carbtmusic") + btApps) if (launch(p)) return // telefon bağlı değil: ekran açılır, radyo çalmaya devam eder
    if (launch("com.skyworth.car.systemsettings")) return
    runCatching {
        context.startActivity(android.content.Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { android.widget.Toast.makeText(context, "Bluetooth ayarları açılamadı", android.widget.Toast.LENGTH_SHORT).show() }
}

@Composable
private fun BarDivider() { Box(Modifier.width(1.dp).height(44.dp).background(MaterialTheme.colorScheme.outline)) }

@Composable
private fun IconBtn(icon: ImageVector, desc: String, selected: Boolean = false, onClick: () -> Unit) {
    Icon(icon, desc, tint = if (selected) SkyCyan else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable(onClick = onClick).padding(10.dp))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SlotIconBtn(icon: ImageVector, desc: String, prefKey: String, onChoose: () -> Unit) {
    val context = LocalContext.current
    Icon(icon, desc, tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).combinedClickable(
            onClick = { val pkg = Prefs.getString(prefKey); if (pkg == null || !AppRepo.launch(context, pkg)) onChoose() },
            onLongClick = onChoose,
        ).padding(10.dp))
}

private fun weatherIconFor(code: Int?): ImageVector = when (code) {
    null -> Icons.Filled.Cloud
    0, 1 -> Icons.Filled.WbSunny
    in 51..67, in 80..82 -> Icons.Filled.Umbrella
    in 71..77, 85, 86 -> Icons.Filled.AcUnit
    in 95..99 -> Icons.Filled.Thunderstorm
    else -> Icons.Filled.Cloud
}
