package com.arabaos.launcher.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arabaos.launcher.car.CarBridge
import com.arabaos.launcher.car.CarCommand
import com.arabaos.launcher.car.ClimateRepo
import com.arabaos.launcher.settings.DashboardMode
import com.arabaos.launcher.settings.SkyUi
import java.util.Locale

internal enum class DockItem(val title: String, val icon: ImageVector) {
    DRIVE("Sürüş", Icons.Filled.Navigation), YANDEX("Yandex", Icons.Filled.Map), MUSIC("Müzik", Icons.Filled.MusicNote),
    CLIMATE("Klima", Icons.Filled.AcUnit), CAR("Araç", Icons.Filled.DirectionsCar), APPS("Uygulama", Icons.Filled.Apps),
    SETTINGS("Ayarlar", Icons.Filled.Settings),
}

internal val dockShape = RoundedCornerShape(20.dp)
private val keyShape = RoundedCornerShape(14.dp)
private val tr = Locale("tr")

/** Harita düğmesi: gömülü Yandex sürüşte kendiliğinden açılıyorsa ona, değilse SkyView haritasına döner */
internal fun openMapHome(onTab: (Tab) -> Unit) {
    if (SkyPrefs.yandexDrive) SkyUi.navClosed = false else SkyUi.embeddedNav = null
    onTab(Tab.Map)
}

/** Araç izin veriyorsa gerçek Yandex uygulaması harita alanında açılır; yoksa Yandex haritası, o da yoksa ayrı uygulama */
internal fun openYandex(context: Context, simple: Boolean, onTab: (Tab) -> Unit) {
    val real = if (com.arabaos.launcher.embed.Embed.usable(context)) com.arabaos.launcher.apps.SplitLauncher.preferredNav(context, SkyPrefs.navProvider) else null
    if (real == null && SkyPrefs.yandexKey.isBlank()) { Shortcut.NAV.open(context); return }
    cancelPendingSplit()
    if (real != null) { SkyUi.navClosed = false; SkyUi.embeddedNav = real }
    else if (SkyPrefs.mapEngine != "yandex") SkyPrefs.saveMapEngine("yandex")
    onTab(Tab.Map)
    if (!simple) SkyUi.saveMode(DashboardMode.NAVIGATION)
}

/** Sade görünümün alt çubuğu: solda sıcaklık, sağda bütün ekranlar. Yerleri hiç değişmez. */
@Composable
internal fun SkyDock(selected: DockItem, climateWidth: Dp, listening: Boolean, onMic: () -> Unit, modifier: Modifier = Modifier, onItem: (DockItem) -> Unit) {
    Row(modifier.fillMaxWidth().height(80.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DockClimate(Modifier.width(climateWidth).fillMaxHeight()) { onItem(DockItem.CLIMATE) }
        Row(Modifier.weight(1f).fillMaxHeight().clip(dockShape).background(MaterialTheme.colorScheme.surface).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            DockItem.entries.forEach { item -> DockKey(item.icon, item.title, item == selected, Modifier.weight(1f)) { onItem(item) } }
            val wake by com.arabaos.launcher.voice.VoiceController.wakeListening.collectAsStateWithLifecycle()
            DockKey(if (listening) Icons.Filled.MicOff else Icons.Filled.Mic, if (listening) "Dinliyor" else "Sesli", listening, Modifier.weight(1f),
                tint = if (wake) SkyCyan else null, onClick = onMic)
        }
    }
}

@Composable
private fun DockKey(icon: ImageVector, label: String, on: Boolean, modifier: Modifier, tint: Color? = null, onClick: () -> Unit) {
    val color = if (on) OnAccent else tint ?: MaterialTheme.colorScheme.onSurface
    Column(modifier.fillMaxHeight().clip(keyShape).background(if (on) SkyCyan else Color.Transparent).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(28.dp))
        Text(label, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Sıcaklık her ekranda el altında. Değer araçtan okunamıyorsa düğmeler kapalıdır, sayı uydurulmaz. */
@Composable
private fun DockClimate(modifier: Modifier, onOpen: () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { ClimateRepo.start(ctx) }
    val c by ClimateRepo.state.collectAsStateWithLifecycle()
    val temp = c?.setTemp?.takeIf { it in 5f..45f }
    Row(modifier.clip(dockShape).background(MaterialTheme.colorScheme.surface).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        SkyKey(Icons.Filled.Remove, "Sıcaklığı azalt", 60.dp, enabled = temp != null) { CarBridge.send(ctx, CarCommand.TempStep(false)) }
        Column(Modifier.weight(1f).fillMaxHeight().clip(keyShape).clickable(onClick = onOpen),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(temp?.let { "%.1f°".format(tr, it) } ?: "Klima", fontSize = if (temp != null) 30.sp else 22.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(climateLine(c), fontSize = 14.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SkyKey(Icons.Filled.Add, "Sıcaklığı artır", 60.dp, enabled = temp != null) { CarBridge.send(ctx, CarCommand.TempStep(true)) }
    }
}

internal fun climateLine(c: ClimateRepo.Climate?): String = when {
    c == null -> "Veri yok"
    !c.power -> "Kapalı"
    else -> listOfNotNull("Açık", c.fan?.let { "Fan $it" }).joinToString(" · ")
}

/** Yeni görünümün kare düğmesi */
@Composable
internal fun SkyKey(icon: ImageVector, desc: String, size: Dp, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(modifier.size(size).alpha(if (enabled) 1f else .4f).clip(keyShape).background(MaterialTheme.colorScheme.surfaceVariant)
        .clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, Modifier.size(size * .46f))
    }
}

/** Yazılı, geniş düğme; [on] iken vurgu rengiyle dolar */
@Composable
internal fun SkyTile(label: String, modifier: Modifier = Modifier, icon: ImageVector? = null, on: Boolean = false, onClick: () -> Unit) {
    val color = if (on) OnAccent else MaterialTheme.colorScheme.onSurface
    Row(modifier.heightIn(min = 56.dp).clip(keyShape).background(if (on) SkyCyan else MaterialTheme.colorScheme.surfaceVariant)
        .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(24.dp))
        Text(label, color = color, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Uygulama ekranının başındaki SkyView kısayolları; altında kurulu uygulamalar */
@Composable
internal fun SimpleApps(onRadio: () -> Unit, onMusic: () -> Unit, onWideMap: () -> Unit) {
    val ctx = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    val extra = remember(Shortcut.revision.intValue) { Shortcut.EXTRA.appLabel(ctx) }
    Column(Modifier.fillMaxSize()) {
        val gap = Arrangement.spacedBy(8.dp)
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalArrangement = gap) {
            Row(horizontalArrangement = gap) {
                SkyTile("Radyo", Modifier.weight(1f), Icons.Filled.Radio, onClick = onRadio)
                SkyTile("YT Music", Modifier.weight(1f), Icons.Filled.PlayArrow, onClick = onMusic)
                SkyTile(extra ?: "Kısayol ekle", Modifier.weight(1f), if (extra == null) Icons.Filled.Add else Icons.Filled.Star) {
                    if (extra == null) picking = true else Shortcut.EXTRA.open(ctx)
                }
            }
            Row(horizontalArrangement = gap) {
                SkyTile("Geniş harita", Modifier.weight(1f), Icons.Filled.Fullscreen, onClick = onWideMap)
                SkyTile("Klasik görünüm", Modifier.weight(1f), Icons.Filled.VerticalSplit) { SkyPrefs.saveSimpleDrive(false) }
            }
        }
        Box(Modifier.weight(1f)) { AppsScreen() }
    }
    if (picking) AppPickerDialog(onPick = { Shortcut.EXTRA.bind(ctx, it); picking = false }, onDismiss = { picking = false })
}
