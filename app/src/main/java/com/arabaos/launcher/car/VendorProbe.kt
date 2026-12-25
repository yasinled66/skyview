package com.arabaos.launcher.car

import android.content.Context
import android.net.Uri
import java.util.zip.ZipFile

/**
 * Tarama 2: Skyworth/Coolwell uygulamalarının dışarıya açtığı komutları bulur (yalnızca okur).
 *  - Her bileşenin kabul ettiği komut adları (intent filter "action"ları)
 *  - Uygulama kodundaki komut/adres metinleri (action, content:// adresleri, ekstra adları)
 *  - İzinsiz okunabilen veritabanlarının sütunları ve ilk satırları
 * Hiçbir komut göndermez, hiçbir şey yazmaz.
 */
object VendorProbe {
    /** Araç kontrolüyle ilgili üretici uygulamaları (rehber/iletişim uygulaması bilerek dahil değil) */
    val PACKAGES = listOf(
        "com.coolwell.ai.skyhvac",
        "com.skycar.airseatassistor",
        "com.skyworth.car.aisettings",
        "com.skyworth.car.launcher",
        "com.skyworth.car.systemui",
        "com.skyworth.car.evs",
    )

    private val KEYWORDS = Regex(
        "hvac|seat|trunk|tail|boot|window|defrost|defog|regen|recover|energy|fan|temp|aircon|_ac|ac_|" +
            "climate|vehicle|ctrl|control|heat|vent|blow|wind|mode|power|charge|soc|gear|speed|door|mirror|light|220|inverter|outlet",
        RegexOption.IGNORE_CASE,
    )

    fun run(context: Context, sb: StringBuilder) {
        sb.appendLine("\n== TARAMA 2: Üretici komutları ==")
        for (pkg in PACKAGES) {
            val ai = runCatching { context.packageManager.getApplicationInfo(pkg, 0) }.getOrNull()
            if (ai == null) { sb.appendLine("\n# $pkg: yok"); continue }
            sb.appendLine("\n# $pkg")
            intentFilters(ai.sourceDir, sb)
            val strings = dexStrings(ai.sourceDir)
            val uris = strings.filter { it.startsWith("content://") }.distinct()
            val actions = strings.filter {
                it.length in 8..90 && Regex("^[A-Za-z0-9_.]+$").matches(it) && it.contains('.') &&
                    !it.startsWith("android.") && !it.startsWith("java") && !it.startsWith("kotlin") &&
                    !it.startsWith("androidx.") && !it.startsWith("com.google") && KEYWORDS.containsMatchIn(it) &&
                    (it.uppercase() == it || it.contains("action", true) || it.contains("ACTION") || it.contains("intent", true))
            }.distinct().take(80)
            val keys = strings.filter {
                it.length in 3..40 && Regex("^[A-Za-z][A-Za-z0-9_]*$").matches(it) && KEYWORDS.containsMatchIn(it) &&
                    (it.contains('_') || it.uppercase() == it)
            }.distinct().take(120)
            sb.appendLine("  adresler (${uris.size}): " + uris.take(30).joinToString(" | "))
            sb.appendLine("  komut adları (${actions.size}): " + actions.joinToString(" | "))
            sb.appendLine("  anahtarlar (${keys.size}): " + keys.joinToString(" "))
            uris.take(12).forEach { readProvider(context, it, sb) }
        }
        // Tarama 1'de izinsiz okunabilen görünen veritabanları (adresler kodda bulunamazsa)
        listOf(
            "content://com.coolwell.ai.skyhvac.database",
            "content://com.skycar.airseatassistor.database",
            "content://com.skyworth.car.aisettings.vehiclecontrol.database",
        ).forEach { readProvider(context, it, sb) }
    }

    /** Kısa komut taraması: yalnızca komut değer adlarını, adresleri ve şarj bilgisini arar */
    fun commands(context: Context): String = buildString {
        appendLine("SkyView KOMUT TARAMASI (${com.arabaos.launcher.BuildConfig.VERSION_NAME})")
        val extra = Regex("^(EXTRA|KEY|extra|key|PARAM|param|ARG|arg|CMD|cmd|TYPE|type|VALUE|value|LEVEL|level|STATE|state|SWITCH|switch)[A-Za-z0-9_]*\$|.*(_EXTRA|_KEY|_PARAM|_LEVEL|_VALUE|_STATE|_SWITCH|_CMD)\$")
        val battery = Regex("soc|battery|batt|range|mileage|endurance|electric|charg|remain", RegexOption.IGNORE_CASE)
        for (pkg in listOf("com.skyworth.car.aisettings", "com.skycar.airseatassistor", "com.coolwell.ai.skyhvac", "com.skyworth.car.launcher")) {
            val ai = runCatching { context.packageManager.getApplicationInfo(pkg, 0) }.getOrNull() ?: continue
            appendLine("\n# $pkg")
            val sb = StringBuilder(); intentFilters(ai.sourceDir, sb); append(sb)
            val s = dexStrings(ai.sourceDir).distinct()
            val short = s.filter { it.length in 2..60 && Regex("^[A-Za-z0-9_.:/]+\$").matches(it) }
            val key = Regex("seat|recover|energy|regen|voice|cmd|semantic|horizont|vertical|backrest|lumbar|soc|range|mileage|endurance|door", RegexOption.IGNORE_CASE)
            appendLine("KÜÇÜK HARFLİ ADLAR: " + short.filter { it.any(Char::isLowerCase) && key.containsMatchIn(it) && !it.startsWith("android") && !it.contains("/") }.take(150).joinToString(" "))
            appendLine("adresler: " + s.filter { it.startsWith("content://") }.joinToString(" | "))
            appendLine("eylemler: " + short.filter { it.contains(".action.") || it.startsWith("ACTION_") }.take(80).joinToString(" | "))
            appendLine("değer adları: " + short.filter { extra.matches(it) }.take(150).joinToString(" "))
            appendLine("şarj: " + short.filter { battery.containsMatchIn(it) && !it.contains("/") }.take(80).joinToString(" "))
            s.filter { it.startsWith("content://") }.take(15).forEach { u -> val r = StringBuilder(); readProvider(context, u, r); append(r) }
        }
    }

    /** Gizli PackageParser ile (Android 9'da var) bileşenlerin kabul ettiği action'ları listeler */
    private fun intentFilters(apk: String, sb: StringBuilder) {
        runCatching {
            val parserCls = Class.forName("android.content.pm.PackageParser")
            val parser = parserCls.getConstructor().newInstance()
            val pkg = parserCls.getMethod("parsePackage", java.io.File::class.java, Int::class.javaPrimitiveType)
                .invoke(parser, java.io.File(apk), 0)!!
            for (kind in listOf("activities", "services", "receivers")) {
                @Suppress("UNCHECKED_CAST")
                val list = pkg.javaClass.getField(kind).get(pkg) as List<Any>
                for (comp in list) {
                    val info = comp.javaClass.getField("info").get(comp)
                    val exported = runCatching { info.javaClass.getField("exported").getBoolean(info) }.getOrDefault(false)
                    if (!exported) continue
                    val name = info.javaClass.getField("name").get(info) as String
                    @Suppress("UNCHECKED_CAST")
                    val intents = comp.javaClass.getField("intents").get(comp) as List<android.content.IntentFilter>
                    val acts = intents.flatMap { f -> (0 until f.countActions()).map { f.getAction(it) } }
                    if (acts.isNotEmpty()) sb.appendLine("  [$kind] ${name.substringAfterLast('.')}: " + acts.joinToString(", "))
                }
            }
        }.onFailure { sb.appendLine("  (bileşen komutları okunamadı: ${it.javaClass.simpleName})") }
    }

    /** APK içindeki classes*.dex dosyalarının metin tablosunu okur */
    private fun dexStrings(apk: String): List<String> {
        val out = ArrayList<String>()
        runCatching {
            ZipFile(apk).use { zip ->
                zip.entries().toList().filter { it.name.matches(Regex("classes\\d*\\.dex")) }.forEach { e ->
                    val b = zip.getInputStream(e).use { it.readBytes() }
                    fun u32(o: Int) = (b[o].toInt() and 0xff) or ((b[o + 1].toInt() and 0xff) shl 8) or
                        ((b[o + 2].toInt() and 0xff) shl 16) or ((b[o + 3].toInt() and 0xff) shl 24)
                    val n = u32(0x38); val off = u32(0x3C)
                    for (i in 0 until n) {
                        var p = u32(off + i * 4)
                        while (b[p].toInt() and 0x80 != 0) p++ // uleb128 uzunluk
                        p++
                        val start = p
                        while (p < b.size && b[p].toInt() != 0) p++
                        if (p - start in 3..200) out.add(String(b, start, p - start, Charsets.UTF_8))
                    }
                }
            }
        }
        return out
    }

    private fun readProvider(context: Context, uri: String, sb: StringBuilder) {
        val r = runCatching {
            context.contentResolver.query(Uri.parse(uri), null, null, null, null)?.use { c ->
                val cols = c.columnNames.joinToString(",")
                val rows = StringBuilder()
                var k = 0
                while (c.moveToNext() && k < 8) {
                    rows.append("\n      ").append((0 until c.columnCount).joinToString(" | ") {
                        runCatching { c.getString(it) }.getOrDefault("?")?.take(40) ?: "null"
                    })
                    k++
                }
                "${c.count} satır, sütunlar: $cols$rows"
            } ?: "boş yanıt"
        }.getOrElse { "okunamadı (${it.javaClass.simpleName}: ${it.message?.take(80)})" }
        sb.appendLine("  veritabanı $uri → $r")
    }
}

/** ADB taraması (yalnızca okuma): şarj/menzil verisinin sistemde nerede durduğunu arar */
object AdbProbe {
    private val CMDS = listOf(
        "Sürüm" to "getprop ro.product.model; getprop ro.build.version.release",
        "Servisler" to "service list | grep -iE 'car|vehicle|charg|batt|energy|skyworth|tianci|vendor' | head -60",
        "Araç servisi" to "dumpsys car_service 2>/dev/null | grep -iE 'soc|batt|range|charg|mileage|odometer|gear|endurance' | head -60",
        "Kapı ve bagaj" to "dumpsys car_service 2>/dev/null | grep -iE 'trunk|tailgate|door|liftgate|hood' | head -40",
        "Veri kaynakları" to "dumpsys package providers | grep -iE 'skyworth|coolwell|tianci|skycar' | grep -iE 'authority|\\[' | head -80",
        "Tablo denemesi" to "for a in com.skyworth.car.launcher.db com.skyworth.car.aisettings.vehiclecontrol.database com.skyworth.car.provider.accountprovider; do for t in vehicle car carinfo car_info energy battery soc mileage info status power charge endurance range data vehicle_info; do r=\$(content query --uri content://\$a/\$t 2>&1 | head -3); case \$r in *Row*) echo == \$a/\$t; echo \$r;; esac; done; done; echo bitti",
        "Batarya" to "dumpsys battery",
        "Özellikler" to "getprop | grep -iE 'soc|batt|range|charg|mileage|vehicle|car\\.' | head -60",
        "Kayıtlar" to "logcat -d -t 2000 2>/dev/null | grep -iE 'soc|range|endurance|mileage|charg|remain' | tail -60",
    )

    fun run(context: android.content.Context): String = buildString {
        appendLine("SkyView ADB TARAMASI (yalnızca okuma)")
        for ((title, cmd) in CMDS) {
            appendLine("\n# $title")
            when (val r = Adb.shell(context, cmd)) {
                is Adb.R.Out -> appendLine(r.text.trim().ifEmpty { "(boş)" }.take(6000))
                Adb.R.Slow -> appendLine(Adb.SLOW)
                Adb.R.Approval -> { appendLine("Araç ekranında ADB onayı bekleniyor: \"Her zaman izin ver\"i seçip taramayı tekrar başlatın."); return@buildString }
                Adb.R.Unreachable -> { appendLine("ADB'ye bağlanılamadı (127.0.0.1:5555). Aracın geliştirici ayarlarında ağ üzerinden ADB açık olmalı."); return@buildString }
            }
        }
    }
}

/**
 * Kayıt: kullanıcı aracın KENDİ ekranından bagaj/klima düğmelerine basarken sistem kayıtlarını toplar
 * (yalnızca okuma). Böylece düğmenin hangi servise ne gönderdiği görülür.
 */
object AdbRecorder {
    val active = kotlinx.coroutines.flow.MutableStateFlow(false)

    /** Kaydı başlatır: eski kayıtları temizler. Hata olursa açıklamasını döner. */
    fun start(context: android.content.Context): String? = when (val r = Adb.shell(context, "logcat -c; echo ok")) {
        is Adb.R.Out -> { active.value = true; null }
        Adb.R.Slow -> Adb.SLOW
        Adb.R.Approval -> "Araç ekranında ADB onayı bekleniyor: \"Her zaman izin ver\"i seçip tekrar basın."
        Adb.R.Unreachable -> "ADB'ye bağlanılamadı (127.0.0.1:5555). Aracın geliştirici ayarlarında ADB açık olmalı."
    }

    fun stop(context: android.content.Context): String = buildString {
        active.value = false
        appendLine("SkyView KAYIT (aracın kendi düğmelerine basılırken, yalnızca okuma)")
        val filter = "intent|broadcast|start u0|cmp=|act=|vehicle|carservice|car_service|property|prop |tailgate|trunk|liftgate|" +
            "hvac|aircondition|climate|blower|fan|door|skyworth|coolwell|tianci|setvalue|set_value|send"
        fun part(title: String, cmd: String) {
            appendLine("\n# $title")
            when (val r = Adb.shell(context, cmd)) {
                is Adb.R.Out -> appendLine(r.text.trim().ifEmpty { "(boş)" }.takeLast(60_000))
                Adb.R.Slow -> appendLine(Adb.SLOW)
                Adb.R.Approval -> appendLine("ADB onayı bekleniyor")
                Adb.R.Unreachable -> appendLine("ADB'ye bağlanılamadı")
            }
        }
        part("İlgili kayıtlar", "logcat -d -v time | grep -iE '$filter' | grep -v com.arabaos.launcher | tail -700")
        part("Son açılan ekranlar", "logcat -d -v time -b events | grep -iE 'am_start|am_focused|wm_on_resume|am_broadcast|am_proc_start' | tail -120")
    }
}
