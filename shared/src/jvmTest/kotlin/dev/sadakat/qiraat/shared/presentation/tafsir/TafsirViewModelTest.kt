package dev.sadakat.qiraat.shared.presentation.tafsir

import dev.sadakat.qiraat.core.domain.model.Ayah
import dev.sadakat.qiraat.core.domain.model.ReadingPrefs
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.WordByWord
import dev.sadakat.qiraat.core.domain.repository.AyahExplanation
import dev.sadakat.qiraat.core.domain.repository.TafsirLanguage
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.FakeQuranText
import dev.sadakat.qiraat.core.testing.FakeTafsir
import dev.sadakat.qiraat.core.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.coroutines.EmptyCoroutineContext

class TafsirViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    // Surah 113 has five ayahs.
    private val quranText =
        FakeQuranText(ayahs = { surah -> List(5) { Ayah(surah, it + 1, it + 1, "a${it + 1}", "", "") } })
    private val settings = FakeQuranSettings()
    private val tafsir = FakeTafsir(
        mapOf(
            TafsirLanguage.ENGLISH to listOf(
                AyahExplanation(1, 1, "en 1"),
                AyahExplanation(2, 3, "en 2-3"),
                AyahExplanation(5, 5, "en 5"),
            ),
            TafsirLanguage.BANGLA to List(5) { AyahExplanation(it + 1, it + 1, "bn ${it + 1}") },
        ),
    )
    private val viewModel = viewModel(TafsirLanguage.entries)

    private fun viewModel(languages: List<TafsirLanguage>) =
        TafsirViewModel(113, quranText, settings, tafsir, EmptyCoroutineContext, languages)

    private val sheet get() = checkNotNull(viewModel.sheet.value)

    @Test
    fun `an ayah explained with the next opens with both, and next goes past them`() = runTest {
        settings.setMode(RecitationMode.ARABIC_ENGLISH)
        viewModel.open(3)
        assertEquals("en 2-3", sheet.text)
        assertEquals("a2 a3", sheet.arabic)
        assertEquals(2 to 3, sheet.firstAyah to sheet.lastAyah)
        viewModel.next()
        assertEquals("an ayah without one says so", 4 to null, sheet.firstAyah to sheet.text)
        viewModel.next()
        assertFalse(sheet.hasNext)
        viewModel.next()
        assertEquals(5, sheet.firstAyah)
        viewModel.open(2)
        viewModel.previous()
        assertEquals("en 1", sheet.text)
        assertFalse(sheet.hasPrevious)
        viewModel.previous()
        assertEquals(1, sheet.firstAyah)
    }

    @Test
    fun `it speaks the reader's language until another is chosen`() = runTest {
        settings.setMode(RecitationMode.ARABIC_BANGLA)
        viewModel.open(1)
        assertEquals("bn 1", sheet.text)
        settings.setMode(RecitationMode.ARABIC_ONLY)
        viewModel.open(1)
        assertEquals("en 1", sheet.text)
        settings.readingPrefs.value = ReadingPrefs(wordByWord = WordByWord.BANGLA)
        viewModel.open(1)
        assertEquals("bn 1", sheet.text)
        viewModel.setLanguage(TafsirLanguage.ENGLISH)
        assertEquals("en 1", sheet.text)
        viewModel.next()
        assertEquals("en 2-3", sheet.text)
    }

    @Test
    fun `a reader of Bangla gets the English while the Bangla isn't offered`() = runTest {
        settings.setMode(RecitationMode.ARABIC_BANGLA)
        val english = viewModel(listOf(TafsirLanguage.ENGLISH))
        english.open(1)
        assertEquals("en 1", english.sheet.value?.text)
        assertEquals(listOf(TafsirLanguage.ENGLISH), english.sheet.value?.languages)
    }

    @Test
    fun `what can't be read is no explanation, and it closes`() {
        tafsir.failure = IllegalStateException("gone")
        viewModel.open(1)
        assertNull(sheet.text)
        assertTrue(sheet.hasNext)
        viewModel.dismiss()
        assertNull(viewModel.sheet.value)
    }
}
