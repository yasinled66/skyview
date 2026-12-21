package com.arabaos.launcher.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.car.CarBridge
import com.arabaos.launcher.car.CarDeepProbe
import com.arabaos.launcher.car.CarProbe
import com.arabaos.launcher.car.ScanShare
import kotlinx.coroutines.launch

@Composable
fun CarScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<String?>(null) }
    // Her rapor araçta bir dosyaya da yazılır: Bugjaeger ile "cat" komutuyla okunabilir
    androidx.compose.runtime.LaunchedEffect(report) {
        val r = report ?: return@LaunchedEffect
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { java.io.File(context.getExternalFilesDir(null), "son-rapor.txt").writeText(r) }
        }
    }
    val clickSeen by com.arabaos.launcher.car.ClickHelper.screenText.collectAsState()
    androidx.compose.runtime.LaunchedEffect(clickSeen) { clickSeen?.let { report = it } }
    var summary by remember { mutableStateOf<List<String>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var shareUrls by remember { mutableStateOf<List<String>?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    // Canlı teşhis: açıkken 3 sn'de bir aracın kütüphanesinden yeniden okur (yalnızca okuma)
    var live by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(live) {
        while (live) {
            val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.arabaos.launcher.car.LiveDiag.run(context)
            }
            summary = r.checks.map { (if (it.ok == true) "✓ " else if (it.ok == false) "✗ " else "? ") + it.name + ": " + it.detail }
            report = com.arabaos.launcher.car.LiveDiag.text(r)
            val files = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { com.arabaos.launcher.car.LiveDiag.save(context, r) }.getOrElse { listOf("kaydedilemedi: " + com.arabaos.launcher.car.LiveDiag.why(it)) }
            }
            info = "Kaydedildi: " + files.joinToString("  ") + " · Telefona aktar ile TXT gönderilir; JSON için adresin sonuna /json ekleyin"
            com.arabaos.launcher.car.ScanShare.json = com.arabaos.launcher.car.LiveDiag.json(r)
            com.arabaos.launcher.car.ScanShare.text = report ?: ""
            kotlinx.coroutines.delay(3_000)
        }
    }

    // Ekrandan çıkınca telefona aktarma sayfası kapansın
    DisposableEffect(Unit) { onDispose { ScanShare.stop() } }

    fun deepScan() {
        busy = true
        scope.launch {
            val basic = CarProbe.run(context)
            val deep = CarDeepProbe.run(context)
            summary = deep.summary
            report = buildString {
                appendLine("SkyView araç taraması")
                basic.lines.forEach { (k, v) -> appendLine("$k: $v") }
                appendLine()
                appendLine("== Özet ==")
                deep.summary.forEach { appendLine(it) }
                appendLine()
                append(deep.details)
                appendLine()
                appendLine("== Araçla ilgili paketler (${basic.carPackages.size}) ==")
                basic.carPackages.forEach { appendLine("  $it") }
            }
            shareUrls = null
            busy = false
        }
    }

    // Araç izinlerinden onay isteyenleri sor, sonra tara (sistem tanımadıklarını sessizce reddeder)
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { deepScan() }
    val permLiveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { live = true }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Araç", fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            val upd by com.arabaos.launcher.update.Updater.state.collectAsState()
            Text(
                "SkyView ${com.arabaos.launcher.update.Updater.currentVersion}" + when (upd) {
                    is com.arabaos.launcher.update.Updater.State.Checking -> " · denetleniyor…"
                    is com.arabaos.launcher.update.Updater.State.UpToDate -> " · güncel"
                    else -> ""
                },
                color = Muted,
            )
            OutlinedButton(onClick = { scope.launch { com.arabaos.launcher.update.Updater.check() } }) {
                Text("Güncellemeleri denetle")
            }
        }
        // Güncelleme durumu (yenilikler, indirme yüzdesi, hatalar) burada da görünür
        UpdateBanner(autoCheck = false)
        PhoneLinkCard()
        ChargeHistoryCard()
        RangeDiagCard()
        ControlStatusCard()
        Text(
            if (CarBridge.connected) "Araç bağlantısı kuruldu."
            else "Araç kontrolleri henüz bağlı değil. Derin tarama, aracın sisteminin hangi bilgileri " +
                "ve kontrolleri açtığını bulur. Hiçbir komut göndermez, sadece okur.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = {
                if (!live) permLiveLauncher.launch(com.arabaos.launcher.car.LiveDiag.PERMS.take(2).toTypedArray()) else live = false
            }) { Text(if (live) "⏹ Canlı teşhisi durdur" else "Canlı teşhis") }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(enabled = !busy, onClick = {
                permLauncher.launch(CarDeepProbe.CAR_PERMISSIONS.toTypedArray())
            }) { Text(if (busy) "Taranıyor…" else "Derin tarama yap") }
            OutlinedButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    report = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        com.arabaos.launcher.car.VendorProbe.commands(context)
                    }
                    summary = listOf("Komut taraması bitti. \"Telefona aktar\" ile gönderin.")
                    shareUrls = null; busy = false
                }
            }) { Text("Komut taraması") }
            OutlinedButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    report = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        com.arabaos.launcher.car.AdbProbe.run(context)
                    }
                    summary = listOf("ADB taraması bitti. \"Telefona aktar\" ile gönderin.")
                    shareUrls = null; busy = false
                }
            }) { Text("ADB taraması") }
            val recording by com.arabaos.launcher.car.AdbRecorder.active.collectAsState()
            OutlinedButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    if (!recording) {
                        val err = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.arabaos.launcher.car.AdbRecorder.start(context) }
                        summary = listOf(err ?: "Kayıt başladı. Şimdi aracın kendi ekranından bagajı açıp kapatın, klimayı açın, fanı artırın; sonra buraya dönüp \"Kayıt bitir\"e basın.")
                    } else {
                        report = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.arabaos.launcher.car.AdbRecorder.stop(context) }
                        summary = listOf("Kayıt bitti. \"Telefona aktar\" ile gönderin.")
                        shareUrls = null
                    }
                    busy = false
                }
            }) { Text(if (recording) "⏹ Kayıt bitir" else "⏺ Kayıt başlat") }

            if (report != null) {
                OutlinedButton(onClick = {
                    val urls = ScanShare.start(report!!)
                    shareUrls = urls
                }) { Text("Telefona aktar") }
                OutlinedButton(onClick = {
                    val cm = context.getSystemService(ClipboardManager::class.java)
                    cm.setPrimaryClip(ClipData.newPlainText("SkyView tarama", report))
                    info = "Kopyalandı (yalnızca bu cihazın panosuna)"
                }) { Text("Kopyala") }
            }
        }

        shareUrls?.let { urls ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (urls.isEmpty()) {
                    Text("Wi-Fi bağlantısı bulunamadı. Aracı telefonunuzun hotspot'una bağlayıp tekrar deneyin.")
                } else {
                    Text("Telefonunuz aynı Wi-Fi'deyken tarayıcıda şu adresi açın:")
                    urls.forEach { Text(it, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
                    Text("Açılan sayfadaki metnin tamamını kopyalayıp gönderin. Bu ekrandan çıkınca sayfa kapanır.",
                        fontSize = 13.sp)
                }
            }
        }
        info?.let { Text(it, color = Muted) }

        if (summary.isNotEmpty()) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("Özet", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                summary.forEach { Text(it, fontSize = 16.sp) }
            }
        }
        report?.let {
            Text(
                it,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface).padding(16.dp),
            )
        }
    }
}
