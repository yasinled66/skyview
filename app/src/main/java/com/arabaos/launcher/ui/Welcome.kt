package com.arabaos.launcher.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.widget.VideoView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.arabaos.launcher.car.VehicleRepo
import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.drive.SpeedRepo
import com.arabaos.launcher.telemetry.DashboardLayout
import kotlinx.coroutines.delay

@Composable
internal fun IntroPicker() {
    val ctx = LocalContext.current
    val old = SkyPrefs.introUri
    fun releaseOld() {
        if (old != null) runCatching {
            ctx.contentResolver.releasePersistableUriPermission(Uri.parse(old), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (uri.toString() != old) releaseOld()
            SkyPrefs.saveIntro(uri.toString())
        }.onFailure { Toast.makeText(ctx, "Video erişimi kaydedilemedi", Toast.LENGTH_SHORT).show() }
    }
    Row {
        TextButton(onClick = {
            runCatching { picker.launch(arrayOf("video/*")) }
                .onFailure { Toast.makeText(ctx, "Android dosya seçicisi bulunamadı", Toast.LENGTH_LONG).show() }
        }) { Text(if (old == null) "Açılış videosu seç" else "Videoyu değiştir") }
        if (old != null) TextButton(onClick = { releaseOld(); SkyPrefs.saveIntro(null) }) { Text("Varsayılana dön") }
    }
    var sound by remember { mutableStateOf(Prefs.getBool("intro_sound", true)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Switch(checked = sound, onCheckedChange = { sound = it; Prefs.putBool("intro_sound", it) })
        Text("  Açılış videosu sesi", fontSize = 15.sp)
    }
    Text("Video araç dururken oynar. Atlamak için ekrana dokunun.", fontSize = 12.sp)
}

@Composable
internal fun SkyViewSplash(finish: () -> Unit) {
    val ctx = LocalContext.current
    val gps by SpeedRepo.position.collectAsState()
    val vehicle by VehicleRepo.state.collectAsState()
    val status = VehicleRepo.dataStatus(vehicle)
    val gear = DashboardLayout.displayGear(vehicle.gear, VehicleRepo.statusOf(vehicle, "gear", status), vehicle.speedKmh)
    val speed = gps?.takeIf { it.hasSpeed() && android.os.SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos in 0L..3000000000L }?.speed
    val moving = (speed ?: 0f) > 0.3f || gear in listOf("D", "R") ||
        (status == com.arabaos.launcher.telemetry.DataStatus.LIVE && (vehicle.speedKmh ?: 0) > 0)
    val gpsKmh by SpeedRepo.state.collectAsState()
    if (moving || (gpsKmh.kmh ?: 0) > 0) {
        LaunchedEffect(Unit) { finish() }
        return
    }

    // Unknown speed is not a parking signal. Allow an explicit parked confirmation.
    var confirmed by remember { mutableStateOf(false) }
    // Latch the start. Brief loss of a stationary fix must not recreate VideoView.
    var playing by remember { mutableStateOf(false) }
    var prepared by remember { mutableStateOf(false) }
    val play = playing || confirmed || gear == "P" || speed == 0f
    LaunchedEffect(play, prepared) {
        if (play) playing = true
        // Use completion for normal playback. Only bound startup errors and custom clips.
        delay(if (!play) 6000L else if (!prepared) 8000L else 16000L)
        finish()
    }
    val sound = remember { Prefs.getBool("intro_sound", true) }
    val source = remember {
        SkyPrefs.introUri?.let { Uri.parse(it) }
            ?: Uri.parse("android.resource://${ctx.packageName}/${com.arabaos.launcher.R.raw.skywell_welcome}")
    }
    androidx.activity.compose.BackHandler { finish() }
    Box(Modifier.fillMaxSize().background(Color(0xFF071B2C)), contentAlignment = Alignment.Center) {
        if (play) {
            AndroidView(factory = { context ->
                VideoView(context).apply {
                    setAudioFocusRequest(if (sound) android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK else android.media.AudioManager.AUDIOFOCUS_NONE)
                    setOnPreparedListener {
                        if (!sound) it.setVolume(0f, 0f)
                        start()
                        prepared = true
                    }
                    setOnCompletionListener { finish() }
                    setOnErrorListener { _, _, _ -> finish(); true }
                    setVideoURI(source)
                }
            }, modifier = Modifier.fillMaxSize(), onReset = null, onRelease = { it.stopPlayback() })
        } else {
            val art = remember { VehicleArt.bitmap(ctx, SkyPrefs.carModel, false).asImageBitmap() }
            Image(art, "Skywell", Modifier.fillMaxHeight(.58f).padding(top = 20.dp))
            Column(Modifier.align(Alignment.TopCenter).padding(top = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Hoş geldiniz,", color = Color.White, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 46.sp)
                Text("SKYWELL AİLESİ", color = Color(0xFF80D8DD), fontWeight = FontWeight.Medium, fontSize = 20.sp, letterSpacing = 4.sp)
            }
        }
        if (prepared && SkyPrefs.introUri == null) {
            var title by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) { delay(6600L); title = false }
            // The original clip has its own end title. Keep the opening greeting separate.
            if (title) Text("Hoş geldiniz, Skywell ailesi", Modifier.align(Alignment.TopCenter).padding(top = 18.dp),
                fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 38.sp, color = Color(0xFF0C3042))
        }
        Box(Modifier.fillMaxSize().clickable { finish() }) {
            if (!play) FilledTonalButton(onClick = { confirmed = true },
                modifier = Modifier.align(Alignment.BottomCenter).padding(22.dp)) { Text("Park halindeyim · Videoyu oynat") }
            Text("Atla", Modifier.align(Alignment.BottomEnd).padding(20.dp)
                .background(Color(0xAA071B2C), RoundedCornerShape(24.dp)).padding(horizontal = 22.dp, vertical = 10.dp),
                fontSize = 17.sp, color = Color.White)
        }
    }
}
