package com.arabaos.launcher.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** SkyPreferences'ın ekranda anında yenilenen hali; her değişiklik hemen kaydedilir. */
object SkyUi {
    lateinit var prefs: SkyPreferences
        private set
    var mode by mutableStateOf(DashboardMode.DRIVING); private set
    var mapFull by mutableStateOf(false)
    /** Harita alanında gösterilen gerçek uygulama (paket adı); null: SkyView haritası */
    var embeddedNav by mutableStateOf<String?>(null)
    /** Kullanıcı içerideki haritayı kapattı: Harita ya da Yandex'e dokunana kadar kendiliğinden açılmaz */
    var navClosed by mutableStateOf(false)
    /** Aracın koltuk uygulaması SkyView'un içinde açık mı */
    var seatPane by mutableStateOf(false)
    var climatePane by mutableStateOf(false)
    var mediaSource by mutableStateOf(MediaSource.NONE); private set
    var panelSize by mutableStateOf(PanelSize.SMALL); private set
    var panelCollapsed by mutableStateOf(false); private set
    var panelX by mutableFloatStateOf(0.5f); private set
    var panelY by mutableFloatStateOf(0.78f); private set

    /** Telefon hizmeti ana ekran açılmadan da çalışabilir; ayar deposu o durumda da hazır olmalı */
    fun ensure(context: Context) { if (!::prefs.isInitialized) prefs = SkyPreferences(context) }

    fun load(context: Context) {
        prefs = SkyPreferences(context)
        prefs.preferYouTubeMusicOnce()
        prefs.startScreen.takeIf { it != SkyPreferences.START_LAST }?.let { prefs.dashboardMode = DashboardMode.valueOf(it) }
        reload()
    }

    fun reload() {
        mode = prefs.dashboardMode; mediaSource = prefs.mediaSource
        panelSize = prefs.panelSize; panelCollapsed = prefs.panelCollapsed
        panelX = prefs.panelX; panelY = prefs.panelY
    }

    fun saveMode(m: DashboardMode) { mode = m; if (m != DashboardMode.NAVIGATION) mapFull = false; prefs.dashboardMode = m }
    fun saveSource(s: MediaSource) { if (s != mediaSource) { mediaSource = s; prefs.mediaSource = s } }
    fun savePanelSize(s: PanelSize) { panelSize = s; prefs.panelSize = s }
    fun saveCollapsed(v: Boolean) { panelCollapsed = v; prefs.panelCollapsed = v }
    fun movePanel(x: Float, y: Float) { panelX = x.coerceIn(0f, 1f); panelY = y.coerceIn(0f, 1f) }
    fun savePanelPos() { prefs.panelX = panelX; prefs.panelY = panelY }
}

/** Sürüş sırasında metin girişi ve ayarlar kilitlenir. Hız okunamıyorsa kilitlenmez ama bunu "duruyor" saymaz. */
object DriveLock {
    const val LIMIT_KMH = 5
    /** Kullanıcının ayarı: kapalıysa SkyView hareket hâlinde hiçbir ekranı kilitlemez. Bagaj ve koltuk komutlarının park koşulu ayrıdır, değişmez. */
    var enabled by mutableStateOf(runCatching { com.arabaos.launcher.data.Prefs.getBool("drive_lock", true) }.getOrDefault(true)); private set
    fun saveEnabled(v: Boolean) { enabled = v; com.arabaos.launcher.data.Prefs.putBool("drive_lock", v) }
    /** GPS hızı ya da güvenilir araç hızı sınırın üstündeyse hareket halinde */
    fun moving(gpsKmh: Int?, carKmh: Int?): Boolean = (gpsKmh ?: 0) > LIMIT_KMH || (carKmh ?: 0) > LIMIT_KMH
}
