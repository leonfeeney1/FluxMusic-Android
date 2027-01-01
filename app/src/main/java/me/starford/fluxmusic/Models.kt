package me.starford.fluxmusic

data class Track(val id: String, val title: String, val artist: String, val album: String,
    val uri: String, val durationMs: Long = 0, val addedAt: Long = System.currentTimeMillis(),
    val artworkUrl: String = "", val quality: String = "LOCAL")
data class Playlist(val id: String, val name: String, val trackIds: List<String> = emptyList())
data class PlayEvent(val trackId: String, val title: String, val artist: String, val at: Long)

enum class Tab { Home, Explore, Library, Stats, Search }
enum class PlayerLayout { Classic, Compact, Minimal, Vinyl, Immersive }
enum class AppTheme { Black, White, Blue, Midnight, Sunset }
enum class Accent { ElectricBlue, Cyan, Violet, Coral, Lime, Amber }

data class Prefs(
    val theme: AppTheme = AppTheme.Blue,
    val accent: Accent = Accent.ElectricBlue,
    val layout: PlayerLayout = PlayerLayout.Classic,
    val fontScale: Float = 1f,
    val cornerRadius: Int = 24,
    val glass: Boolean = true,
    val showLyricsLine: Boolean = true,
    val showQualityBadge: Boolean = true,
    val automix: Boolean = false,
    val crossfadeSec: Int = 0,
    val playbackSpeed: Float = 1f,
    val sleepTimerMin: Int = 0,
    val eqPreset: String = "Flat",
    val gridLibrary: Boolean = false,
    val compactRows: Boolean = false,
    val profileName: String = "Flux Listener",
    val addonUrl: String = "https://bitchord-tidal.vercel.app",
    val streamQuality: String = "lossless",
    val cellularStreaming: Boolean = true,
    val tabLabels: Boolean = true,
    val fontChoice: String = "Rounded",
    val accentIntensity: Float = 1f,
    val playerBackground: String = "Artwork",
    val coverMotion: Boolean = true,
    val loudness: Boolean = false,
    val wifiQuality: String = "lossless",
    val downloadQuality: String = "lossless",
    val driveClientId: String = "",
    val autoBackup: Boolean = true,
    val appearance: String = "Dark",
    val transition: String = "Gapless",
    val autoplay: Boolean = true,
    val normalize: Boolean = false,
    val cacheLimitMb: Int = 500,
    val scrobbleUser: String = "",
    val headphones: String = "None",
    val eqBands: String = "0,0,0,0,0",
    val appIcon: String = "Black",
    val recommendations: String = "Auto",
    val directSource: String = "Always",
    val frameless: Boolean = false,
    val gesturePlayer: Boolean = true,
    val lyricsFontSize: Int = 19,
    val jamName: String = "",
    val onboarded: Boolean = false,
)
