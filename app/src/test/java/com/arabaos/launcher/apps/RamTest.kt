package com.arabaos.launcher.apps

import org.junit.Assert.assertEquals
import org.junit.Test

class RamTest {
    @Test fun carAppsAndProtectedOnesAreKept() =
        assertEquals(listOf("oyun"), Ram.victims(listOf("arac" to true, "ru.yandex.yandexnavi" to false, "oyun" to false), setOf("ru.yandex.yandexnavi")))
}
