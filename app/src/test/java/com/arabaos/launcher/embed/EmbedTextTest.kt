package com.arabaos.launcher.embed

import org.junit.Assert.assertEquals
import org.junit.Test

class EmbedTextTest {
    private val text = "Stack id=2 bounds=[0,0][1280,640] displayId=0 userId=0\n  taskId=3: com.arabaos.launcher/com.arabaos.launcher.MainActivity bounds=[0,0][1280,640]\n" +
        "Stack id=13 bounds=[0,0][1000,700] displayId=1 userId=0\n configuration={x}\n  taskId=4: ru.yandex.yandexnavi/ru.yandex.Main bounds=[0,0][1000,700]\n"
    @Test fun findsAppOnItsDisplay() = assertEquals(13, EmbedText.stackOf(text, "ru.yandex.yandexnavi", 1))
    @Test fun otherDisplayDoesNotCount() = assertEquals(-1, EmbedText.stackOf(text, "ru.yandex.yandexnavi", 0))
    @Test fun similarNameDoesNotCount() = assertEquals(-1, EmbedText.stackOf(text, "ru.yandex.yandex", 1))
    @Test fun tellsWhichDisplayTheAppIsOn() { assertEquals(1, EmbedText.displayOf(text, "ru.yandex.yandexnavi")); assertEquals(0, EmbedText.displayOf(text, "com.arabaos.launcher")); assertEquals(-1, EmbedText.displayOf(text, "yok")) }
    @Test fun carAppIsNotStopped() { assertEquals("am start --user 10 --display 3 -f 0x10008000 -n 'com.skycar.airseatassistor/.ui.MainActivity'", EmbedText.start(10, 3, "com.skycar.airseatassistor/.ui.MainActivity", null)); assertEquals(true, EmbedText.vendor("com.coolwell.ai.skyhvac")); assertEquals(false, EmbedText.vendor("ru.yandex.yandexnavi")) }
    @Test fun stockInputHasNoDisplay() {
        assertEquals(false, EmbedText.inputTakesDisplay("Usage: input [<source>] <command> [<arg>...]\n text <string> (Default: touchscreen)"))
        assertEquals(true, EmbedText.inputTakesDisplay("Usage: input [<source>] [-d DISPLAY_ID] <command> [<arg>...]"))
    }
    @Test fun onlyOurRouteLinksReachTheShell() {
        assertEquals(true, EmbedText.routeOk("ru.yandex.yandexnavi", "yandexnavi://build_route_on_map?lat_to=41.000000&lon_to=29.000000", false))
        assertEquals(true, EmbedText.routeOk("ru.yandex.yandexmaps", "yandexmaps://maps.yandex.ru/?rtext=~41.000000,29.000000&rtt=auto", false))
        assertEquals(true, EmbedText.routeOk("ru.yandex.yandexnavi", "yandexnavi://build_route_on_map?lat_to=41.000000&lon_to=29.000000&lat_via_0=40.500000&lon_via_0=30.100000", false))
        assertEquals(true, EmbedText.routeOk("ru.yandex.yandexmaps", "yandexmaps://maps.yandex.ru/?rtext=~40.500000,30.100000~41.000000,29.000000&rtt=auto", false))
        assertEquals(false, EmbedText.routeOk("ru.yandex.yandexnavi", "yandexnavi://build_route_on_map?lat_to=41.0&lon_to=29.0&lat_via_0=1;reboot", false))
        assertEquals(false, EmbedText.routeOk("ru.yandex.yandexnavi", "yandexnavi://build_route_on_map?lat_to=41.0&lon_to=29.0'; reboot #", false))
        assertEquals(false, EmbedText.routeOk("com.android.settings", "yandexnavi://build_route_on_map?lat_to=41.0&lon_to=29.0", false))
    }
    private val song = "https://music.youtube.com/watch?v=9n3xmlI0vbE"
    @Test fun onlyOneSongReachesTheBrowser() {
        assertEquals(true, EmbedText.routeOk("com.opera.browser", song, true))
        assertEquals(false, EmbedText.routeOk("com.opera.browser", song, false))
        assertEquals(false, EmbedText.routeOk("com.opera.browser", song + "'; reboot #", true))
        assertEquals(false, EmbedText.routeOk("com.opera.browser", "https://example.com/watch?v=9n3xmlI0vbE", true))
        assertEquals(false, EmbedText.routeOk("com.opera.browser", "yandexnavi://build_route_on_map?lat_to=41.0&lon_to=29.0", true))
    }
    @Test fun browserOpensMusicPage() {
        val c = "com.opera.browser/com.opera.Opera"
        assertEquals(null, EmbedText.page(c)); assertEquals(c, EmbedText.component(c))
        assertEquals("https://music.youtube.com", EmbedText.page(c + EmbedText.WEB)); assertEquals(c, EmbedText.component(c + EmbedText.WEB + song))
        assertEquals(song, EmbedText.page(c + EmbedText.WEB + song))
        assertEquals(null, EmbedText.page(c + EmbedText.WEB + "https://example.com"))
        val cmd = EmbedText.start(0, 3, c, song)
        assertEquals(true, "-f 0x10000000" in cmd) // sekmeler silinmez
        assertEquals(cmd + " 2>&1", EmbedText.song(0, 3, c, song))
        assertEquals(true, "-d '$song'" in cmd && "com.android.browser.application_id com.arabaos.launcher" in cmd && cmd.endsWith("-n '$c'"))
    }
    @Test fun routeWaitsForTheAppToDraw() {
        assertEquals(700L, Embed.waitMs(1_000, null)); assertEquals(700L, Embed.waitMs(6_000, 3_000))
        assertEquals(0L, Embed.waitMs(6_000, 4_000)); assertEquals(0L, Embed.waitMs(15_000, null))
    }
    @Test fun routeIsNotLostWhenEmbeddingFails() {
        assertEquals(true, Embed.giveUp(Embed.State.Failed("x"), 0))
        assertEquals(false, Embed.giveUp(Embed.State.Failed("x", ask = true), 60_000))
        assertEquals(false, Embed.giveUp(Embed.State.Failed("x", retry = true), 10_000))
        assertEquals(true, Embed.giveUp(Embed.State.Failed("x", retry = true), 41_000))
    }
    @Test fun leftoverCopyOnTheMainScreenIsNoticed() {
        assertEquals(true, EmbedText.only(text, "ru.yandex.yandexnavi", 1)); assertEquals(false, EmbedText.only(text, "ru.yandex.yandexnavi", 0))
        val two = text + "Stack id=20 bounds=[0,0][1280,640] displayId=0 userId=0\n  taskId=9: ru.yandex.yandexnavi/ru.yandex.Main bounds=[0,0][1,1]\n"
        assertEquals(false, EmbedText.only(two, "ru.yandex.yandexnavi", 1))
    }
    @Test fun brokenTextIsSafe() = assertEquals(-1, EmbedText.stackOf("Stack id=\nx", "a", 0))
}
