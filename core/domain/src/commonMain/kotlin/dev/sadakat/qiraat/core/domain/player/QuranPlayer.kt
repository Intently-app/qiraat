package dev.sadakat.qiraat.core.domain.player

import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.model.Voices
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class NowPlaying(
    val surah: Int,
    /** 0 while the basmala before verse 1 plays. */
    val ayah: Int,
    val track: Track,
    val mode: RecitationMode,
    val isPlaying: Boolean,
    /** It is to play, and waits for its audio. Loading while paused isn't this. */
    val isBuffering: Boolean,
    val speed: PlaybackSpeed = PlaybackSpeed.X1,
    val repeat: RepeatSetting = RepeatSetting.Off,
    /** The voices the queued surah was made with; with [mode] they name its [tracks]. */
    val voices: Voices = Voices(),
    /** The queue played to its end and stopped there (the surah, or the passage of [QuranPlayer.playPassage]). */
    val ended: Boolean = false,
    /** It [ended] where the sleep timer was to stop: nothing should play on by itself. */
    val endedForSleep: Boolean = false,
    /** The queue is a passage of [QuranPlayer.playPassage], not a surah. */
    val isPassage: Boolean = false,
    /** The surah began by itself, when the one before it had been recited to its end ([PlayOn]). */
    val playedOn: Boolean = false,
) {
    /** The recordings played for each ayah, in order. */
    val tracks: List<Track> get() = mode.tracks(voices)

    /** It is heard, or will be once its audio has come. */
    val isActive: Boolean get() = isPlaying || isBuffering

    /** Ayahs in the playing surah. */
    val ayahCount: Int get() = QuranMeta.ayahCount(surah)

    /** How far through the surah playback is, 0..1 (by ayah; the basmala is 0). */
    val progress: Float get() = ayah.toFloat() / ayahCount
}

/**
 * Where playback is: [itemPositionMs] into the current item (what the word pointer follows) and
 * [surahPositionMs] of [surahDurationMs] into the whole surah (0 while the lengths are unknown).
 */
data class PlaybackProgress(val itemPositionMs: Long, val surahPositionMs: Long, val surahDurationMs: Long) {
    /** How far through the surah, 0..1 (0 while its length is unknown). */
    val fraction: Float get() = if (surahDurationMs <=
        0
    ) {
        0f
    } else {
        (surahPositionMs.toFloat() / surahDurationMs).coerceIn(0f, 1f)
    }

    /** Time left in the surah. */
    val remainingMs: Long get() = (surahDurationMs - surahPositionMs).coerceAtLeast(0)

    companion object {
        val START = PlaybackProgress(0, 0, 0)
    }
}

/** Why playback stopped. */
enum class PlaybackError {
    /** Streaming failed: no connection, or the server couldn't be reached. Downloading the surah avoids it. */
    NETWORK,

    /** Anything else: a file that couldn't be read or decoded. */
    FAILED,
}

/** Plays a surah ayah by ayah. Implemented in :core:data on the app-wide ExoPlayer. */
@Suppress("TooManyFunctions") // The player's whole surface: queue, transport, seeks, repeat, speed, sleep and errors.
interface QuranPlayer {

    /** Null when nothing is queued. */
    val nowPlaying: StateFlow<NowPlaying?>

    /** Last playback error; cleared when playback resumes. */
    val error: StateFlow<PlaybackError?>

    /**
     * Replaces the queue with [surah] in [mode] and starts at [fromAyah] (0 = basmala), playing unless
     * [playWhenReady] is false (then it waits, paused, at that ayah). Arabic + Bangla uses the
     * [dev.sadakat.qiraat.core.domain.repository.QuranSettings.voices] stored at the time.
     * When the surah ends the next one begins, unless [PlayOn] says to stop there.
     */
    fun play(surah: Int, fromAyah: Int = 1, mode: RecitationMode, playWhenReady: Boolean = true)

    /**
     * Replaces the queue with ayahs [fromAyah]..[toAyah] of [surah] in [mode] and plays them once
     * (with the basmala only when [fromAyah] is 0): at the end the player stops, paused, with
     * [NowPlaying.ended] set. Repeat, next and previous work within the passage. Unless [remember], the passage
     * is not saved as the last
     * position, so what continues ([restoreLast], Home's continue card) stays the user's own surah.
     * With [loop] the passage plays again and again instead (a [RepeatSetting.Range] over it, set
     * with the queue so nothing can come between them), or [times] times in all.
     */
    @Suppress("LongParameterList") // Where the passage is, how it plays, and the two choices that make it Reels'.
    fun playPassage(
        surah: Int,
        fromAyah: Int,
        toAyah: Int,
        mode: RecitationMode,
        remember: Boolean = false,
        loop: Boolean = false,
        times: Int = 1,
    )

    /**
     * Whether [ayahs] of [surah], as given to [playPassage], are what was asked for last: in the player, or still
     * being prepared for it. A screen ends by this what it started, and leaves alone what was started since
     * ([giveBackAfter]).
     */
    fun holdsPassage(surah: Int, ayahs: IntRange): Boolean

    /**
     * Makes the queue again with the voices chosen now, and in [mode] unless that is null, from the start of
     * the ayah it is at, playing (or about to) or paused as it was. A passage stays that passage, with its
     * end and its repeats.
     */
    fun requeue(mode: RecitationMode? = null)

    /** After an [error], prepares the queue again and plays from where it stopped; a no-op otherwise. */
    fun retry()

    /**
     * Plays [ayah] of [surah] in [mode] on repeat, [times] times in all (null = until changed).
     * Atomic: the queue and the repeat are set together, so the repeat can't be lost to the reset
     * that [play] does for a new surah.
     */
    fun repeatAyah(surah: Int, ayah: Int, mode: RecitationMode, times: Int? = null)

    fun togglePlayPause()

    /** Jumps to the first item of the next ayah (stops at the end of the surah). */
    fun nextAyah()

    /** Restarts the current ayah if it has played for more than 3 s, else jumps to the previous ayah. */
    fun previousAyah()

    fun stop()

    /**
     * Queues the last saved position, paused unless [playWhenReady].
     * No-op if nothing is saved or something is already queued.
     */
    fun restoreLast(playWhenReady: Boolean = false)

    /**
     * Where playback is, sampled often while playing (for the word pointer and the surah time bar)
     * and once whenever it pauses or moves. A separate flow from [nowPlaying] for the same reason as
     * [sleepTimer]; collect it only while it's shown.
     */
    val progress: Flow<PlaybackProgress>

    /** The word being recited in the playing ayah; changes once per word. */
    val pointer: Flow<WordPointer>

    /** Moves to [surahPositionMs] into the queued surah, as if it were one recording. */
    fun seekTo(surahPositionMs: Long)

    /**
     * The sleep timer. A separate flow from [nowPlaying] because it ticks every second while counting,
     * and most of the UI doesn't care.
     */
    val sleepTimer: StateFlow<SleepTimerStatus>

    /** Repeats an ayah or a range of the queued surah; lasts until changed or a new surah is played. */
    fun setRepeat(repeat: RepeatSetting)

    /** Changes the recitation speed; the choice is remembered for later sessions. */
    fun setSpeed(speed: PlaybackSpeed)

    /**
     * Stops playback after [option], fading the volume out over the last seconds; replaces a running
     * timer. Null cancels the running timer.
     */
    fun setSleepTimer(option: SleepOption?)
}

/** [QuranPlayer.requeue], when [voices] change what is heard. */
fun QuranPlayer.requeueWith(voices: Voices) {
    val current = nowPlaying.value ?: return
    if (current.mode.tracks(voices) != current.tracks) requeue()
}

/**
 * Goes on in [mode]: a surah from the start of its ayah, playing if [playWhenReady]; a passage as
 * [QuranPlayer.requeue] does it.
 */
fun QuranPlayer.switchTo(mode: RecitationMode, playWhenReady: Boolean) {
    val current = nowPlaying.value ?: return
    if (current.isPassage) requeue(mode) else play(current.surah, current.ayah, mode, playWhenReady)
}

/**
 * Ends the passage [ayahs] of [surah] and gives the player back the listener's own surah, paused where it was. If
 * something else was asked for since, by voice or in the car, that goes on instead.
 */
fun QuranPlayer.giveBackAfter(surah: Int, ayahs: IntRange) {
    if (!holdsPassage(surah, ayahs)) return
    stop()
    restoreLast(playWhenReady = false)
}
