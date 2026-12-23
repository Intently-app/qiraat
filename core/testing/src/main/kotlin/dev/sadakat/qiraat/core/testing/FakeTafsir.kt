package dev.sadakat.qiraat.core.testing

import dev.sadakat.qiraat.core.domain.repository.AyahExplanation
import dev.sadakat.qiraat.core.domain.repository.Tafsir
import dev.sadakat.qiraat.core.domain.repository.TafsirLanguage

/** [Tafsir] from [byLanguage], the same for every surah. Set [failure] to make every call throw it. */
class FakeTafsir(var byLanguage: Map<TafsirLanguage, List<AyahExplanation>> = emptyMap()) : Tafsir {
    var failure: Throwable? = null

    override suspend fun explanations(surah: Int, language: TafsirLanguage): List<AyahExplanation> {
        failure?.let { throw it }
        return byLanguage[language].orEmpty()
    }
}
