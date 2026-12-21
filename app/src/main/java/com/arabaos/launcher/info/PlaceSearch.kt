package com.arabaos.launcher.info

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

data class Place(val name: String, val lat: Double, val lon: Double)

/** Varış noktası araması: OpenStreetMap (Nominatim). Ücretsiz; saniyede en fazla 1 arama kuralı var. */
object PlaceSearch {
    suspend fun search(q: String): List<Place> = withContext(Dispatchers.IO) {
        val url = "https://nominatim.openstreetmap.org/search?format=json&limit=6&countrycodes=tr&accept-language=tr&q=" +
            Uri.encode(q)
        val arr = JSONArray(httpGet(url))
        (0 until arr.length()).map { arr.getJSONObject(it) }.map {
            Place(it.optString("display_name"), it.getString("lat").toDouble(), it.getString("lon").toDouble())
        }
    }

    /** Haritada basılan noktanın adresi (bulunamazsa koordinat) */
    suspend fun reverse(lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        runCatching {
            val o = org.json.JSONObject(httpGet("https://nominatim.openstreetmap.org/reverse?format=json&zoom=18&accept-language=tr&lat=$lat&lon=$lon"))
            o.optString("display_name").ifBlank { null }
        }.getOrNull() ?: String.format(java.util.Locale.US, "%.5f, %.5f", lat, lon)
    }
}
