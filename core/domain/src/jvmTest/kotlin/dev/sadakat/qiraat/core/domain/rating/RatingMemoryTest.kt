package dev.sadakat.qiraat.core.domain.rating

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RatingMemoryTest {

    private fun usedOnDays(vararg hours: Int) =
        hours.fold(RatingMemory()) { memory, hour -> memory.used(hour * HOUR_MS) }

    @Test
    fun `it may ask from the third day of use`() {
        assertFalse(usedOnDays(0).mayAsk(0))
        assertFalse(usedOnDays(0, 24).mayAsk(24 * HOUR_MS))
        assertTrue(usedOnDays(0, 24, 48).mayAsk(48 * HOUR_MS))
    }

    @Test
    fun `days of use need not follow each other`() {
        assertTrue(usedOnDays(0, 200, 1_000).mayAsk(1_000 * HOUR_MS))
    }

    @Test
    fun `using the app often within a day counts once, around midnight too`() {
        assertEquals(1, usedOnDays(0, 1, 5, 23).daysUsed)
        assertEquals(2, usedOnDays(0, 23, 25, 26).daysUsed)
    }

    @Test
    fun `it waits 120 days before asking again`() {
        val asked = usedOnDays(0, 24, 48).asked(48 * HOUR_MS)
        val again = (48 + 120 * 24) * HOUR_MS

        assertFalse(asked.mayAsk(48 * HOUR_MS))
        assertFalse(asked.mayAsk(again - 1))
        assertTrue(asked.mayAsk(again))
    }

    @Test
    fun `a clock set back neither counts a day nor asks`() {
        val memory = usedOnDays(100, 124, 148).asked(148 * HOUR_MS)

        assertEquals(memory, memory.used(0))
        assertFalse(memory.mayAsk(0))
    }

    private companion object {
        const val HOUR_MS = 3_600_000L
    }
}
