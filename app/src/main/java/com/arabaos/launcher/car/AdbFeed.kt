package com.arabaos.launcher.car

/** Araç verisini tek bir açık ADB bağlantısından art arda okuyan akışın kuralları (saf fonksiyonlar, test edilir) */
internal object AdbFeed {
    const val MARK = "=SKYVIEW_SON="

    /** Aynı okuma komutunu [every] saniyede bir, en çok [times] kez çalıştırır; her okumanın sonuna işaret koyar */
    fun command(read: String, every: String, times: Int) =
        "$read; echo $MARK; n=1; while [ \$n -lt $times ]; do sleep $every; $read; echo $MARK; n=\$((n+1)); done"

    /** Parça parça gelen metni okumalara böler; yarım kalan okuma verilmez */
    class Splitter(private val onBlock: (String) -> Unit) {
        private val sb = StringBuilder()
        fun add(t: String) {
            sb.append(t)
            while (true) {
                val i = sb.indexOf(MARK)
                if (i < 0) break
                val block = sb.substring(0, i); sb.delete(0, i + MARK.length)
                onBlock(block)
            }
            if (sb.length > 1_000_000) sb.setLength(0)
        }
    }

    fun status(end: Adb.R?, blocks: Int): String = when (end) {
        Adb.R.Approval -> "onay bekliyor"
        Adb.R.Slow -> "yavaş, yeniden deneniyor"
        Adb.R.Unreachable -> if (blocks > 0) "yeniden bağlanıyor" else "kapalı"
        is Adb.R.Out -> if (blocks > 0) "bağlı" else "hata"
        null -> "hata"
    }

    /**
     * Sonraki denemeye kadar beklenecek süre. Yalnızca gerçekten onay istenen durumda uzun beklenir
     * (sürüşte onay penceresi tekrar tekrar çıkmasın); gecikme ve kopmada hemen yeniden bağlanılır.
     */
    fun retryMs(end: Adb.R?, blocks: Int, fails: Int, worked: Boolean, directOk: Boolean): Long = when {
        end == Adb.R.Approval -> if (directOk) 300_000 else 6_000
        blocks > 0 -> 300
        end == Adb.R.Unreachable && !worked && directOk -> 30_000
        else -> (2_000L * fails.coerceAtLeast(1)).coerceAtMost(10_000)
    }
}
