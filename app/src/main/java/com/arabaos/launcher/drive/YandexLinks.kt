package com.arabaos.launcher.drive

import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.net.SafeTime

/**
 * Yandex Navigasyon, başka uygulamadan gelen rota bağlantısını 24 saatte 5 kez kabul eder; sonrasında rota yerine tarayıcı sayfası açar
 * (yandex.ru/dev/navigator, "Ограничения"). Sınır aşılmaz: SkyView kendi gönderdiklerini sayar, dolunca nedenini söyler.
 */
object YandexLinks {
    const val LIMIT = 5
    private const val DAY = 24 * 3_600_000L
    private const val KEY = "yandex_links"

    /** Son 24 saatteki gönderimler; saati sonradan düzelen araçta ileride kalan kayıtlar atılır */
    internal fun recent(log: String?, now: Long): List<Long> =
        log.orEmpty().split(',').mapNotNull { it.toLongOrNull() }.filter { it <= now + 60_000 && now - it < DAY }

    fun left(now: Long = SafeTime.now()): Int = (LIMIT - recent(Prefs.getString(KEY), now).size).coerceAtLeast(0)
    fun used(now: Long = SafeTime.now()) = Prefs.putString(KEY, (recent(Prefs.getString(KEY), now) + now).takeLast(LIMIT).joinToString(","))
}
