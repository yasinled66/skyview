package com.arabaos.launcher.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.webkit.*
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.arabaos.launcher.net.SafeTime

/** Last resort when neither a player nor a browser can open the selected music site. */
class WebPlayerActivity : Activity() {
    private var web: WebView? = null
    private lateinit var notice: TextView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val actions = LinearLayout(this)
        fun action(label: String, run: () -> Unit) {
            actions.addView(Button(this).apply { text = label; setOnClickListener { run() } })
        }
        action("SkyView’a dön") { finish() }
        action("Yenile") { web?.loadUrl(startUrl()) ?: recreate() }
        action("Bluetooth") { openBluetooth(this) }
        action("Tarih ve saat") {
            runCatching { startActivity(Intent(Settings.ACTION_DATE_SETTINGS)) }.onFailure {
                Toast.makeText(this, "Araç ayarlarından tarih ve saati düzeltin.", Toast.LENGTH_LONG).show()
            }
        }
        layout.addView(actions)
        notice = TextView(this).apply { setPadding(20, 6, 20, 6); textSize = 16f }
        layout.addView(notice)
        setContentView(layout)
        val player = runCatching { WebView(this) }.getOrNull()
        if (player == null) {
            notice.text = "Android WebView kullanılamıyor. Telefonda müziği başlatıp Bluetooth’u seçin veya araca uyumlu bir tarayıcı yükleyin."
            return
        }
        web = player
        layout.addView(player, LinearLayout.LayoutParams(-1, 0, 1f))
        with(player.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            loadWithOverviewMode = true
            useWideViewPort = true
            allowFileAccess = false
            allowContentAccess = false
        }
        player.webChromeClient = WebChromeClient()
        player.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView, url: String?, icon: android.graphics.Bitmap?) {
                notice.text = if (SafeTime.systemWrong()) "Android tarihi yanlış. Tarihi düzeltip Yenile’ye dokunun."
                else "Oturum açmak için resmi uygulamayı veya tarayıcıyı kullanın."
            }
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (!request.isForMainFrame) return false
                val uri = request.url
                if (uri.scheme != "https") return true
                if (uri.host != "accounts.google.com") return false
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }.onFailure {
                    notice.text = "Google oturumu için tarayıcı gerekiyor. Telefonda YouTube Music’i açıp Bluetooth’u seçebilirsiniz."
                }
                return true
            }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) notice.text =
                    if (SafeTime.systemWrong()) "Tarih ve saati düzeltip Yenile’ye dokunun."
                    else "Sayfa yüklenemedi. İnterneti ve Android WebView sürümünü kontrol edin veya Bluetooth’u seçin."
            }
        }
        if (savedInstanceState == null || player.restoreState(savedInstanceState) == null)
            player.loadUrl(startUrl())
    }

    private fun startUrl() = intent.getStringExtra(EXTRA_URL) ?: "https://music.youtube.com"

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        web?.let { if (!it.url.orEmpty().startsWith(startUrl())) it.loadUrl(startUrl()) }
    }
    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); web?.saveState(outState) }
    @Deprecated("Android 9")
    override fun onBackPressed() {
        val player = web
        if (player != null && player.canGoBack()) player.goBack() else finish()
    }
    override fun onDestroy() {
        web?.let {
            CookieManager.getInstance().flush()
            (it.parent as? android.view.ViewGroup)?.removeView(it)
            it.destroy()
        }
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_URL = "url"
        fun open(context: Context, url: String) {
            context.startActivity(intent(context, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
        }
        fun intent(context: Context, url: String): Intent = Intent(context, WebPlayerActivity::class.java).putExtra(EXTRA_URL, url)
    }
}
