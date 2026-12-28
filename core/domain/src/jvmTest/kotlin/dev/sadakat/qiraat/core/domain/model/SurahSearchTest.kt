package dev.sadakat.qiraat.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.Normalizer

/** Uses the real names from the bundled text (transliterations and fully vowelled Arabic). */
class SurahSearchTest {

    private fun surah(number: Int, english: String, meaning: String, arabic: String) =
        Surah(number, arabic, english, meaning, ayahCount = 7, revelation = Revelation.MECCAN)

    private val fatiha = surah(1, "Al-Faatiha", "The Opening", "سُورَةُ ٱلْفَاتِحَةِ")
    private val baqara = surah(2, "Al-Baqara", "The Cow", "سُورَةُ البَقَرَةِ")
    private val yaseen = surah(36, "Yaseen", "Yaseen", "سُورَةُ يسٓ")
    private val rahman = surah(55, "Ar-Rahmaan", "The Beneficent", "سُورَةُ الرَّحۡمَٰنِ")
    private val ikhlaas = surah(112, "Al-Ikhlaas", "Sincerity", "سُورَةُ الإِخۡلَاصِ")
    private val naas = surah(114, "An-Naas", "Mankind", "سُورَةُ النَّاسِ")

    @Test
    fun `an empty query matches everything`() {
        assertTrue(SurahSearch.matches(fatiha, "  "))
    }

    @Test
    fun `every surah is found by its own name, with and without the article, in Arabic, and by number`() {
        val article = Regex("^(Al|An|Ar|As|Ash|At|Ad|Adh|Az)-")
        for (surah in bundled) {
            val plain = surah.nameEnglish.replace(article, "")
            for (words in listOf(
                surah.nameEnglish,
                "surah $plain",
                "play surah ${surah.nameEnglish.replace('-', ' ')} on Qira'at",
                plain.replace("aa", "a").replace("ee", "i").replace("oo", "u").replace("'", ""),
                surah.nameArabic,
                "surah ${surah.number}",
                "play surah number ${surah.number}",
            )) {
                assertEquals(words, surah.nameEnglish, SurahSearch.best(bundled, words)?.nameEnglish)
            }
        }
    }

    @Test
    fun `spoken words that name no surah find none, and a meaning or a part of a name finds one`() {
        val none = listOf("", "surah", "play", "play it", "it", "in", "me", "the", "al", "some music", "surah 115")
        for (words in none) {
            assertNull(words, SurahSearch.best(bundled, words))
        }
        assertEquals(2, SurahSearch.best(bundled, "the cow")?.number)
        assertEquals(114, SurahSearch.best(bundled, "play surah Nas")?.number)
        assertEquals(3, SurahSearch.best(bundled, "Imran")?.number)
        assertEquals(1, SurahSearch.best(bundled, "surah Fateha")?.number)
        for ((name, number) in mapOf("Bakara" to 2, "Qadar" to 97, "Zilzal" to 99, "Zilzala" to 99, "Takasur" to 102)) {
            assertEquals(name, number, SurahSearch.best(bundled, name)?.number)
            assertEquals(name, listOf(number), found(name))
        }
    }

    @Test
    fun `a number matches only that surah`() {
        assertTrue(SurahSearch.matches(ikhlaas, "112"))
        assertFalse(SurahSearch.matches(naas, "112"))
    }

    @Test
    fun `common transliteration spellings find the surah`() {
        assertTrue(SurahSearch.matches(ikhlaas, "Ikhlas"))
        assertTrue(SurahSearch.matches(yaseen, "yasin"))
        assertTrue(SurahSearch.matches(rahman, "rahman"))
        assertTrue(SurahSearch.matches(fatiha, "Fatihah"))
        assertTrue(SurahSearch.matches(baqara, "al baqarah"))
        assertTrue(SurahSearch.matches(naas, "nas"))
    }

    @Test
    fun `the meaning matches case-insensitively`() {
        assertTrue(SurahSearch.matches(baqara, "cow"))
        assertTrue(SurahSearch.matches(naas, "MANKIND"))
    }

    @Test
    fun `arabic typed without diacritics or alef variants finds the vowelled name`() {
        assertTrue(SurahSearch.matches(fatiha, "الفاتحة"))
        assertTrue(SurahSearch.matches(ikhlaas, "الاخلاص"))
        assertTrue(SurahSearch.matches(baqara, "البقره"))
    }

    @Test
    fun `every bundled name finds its surah, however it is written`() {
        val missed = bundled.filterNot { surah ->
            val name = surah.nameEnglish
            listOf(
                name,
                name.replace('-', ' '),
                name.replace("-", ""),
                name.uppercase(),
                "Surah $name",
                surah.nameArabic,
            )
                .all { SurahSearch.matches(surah, it) }
        }
        assertEquals(emptyList<Surah>(), missed)
    }

    @Test
    fun `a name or a meaning finds its surah at every letter while it is typed`() {
        val lost = bundled.flatMap { surah ->
            listOf(surah.nameEnglish, surah.nameEnglish.substringAfter('-'), surah.meaningEnglish).flatMap { name ->
                (1..name.length).map { name.take(it) }.filterNot { SurahSearch.matches(surah, it) }
            } + surah.meaningEnglish.split(' ').filterNot { SurahSearch.matches(surah, it) }
        }
        assertEquals(emptyList<String>(), lost)
    }

    @Test
    fun `other spellings and other names find the right surah`() {
        val expected = mapOf(
            "Tauba" to 9, "Bani Israil" to 17, "Mariam" to 19, "Anbia" to 21, "Surah Yasin" to 36, "Surat Yaseen" to 36,
            "Rehman" to 55, "Muddassir" to 74, "Dahr" to 76, "Ghashia" to 88, "Al-Layl" to 92, "Duha" to 93,
            "Inshirah" to 94, "Kauthar" to 108, "Kausar" to 108, "Lahab" to 111, "The Family of Imran" to 3,
        )
        assertEquals(expected.mapValues { listOf(it.value) }, expected.mapValues { found(it.key) })
    }

    @Test
    fun `a held letter and Allah are no surah's name, and the word surah alone is no search yet`() {
        for (query in listOf("zzz", "Allah")) assertEquals(query, emptyList<Int>(), found(query))
        for (query in listOf("surah", "Surah ")) assertEquals(query, bundled.size, found(query).size)
    }

    @Test
    fun `every surah is found by its Bangla names, however they are written`() {
        assertEquals(114, banglaNames.size)
        val wrong = banglaNames.flatMapIndexed { index, names ->
            names.flatMap(::writtenInBangla).filterNot { words ->
                SurahSearch.best(bundled, words)?.number == index + 1 && index + 1 in found(words)
            }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    private fun writtenInBangla(name: String) = listOf(
        name,
        name.replace('ী', 'ি').replace('ূ', 'ু'),
        name.replace('-', ' '),
        name.replace("-", ""),
        name.replace(Regex("^আ[লনরসতযদশ]-"), ""),
        "সূরা $name",
        "সুরা $name",
        Normalizer.normalize(name, Normalizer.Form.NFD),
        Normalizer.normalize(name, Normalizer.Form.NFC),
    )

    @Test
    fun `common Bangla spellings find the right surah`() {
        // The website's list, in its lib/search.test.ts.
        val expected = mapOf(
            "ফাতেহা" to 1, "বাকারাহ" to 2, "বাক্বারা" to 2, "বাকারা" to 2, "আল ইমরান" to 3, "নিসা" to 4, "মায়েদা" to 5,
            "তওবা" to 9, "ইউসুফ" to 12, "কাহাফ" to 18, "মরিয়ম" to 19, "মারিয়াম" to 19, "তোয়াহা" to 20, "নুর" to 24,
            "ইয়াসিন" to 36, "ইয়া সীন" to 36, "ছোয়াদ" to 38, "ফাতাহ" to 48, "আর রহমান" to 55, "রাহমান" to 55,
            "ওয়াকিয়াহ" to 56, "ওয়াকেয়া" to 56, "জুমআ" to 62, "মুলক" to 67, "মূলক" to 67, "মুজাম্মিল" to 73,
            "নাবা" to 78,
            "দোহা" to 93, "আদ-দোহা" to 93, "কদর" to 97, "ক্বদর" to 97, "জিলজাল" to 99, "তাকাছুর" to 102, "আছর" to 103,
            "কাওসার" to 108, "কাউছার" to 108, "লাহাব" to 111, "এখলাস" to 112, "ইখলাছ" to 112, "নাস" to 114,
        )
        assertEquals(expected, expected.mapValues { SurahSearch.best(bundled, it.key)?.number })
        assertEquals(emptyMap<String, Int>(), expected.filterNot { it.value in found(it.key) })
    }

    @Test
    fun `other Bangla spellings people use find the right surah, alone and after the word surah`() {
        val lost = SPELLINGS.trim().lines().flatMap { line ->
            val (number, spellings) = line.split('|')
            // {j} keeps two letters apart, as Bangla Wikipedia writes them: a hasanta and an invisible joiner.
            spellings.replace("{j}", "\u09CD\u200C").split('/').flatMap { listOf(it, "সূরা $it") }.filterNot { words ->
                SurahSearch.best(bundled, words)?.number == number.toInt() && number.toInt() in found(words)
            }
        }
        assertEquals(emptyList<String>(), lost)
    }

    @Test
    fun `a Bangla name finds its surah at every letter while it is typed`() {
        val lost = banglaNames.flatMapIndexed { index, names ->
            names.flatMap { name ->
                // One key types a letter with its dot, so there is no য before a য়.
                val typed = (1..name.length).filterNot { name.getOrNull(it) == '\u09BC' }.map(name::take)
                typed.filterNot { index + 1 in found(it) }
            }
        }
        assertEquals(emptyList<String>(), lost)
    }

    @Test
    fun `a surah is asked for in Bangla by name or number, and other words ask for none`() {
        val expected = mapOf(
            "সূরা ইয়াসিন চালাও" to 36, "সূরা আর রহমান শোনাও" to 55, "সুরা মুলক প্লে করো" to 67, "play সূরা কাহফ" to 18,
            "সূরা ১৮" to 18, "১৮ নম্বর সূরা চালাও" to 18, "সূরা নম্বর ৩৬" to 36,
            "সূরা" to null, "গান চালাও" to null, "কিছু গান বাজাও" to null, "আল্লাহ" to null, "Allah" to null,
        )
        assertEquals(expected, expected.mapValues { SurahSearch.best(bundled, it.key)?.number })
    }

    @Test
    fun `the word surah alone is no search yet in Bangla either, and Allah is no surah's name`() {
        for (query in listOf("সূরা", "সুরা ", "সূরাহ")) assertEquals(query, bundled.size, found(query).size)
        for (name in listOf("আল্লাহ", "আল্লাহ্", "আল্লাহ্\u200C", "আল্লা", "সূরা আল্লাহ", "Allah")) {
            assertEquals(name, emptyList<Int>(), found(name))
            assertNull(name, SurahSearch.best(bundled, name))
        }
        for (name in listOf(
            "আলা",
            "আ'লা",
            "আল-আলা",
            "আল আ'লা",
        )) {
            assertEquals(name, 87, SurahSearch.best(bundled, name)?.number)
        }
    }

    /** The names of [BanglaSurahNames] as the website has them, each surah's usual one first. */
    private val banglaNames: List<List<String>> = BANGLA.split(',').map { it.trim().split('/') }

    /** All 114 surahs as bundled: number, English name, meaning and Arabic name. */
    private val bundled: List<Surah> = BUNDLED.trim().lines().map { line ->
        val (english, meaning, arabic) = line.substringAfter('|').split('|')
        surah(line.substringBefore('|').toInt(), english, meaning, arabic)
    }

    private fun found(query: String) = bundled.filter { SurahSearch.matches(it, query) }.map { it.number }

    @Test
    fun `unrelated text matches nothing`() {
        assertFalse(SurahSearch.matches(fatiha, "zzz"))
        assertFalse(SurahSearch.matches(baqara, "الفاتحة"))
    }
}

private const val BUNDLED = """
1|Al-Faatiha|The Opening|سُورَةُ ٱلْفَاتِحَةِ
2|Al-Baqara|The Cow|سُورَةُ البَقَرَةِ
3|Aal-i-Imraan|The Family of Imraan|سُورَةُ آلِ عِمۡرَانَ
4|An-Nisaa|The Women|سُورَةُ النِّسَاءِ
5|Al-Maaida|The Table|سُورَةُ المَائـِدَةِ
6|Al-An'aam|The Cattle|سُورَةُ الأَنۡعَامِ
7|Al-A'raaf|The Heights|سُورَةُ الأَعۡرَافِ
8|Al-Anfaal|The Spoils of War|سُورَةُ الأَنفَالِ
9|At-Tawba|The Repentance|سُورَةُ التَّوۡبَةِ
10|Yunus|Jonas|سُورَةُ يُونُسَ
11|Hud|Hud|سُورَةُ هُودٍ
12|Yusuf|Joseph|سُورَةُ يُوسُفَ
13|Ar-Ra'd|The Thunder|سُورَةُ الرَّعۡدِ
14|Ibrahim|Abraham|سُورَةُ إِبۡرَاهِيمَ
15|Al-Hijr|The Rock|سُورَةُ الحِجۡرِ
16|An-Nahl|The Bee|سُورَةُ النَّحۡلِ
17|Al-Israa|The Night Journey|سُورَةُ الإِسۡرَاءِ
18|Al-Kahf|The Cave|سُورَةُ الكَهۡفِ
19|Maryam|Mary|سُورَةُ مَرۡيَمَ
20|Taa-Haa|Taa-Haa|سُورَةُ طه
21|Al-Anbiyaa|The Prophets|سُورَةُ الأَنبِيَاءِ
22|Al-Hajj|The Pilgrimage|سُورَةُ الحَجِّ
23|Al-Muminoon|The Believers|سُورَةُ المُؤۡمِنُونَ
24|An-Noor|The Light|سُورَةُ النُّورِ
25|Al-Furqaan|The Criterion|سُورَةُ الفُرۡقَانِ
26|Ash-Shu'araa|The Poets|سُورَةُ الشُّعَرَاءِ
27|An-Naml|The Ant|سُورَةُ النَّمۡلِ
28|Al-Qasas|The Stories|سُورَةُ القَصَصِ
29|Al-Ankaboot|The Spider|سُورَةُ العَنكَبُوتِ
30|Ar-Room|The Romans|سُورَةُ الرُّومِ
31|Luqman|Luqman|سُورَةُ لُقۡمَانَ
32|As-Sajda|The Prostration|سُورَةُ السَّجۡدَةِ
33|Al-Ahzaab|The Clans|سُورَةُ الأَحۡزَابِ
34|Saba|Sheba|سُورَةُ سَبَإٍ
35|Faatir|The Originator|سُورَةُ فَاطِرٍ
36|Yaseen|Yaseen|سُورَةُ يسٓ
37|As-Saaffaat|Those drawn up in Ranks|سُورَةُ الصَّافَّاتِ
38|Saad|The letter Saad|سُورَةُ صٓ
39|Az-Zumar|The Groups|سُورَةُ الزُّمَرِ
40|Ghafir|The Forgiver|سُورَةُ غَافِرٍ
41|Fussilat|Explained in detail|سُورَةُ فُصِّلَتۡ
42|Ash-Shura|Consultation|سُورَةُ الشُّورَىٰ
43|Az-Zukhruf|Ornaments of gold|سُورَةُ الزُّخۡرُفِ
44|Ad-Dukhaan|The Smoke|سُورَةُ الدُّخَانِ
45|Al-Jaathiya|Crouching|سُورَةُ الجَاثِيَةِ
46|Al-Ahqaf|The Dunes|سُورَةُ الأَحۡقَافِ
47|Muhammad|Muhammad|سُورَةُ مُحَمَّدٍ
48|Al-Fath|The Victory|سُورَةُ الفَتۡحِ
49|Al-Hujuraat|The Inner Apartments|سُورَةُ الحُجُرَاتِ
50|Qaaf|The letter Qaaf|سُورَةُ قٓ
51|Adh-Dhaariyat|The Winnowing Winds|سُورَةُ الذَّارِيَاتِ
52|At-Tur|The Mount|سُورَةُ الطُّورِ
53|An-Najm|The Star|سُورَةُ النَّجۡمِ
54|Al-Qamar|The Moon|سُورَةُ القَمَرِ
55|Ar-Rahmaan|The Beneficent|سُورَةُ الرَّحۡمَٰن
56|Al-Waaqia|The Inevitable|سُورَةُ الوَاقِعَةِ
57|Al-Hadid|The Iron|سُورَةُ الحَدِيدِ
58|Al-Mujaadila|The Pleading Woman|سُورَةُ المُجَادلَةِ
59|Al-Hashr|The Exile|سُورَةُ الحَشۡرِ
60|Al-Mumtahana|She that is to be examined|سُورَةُ المُمۡتَحنَةِ
61|As-Saff|The Ranks|سُورَةُ الصَّفِّ
62|Al-Jumu'a|Friday|سُورَةُ الجُمُعَةِ
63|Al-Munaafiqoon|The Hypocrites|سُورَةُ المُنَافِقُونَ
64|At-Taghaabun|Mutual Disillusion|سُورَةُ التَّغَابُنِ
65|At-Talaaq|Divorce|سُورَةُ الطَّلَاقِ
66|At-Tahrim|The Prohibition|سُورَةُ التَّحۡرِيمِ
67|Al-Mulk|The Sovereignty|سُورَةُ المُلۡكِ
68|Al-Qalam|The Pen|سُورَةُ القَلَمِ
69|Al-Haaqqa|The Reality|سُورَةُ الحَاقَّةِ
70|Al-Ma'aarij|The Ascending Stairways|سُورَةُ المَعَارِجِ
71|Nooh|Noah|سُورَةُ نُوحٍ
72|Al-Jinn|The Jinn|سُورَةُ الجِنِّ
73|Al-Muzzammil|The Enshrouded One|سُورَةُ المُزَّمِّلِ
74|Al-Muddaththir|The Cloaked One|سُورَةُ المُدَّثِّرِ
75|Al-Qiyaama|The Resurrection|سُورَةُ القِيَامَةِ
76|Al-Insaan|Man|سُورَةُ الإِنسَانِ
77|Al-Mursalaat|The Emissaries|سُورَةُ المُرۡسَلَاتِ
78|An-Naba|The Announcement|سُورَةُ النَّبَإِ
79|An-Naazi'aat|Those who drag forth|سُورَةُ النَّازِعَاتِ
80|Abasa|He frowned|سُورَةُ عَبَسَ
81|At-Takwir|The Overthrowing|سُورَةُ التَّكۡوِيرِ
82|Al-Infitaar|The Cleaving|سُورَةُ الانفِطَارِ
83|Al-Mutaffifin|Defrauding|سُورَةُ المُطَفِّفِينَ
84|Al-Inshiqaaq|The Splitting Open|سُورَةُ الانشِقَاقِ
85|Al-Burooj|The Constellations|سُورَةُ البُرُوجِ
86|At-Taariq|The Morning Star|سُورَةُ الطَّارِقِ
87|Al-A'laa|The Most High|سُورَةُ الأَعۡلَىٰ
88|Al-Ghaashiya|The Overwhelming|سُورَةُ الغَاشِيَةِ
89|Al-Fajr|The Dawn|سُورَةُ الفَجۡرِ
90|Al-Balad|The City|سُورَةُ البَلَدِ
91|Ash-Shams|The Sun|سُورَةُ الشَّمۡسِ
92|Al-Lail|The Night|سُورَةُ اللَّيۡلِ
93|Ad-Dhuhaa|The Morning Hours|سُورَةُ الضُّحَىٰ
94|Ash-Sharh|The Consolation|سُورَةُ الشَّرۡحِ
95|At-Tin|The Fig|سُورَةُ التِّينِ
96|Al-Alaq|The Clot|سُورَةُ العَلَقِ
97|Al-Qadr|The Power, Fate|سُورَةُ القَدۡرِ
98|Al-Bayyina|The Evidence|سُورَةُ البَيِّنَةِ
99|Az-Zalzala|The Earthquake|سُورَةُ الزَّلۡزَلَةِ
100|Al-Aadiyaat|The Chargers|سُورَةُ العَادِيَاتِ
101|Al-Qaari'a|The Calamity|سُورَةُ القَارِعَةِ
102|At-Takaathur|Competition|سُورَةُ التَّكَاثُرِ
103|Al-Asr|The Declining Day, Epoch|سُورَةُ العَصۡرِ
104|Al-Humaza|The Traducer|سُورَةُ الهُمَزَةِ
105|Al-Fil|The Elephant|سُورَةُ الفِيلِ
106|Quraish|Quraysh|سُورَةُ قُرَيۡشٍ
107|Al-Maa'un|Almsgiving|سُورَةُ المَاعُونِ
108|Al-Kawthar|Abundance|سُورَةُ الكَوۡثَرِ
109|Al-Kaafiroon|The Disbelievers|سُورَةُ الكَافِرُونَ
110|An-Nasr|Divine Support|سُورَةُ النَّصۡرِ
111|Al-Masad|The Palm Fibre|سُورَةُ المَسَدِ
112|Al-Ikhlaas|Sincerity|سُورَةُ الإِخۡلَاصِ
113|Al-Falaq|The Dawn|سُورَةُ الفَلَقِ
114|An-Naas|Mankind|سُورَةُ النَّاسِ
"""

/** By surah: how else people write the names. */
private const val SPELLINGS = """
5|মাইদাহ
9|তাওবাহ/তাওবা/তাওবাহ{j}
12|ইউসূফ
13|রা'দ
14|ইব্রাহিম
15|হিজর
17|বনি ইসরাইল/বনী ইসরাইল
18|ক্বাহাফ
19|মারিয়ম/মরিয়াম
20|ত্বহা/ত্বোয়াহা
21|আম্বিয়া
22|হজ/হজ্ব/হাজ্জ/হাজ
23|মুমিনূন/মু'মিনুন
25|ফোরকান
26|শুয়ারা/শুআরা/শোয়ারা
27|নমল/নামল
30|রূম
31|লোকমান
32|সিজদাহ/সিজদা/সেজদা/সেজদাহ/সাজদাহ
33|আহজাব/আহ{j}যাব
37|ছাফফাত/সফফাত
38|ছদ/ছোয়াদ
41|হামীম সিজদা/হা মীম সাজদাহ/হা-মীম সেজদাহ{j}
44|দোখান
45|জাসিয়াহ
46|আহ{j}কাফ
47|মুহাম্মদ/মোহাম্মদ
48|ফাত{j}হ
53|নজম
54|ক্বামার/কমর
55|রহমান
56|ওয়াকিআ
59|হাশর
62|জুমা/জুম্মা/জুমুআহ
68|ক্বলম/কালাম
69|হাক্কাহ
70|মাআরিজ/মায়ারিজ
71|নুহ
72|জ্বিন/জীন
74|মুদ্দাছির/মুদ্দাসির
75|কিয়ামাহ/কিয়ামত/কেয়ামাহ
79|নাযিয়াত/নাজিয়াত
81|তাকভীর/তাকবির
83|মুতাফফিফিন
85|বুরূজ
86|ত্বারিক
87|আ'লা/আলা
88|গাশিয়াহ
89|ফাজর/ফজর
90|বালাদ
92|লায়ল/লাইল
94|ইনশিরাহ/আলাম নাশরাহ
95|ত্বীন
96|আলাক্ব
98|বাইয়্যিনাহ/বায়্যিনাহ
100|আদিয়াত
101|ক্বারিয়াহ
103|আসর
104|হুমাজাহ
105|ফিল
106|কোরাইশ
107|মাঊন
109|কাফিরূন/কাফেরুন
110|নসর/নাসর
113|ফালাক্ব
114|নাছ
"""

private const val BANGLA = """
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
