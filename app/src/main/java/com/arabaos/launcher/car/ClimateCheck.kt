package com.arabaos.launcher.car

/** Klima komutunun sonucunu, aracın klima verisinin önceki ve sonraki hâlini karşılaştırarak söyler. Saf fonksiyonlar, test edilir. */
object ClimateCheck {
    fun handles(cmd: CarCommand) = when (cmd) {
        is CarCommand.AcPower, CarCommand.ClimateAllOff, is CarCommand.TempStep, is CarCommand.FanStep,
        CarCommand.FreshAir, CarCommand.FrontDefrost, CarCommand.RearDefrost -> true
        else -> false
    }

    /** İstenen durum zaten varsa düğmeye basılmaz: aynı düğme aç/kapat olduğu için tam tersini yapabilir */
    fun already(cmd: CarCommand, c: ClimateRepo.Climate?): String? = when {
        c == null -> null
        cmd is CarCommand.AcPower && cmd.on && c.power && c.compressor -> "klima ve A/C zaten açık"
        (cmd == CarCommand.ClimateAllOff || cmd is CarCommand.AcPower && !cmd.on) && !c.power -> "klima zaten kapalı"
        else -> null
    }

    /** İstenen değişiklik araç verisinde görüldü mü. Verisi okunamayan komutta (iç/dış hava) null. */
    fun done(cmd: CarCommand, a: ClimateRepo.Climate, b: ClimateRepo.Climate): Boolean? = when (cmd) {
        is CarCommand.AcPower -> if (cmd.on) b.power && (!a.power || b.compressor) else !b.power
        CarCommand.ClimateAllOff -> !b.power
        is CarCommand.TempStep -> step(a.setTemp, b.setTemp, cmd.up)
        is CarCommand.FanStep -> step(a.fan?.toFloat(), b.fan?.toFloat(), cmd.up)
        CarCommand.FrontDefrost -> a.frontDefrost != b.frontDefrost
        CarCommand.RearDefrost -> a.rearDefrost != b.rearDefrost
        else -> null
    }
    private fun step(a: Float?, b: Float?, up: Boolean): Boolean? = if (a == null || b == null) null else if (up) b > a else b < a

    /** Ayarlardaki farklar, "fan 2 → 3" gibi. Kabin ve dış sıcaklık komutla ilgisiz değiştiği için sayılmaz. */
    fun changes(a: ClimateRepo.Climate, b: ClimateRepo.Climate): List<String> = buildList {
        fun on(name: String, x: Boolean, y: Boolean) { if (x != y) add("$name ${if (y) "açıldı" else "kapandı"}") }
        on("klima", a.power, b.power); on("A/C", a.compressor, b.compressor); on("otomatik", a.auto, b.auto)
        if (a.setTemp != b.setTemp && b.setTemp != null) add("sıcaklık ${num(a.setTemp)} yerine ${num(b.setTemp)}")
        if (a.fan != b.fan && b.fan != null) add("fan ${a.fan ?: "?"} yerine ${b.fan}")
        on("ön buğu", a.frontDefrost, b.frontDefrost); on("arka cam ısıtma", a.rearDefrost, b.rearDefrost)
    }
    private fun num(v: Float?) = v?.let { String.format(java.util.Locale.US, "%.1f°", it) } ?: "?"

    /** Düğmeye basıldıktan sonra ekrana yazılacak sonuç */
    fun verdict(cmd: CarCommand, a: ClimateRepo.Climate?, b: ClimateRepo.Climate?): String {
        if (a == null || b == null) return "düğmeye basıldı, aracın klima verisi okunamadığı için sonuç bilinmiyor"
        val diff = changes(a, b).joinToString(", ")
        return when (done(cmd, a, b)) {
            true -> "araç verisinde görüldü" + if (diff.isEmpty()) "" else " ($diff)"
            false -> if (diff.isEmpty()) "düğmeye basıldı ama araç verisi değişmedi" else "istenen değişmedi, başka ayar değişti ($diff). Aracın klima ekranından kontrol edin"
            null -> "düğmeye basıldı, bu ayar araçtan okunamıyor" + if (diff.isEmpty()) "" else " (değişen: $diff)"
        }
    }

    /**
     * Aracın klima ekranında aranacak yazılar, öncelik sırasıyla. Güç ve A/C ayrı düğmelerdir: klima kapalıyken önce güç,
     * açık ama A/C kapalıyken önce A/C, kapatırken önce güç aranır. Yalnızca "+" ya da "-" yazan düğme kullanılmaz: sıcaklık da olabilir.
     */
    fun labels(cmd: CarCommand, c: ClimateRepo.Climate?): List<String>? = when (cmd) {
        is CarCommand.AcPower -> when {
            !cmd.on -> OFF
            c?.power == true -> AC + ON
            else -> ON + AC
        }
        CarCommand.ClimateAllOff -> OFF
        is CarCommand.FanStep -> if (cmd.up) listOf("fan ?\\+", "风量 ?\\+", "rüzgar ?\\+", ".*fan.*(artır|up|increase).*", ".*(风量|风速).*(加|增).*")
            else listOf("fan ?[-−]", "风量 ?[-−]", "rüzgar ?[-−]", ".*fan.*(azalt|down|decrease).*", ".*(风量|风速).*(减).*")
        is CarCommand.TempStep -> if (cmd.up) listOf("sıcaklık ?\\+", "温度 ?\\+", ".*(sıcaklı|temp).*(artır|up|increase).*", ".*温度.*(加|升|高).*")
            else listOf("sıcaklık ?[-−]", "温度 ?[-−]", ".*(sıcaklı|temp).*(azalt|down|decrease).*", ".*温度.*(减|降|低).*")
        CarCommand.FrontDefrost -> listOf("ön (cam )?(buğu|buz).*", "front.*(defrost|defog).*", "(前除霜|前挡除霜|前风挡除霜).*")
        CarCommand.RearDefrost -> listOf("arka (cam )?(buğu|buz|ısıt|rezistans).*", "rear.*(defrost|defog).*", "(后除霜|后挡除霜|后风挡除霜|后窗加热).*")
        CarCommand.FreshAir -> listOf("(iç|dış) hava.*", ".*sirkülasyon.*", ".*recirc.*", "fresh air", "(内循环|外循环|内外循环).*")
        else -> null
    }
    private val AC = listOf("a/c", "ac", "a/c on")
    private val ON = listOf("klimayı aç", "power", "güç", "on", "açık", "klima", "开启", "开", "空调")
    private val OFF = listOf("klimayı kapat", "off", "power", "güç", "kapat", "kapalı", "a/c off", "关闭", "关")
}
