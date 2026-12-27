package com.arabaos.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arabaos.launcher.net.ClockFix

/** Tarih uyarılarının altında: bir kez açılır, sonra saat her geri gittiğinde kendiliğinden düzeltilir */
@Composable
internal fun ClockFixOffer() {
    val on by ClockFix.on.collectAsStateWithLifecycle()
    val status by ClockFix.status.collectAsStateWithLifecycle()
    if (!on) FilledTonalButton(onClick = { ClockFix.set(true) }) { Text("Saati kendiliğinden düzelt", maxLines = 1) }
    else Text(status ?: "Saat birazdan kendiliğinden düzeltilecek.", fontSize = 13.sp)
}

@Composable
internal fun ClockFixSwitch() {
    val on by ClockFix.on.collectAsStateWithLifecycle()
    val status by ClockFix.status.collectAsStateWithLifecycle()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Saat geri giderse kendiliğinden düzelt", modifier = Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = { ClockFix.set(it) })
    }
    Text(status ?: "İnternet ya da GPS saatini kullanır. Aracın ADB bağlantısı gerekir; yalnızca yanlış tarihi değiştirir.", fontSize = 13.sp)
}
