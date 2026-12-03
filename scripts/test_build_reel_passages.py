#!/usr/bin/env python3
"""Tests for the pure functions of build_reel_passages.py. No network, no bundled assets.

Run from the repo root:  python3 -m unittest scripts/test_build_reel_passages.py -v
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import build_reel_passages as brp


def ayahs(*english: str) -> list[dict]:
    return [{"n": i + 1, "g": i + 1, "en": text} for i, text in enumerate(english)]


class SentenceEndTest(unittest.TestCase):
    def test_full_stops_and_marks_end_a_sentence(self):
        self.assertTrue(brp.ends_sentence("Guide us to the straight path."))
        self.assertTrue(brp.ends_sentence("Will they not then reflect?"))
        self.assertTrue(brp.ends_sentence("Indeed, Allah is Forgiving!"))

    def test_closing_quotes_and_brackets_after_the_stop_still_end_it(self):
        self.assertTrue(brp.ends_sentence('He said, "I know what you do not know."'))
        self.assertTrue(brp.ends_sentence("...the Hereafter [is better]. "))
        self.assertTrue(brp.ends_sentence("They said, 'Peace.'"))

    def test_commas_dashes_colons_and_semicolons_continue(self):
        for text in ("Guide us to the straight path -", "The path of those,", "Say:", "and then;"):
            self.assertFalse(brp.ends_sentence(text), text)


class RukuParseTest(unittest.TestCase):
    def test_reads_the_ruku_starts_in_order(self):
        js = "QuranData.Sura = [[1, 2]];\nQuranData.Ruku = [\n\t[],\n\t[1, 1], [2, 1],\n\t[2, 8]\n];\n"
        self.assertEqual(brp.parse_rukus(js), [(1, 1), (2, 1), (2, 8)])


class CutTest(unittest.TestCase):
    def test_cuts_only_after_a_sentence_end(self):
        section = ayahs("One,", "two.", "Three -", "four.")
        # Each pair is a sentence; at 40 s an ayah, only one pair fits the 60 s target.
        self.assertEqual(brp.cut_section(section, [20_000, 20_000, 20_000, 20_000]), [(0, 1), (2, 3)])

    def test_takes_as_many_sentences_as_fit(self):
        section = ayahs("One.", "Two.", "Three.", "Four.")
        self.assertEqual(brp.cut_section(section, [10_000] * 4), [(0, 3)])

    def test_at_most_five_ayahs_when_sentences_allow(self):
        section = ayahs(*(["Short."] * 7))
        self.assertEqual(brp.cut_section(section, [3_000] * 7), [(0, 4), (5, 6)])

    def test_a_long_sentence_stretches_its_passage(self):
        section = ayahs("A,", "b,", "c,", "d,", "e,", "f.", "G.")
        self.assertEqual(brp.cut_section(section, [3_000] * 7), [(0, 5), (6, 6)])

    def test_the_ruku_end_always_ends_a_passage(self):
        section = ayahs("A,", "b -")
        self.assertEqual(brp.cut_section(section, [5_000, 5_000]), [(0, 1)])

    def test_one_long_ayah_stands_alone(self):
        section = ayahs("Long.", "Next.")
        self.assertEqual(brp.cut_section(section, [70_000, 5_000]), [(0, 0), (1, 1)])


class BuildTest(unittest.TestCase):
    def test_never_crosses_a_ruku_and_drops_what_is_too_long(self):
        texts = {surah: [] for surah in range(1, 115)}
        texts[1] = ayahs("One.", "Two.", "Three.")
        durations = [5_000, 5_000, 130_000]
        passages = brp.build(texts, durations, [(1, 1), (1, 2)])
        # Ruku 2 starts at 1:2; its 1:2-3 run is 135 s, so it is split, and the 130 s ayah is dropped.
        self.assertEqual([(s, a, b) for s, a, b, _, _ in passages], [(1, 1, 1), (1, 2, 2)])


class WeightTest(unittest.TestCase):
    def test_duas_and_mercy_are_favoured(self):
        self.assertEqual(brp.weight_of(["Our Lord, accept [this] from us."], 20_000), brp.FAVOURED)
        self.assertEqual(brp.weight_of(["Indeed, He is Forgiving and Merciful."], 20_000), brp.FAVOURED)

    def test_long_passages_weigh_less(self):
        self.assertEqual(brp.weight_of(["And the stories."], 61_000), brp.LONG)
        self.assertEqual(brp.weight_of(["Be patient."], 61_000), brp.FAVOURED_LONG)
        self.assertEqual(brp.weight_of(["And the stories."], 20_000), brp.NORMAL)


class EncodeTest(unittest.TestCase):
    def test_one_line_per_surah(self):
        lines = brp.encode([(1, 1, 7, "f", 0), (2, 1, 5, "n", 0), (2, 6, 7, "l", 0)])
        self.assertEqual(len(lines), 114)
        self.assertEqual(lines[0], "1-7f")
        self.assertEqual(lines[1], "1-5n,6-7l")
        self.assertEqual(lines[113], "")


if __name__ == "__main__":
    unittest.main()
