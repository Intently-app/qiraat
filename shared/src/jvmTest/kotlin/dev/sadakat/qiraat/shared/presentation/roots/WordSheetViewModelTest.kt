package dev.sadakat.qiraat.shared.presentation.roots

import dev.sadakat.qiraat.core.domain.model.Ayah
import dev.sadakat.qiraat.core.domain.model.ReadingPrefs
import dev.sadakat.qiraat.core.domain.model.WordByWord
import dev.sadakat.qiraat.core.domain.model.WordGrammar
import dev.sadakat.qiraat.core.domain.model.WordKind
import dev.sadakat.qiraat.core.domain.player.QuranWord
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import dev.sadakat.qiraat.core.testing.FakeQuranText
import dev.sadakat.qiraat.core.testing.FakeWordMeanings
import dev.sadakat.qiraat.core.testing.FakeWordRoots
import dev.sadakat.qiraat.core.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.coroutines.EmptyCoroutineContext

class WordSheetViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val quranText = FakeQuranText(ayahs = { surah -> List(30) { Ayah(surah, it + 1, it + 1, ARABIC, "", "") } })
    private val settings = FakeQuranSettings(readingPrefs = ReadingPrefs(wordByWord = WordByWord.BANGLA))
    private val meanings = FakeWordMeanings(
        byLanguage = mapOf(
            WordByWord.ENGLISH to mapOf(1 to mapOf(1 to listOf("one", "two", "three"))),
            WordByWord.BANGLA to mapOf(1 to mapOf(1 to listOf("এক", "দুই", "তিন"))),
        ),
    )
    private val verb = WordGrammar(WordKind.VERB, root = "قول", pattern = "فَعَلَ")
    private val places = List(30) { QuranWord(1, it + 1, 1) }
    private val roots = FakeWordRoots(
        bySurah = mapOf(1 to mapOf(1 to listOf(WordGrammar(WordKind.PARTICLE), verb))),
        byRoot = mapOf("قول" to places),
    )
    private val viewModel = WordSheetViewModel(quranText, settings, meanings, roots, EmptyCoroutineContext)

    @Test
    fun `a word opens with its meaning, its form and the other places of its root`() {
        viewModel.open(QuranWord(1, 1, 1))
        val sheet = checkNotNull(viewModel.sheet.value)
        assertEquals("w1", sheet.arabic)
        assertEquals("দুই", sheet.meaning)
        assertEquals(verb, sheet.grammar)
        assertEquals("all but the word itself", 29, sheet.placeCount)
        assertEquals(places.subList(1, 21), sheet.places.map { it.word })

        viewModel.showMore()
        assertEquals(places.drop(1), viewModel.sheet.value?.places?.map { it.word })
        viewModel.showMore()
        assertEquals(29, viewModel.sheet.value?.places?.size)
    }

    @Test
    fun `where else the root occurs stays unknown until it is read, and if it can't be`() {
        val gate = CompletableDeferred<Unit>()
        roots.beforePlaces = { gate.await() }
        viewModel.open(QuranWord(1, 1, 1))
        assertEquals(verb, viewModel.sheet.value?.grammar)
        assertNull(viewModel.sheet.value?.placeCount)
        gate.complete(Unit)
        assertEquals(29, viewModel.sheet.value?.placeCount)

        roots.beforePlaces = { error("The index is damaged") }
        viewModel.open(QuranWord(1, 1, 1))
        assertEquals(verb, viewModel.sheet.value?.grammar)
        assertNull(viewModel.sheet.value?.placeCount)

        roots.beforePlaces = {}
        roots.byRoot = mapOf("قول" to listOf(QuranWord(1, 1, 1)))
        viewModel.open(QuranWord(1, 1, 1))
        assertEquals("only here", 0, viewModel.sheet.value?.placeCount)
    }

    @Test
    fun `another place shows the words around it, and which it is`() {
        val elsewhere = listOf(QuranWord(1, 2, 0), QuranWord(1, 3, 5), QuranWord(1, 4, 9))
        roots.byRoot = mapOf("قول" to listOf(QuranWord(1, 1, 1)) + elsewhere)
        viewModel.open(QuranWord(1, 1, 1))
        val shown = checkNotNull(viewModel.sheet.value).places
        assertEquals(
            listOf("w0 w1 w2 w3 …", "… w2 w3 w4 w5 w6 w7 w8 …", "… w6 w7 w8 w9"),
            shown.map { it.arabic },
        )
        assertEquals(listOf("w0", "w5", "w9"), shown.map { it.arabic.substring(it.range) })
    }

    @Test
    fun `stepping goes through the ayah's words and stops at its ends`() {
        viewModel.open(QuranWord(1, 1, 1))
        assertTrue(viewModel.step(-1))
        assertEquals("w0", viewModel.sheet.value?.arabic)
        assertEquals("a particle has no root", 0, viewModel.sheet.value?.places?.size)
        assertFalse(viewModel.step(-1))
        viewModel.open(QuranWord(1, 1, 9))
        assertFalse(viewModel.step(1))
    }

    @Test
    fun `word by word off, the meaning is English`() {
        settings.readingPrefs.value = ReadingPrefs(wordByWord = WordByWord.OFF)
        viewModel.open(QuranWord(1, 1, 0))
        assertEquals("one", viewModel.sheet.value?.meaning)
    }

    @Test
    fun `a word whose analysis is missing still opens, and closes`() {
        viewModel.open(QuranWord(1, 5, 2))
        assertEquals("w2", viewModel.sheet.value?.arabic)
        assertNull(viewModel.sheet.value?.grammar)
        viewModel.dismiss()
        assertNull(viewModel.sheet.value)
    }

    private companion object {
        val ARABIC = List(10) { "w$it" }.joinToString(" ")
    }
}
