package dev.sadakat.qiraat.core.domain.hadith

import dev.sadakat.qiraat.core.domain.repository.HadithLibrary
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SahihHadithTest {

    /** Topic 1 of the source, one it doesn't have, and a hadith in the table beside one that isn't. */
    private class Source(var online: Boolean = true) : HadithLibrary {
        override suspend fun topics(language: HadithLanguage) =
            listOf(HadithTopic(1, "Known", 81, null), HadithTopic(1_000_000, "New", 4, null)).takeIf { online }

        override suspend fun titles(language: HadithLanguage, topic: Int) =
            listOf(HadithTitle(1, "Not in the table"), HadithTitle(3017, "In the table")).takeIf { online }

        override suspend fun hadith(language: HadithLanguage, id: Int): Hadith? = null
    }

    private val source = Source()
    private val library = SahihHadith(source)

    @Test
    fun `the lists hold only what is graded sahih`() = runTest {
        assertEquals(listOf(3017), library.titles(HadithLanguage.ENGLISH, 1)?.map { it.id })
    }

    @Test
    fun `a topic counts what its list will hold, in the language it is read in`() = runTest {
        for (language in HadithLanguage.entries) {
            val topics = library.topics(language)
            assertEquals(listOf(1), topics?.map { it.id })
            assertEquals(HadithNumbers.count(1, language), topics?.single()?.count)
        }
        assertEquals(listOf(true, true), HadithLanguage.entries.map { HadithNumbers.count(1, it) in 1..81 })
    }

    @Test
    fun `without a network it has nothing, as the source`() = runTest {
        source.online = false
        assertNull(library.topics(HadithLanguage.ENGLISH))
        assertNull(library.titles(HadithLanguage.ENGLISH, 1))
    }
}
