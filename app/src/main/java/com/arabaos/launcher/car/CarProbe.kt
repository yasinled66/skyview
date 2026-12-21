package com.arabaos.launcher.car

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * Araç kontrolü (bagaj, klima, koltuk...) için ilk adım: aracın sistemi neye izin veriyor, onu öğrenmek.
 * Bu sınıf HİÇBİR araç komutu göndermez; sadece bilgi toplar.
 */
object CarProbe {
    data class Report(
        val lines: List<Pair<String, String>>,
        val carPackages: List<String>,
    )

    fun run(context: Context): Report {
        val pm = context.packageManager
        val automotive = pm.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE)
        val carApiClass = runCatching { Class.forName("android.car.Car") }.isSuccess

        val lines = listOf(
            "Üretici" to Build.MANUFACTURER,
            "Model" to Build.MODEL,
            "Cihaz" to Build.DEVICE,
            "Android sürümü" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "Sistem yapısı" to Build.DISPLAY,
            "Android Automotive mi?" to if (automotive) "EVET" else "Hayır",
            "Standart araç API'si (android.car)" to if (carApiClass) "Var" else "Yok",
        )

        val keywords = listOf("skywell", "skyworth", "car", "vehicle", "hvac", "automotive", "mcu")
        val carPackages = pm.getInstalledPackages(0)
            .map { it.packageName }
            .filter { p -> keywords.any { p.contains(it, ignoreCase = true) } }
            .sorted()

        return Report(lines, carPackages)
    }
}
