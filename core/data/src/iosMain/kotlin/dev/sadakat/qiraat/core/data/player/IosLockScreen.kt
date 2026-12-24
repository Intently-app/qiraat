package dev.sadakat.qiraat.core.data.player

import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.repository.QuranText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import platform.MediaPlayer.MPChangePlaybackPositionCommandEvent
import platform.MediaPlayer.MPMediaItemPropertyAlbumTitle
import platform.MediaPlayer.MPMediaItemPropertyArtist
import platform.MediaPlayer.MPMediaItemPropertyPlaybackDuration
import platform.MediaPlayer.MPMediaItemPropertyTitle
import platform.MediaPlayer.MPNowPlayingInfoCenter
import platform.MediaPlayer.MPNowPlayingInfoPropertyElapsedPlaybackTime
import platform.MediaPlayer.MPNowPlayingInfoPropertyPlaybackRate
import platform.MediaPlayer.MPRemoteCommandCenter
import platform.MediaPlayer.MPRemoteCommandHandlerStatusSuccess

/**
 * The system's media controls (lock screen, Control Center) for [player]: next and previous move by
 * ayah, the seek bar spans the whole surah, and the Now Playing card says what plays and where.
 */
@Suppress("LongParameterList") // What it asks of the player beyond the port.
internal class IosLockScreen(
    private val player: QuranPlayer,
    private val quranText: QuranText,
    private val scope: CoroutineScope,
    private val isToPlay: () -> Boolean,
    private val pause: () -> Unit,
    private val surahPositionMs: () -> Long,
    private val surahDurationMs: () -> Long,
) {

    /** The second the card last showed, to refresh it once per second. */
    private var lastSecond = -1L

    /** Play/pause, next/previous by ayah, and the seek bar spanning the whole surah. */
    fun wire() {
        val center = MPRemoteCommandCenter.sharedCommandCenter()
        center.playCommand.addTargetWithHandler {
            // As the app's own button: an ended surah needs more than a rate to play again.
            if (!isToPlay()) player.togglePlayPause()
            MPRemoteCommandHandlerStatusSuccess
        }
        center.pauseCommand.addTargetWithHandler {
            pause()
            MPRemoteCommandHandlerStatusSuccess
        }
        center.togglePlayPauseCommand.addTargetWithHandler {
            player.togglePlayPause()
            MPRemoteCommandHandlerStatusSuccess
        }
        center.nextTrackCommand.addTargetWithHandler {
            player.nextAyah()
            MPRemoteCommandHandlerStatusSuccess
        }
        center.previousTrackCommand.addTargetWithHandler {
            player.previousAyah()
            MPRemoteCommandHandlerStatusSuccess
        }
        center.changePlaybackPositionCommand.addTargetWithHandler { event ->
            val position = (event as? MPChangePlaybackPositionCommandEvent)?.positionTime ?: 0.0
            player.seekTo((position * MILLIS_PER_SECOND).toLong())
            MPRemoteCommandHandlerStatusSuccess
        }
    }

    /** The card for [playing]: the item, and (with a timeline) the surah's length and position. */
    fun show(playing: NowPlaying?) {
        if (playing == null) {
            MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = null
            return
        }
        scope.launch {
            val surah = runCatching { quranText.surah(playing.surah) }.getOrNull()
            MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = mapOf(
                MPMediaItemPropertyTitle to titleOf(surah?.nameEnglish, playing),
                MPMediaItemPropertyArtist to playing.track.artist,
                MPMediaItemPropertyAlbumTitle to (surah?.nameEnglish ?: ""),
                MPMediaItemPropertyPlaybackDuration to surahDurationMs().toDouble() / MILLIS_PER_SECOND,
                MPNowPlayingInfoPropertyElapsedPlaybackTime to surahPositionMs().toDouble() / MILLIS_PER_SECOND,
                MPNowPlayingInfoPropertyPlaybackRate to
                    if (playing.isPlaying) playing.speed.factor.toDouble() else 0.0,
            )
        }
    }

    /** Keeps the card's elapsed time current, once per second. */
    fun tick(playing: NowPlaying?) {
        val second = surahPositionMs() / MILLIS_PER_SECOND
        if (second == lastSecond || playing == null) return
        lastSecond = second
        show(playing)
    }

    private fun titleOf(surahName: String?, playing: NowPlaying): String {
        val name = surahName ?: "Surah ${playing.surah}"
        return if (playing.ayah == 0) "$name · Bismillah" else "$name ${playing.surah}:${playing.ayah}"
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L
    }
}
