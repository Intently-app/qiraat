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
 * open, and nothing has played since. A passage in Reels, a surah that ended with the app away, and one
 * the sleep timer stopped don't count. [RatingMemory][dev.sadakat.qiraat.core.domain.rating.RatingMemory]
 * says how often.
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
        var heard = false
        // The timer is off again by the time it has stopped the player, so that it was on is remembered.
        var fallingAsleep = false
        launch { player.sleepTimer.collect { if (it != SleepTimerStatus.Off) fallingAsleep = true } }
        player.nowPlaying.map { it?.moment() }.distinctUntilChanged().collectLatest { playing ->
            val finished = heard && playing != null && playing.ended && !playing.isPassage && !fallingAsleep
            heard = when {
                playing == null || playing.ended -> {
                    fallingAsleep = false
                    false
                }

                else -> heard || playing.isPlaying
            }
            if (finished) {
                // The recitation's last word rests first; whatever plays next cancels the question.
                delay(REST_MS)
                if (settings.ratingMemory.first().mayAsk(now())) {
                    settings.updateRatingMemory { it.asked(now()) }
                    ask()
                }
            }
        }
    }

    /**
     * What of [NowPlaying] matters here. An iPhone reports the end twice, first as if it still played:
     * told apart, the second would cancel the question the first one began.
     */
    private data class Moment(val surah: Int, val isPlaying: Boolean, val ended: Boolean, val isPassage: Boolean)

    private fun NowPlaying.moment() = Moment(surah, isPlaying && !ended, ended, isPassage)

    companion object {
        const val REST_MS = 2_000L
    }
}
