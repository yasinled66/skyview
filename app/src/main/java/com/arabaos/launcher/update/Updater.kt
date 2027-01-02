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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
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
    data class Info(val versionCode: Int, val versionName: String, val apkUrl: String, val notes: String, val sha256: String? = null, val companionApp: CompanionApp? = null)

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
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** İndirme ve kurulum ekrana bağlı değildir: sayfa değişse ya da ekran yenilense de sürer */
    fun launch(block: suspend Updater.() -> Unit) { scope.launch { block() } }
    val state: StateFlow<State> = _state

    val currentVersion: String get() = BuildConfig.VERSION_NAME

    /** Yeni sürüm var mı? (internet yoksa sessizce Failed olur) */
    suspend fun check() {
        if (_state.value is State.Downloading || _state.value is State.Installing) return
        _state.value = State.Checking
        val checked = runCatching {
            val info = withContext(Dispatchers.IO) { latest() }
            android.util.Log.i("SKYA_DIAG", "güncelleme: sunucu ${info.versionCode} / bu ${BuildConfig.VERSION_CODE}")
            if (info.versionCode > BuildConfig.VERSION_CODE) State.Available(info) else State.UpToDate
        }.getOrElse {
            android.util.Log.w("SKYA_DIAG", "güncelleme denetimi: ${explain(it)}")
            State.Failed("Güncelleme denetlenemedi: ${explain(it)}")
        }
        _state.compareAndSet(State.Checking, checked)
        // Güncelleme bittiyse inen 160 MB'lık paket cihazda yer kaplamasın
        if (checked is State.UpToDate) withContext(Dispatchers.IO) { File(com.arabaos.launcher.data.Prefs.cacheDir ?: return@withContext, "update").deleteRecursively() }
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
        if (_state.value is State.Downloading || _state.value is State.Installing) return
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
        // Özet ve imza denetimi 160 MB okur; ana iş parçacığında yapılırsa ekran donar
        val result = withContext(Dispatchers.IO) { runCatching {
            val file = download(app, info)
            // İnen dosya gerçekten SkyView'ın daha yeni bir sürümü mü?
            @Suppress("DEPRECATION")
            val pkg = app.packageManager.getPackageArchiveInfo(file.path, 0)
                ?: error("İnen dosya geçerli bir APK değil")
            check(pkg.packageName == app.packageName) { "İnen dosya SkyView değil" }
            @Suppress("DEPRECATION")
            check(pkg.versionCode > BuildConfig.VERSION_CODE) { "İnen sürüm daha yeni değil" }
            // Dosya bozulmadı mı / değiştirilmedi mi? (SHA-256)
            info.sha256?.let { want -> val got = sha256(file); if (got != want) file.delete(); check(got == want) { "SHA-256 uyuşmuyor (indirme bozuk olabilir)" } }
                ?: android.util.Log.w("SKYA_DIAG", "güncelleme: SHA-256 bilgisi yok, yalnızca imza denetlendi")
            // Aynı anahtarla mı imzalı? Değilse Android zaten kurmaz; önceden açıkça söyle
            @Suppress("DEPRECATION")
            val newSig = signerOf(app.packageManager.getPackageArchiveInfo(file.path, android.content.pm.PackageManager.GET_SIGNATURES))
            @Suppress("DEPRECATION")
            val mySig = signerOf(app.packageManager.getPackageInfo(app.packageName, android.content.pm.PackageManager.GET_SIGNATURES))
            check(newSig.isNotEmpty() && newSig == mySig) { "İmza uyuşmuyor; bu APK güncelleme olarak kurulamaz" }
            install(app, file, app.packageName)
        } }
        _state.value = result.fold(
            // Kurulum yanıtı bu satırdan önce geldiyse (ör. yer yok) onun yazdığı durum kalır
            onSuccess = { if (_state.value is State.Downloading) State.Installing(info) else _state.value },
            onFailure = { State.Failed("Güncelleme olmadı: ${explain(it)}") },
        )
    }

    /** Başka bir uygulamayı (ör. Aurora Store) resmî adresinden indirip kurulum ekranını açar */
    suspend fun installCompanion(context: Context, item: CompanionApp) =
        installExternal(context, item.label, item.url, item)

    suspend fun installExternal(context: Context, name: String, apkUrl: String, item: CompanionApp? = null) {
        if (_state.value is State.Downloading || _state.value is State.Installing) return
        if (item != null && !item.supports()) {
            _state.value = State.Failed("Bu paket aracın işlemcisiyle uyumlu değil.")
            return
        }
        val app = context.applicationContext
        if (Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
            runCatching {
                app.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            _state.value = State.Failed("Önce açılan ekranda \"Bu kaynaktan izin ver\"i açın, sonra tekrar deneyin.")
            return
        }
        val info = Info(0, name, apkUrl, "", item?.hash, item)
        _state.value = State.Downloading(info, 0)
        val r = runCatching {
            val url = if (apkUrl.startsWith("fdroid:")) withContext(Dispatchers.IO) {
                val pkg = apkUrl.removePrefix("fdroid:")
                val code = JSONObject(get("https://f-droid.org/api/v1/packages/$pkg")).getInt("suggestedVersionCode")
                "https://f-droid.org/repo/${pkg}_$code.apk"
            } else apkUrl
            withContext(Dispatchers.IO) {
                val file = download(app, info.copy(apkUrl = url))
                try {
                    @Suppress("DEPRECATION")
                    val archive = app.packageManager.getPackageArchiveInfo(file.path, android.content.pm.PackageManager.GET_SIGNATURES)
                        ?: error("APK okunamadı")
                    val pkg = item?.pkg ?: apkUrl.removePrefix("fdroid:")
                    check(archive.packageName == pkg) { "Paket adı uyuşmuyor" }
                    if (item != null) {
                        check(file.length() == item.size && sha256(file) == item.hash) { "Dosya özeti uyuşmuyor" }
                        check(signerOf(archive) == setOf(item.signer)) { "Yayıncı imzası uyuşmuyor" }
                        check(archive.applicationInfo?.minSdkVersion?.let { it <= Build.VERSION.SDK_INT } == true) { "Android sürümü desteklenmiyor" }
                    }
                    install(app, file, pkg, item)
                } finally { file.delete() }
            }
        }
        r.onFailure { _state.value = State.Failed("$name kurulamadı. ${explain(it)}") }
    }

    /** Kullanıcının seçtiği APK dosyasını Android'in kurulum ekranına verir */
    suspend fun installFile(context: Context, name: String, file: File, pkg: String) {
        val app = context.applicationContext
        if (Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
            runCatching {
                app.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            _state.value = State.Failed("Önce açılan ekranda \"Bu kaynaktan izin ver\"i açın, sonra tekrar deneyin.")
            return
        }
        val r = runCatching { withContext(Dispatchers.IO) { install(app, file, pkg) } }
        _state.value = r.fold({ State.Installing(Info(0, name, "", "")) }, { State.Failed("$name kurulamadı: ${it.message ?: it.javaClass.simpleName}") })
    }

    private suspend fun download(context: Context, info: Info): File {
        val dir = File(context.cacheDir, "update").apply { mkdirs() }
        // Yalnızca özeti bilinen SkyView paketi kaldığı yerden sürer; yanlış birleşen dosyayı özet denetimi yakalar
        val resume = info.companionApp == null && info.sha256 != null
        val out = File(dir, "skyview-${info.versionCode}" + (if (resume) "-" + info.sha256!!.take(12) else "") + ".apk")
        if (resume && out.exists()) return out // inmiş ama kurulmamış; özeti yine denetlenir
        val part = File(dir, out.name + ".part")
        dir.listFiles()?.forEach { if (!resume || it != part) it.delete() }
        var lastPct = -1
        ApkDownload(
            open = { from -> open(info.apkUrl, from) },
            check = { total ->
                info.companionApp?.let { check(total <= 0 || total == it.size) { "APK boyutu farklı" } }
                val size = if (total > 0) total else info.companionApp?.size ?: 0L
                ApkDownload.missingMb(size, part.length(), dir.usableSpace)?.let {
                    error("Depolama alanı yetersiz. En az $it MB daha boşaltın, sonra tekrar deneyin.")
                }
            },
            progress = { done, total ->
                check(info.companionApp == null || done <= info.companionApp.size) { "APK boyutu aşıldı" }
                val pct = if (total > 0) (done * 100 / total).toInt() else 0
                if (pct != lastPct) { lastPct = pct; _state.value = State.Downloading(info, pct) }
            },
        ).run(part, if (resume) 6 else 1)
        check(part.renameTo(out)) { "İnen dosya kaydedilemedi" }
        return out
    }

    private fun install(context: Context, file: File, pkgName: String?, item: CompanionApp? = null) {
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
                context, id, Intent(context, InstallResultReceiver::class.java).putExtra("companion", item?.name), flags,
            )
            val current = _state.value as? State.Downloading
            if (current != null) _state.value = State.Installing(current.info)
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
            PackageInstaller.STATUS_SUCCESS -> {
                val item = CompanionApp.values().firstOrNull { it.name == intent.getStringExtra("companion") }
                if (item != null && intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME) == item.pkg) {
                    if (item.navKey != null) {
                        com.arabaos.launcher.data.Prefs.init(context)
                        com.arabaos.launcher.ui.Shortcut.NAV.bind(context, null)
                        com.arabaos.launcher.ui.SkyPrefs.saveNavProvider(item.navKey)
                    }
                    android.widget.Toast.makeText(context, item.label + if (item.navKey != null) " kuruldu ve seçildi" else " kuruldu", android.widget.Toast.LENGTH_LONG).show()
                }
                _state.value = State.Idle
            }
            else -> {
                _state.value = State.Failed(installError(intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE),
                    intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)))
            }
        }
    }

    /** Android'in kurulum sonucu, ne yapılacağını söyleyen bir cümleyle */
    internal fun installError(status: Int, detail: String?): String = when (status) {
        PackageInstaller.STATUS_FAILURE_ABORTED -> "Kurulum onaylanmadı. Yeniden deneyip açılan ekranda \"Yükle\"ye basın."
        PackageInstaller.STATUS_FAILURE_STORAGE -> "Cihazda yer yok. Dosya ya da uygulama silip tekrar deneyin."
        PackageInstaller.STATUS_FAILURE_BLOCKED -> "Cihaz bu kurulumu engelledi. Bilinmeyen kaynak iznini denetleyin."
        PackageInstaller.STATUS_FAILURE_CONFLICT -> "Kurulu uygulamayla çakışıyor (imzası farklı olabilir)."
        PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "Bu paket cihazla uyumlu değil."
        PackageInstaller.STATUS_FAILURE_INVALID -> "Paket bozuk ya da geçersiz."
        else -> "Kurulum tamamlanamadı."
    } + (detail?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "")

    private fun open(url: String, from: Long = 0): HttpURLConnection {
        // GitHub indirmeleri başka bir adrese yönlendirir; yönlendirmeleri elle izle (en çok 5)
        var target = url
        repeat(5) {
            val c = URL(target).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", "SkyView/${BuildConfig.VERSION_NAME}")
            if (from > 0) c.setRequestProperty("Range", "bytes=$from-")
            val code = c.responseCode
            if (code in 300..399) {
                val loc = c.getHeaderField("Location") ?: error("Yönlendirme adresi yok")
                c.disconnect()
                target = URL(URL(target), loc).toString()
                require(target.startsWith("https://")) { "Güvenli olmayan indirme adresi" }
            } else {
                if (code != 200 && !(from > 0 && (code == 206 || code == 416))) { c.disconnect(); error("HTTP $code") }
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
