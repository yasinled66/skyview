package com.arabaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.car.CarBridge
import com.arabaos.launcher.car.CarCommand

/**
 * Alt araç kontrol çubuğu. Bölümler ekran genişliğine oranla bölünür (kaydırma yok);
 * düğmeler sığmazsa alt satıra geçer. Araç bağlantısı yokken her basışta
 * "komut gönderilmedi" uyarısı çıkar; değerler "—" görünür (uydurma değer gösterilmez).
 */
@Composable
fun ControlBar(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    fun send(c: CarCommand) { CarBridge.send(ctx, c) }
    androidx.compose.runtime.LaunchedEffect(Unit) { com.arabaos.launcher.car.ClimateRepo.start(ctx) }
    val cl by com.arabaos.launcher.car.ClimateRepo.state.collectAsState()
    fun t(v: Float?) = v?.let { String.format(java.util.Locale.US, "%.1f°", it) } ?: "—°"

    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Section("KLİMA", Icons.Filled.AcUnit, Modifier.weight(1.5f), live = cl != null) {
            cl?.let { Text((if (it.power) "Açık" else "Kapalı") + (if (it.auto) " · Oto" else "") + "  İç ${t(it.inside)}  Dış ${t(it.outside)}", fontSize = 12.sp, maxLines = 1) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Stepper(onMinus = { send(CarCommand.TempStep(up = false)) }, value = t(cl?.setTemp),
                    onPlus = { send(CarCommand.TempStep(up = true)) }, small = true)
                Icon(Icons.Filled.Air, "Fan", modifier = Modifier.size(16.dp))
                Stepper(onMinus = { send(CarCommand.FanStep(up = false)) }, value = cl?.fan?.toString() ?: "—",
                    onPlus = { send(CarCommand.FanStep(up = true)) }, small = true)
            }
            Pills {
                Pill("A/C Aç", compact = true) { send(CarCommand.AcPower(true)) }
                Pill("A/C Kapat", compact = true) { send(CarCommand.AcPower(false)) }
                Pill("Tümünü kapat", compact = true, tint = androidx.compose.ui.graphics.Color(0xFF757575)) { send(CarCommand.ClimateAllOff) }
            }
        }
        SeatAdjustSection(Modifier.weight(1.5f), ::send)
        Section("CAMLAR", Icons.Filled.Window, Modifier.weight(1.3f)) {
            Pills {
                Pill("Dış hava") { send(CarCommand.FreshAir) }
                Pill("Ön buğu", on = cl?.frontDefrost == true) { send(CarCommand.FrontDefrost) }
            }
            Pills { Pill("Arka cam ısıtma", on = cl?.rearDefrost == true) { send(CarCommand.RearDefrost) } }
        }
        SeatClimateSection(Modifier.weight(2.3f), ::send)
        Section("REJEN", Icons.Filled.Eco, Modifier.weight(1.3f)) {
            val rg by com.arabaos.launcher.car.ClimateRepo.regen.collectAsState()
            rg?.let { Text("araç: $it", fontSize = 10.sp, maxLines = 2, color = Muted) }
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { listOf(0, 25, 50, 75, 100).forEach { lvl -> Pill("$lvl", compact = true, tint = Green) { send(CarCommand.Regen(lvl)) } } }
        }
    }
}

private val Red = androidx.compose.ui.graphics.Color(0xFFE53935)
private val Blue = androidx.compose.ui.graphics.Color(0xFF1E88E5)
private val Green = androidx.compose.ui.graphics.Color(0xFF43A047)

/** Sürücü ve yolcu koltuk ısıtma (kırmızı) ve soğutma (mavi) tek bölümde */
@Composable
private fun SeatClimateSection(modifier: Modifier, send: (CarCommand) -> Unit) {
    Section("KOLTUK ISITMA / SOĞUTMA", Icons.Filled.EventSeat, modifier) {
        listOf(true to "Sürücü", false to "Yolcu").forEach { (driver, who) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(who, fontSize = 12.sp, maxLines = 1, color = Muted, modifier = Modifier.width(52.dp))
                Pill("🔥 Isıt", compact = true, tint = Red) { send(CarCommand.Seat(driver, true, 1)) }
                Pill("Kapat", compact = true) { send(CarCommand.Seat(driver, true, 0)) }
                Pill("❄ Soğut", compact = true, tint = Blue) { send(CarCommand.Seat(driver, false, 1)) }
                Pill("Kapat", compact = true) { send(CarCommand.Seat(driver, false, 0)) }
            }
        }
    }
}

@Composable
private fun Section(title: String, icon: ImageVector, modifier: Modifier, live: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Text(" $title", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            if (live) Text(" · canlı", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
            else if (!CarBridge.connected) Text(" · bağlı değil", fontSize = 10.sp, color = Muted, maxLines = 1)
        }
        content()
    }
}

/** Bir sıra düğme (sıralar elle bölünür ki bölüm yükseklikleri doğru ölçülsün) */
@Composable
private fun Pills(content: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)) { content() }
}

@Composable
private fun Stepper(onMinus: () -> Unit, value: String, onPlus: () -> Unit, small: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Round(Icons.Filled.Remove, onMinus, small)
        Text(value, fontSize = if (small) 17.sp else 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp))
        Round(Icons.Filled.Add, onPlus, small)
    }
}

@Composable
private fun Round(icon: ImageVector, onClick: () -> Unit, small: Boolean = false) {
    val s = if (small) 34.dp else 42.dp
    Icon(
        icon, null,
        modifier = Modifier
            .size(s)
            .clip(RoundedCornerShape(s / 2))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(s / 2))
            .clickable(onClick = onClick)
            .padding(if (small) 7.dp else 9.dp),
    )
}

@Composable
private fun Pill(label: String, on: Boolean = false, compact: Boolean = false, tint: androidx.compose.ui.graphics.Color? = null, onClick: () -> Unit) {
    Text(
        label,
        fontSize = if (compact) 12.sp else 13.sp,
        color = tint ?: androidx.compose.ui.graphics.Color.Unspecified,
        fontWeight = if (tint != null) androidx.compose.ui.text.font.FontWeight.SemiBold else null,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tint?.copy(alpha = 0.14f) ?: if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, tint ?: if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 7.dp else 9.dp, vertical = if (compact) 4.dp else 6.dp),
    )
}

/** Koltuk konumu: ileri/geri, yükseklik, sırt açısı (Sürücü/Yolcu seçilir) */
@Composable
private fun SeatAdjustSection(modifier: Modifier, send: (CarCommand) -> Unit) {
    var driver by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(true) }
    Section("KOLTUK AYARI", Icons.Filled.EventSeat, modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Pill("Sürücü", on = driver, compact = true) { driver = true }
            Pill("Yolcu", on = !driver, compact = true) { driver = false }
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        listOf(
            Triple(0, "Geri", "İleri"),
            Triple(1, "Aşağı", "Yukarı"),
            Triple(2, "Sırt geri", "Sırt öne"),
        ).forEach { (axis, a, b) ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Pill("◀ $a", compact = true) { send(CarCommand.SeatMove(driver, axis, false)) }
                Pill("$b ▶", compact = true) { send(CarCommand.SeatMove(driver, axis, true)) }
            }
        }
        }
        }
    }
}
