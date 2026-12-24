package com.arabaos.launcher.settings

import com.arabaos.launcher.apps.AppLauncher
import com.arabaos.launcher.data.CrashLog
import com.arabaos.launcher.media.MediaHub
import com.arabaos.launcher.media.MediaPackages
import com.arabaos.launcher.media.MediaState
import com.arabaos.launcher.telemetry.BluetoothInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTest {
    @Test fun temaRenkleriIstenenDegerlerde() {
        assertEquals(ThemePalette(0xFF0B1018, 0xFF151D29, 0xFF38BDF8, 0xFFF1F5F9), ThemeManager.palette(SkyTheme.PREMIUM))
        assertEquals(ThemePalette(0xFF080808, 0xFF181818, 0xFFEF4444, 0xFFFFFFFF), ThemeManager.palette(SkyTheme.SPORT))
        assertEquals(ThemePalette(0xFF101B30, 0xFF1C2C46, 0xFF60A5FA, 0xFFE2E8F0), ThemeManager.palette(SkyTheme.COMFORT))
        assertEquals(ThemePalette(0xFFF1F5F9, 0xFFFFFFFF, 0xFF2563EB, 0xFF0F172A), ThemeManager.palette(SkyTheme.LIGHT))
    }

    @Test fun herTemadaYaziVeUyariOkunur() = SkyTheme.entries.forEach { t ->
        val p = ThemeManager.palette(t)
        assertTrue("$t yazı", ThemeManager.contrast(p.text, p.panel) >= 7)
        assertTrue("$t ikincil yazı", ThemeManager.contrast(ThemeManager.mix(p.text, p.panel, 0.30f), p.panel) >= 4.5)
        assertTrue("$t vurgu", ThemeManager.contrast(p.accent, p.panel) >= 4.5)
        assertTrue("$t düğme yazısı", ThemeManager.contrast(ThemeManager.onColor(p.accent), p.accent) >= 4.5)
        assertTrue("$t manevra kartı", ThemeManager.contrast(0xFFFFFFFF, ThemeManager.mix(p.accent, 0xFF000000, 0.60f)) >= 7)
        listOf(ThemeManager.ok(t), ThemeManager.warn(t), ThemeManager.danger(t)).forEach { c ->
            assertTrue("$t durum rengi", ThemeManager.contrast(c, p.panel) >= 4.5)
            assertTrue("$t durum rengi vurgudan farklı", c != p.accent)
        }
        assertEquals(3, setOf(ThemeManager.ok(t), ThemeManager.warn(t), ThemeManager.danger(t)).size)
    }

    @Test fun otomatikGece() {
        assertEquals(SkyTheme.LIGHT, ThemeManager.effective(SkyTheme.SPORT, SkyTheme.SPORT, auto = true, isNight = false))
        assertEquals(SkyTheme.COMFORT, ThemeManager.effective(SkyTheme.LIGHT, SkyTheme.COMFORT, auto = true, isNight = true))
        assertEquals(SkyTheme.PREMIUM, ThemeManager.effective(SkyTheme.LIGHT, SkyTheme.LIGHT, auto = true, isNight = true))
        assertEquals(SkyTheme.SPORT, ThemeManager.effective(SkyTheme.SPORT, SkyTheme.PREMIUM, auto = false, isNight = false))
    }

    @Test fun surusKilidi() {
        assertFalse(DriveLock.moving(null, null)); assertFalse(DriveLock.moving(5, 0))
        assertTrue(DriveLock.moving(6, null)); assertTrue(DriveLock.moving(null, 30))
    }

    @Test fun paketAdindanKaynak() {
        assertEquals(MediaSource.SPOTIFY, MediaPackages.source("com.spotify.music"))
        assertEquals(MediaSource.BLUETOOTH, MediaPackages.source("com.skyworth.car.carbtmusic"))
        assertEquals(MediaSource.BLUETOOTH, MediaPackages.source("com.android.bluetooth"))
        assertEquals(MediaSource.RADIO, MediaPackages.source("com.example.car.radio"))
        assertEquals(MediaSource.YTMUSIC, MediaPackages.source("com.google.android.apps.youtube.music"))
        assertEquals(MediaSource.NONE, MediaPackages.source("com.google.android.googlequicksearchbox"))
        assertEquals(MediaSource.NONE, MediaPackages.source(null))
        assertTrue(AppLauncher.isRadioPackage("com.x.fm")); assertFalse(AppLauncher.isRadioPackage("com.fmworld.app"))
    }

    @Test fun frekansUydurulmaz() {
        assertEquals(98.4, MediaPackages.fmFrequency("FM 98.4")!!, 0.001)
        assertEquals(107.9, MediaPackages.fmFrequency("107,9 MHz")!!, 0.001)
        assertNull(MediaPackages.fmFrequency("Radyo 2")); assertNull(MediaPackages.fmFrequency("Sürüm 1.2.98.4")); assertNull(MediaPackages.fmFrequency("45.5"))
    }

    @Test fun gosterilecekKaynak() {
        val r = MediaSource.RADIO to MediaState(MediaSource.RADIO, title = "A", isPlaying = true, connected = true)
        val s = MediaSource.SPOTIFY to MediaState(MediaSource.SPOTIFY, title = "B", connected = true)
        assertEquals(MediaSource.RADIO, MediaHub.pick(listOf(s, r), MediaSource.SPOTIFY).first)
        assertEquals(MediaSource.SPOTIFY, MediaHub.pick(listOf(s), MediaSource.RADIO).first)
        assertEquals(MediaSource.NONE, MediaHub.pick(listOf(MediaSource.USB to MediaState(MediaSource.USB)), MediaSource.USB).first)
        assertNull(MediaHub.pick(emptyList(), MediaSource.RADIO).second.title)
    }

    @Test fun bluetoothAcikOlmasiBagliDemekDegil() {
        assertEquals(false, BluetoothInfo.combine(media = false, call = false).phoneConnected)
        assertEquals(true, BluetoothInfo.combine(media = false, call = true).phoneConnected)
        assertNull(BluetoothInfo.combine(media = null, call = null).phoneConnected)
        assertEquals("Bluetooth açık, telefon bağlı değil", BluetoothInfo.combine(false, false).label())
    }

    @Test fun yedekYalnizcaBilinenAlanlariAlir() {
        assertTrue(SettingsBackup.accept("theme", "SPORT")); assertFalse(SettingsBackup.accept("theme", "MOR"))
        assertFalse(SettingsBackup.accept("night_theme", "LIGHT"))
        assertTrue(SettingsBackup.accept("ui_scale", "0.75")); assertFalse(SettingsBackup.accept("ui_scale", "9"))
        listOf("secret.yandex_mapkit", "yandex_key", "adb_priv", "exp_cmd", "veri_dogru_marka", "wake").forEach { assertFalse(it, SettingsBackup.accept(it, "1")) }
    }

    @Test fun hataKaydindaGizliBilgiKalmaz() {
        val s = CrashLog.redact("GET https://a.b/c?key=12345 12345678-1234-1234-1234-123456789abc ABCDEFGH1JKLMNPRS 41.01234 " +
            "\tat com.arabaos.launcher.ui.MediaPanelKt.FloatingMediaPanel(MediaPanel.kt:12)")
        listOf("12345678", "ABCDEFGH1", "41.01234", "key=").forEach { assertFalse(it, it in s) }
        assertTrue("MediaPanel.kt:12" in s && "com.arabaos.launcher.ui.MediaPanelKt" in s)
    }
}
