package com.arabaos.launcher.settings

import com.arabaos.launcher.media.MediaHub
import com.arabaos.launcher.media.MediaState
import com.arabaos.launcher.media.MusicWeb
import org.junit.Assert.*
import org.junit.Test

class MusicFirstTest {
    @Test fun onlyTheMusicSiteStaysInside() {
        assertTrue(MusicWeb.inside("https", "music.youtube.com")); assertTrue(MusicWeb.inside("https", "consent.youtube.com"))
        assertFalse(MusicWeb.inside("https", "accounts.google.com")); assertFalse(MusicWeb.inside("http", "music.youtube.com"))
        assertFalse(MusicWeb.inside("https", "youtube.com.example.org")); assertFalse(MusicWeb.inside("https", "notyoutube.com")); assertFalse(MusicWeb.inside(null, null))
    }
    @Test fun playingMusicWinsOverOpenSpotify() {
        val y = MediaSource.YTMUSIC to MediaState(MediaSource.YTMUSIC, title = "A", isPlaying = true, connected = true)
        val s = MediaSource.SPOTIFY to MediaState(MediaSource.SPOTIFY, title = "B", isPlaying = true, connected = true)
        assertEquals(MediaSource.YTMUSIC, MediaHub.pick(listOf(y, s), MediaSource.YTMUSIC).first)
    }
}
