package com.arabaos.launcher.car

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Modifier
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Canlı teşhis: aracın kendi android.car kütüphanesine bağlanır, yalnızca OKUR.
 * Hiçbir set/write/command metodu çağrılmaz. Hata gizlenmez: her adımın sonucu ve
 * InvocationTargetException'ın gerçek nedeni (cause) rapora yazılır. Okunamayan değer 0 değil "—" olur.
 */
object LiveDiag {
    data class Check(val name: String, val ok: Boolean?, val detail: String)
    data class Prop(
        val id: Int, val area: Int, val name: String, val type: String, val unit: String,
        val raw: String?, val error: String?, val updated: Long?,
    )
    data class MethodRow(val owner: String, val signature: String, val value: String?, val error: String?)
    data class Result(
        val time: Long, val version: String, val build: Int,
        val checks: List<Check>, val props: List<Prop>, val methods: List<MethodRow>,
    )

    /** Kullanıcının istediği, aracın kütüphanesinde aranacak okuma metotları */
    private val WANTED = listOf(
        "getChargeActualSoc", "getSocCrnt", "getEvRangeMeter", "getEvBatteryCapacity",
        "getCarEvBatteryLevelData", "getCarEvBatteryChargeRateData", "getChargePortConnected",
        "getLatestSensorEvent", "getSupportedSensors",
    )

    /** Önce bakılacak özellikler (kendi listemiz; ad/birim). Araç listesinde olmayanlar da denenir. */
    val PRIORITY: List<Triple<Int, String, String>> = listOf(
        Triple(0x1160031b, "CHARGE_ACTUAL_SOC (üretici)", "%"),
        Triple(0x11600309, "EV_BATTERY_LEVEL", "Wh"),
        Triple(0x11600106, "INFO_EV_BATTERY_CAPACITY", "Wh"),
        Triple(0x11600308, "RANGE_REMAINING", "m"),
        Triple(0x11600333, "CHARGE_RESI_MILG (üretici)", "km?"),
        Triple(0x11600207, "PERF_VEHICLE_SPEED", "m/s"),
        Triple(0x11600204, "PERF_ODOMETER", "km"),
        Triple(0x1160030c, "EV_BATTERY_INSTANTANEOUS_CHARGE_RATE", "mW"),
        Triple(0x11400400, "GEAR_SELECTION", "enum"),
        Triple(0x11400401, "CURRENT_GEAR", "enum"),
        Triple(0x11400460, "DRIVER_GEAR_LEVEL (üretici)", "1=R 2=N 3=D 4=S 5=P"),
        Triple(0x11400409, "IGNITION_STATE", "enum"),
        Triple(0x21400622, "READY_STATE (üretici)", "?"),
        Triple(0x1120030b, "EV_CHARGE_PORT_CONNECTED", "bool"),
    )

    val PERMS = listOf(
        "android.car.permission.CAR_SPEED", "android.car.permission.CAR_ENERGY",
        "android.car.permission.CAR_POWERTRAIN", "android.car.permission.CAR_INFO",
        "android.car.permission.CAR_ENERGY_PORTS", "android.car.permission.CAR_EXTERIOR_ENVIRONMENT",
        "android.car.permission.CAR_CHARGE", "android.car.permission.CAR_DRIVING_ASSISTANCE",
    )

    @Volatile private var car: Any? = null
    @Volatile private var connected = false
    private var connectError: String? = null

    /** Hatanın gerçek nedenini (InvocationTargetException içini) yazar */
    fun why(t: Throwable): String {
        var c: Throwable = t
        while ((c is InvocationTargetException || c.cause != null) && c.cause != null && c.cause !== c) c = c.cause!!
        if (c is InvocationTargetException && c.targetException != null) c = c.targetException
        return c.javaClass.name + (c.message?.let { ": " + it.take(160) } ?: "")
    }

    private suspend fun connect(context: Context): Any? {
        car?.let { if (connected) return it }
        return withTimeoutOrNull(6_000) {
            suspendCancellableCoroutine { cont ->
                try {
                    val cls = Class.forName("android.car.Car")
                    var obj: Any? = null
                    val conn = object : ServiceConnection {
                        override fun onServiceConnected(n: ComponentName?, b: IBinder?) {
                            connected = true
                            if (cont.isActive) cont.resume(obj)
                        }
                        override fun onServiceDisconnected(n: ComponentName?) { connected = false }
                    }
                    obj = cls.getMethod("createCar", Context::class.java, ServiceConnection::class.java)
                        .invoke(null, context.applicationContext, conn)
                    car = obj
                    cls.getMethod("connect").invoke(obj)
                } catch (t: Throwable) {
                    connectError = why(t)
                    if (cont.isActive) cont.resume(null)
                }
            }
        } ?: run { if (connectError == null) connectError = "6 sn içinde CarService bağlantısı kurulmadı"; null }
    }

    suspend fun run(context: Context): Result {
        val checks = mutableListOf<Check>()
        LinkSnapshot.read(context).forEach { (name, detail) -> checks += Check(name, null, detail) }
        val props = mutableListOf<Prop>()
        val methods = mutableListOf<MethodRow>()
        val pm = context.packageManager
        val pi = pm.getPackageInfo(context.packageName, 0)
        @Suppress("DEPRECATION") val build = pi.versionCode

        val carCls = try { Class.forName("android.car.Car") } catch (t: Throwable) { checks += Check("android.car.Car sınıfı", false, why(t)); null }
        if (carCls != null) checks += Check("android.car.Car sınıfı", true, carCls.name)
        checks += Check("automotive özelliği", pm.hasSystemFeature("android.hardware.type.automotive"), "android.hardware.type.automotive")
        for (p in PERMS) {
            val granted = context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
            val prot = try {
                @Suppress("DEPRECATION") val lvl = pm.getPermissionInfo(p, 0).protectionLevel and 0xf
                when (lvl) { 0 -> "normal"; 1 -> "dangerous"; 2 -> "signature"; 3 -> "signature|privileged"; else -> "seviye $lvl" }
            } catch (t: Throwable) { "cihazda tanımlı değil" }
            checks += Check("İzin ${p.substringAfterLast('.')}", granted, if (granted) "verildi ($prot)" else "verilmedi ($prot)")
        }

        val c = if (carCls != null) connect(context) else null
        checks += Check("CarService bağlantısı", c != null && connected, if (c != null && connected) "bağlı" else connectError ?: "bağlanamadı")
        if (c == null) return Result(System.currentTimeMillis(), pi.versionName ?: "?", build, checks, props, methods)

        val getMgr = c.javaClass.getMethod("getCarManager", String::class.java)
        // Servis adları aracın Car sınıfındaki *_SERVICE sabitlerinden
        val services = c.javaClass.fields.filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java && it.name.endsWith("_SERVICE") }
            .associate { it.name to (runCatching { it.get(null) as String }.getOrNull() ?: "?") }
        checks += Check("Car servis sabitleri", services.isNotEmpty(), services.entries.joinToString { "${it.key}=${it.value}" })
        fun mgr(key: String, label: String): Any? {
            val name = services["${key.uppercase()}_SERVICE"] ?: key
            return try {
                val m = getMgr.invoke(c, name)
                checks += Check("$label (getCarManager(\"$name\"))", m != null, m?.javaClass?.name ?: "null döndü")
                m
            } catch (t: Throwable) { checks += Check("$label (getCarManager(\"$name\"))", false, why(t)); null }
        }
        val property = mgr("property", "CarPropertyManager")
        val sensor = mgr("sensor", "CarSensorManager")
        val charge = mgr("charge", "CarChargeManager")
        val info = mgr("info", "CarInfoManager")

        // İstenen metotları yöneticilerde ara; parametresiz okuma metotlarını çağır
        for ((label, m) in listOf("property" to property, "sensor" to sensor, "charge" to charge, "info" to info)) {
            if (m == null) continue
            for (meth in m.javaClass.methods) {
                if (meth.name !in WANTED || !Modifier.isPublic(meth.modifiers)) continue
                val sig = "${meth.name}(${meth.parameterTypes.joinToString { it.simpleName }}): ${meth.returnType.simpleName}"
                if (meth.parameterTypes.isEmpty()) {
                    try { methods += MethodRow(label, sig, show(meth.invoke(m)), null) }
                    catch (t: Throwable) { methods += MethodRow(label, sig, null, why(t)) }
                } else if (meth.name == "getChargePortConnected" && meth.parameterTypes.size == 1 && meth.parameterTypes[0] == Int::class.javaPrimitiveType) {
                    try { methods += MethodRow(label, sig.replace("(int)", "(0)"), show(meth.invoke(m, 0)), null) }
                    catch (t: Throwable) { methods += MethodRow(label, sig, null, why(t)) }
                } else methods += MethodRow(label, sig, null, "parametre ister, burada çağrılmadı")
            }
        }
        for (w in WANTED) if (methods.none { it.signature.startsWith("$w(") })
            methods += MethodRow("-", w, null, "bu araçtaki yöneticilerde bulunamadı")

        // Sensör yöneticisi: desteklenen sensörler ve son olayları
        if (sensor != null) {
            val ids = try { sensor.javaClass.getMethod("getSupportedSensors").invoke(sensor) as? IntArray } catch (t: Throwable) {
                checks += Check("Sensör listesi", false, why(t)); null
            }
            ids?.let { checks += Check("Sensör listesi", true, it.joinToString()) }
            ids?.take(40)?.forEach { sid ->
                try {
                    val ev = sensor.javaClass.getMethod("getLatestSensorEvent", Int::class.java).invoke(sensor, sid)
                    val floats = ev?.let { e -> runCatching { e.javaClass.getField("floatValues").get(e) as? FloatArray }.getOrNull() }
                    val ints = ev?.let { e -> runCatching { e.javaClass.getField("intValues").get(e) as? IntArray }.getOrNull() }
                    val ts = ev?.let { e -> runCatching { e.javaClass.getField("timestamp").getLong(e) }.getOrNull() }
                    props += Prop(sid, 0, "sensör $sid", "CarSensorEvent", "?",
                        if (ev == null) null else "f=${floats?.joinToString()} i=${ints?.joinToString()}",
                        if (ev == null) "olay yok (henüz değer gelmedi)" else null, ts)
                } catch (t: Throwable) { props += Prop(sid, 0, "sensör $sid", "CarSensorEvent", "?", null, why(t), null) }
            }
        }

        // Özellik yöneticisi: önce öncelikli liste, sonra aracın bildirdiği tüm özellikler
        if (property != null) {
            val list = try {
                @Suppress("UNCHECKED_CAST")
                property.javaClass.getMethod("getPropertyList").invoke(property) as List<Any>
            } catch (t: Throwable) { checks += Check("Özellik listesi", false, why(t)); emptyList() }
            checks += Check("Özellik listesi", list.isNotEmpty(), "${list.size} özellik bildirildi")
            val listed = HashMap<Int, Pair<Class<*>?, IntArray>>()
            for (cfg in list) {
                val id = (call(cfg, "getPropertyId") as? Int) ?: continue
                listed[id] = (call(cfg, "getPropertyType") as? Class<*>) to ((call(cfg, "getAreaIds") as? IntArray)?.takeIf { it.isNotEmpty() } ?: intArrayOf(0))
            }
            // 0x1161044B (yan park sensörü, FLOAT_VEC): araç HAL'i bu türü reddediyor; okunup servis yorulmasın
            val skip = setOf(0x1161044b)
            val order = PRIORITY.map { it.first } + listed.keys.filter { k -> PRIORITY.none { it.first == k } && k !in skip }.sorted()
            for (id in order.take(220)) {
                val (type, areas) = listed[id] ?: (null to intArrayOf(0))
                val known = PRIORITY.firstOrNull { it.first == id }
                for (area in areas.take(3)) {
                    val name = known?.second ?: VehicleNames.name(id)
                    val unit = known?.third ?: ""
                    if (!listed.containsKey(id)) {
                        props += Prop(id, area, name, "-", unit, null, "araç bu özelliği listelemiyor", null); continue
                    }
                    try {
                        val v = property.javaClass.getMethod("getProperty", Class::class.java, Int::class.java, Int::class.java)
                            .invoke(property, type ?: Any::class.java, id, area)
                        val st = v?.let { call(it, "getStatus") as? Int }
                        props += Prop(id, area, name, type?.simpleName ?: "?", unit,
                            v?.let { show(call(it, "getValue")) + (st?.let { s -> " (status $s${if (s == 0) " AVAILABLE" else if (s == 1) " UNAVAILABLE" else " ERROR"})" } ?: "") },
                            if (v == null) "boş döndü" else null,
                            v?.let { call(it, "getTimestamp") as? Long })
                    } catch (t: Throwable) {
                        props += Prop(id, area, name, type?.simpleName ?: "?", unit, null, why(t), null)
                    }
                }
            }
        }
        val res = Result(System.currentTimeMillis(), pi.versionName ?: "?", build, checks, props, methods)
        // Bugjaeger/adb ile: logcat -s SKYA_DIAG
        text(res).lines().forEach { if (it.isNotBlank()) android.util.Log.i("SKYA_DIAG", it) }
        return res
    }

    private fun call(o: Any, m: String): Any? = try { o.javaClass.getMethod(m).invoke(o) } catch (t: Throwable) { null }

    private fun show(v: Any?): String = when (v) {
        null -> "null"
        is IntArray -> v.joinToString(prefix = "[", postfix = "]")
        is FloatArray -> v.joinToString(prefix = "[", postfix = "]")
        is LongArray -> v.joinToString(prefix = "[", postfix = "]")
        is Array<*> -> v.joinToString(prefix = "[", postfix = "]")
        is ByteArray -> "${v.size} bayt"
        else -> v.toString()
    }

    private fun ts(ms: Long) = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(ms))

    fun text(r: Result): String = buildString {
        appendLine("SkyView canlı teşhis ${ts(r.time)}")
        appendLine("Sürüm ${r.version} (build ${r.build})")
        appendLine()
        appendLine("== Bağlantı ve izinler ==")
        r.checks.forEach { appendLine("${when (it.ok) { true -> "[EVET]"; false -> "[HAYIR]"; null -> "[?]" }} ${it.name}: ${it.detail}") }
        appendLine()
        appendLine("== Metotlar ==")
        r.methods.forEach { appendLine("${it.owner}.${it.signature} = ${it.value ?: "—"}${it.error?.let { e -> "  HATA: $e" } ?: ""}") }
        appendLine()
        appendLine("== Özellikler (${r.props.size}) ==")
        r.props.forEach {
            appendLine("0x%08X alan %d %s (%s%s) = %s%s%s".format(it.id, it.area, it.name, it.type,
                if (it.unit.isNotEmpty()) ", ${it.unit}" else "", it.raw ?: "—",
                it.updated?.let { u -> "  zaman=$u" } ?: "", it.error?.let { e -> "  HATA: $e" } ?: ""))
        }
    }

    fun json(r: Result): String = JSONObject().apply {
        put("time", ts(r.time)); put("version", r.version); put("build", r.build)
        put("checks", JSONArray().apply { r.checks.forEach { put(JSONObject().put("name", it.name).put("ok", it.ok ?: JSONObject.NULL).put("detail", it.detail)) } })
        put("methods", JSONArray().apply { r.methods.forEach { put(JSONObject().put("owner", it.owner).put("signature", it.signature).put("value", it.value ?: JSONObject.NULL).put("error", it.error ?: JSONObject.NULL)) } })
        put("properties", JSONArray().apply {
            r.props.forEach {
                put(JSONObject().put("id", "0x%08X".format(it.id)).put("area", it.area).put("name", it.name).put("type", it.type)
                    .put("unit", it.unit).put("raw", it.raw ?: JSONObject.NULL).put("error", it.error ?: JSONObject.NULL)
                    .put("timestamp", it.updated ?: JSONObject.NULL))
            }
        })
    }.toString(2)

    /** TXT ve JSON dosyalarını yazar; yollarını döner */
    fun save(context: Context, r: Result): List<String> {
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        val t = java.io.File(dir, "teshis.txt").apply { writeText(text(r)) }
        val j = java.io.File(dir, "teshis.json").apply { writeText(json(r)) }
        return listOf(t.absolutePath, j.absolutePath)
    }
}

/** Özellik numarasından okunabilir ad (yalnızca bildiklerimiz) */
object VehicleNames {
    fun name(id: Int): String = when (id) {
        0x11600207 -> "PERF_VEHICLE_SPEED"
        0x11600204 -> "PERF_ODOMETER"
        0x11600309 -> "EV_BATTERY_LEVEL"
        0x1160030c -> "EV_BATTERY_INSTANTANEOUS_CHARGE_RATE"
        0x11400400 -> "GEAR_SELECTION"
        0x11400401 -> "CURRENT_GEAR"
        0x11400460 -> "DRIVER_GEAR_LEVEL"
        0x11400409 -> "IGNITION_STATE"
        0x11600106 -> "INFO_EV_BATTERY_CAPACITY"
        0x11600308 -> "RANGE_REMAINING"
        0x1120030b -> "EV_CHARGE_PORT_CONNECTED"
        0x11600703 -> "ENV_OUTSIDE_TEMPERATURE"
        else -> if (id and 0xf0000000.toInt() == 0x20000000) "üretici özel" else "?"
    }
}
