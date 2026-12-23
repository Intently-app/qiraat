package dev.sadakat.qiraat.core.domain.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayOnTest {

    private fun after(
        surah: Int = 78,
        on: Boolean = true,
        isPassage: Boolean = false,
        repeat: RepeatSetting = RepeatSetting.Off,
        sleep: SleepOption? = null,
    ) = PlayOn.surahAfter(surah, on, isPassage, repeat, sleep)

    @Test
    fun `the next surah follows, and nothing follows An-Nas`() {
        assertEquals(79, after())
        assertEquals(114, after(surah = 113))
        assertNull(after(surah = 114))
    }

    @Test
    fun `nothing follows when turned off, nor after a passage or a repeat`() {
        assertNull(after(on = false))
        assertNull(after(isPassage = true))
        assertNull(after(repeat = RepeatSetting.Ayah(times = 3)))
        assertNull(after(repeat = RepeatSetting.Range(1, 5, times = null)))
    }

    @Test
    fun `a sleep timer in minutes runs on across surahs, one at the end of the surah stops there`() {
        assertEquals(79, after(sleep = SleepOption.Minutes(30)))
        assertNull(after(sleep = SleepOption.EndOfSurah))
    }
}
