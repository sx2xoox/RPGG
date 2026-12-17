"""The waystone map (menu.bg.waystones): a parchment chart of the continent of Resona.

Hand-directed rather than random: the coastline is a sum of fixed sines over hand-placed ellipses, the
sea carries two cartographer's echo lines that follow the coast, and every region gets a hand-drawn ink
symbol group placed in the free cells between the waystone sockets (the sockets are item slots, so the
art lives in the gaps). Sockets are glass "lenses": a gold ring over the map with the chart showing
through two ramp steps darker, so the region under each waystone stays legible behind the item.

Region sockets (docs/ART.md 14.2): tundra north, Fallen Belfry sky island north-east, Hollow Deep crater
centre, Rustwood west, Glass Dunes east, Whispering Fields south-centre, Ashen Mire south-west,
Lumen Harbor south coast. Light from the top-left on every symbol.
"""
from __future__ import annotations

import math

import numpy as np

from .menu_kit import METAL, slot_xy

# land blobs in absolute GUI coordinates: (cx, cy, rx, ry)
CONTINENT = [(64, 60, 58, 40), (40, 84, 34, 22), (96, 88, 40, 18), (118, 70, 34, 18), (70, 34, 44, 18),
             (30, 52, 22, 26)]
ISLAND = [(143, 35, 13, 19)]

INK = "parch.0"
ECHO = "parch.2"
SEA, LAND, LAND_LIT = "parch.3", "parch.4", "parch.5"


def _blob_mask(blobs, w, h, x0, y0, wobble):
    yy, xx = np.mgrid[0:h, 0:w]
    X, Y = xx + x0, yy + y0
    field = np.full((h, w), -1e9)
    for cx, cy, rx, ry in blobs:
        ang = np.arctan2(Y - cy, X - cx)
        r = 1 + wobble * (0.07 * np.sin(5 * ang + cx * 0.1) + 0.045 * np.sin(9 * ang + cy * 0.3)
                          + 0.03 * np.sin(14 * ang + 1.3))
        val = 1 - np.sqrt(((X - cx) / (rx * r)) ** 2 + ((Y - cy) / (ry * r)) ** 2)
        field = np.maximum(field, val)
    return field > 0


def _clean(mask):
    """Removes single-pixel spurs and pinholes so the coastline is a clean 1 px stroke."""
    for _ in range(2):
        pad = np.pad(mask, 1)
        n = pad[:-2, 1:-1].astype(int) + pad[2:, 1:-1] + pad[1:-1, :-2] + pad[1:-1, 2:]
        mask = (mask & (n >= 2)) | (~mask & (n >= 3))
    return mask


def _grow(mask, n):
    for _ in range(n):
        g = np.pad(mask, 1)
        mask = mask | g[:-2, 1:-1] | g[2:, 1:-1] | g[1:-1, :-2] | g[1:-1, 2:]
    return mask


def _ring(mask):
    g = np.pad(mask, 1)
    return ~mask & (g[:-2, 1:-1] | g[2:, 1:-1] | g[1:-1, :-2] | g[1:-1, 2:])


# ------------------------------------------------------------------------------------- symbols
# o = map ink; other keys per symbol. Every symbol is drawn on land colour, lit from the top-left.
MOUNTAINS = [  # snow-capped double peak (Hushed Tundra): lit west faces, shaded east faces
    "....o........",
    "...o5o.......",
    "..o55do..o...",
    ".o555ddoo5o..",
    "o5555ddd55do.",
    "5555dddd5dddo",
]
CONIFERS = [  # three rust-leaved conifers (Rustwood)
    "..o.......o..",
    ".oRo..o..oRo.",
    ".oRq.oRo.oRq.",
    "oRrqooRqooRrq",
    ".ono.oRrq.ono",
    "..n.oRrrqo.n.",
    ".....oono....",
    "......n......",
]
DUNES = [  # two wind-carved dunes: lit windward slope, gold-shaded lee (Glass Dunes)
    "...ooo........",
    ".oo55do.......",
    "o555dddo..ooo.",
    "....ddddoo5ddo",
    "..........dddd",
]
GRASS = [  # wind-bent grass tufts (Whispering Fields)
    "g...g.g..",
    ".g.g..g.g",
    ".gg...gg.",
]
MIRE = [  # reeds standing in a dark pool (Ashen Mire)
    ".o.o.....",
    ".o.o..o..",
    "..o..o.o.",
    "..o...o..",
    "oppppppo.",
    ".oooooo..",
]
LIGHTHOUSE = [  # Lumen Harbor lighthouse, lamp lit cyan
    "..o..",
    ".oco.",
    "ooooo",
    ".o5o.",
    ".o4o.",
    ".o5o.",
    ".o4o.",
    "ooooo",
]
BELFRY = [  # the fallen bell tower on its sky island
    "...o...",
    "..o5o..",
    ".o5.4o.",
    ".oGgdo.",
    ".oGgdo.",
    "ooooooo",
]


def draw_map(p, x0, y0, x1, y1):
    p.parchment(x0, y0, x1, y1)
    ix0, iy0, ix1, iy1 = x0 + 2, y0 + 2, x1 - 2, y1 - 2
    w, h = ix1 - ix0 + 1, iy1 - iy0 + 1
    land = _clean(_blob_mask(CONTINENT, w, h, ix0, iy0, 1.0) | _blob_mask(ISLAND, w, h, ix0, iy0, 0.6))
    # keep a sea channel between the island and the continent
    yy, xx = np.mgrid[0:h, 0:w]
    channel = (np.abs((xx + ix0) - (126 + (yy + iy0 - 16) * 0.12)) < 2.2) & ((yy + iy0) < 56)
    land &= ~channel
    land = _clean(land)
    pad = np.pad(land, 1)
    coast = land & ~(pad[:-2, 1:-1] & pad[2:, 1:-1] & pad[1:-1, :-2] & pad[1:-1, 2:])
    # cartographer's echo lines: a solid line 2 px off the coast, a dashed one 4 px off
    echo1 = _ring(_grow(land, 1))
    echo2 = _ring(_grow(land, 3))
    for j in range(h):
        for i in range(w):
            X, Y = ix0 + i, iy0 + j
            if land[j, i]:
                p.px(X, Y, INK if coast[j, i] else LAND)
            elif echo1[j, i]:
                p.px(X, Y, ECHO)
            elif echo2[j, i] and (X + Y) % 4 != 0:
                p.px(X, Y, ECHO)
            else:
                p.px(X, Y, SEA)
    # lit edge on the land's top/left coast (light from the top-left)
    for j in range(1, h):
        for i in range(1, w):
            if land[j, i] and not coast[j, i] and (coast[j - 1, i] or coast[j, i - 1]):
                p.px(ix0 + i, iy0 + j, LAND_LIT)

    def sym(rows, x, y, keys):
        for jj, row in enumerate(rows):
            for ii, ch in enumerate(row):
                if ch != ".":
                    p.px(x + ii, y + jj, keys[ch])

    def cell(i, dx=0, dy=0):
        sx, sy = slot_xy(i)
        return sx + dx, sy + dy

    mk = {"o": INK, "5": LAND_LIT, "d": "parch.2"}
    # Hushed Tundra (north): peaks in the free cells beside and below its sockets (2, 3)
    for i, dx, dy in ((1, 2, 6), (11, 2, 4), (12, 3, 8), (4, 2, 6)):
        sym(MOUNTAINS, *cell(i, dx, dy), mk)
    # Rustwood (west): conifer stands around sockets 19, 28
    tk = {"o": INK, "R": "bronze.3", "r": "bronze.2", "q": "bronze.1", "n": "wood.1"}
    for i, dx, dy in ((9, 3, 5), (10, 3, 6), (18, 3, 5), (20, 3, 5)):
        sym(CONIFERS, *cell(i, dx, dy), tk)
    # Glass Dunes (east): around sockets 24, 33
    dk = {"o": INK, "5": LAND_LIT, "d": "gold.2"}
    for i, dx, dy in ((25, 2, 7), (34, 2, 5), (23, 2, 10)):
        sym(DUNES, *cell(i, dx, dy), dk)
    # Whispering Fields (south centre): around sockets 30, 31
    gk = {"g": "xp.1"}
    for i, dx, dy in ((29, 4, 5), (21, 5, 8), (39, 4, 7), (32, 5, 9)):
        sym(GRASS, *cell(i, dx, dy), gk)
    # Ashen Mire (south-west): reeds and pools around sockets 36, 37
    mrk = {"o": INK, "p": "ink.4"}
    for i, dx, dy in ((27, 4, 6), (38, 4, 6)):
        sym(MIRE, *cell(i, dx, dy), mrk)
    # Hollow Deep (centre): crater between sockets 13 and 22, in cell 14
    cx, cy = cell(14, 8, 9)
    for j in range(-6, 7):
        for i in range(-8, 9):
            d = math.hypot(i / 1.25, j)
            lit = (i + j) < 0
            if d <= 2.0:
                p.px(cx + i, cy + j, "parch.0")
            elif d <= 3.2:
                p.px(cx + i, cy + j, "parch.1" if lit else "parch.2")
            elif d <= 4.2:
                p.px(cx + i, cy + j, INK if not lit else "parch.2")
            elif d <= 5.2:
                p.px(cx + i, cy + j, LAND_LIT if lit else LAND)
            elif d <= 6.0 and (i + j) % 2 == 0 and not lit:
                p.px(cx + i, cy + j, "parch.2")
    # Lumen Harbor (south coast): lighthouse with a cyan beam out to sea, cell 42
    lx, ly = cell(42, 2, 2)
    sym(LIGHTHOUSE, lx, ly, {"o": INK, "5": LAND_LIT, "4": "hp.1", "c": "cyan.4"})
    for k in range(1, 7):
        p.px(lx + 4 + k, ly + 1 - k // 3, "cyan.3")
        if k > 2:
            p.px(lx + 4 + k, ly + 2 - k // 3, "cyan.2")
    # Fallen Belfry: broken bell tower on the sky island, cell 8
    sym(BELFRY, *cell(8, 6, 8), {"o": INK, "5": LAND_LIT, "4": "parch.2", "G": "gold.4", "g": "gold.3",
                                 "d": "gold.2"})
    # compass rose in the south-east sea (cell 44)
    cx, cy = cell(44, 9, 8)
    for k in range(-5, 6):
        p.px(cx + k, cy, INK if abs(k) > 1 else "hp.1")
        p.px(cx, cy + k, INK if abs(k) > 1 else "hp.1")
    for k in (-2, 2):
        p.px(cx + k, cy + k, INK)
        p.px(cx + k, cy - k, INK)
    p.px(cx, cy - 6, "hp.1")
    p.px(cx - 1, cy - 5, "hp.1")
    p.px(cx + 1, cy - 5, "hp.1")


def lens_socket(p, x, y, pal):
    """Waystone socket: gold ring over the chart; inside, the chart shows through two ramp steps
    darker (a glass lens), with a crescent of shade along the top-left inner rim."""
    cx = cy = 8.5
    ramp = METAL["gold"]
    for j in range(18):
        for i in range(18):
            d = math.hypot(i - cx, j - cy)
            X, Y = x + i, y + j
            if d > 9.2:
                continue
            if d > 8.2:
                p.px(X, Y, "ink.1")
                continue
            if d > 7.1:
                ang = math.atan2(j - cy, i - cx)
                lit = math.cos(ang + math.radians(135))
                p.px(X, Y, ramp[3] if lit > 0.55 else ramp[2] if lit > -0.2 else ramp[1] if lit > -0.75 else ramp[0])
                continue
            if d > 6.2:
                p.px(X, Y, "parch.0")
                continue
            ang = math.atan2(j - cy, i - cx)
            lit = math.cos(ang + math.radians(135))
            steps = 3 if (lit > 0.3 and d > 4.5) else 2
            name = pal.name_of(tuple(int(v) for v in p.a[Y, X][:3])) or "parch.2"
            ramp_name, _, idx = name.rpartition(".")
            k = max(0, int(idx) - steps)
            p.px(X, Y, f"{ramp_name}.{k}")
