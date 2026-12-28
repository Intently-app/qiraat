package dev.sadakat.qiraat.wear.presentation.revision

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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.coroutines.EmptyCoroutineContext

class RevisionViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settings = FakeQuranSettings()
    private val player = FakeQuranPlayer()
    private val first = QuranMeta.globalAyah(2, 1)

    private fun viewModel(due: Int = 2): RevisionViewModel {
        val records = List(due) { HifzRecord(first + it, 2, TODAY - 7, TODAY - 7, TODAY) }.associateBy { it.ayah }
        settings.hifzPlan.value = HifzPlan(KhatmGoal.Surahs(setOf(2)), 1, 5, lastSurahFirst = false, records)
        return RevisionViewModel(HifzTracker(settings, { TODAY }, EmptyCoroutineContext), FakeQuranText(), player)
    }

    private suspend fun ReceiveTurbine<RevisionUiState>.awaitWhere(
        condition: (RevisionUiState) -> Boolean,
    ): RevisionUiState {
        while (true) awaitItem().let { if (condition(it)) return it }
    }

    @Test
    fun `an ayah is recited hidden, shown, heard and marked, a shaky one once more`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            val hidden = awaitWhere { it.ayah != null }
            assertEquals(AyahRef(2, 1), hidden.ayah?.ref)
            assertFalse(hidden.shown)
            viewModel.mark(HifzMark.SOLID) // not shown yet: marks nothing

            viewModel.show()
            awaitWhere { it.shown }
            viewModel.playPause()
            awaitWhere { it.isPlaying }
            assertFalse(player.playPassageCalls.single().remember)
            viewModel.mark(HifzMark.SHAKY)
            assertEquals(1, player.restoreCalls)

            val second = awaitWhere { it.ayah?.ref == AyahRef(2, 2) }
            assertEquals(2 to 3, second.number to second.count)
            viewModel.show()
            viewModel.mark(HifzMark.SOLID)
            awaitWhere { it.ayah?.ref == AyahRef(2, 1) }
            viewModel.show()
            viewModel.mark(HifzMark.SOLID)
            assertTrue(awaitWhere { it.loaded && it.ayah == null }.newWaiting)
            cancelAndIgnoreRemainingEvents()
        }
        val records = settings.hifzPlan.value!!.records
        assertEquals("practice changes no mark", TODAY + 1, records.getValue(first).dueDay)
        assertEquals(TODAY + 14, records.getValue(first + 1).dueDay)
    }

    @Test
    fun `what was playing waits while they recite from memory`() = runTest {
        player.play(36, 5, RecitationMode.ARABIC_ONLY)
        viewModel().uiState.test {
            awaitWhere { it.ayah != null }
            assertEquals(36 to false, player.nowPlaying.value?.run { surah to isPlaying })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an ayah still being prepared ends with its turn`() = runTest {
        player.isSlow = true
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitWhere { it.ayah != null }
            viewModel.show()
            viewModel.playPause()

            viewModel.mark(HifzMark.SOLID)

            assertEquals(1 to 1, player.stopCalls to player.restoreCalls)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `nothing due is said at once`() = runTest {
        viewModel(due = 0).uiState.test {
            assertEquals(0, awaitWhere { it.loaded }.count)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private companion object {
        const val TODAY = 20_000L
    }
}
