package dev.sadakat.qiraat.shared.app

import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.player.SleepTimerStatus
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Asks for a store rating at the one good moment: a surah has just been heard to its end with the app
 * open, and nothing plays now. When the next surah began by itself, that moment is the listener's next
 * pause. A passage in Reels, a surah that ended with the app away, and one the sleep timer stopped don't
 * count, nor does a stop for an error.
 * [RatingMemory][dev.sadakat.qiraat.core.domain.rating.RatingMemory] says how often.
 */
internal class RatingPrompt(
    private val player: QuranPlayer,
    private val settings: QuranSettings,
    private val now: () -> Long,
    private val ask: () -> Unit,
) {
    /** Runs while the app is open, and starts over each time it is opened. */
    suspend fun watch(): Unit = coroutineScope {
        settings.updateRatingMemory { it.used(now()) }
        val listening = Listening()
        // The timer is off again by the time it has stopped the player, so that it was on is remembered.
        launch { player.sleepTimer.collect { if (it != SleepTimerStatus.Off) listening.fallingAsleep = true } }
        player.nowPlaying.map { it?.moment() }.distinctUntilChanged().collectLatest { playing ->
            val finished = listening.moved(playing, timerOn = player.sleepTimer.value != SleepTimerStatus.Off)
            if (finished) {
                // The recitation's last word rests first; whatever plays next cancels the question.
                delay(REST_MS)
                if (player.error.value == null && settings.ratingMemory.first().mayAsk(now())) {
                    settings.updateRatingMemory { it.asked(now()) }
                    ask()
                }
            }
        }
    }

    /** What has been heard since the app was opened. */
    private class Listening {
        var fallingAsleep = false
        private var heard = false

        /** A surah was heard to its end and the next one followed it: the question waits for a pause. */
        private var due = false
        private var lastSurah: Int? = null

        /** Follows the player to [playing]; true when that is the good moment. */
        fun moved(playing: Moment?, timerOn: Boolean): Boolean {
            if (heard && playing?.playedOn == true && playing.surah != lastSurah) due = true
            lastSurah = playing?.surah
            val finished = playing?.atRest == true && !fallingAsleep && (due || (heard && playing.ended))
            heard = playing != null && !playing.ended && (heard || playing.isPlaying)
            if (playing?.isPlaying != true) {
                due = false
                fallingAsleep = timerOn
            }
            return finished
        }
    }

    /**
     * What of [NowPlaying] matters here. An iPhone reports the end twice, first as if it still played:
     * told apart, the second would cancel the question the first one began.
     */
    private data class Moment(
        val surah: Int,
        /** Playing, or about to: waiting for the network is no pause. */
        val isPlaying: Boolean,
        val ended: Boolean,
        val isPassage: Boolean,
        val playedOn: Boolean,
    ) {
        val atRest: Boolean get() = !isPlaying && !isPassage
    }

    private fun NowPlaying.moment() = Moment(surah, (isPlaying || isBuffering) && !ended, ended, isPassage, playedOn)

    companion object {
        const val REST_MS = 2_000L
    }
}
