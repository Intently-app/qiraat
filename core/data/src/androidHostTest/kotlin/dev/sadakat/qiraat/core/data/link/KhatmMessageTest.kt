package dev.sadakat.qiraat.core.data.link

import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.core.domain.khatm.KhatmPiece
import dev.sadakat.qiraat.core.domain.khatm.KhatmTracker
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.testing.FakeAudioTimings
import dev.sadakat.qiraat.core.testing.FakeListeningHistory
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.EmptyCoroutineContext

class KhatmMessageTest {

    private val settings = FakeQuranSettings()
    private val tracker = KhatmTracker(
        settings,
        FakeListeningHistory(),
        FakeAudioTimings(defaultDurationMs = 60_000),
        today = { TODAY },
        background = EmptyCoroutineContext,
    )

    @Test
    fun `today and the days after arrive as they are on the phone`() = runTest {
        tracker.save(KhatmGoal.Surahs(setOf(112, 113, 114)), days = 3, nowMs = 1)
        val standing = tracker.standing.first()!!

        val message = KhatmMessage.fromBytes(KhatmMessage.of(standing).toBytes())

        assertEquals(standing.status, message.statusOn(TODAY))
        assertEquals(listOf(KhatmPiece(112, 0, 4), KhatmPiece(113, 0, 1)), message.statusOn(TODAY)?.left)
        // Nothing heard today: tomorrow's portion begins at the same ayah and is longer.
        val tomorrow = message.statusOn(TODAY + 1)!!
        assertEquals(2, tomorrow.day)
        assertEquals(AyahRef(112, 1), tomorrow.first)
        assertTrue(tomorrow.portionLeftMs > standing.status.portionLeftMs)
        assertNull(message.statusOn(TODAY + KhatmMessage.DAYS))
        assertNull(message.statusOn(TODAY - 1))
    }

    @Test
    fun `no plan is a message too`() {
        assertTrue(KhatmMessage.fromBytes(KhatmMessage.of(null).toBytes()).days.isEmpty())
    }

    @Test
    fun `a newer phone may say more, a malformed message is refused`() {
        assertTrue(KhatmMessage.fromBytes("""{"days":[],"more":1}""".encodeToByteArray()).days.isEmpty())
        val day = """"day":1,"number":1,"of":1,"portionHeard":0,"portionLeftMs":0,"goalHeard":0"""
        val bad = listOf("no json", """{"days":[{$day,"left":[[1,2]]}]}""", """{"days":[{$day,"portion":[[1]]}]}""")
        for (text in bad) {
            assertThrows(IllegalArgumentException::class.java) { KhatmMessage.fromBytes(text.encodeToByteArray()) }
        }
    }

    private companion object {
        const val TODAY = 20_000L
    }
}
