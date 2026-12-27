package com.arabaos.launcher.settings

import android.content.Context
import com.arabaos.launcher.data.Prefs
import org.json.JSONObject

/**
 * Ayar yedeği (JSON). Yalnızca aşağıdaki listeler yazılır ve geri yüklenir: Yandex anahtarı, ADB anahtarı,
 * telefon eşleştirmesi, araç doğrulama onayı ve deneysel komut izni yedeğe girmez.
 */
object SettingsBackup {
    const val FORMAT = 1
    val TEXT_KEYS = listOf("brand_name", "ui_scale", "map_mode", "auto_zoom", "clock", "nav_provider", "map_traffic", "car_view",
        "hidden_quick", "hidden_panel", "tts_voice", "tts_rate", "tts_pitch", "tts_vol", "voice_guide", "favs", "radio_favs", "slot_aa", "slot_mirror", "pinned_apps", "shortcut_nav", "shortcut_music", "shortcut_extra", "panel_width", "car_model", "custom_photo")
    /** SkyPreferences alanları ve izin verilen değerler */
    val ENUM_KEYS: Map<String, List<String>> = mapOf(
        SkyPreferences.DASHBOARD_MODE to DashboardMode.entries.map { it.name },
        SkyPreferences.START_SCREEN to (DashboardMode.entries.map { it.name } + SkyPreferences.START_LAST),
        SkyPreferences.THEME to SkyTheme.entries.map { it.name },
        SkyPreferences.NIGHT_THEME to SkyTheme.entries.filter { it != SkyTheme.LIGHT }.map { it.name },
        SkyPreferences.MAP_PROVIDER to MapProvider.entries.map { it.name },
        SkyPreferences.MEDIA_SOURCE to MediaSource.entries.map { it.name },
        SkyPreferences.PANEL_SIZE to PanelSize.entries.map { it.name },
    )

    /** Bilinmeyen alanları ve izin verilmeyen değerleri ayıklar */
    fun accept(key: String, value: String): Boolean = when {
        key in ENUM_KEYS -> value in ENUM_KEYS.getValue(key)
        key == SkyPreferences.AUTO_NIGHT -> value == "true" || value == "false"
        key == "ui_scale" -> value.toFloatOrNull()?.let { it in 0.5f..1.1f } == true
        key in TEXT_KEYS -> value.length <= 200_000
        else -> false
    }

    fun export(context: Context): String {
        val sp = context.getSharedPreferences(SkyPreferences.FILE, Context.MODE_PRIVATE)
        val o = JSONObject()
        TEXT_KEYS.forEach { k -> Prefs.getString(k)?.let { o.put(k, it) } }
        ENUM_KEYS.keys.forEach { k -> sp.getString(k, null)?.let { o.put(k, it) } }
        o.put(SkyPreferences.AUTO_NIGHT, sp.getBoolean(SkyPreferences.AUTO_NIGHT, true).toString())
        return JSONObject().put("uygulama", "SkyView").put("bicim", FORMAT).put("ayarlar", o).toString(2)
    }

    /** Geri yüklenen alan sayısı; dosya SkyView yedeği değilse hata */
    fun restore(context: Context, text: String): Int {
        val root = JSONObject(text)
        require(root.optString("uygulama") == "SkyView" && root.optInt("bicim") == FORMAT) { "Bu dosya SkyView yedeği değil" }
        val o = root.getJSONObject("ayarlar")
        val e = context.getSharedPreferences(SkyPreferences.FILE, Context.MODE_PRIVATE).edit()
        var n = 0
        o.keys().forEach { k ->
            val v = o.optString(k)
            if (!accept(k, v)) return@forEach
            when (k) {
                in ENUM_KEYS -> e.putString(k, v)
                SkyPreferences.AUTO_NIGHT -> e.putBoolean(k, v == "true")
                else -> Prefs.putString(k, v)
            }
            n++
        }
        e.commit()
        return n
    }
}
