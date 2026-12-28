package com.arabaos.launcher.media

import com.arabaos.launcher.settings.MediaSource

/** Bir kaynağın gerçek oturumundan okunan durum. Bilinmeyen alan null kalır, uydurulmaz. */
data class MediaState(
    val source: MediaSource,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val durationMs: Long? = null,
    val positionMs: Long? = null,
    val isPlaying: Boolean = false,
    val connected: Boolean = false,
    val canPlay: Boolean = false,
    val canPause: Boolean = false,
    val canSkipNext: Boolean = false,
    val canSkipPrevious: Boolean = false,
)

/**
 * Komutlar yalnızca kaynak o an destekliyorsa gönderilir. true: komut kaynağa iletildi
 * (parçanın gerçekten değiştiği getState() ile görülür); false: desteklenmiyor ya da iletilemedi.
 */
interface MediaBridge {
    fun getState(): MediaState
    fun play(): Boolean
    fun pause(): Boolean
    fun next(): Boolean
    fun previous(): Boolean
    fun release()
}

/** Paket adından kaynak türü (saf fonksiyon, test edilir) */
object MediaPackages {
    /** Kullanıcının YouTube Music oturumunu açtığı tarayıcı: orada çalan, YT Music sayılır */
    @Volatile var musicBrowser: String? = null
    fun source(pkg: String?): MediaSource {
        val p = pkg?.lowercase() ?: return MediaSource.NONE
        return when {
            p == musicBrowser?.lowercase() -> MediaSource.YTMUSIC
            // Sesli asistanın boş oturumu müzik değildir
            "googlequicksearchbox" in p || "assistant" in p -> MediaSource.NONE
            "youtube.music" in p -> MediaSource.YTMUSIC
            "spotify" in p -> MediaSource.SPOTIFY
            "bt" in p.split('.') || "btmusic" in p || "bluetooth" in p || "a2dp" in p -> MediaSource.BLUETOOTH
            com.arabaos.launcher.apps.AppLauncher.isRadioPackage(p) -> MediaSource.RADIO
            else -> MediaSource.OTHER
        }
    }

    /** "FM 98.4", "98,4 MHz" gibi yazıdan frekans; FM bandı (87.5–108) dışı ya da başka sayı frekans sayılmaz */
    fun fmFrequency(text: String?): Double? {
        val t = text ?: return null
        return Regex("(?<![\\d.,])(\\d{2,3})[.,](\\d{1,2})(?![\\d.,])").findAll(t)
            .mapNotNull { "${it.groupValues[1]}.${it.groupValues[2]}".toDoubleOrNull() }.firstOrNull { it in 87.5..108.0 }
    }
}
