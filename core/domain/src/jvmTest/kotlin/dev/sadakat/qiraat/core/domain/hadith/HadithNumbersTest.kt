package dev.sadakat.qiraat.core.domain.hadith

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HadithNumbersTest {

    private val ids = (1..100_000).filter { it in HadithNumbers }

    @Test
    fun `a hadith has its number in every collection it is known in`() {
        // https://hadeethenc.com/en/browse/hadith/3017, whose Arabic page gives all three.
        assertEquals(
            listOf(
                HadithReference(HadithBook.ABU_DAWUD, 5124),
                HadithReference(HadithBook.TIRMIDHI, 2392),
                HadithReference(HadithBook.AHMAD, 17171),
            ),
            HadithNumbers.of(3017),
        )
        // One copy of Muslim has it one too low, at 1468.
        assertEquals(listOf(HadithReference(HadithBook.MUSLIM, 1469)), HadithNumbers.of(3071))
    }

    @Test
    fun `a number that isn't certain is left out, and the collection still named`() {
        assertEquals(
            listOf(HadithReference(HadithBook.BUKHARI, null), HadithReference(HadithBook.MUSLIM, 1256)),
            HadithNumbers.of(2753),
        )
    }

    @Test
    fun `one that isn't in the table has nothing`() {
        assertFalse(1 in HadithNumbers)
        assertEquals(emptyList<HadithReference>(), HadithNumbers.of(1))
        assertEquals(0, HadithNumbers.count(1_000_000, HadithLanguage.ENGLISH))
    }

    @Test
    fun `a topic counts each language's own hadith`() {
        assertEquals(430, HadithNumbers.count(3, HadithLanguage.ENGLISH))
        assertEquals(370, HadithNumbers.count(3, HadithLanguage.BANGLA))
    }

    @Test
    fun `words told by two companions have the number of the one who is named`() {
        // Muslim 980 has nearly the same words from Jabir; this is Abu Sa'id's.
        assertEquals(
            listOf(HadithReference(HadithBook.BUKHARI, 1405), HadithReference(HadithBook.MUSLIM, null)),
            HadithNumbers.of(4547),
        )
    }

    @Test
    fun `no number is beyond its collection, and none is named twice`() {
        val last = mapOf(
            HadithBook.BUKHARI to 7563,
            HadithBook.MUSLIM to 3033,
            HadithBook.ABU_DAWUD to 5274,
            HadithBook.TIRMIDHI to 3956,
            HadithBook.NASAI to 5758,
            HadithBook.IBN_MAJAH to 4341,
            HadithBook.AHMAD to 27647,
        )
        assertEquals(HadithBook.entries.toSet(), last.keys)
        for (id in ids) {
            val found = HadithNumbers.of(id)
            assertEquals("$id", found.map { it.book }.distinct().sorted(), found.map { it.book })
            for ((book, number) in found) {
                if (number != null) assertTrue("$id: $book $number", number in 1..last.getValue(book))
            }
        }
    }

    @Test
    fun `most hadith have a number`() {
        assertEquals(2098, ids.size)
        assertTrue(ids.count { id -> HadithNumbers.of(id).any { it.number != null } } >= 1700)
    }
}
