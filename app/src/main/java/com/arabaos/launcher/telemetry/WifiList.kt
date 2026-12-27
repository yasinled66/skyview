package com.arabaos.launcher.telemetry

/** Wi-Fi ağ listesinin Android'den bağımsız kuralları. */
object WifiList {
    /** OTHER: kurumsal (EAP), WEP, yalnız WPA3 — SkyView bunlara bağlanmaz, aracın ayar ekranı gerekir */
    enum class Security { OPEN, WPA, OTHER }

    data class Scan(val ssid: String, val rssi: Int, val capabilities: String)

    /** [bars] 0: kayıtlı ama şu an menzilde değil. [security] menzilde değilse null */
    data class Row(val ssid: String, val bars: Int, val security: Security?, val saved: Boolean, val connected: Boolean)

    fun security(capabilities: String): Security = when {
        "EAP" in capabilities || "WEP" in capabilities || "OWE" in capabilities -> Security.OTHER
        "PSK" in capabilities -> Security.WPA
        "SAE" in capabilities -> Security.OTHER
        else -> Security.OPEN
    }

    fun bars(rssi: Int) = when { rssi >= -55 -> 4; rssi >= -66 -> 3; rssi >= -77 -> 2; else -> 1 }

    /** Android'in tırnaklı ağ adını düzeltir; okunamayan ad null */
    fun clean(ssid: String?): String? = ssid?.removeSurrounding("\"")?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }

    fun rows(scans: List<Scan>, saved: Set<String>, current: String?): List<Row> {
        val seen = scans.filter { it.ssid.isNotBlank() }.groupBy { it.ssid }.map { (name, all) ->
            val best = all.maxBy { it.rssi }
            Row(name, bars(best.rssi), security(best.capabilities), name in saved, name == current)
        }
        val names = seen.map { it.ssid }.toSet()
        val absent = (saved + listOfNotNull(current)).filter { it !in names }.map { Row(it, 0, null, it in saved, it == current) }
        return (seen + absent).sortedWith(compareByDescending<Row> { it.connected }.thenByDescending { it.bars > 0 }
            .thenByDescending { it.saved }.thenByDescending { it.bars }.thenBy { it.ssid })
    }

    /** WPA parolası: 8-63 karakter ya da 64 haneli onaltılık anahtar */
    fun validPassword(p: String) = p.length in 8..63 || (p.length == 64 && p.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' })
}
