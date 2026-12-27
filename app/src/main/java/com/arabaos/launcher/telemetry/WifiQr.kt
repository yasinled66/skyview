package com.arabaos.launcher.telemetry

/** Telefon kamerasının "ağa katıl" diye okuduğu QR metni */
internal object WifiQr {
    private fun escape(s: String) = buildString { s.forEach { if (it in "\\;,:\"") append('\\'); append(it) } }

    /** Parola boşsa açık ağ. Ad ya da parola geçersizse null */
    fun text(ssid: String, password: String): String? {
        if (ssid.isBlank() || ssid.toByteArray().size > 32) return null
        if (password.isEmpty()) return "WIFI:T:nopass;S:${escape(ssid)};;"
        if (!WifiList.validPassword(password)) return null
        return "WIFI:T:WPA;S:${escape(ssid)};P:${escape(password)};;"
    }
}
