#!/usr/bin/env python3
"""Authoring script for weapons batch C - the Lasher (whip, chain_sickle) and Dancer (war_fan, twin_fans)
families x 8 bands, plus the flat 16x16 inventory icons of their six legendary weapons.

    python3 tools/pack/art/weapons_c.py            # rewrites resourcepack/sprites/item/weapon_c/<id>.yml
    python3 tools/pack/art/weapons_c.py --preview  # + resourcepack/build/previews/weapons_c/<family>.png

Every drawing is a hand-placed 16x16 pixel block (palette keys, '.' empty, '_' keep empty, '*' force an
outline pixel) on a shared per-family skeleton; band overlays change materials, ornaments and parts of the
silhouette (tip, edge, rim, pattern), never just the hue. The 1 px ink.1 outline is added automatically
(4-neighbour). Light from the top-left. The written sprite YAML files are the shipped source.

Family skeletons (docs/modules/clazz_new_classes.md §11.1):
  whip          grip lower-left (1,14)..(5,10), the lash rises in a hump, dips and flicks out to the
                top-right corner; 2 px thong near the grip tapering to a 1 px tail + band cracker/tip
  chain_sickle  short handle on the diagonal (8,8)..(12,3), sickle blade curling left over the top with
                the edge on the inside, chain hanging down-left from the butt to a weight at (1,14)
  war_fan       one iron fan opened 90 degrees: rivet at the lower-left, 6 pleats to an arc of radius 12,
                guard sticks visible between the rivet and the leaf, metal rim
  twin_fans     two silk fans: the back fan tilted up (upper-left), the front fan tilted right; each keeps
                its own outline so the pair reads at 1x (two fully open fans merge into one blob at 16 px)
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from wpn_canvas import OUTLINE, Canvas  # noqa: E402

ROOT = HERE.parents[2]
OUT = ROOT / "resourcepack" / "sprites" / "item" / "weapon_c"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "weapons_c"
BANDS = ["fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry", "resonant"]


def cv(keys, rows=None):
    c = Canvas(keys)
    if rows:
        c.paint(rows)
    return c


def layered(*layers: Canvas) -> Canvas:
    """Back-to-front composition; every layer keeps its own outline so overlaps stay separated."""
    out = layers[0].outlined()
    for lay in layers[1:]:
        o = lay.outlined()
        for y in range(16):
            for x in range(16):
                k = o.px[y][x]
                if k is not None:
                    out.px[y][x] = k
        out.keys.update(lay.keys)
    return out


# ============================================================================================ whips
# 1 = lit side of the thong, 2 = thong shade, 3 = thin tail, t/T = cracker, f/F ferrule, w/W grip, p/P pommel
WHIP = [
    "................",
    "...............t",
    "...............3",
    "........333...3.",
    ".......1...3.3..",
    ".......1....3...",
    "......12........",
    "......12........",
    "......12........",
    "......fF........",
    ".....fF.........",
    "....wW..........",
    "...wW...........",
    "..wW............",
    ".pP.............",
    ".P..............",
]
# lash centre line in order from the ferrule to the tip (used for patterns: braid, rings, thorns)
WHIP_PATH = [(6, 8), (6, 7), (6, 6), (7, 5), (7, 4), (8, 3), (9, 3), (10, 3), (11, 4), (12, 5), (13, 4),
             (14, 3), (15, 2), (15, 1)]


def whip(keys, *overlays, pattern=None):
    keys = dict(keys)
    keys.setdefault("t", keys["3"])
    keys.setdefault("T", keys["3"])
    keys.setdefault("n", keys["2"])
    c = cv(keys, WHIP)
    if pattern:
        for i, (x, y) in enumerate(WHIP_PATH):
            k = pattern(i, x, y, c.get(x, y))
            if k:
                c.set(x, y, k)
    for x0, y0, rows in overlays:
        c.paint(rows, x0, y0)
    return c


def whip_fields():
    """Cattle whip: plaited tan thong, twine-wrapped ash grip, knotted leather pommel, frayed twine cracker."""
    k = {"1": "leather.3", "2": "leather.2", "3": "leather.2", "n": "leather.1", "t": "parch.4", "T": "parch.3",
         "f": "leather.2", "F": "leather.1", "w": "wood.3", "W": "wood.1", "r": "parch.3", "p": "leather.2",
         "P": "leather.1"}
    c = whip(k, (15, 0, ["T"]), (3, 11, [".r", "..", "r."]),
             pattern=lambda i, x, y, cur: "n" if cur == "3" and i % 2 == 0 else None)
    return c


def whip_rustwood():
    """Fence-wire whip: twisted rusty wire (two-tone twist), iron grip with rust bands, saw-tooth barb tip, cog pommel."""
    k = {"1": "rust.3", "2": "rust.1", "3": "rust.2", "n": "rust.1", "f": "steel.2", "F": "steel.1",
         "w": "steel.2", "W": "steel.1", "r": "rust.2", "p": "rust.2", "P": "rust.1", "s": "steel.3", "S": "steel.2",
         "c": "rust.3", "t": "steel.3"}
    barb = (14, 0, ["sS"])
    cog = (0, 13, ["c..", "..", "..c"])
    twist = lambda i, x, y, cur: ("3" if i % 2 else "n") if i >= 5 and cur == "3" else (
        ("2" if (i % 2) else "1") if i < 5 and cur == "1" else None)
    c = whip(k, barb, cog, (4, 11, ["r", ".", ".r"]), pattern=twist)
    return c


def whip_dunes():
    """Caravan guard whip: sand leather, brass ferrule and pommel, the glass bead on the tip, sand-silk tassel."""
    k = {"1": "parch.4", "2": "parch.2", "3": "parch.2", "n": "parch.1", "f": "gold.4", "F": "gold.2",
         "w": "parch.3", "W": "bronze.1", "r": "gold.3", "p": "gold.3", "P": "gold.1", "g": "frost.2", "G": "cyan.4",
         "H": "cyan.2", "q": "cloth.3", "Q": "cloth.2"}
    bead = (14, 0, ["gG", "GH"])
    tassel = (8, 9, ["q", "Q"])
    return whip(k, bead, tassel, (3, 12, ["r"]), (5, 10, ["r"]),
                pattern=lambda i, x, y, cur: "n" if cur == "3" and i % 3 == 0 else None)


def whip_tundra():
    """Frost-wolf hide whip: white hide that stays supple, blue wrap, fur ruff at the ferrule, ice-shard tip."""
    k = {"1": "parch.5", "2": "parch.3", "3": "parch.3", "n": "parch.2", "f": "steel.2", "F": "steel.1",
         "w": "mp.1", "W": "mp.0", "p": "steel.2", "P": "steel.1", "i": "frost.2", "I": "frost.1", "J": "frost.0",
         "u": "parch.5", "U": "parch.4"}
    ice = (14, 0, ["Ii", ".J"])
    ruff = (5, 8, ["u.._", "...u"])
    return whip(k, ice, ruff, pattern=lambda i, x, y, cur: "n" if cur == "3" and i % 2 else None)


def whip_mire():
    """Ash-thorn whip: charred thong with thorns on the outer curve, embers caught between them, soot grip."""
    k = {"1": "ash.3", "2": "ash.1", "3": "ash.2", "n": "ash.1", "f": "ash.2", "F": "ash.1", "w": "cloth.1",
         "W": "cloth.0", "p": "ash.2", "P": "ash.1", "x": "ash.4", "e": "fire.1", "E": "fire.0", "t": "fire.2"}
    thorns = (0, 0, [
        "................",
        "................",
        ".........x......",
        "................",
        "......x.........",
        "................",
        "................",
        ".....x..........",
    ])
    embers = lambda i, x, y, cur: {1: "e", 6: "e", 9: "E", 11: "e"}.get(i)
    return whip(k, thorns, (2, 13, ["e"]), pattern=embers)


def whip_deep():
    """Severed-tentacle whip: thick violet flesh tapering to a tip that curls back, pale suckers on the inner
    face, void-steel grip with a void ring at the ferrule."""
    k = {"1": "vio.2", "2": "vio.1", "3": "vio.1", "n": "vio.0", "s": "vio.4", "f": "void.1", "F": "void.0",
         "w": "ink.5", "W": "ink.3", "p": "steel.1", "P": "steel.0", "t": "vio.2"}
    body = (8, 4, ["22"])
    c = whip(k, body, pattern=lambda i, x, y, cur: "1" if i in (5, 6) else None)
    c.clear(15, 1)
    c.set(14, 1, "t")
    for x, y in ((7, 7), (8, 4), (12, 5)):     # suckers on the inner face
        c.set(x, y, "s")
    return c


def whip_belfry():
    """Hush executioner's whip, taken back: blackened iron-scale thong ringed with gold every third plait,
    the silent lead tip, steel grip, gold ferrule, ruby pommel."""
    k = {"1": "steel.1", "2": "ink.4", "3": "ink.5", "n": "ink.4", "g": "gold.4", "G": "gold.2", "f": "gold.4",
         "F": "gold.2", "w": "steel.2", "W": "steel.1", "p": "hp.2", "P": "hp.1", "t": "ink.5", "l": "steel.1"}
    rings = lambda i, x, y, cur: ("g" if i % 2 else "G") if i in (2, 5, 8, 11) else None
    return whip(k, (14, 0, ["ll"]), (0, 13, ["p", ".", ".."]), pattern=rings)


def whip_resonant():
    """Resonant whip: gold-sheathed thong whose tail is strung with cyan crystal nodes, crystal tip, gold grip."""
    k = {"1": "gold.4", "2": "gold.2", "3": "cyan.3", "n": "cyan.2", "c": "cyan.5", "C": "cyan.4", "f": "cyan.4",
         "F": "cyan.2", "w": "gold.3", "W": "gold.1", "p": "cyan.4", "P": "cyan.2", "t": "cyan.4"}
    nodes = lambda i, x, y, cur: {5: "c", 8: "c", 11: "c", 7: "n", 10: "n"}.get(i)
    tip = (14, 0, ["cC"])
    return whip(k, tip, pattern=nodes)


# ===================================================================================== chain sickles
# B = spine (lit), C = blade body, D = body shade, A = honed inner edge, w/W handle, g/h collar + butt ring,
# c/x chain links (face-on bright / edge-on dark), k/K weight
SICKLE = [
    "................",
    "......BBBBB.....",
    "....BBCCCCCBgg..",
    "...BCCDDAAAAgh..",
    "..BCDA.....wWh..",
    "..CA......wW....",
    ".BA......wW.....",
    ".A......wW......",
    "........hg......",
    "........c.......",
    "........x.......",
    "........c.......",
    ".......x........",
    "......c.........",
    "..kkxc..........",
    "..kK............",
]
CHAIN = [(8, 9), (8, 10), (8, 11), (7, 12), (6, 13), (5, 14), (4, 14)]


def sickle(keys, *overlays, chain=None):
    c = cv(keys, SICKLE)
    if chain:
        for i, (x, y) in enumerate(CHAIN):
            k = chain(i)
            if k:
                c.set(x, y, k)
    for x0, y0, rows in overlays:
        c.paint(rows, x0, y0)
    return c


def sickle_fields():
    """Ditch sickle: plain bright iron blade, ash handle, a twisted rope where the chain would be, stone weight."""
    k = {"A": "steel.3", "B": "steel.3", "C": "steel.2", "D": "steel.1", "w": "wood.3", "W": "wood.1",
         "g": "wood.2", "h": "wood.1", "c": "parch.4", "x": "parch.2", "k": "ash.3", "K": "ash.2"}
    return sickle(k, chain=lambda i: "c" if i % 2 == 0 else "x")


def sickle_rustwood():
    """Logger's chain sickle: saw-toothed inner edge, rust blooms on the blade, rusted chain, cog weight."""
    k = {"A": "steel.3", "B": "steel.2", "C": "steel.1", "D": "rust.1", "r": "rust.2", "w": "wood.2", "W": "wood.0",
         "g": "rust.3", "h": "rust.1", "c": "rust.3", "x": "rust.1", "k": "rust.2", "K": "rust.1"}
    teeth = (0, 4, [".......A.A", "....A"])
    blooms = (7, 2, ["r.r"])
    return sickle(k, teeth, blooms, (1, 14, ["k"]), chain=lambda i: "c" if i % 2 == 0 else "x")


def sickle_dunes():
    """Scorpion-tail chain sickle: the blade is an amber stinger with chitin segment seams, tail joints for a
    chain, an amber bead for a weight."""
    k = {"A": "legendary.3", "B": "legendary.3", "C": "legendary.2", "D": "legendary.1", "s": "legendary.1",
         "w": "parch.3", "W": "bronze.1", "g": "gold.4", "h": "gold.2", "c": "bronze.3", "x": "bronze.1",
         "k": "legendary.2", "K": "legendary.1", "y": "gold.5"}
    seams = (0, 1, ["........s", "......s..s", "....s"])
    return sickle(k, seams, (2, 14, ["y"]), chain=lambda i: "c" if i % 2 == 0 else "x")


def sickle_tundra():
    """Frost-claw chain sickle: a wolf claw ground to an edge, rime along the spine, white frost on the chain."""
    k = {"A": "frost.2", "B": "parch.5", "C": "parch.4", "D": "parch.3", "i": "frost.1", "w": "mp.1", "W": "mp.0",
         "g": "steel.2", "h": "steel.1", "c": "frost.2", "x": "frost.0", "k": "frost.2", "K": "frost.0"}
    rime = (0, 0, [".......i.i", "....i"])
    return sickle(k, rime, chain=lambda i: "c" if i % 2 == 0 else "x")


def sickle_mire():
    """Ash harvest chain sickle: soot-black blade split by an ember crack, charred handle, ash chain, ember weight."""
    k = {"A": "ash.4", "B": "ash.3", "C": "ash.2", "D": "ash.1", "e": "fire.1", "E": "fire.0", "w": "ash.2",
         "W": "ash.0", "g": "steel.1", "h": "steel.0", "c": "ash.3", "x": "ash.1", "k": "fire.1", "K": "fire.0"}
    crack = (0, 2, [".......eEe", "......e"])
    return sickle(k, crack, chain=lambda i: "c" if i % 2 == 0 else "x")


def sickle_deep():
    """Void-hook chain sickle: violet hook barbed at the tip, chain links that glow with void light."""
    k = {"A": "vio.3", "B": "vio.3", "C": "vio.2", "D": "vio.1", "w": "ink.5", "W": "ink.3", "g": "void.1",
         "h": "void.0", "c": "void.2", "x": "vio.0", "k": "vio.2", "K": "vio.0", "e": "void.2"}
    barb = (0, 5, ["....", "...A"])
    return sickle(k, barb, (3, 15, ["e"]), chain=lambda i: "c" if i % 2 == 0 else "x")


def sickle_belfry():
    """Hush executioner's chain sickle: bright steel with a gold-inlaid spine, black chain with gold links,
    a small gold bell for the weight."""
    k = {"A": "physical.2", "B": "gold.4", "C": "steel.2", "D": "steel.1", "w": "steel.1", "W": "ink.4",
         "g": "gold.4", "h": "gold.2", "c": "gold.4", "x": "ink.4", "k": "gold.4", "K": "gold.2", "b": "gold.1"}
    bell = (1, 13, [".kk", "kkK", ".b."])
    return sickle(k, bell, chain=lambda i: "c" if i % 2 == 0 else "x")


def sickle_resonant():
    """Resonant chain sickle: faceted cyan crystal blade on a gold handle, gold chain, crystal weight."""
    k = {"A": "cyan.5", "B": "cyan.4", "C": "cyan.3", "D": "cyan.2", "f": "cyan.1", "w": "gold.3", "W": "gold.1",
         "g": "gold.4", "h": "gold.2", "c": "gold.4", "x": "gold.1", "k": "cyan.4", "K": "cyan.2"}
    facets = (0, 1, ["..........f", ".......f", "....f"])
    return sickle(k, facets, chain=lambda i: "c" if i % 2 == 0 else "x")


# ========================================================================================= fan geometry
def fan_leaf(c: Canvas, px, py, R, rin, a0, a1, n, tone, rim=None, rim_w=1.0):
    """Paints an opened fan leaf: pixels with rin <= r <= R and a0 <= angle <= a1 around the rivet (px, py)
    (angles in degrees, 0 = right, 90 = up). n pleats; tone(k, r, a) -> key for pleat k (0 = first from
    a0), rim(k, a) -> key for the outer rim_w px."""
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - px, py - (y + 0.5)
            r = math.hypot(dx, dy)
            a = math.degrees(math.atan2(dy, dx))
            if a < a0 - 90:
                a += 360
            if r > R or r < rin or not (a0 <= a <= a1):
                continue
            k = min(n - 1, int((a - a0) / (a1 - a0) * n))
            key = rim(k, a) if (rim and r > R - rim_w) else tone(k, r, a)
            if key:
                c.set(x, y, key)


def fan_sticks(c: Canvas, px, py, r1, angles, key):
    """Guard sticks from the rivet out to r1 along the given angles."""
    for a in angles:
        for i in range(41):
            r = r1 * i / 40
            x = int(math.floor(px + r * math.cos(math.radians(a))))
            y = int(math.floor(py - r * math.sin(math.radians(a))))
            if 0 <= x < 16 and 0 <= y < 16 and c.get(x, y) is None:
                c.set(x, y, key(a) if callable(key) else key)


# ============================================================================================ war fans
# Rivet (v) at the lower-left (2,13); the fan opens 90 degrees, symmetric about the diagonal (mirror
# (x, y) <-> (15 - y, 15 - x)). R/r = rim (lit upper-left half / shaded lower-right half), a/b = pleats
# (lit / shaded, 15 degrees each), s = guard sticks between the rivet and the leaf.
WF_RIM = [(2, 1), (3, 1), (4, 1), (5, 1), (6, 2), (7, 2), (8, 3), (9, 3), (10, 4), (11, 5), (12, 6), (12, 7),
          (13, 8), (13, 9), (14, 10), (14, 11), (14, 12), (14, 13)]
WF_PIVOT = (2.5, 13.5)


def wf_angle(x, y):
    return math.degrees(math.atan2(WF_PIVOT[1] - (y + 0.5), x + 0.5 - WF_PIVOT[0]))


def war_fan(keys, pleat=None, rim=None, rin=4.6, sticks=True, n=8, ribs=None):
    """pleat(k, x, y) -> key or None (default alternating a/b); rim(i, x, y) -> key (default R/r)."""
    c = cv(keys)
    inside = set()
    for y in range(16):
        for x in range(16):
            r = math.hypot(x + 0.5 - WF_PIVOT[0], WF_PIVOT[1] - (y + 0.5))
            a = wf_angle(x, y)
            if not (-1 <= a <= 91) or x < 2 or y > 13:
                continue
            if r < rin:
                if sticks:
                    k = min(n - 1, max(0, int(a / (90.0 / n))))
                    c.set(x, y, "s" if k % 2 else "S")
                continue
            # inside the hand-drawn rim: every rim pixel bounds its row/column
            if any(rx == x and ry == y for rx, ry in WF_RIM):
                continue
            if x > max(rx for rx, ry in WF_RIM if ry == y) if any(ry == y for rx, ry in WF_RIM) else True:
                continue
            if y < min(ry for rx, ry in WF_RIM if rx == x) if any(rx == x for rx, ry in WF_RIM) else True:
                continue
            inside.add((x, y))
    for (x, y) in inside:
        k = min(n - 1, max(0, int(wf_angle(x, y) / (90.0 / n))))
        key = pleat(k, x, y) if pleat else None
        c.set(x, y, key or ("a" if k % 2 else "b"))
    if ribs:
        for ang in [90.0 * i / n for i in range(1, n)]:
            for i in range(80):
                r = rin + (12.6 - rin) * i / 79
                x = int(math.floor(WF_PIVOT[0] + r * math.cos(math.radians(ang))))
                y = int(math.floor(WF_PIVOT[1] - r * math.sin(math.radians(ang))))
                if (x, y) in inside:
                    c.set(x, y, ribs)
    for i, (x, y) in enumerate(WF_RIM):
        key = rim(i, x, y) if rim else None
        c.set(x, y, key or ("R" if x + y < 15 or (x - 2) < (13 - y) else "r"))
    if sticks:
        c.set(2, 13, "v")
    return c


def wf_out(i):
    """Pixel just outside rim pixel i (up for the upper half, right for the lower half)."""
    x, y = WF_RIM[i]
    return (x, y - 1) if wf_angle(x, y) >= 45 else (x + 1, y)


def wf_fields():
    """Trainee's war fan: iron plates, two of the pleats patched in ash wood (the money ran out), bronze rivet."""
    k = {"a": "steel.3", "b": "steel.2", "R": "steel.2", "r": "steel.1", "s": "wood.3", "S": "wood.1",
         "v": "bronze.3", "w": "wood.3", "W": "wood.2"}
    return war_fan(k, pleat=lambda k_, x, y: ("w" if k_ % 2 else "W") if k_ in (2, 5) else None)


def wf_rustwood():
    """Cog-rib war fan: a rusted gear's spokes opened into a fan; teeth stand off the rim, cog rivet."""
    k = {"a": "steel.2", "b": "rust.2", "R": "rust.3", "r": "rust.1", "s": "steel.1", "S": "steel.0",
         "v": "rust.3", "t": "rust.2"}
    c = war_fan(k)
    for i in range(1, len(WF_RIM) - 1, 3):
        c.set(*wf_out(i), "t")
    return c


def wf_dunes():
    """Dune brass war fan: sold as a sunshade, used against blades; a sun disc on the brass, sand-silk wrap,
    glass rivet."""
    k = {"a": "gold.4", "b": "bronze.2", "R": "bronze.3", "r": "bronze.1", "s": "parch.3", "S": "parch.2",
         "v": "frost.2", "y": "gold.5", "Y": "legendary.2"}
    c = war_fan(k)
    c.paint([".y.", "yyY", ".Y."], 6, 6)
    return c


def wf_tundra():
    """Frost-feather war fan: steel plates with white feathers tied to the rib ends, blue wrap, ice rivet."""
    k = {"a": "steel.3", "b": "steel.2", "R": "frost.1", "r": "frost.0", "s": "mp.1", "S": "mp.0",
         "v": "frost.2", "f": "parch.5", "F": "parch.3"}
    c = war_fan(k)
    for i, key in ((1, "f"), (5, "f"), (9, "F"), (13, "F"), (16, "F")):
        c.set(*wf_out(i), key)
    return c


def wf_mire():
    """Ash funeral fan: soot-grey plates, an ember-lit rim with one burnt-out notch, charred sticks."""
    k = {"a": "ash.3", "b": "ash.2", "R": "fire.1", "r": "fire.0", "s": "ash.1", "S": "ash.0", "v": "fire.2",
         "e": "fire.1"}
    c = war_fan(k)
    c.clear(10, 4)
    c.no_outline.add((10, 4))
    c.set(9, 5, "e")
    return c


def wf_deep():
    """Void-steel war fan: a black face that reflects nothing, split by a violet crack, void rivet."""
    k = {"a": "ink.4", "b": "ink.3", "R": "vio.2", "r": "vio.1", "s": "steel.1", "S": "steel.0", "v": "void.2",
         "x": "vio.3", "X": "vio.4"}
    c = war_fan(k)
    for x, y, key in ((4, 4, "x"), (5, 5, "X"), (6, 5, "x"), (7, 6, "x"), (8, 7, "X"), (8, 8, "x"), (9, 9, "x")):
        c.set(x, y, key)
    return c


def wf_belfry():
    """Bellwarden honour-guard fan: steel plates, a gold rim, the bell crest on the leaf, ruby rivet."""
    k = {"a": "steel.3", "b": "steel.2", "R": "gold.4", "r": "gold.2", "s": "ink.4", "S": "ink.3", "v": "hp.2",
         "g": "gold.5", "G": "gold.3", "h": "gold.1"}
    c = war_fan(k)
    c.paint([".g.", "gGG", "Ghh"], 6, 6)
    return c


def wf_resonant():
    """Resonant war fan: cyan crystal plates on gold sticks, gold rim and rivet, a lit facet on every plate."""
    k = {"a": "cyan.4", "b": "cyan.3", "R": "gold.5", "r": "gold.3", "s": "gold.3", "S": "gold.1", "v": "gold.5",
         "c": "cyan.5"}
    c = war_fan(k)
    for x, y in ((3, 3), (6, 4), (9, 6), (11, 9)):
        c.set(x, y, "c")
    return c


# =========================================================================================== twin fans
# Back fan: rivet (6,12), splayed up-left (60..150 degrees); front fan: rivet (5,14), to the right (-4..66) -
# a pair fanned out from one hand.
# Each is outlined on its own and composed back to front, so the front fan's outline separates the pair.
# Keys per fan: a/b pleats, R/r rim (lit/shaded), s/S sticks, v rivet.
TW_BACK = dict(px=6.0, py=12.0, R=9.0, rin=3.0, a0=60, a1=150, n=5)
TW_FRONT = dict(px=5.2, py=14.4, R=9.4, rin=3.2, a0=-4, a1=66, n=5)


def one_fan(keys, geo, pleat=None, rim=None, extra=None, notch=True):
    c = cv(keys)
    px, py, R, rin, a0, a1, n = (geo[k] for k in ("px", "py", "R", "rin", "a0", "a1", "n"))
    mid = (a0 + a1) / 2
    fan_leaf(c, px, py, R, rin, a0, a1, n,
             tone=lambda k, r, a: (pleat(k, r, a) if pleat else None) or ("a" if k % 2 else "b"),
             rim=lambda k, a: (rim(k, a) if rim else None) or ("R" if a >= mid else "r"))
    # scallops: a notch at the rim where every pleat folds, so each fan shows a pleated edge at 1x
    if notch:
        for i in range(1, n):
            ang = math.radians(a0 + (a1 - a0) * i / n)
            x, y = int(math.floor(px + (R - 0.4) * math.cos(ang))), int(math.floor(py - (R - 0.4) * math.sin(ang)))
            if 0 <= x < 16 and 0 <= y < 16:
                c.px[y][x] = None
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - px, py - (y + 0.5)
            r = math.hypot(dx, dy)
            a = math.degrees(math.atan2(dy, dx))
            if r < rin and a0 <= a <= a1:
                k = min(n - 1, int((a - a0) / (a1 - a0) * n))
                c.set(x, y, "s" if k % 2 else "S")
    vx, vy = int(math.floor(px + 0.6 * math.cos(math.radians(mid)))), int(math.floor(py - 0.6 * math.sin(math.radians(mid))))
    c.set(min(15, vx), min(15, vy), "v")
    if extra:
        extra(c)
    return c


def remap(c: Canvas, taken) -> Canvas:
    """Renames c's keys to letters not in `taken` (layers share one key table when composed)."""
    pool = [ch for ch in "ABCDEFGHIJKLMNPQRSTUVWXYZ0123456789abcdefghijklmnpqrstuvwxyz" if ch not in taken]
    used = sorted({k for row in c.px for k in row if k and k != OUTLINE})
    m = {k: pool[i] for i, k in enumerate(used)}
    out = Canvas({m[k]: c.keys[k] for k in used})
    for y in range(16):
        for x in range(16):
            k = c.px[y][x]
            out.px[y][x] = m.get(k, k) if k else None
    out.no_outline = set(c.no_outline)
    out.force_outline = set(c.force_outline)
    return out


def twin(back, front):
    taken = {k for row in front.px for k in row if k} | {OUTLINE}
    out = layered(remap(back, taken), front)
    out._done = True
    return out


def _dots(pts):
    return lambda c: [c.set(x, y, k) for x, y, k in pts if c.get(x, y) is not None]


def tf_fields():
    """Festival twin fans: undyed cotton with wildflower sprigs in front, the elder sister's rose-dyed fan behind."""
    kb = {"a": "cloth.3", "b": "cloth.2", "R": "wood.3", "r": "wood.1", "s": "wood.2", "S": "wood.1", "v": "bronze.3",
          "f": "parch.5"}
    kf = {"a": "parch.5", "b": "parch.3", "R": "wood.3", "r": "wood.1", "s": "wood.3", "S": "wood.1", "v": "bronze.3",
          "f": "mythic.2", "g": "xp.1", "y": "gold.5"}
    back = one_fan(kb, TW_BACK, extra=_dots([(3, 6, "f"), (6, 4, "f")]))
    front = one_fan(kf, TW_FRONT, extra=_dots([(10, 9, "f"), (11, 10, "g"), (12, 12, "y"), (9, 11, "g"), (8, 8, "f")]))
    return twin(back, front)


def tf_rustwood():
    """Saw-rib twin fans: thin saw blades set where the ribs should be - teeth stand off both rims - over
    rust-stained canvas."""
    kb = {"a": "rust.2", "b": "rust.1", "R": "steel.2", "r": "steel.1", "s": "steel.1", "S": "steel.0", "v": "rust.3",
          "t": "steel.2"}
    kf = {"a": "parch.3", "b": "parch.2", "R": "steel.3", "r": "steel.1", "s": "steel.2", "S": "steel.0", "v": "rust.3",
          "t": "steel.2", "u": "rust.2"}
    back = one_fan(kb, TW_BACK, extra=_dots([(2, 7, "t"), (4, 3, "t")]))
    front = one_fan(kf, TW_FRONT, extra=_dots([(9, 9, "u"), (11, 12, "u")]))
    front.paint(["..........t", "", "", "", "", "", "", "", "", "..............t"], 0, 4)
    front.set(13, 6, "t")
    return twin(back, front)


def tf_dunes():
    """Sand-silk twin fans: silk woven with glass dust, prism glints where the sun catches it; brass ribs."""
    kb = {"a": "gold.3", "b": "gold.2", "R": "bronze.3", "r": "bronze.1", "s": "bronze.2", "S": "bronze.1",
          "v": "frost.2", "p": "frost.2"}
    kf = {"a": "parch.4", "b": "parch.2", "R": "bronze.3", "r": "bronze.1", "s": "bronze.3", "S": "bronze.1",
          "v": "frost.2", "p": "frost.2", "q": "legendary.3", "c": "cyan.4"}
    back = one_fan(kb, TW_BACK, extra=_dots([(4, 5, "p")]))
    front = one_fan(kf, TW_FRONT, extra=_dots([(9, 8, "p"), (10, 8, "q"), (12, 11, "c"), (8, 11, "p")]))
    return twin(back, front)


def tf_tundra():
    """Snowflake twin fans: white silk with snowflakes cut clean through (the wind whistles in the holes),
    pale-blue fan behind, steel ribs."""
    kb = {"a": "frost.1", "b": "frost.0", "R": "parch.5", "r": "parch.3", "s": "steel.2", "S": "steel.1", "v": "frost.2"}
    kf = {"a": "parch.5", "b": "parch.4", "R": "frost.1", "r": "frost.0", "s": "steel.2", "S": "steel.1", "v": "frost.2",
          "c": "frost.1"}
    back = one_fan(kb, TW_BACK)
    front = one_fan(kf, TW_FRONT)
    for x, y in ((10, 9), (12, 11)):                 # cut-outs: a hole ringed by its frost edge
        front.clear(x, y)
        front.no_outline.add((x, y))
        for dx, dy in ((1, 0), (0, 1)):
            if front.get(x + dx, y + dy):
                front.set(x + dx, y + dy, "c")
    back.clear(4, 6)
    back.no_outline.add((4, 6))
    return twin(back, front)


def tf_mire():
    """Ember-silk twin fans: smouldering cloth that trails ash when thrown, burnt bites out of the rims."""
    kb = {"a": "ash.2", "b": "ash.1", "R": "fire.0", "r": "ash.0", "s": "ash.1", "S": "ash.0", "v": "fire.1"}
    kf = {"a": "cloth.1", "b": "cloth.0", "R": "fire.1", "r": "fire.0", "s": "ash.2", "S": "ash.0", "v": "fire.2",
          "e": "fire.1", "E": "fire.2"}
    back = one_fan(kb, TW_BACK)
    front = one_fan(kf, TW_FRONT, extra=_dots([(9, 9, "e"), (11, 11, "E"), (8, 12, "e")]))
    for c, (x, y) in ((front, (14, 11)), (front, (11, 6)), (back, (2, 6))):
        c.clear(x, y)
        c.no_outline.add((x, y))
    return twin(back, front)


def tf_deep():
    """Abyssal-scale twin fans: overlapping violet fish scales, a dark fan behind, void-lit rivets."""
    kb = {"a": "ink.4", "b": "ink.3", "R": "vio.1", "r": "vio.0", "s": "steel.1", "S": "steel.0", "v": "void.2"}
    kf = {"a": "vio.2", "b": "vio.1", "R": "vio.3", "r": "vio.1", "s": "steel.1", "S": "steel.0", "v": "void.2",
          "c": "vio.3", "C": "vio.4"}
    back = one_fan(kb, TW_BACK, extra=_dots([(3, 6, "v")]))
    front = one_fan(kf, TW_FRONT, extra=_dots([(9, 8, "C"), (10, 10, "c"), (12, 11, "c"), (8, 11, "c"), (11, 8, "c")]))
    return twin(back, front)


def tf_belfry():
    """Belfry dancer's twin fans: black lacquered silk, gold rims, the crimson fan behind, ruby tassels
    hanging from the rivets."""
    kb = {"a": "hp.1", "b": "hp.0", "R": "gold.4", "r": "gold.2", "s": "ink.4", "S": "ink.3", "v": "gold.4"}
    kf = {"a": "ink.4", "b": "ink.3", "R": "gold.4", "r": "gold.2", "s": "ink.5", "S": "ink.3", "v": "gold.5",
          "t": "hp.2", "T": "hp.1", "g": "gold.3"}
    back = one_fan(kb, TW_BACK)
    front = one_fan(kf, TW_FRONT, extra=_dots([(9, 9, "g"), (11, 11, "g")]))
    front.paint(["t", "T"], 3, 14)
    return twin(back, front)


def tf_resonant():
    """Resonant twin fans: cyan crystal silk on gold ribs, gold rims; the pair hums when parted."""
    kb = {"a": "cyan.3", "b": "cyan.2", "R": "gold.4", "r": "gold.2", "s": "gold.3", "S": "gold.1", "v": "cyan.5"}
    kf = {"a": "cyan.4", "b": "cyan.3", "R": "gold.5", "r": "gold.3", "s": "gold.3", "S": "gold.1", "v": "cyan.5",
          "c": "cyan.5"}
    back = one_fan(kb, TW_BACK, extra=_dots([(4, 5, "R")]))
    front = one_fan(kf, TW_FRONT, extra=_dots([(9, 8, "c"), (12, 11, "c"), (10, 11, "c")]))
    return twin(back, front)


# ============================================================================ legendary inventory icons
# Same skeletons as the family items (the 3D models in weapons_c_models.py follow the same layout), more
# ornament and a glow accent each. Used in GUIs / item frames / shelves (icon_contexts).
def ic_dune_thunder():
    """Dune Thunder: sand-leather lash on a brass grip, gold rings, three lightning-glass beads strung on the tail."""
    k = {"1": "parch.4", "2": "parch.2", "3": "parch.2", "n": "parch.1", "f": "gold.4", "F": "gold.2",
         "w": "bronze.3", "W": "bronze.1", "p": "gold.4", "P": "gold.2", "g": "gold.5", "l": "lightning.2",
         "L": "lightning.1", "m": "lightning.0", "t": "lightning.2"}
    rings = lambda i, x, y, cur: {2: "g", 4: "g"}.get(i)
    c = whip(k, (14, 0, ["lL", "Lm"]), (5, 12, ["g"]), pattern=rings)
    for x, y, key in ((9, 2, "l"), (9, 3, "L"), (10, 3, "m"), (12, 5, "l"), (12, 6, "m"), (11, 5, "L")):
        c.set(x, y, key)
    return c


def ic_breaking_note():
    """Breaking Note: white-gold grip, a lash split by cyan cracks at every plait, the tip a shard of a
    cracked bell lip."""
    k = {"1": "parch.5", "2": "parch.3", "3": "parch.3", "n": "parch.2", "f": "gold.5", "F": "gold.3",
         "w": "gold.4", "W": "gold.2", "p": "gold.5", "P": "gold.3", "c": "cyan.4", "C": "cyan.5",
         "b": "gold.4", "B": "gold.2", "d": "gold.1", "t": "gold.4"}
    cracks = lambda i, x, y, cur: {1: "c", 4: "c", 7: "C", 10: "c"}.get(i)
    c = whip(k, pattern=cracks)
    c.paint(["_bBd", "bBBd", ".Cd_"], 12, 0)
    c.clear(15, 2)
    return c


def ic_mire_reaper():
    """Mire Reaper: a broad soot-steel harvest sickle, a rusted chain, a small dead bell for the weight."""
    k = {"A": "steel.3", "B": "ash.4", "C": "ash.3", "D": "ash.2", "w": "ash.2", "W": "ash.0", "g": "rust.3",
         "h": "rust.1", "c": "rust.3", "x": "rust.1", "k": "rust.2", "K": "rust.1", "e": "fire.1", "b": "rust.0"}
    c = sickle(k, (0, 4, [".BD"]), (1, 13, [".kk", "kkK", ".b."]), chain=lambda i: "c" if i % 2 == 0 else "x")
    c.set(9, 2, "e")
    c.set(6, 3, "e")
    return c


def ic_pilgrims_breeze():
    """Pilgrim's Breeze: ash-wood ribs under wildflower silk, a green ribbon tied at the rivet."""
    k = {"a": "parch.5", "b": "parch.3", "R": "wood.3", "r": "wood.1", "s": "wood.3", "S": "wood.1", "v": "gold.4",
         "f": "mythic.2", "y": "gold.4", "g": "xp.2", "G": "xp.1"}
    c = war_fan(k)
    for x, y, key in ((5, 4, "f"), (8, 5, "y"), (10, 8, "f"), (7, 9, "g"), (4, 7, "y"), (11, 11, "f")):
        c.set(x, y, key)
    c.paint(["g", "gG", ".GG"], 1, 13)
    c.set(4, 15, "G")
    return c


def ic_snowfall_duet():
    """Snowfall Duet: two snowflake-cut silk fans, one white and one pale sky, on silver ribs."""
    kb = {"a": "parch.5", "b": "parch.3", "R": "steel.3", "r": "steel.1", "s": "steel.2", "S": "steel.1", "v": "frost.2"}
    kf = {"a": "frost.1", "b": "frost.0", "R": "steel.3", "r": "steel.1", "s": "steel.2", "S": "steel.1", "v": "frost.2",
          "c": "frost.2"}
    back = one_fan(kb, TW_BACK)
    front = one_fan(kf, TW_FRONT)
    for c_, pts in ((front, ((10, 9), (12, 11), (8, 11))), (back, ((4, 6), (5, 3)))):
        for x, y in pts:
            c_.clear(x, y)
            c_.no_outline.add((x, y))
    return twin(back, front)


def ic_last_dance():
    """Last Dance: black lacquered plates in a gold ceremonial rim, the belfry painted in gold across the leaf."""
    k = {"a": "ink.5", "b": "ink.3", "R": "gold.4", "r": "gold.2", "s": "ink.5", "S": "ink.3", "v": "gold.5",
         "g": "gold.4", "G": "gold.2", "h": "gold.5"}
    c = war_fan(k)
    c.paint([
        "..h..",
        "..g..",
        ".gGg.",
        ".gGg.",
        "gGGGg",
    ], 6, 4)
    return c


# ============================================================================================ registry
ITEMS = {}


def reg(name, fn, comment):
    ITEMS[name] = (fn, comment)


for _b, _fn in zip(BANDS, (whip_fields, whip_rustwood, whip_dunes, whip_tundra, whip_mire, whip_deep,
                           whip_belfry, whip_resonant)):
    reg(f"whip_{_b}", _fn, _fn.__doc__.strip().split("\n")[0] if _fn.__doc__ else _b)
for _b, _fn in zip(BANDS, (sickle_fields, sickle_rustwood, sickle_dunes, sickle_tundra, sickle_mire, sickle_deep,
                           sickle_belfry, sickle_resonant)):
    reg(f"chain_sickle_{_b}", _fn, _fn.__doc__.strip())
for _b in BANDS:
    _fn = globals().get(f"wf_{_b}")
    if _fn:
        reg(f"war_fan_{_b}", _fn, _fn.__doc__.strip())
    _fn = globals().get(f"tf_{_b}")
    if _fn:
        reg(f"twin_fans_{_b}", _fn, _fn.__doc__.strip())


for _name in ("dune_thunder", "breaking_note", "mire_reaper", "pilgrims_breeze", "snowfall_duet", "last_dance"):
    _fn = globals()[f"ic_{_name}"]
    reg(f"icon/{_name}", _fn, _fn.__doc__.strip() + " 16x16 inventory icon of the 3D legendary.")


def sprite_yaml(c: Canvas, comment: str) -> str:
    return c.sprite_yaml(comment).replace("tools/pack/art/weapons_a.py", "tools/pack/art/weapons_c.py")


def render(c: Canvas):
    sys.path.insert(0, str(ROOT / "tools" / "pack"))
    from wb_common import load_palette, to_image
    pal = load_palette()
    keys = dict(c.keys)
    keys.setdefault(OUTLINE, "ink.1")
    return to_image(c.rows(), {k: v for k, v in keys.items() if k != OUTLINE}, pal)


def main(argv=None):
    import argparse
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview", action="store_true")
    ap.add_argument("only", nargs="*")
    a = ap.parse_args(argv)
    OUT.mkdir(parents=True, exist_ok=True)
    groups = {}
    for name, (fn, comment) in ITEMS.items():
        if a.only and not any(name.startswith(p) for p in a.only):
            continue
        c = fn()
        used = {k for row in c.px for k in row if k}
        missing = used - set(c.keys) - {OUTLINE}
        if missing:
            raise SystemExit(f"{name}: undefined keys {sorted(missing)}")
        if not getattr(c, "_done", False):
            c = c.outlined()
        (OUT / f"{name}.yml").parent.mkdir(parents=True, exist_ok=True)
        (OUT / f"{name}.yml").write_text(sprite_yaml(c, comment), encoding="utf-8")
        groups.setdefault(name.rsplit("_", 1)[0] if name.split("_")[-1] in BANDS else "legendary", []).append((name, c))
    if a.preview:
        from wb_common import sheet
        for g, items in groups.items():
            p = sheet([(n, render(c)) for n, c in items], PREVIEW / f"{g}.png", title=g, cols=4)
            print(p.relative_to(ROOT))
    print(f"wrote {sum(len(v) for v in groups.values())} sprites to {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
