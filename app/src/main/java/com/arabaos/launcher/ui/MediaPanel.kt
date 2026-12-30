package com.arabaos.launcher.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.apps.AppLauncher
import com.arabaos.launcher.apps.AppRepo
import com.arabaos.launcher.media.MediaHub
import com.arabaos.launcher.media.MediaRepo
import com.arabaos.launcher.media.MediaState
import com.arabaos.launcher.radio.RadioPlayer
import com.arabaos.launcher.settings.MediaSource
import com.arabaos.launcher.settings.SkyUi
import com.arabaos.launcher.telemetry.DashboardLayout

/** Ekrandaki medya durumu: yalnızca açık oturumdan okunan bilgi */
class MediaUi(val hub: MediaHub, val source: MediaSource, val state: MediaState)

@Composable
fun rememberMedia(progress: Boolean = true): MediaUi {
    val ctx = LocalContext.current.applicationContext
    val hub = remember { MediaHub(ctx) }
    DisposableEffect(Unit) { onDispose { hub.release() } }
    val ver by MediaRepo.version.collectAsState()
    val radio by RadioPlayer.state.collectAsState()
    var tick by remember { mutableIntStateOf(0) }
    val web by com.arabaos.launcher.media.MusicWeb.state.collectAsState()
    val active = remember(ver, radio, web, tick, SkyUi.mediaSource) { hub.active(SkyUi.mediaSource) }
    // Çalarken süre çubuğu için saniyede bir, dururken seyrek yenilenir
    LaunchedEffect(progress, active.second.isPlaying) {
        while (true) {
            kotlinx.coroutines.delay(if (progress && active.second.isPlaying) 1000 else 5000)
            tick++
        }
    }
    return MediaUi(hub, active.first, active.second)
}

fun sourceIcon(s: MediaSource): ImageVector = when (s) {
    MediaSource.RADIO -> Icons.Filled.Radio
    MediaSource.BLUETOOTH -> Icons.Filled.Bluetooth
    MediaSource.USB -> Icons.Filled.Usb
    MediaSource.YTMUSIC -> Icons.Filled.PlayArrow
    MediaSource.SPOTIFY -> Icons.Filled.LibraryMusic
    else -> Icons.Filled.MusicNote
}

/** Başlık: parça adı yoksa nedeni yazar, ad uydurulmaz */
fun mediaTitle(m: MediaUi): String = m.state.title ?: when {
    m.source == MediaSource.NONE -> "Çalan yok"
    m.source == MediaSource.BLUETOOTH -> "Parça bilgisi gelmiyor"
    else -> "Parça bilgisi yok"
}

fun mediaSubtitle(m: MediaUi): String {
    if (m.source == MediaSource.NONE) return "Kaynak seçin"
    val r = RadioPlayer.state.value
    if (m.source == MediaSource.RADIO && r.station != null) return r.error ?: if (r.buffering) "Bağlanıyor…" else "İnternet radyosu"
    return listOfNotNull(m.state.artist, m.source.title).joinToString(" · ")
}

/** Komut gönderilemediyse bunu söyler; başarılıymış gibi davranmaz */
fun mediaCommand(ctx: Context, ok: Boolean) {
    if (!ok) Toast.makeText(ctx, "Bu kaynak komutu kabul etmedi", Toast.LENGTH_SHORT).show()
}

fun openSpotify(ctx: Context) {
    SkyUi.saveSource(MediaSource.SPOTIFY)
    if (!AppLauncher.open(ctx, AppRepo.SPOTIFY)) Toast.makeText(ctx, "Spotify bu cihazda yüklü değil", Toast.LENGTH_SHORT).show()
}

/**
 * Medya paneli: [albüm] [şarkı/sanatçı/kaynak] [önceki][oynat][sonraki] [Radyo][Bluetooth][YouTube Music].
 * Ölçüler arayüz ölçeğinden bağımsız gerçek dp'dir: 72–90 dp yüksek, en çok 640 dp geniş, dokunma alanları en az 48 dp.
 */
@Composable
fun MediaPanel(modifier: Modifier = Modifier, onRadio: () -> Unit, onOpen: () -> Unit, floating: Boolean = false) {
    val ctx = LocalContext.current
    val m = rememberMedia()
    val real = ctx.resources.displayMetrics.density
    CompositionLocalProvider(LocalDensity provides Density(real, 1f)) {
        val shape = RoundedCornerShape(20.dp)
        val collapsed = floating && SkyUi.panelCollapsed
        val box = modifier.height(SkyUi.panelSize.heightDp.dp).clip(shape).background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
        if (collapsed) Row(box.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(m, 48)
            PlayButton(m)
            PanelBtn(Icons.Filled.ChevronRight, "Medya panelini büyüt") { SkyUi.saveCollapsed(false) }
        } else BoxWithConstraints(box.widthIn(max = DashboardLayout.MEDIA_MAX_WIDTH_DP.dp)) {
            val roomy = maxWidth >= 500.dp
            Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpen)) { Cover(m, SkyUi.panelSize.heightDp - 20) }
                Column(Modifier.weight(1f).clickable(onClick = onOpen).padding(horizontal = 10.dp)) {
                    Text(mediaTitle(m), fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(mediaSubtitle(m), fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Progress(m, Modifier.padding(top = 4.dp))
                }
                MediaButtons(m)
                if (roomy) {
                    Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(36.dp).background(MaterialTheme.colorScheme.outline))
                    PanelBtn(Icons.Filled.Radio, "Radyo", on = m.source == MediaSource.RADIO) { SkyUi.saveSource(MediaSource.RADIO); onRadio() }
                    PanelBtn(Icons.Filled.Bluetooth, "Bluetooth müzik", on = m.source == MediaSource.BLUETOOTH) { SkyUi.saveSource(MediaSource.BLUETOOTH); openBluetooth(ctx) }
                    PanelBtn(Icons.Filled.MusicNote, "YouTube Music", on = m.source == MediaSource.YTMUSIC) { openMusicPane(ctx) }
                }
                if (floating) PanelBtn(Icons.Filled.ChevronLeft, "Medya panelini küçült") { SkyUi.saveCollapsed(true) }
            }
        }
    }
}

@Composable
fun Progress(m: MediaUi, modifier: Modifier = Modifier) {
    val pos = m.state.positionMs; val dur = m.state.durationMs
    if (pos == null || dur == null || dur <= 0) return
    LinearProgressIndicator(progress = { pos.toFloat() / dur }, modifier = modifier.fillMaxWidth().height(3.dp), color = SkyCyan, trackColor = MaterialTheme.colorScheme.outline)
}

fun mmss(ms: Long) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

@Composable
fun Cover(m: MediaUi, sizeDp: Int) {
    val ctx = LocalContext.current
    val ver by MediaRepo.version.collectAsState()
    val art = remember(ver, m.source) { MediaRepo.nowFor(m.source, ctx.packageName)?.art }
    Box(Modifier.size(sizeDp.dp).clip(RoundedCornerShape((sizeDp / 5).coerceAtMost(28).dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
        if (art != null && m.state.title != null) Image(art.asImageBitmap(), "Albüm kapağı", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(sourceIcon(m.source), null, tint = SkyCyan, modifier = Modifier.size((sizeDp * 0.5f).dp))
    }
}

/** Desteklenmeyen komutun düğmesi soluk ve kapalıdır */
@Composable
fun MediaButtons(m: MediaUi, sizeDp: Int = 48) {
    val ctx = LocalContext.current
    val b = m.hub.bridge(m.source)
    PanelBtn(Icons.Filled.SkipPrevious, "Önceki", sizeDp, enabled = m.state.canSkipPrevious) { mediaCommand(ctx, b?.previous() == true) }
    PlayButton(m, sizeDp)
    PanelBtn(Icons.Filled.SkipNext, "Sonraki", sizeDp, enabled = m.state.canSkipNext) { mediaCommand(ctx, b?.next() == true) }
}

@Composable
private fun PlayButton(m: MediaUi, sizeDp: Int = 48) {
    val ctx = LocalContext.current
    val b = m.hub.bridge(m.source)
    val playing = m.state.isPlaying
    PanelBtn(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Duraklat" else "Oynat", sizeDp,
        enabled = if (playing) m.state.canPause else m.state.canPlay, filled = true) { mediaCommand(ctx, (if (playing) b?.pause() else b?.play()) == true) }
}

@Composable
private fun PanelBtn(icon: ImageVector, desc: String, sizeDp: Int = 48, enabled: Boolean = true, on: Boolean = false, filled: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape((sizeDp / 2).dp)
    val bg = if (filled && enabled) SkyCyan else if (on) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent
    Box(Modifier.size(sizeDp.dp).alpha(if (enabled) 1f else 0.35f).clip(shape).background(bg).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = if (filled && enabled) OnAccent else if (on) SkyCyan else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size((sizeDp * 0.56f).dp))
    }
}

/** Uygulama içinde sürüklenebilen medya paneli (sistem üstü pencere izni gerektirmez). Yeri ve boyu saklanır. */
@Composable
fun FloatingMediaPanel(onRadio: () -> Unit, onOpen: () -> Unit) {
    var area by remember { mutableStateOf(IntSize.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    Box(Modifier.fillMaxSize().onSizeChanged { area = it }) {
        val freeX = (area.width - size.width).coerceAtLeast(0)
        val freeY = (area.height - size.height).coerceAtLeast(0)
        MediaPanel(
            Modifier.offset { IntOffset((SkyUi.panelX * freeX).toInt(), (SkyUi.panelY * freeY).toInt()) }
                .alpha(if (size == IntSize.Zero) 0f else 1f)
                .onSizeChanged { size = it }
                .pointerInput(Unit) {
                    detectDragGestures(onDragEnd = { SkyUi.savePanelPos() }, onDragCancel = { SkyUi.savePanelPos() }) { change, d ->
                        change.consume()
                        val fx = (area.width - size.width).toFloat(); val fy = (area.height - size.height).toFloat()
                        SkyUi.movePanel(if (fx > 0) SkyUi.panelX + d.x / fx else SkyUi.panelX, if (fy > 0) SkyUi.panelY + d.y / fy else SkyUi.panelY)
                    }
                },
            onRadio, onOpen, floating = true,
        )
    }
}
