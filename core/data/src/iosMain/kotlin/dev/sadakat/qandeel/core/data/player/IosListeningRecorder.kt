package dev.sadakat.qandeel.core.data.player

import dev.sadakat.qandeel.core.domain.audio.QueueItemId
import dev.sadakat.qandeel.core.domain.model.AyahRef
import dev.sadakat.qandeel.core.domain.player.ListenTracker
import dev.sadakat.qandeel.core.domain.repository.ListeningHistory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Writes what is heard on the AVPlayer-backed player into [history]: each ayah whose Arabic plays
 * to its end (the rules are [ListenTracker]'s), and the time spent listening to each surah.
 *
 * [AvQuranPlayer] reports the same events Android's [ListeningRecorder] folds out of its
 * Player.Listener: item starts (a new queue, or a move onto another item), seeks within an item,
 * an item that plays to its end, and playing that starts and stops. [clock] is monotonic
 * (listening time), [wallClock] the epoch (when heard).
 */
internal class IosListeningRecorder(
    private val history: ListeningHistory,
    private val scope: CoroutineScope,
    private val clock: () -> Long,
    private val wallClock: () -> Long,
) {

    private val tracker = ListenTracker()

    /** When the current stretch of listening began on [clock], and in which surah; null while silent. */
    private var listeningSince: Long? = null
    private var listeningSurah: Int? = null

    /** A new queue (or the first item of one) became current, [positionMs] into it. */
    fun queueStarted(id: QueueItemId?, positionMs: Long) {
        tracker.start(id, positionMs)
        // Save listening time per ayah, so little is lost if the process dies mid-surah.
        if (listeningSince != null) restartListening(stillPlaying = false)
    }

    /** The current item was sought from [fromMs] to [toMs]. */
    fun soughtWithin(fromMs: Long, toMs: Long) {
        tracker.seek(fromMs, toMs)
    }

    /**
     * Playback moved onto another item, [positionMs] into it; the old one is simply left. A
     * stretch of listening ends with the move (its time belongs to the surah it was in) — and a
     * new one starts right away when playback is running on ([stillPlaying], as the player's
     * `isPlaying || crossingBoundary`, which stays true across an item end's hop).
     */
    fun movedTo(id: QueueItemId?, positionMs: Long, stillPlaying: Boolean) {
        tracker.start(id, positionMs)
        if (listeningSince != null) restartListening(stillPlaying)
    }

    /** The current item played to its end (the queue may still move on from it, or jump back). */
    fun itemEnded() {
        record(tracker.finishCurrent())
    }

    /** Whether playback is running changed; stops add the listening time of the stretch that ended. */
    fun playingChanged(isPlaying: Boolean) {
        if (isPlaying) {
            startListening()
        } else {
            flushListening()
        }
    }

    private fun startListening() {
        listeningSince = clock()
        listeningSurah = currentSurah
    }

    private fun restartListening(stillPlaying: Boolean) {
        flushListening()
        if (stillPlaying) startListening()
    }

    /** Adds the time listened since [listeningSince] to its surah. */
    private fun flushListening() {
        val since = listeningSince ?: return
        val surah = listeningSurah
        listeningSince = null
        listeningSurah = null
        val ms = clock() - since
        if (surah != null && ms > 0) scope.launch { history.addListeningTime(surah, ms) }
    }

    /** The surah of the item currently tracked (the player sets it with each item change). */
    var currentSurah: Int? = null

    private fun record(heard: AyahRef?) {
        heard ?: return
        val at = wallClock()
        scope.launch { history.recordHeard(heard, at) }
    }
}
