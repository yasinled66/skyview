package com.arabaos.launcher.settings

import android.content.Context

/** Ana ekranın düzeni */
enum class DashboardMode(val title: String) { DRIVING("Sürüş"), NAVIGATION("Navigasyon"), MULTIMEDIA("Multimedya") }

enum class SkyTheme(val title: String) { PREMIUM("Premium"), SPORT("Sport"), COMFORT("Comfort"), LIGHT("Light") }

/** Haritayı çizen motor. Rotayı hesaplayan servis ayrıdır (SkyPrefs.navProvider). EXTERNAL: gömülü resmi web haritası */
enum class MapProvider(val title: String) { MAPLIBRE("SkyView haritası"), YANDEX("Yandex"), EXTERNAL("Google Haritalar") }

enum class MediaSource(val title: String) { YTMUSIC("YT Music"), RADIO("Radyo"), BLUETOOTH("Bluetooth"), SPOTIFY("Spotify"), USB("USB"), OTHER("Diğer"), NONE("Yok") }

/** Yüzen medya panelinin boyu (gerçek dp) */
enum class PanelSize(val title: String, val heightDp: Int) { SMALL("Küçük", 72), NORMAL("Normal", 80), LARGE("Büyük", 90) }

/** Ekran modu, tema, harita sağlayıcısı ve medya seçimleri; kalıcı saklanır. Bozuk kayıt varsayılana döner. */
class SkyPreferences(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private inline fun <reified T : Enum<T>> read(key: String, def: T): T =
        runCatching { enumValueOf<T>(sp.getString(key, null) ?: def.name) }.getOrDefault(def)

    private fun write(key: String, v: Enum<*>) = sp.edit().putString(key, v.name).apply()

    fun has(key: String) = sp.contains(key)

    var dashboardMode: DashboardMode
        get() = read(DASHBOARD_MODE, DashboardMode.DRIVING); set(v) = write(DASHBOARD_MODE, v)
    var theme: SkyTheme
        get() = read(THEME, SkyTheme.PREMIUM); set(v) = write(THEME, v)
    /** Otomatik gece/gündüzde gece kullanılacak koyu tema */
    var nightTheme: SkyTheme
        get() = read(NIGHT_THEME, SkyTheme.PREMIUM).takeIf { it != SkyTheme.LIGHT } ?: SkyTheme.PREMIUM; set(v) = write(NIGHT_THEME, v)
    var mapProvider: MapProvider
        get() = read(MAP_PROVIDER, MapProvider.MAPLIBRE); set(v) = write(MAP_PROVIDER, v)
    var mediaSource: MediaSource
        get() = read(MEDIA_SOURCE, MediaSource.NONE); set(v) = write(MEDIA_SOURCE, v)
    /** 0.9.42: YouTube Music bir kez öne alınır; sonraki seçimlere dokunulmaz */
    fun preferYouTubeMusicOnce() {
        if (sp.contains(YT_FIRST)) return
        mediaSource = MediaSource.YTMUSIC; sp.edit().putBoolean(YT_FIRST, true).apply()
    }
    var automaticNightMode: Boolean
        get() = runCatching { sp.getBoolean(AUTO_NIGHT, true) }.getOrDefault(true); set(v) = sp.edit().putBoolean(AUTO_NIGHT, v).apply()
    var panelSize: PanelSize
        get() = read(PANEL_SIZE, PanelSize.SMALL); set(v) = write(PANEL_SIZE, v)
    var panelCollapsed: Boolean
        get() = runCatching { sp.getBoolean(PANEL_COLLAPSED, false) }.getOrDefault(false); set(v) = sp.edit().putBoolean(PANEL_COLLAPSED, v).apply()
    /** Açılışta gösterilecek ekran: son kullanılan (LAST) ya da bir mod adı */
    var startScreen: String
        get() = sp.getString(START_SCREEN, null)?.takeIf { v -> v == START_LAST || DashboardMode.entries.any { it.name == v } } ?: START_LAST
        set(v) = sp.edit().putString(START_SCREEN, v).apply()
    /** Yüzen panelin yeri: boş alanın oranı (0–1), ekran boyutu değişse de ekranda kalır */
    var panelX: Float
        get() = runCatching { sp.getFloat(PANEL_X, 0.5f) }.getOrDefault(0.5f).coerceIn(0f, 1f); set(v) = sp.edit().putFloat(PANEL_X, v.coerceIn(0f, 1f)).apply()
    var panelY: Float
        get() = runCatching { sp.getFloat(PANEL_Y, 0.78f) }.getOrDefault(0.78f).coerceIn(0f, 1f); set(v) = sp.edit().putFloat(PANEL_Y, v.coerceIn(0f, 1f)).apply()

    companion object {
        const val FILE = "skyview_preferences"
        const val DASHBOARD_MODE = "dashboard_mode"
        const val START_SCREEN = "start_screen"
        const val START_LAST = "LAST"
        const val THEME = "theme"
        const val NIGHT_THEME = "night_theme"
        const val MAP_PROVIDER = "map_provider"
        const val MEDIA_SOURCE = "media_source"
        const val YT_FIRST = "yt_music_first"
        const val AUTO_NIGHT = "automatic_night_mode"
        const val PANEL_SIZE = "media_panel_size"
        const val PANEL_COLLAPSED = "media_panel_collapsed"
        const val PANEL_X = "media_panel_x"
        const val PANEL_Y = "media_panel_y"
    }
}
