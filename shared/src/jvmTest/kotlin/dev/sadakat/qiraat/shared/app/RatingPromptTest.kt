package dev.sadakat.qiraat.shared.app

import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.player.PlaybackError
import dev.sadakat.qiraat.core.domain.player.SleepOption
import dev.sadakat.qiraat.core.domain.rating.RatingMemory
import dev.sadakat.qiraat.core.testing.FakeQuranPlayer
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RatingPromptTest {

    private val player = FakeQuranPlayer()
    private val settings = FakeQuranSettings()
    private var now = 10 * DAY_MS
    private var asked = 0

    /** The app opens, on the third day by default, and does [use]. */
    private fun TestScope.open(memory: RatingMemory = SECOND_DAY, use: TestScope.() -> Unit) {
        settings.ratingMemory.value = memory
        val watching: Job = launch { RatingPrompt(player, settings, { now }, { asked++ }).watch() }
        runCurrent()
        use()
        advanceTimeBy(RatingPrompt.REST_MS + 1)
        runCurrent()
        watching.cancel()
    }

    private fun TestScope.play(surah: Int = 112) {
        player.play(surah, 1, RecitationMode.ARABIC_ONLY)
        runCurrent()
    }

    private fun TestScope.finish() {
        player.finishPassage(lastAyah = 4)
        runCurrent()
    }

    @Test
    fun `a surah heard to its end on the third day asks, once`() = runTest {
        open {
            play()
            finish()
            assertEquals("not before the recitation has rested", 0, asked)
        }
        assertEquals(1, asked)
        assertEquals(now, settings.ratingMemory.value.lastAskedAtMs)

        open(settings.ratingMemory.value) {
            play()
            finish()
        }
        assertEquals(1, asked)
    }

    @Test
    fun `an end told in two steps, as an iPhone does, asks once`() = runTest {
        open {
            play()
            player.nowPlaying.value = player.nowPlaying.value?.copy(ayah = 4, ended = true, isPlaying = true)
            runCurrent()
            finish()
        }
        assertEquals(1, asked)
    }

    @Test
    fun `not before the third day`() = runTest {
        open(RatingMemory(daysUsed = 1, lastDayAtMs = 0)) {
            play()
            finish()
        }
        assertEquals(0, asked)
        assertEquals(2, settings.ratingMemory.value.daysUsed)
    }

    @Test
    fun `not when something plays again at once`() = runTest {
        open {
            play()
            finish()
            play(surah = 113)
        }
        assertEquals(0, asked)
    }

    @Test
    fun `not for a passage in Reels, nor for stopping or pausing`() = runTest {
        open {
            player.playPassage(112, 1, 4, RecitationMode.ARABIC_ONLY)
            runCurrent()
            finish()
            advanceTimeBy(RatingPrompt.REST_MS + 1)
            play()
            player.togglePlayPause()
            advanceTimeBy(RatingPrompt.REST_MS + 1)
            player.stop()
        }
        assertEquals(0, asked)
    }

    @Test
    fun `not when the sleep timer ended it, but after a later surah`() = runTest {
        open {
            play()
            player.setSleepTimer(SleepOption.EndOfSurah)
            runCurrent()
            player.setSleepTimer(null)
            finish()
            advanceTimeBy(RatingPrompt.REST_MS + 1)
            assertEquals(0, asked)

            play()
            finish()
        }
        assertEquals(1, asked)
    }

    @Test
    fun `not for a surah that ended while the app was away`() = runTest {
        play()
        finish()
        open {}
        assertEquals(0, asked)
    }

    @Test
    fun `a surah the next one followed asks at the listener's next pause`() = runTest {
        open {
            play()
            player.playOn()
            runCurrent()
            advanceTimeBy(RatingPrompt.REST_MS + 1)
            assertEquals("not during recitation", 0, asked)
            player.togglePlayPause()
            runCurrent()
        }
        assertEquals(1, asked)
    }

    @Test
    fun `not when the listener resumes at once, waits for the network, or it failed`() = runTest {
        open {
            play()
            player.playOn()
            runCurrent()
            player.togglePlayPause()
            runCurrent()
            player.togglePlayPause()
        }
        open {
            play()
            player.playOn()
            runCurrent()
            player.nowPlaying.value = player.nowPlaying.value?.copy(isPlaying = false, isBuffering = true)
        }
        open {
            play()
            player.playOn()
            runCurrent()
            player.error.value = PlaybackError.NETWORK
            player.togglePlayPause()
        }
        assertEquals(0, asked)
    }

    @Test
    fun `an end-of-surah timer is remembered through a pause`() = runTest {
        open {
            play()
            player.setSleepTimer(SleepOption.EndOfSurah)
            runCurrent()
            player.togglePlayPause()
            runCurrent()
            player.togglePlayPause()
            runCurrent()
            player.setSleepTimer(null)
            finish()
        }
        assertEquals(0, asked)
    }

    @Test
    fun `not when the sleep timer stops a later surah`() = runTest {
        open {
            play()
            player.setSleepTimer(SleepOption.Minutes(15))
            player.playOn()
            runCurrent()
            player.togglePlayPause()
            player.setSleepTimer(null)
        }
        assertEquals(0, asked)
    }

    private companion object {
        const val DAY_MS = 86_400_000L
        val SECOND_DAY = RatingMemory(daysUsed = 2, lastDayAtMs = 0)
    }
}
