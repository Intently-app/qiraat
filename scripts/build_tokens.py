#!/usr/bin/env python3
"""Writes the phone's design tokens from design/tokens.json into the app.

design/tokens.json is the one source of the Celestial look (colours for Night and Dawn, type sizes,
spacing, corners). It has the format of the "Qira'at design system" artifact, so a change made there
comes back by copying that file here; design/README.md has the steps. This script turns it into:

  CelestialTokenValues.kt  - the whole file, read by CelestialColors, CelestialScale, CelestialType
      and QuranType, which stay hand-written (what each value means, and how it is used)
  values/colors.xml and values-night/colors.xml of :app - only qiraat_window_background, which must
      be the sky's top colour so the app opens without a flash

Every token the app needs must be there with a value it can use, and every token in the families it
reads must be one the app knows: a renamed, missing or misspelt token stops the script. A new token
is added here and in the Kotlin class that carries it.

Usage (from the repo root):
  python3 scripts/build_tokens.py            write the files
  python3 scripts/build_tokens.py --check    write nothing; fail if a file is out of date (the quality gate)
Tests:
  python3 -m unittest scripts/test_build_tokens.py -v
"""
import json
import os
import re
import sys

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TOKENS = "design/tokens.json"
KOTLIN = (
    "shared/src/commonMain/kotlin/dev/sadakat/qiraat/shared/designsystem/CelestialTokenValues.kt"
)
WINDOW = {"dawn": "app/src/main/res/values/colors.xml", "night": "app/src/main/res/values-night/colors.xml"}

THEMES = ("night", "dawn")
# Lights add up on a night sky; on a pale one they would only wash out, so they are mixed in.
SKY = ("top", "bottom", "nebula", "glow", "star")
ARCHES = ("line", "ripple", "core", "glow", "spark")
TAJWEED = (
    "silent", "madd-2", "madd-246", "madd-45", "madd-6", "ghunnah", "idgham", "ikhfa", "iqlab", "qalqalah",
)
COLORS = (
    "ink", "ink-muted", "ink-faint", "accent", "accent-bright", "accent-soft", "word-meaning", "on-accent",
    "glass", "glass-strong", "glass-edge", "glass-highlight", "chrome", "scrim", "arabic", "arabic-upcoming",
    "track", "mark", "star-outline", "card-shadow", "focus",
)
SPACING = ("xs", "sm", "md", "lg", "xl", "xxl", "gutter")
SHAPES = {
    "card": ("radius", "radius-card"),
    "tile": ("radius", "radius-tile"),
    "control": ("radius", "radius-control"),
    "barHeight": ("size", "size-bar"),
    "touchTarget": ("size", "size-touch"),
    "hairline": ("size", "size-hairline"),
}
# The weights bundled with the app, by family; any other would be faked by the phone.
FAMILIES = {"serif": (500,), "sans": (400, 600, 700), "arabic": (400,)}
LATIN = ("display", "headline", "title", "body", "label", "eyebrow", "caption")
QURAN = ("display", "body", "title", "label")
MIN_TOUCH = 48


class TokenError(ValueError):
    """A token the app can't be built from; the message names it."""


def camel(name):
    head, *rest = name.split("-")
    return head + "".join(part.capitalize() for part in rest)


def number(value):
    """A number as Kotlin writes it: 28, 1.5, -0.01."""
    return str(int(value)) if value == int(value) else repr(value)


def family(tokens, name):
    """The tokens of one family as {name: value}."""
    entries = tokens.get(name, {}).get("tokens", [])
    found = {}
    for entry in entries:
        if entry["name"] in found:
            raise TokenError("%s: defined twice" % entry["name"])
        found[entry["name"]] = entry["value"]
    return found


def exactly(kind, found, wanted):
    missing = [n for n in wanted if n not in found]
    unknown = [n for n in found if n not in wanted]
    if missing or unknown:
        parts = ["missing: " + ", ".join(missing)] if missing else []
        parts += ["not known to the app: " + ", ".join(unknown)] if unknown else []
        raise TokenError("%s tokens %s" % (kind, "; ".join(parts)))


def argb(colors, name, theme, seen=()):
    """The colour as Compose spells it, 0xAARRGGBB, following {aliases}."""
    if name not in colors:
        raise TokenError("%s: no such colour" % name)
    if name in seen:
        raise TokenError("%s: refers to itself" % name)
    value = colors[name]
    if isinstance(value, dict):
        value = value.get(theme) or value.get(THEMES[0])
    value = str(value or "").strip()
    alias = re.fullmatch(r"\{([\w.-]+)\}", value)
    if alias:
        return argb(colors, alias.group(1), theme, (*seen, name))
    digits = value[1:].upper() if value.startswith("#") else ""
    if len(digits) in (3, 4):
        digits = "".join(d * 2 for d in digits)
    if not re.fullmatch(r"[0-9A-F]{6}(?:[0-9A-F]{2})?", digits):
        raise TokenError("%s (%s): write the colour as #rrggbb or #rrggbbaa, not %r" % (name, theme, value))
    return "0x%s%s" % (digits[6:] or "FF", digits[:6])


def length(name, value, unit="px"):
    match = re.fullmatch(r"(-?\d+(?:\.\d+)?)" + ("(?:%s)?" % unit), str(value).strip())
    if not match:
        raise TokenError("%s: expected a length in %s, not %r" % (name, unit, value))
    return float(match.group(1))


def positive(name, value):
    result = length(name, value)
    if result <= 0:
        raise TokenError("%s: must be more than 0, not %s" % (name, value))
    return result


def styles(tokens):
    """{style name: style}, each with the family it uses."""
    found = {}
    for group in tokens.get("type", {}).get("groups", []):
        for style in group["styles"]:
            if style["name"] in found:
                raise TokenError("%s: defined twice" % style["name"])
            found[style["name"]] = {"family": group.get("family"), **style}
    return found


def type_value(name, style, allowed):
    if style["family"] not in allowed:
        raise TokenError("%s: family must be one of %s, not %s" % (name, ", ".join(allowed), style["family"]))
    weight = int(style.get("fontWeight", 400))
    bundled = FAMILIES[style["family"]]
    if weight not in bundled:
        raise TokenError(
            "%s: weight %d isn't bundled with the app for %s (it has %s)"
            % (name, weight, style["family"], ", ".join(map(str, bundled)))
        )
    size = positive(name, style["fontSize"])
    line = style["lineHeight"]
    # A bare number under 10 is a multiple of the size, as in CSS.
    height = float(line) * size if re.fullmatch(r"\d(?:\.\d+)?", str(line)) else positive(name, line)
    args = ["size = %s.sp" % number(size), "lineHeight = %s.sp" % number(round(height, 2))]
    if style["family"] != "arabic":
        args = ["serif = %s" % ("true" if style["family"] == "serif" else "false"), "weight = %d" % weight] + args
        spacing = length(name, style.get("letterSpacing", "0em"), "em")
        if spacing:
            args.append("letterSpacing = %s.em" % (number(spacing) if spacing > 0 else "(%s)" % number(spacing)))
    return args


def palette(tokens, theme):
    colors = family(tokens, "color")

    def color(name):
        return "Color(%s)" % argb(colors, name, theme)

    night = "true" if theme == "night" else "false"
    faded = float(family(tokens, "opacity")["faded-" + theme])
    if not 0 < faded <= 1:
        raise TokenError("faded-%s: must be between 0 and 1" % theme)
    out = ["    val %s = CelestialColors(" % theme, "        isNight = %s," % night]
    for group, kind, names in (("sky", "SkyColors", SKY), ("arches", "ArchesColors", ARCHES)):
        out.append("        %s = %s(" % (group, kind))
        out += ["            %s = %s," % (n, color("%s-%s" % (group, n))) for n in names]
        out += ["            additive = %s," % night, "        ),"]
    out += ["        %s = %s," % (camel(n), color(n)) for n in COLORS]
    out.append("        tajweed = TajweedColors(")
    out += ["            %s = %s," % (camel(n), color("tajweed-" + n)) for n in TAJWEED]
    out.append("        ),")
    out += ["        fadedAlpha = %sf," % number(faded), "    )"]
    return "\n".join(out)


def kotlin(tokens):
    exactly(
        "color",
        family(tokens, "color"),
        [*("sky-" + n for n in SKY), *("arches-" + n for n in ARCHES), *COLORS, *("tajweed-" + n for n in TAJWEED)],
    )
    exactly("opacity", family(tokens, "opacity"), ["faded-" + t for t in THEMES])
    spacing, radius, size = (family(tokens, n) for n in ("spacing", "radius", "size"))
    exactly("spacing", spacing, ["space-" + n for n in SPACING])
    exactly("radius", radius, [n for f, n in SHAPES.values() if f == "radius"])
    exactly("size", size, [n for f, n in SHAPES.values() if f == "size"])
    if positive("size-touch", size["size-touch"]) < MIN_TOUCH:
        raise TokenError("size-touch: at least %dpx, so every control can be hit" % MIN_TOUCH)
    text = styles(tokens)
    exactly("type", text, [*LATIN, *("quran-" + n for n in QURAN)])

    def dp(name, source):
        return "%s.dp" % number(positive(name, source[name]))

    def value(kind, prop, name, allowed):
        args = "".join("        %s,\n" % a for a in type_value(name, text[name], allowed))
        return "    val %s = %s(\n%s    )" % (prop, kind, args)

    shapes = {prop: dp(name, radius if fam == "radius" else size) for prop, (fam, name) in SHAPES.items()}
    return "\n".join([
        "// Generated from design/tokens.json by scripts/build_tokens.py. Don't edit: change the tokens and run it.",
        "",
        "package dev.sadakat.qiraat.shared.designsystem",
        "",
        "import androidx.compose.ui.graphics.Color",
        "import androidx.compose.ui.unit.dp",
        "import androidx.compose.ui.unit.em",
        "import androidx.compose.ui.unit.sp",
        "import dev.sadakat.qiraat.shared.designsystem.arches.ArchesColors",
        "",
        "/** The colour sets: Night and Dawn. */",
        "object CelestialPalette {",
        "",
        palette(tokens, "night"),
        "",
        palette(tokens, "dawn"),
        "}",
        "",
        "/** The steps of [CelestialSpacing]. */",
        "internal object SpacingValues {",
        *("    val %s = %s" % (n, dp("space-" + n, spacing)) for n in SPACING),
        "}",
        "",
        "/** The corners and shared sizes of [CelestialShapes]. */",
        "internal object ShapeValues {",
        *("    val %s = %s" % item for item in shapes.items()),
        "}",
        "",
        "/** The styles of [CelestialType]. */",
        "internal object LatinValues {",
        *(value("LatinValue", n, n, ("serif", "sans")) for n in LATIN),
        "}",
        "",
        "/** The styles of [QuranType]. */",
        "internal object QuranValues {",
        *(value("QuranValue", n, "quran-" + n, ("arabic",)) for n in QURAN),
        "}",
        "",
    ])


def window(source, tokens, theme):
    """[source] (a colors.xml) with its window background set to the sky's top colour."""
    pattern = r'(<color name="qiraat_window_background">)[^<]*(</color>)'
    color = "#" + argb(family(tokens, "color"), "sky-top", theme)[2:]
    result, count = re.subn(pattern, lambda m: m.group(1) + color + m.group(2), source)
    if count != 1:
        raise TokenError("expected one qiraat_window_background, found %d" % count)
    return result


def outputs(tokens, read):
    """{path: content} for every file the tokens decide; [read] gives a file's current content."""
    files = {KOTLIN: kotlin(tokens)}
    for theme, path in WINDOW.items():
        files[path] = window(read(path), tokens, theme)
    return files


def read_file(path):
    full = os.path.join(REPO, path)
    if not os.path.exists(full):
        return ""
    with open(full, encoding="utf-8") as f:
        return f.read()


def main(args):
    try:
        files = outputs(json.loads(read_file(TOKENS)), read_file)
    except TokenError as e:
        raise SystemExit("%s: %s" % (TOKENS, e)) from e
    stale = [path for path, content in files.items() if read_file(path) != content]
    if "--check" in args:
        if stale:
            raise SystemExit(
                "Out of date with %s: %s\nRun python3 scripts/build_tokens.py" % (TOKENS, ", ".join(stale))
            )
        print("The app matches %s" % TOKENS)
        return 0
    for path in stale:
        with open(os.path.join(REPO, path), "w", encoding="utf-8") as f:
            f.write(files[path])
    print("Wrote " + ", ".join(stale) if stale else "Nothing to change")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
