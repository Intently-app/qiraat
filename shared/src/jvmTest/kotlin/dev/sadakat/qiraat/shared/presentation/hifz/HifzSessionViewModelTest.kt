package dev.sadakat.qiraat.shared.presentation.hifz

import androidx.lifecycle.ViewModelStore
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import dev.sadakat.qiraat.core.domain.hifz.HifzMark
import dev.sadakat.qiraat.core.domain.hifz.HifzPlan
import dev.sadakat.qiraat.core.domain.hifz.HifzRecord
import dev.sadakat.qiraat.core.domain.hifz.HifzTracker
import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.testing.FakeQuranPlayer
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.FakeQuranText
import dev.sadakat.qiraat.core.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.coroutines.EmptyCoroutineContext

class HifzSessionViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settings = FakeQuranSettings()
    private val player = FakeQuranPlayer()

    /** Two new ayahs of Al-Baqara a day, the first heard yesterday and due. */
    private val due = QuranMeta.globalAyah(2, 1)

    private fun plan(records: Map<Int, HifzRecord> = mapOf(due to HifzRecord(due, 0, TODAY - 1, TODAY - 1, TODAY))) {
        settings.hifzPlan.value =
            HifzPlan(KhatmGoal.Surahs(setOf(2)), newPerDay = 2, repeats = 5, lastSurahFirst = false, records = records)
    }

    private fun viewModel() = HifzSessionViewModel(
        HifzTracker(settings, today = { TODAY }, background = EmptyCoroutineContext),
        FakeQuranText(),
        settings,
        player,
    )

    private suspend fun ReceiveTurbine<HifzSessionUiState>.awaitWhere(
        condition: (HifzSessionUiState) -> Boolean,
    ): HifzSessionUiState {
        while (true) awaitItem().let { if (condition(it)) return it }
    }

    @Test
    fun `revision comes first, recited before it is heard`() = runTest {
        plan()
        viewModel().uiState.test {
            val state = awaitWhere { it.ayah != null }
            assertEquals(AyahRef(2, 1), state.ayah?.ref)
            assertEquals(HifzKind.REVIEW, state.ayah?.kind)
            assertEquals(HifzPhase.RECITE, state.phase)
            assertEquals(3, state.count)
            assertNull(state.ayah?.before)
            assertTrue(player.playPassageCalls.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a new ayah is heard its number of times, hidden, shown and marked`() = runTest {
        plan(records = emptyMap())
        val viewModel = viewModel()
        viewModel.uiState.test {
            val heard = awaitWhere { it.isPlaying }
            assertEquals(HifzPhase.LISTEN, heard.phase)
            with(player.playPassageCalls.single()) {
                assertEquals(listOf(2, 1, 1), listOf(surah, fromAyah, toAyah))
                assertEquals(5, times)
                assertEquals(RecitationMode.ARABIC_ONLY, mode)
                assertFalse("the listener's own place stays", remember)
            }

            viewModel.hide()
            assertFalse(awaitWhere { it.phase == HifzPhase.RECITE && !it.isPlaying }.hinted)
            viewModel.hint()
            assertTrue(awaitItem().hinted)
            viewModel.show()
            awaitWhere { it.phase == HifzPhase.CHECK }
            viewModel.mark(HifzMark.SOLID)
            val next = awaitWhere { it.ayah?.ref == AyahRef(2, 2) && it.isPlaying }
            assertEquals(1, next.learned)
            assertEquals(2, next.number)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(TODAY + 1, settings.hifzPlan.value!!.records.getValue(due).dueDay)
    }

    @Test
    fun `a shaky ayah comes once more at the end, as practice, and then the day is done`() = runTest {
        plan(records = mapOf(due to HifzRecord(due, 3, TODAY - 9, TODAY - 9, TODAY)))
        settings.hifzPlan.value = settings.hifzPlan.value!!.copy(newPerDay = 1)
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.ayah?.kind == HifzKind.REVIEW }
            viewModel.show()
            viewModel.mark(HifzMark.SHAKY)
            viewModel.mark(HifzMark.SHAKY) // a second tap, between two ayahs
            awaitWhere { it.ayah?.kind == HifzKind.NEW }
            viewModel.show()
            viewModel.mark(HifzMark.SOLID)
            val again = awaitWhere { it.ayah?.kind == HifzKind.AGAIN }
            assertEquals(3, again.count)
            assertEquals(AyahRef(2, 1), again.ayah?.ref)
            viewModel.show()
            viewModel.mark(HifzMark.SOLID)
            val done = awaitWhere { it.isDone }
            assertEquals(1 to 1, done.learned to done.reviewed)
            cancelAndIgnoreRemainingEvents()
        }
        val record = settings.hifzPlan.value!!.records.getValue(due)
        assertEquals(1 to TODAY + 1, record.step to record.dueDay)
    }

    @Test
    fun `the listener's own recitation waits while they recite from memory`() = runTest {
        plan()
        player.play(36, 5, RecitationMode.ARABIC_ONLY)
        viewModel().uiState.test {
            awaitWhere { it.phase == HifzPhase.RECITE && it.ayah != null }
            assertEquals(36 to false, player.nowPlaying.value?.run { surah to isPlaying })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an ayah still loading does not begin once its words are hidden`() = runTest {
        plan(records = emptyMap())
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.isPlaying }
            player.nowPlaying.value = player.nowPlaying.value?.copy(isPlaying = false, isBuffering = true)
            viewModel.hide()
            assertEquals(false, player.nowPlaying.value?.isActive)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an ayah asked for once more after its end ends with its words too`() = runTest {
        plan(records = emptyMap())
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.isPlaying }
            player.nowPlaying.value = player.nowPlaying.value?.copy(isPlaying = false, ended = true)
            player.isSlow = true
            viewModel.playPause()
            assertEquals(2, player.playPassageCalls.size)

            viewModel.hide()

            assertEquals(1 to 1, player.stopCalls to player.restoreCalls)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an ayah still being prepared ends with its words, and with the screen`() = runTest {
        plan(records = emptyMap())
        player.isSlow = true
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.ayah != null }
            viewModel.hide()
            assertEquals(1 to 1, player.stopCalls to player.restoreCalls)
            viewModel.listenAgain()
            cancelAndIgnoreRemainingEvents()
        }

        ViewModelStore().apply { put("session", viewModel) }.clear()

        assertEquals(2 to 2, player.stopCalls to player.restoreCalls)
    }

    @Test
    fun `an ayah being revised is heard once, as the screen says`() = runTest {
        plan()
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.ayah?.kind == HifzKind.REVIEW }
            viewModel.listenAgain()
            assertEquals(1, awaitWhere { it.isPlaying }.repeats)
            assertEquals(1, player.playPassageCalls.single().times)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `to check, an ayah plays once, also when its listening was cut short`() = runTest {
        plan(records = emptyMap())
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.isPlaying }
            viewModel.hide()
            viewModel.show()
            awaitWhere { it.phase == HifzPhase.CHECK && !it.isPlaying }
            viewModel.playPause()
            awaitWhere { it.isPlaying }
            assertEquals(listOf(5, 1), player.playPassageCalls.map { it.times })
            viewModel.playPause()
            viewModel.playPause()
            assertEquals("paused, then on again", 2, player.playPassageCalls.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `without a plan, or with the day done, there is nothing to do`() = runTest {
        viewModel().uiState.test {
            assertTrue(awaitWhere { !it.isLoading }.isDone)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private companion object {
        const val TODAY = 20_000L
    }
}
