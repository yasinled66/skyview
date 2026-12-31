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
        val ready: Boolean = false, val blocked: Boolean = false, val positionMs: Long = 0, val durationMs: Long = 0, val ended: Boolean = false,
        /** YouTube'un oturum istediği şarkının kimliği */
        val blockedId: String? = null)

    const val HOME = "https://music.youtube.com"
    /** Eski web oynatıcısında YouTube Music sayfası boş kalırsa açılan sade sayfa */
    internal const val LITE = "https://m.youtube.com"
    private var lite = false
    private var loadFailed = false
    /** Sayfanın verdiği ilk hata (nedeni ekranda göstermek için) */
    @Volatile var pageError: String? = null; private set
    private fun version() = runCatching { WebView.getCurrentWebViewPackage()?.versionName }.getOrNull() ?: "bilinmiyor"
    private val blankCheck = Runnable {
        val w = web ?: return@Runnable
        if (lite || loadFailed || SafeTime.systemWrong() || Uri.parse(w.url ?: "").host != "music.youtube.com") return@Runnable
        w.evaluateJavascript("document.querySelectorAll('ytmusic-app *').length") { n ->
            if (web === w && !lite && blank(n)) { lite = true; w.loadUrl(LITE) }
        }
    }
    internal fun blank(count: String?) = (count?.toIntOrNull() ?: 0) < 50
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

    private const val BLOCKED = "YouTube bu şarkı için oturum açılmasını istiyor; burada çalmaz. Oturum açtığınız tarayıcıda ya da YouTube Music uygulamasında açın veya telefondan Bluetooth ile dinleyin."
    private const val READ = "(function(){var v=document.querySelector('video');var m=navigator.mediaSession&&navigator.mediaSession.metadata;" +
        "var b=document.querySelector('ytmusic-player-bar');function q(s){var e=b&&b.querySelector(s);return e?e.textContent.trim():''}" +
        "var l=false,i='';try{var y=document.querySelector('#movie_player'),z=y&&y.getPlayerResponse&&y.getPlayerResponse();" +
        "l=!!(z&&z.playabilityStatus&&z.playabilityStatus.status=='LOGIN_REQUIRED');" +
        "if(l)i=(z.videoDetails&&z.videoDetails.videoId)||new URLSearchParams(location.search).get('v')||''}catch(e){}" +
        "return {l:l,i:i,t:(m&&m.title)||q('.title'),a:(m&&m.artist)||q('.byline').split('•')[0].trim(),p:!!(v&&!v.paused&&!v.ended)," +
        "r:!!(v&&(v.currentSrc||v.src)),e:!!(v&&v.ended),c:v?v.currentTime:0,d:v&&isFinite(v.duration)?v.duration:0}})()"

    private val ID = Regex("[\\w-]{11}")
    internal fun parse(json: String?): State = runCatching {
        val o = JSONObject(json ?: return State())
        val ready = o.optBoolean("r")
        State(o.optString("t").takeIf { ready && it.isNotBlank() }, o.optString("a").takeIf { ready && it.isNotBlank() }, ready && o.optBoolean("p"), ready, o.optBoolean("l"),
            (o.optDouble("c", 0.0) * 1000).toLong(), (o.optDouble("d", 0.0) * 1000).toLong(), o.optBoolean("e"),
            o.optString("i").takeIf { o.optBoolean("l") && ID.matches(it) })
    }.getOrDefault(State())

    /** SkyView listesinden açılan parça ve içinde bulunduğu liste */
    private var queue: List<Track> = emptyList()
    private var videoPage = false
    /** Açık olan, YouTube sekmesindeki bir video mu (şarkı değil) */
    internal val videoOpen: Boolean get() = videoPage
    /** Yeni sayfa istendi ama henüz gelmedi: eski sayfanın "oturum gerekli" yanıtı yeni şarkıya sayılmaz */
    private var switching = false
    private var endHandled = false
    private val _current = MutableStateFlow<Track?>(null)
    val current: StateFlow<Track?> = _current
    private val _shuffle = MutableStateFlow(false)
    val shuffle: StateFlow<Boolean> = _shuffle
    private val _repeat = MutableStateFlow(false)
    val repeat: StateFlow<Boolean> = _repeat

    internal fun watchUrl(id: String, plain: Boolean) = "${if (plain) LITE else HOME}/watch?v=${Uri.encode(id)}"

    fun open(activity: Context, track: Track, list: List<Track>, video: Boolean) {
        start(activity)
        val w = web ?: return
        queue = list; videoPage = video; pending = null
        load(w, track)
    }

    private fun load(w: WebView, track: Track) {
        _current.value = track; endHandled = false
        _state.value = State(); switching = true
        MediaLibrary.played(track)
        w.loadUrl(watchUrl(track.id, videoPage || lite))
    }

    private fun step(delta: Int): Boolean {
        val w = web ?: return false
        val id = _current.value?.id ?: return false
        val to = PlayOrder.step(queue.size, queue.indexOfFirst { it.id == id }, delta, _shuffle.value) { (0 until it).random() } ?: return false
        load(w, queue[to])
        return true
    }

    fun toggleShuffle() { _shuffle.value = !_shuffle.value }
    fun toggleRepeat() { _repeat.value = !_repeat.value; loop() }
    private fun loop() { web?.evaluateJavascript("(function(){var v=document.querySelector('video');if(v)v.loop=${_repeat.value}})()", null) }
    fun seek(ms: Long) = _state.value.ready && run("(function(){var v=document.querySelector('video');if(v)v.currentTime=${ms / 1000}})()")

    /** "Burada devam et": arama sayfasındaki ilk sonucu açar, aynı kayıtsa kaldığı saniyeye gider */
    private class Pending(val positionMs: Long, val durationMs: Long, val until: Long) { var clicked = false }
    private var pending: Pending? = null
    private const val FIRST = "(function(){if(location.pathname!='/search')return false;" +
        "var b=document.querySelector('ytmusic-card-shelf-renderer ytmusic-play-button-renderer,ytmusic-shelf-renderer ytmusic-responsive-list-item-renderer ytmusic-play-button-renderer');" +
        "if(!b)return false;b.click();return true})()"

    fun continueSong(activity: Context, query: String, positionMs: Long, durationMs: Long) {
        start(activity)
        val w = web ?: return
        queue = emptyList(); _current.value = null; videoPage = false
        _state.value = State(); switching = true
        pending = Pending(positionMs, durationMs, android.os.SystemClock.elapsedRealtime() + 40_000)
        w.loadUrl("$HOME/search?q=" + Uri.encode(query))
    }

    private fun follow(w: WebView, s: State) {
        val p = pending ?: return
        if (android.os.SystemClock.elapsedRealtime() > p.until) { pending = null; return }
        if (!p.clicked) w.evaluateJavascript(FIRST) { if (it == "true") p.clicked = true }
        else if (s.playing) ContinueHere.seekSeconds(p.positionMs, p.durationMs, s.durationMs)?.let {
            pending = null
            w.evaluateJavascript("(function(){var v=document.querySelector('video');if(v)v.currentTime=$it})()", null)
        }
    }

    private val poll: Runnable = object : Runnable {
        override fun run() {
            val w = web ?: return
            w.evaluateJavascript(READ) {
                if (web === w) {
                    val read = parse(it).let { r -> if (switching) r.copy(blocked = false, blockedId = null) else r }
                    // Sayfa parça adını bildirmiyorsa listede seçilen ad gösterilir
                    val track = _current.value
                    val s = if (read.ready && read.title == null && track != null) read.copy(title = track.title, artist = track.channel) else read
                    _state.value = s
                    follow(w, s)
                    if (_repeat.value) loop()
                    if (!s.ended) endHandled = false else if (!endHandled) { endHandled = true; step(1) }
                    if (s.blocked) _notice.value = BLOCKED else if (_notice.value == BLOCKED) _notice.value = null
                }
            }
            main.postDelayed(this, when {
                _state.value.playing -> 1000L
                w.parent == null && pending == null && !switching && !_state.value.ready -> 10000L
                else -> 2000L
            })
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
        w.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(m: android.webkit.ConsoleMessage): Boolean {
                if (m.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR && pageError == null) pageError = m.message().take(160)
                return false
            }
        }
        w.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView, url: String?, icon: Bitmap?) {
                loadFailed = false; switching = false
                _notice.value = if (SafeTime.systemWrong()) "Aracın tarihi yanlış. Tarih düzelince Yenile'ye dokunun."
                    else if (lite) "YouTube Music sayfası bu aracın web oynatıcısında (sürüm ${version()}) açılmadı; yerine YouTube'un sade sayfası açıldı." else null
            }
            override fun onPageFinished(view: WebView, url: String?) {
                if (!lite) { main.removeCallbacks(blankCheck); main.postDelayed(blankCheck, 20_000) }
            }
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (!request.isForMainFrame || inside(request.url.scheme, request.url.host)) return false
                _notice.value = if (request.url.host == "accounts.google.com") "Google bu alanda oturum açmaya izin vermiyor. Yukarıdaki Oturum aç düğmesine dokunun: tarayıcıda açılır."
                    else "Bu bağlantı oynatıcının içinde açılmaz."
                return true
            }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) loadFailed = true
                if (request.isForMainFrame) _notice.value = if (SafeTime.systemWrong()) "Aracın tarihi yanlış. Tarih düzelince Yenile'ye dokunun."
                    else "Sayfa yüklenemedi. İnterneti kontrol edip Yenile'ye dokunun."
            }
            override fun onReceivedSslError(view: WebView, handler: android.webkit.SslErrorHandler, error: android.net.http.SslError) {
                handler.cancel() // güvenlik denetimi atlanmaz
                loadFailed = true
                _notice.value = if (SafeTime.systemWrong()) "Aracın tarihi yanlış, güvenli bağlantı kurulamadı. Tarih düzelince Yenile'ye dokunun."
                    else "Güvenli bağlantı kurulamadı."
            }
            // Sayfanın süreci kapanırsa SkyView kapanmasın
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                stop(); _notice.value = "Oynatıcı kapandı. Yeniden başlatabilirsiniz."
                return true
            }
        }
        web = w; holder = h; lite = false; loadFailed = false; pageError = null; videoPage = false; switching = false
        _started.value = true
        w.loadUrl(HOME)
        main.removeCallbacks(poll); main.post(poll)
    }

    /** Oynatıcıyı ekrandaki alana koyar */
    internal fun attach(): WebView? = web?.also {
        (it.parent as? ViewGroup)?.removeView(it)
        main.removeCallbacks(poll)
        main.post(poll)
    }
    internal fun detach(app: Context) { web?.let { (it.parent as? ViewGroup)?.removeView(it) }; holder?.baseContext = app.applicationContext }

    fun reload() { _notice.value = null; web?.let { if (it.url.isNullOrEmpty() || !inside(Uri.parse(it.url).scheme, Uri.parse(it.url).host)) it.loadUrl(HOME) else it.reload() } }
    fun back() { web?.let { if (it.canGoBack()) it.goBack() } }

    fun stop() {
        main.removeCallbacks(poll); main.removeCallbacks(blankCheck)
        web?.let { (it.parent as? ViewGroup)?.removeView(it); it.destroy() }
        web = null; holder = null; pending = null; queue = emptyList(); _current.value = null; _started.value = false; _state.value = State(); _notice.value = null
    }

    private fun run(js: String): Boolean {
        val w = web ?: return false
        w.evaluateJavascript(js) { main.removeCallbacks(poll); main.postDelayed(poll, 300) }
        return true
    }
    fun play() = _state.value.ready && run("(function(){var v=document.querySelector('video');if(v)v.play()})()")
    fun pause() = _state.value.ready && run("(function(){var v=document.querySelector('video');if(v)v.pause()})()")
    fun next() = step(1) || _state.value.ready && run("(function(){var e=document.querySelector('ytmusic-player-bar .next-button');if(e)e.click()})()")
    fun previous() = step(-1) || _state.value.ready && run("(function(){var e=document.querySelector('ytmusic-player-bar .previous-button');if(e)e.click()})()")

    /** Yalnızca cihaz testi için: denetimler deneme sayfasında sınanır */
    internal fun loadForTest(html: String) { queue = emptyList(); _current.value = null; lite = false; loadFailed = true; main.removeCallbacks(blankCheck); web?.loadDataWithBaseURL("https://music.youtube.com/deneme", html, "text/html", "utf-8", null) }
    internal fun evaluate(js: String, done: (String?) -> Unit) { web?.evaluateJavascript(js) { done(it) } ?: done(null) }
}
