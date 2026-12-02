package dev.sadakat.qiraat.core.domain.reels

import dev.sadakat.qiraat.core.domain.model.QuranMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReelPassagesTest {

    private val all = ReelPassages.all

    @Test
    fun `the table covers nearly the whole Quran, in order, without overlaps`() {
        val covered = all.sumOf { it.ayahCount }
        assertTrue("covers $covered ayahs", covered > QuranMeta.TOTAL_AYAHS * 0.95)
        all.zipWithNext().forEach { (a, b) ->
            assertTrue("$a then $b", a.globalAyahs.last < b.globalAyahs.first)
        }
        assertEquals(QuranMeta.SURAH_COUNT, all.map { it.surah }.distinct().size)
    }

    @Test
    fun `every passage is short`() {
        all.forEach { assertTrue("$it", it.ayahCount in 1..8) }
        assertTrue(all.count { it.ayahCount <= 5 } > all.size * 0.98)
    }

    @Test
    fun `Al-Fatiha's opening is one passage, favoured`() {
        val first = all.first()
        assertEquals(ReelPassage(1, 1, 5, 1.4f), first)
    }

    @Test
    fun `ids round-trip and look passages up`() {
        val passage = all[100]
        assertEquals(passage.copy(weight = 1f), ReelPassage.parse(passage.id))
        assertEquals(passage, ReelPassages.byId(passage.id))
        assertNull(ReelPassage.parse("2:300-301"))
        assertNull(ReelPassage.parse("nonsense"))
    }

    @Test
    fun `a surah line parses its weights`() {
        val parsed = ReelPassages.parseSurah(2, "1-5n,6-7f,8-9l,10-12m")
        assertEquals(listOf(1f, 1.4f, 0.7f, 1.4f * 0.7f), parsed.map { it.weight })
        assertEquals(ReelPassage(2, 10, 12, 1.4f * 0.7f), parsed.last())
    }

    @Test
    fun `contains is by surah and ayah`() {
        val passage = ReelPassage(36, 1, 5)
        assertTrue(passage.contains(36, 5))
        assertTrue(!passage.contains(36, 6))
        assertTrue(!passage.contains(35, 1))
    }

    @Test
    fun `a passage must lie inside one surah`() {
        listOf(
            { ReelPassage(0, 1, 1) },
            { ReelPassage(115, 1, 1) },
            { ReelPassage(1, 0, 3) },
            { ReelPassage(1, 5, 3) },
            { ReelPassage(1, 6, 8) },
        ).forEach { make ->
            assertTrue(runCatching { make() }.exceptionOrNull() is IllegalArgumentException)
        }
    }

    @Test
    fun `ids that are not passages parse to nothing`() {
        listOf("2:255", "2-255:257", "x:1-2", "2:a-3", "2:1-b", "2:5-1", "1:2:3-4").forEach { id ->
            assertNull(id, ReelPassage.parse(id))
        }
        assertNull(ReelPassages.byId("2:1-286"))
    }

    @Test
    fun `a table line with a bad weight or range is refused`() {
        assertTrue(runCatching { ReelPassages.parseSurah(2, "1-5x") }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { ReelPassages.parseSurah(2, "5n") }.exceptionOrNull() is IllegalArgumentException)
        assertEquals(emptyList<ReelPassage>(), ReelPassages.parseSurah(2, ""))
    }

    @Test
    fun `its global ayahs follow the Quran's numbering`() {
        assertEquals(262..264, ReelPassage(2, 255, 257).globalAyahs)
    }
}
