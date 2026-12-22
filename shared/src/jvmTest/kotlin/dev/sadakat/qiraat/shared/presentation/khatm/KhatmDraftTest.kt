package dev.sadakat.qiraat.shared.presentation.khatm

import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KhatmDraftTest {

    @Test
    fun `the juz range runs forward whichever end moves`() {
        val draft = KhatmDraft(GoalKind.JUZ, juz = 5..10)

        assertEquals(12..12, draft.juzFrom(12).juz)
        assertEquals(3..3, draft.juzTo(3).juz)
        assertEquals(KhatmGoal.JuzRange(7, 10), draft.juzFrom(7).goal)
    }

    @Test
    fun `without a surah chosen there is no goal`() {
        val draft = KhatmDraft(GoalKind.SURAHS)

        assertNull(draft.goal)
        assertEquals(KhatmGoal.Surahs(setOf(36)), draft.toggled(36).goal)
        assertNull(draft.toggled(36).toggled(36).goal)
    }

    @Test
    fun `an edit starts from the plan's goal`() {
        val goals = listOf(KhatmGoal.WholeQuran, KhatmGoal.JuzRange(2, 4), KhatmGoal.Surahs(setOf(1, 2)))

        for (goal in goals) assertEquals(goal, KhatmDraft.of(goal).goal)
        assertEquals(KhatmGoal.WholeQuran, KhatmDraft.of(null).goal)
    }
}
