package com.arabaos.launcher.car

/**
 * Bataryanın gerilimi (0x1160031c) ve akımı (0x1160031d) üreticinin kendi özellikleridir; aracın
 * standart "şarj gücü" alanı hep 0 döndürdüğü için güç bu ikisinden hesaplanır. Saf fonksiyonlar, test edilir.
 */
internal object Pack {
    /** Android 9'lu ET5 yazılımı akımı 600 A kaydırılmış verir (ham 600 = 0 A); öyle görünen değer düzeltilir */
    fun amps(raw: Float): Float? = when (raw) {
        in 350f..900f -> raw - 600f
        in -300f..300f -> raw
        else -> null
    }

    /** Batarya gücü (kW, yönsüz). Değerlerden biri yoksa ya da akla yatkın değilse null */
    fun kw(volt: Float?, raw: Float?): Float? {
        val v = volt?.takeIf { it in 200f..900f } ?: return null
        val a = raw?.let(::amps) ?: return null
        return Math.abs(v * a) / 1000f
    }
}
