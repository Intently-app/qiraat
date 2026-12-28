package dev.sadakat.qiraat.core.domain.model

/**
 * What the surahs are called in Bangla, to search by; the app shows these names nowhere. The website's search has the
 * same names and folds them the same way (`apps/qiraat/src/data/surah-bn.ts` and `lib/search.ts` in
 * Intently-app/intently).
 */
internal object BanglaSurahNames {

    /** The 114 surahs in order, with a "/" before another common name. */
    private const val NAMES = """
        আল-ফাতিহা, আল-বাকারা, আলে ইমরান, আন-নিসা, আল-মায়িদা, আল-আনআম, আল-আরাফ, আল-আনফাল,
        আত-তাওবা/তওবা, ইউনুস, হুদ, ইউসুফ, আর-রাদ, ইবরাহীম, আল-হিজর, আন-নাহল, আল-ইসরা/বনী ইসরাঈল,
        আল-কাহফ/কাহাফ, মারইয়াম/মরিয়ম/মারিয়াম, ত্ব-হা/তাহা/তোয়াহা, আল-আম্বিয়া, আল-হজ্জ, আল-মুমিনুন,
        আন-নূর, আল-ফুরকান, আশ-শুআরা, আন-নামল, আল-কাসাস, আল-আনকাবুত, আর-রুম, লুকমান, আস-সাজদা, আল-আহযাব,
        সাবা, ফাতির, ইয়াসীন, আস-সাফফাত, সোয়াদ/সাদ, আয-যুমার, গাফির/আল-মুমিন, ফুসসিলাত/হা-মীম সাজদা,
        আশ-শূরা, আয-যুখরুফ, আদ-দুখান, আল-জাসিয়া, আল-আহকাফ, মুহাম্মাদ, আল-ফাতহ/ফাতাহ, আল-হুজুরাত, কাফ,
        আয-যারিয়াত, আত-তূর, আন-নাজম, আল-কামার, আর-রহমান/রাহমান, আল-ওয়াকিয়া, আল-হাদীদ, আল-মুজাদালা,
        আল-হাশর, আল-মুমতাহিনা, আস-সাফ, আল-জুমুআ/জুমা/জুমআ, আল-মুনাফিকুন, আত-তাগাবুন, আত-তালাক,
        আত-তাহরীম, আল-মুলক, আল-কলম, আল-হাক্কা, আল-মাআরিজ, নূহ, আল-জিন, আল-মুযযাম্মিল, আল-মুদ্দাসসির,
        আল-কিয়ামাহ, আল-ইনসান/আদ-দাহর, আল-মুরসালাত, আন-নাবা, আন-নাযিআত, আবাসা, আত-তাকবীর, আল-ইনফিতার,
        আল-মুতাফফিফীন, আল-ইনশিকাক, আল-বুরুজ, আত-তারিক, আল-আলা, আল-গাশিয়া, আল-ফজর, আল-বালাদ, আশ-শামস,
        আল-লাইল, আদ-দুহা, আশ-শারহ/আল-ইনশিরাহ, আত-তীন, আল-আলাক, আল-কদর, আল-বাইয়িনা,
        আয-যালযালা/আয-যিলযাল, আল-আদিয়াত, আল-কারিয়া, আত-তাকাসুর, আল-আসর, আল-হুমাযা, আল-ফীল, কুরাইশ,
        আল-মাউন, আল-কাউসার, আল-কাফিরুন, আন-নাসর, আল-মাসাদ/লাহাব, আল-ইখলাস, আল-ফালাক, আন-নাস
    """

    private val keysOfSurahs: List<Set<String>> by lazy {
        NAMES.split(',').map { names -> names.split('/').flatMap(::keys).toSet() }
    }

    private val notBangla = Regex("[^\\u0980-\\u09FF]+")

    /** The word surah. Not by its sound, or Ash-Shura (শূরা) would be the same. */
    private val surahWord = Regex("স[ূু]রাহ?")

    /** আল- before a name, as the letter after it changes it, and as [oneSpelling] leaves it. */
    private val articles = setOf("আল", "আন", "আর", "আস", "আত", "আজ", "আদ")

    private val doubled = Regex("([ক-হ])\\1+")

    /**
     * Bangla writes the Arabic sounds in several ways: ইয়াসীন and ইয়াসিন, বাকারা and বাক্বারাহ, যিলযাল and
     * জিলজাল. These make one of them, in this order: letters in one encoding, no য়, short vowels, i for e and
     * u for o, and one s, j, n and t.
     */
    private val sameSounds = listOf(
        Regex("\\u09C7\\u09BE") to "ো",
        Regex("\\u09DF|\\u09AF\\u09BC") to "",
        Regex("\\u09DC") to "ড",
        Regex("\\u09DD") to "ঢ",
        Regex("[\\u09BC\\u0981\\u0983]") to "",
        Regex("\\u09CD[বয]") to "",
        Regex("[ীে]") to "ি",
        Regex("[ূো]") to "ু",
        Regex("[ঈএ]") to "ই",
        Regex("[ঊও]") to "উ",
        Regex("[শষছ]") to "স",
        Regex("[যঝ]") to "জ",
        Regex("ণ") to "ন",
        Regex("ৎ") to "ত",
        Regex("\\u09CD") to "",
    )

    /** [keys] of every name of surah [number]. */
    fun of(number: Int): Set<String> = keysOfSurahs[number - 1]

    /** The Bangla in [text] in one spelling, with and without the article and without the word surah; none if none. */
    fun keys(text: String): Set<String> {
        val words = text.split(notBangla).filter { it.isNotEmpty() }
        val name = (if (words.firstOrNull()?.matches(surahWord) == true) words.drop(1) else words).map(::oneSpelling)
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
