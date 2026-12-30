package dev.sadakat.qiraat.shared.presentation.hadith

import dev.sadakat.qiraat.core.domain.hadith.HadithLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class HadithReferenceTextTest {

    private fun english(id: Int) = hadithReferenceText(id, HadithLanguage.ENGLISH).replace('\u00A0', ' ')
    private fun bangla(id: Int) = hadithReferenceText(id, HadithLanguage.BANGLA).replace('\u00A0', ' ')

    @Test
    fun `every collection with its number`() {
        assertEquals("Sunan Abi Dawud 5124 · Jami‘ at-Tirmidhi 2392 · Musnad Ahmad 17171", english(3017))
    }

    @Test
    fun `in Bangla the names and the digits are Bangla`() {
        assertEquals("সুনান আবু দাউদ ৫১২৪ · জামে তিরমিযী ২৩৯২ · মুসনাদ আহমাদ ১৭১৭১", bangla(3017))
    }

    @Test
    fun `without a certain number the collection alone`() {
        assertEquals("Sahih al-Bukhari · Sahih Muslim 1256", english(2753))
    }

    @Test
    fun `nothing for a hadith that isn't in the table`() = assertEquals("", english(1))
}
