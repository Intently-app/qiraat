package dev.sadakat.qiraat.core.domain.model

/** The language a [Track] is spoken in. */
enum class Language { ARABIC, ENGLISH, BANGLA }

/**
 * One audio recording of the Quran, verse by verse. [code] is stable: used in media ids, download ids and
 * messages. [artist] is who the system's player credits for it.
 */
enum class Track(val code: String, val language: Language, val artist: String) {
    /** Mishary Alafasy. */
    ARABIC("ar", Language.ARABIC, "Mishary Alafasy"),

    /** Saheeh International, read by Ibrahim Walk. */
    ENGLISH("en", Language.ENGLISH, "Saheeh International"),

    /** Islamic Foundation's translation, cut from the Alafasy + Bangla recording. */
    BANGLA("bn", Language.BANGLA, "Bangla translation"),

    /** Abdul Basit, mujawwad: the Arabic of Sayed Ismat Toha's recording. */
    ARABIC_BASIT_MUJAWWAD("ar.basit", Language.ARABIC, "Abdul Basit Abdus Samad"),

    /** Sayed Ismat Toha reading Hafiz Munir Uddin Ahmad's translation, cut from his recording with Abdul Basit. */
    BANGLA_TOHA("bn.toha", Language.BANGLA, "Sayed Ismat Toha"),

    /** Abdur-Rahman As-Sudais: the reciter of Shareef Baezeed Mahmood's recording. */
    ARABIC_SUDAIS("ar.sudais", Language.ARABIC, "Abdur-Rahman As-Sudais"),

    /** Mahmoud Khalil Al-Husary. */
    ARABIC_HUSARY("ar.husary", Language.ARABIC, "Mahmoud Khalil Al-Husary"),

    /** Al-Husary's teaching recitation: slower, each letter drawn out. */
    ARABIC_HUSARY_MUALLIM("ar.husary-muallim", Language.ARABIC, "Mahmoud Khalil Al-Husary"),

    /** Muhammad Siddiq Al-Minshawi. */
    ARABIC_MINSHAWI("ar.minshawi", Language.ARABIC, "Muhammad Siddiq Al-Minshawi"),

    /** Shareef Baezeed Mahmood, cut from his recording with Sudais. */
    BANGLA_BAEZEED("bn.baezeed", Language.BANGLA, "Shareef Baezeed Mahmood"),
    ;

    val isArabic: Boolean get() = language == Language.ARABIC

    companion object {
        fun fromCode(code: String): Track? = entries.firstOrNull { it.code == code }
    }
}

/**
 * Who reads the Bangla in [RecitationMode.ARABIC_BANGLA], with the Arabic reciter of their recording,
 * which plays with them. [code] is stable: it is stored in the settings and sent to the watch.
 */
enum class BanglaVoice(val code: String, val arabic: Track, val bangla: Track) {
    ISLAMIC_FOUNDATION("if", Track.ARABIC, Track.BANGLA),
    SAYED_ISMAT_TOHA("toha", Track.ARABIC_BASIT_MUJAWWAD, Track.BANGLA_TOHA),
    SHAREEF_BAEZEED_MAHMOOD("baezeed", Track.ARABIC_SUDAIS, Track.BANGLA_BAEZEED),
    ;

    companion object {
        val DEFAULT = ISLAMIC_FOUNDATION

        fun fromCode(code: String): BanglaVoice? = entries.firstOrNull { it.code == code }
    }
}

/**
 * Who recites in [RecitationMode.ARABIC_ONLY]. [code] is stable: it is stored in the settings and sent to
 * the watch. (A translation is heard after the reciter it was recorded or timed with.)
 */
enum class ArabicReciter(val code: String, val track: Track) {
    ALAFASY("alafasy", Track.ARABIC),
    HUSARY("husary", Track.ARABIC_HUSARY),
    HUSARY_MUALLIM("husary-muallim", Track.ARABIC_HUSARY_MUALLIM),
    MINSHAWI("minshawi", Track.ARABIC_MINSHAWI),
    ;

    companion object {
        val DEFAULT = ALAFASY

        fun fromCode(code: String): ArabicReciter? = entries.firstOrNull { it.code == code }
    }
}

/** The listener's choice of voices: [arabic] for Arabic only, [bangla] for Arabic + Bangla. */
data class Voices(val arabic: ArabicReciter = ArabicReciter.DEFAULT, val bangla: BanglaVoice = BanglaVoice.DEFAULT)

/** What plays for each ayah, in order. */
enum class RecitationMode(val label: String) {
    ARABIC_ONLY("Arabic"),
    ARABIC_ENGLISH("Arabic + English"),
    ARABIC_BANGLA("Arabic + Bangla"),
    ;

    /** The recordings played for each ayah, in order, by the chosen [voices]. */
    fun tracks(voices: Voices): List<Track> = when (this) {
        ARABIC_ONLY -> listOf(voices.arabic.track)
        ARABIC_ENGLISH -> listOf(Track.ARABIC, Track.ENGLISH)
        ARABIC_BANGLA -> listOf(voices.bangla.arabic, voices.bangla.bangla)
    }

    /** Whose text is shown as the translation ([Track.ENGLISH] or [Track.BANGLA]), or null for Arabic only. */
    val translation: Track?
        get() = when (this) {
            ARABIC_ONLY -> null
            ARABIC_ENGLISH -> Track.ENGLISH
            ARABIC_BANGLA -> Track.BANGLA
        }
}
