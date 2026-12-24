package dev.sadakat.qiraat.core.domain.repository

/** The languages the ayahs are explained in. */
enum class TafsirLanguage { ENGLISH, BANGLA }

/** What the ayahs from [firstAyah] to [lastAyah] mean, explained together. */
data class AyahExplanation(val firstAyah: Int, val lastAyah: Int, val text: String)

/** A concise explanation (tafsir) of the Quran, available offline. */
fun interface Tafsir {

    /** The explanations of [surah] in order; an ayah may have none. */
    suspend fun explanations(surah: Int, language: TafsirLanguage): List<AyahExplanation>
}
