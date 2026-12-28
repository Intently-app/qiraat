package dev.sadakat.qiraat.core.domain.player

import dev.sadakat.qiraat.core.domain.model.RecitationMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The phone's own player ([phone]), until a speaker is ready: then the [speaker]'s, which goes on where the phone
 * was, with its repeat and sleep timer. Leaving the speaker brings the recitation back to the phone, paused: a
 * phone that suddenly recites aloud is a surprise. A passage (Reels, memorising) isn't carried over; it stays with
 * the screen that plays it.
 */
@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: only the player in use is listened to.
@Suppress("TooManyFunctions") // The player's whole surface, handed on.
class HandoverQuranPlayer(
    private val phone: QuranPlayer,
    private val speaker: QuranPlayer,
    speakers: Speakers,
    scope: CoroutineScope,
) : QuranPlayer {

    private val active = MutableStateFlow(phone)

    override val nowPlaying: StateFlow<NowPlaying?> = active.flatMapLatest { it.nowPlaying }
        .stateIn(scope, SharingStarted.Eagerly, phone.nowPlaying.value)
    override val error: StateFlow<PlaybackError?> = active.flatMapLatest { it.error }
        .stateIn(scope, SharingStarted.Eagerly, phone.error.value)
    override val sleepTimer: StateFlow<SleepTimerStatus> = active.flatMapLatest { it.sleepTimer }
        .stateIn(scope, SharingStarted.Eagerly, phone.sleepTimer.value)
    override val progress: Flow<PlaybackProgress> = active.flatMapLatest { it.progress }
    override val pointer: Flow<WordPointer> = active.flatMapLatest { it.pointer }

    /**
     * The rest of a hand-over, until the new player has its queue. What the listener asks for meanwhile
     * replaces it.
     */
    private var settling: Job? = null

    init {
        scope.launch {
            speakers.inUse.map { it?.ready == true }.distinctUntilChanged().collect { onSpeaker ->
                val to = if (onSpeaker) speaker else phone
                if (to !== active.value) handOver(from = active.value, to, this)
            }
        }
    }

    private suspend fun handOver(from: QuranPlayer, to: QuranPlayer, scope: CoroutineScope) {
        // A speaker that is gone may have nothing more to say of where it was.
        val at = from.nowPlaying.value?.let { withTimeoutOrNull(PLACE_TIMEOUT_MS) { from.progress.firstOrNull() } }
        val playing = from.nowPlaying.value
        settling?.cancel()
        val sleep = from.sleepTimer.value.asOption()
        active.value = to
        from.stop()
        if (playing == null || playing.isPassage) return
        to.play(playing.surah, playing.ayah, playing.mode, playWhenReady = to === speaker && playing.isActive)
        if (sleep != null) to.setSleepTimer(sleep)
        settling = scope.launch {
            // A player takes a repeat and a place only once it has its queue.
            to.nowPlaying.first { it?.surah == playing.surah }
            if (playing.repeat != RepeatSetting.Off) to.setRepeat(playing.repeat)
            if (at != null && at.surahDurationMs > 0) to.seekTo(at.surahPositionMs)
        }
    }

    override fun play(surah: Int, fromAyah: Int, mode: RecitationMode, playWhenReady: Boolean) =
        chosen().play(surah, fromAyah, mode, playWhenReady)

    override fun playPassage(
        surah: Int,
        fromAyah: Int,
        toAyah: Int,
        mode: RecitationMode,
        remember: Boolean,
        loop: Boolean,
        times: Int,
    ) = chosen().playPassage(surah, fromAyah, toAyah, mode, remember, loop, times)

    override fun holdsPassage(surah: Int, ayahs: IntRange) = active.value.holdsPassage(surah, ayahs)
    override fun requeue(mode: RecitationMode?) = active.value.requeue(mode)
    override fun retry() = active.value.retry()
    override fun repeatAyah(surah: Int, ayah: Int, mode: RecitationMode, times: Int?) =
        chosen().repeatAyah(surah, ayah, mode, times)

    override fun togglePlayPause() = active.value.togglePlayPause()
    override fun nextAyah() = chosen().nextAyah()
    override fun previousAyah() = chosen().previousAyah()
    override fun stop() = chosen().stop()
    override fun restoreLast(playWhenReady: Boolean) = active.value.restoreLast(playWhenReady)
    override fun seekTo(surahPositionMs: Long) = chosen().seekTo(surahPositionMs)
    override fun setRepeat(repeat: RepeatSetting) = chosen().setRepeat(repeat)
    override fun setSpeed(speed: PlaybackSpeed) = active.value.setSpeed(speed)
    override fun setSleepTimer(option: SleepOption?) = active.value.setSleepTimer(option)

    /** The player in use, for something the listener chose: that goes before what was still being handed over. */
    private fun chosen(): QuranPlayer {
        settling?.cancel()
        return active.value
    }

    private companion object {
        const val PLACE_TIMEOUT_MS = 500L
        const val MS_PER_MINUTE = 60_000L

        /** What is left of a timer, as a new one. */
        fun SleepTimerStatus.asOption(): SleepOption? = when (this) {
            SleepTimerStatus.Off -> null
            SleepTimerStatus.EndOfSurah -> SleepOption.EndOfSurah
            is SleepTimerStatus.Counting -> minutesFor(remainingMs)
            is SleepTimerStatus.FadingOut -> minutesFor(remainingMs)
        }

        private fun minutesFor(ms: Long) = SleepOption.Minutes((ms / MS_PER_MINUTE).toInt() + 1)
    }
}
