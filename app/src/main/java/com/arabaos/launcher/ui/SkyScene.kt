package com.arabaos.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.arabaos.launcher.telemetry.SkyTone

/**
 * Araç, günün saatine uyan gökyüzünün önünde. Animasyon ve bulanıklık yoktur: yalnızca saat ya da boyut
 * değişince yeniden çizilir, Android 9'da ekran kartını yormaz.
 */
@Composable
internal fun CarScene(hour: Int, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val tone = SkyTone.at(hour)
    Box(modifier.clip(RoundedCornerShape(16.dp)).drawWithCache {
        val w = size.width; val h = size.height
        val floor = h * .74f
        val sky = Brush.verticalGradient(listOf(Color(tone.top), Color(tone.horizon)), endY = floor)
        val hills = Path().apply {
            moveTo(0f, floor); lineTo(0f, h * .56f)
            cubicTo(w * .14f, h * .42f, w * .26f, h * .44f, w * .42f, h * .52f)
            cubicTo(w * .55f, h * .58f, w * .72f, h * .32f, w, h * .46f)
            lineTo(w, floor + 2f); lineTo(0f, floor + 2f); close()
        }
        onDrawBehind {
            drawRect(sky)
            if (tone == SkyTone.NIGHT) STARS.forEach { (x, y) -> drawCircle(Color(0xCCFFFFFF), h * .006f, Offset(w * x, h * y)) }
            drawPath(hills, Color(tone.hills))
            drawRect(Color(tone.ground), Offset(0f, floor), Size(w, h - floor))
        }
    }) {
        if ("car" !in SkyPrefs.hiddenPanel) {
            val art = CarPhoto.bitmap.takeIf { SkyPrefs.customPhoto } ?: remember(SkyPrefs.carModel) {
                VehicleArt.bitmap(ctx, SkyPrefs.carModel, false).asImageBitmap()
            }
            Image(art, "Araç", Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp),
                contentScale = ContentScale.Fit, alignment = Alignment.BottomCenter)
        }
    }
}

private val STARS = listOf(.06f to .12f, .17f to .27f, .29f to .09f, .41f to .20f, .55f to .08f, .66f to .24f, .78f to .11f, .88f to .29f, .95f to .15f)
