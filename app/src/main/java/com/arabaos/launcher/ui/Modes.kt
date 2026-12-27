package com.arabaos.launcher.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.car.VehicleRepo
import com.arabaos.launcher.drive.SpeedRepo
import com.arabaos.launcher.net.SafeTime
import com.arabaos.launcher.telemetry.ModeRules
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Park hâlinde tam ekran modlar. Araca kendiliğinden komut göndermez; yalnızca SkyView'un ekranı ve sesi değişir */
internal enum class CarMode(val title: String, val about: String) {
    SLEEP("Uyku", "Ekran kararır, müzik durur"),
    PARTY("Parti", "Renkli ekran ve büyük müzik düğmeleri"),
    CAMP("Kamp", "Ekran açık kalır, saat, batarya, müzik ve klima"),
}

internal object Modes {
    var active by mutableStateOf<CarMode?>(null)
}

private tailrec fun Context.activity(): Activity? = this as? Activity ?: (this as? ContextWrapper)?.baseContext?.activity()

@Composable
private fun clock(): String {
    var now by remember { mutableStateOf(SafeTime.displayNow()) }
    LaunchedEffect(Unit) { while (true) { now = SafeTime.displayNow(); delay(1000) } }
    return SimpleDateFormat("HH:mm", Locale("tr")).format(Date(now))
}

/** Bütün ekranı kaplar; araç hareket edince kendiliğinden kapanır */
@Composable
internal fun ModeOverlay() {
    val mode = Modes.active ?: return
    val gps by SpeedRepo.state.collectAsState()
    val vehicle by VehicleRepo.state.collectAsState()
    val moving = ModeRules.moving(gps.kmh, vehicle.speedKmh)
    LaunchedEffect(moving) { if (moving) Modes.active = null }
    BackHandler { Modes.active = null }

    val view = LocalView.current
    val window = LocalContext.current.activity()?.window
    DisposableEffect(mode) {
        view.keepScreenOn = mode != CarMode.SLEEP
        // Parlaklık yalnızca bu pencerede değişir; sistem ayarına dokunulmaz
        fun brightness(v: Float) { window?.let { w -> w.attributes = w.attributes.also { it.screenBrightness = v } } }
        if (mode == CarMode.SLEEP) brightness(0.01f)
        onDispose { view.keepScreenOn = false; brightness(-1f) }
    }

    // Alttaki ekrana dokunuş geçmez
    val block = Modifier.fillMaxSize().pointerInput(mode) { detectTapGestures { if (mode == CarMode.SLEEP) Modes.active = null } }
    when (mode) {
        CarMode.SLEEP -> SleepMode(block)
        CarMode.PARTY -> PartyMode(block)
        CarMode.CAMP -> CampMode(block)
    }
}

@Composable
private fun SleepMode(modifier: Modifier) {
    val media = rememberMedia()
    // Müzik bir kez durdurulur
    var paused by remember { mutableStateOf(false) }
    LaunchedEffect(media.state.isPlaying) {
        if (!paused && media.state.isPlaying) { paused = true; media.hub.bridge(media.source)?.pause() }
    }
    Column(modifier.background(Color.Black), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(clock(), fontSize = 96.sp, color = Color(0xFF455A64), fontWeight = FontWeight.Light)
        Text("Çıkmak için dokunun", fontSize = 16.sp, color = Color(0xFF37474F))
    }
}

@Composable
private fun NowPlayingLine(media: MediaUi, color: Color) {
    Text(mediaTitle(media), fontSize = 34.sp, lineHeight = 40.sp, color = color, fontWeight = FontWeight.Bold, maxLines = 2,
        overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
    Text(mediaSubtitle(media), fontSize = 18.sp, color = color.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun PartyMode(modifier: Modifier) {
    val media = rememberMedia()
    val flow = rememberInfiniteTransition(label = "party")
    val top by flow.animateColor(Color(0xFF6A1B9A), Color(0xFF00838F), infiniteRepeatable(tween(4000), RepeatMode.Reverse), label = "top")
    val glow by flow.animateFloat(0.15f, 0.45f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "glow")
    Box(modifier.background(top)) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color(0xFFFF4081).copy(alpha = glow), size.minDimension * 0.45f, Offset(size.width * 0.2f, size.height * 0.3f))
            drawCircle(Color(0xFFFFD740).copy(alpha = 0.6f - glow), size.minDimension * 0.35f, Offset(size.width * 0.8f, size.height * 0.75f))
        }
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            NowPlayingLine(media, Color.White)
            Surface(Modifier.padding(top = 24.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(48.dp)) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) { MediaButtons(media, 72) }
            }
            FilledTonalButton(onClick = { Modes.active = null }, modifier = Modifier.padding(top = 32.dp).height(56.dp)) { Text("Parti modundan çık", fontSize = 17.sp) }
        }
    }
}

@Composable
private fun CampMode(modifier: Modifier) {
    val media = rememberMedia()
    val vehicle by VehicleRepo.state.collectAsState()
    Surface(modifier, color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)) {
            Text(clock(), fontSize = 72.sp, fontWeight = FontWeight.SemiBold)
            Text(vehicle.socPct?.let { "Batarya %$it" } ?: "Batarya okunamıyor", fontSize = 22.sp)
            if (ModeRules.lowBattery(vehicle.socPct)) Text("Batarya azaldı. Klimayı kapatmayı düşünün.", fontSize = 18.sp, color = SkyDanger)
            NowPlayingLine(media, MaterialTheme.colorScheme.onBackground)
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) { MediaButtons(media, 64) }
            ClimateBar(Modifier.fillMaxWidth())
            Text("SkyView aracı uyanık tutmaz ve klimayı kendisi açıp kapatmaz. Araçtan ayrılmadan önce aracın klimayı açık tutup tutmadığını kontrol edin; kapalı yerde uyurken dikkatli olun.",
                fontSize = 13.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilledTonalButton(onClick = { Modes.active = null }, modifier = Modifier.height(56.dp)) { Text("Kamp modundan çık", fontSize = 17.sp) }
        }
    }
}
