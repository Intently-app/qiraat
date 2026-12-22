package dev.sadakat.qiraat.shared.presentation.khatm

import app.cash.turbine.test
import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.core.domain.khatm.KhatmListening
import dev.sadakat.qiraat.core.domain.khatm.KhatmTracker
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.testing.FakeAudioTimings
import dev.sadakat.qiraat.core.testing.FakeListeningHistory
import dev.sadakat.qiraat.core.testing.FakeQuranPlayer
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.FakeQuranText
import dev.sadakat.qiraat.core.testing.MainDispatcherRule
import dev.sadakat.qiraat.core.testing.awaitWhere
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.coroutines.EmptyCoroutineContext

class KhatmViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settings = FakeQuranSettings(mode = RecitationMode.ARABIC_ENGLISH)
    private val history = FakeListeningHistory()
    private val player = FakeQuranPlayer()
    private var today = 20_000L
    private var now = 1_000L

    /** Every recording takes half a minute, so an ayah with its translation takes one. */
    private fun TestScope.viewModel() = KhatmViewModel(
        settings,
        KhatmTracker(
            settings,
            history,
            FakeAudioTimings(defaultDurationMs = 30_000),
            today = { today },
            background = EmptyCoroutineContext,
        ),
        FakeQuranText(),
        player,
        KhatmListening(player, backgroundScope),
        now = { now },
        background = EmptyCoroutineContext,
    )

    private suspend fun hear(surah: Int, ayahs: IntRange) = ayahs.forEach {
        history.recordHeard(AyahRef(surah, it), atMs = now)
    }

    @Test
    fun `there is no plan at first, and a new one has today's share`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            assertFalse(awaitWhere { !it.isLoading }.hasPlan)

            viewModel.save(KhatmGoal.Surahs(setOf(112, 113, 114)), days = 3)
            val state = awaitWhere { it.hasPlan }
            assertEquals(AyahRef(112, 1), state.status?.first)
            assertEquals(AyahRef(113, 1), state.status?.last)
            assertEquals(5 * 60_000L, state.status?.portionLeftMs)
            assertEquals(1, state.status?.day)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `midnight brings the next share, and it is remembered`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            viewModel.save(KhatmGoal.Surahs(setOf(112, 113, 114)), days = 3)
            awaitWhere { it.hasPlan }
            hear(112, 1..4)
            hear(113, 1..1)
            assertTrue(awaitWhere { it.status?.isPortionHeard == true }.status!!.goalHeard < 1f)

            today++
            val state = awaitWhere { it.status?.day == 2 }
            assertEquals(AyahRef(113, 2), state.status?.first)
            assertEquals(today, settings.khatmPlan.first()?.portion?.day)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `its button plays the share, pauses it, and takes over from anything else`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            viewModel.save(KhatmGoal.Surahs(setOf(112, 113)), days = 1)
            awaitWhere { it.hasPlan }

            viewModel.playPause()
            assertTrue(awaitWhere { it.isPlaying }.isPlaying)
            assertEquals(0, player.playPassageCalls.single().fromAyah)

            // Heard already, while its translation is still playing: it goes on playing.
            hear(112, 1..1)
            assertTrue(awaitWhere { (it.status?.portionHeard ?: 0f) > 0f }.isPlaying)

            viewModel.playPause()
            assertFalse(awaitWhere { !it.isPlaying }.isPlaying)
            assertEquals(1, player.playPassageCalls.size)

            player.play(36, 1, RecitationMode.ARABIC_ENGLISH)
            viewModel.playPause()
            awaitWhere { it.isPlaying }
            assertEquals(2, player.playPassageCalls.last().fromAyah)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a surah between the plan's surahs is not its portion`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            viewModel.save(KhatmGoal.Surahs(setOf(1, 114)), days = 1)
            awaitWhere { it.hasPlan }
            player.play(36, 1, RecitationMode.ARABIC_ENGLISH)
            player.togglePlayPause()

            viewModel.playPause()

            assertEquals(1, awaitWhere { it.isPlaying }.status?.first?.surah)
            assertEquals(1, player.playPassageCalls.single().surah)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `paused overnight, the next day's portion is played, not the rest of the last`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            viewModel.save(KhatmGoal.Surahs(setOf(2)), days = 2)
            awaitWhere { it.hasPlan }
            viewModel.playPause()
            awaitWhere { it.isPlaying }
            hear(2, 1..10)
            viewModel.playPause()
            awaitWhere { !it.isPlaying && it.status?.left?.first()?.from == 11 }

            today++
            awaitWhere { it.status?.day == 2 }
            viewModel.playPause()
            awaitWhere { it.isPlaying }

            assertEquals(286, player.playPassageCalls.last().toAyah)
            assertEquals(11, player.playPassageCalls.last().fromAyah)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `heard to its end it can be begun again, and ended`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            val goal = KhatmGoal.Surahs(setOf(112))
            viewModel.save(goal, days = 1)
            awaitWhere { it.hasPlan }
            hear(112, 1..4)
            awaitWhere { it.status?.isGoalHeard == true }

            viewModel.save(goal, days = 2)
            assertEquals(0f, awaitWhere { it.status?.isGoalHeard == false }.status!!.goalHeard)

            viewModel.end()
            awaitWhere { !it.hasPlan }
            assertNull(settings.khatmPlan.first())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `forgetting the history starts the hearing over`() = runTest {
        hear(112, 1..4)
        val viewModel = viewModel()
        viewModel.uiState.test {
            viewModel.save(KhatmGoal.Surahs(setOf(112)), days = 1)
            awaitWhere { it.hasPlan }
            hear(112, 1..2)
            awaitWhere { it.status?.goalHeard == 0.5f }

            history.reset(atMs = 5_000)
            awaitWhere { it.status?.goalHeard == 0f }
            now = 6_000
            hear(112, 1..1)
            awaitWhere { it.status?.goalHeard == 0.25f }
            cancelAndIgnoreRemainingEvents()
        }
    }
}
