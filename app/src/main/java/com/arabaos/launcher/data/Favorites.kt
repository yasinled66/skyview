package com.arabaos.launcher.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Kayıtlı yerler: Ev, İş ve favoriler (cihazda saklanır) */
object Favorites {
    data class Fav(val label: String, val name: String, val lat: Double, val lon: Double)

    private val _list = MutableStateFlow<List<Fav>>(emptyList())
    val list: StateFlow<List<Fav>> = _list

    fun load() {
        _recent.value = runCatching {
            val a = JSONArray(Prefs.getString("recent") ?: "[]")
            (0 until a.length()).map { a.getJSONObject(it).let { o -> Fav("Son", o.getString("n"), o.getDouble("a"), o.getDouble("o")) } }
        }.getOrDefault(emptyList())
        _list.value = runCatching {
            val a = JSONArray(Prefs.getString("favs") ?: "[]")
            (0 until a.length()).map { a.getJSONObject(it).let { o -> Fav(o.getString("l").let { l -> if (l == "İş") "İş 1" else l }, o.getString("n"), o.getDouble("a"), o.getDouble("o")) } }
        }.getOrDefault(emptyList())
    }

    /** Ev/İş tek olur (yenisi eskisinin yerine geçer); favoriler eklenir */
    fun save(label: String, name: String, lat: Double, lon: Double) {
        val rest = _list.value.filterNot { (label in SLOTS && it.label == label) || (it.name == name && it.label == label) }
        store(rest + Fav(label, name, lat, lon))
    }

    /** Tek kayıt tutan yerler (yenisi eskisinin yerine geçer) */
    val SLOTS = listOf("Ev", "İş 1", "İş 2")

    fun remove(f: Fav) = store(_list.value - f)

    /** Son gidilen yerler (en yeni başta, en fazla 8) */
    private val _recent = MutableStateFlow<List<Fav>>(emptyList())
    val recent: StateFlow<List<Fav>> = _recent

    fun addRecent(name: String, lat: Double, lon: Double) {
        val l = (listOf(Fav("Son", name, lat, lon)) + _recent.value.filterNot { it.name == name }).take(8)
        _recent.value = l
        Prefs.putString("recent", JSONArray(l.map { JSONObject().put("n", it.name).put("a", it.lat).put("o", it.lon) }).toString())
    }

    fun clearRecent() { _recent.value = emptyList(); Prefs.putString("recent", "[]") }

    private fun store(l: List<Fav>) {
        val sorted = l.sortedBy { SLOTS.indexOf(it.label).let { i -> if (i < 0) 9 else i } }
        _list.value = sorted
        Prefs.putString("favs", JSONArray(sorted.map { JSONObject().put("l", it.label).put("n", it.name).put("a", it.lat).put("o", it.lon) }).toString())
    }
}
