package me.starford.fluxmusic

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

/** Replica screens ported from FluxMusic iOS: detail pages, lyrics,
 *  downloads, podcasts, Wrapped story, history/liked/saved collections. */

@Composable fun DetailHeader(title: String, subtitle: String, accent: Color, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(8.dp, 12.dp, 20.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") }
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 24.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) Text(subtitle, color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable fun ArtistAlbumScreen(kind: String, name: String, tracks: List<Track>, liked: Set<String>,
    prefs: Prefs, accent: Color, onBack: () -> Unit, onPlay: (Track, List<Track>) -> Unit,
    onLike: (Track) -> Unit, onSearch: (String) -> Unit) {
    val local = tracks.filter { if (kind == "artist") it.artist.equals(name, true) else it.album.equals(name, true) }
    var streamed by remember(name) { mutableStateOf<List<Track>>(emptyList()) }
    var loading by remember(name) { mutableStateOf(true) }
    LaunchedEffect(name) {
        streamed = runCatching { Streaming.search(prefs.addonUrl, name) }.getOrDefault(emptyList())
            .filter { if (kind == "artist") it.artist.contains(name, true) || name.contains(it.artist, true) else true }
        loading = false
    }
    val all = (local + streamed).distinctBy { it.title.lowercase() + it.artist.lowercase() }
    LazyColumn(Modifier.fillMaxSize()) {
        item { DetailHeader(name, if (kind == "artist") "Artist" else "Album", accent, onBack) }
        item {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { all.firstOrNull()?.let { onPlay(it, all) } }, enabled = all.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = accent)) {
                    Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Play") }
                OutlinedButton(onClick = { all.shuffled().firstOrNull()?.let { onPlay(it, all.shuffled()) } }, enabled = all.isNotEmpty()) {
                    Icon(Icons.Filled.Shuffle, null); Spacer(Modifier.width(6.dp)); Text("Shuffle") }
                OutlinedButton(onClick = { onSearch(name) }) { Text("Search") }
                val ctxS = androidx.compose.ui.platform.LocalContext.current
                val storeS = remember { Store(ctxS) }
                val keyS = if (kind == "artist") "savedArtists" else "savedAlbums"
                var savedS by remember(name) { mutableStateOf(storeS.loadSet(keyS).contains(name)) }
                OutlinedButton(onClick = {
                    val cur = storeS.loadSet(keyS)
                    storeS.saveSet(keyS, if (savedS) cur - name else cur + name); savedS = !savedS
                }) { Icon(if (savedS) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null)
                    Spacer(Modifier.width(6.dp)); Text(if (savedS) "Saved" else "Save") }
            }
        }
        if (loading) item { Text("Loading from addon…", Modifier.padding(20.dp), color = accent) }
        if (!loading && all.isEmpty()) item { Text("Nothing found yet. Check Settings → Addons.", Modifier.padding(20.dp)) }
        items(all) { t -> TrackRow(t, prefs, accent, liked.contains(t.id), { onPlay(t, all) }, { onLike(t) }) }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable fun CollectionScreen(title: String, tracks: List<Track>, liked: Set<String>, prefs: Prefs,
    accent: Color, empty: String, onBack: () -> Unit, onPlay: (Track, List<Track>) -> Unit, onLike: (Track) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        item { DetailHeader(title, "${tracks.size} songs", accent, onBack) }
        if (tracks.isEmpty()) item { Text(empty, Modifier.padding(20.dp)) }
        items(tracks) { t -> TrackRow(t, prefs, accent, liked.contains(t.id), { onPlay(t, tracks) }, { onLike(t) }) }
    }
}

@Composable fun HistoryScreen(history: List<PlayEvent>, tracks: List<Track>, liked: Set<String>, prefs: Prefs,
    accent: Color, onBack: () -> Unit, onPlay: (Track, List<Track>) -> Unit, onLike: (Track) -> Unit) {
    val fmt = remember { SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()) }
    LazyColumn(Modifier.fillMaxSize()) {
        item { DetailHeader("History", "${history.size} plays", accent, onBack) }
        if (history.isEmpty()) item { Text("Play something and it lands here.", Modifier.padding(20.dp)) }
        items(history) { h ->
            val t = tracks.firstOrNull { it.id == h.trackId }
            Column {
                if (t != null) TrackRow(t, prefs, accent, liked.contains(t.id), { onPlay(t, tracks) }, { onLike(t) })
                else Row(Modifier.padding(20.dp, 8.dp)) { Column {
                    Text(h.title, fontWeight = FontWeight.SemiBold); Text(h.artist, fontSize = 13.sp) } }
                Text(fmt.format(Date(h.at)), Modifier.padding(start = 90.dp), fontSize = 11.sp, color = accent)
            }
        }
    }
}

@Composable fun LyricsScreen(t: Track, position: Long, prefs: Prefs, accent: Color,
    onBack: () -> Unit, onSeek: (Long) -> Unit) {
    var lines by remember(t.id) { mutableStateOf<List<Pair<Long, String>>>(emptyList()) }
    var loading by remember(t.id) { mutableStateOf(true) }
    LaunchedEffect(t.id) { lines = Streaming.lyrics(t); loading = false }
    val currentIdx = lines.indexOfLast { it.first <= position }
    val state = rememberLazyListState()
    LaunchedEffect(currentIdx) { if (currentIdx > 2) runCatching { state.animateScrollToItem(currentIdx - 2) } }
    Column(Modifier.fillMaxSize()) {
        DetailHeader(t.title, t.artist + " • Lyrics", accent, onBack)
        if (loading) Text("Finding lyrics…", Modifier.padding(20.dp), color = accent)
        else if (lines.isEmpty()) Text("No lyrics found for this song yet.", Modifier.padding(20.dp))
        else LazyColumn(Modifier.fillMaxSize(), state, contentPadding = PaddingValues(20.dp)) {
            itemsIndexed(lines) { i, (at, line) ->
                Text(line.ifBlank { "♪" }, Modifier.fillMaxWidth()
                    .clickable { if (at > 0) onSeek(at) }.padding(vertical = 7.dp),
                    fontSize = if (i == currentIdx) (prefs.lyricsFontSize + 5).sp else prefs.lyricsFontSize.sp,
                    fontWeight = if (i == currentIdx) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (i == currentIdx) accent else MaterialTheme.colorScheme.onSurface.copy(alpha = if (i < currentIdx) .45f else .8f))
            }
        }
    }
}

@Composable fun PodcastsScreen(prefs: Prefs, accent: Color, onBack: () -> Unit, onPlay: (Track, List<Track>) -> Unit) {
    var q by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Track>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(q) {
        if (q.trim().length < 2) { results = emptyList(); return@LaunchedEffect }
        delay(500); loading = true
        results = runCatching { Streaming.podcasts(q.trim()) }.getOrDefault(emptyList()); loading = false
    }
    Column(Modifier.fillMaxSize()) {
        DetailHeader("Podcasts", "Search and play episodes", accent, onBack)
        OutlinedTextField(q, { q = it }, placeholder = { Text("Podcast or episode") }, singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Podcasts, null) },
            modifier = Modifier.fillMaxWidth().padding(20.dp, 8.dp), shape = RoundedCornerShape(50))
        if (loading) Text("Searching…", Modifier.padding(horizontal = 20.dp), color = accent)
        LazyColumn { items(results) { t -> TrackRow(t, prefs, accent, false, { onPlay(t, results) }) } }
    }
}

@Composable fun WrappedStory(history: List<PlayEvent>, tracks: List<Track>, prefs: Prefs, accent: Color, onBack: () -> Unit) {
    val topSong = history.groupBy { it.title }.maxByOrNull { it.value.size }
    val topArtist = history.groupBy { it.artist }.maxByOrNull { it.value.size }
    val minutes = history.sumOf { h -> (tracks.firstOrNull { it.id == h.trackId }?.durationMs ?: 210_000L) } / 60000
    val persona = when {
        history.size > 200 -> "The Marathon Listener"
        (topArtist?.value?.size ?: 0) > history.size / 3 && history.isNotEmpty() -> "The Loyal Fan"
        history.map { it.artist }.distinct().size > 30 -> "The Explorer"
        else -> "The Rising Listener"
    }
    val pages = listOf(
        "Your Wrapped" to "Top songs, minutes, persona — with music.",
        "${history.size} plays" to "That's about $minutes minutes of music.",
        (topSong?.key ?: "No top song yet") to "Your most-played song (${topSong?.value?.size ?: 0} plays)",
        (topArtist?.key ?: "No top artist yet") to "Your most-played artist (${topArtist?.value?.size ?: 0} plays)",
        persona to "Your listening persona this year.")
    var page by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        DetailHeader("Wrapped", "Page ${page + 1} of ${pages.size}", accent, onBack)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pages.indices.forEach { i ->
                Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(50))
                    .background(if (i <= page) accent else accent.copy(alpha = .25f))) }
        }
        Spacer(Modifier.weight(1f))
        Icon(Icons.Filled.AutoAwesome, null, tint = accent, modifier = Modifier.size(54.dp))
        Spacer(Modifier.height(20.dp))
        Text(pages[page].first, fontWeight = FontWeight.Bold, fontSize = 36.sp)
        Spacer(Modifier.height(10.dp))
        Text(pages[page].second, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .75f))
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(onClick = { if (page > 0) page-- }, enabled = page > 0) { Text("Back") }
            Button(onClick = { if (page < pages.lastIndex) page++ else onBack() },
                colors = ButtonDefaults.buttonColors(containerColor = accent)) {
                Text(if (page < pages.lastIndex) "Next" else "Done") }
        }
    }
}

@Composable fun ShelfRow(title: String, tracks: List<Track>, prefs: Prefs, accent: Color,
    onPlay: (Track, List<Track>) -> Unit, onSeeAll: (() -> Unit)? = null) {
    if (tracks.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(20.dp, 18.dp, 20.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 19.sp, modifier = Modifier.weight(1f))
        onSeeAll?.let { TextButton(onClick = it) { Text("See All", color = accent) } }
    }
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(tracks) { t ->
            Column(Modifier.width(140.dp).clickable { onPlay(t, tracks) }) {
                Artwork(t, accent, 140.dp, prefs.cornerRadius)
                Spacer(Modifier.height(8.dp))
                Text(t.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t.artist, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
            }
        }
    }
}
