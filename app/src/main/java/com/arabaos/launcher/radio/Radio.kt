package com.arabaos.launcher.radio

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.info.httpGet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class Station(val id: String, val name: String, val url: String, val tags: String)

/**
 * İstasyon listesi radio-browser.info'dan gelir (ücretsiz, açık topluluk veritabanı).
 * Adresler gönüllülerce girilir; bazı istasyonlar çalışmayabilir.
 */
object RadioRepo {
    private const val API = "https://de1.api.radio-browser.info/json/stations/search"

    suspend fun popular(): List<Station> = fetch("countrycode=TR&order=votes&reverse=true&limit=80&hidebroken=true")

    suspend fun search(name: String): List<Station> =
        fetch("name=" + Uri.encode(name) + "&countrycode=TR&order=votes&reverse=true&limit=60&hidebroken=true")

    suspend fun byTag(tag: String): List<Station> =
        fetch("tag=" + Uri.encode(tag) + "&countrycode=TR&order=votes&reverse=true&limit=60&hidebroken=true")

    private suspend fun fetch(query: String): List<Station> = withContext(Dispatchers.IO) {
        val arr = JSONArray(httpGet("$API?$query"))
        (0 until arr.length()).map { arr.getJSONObject(it) }.mapNotNull { o ->
            val url = o.optString("url_resolved").ifBlank { o.optString("url") }
            if (url.isBlank()) null
            else Station(o.getString("stationuuid"), o.optString("name").trim(), url, o.optString("tags"))
        }.distinctBy { it.name.lowercase() }
    }

    // --- Favoriler (cihazda saklanır) ---
    fun favorites(): List<Station> {
        val raw = Prefs.getString("radio_favs") ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).map { arr.getJSONObject(it) }.map {
            Station(it.getString("id"), it.getString("name"), it.getString("url"), it.optString("tags"))
        }
    }

    fun isFavorite(s: Station) = favorites().any { it.id == s.id }

    fun toggleFavorite(s: Station) {
        val list = favorites().toMutableList()
        if (list.removeAll { it.id == s.id }.not()) list.add(s)
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name).put("url", it.url).put("tags", it.tags)) }
        Prefs.putString("radio_favs", arr.toString())
    }
}

data class RadioState(val station: Station? = null, val playing: Boolean = false, val buffering: Boolean = false, val error: String? = null)

/** Tek bir radyo çalar; uygulama açık kaldığı sürece başka ekrana geçince de çalmaya devam eder. */
object RadioPlayer {
    private var player: ExoPlayer? = null
    // Kullanıcı radyoyu açık istiyor mu (kopmalarda yeniden bağlanmak için)
    @Volatile private var want = false
    private var retries = 0
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private val _state = MutableStateFlow(RadioState())
    val state: StateFlow<RadioState> = _state

    /** Direksiyon/araç tuşlarıyla istasyon değiştirmek için sıra: son açılan liste (yoksa favoriler) */
    @Volatile var playlist: List<Station> = emptyList()
    private var appCtx: Context? = null
    private var session: android.media.session.MediaSession? = null

    /**
     * Android müzik oturumu: direksiyondaki ileri/geri/oynat/duraklat tuşları ve aracın kendi medya ekranı
     * radyoyu bu oturum üzerinden kontrol eder. Ses açma/kısma aracın kendisindedir.
     */
    private fun session(context: Context): android.media.session.MediaSession = session ?: android.media.session.MediaSession(context.applicationContext, "SkyAycaRadyo").also { ms ->
        ms.setCallback(object : android.media.session.MediaSession.Callback() {
            override fun onPlay() { if (player?.isPlaying != true) toggle() }
            override fun onPause() { if (player?.isPlaying == true) toggle() }
            override fun onStop() { stop() }
            override fun onSkipToNext() { step(+1) }
            override fun onSkipToPrevious() { step(-1) }
        })
        @Suppress("DEPRECATION")
        ms.setFlags(android.media.session.MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or android.media.session.MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS)
        session = ms
        // Durum her değiştiğinde oturuma bildir (araç ekranı ve direksiyon tuşları güncel kalsın)
        kotlinx.coroutines.MainScope().launch { _state.collect { runCatching { publishSession() } } }
    }

    private fun publishSession() {
        val ms = session ?: return
        val st = _state.value
        val ps = when { st.playing -> android.media.session.PlaybackState.STATE_PLAYING; st.buffering -> android.media.session.PlaybackState.STATE_BUFFERING
            st.station != null -> android.media.session.PlaybackState.STATE_PAUSED; else -> android.media.session.PlaybackState.STATE_STOPPED }
        ms.setPlaybackState(android.media.session.PlaybackState.Builder()
            .setActions(android.media.session.PlaybackState.ACTION_PLAY or android.media.session.PlaybackState.ACTION_PAUSE or android.media.session.PlaybackState.ACTION_PLAY_PAUSE or
                android.media.session.PlaybackState.ACTION_STOP or android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT or android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS)
            .setState(ps, android.media.session.PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f).build())
        st.station?.let { ms.setMetadata(android.media.MediaMetadata.Builder()
            .putString(android.media.MediaMetadata.METADATA_KEY_TITLE, it.name)
            .putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, if (it.id.startsWith("local:")) "USB / yerel müzik" else "SkyView internet radyosu").build()) }
        ms.isActive = st.station != null && (st.playing || st.buffering || want)
    }

    /** Sıradaki/önceki istasyon (direksiyon tuşu) */
/** USB ya da cihazdaki müzik dosyalarını (kullanıcının seçtiği) sırayla çalar; aynı oynatıcı, aynı direksiyon tuşları */
    fun playLocal(context: Context, files: List<Station>) {
        if (files.isEmpty()) return
        playlist = files
        play(context, files[0])
    }

    fun step(dir: Int) {
        val c = appCtx ?: return
        val list = playlist.ifEmpty { RadioRepo.favorites() }
        if (list.isEmpty()) return
        val i = list.indexOfFirst { it.id == _state.value.station?.id }
        play(c, list[((if (i < 0) 0 else i + dir) % list.size + list.size) % list.size])
    }

    private fun get(context: Context): ExoPlayer = player ?: ExoPlayer.Builder(context.applicationContext).build().also { p ->
        // true: diğer müzik uygulamalarıyla ses odağını paylaşır (biri çalınca öteki durur)
        p.setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
            true,
        )
        p.setWakeMode(C.WAKE_MODE_NETWORK)
        p.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.value = _state.value.copy(playing = isPlaying, buffering = false)
                if (isPlaying) { retries = 0; _state.value = _state.value.copy(error = null) }
            }
            override fun onPlaybackStateChanged(state: Int) {
                _state.value = _state.value.copy(buffering = state == Player.STATE_BUFFERING)
                // Canlı yayın kendiliğinden biterse (sunucu bağlantıyı kapattı) yeniden bağlan
                // USB/yerel dosya bitince sıradaki parçaya geçilir; canlı yayın bitince yeniden bağlanılır
                if (state == Player.STATE_ENDED && want) { if (_state.value.station?.id?.startsWith("local:") == true) step(1) else reconnect("Yayın kesildi") }
            }
            override fun onPlayerError(error: PlaybackException) {
                // Sertifika hatası beklemekle düzelmez (çoğu zaman araç saati yanlış): sistemi yormadan dur
                val ssl = generateSequence<Throwable>(error) { it.cause }.any { it is javax.net.ssl.SSLException || it is java.security.cert.CertificateException }
                if (ssl) { want = false; _state.value = _state.value.copy(playing = false, buffering = false, error = "Güvenli bağlantı kurulamadı (sertifika). Aracın tarih ve saatini kontrol edin.") }
                else if (want && retries < 8) reconnect("Bağlantı koptu")
                else _state.value = _state.value.copy(playing = false, buffering = false, error = "Bu istasyon şu an çalmıyor")
            }
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS)
                    _state.value = _state.value.copy(error = "Ses aracın başka bir uygulamasına geçti; devam için ▶ basın")
                if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY)
                    _state.value = _state.value.copy(error = "Ses çıkışı değişti; devam için ▶ basın")
            }
        })
        player = p
    }

    fun play(context: Context, s: Station) {
        appCtx = context.applicationContext
        session(context)
        val p = get(context)
        want = true; retries = 0
        if (!s.id.startsWith("local:")) Prefs.putString("radio_last", JSONObject().put("id", s.id).put("name", s.name).put("url", s.url).put("tags", s.tags).toString())
        _state.value = RadioState(station = s, buffering = true)
        p.setMediaItem(MediaItem.fromUri(s.url))
        p.prepare()
        p.play()
    }

    fun isPlaying() = player?.isPlaying == true

    /** Önceki/sonraki için en az iki kayıt var mı */
    fun canStep() = playlist.ifEmpty { RadioRepo.favorites() }.size > 1

    /** İstenen duruma getirir; çalınacak bir şey yoksa false */
    fun setPlaying(on: Boolean): Boolean {
        if (player == null) { val last = lastStation() ?: return false; val c = appCtx ?: return false; if (on) play(c, last); return on }
        if (isPlaying() != on) toggle()
        return true
    }

    /** Son çalınan internet radyosu (uygulama kapanınca da hatırlanır) */
    fun lastStation(): Station? = runCatching {
        JSONObject(Prefs.getString("radio_last") ?: return null).let { Station(it.getString("id"), it.getString("name"), it.getString("url"), it.optString("tags")) }
    }.getOrNull()

    /** Yerel/USB dosyada konum ve süre (ms); canlı radyoda null */
    fun progress(): Pair<Long, Long>? {
        val p = player ?: return null
        if (_state.value.station?.id?.startsWith("local:") != true) return null
        val d = p.duration.takeIf { it > 0 } ?: return null
        return p.currentPosition.coerceIn(0L, d) to d
    }

    fun toggle() {
        val p = player ?: return
        if (p.isPlaying) { want = false; p.pause() } else {
            want = true
            // Canlı yayında uzun duraklamadan sonra eski tampon çalmasın: canlıya dön
            if (p.playbackState == Player.STATE_IDLE || p.playbackState == Player.STATE_ENDED) p.prepare()
            p.seekToDefaultPosition(); p.play()
        }
    }

    /** Kopan yayına artan aralıklarla yeniden bağlanır (2, 4, 8, 16, 30 sn; en çok 8 deneme) */
    private fun reconnect(why: String) {
        val p = player ?: return
        retries++
        val wait = (1_000L shl retries).coerceAtMost(30_000L)
        _state.value = _state.value.copy(playing = false, buffering = true, error = "$why, yeniden bağlanılıyor ($retries)…")
        main.removeCallbacksAndMessages(null)
        main.postDelayed({ if (want) { p.prepare(); p.seekToDefaultPosition(); p.play() } }, wait)
    }

    fun stop() {
        want = false; main.removeCallbacksAndMessages(null)
        player?.stop()
        _state.value = _state.value.copy(playing = false, buffering = false)
    }
}
