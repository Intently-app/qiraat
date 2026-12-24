package dev.sadakat.qiraat.core.data.player

import dev.sadakat.qiraat.core.data.audio.UrlSessionSurahDownloads
import dev.sadakat.qiraat.core.data.logInfo
import dev.sadakat.qiraat.core.domain.audio.QueueEntry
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
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionInterruptionNotification
import platform.AVFAudio.AVAudioSessionInterruptionOptionKey
import platform.AVFAudio.AVAudioSessionInterruptionOptionShouldResume
import platform.AVFAudio.AVAudioSessionInterruptionTypeEnded
import platform.AVFAudio.AVAudioSessionInterruptionTypeKey
import platform.AVFAudio.AVAudioSessionRouteChangeNotification
import platform.AVFAudio.AVAudioSessionRouteChangeReasonKey
import platform.AVFAudio.AVAudioSessionRouteChangeReasonOldDeviceUnavailable
import platform.AVFAudio.setActive
import platform.AVFoundation.AVAudioTimePitchAlgorithmSpectral
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerTimeControlStatusPaused
import platform.AVFoundation.AVPlayerTimeControlStatusPlaying
import platform.AVFoundation.AVPlayerTimeControlStatusWaitingToPlayAtSpecifiedRate
import platform.AVFoundation.audioTimePitchAlgorithm
import platform.AVFoundation.currentItem
import platform.AVFoundation.currentTime
import platform.AVFoundation.duration
import platform.AVFoundation.forwardPlaybackEndTime
import platform.AVFoundation.pause
import platform.AVFoundation.rate
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.seekToTime
import platform.AVFoundation.timeControlStatus
import platform.AVFoundation.volume
import platform.CoreMedia.CMTime
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.Foundation.NSNotification
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.Foundation.NSURLErrorDomain
import platform.Foundation.addObserver
import platform.Foundation.removeObserver
import platform.Foundation.timeIntervalSince1970
import platform.MediaPlayer.MPChangePlaybackPositionCommandEvent
import platform.MediaPlayer.MPMediaItemPropertyAlbumTitle
import platform.MediaPlayer.MPMediaItemPropertyArtist
import platform.MediaPlayer.MPMediaItemPropertyPlaybackDuration
import platform.MediaPlayer.MPMediaItemPropertyTitle
import platform.MediaPlayer.MPNowPlayingInfoCenter
import platform.MediaPlayer.MPNowPlayingInfoPropertyElapsedPlaybackTime
import platform.MediaPlayer.MPNowPlayingInfoPropertyPlaybackRate
import platform.MediaPlayer.MPRemoteCommandCenter
import platform.MediaPlayer.MPRemoteCommandEvent
import platform.MediaPlayer.MPRemoteCommandHandlerStatusSuccess
import platform.darwin.NSObject
import kotlin.math.max
import kotlin.math.roundToLong
import kotlin.time.TimeSource

/**
 * [QuranPlayer] on one [AVPlayer] ([ExoQuranPlayer]'s counterpart on iOS). The queue is the same
 * [QueuePlan] the Android player builds; this player walks it itself — each ayah (and its
 * translation) is a file of its own, so at every item's end ([AVPlayerItemDidPlayToEndTime]) what
 * is heard is written and the repeat policy (or the end of the surah, [PlayOn]) decides: carry on,
 * jump back, go on to the next surah, or stop. Files already downloaded ([UrlSessionSurahDownloads])
 * play from disk; anything else streams. Speed keeps its pitch (AVPlayer's time-pitch algorithm), and [rate][AVPlayer.rate]
 * starts playback at the chosen speed where Exo's `play()` would restart at 1×.
 *
 * The system's media controls (lock screen, Control Center) come from [MPRemoteCommandCenter] —
 * next/previous move by ayah, and the seek bar spans the whole surah through [SurahTimeline] —
 * with the Now Playing card kept current by [publish] and, while playing, once per second. What
 * is heard is written to [history] by an [IosListeningRecorder]. [scope] runs on the main queue.
 */
// flatMapLatest: a position change restarts the ticker; mapLatest: a new surah drops a stale lookup.
// The AVFoundation/CoreMedia surface is foreign-function API.
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalForeignApi::class)
// Its collaborators, all injected: splitting them up would only hide that.
@Suppress("LongParameterList", "TooManyFunctions")
class AvQuranPlayer(
    private val quranText: QuranText,
    private val settings: QuranSettings,
    private val timings: AudioTimings,
    history: ListeningHistory,
    private val downloads: UrlSessionSurahDownloads,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
    clock: (() -> Long)? = null,
    wallClock: () -> Long = ::epochNow,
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
     * True from an item's end until playback runs again: the pause in between is ours, not the
     * listener's, so [NowPlaying.isPlaying] stays true instead of blinking to "paused" (AVPlayer
     * reports "waiting", then "playing", around the hop — as Exo's AUTO_TRANSITION never does).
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

    /** Whether the queue is a passage rather than a surah. */
    private var passage: IntRange? = null

    /** Whether the queued surah began by itself, after the one before it. */
    private var playedOn = false

    /** Whether the listener wants the next surah to follow. */
    private var playOn = true

    /** The queue played to its end and stopped there; cleared by anything that plays or moves. */
    private var ended = false

    /** The queued surah laid end to end; null while nothing is queued or the file lengths are unknown. */
    private var timeline: SurahTimeline? = null

    /** The queue this player walks, and the item playing now. */
    private var queue: List<QueueEntry> = emptyList()
    private var index = -1

    /** The player's position when it was last known good (a failed item reports garbage). */
    private var lastKnownPositionMs = 0L

    /** Whether playback was running the last time [publish] looked; drives the listening recorder. */
    private var publishedPlaying = false

    /** Whether it was last told to play, not to pause; a phone call pauses the player but not this. */
    private var toldToPlay = false

    /** Bumped whenever the position moves other than by playing on: restarts the [progress] ticker. */
    private val positionMoves = MutableStateFlow(0)

    private val recorder = IosListeningRecorder(history, scope, clock ?: ::monotonicNow, wallClock)

    private val player = AVPlayer()

    /** The item whose state is watched (the watch moves with the current item). */
    private var observedItem: AVPlayerItem? = null

    /** The player's play state the last time [pollState] looked. */
    private var lastControlStatus: Any? = null

    /** The token of the item-end notification observer (held so it stays registered; the player outlives it). */
    @Suppress("UnusedPrivateProperty")
    private val endObserver = NSNotificationCenter.defaultCenter.addObserverForName(
        AVPlayerItemDidPlayToEndTimeNotification,
        null,
        NSOperationQueue.mainQueue,
    ) { notification: NSNotification? ->
        if (notification?.`object` == player.currentItem()) onItemEnded()
    }

    /** The tokens of the audio session observers (held so they stay registered; the player outlives them). */
    @Suppress("UnusedPrivateProperty")
    private val audioSessionObservers = listOf(
        AVAudioSessionInterruptionNotification to { notification: NSNotification? ->
            onAudioSessionInterruption(notification)
        },
        AVAudioSessionRouteChangeNotification to { notification: NSNotification? ->
            onAudioRouteChange(notification)
        },
    ).map { (name, handler) ->
        NSNotificationCenter.defaultCenter.addObserverForName(name, null, NSOperationQueue.mainQueue, handler)
    }

    init {
        // .playback (set once, kept forever: Qira'at is a player) keeps audio alive in the
        // background with the audio background mode, and takes the system's audio focus. Each
        // item gets speech-quality time stretching, so the pitch stays natural at any speed. The
        // session is activated when playback starts, not here.
        setAudioSessionCategory()
        wireRemoteCommands()
        scope.launch { settings.playOn.collect { playOn = it } }
        // The player's state is watched by polling: NSObject's KVO hook is a category extension
        // in this binding and cannot be overridden from Kotlin. The poll drives [publish] (and so
        // [nowPlaying], the listening recorder and the Now Playing card); the sleep timer ticks
        // on its own, and [progress] samples the position on its own as well.
        scope.launch {
            while (true) {
                delay(STATE_POLL_MS)
                pollState()
            }
        }
    }

    override val progress: Flow<PlaybackProgress> = positionMoves
        .flatMapLatest {
            flow {
                emit(currentProgress())
                while (isPlayingOrCrossing) {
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

    /** After an error, re-creates the failed item where it stopped and plays; a no-op otherwise. */
    override fun retry() {
        if (_error.value == null || queue.isEmpty()) return
        // An AVPlayerItem cannot be re-armed after a failure: rebuild the current one where it
        // stopped. The error clears when playback resumes, as ever.
        playIndex(index, lastKnownPositionMs, playWhenReady = true)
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

    /** Pauses, also between two items: the one that would follow by itself must not. */
    private fun pause() {
        crossingBoundary = false
        toldToPlay = false
        player.pause()
    }

    override fun togglePlayPause() {
        if (queue.isEmpty()) return
        when {
            hasFailed -> {
                // A failed player sits there with the queue intact: this is a retry, so the old
                // error goes — a repeat failure must be reported as a new one. The error goes
                // after the retry has run: retry() looks for it to have something to redo.
                retry()
                _error.value = null
            }

            // Still loading counts as playing: it would begin by itself.
            isToPlay -> {
                pause()
                publish()
            }

            // A queue restored or re-queued paused, or one that ended: play from where it stands,
            // from the last ayah's start when the surah is over (play() alone never leaves an
            // ended AVPlayerItem).
            else -> playIndex(index, restartPositionMs(), playWhenReady = true)
        }
    }

    /** Jumps to the first item of the next ayah (stops at the end of the surah). */
    override fun nextAyah() = seekByAyah { ids, index -> QueuePlan.nextAyahIndex(ids, index) }

    /** Restarts the current ayah if it has played for more than 3 s, else jumps to the previous ayah. */
    override fun previousAyah() =
        seekByAyah { ids, index -> QueuePlan.previousAyahIndex(ids, index, lastKnownPositionMs) }

    override fun stop() {
        finishSleepTimer()
        repeat = RepeatSetting.Off
        repeatProgress = RepeatProgress()
        crossingBoundary = false
        player.pause()
        toldToPlay = false
        observedItem = null
        player.replaceCurrentItemWithPlayerItem(null)
        queue = emptyList()
        index = -1
        ended = false
        timeline = null
        publishedPlaying = false
        // What was heard still counts: flush the listening stretch before the queue goes.
        recorder.playingChanged(false)
        recorder.queueStarted(null, 0)
        _nowPlaying.value = null
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = null
    }

    /** Moves to [surahPositionMs] into the queued surah, as if it were one recording. */
    override fun seekTo(surahPositionMs: Long) {
        val line = currentTimeline() ?: return
        val point = line.locate(surahPositionMs)
        ids().getOrNull(point.index)?.let { moveRepeat(it.ayah) }
        playIndex(point.index, point.positionInItemMs, playWhenReady = isToPlay)
    }

    /** Queues the last saved position, paused unless [playWhenReady]; no-op if something is queued. */
    override fun restoreLast(playWhenReady: Boolean) {
        if (queue.isNotEmpty()) return
        scope.launch {
            val last = settings.lastPosition.first() ?: return@launch
            // play() may have raced in while we were reading the settings.
            if (queue.isNotEmpty()) return@launch
            mode = last.mode
            voices = settings.voices.first()
            savedPosition = AyahRef(last.ref.surah, max(last.ref.ayah, 1))
            rememberPosition = true
            passage = null
            playedOn = false
            applySpeed(settings.playbackSpeed.first())
            val items = QueuePlan.plan(last.ref.surah, last.mode, voices)
            timeline = timelineOf(items)
            queue = items
            playIndex(QueuePlan.indexOfAyah(ids(), last.ref.ayah), 0, playWhenReady = playWhenReady)
        }
    }

    override fun setRepeat(repeat: RepeatSetting) {
        this.repeat = repeat
        repeatProgress = RepeatProgress()
        val current = currentId()
        RepeatPolicy.entryAyah(repeat, current?.ayah ?: 0)?.let { seekToAyah(it) }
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
        sleep = SleepTimer(option, startedAtMs = monotonicNow())
        sleepTicker = scope.launch {
            while (true) {
                val status = tickSleepTimer() ?: break
                delay(if (status is SleepTimerStatus.FadingOut) FADE_TICK_MS else TICK_MS)
            }
        }
    }

    /**
     * Replaces the queue with [surah] in [mode], starting at [fromAyah]'s first item,
     * and applies [repeat] with it (they are set in the same coroutine, so nothing can land
     * between the queue and its repeat). A passage made again goes on at an ayah inside it ([goOnAt]), as far
     * through its repeats as it was.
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
        // The repeat that belongs to the new queue: a repeat belongs to its surah, so moving within
        // it follows the manual-move rules and a new surah drops it — unless one comes with the queue.
        val (target, targetProgress) = when {
            // A passage's repeat is its own (a loop over it, or none): nothing carries over.
            repeat != RepeatSetting.Off || passageEnd != null -> repeat to goOnAt.second

            _nowPlaying.value?.surah == surah -> RepeatPolicy.onManualMove(this.repeat, repeatProgress, fromAyah)

            else -> RepeatSetting.Off to RepeatProgress()
        }
        scope.launch {
            this@AvQuranPlayer.mode = mode
            voices = settings.voices.first()
            savedPosition = null
            rememberPosition = remember
            passage = passageEnd?.let { fromAyah..it }
            playedOn = false
            this@AvQuranPlayer.repeat = target
            repeatProgress = targetProgress
            applySpeed(settings.playbackSpeed.first())
            // A passage is the surah's items for its ayahs, no basmala: the queue ends where it does.
            val items = if (passageEnd == null) {
                QueuePlan.plan(surah, mode, voices)
            } else {
                QueuePlan.passage(surah, fromAyah, passageEnd, mode, voices)
            }
            replaceQueue(items, timelineOf(items))
            playIndex(QueuePlan.indexOfAyah(ids(), goOnAt.first), 0L, playWhenReady = playWhenReady)
        }
    }

    /** Makes [items] the queue. None of them plays yet, even at the index that did: the next move loads its file. */
    private fun replaceQueue(items: List<QueueEntry>, line: SurahTimeline?) {
        timeline = line
        queue = items
        index = -1
    }

    /** The surah ended on [last] and [surah] begins, with its basmala, in the same mode, voices and speed. */
    private fun goOn(last: QueueItemId, surah: Int) {
        crossingBoundary = true
        scope.launch {
            val items = QueuePlan.plan(surah, mode, voices)
            val line = timelineOf(items)
            // Something else may have been asked for while the lengths were read.
            if (currentId() != last) return@launch
            if (!crossingBoundary) {
                // Paused meanwhile, or played again already.
                ended = !isPlayingOrCrossing
                publish()
                return@launch
            }
            savedPosition = null
            repeatProgress = RepeatProgress()
            playedOn = true
            replaceQueue(items, line)
            playIndex(0, 0L, playWhenReady = true)
        }
    }

    /**
     * The current item ended ([AVPlayerItemDidPlayToEndTimeNotification]): what is heard is written,
     * then the repeat policy (or the end of the surah) decides where playback goes — the next item
     * of the same ayah, the next ayah, back to a repeated one, or nowhere. Whatever continues does
     * so across the boundary flag, so [NowPlaying.isPlaying] never blips and the listening time
     * keeps flowing.
     */
    private fun onItemEnded() {
        val id = currentId() ?: return
        recorder.itemEnded()
        if (isEndOfSurahStop(id)) {
            finishSleepTimer()
            publish()
            return
        }
        val nextIndex = index + 1
        val next = queue.getOrNull(nextIndex)
        if (next == null || next.id.ayah != id.ayah) {
            // An ayah boundary: the repeat policy has its say.
            val decision = RepeatPolicy.afterAyah(repeat, repeatProgress, id.ayah)
            repeatProgress = decision.progress
            when (val step = decision.step) {
                RepeatStep.Advance -> if (next != null) advanceTo(nextIndex) else surahEnded(id)

                is RepeatStep.JumpTo -> {
                    crossingBoundary = true
                    seekToAyah(step.ayah)
                }

                RepeatStep.Finish -> {
                    repeat = RepeatSetting.Off
                    ended = next == null
                    publish()
                }
            }
            return
        }
        advanceTo(nextIndex)
    }

    /** The ended item can't be made to play the next one: the queue advances by replacing it. */
    private fun advanceTo(index: Int) {
        crossingBoundary = true
        playIndex(index, 0, playWhenReady = true)
    }

    /** The queue ended on [last]: on to the next surah, or stop there. */
    private fun surahEnded(last: QueueItemId) {
        val following = PlayOn.surahAfter(last.surah, playOn, isPassage = passage != null, repeat, sleep?.option)
        if (following != null) {
            goOn(last, following)
        } else {
            ended = true
            toldToPlay = false
            publish()
        }
    }

    /**
     * Makes [index] the playing item: a fresh [AVPlayerItem] ([positionMs] into it), then play at
     * the chosen speed (or pause). Moving within one item is a seek, not a new item.
     */
    private fun playIndex(index: Int, positionMs: Long, playWhenReady: Boolean) {
        val entry = queue.getOrNull(index) ?: return
        ended = false
        // A failed item is not "the same item": it cannot be re-armed, only replaced (see [retry]).
        val sameItem = index == this.index && observedItem === player.currentItem() &&
            observedItem?.status != AVPlayerItemStatusFailed
        val fromMs = if (sameItem) lastKnownPositionMs else 0
        this.index = index
        if (!sameItem) {
            val url = downloads.localFileUrl(entry.file.id) ?: urlOf(entry.file.url)
            val item = AVPlayerItem(uRL = url)
            item.audioTimePitchAlgorithm = AVAudioTimePitchAlgorithmSpectral
            entry.file.endMs?.let { item.forwardPlaybackEndTime = cmTimeOf(it) }
            observedItem = item
            player.replaceCurrentItemWithPlayerItem(item)
            recorder.currentSurah = entry.id.surah
            recorder.movedTo(entry.id, positionMs, stillPlaying = isPlayingOrCrossing)
        }
        if (positionMs != fromMs) {
            player.seekToTime(cmTimeOf(positionMs))
            recorder.soughtWithin(fromMs, positionMs)
        }
        if (playWhenReady) playRate(speed) else pause()
        positionMoves.value++
        publish()
    }

    /**
     * One sleep timer tick: publishes the countdown, sets the fade volume, and pauses when the timer
     * is due. Returns the new status, or null once the timer is over.
     */
    private fun tickSleepTimer(): SleepTimerStatus? {
        val timer = sleep ?: return null
        val now = monotonicNow()
        if (timer.isDue(now)) {
            pause()
            finishSleepTimer()
            return null
        }
        val remainingSurah = remainingSurahMs()
        player.volume = timer.volume(now, remainingSurah, speed.factor)
        return timer.status(now, remainingSurah, speed.factor).also { _sleepTimer.value = it }
    }

    private fun finishSleepTimer() {
        sleepTicker?.cancel()
        sleepTicker = null
        sleep = null
        player.volume = 1f
        _sleepTimer.value = SleepTimerStatus.Off
    }

    /**
     * Playing time left in the surah, from the bundled file lengths (valid once the timeline is
     * known, whatever the current item). The end-of-surah stop itself lands at the last item's end.
     */
    private fun remainingSurahMs(): Long? =
        currentTimeline()?.let { it.durationMs - it.positionOf(index, lastKnownPositionMs) }

    /** Whether [id] ends the surah while the sleep timer is set to stop there. */
    private fun isEndOfSurahStop(id: QueueItemId) =
        sleep?.option == SleepOption.EndOfSurah && id.ayah == QuranMeta.ayahCount(id.surah)

    private fun moveRepeat(targetAyah: Int) {
        val (setting, progress) = RepeatPolicy.onManualMove(repeat, repeatProgress, targetAyah)
        repeat = setting
        repeatProgress = progress
    }

    /** Where a paused queue continues from: its position, or the start when the surah is over. */
    private fun restartPositionMs(): Long {
        val endMs = queue.getOrNull(index)?.file?.endMs ?: player.currentItem()?.duration?.toMs() ?: 0
        return if (endMs > 0 && lastKnownPositionMs >= endMs - END_SLACK_MS) 0 else lastKnownPositionMs
    }

    /**
     * Whether the queue holds [ayah] of [surah] in [mode] (and read by [voices], when given), so moving
     * there is a seek; a passage holds only some of its surah's ayahs.
     */
    private fun holds(surah: Int, ayah: Int, mode: RecitationMode, voices: Voices? = null): Boolean {
        val queued = _nowPlaying.value ?: return false
        val sameQueue =
            queued.surah == surah && queued.mode == mode && (voices == null || queued.tracks == mode.tracks(voices))
        return sameQueue && queue.any { it.id.ayah == ayah }
    }

    private fun seekToAyah(ayah: Int) {
        playIndex(QueuePlan.indexOfAyah(ids(), ayah), 0, playWhenReady = true)
        publish()
    }

    /** [surah]'s queue laid end to end, or null if any of its files' lengths is unknown. */
    private suspend fun timelineOf(items: List<QueueEntry>): SurahTimeline? {
        val durations = items.map { entry -> timings.durationMs(entry.file.id) ?: return null }
        return SurahTimeline(durations)
    }

    /** The timeline of the queue as it is now; null if it doesn't match the queue. */
    private fun currentTimeline(): SurahTimeline? = timeline?.takeIf { it.itemCount == queue.size }

    private fun currentProgress(): PlaybackProgress {
        val line = currentTimeline()
        val inItem = player.currentTime().toMs()
        return PlaybackProgress(
            itemPositionMs = inItem,
            surahPositionMs = line?.positionOf(index, inItem) ?: 0,
            surahDurationMs = line?.durationMs ?: 0,
        )
    }

    private val isPlayingOrCrossing: Boolean
        get() = crossingBoundary || player.timeControlStatus == AVPlayerTimeControlStatusPlaying

    /** It is heard, or will be once its audio has come: moving about while it loads must not pause it. */
    private val isToPlay: Boolean
        get() = !hasFailed && (isPlayingOrCrossing || isLoading)

    private val isLoading: Boolean
        get() = !hasFailed && player.timeControlStatus == AVPlayerTimeControlStatusWaitingToPlayAtSpecifiedRate

    /** Its item can't be played. AVPlayer goes on "waiting" for it for good, but nothing will come. */
    private val hasFailed: Boolean get() = observedItem?.status == AVPlayerItemStatusFailed

    /** Starts (or keeps) playback at [speed]'s rate; pausing is [player]'s [pause][AVPlayer.pause]. */
    private fun playRate(speed: PlaybackSpeed) {
        toldToPlay = true
        activateAudioSession()
        player.rate = speed.factor
    }

    /** Sets the playback speed; it takes effect at once while playing, and with the next play otherwise. */
    private fun applySpeed(speed: PlaybackSpeed) {
        this.speed = speed
        if (isToPlay) playRate(speed)
        publish()
    }

    /** Updates [nowPlaying] (and the saved position, and the Now Playing card) from the player's state. */
    private fun publish() {
        val id = currentId()
        if (id == null) {
            _nowPlaying.value = null
            return
        }
        if (hasFailed) crossingBoundary = false
        if (player.timeControlStatus == AVPlayerTimeControlStatusPlaying) {
            // Playback is really running again: the boundary hop is over, and past errors are gone.
            crossingBoundary = false
            _error.value = null
        }
        val isPlaying = !hasFailed && isPlayingOrCrossing
        _nowPlaying.value = NowPlaying(
            surah = id.surah,
            ayah = id.ayah,
            track = id.track,
            mode = mode,
            isPlaying = isPlaying,
            isBuffering = isLoading,
            speed = speed,
            repeat = repeat,
            voices = voices,
            ended = ended,
            isPassage = passage != null,
            playedOn = playedOn,
        )
        recorder.currentSurah = id.surah
        if (isPlaying != publishedPlaying) {
            publishedPlaying = isPlaying
            recorder.playingChanged(isPlaying)
        }
        savePosition(id)
        updateNowPlayingInfo()
    }

    /** Persists the position whenever the ayah changes — moving to an item of the same ayah does not. */
    private fun savePosition(id: QueueItemId) {
        if (!rememberPosition) return
        val ref = AyahRef(id.surah, max(id.ayah, 1))
        if (ref == savedPosition) return
        savedPosition = ref
        val position = LastPosition(ref, mode)
        scope.launch { settings.saveLastPosition(position) }
    }

    private fun seekByAyah(targetIndex: (List<QueueItemId>, Int) -> Int?) {
        val ids = ids()
        if (ids.isEmpty()) return
        val target = targetIndex(ids, index) ?: return
        moveRepeat(ids[target].ayah)
        playIndex(target, 0, playWhenReady = isToPlay)
    }

    private fun currentId(): QueueItemId? = queue.getOrNull(index)?.id

    private fun ids(): List<QueueItemId> = queue.map { it.id }

    // -- The audio session and its interruptions --

    private fun setAudioSessionCategory() {
        memScoped {
            val error = alloc<ObjCObjectVar<NSError?>>()
            AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, error = error.ptr)
            error.value?.let { logWarn("Could not set the audio session category: $it") }
        }
    }

    private fun activateAudioSession() {
        memScoped {
            val error = alloc<ObjCObjectVar<NSError?>>()
            AVAudioSession.sharedInstance().setActive(true, error = error.ptr)
        }
    }

    /** A call or Siri interrupted: playback stopped by itself. A transient one resumes afterwards. */
    private fun onAudioSessionInterruption(notification: NSNotification?) {
        val userInfo = notification?.userInfo ?: return
        val type = (userInfo[AVAudioSessionInterruptionTypeKey] as? NSNumber)?.longValue ?: return
        if (type != AVAudioSessionInterruptionTypeEnded.toLong()) return
        val options = (userInfo[AVAudioSessionInterruptionOptionKey] as? NSNumber)?.longValue ?: 0L
        val mayResume = options and AVAudioSessionInterruptionOptionShouldResume.toLong() != 0L
        // What the listener had paused, or had heard to its end, stays quiet after the call.
        if (mayResume && toldToPlay && !hasFailed) playRate(speed)
    }

    /** Headphones unplugged: pause (AVPlayer would carry on over the speaker, unlike Android's Exo). */
    private fun onAudioRouteChange(notification: NSNotification?) {
        val userInfo = notification?.userInfo ?: return
        val reason = (userInfo[AVAudioSessionRouteChangeReasonKey] as? NSNumber)?.longValue ?: return
        if (reason == AVAudioSessionRouteChangeReasonOldDeviceUnavailable.toLong()) {
            pause()
            publish()
        }
    }

    // -- System media controls (lock screen, Control Center) --

    /** Play/pause, next/previous by ayah, and the seek bar spanning the whole surah. */
    private fun wireRemoteCommands() {
        val center = MPRemoteCommandCenter.sharedCommandCenter()
        center.playCommand.addTargetWithHandler {
            // As the app's own button: an ended surah needs more than a rate to play again.
            if (!isToPlay) togglePlayPause()
            MPRemoteCommandHandlerStatusSuccess
        }
        center.pauseCommand.addTargetWithHandler {
            pause()
            publish()
            MPRemoteCommandHandlerStatusSuccess
        }
        center.togglePlayPauseCommand.addTargetWithHandler {
            togglePlayPause()
            MPRemoteCommandHandlerStatusSuccess
        }
        center.nextTrackCommand.addTargetWithHandler {
            nextAyah()
            MPRemoteCommandHandlerStatusSuccess
        }
        center.previousTrackCommand.addTargetWithHandler {
            previousAyah()
            MPRemoteCommandHandlerStatusSuccess
        }
        center.changePlaybackPositionCommand.addTargetWithHandler { event ->
            val position = (event as? MPChangePlaybackPositionCommandEvent)?.positionTime ?: 0.0
            seekTo((position * MILLIS_PER_SECOND).toLong())
            MPRemoteCommandHandlerStatusSuccess
        }
    }

    /** The lock screen's Now Playing card: the item, and (with a timeline) the surah's length and position. */
    private fun updateNowPlayingInfo() {
        val playing = _nowPlaying.value ?: run {
            MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = null
            return
        }
        scope.launch {
            val surah = runCatching { quranText.surah(playing.surah) }.getOrNull()
            val line = currentTimeline()
            MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = mapOf(
                MPMediaItemPropertyTitle to titleOf(surah?.nameEnglish, playing),
                MPMediaItemPropertyArtist to playing.track.artist,
                MPMediaItemPropertyAlbumTitle to (surah?.nameEnglish ?: ""),
                MPMediaItemPropertyPlaybackDuration to ((line?.durationMs ?: 0L).toDouble() / MILLIS_PER_SECOND),
                MPNowPlayingInfoPropertyElapsedPlaybackTime to
                    (currentProgress().surahPositionMs.toDouble() / MILLIS_PER_SECOND),
                MPNowPlayingInfoPropertyPlaybackRate to if (playing.isPlaying) speed.factor.toDouble() else 0.0,
            )
        }
    }

    /** While playing, keep the elapsed time of the Now Playing card current (once per second). */
    private var lastNowPlayingSecond = -1L
    private fun nowPlayingElapsedTick() {
        val elapsed = currentProgress().surahPositionMs / MILLIS_PER_SECOND
        if (elapsed == lastNowPlayingSecond || _nowPlaying.value == null) return
        lastNowPlayingSecond = elapsed
        updateNowPlayingInfo()
    }

    private fun titleOf(surahName: String?, playing: NowPlaying): String {
        val name = surahName ?: "Surah ${playing.surah}"
        return if (playing.ayah == 0) "$name · Bismillah" else "$name ${playing.surah}:${playing.ayah}"
    }

    /**
     * One look at the player's state ([STATE_POLL_MS] cadence): maps a failed item to what the UI
     * shows, keeps the last known position, and publishes whenever the play state moved. This is
     * the poll that stands in for Exo's Player.Listener on this side.
     */
    private fun pollState() {
        val item = observedItem
        if (item?.status == AVPlayerItemStatusFailed) {
            if (_error.value == null) {
                failedWith(item.error)
                // AVPlayer's own state doesn't move when an item fails: it goes on "waiting".
                publish()
            }
        } else {
            lastKnownPositionMs = player.currentTime().toMs()
        }
        nowPlayingElapsedTick()
        if (player.timeControlStatus != lastControlStatus) {
            lastControlStatus = player.timeControlStatus
            publish()
        }
    }

    /** Maps an AVFoundation failure to what the UI shows; network problems read as one. */
    private fun failedWith(error: NSError?) {
        _error.value = when (error?.domain) {
            NSURLErrorDomain -> PlaybackError.NETWORK
            else -> PlaybackError.FAILED
        }
    }

    private fun cmTimeOf(ms: Long): CValue<CMTime> = CMTimeMake(value = ms, timescale = CM_TIMESCALE_MS)

    /** In milliseconds; 0 for a time that isn't known yet (AVFoundation then says NaN). */
    private fun CValue<CMTime>.toMs(): Long =
        (CMTimeGetSeconds(this) * MILLIS_PER_SECOND).takeIf { it.isFinite() }?.roundToLong()?.coerceAtLeast(0) ?: 0

    private fun urlOf(url: String): NSURL = NSURL.URLWithString(url) ?: error("Not a URL: $url")

    private fun logWarn(message: String) {
        logInfo(TAG, message)
    }

    companion object {
        private const val TAG = "AvQuranPlayer"
        private const val TICK_MS = 1_000L

        /** An item that ended may stand a little before its end. */
        private const val END_SLACK_MS = 50L

        /** CMTime's timescale for milliseconds. */
        private const val CM_TIMESCALE_MS = 1_000

        /** How often [progress] samples while playing: fine enough for the word pointer. */
        private const val PROGRESS_TICK_MS = 50L

        /** Fading ticks faster so the volume steps are inaudible. */
        private const val FADE_TICK_MS = 100L

        /** How often the player's play state is polled (see [pollState]). */
        private const val STATE_POLL_MS = 100L
    }
}

/** A monotonic clock (the sleep timer and listening time must not follow wall-clock changes). */
internal fun monotonicNow(): Long = TimeSource.Monotonic.markNow().elapsedNow().inWholeMilliseconds

/** The epoch in milliseconds (when an ayah was heard). */
internal fun epochNow(): Long = (NSDate().timeIntervalSince1970 * MILLIS_PER_SECOND).toLong()

/** Milliseconds per second. */
private const val MILLIS_PER_SECOND = 1_000L
