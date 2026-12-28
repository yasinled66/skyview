package com.arabaos.launcher.drive

import org.junit.Assert.assertEquals
import org.junit.Test

class YandexLinksTest {
    private val h = 3_600_000L
    @Test fun onlyTheLastDayCounts() = assertEquals(listOf(90 * h, 99 * h), YandexLinks.recent("${70 * h},${90 * h},${99 * h}", 100 * h))
    @Test fun clockSetBackDropsFutureEntries() = assertEquals(emptyList<Long>(), YandexLinks.recent("${200 * h}", 100 * h))
    @Test fun brokenLogIsEmpty() { assertEquals(emptyList<Long>(), YandexLinks.recent(null, h)); assertEquals(emptyList<Long>(), YandexLinks.recent("a,,", h)) }
}
