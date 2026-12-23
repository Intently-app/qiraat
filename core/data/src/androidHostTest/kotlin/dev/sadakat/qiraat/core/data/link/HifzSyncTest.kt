package dev.sadakat.qiraat.core.data.link

import dev.sadakat.qiraat.core.domain.hifz.HifzMark
import dev.sadakat.qiraat.core.domain.hifz.HifzPlan
import dev.sadakat.qiraat.core.domain.hifz.HifzSchedule
import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HifzSyncTest {

    /** What one device left for the other: the latest item, as the data layer keeps it. */
    private class Item(var bytes: ByteArray? = null)

    private class Channel(private val out: Item, private val into: Item) : HifzChannel {
        override suspend fun received() = listOfNotNull(into.bytes?.let(HifzMessage::fromBytes))
        override suspend fun publish(message: HifzMessage) {
            out.bytes = message.toBytes()
        }
    }

    private val fromPhone = Item()
    private val fromWatch = Item()
    private val phone = FakeQuranSettings()
    private val watch = FakeQuranSettings()
    private val phoneSync = HifzSync(phone, Channel(fromPhone, fromWatch), HifzSync.Side.PHONE)
    private val watchSync = HifzSync(watch, Channel(fromWatch, fromPhone), HifzSync.Side.WATCH)

    private val plan = HifzPlan(KhatmGoal.Surahs(setOf(112)), 3, 5, lastSurahFirst = false, startedAt = 1)
    private val ayahs = plan.order

    private fun FakeQuranSettings.mark(ayah: Int, mark: HifzMark, day: Long) {
        hifzPlan.value = HifzSchedule.marked(hifzPlan.value!!, ayah, mark, day)
    }

    /** Both devices near each other for a while: every item reaches the other side. */
    private suspend fun TestScope.meet() = repeat(3) {
        advanceTimeBy(HifzSync.PUBLISH_AFTER_MS + 1)
        runCurrent()
        fromPhone.bytes?.let { watchSync.receive(HifzMessage.fromBytes(it)) }
        fromWatch.bytes?.let { phoneSync.receive(HifzMessage.fromBytes(it)) }
    }

    @Test
    fun `the plan reaches the watch, and what both mark apart comes together`() = runTest {
        phone.hifzPlan.value = plan
        phoneSync.start(backgroundScope)
        watchSync.start(backgroundScope)
        meet()
        assertEquals(plan, watch.hifzPlan.value)

        phone.mark(ayahs[0], HifzMark.SOLID, 10)
        watch.mark(ayahs[1], HifzMark.SHAKY, 10)
        meet()

        assertEquals(setOf(ayahs[0], ayahs[1]), phone.hifzPlan.value!!.records.keys)
        assertEquals(phone.hifzPlan.value, watch.hifzPlan.value)
    }

    @Test
    fun `an ended plan ends on the watch, and its marks don't come back into a new one`() = runTest {
        phone.hifzPlan.value = plan
        phoneSync.start(backgroundScope)
        watchSync.start(backgroundScope)
        meet()
        watch.mark(ayahs[0], HifzMark.SOLID, 10)
        phone.hifzPlan.value = null
        meet()
        assertNull(phone.hifzPlan.value)
        assertNull(watch.hifzPlan.value)

        val next = plan.copy(startedAt = 2)
        phone.hifzPlan.value = next
        meet()
        assertEquals(next, phone.hifzPlan.value)
        assertEquals(next, watch.hifzPlan.value)
    }

    @Test
    fun `what came while the app was away is taken in at start`() = runTest {
        phone.hifzPlan.value = plan
        fromWatch.bytes = HifzMessage(HifzSchedule.marked(plan, ayahs[0], HifzMark.SOLID, 10)).toBytes()
        phoneSync.start(backgroundScope)
        runCurrent()

        assertEquals(setOf(ayahs[0]), phone.hifzPlan.value!!.records.keys)
    }

    @Test
    fun `a plan this app can't read is refused, not taken for none`() {
        assertThrows(IllegalArgumentException::class.java) {
            HifzMessage.fromBytes("{\"encoded\":\"from the future\"}".encodeToByteArray())
        }
        assertThrows(IllegalArgumentException::class.java) { HifzMessage.fromBytes("nonsense".encodeToByteArray()) }
    }
}
