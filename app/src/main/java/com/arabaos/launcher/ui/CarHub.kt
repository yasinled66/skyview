package com.arabaos.launcher.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.R
import com.arabaos.launcher.car.CarBridge
import com.arabaos.launcher.car.CarCommand
import com.arabaos.launcher.car.ClimateRepo
import com.arabaos.launcher.car.EnergyLog
import com.arabaos.launcher.car.Telemetry
import com.arabaos.launcher.car.VehicleRepo
import com.arabaos.launcher.telemetry.DashboardLayout as Layout
import com.arabaos.launcher.telemetry.DataStatus
import com.arabaos.launcher.telemetry.SensorDiag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TR = java.util.Locale("tr", "TR")

/** Araç menüsünün alt sekmesi (ana ekrandaki klima şeridinden "klima" açılabilir) */
object CarHubState {
    var sub by mutableStateOf("tele")
}

private val SUBS = listOf("tele" to "Telemetri", "enerji" to "Enerji", "rapor" to "Batarya", "klima" to "Klima", "arac" to "Araç", "bakim" to "Bakım", "telefon" to "Telefon", "teshis" to "Teşhis")

@Composable
fun CarHub() {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SUBS.forEach { (k, t) ->
                val on = CarHubState.sub == k
                Text(t, fontSize = 18.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, // gündüz beyaz, gece koyu: okunur
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) SkyCyan else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { CarHubState.sub = k }.padding(horizontal = 18.dp, vertical = 10.dp))
            }
        }
        when (CarHubState.sub) {
            "enerji" -> EnergyScreen()
            "rapor" -> BatteryScreen()
            "klima" -> ClimateScreen()
            "arac" -> VehicleViewScreen()
            "bakim" -> MaintenanceScreen()
            "teshis" -> CarScreen()
            "telefon" -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) { PhoneLinkCard() }
            else -> TelemetryScreen()
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = SkyCyan)
        content()
    }
}

@Composable
private fun ValueRow(title: String, value: String?, source: String, ok: Boolean = value != null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(value ?: "okunamıyor", fontSize = 18.sp, fontWeight = if (ok) FontWeight.Bold else FontWeight.Normal,
                color = if (ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(source, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Saniyede bir artan sayaç: "son güncelleme" yazısı canlı kalsın */
@Composable
private fun rememberTick(): Int {
    var t by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(1000); t++ } }
    return t
}

// ---------------- Telemetri ----------------

@Composable
fun TelemetryScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val v by VehicleRepo.state.collectAsState()
    val ver by Telemetry.version.collectAsState()
    val tick = rememberTick()
    val age = remember(tick, v) { VehicleRepo.ageSec(v) }
    val stale = remember(tick, v) { VehicleRepo.stale(v) }
    val st = remember(tick, v) { VehicleRepo.dataStatus(v) }
    fun d(x: String?, field: String = "") = VehicleRepo.statusOf(v, field, st).let { s -> x?.takeIf { Layout.showsValue(s) }?.let { Layout.displayValue(it, s) } }
    val src = when {
        v.status != "ok" -> "veri yok"
        v.source == "adb" -> "ADB (salt okunur)"
        else -> "android.car (standart)"
    }
    var editing by remember { mutableStateOf<String?>(null) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Pair<String, List<Telemetry.Match>>?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Kaynak: $src · ADB: ${VehicleRepo.adbStatus} · son güncelleme ${age} sn önce" + if (stale && v.status == "ok") "  ·  ESKİ VERİ (canlı değil)" else "",
            fontSize = 14.sp, color = if (stale) SkyWarn else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SourceCheckCard(v, st)
        Section("Batarya ve sürüş") {
            ValueRow("Batarya yüzdesi", d(v.socPct?.let { "%$it" }, "soc"), src)
            ValueRow("Menzil (araçtan)", d(v.rangeKm?.takeIf { !v.rangeEstimated }?.let { "$it km" }, "range"),
                if (v.rangeEstimated) "araç menzili okunamadı; tahmini ≈${v.rangeKm} km yalnızca ana ekranda" else src)
            ValueRow("Anlık batarya gücü", d(v.chargeKw?.let { String.format(TR, "%.1f kW", it) }), "EV_BATTERY_INSTANTANEOUS_CHARGE_RATE")
            ValueRow("Şarj durumu", d(when { (v.chargeKw ?: 0f) > 0.1f -> "şarj oluyor"; v.chargePortConnected == true -> "kablo takılı"; v.chargePortConnected == false -> "kablo takılı değil"; else -> null }), src)
            ValueRow("Vites", Layout.displayGear(v.gear, VehicleRepo.statusOf(v, "gear", st), v.speedKmh), "ham: ${VehicleRepo.lastGearRaw}")
            ValueRow("Hız (araç)", d(v.speedKmh?.let { "$it km/sa" }), src)
            ValueRow("Toplam km", d(v.odometerKm?.let { "$it km" }, "km"), src)
            ValueRow("Dış sıcaklık", d(v.outsideC?.let { String.format(TR, "%.1f °C", it) }), src)
        }
        if (st == com.arabaos.launcher.telemetry.DataStatus.LIVE || "gear" in v.real) GearCalibration(v.gear)
        else Text("Vites kalibrasyonu için doğrulanmış canlı araç verisi gerekli.")
        SensorTable()
        Section("Ayrıntılı değerler") {
            Text("Android 9'un standart araç arayüzü bunları vermez. Aracın kendi ekranında gördüğünüz değeri yazın; SkyView aracın verilerinde (ADB ile, yalnızca okuyarak) eşleşeni arar, siz seçerseniz gösterir. Değer uydurulmaz.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Telemetry.ASSIGNABLE.forEach { item ->
                val a = remember(ver) { Telemetry.assigned[item.key] }
                val value = Telemetry.value(v, item.key)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        ValueRow(item.title, d(value?.let { String.format(TR, "%.2f %s", it, item.unit) }),
                            a?.let { "özellik 0x%08X ×%s".format(it.id, it.scale) } ?: "eşleştirilmedi")
                    }
                    TextButton(onClick = { editing = if (editing == item.key) null else item.key; input = ""; result = null }) { Text(if (a == null) "Eşleştir" else "Değiştir") }
                }
                if (editing == item.key) Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(input, { input = it.replace(',', '.').filter { c -> c.isDigit() || c == '.' || c == '-' }.take(8) },
                            label = { Text("Araç ekranındaki ${item.unit}") }, enabled = !LocalDriveLock.current, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.width(220.dp))
                        OutlinedButton(enabled = !busy && input.toFloatOrNull() != null, onClick = {
                            busy = true
                            scope.launch {
                                result = withContext(Dispatchers.IO) { runCatching { Telemetry.find(ctx, input.toFloat()) }.getOrElse { "Hata: ${it.message}" to emptyList() } }
                                busy = false
                            }
                        }) { Text(if (busy) "Aranıyor…" else "Ara") }
                        if (a != null) TextButton(onClick = { Telemetry.assign(item.key, null); editing = null }) { Text("Kaldır") }
                    }
                    result?.let { (text, list) ->
                        Text(text, fontSize = 12.sp)
                        list.forEach { m ->
                            TextButton(onClick = { Telemetry.assign(item.key, Telemetry.Assign(m.id, m.scale)); editing = null }) {
                                Text("0x%08X kullan".format(m.id))
                            }
                        }
                        if (list.size > 1) Text("Birden çok eşleşme: değer değişince tekrar arayın, göstergeyle birlikte değişeni seçin.", fontSize = 12.sp)
                    }
                }
            }
            ValueRow("Arıza kodları", null, "desteklenmiyor: standart arayüz vermiyor; OBD ile okumak araç hattına teşhis isteği göndermeyi gerektirir, bu sürümde yok", ok = false)
            Text("TBOX/TSP verisi üretici kimlik bilgisi ve yetkisi ister; SkyView bunları kullanmaz.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Veri kaynağı doğrulama: değerler, kullanıcı aracın göstergesiyle karşılaştırıp onaylayana kadar CANLI sayılmaz.
 * Marka "Toy Vehicle" ise onay verilemez; değerler TEST olarak kalır.
 */
@Composable
private fun SourceCheckCard(v: VehicleRepo.Vehicle, st: DataStatus) {
    Section("Veri kaynağı: " + Layout.statusLabel(st)) {
        Text("Araç markası (INFO_MAKE): " + (v.make ?: "okunamadı"), fontSize = 14.sp)
        val note = when {
            VehicleRepo.simulated(v) -> "Kaynak test aracı olarak tanınıyor. Değerler TEST diye gösterilir; telefona gönderilmez, şarj ve enerji geçmişine yazılmaz."
            v.make == null -> "Marka okunamadığı için kaynak doğrulanamıyor; değerlerin yanında (?) görünür."
            VehicleRepo.verified(v.make) -> "Değerleri aracın göstergesiyle karşılaştırıp onayladınız."
            else -> "Batarya, menzil, hız ve toplam km değerlerini aracın kendi göstergesiyle karşılaştırın. Hepsi aynıysa onaylayın; onaya kadar değerlerin yanında (?) görünür."
        }
        Text(note, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (VehicleRepo.verified(v.make)) OutlinedButton(onClick = { VehicleRepo.setVerified(null) }) { Text("Onayı kaldır") }
        else if (v.make != null && v.status == "ok" && !VehicleRepo.simulated(v))
            FilledTonalButton(onClick = { VehicleRepo.setVerified(v.make) }) { Text("Göstergeyle karşılaştırdım, aynı") }
    }
}

/** Sensör teşhisi: ekran açıkken 3 saniyede bir, yalnızca okuyarak yenilenir */
@Composable
private fun SensorTable() {
    var rows by remember { mutableStateOf<List<SensorDiag.Row>>(emptyList()) }
    LaunchedEffect(Unit) { while (true) { rows = withContext(Dispatchers.IO) { runCatching { SensorDiag.snapshot() }.getOrDefault(emptyList()) }; delay(3000) } }
    Section("Sensör teşhisi (salt okunur)") {
        if (rows.isEmpty()) Text("Okunuyor…", fontSize = 13.sp)
        rows.forEach { r ->
            val now = android.os.SystemClock.elapsedRealtime()
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(r.def.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(Layout.statusLabel(r.status), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = statusColor(r.status))
                }
                val shown = r.value.value?.let { x -> r.def.convert(x) ?: "dönüştürülemedi" }
                val age = if (r.value.value == null) "okunamadı" else if ((now - r.value.timestamp) / 1000 <= 0) "şimdi" else "${(now - r.value.timestamp) / 1000} sn önce"
                Text("0x%08X · ham: %s · birim: %s · değer: %s".format(r.def.id, r.value.value ?: "yok", r.def.rawUnit, shown ?: "—"), fontSize = 13.sp)
                Text("Son okuma: $age · Kaynak: ${r.source}" + (r.error?.let { " · Hata: $it" } ?: ""), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ---------------- Enerji ----------------

@Composable
fun EnergyScreen() {
    val days by EnergyLog.days.collectAsState()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Section("Son 7 gün") {
            if (days.isEmpty()) Text("Henüz kayıt yok. Araçtan şarj yüzdesi okundukça her gün kaydedilir.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            val max = (days.take(7).maxOfOrNull { it.usedPct } ?: 0).coerceAtLeast(1)
            days.take(7).forEach { d ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(d.date.substring(5).replace('-', '.'), modifier = Modifier.width(70.dp))
                    Box(Modifier.weight(1f).height(18.dp)) {
                        Box(Modifier.fillMaxWidth(d.usedPct / max.toFloat()).height(18.dp).clip(RoundedCornerShape(6.dp)).background(SkyCyan))
                    }
                    Text("  %${d.usedPct} kullanıldı (≈${String.format(TR, "%.1f", d.usedPct * 0.86)} kWh)" +
                        (if (d.chargedPct > 0) " · +%${d.chargedPct} şarj" else "") + (d.km?.let { " · $it km" } ?: ""),
                        fontSize = 14.sp, modifier = Modifier.width(360.dp))
                }
            }
            Text("kWh, 86 kWh batarya varsayımıyla yaklaşıktır. Yüzde ve km araçtan okunan değerlerdir.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ParkLossCard()
        ChargeHistoryCard()
    }
}

// ---------------- Klima ----------------

/** Sağlayıcının sütun adlarından (araçta doğrulanmadı) ilgili ham değeri bulur */
private fun rawOf(raw: Map<String, String>, re: Regex): Pair<String, String>? =
    raw.entries.firstOrNull { re.containsMatchIn(it.key) }?.let { it.key to it.value }

@Composable
fun ClimateScreen() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { ClimateRepo.start(ctx) }
    val cl by ClimateRepo.state.collectAsState()
    fun send(c: CarCommand) { CarBridge.send(ctx, c) }
    fun t(v: Float?) = v?.let { String.format(TR, "%.1f °C", it) }
    val raw = cl?.raw ?: emptyMap()
    val recirc = rawOf(raw, Regex("(?i)cycle|circ|loop|inner"))
    val mode = rawOf(raw, Regex("(?i)blow|mode(?!l)|direction"))
    val seats = raw.filterKeys { Regex("(?i)seat").containsMatchIn(it) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalButton(onClick = { CarBridge.openClimate(ctx) }) { Text("Aracın kendi klima ekranını burada aç") }
        if (cl == null) Text("Klima verisi okunamadı (aracın klima sağlayıcısına erişilemiyor). Komutlar yine gönderilebilir; sonuç okunamaz.",
            color = SkyWarn)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Section("Sıcaklık") {
                    ValueRow("Kabin", t(cl?.inside), "klima sağlayıcısı")
                    ValueRow("Dış ortam", t(cl?.outside), "klima sağlayıcısı")
                    ValueRow("Ayarlanan", t(cl?.setTemp), "klima sağlayıcısı")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { send(CarCommand.TempStep(false)) }) { Text("Sıcaklık −") }
                        FilledTonalButton(onClick = { send(CarCommand.TempStep(true)) }) { Text("Sıcaklık +") }
                    }
                }
                Section("Fan ve hava") {
                    ValueRow("Klima", cl?.let { if (it.power) "açık" else "kapalı" }, "klima sağlayıcısı")
                    ValueRow("Soğutma (A/C)", cl?.let { if (it.compressor) "açık" else "kapalı" }, "kompresör")
                    ValueRow("Otomatik", cl?.let { if (it.auto) "açık" else "kapalı" }, "klima sağlayıcısı")
                    ValueRow("Fan seviyesi", cl?.fan?.toString(), "windlevel")
                    ValueRow("Sirkülasyon", recirc?.second, recirc?.first?.let { "ham sütun: $it (anlamı araçta doğrulanmadı)" } ?: "sütun bulunamadı")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { send(CarCommand.AcPower(cl?.power != true)) }) { Text(if (cl?.power == true) "Kapat" else "Aç") }
                        FilledTonalButton(onClick = { send(CarCommand.FanStep(false)) }) { Text("Fan −") }
                        FilledTonalButton(onClick = { send(CarCommand.FanStep(true)) }) { Text("Fan +") }
                        FilledTonalButton(onClick = { send(CarCommand.FreshAir) }) { Text("İç/dış hava") }
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Section("Hava yönü") {
                    AirflowAnim(on = cl?.power == true, fan = cl?.fan ?: 0, Modifier.fillMaxWidth().height(170.dp))
                    Text(mode?.let { "Yön kodu: ${it.first}=${it.second} (anlamı araçta doğrulanmadı)" } ?: "Hava yönü araçtan okunamıyor; animasyon yalnızca fan çalıştığını gösterir.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Section("Buğu çözme") {
                    ValueRow("Ön cam", cl?.let { if (it.frontDefrost) "açık" else "kapalı" }, "frontdefrosting")
                    ValueRow("Arka cam", cl?.let { if (it.rearDefrost) "açık" else "kapalı" }, "reardefrosting")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { send(CarCommand.FrontDefrost) }) { Text("Ön cam") }
                        FilledTonalButton(onClick = { send(CarCommand.RearDefrost) }) { Text("Arka cam") }
                    }
                }
                Section("Koltuklar") {
                    if (seats.isEmpty()) Text("Koltuk ısıtma/soğutma durumu okunamıyor; komut gönderilebilir, sonuç araç ekranından kontrol edilmeli.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    seats.forEach { (k, x) -> ValueRow(k, x, "ham değer") }
                    listOf(true to "Sürücü", false to "Yolcu").forEach { (drv, name) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(name, modifier = Modifier.width(70.dp))
                            OutlinedButton(onClick = { send(CarCommand.Seat(drv, true, 1)) }) { Text("Isıt") }
                            OutlinedButton(onClick = { send(CarCommand.Seat(drv, false, 1)) }) { Text("Soğut") }
                            OutlinedButton(onClick = { send(CarCommand.Seat(drv, true, 0)) }) { Text("Kapat") }
                        }
                    }
                }
            }
        }
        Section("Modlar") {
            CarMode.entries.forEach { mode ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(mode.title + " modu", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(mode.about, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilledTonalButton(onClick = { Modes.active = mode }) { Text("Aç") }
                }
            }
            Text("Modlar yalnızca araç dururken açık kalır. Köpek modu yok: klimanın çalışmayı sürdüreceği doğrulanmadan evcil hayvan araçta bırakılmamalı.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Fan çalışırken torpidodan kabine akan hava çizgileri; hız fan seviyesine bağlı */
@Composable
private fun AirflowAnim(on: Boolean, fan: Int, modifier: Modifier) {
    val dur = (2200 - fan.coerceIn(0, 8) * 200).coerceAtLeast(500)
    val t = rememberInfiniteTransition(label = "air")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(dur, easing = LinearEasing)), label = "p")
    Canvas(modifier) {
        val vent = Offset(size.width * 0.1f, size.height * 0.45f)
        // koltuk silüeti
        val seat = Color(0x55FFFFFF)
        drawLine(seat, Offset(size.width * 0.72f, size.height * 0.2f), Offset(size.width * 0.78f, size.height * 0.75f), 18f, StrokeCap.Round)
        drawLine(seat, Offset(size.width * 0.78f, size.height * 0.75f), Offset(size.width * 0.5f, size.height * 0.78f), 18f, StrokeCap.Round)
        drawCircle(seat, 16f, Offset(size.width * 0.7f, size.height * 0.12f))
        drawLine(Color(0x88FFFFFF), Offset(vent.x - 10f, vent.y - 20f), Offset(vent.x - 10f, vent.y + 20f), 8f, StrokeCap.Round)
        if (!on || fan <= 0) return@Canvas
        listOf(-0.18f, 0f, 0.18f).forEachIndexed { i, dy ->
            val ph = (p + i * 0.33f) % 1f
            val start = Offset(vent.x + ph * size.width * 0.5f, vent.y + dy * size.height + ph * dy * 40f)
            drawLine(SkyCyan.copy(alpha = 1f - ph), start, Offset(start.x + 40f, start.y), 6f, StrokeCap.Round)
        }
    }
}

// ---------------- Araç görünümü ----------------

@Composable
fun VehicleViewScreen() {
    val v by VehicleRepo.state.collectAsState()
    val tick = rememberTick()
    val st = remember(tick, v) { VehicleRepo.dataStatus(v) }
    val shows = Layout.showsValue(st)
    fun d(x: String?, field: String = "") = x?.takeIf { shows }?.let { Layout.displayValue(it, VehicleRepo.statusOf(v, field, st)) } ?: "okunamıyor"
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Skywell ET5", fontSize = 22.sp)
        Image(painterResource(R.drawable.car_side), "Skywell ET5", Modifier.fillMaxWidth(0.7f).height(300.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
            SocRing(v.socPct.takeIf { shows }, shows && (v.chargeKw ?: 0f) > 0.1f, Modifier.size(170.dp), shows && v.chargePortConnected == true, VehicleRepo.statusOf(v, "soc", st))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Menzil: " + d(v.rangeKm?.let { if (v.rangeEstimated) "≈$it km (tahmini)" else "$it km" }, "range"), fontSize = 20.sp)
                Text("Toplam: " + d(v.odometerKm?.let { "$it km" }, "km"), fontSize = 20.sp)
                Text("Dış sıcaklık: " + d(v.outsideC?.let { String.format(TR, "%.1f °C", it) }), fontSize = 20.sp)
                Text("Kapı / cam / bagaj durumu: okunamıyor (araç standart arayüzden vermiyor)", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text("Görsel SkyView'in kendi çizimidir (ET5'e benzer beyaz SUV). Lisanslı 3B ET5 modeli bulunmadığı için 3B model eklenmedi.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


/**
 * Vites eşleştirme: iki kaynağın ham değeri canlı gösterilir. Kullanıcı aracı P/R/N/D'ye alıp ilgili
 * düğmeye basınca o andaki ham değer o harfe bağlanır. Yalnızca kullanıcının doğruladığı değerler kullanılır.
 */
@Composable
private fun GearCalibration(shown: String?) {
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1000); tick++ } }
    var src by remember { mutableStateOf(com.arabaos.launcher.car.GearMap.source) }
    var note by remember { mutableStateOf<String?>(null) }
    val gm = com.arabaos.launcher.car.GearMap
    val tickNow = tick; if (tickNow < 0) return
    Section("Vites (PRND) eşleştirme") {
        Text("Ekranda: ${shown ?: "—"} · ${gm.lastReason}", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        listOf(gm.LEVEL to "Üretici vites 0x11400460" to gm.lvl, gm.CURRENT to "Gerçek vites 0x11400401" to gm.cur, gm.SELECTION to "Seçilen vites 0x11400400" to gm.sel).forEach { (p, raw) ->
            val (id, title) = p
            val c = gm.custom(id)
            Text("$title: ham ${raw.value ?: "yok"} (${raw.via}${raw.ageSec()?.let { ", $it sn önce" } ?: ""}) → ${gm.letter(id, raw.value) ?: "?"}" +
                if (c.isNotEmpty()) "  · eşleştirme: " + c.entries.joinToString { "${it.key}=${it.value}" } else if (id == gm.LEVEL) "  · 1=R 2=N 3=D 4=S 5=P" else "  · Android standardı",
                fontSize = 13.sp)
        }
        Text("PRND göstergesi üreticinin vites verisini (0x11400460) esas alır; diğer ikisi bu araçta hep P gösterebilir. Harf vites değişince değişmiyorsa üstteki ham değerin değişip değişmediğine bakın.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Hangi kaynak kullanılsın:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("lvl" to "Üretici", "sel" to "Seçilen vites", "cur" to "Gerçek vites", "auto" to "İkisi aynıysa").forEach { (k, t) ->
                if (src == k) FilledTonalButton(onClick = {}) { Text(t) } else OutlinedButton(onClick = { src = k; gm.source = k }) { Text(t) }
            }
        }
        Text("Eşleştirmek için: araç dururken frene basıp vitesi seçin, sonra aynı harfe dokunun. Seçili kaynağın o anki ham değeri kaydedilir (\"İkisi aynıysa\" seçiliyse iki kaynağınki de).",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("P", "R", "N", "D").forEach { g ->
                OutlinedButton(onClick = {
                    val ids = when (src) { "lvl" -> listOf(gm.LEVEL to gm.lvl); "cur" -> listOf(gm.CURRENT to gm.cur); "sel" -> listOf(gm.SELECTION to gm.sel); else -> listOf(gm.CURRENT to gm.cur, gm.SELECTION to gm.sel) }
                    val done = ids.mapNotNull { (id, r) -> r.value?.takeIf { (r.ageSec() ?: 99) <= 10 }?.let { gm.assign(id, it, g); "0x%08X=%d".format(id, it) } }
                    note = if (done.isEmpty()) "Son 10 sn içinde ham değer okunmadı; kaydedilmedi." else "$g kaydedildi: " + done.joinToString()
                }) { Text("Bu $g") }
            }
            TextButton(onClick = { gm.reset(); src = gm.source; note = "Eşleştirme silindi, üretici vites verisine dönüldü." }) { Text("Sıfırla") }
        }
        note?.let { Text(it, fontSize = 13.sp, color = SkyCyan) }
    }
}
