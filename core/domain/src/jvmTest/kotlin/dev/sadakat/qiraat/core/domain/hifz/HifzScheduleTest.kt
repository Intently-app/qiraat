package dev.sadakat.qiraat.core.domain.hifz

import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class HifzScheduleTest {

    private val plan =
        HifzPlan(KhatmGoal.Surahs(setOf(112, 113, 114)), newPerDay = 3, repeats = 5, lastSurahFirst = true)

    private fun ayah(surah: Int, ayah: Int) = QuranMeta.globalAyah(surah, ayah)

    private fun HifzPlan.marked(ayah: Int, mark: HifzMark, day: Long) = HifzSchedule.marked(this, ayah, mark, day)

    /** Learns everything a day asks for. */
    private fun HifzPlan.doneFor(day: Long, mark: HifzMark = HifzMark.SOLID): HifzPlan {
        val asked = HifzSchedule.day(this, day)
        return (asked.review + asked.new).fold(this) { plan, ayah -> plan.marked(ayah, mark, day) }
    }

    @Test
    fun `the first day brings its new ayahs, from the last surah's beginning`() {
        val day = HifzSchedule.day(plan, FIRST)
        assertEquals(listOf(ayah(114, 1), ayah(114, 2), ayah(114, 3)), day.new)
        assertEquals(emptyList<Int>(), day.review)
        assertEquals(15, day.goal)
        assertFalse(day.isDone)
    }

    @Test
    fun `forward, it begins with the first surah`() {
        assertEquals(ayah(112, 1), HifzSchedule.day(plan.copy(lastSurahFirst = false), FIRST).new.first())
    }

    @Test
    fun `what is done of a day is not asked for again, and the day keeps its size`() {
        val begun = plan.marked(ayah(114, 1), HifzMark.SOLID, FIRST)
        val day = HifzSchedule.day(begun, FIRST)
        assertEquals(listOf(ayah(114, 2), ayah(114, 3)), day.new)
        assertEquals(1, day.learned)
        assertEquals(3, day.done + day.left)
        assertTrue(HifzSchedule.day(plan.doneFor(FIRST), FIRST).isDone)
    }

    @Test
    fun `the breaks grow while an ayah is recited without a slip`() {
        var current = plan.marked(ayah(114, 1), HifzMark.SOLID, FIRST)
        var day = FIRST
        val breaks = List(8) {
            val due = current.records.getValue(ayah(114, 1)).dueDay
            val length = due - day
            day = due
            current = current.marked(ayah(114, 1), HifzMark.SOLID, day)
            length
        }
        assertEquals(listOf<Long>(1, 3, 7, 14, 30, 60, 120, 120), breaks)
    }

    @Test
    fun `a slip brings it back tomorrow and shortens the breaks after it`() {
        val held = HifzRecord(ayah(114, 1), step = 4, learnedDay = FIRST, reviewedDay = FIRST + 25, dueDay = FIRST + 55)
        val slipped = plan.copy(records = mapOf(held.ayah to held)).marked(held.ayah, HifzMark.SHAKY, FIRST + 55)
        assertEquals(FIRST + 56, slipped.records.getValue(held.ayah).dueDay)
        assertEquals(2, slipped.records.getValue(held.ayah).step)

        val again = slipped.marked(held.ayah, HifzMark.SOLID, FIRST + 56)
        assertEquals(FIRST + 56 + 14, again.records.getValue(held.ayah).dueDay)
    }

    @Test
    fun `said again on the day it slipped, an ayah still comes back tomorrow`() {
        val slipped = plan.marked(ayah(114, 1), HifzMark.SHAKY, FIRST)
        val practised = slipped.marked(ayah(114, 1), HifzMark.SOLID, FIRST)
        assertEquals(FIRST + 1, practised.records.getValue(ayah(114, 1)).dueDay)
        assertEquals(0, practised.records.getValue(ayah(114, 1)).step)
    }

    @Test
    fun `a second slip on the same day costs no more than the first`() {
        val held = HifzRecord(ayah(114, 1), 5, FIRST, reviewedDay = FIRST + 9, dueDay = FIRST + 69)
        val once = plan.copy(records = mapOf(held.ayah to held)).marked(held.ayah, HifzMark.SHAKY, FIRST + 69)
        assertEquals(3, once.records.getValue(held.ayah).step)
        assertEquals(once, once.marked(held.ayah, HifzMark.SHAKY, FIRST + 69))
    }

    @Test
    fun `the ones not recited for longest come first`() {
        val records = listOf(
            HifzRecord(ayah(114, 1), 1, FIRST, reviewedDay = FIRST + 3, dueDay = FIRST + 6),
            HifzRecord(ayah(114, 2), 1, FIRST, reviewedDay = FIRST + 1, dueDay = FIRST + 7),
            HifzRecord(ayah(114, 3), 1, FIRST, reviewedDay = FIRST + 4, dueDay = FIRST + 9),
        ).associateBy { it.ayah }
        assertEquals(
            listOf(ayah(114, 2), ayah(114, 1)),
            HifzSchedule.day(plan.copy(records = records), FIRST + 7).review,
        )
    }

    @Test
    fun `after a long absence a day asks for no more than usual, and for nothing new until it has caught up`() {
        var juz = plan.copy(goal = KhatmGoal.JuzRange(30, 30))
        for (day in 0L until 30L) juz = juz.doneFor(FIRST + day)
        val back = FIRST + 200
        val first = HifzSchedule.day(juz, back)
        assertEquals(HifzSchedule.reviewLimit(juz.newPerDay, begun = 90), first.review.size)
        assertEquals(emptyList<Int>(), first.new)
        juz = juz.doneFor(back)
        assertTrue("a day's share, once done, is done", HifzSchedule.day(juz, back).isDone)
        juz = juz.doneFor(back + 1)
        assertTrue(HifzSchedule.day(juz, back + 2).new.isNotEmpty())
    }

    /** The days until every ayah of [goal] is begun, slipping on one ayah in [slipEvery]. */
    private fun daysTaken(goal: KhatmGoal, newPerDay: Int, slipEvery: Int, onReviews: (Int) -> Unit = {}): Int {
        var current = plan.copy(goal = goal, newPerDay = newPerDay)
        val chance = Random(1)
        var days = 0
        while (true) {
            val asked = HifzSchedule.day(current, FIRST + days)
            if (asked.isGoalLearned) return days
            onReviews(asked.review.size)
            for (ayah in asked.review + asked.new) {
                val slipped = slipEvery > 0 && chance.nextInt(slipEvery) == 0
                current = current.marked(ayah, if (slipped) HifzMark.SHAKY else HifzMark.SOLID, FIRST + days)
            }
            days++
        }
    }

    @Test
    fun `a juz is learnt in the days promised, also with one slip in five`() {
        val juz = KhatmGoal.JuzRange(30, 30)
        for (newPerDay in listOf(1, 3, 5, 10, 20)) {
            val promised = HifzSchedule.daysToLearn(juz.ayahs.size, newPerDay)
            var most = 0
            assertEquals(promised, daysTaken(juz, newPerDay, slipEvery = 0) { most = maxOf(most, it) })
            assertEquals("a day at most", HifzSchedule.mostToRevise(juz.ayahs.size, newPerDay), most)
            assertEquals(promised, daysTaken(juz, newPerDay, slipEvery = 5))
        }
    }

    @Test
    fun `the whole Quran is learnt in the days promised`() {
        val quran = KhatmGoal.JuzRange(1, 30)
        for (newPerDay in listOf(3, 20)) {
            val promised = HifzSchedule.daysToLearn(QuranMeta.TOTAL_AYAHS, newPerDay)
            assertEquals(promised, daysTaken(quran, newPerDay, slipEvery = 0))
        }
    }

    @Test
    fun `a goal learnt to its end asks only for revision`() {
        var current = plan
        for (day in 0L until 5L) current = current.doneFor(FIRST + day)
        val day = HifzSchedule.day(current, FIRST + 5)
        assertTrue(day.isGoalLearned)
        assertEquals(emptyList<Int>(), day.new)
        assertTrue(day.review.isNotEmpty())
    }

    @Test
    fun `a changed goal keeps what was memorised, and counts only its own`() {
        val begun = plan.doneFor(FIRST)
        val changed = begun.copy(goal = KhatmGoal.Surahs(setOf(112)))
        assertEquals(0, HifzSchedule.day(changed, FIRST + 1).begun)
        assertEquals(3, HifzSchedule.day(changed.copy(goal = plan.goal), FIRST + 1).review.size)
    }

    @Test
    fun `days to learn round up`() {
        assertEquals(5, HifzSchedule.daysToLearn(15, 3))
        assertEquals(6, HifzSchedule.daysToLearn(16, 3))
    }

    @Test
    fun `a plan round trips as text, and nonsense is no plan`() {
        for (goal in listOf(KhatmGoal.WholeQuran, KhatmGoal.JuzRange(28, 30), KhatmGoal.Surahs(setOf(67, 36)))) {
            val stored = plan.copy(goal = goal).doneFor(FIRST)
            assertEquals(stored, HifzPlan.decode(stored.encode()))
        }
        assertEquals(plan.newPerDay, HifzPlan.decode("quran;${plan.newPerDay};5;1;;0")?.newPerDay)
        for (text in listOf(
            "",
            "quran;3;5;1;",
            // Each like a plan but for one thing.
            "quran;0;5;1;;0",
            "quran;3;21;1;;0",
            "quran;three;5;1;;0",
            "quran;3;5;1;;",
            "juz:9-3;3;5;1;;0",
            "quran;3;5;1;1:2:3;0",
            "quran;3;5;1;0:0:1:1:1;0",
            "quran;3;5;1;9999:0:1:1:1;0",
        )) {
            assertNull(text, HifzPlan.decode(text))
        }
    }

    private companion object {
        const val FIRST = 20_000L
    }
}
