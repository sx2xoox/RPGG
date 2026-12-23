"""Combat numbers (font.damage.<style>.*): heavy slanted numerals, each style coloured in full rather than tinted.

One set of hand-placed 7x11 masks. A style gives the fill from top to bottom, the lit top edge, the shaded lower edge
and one or two outlines. Drawn by gg.resona.combat.display.IndicatorText, which sets the numerals ``KERN`` px closer
than their boxes so the slants nest and the outlines merge. ``font.damage.burst_<n>`` are the jagged plates behind
critical hits. The glyphs are declared here (ctx.gen_glyphs); docs/ART.md "전투 숫자".
"""
from __future__ import annotations

import math

import numpy as np
from PIL import Image

MASKS = {
    "0": [".#####.", "#######", "###.###", "###.###", "###.###", "###.###", "###.###", "###.###", "###.###", "#######", ".#####."],
    "1": ["..###", ".####", "#####", "#####", "..###", "..###", "..###", "..###", "..###", "..###", "..###"],
    "2": [".#####.", "#######", "###.###", "....###", "...####", "..####.", ".####..", "####...", "###....", "#######", "#######"],
    "3": ["######.", "#######", "....###", "....###", ".#####.", ".#####.", "....###", "....###", "....###", "#######", "######."],
    "4": ["...####", "..#####", "..#####", ".##.###", ".##.###", "##..###", "#######", "#######", "....###", "....###", "....###"],
    "5": ["#######", "#######", "###....", "###....", "######.", "#######", "....###", "....###", "###.###", "#######", ".#####."],
    "6": ["..####.", ".#####.", "####...", "###....", "######.", "#######", "###.###", "###.###", "###.###", "#######", ".#####."],
    "7": ["#######", "#######", "....###", "....###", "...###.", "...###.", "..###..", "..###..", ".###...", ".###...", ".###..."],
    "8": [".#####.", "#######", "###.###", "###.###", ".#####.", "#######", "###.###", "###.###", "###.###", "#######", ".#####."],
    "9": [".#####.", "#######", "###.###", "###.###", "###.###", "#######", ".######", "....###", "...####", ".#####.", ".####.."],
    "comma": ["...", "...", "...", "...", "...", "...", "...", "...", "###", "###", ".##", ".##", ".#."],
    "dot": ["...", "...", "...", "...", "...", "...", "...", "...", "###", "###", "###"],
    "plus": ["......", "......", "..##..", "..##..", "######", "######", "######", "..##..", "..##..", "......", "......"],
    "minus": [".....", ".....", ".....", ".....", "#####", "#####", "#####", ".....", ".....", ".....", "....."],
    "k": ["###..###", "###..###", "###.###.", "######..", "#####...", "#####...", "######..", "###.###.", "###.###.", "###..###", "###..###"],
    "m": ["###...###", "####.####", "#########", "#########", "###.#.###", "###...###", "###...###", "###...###", "###...###", "###...###", "###...###"],
    "b": ["######.", "#######", "###.###", "###.###", "######.", "#######", "###.###", "###.###", "###.###", "#######", "######."],
}

# fill: palette refs over the 11 rows (stretched), hi: lit top edge, lo: shaded bottom edge, rims: outlines inside out
STYLES = {
    "physical": dict(fill=["parch.5", "parch.5", "ui.3", "parch.4", "parch.3"], hi="physical.2", lo="parch.2", rims=["ink.1"]),
    "fire": dict(fill=["fire.2", "legendary.2", "fire.1", "fire.1", "hp.2"], hi="legendary.3", lo="fire.0", rims=["hp.0"]),
    "frost": dict(fill=["frost.2", "frost.2", "frost.1", "frost.1", "mp.2"], hi="frost.2", lo="frost.0", rims=["mp.0"]),
    "lightning": dict(fill=["lightning.2", "lightning.1", "lightning.1", "gold.4", "gold.3"], hi="lightning.2", lo="lightning.0", rims=["gold.0"]),
    "void": dict(fill=["void.2", "void.2", "void.1", "void.1", "vio.3"], hi="vio.5", lo="void.0", rims=["vio.0"]),
    "holy": dict(fill=["holy.2", "holy.2", "holy.1", "gold.5", "gold.4"], hi="holy.2", lo="holy.0", rims=["gold.1"]),
    "crit": dict(fill=["gold.5", "gold.5", "currency.0", "legendary.2", "fire.1"], hi="physical.2", lo="hp.1", rims=["hp.0", "ink.0"]),
    "hurt": dict(fill=["hp.3", "feedback.0", "hp.2", "hp.2", "hp.1"], hi="mythic.3", lo="hp.1", rims=["ink.0", "hp.0"]),
    "heal": dict(fill=["uncommon.3", "uncommon.3", "feedback.2", "uncommon.2", "uncommon.2"], hi="parch.5", lo="uncommon.1", rims=["uncommon.0"]),
}
SLANT = 4            # rows per pixel of slant
KERN = {1: 3, 2: 4}  # px the numerals are pulled together, by number of outlines (IndicatorText.KERN)
BURSTS = {"burst_s": (50, 27, 3), "burst_l": (72, 29, 8)}


def _slanted(rows):
    h, w = len(rows), len(rows[0])
    lean = (h - 1) // SLANT
    m = np.zeros((h, w + lean), bool)
    for y, r in enumerate(rows):
        dx = (h - 1 - y) // SLANT
        for x, c in enumerate(r):
            m[y, x + dx] = c == "#"
    return m


def numeral(rows, style, pal):
    st = STYLES[style]
    n = len(st["rims"])
    m = np.pad(_slanted(rows), n)
    m = np.pad(m, ((0, 1), (0, 0)))                    # one row more below: the outline is heavier at the foot
    h, w = m.shape
    col = np.full((h, w), None, object)
    body = 11
    for y in range(h):
        for x in range(w):
            if not m[y, x]:
                continue
            k = y - n
            col[y, x] = st["fill"][min(len(st["fill"]) - 1, k * len(st["fill"]) // body)]
            if not m[y - 1, x]:
                col[y, x] = st["hi"]
            elif not m[y + 1, x]:
                col[y, x] = st["lo"]
    solid = m.copy()
    for i, rim in enumerate(st["rims"]):
        grown = solid.copy()
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1):
                if i and dx and dy:
                    continue                           # the outer line keeps its corners cut
                s = np.zeros_like(solid)
                ys, xs = np.where(solid)
                ys, xs = ys + dy, xs + dx
                ok = (ys >= 0) & (ys < h) & (xs >= 0) & (xs < w)
                s[ys[ok], xs[ok]] = True
                grown |= s
        if i == len(st["rims"]) - 1:
            grown[1:] |= grown[:-1]
        col[grown & ~solid] = rim
        solid = grown
    out = np.zeros((h, w, 4), np.uint8)
    for y in range(h):
        for x in range(w):
            if col[y, x]:
                out[y, x] = (*pal.rgb(col[y, x]), 255)
    return Image.fromarray(out)


def burst(w, h, seed, pal):
    """Jagged plate behind a critical number: long points to the sides, hot rim, dark heart so the numerals read."""
    rng = np.random.default_rng(seed)
    points = 18
    pts = []
    for i in range(points * 2):
        a = math.pi * i / points + rng.uniform(-.05, .05)
        r = rng.uniform(.9, 1.0) if i % 2 == 0 else rng.uniform(.62, .72)
        pts.append((a % (2 * math.pi), r))
    pts.sort()
    aa, rr = [p[0] for p in pts], [p[1] for p in pts]
    out = np.zeros((h, w, 4), np.uint8)
    for y in range(h):
        for x in range(w):
            u, v = (x + .5 - w / 2) / (w / 2), (y + .5 - h / 2) / (h / 2)
            edge = np.interp(math.atan2(v, u) % (2 * math.pi), aa, rr, period=2 * math.pi)
            d = math.hypot(u, v) / edge
            if d <= 1:
                ref = "gold.4" if d > .9 else "legendary.2" if d > .8 else "hp.2" if d > .69 else "hp.1" if d > .55 else "hp.0"
                out[y, x] = (*pal.rgb(ref), 255)
    return Image.fromarray(out)


def generate(ctx):
    glyphs = {}
    for style, st in STYLES.items():
        for name, rows in MASKS.items():
            ident = f"damage_font/{style}_{name}"
            ctx.gen_images[ident] = numeral(rows, style, ctx.palette)
            glyphs[f"font.damage.{style}.{name}"] = {"gen": ident, "ascent": 11 + len(st["rims"]), "preview_group": f"font.damage.{style}"}
    for name, (w, h, seed) in BURSTS.items():
        ctx.gen_images[f"damage_font/{name}"] = burst(w, h, seed, ctx.palette)
        glyphs[f"font.damage.{name}"] = {"gen": f"damage_font/{name}", "ascent": 11 + (h - 11) // 2, "preview_group": "font.damage"}
    ctx.gen_glyphs.append({"font": "damage", "glyphs": glyphs})
