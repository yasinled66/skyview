package com.arabaos.launcher.car

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.arabaos.launcher.net.SafeTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Şarj geçmişi. Yalnızca aracın okunan şarj yüzdesinden çıkarılır; araca hiçbir şey yazmaz.
 * Yüzde okunamıyorsa kayıt açılmaz (uydurma değer yok).
 *
 * Başlangıç: kablo takılı okunursa, ya da araç dururken yüzde art arda 2 puan yükselirse.
 * Bitiş: kablo çıkarsa, araç hareket ederse ya da yüzde 20 dakika artmazsa.
 */
object ChargeLog {
    /** Kullanıcının verdiği batarya kapasitesi (kWh). Enerji yaklaşık hesaplanır. */
    private const val BATTERY_KWH = 86.0
    private const val MAX = 50
    private const val IDLE_END_MS = 20 * 60_000L

    data class Session(
        val startUtc: Long,
        val startSoc: Int,
        val endSoc: Int,
        val durationSec: Long,
        val kWh: Double,
        val odometerKm: Int?,
        /** Hâlâ sürüyor mu */
        val open: Boolean = false,
    )

    private val _list = MutableStateFlow<List<Session>>(emptyList())
    /** Yeniden eskiye */
    val sessions: StateFlow<List<Session>> = _list

    private var prefs: android.content.SharedPreferences? = null

    // Açık oturum
    private var openStartUtc = 0L
    private var openStartSoc = -1
    private var openLastSoc = -1
    private var openStartElapsed = 0L
    private var lastRiseElapsed = 0L
    private var openOdo: Int? = null

    // Başlangıç algılama: durağanken yüzdenin yükselişi
    private var baseSoc = -1

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("chargelog", Context.MODE_PRIVATE)
        prefs = p
        _list.value = runCatching {
            val a = JSONArray(p.getString("list", "[]"))
            (0 until a.length()).map { a.getJSONObject(it).toSession() }
        }.getOrDefault(emptyList())
        // Uygulama şarj sırasında yeniden açıldıysa açık oturum sürer
        if (p.getInt("o_soc", -1) >= 0) {
            openStartSoc = p.getInt("o_soc", -1)
            openLastSoc = p.getInt("o_last", openStartSoc)
            openStartUtc = p.getLong("o_utc", 0L)
            openOdo = p.getInt("o_odo", -1).takeIf { it >= 0 }
            val dur = p.getLong("o_dur", 0L)
            openStartElapsed = SystemClock.elapsedRealtime() - dur * 1000
            lastRiseElapsed = SystemClock.elapsedRealtime()
            publishOpen()
        }
    }

    @Synchronized
    fun onVehicle(v: VehicleRepo.Vehicle) {
        val p = prefs ?: return
        val soc = v.socPct?.takeIf { it in 0..100 } ?: return
        val now = SystemClock.elapsedRealtime()
        val moving = (v.speedKmh ?: 0) > 2 || v.gear == "D" || v.gear == "R"
        val plugged = v.chargePortConnected

        if (openStartSoc < 0) {
            if (moving || plugged == false) { baseSoc = soc; return }
            if (baseSoc < 0 || soc < baseSoc) baseSoc = soc
            if (plugged == true || soc - baseSoc >= 2) {
                val start = if (plugged == true) soc else baseSoc
                openStartSoc = start
                openLastSoc = soc
                openStartUtc = SafeTime.now()
                openStartElapsed = now
                lastRiseElapsed = now
                openOdo = v.odometerKm
                Log.i("SKYA_DIAG", "şarj başladı: %$start")
                saveOpen(p, now)
                publishOpen()
            }
            return
        }

        if (soc > openLastSoc) { openLastSoc = soc; lastRiseElapsed = now }
        val idle = now - lastRiseElapsed > IDLE_END_MS && plugged != true
        if (moving || plugged == false || idle) {
            close(p, if (idle) lastRiseElapsed else now)
            baseSoc = soc
        } else {
            saveOpen(p, now)
            publishOpen()
        }
    }

    private fun close(p: android.content.SharedPreferences, endElapsed: Long) {
        val gained = openLastSoc - openStartSoc
        val list = _list.value.filterNot { it.open }
        val updated = if (gained >= 1) {
            val s = Session(
                openStartUtc, openStartSoc, openLastSoc,
                ((endElapsed - openStartElapsed) / 1000).coerceAtLeast(0),
                gained * BATTERY_KWH / 100.0, openOdo,
            )
            Log.i("SKYA_DIAG", "şarj bitti: %${s.startSoc} → %${s.endSoc}, ${s.durationSec / 60} dk")
            (listOf(s) + list).take(MAX)
        } else list
        openStartSoc = -1
        p.edit().putString("list", JSONArray(updated.map { it.toJson() }).toString())
            .remove("o_soc").remove("o_last").remove("o_utc").remove("o_odo").remove("o_dur").apply()
        _list.value = updated
    }

    private fun saveOpen(p: android.content.SharedPreferences, now: Long) {
        p.edit().putInt("o_soc", openStartSoc).putInt("o_last", openLastSoc).putLong("o_utc", openStartUtc)
            .putInt("o_odo", openOdo ?: -1).putLong("o_dur", (now - openStartElapsed) / 1000).apply()
    }

    private fun publishOpen() {
        val cur = Session(
            openStartUtc, openStartSoc, openLastSoc,
            ((SystemClock.elapsedRealtime() - openStartElapsed) / 1000).coerceAtLeast(0),
            (openLastSoc - openStartSoc).coerceAtLeast(0) * BATTERY_KWH / 100.0, openOdo, open = true,
        )
        _list.value = listOf(cur) + _list.value.filterNot { it.open }
    }

    @Synchronized
    fun clear() {
        val p = prefs ?: return
        p.edit().putString("list", "[]").apply()
        _list.value = _list.value.filter { it.open }
    }

    private fun Session.toJson() = JSONObject().put("t", startUtc).put("s", startSoc).put("e", endSoc)
        .put("d", durationSec).put("k", kWh).put("o", odometerKm ?: -1)

    private fun JSONObject.toSession() = Session(
        getLong("t"), getInt("s"), getInt("e"), getLong("d"), getDouble("k"),
        optInt("o", -1).takeIf { it >= 0 },
    )
}
