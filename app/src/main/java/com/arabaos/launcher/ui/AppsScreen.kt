package com.arabaos.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun AppsScreen() {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    var query by remember { mutableStateOf("") }
    var pinned by remember { mutableStateOf(com.arabaos.launcher.data.Prefs.getString("pinned_apps").orEmpty().split(',').filter { it.isNotBlank() }) }
    // Yeni kurulan ya da kaldırılan program listeye kendiliğinden yansır
    var change by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    LaunchedEffect(change) { apps = AppRepo.load(context) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        val r = object : android.content.BroadcastReceiver() { override fun onReceive(c: android.content.Context, i: android.content.Intent) { change++ } }
        context.registerReceiver(r, android.content.IntentFilter(android.content.Intent.ACTION_PACKAGE_ADDED).apply { addAction(android.content.Intent.ACTION_PACKAGE_REMOVED); addDataScheme("package") })
        onDispose { context.unregisterReceiver(r) }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        val locked = LocalDriveLock.current
        var apk by remember { mutableStateOf<com.arabaos.launcher.apps.ApkInstaller.Apk?>(null) }
        val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) scope.launch {
                com.arabaos.launcher.apps.ApkInstaller.read(context, uri)
                    .onSuccess { apk = it }
                    .onFailure { android.widget.Toast.makeText(context, it.message ?: "Dosya okunamadı", android.widget.Toast.LENGTH_LONG).show() }
            }
        }
        val navs = remember(apps) { com.arabaos.launcher.apps.SplitLauncher.installedNav(context) }
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp).horizontalScroll(androidx.compose.foundation.rememberScrollState())) {
            com.arabaos.launcher.update.CompanionApp.values().forEach { app ->
                androidx.compose.material3.Button(onClick = { openCompanion(context, app) }) { Text(app.label) }
            }
            navs.forEach { (pkg, name) ->
                androidx.compose.material3.Button(onClick = { openWithMusic(context, scope, pkg) }) { Text("$name + YouTube Music") }
            }
            androidx.compose.material3.FilledTonalButton(onClick = {
                scope.launch {
                    val mb = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.arabaos.launcher.apps.Ram.clean(context) }
                    android.widget.Toast.makeText(context, "Arka plan temizlendi: $mb MB açıldı", android.widget.Toast.LENGTH_LONG).show()
                }
            }) { Text("Hızlandır") }
            androidx.compose.material3.FilledTonalButton(enabled = !locked, onClick = {
                runCatching { pick.launch("application/vnd.android.package-archive") }
                    .onFailure { android.widget.Toast.makeText(context, "Bu araçta dosya seçici yok", android.widget.Toast.LENGTH_LONG).show() }
            }) { Text("Program kur (APK dosyası)") }
            androidx.compose.material3.OutlinedButton(enabled = !locked,
                onClick = { com.arabaos.launcher.update.Updater.launch { installExternal(context, "Aurora Store", "fdroid:com.aurora.store") } }) { Text("Aurora Store'u kur") }
            listOf(
                Triple("▶ YouTube", "com.google.android.youtube", "https://m.youtube.com"),
                Triple("▶ Prime Video", "com.amazon.avod.thirdpartyclient", "https://www.primevideo.com"),
            ).forEach { (label, pkg, web) -> androidx.compose.material3.OutlinedButton(onClick = { openOrGet(context, pkg, web) }) { Text(label) } }
        }
        Text("Bir programa basılı tutunca başa sabitlenir.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
        apk?.let { x -> ApkDialog(x, onInstall = { apk = null; com.arabaos.launcher.update.Updater.launch { com.arabaos.launcher.apps.ApkInstaller.install(context, x) } }, onCancel = { apk = null; x.file.delete() }) }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Uygulama ara") },
            enabled = !LocalDriveLock.current, singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        val list = apps
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        val shown = list.filter { it.label.contains(query, ignoreCase = true) }.sortedBy { a -> pinned.indexOf(a.packageName).let { if (it < 0) Int.MAX_VALUE else it } }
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
                        .combinedClickable(onLongClick = {
                            pinned = if (app.packageName in pinned) pinned - app.packageName else pinned + app.packageName
                            com.arabaos.launcher.data.Prefs.putString("pinned_apps", pinned.joinToString(","))
                        }) { AppRepo.launch(context, app.packageName, app.component) }
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(app.icon, contentDescription = app.label, modifier = Modifier.size(64.dp))
                    Text(
                        (if (app.packageName in pinned) "★ " else "") + app.label,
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

@Composable
internal fun rememberSplitNavigation(context: android.content.Context): String? {
    var resume by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        resume++
        onPauseOrDispose { }
    }
    val provider = SkyPrefs.navProvider
    return remember(provider, resume, Shortcut.revision.intValue) {
        com.arabaos.launcher.apps.SplitLauncher.preferredNav(context, provider)
    }
}

// Main-thread UI actions only. A newer single-app action takes priority over a delayed split.
private var splitJob: kotlinx.coroutines.Job? = null

internal fun cancelPendingSplit() {
    splitJob?.cancel()
    splitJob = null
}

/** Yandex ile YouTube Music'i yan yana açmayı dener; olmazsa nedenini yazar */
internal fun openWithMusic(context: android.content.Context, scope: kotlinx.coroutines.CoroutineScope, nav: String) {
    if (splitJob?.isActive == true) return
    splitJob = scope.launch {
        val result = com.arabaos.launcher.apps.SplitLauncher.open(context, nav)
        if (result == com.arabaos.launcher.apps.SplitLauncher.Result.MUSIC_MISSING &&
            !isInstalled(context, AppRepo.YT_MUSIC)) {
            installRequest.value = com.arabaos.launcher.update.CompanionApp.MUSIC
            return@launch
        }
        result.message?.let {
            android.widget.Toast.makeText(context.applicationContext, it, android.widget.Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
private fun ApkDialog(x: com.arabaos.launcher.apps.ApkInstaller.Apk, onInstall: () -> Unit, onCancel: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(x.label + (if (x.replaces) " güncellensin mi?" else " kurulsun mu?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Sürüm ${x.version} · ${x.packageName}")
                if (x.permissions.isNotEmpty()) Text("İstediği hassas izinler: " + x.permissions.joinToString(", "))
                Text("SkyView bu dosyanın güvenli olduğunu denetleyemez. Yalnızca kaynağına güvendiğiniz programı kurun. Son onayı Android sorar.")
            }
        },
        confirmButton = { androidx.compose.material3.Button(onClick = onInstall) { Text("Kur") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onCancel) { Text("Vazgeç") } },
    )
}
