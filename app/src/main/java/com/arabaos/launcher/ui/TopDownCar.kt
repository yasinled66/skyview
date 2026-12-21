package com.arabaos.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Üstten görünen beyaz SUV (özgün çizim): siyah panoramik cam tavan, tavan rayları, aynalar,
 * farlar, stoplar. doors: [sol ön, sağ ön, sol arka, sağ arka, bagaj]; açık kapı kırmızı,
 * kapalı yeşil, null = veri yok (renk yok). Boyutu dışarıdan verilen yüksekliğe göre ayarlanır.
 */
@Composable
fun TopDownCar(modifier: Modifier = Modifier, doors: List<Boolean>? = null) {
    Canvas(modifier.aspectRatio(0.48f)) {
        val w = size.width; val h = size.height
        val bx0 = w * 0.13f; val bw = w * 0.74f; val bx1 = bx0 + bw; val cx = w / 2
        val shade = Color(0xFFC9CED5); val white = Color(0xFFFDFDFE); val edge = Color(0xFF8E979F)
        val open = Color(0xFFE53935); val closed = Color(0xFF43A047)

        // Gölge
        drawOval(Color.Black.copy(alpha = 0.18f), Offset(bx0 - w * 0.06f, h * 0.01f), Size(bw + w * 0.12f, h * 0.99f))
        // Tekerlekler (gövdenin altından taşan kısımları)
        listOf(0.13f, 0.72f).forEach { y ->
            listOf(bx0 - w * 0.035f, bx1 - w * 0.06f).forEach { x ->
                drawRoundRect(Color(0xFF1C1F23), Offset(x, h * y), Size(w * 0.095f, h * 0.14f), CornerRadius(w * 0.03f))
            }
        }
        // Aynalar
        listOf(bx0 - w * 0.10f to 1f, bx1 to -1f).forEach { (mx, _) ->
            drawRoundRect(white, Offset(mx, h * 0.285f), Size(w * 0.11f, h * 0.035f), CornerRadius(w * 0.03f))
            drawRoundRect(Color(0xFF2A2F35), Offset(mx, h * 0.285f), Size(w * 0.11f, h * 0.035f), CornerRadius(w * 0.03f), style = Stroke(2f))
        }
        // Gövde: kenarlara doğru gölgeli beyaz
        val body = CornerRadius(bw * 0.34f, h * 0.075f)
        drawRoundRect(
            Brush.horizontalGradient(listOf(shade, white, white, white, shade), startX = bx0, endX = bx1),
            Offset(bx0, h * 0.015f), Size(bw, h * 0.97f), body,
        )
        drawRoundRect(edge, Offset(bx0, h * 0.015f), Size(bw, h * 0.97f), body, style = Stroke(2.5f))

        // Kaput çizgileri
        listOf(0.34f, 0.66f).forEach { fx ->
            val p = Path().apply {
                moveTo(w * fx + (cx - w * fx) * 0.25f, h * 0.05f)
                quadraticTo(w * fx, h * 0.15f, w * fx - (cx - w * fx) * 0.15f, h * 0.255f)
            }
            drawPath(p, Color(0xFFB7BEC6), style = Stroke(2.5f))
        }
        // Farlar ve stoplar
        listOf(bx0 + bw * 0.06f, bx1 - bw * 0.06f - bw * 0.26f).forEach { x ->
            drawRoundRect(Color(0xFF7FB8E8), Offset(x, h * 0.032f), Size(bw * 0.26f, h * 0.011f), CornerRadius(6f))
            drawRoundRect(Color(0xFFD32F2F), Offset(x, h * 0.958f), Size(bw * 0.26f, h * 0.012f), CornerRadius(6f))
        }

        // Ön cam + panoramik cam tavan + arka cam: tek parça siyah cam
        val gx0 = bx0 + bw * 0.12f; val gx1 = bx1 - bw * 0.12f
        val glass = Path().apply {
            moveTo(bx0 + bw * 0.08f, h * 0.27f)
            quadraticTo(cx, h * 0.235f, bx1 - bw * 0.08f, h * 0.27f)
            lineTo(gx1, h * 0.37f); lineTo(gx1, h * 0.83f)
            quadraticTo(cx, h * 0.92f, gx0, h * 0.83f)
            lineTo(gx0, h * 0.37f); close()
        }
        drawPath(glass, Brush.verticalGradient(listOf(Color(0xFF262C33), Color(0xFF111418), Color(0xFF1E2329), Color(0xFF0E1013)), startY = h * 0.24f, endY = h * 0.9f))
        // Cam yansıması
        val shine = Path().apply {
            moveTo(gx0 + bw * 0.06f, h * 0.40f); lineTo(gx0 + bw * 0.22f, h * 0.40f)
            lineTo(gx0 + bw * 0.10f, h * 0.70f); lineTo(gx0 + bw * 0.06f, h * 0.70f); close()
        }
        drawPath(shine, Color.White.copy(alpha = 0.10f))
        // Ön/arka direkler (beyaz ara çizgiler)
        drawLine(white, Offset(gx0, h * 0.37f), Offset(gx1, h * 0.37f), h * 0.008f)
        drawLine(white, Offset(gx0, h * 0.80f), Offset(gx1, h * 0.80f), h * 0.006f)
        // Tavan rayları
        listOf(gx0 - bw * 0.035f, gx1 + bw * 0.035f).forEach { x ->
            drawLine(Color(0xFF9EA6AE), Offset(x, h * 0.39f), Offset(x, h * 0.81f), w * 0.018f)
        }
        // Kapı ayrım çizgileri
        listOf(0.37f, 0.57f, 0.77f).forEach { y ->
            drawLine(edge, Offset(bx0, h * y), Offset(bx0 + bw * 0.07f, h * y), 2f)
            drawLine(edge, Offset(bx1 - bw * 0.07f, h * y), Offset(bx1, h * y), 2f)
        }

        // Kapı durumları
        fun door(i: Int, left: Boolean, top: Float, bottom: Float) {
            val st = doors?.getOrNull(i) ?: return
            val x = if (left) bx0 - 2f else bx1 - bw * 0.07f + 2f
            drawRoundRect(if (st) open else closed, Offset(x, h * top), Size(bw * 0.07f, h * (bottom - top)), CornerRadius(6f))
        }
        door(0, true, 0.375f, 0.565f); door(1, false, 0.375f, 0.565f)
        door(2, true, 0.575f, 0.765f); door(3, false, 0.575f, 0.765f)
        doors?.getOrNull(4)?.let { t ->
            drawRoundRect(if (t) open else closed, Offset(bx0 + bw * 0.2f, h * 0.972f), Size(bw * 0.6f, h * 0.014f), CornerRadius(6f))
        }
    }
}
