package com.arabaos.launcher.voice

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/**
 * Türkçe Vosk ses modelini (~37 MB) ilk kullanımda bir kez indirir ve telefona/araca açar.
 * Sonrasında ses tanıma tamamen internetsiz çalışır.
 */
object VoskModel {
    private const val URL_TR = "https://alphacephei.com/vosk/models/vosk-model-small-tr-0.3.zip"

    fun dir(c: Context) = File(c.filesDir, "vosk-tr")
    fun isReady(c: Context) = File(dir(c), ".ready").exists()
    fun reset(c: Context) { dir(c).deleteRecursively() }

    suspend fun ensure(c: Context, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        if (isReady(c)) return@withContext
        val zip = File(c.cacheDir, "vosk-tr.zip")
        try {
            download(zip, onProgress)
            val target = dir(c)
            target.deleteRecursively()
            target.mkdirs()
            unzipStripRoot(zip, target)
            File(target, ".ready").createNewFile()
        } finally {
            zip.delete()
        }
    }

    private fun download(out: File, onProgress: (Float) -> Unit) {
        val conn = URL(URL_TR).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        try {
            if (conn.responseCode != 200) throw IOException("İndirme hatası: HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: 37_000_000L
            var done = 0L
            conn.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    /** Zip'in en üstteki klasörünü atarak açar ("vosk-model-small-tr-0.3/am/..." -> "am/..."). */
    private fun unzipStripRoot(zip: File, target: File) {
        val root = target.canonicalPath + File.separator
        ZipInputStream(zip.inputStream().buffered()).use { zin ->
            while (true) {
                val e = zin.nextEntry ?: break
                val rel = e.name.substringAfter('/', "")
                if (rel.isEmpty()) continue
                val out = File(target, rel)
                // Zip içinden klasör dışına dosya yazılmasını engelle
                if (!out.canonicalPath.startsWith(root)) throw IOException("Geçersiz zip girdisi: ${e.name}")
                if (e.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    out.outputStream().use { zin.copyTo(it) }
                }
            }
        }
    }
}
