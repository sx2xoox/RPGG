"""Endgame unique weapons (docs/modules/diversity_builds.md 3.1, commit 8ecbcc4): the ten alternate legendaries and
the two new class-set weapons, each with its own 3D model built with the hero kit on its family frame (same hold
point, length and asymmetric-ornament slot as band_a / band_b / band_c, so hero_display fits them unchanged).

Every design follows its name and flavour text first (a pot lid, a barracks door, fish-market knives ...), then the
legendary standard of the band weapons: real thickness on every part, one asymmetric ornament, glow only on one
small part (legendary orange or the item's own element), no dot noise. Set weapons carry the set-teal accent.

Registered into band_reg.DESIGNS with batch "u" and their redrawn icons in band_reg.ICONS; gear_unique.py builds
them (models/weapon3d/<id>.json, sprites/item/weapon3d/<id>.yml, icons, previews, items/gear_unique.yml).
"""
from __future__ import annotations

import dataclasses
import math

from band_reg import *  # noqa: F401,F403
from band_reg import reg, ICONS
from band_a import (SS_HOLD, SX, shield, straps, arming_sword, dagger_hilt, pair, _lo, cord_knots, curve_chain,
                    shape_round, edge_bevel as _eb)  # noqa: F401
from band_b import (BS_HOLD, BZ, octo_bell, staff_shaft, TOME_HOLD, Y1, Z0, Z1, book, both_boards, corners)
from band_c import (THONG, WHIP_HOLD, stock, end_dir, along, thick_at, CS_HOLD, sickle_haft,
                    sickle_chain, WF_HOLD, WPZ, WPY, war_fan, fold, twin)
from band_e import (tome, glyph, motes, both, ledge, half_box, coil, where, handle, tube, fan_leaf, fan_ribs, fan_guards,
                    fan_butt, pleat, strands, twin_of, turned, scallop, disc, FPY, FAN_HOLD, WHIP_HOLD as COIL_HOLD)
from band_g import DAGGER, blade, daggers_of, grip, keen, poly
from armor_icons import outline

R_ICON = R_DIR = None  # noqa


def icon(ident, rows, keys):
    """Register a 16x16 icon drawn without outline: armor_icons.outline adds the ink.1 line ('*' forces one,
    '_' keeps a pixel empty), canvas-edge pixels become outline."""
    rows = [r.ljust(16, ".") for r in rows] + ["." * 16] * (16 - len(rows))
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), ident
    px = outline(rows)
    used = set("".join(px)) - {".", "o"}
    missing = used - set(keys)
    assert not missing, f"{ident}: icon keys {sorted(missing)}"
    ICONS[ident] = (px, {k: v for k, v in keys.items() if k in used})


CAST = ["ink.1", "ink.2", "ink.3", "ink.4", "ink.5", "ink.6"]         # cast iron, soot black -> worn grey
OAK = ["wood.0", "wood.1", "wood.2", "wood.3"]
HEMP = ["dye_linen.0", "dye_linen.1", "dye_linen.2", "dye_linen.3"]
STRAW = ["dye_ochre.0", "dye_ochre.1", "dye_ochre.2", "dye_ochre.3", "parch.4"]
BAMBOO = ["dye_moss.1", "dye_ochre.1", "dye_ochre.2", "dye_ochre.3", "parch.4"]
NAVY = ["ink.2", "dye_indigo.0", "dye_indigo.1", "dye_indigo.2", "dye_indigo.3"]
TAR = ["ink.1", "ink.2", "wood.0", "wood.1", "wood.2"]
PAPER = ["parch.2", "parch.3", "parch.4", "parch.5", "physical.2"]
BRASS = ["bronze.1", "gold.2", "gold.3", "gold.4", "gold.5"]
COPPER = ["rust.0", "rust.1", "bronze.2", "rust.3", "bronze.3"]


# ============================================================================ sword and shield
@reg("pot_lid", "sword_shield", "u")
def pot_lid():
    """냄비 뚜껑 - Hagen's pot lid: a round cast-iron pot lid for a shield - rolled rim, a raised dome stepped twice,
    sixty years of soot rubbed back to grey iron on the rim and the dome's shoulder, one hammered dent, a steam
    vent that still glows like a pot on the boil, and a brass knob on a riveted iron bracket at the centre. On the
    back the handle he drove through it: a leather strap with a brass buckle. The sword is the extra he threw in -
    a plain broad camp blade on a twine grip with a kitchen hanging ring for a pommel."""
    m = HModel("pot_lid")
    cz, top, r = 8.0, 5.0, 6.0
    cy = top - r

    def face(t, v, u, hw):
        d = math.hypot(t.z - cz, t.y - cy)
        lit = (t.z - cz) + (t.y - cy) * -1.0 < 0          # upper-left half catches the light
        if d > r - 0.6:
            return "ink.6" if lit else "ink.4"            # rolled rim, rubbed bright
        if d > r - 1.1:
            return "ink.2"                                # the groove inside the rim
        # hammered dent low right: a short lit arc over a dark crescent
        if 0.0 < (t.z - cz) - 2.4 < 1.6 and -3.6 < t.y - cy < -2.2:
            return "ink.5" if t.y - cy > -2.9 else "ink.1"
        return "ink.4" if lit else "ink.3"

    def back(t, v, u, hw):
        d = math.hypot(t.z - cz, t.y - cy)
        return "ink.3" if d > r - 0.6 else ("ink.2" if int((t.z + t.y) * 2) % 5 else "ink.1")
    shield(m, cz, top, 2 * r, shape_round(r), face, back=back, rim=("ink.6", "ink.4"))

    def dome(t, v, u, hw):
        d = math.hypot(t.z - cz, t.y - cy)
        lit = (t.z - cz) - (t.y - cy) < 0
        if d > 3.6:
            return "ink.6" if lit else "ink.4"            # the dome's shoulder, worn bright
        return "ink.5" if lit else "ink.3"
    shield(m, cz, top - 1.5, 9.0, shape_round(4.5), dome, rim=("ink.5", "ink.3"), xs=SX + 1.0, depth=0.5, name="dome")
    shield(m, cz, top - 3.0, 6.0, shape_round(3.0), lambda t, v, u, hw: "ink.4" if (t.z - cz) - (t.y - cy) < 0 else "ink.3",
           rim=("ink.5", "ink.3"), xs=SX + 1.5, depth=0.4, name="crown")
    # steam vent (upper right of the dome): a slot glowing like the soup under it
    m.add((SX + 1.45, cy + 2.6, cz + 2.4), (SX + 1.6, cy + 3.3, cz + 3.6), flat("fire.1"), emission=9, name="vent")
    m.add((SX + 1.5, cy + 2.75, cz + 2.65), (SX + 1.65, cy + 3.15, cz + 3.35), flat("fire.2"), emission=11, name="vent_core")
    # knob: iron bracket, brass knob with a legendary-orange enamel button
    m.add((SX + 1.9, cy - 0.5, cz - 1.6), (SX + 2.4, cy + 0.5, cz + 1.6), metal(CAST, 4), name="bracket")
    for zz in (cz - 1.3, cz + 1.3):
        m.add((SX + 2.4, cy - 0.25, zz - 0.25), (SX + 2.6, cy + 0.25, zz + 0.25), flat("ink.6"), name=f"rivet{zz:g}")
    octo(m, (SX + 2.4, cy - 1.0, cz - 1.0), (SX + 3.6, cy + 1.0, cz + 1.0), metal(BRASS, 2), "x", name="knob")
    m.add((SX + 3.6, cy - 0.45, cz - 0.45), (SX + 3.85, cy + 0.45, cz + 0.45), gem(AMBER, "legendary.3"), name="knob_enamel")
    straps(m, cz, (cy + 1.2, cy - 2.2), ramp=LEATHER, buckle=BRONZE)
    # the sword thrown in: broad plain camp blade, twine grip, flat iron bar guard, hanging ring pommel
    arming_sword(m, _eb(IRON, 6.25, 9.75, band=0.5, base=3, hot=3),
                 lambda t: ("steel.2" if t.c in (0, t.w - 1) else "steel.3") if t.d in ("east", "west") else "steel.3",
                 metal(IRON, 2), wrap(TWINE, 2, pitch=0.75, lean=0.6), None, y1=18.5, hw=1.75)
    m.add((7.1, 0.4, 5.6), (8.9, 1.6, 10.4), metal(CAST, 4), name="guard_bar")
    m.add((7.25, -7.0, 7.25), (8.75, -6.25, 8.75), metal(IRON, 2), name="pommel_cap")

    def link(t):
        if t.c in (0, t.w - 1) or t.r in (0, t.h - 1):
            return "steel.3" if t.r == 0 else "steel.2"
        return None
    m.add((7.8, -9.4, 7.0), (8.2, -7.0, 9.0), link, name="hang_ring")
    m.hold = SS_HOLD
    return m, "Pot Lid: cast-iron pot lid shield with a stepped dome, glowing steam vent and brass knob; plain camp sword"


icon("pot_lid", [
    "..........ll....",
    ".........lWl....",
    "....RRRRlWsl....",
    "..RRaaaaRWsRR...",
    ".RaabbbbbWsbaR..",
    ".RabbccfWsxbaR..",
    "RabbcGGgWscbbaR.",
    "RabcGHHWsGgcbaR.",
    "RabcGgWsgGgcbaR.",
    "RabbcGWsgGcbbaR.",
    ".RabbtWscbbbaR..",
    ".RaabtTbbbbaaR..",
    "..RRaTTaaaRR....",
    "....RRRRRR......",
    "...kk...........",
    "..k.k...........",
], {"R": "ink.6", "a": "ink.4", "b": "ink.3", "c": "ink.5", "f": "fire.1", "x": "fire.2", "G": "gold.3",
    "H": "gold.4", "g": "gold.2", "W": "physical.1", "s": "steel.2", "l": "steel.3", "t": "parch.3", "T": "parch.2",
    "k": "steel.2"})


@reg("barracks_door", "sword_shield", "u")
def barracks_door():
    """막사 문짝 - the barracks door torn off its hinges on the night of the siege: a tall plank door for a shield -
    five oak planks with dark seams, two iron strap hinges across the front ending in arrowheads, the hinge barrels
    and a bent pin still on the back edge, a ring pull, and a barred peep window that still shows the candle of
    the eleven who hid behind it (the glow). A Z-brace on the inside. The sword is a camp arming sword of the
    belfry watch: bright steel, bronze guard, a small bronze bell for a pommel."""
    m = HModel("barracks_door")
    cz, top, H, hw0 = 8.0, 6.0, 15.5, 4.75

    def door(v):
        return hw0 if v > 0.5 else hw0 - 0.5

    def face(t, v, u, hw):
        z = t.z - cz + hw0
        # strap hinges: two iron bands across, tapering to an arrowhead at the free (-Z) end
        for hv in (2.6, 12.0):
            if abs(v - hv) < 0.55 and z > 1.6 - abs(v - hv) * 1.2:
                return "steel.2" if v < hv else "steel.1"
        if 2.0 < v < 4.6 and abs(t.z - cz) < 1.5:      # peep window frame (the glow box sits on it)
            return "ink.1"
        if (z % 1.9) < 0.4:
            return "wood.0"                               # plank seams
        col = int(z // 1.9)
        return ("wood.2", "wood.1", "wood.2", "wood.1", "wood.2")[col % 5] if v < H - 1.0 else "wood.1"

    def back(t, v, u, hw):
        z = t.z - cz + hw0
        if abs((z - 0.8) - (H - v) * 0.52) < 0.7 and 3.0 < v < H - 3.0:
            return "wood.3"                               # the Z brace
        if abs(v - 3.0) < 0.6 or abs(v - (H - 3.0)) < 0.6:
            return "wood.2"
        return "wood.0" if (z % 1.9) < 0.4 else "wood.1"
    shield(m, cz, top, H, door, face, back=back, rim=("wood.3", "wood.1"))
    # window glow and bars
    m.add((SX + 1.0, top - 4.5, cz - 1.25), (SX + 1.05, top - 2.1, cz + 1.25), flat("legendary.2"), emission=10, name="window")
    for zz in (cz - 0.55, cz + 0.45):
        m.add((SX + 1.0, top - 4.6, zz), (SX + 1.35, top - 2.0, zz + 0.3), metal(STEEL, 1), name=f"bar{zz:g}")
    m.add((SX + 1.0, top - 2.1, cz - 1.5), (SX + 1.3, top - 1.7, cz + 1.5), metal(STEEL, 2), name="window_lintel")
    # hinge barrels on the +Z edge (the door's hanging side) with one bent pin
    for hv in (2.6, 12.0):
        y = top - hv
        m.add((SX - 0.1, y - 0.9, cz + hw0 - 0.2), (SX + 1.1, y + 0.9, cz + hw0 + 0.8), metal(BLACKIRON, 3), name=f"barrel{hv}")
    seg(m, (cz + hw0 + 0.3, top - 1.7), (cz + hw0 + 1.2, top + 0.2), 0.35, metal(STEEL, 2), x=SX + 0.5, xt=0.35, name="bent_pin")
    # ring pull (front, opposite the hinges)
    octagon_ring(m, top - 8.5, cz - 2.6, 0.9, 0.3, metal(BLACKIRON, 3), x=SX + 1.2, xt=0.35, name="pull", n=8)
    m.add((SX + 1.0, top - 7.9, cz - 2.85), (SX + 1.3, top - 7.3, cz - 2.35), metal(BLACKIRON, 3), name="pull_plate")
    straps(m, cz, (top - 5.5, top - 10.0))
    arming_sword(m, _eb(BRIGHT, 6.5, 9.5, band=0.5, base=2, hot=3),
                 lambda t: ("steel.2" if abs(t.z - 8) < 0.26 else "steel.3") if t.d in ("east", "west") else "physical.1",
                 metal(BRONZE, 2), wrap(DARKLEATHER, 2, pitch=1.0, lean=0.5), None, y1=20.5)
    m.add((7.1, 0.25, 5.2), (8.9, 1.75, 10.8), metal(BRONZE, 2), name="guard_bar")
    bell(m, 8.0, -9.0, 8.0, 2.2, 2.4, metal(BRONZE, 3), lip=metal(BRONZE, 2), name="pommel_bell")
    m.hold = SS_HOLD
    return m, "Barracks Door: oak plank door shield with strap hinges, glowing barred peep window; belfry arming sword"


icon("barracks_door", [
    "............l...",
    "...........lWl..",
    "..DdDdDdD.lWsl..",
    "..ssssssssWsl...",
    ".BDdDyyddWsdDB..",
    "..DdDyydWsDdD...",
    "..DdDdDWsDdDd...",
    "..DdDdWsdDdDd...",
    "..DdDqWsdDdDd...",
    "..DdDdQdDqqDd...",
    "..DdDtdDqdqDd...",
    ".BssstTsssssB...",
    "..sssTTsssss....",
    "..DdDdDdDdDd....",
    "...gg...........",
    "...GG...........",
], {"D": "wood.2", "d": "wood.1", "s": "steel.2", "B": "steel.1", "y": "legendary.2", "W": "physical.1",
    "l": "steel.3", "q": "steel.1", "Q": "bronze.2", "t": "leather.2", "T": "leather.1", "g": "bronze.3", "G": "bronze.1"})


# ============================================================================ daggers
def _fish_hilt(m, F):
    """Salt-bleached wooden scales with three brass rivets, brass bolster and heel."""
    r = F.r
    m.add((8 - r, F.g0, 8 - r - 0.2), (8 + r, F.y0 - 0.6, 8 + r + 0.2), grain(["parch.1", "parch.2", "parch.3", "parch.4"], 2, seed=4), name="scales")
    m.add((8 - r - 0.2, F.g0 - 0.6, 8 - r - 0.5), (8 + r + 0.2, F.g0, 8 + r + 0.6), metal(BRASS, 2), name="heel")
    m.add((8 - r - 0.2, F.y0 - 0.8, 8 - r - 0.6), (8 + r + 0.2, F.y0 + 0.3, 8 + r + 0.6), metal(BRASS, 3), name="bolster")
    for k in range(3):
        turned(m, F.g0 + 0.7 + k * 1.35, 8, 0.65, 0.65, 2 * r + 0.3, flat("gold.4"), rot=0, name=f"rivet{k}")


def _filleting(m, F=DAGGER):
    """Long and thin, straight back, the edge sweeping up into a fine point; sea sheen along the hone."""
    F = dataclasses.replace(F, y1=15.6)
    shape = poly([(0, -0.55, 0.5), (0.1, -0.72, 0.5), (0.55, -0.62, 0.5), (0.85, -0.2, 0.48), (1, 0.36, 0.42)])
    blade(m, F, shape, (keen("cyan.5", "steel.2"), lambda p: "holy.2" if p.lit else "steel.3", None), side="steel.3", inset=(0, 0.26, 0.5))
    _fish_hilt(m, F)
    seg(m, (7.7, F.g0 - 0.4), (6.7, F.g0 - 2.6), 0.35, flat("parch.2"), xt=0.3, name="tag_cord")
    m.add((7.7, F.g0 - 5.0, 5.7), (8.3, F.g0 - 2.4, 7.5), lambda t: "hp.1" if t.side and 1 <= t.c <= t.w - 2 and 1 <= t.r <= 3 else ("wood.3" if t.r == 0 else "wood.2"), name="tag")


def _gutting(m, F=DAGGER):
    """Short heavy deba: wide heel, black forged back, the edge curving to the point; a fish-scale charm."""
    F = dataclasses.replace(F, y1=10.4)
    shape = poly([(0, -0.6, 0.72), (0.07, -1.35, 0.74), (0.3, -1.3, 0.74), (0.7, -0.75, 0.7), (1, 0.45, 0.6)])

    def flank(p):
        if p.a > 0.62:
            return "ink.4" if (int(p.y * 2) + int(p.z * 2)) % 5 else "ink.5"          # forge scale left on the back
        return "steel.3" if p.a < 0.4 else "steel.2"
    blade(m, F, shape, (keen("physical.2", "ink.3"), flank, None), side="steel.2", inset=(0, 0.2, 0.5))
    _fish_hilt(m, F)
    turned(m, F.g0 - 1.9, 8, 1.7, 1.7, 0.7, crystal, name="scale_charm", emission=6)


daggers_of("fishmonger_knives", _filleting, "long filleting knife and heavy gutting knife, riveted handles, auction tag", second=_gutting, batch="u")


icon("fishmonger_knives", [
    "..............c.",
    ".............cW.",
    "............cWs.",
    "...........cWs..",
    "..........cWs...",
    ".........cWs....",
    "........cWs.....",
    ".......gWs......",
    "......Gg........",
    ".....hHt..ss....",
    "....hHh.sSSs....",
    "...hHh.TtsSs....",
    "..hHh..tTt......",
    "..Hh..rRr.......",
    "......rR........",
    "................",
], {"c": "cyan.4", "W": "physical.1", "s": "steel.2", "S": "steel.3", "g": "gold.4", "G": "gold.3", "h": "parch.3",
    "H": "parch.2", "t": "parch.2", "T": "parch.1", "r": "wood.2", "R": "hp.1"})


def _crow(m, F=DAGGER):
    """까마귀 부리 - a glossy black crow's beak for a blade, thick at the root and hooked at the tip, a honed grey lower
    edge; the guard is the crow's brow with one glowing eye and a ruff of feathers, black leather below."""
    k = F.y0
    pts = catmull([(8.7, k), (8.6, k + 3.0), (8.0, k + 6.4), (6.6, k + 9.4), (4.6, k + 11.2), (3.2, k + 10.9), (2.6, k + 9.7)], step=0.8)
    n = len(pts) - 1
    for i, (p, q) in enumerate(zip(pts, pts[1:])):
        u = i / max(1, n - 1)
        th = 3.5 - 2.9 * u ** 1.15

        lying = abs(q[0] - p[0]) > abs(q[1] - p[1])

        def mat(t, u=u, i=i, lying=lying):
            if t.d not in ("east", "west"):
                return "ink.5" if u < 0.8 else "steel.3"
            zz = 1 - t.v if lying else (t.u if t.d == "west" else 1 - t.u)              # 0 = honed (inner) side
            if zz < 0.2:
                return "physical.2"
            if zz < 0.36:
                return "steel.2"
            if zz > 0.8:
                return "mp.2" if i % 5 else "frost.1"                                  # blue gloss on the ridge
            return "ink.4" if zz < 0.6 else "ink.3"
        seg(m, p, q, th, mat, xt=0.5 + th * 0.32, over=0.35, name=f"beak{i}")
    m.add((7.0, k + 1.6, 8.4), (9.0, k + 2.1, 9.7), flat("ink.1"), name="nostril")
    m.add((6.9, k - 0.9, 6.9), (9.1, k + 0.9, 10.4), metal(["ink.1", "ink.2", "ink.3", "ink.4", "ink.5"], 2), name="brow")
    turned(m, k + 0.1, 8.5, 1.1, 1.1, 2.7, flat("hp.2"), name="eye", emission=11)
    for j, (dz, dy) in enumerate(((3.6, 1.6), (4.3, 0.2), (3.8, -1.2), (-2.6, -1.4), (-2.9, -0.2))):
        seg(m, (8.6, k - 0.2), (8.4 + dz, k - 0.3 + dy), 1.0 - 0.1 * (j % 3), lambda t: "mp.1" if t.c == 0 else ("ink.4" if t.c == 1 else "ink.2"), x=8.0 + 0.12 * (j % 2), xt=0.5,
            name=f"feather{j}")
    grip(m, F, wrap(["ink.1", "ink.3", "ink.4", "ink.5"], 1, pitch=0.9, lean=0.7), metal(BLACKIRON, 3))
    turned(m, F.g0 - 1.5, 8, 1.7, 1.7, 1.6, metal(BLACKIRON, 3), name="pommel")
    seg(m, (8.0, F.g0 - 1.8), (9.4, F.g0 - 4.6), 1.0, lambda t: "mp.1" if t.c == 0 else "ink.3", xt=0.35, name="pommel_feather")


daggers_of("crow_beaks", _crow, "hooked glossy black beaks, feather ruff, a glowing eye", batch="u")


icon("crow_beaks", [
"................",
"..bbb......bbb..",
".bVVbb....bbVVb.",
".bbbVb....bVbbb.",
"..k.bb....bb.k..",
".....bb..bb.....",
"......bbbb......",
".....fLbbLf.....",
"....ffLLLLff....",
"...LLL....LLL...",
"..LLL......LLL..",
".SSS........SSS.",
".SrS........SrS.",
"..S..........S..",
], {"b": "ink.4", "V": "rare.1", "k": "steel.3", "L": "ink.3", "f": "vio.1", "S": "ink.5", "r": "hp.2"})


# ============================================================================ tomes
@reg("observatory_log", "tome", "u")
def observatory_log():
    """천문대 관측 일지 - the dune observatory junior's logbook, open at tonight's page: navy cloth boards with brass
    corners, a star chart on the left leaf and a compass rose on the right, the top corners scorched by a lightning
    strike, loose note slips out of the fore edge, a pencil on the spine - and the static that never left the book:
    a small bolt standing over the pages (the glow)."""
    STARS = ((0.22, 0.24), (0.42, 0.16), (0.6, 0.3), (0.52, 0.5), (0.74, 0.58), (0.34, 0.68))

    def scorch(u, v):
        k = (1 - u) + v
        return "ink.1" if k < 0.2 else ("ash.1" if k < 0.27 else None)

    def chart(u, v):
        if scorch(u, v):
            return scorch(u, v)
        if not (0.1 < u < 0.92 and 0.07 < v < 0.8):
            return None
        for a, b in STARS:
            if abs(u - a) < 0.05 and abs(v - b) < 0.035:
                return "gold.5"
        for (a, b), (c, d) in zip(STARS, STARS[1:]):
            L = math.dist((a, b), (c, d))
            k = ((u - a) * (c - a) + (v - b) * (d - b)) / L ** 2
            if 0 < k < 1 and math.dist((u, v), (a + (c - a) * k, b + (d - b) * k)) < 0.022:
                return "gold.2"
        return "dye_indigo.1"

    def rose(u, v):
        if scorch(u, v):
            return scorch(u, v)
        dz, dy = (u - 0.5) * 0.72, v - 0.38
        d = math.hypot(dz, dy)
        a = math.degrees(math.atan2(dz, dy)) % 90
        if abs(d - 0.27) < 0.022:
            return "gold.2"
        return "gold.3" if d < 0.23 and min(a, 90 - a) < 26 * (1 - d / 0.24) else None

    def extras(m):
        for i, (y, w, c) in enumerate(((2.6, 1.7, "parch.5"), (8.4, 1.3, "physical.1"), (10.6, 1.9, "parch.4"))):
            half_box(m, 1 if i != 1 else -1, (8.3, y, 8.6), (8.45, y + 1.8, 9.4 + w), lambda t, c=c: "ink.4" if t.r == 1 and t.d in ("east", "west") else c, f"slip{i}")
        m.add((10.4, -0.6, 7.6), (11.2, 13.0, 8.4), lambda t: "parch.4" if t.y > 12.2 else ("ink.2" if t.y < 0 else "lightning.0"), name="pencil")
        m.add((10.2, 5.2, 7.2), (11.4, 6.2, 8.8), metal(LEATHER, 2), name="pencil_strap")
    bolt = ["...bb.", "..bb..", ".bab..", ".baab.", "..ab..", ".ab...", ".b...."]
    m = tome("observatory_log", cover=ledge("dye_indigo.1", "dye_indigo.3", "dye_indigo.0", "gold.3"), spine=metal(NAVY, 2),
             metal_mat=metal(BRASS, 2), ribbon=tone(["leather.1", "leather.2", "leather.3"], 1), left=chart, right=rose, lines=("dye_indigo.2", "gold.2"),
             sign=both(glyph(bolt, {"a": "holy.2", "b": "lightning.2"}, cell=0.66),
                       motes("lightning.1", [(13.0, 6.0), (12.2, 10.6), (7.0, 5.6), (6.4, 10.0)])),
             extra=extras)
    return m, "Observatory Log: navy logbook open at a star chart and a compass rose, scorched corners, slips, a bolt over the page"


icon("observatory_log", [
    "................",
    "..kkBBBBBBBBG...",
    "..kNNNNNNNNNWw..",
    "..BNNsNNNNsNWw..",
    "..BNNNaAaNNNw...",
    "..BNNaNjNaNNWw..",
    "..BNAAjJjAANW...",
    "..BNNaNjNaNNWw..",
    "..BNNNaAaNNyw...",
    "..BNsNNNNNy.w...",
    "..BNNNNNsNNyw...",
    "..GNNNNNNNNNw...",
    "..GGBBBBBBBGw...",
    "...p............",
    "...p............",
], {"k": "ink.1", "B": "dye_indigo.1", "N": "dye_indigo.2", "G": "gold.3", "W": "parch.5", "w": "parch.3",
    "s": "gold.4", "a": "gold.2", "A": "gold.3", "j": "gold.4", "J": "legendary.2", "y": "lightning.1",
    "p": "lightning.0"})


@reg("confiscated_hymnal", "tome", "u")
def confiscated_hymnal():
    """압수한 찬송가 - the silent order's hymnal the knights carried off as evidence: black boards, gold corners, open
    at staves that hold no notes (music without words), one leaf struck out in red by the clerk, the violet silence
    seal hanging over the page (the glow), and the knights' evidence tag still tied to the fore edge on red string."""
    def staves(u, v):
        for b in (0.14, 0.4, 0.66):
            for k in range(4):
                if abs(v - b - 0.045 * k) < 0.012 and 0.1 < u < 0.92:
                    return "ink.4"
        return "parch.5" if 0.08 < u < 0.92 and 0.1 < v < 0.9 else None

    def struck(u, v):
        if 0.12 < u < 0.92 and abs(v - 0.16 - 0.62 * (u - 0.12) / 0.8) < 0.028:
            return "hp.1"
        return staves(u, v)

    def seal(m):
        octagon_ring(m, 9.6, 8.0, 2.7, 0.55, metal(VSTEEL, 4), x=3.9, xt=0.6, name="seal_ring", emission=5)
        turned(m, 9.6, 8.0, 2.5, 2.5, 0.8, flat("vio.3"), x=3.6, name="seal", emission=11)
        turned(m, 9.6, 8.0, 1.5, 1.5, 1.1, flat("vio.5"), x=3.6, name="seal_core", emission=13)
        seg(m, (6.1, 11.5), (9.9, 7.7), 0.5, flat("ink.1"), x=3.1, xt=0.3, over=0.2, name="seal_bar")

    def tag(t):
        if t.d in ("east", "west"):
            if t.r in (1, 2) and 1 <= t.c <= 2:
                return "hp.1"
            if t.r in (4, 6) and 1 <= t.c <= t.w - 2:
                return "ink.4"
            return "parch.4" if t.r else "parch.5"
        return "parch.3"

    def extras(m):
        half_box(m, 1, (8.9, 0.4, 9.7), (9.2, 0.7, 11.6), flat("hp.1"), "string")
        half_box(m, 1, (8.9, -3.6, 10.6), (9.2, 0.6, 13.2), tag, "tag")
    m = tome("confiscated_hymnal", cover=ledge("ink.2", "ink.5", "ink.0", "gold.3"), spine=metal(BLACKIRON, 2), metal_mat=metal(GOLD, 3),
             ribbon=tone(["vio.0", "vio.1", "vio.2"], 1), left=staves, right=struck, lines=("ink.4", "ink.4"),
             sign=both(seal, motes("vio.4", [(13.2, 5.8), (12.8, 10.6), (6.2, 5.4), (6.0, 10.4)])), extra=extras)
    return m, "Confiscated Hymnal: black hymnal open at empty staves, a leaf struck out in red, violet silence seal, evidence tag"


icon("confiscated_hymnal", [
    "................",
    "..GKKKKKKKKKG...",
    "..KkkkkkkkkkPp..",
    "..KkkkgGkkkkPp..",
    "..KkkgGgdkkkPp..",
    "..KkkgGgdkkkPp..",
    "..KkgGGgddkkPp..",
    "..KkkkkkkkkVVv..",
    "..KkkkkkkkkVvv..",
    "..KkkkkkkkkkPp..",
    "..KkkkkkkkkkPpr.",
    "..GKKKKKKKKKGr..",
    "............TTt.",
    "............TRt.",
    "............Ttt.",
], {"G": "gold.3", "K": "ink.4", "k": "ink.3", "P": "parch.4", "p": "parch.3", "g": "gold.4", "d": "ink.5",
    "V": "vio.3", "v": "vio.2", "r": "hp.1", "T": "parch.4", "t": "parch.3", "R": "hp.1"})


# ============================================================================ bellstaves
@reg("lighthouse_pole", "bellstaff", "u")
def lighthouse_pole():
    """등불곶 장대 - the Lamp Cape keeper's pole: a sea-bleached driftwood pole bound with tarred rope, a brass lantern
    cage at its head with a glowing amber flame behind four glass panes and a little brass roof and ring, and on
    the brass gallows arm under it the ship's bell he rang into the fog (bronze, rope bell-pull hanging from the
    clapper). A cork float tied on with twine for the asymmetry."""
    m = HModel("lighthouse_pole")
    staff_shaft(m, grain(["ash.2", "ash.3", "parch.2", "parch.3"], 2, seed=5), wrap(TAR, 2, pitch=0.75, lean=0.6), y1=24.0,
                foot=metal(BRASS, 2))
    for yy in (-8.0, 10.0, 16.5):
        m.add((7.1, yy, 7.1), (8.9, yy + 1.0, 8.9), wrap(TWINE, 2, pitch=0.5, lean=1.0), name=f"rope{yy}")
    # lantern cage on the head
    m.add((6.4, 24.0, 6.4), (9.6, 24.8, 9.6), metal(BRASS, 3), name="lamp_base")
    m.add((7.0, 24.8, 7.0), (9.0, 27.6, 9.0), lambda t: "lightning.2" if t.r < 2 else ("legendary.3" if t.r < t.h - 2 else "legendary.2"),
          emission=14, name="lamp_flame")
    m.add((6.6, 24.8, 6.6), (9.4, 27.6, 9.4),
          lambda t: ("gold.3" if t.c in (0, t.w - 1) else None) if t.side else None, name="lamp_posts")
    m.add((6.2, 27.6, 6.2), (9.8, 28.2, 9.8), metal(BRASS, 3), name="lamp_roof0")
    m.add((6.9, 28.2, 6.9), (9.1, 28.8, 9.1), metal(BRASS, 3), name="lamp_roof1")

    def link(t):
        if t.c in (0, t.w - 1) or t.r in (0, t.h - 1):
            return "gold.4" if t.r == 0 else "gold.3"
        return None
    m.add((7.8, 28.8, 7.2), (8.2, 30.0, 8.8), link, name="lamp_ring")
    # gallows arm and the ship's bell
    m.add((7.4, 22.8, 8.6), (8.6, 23.6, 14.6), metal(BRASS, 3), name="arm")
    seg(m, (8.6, 19.6), (11.6, 22.9), 0.6, metal(BRASS, 2), xt=0.7, name="brace")
    m.add((7.75, 21.8, BZ - 0.25), (8.25, 22.9, BZ + 0.25), metal(BRASS, 2), name="hanger")
    octo_bell(m, 8.0, 16.6, BZ, ((0.0, 0.6, 2.2), (0.6, 2.4, 1.8), (2.4, 3.9, 1.5), (3.9, 4.6, 1.0), (4.6, 5.2, 0.55)),
              lambda i: metal(BRONZE, 3 if i == 0 else 2))
    m.add((7.6, 15.6, BZ - 0.4), (8.4, 16.7, BZ + 0.4), metal(BRONZE, 1), name="clapper")
    m.add((7.8, 12.2, BZ - 0.2), (8.2, 15.6, BZ + 0.2), wrap(TWINE, 2, pitch=0.5, lean=1.0), name="bell_pull")
    m.add((7.5, 11.0, BZ - 0.5), (8.5, 12.2, BZ + 0.5), wrap(TWINE, 1, pitch=0.4, lean=0.0), name="bell_pull_knot")
    # cork float on the -Z side
    m.add((7.75, 13.0, 6.0), (8.25, 16.6, 6.4), flat("parch.2"), name="float_twine")
    m.add((7.2, 10.8, 5.4), (8.8, 13.0, 7.0), lambda t: "parch.3" if t.r < 2 else ("parch.2" if t.r < t.h - 1 else "parch.1"),
          name="float")
    m.add((7.15, 11.6, 5.35), (8.85, 12.2, 7.05), flat("hp.1"), name="float_band")
    m.hold = BS_HOLD
    return m, "Lamp Cape Pole: driftwood pole with tarred rope, glowing brass lantern on top, ship's bell, cork float"


icon("lighthouse_pole", [
    "..........r.....",
    ".........GGG....",
    ".........FYF....",
    "........GFyFb...",
    "........GGGG.b..",
    ".......dd...BBb.",
    "......dd....BBB.",
    ".....tt....BBBBb",
    "....dd.....bbbb.",
    "...dd.......p...",
    "..tt........P...",
    ".dd.............",
    "dd..............",
    "G...............",
], {"r": "gold.4", "G": "gold.3", "F": "gold.2", "Y": "lightning.2", "y": "legendary.2", "b": "gold.3",
    "d": "ash.3", "t": "ink.2", "B": "bronze.2", "p": "parch.3", "P": "parch.2"})


@reg("funeral_handbell", "bellstaff", "u")
def funeral_handbell():
    """늪 마을 요령 - the mire village bier bell on a staff: a dark lacquered pole wound with white mourning cloth, a
    bronze 요령 (ritual handbell with a forked prong crown) hanging from a black-iron hook arm, white paper flower
    streamers tied under the arm, and the ones who walk behind it: three pale spirit lights trailing off the bell
    on the -Z side (the glow, small)."""
    m = HModel("funeral_handbell")
    staff_shaft(m, metal(["ink.1", "ink.2", "wood.0", "wood.1"], 2), wrap(["common.1", "common.2", "physical.0", "physical.1"], 2,
                pitch=0.9, lean=0.6), y1=26.0, foot=metal(BLACKIRON, 2))
    # hook arm: a black iron crook bending out to +Z
    pts = catmull([(8.0, 25.0), (8.6, 27.4), (10.8, 28.4), (13.2, 27.8), (BZ, 26.2)], step=1.0)
    curve_chain(m, pts, 1.0, 0.7, metal(BLACKIRON, 3), name="crook")
    m.add((7.8, 23.4, BZ - 0.2), (8.2, 26.2, BZ + 0.2), flat("hp.1"), name="bell_cord")
    # 요령: bell with a forked prong crown above, bronze
    octo_bell(m, 8.0, 17.8, BZ, ((0.0, 0.5, 2.0), (0.5, 2.0, 1.7), (2.0, 3.4, 1.4), (3.4, 4.0, 0.95)),
              lambda i: metal(BRONZE, 3 if i == 0 else 2))
    m.add((7.6, 21.8, BZ - 0.3), (8.4, 23.4, BZ + 0.3), metal(BRONZE, 2), name="crown_stem")
    for dz in (-1.1, 0.0, 1.1):
        seg(m, (BZ, 22.6), (BZ + dz, 23.8 + (0.4 if dz == 0 else 0)), 0.35, metal(BRONZE, 3), xt=0.4, over=0.1, name=f"prong{dz}")
    m.add((7.6, 16.8, BZ - 0.4), (8.4, 17.9, BZ + 0.4), metal(BRONZE, 1), name="clapper")
    # paper flower streamers under the arm (white / pale pink strips)
    for i, (z, ln, c) in enumerate(((9.4, 6.0, "physical.1"), (10.4, 4.6, "mythic.3"), (11.4, 5.4, "physical.2"))):
        m.add((7.85, 27.2 - ln, z - 0.3), (8.15, 27.4, z + 0.3),
              lambda t, c=c: c if (t.r // 2) % 2 == 0 else ("common.2" if c != "mythic.3" else "mythic.2"), name=f"streamer{i}")
    octo(m, (7.2, 26.8, 9.6), (8.8, 28.4, 11.2), lambda t: "physical.2" if (t.c + t.r) % 3 else "mythic.3", "y", name="paper_flower")
    # spirit lights trailing behind (-Z side, falling back and down)
    for i, (z, y, s2) in enumerate(((10.6, 15.4, 0.75), (7.6, 13.8, 0.6), (5.0, 12.8, 0.45))):
        diamond(m, y, z, s2, s2 * 1.4, lambda t: "frost.2" if t.c + t.r < 2 else "frost.1", x=8.0, name=f"spirit{i}", emission=12)
    m.hold = BS_HOLD
    return m, "Mire Bier Bell: lacquered pole in mourning cloth, bronze ritual handbell with prong crown, paper streamers, spirit lights"


icon("funeral_handbell", [
    "..........kkk...",
    ".........k...k..",
    "........kfW..k..",
    "........fWf..r..",
    ".......kWf..bBb.",
    "......kk.w.bBBb.",
    ".....kk..W.bBBb.",
    "....kk...w.BBBBb",
    "...cc.......bb..",
    "..cc...s........",
    ".kk...s.........",
    "kk..s...........",
], {"k": "ink.2", "W": "physical.1", "w": "common.2", "f": "mythic.3", "r": "hp.1", "b": "bronze.3",
    "B": "bronze.2", "s": "frost.1", "c": "common.2"})


# ============================================================================ chain sickle
@reg("boatman_hook", "chain_sickle", "u")
def boatman_hook():
    """뱃사공 갈고리 - the mire ferryman's boathook on a chain: a wet black-oak haft with tarred rope grips, an iron
    boathook head (a straight spike out to +Z ahead of a deep back-curving hook with a barb), river-green slime on
    the hook's inner curve, and the chain he hauled other things with running to a small iron anchor; a drowned
    lantern-glass bead on the anchor ring is the one dim green light."""
    m = HModel("boatman_hook")
    sickle_haft(m, grain(["ink.1", "ink.2", "wood.0", "wood.1"], 2, seed=2), metal(BLACKIRON, 3), metal(BLACKIRON, 3),
                ring_face=("steel.2", "steel.1"))
    for y0 in (-4.6, 4.0):
        m.add((7.05, y0, 7.05), (8.95, y0 + 2.2, 8.95), wrap(TAR, 2, pitch=0.6, lean=1.0), name=f"tar{y0}")
    # spike straight up along the haft line past the socket, then the hook curving out and back down
    m.add((7.6, 11.5, 7.6), (8.4, 15.0, 8.4), metal(BLACKIRON, 3), name="spike")
    diamond(m, 15.2, 8.0, 0.55, 0.7, flat("steel.3"), name="spike_tip")
    pts = catmull([(8.0, 11.2), (11.0, 12.4), (14.0, 12.4), (16.0, 10.6), (16.6, 8.0), (15.6, 5.8), (13.8, 5.0)], step=1.3)
    n = len(pts) - 1
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        th = 2.0 - 1.1 * i / max(1, n - 1)

        def mat(t, i=i):
            if not t.side:
                return "steel.1"
            if t.v > 0.7:
                return "xp.1" if (t.c + i) % 4 else "xp.0"        # river slime on the inner curve
            if t.v < 0.22:
                return "steel.3"
            return "ink.5"
        seg(m, a, b, th, mat, xt=0.9, over=0.35, name=f"hook{i}")
    seg(m, pts[-1], (14.6, 6.6), 0.5, metal(STEEL, 3), xt=0.6, name="barb")
    pts2 = sickle_chain(m, ("steel.2", "steel.1"), metal(["ink.2", "steel.0", "steel.1"], 1))
    # small anchor: shank, stock, two flukes, ring with a drowned green glass bead
    wz, wy = 1.6, -12.4
    m.add((7.4, wy - 2.6, wz - 0.35), (8.6, wy + 0.6, wz + 0.35), metal(BLACKIRON, 3), name="anchor_shank")
    m.add((7.6, wy + 0.0, wz - 1.6), (8.4, wy + 0.5, wz + 1.6), metal(BLACKIRON, 2), name="anchor_stock")
    for sg in (1, -1):
        seg(m, (wz, wy - 2.4), (wz + sg * 1.8, wy - 1.4), 0.6, metal(BLACKIRON, 3), xt=1.0, name=f"fluke{sg}")
        diamond(m, wy - 1.1, wz + sg * 2.0, 0.5, 1.1, flat("steel.2"), name=f"fluke_tip{sg}")
    diamond(m, wy + 1.0, wz, 0.55, 0.8, lambda t: "xp.3" if t.c + t.r < 2 else "xp.2", name="glass_bead", emission=7)
    m.hold = CS_HOLD
    return m, "Ferryman's Boathook: black-oak haft with tar grips, iron spike and slimed hook, chain to a small anchor"


icon("boatman_hook", [
    "..........S.....",
    "......SsssSS....",
    ".....S..ss..S...",
    "....gg...s...S..",
    ".........sB..S..",
    "........ss...S..",
    ".......tt...gS..",
    "......tt...gg...",
    ".....ww.........",
    "....tt..........",
    "...ww...........",
    "..cc............",
    "..c.............",
    "..cc............",
    ".AaAa...........",
    "..A.............",
], {"S": "steel.2", "s": "ink.5", "g": "xp.1", "B": "steel.3", "t": "ink.2", "w": "wood.1", "c": "steel.1",
    "A": "ink.5", "a": "xp.2"})


# ============================================================================ twin fans
def _rat_fire(m, R, half, n, c, small):
    """One rat-fire fan: mulberry paper on bamboo, a soot rat running from the fire it carries on its tail, the hem
    eaten black with embers still alive in it."""
    paper = pleat("parch.5", "parch.4")

    def paint(i, r, u, z, y, t):
        edge = R - 0.9 - 0.9 * abs(math.sin(i * 2.3 + u * 2.6))
        if r > edge:
            return None
        if r > edge - 0.55:
            return "fire.2" if (i * 3 + int((u + 1) * 4)) % 4 == 0 else "fire.0"
        if r > edge - 1.5:
            return "ink.2"
        if r > edge - 2.1:
            return "rust.1"
        q, h = z / R, y / R - 0.6
        if (q + 0.08) ** 2 / 0.032 + h * h / 0.0085 < 1 or math.hypot(q - 0.14, h - 0.015) < 0.062 or math.hypot(q - 0.12, h - 0.085) < 0.034:
            return "gold.5" if math.hypot(q - 0.155, h - 0.03) < 0.016 else "ink.2"                 # body, head, ear, eye
        if 0.12 < q < 0.24 and abs(h - 0.01 + (q - 0.12) * 0.12) < 0.034 - (q - 0.12) * 0.2:
            return "ink.2"                                                                        # snout
        for leg in (-0.2, -0.13, 0.0, 0.07):
            if abs(q - leg - h * 0.35) < 0.018 and -0.145 < h < -0.05:
                return "ink.2"
        ty = 0.02 + 0.09 * math.sin((q + 0.24) * -9)
        if -0.52 < q < -0.24 and abs(h - ty) < 0.02:
            return "ink.3"                                                                        # tail
        d = math.hypot(q + 0.54, (h - 0.1) * 0.8)
        if d < 0.105:
            return "fire.2" if d < 0.05 else "fire.1"                                             # the fire at its end
        if r < R * 0.42:
            return "dye_ochre.2" if u < 0 else "dye_ochre.1"
        return paper(i, u)
    fan_leaf(m, R, R * 0.36, half, n, paint, **c)
    fan_ribs(m, R - 0.4, half, n, tube(BAMBOO, 2), leaf=(R * 0.36, R - 1.2), **c, tip=lambda mm, i, p, q, px: turned(
        mm, q[1], q[0], 0.7, 0.7, 1.3, flat("fire.2"), x=px, name=f"ember{i}", emission=12))
    fan_guards(m, R + 0.3, half, tube(BAMBOO, 2), **c)
    fan_butt(m, metal(BRASS, 2), flat("fire.1"), "parch.2", lambda t: "steel.3" if t.r == 0 or t.c == 0 else ("rust.2" if (t.r + t.c) % 4 == 0 else "steel.2"),
             **c, eye=9)


twin_of("rat_fire_fans", _rat_fire, "(rat-fire) mulberry paper with a soot rat dragging fire, burning hem, tin-can charm", batch="u")


icon("rat_fire_fans", [
    "..e.e......e.e..",
    ".eKeKe....eKeKe.",
    "kKPPPPkk.kKPPPPk",
    "kPPPPPPPkPPPrPPk",
    "kPssssPPkPPrhrPk",
    ".kPsssPPPPrhrPk.",
    "kePPPsPPPPPrPPek",
    ".kPPPPPbgbPPPPk.",
    "..kkPPPbgbPPkk..",
    "....kkPgPgPkk...",
    "......hbghk.....",
    "......hbKh......",
    "......hbghTT....",
    ".......hh..Tt...",
], {"e": "fire.2", "K": "fire.0", "k": "ink.2", "P": "parch.4", "s": "ink.3", "r": "fire.1", "h": "hp.2",
    "b": "dye_ochre.2", "g": "gold.3", "T": "steel.2", "t": "rust.2"})


# ============================================================================ set weapons
@reg("mire_boatman_weapon", "whip", "u")
def mire_boatman_weapon():
    """늪 뱃사공 닻줄 - the mire boatmen's anchor line (set weapon): a thick laid hemp rope in two coils, tarred at the
    root and bleached toward the end, whipped with set-teal cord at the joints (the set mark), a three-fluke iron
    grapnel hanging free, an iron eye for a knob."""
    m = HModel("mire_boatman_weapon")

    def rope(i, n):
        ramp = TAR if i < n * 0.35 else (HEMP if i > n * 0.6 else ["ink.2", "wood.1", "dye_linen.1", "dye_linen.2"])
        return tube(ramp, 2, plait=1.1)
    pts = coil(m, rope, t0=1.9, t1=1.15)
    for i in (3, 8, 13, 18):
        p, x, _ = where(pts, i)
        turned(m, p[1], p[0], 1.9, 1.9, 1.9, metal(SETC, 2), x=x, name=f"whipping{i}")
    (z, y), x, _ = where(pts, len(pts) - 1)
    turned(m, y, z, 1.7, 1.7, 1.7, metal(BLACKIRON, 3), x=x, name="grapnel_hub")
    e = (z + 2.3, y + 1.5)
    seg(m, (z, y), e, 0.8, metal(BLACKIRON, 3), x=x, xt=0.8, name="shank")
    for k, (a, b) in enumerate((((1.6, -1.4), (0.2, -2.6)), ((-1.3, 1.7), (-2.6, 0.7)))):
        q = (e[0] + a[0], e[1] + a[1])
        seg(m, e, q, 0.7, metal(STEEL, 2), x=x, xt=0.7, over=0.2, name=f"fluke{k}")
        seg(m, q, (e[0] + b[0], e[1] + b[1]), 0.55, metal(STEEL, 3), x=x, xt=0.55, over=0.15, name=f"barb{k}")
    m.add((x - 2.0, e[1] - 0.3, e[0] - 0.3), (x + 2.0, e[1] + 0.3, e[0] + 0.3), metal(STEEL, 2), name="fluke_x")
    handle(m, wrap(TAR, 2, pitch=0.8, lean=1.0),
           lambda mm, y0: octagon_ring(mm, y0 - 1.3, 8.0, 1.5, 0.55, metal(BLACKIRON, 3), x=8.0, xt=0.9, name="eye", n=8, phase=22.5),
           metal(BLACKIRON, 3), metal(SETC, 2))
    m.hold = COIL_HOLD
    return m, "Mire Boatman's Anchor Line: coiled tarred hemp whipped in set teal, three-fluke iron grapnel, iron eye"


icon("mire_boatman_weapon", [
    ".........hHh....",
    "........hT..h...",
    ".......hH....H..",
    "......tT......h.",
    ".....hh.......H.",
    "....tt........h.",
    "...TT........SsS",
    "..ss..........S.",
    ".sSs............",
    ".ss.............",
], {"h": "dye_linen.2", "H": "dye_linen.1", "T": "set.2", "t": "ink.2", "s": "ink.4", "S": "steel.2"})


@reg("tightrope_troupe_weapon", "war_fan", "u")
def tightrope_troupe_weapon():
    """줄광대 합죽선 - the tightrope troupe's big folding fan (set weapon): bamboo sticks under cream mulberry paper,
    painted with the act itself - a rope strung between two poles over evening hills, a walker on it with a red fan
    held out for balance - lacquered outer sticks and the set-teal tassel (선추) swinging from the rivet."""
    m = HModel("tightrope_troupe_weapon")
    R, half, n = 18.0, 62.0, 11
    c = dict(px=8.0, py=FPY, pz=8.0)
    paper = pleat("parch.5", "parch.4")

    def paint(i, r, u, z, y, t):
        if r > R - 0.6:
            return "set.2"
        if R - 1.6 < r < R - 1.15:
            return "set.1"
        q = z - 0.6
        rope = 11.0 + 0.022 * z * z
        if -0.25 < y - rope < 0.3 and abs(z) < 10.2:
            return "ink.2"
        for pz in (-9.4, 9.4):
            if abs(z - pz) < 0.42 and 6.5 < y < rope + 1.2:
                return "wood.1"
        # the walker, one leg out, arms spread, the red fan in the right hand
        h = y - rope
        if 0 <= h < 1.7 and (abs(q - 0.35 * h + 0.5) < 0.3 or abs(q + 0.45 * h - 0.9) < 0.3):
            return "ink.2"
        if 1.6 <= h < 3.2 and abs(q) < 0.62:
            return "set.1"
        if abs(h - 2.9 - abs(q) * 0.16) < 0.27 and abs(q) < 2.4:
            return "set.2"
        if disc(q, h, 0.0, 3.95, 0.68):
            return "ink.2"
        if disc(q, h, 3.0, 3.5, 1.15) and h > 3.0:
            return "hp.2"
        if disc(z, y, -5.2, 14.2, 1.7):
            return "legendary.2" if u < 0 else "legendary.1"                          # the evening sun
        if y < 7.6 + 1.1 * math.sin(z * 0.55 + 1) and r > R * 0.4:
            return "dye_ochre.3" if u < 0 else "dye_ochre.2"                          # hills
        if r < R * 0.42:
            return "dye_ochre.2" if u < 0 else "dye_ochre.1"
        return paper(i, u)
    fan_leaf(m, R, R * 0.38, half, n, paint, **c)
    fan_ribs(m, R + 0.8, half, n, tube(BAMBOO, 2), leaf=(R * 0.38, R), **c)
    fan_guards(m, R + 0.8, half, overlay(metal(["ink.0", "ink.1", "ink.3", "ink.5"], 2), when(lambda t: t.d in ("east", "west") and t.r % 12 < 2, flat("gold.3"))), **c)
    fan_butt(m, metal(BRASS, 2), flat("set.3"), "set.1", strands("set.2", "set.1"), **c)
    m.hold = FAN_HOLD
    return m, "Tightrope Fan: folding fan painted with a rope walker over evening hills, lacquer sticks, set-teal tassel"


icon("tightrope_troupe_weapon", [
    "..PP............",
    ".kPPPP..........",
    ".kPPPPPP........",
    ".kPPPrPPPP......",
    ".kPPrrrPPPP.....",
    ".kPPPhPPPPPw....",
    ".kPPPhdddddwP...",
    ".kPPdddPPPPwPP..",
    ".kdwPPPPPPPPPPP.",
    ".kPwPPPPPPPPPPP.",
    ".kbbbPPPPPPPPPP.",
    ".kbGbbbbbbbbbbb.",
    ".kbbbkkkkkkkkkk.",
    ".TT.............",
    "TT..............",
    "T...............",
], {"k": "ink.2", "P": "parch.4", "d": "ink.3", "r": "hp.1", "h": "ink.2", "w": "wood.1", "b": "dye_ochre.2",
    "G": "set.3", "T": "set.2"})
