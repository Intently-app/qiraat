package dev.sadakat.qiraat.core.domain.hifz

import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import org.junit.Assert.assertEquals
import org.junit.Test

/** A plan marked on the phone and on the watch, apart from each other. */
class HifzMergeTest {

    private val start = HifzPlan(KhatmGoal.Surahs(setOf(112)), 3, 5, lastSurahFirst = false, startedAt = 1)
    private val first = start.order.first()
    private val second = start.order[1]

    private fun HifzPlan.marked(ayah: Int, mark: HifzMark, day: Long) = HifzSchedule.marked(this, ayah, mark, day)

    @Test
    fun `each side's marks are kept, whichever is merged into which`() {
        val both = start.marked(first, HifzMark.SOLID, 10).marked(second, HifzMark.SOLID, 10)
        val phone = both.marked(first, HifzMark.SOLID, 11)
        val watch = both.marked(second, HifzMark.SHAKY, 11)

        val merged = phone.mergedWith(watch)

        assertEquals(phone.records[first], merged.records[first])
        assertEquals(watch.records[second], merged.records[second])
        assertEquals(merged, watch.mergedWith(phone))
        assertEquals(merged, merged.mergedWith(watch).mergedWith(phone))
    }

    @Test
    fun `a slip and a solid mark on one day bring the ayah back tomorrow`() {
        val learnt = start.marked(first, HifzMark.SOLID, 10)
        val solid = learnt.marked(first, HifzMark.SOLID, 11)
        val shaky = learnt.marked(first, HifzMark.SHAKY, 11)

        assertEquals(12, solid.mergedWith(shaky).records.getValue(first).dueDay)
        assertEquals(12, shaky.mergedWith(solid).records.getValue(first).dueDay)
    }

    @Test
    fun `another plan's marks stay out`() {
        val old = start.copy(startedAt = 0).marked(first, HifzMark.SOLID, 9)

        assertEquals(start, start.mergedWith(old))
    }

    @Test
    fun `the goal is the one of the plan merged into`() {
        val changed = start.copy(newPerDay = 7)

        assertEquals(7, changed.mergedWith(start.marked(first, HifzMark.SOLID, 9)).newPerDay)
    }
}
