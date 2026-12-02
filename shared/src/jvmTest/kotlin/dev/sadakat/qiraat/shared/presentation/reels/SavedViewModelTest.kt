package dev.sadakat.qiraat.shared.presentation.reels

import app.cash.turbine.test
import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import dev.sadakat.qiraat.core.domain.repository.SavedPassage
import dev.sadakat.qiraat.core.testing.FakeQuranText
import dev.sadakat.qiraat.core.testing.FakeSavedPassages
import dev.sadakat.qiraat.core.testing.MainDispatcherRule
import dev.sadakat.qiraat.core.testing.TestQuran
import dev.sadakat.qiraat.core.testing.awaitWhere
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SavedViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val kursi = ReelPassage(2, 255, 257)
    private val ikhlas = ReelPassage(112, 1, 4)
    private val saved = FakeSavedPassages(listOf(SavedPassage(ikhlas, 2), SavedPassage(kursi, 1)))

    @Test
    fun `lists the saved passages, newest first, with their surah and opening words`() = runTest {
        SavedViewModel(saved, FakeQuranText()).uiState.test {
            val rows = awaitWhere { it.rows != null }.rows!!
            assertEquals(listOf(ikhlas, kursi), rows.map { it.passage })
            assertEquals(TestQuran.surah(112).nameEnglish, rows.first().surahName)
            assertEquals(TestQuran.ayahs(2)[254].arabic, rows.last().opening)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `remove takes a passage off the list`() = runTest {
        val viewModel = SavedViewModel(saved, FakeQuranText())
        viewModel.uiState.test {
            awaitWhere { it.rows?.size == 2 }
            viewModel.remove(ikhlas)
            assertEquals(listOf(kursi), awaitWhere { it.rows?.size == 1 }.rows!!.map { it.passage })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `text that can't be read still lists the passage`() = runTest {
        val text = FakeQuranText().apply { failure = IllegalStateException("no assets") }
        SavedViewModel(saved, text).uiState.test {
            val rows = awaitWhere { it.rows != null }.rows!!
            assertEquals("112", rows.first().surahName)
            assertTrue(rows.first().opening.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
