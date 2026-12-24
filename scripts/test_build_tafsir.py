#!/usr/bin/env python3
"""Tests for build_tafsir.py. No source database needed.

Run from the repo root:  python3 scripts/test_build_tafsir.py
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import build_tafsir as bt


class RepairTest(unittest.TestCase):
    def test_broken_letters_are_put_right(self):
        for broken, word in (
            ("শত্রæ", "শত্রু"), ("কর্মকাÐের", "কর্মকাণ্ডের"), ("আহŸান", "আহ্বান"), ("মহত্ত¡", "মহত্ত্ব"),
            ("বিদ্রƒপ", "বিদ্রূপ"), ("যতœ", "যত্ন"), ("সান্ত¦না", "সান্ত্বনা"), ("সূ²", "সূক্ষ্ম"), ("গøানি", "গ্লানি"),
            ("ভ‚মি", "ভূমি"), ("দ্ব›দ্ব", "দ্বন্দ্ব"), ("পড়–ন", "পড়ুন"), ("¯্রষ্টা", "স্রষ্টা"), ("ন¤্র", "নম্র"), ("নি¤œ", "নিম্ন"),
        ):
            self.assertEqual(bt.repaired(broken), word)

    def test_a_letter_goes_before_the_vowel_sign_written_ahead_of_it(self):
        for broken, word in (("সত্তে¡ও", "সত্ত্বেও"), ("¯িœগ্ধ", "স্নিগ্ধ"), ("¯েœহ", "স্নেহ"), ("নি¤েœাক্ত", "নিম্নোক্ত"),
                             ("¯্রােত", "স্রোত"), ("দ্ব›েদ্ব", "দ্বন্দ্বে")):
            self.assertEqual(bt.repaired(broken), word)

    def test_words_broken_in_a_way_of_their_own(self):
        self.assertEqual(bt.repaired("তী² সূ² নিñিদ্র শাস্তিÍ"), "তীক্ষ্ণ সূক্ষ্ম নিশ্ছিদ্র শাস্তি")
        for letter in ("\u09dc", "\u09a1\u09bc"):
            self.assertEqual(bt.repaired(f"প{letter}–ন"), "প\u09a1\u09bc\u09c1ন")
        self.assertEqual(bt.repaired("আবিভর্‚ত (আলিাইহিস-সালাম)"), "আবির্ভূত (আলাইহিস-সালাম)")

    def test_a_broken_letter_that_is_not_known_stops_the_build(self):
        for broken in ("কÛ", "ক„", "ক…", "কx", "ক–খ"):
            with self.assertRaises(ValueError, msg=broken):
                bt.repaired(broken)

    def test_signs_and_quoted_arabic_belong(self):
        text = "“আল্লাহ” – তা‘আলা (أ، ب): মু’মিন; হ্যাঁ!"
        self.assertEqual(bt.repaired(text), text)


class RowsTest(unittest.TestCase):
    def test_the_number_goes_and_only_it(self):
        self.assertEqual(bt.cleaned("bn", "১৬. কিংবা ৩ জন।"), "কিংবা ৩ জন।")
        self.assertEqual(bt.cleaned("bn", "৩-৪. হে নবী!"), "হে নবী!")
        self.assertEqual(bt.cleaned("bn", "৪৯. ৫০. হে রাসূল!"), "হে রাসূল!")
        self.assertEqual(bt.cleaned("en", " 3 days. "), "3 days.")
        self.assertEqual(bt.cleaned("bn", "৩."), "")

    def test_ayahs_explained_together_are_one(self):
        self.assertEqual(bt.surah_rows(["a", "b", "b", "", "b", "c"]),
                         [[1, 1, "a"], [2, 3, "b"], [5, 5, "b"], [6, 6, "c"]])


if __name__ == "__main__":
    unittest.main()
