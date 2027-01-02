package com.arabaos.launcher.car

import com.arabaos.launcher.telemetry.DataStatus
import com.arabaos.launcher.telemetry.ReadOnlyVehicleBackend
import com.arabaos.launcher.telemetry.VehiclePropertyIds
import com.arabaos.launcher.telemetry.VehicleSourceValidator
import android.content.Context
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
 * Araç verisi (şarj, menzil, vites, şarj kablosu, dış sıcaklık, km).
 * Android'in herkese açık android.car API'sini (CarPropertyManager) yansıma (reflection) ile okur;
 * araçta bu API yoksa ya da özellik desteklenmiyorsa ilgili değer null kalır ve ekranda "—" görünür.
 * Sahte değer üretilmez. Özellik numaraları AOSP'nin VehiclePropertyIds sabitleridir.
 */
object VehicleRepo {
    /** Araç markası (INFO_MAKE). "Toy Vehicle" gelirse bütün değerler TEST sayılır, gerçek veri yerine kullanılmaz. */
    @Volatile private var directMake: String? = null
    @Volatile private var verifiedMake: String? = null

    /** Kullanıcı değerleri aracın göstergesiyle karşılaştırıp onayladıysa CANLI; onay markaya bağlıdır */
    fun verified(make: String?) = !make.isNullOrBlank() && make == verifiedMake
    fun setVerified(make: String?) {
        verifiedMake = make
        com.arabaos.launcher.data.Prefs.putString("veri_dogru_marka", make)
        _state.value = _state.value.copy(checked = make != null)
    }
    fun sourceStatus(make: String?): DataStatus = VehicleSourceValidator.validate(make, verified(make))

    /** Ekranda ve telefonda kullanılacak veri durumu */
    fun dataStatus(v: Vehicle): DataStatus = when (v.status) {
        "ok" -> sourceStatus(v.make).let { if (it != DataStatus.SIMULATED && stale(v)) DataStatus.STALE else it }
        "bekliyor", "adb-onay" -> DataStatus.WAITING
        "izin-yok" -> DataStatus.PERMISSION_DENIED
        "api-yok" -> DataStatus.UNSUPPORTED
        else -> DataStatus.UNAVAILABLE
    }
    fun simulated(v: Vehicle) = sourceStatus(v.make) == DataStatus.SIMULATED

    /**
     * Tek bir değerin durumu. Araç kendini "Toy Vehicle" diye tanıtsa da üreticinin kendi özelliklerinden (vites 0x11400460,
     * batarya 0x1160031B, menzil 0x11600333, km sayacı) gelen değer test verisi değildir: Android'in örnek aracında bunlar yoktur.
     */
    fun statusOf(v: Vehicle, field: String, st: DataStatus = dataStatus(v)): DataStatus =
        if (st != DataStatus.SIMULATED) st else MakerField.status(field in v.real, stale(v))

    /** İzin sonucu geldi: reddedilmiş sayılan kaynaklar yeniden denenir */
    fun permissionsChanged() { portDenied = false; subscribed = false }

    /** ADB çıktısından okunan son ham değerler: özellik no → (değer, okunduğu an). Yalnızca teşhis ekranı kullanır. */
    val adbRaw = java.util.concurrent.ConcurrentHashMap<Int, Pair<Any, Long>>()

    /** Salt okunur arka uç: yalnızca CarPropertyManager.getProperty çağrılır, setProperty yoktur. */
    val backend = object : ReadOnlyVehicleBackend {
        override fun read(propertyId: Int, areaId: Int): Any? {
            if (noCar) throw UnsupportedOperationException("bu cihazda android.car yok")
            val m = (if (ready) synchronized(managers) { managers["property"] } else null) ?: throw IllegalStateException("araç servisi bağlı değil")
            val type: Class<*> = when (propertyId and 0x00ff0000) {
                0x00100000 -> String::class.java
                0x00200000 -> java.lang.Boolean::class.java
                0x00400000 -> java.lang.Integer::class.java
                else -> java.lang.Float::class.java
            }
            val int = Int::class.javaPrimitiveType
            val r = try {
                m.javaClass.getMethod("getProperty", Class::class.java, int, int).invoke(m, type, propertyId, areaId)
            } catch (e: java.lang.reflect.InvocationTargetException) { throw e.targetException }
            if (r == null) {
                if (propertyId !in propertyList(m)) throw UnsupportedOperationException("aracın özellik listesinde yok (desteklenmiyor ya da izin verilmemiş)")
                return null
            }
            val st = r.javaClass.getMethod("getStatus").invoke(r) as? Int
            if (st != null && st != 0) throw IllegalStateException("araç durum kodu $st")
            return r.javaClass.getMethod("getValue").invoke(r)
        }
    }
    /** Only declared properties can be selected by the manual BMS reader. */
    internal fun declaredPropertyIds(): Set<Int> {
        val m = if (ready) synchronized(managers) { managers["property"] } else null
        return m?.let(::propertyList).orEmpty()
    }

    private fun propertyList(m: Any): Set<Int> = runCatching {
        (m.javaClass.getMethod("getPropertyList").invoke(m) as List<*>).mapNotNull { c -> c?.javaClass?.getMethod("getPropertyId")?.invoke(c) as? Int }.toSet()
    }.getOrDefault(emptySet())

    data class Vehicle(
        val socPct: Int? = null,
        val rangeKm: Int? = null,
        /** Menzil aracın verdiği değer değil, şarj yüzdesinden hesaplandı */
        val rangeEstimated: Boolean = false,
        val rangeDetail: String = "Kaynak yok",
        val gear: String? = null,
        val chargePortConnected: Boolean? = null,
        val chargeKw: Float? = null,
        /** Üreticinin batarya gerilimi ve ham akımı (bkz. [Pack]); yalnızca ADB'den gelir */
        val packV: Float? = null,
        val packRawA: Float? = null,
        /** Üreticinin şarj durumu ve soket kodları (anlamları araçta doğrulanacak) */
        val chargeState: Int? = null,
        val socket: Int? = null,
        val outsideC: Float? = null,
        val odometerKm: Int? = null,
        val parkingBrake: Boolean? = null,
        /** Aracın kendi hız verisi (0x11600207, m/s → km/sa) */
        val speedKmh: Int? = null,
        /** Hangi özelliklerin okunabildiği (teşhis için) */
        val available: Set<String> = emptySet(),
        val apiPresent: Boolean = false,
        /** Kullanıcıya gösterilecek durum: "bekliyor", "ok", "api-yok", "izin-yok", "veri-yok" */
        val status: String = "api-yok",
        /** Verinin geldiği yer: "kutuphane" (android.car) ya da "adb" (yedek) */
        val source: String = "kutuphane",
        /** Okunduğu an (açılıştan beri ms; saat değişse de şaşmaz). Eski veri canlı gösterilmez. */
        val readAt: Long = android.os.SystemClock.elapsedRealtime(),
        /** Kullanıcının telemetri için atadığı özelliklerin ham değerleri (özellik no → değer) */
        val extra: Map<Int, Float> = emptyMap(),
        /** Araç markası; okunamadıysa null */
        val make: String? = null,
        /** Üreticinin kendi özelliğinden okunan alanlar: "gear", "soc", "range", "km" */
        val real: Set<String> = emptySet(),
        /** Doğrulama değişince ekran yenilensin diye */
        val checked: Boolean = false,
    )

    const val ACTUAL_SOC = 0x1160031b         // üretici adı CHARGE_ACTUCAL_SOC, yüzde
    const val RESIDUAL_KM = 0x11600333        // üretici adı CHARGE_RESI_MILG
    private const val FULL_RANGE_KM = 550             // aracın persist.vehicle.prop.driving.mileage değeri
    private const val BATTERY_LEVEL = 0x11600309      // EV_BATTERY_LEVEL (aracın kendi servisi de bunu kullanıyor)
    private const val BATTERY_CAPACITY = 0x11600106   // INFO_EV_BATTERY_CAPACITY
    private const val RANGE_REMAINING = 0x11600308    // RANGE_REMAINING, metre
    private const val GEAR_SELECTION = 0x11400400
    private const val CURRENT_GEAR = 0x11400401       // CURRENT_GEAR: aracın gerçekte bulunduğu vites
    private const val GEAR_LEVEL = GearMap.LEVEL       // DRIVER_GEAR_LEVEL: ET5'te vites değişince değişen veri
    private const val CHARGE_PORT_CONNECTED = 287310603
    private const val CHARGE_RATE = 0x1160030c        // mW
    private const val PACK_VOLT = 0x1160031c
    private const val PACK_AMP = 0x1160031d
    private const val PACK_STATE = 0x11400330
    private const val PACK_SOCKET = 0x11400317
    private const val OUTSIDE_TEMP = 291505923
    private const val ODOMETER = 0x11600204           // km
    private const val PARKING_BRAKE = 287310850
    private const val SPEED = 0x11600207              // PERF_VEHICLE_SPEED, m/s

    private val _state = MutableStateFlow(Vehicle(status = "bekliyor"))
    val state: StateFlow<Vehicle> = _state
    private var job: Job? = null
    private var carObj: Any? = null

    fun start(context: Context) {
        if (job?.isActive == true) return
        val app = context.applicationContext
        ChargeLog.init(app)
        loadRangeProp(app)
        verifiedMake = com.arabaos.launcher.data.Prefs.getString("veri_dogru_marka")
        Telemetry.load()
        CellHistory.init(app)
        Maintenance.load(); ParkLoss.load()
        val power = app.getSystemService(android.os.PowerManager::class.java)
        job = CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            var nextAdb = 0L; var fails = 0; var worked = false
            val adbRef = java.util.concurrent.atomic.AtomicReference<Vehicle?>(null)
            var adbJob: Job? = null
            while (isActive) {
                val direct = runCatching { read(app) }.getOrDefault(Vehicle())
                if (direct.status == "ok" && direct.socPct != null && direct.rangeKm != null && direct.gear != null) {
                    adbRef.set(null); nextAdb = 0L
                    publish(estimate(direct))
                } else {
                    // Eksik alan var: ADB ile oku. Ayrı işte çalışır; ADB onay beklerken (20 sn) hız ve batarya donmaz.
                    // Tek bağlantı açık kalır, değerler oradan akar: her okumada yeniden bağlanmak aracı yavaşlatıyor, geciken tek yanıt da vitesi dakikalarca kesiyordu.
                    // Araç kütüphanesi çalışıyorsa kapalı ya da onaysız ADB seyrek denenir (sürüşte onay penceresi tekrarlanmasın).
                    val now = android.os.SystemClock.elapsedRealtime() // saat atlasa da şaşmaz
                    if (adbJob?.isActive != true && now >= nextAdb) {
                        val awake = power.isInteractive || PhoneLink.enabled || com.arabaos.launcher.drive.Navigator.nav.value != null
                        val extra = extraIds()
                        adbJob = launch {
                            var blocks = 0
                            val split = AdbFeed.Splitter { text ->
                                runCatching { parseAdb(text) }.getOrNull()?.let {
                                    // Yoğunlukta boş dönen tek okuma, taze değeri silmez
                                    if (it.status == "ok" || adbRef.get()?.takeIf { a -> a.status == "ok" && ageSec(a) <= 10 } == null) adbRef.set(it)
                                    adbStatus = "bağlı"; blocks++
                                }
                            }
                            val end = runCatching {
                                Adb.stream(app, AdbFeed.command(ADB_CMD + extra, if (direct.gear == null) "3" else "6", if (awake) 120 else 1), 15_000) { split.add(it); isActive && extra == extraIds() && (!awake || power.isInteractive || PhoneLink.enabled) }
                            }.getOrNull()
                            if (blocks > 0) { fails = 0; worked = true } else fails++
                            adbStatus = AdbFeed.status(end, blocks)
                            // Son iyi değer kendi süresi (10 sn) dolana kadar korunur; tek bir gecikme onu silmez
                            if (adbRef.get()?.takeIf { it.status == "ok" && ageSec(it) <= 10 } == null) when (end) {
                                Adb.R.Unreachable -> adbRef.set(direct.copy(status = "adb-yok"))
                                Adb.R.Approval -> adbRef.set(direct.copy(status = "adb-onay"))
                                else -> Unit
                            }
                            android.util.Log.i(TAG, "adb akışı bitti: $end, $blocks okuma, deneme $fails")
                            nextAdb = android.os.SystemClock.elapsedRealtime() + AdbFeed.retryMs(end, blocks, fails, worked, direct.status == "ok")
                        }
                    }
                    // Doğrudan okunabilen alanlar korunur, eksikler ADB den tamamlanır
                    val a = adbRef.get()?.takeIf { ageSec(it) <= 10 }
                    val rangeSource = if (a?.status == "ok" && (direct.rangeKm == null || (a.rangeDetail.contains("seçilen") && !direct.rangeDetail.contains("seçilen")))) a else direct
                    publish(estimate(
                        if (a == null || a.status != "ok") (if (direct.status == "ok") direct else a ?: direct)
                        else a.copy(
                            socPct = if ("soc" in a.real && "soc" !in direct.real) a.socPct else direct.socPct ?: a.socPct,
                            // Hangi kaynağın değeri seçildiyse onun işareti geçerli
                            real = listOfNotNull(
                                "soc".takeIf { "soc" in a.real || "soc" in direct.real },
                                "range".takeIf { "range" in rangeSource.real },
                                "km".takeIf { "km" in (if (direct.odometerKm != null) direct else a).real },
                            ).toSet(),
                            packV = a.packV, packRawA = a.packRawA, chargeState = a.chargeState, socket = a.socket,
                            chargeKw = direct.chargeKw ?: a.chargeKw, extra = a.extra + direct.extra,
                            // Kaynaklardan biri test aracıysa birleşik veri de test sayılır
                            make = listOfNotNull(a.make, direct.make).let { l -> l.firstOrNull { VehicleSourceValidator.validate(it, false) == DataStatus.SIMULATED } ?: direct.make ?: a.make },
                            available = a.available + direct.available, rangeDetail = rangeSource.rangeDetail,
                            gear = GearMap.decide(direct.speedKmh ?: a.speedKmh), odometerKm = direct.odometerKm ?: a.odometerKm,
                            rangeKm = rangeSource.rangeKm, speedKmh = direct.speedKmh ?: a.speedKmh,
                            chargePortConnected = direct.chargePortConnected ?: a.chargePortConnected,
                            outsideC = direct.outsideC ?: a.outsideC, parkingBrake = direct.parkingBrake ?: a.parkingBrake,
                        )
                    ))
                }
                // Test verisi (Toy Vehicle) şarj ve enerji geçmişine yazılmaz
                if (!simulated(_state.value)) {
                    runCatching { ChargeLog.onVehicle(_state.value) }
                    runCatching { ChargeCurve.onVehicle(_state.value) }
                    runCatching { EnergyLog.onVehicle(_state.value) }
                    runCatching { CellHistory.onVehicle(_state.value) }
                    runCatching { ParkLoss.onVehicle(_state.value) }
                }
                // Ekran kapalıyken (telefon paylaşımı ve yönlendirme yoksa) araç seyrek okunur
                val idle = !power.isInteractive && !PhoneLink.enabled && com.arabaos.launcher.drive.Navigator.nav.value == null
                delay(if (idle) 15_000 else 1_000)
            }
        }
    }

    private fun publish(v: Vehicle) { if (changed(_state.value, v)) _state.value = v }

    /** Araç verisi yokken yalnızca okuma anı değişir; bunun için ekran saniyede bir yeniden çizilmez */
    internal fun changed(old: Vehicle, new: Vehicle) = new.status == "ok" || new.copy(readAt = old.readAt) != old

    private fun estimate(v: Vehicle): Vehicle {
        val soc = v.socPct
        val real = v.real - "gear" + (if (v.gear != null && GearMap.source == "lvl") setOf("gear") else emptySet())
        return if (v.rangeKm != null || soc == null) v.copy(real = real)
        else v.copy(rangeKm = soc * FULL_RANGE_KM / 100, rangeEstimated = true, rangeDetail = "Tahmin · nominal 550 km",
            real = real - "range")
    }

    // --- Aracın kendi android.car kütüphanesi (Android 9 imzaları kullanıcının araç raporundan doğrulandı) ---
    @Volatile private var ready = false
    @Volatile private var noCar = false
    /** Abonelikten gelen son değerler: id → (değer, zaman ms) */
    /** Şarj kablosu durumu CAR_CHARGE izni ister; araç vermiyorsa bir daha sorulmaz */
    @Volatile private var portDenied = false
    private val live = java.util.concurrent.ConcurrentHashMap<Int, Pair<Any, Long>>()
    @Volatile private var subscribed = false

    /** CarPropertyManager'a salt okunur abonelik (registerCallback). Hiçbir değer yazılmaz. */
    private fun subscribe(property: Any?) {
        if (subscribed || property == null) return
        subscribed = true
        val cbCls = try { Class.forName("android.car.hardware.property.CarPropertyManager\$CarPropertyEventCallback") } catch (t: Throwable) {
            android.util.Log.w(TAG, "CarPropertyEventCallback yok: ${LiveDiag.why(t)}"); return
        }
        val cb = java.lang.reflect.Proxy.newProxyInstance(cbCls.classLoader, arrayOf(cbCls)) { proxy, m, args ->
            when (m.name) {
                "onChangeEvent" -> {
                    runCatching {
                        val v = args!![0]
                        val id = v.javaClass.getMethod("getPropertyId").invoke(v) as Int
                        val st = runCatching { v.javaClass.getMethod("getStatus").invoke(v) as Int }.getOrDefault(0)
                        val value = v.javaClass.getMethod("getValue").invoke(v)
                        if (st == 0 && value != null) live[id] = value to android.os.SystemClock.elapsedRealtime() else live.remove(id)
                        if (st == 0 && id in GearMap.IDS) GearMap.record(id, value as? Int, "abonelik")
                    }.onFailure { android.util.Log.w(TAG, "onChangeEvent: ${LiveDiag.why(it)}") }
                    null
                }
                "onErrorEvent" -> { android.util.Log.w(TAG, "abonelik hata olayı: ${args?.joinToString()}"); null }
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args?.get(0)
                "toString" -> "SkyAycaPropertyCallback"
                else -> null
            }
        }
        val reg = runCatching { property.javaClass.getMethod("registerCallback", cbCls, Int::class.javaPrimitiveType, Float::class.javaPrimitiveType) }
            .getOrElse { android.util.Log.w(TAG, "registerCallback yok: ${LiveDiag.why(it)}"); return }
        for (id in intArrayOf(ACTUAL_SOC, ODOMETER, SPEED, GEAR_LEVEL, CURRENT_GEAR, GEAR_SELECTION, CHARGE_RATE)) {
            try { android.util.Log.i(TAG, "abonelik 0x%08X = %s".format(id, reg.invoke(property, cb, id, 1f))) }
            catch (t: Throwable) { android.util.Log.w(TAG, "abonelik 0x%08X reddedildi: %s".format(id, LiveDiag.why(t))) }
        }
    }
    private val managers = HashMap<String, Any?>()
    private const val TAG = "SKYA_DIAG"

    /** Car sınıfındaki *_SERVICE sabitlerinden, adında [key] geçen servis adı (yoksa [fallback]) */
    private fun serviceName(carCls: Class<*>, key: String, fallback: String): String = runCatching {
        carCls.fields.filter { java.lang.reflect.Modifier.isStatic(it.modifiers) && it.type == String::class.java && it.name.endsWith("_SERVICE") }
            .firstOrNull { it.name.removeSuffix("_SERVICE").equals(key, ignoreCase = true) }
            ?.get(null) as? String
    }.getOrNull() ?: fallback

    /** Bağlantıyı başlatır; onServiceConnected gelmeden yönetici istenmez. Hazırsa Car nesnesini döner. */
    private fun car(context: Context): Any? {
        if (ready) return carObj
        if (carObj != null || noCar) return null // bağlantı bekleniyor ya da bu cihazda kütüphane yok
        val carCls = try { Class.forName("android.car.Car") } catch (t: Throwable) {
            noCar = true; android.util.Log.w(TAG, "android.car.Car yok: ${LiveDiag.why(t)}"); return null
        }
        try {
            val conn = object : android.content.ServiceConnection {
                override fun onServiceConnected(n: android.content.ComponentName?, b: android.os.IBinder?) {
                    ready = true; android.util.Log.i(TAG, "CarService bağlandı")
                }
                override fun onServiceDisconnected(n: android.content.ComponentName?) {
                    ready = false; subscribed = false; directMake = null; live.clear(); GearMap.clearReadings(); synchronized(managers) { managers.clear() }; android.util.Log.w(TAG, "CarService bağlantısı koptu")
                }
            }
            val c = carCls.getMethod("createCar", Context::class.java, android.content.ServiceConnection::class.java)
                .invoke(null, context, conn)
            carObj = c
            carCls.getMethod("connect").invoke(c)
            android.util.Log.i(TAG, "createCar + connect çağrıldı, bağlantı bekleniyor")
        } catch (t: Throwable) {
            android.util.Log.w(TAG, "createCar/connect hatası: ${LiveDiag.why(t)}")
            carObj = null
        }
        return null
    }

    private fun mgr(context: Context, key: String, fallback: String): Any? {
        val c = car(context) ?: return null
        synchronized(managers) {
            if (managers.containsKey(key)) return managers[key]
            val name = serviceName(c.javaClass, key, fallback)
            val m = try { c.javaClass.getMethod("getCarManager", String::class.java).invoke(c, name) } catch (t: Throwable) {
                android.util.Log.w(TAG, "getCarManager($name): ${LiveDiag.why(t)}"); null
            }
            android.util.Log.i(TAG, "getCarManager($name) = ${m?.javaClass?.name}")
            managers[key] = m
            return m
        }
    }

    private fun read(context: Context): Vehicle {
        if (car(context) == null) return Vehicle(status = if (carObj != null) "veri-yok" else "api-yok")
        val property = mgr(context, "property", "property")
        val charge = mgr(context, "charge", "charge")
        val info = mgr(context, "info", "info")
        val got = mutableSetOf<String>()
        var denied = false

        fun call(o: Any?, name: String, vararg args: Any): Any? {
            if (o == null) return null
            return try {
                val types = args.map { if (it is Int) Int::class.javaPrimitiveType!! else it.javaClass }.toTypedArray()
                o.javaClass.getMethod(name, *types).invoke(o, *args)
            } catch (t: Throwable) {
                val w = LiveDiag.why(t); if (w.contains("SecurityException")) denied = true
                android.util.Log.d(TAG, "${o.javaClass.simpleName}.$name hata: $w"); null
            }
        }
        subscribe(property)
        /** Önce abonelikten gelen son değer; yoksa CarPropertyManager.getProperty(Class, id, 0) ya da getProperty(id, 0) */
        fun propFresh(id: Int, type: Class<*>): Any? {
            val v = call(property, "getProperty", type, id, 0) ?: call(property, "getProperty", id, 0) ?: return null
            val status = runCatching { v.javaClass.getMethod("getStatus").invoke(v) as? Int }.getOrNull()
            if (status != null && status != 0) { android.util.Log.d(TAG, "0x%08X status=%d".format(id, status)); return null }
            return runCatching { v.javaClass.getMethod("getValue").invoke(v) }.getOrNull()
        }
        fun prop(id: Int, type: Class<*>): Any? = live[id]?.takeIf { android.os.SystemClock.elapsedRealtime() - it.second in 0L..2000L }?.first ?: propFresh(id, type)
        val F = java.lang.Float::class.java; val I = java.lang.Integer::class.java

        // Şarj: 1) 0x1160031B (ham değer doğrudan yüzde; araç göstergesiyle doğrulandı) 2) CarChargeManager.getChargeActualSoc()
        //       3) enerji/kapasite (yalnızca %1-99 mantıklıysa)
        val socRaw = (prop(ACTUAL_SOC, F) as? Float)?.also { got += "şarj % (0x1160031B)" }
            ?: (call(charge, "getChargeActualSoc") as? Float)?.also { got += "şarj % (charge)" }
        android.util.Log.d(TAG, "SOC ham=$socRaw")
        val soc = socRaw
            ?.takeIf { it in 0.5f..100f }?.let { Math.round(it) }
            ?: run {
                val level = prop(BATTERY_LEVEL, F) as? Float
                val cap = (call(info, "getEvBatteryCapacity") as? Float) ?: (prop(BATTERY_CAPACITY, F) as? Float)
                if (level != null && cap != null && cap > 0f) Math.round(level / cap * 100f).takeIf { it in 1..99 }?.also { got += "şarj % (enerji/kapasite)" } else null
            }
        val rangeRaw = call(info, "getEvRangeMeter") as? Float
        lastRangeRaw = rangeRaw
        val reading = readRange("Araç", rangeRaw) { id -> (prop(id, F) as? Float) ?: (prop(id, I) as? Int)?.toFloat() }
        val range = reading?.first?.also { got += "menzil" }
        val speed = (prop(SPEED, F) as? Float)?.let { Math.round(Math.abs(it) * 3.6f) }?.takeIf { it in 0..250 }?.also { got += "hız" }
        // Vites: her kaynak ayrı ayrı, her turda yeniden okunur (abonelik yalnızca değişince gelir; takılı kalmasın)
        for (gid in GearMap.IDS) {
            val fresh = propFresh(gid, I) as? Int
            if (fresh != null) GearMap.record(gid, fresh, "okuma")
            else live[gid]?.let { (v, t) -> GearMap.record(gid, v as? Int, "abonelik", android.os.SystemClock.elapsedRealtime() - t) }
        }
        val gear = GearMap.decide(speed)?.also { got += "vites" }
        val port = (if (portDenied) null else { val before = denied; denied = false; call(charge, "getChargePortConnected", 0).also { if (denied) portDenied = true; denied = denied || before } } as? Int)?.let { it == 1 }?.also { got += "kablo" }
        if (directMake == null) directMake = ((call(info, "getManufacturer") as? String) ?: (propFresh(VehiclePropertyIds.MAKE, String::class.java) as? String))?.takeIf { it.isNotBlank() }
        val extra = Telemetry.ids().mapNotNull { id -> ((prop(id, F) as? Float) ?: (prop(id, I) as? Int)?.toFloat())?.let { id to it } }.toMap()
        val v = Vehicle(
            socPct = soc, rangeKm = range, rangeDetail = reading?.second ?: "Kaynak yok", gear = gear, chargePortConnected = port, extra = extra, make = directMake,
            real = realOf(socRaw?.takeIf { it in 0.5f..100f } != null, reading?.second, (prop(ODOMETER, F) as? Float ?: 0f) > 0f),
            chargeKw = (prop(CHARGE_RATE, F) as? Float)?.let { it / 1_000_000f },
            outsideC = prop(OUTSIDE_TEMP, F) as? Float,
            odometerKm = (prop(ODOMETER, F) as? Float)?.toInt()?.takeIf { it > 0 }?.also { got += "km" },
            speedKmh = speed,
            available = got, apiPresent = true,
            status = when { got.isNotEmpty() -> "ok"; denied -> "izin-yok"; else -> "veri-yok" },
        )
        android.util.Log.d(TAG, "okuma: soc=${v.socPct} menzil=${v.rangeKm} km=${v.odometerKm} hız=${v.speedKmh} vites=${v.gear} kaynak=$got")
        return v
    }

    private fun realOf(soc: Boolean, rangeDetail: String?, km: Boolean) = listOfNotNull(
        "soc".takeIf { soc }, "range".takeIf { rangeDetail != null && ("0x11600333" in rangeDetail || "seçilen" in rangeDetail) }, "km".takeIf { km },
    ).toSet()

    private const val ADB_CMD =
        "dumpsys car_service 2>/dev/null | grep -i -e 0x11600309 -e 0x11600106 -e 0x11600308 -e 0x11400400 " +
        "-e 0x1120030b -e 0x1160030c -e 0x11600204 -e 0x11600207 -e 0x1160031b -e 0x11600333 -e 0x11400401 " +
        "-e 0x11400460 -e 0x11100101 -e 0x11200402 -e 0x11200407 " +
        "-e 0x1160031c -e 0x1160031d -e 0x11400330 -e 0x11400317"
    private val ID = CarDump.ID
    private val FLOAT = CarDump.FLOAT
    private val INT = CarDump.INT
    private val MVAL = CarDump.MVAL
    private fun extraIds() = (rangeProp?.let { " -e 0x%08x".format(it.id) } ?: "") + Telemetry.ids().joinToString("") { " -e 0x%08x".format(it) }

    /** ADB üzerinden gelen `dumpsys car_service` satırlarını ayrıştırır. Yalnızca okur. */
    private fun parseAdb(text: String): Vehicle {
        val at = android.os.SystemClock.elapsedRealtime()
        val dump = CarDump.parse(text)
        val f = dump.floats; val n = dump.ints; val make = dump.make
        make?.let { adbRaw[VehiclePropertyIds.MAKE] = it to at }
        // Özellik numarasının tür alanı: 0x60.... ondalık, 0x20/0x40.... tam sayı
        for (id in f.keys + n.keys) ((if (id and 0x00ff0000 == 0x00600000) f[id] else n[id] ?: f[id]) as Any?)?.let { adbRaw[id] = it to at }
        val got = mutableSetOf<String>()
        val level = f[BATTERY_LEVEL]?.also { got += "şarj" }
        val cap = f[BATTERY_CAPACITY]
        val socPct = f[ACTUAL_SOC]?.let { Math.round(it) }?.takeIf { it in 1..100 }

            ?: (if (level != null && cap != null && cap > 0f) (level / cap * 100f).toInt() else null)?.takeIf { it in 1..99 }
        if (socPct != null) got += "şarj %"
        for (id in GearMap.IDS) {
            val raw = n[id] ?: f[id]?.takeIf { it % 1f == 0f }?.toInt()
            if (raw != null) { GearMap.record(id, raw, "adb"); got += "ham vites" }
        }
        val gear = GearMap.decide(f[SPEED]?.let { Math.round(Math.abs(it) * 3.6f) })
        if (gear != null) got += "vites"
        val reading = readRange("ADB", null) { id -> f[id] ?: n[id]?.toFloat() }
        val range = reading?.first?.also { got += "menzil" }
        val port = n[CHARGE_PORT_CONNECTED]?.let { it == 1 }?.also { got += "kablo" }
        return Vehicle(
            socPct = socPct, rangeKm = range, rangeDetail = reading?.second ?: "Kaynak yok", gear = gear, chargePortConnected = port, make = make,
            extra = Telemetry.ids().mapNotNull { id -> (f[id] ?: n[id]?.toFloat())?.let { id to it } }.toMap(),
            chargeKw = f[CHARGE_RATE]?.let { it / 1_000_000f },
            packV = f[PACK_VOLT] ?: n[PACK_VOLT]?.toFloat(), packRawA = f[PACK_AMP] ?: n[PACK_AMP]?.toFloat(),
            chargeState = n[PACK_STATE], socket = n[PACK_SOCKET],
            odometerKm = f[ODOMETER]?.toInt()?.takeIf { it > 0 },
            real = realOf(f[ACTUAL_SOC]?.let { Math.round(it) in 1..100 } == true, reading?.second, (f[ODOMETER] ?: 0f) > 0f),
            speedKmh = f[SPEED]?.let { Math.round(Math.abs(it) * 3.6f) }?.takeIf { it in 0..250 },
            available = got, apiPresent = true,
            status = if (got.isNotEmpty()) "ok" else "veri-yok", source = "adb",
        )
    }
    /** Son okunan ham vites değerleri (teşhis için) */
    val lastGearRaw: String get() = GearMap.rawText() + " · " + GearMap.lastReason

    /** getEvRangeMeter ham değeri (teşhis için) */
    @Volatile var lastRangeRaw: Float? = null
        private set

    /** Kullanıcının menzil teşhisinde seçtiği özellik: kimlik ve birim (metre ya da km) */

    private fun readRange(source: String, info: Float?, value: (Int) -> Float?): Pair<Int, String>? {
        fun measured(raw: Float?, meters: Boolean, name: String): Pair<Int, String>? {
            if (raw == null || !raw.isFinite() || raw <= 0f) return null
            val km = RangeProp(0, meters).toKm(raw) ?: return null
            return km to "$source · $name · $raw " + if (meters) "m" else "km"
        }
        rangeProp?.let { rp ->
            measured(value(rp.id), rp.meters, "seçilen 0x%08X".format(rp.id))?.let { return it }
        }
        return measured(info, true, "getEvRangeMeter")
            ?: measured(value(RANGE_REMAINING), true, "0x11600308")
            ?: measured(value(RESIDUAL_KM), false, "0x11600333")
    }

    data class RangeProp(val id: Int, val meters: Boolean) {
        fun toKm(v: Float): Int? = (if (meters) Math.round(v / 1000f) else Math.round(v)).takeIf { it in 1..1000 }
    }
/** ADB yedek bağlantısının son durumu: "denenmedi", "bağlı", "kapalı", "onay bekliyor", "yavaş", "yeniden bağlanıyor" */
    @Volatile var adbStatus: String = "denenmedi"
        private set

    /** 20 sn'den eski veri canlı sayılmaz */
    fun ageSec(v: Vehicle) = ((android.os.SystemClock.elapsedRealtime() - v.readAt) / 1000).coerceAtLeast(0)
    fun stale(v: Vehicle) = android.os.SystemClock.elapsedRealtime() - v.readAt !in 0L..20_000L

    @Volatile var rangeProp: RangeProp? = null
        private set

    fun loadRangeProp(context: Context) {
        val p = context.getSharedPreferences("vehicle", Context.MODE_PRIVATE)
        val id = p.getInt("range_id", 0)
        rangeProp = if (id != 0) RangeProp(id, p.getBoolean("range_m", false)) else null
    }

    fun setRangeProp(context: Context, rp: RangeProp?) {
        context.getSharedPreferences("vehicle", Context.MODE_PRIVATE).edit()
            .putInt("range_id", rp?.id ?: 0).putBoolean("range_m", rp?.meters ?: false).apply()
        rangeProp = rp
    }

    data class RangeMatch(val id: Int, val raw: Float, val meters: Boolean)

    /**
     * Menzil teşhisi: araç göstergesinde okunan menzili (kullanıcı girer) aracın bütün özellik değerleriyle
     * karşılaştırır. Yalnızca okur. Eşleşen özellik kullanıcı onaylarsa menzil için kullanılır.
     */
    fun findRange(context: Context, shownKm: Int): Pair<String, List<RangeMatch>> {
        val sb = StringBuilder("getEvRangeMeter ham değeri: ${lastRangeRaw ?: "okunamadı"}\n")
        val text = when (val r = Adb.shell(context, "dumpsys car_service 2>/dev/null")) {
            is Adb.R.Out -> r.text
            Adb.R.Slow -> return sb.append(Adb.SLOW).toString() to emptyList()
            Adb.R.Approval -> return sb.append("ADB onayı bekleniyor: araç ekranındaki onayı kabul edin.").toString() to emptyList()
            Adb.R.Unreachable -> return sb.append("ADB kapalı: karşılaştırma yapılamadı.").toString() to emptyList()
        }
        val out = LinkedHashMap<Int, RangeMatch>()
        for (line in text.lines()) {
            val id = ID.find(line)?.groupValues?.get(1)?.toLong(16)?.toInt() ?: continue
            val v = FLOAT.find(line)?.groupValues?.get(1)?.toFloatOrNull()
                ?: INT.find(line)?.groupValues?.get(1)?.toFloatOrNull()
                ?: MVAL.find(line)?.groupValues?.get(1)?.toFloatOrNull() ?: continue
            if (Math.abs(v - shownKm) <= 3f) out.putIfAbsent(id, RangeMatch(id, v, false))
            else if (Math.abs(v - shownKm * 1000f) <= 3000f) out.putIfAbsent(id, RangeMatch(id, v, true))
        }
        sb.append("Göstergedeki $shownKm km ile eşleşen özellik: ").append(if (out.isEmpty()) "yok" else out.size.toString())
        out.values.forEach { sb.append("\n0x%08X = %s (%s)".format(it.id, it.raw, if (it.meters) "metre" else "km")) }
        android.util.Log.i(TAG, "menzil teşhisi: " + sb.toString().replace("\n", " | "))
        return sb.toString() to out.values.toList()
    }
}
