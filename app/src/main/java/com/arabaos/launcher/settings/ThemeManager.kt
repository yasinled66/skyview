package com.arabaos.launcher.settings

/** Dört ana renk (ARGB) */
data class ThemePalette(val background: Long, val panel: Long, val accent: Long, val text: Long)

object ThemeManager {
    fun palette(theme: SkyTheme): ThemePalette = when (theme) {
        SkyTheme.PREMIUM -> ThemePalette(0xFF0A0D10, 0xFF14191E, 0xFFFF9A3D, 0xFFF2F4F5)
        SkyTheme.SPORT -> ThemePalette(0xFF080808, 0xFF181818, 0xFFEF4444, 0xFFFFFFFF)
        SkyTheme.COMFORT -> ThemePalette(0xFF101B30, 0xFF1C2C46, 0xFF60A5FA, 0xFFE2E8F0)
        SkyTheme.LIGHT -> ThemePalette(0xFFD9DEE1, 0xFFFFFFFF, 0xFFB84A00, 0xFF11171B)
    }

    // Durum renkleri vurgu renginden bağımsızdır; yalnızca açık/koyu zemine göre okunur tonu seçilir
    fun ok(theme: SkyTheme): Long = if (theme == SkyTheme.LIGHT) 0xFF007453 else 0xFF4ADE80
    fun warn(theme: SkyTheme): Long = when (theme) {
        SkyTheme.LIGHT -> 0xFF735C00
        SkyTheme.PREMIUM -> 0xFFFFDD55 // turuncu vurgudan ayrılsın
        else -> 0xFFFFB300
    }
    /** Tehlike (hız aşımı, düşük batarya). SPORT vurgusu da kırmızı olduğu için orada mor-pembe kullanılır */
    fun danger(theme: SkyTheme): Long = when (theme) {
        SkyTheme.LIGHT -> 0xFFC62828
        SkyTheme.SPORT -> 0xFFFF7AF5
        else -> 0xFFFF6B6B
    }

    /** a ile b karışımı; t = b'nin payı */
    fun mix(a: Long, b: Long, t: Float): Long {
        fun ch(shift: Int): Long {
            val x = (a shr shift) and 0xFF; val y = (b shr shift) and 0xFF
            return Math.round(x + (y - x) * t).toLong().coerceIn(0, 255)
        }
        return (0xFFL shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun luminance(c: Long): Double {
        fun f(shift: Int): Double {
            val v = ((c shr shift) and 0xFF) / 255.0
            return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * f(16) + 0.7152 * f(8) + 0.0722 * f(0)
    }

    /** WCAG kontrast oranı */
    fun contrast(a: Long, b: Long): Double {
        val x = luminance(a); val y = luminance(b)
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }

    /** Verilen zeminin üstünde okunan yazı rengi */
    fun onColor(bg: Long): Long = if (contrast(bg, 0xFFFFFFFF) >= contrast(bg, 0xFF08111C)) 0xFFFFFFFF else 0xFF08111C

    /**
     * Ekranda kullanılacak tema. Otomatik gece açıksa: gündüz LIGHT, gece seçilen koyu tema.
     * Kapalıysa kullanıcının seçtiği tema aynen kalır.
     */
    fun effective(chosen: SkyTheme, nightTheme: SkyTheme, auto: Boolean, isNight: Boolean): SkyTheme = when {
        !auto -> chosen
        isNight -> if (nightTheme == SkyTheme.LIGHT) SkyTheme.PREMIUM else nightTheme
        else -> SkyTheme.LIGHT
    }
}
