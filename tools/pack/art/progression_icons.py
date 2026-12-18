#!/usr/bin/env python3
"""Progression menu icons (docs/modules/progression.md 7.3-7.6): constellation nodes and board crests,
codex tabs and lore covers, achievement categories / medals / topic icons, title tags, season rewards and
faction crests.

    python3 tools/pack/art/progression_icons.py            # sprites + resourcepack/items/progression_icons.yml + previews
    python3 tools/pack/art/progression_icons.py --preview  # previews only

Same drawing language as the misc-items menu buttons (tools/pack/art/misc_menu_buttons.py): a single object
per icon, 1 px ink.1 outline added automatically (4-neighbour), light from the top-left, ramps from the shared
palette. Round things (medals, compass, night-sky crests, node rings) are shaded from their normal by one
helper so they all catch the light the same way; stars are rasterised from their polygon.

Topics that already have an icon in the pack (gold piles, bounty tokens, shards, waystone, quest book, chest,
hourglass, herb, log, fishing rod, potion, gem) are not redrawn: their model points at the existing sprite, so
a topic looks the same in the achievement list as it does in the inventory or the quest journal.
Sprites: resourcepack/sprites/item/progression/.
"""
from __future__ import annotations

import argparse
import math
import shutil
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(ROOT / "tools" / "pack"))

import misc_items  # noqa: E402  (Icon / outline / render are shared with the misc batch)

SPRITES = ROOT / "resourcepack" / "sprites" / "item" / "progression"
ITEMS = ROOT / "resourcepack" / "items" / "progression_icons.yml"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "progression"

N4 = ((-1, 0), (1, 0), (0, -1), (0, 1))


class Icon(misc_items.Icon):
    @property
    def sprite(self):
        return "item/progression/" + self.id


# ------------------------------------------------------------------------------------------------ helpers
def canvas():
    return [["."] * 16 for _ in range(16)]


def rows_of(g):
    return ["".join(r) for r in g]


def put(g, x0, y0, rows):
    for j, r in enumerate(rows):
        for i, ch in enumerate(r):
            if ch not in ". " and 0 <= y0 + j < 16 and 0 <= x0 + i < 16:
                g[y0 + j][x0 + i] = ch


def pad(rows):
    rows = list(rows) + [""] * (16 - len(rows))
    assert len(rows) == 16, rows
    for r in rows:
        assert len(r) <= 16, r
    return [r.ljust(16, ".") for r in rows]


def disc(g, cx, cy, r, rim, face, rim_w=1.25, inner_hi=None):
    """Shaded round body. rim = (lit, mid, dark) letters, face = (face, face_shadow) letters.
    inner_hi lights the inside of the rim on the bottom-right (a raised coin rim)."""
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            d = math.hypot(dx, dy)
            if d > r:
                continue
            t = (dx + dy) / max(d, 0.01)
            if d > r - rim_w:
                g[y][x] = rim[0] if t < -0.45 else rim[2] if t > 0.55 else rim[1]
            elif inner_hi and d > r - rim_w - 1 and t > 0.4:
                g[y][x] = inner_hi
            else:
                g[y][x] = face[1] if (t > 0.2 and d > r * 0.45) else face[0]


def ring(g, cx, cy, r, ch, w=0.62, dash=None):
    for y in range(16):
        for x in range(16):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if abs(d - r) < w:
                if dash:
                    a = math.atan2(y + 0.5 - cy, x + 0.5 - cx)
                    if int((a + math.pi) / (2 * math.pi) * dash) % 2:
                        continue
                g[y][x] = ch


def star_poly(cx, cy, n, R, r, rot=-math.pi / 2):
    pts = []
    for k in range(2 * n):
        a = rot + k * math.pi / n
        rr = R if k % 2 == 0 else r
        pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    return pts


def inside(pts, x, y):
    c = False
    j = len(pts) - 1
    for i in range(len(pts)):
        xi, yi = pts[i]
        xj, yj = pts[j]
        if (yi > y) != (yj > y) and x < (xj - xi) * (y - yi) / (yj - yi + 1e-9) + xi:
            c = not c
        j = i
    return c


def mask(pts):
    return {(x, y) for y in range(16) for x in range(16) if inside(pts, x + 0.5, y + 0.5)}


def edge_of(m):
    return {(x, y) for (x, y) in m if any((x + dx, y + dy) not in m for dx, dy in N4)}


def fill(g, m, ch):
    for (x, y) in m:
        g[y][x] = ch


def solid_disc(g, cx, cy, r, ch):
    for y in range(16):
        for x in range(16):
            if math.hypot(x + 0.5 - cx, y + 0.5 - cy) < r:
                g[y][x] = ch


def shade(g, m, cx, cy, lit, mid, dark):
    for (x, y) in m:
        t = (x + 0.5 - cx) + (y + 0.5 - cy)
        g[y][x] = lit if t < -1.2 else dark if t > 1.6 else mid


def line(g, x0, y0, x1, y1, ch, skip=()):
    dx, dy = abs(x1 - x0), -abs(y1 - y0)
    sx, sy = (1 if x0 < x1 else -1), (1 if y0 < y1 else -1)
    err = dx + dy
    while True:
        if (x0, y0) not in skip and g[y0][x0] == ".":
            g[y0][x0] = ch
        if x0 == x1 and y0 == y1:
            break
        e2 = 2 * err
        if e2 >= dy:
            err += dy
            x0 += sx
        if e2 <= dx:
            err += dx
            y0 += sy


def bright_rim(rows, key="Y"):
    """`_on` tab variant: the outer outline pixels turn bright gold (same drawing, lit border)."""
    g = [list(r) for r in rows]
    out = set()
    stack = [(x, y) for x in range(16) for y in (0, 15)] + [(x, y) for y in range(16) for x in (0, 15)]
    while stack:
        x, y = stack.pop()
        if (x, y) in out or not (0 <= x < 16 and 0 <= y < 16) or g[y][x] != ".":
            continue
        out.add((x, y))
        stack += [(x + dx, y + dy) for dx, dy in N4]
    for y in range(16):
        for x in range(16):
            if g[y][x] == "o" and any((x + dx, y + dy) in out or not (0 <= x + dx < 16 and 0 <= y + dy < 16)
                                      for dx, dy in N4):
                g[y][x] = key
    return ["".join(r) for r in g]


GOLD = {"G": "gold.5", "g": "gold.4", "d": "gold.3", "D": "gold.2", "k": "gold.1"}
STEEL = {"W": "steel.3", "S": "steel.2", "s": "steel.1", "z": "steel.0"}
PARCH = {"P": "parch.5", "p": "parch.4", "q": "parch.3", "r": "parch.2", "l": "parch.1"}
WOOD = {"w": "wood.3", "v": "wood.2", "u": "wood.1", "t": "wood.0"}


# ============================================================================================ medals
MEDAL_METAL = {
    "bronze": ("bronze.3", "bronze.2", "bronze.1", "bronze.0"),
    "silver": ("common.3", "common.2", "steel.2", "steel.1"),
    "gold": ("gold.5", "gold.4", "gold.3", "gold.2"),
}
MEDAL_RIBBON = {"bronze": ("dye_moss.2", "dye_moss.1"), "silver": ("mp.2", "mp.1"), "gold": ("hp.2", "hp.1")}
RIBBON = [
    "...aab....baa...",
    "....aab..baa....",
    ".....aabbaa.....",
    "......abba......",
]
BELL = [".L.", "LMN", "LMN", "NNN", ".N."]


def medal_rows(metal, emblem=True):
    g = canvas()
    put(g, 0, 0, RIBBON)
    disc(g, 8.0, 9.6, 5.3, ("L", "M", "N"), ("M", "M"), rim_w=1.2, inner_hi="L")
    if emblem:
        # an embossed inner ring: lit on the upper-left arc, shadowed on the lower-right arc
        for y in range(16):
            for x in range(16):
                dx, dy = x + 0.5 - 8.0, y + 0.5 - 9.6
                if abs(math.hypot(dx, dy) - 2.9) < 0.55:
                    g[y][x] = "L" if dx + dy < 0 else "N"
    return rows_of(g)


def medal(metal):
    hi, mid, lo, dk = MEDAL_METAL[metal]
    a, b = MEDAL_RIBBON[metal]
    return dict(L=hi, M=mid, N=lo, K=dk, a=a, b=b)


# ==================================================================================== constellation
def node(kind, state):
    g = canvas()
    keys = {}
    cx = cy = 8.0
    noline = ""
    if kind == "start":
        solid_disc(g, cx, cy, 6.2, "k")
        ring(g, cx, cy, 6.4, "c", w=0.55)
        for (x, y) in edge_of({(x, y) for y in range(16) for x in range(16) if g[y][x] == "c"}):
            pass
        # bell-shaped star: a little bell with four short rays
        put(g, 5, 4, ["..H..", ".HMN.", ".HMN.", "HMMMN", ".NNN.", "..N.."])
        put(g, 7, 2, ["h"])
        put(g, 7, 12, ["h"])
        put(g, 2, 7, ["h"])
        put(g, 12, 7, ["h"])
        keys = dict(c="cyan.3", H="holy.2", M="holy.1", N="gold.4", h="cyan.4", k="ink.0")
        noline = "h"
    elif kind == "normal":
        pts = star_poly(cx, cy, 4, 5.6, 1.9)
        m = mask(pts)
        if state == "lit":
            shade(g, m, cx, cy, "H", "M", "N")
            g[7][7] = "H"
            keys = dict(H="holy.2", M="holy.1", N="parch.4")
        elif state == "open":
            # cyan outline (the colour of an open link) over a sky-dark body: reads apart from the warm filled
            # lit star at GUI 2, and the dark body hides the link arms behind it (links: LINK_* below)
            fill(g, m, "k")
            for (x, y) in edge_of(m):
                g[y][x] = "H"
            keys = dict(H="cyan.4", k="ink.0")
        else:
            put(g, 6, 6, [".A.", "AaA", ".A."])
            keys = dict(A="ash.2", a="ash.3")
    elif kind == "magic":
        pts = star_poly(cx, cy, 6, 5.6, 2.9)
        m = mask(pts)
        if state == "lit":
            shade(g, m, cx, cy, "H", "M", "N")
            put(g, 7, 7, ["H"])
            for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
                g[y][x] = "h"
            keys = dict(H="cyan.5", M="cyan.4", N="cyan.3", h="cyan.4")
            noline = "h"
        elif state == "open":
            fill(g, m, "k")
            for (x, y) in edge_of(m):
                g[y][x] = "H"
            keys = dict(H="cyan.4", k="ink.0")
        else:
            for (x, y) in mask(star_poly(cx, cy, 6, 3.9, 2.0)):
                g[y][x] = "A"
            keys = dict(A="ash.2")
    elif kind == "rare":
        pts = star_poly(cx, cy, 8, 6.6, 4.1, rot=-math.pi / 2)
        m = mask(pts)
        if state == "lit":
            shade(g, m, cx, cy, "H", "M", "N")
            put(g, 7, 7, ["eE", "EF"])
            keys = dict(H="gold.5", M="gold.4", N="gold.3", e="mythic.3", E="mythic.2", F="mythic.1")
        elif state == "open":
            fill(g, m, "k")
            for (x, y) in edge_of(m):
                g[y][x] = "H"
            put(g, 7, 7, ["EF", "FF"])
            keys = dict(H="gold.4", E="mythic.1", F="mythic.0", k="ink.0")
        else:
            for (x, y) in mask(star_poly(cx, cy, 8, 4.6, 3.0)):
                g[y][x] = "A"
            put(g, 7, 7, ["a"])
            keys = dict(A="ash.2", a="ash.3")
    elif kind == "keystone":
        if state == "lit":
            ring(g, cx, cy, 7.0, "R", w=0.7)
            for y in range(16):
                for x in range(16):
                    if g[y][x] == "R" and (x + y) < 13:
                        g[y][x] = "Q"
                    elif g[y][x] == "R" and (x + y) > 18:
                        g[y][x] = "T"
            m = mask(star_poly(cx, cy, 4, 5.4, 1.9))
            m |= mask(star_poly(cx, cy, 4, 3.4, 1.4, rot=-math.pi / 4))
            shade(g, m, cx, cy, "H", "M", "N")
            g[7][7] = "H"
            keys = dict(Q="legendary.3", R="legendary.2", T="legendary.1", H="holy.2", M="holy.1",
                        N="legendary.3")
        elif state == "open":
            solid_disc(g, cx, cy, 6.6, "k")
            ring(g, cx, cy, 7.0, "R", w=0.7)
            for y in range(16):
                for x in range(16):
                    if g[y][x] == "R" and (x + y) > 18:
                        g[y][x] = "T"
            keys = dict(R="legendary.2", T="legendary.1", k="ink.0")
        else:
            ring(g, cx, cy, 7.0, "A", w=0.7)
            m = mask(star_poly(cx, cy, 4, 5.0, 1.8))
            for (x, y) in m:
                g[y][x] = "a"
            # the crack: a dark zig-zag through ring and star
            for x, y in ((10, 1), (10, 2), (9, 3), (9, 4), (8, 5), (8, 6), (9, 7), (8, 8), (7, 9)):
                if g[y][x] != ".":
                    g[y][x] = "K"
            keys = dict(A="ash.2", a="ash.3", K="ink.1")
    return rows_of(g), keys, noline


# ------------------------------------------------------------------------------------- constellation links
# The board background has no baked sockets or edges (boards are data and the view pans), so each node draws the
# links to its grid neighbours itself: node item = composite of the star + one arm per direction, the arm picked by
# custom_model_data.strings[1..4] = N, E, S, W ("lit" | "open" | "dim", "" = no neighbour; index 0 stays the dim
# UI-state slot). An arm runs from the star centre to 1 px past the slot edge, so the two halves of a link meet in
# the middle of the 2 px gap between slots. Arms sit behind the star (z 7..7.25 < the flat item's 8.5), so the star
# body hides them; open/ring icons have a sky-dark body for that reason. ConstellationMenu sets the strings.
LINK_DIRS = ("n", "e", "s", "w")
LINK_STATES = {
    # state: (palette key, dotted)
    "lit": ("gold.4", False),     # both ends lit: the warm colour of a lit star
    "open": ("cyan.3", False),    # lit -> open: the path a point can take now (cyan like the open outline)
    "dim": ("ink.6", True),       # anything else: a faint dotted guide
}
LINK_MODEL_DIR = ROOT / "resourcepack" / "models" / "progression"
# element boxes in model units (16 = one slot, y up); centre pixel = column 7, row 7 (model x 7..8, y 8..9)
LINK_BOXES = {
    "n": ([7, 8.5, 7], [8, 17, 7.25], [7, 0, 8, 8.5]),
    "s": ([7, -1, 7], [8, 8.5, 7.25], [7, 7.5, 8, 16]),
    "w": ([-1, 8, 7], [7.5, 9, 7.25], [0, 7, 8.5, 8]),
    "e": ([7.5, 8, 7], [17, 9, 7.25], [7.5, 7, 16, 8]),
}


def link_icon(state):
    key, dotted = LINK_STATES[state]
    rows = ["".join("L" if not dotted or (x + y) % 2 == 0 else "." for x in range(16)) for y in range(16)]
    return Icon(f"gui/constellation/link_{state}", rows, dict(L=key),
                f"Constellation link texture ({state}): sampled 1 px wide by the link arm models.", raw=True)


def link_model(d):
    f, t, uv = LINK_BOXES[d]
    return {
        "gui_light": "front",
        "textures": {"0": "resona:item/gui/constellation/link_lit"},
        "elements": [{"from": f, "to": t, "shade": False,
                      "faces": {"south": {"uv": uv, "texture": "#0"}}}],
        "display": {"gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
                    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}},
    }


def write_link_models():
    import json
    LINK_MODEL_DIR.mkdir(parents=True, exist_ok=True)
    for d in LINK_DIRS:
        (LINK_MODEL_DIR / f"constellation_link_{d}.json").write_text(
            json.dumps(link_model(d), indent=2) + "\n", encoding="utf-8")


def link_decls():
    """Item lines: one arm item per direction x state, and the cmd_overlays every node item carries."""
    lines = []
    for d in LINK_DIRS:
        for st in LINK_STATES:
            lines.append(f"  gui/constellation/link_{d}_{st}: {{type: model, model: progression/constellation_link_{d}, "
                         f"textures: {{\"0\": {{sprite: item/progression/constellation/link_{st}}}}}}}")
    over = ", ".join("{index: %d, cases: {%s}}" % (i + 1, ", ".join(f"{st}: gui/constellation/link_{d}_{st}"
                                                                  for st in LINK_STATES))
                     for i, d in enumerate(LINK_DIRS))
    return lines, "oversized_in_gui: true, cmd_overlays: [" + over + "]"


BOARDS = {
    # name: (stars, edges, note) - star (x, y, size) size 2 = bright principal star
    "hammer": ([(3, 5, 1), (7, 4, 2), (12, 5, 1), (8, 8, 1), (8, 12, 2)],
               [(0, 1), (1, 2), (1, 3), (3, 4)],
               "Hammer: five stars drawn as a smith's hammer - a wide head on top, the haft running down."),
    "lighthouse": ([(5, 12, 1), (10, 12, 1), (6, 7, 1), (9, 7, 1), (7, 4, 2)],
                   [(0, 2), (1, 3), (2, 3), (2, 4), (3, 4)],
                   "Lighthouse: a tapering tower of four stars under the lamp star, which throws one beam."),
    "reed": ([(3, 12, 1), (5, 10, 1), (7, 8, 2), (9, 6, 1), (11, 4, 1), (12, 3, 1)],
             [(0, 1), (1, 2), (2, 3), (3, 4), (4, 5)],
             "Reed pipe: a straight diagonal pipe whose stars are its finger holes."),
    "camel": ([(3, 5, 1), (5, 9, 1), (7, 6, 2), (9, 8, 1), (11, 6, 1), (12, 9, 1), (5, 12, 1), (12, 12, 1)],
              [(0, 1), (1, 2), (2, 3), (3, 4), (4, 5), (1, 6), (5, 7)],
              "Camel: head, neck, two humps and the rump, two legs down to the sand."),
    "wolf": ([(3, 5, 1), (7, 4, 1), (9, 2, 1), (10, 5, 1), (12, 10, 1), (7, 9, 2), (5, 7, 1)],
             [(0, 1), (1, 2), (2, 3), (3, 4), (0, 6), (6, 5), (5, 4)],
             "Wolf: a raised wolf head howling up-left - snout, brow, pricked ear, nape and throat."),
    "belltower": ([(5, 12, 1), (10, 12, 1), (5, 6, 1), (10, 6, 1), (8, 2, 1), (8, 9, 2)],
                  [(0, 2), (1, 3), (2, 3), (2, 4), (3, 4)],
                  "Belltower: a tower of four stars under a pointed roof star, a bright bell star hung inside."),
}


def board(name):
    stars, edges, note = BOARDS[name]
    g = canvas()
    disc(g, 8.0, 8.0, 7.6, ("R", "Q", "T"), ("n", "n"), rim_w=1.1)
    # nebula band through the night disc (two flat tones, like the menu sky)
    for y in range(16):
        for x in range(16):
            if g[y][x] == "n":
                t = x - y * 1.1
                if abs(t + 1) < 3.2:
                    g[y][x] = "m"
    pts = {(x, y) for x, y, _ in stars}
    for a, b in edges:
        (ax, ay, _), (bx, by, _) = stars[a], stars[b]
        line(g, ax, ay, bx, by, "e", skip=pts)
    # line() only paints empty pixels: paint over sky explicitly
    for a, b in edges:
        (ax, ay, _), (bx, by, _) = stars[a], stars[b]
        n = max(abs(bx - ax), abs(by - ay))
        for k in range(1, n):
            x = round(ax + (bx - ax) * k / n)
            y = round(ay + (by - ay) * k / n)
            if (x, y) not in pts and g[y][x] in "nm":
                g[y][x] = "e"
    for x, y, s in stars:
        g[y][x] = "S"
        if s == 2:
            for dx, dy in N4:
                if g[y + dy][x + dx] in "nme":
                    g[y + dy][x + dx] = "h"
    if name == "lighthouse":
        for x, y in ((9, 3), (10, 3), (11, 2), (12, 2)):
            g[y][x] = "b"
    keys = dict(R="gold.4", Q="gold.3", T="gold.2", n="ink.2", m="cyan.0", e="cyan.2", S="holy.2", h="cyan.4",
                b="holy.1")
    return rows_of(g), keys, "Constellation board crest. " + note


# ============================================================================================== ranks
def rank(state):
    g = canvas()
    for y in range(2, 14):
        for x in range(2, 14):
            if (x in (2, 13)) and (y in (2, 13)):
                continue
            g[y][x] = "F"
    for y in range(2, 14):
        for x in range(2, 14):
            if g[y][x] != "F":
                continue
            top = y == 2 or x == 2 or g[y - 1][x] == "." or g[y][x - 1] == "."
            bot = y == 13 or x == 13 or g[y + 1][x] == "." or g[y][x + 1] == "."
            if top:
                g[y][x] = "L"
            elif bot:
                g[y][x] = "D"
    if state == "reached":
        keys = dict(L="xp.3", F="xp.2", D="xp.1")
    elif state == "current":
        keys = dict(L="xp.2", F="xp.0", D="xp.0", S="xp.3", s="holy.2", Z="xp.2")
        m = mask(star_poly(8.0, 8.0, 4, 5.0, 1.8))
        for (x, y) in m:
            g[y][x] = "S"
        for (x, y) in edge_of(m):
            if (x + y) > 16:
                g[y][x] = "Z"
        g[7][7] = "s"
    else:
        # recessed: shadow along the top-left inside edge, light along the bottom-right
        keys = dict(L="ash.0", F="ash.1", D="ash.2")
    return rows_of(g), keys


# ======================================================================================= hand drawn
def drawn():
    """(id, rows, keys, note[, noline])"""
    out = []

    def add(mid, rows, keys, note, noline=""):
        out.append((mid, pad(rows), keys, note, noline))

    # ------------------------------------------------------------------ achievement categories / topics
    g = canvas()
    put(g, 7, 0, ["dk", "..", ])
    put(g, 6, 0, [".dd.", "d..d"])
    disc(g, 8.0, 9.0, 6.6, ("G", "g", "D"), ("P", "p"), rim_w=1.3)
    put(g, 7, 4, ["A", "A", "a"])
    put(g, 7, 7, ["zz"])
    put(g, 7, 9, ["SW", "S", "s"])
    put(g, 8, 4, ["a", "a", "a"])
    put(g, 3, 8, ["q"])
    put(g, 12, 8, ["q"])
    put(g, 7, 13, ["q"])
    add("achievement/compass", rows_of(g), dict(GOLD, P="parch.5", p="parch.4", q="parch.2", A="hp.2", a="hp.1",
                                               W="steel.3", S="steel.2", s="steel.1", z="ink.3"),
        "Exploration: a brass pocket compass with a parchment face, red north needle and steel south needle.")

    add("achievement/rising", [
        ".........HXXXXX.",
        ".........HXXXXY.",
        "..........HXXYY.",
        ".........HXY.XY.",
        "........HXY..XY.",
        ".......HXY...XY.",
        "......HXY.......",
        ".....HXY........",
        "....HXY.....gGg.",
        "...HXY......dgd.",
        "..HXY...gGg.dgD.",
        "........dgd.dgD.",
        "...gGg..dgD.dgD.",
        "...dgD..dgD.dgD.",
        "...DDD..DDD.DDD.",
    ], dict(H="xp.3", X="xp.2", Y="xp.1", G="gold.5", g="gold.4", d="gold.3", D="gold.2"),
        "Progression: a green arrow climbing up and to the right over three rising gold steps.")

    add("achievement/pickaxe", [
        ".....WWWW.......",
        "...WWSSSSWW.....",
        "..WSs....sSW....",
        ".WS.......sSs...",
        ".S....uv...sS...",
        ".s...uv.....s...",
        "....uv..........",
        "...uv...........",
        "..uv............",
        ".uv.............",
        "tv..............",
    ][:0] or [
        "....WWWWW.......",
        "..WWSSSSSWW.....",
        ".WSS.....sSS....",
        "WS.......wsSs...",
        "S.......wv..sS..",
        "s......wv....s..",
        ".......wv.......",
        "......wv........",
        ".....wv.........",
        "....wv..........",
        "...wv...........",
        "..wv............",
        ".wv.............",
        ".u..............",
    ], dict(STEEL, w="wood.3", v="wood.2", u="wood.1"),
        "Professions / mining: an iron pickaxe, curved head over a diagonal ash-wood haft.")

    add("achievement/hands", [
        "",
        "",
        "",
        "",
        ".......hHHh.....",
        ".....hHHHHHHh...",
        "CCCgHHhHHHHHHgAA",
        "CCCgHHHhHhHhHgAA",
        "CCCgHHHHhHhHhgAa",
        "CcCgHHHHHHHHhgAa",
        "cccghHHHHHHhhgaa",
        "......hhhhhh....",
    ], dict(h="skin_b.1", H="skin_b.2", C="dye_indigo.2", c="dye_indigo.1", A="hp.2", a="hp.1", g="gold.4"),
        "Social / friends: a handshake - an indigo sleeve and a red sleeve, gold cuffs, the hands clasped.")

    add("achievement/rift_gate", [
        "....aAAAAAa.....",
        "...aAccccccAa...",
        "..aAcvvVvvcAa...",
        "..AcvVEEVvvcA...",
        ".aAcvEeeEVvcAa..",
        ".aAvVEeEEVvvAa..",
        ".aAvVeEeEVvvAa..",
        ".aAcvEEeEvvcAa..",
        ".aAcvVEEVvvcAa..",
        ".aAccvvVvvccAa..",
        ".aAcccvvvcccAa..",
        ".aAcccccccccAa..",
        "aAAAAAAAAAAAAAa.",
        "zzzzzzzzzzzzzzz.",
    ], dict(A="ash.3", a="ash.2", z="ash.1", c="ink.2", v="vio.2", V="vio.3", E="vio.4", e="vio.5"),
        "Rifts: a stone archway, a violet rift swirling inside it.")

    add("achievement/closed_eye", [
        "",
        "",
        "",
        "....LLLLLLLL....",
        "..LL........LL..",
        "",
        "PP............PP",
        ".PPP........PPP.",
        "..pPPPPPPPPPPp..",
        "...pppppppppp...",
        "...q..q..q..q...",
        "..q...q..q...q..",
    ], dict(P="vio.4", p="vio.3", q="vio.3", L="vio.2"),
        "Secret: a closed eye - a heavy violet lid curve with lashes hanging below, the brow above.")

    # skulls
    skull = [
        "",
        "....pPPPPPp.....",
        "...pPPPPPPPq....",
        "..pPPPPPPPPPq...",
        "..pPPPPPPPPPq...",
        "..pPzzPPPzzPq...",
        "..pPzzPPPzzpq...",
        "..qPPPPzPPPpq...",
        "...qpPPzPPpq....",
        "....qPPPPPq.....",
        "....qPqPqPq.....",
        ".....q.q.q......",
    ]
    bone = dict(P="parch.5", p="parch.4", q="parch.3", z="ink.2")
    add("achievement/death", [r.replace("PPPPPPPPPq", "PPPPPkPPPq") for r in skull[:3]] + [
        "..pPPPPkPPPPq...",
        "..pPPPPPkPPPq...",
        "..pPzzPkPzzPq...",
        "..pPzzPPkzzpq...",
        "..qPPPPzPPPpq...",
        "...qpPPzPPpq....",
        "....qPPPPPq.....",
        "....qPqPqPq.....",
        ".....q.q.q......",
    ], dict(bone, k="ink.3"),
        "Death: a bone-white skull split by a crack from crown to eye.")
    horn = ["", ".h.........h...."]
    add("achievement/boss", [
        "Hh..........hH..",
        "Hh..pPPPPPp..hH.",
        ".Hhppppppppqqh..",
    ][:0] or [
        "h...........h...",
        "Hh.........hH...",
        "Hhh.pPPPPPphhH..",
        ".HhpPPPPPPPqhH..",
        "..hpPPPPPPPPq...",
        "..pPPPPPPPPPq...",
        "..pPzzPPPzzPq...",
        "..pPzEPPPzEpq...",
        "..qPPPPzPPPpq...",
        "...qpPPzPPpq....",
        "....qPPPPPq.....",
        "....qPqPqPq.....",
        ".....q.q.q......",
    ], dict(bone, H="ash.4", h="ash.3", E="hp.2"),
        "Boss: a horned skull, grey ram horns curling from the temples, red sparks in the eye sockets.")
    add("achievement/world_boss", [
        "...G..G..G......",
        "..GgGGgGGgG.....",
        "..gEgdgCgdg.....",
        "..dddddddddD....",
        "..pPPPPPPPPPq...",
        "..pPPPPPPPPPq...",
        "..pPzzPPPzzPq...",
        "..pPzzPPPzzpq...",
        "..qPPPPzPPPpq...",
        "...qpPPzPPpq....",
        "....qPPPPPq.....",
        "....qPqPqPq.....",
        ".....q.q.q......",
    ], dict(bone, **GOLD, E="hp.2", C="cyan.4"),
        "World boss: a skull wearing a gold crown set with a red and a cyan stone.")

    add("achievement/anvil", [
        "",
        "",
        ".........w......",
        "........wvu.....",
        ".......wvu......",
        "......SWu.......",
        ".....WWSs.......",
        "......Ss........",
        "WWWWWWWWWWWWW...",
        "SSSSSSSSSSSSs...",
        ".sSSSSSSSSss....",
        "...SSSSSSs......",
        "...SSSSSSs......",
        "..SSSSSSSSs.....",
        "..zzzzzzzzz.....",
    ][:0] or [
        "",
        "",
        "..........u.....",
        ".........vu.....",
        "....WWSs.vu.....",
        "...WSSSSvu......",
        "....Ss.vu.......",
        ".......u........",
        "WWWWWWWWWWWWWW..",
        ".SSSSSSSSSSSSs..",
        "..sSSSSSSSSss...",
        "....SSSSSSs.....",
        "....SSSSSSs.....",
        "...SSSSSSSSs....",
        "...zzzzzzzzz....",
    ], dict(STEEL, v="wood.3", u="wood.2"),
        "Forge / smithing: a steel anvil with a hammer resting on it.")

    add("achievement/talk", [
        "",
        "..PPPPPPPPPPP...",
        ".PPPPPPPPPPPPp..",
        ".PPPPPPPPPPPPp..",
        ".PPzPPzPPzPPPp..",
        ".PPPPPPPPPPPPp..",
        ".PPPPPPPPPPPPp..",
        "..pppPPpppppp...",
        "....pPp.........",
        "....pp..........",
        "....p...........",
    ][:0] or [
        "",
        "...PPPPPPPPP....",
        "..PPPPPPPPPPp...",
        ".PPPPPPPPPPPPp..",
        ".PPzzPzzPzzPPp..",
        ".PPPPPPPPPPPPp..",
        "..PPPPPPPPPPp...",
        "...ppPPpppppp...",
        "....pPp.........",
        "....pp..........",
        "....p...........",
    ], dict(P="parch.5", p="parch.3", z="ink.3"),
        "Talk: a parchment speech bubble with three dots.")

    # three companions shoulder to shoulder: the middle one a head taller and in front, the two beside half a step
    # back. Heads stand apart (2 px of outline between them) so the trio never merges into one blob at 1x; three
    # skin tones, three hair colours, red / green / blue tabards.
    add("achievement/party", [
        "",
        "......HHHh......",
        ".....HFFFfh.....",
        ".OOo.HkFkfh.YYy.",
        ".Jkj..FFFf..Lkl.",
        ".JJj...ff...LLl.",
        "..j.CCCCCCCc.l..",
        "AAAaCCCGGCCcBBBb",
        "AAAaCCCGGCCcBBBb",
        "AaAaCCCCCCCcBbBb",
        "AAAaCCCCCCCcBBBb",
        "aaaacCCCCCCcbbbb",
        "....cccccccc....",
    ], dict(F="skin_a.3", f="skin_a.2", J="skin_d.2", j="skin_d.1", L="skin_b.3", l="skin_b.2", k="ink.1",
            H="hair_auburn.3", h="hair_auburn.2", O="hair_dark.3", o="hair_dark.2", Y="hair_blond.3",
            y="hair_blond.2", A="hp.2", a="hp.1", B="mp.2", b="mp.1", C="xp.2", c="xp.1", G="gold.4"),
        "Party: three companions shoulder to shoulder, the middle one in front, in red, green and blue tabards.")

    lw = canvas()
    for k in range(12):
        ang = math.radians(118 + k * 11)
        for side in (-1, 1):
            x = 8.0 + side * 6.2 * -math.cos(ang) - (0 if side > 0 else 1)
            y = 8.0 + 6.2 * -math.sin(ang) * -1
            xi, yi = int(round(x - 0.5)), int(round(y - 0.5))
            if 0 <= xi < 16 and 0 <= yi < 16:
                lw[yi][xi] = "L"
                ox = xi - side if k % 2 == 0 else xi + side
                if 0 <= ox < 16 and lw[yi][ox] == "." and k < 10:
                    lw[yi][ox] = "l"
    for (x, y) in mask(star_poly(8.0, 7.4, 5, 4.6, 1.9)):
        lw[y][x] = "g"
    shade(lw, {(x, y) for y in range(16) for x in range(16) if lw[y][x] == "g"}, 8.0, 7.4, "G", "g", "d")
    put(lw, 6, 13, ["AaaA"])
    add("achievement/points", rows_of(lw), dict(L="xp.1", l="xp.2", G="gold.5", g="gold.4", d="gold.3",
                                               A="hp.2", a="hp.1"),
        "Achievement points: a gold star inside a green laurel wreath tied with a red ribbon.")

    add("achievement/guild", [
        ".w..............",
        ".wGGGGGGGGGGG...",
        ".wCCCCCCCCCCCc..",
        ".wCCCCgGgCCCCc..",
        ".wCCCgGGGgCCCc..",
        ".wCCCgGgGgCCCc..",
        ".wCCCCgGgCCCCc..",
        ".wCCCCCgCCCCCc..",
        ".wCCCCCCCCCCCc..",
        ".wCCCCC.CCCCCc..",
        ".wCCCC...CCCCc..",
        ".wccc.....ccc...",
        ".w..............",
        ".v..............",
        ".v..............",
    ], dict(w="wood.3", v="wood.2", C="dye_indigo.2", c="dye_indigo.1", G="gold.5", g="gold.3"),
        "Guild: an indigo swallow-tail banner on a pole, a gold sun boss sewn at its centre.")

    add("achievement/skill", [
        "",
        "",
        "....hhhhhhh.....",
        "...hPPPhPPPh....",
        "..hPPcPhPCPPh...",
        "..hPcCPhPcCPh...",
        "..hPPcPhPCcPh...",
        "..hPPPPhPPPPh...",
        "..hPqqPhPqqPh...",
        "..hPPPPhPPPPh...",
        "..hhhhhhhhhhh...",
        "...uuuuuuuuu....",
    ][:0] or [
        ".......c........",
        "...c..cCc..c....",
        ".......c........",
        "..PPPPPrPPPPP...",
        ".hPPCPPrPPCPPh..",
        ".hPCcCPrPCcCPh..",
        ".hPPCPPrPPCPPh..",
        ".hPPPPPrPPPPPh..",
        ".hPqqqPrPqqqPh..",
        ".hPPPPPrPPPPPh..",
        ".hPqqPPrPqqPPh..",
        ".hhhhhhrhhhhhh..",
        "..uuuuuuuuuuu...",
    ], dict(P="parch.5", q="parch.3", r="parch.2", h="leather.2", u="leather.1", C="cyan.4", c="cyan.5"),
        "Skills: an open spellbook, a cyan rune glowing on each page and sparks rising from the spine.")

    # ----------------------------------------------------------------------------------- medals (misc)
    lk = canvas()
    ring(lk, 8.0, 9.0, 5.6, "A", w=0.6, dash=16)
    put(lk, 0, 0, [".....a....a.....", "......a..a......", ".......aa......."])
    add("achievement/locked", rows_of(lk), dict(A="ash.3", a="ash.2"),
        "Locked achievement: an empty medal seat - a dotted circle under a faint ribbon line.", noline="Aa")

    sc = canvas()
    put(sc, 0, 0, RIBBON)
    disc(sc, 8.0, 9.6, 5.3, ("L", "M", "N"), ("M", "M"), rim_w=1.2, inner_hi="L")
    put(sc, 5, 6, ["..GGG..", ".G...G.", ".G...G.", "GgggggD", "GgdzdgD", "GggzggD", "DDDDDDD"][:0] or
        ["..ggg..", ".g...d.", ".g...d."])
    put(sc, 4, 9, ["GgggggD", "GgdzdgD", "GggzggD", "DDDDDDD"])
    add("achievement/secret", rows_of(sc), dict(L="ash.4", M="ash.3", N="ash.2", a="ash.3", b="ash.2",
                                                G="gold.5", g="gold.4", d="gold.3", D="gold.2", z="ink.1"),
        "Secret achievement: a grey medal with a gold padlock hung across its face.")

    # ------------------------------------------------------------------------------------------- codex
    ledger = canvas()
    put(ledger, 0, 0, pad([
        "",
        "...SHHHHHHHHS...",
        "..NHLLLLLLLLLp..",
        "..NHLLLLLLLLLp..",
        "..NHLLLLLLLLLp..",
        "..NHLLLLLLLLLp..",
        "..NHLLLLLLLLLp..",
        "..NHLLLLLLLLLp..",
        "..NHLLLLLLLLLp..",
        "..NHLLLLLLLLLp..",
        "..NHLLLLLLLLLp..",
        "..NHLLLLLLLLLp..",
        "..NSMMMMMMMMSp..",
        "....qqqqqqqqqq..",
    ]))
    for k in range(3):
        for t in range(6):
            x, y = 8 + 2 * k - t, 3 + t + k
            if ledger[y][x] == "L":
                ledger[y][x] = "c"
                if ledger[y][x + 1] == "L":
                    ledger[y][x + 1] = "M"
    add("codex/tab_monsters", rows_of(ledger),
        dict(H="dye_moss.3", L="dye_moss.2", M="dye_moss.1", N="dye_moss.0", S="steel.3", p="parch.4",
             q="parch.3", c="parch.4"),
        "Codex tab - monsters: a moss-green hunter's ledger raked by three claw marks, steel corners.")

    add("codex/tab_items", [
        "",
        "...vwwwwwwwwv...",
        "..uvvvvvvvvvvu..",
        "..uvWuuuuuuWvu..",
        "..uvvvvvvvvvvu..",
        "..uuuuuuuuuuuu..",
        "..dGgGcGgGgGgd..",
        ".kdgGgdgGgdgGdk.",
        ".uwwwwwWSwwwwwu.",
        ".uvvvvvSzvvvvvu.",
        ".uvvvvvvvvvvvvu.",
        ".uWvvvvvvvvvvWu.",
        ".uvvvvvvvvvvvvu.",
        ".tttttttttttttt.",
    ], dict(WOOD, **GOLD, W="steel.3", S="steel.2", z="steel.0", c="cyan.4"),
        "Codex tab - items: an open treasure chest heaped with gold, a cyan gem among the coins.")

    mp = canvas()
    for x in range(1, 15):
        top, bot = (4, 13) if (x < 6 or x > 10) else (3, 12)
        for y in range(top, bot + 1):
            mp[y][x] = "P" if (x < 6 or x > 10) else "q"
            if x in (5, 11) and y > top:
                mp[y][x] = "p" if x == 5 else "r"
    for x, y in ((2, 11), (3, 10), (4, 10), (6, 9), (7, 8), (9, 8), (10, 7), (12, 6)):
        mp[y][x] = "A"
    put(mp, 11, 0, [".AA", "AAa", "aaa", ".W.", ".s."])
    for x, y in ((3, 6), (8, 5), (4, 7)):
        mp[y][x] = "x"
    add("codex/tab_places", rows_of(mp), dict(PARCH, A="hp.2", a="hp.1", W="steel.3", s="steel.1",
                                              x="xp.1"),
        "Codex tab - places: a folded three-panel map with a dashed red route and a red-headed pin.")

    lore = [
        "",
        "...cHHHHHHHHh...",
        "..ccHHHHqHHHHp..",
        "..ccHHHHqHHHHp..",
        "..ccHHHrqrHHHp..",
        "..ccqqqqbqqqqq..",
        "..ccHHHrqrHHHp..",
        "..ccHHHHqHHHHp..",
        "..ccHHHHqHHHHp..",
        "..ccHHHHqHHHHp..",
        "..ccHHHHqHHHHp..",
        "..ccMMMMqMMMMp..",
        "...ccccccccccp..",
        "....pppppppppp..",
    ]
    add("codex/tab_lore", lore, dict(H="dye_slate.2", h="dye_slate.3", M="dye_slate.1", c="dye_slate.0",
                                     q="leather.3", r="leather.2", b="leather.1", p="parch.4"),
        "Codex tab - lore: an old slate-blue book tied crosswise with twine, the knot on the front.")

    add("codex/unknown", [
        "",
        "...PPPPPPPPp....",
        "...PPPPPPPPPp...",
        "...PPPaaaPPPp...",
        "...PPaPPPaPPp...",
        "...PPPPPPaPPp...",
        "...PPPPPaPPPp...",
        "...PPPPaPPPPp...",
        "...PPPPaPPPPp...",
        "...PPPPPPPPPp...",
        "...PPPPaPPPPp...",
        "...PPPPPPPPpp...",
        "...ppppppppp....",
    ], dict(P="ash.4", p="ash.3", a="ash.1"),
        "Codex - unknown entry: a blank grey note with a question mark on it.")

    add("codex/lore_history", [
        "",
        ".......kk.......",
        "......dGGd......",
        ".....dGgggd.....",
        "....dGgzggDd....",
        "....dGggzgDd....",
        "....dGgzggDd....",
        "....GggzgggD....",
        "...dGgggzggDd...",
        "..dGggggzgggDd..",
        "..ddddddddddDD..",
        "......kDk.......",
    ], dict(GOLD, z="ink.2"),
        "Lore - history: a gold bell with a dark crack running down from its shoulder.")

    add("codex/lore_places", [
        "",
        ".......wv.......",
        "..PPPPPPPPPP....",
        "..PqqqqqqqqqP...",
        "..PPPPPPPPPPp...",
        ".......wv.......",
        "....PPPPPPPPPP..",
        "...PqqqqqqqqqP..",
        "...pPPPPPPPPPP..",
        ".......wv.......",
        ".......wv.......",
        ".......wv.......",
        "......uwvu......",
        ".....xxxxxx.....",
    ], dict(P="wood.3", p="wood.2", q="wood.1", w="wood.2", v="wood.1", u="wood.0", x="xp.1"),
        "Lore - places: a wooden signpost with two arrow boards pointing opposite ways.")

    add("codex/lore_people", [
        "",
        "....ddddddd.....",
        "...dPPPPPPPd....",
        "..dPPPaaPPPPd...",
        "..dPPaaaaPPPd...",
        "..dPPaaaaPPPd...",
        "..dPPPaaPPPPd...",
        "..dPPaaaaaPPd...",
        "..dPaaaaaaaPd...",
        "..dPaaaaaaaPd...",
        "...dPPPPPPPd....",
        "....ddddddd.....",
    ], dict(P="parch.4", d="gold.3", a="ink.4"),
        "Lore - people: a gold-rimmed cameo with a dark head-and-shoulders silhouette.")

    add("codex/lore_factions", [
        "",
        ".w..............",
        ".wAAAAAAAAAa....",
        ".wAAAAGAAAAa....",
        ".wAAAGgGAAAa....",
        ".wAAAAGAAAAa....",
        ".wAAAAAAAAAAa...",
        ".waaaaaaaaaaa...",
        ".w..............",
        ".w..............",
        ".v..............",
        ".v..............",
        ".v..............",
    ][:0] or [
        "",
        ".G..............",
        ".wAAAAAAAAAAa...",
        ".wAAAAAAAAAAAa..",
        ".wAAAAGgAAAAAa..",
        ".wAAAGGgdAAAa...",
        ".wAAAAgdAAAAa...",
        ".wAAAAAAAAAAAa..",
        ".waaaaaaaaaaaa..",
        ".w..............",
        ".w..............",
        ".v..............",
        ".v..............",
        ".u..............",
    ], dict(w="wood.3", v="wood.2", u="wood.1", A="hp.2", a="hp.1", G="gold.5", g="gold.4", d="gold.3"),
        "Lore - factions: a red pennant on a pole with a gold boss, the fly end cut into a notch.")

    add("codex/lore_rumors", [
        "",
        "........PPPPPPP.",
        ".......PPPPPPPPp",
        "..hhh..PzPzPzPPp",
        ".hHHHh.PPPPPPPPp",
        "hHhhHHh.ppPPppp.",
        "hHh.hHh...Pp....",
        "hHHh.Hh...p.....",
        ".hhh.Hh.........",
        "....hHh.........",
        "...hHh..........",
        "..hHh...........",
        "..hh............",
    ], dict(h="skin_b.1", H="skin_b.2", P="parch.5", p="parch.3", z="ink.3"),
        "Lore - rumours: an ear listening, a small speech bubble with dots beside it.")

    # --------------------------------------------------------------------------------------- titles
    tag = [
        "",
        "",
        "",
        "...PPPPPPPPPPP..",
        "..PPPPPPPPPPPPp.",
        ".PP.PPqqqqqqPPp.",
        ".PP.PPPPPPPPPPp.",
        ".PPPPPqqqqPPPPp.",
        "..PPPPPPPPPPPPp.",
        "...pppppppppppp.",
    ]
    add("title/owned", [r for r in tag[:3]] + [
        "...PPPPPPPPPPP..",
        "..PPPPPPPPPPPPp.",
        ".PP.PPqqqqqqPPp.",
        ".PP.PPPPPPPPPPp.",
        ".PPPPPqqqqPPPPp.",
        "..PPPPPPPPPPPPp.",
        "...pppppppppppp.",
    ], dict(P="parch.5", p="parch.3", q="parch.2"),
        "Title owned: a parchment name tag with a punched hole, two lines of lettering.")
    add("title/worn", [
        "",
        "",
        "",
        "...gGGGGGGGGGg..",
        "..gPPPPPPPPPPPd.",
        ".gP.PPqqqqqqPPd.",
        ".gP.PPPPPPPPPPd.",
        ".gPPPPPqqqqPPPd.",
        "..dPPPPPPPPPPd..",
        "...ddddAAdddd...",
        ".......AaA......",
        "......Aa.aA.....",
        "......a...a.....",
    ], dict(P="parch.5", q="parch.2", g="gold.5", G="gold.4", d="gold.3", A="hp.2", a="hp.1"),
        "Title worn: the name tag framed in gold with a red ribbon knotted below.")
    add("title/locked", [
        "",
        "",
        "",
        "...AAAAAAAAAAA..",
        "..A...........A.",
        ".A..A.........A.",
        ".A..A.........A.",
        ".A............A.",
        "..A...........A.",
        "...AAAAAAAAAAA..",
    ], dict(A="ash.3"),
        "Title locked: only the outline of an empty name tag.", noline="A")
    add("title/exchange", [
        "",
        "",
        "...PPPPPPPPPPP..",
        "..PPPPPPPPPPPPp.",
        ".PP.PPqqqqqqPPp.",
        ".PP.PPPPPPPPPPp.",
        ".PPPPPqqqqPPPPp.",
        "..PPPPPPPPPPPPp.",
        "...ppppppppkppp.",
        "...........k....",
        "..........gGg...",
        ".........gGddD..",
        ".........gdGdD..",
        ".........gddDD..",
        "..........DDD...",
    ], dict(P="parch.5", p="parch.3", q="parch.2", G="gold.5", g="gold.4", d="gold.3", D="gold.2",
            k="gold.2"),
        "Title for exchange: the name tag with a small gold token coin hanging from a cord.")
    add("title/tab_all", [
        "......PPPPPPPP..",
        ".....PPPPPPPPPp.",
        ".....PPqqqqPPPp.",
        "...QQQQQQQQPPPp.",
        "..QQQQQQQQQQpp..",
        "..Q.QQrrrrQQq...",
        "PPPPPPPPPQQQq...",
        "PPPPPPPPPPQq....",
        "P.PPqqqqPPPq....",
        "P.PPPPPPPPPp....",
        "PPPPqqqPPPPp....",
        ".PPPPPPPPPPp....",
        "..pppppppppp....",
    ], dict(P="parch.5", p="parch.3", q="parch.2", Q="parch.4", r="parch.2"),
        "Title tab - all: three name tags fanned in a bundle.")

    add("season/reward_item", [
        "",
        "....AA...AA.....",
        "...A..A.A..A....",
        "....AAaAaAA.....",
        "..vvvvvAavvvvv..",
        ".vwwwwwAawwwwwu.",
        ".vwwwwwAawwwwwu.",
        ".AAAAAAAaAAAAAa.",
        ".aaaaaaAaaaaaaa.",
        ".vwwwwwAawwwwwu.",
        ".vwwwwwAawwwwwu.",
        ".vwwwwwAawwwwwu.",
        ".uuuuuuaauuuuuu.",
    ], dict(w="parch.3", v="parch.4", u="parch.2", A="hp.2", a="hp.1"),
        "Season reward - item: a brown-paper parcel tied with a red ribbon and bow.")

    # ------------------------------------------------------------------------------------ factions
    add("reputation/bellwardens", [
        ".WS.........WS..",
        "WSSs.......WSSs.",
        ".sSs.......sSs..",
        "...vu.kk..uv....",
        "....vdGGdvu.....",
        "....dGgggdu.....",
        "....dGzggDv.....",
        "...vdGgzgDdv....",
        "..vudGzgggDuv...",
        ".vu.GggzgggDuv..",
        "vu.dddddddDDD.v.",
        "u......kDk.....u",
    ], dict(GOLD, W="steel.3", S="steel.2", s="steel.1", v="wood.3", u="wood.2", z="ink.2"),
        "Bellwardens crest: two crossed bell hammers behind a cracked gold bell.")
    add("reputation/glass_consortium", [
        ".......G........",
        "......gGd.......",
        ".gGGGGGgGGGGGd..",
        ".d.....d.....d..",
        ".d.....d.....d..",
        "d.d....d....d.d.",
        "ccc....d....ccc.",
        "CeCc...d...CeCc.",
        "CCCc...d...CCCc.",
        ".cc...gGd...cc..",
        "......dgD.......",
        "....gGGGGGd.....",
        "....DDDDDDD.....",
    ], dict(GOLD, c="cyan.3", C="cyan.4", e="cyan.5"),
        "Glass Consortium crest: a gold balance whose two pans are round glass lenses.")
    add("reputation/wildbloom", [
        "...F.f..........",
        "..FfFfF.L.......",
        "...FyF.LlL......",
        "..f.FL..L.Y.....",
        "....xl.x.YyY....",
        ".....xlx..Y.....",
        "......ww.x......",
        "......AAx.......",
        "......Aw........",
        ".....wv.........",
        "....wv..........",
        "...wv...........",
        "..wv............",
        ".wv.............",
        ".u..............",
    ], dict(w="wood.3", v="wood.2", u="wood.1", x="xp.2", l="xp.1", F="mythic.3", f="mythic.2",
            y="lightning.1", L="mp.3", Y="lightning.1", A="hp.2"),
        "Wildbloom crest: a pilgrim's staff with a bunch of wildflowers tied on with a red cord.")
    return out


# ============================================================================================ assemble
ALIASES = {
    # topic icons that reuse an existing drawing of the same thing
    "achievement/category_combat": "item/misc/gui/market/tab_weapon",
    "achievement/combat": "item/misc/gui/market/tab_weapon",
    "achievement/category_exploration": "item/progression/achievement/compass",
    "achievement/exploration": "item/progression/achievement/compass",
    "achievement/category_progression": "item/progression/achievement/rising",
    "achievement/level": "item/progression/achievement/rising",
    "achievement/category_professions": "item/progression/achievement/pickaxe",
    "achievement/mining": "item/progression/achievement/pickaxe",
    "achievement/category_economy": "item/misc/currency/gold_medium",
    "achievement/category_social": "item/progression/achievement/hands",
    "achievement/friends": "item/progression/achievement/hands",
    "achievement/category_rifts": "item/progression/achievement/rift_gate",
    "achievement/rift": "item/progression/achievement/rift_gate",
    "achievement/category_collections": "item/misc/gui/quest/rewards",
    "achievement/items": "item/misc/gui/quest/rewards",
    "achievement/category_secret": "item/progression/achievement/closed_eye",
    "achievement/forge": "item/progression/achievement/anvil",
    "achievement/smithing": "item/misc/material/steel_ingot",
    "achievement/quest": "item/misc/gui/quest/main",
    "achievement/codex": "item/progression/codex/tab_monsters",
    "achievement/lore": "item/progression/codex/tab_lore",
    "achievement/bounty": "item/misc/currency/bounty_token_medium",
    "achievement/waystone": "item/misc/gui/waystone",
    "achievement/shop": "item/misc/gui/market/tab_other",
    "achievement/market": "item/misc/gui/market/tab_all",
    "achievement/paragon": "item/progression/constellation/rare_lit",
    "achievement/constellation": "item/progression/constellation/keystone_lit",
    "achievement/legendary": "item/weapon_b/icon/dawn_bell",
    "achievement/herbalism": "item/misc/material/cornflower_herb",
    "achievement/fishing": "item/misc/material/steel_fishing_rod",
    "achievement/woodcutting": "item/misc/material/young_log",
    "achievement/cooking": "item/misc/material/mushroom_hotpot",
    "achievement/alchemy": "item/misc/consumable/mana_potion_4",
    "achievement/jewelcrafting": "item/misc/gem/sapphire_6",
    "achievement/gem": "item/misc/gem/ruby_7",
    "achievement/shard": "item/misc/currency/shard_medium",
    "achievement/season": "item/misc/gui/quest/progress",
    "achievement/title": "item/progression/title/owned",
    "title/tab_achievement": "item/progression/achievement/gold",
    "title/tab_reputation": "item/progression/codex/lore_factions",
    "title/tab_season": "item/misc/gui/quest/progress",
    "title/tab_other": "item/progression/codex/tab_lore",
    "season/reward_gold": "item/misc/currency/gold_medium",
    "season/reward_bounty_token": "item/misc/currency/bounty_token_medium",
    "season/reward_title": "item/progression/title/owned",
}
# drawings that are only used through an alias keep a neutral id under achievement/
HELPER_IDS = {"achievement/compass", "achievement/rising", "achievement/pickaxe", "achievement/hands",
              "achievement/rift_gate", "achievement/closed_eye", "achievement/anvil"}


def all_icons():
    icons = []
    for metal in ("bronze", "silver", "gold"):
        icons.append(Icon("gui/achievement/" + metal, medal_rows(metal), medal(metal),
                          f"Achievement {metal} tier: a round {metal} medal with a tooled bell on a ribbon.",
                          raw=False))
    for kind in ("normal", "magic", "rare", "keystone"):
        for state in ("lit", "open", "dim"):
            rows, keys, noline = node(kind, state)
            icons.append(Icon(f"gui/constellation/{kind}_{state}", rows, keys,
                              f"Constellation node {kind} ({state}).", noline=noline))
    for state in LINK_STATES:
        icons.append(link_icon(state))
    rows, keys, noline = node("start", "lit")
    icons.append(Icon("gui/constellation/start_lit", rows, keys,
                      "Constellation start star: a small bell-shaped star in a soft cyan ring.", noline=noline))
    for name in BOARDS:
        rows, keys, note = board(name)
        icons.append(Icon(f"gui/constellation/board_{name}", rows, keys, note))
    for state in ("current", "reached", "locked"):
        rows, keys = rank(state)
        icons.append(Icon(f"gui/reputation/rank_{state}", rows, keys,
                          f"Reputation rank cell ({state}): bevelled square - bright star / filled green / "
                          "recessed grey."))
    for mid, rows, keys, note, noline in drawn():
        icons.append(Icon("gui/" + mid, rows, keys, note, noline=noline))
    # codex tabs: `_on` = the same drawing with a lit gold border
    for ic in [i for i in icons if i.id.startswith("gui/codex/tab_")]:
        on = Icon(ic.id + "_on", bright_rim(ic.pixels()), dict(ic.keys, Y="gold.4"), ic.note + " Selected: gold border.",
                  raw=True)
        icons.append(on)
    return icons


def write(icons):
    if SPRITES.exists():
        shutil.rmtree(SPRITES)
    for ic in icons:
        p = SPRITES / f"{ic.id[4:]}.yml"
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(ic.yaml().replace("misc_items.py (hand-drawn rows)", "progression_icons.py"),
                     encoding="utf-8")
    lines = [
        "# Progression menu icons (docs/modules/progression.md 7.3-7.6). Sprites: resourcepack/sprites/item/progression/",
        "# (authored with tools/pack/art/progression_icons.py). Topic icons that already exist elsewhere in the pack",
        "# point at that sprite so a topic looks the same everywhere.",
        "defaults: {type: generated}",
        "items:",
    ]
    link_lines, node_extra = link_decls()
    for ic in icons:
        if ic.id[4:] in HELPER_IDS or ic.id.startswith("gui/constellation/link_"):
            continue
        extra = ""
        if ic.id.startswith("gui/constellation/") and not ic.id.startswith("gui/constellation/board_"):
            extra = ", " + node_extra
        lines.append(f"  {ic.id}: {{texture: {{sprite: item/progression/{ic.id[4:]}}}{extra}}}")
    lines += link_lines
    write_link_models()
    for mid, sprite in ALIASES.items():
        lines.append(f"  gui/{mid}: {{texture: {{sprite: {sprite}}}}}")
    ITEMS.write_text("\n".join(lines) + "\n", encoding="utf-8")


def previews(icons):
    from PIL import Image
    from rpack.palette import Palette
    pal = Palette(ROOT / "resourcepack" / "palette.yml")
    PREVIEW.mkdir(parents=True, exist_ok=True)
    imgs = {ic.id: misc_items.render(ic, pal) for ic in icons}

    def load_sprite(path):
        import yaml
        d = yaml.safe_load((ROOT / "resourcepack" / "sprites" / f"{path}.yml").read_text())
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        keys = {str(kk): vv for kk, vv in d["keys"].items()}
        for y, r in enumerate(d["pixels"].splitlines()):
            for x, ch in enumerate(r):
                if ch != ".":
                    im.putpixel((x, y), pal.rgba(keys[ch]))
        return im
    for mid, sprite in ALIASES.items():
        sid = sprite.replace("item/progression/", "gui/")
        imgs["gui/" + mid] = imgs.get(sid) or load_sprite(sprite)
    k = 6
    WELL = (36, 29, 25, 255)
    groups = [("constellation", "gui/constellation/"), ("codex", "gui/codex/"), ("achievement", "gui/achievement/"),
              ("title_season_rep", ("gui/title/", "gui/season/", "gui/reputation/"))]
    for name, pre in groups:
        ids = sorted(i for i in imgs if i.startswith(pre) and i[4:] not in HELPER_IDS)
        cols = 8
        rows = (len(ids) + cols - 1) // cols
        S = Image.new("RGBA", (cols * (16 * k + 12) + 8, rows * (16 * k + 12) + 8), (20, 18, 20, 255))
        for n, iid in enumerate(ids):
            x, y = 8 + (n % cols) * (16 * k + 12), 8 + (n // cols) * (16 * k + 12)
            S.paste(WELL, (x - 2, y - 2, x + 16 * k + 2, y + 16 * k + 2))
            S.alpha_composite(imgs[iid].resize((16 * k, 16 * k), Image.NEAREST), (x, y))
        S.save(PREVIEW / f"{name}.png")
        (PREVIEW / f"{name}.txt").write_text("\n".join(ids) + "\n")
    print("previews ->", PREVIEW)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview", action="store_true")
    a = ap.parse_args()
    icons = all_icons()
    for ic in icons:
        ic.pixels()
    if not a.preview:
        write(icons)
        print(f"wrote {len(icons)} sprites, {len(ALIASES)} aliases -> {ITEMS.relative_to(ROOT)}")
    previews(icons)


if __name__ == "__main__":
    main()
