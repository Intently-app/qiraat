package dev.sadakat.qiraat.core.domain.player

import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.Voices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakerQueueTest {

    private val queue = SpeakerQueue(RecitationMode.ARABIC_ONLY, Voices())

    private fun SpeakerQueue.heard(surah: Int, ayah: Int, count: Int): List<String> =
        after(at(surah, ayah), count).map { "${it.entry.id.surah}:${it.entry.id.ayah}" }

    @Test
    fun `ayahs follow each other, and the next surah follows with its basmala`() {
        assertEquals(listOf("1:6", "1:7", "2:0", "2:1"), queue.heard(1, 5, 4))
        val items = queue.after(queue.at(1, 7), 1)
        assertTrue(items.single().playedOn)
        assertFalse(queue.at(1, 7).playedOn)
    }

    @Test
    fun `an ayah's translation comes before the next ayah`() {
        val both = queue.copy(mode = RecitationMode.ARABIC_ENGLISH)
        assertEquals(listOf("1:5", "1:6", "1:6", "1:7"), both.heard(1, 5, 4))
    }

    @Test
    fun `a repeated ayah is there as often as it is heard`() {
        val twice = queue.copy(repeat = RepeatSetting.Ayah(2))
        assertEquals(listOf("112:1", "112:2", "112:2", "112:3"), twice.heard(112, 1, 4))
        val forever = queue.copy(repeat = RepeatSetting.Ayah(null))
        assertEquals(List(5) { "112:1" }, forever.heard(112, 1, 5))
    }

    @Test
    fun `a counted range ends the queue after its last round`() {
        val range = queue.copy(repeat = RepeatSetting.Range(1, 2, 2))
        assertEquals(listOf("112:2", "112:1", "112:2"), range.heard(112, 1, 10))
    }

    @Test
    fun `it ends where playing on is off, at a passage's end, for sleep, and after An-Nas`() {
        assertEquals(listOf("1:7"), queue.copy(playOn = false).heard(1, 6, 5))
        assertEquals(listOf("1:3"), queue.copy(passage = 2..3).heard(1, 2, 5))
        val asleep = queue.copy(sleep = SleepOption.EndOfSurah, repeat = RepeatSetting.Ayah(null))
        assertEquals(emptyList<String>(), asleep.heard(1, 7, 5))
        assertEquals(listOf("114:6"), queue.heard(114, 5, 5))
    }
}
