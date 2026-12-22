package dev.sadakat.qiraat.core.data.player

import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import dev.sadakat.qiraat.core.domain.audio.QuranAudioUrls
import dev.sadakat.qiraat.core.domain.player.QuranWord
import dev.sadakat.qiraat.core.domain.player.WordAudio
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** [WordAudio] on an ExoPlayer of its own, made by [createPlayer] when the first word is said. Main thread only. */
@OptIn(UnstableApi::class)
class ExoWordAudio(private val createPlayer: () -> ExoPlayer) : WordAudio {

    private val _saying = MutableStateFlow<QuranWord?>(null)
    override val saying: StateFlow<QuranWord?> = _saying.asStateFlow()

    private val player by lazy { createPlayer().apply { addListener(listener) } }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) stop()
        }

        // Offline, say: the word stays unsaid, and the next tap tries again.
        override fun onPlayerError(error: PlaybackException) = stop()

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            // A call, or another app's sound, took over.
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS) stop()
        }
    }

    override fun say(word: QuranWord, file: QuranAudioUrls.AudioFile, spanMs: LongRange) {
        val span = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(spanMs.first)
            .setEndPositionMs(spanMs.last)
            .build()
        player.setMediaItem(
            MediaItem.Builder()
                .setUri(file.url.toUri())
                .setClippingConfiguration(span)
                .build(),
        )
        player.prepare()
        player.play()
        _saying.value = word
    }

    override fun stop() {
        if (_saying.value == null) return
        _saying.value = null
        player.stop()
    }
}
