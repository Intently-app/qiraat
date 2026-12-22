package dev.sadakat.qiraat.core.domain.reels

import dev.sadakat.qiraat.core.domain.model.QuranMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AyahOfTheDayTest {

    private val ayahs = AyahOfTheDay.ayahs

    @Test
    fun `every ayah of the list exists and comes once before any comes again`() {
        assertTrue(ayahs.all { it.ayah in 1..QuranMeta.ayahCount(it.surah) })
        val round = (20_000L until 20_000L + ayahs.size).map(AyahOfTheDay::of)
        assertEquals(ayahs.toSet(), round.toSet())
        assertEquals(ayahs.size, round.toSet().size)
        assertEquals(round.first(), AyahOfTheDay.of(20_000L + ayahs.size))
    }

    @Test
    fun `tomorrow's is from another surah`() {
        for (day in -100L..400L) assertNotEquals(AyahOfTheDay.of(day).surah, AyahOfTheDay.of(day + 1).surah)
    }
}
