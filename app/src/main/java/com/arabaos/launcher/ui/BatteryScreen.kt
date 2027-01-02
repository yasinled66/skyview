package com.arabaos.launcher.ui

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arabaos.launcher.car.*
import com.arabaos.launcher.net.SafeTime
import com.arabaos.launcher.telemetry.DashboardLayout
import com.arabaos.launcher.telemetry.DataStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.io.OutputStream

internal object BatteryValues {
    fun live(value: Float?, status: DataStatus, range: ClosedFloatingPointRange<Float>): Float? =
        value?.takeIf { status == DataStatus.LIVE && it.isFinite() && it in range }

    fun spread(low: Float?, high: Float?): Int? =
        if (low == null || high == null || low !in 0.1f..6f || high !in low..6f) null
        else Math.round((high - low) * 1000)

    fun shown(value: String?, status: DataStatus): String =
        if (status == DataStatus.LIVE) value ?: "—" else "—"
}

internal data class BatterySheet(val time: String, val rows: List<Pair<String, String>>) {
    fun write(output: OutputStream) {
        val pdf = PdfDocument()
        try {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
            val canvas = page.canvas
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val ink = 0xff122c44.toInt()
            val muted = 0xff50657a.toInt()
            val teal = 0xff067568.toInt()
            fun label(t: String, x: Int, y: Int, size: Float, color: Int, bold: Boolean = false, end: Boolean = false) {
                p.color = color
                p.textSize = size
                p.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                p.textAlign = if (end) Paint.Align.RIGHT else Paint.Align.LEFT
                canvas.drawText(t, x.toFloat(), y.toFloat(), p)
            }
            p.color = ink
            canvas.drawRect(0f, 0f, 595f, 116f, p)
            label("SKYVIEW    /    ARAÇ", 36, 37, 11f, 0xff78dfce.toInt(), true)
            label("Batarya durum raporu", 36, 82, 25f, -1, true)
            label(time, 559, 36, 12f, -1, end = true)
            label("ÖLÇÜMLER", 36, 158, 12f, teal, true)
            rows.forEachIndexed { i, (title, value) ->
                val y = 199 + i * 47
                label(title, 36, y, 14f, muted)
                label(value, 559, y, 16f, ink, true, true)
                p.color = 0xffdbe3e9.toInt()
                canvas.drawLine(36f, y+15f, 559f, y+15f, p)
            }
            label("Veri kapsamı", 36, 699, 15f, teal, true)
            label("Yalnızca güncel ve doğrulanmış kaynaklar kullanılır. Eksik alanlar çizgiyle gösterilir.", 36, 724, 11f, muted)
            label("Hücre farkı, en yüksek ve en düşük hücre gerilimlerinden hesaplanır.", 36, 744, 11f, muted)
            label("Bu özet servis ölçümü veya resmi batarya sağlığı (SoH) belgesi yerine geçmez.", 36, 764, 11f, muted)
            label("SkyView   •   Araçtan alınan anlık ölçümler", 36, 811, 11f, ink, true)
            pdf.finishPage(page)
            pdf.writeTo(output)
        } finally { pdf.close() }
    }
}

private fun batterySheet(v: VehicleRepo.Vehicle, st: DataStatus): BatterySheet {
    fun source(field: String, value: String?) = BatteryValues.shown(value, VehicleRepo.statusOf(v, field, st))
    fun reading(name: String, min: Float, max: Float) = BatteryValues.live(Telemetry.value(v, name), st, min..max)
    fun Float?.fmt(pattern: String) = this?.let { pattern.format(Locale("tr"), it) } ?: "—"
    val min = reading("cell_min", .1f, 6f)
    val max = reading("cell_max", .1f, 6f)
    val range = v.rangeKm?.takeIf { it >= 0 }?.let { (if (v.rangeEstimated) "≈" else "") + "$it km" }
    val time = if (SafeTime.systemWrong() && SafeTime.gpsNow() == null) "Saat doğrulanamadı"
        else java.text.SimpleDateFormat("dd.MM.yyyy   HH:mm", Locale("tr")).format(java.util.Date(SafeTime.now()))
    return BatterySheet(time, listOf(
        "Batarya doluluğu" to source("soc", v.socPct?.takeIf { it in 0..100 }?.let { "%$it" }),
        "Kalan menzil" to source("range", range),
        "Kilometre" to source("km", v.odometerKm?.takeIf { it >= 0 }?.let { "$it km" }),
        "Hücre gerilim farkı" to (BatteryValues.spread(min, max)?.let { "$it mV" } ?: "—"),
        "En düşük hücre" to min.fmt("%.3f V"),
        "En yüksek hücre" to max.fmt("%.3f V"),
        "İzolasyon direnci" to reading("iso", 0f, 1e7f).fmt("%.0f kΩ"),
        "12 V akü" to reading("lv12", 0f, 20f).fmt("%.1f V"),
        "Batarya sıcaklığı" to reading("bat_t", -50f, 100f).fmt("%.1f °C"),
        "Batarya gerilimi" to reading("hv_v", 0f, 1000f).fmt("%.1f V")
    ))
}

@Composable
internal fun BatteryScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val v by VehicleRepo.state.collectAsStateWithLifecycle()
    val st = vehicleStatus(v)
    val revision by Telemetry.version.collectAsStateWithLifecycle()
    val sheet = remember(v, st, revision) { batterySheet(v, st) }
    var pending by remember { mutableStateOf<BatterySheet?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val snapshot = pending
        pending = null
        if (uri != null && snapshot != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { requireNotNull(ctx.contentResolver.openOutputStream(uri, "wt")).use(snapshot::write) }.isSuccess
            }
            Toast.makeText(ctx, if (ok) "Rapor kaydedildi" else "PDF kaydedilemedi", Toast.LENGTH_LONG).show()
        }
    }
    val locked = LocalDriveLock.current
    val available = sheet.rows.count { it.second != "—" }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Batarya durum raporu", fontWeight = FontWeight.Bold, fontSize = 22.sp)
                Text("$available / ${sheet.rows.size} alan okunuyor", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton({
                pending = sheet
                runCatching { save.launch("SkyView-Batarya.pdf") }.onFailure {
                    pending = null
                    Toast.makeText(ctx, "Tablette dosya seçici bulunamadı.", Toast.LENGTH_LONG).show()
                }
            }, enabled = !locked && available > 0 && pending == null) { Text("PDF kaydet") }
        }
        Text(when {
            locked -> "PDF kaydetmek için park edin."
            available == 0 -> "Güncel ve doğrulanmış ölçüm yok. Telemetri bölümünden veri kaynağını kontrol edin."
            else -> "Çizgi görünen alanlar okunamadı veya doğrulanmadı. Bu rapor batarya sağlık puanı vermez."
        }, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LiveBmsPanel(locked)
        CellPanel()
        sheet.rows.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { (key, value) ->
                    Column(Modifier.weight(1f).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)).padding(14.dp)) {
                        Text(key, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        ServiceCellPanel(locked)
    }
}
