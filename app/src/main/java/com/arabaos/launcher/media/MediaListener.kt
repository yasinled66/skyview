package com.arabaos.launcher.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat
import com.arabaos.launcher.settings.MediaSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class NowPlaying(
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val isPlaying: Boolean,
    val sourcePackage: String,
    val album: String? = null,
)

/**
 * Hangi uygulama müzik çalıyorsa (YouTube Music, Spotify, Bluetooth...) onu okur ve kontrol eder.
 * Android'in resmi MediaSession sistemi kullanılır; kullanıcının "Bildirim erişimi" izni vermesi gerekir.
 * Bütün açık oturumlar izlenir: Spotify, Bluetooth ve araç radyosu ayrı ayrı okunabilir.
 */
object MediaRepo {
    private val _now = MutableStateFlow<NowPlaying?>(null)
    val nowPlaying: StateFlow<NowPlaying?> = _now
    /** Herhangi bir oturum değişince artar (kaynak kaynak okuyan ekranlar yenilensin) */
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version

    private var controller: MediaController? = null
    private val watched = LinkedHashMap<MediaSession.Token, Pair<MediaController, MediaController.Callback>>()

    fun hasPermission(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    internal fun onSessions(list: List<MediaController>?) {
        val now = list.orEmpty()
        val keep = now.map { it.sessionToken }.toSet()
        watched.keys.filter { it !in keep }.forEach(::drop)
        now.forEach { c ->
            if (c.sessionToken in watched) return@forEach
            val cb = object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) = changed()
                override fun onPlaybackStateChanged(state: PlaybackState?) = changed()
                override fun onSessionDestroyed() { drop(c.sessionToken); changed() }
            }
            c.registerCallback(cb)
            watched[c.sessionToken] = c to cb
        }
        changed()
    }

    private fun drop(t: MediaSession.Token) { watched.remove(t)?.let { (c, cb) -> runCatching { c.unregisterCallback(cb) } } }

    /** Bildirim erişimi kapanınca bütün dinleyiciler bırakılır, eski parça ekranda kalmaz */
    internal fun clear() { watched.keys.toList().forEach(::drop); changed() }

    private fun changed() {
        val all = watched.values.map { it.first }
        // Çalan oturum önce; yoksa şu anki oturum korunur, o da yoksa ilk oturum
        controller = all.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: all.firstOrNull { it.sessionToken == controller?.sessionToken } ?: all.firstOrNull()
        _now.value = controller?.let(::describe)
        _version.value++
    }

    private fun describe(c: MediaController): NowPlaying {
        val m = c.metadata
        return NowPlaying(
            title = m?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() } ?: "Bilinmeyen parça",
            artist = m?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: m?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "",
            art = ArtCache.of(c.packageName, m),
            isPlaying = c.playbackState?.state == PlaybackState.STATE_PLAYING,
            sourcePackage = c.packageName,
            album = m?.getString(MediaMetadata.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() },
        )
    }

    /** Verilen kaynağın açık oturumu (kendi radyomuz hariç); çalan varsa o */
    fun controllerFor(source: MediaSource, ownPackage: String): MediaController? = watched.values.map { it.first }
        .filter { it.packageName != ownPackage && MediaPackages.source(it.packageName) == source }
        .let { l -> l.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: l.firstOrNull() }

    fun nowFor(source: MediaSource, ownPackage: String): NowPlaying? = controllerFor(source, ownPackage)?.let(::describe)

    fun playPause() {
        val c = controller ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
        else c.transportControls.play()
    }

    /** Çalan parçanın konumu ve süresi (ms); oturum süre vermiyorsa null */
    fun progress(): Pair<Long, Long>? = controller?.let(::progressOf)

    internal fun progressOf(c: MediaController): Pair<Long, Long>? {
        val dur = c.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val st = c.playbackState ?: return null
        if (dur <= 0L) return null
        var pos = st.position
        if (st.state == PlaybackState.STATE_PLAYING && st.lastPositionUpdateTime > 0)
            pos += ((android.os.SystemClock.elapsedRealtime() - st.lastPositionUpdateTime) * st.playbackSpeed).toLong()
        return pos.coerceIn(0L, dur) to dur
    }

    /** Oturumun o an izin verdiği komutlar; oturum bildirmiyorsa 0 (hiçbiri) */
    fun currentActions(): Long = controller?.playbackState?.actions ?: 0L
    fun isConnected() = controller != null
    fun play() { controller?.transportControls?.play() }
    fun pause() { controller?.transportControls?.pause() }

    fun next() { controller?.transportControls?.skipToNext() }
    fun previous() { controller?.transportControls?.skipToPrevious() }
}

/** Albüm kapakları: en çok 512 px'e küçültülür, son 6 kapak bellekte tutulur; bellek azalınca boşaltılır */
object ArtCache {
    private const val MAX = 512
    private val cache = object : LinkedHashMap<String, Bitmap>(8, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Bitmap>?) = size > 6
    }

    @Synchronized fun clear() = cache.clear()

    @Synchronized fun of(pkg: String, m: MediaMetadata?): Bitmap? {
        m ?: return null
        val src = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: m.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON) ?: return null
        // Kapak sonradan değişebilir: boyut ve kimlik anahtara girer
        val key = "$pkg|${m.getString(MediaMetadata.METADATA_KEY_TITLE)}|${m.getString(MediaMetadata.METADATA_KEY_ARTIST)}|${src.width}x${src.height}|${src.generationId}"
        return cache.getOrPut(key) {
            val big = maxOf(src.width, src.height)
            if (big <= MAX) src else runCatching {
                Bitmap.createScaledBitmap(src, (src.width * MAX / big).coerceAtLeast(1), (src.height * MAX / big).coerceAtLeast(1), true)
            }.getOrDefault(src)
        }
    }
}

class MediaListener : NotificationListenerService() {
    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { MediaRepo.onSessions(it) }

    override fun onListenerConnected() {
        runCatching {
            val msm = getSystemService(MediaSessionManager::class.java)
            val me = ComponentName(this, MediaListener::class.java)
            msm.addOnActiveSessionsChangedListener(sessionsListener, me)
            MediaRepo.onSessions(msm.getActiveSessions(me))
        }
    }

    override fun onListenerDisconnected() = release()
    override fun onDestroy() { release(); super.onDestroy() }

    private fun release() {
        runCatching { getSystemService(MediaSessionManager::class.java).removeOnActiveSessionsChangedListener(sessionsListener) }
        MediaRepo.clear()
    }
}
