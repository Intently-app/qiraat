#!/usr/bin/env python3
"""Builds the recitation timing assets for :core:data.

Writes (compact UTF-8 JSON):
  core/data/src/androidMain/assets/quran/timing/<reciter>/001..114.json
      per surah: [[ayah, [start0, end0, start1, end1, ...]], ...] - where each display word of the
      ayah's Arabic text is recited (ms) in the reciter's verse-by-verse file (see RECITERS).
  core/data/src/androidMain/assets/quran/audio/durations.json
      {"verses": {"ar": [6236], "en": [6236], "bn": [6236], ...}, "intros": {"bn": [114]}} - the length
      (ms) of every audio file the app plays, by track code: verses by global ayah, a track's own
      basmala files by surah (0 for surahs 1 and 9, which have none).

Word timings come from quran-align by Collin Fair (https://github.com/cpfair/quran-align), release
2016-11-24, licensed CC BY 4.0. The islamic.network files the app plays are byte-identical to the
everyayah.com files it was aligned against, so the timings apply as-is; Al-Husary's were aligned on
his 64 kbps files, and are moved by the 26 ms that the 128 kbps ones start later.

Display words are the Arabic text split on whitespace, with a token made only of pause marks
(U+06D6-U+06DC, U+06DE, U+06E9) attached to the word before it - the app's ArabicWords splits the
same way. quran-align splits Tanzil's Uthmani text alike, except that it counts the pause mark after
the muqatta'at of 10:1 and 13:1 as a word. The aligner leaves a few words unplaced, squeezes ten to
nothing and joins a few into one segment: joined words share their segment in proportion to their
letters, and unplaced words get a share of the gap they fall in (or of the previous word, when there
is no gap).

Durations are measured with ffprobe over the local quran_audio/ folder (see quran_audio/README.md),
which mirrors the CDN and Hugging Face files byte for byte. The learner reciters (REMOTE_TRACKS) aren't
in that folder: each of their files has a constant bitrate, so its length follows from its size and its
first bytes (its ID3 tag's size, and the bitrate: a file or two aren't their folder's).

Words end with their file: the aligner's last word may run an encoder frame or two past it, and is cut
there. One that runs on further is aligned to another recording, and stops the build.

Usage (from the repo root; needs ffprobe):
  python3 scripts/build_audio_timing.py [--align-zip quran-align-data-2016-11-24.zip] [--audio quran_audio]
  python3 scripts/build_audio_timing.py --only ar.husary ar.minshawi   # just these tracks; the rest is kept
Tests: python3 -m unittest scripts/test_build_audio_timing.py -v
"""
import argparse
import hashlib
import http.client
import json
import os
import ssl
import subprocess
import sys
import tempfile
import time
import unicodedata
import urllib.request
import zipfile
from concurrent.futures import ThreadPoolExecutor

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS_DIR = os.path.join(REPO, "core", "data", "src", "androidMain", "assets", "quran")

ALIGN_URL = ("https://github.com/cpfair/quran-align/releases/download/"
             "release-2016-11-24/quran-align-data-2016-11-24.zip")
# Each reciter with word timings: its timing asset folder, then its track, its quran-align file, that file's
# sha1 (from the release's README) and how many ms later the words are in the file the app plays.
RECITERS = {
    "ar.alafasy": ("ar", "Alafasy_128kbps.json", "167bfc53255152aaf8c9a2e5e79c1160134c77a4", 0),
    "ar.basit-mujawwad": (
        "ar.basit", "Abdul_Basit_Mujawwad_128kbps.json", "d0c5d63917c0a2d59f0d86ce27936251b6d76f90", 0),
    "ar.sudais": ("ar.sudais", "Abdurrahmaan_As-Sudais_192kbps.json", "4315194bc88db14192201426fb4f6617bffac4ac", 0),
    "ar.husary": ("ar.husary", "Husary_64kbps.json", "8e7a24f66f98f176dfddf65b434643a6655c694d", 26),
    "ar.husary-muallim": (
        "ar.husary-muallim", "Husary_Muallim_128kbps.json", "b03e6c9188934504b6921d22b1f2e2b72ee773eb", 0),
    "ar.minshawi": ("ar.minshawi", "Minshawy_Murattal_128kbps.json", "2a24d42e7f3a018c56600fc4ddd580f214b20a39", 0),
}

VERSES = [7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135,
          112, 78, 118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85, 54, 53,
          89, 59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13, 14, 11, 11, 18, 12,
          12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42, 29, 19, 36, 25, 22, 17, 19, 26,
          30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11, 11, 8, 3, 9, 5, 4, 7, 3, 6, 3, 5, 4, 5, 6]
assert len(VERSES) == 114 and sum(VERSES) == 6236
FIRST_AYAH = [1 + sum(VERSES[:i]) for i in range(114)]  # global number of each surah's verse 1

PAUSE_MARKS = {chr(c) for c in range(0x06D6, 0x06DD)} | {"۞", "۩"}

# Ayahs where quran-align counts the pause mark after the first word (the muqatta'at) as a word.
MARK_COUNTED_AFTER_FIRST_WORD = {(10, 1), (13, 1)}

# Words shorter than this share of a gap are stretched by borrowing from the previous word.
MIN_WORD_MS = 120

# How far past its file's end a last word may run: two frames of an mp3 at 44.1 kHz.
MAX_OVERRUN_MS = 53

AUDIO_TRACKS = {
    "ar": os.path.join("arabic", "alafasy-128k"),
    "en": os.path.join("english", "saheeh-intl-walk-192k"),
    "bn": os.path.join("bangla", "bangla-translation-verses"),
    "ar.basit": os.path.join("arabic", "abdul-basit-mujawwad-128k"),
    "bn.toha": os.path.join("bangla", "toha-verses"),
    "ar.sudais": os.path.join("arabic", "sudais-192k"),
    "bn.baezeed": os.path.join("bangla", "baezeed-verses"),
}
# Tracks measured on everyayah.com: their folder there.
REMOTE_TRACKS = {
    "ar.husary": "Husary_128kbps",
    "ar.husary-muallim": "Husary_Muallim_128kbps",
    "ar.minshawi": "Minshawy_Murattal_128kbps",
}
# Files with more than their own verse in them: where it ends (ms), by track and global ayah. The app stops
# there too (`ENDS_MS` in QuranAudioUrls.kt). 2:145 of the teaching recitation goes on with all of 2:146.
AUDIO_ENDS = {"ar.husary-muallim": {152: 66800}}
REMOTE_HOST = "everyayah.com"
REMOTE_CONNECTIONS = 6
REMOTE_HEAD_BYTES = 8192  # enough for the ID3 tag and the first frame after it
# kbps of a layer III frame by its header's bitrate index: MPEG-1, and MPEG-2 and 2.5.
MPEG_1_KBPS = (0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320)
MPEG_2_KBPS = (0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160)
# Tracks whose basmala is a file of its own per surah (the others reuse 1:1).
INTRO_TRACKS = {
    "bn": os.path.join("bangla", "bangla-translation-verses", "intro"),
}


def is_pause_mark(token):
    """A token made only of pause marks (and the combining marks that may ride on them)."""
    return (any(ch in PAUSE_MARKS for ch in token)
            and all(ch in PAUSE_MARKS or unicodedata.category(ch).startswith("M") for ch in token))


def display_words(text):
    """The words of an ayah as the app highlights them: whitespace tokens that aren't pause marks."""
    return [token for token in text.split() if not is_pause_mark(token)]


def letters(word):
    """How many letters [word] has (combining marks don't count); at least 1."""
    return max(1, sum(1 for ch in word if not unicodedata.category(ch).startswith("M")))


def aligner_to_display(surah, ayah, text):
    """For each word index quran-align uses in this ayah, the display word it is (None for a pause
    mark it counts as a word)."""
    mapping, display = [], 0
    for i, token in enumerate(text.split()):
        if not is_pause_mark(token):
            mapping.append(display)
            display += 1
        elif i == 1 and (surah, ayah) in MARK_COUNTED_AFTER_FIRST_WORD:
            mapping.append(None)
    return mapping


def split_by_letters(start, end, words):
    """Splits [start, end) among [words] in proportion to their letters: [(start, end), ...]."""
    weights = [letters(w) for w in words]
    total = sum(weights)
    spans, cursor, acc = [], start, 0
    for weight in weights:
        acc += weight
        boundary = start + round((end - start) * acc / total)
        spans.append((cursor, boundary))
        cursor = boundary
    return spans


def word_spans(surah, ayah, text, segments, duration_ms):
    """[(start, end)] for every display word of the ayah, from quran-align's segments."""
    words = display_words(text)
    mapping = aligner_to_display(surah, ayah, text)
    spans = [None] * len(words)
    for first, last, start, end in segments:
        if end <= start:
            continue  # A word the aligner squeezed to nothing (10 in all): place it like an unplaced one.
        targets = [mapping[i] for i in range(first, last) if i < len(mapping) and mapping[i] is not None]
        for index, span in zip(targets, split_by_letters(start, end, [words[t] for t in targets])):
            spans[index] = span
    fill_gaps(spans, words, duration_ms)
    return spans


def fill_gaps(spans, words, duration_ms):
    """Gives every run of unplaced words the time between its neighbours (the file's start or end at
    the edges). A run with too little time borrows the tail of the word before it."""
    i = 0
    while i < len(spans):
        if spans[i] is not None:
            i += 1
            continue
        run_end = i
        while run_end < len(spans) and spans[run_end] is None:
            run_end += 1
        start = spans[i - 1][1] if i > 0 else 0
        end = spans[run_end][0] if run_end < len(spans) else max(duration_ms, start)
        run = words[i:run_end]
        if end - start < MIN_WORD_MS * len(run) and i > 0:
            # Share the previous word's time with the run.
            prev_start = spans[i - 1][0]
            shared = split_by_letters(prev_start, end, [words[i - 1]] + run)
            spans[i - 1] = shared[0]
            spans[i:run_end] = shared[1:]
        else:
            spans[i:run_end] = split_by_letters(start, end, run)
        i = run_end


def cut_lengths(track, lengths):
    """[lengths] of [track]'s verses, by global ayah, with those in AUDIO_ENDS as long as their verse."""
    ends = AUDIO_ENDS.get(track, {})
    return [min(length, ends.get(ayah, length)) for ayah, length in enumerate(lengths, start=1)]


def cut_at_end(key, spans, duration_ms):
    """[spans] with none ending after the file's [duration_ms]."""
    if spans[-1][1] > duration_ms + MAX_OVERRUN_MS:
        raise ValueError(f"{key}: words until {spans[-1][1]} ms of a file of {duration_ms} ms")
    return [(min(start, duration_ms), min(end, duration_ms)) for start, end in spans]


def validate_spans(key, spans, word_count):
    if len(spans) != word_count:
        raise ValueError(f"{key}: {len(spans)} timed words for {word_count} words")
    previous = 0
    for index, (start, end) in enumerate(spans):
        if start < previous or end < start:
            raise ValueError(f"{key}: word {index} runs {start}..{end} after {previous}")
        previous = start


def moved(segments, shift_ms):
    """quran-align's [segments] ([first word, last word, start, end]) with their times [shift_ms] later."""
    return [[first, last, start + shift_ms, end + shift_ms] for first, last, start, end in segments]


def build_timings(texts, alignments, durations_ar):
    """texts: {(surah, ayah): arabic}; alignments: {(surah, ayah): segments}; durations_ar by global
    ayah - 1. Returns per-surah rows [[ayah, [s0, e0, ...]], ...]."""
    per_surah = []
    for surah, count in enumerate(VERSES, 1):
        rows = []
        for ayah in range(1, count + 1):
            key = (surah, ayah)
            if key not in alignments:  # the aligner gave up on it: no word pointer there
                continue
            text = texts[key]
            length = durations_ar[FIRST_AYAH[surah - 1] + ayah - 2]
            spans = word_spans(surah, ayah, text, alignments[key], length)
            spans = cut_at_end(f"{surah}:{ayah}", spans, length)
            validate_spans(f"{surah}:{ayah}", spans, len(display_words(text)))
            rows.append([ayah, [ms for span in spans for ms in span]])
        per_surah.append(rows)
    return per_surah


def dump(obj):
    return json.dumps(obj, ensure_ascii=False, separators=(",", ":"))


def write_assets(out_root, timings, durations):
    """timings: {reciter folder: per-surah rows}."""
    audio_dir = os.path.join(out_root, "audio")
    os.makedirs(audio_dir, exist_ok=True)
    for folder, per_surah in timings.items():
        timing_dir = os.path.join(out_root, "timing", folder)
        os.makedirs(timing_dir, exist_ok=True)
        for surah, rows in enumerate(per_surah, 1):
            with open(os.path.join(timing_dir, f"{surah:03d}.json"), "w", encoding="utf-8") as f:
                f.write(dump(rows))
    with open(os.path.join(audio_dir, "durations.json"), "w", encoding="utf-8") as f:
        f.write(dump(durations))


def read_texts():
    texts = {}
    for surah in range(1, 115):
        with open(os.path.join(ASSETS_DIR, "text", f"{surah:03d}.json"), encoding="utf-8") as f:
            for row in json.load(f):
                texts[(surah, row["n"])] = row["ar"]
    return texts


def read_alignments(zip_path, name="Alafasy_128kbps.json", sha1="167bfc53255152aaf8c9a2e5e79c1160134c77a4", shift_ms=0):
    with zipfile.ZipFile(zip_path) as archive:
        raw = archive.read(name)
    digest = hashlib.sha1(raw).hexdigest()
    if digest != sha1:
        raise ValueError(f"{name}: sha1 {digest}, expected {sha1}")
    # The Sudais file opens with the log of an aligner crash (on 26:69) before its JSON.
    text = raw.decode("utf-8")
    rows = json.loads(text[text.index("\n[") + 1:] if not text.startswith("[") else text)
    return {(row["surah"], row["ayah"]): moved(row["segments"], shift_ms) for row in rows}


def probe_ms(path):
    """The file's length in ms; 0 for a file that doesn't exist (a verse that shares its translation's file)."""
    if not os.path.exists(path):
        return 0
    out = subprocess.run(
        ["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", path],
        check=True, capture_output=True, text=True,
    ).stdout
    return round(float(out.strip()) * 1000)


def frame_at(head, at):
    """(kbps, bytes) of the mp3 frame that opens at [at] in [head]; None if none does."""
    # It opens with eleven set bits; then the version, layer III, and in the next byte bitrate, rate and padding.
    if at + 2 >= len(head) or head[at] != 0xFF or head[at + 1] & 0xE6 != 0xE2:
        return None
    bitrate, rate, padding = head[at + 2] >> 4, head[at + 2] >> 2 & 3, head[at + 2] >> 1 & 1
    if not 0 < bitrate < 15 or rate == 3:
        return None
    first = head[at + 1] & 0x18 == 0x18  # MPEG-1; the rest are MPEG-2, of half the rate and half the frame
    kbps = (MPEG_1_KBPS if first else MPEG_2_KBPS)[bitrate]
    hertz = (44100, 48000, 32000)[rate] // (1 if first else 2)
    return kbps, (144000 if first else 72000) * kbps // hertz + padding


def cbr_ms(size, head):
    """The length of a constant-bitrate mp3 of [size] bytes that begins with [head], less its ID3 tag."""
    tag = 0
    if head[:3] == b"ID3":  # its size: four bytes of seven bits each
        tag = 10 + sum((byte & 0x7F) << shift for byte, shift in zip(head[6:10], (21, 14, 7, 0)))
    for at in range(tag, len(head)):
        frame = frame_at(head, at)
        # Stray bytes can look like a frame too; a real one is followed by another where it ends.
        if frame and frame_at(head, at + frame[1]):
            return round((size - tag) * 8 / frame[0])
    raise ValueError(f"No mp3 frame in the first {len(head)} bytes")


def measure_remote(folder):
    """[ms by global ayah - 1] of a verse-by-verse [folder] on everyayah.com."""
    keys = [f"{surah:03d}{ayah:03d}" for surah, count in enumerate(VERSES, 1) for ayah in range(1, count + 1)]

    wanted = {"Range": f"bytes=0-{REMOTE_HEAD_BYTES - 1}"}

    def part(offset):
        connection, lengths = http.client.HTTPSConnection(REMOTE_HOST, timeout=30, context=tls_context()), {}
        for key in keys[offset::REMOTE_CONNECTIONS]:
            for attempt in range(6):
                try:
                    connection.request("GET", f"/data/{folder}/{key}.mp3", headers=wanted)
                    response = connection.getresponse()
                    head = response.read()
                    if response.status != 206:
                        raise OSError(f"{folder}/{key}.mp3: HTTP {response.status}")
                    size = int(response.getheader("Content-Range").rsplit("/", 1)[1])
                    lengths[key] = cbr_ms(size, head)
                    break
                except (OSError, http.client.HTTPException):
                    connection.close()
                    if attempt == 5:
                        raise
                    time.sleep(1 + attempt)
        return lengths

    with ThreadPoolExecutor(max_workers=REMOTE_CONNECTIONS) as pool:
        lengths = {key: ms for found in pool.map(part, range(REMOTE_CONNECTIONS)) for key, ms in found.items()}
    return [lengths[key] for key in keys]


def tls_context():
    """The system's certificates where Python has none of its own (python.org's build on a Mac)."""
    context = ssl.create_default_context()
    if not context.cert_store_stats()["x509_ca"] and os.path.exists("/etc/ssl/cert.pem"):
        context.load_verify_locations("/etc/ssl/cert.pem")
    return context


def measure_durations(audio_root):
    """{"verses": {track code: [ms by global ayah - 1]}, "intros": {track code: [ms by surah - 1, 0 = none]}}."""
    jobs = {}
    for track, folder in AUDIO_TRACKS.items():
        for g in range(1, 6237):
            jobs[(track, g)] = os.path.join(audio_root, folder, f"{g:05d}.mp3")
    for track, folder in INTRO_TRACKS.items():
        for surah in range(1, 115):
            if surah not in (1, 9):
                jobs[(track + "/intro", surah)] = os.path.join(audio_root, folder, f"{surah:03d}.mp3")
    with ThreadPoolExecutor(max_workers=os.cpu_count() or 4) as pool:
        results = dict(zip(jobs, pool.map(probe_ms, jobs.values())))
    return {
        "verses": {track: [results[(track, g)] for g in range(1, 6237)] for track in AUDIO_TRACKS},
        "intros": {track: [results.get((track + "/intro", s), 0) for s in range(1, 115)] for track in INTRO_TRACKS},
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n", 1)[0])
    parser.add_argument("--align-zip", help="quran-align release zip (downloaded when omitted)")
    parser.add_argument("--audio", default=os.path.join(REPO, "quran_audio"), help="local quran_audio folder")
    parser.add_argument("--only", nargs="+", choices=sorted(REMOTE_TRACKS), help="build just these tracks")
    args = parser.parse_args()
    tracks = args.only or sorted(track for track, *_ in RECITERS.values())
    reciters = {folder: source for folder, source in RECITERS.items() if source[0] in tracks}

    with tempfile.TemporaryDirectory() as tmp:
        zip_path = args.align_zip
        if zip_path is None:
            zip_path = os.path.join(tmp, "quran-align.zip")
            print(f"Downloading {ALIGN_URL}…")
            urllib.request.urlretrieve(ALIGN_URL, zip_path)
        alignments = {folder: read_alignments(zip_path, *source) for folder, (_, *source) in reciters.items()}

    if args.only:
        with open(os.path.join(ASSETS_DIR, "audio", "durations.json"), encoding="utf-8") as f:
            durations = json.load(f)
    else:
        print(f"Measuring audio durations under {args.audio} (ffprobe)…")
        durations = measure_durations(args.audio)
    for track in sorted(REMOTE_TRACKS.keys() & set(tracks)):
        print(f"Measuring {REMOTE_TRACKS[track]} on {REMOTE_HOST}…", flush=True)
        durations["verses"][track] = cut_lengths(track, measure_remote(REMOTE_TRACKS[track]))
    texts = read_texts()
    timings = {folder: build_timings(texts, alignments[folder], durations["verses"][track])
               for folder, (track, *_) in reciters.items()}
    write_assets(ASSETS_DIR, timings, durations)
    words = sum(len(row[1]) // 2 for per_surah in timings.values() for rows in per_surah for row in rows)
    count = sum(len(v) for group in durations.values() for v in group.values())
    print(f"Wrote timings for {words} words and {count} durations to {ASSETS_DIR}")


if __name__ == "__main__":
    sys.exit(main())
