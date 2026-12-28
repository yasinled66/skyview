package com.arabaos.launcher.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.car.CarBridge
import com.arabaos.launcher.car.SeatAssist
import com.arabaos.launcher.embed.Embed

/**
 * Koltuk konumu: aracın kendi koltuk uygulaması burada açılır, düğmelerine parmakla basılır. SkyView koltuğa komut göndermez.
 * Vites P'den çıkarsa ya da araç hareket ederse alan hemen kapanır.
 */
@Composable
internal fun SeatPane(modifier: Modifier, onExit: () -> Unit) {
    val ctx = LocalContext.current
    val exit by rememberUpdatedState(onExit)
    LaunchedEffect(Unit) {
        while (true) {
            CarBridge.parkBlock()?.let { why -> Embed.close(Embed.SEAT); CarBridge.say("Koltuk ayarı kapatıldı: $why"); exit() }
            kotlinx.coroutines.delay(300)
        }
    }
    Surface(modifier, color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().skyCard(18.dp).padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.EventSeat, null, tint = SkyCyan, modifier = Modifier.size(30.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Koltuk Ayarı", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Aracın kendi düğmeleri. Koltuk, düğmeye bastığınız sürece hareket eder.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { Embed.close(Embed.SEAT); onExit(); CarBridge.openSeatFull(ctx) }) { Text("Tam ekran", fontSize = 17.sp) }
                FilledTonalButton(onClick = { Embed.close(Embed.SEAT); onExit() }) { Text("Kapat", fontSize = 17.sp) }
            }
            EmbedPane(Embed.SEAT, SeatAssist.PKG, Modifier.fillMaxWidth().weight(1f), bar = false) { onExit() }
        }
    }
}

/** Klima: aracın kendi klima uygulaması SkyView'un içinde açılır; düğmelerine kullanıcı basar, SkyView komut göndermez. */
@Composable
internal fun ClimatePane(modifier: Modifier, onExit: () -> Unit) {
    val ctx = LocalContext.current
    Surface(modifier, color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().skyCard(18.dp).padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AcUnit, null, tint = SkyCyan, modifier = Modifier.size(30.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Klima", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Aracın kendi klima düğmeleri", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { Embed.close(Embed.CLIMATE); onExit(); CarBridge.openClimateFull(ctx) }) { Text("Tam ekran", fontSize = 17.sp) }
                FilledTonalButton(onClick = { Embed.close(Embed.CLIMATE); onExit() }) { Text("Kapat", fontSize = 17.sp) }
            }
            EmbedPane(Embed.CLIMATE, CarBridge.HVAC, Modifier.fillMaxWidth().weight(1f), bar = false) { onExit() }
        }
    }
}
