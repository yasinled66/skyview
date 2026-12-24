package com.arabaos.launcher.car

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import kotlin.coroutines.resume

/**
 * Derin araç taraması. YALNIZCA OKUR: hiçbir araç özelliğine değer yazmaz, komut göndermez.
 * android.car sınıfları SDK'da olmadığı için yansıma (reflection) ile çağrılır; bu sayede
 * araçta API yoksa veya farklıysa uygulama çökmez, sadece "yok" yazar.
 */
object CarDeepProbe {

    /** Taramada sorulan araç izinleri (manifest'te de istenir) */
    val CAR_PERMISSIONS = listOf(
        "CAR_INFO", "CAR_SPEED", "CAR_POWERTRAIN", "CAR_ENERGY", "CAR_ENERGY_PORTS",
        "CAR_EXTERIOR_ENVIRONMENT", "CAR_DYNAMICS_STATE", "CAR_MILEAGE", "CAR_TIRES",
        "CAR_EXTERIOR_LIGHTS", "CAR_IDENTIFICATION", "CONTROL_CAR_CLIMATE", "CONTROL_CAR_DOORS",
        "CONTROL_CAR_SEATS", "CONTROL_CAR_WINDOWS", "CONTROL_CAR_MIRRORS", "CAR_VENDOR_EXTENSION",
        "CAR_CHARGE", "CAR_DRIVING_ASSISTANCE",
    ).map { "android.car.permission.$it" }

    /** Standart araç özelliklerinin numaraları ve Türkçe adları */
    private val KNOWN = mapOf(
        291504647 to "Hız", 291504644 to "Kilometre sayacı", 289408000 to "Vites seçimi",
        289408001 to "Mevcut vites", 287310850 to "El freni", 289408009 to "Kontak durumu",
        291504905 to "Batarya seviyesi", 291504390 to "Batarya kapasitesi", 291504904 to "Kalan menzil",
        287310602 to "Şarj kapağı açık", 291504908 to "Anlık şarj/deşarj gücü",
        291505923 to "Dış sıcaklık", 287310855 to "Gece modu", 289408008 to "Sinyal durumu",
        356517120 to "Klima fan hızı", 356517121 to "Klima üfleme yönü", 358614274 to "Kabin sıcaklığı",
        358614275 to "Klima ayar sıcaklığı", 320865540 to "Cam buğu çözücü", 354419973 to "A/C açık",
        354419974 to "Maks A/C", 354419975 to "Maks buğu", 354419976 to "İç hava (resirk.)",
        354419977 to "Çift bölge", 354419978 to "Otomatik klima", 356517131 to "Koltuk ısıtma",
        354419984 to "Klima güç", 354419986 to "Otomatik resirk.", 356517139 to "Koltuk havalandırma",
        373295872 to "Kapı konumu", 371198722 to "Kapı kilidi", 287312709 to "Ayna katlama",
        322964416 to "Cam konumu", 286261505 to "Marka", 286261506 to "Model",
    )

    data class ProbeResult(val summary: List<String>, val details: String)

    suspend fun run(context: Context): ProbeResult {
        val sb = StringBuilder()
        val summary = mutableListOf<String>()

        // 1) Sistem imzası ve yapı türü
        val sig = platformSignature(context)
        val testKey = sig?.first?.contains("android@android.com") == true
        sb.appendLine("== Sistem ==")
        sb.appendLine("Yapı türü: ${Build.TYPE}, etiket: ${Build.TAGS}")
        sb.appendLine("ro.debuggable: ${sysProp("ro.debuggable")}")
        sb.appendLine("Sistem imzası: ${sig?.first ?: "okunamadı"}")
        sb.appendLine("İmza parmak izi (SHA-256, ilk 16): ${sig?.second ?: "-"}")
        summary += "Sistem imzası: " + when {
            sig == null -> "okunamadı"
            testKey -> "Android'in herkese açık TEST anahtarı"
            else -> "üreticiye özel anahtar"
        }

        // 2) İzinlerin koruma seviyesi ve bizde olup olmadığı
        sb.appendLine()
        sb.appendLine("== Araç izinleri ==")
        var granted = 0
        CAR_PERMISSIONS.forEach { p ->
            val level = runCatching {
                protectionName(context.packageManager.getPermissionInfo(p, 0))
            }.getOrElse { "tanımsız" }
            val has = context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
            if (has) granted++
            sb.appendLine("${p.removePrefix("android.car.permission.")}: $level, bizde: ${if (has) "VAR" else "yok"}")
        }
        summary += "Verilen araç izni: $granted / ${CAR_PERMISSIONS.size}"

        // 3) android.car servisine bağlanıp özellikleri oku
        sb.appendLine()
        sb.appendLine("== Araç özellikleri (android.car) ==")
        val car = withContext(Dispatchers.Main) { connectCar(context) }
        if (car == null) {
            sb.appendLine("Araç servisine bağlanılamadı.")
            summary += "Araç servisi: bağlanılamadı"
        } else {
            summary += "Araç servisi: bağlandı"
            val found = withContext(Dispatchers.Default) { readProperties(car, sb) }
            summary += "Okunabilen özellik: ${found.count { it.second != null }} / ${found.size}"
            found.filter { it.second != null && KNOWN.containsKey(it.first) }
                .take(12)
                .forEach { (id, v) -> summary += "  ${KNOWN[id]}: $v" }
            runCatching { car.javaClass.getMethod("disconnect").invoke(car) }
        }

        // 4) Üretici uygulamalarının dışa açık bileşenleri
        sb.appendLine()
        sb.appendLine("== Üretici uygulamaları ==")
        vendorComponents(context, sb)

        // 5) Tarama 2: üretici uygulamalarının kabul ettiği komutlar
        runCatching { VendorProbe.run(context, sb) }.onFailure { sb.appendLine("Tarama 2 hata: $it") }

        return ProbeResult(summary, sb.toString())
    }

    private fun platformSignature(context: Context): Pair<String, String>? = runCatching {
        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo("android", PackageManager.GET_SIGNATURES)
        @Suppress("DEPRECATION")
        val bytes = info.signatures!!.first().toByteArray()
        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(bytes)) as X509Certificate
        val fp = MessageDigest.getInstance("SHA-256").digest(bytes)
            .take(16).joinToString(":") { "%02X".format(it) }
        cert.subjectX500Principal.toString() to fp
    }.getOrNull()

    private fun sysProp(key: String): String = runCatching {
        Class.forName("android.os.SystemProperties").getMethod("get", String::class.java)
            .invoke(null, key) as String
    }.getOrElse { "?" }

    private fun protectionName(info: PermissionInfo): String {
        val base = when (info.protection) {
            PermissionInfo.PROTECTION_NORMAL -> "normal"
            PermissionInfo.PROTECTION_DANGEROUS -> "tehlikeli (onay ister)"
            PermissionInfo.PROTECTION_SIGNATURE -> "imza"
            else -> "imza/sistem"
        }
        val priv = info.protectionFlags and PermissionInfo.PROTECTION_FLAG_PRIVILEGED != 0
        return if (priv) "$base+ayrıcalıklı" else base
    }

    /** android.car.Car nesnesi; bağlantı 5 sn içinde kurulmazsa null */
    private suspend fun connectCar(context: Context): Any? = withTimeoutOrNull(5_000) {
        suspendCancellableCoroutine { cont ->
            runCatching {
                val carClass = Class.forName("android.car.Car")
                var car: Any? = null
                val conn = object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                        if (cont.isActive) cont.resume(car)
                    }
                    override fun onServiceDisconnected(name: ComponentName?) {}
                }
                car = carClass.getMethod("createCar", Context::class.java, ServiceConnection::class.java)
                    .invoke(null, context, conn)
                carClass.getMethod("connect").invoke(car)
            }.onFailure { if (cont.isActive) cont.resume(null) }
        }
    }

    /** Tüm araç yöneticilerinin özellik listesini oku. (numara, değer ya da null) döner. */
    private fun readProperties(car: Any, sb: StringBuilder): List<Pair<Int, String?>> {
        val out = mutableListOf<Pair<Int, String?>>()
        val seen = HashSet<Long>()
        val getManager = car.javaClass.getMethod("getCarManager", String::class.java)
        val propertyMgr = runCatching { getManager.invoke(car, "property") }.getOrNull()

        for (name in listOf("property", "hvac", "cabin", "vendor_extension", "sensor")) {
            val mgr = runCatching { getManager.invoke(car, name) }.getOrNull()
            if (mgr == null) { sb.appendLine("[$name] yok"); continue }
            val listResult = runCatching {
                @Suppress("UNCHECKED_CAST")
                mgr.javaClass.getMethod("getPropertyList").invoke(mgr) as List<Any>
            }
            val list = listResult.getOrNull()
            if (list == null) {
                // Eski sensör yöneticisi: sadece desteklenen sensör numaralarını yaz
                val sensors = runCatching {
                    (mgr.javaClass.getMethod("getSupportedSensors").invoke(mgr) as IntArray).joinToString()
                }.getOrNull()
                sb.appendLine("[$name] liste alınamadı (${rootName(listResult.exceptionOrNull()!!)})" +
                    (sensors?.let { " sensörler: $it" } ?: ""))
                continue
            }
            sb.appendLine("[$name] ${list.size} özellik")
            for (cfg in list.take(200)) {
                val id = call(cfg, "getPropertyId") as? Int ?: continue
                val areas = (call(cfg, "getAreaIds") as? IntArray)?.takeIf { it.isNotEmpty() } ?: intArrayOf(0)
                val type = call(cfg, "getPropertyType") as? Class<*>
                for (area in areas.take(4)) {
                    if (!seen.add(id.toLong() shl 32 or (area.toLong() and 0xffffffffL))) continue
                    val value = readValue(propertyMgr ?: mgr, mgr, type, id, area)
                    val label = KNOWN[id] ?: if (id and 0xf0000000.toInt() == 0x20000000) "üretici özel" else "?"
                    sb.appendLine("  0x%08X alan:%d %s (%s) = %s".format(
                        id, area, label, type?.simpleName ?: "?", value.getOrElse { "okunamadı: ${rootName(it)}" }))
                    out += id to value.getOrNull()
                }
            }
        }
        return out
    }

    private fun readValue(propertyMgr: Any, mgr: Any, type: Class<*>?, id: Int, area: Int): Result<String> = runCatching {
        // Önce genel CarPropertyManager.getProperty(Class, id, area)
        val generic = runCatching {
            val v = propertyMgr.javaClass.getMethod("getProperty", Class::class.java, Int::class.java, Int::class.java)
                .invoke(propertyMgr, type ?: Any::class.java, id, area)
            call(v!!, "getValue")
        }
        if (generic.isSuccess) return@runCatching show(generic.getOrNull())
        // Eski yöneticiler: türüne göre getIntProperty/getFloatProperty/getBooleanProperty
        val method = when (type) {
            java.lang.Boolean::class.java -> "getBooleanProperty"
            java.lang.Float::class.java -> "getFloatProperty"
            java.lang.Integer::class.java -> "getIntProperty"
            else -> throw generic.exceptionOrNull()!!
        }
        show(mgr.javaClass.getMethod(method, Int::class.java, Int::class.java).invoke(mgr, id, area))
    }

    private fun show(v: Any?): String = when (v) {
        null -> "boş"
        is IntArray -> v.joinToString(prefix = "[", postfix = "]")
        is FloatArray -> v.joinToString(prefix = "[", postfix = "]")
        is LongArray -> v.joinToString(prefix = "[", postfix = "]")
        is Array<*> -> v.joinToString(prefix = "[", postfix = "]")
        is ByteArray -> "${v.size} bayt"
        else -> v.toString()
    }

    private fun call(o: Any, method: String): Any? = runCatching { o.javaClass.getMethod(method).invoke(o) }.getOrNull()

    private fun rootName(e: Throwable): String {
        var c: Throwable = e
        while (c.cause != null && c.cause !== c) c = c.cause!!
        return c.javaClass.simpleName + (c.message?.let { ": " + it.take(80) } ?: "")
    }

    private fun vendorComponents(context: Context, sb: StringBuilder) {
        val pm = context.packageManager
        val keys = listOf("skyworth", "skywell", "coolwell", "skycar")
        val flags = PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or
            PackageManager.GET_PROVIDERS or PackageManager.GET_PERMISSIONS
        pm.getInstalledPackages(0).map { it.packageName }
            .filter { p -> keys.any { p.contains(it, true) } }.sorted()
            .forEach { pkg ->
                val info = runCatching { pm.getPackageInfo(pkg, flags) }.getOrNull() ?: return@forEach
                sb.appendLine("$pkg (uid: ${info.sharedUserId ?: "kendi"})")
                info.permissions?.forEach { sb.appendLine("  izin tanımlar: ${it.name} (${protectionName(it)})") }
                info.services?.filter { it.exported }?.take(15)?.forEach {
                    sb.appendLine("  servis: ${it.name.removePrefix(pkg)} izin=${it.permission ?: "yok"}")
                }
                info.receivers?.filter { it.exported }?.take(10)?.forEach {
                    sb.appendLine("  alıcı: ${it.name.removePrefix(pkg)} izin=${it.permission ?: "yok"}")
                }
                info.providers?.filter { it.exported }?.take(10)?.forEach {
                    sb.appendLine("  sağlayıcı: ${it.authority} okuma=${it.readPermission ?: "yok"}")
                }
            }
    }
}
