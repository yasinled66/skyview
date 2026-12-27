package com.arabaos.launcher.ui

import com.arabaos.launcher.media.MusicWeb
import com.arabaos.launcher.ui.BlockedSong.Target
import org.junit.Assert.*
import org.junit.Test

class BlockedSongTest {
    private val opera = "com.opera.browser"
    private val firefox = "org.mozilla.firefox"

    @Test fun browserComesBeforeTheApp() =
        assertEquals(listOf(Target.Browser(opera), Target.App), BlockedSong.targets(listOf(firefox, opera), null, app = true, video = false))

    @Test fun signedInBrowserWinsOverTheUsualOrder() =
        assertEquals(listOf(Target.Browser(firefox)), BlockedSong.targets(listOf(opera, firefox), firefox, app = false, video = false))

    @Test fun removedSignedInBrowserIsNotOffered() =
        assertEquals(listOf(Target.Browser(opera)), BlockedSong.targets(listOf(opera), firefox, app = false, video = false))

    @Test fun appAloneIsEnough() =
        assertEquals(listOf(Target.App), BlockedSong.targets(listOf("org.chromium.webview_shell"), null, app = true, video = false))

    @Test fun nothingInstalledOffersInstall() =
        assertEquals(listOf(Target.Install), BlockedSong.targets(emptyList(), firefox, app = false, video = false))

    /** YouTube Music uygulaması her videoyu açmaz; video yalnızca tarayıcıya gider */
    @Test fun videoIsNotSentToTheMusicApp() {
        assertEquals(listOf(Target.Browser(opera)), BlockedSong.targets(listOf(opera), null, app = true, video = true))
        assertEquals(listOf(Target.Install), BlockedSong.targets(emptyList(), null, app = true, video = true))
    }

    @Test fun addressKeepsTheSameSong() {
        assertEquals("https://music.youtube.com/watch?v=9n3xmlI0vbE", BlockedSong.url("9n3xmlI0vbE", video = false))
        assertEquals("https://www.youtube.com/watch?v=9n3xmlI0vbE", BlockedSong.url("9n3xmlI0vbE", video = true))
    }

    @Test fun blockedPageTellsWhichSong() {
        val s = MusicWeb.parse("{\"l\":true,\"i\":\"9n3xmlI0vbE\",\"r\":false}")
        assertTrue(s.blocked); assertEquals("9n3xmlI0vbE", s.blockedId)
    }

    @Test fun strangeOrPlayableIdIsIgnored() {
        assertNull(MusicWeb.parse("{\"l\":true,\"i\":\"x&list=1\"}").blockedId)
        assertNull(MusicWeb.parse("{\"l\":false,\"i\":\"9n3xmlI0vbE\",\"r\":true}").blockedId)
    }
}
