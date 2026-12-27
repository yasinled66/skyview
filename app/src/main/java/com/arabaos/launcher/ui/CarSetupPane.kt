package com.arabaos.launcher.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.BuildConfig
import com.arabaos.launcher.car.Adb
import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.net.ClockSet
import com.arabaos.launcher.telemetry.WifiQr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
private fun SetupNote(t: String) = Text(t, fontSize = 13.sp)

@Composable
private fun ValueStepper(label: String, value: String, minus: () -> Unit, plus: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, fontSize = 15.sp, modifier = Modifier.weight(1f))
        FilledTonalButton(onClick = minus) { Text("−", fontSize = 20.sp) }
        Text(value, fontSize = 17.sp, maxLines = 1)
        FilledTonalButton(onClick = plus) { Text("+", fontSize = 20.sp) }
    }
}

/** Saat dilimi (UTC) ve elle tarih/saat ayarı */
@Composable
internal fun ClockSection() {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var now by remember { mutableStateOf(ZonedDateTime.now(ZoneId.systemDefault())) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    var offset by remember { mutableStateOf(ZonedDateTime.now().offset.totalSeconds / 3600) }
    var manual by remember { mutableStateOf<LocalDateTime?>(null) }
    LaunchedEffect(Unit) { while (true) { now = ZonedDateTime.now(ZoneId.systemDefault()); delay(1000) } }

    fun apply(action: ((String) -> String?) -> String) {
        busy = true; result = "Çalışıyor…"
        scope.launch {
            result = withContext(Dispatchers.IO) { action { (Adb.shell(c, it) as? Adb.R.Out)?.text } }
            busy = false
        }
    }

    SetSection("Saat ve tarih") {
        InfoLine("Şu an", now.format(DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale("tr"))))
        InfoLine("Saat dilimi", now.zone.id + " (" + ClockSet.label(now.offset.totalSeconds / 3600) + ")")
        FilledTonalButton(onClick = { apply { ClockSet.setZone(ClockSet.TURKEY, it) } }, enabled = !busy) { Text("Türkiye saati (UTC+3)") }
        ValueStepper("Başka dilim", ClockSet.label(offset), { offset = (offset - 1).coerceAtLeast(-12) }, { offset = (offset + 1).coerceAtMost(14) })
        FilledTonalButton(onClick = { val id = ClockSet.zoneFor(offset); apply { ClockSet.setZone(id, it) } }, enabled = !busy) { Text("Bu dilimi uygula") }
        val m = manual
        if (m == null) TextButton(onClick = { manual = LocalDateTime.now().withSecond(0).withNano(0) }) { Text("Tarih ve saati elle ayarla") }
        else {
            ValueStepper("Gün", m.dayOfMonth.toString(), { manual = m.minusDays(1) }, { manual = m.plusDays(1) })
            ValueStepper("Ay", m.monthValue.toString(), { manual = m.minusMonths(1) }, { manual = m.plusMonths(1) })
            ValueStepper("Yıl", m.year.toString(), { manual = m.minusYears(1) }, { manual = m.plusYears(1) })
            ValueStepper("Saat", "%02d".format(m.hour), { manual = m.minusHours(1) }, { manual = m.plusHours(1) })
            ValueStepper("Dakika", "%02d".format(m.minute), { manual = m.minusMinutes(1) }, { manual = m.plusMinutes(1) })
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(enabled = !busy, onClick = {
                    val target = m.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    apply { ClockSet.setTime(target, BuildConfig.BUILD_TIME, it) }
                }) { Text("Saati uygula") }
                TextButton(onClick = { manual = null }) { Text("Vazgeç") }
            }
        }
        if (result.isNotEmpty()) SetupNote(result)
        ClockFixSwitch()
        SetupNote("Dilim ve saat değiştirmek için aracın ADB bağlantısı gerekir. Araç kendi saatini sonradan geri yazabilir.")
    }
}

/** Alt çubuk: yalnızca SkyView ekrandayken gizlenir, sistem ayarı değiştirilmez */
@Composable
internal fun BarsSection() {
    SetSection("Sistem çubukları") {
        Row(Modifier.fillMaxWidth().clickable { SkyPrefs.saveHideNav(!SkyPrefs.hideNav) }, verticalAlignment = Alignment.CenterVertically) {
            Text("Alt çubuğu da gizle (tam ekran)", fontSize = 15.sp, modifier = Modifier.weight(1f))
            Switch(SkyPrefs.hideNav, { SkyPrefs.saveHideNav(it) })
        }
        SetupNote("Üst çubuk zaten gizli. Açarsanız aracın alt klima çubuğu da gizlenir; kenardan kaydırınca kısa süre görünür. Android kaydırmayı tamamen engellemeye izin vermiyor.")
    }
}

private fun openHotspot(c: Context) {
    val intents = listOf(
        Intent().setClassName("com.android.settings", "com.android.settings.TetherSettings"),
        Intent().setClassName("com.android.settings", "com.android.settings.Settings\$TetherSettingsActivity"),
        Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS),
    )
    val opened = intents.any { runCatching { c.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
    if (!opened) Toast.makeText(c, "Hotspot ekranı bu araçta açılamadı", Toast.LENGTH_LONG).show()
}

/** Yolcular için hotspot QR'ı. Ad ve parola aracın ekranından bakılıp bir kez yazılır; yalnızca bu cihazda durur */
@Composable
internal fun HotspotSection() {
    val c = LocalContext.current
    var ssid by remember { mutableStateOf(Prefs.getString("hotspot_ssid") ?: "") }
    var pass by remember { mutableStateOf(Prefs.getString("hotspot_pass") ?: "") }
    var show by remember { mutableStateOf(false) }
    var qr by remember { mutableStateOf(false) }
    SetSection("Hotspot (yolcular için)") {
        FilledTonalButton(onClick = { openHotspot(c) }) { Text("Aracın hotspot ayarını aç") }
        SetupNote("Hotspot'u aracın ekranından açın, oradaki ağ adı ve parolayı buraya yazın. Araçta hotspot yoksa bu bölüm işe yaramaz.")
        OutlinedTextField(ssid, { ssid = it.take(32); Prefs.putString("hotspot_ssid", ssid) }, label = { Text("Ağ adı") },
            enabled = !LocalDriveLock.current, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(pass, { pass = it.take(64); Prefs.putString("hotspot_pass", pass) }, label = { Text("Parola (açık ağsa boş)") },
            enabled = !LocalDriveLock.current, singleLine = true, modifier = Modifier.fillMaxWidth(),
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation())
        TextButton(onClick = { show = !show }) { Text(if (show) "Parolayı gizle" else "Parolayı göster") }
        val text = WifiQr.text(ssid, pass)
        FilledTonalButton(onClick = { qr = !qr }, enabled = text != null) { Text(if (qr) "QR'ı kapat" else "QR göster") }
        if (qr && text != null) {
            val image = remember(text) { qrBitmap(text) }
            Image(image, "Hotspot QR kodu", Modifier.size(260.dp))
            SetupNote("Yolcu telefonunun kamerasıyla okutun. QR parolayı içerir.")
        } else if (text == null && ssid.isNotBlank()) SetupNote("Parola en az 8 karakter olmalı.")
    }
}
