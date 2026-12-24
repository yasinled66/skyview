package com.arabaos.launcher.media

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.MutableContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.arabaos.launcher.net.SafeTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

/**
 * YouTube Music'in resmi web sayfası, Multimedya ekranının içinde. Tek bir oynatıcı vardır; harita ekranına
 * geçince müzik sürer. Hesap bilgisi istenmez: Google, uygulama içi sayfada oturum açmaya izin vermez.
 */
object MusicWeb {
    data class State(val title: String? = null, val artist: String? = null, val playing: Boolean = false,
        val ready: Boolean = false, val blocked: Boolean = false, val positionMs: Long = 0, val durationMs: Long = 0)

    const val HOME = "https://music.youtube.com"
    private val main by lazy { Handler(Looper.getMainLooper()) }
    private var web: WebView? = null
    private var holder: MutableContextWrapper? = null
    private val _started = MutableStateFlow(false)
    val started: StateFlow<Boolean> = _started
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state
    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice

    /** Oynatıcının içinde kalabilen adresler (site ve onay sayfası) */
    internal fun inside(scheme: String?, host: String?): Boolean =
        scheme == "https" && (host == "youtube.com" || host?.endsWith(".youtube.com") == true || host == "consent.google.com")

    private const val BLOCKED = "YouTube bu bağlantıda oturum açılmasını istiyor; şarkı burada çalmaz. YouTube Music uygulamasını açın ya da telefondan Bluetooth ile dinleyin."
    private const val READ = "(function(){var v=document.querySelector('video');var m=navigator.mediaSession&&navigator.mediaSession.metadata;" +
        "var b=document.querySelector('ytmusic-player-bar');function q(s){var e=b&&b.querySelector(s);return e?e.textContent.trim():''}" +
        "var l=false;try{var y=document.querySelector('#movie_player'),z=y&&y.getPlayerResponse&&y.getPlayerResponse();" +
        "l=!!(z&&z.playabilityStatus&&z.playabilityStatus.status=='LOGIN_REQUIRED')}catch(e){}" +
        "return {l:l,t:(m&&m.title)||q('.title'),a:(m&&m.artist)||q('.byline').split('•')[0].trim(),p:!!(v&&!v.paused&&!v.ended)," +
        "r:!!(v&&(v.currentSrc||v.src)),c:v?v.currentTime:0,d:v&&isFinite(v.duration)?v.duration:0}})()"

    internal fun parse(json: String?): State = runCatching {
        val o = JSONObject(json ?: return State())
        val ready = o.optBoolean("r")
        State(o.optString("t").takeIf { ready && it.isNotBlank() }, o.optString("a").takeIf { ready && it.isNotBlank() }, ready && o.optBoolean("p"), ready, o.optBoolean("l"),
            (o.optDouble("c", 0.0) * 1000).toLong(), (o.optDouble("d", 0.0) * 1000).toLong())
    }.getOrDefault(State())

    private val poll: Runnable = object : Runnable {
        override fun run() {
            val w = web ?: return
            w.evaluateJavascript(READ) {
                if (web === w) {
                    val s = parse(it); _state.value = s
                    if (s.blocked) _notice.value = BLOCKED else if (_notice.value == BLOCKED) _notice.value = null
                }
            }
            main.postDelayed(this, if (_state.value.playing) 1000 else 2000)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun start(activity: Context) {
        if (web != null) { holder?.baseContext = activity; return }
        val h = MutableContextWrapper(activity)
        val w = runCatching { WebView(h) }.getOrNull()
        if (w == null) { _notice.value = "Bu ekranda Android WebView yok. YouTube Music uygulamasını deneyin."; return }
        with(w.settings) {
            javaScriptEnabled = true; domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false // paneldeki oynat düğmesi için
            useWideViewPort = true; loadWithOverviewMode = true
            allowFileAccess = false; allowContentAccess = false
        }
        w.webChromeClient = WebChromeClient()
        w.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView, url: String?, icon: Bitmap?) {
                _notice.value = if (SafeTime.systemWrong()) "Aracın tarihi yanlış. Tarih düzelince Yenile'ye dokunun." else null
            }
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (!request.isForMainFrame || inside(request.url.scheme, request.url.host)) return false
                _notice.value = if (request.url.host == "accounts.google.com") "Google burada oturum açmaya izin vermiyor. Kendi listeleriniz için YouTube Music uygulamasını açın."
                    else "Bu bağlantı oynatıcının içinde açılmaz."
                return true
            }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) _notice.value = if (SafeTime.systemWrong()) "Aracın tarihi yanlış. Tarih düzelince Yenile'ye dokunun."
                    else "Sayfa yüklenemedi. İnterneti kontrol edip Yenile'ye dokunun."
            }
            override fun onReceivedSslError(view: WebView, handler: android.webkit.SslErrorHandler, error: android.net.http.SslError) {
                handler.cancel() // güvenlik denetimi atlanmaz
                _notice.value = if (SafeTime.systemWrong()) "Aracın tarihi yanlış, güvenli bağlantı kurulamadı. Tarih düzelince Yenile'ye dokunun."
                    else "Güvenli bağlantı kurulamadı."
            }
            // Sayfanın süreci kapanırsa SkyView kapanmasın
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                stop(); _notice.value = "Oynatıcı kapandı. Yeniden başlatabilirsiniz."
                return true
            }
        }
        web = w; holder = h
        _started.value = true
        w.loadUrl(HOME)
        main.removeCallbacks(poll); main.post(poll)
    }

    /** Oynatıcıyı ekrandaki alana koyar */
    internal fun attach(): WebView? = web?.also { (it.parent as? ViewGroup)?.removeView(it) }
    internal fun detach(app: Context) { web?.let { (it.parent as? ViewGroup)?.removeView(it) }; holder?.baseContext = app.applicationContext }

    fun reload() { _notice.value = null; web?.let { if (it.url.isNullOrEmpty() || !inside(Uri.parse(it.url).scheme, Uri.parse(it.url).host)) it.loadUrl(HOME) else it.reload() } }
    fun back() { web?.let { if (it.canGoBack()) it.goBack() } }

    fun stop() {
        main.removeCallbacks(poll)
        web?.let { (it.parent as? ViewGroup)?.removeView(it); it.destroy() }
        web = null; holder = null; _started.value = false; _state.value = State(); _notice.value = null
    }

    private fun run(js: String): Boolean {
        val w = web ?: return false
        w.evaluateJavascript(js) { main.removeCallbacks(poll); main.postDelayed(poll, 300) }
        return true
    }
    fun play() = _state.value.ready && run("(function(){var v=document.querySelector('video');if(v)v.play()})()")
    fun pause() = _state.value.ready && run("(function(){var v=document.querySelector('video');if(v)v.pause()})()")
    fun next() = _state.value.ready && run("(function(){var e=document.querySelector('ytmusic-player-bar .next-button');if(e)e.click()})()")
    fun previous() = _state.value.ready && run("(function(){var e=document.querySelector('ytmusic-player-bar .previous-button');if(e)e.click()})()")

    /** Yalnızca cihaz testi için: denetimler deneme sayfasında sınanır */
    internal fun loadForTest(html: String) { web?.loadDataWithBaseURL("https://music.youtube.com/deneme", html, "text/html", "utf-8", null) }
    internal fun evaluate(js: String, done: (String?) -> Unit) { web?.evaluateJavascript(js) { done(it) } ?: done(null) }
}
