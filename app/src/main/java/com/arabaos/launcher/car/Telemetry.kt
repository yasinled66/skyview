package com.arabaos.launcher.car

import android.content.Context
import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.net.SafeTime
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Ayrıntılı telemetri. Android 9'un standart araç arayüzü batarya voltajı, akımı, 12V, sıcaklık, hücre
 * gerilimi ve izolasyon vermez. Bu değerler yalnızca kullanıcı aracın kendi ekranında gördüğü değeri yazıp
 * SkyView'in aracın (salt okunur) özellik listesinde eşleşeni bulmasıyla ve kullanıcı onu seçerse gösterilir.
 * Hiçbir değer koda sabit yazılmaz, tahmin edilmez; atanmamışsa "okunamıyor" yazar.
 */
object Telemetry {
    data class Item(val key: String, val title: String, val unit: String)

    val ASSIGNABLE = listOf(
        Item("hv_v", "Batarya voltajı", "V"),
        Item("hv_a", "Batarya akımı", "A"),
        Item("lv12", "12V akü", "V"),
        Item("bat_t", "Batarya sıcaklığı", "°C"),
        Item("cell_max", "En yüksek hücre gerilimi", "V"),
        Item("cell_min", "En düşük hücre gerilimi", "V"),
        Item("iso", "İzolasyon direnci", "kΩ"),
    )
    private val SCALES = floatArrayOf(1f, 0.1f, 0.01f, 0.001f, 10f, 1000f)

    data class Assign(val id: Int, val scale: Float)

    /** Atanmış özellikler (anahtar → özellik numarası ve ölçek) */
    @Volatile var assigned: Map<String, Assign> = emptyMap()
        private set
    val version = MutableStateFlow(0)

    fun load() {
        assigned = ASSIGNABLE.mapNotNull { it ->
            val id = Prefs.getString("tele_${it.key}")?.toLongOrNull(16)?.toInt() ?: return@mapNotNull null
            it.key to Assign(id, Prefs.getString("tele_${it.key}_s")?.toFloatOrNull() ?: 1f)
        }.toMap()
    }

    fun ids(): Set<Int> = assigned.values.map { it.id }.toSet()

    fun assign(key: String, a: Assign?) {
        Prefs.putString("tele_$key", a?.let { "%08x".format(it.id) })
        Prefs.putString("tele_${key}_s", a?.scale?.toString())
        load(); version.value++
    }

    fun value(v: VehicleRepo.Vehicle, key: String): Float? {
        val a = assigned[key] ?: return null
        return v.extra[a.id]?.let { it * a.scale }
    }

    data class Match(val id: Int, val raw: Float, val scale: Float)

    /** Aracın ekranındaki değerle (salt okunur dumpsys çıktısında) eşleşen özellikleri arar */
    fun find(context: Context, target: Float): Pair<String, List<Match>> {
        val text = when (val r = Adb.shell(context, "dumpsys car_service 2>/dev/null")) {
            is Adb.R.Out -> r.text
            Adb.R.Slow -> return Adb.SLOW to emptyList()
            Adb.R.Approval -> return "ADB onayı bekleniyor: araç ekranındaki onayı kabul edin." to emptyList()
            Adb.R.Unreachable -> return "ADB kapalı: karşılaştırma yapılamadı (Ayarlar > Geliştirici > ADB, 5555)." to emptyList()
        }
        val tol = maxOf(Math.abs(target) * 0.01f, 0.06f)
        val out = LinkedHashMap<Int, Match>()
        val idRe = Regex("(?i)0x(1[0-9a-f]{7})")
        val num = Regex("(?:floatValues|int32Values|int64Values):\\s*\\[\\s*(-?[0-9.]+(?:[eE][+-]?[0-9]+)?)|mValue=(-?[0-9.]+(?:[eE][+-]?[0-9]+)?)")
        for (line in text.lines()) {
            val id = idRe.find(line)?.groupValues?.get(1)?.toLong(16)?.toInt() ?: continue
            val m = num.find(line) ?: continue
            val raw = (m.groupValues[1].ifEmpty { m.groupValues[2] }).toFloatOrNull() ?: continue
            for (s in SCALES) if (Math.abs(raw * s - target) <= tol) { out.putIfAbsent(id, Match(id, raw, s)); break }
        }
        val sb = StringBuilder("Aranan değer: $target · eşleşen özellik: ${if (out.isEmpty()) "yok" else out.size}")
        out.values.take(8).forEach { sb.append("\n0x%08X = %s (×%s)".format(it.id, it.raw, it.scale)) }
        return sb.toString() to out.values.take(8).toList()
    }
}

/**
 * Günlük enerji kaydı (son 14 gün): şarj yüzdesindeki düşüş = kullanılan, artış = şarj edilen, km farkı.
 * Yalnızca araçtan okunan gerçek şarj yüzdesi ve kilometreden hesaplanır; okunamayan gün boş kalır.
 * kWh, 86 kWh batarya varsayımıyla yaklaşıktır ve öyle etiketlenir.
 */
object EnergyLog {
    data class Day(val date: String, val usedPct: Int, val chargedPct: Int, val km: Int?)

    val days = MutableStateFlow<List<Day>>(emptyList())
    private var lastSoc: Int? = null
    private var data = JSONObject()
    private var loaded = false

    private fun load() {
        if (loaded) return
        loaded = true
        data = runCatching { JSONObject(Prefs.getString("energy_days") ?: "{}") }.getOrDefault(JSONObject())
        publish()
    }

    @Synchronized
    fun onVehicle(v: VehicleRepo.Vehicle) {
        load()
        if (v.status != "ok") return
        val soc = v.socPct ?: return
        if (SafeTime.systemWrong()) return // araç saati yanlışsa güne yazılmaz
        val key = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(SafeTime.now()))
        val d = data.optJSONObject(key) ?: JSONObject().also { data.put(key, it) }
        val prev = lastSoc
        lastSoc = soc
        var changed = false
        if (prev != null && soc != prev && Math.abs(soc - prev) <= 15) {
            if (soc < prev) d.put("u", d.optInt("u") + (prev - soc)) else d.put("c", d.optInt("c") + (soc - prev))
            changed = true
        }
        v.odometerKm?.let { km ->
            if (!d.has("k0")) { d.put("k0", km); changed = true }
            if (d.optInt("k1", -1) != km) { d.put("k1", km); changed = true }
        }
        if (!changed) return
        // 14 günden eskiyi sil
        val keys = data.keys().asSequence().toList().sorted()
        keys.dropLast(14).forEach { data.remove(it) }
        Prefs.putString("energy_days", data.toString())
        publish()
    }

    private fun publish() {
        days.value = data.keys().asSequence().toList().sortedDescending().map { k ->
            val d = data.getJSONObject(k)
            val km = if (d.has("k0") && d.has("k1")) (d.getInt("k1") - d.getInt("k0")).takeIf { it >= 0 } else null
            Day(k, d.optInt("u"), d.optInt("c"), km)
        }
    }

    /** Telefona giden özet: son 7 gün ve son 10 şarj */
    fun phoneJson(): JSONObject {
        load()
        val o = JSONObject()
        o.put("gunler", JSONArray().apply {
            days.value.take(7).forEach { put(JSONObject().put("tarih", it.date).put("kullanilanYuzde", it.usedPct).put("sarjYuzde", it.chargedPct).apply { it.km?.let { k -> put("km", k) } }) }
        })
        o.put("sarjlar", JSONArray().apply {
            ChargeLog.sessions.value.take(10).forEach { s ->
                put(JSONObject().put("baslangic", s.startUtc).put("ilkYuzde", s.startSoc).put("sonYuzde", s.endSoc)
                    .put("sureSn", s.durationSec).put("kWh", Math.round(s.kWh * 10) / 10.0).put("suruyor", s.open))
            }
        })
        o.put("not", "kWh 86 kWh batarya varsayımıyla yaklaşıktır")
        return o
    }
}
