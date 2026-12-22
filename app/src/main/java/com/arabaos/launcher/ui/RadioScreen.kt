package com.arabaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.radio.RadioPlayer
import com.arabaos.launcher.radio.RadioRepo
import com.arabaos.launcher.radio.Station
import kotlinx.coroutines.delay

private enum class RadioTab(val title: String) { Fav("Favoriler"), Popular("Popüler"), News("Haber"), Pop("Pop"), Search("Ara") }

@Composable
fun RadioScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(if (RadioRepo.favorites().isEmpty()) RadioTab.Popular else RadioTab.Fav) }
    var query by remember { mutableStateOf("") }
    var list by remember { mutableStateOf<List<Station>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var favVersion by remember { mutableIntStateOf(0) } // favori değişince kalpleri yenile
    val player by RadioPlayer.state.collectAsState()

    LaunchedEffect(tab, query) {
        error = null
        if (tab == RadioTab.Fav) { list = RadioRepo.favorites(); return@LaunchedEffect }
        if (tab == RadioTab.Search) {
            if (query.length < 2) { list = emptyList(); return@LaunchedEffect }
            delay(400) // yazarken her harfte sorgulama
        }
        list = null
        runCatching {
            when (tab) {
                RadioTab.Popular -> RadioRepo.popular()
                RadioTab.News -> RadioRepo.byTag("news")
                RadioTab.Pop -> RadioRepo.byTag("pop")
                else -> RadioRepo.search(query)
            }
        }.onSuccess { list = it }.onFailure { list = emptyList(); error = "İstasyon listesi alınamadı (internet?)" }
    }

    Column(
        Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("İnternet Radyosu", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("İstasyonlar: radio-browser.info", fontSize = 12.sp, color = Muted)
            }
            Text(
                "Haritaya dön",
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                    .clickable(onClick = onBack)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RadioTab.entries.forEach { t ->
                FilterChip(selected = tab == t, onClick = { tab = t }, label = { Text(t.title) })
            }
        }
        if (tab == RadioTab.Search) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, enabled = !LocalDriveLock.current, singleLine = true,
                placeholder = { Text("İstasyon adı") }, modifier = Modifier.fillMaxWidth(),
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            val l = list
            when {
                l == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                error != null -> Text(error!!, Modifier.align(Alignment.Center))
                l.isEmpty() -> Text(
                    if (tab == RadioTab.Fav) "Henüz favori yok. Bir istasyondaki kalbe dokunun." else "İstasyon bulunamadı",
                    Modifier.align(Alignment.Center), color = Muted,
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(190.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(l, key = { it.id }) { s ->
                        val fav = remember(favVersion, s.id) { RadioRepo.isFavorite(s) }
                        val current = player.station?.id == s.id
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { RadioPlayer.play(context, s) }
                                .padding(start = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(s.name, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            IconButton(onClick = {
                                RadioRepo.toggleFavorite(s)
                                favVersion++
                                if (tab == RadioTab.Fav) list = RadioRepo.favorites()
                            }) {
                                Icon(if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favori", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        // Çalan istasyon
        player.station?.let { s ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(s.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        player.error ?: if (player.buffering) "Bağlanıyor…" else if (player.playing) "Çalıyor" else "Duraklatıldı",
                        fontSize = 13.sp, color = Muted,
                    )
                }
                IconButton(onClick = RadioPlayer::toggle) {
                    Icon(if (player.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Oynat/Duraklat")
                }
                IconButton(onClick = RadioPlayer::stop) { Icon(Icons.Filled.Stop, "Durdur") }
                Box(Modifier.width(4.dp))
            }
        }
    }
}
