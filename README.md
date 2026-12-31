# FluxMusic for Android

Kotlin + Jetpack Compose + Media3 (ExoPlayer). Phase 1 of the Android port of FluxMusic (iOS).

## What's here (Phase 1, honest scope)
- Same layout language as iOS: **Home, Explore, Library, Stats (Wrapped), Search** bottom bar, logo + profile header, mini-player.
- **Local library**: scan device audio (MediaStore), import audio files, likes, playlists (create + add), recent searches, play history.
- **Player**: background playback service with lock-screen/notification session, queue, shuffle, repeat, ±5s seek, seek bar.
- **Five player layouts** like iOS: Classic, Compact, Minimal, Vinyl, Immersive.
- **Customization**: themes (Black, White, Blue, Midnight, Sunset), 6 accents, font size, corner radius, glass surfaces, compact rows, lyric-line toggle, quality badge toggle, profile name.
- **Playback settings**: Automix toggle, crossfade seconds, speed, sleep timer, EQ preset (settings persist; DSP wiring is a later phase).
- **Backup**: export/import one JSON file with settings, library, playlists, history and Wrapped; restore union-merges, never wipes. Save to Drive/Files, restore on a new phone.
- Exact FluxMusic logo as launcher icon (no redraw).

## Not yet (later phases, not faked)
Streaming addons (Tidal etc.), synced lyrics, Canvas, Google Drive auto-backup, widgets, Android Auto polish, downloads manager.

## Build
Requires JDK 17 + Android SDK 34.
```
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```
Or use the included `codemagic.yaml` (Android workflow) / any CI with JDK 17 + Android SDK.

Package: `me.starford.fluxmusic` • Version 1.0.1 (2) • minSdk 21 (Android 5.0+), targetSdk 34.
