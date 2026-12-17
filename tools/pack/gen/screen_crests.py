"""Class crests for the screen framework (32x32 heraldic shields, glyphs ``screen.crest.<class>``).

Used on the class cards of the creation list, on the class banner of the detail screen and inside the
confirmation medallion (docs/modules/screen.md). The motif follows the 16 px class emblem
(``gui_icons.PAINTED``, docs/ART.md §14.3) at twice the resolution:

* vanguard  greatsword, point up, gold guard with a resonance stone (field ``hp``)
* seeker    two crossed arrows, steel broadheads up, pale fletching down (field ``uncommon``)
* arcanist  staff crowned by a faceted resonance crystal in gold prongs (field ``rare``)
* cantor    the cracked bell of Resona between two resonance arcs (field ``set``)

Shield: ink outline, 2 px bevelled gold rim (lit top/left), ink inner line, enamel field in the class
ramp with a lit inner edge top/left and a shaded edge bottom/right, a small cyan jewel on the top rim.
The motif is painted with material ramps and gets an automatic ink outline so it reads on the enamel.
"""
from __future__ import annotations

import numpy as np

from .draw import Canvas, bevel_tones, gem_tones

S = 32


def _erode(m):
    p = np.pad(m, 1)
    return m & p[:-2, 1:-1] & p[2:, 1:-1] & p[1:-1, :-2] & p[1:-1, 2:]


def shield_mask() -> np.ndarray:
    """Heater shield, symmetric about x = 15.5: flat top with raised corners, straight sides, point."""
    m = np.zeros((S, S), dtype=bool)
    for y in range(S):
        if y < 1 or y > 31:
            continue
        if y <= 18:
            hw = 14.0
        else:
            t = (y - 18) / 13.0
            hw = 14.0 * (1 - t ** 1.7) ** 0.75 if t < 1 else 0.6
        for x in range(S):
            if abs(x + 0.5 - 16) <= hw:
                m[y, x] = True
    # dip the top edge between the raised corners (y 1 only at the corners and the centre jewel)
    for x in range(5, 27):
        m[1, x] = False
    m[1, 14:18] = True
    return m


def _rings(mask, n):
    lv = [mask]
    for _ in range(n):
        lv.append(_erode(lv[-1]))
    return lv


def _paint_ring(cv, level, ring, lit, dim, mid):
    h, w = level.shape
    ys, xs = np.nonzero(ring)
    for y, x in zip(ys, xs):
        up = y == 0 or not level[y - 1, x]
        left = x == 0 or not level[y, x - 1]
        down = y == h - 1 or not level[y + 1, x]
        right = x == w - 1 or not level[y, x + 1]
        ul, dr = (up or left), (down or right)
        cv.px(x, y, mid if (ul and dr) else (lit if ul else dim))


def shield(cv: Canvas, ramp: str, gem: str = "cyan"):
    m = shield_mask()
    lv = _rings(m, 5)
    ring = lambda k: lv[k] & ~lv[k + 1]
    _paint_ring(cv, lv[0], ring(0), "ink.1", "ink.1", "ink.1")
    _paint_ring(cv, lv[1], ring(1), "gold.4", "gold.1", "gold.2")
    _paint_ring(cv, lv[2], ring(2), "gold.3", "gold.2", "gold.2")
    _paint_ring(cv, lv[3], ring(3), "ink.1", "ink.1", "ink.1")
    _paint_ring(cv, lv[4], ring(4), f"{ramp}.2", f"{ramp}.0", f"{ramp}.1")
    ys, xs = np.nonzero(lv[5])
    for y, x in zip(ys, xs):
        cv.px(x, y, f"{ramp}.1")
    # lower field one step darker (two flat tones, no banding: the break follows the shield's waist)
    for y, x in zip(ys, xs):
        if y >= 20 and lv[5][y, x] and (x + y) % 1 == 0 and y + (abs(x + 0.5 - 16) * 0.35) >= 22:
            cv.px(x, y, f"{ramp}.0")
    # top jewel set into the rim
    jewel = [(15, 0), (16, 0), (14, 1), (15, 1), (16, 1), (17, 1), (15, 2), (16, 2)]
    for x, y in ((14, 0), (17, 0), (13, 1), (18, 1), (14, 2), (17, 2), (15, 3), (16, 3)):
        cv.px(x, y, "ink.1")
    g = {(15, 0): f"{gem}.5", (16, 0): f"{gem}.4", (14, 1): f"{gem}.4", (15, 1): f"{gem}.4",
         (16, 1): f"{gem}.3", (17, 1): f"{gem}.2", (15, 2): f"{gem}.2", (16, 2): f"{gem}.1"}
    for p in jewel:
        cv.px(*p, g[p])
    return lv[5]


def outline_motif(cv: Canvas, paint: dict, field: np.ndarray, color="ink.1"):
    """Draws ``paint`` ({(x, y): ref}) with a 1 px outline wherever it borders the field."""
    mask = np.zeros((S, S), dtype=bool)
    for (x, y) in paint:
        mask[y, x] = True
    p = np.pad(mask, 1)
    near = (p[:-2, 1:-1] | p[2:, 1:-1] | p[1:-1, :-2] | p[1:-1, 2:]) & ~mask
    ys, xs = np.nonzero(near)
    for y, x in zip(ys, xs):
        if field[y, x]:
            cv.px(x, y, color)
    for (x, y), ref in paint.items():
        cv.px(x, y, ref)


def grid_paint(rows, keys, ox=0, oy=0):
    out = {}
    for j, r in enumerate(rows):
        for i, ch in enumerate(r):
            if ch not in ". ":
                out[(ox + i, oy + j)] = keys[ch]
    return out


# ------------------------------------------------------------------------------------------ motifs
def _row(spec):
    """Row from (col, chars) segments over 32 columns ('.' = empty)."""
    r = ["."] * S
    for col, chars in spec:
        for k, ch in enumerate(chars):
            r[col + k] = ch
    return "".join(r)


def vanguard(cv, field):
    k = {"W": "steel.3", "S": "steel.2", "s": "steel.1", "p": "parch.5", "G": "gold.4", "g": "gold.3",
         "d": "gold.2", "D": "gold.1", "C": "cyan.4", "c": "cyan.2", "L": "leather.3", "l": "leather.1"}
    rows = {4: [(15, "pS")]}
    for y in range(5, 18):
        rows[y] = [(14, "WWSs")]
    rows[5] = [(14, "WpSs")]
    rows[17] = [(9, "g"), (14, "WWSs"), (22, "D")]
    rows[18] = [(9, "GGGGGg"), (15, "Cc"), (17, "ddddDD")]
    rows[19] = [(10, "DDDDD"), (15, "cD"), (17, "DDDDD")]
    for y in range(20, 24):
        rows[y] = [(15, "Ll" if y % 2 == 0 else "ll")]
    rows[24] = [(14, "Ggdd")]
    rows[25] = [(15, "dD")]
    paint = grid_paint([_row(rows.get(y, [])) for y in range(S)], k)
    outline_motif(cv, paint, field)


def _diag(x0, y0, x1, y1):
    n = max(abs(x1 - x0), abs(y1 - y0))
    return [(round(x0 + (x1 - x0) * t / n), round(y0 + (y1 - y0) * t / n)) for t in range(n + 1)]


def seeker(cv, field):
    paint = {}
    hk = {"W": "steel.3", "S": "steel.2", "s": "steel.1"}
    fk = {"F": "parch.5", "f": "parch.3"}
    # arrow A: tail lower-left -> head upper-right; arrow B mirrored. Shafts 2 px (lit top-left).
    for (x, y) in _diag(11, 21, 20, 12):
        paint[(x, y)] = "wood.3"
        paint[(x + 1, y)] = "wood.1"
    for (x, y) in _diag(20, 21, 11, 12):
        paint[(x, y)] = "wood.3"
        paint[(x + 1, y)] = "wood.1"
    head_r = ["..WWS",
              ".WWSs",
              "WWSs.",
              ".Ss..",
              "..s.."]
    paint.update(grid_paint(head_r, hk, ox=20, oy=7))
    head_l = ["SWW..",
              "sSWW.",
              ".sSWW",
              "..sS.",
              "..s.."]
    paint.update(grid_paint(head_l, hk, ox=7, oy=7))
    fl_l = ["F...",
            "fF..",
            ".fFF",
            "..f."]
    paint.update(grid_paint(fl_l, fk, ox=9, oy=20))
    fl_r = ["...F",
            "..Ff",
            "FFf.",
            ".f.."]
    paint.update(grid_paint(fl_r, fk, ox=19, oy=20))
    for p, ref in (((15, 16), "gold.4"), ((16, 16), "gold.3"), ((15, 17), "gold.3"), ((16, 17), "gold.1")):
        paint[p] = ref
    outline_motif(cv, paint, field)


def arcanist(cv, field):
    paint = {}
    for y in range(17, 28):
        paint[(15, y)] = "wood.3"
        paint[(16, y)] = "wood.1"
    paint[(15, 27)] = "gold.3"
    paint[(16, 27)] = "gold.1"
    prongs = [
        ".G..........g.",
        ".Gg........gd.",
        "..Gg......gd..",
        "...GGg..ggd...",
        "....GGggggd...",
        ".....Ggggd....",
        "......gd......",
    ]
    paint.update(grid_paint(prongs, {"G": "gold.4", "g": "gold.3", "d": "gold.1"}, ox=9, oy=11))
    cm = np.zeros((S, S), dtype=bool)
    top, bot, mid = 4, 17, 10
    for y in range(top, bot):
        hw = 4.6 * ((y - top + 0.5) / (mid - top) if y < mid else (bot - y - 0.5) / (bot - mid))
        for x in range(S):
            if abs(x + 0.5 - 16) <= hw:
                cm[y, x] = True
    gt = gem_tones(cm)
    ramp = ["cyan.1", "cyan.2", "cyan.3", "cyan.4", "cyan.5"]
    ys, xs = np.nonzero(cm)
    for y, x in zip(ys, xs):
        paint[(x, y)] = ramp[gt[y, x]]
    for y in range(top + 2, bot - 2):
        if (16, y) in paint:
            paint[(16, y)] = "cyan.2" if y >= mid else "cyan.3"
    for (sx, sy) in ((8, 7), (23, 9)):
        for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1)):
            paint[(sx + dx, sy + dy)] = "cyan.3"
        paint[(sx, sy)] = "cyan.5"
    outline_motif(cv, paint, field)


BELL_HW = [1.0, 2.0, 3.0, 3.5, 4.0, 4.0, 4.0, 4.5, 4.5, 5.0, 5.5, 6.5, 7.0]   # rows y 9..21 (half-width)


def cantor(cv, field):
    paint = {}
    y0 = 9
    m = np.zeros((S, S), dtype=bool)
    for j, hw in enumerate(BELL_HW):
        for x in range(S):
            if abs(x + 0.5 - 16) <= hw:
                m[y0 + j, x] = True
    ys, xs = np.nonzero(m)
    for y, x in zip(ys, xs):
        row = np.nonzero(m[y])[0]
        t = (x - row[0]) / max(1, row[-1] - row[0])
        ref = "gold.5" if t < 0.12 and y > y0 + 1 else "gold.4" if t < 0.38 else "gold.3" if t < 0.7 else "gold.2" if t < 0.9 else "gold.1"
        paint[(x, y)] = ref
    # lip band (darker rim with a lit edge) and the crack
    ly = y0 + len(BELL_HW) - 1
    for x in np.nonzero(m[ly])[0]:
        paint[(x, ly)] = "gold.2" if x < 16 else "gold.1"
    for x in np.nonzero(m[ly - 1])[0]:
        if paint[(x, ly - 1)] in ("gold.5",):
            paint[(x, ly - 1)] = "gold.4"
    for (x, y) in ((18, 20), (18, 19), (17, 18), (18, 17), (18, 16), (17, 15)):
        paint[(x, y)] = "gold.0"
    # crown loop and clapper
    for p, ref in (((15, 7), "gold.3"), ((16, 7), "gold.2"), ((14, 8), "gold.3"), ((17, 8), "gold.1")):
        paint[p] = ref
    for p, ref in (((15, 22), "cyan.4"), ((16, 22), "cyan.2"), ((15, 23), "cyan.3"), ((16, 23), "cyan.1")):
        paint[p] = ref
    outline_motif(cv, paint, field)
    # resonance arcs (no outline: bright cyan on the enamel), inner arc brighter
    arcs = {}
    for r, ref in ((8.0, "cyan.4"), (10.5, "cyan.3")):
        for a in np.linspace(-0.6, 0.6, 80):
            for side in (-1, 1):
                x = int(np.floor(16 + side * r * np.cos(a)))
                y = int(np.floor(14.5 + r * np.sin(a)))
                if field[y, x] and (x, y) not in paint:
                    arcs[(x, y)] = ref
    for (x, y), ref in arcs.items():
        cv.px(x, y, ref)


def lasher(cv, field):
    """Whip lash: wrapped gold handle lower left, a dark leather thong curling up to a white crack star."""
    paint = {}
    for (x, y) in _diag(8, 25, 11, 22):
        paint[(x, y)] = "gold.4"
        paint[(x + 1, y)] = "gold.2"
        paint[(x + 1, y + 1)] = "gold.1"
    # the thong: an S-curve, 2 px thick, dark leather that reads on the amber field
    curve = [(12, 21), (13, 20), (14, 20), (15, 20), (16, 20), (17, 21), (18, 21), (19, 21), (20, 20), (21, 19),
             (22, 18), (22, 17), (22, 16), (21, 15), (20, 14), (19, 13), (19, 12), (20, 11), (21, 10)]
    for i, (x, y) in enumerate(curve):
        paint[(x, y)] = "leather.2"
        if i < 14:
            paint.setdefault((x, y + 1), "leather.0")
    star = ["..W..",
            ".WWW.",
            "WWpWW",
            ".WWW.",
            "..W.."]
    paint.update(grid_paint(star, {"W": "parch.5", "p": "gold.5"}, ox=20, oy=5))
    outline_motif(cv, paint, field)


def dancer(cv, field):
    """Open fan: parchment leaves with rose stripes radiating from a gold rivet."""
    import math
    paint = {}
    cx, cy = 16, 24
    for y in range(8, 26):
        for x in range(4, 29):
            dx, dy = x - cx, cy - y
            r = math.hypot(dx, dy)
            if r < 3.5 or r > 13.5 or dy < 0:
                continue
            ang = math.degrees(math.atan2(dx, dy))  # 0 = straight up
            if abs(ang) > 62:
                continue
            seg = int((ang + 62) // 15.5)  # 8 leaves
            edge = abs(((ang + 62) % 15.5)) < 1.6
            if r > 12.5:
                paint[(x, y)] = "mythic.0"
            elif edge:
                paint[(x, y)] = "mythic.1"
            else:
                paint[(x, y)] = "parch.5" if seg % 2 == 0 else "mythic.3"
    for (x, y), ref in (((15, 24), "gold.4"), ((16, 24), "gold.3"), ((15, 25), "gold.3"), ((16, 25), "gold.1"),
                        ((17, 24), "gold.2"), ((16, 23), "gold.4")):
        paint[(x, y)] = ref
    outline_motif(cv, paint, field)


MOTIFS = {"vanguard": vanguard, "seeker": seeker, "arcanist": arcanist, "cantor": cantor, "lasher": lasher, "dancer": dancer}


def crest(pal, cid: str, ramp: str):
    cv = Canvas(S, S, pal)
    field = shield(cv, ramp)
    fn = MOTIFS.get(cid)
    if fn:
        fn(cv, field)
    return cv.image()


# ------------------------------------------------------------------------------------------ slot crests
def _hollow_shield(cv: Canvas, rim: tuple[str, str, str], field: str):
    """Shield silhouette for character slots without a class: ink outline, a thin rim in ``rim``
    (lit, dim, mid), an ink inner line and a flat dark field. Returns the field mask."""
    m = shield_mask()
    lv = _rings(m, 3)
    ring = lambda k: lv[k] & ~lv[k + 1]
    _paint_ring(cv, lv[0], ring(0), "ink.1", "ink.1", "ink.1")
    _paint_ring(cv, lv[1], ring(1), *rim)
    _paint_ring(cv, lv[2], ring(2), "ink.1", "ink.1", "ink.1")
    ys, xs = np.nonzero(lv[3])
    for y, x in zip(ys, xs):
        cv.px(x, y, field)
    # lit inner edge top/left of the field (recess)
    for y, x in zip(ys, xs):
        if not lv[3][y - 1, x] or not lv[3][y, x - 1]:
            cv.px(x, y, "ink.1")
    return lv[3]


def crest_empty(pal):
    """Empty character slot: hollow shield with a raised gold plus (new character)."""
    cv = Canvas(S, S, pal)
    field = _hollow_shield(cv, ("gold.2", "gold.0", "gold.1"), "ink.2")
    k = {"G": "gold.4", "g": "gold.3", "d": "gold.2", "D": "gold.1"}
    rows = ["....GGg.....",
            "....Ggd.....",
            "....Ggd.....",
            "....Ggd.....",
            "GGGGGggggggd",
            "Gggggggddddd",
            "gddddgdddddD",
            "....gdD.....",
            "....gdD.....",
            "....gdD.....",
            "....dDD....."]
    outline_motif(cv, grid_paint(rows, k, 10, 8), field)
    return cv.image()


def crest_locked(pal):
    """Locked character slot: steel-rimmed hollow shield with a padlock."""
    cv = Canvas(S, S, pal)
    field = _hollow_shield(cv, ("steel.2", "steel.0", "steel.1"), "ink.2")
    k = {"W": "steel.3", "S": "steel.2", "s": "steel.1", "k": "ink.1", "y": "gold.2"}
    rows = ["...SSSSS...",
            "..SW...Ss..",
            "..S.....s..",
            "..S.....s..",
            "WWWWWWWWWWS",
            "WSSSSSSSSSs",
            "WSSSSkSSSSs",
            "WSSSkykSSSs",
            "WSSSSkSSSSs",
            "WSSSSkSSSSs",
            "WSSSSSSSSSs",
            "Sssssssssss"]
    outline_motif(cv, grid_paint(rows, k, 10, 8), field)
    return cv.image()
