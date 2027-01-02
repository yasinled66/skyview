package com.arabaos.launcher.data

import android.content.Context
import android.content.SharedPreferences

/** Uygulama ayarları (tema, kısayol seçimleri, yol sayacı, radyo favorileri). */
object Prefs {
    private var sp: SharedPreferences? = null

    /** Uygulamanın geçici dosya klasörü; [init] çağrılmadıysa null */
    var cacheDir: java.io.File? = null
        private set

    fun init(context: Context) {
        if (cacheDir == null) cacheDir = context.applicationContext.cacheDir
        if (sp == null) sp = context.applicationContext.getSharedPreferences("arabaos", Context.MODE_PRIVATE)
    }

    private val p: SharedPreferences get() = sp ?: error("Prefs.init çağrılmadı")

    fun getString(key: String): String? = p.getString(key, null)
    fun putString(key: String, value: String?) = p.edit().putString(key, value).apply()
    @Synchronized fun storeMapKey(value: String): Boolean = runCatching {
        val encrypted = if (value.isEmpty()) null else MapSecret.encrypt(value)
        p.edit().remove("yandex_key").putString("mapkit_protected", encrypted).commit()
    }.getOrDefault(false)

    @Synchronized fun readMapKey(): String {
        val legacy = getString("yandex_key")
        if (legacy != null) {
            storeMapKey(legacy)
            return legacy
        }
        return MapSecret.decrypt(getString("mapkit_protected")) ?: ""
    }

    fun getBool(key: String, def: Boolean) = p.getBoolean(key, def)
    fun putBool(key: String, value: Boolean) = p.edit().putBoolean(key, value).apply()
    fun getDouble(key: String): Double = java.lang.Double.longBitsToDouble(p.getLong(key, 0L))
    fun putDouble(key: String, value: Double) =
        p.edit().putLong(key, java.lang.Double.doubleToRawLongBits(value)).apply()
}
