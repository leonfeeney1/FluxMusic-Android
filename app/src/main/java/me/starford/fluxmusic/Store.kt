package me.starford.fluxmusic

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Local persistence + portable JSON backup (settings, library, Wrapped/history).
 *  Same spirit as iOS BackupEnvelope: union-merge restore, never wipes. */
class Store(ctx: Context) {
    private val sp = ctx.getSharedPreferences("fluxmusic", Context.MODE_PRIVATE)

    fun savePrefs(p: Prefs) = sp.edit().putString("prefs", JSONObject().apply {
        put("theme", p.theme.name); put("accent", p.accent.name); put("layout", p.layout.name)
        put("fontScale", p.fontScale.toDouble()); put("cornerRadius", p.cornerRadius)
        put("glass", p.glass); put("showLyricsLine", p.showLyricsLine); put("showQualityBadge", p.showQualityBadge)
        put("automix", p.automix); put("crossfadeSec", p.crossfadeSec); put("playbackSpeed", p.playbackSpeed.toDouble())
        put("sleepTimerMin", p.sleepTimerMin); put("eqPreset", p.eqPreset); put("gridLibrary", p.gridLibrary)
        put("compactRows", p.compactRows); put("profileName", p.profileName)
        put("addonUrl", p.addonUrl); put("streamQuality", p.streamQuality); put("cellularStreaming", p.cellularStreaming)
        put("tabLabels", p.tabLabels); put("fontChoice", p.fontChoice); put("accentIntensity", p.accentIntensity.toDouble())
        put("playerBackground", p.playerBackground); put("coverMotion", p.coverMotion); put("loudness", p.loudness)
        put("wifiQuality", p.wifiQuality); put("downloadQuality", p.downloadQuality)
        put("driveClientId", p.driveClientId); put("autoBackup", p.autoBackup)
        put("appearance", p.appearance); put("transition", p.transition); put("autoplay", p.autoplay)
        put("normalize", p.normalize); put("cacheLimitMb", p.cacheLimitMb); put("scrobbleUser", p.scrobbleUser)
        put("headphones", p.headphones); put("eqBands", p.eqBands); put("appIcon", p.appIcon)
        put("recommendations", p.recommendations); put("directSource", p.directSource)
        put("frameless", p.frameless); put("gesturePlayer", p.gesturePlayer)
        put("lyricsFontSize", p.lyricsFontSize); put("jamName", p.jamName); put("onboarded", p.onboarded)
    }.toString()).apply()

    fun loadPrefs(): Prefs {
        val s = sp.getString("prefs", null) ?: return Prefs()
        return runCatching { val o = JSONObject(s); Prefs(
            theme = enumOr(o.optString("theme"), AppTheme.Blue), accent = enumOr(o.optString("accent"), Accent.ElectricBlue),
            layout = enumOr(o.optString("layout"), PlayerLayout.Classic), fontScale = o.optDouble("fontScale", 1.0).toFloat(),
            cornerRadius = o.optInt("cornerRadius", 24), glass = o.optBoolean("glass", true),
            showLyricsLine = o.optBoolean("showLyricsLine", true), showQualityBadge = o.optBoolean("showQualityBadge", true),
            automix = o.optBoolean("automix"), crossfadeSec = o.optInt("crossfadeSec"),
            playbackSpeed = o.optDouble("playbackSpeed", 1.0).toFloat(), sleepTimerMin = o.optInt("sleepTimerMin"),
            eqPreset = o.optString("eqPreset", "Flat"), gridLibrary = o.optBoolean("gridLibrary"),
            compactRows = o.optBoolean("compactRows"), profileName = o.optString("profileName", "Flux Listener"),
            addonUrl = o.optString("addonUrl", "https://bitchord-tidal.vercel.app"),
            streamQuality = o.optString("streamQuality", "lossless"), cellularStreaming = o.optBoolean("cellularStreaming", true),
            tabLabels = o.optBoolean("tabLabels", true), fontChoice = o.optString("fontChoice", "Rounded"),
            accentIntensity = o.optDouble("accentIntensity", 1.0).toFloat(),
            playerBackground = o.optString("playerBackground", "Artwork"), coverMotion = o.optBoolean("coverMotion", true),
            loudness = o.optBoolean("loudness"), wifiQuality = o.optString("wifiQuality", "lossless"),
            downloadQuality = o.optString("downloadQuality", "lossless"), driveClientId = o.optString("driveClientId"),
            autoBackup = o.optBoolean("autoBackup", true),
            appearance = o.optString("appearance", "Dark"), transition = o.optString("transition", "Gapless"),
            autoplay = o.optBoolean("autoplay", true), normalize = o.optBoolean("normalize"),
            cacheLimitMb = o.optInt("cacheLimitMb", 500), scrobbleUser = o.optString("scrobbleUser"),
            headphones = o.optString("headphones", "None"), eqBands = o.optString("eqBands", "0,0,0,0,0"),
            appIcon = o.optString("appIcon", "Black"), recommendations = o.optString("recommendations", "Auto"),
            directSource = o.optString("directSource", "Always"), frameless = o.optBoolean("frameless"),
            gesturePlayer = o.optBoolean("gesturePlayer", true), lyricsFontSize = o.optInt("lyricsFontSize", 19),
            jamName = o.optString("jamName"), onboarded = o.optBoolean("onboarded"))
        }.getOrDefault(Prefs())
    }

    fun saveLibrary(tracks: List<Track>, liked: Set<String>, playlists: List<Playlist>, history: List<PlayEvent>, searches: List<String>) {
        sp.edit().putString("backup", exportJson(tracks, liked, playlists, history, searches, loadPrefs())).apply()
    }

    fun exportJson(tracks: List<Track>, liked: Set<String>, playlists: List<Playlist>,
                   history: List<PlayEvent>, searches: List<String>, prefs: Prefs): String =
        JSONObject().apply {
            put("app", "FluxMusic"); put("platform", "android"); put("version", 1)
            put("createdAt", System.currentTimeMillis())
            put("tracks", JSONArray().apply { tracks.forEach { put(JSONObject().apply {
                put("id", it.id); put("title", it.title); put("artist", it.artist); put("album", it.album)
                put("uri", it.uri); put("durationMs", it.durationMs); put("addedAt", it.addedAt); put("artworkUrl", it.artworkUrl); put("quality", it.quality) }) } })
            put("liked", JSONArray(liked.toList()))
            put("playlists", JSONArray().apply { playlists.forEach { put(JSONObject().apply {
                put("id", it.id); put("name", it.name); put("trackIds", JSONArray(it.trackIds)) }) } })
            put("history", JSONArray().apply { history.forEach { put(JSONObject().apply {
                put("trackId", it.trackId); put("title", it.title); put("artist", it.artist); put("at", it.at) }) } })
            put("searches", JSONArray(searches))
            put("profileName", prefs.profileName); put("theme", prefs.theme.name); put("layout", prefs.layout.name)
        }.toString(2)

    data class Imported(val tracks: List<Track>, val liked: Set<String>, val playlists: List<Playlist>,
                        val history: List<PlayEvent>, val searches: List<String>)

    fun parseImport(json: String): Imported? = runCatching {
        val o = JSONObject(json)
        val tracks = mutableListOf<Track>(); val ta = o.optJSONArray("tracks") ?: JSONArray()
        for (i in 0 until ta.length()) { val t = ta.getJSONObject(i)
            tracks += Track(t.optString("id"), t.optString("title", "Unknown"), t.optString("artist", "Unknown Artist"),
                t.optString("album"), t.optString("uri"), t.optLong("durationMs"), t.optLong("addedAt"), t.optString("artworkUrl"), t.optString("quality", "LOCAL")) }
        val liked = mutableSetOf<String>(); val la = o.optJSONArray("liked") ?: JSONArray()
        for (i in 0 until la.length()) liked += la.optString(i)
        val pls = mutableListOf<Playlist>(); val pa = o.optJSONArray("playlists") ?: JSONArray()
        for (i in 0 until pa.length()) { val p = pa.getJSONObject(i); val ids = mutableListOf<String>()
            val ia = p.optJSONArray("trackIds") ?: JSONArray(); for (j in 0 until ia.length()) ids += ia.optString(j)
            pls += Playlist(p.optString("id"), p.optString("name", "Playlist"), ids) }
        val hist = mutableListOf<PlayEvent>(); val ha = o.optJSONArray("history") ?: JSONArray()
        for (i in 0 until ha.length()) { val h = ha.getJSONObject(i)
            hist += PlayEvent(h.optString("trackId"), h.optString("title"), h.optString("artist"), h.optLong("at")) }
        val searches = mutableListOf<String>(); val sa = o.optJSONArray("searches") ?: JSONArray()
        for (i in 0 until sa.length()) searches += sa.optString(i)
        Imported(tracks, liked, pls, hist, searches)
    }.getOrNull()

    fun loadImported(): Imported? = sp.getString("backup", null)?.let { parseImport(it) }
    fun loadSet(key: String): Set<String> = sp.getStringSet(key, emptySet())?.toSet() ?: emptySet()
    fun saveSet(key: String, v: Set<String>) = sp.edit().putStringSet(key, v).apply()
    fun cacheBytes(ctx: android.content.Context): Long =
        listOf(ctx.cacheDir, java.io.File(ctx.filesDir, "downloads")).sumOf { d ->
            d.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
    fun clearCache(ctx: android.content.Context) { ctx.cacheDir.deleteRecursively() }
}

inline fun <reified T : Enum<T>> enumOr(name: String, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: fallback
