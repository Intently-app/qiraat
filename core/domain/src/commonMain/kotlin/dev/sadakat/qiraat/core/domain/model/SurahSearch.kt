package dev.sadakat.qiraat.core.domain.model

/**
 * Surah search that tolerates how people actually type surah names: transliterations vary
 * (Ikhlas/Ikhlaas, Yasin/Yaseen, Baqarah/Baqara, Tauba/Tawba), some surahs go by two names, and Arabic
 * is typed without the diacritics the bundled names carry (الفاتحة vs سُورَةُ ٱلْفَاتِحَةِ). Query and
 * names go through the same normalization, then a substring match. A number only matches that surah.
 * The website's search (`apps/qiraat/src/lib/search.ts` in Intently-app/intently) folds the same way.
 */
object SurahSearch {

    /** Harakat, Quranic annotation marks, superscript alef and tatweel. */
    private val arabicMarks = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val alefVariants = Regex("[\\u0622\\u0623\\u0625\\u0671]")

    /** Common names that no folding reaches. */
    private val alsoCalled = mapOf(
        17 to "Bani Israil",
        62 to "Juma",
        74 to "Al-Muddassir",
        76 to "Ad-Dahr",
        94 to "Al-Inshirah",
        108 to "Al-Kausar",
        111 to "Al-Lahab",
    )

    private val surahWord = Regex("^(surat|surah|sura)( +|$)")

    /** What an assistant may leave before the name. */
    private val command = Regex("^(play|recite|listen to)( +|$)")

    /** What is no name but folds into part of one: a letter held down (zzz), and Allah, in Al-A'la. */
    private val noName = Regex("([a-z])\\1{2,}|allah")

    /** The sounds people write two ways, made one; each works on the letters of the one before it. */
    private val sameSounds = listOf(
        Regex("eh") to "ah",
        Regex("dh") to "d",
        Regex("ay(?![aeiou])") to "ai",
        Regex("au") to "aw",
        Regex("iy(?=[aeiou])") to "i",
        Regex("(?<=[b-df-hj-np-tv-xz])y(?=[aeiou])") to "i",
    )

    fun matches(surah: Surah, rawQuery: String): Boolean {
        val query = rawQuery.trim().lowercase()
        val number = query.toIntOrNull()
        return when {
            query.isEmpty() || surahWord.matches(query) -> true
            noName.matches(query) -> false
            number != null -> number == surah.number
            else -> matchesName(surah, query)
        }
    }

    /**
     * The one surah of [surahs] that [spoken] words ask for ("play surah An-Nas"): of those that match, the
     * one with the shortest name, so Nas is An-Nas and not An-Nasr. Null when they name none.
     */
    fun best(surahs: List<Surah>, spoken: String): Surah? {
        val query = spoken.trim().lowercase().replace(command, "").trim()
        if (query.isEmpty() || surahWord.matches(query)) return null
        return surahs.filter { matches(it, query) }.minByOrNull { latin(it.nameEnglish).length }
    }

    private fun matchesName(surah: Surah, query: String): Boolean {
        val arabicQuery = arabic(query)
        val names = listOfNotNull(surah.nameEnglish, surah.meaningEnglish, alsoCalled[surah.number])
        // Folding depends on the next letter, which may not be typed yet (Mumino, Bay): so the plain letters count too.
        val latinMatch = spellings.any { spelled -> names.any { spelled(it).holds(spelled(query)) } }
        val arabicMatch = arabicQuery.isNotEmpty() && arabic(surah.nameArabic).contains(arabicQuery)
        return latinMatch || arabicMatch
    }

    /** The ways a Latin query and name are compared, from the letters as they are to their sounds. */
    private val spellings = listOf(::letters, ::latin, ::sounds)

    private fun String.holds(query: String) = query.isNotEmpty() && contains(query)

    // lowercase() is locale-invariant in Kotlin: no Turkish dotless i.

    private fun letters(text: String): String = text.lowercase().replace(surahWord, "").filter { it in 'a'..'z' }

    /** [letters], long vowels folded (ee→i, oo→u, doubled letters once), final vowel+h dropped. */
    private fun latin(text: String): String {
        val letters = letters(text).replace("ee", "i").replace("oo", "u")
        val collapsed = buildString { for (c in letters) if (isEmpty() || last() != c) append(c) }
        val endsInVowelH = collapsed.length > 1 && collapsed.last() == 'h' && collapsed[collapsed.length - 2] in "aeiou"
        return if (endsInVowelH) collapsed.dropLast(1) else collapsed
    }

    /** [latin] by its sounds: Tauba and Tawba, Layl and Lail, Mariam and Maryam are the same. */
    private fun sounds(text: String): String =
        sameSounds.fold(latin(text)) { letters, (written, sound) -> letters.replace(written, sound) }

    /** Arabic letters only: marks removed, alef forms unified, ta marbuta → ha, alef maqsura → ya. */
    private fun arabic(text: String): String = arabicMarks.replace(text, "")
        .replace(alefVariants, "ا")
        .replace('ة', 'ه')
        .replace('ى', 'ي')
        .filter { it in 'ء'..'ي' }
}
