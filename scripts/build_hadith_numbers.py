#!/usr/bin/env python3
"""Finds the numbers of HadeethEnc.com's hadith in the collections they are from.

The source names a hadith's collections ("Agreed upon", "Narrated by Muslim") and gives its number for about a
third of them. The others are found by their Arabic wording in two numbered copies of the collections. The texts
only serve to find the numbers: no text goes into the app.

Writes core/domain/.../hadith/HadithNumbersData.kt:
  HADITH_NUMBERS       a line for every hadith the source grades plainly sahih: its id, then its collections by
                       letter (see BOOKS), each with its number, or without one where it isn't sure
  HADITH_TOPIC_COUNTS  a line for every topic: its id, then how many of those hadith it holds in English and Bangla

A number is taken when
  - the source gives it, and the wording there is of the same hadith; or
  - the wording is found nearly word for word, told by the same companion, at one number in both copies.
Where the source's own number holds another hadith while the wording stands at one of these, that one is taken.
All else is written to DIR/review.json for a person to decide, and the collection is named without a number.
What was decided is in scripts/hadith_number_answers.json, {"<hadith>-<collection>": {"answer": ..., "number": ...}}:
"yes", that number is of the same hadith, so it is shown; "no", it is another's and never shown; "unsure", it isn't
shown and stays in the review.

The numbers are those of the usual Arabic editions: al-Bukhari as in Fath al-Bari, Muslim as counted by Muhammad
Fuad Abd al-Baqi, Ahmad as in the ar-Risalah edition.

Sources, read from DIR:
  topics/{en,bn}.json   https://hadeethenc.com/api/v1/categories/list/?language=en
  lists/{en,bn}.json    the ids listed in a language, from /hadeeths/list/
  hadith/<id>.json      https://hadeethenc.com/api/v1/hadeeths/one/?language=ar&id=<id>
  first/<book>.json     ara-<book>1.min.json of https://github.com/fawazahmed0/hadith-api (Unlicense). In its
                        Muslim some numbers are one too low.
  second/<book>.jsonl.gz  jsonl/<book>.jsonl.gz in release 0.11.4 of https://github.com/samt-qa/open-hadith-data
                        (its numbering: Creative Commons Attribution 4.0)

Usage (from the repo root): python3 -I scripts/build_hadith_numbers.py DIR
Tests: python3 scripts/test_build_hadith_numbers.py
"""
import collections
import functools
import glob
import gzip
import json
import math
import os
import re
import sys
import unicodedata
from concurrent.futures import ProcessPoolExecutor
from difflib import SequenceMatcher

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(REPO, "core", "domain", "src", "commonMain", "kotlin", "dev", "sadakat", "qiraat", "core", "domain",
                   "hadith", "HadithNumbersData.kt")
ANSWERS = os.path.join(REPO, "scripts", "hadith_number_answers.json")
LANGUAGES = ("en", "bn")
SAHIH = "صحيح"

# The collections shown, in the order they are named, and their letter in the table.
BOOKS = {"bukhari": "b", "muslim": "m", "abudawud": "d", "tirmidhi": "t", "nasai": "n", "ibnmajah": "i", "ahmad": "a"}
FIRST_COPY = ("bukhari", "muslim", "abudawud", "tirmidhi", "nasai", "ibnmajah")

# How the source names them, in the letters of [plain].
NAMED = {
    "bukhari": "البخاري|متفق", "muslim": "مسلم|متفق", "abudawud": "داود", "tirmidhi": "الترمذي", "nasai": "النسا[يء]",
    "ibnmajah": "ماج[هة]", "ahmad": "احمد",
}
# Other books of the same authors, others of the same name, and Muslim's introduction, which isn't counted.
OTHER_BOOKS = re.compile(
    "(?:ال)?بخاري في (?:خلق|الادب|التاريخ)|داود الطيالسي|النسايي?(?: في)?(?: السنن)? الكبري|مسلم في مقدمته")
# What follows says how the wording differs, or where something like it is found.
NOTE = re.compile(r"ملحوظ|ملاحظ|تنبيه|للفايده|واصل|وهذا لفظ|فهذا لفظ|لكن|وليس|دون |ولفظ|بلفظ|بدون|بمعناه|ومن تسمع")
# How a line of the source's references begins that gives a number.
CITED = {
    "bukhari": "صحيح (?:الامام )?البخاري|الجامع المسند الصحيح", "muslim": "صحيح (?:الامام )?مسلم|المسند الصحيح المختصر",
    "abudawud": "سنن ابي ?داود", "tirmidhi": "(?:سنن|جامع) الترمذي", "nasai": "(?:سنن|المجتبي).{0,14}النساي",
    "ibnmajah": "سنن ابن ?ماج[هة]", "ahmad": "مسند (?:الامام )?احمد",
}
NUMBER = re.compile(r"\(\s*\d+\s*/\s*\d+\s*\)\s*[،,]?\s*\(\s*(?:ح|رقم|برقم)?\s*:?\s*(\d+)|(?:رقم|برقم|ح)\s*:?\s*\(?\s*(\d+)")

HONOURS = re.compile("صلي الله عليه (?:وعلي اله )?وسلم|رضي الله (?:تعالي )?عنه(?:ما|م|ن|ا)?|عليه (?:الصلاه و)?السلام|عز وجل")
PREFIXES = ("وال", "فال", "بال", "ال", "لل", "و", "ف")
# In so many names that they tell nobody apart.
COMMON_NAMES = {"بن", "ابن", "ابي", "ابو", "ابا", "ام", "بنت", "عبد", "له", "الله", "رحمن", "امير", "مومنين", "رسول", "نبي",
                "زوج", "صحابي", "انصاري"}

KIN = {"بن": "son", "ابن": "son", "بنت": "daughter", "ابي": "father", "ابو": "father", "ابا": "father", "ام": "mother"}

NEARLY_THE_SAME = 0.8  # Of the wording, rare words counting for more.
NEARLY_THE_SAME_ALONE = 0.9  # In a collection of which there is one copy.
THE_SAME_HADITH = 0.5
PERHAPS = 0.3

Found = collections.namedtuple("Found", "score number told")


def unmarked(text):
    text = "".join(c for c in unicodedata.normalize("NFKC", text) if not unicodedata.combining(c)).replace("ـ", "")
    return re.sub("[أإآٱا]", "ا", text)


def plain(text):
    """[text] without vowels or signs, and in one spelling."""
    text = unmarked(text).replace("ى", "ي").replace("ئ", "ي").replace("ؤ", "و").replace("ة", "ه").replace("ء", "")
    return " ".join(re.sub(r"[^\u0621-\u064a0-9 ]+", " ", text).split())


def stem(word):
    """[word] without an attached "and", "so" or "the", which copies of one hadith add and drop."""
    for prefix in PREFIXES:
        if word.startswith(prefix) and len(word) - len(prefix) >= 3:
            return word[len(prefix):]
    return word


@functools.lru_cache(64)
def words(text):
    return [stem(word) for word in HONOURS.sub(" ", plain(text)).split()]


@functools.lru_cache(64)
def spoken(text):
    """The words in quotes, where the source marks what was said; else all."""
    quoted = words(" ".join(re.findall("[«\"“](.+?)[»\"”]", text, re.S)))
    return quoted if len(quoted) >= 6 else words(text)


@functools.lru_cache(64)
def companion(text):
    """Who tells it, as the source begins: "Abu Hurayrah, may Allah be pleased with him, said"."""
    begins = re.match(r"و?(?:عن|حديث)\s+(.{3,70}?)(?:\s*(?:[-–—(،,:«\"“]|رضي|قال|مرفوع)|\s+(?:ان\b|انه|وكان))",
                      " ".join(re.sub(r"\s-[^-]{2,40}-\s", " ", unmarked(text)).split()))
    return [stem(word) for word in plain(begins.group(1)).split()] if begins else []


def names_in(text):
    """The names in [text] that tell people apart, each with what it is there: a person's own, or his father's, his
    son's or her child's, as in "son of Sa'id" and "Abu Sa'id"."""
    return [(KIN.get(text[place - 1], "") if place else "", word, place) for place, word in enumerate(text)
            if word not in COMMON_NAMES]


def told_by(name, entry):
    """Whether [entry] names the companion [name]: yes, no, or unsure where the name could be many a one's. "Harun son
    of Sa'id" isn't Abu Sa'id; but "the son of Buraydah, from his father" is told by Buraydah."""
    own = {(kin, word) for kin, word, _ in names_in(name)}
    if not own:
        return "unsure"
    for kin, word, place in names_in(entry):
        if (kin, word) in own or kin == "son" and ("", word) in own and "ابيه" in entry[place + 1:place + 7]:
            return "yes"
    # "Abdullah" alone is Ibn Mas'ud or another of that name, as the narrator before him knew.
    if name[:2] == ["عبد", "الله"] and re.search("عن عبد الله(?: قال| ان| رفعه|$)", " ".join(entry)):
        return "unsure"
    return "no"


def named(attribution):
    """The collections the source says the hadith is in."""
    text = plain(attribution)
    text = OTHER_BOOKS.sub(" ", text[:note.start()] if (note := NOTE.search(text)) else text)
    return [book for book in BOOKS if re.search(NAMED[book], text)]


def cited(reference):
    """The numbers the source gives, by collection."""
    found = collections.defaultdict(set)
    for line in re.split(r"[\r\n]+", reference or ""):
        for book, begins in CITED.items():
            if re.match(begins, plain(line)):
                found[book] |= {int(a or b) for a, b in NUMBER.findall(line)}
    return found


class Copies:
    """The numbered copies of the collections, and how rare each word is in them."""

    def __init__(self, entries):
        self.entries = entries  # (book, copy) to [(number, words)]
        self.pairs = {}
        rarity, total = collections.Counter(), 0
        for key, rows in entries.items():
            at = self.pairs[key] = collections.defaultdict(set)
            for place, (_, entry) in enumerate(rows):
                for pair in zip(entry, entry[1:]):
                    at[pair].add(place)
                rarity.update(set(entry))
                total += 1
        self.weight = {word: math.log(total / count) + 0.2 for word, count in rarity.items()}

    def weigh(self, some):
        return sum(self.weight.get(word, 9.0) for word in some)

    def coverage(self, wording, entry):
        """How much of [wording] stands in [entry] in the same order."""
        blocks = SequenceMatcher(None, wording, entry, autojunk=False).get_matching_blocks()
        return sum(self.weigh(wording[b.a:b.a + b.size]) for b in blocks) / (self.weigh(wording) or 1)

    def compare(self, text, number, entry):
        score = 0.6 * self.coverage(spoken(text), entry) + 0.4 * self.coverage(words(text), entry)
        return Found(round(score, 3), number, told_by(companion(text), entry))

    def find(self, text, book, copy):
        """The numbers where [text] is told by its companion, the likest first; None without such a copy."""
        if (book, copy) not in self.entries:
            return None
        rows, at = self.entries[book, copy], self.pairs[book, copy]
        shared = collections.Counter()
        for wording in (spoken(text), words(text)):
            for pair in set(zip(wording, wording[1:])):
                places = at.get(pair, ())
                if len(places) < 1500:
                    for place in places:
                        shared[place] += 1 + 3 / len(places)
        best = {}
        for place, _ in shared.most_common(40):
            found = self.compare(text, *rows[place])
            if found.told != "no" and found.score > best.get(found.number, (0,))[0]:
                best[found.number] = found
        return sorted(best.values(), key=lambda found: (-found.score, found.number))[:6]

    def at(self, text, book, number):
        """What stands at the source's own number."""
        there = [self.compare(text, number, entry) for n, entry in self.entries[book, 2] if n == number]
        return max(there, default=Found(0, number, "no"))


def same_in_first(book, number, first):
    """Whether the first copy has the wording at the same number. Its Muslim is one too low in places."""
    return first is None or any(
        abs(found.number - number) <= (book == "muslim") and found.score >= first[0].score - 0.1 for found in first)


def decide(book, first, second, given):
    """(number, how it is known): "source", "found", "corrected", or for a person to look at, "likely" or "doubtful"."""
    top = second[0] if second else None
    enough = NEARLY_THE_SAME if first is not None else NEARLY_THE_SAME_ALONE
    sure = top and top.told == "yes" and top.score >= enough and same_in_first(book, top.number, first)
    if given:
        own = max(given)
        if own.score >= THE_SAME_HADITH or own.score >= PERHAPS and own.told == "yes" and not sure:
            return own.number, "source"
        if sure and top.score >= own.score + 0.3:
            return top.number, "corrected"
        return own.number, "doubtful"
    if sure:
        return top.number, "found"
    if top and top.score >= THE_SAME_HADITH and first and same_in_first(book, top.number, first):
        next_best = second[1].score if len(second) > 1 else 0
        if top.score - next_best >= 0.1:
            return top.number, "likely"
    return None


def answered(decision, answer):
    """[decision] after a person's [answer] to a number. A "no" is about that number only: another may be found."""
    if answer is None:
        return decision
    assert answer["answer"] in ("yes", "no", "unsure"), answer
    if answer["answer"] == "yes":
        return answer["number"], "confirmed"
    if decision and decision[0] == answer["number"]:
        return decision[0], "refused" if answer["answer"] == "no" else "unsure"
    return decision


SURE = ("source", "found", "corrected", "confirmed")
TO_REVIEW = ("corrected", "likely", "doubtful", "unsure")


def read_copies(directory):
    entries = {}
    for book in FIRST_COPY:
        with open(os.path.join(directory, "first", f"{book}.json"), encoding="utf-8") as f:
            number = "arabicnumber" if book == "muslim" else "hadithnumber"
            entries[book, 1] = [
                (int(float(h[number])), words(h["text"])) for h in json.load(f)["hadiths"] if h.get(number) is not None]
    for book in BOOKS:
        rows = entries[book, 2] = []
        with gzip.open(os.path.join(directory, "second", f"{book}.jsonl.gz"), "rt", encoding="utf-8") as f:
            for h in map(json.loads, f):
                number = h["numbers"].get("abd_al_baqi") if book == "muslim" else h["number"]
                digits = re.match(r"\d+", str(number))
                if digits and not h["id"].startswith("ahmad:m"):  # An appendix with a count of its own.
                    rows.append((int(digits.group()), words(h.get("text_plain") or h["text"])))
    return Copies({key: [row for row in rows if row[1]] for key, rows in entries.items()})


def numbers_of(hadith, copies):
    """Every collection of [hadith] with its decision, or None where there is nothing to go by; and the same as if
    the source gave no numbers."""
    text, given = hadith["hadeeth"], cited(hadith["reference"])
    decisions, hidden = {}, {}
    for book in named(hadith["attribution"]):
        found = copies.find(text, book, 1), copies.find(text, book, 2)
        decisions[book] = decide(book, *found, [copies.at(text, book, number) for number in sorted(given[book])])
        hidden[book] = decide(book, *found, [])
    return decisions, hidden


def with_answers(sahih, answers):
    """[sahih], as (hadith, decisions, hidden), with every one of [answers] taken in; one to no question is a slip."""
    left = set(answers)
    out = []
    for hadith, decisions, hidden in sahih:
        keys = {book: f"{hadith['id']}-{book}" for book in decisions}
        left -= set(keys.values())
        out.append((hadith, {b: answered(d, answers.get(keys[b])) for b, d in decisions.items()}, hidden))
    assert not left, f"answers to no question: {sorted(left)}"
    return out


def topic_counts(hadith, topics, listed):
    """How many of [hadith] each topic holds in each language, those of its narrower topics among them."""
    counts = {}
    for place, language in enumerate(LANGUAGES):
        parents = {int(t["id"]): int(t["parent_id"] or 0) for t in topics[language]}
        for one in hadith:
            if int(one["id"]) in listed[language]:
                within = set()
                for topic in map(int, one["categories"]):
                    while topic:
                        within.add(topic)
                        topic = parents.get(topic, 0)
                for topic in within:
                    counts.setdefault(topic, [0] * len(LANGUAGES))[place] += 1
    return counts


def line(number, decisions):
    return " ".join([str(number)] + [
        BOOKS[book] + (str(decision[0]) if decision and decision[1] in SURE else "")
        for book, decision in decisions.items()])


def kotlin(lines, counts):
    def text(rows):
        rows = "\n".join(rows)
        assert len(rows.encode()) < 65_000, "more than one Kotlin string holds"
        return f'"""\n{rows}\n"""'

    return f"""// Generated by scripts/build_hadith_numbers.py: do not edit.
package dev.sadakat.qiraat.core.domain.hadith

/** A line for every hadith the source grades sahih: its id, and its collections with its numbers. */
internal const val HADITH_NUMBERS = {text(lines)}

/** A line for every topic: its id, and how many of these hadith it holds in English and in Bangla. */
internal const val HADITH_TOPIC_COUNTS = {text(f"{t} {' '.join(map(str, c))}" for t, c in sorted(counts.items()))}
"""


_copies = None


def _start(directory):
    global _copies
    _copies = read_copies(directory)


def _one(path):
    with open(path, encoding="utf-8") as f:
        hadith = json.load(f)
    return hadith, *numbers_of(hadith, _copies)


def main():
    directory = sys.argv[1]

    def read(*path):
        with open(os.path.join(directory, *path), encoding="utf-8") as f:
            return json.load(f)

    topics = {language: read("topics", f"{language}.json") for language in LANGUAGES}
    listed = {language: set(map(int, read("lists", f"{language}.json"))) for language in LANGUAGES}
    with ProcessPoolExecutor(4, initializer=_start, initargs=(directory,)) as pool:
        every = list(pool.map(_one, glob.glob(os.path.join(directory, "hadith", "*.json")), chunksize=20))
    every.sort(key=lambda one: int(one[0]["id"]))
    # The way of counting, checked on the counts the source gives for all its hadith.
    counts = topic_counts([hadith for hadith, _, _ in every], topics, listed)
    for place, language in enumerate(LANGUAGES):
        for topic in topics[language]:
            assert counts[int(topic["id"])][place] == int(topic["hadeeths_count"]), (language, topic)

    with open(ANSWERS, encoding="utf-8") as f:
        answers = json.load(f)
    sahih = with_answers([one for one in every if one[0]["grade"].strip() == SAHIH], answers)
    counts = topic_counts([hadith for hadith, _, _ in sahih], topics, listed)
    with open(OUT, "w", encoding="utf-8") as f:
        f.write(kotlin([line(hadith["id"], decisions) for hadith, decisions, _ in sahih], counts))
    review = [{"id": int(hadith["id"]), "book": book, "number": decision[0], "why": decision[1]}
              for hadith, decisions, _ in sahih for book, decision in decisions.items()
              if decision and decision[1] in TO_REVIEW]
    with open(os.path.join(directory, "review.json"), "w", encoding="utf-8") as f:
        json.dump(review, f, indent=1)

    how = collections.Counter(d[1] if d else "nothing" for _, decisions, _ in sahih for d in decisions.values())
    sure = [sum(bool(d and d[1] in SURE) for d in decisions.values()) for _, decisions, _ in sahih]
    print(f"{len(sahih)} sahih hadith of {len(every)}; {sum(map(bool, sure))} have a number, "
          f"{sum(n == len(d) > 0 for n, (_, d, _) in zip(sure, sahih))} one in every collection named; {dict(how)}")
    known = collections.Counter()
    for hadith, _, hidden in every:
        for book, numbers in cited(hadith["reference"]).items():
            decision = hidden.get(book)
            if numbers and decision:
                known[decision[1], "same" if decision[0] in numbers else "another"] += 1
    print(f"with the source's own numbers hidden: {dict(known)}")


if __name__ == "__main__":
    main()
