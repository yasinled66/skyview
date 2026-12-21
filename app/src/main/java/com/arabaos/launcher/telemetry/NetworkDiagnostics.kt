package com.arabaos.launcher.telemetry

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

data class NetworkState(
    val wifiActive: Boolean,
    val cellularActive: Boolean,
    val internetValidated: Boolean,
    /** null: okunamadı */
    val bluetoothEnabled: Boolean?,
    /** İnternet bağlantısı T-Box bağlantısının kanıtı değildir; doğrulama yolu olmadığı için hep false */
    val tboxVerified: Boolean = false,
)

/** Tabletin kendi ağ durumu. Yalnızca Android'in mevcut bilgisini okur; ağ isteği ve uyandırma yapmaz. */
object NetworkDiagnostics {
    fun read(context: Context): NetworkState {
        val caps = try {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            manager?.activeNetwork?.let { manager.getNetworkCapabilities(it) }
        } catch (_: SecurityException) { null }
        val bluetooth = try {
            @Suppress("DEPRECATION") BluetoothAdapter.getDefaultAdapter()?.isEnabled
        } catch (_: SecurityException) { null }
        return NetworkState(
            wifiActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true,
            cellularActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true,
            internetValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            bluetoothEnabled = bluetooth,
        )
    }
}
