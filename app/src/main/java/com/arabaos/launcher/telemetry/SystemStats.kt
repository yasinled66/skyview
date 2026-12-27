package com.arabaos.launcher.telemetry

/**
 * İşlemci yükü ve sıcaklığı. Android uygulamalara bu dosyaları kapattığı için aracın kendi ADB kabuğundan okunur
 * (yalnızca okuma). Burada yalnızca gelen metin çözülür.
 */
object SystemStats {
    const val CMD = "head -n1 /proc/stat; sleep 1; head -n1 /proc/stat; " +
        "for z in /sys/class/thermal/thermal_zone*; do echo \"T $(cat \$z/type 2>/dev/null) $(cat \$z/temp 2>/dev/null)\"; done"

    /** [cpuSensor] false: sıcaklık işlemci adlı bir sensörden değil, en sıcak sensörden */
    data class Cpu(val loadPercent: Int?, val tempC: Int?, val cpuSensor: Boolean)

    fun parse(text: String): Cpu {
        val lines = text.lines()
        val stat = lines.filter { it.startsWith("cpu ") }.mapNotNull { l ->
            val n = l.split(' ').drop(1).mapNotNull { it.toLongOrNull() }
            if (n.size < 5) null else n.take(8).sum() to (n[3] + n[4])
        }
        val load = if (stat.size < 2) null else {
            val total = stat[1].first - stat[0].first
            val idle = stat[1].second - stat[0].second
            if (total <= 0) null else ((total - idle) * 100 / total).toInt().coerceIn(0, 100)
        }
        val temps = lines.filter { it.startsWith("T ") }.mapNotNull { l ->
            val p = l.trim().split(' ').filter { it.isNotEmpty() }
            val raw = p.lastOrNull()?.toLongOrNull()
            if (p.size < 3 || raw == null) return@mapNotNull null
            // Birim araca göre değişir: binde bir, onda bir ya da düz derece
            val c = when { raw > 1000 -> raw / 1000; raw > 200 -> raw / 10; else -> raw }.toInt()
            if (c !in 10..130) null else p[1].lowercase() to c
        }.filter { "batt" !in it.first }
        val cpu = temps.filter { (type, _) -> listOf("cpu", "soc", "tsens").any { it in type } }
        return Cpu(load, (cpu.ifEmpty { temps }).maxOfOrNull { it.second }, cpu.isNotEmpty())
    }
}
