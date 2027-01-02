package com.arabaos.launcher.update

import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection

/** Büyük paketi indirir; bağlantı koparsa ya da uygulama kapanırsa yarım dosyanın sonundan sürer. */
internal class ApkDownload(
    private val open: (from: Long) -> HttpURLConnection,
    /** Toplam boyut öğrenilince çağrılır; bilinmiyorsa 0 */
    private val check: (total: Long) -> Unit = {},
    private val progress: (done: Long, total: Long) -> Unit = { _, _ -> },
    private val waitMs: Long = 3_000,
) {
    /** [tries]: art arda hiç veri gelmeyen en çok bu kadar deneme. Veri geldikçe sayaç sıfırlanır. */
    suspend fun run(part: File, tries: Int) {
        var left = tries
        while (true) {
            val before = part.length()
            try { once(part, tries > 1); return } catch (e: IOException) {
                left = if (tries > 1 && part.length() > before) tries - 1 else left - 1
                if (left <= 0) throw e
                delay(waitMs)
            }
        }
    }

    private fun once(part: File, resume: Boolean) {
        val from = if (resume) part.length() else 0L
        val c = open(from)
        try {
            if (c.responseCode == 416) { part.delete(); throw IOException("Yarım dosya kullanılamadı") }
            // Sunucu kaldığı yerden vermediyse (200) baştan yazılır
            val append = c.responseCode == 206 && c.getHeaderField("Content-Range")?.startsWith("bytes $from-") == true
            if (c.responseCode == 206 && !append) { part.delete(); throw IOException("Sunucu yanlış parça gönderdi") }
            if (!append) part.delete()
            var done = if (append) from else 0L
            val total = c.contentLengthLong.let { if (it > 0) done + it else 0L }
            check(total)
            c.inputStream.use { input ->
                FileOutputStream(part, append).use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        progress(done, total)
                    }
                }
            }
            if (total > 0 && done != total) throw IOException("İndirme yarım kaldı")
        } finally { c.disconnect() }
    }

    companion object {
        /** Kurulum sırasında Android'in de dosyanın bir kopyasına ve biraz çalışma alanına ihtiyacı vardır. Yetiyorsa null. */
        fun missingMb(size: Long, have: Long, free: Long): Long? {
            val need = (size - have).coerceAtLeast(0) + size + RESERVE
            return if (size <= 0 || free >= need) null else ((need - free) shr 20) + 1
        }
        private const val RESERVE = 100L shl 20
    }
}
