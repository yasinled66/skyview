package com.arabaos.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arabaos.launcher.apps.AppEntry
import com.arabaos.launcher.apps.AppRepo

@Composable
fun AppsScreen() {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { apps = AppRepo.load(context) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.arabaos.launcher.update.CompanionApp.values().forEach { app ->
                androidx.compose.material3.Button(onClick = { openCompanion(context, app) }) { Text(app.label) }
            }
        }
        val storeScope = androidx.compose.runtime.rememberCoroutineScope()
        val storeCtx = androidx.compose.ui.platform.LocalContext.current
        androidx.compose.material3.OutlinedButton(
            onClick = { storeScope.launch { com.arabaos.launcher.update.Updater.installExternal(storeCtx, "Aurora Store", "fdroid:com.aurora.store") } },
            modifier = Modifier.padding(bottom = 8.dp),
        ) { Text("Aurora Store'u kur (Yandex Navigasyon ve diğer uygulamalar için)") }
        androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            listOf(
                Triple("▶ YouTube", "com.google.android.youtube", "https://m.youtube.com"),
                Triple("▶ Prime Video", "com.amazon.avod.thirdpartyclient", "https://www.primevideo.com"),
            ).forEach { (label, pkg, web) ->
                androidx.compose.material3.Button(onClick = { openOrGet(storeCtx, pkg, web) }) { Text(label) }
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Uygulama ara") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        val list = apps
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        val shown = list.filter { it.label.contains(query, ignoreCase = true) }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(110.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(shown, key = { it.packageName }) { app ->
                Column(
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { AppRepo.launch(context, app.packageName, app.component) }
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(app.icon, contentDescription = app.label, modifier = Modifier.size(64.dp))
                    Text(
                        app.label,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

/** Uygulama kuruluysa açar; değilse Aurora Store'da sayfasını, o da yoksa web sürümünü açar */
private fun openOrGet(context: android.content.Context, pkg: String, web: String) {
    val pm = context.packageManager
    val flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
    pm.getLaunchIntentForPackage(pkg)?.let { if (runCatching { context.startActivity(it.addFlags(flags)) }.isSuccess) return }
    val store = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=$pkg"))
        .setPackage("com.aurora.store").addFlags(flags)
    if (runCatching { context.startActivity(store) }.isSuccess) {
        android.widget.Toast.makeText(context, "Kurulu değil: Aurora Store'da \"Yükle\"ye basın", android.widget.Toast.LENGTH_LONG).show()
        return
    }
    android.widget.Toast.makeText(context, "Kurulu değil, web sürümü açılıyor (kurmak için önce Aurora Store'u kurun)", android.widget.Toast.LENGTH_LONG).show()
    WebPlayerActivity.open(context, web)
}
