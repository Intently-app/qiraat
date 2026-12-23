package dev.sadakat.qiraat.shared.presentation.home

import dev.sadakat.qiraat.core.domain.model.Surah

/**
 * Surah search that tolerates how people actually type surah names: transliterations vary
 * (Ikhlas/Ikhlaas, Yasin/Yaseen, Baqarah/Baqara, Tauba/Tawba), some surahs go by two names, and Arabic
 * is typed without the diacritics the bundled names carry (الفاتحة vs سُورَةُ ٱلْفَاتِحَةِ). Query and
 * names go through the same normalization, then a substring match. A number only matches that surah.
 * The website's search (`apps/qiraat/src/lib/search.ts` in Intently-app/intently) folds the same way.
 */
internal object SurahSearch {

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

    /** What is no name but folds into part of one: a letter held down (zzz), and Allah, in Al-A'la. */
    private val noName = Regex("([a-z])\\1+|allah")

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

    private fun matchesName(surah: Surah, query: String): Boolean {
        val latinQuery = latin(query)
        val arabicQuery = arabic(query)
        val names = listOfNotNull(surah.nameEnglish, surah.meaningEnglish, alsoCalled[surah.number])
        val latinMatch = latinQuery.isNotEmpty() && names.any { latin(it).contains(latinQuery) }
        val arabicMatch = arabicQuery.isNotEmpty() && arabic(surah.nameArabic).contains(arabicQuery)
        return latinMatch || arabicMatch
    }

    // lowercase() is locale-invariant in Kotlin: no Turkish dotless i.

    /** Lower case letters only, long vowels folded (ee→i, oo→u, doubled letters once), final vowel+h dropped. */
    private fun latin(text: String): String {
        val letters = text.lowercase().replace(surahWord, "")
            .filter { it in 'a'..'z' }
            .replace("ee", "i")
            .replace("oo", "u")
        val collapsed = buildString { for (c in letters) if (isEmpty() || last() != c) append(c) }
        val endsInVowelH = collapsed.length > 1 && collapsed.last() == 'h' && collapsed[collapsed.length - 2] in "aeiou"
        val name = if (endsInVowelH) collapsed.dropLast(1) else collapsed
        return sameSounds.fold(name) { letters, (written, sound) -> letters.replace(written, sound) }
    }

    /** Arabic letters only: marks removed, alef forms unified, ta marbuta → ha, alef maqsura → ya. */
    private fun arabic(text: String): String = arabicMarks.replace(text, "")
        .replace(alefVariants, "ا")
        .replace('ة', 'ه')
        .replace('ى', 'ي')
        .filter { it in 'ء'..'ي' }
}
