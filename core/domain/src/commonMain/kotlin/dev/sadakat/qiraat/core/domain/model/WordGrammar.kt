package dev.sadakat.qiraat.core.domain.model

/** What kind of word a word is; from [DOER] on, the kinds of noun made from a verb. */
enum class WordKind {
    /** The name of Allah: named, and not taken apart. */
    ALLAH,
    VERB,
    NOUN,
    PARTICLE,

    /** A word that never changes its ending: a pronoun, "who", "this". */
    FIXED,
    DOER,
    DONE_TO,
    QUALITY,
    INTENSIVE,
    MORE_MOST,
    ACTION,
    PLACE,
    TIME,
}

enum class VerbTense { PAST, PRESENT, COMMAND }

enum class GrammaticalGender { MASCULINE, FEMININE }

enum class GrammaticalNumber { SINGULAR, DUAL, PLURAL }

/** Whom a verb is for; [gender] is null in the first person, which has one form for both. */
data class VerbPerson(val person: Int, val gender: GrammaticalGender?, val number: GrammaticalNumber)

/** One word of the Quran as its grammarians describe it; what they don't say of it is null. */
data class WordGrammar(
    val kind: WordKind,
    val tense: VerbTense? = null,
    val person: VerbPerson? = null,
    val isPassive: Boolean = false,
    /** A noun's. */
    val gender: GrammaticalGender? = null,
    /** A noun's. */
    val number: GrammaticalNumber? = null,
    /** What it is found elsewhere by: its root's letters, or its own where it [isDerived] from none. */
    val root: String? = null,
    /** The word to look it up by: a verb's past and present, a noun's singular. */
    val base: String? = null,
    /** The form it is made on, as "فَاعِل". */
    val pattern: String? = null,
) {
    /** Whether it is made from its [root]; names and words like "with" aren't. */
    val isDerived: Boolean get() = root != null && pattern != null
}
