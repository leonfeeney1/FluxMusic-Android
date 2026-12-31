package me.starford.fluxmusic

import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/** Background playback + lock-screen / notification controls (Media3 session). */
object PlayerHolder {
    private var instance: ExoPlayer? = null
    fun get(ctx: android.content.Context): ExoPlayer =
        instance ?: ExoPlayer.Builder(ctx.applicationContext).build().also { instance = it }
}

private var eq: android.media.audiofx.Equalizer? = null
fun applyEq(player: ExoPlayer, preset: String) {
    runCatching {
        val e = eq ?: android.media.audiofx.Equalizer(0, player.audioSessionId).also { eq = it }
        e.enabled = preset != "Flat"
        val gains = when (preset) {
            "Bass" -> listOf(600, 400, 0, 0, 0); "Vocal" -> listOf(0, 200, 500, 400, 0)
            "Treble" -> listOf(0, 0, 0, 400, 600); "Live" -> listOf(300, 100, 300, 100, 300)
            else -> listOf(0, 0, 0, 0, 0)
        }
        for (i in 0 until e.numberOfBands.toInt()) {
            val g = gains.getOrElse(i) { 0 }.coerceIn(e.bandLevelRange[0].toInt(), e.bandLevelRange[1].toInt())
            e.setBandLevel(i.toShort(), g.toShort())
        }
    }
}

class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    override fun onCreate() {
        super.onCreate()
        session = MediaSession.Builder(this, PlayerHolder.get(this)).build()
    }
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session
    override fun onDestroy() {
        session?.run { release() }; session = null; super.onDestroy()
    }
}
