package dev.sadakat.qiraat.core.domain.repository

import dev.sadakat.qiraat.core.domain.model.TajweedMark

/** Where the rules of tajweed apply in the Quran's text, available offline. */
fun interface TajweedMarks {

    /** The marks of [surah] by ayah, each ayah's in order and none over another. */
    suspend fun marks(surah: Int): Map<Int, List<TajweedMark>>
}
