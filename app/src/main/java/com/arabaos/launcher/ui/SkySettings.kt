package com.arabaos.launcher.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.data.MapKeyInput
import com.arabaos.launcher.voice.Speaker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** SkyView'un kendi ayarları (cihazda saklanır). Değişince ekran hemen güncellenir. */
object SkyPrefs {
    var panelWidth by mutableFloatStateOf(com.arabaos.launcher.telemetry.DashboardLayout.VEHICLE_PANEL_WEIGHT)
    fun savePanelWidth(width: Float) {
        panelWidth = width.coerceIn(.33f, .42f)
        Prefs.putString("panel_width", panelWidth.toString())
    }
    var carModel by mutableStateOf("suv")
    var customPhoto by mutableStateOf(true)
    var introUri by mutableStateOf<String?>(null)
    fun selectCar(model: String) {
        carModel = model
        Prefs.putString("car_model", model)
        usePhoto(false)
    }
    fun usePhoto(on: Boolean) {
        customPhoto = on
        Prefs.putString("custom_photo", if (on) "1" else "0")
    }
    fun saveIntro(uri: String?) {
        introUri = uri
        Prefs.putString("intro_uri", uri)
    }
    /** Ekran öğelerinin boyutu: 1 = eski boyut. Varsayılan küçültülmüş. */
    var scale by mutableFloatStateOf(0.75f)
    /** heading = yön yukarı, north = kuzey yukarı, 3d = 3B yön yukarı */
    var mapMode by mutableStateOf("3d")
    /** Hıza göre otomatik yakınlaştırma */
    var autoZoom by mutableStateOf(true)
    /** Gece/gündüz temasını güneşe göre otomatik değiştir */
    var autoNight by mutableStateOf(true)
    /** Üst çubuktaki saat: auto (aracın durum çubuğu varsa gizli), on, off */
    var clock by mutableStateOf("auto")
    /** skyayca = kendi haritası; yandexnavi / yandexmaps / google = rota o uygulamada açılır */
    var navProvider by mutableStateOf("skyayca")
    /** Sol üstte "SKY" yanında görünen ad (ör. Ayça, Yasin). Programın adı her zaman SkyView. */
    var brandName by mutableStateOf("Ayça")
    /** Yandex MapKit anahtarı: yalnızca bu cihazda saklanır, koda yazılmaz */
    var yandexKey by mutableStateOf("")
    /** Harita motoru: "maplibre" (SkyView haritası) ya da "yandex" (anahtar girildiyse, canlı trafikli) */
    var mapEngine by mutableStateOf("maplibre")
    var traffic by mutableStateOf(true)
    /** Sol paneldeki araç görseli: "side" (yandan 3B) ya da "top" (üstten; kapı/cam göstergesi için) */
    var carView by mutableStateOf("side")
    /** "Hey SkyView" ile uyandırma (mikrofon sürekli dinler; varsayılan kapalı, kullanıcı açar) */
    var wake by mutableStateOf(false)
    /** Gizlenen alt düğmeler ve sol panel kutuları (virgülle) */
    var hiddenQuick by mutableStateOf(setOf<String>())
    var hiddenPanel by mutableStateOf(setOf<String>())
    var profile by mutableStateOf("")
    private var loaded = false

    /** Sürücü profiline giren ayarlar (Yandex anahtarı cihaza ait, profile girmez) */
    private val PROFILE_KEYS = listOf("brand_name", "ui_scale", "map_mode", "map_engine", "map_traffic", "car_view", "nav_provider",
        "tts_voice", "tts_rate", "tts_pitch", "tts_vol", "wake", "hidden_quick", "hidden_panel")

    fun profiles(): List<String> = runCatching { org.json.JSONObject(Prefs.getString("profiles") ?: "{}").keys().asSequence().toList().sorted() }.getOrDefault(emptyList())

    fun saveProfile(name: String) {
        val all = runCatching { org.json.JSONObject(Prefs.getString("profiles") ?: "{}") }.getOrElse { org.json.JSONObject() }
        all.put(name, org.json.JSONObject().apply { PROFILE_KEYS.forEach { k -> Prefs.getString(k)?.let { v -> put(k, v) } } })
        Prefs.putString("profiles", all.toString()); Prefs.putString("profile", name); profile = name
    }

    fun applyProfile(name: String) {
        val p = runCatching { org.json.JSONObject(Prefs.getString("profiles") ?: "{}").getJSONObject(name) }.getOrNull() ?: return
        PROFILE_KEYS.forEach { k -> Prefs.putString(k, if (p.has(k)) p.getString(k) else null) }
        Prefs.putString("profile", name)
        loaded = false; load()
        com.arabaos.launcher.voice.Speaker.applyPrefs()
    }

    fun deleteProfile(name: String) {
        val all = runCatching { org.json.JSONObject(Prefs.getString("profiles") ?: "{}") }.getOrElse { org.json.JSONObject() }
        all.remove(name); Prefs.putString("profiles", all.toString())
        if (profile == name) { profile = ""; Prefs.putString("profile", null) }
    }

    fun load() {
        if (loaded) return
        loaded = true
        runCatching {
            scale = Prefs.getString("ui_scale")?.toFloatOrNull()?.coerceIn(0.5f, 1.1f) ?: 0.75f
            mapMode = Prefs.getString("map_mode") ?: "3d"
            autoZoom = Prefs.getString("auto_zoom") != "0"
            autoNight = Prefs.getString("auto_night") != "0"
            clock = Prefs.getString("clock") ?: "auto"
            navProvider = Prefs.getString("nav_provider") ?: "skyayca"
            brandName = Prefs.getString("brand_name") ?: "Ayça"
            yandexKey = Prefs.readMapKey()
            mapEngine = Prefs.getString("map_engine") ?: if (yandexKey.isNotBlank()) "yandex" else "maplibre"
            traffic = Prefs.getString("map_traffic") != "0"
            panelWidth = Prefs.getString("panel_width")?.toFloatOrNull()?.takeIf { it in 0.33f..0.42f }
                ?: com.arabaos.launcher.telemetry.DashboardLayout.VEHICLE_PANEL_WEIGHT
            carModel = Prefs.getString("car_model") ?: "suv"
            customPhoto = Prefs.getString("custom_photo") != "0"
            introUri = Prefs.getString("intro_uri")
            carView = Prefs.getString("car_view") ?: "side"
            wake = Prefs.getString("wake") == "1"
            hiddenQuick = Prefs.getString("hidden_quick")?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
            hiddenPanel = Prefs.getString("hidden_panel")?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
            profile = Prefs.getString("profile") ?: ""
        }
    }
    fun saveScale(v: Float) { scale = v; Prefs.putString("ui_scale", v.toString()) }
    fun saveMapMode(v: String) { mapMode = v; Prefs.putString("map_mode", v) }
    fun saveAutoZoom(v: Boolean) { autoZoom = v; Prefs.putString("auto_zoom", if (v) "1" else "0") }
    fun saveClock(v: String) { clock = v; Prefs.putString("clock", v) }
    fun saveAutoNight(v: Boolean) { autoNight = v; Prefs.putString("auto_night", if (v) "1" else "0") }
    fun applyMapKey(v: String) {
        yandexKey = v
        if (v.isNotEmpty()) {
            saveMapMode("3d")
            saveTraffic(true)
        }
        saveMapEngine(if (v.isEmpty()) "maplibre" else "yandex")
    }
    fun saveMapEngine(v: String) { mapEngine = v; Prefs.putString("map_engine", v) }
    fun saveWake(v: Boolean) { wake = v; Prefs.putString("wake", if (v) "1" else "0") }
    fun toggleQuick(id: String) { hiddenQuick = if (id in hiddenQuick) hiddenQuick - id else hiddenQuick + id; Prefs.putString("hidden_quick", hiddenQuick.joinToString(",")) }
    fun togglePanel(id: String) { hiddenPanel = if (id in hiddenPanel) hiddenPanel - id else hiddenPanel + id; Prefs.putString("hidden_panel", hiddenPanel.joinToString(",")) }
    /** Asistanın seslenme adı: "Hey SkyView" her zaman; ayrıca "Hey <ad>" */
    fun wakeName() = "SkyView" // seslenme her zaman "Hey SkyView"; kullanıcı adı yalnızca ekranda ve selamlamada
    fun saveCarView(v: String) { carView = v; Prefs.putString("car_view", v) }
    fun saveTraffic(v: Boolean) { traffic = v; Prefs.putString("map_traffic", if (v) "1" else "0") }
    fun saveBrandName(v: String) { brandName = v; Prefs.putString("brand_name", v) }
    fun saveNavProvider(v: String) { navProvider = v; Prefs.putString("nav_provider", v) }
}

/** Alt sıradaki düğmeler ve sol paneldeki kutular: Ayarlar'dan açılıp kapatılır */
val QUICK_IDS = listOf("trunk" to "Bagaj", "ac" to "Klima", "seatheat" to "Koltuk ısıtma", "seatcool" to "Koltuk soğutma",
    "seat" to "Koltuk ayarı", "recirc" to "Sirkülasyon", "regen" to "Rejen", "outlet" to "220 V")
val PANEL_IDS = listOf("speed" to "Hız", "car" to "Araç görseli", "battery" to "Batarya", "range" to "Menzil", "trip" to "Yol sayaçları", "player" to "Çalan müzik")

/** Dış navigasyon uygulamaları: paket adı, görünen ad */
val NAV_APPS = listOf(
    "yandexnavi" to ("ru.yandex.yandexnavi" to "Yandex Navigasyon"),
    "yandexmaps" to ("ru.yandex.yandexmaps" to "Yandex Haritalar"),
    "google" to ("com.google.android.apps.maps" to "Google Haritalar"),
)

fun isInstalled(ctx: Context, pkg: String) = runCatching { ctx.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)

internal fun preferredYandex(ctx: Context): String {
    val selected = SkyPrefs.navProvider
    val first = if (selected == "yandexmaps") "yandexmaps" else "yandexnavi"
    val other = if (first == "yandexmaps") "yandexnavi" else "yandexmaps"
    for (key in listOf(first, other)) {
        if (com.arabaos.launcher.apps.AppRepo.resolve(ctx, "ru.yandex.$key") != null) return key
    }
    return if (selected == "yandexnavi") selected else "yandexmaps"
}

// true also means the external request was handled by a prompt or an error.
// Never substitute a traffic-free route after an explicit external selection.
fun openExternalRoute(ctx: Context, name: String, lat: Double, lon: Double, provider: String = SkyPrefs.navProvider): Boolean {
    val (pkg, label) = NAV_APPS.firstOrNull { it.first == provider }?.second ?: return false
    if (!isInstalled(ctx, pkg)) {
        val item = com.arabaos.launcher.update.CompanionApp.values().firstOrNull { it.pkg == pkg }
        if (item != null) installRequest.value = item
        else android.widget.Toast.makeText(ctx, "$label yüklü değil", android.widget.Toast.LENGTH_LONG).show()
        return true
    }
    val uri = when (provider) {
        "yandexnavi" -> "yandexnavi://build_route_on_map?lat_to=$lat&lon_to=$lon"
        "yandexmaps" -> "yandexmaps://maps.yandex.ru/?rtext=~$lat,$lon&rtt=auto"
        else -> "google.navigation:q=$lat,$lon&mode=d"
    }
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onSuccess {
        com.arabaos.launcher.drive.Navigator.stop()
        com.arabaos.launcher.data.Favorites.addRecent(name, lat, lon)
    }.onFailure {
        android.widget.Toast.makeText(ctx, "$label rota bağlantısını açamadı", android.widget.Toast.LENGTH_LONG).show()
    }
    return true
}

@Composable
fun SettingsPanel(onClose: () -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Column(modifier.skyCard(20.dp).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Settings, null, tint = SkyCyan, modifier = Modifier.size(24.dp))
            Text("  SkyView ayarları", fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.Close, "Kapat", modifier = Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).clickable(onClick = onClose).padding(8.dp))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Section("Uygulama kısayolları") { ShortcutSettings() }
            Section("Kullanıcı adı") {
                var name by remember { mutableStateOf(SkyPrefs.brandName) }
                androidx.compose.material3.OutlinedTextField(
                    name, { v -> name = v.take(14); SkyPrefs.saveBrandName(name.trim()) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Ayça", "Yasin").forEach { n -> Choice(n, SkyPrefs.brandName == n) { name = n; SkyPrefs.saveBrandName(n) } }
                }
                Text("Programın adı ve seslenme komutu her zaman SkyView (\"Hey SkyView\"). Kullanıcı adı sol üstte SkyView yazısının yanında ve selamlamada görünür.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Section("Sürücü profili") {
                val list = remember(SkyPrefs.profile) { SkyPrefs.profiles() }
                if (list.isEmpty()) Text("Henüz profil yok. Ayarları yapıp bir ad vererek kaydedin.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    list.forEach { p -> Choice(p, SkyPrefs.profile == p) { SkyPrefs.applyProfile(p) } }
                }
                var pname by remember { mutableStateOf(SkyPrefs.profile.ifEmpty { SkyPrefs.brandName }) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    androidx.compose.material3.OutlinedTextField(pname, { pname = it.take(16) }, label = { Text("Profil adı") }, singleLine = true, modifier = Modifier.weight(1f))
                    FilledTonalButton(enabled = pname.isNotBlank(), onClick = { SkyPrefs.saveProfile(pname.trim()) }) { Text("Kaydet") }
                }
                if (SkyPrefs.profile.isNotEmpty()) androidx.compose.material3.TextButton(onClick = { SkyPrefs.deleteProfile(SkyPrefs.profile) }) { Text("\"${SkyPrefs.profile}\" profilini sil") }
                Text("Profil; ad, ekran boyutu, harita, ses ve kısayol ayarlarını saklar.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Section("Araç komut yolları") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    var exp by remember { mutableStateOf(com.arabaos.launcher.car.CarBridge.experimental) }
                    androidx.compose.material3.Switch(exp, { exp = it; com.arabaos.launcher.car.CarBridge.setExperimental(it) })
                    Text("  Deneysel (doğrulanmamış) yollar", modifier = Modifier.weight(1f))
                }
                Text("Kapalıyken (önerilen) komutlar üreticinin kendi ekranı açılıp oradaki düğmeye basılarak gider; düğme bulunamazsa \"bulunamadı\" yazılır. Açıkken bagaj için üreticinin özel yayın kanalı ve klima için klima veritabanına yazma da denenir; bunlar araçta doğrulanmadı, sonuçları araçtan kontrol edin.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Section("Sesli asistan") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Switch(SkyPrefs.wake, { SkyPrefs.saveWake(it) })
                    Text("  \"Hey SkyView\" ile uyandır")
                }
                Text("Açıkken mikrofon çevrimdışı olarak yalnızca bu sözleri bekler; ses kaydedilmez, internete gönderilmez. Kapalıyken soldaki \"Sesli\" düğmesiyle konuşun. Türkçe model ilk kez \"Sesli\" düğmesine basınca iner (~37 MB); inmeden uyandırma başlamaz.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Section("Alt kısayollar") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    QUICK_IDS.forEach { (id, label) -> Choice(label, id !in SkyPrefs.hiddenQuick) { SkyPrefs.toggleQuick(id) } }
                }
            }
            Section("Sol panel") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for ((label, width) in listOf("Dar" to .33f, "İnce" to .37f, "Geniş" to .42f)) {
                        Choice(label, SkyPrefs.panelWidth == width) { SkyPrefs.savePanelWidth(width) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    PANEL_IDS.forEach { (id, label) -> Choice(label, id !in SkyPrefs.hiddenPanel) { SkyPrefs.togglePanel(id) } }
                }
            }
            Section("Araç görseli") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Choice("Beyaz SUV", SkyPrefs.carModel == "suv" && !(SkyPrefs.customPhoto && CarPhoto.bitmap != null)) { SkyPrefs.selectCar("suv") }
                    Choice("Beyaz sedan", SkyPrefs.carModel == "sedan" && !(SkyPrefs.customPhoto && CarPhoto.bitmap != null)) { SkyPrefs.selectCar("sedan") }
                }
                if (CarPhoto.bitmap != null) Choice("Kendi fotoğrafım", SkyPrefs.customPhoto) { SkyPrefs.usePhoto(true) }
                IntroPicker()
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Choice("Yandan (3B)", SkyPrefs.carView == "side") { SkyPrefs.saveCarView("side") }
                    Choice("Üstten", SkyPrefs.carView == "top") { SkyPrefs.saveCarView("top") }
                }
            }
            Section("Ekran boyutu") {
                Text("Düğme ve yazı boyutu: %${(SkyPrefs.scale * 100).toInt()}", fontSize = 14.sp)
                var v by remember { mutableFloatStateOf(SkyPrefs.scale) }
                Slider(v, { v = it }, valueRange = 0.5f..1.1f, steps = 11, onValueChangeFinished = { SkyPrefs.saveScale(v) })
                Text("Üst çubukta saat (aracın kendi saati de görünüyorsa çift olmasın):", fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Choice("Otomatik", SkyPrefs.clock == "auto") { SkyPrefs.saveClock("auto") }
                    Choice("Göster", SkyPrefs.clock == "on") { SkyPrefs.saveClock("on") }
                    Choice("Gizle", SkyPrefs.clock == "off") { SkyPrefs.saveClock("off") }
                }
            }
            Section("Harita görünümü") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Choice("Yön yukarı", SkyPrefs.mapMode == "heading") { SkyPrefs.saveMapMode("heading") }
                    Choice("Kuzey yukarı", SkyPrefs.mapMode == "north") { SkyPrefs.saveMapMode("north") }
                    Choice("3B (55°)", SkyPrefs.mapMode == "3d") { SkyPrefs.saveMapMode("3d") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Switch(SkyPrefs.autoZoom, { SkyPrefs.saveAutoZoom(it) })
                    Text("  Hıza göre otomatik yakınlaştır", fontSize = 14.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Switch(SkyPrefs.autoNight, { SkyPrefs.saveAutoNight(it) })
                    Text("  Gece/gündüz teması güneşe göre otomatik", fontSize = 14.sp)
                }
            }
            Section("Harita ve canlı trafik") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Choice("SkyView haritası", SkyPrefs.mapEngine != "yandex") { SkyPrefs.saveMapEngine("maplibre") }
                    Choice("Yandex + trafik", SkyPrefs.mapEngine == "yandex", enabled = SkyPrefs.yandexKey.isNotBlank()) { SkyPrefs.saveMapEngine("yandex") }
                }
                var key by remember(SkyPrefs.yandexKey) { mutableStateOf(SkyPrefs.yandexKey) }
                var show by remember { mutableStateOf(false) }
                androidx.compose.material3.OutlinedTextField(
                    key, { v -> key = v.trim() },
                    label = { Text("Yandex MapKit anahtarı") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    visualTransformation = if (show) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    trailingIcon = { androidx.compose.material3.TextButton(onClick = { show = !show }) { Text(if (show) "Gizle" else "Göster") } },
                )
                Text("Eşleşmiş telefonda Ayarlar → Servis anahtarları → Anahtarları araca aktar. Wi-Fi veya Bluetooth bağlantısı gerekir.", fontSize = 13.sp)
                fun saveKey(value: String) {
                    if (Prefs.storeMapKey(value)) {
                        SkyPrefs.applyMapKey(value)
                        onClose()
                    } else android.widget.Toast.makeText(ctx, "Anahtar kaydedilemedi", android.widget.Toast.LENGTH_LONG).show()
                }
                val parsed = MapKeyInput.parse(key)
                if (key.isNotBlank() && parsed == null)
                    Text("Yalnızca MapKit anahtarını girin. Bağlantı veya açıklama eklemeyin.", fontSize = 13.sp)
                FilledTonalButton(enabled = parsed != null, onClick = { parsed?.let { saveKey(it) } }) { Text("Kaydet ve Yandex 3B’yi aç") }
                if (SkyPrefs.yandexKey.isNotEmpty()) Choice("Anahtarı sil", false) { saveKey("") }
                Text("Anahtarı developer.tech.yandex.ru adresinden (MapKit mobile SDK) alıp buraya girin. Yalnızca bu araçta saklanır. " +
                    "Boş ızgara görürseniz Android tarihini, interneti ve MapKit Mobile SDK iznini kontrol edin. Anahtar değişirse SkyView'u yeniden başlatın. Yandex'in kullanım koşulları ve ücretleri geçerlidir.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Section("Harici navigasyon uygulaması") {
                Choice("SkyView içinde", SkyPrefs.navProvider == "skyayca") { SkyPrefs.saveNavProvider("skyayca") }
                var refresh by remember { mutableStateOf(0) }
                androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
                    refresh++
                    onPauseOrDispose { }
                }
                val provider = SkyPrefs.navProvider
                NAV_APPS.forEach { (key, app) ->
                    val inst = remember(refresh, provider, key) { isInstalled(ctx, app.first) }
                    val item = com.arabaos.launcher.update.CompanionApp.values().firstOrNull { it.navKey == key }
                    Choice(app.second + when { inst -> ""; item != null -> " · İndir ve kur"; else -> " (yüklü değil)" },
                        inst && provider == key, enabled = inst || item != null) {
                        if (inst) {
                            if (item != null) Shortcut.NAV.bind(ctx, null)
                            SkyPrefs.saveNavProvider(key)
                        } else installRequest.value = item
                    }
                }
                Text("Harici uygulama rotayı kendi ekranında açar. Yandex uygulamaları için SkyView MapKit anahtarı gerekmez.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            VoiceSection()
            MicTest()
            FilledTonalButton(onClick = {
                runCatching { ctx.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }, modifier = Modifier.fillMaxWidth()) { Text("Android ayarları") }
        }
    }
}

@Composable
private fun VoiceSection() {
    val ctx = LocalContext.current
    Section("Asistan sesi (Hey SkyView)") {
        val voices = remember { Speaker.turkishVoices() }
        Text(
            when {
                !Speaker.isReady() -> "Türkçe ses paketi bulunamadı (motor: ${Speaker.engineName() ?: "yok"}). Sesli yanıt ve tarif verilemez; yazılar ekranda görünür."
                voices.isEmpty() -> "Türkçe ses var (motor: ${Speaker.engineName()}), ses seçeneği sunulmuyor."
                else -> "Türkçe sesler: ${voices.size} (motor: ${Speaker.engineName()})"
            }, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        var sel by remember { mutableStateOf(Prefs.getString("tts_voice")) }
        voices.forEachIndexed { i, v ->
            Choice("Ses ${i + 1}" + if (v.isNetworkConnectionRequired) " (internet)" else "", sel == v.name) {
                sel = v.name; Prefs.putString("tts_voice", v.name); Speaker.applyPrefs(); Speaker.say("Merhaba ${SkyPrefs.brandName}, ben SkyView")
            }
        }
        PrefSlider("Konuşma hızı", "tts_rate", 0.5f..1.8f, 1f)
        PrefSlider("Ses tonu (kalın ↔ ince)", "tts_pitch", 0.6f..1.5f, 1f)
        PrefSlider("Ses seviyesi", "tts_vol", 0.2f..1f, 1f)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // Motor seslerin cinsiyetini bildirmez: ton ile ince (kadın) / kalın (erkek) ses ayarlanır, ses listesinden de seçilebilir
            Choice("Kadın sesi", (Prefs.getString("tts_pitch")?.toFloatOrNull() ?: 1f) >= 1.1f) { Prefs.putString("tts_pitch", "1.2"); Speaker.applyPrefs(); Speaker.say("Merhaba, ben SkyView") }
            Choice("Erkek sesi", (Prefs.getString("tts_pitch")?.toFloatOrNull() ?: 1f) <= 0.85f) { Prefs.putString("tts_pitch", "0.8"); Speaker.applyPrefs(); Speaker.say("Merhaba, ben SkyView") }
        }
        FilledTonalButton(onClick = { Speaker.say("Merhaba ${SkyPrefs.brandName}, ben SkyView. 300 metre sonra sağa dönün.") }) { Text("Sesi dene") }
        Text("Navigasyon konuşurken müzik sesi kısılır, bitince eski seviyesine döner.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!Speaker.isReady()) {
            Text("Türkçe konuşma motoru yoksa: Google servisleri varsa \"Google Konuşma Hizmetleri\", yoksa açık kaynak \"eSpeak NG\" (F-Droid, Türkçe; ses daha robotik) kurulup aşağıdan seçilebilir.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=com.google.android.tts")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) { Text("Google motoru") }
                FilledTonalButton(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://f-droid.org/packages/com.reecedunn.espeak/")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) { Text("eSpeak NG") }
            }
        }
        FilledTonalButton(onClick = {
            runCatching { ctx.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }) { Text("Konuşma motoru ayarları") }
    }
}

@Composable
private fun PrefSlider(label: String, key: String, range: ClosedFloatingPointRange<Float>, def: Float) {
    var v by remember { mutableFloatStateOf(Prefs.getString(key)?.toFloatOrNull() ?: def) }
    Text("$label: ${"%.1f".format(v)}", fontSize = 13.sp)
    Slider(v, { v = it }, valueRange = range, onValueChangeFinished = { Prefs.putString(key, v.toString()); Speaker.applyPrefs() })
}

/** Mikrofon testi: 4 saniye dinler, ses seviyesini çubukla gösterir */
@Composable
private fun MicTest() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var level by remember { mutableFloatStateOf(0f) }
    var peak by remember { mutableFloatStateOf(0f) }
    var running by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (!ok) msg = "Mikrofon izni verilmedi" }
    Section("Mikrofon testi") {
        Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(level.coerceIn(0f, 1f)).background(if (level > 0.6f) SkyGreen else SkyCyan))
        }
        msg?.let { Text(it, fontSize = 13.sp) }
        FilledTonalButton(enabled = !running, onClick = {
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                perm.launch(Manifest.permission.RECORD_AUDIO); return@FilledTonalButton
            }
            running = true; peak = 0f; msg = "Konuşun…"
            scope.launch {
                val r = withContext(Dispatchers.IO) {
                    runCatching {
                        val rate = 16000
                        val buf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(2048)
                        @Suppress("MissingPermission")
                        val rec = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, buf)
                        check(rec.state == AudioRecord.STATE_INITIALIZED) { "mikrofon açılamadı" }
                        val a = ShortArray(buf / 2)
                        rec.startRecording()
                        val end = System.currentTimeMillis() + 4000
                        while (System.currentTimeMillis() < end) {
                            val n = rec.read(a, 0, a.size)
                            var m = 0; for (i in 0 until n) m = maxOf(m, kotlin.math.abs(a[i].toInt()))
                            val l = m / 32767f
                            withContext(Dispatchers.Main) { level = l; if (l > peak) peak = l }
                        }
                        rec.stop(); rec.release()
                    }
                }
                running = false; level = 0f
                msg = r.exceptionOrNull()?.let { "Mikrofon hatası: ${it.message}" }
                    ?: if (peak < 0.02f) "Ses gelmedi: mikrofon başka uygulamada olabilir" else "Mikrofon çalışıyor (en yüksek %${(peak * 100).toInt()})"
            }
        }) { Text(if (running) "Dinleniyor…" else "Mikrofonu dene") }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = SkyCyan)
        content()
    }
}

@Composable
private fun Choice(label: String, on: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        label, fontSize = 16.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
        color = when { on -> MaterialTheme.colorScheme.onPrimary; enabled -> MaterialTheme.colorScheme.onSurface; else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) },
        modifier = Modifier.clip(RoundedCornerShape(14.dp))
            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 13.dp, vertical = 11.dp),
    )
}
