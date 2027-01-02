package com.arabaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.update.Updater
import kotlinx.coroutines.delay

/** Açılıştan biraz sonra güncellemeyi denetler; yeni sürüm varsa haritanın üstünde kart gösterir. */
@Composable
fun UpdateBanner(modifier: Modifier = Modifier, autoCheck: Boolean = true, visible: Boolean = true) {
    val context = LocalContext.current
    val state by Updater.state.collectAsState()

    if (autoCheck) LaunchedEffect(Unit) {
        delay(8_000) // açılışta ağın gelmesini bekle
        Updater.check()
        // Denetim başarısız veya güncel ise kart gösterilmez
        val s = Updater.state.value
        if (s is Updater.State.UpToDate || s is Updater.State.Failed) Updater.dismiss()
    }

    if (visible) UpdateCard(state, modifier, onInstall = { Updater.launch { downloadAndInstall(context, it) } }, onDismiss = { Updater.dismiss() })
}

@Composable
internal fun UpdateCard(state: Updater.State, modifier: Modifier = Modifier, onInstall: (Updater.Info) -> Unit, onDismiss: () -> Unit) {
    val box = modifier.widthIn(max = 520.dp).clip(RoundedCornerShape(16.dp))
        .background(MaterialTheme.colorScheme.primaryContainer).padding(16.dp)

    when (val s = state) {
        is Updater.State.Available -> Column(box, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("SkyView ${s.info.versionName} hazır", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Şu anki sürüm: ${Updater.currentVersion}", fontSize = 13.sp)
            // Not uzunsa kendi içinde kayar; düğmeler her zaman kartta kalır (0.9.57'nin notu düğmeyi ekrandan itmişti)
            if (s.info.notes.isNotBlank()) Column(Modifier.weight(1f, fill = false).heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                Text(s.info.notes, fontSize = 14.sp, lineHeight = 19.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { onInstall(s.info) }) { Text("İndir ve güncelle") }
                TextButton(onClick = { onDismiss() }) { Text("Sonra") }
            }
        }
        is Updater.State.Downloading -> Column(box, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text((if (s.info.versionCode == 0) s.info.versionName else "SkyView ${s.info.versionName}") + " indiriliyor… %${s.percent}", fontWeight = FontWeight.Bold)
            LinearProgressIndicator(progress = { s.percent / 100f }, modifier = Modifier.fillMaxWidth())
        }
        is Updater.State.Installing -> Column(box, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Açılan ekranda \"Yükle\"ye basın. Kurulum bitince uygulama hazır olur.")
            TextButton(onClick = { onDismiss() }) { Text("Kapat") }
        }
        is Updater.State.Failed -> Column(box, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(s.message)
            TextButton(onClick = { onDismiss() }) { Text("Tamam") }
        }
        else -> Unit
    }
}
