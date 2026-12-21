package com.arabaos.launcher.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.arabaos.launcher.data.Prefs

val Accent = Color(0xFF006C78)
val Muted = Color(0xFF8198AC)

private val Light = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8FB),
    onPrimaryContainer = Color(0xFF0B3B82),
    background = Color(0xFFE9EDF2),
    onBackground = Color(0xFF15202B),
    surface = Color.White,
    onSurface = Color(0xFF15202B),
    surfaceVariant = Color(0xFFF2F5F9),
    onSurfaceVariant = Color(0xFF5E6978),
    outline = Color(0xFFD3DAE3),
)

// Gece: koyu antrasit zemin, lacivert vurgular (mavi kutular azaltıldı)
private val Dark = darkColorScheme(
    primary = Color(0xFF40E6D8),
    onPrimary = Color(0xFF00213A),
    primaryContainer = Color(0xFF103D48),
    onPrimaryContainer = Color(0xFFD6E6FA),
    background = Color(0xFF040C17),
    onBackground = Color(0xFFECEFF3),
    surface = Color(0xFF0B1B2B),
    onSurface = Color(0xFFECEFF3),
    surfaceVariant = Color(0xFF11293B),
    onSurfaceVariant = Color(0xFFA5BDCE),
    outline = Color(0xFF244052),
    outlineVariant = Color(0xFF232832),
)

/** Gündüz/Gece seçimi; üst çubuktaki düğme değiştirir, kalıcı olarak saklanır. */
object ThemeState {
    var night by mutableStateOf(false)
        private set

    fun load() { night = Prefs.getBool("night", true) }
    fun toggle() {
        night = !night
        Prefs.putBool("night", night)
        // Elle değiştirildi: otomatik kapanır (Ayarlar'dan yeniden açılır)
        if (SkyPrefs.autoNight) SkyPrefs.saveAutoNight(false)
    }

    /** Otomatik tema: konum varsa güneşin doğuş/batışına, yoksa 07:00–19:00'a göre. Araç saati yanlışsa dokunmaz. */
    fun auto(lat: Double?, lon: Double?) {
        if (!SkyPrefs.autoNight || com.arabaos.launcher.net.SafeTime.systemWrong()) return
        val cal = java.util.Calendar.getInstance()
        val h = cal.get(java.util.Calendar.HOUR_OF_DAY) + cal.get(java.util.Calendar.MINUTE) / 60.0
        val (rise, set) = if (lat != null && lon != null) sun(lat, lon, cal) else 7.0 to 19.0
        val n = h < rise || h >= set
        if (n != night) { night = n; Prefs.putBool("night", n) }
    }

    /** Yaklaşık güneş doğuş/batış (yerel saat, NOAA basit formülü); kutup durumunda 7–19 */
    private fun sun(lat: Double, lon: Double, cal: java.util.Calendar): Pair<Double, Double> {
        val day = cal.get(java.util.Calendar.DAY_OF_YEAR)
        val decl = Math.toRadians(23.44) * Math.sin(Math.toRadians(360.0 / 365 * (day - 81)))
        val cosH = (Math.sin(Math.toRadians(-0.83)) - Math.sin(Math.toRadians(lat)) * Math.sin(decl)) / (Math.cos(Math.toRadians(lat)) * Math.cos(decl))
        if (cosH < -1 || cosH > 1) return 7.0 to 19.0
        val half = Math.toDegrees(Math.acos(cosH)) / 15.0
        val b = Math.toRadians(360.0 / 365 * (day - 81))
        val eot = (9.87 * Math.sin(2 * b) - 7.53 * Math.cos(b) - 1.5 * Math.sin(b)) / 60.0
        val tz = (cal.get(java.util.Calendar.ZONE_OFFSET) + cal.get(java.util.Calendar.DST_OFFSET)) / 3_600_000.0
        val noon = 12.0 - lon / 15.0 - eot + tz
        return (noon - half) to (noon + half)
    }
}

@Composable
fun ArabaTheme(content: @Composable () -> Unit) {
    val scheme = if (ThemeState.night) Dark else Light
    MaterialTheme(colorScheme = scheme) {
        // Yüzey dışında da yazılar temaya uygun renkte olsun (koyu temada siyah yazı kalmasın)
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides scheme.onBackground, content = content)
    }
}
