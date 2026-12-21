package com.arabaos.launcher.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * Sesli cevap ve navigasyon tarifi. Konuşurken radyo/müziğin sesi kısılır, bitince geri açılır.
 * Araçta Türkçe ses paketi yoksa [status] bunu bildirir; yazılar ekranda yine görünür.
 */
object Speaker : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var audio: AudioManager? = null
    private var ready = false
    private var pending: String? = null

    /** null: hazır; aksi halde ekranda gösterilecek uyarı */
    private val _status = MutableStateFlow<String?>("Ses hazırlanıyor")
    val status: StateFlow<String?> = _status

    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val focus by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs).build()
    }

    fun init(context: Context) {
        if (tts != null) return
        audio = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) { _status.value = "Araçta konuşma motoru yok: sesli tarif verilemiyor"; return }
        val t = tts ?: return
        val r = t.setLanguage(Locale("tr", "TR"))
        ready = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
        _status.value = if (ready) null else "Araçta Türkçe ses paketi yok: sesli tarif verilemiyor"
        t.setAudioAttributes(attrs)
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { release() }
            @Deprecated("eski API") override fun onError(id: String?) { release() }
        })
        applyPrefs()
        pending?.let { say(it) }
        pending = null
    }

    // --- Ayça ses ayarları (Ayarlar panelinden) ---
    /** Cihazdaki Türkçe sesler (kadın/erkek ayrımı ses paketinin verdiği seslere bağlıdır) */
    fun turkishVoices(): List<android.speech.tts.Voice> =
        runCatching { tts?.voices?.filter { it.locale.language == "tr" }?.sortedBy { it.name } }.getOrNull().orEmpty()
    fun engineName(): String? = runCatching { tts?.defaultEngine }.getOrNull()
    fun isReady() = ready

    fun applyPrefs() {
        val t = tts ?: return
        val p = com.arabaos.launcher.data.Prefs
        runCatching { t.setSpeechRate(p.getString("tts_rate")?.toFloatOrNull() ?: 1f) }
        runCatching { t.setPitch(p.getString("tts_pitch")?.toFloatOrNull() ?: 1f) }
        p.getString("tts_voice")?.let { name -> turkishVoices().firstOrNull { it.name == name }?.let { v -> runCatching { t.voice = v } } }
    }
    private fun volume() = com.arabaos.launcher.data.Prefs.getString("tts_vol")?.toFloatOrNull() ?: 1f

    private fun release() { audio?.abandonAudioFocusRequest(focus) }

    fun say(text: String) {
        if (!ready) { pending = text; return }
        audio?.requestAudioFocus(focus) // radyo/müzik sesi kısılsın
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, android.os.Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume()) }, "skyayca")
    }
}
