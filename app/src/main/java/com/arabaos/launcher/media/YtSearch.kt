package com.arabaos.launcher.media

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Listede gösterilen bir video ya da şarkı */
data class Track(val id: String, val title: String, val channel: String, val length: String)

/** YouTube'un herkese açık arama sayfasındaki sonuçlar. Hesap ve API anahtarı kullanılmaz; sayfa yapısı değişirse liste gelmez. */
object YtSearch {
    sealed interface Result {
        data class Ok(val tracks: List<Track>) : Result
        data class Fail(val why: String) : Result
    }

    fun thumb(id: String) = "https://i.ytimg.com/vi/$id/mqdefault.jpg"

    private const val MARK = "var ytInitialData = "
    private const val AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36"
    private val ID = Regex("[\\w-]{11}")

    internal fun parse(html: String): List<Track> {
        val at = html.indexOf(MARK)
        if (at < 0) return emptyList()
        val start = at + MARK.length
        val end = html.indexOf(";</script>", start)
        if (end < 0) return emptyList()
        val out = LinkedHashMap<String, Track>()
        runCatching { walk(JSONObject(html.substring(start, end)), out) }
        return out.values.toList()
    }

    private fun walk(n: Any?, out: LinkedHashMap<String, Track>) {
        if (n is JSONObject) n.keys().forEach { k ->
            val v = n.opt(k as String)
            if (k == "videoRenderer" && v is JSONObject) add(v, out) else walk(v, out)
        }
        else if (n is JSONArray) for (i in 0 until n.length()) walk(n.opt(i), out)
    }

    private fun text(o: JSONObject?): String =
        o?.optString("simpleText")?.takeIf { it.isNotBlank() } ?: o?.optJSONArray("runs")?.optJSONObject(0)?.optString("text").orEmpty()

    private fun add(v: JSONObject, out: LinkedHashMap<String, Track>) {
        val id = v.optString("videoId")
        val title = text(v.optJSONObject("title"))
        if (!ID.matches(id) || title.isBlank() || id in out) return
        val channel = text(v.optJSONObject("ownerText")).ifBlank { text(v.optJSONObject("longBylineText")) }
        out[id] = Track(id, title, channel, text(v.optJSONObject("lengthText")))
    }

    /** Ağ çağrısı: arka planda çağrılır */
    fun search(query: String): Result = runCatching<Result> {
        val c = URL("https://www.youtube.com/results?hl=tr&gl=TR&search_query=" + URLEncoder.encode(query, "UTF-8")).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", AGENT)
        c.setRequestProperty("Accept-Language", "tr-TR,tr;q=0.9")
        try {
            if (c.responseCode != 200) return@runCatching Result.Fail("YouTube yanıt vermedi (${c.responseCode}).")
            val tracks = parse(c.inputStream.bufferedReader().use { it.readText() })
            if (tracks.isEmpty()) Result.Fail("Liste okunamadı. YouTube sayfayı değiştirmiş ya da onay istiyor olabilir.") else Result.Ok(tracks)
        } finally { c.disconnect() }
    }.getOrElse { Result.Fail("Liste alınamadı. İnterneti ve aracın tarihini kontrol edin.") }
}
