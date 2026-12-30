package com.arabaos.launcher.ui

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.material.icons.filled.Map

import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.car.CarBridge
import com.arabaos.launcher.car.CarCommand
import com.arabaos.launcher.car.ClimateRepo

/** Temanın vurgu rengi (ad eski sürümden kaldı) */
val SkyCyan get() = Color(ThemeState.colors.accent)
val SkyGreen get() = Color(com.arabaos.launcher.settings.ThemeManager.ok(ThemeState.theme))

/** Temanın panel renginden ince kenarlı kart */
@Composable
fun Modifier.skyCard(radius: Dp = 18.dp, selected: Boolean = false): Modifier {
    val night = ThemeState.night
    val shape = RoundedCornerShape(radius)
    val p = ThemeState.colors
    fun m(a: Long, b: Long, t: Float) = Color(com.arabaos.launcher.settings.ThemeManager.mix(a, b, t))
    val colors = when {
        selected -> listOf(m(p.panel, p.accent, 0.30f), m(p.panel, p.accent, 0.16f))
        night -> listOf(m(p.panel, p.text, 0.05f), Color(p.panel), m(p.panel, p.background, 0.55f))
        else -> listOf(Color(p.panel), m(p.panel, p.background, 0.55f))
    }
    return this.clip(shape).background(Brush.verticalGradient(colors))
        .border(1.dp, if (selected) SkyCyan else MaterialTheme.colorScheme.outline, shape)
}

/** Renkli yuvarlak rozet içinde simge: düğmeler uzaktan rengiyle ayırt edilir. Seçiliyken dolu renk olur. */
@Composable
internal fun Badge(icon: ImageVector, tint: Color, on: Boolean, box: Dp, label: String? = null) {
    val dark = androidx.compose.ui.graphics.lerp(tint, Color.Black, 0.28f)
    Box(
        Modifier.size(box).clip(RoundedCornerShape(box * 0.34f))
            .background(if (on) Brush.linearGradient(listOf(tint, dark)) else Brush.linearGradient(listOf(tint.copy(alpha = .30f), tint.copy(alpha = .10f))))
            .border(1.dp, tint.copy(alpha = if (on) .9f else .35f), RoundedCornerShape(box * 0.34f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = if (on) Color.White else if (ThemeState.night) tint else dark, modifier = Modifier.size(box * 0.7f)) }
}

// ---------------- Sol menü ----------------

@Composable
fun NavRail(tab: Tab, onTab: (Tab) -> Unit, listening: Boolean, onMic: () -> Unit, modifier: Modifier = Modifier, radioOpen: Boolean = false, settingsOpen: Boolean = false, compact: Boolean = false, onSettings: () -> Unit = {}) {
    val context = LocalContext.current
    val media = com.arabaos.launcher.settings.SkyUi.mode == com.arabaos.launcher.settings.DashboardMode.MULTIMEDIA
    Column(modifier.width(78.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        NavItem(Icons.Filled.Home, "Harita", tab == Tab.Map && !media && !radioOpen && !settingsOpen) { if (SkyPrefs.yandexDrive) com.arabaos.launcher.settings.SkyUi.navClosed = false else com.arabaos.launcher.settings.SkyUi.embeddedNav = null; onTab(Tab.Map) }
        if (!compact) NavItem(Icons.Filled.Radio, "Radyo", radioOpen && !settingsOpen, Color(0xFFFFA726)) { onTab(Tab.Radio) }
        NavItem(Icons.Filled.MusicNote, "Medya", tab == Tab.Map && media && !settingsOpen, Color(0xFFAB7BFF)) { onTab(Tab.Music) }
        NavItem(Icons.Filled.PlayArrow, "YT Music", false, Color(0xFFFF4D4D)) { onTab(Tab.Music); openMusicPane(context) }
        NavItem(Icons.Filled.Map, "Yandex", com.arabaos.launcher.settings.SkyUi.embeddedNav != null && tab == Tab.Map && !settingsOpen, Color(0xFFFFC928)) {
            // Araç izin veriyorsa gerçek Yandex uygulaması harita alanında açılır; yoksa Yandex haritası, o da yoksa ayrı uygulama
            val real = if (com.arabaos.launcher.embed.Embed.usable(context)) com.arabaos.launcher.apps.SplitLauncher.preferredNav(context, SkyPrefs.navProvider) else null
            if (real != null) {
                cancelPendingSplit(); com.arabaos.launcher.settings.SkyUi.navClosed = false; com.arabaos.launcher.settings.SkyUi.embeddedNav = real
                onTab(Tab.Map); if (!compact) com.arabaos.launcher.settings.SkyUi.saveMode(com.arabaos.launcher.settings.DashboardMode.NAVIGATION)
            } else if (SkyPrefs.yandexKey.isBlank()) Shortcut.NAV.open(context) else {
                cancelPendingSplit()
                if (SkyPrefs.mapEngine != "yandex") SkyPrefs.saveMapEngine("yandex")
                onTab(Tab.Map); if (!compact) com.arabaos.launcher.settings.SkyUi.saveMode(com.arabaos.launcher.settings.DashboardMode.NAVIGATION)
            }
        }
        // Yandex'in yanındaki serbest düğme: kullanıcının seçtiği herhangi bir kurulu uygulama
        var picking by remember { mutableStateOf(false) }
        val extra = remember(Shortcut.revision.intValue, tab, settingsOpen) { Shortcut.EXTRA.appLabel(context) }
        if (!compact) NavItem(if (extra == null) Icons.Filled.Add else Icons.Filled.Star, extra ?: "Ekle", false, Color(0xFF4DB6AC)) { if (extra == null) picking = true else Shortcut.EXTRA.open(context) }
        if (picking) AppPickerDialog(onPick = { Shortcut.EXTRA.bind(context, it); picking = false }, onDismiss = { picking = false })
        NavItem(Icons.Filled.DirectionsCar, "Araç", tab == Tab.Car, Color(0xFF42A5F5)) { onTab(Tab.Car) }
        if (!compact) NavItem(Icons.Filled.Apps, "Uygulama", tab == Tab.Apps, Color(0xFF66BB6A)) { onTab(Tab.Apps) }
        if (compact) {
            var more by remember { mutableStateOf(false) }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).clickable { more = true },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Filled.MoreHoriz, "Diğer seçenekler")
                    Text("Diğer", fontSize = 13.sp)
                }
                androidx.compose.material3.DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                    fun close(action: () -> Unit) { more = false; action() }
                    androidx.compose.material3.DropdownMenuItem(text = { Text("Radyo") }, onClick = { close { onTab(Tab.Radio) } })
                    androidx.compose.material3.DropdownMenuItem(text = { Text("Uygulamalar") }, onClick = { close { onTab(Tab.Apps) } })
                    androidx.compose.material3.DropdownMenuItem(text = { Text(extra ?: "Kısayol ekle") }, onClick = { close { if (extra == null) picking = true else Shortcut.EXTRA.open(context) } })
                    androidx.compose.material3.DropdownMenuItem(text = { Text("Navigasyon modu") }, onClick = { close { onTab(Tab.Map); com.arabaos.launcher.settings.SkyUi.saveMode(com.arabaos.launcher.settings.DashboardMode.NAVIGATION) } })
                    androidx.compose.material3.DropdownMenuItem(text = { Text("Klasik görünüm") }, onClick = { close { SkyPrefs.saveSimpleDrive(false) } })
                }
            }
        }
        NavItem(Icons.Filled.Settings, "Ayarlar", settingsOpen, Color(0xFF90A4AE), onSettings)
        // "Hey SkyView" bekleniyorsa düğmede "Dinliyor" yazar (mikrofon açık olduğu görünsün)
        val wakeOn by com.arabaos.launcher.voice.VoiceController.wakeListening.collectAsStateWithLifecycle()
        NavItem(if (listening) Icons.Filled.MicOff else Icons.Filled.Mic, if (listening) "Dinliyor" else if (wakeOn) "Hey SkyView" else "Sesli", listening || wakeOn, Color(0xFFEC6FA9), onMic)
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.NavItem(icon: ImageVector, label: String, selected: Boolean, tint: Color = SkyCyan, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().weight(1f).then(if (selected) Modifier.skyCard(16.dp, true) else Modifier.clip(RoundedCornerShape(16.dp))).clickable(onClick = onClick).padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Badge(icon, tint, selected, 28.dp, label)
        Text(label, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
    }
}

// ---------------- P R N D ----------------

/** Vites renkleri: P mavi, R kırmızı, N sarı, D yeşil */
internal fun gearColor(g: String) = when (g) { "P" -> Color(0xFF3D8BFF); "R" -> Color(0xFFF44336); "N" -> Color(0xFFFFA000); else -> Color(0xFF2EB872) }

/** PRND göstergesi: seçili vites kendi renginde, büyük ve ışıklı. Vites okunamıyorsa hiçbir harf yanmaz, "—" yazar (P varsayılmaz). */
@Composable
fun GearPill(gear: String?, big: Boolean = false) {
    val size = if (big) com.arabaos.launcher.telemetry.DashboardLayout.GEAR_TEXT_SIZE_SP.sp else 19.sp
    val cell = if (big) 52.dp else 34.dp
    val lit by androidx.compose.animation.animateColorAsState(gear?.let(::gearColor) ?: Color.Transparent, label = "vites")
    Row(
        Modifier.skyCard(24.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, lit.copy(alpha = lit.alpha * .22f), Color.Transparent))).padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf("P", "R", "N", "D").forEach { g ->
            val on = g == gear
            Text(
                g, fontSize = size, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                color = if (on) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (gear == null) 0.35f else 0.6f),
                modifier = Modifier.width(cell).clip(RoundedCornerShape(14.dp))
                    .background(if (on) Brush.verticalGradient(listOf(lit, androidx.compose.ui.graphics.lerp(lit, Color.Black, .30f))) else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent)))
                    .padding(vertical = if (big) 4.dp else 2.dp),
            )
        }
        if (gear == null) Text("—", fontSize = size, fontWeight = FontWeight.Bold, color = SkyWarn,
            textAlign = TextAlign.Center, modifier = Modifier.width(if (big) 36.dp else 22.dp))
    }
}

/** Araç verisinin durumu: CANLI yeşil, DOĞRULANMADI/TEST/GÜNCEL DEĞİL sarı, diğerleri gri */
fun statusColor(s: com.arabaos.launcher.telemetry.DataStatus): Color = when (s) {
    com.arabaos.launcher.telemetry.DataStatus.LIVE -> SkyGreen
    com.arabaos.launcher.telemetry.DataStatus.UNVERIFIED, com.arabaos.launcher.telemetry.DataStatus.SIMULATED, com.arabaos.launcher.telemetry.DataStatus.STALE, com.arabaos.launcher.telemetry.DataStatus.WAITING -> SkyWarn
    else -> Color.Gray
}

// ---------------- Şarj halkası ----------------

/** Büyük şarj halkası. Şarj oluyorsa yeşil ve dolan kısımda dönen parıltı; okunamazsa boş halka. */
@Composable
fun SocRing(soc: Int?, charging: Boolean, modifier: Modifier = Modifier, plugged: Boolean = false, status: com.arabaos.launcher.telemetry.DataStatus = com.arabaos.launcher.telemetry.DataStatus.LIVE) {
    val pct = (soc ?: 0).coerceIn(0, 100) / 100f
    val color = when {
        charging -> SkyGreen
        soc == null -> Color.Gray
        soc <= 15 -> SkyDanger
        else -> SkyCyan
    }
    // Parıltı yalnızca şarjdayken çalışır; boşta ekran sürekli yeniden çizilmez
    val t = if (charging) rememberInfiniteTransition(label = "ring") else null
    val glow = t?.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "g")
    val pulse = t?.animateFloat(0.4f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "p")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(6.dp)) {
            val w = size.minDimension * 0.065f
            val d = size.minDimension - w
            val tl = Offset((size.width - d) / 2, (size.height - d) / 2)
            val sz = Size(d, d)
            drawArc(Color(0x557696A8), 135f, 270f, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
            // İç ölçek: her %10'da bir çizgi; dolu kısım renkli
            val r = d / 2 - w * 1.5f; val mid = Offset(this.size.width / 2, this.size.height / 2)
            for (i in 0..10) {
                val a = Math.toRadians(135.0 + 27.0 * i); val dx = kotlin.math.cos(a).toFloat(); val dy = kotlin.math.sin(a).toFloat()
                drawLine(if (soc != null && i <= pct * 10f) color.copy(alpha = .85f) else Color(0x557696A8), mid + Offset(dx * r, dy * r), mid + Offset(dx * (r - w * .7f), dy * (r - w * .7f)), w * .22f, StrokeCap.Round)
            }
            if (soc != null) {
                drawArc(color.copy(alpha = 0.13f), 135f, 270f * pct, false, tl, sz, style = Stroke(w * 2f, cap = StrokeCap.Round))
                drawArc(color, 135f, 270f * pct, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
                if (charging && pct > 0.02f) {
                    // Dolan yayın üzerinde ilerleyen açık yeşil parıltı
                    val a = 135f + 270f * pct * (glow?.value ?: 0f)
                    drawArc(Color(0xFFB9F6CA).copy(alpha = 0.9f), a - 6f, 12f, false, tl, sz, style = Stroke(w * 0.8f, cap = StrokeCap.Round))
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (charging) Icon(androidx.compose.material.icons.Icons.Filled.Bolt, null, tint = SkyGreen.copy(alpha = pulse?.value ?: 1f), modifier = Modifier.size(17.dp))
            Text(soc?.let { "%$it" } ?: "—", fontSize = com.arabaos.launcher.telemetry.DashboardLayout.BATTERY_TEXT_SIZE_SP.sp, fontWeight = FontWeight.Bold)
            Text(
                when { soc == null -> "Batarya"; charging -> "Şarj oluyor"; plugged -> "Kablo takılı"; else -> "Batarya" },
                fontSize = 14.sp, color = if (charging) SkyGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Canlı değilse açıkça yazar (TEST / DOĞRULANMADI)
            if (soc != null && status != com.arabaos.launcher.telemetry.DataStatus.LIVE) Text(com.arabaos.launcher.telemetry.DashboardLayout.statusLabel(status), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = statusColor(status))
        }
    }
}

// ---------------- Hızlı düğmeler ----------------

/**
 * Hızlı araç düğmeleri. Her basış CarBridge'e gider; komutlar kapalıysa bunu açıkça söyler.
 * Kapı kilidi yok (kapıya komut gönderilmez).
 */
@Composable
fun QuickRow(modifier: Modifier = Modifier, rows: Int = 1, narrow: Boolean = false) {
    val ctx = LocalContext.current
    fun send(c: CarCommand) { CarBridge.send(ctx, c) }
    LaunchedEffect(Unit) { ClimateRepo.start(ctx) }
    val cl by ClimateRepo.state.collectAsStateWithLifecycle()
    val tiles = mutableListOf<@Composable (Modifier) -> Unit>()
    run {
        val hid = SkyPrefs.hiddenQuick
        if ("trunk" !in hid) tiles += { w -> MenuTile(Icons.Filled.Luggage, "Bagaj", w, listOf("Bagajı aç" to { send(CarCommand.TrunkOpen) }, "Bagajı kapat" to { send(CarCommand.TrunkClose) }), tint = Color(0xFFFFA726)) }
        if ("ac" !in hid) tiles += { w -> QTile(Icons.Filled.Air, "Klima", w, on = cl?.power == true) { send(CarCommand.AcPower(cl?.power != true)) } }
        if ("seatheat" !in hid) tiles += { w -> MenuTile(Icons.Filled.Whatshot, "Koltuk Isıtma", w, listOf(
            "Sürücü ısıtma aç" to { send(CarCommand.Seat(true, true, 1)) }, "Sürücü ısıtma kapat" to { send(CarCommand.Seat(true, true, 0)) },
            "Yolcu ısıtma aç" to { send(CarCommand.Seat(false, true, 1)) }, "Yolcu ısıtma kapat" to { send(CarCommand.Seat(false, true, 0)) },
        ), tint = Color(0xFFFF7043)) }
        if ("seatcool" !in hid) tiles += { w -> MenuTile(Icons.Filled.AcUnit, "Koltuk Soğutma", w, listOf(
            "Sürücü soğutma aç" to { send(CarCommand.Seat(true, false, 1)) }, "Sürücü soğutma kapat" to { send(CarCommand.Seat(true, false, 0)) },
            "Yolcu soğutma aç" to { send(CarCommand.Seat(false, false, 1)) }, "Yolcu soğutma kapat" to { send(CarCommand.Seat(false, false, 0)) },
        ), tint = SkyCyan) }
        if ("seat" !in hid) tiles += { w -> QTile(Icons.Filled.EventSeat, "Koltuk Ayarı", w, tint = Color(0xFFAB7BFF)) { CarBridge.openSeat(ctx) } }
        if ("recirc" !in hid) tiles += { w -> QTile(Icons.Filled.Autorenew, "Sirkülasyon", w, tint = Color(0xFF4DB6AC)) { send(CarCommand.FreshAir) } }
        if ("regen" !in hid) tiles += { w -> MenuTile(Icons.Filled.Eco, "Rejen", w, listOf(0, 25, 50, 75, 100).map { l -> "Rejen $l" to { send(CarCommand.Regen(l)) } }, tint = SkyGreen) }
        if ("outlet" !in hid) tiles += { w ->
            // Yeşil yalnızca aracın kendi düğmesinden "açık" okunduysa
            val outlet by CarBridge.outlet.collectAsStateWithLifecycle()
            QTile(Icons.Filled.Power, if (outlet == true) "220 V açık" else "220 V", w, on = outlet == true, tint = if (outlet == true) SkyGreen else Color(0xFFFFC928)) { send(CarCommand.Outlet220V) }
        }
    }
    val perRow = ((tiles.size + rows - 1) / rows).coerceAtLeast(1)
    Column(modifier.fillMaxWidth().height(if (narrow) com.arabaos.launcher.telemetry.DashboardLayout.MEDIA_HEIGHT_DP.dp else if (rows == 1) 64.dp else 104.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        tiles.chunked(perRow).forEach { chunk -> androidx.compose.runtime.CompositionLocalProvider(LocalCompactTile provides (rows > 1), LocalNarrowTile provides narrow) {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                chunk.forEach { it(Modifier.weight(1f)) }
                repeat(perRow - chunk.size) { Spacer(Modifier.weight(1f)) }
            }
        } }
    }
}

private val LocalCompactTile = androidx.compose.runtime.staticCompositionLocalOf { false }
/** Dar kutucuk: yazı küçük ve iki satıra bölünebilir (medya kartının yanındaki tek sıra) */
private val LocalNarrowTile = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
private fun QTile(icon: ImageVector, label: String, modifier: Modifier, on: Boolean = false, tint: Color = SkyCyan, onClick: () -> Unit) {
    // İki sıralı kısayolda simge ve yazı yan yana (yükseklik az)
    if (LocalCompactTile.current) {
        Row(modifier.fillMaxHeight().skyCard(12.dp, on).clickable(onClick = onClick).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Badge(icon, tint, on, 28.dp)
            Text(" " + label, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        return
    }
    Column(
        modifier.fillMaxHeight().skyCard(14.dp, on).clickable(onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        val narrow = LocalNarrowTile.current
        Badge(icon, tint, on, if (narrow) 34.dp else 36.dp)
        Text(label, fontSize = if (narrow) 11.sp else 14.sp, lineHeight = if (narrow) 13.sp else 18.sp, maxLines = if (narrow) 2 else 1,
            textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MenuTile(icon: ImageVector, label: String, modifier: Modifier, items: List<Pair<String, () -> Unit>>, tint: Color = SkyCyan) {
    var open by remember { mutableStateOf(false) }
    Box(modifier.fillMaxHeight()) {
        QTile(icon, label, Modifier.fillMaxSize(), tint = tint) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items.forEach { (t, a) -> DropdownMenuItem(text = { Text(t) }, onClick = { open = false; a() }) }
        }
    }
}

// ---------------- Klima şeridi ----------------

/** Alt klima şeridi: değerler aracın klima verisinden okunur, okunamazsa "—" */
@Composable
fun ClimateBar(modifier: Modifier = Modifier, onDetail: () -> Unit = {}) {
    val ctx = LocalContext.current
    fun send(c: CarCommand) { CarBridge.send(ctx, c) }
    LaunchedEffect(Unit) { ClimateRepo.start(ctx) }
    val cl by ClimateRepo.state.collectAsStateWithLifecycle()
    fun t(v: Float?) = v?.let { String.format(java.util.Locale.US, "%.1f°", it) } ?: "—°"
    Row(modifier.fillMaxWidth().height(64.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        // Klima aç/kapat: durum kartının içinde yuvarlak düğme; açıkken dolu renkli (karta dokununca da aç/kapat)
        Row(Modifier.weight(1.1f).fillMaxHeight().skyCard(30.dp, cl?.power == true).clickable { send(CarCommand.AcPower(cl?.power != true)) }.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(26.dp)).background(if (cl?.power == true) SkyCyan else MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.PowerSettingsNew, "Klima aç/kapat", tint = if (cl?.power == true) OnAccent else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                cl?.let { (if (it.power) "Klima açık" else "Klima kapalı") + (if (it.auto) " · AUTO" else "") + (if (it.compressor) " · A/C" else "") } ?: "Klima: veri alınamadı",
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
            )
            Text("İç ${t(cl?.inside)}   Dış ${t(cl?.outside)}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        // Ayrıntılı klima ekranı (Araç > Klima)
        Text("Ayrıntı ›", fontSize = 14.sp, color = SkyCyan, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onDetail() }.padding(8.dp))
        }
        StepPill(Modifier.weight(1.2f), t(cl?.setTemp), null, { send(CarCommand.TempStep(false)) }, { send(CarCommand.TempStep(true)) })
        StepPill(Modifier.weight(1f), cl?.fan?.toString() ?: "—", Icons.Filled.Air, { send(CarCommand.FanStep(false)) }, { send(CarCommand.FanStep(true)) })
        Row(Modifier.weight(1f).fillMaxHeight().skyCard(30.dp), verticalAlignment = Alignment.CenterVertically) {
            DefrostBtn("Ön", cl?.frontDefrost == true, Modifier.weight(1f)) { send(CarCommand.FrontDefrost) }
            DefrostBtn("Arka", cl?.rearDefrost == true, Modifier.weight(1f)) { send(CarCommand.RearDefrost) }
        }
    }
}

@Composable
private fun StepPill(modifier: Modifier, value: String, icon: ImageVector?, minus: () -> Unit, plus: () -> Unit) {
    Row(modifier.fillMaxHeight().skyCard(30.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
        Icon(Icons.Filled.Remove, "Azalt", modifier = Modifier.size(56.dp).clip(RoundedCornerShape(28.dp)).clickable(onClick = minus).padding(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Icon(icon, null, modifier = Modifier.size(24.dp).padding(end = 4.dp))
            Text(value, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
        }
        Icon(Icons.Filled.Add, "Artır", modifier = Modifier.size(56.dp).clip(RoundedCornerShape(28.dp)).clickable(onClick = plus).padding(14.dp))
    }
}

@Composable
private fun DefrostBtn(label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxHeight().clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Filled.Window, null, tint = if (on) Color(0xFFFF9800) else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(26.dp))
        Text(label, fontSize = 13.sp)
    }
}
