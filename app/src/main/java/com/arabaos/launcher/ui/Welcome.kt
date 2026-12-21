package com.arabaos.launcher.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.widget.VideoView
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
        if (old != null) TextButton(onClick = { releaseOld(); SkyPrefs.saveIntro(null) }) { Text("Kaldır") }
    }
    Text("Video yalnızca duruş doğrulandığında sessiz oynar. En fazla 5 saniye gösterilir.", fontSize = 12.sp)
}

@Composable
internal fun SkyViewSplash() {
    var show by rememberSaveable { mutableStateOf(true) }
    if (!show) return
    val ctx = LocalContext.current
    val gps by SpeedRepo.position.collectAsState()
    val vehicle by VehicleRepo.state.collectAsState()
    val status = VehicleRepo.dataStatus(vehicle)
    val gear = DashboardLayout.displayGear(vehicle.gear, status, vehicle.speedKmh)
    val speed = gps?.takeIf { it.hasSpeed() && android.os.SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos in 0L..3000000000L }?.speed
    val moving = (speed ?: 0f) > 0.3f || gear in listOf("D", "R") ||
        (status == com.arabaos.launcher.telemetry.DataStatus.LIVE && (vehicle.speedKmh ?: 0) > 0)
    val uri = SkyPrefs.introUri?.takeIf { !moving && (gear == "P" || speed == 0f) }
    LaunchedEffect(Unit) { delay(if (SkyPrefs.introUri == null) 2300L else 5000L); show = false }
    if (moving) {
        LaunchedEffect(Unit) { show = false }
        return
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF071B2C)).clickable { show = false }, contentAlignment = Alignment.Center) {
        val art = remember { VehicleArt.bitmap(ctx, SkyPrefs.carModel, false).asImageBitmap() }
        Image(art, "Skywell", Modifier.fillMaxHeight(.62f).padding(top = 30.dp))
        if (uri != null) AndroidView(factory = { context ->
            VideoView(context).apply {
                setAudioFocusRequest(android.media.AudioManager.AUDIOFOCUS_NONE)
                setOnPreparedListener { it.setVolume(0f, 0f); start() }
                setOnCompletionListener { show = false }
                setOnErrorListener { _, _, _ -> show = false; true }
                setVideoURI(Uri.parse(uri))
            }
        }, modifier = Modifier.fillMaxSize(), onReset = null, onRelease = { it.stopPlayback() })
        Text("Skywell, iyi yolculuklar", Modifier.align(Alignment.TopCenter).padding(20.dp)
            .background(Color(0x99071B2C), MaterialTheme.shapes.large).padding(14.dp), color = Color.White, fontSize = 32.sp)
        Text("Atla", Modifier.align(Alignment.BottomEnd).padding(24.dp), color = Color.White)
    }
}
