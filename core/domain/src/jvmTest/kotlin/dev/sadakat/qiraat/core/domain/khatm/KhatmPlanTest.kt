package dev.sadakat.qiraat.core.domain.khatm

import dev.sadakat.qiraat.core.domain.model.QuranMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KhatmPlanTest {

    @Test
    fun `a plan survives being stored`() {
        val heardBefore = List(QuranMeta.TOTAL_AYAHS) { if (it < 293) 3 else 0 }
        val plans = listOf(
            KhatmPlan(KhatmGoal.WholeQuran, 30, 20_000, 5, heardBefore, KhatmPortion(20_001, 8, 200)),
            KhatmPlan(KhatmGoal.JuzRange(1, 30), 365, 20_000, 5, heardBefore),
            KhatmPlan(KhatmGoal.Surahs(setOf(36, 1)), 1, -1, 5),
        )
        for (plan in plans) {
            val stored = KhatmPlan.decode(plan.encode())!!
            assertEquals(plan, stored)
            assertEquals(plan.goal, stored.goal)
            assertEquals(plan.heardBefore, stored.heardBefore)
            assertEquals(plan.portion, stored.portion)
        }
        assertTrue(plans.first().encode().length < 80)
    }

    @Test
    fun `anything else is no plan`() {
        val bad = listOf(
            "",
            "quran;30;20000;5;",
            "quran;0;20000;5;;",
            "quran;x;20000;5;;",
            "juz:5-3;7;20000;5;;",
            "juz:1-31;7;20000;5;;",
            "surahs:;7;20000;5;;",
            "surahs:115;7;20000;5;;",
            "quran;30;20000;5;1,2;",
            "quran;30;20000;5;1,9,2;",
            "quran;30;20000;5;;3",
        )
        for (text in bad) assertNull(text, KhatmPlan.decode(text))
    }

    @Test
    fun `the goals hold the right ayahs`() {
        assertEquals((1..6236).toList(), KhatmGoal.WholeQuran.ayahs)
        assertEquals((1..6236).toList(), KhatmGoal.JuzRange(1, 30).ayahs)
        assertEquals((149..259).toList(), KhatmGoal.JuzRange(2, 2).ayahs)
        assertEquals((1..7) + (6231..6236), KhatmGoal.Surahs(setOf(114, 1)).ayahs)
    }
}
