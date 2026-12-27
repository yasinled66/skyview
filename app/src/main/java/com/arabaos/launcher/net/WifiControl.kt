package com.arabaos.launcher.net

import android.content.Context
import android.net.wifi.SupplicantState
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import com.arabaos.launcher.telemetry.WifiList
import kotlinx.coroutines.delay

/**
 * Android'in kendi Wi-Fi arayüzü (hedef sürüm 28'de açık). İzin atlatma yok: Android reddederse false döner
 * ve kullanıcı aracın ayar ekranına yönlendirilir. Parola saklanmaz ve kaydedilmez, yalnızca Android'e verilir.
 */
@Suppress("DEPRECATION")
class WifiControl(context: Context) {
    private val wm: WifiManager? = context.applicationContext.getSystemService(WifiManager::class.java)

    fun enabled(): Boolean? = runCatching { wm?.isWifiEnabled }.getOrNull()
    fun setEnabled(on: Boolean): Boolean = runCatching { wm?.setWifiEnabled(on) }.getOrNull() == true
    fun scan(): Boolean = runCatching { wm?.startScan() }.getOrNull() == true

    private fun configs(): List<WifiConfiguration> = runCatching { wm?.configuredNetworks }.getOrNull().orEmpty()
    private fun config(ssid: String) = configs().firstOrNull { WifiList.clean(it.SSID) == ssid }

    fun current(): String? = runCatching {
        wm?.connectionInfo?.takeIf { it.supplicantState == SupplicantState.COMPLETED }?.let { WifiList.clean(it.ssid) }
    }.getOrNull()

    fun rows(): List<WifiList.Row> {
        val scans = runCatching { wm?.scanResults }.getOrNull().orEmpty().map { WifiList.Scan(it.SSID.orEmpty(), it.level, it.capabilities.orEmpty()) }
        return WifiList.rows(scans, configs().mapNotNull { WifiList.clean(it.SSID) }.toSet(), current())
    }

    /** [password] null: kayıtlı ya da şifresiz ağ. Bağlanınca true. */
    suspend fun connect(ssid: String, password: String?): Boolean {
        val w = wm ?: return false
        val old = config(ssid)
        var added = false
        val id = runCatching {
            if (password == null && old != null) old.networkId
            else {
                val c = WifiConfiguration()
                c.SSID = "\"$ssid\""
                if (password == null) c.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
                else {
                    c.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.WPA_PSK)
                    c.preSharedKey = if (password.length == 64) password else "\"$password\""
                }
                if (old != null) { c.networkId = old.networkId; w.updateNetwork(c) }
                else { added = true; w.addNetwork(c) }
            }
        }.getOrDefault(-1)
        if (id < 0) return false
        val started = runCatching { w.disconnect(); w.enableNetwork(id, true).also { w.reconnect() } }.getOrDefault(false)
        var ok = false
        if (started) for (i in 0 until 15) { delay(1000); if (current() == ssid) { ok = true; break } }
        // enableNetwork diğer kayıtlı ağları kapatır: geri aç
        configs().filter { it.networkId != id }.forEach { c -> runCatching { w.enableNetwork(c.networkId, false) } }
        if (!ok) runCatching { if (added) w.removeNetwork(id); w.reconnect() }
        return ok
    }

    /** Android yalnızca SkyView'in eklediği ağın silinmesine izin verir */
    fun forget(ssid: String): Boolean {
        val w = wm ?: return false
        val id = config(ssid)?.networkId ?: return false
        return runCatching { w.removeNetwork(id).also { if (it) w.saveConfiguration() } }.getOrDefault(false)
    }
}
