# FluxMusic for Android

Kotlin + Jetpack Compose + Media3 (ExoPlayer). One-on-one Android replica of the FluxMusic iOS app, matched screen-by-screen against the native iOS source, plus extra Android customization.

## Replica features (1.2.0)
- Bottom bar **Home, Explore, Library, Stats, Search** (Stats right of Library), logo + profile header, glass mini-player with progress, tab-label toggle, first-run welcome.
- **Home**: greeting, Speed Dial, Jump Back In, Wrapped card, Made For You, Top Picks, Top Charts, New Releases (addon), Find Your Mood, Recently Added, playlists.
- **Explore**: genres, Infinite Radio stations, Top Charts / New Music, Artists You Love, Podcasts, Jam, Name a Song, Import.
- **Artist / Album pages**: Play, Shuffle, Search, Save to library, local + addon tracks.
- **Playlist detail + Mix**: rename, delete, remove, save order, Mix smart-arrange (no artist back-to-back).
- **Song menu everywhere** (long-press or ⋮): Play Next, Add to Queue, Add to Playlist, Download, Go to Artist/Album, Start Jam.
- **Streaming addons** like iOS: `GET /search?q=`, `GET /stream/{id}?quality=&atmos=none`, quality passport, addon health, Wi-Fi/cellular/download quality, direct-source links.
- **Search**: Top Result, All/Songs/Artists/Albums filters, recent searches, streaming + local.
- **Player**: five layouts (Classic/Compact/Minimal/Vinyl/Immersive), Canvas animated artwork, queue panel (reorder/remove/clear), shuffle/repeat, ±5s, lyric line, quality badge/passport, download, share, lyric card, output picker, go to artist/album, background MediaSession with lock-screen controls.
- **Synced lyrics** full screen (LRCLIB), tap line to seek, adjustable lyric size.
- **Library**: Liked, Downloads (offline), History, Saved Albums, Saved Artists, Playlists, Jam, Name a Song, Import, device scan, file import.
- **Import**: public Spotify / Apple Music / YouTube playlist links or pasted track lists matched on the addon; direct audio links.
- **Jam**: start/join rooms with codes, share room + now-playing, room chat.
- **Name a Song**: microphone listening screen with live level.
- **Stats/Wrapped**: plays/minutes/streak, last-7-days chart, 12-week heatmap, Streak Garden, Sonic Fingerprint, busiest hour, top songs/artists/albums, Time Machine, Wrapped story + persona.
- **Podcasts**: episode search + playback.
- **Settings**: profile, appearance mode, themes, accents + intensity, app icon colour, player layout, frameless/gesture player, font choice/size, corners, glass, compact/grid, tab labels, cover motion, Automix/crossfade/gapless, autoplay, normalize, speed, sleep timer, EQ presets + 5-band curve, headphones, recommendations source, direct source, cache size/clear, scrobbling username, addon health, update checker, backup.
- **Backup**: JSON export/import union-merge (settings, library, playlists, history, Wrapped, searches); Google Drive client ID field + auto-backup toggle, Back Up Now file export.
- **Widget**: home-screen FluxMusic widget. Deep link scheme `fluxmusic://`.
- Exact FluxMusic logo (no redraw).

## Honest limits (not faked)
- Jam live sync and Name a Song fingerprint matching need room/recognition services Android does not provide here; screens, codes, sharing, chat and mic listening are real, sync/matching are not faked.
- Spotify/YouTube account sign-in sync and Drive OAuth need account/client setup; public playlist import and backup file flow work now.
- Canvas is animated artwork, not label-supplied motion video. Automix/crossfade are settings; full DSP mixing is a later phase.

## Build
JDK 17 + Android SDK 34: `./gradlew assembleRelease` or `codemagic.yaml`.

Package `me.starford.fluxmusic` • 1.2.0 (6) • minSdk 21, targetSdk 34.
GPL-3.0 licensed.
