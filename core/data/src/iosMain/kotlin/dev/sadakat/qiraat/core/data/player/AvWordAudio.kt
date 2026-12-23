package dev.sadakat.qiraat.core.data.player

import dev.sadakat.qiraat.core.data.audio.UrlSessionSurahDownloads
import dev.sadakat.qiraat.core.domain.audio.QuranAudioUrls
import dev.sadakat.qiraat.core.domain.player.QuranWord
import dev.sadakat.qiraat.core.domain.player.WordAudio
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.setActive
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerTimeControlStatusPaused
import platform.AVFoundation.forwardPlaybackEndTime
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.seekToTime
import platform.AVFoundation.timeControlStatus
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSURL

/** [WordAudio] on an AVPlayer of its own, in the audio session [AvQuranPlayer] set up. Main thread only. */
@OptIn(ExperimentalForeignApi::class)
class AvWordAudio(private val downloads: UrlSessionSurahDownloads, private val scope: CoroutineScope) : WordAudio {

    private val _saying = MutableStateFlow<QuranWord?>(null)
    override val saying: StateFlow<QuranWord?> = _saying.asStateFlow()

    private val player = AVPlayer()
    private var watching: Job? = null

    override fun say(word: QuranWord, file: QuranAudioUrls.AudioFile, spanMs: LongRange) {
        val url = downloads.localFileUrl(file.id) ?: NSURL.URLWithString(file.url) ?: return
        val item = AVPlayerItem(uRL = url)
        item.forwardPlaybackEndTime = timeOf(spanMs.last)
        player.replaceCurrentItemWithPlayerItem(item)
        // To the millisecond: by default a seek may land in the word before.
        player.seekToTime(timeOf(spanMs.first), toleranceBefore = timeOf(0), toleranceAfter = timeOf(0))
        AVAudioSession.sharedInstance().setActive(true, error = null)
        player.play()
        _saying.value = word
        watching?.cancel()
        watching = scope.launch { stopWhenOver(item) }
    }

    /**
     * Ends with the word. The player pauses at its end, and also for a call or unplugged headphones, which
     * send no "ended"; a file that can't be loaded (offline, say) fails without one too.
     */
    private suspend fun stopWhenOver(item: AVPlayerItem) {
        do {
            delay(WATCH_MS)
        } while (item.status != AVPlayerItemStatusFailed && player.timeControlStatus != AVPlayerTimeControlStatusPaused)
        stop()
    }

    override fun stop() {
        if (_saying.value == null) return
        _saying.value = null
        player.pause()
        player.replaceCurrentItemWithPlayerItem(null)
        watching?.cancel()
    }

    private fun timeOf(ms: Long) = CMTimeMake(value = ms, timescale = MS_PER_SECOND)

    private companion object {
        const val MS_PER_SECOND = 1_000
        const val WATCH_MS = 50L
    }
}
