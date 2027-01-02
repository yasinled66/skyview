package com.arabaos.launcher.car

import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.ui.SkyPrefs
import com.arabaos.launcher.data.MapKeyInput
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.IBinder
import android.os.SystemClock
import com.arabaos.launcher.BuildConfig
import com.arabaos.launcher.MainActivity
import com.arabaos.launcher.net.SafeTime
import com.arabaos.launcher.telemetry.DataStatus
import com.arabaos.launcher.telemetry.PhoneTelemetryPolicy
import com.yasin.skywell.Cloud
import com.yasin.skywell.Devices
import com.yasin.skywell.Host
import com.yasin.skywell.Proto
import com.yasin.skywell.Store
import com.yasin.skywell.Trips
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * SKYAyça telefon uygulamasına araç verisi: aynı Wi-Fi, Bluetooth ve (ayarlıysa) Firebase.
 * Yalnızca OKUR: VehicleRepo'nun okuduğu değerler, konum ve saat teşhisi gider. Yerel eşleşme üzerinden MapKit anahtarı alınabilir.
 * Rota istekleri ekranda sorulur, kendiliğinden açılmaz. Araca hiçbir komut gönderilmez.
 */
object PhoneLink : Host.Source {
    data class RouteRequest(val from: String, val name: String, val lat: Double, val lon: Double)

    private lateinit var app: Context
    lateinit var kv: Store; private set
    lateinit var devices: Devices; private set
    lateinit var trips: Trips; private set
    @Volatile var host: Host? = null; private set
    @Volatile var location: Location? = null
    private val _route = MutableStateFlow<RouteRequest?>(null)
    val route: StateFlow<RouteRequest?> = _route
    private val _devicesVersion = MutableStateFlow(0)
    /** Cihaz listesi değişince artar (ekran yenilensin) */
    val devicesVersion: StateFlow<Int> = _devicesVersion

    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        Prefs.init(app)
        com.arabaos.launcher.settings.SkyUi.ensure(app)
        com.arabaos.launcher.net.ClockFix.init(app)
        kv = Store(app, "telefon")
        devices = Devices(kv)
        trips = Trips(app)
        TimeDiag.init(app)
    }

    val enabled: Boolean get() = kv.prefs().getBoolean("acik", false)

    fun setEnabled(context: Context, on: Boolean) {
        init(context)
        kv.prefs().edit().putBoolean("acik", on).apply()
        val i = Intent(app, PhoneLinkService::class.java)
        if (on) app.startForegroundService(i) else app.stopService(i)
    }

    /** Launcher açılışında: paylaşım açık bırakıldıysa yeniden başlat */
    fun restore(context: Context) {
        init(context)
        if (enabled && host == null) runCatching { app.startForegroundService(Intent(app, PhoneLinkService::class.java)) }
    }

    internal fun startHost() {
        if (host != null) return
        val db = kv.get("db", ""); val api = kv.get("api", "")
        host = Host(devices, this, if (Cloud.valid(db, api)) Cloud(db, api, kv) else null, kv).also { it.start(true) }
    }

    internal fun stopHost() { host?.stop(); host = null; trips.save() }

    fun removeDevice(id: String) { devices.remove(id); _devicesVersion.value++ }
    fun devicesChanged() { _devicesVersion.value++ }
    fun dismissRoute() { _route.value = null }

    fun addresses(): List<String> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }
            .filter { it is Inet4Address && !it.isLoopbackAddress }.map { it.hostAddress ?: "" }.filter { it.isNotEmpty() }
    }.getOrDefault(emptyList())

    fun btName(): String = runCatching { android.bluetooth.BluetoothAdapter.getDefaultAdapter()?.name ?: "" }.getOrDefault("")

    /** QR içeriği (protokol v4): geçici eşleştirme anahtarı, adresler, Firebase ayarı. Kod QR'da yoktur. */
    fun qr(offer: Devices.Offer): String = JSONObject()
        .put("v", Proto.VERSION).put("arac", devices.vehicleId()).put("k", offer.pairKey)
        .put("ip", addresses().joinToString(",")).put("bt", btName())
        .put("db", kv.get("db", "")).put("api", kv.get("api", "")).toString()

    // ---- Host.Source ----

    override fun now(): Long = SafeTime.now()

    override fun packet(): String {
        val snapshot = VehicleRepo.state.value
        val age = SystemClock.elapsedRealtime() - snapshot.readAt
        // Ana ekranla aynı alan bazlı kaynak ve zaman denetimi.
        // ET5 kendisini "Toy Vehicle" olarak tanıtsa da üretici alanları ayrı doğrulanır.
        val state = VehicleRepo.dataStatus(snapshot)
        val current = PhoneTelemetryPolicy.fresh(snapshot.status, age)
        val full = current && state == DataStatus.LIVE
        fun <T> verified(field: String, value: T?): T? =
            value.takeIf { current && PhoneTelemetryPolicy.share(VehicleRepo.statusOf(snapshot, field, state)) }
        val soc = verified("soc", snapshot.socPct)?.takeIf { it in 0..100 }
        val range = verified("range", snapshot.rangeKm)?.takeIf { it >= 0 && (full || !snapshot.rangeEstimated) }
        val km = verified("km", snapshot.odometerKm)?.takeIf { it >= 0 }
        val gear = verified("gear", snapshot.gear)?.takeIf { it in setOf("P", "R", "N", "D") }
        val partial = !full && (soc != null || range != null || km != null || gear != null)
        val fresh = full || partial
        val v = if (fresh) snapshot.copy(
            socPct = soc, rangeKm = range, odometerKm = km, gear = gear,
            // Genel kaynak doğrulanmadığında standart HAL alanları test/eski veri olabilir.
            speedKmh = snapshot.speedKmh.takeIf { full },
            chargePortConnected = snapshot.chargePortConnected.takeIf { full },
            chargeKw = snapshot.chargeKw.takeIf { full },
            outsideC = snapshot.outsideC.takeIf { full }
        ) else VehicleRepo.Vehicle(status = when {
            state == DataStatus.SIMULATED -> "test"
            snapshot.status != "ok" -> snapshot.status
            else -> "veri-yok"
        })
        val o = JSONObject().put("telemetriGuncel", fresh).put("veriDurumu", state.name)
            .put("telemetriKismi", partial)
        o.put("zaman", SafeTime.now()).put("sistemZaman", System.currentTimeMillis()).put("saatYanlis", SafeTime.systemWrong())
        o.put("ozellikler", JSONArray().put("anahtarlar"))
        o.put("uygulama", "SkyView").put("surum", BuildConfig.VERSION_NAME)
        // İsteğe bağlı teşhis bilgisi (protokol v4 ile uyumlu). T-Box'a komut gönderilmez.
        o.put("iletisim", JSONObject().put("protokol", Proto.VERSION).put("tboxDogrulandi", false).put("uykuDurumu", "UNKNOWN"))
        o.put("bms", JSONObject().put("canli96", false).apply {
            LiveCellBounds.read(snapshot)?.takeIf { full }?.let { (low, high) ->
                put("minMv", low).put("maxMv", high).put("farkMv", high - low)
            }
        })
        v.outsideC?.let { o.put("disSicaklik", Math.round(it * 10) / 10.0) }
        climateJson(o)
        routeJson()?.let { o.put("rota", it) }
        v.socPct?.let { o.put("sarj", it) }
        v.rangeKm?.let { o.put("menzil", it); if (v.rangeEstimated) o.put("menzilTahmini", true) }
        v.odometerKm?.let { o.put("km", it) }
        v.speedKmh?.let { o.put("hiz", it) }
        v.gear?.let { o.put("vites", it) }
        v.chargePortConnected?.let { o.put("kablo", it) }
        v.chargeKw?.takeIf { it in 0f..400f }?.let { o.put("guc", Math.round(it * 10) / 10.0) }
        val kw = v.chargeKw
        when {
            kw != null && kw > 0.1f -> o.put("sarjDurumu", "şarj oluyor")
            v.chargePortConnected == true -> o.put("sarjDurumu", "kablo takılı")
            v.chargePortConnected == false -> o.put("sarjDurumu", "kablo takılı değil")
        }
        if (v.status == "ok") o.put("kaynak", if (v.source == "adb") "ADB yedek okuma" else "araç kütüphanesi (android.car)")
        o.put("durum", if (partial) "kısmi doğrulanmış araç verisi" else when (v.status) {
            "ok" -> "araç verisi okunuyor"; "izin-yok" -> "araç izni verilmedi"; "api-yok" -> "araç kütüphanesi yok"
            "adb-yok" -> "ADB yedek okumaya ulaşılamadı"; "adb-onay" -> "ADB izni bekleniyor"; "test" -> "test aracı verisi, gönderilmedi"; else -> "araç veri vermiyor"
        })
        location?.let { l ->
            val ageMs = (SystemClock.elapsedRealtimeNanos() - l.elapsedRealtimeNanos) / 1_000_000L
            if (ageMs in 0..60_000) {
                o.put("enlem", l.latitude).put("boylam", l.longitude)
                if (v.speedKmh == null && l.hasSpeed()) o.put("gpsHiz", Math.round(l.speed * 3.6f))
            }
        }
        o.put("saat", TimeDiag.json())
        runCatching { o.put("ozet", EnergyLog.phoneJson()) }
        return o.toString()
    }

    override fun history(): String = trips.json()

    override fun route(from: Devices.Device, json: String) {
        runCatching {
            val o = JSONObject(json)
            val lat = o.getDouble("enlem"); val lon = o.getDouble("boylam")
            if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return@runCatching
            _route.value = RouteRequest(from.name, o.optString("ad", "Hedef").take(160), lat, lon)
        }
    }

    private val transfer = MutableStateFlow<String?>(null)
    val mapKeyStatus: StateFlow<String?> = transfer

    // Only a paired local Host session can call extra. Never echo the supplied key or payload.
    override fun extra(command: String): String? {
        if (command.trim() == "rota") return (routeJson() ?: JSONObject().put("yok", true)).toString()
        if (!command.startsWith("anahtarlar ")) return null
        fun reply(error: String?, message: String): String {
            transfer.value = message
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                android.widget.Toast.makeText(app, message, android.widget.Toast.LENGTH_LONG).show()
            }
            return JSONObject().put("ok", error == null).put("hata", error).toString()
        }
        if (!enabled) return reply("disabled", "Telefonla paylaşım kapalı.")
        if (command.length > 8192) return reply("size", "Aktarım çok uzun. Yalnızca MapKit anahtarını girin.")
        val json = runCatching { JSONObject(command.substringAfter(' ')) }.getOrNull()
            ?: return reply("payload", "Telefonun gönderdiği veri okunamadı.")
        val raw = json.opt("yandex") as? String
            ?: return reply("missing", "Telefon Yandex anahtarı göndermedi. Servis anahtarlarını kontrol edin.")
        val key = MapKeyInput.parse(raw)
            ?: return reply("format", "MapKit anahtarının biçimi uygun değil. Yalnızca anahtarı kopyalayın.")
        if (!Prefs.storeMapKey(key))
            return reply("storage", "MapKit anahtarı aracın güvenli deposuna kaydedilemedi.")
        if (Prefs.readMapKey() != key)
            return reply("readback", "Kaydedilen MapKit anahtarı geri okunamadı.")
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            if (Prefs.readMapKey() == key) SkyPrefs.applyMapKey(key)
        }
        return reply(null, "MapKit anahtarı kaydedildi. Anahtar değiştiyse SkyView’u yeniden başlatın.")
    }

    /** Klima: yalnızca klima sağlayıcısından okunabilen alanlar. İç hava ve koltuk durumu okunamadığı için gönderilmez. */
    private fun climateJson(o: JSONObject) {
        val c = ClimateRepo.state.value ?: return
        c.inside?.let { o.put("icSicaklik", Math.round(it * 10) / 10.0) }
        if (!o.has("disSicaklik")) c.outside?.let { o.put("disSicaklik", Math.round(it * 10) / 10.0) }
        val k = JSONObject().put("acik", c.power).put("oto", c.auto).put("ac", c.compressor).put("onBuz", c.frontDefrost).put("arkaBuz", c.rearDefrost)
        c.setTemp?.let { k.put("sicaklik", Math.round(it * 10) / 10.0) }
        c.fan?.let { k.put("fan", it) }
        o.put("klima", k)
    }

    /** SkyView'un sesli yönlendirmesi açıksa aktif rota; yoksa null */
    private fun routeJson(): JSONObject? {
        val n = com.arabaos.launcher.drive.Navigator.nav.value ?: return null
        if (n.arrived) return null
        val end = n.route.points.lastOrNull() ?: return null
        return JSONObject().put("ad", n.destName).put("enlem", end.second).put("boylam", end.first)
            .put("kalanKm", Math.round(n.remainingM / 100.0) / 10.0).put("kalanDk", Math.round(n.remainingS / 60.0))
            .also { o -> com.arabaos.launcher.drive.Navigator.startedAt?.let { o.put("basladi", it) } }
    }
}

/** Android işlemci etkin olduğu sürece paylaşım hizmeti; derin uykuda ya da kapanınca bağlantı garanti edilmez. */
class PhoneLinkService : Service() {
    private val gps = object : LocationListener {
        override fun onLocationChanged(l: Location) {
            PhoneLink.location = l
            SafeTime.update(l)
            val v = VehicleRepo.state.value
            val soc = v.socPct?.takeIf { v.status == "ok" && !VehicleRepo.simulated(v) && SystemClock.elapsedRealtime() - v.readAt in 0L..30_000L }
            PhoneLink.trips.add(l.latitude, l.longitude, SafeTime.now(), soc)
        }
        @Deprecated("") override fun onStatusChanged(p: String?, s: Int, b: Bundle?) {}
        override fun onProviderEnabled(p: String) {}
        override fun onProviderDisabled(p: String) {}
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        PhoneLink.init(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("telefon", "Telefon paylaşımı", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "telefon").setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("SkyView telefonla paylaşıyor").setContentText("Araç bilgisi yalnızca eşleşmiş telefonlara gider")
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)).build()
        if (android.os.Build.VERSION.SDK_INT >= 29) startForeground(31, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        else startForeground(31, n)
        if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            val lm = getSystemService(LocationManager::class.java)
            for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER))
                if (lm.allProviders.contains(p)) runCatching { lm.requestLocationUpdates(p, 2000L, 5f, gps) }
        }
        TimeDiag.watch(this)
        PhoneLink.startHost()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        runCatching { getSystemService(LocationManager::class.java).removeUpdates(gps) }
        TimeDiag.unwatch(this)
        PhoneLink.stopHost()
        super.onDestroy()
    }
}

/**
 * Tarih teşhisi (araç saati 2022'ye dönüyor). Sistem saatini değiştirmez, izin atlatmaz; yalnızca okur:
 * otomatik saat ayarı, saat dilimi, saati değiştirme izni verilmiş uygulamalar ve saat atlamaları.
 */
object TimeDiag {
    private lateinit var kv: Store
    private var receiver: BroadcastReceiver? = null
    @Volatile private var baseWall = 0L
    @Volatile private var baseElapsed = 0L
    @Volatile private var holders: List<String>? = null
    private lateinit var app: Context

    fun init(context: Context) {
        app = context.applicationContext
        Prefs.init(app)
        kv = Store(app, "saat")
        mark()
        // Açılışta sistem tarihi yanlışsa bir kez kaydet
        val boot = System.currentTimeMillis() - SystemClock.elapsedRealtime()
        if (SafeTime.systemWrong() && kv.get("acilis", "") != (boot / 60_000).toString()) {
            kv.put("acilis", (boot / 60_000).toString())
            add("Açılışta sistem tarihi: " + fmt(System.currentTimeMillis()) + " (yanlış)")
        }
    }

    private fun mark() { baseWall = System.currentTimeMillis(); baseElapsed = SystemClock.elapsedRealtime() }

    private fun fmt(t: Long) = java.text.SimpleDateFormat("d MMM yyyy HH:mm", java.util.Locale("tr")).format(java.util.Date(t))

    private fun add(line: String) {
        val a = runCatching { JSONArray(kv.get("atlamalar", "[]")) }.getOrDefault(JSONArray())
        a.put("${fmt(SafeTime.displayNow())}: $line")
        while (a.length() > 12) a.remove(0)
        kv.put("atlamalar", a.toString())
    }

    fun watch(context: Context) {
        if (receiver != null) return
        receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                val expected = baseWall + (SystemClock.elapsedRealtime() - baseElapsed)
                val jump = System.currentTimeMillis() - expected
                when (i.action) {
                    Intent.ACTION_TIME_CHANGED -> if (Math.abs(jump) > 60_000)
                        add("sistem saati ${fmt(expected)} → ${fmt(System.currentTimeMillis())} değişti (${if (jump < 0) "geri" else "ileri"} ${Math.abs(jump) / 3_600_000L} sa)")
                    Intent.ACTION_TIMEZONE_CHANGED -> add("saat dilimi değişti: ${java.util.TimeZone.getDefault().id}")
                }
                mark()
            }
        }
        context.applicationContext.registerReceiver(receiver, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
    }

    fun unwatch(context: Context) { receiver?.let { runCatching { context.applicationContext.unregisterReceiver(it) } }; receiver = null }

    /** Saati değiştirme izni (SET_TIME / SET_TIME_ZONE) verilmiş uygulamalar */
    private fun holders(): List<String> = holders ?: runCatching {
        @Suppress("DEPRECATION")
        app.packageManager.getInstalledPackages(PackageManager.GET_PERMISSIONS).filter { p ->
            val req = p.requestedPermissions ?: return@filter false
            val flags = p.requestedPermissionsFlags ?: return@filter false
            req.indices.any { (req[it] == "android.permission.SET_TIME" || req[it] == "android.permission.SET_TIME_ZONE") &&
                (flags[it] and android.content.pm.PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0 }
        }.map { it.packageName }.sorted()
    }.getOrDefault(emptyList()).also { holders = it }

    fun json(): JSONObject = JSONObject().apply {
        runCatching { put("otomatik", android.provider.Settings.Global.getInt(app.contentResolver, android.provider.Settings.Global.AUTO_TIME) == 1) }
        put("dilim", java.util.TimeZone.getDefault().id)
        put("yanlis", SafeTime.systemWrong())
        put("gps", SafeTime.gpsNow() != null)
        put("izinli", JSONArray(holders()))
        put("atlamalar", runCatching { JSONArray(kv.get("atlamalar", "[]")) }.getOrDefault(JSONArray()))
    }

    fun text(): String {
        val j = json()
        return buildString {
            append("Sistem saati: ${fmt(System.currentTimeMillis())}")
            if (SafeTime.systemWrong()) append(" (yanlış; uygulama ${if (SafeTime.gpsNow() != null) "GPS" else "son bilinen"} saatini kullanıyor: ${fmt(SafeTime.now())})")
            append("\nOtomatik tarih/saat: ${if (j.optBoolean("otomatik")) "açık" else "kapalı"} · saat dilimi ${j.optString("dilim")}")
            val h = holders()
            append("\nSaati değiştirebilen uygulamalar: ${if (h.isEmpty()) "bulunamadı" else h.joinToString(", ")}")
            val a = j.optJSONArray("atlamalar")
            if (a != null && a.length() > 0) for (i in maxOf(0, a.length() - 5) until a.length()) append("\n• ${a.optString(i)}")
        }
    }
}
