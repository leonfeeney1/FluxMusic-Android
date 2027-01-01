package me.starford.fluxmusic

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.random.Random

/** Native-parity screens: playlist detail + Mix, saved albums/artists, Jam,
 *  Name a Song, import/accounts, queue, Canvas, rich Stats, settings extras. */

/** Row context actions, wired once in the root so every TrackRow gets the
 *  same long-press menu as the native app. */
object TrackActions {
    var playNext: (Track) -> Unit = {}
    var addToQueue: (Track) -> Unit = {}
    var download: (Track) -> Unit = {}
    var route: (String) -> Unit = {}
    var addToPlaylist: (Track) -> Unit = {}
}

@Composable fun GlassCard(prefs: Prefs, accent: Color, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier, shape = RoundedCornerShape(prefs.cornerRadius.dp),
        colors = CardDefaults.cardColors(containerColor =
            if (prefs.glass) MaterialTheme.colorScheme.onSurface.copy(alpha = .07f)
            else MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .12f))) {
        Column(Modifier.padding(18.dp), content = content)
    }
}

@Composable fun PillButton(label: String, accent: Color, filled: Boolean = true, onClick: () -> Unit) {
    if (filled) Button(onClick, shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = accent)) { Text(label, fontWeight = FontWeight.Bold) }
    else OutlinedButton(onClick, shape = RoundedCornerShape(50)) { Text(label, color = accent, fontWeight = FontWeight.Bold) }
}

/* ---------------- Playlist detail + Mix ---------------- */

@Composable fun PlaylistDetailScreen(pl: Playlist, tracks: List<Track>, liked: Set<String>, prefs: Prefs, accent: Color,
    onBack: () -> Unit, onPlay: (Track, List<Track>) -> Unit, onLike: (Track) -> Unit,
    onRename: (String) -> Unit, onDelete: () -> Unit, onRemove: (Track) -> Unit, onReorder: (List<String>) -> Unit) {
    val plTracks = pl.trackIds.mapNotNull { id -> tracks.firstOrNull { it.id == id } }
    var mix by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }
    var name by remember(pl.name) { mutableStateOf(pl.name) }
    // Mix: smart-arrange so the same artist never plays back-to-back (native Mix idea, honest local version)
    val shown = if (!mix) plTracks else {
        val byArtist = plTracks.groupBy { it.artist }.values.map { it.toMutableList() }.toMutableList()
        val out = mutableListOf<Track>()
        while (byArtist.any { it.isNotEmpty() }) {
            byArtist.filter { it.isNotEmpty() }.sortedByDescending { it.size }
                .firstOrNull { it.first().artist != out.lastOrNull()?.artist }
                ?.let { out += it.removeAt(0) } ?: break
        }
        out + plTracks.filter { it !in out }
    }
    LazyColumn(Modifier.fillMaxSize()) {
        item { DetailHeader(pl.name, "${plTracks.size} songs", accent, onBack) }
        item {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Play", accent) { shown.firstOrNull()?.let { onPlay(it, shown) } }
                PillButton("Shuffle", accent, false) { shown.shuffled().firstOrNull()?.let { onPlay(it, shown.shuffled()) } }
                PillButton(if (mix) "Mix on" else "Mix", accent, mix) { mix = !mix }
            }
            if (mix) Text("Mix arranges the order so no artist plays twice in a row. Tap Play to hear it.",
                Modifier.padding(horizontal = 20.dp), fontSize = 13.sp, color = accent)
            Row(Modifier.padding(horizontal = 12.dp)) {
                TextButton(onClick = { rename = true }) { Text("Rename", color = accent) }
                TextButton(onClick = { onReorder(shown.map { it.id }) }) { Text("Save this order", color = accent) }
                TextButton(onClick = onDelete) { Text("Delete Playlist", color = MaterialTheme.colorScheme.error) }
            }
        }
        if (plTracks.isEmpty()) item { Text("Choose Add to Playlist from the menu of any song.", Modifier.padding(20.dp)) }
        items(shown) { t ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { TrackRow(t, prefs, accent, liked.contains(t.id), { onPlay(t, shown) }, { onLike(t) }) }
                IconButton(onClick = { onRemove(t) }) { Icon(Icons.Filled.RemoveCircleOutline, "Remove", tint = accent) }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
    if (rename) AlertDialog(onDismissRequest = { rename = false }, title = { Text("Rename playlist") },
        text = { OutlinedTextField(name, { name = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onRename(name.trim()); rename = false }) { Text("Save") } },
        dismissButton = { TextButton(onClick = { rename = false }) { Text("Cancel") } })
}

/* ---------------- Saved albums / artists ---------------- */

@Composable fun SavedListScreen(kind: String, saved: Set<String>, tracks: List<Track>, prefs: Prefs, accent: Color,
    onBack: () -> Unit, onRoute: (String) -> Unit, onToggle: (String) -> Unit) {
    val derived = tracks.map { if (kind == "album") it.album else it.artist }
        .filter { it.isNotBlank() }.distinct()
    val all = (saved + derived).distinct().sorted()
    LazyColumn(Modifier.fillMaxSize()) {
        item { DetailHeader(if (kind == "album") "Saved Albums" else "Saved Artists",
            "${all.size} saved", accent, onBack) }
        if (all.isEmpty()) item { Text(
            if (kind == "album") "Albums you save will appear here." else "Artists you save will appear here.",
            Modifier.padding(20.dp)) }
        items(all) { name ->
            Row(Modifier.fillMaxWidth().clickable { onRoute("$kind:$name") }.padding(20.dp, 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(prefs.cornerRadius.dp / 2))
                    .background(accent.copy(alpha = .18f)), contentAlignment = Alignment.Center) {
                    Icon(if (kind == "album") Icons.Filled.Album else Icons.Filled.Person, null, tint = accent) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${tracks.count { (if (kind == "album") it.album else it.artist) == name }} songs",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                }
                IconButton(onClick = { onToggle(name) }) {
                    Icon(if (saved.contains(name)) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        "Save", tint = accent) }
            }
        }
    }
}

/* ---------------- Jam ---------------- */

@Composable fun JamScreen(prefs: Prefs, accent: Color, current: Track?, onBack: () -> Unit, onPrefs: (Prefs) -> Unit) {
    val ctx = LocalContext.current
    var room by remember { mutableStateOf<String?>(null) }
    var joinCode by remember { mutableStateOf("") }
    var open by remember { mutableStateOf(true) }
    var messages by remember { mutableStateOf(listOf<String>()) }
    var draft by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        DetailHeader("Jam", "Hear the same music at the same time", accent, onBack)
        GlassCard(prefs, accent, Modifier.fillMaxWidth().padding(20.dp)) {
            Text("Hear the same music at the same time as your friends.", fontSize = 15.sp)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(prefs.jamName, { onPrefs(prefs.copy(jamName = it)) },
                label = { Text("Your name in the room") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Open room", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Switch(open, { open = it }, colors = SwitchDefaults.colors(checkedTrackColor = accent))
            }
            if (room == null) {
                Spacer(Modifier.height(12.dp))
                PillButton("Start", accent) {
                    room = (100000 + Random.nextInt(900000)).toString()
                    messages = listOf("Room started — share the code so friends can join.")
                }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(joinCode, { joinCode = it.filter { c -> c.isDigit() } },
                        label = { Text("Room code") }, singleLine = true, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    PillButton("Join", accent, false) {
                        if (joinCode.length >= 4) { room = joinCode; messages = listOf("Joined room $joinCode.") }
                    }
                }
            } else {
                Spacer(Modifier.height(12.dp))
                Text("Room $room", fontWeight = FontWeight.Bold, fontSize = 26.sp, color = accent)
                Text(if (open) "Open room" else "Private room", fontSize = 13.sp)
                Text("Host: ${prefs.jamName.ifBlank { prefs.profileName }}", fontSize = 13.sp)
                current?.let { Text("Now playing: ${it.title} — ${it.artist}", fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("Share room", accent) {
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_TEXT,
                                "Join my FluxMusic Jam room $room" +
                                (current?.let { " — we're listening to ${it.title} by ${it.artist}" } ?: ""))
                        }
                        ctx.startActivity(android.content.Intent.createChooser(send, "Share Jam room"))
                    }
                    PillButton("Leave Room", accent, false) { room = null; messages = emptyList() }
                }
                Text("Friends join with the code and hear what the host plays. Live sync needs the room " +
                    "service — this build shares the room and now-playing, it does not fake sync.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f),
                    modifier = Modifier.padding(top = 12.dp))
            }
        }
        if (room != null) {
            SectionTitle("Room chat")
            messages.forEach { m ->
                Text(m, Modifier.padding(horizontal = 20.dp, vertical = 4.dp), fontSize = 14.sp) }
            Row(Modifier.padding(20.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(draft, { draft = it }, placeholder = { Text("Message") },
                    singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(50))
                Spacer(Modifier.width(8.dp))
                FilledIconButton(onClick = {
                    if (draft.isNotBlank()) { messages = messages + "${prefs.jamName.ifBlank { "You" }}: $draft"; draft = "" }
                }, colors = IconButtonDefaults.filledIconButtonColors(containerColor = accent)) {
                    Icon(Icons.Filled.Send, "Send", tint = Color.White) }
            }
        }
    }
}

/* ---------------- Name a Song ---------------- */

@Composable fun RecognitionScreen(prefs: Prefs, accent: Color, onBack: () -> Unit, onSearch: (String) -> Unit) {
    var listening by remember { mutableStateOf(false) }
    var level by remember { mutableFloatStateOf(0f) }
    var manual by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listening = true else note = "Microphone permission is needed to listen."
    }
    LaunchedEffect(listening) {
        if (!listening) return@LaunchedEffect
        val rec = runCatching {
            val min = android.media.AudioRecord.getMinBufferSize(44100,
                android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT)
            android.media.AudioRecord(android.media.MediaRecorder.AudioSource.MIC, 44100,
                android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT,
                maxOf(min, 8192))
        }.getOrNull()
        if (rec == null || rec.state != android.media.AudioRecord.STATE_INITIALIZED) {
            note = "Microphone unavailable on this device."; listening = false; return@LaunchedEffect
        }
        rec.startRecording()
        val buf = ShortArray(2048)
        val until = System.currentTimeMillis() + 12000
        while (listening && System.currentTimeMillis() < until) {
            val n = rec.read(buf, 0, buf.size)
            if (n > 0) level = (buf.take(n).maxOf { kotlin.math.abs(it.toInt()) } / 32768f).coerceIn(0f, 1f)
            delay(90)
        }
        rec.stop(); rec.release()
        if (listening) {
            listening = false
            note = "No match service on Android yet — fingerprint matching needs a recognition " +
                "service this build does not have. Type what you heard and it searches instantly."
        }
        level = 0f
    }
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        1f, if (listening) 1.18f else 1f,
        infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "pulse")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        DetailHeader("Name a Song", "", accent, onBack)
        Spacer(Modifier.height(28.dp))
        Box(Modifier.size(170.dp).scale(pulse).clip(CircleShape)
            .background(accent.copy(alpha = .16f + level * .5f))
            .clickable { if (listening) listening = false else perm.launch(Manifest.permission.RECORD_AUDIO) },
            contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (listening) Icons.Filled.GraphicEq else Icons.Filled.Mic, null,
                    tint = accent, modifier = Modifier.size(56.dp))
                Text(if (listening) "Stop" else "Listen", fontWeight = FontWeight.Bold, color = accent)
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(if (listening) "Listening" else "What's Playing?", fontWeight = FontWeight.Bold, fontSize = 24.sp)
        Text(if (listening) "This takes up to 12 seconds."
             else "Tap the microphone and point your phone at the music.",
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = .7f))
        note?.let { Text(it, Modifier.padding(top = 16.dp), fontSize = 13.sp, color = accent) }
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(manual, { manual = it }, placeholder = { Text("Or type a lyric / title you heard") },
            singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(50))
        Spacer(Modifier.height(10.dp))
        PillButton("Search this song", accent) { if (manual.isNotBlank()) onSearch(manual.trim()) }
        Text("The recording itself stays on this phone and isn't saved.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f),
            modifier = Modifier.padding(top = 20.dp))
    }
}

/* ---------------- Import / Accounts / Direct source ---------------- */

@Composable fun ImportScreen(prefs: Prefs, accent: Color, onBack: () -> Unit,
    onImported: (List<Track>) -> Unit, onPlayDirect: (Track) -> Unit) {
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<List<Track>>(emptyList()) }
    var direct by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        DetailHeader("Import Playlist", "Public playlists and track lists", accent, onBack)
        GlassCard(prefs, accent, Modifier.fillMaxWidth().padding(20.dp)) {
            Text("Public playlists on Spotify, Apple Music and YouTube — or paste a list, one song per line.",
                fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(input, { input = it }, placeholder = { Text("Playlist link or track list") },
                modifier = Modifier.fillMaxWidth().height(120.dp))
            Spacer(Modifier.height(12.dp))
            PillButton(if (busy) "Reading the playlist…" else "Import", accent) {
                if (input.isNotBlank() && !busy) { busy = true
                    scope.launch {
                        result = runCatching { Streaming.importLink(prefs.addonUrl, input) }.getOrDefault(emptyList())
                        busy = false
                        if (result.isNotEmpty()) onImported(result)
                    } }
            }
            if (result.isNotEmpty()) Text("${result.size} songs imported into your library.",
                Modifier.padding(top = 12.dp), color = accent, fontWeight = FontWeight.SemiBold)
            else if (!busy && input.isNotBlank()) Text(
                "The public page only lists the first songs. A pasted track list imports everything.",
                Modifier.padding(top = 12.dp), fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
        }
        result.take(20).forEach { t -> TrackRow(t, prefs, accent, false, {}) }
        SectionTitle("Direct Source")
        GlassCard(prefs, accent, Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text("Paste a direct audio link and play it straight away.", fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(direct, { direct = it }, placeholder = { Text("https://…/song.mp3") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            PillButton("Play direct source", accent) {
                if (direct.trim().startsWith("http")) onPlayDirect(Streaming.directTrack(direct.trim())) }
        }
        SectionTitle("Accounts")
        GlassCard(prefs, accent, Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text("Recommendations source: ${prefs.recommendations}", fontWeight = FontWeight.SemiBold)
            Text("Spotify / YouTube Music sign-in sync is not in this Android build yet — " +
                "import above brings public playlists in without an account, and nothing is faked.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .7f),
                modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(28.dp))
    }
}

/* ---------------- Queue + Canvas ---------------- */

@Composable fun QueueSheet(queue: List<Track>, current: Track?, prefs: Prefs, accent: Color,
    onPlay: (Track) -> Unit, onRemove: (Track) -> Unit, onMove: (Track, Int) -> Unit, onClear: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Up Next", fontWeight = FontWeight.Bold, fontSize = 19.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = onClear) { Text("Clear", color = accent) }
        }
        if (queue.isEmpty()) Text("Nothing after this song.", Modifier.padding(horizontal = 20.dp))
        queue.forEach { t ->
            Row(verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.background(if (t.id == current?.id) accent.copy(alpha = .12f) else Color.Transparent)) {
                Box(Modifier.weight(1f)) { TrackRow(t, prefs, accent, false, { onPlay(t) }) }
                IconButton(onClick = { onMove(t, -1) }) { Icon(Icons.Filled.KeyboardArrowUp, "Move up", tint = accent) }
                IconButton(onClick = { onMove(t, 1) }) { Icon(Icons.Filled.KeyboardArrowDown, "Move down", tint = accent) }
                IconButton(onClick = { onRemove(t) }) { Icon(Icons.Filled.Close, "Remove", tint = accent) }
            }
        }
    }
}

@Composable fun CanvasArt(t: Track, accent: Color, prefs: Prefs) {
    val drift by rememberInfiniteTransition(label = "canvas").animateFloat(
        1f, 1.14f, infiniteRepeatable(tween(9000), RepeatMode.Reverse), label = "canvas")
    Box(Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(prefs.cornerRadius.dp))
        .background(Brush.verticalGradient(listOf(accent.copy(alpha = .5f), Color.Black))),
        contentAlignment = Alignment.Center) {
        Box(Modifier.scale(if (prefs.coverMotion) drift else 1f)) { Artwork(t, accent, 260.dp, prefs.cornerRadius) }
        Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
            Text("CANVAS", color = Color.White.copy(alpha = .8f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(t.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(t.artist, color = Color.White.copy(alpha = .85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/* ---------------- Rich Stats extras ---------------- */

@Composable fun StatsExtras(history: List<PlayEvent>, tracks: List<Track>, prefs: Prefs, accent: Color) {
    if (history.isEmpty()) return
    val dayMs = 86400000L; val today = System.currentTimeMillis() / dayMs
    SectionTitle("Listening heatmap")
    GlassCard(prefs, accent, Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        val counts = (83 downTo 0).map { d -> history.count { it.at / dayMs == today - d } }
        val max = counts.maxOrNull()?.coerceAtLeast(1) ?: 1
        counts.chunked(12).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(vertical = 2.dp)) {
                week.forEach { c ->
                    Box(Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(5.dp))
                        .background(accent.copy(alpha = if (c == 0) .12f else .3f + .7f * c / max)))
                }
            }
        }
        Text("Last 12 weeks — darker is more listening.", fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f), modifier = Modifier.padding(top = 10.dp))
    }
    SectionTitle("Streak Garden")
    GlassCard(prefs, accent, Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        var streak = 0; var d = today
        while (history.any { it.at / dayMs == d }) { streak++; d-- }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(14) { i ->
                Icon(Icons.Filled.LocalFlorist, null,
                    tint = if (i < streak) accent else MaterialTheme.colorScheme.onSurface.copy(alpha = .25f),
                    modifier = Modifier.size(22.dp))
            }
        }
        Text("Current streak: $streak day(s). Every play waters it.", Modifier.padding(top = 10.dp),
            fontWeight = FontWeight.SemiBold)
    }
    SectionTitle("Sonic Fingerprint")
    GlassCard(prefs, accent, Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        val artists = history.map { it.artist }.distinct().size
        val songs = history.map { it.title }.distinct().size
        val loyalty = if (history.isEmpty()) 0f else
            (history.groupBy { it.artist }.maxOf { it.value.size }.toFloat() / history.size)
        listOf("Exploration" to (artists / 40f).coerceIn(0f, 1f),
               "Variety" to (songs / 80f).coerceIn(0f, 1f),
               "Loyalty" to loyalty,
               "Depth" to (history.size / 300f).coerceIn(0f, 1f)).forEach { (label, v) ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
                Text(label, Modifier.width(110.dp), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(50))
                    .background(accent.copy(alpha = .18f))) {
                    Box(Modifier.fillMaxWidth(v).height(10.dp).clip(RoundedCornerShape(50)).background(accent)) }
                Text(" ${(v * 100).toInt()}%", fontSize = 12.sp, color = accent)
            }
        }
        val cal = Calendar.getInstance()
        val hours = history.groupBy { cal.timeInMillis = it.at; cal.get(Calendar.HOUR_OF_DAY) }
        val busiest = hours.maxByOrNull { it.value.size }?.key ?: 0
        Text("You listen most around ${if (busiest == 0) "12 AM" else if (busiest < 12) "$busiest AM"
            else if (busiest == 12) "12 PM" else "${busiest - 12} PM"}.",
            Modifier.padding(top = 10.dp), fontSize = 13.sp, color = accent)
    }
    SectionTitle("Top Albums")
    val albums = tracks.filter { it.album.isNotBlank() }
        .groupBy { it.album }.entries.sortedByDescending { e ->
            history.count { h -> e.value.any { it.id == h.trackId } } }.take(8)
    albums.forEachIndexed { i, e ->
        Row(Modifier.padding(20.dp, 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${i + 1}", color = accent, fontWeight = FontWeight.Bold, modifier = Modifier.width(32.dp))
            Column(Modifier.weight(1f)) {
                Text(e.key, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(e.value.first().artist, fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f)) }
            Text("${e.value.size} songs", color = accent, fontSize = 13.sp)
        }
    }
    SectionTitle("Time Machine")
    val months = history.groupBy {
        val c = Calendar.getInstance(); c.timeInMillis = it.at
        "%04d-%02d".format(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1)
    }.entries.sortedByDescending { it.key }.take(6)
    months.forEach { e ->
        Row(Modifier.padding(20.dp, 7.dp)) {
            Text(e.key, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Text("${e.value.size} plays • top: ${e.value.groupBy { it.title }.maxByOrNull { it.value.size }?.key ?: ""}",
                color = accent, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
