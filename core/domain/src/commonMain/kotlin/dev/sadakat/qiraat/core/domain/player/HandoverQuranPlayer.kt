package dev.sadakat.qiraat.core.domain.player

import dev.sadakat.qiraat.core.domain.model.RecitationMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The phone's own player ([phone]), until a speaker is ready: then the [speaker]'s, which goes on where the phone
 * was. Leaving the speaker brings the recitation back to the phone, paused: a phone that suddenly recites aloud
 * is a surprise. A passage (Reels, memorising) isn't carried over; it stays with the screen that plays it.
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

    init {
        scope.launch {
            speakers.inUse.map { it?.ready == true }.distinctUntilChanged().collect { onSpeaker ->
                val to = if (onSpeaker) speaker else phone
                if (to !== active.value) handOver(from = active.value, to)
            }
        }
    }

    private fun handOver(from: QuranPlayer, to: QuranPlayer) {
        val playing = from.nowPlaying.value
        val sleep = from.sleepTimer.value.asOption()
        active.value = to
        from.stop()
        if (playing == null || playing.isPassage) return
        to.play(playing.surah, playing.ayah, playing.mode, playWhenReady = to === speaker && playing.isActive)
        if (sleep != null) to.setSleepTimer(sleep)
    }

    override fun play(surah: Int, fromAyah: Int, mode: RecitationMode, playWhenReady: Boolean) =
        active.value.play(surah, fromAyah, mode, playWhenReady)

    override fun playPassage(
        surah: Int,
        fromAyah: Int,
        toAyah: Int,
        mode: RecitationMode,
        remember: Boolean,
        loop: Boolean,
        times: Int,
    ) = active.value.playPassage(surah, fromAyah, toAyah, mode, remember, loop, times)

    override fun requeue(mode: RecitationMode?) = active.value.requeue(mode)
    override fun retry() = active.value.retry()
    override fun repeatAyah(surah: Int, ayah: Int, mode: RecitationMode, times: Int?) =
        active.value.repeatAyah(surah, ayah, mode, times)

    override fun togglePlayPause() = active.value.togglePlayPause()
    override fun nextAyah() = active.value.nextAyah()
    override fun previousAyah() = active.value.previousAyah()
    override fun stop() = active.value.stop()
    override fun restoreLast(playWhenReady: Boolean) = active.value.restoreLast(playWhenReady)
    override fun seekTo(surahPositionMs: Long) = active.value.seekTo(surahPositionMs)
    override fun setRepeat(repeat: RepeatSetting) = active.value.setRepeat(repeat)
    override fun setSpeed(speed: PlaybackSpeed) = active.value.setSpeed(speed)
    override fun setSleepTimer(option: SleepOption?) = active.value.setSleepTimer(option)

    private companion object {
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
