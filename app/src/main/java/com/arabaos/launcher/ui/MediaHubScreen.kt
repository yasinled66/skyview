package com.arabaos.launcher.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arabaos.launcher.media.ContinueHere
import com.arabaos.launcher.media.MediaLibrary
import com.arabaos.launcher.media.MusicWeb
import com.arabaos.launcher.media.Track
import com.arabaos.launcher.media.YtSearch
import com.arabaos.launcher.settings.MediaSource
import com.arabaos.launcher.settings.SkyUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** Listede kendi kaydettiklerimiz için özel anahtarlar (arama değildir) */
private const val SAVED = "@kayitli"
private const val RECENT = "@son"

/** Medya panelinde hangi görünümün açık olduğu; sekme değiştirince kaybolmaz */
internal object MediaNav {
    var youtube by mutableStateOf(false)
    /** Web oynatıcısının sayfası (video) görünür */
    var player by mutableStateOf(false)
    var nowPlaying by mutableStateOf(false)
    /** Hesaplı tarayıcı, YouTube Music uygulaması ve teşhis bilgisi */
    var account by mutableStateOf(false)
    var musicKey by mutableStateOf("türkçe pop şarkılar")
    var videoKey by mutableStateOf("haberler bugün")
    val results = mutableStateMapOf<String, YtSearch.Result>()

    fun show(youtube: Boolean, player: Boolean) {
        this.youtube = youtube; this.player = player; nowPlaying = false; account = false
    }
}

private val MUSIC_CHIPS = listOf("Türkçe Pop" to "türkçe pop şarkılar", "Yeni çıkanlar" to "yeni çıkan şarkılar", "Nostalji" to "nostalji türkçe şarkılar",
    "Rock" to "türkçe rock şarkılar", "Rap" to "türkçe rap", "Arabesk" to "arabesk şarkılar", "Yol müziği" to "yol şarkıları karışık")
private val VIDEO_CHIPS = listOf("Gündem" to "haberler bugün", "Komedi" to "komedi skeç", "Spor" to "maç özetleri", "Otomobil" to "otomobil inceleme",
    "Belgesel" to "belgesel türkçe", "Çocuk" to "çizgi film türkçe")

/** Multimedya: üstte kaynak sekmeleri, ortada liste ya da oynatıcı, altta küçük oynatıcı. Harita solunda kalır. */
@Composable
internal fun MultimediaScreen(modifier: Modifier, onClose: () -> Unit) {
    val m = rememberMedia()
    val blocked = MusicWeb.state.collectAsStateWithLifecycle().value.blocked
    // Oturum isteyen şarkı için boş oynatıcı gösterilmez; uyarı ve seçenekler görünür kalır
    val current = MusicWeb.current.collectAsStateWithLifecycle().value.takeIf { !blocked }
    LaunchedEffect(blocked) { if (blocked) MediaNav.nowPlaying = false }
    // Oturumlu tarayıcı varsa sorulmaz: aynı şarkı orada açılır
    val ctx = LocalContext.current; val locked = LocalDriveLock.current
    val refused = MusicWeb.state.collectAsStateWithLifecycle().value.blockedId
    LaunchedEffect(refused, locked) {
        if (refused != null && !locked && MusicBrowser.playInside(ctx, refused, MusicWeb.videoOpen)) {
            MusicBrowser.inAppBlocked = true
            com.arabaos.launcher.car.CarBridge.say("YouTube oturum istedi; şarkı hesabınızın açık olduğu tarayıcıda açılıyor. Kendiliğinden çalmazsa oynat düğmesine dokunun.")
        }
    }
    // Görünen sekme: kullanıcının seçtiği kaynak; seçmediyse çalan kaynak, o da yoksa YouTube Music
    val shown = SkyUi.mediaSource.takeIf { it != MediaSource.NONE } ?: m.source.takeIf { it != MediaSource.NONE } ?: MediaSource.YTMUSIC
    val video = MediaNav.youtube
    LaunchedEffect(Unit) { MediaLibrary.load() }
    Box(modifier.skyCard(20.dp)) {
        Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("YouTube", video) { MediaNav.show(youtube = true, player = false) }
                    listOf(MediaSource.YTMUSIC, MediaSource.RADIO, MediaSource.BLUETOOTH, MediaSource.USB, MediaSource.SPOTIFY, MediaSource.OTHER).forEach { s ->
                        Chip(s.title, !video && s == shown) { MediaNav.show(youtube = false, player = false); SkyUi.saveSource(s) }
                    }
                }
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Medya panelini kapat") }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (video || shown == MediaSource.YTMUSIC) WebMedia(video)
                else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MediaPermissionChip()
                    when (shown) {
                        MediaSource.RADIO -> { CarRadioCard(m); RadioPanel(onClose = null, modifier = Modifier.weight(1f).fillMaxWidth()) }
                        // USB listesi kendi kaydırmasını yapar; dıştan kaydırma eklenirse çöker
                        else -> Column(Modifier.weight(1f).fillMaxWidth().then(if (shown == MediaSource.USB) Modifier else Modifier.verticalScroll(rememberScrollState())).padding(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            when (shown) {
                                MediaSource.BLUETOOTH -> { ContinueButton(m); BluetoothDetail(m) }
                                MediaSource.SPOTIFY -> SpotifyDetail(m)
                                MediaSource.USB -> UsbSource()
                                else -> OtherSources()
                            }
                        }
                    }
                }
            }
            if (current != null || m.state.title != null) MiniBar(m, current)
        }
        if (MediaNav.nowPlaying) NowPlaying(m, current)
    }
}

@Composable
private fun Chip(label: String, on: Boolean, click: () -> Unit) {
    Text(label, fontSize = 15.sp, maxLines = 1, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
        color = if (on) OnAccent else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) SkyCyan else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = click).padding(horizontal = 16.dp, vertical = 10.dp))
}

/** Telefondaki (Bluetooth) şarkıyı araçta açar; aynı saniyeden sürmesi kesin değildir */
@Composable
private fun ContinueButton(m: MediaUi) {
    val ctx = LocalContext.current
    val query = ContinueHere.query(m.state.title, m.state.artist) ?: return
    if (m.source != MediaSource.BLUETOOTH && m.source != MediaSource.OTHER) return
    FilledTonalButton(onClick = {
        val position = m.state.positionMs ?: 0L; val duration = m.state.durationMs ?: 0L
        if (m.state.isPlaying) m.hub.bridge(m.source)?.pause()
        continueOnCar(ctx, query, position, duration)
    }, modifier = Modifier.height(56.dp)) { Text("Burada devam et", fontSize = 17.sp, maxLines = 1) }
}

/** Oynatıcının web sayfası. Liste üstte dururken de gerçek bir pencerede kalır. */
@Composable
private fun PlayerHost(modifier: Modifier) {
    val started by MusicWeb.started.collectAsStateWithLifecycle()
    if (started) AndroidView(
        factory = { c -> FrameLayout(c) },
        update = { box -> MusicWeb.start(box.context); if (box.childCount == 0) MusicWeb.attach()?.let { box.addView(it, ViewGroup.LayoutParams(-1, -1)) } },
        onRelease = { box -> if (box.childCount > 0) MusicWeb.detach(box.context) },
        modifier = modifier,
    )
}

/** YouTube ve YT Music sekmelerinin içi */
@Composable
private fun WebMedia(video: Boolean) {
    val started by MusicWeb.started.collectAsStateWithLifecycle()
    val notice by MusicWeb.notice.collectAsStateWithLifecycle()
    val web by MusicWeb.state.collectAsStateWithLifecycle()
    val locked = LocalDriveLock.current
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        notice?.let { Text(it, fontSize = 14.sp, color = SkyDanger) }
        // Sürüşte seçim kapalıdır; seçenekler araç durunca görünür
        if (!locked) web.blockedId?.let { BlockedSongOffer(it) }
        if (MediaNav.account) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip("‹ Listeye dön", false) { MediaNav.account = false }
                MediaPermissionChip()
            }
            YtMusicPane(Modifier.weight(1f).fillMaxWidth())
        } else {
        val watching = MediaNav.player && started && !locked && !web.blocked
        if (watching) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("‹ Listeye dön", false) { MediaNav.player = false }
            Chip("Sayfada geri", false) { MusicWeb.back() }
            Chip("Kapat", false) { MusicWeb.stop(); MediaNav.player = false }
        }
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(14.dp))) {
            PlayerHost(Modifier.fillMaxSize())
            if (!watching) Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                if (locked) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text((if (web.blocked) "Bu şarkı çalmıyor." else "Müzik çalmaya devam eder.") + "\nSeçim yapmak için aracı durdurun.", fontSize = 18.sp)
                } else Browse(video)
            }
        }
        }
    }
}

@Composable
private fun Browse(video: Boolean) {
    val ctx = LocalContext.current
    val saved by MediaLibrary.saved.collectAsStateWithLifecycle()
    val recent by MediaLibrary.recent.collectAsStateWithLifecycle()
    val key = if (video) MediaNav.videoKey else MediaNav.musicKey
    val chips = if (video) VIDEO_CHIPS else MUSIC_CHIPS
    var typed by remember(video) { mutableStateOf("") }
    fun choose(k: String) { if (video) MediaNav.videoKey = k else MediaNav.musicKey = k }
    fun search() { typed.trim().takeIf { it.isNotEmpty() && !it.startsWith("@") }?.let { choose(it) } }

    val result: YtSearch.Result? = when (key) {
        SAVED -> YtSearch.Result.Ok(saved)
        RECENT -> YtSearch.Result.Ok(recent)
        else -> MediaNav.results[key]
    }
    LaunchedEffect(key, result == null) {
        if (result == null) MediaNav.results[key] = withContext(Dispatchers.IO) { YtSearch.search(key) }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(typed, { typed = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(if (video) "YouTube'da video ara" else "Şarkı veya sanatçı ara") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = { if (typed.isNotBlank()) Text("Ara", color = SkyCyan, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { search() }.padding(12.dp)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { search() }))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            chips.forEach { (label, k) -> Chip(label, key == k) { choose(k) } }
            if (video) { Chip("Kaydettiklerim", key == SAVED) { choose(SAVED) }; Chip("Son izlenenler", key == RECENT) { choose(RECENT) } }
            Chip("Hesabım", false) { MediaNav.account = true }
        }
        val tracks = (result as? YtSearch.Result.Ok)?.tracks
        fun play(t: Track) {
            val list = tracks ?: return
            if (!video) SkyUi.saveSource(MediaSource.YTMUSIC)
            if (MusicBrowser.inAppBlocked && MusicBrowser.playInside(ctx, t.id, video)) { MediaLibrary.played(t); return }
            MusicWeb.open(ctx, t, list, video)
            if (video) MediaNav.player = true
        }
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!video) Column(Modifier.width(180.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Listelerim", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Shelf("Kaydettiklerim", saved.size, key == SAVED) { choose(SAVED) }
                Shelf("Son dinlenenler", recent.size, key == RECENT) { choose(RECENT) }
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                when {
                    result == null -> Text("Yükleniyor…", modifier = Modifier.align(Alignment.Center))
                    result is YtSearch.Result.Fail -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(result.why, fontSize = 15.sp, color = SkyDanger)
                        FilledTonalButton(onClick = { MediaNav.results.remove(key) }) { Text("Yeniden dene") }
                    }
                    tracks.isNullOrEmpty() -> Text(if (key == SAVED) "Henüz bir şey kaydetmediniz." else "Henüz bir şey açmadınız.", modifier = Modifier.align(Alignment.Center))
                    video -> LazyVerticalGrid(GridCells.Adaptive(200.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(tracks, key = { it.id }) { t -> VideoCard(t) { play(t) } }
                    }
                    else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(tracks, key = { it.id }) { t -> SongRow(t) { play(t) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun Shelf(title: String, count: Int, on: Boolean, click: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
        .clickable(onClick = click).padding(12.dp)) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("$count parça", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SongRow(t: Track, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = click).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Thumb(t.id, Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)))
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(t.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(t.channel, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(t.length, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun VideoCard(t: Track, click: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = click)) {
        Thumb(t.id, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        Text(t.title, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp))
        Text(listOf(t.channel, t.length).filter { it.isNotBlank() }.joinToString(" · "), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp))
    }
}

private val thumbs = LruCache<String, Bitmap>(60)

@Composable
private fun Thumb(id: String, modifier: Modifier) {
    val bitmap by produceState<Bitmap?>(thumbs.get(id), id) {
        value = thumbs.get(id) ?: withContext(Dispatchers.IO) {
            runCatching {
                val c = URL(YtSearch.thumb(id)).openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 8000
                try { c.inputStream.use { BitmapFactory.decodeStream(it) } } finally { c.disconnect() }
            }.getOrNull()?.also { thumbs.put(id, it) }
        }
    }
    Box(modifier.background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
        val b = bitmap
        if (b != null) Image(b.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(Icons.Filled.MusicNote, null, tint = SkyCyan)
    }
}

/** SkyView listesinden açılan parça çalıyorsa onun kapağı, değilse oturumun kapağı */
@Composable
private fun Art(m: MediaUi, current: Track?, sizeDp: Int) {
    if (current != null && m.source == MediaSource.YTMUSIC) Thumb(current.id, Modifier.size(sizeDp.dp).clip(RoundedCornerShape((sizeDp / 8).dp)))
    else Cover(m, sizeDp)
}

@Composable
private fun MiniBar(m: MediaUi, current: Track?) {
    val started by MusicWeb.started.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        Progress(m)
        Row(Modifier.fillMaxWidth().clickable { MediaNav.nowPlaying = true }.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Art(m, current, 56)
            Column(Modifier.weight(1f)) {
                Text(current?.title?.takeIf { m.state.title == null } ?: mediaTitle(m), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(current?.channel?.takeIf { m.state.title == null } ?: mediaSubtitle(m), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (started) IconButton(onClick = { showVideo() }) { Icon(Icons.Filled.Videocam, "Videoyu göster") }
            MediaButtons(m, 56)
        }
    }
}

private fun showVideo() {
    if (!MediaNav.youtube) SkyUi.saveSource(MediaSource.YTMUSIC)
    MediaNav.account = false; MediaNav.nowPlaying = false; MediaNav.player = true
}

@Composable
private fun NowPlaying(m: MediaUi, current: Track?) {
    val started by MusicWeb.started.collectAsStateWithLifecycle()
    val shuffle by MusicWeb.shuffle.collectAsStateWithLifecycle()
    val repeat by MusicWeb.repeat.collectAsStateWithLifecycle()
    val saved by MediaLibrary.saved.collectAsStateWithLifecycle()
    val web = started && m.source == MediaSource.YTMUSIC
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(Modifier.clickable { MediaNav.nowPlaying = false }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.KeyboardArrowDown, "Küçült")
                Text("  Şimdi çalıyor", fontSize = 16.sp)
            }
            Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Art(m, current, 220)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(current?.title?.takeIf { m.state.title == null } ?: mediaTitle(m), fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(current?.channel?.takeIf { m.state.title == null } ?: mediaSubtitle(m), fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val pos = m.state.positionMs; val dur = m.state.durationMs
                    if (web && pos != null && dur != null && dur > 0) {
                        var drag by remember { mutableStateOf<Float?>(null) }
                        Slider(value = drag ?: (pos.toFloat() / dur).coerceIn(0f, 1f), onValueChange = { drag = it },
                            onValueChangeFinished = { drag?.let { MusicWeb.seek((it * dur).toLong()) }; drag = null })
                    } else Progress(m)
                    if (pos != null && dur != null) Row(Modifier.fillMaxWidth()) {
                        Text(mmss(pos), fontSize = 13.sp, modifier = Modifier.weight(1f)); Text(mmss(dur), fontSize = 13.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (web) IconButton(onClick = { MusicWeb.toggleShuffle() }) { Icon(Icons.Filled.Shuffle, if (shuffle) "Karışık açık" else "Karışık kapalı", tint = if (shuffle) SkyCyan else MaterialTheme.colorScheme.onSurfaceVariant) }
                        MediaButtons(m, 72)
                        if (web) IconButton(onClick = { MusicWeb.toggleRepeat() }) { Icon(Icons.Filled.Repeat, if (repeat) "Tekrar açık" else "Tekrar kapalı", tint = if (repeat) SkyCyan else MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (current != null) {
                            val on = saved.any { it.id == current.id }
                            FilledTonalButton(onClick = { MediaLibrary.toggleSaved(current) }) {
                                Icon(if (on) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, null); Text(if (on) " Kaydedildi" else " Kaydet")
                            }
                        }
                        if (started) FilledTonalButton(onClick = { showVideo() }) { Icon(Icons.Filled.Videocam, null); Text(" Video") }
                    }
                    ContinueButton(m)
                }
            }
        }
    }
}
