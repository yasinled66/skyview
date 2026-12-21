package com.arabaos.launcher.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.arabaos.launcher.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Kendi kendini güncelleme. GitHub'daki son sürümün skyview.json dosyasına bakar:
 *   {"versionCode": 5, "versionName": "0.5.0", "apk": "https://...apk", "notes": "..."}
 * Yeni sürüm varsa APK'yı indirir ve Android'in kurulum ekranını açar. Kurulumu kullanıcı onaylar;
 * Android bu onayı her zaman ister. Aynı imzalı olmayan APK'yı Android zaten kurmaz.
 */
object Updater {
    data class Info(val versionCode: Int, val versionName: String, val apkUrl: String, val notes: String, val sha256: String? = null)

    private const val REPO = "yasinled66/skyview"
    /** Android 9 (targetSdk 28) derlemesi mi? O zaman güncellemede -a9 APK'sı seçilir */
    private val isA9: Boolean get() = BuildConfig.VERSION_NAME.endsWith("-a9")

    /** Hata türünü açıkça söyler: SSL, HTTP, ağ */
    fun explain(t: Throwable): String {
        val chain = generateSequence(t) { it.cause }.toList()
        val ssl = chain.firstOrNull { it is javax.net.ssl.SSLException || it is java.security.cert.CertificateException }
        val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        return when {
            ssl != null -> "SSL hatası: ${ssl.message ?: ssl.javaClass.simpleName}" +
                if (year < 2025) " (aracın tarihi $year görünüyor; tarih/saati düzeltin)" else ""
            chain.any { it is java.net.UnknownHostException } -> "İnternet yok ya da adres bulunamadı"
            chain.any { it is java.net.SocketTimeoutException } -> "Bağlantı zaman aşımı"
            t.message?.startsWith("HTTP ") == true -> "Sunucu hatası: ${t.message}"
            else -> t.message ?: t.javaClass.simpleName
        }
    }

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data object UpToDate : State
        data class Available(val info: Info) : State
        data class Downloading(val info: Info, val percent: Int) : State
        data class Installing(val info: Info) : State
        data class Failed(val message: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state

    val currentVersion: String get() = BuildConfig.VERSION_NAME

    /** Yeni sürüm var mı? (internet yoksa sessizce Failed olur) */
    suspend fun check() {
        if (_state.value is State.Downloading || _state.value is State.Installing) return
        _state.value = State.Checking
        _state.value = runCatching {
            val info = withContext(Dispatchers.IO) { latest() }
            android.util.Log.i("SKYA_DIAG", "güncelleme: sunucu ${info.versionCode} / bu ${BuildConfig.VERSION_CODE}")
            if (info.versionCode > BuildConfig.VERSION_CODE) State.Available(info) else State.UpToDate
        }.getOrElse {
            android.util.Log.w("SKYA_DIAG", "güncelleme denetimi: ${explain(it)}")
            State.Failed("Güncelleme denetlenemedi: ${explain(it)}")
        }
    }

    fun dismiss() { _state.value = State.Idle }

    /**
     * Son sürüm: GitHub Releases API (api.github.com/repos/…/releases/latest). Sürüm karşılaştırması için
     * sürümün skyview.json dosyasındaki versionCode kullanılır. API'ye ulaşılamazsa doğrudan skyview.json.
     * Erişim anahtarı kullanılmaz (açık depo).
     */
    private fun latest(): Info {
        val rel = runCatching { JSONObject(get("https://api.github.com/repos/$REPO/releases/latest")) }
            .onFailure { android.util.Log.w("SKYA_DIAG", "Releases API: ${explain(it)}; skyview.json deneniyor") }.getOrNull()
        val assets = rel?.optJSONArray("assets")
        fun asset(pred: (String) -> Boolean): JSONObject? {
            if (assets == null) return null
            for (i in 0 until assets.length()) { val a = assets.getJSONObject(i); if (pred(a.getString("name"))) return a }
            return null
        }
        val jsonUrl = asset { it == "skyview.json" }?.getString("browser_download_url") ?: BuildConfig.UPDATE_JSON_URL
        val j = JSONObject(get(jsonUrl))
        val apkAsset = asset { it.startsWith("SkyView") && it.endsWith(".apk") && it.contains("-a9") == isA9 }
        val apkUrl = apkAsset?.getString("browser_download_url")
            ?: (if (isA9) j.optString("apk_a9").takeIf { it.isNotBlank() } else null) ?: j.getString("apk")
        // SHA-256: önce GitHub'ın verdiği özet ("sha256:…"), yoksa skyview.json
        val sha = apkAsset?.optString("digest")?.removePrefix("sha256:")?.takeIf { it.length == 64 }
            ?: j.optString(if (isA9) "sha256_a9" else "sha256").takeIf { it.length == 64 }
        return Info(j.getInt("versionCode"), j.getString("versionName") + if (isA9) "-a9" else "", apkUrl,
            rel?.optString("body")?.takeIf { it.isNotBlank() } ?: j.optString("notes"), sha?.lowercase())
    }

    private fun sha256(file: File): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { inp -> val b = ByteArray(64 * 1024); while (true) { val n = inp.read(b); if (n < 0) break; md.update(b, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    @Suppress("DEPRECATION")
    private fun signerOf(pi: android.content.pm.PackageInfo?): Set<String> =
        pi?.signatures?.map { sig -> java.security.MessageDigest.getInstance("SHA-256").digest(sig.toByteArray()).joinToString("") { "%02x".format(it) } }?.toSet() ?: emptySet()

    /** İndir ve kurulum ekranını aç. Bilinmeyen kaynak izni yoksa önce o ayar ekranını açar. */
    suspend fun downloadAndInstall(context: Context, info: Info) {
        val app = context.applicationContext
        if (Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
            runCatching {
                app.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            _state.value = State.Failed("Önce açılan ekranda \"Bu kaynaktan izin ver\"i açın, sonra tekrar İndir'e basın.")
            return
        }
        _state.value = State.Downloading(info, 0)
        val result = runCatching {
            val file = withContext(Dispatchers.IO) { download(app, info) }
            // İnen dosya gerçekten SkyView'ın daha yeni bir sürümü mü?
            @Suppress("DEPRECATION")
            val pkg = app.packageManager.getPackageArchiveInfo(file.path, 0)
                ?: error("İnen dosya geçerli bir APK değil")
            check(pkg.packageName == app.packageName) { "İnen dosya SkyView değil" }
            @Suppress("DEPRECATION")
            check(pkg.versionCode > BuildConfig.VERSION_CODE) { "İnen sürüm daha yeni değil" }
            // Dosya bozulmadı mı / değiştirilmedi mi? (SHA-256)
            info.sha256?.let { want -> val got = sha256(file); check(got == want) { "SHA-256 uyuşmuyor (indirme bozuk olabilir)" } }
                ?: android.util.Log.w("SKYA_DIAG", "güncelleme: SHA-256 bilgisi yok, yalnızca imza denetlendi")
            // Aynı anahtarla mı imzalı? Değilse Android zaten kurmaz; önceden açıkça söyle
            @Suppress("DEPRECATION")
            val newSig = signerOf(app.packageManager.getPackageArchiveInfo(file.path, android.content.pm.PackageManager.GET_SIGNATURES))
            @Suppress("DEPRECATION")
            val mySig = signerOf(app.packageManager.getPackageInfo(app.packageName, android.content.pm.PackageManager.GET_SIGNATURES))
            check(newSig.isNotEmpty() && newSig == mySig) { "İmza uyuşmuyor; bu APK güncelleme olarak kurulamaz" }
            withContext(Dispatchers.IO) { install(app, file, app.packageName) }
        }
        _state.value = result.fold(
            onSuccess = { State.Installing(info) },
            onFailure = { State.Failed("Güncelleme olmadı: ${explain(it)}") },
        )
    }

    /** Başka bir uygulamayı (ör. Aurora Store) resmî adresinden indirip kurulum ekranını açar */
    suspend fun installExternal(context: Context, name: String, apkUrl: String) {
        val app = context.applicationContext
        if (Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
            runCatching {
                app.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            _state.value = State.Failed("Önce açılan ekranda \"Bu kaynaktan izin ver\"i açın, sonra tekrar deneyin.")
            return
        }
        val info = Info(0, name, apkUrl, "")
        _state.value = State.Downloading(info, 0)
        val r = runCatching {
            val url = if (apkUrl.startsWith("fdroid:")) withContext(Dispatchers.IO) {
                val pkg = apkUrl.removePrefix("fdroid:")
                val code = JSONObject(get("https://f-droid.org/api/v1/packages/$pkg")).getInt("suggestedVersionCode")
                "https://f-droid.org/repo/${pkg}_$code.apk"
            } else apkUrl
            val file = withContext(Dispatchers.IO) { download(app, info.copy(apkUrl = url)) }
            @Suppress("DEPRECATION")
            app.packageManager.getPackageArchiveInfo(file.path, 0) ?: error("İnen dosya geçerli bir APK değil")
            withContext(Dispatchers.IO) { install(app, file, null) }
        }
        _state.value = r.fold({ State.Installing(info) }, { State.Failed("$name kurulamadı: ${it.message ?: it.javaClass.simpleName}") })
    }

    private fun download(context: Context, info: Info): File {
        val dir = File(context.cacheDir, "update").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, "skyview-${info.versionCode}.apk")
        val c = open(info.apkUrl)
        try {
            val total = c.contentLengthLong
            var done = 0L
            var lastPct = -1
            c.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val pct = (done * 100 / total).toInt()
                            if (pct != lastPct) { lastPct = pct; _state.value = State.Downloading(info, pct) }
                        }
                    }
                }
            }
            if (total > 0 && done != total) error("İndirme yarım kaldı")
        } finally {
            c.disconnect()
        }
        return out
    }

    private fun install(context: Context, file: File, pkgName: String?) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            .apply { pkgName?.let { setAppPackageName(it) }; setSize(file.length()) }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            file.inputStream().use { input ->
                session.openWrite("skyview.apk", 0, file.length()).use { output ->
                    input.copyTo(output, 64 * 1024)
                    session.fsync(output)
                }
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getBroadcast(
                context, id, Intent(context, InstallResultReceiver::class.java), flags,
            )
            session.commit(pi.intentSender)
        }
    }

    internal fun onInstallResult(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // Android'in "Bu uygulama güncellensin mi?" ekranı
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PackageInstaller.STATUS_SUCCESS -> _state.value = State.Idle
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "bilinmeyen hata"
                _state.value = State.Failed("Kurulum hatası: $msg")
            }
        }
    }

    private fun open(url: String): HttpURLConnection {
        // GitHub indirmeleri başka bir adrese yönlendirir; yönlendirmeleri elle izle (en çok 5)
        var target = url
        repeat(5) {
            val c = URL(target).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", "SkyView/${BuildConfig.VERSION_NAME}")
            val code = c.responseCode
            if (code in 300..399) {
                val loc = c.getHeaderField("Location") ?: error("Yönlendirme adresi yok")
                c.disconnect()
                target = URL(URL(target), loc).toString()
                require(target.startsWith("https://")) { "Güvenli olmayan indirme adresi" }
            } else {
                if (code != 200) { c.disconnect(); error("HTTP $code") }
                return c
            }
        }
        error("Çok fazla yönlendirme")
    }

    private fun get(url: String): String {
        val c = open(url)
        try { return c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }
}

/** Android'in kurulum sonucunu Updater'a iletir */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Updater.onInstallResult(context, intent)
}
