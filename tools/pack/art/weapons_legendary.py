"""Legendary weapon designs (batch A) for the 3D voxel models - see weapons_a_3d.py.

Canvas frame: d = x - y along the weapon (grip bottom-left -> tip top-right), t = x + y across it.
40x40 px greatswords (20 units), 36x36 px bows (18 units). Light from the top-left: small t is lit.
"""
from __future__ import annotations

import math

from wpn_canvas import Canvas


def blade(c, d0, d1, t_lo, t_hi, taper, shade, axis=None):
    """Blade from d0 to d1 across t_lo..t_hi, narrowing to the axis over the last `taper` diagonals."""
    axis = (t_lo + t_hi) / 2 if axis is None else axis
    for y in range(c.h):
        for x in range(c.w):
            d, t = x - y, x + y
            if not d0 <= d <= d1:
                continue
            lo, hi = t_lo, t_hi
            if d > d1 - taper:
                f = (d1 - d) / taper
                lo = axis - (axis - t_lo) * f - 0.5
                hi = axis + (t_hi - axis) * f + 0.5
            if lo <= t <= hi:
                k = shade(d, t)
                if k:
                    c.set(x, y, k)


def region(c, pred, key):
    for y in range(c.h):
        for x in range(c.w):
            k = pred(x - y, x + y, x, y)
            if k:
                c.set(x, y, key if key else k)


def path(c, pts, key):
    for a, b in zip(pts, pts[1:]):
        c.line(a[0], a[1], b[0], b[1], key)


def dt(d, t):
    """(d, t) -> (x, y)."""
    return (d + t) // 2, (t - d) // 2


# =============================================================================== first_toll
FIRST_TOLL_KEYS = {
    "A": "physical.2", "B": "steel.3", "C": "steel.2", "D": "steel.1", "E": "steel.0",
    "r": "cyan.4", "R": "cyan.3", "y": "gold.4",
    "g": "gold.5", "h": "gold.4", "i": "gold.3", "j": "gold.2", "k": "gold.1", "K": "gold.0",
    "w": "leather.2", "W": "leather.1", "X": "leather.0",
    "c": "cyan.5", "n": "cyan.3", "N": "cyan.2",
}


def first_toll():
    """First Toll: a broad steel greatsword split by a gold-mended crack that still glows with the
    first note (cyan); the guard is a cracked gold bell, mouth toward the hand; gold-bell pommel gem."""
    c = Canvas(FIRST_TOLL_KEYS, 40, 40)

    def sh(d, t):
        if t <= 35:
            return "A"
        if t <= 38:
            return "B"
        if t == 39:
            return "C"
        if t <= 42:
            return "D"
        return "E"
    blade(c, -9, 35, 35, 43, 9, sh, axis=39)
    # gold-mended crack, jagged across the ridge, glowing core
    crack = [(-8, 39), (-4, 37), (0, 41), (4, 38), (8, 40), (12, 37), (15, 39), (18, 38)]
    pts = [dt(d, t) for d, t in crack]
    path(c, pts, "r")
    for (x, y) in pts[1:-1]:
        c.set(x + 1, y, "y")
    c.set(*dt(18, 38), "R")
    # the bell guard: crown at the blade root, flaring to a heavy lip toward the grip
    def bell(d, t, x, y):
        if not -17 <= d <= -9:
            return None
        half = 3 + (-9 - d) * 0.9
        if d <= -16:
            half = 11
        if abs(t - 39) > half:
            return None
        if d <= -16:                                  # lip
            return "h" if t < 36 else ("k" if t > 43 else "j")
        rel = (t - 39) / max(half, 1)
        if rel < -0.6:
            return "g"
        if rel < -0.1:
            return "h"
        if rel < 0.4:
            return "i"
        if rel < 0.8:
            return "j"
        return "k"
    region(c, bell, None)
    # the crack through the bell, from the lip upward
    path(c, [dt(-17, 41), dt(-14, 40), dt(-12, 42), dt(-10, 41)], "K")
    # grip: dark leather with gold ferrules
    region(c, lambda d, t, x, y: ("W" if (d % 4 == 0 or t >= 40) else "w") if -28 <= d <= -18 and 37 <= t <= 41 else None, None)
    region(c, lambda d, t, x, y: ("h" if t <= 38 else "k") if d in (-19, -18, -28, -27) and 36 <= t <= 42 else None, None)
    # pommel: little gold bell cradling a resonance gem
    def pommel(d, t, x, y):
        r = math.hypot((d + 32) * 0.7, (t - 39) * 0.7)
        if r > 4.2:
            return None
        if r < 1.8:
            return "c" if t < 39 else ("n" if t < 41 else "N")
        return "h" if t < 38 else ("i" if t < 41 else "k")
    region(c, pommel, None)
    return [c.outlined()]


def first_toll_depth(k):
    return {"A": 0.25, "E": 0.25, "B": 0.5, "D": 0.5, "C": 0.75, "r": 0.6, "R": 0.6, "y": 0.6,
            "g": 1.75, "h": 1.75, "i": 1.75, "j": 1.75, "k": 1.75, "K": 1.5,
            "w": 0.75, "W": 0.75, "X": 0.75, "c": 1.5, "n": 1.5, "N": 1.5}.get(k, 0.5)


# =============================================================================== frozen_vow
FROZEN_VOW_KEYS = {
    "A": "steel.3", "B": "steel.2", "C": "steel.1", "D": "steel.0", "E": "ink.2",
    "f": "cyan.5", "F": "frost.2", "G": "frost.1", "H": "frost.0", "J": "mp.0",
    "m": "steel.3", "M": "steel.2", "n": "steel.1",
    "w": "mp.1", "W": "mp.0", "u": "ui.3",
}


def frozen_vow():
    """Frozen Vow: the Hush knight-commander's cold steel greatsword, planted in the tundra until ice
    crystals grew through it: crystal clusters erupt from both edges and the fuller, icicles hang from
    the guard, a frozen seal crystal for a pommel."""
    c = Canvas(FROZEN_VOW_KEYS, 40, 40)

    def sh(d, t):
        if t <= 35:
            return "A"
        if t <= 37:
            return "B"
        if t <= 41:
            return "C"
        return "D"
    blade(c, -9, 34, 35, 43, 7, sh, axis=39)
    # frozen fuller: a vein of ice running up the middle
    region(c, lambda d, t, x, y: ("G" if t == 38 else "H") if -7 <= d <= 22 and 38 <= t <= 39 else None, None)

    # ice shards erupting from the lit (up-left) edge and the shadow (down-right) edge
    up = ["f...",
          ".fF.",
          ".FFG",
          "..GH"]
    up_small = ["f..",
                ".FG",
                ".GH"]
    down = ["FG..",
            "GGH.",
            ".GHJ",
            "..HJ"]
    down_small = ["FG.",
                  "GH.",
                  "..J"]
    for (d0, t0), stamp in (((4, 34), up), ((15, 34), up_small), ((25, 35), up_small)):
        x, y = dt(d0, t0)
        c.paint(stamp, x - 2, y - 2)
    for (d0, t0), stamp in (((-3, 43), down), ((10, 44), down), ((20, 43), down_small)):
        x, y = dt(d0, t0)
        c.paint(stamp, x - 1, y - 1)
    # frost-steel guard, swept toward the tip, with icicles hanging toward the hand
    region(c, lambda d, t, x, y: ("m" if t <= 33 else "M" if t <= 44 else "n")
           if -13 <= d <= -10 and 27 <= t <= 51 else None, None)
    for t0 in (29, 33, 45, 49):
        for i in range(3 if t0 in (33, 45) else 2):
            xx, yy = (-14 - i + t0) // 2, (t0 + 14 + i) // 2
            c.set(xx, yy, "F" if i == 0 else "G")
    # grip: blue leather, silver wire
    region(c, lambda d, t, x, y: ("W" if (d % 3 == 0 or t >= 40) else "w")
           if -27 <= d <= -14 and 37 <= t <= 41 else None, None)
    # the seal crystal pommel (a long rhombus)
    def pommel(d, t, x, y):
        if abs(t - 39) * 1.1 + abs(d + 31) * 0.9 > 5.5:
            return None
        return "f" if t < 38 and d > -31 else ("F" if t < 39 else ("G" if t < 41 else "H"))
    region(c, pommel, None)
    return [c.outlined()]


def frozen_vow_depth(k):
    return {"A": 0.25, "D": 0.25, "B": 0.5, "C": 0.5, "E": 0.25, "G": 0.75, "H": 0.7, "f": 1.0, "F": 1.0,
            "J": 0.75, "m": 1.5, "M": 1.5, "n": 1.5, "w": 0.75, "W": 0.75, "u": 0.75}.get(k, 0.5)


# =============================================================================== bellsplitter
BELLSPLITTER_KEYS = {
    "a": "bronze.3", "b": "bronze.2", "c": "bronze.1", "d": "bronze.0",
    "g": "gold.5", "h": "gold.4", "i": "gold.3", "j": "gold.2",
    "l": "holy.2", "L": "holy.1", "q": "holy.0",
    "m": "steel.1", "M": "steel.0", "n": "ink.3", "N": "ink.2",
    "w": "ink.4", "W": "ink.3", "r": "hp.1",
}


def bellsplitter():
    """Bellsplitter: forged from two shards of Velkar's great bell - the blade is split down its length
    and the last toll still leaks out of the seam as white-gold light; bell-metal shards ringed with
    engraved bands, a blackened iron guard and a clapper pommel."""
    c = Canvas(BELLSPLITTER_KEYS, 40, 40)

    # a cleaver-like shard of bell bronze: widening toward a broken, jagged top; the bell's rolled lip
    # runs along the lower edge; two engraved rings across; a zigzag crack leaks white-gold light
    jag = [0, 2, 3, 1, 0, 2, 4, 2, 1, 3, 0, 1, 3, 2, 0, 2]

    def shard(d, t, x, y):
        lo = 35 - (d + 8) * 0.12
        hi = 43 + (d + 8) * 0.09
        if not (-8 <= d and lo <= t <= hi):
            return None
        if d > 25 + jag[int(t) % len(jag)]:
            return None
        if t >= hi - 1:
            return "d"
        if t >= hi - 3:
            return "i" if t < hi - 2 else "j"          # rolled lip
        if d in (1, 2, 11, 12):
            return "d" if d in (1, 11) else "a"       # engraved ring + its lit bevel
        if t <= lo + 1:
            return "a"
        return "b" if t < (lo + hi) / 2 - 1 else "c"
    region(c, shard, None)
    crack = [(-6, 40), (-1, 38), (3, 41), (8, 37), (13, 40), (17, 36), (21, 39), (24, 36), (27, 38)]
    pts = [dt(d, t) for d, t in crack]
    for x, y in pts[1:]:
        pass
    path(c, [(x + 1, y + 1) for x, y in pts], "q")     # warm halo below the crack
    path(c, pts, "l")
    # blackened iron guard, heavy and squared
    region(c, lambda d, t, x, y: ("m" if t <= 34 else "M" if t <= 44 else "N")
           if -13 <= d <= -9 and 29 <= t <= 49 else None, None)
    region(c, lambda d, t, x, y: "h" if d == -11 and t in (31, 39, 47) else None, None)   # gold rivets
    region(c, lambda d, t, x, y: ("w" if (d % 4 == 0 or t >= 40) else "W") if -26 <= d <= -14 and 37 <= t <= 41 else None, None)
    # clapper pommel: gold-capped iron ball
    def pommel(d, t, x, y):
        r = math.hypot((d + 30) * 0.7, (t - 39) * 0.7)
        if r > 3.6:
            return None
        return "h" if t < 38 else ("i" if t < 40 else "j") if r > 2 else ("g" if t < 39 else "i")
    region(c, pommel, None)
    region(c, lambda d, t, x, y: ("m" if t <= 39 else "M") if -27 <= d <= -26 and 37 <= t <= 41 else None, None)
    return [c.outlined()]


def bellsplitter_depth(k):
    return {"a": 0.75, "b": 0.75, "c": 0.75, "d": 0.5, "i": 0.85, "h": 0.85, "j": 0.85,
            "l": 0.4, "L": 0.45, "q": 0.6, "m": 1.75, "M": 1.75, "N": 1.75, "g": 1.25,
            "w": 0.75, "W": 0.75}.get(k, 0.5)




# =============================================================================== bows (36 x 36)
# The stave is an arc around (BOW_C, BOW_C) bulging into the top-left corner like vanilla bow.png; the
# grip sits on the x = y diagonal, the string runs between the two tips, the drawn arrow lies on x = y
# with its head toward the top-left. limb(u, s, side): u = 0 at the grip .. 1 at a tip, s = signed
# distance from the stave's centre line (+ = outer, lit side), side = "top" | "left".
BOW_W = 36
BOW_C = 31
BOW_R = 27
BOW_NOCKS = [(20, 20), (22, 22), (24, 24)]      # string nock per pulling state
BOW_STRING_ENDS = ((30, 5), (5, 30))


def limb_frame(x, y, c=BOW_C, R=BOW_R):
    X, Y = x - c, y - c
    v = -(X + Y) / math.sqrt(2)          # toward the top-left
    w = (X - Y) / math.sqrt(2)           # toward the top-right (top limb) / bottom-left (left limb)
    if v <= 0:
        return None
    u = math.degrees(math.atan2(abs(w), v)) / 45.0
    return u, math.hypot(X, Y) - R, "top" if w > 0 else "left"


def stave36(c, half_width, key, u_max=1.0, R=BOW_R):
    """Fills the stave: half_width(u) in px, key(u, s, h, side) -> palette key or None."""
    for y in range(c.h):
        for x in range(c.w):
            f = limb_frame(x, y, R=R)
            if not f:
                continue
            u, s, side = f
            if u > u_max:
                continue
            h = half_width(u)
            if abs(s) <= h:
                k = key(u, s, h, side)
                if k:
                    c.set(x, y, k)


def at_limb(u, s=0.0, side="top", R=BOW_R):
    """Pixel at limb position u, offset s, on `side`."""
    a = math.radians(45 * u)
    v, w = (R + s) * math.cos(a), (R + s) * math.sin(a) * (1 if side == "top" else -1)
    X, Y = (w - v) / math.sqrt(2), (-v - w) / math.sqrt(2)
    return int(round(BOW_C + X)), int(round(BOW_C + Y))


def sym_paint(c, rows, x0, y0):
    """Paints a stamp on the top limb and its transpose (x <-> y) on the left limb."""
    for dy, row in enumerate(rows):
        for dx, ch in enumerate(row):
            if ch == ".":
                continue
            c.set(x0 + dx, y0 + dy, ch)
            c.set(y0 + dy, x0 + dx, ch)


def arrow36(c, n, length, keys):
    """Drawn arrow, nock at (n, n), head toward the top-left. keys: shaft, shaft_dark, fletch, fletch_dark,
    head, head_dark, nock."""
    sh, shd, fl, fld, hd, hdd, nk = keys
    t_nock, t_head = 2 * n, 2 * (n - length)
    for y in range(c.h):
        for x in range(c.w):
            d, t = x - y, x + y
            if not t_head <= t <= t_nock + 1:
                continue
            if t >= t_nock - 1:
                if d in (0, 1):
                    c.set(x, y, nk)
            elif t >= t_nock - 11:                       # fletching, widest at the back
                wdt = 1 + (t - (t_nock - 11)) / 4.0
                if d in (0, 1):
                    c.set(x, y, shd if d == 0 else sh)
                elif 1 < d <= 1 + wdt:
                    c.set(x, y, fl)
                elif -wdt <= d < 0:
                    c.set(x, y, fld)
            elif t >= t_head + 6:
                if d in (0, 1):
                    c.set(x, y, shd if d == 0 else sh)
            else:                                        # head, point at t_head
                wdt = (t - t_head) / 2.2
                if -wdt <= d - 0.5 <= wdt:
                    c.set(x, y, hd if d >= 1 else hdd)


def bow_states36(make, string_key, arrow_keys, arrow_len=17):
    """[base, pulling_0, pulling_1, pulling_2]: outlined stave + un-outlined string (+ arrow)."""
    out = []
    (ax, ay), (bx, by) = BOW_STRING_ENDS
    for state in range(4):
        o = make().outlined()
        if state == 0:
            o.line(ax, ay, bx, by, string_key)
        else:
            n = BOW_NOCKS[state - 1][0]
            o.line(ax, ay, n, n, string_key)
            o.line(n, n, bx, by, string_key)
            arrow36(o, n, arrow_len, arrow_keys)
        out.append(o)
    return out


def bow_depth(table, string_keys=("q",), arrow_keys=()):
    def depth(k):
        if k in string_keys:
            return 0.15
        if k in arrow_keys:
            return 0.25
        return table.get(k, 0.6)
    return depth


# --------------------------------------------------------------------------- whisper_of_wind
WHISPER_KEYS = {
    "A": "parch.5", "B": "parch.4", "C": "parch.3", "D": "parch.2", "H": "ink.4", "I": "parch.1",
    "g": "gold.5", "G": "gold.4", "j": "gold.3", "J": "gold.2",
    "r": "uncommon.3", "R": "uncommon.2", "s": "uncommon.1", "S": "uncommon.0",
    "f": "physical.2", "F": "physical.1", "e": "physical.0",
    "w": "leather.2", "W": "leather.1",
    "q": "parch.3",
    "a": "wood.3", "b": "wood.2", "x": "steel.3", "X": "steel.1", "n": "gold.4",
}
WHISPER_ARROW = ("a", "b", "f", "F", "x", "X", "n")


def whisper_of_wind():
    """Whisper of the Wind: made the day the field wind first taught people to sing - an ivory stave
    pierced like a flute (the string cries before the wind), gold-capped, tips curling like gusts with
    white feathers bound under them, a green ribbon knotted at the grip streaming in the wind."""
    def make():
        c = Canvas(WHISPER_KEYS, BOW_W, BOW_W)

        def hw(u):
            return 2.4 if u < 0.13 else 2.0 - 0.9 * u

        def key(u, s, h, side):
            if u < 0.11:                                   # leather grip
                return "w" if s > -0.8 else "W"
            if u < 0.16:                                   # gold cap
                return "g" if s > 0.6 else ("G" if s > -0.6 else "j")
            for u0 in (0.36, 0.55, 0.74):                  # flute holes down the stave
                if abs(u - u0) < 0.03 and -1.0 < s < 0.7:
                    if abs(u - u0) < 0.015 and -0.6 < s < 0.3:
                        return "H"
                    return "j"
            if 0.9 < u < 0.94:
                return "G" if s > 0 else "j"               # gold ferrule under the tip
            rel = s / h
            if rel > 0.45:
                return "A"
            if rel > -0.15:
                return "B"
            if rel > -0.6:
                return "C"
            return "D"
        stave36(c, hw, key)
        # gust curls at the tips
        sym_paint(c, ["..gG..",
                      ".g..G.",
                      "g..GJ.",
                      "Bj.J..",
                      "CJJ...",
                      ], 30, 0)
        # white feathers bound under each tip, hanging outward past the string
        sym_paint(c, ["f...",
                      "fF..",
                      ".fF.",
                      ".FFe",
                      "..Fe",
                      "...e"], 31, 5)
        # green ribbon knotted at the grip, tails streaming along the top limb in the wind
        c.paint(["rR.",
                 "RRS",
                 ".S."], 13, 12)
        c.paint(["...rrRR......",
                 "..rRRSSRRr...",
                 ".rRS...SSRRrr",
                 "rRS........Rs"], 14, 9)
        return c
    return bow_states36(make, "q", WHISPER_ARROW)


def whisper_depth(k):
    return {"A": 0.7, "B": 0.75, "C": 0.75, "D": 0.7, "H": 0.35, "I": 0.5,
            "g": 0.9, "G": 0.9, "j": 0.9, "J": 0.9, "w": 1.0, "W": 1.0,
            "r": 0.3, "R": 0.3, "s": 0.3, "S": 0.4, "f": 0.35, "F": 0.35, "e": 0.35,
            "q": 0.15, "a": 0.25, "b": 0.25, "x": 0.3, "X": 0.3, "n": 0.3}.get(k, 0.6)
