#!/usr/bin/env python3
"""Tests for build_tokens.py, on the repo's own design/tokens.json.

Run from the repo root:  python3 -m unittest scripts/test_build_tokens.py -v
"""
import copy
import json
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import build_tokens as bt

TOKENS = json.loads(bt.read_file(bt.TOKENS))


def changed(fam, name, value):
    tokens = copy.deepcopy(TOKENS)
    entry = next(t for t in tokens[fam]["tokens"] if t["name"] == name)
    entry["value"] = value
    return tokens


def style_changed(name, **fields):
    tokens = copy.deepcopy(TOKENS)
    next(s for g in tokens["type"]["groups"] for s in g["styles"] if s["name"] == name).update(fields)
    return tokens


class ColorTest(unittest.TestCase):
    def test_css_alpha_moves_to_the_front(self):
        self.assertEqual(bt.argb({"a": "#e3bc6a33"}, "a", "night"), "0x33E3BC6A")
        self.assertEqual(bt.argb({"a": "#fff"}, "a", "night"), "0xFFFFFFFF")

    def test_an_alias_follows_its_token_in_the_same_theme(self):
        colors = {"a": "{b}", "b": {"night": "#000001", "dawn": "#000002"}}
        self.assertEqual(bt.argb(colors, "a", "dawn"), "0xFF000002")

    def test_a_theme_without_a_value_takes_the_first_themes(self):
        self.assertEqual(bt.argb({"a": {"night": "#000001"}}, "a", "dawn"), "0xFF000001")

    def test_loops_and_other_notations_are_refused_by_name(self):
        for colors in ({"a": "{a}"}, {"a": "red"}, {"a": "rgb(1,2,3)"}, {"a": "{gone}"}):
            with self.assertRaises(bt.TokenError):
                bt.argb(colors, "a", "night")


class KotlinTest(unittest.TestCase):
    def test_a_changed_value_reaches_the_kotlin(self):
        before = bt.kotlin(TOKENS)
        after = bt.kotlin(changed("color", "accent", {"night": "#112233", "dawn": "#445566"}))
        self.assertIn("accent = Color(0xFF112233)", after)
        self.assertIn("accent = Color(0xFF445566)", after)
        differing = [a for a, b in zip(after.split("\n"), before.split("\n")) if a != b]
        self.assertEqual(len(differing), 2)

    def test_missing_and_unknown_tokens_are_named(self):
        tokens = copy.deepcopy(TOKENS)
        tokens["color"]["tokens"][0]["name"] = "sky-tpo"
        with self.assertRaisesRegex(bt.TokenError, "missing: sky-top; not known to the app: sky-tpo"):
            bt.kotlin(tokens)

    def test_a_touch_target_can_not_shrink(self):
        with self.assertRaisesRegex(bt.TokenError, "size-touch"):
            bt.kotlin(changed("size", "size-touch", "40px"))

    def test_only_bundled_weights(self):
        with self.assertRaisesRegex(bt.TokenError, "title: weight 800"):
            bt.kotlin(style_changed("title", fontWeight=800))

    def test_a_line_height_may_be_a_multiple(self):
        self.assertIn("lineHeight = 25.5.sp", bt.kotlin(style_changed("body", lineHeight=1.7)))


class WindowTest(unittest.TestCase):
    def test_only_the_window_colour_changes(self):
        source = '<a/>\n<color name="qiraat_window_background">#FF000000</color>\n<b/>'
        self.assertEqual(
            bt.window(source, TOKENS, "night"),
            '<a/>\n<color name="qiraat_window_background">#FF0A1036</color>\n<b/>',
        )

    def test_a_file_without_it_is_refused(self):
        with self.assertRaises(bt.TokenError):
            bt.window("<resources/>", TOKENS, "night")


class RepoTest(unittest.TestCase):
    def test_the_app_matches_the_tokens(self):
        for path, content in bt.outputs(TOKENS, bt.read_file).items():
            self.assertEqual(bt.read_file(path), content, path)


if __name__ == "__main__":
    unittest.main()
