#!/usr/bin/env python3
"""Builds the word root assets for :core:data, from the Tafsir Center's word-by-word analysis.

Writes (compact UTF-8 JSON) to core/data/src/androidMain/assets/quran/roots/:
  001..114.json  per surah: {"forms": [[kind, detail, root, base, pattern], ...], "ayahs": [[form index per
                 display word], ...]}
      kind     noun, verb, particle, fixed (a word that never changes its ending: pronouns, "who", "this"),
               or a kind of noun: see NOUN_KINDS
      allah    the name of Allah
      detail   a verb's tense, person and voice ("past 3ms", "present 2mp passive"), a noun's gender and
               number ("m s", "f p"), or ""
      root     its letters, or "" (particles and fixed words have none)
      base     the word to look it up by: the verb's past and present for him, the noun's singular; or ""
      pattern  the form it is made on, or "": then the word isn't derived (names, "with"), and its root is only
               its own letters, for finding it elsewhere
  index.json     {root: [place, ...]}, a place being global ayah * 200 + the display word's index from 0

The source is quran.db of the Tafsir Center for Quranic Studies (https://tafsir.net), released under CC BY 4.0
at https://huggingface.co/datasets/tafsircenter/tafsir-mcp-data (revision dbbfa77518a7). Its tables
word_content_sarf (each word's analysis, a sentence of fixed terms) and word_statistics (the words) are used.
A term this script doesn't know stops it: nothing is guessed.

The words are the app's display words (ArabicWords), except in four ayahs, where one side writes two words
together ("بعد ما", "لوما"): there a word takes the analysis of the part that has a root.

Usage (from the repo root): python3 -I scripts/build_word_roots.py path/to/quran.db
Tests: python3 scripts/test_build_word_roots.py
"""
import collections
import json
import os
import re
import sqlite3
import sys
import unicodedata

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(REPO, "core", "data", "src", "androidMain", "assets", "quran")
ALLAH = "ٱللَّه"
WORDS_PER_AYAH = 200  # more than the longest ayah has

PAUSE_MARKS = {chr(c) for c in range(0x06D6, 0x06DD)} | {"۞", "۩"}

NOUN_KINDS = {
    "اسم فاعل": "doer", "اسم مفعول": "done-to", "صفة مشبهة": "quality", "أفعل التفضيل": "more-most",
    "صيغة مبالغة قياسية": "intensive", "صيغة مبالغة سماعية": "intensive",
    "مصدر سماعي": "action", "مصدر قياسي": "action", "مصدر ميمي": "action", "اسم مصدر": "action",
    "اسم مرة": "action", "اسم هيئة": "action",
    "اسم مكان": "place", "اسم زمان": "time",
}
GENDERS = {"مذكر": "m", "مؤنث": "f"}
NUMBERS = {"مفرد": "s", "مثنى": "d", "جمع مذكر سالم": "p", "جمع مؤنث سالم": "p", "جمع تكسير للكثرة": "p",
           "جمع تكسير للقلة": "p", "جمع تكسير": "p", "صيغة منتهى الجموع": "p"}
TENSES = {"ماض": "past", "مضارع": "present", "أمر": "command"}
PERSONS = {
    "للغائب": "3ms", "للغائبين": "3mp", "للغائبة": "3fs", "للغائبات": "3fp", "للغائبتين": "3fd",
    "للمخاطب": "2ms", "للمخاطبين": "2mp", "للمخاطبة": "2fs", "للمخاطبات": "2fp",
    "للمخاطبتين": "2fd",
    "للمتكلم": "1s", "للمتكلمة": "1s", "للمتكلمين": "1p", "للمتكلمات": "1p", "للمتكلمتين": "1p",
}
# Who "two" are: written like the plural but for its vowels, or, a slip of the source's, with the ending cut off.
DUALS = {"3ms": "3md", "3mp": "3md", "2ms": "2md", "2mp": "2md", "1s": "1p", "1p": "1p"}
PASSIVE = "مبني لما لم يسم فاعله"
# "He sees" loses its hamza; the source writes it as if it didn't.
CORRECTED_VERBS = {"رَأَى يَرْأَى": "رَأَى يَرَى"}
# What else the sentences say, about spelling and weight; not shown.
IGNORED = re.compile(
    "جامد|مشتق|متصرف|لا فعل له|مبني للمعلوم|مقصور|ممدود|منقوص|(معتل|صحيح|ناقص|أجوف|مثال|لفيف).*"
    "|مضعف|(ثلاثي|رباعي|خماسي|سداسي)( مجرد| مزيد .*)?|و?فيه .*|وال.*|أصله|على وزن|من باب|من مادة|مفرده|من الفعل .*")


def bare(text):
    """[text] without vowel marks."""
    return "".join(ch for ch in text if unicodedata.category(ch) != "Mn")


def is_pause(token):
    return all(ch in PAUSE_MARKS for ch in token)


def display_words(text):
    return [w for w in text.split() if not is_pause(w)]


def split_parts(sentence):
    """A sentence covers each part of its word: "{يَا}: ..., {أَيُّ}: ..." -> [(part, analysis), ...]."""
    found = re.split(r"(?:^|، |\. ?|؛ ?)[{(]([^{}()]*)[})]: ", sentence.strip())
    if found[0].strip():
        raise ValueError(f"No word opens the analysis: {sentence}")
    return [(found[i], found[i + 1].rstrip(" .،")) for i in range(1, len(found), 2)]


def bracketed(analysis, label):
    """What follows [label] in brackets, with its vowels: "عَلَى وَزْنِ: (فَعْلَانُ)"."""
    for term in re.split("، |(?<=\\)) (?=عَلَى وَزْنِ)|(?=مُفْرَدُهُ)", analysis):
        if bare(term).startswith(label) and "(" in term:
            return term[term.index("(") + 1:term.index(")")]
    return ""


def terms(analysis):
    """The fixed terms of an analysis, without vowels or what stands in brackets."""
    # The source's own slips: a doubled letter, and commas left out.
    said = bare(analysis).replace("مبنيي", "مبني")
    said = re.sub(r"(جمع تكسير) (مشتق|مفرده)", r"\1، \2", said.replace(") على وزن", ")، على وزن"))
    return [re.sub(r":? ?\(.*?\)|: .*", "", term).split(".")[0].strip() for term in re.split("، ", said)]


def shown_pattern(pattern):
    """The pattern as it is read: the source writes the hamza of "أَفْعَلَ" where it is always dropped
    ("يُؤَفْعِلُ" for "يُفْعِلُ")."""
    return pattern.replace("ُؤَفْ", "ُفْ")


def person(analysis):
    """Who a verb's analysis says it is for: "لِلْغَائِبَيْنِ" is "3md", "لِلْغَائِبِينَ" is "3mp"."""
    word = re.split("، ", analysis)[0].split()[-1]
    who = PERSONS[bare(word)]
    cut_off = unicodedata.category(word[-1]) != "Mn"
    return DUALS[who] if who in DUALS and (cut_off or "\u064Eي" in word) else who


def analyse(part, analysis):
    """[kind, detail, root, own word, pattern, verb form, singular] of one part of a word."""
    said = terms(analysis)
    root = bracketed(analysis, "من مادة").replace(" ", "").split("/")[0]
    pattern, form = shown_pattern(bracketed(analysis, "على وزن")), bare(bracketed(analysis, "من باب"))
    head, rest = said[0], said[1:]
    verb = re.fullmatch(r"فعل (\S+) (\S+)", head)
    if head == "حرف مبني":
        kind, detail = "particle", ""
    elif head == "اسم مبني":
        kind, detail = "fixed", ""
    elif verb:
        voice = " passive" if PASSIVE in rest else ""
        kind, detail = "verb", f"{TENSES[verb.group(1)]} {person(analysis)}{voice}"
        rest = [term for term in rest if term != PASSIVE]
    elif head == "اسم":
        kind = next((NOUN_KINDS[term] for term in rest if term in NOUN_KINDS), "noun")
        gender = next((GENDERS[term] for term in rest if term in GENDERS), "")
        number = next((NUMBERS[term] for term in rest if term in NUMBERS), "")
        detail = f"{gender} {number}".strip()
        rest = [term for term in rest if term not in NOUN_KINDS and term not in GENDERS and term not in NUMBERS]
    else:
        raise ValueError(f"Unknown kind of word: {head}")
    if is_allah(part):
        # Whether, and from what, the Name derives is for scholars: it is given no root here.
        kind, detail, root, pattern = "allah", "", "", ""
    unknown = [term for term in rest if term and not IGNORED.fullmatch(term)]
    if unknown:
        raise ValueError(f"Unknown terms {unknown} in: {analysis}")
    return {"kind": kind, "detail": detail, "root": root, "word": part, "pattern": pattern, "form": form, "cut": "منقوص" in said,
            "singular": bracketed(analysis, "مفرده"), "verb": bracketed(analysis, "من الفعل")}


def main_part(parts):
    """The part a word is looked up by: the one with a root, or the name of Allah, else its first."""
    return next((part for part in parts if part["root"] or part["kind"] == "allah"), parts[0])


def one_singular(said):
    """The singular the source gives. Of several ("أُسْطُورَةٌ وَإِسْطَارٌ") it is the first; its note that none
    was ever heard ("لَمْ يُسْمَعْ") gives none."""
    return "" if bare(said).startswith("لم ") else re.split(r"\s+(?=و)|\s+أَوْ?\s+", said)[0]


def own_ending(letters, root, pattern):
    """[letters], a noun without its ending's vowel, with its last letter as it is written when nothing follows."""
    # The hamza sits on a yaa only for the ending that is gone: "شَيْئًا" is "شَيْء", but "سَيِّئ" keeps it.
    letters = re.sub("(?<=[\u0652ي])ئ$", "ء", letters)
    # The taa was opened for what was joined to it: "صَلَاتِي" is of "صَلَاة", from a root that ends weakly;
    # the taa of "نَبَات" is its root's, and "طَاغُوت" and "ذَات" are written with one.
    # A second taa after a root's own is the ending whatever the pattern says: 44:35's "مَوْتَتُ", given as "فَعْلٌ".
    made_on = bare(pattern)
    weak = made_on.endswith("ل") and root[-1] in "وي" and letters.endswith("\u064Eات")
    if made_on.endswith("ة") or weak or (root[-1:] == "ت" and bare(letters).endswith("تت")):
        letters = re.sub("ت$", "ة", letters)
    return letters


def noun_base(word, root, keeps_kasra=False, is_singular=False):
    """A noun as a dictionary lists it: without the article and without its ending's vowel. A noun
    that lost its last yaa keeps the doubled kasra that stands for it ([keeps_kasra]: "آتٍ")."""
    letters = unicodedata.normalize("NFC", word)
    # "ٱلْتِفَات": there the lam is the root's own, and the taa after it isn't doubled.
    taa = re.match("ال\u0652?ت([\u064B-\u0652]*)", letters)
    own_lam = root.startswith("ل") and taa and "\u0651" not in taa.group(1)
    if bare(letters).startswith("ال") and not own_lam:
        rest = letters[2:].lstrip("\u0652")
        # After the article a sun letter is doubled: "الشَّمْس" is looked up as "شَمْس".
        marks = re.match(r"\S[\u064B-\u0652]*", rest).group()
        letters = marks.replace("\u0651", "") + rest[len(marks):]
    # The alef of "حُكْمًا" is its ending; the yaa of "هُدًى" is its own.
    letters = re.sub("\u064B(\u0651?)ى$|\u064E?(\u0651?)ى\u064B$", lambda m: "\u064E" + (m[1] or m[2] or "") + "ى", letters)
    # A singular isn't in the case that adds an alef: that of "عَصًا" is its own.
    letters = re.sub("\u064Bا$", "\u064Eا", letters) if is_singular else letters
    letters = re.sub("\u064Bة", "\u064Eة", letters)  # a slip of the source's, in "امْرَأًةٌ"
    letters = re.sub("ا\u064B$", "", re.sub("\u064B(\u0651?)ا$", r"\1", letters))
    if keeps_kasra and letters.endswith("\u064D") and not letters.endswith("ة\u064D"):
        return letters
    # The ending's vowel goes; a doubled last letter stays doubled.
    return re.sub("[\u064B-\u0650\u0652]+(\u0651?)$", r"\1", letters)


def verb_bases(analyses):
    """{(root, verb form): "past present"}: the verb's own forms, as the source gives them for nouns made
    from it, or else its past for him where the Quran has it."""
    found = collections.defaultdict(collections.Counter)
    pasts = collections.defaultdict(collections.Counter)
    for a in analyses:
        key = (a["root"], a["form"])
        if a["verb"]:
            found[key][a["verb"]] += 1
        elif a["kind"] == "verb" and a["detail"] == "past 3ms":
            pasts[key][a["word"]] += 1
    return {key: (found.get(key) or pasts[key]).most_common(1)[0][0] for key in found.keys() | pasts.keys()}


def is_allah(word):
    """The name of Allah, also as called upon ("Allahumma"). It is never taken apart."""
    return bare(unicodedata.normalize("NFC", word)) in ("الله", "اللهم")


def base_of(a, verbs):
    if a["kind"] == "allah":
        return ALLAH
    if not a["root"]:
        return ""
    if a["kind"] == "verb":
        base = verbs.get((a["root"], a["form"]), "")
        return CORRECTED_VERBS.get(base, base)
    singular = one_singular(a["singular"])
    if a["singular"] and not singular:
        return ""
    base = noun_base(singular or a["word"], a["root"], keeps_kasra=a["cut"], is_singular=bool(singular))
    # The pattern is the word's own, so it says nothing of the singular of a plural.
    return own_ending(base, a["root"], "" if singular else a["pattern"])


def lined_up(ours, theirs):
    """For each of our words, the indexes of their words it stands for."""
    if len(ours) == len(theirs):
        return [[i] for i in range(len(ours))]
    result, at = [], 0
    for i, word in enumerate(ours):
        letters = skeleton(word)
        if skeleton(theirs[at]) == letters:
            result.append([at])
            at += 1
        elif at + 1 < len(theirs) and skeleton(theirs[at] + theirs[at + 1]) == letters:
            result.append([at, at + 1])
            at += 2
        elif i + 1 < len(ours) and skeleton(word + ours[i + 1]) == skeleton(theirs[at]):
            result.append([at])
        elif i and skeleton(ours[i - 1] + word) == skeleton(theirs[at]):
            result.append([at])
            at += 1
        else:
            raise ValueError(f"Can't line up {ours} with {theirs}")
    if at != len(theirs):
        raise ValueError(f"Can't line up {ours} with {theirs}")
    return result


def skeleton(word):
    """The letters both spellings share: without marks, small letters, hamzas and the kinds of alef and yaa."""
    letters = "".join(ch for ch in bare(unicodedata.normalize("NFD", word)) if ch.isalpha() and ch not in "ۥۦـءٔ")
    return re.sub("[اٱ]", "", letters.replace("ى", "ي").replace("ؤ", "و").replace("ئ", "ي"))


def build(texts, sentences, words):
    """texts: {(surah, ayah): arabic}; sentences and words: {(surah, ayah): [per word]}.
    Returns ({surah: {"forms", "ayahs"}}, {root: [places]})."""
    parsed = {key: [main_part([analyse(*part) for part in split_parts(s)]) for s in row]
              for key, row in sentences.items()}
    verbs = verb_bases(a for row in parsed.values() for a in row)
    surahs, index = {}, collections.defaultdict(list)
    for global_ayah, (surah, ayah) in enumerate(sorted(texts), 1):
        page = surahs.setdefault(surah, {"forms": [], "ayahs": [], "seen": {}})
        row, ours = [], display_words(texts[surah, ayah])
        if len(ours) >= WORDS_PER_AYAH:
            raise ValueError(f"{surah}:{ayah} has {len(ours)} words")
        for at, places in enumerate(lined_up(ours, words[surah, ayah])):
            a = main_part([parsed[surah, ayah][i] for i in places])
            form = (a["kind"], a["detail"], a["root"], base_of(a, verbs), a["pattern"])
            row.append(page["seen"].setdefault(form, len(page["seen"])))
            if a["root"]:
                index[a["root"]].append(global_ayah * WORDS_PER_AYAH + at)
        page["ayahs"].append(row)
    for page in surahs.values():
        page["forms"] = [list(form) for form in page.pop("seen")]
    return surahs, dict(sorted(index.items()))


def read_texts():
    texts = {}
    for surah in range(1, 115):
        with open(os.path.join(ASSETS, "text", f"{surah:03d}.json"), encoding="utf-8") as f:
            texts.update({(surah, row["n"]): row["ar"] for row in json.load(f)})
    return texts


def read_source(path):
    db = sqlite3.connect(f"file:{path}?mode=ro&immutable=1", uri=True)
    sentences, words = collections.defaultdict(list), collections.defaultdict(list)
    order = "order by surahNo, ayahNo, wordNo"
    for surah, ayah, sentence in db.execute(f"select surahNo, ayahNo, sarf from word_content_sarf {order}"):
        sentences[surah, ayah].append(sentence)
    for surah, ayah, word in db.execute(f"select surahNo, ayahNo, wordText from word_statistics {order}"):
        words[surah, ayah].append(word)
    return sentences, words


def main():
    texts = read_texts()
    sentences, words = read_source(sys.argv[1])
    surahs, index = build(texts, sentences, words)
    out = os.path.join(ASSETS, "roots")
    os.makedirs(out, exist_ok=True)
    pages = {f"{surah:03d}.json": page for surah, page in surahs.items()} | {"index.json": index}
    for name, page in pages.items():
        with open(os.path.join(out, name), "w", encoding="utf-8") as f:
            f.write(json.dumps(page, ensure_ascii=False, separators=(",", ":")))
    forms = [page["forms"][i] for page in surahs.values() for row in page["ayahs"] for i in row]
    print(f"{len(forms)} words, {len(index)} roots, {sum(map(len, index.values()))} words with a root")
    print(f"{sum(1 for f in forms if f[2] and not f[3])} of them without a base form")


if __name__ == "__main__":
    main()
