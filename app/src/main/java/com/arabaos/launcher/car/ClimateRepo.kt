package com.arabaos.launcher.car

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Aracın klima uygulamasının (com.coolwell.ai.skyhvac) izinsiz okunabilen veritabanından
 * klimanın gerçek durumunu okur. Yalnızca okur; komut göndermez.
 */
object ClimateRepo {
    data class Climate(
        val power: Boolean,
        val auto: Boolean,
        val compressor: Boolean,
        val frontDefrost: Boolean,
        val rearDefrost: Boolean,
        val setTemp: Float?,
        val fan: Int?,
        val inside: Float?,
        val outside: Float?,
        /** Sağlayıcının tüm sütunları (ayrıntılı klima ekranı; anlamı araçta doğrulanmamış olanlar "ham" yazılır) */
        val raw: Map<String, String> = emptyMap(),
    )

    private val URI: Uri = Uri.parse("content://com.coolwell.ai.skyhvac.database/airconditioner")
    private val _state = MutableStateFlow<Climate?>(null)
    val state: StateFlow<Climate?> = _state
    private var job: Job? = null

    private val _regen = MutableStateFlow<String?>(null)
    /** Aracın enerji geri kazanım (rejen) tablosunun ham değerleri, ör. "level=2" */
    val regen: StateFlow<String?> = _regen
    private val RECOVERY = Uri.parse("content://com.skyworth.car.aisettings.vehiclecontrol.database/recovery")

    private fun readRaw(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (!c.moveToFirst()) return@use "boş"
            (0 until c.columnCount).filter { c.getColumnName(it) != "_id" }
                .joinToString(" ") { "${c.getColumnName(it)}=${runCatching { c.getString(it) }.getOrNull()}" }
        }
    }.getOrElse { "okunamadı" }

    fun start(context: Context) {
        if (job?.isActive == true) return
        val app = context.applicationContext
        job = CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            var empty = 0
            while (isActive) {
                _state.value = runCatching { read(app) }.getOrNull()
                _regen.value = readRaw(app, RECOVERY)
                // Klima uygulaması olmayan cihazda her 2 sn'de bir boşuna sorulmaz
                empty = if (_state.value == null) empty + 1 else 0
                delay(if (empty >= 5) 30_000 else 2_000)
            }
        }
    }

    /** Anlık okuma (arka planda çağrılır); okunamazsa null */
    fun now(context: Context): Climate? = runCatching { read(context) }.getOrNull()?.also { _state.value = it }

    private fun read(context: Context): Climate? =
        context.contentResolver.query(URI, null, null, null, null)?.use { c ->
            if (!c.moveToFirst()) return null
            fun i(n: String) = c.getColumnIndex(n).takeIf { it >= 0 && !c.isNull(it) }?.let { runCatching { c.getString(it)?.toFloatOrNull()?.takeIf { x -> x.isFinite() && x % 1f == 0f }?.toInt() }.getOrNull() }
            fun f(n: String) = c.getColumnIndex(n).takeIf { it >= 0 && !c.isNull(it) }?.let { runCatching { c.getString(it)?.toFloatOrNull()?.takeIf { x -> x.isFinite() } }.getOrNull() }
            Climate(
                power = i("power") == 1,
                auto = i("auto") == 1,
                compressor = i("compressor") == 1,
                frontDefrost = i("frontdefrosting") == 1,
                rearDefrost = i("reardefrosting") == 1,
                setTemp = f("temperature")?.takeIf { it in 5f..45f },
                fan = i("windlevel")?.takeIf { it in 0..20 },
                inside = f("insidetemperature")?.takeIf { it in -50f..85f },
                outside = f("outsidetemperature")?.takeIf { it in -60f..70f },
                raw = (0 until c.columnCount).filter { c.getColumnName(it) != "_id" }
                    .associate { c.getColumnName(it) to (runCatching { c.getString(it) }.getOrNull() ?: "") },
            )
        }
}
