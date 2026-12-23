package dev.sadakat.qiraat.core.data.translation

import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.TranslatedAyah
import dev.sadakat.qiraat.core.domain.model.TranslationSource
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Reads QuranEnc.com's answers. Anything unexpected is an [IllegalArgumentException]. */
internal object QuranEncParser {

    @Serializable
    private data class Listing(val translations: List<Entry>)

    @Serializable
    private data class Entry(val key: String, val version: String)

    @Serializable
    private data class SurahAnswer(val result: List<AyahAnswer>)

    @Serializable
    private data class AyahAnswer(
        val sura: String,
        val aya: String,
        val translation: String,
        val footnotes: String? = null,
    )

    private val json = Json { ignoreUnknownKeys = true }

    // A version names a folder, so it may hold nothing that leads elsewhere.
    private val versionForm = Regex("[0-9A-Za-z][0-9A-Za-z._-]*")

    /** The current version of every translation, by key. */
    fun versions(answer: String): Map<String, String> = json.decodeFromString<Listing>(answer).translations
        .filter { versionForm.matches(it.version) }
        .associate { it.key to it.version }

    /** Every ayah of [surah], in order, none missing and none empty, as [source]'s. */
    fun ayahs(answer: String, surah: Int, source: TranslationSource): List<TranslatedAyah> {
        val ayahs = json.decodeFromString<SurahAnswer>(answer).result
        require(ayahs.size == QuranMeta.ayahCount(surah)) { "${ayahs.size} ayahs for surah $surah" }
        return ayahs.mapIndexed { index, ayah ->
            require(ayah.sura.toInt() == surah && ayah.aya.toInt() == index + 1) { "Out of order at ${ayah.aya}" }
            require(ayah.translation.isNotBlank()) { "No text for $surah:${ayah.aya}" }
            TranslatedAyah(ayah.translation.trim(), source, ayah.footnotes?.trim()?.takeIf { it.isNotEmpty() })
        }
    }
}
