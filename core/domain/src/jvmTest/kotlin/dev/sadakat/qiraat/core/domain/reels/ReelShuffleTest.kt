package dev.sadakat.qiraat.core.domain.reels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ReelShuffleTest {

    private val passages = ReelPassages.all

    @Test
    fun `a round offers every passage exactly once`() {
        val order = ReelShuffle.shuffle(passages, { false }, Random(7))
        assertEquals(passages.size, order.size)
        assertEquals(passages.indices.toSet(), order.toSet())
    }

    @Test
    fun `the same seed shuffles the same way`() {
        assertEquals(
            ReelShuffle.shuffle(passages, { false }, Random(42)),
            ReelShuffle.shuffle(passages, { false }, Random(42)),
        )
    }

    @Test
    fun `passages not yet heard tend to come first`() {
        val unheard = passages.filterIndexed { i, _ -> i % 2 == 0 }.toSet()
        val order = ReelShuffle.shuffle(passages, { it !in unheard }, Random(3))
        val firstHundred = order.take(100).count { passages[it] in unheard }
        assertTrue("$firstHundred of the first 100 unheard", firstHundred > 55)
    }

    @Test
    fun `heavier passages tend to come earlier`() {
        val favoured = passages.indices.filter { passages[it].weight > 1f }.toSet()
        val share = favoured.size.toFloat() / passages.size
        val order = ReelShuffle.shuffle(passages, { true }, Random(11))
        val early = order.take(300).count { it in favoured } / 300f
        assertTrue("early share $early vs overall $share", early > share)
    }

    @Test
    fun `neighbours come from different surahs where possible`() {
        val order = ReelShuffle.shuffle(passages, { true }, Random(5))
        val sameSurah = order.zipWithNext().count { (a, b) -> passages[a].surah == passages[b].surah }
        assertTrue("$sameSurah back to back", sameSurah < 5)
    }

    @Test
    fun `the queue walks its order and knows its end`() {
        val queue = ReelQueue(order = listOf(2, 0, 1), position = 1)
        assertEquals(passages[0], queue.passageAt(0))
        assertEquals(passages[1], queue.passageAt(1))
        assertEquals(passages[2], queue.passageAt(-1))
        assertNull(queue.passageAt(2))
    }

    @Test
    fun `a queue encodes and decodes`() {
        val queue = ReelQueue(order = listOf(5, 3, 9), position = 2, round = 4)
        assertEquals(queue, ReelQueue.decode(queue.encode()))
        assertNull(ReelQueue.decode("garbage"))
        assertNull(ReelQueue.decode("1;9;1,2"))
    }

    @Test
    fun `an order from another table does not fit`() {
        assertTrue(ReelQueue(passages.indices.toList()).fits())
        assertTrue(!ReelQueue(listOf(0, 1)).fits())
    }

    @Test
    fun `the next round starts afresh`() {
        val next = ReelShuffle.nextRound(ReelQueue(listOf(0), position = 1, round = 2), passages, { true }, Random(1))
        assertEquals(3, next.round)
        assertEquals(0, next.position)
        assertEquals(passages.size, next.order.size)
    }

    @Test
    fun `a stored queue that is not one decodes to nothing`() {
        listOf("x;0;1,2", "1;y;1,2", "1;0;1,z", "1;-1;1,2", "1;0", "").forEach { text ->
            assertNull(text, ReelQueue.decode(text))
        }
        assertEquals(ReelQueue(listOf(1, 2), position = 2), ReelQueue.decode("1;2;1,2"))
    }

    @Test
    fun `an order pointing past the table does not fit`() {
        val order = passages.indices.toMutableList().apply { this[0] = passages.size }
        assertTrue(!ReelQueue(order).fits())
    }

    @Test
    fun `neighbours of one surah stay together when nothing else is near`() {
        val sameSurah = listOf(ReelPassage(2, 1, 5), ReelPassage(2, 6, 7), ReelPassage(2, 8, 12))
        assertEquals(listOf(0, 1, 2), ReelShuffle.spreadSurahs(listOf(0, 1, 2), sameSurah))
        val mixed = listOf(ReelPassage(2, 1, 5), ReelPassage(2, 6, 7), ReelPassage(3, 1, 9))
        assertEquals(listOf(0, 2, 1), ReelShuffle.spreadSurahs(listOf(0, 1, 2), mixed))
    }
}
