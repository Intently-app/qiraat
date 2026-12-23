package dev.sadakat.qiraat.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TajweedTest {

    @Test
    fun `a mark over two words is cut at each one's edge`() {
        val marks = listOf(TajweedMark(1, 2, TajweedRule.QALQALAH), TajweedMark(3, 7, TajweedRule.IDGHAM))
        assertEquals(
            listOf(TajweedMark(1, 2, TajweedRule.QALQALAH), TajweedMark(3, 4, TajweedRule.IDGHAM)),
            marks.within(0..3),
        )
        assertEquals(listOf(TajweedMark(0, 2, TajweedRule.IDGHAM)), marks.within(5..9))
        assertEquals(emptyList<TajweedMark>(), marks.within(8..9))
    }
}
