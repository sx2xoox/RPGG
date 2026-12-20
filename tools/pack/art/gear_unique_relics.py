"""The six deep mythic relics (content/items/builds_endgame.yml) as real 3D held objects.

Tier language: every other relic and accessory in the game is a flat 16x16 icon; a deep mythic is a modelled object
in the hand, on the ground and in a frame (the inventory keeps a 16x16 icon). On top of the legendary weapon rules
(real thickness, one asymmetric ornament, glow only on a small part) a mythic carries two marks of its own, in the
mythic rose ramp: a glowing core or fracture that belongs to its story, and *detached* rose fragments floating
off the object (an echo ring, sparks, frost motes) - the resonant band's "parts that float free" turned to the
mythic colour, so the tier reads at a glance at any distance.

    mythic_anvil_horn    모루뿔: the horn of the Cogvale anvil, broken off - a steel cone rising from a chunk of
                         anvil body, its fracture face glowing rose, a rose echo ring floating round the break
                         (the hammer that falls twice)
    mythic_slow_fuse     덜 탄 화승: a bronze spool of match cord, the loose end rising, charred, with a rose ember
                         and sparks drifting off it (it burns again when you think it is out)
    mythic_eaves_icicle  처마 고드름: an icicle hanging from a broken grey roof tile, a rose cold-core down its
                         length, frost motes floating beside it
    mythic_cracked_gong  깨진 징: the monastery band's bronze gong on a red cord, the crack glowing rose and the
                         second ring of its double toll floating behind it as a rose ghost rim
    mythic_rod_grip      피뢰침 손잡이: a copper lightning-rod finial, two glass insulators, the grip wound in
                         leather, the strike scar branching rose over the copper, sparks off the tip
    mythic_frost_rib     서리 앉은 부채살: one long bamboo fan rib, broken at the pivot, frost crystals grown along
                         it, a rose-lacquered tip and a curl of cold wind floating round it
"""
from __future__ import annotations

import json
import math

from hero_kit import HModel, metal, flat, tone, wrap, seg, diamond, catmull
from hero_designs import STEEL, BRIGHT, BRONZE, octagon_ring, octo
import hero_display as HDISP
import hero_weapons as HW
import misc_items
from wb_common import ROOT, SPRITES

MODEL_DIR = ROOT / "resourcepack" / "models" / "relic3d"
TEX_DIR = "item/relic3d"
ICON_DIR = "item/gear_unique"
CREDIT = "RESONA - authored with tools/pack/art/gear_unique.py (gear_unique_relics.py)"

MYTH = ["mythic.0", "mythic.1", "mythic.2", "mythic.3"]
GLOW = lambda t: "mythic.3" if (t.r == 0 or t.c == 0) else "mythic.2"   # noqa: E731
COPPER = ["rust.0", "rust.1", "bronze.2", "rust.3", "bronze.3"]
BAMBOO = ["dye_ochre.0", "dye_ochre.1", "dye_ochre.2", "dye_ochre.3", "parch.4"]
TILE = ["ink.2", "ink.4", "dye_slate.1", "dye_slate.2", "dye_slate.3"]
HEMP = ["dye_linen.0", "dye_linen.1", "dye_linen.2", "dye_linen.3"]

DESIGNS = {}
ICONS = {}


def relic(ident):
    def deco(fn):
        DESIGNS[ident] = fn
        return fn
    return deco


def mote(m, y, z, s, name, x=8.0, emission=13, mat=None):
    diamond(m, y, z, s, s * 1.2, mat or (lambda t: "mythic.3" if t.c + t.r < 2 else "mythic.2"), x=x, name=name,
            emission=emission)


# ============================================================================ models
@relic("mythic_anvil_horn")
def anvil_horn():
    m = HModel("mythic_anvil_horn")
    # the chunk of anvil body it broke from (the grip): a squat steel block with the waist step
    m.add((6.0, 0.0, 4.8), (10.0, 3.0, 11.2), metal(STEEL, 2), name="body_chunk")
    m.add((6.2, 3.0, 9.2), (9.8, 3.4, 11.0), flat("steel.3"), name="face_edge")
    m.add((6.6, -1.6, 5.8), (9.4, 0.0, 10.2), metal(STEEL, 1), name="body_waist")
    # fracture face on the -Z side of the chunk, glowing
    m.add((6.1, 0.2, 4.65), (9.9, 2.8, 4.8), GLOW, emission=12, name="fracture")
    # the horn: square-section cone rising and curving toward +Z, hammer facets lit on the upper side
    pts = catmull([(8.6, 2.4), (9.0, 5.0), (9.8, 8.0), (11.0, 10.6), (12.4, 12.4), (13.6, 13.4)], step=1.0)
    n = len(pts) - 1
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        th = 3.0 - 2.6 * (i / max(1, n - 1)) ** 0.9

        def mat(t, i=i):
            if not t.side:
                return "steel.2"
            if t.c == 0:
                return "physical.1"                             # hammer-polished edge
            return "steel.1" if t.c == t.w - 1 else "steel.3"
        seg(m, a, b, th, mat, xt=th, over=0.3, name=f"horn{i}")
    # the crack running up the horn (both broad faces)
    for xs in (8.0 - 1.55, 8.0 + 1.45):
        seg(m, (8.7, 2.6), (9.9, 8.2), 0.35, GLOW, x=xs, xt=0.12, over=0.0, name=f"crack{xs:.1f}", emission=12)
    # echo ring floating round the break, tilted, and two rose chips falling from it
    octagon_ring(m, 1.2, 8.0, 3.6, 0.35, flat("mythic.2"), x=8.0, xt=0.35, name="echo", n=12, phase=0, emission=12)
    mote(m, -2.4, 4.6, 0.5, "chip0")
    mote(m, -1.6, 11.6, 0.4, "chip1")
    m.hold = (8.0, 1.0, 8.0)
    return m, "Anvil Horn: broken steel anvil horn on a chunk of anvil body, glowing fracture and crack, rose echo ring"


@relic("mythic_slow_fuse")
def slow_fuse():
    m = HModel("mythic_slow_fuse")
    # bronze spool (axis X): two cheeks and the core with the match cord wound on
    for z0, nm in ((5.0, "cheek_a"), (10.2, "cheek_b")):
        octo(m, (5.2, 0.0, z0), (10.8, 5.6, z0 + 0.8), metal(BRONZE, 2), "z", name=nm)
    octo(m, (6.0, 0.6, 5.8), (10.0, 5.0, 10.2), wrap(HEMP, 2, pitch=0.5, lean=0.0, axis="z"), "z", name="coil")
    m.add((7.6, 2.4, 4.6), (8.4, 3.2, 11.4), metal(BRONZE, 3), name="axle")
    # the loose end rising in an S, hemp -> charred -> ember
    pts = catmull([(10.0, 4.0), (11.2, 6.2), (10.4, 8.6), (8.6, 10.4), (8.4, 12.6), (9.6, 14.2)], step=0.9)
    n = len(pts) - 1
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        if i < n - 3:
            mat = wrap(HEMP, 2 if i % 2 else 1, pitch=0.5, lean=1.0)
        else:
            mat = tone(["ink.1", "ink.2", "ash.1"], 1 if i < n - 1 else 2)
        seg(m, a, b, 0.75, mat, xt=0.75, over=0.25, name=f"cord{i}")
    p = pts[-1]
    diamond(m, p[1] + 0.3, p[0] + 0.3, 0.7, 0.9, lambda t: "fire.2" if t.c + t.r < 2 else "mythic.2", name="ember", emission=14)
    # sparks drifting up and away
    for i, (dy, dz, s) in enumerate(((1.8, 1.4, 0.4), (3.0, -0.4, 0.32), (2.4, 2.8, 0.28))):
        mote(m, p[1] + dy, p[0] + dz, s, f"spark{i}", mat=lambda t, i=i: "fire.2" if i == 0 else "mythic.3")
    m.hold = (8.0, 2.6, 8.0)
    return m, "Slow Fuse: bronze spool of match cord, the loose end charred with a rose ember and drifting sparks"


@relic("mythic_eaves_icicle")
def eaves_icicle():
    m = HModel("mythic_eaves_icicle")
    # broken roof tile: a curved grey tile (two stepped boxes) with a broken edge, a dusting of snow on top
    m.add((6.2, 12.0, 4.0), (9.8, 13.0, 12.0), metal(TILE, 3), name="tile")
    m.add((5.6, 12.4, 4.0), (6.2, 13.4, 12.0), metal(TILE, 2), name="tile_lip_a")
    m.add((9.8, 12.4, 4.0), (10.4, 13.4, 12.0), metal(TILE, 2), name="tile_lip_b")
    m.add((6.2, 13.0, 4.6), (9.8, 13.4, 10.6), flat("physical.2"), name="snow")
    m.add((6.0, 11.4, 9.6), (10.0, 12.0, 12.0), metal(TILE, 1), name="tile_broken")
    # the icicle: tapering ice hanging from under the tile, a slight kink, a rose cold core inside
    pts = [(7.4, 12.0), (7.5, 9.6), (7.2, 7.0), (7.4, 4.6), (7.1, 2.4), (7.2, 0.4)]
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        th = 2.6 - 0.45 * i
        seg(m, a, b, th, lambda t: ("holy.2" if t.c == 0 or t.d == "up" else ("frost.2" if t.c < t.w / 2 else "frost.1"))
            if t.side else "frost.2", xt=th, over=0.25, name=f"ice{i}")
    seg(m, (7.4, 11.6), (7.2, 3.0), 0.5, GLOW, xt=2.9, over=0.0, name="core", emission=11)
    diamond(m, -0.2, 7.2, 0.6, 0.7, flat("holy.2"), name="tip")
    # a second, smaller icicle and frost motes floating beside
    seg(m, (10.0, 12.0), (10.1, 9.2), 1.0, lambda t: "frost.2" if t.c == 0 else "frost.1", xt=1.0, name="small_ice")
    for i, (y, z, s) in enumerate(((8.6, 11.8, 0.45), (5.4, 10.6, 0.35), (3.0, 4.2, 0.4))):
        mote(m, y, z, s, f"mote{i}", mat=lambda t, i=i: "holy.2" if (i == 1 and t.c + t.r < 2) else ("mythic.3" if t.c + t.r < 2 else "mythic.2"))
    m.hold = (8.0, 12.4, 8.0)
    m.family = "tome"
    return m, "Eaves Icicle: icicle hanging from a broken grey roof tile, a rose cold core, frost motes floating beside"


@relic("mythic_cracked_gong")
def cracked_gong():
    m = HModel("mythic_cracked_gong")
    cy, cz, r = 6.0, 8.0, 5.6

    def face(t):
        if not t.side:
            return "bronze.2"
        d = math.hypot(t.z - cz, t.y - cy)
        # the crack: from the rim at upper right toward the centre, stepping
        k = (t.z - cz) - (t.y - cy) * 0.6
        if d > 1.2 and abs(k - 0.4 * math.sin(d * 2.0)) < 0.35 and t.y > cy - 0.5 and t.z > cz:
            return "mythic.3"
        if d < 1.6:
            return "bronze.3" if (t.z - cz) - (t.y - cy) < 0 else "bronze.2"
        if d > r - 0.9:
            return "bronze.3" if t.y > cy else "bronze.1"
        if abs(d - 3.2) < 0.3:
            return "bronze.1"                                     # hammered ring
        return "gold.3" if (t.z - cz) + (t.y - cy) * -1 < -1.5 else "bronze.2"
    rows = []
    for i in range(int(r * 4)):
        y0 = cy - r + i * 0.5
        hw = math.sqrt(max(0.0, r * r - (y0 + 0.25 - cy) ** 2))
        hw = max(0.5, math.floor(hw * 2 + 0.5) / 2)
        rows.append((y0, y0 + 0.5, hw))
    for y0, y1, hw in rows:
        m.add((7.6, y0, cz - hw), (8.4, y1, cz + hw), face, name=f"disc{y0:g}")
    # rim lip: the gong's turned-back edge, thicker
    octagon_ring(m, cy, cz, r - 0.2, 0.7, metal(BRONZE, 2), x=8.0, xt=1.6, name="rim", n=16, phase=0)
    # glowing crack strip on both faces (keeps the glow on its own element)
    for xs in (7.55, 8.45):
        seg(m, (cz + 1.0, cy + 1.0), (cz + 4.6, cy + 3.3), 0.35, GLOW, x=xs, xt=0.1, over=0.0, name=f"crack{xs}", emission=12)
    # the red cord through two holes at the top, knotted, a tassel
    for zz in (cz - 1.6, cz + 1.6):
        seg(m, (zz, cy + r - 0.6), (cz, cy + r + 2.6), 0.45, flat("hp.1"), xt=0.45, name=f"cord{zz}")
    m.add((7.4, cy + r + 2.2, cz - 0.6), (8.6, cy + r + 3.4, cz + 0.6), wrap(["hp.0", "hp.1", "hp.2", "hp.3"], 1, pitch=0.4, lean=1.0),
          name="knot")
    m.add((7.6, cy + r - 1.6, cz - 3.4), (8.4, cy + r + 0.4, cz - 2.8), lambda t: "hp.2" if t.c % 2 else "hp.1", name="tassel")
    # the second toll: a rose ghost rim floating behind the gong (+X, offset down-right)
    octagon_ring(m, cy - 0.8, cz + 1.0, r + 0.4, 0.3, flat("mythic.2"), x=9.9, xt=0.25, name="echo", n=16, phase=0, emission=12)
    mote(m, cy - r - 0.6, cz + 3.2, 0.45, "drop")
    m.hold = (8.0, cy, 8.0)
    m.family = "tome"
    return m, "Cracked Gong: bronze gong on a red cord, a rose-glowing crack, the double toll as a floating rose ghost rim"


@relic("mythic_rod_grip")
def rod_grip():
    m = HModel("mythic_rod_grip")

    def copper(t):
        if t.d == "up":
            return "bronze.3"
        if not t.side:
            return "rust.1"
        if t.c == 0:
            return "bronze.3"
        return "rust.2" if t.c < t.w - 1 else "rust.1"
    # grip: the cut rod wound with dark leather, a copper ferrule each end
    m.add((7.2, -2.0, 7.2), (8.8, 4.0, 8.8), wrap(["ink.2", "leather.0", "leather.1", "leather.2"], 2, pitch=0.6, lean=0.8), name="grip")
    for y0 in (-2.6, 4.0):
        m.add((6.9, y0, 6.9), (9.1, y0 + 0.6, 9.1), metal(COPPER, 3), name=f"ferrule{y0}")
    # rod up to the finial
    m.add((7.4, 4.6, 7.4), (8.6, 13.0, 8.6), copper, name="rod")
    # two glass insulators (bulbous, pale green glass)
    for y0 in (6.2, 9.6):
        octo(m, (6.9, y0, 6.9), (9.1, y0 + 1.1, 9.1), lambda t: "xp.3" if t.r == 0 or t.d == "up" else ("xp.2" if t.c < t.w / 2 else "uncommon.1"),
             "y", name=f"insulator{y0}")
    # finial: a tapering point with a ball below it
    octo(m, (7.1, 13.0, 7.1), (8.9, 14.4, 8.9), metal(COPPER, 3), "y", name="ball")
    for i, (y0, y1, h) in enumerate(((14.4, 15.6, 0.55), (15.6, 16.8, 0.38), (16.8, 17.8, 0.22))):
        m.add((8 - h, y0, 8 - h), (8 + h, y1, 8 + h), metal(BRIGHT, 3), name=f"point{i}")
    # strike scar: a branching Lichtenberg figure over the copper (both broad sides), glowing rose
    branches = [((8.0, 4.8), (8.0, 12.8)), ((8.0, 7.0), (6.6, 5.6)), ((8.0, 10.4), (9.6, 11.8)), ((8.0, 12.0), (6.8, 13.0))]
    for xs in (7.35, 8.65):
        seg(m, *branches[0], 0.3, GLOW, x=xs, xt=0.1, over=0.0, name=f"scar{xs}", emission=12)
    for j, (a, b) in enumerate(branches[1:]):
        seg(m, a, b, 0.3, GLOW, x=8.0, xt=1.35, over=0.0, name=f"branch{j}", emission=12)
    # sparks off the tip
    for i, (y, z, s) in enumerate(((18.6, 9.4, 0.4), (17.6, 6.0, 0.35), (19.4, 7.4, 0.3))):
        mote(m, y, z, s, f"spark{i}")
    m.hold = (8.0, 1.0, 8.0)
    return m, "Rod Grip: copper lightning-rod finial with glass insulators, leather-wound grip, rose strike scar and sparks"


@relic("mythic_frost_rib")
def frost_rib():
    m = HModel("mythic_frost_rib")
    # the rib: a long thin bamboo slat, wider at the pivot end, tapering, a slight curve
    pts = catmull([(8.0, -2.0), (8.2, 3.0), (8.8, 8.0), (9.8, 12.6), (11.0, 16.4)], step=1.2)
    n = len(pts) - 1
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        th = 1.5 - 0.8 * i / max(1, n - 1)
        last = i >= n - 2
        seg(m, a, b, th, (lambda t: "mythic.2" if t.c else "mythic.3") if last else
            (lambda t: ("parch.4" if t.c == 0 else ("dye_ochre.3" if t.c < t.w - 1 else "dye_ochre.2")) if t.side else "dye_ochre.3"),
            xt=0.5, over=0.25, name=f"rib{i}")
    # broken pivot end: a rivet hole and a splintered end
    m.add((7.6, -2.6, 7.3), (8.4, -1.6, 8.7), flat("dye_ochre.1"), name="pivot_end")
    m.add((7.5, -1.4, 7.7), (8.5, -0.8, 8.3), flat("ink.1"), name="rivet_hole")
    seg(m, (7.4, -2.6), (7.0, -3.8), 0.4, flat("dye_ochre.2"), xt=0.4, name="splinter")
    # frost crystals grown along the rib (alternate sides), white-blue
    for i, k in enumerate((2, 4, 6, 8)):
        if k >= len(pts):
            continue
        z, y = pts[k]
        sg = 1 if i % 2 else -1
        diamond(m, y + 0.4, z + sg * 0.9, 0.75 - 0.08 * i, 0.9, lambda t: "holy.2" if t.c + t.r < 2 else ("frost.2" if t.c < t.w - 1 else "frost.1"),
                name=f"crystal{i}")
    # a curl of cold wind floating round the upper rib (rose-white arc segments)
    arc = catmull([(12.4, 9.0), (13.2, 11.6), (12.2, 13.8), (10.0, 14.4), (8.4, 13.2)], step=1.2)
    for i, (a, b) in enumerate(zip(arc, arc[1:])):
        if i % 2 == 0:
            seg(m, a, b, 0.35, flat("mythic.3" if i < 2 else "frost.2"), x=8.6, xt=0.3, over=0.05, name=f"wind{i}", emission=12)
    mote(m, 6.0, 5.6, 0.4, "mote0", mat=lambda t: "frost.2")
    m.hold = (8.0, 0.0, 8.0)
    return m, "Frost-Rimed Rib: a single bamboo fan rib broken at the pivot, frost crystals, rose tip, a floating curl of wind"


# ============================================================================ icons (16x16, misc_items language)
M = {"m": "mythic.3", "M": "mythic.2", "n": "mythic.1"}

ICON_ART = {
    "mythic_anvil_horn": ([
        "..............m.",
        "...........WS...",
        ".........WSSs...",
        "........WSSs....",
        ".......WSSs.....",
        "......WSSss.....",
        "......WSmss.....",
        ".....WSSmss.....",
        "..M..WSmSss.M...",
        ".M..SSmSSssss.M.",
        "M...WSSSSSsss..M",
        ".M..DDDDDDDDd.M.",
        "..M...DDDDd..M..",
        "...MMMMMMMMMM...",
        "......m.........",
    ], dict(W="physical.1", S="steel.3", s="steel.2", D="steel.1", d="steel.0", **M),
        "Anvil Horn: a broken steel anvil horn rising from a chunk of anvil body; a rose crack up its face and the\n"
        "rose echo ring of the hammer that falls twice round the break.", "mM"),
    "mythic_slow_fuse": ([
        "..........m.....",
        "........m...m...",
        "..........FM....",
        ".........kk.....",
        "........kh......",
        "........hH......",
        ".........hH.....",
        "...GGG....hH....",
        "..GgGGGhhhH.....",
        "..GgcCcCcCcG....",
        "..GgCcCcCcCG....",
        "..GgcCcCcCcG....",
        "..GgCcCcCcCG....",
        "..GgGGGGGGGd....",
        "...ddd..........",
    ], dict(G="bronze.3", g="bronze.2", d="bronze.1", c="dye_linen.2", C="dye_linen.1", h="dye_linen.2",
            H="dye_linen.1", k="ink.2", F="fire.2", **M),
        "Slow Fuse: a bronze spool of match cord; the loose end rises, burns black and ends in a rose ember with\n"
        "sparks drifting off it.", "m"),
    "mythic_eaves_icicle": ([
        "................",
        "..WWWWWWWWWW....",
        ".TTTTTTTTTTTt...",
        "..tttttttttt....",
        "...IIfI..If.....",
        "...IMfI..If.....",
        "...IMff...f..m..",
        "....Mf..........",
        "....IMf.....m...",
        "....IMf.........",
        ".....Mf.........",
        ".....If...m.....",
        ".....I..........",
        ".....I..........",
    ], dict(W="physical.2", T="dye_slate.2", t="dye_slate.1", I="holy.2", f="frost.1", **M),
        "Eaves Icicle: an icicle hanging under a snow-dusted grey roof tile, a rose cold core down its length and\n"
        "rose frost motes floating beside it.", "m"),
    "mythic_cracked_gong": ([
        "......rrr.......",
        ".....r.k.r......",
        "....GGGGGGG.....",
        "...GgggggMgG....",
        "..GgYgggMggdG...",
        "..GgggBBMggdG.m.",
        "..GgggBmgggdG..m",
        "..GgggBBgggdG..m",
        "..GggggggggdG..m",
        "...GgggggggdG.m.",
        "....GddddddG....",
        ".....GGGGGG.mmm.",
        "...h............",
        "...h............",
    ], dict(G="bronze.3", g="bronze.2", d="bronze.1", B="gold.4", Y="gold.4", r="hp.1", k="hp.2", h="hp.2", **M),
        "Cracked Gong: a bronze gong on a red cord, a rose crack from the rim to the boss and the rose ghost rim of\n"
        "its second toll floating behind it.", "m"),
    "mythic_rod_grip": ([
        "........m.......",
        ".......W..m.....",
        "......mW........",
        ".......C........",
        "......CCc.......",
        ".......M........",
        "......gGg.......",
        ".......M........",
        "......gGg.......",
        ".......CM.......",
        "......FFF.......",
        "......LlL.......",
        "......lLl.......",
        "......LlL.......",
        "......FFF.......",
    ], dict(W="physical.2", C="bronze.3", c="rust.2", g="xp.2", G="xp.3", F="bronze.2", L="leather.2",
            l="leather.1", **M),
        "Rod Grip: a copper lightning-rod finial with two green glass insulators, the grip wound in leather; the\n"
        "rose strike scar runs up the copper and sparks fly off the point.", "m"),
    "mythic_frost_rib": ([
        "...........mM...",
        "..........mM....",
        ".....m...BBb.m..",
        ".........Bb.....",
        "...m...IBb......",
        "......BBbI......",
        ".....IBb........",
        ".....Bb.........",
        "....BbI.........",
        "....Bb..........",
        "...IBb..........",
        "...Bb...........",
        "...BK...........",
        "...b............",
    ], dict(B="parch.4", b="dye_ochre.2", I="holy.2", K="ink.1", **M),
        "Frost-Rimed Rib: a single long bamboo fan rib broken at the pivot, frost crystals grown along it, a\n"
        "rose-lacquered tip and rose motes of the cold wind round it.", "m"),
}


class Icon(misc_items.Icon):
    @property
    def sprite(self):
        return f"{ICON_DIR}/{self.id}"


def icon(ident):
    rows, keys, note, noline = ICON_ART[ident]
    rows = list(rows) + ["................"] * (16 - len(rows))
    return Icon(ident, [r.ljust(16, ".") for r in rows], keys, note, noline=noline)


# ============================================================================ build
def build(ident, pal):
    m, comment = DESIGNS[ident]()
    m.display = HDISP.display_for(getattr(m, "family", "bellhammer"), m.hold, None)
    m.build(pal)
    m.ident = ident
    return m, comment


def build_all(pal, only, preview_only, preview):
    out = []
    for ident in DESIGNS:
        if only and ident not in only:
            continue
        m, comment = build(ident, pal)
        ic = icon(ident)
        px = ic.pixels()
        keys = {k: v for k, v in ic.keys.items() if k != "o"}
        HW.sheet(m, pal, px, keys).save(preview / f"{ident}.png")
        if not preview_only:
            MODEL_DIR.mkdir(parents=True, exist_ok=True)
            (MODEL_DIR / f"{ident}.json").write_text(json.dumps(m.to_json(f"resona:{TEX_DIR}/{ident}", CREDIT), indent=1) + "\n",
                                                    encoding="utf-8")
            p = SPRITES / TEX_DIR / f"{ident}.yml"
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(m.sprite_text(comment).replace("tools/pack/art/hero_weapons.py", "tools/pack/art/gear_unique.py"),
                         encoding="utf-8")
            sp = SPRITES / ICON_DIR / f"{ident}.yml"
            sp.parent.mkdir(parents=True, exist_ok=True)
            sp.write_text(ic.yaml().replace("misc_items.py (hand-drawn rows)", "gear_unique.py (gear_unique_relics.py)"),
                          encoding="utf-8")
        lo, hi = m.bounds()
        print(f"{ident}: {len(m.boxes)} boxes, atlas {m.size}, y {lo[1]:.1f}..{hi[1]:.1f}, z {lo[2]:.1f}..{hi[2]:.1f}")
        out.append((ident, m, px, keys))
    return out


def yml_entries():
    lines = []
    for ident in DESIGNS:
        lines += [f"  relic/{ident}:", "    type: model", f"    model: relic3d/{ident}",
                  f'    textures: {{"0": {{sprite: {TEX_DIR}/{ident}}}, particle: {{sprite: {ICON_DIR}/{ident}}}}}',
                  f"    icon: {{sprite: {ICON_DIR}/{ident}}}", "    icon_contexts: [gui, fixed, on_shelf]"]
    return lines
