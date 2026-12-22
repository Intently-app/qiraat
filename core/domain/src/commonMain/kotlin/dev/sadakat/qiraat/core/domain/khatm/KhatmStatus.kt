package dev.sadakat.qiraat.core.domain.khatm

import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.QuranMeta

/** Ayahs [from]..[to] of [surah], heard in one go; [from] is 0 where the surah's basmala opens it. */
data class KhatmPiece(val surah: Int, val from: Int, val to: Int)

/** Where a plan stands today. */
data class KhatmStatus(
    /** Which day of the plan it is, from 1; past [days] when it takes longer. */
    val day: Int,
    val days: Int,
    /** Today's share, first and last ayah; null once the whole goal has been heard. */
    val first: AyahRef?,
    val last: AyahRef?,
    /** How much of today's share has been heard, 0..1 by listening time. */
    val portionHeard: Float,
    val portionLeftMs: Long,
    /** How much of the goal has been heard, 0..1 by listening time. */
    val goalHeard: Float,
    /** What is left of today's share, in order, from the first ayah not heard yet. */
    val left: List<KhatmPiece>,
) {
    val isGoalHeard: Boolean get() = first == null
    val isPortionHeard: Boolean get() = left.isEmpty()
    val isOverdue: Boolean get() = day > days

    /** Whether [surah]:[ayah] (0 for the basmala) lies in today's share, heard or not. */
    fun holds(surah: Int, ayah: Int): Boolean {
        if (first == null || last == null) return false
        val global = QuranMeta.globalAyah(surah, ayah.coerceAtLeast(1))
        return global in
            QuranMeta.globalAyah(first.surah, first.ayah)..QuranMeta.globalAyah(last.surah, last.ayah)
    }
}
