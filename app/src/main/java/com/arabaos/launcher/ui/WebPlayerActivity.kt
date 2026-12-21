package com.arabaos.launcher.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * YouTube Music / Spotify uygulaması kurulu değilse web oynatıcısını açar.
 * Giriş bilgileri (çerezler) WebView'da saklanır; bir kez giriş yapmak yeter.
 * Ekrandan çıkınca müzik çalmaya devam eder (geri tuşu sayfayı kapatmaz, SkyView'a döner).
 */
class WebPlayerActivity : Activity() {
    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            loadWithOverviewMode = true
            useWideViewPort = true
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.webViewClient = WebViewClient()
        web.webChromeClient = WebChromeClient()
        setContentView(web)
        if (savedInstanceState == null) web.loadUrl(intent.getStringExtra(EXTRA_URL) ?: "https://music.youtube.com")
        else web.restoreState(savedInstanceState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_URL)?.let { if (!web.url.orEmpty().startsWith(it)) web.loadUrl(it) }
    }

    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); web.saveState(outState) }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else moveTaskToBack(true) // sayfa açık kalır, müzik sürer
    }

    override fun onDestroy() { CookieManager.getInstance().flush(); web.destroy(); super.onDestroy() }

    companion object {
        private const val EXTRA_URL = "url"
        fun open(context: Context, url: String) {
            context.startActivity(
                Intent(context, WebPlayerActivity::class.java).putExtra(EXTRA_URL, url)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            )
        }
    }
}
