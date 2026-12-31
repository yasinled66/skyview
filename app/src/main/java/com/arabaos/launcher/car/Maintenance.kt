package com.arabaos.launcher.car

import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.net.SafeTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.time.temporal.ChronoUnit

/**
 * Bakım hatırlatmaları. Km ve tarihleri kullanıcı yazar; SkyView bakım aralığı uydurmaz.
 * Km kalanı yalnızca araçtan okunan toplam km ile hesaplanır.
 */
internal object Maintenance {
    data class Item(val name: String, val km: Int?, val day: LocalDate?)
    enum class Level { LATE, SOON, OK, UNKNOWN }
    data class Due(val item: Item, val kmLeft: Int?, val daysLeft: Long?) {
        val level get() = when {
            kmLeft == null && daysLeft == null -> Level.UNKNOWN
            (kmLeft ?: 1) <= 0 || (daysLeft ?: 0) < 0 -> Level.LATE
            (kmLeft ?: Int.MAX_VALUE) <= SOON_KM || (daysLeft ?: Long.MAX_VALUE) <= SOON_DAYS -> Level.SOON
            else -> Level.OK
        }
        /** "800 km · 12 gün kaldı" / "300 km geçti" */
        val text: String get() {
            val late = listOfNotNull(kmLeft?.takeIf { it <= 0 }?.let { if (it == 0) "km doldu" else "${-it} km geçti" }, daysLeft?.takeIf { it < 0 }?.let { "${-it} gün geçti" })
            if (late.isNotEmpty()) return late.joinToString(" · ")
            if (kmLeft == null && daysLeft == 0L) return "bugün"
            val left = listOfNotNull(kmLeft?.let { "$it km" }, daysLeft?.let { if (it == 0L) "bugün" else "$it gün" })
            return if (left.isEmpty()) "km okunamıyor" else left.joinToString(" · ") + if (daysLeft == 0L) "" else " kaldı"
        }
    }

    const val SOON_KM = 1000
    const val SOON_DAYS = 30L
    val NAMES = listOf("Bakım", "Lastik değişimi", "Muayene", "Trafik sigortası", "Kasko")
    private const val KEY = "maintenance"
    private val FMT = DateTimeFormatter.ofPattern("d.M.uuuu").withResolverStyle(ResolverStyle.STRICT)

    private val _items = MutableStateFlow<List<Item>>(emptyList())
    val items: StateFlow<List<Item>> = _items

    fun load() { _items.value = decode(Prefs.getString(KEY)) }
    /** Aynı adlı kaydın yerine geçer; km de tarih de yoksa kayıt silinir */
    fun save(item: Item) = store(_items.value.filterNot { it.name == item.name } + listOf(item).filter { it.km != null || it.day != null })
    fun remove(name: String) = store(_items.value.filterNot { it.name == name })
    private fun store(l: List<Item>) { _items.value = l; Prefs.putString(KEY, encode(l)) }

    /** Araç saati yanlışsa tarih karşılaştırılmaz */
    fun today(): LocalDate? = if (SafeTime.systemWrong()) null else Instant.ofEpochMilli(SafeTime.now()).atZone(ZoneId.systemDefault()).toLocalDate()

    /** En acil olan başta */
    fun due(items: List<Item>, odometer: Int?, today: LocalDate?): List<Due> = items.map { i ->
        Due(i, if (i.km != null && odometer != null) i.km - odometer else null, if (i.day != null && today != null) ChronoUnit.DAYS.between(today, i.day) else null)
    }.sortedWith(compareBy({ it.level }, { minOf(it.daysLeft ?: 9999L, (it.kmLeft ?: 999_999) / 40L) }))

    fun parseDay(text: String): LocalDate? = runCatching { LocalDate.parse(text.trim().replace('/', '.').replace('-', '.'), FMT) }.getOrNull()?.takeIf { it.year in 2020..2100 }
    fun parseKm(text: String): Int? = text.replace(".", "").replace(" ", "").toIntOrNull()?.takeIf { it in 1..2_000_000 }
    fun show(day: LocalDate): String = "%02d.%02d.%d".format(day.dayOfMonth, day.monthValue, day.year)

    fun encode(l: List<Item>): String = JSONArray(l.map { JSONObject().put("n", it.name).put("k", it.km ?: -1).put("d", it.day?.toString() ?: "") }).toString()
    fun decode(s: String?): List<Item> = runCatching {
        val a = JSONArray(s ?: "[]")
        (0 until a.length()).map { a.getJSONObject(it).let { o -> Item(o.getString("n"), o.optInt("k", -1).takeIf { k -> k > 0 }, o.optString("d").takeIf { d -> d.isNotEmpty() }?.let(LocalDate::parse)) } }
    }.getOrDefault(emptyList())
}
