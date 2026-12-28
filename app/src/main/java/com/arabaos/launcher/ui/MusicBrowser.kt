package com.arabaos.launcher.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.embed.Embed
import com.arabaos.launcher.media.MusicWeb

/** YouTube Music'te oturum açmak için kurulu gerçek tarayıcı. SkyView hesap ya da şifre görmez; oturum tarayıcıda kalır. */
internal object MusicBrowser {
    private const val HOME = "https://music.youtube.com"
    private fun intent() = Intent(Intent.ACTION_VIEW, Uri.parse(HOME)).addCategory(Intent.CATEGORY_BROWSABLE)

    /** Google girişi bu tarayıcılarda bilinen biçimde çalışır; önce bunlar, yoksa kurulu ilk tarayıcı */
    private val known = listOf("com.opera.browser", "org.mozilla.firefox", "com.android.chrome", "org.mozilla.fennec_fdroid", "com.microsoft.emmx", "com.brave.browser")

    fun find(c: Context): String? { Prefs.init(c); return pick(installed(c), used()) }
    internal fun installed(c: Context): List<String> {
        // Her adresi açabilenler tarayıcıdır (yalnızca YouTube bağlantısı açan uygulamalar sayılmaz)
        val any = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)
        return runCatching { c.packageManager.queryIntentActivities(any, android.content.pm.PackageManager.MATCH_ALL) }.getOrDefault(emptyList())
            .filter { it.activityInfo.exported }.map { it.activityInfo.packageName }.filter { it != c.packageName }
    }
    /** WebView kabuğu olan basit tarayıcılarda Google girişi çalışmaz; tanınmayan varsa yine Firefox önerilir */
    internal fun pick(installed: List<String>, used: String? = null): String? = known.filter { it in installed }.let { all -> all.firstOrNull { it == used } ?: all.firstOrNull() }

    fun open(c: Context): Boolean {
        val pkg = find(c) ?: return false
        return runCatching { c.startActivity(intent().setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }

    /** Kullanıcı oturum sayfasını bu tarayıcıda en az bir kez açtı mı */
    fun usedBy(pkg: String) = used() == pkg
    fun used(): String? = Prefs.getString("music_browser_pkg")
    fun markUsed(pkg: String) { Prefs.putString("music_browser_pkg", pkg); com.arabaos.launcher.media.MediaPackages.musicBrowser = pkg }

    /** Bu çalışmada YouTube içteki oynatıcıdan en az bir kez oturum istedi: sonraki şarkılar doğrudan oturumlu tarayıcıda açılır */
    var inAppBlocked = false

    /** Şarkıyı, kullanıcının oturum açtığı tarayıcıda ve medya panelinin içinde açar. Öyle bir tarayıcı yoksa false. */
    fun playInside(c: Context, id: String, video: Boolean): Boolean {
        val pkg = signedIn(c) ?: return false
        MusicWeb.stop()
        showAccount(video)
        Embed.route(c, Embed.MUSIC, Embed.WEB + pkg, BlockedSong.url(id, video)) { BlockedSong.full(c, pkg, id, video) }
        return true
    }

    /** YT Music'e dokununca kendiliğinden açılacak oturumlu tarayıcı; yoksa null */
    fun signedIn(c: Context): String? { Prefs.init(c); return find(c)?.takeIf { usedBy(it) && Embed.usable(c) } }
}
