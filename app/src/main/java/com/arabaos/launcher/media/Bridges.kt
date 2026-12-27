package com.arabaos.launcher.media

import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import com.arabaos.launcher.radio.RadioPlayer
import com.arabaos.launcher.settings.MediaSource
import com.arabaos.launcher.telemetry.BluetoothInfo

/** Android MediaSession üzerinden çalışan kaynakların ortak kısmı. Hesaba erişmez, yalnızca açık oturumu kullanır. */
abstract class SessionBridge(protected val context: Context, private val source: MediaSource) : MediaBridge {
    protected val controller: MediaController? get() = MediaRepo.controllerFor(source, context.packageName)

    override fun getState(): MediaState {
        val c = controller ?: return MediaState(source)
        val m = c.metadata
        val st = c.playbackState
        val a = st?.actions ?: 0L
        fun can(vararg f: Long) = f.any { a and it != 0L }
        val pos = MediaRepo.progressOf(c)
        return MediaState(
            source = source,
            title = m?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() },
            artist = m?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() },
            album = m?.getString(MediaMetadata.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() },
            durationMs = pos?.second, positionMs = pos?.first,
            isPlaying = st?.state == PlaybackState.STATE_PLAYING,
            connected = true,
            canPlay = can(PlaybackState.ACTION_PLAY, PlaybackState.ACTION_PLAY_PAUSE),
            canPause = can(PlaybackState.ACTION_PAUSE, PlaybackState.ACTION_PLAY_PAUSE),
            canSkipNext = can(PlaybackState.ACTION_SKIP_TO_NEXT),
            canSkipPrevious = can(PlaybackState.ACTION_SKIP_TO_PREVIOUS),
        )
    }

    private fun send(allowed: Boolean, f: MediaController.TransportControls.() -> Unit): Boolean {
        val c = controller
        if (!allowed || c == null) return false
        return runCatching { c.transportControls.f() }.isSuccess
    }

    override fun play() = send(getState().canPlay) { play() }
    override fun pause() = send(getState().canPause) { pause() }
    override fun next() = send(getState().canSkipNext) { skipToNext() }
    override fun previous() = send(getState().canSkipPrevious) { skipToPrevious() }
    override fun release() {} // dinleyiciler MediaRepo'da; bildirim erişimi kapanınca bırakılır
}

class SpotifyBridge(context: Context) : SessionBridge(context, MediaSource.SPOTIFY)

/** YouTube Music: uygulama çalıyorsa onun oturumu, değilse SkyView içindeki oynatıcı */
class YtMusicBridge(context: Context) : SessionBridge(context, MediaSource.YTMUSIC) {
    /** Oturum isteyen sayfa çalan bir oynatıcı sayılmaz */
    private fun web() = MusicWeb.state.value.takeIf { it.ready && !it.blocked && (it.playing || !super.getState().isPlaying) }
    override fun getState(): MediaState {
        val w = web() ?: return super.getState()
        return MediaState(MediaSource.YTMUSIC, title = w.title, artist = w.artist,
            durationMs = w.durationMs.takeIf { it > 0 }, positionMs = w.positionMs.takeIf { w.durationMs > 0 },
            isPlaying = w.playing, connected = true, canPlay = !w.playing, canPause = w.playing, canSkipNext = true, canSkipPrevious = true)
    }
    override fun play() = if (web() != null) MusicWeb.play() else super.play()
    override fun pause() = if (web() != null) MusicWeb.pause() else super.pause()
    override fun next() = if (web() != null) MusicWeb.next() else super.next()
    override fun previous() = if (web() != null) MusicWeb.previous() else super.previous()
}

/** Aracın Bluetooth müzik oturumu (AVRCP). connected: müzik oturumu var ya da medya profili bağlı. */
class BluetoothMediaBridge(context: Context) : SessionBridge(context, MediaSource.BLUETOOTH) {
    override fun getState(): MediaState {
        val s = super.getState()
        return if (s.connected) s else s.copy(connected = BluetoothInfo.read().mediaConnected == true)
    }
}

/** SkyView internet radyosu; çalmıyorsa aracın radyo uygulamasının oturumu (varsa). MCU'ya komut gönderilmez. */
class RadioBridge(context: Context) : SessionBridge(context, MediaSource.RADIO) {
    private fun own() = RadioPlayer.state.value.takeIf { it.station != null && !it.station.id.startsWith("local:") }

    /** Aracın radyo uygulaması frekansı oturumunda yayınlıyorsa okunur; yoksa null */
    fun fmFrequency(): Double? = super.getState().let { s -> listOf(s.title, s.artist, s.album).firstNotNullOfOrNull(MediaPackages::fmFrequency) }
    /** Frekans olmayan ad (RDS ya da istasyon adı) */
    fun fmName(): String? = super.getState().let { s -> listOf(s.title, s.artist).firstOrNull { it != null && MediaPackages.fmFrequency(it) == null } }
    fun fmState(): MediaState = super.getState()
    fun fmNext() = super.next()
    fun fmPrevious() = super.previous()

    override fun getState(): MediaState {
        val r = own() ?: return super.getState()
        val many = RadioPlayer.canStep()
        return MediaState(MediaSource.RADIO, title = r.station?.name, isPlaying = r.playing, connected = true,
            canPlay = !r.playing, canPause = r.playing, canSkipNext = many, canSkipPrevious = many)
    }
    override fun play(): Boolean = if (own() != null) RadioPlayer.setPlaying(true) else super.play()
    override fun pause(): Boolean = if (own() != null) RadioPlayer.setPlaying(false) else super.pause()
    override fun next(): Boolean = if (own() != null) RadioPlayer.canStep().also { if (it) RadioPlayer.step(1) } else super.next()
    override fun previous(): Boolean = if (own() != null) RadioPlayer.canStep().also { if (it) RadioPlayer.step(-1) } else super.previous()
}

/** USB / yerel dosyalar: SkyView'un kendi oynatıcısı */
class UsbMediaBridge : MediaBridge {
    private fun own() = RadioPlayer.state.value.takeIf { it.station?.id?.startsWith("local:") == true }
    override fun getState(): MediaState {
        val r = own() ?: return MediaState(MediaSource.USB)
        val p = RadioPlayer.progress(); val many = RadioPlayer.canStep()
        return MediaState(MediaSource.USB, title = r.station?.name, durationMs = p?.second, positionMs = p?.first,
            isPlaying = r.playing, connected = true, canPlay = !r.playing, canPause = r.playing, canSkipNext = many, canSkipPrevious = many)
    }
    override fun play() = own() != null && RadioPlayer.setPlaying(true)
    override fun pause() = own() != null && RadioPlayer.setPlaying(false)
    override fun next() = own() != null && RadioPlayer.canStep().also { if (it) RadioPlayer.step(1) }
    override fun previous() = own() != null && RadioPlayer.canStep().also { if (it) RadioPlayer.step(-1) }
    override fun release() {}
}

/** Diğer müzik uygulamaları (YouTube Music, Yandex Music…) */
class OtherMediaBridge(context: Context) : SessionBridge(context, MediaSource.OTHER)

/** Hangi kaynağın gösterileceğini seçer: önce çalan, sonra kullanıcının seçtiği, sonra bağlı olan. */
class MediaHub(context: Context) {
    val radio = RadioBridge(context); val bluetooth = BluetoothMediaBridge(context)
    val spotify = SpotifyBridge(context); val usb = UsbMediaBridge(); val other = OtherMediaBridge(context)
    val ytMusic = YtMusicBridge(context)
    private val all: List<Pair<MediaSource, MediaBridge>> = listOf(
        MediaSource.YTMUSIC to ytMusic, MediaSource.USB to usb, MediaSource.RADIO to radio, MediaSource.BLUETOOTH to bluetooth, MediaSource.OTHER to other, MediaSource.SPOTIFY to spotify)

    fun bridge(s: MediaSource): MediaBridge? = all.firstOrNull { it.first == s }?.second

    fun active(preferred: MediaSource): Pair<MediaSource, MediaState> {
        val states = all.map { it.first to it.second.getState() }
        return pick(states, preferred)
    }

    fun release() = all.forEach { it.second.release() }

    companion object {
        fun pick(states: List<Pair<MediaSource, MediaState>>, preferred: MediaSource): Pair<MediaSource, MediaState> =
            states.firstOrNull { it.second.isPlaying && it.first == preferred }
                ?: states.firstOrNull { it.second.isPlaying }
                ?: states.firstOrNull { it.first == preferred && it.second.connected }
                ?: states.firstOrNull { it.second.connected && it.second.title != null }
                ?: (MediaSource.NONE to MediaState(MediaSource.NONE))
    }
}
