package dev.sadakat.qiraat.core.domain.model

/**
 * Surah search that tolerates how people actually type surah names: transliterations vary
 * (Ikhlas/Ikhlaas, Yasin/Yaseen, Baqarah/Baqara, Tauba/Tawba), some surahs go by two names, and Arabic
 * is typed without the diacritics the bundled names carry (الفاتحة vs سُورَةُ ٱلْفَاتِحَةِ). Bangla has
 * its own names and rules, in [BanglaSurahNames]. Query and names go through the same normalization, then
 * a substring match. A number only matches that surah.
 * The website's search (`apps/qiraat/src/lib/search.ts` in Intently-app/intently) folds the same way.
 */
object SurahSearch {

    /** Harakat, Quranic annotation marks, superscript alef and tatweel. */
    private val arabicMarks = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val alefVariants = Regex("[\\u0622\\u0623\\u0625\\u0671]")

    /** Common names that no folding reaches. */
    private val alsoCalled = mapOf(
        1 to "Al-Fateha",
        2 to "Al-Bakara",
        17 to "Bani Israil",
        62 to "Juma",
        74 to "Al-Muddassir",
        76 to "Ad-Dahr",
        94 to "Al-Inshirah",
        97 to "Al-Qadar",
        99 to "Az-Zilzala",
        102 to "At-Takasur",
        108 to "Al-Kausar",
        111 to "Al-Lahab",
    )

    private val surahWord = Regex("^(surat|surah|sura|স[ূু]রাহ?)( +|$)")

    /** What an assistant may leave around the name, in the order it is taken off. */
    private val aroundTheName = listOf(
        Regex(" (on|in|with) qira.?at$"),
        Regex(" (চালাও|চালান|বাজাও|বাজান|শোনাও|শোনান|প্লে কর|প্লে করো|প্লে করুন)$"),
        Regex("^(play|recite|listen to)( +|$)"),
        Regex(" (নম্বর|নং) স[ূু]রা$"),
        Regex("^(surat|surah|sura|سورة|স[ূু]রাহ?)( +|$)"),
        Regex("^(number|no\\.?|নম্বর|নং)( +|$)"),
    )

    /** The before a name or a meaning, however the next letter changes it. */
    private val article = Regex("^(al|an|ar|as|ash|at|ath|ad|adh|az|the)[- ]")
    private const val ARABIC_SURAH = "سوره"
    private const val ARABIC_ARTICLE = "ال"

    /** Shorter words are in too many names to mean one of them. */
    private const val SHORTEST_PART = 4

    /** What is no name but folds into part of one: a letter held down (zzz), and Allah, in Al-A'la. */
    private val noName = Regex("([a-z])\\1{2,}|allah|আল্লাহ")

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
     * The one surah of [surahs] that [spoken] words ask for ("play surah An-Nas", "surah 18"), or null when they
     * name none. A whole name comes first, then what one means, then a part of either: so Alaq is Al-Alaq and
     * not At-Talaaq, and small words that are in many names pick nothing.
     */
    fun best(surahs: List<Surah>, spoken: String): Surah? {
        val asked = aroundTheName.fold(spoken.trim().lowercase()) { words, extra -> words.replace(extra, "").trim() }
        asked.toIntOrNull()?.let { number -> return surahs.firstOrNull { it.number == number } }
        if (noName.matches(asked)) return null
        val wanted = keys(asked) + BanglaSurahNames.keys(asked) + arabicName(asked) - ""
        val part = wanted.filter { it.length >= SHORTEST_PART }
        return surahs.firstOrNull { surah -> names(surah).any { it in wanted } }
            ?: surahs.firstOrNull { surah -> keys(surah.meaningEnglish).any { it in wanted } }
            ?: surahs.firstOrNull { surah -> names(surah).any { name -> part.any(name::startsWith) } }
            ?: surahs.firstOrNull { surah ->
                (names(surah) + keys(surah.meaningEnglish)).any { name -> part.any(name::contains) }
            }
    }

    /** What [surah] is called, as [best] compares it: Latin and Bangla with and without the article, and Arabic. */
    private fun names(surah: Surah): Set<String> =
        listOfNotNull(surah.nameEnglish, alsoCalled[surah.number]).flatMap(::keys).toSet() +
            BanglaSurahNames.of(surah.number) + arabicName(surah.nameArabic)

    private fun keys(name: String): Set<String> =
        setOf(sounds(name), sounds(name.lowercase().replace(article, ""))) - ""

    /** An Arabic name's letters, without the word surah and the article. */
    private fun arabicName(name: String): String = arabic(name).removePrefix(ARABIC_SURAH).removePrefix(ARABIC_ARTICLE)

    private fun matchesName(surah: Surah, query: String): Boolean {
        val arabicQuery = arabic(query)
        val names = listOfNotNull(surah.nameEnglish, surah.meaningEnglish, alsoCalled[surah.number])
        // Folding depends on the next letter, which may not be typed yet (Mumino, Bay): so the plain letters count too.
        val latinMatch = spellings.any { spelled -> names.any { spelled(it).holds(spelled(query)) } }
        val arabicMatch = arabicQuery.isNotEmpty() && arabic(surah.nameArabic).contains(arabicQuery)
        val banglaMatch = BanglaSurahNames.keys(query).any { typed ->
            BanglaSurahNames.of(surah.number).any { typed in it }
        }
        return latinMatch || arabicMatch || banglaMatch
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
