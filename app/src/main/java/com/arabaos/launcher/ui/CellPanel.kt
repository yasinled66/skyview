package com.arabaos.launcher.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arabaos.launcher.car.CellHistory
import com.arabaos.launcher.car.LiveCellBounds
import com.arabaos.launcher.car.VehicleRepo
import com.arabaos.launcher.car.Telemetry
import com.arabaos.launcher.car.CellSeries
import com.arabaos.launcher.car.ServiceCells
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter

private val dayLabel = DateTimeFormatter.ofPattern("dd.MM")

@Composable
internal fun CellPanel() {
    val readings by CellHistory.history.collectAsStateWithLifecycle()
    val v by VehicleRepo.state.collectAsStateWithLifecycle()
    val revision by Telemetry.version.collectAsStateWithLifecycle()
    val live = remember(v, revision) { LiveCellBounds.read(v) }
    var weekly by remember { mutableStateOf(false) }
    val today = CellHistory.today()
    val points = remember(readings, today, weekly) { today?.let { CellSeries.points(readings, it, weekly) }.orEmpty() }
    val peak = points.mapNotNull { it.second }.maxOrNull()
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(colors.surfaceVariant, RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Hücre gerilim farkı", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(live?.let { "Canlı min–maks: ${it.first}–${it.second} mV · fark ${it.second - it.first} mV" }
            ?: "Canlı min–maks okunamadı: iki ayrı doğrulanmış kaynak gerekli.", fontSize = 15.sp)
        Text("Tekil hücreler ayrı araç ölçümü bölümünde kaynak eşleştirmesi gerektirir. Servis dosyası canlı veri değildir.", fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!weekly, { weekly = false }, { Text("7 gün") })
            FilterChip(weekly, { weekly = true }, { Text("8 hafta") })
        }
        when {
            today == null -> Text("Tarih doğrulanamadı. Araç saatini veya GPS bağlantısını kontrol edin.")
            peak == null -> Text("Bu dönemde kayıt yok. Telemetri bölümünde en düşük ve en yüksek hücre gerilimlerini ayrı kaynaklarla eşleştirin.")
            else -> {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.Bottom) {
                    points.forEach { (date, value) ->
                        Column(Modifier.width(56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(value?.toString() ?: "—", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Box(Modifier.padding(vertical = 5.dp).width(20.dp)
                                .height(if (value == null) 0.dp else (3f + 80f * value / peak.coerceAtLeast(1)).dp)
                                .background(SkyCyan, RoundedCornerShape(5.dp)))
                            Text(date.format(dayLabel), fontSize = 13.sp)
                        }
                    }
                }
                Text(if (weekly) "Pazartesi başlayan haftalar • Kayıtlı günlerin ortalaması (mV)"
                     else "Her günün son kaydı (mV) • Çizgi görünen günlerde ölçüm yok.", fontSize = 13.sp)
            }
        }
        readings.lastOrNull()?.let {
            Text("Son kayıt  ${it.day.format(dayLabel)}   ·   ${it.low}–${it.high} mV   ·   ${it.delta} mV", fontSize = 15.sp)
            Text("Şarj ${it.soc?.let { n -> "%$n" } ?: "—"}   ·   Batarya ${it.temperature?.let { n -> "%.1f °C".format(n) } ?: "—"}", fontSize = 14.sp)
        }
        Text("Güncel ölçümlerden 15 dakikada bir örnek alınır. En fazla 90 günün son kaydı saklanır. Benzer şarj ve sıcaklık koşullarını karşılaştırın.", fontSize = 13.sp, color = colors.onSurfaceVariant)
    }
}

@Composable
internal fun ServiceCellPanel(locked: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<ServiceCells?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            report = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { input ->
                        val text = StringBuilder()
                        val buf = CharArray(1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            require(text.length + n <= 8192)
                            text.append(buf, 0, n)
                        }
                        ServiceCells.parse(text.toString())
                    }
                }.getOrNull()
            }
            busy = false
            message = if (report == null) "Dosya okunamadı. Tarih, sürüm ve 96 sıralı hücre değerini kontrol edin." else null
        }
    }
    Text("Servis ölçümü • 96 hücre", fontSize = 18.sp, fontWeight = FontWeight.Bold)
    Text("Bu bölüm yalnızca seçtiğiniz dosyayı gösterir. Canlı ölçümlere, geçmişe veya PDF’ye eklenmez. Ekrandan çıkınca silinir.", fontSize = 14.sp)
    OutlinedButton(enabled = !locked && !busy, onClick = {
        runCatching { load.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream")) }
            .onFailure { message = "Dosya seçici bulunamadı." }
    }) { Text(if (busy) "Okunuyor…" else "Ölçüm dosyası aç") }
    message?.let { Text(it, color = SkyWarn) }
    val data = report
    if (data == null) {
        Text("CSV • İlk satır YYYY-AA-GG;BMS_sürümü, ikinci satır cell;mV. Ardından 1’den 96’ya sırayla hücre numarası ve milivolt değerini noktalı virgülle ayırın. Sürüm bilinmiyorsa - yazın.", fontSize = 13.sp)
        return
    }
    val low = data.mv.min()
    val high = data.mv.max()
    Text("Dosyadaki BMS sürümü  ${data.bms ?: "—"}   ·   ${data.date}")
    Text("En düşük #${data.mv.indexOf(low)+1}  $low mV    En yüksek #${data.mv.indexOf(high)+1}  $high mV")
    Text("Fark ${high-low} mV • Mavi düşük, turuncu yüksek. Renkler yalnızca bu ölçüm içindeki dağılımı gösterir.")
    Column(Modifier.horizontalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        data.mv.chunked(8).forEachIndexed { row, values ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                values.forEachIndexed { col, value ->
                    val tone = if (high == low) Color(0xffb9dcd8) else lerp(Color(0xff89ccfa), Color(0xffffb880), (value-low).toFloat()/(high-low))
                    Column(Modifier.width(55.dp).background(tone, RoundedCornerShape(7.dp)).padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("#${row*8+col+1}", fontSize = 11.sp, color = Color(0xff1b3044))
                        Text("$value", fontSize = 14.sp, color = Color(0xff102034), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    Text("Hücre farkı tek başına dengelemenin çalıştığını veya arıza olduğunu göstermez.", fontSize = 13.sp)
}
