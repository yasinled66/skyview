package com.arabaos.launcher.telemetry

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothProfile

/**
 * Bluetooth açık/kapalı ile telefon bağlantısı ayrı bilgilerdir. null: okunamadı (izin ya da donanım yok).
 * Eşleşmiş cihaz olması bağlı olduğu anlamına gelmez.
 */
data class BluetoothInfo(val enabled: Boolean?, val phoneConnected: Boolean?, val mediaConnected: Boolean?) {
    fun label(): String = when {
        enabled == null -> "Bluetooth durumu okunamadı"
        enabled == false -> "Bluetooth kapalı"
        phoneConnected == true -> "Telefon bağlı"
        phoneConnected == false -> "Bluetooth açık, telefon bağlı değil"
        else -> "Bluetooth açık, bağlantı okunamadı"
    }

    companion object {
        private const val A2DP_SINK = 11
        private const val HEADSET_CLIENT = 16

        @Suppress("DEPRECATION")
        fun read(): BluetoothInfo {
            val a = runCatching { BluetoothAdapter.getDefaultAdapter() }.getOrNull() ?: return BluetoothInfo(null, null, null)
            val on = runCatching { a.isEnabled }.getOrNull()
            if (on != true) return BluetoothInfo(on, if (on == false) false else null, if (on == false) false else null)
            fun st(profile: Int): Boolean? = runCatching { a.getProfileConnectionState(profile) == BluetoothProfile.STATE_CONNECTED }.getOrNull()
            return combine(st(A2DP_SINK), st(HEADSET_CLIENT))
        }

        fun combine(media: Boolean?, call: Boolean?): BluetoothInfo =
            BluetoothInfo(true, if (media == true || call == true) true else if (media == null && call == null) null else false, media)
    }
}
