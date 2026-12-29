package dev.sadakat.qiraat.core.domain.model

enum class Revelation { MECCAN, MEDINAN }

data class Surah(
    val number: Int,
    /** e.g. "سُورَةُ ٱلْفَاتِحَةِ" */
    val nameArabic: String,
    /** Transliterated, e.g. "Al-Faatiha" */
    val nameEnglish: String,
    /** e.g. "The Opening" */
    val meaningEnglish: String,
    val ayahCount: Int,
    val revelation: Revelation,
) {
    /**
     * The Arabic name without its leading word "سُورَةُ" (surah), e.g. "ٱلْفَاتِحَةِ": for lists and
     * cards, where the word would only repeat on every row.
     */
    val nameArabicShort: String get() = nameArabic.removePrefix(SURAH_WORD).trim()

    fun globalAyah(ayah: Int): Int = QuranMeta.globalAyah(number, ayah)

    private companion object {
        const val SURAH_WORD = "سُورَةُ"
    }
}

data class Ayah(
    val surah: Int,
    val number: Int,
    val globalNumber: Int,
    /** Uthmani script */
    val arabic: String,
    /** Saheeh International */
    val english: String,
    /** Muhiuddin Khan */
    val bangla: String,
    /** This ayah in the translation the user chose to read, when it isn't the recitation's own. */
    val chosen: TranslatedAyah? = null,
) {
    /**
     * The meaning beside [track]'s recitation: the [chosen] translation, or the text the recording reads
     * (every Bangla voice shows [bangla]). Null for Arabic, which has none of its own.
     */
    fun translation(track: Track): String? = when (track.language) {
        Language.ENGLISH -> chosen?.text ?: english
        Language.BANGLA -> chosen?.text ?: bangla
        Language.ARABIC -> chosen?.text
    }

    /** The meaning to read in [mode]: as [translation], and English beside the Arabic alone. */
    fun meaning(mode: RecitationMode): String = translation(mode.translation ?: Track.ENGLISH).orEmpty()

    /** Who the [translation] beside [track]'s recitation is by; null where there is none. */
    fun credit(track: Track): String? = chosen?.source?.credit ?: when (track.language) {
        Language.ENGLISH -> "Saheeh International"
        Language.BANGLA -> "Muhiuddin Khan"
        Language.ARABIC -> null
    }
}

/** An ayah's [text] in a translation, as published, whose it is, and the translator's [footnotes] to it. */
data class TranslatedAyah(val text: String, val source: TranslationSource, val footnotes: String? = null)

/** A position in the Quran. [ayah] 0 means the basmala played before verse 1. */
data class AyahRef(val surah: Int, val ayah: Int)
