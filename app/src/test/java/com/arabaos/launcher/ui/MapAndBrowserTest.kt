package com.arabaos.launcher.ui

import org.junit.Assert.*
import org.junit.Test

class MapAndBrowserTest {
    @Test fun blackMapIsBlank() {
        assertTrue(YandexMapFailure.uniform(IntArray(1000) { 0xff000000.toInt() }))
        assertTrue(YandexMapFailure.uniform(IntArray(1000) { if (it < 10) -1 else 0xff000000.toInt() })) // yalnızca araç simgesi
        assertFalse(YandexMapFailure.uniform(IntArray(1000) { if (it % 5 == 0) 0xffd0c0a0.toInt() else 0xfff0f0f0.toInt() }))
    }
    @Test fun keyIsHiddenInErrors() = assertFalse("12345678-abcd" in YandexMapFailure.clean("yandex key 12345678-abcd-4321-aaaa-1234567890ab bad"))
    @Test fun operaFirst() = assertEquals("com.opera.browser", MusicBrowser.pick(listOf("org.mozilla.firefox", "com.opera.browser")))
    @Test fun signedInBrowserFirst() { val all = listOf("com.opera.browser", "com.android.chrome"); assertEquals("com.android.chrome", MusicBrowser.pick(all, "com.android.chrome")); assertEquals("com.opera.browser", MusicBrowser.pick(all, "org.mozilla.firefox")) }
    @Test fun firefoxFirst() { assertEquals("org.mozilla.firefox", MusicBrowser.pick(listOf("com.android.chrome", "org.mozilla.firefox"))); assertNull(MusicBrowser.pick(listOf("org.chromium.webview_shell"))) }
}
