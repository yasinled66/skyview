package com.arabaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class SettingLink(val id: String, val name: String, val hint: String, val icon: ImageVector)

private val choices = listOf(
    SettingLink("gorunum", "Görünüm", "Sade, klasik, tema ve araç resmi", Icons.Filled.Palette),
    SettingLink("nav", "Navigasyon", "Yandex, trafik ve favoriler", Icons.Filled.Map),
    SettingLink("medya", "Medya", "YouTube Music ve ses kaynağı", Icons.Filled.MusicNote),
    SettingLink("klima", "Klima ve koltuk", "Sıcaklık, fan ve koltuklar", Icons.Filled.AcUnit),
    SettingLink("rapor", "Batarya raporu", "Ölçümler ve PDF kaydı", Icons.Filled.BatteryFull),
    SettingLink("bag", "Bağlantılar", "Telefon, Wi-Fi ve Bluetooth", Icons.Filled.Wifi),
    SettingLink("arac", "Araç bilgileri", "Sensörler ve telemetri", Icons.Filled.DirectionsCar),
    SettingLink("genel", "Genel", "Profil, saat, hız ve asistan", Icons.Filled.Tune),
    SettingLink("sistem", "Sistem", "Güncelleme ve yedekleme", Icons.Filled.Settings)
)

internal fun matchesSetting(query: String, text: String): Boolean {
    fun normalize(value: String) = java.text.Normalizer.normalize(value.lowercase(java.util.Locale.ROOT)
        .replace('ı','i'), java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace("-", "")
    val target = normalize(text)
    return normalize(query.trim()).split(' ').all { it in target }
}

@Composable
internal fun OverviewSettings(select: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(query) { choices.filter { matchesSetting(query, it.name + " " + it.hint) } }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(query, { query = it.take(50) }, Modifier.fillMaxWidth(),
            placeholder = { Text("Ayar ara") }, singleLine = true, shape = RoundedCornerShape(18.dp),
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = { if (query.isNotBlank()) IconButton({ query = "" }) { Icon(Icons.Filled.Close, "Aramayı temizle") } })
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val count = if (maxWidth >= 580.dp) 3 else 2
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (filtered.isEmpty()) Text("Sonuç bulunamadı. Daha kısa bir kelime deneyin.")
                filtered.chunked(count).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { link ->
                            Column(Modifier.weight(1f).heightIn(min = 116.dp).clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant).clickable { select(link.id) }
                                .padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(link.icon, null, tint = SkyCyan, modifier = Modifier.size(26.dp))
                                Text(link.name, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text(link.hint, fontSize = 13.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        repeat(count - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
