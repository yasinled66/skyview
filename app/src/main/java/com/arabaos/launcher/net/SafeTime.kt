package com.arabaos.launcher.net

import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import android.util.Log
import com.arabaos.launcher.BuildConfig
import java.security.KeyStore
import java.security.cert.CertPathValidator
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.PKIXParameters
import java.security.cert.TrustAnchor
import java.security.cert.X509Certificate
import java.util.Date
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

/**
 * Doğru saat. Araç saati bazen 2022'ye dönüyor; uygulama sistem saatini değiştiremez (Android izin vermez).
 * Sistem saati uygulamanın derlendiği günden önceyse yanlış sayılır ve GPS'in verdiği saat kullanılır.
 */
object SafeTime {
    private const val DAY = 86_400_000L
    @Volatile private var gpsUtc = 0L
    @Volatile private var gpsAt = 0L // SystemClock.elapsedRealtime() o anda
    /** Son bilinen fark (doğru saat - sistem saati); yeniden açılışta GPS gelene kadar kullanılır */
    @Volatile private var savedOffset = 0L
    private var prefs: android.content.SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("safetime", Context.MODE_PRIVATE)
        savedOffset = prefs?.getLong("offset", 0L) ?: 0L
    }

    /** Sistem saati derleme gününden geride mi? */
    fun systemWrong(): Boolean = System.currentTimeMillis() < BuildConfig.BUILD_TIME - DAY

    /** GPS konumundan saat al (yalnızca GPS sağlayıcısı ve derleme gününden yeni bir saat) */
    fun update(loc: Location?) {
        if (loc == null || loc.provider != LocationManager.GPS_PROVIDER) return
        if (loc.time < BuildConfig.BUILD_TIME - DAY) return
        val fixAt = loc.elapsedRealtimeNanos / 1_000_000L
        gpsUtc = loc.time; gpsAt = if (fixAt > 0) fixAt else SystemClock.elapsedRealtime()
        if (systemWrong()) {
            val off = (gpsNow() ?: return) - System.currentTimeMillis()
            if (Math.abs(off - savedOffset) > 60_000L) { savedOffset = off; prefs?.edit()?.putLong("offset", off)?.apply() }
            ClockFix.check()
        }
    }

    private fun fromOffset(): Long? = if (savedOffset == 0L) null
        else (System.currentTimeMillis() + savedOffset).takeIf { it >= BuildConfig.BUILD_TIME - DAY }

    fun gpsNow(): Long? = if (gpsUtc == 0L) null else gpsUtc + (SystemClock.elapsedRealtime() - gpsAt)

    /** Güvenilir şimdi: sistem saati doğruysa o, değilse GPS saati, o da yoksa derleme zamanı */
    fun now(): Long = if (!systemWrong()) System.currentTimeMillis() else gpsNow() ?: fromOffset() ?: BuildConfig.BUILD_TIME

    /** Ekranda gösterilecek saat: sistem yanlışsa GPS, yoksa son bilinen fark, o da yoksa sistem saati */
    fun displayNow(): Long = if (!systemWrong()) System.currentTimeMillis() else gpsNow() ?: fromOffset() ?: System.currentTimeMillis()
}

/**
 * Sertifika denetimi. Önce Android'in kendi denetimi (network_security_config + uygulamadaki güncel kökler).
 * O başarısız olursa ve sistem saati yanlışsa, aynı kök listesiyle tam PKIX denetimi bir kez daha yapılır;
 * tek fark tarih olarak doğru saatin (GPS) kullanılmasıdır. Denetim hiçbir zaman atlanmaz; ad denetimi
 * (HostnameVerifier) olduğu gibi kalır.
 */
class TimeTrustManager(private val base: X509TrustManager, private val anchors: Set<TrustAnchor>) : X509TrustManager {
    override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) = base.checkClientTrusted(chain, authType)
    override fun getAcceptedIssuers(): Array<X509Certificate> = base.acceptedIssuers

    override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) {
        try {
            base.checkServerTrusted(chain, authType)
        } catch (e: CertificateException) {
            if (!SafeTime.systemWrong() || chain.isEmpty()) throw e
            val at = Date(SafeTime.now())
            if (!validAt(chain.toList(), at)) throw e
            Log.i("SKYA_DIAG", "sertifika: sistem saati yanlış, doğru saatle (${at}) doğrulandı: ${chain[0].subjectX500Principal.name.take(60)}")
        }
    }

    private fun validAt(chain: List<X509Certificate>, at: Date): Boolean {
        // Sunucu sertifikası sunucu doğrulaması için mi?
        val eku = runCatching { chain[0].extendedKeyUsage }.getOrNull()
        if (eku != null && "1.3.6.1.5.5.7.3.1" !in eku && "2.5.29.37.0" !in eku) return false
        // Sondaki kök (kendinden imzalı) sertifikalar yola dahil edilmez
        var list = chain
        while (list.size > 1 && list.last().subjectX500Principal == list.last().issuerX500Principal) list = list.dropLast(1)
        val cf = CertificateFactory.getInstance("X.509")
        val v = CertPathValidator.getInstance("PKIX")
        for (k in list.size downTo 1) {
            val ok = runCatching {
                val p = PKIXParameters(anchors).apply { isRevocationEnabled = false; date = at }
                v.validate(cf.generateCertPath(list.take(k)), p)
            }.isSuccess
            if (ok) return true
        }
        return false
    }

    companion object {
        @Volatile var factory: SSLSocketFactory? = null; private set
        @Volatile var manager: X509TrustManager? = null; private set

        /** Uygulamanın tüm HttpsURLConnection bağlantılarına (güncelleme, rota, arama, hava, radyo) uygula */
        fun install(context: Context) {
            runCatching {
                val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
                tmf.init(null as KeyStore?)
                val base = tmf.trustManagers.filterIsInstance<X509TrustManager>().first()
                val tm = TimeTrustManager(base, anchors(context))
                val ctx = SSLContext.getInstance("TLS").apply { init(null, arrayOf(tm), null) }
                HttpsURLConnection.setDefaultSSLSocketFactory(ctx.socketFactory)
                factory = ctx.socketFactory; manager = tm
            }.onFailure { Log.w("SKYA_DIAG", "TimeTrustManager kurulamadı: $it") }
        }

        /** MapLibre'nin OkHttp istemcisine aynı denetimi ver */
        fun mapClient() {
            val f = factory ?: return; val tm = manager ?: return
            runCatching {
                org.maplibre.android.module.http.HttpRequestUtil.setOkHttpClient(
                    okhttp3.OkHttpClient.Builder().sslSocketFactory(f, tm).build())
            }.onFailure { Log.w("SKYA_DIAG", "harita istemcisi: $it") }
        }

        /** network_security_config ile aynı kökler: sistem kökleri + uygulamadaki güncel kök listesi */
        private fun anchors(context: Context): Set<TrustAnchor> {
            val out = HashSet<TrustAnchor>()
            runCatching {
                val ks = KeyStore.getInstance("AndroidCAStore").apply { load(null) }
                for (a in ks.aliases()) if (a.startsWith("system:")) (ks.getCertificate(a) as? X509Certificate)?.let { out += TrustAnchor(it, null) }
            }
            val cf = CertificateFactory.getInstance("X.509")
            for (name in listOf("guncel_kokler", "pc_https_scanner_ca")) {
                val id = context.resources.getIdentifier(name, "raw", context.packageName)
                if (id == 0) continue
                runCatching { context.resources.openRawResource(id).use { s -> cf.generateCertificates(s).forEach { out += TrustAnchor(it as X509Certificate, null) } } }
            }
            return out
        }
    }
}
