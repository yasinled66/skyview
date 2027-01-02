package com.arabaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.car.ChargeLog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TRL = Locale("tr", "TR")

/** Araç ekranındaki şarj geçmişi kartı (yalnızca okunan şarj yüzdesinden) */
@Composable
fun ChargeHistoryCard() {
    val list by ChargeLog.sessions.collectAsState()
    var all by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ChargeCurveCard()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Şarj geçmişi", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
            if (list.any { !it.open }) {
                if (ask) {
                    TextButton(onClick = { ChargeLog.clear(); ask = false }) { Text("Evet, sil") }
                    TextButton(onClick = { ask = false }) { Text("Vazgeç") }
                } else TextButton(onClick = { ask = true }) { Text("Geçmişi sil") }
            }
        }
        if (list.isEmpty()) {
            Text(
                "Henüz şarj kaydı yok. Araç şarj olurken şarj yüzdesi okunabiliyorsa burada başlangıç ve bitiş " +
                    "yüzdesi, süre ve yaklaşık enerji görünür.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val fmt = SimpleDateFormat("d MMM yyyy HH:mm", TRL)
            (if (all) list else list.take(5)).forEach { s ->
                Row {
                    Text(
                        (if (s.open) "Şu an şarjda · " else "") + fmt.format(Date(s.startUtc)),
                        fontWeight = if (s.open) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "%${s.startSoc} → %${s.endSoc}  ·  ${dur(s.durationSec)}  ·  ≈" +
                            String.format(TRL, "%.1f kWh", s.kWh),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (list.size > 5) TextButton(onClick = { all = !all }) { Text(if (all) "Daha az göster" else "Tümünü göster (${list.size})") }
            Text(
                "kWh, 86 kWh batarya ve yüzde farkından yaklaşık hesaplanır; şarj kaybı dahil değildir.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun dur(sec: Long): String {
    val h = sec / 3600
    val m = (sec / 60) % 60
    return if (h > 0) "$h sa $m dk" else "$m dk"
}
