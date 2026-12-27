package com.arabaos.launcher.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.arabaos.launcher.apps.AppRepo
import com.arabaos.launcher.update.CompanionApp
import com.arabaos.launcher.update.Updater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

internal val installRequest = MutableStateFlow<CompanionApp?>(null)

internal fun openYouTubeMusic(context: Context) = Shortcut.MUSIC.open(context)

internal fun openCompanion(context: Context, app: CompanionApp): String {
    cancelPendingSplit()
    if (AppRepo.launch(context, app.pkg)) return launchFeedback(context, app.label)
    if (!isInstalled(context, app.pkg)) {
        installRequest.value = app
        return app.label + " kurulumu"
    }
    val message = app.label + " açılamadı. Android uygulama ayarlarını kontrol edin."
    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    return message
}

@Composable
internal fun NativeInstallDialog() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val item = installRequest.collectAsState().value ?: return
    val supported = item.supports()
    val moving = (com.arabaos.launcher.drive.SpeedRepo.state.collectAsState().value.kmh ?: 0) > 0
    val alternative = !supported && item == CompanionApp.NAVI && CompanionApp.MAPS.supports()
    val info = when {
        moving -> "Kurulum için aracı park edin."
        alternative -> "Bu Navigasyon paketi 64 bit ARM gerektiriyor. Bu araçta Yandex Haritalar ile rota açabilirsiniz."
        !supported -> "Bu APK aracın işlemcisine uygun değil. Desteklenen işlemciler: " + android.os.Build.SUPPORTED_ABIS.joinToString()
        else -> (when (item) { CompanionApp.FIREFOX -> "Mozilla'nın kendi sunucusundan "; CompanionApp.OPERA -> "Opera'nın kendi sunucusundan "; else -> "Aptoide üzerinden " }) + item.version + " sürümü indirilecek (" + (item.size + 999999) / 1000000 + " MB). " +
            "Dosya özeti, paket adı ve yayıncı imzası doğrulanacak. Kurulumu Android ekranında onaylayın.\n\n" +
            if (item == CompanionApp.FIREFOX || item == CompanionApp.OPERA) "Kurulduktan sonra Multimedya → YT Music → Oturum aç'a dokunun; YouTube Music tarayıcıda açılır ve Google hesabınızla girebilirsiniz."
            else if (item == CompanionApp.MUSIC) "Oturum açma ve oynatma için Google Play Hizmetleri gerekebilir."
            else "Kurulumdan sonra rotalar bu uygulamada açılacak. Gömülü harita ayarınız değişmez."
    }
    AlertDialog(
        onDismissRequest = { installRequest.value = null },
        title = { Text(item.label) }, text = { Text(info) },
        confirmButton = {
            if (!moving && (supported || alternative)) Button(onClick = {
                if (alternative) installRequest.value = CompanionApp.MAPS
                else {
                    installRequest.value = null
                    scope.launch { Updater.installCompanion(context, item) }
                }
            }) { Text(if (alternative) "Yandex Haritalar" else "İndir ve kur") }
        },
        dismissButton = { TextButton(onClick = { installRequest.value = null }) { Text("Kapat") } }
    )
}
