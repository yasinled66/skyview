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
        try {
            val cm = context.getSystemService(ConnectivityManager::class.java) ?: return result
            val network = cm.activeNetwork
            if (network == null) {
                result["Tablet ağı"] = "Etkin ağ yok"
                return result
            }
            val caps = cm.getNetworkCapabilities(network) ?: return result
            result["Tablet ağı"] = when {
                caps.hasTransport(TRANSPORT_VPN) -> "VPN"
                caps.hasTransport(TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(TRANSPORT_CELLULAR) -> "Mobil veri"
                caps.hasTransport(TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Diğer"
            }
            result["Tablet interneti"] = when {
                caps.hasCapability(NET_CAPABILITY_CAPTIVE_PORTAL) -> "Ağda oturum açılması gerekiyor"
                caps.hasCapability(NET_CAPABILITY_VALIDATED) -> "Android doğruladı"
                else -> "Android doğrulamadı"
            }
        } catch (_: SecurityException) { /* Eksik sistem izni */ }
        return result
    }
}
