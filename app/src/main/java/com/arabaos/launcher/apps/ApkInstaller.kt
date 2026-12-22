package com.arabaos.launcher.apps

import android.content.Context
import android.net.Uri
import com.arabaos.launcher.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Kullanıcının seçtiği APK dosyası (USB bellek, İndirilenler). Kurmadan önce ne olduğu gösterilir; son onayı Android ister. */
object ApkInstaller {
    data class Apk(val file: File, val label: String, val packageName: String, val version: String, val permissions: List<String>, val replaces: Boolean)

    private val SENSITIVE = mapOf(
        "READ_SMS" to "SMS okuma", "RECEIVE_SMS" to "SMS alma", "SEND_SMS" to "SMS gönderme", "READ_CONTACTS" to "Rehber", "READ_CALL_LOG" to "Arama kayıtları",
        "CALL_PHONE" to "Arama yapma", "RECORD_AUDIO" to "Mikrofon", "CAMERA" to "Kamera", "ACCESS_FINE_LOCATION" to "Konum",
        "SYSTEM_ALERT_WINDOW" to "Diğer uygulamaların üstünde görünme", "REQUEST_INSTALL_PACKAGES" to "Başka program kurma",
    )

    fun sensitive(perms: List<String>): List<String> = perms.mapNotNull { SENSITIVE[it.removePrefix("android.permission.").takeIf { s -> s != it }] }.distinct()

    suspend fun read(context: Context, uri: Uri): Result<Apk> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "apk").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val f = File(dir, "secilen.apk")
            context.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
            val pm = context.packageManager
            val info = pm.getPackageArchiveInfo(f.path, android.content.pm.PackageManager.GET_PERMISSIONS)
            if (info == null) { f.delete(); error("Bu dosya kurulabilir bir APK değil") }
            val ai = info.applicationInfo?.apply { sourceDir = f.path; publicSourceDir = f.path }
            Apk(f, ai?.loadLabel(pm)?.toString() ?: info.packageName, info.packageName, info.versionName ?: "?",
                sensitive(info.requestedPermissions?.toList().orEmpty()), AppLauncher.isInstalled(context, info.packageName))
        }
    }

    suspend fun install(context: Context, apk: Apk) = Updater.installFile(context, apk.label, apk.file, apk.packageName)
}
