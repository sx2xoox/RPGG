"""Gems: gem/<ruby|sapphire|topaz|emerald|amethyst|diamond>_<1..10> (content/items/gems.yml, 60 models).

Family = colour AND silhouette, so a gem is identifiable without colour vision:
    ruby     crimson (hp)          cushion cut (rounded square)      rough: tabular pebble
    sapphire blue (rare)           oval cut                          rough: hexagonal barrel
    topaz    golden (lightning)    pear cut, point up                rough: prism with a pyramid tip
    emerald  green (uncommon)      octagonal step ("emerald") cut    rough: flat-topped hexagonal column
    amethyst violet (epic)         trillion (triangle) cut           rough: cluster of crystal points
    diamond  white (holy/common)   brilliant profile (crown + point) rough: octahedron

Grade ladder (docs/modules/item.md §8.3):
    1 broken fragment (matte: ramp shifted dark, no glint, crack)   2 cracked rough (crack line)
    3 cloudy rough (milky inclusions)    4 small cut    5 standard cut    6 large refined cut
    7 shining (large cut + two highlight points)    8 brilliant (large cut + glints + four-point sparkle)
    9 royal (standard cut in a gold claw setting on a gold cup)
    10 resonant (royal setting + cyan echo arcs + resonance glints)

Rough stones are hand-drawn tone rows. Cut stones are hand-drawn silhouettes ('#' masks, three sizes per
family) faceted by ``facet()``: a 1-2 px crown ring toned per side (light from the top-left: upper/left sides
lit, lower/right sides in shadow - no concentric pillow gradient) around a table split on the diagonal (lit
upper-left half, shaded lower-right half) with a glint at the table's lit corner. The diamond profile is
drawn by hand. Tone letters: w glint, a lit, b base, c shade, d deep.
"""
from __future__ import annotations

import math

RAMPS = {
    "ruby": {"w": "parch.5", "a": "hp.3", "b": "hp.2", "c": "hp.1", "d": "hp.0"},
    "sapphire": {"w": "physical.2", "a": "rare.3", "b": "rare.2", "c": "rare.1", "d": "rare.0"},
    "topaz": {"w": "physical.2", "a": "lightning.2", "b": "lightning.1", "c": "lightning.0", "d": "gold.1"},
    "emerald": {"w": "physical.2", "a": "uncommon.3", "b": "uncommon.2", "c": "uncommon.1", "d": "uncommon.0"},
    "amethyst": {"w": "physical.2", "a": "epic.3", "b": "epic.2", "c": "epic.1", "d": "epic.0"},
    "diamond": {"w": "holy.2", "a": "common.3", "b": "common.2", "c": "frost.1", "d": "common.1"},
}
MATTE = {"w": "b", "a": "b", "b": "c", "c": "d", "d": "d"}
MILK = {"ruby": "cloth.3", "sapphire": "frost.1", "topaz": "parch.5", "emerald": "xp.3", "amethyst": "vio.5",
        "diamond": "physical.1"}
EXTRA = {"k": "ink.2", "g": "gold.5", "h": "gold.4", "i": "gold.3", "j": "gold.2",
         "r": "cyan.4", "s": "cyan.3", "t": "physical.2", "u": "cyan.5"}

# ------------------------------------------------------------------------------------------ rough stones
ROUGH = {
    "ruby": [
        [".abc.", "abbcd", "bbccd", ".cdd."],
        ["..aab..", ".aabbc.", "abbbccd", "abbcccd", ".bcccd.", "..ddd.."],
        ["...aab...", "..aaabbc.", ".abbbbccd", "aabbbbccd", "abbbbcccd", ".bbbcccdd", "..ccccdd.", "...ddd..."],
    ],
    "sapphire": [
        ["..a..", ".abc.", "abbcd", "abccd", ".bcd.", "..d.."],
        ["...a...", "..abb..", ".aabbc.", "aabbbcd", "abbbccd", ".bbccd.", "..ccd..", "...d..."],
        ["....a....", "...aab...", "..aabbc..", ".aabbbcc.", "aabbbbccd", "abbbbcccd", ".bbbcccd.",
         "..bccdd..", "...cdd...", "....d...."],
    ],
    "topaz": [
        ["..a..", ".abc.", "abbcd", "abbcd", "abccd"],
        ["...a...", "..abc..", ".aabcc.", "aabbccd", "aabbccd", "abbbccd", "abbcccd"],
        ["....a....", "...aab...", "..aabbc..", ".aabbbcc.", "aabbbbccd", "aabbbbccd", "abbbbcccd",
         "abbbbcccd", "abbbccccd"],
    ],
    "emerald": [
        ["aabb", "abbc", "abcc", "abcd", "bccd"],
        [".aaab.", "aaabbc", "abbbcc", "abbbcd", "abbccd", "abbccd", "bbcccd"],
        [".aaaab..", "aaaaabbc", "aabbbbcc", "abbbbccd", "abbbbccd", "abbbcccd", "abbbcccd", "abbbcccd",
         "bbcccddd"],
    ],
    "amethyst": [
        ["..a...", ".ab.b.", ".abbc.", "abbccd"],
        ["...a....", "..ab..a.", "..abbabc", ".abbcbcd", ".abbccd.", "abbcccdd"],
        ["....a.....", "...ab...a.", "...abb.abc", "..abbcabbc", "..abbcbbcd", ".abbccbccd", ".abbccccd.",
         "abbbcccddd", "bbcccdddd."],
    ],
    "diamond": [
        ["..a..", ".abc.", "abbcd", ".bcd.", "..d.."],
        ["...a...", "..abc..", ".abbcc.", "aabbccd", ".bbccd.", "..ccd..", "...d..."],
        ["....a....", "...abb...", "..aabbc..", ".aaabbcc.", "aaabbbccd", ".bbbbccd.", "..bbccd..", "...ccd...",
         "....d...."],
    ],
}
# grade 1 crack and grade 2 crack positions (x, y within the rough drawing), grade 3 milky inclusions
CRACK1 = {"ruby": [(2, 1), (3, 2)], "sapphire": [(2, 2), (2, 3), (3, 4)], "topaz": [(2, 1), (2, 2), (3, 3)],
          "emerald": [(1, 1), (2, 2), (2, 3)], "amethyst": [(2, 2), (3, 3)], "diamond": [(2, 1), (2, 2)]}
CRACK2 = {"ruby": [(3, 1), (3, 2), (4, 3), (4, 4)], "sapphire": [(3, 2), (3, 3), (4, 4), (4, 5)],
          "topaz": [(3, 2), (3, 3), (4, 4), (4, 5)], "emerald": [(2, 1), (2, 2), (3, 3), (3, 4)],
          "amethyst": [(3, 2), (4, 3), (4, 4)], "diamond": [(3, 2), (3, 3), (4, 4)]}
CLOUD = {"ruby": [(3, 3), (4, 3), (5, 5)], "sapphire": [(3, 4), (4, 4), (5, 6)], "topaz": [(3, 4), (4, 4), (5, 6)],
         "emerald": [(2, 3), (3, 3), (4, 5)], "amethyst": [(4, 5), (5, 5), (6, 6)],
         "diamond": [(3, 4), (4, 4), (5, 5)]}

# ------------------------------------------------------------------------------------------ cut silhouettes
CUT = {
    "ruby": {
        "S": [".#####.", "#######", "#######", "#######", "#######", "#######", ".#####."],
        "M": [".#######.", "#########", "#########", "#########", "#########", "#########", "#########",
              "#########", ".#######."],
        "L": ["..########..", ".##########.", "############", "############", "############", "############",
              "############", "############", "############", "############", ".##########.", "..########.."],
    },
    "sapphire": {
        "S": ["..#..", ".###.", "#####", "#####", "#####", "#####", ".###.", "..#.."],
        "M": ["..###..", ".#####.", "#######", "#######", "#######", "#######", "#######", "#######", ".#####.",
              "..###.."],
        "L": ["...###...", "..#####..", ".#######.", "#########", "#########", "#########", "#########",
              "#########", "#########", "#########", ".#######.", "..#####..", "...###..."],
    },
    "topaz": {
        "S": ["..#...", ".###..", ".####.", "######", "######", ".####."],
        "M": ["....#....", "...###...", "..#####..", ".#######.", ".#######.", "#########", "#########",
              "#########", ".#######.", "..#####.."],
        "L": [".....##.....", "....####....", "...######...", "..########..", ".##########.", ".##########.",
              "############", "############", "############", "############", ".##########.", "..########..",
              "....####...."],
    },
    "emerald": {
        "S": [".###.", "#####", "#####", "#####", "#####", "#####", "#####", ".###."],
        "M": [".#####.", "#######", "#######", "#######", "#######", "#######", "#######", "#######", "#######",
              ".#####."],
        "L": ["..#####..", ".#######.", "#########", "#########", "#########", "#########", "#########",
              "#########", "#########", "#########", "#########", ".#######.", "..#####.."],
    },
    "amethyst": {
        "S": ["#######", ".#####.", ".#####.", "..###..", "..###..", "...#..."],
        "M": ["#########", "#########", ".#######.", ".#######.", "..#####..", "..#####..", "...###...", "...###...",
              "....#...."],
        "L": ["############", "############", ".##########.", ".##########.", "..########..", "..########..",
              "...######...", "...######...", "....####....", "....####....", ".....##....."],
    },
}

DIAMOND = {
    "S": ["..aab..", ".awabc.", "abbbccd", ".bbccd.", "..bcd..", "...d..."],
    "M": ["..aaabb..", ".awaabbc.", "aaabbbccd", "abbbbcccd", ".bbccccd.", "..bccdd..", "...bcd...", "....d...."],
    "L": ["...aaaabb...", "..awaaabbc..", ".aaaabbbbcc.", "aaaabbbbcccd", "bbbbccccdddd", ".bbbcccccdd.",
          "..bbccccdd..", "...bcccdd...", "....bcdd....", ".....cd....."],
}
# brilliant pavilion facet lines for the hand-drawn diamond (lighter streaks)
DIAMOND_LINES = {"S": [], "M": [(4, 4), (4, 5)], "L": [(4, 5), (5, 6), (7, 5), (6, 6)]}


def facet(mask, ring=1):
    """Tone rows for a cut gem silhouette."""
    h, w = len(mask), len(mask[0])
    inside = {(x, y) for y in range(h) for x in range(w) if mask[y][x] == "#"}

    def dist(x, y):  # 4-neighbour distance to the outside
        d = 0
        frontier = {(x, y)}
        seen = set(frontier)
        while True:
            nxt = set()
            for px, py in frontier:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    q = (px + dx, py + dy)
                    if q not in inside:
                        return d
                    if q not in seen:
                        seen.add(q)
                        nxt.add(q)
            frontier = nxt
            d += 1

    cx = sum(p[0] for p in inside) / len(inside)
    cy = sum(p[1] for p in inside) / len(inside)
    table = {p for p in inside if dist(*p) >= ring}
    tx0 = min(p[0] for p in table)
    ty0 = min(p[1] for p in table)
    tx1 = max(p[0] for p in table)
    ty1 = max(p[1] for p in table)
    tcx, tcy = (tx0 + tx1) / 2, (ty0 + ty1) / 2
    rows = []
    for y in range(h):
        r = ""
        for x in range(w):
            if (x, y) not in inside:
                r += "."
                continue
            if (x, y) in table:
                # the table mirrors the crown: its upper-left half reflects the dark pavilion, the lower-right
                # half catches the light - the contrast flip is what makes a cut stone read as faceted glass
                s = (x - tcx) + (y - tcy)
                r += "c" if s < -0.25 else "b"
            else:
                ang = math.degrees(math.atan2(y - cy, x - cx)) % 360   # 0 = east, 90 = south
                sector = int(((ang + 22.5) % 360) // 45)               # 0 E,1 SE,2 S,3 SW,4 W,5 NW,6 N,7 NE
                r += "bcdcaaab"[sector]
        rows.append(r)
    # glint: the table's upper-left-most pixel, plus a lit streak along the split for the large cut
    tl = min(table, key=lambda p: (p[0] + p[1], p[1]))
    rows[tl[1]] = rows[tl[1]][:tl[0]] + "w" + rows[tl[1]][tl[0] + 1:]
    return rows


def place(canvas, rows, x0, y0):
    for j, r in enumerate(rows):
        for i, c in enumerate(r):
            if c != "." and 0 <= y0 + j < 16 and 0 <= x0 + i < 16:
                canvas[y0 + j][x0 + i] = c


def blank():
    return [["."] * 16 for _ in range(16)]


def centered(rows, dy=0):
    h, w = len(rows), len(rows[0])
    cv = blank()
    x0 = (16 - w) // 2
    y0 = (16 - h) // 2 + dy
    place(cv, rows, x0, y0)
    return cv, x0, y0


def cut_rows(fam, size):
    if fam == "diamond":
        rows = [r for r in DIAMOND[size]]
        for x, y in DIAMOND_LINES[size]:
            rows[y] = rows[y][:x] + "b" + rows[y][x + 1:]
        return rows
    return facet(CUT[fam][size], ring=1 if size == "S" else 2)


def mount(cv, x0, y0, rows, resonant=False):
    """Gold claw setting around a gem placed at (x0, y0): four claws at the shoulders, a gold cup below."""
    h, w = len(rows), len(rows[0])
    pts = [(x0 + i, y0 + j) for j, r in enumerate(rows) for i, c in enumerate(r) if c != "."]
    left = min(p[0] for p in pts)
    right = max(p[0] for p in pts)
    top = min(p[1] for p in pts)
    bot = max(p[1] for p in pts)
    midy = (top + bot) // 2
    # claws: at the leftmost / rightmost pixel of the upper and lower third
    for yy, tone in ((top + max(1, (bot - top) // 4), "g"), (bot - max(1, (bot - top) // 4), "i")):
        row_pts = [p for p in pts if p[1] == yy]
        lx = min(p[0] for p in row_pts)
        rx = max(p[0] for p in row_pts)
        cv[yy][lx] = "g" if tone == "g" else "h"
        if lx - 1 >= 0:
            cv[yy][lx - 1] = "h"
        cv[yy][rx] = "h" if tone == "g" else "j"
        if rx + 1 < 16:
            cv[yy][rx + 1] = "i"
    # cup: two gold rows hugging the bottom, then a foot
    cw = max(3, (right - left + 1) - 2)
    cx0 = (left + right + 1 - cw) // 2
    for i in range(cw):
        x = cx0 + i
        if bot + 1 < 16:
            cv[bot + 1][x] = "g" if i < cw // 3 else "h" if i < 2 * cw // 3 else "i"
    fw = max(3, cw - 2)
    fx0 = (left + right + 1 - fw) // 2
    for i in range(fw):
        if bot + 2 < 16:
            cv[bot + 2][fx0 + i] = "h" if i < fw // 2 else "j"
    if resonant:
        # echo arcs either side of the stone (outline-free), resonance glints on the stone
        for side, tone, xs in ((-1, "s", left - 3), (1, "r", right + 3)):
            if not 0 <= xs < 16:
                continue
            for yy in range(midy - 2, midy + 3):
                xx = xs if abs(yy - midy) <= 1 else xs - side
                if 0 <= yy < 16 and 0 <= xx < 16 and cv[yy][xx] == ".":
                    cv[yy][xx] = "s" if side < 0 else "r"
    return cv


def add_points(cv, pts, ch):
    for x, y in pts:
        if 0 <= x < 16 and 0 <= y < 16 and cv[y][x] != ".":
            cv[y][x] = ch


def sparkle(cv, x, y):
    for dx, dy, ch in ((0, 0, "t"), (1, 0, "u"), (-1, 0, "u"), (0, 1, "u"), (0, -1, "u")):
        xx, yy = x + dx, y + dy
        if 0 <= xx < 16 and 0 <= yy < 16:
            cv[yy][xx] = ch


def gem(fam, grade):
    if grade <= 3:
        rows = [r for r in ROUGH[fam][grade - 1]]
        cv, x0, y0 = centered(rows, dy=1)
        if grade == 1:
            for y in range(16):
                for x in range(16):
                    if cv[y][x] in MATTE:
                        cv[y][x] = MATTE[cv[y][x]]
            add_points(cv, [(x0 + x, y0 + y) for x, y in CRACK1[fam]], "k")
        elif grade == 2:
            add_points(cv, [(x0 + x, y0 + y) for x, y in CRACK2[fam]], "k")
        else:
            add_points(cv, [(x0 + x, y0 + y) for x, y in CLOUD[fam]], "m")
        return cv
    size = {4: "S", 5: "M", 6: "L", 7: "L", 8: "L", 9: "M", 10: "M"}[grade]
    rows = cut_rows(fam, size)
    if grade >= 9:
        cv, x0, y0 = centered(rows, dy=-2)
        return mount(cv, x0, y0, rows, resonant=grade == 10)
    cv, x0, y0 = centered(rows)
    pts = [(x0 + i, y0 + j) for j, r in enumerate(rows) for i, c in enumerate(r) if c != "."]
    if grade in (7, 8):
        # two highlight points: the lit crown corner and a reflection in the lower-right table half
        ul = sorted(pts, key=lambda p: (p[0] + p[1], p[0]))
        cxm = sum(p[0] for p in pts) / len(pts)
        cym = sum(p[1] for p in pts) / len(pts)
        refl = (round(cxm + 1.5), round(cym + 1.5))
        # the reflection is a short diagonal streak (2 px) so it survives 1x GUI scale
        streak = [p for p in (refl, (refl[0] - 1, refl[1] + 1)) if cv[p[1]][p[0]] == "b"]
        add_points(cv, [ul[1], ul[2]] + streak, "w")
    if grade == 8:
        right = max(p[0] for p in pts)
        top = min(p[1] for p in pts)
        sparkle(cv, min(14, right), max(1, top))
    return cv


NOTES = {
    1: "broken fragment - matte, chipped, one dark crack", 2: "cracked rough stone", 3: "cloudy rough stone with milky inclusions",
    4: "small cut", 5: "standard cut", 6: "large refined cut", 7: "shining cut with two highlight points",
    8: "brilliant cut with glints and a four-point sparkle", 9: "royal: standard cut in a gold claw setting on a gold cup",
    10: "resonant: royal setting with cyan echo arcs",
}
CUTNAME = {"ruby": "cushion", "sapphire": "oval", "topaz": "pear", "emerald": "step", "amethyst": "trillion",
           "diamond": "brilliant"}


def icons(Icon):
    out = []
    for fam in RAMPS:
        for g in range(1, 11):
            cv = gem(fam, g)
            rows = ["".join(r) for r in cv]
            keys = dict(RAMPS[fam])
            keys.update(EXTRA)
            keys["m"] = MILK[fam]
            note = f"{fam.capitalize()} grade {g}: {NOTES[g]}" + (f" ({CUTNAME[fam]} cut)." if g >= 4 else ".")
            out.append(Icon(f"gem/{fam}_{g}", rows, keys, note, noline="rstu" if g in (8, 10) else ""))
    return out
