package com.arabaos.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.voice.VOICE_HELP
import com.arabaos.launcher.voice.VoiceController
import com.arabaos.launcher.voice.VoiceUi

/** Ekranın üstünde açılan sesli komut kutusu. */
@Composable
fun VoiceOverlay(modifier: Modifier = Modifier) {
    val ui by VoiceController.ui.collectAsState()
    AnimatedVisibility(ui != VoiceUi.Hidden, modifier = modifier, enter = fadeIn(), exit = fadeOut()) {
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { VoiceController.cancel() }
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (val s = ui) {
                is VoiceUi.Downloading -> {
                    Title("Ses modeli indiriliyor (bir kez, ~37 MB)")
                    LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
                    Hint("${(s.progress * 100).toInt()}% — sonrasında internetsiz çalışır")
                }
                VoiceUi.Preparing -> Title("Hazırlanıyor…")
                is VoiceUi.Listening -> {
                    Title("Dinliyorum…")
                    Text(s.partial.ifBlank { "Konuşun" }, fontSize = 22.sp)
                    VOICE_HELP.forEach { Hint(it) }
                }
                is VoiceUi.Done -> {
                    Hint("\"${s.heard}\"")
                    Title(s.reply)
                }
                is VoiceUi.Failed -> Title(s.message)
                VoiceUi.Hidden -> {}
            }
        }
    }
}

@Composable
private fun Title(text: String) = Text(text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)

@Composable
private fun Hint(text: String) = Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
