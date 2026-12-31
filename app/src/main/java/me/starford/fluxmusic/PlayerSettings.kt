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
import kotlinx.coroutines.launch

@Composable
fun PlayerScreen(t: Track, prefs: Prefs, accent: Color, playing: Boolean, position: Long, duration: Long,
                 liked: Boolean, shuffle: Boolean, repeat: Boolean, onClose: () -> Unit, onToggle: () -> Unit,
                 onNext: () -> Unit, onPrev: () -> Unit, onSeek: (Long) -> Unit, onSeekBy: (Long) -> Unit,
                 onLike: () -> Unit, onShuffle: () -> Unit, onRepeat: () -> Unit,
                 queue: List<Track>, onQueuePlay: (Track) -> Unit,
                 onLyrics: () -> Unit = {}, onArtist: () -> Unit = {}, onAlbum: () -> Unit = {},
                 onDownload: () -> Unit = {}) {
    val immersive = prefs.layout == PlayerLayout.Immersive
    val minimal = prefs.layout == PlayerLayout.Minimal
    val compact = prefs.layout == PlayerLayout.Compact
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .background(if (immersive) Brush.verticalGradient(listOf(accent.copy(alpha = .55f), MaterialTheme.colorScheme.background))
                    else Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.surface)))
        .padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.KeyboardArrowDown, "Close player") }
            Text(prefs.layout.name + " player", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            IconButton(onClick = onLike) { Icon(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Like", tint = accent) }
        }
        Spacer(Modifier.height(if (compact) 8.dp else 20.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            when (prefs.layout) {
                PlayerLayout.Vinyl -> Box(Modifier.size(280.dp).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color.DarkGray, Color.Black))), contentAlignment = Alignment.Center) {
                    Artwork(t, accent, 120.dp, 60) }
                PlayerLayout.Compact -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Artwork(t, accent, 84.dp, prefs.cornerRadius)
                    Spacer(Modifier.width(16.dp))
                    Column { Text(t.title, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(t.artist, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .7f)) }
                }
                else -> Artwork(t, accent, if (minimal) 320.dp else 300.dp, if (minimal) 8 else prefs.cornerRadius)
            }
        }
        if (!compact) {
            Spacer(Modifier.height(24.dp))
            if (prefs.showLyricsLine && !minimal) {
                var lines by remember(t.id) { mutableStateOf<List<Pair<Long,String>>>(emptyList()) }
                LaunchedEffect(t.id) { lines = Streaming.lyrics(t) }
                val cur = lines.lastOrNull { it.first <= position }?.second
                    ?: lines.firstOrNull()?.second ?: "♪ ${t.title}"
                Text(cur, color = accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(t.title, fontWeight = FontWeight.Bold, fontSize = if (minimal) 26.sp else 23.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(t.artist + if (t.album.isNotBlank()) " • ${t.album}" else "",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = .7f))
            if (prefs.showQualityBadge) Text(t.quality, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(18.dp))
        Slider(value = if (duration > 0) position.toFloat() / duration else 0f,
            onValueChange = { if (duration > 0) onSeek((it * duration).toLong()) },
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
        Row(Modifier.fillMaxWidth()) { Text(fmt(position), Modifier.weight(1f), fontSize = 12.sp); Text(fmt(duration), fontSize = 12.sp) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onShuffle) { Icon(Icons.Filled.Shuffle, "Shuffle", tint = if (shuffle) accent else MaterialTheme.colorScheme.onSurface) }
            IconButton(onClick = onPrev, modifier = Modifier.size(56.dp)) { Icon(Icons.Filled.SkipPrevious, "Previous", Modifier.size(36.dp)) }
            FilledIconButton(onClick = onToggle, modifier = Modifier.size(72.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = accent)) {
                Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Play/Pause", Modifier.size(38.dp), tint = Color.White) }
            IconButton(onClick = onNext, modifier = Modifier.size(56.dp)) { Icon(Icons.Filled.SkipNext, "Next", Modifier.size(36.dp)) }
            IconButton(onClick = onRepeat) { Icon(Icons.Filled.Repeat, "Repeat", tint = if (repeat) accent else MaterialTheme.colorScheme.onSurface) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = { onSeekBy(-5000) }) { Text("-5s", color = accent) }
            TextButton(onClick = { onSeekBy(5000) }) { Text("+5s", color = accent) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            IconButton(onClick = onLyrics) { Icon(Icons.Filled.Lyrics, "Lyrics", tint = accent) }
            IconButton(onClick = onDownload) { Icon(Icons.Filled.Download, "Download", tint = accent) }
            IconButton(onClick = onArtist) { Icon(Icons.Filled.Person, "Go to artist", tint = accent) }
            IconButton(onClick = onAlbum) { Icon(Icons.Filled.Album, "Go to album", tint = accent) }
            val ctx = androidx.compose.ui.platform.LocalContext.current
            IconButton(onClick = {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, t.title + " — " + t.artist + " on FluxMusic") }
                ctx.startActivity(android.content.Intent.createChooser(send, "Share song"))
            }) { Icon(Icons.Filled.Share, "Share", tint = accent) }
        }
        if (prefs.showQualityBadge) Text("Quality passport: " + t.quality + " • " + fmt(duration) +
            if (t.id.startsWith("download:")) " • Offline" else if (t.id.startsWith("addon:")) " • Addon stream" else " • Local",
            color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        if (queue.size > 1 && !minimal) {
            SectionTitle("Up Next")
            queue.filter { it.id != t.id }.take(10).forEach { q ->
                TrackRow(q, prefs, accent, false, { onQueuePlay(q) }) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun SettingsScreen(prefs: Prefs, accent: Color, onPrefs: (Prefs) -> Unit, onBack: () -> Unit,
                   onExport: () -> Unit, onImport: () -> Unit, onScan: () -> Unit, onImportFiles: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item { Row(Modifier.padding(12.dp, 16.dp, 20.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") }
            Text("Settings", fontWeight = FontWeight.Bold, fontSize = 24.sp) } }

        item { SectionTitle("Profile") }
        item { OutlinedTextField(prefs.profileName, { onPrefs(prefs.copy(profileName = it)) },
            label = { Text("Display name") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) }

        item { SectionTitle("Appearance — make it yours") }
        item { ChoiceRow("Theme", AppTheme.values().map { it.name }, prefs.theme.name, accent) {
            onPrefs(prefs.copy(theme = AppTheme.valueOf(it))) } }
        item { ChoiceRow("Accent", Accent.values().map { it.name }, prefs.accent.name, accent) {
            onPrefs(prefs.copy(accent = Accent.valueOf(it))) } }
        item { ChoiceRow("Player layout", PlayerLayout.values().map { it.name }, prefs.layout.name, accent) {
            onPrefs(prefs.copy(layout = PlayerLayout.valueOf(it))) } }
        item { SliderRow("Font size", prefs.fontScale, .85f, 1.3f, accent) { onPrefs(prefs.copy(fontScale = it)) } }
        item { SliderRow("Corner radius", prefs.cornerRadius.toFloat(), 0f, 36f, accent) { onPrefs(prefs.copy(cornerRadius = it.toInt())) } }
        item { SwitchRow("Glass surfaces", prefs.glass, accent) { onPrefs(prefs.copy(glass = it)) } }
        item { SwitchRow("Compact library rows", prefs.compactRows, accent) { onPrefs(prefs.copy(compactRows = it)) } }
        item { SwitchRow("Lyric line on player", prefs.showLyricsLine, accent) { onPrefs(prefs.copy(showLyricsLine = it)) } }
        item { SwitchRow("Quality badge", prefs.showQualityBadge, accent) { onPrefs(prefs.copy(showQualityBadge = it)) } }

        item { SectionTitle("Playback") }
        item { SwitchRow("Automix (initial)", prefs.automix, accent) { onPrefs(prefs.copy(automix = it)) } }
        item { SliderRow("Crossfade seconds", prefs.crossfadeSec.toFloat(), 0f, 12f, accent) { onPrefs(prefs.copy(crossfadeSec = it.toInt())) } }
        item { ChoiceRow("Speed", listOf("0.75", "1.0", "1.25", "1.5", "2.0"), prefs.playbackSpeed.toString(), accent) {
            onPrefs(prefs.copy(playbackSpeed = it.toFloat())) } }
        item { ChoiceRow("Sleep timer (min)", listOf("0", "15", "30", "45", "60"), prefs.sleepTimerMin.toString(), accent) {
            onPrefs(prefs.copy(sleepTimerMin = it.toInt())) } }
        item { ChoiceRow("EQ preset", listOf("Flat", "Bass", "Vocal", "Treble", "Live"), prefs.eqPreset, accent) {
            onPrefs(prefs.copy(eqPreset = it)) } }

        item { SectionTitle("Addons") }
        item { OutlinedTextField(prefs.addonUrl, { onPrefs(prefs.copy(addonUrl = it)) },
            label = { Text("Addon address") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) }
        item { ChoiceRow("Audio quality", listOf("hi_res","lossless","high"), prefs.streamQuality, accent) {
            onPrefs(prefs.copy(streamQuality = it)) } }
        item { SwitchRow("Cellular streaming", prefs.cellularStreaming, accent) { onPrefs(prefs.copy(cellularStreaming = it)) } }
        item { SectionTitle("Library") }
        item { ActionRow(Icons.Filled.LibraryMusic, "Scan device music", accent, onScan) }
        item { ActionRow(Icons.Filled.FileOpen, "Import audio files", accent, onImportFiles) }

        item { SectionTitle("Backup") }
        item { Text("Exports settings, library, playlists, history and Wrapped as one JSON file. " +
            "Restore merges — it never deletes what's already here. Save it to Drive or Files and restore on a new phone.",
            Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = .7f), fontSize = 13.sp) }
        item { ActionRow(Icons.Filled.CloudUpload, "Back up now (export file)", accent, onExport) }
        item { ActionRow(Icons.Filled.CloudDownload, "Restore from backup file", accent, onImport) }

        item { SectionTitle("More customization") }
        item { SwitchRow("Tab bar labels", prefs.tabLabels, accent) { onPrefs(prefs.copy(tabLabels = it)) } }
        item { ChoiceRow("Font", listOf("Rounded","Classic","Serif","Mono"), prefs.fontChoice, accent) {
            onPrefs(prefs.copy(fontChoice = it)) } }
        item { SliderRow("Accent intensity", prefs.accentIntensity, .4f, 1f, accent) { onPrefs(prefs.copy(accentIntensity = it)) } }
        item { ChoiceRow("Player background", listOf("Artwork","Gradient","Plain"), prefs.playerBackground, accent) {
            onPrefs(prefs.copy(playerBackground = it)) } }
        item { SwitchRow("Cover motion", prefs.coverMotion, accent) { onPrefs(prefs.copy(coverMotion = it)) } }
        item { SwitchRow("Volume level (loudness)", prefs.loudness, accent) { onPrefs(prefs.copy(loudness = it)) } }
        item { SwitchRow("Grid library", prefs.gridLibrary, accent) { onPrefs(prefs.copy(gridLibrary = it)) } }
        item { ChoiceRow("Wi-Fi quality", listOf("hi_res","lossless","high"), prefs.wifiQuality, accent) {
            onPrefs(prefs.copy(wifiQuality = it, streamQuality = it)) } }
        item { ChoiceRow("Download quality", listOf("hi_res","lossless","high"), prefs.downloadQuality, accent) {
            onPrefs(prefs.copy(downloadQuality = it)) } }
        item { SectionTitle("Addon health") }
        item {
            var health by remember { mutableStateOf("Not checked yet") }
            val scope = rememberCoroutineScope()
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(health, color = accent, fontSize = 13.sp)
                TextButton(onClick = { health = "Checking…"
                    scope.launch { health = Streaming.health(prefs.addonUrl) } }) { Text("Check addon", color = accent) }
            }
        }
        item { SectionTitle("Google Drive backup") }
        item { OutlinedTextField(prefs.driveClientId, { onPrefs(prefs.copy(driveClientId = it)) },
            label = { Text("Google client ID (yours, change anytime)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) }
        item { SwitchRow("Automatic backup", prefs.autoBackup, accent) { onPrefs(prefs.copy(autoBackup = it)) } }
        item { Text("Sign in with the Google account you want in the Drive flow; until a client ID is set, Back up now exports a file you can save to Drive.",
            Modifier.padding(horizontal = 20.dp), fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f)) }
        item { SectionTitle("About") }
        item { Text("FluxMusic for Android — replica of the iOS app: Home, Explore, Library, Stats, Search, addon streaming, synced lyrics, five player layouts, backup and deep customization.",
            Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = .7f), fontSize = 13.sp) }
    }
}

@Composable fun ChoiceRow(label: String, options: List<String>, selected: String, accent: Color, onPick: (String) -> Unit) {
    Column(Modifier.padding(20.dp, 8.dp)) {
        Text(label, fontWeight = FontWeight.SemiBold); Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(options) { o ->
                FilterChip(selected = o == selected, onClick = { onPick(o) }, label = { Text(o) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accent, selectedLabelColor = Color.White))
            }
        }
    }
}
@Composable fun SliderRow(label: String, value: Float, min: Float, max: Float, accent: Color, onChange: (Float) -> Unit) {
    Column(Modifier.padding(20.dp, 6.dp)) {
        Text(label, fontWeight = FontWeight.SemiBold)
        Slider(value, onChange, valueRange = min..max,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
    }
}
@Composable fun SwitchRow(label: String, value: Boolean, accent: Color, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(20.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = accent))
    }
}
@Composable fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, accent: Color, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(20.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = accent); Spacer(Modifier.width(14.dp)); Text(label, fontWeight = FontWeight.SemiBold)
    }
}
