package com.arabaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.car.Maintenance
import com.arabaos.launcher.car.Park
import com.arabaos.launcher.car.ParkLoss
import com.arabaos.launcher.car.ParkTrack
import com.arabaos.launcher.car.VehicleRepo
import com.arabaos.launcher.telemetry.DriveSplit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TR = Locale("tr", "TR")

@Composable
private fun Card(title: String, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp); content() }

@Composable
private fun Note(text: String) = Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** Araç → Bakım: ne zaman yapılacağını kullanıcı yazar, kalan km araçtan okunan km ile hesaplanır */
@Composable
internal fun MaintenanceScreen() {
    val v by VehicleRepo.state.collectAsState()
    val items by Maintenance.items.collectAsState()
    val locked = LocalDriveLock.current
    val odo = DriveSplit.live(v.odometerKm, VehicleRepo.statusOf(v, "km", vehicleStatus(v)))
    var edit by remember { mutableStateOf<Maintenance.Item?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card("Bakım hatırlatmaları") {
            Text("Toplam km: " + (odo?.let { "$it km" } ?: "okunamıyor"), fontSize = 17.sp)
            Maintenance.due(items, odo, Maintenance.today()).forEach { d ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface)
                    .clickable(enabled = !locked) { edit = d.item }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(d.item.name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Note(listOfNotNull(d.item.km?.let { "$it km'de" }, d.item.day?.let(Maintenance::show)).joinToString(" veya "))
                    }
                    Text(d.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = when (d.level) {
                        Maintenance.Level.LATE -> SkyDanger; Maintenance.Level.SOON -> SkyWarn; else -> MaterialTheme.colorScheme.onSurface })
                }
            }
            val free = Maintenance.NAMES.filter { n -> items.none { it.name == n } }
            if (free.isNotEmpty()) Text("Hatırlatma ekle", fontSize = 15.sp)
            free.chunked(3).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.forEach { n -> FilledTonalButton(onClick = { edit = Maintenance.Item(n, null, null) }, enabled = !locked) { Text("+ $n", fontSize = 16.sp, maxLines = 1) } }
            } }
            Note(if (locked) "Yazmak için aracı durdurun." else "Km ve tarihi servis kitabınızdan yazın; SkyView aralık önermez. ${Maintenance.SOON_KM} km ya da ${Maintenance.SOON_DAYS} gün kala park ekranında hatırlatılır.")
        }
    }
    edit?.let { e -> if (!locked) MaintenanceEditor(e) { edit = null } }
}

@Composable
private fun MaintenanceEditor(item: Maintenance.Item, close: () -> Unit) {
    var km by remember(item) { mutableStateOf(item.km?.toString() ?: "") }
    var day by remember(item) { mutableStateOf(item.day?.let(Maintenance::show) ?: "") }
    val k = Maintenance.parseKm(km); val d = Maintenance.parseDay(day)
    val bad = km.isNotBlank() && k == null || day.isNotBlank() && d == null
    AlertDialog(onDismissRequest = close, title = { Text(item.name) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(km, { km = it.take(9) }, singleLine = true, label = { Text("Kaç km'de yapılacak") }, isError = km.isNotBlank() && k == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            OutlinedTextField(day, { day = it.take(10) }, singleLine = true, label = { Text("Son tarih (gün.ay.yıl)") }, isError = day.isNotBlank() && d == null)
            Note("Biri yeterli. İkisi de yazılırsa önce gelen hatırlatılır. Bakım yapılınca yeni km ve tarihi yazın.")
        }
    }, confirmButton = { TextButton(onClick = { Maintenance.save(Maintenance.Item(item.name, k, d)); close() }, enabled = !bad && (k != null || d != null)) { Text("Kaydet", fontSize = 17.sp) } },
        dismissButton = { Row {
            if (item.km != null || item.day != null) TextButton(onClick = { Maintenance.remove(item.name); close() }) { Text("Sil", fontSize = 17.sp, color = SkyDanger) }
            TextButton(onClick = close) { Text("Vazgeç", fontSize = 17.sp) }
        } })
}

/** Araç → Enerji: araç dururken eksilen yüzde */
@Composable
internal fun ParkLossCard() {
    val list by ParkLoss.list.collectAsState()
    val open by ParkLoss.open.collectAsState()
    val fmt = remember { SimpleDateFormat("d MMM HH:mm", TR) }
    @Composable fun line(p: Park, now: Boolean) = Row {
        Text((if (now) "Şu an parkta · " else "") + fmt.format(Date(p.start)) + " · " + length(p.hours), Modifier.weight(1f), fontWeight = if (now) FontWeight.Bold else FontWeight.Normal)
        Text("%${p.startSoc} → %${p.endSoc}" + (if (p.loss == 0) " · kayıp yok" else " · −%${p.loss}") + (p.perDay?.takeIf { p.loss > 0 }?.let { String.format(TR, " (günde ≈%%%.1f)", it) } ?: ""), fontWeight = FontWeight.SemiBold)
    }
    Card("Parktaki batarya kaybı") {
        val current = open?.takeIf { it.end - it.start >= ParkTrack.MIN_MS }
        current?.let { line(it, true) }
        list.take(7).forEach { line(it, false) }
        if (current == null && list.isEmpty()) Text("Henüz kayıt yok. Araç bir saatten uzun durunca park başındaki ve sonundaki yüzde burada görünür.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (list.isNotEmpty()) TextButton(onClick = { ParkLoss.clear() }) { Text("Kayıtları sil") }
        Note("Şarjda geçen süre sayılmaz. Araçta oturup klima çalıştırdıysanız o da kayba dahildir.")
    }
}

private fun length(h: Double): String = if (h >= 48) "${(h / 24).toInt()} gün ${(h % 24).toInt()} sa" else "${h.toInt()} sa"
