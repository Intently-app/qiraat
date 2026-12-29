package dev.sadakat.qiraat.core.testing

import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.PlaybackError
import dev.sadakat.qiraat.core.domain.player.PlaybackProgress
import dev.sadakat.qiraat.core.domain.player.PlaybackSpeed
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.player.RepeatSetting
import dev.sadakat.qiraat.core.domain.player.SleepOption
import dev.sadakat.qiraat.core.domain.player.SleepTimerStatus
import dev.sadakat.qiraat.core.domain.player.WordPointer
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * [QuranPlayer] that records commands and simulates the resulting state: [play] starts at the
 * requested ayah (with repeat off), [nextAyah]/[previousAyah] move by one, [togglePlayPause] flips
 * `isPlaying`, [setRepeat]/[setSpeed] show up in [nowPlaying], [seekTo] moves [progress], and the
 * sleep timer reports a countdown that tests can drive through [sleepTimer].
 */
@Suppress("TooManyFunctions") // One override per command of the port it fakes.
class FakeQuranPlayer : QuranPlayer {

    data class PlayCall(val surah: Int, val fromAyah: Int, val mode: RecitationMode, val playWhenReady: Boolean = true)

    data class RepeatAyahCall(val surah: Int, val ayah: Int, val mode: RecitationMode, val times: Int?)

    data class PlayPassageCall(
        val surah: Int,
        val fromAyah: Int,
        val toAyah: Int,
        val mode: RecitationMode,
        val remember: Boolean,
        val loop: Boolean = false,
        val times: Int = 1,
    )

    override val nowPlaying = MutableStateFlow<NowPlaying?>(null)
    override val error = MutableStateFlow<PlaybackError?>(null)
    override val sleepTimer = MutableStateFlow<SleepTimerStatus>(SleepTimerStatus.Off)
    override val progress = MutableStateFlow(PlaybackProgress.START)
    override val pointer = MutableStateFlow<WordPointer>(WordPointer.Off)

    val playCalls = mutableListOf<PlayCall>()
    val repeatAyahCalls = mutableListOf<RepeatAyahCall>()
    val playPassageCalls = mutableListOf<PlayPassageCall>()
    var stopCalls = 0
        private set
    val seekCalls = mutableListOf<Long>()
    var restoreCalls = 0
        private set

    /** The mode each [requeue] asked for, or null for the same. */
    val requeueCalls = mutableListOf<RecitationMode?>()
    var retryCalls = 0
        private set

    /** The speed of the next [play]; [setSpeed] changes it like the real player does. */
    var speed = PlaybackSpeed.X1
        private set

    /** The last timer started and not cancelled. */
    var sleepOption: SleepOption? = null
        private set

    override fun play(surah: Int, fromAyah: Int, mode: RecitationMode, playWhenReady: Boolean) {
        playCalls += PlayCall(surah, fromAyah, mode, playWhenReady)
        asked = null
        nowPlaying.value =
            NowPlaying(
                surah,
                fromAyah,
                Track.ARABIC,
                mode,
                isPlaying = playWhenReady,
                isBuffering = false,
                speed = speed,
            )
    }

    /** A passage asked for stays in the making, as on a slow phone: [nowPlaying] never shows it. */
    var isSlow = false
    private var asked: Pair<Int, IntRange>? = null

    override fun holdsPassage(surah: Int, ayahs: IntRange) = asked == surah to ayahs

    /** Plays the passage's first ayah, like [play] there; [finishPassage] plays it to its end. */
    override fun playPassage(
        surah: Int,
        fromAyah: Int,
        toAyah: Int,
        mode: RecitationMode,
        remember: Boolean,
        loop: Boolean,
        times: Int,
    ) {
        playPassageCalls += PlayPassageCall(surah, fromAyah, toAyah, mode, remember, loop, times)
        asked = surah to fromAyah..toAyah
        if (isSlow) return
        nowPlaying.value = NowPlaying(
            surah,
            fromAyah,
            Track.ARABIC,
            mode,
            isPlaying = true,
            isBuffering = false,
            speed = speed,
            repeat = RepeatSetting.ofPassage(fromAyah, toAyah, loop, times),
            isPassage = true,
        )
    }

    /** What the real player does at a passage's (or surah's) end: stops there, paused and ended. */
    fun finishPassage(lastAyah: Int, forSleep: Boolean = false) {
        nowPlaying.value =
            nowPlaying.value?.copy(ayah = lastAyah, isPlaying = false, ended = true, endedForSleep = forSleep)
    }

    /** What the real player does at a surah's end when it plays on: the next one begins, with its basmala. */
    fun playOn() {
        nowPlaying.value = nowPlaying.value?.let { it.copy(surah = it.surah + 1, ayah = 0, playedOn = true) }
    }

    /** Plays that ayah, like [play], with its repeat on. */
    override fun repeatAyah(surah: Int, ayah: Int, mode: RecitationMode, times: Int?) {
        repeatAyahCalls += RepeatAyahCall(surah, ayah, mode, times)
        play(surah, ayah, mode)
        nowPlaying.value = nowPlaying.value?.copy(repeat = RepeatSetting.Range(ayah, ayah, times))
    }

    /** As the real player: [play] at the same ayah, or the same passage from there. */
    override fun requeue(mode: RecitationMode?) {
        requeueCalls += mode
        val current = nowPlaying.value ?: return
        if (!current.isPassage) play(current.surah, current.ayah, mode ?: current.mode, current.isActive)
    }

    override fun retry() {
        retryCalls++
        error.value = null
    }

    override fun togglePlayPause() {
        nowPlaying.value =
            nowPlaying.value?.let { it.copy(isPlaying = !it.isActive, isBuffering = false, ended = false) }
    }

    override fun nextAyah() {
        nowPlaying.value = nowPlaying.value?.let { it.copy(ayah = it.ayah + 1, track = Track.ARABIC) }
    }

    override fun previousAyah() {
        nowPlaying.value =
            nowPlaying.value?.let { it.copy(ayah = (it.ayah - 1).coerceAtLeast(0), track = Track.ARABIC) }
    }

    override fun seekTo(surahPositionMs: Long) {
        seekCalls += surahPositionMs
        progress.value = progress.value.copy(surahPositionMs = surahPositionMs)
    }

    override fun stop() {
        stopCalls++
        asked = null
        nowPlaying.value = null
        setSleepTimer(null)
    }

    override fun restoreLast(playWhenReady: Boolean) {
        restoreCalls++
    }

    override fun setRepeat(repeat: RepeatSetting) {
        nowPlaying.value = nowPlaying.value?.copy(repeat = repeat)
    }

    override fun setSpeed(speed: PlaybackSpeed) {
        this.speed = speed
        nowPlaying.value = nowPlaying.value?.copy(speed = speed)
    }

    override fun setSleepTimer(option: SleepOption?) {
        sleepOption = option
        sleepTimer.value = when (option) {
            null -> SleepTimerStatus.Off
            is SleepOption.Minutes -> SleepTimerStatus.Counting(option.minutes * MS_PER_MINUTE)
            SleepOption.EndOfSurah -> SleepTimerStatus.EndOfSurah
        }
    }

    private companion object {
        const val MS_PER_MINUTE = 60_000L
    }
}
