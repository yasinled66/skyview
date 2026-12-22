package com.arabaos.launcher.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.arabaos.launcher.apps.AppRepo
import com.arabaos.launcher.media.MediaRepo

/** Multimedya ekranının USB / yerel müzik bölümü */
@Composable
internal fun androidx.compose.foundation.layout.ColumnScope.UsbSource() {
    Text("USB / yerel müzik", fontSize = 18.sp, fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { LocalMusicButton(); FolderButton() }
    val files by LocalLibrary.files.collectAsState()
    if (files.isEmpty()) Text("Dosya ya da klasör seçin; USB bellek de seçicide görünür.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    LocalLibraryList(Modifier.weight(1f))
}

/**
 * Klasör ve şarkı listesi: kullanıcı bir klasör (USB bellek ya da cihaz) seçer, içindeki ses dosyaları
 * (alt klasörler dahil, en çok 500) listelenir. Klasör izni kalıcı alınır; açılışta liste yeniden okunur.
 */
object LocalLibrary {
    val files = kotlinx.coroutines.flow.MutableStateFlow<List<com.arabaos.launcher.radio.Station>>(emptyList())
    val folder = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    suspend fun load(context: android.content.Context, tree: android.net.Uri) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val out = mutableListOf<com.arabaos.launcher.radio.Station>()
        val cr = context.contentResolver
        fun walk(docId: String, path: String, depth: Int) {
            if (out.size >= 500 || depth > 4) return
            val kids = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
            runCatching {
                cr.query(kids, arrayOf(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID, android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME, android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE), null, null, null)?.use { c ->
                    val rows = mutableListOf<Triple<String, String, String>>()
                    while (c.moveToNext()) rows += Triple(c.getString(0), c.getString(1) ?: "", c.getString(2) ?: "")
                    rows.sortedBy { it.second.lowercase() }.forEach { (id, name, mime) ->
                        if (mime == android.provider.DocumentsContract.Document.MIME_TYPE_DIR) walk(id, if (path.isEmpty()) name else "$path / $name", depth + 1)
                        else if (mime.startsWith("audio/") && out.size < 500) {
                            val u = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, id)
                            out += com.arabaos.launcher.radio.Station("local:$u", name.substringBeforeLast('.'), u.toString(), path.ifEmpty { "USB / yerel" })
                        }
                    }
                }
            }
        }
        walk(android.provider.DocumentsContract.getTreeDocumentId(tree), "", 0)
        files.value = out
        folder.value = runCatching { android.provider.DocumentsContract.getTreeDocumentId(tree).substringAfter(':').ifEmpty { "Kök klasör" } }.getOrNull()
    }
}

@Composable
private fun FolderButton() {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
    ) { tree ->
        if (tree != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            com.arabaos.launcher.data.Prefs.putString("music_tree", tree.toString())
            scope.launch { LocalLibrary.load(context, tree) }
        }
    }
    FilledTonalButton(onClick = {
        runCatching { pick.launch(null) }.onFailure { Toast.makeText(context, "Bu araçta klasör seçici yok", Toast.LENGTH_LONG).show() }
    }) { Text("Klasör") }
}

@Composable
private fun LocalLibraryList(modifier: Modifier) {
    val context = LocalContext.current
    val files by LocalLibrary.files.collectAsState()
    val folder by LocalLibrary.folder.collectAsState()
    val radio by com.arabaos.launcher.radio.RadioPlayer.state.collectAsState()
    LaunchedEffect(Unit) {
        if (files.isEmpty()) com.arabaos.launcher.data.Prefs.getString("music_tree")?.let { t ->
            runCatching { LocalLibrary.load(context, Uri.parse(t)) }
        }
    }
    if (files.isEmpty()) return
    Column(modifier.fillMaxWidth()) {
        Text("${folder ?: "Klasör"} · ${files.size} şarkı", color = MaterialTheme.colorScheme.onSurfaceVariant)
        androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth()) {
            items(files.size) { i ->
                val f = files[i]
                val on = radio.station?.id == f.id
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .background(if (on) SkyCyan.copy(alpha = 0.25f) else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { com.arabaos.launcher.radio.RadioPlayer.playLocal(context, files.drop(i) + files.take(i)) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                    Text(f.tags, fontSize = 12.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * USB / yerel müzik: Android'in dosya seçicisi açılır (USB bellek de orada görünür), seçilen dosyalara
 * kalıcı okuma izni alınır ve SkyView'un kendi oynatıcısında sırayla çalınır. Depolama izni istenmez.
 */
@Composable
private fun LocalMusicButton() {
    val context = LocalContext.current
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val files = uris.mapNotNull { u ->
            runCatching { context.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val name = runCatching {
                context.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            }.getOrNull() ?: u.lastPathSegment ?: "Parça"
            com.arabaos.launcher.radio.Station("local:$u", name.substringBeforeLast('.'), u.toString(), "USB / yerel")
        }
        if (files.isNotEmpty()) com.arabaos.launcher.radio.RadioPlayer.playLocal(context, files)
    }
    FilledTonalButton(onClick = {
        runCatching { pick.launch(arrayOf("audio/*")) }
            .onFailure { Toast.makeText(context, "Bu araçta dosya seçici yok", Toast.LENGTH_LONG).show() }
    }) { Text("USB / yerel") }
}
