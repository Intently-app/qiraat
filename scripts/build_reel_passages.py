#!/usr/bin/env python3
"""Cuts the Quran into the short, complete passages Reels plays, and writes them as Kotlin.

A reel is one passage: a few ayahs that make a whole thought, so a random one never starts or
stops mid-sentence. The cuts follow two sources:

- the ruku sections of Tanzil's Quran metadata (`quran-data.js`, Creative Commons Attribution 3.0,
  https://tanzil.net/docs/Quran_Metadata): a passage never crosses a ruku boundary;
- inside a ruku, the bundled Saheeh International text (`text/NNN.json`, "en"): a passage ends
  only after an ayah whose English ends a sentence (".", "!" or "?", closing quotes aside).

Within those, passages are 1 to 5 ayahs, as long as fits in TARGET_MS of Alafasy's Arabic (the
lengths from `audio/durations.json`). A sentence that runs past 5 ayahs stretches its passage to
MAX_AYAHS; anything longer than MAX_MS (2:282, the longest ayahs) is left out.

Each passage carries a weight for the shuffle: favoured (x1.4) when it holds a du'a or speaks of
mercy, forgiveness, patience or gratitude; long (x0.7) when it runs 60 s or more.

    python3 scripts/build_reel_passages.py            # writes ReelPassagesData.kt
    python3 scripts/build_reel_passages.py --report   # also prints every passage, for review
"""
import argparse
import json
import os
import re
import sys
import urllib.request

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(REPO, "core", "data", "src", "androidMain", "assets", "quran")
OUT = os.path.join(
    REPO, "core", "domain", "src", "commonMain", "kotlin", "dev", "sadakat", "qiraat", "core",
    "domain", "reels", "ReelPassagesData.kt",
)
TANZIL_URL = "https://tanzil.net/res/text/metadata/quran-data.js"
TANZIL_CACHE = os.path.expanduser("~/.cache/qiraat-tanzil/quran-data.js")

MAX_AYAHS_PREFERRED = 5
MAX_AYAHS = 8
TARGET_MS = 60_000
MAX_MS = 120_000
LONG_MS = 60_000

# Weight classes, as one letter each in the generated table.
NORMAL, FAVOURED, LONG, FAVOURED_LONG = "n", "f", "l", "m"

FAVOURED_WORDS = re.compile(
    r"\bour lord\b|\bmy lord\b|\bmerc(y|iful)\b|\bforgiv|\bpatien|\bgrateful\b|\bgratitude\b",
    re.IGNORECASE,
)
SENTENCE_END = re.compile(r"[.!?][\"'’”)\]]*\s*$")


def ends_sentence(english: str) -> bool:
    """Whether a Saheeh International ayah ends a sentence (not a comma, dash, colon or semicolon)."""
    return bool(SENTENCE_END.search(english.strip()))


def parse_rukus(js: str) -> list[tuple[int, int]]:
    """The (surah, ayah) where each ruku starts, in order, from Tanzil's quran-data.js."""
    block = js.split("QuranData.Ruku = [", 1)[1].split("];", 1)[0]
    return [(int(s), int(a)) for s, a in re.findall(r"\[(\d+),\s*(\d+)\]", block)]


def weight_of(englishes: list[str], duration_ms: int) -> str:
    favoured = any(FAVOURED_WORDS.search(text) for text in englishes)
    long = duration_ms >= LONG_MS
    if favoured and long:
        return FAVOURED_LONG
    if favoured:
        return FAVOURED
    if long:
        return LONG
    return NORMAL


def cut_section(ayahs: list[dict], durations: list[int]) -> list[tuple[int, int]]:
    """
    Cuts one ruku (its ayahs, with their Arabic durations in ms) into passages, as (first, last)
    indexes into the section. Greedy from the start: the longest passage of at most
    MAX_AYAHS_PREFERRED ayahs that ends a sentence and fits TARGET_MS; else the shortest that ends a
    sentence within MAX_AYAHS; else the rest of the sentence wherever it ends.
    """
    passages = []
    start = 0
    n = len(ayahs)
    while start < n:
        ends = [e for e in range(start, n) if e == n - 1 or ends_sentence(ayahs[e]["en"])]
        first_end = ends[0]

        def total(e: int) -> int:
            return sum(durations[start:e + 1])

        fitting = [e for e in ends if e - start < MAX_AYAHS_PREFERRED and total(e) <= TARGET_MS]
        if fitting:
            end = fitting[-1]
        else:
            end = first_end
        passages.append((start, end))
        start = end + 1
    return passages


def build(texts: dict[int, list[dict]], durations: list[int], rukus: list[tuple[int, int]]) -> list[tuple]:
    """Every passage as (surah, from, to, weight, duration_ms), in Quran order, long ones dropped."""
    starts = set(rukus)
    out = []
    for surah in range(1, 115):
        ayahs = texts[surah]
        sections, current = [], []
        for ayah in ayahs:
            if (surah, ayah["n"]) in starts and current:
                sections.append(current)
                current = []
            current.append(ayah)
        sections.append(current)
        for section in sections:
            section_durations = [durations[a["g"] - 1] for a in section]
            for first, last in cut_section(section, section_durations):
                chunk = section[first:last + 1]
                duration = sum(section_durations[first:last + 1])
                if duration > MAX_MS or len(chunk) > MAX_AYAHS:
                    continue
                weight = weight_of([a["en"] for a in chunk], duration)
                out.append((surah, chunk[0]["n"], chunk[-1]["n"], weight, duration))
    return out


def encode(passages: list[tuple]) -> list[str]:
    """One string per surah: `from-to<weight>` per passage, comma-separated (`1-7f,8-10n`)."""
    by_surah = [[] for _ in range(115)]
    for surah, first, last, weight, _ in passages:
        by_surah[surah].append(f"{first}-{last}{weight}")
    return [",".join(items) for items in by_surah[1:]]


def kotlin(lines: list[str]) -> str:
    body = "\n".join(f'    "{line}",' for line in lines)
    return f"""// Generated by scripts/build_reel_passages.py: do not edit.
@file:Suppress("MaxLineLength") // one line of passages per surah

package dev.sadakat.qiraat.core.domain.reels

/**
 * Reels' passages, one string per surah (index 0 = Al-Fatiha): `from-to` and a weight letter per
 * passage, comma-separated. See [ReelPassages].
 */
internal val REEL_PASSAGES: List<String> = listOf(
{body}
)
"""


def load_tanzil() -> str:
    if not os.path.exists(TANZIL_CACHE):
        os.makedirs(os.path.dirname(TANZIL_CACHE), exist_ok=True)
        request = urllib.request.Request(TANZIL_URL, headers={"User-Agent": "Qiraat-passages-builder/1.0"})
        with urllib.request.urlopen(request, timeout=60) as response:
            data = response.read().decode("utf-8")
        with open(TANZIL_CACHE, "w", encoding="utf-8") as f:
            f.write(data)
    with open(TANZIL_CACHE, encoding="utf-8") as f:
        return f.read()


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n", 1)[0])
    parser.add_argument("--report", action="store_true", help="print every passage for review")
    parser.add_argument("--out", default=OUT, help="where to write the Kotlin table")
    args = parser.parse_args()

    texts = {}
    for surah in range(1, 115):
        with open(os.path.join(ASSETS, "text", f"{surah:03d}.json"), encoding="utf-8") as f:
            texts[surah] = json.load(f)
    with open(os.path.join(ASSETS, "audio", "durations.json"), encoding="utf-8") as f:
        durations = json.load(f)["verses"]["ar"]
    rukus = parse_rukus(load_tanzil())

    passages = build(texts, durations, rukus)
    with open(args.out, "w", encoding="utf-8") as f:
        f.write(kotlin(encode(passages)))

    covered = sum(last - first + 1 for _, first, last, _, _ in passages)
    counts = {w: sum(1 for p in passages if p[3] == w) for w in (NORMAL, FAVOURED, LONG, FAVOURED_LONG)}
    print(f"{len(passages)} passages over {covered} of 6236 ayahs; weights {counts}", file=sys.stderr)
    if args.report:
        for surah, first, last, weight, duration in passages:
            span = f"{first}" if first == last else f"{first}-{last}"
            print(f"{surah}:{span}\t{weight}\t{duration / 1000:.0f}s\t{texts[surah][first - 1]['en'][:90]}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
