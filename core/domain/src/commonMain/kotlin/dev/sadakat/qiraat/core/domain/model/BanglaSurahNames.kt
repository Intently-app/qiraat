package dev.sadakat.qiraat.core.domain.model

/**
 * What the surahs are called in Bangla, to search by; the app shows these names nowhere. The website's search has the
 * same names and folds them the same way (`apps/qiraat/src/data/surah-bn.ts` and `lib/search.ts` in
 * Intently-app/intently).
 */
internal object BanglaSurahNames {

    /** Stands for য় (U+09DF, or য with a dot) until the vowel after it is known. */
    private const val YA = "\u09DF"

    /** The 114 surahs in order, with a "/" before another common name. */
    private const val NAMES = """
        আল-ফাতিহা, আল-বাকারা, আলে ইমরান, আন-নিসা, আল-মায়িদা, আল-আনআম, আল-আরাফ, আল-আনফাল, আত-তাওবা/তওবা, ইউনুস,
        হুদ, ইউসুফ, আর-রাদ, ইবরাহীম, আল-হিজর, আন-নাহল, আল-ইসরা/বনী ইসরাঈল, আল-কাহফ/কাহাফ,
        মারইয়াম/মরিয়ম/মারিয়াম/মারিয়ম/মরিয়াম, ত্ব-হা/তাহা/তোয়াহা, আল-আম্বিয়া, আল-হজ্জ/হাজ্জ, আল-মুমিনুন,
        আন-নূর, আল-ফুরকান, আশ-শুআরা, আন-নামল/নমল, আল-কাসাস, আল-আনকাবুত, আর-রুম, লুকমান, আস-সাজদা/সিজদা,
        আল-আহযাব, সাবা, ফাতির, ইয়াসীন, আস-সাফফাত/সফফাত, সোয়াদ/সাদ/সদ, আয-যুমার, গাফির/আল-মুমিন,
        ফুসসিলাত/হা-মীম সাজদা/হা-মীম সিজদা, আশ-শূরা, আয-যুখরুফ, আদ-দুখান, আল-জাসিয়া, আল-আহকাফ,
        মুহাম্মাদ/মুহাম্মদ, আল-ফাতহ/ফাতাহ, আল-হুজুরাত, কাফ, আয-যারিয়াত, আত-তূর, আন-নাজম/নজম, আল-কামার/কমর,
        আর-রহমান/রাহমান, আল-ওয়াকিয়া, আল-হাদীদ, আল-মুজাদালা, আল-হাশর, আল-মুমতাহিনা, আস-সাফ, আল-জুমুআ/জুমা/জুমআ,
        আল-মুনাফিকুন, আত-তাগাবুন, আত-তালাক, আত-তাহরীম, আল-মুলক, আল-কলম/কালাম, আল-হাক্কা, আল-মাআরিজ, নূহ, আল-জিন,
        আল-মুযযাম্মিল, আল-মুদ্দাসসির, আল-কিয়ামাহ/কিয়ামত, আল-ইনসান/আদ-দাহর, আল-মুরসালাত, আন-নাবা, আন-নাযিআত,
        আবাসা, আত-তাকবীর/তাকভীর, আল-ইনফিতার, আল-মুতাফফিফীন, আল-ইনশিকাক, আল-বুরুজ, আত-তারিক, আল-আলা, আল-গাশিয়া,
        আল-ফজর/ফাজর, আল-বালাদ, আশ-শামস, আল-লাইল/লায়ল, আদ-দুহা, আশ-শারহ/আল-ইনশিরাহ/আলাম নাশরাহ, আত-তীন, আল-আলাক,
        আল-কদর, আল-বাইয়িনা, আয-যালযালা/আয-যিলযাল, আল-আদিয়াত, আল-কারিয়া, আত-তাকাসুর, আল-আসর, আল-হুমাযা,
        আল-ফীল, কুরাইশ, আল-মাউন, আল-কাউসার, আল-কাফিরুন, আন-নাসর/নসর, আল-মাসাদ/লাহাব, আল-ইখলাস, আল-ফালাক, আন-নাস
    """

    private val keysOfSurahs: List<Set<String>> by lazy {
        NAMES.split(',').map { names -> names.split('/').flatMap(::keys).toSet() }
    }

    /** Between words. The two invisible joiners stand inside a word, as in the হ্‌ of আহ্‌যাব. */
    private val notBangla = Regex("[^\\u0980-\\u09FF\\u200C\\u200D]+")

    /** The word surah. Not by its sound, or Ash-Shura (শূরা) would be the same. */
    private val surahWord = Regex("স[ূু]রাহ?")

    /** আল- before a name, as the letter after it changes it, and as [oneSpelling] leaves it. */
    private val articles = setOf("আল", "আন", "আর", "আস", "আত", "আজ", "আদ")

    /** Allah's name, as it is written and typed: no surah's name, though it folds into that of আল-আলা. */
    private val allah = Regex("আল্লা(হ\\u09CD?\\u200C?)?")

    private val doubled = Regex("([ক-হ])\\1+")

    /**
     * Bangla writes the Arabic sounds in several ways: ইয়াসীন and ইয়াসিন, বাকারা and বাক্বারাহ, যিলযাল and
     * জিলজাল. These make one of them, in this order: letters in one encoding, a vowel for য় with its sign (নাযিয়াত
     * and নাযিআত), short vowels, i for e and u for o, and one s, j, n and t.
     */
    private val sameSounds = listOf(
        // A joiner after the hasanta keeps two letters apart: the য of আহ্‌যাব is no য-ফলা.
        Regex("\\u09CD\\u200C|[\\u200C\\u200D]") to "",
        Regex("\\u09C7\\u09BE") to "ো",
        Regex("(\\u09DF|\\u09AF\\u09BC)(\\u09CD\\u09AF)?") to YA,
        Regex("$YAা") to "আ",
        Regex("$YA[িীে]") to "ই",
        Regex("$YA[ুূো]") to "উ",
        Regex(YA) to "",
        Regex("\\u09DC") to "ড",
        Regex("\\u09DD") to "ঢ",
        Regex("[\\u09BC\\u0981\\u0983]") to "",
        Regex("\\u09CD[বয]") to "",
        Regex("[ীে]") to "ি",
        Regex("[ূো]") to "ু",
        Regex("[ঈএই]+") to "ই",
        Regex("[ঊও]") to "উ",
        Regex("[শষছ]") to "স",
        Regex("[যঝ]") to "জ",
        Regex("ণ") to "ন",
        Regex("ৎ") to "ত",
        Regex("\\u09CD") to "",
    )

    /** [keys] of every name of surah [number]. */
    fun of(number: Int): Set<String> = keysOfSurahs[number - 1]

    /**
     * The Bangla in [text] in one spelling, with and without the article and without the word surah; none if there is
     * none, or only Allah's name.
     */
    fun keys(text: String): Set<String> {
        val words = text.split(notBangla).filter { it.isNotEmpty() }
        val said = if (words.firstOrNull()?.matches(surahWord) == true) words.drop(1) else words
        if (said.singleOrNull()?.matches(allah) == true) return emptySet()
        val name = said.map(::oneSpelling)
        val bare = if (name.size > 1 && name.first() in articles) name.drop(1) else name
        return setOf(joined(name), joined(bare)) - ""
    }

    private fun oneSpelling(word: String): String {
        val folded = sameSounds.fold(word) { letters, (written, sound) -> letters.replace(written, sound) }
        val once = folded.replace(doubled, "$1")
        return if (once.length > 1) once.removeSuffix("হ") else once
    }

    private fun joined(words: List<String>): String = words.joinToString("").replace(doubled, "$1")
}
