#!/usr/bin/env python3
"""Builds the tafsir assets for :core:data: Al-Mukhtasar (the abridged explanation) in English and Bangla.

Writes (compact UTF-8 JSON) core/data/src/androidMain/assets/quran/tafsir/{en,bn}/001..114.json, each
[[first ayah, last ayah, text], ...]: ayahs explained together share one text, and one without an
explanation is left out.

The source is quran.db of the Tafsir Center for Quranic Studies (https://tafsir.net), the work's own publisher,
released under CC BY 4.0 at https://huggingface.co/datasets/tafsircenter/tafsir-mcp-data (revision
dbbfa77518a7), table QuranTafseer.

The texts are kept as they are but for two things in the Bangla: the ayah's number each begins with goes, for the
app shows it; and letters that an old font's conversion broke ("শত্রæ" for "শত্রু"), and the misspelt "আলাইহি" of
"peace be upon him", are put right, in 1,168 ayahs. A sign that doesn't belong in the text stops the script.

Usage (from the repo root): python3 -I scripts/build_tafsir.py path/to/quran.db
Tests: python3 scripts/test_build_tafsir.py
"""
import json
import os
import re
import sqlite3
import sys
import unicodedata

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(REPO, "core", "data", "src", "androidMain", "assets", "quran", "tafsir")
COLUMNS = {"en": "Mukhtasaren", "bn": "Mukhtasarbn"}

# Words where the broken letter isn't the one it stands for elsewhere, or is one too many.
BROKEN_WORDS = {
    "তী²": "তীক্ষ্ণ", "নিñিদ্র": "নিশ্ছিদ্র", "সমুজ্জ্ব¡ল": "সমুজ্জ্বল", "শাস্তিÍ": "শাস্তি",
    "পূর্বোল্লিøখিত": "পূর্বোল্লিখিত", "আবিভর্‚ত": "আবির্ভূত", "আলিাইহি": "আলাইহি",
}
# The second half of a joined letter, which belongs before a vowel sign written ahead of it.
BROKEN_TAILS = {"¡": "্ব", "Ÿ": "্ব", "¦": "্ব", "œ": "্ন", "ø": "্ল", "Í": "্ত"}
BROKEN_LETTERS = {"¯": "স", "¤": "ম", "Ð": "ণ্ড", "²": "ক্ষ্ম", "æ": "ু", "ƒ": "ূ", "‚": "ূ"}

BANGLA = "\u0980-\u09ff"
# All that belongs in the Bangla: its letters, these signs, and the Arabic it quotes.
FOREIGN = re.compile(f"[^{BANGLA}\u0600-\u06ff\ufd3e\ufd3f\\s।,.;:!?()\\[\\]‘’“”–-]")
# A dash is one between words, not inside or at the end of one: there it is a broken letter.
DASH_IN_WORD = re.compile(f"[{BANGLA}]–")

NUMBER = re.compile(r"^[০-৯]+(?:\s*[-–.]\s*[০-৯]+)?\s*[.।:]?\s*")


def repaired(text):
    """Bangla [text] with the letters an old font's conversion broke put right."""
    for broken, word in BROKEN_WORDS.items():
        text = text.replace(broken, word)
    text = re.sub(f"([িেৈ]?)([{''.join(BROKEN_TAILS)}])", lambda m: BROKEN_TAILS[m[2]] + m[1], text)
    # The first half of a joined letter, which its vowel sign was written ahead of.
    text = re.sub("›([িেৈ]?)দ্ব", r"ন্দ্ব\1", text)
    # After ড়, whether one character or two, a dash is a vowel sign.
    text = re.sub("([\u09dc\u09bc])–", "\\1\u09c1", text)
    for broken, letter in BROKEN_LETTERS.items():
        text = text.replace(broken, letter)
    # A vowel sign's two halves, the wrong way round.
    text = unicodedata.normalize("NFC", text.replace("াে", "ো"))
    unknown = FOREIGN.findall(text) + DASH_IN_WORD.findall(text)
    if unknown:
        raise ValueError(f"Unknown letters {unknown} in: {text}")
    return text


def cleaned(language, text):
    text = text.strip()
    if language == "bn":
        text = repaired(NUMBER.sub("", text))
    # A few hold nothing but a number or a stop.
    return text if any(ch.isalpha() for ch in text) else ""


def surah_rows(texts):
    """[[first, last, text], ...] of a surah's [texts], ayah 1's first; the same text in a row is one."""
    rows = []
    for ayah, text in enumerate(texts, 1):
        if rows and rows[-1][1] == ayah - 1 and rows[-1][2] == text:
            rows[-1][1] = ayah
        elif text:
            rows.append([ayah, ayah, text])
    return rows


def main():
    db = sqlite3.connect(f"file:{sys.argv[1]}?mode=ro&immutable=1", uri=True)
    for language, column in COLUMNS.items():
        surahs = {}
        for surah, ayah, text in db.execute(
                f"select surahNo, ayahNo, {column} from QuranTafseer order by surahNo, ayahNo"):
            texts = surahs.setdefault(surah, [])
            if ayah != len(texts) + 1:
                raise ValueError(f"{surah}:{ayah} follows {surah}:{len(texts)}")
            texts.append(cleaned(language, text))
        if len(surahs) != 114 or sum(map(len, surahs.values())) != 6236:
            raise ValueError(f"{language}: not the whole Quran")
        os.makedirs(os.path.join(ASSETS, language), exist_ok=True)
        for surah, texts in surahs.items():
            with open(os.path.join(ASSETS, language, f"{surah:03d}.json"), "w", encoding="utf-8") as f:
                json.dump(surah_rows(texts), f, ensure_ascii=False, separators=(",", ":"))
        missing = [f"{surah}:{ayah}" for surah, texts in surahs.items()
                   for ayah, text in enumerate(texts, 1) if not text]
        print(f"{language}: {sum(len(surah_rows(texts)) for texts in surahs.values())} texts; none for {missing}")


if __name__ == "__main__":
    main()
