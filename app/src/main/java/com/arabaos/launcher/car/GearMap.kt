package com.arabaos.launcher.car

import com.arabaos.launcher.data.Prefs

/**
 * Vites okuması. ET5'te asıl kaynak üreticinin DRIVER_GEAR_LEVEL (0x11400460) verisidir: R=1, N=2, D=3, S=4, P=5.
 * Standart CURRENT_GEAR 0x11400401 ve GEAR_SELECTION 0x11400400 bu araçta hep 4 (P) kalıyor; yalnızca
 * teşhis ve elle seçim içindir (Android standardı: N=1, R=2, P=4, D=8, 16+ ileri). Araç farklı sayılar
 * kullanıyorsa kullanıcı araçta vitesi değiştirip "Bu P / R / N / D" diyerek eşleştirir; o kaynak
 * için yalnızca kullanıcının bastığı değerler kullanılır. Hiçbir değer tahmin edilmez.
 */
object GearMap {
    const val CURRENT = 0x11400401
    const val SELECTION = 0x11400400
    /** Üreticinin vites verisi (yalnızca okunur) */
    const val LEVEL = 0x11400460
    val IDS = intArrayOf(LEVEL, CURRENT, SELECTION)

    /** Bir kaynağın son ham değeri: nereden geldiği ve ne zaman (elapsedRealtime ms) */
    data class Raw(val value: Int? = null, val via: String = "yok", val atMs: Long = 0L) {
        fun ageMs(): Long? = if (atMs == 0L) null else (android.os.SystemClock.elapsedRealtime() - atMs).takeIf { it >= 0L }
        fun ageSec(): Long? = ageMs()?.div(1000)
    }

    @Volatile var cur = Raw(); private set
    @Volatile var sel = Raw(); private set
    @Volatile var lvl = Raw(); private set
    @Volatile var speedKmh: Int? = null; private set
    /** Son karar ve nedeni (teşhis için) */
    @Volatile var lastReason: String = "henüz okunmadı"; private set

    fun clearReadings() { cur = Raw(); sel = Raw(); lvl = Raw() }
    fun record(id: Int, value: Int?, via: String, ageMs: Long = 0L) {
        if (value == null) return
        val r = Raw(value, via, android.os.SystemClock.elapsedRealtime() - ageMs.coerceAtLeast(0L))
        when (id) { CURRENT -> cur = r; SELECTION -> sel = r; LEVEL -> lvl = r }
    }

    /** "lvl" (üretici verisi 0x11400460, varsayılan), "sel" (seçilen vites 0x11400400), "cur" (yalnızca gerçek vites), "auto" (ikisi aynıysa) */
    var source: String
        get() = runCatching { Prefs.getString("gear_src2") }.getOrNull() ?: "lvl"
        set(v) { Prefs.putString("gear_src2", v) }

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

    fun reset() { IDS.forEach { Prefs.putString(key(it), null) }; source = "lvl" }

    /** Üretici verisinin harfi; S (spor) da ileri vitestir. Tanınmayan sayı gösterilmez. */
    fun level(v: Int?): String? = when (v) { 1 -> "R"; 2 -> "N"; 3, 4 -> "D"; 5 -> "P"; else -> null }

    fun standard(v: Int?): String? = when {
        v == null -> null
        v == 4 -> "P"
        v == 2 -> "R"
        v == 1 -> "N"
        v in 8..4096 && (v and (v - 1)) == 0 -> "D"
        else -> null
    }

    /** Ham değerin harfi: kullanıcı eşleştirmesi varsa yalnızca o, yoksa kaynağın kendi kodları */
    fun letter(id: Int, v: Int?): String? {
        if (v == null) return null
        val c = custom(id)
        return if (c.isNotEmpty()) c[v] else if (id == LEVEL) level(v) else standard(v)
    }

    /**
     * Gösterilecek vites ya da null (bilinmiyor). 10 sn'den eski değer kullanılmaz. Araç hareket
     * ederken (> 0 km/sa) "P" çelişkilidir, gösterilmez. Otomatikte iki kaynak farklı diyorsa
     * hangisinin doğru olduğu bilinmediği için vites gösterilmez. Üretici verisi okunamıyorsa
     * takılı kalan standart değer onun yerine geçmez.
     */
    fun decide(speed: Int?): String? {
        speedKmh = speed
        val fresh = { r: Raw -> r.ageMs()?.let { it in 0L..10_000L } == true }
        val c = if (fresh(cur)) letter(CURRENT, cur.value) else null
        val s = if (fresh(sel)) letter(SELECTION, sel.value) else null
        val l = if (fresh(lvl)) letter(LEVEL, lvl.value) else null
        val from = source
        val out = pick(from, l, c, s, speed)
        val moving = speed != null && speed > 0
        lastReason = when {
            out != null -> "gösterilen $out"
            from == "lvl" && l == null -> if (lvl.value == null) "üretici vites verisi (0x11400460) okunamadı" else if (!fresh(lvl)) "üretici vites verisi eski" else "vites kodu ${lvl.value} tanınmadı"
            from != "lvl" && c == null && s == null -> "iki kaynak da okunamadı ya da tanınmadı"
            moving && (if (from == "lvl") l == "P" else c == "P" || s == "P") -> "araç hareketliyken P okundu, gösterilmedi"
            else -> "kaynaklar farklı (gerçek=${c ?: "?"}, seçilen=${s ?: "?"}), gösterilmedi"
        }
        return out
    }

    /** Kaynaklardan gösterilecek harf (saf fonksiyon, test edilir) */
    internal fun pick(source: String, l: String?, c: String?, s: String?, speed: Int?): String? {
        val moving = speed != null && speed > 0
        fun ok(x: String?) = x != null && !(moving && x == "P")
        return when (source) {
            "lvl" -> l.takeIf(::ok)
            "cur" -> c.takeIf(::ok)
            "sel" -> s.takeIf(::ok)
            else -> when {
                c != null && s != null -> if (c == s && ok(c)) c else null
                else -> (c ?: s).takeIf(::ok)
            }
        }
    }

    /** Üreticinin kendi vites verisinden son 10 sn'de okunan harf; standart (bu araçta takılı) veriler sayılmaz */
    fun maker(): String? = lvl.takeIf { r -> r.ageMs()?.let { it in 0L..10_000L } == true }?.let { letter(LEVEL, it.value) }

    fun rawText(): String {
        fun f(r: Raw) = r.value?.let { "$it (${r.via}, ${r.ageSec()} sn önce)" } ?: "yok"
        return "üretici=${f(lvl)} gerçek=${f(cur)} seçilen=${f(sel)} hız=${speedKmh ?: "yok"}"
    }
}
