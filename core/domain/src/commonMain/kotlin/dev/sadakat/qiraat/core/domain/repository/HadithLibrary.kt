package dev.sadakat.qiraat.core.domain.repository

import dev.sadakat.qiraat.core.domain.hadith.Hadith
import dev.sadakat.qiraat.core.domain.hadith.HadithLanguage
import dev.sadakat.qiraat.core.domain.hadith.HadithTitle
import dev.sadakat.qiraat.core.domain.hadith.HadithTopic

/**
 * The hadith, fetched as they are opened and kept for offline. Every answer is null when it is neither kept nor
 * to be had now.
 */
interface HadithLibrary {

    /** Every topic, the widest ones first among their equals. */
    suspend fun topics(language: HadithLanguage): List<HadithTopic>?

    /** The hadith of [topic] and of the topics within it. */
    suspend fun titles(language: HadithLanguage, topic: Int): List<HadithTitle>?

    suspend fun hadith(language: HadithLanguage, id: Int): Hadith?
}
