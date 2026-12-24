package com.arabaos.launcher.car

import android.content.Context
import android.content.Intent

/**
 * Koltuk ısıtma ve havalandırma: üreticinin kendi koltuk uygulamasına (com.skycar.airseatassistor) yerel mesaj.
 * Yalnızca konfor işlevi; koltuk hareketi, kapı, cam veya sürüş komutu gönderilmez. İnternet ve T-Box kullanılmaz.
 */
object SeatAssist {
    const val PKG = "com.skycar.airseatassistor"
    private const val ACTION = "com.skyworth.car.aisettings.action.REMOTE_CONTROL"
    private const val EXTRA = "MQTT_PAYLOAD"
    /** Aynı koltukta ters işlev kapandıktan sonra beklenen süre */
    const val GAP_MS = 250L

    fun module(driver: Boolean, heat: Boolean) = (if (driver) "main" else "vice") + (if (heat) "_warm" else "_wind")

    fun payload(module: String, on: Boolean) =
        """{"content":{"intention":"seat","car_module":"$module","number":${if (on) 1 else 0}}}"""

    /** Gönderilecek mesajlar, sırayla: açarken önce aynı koltuğun ters işlevi (ısıtma/soğutma) kapatılır. */
    fun plan(driver: Boolean, heat: Boolean, on: Boolean): List<String> =
        if (on) listOf(payload(module(driver, !heat), false), payload(module(driver, heat), true))
        else listOf(payload(module(driver, heat), false))

    fun installed(c: Context) = runCatching { c.packageManager.getPackageInfo(PKG, 0) }.isSuccess

    fun send(c: Context, payload: String): Boolean = runCatching {
        c.sendBroadcast(Intent(ACTION).setPackage(PKG).putExtra(EXTRA, payload))
    }.isSuccess
}
