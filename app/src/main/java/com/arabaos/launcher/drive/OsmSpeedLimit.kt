package com.arabaos.launcher.drive

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Bulunulan yolun hız sınırını OpenStreetMap'ten (Overpass servisi) sorar.
 * Veri gönüllülerce girildiği için her yolda yoktur ve yanlış olabilir: sadece yardımcı bilgi.
 */
object OsmSpeedLimit {
    private const val ENDPOINT = "https://overpass-api.de/api/interpreter"

    /** Sınırı km/sa döndürür; yolda bilgi yoksa null. Ağ hatasında IOException fırlatır. */
    fun query(lat: Double, lon: Double): Int? {
        val q = String.format(
            Locale.US,
            "[out:json][timeout:10];way(around:20,%.6f,%.6f)[highway][maxspeed];out tags 5;",
            lat, lon,
        )
        val elements = JSONObject(post(q)).optJSONArray("elements") ?: return null
        for (i in 0 until elements.length()) {
            val tags = elements.getJSONObject(i).optJSONObject("tags") ?: continue
            parse(tags.optString("maxspeed"))?.let { return it }
        }
        return null
    }

    /** Overpass sorgusunun yanıtı. Ağ hatasında IOException fırlatır. */
    internal fun post(q: String, readMs: Int = 15_000): String {
        val conn = URL(ENDPOINT).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 10_000
            conn.readTimeout = readMs
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.setRequestProperty("User-Agent", "SkyView/0.2 (kisisel arac launcher)")
            conn.outputStream.use { it.write(("data=" + URLEncoder.encode(q, "UTF-8")).toByteArray()) }
            if (conn.responseCode != 200) throw IOException("Overpass HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    fun parse(raw: String): Int? {
        val s = raw.trim().lowercase(Locale.ROOT)
        when (s) {
            "tr:urban" -> return 50
            "tr:rural" -> return 90
            "tr:motorway" -> return 120
        }
        val n = Regex("\\d+").find(s)?.value?.toIntOrNull() ?: return null
        return if ("mph" in s) (n * 1.609).roundToInt() else n
    }
}
