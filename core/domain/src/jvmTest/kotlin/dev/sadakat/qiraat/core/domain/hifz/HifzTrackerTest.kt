package dev.sadakat.qiraat.core.domain.hifz

import app.cash.turbine.test
import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.EmptyCoroutineContext

class HifzTrackerTest {

    private val settings = FakeQuranSettings()
    private var today = 20_000L
    private val tracker = HifzTracker(settings, today = { today }, background = EmptyCoroutineContext)

    @Test
    fun `it follows the plan through a day into the next`() = runTest {
        tracker.standing.test {
            assertNull(awaitItem())

            tracker.save(KhatmGoal.Surahs(setOf(114)), newPerDay = 2, repeats = 3, lastSurahFirst = false, nowMs = 7)
            val first = awaitItem()!!
            assertEquals(2, first.day.new.size)

            first.day.new.forEach { ayah ->
                tracker.mark(ayah, HifzMark.SOLID)
                awaitItem()
            }
            today++
            val second = awaitItem()!!
            assertEquals(first.day.new, second.day.review)

            tracker.end()
            assertNull(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `changing the plan keeps what was memorised`() = runTest {
        tracker.save(KhatmGoal.Surahs(setOf(114)), newPerDay = 2, repeats = 3, lastSurahFirst = false, nowMs = 7)
        tracker.mark(6236, HifzMark.SOLID)
        tracker.save(KhatmGoal.JuzRange(30, 30), newPerDay = 5, repeats = 10, lastSurahFirst = true, nowMs = 8)
        assertTrue(6236 in settings.hifzPlan.value!!.records)
        assertEquals(10, settings.hifzPlan.value!!.repeats)
    }

    @Test
    fun `a mark without a plan is nothing`() = runTest {
        tracker.mark(1, HifzMark.SOLID)
        assertNull(settings.hifzPlan.value)
    }
}
