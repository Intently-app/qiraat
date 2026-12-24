#!/usr/bin/env python3
"""Tests for build_word_roots.py. No source database needed.

Run from the repo root:  python3 scripts/test_build_word_roots.py
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import build_word_roots as bwr

RAHMAN = ("{الرَّحْمَنِ}: اسْمٌ، مُذَكَّرٌ، مُفْرَدٌ، مُشْتَقٌّ، صِيغَةُ مُبَالَغَةٍ سَمَاعِيَّةٌ، مِنَ الْفِعْلِ الثُّلَاثِيِّ: "
          "(رَحِمَ يَرْحَمُ)، مِنْ بَابِ: (عَلِمَ يَعْلَمُ)، عَلَى وَزْنِ: (فَعْلَانُ)، مِنْ مَادَّةِ: (رحم).")
RABB_FROM = ("{عَالِمٌ}: اسْمٌ، مُذَكَّرٌ، مُفْرَدٌ، مُشْتَقٌّ، اسْمُ فَاعِلٍ، مِنَ الْفِعْلِ الثُّلَاثِيِّ: (عَلِمَ يَعْلَمُ)، "
             "مِنْ بَابِ: (عَلِمَ يَعْلَمُ)، عَلَى وَزْنِ: (فَاعِلٌ)، مِنْ مَادَّةِ: (علم).")
TAALAMUN = ("{تَعْلَمُونَ}: فِعْلٌ مُضَارِعٌ لِلْمُخَاطَبِينَ، مَبْنِيٌّ لِلْمَعْلُومِ، مُتَصَرِّفٌ، صَحِيحٌ سَالِمٌ، "
            "مِنْ بَابِ: (عَلِمَ يَعْلَمُ)، عَلَى وَزْنِ: (تَفْعَلُ)، مِنْ مَادَّةِ: (علم).")
ALLAH = "{اللَّهِ}: اسْمٌ، مُذَكَّرٌ، مُفْرَدٌ، جَامِدٌ، مِنْ مَادَّةِ: (أله)."
ALLA = "{أَنْ}: حَرْفٌ مَبْنِيٌّ، {لَا}: حَرْفٌ مَبْنِيٌّ."
BAAD, MA = "{بَعْدَ}: اسْمٌ، مُذَكَّرٌ، مُفْرَدٌ، جَامِدٌ، عَلَى وَزْنِ: (فَعْلٌ)، مِنْ مَادَّةِ: (بعد).", "{مَا}: اسْمٌ مَبْنِيٌّ."


def one(sentence):
    return bwr.main_part([bwr.analyse(*part) for part in bwr.split_parts(sentence)])


class AnalyseTest(unittest.TestCase):
    def test_a_noun(self):
        a = one(RAHMAN)
        self.assertEqual((a["kind"], a["detail"], a["root"], a["pattern"]), ("intensive", "m s", "رحم", "فَعْلَانُ"))
        self.assertEqual(a["verb"], "رَحِمَ يَرْحَمُ")

    def test_a_verb(self):
        a = one(TAALAMUN)
        self.assertEqual((a["kind"], a["detail"], a["root"]), ("verb", "present 2mp", "علم"))

    def test_two_are_not_many(self):
        for said, who in (("لِلْغَائِبِينَ", "3mp"), ("لِلْغَائِبَيْنِ", "3md"), ("لِلْغَائِب", "3md"), ("لِلْغَائِبِ", "3ms"),
                          ("لِلْمُخَاطَبِينَ", "2mp"), ("لِلْمُخَاطَب", "2md"), ("لِلْمُتَكَلِّمِينَ", "1p")):
            self.assertEqual(bwr.person(f"فِعْلٌ مَاضٍ {said}، مُتَصَرِّفٌ"), who, said)

    def test_a_dropped_hamza_is_not_shown(self):
        self.assertEqual(bwr.shown_pattern("يُؤَفْعِلُ"), "يُفْعِلُ")
        self.assertEqual(bwr.shown_pattern("مُفَاعِلٌ"), "مُفَاعِلٌ")

    def test_each_part_of_a_word_is_read(self):
        self.assertEqual([part for part, _ in bwr.split_parts(ALLA)], ["أَنْ", "لَا"])
        self.assertEqual(one(ALLA)["kind"], "particle")

    def test_a_term_that_is_not_known_stops_the_build(self):
        with self.assertRaises(ValueError):
            one(ALLAH.replace("جَامِدٌ", "شَيْءٌ آخَرُ"))
        with self.assertRaises(ValueError):
            one("{مَا}: كَلِمَةٌ.")


class BaseTest(unittest.TestCase):
    def test_the_name_of_allah_is_never_taken_apart(self):
        for word in ("اللَّهِ", "اللَّهُ", "اللَّهَ", "اللَّهُمَّ"):
            a = one(ALLAH.replace("اللَّهِ", word))
            self.assertEqual((a["kind"], a["root"], bwr.base_of(a, {})), ("allah", "", bwr.ALLAH), word)
        self.assertFalse(bwr.is_allah("إِلَهٌ"))
        self.assertFalse(bwr.is_allah("اللَّهْوِ"))

    def test_the_article_and_the_ending_go(self):
        for word, root, base in (
            ("الْكِتَابُ", "كتب", "كِتَاب"), ("الشَّمْسَ", "شمس", "شَمْس"), ("اللَّيْلِ", "ليل", "لَيْل"),
            ("الْمَلْعُونَةَ", "لعن", "مَلْعُونَة"), ("التَّلَاقِ", "لقي", "تَلَاق"), ("كِتَابًا", "كتب", "كِتَاب"),
        ):
            self.assertEqual(bwr.noun_base(word, root), base, word)

    def test_a_root_s_own_letters_stay(self):
        for word, root, base in (
            ("الْتِفَاتٌ", "لفت", "الْتِفَات"), ("هُدًى", "هدي", "هُدَى"), ("حَقٍّ", "حقق", "حَقّ"),
            ("حَيًّا", "حيي", "حَيّ"), ("رَبِّ", "ربب", "رَبّ"),
        ):
            self.assertEqual(bwr.noun_base(word, root), base, word)

    def test_a_cut_noun_keeps_its_doubled_kasra(self):
        self.assertEqual(bwr.noun_base("آتٍ", "أتي", keeps_kasra=True), "آتٍ")

    def base(self, word, root, pattern="", singular="", cut=False):
        a = {"kind": "noun", "root": root, "word": word, "pattern": pattern, "singular": singular, "cut": cut}
        return bwr.base_of(a, {})

    def test_a_note_that_no_singular_was_heard_is_not_a_word(self):
        self.assertEqual(self.base("نِسَاءً", "نسو", "فِعَالٌ", "لَمْ يُسْمَعْ"), "")

    def test_of_several_singulars_the_first_is_shown(self):
        for said, base in (("أُسْطُورَةٌ وَإِسْطَارٌ", "أُسْطُورَة"), ("وَتِدٌ وَوَتَدٌ", "وَتِد"), ("حَاوِيَةٌ أَو حَاوِيَاءُ", "حَاوِيَة")):
            self.assertEqual(self.base("", "سطر", singular=said), base)

    def test_a_hamza_sits_as_it_does_at_the_end(self):
        for word, base in (("شَيْئًا", "شَيْء"), ("هَنِيئًا", "هَنِيء"), ("خَاسِئًا", "خَاسِئ"), ("السَّيِّئِ", "سَيِّئ")):
            self.assertEqual(self.base(word, "شيأ", "فَعْلٌ"), base, word)

    def test_a_taa_opened_for_what_was_joined_closes(self):
        for word, root, pattern, base in (
            ("صَلَاتِ", "صلو", "فَعَلٌ", "صَلَاة"), ("مَوْتَتَ", "موت", "فَعْلَةٌ", "مَوْتَة"),
            ("مَوْتَتُ", "موت", "فَعْلٌ", "مَوْتَة"), ("بَيْتِ", "بيت", "فَعْلٌ", "بَيْت"), ("نَبَاتُ", "نبت", "فَعَالٌ", "نَبَات"),
            ("الطَّاغُوتِ", "طغو", "فَعَلُوتٌ", "طَاغُوت"), ("ذَاتِ", "ذو", "", "ذَات"),
        ):
            self.assertEqual(self.base(word, root, pattern), base, word)

    def test_the_alef_of_a_singular_is_its_own(self):
        self.assertEqual(self.base("عِصِيُّ", "عصو", "فُعُولٌ", "عَصًا"), "عَصَا")

    def test_a_whole_feminine_loses_its_doubled_kasra(self):
        self.assertEqual(self.base("رَاضِيَةٍ", "رضو", "فَاعِلَةٌ", cut=True), "رَاضِيَة")

    def test_he_sees_is_written_without_its_hamza(self):
        a = {"kind": "verb", "root": "رأي", "form": "فتح"}
        self.assertEqual(bwr.base_of(a, {("رأي", "فتح"): "رَأَى يَرْأَى"}), "رَأَى يَرَى")


class BuildTest(unittest.TestCase):
    def test_a_verb_is_looked_up_by_the_verb_its_nouns_name(self):
        surahs, index = bwr.build(
            {(1, 1): "تَعْلَمُونَ ۚ عَٰلِمٌ"}, {(1, 1): [TAALAMUN, RABB_FROM]}, {(1, 1): ["تَعْلَمُونَ", "عَٰلِمٌ"]})
        self.assertEqual(surahs[1]["ayahs"], [[0, 1]])
        self.assertEqual(surahs[1]["forms"][0], ["verb", "present 2mp", "علم", "عَلِمَ يَعْلَمُ", "تَفْعَلُ"])
        self.assertEqual(index, {"علم": [200, 201]})

    def test_two_words_written_as_one_take_the_part_with_a_root(self):
        surahs, index = bwr.build({(1, 1): "بَعْدَمَا"}, {(1, 1): [BAAD, MA]}, {(1, 1): ["بَعْدَ", "مَا"]})
        self.assertEqual((surahs[1]["ayahs"], index), ([[0]], {"بعد": [200]}))

    def test_one_word_written_as_two_stands_for_both(self):
        self.assertEqual(bwr.lined_up(["لَّوْ", "مَا", "تَأْتِينَا"], ["لَّوْمَا", "تَأْتِينَا"]), [[0], [0], [1]])

    def test_other_words_are_refused(self):
        with self.assertRaises(ValueError):
            bwr.lined_up(["قَالَ"], ["بَعْدَ", "مَا"])


if __name__ == "__main__":
    unittest.main()
