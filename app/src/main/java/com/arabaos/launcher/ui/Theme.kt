package com.arabaos.launcher.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.arabaos.launcher.R
import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.settings.SkyTheme
import com.arabaos.launcher.settings.SkyUi
import com.arabaos.launcher.settings.ThemeManager

val Muted: Color get() = Color(ThemeState.colors.let { ThemeManager.mix(it.text, it.panel, 0.35f) })
/** Tehlike: hız aşımı, düşük batarya, hata. Temanın vurgu renginden her zaman farklıdır. */
val SkyDanger: Color get() = Color(ThemeManager.danger(ThemeState.theme))
/** Uyarı: doğrulanmamış, eski ya da test verisi */
val SkyWarn: Color get() = Color(ThemeManager.warn(ThemeState.theme))
/** Vurgu renginin üstündeki yazı */
val OnAccent: Color get() = Color(ThemeManager.onColor(ThemeState.colors.accent))

private fun scheme(theme: SkyTheme): ColorScheme {
    val p = ThemeManager.palette(theme)
    fun m(a: Long, b: Long, t: Float) = Color(ThemeManager.mix(a, b, t))
    val base = if (theme == SkyTheme.LIGHT) lightColorScheme() else darkColorScheme()
    val soft = m(p.panel, p.accent, 0.20f)
    val variant = if (theme == SkyTheme.LIGHT) Color(p.background) else m(p.panel, p.text, 0.07f)
    val text = Color(p.text)
    return base.copy(
        primary = Color(p.accent), onPrimary = Color(ThemeManager.onColor(p.accent)),
        primaryContainer = soft, onPrimaryContainer = text,
        secondary = Color(p.accent), onSecondary = Color(ThemeManager.onColor(p.accent)),
        secondaryContainer = soft, onSecondaryContainer = text,
        background = Color(p.background), onBackground = text,
        surface = Color(p.panel), onSurface = text,
        surfaceVariant = variant, onSurfaceVariant = m(p.text, p.panel, 0.30f),
        surfaceContainerLowest = Color(p.panel), surfaceContainerLow = Color(p.panel), surfaceContainer = variant,
        surfaceContainerHigh = variant, surfaceContainerHighest = m(p.panel, p.text, 0.12f),
        outline = m(p.panel, p.text, 0.22f), outlineVariant = m(p.panel, p.text, 0.14f),
        error = Color(ThemeManager.danger(theme)),
    )
}

/** Etkin tema. Seçim SkyPreferences'ta saklanır; otomatik gece açıksa gündüz LIGHT, gece seçilen koyu tema. */
object ThemeState {
    var theme by mutableStateOf(SkyTheme.PREMIUM)
        private set
    val night: Boolean get() = theme != SkyTheme.LIGHT
    val colors get() = ThemeManager.palette(theme)

    fun load() {
        val p = SkyUi.prefs
        // 0.9.34 ve öncesinin ayarları bir kez taşınır
        if (!p.has(com.arabaos.launcher.settings.SkyPreferences.THEME)) p.theme = if (Prefs.getBool("night", true)) SkyTheme.PREMIUM else SkyTheme.LIGHT
        if (!p.has(com.arabaos.launcher.settings.SkyPreferences.AUTO_NIGHT)) p.automaticNightMode = Prefs.getString("auto_night") != "0"
        theme = p.theme
    }

    private fun apply(t: SkyTheme) { if (t != theme) theme = t; SkyUi.prefs.theme = t }

    /** Elle seçim. O anki otomatik duruma uymuyorsa (gündüz koyu / gece açık) otomatik kapanır; true: kapandı */
    fun choose(t: SkyTheme): Boolean {
        val wasDark = night
        if (t != SkyTheme.LIGHT) SkyUi.prefs.nightTheme = t
        apply(t)
        val conflict = SkyPrefs.autoNight && (t != SkyTheme.LIGHT) != wasDark
        if (conflict) SkyPrefs.saveAutoNight(false)
        return conflict
    }

    fun toggle() { choose(if (night) SkyTheme.LIGHT else SkyUi.prefs.nightTheme) }

    /** Otomatik tema: konum varsa güneşin doğuş/batışına, yoksa 07:00–19:00'a göre. Araç saati yanlışsa dokunmaz. */
    fun auto(lat: Double?, lon: Double?) {
        if (!SkyPrefs.autoNight || com.arabaos.launcher.net.SafeTime.systemWrong()) return
        val cal = java.util.Calendar.getInstance()
        val h = cal.get(java.util.Calendar.HOUR_OF_DAY) + cal.get(java.util.Calendar.MINUTE) / 60.0
        val (rise, set) = if (lat != null && lon != null) sun(lat, lon, cal) else 7.0 to 19.0
        apply(ThemeManager.effective(theme, SkyUi.prefs.nightTheme, true, h < rise || h >= set))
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

/** Yol tabelalarından esinlenen Barlow (SIL Open Font License, res/raw/barlow_ofl.txt) */
private val Barlow = FontFamily(
    Font(R.font.barlow_medium, FontWeight.Normal), Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold), Font(R.font.barlow_bold, FontWeight.Bold),
)
private val SkyType = Typography().run {
    fun TextStyle.sky() = copy(fontFamily = Barlow)
    Typography(displayLarge.sky(), displayMedium.sky(), displaySmall.sky(), headlineLarge.sky(), headlineMedium.sky(), headlineSmall.sky(),
        titleLarge.sky(), titleMedium.sky(), titleSmall.sky(), bodyLarge.sky(), bodyMedium.sky(), bodySmall.sky(),
        labelLarge.sky(), labelMedium.sky(), labelSmall.sky())
}

@Composable
fun ArabaTheme(content: @Composable () -> Unit) {
    val scheme = androidx.compose.runtime.remember(ThemeState.theme) { scheme(ThemeState.theme) }
    MaterialTheme(colorScheme = scheme, typography = SkyType) {
        // Yüzey dışında da yazılar temaya uygun renkte olsun (koyu temada siyah yazı kalmasın)
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides scheme.onBackground, content = content)
    }
}
