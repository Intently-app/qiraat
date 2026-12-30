package dev.sadakat.qiraat.core.domain.hadith

import dev.sadakat.qiraat.core.domain.repository.HadithLibrary

/** Of a [library]'s hadith, the lists hold only those its source grades sahih; a topic without any is left out. */
class SahihHadith(private val library: HadithLibrary) : HadithLibrary by library {

    override suspend fun topics(language: HadithLanguage): List<HadithTopic>? = library.topics(language)
        ?.map { it.copy(count = HadithNumbers.count(it.id, language)) }
        ?.filter { it.count > 0 }

    override suspend fun titles(language: HadithLanguage, topic: Int): List<HadithTitle>? =
        library.titles(language, topic)?.filter { it.id in HadithNumbers }
}
