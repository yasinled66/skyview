package com.arabaos.launcher.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.arabaos.launcher.apps.AppRepo
import com.arabaos.launcher.net.SafeTime

private const val MUSIC_SITE = "https://music.youtube.com/"

// All shortcuts, including the voice command, share this order. Voice uses an app context.
internal fun openYouTubeMusic(context: Context, webOnly: Boolean = false): String {
    if (SafeTime.systemWrong()) {
        Toast.makeText(context, "Android tarihi yanlış. YouTube Music bağlanamazsa tarih ve saati düzeltin.", Toast.LENGTH_LONG).show()
    }
    if (!webOnly && runCatching { AppRepo.launch(context, AppRepo.YT_MUSIC) }.getOrDefault(false))
        return "YouTube Music açılıyor"

    val web = Intent(Intent.ACTION_VIEW, Uri.parse(MUSIC_SITE))
        .addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    // Target an actual browser for web mode, even if the music app handles its own links.
    val browser = runCatching {
        val generic = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org/")).addCategory(Intent.CATEGORY_BROWSABLE)
        val pm = context.packageManager
        val candidates = pm.queryIntentActivities(generic, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo.packageName }.filterNot { it == AppRepo.YT_MUSIC || it == context.packageName }
        val preferred = pm.resolveActivity(generic, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        candidates.firstOrNull { it == preferred } ?: candidates.firstOrNull()
    }.getOrNull()
    if (browser != null && runCatching { context.startActivity(web.setPackage(browser)) }.isSuccess)
        return "YouTube Music tarayıcıda açılıyor"
    if (!webOnly && runCatching { context.startActivity(web.setPackage(null)) }.isSuccess)
        return "YouTube Music bağlantısı açılıyor"
    if (runCatching { WebPlayerActivity.open(context, MUSIC_SITE) }.isSuccess) {
        return "Web oynatıcı açılıyor"
    }
    val message = "YouTube Music açılamadı. Bir tarayıcı veya YouTube Music yükleyin."
    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    return message
}
