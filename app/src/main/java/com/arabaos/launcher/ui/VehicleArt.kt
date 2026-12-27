package com.arabaos.launcher.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.util.LruCache
import com.arabaos.launcher.R

internal object VehicleArt {
    private val images = LruCache<String, Bitmap>(6)

    @Suppress("DEPRECATION")
    @Synchronized fun bitmap(context: Context, model: String, top: Boolean, marker: Boolean = false): Bitmap {
        val key = "$model-$top-$marker"
        images.get(key)?.let { return it }
        val suv = model != "sedan"
        val region = when {
            suv && top -> Rect(1100, 140, 1500, 902)
            suv -> Rect(30, 280, 1060, 810)
            top -> Rect(977, 450, 1325, 1010)
            else -> Rect(780, 42, 1525, 446)
        }
        val res = if (suv) R.drawable.et5_white else R.drawable.et5_vehicles
        val source = context.resources.openRawResource(res).use { stream ->
            val decoder = checkNotNull(BitmapRegionDecoder.newInstance(stream, false))
            try { checkNotNull(decoder.decodeRegion(region, null)) } finally { decoder.recycle() }
        }
        val result = if (!marker) source else {
            val metrics = context.resources.displayMetrics
            val height = (72 * metrics.density).toInt()
            Bitmap.createScaledBitmap(source, height * source.width / source.height, height, true).apply {
                density = metrics.densityDpi
            }
        }
        images.put(key, result)
        return result
    }
}
