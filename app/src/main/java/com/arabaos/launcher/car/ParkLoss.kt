package com.arabaos.launcher.car

import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.net.SafeTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/** Bir park: başlangıç ve son okunan yüzde. Araç uyurken okunamaz; açılınca okunan ilk yüzde kaybı gösterir. */
internal data class Park(val start: Long, val startSoc: Int, val end: Long, val endSoc: Int, val km: Int?) {
    val hours get() = (end - start) / 3_600_000.0
    val loss get() = (startSoc - endSoc).coerceAtLeast(0)
    /** Günlük kayıp; yüzde tam sayı okunduğu için 12 saatten kısa parkta anlamsızdır */
    val perDay: Double? get() = if (hours >= 12) loss / (hours / 24) else null
}

internal object ParkTrack {
    const val MIN_MS = 3_600_000L // trafikte ve kısa duruşlar kayda girmez
    data class Next(val open: Park?, val finished: Park? = null)

    /** Yeni okuma. [charging] kablo takılı demektir; kablo bilgisi yoksa 2 puanlık artış da şarj sayılır. */
    fun step(open: Park?, at: Long, soc: Int, km: Int?, moving: Boolean, charging: Boolean): Next {
        val fresh = if (moving || charging) null else Park(at, soc, at, soc, km)
        if (open == null) return Next(fresh)
        // Saat geri gitti ya da SkyView görmeden yol yapıldı: bu park ölçülemez
        if (at < open.end || km != null && open.km != null && abs(km - open.km) > 1) return Next(fresh)
        if (soc >= open.endSoc + 2) return Next(fresh, open.done())
        val last = open.copy(end = at, endSoc = soc, km = open.km ?: km)
        return if (moving || charging) Next(null, last.done()) else Next(last)
    }
    private fun Park.done() = takeIf { end - start >= MIN_MS }
}

/** Parktaki batarya kaybı; yalnızca araçtan okunan gerçek yüzde ve doğru saatle kaydedilir. */
internal object ParkLoss {
    private const val KEY = "park_loss"
    private const val KEY_OPEN = "park_open"
    private const val SAVE_MS = 5 * 60_000L
    private val _list = MutableStateFlow<List<Park>>(emptyList())
    /** Yeniden eskiye biten parklar */
    val list: StateFlow<List<Park>> = _list
    private val _open = MutableStateFlow<Park?>(null)
    val open: StateFlow<Park?> = _open
    private var saved: Park? = null

    fun load() {
        _list.value = decode(Prefs.getString(KEY))
        _open.value = decode(Prefs.getString(KEY_OPEN)).firstOrNull().also { saved = it }
    }

    fun onVehicle(v: VehicleRepo.Vehicle) {
        if (v.status != "ok" || SafeTime.systemWrong()) return
        val soc = v.socPct?.takeIf { it in 0..100 } ?: return
        if (v.speedKmh == null && v.gear == null) return // duruyor mu bilinmiyor
        val moving = (v.speedKmh ?: 0) > 2 || v.gear == "D" || v.gear == "R"
        val next = ParkTrack.step(_open.value, SafeTime.now(), soc, v.odometerKm, moving, v.chargePortConnected == true)
        next.finished?.let { p -> _list.value = (listOf(p) + _list.value).take(30); Prefs.putString(KEY, encode(_list.value)) }
        val o = next.open; val s = saved
        if (o?.start != s?.start || o != null && s != null && (o.endSoc != s.endSoc || o.end - s.end >= SAVE_MS)) {
            saved = o; _open.value = o
            Prefs.putString(KEY_OPEN, encode(listOfNotNull(o)))
        } else if (o != null && o.end - (_open.value?.end ?: 0) >= 60_000) _open.value = o
    }

    fun clear() { _list.value = emptyList(); Prefs.putString(KEY, null) }

    fun encode(l: List<Park>): String = JSONArray(l.map { JSONObject().put("a", it.start).put("s", it.startSoc).put("b", it.end).put("e", it.endSoc).put("k", it.km ?: -1) }).toString()
    fun decode(s: String?): List<Park> = runCatching {
        val a = JSONArray(s ?: "[]")
        (0 until a.length()).map { a.getJSONObject(it).let { o -> Park(o.getLong("a"), o.getInt("s"), o.getLong("b"), o.getInt("e"), o.optInt("k", -1).takeIf { k -> k >= 0 }) } }
    }.getOrDefault(emptyList())
}
