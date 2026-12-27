package com.arabaos.launcher.media

/** "Burada devam et": telefondaki şarkıyı araçta arayıp açmanın saf kuralları */
internal object ContinueHere {
    /** Aranacak yazı; parça adı yoksa arama yapılmaz */
    fun query(title: String?, artist: String?): String? =
        title?.takeIf { it.isNotBlank() }?.let { listOfNotNull(it, artist?.takeIf(String::isNotBlank)).joinToString(" ").take(150) }

    /**
     * Kaldığı saniye yalnızca açılan parça büyük olasılıkla aynıysa uygulanır (süreler en çok 5 sn farklı).
     * Başka sürüm ya da reklam açıldıysa null: baştan çalar.
     */
    fun seekSeconds(phonePositionMs: Long, phoneDurationMs: Long, carDurationMs: Long): Long? {
        if (phoneDurationMs <= 0 || kotlin.math.abs(carDurationMs - phoneDurationMs) > 5_000) return null
        return (phonePositionMs / 1000).takeIf { it >= 5 && phonePositionMs < phoneDurationMs - 10_000 }
    }
}
