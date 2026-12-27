package com.arabaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.car.CarBridge
import com.arabaos.launcher.car.ClickHelper
import com.arabaos.launcher.car.ClimateRepo
import com.arabaos.launcher.car.VehicleRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun Card(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        content()
    }
}

/**
 * Menzil teşhisi: kullanıcı aracın göstergesindeki menzili yazar; aracın özellikleri arasında aynı değeri
 * taşıyan özellik aranır. Kullanıcı "Bunu kullan" derse menzil o özellikten okunur. Hiçbir değer sabit yazılmaz.
 */
@Composable
fun RangeDiagCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val veh by VehicleRepo.state.collectAsState()
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Pair<String, List<VehicleRepo.RangeMatch>>?>(null) }
    var chosen by remember { mutableStateOf(VehicleRepo.rangeProp) }
    Card("Menzil teşhisi") {
        Text(
            (if (VehicleRepo.simulated(veh)) "TEST VERİSİ (Toy Vehicle), gerçek araç verisi değil\n" else "") + "SkyView menzili: " + (veh.rangeKm?.let { if (veh.rangeEstimated) "≈$it km (şarjdan tahmini, gerçek menzil okunamadı)" else "$it km (araçtan)" } ?: "okunamadı") +
                (chosen?.let { "\nKullanılan özellik: 0x%08X (%s)".format(it.id, if (it.meters) "metre" else "km") } ?: "") +
                "\nVites: ${veh.gear ?: "okunamadı"} · ham ${VehicleRepo.lastGearRaw}" +
                "\nHam menzil (getEvRangeMeter): ${VehicleRepo.lastRangeRaw ?: "yok"} m · Kullanılan kaynak: ${veh.rangeDetail}" +
                "\nKaynak: ${if (veh.source == "adb") "ADB" else "android.car"} · " + (veh.available.firstOrNull { it.startsWith("menzil") } ?: "menzil okunamadı") +
                "\nADB: ${VehicleRepo.adbStatus} · son okuma ${VehicleRepo.ageSec(veh)} sn önce" + (if (VehicleRepo.stale(veh)) " (ESKİ VERİ)" else "") +
                "\nŞarj: " + when { (veh.chargeKw ?: 0f) > 0.1f -> "aktif, %.1f kW".format(veh.chargeKw); veh.chargePortConnected == true -> "kablo takılı, şarj yok/okunamıyor"; veh.chargePortConnected == false -> "kablo takılı değil"; else -> "okunamadı" } +
                "\nAkım/voltaj: aracın standart arayüzü vermiyor",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Aracın göstergesindeki menzili yazın; SkyView aracın verileri arasında aynı değeri arar (yalnızca okur).",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                input, { input = it.filter(Char::isDigit).take(4) }, label = { Text("Göstergedeki km") },
                enabled = !LocalDriveLock.current, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(200.dp),
            )
            OutlinedButton(enabled = !busy && input.isNotEmpty(), onClick = {
                val km = input.toIntOrNull() ?: return@OutlinedButton
                busy = true
                scope.launch {
                    result = withContext(Dispatchers.IO) { runCatching { VehicleRepo.findRange(ctx, km) }.getOrElse { "Hata: ${it.message}" to emptyList() } }
                    busy = false
                }
            }) { Text(if (busy) "Aranıyor…" else "Karşılaştır") }
            if (chosen != null) TextButton(onClick = { VehicleRepo.setRangeProp(ctx, null); chosen = null }) { Text("Seçimi kaldır") }
        }
        result?.let { (text, matches) ->
            Text(text, fontSize = 13.sp)
            matches.forEach { m ->
                TextButton(onClick = {
                    val rp = VehicleRepo.RangeProp(m.id, m.meters)
                    VehicleRepo.setRangeProp(ctx, rp); chosen = rp
                }) { Text("0x%08X özelliğini menzil için kullan".format(m.id)) }
            }
            if (matches.size > 1) Text("Birden çok eşleşme var: araç biraz yol aldıktan sonra tekrar karşılaştırın; değeri göstergeyle birlikte değişeni seçin.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Araç kontrollerinin gerçek durumu: çalışıyormuş gibi gösterilmez */
@Composable
fun ControlStatusCard() {
    val climate by ClimateRepo.state.collectAsState()
    val regen by ClimateRepo.regen.collectAsState()
    val off = !CarBridge.CONTROLS_ENABLED
    Card("Araç kontrolleri durumu") {
        fun line(name: String, state: String) = "$name: $state"
        val cmd = if (off) "komut gönderme kapalı (salt okunur sürüm)" else "aracın kendi ekranındaki düğmeye basılır"
        listOf(
            line("Bagaj aç/kapat", cmd),
            line("Klima okuma", if (climate != null) "çalışıyor (açık/kapalı, sıcaklık, fan okunuyor)" else "okunamadı"),
            line("Klima komutları (aç, kapat, sıcaklık, fan, buğu)", cmd),
            line("Koltuk ısıtma/soğutma, koltuk ayarı", cmd),
            line("Rejen okuma", regen?.takeIf { it != "okunamadı" }?.let { "çalışıyor ($it)" } ?: "okunamadı"),
            line("Rejen ayarı", cmd),
            line("Camlar", "desteklenmiyor (güvenlik: cam komutu gönderilmez)"),
            line("Tıklama yardımcısı (Erişilebilirlik)", if (ClickHelper.enabled) "açık" else "kapalı"),
        ).forEach { Text(it, fontSize = 14.sp) }
        val hist by CarBridge.history.collectAsState()
        Text("Son komutlar (araçtan doğrulanmadıysa \"başarılı\" yazılmaz):", fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        if (hist.isEmpty()) Text("Henüz komut yok", fontSize = 13.sp)
        hist.forEach { Text(it, fontSize = 13.sp) }
        ClickHelper.lastScreen.collectAsState().value?.let { Text("Düğme bulunamayan son ekran: $it", fontSize = 12.sp) }
    }
}
