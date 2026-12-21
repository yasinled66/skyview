package com.arabaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.drive.SpeedRepo

private val SignRed = Color(0xFFD32F2F)
private val OverBg = Color(0xFF4A1212)
private val OverText = Color(0xFFFF6B6B)

/** Anlık hız + yolun hız sınırı tabelası. compact = harita üstünde küçük hali. */
@Composable
fun SpeedGauge(modifier: Modifier = Modifier, compact: Boolean = false) {
    val s by SpeedRepo.state.collectAsState()
    // Aracın kendi hız verisi varsa o, yoksa GPS
    // (test aracının ve eski verinin hızı kullanılmaz)
    val carKmh = com.arabaos.launcher.car.VehicleRepo.state.collectAsState().value
        .takeIf { com.arabaos.launcher.car.VehicleRepo.dataStatus(it).let { s -> s == com.arabaos.launcher.telemetry.DataStatus.LIVE || s == com.arabaos.launcher.telemetry.DataStatus.UNVERIFIED } }?.speedKmh
    val bg = if (s.over) OverBg else MaterialTheme.colorScheme.surface

    Row(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(bg.copy(alpha = if (compact) 0.92f else 1f))
            .padding(horizontal = 20.dp, vertical = if (compact) 10.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                (carKmh ?: s.kmh)?.toString() ?: "--",
                fontSize = if (compact) 40.sp else 72.sp,
                fontWeight = FontWeight.Bold,
                color = if (s.over) OverText else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                when {
                    carKmh != null -> if (s.over) "Sınırı aştınız" else "km/sa"
                    !s.running -> "Konum izni yok"
                    s.kmh == null -> "GPS bekleniyor"
                    s.over -> "Sınırı aştınız"
                    else -> "km/sa"
                },
                fontSize = 14.sp,
                color = if (s.over) OverText else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(16.dp))
        LimitSign(s.limit, if (compact) 52 else 84)
    }
}

@Composable
fun LimitSign(limit: Int?, sizeDp: Int) {
    Box(
        Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(Color.White)
            .border((sizeDp / 9).dp, SignRed, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            limit?.toString() ?: "?",
            color = if (limit == null) Color.Gray else Color.Black,
            fontWeight = FontWeight.Bold,
            fontSize = (sizeDp * 0.36f).sp,
        )
    }
}
