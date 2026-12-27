package com.arabaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.radio.RadioPlayer
import com.arabaos.launcher.radio.RadioRepo
import com.arabaos.launcher.radio.Station
import kotlinx.coroutines.launch

/**
 * Sol sütunda açılan internet radyosu listesi. Harita (navigasyon) yerinde kalır.
 * İstasyona dokununca çalar; × ile gösterge paneline dönülür, radyo çalmaya devam eder.
 */
@Composable
fun RadioPanel(onClose: (() -> Unit)?, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val st by RadioPlayer.state.collectAsState()
    var mode by rememberSaveable { mutableStateOf(if (RadioRepo.favorites().isEmpty()) "pop" else "fav") }
    var query by rememberSaveable { mutableStateOf("") }
    var list by remember { mutableStateOf<List<Station>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var favTick by remember { mutableIntStateOf(0) }

    fun load(m: String, q: String = query) {
        mode = m; error = null
        if (m == "fav") { list = RadioRepo.favorites(); return }
        list = null
        scope.launch {
            runCatching { if (m == "search" && q.isNotBlank()) RadioRepo.search(q.trim()) else RadioRepo.popular() }
                .onSuccess { list = it }
                .onFailure { list = emptyList(); error = "Liste alınamadı: internet bağlantısını kontrol edin" }
        }
    }
    LaunchedEffect(Unit) { load(mode) }

    Column(modifier.skyCard(20.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Radio, null, tint = SkyCyan, modifier = Modifier.size(26.dp))
            Text("  İnternet Radyosu", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (onClose != null) Icon(Icons.Filled.Close, "Kapat", modifier = Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).clickable(onClick = onClose).padding(8.dp))
        }

        // Çalan istasyon
        st.station?.let { s ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(s.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        st.error ?: when { st.buffering -> "Bağlanıyor…"; st.playing -> "Çalıyor"; else -> "Durdu" },
                        fontSize = 12.sp, maxLines = 2, color = if (st.error != null) SkyDanger else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (st.buffering) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                Icon(if (st.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (st.playing) "Duraklat" else "Çal",
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable { RadioPlayer.toggle() }.padding(8.dp))
                Icon(Icons.Filled.Stop, "Durdur", modifier = Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable { RadioPlayer.stop() }.padding(8.dp))
            }
        }

        // Arama
        OutlinedTextField(
            query, { query = it }, enabled = !LocalDriveLock.current, singleLine = true, placeholder = { Text("İstasyon ara") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { load("search") }),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("Favoriler", mode == "fav") { load("fav") }
            Chip("Popüler", mode == "pop") { load("pop") }
            if (query.isNotBlank()) Chip("Ara", mode == "search") { load("search") }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            val l = list
            when {
                l == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                l.isEmpty() -> Text(
                    error ?: if (mode == "fav") "Favori yok. Popüler listesinden ☆ ile ekleyin." else "İstasyon bulunamadı",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.Center).padding(12.dp),
                )
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(l, key = { it.id }) { s ->
                        val playingThis = st.station?.id == s.id
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(if (playingThis) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { RadioPlayer.playlist = l; RadioPlayer.play(ctx, s) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(s.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (s.tags.isNotBlank()) Text(s.tags.split(',').take(3).joinToString(" · "), fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            val fav = remember(favTick, s.id) { RadioRepo.isFavorite(s) }
                            Icon(if (fav) Icons.Filled.Star else Icons.Filled.StarBorder, if (fav) "Favoriden çıkar" else "Favoriye ekle",
                                tint = if (fav) androidx.compose.ui.graphics.Color(0xFFFFC107) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).clickable {
                                    RadioRepo.toggleFavorite(s); favTick++
                                    if (mode == "fav") list = RadioRepo.favorites()
                                }.padding(8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
    Text(
        label, fontSize = 14.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.clip(RoundedCornerShape(16.dp))
            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 6.dp),
    )
}
