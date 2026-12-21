package com.arabaos.launcher.ui

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.media.MediaRepo
import com.arabaos.launcher.radio.RadioPlayer

/** Bluetooth/müzik uygulaması ya da SkyView radyosu çalıyor mu (kart gösterilsin mi) */
@Composable
fun miniPlayerActive(): Boolean {
    val now by MediaRepo.nowPlaying.collectAsStateWithLifecycle()
    val radio by RadioPlayer.state.collectAsStateWithLifecycle()
    return radio.station != null || now.isReal()
}

/** Gerçek bir parça mı: çalıyor ya da adı var; sesli asistan gibi boş oturumlar gösterilmez */
private fun com.arabaos.launcher.media.NowPlaying?.isReal(): Boolean {
    val n = this ?: return false
    if ("googlequicksearchbox" in n.sourcePackage || "assistant" in n.sourcePackage) return false
    return n.isPlaying || n.title != "Bilinmeyen parça"
}

/** Kaynak paket adından okunur bir ad: Bluetooth müzik, Spotify vb. */
private fun sourceName(pkg: String): Pair<String, Boolean> {
    val p = pkg.lowercase()
    val bt = "bt" in p.split('.') || "btmusic" in p || "bluetooth" in p || "a2dp" in p
    return when {
        bt -> "Bluetooth müzik" to true
        "spotify" in p -> "Spotify" to false
        "youtube" in p -> "YouTube Music" to false
        else -> pkg.substringAfterLast('.') to false
    }
}

/**
 * Sol paneldeki küçük "şu an çalıyor" kartı. Önce SkyView radyosu, yoksa Android'in müzik oturumu
 * (Bluetooth müzik, Spotify vb.). Değerler gerçek oturumdan okunur; çalan yoksa gösterilmez.
 */
@Composable
fun MiniPlayer(modifier: Modifier = Modifier) {
    val now by MediaRepo.nowPlaying.collectAsStateWithLifecycle()
    val radio by RadioPlayer.state.collectAsStateWithLifecycle()
    val rs = radio.station
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rs != null) {
            Art(null, Icons.Filled.Radio)
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(rs.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(radio.error ?: if (radio.buffering) "Bağlanıyor…" else if (radio.playing) "İnternet radyosu" else "Durdu",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Ctl(if (radio.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Çal/Duraklat") { RadioPlayer.toggle() }
            Ctl(Icons.Filled.Stop, "Durdur") { RadioPlayer.stop() }
        } else {
            val n = now?.takeIf { it.isReal() } ?: return@Row
            val (src, bt) = sourceName(n.sourcePackage)
            Art(n.art, if (bt) Icons.Filled.Bluetooth else Icons.Filled.MusicNote)
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(n.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOf(n.artist, src).filter { it.isNotBlank() }.joinToString(" · "),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Ctl(Icons.Filled.SkipPrevious, "Önceki") { MediaRepo.previous() }
            Ctl(if (n.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Çal/Duraklat") { MediaRepo.playPause() }
            Ctl(Icons.Filled.SkipNext, "Sonraki") { MediaRepo.next() }
        }
    }
}

/** Bildirim erişimi yoksa müzik göstergesi çalışmaz: küçük bir izin bağlantısı */
@Composable
fun MediaPermissionChip(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    if (MediaRepo.hasPermission(ctx)) return
    Text(
        "♫ Müzik göstergesi için izin ver", fontSize = 12.sp, color = SkyCyan,
        modifier = modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface)
            .clickable {
                runCatching {
                    ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }.padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun Art(art: android.graphics.Bitmap?, icon: ImageVector, size: Int = 52) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
        if (art != null) Image(art.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(icon, null, tint = SkyCyan, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun Ctl(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Icon(icon, desc, modifier = Modifier.size(50.dp).clip(RoundedCornerShape(25.dp)).clickable(onClick = onClick).padding(8.dp))
}

/**
 * Harita ekranındaki medya çubuğu (72 dp yüksek, en çok 640 dp geniş). Önce SkyView radyosu / USB, yoksa
 * Android'in müzik oturumu (Bluetooth, Spotify, YouTube Music, Yandex Music). Değerler gerçek oturumdan okunur.
 */
@Composable
fun MediaCard(modifier: Modifier = Modifier, onRadio: () -> Unit = {}, onMusic: () -> Unit = {}) {
    val ctx = LocalContext.current
    val now by MediaRepo.nowPlaying.collectAsStateWithLifecycle()
    val radio by RadioPlayer.state.collectAsStateWithLifecycle()
    val rs = radio.station
    var tick by remember { mutableStateOf(0) }
    val n = now?.takeIf { it.isReal() }
    val local = rs?.id?.startsWith("local:") == true
    Row(
        modifier.height(com.arabaos.launcher.telemetry.DashboardLayout.MEDIA_HEIGHT_DP.dp).clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val title: String; val sub: String; val playing: Boolean
        when {
            rs != null -> {
                Art(null, if (local) Icons.Filled.Usb else Icons.Filled.Radio)
                title = rs.name
                sub = radio.error ?: if (radio.buffering) "Bağlanıyor…" else if (local) "USB / yerel" else "İnternet radyosu · canlı"
                playing = radio.playing
            }
            n != null -> {
                val (src, bt) = sourceName(n.sourcePackage)
                Art(n.art, if (bt) Icons.Filled.Bluetooth else Icons.Filled.MusicNote)
                title = n.title; sub = listOf(n.artist, src).filter { it.isNotBlank() }.joinToString(" · "); playing = n.isPlaying
            }
            else -> {
                Art(null, Icons.Filled.MusicNote)
                title = "Çalan yok"; sub = "Kaynak seçin"; playing = false
            }
        }
        val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle, playing, local, rs != null) {
            if (playing && (local || rs == null)) lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                while (true) { kotlinx.coroutines.delay(1000); tick++ }
            }
        }
        val prog = if (tick >= 0) (if (rs != null) RadioPlayer.progress() else if (n != null) MediaRepo.progress() else null) else null
        Column(Modifier.weight(1f).padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, fontSize = 12.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (prog != null) {
                LinearProgressIndicator(progress = { prog.first.toFloat() / prog.second }, modifier = Modifier.fillMaxWidth().height(3.dp),
                    color = SkyCyan, trackColor = MaterialTheme.colorScheme.surface)
                Text("${mmss(prog.first)} / ${mmss(prog.second)}", fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
        fun none() { android.widget.Toast.makeText(ctx, "Önce bir müzik kaynağı seçin", android.widget.Toast.LENGTH_SHORT).show() }
        Ctl(Icons.Filled.SkipPrevious, "Önceki") { if (rs != null) RadioPlayer.step(-1) else if (n != null) MediaRepo.previous() else none() }
        Ctl(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Çal/Duraklat") { if (rs != null) RadioPlayer.toggle() else if (n != null) MediaRepo.playPause() else none() }
        Ctl(Icons.Filled.SkipNext, "Sonraki") { if (rs != null) RadioPlayer.step(1) else if (n != null) MediaRepo.next() else none() }
        Column(Modifier.width(212.dp).padding(start = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Src("Radyo", Modifier.weight(1f)) { onRadio() }
                Src("Bluetooth", Modifier.weight(1.25f)) { openBluetooth(ctx) }
                Src("USB", Modifier.weight(0.75f)) { onMusic() }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Src("Spotify", Modifier.weight(1f)) { app(ctx, com.arabaos.launcher.apps.AppRepo.SPOTIFY, "Spotify") }
                Src("YT Music", Modifier.weight(1.1f)) { openYouTubeMusic(ctx) }
                Src("Yandex", Modifier.weight(0.95f)) { Shortcut.NAV.open(ctx) }
            }
        }
    }
}

private fun mmss(ms: Long) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

private fun app(ctx: android.content.Context, pkg: String, name: String) {
    if (!com.arabaos.launcher.apps.AppRepo.launch(ctx, pkg)) android.widget.Toast.makeText(ctx, "$name bu araçta yüklü değil", android.widget.Toast.LENGTH_SHORT).show()
}

@Composable
private fun Src(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(label, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1, softWrap = false, color = SkyCyan, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surface).clickable(onClick = onClick).padding(horizontal = 2.dp, vertical = 9.dp))
}
