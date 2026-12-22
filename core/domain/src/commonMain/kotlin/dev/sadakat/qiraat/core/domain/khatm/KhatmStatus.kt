package dev.sadakat.qiraat.core.domain.khatm

import dev.sadakat.qiraat.core.domain.model.AyahRef

/** Ayahs [from]..[to] of [surah], heard in one go; [from] is 0 where the surah's basmala opens it. */
data class KhatmPiece(val surah: Int, val from: Int, val to: Int)

/** Where a plan stands today. */
data class KhatmStatus(
    /** Which day of the plan it is, from 1; past [days] when it takes longer. */
    val day: Int,
    val days: Int,
    /**
     * Today's share, heard or not, in order; empty once the whole goal has been heard. The surahs of a
     * goal may lie far apart: what is between them is no part of it.
     */
    val portion: List<KhatmPiece>,
    /** How much of today's share has been heard, 0..1 by listening time. */
    val portionHeard: Float,
    val portionLeftMs: Long,
    /** How much of the goal has been heard, 0..1 by listening time. */
    val goalHeard: Float,
    /** What is left of today's share, in order, from the first ayah not heard yet. */
    val left: List<KhatmPiece>,
) {
    val isGoalHeard: Boolean get() = portion.isEmpty()
    val isPortionHeard: Boolean get() = left.isEmpty()
    val isOverdue: Boolean get() = day > days

    val first: AyahRef? get() = portion.firstOrNull()?.let { AyahRef(it.surah, it.from.coerceAtLeast(1)) }
    val last: AyahRef? get() = portion.lastOrNull()?.let { AyahRef(it.surah, it.to) }

    /** Today's share runs on from surah to surah, so that its first and last ayah say what it is. */
    val isUnbroken: Boolean get() = portion.zipWithNext().all { (one, next) -> next.surah == one.surah + 1 }

    /** Whether [surah]:[ayah] (0 for the basmala) lies in today's share, heard or not. */
    fun holds(surah: Int, ayah: Int): Boolean = portion.any { it.surah == surah && ayah in it.from..it.to }
}
