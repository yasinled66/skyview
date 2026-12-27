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
    @Test fun carAppIsNotStopped() { assertEquals("am start --user 10 --display 3 -f 0x10008000 -n 'com.skycar.airseatassistor/.ui.MainActivity'", EmbedText.start(10, 3, "com.skycar.airseatassistor/.ui.MainActivity", false)) }
    @Test fun stockInputHasNoDisplay() {
        assertEquals(false, EmbedText.inputTakesDisplay("Usage: input [<source>] <command> [<arg>...]\n text <string> (Default: touchscreen)"))
        assertEquals(true, EmbedText.inputTakesDisplay("Usage: input [<source>] [-d DISPLAY_ID] <command> [<arg>...]"))
    }
    @Test fun onlyOurRouteLinksReachTheShell() {
        assertEquals(true, EmbedText.routeOk("ru.yandex.yandexnavi", "yandexnavi://build_route_on_map?lat_to=41.000000&lon_to=29.000000"))
        assertEquals(true, EmbedText.routeOk("ru.yandex.yandexmaps", "yandexmaps://maps.yandex.ru/?rtext=~41.000000,29.000000&rtt=auto"))
        assertEquals(false, EmbedText.routeOk("ru.yandex.yandexnavi", "yandexnavi://build_route_on_map?lat_to=41.0&lon_to=29.0'; reboot #"))
        assertEquals(false, EmbedText.routeOk("com.android.settings", "yandexnavi://build_route_on_map?lat_to=41.0&lon_to=29.0"))
    }
    @Test fun brokenTextIsSafe() = assertEquals(-1, EmbedText.stackOf("Stack id=\nx", "a", 0))
}
