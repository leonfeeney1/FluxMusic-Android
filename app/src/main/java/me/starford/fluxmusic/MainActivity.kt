package me.starford.fluxmusic

import android.Manifest
import android.content.ContentUris
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image as CImage
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FluxApp() }
    }
}

fun accentColor(a: Accent): Color = when (a) {
    Accent.ElectricBlue -> Color(0xFF2E7CF6); Accent.Cyan -> Color(0xFF22D3EE)
    Accent.Violet -> Color(0xFF8B5CF6); Accent.Coral -> Color(0xFFFF6B5E)
    Accent.Lime -> Color(0xFFA3E635); Accent.Amber -> Color(0xFFF59E0B)
}
fun bgColors(t: AppTheme): Pair<Color, Color> = when (t) {
    AppTheme.Black -> Color(0xFF050505) to Color(0xFF141414)
    AppTheme.White -> Color(0xFFF6F7FB) to Color(0xFFFFFFFF)
    AppTheme.Blue -> Color(0xFF05070D) to Color(0xFF0B1B33)
    AppTheme.Midnight -> Color(0xFF070812) to Color(0xFF1B1040)
    AppTheme.Sunset -> Color(0xFF160A12) to Color(0xFF3B1230)
}
fun fmt(ms: Long): String { if (ms <= 0) return "0:00"; val s = ms / 1000; return "${s / 60}:${(s % 60).toString().padStart(2, '0')}" }

@Composable
fun FluxApp() {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    var prefs by remember { mutableStateOf(store.loadPrefs()) }
    var tab by remember { mutableStateOf(Tab.Home) }
    var showSettings by remember { mutableStateOf(false) }
    var showPlayer by remember { mutableStateOf(false) }
    var route by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }

    val restored = remember { store.loadImported() }
    var tracks by remember { mutableStateOf(restored?.tracks ?: emptyList()) }
    var liked by remember { mutableStateOf(restored?.liked ?: emptySet()) }
    var playlists by remember { mutableStateOf(restored?.playlists ?: listOf(Playlist("favs", "Favourites"))) }
    var history by remember { mutableStateOf(restored?.history ?: emptyList()) }
    var searches by remember { mutableStateOf(restored?.searches ?: emptyList()) }

    val player = remember { PlayerHolder.get(ctx) }
    var current by remember { mutableStateOf<Track?>(null) }
    var queue by remember { mutableStateOf<List<Track>>(emptyList()) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var shuffle by remember { mutableStateOf(false) }
    var repeat by remember { mutableStateOf(false) }

    
    LaunchedEffect(current, playing) {
        while (true) { position = player.currentPosition.coerceAtLeast(0)
            duration = player.duration.takeIf { it > 0 } ?: (current?.durationMs ?: 0)
            playing = player.isPlaying; delay(500) }
    }
    fun persist() { store.savePrefs(prefs); store.saveLibrary(tracks, liked, playlists, history, searches) }
    fun updatePrefs(p: Prefs) { prefs = p; store.savePrefs(p); player.setPlaybackSpeed(p.playbackSpeed); applyEq(player, p.eqPreset) }
    LaunchedEffect(prefs.sleepTimerMin) {
        if (prefs.sleepTimerMin > 0) { delay(prefs.sleepTimerMin * 60000L); player.pause(); notice = "Sleep timer paused playback" }
    }

    val scope = rememberCoroutineScope()
    fun play(track: Track, from: List<Track> = tracks) {
        if (track.id.startsWith("addon:") && !track.uri.startsWith("http")) {
            notice = "Loading stream…"
            scope.launch { runCatching { Streaming.resolve(prefs.addonUrl, track, prefs.streamQuality) }
                .onSuccess { play(it, from.map { t -> if (t.id == it.id) it else t }) }
                .onFailure { notice = "Stream failed: ${it.message}" } }
            return
        }
        if (track.id.startsWith("addon:") && tracks.none { it.id == track.id }) {
            tracks = tracks + track; persist()
        }
        queue = if (shuffle) from.shuffled() else from
        val start = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        player.setMediaItems(queue.map { t ->
            MediaItem.Builder().setUri(t.uri).setMediaId(t.id)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(t.title).setArtist(t.artist).setAlbumTitle(t.album).build()).build()
        }, start, 0)
        player.repeatMode = if (repeat) ExoPlayer.REPEAT_MODE_ALL else ExoPlayer.REPEAT_MODE_OFF
        player.setPlaybackSpeed(prefs.playbackSpeed); player.prepare(); player.play()
        current = track; playing = true
        history = (listOf(PlayEvent(track.id, track.title, track.artist, System.currentTimeMillis())) + history).take(1000)
        store.saveLibrary(tracks, liked, playlists, history, searches)
    }
    fun syncCurrent() {
        val id = player.currentMediaItem?.mediaId ?: return
        queue.firstOrNull { it.id == id }?.let { current = it }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) { val found = scanDevice(ctx); if (found.isNotEmpty()) {
            tracks = (tracks + found).distinctBy { it.id }; notice = "Found ${found.size} songs on this device"; persist()
        } else notice = "No audio found on this device yet" } else notice = "Permission needed to scan device music"
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val added = uris.map { uri ->
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            Track(uri.toString(), uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Imported track",
                "Local file", "", uri.toString())
        }
        if (added.isNotEmpty()) { tracks = (tracks + added).distinctBy { it.id }; notice = "Imported ${added.size} track(s)"; persist() }
    }
    val backupExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(store.exportJson(tracks, liked, playlists, history, searches, prefs).toByteArray()) }
            notice = "Backup saved"
        }.onFailure { notice = "Backup failed: ${it.message}" }
    }
    val backupImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val json = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
            val imp = store.parseImport(json) ?: error("Not a FluxMusic backup")
            tracks = (tracks + imp.tracks).distinctBy { it.id }; liked = liked + imp.liked
            playlists = (playlists + imp.playlists).distinctBy { it.id }
            history = (imp.history + history).distinctBy { it.trackId to it.at }.sortedByDescending { it.at }
            searches = (imp.searches + searches).distinct(); notice = "Backup restored (merged, nothing deleted)"; persist()
        }.onFailure { notice = "Restore failed: ${it.message}" }
    }

    val accent = accentColor(prefs.accent)
    val (bg, surface) = bgColors(prefs.theme)
    val light = prefs.theme == AppTheme.White
    val scheme = if (light) lightColorScheme(primary = accent, background = bg, surface = surface)
                 else darkColorScheme(primary = accent, background = bg, surface = surface)
    MaterialTheme(colorScheme = scheme, typography = Typography().let { t ->
        t.copy(bodyLarge = t.bodyLarge.copy(fontSize = 16.sp * prefs.fontScale),
               titleLarge = t.titleLarge.copy(fontSize = 22.sp * prefs.fontScale)) }) {
        Scaffold(
            containerColor = bg,
            bottomBar = {
                Column {
                    current?.let { if (!showPlayer) MiniPlayer(it, playing, accent, prefs,
                        onToggle = { if (player.isPlaying) player.pause() else player.play(); playing = player.isPlaying },
                        onNext = { player.seekToNext(); syncCurrent() }, onOpen = { showPlayer = true }) }
                    NavigationBar(containerColor = surface) {
                        listOf(Tab.Home to Icons.Filled.Home, Tab.Explore to Icons.Filled.Explore,
                            Tab.Library to Icons.Filled.LibraryMusic, Tab.Stats to Icons.Filled.BarChart,
                            Tab.Search to Icons.Filled.Search).forEach { (t, icon) ->
                            NavigationBarItem(selected = tab == t && !showSettings, onClick = { tab = t; showSettings = false; route = null },
                                icon = { Icon(icon, t.name) }, label = { if (prefs.tabLabels) Text(t.name) })
                        }
                    }
                }
            }) { pad ->
            Box(Modifier.padding(pad).fillMaxSize().background(Brush.verticalGradient(listOf(bg, surface)))) {
                when {
                    showPlayer && current != null -> PlayerScreen(current!!, prefs, accent, playing, position, duration,
                        liked.contains(current!!.id), shuffle, repeat,
                        onClose = { showPlayer = false },
                        onToggle = { if (player.isPlaying) player.pause() else player.play(); playing = player.isPlaying },
                        onNext = { player.seekToNext(); syncCurrent() }, onPrev = { player.seekToPrevious(); syncCurrent() },
                        onSeek = { player.seekTo(it) }, onSeekBy = { player.seekTo((player.currentPosition + it).coerceAtLeast(0)) },
                        onLike = { liked = if (liked.contains(current!!.id)) liked - current!!.id else liked + current!!.id; persist() },
                        onShuffle = { shuffle = !shuffle; player.shuffleModeEnabled = shuffle },
                        onRepeat = { repeat = !repeat; player.repeatMode = if (repeat) ExoPlayer.REPEAT_MODE_ALL else ExoPlayer.REPEAT_MODE_OFF },
                        queue = queue, onQueuePlay = { play(it, queue) },
                        onLyrics = { route = "lyrics"; showPlayer = false },
                        onArtist = { route = "artist:" + current!!.artist; showPlayer = false },
                        onAlbum = { if (current!!.album.isNotBlank()) { route = "album:" + current!!.album; showPlayer = false } },
                        onDownload = {
                            notice = "Downloading…"
                            scope.launch { runCatching { Streaming.download(ctx, prefs.addonUrl, current!!, prefs.downloadQuality) }
                                .onSuccess { d -> tracks = (tracks + d).distinctBy { it.id }; persist(); notice = "Downloaded for offline" }
                                .onFailure { notice = "Download failed: ${it.message}" } }
                        })
                    route == "lyrics" && current != null -> LyricsScreen(current!!, position, prefs, accent,
                        onBack = { route = null }, onSeek = { player.seekTo(it) })
                    route == "wrapped" -> WrappedStory(history, tracks, prefs, accent) { route = null }
                    route == "podcasts" -> PodcastsScreen(prefs, accent, { route = null }) { t, q -> play(t, q) }
                    route == "history" -> HistoryScreen(history, tracks, liked, prefs, accent, { route = null },
                        { t, q -> play(t, q) }, { t -> liked = if (liked.contains(t.id)) liked - t.id else liked + t.id; persist() })
                    route == "liked" -> CollectionScreen("Liked Songs", tracks.filter { liked.contains(it.id) }, liked, prefs, accent,
                        "Like a song and it lives here.", { route = null }, { t, q -> play(t, q) },
                        { t -> liked = liked - t.id; persist() })
                    route == "downloads" -> CollectionScreen("Downloads", tracks.filter { it.id.startsWith("download:") }, liked, prefs, accent,
                        "Download from the player and it plays offline here.", { route = null }, { t, q -> play(t, q) },
                        { t -> liked = if (liked.contains(t.id)) liked - t.id else liked + t.id; persist() })
                    route?.startsWith("artist:") == true -> ArtistAlbumScreen("artist", route!!.removePrefix("artist:"),
                        tracks, liked, prefs, accent, { route = null }, { t, q -> play(t, q) },
                        { t -> liked = if (liked.contains(t.id)) liked - t.id else liked + t.id; persist() },
                        { q -> query = q; route = null; tab = Tab.Search })
                    route?.startsWith("album:") == true -> ArtistAlbumScreen("album", route!!.removePrefix("album:"),
                        tracks, liked, prefs, accent, { route = null }, { t, q -> play(t, q) },
                        { t -> liked = if (liked.contains(t.id)) liked - t.id else liked + t.id; persist() },
                        { q -> query = q; route = null; tab = Tab.Search })
                    showSettings -> SettingsScreen(prefs, accent, onPrefs = { updatePrefs(it) },
                        onBack = { showSettings = false },
                        onExport = { backupExport.launch("FluxMusic Backup.json") },
                        onImport = { backupImport.launch(arrayOf("application/json", "text/*")) },
                        onScan = { permLauncher.launch(if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE) },
                        onImportFiles = { importLauncher.launch(arrayOf("audio/*")) })
                    else -> Column(Modifier.fillMaxSize()) {
                        Header(prefs, accent) { showSettings = true }
                        notice?.let { Text(it, color = accent, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }
                        when (tab) {
                            Tab.Home -> HomeScreen(tracks, history, liked, playlists, prefs, accent,
                                onPlay = { play(it) }, onRoute = { route = it },
                                onPlayList = { t, q -> play(t, q) },
                                onScan = { permLauncher.launch(if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE) },
                                onImport = { importLauncher.launch(arrayOf("audio/*")) })
                            Tab.Explore -> ExploreScreen(tracks, prefs, accent, onPlay = { play(it) },
                                onGenre = { q -> query = q; tab = Tab.Search }, onRoute = { route = it })
                            Tab.Library -> LibraryScreen(tracks, liked, playlists, prefs, accent, onPlay = { play(it) },
                                onRoute = { route = it },
                                onLike = { t -> liked = if (liked.contains(t.id)) liked - t.id else liked + t.id; persist() },
                                onNewPlaylist = { name -> playlists = playlists + Playlist(UUID.randomUUID().toString(), name); persist() },
                                onAddToPlaylist = { pl, t -> playlists = playlists.map { if (it.id == pl.id) it.copy(trackIds = (it.trackIds + t.id).distinct()) else it }; persist(); notice = "Added to ${pl.name}" })
                            Tab.Stats -> StatsScreen(history, tracks, liked, prefs, accent, onRoute = { route = it })
                            Tab.Search -> SearchScreen(query, { query = it }, tracks, searches, prefs, accent,
                                onPlay = { t -> if (query.isNotBlank()) { searches = (listOf(query.trim()) + searches).distinct().take(20); persist() }; play(t) },
                                onRecent = { query = it })
                        }
                    }
                }
            }
        }
    }
}

fun scanDevice(ctx: android.content.Context): List<Track> {
    val out = mutableListOf<Track>()
    val proj = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION)
    ctx.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, proj,
        "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, "${MediaStore.Audio.Media.TITLE} ASC")?.use { c ->
        while (c.moveToNext()) {
            val id = c.getLong(0)
            out += Track("media:$id", c.getString(1) ?: "Unknown", c.getString(2) ?: "Unknown Artist",
                c.getString(3) ?: "", ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString(), c.getLong(4))
        }
    }
    return out
}

@Composable fun Header(prefs: Prefs, accent: Color, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(20.dp, 16.dp, 12.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
        CImage(painterResource(R.drawable.flux_logo_real), "FluxMusic logo", Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("FluxMusic", fontWeight = FontWeight.Bold, fontSize = 24.sp)
            Text(prefs.profileName, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f), fontSize = 13.sp)
        }
        IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Settings", tint = accent) }
    }
}

@Composable fun Artwork(track: Track, accent: Color, size: Dp, radius: Int) {
    var bmp by remember(track.artworkUrl) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(track.artworkUrl) {
        if (track.artworkUrl.startsWith("http")) bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { java.net.URL(track.artworkUrl).openStream().use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull() }
    }
    Box(Modifier.size(size).clip(RoundedCornerShape(radius.dp))
        .background(Brush.linearGradient(listOf(accent, accent.copy(alpha = .35f)))),
        contentAlignment = Alignment.Center) {
        if (bmp != null) CImage(bmp!!, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        else Icon(Icons.Filled.MusicNote, null, tint = Color.White, modifier = Modifier.size(size * .45f))
    }
}

@Composable fun TrackRow(t: Track, prefs: Prefs, accent: Color, liked: Boolean = false,
                       onClick: () -> Unit, onLike: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 20.dp, vertical = if (prefs.compactRows) 5.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Artwork(t, accent, if (prefs.compactRows) 44.dp else 56.dp, prefs.cornerRadius / 2)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            Text(t.artist + if (t.album.isNotBlank()) " • ${t.album}" else "", maxLines = 1,
                overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f), fontSize = 13.sp)
            if (prefs.showQualityBadge) Text("${t.quality} • ${fmt(t.durationMs)}", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        onLike?.let { IconButton(onClick = it) {
            Icon(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Like", tint = if (liked) accent else MaterialTheme.colorScheme.onSurface) } }
    }
}

@Composable fun EmptyState(onScan: () -> Unit, onImport: () -> Unit, accent: Color) {
    Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CImage(painterResource(R.drawable.flux_logo_real), null, Modifier.size(96.dp).clip(RoundedCornerShape(24.dp)))
        Spacer(Modifier.height(16.dp))
        Text("Your music, your phone", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text("Search streams instantly via your addon, or scan/import local music. Same FluxMusic as iOS.",
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = .7f))
        Spacer(Modifier.height(16.dp))
        Button(onClick = onScan, colors = ButtonDefaults.buttonColors(containerColor = accent)) { Text("Scan device music") }
        Spacer(Modifier.height(8.dp)); OutlinedButton(onClick = onImport) { Text("Import audio files") }
    }
}

@Composable fun SectionTitle(s: String) =
    Text(s, fontWeight = FontWeight.Bold, fontSize = 19.sp, modifier = Modifier.padding(20.dp, 18.dp, 20.dp, 6.dp))

@Composable fun HomeScreen(tracks: List<Track>, history: List<PlayEvent>, liked: Set<String>, playlists: List<Playlist>,
                        prefs: Prefs, accent: Color, onPlay: (Track) -> Unit,
                        onRoute: (String) -> Unit = {}, onPlayList: (Track, List<Track>) -> Unit = { t, _ -> onPlay(t) },
                        onScan: () -> Unit, onImport: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        if (tracks.isEmpty()) item { EmptyState(onScan, onImport, accent) }
        if (history.isNotEmpty()) {
            item { SectionTitle("Jump back in") }
            items(history.distinctBy { it.trackId }.take(8)) { h ->
                tracks.firstOrNull { it.id == h.trackId }?.let { TrackRow(it, prefs, accent, liked.contains(it.id), { onPlay(it) }) }
            }
        }
        if (history.isNotEmpty()) {
            item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).clickable { onRoute("wrapped") },
                    shape = RoundedCornerShape(prefs.cornerRadius.dp),
                    colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = .18f))) {
                    Column(Modifier.padding(20.dp)) {
                        Text("FLUXMUSIC WRAPPED", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("Your Wrapped is ready", fontWeight = FontWeight.Bold, fontSize = 22.sp)
                        Text("Top songs, minutes, persona — with music.", fontSize = 13.sp)
                    }
                }
            }
            val madeForYou = history.mapNotNull { h -> tracks.firstOrNull { it.artist == h.artist } }
                .distinctBy { it.id }.take(12)
            item { ShelfRow("Made For You", madeForYou, prefs, accent, onPlayList) }
            val topPicks = tracks.filter { liked.contains(it.id) }.take(12)
            item { ShelfRow("Top Picks", topPicks, prefs, accent, onPlayList) { onRoute("liked") } }
        }
        item { SectionTitle("Find Your Mood") }
        item { LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(listOf("Chill","Energy","Focus","Party","Romance","Workout","Sad","Happy")) { m ->
                FilterChip(selected = false, onClick = { onRoute("artist:" + m + " vibes") }, label = { Text(m) }) } } }
        if (tracks.isNotEmpty()) {
            item { SectionTitle("Recently added") }
            items(tracks.sortedByDescending { it.addedAt }.take(12)) { TrackRow(it, prefs, accent, liked.contains(it.id), { onPlay(it) }) }
            item { SectionTitle("Your playlists") }
            items(playlists) { pl ->
                Row(Modifier.fillMaxWidth().padding(20.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp).clip(RoundedCornerShape(prefs.cornerRadius.dp / 2)).background(accent.copy(alpha = .2f)),
                        contentAlignment = Alignment.Center) { Icon(Icons.Filled.QueueMusic, null, tint = accent) }
                    Spacer(Modifier.width(14.dp)); Column { Text(pl.name, fontWeight = FontWeight.SemiBold)
                        Text("${pl.trackIds.size} songs", color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f), fontSize = 13.sp) }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable fun ExploreScreen(tracks: List<Track>, prefs: Prefs, accent: Color, onPlay: (Track) -> Unit,
    onGenre: (String) -> Unit, onRoute: (String) -> Unit = {}) {
    LazyColumn(Modifier.fillMaxSize()) {
        item { SectionTitle("Explore") }
        item { LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(listOf("Afrobeats","Amapiano","Chill","Dance","Electronic","Classical","Acoustic","Feel Good")) { g ->
                FilterChip(selected=false, onClick={ onGenre(g) }, label={ Text(g) }) } } }
        item { Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { onRoute("podcasts") }, colors = ButtonDefaults.buttonColors(containerColor = accent)) {
                Icon(Icons.Filled.Podcasts, null); Spacer(Modifier.width(6.dp)); Text("Podcasts") }
            OutlinedButton(onClick = { onGenre("top hits 2026") }) { Text("Top Charts") }
            OutlinedButton(onClick = { onGenre("new music friday") }) { Text("New Music") }
        } }
        item { SectionTitle("Artists you love") }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(tracks.map { it.artist }.distinct().take(12)) { artist ->
                    Card(onClick = { onRoute("artist:" + artist) }, shape = RoundedCornerShape(prefs.cornerRadius.dp),
                        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = .16f))) {
                        Column(Modifier.padding(18.dp).width(130.dp)) {
                            Icon(Icons.Filled.Person, null, tint = accent); Spacer(Modifier.height(10.dp))
                            Text(artist, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${tracks.count { it.artist == artist }} songs", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        item { SectionTitle("All songs") }
        if (tracks.isEmpty()) item { Text("Scan or import music from Home first.", Modifier.padding(horizontal = 20.dp)) }
        items(tracks.shuffled().take(30)) { TrackRow(it, prefs, accent, false, { onPlay(it) }) }
    }
}

@Composable fun LibraryScreen(tracks: List<Track>, liked: Set<String>, playlists: List<Playlist>, prefs: Prefs, accent: Color,
                           onPlay: (Track) -> Unit, onRoute: (String) -> Unit = {},
                           onLike: (Track) -> Unit, onNewPlaylist: (String) -> Unit,
                           onAddToPlaylist: (Playlist, Track) -> Unit) {
    var newName by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<Track?>(null) }
    LazyColumn(Modifier.fillMaxSize()) {
        item { SectionTitle("Library") }
        item { Column {
            ActionRow(Icons.Filled.Favorite, "Liked Songs (${liked.size})", accent) { onRoute("liked") }
            ActionRow(Icons.Filled.Download, "Downloads (${tracks.count { it.id.startsWith("download:") }})", accent) { onRoute("downloads") }
            ActionRow(Icons.Filled.History, "History", accent) { onRoute("history") }
            ActionRow(Icons.Filled.Podcasts, "Podcasts", accent) { onRoute("podcasts") }
            ActionRow(Icons.Filled.Album, "Saved Albums (${tracks.map { it.album }.filter { it.isNotBlank() }.distinct().size})", accent) {
                tracks.firstOrNull { it.album.isNotBlank() }?.let { onRoute("album:" + it.album) } }
            ActionRow(Icons.Filled.Person, "Saved Artists (${tracks.map { it.artist }.distinct().size})", accent) {
                tracks.firstOrNull()?.let { onRoute("artist:" + it.artist) } }
        } }
        item { Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(newName, { newName = it }, label = { Text("New playlist") }, modifier = Modifier.weight(1f), singleLine = true)
            Spacer(Modifier.width(8.dp))
            Button(onClick = { if (newName.isNotBlank()) { onNewPlaylist(newName.trim()); newName = "" } },
                colors = ButtonDefaults.buttonColors(containerColor = accent)) { Text("Create") }
        } }
        items(playlists) { pl ->
            val plTracks = pl.trackIds.mapNotNull { id -> tracks.firstOrNull { it.id == id } }
            Column {
                Row(Modifier.fillMaxWidth().clickable { plTracks.firstOrNull()?.let(onPlay) }.padding(20.dp, 12.dp, 20.dp, 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.PlaylistPlay, null, tint = accent); Spacer(Modifier.width(10.dp))
                    Text("${pl.name}  •  ${plTracks.size}", fontWeight = FontWeight.Bold)
                }
                plTracks.take(5).forEach { TrackRow(it, prefs, accent, liked.contains(it.id), { onPlay(it) }) }
            }
        }
        item { SectionTitle("Songs (${tracks.size})") }
        items(tracks) { t ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { TrackRow(t, prefs, accent, liked.contains(t.id), { onPlay(t) }, { onLike(t) }) }
                IconButton(onClick = { menuFor = t }) { Icon(Icons.Filled.Add, "Add to playlist", tint = accent) }
            }
        }
    }
    menuFor?.let { t ->
        AlertDialog(onDismissRequest = { menuFor = null }, title = { Text("Add to playlist") },
            text = { Column { playlists.forEach { pl ->
                TextButton(onClick = { onAddToPlaylist(pl, t); menuFor = null }) { Text(pl.name) } } } },
            confirmButton = { TextButton(onClick = { menuFor = null }) { Text("Close") } })
    }
}

@Composable fun StatsScreen(history: List<PlayEvent>, tracks: List<Track>, liked: Set<String>, prefs: Prefs, accent: Color,
    onRoute: (String) -> Unit = {}) {
    val topTracks = history.groupBy { it.title }.entries.sortedByDescending { it.value.size }.take(10)
    val topArtists = history.groupBy { it.artist }.entries.sortedByDescending { it.value.size }.take(10)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { SectionTitle("Wrapped") }
        item { Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("${history.size}", "Plays", accent, prefs, Modifier.weight(1f))
            StatCard("${tracks.size}", "Songs", accent, prefs, Modifier.weight(1f))
            StatCard("${liked.size}", "Liked", accent, prefs, Modifier.weight(1f))
        } }
        item { Button(onClick = { onRoute("wrapped") }, modifier = Modifier.padding(horizontal = 20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent)) {
            Icon(Icons.Filled.AutoAwesome, null); Spacer(Modifier.width(8.dp)); Text("Play Wrapped Story") } }
        item { SectionTitle("Last 7 days") }
        item {
            val dayMs = 86400000L; val today = System.currentTimeMillis() / dayMs
            val counts = (6 downTo 0).map { d -> history.count { it.at / dayMs == today - d } }
            val max = counts.maxOrNull()?.coerceAtLeast(1) ?: 1
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom) {
                counts.forEach { c -> Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height((12 + 70 * c / max).dp).clip(RoundedCornerShape(6.dp))
                        .background(accent.copy(alpha = if (c == 0) .2f else .9f)))
                    Text("$c", fontSize = 11.sp, color = accent) } }
            }
            val streak = run { var n = 0; var d = today
                while (history.any { it.at / dayMs == d }) { n++; d-- }; n }
            Text("Streak: $streak day(s) • Minutes: ${history.size * 3}+ • Artists: ${history.map { it.artist }.distinct().size}",
                Modifier.padding(20.dp, 10.dp), color = accent, fontWeight = FontWeight.SemiBold)
        }
        item { SectionTitle("Top songs") }
        if (topTracks.isEmpty()) item { Text("Play something and your Wrapped builds itself.", Modifier.padding(horizontal = 20.dp)) }
        itemsIndexed(topTracks) { i, e ->
            Row(Modifier.padding(20.dp, 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", color = accent, fontWeight = FontWeight.Bold, modifier = Modifier.width(32.dp))
                Column(Modifier.weight(1f)) { Text(e.key, fontWeight = FontWeight.SemiBold)
                    Text(e.value.first().artist, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f)) }
                Text("${e.value.size} plays", color = accent, fontSize = 13.sp)
            }
        }
        item { SectionTitle("Top artists") }
        items(topArtists) { e ->
            Row(Modifier.padding(20.dp, 7.dp)) { Text(e.key, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text("${e.value.size} plays", color = accent, fontSize = 13.sp) }
        }
    }
}
@Composable fun StatCard(v: String, label: String, accent: Color, prefs: Prefs, mod: Modifier) {
    Card(mod, shape = RoundedCornerShape(prefs.cornerRadius.dp),
        colors = CardDefaults.cardColors(containerColor = if (prefs.glass) accent.copy(alpha = .14f) else MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp)) { Text(v, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = accent); Text(label) }
    }
}

@Composable fun SearchScreen(query: String, onQuery: (String) -> Unit, tracks: List<Track>, searches: List<String>,
                          prefs: Prefs, accent: Color, onPlay: (Track) -> Unit, onRecent: (String) -> Unit) {
    val local = if (query.isBlank()) emptyList() else tracks.filter {
        it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true) }
    var streamed by remember { mutableStateOf<List<Track>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    LaunchedEffect(query) {
        if (query.trim().length < 2) { streamed = emptyList(); return@LaunchedEffect }
        delay(450); searching = true
        streamed = runCatching { Streaming.search(prefs.addonUrl, query.trim()) }.getOrDefault(emptyList())
        searching = false
    }
    val results = (streamed + local).distinctBy { it.id }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(query, onQuery, placeholder = { Text("Songs, artists, albums") },
            leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(20.dp, 8.dp), shape = RoundedCornerShape(50))
        if (query.isBlank() && searches.isNotEmpty()) {
            SectionTitle("Recent searches")
            searches.forEach { s -> Row(Modifier.fillMaxWidth().clickable { onRecent(s) }.padding(20.dp, 8.dp)) {
                Icon(Icons.Filled.History, null, tint = accent); Spacer(Modifier.width(12.dp)); Text(s) } }
        }
        LazyColumn { items(results) { TrackRow(it, prefs, accent, false, { onPlay(it) }) } }
        if (query.isNotBlank() && results.isEmpty())
            Text(if (searching) "Searching addon…" else "No matches yet. Check Settings → Addons.", Modifier.padding(20.dp))
    }
}

@Composable fun MiniPlayer(t: Track, playing: Boolean, accent: Color, prefs: Prefs,
                        onToggle: () -> Unit, onNext: () -> Unit, onOpen: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(12.dp, 6.dp).clickable { onOpen() },
        shape = RoundedCornerShape(prefs.cornerRadius.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = if (prefs.glass) .18f else .1f))) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Artwork(t, accent, 48.dp, 12); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) { Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                Text(t.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp) }
            IconButton(onClick = onToggle) { Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Play/Pause", tint = accent) }
            IconButton(onClick = onNext) { Icon(Icons.Filled.SkipNext, "Next", tint = accent) }
        }
    }
}
