package com.arabaos.launcher.car

/**
 * Aracın ADB kapısını (5555) kapatıp açtıktan sonra da açık tutar: Android 9'da adbd açılışta
 * `persist.adb.tcp.port` değerini okur. Yalnızca kullanıcı düğmeye basınca yazılır ve geri alınabilir.
 * Önce normal ADB kabuğuyla, olmazsa araçta hazır `su` varsa onunla denenir.
 */
internal object AdbKeep {
    private const val PROP = "persist.adb.tcp.port"
    const val READ = "getprop $PROP"

    /** [changed]: ayarı bu çağrı değiştirdi */
    data class Result(val ok: Boolean, val message: String, val changed: Boolean = false)

    /** [run] komutu ADB'den çalıştırıp çıktısını verir; ADB'ye ulaşılamazsa null */
    fun set(keep: Boolean, run: (String) -> String?): Result {
        val want = if (keep) "5555" else ""
        fun now() = run(READ)?.trim()
        val before = now() ?: return Result(false, "ADB'ye bağlanılamadı. Önce ADB'yi açın; ekranda onay çıkarsa \"Her zaman izin ver\"i işaretleyin.")
        if (before == want) return Result(true, if (keep) "Ayar zaten açık. ADB yine de kapanıyorsa araç, geliştirici ADB anahtarını sıfırlıyor olabilir." else "Ayar zaten kapalı.")
        val write = "setprop $PROP " + if (keep) "5555" else "''"
        run(write)
        var su = false
        if (now() != want && !run("command -v su").isNullOrBlank()) { su = true; run("timeout 8 su 0 $write") }
        if (now() != want) return Result(false, "Araç bu ayara izin vermedi" + if (su) " (su ile de olmadı)." else " (araçta su bulunamadı).")
        if (!keep) return Result(true, "Geri alındı: araç yeniden başlayınca ADB eski hâline döner.", true)
        val open = run("getprop ro.adb.secure")?.trim() != "1"
        return Result(true, "Ayarlandı. Aracı kapatıp açın ve ADB'nin açık kaldığını kontrol edin." +
            if (open) " Uyarı: bu araç bağlanan cihazdan onay istemiyor; tanımadığınız Wi‑Fi'ye bağlanmayın." else "", true)
    }
}
