package dev.sadakat.qiraat.core.domain.hadith

/** Finds hadith by the words of their titles, on the phone. */
object HadithSearch {

    /** Shorter than this, a search would find almost everything. */
    const val MIN_LENGTH = 2

    /** The [titles] with every word of [query] in them, whichever way round, as they are listed. */
    fun find(titles: List<HadithTitle>, query: String): List<HadithTitle> {
        val words = fold(query).split(' ').filter { it.isNotEmpty() }
        if (words.sumOf { it.length } < MIN_LENGTH) return emptyList()
        return titles.filter { title ->
            val text = fold(title.title)
            words.all(text::contains)
        }
    }

    /**
     * Lower case, letters and digits alone: quotes, commas and joiners are neither typed nor looked for. What can
     * be written in two ways is brought to one.
     */
    private fun fold(text: String): String = buildString {
        for (letter in BANGLA_FORMS.fold(text.lowercase()) { all, (form, same) -> all.replace(form, same) }) {
            when {
                // First: Unicode counts ʿ and ʾ as letters.
                letter in SILENT -> Unit

                letter in PLAIN -> append(PLAIN[letter])

                letter.category in MARKS && lastOrNull() in 'a'..'z' -> Unit

                letter.isLetterOrDigit() || letter.category in MARKS -> append(letter)

                isNotEmpty() && last() != ' ' -> append(' ')
            }
        }
    }.trim()

    /** Bangla's vowel signs are marks, not letters. */
    private val MARKS = setOf(
        CharCategory.NON_SPACING_MARK,
        CharCategory.COMBINING_SPACING_MARK,
        CharCategory.ENCLOSING_MARK,
    )

    /**
     * Unicode has one sign and two for these, and the source uses both: the dotted ড়, ঢ় and য় as a letter and its
     * dot, so that one typed without it is found too, and the vowels ো and ৌ as one sign.
     */
    private val BANGLA_FORMS = listOf(
        "\u09DC" to "\u09A1\u09BC",
        "\u09DD" to "\u09A2\u09BC",
        "\u09DF" to "\u09AF\u09BC",
        "\u09C7\u09BE" to "\u09CB",
        "\u09C7\u09D7" to "\u09CC",
    )

    /** The Latin letters of Arabic names, as in Ā’ishah and Jibrīl, by the plain one that is typed. */
    private val PLAIN = listOf("aāáâ", "dḍḏ", "eēé", "gġ", "hḥḫ", "iīíî", "oōó", "sṣš", "tṭṯ", "uūúû", "zẓž")
        .flatMap { same -> same.drop(1).map { it to same.first() } }
        .toMap()

    /** Inside a word and yet not of it: apostrophes, and the joiners of Bangla. */
    private const val SILENT = "'’‘ʿʾ`\u200C\u200D"
}
