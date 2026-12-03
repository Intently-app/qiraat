#!/usr/bin/env python3
"""Generates the Play Store screenshots in docs/store/ from the Roborazzi screenshots.

  docs/store/phone/NN_<screen>.png  1080x1920 (9:16): the night sky, a headline in Fraunces, and the
                                    screen below it with rounded corners and a soft gold glow. The
                                    Roborazzi phone screens are 824x1784, taller than Play's 2:1
                                    limit, so they cannot be uploaded as they are.
  docs/store/wear/NN_<screen>.png   the 454x454 watch screens, flattened to RGB (Play rejects Wear
                                    screenshots with transparency).

Record the Roborazzi screenshots first (./gradlew recordRoborazziDebug), then:
  python3 scripts/build_store_screenshots.py
Needs Pillow.
"""

import pathlib

from PIL import Image, ImageDraw, ImageFilter, ImageFont

REPO = pathlib.Path(__file__).resolve().parent.parent
PHONE_SRC = REPO / "shared/src/jvmTest/screenshots"
WEAR_SRC = REPO / "wear/src/test/screenshots"
FONT = REPO / "shared/src/commonMain/composeResources/font/fraunces_medium.ttf"
OUT = REPO / "docs/store"

W, H = 1080, 1920
SKY_TOP, SKY_BOTTOM = (17, 20, 52), (10, 40, 36)
INK = (244, 232, 200)
GLOW = (232, 196, 110)

PHONE = [
    ("tabs_home_night", "Listen to the Quran,\nayah by ayah"),
    ("progress_night", "See how much of the\nQuran you have heard"),
    ("reader_lyrics_night", "Follow every word\nas it is recited"),
    ("reader_word_by_word_night", "Word-by-word meanings\nin English & Bangla"),
    ("tabs_quran_night", "Find any surah or ayah,\ntype 2:255"),
    ("player_night", "Repeat, speed & sleep timer\nfor memorizing"),
]
WEAR = ["wear_nowplaying_controls_large", "wear_nowplaying_text_large", "wear_mode_large",
        "wear_surah_large", "wear_surahs_large"]


def sky():
    im = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(im)
    for y in range(H):
        t = y / H
        d.line([(0, y), (W, y)], fill=tuple(round(a + (b - a) * t) for a, b in zip(SKY_TOP, SKY_BOTTOM)))
    return im


def phone_shot(screen, headline, font):
    im = sky()
    ImageDraw.Draw(im).multiline_text((W / 2, 150), headline, font=font, fill=INK, anchor="ma",
                                      align="center", spacing=18)
    shot = Image.open(PHONE_SRC / f"{screen}.png").convert("RGB")
    h = 1500
    w = round(shot.width * h / shot.height)
    shot = shot.resize((w, h), Image.LANCZOS)
    x, y = (W - w) // 2, H - h - 60
    glow = Image.new("L", (W, H), 0)
    ImageDraw.Draw(glow).rounded_rectangle([x - 6, y - 6, x + w + 6, y + h + 6], radius=50, fill=120)
    im.paste(Image.new("RGB", (W, H), GLOW), (0, 0), glow.filter(ImageFilter.GaussianBlur(24)))
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, w - 1, h - 1], radius=44, fill=255)
    im.paste(shot, (x, y), mask)
    return im


def main():
    font = ImageFont.truetype(str(FONT), 64)
    for folder in ("phone", "wear"):
        (OUT / folder).mkdir(parents=True, exist_ok=True)
    for i, (screen, headline) in enumerate(PHONE, 1):
        out = OUT / "phone" / f"{i:02d}_{screen}.png"
        phone_shot(screen, headline, font).save(out)
        print("wrote", out.relative_to(REPO))
    for i, screen in enumerate(WEAR, 1):
        out = OUT / "wear" / f"{i:02d}_{screen}.png"
        Image.open(WEAR_SRC / f"{screen}.png").convert("RGB").save(out)
        print("wrote", out.relative_to(REPO))


if __name__ == "__main__":
    main()
