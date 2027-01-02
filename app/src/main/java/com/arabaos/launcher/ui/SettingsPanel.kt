package com.arabaos.launcher.ui

import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.car.VehicleRepo
import com.arabaos.launcher.data.CrashLog
import com.arabaos.launcher.data.Favorites
import com.arabaos.launcher.drive.SpeedRepo
import com.arabaos.launcher.settings.DashboardMode
import com.arabaos.launcher.settings.MediaSource
import com.arabaos.launcher.settings.PanelSize
import com.arabaos.launcher.settings.SettingsBackup
import com.arabaos.launcher.settings.SkyPreferences
import com.arabaos.launcher.settings.SkyTheme
import com.arabaos.launcher.settings.SkyUi
import com.arabaos.launcher.settings.ThemeManager
import com.arabaos.launcher.telemetry.BluetoothInfo
import com.arabaos.launcher.telemetry.DashboardLayout
import com.arabaos.launcher.telemetry.NetworkDiagnostics
import com.arabaos.launcher.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val CATEGORIES = listOf("genel" to "Genel", "gorunum" to "Görünüm", "nav" to "Navigasyon", "medya" to "Multimedya", "arac" to "Araç bilgileri", "bag" to "Bağlantılar", "sistem" to "Sistem")

@Composable
private fun Note(t: String) = Text(t, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Toggle(label: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { change(!on) }, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 15.sp, modifier = Modifier.weight(1f)); Switch(on, change)
    }
}

@Composable
private fun Choices(content: @Composable () -> Unit) = Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { content() }

@Composable
private fun Speed() {
    val c = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    SetSection("Tableti hızlandır") {
        var info by remember { mutableStateOf(com.arabaos.launcher.apps.Ram.info(c)) }
        var auto by remember { mutableStateOf(com.arabaos.launcher.apps.Ram.auto) }
        Note("Boş bellek: ${info.freeMb} MB / ${info.totalMb} MB")
        FilledTonalButton(onClick = {
            scope.launch {
                val mb = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.arabaos.launcher.apps.Ram.clean(c) }
                info = com.arabaos.launcher.apps.Ram.info(c)
                Toast.makeText(c, "$mb MB açıldı", Toast.LENGTH_SHORT).show()
            }
        }) { Text("Belleği temizle") }
        Toggle("Bellek azsa harita ve müzik açılırken arka planı temizle", auto) { auto = it; com.arabaos.launcher.apps.Ram.auto = it }
        Toggle("Akıcı görüntü: içerideki Yandex ve müzik daha düşük çözünürlükte çizilsin", SkyPrefs.smooth) { SkyPrefs.saveSmooth(it) }
    }
    SetSection("ADB") {
        var busy by remember { mutableStateOf(false) }
        var ask by remember { mutableStateOf(false) }
        var result by remember { mutableStateOf("") }
        var mine by remember { mutableStateOf(com.arabaos.launcher.data.Prefs.getString("adb_keep") == "1") }
        fun apply(keep: Boolean) {
            busy = true; result = "Çalışıyor…"
            scope.launch {
                val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.arabaos.launcher.car.AdbKeep.set(keep) { (com.arabaos.launcher.car.Adb.shell(c, it) as? com.arabaos.launcher.car.Adb.R.Out)?.text }
                }
                // "Geri al" yalnızca ayarı SkyView değiştirdiyse gösterilir
                if (r.changed) { mine = keep; com.arabaos.launcher.data.Prefs.putString("adb_keep", if (keep) "1" else "0") }
                result = r.message; busy = false
            }
        }
        Note("Aracı her açışınızda ADB'yi elle açmak zorunda kalmamak için. ADB'yi bir kez açıp düğmeye basın.")
        FilledTonalButton(onClick = { ask = true }, enabled = !busy) { Text("ADB'yi kalıcı yap") }
        if (mine) TextButton(onClick = { apply(false) }, enabled = !busy) { Text("Geri al") }
        if (result.isNotEmpty()) Note(result)
        if (ask) androidx.compose.material3.AlertDialog(
            onDismissRequest = { ask = false },
            title = { Text("ADB sürekli açık kalsın mı?") },
            text = { Text("Bu, aracın güvenlik ayarını değiştirir: aynı Wi‑Fi'deki biri araca bağlanmayı deneyebilir. Geri alabilirsiniz.") },
            confirmButton = { TextButton(onClick = { ask = false; apply(true) }) { Text("Evet, kalıcı yap") } },
            dismissButton = { TextButton(onClick = { ask = false }) { Text("Vazgeç") } })
    }
}

private fun open(ctx: Context, action: String) {
    runCatching { ctx.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { Toast.makeText(ctx, "Bu ayar ekranı araçta yok", Toast.LENGTH_SHORT).show() }
}

/** Üst çubuktan belirli bir kategoriyle açmak için tek kullanımlık istek */
internal object SettingsNav { var request by mutableStateOf<String?>(null) }

/** Kategorili ayarlar. Araç hareket ederken içerik kapanır. */
@Composable
fun SettingsPanel(onClose: () -> Unit, onOpenCar: (String) -> Unit, onMode: (DashboardMode) -> Unit, modifier: Modifier = Modifier) {
    var cat by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(SettingsNav.request) { SettingsNav.request?.let { cat = it; SettingsNav.request = null } }
    Column(modifier.skyCard(20.dp).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (cat.isNotEmpty()) TextButton({ cat = "" }) { Text("‹ Tümü") }
            else Icon(Icons.Filled.Settings, null, tint = SkyCyan, modifier = Modifier.size(24.dp))
            Text(CATEGORIES.firstOrNull { it.first == cat }?.second ?: "  Ayarlar", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.Close, "Kapat", modifier = Modifier.size(56.dp).clip(RoundedCornerShape(28.dp)).clickable(onClick = onClose).padding(14.dp))
        }
        if (LocalDriveLock.current) {
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
                Icon(Icons.Filled.Lock, null, tint = SkyWarn, modifier = Modifier.size(48.dp))
                Text("Sürüş sırasında ayarlar kapalı", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Note("Araç durduktan 3 saniye sonra açılır.")
            }
            return@Column
        }
        if (cat.isEmpty()) {
            OverviewSettings { id ->
                if (id == "rapor" || id == "klima") onOpenCar(id) else cat = id
            }
        } else {
            androidx.compose.runtime.key(cat) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (cat) {
                        "genel" -> General(onMode)
                        "gorunum" -> Look()
                        "nav" -> Navigation()
                        "medya" -> Media()
                        "arac" -> CarInfo(onOpenCar)
                        "bag" -> Connections(onOpenCar)
                        else -> SystemPart()
                    }
                }
            }
        }
    }
}

@Composable
private fun General(onMode: (DashboardMode) -> Unit) {
    Speed()
    ClockSection()
    BarsSection()
    SetSection("Uygulama kısayolları") { ShortcutSettings() }
    SetSection("Kullanıcı adı") {
        var name by remember { mutableStateOf(SkyPrefs.brandName) }
        OutlinedTextField(name, { v -> name = v.take(14); SkyPrefs.saveBrandName(name.trim()) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Choices { listOf("Ayça", "Yasin", "Yasin & Ayça").forEach { n -> SetChoice(n, SkyPrefs.brandName == n) { name = n; SkyPrefs.saveBrandName(n) } } }
        Note("Kullanıcı adı sol üstte SkyView yazısının yanında ve selamlamada görünür.")
    }
    SetSection("Dil") { Choices { SetChoice("Türkçe", true) {} }; Note("SkyView şu an yalnızca Türkçedir.") }
    SetSection("Ekran modu") { Choices { DashboardMode.entries.forEach { m -> SetChoice(m.title, SkyUi.mode == m) { onMode(m) } } } }
    SetSection("Başlangıç ekranı") {
        var s by remember { mutableStateOf(SkyUi.prefs.startScreen) }
        Choices {
            (listOf(SkyPreferences.START_LAST to "Son kullanılan") + DashboardMode.entries.map { it.name to it.title }).forEach { (k, t) ->
                SetChoice(t, s == k) { s = k; SkyUi.prefs.startScreen = k }
            }
        }
    }
    SetSection("Sürüşte ekran kilidi") {
        Toggle("Araç hareket ederken listeleri, yazıyı ve ayarları kilitle", com.arabaos.launcher.settings.DriveLock.enabled) { com.arabaos.launcher.settings.DriveLock.saveEnabled(it) }
        Note("Kapatırsanız video, müzik listesi, arama ve ayarlar hareket hâlinde de açık kalır. Sürüşte videoyu yalnızca yolcu izlemelidir. Bagaj ve koltuk komutları yine yalnızca park hâlinde çalışır.")
    }
    SetSection("Sürücü profili") {
        val list = remember(SkyPrefs.profile) { SkyPrefs.profiles() }
        if (list.isEmpty()) Note("Henüz profil yok. Ayarları yapıp bir ad vererek kaydedin.")
        Choices { list.forEach { p -> SetChoice(p, SkyPrefs.profile == p) { SkyPrefs.applyProfile(p) } } }
        var pname by remember { mutableStateOf(SkyPrefs.profile.ifEmpty { SkyPrefs.brandName }) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(pname, { pname = it.take(16) }, label = { Text("Profil adı") }, singleLine = true, modifier = Modifier.weight(1f))
            FilledTonalButton(enabled = pname.isNotBlank(), onClick = { SkyPrefs.saveProfile(pname.trim()) }) { Text("Kaydet") }
        }
        if (SkyPrefs.profile.isNotEmpty()) TextButton(onClick = { SkyPrefs.deleteProfile(SkyPrefs.profile) }) { Text("\"${SkyPrefs.profile}\" profilini sil") }
        Note("Profil; ad, ekran boyutu, harita, ses ve kısayol ayarlarını saklar.")
    }
    SetSection("Sesli asistan") {
        Toggle("\"Hey SkyView\" ile uyandır", SkyPrefs.wake) { SkyPrefs.saveWake(it) }
        Note("Açıkken mikrofon çevrimdışı olarak yalnızca bu sözleri bekler; ses kaydedilmez, internete gönderilmez. Türkçe model ilk kez \"Sesli\" düğmesine basınca iner (~37 MB); inmeden uyandırma başlamaz.")
    }
    VoiceSection()
    MicTest()
}

@Composable
private fun Look() {
    val ctx = LocalContext.current
    SetSection("Sürüş ekranı") {
        Choices {
            SetChoice("Sade", SkyPrefs.simpleDrive) { SkyPrefs.saveSimpleDrive(true) }
            SetChoice("Klasik", !SkyPrefs.simpleDrive) { SkyPrefs.saveSimpleDrive(false) }
        }
        Note("Sade görünümde harita sağda kalır, bütün ekranlar alttaki çubuktan solda açılır. Sürüş ekranına dönmek için Sürüş’e dokunun.")
        if (SkyPrefs.simpleDrive) Toggle("Vites P'deyken aracı büyüt", SkyPrefs.parkView) { SkyPrefs.saveParkView(it) }
    }
    SetSection("Tema") {
        SkyTheme.entries.toList().chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { t ->
                    val p = ThemeManager.palette(t); val on = ThemeState.theme == t
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color(p.background))
                        .border(if (on) 3.dp else 1.dp, if (on) SkyCyan else MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .clickable { if (ThemeState.choose(t)) Toast.makeText(ctx, "Otomatik gece kapatıldı; ${t.title} teması sürekli kalacak", Toast.LENGTH_LONG).show() }.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(t.title + if (on) "  ✓" else "", color = Color(p.text), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(p.panel, p.accent, p.text).forEach { c -> Box(Modifier.size(26.dp).clip(RoundedCornerShape(13.dp)).background(Color(c)).border(1.dp, Color(p.text).copy(alpha = .3f), RoundedCornerShape(13.dp))) }
                        }
                    }
                }
            }
        }
        Toggle("Otomatik gece/gündüz", SkyPrefs.autoNight) { SkyPrefs.saveAutoNight(it) }
        Note("Otomatikte gündüz Light, güneş batınca seçtiğiniz koyu tema (${SkyUi.prefs.nightTheme.title}) kullanılır.")
    }
    SetSection("Medya paneli boyutu") { Choices { PanelSize.entries.forEach { s -> SetChoice("${s.title} (${s.heightDp})", SkyUi.panelSize == s) { SkyUi.savePanelSize(s) } } } }
    SetSection("Ekran boyutu") {
        Text("Düğme ve yazı boyutu: %${(SkyPrefs.scale * 100).toInt()}", fontSize = 14.sp)
        var v by remember { mutableFloatStateOf(SkyPrefs.scale) }
        Slider(v, { v = it }, valueRange = 0.5f..1.3f, steps = 15, onValueChangeFinished = { SkyPrefs.saveScale(v) })
        Text("Üst çubukta saat", fontSize = 14.sp)
        Choices { listOf("auto" to "Otomatik", "on" to "Göster", "off" to "Gizle").forEach { (k, t) -> SetChoice(t, SkyPrefs.clock == k) { SkyPrefs.saveClock(k) } } }
    }
    SetSection("Araç görseli") {
        Choices {
            val photo = SkyPrefs.customPhoto && CarPhoto.bitmap != null
            SetChoice("Beyaz SUV", SkyPrefs.carModel == "suv" && !photo) { SkyPrefs.selectCar("suv") }
            SetChoice("Beyaz sedan", SkyPrefs.carModel == "sedan" && !photo) { SkyPrefs.selectCar("sedan") }
            if (CarPhoto.bitmap != null) SetChoice("Kendi fotoğrafım", SkyPrefs.customPhoto) { SkyPrefs.usePhoto(true) }
            SetChoice("Yandan (3B)", SkyPrefs.carView == "side") { SkyPrefs.saveCarView("side") }
            SetChoice("Üstten", SkyPrefs.carView == "top") { SkyPrefs.saveCarView("top") }
        }
        Toggle("Açılış videosunu oynat", SkyPrefs.playIntro) { SkyPrefs.savePlayIntro(it) }
        if (SkyPrefs.playIntro) IntroPicker()
    }
    SetSection("Alt kısayollar") { Choices { QUICK_IDS.forEach { (id, label) -> SetChoice(label, id !in SkyPrefs.hiddenQuick) { SkyPrefs.toggleQuick(id) } } } }
    SetSection("Araç paneli") {
        Choices { listOf("Dar" to .33f, "İnce" to .37f, "Geniş (%42)" to .42f).forEach { (t, w) -> SetChoice(t, SkyPrefs.panelWidth == w) { SkyPrefs.savePanelWidth(w) } } }
        Choices { PANEL_IDS.forEach { (id, label) -> SetChoice(label, id !in SkyPrefs.hiddenPanel) { SkyPrefs.togglePanel(id) } } } }
}

@Composable
private fun Navigation() {
    val ctx = LocalContext.current
    SetSection("Harita sağlayıcısı") {
        Choices {
            SetChoice("SkyView haritası", SkyPrefs.mapEngine != "yandex") { SkyPrefs.saveMapEngine("maplibre") }
            SetChoice("Yandex + trafik", SkyPrefs.mapEngine == "yandex", enabled = SkyPrefs.yandexKey.isNotBlank()) { SkyPrefs.saveMapEngine("yandex") }
        }
        var key by remember(SkyPrefs.yandexKey) { mutableStateOf(SkyPrefs.yandexKey) }
        var show by remember { mutableStateOf(false) }
        OutlinedTextField(key, { v -> key = v.trim() }, label = { Text("Yandex MapKit anahtarı") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = { TextButton(onClick = { show = !show }) { Text(if (show) "Gizle" else "Göster") } })
        fun saveKey(value: String) {
            if (com.arabaos.launcher.data.Prefs.storeMapKey(value)) SkyPrefs.applyMapKey(value)
            else Toast.makeText(ctx, "Anahtar kaydedilemedi", Toast.LENGTH_LONG).show()
        }
        val parsed = com.arabaos.launcher.data.MapKeyInput.parse(key)
        if (key.isNotBlank() && parsed == null) Note("Yalnızca MapKit anahtarını girin. Bağlantı veya açıklama eklemeyin.")
        FilledTonalButton(enabled = parsed != null, onClick = { parsed?.let { saveKey(it) } }) { Text("Kaydet ve Yandex 3B’yi aç") }
        if (SkyPrefs.yandexKey.isNotEmpty()) SetChoice("Anahtarı sil", false) { saveKey("") }
        Note("Yandex durumu: " + (if (SkyPrefs.yandexKey.isBlank()) "anahtar girilmemiş, SkyView haritası kullanılır." else "anahtar kayıtlı; geçerli olup olmadığı harita açılınca anlaşılır.") +
            " Anahtar yalnızca bu araçta saklanır. Eşleşmiş telefondan da aktarılabilir: Ayarlar → Servis anahtarları → Anahtarları araca aktar. Boş ızgara görürseniz Android tarihini, interneti ve MapKit Mobile SDK iznini kontrol edin.")
    }
    SetSection("Rota sağlayıcısı (haritadan bağımsız)") {
        SetChoice("SkyView içinde (OpenStreetMap, trafiksiz)", SkyPrefs.navProvider == "skyayca") { SkyPrefs.saveNavProvider("skyayca") }
        var refresh by remember { androidx.compose.runtime.mutableIntStateOf(0) }
        androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { refresh++; onPauseOrDispose { } }
        NAV_APPS.forEach { (key, app) ->
            val inst = remember(refresh, key) { isInstalled(ctx, app.first) }
            val item = com.arabaos.launcher.update.CompanionApp.values().firstOrNull { it.navKey == key }
            SetChoice(app.second + when { inst -> ""; item != null -> " · İndir ve kur"; else -> " (yüklü değil)" }, inst && SkyPrefs.navProvider == key, enabled = inst || item != null) {
                if (inst) { if (item != null) Shortcut.NAV.bind(ctx, null); SkyPrefs.saveNavProvider(key) } else installRequest.value = item
            }
        }
        Note("Harici uygulama rotayı kendi ekranında açar ve MapKit anahtarı istemez. Kalan mesafe ve varış saati SkyView'da yalnızca SkyView rotasında gösterilir.")
    }
    SetSection("Sürüşte Yandex") {
        Toggle("Sürüş ekranında Yandex kendiliğinden açılsın", SkyPrefs.yandexDrive) { SkyPrefs.saveYandexDrive(it) }
    }
    SetSection("Sesli yönlendirme") {
        Toggle("Türkçe sesli tarif", SkyPrefs.voiceGuide) { SkyPrefs.saveVoiceGuide(it) }
        Note(if (com.arabaos.launcher.voice.Speaker.isReady()) "Konuşma motoru hazır." else "Bu cihazda Türkçe konuşma motoru hazır değil; tarif yalnızca yazılı görünür.")
    }
    SetSection("Harita görünümü") {
        Choices { listOf("heading" to "Yön yukarı", "north" to "Kuzey yukarı", "3d" to "3B (55°)").forEach { (k, t) -> SetChoice(t, SkyPrefs.mapMode == k) { SkyPrefs.saveMapMode(k) } } }
        Toggle("Hıza göre otomatik yakınlaştır", SkyPrefs.autoZoom) { SkyPrefs.saveAutoZoom(it) }
    }
    SetSection("Ev, iş ve favoriler") {
        val favs by Favorites.list.collectAsState()
        val pos by SpeedRepo.position.collectAsState()
        Favorites.SLOTS.forEach { s ->
            val f = favs.firstOrNull { it.label == s }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s + ": " + (f?.name?.substringBefore(',') ?: "kayıtlı değil"), fontSize = 15.sp, maxLines = 1, modifier = Modifier.weight(1f))
                if (f != null) TextButton(onClick = { Favorites.remove(f) }) { Text("Sil") }
                TextButton(enabled = pos != null, onClick = { pos?.let { Favorites.save(s, "$s (kayıtlı konum)", it.latitude, it.longitude) } }) { Text("Bulunduğum yer") }
            }
        }
        favs.filter { it.label !in Favorites.SLOTS }.forEach { f ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("★ " + f.name.substringBefore(','), fontSize = 15.sp, maxLines = 1, modifier = Modifier.weight(1f))
                TextButton(onClick = { Favorites.remove(f) }) { Text("Sil") }
            }
        }
        Note("Başka bir yeri kaydetmek için haritada o noktaya basılı tutun.")
    }
}

@Composable
private fun Media() {
    val ctx = LocalContext.current
    SetSection("Varsayılan kaynak") {
        Choices { listOf(MediaSource.YTMUSIC to "YT Music", MediaSource.NONE to "Otomatik", MediaSource.RADIO to "Radyo", MediaSource.BLUETOOTH to "Bluetooth", MediaSource.USB to "USB", MediaSource.SPOTIFY to "Spotify").forEach { (s, t) -> SetChoice(t, SkyUi.mediaSource == s) { SkyUi.saveSource(s) } } }
        Note("Başka bir kaynak çalıyorsa panelde her zaman çalan görünür.")
    }
    SetSection("Kaynakların durumu") {
        val bt = remember { BluetoothInfo.read() }
        InfoLine("Bildirim erişimi", if (com.arabaos.launcher.media.MediaRepo.hasPermission(ctx)) "verildi" else "verilmedi")
        InfoLine("Spotify", if (remember { isInstalled(ctx, com.arabaos.launcher.apps.AppRepo.SPOTIFY) }) "yüklü" else "yüklü değil")
        InfoLine("Bluetooth", bt.label())
        InfoLine("Araç radyosu uygulaması", if (remember { com.arabaos.launcher.apps.AppLauncher.findRadio(ctx) } != null) "bulundu" else "bulunamadı")
        FilledTonalButton(onClick = { open(ctx, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) }, modifier = Modifier.fillMaxWidth()) { Text("Bildirim erişimi ayarı") }
        Note("Spotify ve Bluetooth parça bilgisi için bildirim erişimi gerekir. FM frekansı yalnızca radyo uygulaması yayınlıyorsa görünür.")
    }
}

@Composable
private fun CarInfo(onOpenCar: (String) -> Unit) {
    val v by VehicleRepo.state.collectAsState()
    val st = VehicleRepo.dataStatus(v)
    SetSection("Veri durumu") {
        InfoLine("Durum", DashboardLayout.statusLabel(st))
        InfoLine("Kaynak", when { v.status != "ok" -> "veri yok"; v.source == "adb" -> "ADB (salt okunur)"; else -> "android.car" })
        InfoLine("Göstergeyle doğrulama", if (VehicleRepo.verified(v.make)) "onaylandı" else "onaylanmadı")
        Note("CANLI yazması için değerleri aracın göstergesiyle karşılaştırıp onaylamanız gerekir.")
    }
    FilledTonalButton(onClick = { onOpenCar("tele") }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Sensör durumu, ham veriler, doğrulama, PRND teşhisi") }
    FilledTonalButton(onClick = { onOpenCar("teshis") }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Menzil teşhisi ve araç taraması") }
    SetSection("Araç komut yolları") {
        var exp by remember { mutableStateOf(com.arabaos.launcher.car.CarBridge.experimental) }
        Toggle("Deneysel (doğrulanmamış) yollar", exp) { exp = it; com.arabaos.launcher.car.CarBridge.setExperimental(it) }
        Note("Kapalıyken (önerilen) klima ve rejen, üreticinin kendi ekranı açılıp oradaki düğmeye basılarak gider; düğme bulunamazsa \"bulunamadı\" yazılır. Açıkken klima için klima veritabanına yazma denenir. Gerçek araçta doğrulanmadı.")
        var dir by remember { mutableStateOf(com.arabaos.launcher.car.CarBridge.direct) }
        Toggle("Bagaj ve koltuk ısıtma/soğutma: doğrudan komut", dir) { dir = it; com.arabaos.launcher.car.CarBridge.setDirect(it) }
        Note("Açıkken ekran değişmeden aracın kendi uygulamasına komut gider. Çalışmazsa kapatın: aracın kendi ekranı açılır. Bagaj yalnızca hız 0 ve vites P iken çalışır.")
    }
}

@Composable
private fun Connections(onOpenCar: (String) -> Unit) {
    val ctx = LocalContext.current
    var net by remember { mutableStateOf(NetworkDiagnostics.read(ctx)) }
    var bt by remember { mutableStateOf(BluetoothInfo.read()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(3000); net = NetworkDiagnostics.read(ctx); bt = BluetoothInfo.read() } }
    val pos by SpeedRepo.position.collectAsState()
    val gpsOn = remember(net) { runCatching { ctx.getSystemService(LocationManager::class.java).isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrNull() }
    SetSection("Durum") {
        InfoLine("Wi-Fi", if (net.wifiActive) "bağlı" else "bağlı değil")
        InfoLine("İnternet", if (net.internetValidated) "var" else "yok")
        InfoLine("Bluetooth", bt.label())
        InfoLine("GPS", when { gpsOn == null -> "okunamadı"; gpsOn == false -> "kapalı"; pos == null -> "açık, konum bekleniyor"; else -> "açık, konum alındı" })
        InfoLine("T-Box", "DOĞRULANMADI")
        Note("İnternetin çalışması T-Box'a bağlanıldığını göstermez; doğrulanmış bir okuma yolu olmadığı için T-Box bağlı yazılmaz.")
    }
    ConnectSections()
    HotspotSection()
    Choices {
        FilledTonalButton(onClick = { open(ctx, Settings.ACTION_WIFI_SETTINGS) }) { Text("Wi-Fi") }
        FilledTonalButton(onClick = { open(ctx, Settings.ACTION_BLUETOOTH_SETTINGS) }) { Text("Bluetooth") }
        FilledTonalButton(onClick = { open(ctx, Settings.ACTION_LOCATION_SOURCE_SETTINGS) }) { Text("GPS") }
        FilledTonalButton(onClick = { onOpenCar("telefon") }) { Text("Telefon ve T-Box teşhisi") }
    }
}

@Composable
private fun SystemPart() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    SetSection("Sürüm") {
        InfoLine("SkyView", Updater.currentVersion + " (" + com.arabaos.launcher.BuildConfig.VERSION_CODE + ")")
        InfoLine("Android", android.os.Build.VERSION.RELEASE + " (API " + android.os.Build.VERSION.SDK_INT + ")")
        val s by Updater.state.collectAsState()
        FilledTonalButton(enabled = s !is Updater.State.Checking, onClick = { scope.launch { Updater.check() } }, modifier = Modifier.fillMaxWidth()) { Text("Yeni sürüm var mı bak") }
        when (val x = s) {
            is Updater.State.Checking -> Note("Denetleniyor…")
            is Updater.State.UpToDate -> Note("Daha yeni bir sürüm yok.")
            is Updater.State.Available -> Note("Yeni sürüm var: ${x.info.versionName}. Buradan indirme ya da kurma yapılmaz.")
            is Updater.State.Failed -> Note(x.message)
            else -> Unit
        }
    }
    SetSection("Ayarları yedekle") {
        val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) scope.launch {
                val ok = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(SettingsBackup.export(ctx).toByteArray()) } }.isSuccess }
                Toast.makeText(ctx, if (ok) "Ayarlar yedeklendi" else "Yedek yazılamadı", Toast.LENGTH_LONG).show()
            }
        }
        val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) scope.launch {
                val r = withContext(Dispatchers.IO) { runCatching {
                    val text = ctx.contentResolver.openInputStream(uri)!!.use { i -> i.readBytes().also { require(it.size < 2_000_000) { "Dosya çok büyük" } }.toString(Charsets.UTF_8) }
                    SettingsBackup.restore(ctx, text)
                } }
                r.onSuccess {
                    SkyUi.reload(); ThemeState.load(); SkyPrefs.reload(); Favorites.load(); com.arabaos.launcher.voice.Speaker.applyPrefs()
                    Toast.makeText(ctx, "$it ayar geri yüklendi", Toast.LENGTH_LONG).show()
                }.onFailure { Toast.makeText(ctx, "Geri yüklenemedi: dosya SkyView yedeği değil", Toast.LENGTH_LONG).show() }
            }
        }
        fun none() = Toast.makeText(ctx, "Bu araçta dosya seçici yok", Toast.LENGTH_LONG).show()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { runCatching { save.launch("skyview-ayarlar.json") }.onFailure { none() } }, modifier = Modifier.weight(1f)) { Text("Yedekle") }
            FilledTonalButton(onClick = { runCatching { load.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }.onFailure { none() } }, modifier = Modifier.weight(1f)) { Text("Geri yükle") }
        }
        Note("Yedekte kayıtlı ev, iş ve favori konumlarınız da bulunur; dosyayı paylaşırken dikkat edin. Yandex anahtarı ve telefon eşleştirmesi yedeğe girmez.")
    }
    SetSection("Hata raporu") {
        var log by remember { mutableStateOf(CrashLog.read(ctx)) }
        val l = log
        if (l == null) Note("Kayıtlı hata yok.")
        else {
            Text(l.lines().take(14).joinToString("\n"), fontSize = 12.sp, lineHeight = 15.sp)
            TextButton(onClick = { CrashLog.clear(ctx); log = null }) { Text("Kaydı sil") }
        }
        var closes by remember { mutableStateOf(com.arabaos.launcher.data.RunLog.read(ctx)) }
        if (closes.isNotEmpty()) {
            Text("Beklenmeyen kapanmalar", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(closes.joinToString("\n"), fontSize = 12.sp, lineHeight = 15.sp)
            TextButton(onClick = { com.arabaos.launcher.data.RunLog.clear(ctx); closes = emptyList() }) { Text("Kapanma kaydını sil") }
        }
        Note("Hata kaydı yalnızca bu cihazda durur, bir yere gönderilmez.")
    }
    FilledTonalButton(onClick = { open(ctx, Settings.ACTION_SETTINGS) }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Android ayarları") }
}
