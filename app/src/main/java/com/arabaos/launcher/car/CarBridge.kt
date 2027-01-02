package com.arabaos.launcher.car

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Araca gönderilebilecek komutlar. Bağlantı yolu bulununca CarBridge bunları gerçek sinyale çevirecek. */
sealed interface CarCommand {
    data object TrunkOpen : CarCommand
    data object TrunkClose : CarCommand
    data class AcPower(val on: Boolean) : CarCommand
    data object ClimateAllOff : CarCommand
    data class TempStep(val up: Boolean) : CarCommand
    data class FanStep(val up: Boolean) : CarCommand
    data object FreshAir : CarCommand
    data object FrontDefrost : CarCommand
    data object RearDefrost : CarCommand
    /** level: 0 = kapalı, 1-3 kademe */
    data class Seat(val driver: Boolean, val heat: Boolean, val level: Int) : CarCommand
    /** axis: 0 ileri-geri, 1 yükseklik, 2 sırt açısı */
    data class Regen(val level: Int) : CarCommand
    data object Outlet220V : CarCommand
}

/** Ekranda gösterilecek komut adı */
fun CarCommand.label(): String = when (this) {
    CarCommand.TrunkOpen -> "Bagaj aç"
    CarCommand.TrunkClose -> "Bagaj kapat"
    is CarCommand.AcPower -> if (on) "Klima aç" else "Klima kapat"
    CarCommand.ClimateAllOff -> "Klima tümünü kapat"
    is CarCommand.TempStep -> if (up) "Sıcaklık artır" else "Sıcaklık azalt"
    is CarCommand.FanStep -> if (up) "Fan artır" else "Fan azalt"
    CarCommand.FreshAir -> "Dış hava"
    CarCommand.FrontDefrost -> "Ön cam buğu"
    CarCommand.RearDefrost -> "Arka cam ısıtma"
    is CarCommand.Seat -> (if (driver) "Sürücü" else "Yolcu") + " koltuk " +
        (if (heat) "ısıtma" else "havalandırma") + (if (level == 0) " kapat" else " aç")
    is CarCommand.Regen -> "Rejen seviye $level"
    CarCommand.Outlet220V -> "220 V priz"
}

/**
 * Araçla konuşan tek nokta. Şu an hiçbir araç arayüzü bağlı değil: her komut reddedilir
 * ve kullanıcıya ekranda açıkça söylenir. Sahte "yapıldı" mesajı gösterilmez.
 */
object CarBridge {
    val connected: Boolean = false

    private val _notice = MutableStateFlow<Pair<Long, String>?>(null)
    /** Ekranın üstünde kısa süre gösterilen uyarı (zaman damgası, metin) */
    val notice: StateFlow<Pair<Long, String>?> = _notice

    /** Doğrulanmamış komut yolları (özel yayın kanalı, klima veritabanına yazma): varsayılan kapalı */
    val experimental: Boolean get() = runCatching { com.arabaos.launcher.data.Prefs.getBool("exp_cmd", false) }.getOrDefault(false)
    fun setExperimental(on: Boolean) { com.arabaos.launcher.data.Prefs.putBool("exp_cmd", on) }

    /** Bagaj ve koltuk ısıtma/soğutma: ekran açmadan doğrudan komut. Kapatılırsa aracın kendi ekranı kullanılır. */
    val direct: Boolean get() = runCatching { com.arabaos.launcher.data.Prefs.getBool("direct_cmd", true) }.getOrDefault(true)
    fun setDirect(on: Boolean) { com.arabaos.launcher.data.Prefs.putBool("direct_cmd", on) }
    private val scope = kotlinx.coroutines.MainScope()

    /** Bagaj: ayar uygulaması uyandırılır, park koşulu gönderimden hemen önce yeniden bakılır. Sonuç okunamadığı için "açıldı" denmez. */
    private fun trunkDirect(c: Context, cmd: CarCommand) {
        say("${cmd.label()}: gönderiliyor")
        scope.launch {
            val wait = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Tianci.wake(c) }
            kotlinx.coroutines.delay(wait)
            say(when {
                !parked() -> "Bagaj komutu gönderilmedi: araç artık park hâlinde görünmüyor"
                Tianci.trunk(c, cmd == CarCommand.TrunkOpen) -> "${cmd.label()}: komut gönderildi, bagajı kontrol edin"
                else -> "${cmd.label()}: komut gönderilemedi"
            })
        }
    }

    private fun seatDirect(c: Context, cmd: CarCommand.Seat) {
        scope.launch {
            var ok = true
            SeatAssist.plan(cmd.driver, cmd.heat, cmd.level > 0).forEachIndexed { i, p ->
                if (i > 0) kotlinx.coroutines.delay(SeatAssist.GAP_MS)
                if (!parked()) { say("Koltuk komutu durduruldu: park koşulu doğrulanamadı"); return@launch }
                ok = SeatAssist.send(c, p) && ok
            }
            say(if (ok) "${cmd.label()}: komut gönderildi, koltuğu kontrol edin" else "${cmd.label()}: komut gönderilemedi")
        }
    }

    fun say(msg: String) { _notice.value = System.currentTimeMillis() to msg }

    /** Son komut sonuçları (teşhis ekranında): "basıldı", "bulunamadı", "gönderilemedi" olduğu gibi yazılır */
    private val _history = MutableStateFlow<List<String>>(emptyList())
    val history: StateFlow<List<String>> = _history
    init {
        kotlinx.coroutines.MainScope().launch {
            _notice.collect { n -> if (n != null) _history.value = (listOf(java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale("tr")).format(java.util.Date(n.first)) + " " + n.second) + _history.value).take(15) }
        }
    }

    /**
     * Bagaj ve koltuk için park koşulu: vites P (son 10 sn'de okunmuş) ve hız 0. Engel varsa nedeni döner, yoksa null.
     * Araç kendini "Toy Vehicle" diye tanıtıyorsa yalnızca üreticinin kendi vites verisi kabul edilir; standart veri orada hep P'dir.
     */
    fun parkBlock(): String? {
        val v = VehicleRepo.state.value
        val status = VehicleRepo.dataStatus(v)
        val gear = if (VehicleRepo.simulated(v)) GearMap.maker() else v.gear.takeIf { status == com.arabaos.launcher.telemetry.DataStatus.LIVE }
        val age = android.os.SystemClock.elapsedRealtime() - v.readAt
        val speed = v.speedKmh.takeIf { status == com.arabaos.launcher.telemetry.DataStatus.LIVE }
        return ParkRule.block(v.status == "ok" && age in 0L..10_000L, gear, speed, com.arabaos.launcher.drive.SpeedRepo.state.value.kmh)
    }
    private fun parked() = parkBlock() == null

    /** 0.9.23: kullanıcının onayıyla komutlar açık (bagaj yalnızca dururken). Kapı kilidi ve cam komutu yok. */
    const val CONTROLS_ENABLED = true

    fun send(context: Context, cmd: CarCommand): Boolean {
        context0 = context.applicationContext
        if (!CONTROLS_ENABLED) {
            _notice.value = System.currentTimeMillis() to "${cmd.label()}: bu teşhis sürümünde araç komutları kapalı (yalnızca okuma)"
            return false
        }
        // Bagaj: aracın ayar uygulamasına doğrudan komut (ekran açmadan)
        if (cmd == CarCommand.TrunkOpen || cmd == CarCommand.TrunkClose) {
            parkBlock()?.let { why ->
                say("Bagaj yalnızca park hâlinde (hız 0, vites P) çalışır: $why")
                return false
            }
            if (direct && Tianci.installed(context)) { trunkDirect(context.applicationContext, cmd); return true }
            // Doğrudan komut kapalıysa: üreticinin kendi ayar ekranındaki bagaj düğmesi (aşağıdaki ekran-düğme planı)
        }
        if (cmd is CarCommand.Seat && direct && SeatAssist.installed(context)) {
            parkBlock()?.let { why -> say("Koltuk komutu yalnızca doğrulanmış park hâlinde: $why"); return false }
            seatDirect(context.applicationContext, cmd); return true
        }
        if (ClimateCheck.handles(cmd)) return climate(context, cmd)
        clickPlan(cmd)?.let { (open, labels) ->
            return ClickHelper.press(context, cmd.label(), open, labels, onState = if (cmd == CarCommand.Outlet220V) { st -> outlet.value = st } else null)
        }
        return openVendor(context, cmd)
    }

    /**
     * Klima: önce aracın verisi okunur; istenen durum zaten varsa dokunulmaz. Aracın kendi klima ekranındaki düğmeye basılır,
     * sonra veri yeniden okunur ve gerçekten ne değiştiği söylenir.
     */
    private fun climate(context: Context, cmd: CarCommand): Boolean {
        val c = context.applicationContext
        com.arabaos.launcher.settings.SkyUi.climatePane = false
        com.arabaos.launcher.embed.Embed.close(com.arabaos.launcher.embed.Embed.CLIMATE)
        checking?.cancel()
        checking = scope.launch {
            val before = readClimate(c)
            ClimateCheck.already(cmd, before)?.let { say("${cmd.label()}: $it"); return@launch }
            val open = hvac(); val labels = ClimateCheck.labels(cmd, before)
            // Sıcaklık, buğu ve iç/dış hava eskiden yalnızca klima ekranını açardı; yardımcı kapalıysa yine öyle
            val onlyIfHelper = cmd is CarCommand.TempStep || cmd == CarCommand.FrontDefrost || cmd == CarCommand.RearDefrost || cmd == CarCommand.FreshAir
            if (open != null && labels != null && !(onlyIfHelper && (experimental || !ClickHelper.enabled)))
                ClickHelper.press(c, cmd.label(), open, labels, onPressed = { checking = scope.launch { say("${cmd.label()}: " + result(c, cmd, before)) } })
            else if (!writeClimate(c, cmd)) openVendor(c, cmd)
        }
        return true
    }
    private var checking: kotlinx.coroutines.Job? = null
    private suspend fun readClimate(c: Context) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ClimateRepo.now(c) }
    /** İstenen değişiklik görülene kadar, en çok 6 sn */
    private suspend fun result(c: Context, cmd: CarCommand, before: ClimateRepo.Climate?): String {
        var after: ClimateRepo.Climate? = null
        for (i in 1..12) {
            kotlinx.coroutines.delay(500)
            after = readClimate(c) ?: after
            val b = after
            if (before != null && b != null && ClimateCheck.done(cmd, before, b) == true) break
        }
        return ClimateCheck.verdict(cmd, before, after)
    }

    private fun writeClimate(context: Context, cmd: CarCommand): Boolean {
        // Aracın klima veritabanına yazmayı dene (aracın ayar uygulaması da bu yolu kullanıyor)
        if (experimental) hvacValues(cmd)?.let { v ->
            // Tarama: her ayarın kendi adresi var (…/airconditioner/temperature gibi). Önce oraya yaz,
            // olmazsa "value" adıyla, en son tüm tabloya.
            val field = v.keySet().first()
            val fieldUri = android.net.Uri.withAppendedPath(HVAC_URI, field)
            val valueOnly = android.content.ContentValues().apply {
                when (val x = v.get(field)) { is Float -> put("value", x); is Int -> put("value", x); else -> put("value", x.toString()) }
            }
            // Klima uygulaması değişikliği kimin yazdığını "clsname" alanından okur; bu alan olmadan yazılan değer uygulanmıyor olabilir
            val named = android.content.ContentValues(v).apply { put("clsname", "com.coolwell.ai.skyhvac.SkyHvacActivity") }
            val tries = listOf(fieldUri to named, fieldUri to v, fieldUri to valueOnly, HVAC_URI to v)
            var ok: Result<Int> = Result.failure(IllegalStateException("denenmedi"))
            var how = ""
            for ((u, cv) in tries) {
                ok = runCatching { context.contentResolver.update(u, cv, null, null) }
                if ((ok.getOrNull() ?: 0) > 0) { how = u.lastPathSegment + "/" + cv.keySet().first(); break }
                android.util.Log.w("SkyView", "klima yazma denemesi: $u $cv", ok.exceptionOrNull())
            }
            if ((ok.getOrNull() ?: 0) > 0) {
                _notice.value = System.currentTimeMillis() to "${cmd.label()}: klimaya yazıldı ($how), aracın göstergesi de değişti mi?"
                return true
            }
            android.util.Log.w("SkyView", "klima yazılamadı", ok.exceptionOrNull())
        }
        return false
    }

    private fun openVendor(context: Context, cmd: CarCommand): Boolean {
        if (!connected) {
            // Önce aracın ayar uygulamasında ilgili sayfayı doğrudan açmayı dene (taramada bulunan eylemler)
            pageAction(cmd)?.let { act ->
                val i = android.content.Intent(act).setPackage("com.skyworth.car.aisettings").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                if (runCatching { context.startActivity(i) }.isSuccess) {
                    _notice.value = System.currentTimeMillis() to "${cmd.label()}: aracın ayarlarında ilgili sayfa açıldı"
                    return true
                }
            }
            // Doğrudan komut yolu bulunana kadar: aracın kendi ilgili ekranını aç
            val (pkg, screen) = vendorScreen(cmd)
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null && runCatching {
                    context.startActivity(launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }.isSuccess) {
                _notice.value = System.currentTimeMillis() to "${cmd.label()}: aracın kendi $screen ekranı açıldı"
                return true
            }
            _notice.value = System.currentTimeMillis() to "${cmd.label()}: araç bağlantısı yok, komut gönderilmedi"
            return false
        }
        return false
    }

    /**
     * Koltuk konumu: SkyView koltuğa kendisi komut göndermez. Aracın kendi koltuk uygulaması SkyView'un içinde açılır,
     * düğmelerine parmakla basılı tutulur. İçeride açılamıyorsa aynı uygulama tam ekran açılır.
     */
    fun openSeat(context: Context): Boolean {
        parkBlock()?.let { why -> say("Koltuk ayarı yalnızca park hâlinde (hız 0, vites P) açılır: $why"); return false }
        if (!SeatAssist.installed(context)) { say("Aracın koltuk uygulaması bulunamadı"); return false }
        if (com.arabaos.launcher.embed.Embed.usable(context)) { com.arabaos.launcher.settings.SkyUi.seatPane = true; return true }
        return openSeatFull(context)
    }
    /** Aracın kendi klima uygulaması SkyView'un içinde; olmazsa tam ekran */
    fun openClimate(context: Context): Boolean {
        context0 = context.applicationContext
        if (hvac() == null) { say("Aracın klima uygulaması bulunamadı"); return false }
        if (com.arabaos.launcher.embed.Embed.usable(context)) { com.arabaos.launcher.settings.SkyUi.climatePane = true; return true }
        return openClimateFull(context)
    }
    fun openClimateFull(context: Context): Boolean {
        val ok = com.arabaos.launcher.apps.AppRepo.launch(context, HVAC)
        say(if (ok) "Aracın kendi klima ekranı açıldı" else "Aracın klima ekranı açılamadı")
        return ok
    }
    fun openSeatFull(context: Context): Boolean {
        val ok = com.arabaos.launcher.apps.AppRepo.launch(context, SeatAssist.PKG)
        say(if (ok) "Aracın kendi koltuk ekranı açıldı" else "Aracın koltuk ekranı açılamadı")
        return ok
    }

    private val HVAC_URI = android.net.Uri.parse("content://com.coolwell.ai.skyhvac.database/airconditioner")

    /** Klima komutunu veritabanı değerlerine çevirir (güncel değer ClimateRepo'dan) */
    private fun hvacValues(cmd: CarCommand): android.content.ContentValues? {
        val c = ClimateRepo.state.value ?: return null
        val v = android.content.ContentValues()
        when (cmd) {
            is CarCommand.TempStep -> {
                val t = ((c.setTemp ?: 24f) + if (cmd.up) 0.5f else -0.5f).coerceIn(16f, 32f)
                v.put("temperature", t)
            }
            is CarCommand.FanStep -> v.put("windlevel", ((c.fan ?: 0) + if (cmd.up) 1 else -1).coerceIn(0, 7))
            is CarCommand.AcPower -> v.put("power", if (cmd.on) 1 else 0)
            CarCommand.ClimateAllOff -> { v.put("power", 0); v.put("compressor", 0); v.put("windlevel", 0); v.put("frontdefrosting", 0); v.put("reardefrosting", 0); v.put("auto", 0) }
            CarCommand.FrontDefrost -> v.put("frontdefrosting", if (c.frontDefrost) 0 else 1)
            CarCommand.RearDefrost -> v.put("reardefrosting", if (c.rearDefrost) 0 else 1)
            else -> return null
        }
        return v
    }

    /** Aracın kendi ekranında basılacak düğme: hangi ekran açılır, düğmenin olası yazıları */
    private fun clickPlan(cmd: CarCommand): Pair<android.content.Intent, List<String>>? {
        fun settings(a: String) = android.content.Intent("com.skyworth.car.aisettings.action.$a").setPackage("com.skyworth.car.aisettings")
        return when (cmd) {
            CarCommand.TrunkOpen, CarCommand.TrunkClose -> settings("CONVENIENCE") to
                listOf(".*bagaj.*", ".*arka kap.*", ".*tailgate.*", ".*trunk.*", ".*后备箱.*", ".*尾门.*")
            is CarCommand.Regen -> settings("MODE") to when (cmd.level) {
                0 -> listOf("kapalı", "kapat", "off", "yok", "关闭", "无")
                25, 50 -> listOf("düşük", "hafif", "zayıf", "low", "weak", "弱", "低")
                75 -> listOf("orta", "standart", "normal", "medium", "standard", "中", "标准")
                else -> listOf("yüksek", "güçlü", "high", "strong", "强", "高")
            }
            // 220 V priz: aracın kendi ana ekranındaki priz düğmesine basılır; durum düğmeden okunur
            CarCommand.Outlet220V -> (vendorHome() ?: return null) to
                listOf(".*220.*", ".*priz.*", ".*deşarj.*", ".*v2l.*", ".*discharge.*", ".*outlet.*", ".*外放电.*", ".*对外放电.*", ".*放电.*", ".*插座.*")
            else -> null
        }
    }

    /** Aracın kendi 220 V priz durumu: düğmeden okunduysa true/false, bilinmiyorsa null (yeşil yalnızca gerçekten açıksa) */
    val outlet = kotlinx.coroutines.flow.MutableStateFlow<Boolean?>(null)

    /** Aracın orijinal ana ekranı (SkyView dışındaki ana ekran uygulaması) */
    private fun vendorHome(): android.content.Intent? {
        val c = context0 ?: return null
        val home = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME)
        val ri = c.packageManager.queryIntentActivities(home, 0).firstOrNull { it.activityInfo.packageName != c.packageName && !it.activityInfo.packageName.contains("fallback") && !it.activityInfo.packageName.contains("settings") }
            ?: return null
        return android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME)
            .setClassName(ri.activityInfo.packageName, ri.activityInfo.name)
    }
    const val HVAC = "com.coolwell.ai.skyhvac"
    @Volatile private var context0: Context? = null
    private fun hvac() = context0?.packageManager?.getLaunchIntentForPackage(HVAC)

    private fun pageAction(cmd: CarCommand): String? = when (cmd) {
        CarCommand.TrunkOpen, CarCommand.TrunkClose -> "com.skyworth.car.aisettings.action.CONVENIENCE"
        is CarCommand.Regen -> "com.skyworth.car.aisettings.action.MODE"
        else -> null
    }

    private val RECOVERY = android.net.Uri.parse("content://com.skyworth.car.aisettings.vehiclecontrol.database/recovery")

    /** Rejen: aracın enerji geri kazanım tablosuna yaz (ilk veri sütununa seviye sırası 0..4) */
    private fun writeRegen(context: Context, level: Int): Boolean = runCatching {
        val col = context.contentResolver.query(RECOVERY, null, null, null, null)?.use { c ->
            (0 until c.columnCount).map { c.getColumnName(it) }.firstOrNull { it != "_id" }
        } ?: return false
        val idx = listOf(0, 25, 50, 75, 100).indexOf(level).coerceAtLeast(0)
        val n = context.contentResolver.update(RECOVERY, android.content.ContentValues().apply { put(col, idx) }, null, null)
        if (n > 0) _notice.value = System.currentTimeMillis() to "Rejen: araç tablosuna yazıldı ($col=$idx), göstergede değişti mi?"
        n > 0
    }.getOrDefault(false)

    /** Komuta göre aracın hangi uygulaması açılır (Tarama 1 sonucuna göre) */
    private fun vendorScreen(cmd: CarCommand): Pair<String, String> = when (cmd) {
        is CarCommand.AcPower, CarCommand.ClimateAllOff, is CarCommand.TempStep, is CarCommand.FanStep,
        CarCommand.FreshAir, CarCommand.FrontDefrost, CarCommand.RearDefrost -> "com.coolwell.ai.skyhvac" to "klima"
        is CarCommand.Seat -> "com.skycar.airseatassistor" to "koltuk"
        else -> "com.skyworth.car.aisettings" to "araç ayarları"
    }
}
