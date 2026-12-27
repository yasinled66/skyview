package com.arabaos.launcher.media

import com.arabaos.launcher.data.Prefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** "Kaydettiklerim" ve "Son dinlenenler": yalnızca bu cihazda durur, Google hesabıyla eşitlenmez */
object MediaLibrary {
    private const val RECENT = "media_recent"
    private const val SAVED = "media_saved"
    private const val MAX_RECENT = 30
    private const val MAX_SAVED = 200

    private val _recent = MutableStateFlow<List<Track>>(emptyList())
    val recent: StateFlow<List<Track>> = _recent
    private val _saved = MutableStateFlow<List<Track>>(emptyList())
    val saved: StateFlow<List<Track>> = _saved

    fun load() {
        _recent.value = decode(runCatching { Prefs.getString(RECENT) }.getOrNull())
        _saved.value = decode(runCatching { Prefs.getString(SAVED) }.getOrNull())
    }

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ')
    internal fun encode(list: List<Track>): String =
        list.joinToString("\n") { t -> listOf(t.id, t.title, t.channel, t.length).joinToString("\t") { clean(it) } }
    internal fun decode(text: String?): List<Track> = text.orEmpty().split('\n').mapNotNull {
        val p = it.split('\t')
        if (p.size == 4 && p[0].isNotBlank()) Track(p[0], p[1], p[2], p[3]) else null
    }
    internal fun first(list: List<Track>, t: Track, max: Int): List<Track> = (listOf(t) + list.filter { it.id != t.id }).take(max)
    internal fun toggled(list: List<Track>, t: Track): List<Track> =
        if (list.any { it.id == t.id }) list.filter { it.id != t.id } else first(list, t, MAX_SAVED)

    fun played(t: Track) {
        load()
        _recent.value = first(_recent.value, t, MAX_RECENT)
        runCatching { Prefs.putString(RECENT, encode(_recent.value)) }
    }

    fun toggleSaved(t: Track) {
        load()
        _saved.value = toggled(_saved.value, t)
        runCatching { Prefs.putString(SAVED, encode(_saved.value)) }
    }
}

/** Listede sıradaki parça (saf kural) */
internal object PlayOrder {
    /** Listede gidilecek yer; gidilecek yer yoksa null (o zaman sayfanın kendi düğmesi kullanılır) */
    fun step(size: Int, index: Int, delta: Int, shuffle: Boolean, pick: (Int) -> Int): Int? {
        if (index < 0 || size < 2) return null
        if (shuffle) return pick(size - 1).let { if (it >= index) it + 1 else it }
        return (index + delta).takeIf { it in 0 until size }
    }
}
