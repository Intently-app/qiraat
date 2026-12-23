package dev.sadakat.qiraat.core.data.text

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.sadakat.qiraat.core.data.quranAssets
import dev.sadakat.qiraat.core.domain.model.ArabicWords
import dev.sadakat.qiraat.core.domain.model.GrammaticalGender
import dev.sadakat.qiraat.core.domain.model.GrammaticalNumber
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.VerbPerson
import dev.sadakat.qiraat.core.domain.model.VerbTense
import dev.sadakat.qiraat.core.domain.model.WordGrammar
import dev.sadakat.qiraat.core.domain.model.WordKind
import dev.sadakat.qiraat.core.domain.player.QuranWord
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The bundled word roots against the bundled text, and each other. */
@RunWith(AndroidJUnit4::class)
class AssetWordRootsTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val roots = AssetWordRoots(context.quranAssets())
    private val text = AssetQuranText(context.quranAssets())

    @Test
    fun `every word of the text has its grammar, and is found by its root`() = runTest {
        val byRoot = mutableMapOf<String, MutableList<QuranWord>>()
        for (surah in 1..QuranMeta.SURAH_COUNT) {
            val grammar = roots.grammar(surah)
            for (ayah in text.ayahs(surah)) {
                val words = grammar.getValue(ayah.number)
                assertEquals("$surah:${ayah.number}", ArabicWords.count(ayah.arabic), words.size)
                words.forEachIndexed { index, word ->
                    word.root?.let { byRoot.getOrPut(it) { mutableListOf() } += QuranWord(surah, ayah.number, index) }
                    if (word.kind == WordKind.VERB) assertTrue(word.tense != null && word.person != null)
                }
            }
        }
        byRoot.forEach { (root, places) -> assertEquals(root, places, roots.places(root)) }
    }

    @Test
    fun `the name of Allah is given no root`() = runTest {
        val words = roots.grammar(112).getValue(2)
        assertEquals(WordGrammar(WordKind.ALLAH, base = "ٱللَّه"), words.first())
        assertNull(words.first().root)
    }

    @Test
    fun `a verb and a noun are read`() {
        val json = """{"forms":[["verb","present 3mp passive","رزق","رَزَقَ يَرْزُقُ","يُفْعَلُ"],""" +
            """["noun","f d","جنن","جَنَّة","فَعْلَةٌ"],["noun","m s","يوسف","يُوسُف",""]],"ayahs":[[0],[1,2]]}"""
        val ayahs = WordRootsParser.grammar(json)
        val verb = ayahs.getValue(1).single()
        assertEquals(VerbTense.PRESENT, verb.tense)
        assertEquals(VerbPerson(3, GrammaticalGender.MASCULINE, GrammaticalNumber.PLURAL), verb.person)
        assertTrue(verb.isPassive && verb.isDerived)
        val (garden, name) = ayahs.getValue(2)
        assertEquals(GrammaticalGender.FEMININE to GrammaticalNumber.DUAL, garden.gender to garden.number)
        assertEquals("يوسف" to false, name.root to name.isDerived)
    }

    @Test
    fun `an unknown kind is refused`() {
        assertThrows(IllegalArgumentException::class.java) {
            WordRootsParser.grammar("""{"forms":[["other","","","",""]],"ayahs":[[0]]}""")
        }
    }
}
