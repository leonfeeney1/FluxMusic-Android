package me.starford.fluxmusic

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Addon protocol replica of iOS: GET {base}/search?q= , GET {base}/stream/{id}?quality= */
object Streaming {
    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 30000
        c.setRequestProperty("Accept", "application/json")
        c.setRequestProperty("User-Agent", "FluxMusic-Android")
        return c.inputStream.bufferedReader().readText()
    }
    fun base(raw: String): String {
        var s = raw.trim().trimEnd('/')
        if (!s.startsWith("http")) s = "https://$s"
        for (e in listOf("/manifest.json", "/manifest", "/search", "/stream"))
            if (s.lowercase().endsWith(e)) s = s.dropLast(e.length).trimEnd('/')
        return s
    }
    suspend fun search(addon: String, q: String): List<Track> = withContext(Dispatchers.IO) {
        val b = base(addon)
        val json = get("$b/search?q=" + URLEncoder.encode(q, "UTF-8"))
        val arr: JSONArray = runCatching { JSONArray(json) }.getOrElse {
            val o = JSONObject(json)
            listOf("tracks", "data", "results", "items").firstNotNullOfOrNull { o.optJSONArray(it) } ?: JSONArray()
        }
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id"); val title = o.optString("title")
            if (id.isBlank() || title.isBlank()) null else Track(
                id = "addon:$id", title = title,
                artist = o.optString("artist", "Unknown Artist"), album = o.optString("album"),
                uri = o.optString("streamURL").ifBlank { o.optString("streamUrl") },
                durationMs = (o.optDouble("duration", 0.0) * 1000).toLong(),
                artworkUrl = listOf("artwork", "artworkUrl", "cover", "image", "thumbnail")
                    .firstNotNullOfOrNull { o.optString(it).takeIf { v -> v.startsWith("http") } } ?: "",
                quality = when {
                    (o.optInt("bitDepth") > 16) -> "HI-RES"
                    o.optString("quality").isNotBlank() -> o.optString("quality").uppercase()
                    else -> "STREAM"
                })
        }
    }
    suspend fun resolve(addon: String, track: Track, quality: String): Track = withContext(Dispatchers.IO) {
        if (track.uri.startsWith("http")) return@withContext track
        val id = track.id.removePrefix("addon:")
        val json = get("${base(addon)}/stream/${URLEncoder.encode(id, "UTF-8")}?quality=$quality&atmos=none")
        var o = JSONObject(json)
        o.optJSONObject("stream")?.let { o = it }; o.optJSONObject("data")?.let { if (it.has("url")) o = it }
        val url = listOf("url", "directUrl", "streamUrl", "downloadUrl", "mediaUrl")
            .firstNotNullOfOrNull { o.optString(it).takeIf { v -> v.startsWith("http") } }
            ?: error("Addon returned no stream")
        val bd = o.optInt("bitDepth"); val codec = o.optString("codec").uppercase()
        track.copy(uri = url, quality = when {
            bd > 16 -> "HI-RES ${bd}-BIT"; codec.isNotBlank() -> codec; else -> track.quality })
    }
    suspend fun health(addon: String): String = withContext(Dispatchers.IO) {
        runCatching {
            val o = JSONObject(get("${base(addon)}/manifest.json"))
            "Online • " + o.optString("name", "Addon") + " " + o.optString("version")
        }.getOrElse { "Unreachable: ${it.message}" }
    }
    suspend fun podcasts(q: String): List<Track> = withContext(Dispatchers.IO) {
        val json = get("https://itunes.apple.com/search?media=podcast&entity=podcastEpisode&limit=30&term=" +
            URLEncoder.encode(q, "UTF-8"))
        val arr = JSONObject(json).optJSONArray("results") ?: JSONArray()
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val url = o.optString("episodeUrl"); if (url.isBlank()) null else Track(
                id = "podcast:" + o.optLong("trackId"), title = o.optString("trackName", "Episode"),
                artist = o.optString("collectionName", "Podcast"), album = "Podcast", uri = url,
                durationMs = o.optLong("trackTimeMillis"), artworkUrl = o.optString("artworkUrl600"),
                quality = "PODCAST")
        }
    }
    suspend fun download(ctx: android.content.Context, addon: String, track: Track, quality: String): Track =
        withContext(Dispatchers.IO) {
            val resolved = resolve(addon, track, quality)
            val dir = java.io.File(ctx.filesDir, "downloads").apply { mkdirs() }
            val safe = (track.artist + " - " + track.title).replace(Regex("[^A-Za-z0-9 ._-]"), "_")
            val out = java.io.File(dir, safe + ".audio")
            URL(resolved.uri).openStream().use { input -> out.outputStream().use { input.copyTo(it) } }
            resolved.copy(id = "download:" + track.id.removePrefix("addon:"), uri = out.absolutePath, quality = "DOWNLOADED")
        }
    suspend fun lyrics(track: Track): List<Pair<Long, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val q = URLEncoder.encode("${track.title} ${track.artist}", "UTF-8")
            val arr = JSONArray(get("https://lrclib.net/api/search?q=$q"))
            if (arr.length() == 0) return@runCatching emptyList()
            val o = arr.getJSONObject(0)
            val synced = o.optString("syncedLyrics")
            if (synced.isNotBlank()) synced.lines().mapNotNull { line ->
                val m = Regex("""\[(\d+):(\d+(?:\.\d+)?)\]\s?(.*)""").find(line) ?: return@mapNotNull null
                ((m.groupValues[1].toLong() * 60 + m.groupValues[2].toDouble()) * 1000).toLong() to m.groupValues[3]
            } else o.optString("plainLyrics").lines().filter { it.isNotBlank() }.map { 0L to it }
        }.getOrDefault(emptyList())
    }

    /** Import a public playlist link (Spotify / Apple Music / YouTube) or a pasted
     *  track list: read song titles off the public page, match each on the addon. */
    suspend fun importLink(addon: String, input: String): List<Track> = withContext(Dispatchers.IO) {
        val lines = if (input.trim().startsWith("http")) {
            val html = runCatching { get(input.trim()) }.getOrDefault("")
            val titles = Regex(""""(?:name|title)"\s*:\s*"([^"]{3,90})"""").findAll(html)
                .map { it.groupValues[1] }.filter { !it.contains("http") }.distinct().take(40).toList()
            val og = Regex("""property="og:title" content="([^"]+)"""").find(html)?.groupValues?.get(1)
            (listOfNotNull(og) + titles).distinct()
        } else input.lines().map { it.trim() }.filter { it.length > 2 }.take(60)
        lines.flatMap { line ->
            val clean = line.replace(Regex("\\s*[-|].*?(Spotify|Apple Music|YouTube).*$"), "").trim()
            runCatching { search(addon, clean).take(1) }.getOrDefault(emptyList())
        }.distinctBy { it.id }
    }
    suspend fun latestRelease(): String = withContext(Dispatchers.IO) {
        runCatching {
            val o = JSONObject(get("https://api.github.com/repos/leonfeeney1/FluxMusic-Android/releases/latest"))
            o.optString("tag_name", "unknown") + " — " + o.optString("name")
        }.getOrElse { "Check failed: ${it.message}" }
    }
    fun directTrack(url: String): Track = Track(
        id = "direct:" + url.hashCode(), title = url.substringAfterLast('/').substringBefore('?')
            .ifBlank { "Direct source" }, artist = "Direct source", album = "", uri = url, quality = "DIRECT")
}
