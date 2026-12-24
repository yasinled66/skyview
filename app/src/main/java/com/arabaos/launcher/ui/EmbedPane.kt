package com.arabaos.launcher.ui

import android.annotation.SuppressLint
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arabaos.launcher.apps.AppRepo
import com.arabaos.launcher.embed.Embed

/** Gerçek bir uygulamayı bu alanın içinde gösterir; dokunuşlar uygulamaya gider */
@SuppressLint("ClickableViewAccessibility")
@Composable
internal fun EmbedPane(slot: String, pkg: String, modifier: Modifier, onExit: () -> Unit) {
    val ctx = LocalContext.current
    val state by Embed.state(slot).collectAsStateWithLifecycle()
    var again by remember { mutableIntStateOf(0) }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { Embed.back(slot) }) { Text("Geri") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { Embed.close(slot); onExit(); AppRepo.launch(ctx, pkg) }) { Text("Tam ekran") }
            TextButton(onClick = { Embed.close(slot); onExit() }) { Text("Kapat") }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            key(again) {
                AndroidView(modifier = Modifier.fillMaxSize(), factory = { c ->
                    SurfaceView(c).apply {
                        holder.addCallback(object : SurfaceHolder.Callback {
                            override fun surfaceCreated(h: SurfaceHolder) {}
                            override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, t: Int) { Embed.show(c, slot, pkg, w, t, c.resources.displayMetrics.densityDpi, h.surface) }
                            override fun surfaceDestroyed(h: SurfaceHolder) { Embed.hide(slot) }
                        })
                        setOnTouchListener { _, e -> Embed.touch(slot, e); true }
                    }
                })
            }
            when (val s = state) {
                is Embed.State.Failed -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Uygulama burada açılamadı", fontSize = 20.sp)
                    Text(s.why, fontSize = 16.sp)
                    FilledTonalButton(onClick = { again++ }) { Text("Yeniden dene") }
                    FilledTonalButton(onClick = { onExit(); AppRepo.launch(ctx, pkg) }) { Text("Tam ekran aç") }
                }
                Embed.State.Starting -> Text("Uygulama açılıyor…", Modifier.align(Alignment.Center), fontSize = 18.sp)
                else -> Unit
            }
        }
    }
}
