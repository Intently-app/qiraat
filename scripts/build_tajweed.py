#!/usr/bin/env python3
"""Builds the tajweed colour assets for :core:data from the cpfair/quran-tajweed annotations.

Writes core/data/src/androidMain/assets/quran/tajweed/001..114.json, compact JSON: per surah a list with one
string per ayah, from ayah 1. The string holds the ayah's marks, "<rule><start>-<end>" joined by commas, by
position: [start, end) are UTF-16 offsets into the app's own Arabic of that ayah (quran/text/NNN.json), and
<rule> is one letter:

  s  silent: hamzat al-wasl, the lam of a sun letter, letters written but not read
  t  lengthened by 2        v  by 2, 4 or 6, when stopping there
  f  lengthened by 4 or 5   x  by 6
  g  ghunnah   d  idgham   k  ikhfa   b  iqlab   q  qalqalah

Source: https://github.com/cpfair/quran-tajweed, output/tajweed.hafs.uthmani-pause-sajdah.json, Creative
Commons Attribution 4.0. Its offsets count code points of one copy of Tanzil's Uthmani text, which that project
keeps too (quran-uthmani.txt); it is only read here, to line the two up. The app's text is the same but for the
basmala before a surah's first ayah, and for pause marks and small signs that it adds. So every mark is carried
over letter by letter, and takes in the small signs the app writes after its last letter. The build fails when a
letter of the app's text isn't in the source's, or the other way round.

Usage (from the repo root):
  python3 scripts/build_tajweed.py [--cache DIR]
Tests: python3 -m unittest scripts/test_build_tajweed.py -v
"""
import argparse
import difflib
import json
import os
import sys
import urllib.request

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
QURAN = os.path.join(REPO, "core", "data", "src", "androidMain", "assets", "quran")
DEFAULT_CACHE = os.path.join(os.path.expanduser("~"), ".cache", "qit-tajweed")

MARKS_URL = (
    "https://raw.githubusercontent.com/cpfair/quran-tajweed/master/output/tajweed.hafs.uthmani-pause-sajdah.json"
)
TEXT_URL = "https://github.com/cpfair/quran-tajweed/files/7281388/quran-uthmani.txt"

SURAHS = 114
AYAHS = 6236

LETTERS = {
    "hamzat_wasl": "s",
    "lam_shamsiyyah": "s",
    "silent": "s",
    "madd_2": "t",
    "madd_246": "v",
    "madd_munfasil": "f",
    "madd_muttasil": "f",
    "madd_6": "x",
    "ghunnah": "g",
    "idghaam_ghunnah": "d",
    "idghaam_no_ghunnah": "d",
    "idghaam_shafawi": "d",
    "idghaam_mutajanisayn": "d",
    "idghaam_mutaqaribayn": "d",
    "ikhfa": "k",
    "ikhfa_shafawi": "k",
    "iqlab": "b",
    "qalqalah": "q",
}

# What the app's text adds: pause marks, the rub-el-hizb and sajdah signs, spaces around them, and the small
# meems by a tanween or noon.
ADDED = set(" \u06d6\u06d7\u06d8\u06d9\u06da\u06db\u06dc\u06de\u06e9\u06e2\u06ed")
SMALL_MEEMS = "\u06e2\u06ed"
BASMALA_WORDS = 4


def fetch(url, cache):
    path = os.path.join(cache, url.rsplit("/", 1)[1])
    if not os.path.exists(path):
        os.makedirs(cache, exist_ok=True)
        with urllib.request.urlopen(url, timeout=60) as response:
            body = response.read()
        with open(path, "wb") as out:
            out.write(body)
    with open(path, encoding="utf-8-sig") as text:
        return text.read()


def without_basmala(surah, ayah, text):
    """[text] and how many characters before it went: a surah's first ayah has the basmala before it."""
    if ayah != 1 or surah in (1, 9):
        return text, 0
    rest = text.split(" ", BASMALA_WORDS)[BASMALA_WORDS]
    return rest, len(text) - len(rest)


def positions(source, ours):
    """Where each character of [source] is in [ours]; ValueError if they differ in more than [ADDED]."""
    where = [None] * len(source)
    for tag, a, b, c, d in difflib.SequenceMatcher(None, source, ours, autojunk=False).get_opcodes():
        if tag == "equal":
            for i in range(b - a):
                where[a + i] = c + i
        elif tag != "insert" or not set(ours[c:d]) <= ADDED:
            raise ValueError(f"{source[a:b]!r} became {ours[c:d]!r}")
    return where


def marks(source, ours, annotations):
    """[annotations] on [source] as (start, end, letter) on [ours], in order, none over another."""
    where = positions(source, ours)
    found = []
    for note in annotations:
        start, end = where[note["start"]], where[note["end"] - 1] + 1
        while end < len(ours) and ours[end] in SMALL_MEEMS:
            end += 1
        found.append((start, end, LETTERS[note["rule"]]))
    found.sort()
    # A letter two rules meet on takes the later one's colour: it is where that rule begins.
    return [
        (start, min(end, found[i + 1][0]) if i + 1 < len(found) else end, letter)
        for i, (start, end, letter) in enumerate(found)
        if i + 1 == len(found) or found[i + 1][0] > start
    ]


def encode(found):
    return ",".join(f"{letter}{start}-{end}" for start, end, letter in found)


def ayahs_of(surah):
    with open(os.path.join(QURAN, "text", f"{surah:03}.json"), encoding="utf-8") as text:
        content = json.load(text)
    rows = content if isinstance(content, list) else content["ayahs"]
    return {row["n"]: row["ar"] for row in rows if row["n"] >= 1}


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--cache", default=DEFAULT_CACHE)
    cache = parser.parse_args().cache

    source = {}
    for line in fetch(TEXT_URL, cache).splitlines():
        parts = line.split("|")
        if len(parts) == 3 and parts[0].isdigit():
            source[int(parts[0]), int(parts[1])] = parts[2]
    notes = {(row["surah"], row["ayah"]): row["annotations"] for row in json.loads(fetch(MARKS_URL, cache))}
    if len(source) != AYAHS or len(notes) != AYAHS:
        sys.exit(f"Expected {AYAHS} ayahs, got {len(source)} of text and {len(notes)} of marks")

    out = os.path.join(QURAN, "tajweed")
    os.makedirs(out, exist_ok=True)
    total = 0
    for surah in range(1, SURAHS + 1):
        rows = []
        for ayah, ours in sorted(ayahs_of(surah).items()):
            text, cut = without_basmala(surah, ayah, source[surah, ayah])
            kept = [
                {**note, "start": note["start"] - cut, "end": note["end"] - cut}
                for note in notes[surah, ayah]
                if note["start"] >= cut
            ]
            try:
                found = marks(text, ours, kept)
            except ValueError as difference:
                sys.exit(f"{surah}:{ayah}: {difference}")
            total += len(found)
            rows.append(encode(found))
        with open(os.path.join(out, f"{surah:03}.json"), "w", encoding="utf-8") as file:
            json.dump(rows, file, ensure_ascii=False, separators=(",", ":"))
            file.write("\n")
    print(f"{total} marks in {AYAHS} ayahs")


if __name__ == "__main__":
    main()
