package com.arabaos.launcher.ui

import android.annotation.SuppressLint
import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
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
internal fun EmbedPane(slot: String, pkg: String, modifier: Modifier, bar: Boolean = true, onExit: () -> Unit) {
    val ctx = LocalContext.current
    val state by Embed.state(slot).collectAsStateWithLifecycle()
    var again by remember { mutableIntStateOf(0) }
    val scale = if (SkyPrefs.smooth && !Embed.carSlot(slot)) 0.75f else 1f
    // Tarayıcı ("web:") tam ekranda da aynı adresle açılır
    fun full() { if (pkg.startsWith(Embed.WEB)) MusicBrowser.open(ctx) else AppRepo.launch(ctx, pkg) }
    // Geçici aksaklıkta (yoğunluk, kopan yardımcı) kendisi yeniden dener
    var tries by remember { mutableIntStateOf(0) }
    LaunchedEffect(state) {
        val s = state
        if (s is Embed.State.Failed && s.retry && tries < 5) { tries++; kotlinx.coroutines.delay(3000); again++ }
        if (s is Embed.State.Shown) { kotlinx.coroutines.delay(30_000); tries = 0 }
    }
    Column(modifier) {
        if (bar) Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { Embed.back(ctx, slot) }) { Text("Geri", fontSize = 18.sp) }
            if (slot == Embed.NAV) TargetButton()
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { Embed.close(slot); onExit(); full() }) { Text("Tam ekran", fontSize = 18.sp) }
            TextButton(onClick = { Embed.close(slot); onExit() }) { Text("Kapat", fontSize = 18.sp) }
        }
        if (slot == Embed.NAV && state is Embed.State.Shown) LocationHint(pkg)
        Box(Modifier.fillMaxWidth().weight(1f)) {
            // Alanın penceredeki yeri: buraya dokununca odak SkyView'a gidip gelmesin (gidip gelirse tıklama kaybolur)
            val token = androidx.compose.ui.platform.LocalView.current
            var place by remember { mutableStateOf(android.graphics.Rect()) }
            val shown = state is Embed.State.Shown
            LaunchedEffect(shown, place) { Embed.region(slot, token.windowToken, if (shown) place else android.graphics.Rect()) }
            DisposableEffect(slot) { onDispose { Embed.region(slot, token.windowToken, android.graphics.Rect()) } }
            key(again, scale) {
                AndroidView(modifier = Modifier.fillMaxSize().onGloballyPositioned { p ->
                    val o = p.positionInWindow(); place = android.graphics.Rect(o.x.toInt(), o.y.toInt(), o.x.toInt() + p.size.width, o.y.toInt() + p.size.height)
                }, factory = { c ->
                    TextureView(c).apply {
                        val dpi = (c.resources.displayMetrics.densityDpi * scale).toInt()
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            private var surface: Surface? = null
                            private var lastWidth = 0
                            private var lastHeight = 0
                            /** Uygulamaya verilen ekran, alandan küçük olabilir; TextureView onu büyütüp gösterir */
                            private fun draw(t: SurfaceTexture, s: Surface, w: Int, h: Int) {
                                val bw = (w * scale).toInt().coerceAtLeast(1); val bh = (h * scale).toInt().coerceAtLeast(1)
                                if (lastWidth == bw && lastHeight == bh) return
                                lastWidth = bw
                                lastHeight = bh
                                t.setDefaultBufferSize(bw, bh)
                                Embed.show(c, slot, pkg, bw, bh, dpi, s)
                            }
                            override fun onSurfaceTextureAvailable(t: SurfaceTexture, w: Int, h: Int) { lastWidth = 0; lastHeight = 0; surface = Surface(t).also { draw(t, it, w, h) } }
                            override fun onSurfaceTextureSizeChanged(t: SurfaceTexture, w: Int, h: Int) { surface?.let { draw(t, it, w, h) } }
                            override fun onSurfaceTextureDestroyed(t: SurfaceTexture): Boolean { Embed.hide(slot); surface?.release(); surface = null; return true }
                            override fun onSurfaceTextureUpdated(t: SurfaceTexture) { Embed.frame(slot) }
                        }
                        setOnTouchListener { _, e ->
                            // Dokunma da aynı oranda küçültülür
                            val m = android.view.MotionEvent.obtain(e)
                            m.transform(android.graphics.Matrix().apply { setScale(scale, scale) })
                            Embed.touch(c, slot, m); m.recycle(); true
                        }
                    }
                })
            }
            when (val s = state) {
                is Embed.State.Failed -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Uygulama burada açılamadı", fontSize = 20.sp)
                    Text(s.why, fontSize = 16.sp)
                    if (s.detail.isNotBlank()) Text(s.detail, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilledTonalButton(onClick = { again++ }) { Text("Yeniden dene") }
                    FilledTonalButton(onClick = { onExit(); full() }) { Text("Tam ekran aç") }
                }
                is Embed.State.Starting -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CircularProgressIndicator()
                    Text(s.step, fontSize = 18.sp)
                }
                is Embed.State.Shown -> if (s.hint.isNotEmpty()) Text(s.hint, Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)).padding(12.dp), fontSize = 15.sp)
                else -> Unit
            }
        }
    }
}
