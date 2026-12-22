package dev.sadakat.qiraat.shared.app

import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.player.SleepTimerStatus
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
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
        player.nowPlaying.collectLatest { playing ->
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

    companion object {
        const val REST_MS = 2_000L
    }
}
