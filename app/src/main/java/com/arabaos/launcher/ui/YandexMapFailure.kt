package com.arabaos.launcher.ui

import android.content.Context
import android.graphics.Bitmap
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.net.SafeTime

/** Yandex haritası gelmediğinde nedeni; doluyken harita alanında SkyView haritası gösterilir */
internal object YandexMapFailure {
    data class Why(val text: String, val detail: String)
    private var why by mutableStateOf<Why?>(null)
    private var key = ""

    /** Anahtar değişince eski hata geçersizdir */
    fun current(): Why? = why?.takeIf { key == SkyPrefs.yandexKey }
    fun retry() { why = null }

    fun set(c: Context, drawn: Boolean) {
        val online = runCatching {
            val cm = c.getSystemService(android.net.ConnectivityManager::class.java)
            cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrNull() == true
        key = SkyPrefs.yandexKey
        why = Why(when {
            SafeTime.systemWrong() -> "Aracın tarihi yanlış. Yandex güvenli bağlantı kuramıyor; tarih düzelince yeniden deneyin."
            YandexMapKit.keyChanged(SkyPrefs.yandexKey) -> "Yeni anahtar, SkyView tamamen kapatılıp açılınca kullanılır."
            !online -> "İnternet yok ya da doğrulanamadı."
            drawn -> "Yandex haritayı indirdi ama araç ekranında çizilemedi."
            else -> "Yandex sunucusu harita göndermedi. Anahtarın türü \"MapKit Mobile SDK\" olmalı; yeni anahtarın açılması zaman alabilir."
        }, log())
        android.util.Log.w("SKYA_DIAG", "Yandex haritası gelmedi: ${why?.text}")
    }

    /** Uygulamanın kendi kaydındaki son Yandex hatası; uzun kodlar (anahtar olabilir) gizlenir */
    private fun log(): String = runCatching {
        val p = ProcessBuilder("logcat", "-d", "-t", "600", "-v", "brief", "*:W").redirectErrorStream(true).start()
        val lines = p.inputStream.bufferedReader().useLines { l -> l.filter { it.contains("yandex", true) || it.contains("mapkit", true) }.toList() }
        clean(lines.takeLast(2).joinToString("\n"))
    }.getOrDefault("")
    internal fun clean(s: String) = s.replace(Regex("[0-9A-Za-z-]{20,}"), "…").take(300)

    /** Görüntü neredeyse tek renk mi. Okunamazsa null. */
    suspend fun blank(root: View): Boolean? {
        val v = find(root) ?: return null
        val b = when (v) {
            is TextureView -> v.getBitmap(96, 54) ?: return null
            is SurfaceView -> {
                val out = Bitmap.createBitmap(96, 54, Bitmap.Config.ARGB_8888)
                val ok = kotlinx.coroutines.CompletableDeferred<Int>()
                android.view.PixelCopy.request(v, out, { ok.complete(it) }, android.os.Handler(android.os.Looper.getMainLooper()))
                if (ok.await() != android.view.PixelCopy.SUCCESS) return null
                out
            }
            else -> return null
        }
        val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height); b.recycle()
        return uniform(px)
    }
    private fun find(v: View): View? = when {
        v is TextureView || v is SurfaceView -> v
        v is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
        else -> null
    }

    /** Noktaların en az %98'i aynı renkteyse (küçük farklar sayılmaz) harita yok demektir; araç simgesi tek başına harita sayılmaz */
    internal fun uniform(px: IntArray): Boolean {
        if (px.isEmpty()) return true
        fun key(p: Int) = ((p shr 19) and 31 shl 10) or ((p shr 11) and 31 shl 5) or ((p shr 3) and 31)
        val most = px.groupBy(::key).maxByOrNull { it.value.size }!!.value.first()
        fun near(a: Int, b: Int, s: Int) = Math.abs(((a shr s) and 255) - ((b shr s) and 255)) <= 10
        return px.count { near(it, most, 16) && near(it, most, 8) && near(it, most, 0) } >= px.size * 0.98
    }
}

@Composable
internal fun YandexFailureCard(why: YandexMapFailure.Why, modifier: Modifier) {
    var hidden by remember(why) { mutableStateOf(false) }
    if (hidden) return
    Column(modifier.widthIn(max = 420.dp).skyCard(16.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Yandex haritası açılamadı, SkyView haritası gösteriliyor", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(why.text, fontSize = 14.sp)
        if (why.detail.isNotBlank()) Text(why.detail, fontSize = 11.sp, lineHeight = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (SafeTime.systemWrong()) ClockFixOffer()
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { YandexMapFailure.retry() }) { Text("Yeniden dene") }
            TextButton(onClick = { hidden = true }) { Text("Gizle") }
        }
    }
}
