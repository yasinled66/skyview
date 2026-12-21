package com.arabaos.launcher.car

import com.arabaos.launcher.data.Prefs

/**
 * Vites okuması: iki kaynak (CURRENT_GEAR 0x11400401, GEAR_SELECTION 0x11400400) ayrı ayrı izlenir.
 * Varsayılan çeviri Android standardıdır (N=1, R=2, P=4, D=8, 16+ ileri). Araç farklı sayılar
 * kullanıyorsa kullanıcı araçta vitesi değiştirip "Bu P / R / N / D" diyerek eşleştirir; o kaynak
 * için yalnızca kullanıcının bastığı değerler kullanılır. Hiçbir değer tahmin edilmez.
 */
object GearMap {
    const val CURRENT = 0x11400401
    const val SELECTION = 0x11400400

    /** Bir kaynağın son ham değeri: nereden geldiği ve ne zaman (elapsedRealtime ms) */
    data class Raw(val value: Int? = null, val via: String = "yok", val atMs: Long = 0L) {
        fun ageSec(): Long? = if (atMs == 0L) null else (android.os.SystemClock.elapsedRealtime() - atMs) / 1000
    }

    @Volatile var cur = Raw(); private set
    @Volatile var sel = Raw(); private set
    @Volatile var speedKmh: Int? = null; private set
    /** Son karar ve nedeni (teşhis için) */
    @Volatile var lastReason: String = "henüz okunmadı"; private set

    fun clearReadings() { cur = Raw(); sel = Raw() }
    fun record(id: Int, value: Int?, via: String, ageMs: Long = 0L) {
        if (value == null) return
        val r = Raw(value, via, android.os.SystemClock.elapsedRealtime() - ageMs.coerceAtLeast(0L))
        if (id == CURRENT) cur = r else if (id == SELECTION) sel = r
    }

    /** "sel" (seçilen vites 0x11400400, varsayılan), "cur" (yalnızca gerçek vites), "auto" (ikisi aynıysa). Gerçek vites varsayılanda yalnızca teşhistir. */
    var source: String
        get() = runCatching { Prefs.getString("gear_src") }.getOrNull() ?: "sel"
        set(v) { Prefs.putString("gear_src", v) }

    private fun key(id: Int) = "gear_map_%08x".format(id)

    /** Kullanıcı eşleştirmesi: ham değer → harf */
    fun custom(id: Int): Map<Int, String> = runCatching {
        (Prefs.getString(key(id)) ?: "").split(',').mapNotNull { p ->
            val (k, v) = p.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
            k.toIntOrNull()?.let { it to v }
        }.toMap()
    }.getOrDefault(emptyMap())

    fun assign(id: Int, raw: Int, letter: String) {
        val m = custom(id).filterValues { it != letter }.toMutableMap()
        m[raw] = letter
        Prefs.putString(key(id), m.entries.joinToString(",") { "${it.key}:${it.value}" })
    }

    fun reset() { Prefs.putString(key(CURRENT), null); Prefs.putString(key(SELECTION), null); source = "sel" }

    fun standard(v: Int?): String? = when {
        v == null -> null
        v == 4 -> "P"
        v == 2 -> "R"
        v == 1 -> "N"
        v in 8..4096 && (v and (v - 1)) == 0 -> "D"
        else -> null
    }

    /** Ham değerin harfi: kullanıcı eşleştirmesi varsa yalnızca o, yoksa Android standardı */
    fun letter(id: Int, v: Int?): String? {
        if (v == null) return null
        val c = custom(id)
        return if (c.isNotEmpty()) c[v] else standard(v)
    }

    /**
     * Gösterilecek vites ya da null (bilinmiyor). 10 sn'den eski değer kullanılmaz. Araç hareket
     * ederken (> 0 km/sa) "P" çelişkilidir, gösterilmez. Otomatikte iki kaynak farklı diyorsa
     * hangisinin doğru olduğu bilinmediği için vites gösterilmez.
     */
    fun decide(speed: Int?): String? {
        speedKmh = speed
        val fresh = { r: Raw -> r.ageSec()?.let { it in 0..10 } == true }
        val c = if (fresh(cur)) letter(CURRENT, cur.value) else null
        val s = if (fresh(sel)) letter(SELECTION, sel.value) else null
        val moving = speed != null && speed > 0
        fun ok(x: String?) = x != null && !(moving && x == "P")
        val out = when (source) {
            "cur" -> c.takeIf(::ok)
            "sel" -> s.takeIf(::ok)
            else -> when {
                c != null && s != null -> if (c == s && ok(c)) c else null
                else -> (c ?: s).takeIf(::ok)
            }
        }
        lastReason = when {
            out != null -> "gösterilen $out"
            c == null && s == null -> "iki kaynak da okunamadı ya da tanınmadı"
            moving && (c == "P" || s == "P") -> "araç hareketliyken P okundu, gösterilmedi"
            else -> "kaynaklar farklı (gerçek=${c ?: "?"}, seçilen=${s ?: "?"}), gösterilmedi"
        }
        return out
    }

    fun rawText(): String {
        fun f(r: Raw) = r.value?.let { "$it (${r.via}, ${r.ageSec()} sn önce)" } ?: "yok"
        return "gerçek=${f(cur)} seçilen=${f(sel)} hız=${speedKmh ?: "yok"}"
    }
}
