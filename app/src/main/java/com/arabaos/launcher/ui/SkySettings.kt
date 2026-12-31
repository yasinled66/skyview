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
    var simpleDrive by mutableStateOf(true)
        private set
    fun saveSimpleDrive(enabled: Boolean) {
        simpleDrive = enabled
        Prefs.putBool("simple_drive", enabled)
    }
    /** Vites P iken panelin genişleyip aracı öne çıkarması */
    var parkView by mutableStateOf(true)
        private set
    fun saveParkView(on: Boolean) { parkView = on; Prefs.putBool("park_view", on) }
    var panelWidth by mutableFloatStateOf(com.arabaos.launcher.telemetry.DashboardLayout.VEHICLE_PANEL_WEIGHT)
    fun savePanelWidth(width: Float) {
        panelWidth = width.coerceIn(.33f, .42f)
        Prefs.putString("panel_width", panelWidth.toString())
    }
    var carModel by mutableStateOf("suv")
    var customPhoto by mutableStateOf(true)
    var playIntro by mutableStateOf(true)
    fun savePlayIntro(on: Boolean) { playIntro = on; Prefs.putBool("play_intro", on) }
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
    var scale by mutableFloatStateOf(com.arabaos.launcher.settings.UiBoost.scale(null, null))
    /** heading = yön yukarı, north = kuzey yukarı, 3d = 3B yön yukarı */
    var mapMode by mutableStateOf("3d")
    /** Hıza göre otomatik yakınlaştırma */
    var autoZoom by mutableStateOf(true)
    /** Gece/gündüz temasını güneşe göre otomatik değiştir */
    var autoNight by mutableStateOf(true)
    /** Navigasyonun sesli tarifi */
    var voiceGuide by mutableStateOf(true)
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
    /** Sürüş ekranında kurulu Yandex uygulaması harita alanında kendiliğinden açılır */
    var yandexDrive by mutableStateOf(true)
    /** İçerideki uygulama daha düşük çözünürlükte çizilir: daha az kasma, biraz daha yumuşak görüntü */
    /** Alt (klima) çubuğunu SkyView ekrandayken gizle */
    var hideNav by mutableStateOf(false)
    fun saveHideNav(v: Boolean) { hideNav = v; Prefs.putString("hide_nav", if (v) "1" else "0") }
    var smooth by mutableStateOf(true)
    fun saveSmooth(v: Boolean) { smooth = v; Prefs.putString("embed_smooth", if (v) "1" else "0") }
    fun saveYandexDrive(v: Boolean) { yandexDrive = v; Prefs.putString("yandex_drive", if (v) "1" else "0") }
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
        if (p.has("map_engine")) com.arabaos.launcher.settings.SkyUi.prefs.mapProvider = provider(p.getString("map_engine"))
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
        simpleDrive = Prefs.getBool("simple_drive", true)
        parkView = Prefs.getBool("park_view", true)
        runCatching {
            scale = com.arabaos.launcher.settings.UiBoost.scale(Prefs.getString("ui_scale2")?.toFloatOrNull(), Prefs.getString("ui_scale")?.toFloatOrNull())
            mapMode = Prefs.getString("map_mode") ?: "3d"
            autoZoom = Prefs.getString("auto_zoom") != "0"
            autoNight = com.arabaos.launcher.settings.SkyUi.prefs.automaticNightMode
            voiceGuide = Prefs.getString("voice_guide") != "0"
            clock = Prefs.getString("clock") ?: "auto"
            navProvider = Prefs.getString("nav_provider") ?: "skyayca"
            brandName = Prefs.getString("brand_name") ?: "Ayça"
            yandexKey = Prefs.readMapKey()
            val sp = com.arabaos.launcher.settings.SkyUi.prefs
            if (!sp.has(com.arabaos.launcher.settings.SkyPreferences.MAP_PROVIDER)) sp.mapProvider = provider(Prefs.getString("map_engine") ?: if (yandexKey.isNotBlank()) "yandex" else "maplibre")
            mapEngine = engine(sp.mapProvider)
            traffic = Prefs.getString("map_traffic") != "0"
            yandexDrive = Prefs.getString("yandex_drive") != "0"
            smooth = Prefs.getString("embed_smooth") != "0"
            panelWidth = Prefs.getString("panel_width")?.toFloatOrNull()?.takeIf { it in 0.33f..0.42f }
                ?: com.arabaos.launcher.telemetry.DashboardLayout.VEHICLE_PANEL_WEIGHT
            carModel = Prefs.getString("car_model") ?: "suv"
            customPhoto = Prefs.getString("custom_photo") != "0"
            playIntro = Prefs.getBool("play_intro", true)
            introUri = Prefs.getString("intro_uri")
            carView = Prefs.getString("car_view") ?: "side"
            wake = Prefs.getString("wake") == "1"
            hiddenQuick = Prefs.getString("hidden_quick")?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
            hiddenPanel = Prefs.getString("hidden_panel")?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
            profile = Prefs.getString("profile") ?: ""
            hideNav = Prefs.getString("hide_nav") == "1"
        }
    }
    fun saveScale(v: Float) { scale = v; Prefs.putString("ui_scale2", v.toString()) }
    fun saveMapMode(v: String) { mapMode = v; Prefs.putString("map_mode", v) }
    fun saveAutoZoom(v: Boolean) { autoZoom = v; Prefs.putString("auto_zoom", if (v) "1" else "0") }
    fun saveClock(v: String) { clock = v; Prefs.putString("clock", v) }
    fun saveAutoNight(v: Boolean) { autoNight = v; com.arabaos.launcher.settings.SkyUi.prefs.automaticNightMode = v }
    fun applyMapKey(v: String) {
        yandexKey = v
        if (v.isNotEmpty()) {
            saveMapMode("3d")
            saveTraffic(true)
        }
        saveMapEngine(if (v.isEmpty()) "maplibre" else "yandex")
    }
    fun saveMapEngine(v: String) { mapEngine = v; Prefs.putString("map_engine", v); com.arabaos.launcher.settings.SkyUi.prefs.mapProvider = provider(v) }
    private fun provider(v: String) = when (v) { "yandex" -> com.arabaos.launcher.settings.MapProvider.YANDEX; "google" -> com.arabaos.launcher.settings.MapProvider.EXTERNAL; else -> com.arabaos.launcher.settings.MapProvider.MAPLIBRE }
    private fun engine(p: com.arabaos.launcher.settings.MapProvider) = when (p) { com.arabaos.launcher.settings.MapProvider.YANDEX -> "yandex"; else -> "maplibre" }
    fun saveVoiceGuide(v: Boolean) { voiceGuide = v; Prefs.putString("voice_guide", if (v) "1" else "0") }
    /** Geri yükleme sonrası her şeyi yeniden oku */
    fun reload() { loaded = false; load() }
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
fun openExternalRoute(ctx: Context, name: String, lat: Double, lon: Double, provider: String = SkyPrefs.navProvider, via: com.arabaos.launcher.drive.Station? = null): Boolean {
    // Harita alanında Yandex açıkken seçilen hedef oraya gider
    val wanted = if (com.arabaos.launcher.settings.SkyUi.embeddedNav != null && NAV_APPS.none { it.first == provider }) preferredYandex(ctx) else provider
    val (pkg, label) = NAV_APPS.firstOrNull { it.first == wanted }?.second ?: return false
    cancelPendingSplit()
    if (!isInstalled(ctx, pkg)) {
        val item = com.arabaos.launcher.update.CompanionApp.values().firstOrNull { it.pkg == pkg }
        if (item != null) installRequest.value = item
        else android.widget.Toast.makeText(ctx, "$label yüklü değil", android.widget.Toast.LENGTH_LONG).show()
        return true
    }
    val inside = pkg.startsWith("ru.yandex.") && com.arabaos.launcher.embed.Embed.usable(ctx)
    fun show() { com.arabaos.launcher.settings.SkyUi.navClosed = false; com.arabaos.launcher.settings.SkyUi.embeddedNav = pkg }
    if (wanted == "yandexnavi" && com.arabaos.launcher.drive.YandexLinks.left() == 0) {
        if (com.arabaos.launcher.apps.AppRepo.resolve(ctx, "ru.yandex.yandexmaps") != null) {
            com.arabaos.launcher.car.CarBridge.say("Yandex Navigasyon bugün başka rota kabul etmiyor (24 saatte en çok 5). Rota Yandex Haritalar'da açılıyor.")
            return openExternalRoute(ctx, name, lat, lon, "yandexmaps", via)
        }
        com.arabaos.launcher.car.CarBridge.say("Yandex Navigasyon dışarıdan 24 saatte en çok 5 rota kabul ediyor. Hedefi Yandex'in kendi aramasından seçin.")
        com.arabaos.launcher.data.Favorites.addRecent(name, lat, lon)
        if (inside) show() else com.arabaos.launcher.apps.AppRepo.launch(ctx, pkg)
        return true
    }
    val y = String.format(java.util.Locale.US, "%.6f", lat); val x = String.format(java.util.Locale.US, "%.6f", lon)
    val vy = via?.let { String.format(java.util.Locale.US, "%.6f", it.lat) }; val vx = via?.let { String.format(java.util.Locale.US, "%.6f", it.lon) }
    val uri = when (wanted) {
        "yandexnavi" -> "yandexnavi://build_route_on_map?lat_to=$y&lon_to=$x" + if (via != null) "&lat_via_0=$vy&lon_via_0=$vx" else ""
        "yandexmaps" -> "yandexmaps://maps.yandex.ru/?rtext=~" + (if (via != null) "$vy,$vx~" else "") + "$y,$x&rtt=auto"
        else -> "google.navigation:q=$y,$x&mode=d" + if (via != null) "&waypoints=$vy,$vx" else ""
    }
    fun full() = runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        android.widget.Toast.makeText(ctx, "$label rota bağlantısını açamadı", android.widget.Toast.LENGTH_LONG).show()
    }.isSuccess
    // Yandex, araç izin veriyorsa harita alanının içinde rotayla açılır
    if (wanted == "yandexnavi") com.arabaos.launcher.drive.YandexLinks.used()
    if (inside) {
        show()
        com.arabaos.launcher.embed.Embed.route(ctx, com.arabaos.launcher.embed.Embed.NAV, pkg, uri) { full() }
    } else if (!full()) return true
    com.arabaos.launcher.drive.Navigator.stop()
    com.arabaos.launcher.data.Favorites.addRecent(name, lat, lon)
    return true
}

@Composable
internal fun VoiceSection() {
    val ctx = LocalContext.current
    SetSection("Asistan sesi (Hey SkyView)") {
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
            SetChoice("Ses ${i + 1}" + if (v.isNetworkConnectionRequired) " (internet)" else "", sel == v.name) {
                sel = v.name; Prefs.putString("tts_voice", v.name); Speaker.applyPrefs(); Speaker.say("Merhaba ${SkyPrefs.brandName}, ben SkyView")
            }
        }
        PrefSlider("Konuşma hızı", "tts_rate", 0.5f..1.8f, 1f)
        PrefSlider("Ses tonu (kalın ↔ ince)", "tts_pitch", 0.6f..1.5f, 1f)
        PrefSlider("Ses seviyesi", "tts_vol", 0.2f..1f, 1f)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // Motor seslerin cinsiyetini bildirmez: ton ile ince (kadın) / kalın (erkek) ses ayarlanır, ses listesinden de seçilebilir
            SetChoice("Kadın sesi", (Prefs.getString("tts_pitch")?.toFloatOrNull() ?: 1f) >= 1.1f) { Prefs.putString("tts_pitch", "1.2"); Speaker.applyPrefs(); Speaker.say("Merhaba, ben SkyView") }
            SetChoice("Erkek sesi", (Prefs.getString("tts_pitch")?.toFloatOrNull() ?: 1f) <= 0.85f) { Prefs.putString("tts_pitch", "0.8"); Speaker.applyPrefs(); Speaker.say("Merhaba, ben SkyView") }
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
internal fun MicTest() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var level by remember { mutableFloatStateOf(0f) }
    var peak by remember { mutableFloatStateOf(0f) }
    var running by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (!ok) msg = "Mikrofon izni verilmedi" }
    SetSection("Mikrofon testi") {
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
internal fun SetSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = SkyCyan)
        content()
    }
}

@Composable
internal fun SetChoice(label: String, on: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        label, fontSize = 16.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
        color = when { on -> MaterialTheme.colorScheme.onPrimary; enabled -> MaterialTheme.colorScheme.onSurface; else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) },
        modifier = Modifier.clip(RoundedCornerShape(14.dp))
            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 13.dp, vertical = 11.dp),
    )
}
