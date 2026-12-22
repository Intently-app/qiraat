package dev.sadakat.qiraat.core.domain.khatm

import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Plays a day's share, one surah after the other: the player's queue is one surah, so the next piece is
 * queued as the last one ends. Playing anything else,
 * stopping, or falling asleep to the sleep timer ends it. [scope] outlives the screens,
 * so that it goes on with the app in the background.
 */
class KhatmListening(private val player: QuranPlayer, private val scope: CoroutineScope) {

    private var listening: Job? = null

    /** Where what it plays, or played last, ends. */
    private var end: KhatmPiece? = null

    /** Plays [pieces] in [mode], from the first. */
    fun play(pieces: List<KhatmPiece>, mode: RecitationMode) {
        listening?.cancel()
        end = pieces.lastOrNull()
        listening = scope.launch {
            for (piece in pieces) if (!hear(piece, mode)) break
        }
    }

    /**
     * Goes on with the paused share of [status], or plays what is left of it. A share of an earlier day
     * that was paused overnight ends elsewhere, so it is not gone on with.
     */
    fun resumeOrPlay(status: KhatmStatus, mode: RecitationMode) {
        val playing = player.nowPlaying.value
        val isTodays = listening?.isActive == true && end?.let { it.surah to it.to } ==
            status.portion.lastOrNull()?.let { it.surah to it.to }
        when {
            playing == null || playing.ended || !isTodays || !status.holds(playing.surah, playing.ayah) ->
                play(status.left, mode)

            !playing.isPlaying -> player.togglePlayPause()
        }
    }

    /** Plays [piece]; whether it was heard to its end. */
    private suspend fun hear(piece: KhatmPiece, mode: RecitationMode): Boolean {
        player.playPassage(piece.surah, piece.from, piece.to, mode, remember = true)
        // The queue lands a moment later; until then the player still shows what was there before.
        withTimeoutOrNull(QUEUE_MS) { player.nowPlaying.first { it.isAt(piece) && it?.ended == false } } ?: return false
        val after = player.nowPlaying.first { !it.isAt(piece) || it?.ended == true }
        return after.isAt(piece) && after?.ayah == piece.to && !after.endedForSleep
    }

    private fun NowPlaying?.isAt(piece: KhatmPiece) =
        this != null && surah == piece.surah && ayah in piece.from..piece.to

    private companion object {
        const val QUEUE_MS = 10_000L
    }
}
