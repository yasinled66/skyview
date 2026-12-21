package com.arabaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.update.Updater
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Açılıştan biraz sonra güncellemeyi denetler; yeni sürüm varsa haritanın üstünde kart gösterir. */
@Composable
fun UpdateBanner(modifier: Modifier = Modifier, autoCheck: Boolean = true, visible: Boolean = true) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by Updater.state.collectAsState()

    if (autoCheck) LaunchedEffect(Unit) {
        delay(8_000) // açılışta ağın gelmesini bekle
        Updater.check()
        // Denetim başarısız veya güncel ise kart gösterilmez
        val s = Updater.state.value
        if (s is Updater.State.UpToDate || s is Updater.State.Failed) Updater.dismiss()
    }

    val box = modifier.widthIn(max = 520.dp).clip(RoundedCornerShape(16.dp))
        .background(MaterialTheme.colorScheme.primaryContainer).padding(16.dp)

    if (visible) when (val s = state) {
        is Updater.State.Available -> Column(box, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("SkyView ${s.info.versionName} hazır", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Şu anki sürüm: ${Updater.currentVersion}", fontSize = 13.sp)
            if (s.info.notes.isNotBlank()) Text(s.info.notes, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { scope.launch { Updater.downloadAndInstall(context, s.info) } }) { Text("İndir ve güncelle") }
                TextButton(onClick = { Updater.dismiss() }) { Text("Sonra") }
            }
        }
        is Updater.State.Downloading -> Column(box, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text((if (s.info.versionCode == 0) s.info.versionName else "SkyView ${s.info.versionName}") + " indiriliyor… %${s.percent}", fontWeight = FontWeight.Bold)
            LinearProgressIndicator(progress = { s.percent / 100f }, modifier = Modifier.fillMaxWidth())
        }
        is Updater.State.Installing -> Column(box) {
            Text("Açılan ekranda \"Yükle\"ye basın. Kurulum bitince uygulama hazır olur.")
        }
        is Updater.State.Failed -> Column(box, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(s.message)
            TextButton(onClick = { Updater.dismiss() }) { Text("Tamam") }
        }
        else -> Unit
    }
}
