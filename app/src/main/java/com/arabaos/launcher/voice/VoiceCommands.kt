package com.arabaos.launcher.voice

import android.content.Context
import com.arabaos.launcher.apps.AppRepo
import com.arabaos.launcher.car.label
import com.arabaos.launcher.drive.SpeedRepo
import com.arabaos.launcher.media.MediaRepo
import com.arabaos.launcher.radio.RadioPlayer
import com.arabaos.launcher.ui.Tab
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Duyulan cümleyi komuta çevirir ve çalıştırır. Dönen metin ekranda gösterilir ve sesli okunur.
 * Yeni komut eklemek için aşağıdaki `when` listesine bir satır eklemek yeterli.
 */
object VoiceCommands {
    private val TR = Locale("tr", "TR")
    private val YOUTUBE = arrayOf("youtube", "yutup", "yu tüp", "you tube", "yutub")
    private val SPOTIFY = arrayOf("spotify", "spotifay", "spotifi", "spot")

    fun handle(context: Context, heard: String, openTab: (Tab) -> Unit): String {
        val t = heard.lowercase(TR)
        val words = t.split(' ').toSet()
        fun has(vararg keys: String) = keys.any { t.contains(it) }
        fun word(vararg keys: String) = keys.any { it in words }
        fun media(action: () -> String): String = when {
            // Radyo çalıyorsa durdur/devam komutları radyoya gider
            RadioPlayer.isPlaying() && has("durdur", "duraklat", "sustur", "sessiz", "dur") -> { RadioPlayer.toggle(); "Radyo durduruldu" }
            !MediaRepo.hasPermission(context) -> "Önce müzik iznini verin"
            !MediaRepo.isConnected() -> "Çalan müzik yok"
            else -> action()
        }

        return when {
            // Navigasyon: "eve git", "işe git", "<yer>e git"
            has("eve git", "eve götür", "evime", "ev adres") -> goFav(context, "Ev", openTab)
            has("işe git", "işe götür", "iş yerine", "işyerine") -> goFav(context, "İş 1", openTab)
            (has(" git", " götür", "gidelim", "yol tarifi") && t.length > 5) -> goPlace(context, t, openTab)

            // Araç ve trafik bilgisi (yalnızca okunan gerçek değerler; okunamıyorsa söylenir)
            has("şarj", "batarya", "pil") -> chargeReply()
            has("menzil", "kaç kilometre gider", "ne kadar gider") -> rangeReply()
            has("trafik") -> com.arabaos.launcher.ui.YandexNav.trafficReply()

            // Klima
            has("sıcaklığı artır", "sıcaklık artır", "ısıt", "sıcaklığı yükselt", "daha sıcak") -> car(context, com.arabaos.launcher.car.CarCommand.TempStep(true))
            has("sıcaklığı azalt", "sıcaklık azalt", "soğut", "sıcaklığı düşür", "daha soğuk") -> car(context, com.arabaos.launcher.car.CarCommand.TempStep(false))
            has("fanı artır", "fan artır", "fanı aç", "üfle") -> car(context, com.arabaos.launcher.car.CarCommand.FanStep(true))
            has("fanı azalt", "fan azalt", "fanı kıs") -> car(context, com.arabaos.launcher.car.CarCommand.FanStep(false))
            has("klimayı kapat", "klima kapat") -> car(context, com.arabaos.launcher.car.CarCommand.ClimateAllOff)
            has("klimayı aç", "klima aç") -> car(context, com.arabaos.launcher.car.CarCommand.AcPower(true))

            // Radyo
            has("radyoyu kapat", "radyo kapat") -> { RadioPlayer.stop(); "Radyo kapatıldı" }
            has("radyo aç", "radyoyu aç", "radyo çal", "radyo dinle") -> radioOn(context, openTab)

            // Müzik kontrolü (önce bunlar: "müziği durdur" içinde "müzik" de geçiyor)
            has("sonraki", "ileri", "atla") || word("geç") -> media { MediaRepo.next(); "Sonraki parça" }
            has("önceki") || word("geri") -> media { MediaRepo.previous(); "Önceki parça" }
            has("durdur", "duraklat", "sustur", "sessiz") || word("dur") -> media { MediaRepo.pause(); "Müzik durduruldu" }

            // Uygulama açma
            has(*YOUTUBE) -> { openTab(Tab.Music); com.arabaos.launcher.ui.openMusicPane(context); "YouTube Music açılıyor" }
            has(*SPOTIFY) -> if (AppRepo.launch(context, AppRepo.SPOTIFY)) "Spotify açılıyor" else "Spotify yüklü değil"

            has("devam", "oynat", "başlat", "müziği aç", "müzik aç", "müziği başlat") || word("çal") ->
                if (!MediaRepo.isConnected() && !RadioPlayer.isPlaying()) radioOn(context, openTab) else media { MediaRepo.play(); "Müzik çalıyor" }

            // Bilgi
            has("saat") -> "Saat " + java.time.LocalTime.ofInstant(java.time.Instant.ofEpochMilli(com.arabaos.launcher.net.SafeTime.displayNow()), java.time.ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm", TR))
            has("hız", "kaç gidiyorum") -> speedReply()

            // Ekranlar
            has("harita", "navigasyon") -> { openTab(Tab.Map); "Harita açıldı" }
            has("uygulama") -> { openTab(Tab.Apps); "Uygulamalar" }
            has("araç", "araba") -> { openTab(Tab.Car); "Araç ekranı" }
            has("müzik", "şarkı") -> { openTab(Tab.Music); "Müzik ekranı" }
            has("radyo") -> { openTab(Tab.Radio); "Radyo" }
            has("ana sayfa", "anasayfa", "ana ekran") -> { openTab(Tab.Map); "Ana sayfa" }

            else -> "Bu komutu henüz bilmiyorum"
        }
    }

    private val bg = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)

    private fun car(context: Context, cmd: com.arabaos.launcher.car.CarCommand): String {
        // Sonuç burada bilinmez; araç verisinden okununca ekrana yazılır
        com.arabaos.launcher.car.CarBridge.send(context, cmd)
        return cmd.label() + " deneniyor, sonuç ekranda"
    }

    private fun goFav(context: Context, label: String, openTab: (Tab) -> Unit): String {
        val f = com.arabaos.launcher.data.Favorites.list.value.firstOrNull { it.label == label }
            ?: return "$label adresi kayıtlı değil. Haritada yeri arayıp \"$label yap\"a basın"
        openTab(Tab.Map)
        if (com.arabaos.launcher.ui.openExternalRoute(context, f.name, f.lat, f.lon)) return "Harici navigasyon seçildi"
        com.arabaos.launcher.drive.Navigator.plan(f.name, f.lat, f.lon)
        return "${label} için rota hesaplanıyor"
    }

    /** "kadıköy'e git" gibi cümleden yer adını çıkarıp arar, ilk sonuca rota hesaplar */
    private fun goPlace(context: Context, t: String, openTab: (Tab) -> Unit): String {
        val raw = t.replace(Regex("\\b(bana|beni|lütfen|yol tarifi|ver|gidelim|götür|git)\\b"), " ").trim()
        val name = raw
            .replace(Regex("('|’)?(ye|ya|e|a|na|ne)\\s*$"), "").trim()
        if (name.length < 2) return "Nereye gideceğinizi anlayamadım"
        openTab(Tab.Map)
        bg.launch {
            val p = runCatching { com.arabaos.launcher.info.PlaceSearch.search(name).firstOrNull() }.getOrNull()
                ?: runCatching { if (raw != name) com.arabaos.launcher.info.PlaceSearch.search(raw).firstOrNull() else null }.getOrNull()
            if (p == null) Speaker.say("$name bulunamadı")
            else if (!com.arabaos.launcher.ui.openExternalRoute(context, p.name, p.lat, p.lon)) { com.arabaos.launcher.drive.Navigator.plan(p.name, p.lat, p.lon); Speaker.say(p.name.substringBefore(',') + " için rota hesaplandı") }
        }
        return "$name aranıyor"
    }

    private fun radioOn(context: Context, openTab: (Tab) -> Unit): String {
        val s = com.arabaos.launcher.radio.RadioPlayer.state.value.station ?: com.arabaos.launcher.radio.RadioRepo.favorites().firstOrNull()
        if (s == null) { openTab(Tab.Radio); return "Radyo ekranı açıldı, bir istasyon seçin" }
        RadioPlayer.play(context, s); return s.name + " çalıyor"
    }

    private fun chargeReply(): String {
        val v = com.arabaos.launcher.car.VehicleRepo.state.value
        notReal(v, "soc")?.let { return it }
        val soc = v.socPct ?: return "Batarya yüzdesi araçtan okunamıyor"
        val chg = when { (v.chargeKw ?: 0f) > 0.1f -> ", şarj oluyor"; v.chargePortConnected == true -> ", kablo takılı"; else -> "" }
        val r = v.rangeKm?.let { if (v.rangeEstimated) ", tahmini menzil yaklaşık $it kilometre" else ", menzil $it kilometre" } ?: ""
        return "Batarya yüzde $soc$chg$r"
    }

    /** Test ya da eski veri gerçek değer gibi söylenmez */
    private fun notReal(v: com.arabaos.launcher.car.VehicleRepo.Vehicle, field: String): String? = when (com.arabaos.launcher.car.VehicleRepo.statusOf(v, field)) {
        com.arabaos.launcher.telemetry.DataStatus.SIMULATED -> "Gelen veri test verisi, gerçek araç verisi değil"
        com.arabaos.launcher.telemetry.DataStatus.STALE -> "Araç verisi güncel değil"
        else -> null
    }

    private fun rangeReply(): String {
        val v = com.arabaos.launcher.car.VehicleRepo.state.value
        notReal(v, "range")?.let { return it }
        val r = v.rangeKm ?: return "Menzil araçtan okunamıyor"
        return if (v.rangeEstimated) "Tahmini menzil yaklaşık $r kilometre, araç menzili okunamadı" else "Menzil $r kilometre"
    }

    private fun speedReply(): String {
        val s = SpeedRepo.state.value
        val kmh = s.kmh ?: return "GPS sinyali yok"
        val limit = s.limit?.let { ", yol sınırı $it" } ?: ""
        return "Saatte $kmh kilometre$limit"
    }
}

/** Komut listesi: Müzik ekranındaki yardım kutusunda ve README'de gösterilir. */
val VOICE_HELP = listOf(
    "\"eve git\", \"işe git\", \"Kadıköy'e git\"",
    "\"sıcaklığı artır\" / \"azalt\", \"fanı artır\", \"klimayı kapat\"",
    "\"radyoyu aç\" / \"radyoyu kapat\"",
    "\"sonraki\" / \"önceki\"",
    "\"müziği durdur\" / \"devam et\"",
    "\"YouTube Music aç\" / \"Spotify aç\"",
    "\"haritayı aç\", \"radyo\", \"ana sayfa\", \"uygulamalar\"",
    "\"saat kaç\", \"hızım kaç\", \"şarjım kaç\", \"menzil ne\", \"trafik durumu\"",
    "\"Hey SkyView\" (Ayarlar'dan açılırsa)",
)
