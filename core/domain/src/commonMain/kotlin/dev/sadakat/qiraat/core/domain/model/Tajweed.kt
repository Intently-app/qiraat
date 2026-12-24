package dev.sadakat.qiraat.core.domain.model

/** A rule of tajweed (Hafs) that a letter is coloured for. */
enum class TajweedRule {
    /** Written, but not read: hamzat al-wasl, a sun letter's lam. */
    SILENT,

    /** Madd: a vowel held for as many counts as the name says. */
    MADD_2,
    MADD_2_4_6,
    MADD_4_5,
    MADD_6,
    GHUNNAH,
    IDGHAM,
    IKHFA,
    IQLAB,
    QALQALAH,
}

/** [rule] on the characters from [start] until [end] of an ayah's Arabic. */
data class TajweedMark(val start: Int, val end: Int, val rule: TajweedRule)

/** The marks within [range], counted from its start; one that reaches over its edge is cut there. */
fun List<TajweedMark>.within(range: IntRange): List<TajweedMark> = mapNotNull { mark ->
    val start = maxOf(mark.start, range.first)
    val end = minOf(mark.end, range.last + 1)
    if (start < end) TajweedMark(start - range.first, end - range.first, mark.rule) else null
}
