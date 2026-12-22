package dev.sadakat.qiraat.core.domain.khatm

import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.repository.ListeningCounts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class KhatmPlannerTest {

    private val planner = KhatmPlanner(List(QuranMeta.TOTAL_AYAHS) { MINUTE })

    private fun heard(vararg ranges: IntRange, times: Int = 1): ListeningCounts {
        val counts = IntArray(QuranMeta.TOTAL_AYAHS)
        ranges.forEach { range -> range.forEach { counts[it - 1] += times } }
        return ListeningCounts(counts)
    }

    private fun plan(goal: KhatmGoal, days: Int, counts: ListeningCounts = ListeningCounts.EMPTY) =
        planner.start(goal, days, counts, TODAY, nowMs = 1)

    /** Al-Baqara and its global ayahs, 8..293. */
    private val baqara = KhatmGoal.Surahs(setOf(2))

    @Test
    fun `following the plan hears every ayah once, in order, on the last day`() {
        for ((goal, days) in listOf(
            KhatmGoal.WholeQuran to 30,
            KhatmGoal.WholeQuran to 7,
            KhatmGoal.JuzRange(29, 30) to 10,
            KhatmGoal.Surahs(setOf(1, 18, 36, 67)) to 5,
        )) {
            val all = mutableListOf<Int>()
            var plan = plan(goal, days)
            for (day in 0 until days) {
                plan = planner.portioned(plan, heard(*all.map { it..it }.toTypedArray()), TODAY + day)
                val portion = plan.portion!!
                all += goal.ayahs.filter { it in portion.from..portion.to }
            }
            assertEquals("$goal in $days", goal.ayahs, all)
        }
    }

    @Test
    fun `a day is a share of the listening time, not of the ayahs`() {
        // The first 100 ayahs take ten times as long as the rest.
        val lengths = List(QuranMeta.TOTAL_AYAHS) { if (it < 100) 10 * MINUTE else MINUTE }
        val plan = KhatmPlanner(lengths).start(KhatmGoal.WholeQuran, 10, ListeningCounts.EMPTY, TODAY, 1)

        val ms = (plan.portion!!.from..plan.portion.to).sumOf { lengths[it - 1] }
        assertEquals(lengths.sum() / 10.0, ms.toDouble(), 10.0 * MINUTE)
        assertEquals(TODAY, plan.portion.day)
    }

    @Test
    fun `today's share stays the same while it is heard`() {
        val plan = plan(baqara, days = 11)
        assertEquals(KhatmPortion(TODAY, 8, 33), plan.portion)

        val later = heard(8..20)
        assertSame(plan, planner.portioned(plan, later, TODAY))
        val status = planner.status(plan, later, TODAY)
        assertEquals(0.5f, status.portionHeard, 0.001f)
        assertEquals(13 * MINUTE, status.portionLeftMs)
        assertEquals(listOf(KhatmPiece(2, 14, 26)), status.left)
    }

    @Test
    fun `a missed day spreads over the days left`() {
        val plan = plan(baqara, days = 11)
        // Nothing on days one to five: 286 minutes in six days.
        val portion = planner.portioned(plan, ListeningCounts.EMPTY, TODAY + 5).portion!!

        assertEquals(8, portion.from)
        assertEquals(286 / 6.0, (portion.to - portion.from + 1).toDouble(), 1.0)
    }

    @Test
    fun `hearing ahead makes the other days shorter`() {
        val plan = plan(baqara, days = 11)
        val portion = planner.portioned(plan, heard(8..193), TODAY + 1).portion!!

        assertEquals(KhatmPortion(TODAY + 1, 194, 203), portion)
    }

    @Test
    fun `past the last day it goes on at the pace planned`() {
        val plan = plan(baqara, days = 11)
        val late = planner.portioned(plan, heard(8..241), TODAY + 20)
        val status = planner.status(late, heard(8..241), TODAY + 20)

        assertEquals(KhatmPortion(TODAY + 20, 242, 267), late.portion)
        assertTrue(status.isOverdue)
    }

    @Test
    fun `what was heard before the plan doesn't count for it`() {
        val before = heard(1..QuranMeta.TOTAL_AYAHS, times = 2)
        val plan = plan(baqara, days = 2, counts = before)

        assertEquals(0f, planner.status(plan, before, TODAY).goalHeard)
        val after = heard(1..QuranMeta.TOTAL_AYAHS, 1..QuranMeta.TOTAL_AYAHS, 8..150)
        assertEquals(0.5f, planner.status(plan, after, TODAY).goalHeard, 0.001f)
    }

    @Test
    fun `everything heard ends it, also in the middle of a day`() {
        val plan = plan(baqara, days = 2)
        val all = heard(8..293)
        val status = planner.status(plan, all, TODAY)

        assertTrue(status.isGoalHeard)
        assertNull(status.last)
        assertEquals(1f, status.goalHeard)
        assertNull(planner.portioned(plan, all, TODAY + 1).portion)
    }

    @Test
    fun `a share over several surahs is played surah by surah, each opened by its basmala`() {
        val status = planner.status(plan(KhatmGoal.JuzRange(30, 30), days = 1), heard(5673..5680), TODAY)

        assertEquals(AyahRef(78, 1), status.first)
        assertEquals(AyahRef(114, 6), status.last)
        assertEquals(KhatmPiece(78, 9, 40), status.left.first())
        assertEquals(KhatmPiece(79, 0, 46), status.left[1])
        assertEquals(37, status.left.size)
    }

    @Test
    fun `Al-Fatiha and At-Tawba have no basmala before them`() {
        val status = planner.status(plan(KhatmGoal.Surahs(setOf(1, 9)), days = 1), ListeningCounts.EMPTY, TODAY)

        assertEquals(listOf(KhatmPiece(1, 1, 7), KhatmPiece(9, 1, 129)), status.left)
    }

    @Test
    fun `an ayah of today's share is in it, heard or not, and its basmala too`() {
        val status = planner.status(plan(KhatmGoal.JuzRange(30, 30), days = 1), heard(5673..5680), TODAY)

        assertTrue(status.holds(78, 0))
        assertTrue(status.holds(78, 3))
        assertTrue(status.holds(114, 6))
        assertFalse(status.holds(77, 50))
        assertTrue(status.isUnbroken)
    }

    @Test
    fun `what lies between a goal's surahs is no part of the share`() {
        val status = planner.status(plan(KhatmGoal.Surahs(setOf(1, 114)), days = 1), ListeningCounts.EMPTY, TODAY)

        assertTrue(status.holds(1, 7))
        assertTrue(status.holds(114, 0))
        assertFalse(status.holds(36, 1))
        assertFalse(status.isUnbroken)
    }

    @Test
    fun `a changed plan keeps what it has heard and begins its days today`() {
        val plan = plan(KhatmGoal.WholeQuran, days = 30)
        val changed = planner.change(plan, baqara, days = 4, counts = heard(1..107), today = TODAY + 9)
        val status = planner.status(changed, heard(1..107), TODAY + 9)

        assertEquals(1, status.day)
        assertEquals(100 / 286f, status.goalHeard, 0.001f)
        assertEquals(108, changed.portion!!.from)
    }

    @Test
    fun `a forgotten history starts the hearing over, not the days`() {
        val plan = plan(baqara, days = 11, counts = heard(8..293, times = 3))
        val again = planner.forgotten(plan, TODAY + 1, resetAtMs = 9)
        val status = planner.status(again, heard(8..8), TODAY + 1)

        assertEquals(2, status.day)
        assertEquals(1 / 286f, status.goalHeard, 0.001f)
        assertEquals(9, again.startedAtMs)
    }

    @Test
    fun `a day's length for a plan being made`() {
        assertEquals(26 * MINUTE, planner.dailyMs(baqara, 11))
    }

    @Test
    fun `a status names where the share begins and ends`() {
        val status = planner.status(plan(KhatmGoal.Surahs(setOf(1, 2)), days = 1), ListeningCounts.EMPTY, TODAY)
        assertEquals(AyahRef(1, 1), status.first)
        assertEquals(AyahRef(2, 286), status.last)
        assertTrue(status.isUnbroken)
        assertFalse(status.holds(1, 8))

        val done = planner.status(plan(baqara, days = 2), heard(8..293), TODAY)
        assertEquals(null, done.first)
        assertEquals(null, done.last)
    }

    @Test
    fun `every ayah's length is needed`() {
        assertThrows(IllegalArgumentException::class.java) { KhatmPlanner(listOf(1L)) }
    }

    private companion object {
        const val MINUTE = 60_000L
        const val TODAY = 20_000L
    }
}
