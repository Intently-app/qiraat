package dev.sadakat.qiraat.core.domain.model

/**
 * A translation the user can download to read. Its text is shown exactly as published, with [translator]
 * and the publisher beside it.
 */
data class TranslationPack(
    /** Its name at QuranEnc.com, where it comes from. */
    val key: String,
    /** The language as an ISO 639-1 code, for its script and its fonts. */
    val language: String,
    /** The language in its own words, e.g. "اردو". */
    val name: String,
    /** The language in English, e.g. "Urdu". */
    val nameEnglish: String,
    val translator: String,
)

/** Which [version] of which [pack] a text is from. */
data class TranslationSource(val pack: TranslationPack, val version: String) {
    /** "Muhammad Junagarhi, QuranEnc.com, 1.1.0": what the publisher asks to stand beside its text. */
    val credit: String get() = "${pack.translator}, QuranEnc.com, $version"
}

/**
 * The translations offered: those QuranEnc.com lists whose page lets others publish them, unchanged and with
 * their source (README, "Translations"). Add one only after reading its page.
 */
object TranslationPacks {
    val all: List<TranslationPack> = listOf(
        TranslationPack("urdu_junagarhi", "ur", "اردو", "Urdu", "Muhammad Junagarhi"),
        TranslationPack("indonesian_affairs", "id", "Bahasa Indonesia", "Indonesian", "Ministry of Religious Affairs"),
        TranslationPack("turkish_rwwad", "tr", "Türkçe", "Turkish", "Rowwad Translation Center"),
        TranslationPack("hindi_omari", "hi", "हिन्दी", "Hindi", "Azizul Haq Al-Omari"),
        TranslationPack("french_rashid", "fr", "Français", "French", "Rachid Maach"),
        TranslationPack("spanish_garcia", "es", "Español", "Spanish", "Isa Garcia"),
        TranslationPack("german_rwwad", "de", "Deutsch", "German", "Rowwad Translation Center"),
        TranslationPack("bengali_rwwad", "bn", "বাংলা", "Bangla", "Rowwad Translation Center"),
        TranslationPack("english_rwwad", "en", "English", "English", "Rowwad Translation Center"),
    )

    /** The pack with [key]; null for none, or one this version doesn't know. */
    fun of(key: String?): TranslationPack? = all.firstOrNull { it.key == key }
}
