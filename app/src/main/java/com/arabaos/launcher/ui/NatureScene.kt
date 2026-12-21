package com.arabaos.launcher.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Açılış için özgün doğa çizimi: gün doğumu, dağlar, tepeler, kır çiçekleri ve önde güller. */
@Composable
fun NatureScene(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "doga")
    val sway by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "salinim")
    val glow by t.animateFloat(0.85f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "isik")
    // Çiçek yerleri her açılışta aynı olsun
    val wild = remember { Random(7).let { r -> List(70) { Triple(r.nextFloat(), r.nextFloat(), r.nextInt(4)) } } }

    Canvas(modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        // Gökyüzü: lacivertten pembeye, ufukta altın sarısı
        drawRect(Brush.verticalGradient(
            0f to Color(0xFF2C3E7A), 0.35f to Color(0xFF8E6CB0), 0.55f to Color(0xFFF28C8C), 0.68f to Color(0xFFFFD59E),
        ))
        // Güneş ve parıltısı
        val sun = Offset(w * 0.5f, h * 0.60f)
        drawCircle(Brush.radialGradient(listOf(Color(0x88FFF3C4), Color(0x00FFF3C4)), sun, h * 0.42f * glow), h * 0.42f * glow, sun)
        drawCircle(Color(0xFFFFF4D0), h * 0.085f, sun)
        // Uzak dağlar
        drawPath(Path().apply {
            moveTo(0f, h * 0.62f); lineTo(w * 0.12f, h * 0.48f); lineTo(w * 0.22f, h * 0.57f); lineTo(w * 0.36f, h * 0.42f)
            lineTo(w * 0.50f, h * 0.58f); lineTo(w * 0.63f, h * 0.45f); lineTo(w * 0.78f, h * 0.56f); lineTo(w * 0.90f, h * 0.46f)
            lineTo(w, h * 0.55f); lineTo(w, h); lineTo(0f, h); close()
        }, Color(0xFF7A6A9E))
        // Tepeler (arkadan öne, açıktan koyuya)
        fun hill(y0: Float, a: Float, b: Float, c: Color) = drawPath(Path().apply {
            moveTo(0f, h * y0)
            quadraticTo(w * 0.25f, h * (y0 - a), w * 0.5f, h * y0)
            quadraticTo(w * 0.75f, h * (y0 + b), w, h * (y0 - b))
            lineTo(w, h); lineTo(0f, h); close()
        }, c)
        hill(0.66f, 0.08f, 0.05f, Color(0xFF8FBF6A))
        hill(0.74f, 0.05f, 0.06f, Color(0xFF6FA552))
        hill(0.82f, 0.06f, 0.03f, Color(0xFF4E8A3C))

        // Kır çiçekleri
        val petalColors = listOf(Color(0xFFFFFFFF), Color(0xFFFFE066), Color(0xFFFF9EC7), Color(0xFFC9A7FF))
        wild.forEach { (fx, fy, k) ->
            val y = h * (0.78f + fy * 0.20f); val x = w * fx
            val r = h * (0.006f + fy * 0.010f)
            for (i in 0 until 5) {
                val a = i * 72f * (Math.PI / 180).toFloat()
                drawCircle(petalColors[k], r, Offset(x + cos(a) * r * 1.1f, y + sin(a) * r * 1.1f))
            }
            drawCircle(Color(0xFFF2A900), r * 0.7f, Offset(x, y))
        }

        // Önde güller
        val roses = listOf(
            0.06f to Color(0xFFD7263D), 0.16f to Color(0xFFF46036), 0.27f to Color(0xFFE84A7F),
            0.73f to Color(0xFFE84A7F), 0.84f to Color(0xFFD7263D), 0.94f to Color(0xFFF46036),
        )
        roses.forEachIndexed { i, (fx, c) ->
            val r = h * (if (i % 2 == 0) 0.075f else 0.06f)
            rose(Offset(w * fx + sway * r * 0.08f, h * (if (i % 2 == 0) 0.80f else 0.86f)), r, c, h)
        }
    }
}

private fun DrawScope.rose(c: Offset, r: Float, color: Color, h: Float) {
    val leaf = Color(0xFF2E7D32)
    // Sap ve yapraklar
    drawLine(leaf, c, Offset(c.x, h), r * 0.12f)
    listOf(-1f to 0.55f, 1f to 1.05f).forEach { (side, dy) ->
        rotate(side * 35f, Offset(c.x, c.y + r * dy)) {
            drawOval(leaf, Offset(c.x + (if (side > 0) 0f else -r * 0.9f), c.y + r * dy - r * 0.18f), Size(r * 0.9f, r * 0.36f))
        }
    }
    val dark = color.copy(red = color.red * 0.7f, green = color.green * 0.7f, blue = color.blue * 0.7f)
    val light = color.copy(red = (color.red + 0.15f).coerceAtMost(1f), green = (color.green + 0.1f).coerceAtMost(1f))
    // Dış taç yapraklar
    for (i in 0 until 6) {
        val a = (i * 60f + 15f) * (Math.PI / 180).toFloat()
        drawCircle(dark, r * 0.52f, Offset(c.x + cos(a) * r * 0.48f, c.y + sin(a) * r * 0.42f))
    }
    for (i in 0 until 5) {
        val a = (i * 72f) * (Math.PI / 180).toFloat()
        drawCircle(color, r * 0.42f, Offset(c.x + cos(a) * r * 0.26f, c.y + sin(a) * r * 0.22f))
    }
    drawCircle(light, r * 0.34f, c)
    // İç sarmal
    var rr = r * 0.30f; var start = 0f
    while (rr > r * 0.05f) {
        drawArc(dark, start, 250f, false, Offset(c.x - rr, c.y - rr), Size(rr * 2, rr * 2), style = Stroke(r * 0.05f))
        rr *= 0.72f; start += 110f
    }
}
