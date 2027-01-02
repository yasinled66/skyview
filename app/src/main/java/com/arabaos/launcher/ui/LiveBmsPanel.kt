package com.arabaos.launcher.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arabaos.launcher.car.BmsCellMap
import com.arabaos.launcher.car.CellSource
import com.arabaos.launcher.car.VehicleRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Read a verified map on demand while parked; no writes, ADB commands or automatic scans. */
@Composable
internal fun LiveBmsPanel(locked: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val v by VehicleRepo.state.collectAsStateWithLifecycle()
    var mapping by remember { mutableStateOf<List<CellSource>>(emptyList()) }
    var values by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var startedAt by remember { mutableLongStateOf(-1) }
    var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    val allowed = !locked && BmsCellMap.canRead(VehicleRepo.dataStatus(v), v.gear, v.speedKmh)
    LaunchedEffect(Unit) {
        while (isActive) { now = android.os.SystemClock.elapsedRealtime(); delay(1000) }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true; values = emptyMap(); startedAt = -1
            val read = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                        val out = StringBuilder()
                        val buf = CharArray(1024)
                        while (true) {
                            val n = reader.read(buf)
                            if (n < 0) break
                            require(out.length + n <= 8192)
                            out.append(buf, 0, n)
                        }
                        BmsCellMap.parse(out.toString())
                    }
                }.getOrNull()
            }
            mapping = read.orEmpty()
            note = if (read == null) "Eşleştirme dosyası geçersiz." else "${read.size}/96 kaynak yüklendi. Yalnızca doğruladığınız eşleştirmeyi kullanın."
            busy = false
        }
    }
    val age = now - startedAt
    val shown = values.mapNotNull { (i, n) -> BmsCellMap.visible(n, age, allowed)?.let { i to it } }.toMap()
    val low = shown.minByOrNull { it.value }
    val high = shown.maxByOrNull { it.value }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(colors.surfaceVariant, RoundedCornerShape(18.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("96 hücre • araç ölçümü", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("${shown.size}/96 güncel · ${mapping.size}/96 eşleştirilmiş", fontSize = 14.sp)
            }
            OutlinedButton(enabled = !locked && !busy, onClick = {
                runCatching { picker.launch(arrayOf("text/*", "application/csv", "application/octet-stream")) }
                    .onFailure { note = "Dosya seçici bulunamadı." }
            }) { Text("Kaynak eşleştir") }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(enabled = allowed && !busy && mapping.isNotEmpty(), onClick = {
                scope.launch {
                    busy = true; values = emptyMap()
                    val at = android.os.SystemClock.elapsedRealtime()
                    val sources = mapping
                    val result = withContext(Dispatchers.IO) {
                        val ids = VehicleRepo.declaredPropertyIds()
                        val out = linkedMapOf<Int, Int>()
                        for (source in sources) {
                            val current = VehicleRepo.state.value
                            val elapsed = android.os.SystemClock.elapsedRealtime() - at
                            if (!isActive || elapsed !in 0L..15_000L ||
                                !BmsCellMap.canRead(VehicleRepo.dataStatus(current), current.gear, current.speedKmh)) break
                            if (source.propertyId !in ids) continue
                            val raw = runCatching { VehicleRepo.backend.read(source.propertyId, source.areaId) }.getOrNull()
                            BmsCellMap.value(raw, source.millivolts)?.let { out[source.cell] = it }
                        }
                        out.toMap()
                    }
                    values = result; startedAt = at; now = android.os.SystemClock.elapsedRealtime()
                    note = if (result.isEmpty()) "Güncel değer okunamadı; izin, kaynak ve park durumunu kontrol edin." else "Okuma tamamlandı: ${result.size} hücre. 20 saniye sonra gizlenir."
                    busy = false
                }
            }) { Text(if (busy) "Bekleyin…" else "Ölçümü oku") }
        }
        Text(if (allowed) "Salt okunur · park hâlinde elle ölçüm" else "Okuma için doğrulanmış araç, P vites ve 0 km/sa gerekir.", fontSize = 13.sp)
        if (low != null && high != null) Text("Okunanlar · Min #${low.key}: ${low.value} mV    Maks #${high.key}: ${high.value} mV    Fark: ${high.value - low.value} mV",
            fontSize = 15.sp, fontWeight = FontWeight.Medium)
        else Text("Min / Maks / Fark: —", fontSize = 15.sp)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = if (maxWidth >= 740.dp) 12 else 8
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                (1..96).chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        row.forEach { i ->
                            val n = shown[i]
                            val tint = when {
                                n == null -> colors.surface
                                i == low?.key && i == high?.key -> colors.primaryContainer
                                i == low?.key -> colors.secondaryContainer
                                i == high?.key -> colors.tertiaryContainer
                                else -> colors.surface
                            }
                            Column(Modifier.weight(1f).background(tint, RoundedCornerShape(8.dp)).padding(vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("#$i", fontSize = 11.sp, color = colors.onSurfaceVariant)
                                Text(n?.toString() ?: "—", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
        note?.let { Text(it, fontSize = 13.sp) }
        Text("CSV başlığı: cell;propertyId;areaId;unit. Birimler V veya mV. Kaynaklar yalnızca araçta doğrulanan ayrı sensörlerden seçilir. Servis dosyası burada kullanılmaz.", fontSize = 12.sp, color = colors.onSurfaceVariant)
    }
}
