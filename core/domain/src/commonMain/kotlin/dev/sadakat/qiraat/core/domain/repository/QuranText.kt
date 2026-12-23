package dev.sadakat.qiraat.core.domain.repository

import dev.sadakat.qiraat.core.domain.model.Ayah
import dev.sadakat.qiraat.core.domain.model.Surah
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Quran text and surah metadata, available offline. */
interface QuranText {

    /** All 114 surahs, in order. */
    suspend fun surahs(): List<Surah>

    /** @throws IllegalArgumentException if [number] is not in 1..114 */
    suspend fun surah(number: Int): Surah

    /** Every ayah of [surah], in order, with Arabic, English and Bangla text. */
    suspend fun ayahs(surah: Int): List<Ayah>

    /**
     * Emits at once, and again when [ayahs] would now give other texts: another translation was chosen, or the
     * chosen one came, went or was updated.
     */
    val editions: Flow<Any?> get() = flowOf(null)
}
