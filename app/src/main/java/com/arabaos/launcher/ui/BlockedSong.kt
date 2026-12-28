package com.arabaos.launcher.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.arabaos.launcher.apps.AppRepo
import com.arabaos.launcher.media.MusicWeb
import com.arabaos.launcher.update.CompanionApp

/** YouTube'un oturum istediği şarkıyı, oturumun gerçekten açılabildiği yerde açar. Kısıt aşılmaz, hesap bilgisi görülmez. */
internal object BlockedSong {
    sealed interface Target {
        data class Browser(val pkg: String) : Target
        /** YouTube Music uygulaması */
        data object App : Target
        /** Açacak bir şey yok: mevcut tarayıcı kurulumu */
        data object Install : Target
    }

    /** used: kullanıcının oturum sayfasını açtığı tarayıcı. Video, müzik uygulamasına gönderilmez. */
    fun targets(installed: List<String>, used: String?, app: Boolean, video: Boolean): List<Target> = listOfNotNull(
        MusicBrowser.pick(installed, used)?.let { Target.Browser(it) },
        Target.App.takeIf { app && !video },
    ).ifEmpty { listOf(Target.Install) }

    fun url(id: String, video: Boolean) = (if (video) "https://www.youtube.com" else MusicWeb.HOME) + "/watch?v=" + id

    private fun intent(pkg: String, id: String, video: Boolean) =
        Intent(Intent.ACTION_VIEW, Uri.parse(url(id, video))).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun targets(c: Context, id: String, video: Boolean): List<Target> = targets(MusicBrowser.installed(c), MusicBrowser.used(),
        app = runCatching { c.packageManager.resolveActivity(intent(AppRepo.YT_MUSIC, id, video), 0) }.getOrNull() != null, video = video)

    fun label(c: Context, t: Target): String = when (t) {
        is Target.Browser -> runCatching { c.packageManager.run { getApplicationLabel(getApplicationInfo(t.pkg, 0)).toString() } }.getOrDefault("Tarayıcı") + " ile aç"
        Target.App -> "YouTube Music ile aç"
        Target.Install -> "Opera kur"
    }

    /** Şarkı başka yerde açıldıysa SkyView'daki yarım oynatıcı kapanır; açılamadıysa seçenekler yerinde kalır */
    fun open(c: Context, t: Target, id: String, video: Boolean): Boolean {
        val pkg = when (t) {
            is Target.Browser -> t.pkg
            Target.App -> AppRepo.YT_MUSIC
            Target.Install -> { installRequest.value = CompanionApp.OPERA; return true }
        }
        cancelPendingSplit()
        // Oturumun açık olduğu tarayıcı SkyView'dan ayrılmadan, panelin içinde açılır
        if (t is Target.Browser && MusicBrowser.signedIn(c) == pkg) return MusicBrowser.playInside(c, id, video)
        val ok = runCatching { c.startActivity(intent(pkg, id, video)) }.isSuccess
        if (ok && t is Target.Browser) MusicBrowser.markUsed(pkg)
        if (ok) close() else Toast.makeText(c, "Şarkı burada açılamadı. Diğer seçeneği deneyin.", Toast.LENGTH_LONG).show()
        return ok
    }

    fun full(c: Context, pkg: String, id: String, video: Boolean) { runCatching { c.startActivity(intent(pkg, id, video)) } }

    fun close() {
        MusicWeb.stop()
        MediaNav.player = false; MediaNav.nowPlaying = false; MediaNav.account = false
    }
}

/** Uyarının altındaki tek dokunuşluk seçenekler. Araç hareket hâlindeyken gösterilmez. */
@Composable
internal fun BlockedSongOffer(id: String) {
    val ctx = LocalContext.current
    val video = MusicWeb.videoOpen
    // Kurulumdan dönünce yeni tarayıcı ya da uygulama görünsün
    var visit by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { visit++; onPauseOrDispose { } }
    val targets = remember(id, video, visit) { BlockedSong.targets(ctx, id, video) }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        targets.forEach { t ->
            FilledTonalButton(onClick = { BlockedSong.open(ctx, t, id, video) }, modifier = Modifier.height(56.dp)) { Text(BlockedSong.label(ctx, t), fontSize = 17.sp, maxLines = 1) }
        }
        TextButton(onClick = { BlockedSong.close() }) { Text("Kapat", fontSize = 17.sp) }
    }
}
