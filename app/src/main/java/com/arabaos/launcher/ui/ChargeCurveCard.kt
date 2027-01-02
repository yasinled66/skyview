package com.arabaos.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arabaos.launcher.car.ChargeCurve
import com.arabaos.launcher.car.CurvePoint
import java.util.Locale

@Composable
internal fun ChargeCurveCard() {
    val data by ChargeCurve.state.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val peak = (data.current + data.previous).maxOfOrNull { it.kw } ?: 0f
    val scale = (kotlin.math.ceil(peak / 20f) * 20f).coerceAtLeast(20f)
    val fresh = colors.primary
    val comparison = colors.tertiary
    val grid = colors.outlineVariant
    Column(Modifier.fillMaxWidth().background(colors.surfaceVariant, RoundedCornerShape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Ölçülen şarj gücü", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(data.current.maxOfOrNull { it.kw }?.let { String.format(Locale.US, "Tepe %.1f kW", it) } ?: "Ölçüm bekleniyor")
        }
        if (data.current.isEmpty() && data.previous.isEmpty()) {
            Text("Kablo takılı ve doğrulanmış şarj gücü okunuyorsa grafik oluşur. Tahmini eğri çizilmez.", fontSize = 14.sp)
        } else {
            Text("${scale.toInt()} kW", fontSize = 12.sp, color = colors.onSurfaceVariant)
            Canvas(Modifier.fillMaxWidth().height(145.dp)) {
                for (n in 0..4) {
                    val y = size.height * n / 4f
                    drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }
                fun plot(points: List<CurvePoint>, color: Color) {
                    fun pos(p: CurvePoint) = Offset(size.width * p.soc / 100f, size.height * (1f - p.kw / scale))
                    points.zipWithNext().forEach { (a, b) ->
                        if (b.soc - a.soc == 1) drawLine(color, pos(a), pos(b), strokeWidth = 2.dp.toPx())
                    }
                    points.forEach { drawCircle(color, radius = 3.dp.toPx(), center = pos(it)) }
                }
                plot(data.previous, comparison)
                plot(data.current, fresh)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("0%", "25%", "50%", "75%", "100%").forEach { Text(it, fontSize = 12.sp) }
            }
            Text("● Bu oturum · ${data.current.size} nokta", color = fresh, fontSize = 13.sp)
            if (data.previous.isNotEmpty()) Text("● Önceki oturum · ${data.previous.size} nokta", color = comparison, fontSize = 13.sp)
        }
        Text("Yalnızca bu uygulama çalışırken alınan ölçümler. Eksik yüzdeler boş kalır. Şarjı denetlemez veya durdurmaz.", color = colors.onSurfaceVariant, fontSize = 12.sp)
    }
}
