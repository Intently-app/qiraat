package dev.sadakat.qiraat.core.data.player

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.sadakat.qiraat.core.data.audio.QuranMediaItems
import dev.sadakat.qiraat.core.domain.audio.QueueItemId
import dev.sadakat.qiraat.core.domain.audio.QueuePlan
import dev.sadakat.qiraat.core.domain.audio.SurahTimeline
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.PlaybackError
import dev.sadakat.qiraat.core.domain.player.PlaybackProgress
import dev.sadakat.qiraat.core.domain.player.PlaybackSpeed
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.player.RepeatPolicy
import dev.sadakat.qiraat.core.domain.player.RepeatProgress
import dev.sadakat.qiraat.core.domain.player.RepeatSetting
import dev.sadakat.qiraat.core.domain.player.SleepOption
import dev.sadakat.qiraat.core.domain.player.SleepTimer
import dev.sadakat.qiraat.core.domain.player.SleepTimerStatus
import dev.sadakat.qiraat.core.domain.player.SpeakerItem
import dev.sadakat.qiraat.core.domain.player.SpeakerQueue
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.domain.repository.AudioTimings
import dev.sadakat.qiraat.core.domain.repository.LastPosition
import dev.sadakat.qiraat.core.domain.repository.ListeningHistory
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.QuranText
import dev.sadakat.qiraat.core.domain.repository.voices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * [QuranPlayer] on a speaker or TV: [remote] is Media3's player for it. The speaker holds a short stretch of a
 * [SpeakerQueue], topped up as it plays, and a move, a repeat or a sleep timer replaces what is still to come.
 * There is no [pointer]: what is heard in the room lags behind by more than a word. [scope] runs on the main thread.
 */
@OptIn(UnstableApi::class)
@Suppress("LongParameterList", "TooManyFunctions") // Its collaborators, and the player's whole surface.
class SpeakerQuranPlayer(
    private val remote: Player,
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

    override val pointer: Flow<WordPointer> = flowOf(WordPointer.Off)

    private var queue: SpeakerQueue? = null

    /** What the speaker was given, one for each of its items. */
    private val given = mutableListOf<SpeakerItem>()
    private var surahs: Map<Int, Surah> = emptyMap()
    private var speed = PlaybackSpeed.X1
    private var remember = true
    private var saved: AyahRef? = null
    private var sleep: SleepTimer? = null
    private var sleepTicker: Job? = null

    /** The making of the newest queue: an older one must not land after it. */
    private var loading: Job? = null

    /** Whether [loading] is the listener's own place, to wait there paused: a wish to play still goes before it. */
    private var restoresPaused = false

    /** The passage asked for last, with its surah; null once it was something else. */
    private var asked: Pair<Int, IntRange>? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            topUp()
            publish()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) _error.value = null
        }

        override fun onPlayerError(error: PlaybackException) {
            _error.value = ExoQuranPlayer.errorOf(error.errorCode)
        }
    }

    init {
        remote.addListener(listener)
        remote.addListener(ListeningRecorder(remote, history, scope, clock, wallClock))
        scope.launch {
            settings.playOn.distinctUntilChanged().collect { on -> queue?.let { replaceRest(it.copy(playOn = on)) } }
        }
    }

    override fun play(surah: Int, fromAyah: Int, mode: RecitationMode, playWhenReady: Boolean) {
        val current = _nowPlaying.value
        val (repeat, round) = if (current?.surah == surah) {
            RepeatPolicy.onManualMove(current.repeat, currentItem()?.round ?: RepeatProgress(), fromAyah)
        } else {
            RepeatSetting.Off to RepeatProgress()
        }
        load(surah, fromAyah, mode, repeat, round = round, playWhenReady = playWhenReady)
    }

    override fun playPassage(
        surah: Int,
        fromAyah: Int,
        toAyah: Int,
        mode: RecitationMode,
        remember: Boolean,
        loop: Boolean,
        times: Int,
    ) = load(
        surah,
        fromAyah,
        mode,
        RepeatSetting.ofPassage(fromAyah, toAyah, loop, times),
        passage = fromAyah..toAyah,
        remember = remember,
    )

    override fun holdsPassage(surah: Int, ayahs: IntRange): Boolean = asked == surah to ayahs

    override fun repeatAyah(surah: Int, ayah: Int, mode: RecitationMode, times: Int?) =
        load(surah, ayah, mode, RepeatSetting.Range(ayah, ayah, times))

    override fun requeue(mode: RecitationMode?) {
        val current = _nowPlaying.value ?: return
        val round = currentItem()?.round ?: RepeatProgress()
        load(
            current.surah,
            current.ayah,
            mode ?: current.mode,
            current.repeat,
            round,
            queue?.passage,
            remember,
            playWhenReady = current.isActive,
        )
    }

    private fun load(
        surah: Int,
        ayah: Int,
        mode: RecitationMode,
        repeat: RepeatSetting,
        round: RepeatProgress = RepeatProgress(),
        passage: IntRange? = null,
        remember: Boolean = true,
        playWhenReady: Boolean = true,
    ) {
        loading?.cancel()
        restoresPaused = false
        asked = passage?.let { surah to it }
        loading = scope.launch { begin(surah, ayah, mode, repeat, round, passage, remember, playWhenReady) }
    }

    @Suppress("LongParameterList") // What a queue is made of, as [load] was asked for it.
    private suspend fun begin(
        surah: Int,
        ayah: Int,
        mode: RecitationMode,
        repeat: RepeatSetting,
        round: RepeatProgress,
        passage: IntRange?,
        remember: Boolean,
        playWhenReady: Boolean,
    ) {
        val made = SpeakerQueue(mode, settings.voices.first(), repeat, settings.playOn.first(), sleep?.option, passage)
        surahs = quranText.surahs().associateBy { it.number }
        speed = settings.playbackSpeed.first()
        this.remember = remember
        saved = null
        if (!playWhenReady && takeUp(made)) return
        start(made, made.at(surah, ayah, round), 0, playWhenReady)
    }

    /**
     * Whether the speaker plays on from before the app was closed: then that stays, and what follows it is
     * made by [queue].
     */
    private fun takeUp(queue: SpeakerQueue): Boolean {
        if (this.queue != null || remote.mediaItemCount == 0) return false
        val playing = (0 until remote.mediaItemCount).map { index ->
            val id = QueueItemId.parse(remote.getMediaItemAt(index).mediaId)
            queue.plan(id?.surah ?: return false).find { it.id == id }?.let { SpeakerItem(it) } ?: return false
        }
        given.clear()
        given += playing
        replaceRest(queue)
        publish()
        return true
    }

    /** Gives the speaker [queue] from [item] on, [positionMs] into it. */
    private fun start(queue: SpeakerQueue, item: SpeakerItem, positionMs: Long, playWhenReady: Boolean) {
        this.queue = queue
        given.clear()
        given += item
        given += queue.after(item, AHEAD)
        _error.value = null
        remote.setMediaItems(given.map(::mediaItem), 0, positionMs)
        remote.setPlaybackSpeed(speed.factor)
        remote.playWhenReady = playWhenReady
        remote.prepare()
        publish()
    }

    private fun mediaItem(item: SpeakerItem): MediaItem =
        QuranMediaItems.item(surahs.getValue(item.entry.id.surah), item.entry)
            .buildUpon().setMimeType(MimeTypes.AUDIO_MPEG).build()

    private fun currentItem(): SpeakerItem? =
        given.getOrNull(remote.currentMediaItemIndex)?.takeIf { remote.mediaItemCount > 0 }

    private fun topUp() {
        val queue = queue ?: return
        if (currentItem() == null || given.size - remote.currentMediaItemIndex > AHEAD / 2) return
        val more = queue.after(given.last(), AHEAD)
        if (more.isEmpty()) return
        given += more
        remote.addMediaItems(more.map(::mediaItem))
    }

    /** What is playing plays on; after it comes what [changed] says. */
    private fun replaceRest(changed: SpeakerQueue) {
        queue = changed
        val current = currentItem() ?: return
        val from = remote.currentMediaItemIndex + 1
        val rest = changed.after(current, AHEAD)
        if (rest == given.drop(from).take(AHEAD)) return
        if (from < given.size) remote.removeMediaItems(from, given.size)
        given.subList(from, given.size).clear()
        given += rest
        if (rest.isNotEmpty()) remote.addMediaItems(rest.map(::mediaItem))
        publish()
    }

    override fun retry() {
        if (_error.value != null) restart(playWhenReady = true)
    }

    /** The current file again, from where it is (its start, once it has ended). */
    private fun restart(playWhenReady: Boolean) {
        val queue = queue ?: return
        val item = currentItem() ?: given.lastOrNull() ?: return
        val position = if (remote.playbackState == Player.STATE_ENDED) 0 else remote.currentPosition
        start(queue, item, position, playWhenReady)
    }

    override fun togglePlayPause() {
        when {
            remote.playbackState == Player.STATE_IDLE || remote.playbackState == Player.STATE_ENDED -> restart(true)
            remote.playWhenReady -> remote.pause()
            else -> remote.play()
        }
    }

    override fun nextAyah() = moveByAyah { ids, index -> QueuePlan.nextAyahIndex(ids, index) }

    override fun previousAyah() =
        moveByAyah { ids, index -> QueuePlan.previousAyahIndex(ids, index, remote.currentPosition) }

    private fun moveByAyah(target: (List<QueueItemId>, Int) -> Int?) {
        val queue = queue ?: return
        val current = currentItem() ?: return
        val ids = queue.plan(current.entry.id.surah).map { it.id }
        target(ids, ids.indexOf(current.entry.id))?.let { moveTo(queue, current, it, 0) }
    }

    override fun seekTo(surahPositionMs: Long) {
        val queue = queue ?: return
        val current = currentItem() ?: return
        scope.launch {
            val point = timelineOf(queue, current.entry.id.surah)?.locate(surahPositionMs) ?: return@launch
            moveTo(queue, current, point.index, point.positionInItemMs)
        }
    }

    /** Moves within the surah of [current], as the listener asked: the repeat follows its rules for that. */
    private fun moveTo(queue: SpeakerQueue, current: SpeakerItem, index: Int, positionMs: Long) {
        val entry = queue.plan(current.entry.id.surah)[index]
        if (entry == current.entry) {
            remote.seekTo(positionMs)
            return
        }
        val (repeat, round) = RepeatPolicy.onManualMove(queue.repeat, current.round, entry.id.ayah)
        val moved = SpeakerItem(entry, round, current.playedOn)
        start(queue.copy(repeat = repeat), moved, positionMs, remote.playWhenReady)
    }

    override fun setRepeat(repeat: RepeatSetting) {
        val changed = queue?.copy(repeat = repeat) ?: return
        val current = currentItem() ?: return
        val id = current.entry.id
        val entry = RepeatPolicy.entryAyah(repeat, id.ayah)
        if (entry != null) {
            start(changed, changed.at(id.surah, entry), 0, remote.playWhenReady)
        } else {
            // The count begins with this playing of the ayah.
            given[remote.currentMediaItemIndex] = current.copy(round = RepeatProgress())
            replaceRest(changed)
        }
    }

    override fun setSpeed(speed: PlaybackSpeed) {
        this.speed = speed
        remote.setPlaybackSpeed(speed.factor)
        publish()
        scope.launch { settings.setPlaybackSpeed(speed) }
    }

    /** A speaker isn't faded out: its volume is the room's, and would stay down. */
    override fun setSleepTimer(option: SleepOption?) {
        sleepTicker?.cancel()
        val timer = option?.let { SleepTimer(it, clock()) }
        sleep = timer
        _sleepTimer.value = timer?.status(clock()) ?: SleepTimerStatus.Off
        queue?.let { replaceRest(it.copy(sleep = option)) }
        if (option !is SleepOption.Minutes || timer == null) return
        sleepTicker = scope.launch {
            while (!timer.isDue(clock())) {
                _sleepTimer.value = timer.status(clock())
                delay(SLEEP_TICK_MS)
            }
            remote.pause()
            setSleepTimer(null)
        }
    }

    override fun stop() {
        loading?.cancel()
        asked = null
        setSleepTimer(null)
        queue = null
        given.clear()
        remote.stop()
        remote.clearMediaItems()
        _error.value = null
        _nowPlaying.value = null
    }

    override fun restoreLast(playWhenReady: Boolean) {
        if (_nowPlaying.value != null) return
        if (loading?.isActive == true && !(playWhenReady && restoresPaused)) return
        loading?.cancel()
        restoresPaused = !playWhenReady
        loading = scope.launch {
            val (ref, mode) = settings.lastPosition.first() ?: return@launch
            begin(ref.surah, ref.ayah, mode, RepeatSetting.Off, RepeatProgress(), null, true, playWhenReady)
        }
    }

    override val progress: Flow<PlaybackProgress> = flow {
        var line: Pair<Any, SurahTimeline?>? = null
        while (true) {
            val queue = queue
            val id = currentItem()?.entry?.id
            if (queue != null && id != null) {
                val key = queue.copy(repeat = RepeatSetting.Off, sleep = null) to id.surah
                val timeline =
                    line?.takeIf { it.first == key }?.second ?: timelineOf(queue, id.surah).also { line = key to it }
                val index = queue.plan(id.surah).indexOfFirst { it.id == id }
                val inItem = remote.currentPosition.coerceAtLeast(0)
                emit(PlaybackProgress(inItem, timeline?.positionOf(index, inItem) ?: 0, timeline?.durationMs ?: 0))
            }
            delay(PROGRESS_TICK_MS)
        }
    }.distinctUntilChanged()

    private suspend fun timelineOf(queue: SpeakerQueue, surah: Int): SurahTimeline? =
        SurahTimeline(queue.plan(surah).map { timings.durationMs(it.file.id) ?: return null })

    private fun publish() {
        val queue = queue ?: return
        val item = currentItem() ?: return
        val id = item.entry.id
        val ended = remote.playbackState == Player.STATE_ENDED
        if (ended && queue.sleep == SleepOption.EndOfSurah) {
            sleep = null
            _sleepTimer.value = SleepTimerStatus.Off
        }
        _nowPlaying.value = NowPlaying(
            surah = id.surah,
            ayah = id.ayah,
            track = id.track,
            mode = queue.mode,
            isPlaying = remote.isPlaying,
            isBuffering = remote.playWhenReady && remote.playbackState == Player.STATE_BUFFERING,
            speed = speed,
            repeat = queue.repeat,
            voices = queue.voices,
            ended = ended,
            endedForSleep = ended && queue.sleep == SleepOption.EndOfSurah,
            isPassage = queue.passage != null,
            playedOn = item.playedOn,
        )
        save(AyahRef(id.surah, id.ayah.coerceAtLeast(1)), queue.mode)
    }

    private fun save(ref: AyahRef, mode: RecitationMode) {
        if (!remember || ref == saved) return
        saved = ref
        scope.launch { settings.saveLastPosition(LastPosition(ref, mode)) }
    }

    private companion object {
        /** How many files the speaker is given beyond the one playing: its messages hold a few dozen. */
        const val AHEAD = 20
        const val SLEEP_TICK_MS = 1_000L
        const val PROGRESS_TICK_MS = 500L
    }
}
