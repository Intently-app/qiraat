"""Tests for build_tajweed.py, and of the bundled marks against the bundled text. No network.

Run from the repo root:  python3 -m unittest scripts/test_build_tajweed.py -v
"""
import json
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import build_tajweed as tajweed


class BuildTajweedTest(unittest.TestCase):
    def test_a_mark_moves_with_the_signs_the_app_adds(self):
        source, ours = "ab cd", "a\u06d6 b cd"
        self.assertEqual(
            tajweed.marks(source, ours, [{"rule": "qalqalah", "start": 3, "end": 5}]),
            [(5, 7, "q")],
        )

    def test_a_small_meem_belongs_to_its_letter(self):
        self.assertEqual(
            tajweed.marks("ab", "a\u06e2b", [{"rule": "iqlab", "start": 0, "end": 1}]),
            [(0, 2, "b")],
        )

    def test_where_two_rules_meet_the_later_one_begins(self):
        notes = [{"rule": "ghunnah", "start": 0, "end": 3}, {"rule": "idghaam_ghunnah", "start": 2, "end": 5}]
        self.assertEqual(tajweed.marks("abcde", "abcde", notes), [(0, 2, "g"), (2, 5, "d")])

    def test_another_letter_is_an_error(self):
        with self.assertRaises(ValueError):
            tajweed.positions("abc", "abd")
        with self.assertRaises(ValueError):
            tajweed.positions("abc", "abxc")

    def test_only_a_first_ayah_loses_a_basmala(self):
        self.assertEqual(tajweed.without_basmala(2, 1, "a b c d e f"), ("e f", 8))
        self.assertEqual(tajweed.without_basmala(1, 1, "a b c d"), ("a b c d", 0))
        self.assertEqual(tajweed.without_basmala(9, 1, "a b c d e"), ("a b c d e", 0))
        self.assertEqual(tajweed.without_basmala(2, 2, "a b c d e"), ("a b c d e", 0))

    def test_the_bundled_marks_lie_on_the_bundled_text(self):
        for surah in range(1, tajweed.SURAHS + 1):
            with open(os.path.join(tajweed.QURAN, "tajweed", f"{surah:03}.json"), encoding="utf-8") as file:
                rows = json.load(file)
            text = tajweed.ayahs_of(surah)
            self.assertEqual(len(rows), len(text))
            for ayah, row in enumerate(rows, start=1):
                last = 0
                for mark in filter(None, row.split(",")):
                    start, end = map(int, mark[1:].split("-"))
                    self.assertIn(mark[0], tajweed.LETTERS.values())
                    self.assertTrue(last <= start < end <= len(text[ayah]), f"{surah}:{ayah} {mark}")
                    if mark[0] == "q":
                        self.assertIn(text[ayah][start], "قطبجد", f"{surah}:{ayah} {mark}")
                    if mark[0] == "g":
                        self.assertIn(text[ayah][start], "نم", f"{surah}:{ayah} {mark}")
                    last = end


if __name__ == "__main__":
    unittest.main()
