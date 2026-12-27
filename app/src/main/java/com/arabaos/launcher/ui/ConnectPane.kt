package com.arabaos.launcher.ui

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.LocationManager
import android.media.AudioManager
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.apps.Ram
import com.arabaos.launcher.car.Adb
import com.arabaos.launcher.drive.SpeedRepo
import com.arabaos.launcher.net.WifiControl
import com.arabaos.launcher.telemetry.SystemStats
import com.arabaos.launcher.telemetry.WifiList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Ayarlar > Bağlantılar: aracın ayar ekranına gitmeden Wi-Fi, Bluetooth, ses ve sistem bilgisi. */
@Composable
internal fun ConnectSections() {
    WifiSection()
    BluetoothSection()
    VolumeSection()
    SystemInfoSection()
}

@Composable
private fun ConnHint(t: String) = Text(t, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun SwitchRow(label: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { change(!on) }, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 15.sp, modifier = Modifier.weight(1f)); Switch(on, change)
    }
}

/** Tarama sonuçları için Android konum izni ve açık konum ister */
private fun locationProblem(c: Context): String? {
    if (!SpeedRepo.hasPermission(c)) return "Tarama için konum izni gerekli."
    val on = runCatching { c.getSystemService(LocationManager::class.java).isLocationEnabled }.getOrDefault(true)
    return if (on) null else "Tarama için aracın konumu (GPS) açık olmalı."
}

@Composable
private fun WifiSection() {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val wifi = remember { WifiControl(c) }
    var on by remember { mutableStateOf<Boolean?>(null) }
    var rows by remember { mutableStateOf(emptyList<WifiList.Row>()) }
    var open by remember { mutableStateOf<String?>(null) }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        wifi.scan()
        while (true) {
            val (state, list) = withContext(Dispatchers.IO) { wifi.enabled() to wifi.rows() }
            on = state; rows = list
            delay(3000)
        }
    }
    fun connect(ssid: String, pass: String?) {
        busy = true; message = "$ssid ağına bağlanılıyor…"
        scope.launch {
            // Ayarlar kapansa da yarıda kalmasın: diğer kayıtlı ağlar geri açılmalı
            val ok = withContext(NonCancellable + Dispatchers.IO) { wifi.connect(ssid, pass) }
            message = if (ok) "$ssid ağına bağlandı." else "$ssid ağına bağlanılamadı. Parolayı denetleyin."
            if (ok) { open = null; password = "" }
            busy = false
        }
    }
    SetSection("Wi-Fi") {
        SwitchRow("Wi-Fi açık", on == true) { want ->
            if (!wifi.setEnabled(want)) message = "Android Wi-Fi'yi buradan değiştirmeye izin vermedi; alttaki Wi-Fi düğmesini kullanın."
            else { on = want; if (want) scope.launch { delay(1500); wifi.scan() } }
        }
        if (message.isNotEmpty()) ConnHint(message)
        if (on != true) return@SetSection
        locationProblem(c)?.let { ConnHint(it) }
        FilledTonalButton(onClick = { if (!wifi.scan()) message = "Tarama şimdi başlatılamadı; biraz sonra yeniden deneyin." }) { Text("Ağları yenile") }
        if (rows.isEmpty()) ConnHint("Ağ görünmüyor.")
        rows.forEach { r ->
            key(r.ssid) { Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().clickable { open = if (open == r.ssid) null else r.ssid; password = "" }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(r.ssid, fontSize = 15.sp, maxLines = 1, modifier = Modifier.weight(1f), color = if (r.connected) SkyCyan else MaterialTheme.colorScheme.onSurface)
                    ConnHint(listOfNotNull(
                        if (r.connected) "bağlı" else if (r.saved) "kayıtlı" else null,
                        if (r.security != null && r.security != WifiList.Security.OPEN) "şifreli" else null,
                        if (r.bars == 0) "menzilde değil" else "çekim ${r.bars}/4",
                    ).joinToString(" · "))
                }
                if (open == r.ssid) {
                    val needsPassword = !r.saved && r.security == WifiList.Security.WPA
                    val unsupported = !r.saved && r.security == WifiList.Security.OTHER
                    if (unsupported) ConnHint("Bu ağ türüne buradan bağlanılamaz; alttaki Wi-Fi düğmesini kullanın.")
                    if (needsPassword) OutlinedTextField(password, { password = it.take(64) }, singleLine = true, label = { Text("Parola") },
                        visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!r.connected && !unsupported && r.bars > 0) FilledTonalButton(enabled = !busy && (!needsPassword || WifiList.validPassword(password)),
                            onClick = { connect(r.ssid, password.takeIf { needsPassword }) }) { Text("Bağlan") }
                        if (r.saved) TextButton(enabled = !busy, onClick = {
                            message = if (wifi.forget(r.ssid)) "${r.ssid} unutuldu." else "Bu ağı SkyView eklemediği için Android silmeye izin vermiyor; alttaki Wi-Fi düğmesinden unutun."
                            open = null
                        }) { Text("Unut") }
                    }
                }
            } }
        }
    }
}

private data class Found(val address: String, val name: String, val device: BluetoothDevice)

@SuppressLint("MissingPermission")
@Composable
private fun BluetoothSection() {
    val c = LocalContext.current
    val adapter = remember { runCatching { BluetoothAdapter.getDefaultAdapter() }.getOrNull() }
    var on by remember { mutableStateOf<Boolean?>(null) }
    var paired by remember { mutableStateOf(emptyList<Found>()) }
    val found = remember { mutableStateListOf<Found>() }
    var searching by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var forget by remember { mutableStateOf<Found?>(null) }
    fun item(d: BluetoothDevice) = Found(d.address, runCatching { d.name }.getOrNull() ?: "Adsız cihaz", d)
    fun refresh() {
        on = runCatching { adapter?.isEnabled }.getOrNull()
        paired = runCatching { adapter?.bondedDevices?.map(::item)?.sortedBy { it.name } }.getOrNull().orEmpty()
        searching = runCatching { adapter?.isDiscovering }.getOrNull() == true
    }
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == BluetoothDevice.ACTION_FOUND) {
                    @Suppress("DEPRECATION") val d = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return
                    val f = item(d)
                    if (f.name != "Adsız cihaz" && found.none { it.address == f.address }) found.add(f)
                } else refresh()
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND); addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED); addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        }
        runCatching { c.registerReceiver(receiver, filter) }
        onDispose {
            runCatching { c.unregisterReceiver(receiver) }
            runCatching { adapter?.cancelDiscovery() }
        }
    }
    LaunchedEffect(Unit) { while (true) { refresh(); delay(3000) } }
    SetSection("Bluetooth") {
        if (adapter == null) { ConnHint("Android bu araçta Bluetooth donanımı göstermiyor."); return@SetSection }
        SwitchRow("Bluetooth açık", on == true) { want ->
            val ok = runCatching { @Suppress("DEPRECATION") if (want) adapter.enable() else adapter.disable() }.getOrDefault(false)
            if (ok) on = want else message = "Android Bluetooth'u buradan değiştirmeye izin vermedi; alttaki Bluetooth düğmesini kullanın."
        }
        if (message.isNotEmpty()) ConnHint(message)
        if (on != true) return@SetSection
        Text("Eşleşmiş cihazlar", fontSize = 14.sp)
        if (paired.isEmpty()) ConnHint("Eşleşmiş cihaz görünmüyor. Telefonunuz aracın ayrı telefon modülüne bağlıysa burada çıkmayabilir.")
        paired.forEach { d ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(d.name, fontSize = 15.sp, maxLines = 1, modifier = Modifier.weight(1f))
                TextButton(onClick = { forget = d }) { Text("Unut") }
            }
        }
        locationProblem(c)?.let { ConnHint(it) }
        FilledTonalButton(enabled = !searching, onClick = {
            found.clear(); message = ""
            if (runCatching { adapter.startDiscovery() }.getOrDefault(false)) searching = true
            else message = "Cihaz araması başlatılamadı."
        }) { Text(if (searching) "Aranıyor…" else "Yeni cihaz ara") }
        found.filter { f -> paired.none { it.address == f.address } }.forEach { d ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(d.name, fontSize = 15.sp, maxLines = 1, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    runCatching { adapter.cancelDiscovery() }
                    message = if (runCatching { d.device.createBond() }.getOrDefault(false)) "${d.name} ile eşleştiriliyor; iki ekrandaki onayı verin."
                    else "${d.name} ile eşleştirme başlatılamadı."
                }) { Text("Eşleştir") }
            }
        }
    }
    forget?.let { d ->
        AlertDialog(
            onDismissRequest = { forget = null },
            title = { Text("${d.name} unutulsun mu?") },
            text = { Text("Yeniden kullanmak için tekrar eşleştirmeniz gerekir.") },
            confirmButton = { TextButton(onClick = {
                // removeBond Android'in herkese açık listesinde yok; aynı Bluetooth izniyle çalışır
                val ok = runCatching { d.device.javaClass.getMethod("removeBond").invoke(d.device) as Boolean }.getOrDefault(false)
                message = if (ok) "${d.name} unutuldu." else "Unutulamadı; alttaki Bluetooth düğmesinden silin."
                forget = null
            }) { Text("Unut") } },
            dismissButton = { TextButton(onClick = { forget = null }) { Text("Vazgeç") } })
    }
}

private val STREAMS = listOf(
    AudioManager.STREAM_MUSIC to "Müzik ve medya",
    AudioManager.STREAM_VOICE_CALL to "Görüşme",
    AudioManager.STREAM_RING to "Zil",
    AudioManager.STREAM_NOTIFICATION to "Bildirim",
    AudioManager.STREAM_ALARM to "Alarm",
)

@Composable
private fun VolumeSection() {
    val c = LocalContext.current
    val audio = remember { c.getSystemService(AudioManager::class.java) }
    var levels by remember { mutableStateOf(emptyMap<Int, Int>()) }
    var message by remember { mutableStateOf("") }
    fun read() { levels = STREAMS.mapNotNull { (s, _) -> runCatching { s to audio.getStreamVolume(s) }.getOrNull() }.toMap() }
    LaunchedEffect(Unit) { while (true) { read(); delay(1000) } }
    SetSection("Ses seviyeleri") {
        if (audio.isVolumeFixed) ConnHint("Bu araçta ses seviyesi sabit; aracın kendi ses düğmesini kullanın.")
        STREAMS.forEach { (stream, name) ->
            val level = levels[stream] ?: return@forEach
            val max = runCatching { audio.getStreamMaxVolume(stream) }.getOrDefault(0)
            if (max <= 0) return@forEach
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(name, fontSize = 14.sp, modifier = Modifier.width(130.dp))
                Slider(value = level.toFloat(), valueRange = 0f..max.toFloat(), enabled = !audio.isVolumeFixed, modifier = Modifier.weight(1f), onValueChange = { v ->
                    val want = Math.round(v)
                    if (want != levels[stream]) {
                        runCatching { audio.setStreamVolume(stream, want, 0) }.onFailure { message = "Android bu sesi değiştirmeye izin vermedi (Rahatsız Etmeyin açık olabilir)." }
                        read()
                    }
                })
                Text("$level/$max", fontSize = 13.sp, modifier = Modifier.width(48.dp).padding(start = 6.dp))
            }
        }
        if (message.isNotEmpty()) ConnHint(message)
        ConnHint("Kaydırıcı oynuyor ama ses değişmiyorsa araç o sesi kendi yönetiyordur.")
    }
}

@Composable
private fun SystemInfoSection() {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var memory by remember { mutableStateOf(Ram.info(c)) }
    var cpu by remember { mutableStateOf<SystemStats.Cpu?>(null) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { delay(5000); memory = Ram.info(c) } }
    val disk = remember { runCatching { StatFs(Environment.getDataDirectory().path).let { it.availableBytes to it.totalBytes } }.getOrNull() }
    SetSection("Sistem bilgisi") {
        InfoLine("Bellek (boş / toplam)", "${memory.freeMb} / ${memory.totalMb} MB")
        InfoLine("Depolama (boş / toplam)", disk?.let { (free, total) -> "%.1f / %.1f GB".format(free / 1e9, total / 1e9) } ?: "okunamadı")
        InfoLine("İşlemci çekirdeği", Runtime.getRuntime().availableProcessors().toString())
        val minutes = SystemClock.elapsedRealtime() / 60_000
        InfoLine("Açık kalma süresi", "${minutes / 60} sa ${minutes % 60} dk")
        InfoLine("Cihaz", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
        cpu?.let { u ->
            InfoLine("İşlemci yükü", u.loadPercent?.let { "%$it" } ?: "okunamadı")
            InfoLine(if (u.cpuSensor || u.tempC == null) "İşlemci sıcaklığı" else "En sıcak sensör", u.tempC?.let { "$it °C" } ?: "okunamadı")
        }
        FilledTonalButton(enabled = !busy, onClick = {
            busy = true; message = "Okunuyor…"
            scope.launch {
                val r = withContext(Dispatchers.IO) { Adb.shell(c, SystemStats.CMD) }
                message = when (r) {
                    is Adb.R.Out -> { cpu = SystemStats.parse(r.text); "" }
                    Adb.R.Approval -> "Araç ekranındaki ADB onayını verip yeniden deneyin."
                    Adb.R.Slow -> Adb.SLOW
                    Adb.R.Unreachable -> "ADB kapalı olduğu için okunamadı."
                }
                busy = false
            }
        }) { Text("İşlemci yükü ve sıcaklığını oku") }
        if (message.isNotEmpty()) ConnHint(message)
    }
}
