package com.arabaos.launcher.apps

import android.content.Context
import android.content.Intent

object AppLauncher {
    fun isInstalled(context: Context, pkg: String): Boolean =
        runCatching { context.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)

    /** Uygulamayı açar. Yüklü değilse ya da Android açmayı reddederse false döner. */
    fun open(context: Context, pkg: String): Boolean = runCatching {
        val i = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    }.getOrDefault(false)

    /** Aracın orijinal radyo uygulaması. Paket adı araçta doğrulanmadığı için yüklü uygulamalardan adıyla aranır. */
    fun findRadio(context: Context): String? = runCatching {
        val pm = context.packageManager
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName }.distinct()
            .filter { it != context.packageName && isRadioPackage(it) }
            .maxByOrNull { if ("skyworth" in it) 2 else if ("car" in it) 1 else 0 }
    }.getOrNull()

    fun isRadioPackage(pkg: String): Boolean {
        val parts = pkg.lowercase().split('.', '_')
        return parts.any { it == "fm" || it == "tuner" || "radio" in it && "browser" !in it }
    }
}
