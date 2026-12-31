package com.arabaos.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arabaos.launcher.car.CarBridge
import com.arabaos.launcher.car.CarCommand
import com.arabaos.launcher.car.ClimateRepo
import java.util.Locale

private val tr = Locale("tr")

/**
 * Sade görünümün klima ekranı. Renkli düğme yalnızca araçtan "açık" okunduysa yanar.
 * Koltuğun durumu araçtan okunamadığı için koltuk düğmeleri durum göstermez.
 */
@Composable
internal fun ClimatePanel() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { ClimateRepo.start(ctx) }
    val c by ClimateRepo.state.collectAsStateWithLifecycle()
    fun send(command: CarCommand) { CarBridge.send(ctx, command) }
    val temp = c?.setTemp?.takeIf { it in 5f..45f }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val gap = Arrangement.spacedBy(8.dp)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Klima", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            val on = c?.power
            SkyTile(when (on) { true -> "Açık"; false -> "Kapalı"; null -> "Aç" }, icon = Icons.Filled.PowerSettingsNew, on = on == true) { send(CarCommand.AcPower(on != true)) }
        }
        if (c == null) Text("Klima verisi okunamadı. Komut gönderilebilir, sonucu aracın ekranından kontrol edin.", fontSize = 15.sp, color = SkyWarn)
        Row(verticalAlignment = Alignment.CenterVertically) {
            SkyKey(Icons.Filled.Remove, "Sıcaklığı azalt", 76.dp) { send(CarCommand.TempStep(false)) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(temp?.let { "%.1f°".format(tr, it) } ?: "—", fontSize = 68.sp, lineHeight = 70.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                val around = listOfNotNull(c?.inside?.let { "İçerisi %.1f°".format(tr, it) }, c?.outside?.let { "Dışarısı %.1f°".format(tr, it) })
                if (around.isNotEmpty()) Text(around.joinToString(" · "), fontSize = 15.sp, color = muted, maxLines = 1)
            }
            SkyKey(Icons.Filled.Add, "Sıcaklığı artır", 76.dp) { send(CarCommand.TempStep(true)) }
        }
        val fan = c?.fan
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkyKey(Icons.Filled.Remove, "Fanı azalt", 56.dp) { send(CarCommand.FanStep(false)) }
            Column(Modifier.weight(1f), verticalArrangement = gap) {
                Text(if (fan == null) "Fan —" else "Fan $fan", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(maxOf(FAN_STEPS, fan ?: 0)) { i ->
                        Box(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(if (i < (fan ?: 0)) SkyCyan else MaterialTheme.colorScheme.surfaceVariant))
                    }
                }
            }
            SkyKey(Icons.Filled.Add, "Fanı artır", 56.dp) { send(CarCommand.FanStep(true)) }
        }
        Row(horizontalArrangement = gap) {
            SkyTile("Ön buğu", Modifier.weight(1f), on = c?.frontDefrost == true) { send(CarCommand.FrontDefrost) }
            SkyTile("Arka cam", Modifier.weight(1f), on = c?.rearDefrost == true) { send(CarCommand.RearDefrost) }
            SkyTile("İç/dış hava", Modifier.weight(1f)) { send(CarCommand.FreshAir) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SeatKeys("Sürücü", true, Modifier.weight(1f), ::send)
            val top = remember(SkyPrefs.carModel) { VehicleArt.bitmap(ctx, SkyPrefs.carModel, true).asImageBitmap() }
            Image(top, null, Modifier.height(180.dp).width(92.dp))
            SeatKeys("Yolcu", false, Modifier.weight(1f), ::send)
        }
        Row(horizontalArrangement = gap) {
            SkyTile("Koltuk konumu", Modifier.weight(1f), Icons.Filled.EventSeat) { CarBridge.openSeat(ctx) }
            SkyTile("Aracın klima ekranı", Modifier.weight(1f), Icons.Filled.OpenInNew) { CarBridge.openClimate(ctx) }
        }
        Text("Modlar", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = gap) {
            CarMode.entries.forEach { mode -> SkyTile(mode.title, Modifier.weight(1f)) { Modes.active = mode } }
        }
        Text("Modlar yalnızca araç dururken açık kalır. Klimanın çalışmayı sürdüreceği doğrulanmadı; araçta evcil hayvan bırakmayın.",
            fontSize = 14.sp, lineHeight = 18.sp, color = muted)
    }
}

private const val FAN_STEPS = 7

@Composable
private fun SeatKeys(name: String, driver: Boolean, modifier: Modifier, send: (CarCommand) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        listOf(true to "Isıt", false to "Soğut").forEach { (heat, label) ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SkyTile(label, Modifier.weight(1f)) { send(CarCommand.Seat(driver, heat, 1)) }
                SkyKey(Icons.Filled.Close, "$name: ${if (heat) "ısıtmayı" else "soğutmayı"} kapat", 56.dp) { send(CarCommand.Seat(driver, heat, 0)) }
            }
        }
    }
}
