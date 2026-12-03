#!/usr/bin/env python3
"""Tests for build_logo.py's geometry and generated drawables. No Chrome, writes nothing.

Run from the repo root:  python3 -m unittest scripts/test_build_logo.py -v
"""
import math
import os
import sys
import unittest
import xml.etree.ElementTree as ET

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import build_logo as bl

ANDROID = "{http://schemas.android.com/apk/res/android}"


class GeometryTest(unittest.TestCase):
    def test_the_mark_stays_inside_the_adaptive_icon_safe_circle(self):
        # Launchers mask the 108dp canvas down to at least a 66dp circle; nothing may reach past it.
        worst = max(math.hypot(x - bl.CENTER, y - bl.CENTER) for x, y in bl.all_points())
        self.assertLessEqual(worst, bl.SAFE_RADIUS)

    def test_the_mark_is_centred(self):
        x0, y0, x1, y1 = bl.bounds()
        self.assertAlmostEqual(x0 + x1, 2 * bl.CENTER, places=6)
        self.assertAlmostEqual(y0 + y1, 2 * bl.CENTER, places=6)

    def test_the_arches_ripple_out_thinner_with_gaps_between(self):
        widths = [width for _, _, width, _ in bl.ARCHES]
        self.assertEqual(widths, sorted(widths, reverse=True))
        half_widths = [hw for hw, _, _, _ in bl.ARCHES]
        for (inner, inner_w), (outer, outer_w) in zip(
            zip(half_widths, widths), list(zip(half_widths, widths))[1:]
        ):
            # A clear gap between neighbouring legs, legible at launcher sizes.
            self.assertGreater((outer - outer_w / 2) - (inner + inner_w / 2), 3)

    def test_the_voice_sits_between_the_inner_legs(self):
        x, _, r = bl.VOICE
        half_w, _, width, _ = bl.ARCHES[0]
        self.assertLess(r, half_w - width / 2 - 2)
        self.assertAlmostEqual(x, bl.CENTER)

    def test_each_arch_is_pointed_and_symmetric(self):
        for half_w, r, width, spring in bl.ARCHES:
            outline = bl.arch_outline(bl.CENTER, half_w, r, width, spring, bl.BASE)
            top = min(outline, key=lambda p: p[1])
            self.assertAlmostEqual(top[0], bl.CENTER, places=6)
            self.assertLess(top[1], spring - half_w)  # higher than a round arch would reach
            xs = sorted(round(x - bl.CENTER, 6) for x, _ in outline)
            self.assertEqual(xs, sorted(-x for x in xs))

    def test_the_octagram_is_the_rub_el_hizb(self):
        star = bl.octagram(0, 0, 10)
        self.assertEqual(16, len(star))
        radii = [math.hypot(x, y) for x, y in star]
        self.assertTrue(all(math.isclose(r, 10) for r in radii[::2]))
        # Two squares of circumradius 10 cross at 10 * cos 45° / cos 22.5° from the centre.
        self.assertTrue(all(math.isclose(r, 7.6537, rel_tol=1e-4) for r in radii[1::2]))
        self.assertTrue(math.isclose(star[0][0], 0, abs_tol=1e-9))  # a point straight up
        self.assertLess(star[0][1], 0)


class DrawableTest(unittest.TestCase):
    def test_the_foreground_is_one_colour_so_it_can_be_the_themed_icon(self):
        root = ET.fromstring(bl.foreground_xml())
        colors = {p.get(f"{ANDROID}fillColor") for p in root.iter("path")}
        self.assertEqual({"@color/qiraat_icon_foreground"}, colors)
        self.assertEqual("108", root.get(f"{ANDROID}viewportWidth"))

    def test_no_path_needs_even_odd(self):
        root = ET.fromstring(bl.foreground_xml())
        rules = [p.get(f"{ANDROID}fillType") for p in root.iter("path")]
        self.assertEqual(len(bl.mark_paths()), len(rules))
        self.assertEqual({None}, set(rules))  # strokes as outlines and a dot: no holes to cut

    def test_the_background_glows_from_the_star(self):
        root = ET.fromstring(bl.background_xml())
        gradient = next(root.iter("gradient"))
        self.assertEqual("radial", gradient.get(f"{ANDROID}type"))
        self.assertEqual(bl.fmt(bl.CENTER), gradient.get(f"{ANDROID}centerY"))

    def test_the_notification_icon_fits_the_whole_mark(self):
        root = ET.fromstring(bl.notification_xml())
        side = float(root.get(f"{ANDROID}viewportWidth"))
        group = next(root.iter("group"))
        tx, ty = float(group.get(f"{ANDROID}translateX")), float(group.get(f"{ANDROID}translateY"))
        x0, y0, x1, y1 = bl.bounds()
        for x, y in ((x0, y0), (x1, y1)):
            self.assertTrue(0 <= x + tx <= side and 0 <= y + ty <= side)
        self.assertEqual("24dp", root.get(f"{ANDROID}width"))

    def test_the_tile_preview_keeps_the_mark_above_the_button(self):
        root = ET.fromstring(bl.tile_preview_xml())
        group = next(root.iter("group"))
        scale = float(group.get(f"{ANDROID}scaleY"))
        ty = float(group.get(f"{ANDROID}translateY"))
        _, _, _, y1 = bl.bounds()
        self.assertLess(y1 * scale + ty, 150)  # the Continue button's top edge

    def test_the_svg_parses(self):
        ET.fromstring(bl.logo_svg())


if __name__ == "__main__":
    unittest.main()
