#!/usr/bin/env python3
"""Tests for build_hadith_numbers.py. None of its sources needed.

Run from the repo root:  python3 scripts/test_build_hadith_numbers.py
"""
import os
import sys
import json
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import build_hadith_numbers as bhn

INTENTIONS = "عن عمر بن الخطاب رضي الله عنه قال: قال رسول الله صلى الله عليه وسلم: «إنما الأعمال بالنيات، وإنما لكل امرئ ما نوى»."
AT_ONE = "حدثنا الحميدي عن سفيان عن علقمة قال سمعت عمر بن الخطاب قال سمعت رسول الله يقول إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ وَإِنَّمَا لِكُلِّ امْرِئٍ مَا نَوَى"
BY_ANOTHER = "عن أنس قال قال رسول الله إنما الأعمال بالنيات وإنما لكل امرئ ما نوى"
OTHER = "عن أبي هريرة عن النبي قال الإيمان بضع وستون شعبة والحياء شعبة من الإيمان"


def copies(first, second, book="bukhari"):
    def rows(texts):
        return [(number, bhn.words(text)) for number, text in texts]
    return bhn.Copies({(book, 1): rows(first), (book, 2): rows(second)})


def hadith(text=INTENTIONS, attribution="رواه البخاري", reference=""):
    return {"hadeeth": text, "attribution": attribution, "reference": reference}


class WordsTest(unittest.TestCase):
    def test_vowels_honours_and_attached_letters_do_not_count(self):
        self.assertEqual(bhn.words("وَالصَّلَاةُ عَلَى النَّبِيِّ صلى الله عليه وسلم"), bhn.words("الصلاه علي نبي"))

    def test_who_tells_it(self):
        self.assertEqual(bhn.companion(INTENTIONS), ["عمر", "بن", "خطاب"])
        self.assertEqual(bhn.told_by(["عمر", "بن", "خطاب"], bhn.words(AT_ONE)), "yes")
        self.assertEqual(bhn.told_by(["عمر", "بن", "خطاب"], bhn.words(BY_ANOTHER)), "no")

    def test_a_name_is_not_cut_at_its_own_last_letters(self):
        self.assertEqual(bhn.companion("عن عمران بن حصين «أنّ النبي صلى الله عليه وسلم فدى»"), ["عمران", "بن", "حصين"])
        self.assertEqual(bhn.companion("عن عثمان أن النبي توضأ"), ["عثمان"])

    def test_a_note_within_the_name_is_passed_over(self):
        self.assertEqual(bhn.companion("عن أبي خبيب -بضم الخاء المعجمة- عبد الله بن الزبير رضي الله عنهما قال"),
                         ["ابي", "خبيب", "عبد", "الله", "بن", "زبير"])
        self.assertEqual(bhn.companion("عن عبد الرحمن بن أبي عميرة وكان من أصحاب رسول الله"),
                         ["عبد", "رحمن", "بن", "ابي", "عميره"])

    def test_a_like_name_further_on_is_another_person(self):
        # Muslim 979 and 980: nearly the same words, told by Abu Sa'id and by Jabir.
        name = bhn.companion("عن أبي سعيد الخدري رضي الله عنه قال")
        at_979 = "عن سفيان بن عيينة عن عمرو بن يحيى بن عمارة عن أبيه عن أبي سعيد الخدري عن النبي قال"
        at_980 = "حدثنا هارون بن معروف وهارون بن سعيد الأيلي حدثنا ابن وهب عن أبي الزبير عن جابر بن عبد الله عن رسول الله"
        self.assertEqual(bhn.told_by(name, bhn.words(at_979)), "yes")
        self.assertEqual(bhn.told_by(name, bhn.words(at_980)), "no")

    def test_a_mother_is_not_a_father_of_the_same_name(self):
        name = bhn.companion("عن أم سلمة رضي الله عنها قالت")
        self.assertEqual(bhn.told_by(name, bhn.words("عن عروة عن زينب عن أم سلمة قالت")), "yes")
        self.assertEqual(bhn.told_by(name, bhn.words("عن الزهري عن أبي سلمة عن أبي هريرة")), "no")

    def test_a_son_who_tells_it_from_his_father(self):
        name = bhn.companion("عن بريدة رضي الله عنه قال")
        self.assertEqual(bhn.told_by(name, bhn.words("عن علقمة بن مرثد عن سليمان بن بريدة عن أبيه قال")), "yes")
        self.assertEqual(bhn.told_by(name, bhn.words("عن سليمان بن بريدة عن عمران")), "no")

    def test_a_name_many_have_is_unsure(self):
        self.assertEqual(bhn.told_by(["عبد", "الله"], ["عن", "عبد", "الله", "قال"]), "unsure")


class NamedTest(unittest.TestCase):
    def test_agreed_upon_is_both(self):
        self.assertEqual(bhn.named("متفق عليه"), ["bukhari", "muslim"])

    def test_every_collection_in_its_order(self):
        self.assertEqual(bhn.named("رواه أحمد والترمذي وابن ماجه وأبو داود والنسائي"),
                         ["abudawud", "tirmidhi", "nasai", "ibnmajah", "ahmad"])

    def test_other_books_of_the_same_authors_are_not_these(self):
        self.assertEqual(bhn.named("رواه أبو داود والنسائي في الكبرى وأحمد"), ["abudawud", "ahmad"])
        self.assertEqual(bhn.named("رواه البخاري في الأدب المفرد"), [])
        self.assertEqual(bhn.named("رواه مسلم في مقدمته"), [])
        self.assertEqual(bhn.named("رواه أبو داود الطيالسي"), [])

    def test_a_note_is_not_an_attribution(self):
        self.assertEqual(bhn.named("رواه ابن حبان، وأصله في صحيح مسلم"), [])
        self.assertEqual(bhn.named("رواه مسلم. تنبيه: روى البخاري الحديث مختصرا"), ["muslim"])


class CitedTest(unittest.TestCase):
    def test_numbers_after_volume_and_page(self):
        found = bhn.cited("صحيح البخاري (9/ 2) (6864).\nصحيح مسلم (3/ 1304) (1678).\nبهجة الناظرين، للهلالي (1/ 359).")
        self.assertEqual(found, {"bukhari": {6864}, "muslim": {1678}})

    def test_an_edition_is_no_number(self):
        self.assertFalse(any(bhn.cited("صحيح مسلم، ت: محمد فؤاد عبد الباقي، ط. دار إحياء التراث، 1423ه.").values()))
        self.assertFalse(any(bhn.cited("السنن الكبرى للنسائي (9/ 87) (9963).").values()))


class DecideTest(unittest.TestCase):
    def decide(self, first, second, **how):
        decisions, hidden = bhn.numbers_of(hadith(**how), copies(first, second))
        self.assertEqual(set(decisions), set(hidden))
        return decisions["bukhari"]

    def test_the_same_wording_at_one_number_in_both_copies(self):
        both = [(1, AT_ONE), (9, OTHER)]
        self.assertEqual(self.decide(both, both), (1, "found"))

    def test_copies_that_differ_leave_it_open(self):
        self.assertIsNone(self.decide([(3, AT_ONE), (9, OTHER)], [(1, AT_ONE), (9, OTHER)]))

    def test_the_same_words_told_by_another_are_another_hadith(self):
        both = [(1, BY_ANOTHER), (9, OTHER)]
        self.assertIsNone(self.decide(both, both))

    def test_the_source_s_own_number_stands_where_its_wording_is_there(self):
        both = [(1, AT_ONE), (9, OTHER), (54, AT_ONE)]
        self.assertEqual(self.decide(both, both, reference="صحيح البخاري (1/ 20) (54)."), (54, "source"))

    def test_a_slip_in_the_source_s_number_is_put_right(self):
        both = [(1, AT_ONE), (9, OTHER)]
        self.assertEqual(self.decide(both, both, reference="صحيح البخاري (1/ 20) (9)."), (1, "corrected"))

    def test_a_number_of_the_source_s_that_cannot_be_checked_is_doubtful(self):
        both = [(9, OTHER)]
        self.assertEqual(self.decide(both, both, reference="صحيح البخاري (1/ 20) (9)."), (9, "doubtful"))

    def test_only_muslim_may_be_one_too_low_in_the_first_copy(self):
        found = [bhn.Found(1.0, 1468, "yes")]
        self.assertTrue(bhn.same_in_first("muslim", 1469, found))
        self.assertFalse(bhn.same_in_first("bukhari", 1469, found))


class AnswersTest(unittest.TestCase):
    def decided(self, decision, answer, number=2):
        one = {"id": "7"}
        answers = {"7-muslim": {"answer": answer, "number": number}}
        [(_, decisions, _)] = bhn.with_answers([(one, {"bukhari": (1, "found"), "muslim": decision}, {})], answers)
        self.assertEqual(decisions["bukhari"], (1, "found"))
        return bhn.line(7, decisions), decisions["muslim"][1] in bhn.TO_REVIEW if decisions["muslim"] else False

    def test_a_confirmed_number_is_shown_and_not_asked_about_again(self):
        self.assertEqual(self.decided((2, "likely"), "yes"), ("7 b1 m2", False))
        self.assertEqual(self.decided((2, "doubtful"), "yes"), ("7 b1 m2", False))
        self.assertEqual(self.decided(None, "yes"), ("7 b1 m2", False))

    def test_a_refused_number_is_never_shown_however_sure_the_script_was(self):
        for how in ("likely", "corrected", "found", "source"):
            self.assertEqual(self.decided((2, how), "no"), ("7 b1 m", False))

    def test_a_no_is_about_that_number_only(self):
        self.assertEqual(self.decided((3, "found"), "no"), ("7 b1 m3", False))

    def test_an_unsure_one_is_not_shown_and_is_asked_again(self):
        self.assertEqual(self.decided((2, "corrected"), "unsure"), ("7 b1 m", True))

    def test_an_answer_to_no_question_or_that_is_none_is_a_slip(self):
        with self.assertRaises(AssertionError):
            bhn.with_answers([({"id": "7"}, {"bukhari": None}, {})], {"8-bukhari": {"answer": "yes", "number": 1}})
        with self.assertRaises(AssertionError):
            self.decided((2, "likely"), "maybe")

    def test_the_answers_kept_are_of_known_collections(self):
        with open(bhn.ANSWERS, encoding="utf-8") as f:
            for key, answer in json.load(f).items():
                self.assertRegex(key, rf"^\d+-({'|'.join(bhn.BOOKS)})$")
                self.assertIn(answer["answer"], ("yes", "no", "unsure"))
                self.assertGreater(answer["number"], 0)


class TableTest(unittest.TestCase):
    def test_what_is_not_sure_is_named_without_a_number(self):
        self.assertEqual(bhn.line(7, {"bukhari": (1, "found"), "muslim": (2, "likely"), "ahmad": None}), "7 b1 m a")

    def test_a_topic_counts_those_of_its_narrower_ones_once(self):
        topics = [{"id": "5", "parent_id": None}, {"id": "51", "parent_id": "5"}, {"id": "52", "parent_id": "5"}]
        some = [{"id": "1", "categories": ["51", "52"]}, {"id": "2", "categories": ["5"]}]
        counts = bhn.topic_counts(some, {"en": topics, "bn": topics}, {"en": {1, 2}, "bn": {2}})
        self.assertEqual(counts, {5: [2, 1], 51: [1, 0], 52: [1, 0]})


if __name__ == "__main__":
    unittest.main()
