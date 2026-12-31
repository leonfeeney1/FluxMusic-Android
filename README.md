# FluxMusic for Android

Kotlin + Jetpack Compose + Media3 (ExoPlayer). Android replica of the FluxMusic / LastWave iOS app (latest iOS source audited).

## Replica features (1.1.0)
- Bottom bar **Home, Explore, Library, Stats, Search**, logo + profile header, mini-player, tab-label toggle.
- **Home**: Jump Back In, Wrapped card, Made For You, Top Picks, Find Your Mood, Recently Added, playlists.
- **Explore**: genres, Top Charts / New Music (addon search), Artists You Love, Podcasts.
- **Artist / Album pages**: Play, Shuffle, Search, local + addon tracks.
- **Streaming addons** like iOS: `GET /search?q=`, `GET /stream/{id}?quality=&atmos=none`, quality passport, addon health check, Wi-Fi/cellular/download quality.
- **Synced lyrics** full screen (LRCLIB), tap line to seek; lyric line on player.
- **Player**: five layouts, queue, shuffle/repeat, ±5s, share, download, go to artist/album, background MediaSession (shared player).
- **Library**: Liked, Downloads (offline), History, Saved Albums/Artists, playlists, device scan, import.
- **Stats/Wrapped**: last-7-days chart, streak, top songs/artists, Wrapped story + persona.
- **Podcasts**: iTunes episode search + playback.
- **Customization**: themes, accents + intensity, font choice/size, corners, glass, compact/grid, player background, cover motion.
- **Playback**: real EQ presets, sleep timer, speed, Automix/crossfade settings.
- **Backup**: JSON export/import union-merge; Google Drive client ID field + auto-backup toggle.
- Exact FluxMusic logo (no redraw).

## Honest limits (not faked)
Jam, Canvas, Artist World/Mix editor, Spotify/YouTube import, recognition, Drive OAuth (needs your client ID) not in this build. Automix/crossfade DSP is a later phase.

## Build
JDK 17 + Android SDK 34: `./gradlew assembleDebug` or `codemagic.yaml`.

Package `me.starford.fluxmusic` • 1.1.0 (4) • minSdk 21, targetSdk 34.
GPL credit: based on LastWave by Clash Projects (iOS).
