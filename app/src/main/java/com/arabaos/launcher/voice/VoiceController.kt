package com.arabaos.launcher.voice

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService

sealed interface VoiceUi {
    data object Hidden : VoiceUi
    data class Downloading(val progress: Float) : VoiceUi
    data object Preparing : VoiceUi
    data class Listening(val partial: String) : VoiceUi
    data class Done(val heard: String, val reply: String) : VoiceUi
    data class Failed(val message: String) : VoiceUi
}

/** Mikrofon düğmesinin arkasındaki akış: model hazırla → dinle → komutu çalıştır → cevap ver. */
object VoiceController {
    private const val SAMPLE_RATE = 16000f
    private const val LISTEN_TIMEOUT_MS = 7000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _ui = MutableStateFlow<VoiceUi>(VoiceUi.Hidden)
    val ui: StateFlow<VoiceUi> = _ui

    private var model: Model? = null
    private var service: SpeechService? = null
    private var recognizer: Recognizer? = null
    private var busy: Job? = null
    private var hideJob: Job? = null

    // --- "Hey SkyView" uyandırma: çevrimdışı, yalnızca seslenme sözlerini tanıyan dar dilbilgisiyle dinler ---
    private var wakeSvc: SpeechService? = null
    private var wakeRec: Recognizer? = null
    private var wakeApp: Context? = null
    private var wakeHandler: ((String) -> String)? = null
    private val _wakeOn = MutableStateFlow(false)
    /** Uyandırma dinlemesi şu an açık mı (ekranda gösterilir) */
    val wakeListening: StateFlow<Boolean> = _wakeOn

    /** Ayardan açılınca çağrılır; mikrofon izni yoksa ya da model inmemişse sessizce başlamaz */
    fun startWake(context: Context, name: String, onHeard: (String) -> String) {
        val app = context.applicationContext
        wakeApp = app; wakeHandler = onHeard; wakeName = name
        if (wakeSvc != null || service != null || busy?.isActive == true) return
        if (androidx.core.content.ContextCompat.checkSelfPermission(app, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        scope.launch {
            try {
                val m = model ?: if (VoskModel.isReady(app)) withContext(Dispatchers.IO) { Model(VoskModel.dir(app).absolutePath) }.also { model = it } else return@launch
                if (wakeSvc != null || service != null) return@launch
                val n = name.lowercase(java.util.Locale("tr", "TR")).trim()
                // Türkçe modelde "hey" ve "sky" var, "view" yok: "Hey SkyView" de "hey sky" olarak duyulur
                val grammar = org.json.JSONArray(listOfNotNull("hey sky", "hey sky view", n.takeIf { it.isNotEmpty() && it != "skyview" }?.let { "hey $it" }, "[unk]")).toString()
                val rec = Recognizer(m, SAMPLE_RATE, grammar)
                val svc = SpeechService(rec, SAMPLE_RATE)
                wakeRec = rec; wakeSvc = svc; _wakeOn.value = true
                svc.startListening(object : RecognitionListener {
                    private fun check(h: String?, key: String) {
                        val t = field(h, key)
                        if (t.contains("hey sky") || (n.isNotEmpty() && t.contains("hey $n"))) {
                            stopWake()
                            wakeHandler?.let { toggle(app, it) }
                        }
                    }
                    override fun onPartialResult(hypothesis: String?) = check(hypothesis, "partial")
                    override fun onResult(hypothesis: String?) = check(hypothesis, "text")
                    override fun onFinalResult(hypothesis: String?) = check(hypothesis, "text")
                    override fun onError(exception: Exception?) { stopWake() }
                    override fun onTimeout() { stopWake(); resumeWake() }
                })
            } catch (e: Exception) {
                android.util.Log.w("SKYA_DIAG", "uyandırma başlatılamadı", e); stopWake()
            }
        }
    }
    private var wakeName = ""
    @Volatile var wakeWanted = false

    fun stopWake() {
        wakeSvc?.let { runCatching { it.stop(); it.shutdown() } }
        wakeSvc = null
        runCatching { wakeRec?.close() }
        wakeRec = null
        _wakeOn.value = false
    }

    /** Komut bitince uyandırma dinlemesine geri dön */
    private fun resumeWake() {
        if (!wakeWanted) return
        val app = wakeApp ?: return
        val h = wakeHandler ?: return
        scope.launch { delay(1500); if (service == null && busy?.isActive != true) startWake(app, wakeName, h) }
    }

    /** Düğmeye basınca: dinlemiyorsa başlatır, dinliyorsa iptal eder. */
    fun toggle(context: Context, onHeard: (String) -> String) {
        if (service != null || busy?.isActive == true) { cancel(); return }
        stopWake() // mikrofon aynı anda iki dinleyiciye verilmez
        hideJob?.cancel()
        val app = context.applicationContext
        busy = scope.launch {
            try {
                val m = model ?: loadModel(app)
                listen(m, onHeard)
            } catch (e: Exception) {
                fail("Ses tanıma başlatılamadı: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    fun cancel() {
        busy?.cancel()
        release()
        _ui.value = VoiceUi.Hidden
        resumeWake()
    }

    fun dismiss() { if (service == null) _ui.value = VoiceUi.Hidden }

    private suspend fun loadModel(app: Context): Model {
        if (!VoskModel.isReady(app)) {
            _ui.value = VoiceUi.Downloading(0f)
            VoskModel.ensure(app) { p -> _ui.value = VoiceUi.Downloading(p) }
        }
        _ui.value = VoiceUi.Preparing
        return try {
            withContext(Dispatchers.IO) { Model(VoskModel.dir(app).absolutePath) }.also { model = it }
        } catch (e: Exception) {
            VoskModel.reset(app) // bozuk dosya: bir sonraki denemede yeniden indir
            throw e
        }
    }

    private fun listen(m: Model, onHeard: (String) -> String) {
        val rec = Recognizer(m, SAMPLE_RATE)
        val svc = SpeechService(rec, SAMPLE_RATE)
        recognizer = rec
        service = svc
        _ui.value = VoiceUi.Listening("")
        var partial = ""

        svc.startListening(object : RecognitionListener {
            override fun onPartialResult(hypothesis: String?) {
                if (service !== svc) return
                partial = field(hypothesis, "partial")
                _ui.value = VoiceUi.Listening(partial)
            }

            override fun onResult(hypothesis: String?) {
                val text = field(hypothesis, "text")
                if (text.isNotBlank()) finish(svc, text, onHeard)
            }

            override fun onFinalResult(hypothesis: String?) =
                finish(svc, field(hypothesis, "text").ifBlank { partial }, onHeard)

            override fun onError(exception: Exception?) {
                if (service !== svc) return
                release()
                fail("Mikrofon hatası: ${exception?.message ?: ""}")
            }

            override fun onTimeout() = finish(svc, partial, onHeard)
        }, LISTEN_TIMEOUT_MS)
    }

    private fun finish(svc: SpeechService, text: String, onHeard: (String) -> String) {
        if (service !== svc) return // zaten bitti
        release()
        if (text.isBlank()) {
            fail("Anlayamadım, tekrar deneyin")
            return
        }
        val reply = onHeard(text)
        _ui.value = VoiceUi.Done(text, reply)
        Speaker.say(reply)
        hideLater()
        resumeWake()
    }

    private fun release() {
        service?.let {
            it.stop()
            it.shutdown()
        }
        service = null
        recognizer?.close()
        recognizer = null
    }

    private fun fail(message: String) {
        _ui.value = VoiceUi.Failed(message)
        hideLater()
        resumeWake()
    }

    private fun hideLater() {
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(4000)
            dismiss()
        }
    }

    private fun field(json: String?, key: String): String =
        runCatching { JSONObject(json ?: "{}").optString(key) }.getOrDefault("").trim()
}
