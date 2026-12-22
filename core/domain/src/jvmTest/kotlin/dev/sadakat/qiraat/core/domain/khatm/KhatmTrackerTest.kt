package dev.sadakat.qiraat.core.domain.khatm

import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.testing.FakeAudioTimings
import dev.sadakat.qiraat.core.testing.FakeListeningHistory
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.EmptyCoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
class KhatmTrackerTest {

    private val settings = FakeQuranSettings(mode = RecitationMode.ARABIC_ENGLISH)
    private val history = FakeListeningHistory()
    private val timings = FakeAudioTimings(defaultDurationMs = 30_000)
    private var today = 20_000L
    private val tracker = KhatmTracker(settings, history, timings, { today }, EmptyCoroutineContext)

    /** 15 short ayahs. */
    private val lastThree = KhatmGoal.Surahs(setOf(112, 113, 114))

    private suspend fun standing() = tracker.standing.filterNotNull().first()

    private suspend fun hear(surah: Int, ayahs: IntRange) =
        ayahs.forEach { history.recordHeard(AyahRef(surah, it), atMs = 2_000) }

    @Test
    fun `without a plan it stands nowhere`() = runTest {
        assertNull(tracker.standing.first())
    }

    @Test
    fun `a day is so much listening in the recitation chosen`() = runTest {
        assertEquals(5 * 60_000L, tracker.dailyMs(lastThree, days = 3).first())
        settings.setMode(RecitationMode.ARABIC_ONLY)
        assertEquals(5 * 30_000L, tracker.dailyMs(lastThree, days = 3).first())
        // Files of unknown length count as ordinary ayahs, not as nothing.
        timings.defaultDurationMs = null
        assertTrue(tracker.dailyMs(lastThree, days = 3).first() > 0)
    }

    @Test
    fun `a new day's share is stored, and the days ahead can be told`() = runTest {
        tracker.save(lastThree, days = 3, nowMs = 1_000)
        assertEquals(1, standing().status.day)

        today++
        val next = standing()
        assertEquals(2, next.status.day)
        assertEquals(today, settings.khatmPlan.first()?.portion?.day)
        // With nothing heard, all 15 ayahs are left for the last day.
        assertEquals(15 * 60_000L, next.inDays(1).portionLeftMs)
        assertEquals(3, next.inDays(1).day)
    }

    /** Home and the watch's sync each follow the plan, and each looks at the day at its own moment. */
    @Test
    fun `two that follow the plan over midnight store the new day once`() = runTest {
        tracker.save(lastThree, days = 3, nowMs = 1_000)
        standing()
        var writes = 0
        val slow = object : QuranSettings by settings {
            override suspend fun setKhatmPlan(plan: KhatmPlan?) {
                writes++
                delay(10)
                settings.setKhatmPlan(plan)
            }
        }
        repeat(2) {
            val follower = KhatmTracker(slow, history, timings, { today }, EmptyCoroutineContext)
            backgroundScope.launch { follower.standing.collect {} }
            advanceTimeBy(30_000)
        }
        today++
        advanceTimeBy(3 * 60_000)

        assertEquals(today, settings.khatmPlan.first()?.portion?.day)
        assertTrue("$writes writes", writes in 1..2)
    }

    @Test
    fun `saving changes the plan being heard, and begins one that was heard again`() = runTest {
        tracker.save(lastThree, days = 1, nowMs = 1_000)
        hear(112, 1..4)
        tracker.save(lastThree, days = 2, nowMs = 3_000)
        assertEquals(1_000L, standing().plan.startedAtMs)
        assertEquals(4 / 15f, standing().status.goalHeard, 0.001f)

        hear(113, 1..5)
        hear(114, 1..6)
        assertTrue(standing().status.isGoalHeard)

        tracker.save(lastThree, days = 2, nowMs = 4_000)
        assertEquals(4_000L, standing().plan.startedAtMs)
        assertEquals(0f, standing().status.goalHeard)
    }

    @Test
    fun `a history that was forgotten starts the hearing over`() = runTest {
        hear(112, 1..4)
        tracker.save(lastThree, days = 1, nowMs = 1_000)
        history.reset(5_000)

        assertEquals(5_000L, standing().plan.startedAtMs)
        hear(112, 1..1)
        assertEquals(1 / 15f, standing().status.goalHeard, 0.001f)
        assertFalse(standing().status.isGoalHeard)
    }
}
