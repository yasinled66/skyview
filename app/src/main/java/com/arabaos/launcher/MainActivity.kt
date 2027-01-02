package com.arabaos.launcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.ui.AppRoot
import com.arabaos.launcher.ui.ArabaTheme
import com.arabaos.launcher.ui.CarPhoto
import com.arabaos.launcher.ui.ThemeState

/** Arayüzün tasarlandığı alan (dp). Ekran farklıysa her şey bu alana göre büyütülür/küçültülür. */
private const val DESIGN_W = 1280f
private const val DESIGN_H = 700f

class MainActivity : ComponentActivity() {
    /** Ekran kapanınca GPS bırakılır; yönlendirme ya da telefon paylaşımı sürüyorsa çalışmaya devam eder */
    private val screenReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: android.content.Context, i: android.content.Intent) {
            if (i.action == android.content.Intent.ACTION_SCREEN_ON) com.arabaos.launcher.drive.SpeedRepo.start(c)
            else if (com.arabaos.launcher.drive.Navigator.nav.value == null && !com.arabaos.launcher.car.PhoneLink.enabled) com.arabaos.launcher.drive.SpeedRepo.stop()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41) com.arabaos.launcher.car.VehicleRepo.permissionsChanged()
    }

    /** Üst çubuk hep, alt çubuk yalnızca kullanıcı isterse gizlenir */
    private fun applyBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
            if (com.arabaos.launcher.ui.SkyPrefs.hideNav) hide(WindowInsetsCompat.Type.navigationBars())
            else show(WindowInsetsCompat.Type.navigationBars())
        }
    }

    // Pencere odağı geri gelince (ör. bir iletişim kutusundan sonra) çubuklar yeniden gizlenir
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyBars()
    }

    override fun onDestroy() { runCatching { unregisterReceiver(screenReceiver) }; super.onDestroy() }

    override fun onStart() { super.onStart(); com.arabaos.launcher.data.RunLog.visible(this, true) }

    override fun onStop() {
        com.arabaos.launcher.drive.TripRepo.flush()
        com.arabaos.launcher.data.RunLog.visible(this, false)
        super.onStop()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        com.arabaos.launcher.data.RunLog.trim(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) com.arabaos.launcher.media.ArtCache.clear()
    }

    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(base)
        applyOverrideConfiguration(com.arabaos.launcher.settings.UiBoost.config(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Android 9 TLS 1.3 bilmiyor; Conscrypt TLS 1.3 verir. Güven kararını Conscrypt değil Android verir (network_security_config ve uygulamadaki güncel kök listesi).
        if (java.security.Security.getProvider("Conscrypt") == null) runCatching { java.security.Security.insertProviderAt(org.conscrypt.Conscrypt.newProviderBuilder().provideTrustManager(false).build(), 1) }
        // Araç saati yanlışsa (ör. 2022) sertifikalar GPS saatiyle doğrulanır
        com.arabaos.launcher.net.SafeTime.init(this)
        com.arabaos.launcher.net.TimeTrustManager.install(this)
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        com.arabaos.launcher.data.CrashLog.install(this)
        com.arabaos.launcher.data.RunLog.start(this)
        com.arabaos.launcher.settings.SkyUi.load(this)
        com.arabaos.launcher.net.ClockFix.init(this)
        com.arabaos.launcher.data.Favorites.load()
        ThemeState.load()
        com.arabaos.launcher.ui.SkyPrefs.load()
        registerReceiver(screenReceiver, android.content.IntentFilter(android.content.Intent.ACTION_SCREEN_OFF).apply { addAction(android.content.Intent.ACTION_SCREEN_ON) })
        CarPhoto.load(this)
        com.arabaos.launcher.car.VehicleRepo.start(this)
        // SKYAyça telefon paylaşımı açık bırakıldıysa yeniden başlat
        com.arabaos.launcher.car.PhoneLink.restore(this)
        // Araçta: hız ve batarya okumak için Android izin ister (yalnızca henüz verilmediyse)
        // Bu araç kendini "automotive" olarak bildirmeyebilir; izni yine de iste (tanımlı değilse sistem sessizce reddeder)
        run {
            // Son ikisi yalnızca araç "sorularak verilen izin" diye tanımlıyorsa istenir (yoksa her açılışta boş pencere açılıp kapanır)
            val asked = listOf("android.car.permission.CAR_CHARGE", "android.car.permission.CAR_DRIVING_ASSISTANCE").filter { p ->
                runCatching { packageManager.getPermissionInfo(p, 0).protectionLevel and 0xf == android.content.pm.PermissionInfo.PROTECTION_DANGEROUS }.getOrDefault(false)
            }
            val need = (listOf("android.car.permission.CAR_SPEED", "android.car.permission.CAR_ENERGY") + asked)
                .filter { checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
            if (need.isNotEmpty()) requestPermissions(need.toTypedArray(), 41)
        }
        com.arabaos.launcher.overlay.FloatingBarService.restoreIfEnabled(this)
        enableEdgeToEdge()
        // Üstteki sistem saat çubuğunu gizle (saat zaten bizim üst çubukta var); aracın alt klima çubuğu kalır.
        applyBars()
        setContent {
            androidx.compose.runtime.LaunchedEffect(com.arabaos.launcher.ui.SkyPrefs.hideNav) { applyBars() }
            ArabaTheme {
                // Kullanılabilir alanı ölç, arayüzü taşmadan tam oturacak şekilde ölçekle
                BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                    val base = LocalDensity.current
                    val scale = minOf(maxWidth.value / DESIGN_W, maxHeight.value / DESIGN_H)
                    CompositionLocalProvider(
                        LocalDensity provides Density(base.density * scale, 1f)
                    ) {
                        AppRoot()
                    }
                }
            }
        }
    }
}
