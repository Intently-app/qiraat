package dev.sadakat.qiraat.watch

import dev.sadakat.qiraat.core.data.link.KhatmMessage
import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.core.domain.khatm.KhatmTracker
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.testing.FakeAudioTimings
import dev.sadakat.qiraat.core.testing.FakeListeningHistory
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.EmptyCoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
class KhatmSyncTest {

    private val settings = FakeQuranSettings()
    private val history = FakeListeningHistory()
    private val timings = FakeAudioTimings(defaultDurationMs = 60_000)
    private val sent = mutableListOf<KhatmMessage>()
    private var today = 20_000L

    private fun TestScope.start() {
        KhatmSync(settings, history, timings, sent::add).start(backgroundScope, EmptyCoroutineContext) { today }
        settle()
    }

    private fun TestScope.settle() {
        advanceTimeBy(KhatmSync.PUBLISH_AFTER_MS + 1)
        runCurrent()
    }

    private suspend fun plan() = KhatmTracker(settings, history, timings, { today }, EmptyCoroutineContext)
        .save(KhatmGoal.Surahs(setOf(112)), days = 2, nowMs = 1)

    @Test
    fun `without a plan the watch is told so once`() = runTest {
        start()
        history.recordHeard(AyahRef(1, 1), atMs = 2)
        settle()

        assertTrue(sent.single().days.isEmpty())
    }

    @Test
    fun `the plan goes out when it is made, heard from, and ended`() = runTest {
        start()
        plan()
        settle()
        assertEquals(AyahRef(112, 1), sent.last().statusOn(today)?.first)

        // Several ayahs in a row are one message.
        history.recordHeard(AyahRef(112, 1), atMs = 2)
        runCurrent()
        history.recordHeard(AyahRef(112, 2), atMs = 3)
        settle()
        assertEquals(3, sent.size)
        assertTrue(sent.last().statusOn(today)!!.isPortionHeard)

        settings.setKhatmPlan(null)
        settle()
        assertEquals(4, sent.size)
        assertTrue(sent.last().days.isEmpty())
    }

    @Test
    fun `a new day goes out by itself`() = runTest {
        plan()
        start()
        today++
        advanceTimeBy(60_000)
        settle()

        assertEquals(2, sent.last().statusOn(today)?.day)
    }
}
