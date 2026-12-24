package dev.sadakat.qiraat.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordGrammarTest {

    @Test
    fun `a word made from a root on a pattern is derived`() {
        val maker = WordGrammar(
            WordKind.DOER,
            gender = GrammaticalGender.MASCULINE,
            number = GrammaticalNumber.PLURAL,
            root = "علم",
            base = "عالِم",
            pattern = "فَاعِل",
        )
        assertTrue(maker.isDerived)
        assertFalse("a name is found by its own letters", maker.copy(pattern = null).isDerived)
        assertFalse(maker.copy(root = null).isDerived)
    }

    @Test
    fun `nothing is said of a word that its grammarians don't say`() {
        val with = WordGrammar(WordKind.PARTICLE)
        assertFalse(with.isPassive || with.isDerived)
        assertEquals(listOf(null, null, null, null), listOf(with.tense, with.person, with.root, with.base))
    }

    @Test
    fun `we do is said of no gender`() {
        val we = VerbPerson(1, gender = null, GrammaticalNumber.PLURAL)
        val verb = WordGrammar(WordKind.VERB, VerbTense.PRESENT, we)
        assertNull(verb.person?.gender)
        assertEquals(GrammaticalNumber.PLURAL, verb.person?.number)
    }

    @Test
    fun `the nouns made from verbs come last`() {
        val made = WordKind.entries.filter { it >= WordKind.DOER }
        assertEquals(WordKind.entries.takeLast(made.size), made)
        assertTrue(WordKind.NOUN !in made && WordKind.TIME in made)
    }
}
