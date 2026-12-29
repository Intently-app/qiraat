package dev.sadakat.qiraat.core.domain.hadith

import dev.sadakat.qiraat.core.domain.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HadithTest {

    private fun graded(arabic: String) = Hadith(1, "t", "ع", "m", "a", "g", arabic, null, emptyList())

    @Test
    fun `only what the source calls sahih, with nothing added, is authentic`() {
        assertTrue(graded("صحيح").isAuthentic)
        val others = listOf("حسن", "غير صحيح", "ليس بصحيح", "حسن صحيح", "الأول: صحيح.\nالثاني: حسن")
        for (grade in others) assertFalse(grade, graded(grade).isAuthentic)
    }

    @Test
    fun `the hadith are read in the language that follows the recitation, or in English`() {
        assertEquals(HadithLanguage.BANGLA, HadithLanguage.of(Track.BANGLA))
        assertEquals(HadithLanguage.ENGLISH, HadithLanguage.of(Track.ENGLISH))
        assertEquals(HadithLanguage.ENGLISH, HadithLanguage.of(null))
    }

    @Test
    fun `every hadith has its day before one comes back`() {
        val titles = List(751) { HadithTitle(3000 + it, "$it") }.shuffled()
        val days = (20_000L until 20_751L).map { HadithOfTheDay.candidates(titles, it).first().id }
        assertEquals(751, days.distinct().size)
        assertEquals(days.first(), HadithOfTheDay.candidates(titles.shuffled(), 20_751L).first().id)
    }

    @Test
    fun `a short list gives as many as it has, an empty one none`() {
        assertEquals(2, HadithOfTheDay.candidates(List(2) { HadithTitle(it, "") }, 5).size)
        assertEquals(emptyList<HadithTitle>(), HadithOfTheDay.candidates(emptyList(), 5))
    }
}
