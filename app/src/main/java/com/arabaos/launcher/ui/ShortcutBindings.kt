package com.arabaos.launcher.ui

import android.content.ComponentName
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.apps.AppEntry
import com.arabaos.launcher.apps.AppRepo
import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.update.CompanionApp

internal fun launchFeedback(context: Context, label: String): String {
    val message = "$label açılıyor…"
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    return message
}

internal enum class Shortcut(val label: String, private val key: String) {
    NAV("Yandex", "shortcut_nav"), MUSIC("YT Music", "shortcut_music");

    fun chosen(context: Context): ComponentName? {
        Prefs.init(context)
        return Prefs.getString(key)?.let(ComponentName::unflattenFromString)
    }

    fun bind(context: Context, entry: AppEntry?) {
        Prefs.init(context)
        Prefs.putString(key, entry?.component?.flattenToString())
        if (this == NAV && entry != null) {
            CompanionApp.values().firstOrNull { it.pkg == entry.packageName }?.navKey?.let(SkyPrefs::saveNavProvider)
        }
    }

    fun open(context: Context): String {
        val picked = chosen(context)
        if (picked != null && AppRepo.launch(context, picked.packageName, picked)) return launchFeedback(context, label)
        if (picked != null && isInstalled(context, picked.packageName)) {
            val message = "$label açılamadı. Ayarlar → Uygulama kısayolları bölümünden simgeyi yeniden seçin."
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            return message
        }
        val app = when {
            this == MUSIC -> CompanionApp.MUSIC
            preferredYandex(context) == "yandexnavi" -> CompanionApp.NAVI
            else -> CompanionApp.MAPS
        }
        return openCompanion(context, app)
    }
}

@Composable
internal fun ShortcutSettings() {
    val context = LocalContext.current
    var picker by remember { mutableStateOf<Shortcut?>(null) }
    var revision by remember { mutableStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        revision++
        onPauseOrDispose { }
    }
    Shortcut.values().forEach { slot ->
        val chosen = remember(revision, slot) { slot.chosen(context) }
        val label = remember(revision, slot, SkyPrefs.navProvider) {
            val pm = context.packageManager
            if (chosen != null) runCatching { pm.getActivityInfo(chosen, 0).loadLabel(pm).toString() }
                .getOrDefault("Simge değişti")
            else if (slot == Shortcut.MUSIC) "YouTube Music"
            else if (preferredYandex(context) == "yandexnavi") "Yandex Navigasyon" else "Yandex Haritalar"
        }
        Text(slot.label + " → " + label, fontSize = 16.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledTonalButton(onClick = { picker = slot }) { Text("Simge seç") }
            OutlinedButton(onClick = { slot.open(context) }) { Text("Aç") }
            if (chosen != null) TextButton(onClick = { slot.bind(context, null); revision++ }) { Text("Sıfırla") }
        }
    }
    Text("Seçtiğiniz simge tek dokunuşla açılır. Rota hedefi için Harici navigasyon uygulaması ayarını kullanın.", fontSize = 13.sp)
    if (!remember(revision) { isInstalled(context, "com.google.android.gms") })
        Text("Google Play Hizmetleri bulunamadı. YouTube Music oturumu veya oynatma çalışmayabilir.", fontSize = 13.sp)
    picker?.let { slot ->
        AppPickerDialog(onPick = { entry ->
            slot.bind(context, entry)
            revision++
            picker = null
        }, onDismiss = { picker = null })
    }
}
