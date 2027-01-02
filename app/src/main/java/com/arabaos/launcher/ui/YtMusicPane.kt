package com.arabaos.launcher.ui

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arabaos.launcher.apps.AppRepo
import com.arabaos.launcher.media.MediaRepo
import com.arabaos.launcher.media.MusicWeb
import com.arabaos.launcher.net.SafeTime
import com.arabaos.launcher.settings.DashboardMode
import com.arabaos.launcher.settings.MediaSource
import com.arabaos.launcher.settings.SkyUi

/** Her "YT Music" dokunuşunda artar: oturumlu tarayıcı yeniden açılır */
private var asked by mutableIntStateOf(0)
/** "Burada devam et" hesaplı tarayıcı yerine içteki oynatıcıyı kullanır */
private var inAppOnly = false

/** Telefonda (Bluetooth) çalan şarkıyı araçtaki YouTube Music'te arar ve açar */
internal fun continueOnCar(context: android.content.Context, query: String, positionMs: Long, durationMs: Long) {
    cancelPendingSplit()
    SkyUi.saveSource(MediaSource.YTMUSIC)
    SkyUi.saveMode(DashboardMode.MULTIMEDIA)
    inAppOnly = true
    asked++
    // Arama sayfası görünür: şarkı kendiliğinden başlamazsa listeden dokunulabilir
    MediaNav.show(youtube = false, player = true)
    MusicWeb.continueSong(context, query, positionMs, durationMs)
}

/** Hesaplı görünümü açar; oturumlu tarayıcı varsa kendiliğinden gelir */
internal fun showAccount(video: Boolean) {
    inAppOnly = false
    asked++
    MediaNav.show(youtube = video, player = false)
    MediaNav.account = true
}

/** YT Music sekmesini açar; ekranın geri kalanı yerinde kalır. Oturum açılmış tarayıcı varsa listelerinizle o gelir, yoksa SkyView listeleri. */
internal fun openMusicPane(context: android.content.Context) {
    cancelPendingSplit()
    SkyUi.saveSource(MediaSource.YTMUSIC)
    SkyUi.saveMode(DashboardMode.MULTIMEDIA)
    // İçeride şarkı çalıyorsa kesilmez
    if (!MusicWeb.state.value.playing && MusicBrowser.signedIn(context) != null) { showAccount(false); return }
    inAppOnly = false
    asked++
    MediaNav.show(youtube = false, player = false)
    MusicWeb.start(context)
}

@Composable
internal fun YtMusicPane(modifier: Modifier) {
    val ctx = LocalContext.current
    val started by MusicWeb.started.collectAsStateWithLifecycle()
    val notice by MusicWeb.notice.collectAsStateWithLifecycle()
    val blocked = MusicWeb.state.collectAsStateWithLifecycle().value.blocked
    val locked = LocalDriveLock.current
    // Kullanıcı "YT Music" kısayoluna başka bir müzik uygulaması seçtiyse o açılır
    val revision = Shortcut.revision.intValue
    val musicApp = remember(revision) { Shortcut.MUSIC.chosen(ctx)?.packageName?.takeIf { isInstalled(ctx, it) } ?: AppRepo.YT_MUSIC }
    val installed = remember(musicApp) { isInstalled(ctx, musicApp) }
    var picking by remember { mutableStateOf(false) }
    if (picking) AppPickerDialog(onPick = { Shortcut.MUSIC.bind(ctx, it); picking = false }, onDismiss = { picking = false })
    val browser = remember(revision, started) { MusicBrowser.find(ctx) }
    var signed by remember(browser) { mutableStateOf(browser != null && MusicBrowser.usedBy(browser)) }
    var web by remember(asked) { mutableStateOf(!inAppOnly && MusicBrowser.signedIn(ctx) != null) }
    LaunchedEffect(web) { if (web) MusicWeb.stop() }
    if (web && browser != null && !locked) {
        EmbedPane(com.arabaos.launcher.embed.Embed.MUSIC, com.arabaos.launcher.embed.Embed.WEB + browser, modifier) { web = false }
        return
    }
    if (web && browser != null) {
        Box(modifier, contentAlignment = Alignment.Center) { Text("Müzik çalmaya devam eder.\nŞarkı seçmek için aracı durdurun.", fontSize = 18.sp) }
        return
    }
    var native by remember { mutableStateOf(false) }
    if (native && installed) {
        EmbedPane(com.arabaos.launcher.embed.Embed.MUSIC, musicApp, modifier) { native = false }
        return
    }
    Column(modifier.skyCard(20.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("YouTube Music", fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 8.dp))
            if (started && !locked) {
                TextButton(onClick = { MusicWeb.back() }) { Text("Geri") }
                TextButton(onClick = { MusicWeb.reload() }) { Text("Yenile") }
                TextButton(onClick = { MusicWeb.stop() }) { Text("Kapat") }
            }
            // Google, uygulama içi sayfada oturum açtırmaz; gerçek tarayıcıda açtırır ve oturum orada kalır
            if (!locked) FilledTonalButton(onClick = {
                MusicWeb.pause()
                when {
                    browser == null -> installRequest.value = com.arabaos.launcher.update.CompanionApp.OPERA
                    signed && com.arabaos.launcher.embed.Embed.usable(ctx) -> web = true
                    else -> {
                        if (MusicBrowser.open(ctx)) { MusicBrowser.markUsed(browser); signed = true }
                        else android.widget.Toast.makeText(ctx, "Tarayıcı açılamadı; oturum doğrulanmadı.", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            }) { Text(if (signed && browser != null) "Hesabımla aç" else "Oturum aç", maxLines = 1) }
            if (!locked) FilledTonalButton(onClick = {
                if (installed) MusicWeb.pause()
                if (installed && com.arabaos.launcher.embed.Embed.usable(ctx)) native = true else openYouTubeMusic(ctx)
            }) { Text(if (installed) "Uygulamayı aç" else "Uygulamayı kur", maxLines = 1) }
        }
        if (!locked) TextButton(onClick = { picking = true }) { Text("Müzik servisi seç (Spotify, Muud, Yandex veya diğer kurulu uygulamalar)", maxLines = 1, overflow = TextOverflow.Ellipsis) }
        notice?.let { Text(it, fontSize = 14.sp, color = SkyDanger, modifier = Modifier.padding(horizontal = 8.dp)) }
        if (notice != null && SafeTime.systemWrong()) ClockFixOffer()
        when {
            // Sürüşte liste ve arama kapalıdır; müzik ve soldaki büyük düğmeler çalışır
            started && locked -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text((if (blocked) "Bu şarkı çalmıyor." else "Müzik çalmaya devam eder.") + "\nŞarkı seçmek için aracı durdurun.", fontSize = 18.sp)
            }
            started -> AndroidView(
                factory = { c -> FrameLayout(c) },
                update = { box -> MusicWeb.start(box.context); if (box.childCount == 0) MusicWeb.attach()?.let { box.addView(it, ViewGroup.LayoutParams(-1, -1)) } },
                onRelease = { box -> if (box.childCount > 0) MusicWeb.detach(box.context) },
                modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(14.dp)),
            )
            else -> {
                FilledTonalButton(enabled = !locked, onClick = { MusicWeb.start(ctx) }, modifier = Modifier.fillMaxWidth().height(64.dp)) { Text("YouTube Music'i burada aç", fontSize = 18.sp) }
                val pm = ctx.packageManager
                fun version(p: String) = runCatching { pm.getPackageInfo(p, 0).versionName }.getOrNull()
                InfoLine("Araç tarihi", if (SafeTime.systemWrong()) "yanlış (müzik bağlanamaz)" else "doğru")
                InfoLine("Web oynatıcısı", remember { runCatching { android.webkit.WebView.getCurrentWebViewPackage()?.versionName }.getOrNull() } ?: "bulunamadı")
                InfoLine("YouTube Music uygulaması", remember { version(AppRepo.YT_MUSIC) } ?: "yüklü değil")
                InfoLine("Google Play Hizmetleri", remember { version("com.google.android.gms") } ?: "yok (uygulama çalışmayabilir)")
                InfoLine("Uygulamayı içeride gösterme", com.arabaos.launcher.embed.Embed.let { if (it.declared(ctx)) "araç destekliyor" else if (it.usable(ctx)) "denenmedi (Uygulamayı aç'a dokunun)" else "araç izin vermedi" })
                MusicWeb.pageError?.let { InfoLine("Son sayfa hatası", it) }
                InfoLine("Seçili müzik uygulaması", remember(revision) { Shortcut.MUSIC.appLabel(ctx) } ?: "YouTube Music")
                if (!locked) TextButton(onClick = { picking = true }) { Text("Başka müzik uygulaması seç") }
                InfoLine("Bildirim erişimi", if (MediaRepo.hasPermission(ctx)) "verildi" else "verilmedi (uygulamanın şarkı adı görünmez)")
                InfoLine("Oturum için tarayıcı", remember(browser) { browser?.let { version(it) } } ?: "yok (Oturum aç'a dokununca Opera kurulur)")
                if (!locked && !isInstalled(ctx, "com.opera.browser")) FilledTonalButton(onClick = { installRequest.value = com.arabaos.launcher.update.CompanionApp.OPERA }) { Text("Opera kur") }
                if (signed && browser != null && !locked) TextButton(onClick = { MusicBrowser.open(ctx) }) { Text("Oturum sayfasını tam ekran aç") }
                Text("Kendi listeleriniz için: Oturum aç'a dokunun, açılan tarayıcıda Google hesabınızla girin, SkyView'a dönüp Hesabımla aç'a dokunun. Oturum açmadan da buradan dinlenir; reklam çıkabilir.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
