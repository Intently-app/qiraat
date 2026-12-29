package dev.sadakat.qiraat.core.domain.hadith

import org.junit.Assert.assertEquals
import org.junit.Test

class HadithSearchTest {

    private val titles = listOf(
        HadithTitle(1, "The tooth-stick purifies the mouth and pleases the Lord"),
        HadithTitle(2, "Indeed, the Prophet's character was the Qur’an"),
        HadithTitle(3, "মিসওয়াক মুখের পবিত্রতা অর্জনের উপকরণ ও রবের সন্তোষ লাভের উপায়।"),
    )

    private fun find(query: String) = HadithSearch.find(titles, query).map { it.id }

    @Test
    fun `every word must be there, in any order and in any case`() {
        assertEquals(listOf(1), find("MOUTH tooth"))
        assertEquals(emptyList<Int>(), find("mouth character"))
    }

    @Test
    fun `apostrophes and hyphens needn't be typed`() {
        assertEquals(listOf(2), find("prophets quran"))
        assertEquals(listOf(2), find("Qur'an"))
        assertEquals(listOf(1), find("tooth stick"))
    }

    @Test
    fun `Bangla is found with its vowel signs`() {
        assertEquals(listOf(3), find("মুখের পবিত্রতা"))
        assertEquals(emptyList<Int>(), find("মুখি"))
    }

    @Test
    fun `Bangla letters are the same as one sign or as two`() {
        for (written in listOf("দ\u09DF\u09BE বড\u09BC", "দ\u09AF\u09BC\u09BE ব\u09DC")) {
            val title = listOf(HadithTitle(4, written))
            for (typed in listOf("দ\u09DF\u09BE", "দ\u09AF\u09BC\u09BE", "ব\u09DC", "বড\u09BC", "বড")) {
                assertEquals("$typed in $written", title, HadithSearch.find(title, typed))
            }
        }
        val vowel = listOf(HadithTitle(5, "ল\u09C7\u09BEক"))
        assertEquals(vowel, HadithSearch.find(vowel, "ল\u09CBক"))
    }

    @Test
    fun `Arabic names are found by plain letters, and by their own`() {
        val names = listOf(HadithTitle(6, "‘Ā’ishah asked Jibrīl"), HadithTitle(7, "Ramad\u0323a\u0304n in Madīnah"))
        assertEquals(listOf(6), HadithSearch.find(names, "aishah jibril").map { it.id })
        assertEquals(listOf(6), HadithSearch.find(names, "Jibrīl").map { it.id })
        assertEquals(listOf(7), HadithSearch.find(names, "ramadan madinah").map { it.id })

        val half = listOf(HadithTitle(3565, "\u02BF\u0100\u02BEishah"), HadithTitle(8297, "Rab\u012B\u02BFah"))
        assertEquals(listOf(3565), HadithSearch.find(half, "aishah").map { it.id })
        assertEquals(listOf(8297), HadithSearch.find(half, "rabiah").map { it.id })
    }

    @Test
    fun `one letter, or none, finds nothing`() {
        assertEquals(emptyList<Int>(), find("t"))
        assertEquals(emptyList<Int>(), find(" ’ "))
    }
}
