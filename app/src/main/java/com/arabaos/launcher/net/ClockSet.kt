package com.arabaos.launcher.net

/**
 * Saat dilimi ve elle saat ayarı. Uygulamanın bu izni yoktur; kullanıcının araçta onayladığı ADB kabuğunun
 * `cmd alarm` komutları kullanılır. Sonuç her zaman aracın kendisinden okunup denetlenir.
 */
internal object ClockSet {
    private const val DAY = 86_400_000L
    const val TURKEY = "Europe/Istanbul"
    const val NO_ADB = "ADB'ye bağlanılamadı. ADB'yi açın; ekranda onay çıkarsa izin verip yeniden deneyin."

    /** UTC farkından dilim adı. Etc/GMT adlarında işaret terstir: UTC+3 = Etc/GMT-3 */
    fun zoneFor(hours: Int): String {
        val h = hours.coerceIn(-12, 14)
        return if (h == 0) "Etc/GMT" else "Etc/GMT" + (if (h > 0) "-" else "+") + kotlin.math.abs(h)
    }

    fun label(hours: Int): String = "UTC" + if (hours >= 0) "+$hours" else "−${-hours}"

    /** [run] komutu ADB'den çalıştırıp çıktısını verir; ADB'ye ulaşılamazsa null. [id] yalnızca [zoneFor] ya da [TURKEY] */
    fun setZone(id: String, run: (String) -> String?): String {
        if (run("echo hazir") == null) return NO_ADB
        run("cmd alarm set-timezone $id")
        return if (run("getprop persist.sys.timezone")?.trim() == id) "Saat dilimi değiştirildi." else "Araç saat dilimini değiştirmedi."
    }

    /** [build] gününden eski bir tarih yazılmaz: sertifikalar ve güncelleme bozulur, [ClockFix] de geri alır */
    fun setTime(target: Long, build: Long, run: (String) -> String?, now: () -> Long = System::currentTimeMillis): String {
        if (target < build - DAY) return "Bu tarih SkyView'un hazırlandığı günden eski; ayarlanmadı."
        if (run("echo hazir") == null) return NO_ADB
        run("cmd alarm set-time $target")
        // Komutun dönüş kodu Android 9'da başarıda da 255'tir; sonuç saatin kendisinden anlaşılır
        return if (kotlin.math.abs(now() - target) < 60_000L) "Saat ayarlandı." else "Araç saat değişikliğini kabul etmedi."
    }
}
