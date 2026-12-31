package com.arabaos.launcher.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.arabaos.launcher.data.Favorites
import com.arabaos.launcher.drive.Navigator
import com.arabaos.launcher.info.Place
import com.arabaos.launcher.info.PlaceSearch
import kotlinx.coroutines.launch

/** İçerideki Yandex'in üstündeki "Nereye?": hedef SkyView'un klavyesiyle aranır ya da kayıtlı yerlerden seçilir, rota Yandex'te açılır */
@Composable
internal fun TargetButton() {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text("Nereye?", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
    if (open) TargetDialog { open = false }
}

/** [chosen] verilirse hedef bellidir; pencere doğrudan o hedefe şarj durağı arar */
@Composable
internal fun TargetDialog(chosen: Place? = null, close: () -> Unit) {
    val ctx = LocalContext.current
    val locked = LocalDriveLock.current
    val scope = rememberCoroutineScope()
    val saved by Favorites.list.collectAsState()
    val recent by Favorites.recent.collectAsState()
    var typed by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Place>>(emptyList()) }
    var note by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var withStop by remember { mutableStateOf(chosen != null) }
    var stops by remember { mutableStateOf<List<Navigator.Route>>(emptyList()) }
    var target by remember { mutableStateOf<Place?>(null) }
    val (soc, range) = liveRange()
    fun go(name: String, lat: Double, lon: Double, via: com.arabaos.launcher.drive.Station? = null) { close(); openExternalRoute(ctx, name, lat, lon, preferredYandex(ctx), via) }
    fun pick(name: String, lat: Double, lon: Double) {
        if (!withStop) { go(name, lat, lon); return }
        if (busy) return
        busy = true; stops = emptyList(); target = Place(name, lat, lon); note = "Yol üstündeki şarj istasyonları aranıyor…"
        scope.launch {
            runCatching { Navigator.chargeRoutes(lat, lon, soc, range) }
                .onSuccess { stops = it; note = Navigator.CHARGE_NOTE }
                .onFailure { note = Navigator.chargeError(it) }
            busy = false
        }
    }
    fun search() {
        val q = typed.trim()
        if (q.length < 2 || busy) return
        busy = true; note = null; found = emptyList(); stops = emptyList(); target = null
        scope.launch {
            runCatching { PlaceSearch.search(q) }
                .onSuccess { found = it; if (it.isEmpty()) note = "Sonuç bulunamadı." }
                .onFailure { note = "Arama yapılamadı. İnterneti kontrol edin." }
            busy = false
        }
    }
    LaunchedEffect(Unit) { chosen?.let { pick(it.name, it.lat, it.lon) } }
    Dialog(onDismissRequest = close) {
        Column(Modifier.widthIn(max = 640.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Nereye?", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (locked) Text("Adres yazmak için aracı durdurun. Kayıtlı yerler seçilebilir.", fontSize = 15.sp)
            else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(typed, { typed = it }, singleLine = true, modifier = Modifier.weight(1f), placeholder = { Text("Yer veya adres") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { search() }))
                Button(onClick = { search() }, enabled = !busy) { Text(if (busy) "Aranıyor" else "Ara", fontSize = 17.sp) }
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(enabled = !busy) { withStop = !withStop; stops = emptyList(); target = null; note = null }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(withStop, null, Modifier.padding(10.dp))
                Text("⚡ Yolda şarj durağı ekle", fontSize = 17.sp)
            }
            note?.let { Text(it, fontSize = 15.sp, color = if (busy || stops.isNotEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else SkyDanger) }
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val to = target
                if (to != null && stops.isNotEmpty()) stops.forEach { r ->
                    Target("⚡ ${r.stop?.label}\n${Navigator.km(r.stop?.atM ?: 0.0)} sonra · toplam ${Navigator.km(r.distanceM)}" +
                        if (com.arabaos.launcher.drive.ChargeStop.oneIsEnough(soc, range, r.afterStopM) == false) " · tek durak yetmeyebilir" else "") { go(to.name, to.lat, to.lon, r.stop) }
                } else if (!locked) found.forEach { p -> Target(p.name) { pick(p.name, p.lat, p.lon) } }
                if (stops.isEmpty() && (found.isEmpty() || locked)) {
                    saved.forEach { f -> Target(f.label + " · " + f.name) { pick(f.name, f.lat, f.lon) } }
                    recent.forEach { f -> Target("Son · " + f.name) { pick(f.name, f.lat, f.lon) } }
                    if (saved.isEmpty() && recent.isEmpty()) Text("Kayıtlı yer yok.", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TextButton(onClick = close) { Text("Kapat", fontSize = 17.sp) }
        }
    }
}

@Composable
private fun Target(text: String, click: () -> Unit) = Text(text, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = click).padding(14.dp))

private fun locates(c: Context, pkg: String) = c.packageManager.checkPermission(Manifest.permission.ACCESS_FINE_LOCATION, pkg) == PackageManager.PERMISSION_GRANTED

/** Konum izni olmayan harita uygulaması yeri ve rotayı gösteremez; izin yalnızca Android'in kendi ekranında verilir */
@Composable
internal fun LocationHint(pkg: String) {
    val ctx = LocalContext.current
    var ok by remember(pkg) { mutableStateOf(locates(ctx, pkg)) }
    LaunchedEffect(pkg) { while (!ok) { kotlinx.coroutines.delay(3000); ok = locates(ctx, pkg) } }
    if (ok || !pkg.startsWith("ru.yandex.")) return
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Yandex'in konum izni yok; yerinizi ve rotayı gösteremez.", fontSize = 15.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = {
            runCatching { ctx.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }) { Text("İzin ver", fontSize = 17.sp) }
    }
}
