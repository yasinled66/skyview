package com.arabaos.launcher.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.car.ChargeLog
import com.arabaos.launcher.car.VehicleRepo

private val ChargeGreen = Color(0xFF2E7D32)
private val ChargeGreenLight = Color(0xFF66BB6A)

/**
 * Araç gerçekten şarj oluyor mu: yalnızca okunan verilere bakar
 * (kablo takılı, şarj gücü > 0 ya da şarj geçmişinde açık oturum). Hiçbiri yoksa false.
 */
fun isCharging(v: VehicleRepo.Vehicle, sessions: List<ChargeLog.Session>): Boolean =
    // Şarj gücü okunabiliyorsa tek ölçüt odur (kablo takılı ama şarj bitmiş olabilir); okunamıyorsa takılı kablo.
    // Yalnızca yüzdenin artmasından şarj sayılmaz.
    (v.chargeKw ?: 0f) > 0.1f

/** Şarj kutucuğu: yüzde, şarj oluyorsa yeşil dolan çubuk ve şimşek */
@Composable
fun SocTile(soc: Int?, charging: Boolean, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (charging) "ŞARJ OLUYOR" else "ŞARJ", fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            color = if (charging) ChargeGreen else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (charging) {
                val t = rememberInfiniteTransition(label = "bolt")
                val a by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "a")
                Icon(Icons.Filled.Bolt, null, tint = ChargeGreen.copy(alpha = a), modifier = Modifier.size(20.dp))
            }
            Text(soc?.let { "%$it" } ?: "Veri alınamadı", fontSize = if (soc == null) 13.sp else 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        if (soc != null) {
            Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.outlineVariant)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(soc.coerceIn(0, 100) / 100f)
                    .background(if (charging) ChargeGreen else MaterialTheme.colorScheme.primary))
                if (charging) {
                    // Dolan kısmın üstünde soldan sağa kayan açık yeşil parıltı
                    val t = rememberInfiniteTransition(label = "flow")
                    val x by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "x")
                    val w = soc.coerceIn(0, 100) / 100f
                    Box(Modifier.fillMaxHeight().fillMaxWidth((w * x).coerceAtLeast(0.001f))) {
                        Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.25f).background(ChargeGreenLight))
                    }
                }
            }
        }
    }
}

/** Küçük yatay P R N D göstergesi; okunan vites vurgulanır, okunamazsa hepsi soluk ve "Veri alınamadı" */
@Composable
fun GearTile(gear: String?, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("VİTES", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 2.dp)) {
            listOf("P", "R", "N", "D").forEach { g ->
                val on = g == gear
                Text(
                    g, fontSize = 18.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                        .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .padding(horizontal = 7.dp, vertical = 1.dp),
                )
            }
        }
        if (gear == null) Text("Veri alınamadı", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
