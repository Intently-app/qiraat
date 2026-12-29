package dev.sadakat.qiraat.core.data.player

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import dev.sadakat.qiraat.core.data.audio.QuranMediaItems
import dev.sadakat.qiraat.core.domain.audio.QueueItemId
import dev.sadakat.qiraat.core.domain.audio.QueuePlan
import dev.sadakat.qiraat.core.domain.audio.SurahTimeline
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.model.Voices
import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.PlayOn
import dev.sadakat.qiraat.core.domain.player.PlaybackError
import dev.sadakat.qiraat.core.domain.player.PlaybackProgress
import dev.sadakat.qiraat.core.domain.player.PlaybackSpeed
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.player.RepeatPolicy
import dev.sadakat.qiraat.core.domain.player.RepeatProgress
import dev.sadakat.qiraat.core.domain.player.RepeatSetting
import dev.sadakat.qiraat.core.domain.player.RepeatStep
import dev.sadakat.qiraat.core.domain.player.SleepOption
import dev.sadakat.qiraat.core.domain.player.SleepTimer
import dev.sadakat.qiraat.core.domain.player.SleepTimerStatus
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.domain.repository.AudioTimings
import dev.sadakat.qiraat.core.domain.repository.LastPosition
import dev.sadakat.qiraat.core.domain.repository.ListeningHistory
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.QuranText
import dev.sadakat.qiraat.core.domain.repository.voices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max

/**
 * [QuranPlayer] on the app-wide [ExoPlayer]
 * (built with [dev.sadakat.qiraat.core.data.audio.QuranCache.playbackDataSourceFactory]).
 * [scope] runs on the main thread. When playback starts it starts the app's MediaSessionService
 * (resolved through its `androidx.media3.session.MediaSessionService` intent filter), so playback
 * survives the app going to the background.
 *
 * Repeats and the end-of-surah sleep stop act at ayah boundaries: when the current item is the last
 * of an ayah where [RepeatPolicy] intervenes, the player pauses exactly at its end
 * (`pauseAtEndOfMediaItems`) and the policy's step is applied there — no blip of the next ayah.
 * The sleep timer ticks on [clock] (a monotonic clock) and fades the volume out before it stops.
 *
 * The file lengths from [timings] lay the queue end to end ([SurahTimeline]): [progress] and
 * [seekTo] work on the whole surah, and so does the media session ([sessionPlayer]), whose
 * notification then shows and seeks the surah instead of one ayah's file. What is heard is written
 * to [history] by a [ListeningRecorder].
 *
 * A surah recited to its end is followed by the next one ([PlayOn]). Its queue is made while the last
 * ayah plays and takes over in the same step the old one ends in, so the player never stops in between
 * and the media session service stays in the foreground.
 */
// pauseAtEndOfMediaItems and ForwardingPlayer are marked unstable, but have been stable in practice since Media3 1.0.
// flatMapLatest: a position change restarts the ticker; mapLatest: a new surah drops a stale lookup.
@OptIn(UnstableApi::class, ExperimentalCoroutinesApi::class)
// Its collaborators, all injected: splitting them up would only hide that.
@Suppress("LongParameterList", "TooManyFunctions")
class ExoQuranPlayer(
    private val context: Context,
    private val exoPlayer: ExoPlayer,
    private val quranText: QuranText,
    private val settings: QuranSettings,
    private val timings: AudioTimings,
    history: ListeningHistory,
    private val scope: CoroutineScope,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    wallClock: () -> Long = System::currentTimeMillis,
) : QuranPlayer {

    private val _nowPlaying = MutableStateFlow<NowPlaying?>(null)
    override val nowPlaying: StateFlow<NowPlaying?> = _nowPlaying.asStateFlow()

    private val _error = MutableStateFlow<PlaybackError?>(null)
    override val error: StateFlow<PlaybackError?> = _error.asStateFlow()

    private val _sleepTimer = MutableStateFlow<SleepTimerStatus>(SleepTimerStatus.Off)
    override val sleepTimer: StateFlow<SleepTimerStatus> = _sleepTimer.asStateFlow()

    private var speed: PlaybackSpeed = PlaybackSpeed.X1
    private var repeat: RepeatSetting = RepeatSetting.Off
    private var repeatProgress = RepeatProgress()

    /**
     * True from a boundary pause until playback runs again: the pause is ours, not the listener's,
     * so [NowPlaying.isPlaying] stays true instead of blinking to "paused" for a moment.
     */
    private var crossingBoundary = false

    private var sleep: SleepTimer? = null
    private var sleepTicker: Job? = null

    /** Mode of the queued surah; the mode in [NowPlaying] comes from here, not from the items. */
    private var mode: RecitationMode = RecitationMode.ARABIC_BANGLA

    /** Voices of the queued surah, as [mode] above: stored at queue time, not read from the items. */
    private var voices: Voices = Voices()

    /** Last position already persisted for the current queue, to save once per ayah, not per item. */
    private var savedPosition: AyahRef? = null

    /** Whether the queue's position is saved as it moves: false for a passage played on the side. */
    private var rememberPosition = true

    /** The queue ended as the end-of-surah sleep timer did. */
    private var endedForSleep = false

    /** Whether the queue is a passage rather than a surah. */
    private var passage: IntRange? = null

    /** Whether the queued surah began by itself, after the one before it. */
    private var playedOn = false

    /** Whether the listener wants the next surah to follow. */
    private var playOn = true

    /** The surah after the queued one, made ready while its last ayah plays. */
    private var following: Deferred<Queue>? = null

    private var session: Player? = null

    /** The queued surah laid end to end; null while nothing is queued or the file lengths are unknown. */
    private var timeline: SurahTimeline? = null

    /** Bumped whenever the position moves other than by playing on: restarts the [progress] ticker. */
    private val positionMoves = MutableStateFlow(0)

    override val progress: Flow<PlaybackProgress> = positionMoves
        .flatMapLatest {
            flow {
                emit(currentProgress())
                while (exoPlayer.isPlaying) {
                    delay(PROGRESS_TICK_MS)
                    emit(currentProgress())
                }
            }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Main)

    /** The playing surah's word timings, loaded once per surah and reciter (the queue's Arabic track). */
    private val surahWords = _nowPlaying
        .map { playing -> playing?.let { it.surah to it.tracks.first() } }
        .distinctUntilChanged()
        .mapLatest { key -> key?.let { (surah, reciter) -> timings.wordTimings(surah, reciter) }.orEmpty() }
        .catch { emit(emptyMap()) }

    override val pointer: Flow<WordPointer> =
        combine(_nowPlaying, progress, surahWords, WordPointer::of).distinctUntilChanged()

    /** The player to hand to the MediaSession: next/previous from the notification move by ayah, not by item. */
    val sessionPlayer: Player
        get() = session ?: AyahAwarePlayer().also { session = it }

    private val listener = object : Player.Listener {

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            updateBoundaryStop()
            prepareFollowing()
            publish()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            positionMoves.value++
            if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
                onAyahPlayedThrough(
                    QueueItemId.parse(oldPosition.mediaItem?.mediaId),
                    QueueItemId.parse(newPosition.mediaItem?.mediaId),
                )
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                crossingBoundary = false
                _error.value = null
            }
            positionMoves.value++
            publish()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady &&
                reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM
            ) {
                onBoundary()
            } else {
                // Paused while the next surah was still loading: then nothing is being crossed any more.
                if (!playWhenReady) crossingBoundary = false
                publish()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            // With a boundary pause pending, the end-of-item event follows and onBoundary() decides
            // (a looping range must not outlive the end-of-surah stop); otherwise the surah just ended.
            val boundaryPending = exoPlayer.pauseAtEndOfMediaItems
            val goesOn = playbackState == Player.STATE_ENDED && !boundaryPending && exoPlayer.playWhenReady &&
                surahAfter() != null
            // Asked before the timer is finished here or in onBoundary(), which forgets it.
            endedForSleep = playbackState == Player.STATE_ENDED &&
                (endedForSleep || sleep?.option == SleepOption.EndOfSurah)
            if (playbackState == Player.STATE_ENDED && sleep?.option == SleepOption.EndOfSurah && !boundaryPending) {
                finishSleepTimer()
            }
            if (goesOn) goOn()
            publish()
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            // Another controller (the system's media controls) may change the speed too.
            speed = PlaybackSpeed.entries.minBy { abs(it.factor - playbackParameters.speed) }
            publish()
        }

        override fun onPlayerError(error: PlaybackException) {
            _error.value = errorOf(error.errorCode)
            // Stopped on the way across (the next surah can't be loaded, say): nothing plays now.
            crossingBoundary = false
            publish()
        }
    }

    /** The queue that is being made: what is asked for next drops it, and so does [stop]. */
    private var loading: Job? = null

    /** Whether [loading] is the listener's own place, to wait there paused: a wish to play still goes before it. */
    private var restoresPaused = false

    /** The passage asked for last, with its surah; null once it was something else. */
    private var asked: Pair<Int, IntRange>? = null

    init {
        exoPlayer.addListener(listener)
        exoPlayer.addListener(ListeningRecorder(exoPlayer, history, scope, clock, wallClock))
        scope.launch { settings.playOn.collect { playOn = it } }
    }

    /** Replaces the queue with [surah] in [mode] and starts at [fromAyah] (0 = basmala). */
    override fun play(surah: Int, fromAyah: Int, mode: RecitationMode, playWhenReady: Boolean) =
        queue(surah, fromAyah, mode, playWhenReady = playWhenReady)

    /** Queues ayahs [fromAyah]..[toAyah] of [surah] alone and plays them once (see [QuranPlayer.playPassage]). */
    override fun playPassage(
        surah: Int,
        fromAyah: Int,
        toAyah: Int,
        mode: RecitationMode,
        remember: Boolean,
        loop: Boolean,
        times: Int,
    ) = queue(
        surah,
        fromAyah,
        mode,
        repeat = RepeatSetting.ofPassage(fromAyah, toAyah, loop, times),
        passageEnd = toAyah,
        remember = remember,
    )

    override fun holdsPassage(surah: Int, ayahs: IntRange): Boolean = asked == surah to ayahs

    override fun requeue(mode: RecitationMode?) {
        val current = _nowPlaying.value ?: return
        val passage = passage
        if (passage == null) {
            play(current.surah, current.ayah, mode ?: current.mode, current.isActive)
        } else {
            queue(
                current.surah,
                passage.first,
                mode ?: current.mode,
                repeat,
                playWhenReady = current.isActive,
                passageEnd = passage.last,
                remember = rememberPosition,
                goOnAt = current.ayah to repeatProgress,
            )
        }
    }

    /** After an error, prepares the queue again and plays from where it stopped; a no-op otherwise. */
    override fun retry() {
        if (_error.value == null || exoPlayer.mediaItemCount == 0) return
        // The queue, the item and the position survive the error; prepare() re-arms the player at
        // them, and the error clears when playback resumes, as ever.
        exoPlayer.prepare()
        exoPlayer.play()
    }

    /**
     * Plays [ayah] of [surah] on repeat, [times] times in all: the queue and the repeat are set
     * together, so the reset a new surah means for a repeat can't lose this one.
     */
    override fun repeatAyah(surah: Int, ayah: Int, mode: RecitationMode, times: Int?) {
        if (holds(surah, ayah, mode)) {
            seekToAyah(ayah)
            setRepeat(RepeatSetting.Range(ayah, ayah, times))
        } else {
            queue(surah, ayah, mode, repeat = RepeatSetting.Range(ayah, ayah, times))
        }
    }

    /**
     * Replaces the queue with [surah] in [mode], starting at [fromAyah]'s first item,
     * and applies [repeat] with it. The repeat is set in the same coroutine as the media
     * items, so nothing can land between the queue and its repeat; with [RepeatSetting.Off] it
     * follows [play]'s rules instead: a repeat belongs to its surah, so moving within it follows
     * the manual-move rules and a new surah drops it. A passage made again goes on at an ayah inside it
     * ([goOnAt]), as far through its repeats as it was.
     */
    private fun queue(
        surah: Int,
        fromAyah: Int,
        mode: RecitationMode,
        repeat: RepeatSetting = RepeatSetting.Off,
        playWhenReady: Boolean = true,
        passageEnd: Int? = null,
        remember: Boolean = true,
        goOnAt: Pair<Int, RepeatProgress> = fromAyah to RepeatProgress(),
    ) {
        _error.value = null
        restoresPaused = false
        asked = passageEnd?.let { surah to fromAyah..it }
        // The repeat that belongs to the new queue. A repeat belongs to its surah: moving within
        // it follows the manual-move rules, a new surah drops it — unless one comes with the queue.
        val target = when {
            // A passage's repeat is its own (a loop over it, or none): nothing carries over.
            repeat != RepeatSetting.Off || passageEnd != null -> repeat to goOnAt.second

            else -> repeatInto(surah, fromAyah)
        }
        loading?.cancel()
        loading = scope.launch {
            // A passage is the surah's items for its ayahs, no basmala: the queue ends where it does.
            val queue = queueOf(surah, goOnAt.first, mode, passageEnd?.let { fromAyah..it })
            // What was asked for replaces a surah that was about to follow by itself.
            crossingBoundary = false
            adopt(queue, target, remember)
            exoPlayer.setMediaItems(queue.items, queue.startIndex, 0L)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = playWhenReady
            if (playWhenReady) startPlaybackService()
        }
    }

    /** The repeat as it is after moving to [ayah] of [surah]: kept by the manual-move rules, dropped by a new surah. */
    private fun repeatInto(surah: Int, ayah: Int): Pair<RepeatSetting, RepeatProgress> =
        if (_nowPlaying.value?.surah == surah) {
            RepeatPolicy.onManualMove(repeat, repeatProgress, ayah)
        } else {
            RepeatSetting.Off to RepeatProgress()
        }

    /** A surah's items and what the player has to know about them. */
    private class Queue(
        val surah: Int,
        val fromAyah: Int,
        val items: List<MediaItem>,
        val startIndex: Int,
        val mode: RecitationMode,
        val voices: Voices,
        val timeline: SurahTimeline?,
        val speed: PlaybackSpeed,
        val passage: IntRange?,
    )

    private suspend fun queueOf(surah: Int, fromAyah: Int, mode: RecitationMode, passage: IntRange? = null): Queue {
        val voices = settings.voices.first()
        val items = QuranMediaItems.build(quranText.surah(surah), mode, voices)
            .filter { item -> passage == null || QueueItemId.parse(item.mediaId)?.ayah in passage }
        return Queue(
            surah = surah,
            fromAyah = fromAyah,
            items = items,
            startIndex = QueuePlan.indexOfAyah(ids(items), fromAyah),
            mode = mode,
            voices = voices,
            timeline = timelineOf(surah, mode, voices, passage),
            speed = settings.playbackSpeed.first(),
            passage = passage,
        )
    }

    /** Makes [queue]'s state the player's; its items follow in the same step. */
    private fun adopt(queue: Queue, target: Pair<RepeatSetting, RepeatProgress>, remember: Boolean) {
        mode = queue.mode
        voices = queue.voices
        savedPosition = null
        rememberPosition = remember
        passage = queue.passage
        playedOn = false
        repeat = target.first
        repeatProgress = target.second
        applySpeed(queue.speed)
        timeline = queue.timeline
    }

    /** The queue made for a media controller, until it hands its items to [sessionPlayer]. */
    private var requested: Queue? = null

    /**
     * [surah] in [mode] from [fromAyah] (0 = basmala), for a media controller such as a car: it gives
     * the items to [sessionPlayer] itself, which then plays them as [play] would. Call on the main thread.
     */
    suspend fun queueFor(surah: Int, fromAyah: Int, mode: RecitationMode): SessionQueue =
        queueOf(surah, fromAyah, mode).also { requested = it }.let { SessionQueue(it.items, it.startIndex) }

    /** What a media controller is given to play: a surah's items, and the one to begin at. */
    class SessionQueue(val items: List<MediaItem>, val startIndex: Int)

    override fun togglePlayPause() {
        val idleWithQueue = exoPlayer.playbackState == Player.STATE_IDLE && exoPlayer.mediaItemCount > 0
        val endedWithQueue = exoPlayer.playbackState == Player.STATE_ENDED && exoPlayer.mediaItemCount > 0
        if (idleWithQueue) {
            // After an error the player sits idle with the queue intact; prepare() re-arms it. This is
            // a retry, so the old error goes: a repeat failure must be reported as a new one.
            _error.value = null
            exoPlayer.prepare()
        } else if (endedWithQueue) {
            // play() alone never leaves STATE_ENDED, so a finished surah would not replay;
            // start the current (last played) ayah from its beginning instead.
            exoPlayer.seekTo(exoPlayer.currentMediaItemIndex, 0)
        }
        // An idle or ended player has nothing to pause: the useful action there is to play.
        if (!idleWithQueue && !endedWithQueue && exoPlayer.playWhenReady) {
            exoPlayer.pause()
        } else {
            exoPlayer.play()
            // A queue restored or re-queued paused has no session service yet: playing needs one to
            // keep going in the background and to show the media notification.
            startPlaybackService()
        }
    }

    /** Jumps to the first item of the next ayah (stops at the end of the surah). */
    override fun nextAyah() = seekByAyah { ids, index -> QueuePlan.nextAyahIndex(ids, index) }

    /** Restarts the current ayah if it has played for more than 3 s, else jumps to the previous ayah. */
    override fun previousAyah() =
        seekByAyah { ids, index -> QueuePlan.previousAyahIndex(ids, index, exoPlayer.currentPosition) }

    override fun stop() {
        loading?.cancel()
        asked = null
        finishSleepTimer()
        repeat = RepeatSetting.Off
        repeatProgress = RepeatProgress()
        crossingBoundary = false
        exoPlayer.pauseAtEndOfMediaItems = false
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        timeline = null
        _nowPlaying.value = null
    }

    /** Moves to [surahPositionMs] into the queued surah; the repeat follows as for any manual move. */
    override fun seekTo(surahPositionMs: Long) {
        val line = timeline?.takeIf { it.itemCount == exoPlayer.mediaItemCount } ?: return
        val point = line.locate(surahPositionMs)
        queueIds().getOrNull(point.index)?.let { moveRepeat(it.ayah) }
        exoPlayer.seekTo(point.index, point.positionInItemMs)
        updateBoundaryStop()
        publish()
    }

    /**
     * Queues the last saved position, paused unless [playWhenReady]. No-op if nothing is saved or
     * something is queued or about to be.
     */
    override fun restoreLast(playWhenReady: Boolean) {
        if (exoPlayer.mediaItemCount > 0) return
        if (loading?.isActive == true && !(playWhenReady && restoresPaused)) return
        loading?.cancel()
        restoresPaused = !playWhenReady
        loading = scope.launch {
            val last = settings.lastPosition.first() ?: return@launch
            // play() may have raced in while we were reading the settings.
            if (exoPlayer.mediaItemCount > 0) return@launch
            mode = last.mode
            voices = settings.voices.first()
            savedPosition = AyahRef(last.ref.surah, max(last.ref.ayah, 1))
            rememberPosition = true
            passage = null
            playedOn = false
            applySpeed(settings.playbackSpeed.first())
            val items = QuranMediaItems.build(quranText.surah(last.ref.surah), last.mode, voices)
            timeline = timelineOf(last.ref.surah, last.mode, voices)
            exoPlayer.setMediaItems(items, QueuePlan.indexOfAyah(ids(items), last.ref.ayah), 0)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = playWhenReady
            if (playWhenReady) {
                // Resuming playback must survive the app going to the background just like play().
                startPlaybackService()
            }
        }
    }

    override fun setRepeat(repeat: RepeatSetting) {
        this.repeat = repeat
        repeatProgress = RepeatProgress()
        val current = currentId()
        RepeatPolicy.entryAyah(repeat, current?.ayah ?: 0)?.let { seekToAyah(it) }
        updateBoundaryStop()
        publish()
    }

    override fun setSpeed(speed: PlaybackSpeed) {
        applySpeed(speed)
        scope.launch { settings.setPlaybackSpeed(speed) }
    }

    override fun setSleepTimer(option: SleepOption?) {
        if (option == null) {
            finishSleepTimer()
            return
        }
        sleepTicker?.cancel()
        sleep = SleepTimer(option, startedAtMs = clock())
        sleepTicker = scope.launch {
            while (true) {
                val status = tickSleepTimer() ?: break
                delay(if (status is SleepTimerStatus.FadingOut) FADE_TICK_MS else TICK_MS)
            }
        }
    }

    /**
     * One sleep timer tick: publishes the countdown, sets the fade volume, and pauses when the timer is
     * due. Returns the new status, or null once the timer is over.
     */
    private fun tickSleepTimer(): SleepTimerStatus? {
        val timer = sleep ?: return null
        val now = clock()
        if (timer.isDue(now)) {
            exoPlayer.pause()
            finishSleepTimer()
            return null
        }
        val remainingSurah = remainingSurahMs()
        exoPlayer.volume = timer.volume(now, remainingSurah, speed.factor)
        return timer.status(now, remainingSurah, speed.factor).also { _sleepTimer.value = it }
    }

    private fun finishSleepTimer() {
        sleepTicker?.cancel()
        sleepTicker = null
        sleep = null
        exoPlayer.volume = 1f
        _sleepTimer.value = SleepTimerStatus.Off
    }

    /** Playing time left in the surah, known once its last item plays (earlier items' lengths aren't loaded). */
    private fun remainingSurahMs(): Long? {
        val onLastItem = exoPlayer.mediaItemCount > 0 && exoPlayer.currentMediaItemIndex == exoPlayer.mediaItemCount - 1
        if (!onLastItem || exoPlayer.duration == C.TIME_UNSET) return null
        return (exoPlayer.duration - exoPlayer.currentPosition).coerceAtLeast(0)
    }

    /**
     * The current item ended and the player paused there because a repeat or the sleep timer takes
     * over at this ayah's end (see [updateBoundaryStop]).
     */
    private fun onBoundary() {
        val id = currentId() ?: return
        if (isEndOfSurahStop(id)) {
            finishSleepTimer()
            publish()
            return
        }
        val decision = RepeatPolicy.afterAyah(repeat, repeatProgress, id.ayah)
        repeatProgress = decision.progress
        when (val step = decision.step) {
            RepeatStep.Advance -> resumeAcrossBoundary()

            is RepeatStep.JumpTo -> {
                seekToAyah(step.ayah)
                resumeAcrossBoundary()
            }

            RepeatStep.Finish -> repeat = RepeatSetting.Off
        }
        updateBoundaryStop()
        publish()
    }

    /**
     * Playback ran on from [from] into [to] without a boundary pause. When that leaves an ayah, the
     * repeat policy had nothing to do there (else it would have paused), but the count still moves
     * on: an ayah repeat's next ayah starts counting afresh.
     */
    private fun onAyahPlayedThrough(from: QueueItemId?, to: QueueItemId?) {
        if (from == null || to == null || from.ayah == to.ayah) return
        val decision = RepeatPolicy.afterAyah(repeat, repeatProgress, from.ayah)
        if (decision.step == RepeatStep.Advance) repeatProgress = decision.progress
        updateBoundaryStop()
    }

    /** The surah to begin when the queued one ends; null to stop there. */
    private fun surahAfter(): Int? =
        currentId()?.let { PlayOn.surahAfter(it.surah, playOn, isPassage = passage != null, repeat, sleep?.option) }

    /** On the surah's last ayah, makes the next surah's queue, whatever may still be chosen before the end. */
    private fun prepareFollowing() {
        following?.cancel()
        following = currentId()
            ?.takeIf { passage == null && it.ayah == QuranMeta.ayahCount(it.surah) && it.surah < QuranMeta.SURAH_COUNT }
            ?.let { scope.async { queueOf(it.surah + 1, fromAyah = 0, mode) } }
    }

    /**
     * The surah ended and the next one begins. With its queue ready, as it is but for a surah left within
     * moments of reaching its last ayah, all of this happens before the caller goes on.
     */
    private fun goOn() {
        val next = following ?: return
        val ended = currentId()
        crossingBoundary = true
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val queue = next.await()
            // Something else may have been asked for while waiting: another surah, a pause, or this one again.
            if (!crossingBoundary || currentId() != ended) return@launch
            val chosenSpeed = speed
            adopt(queue, RepeatSetting.Off to RepeatProgress(), remember = true)
            applySpeed(chosenSpeed) // it may have changed since the queue was made
            playedOn = true
            exoPlayer.setMediaItems(queue.items, queue.startIndex, 0L)
            exoPlayer.prepare()
        }
    }

    private fun resumeAcrossBoundary() {
        crossingBoundary = true
        exoPlayer.play()
    }

    /**
     * Pauses at the end of the current item only when it's the last item of an ayah where a repeat
     * intervenes, or where the end-of-surah sleep stop falls (a repeat would otherwise carry on).
     */
    private fun updateBoundaryStop() {
        val ids = queueIds()
        val index = exoPlayer.currentMediaItemIndex
        val id = ids.getOrNull(index)
        val lastOfAyah = id != null && ids.getOrNull(index + 1)?.ayah != id.ayah
        exoPlayer.pauseAtEndOfMediaItems =
            id != null && lastOfAyah &&
            (RepeatPolicy.intervenesAfter(repeat, repeatProgress, id.ayah) || isEndOfSurahStop(id))
    }

    /** Whether [id] ends the surah while the sleep timer is set to stop there. */
    private fun isEndOfSurahStop(id: QueueItemId) =
        sleep?.option == SleepOption.EndOfSurah && id.ayah == QuranMeta.ayahCount(id.surah)

    private fun moveRepeat(targetAyah: Int) {
        val (setting, progress) = RepeatPolicy.onManualMove(repeat, repeatProgress, targetAyah)
        repeat = setting
        repeatProgress = progress
    }

    /**
     * Whether the queue holds [ayah] of [surah] in [mode] (and read by [voices], when given), so moving
     * there is a seek; a passage holds only some of its surah's ayahs.
     */
    private fun holds(surah: Int, ayah: Int, mode: RecitationMode, voices: Voices? = null): Boolean {
        val queued = _nowPlaying.value ?: return false
        val sameQueue =
            queued.surah == surah && queued.mode == mode && (voices == null || queued.tracks == mode.tracks(voices))
        return sameQueue && queueIds().any { it.ayah == ayah }
    }

    private fun seekToAyah(ayah: Int) {
        exoPlayer.seekTo(QueuePlan.indexOfAyah(queueIds(), ayah), 0)
    }

    private fun currentId(): QueueItemId? = exoPlayer.currentMediaItem?.mediaId?.let(QueueItemId::parse)

    /**
     * [surah]'s queue in [mode] read by [voices] (only [ayahs], for a passage) laid end to end, or
     * null if any of its files' lengths is unknown.
     */
    private suspend fun timelineOf(
        surah: Int,
        mode: RecitationMode,
        voices: Voices,
        ayahs: IntRange? = null,
    ): SurahTimeline? {
        val plan = if (ayahs == null) {
            QueuePlan.plan(surah, mode, voices)
        } else {
            QueuePlan.passage(surah, ayahs.first, ayahs.last, mode, voices)
        }
        val durations = plan.map { entry ->
            timings.durationMs(entry.file.id) ?: return null
        }
        return SurahTimeline(durations)
    }

    /** The timeline of the queue as it is now; null if it doesn't match the queue. */
    private fun currentTimeline(): SurahTimeline? = timeline?.takeIf { it.itemCount == exoPlayer.mediaItemCount }

    /** [positionInItemMs] into the current item as a position in the surah; unchanged without a timeline. */
    private fun surahPosition(positionInItemMs: Long): Long =
        currentTimeline()?.positionOf(exoPlayer.currentMediaItemIndex, positionInItemMs) ?: positionInItemMs

    private fun currentProgress(): PlaybackProgress {
        val line = currentTimeline()
        val inItem = exoPlayer.currentPosition
        return PlaybackProgress(
            itemPositionMs = inItem,
            surahPositionMs = line?.positionOf(exoPlayer.currentMediaItemIndex, inItem) ?: 0,
            surahDurationMs = line?.durationMs ?: 0,
        )
    }

    /** Sets the playback speed; ExoPlayer keeps the pitch natural. */
    private fun applySpeed(speed: PlaybackSpeed) {
        this.speed = speed
        exoPlayer.setPlaybackSpeed(speed.factor)
        publish()
    }

    /** Updates [nowPlaying] (and the saved position) from the player's current item and state. */
    private fun publish() {
        val id = exoPlayer.currentMediaItem?.mediaId?.let(QueueItemId::parse)
        if (id == null) {
            _nowPlaying.value = null
            return
        }
        _nowPlaying.value = NowPlaying(
            surah = id.surah,
            ayah = id.ayah,
            track = id.track,
            mode = mode,
            isPlaying = exoPlayer.isPlaying || crossingBoundary,
            isBuffering = exoPlayer.playWhenReady && exoPlayer.playbackState == Player.STATE_BUFFERING,
            speed = speed,
            repeat = repeat,
            voices = voices,
            ended = exoPlayer.playbackState == Player.STATE_ENDED && !crossingBoundary,
            endedForSleep = endedForSleep,
            isPassage = passage != null,
            playedOn = playedOn,
        )
        savePosition(id)
    }

    /**
     * Persists the position whenever the ayah changes — moving to an item of the same ayah does not —
     * unless the queue is a passage played on the side.
     */
    private fun savePosition(id: QueueItemId) {
        if (!rememberPosition) return
        val ref = AyahRef(id.surah, max(id.ayah, 1))
        if (ref == savedPosition) return
        savedPosition = ref
        val position = LastPosition(ref, mode)
        scope.launch { settings.saveLastPosition(position) }
    }

    private fun seekByAyah(targetIndex: (List<QueueItemId>, Int) -> Int?) {
        val ids = queueIds()
        if (ids.isEmpty()) return
        val target = targetIndex(ids, exoPlayer.currentMediaItemIndex) ?: return
        moveRepeat(ids[target].ayah)
        exoPlayer.seekTo(target, 0)
        updateBoundaryStop()
        publish()
    }

    private fun queueIds(): List<QueueItemId> = ids((0 until exoPlayer.mediaItemCount).map(exoPlayer::getMediaItemAt))

    private fun ids(items: List<MediaItem>): List<QueueItemId> = items.mapNotNull { QueueItemId.parse(it.mediaId) }

    /**
     * Starts the app's MediaSessionService so playback and its notification outlive the activity.
     * Resolved by intent filter because the service lives in the app module, not here.
     */
    private fun startPlaybackService() {
        try {
            val intent = Intent(ACTION_MEDIA_SESSION_SERVICE).setPackage(context.packageName)
            if (context.packageManager.queryIntentServices(intent, 0).isEmpty()) return
            context.startService(intent)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Could not start the media session service", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Could not start the media session service", e)
        }
    }

    /**
     * Forwards the session's next/previous buttons to the ayah-wise seeks, and hides repeat and
     * shuffle from system media controls: Media3's repeat would loop a single *track* (just the
     * Arabic of an ayah, or just its translation) and shuffle has no meaning for a surah. Repeat is
     * Qira'at's own, in the app.
     *
     * Positions and the duration are the whole surah's (once its file lengths are known), so the
     * notification's seek bar runs through the surah instead of restarting with every file, and
     * dragging it moves across ayahs.
     */
    @Suppress("TooManyFunctions") // One-line overrides of the Player it forwards to.
    private inner class AyahAwarePlayer : ForwardingPlayer(exoPlayer) {
        override fun seekToNext() = this@ExoQuranPlayer.nextAyah()

        override fun seekToNextMediaItem() = this@ExoQuranPlayer.nextAyah()

        override fun seekToPrevious() = this@ExoQuranPlayer.previousAyah()

        override fun seekToPreviousMediaItem() = this@ExoQuranPlayer.previousAyah()

        override fun getDuration(): Long = currentTimeline()?.durationMs ?: super.getDuration()

        override fun getContentDuration(): Long = currentTimeline()?.durationMs ?: super.getContentDuration()

        override fun getCurrentPosition(): Long = surahPosition(super.getCurrentPosition())

        override fun getContentPosition(): Long = surahPosition(super.getContentPosition())

        override fun getBufferedPosition(): Long = surahPosition(super.getBufferedPosition())

        override fun getContentBufferedPosition(): Long = surahPosition(super.getContentBufferedPosition())

        override fun seekTo(positionMs: Long) {
            if (currentTimeline() == null) super.seekTo(positionMs) else this@ExoQuranPlayer.seekTo(positionMs)
        }

        override fun setMediaItems(mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long) {
            requested?.takeIf { it.items == mediaItems }?.let {
                _error.value = null
                adopt(it, repeatInto(it.surah, it.fromAyah), remember = true)
            }
            requested = null
            // Chosen in the car: it goes before what the app was still preparing.
            loading?.cancel()
            asked = null
            super.setMediaItems(mediaItems, startIndex, startPositionMs)
        }

        override fun isCommandAvailable(command: Int): Boolean =
            command !in HIDDEN_SESSION_COMMANDS && super.isCommandAvailable(command)

        override fun getAvailableCommands(): Player.Commands = super.getAvailableCommands().buildUpon()
            .remove(Player.COMMAND_SET_REPEAT_MODE)
            .remove(Player.COMMAND_SET_SHUFFLE_MODE)
            .build()
    }

    companion object {
        private const val TAG = "ExoQuranPlayer"
        private const val ACTION_MEDIA_SESSION_SERVICE = "androidx.media3.session.MediaSessionService"
        private const val TICK_MS = 1_000L

        /** How often [progress] samples while playing: fine enough for the word pointer. */
        private const val PROGRESS_TICK_MS = 50L

        /** Fading ticks faster so the volume steps are inaudible. */
        private const val FADE_TICK_MS = 100L

        private val HIDDEN_SESSION_COMMANDS = setOf(Player.COMMAND_SET_REPEAT_MODE, Player.COMMAND_SET_SHUFFLE_MODE)

        /** What kind of failure [errorCode] is; internal so the mapping can be tested. */
        internal fun errorOf(errorCode: Int): PlaybackError = when (errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            -> PlaybackError.NETWORK

            else -> PlaybackError.FAILED
        }
    }
}
