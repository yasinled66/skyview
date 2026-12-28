package com.arabaos.launcher.car

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities.*

// Yalnızca Android'in mevcut bilgisi. Ağ isteği ve uyandırma yok.
object LinkSnapshot {
    fun read(context: Context): Map<String,String> {
        val result = linkedMapOf(
            "T-Box" to "Üretici bağlantısı doğrulanmadı",
            "Araç uykusu" to "Bilinmiyor",
            "Tablet ağı" to "Okunamadı",
            "Tablet interneti" to "Bilinmiyor"
        )
        result["Üretici bağlantı uygulaması"] = vendor(context)
        try {
            val cm = context.getSystemService(ConnectivityManager::class.java) ?: return result
            // Tabletin aynı anda bağlı olduğu ağların türü ve arayüz adı; adres ve kimlik yazılmaz
            val paths = cm.allNetworks.mapNotNull { n ->
                val k = cm.getNetworkCapabilities(n) ?: return@mapNotNull null
                path(kind(k), cm.getLinkProperties(n)?.interfaceName, k.hasCapability(NET_CAPABILITY_INTERNET))
            }.distinct()
            result["Ağ yolları"] = paths.joinToString(", ").ifEmpty { "Yok" }
            val network = cm.activeNetwork
            if (network == null) {
                result["Tablet ağı"] = "Etkin ağ yok"
                return result
            }
            val caps = cm.getNetworkCapabilities(network) ?: return result
            result["Tablet ağı"] = kind(caps)
            result["Tablet interneti"] = when {
                caps.hasCapability(NET_CAPABILITY_CAPTIVE_PORTAL) -> "Ağda oturum açılması gerekiyor"
                caps.hasCapability(NET_CAPABILITY_VALIDATED) -> "Android doğruladı"
                else -> "Android doğrulamadı"
            }
        } catch (_: SecurityException) { /* Eksik sistem izni */ }
        return result
    }

    private fun kind(caps: android.net.NetworkCapabilities) = when {
        caps.hasTransport(TRANSPORT_VPN) -> "VPN"
        caps.hasTransport(TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(TRANSPORT_CELLULAR) -> "Mobil veri"
        caps.hasTransport(TRANSPORT_ETHERNET) -> "Ethernet"
        else -> "Diğer"
    }
    internal fun path(kind: String, name: String?, internet: Boolean) = kind + (name?.let { " ($it)" } ?: "") + if (internet) "" else ", internetsiz"

    /** T-Box ya da uzaktan erişimle ilgili görünen kurulu uygulamalar. Yalnızca adına bakılır; açılmaz, bağlanılmaz, bir şey gönderilmez. */
    private fun vendor(context: Context): String = runCatching {
        names(context.packageManager.getInstalledPackages(0).map { it.packageName }).let {
            if (it.isEmpty()) "Bulunamadı" else it.joinToString(", ") + " (kurulu; çalıştığı doğrulanmadı)"
        }
    }.getOrDefault("Okunamadı")
    internal fun names(all: List<String>) = all.filter { Regex("(?i)t-?box|telematic|\\.tsp|remotecontrol|remotectrl|vehiclelink").containsMatchIn(it) }.sorted().take(6)
}
