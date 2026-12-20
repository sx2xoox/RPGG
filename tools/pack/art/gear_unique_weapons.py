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

import math

from band_reg import *  # noqa: F401,F403
from band_reg import reg, ICONS
from band_a import (SS_HOLD, SX, shield, straps, arming_sword, dagger_hilt, pair, _lo, cord_knots, curve_chain,
                    shape_round, edge_bevel as _eb)  # noqa: F401
from band_b import (BS_HOLD, BZ, octo_bell, staff_shaft, TOME_HOLD, Y1, Z0, Z1, book, both_boards, corners)
from band_c import (THONG, WHIP_HOLD, stock, end_dir, along, thick_at, CS_HOLD, sickle_haft,
                    sickle_chain, WF_HOLD, WPZ, WPY, war_fan, fold, twin)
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
@reg("fishmonger_knives", "daggers", "u")
def fishmonger_knives():
    """어시장 칼 - the Lumen dawn-auction knives: the upper one a long thin filleting knife (straight back, the edge
    sweeping up into a fine point, a sea-cyan sheen along the honed edge), the lower one a short heavy-backed gutting
    knife with a hooked belly; both on salt-bleached wooden handles with three brass rivets and a brass bolster.
    Between the pommels a market tally cord with a wooden auction tag ("다음!") and a small fish-scale charm."""
    m = HModel("fishmonger_knives")

    def handle(m, Y, name, grip_len=2.9):
        for k, d in enumerate((-0.9, -1.9, -2.9)):
            a, b = _lo(Y(d - 0.25), Y(d + 0.25))
            for x0 in (7.25, 8.6):
                m.add((x0, a, 7.75), (x0 + 0.15, b, 8.25), flat("gold.4"), name=f"{name}_rivet{k}_{x0}")

    def one(m, base, sgn, name, L):
        def pom(m, y, sgn, name):
            a, b = _lo(y, y - sgn * 0.6)
            m.add((7.3, a, 7.3), (8.7, b, 8.7), metal(BRASS, 2), name=f"{name}_cap")
        Y = dagger_hilt(m, base, sgn, name, grain(["parch.1", "parch.2", "parch.3", "parch.4"], 2, seed=4),
                        metal(BRASS, 3), pom, guard_w=(7.2, 8.8), grip_len=3.4)
        handle(m, Y, name)
        if name == "upper":
            n = 12
            for i in range(n):
                d0, d1 = 0.9 + (L + 1.4) * i / n, 0.9 + (L + 1.4) * (i + 1) / n
                k = (i + 0.5) / n
                ze = 6.9 + 1.9 * k ** 2.6                        # edge sweeping up into the point
                a, b = _lo(Y(d0), Y(d1))

                def mat(t, ze=ze):
                    if t.d in ("up", "down", "north", "south"):
                        return "steel.3"
                    if t.z < ze + 0.3:
                        return "cyan.4"                          # sea sheen on the honed edge
                    if t.z < ze + 0.6:
                        return "physical.1"
                    return "steel.3" if t.z < 8.6 else "steel.2"
                m.add((7.8, a, ze), (8.2, b, 9.0 - 0.1 * k), mat, name=f"{name}_blade{i}")
            a, b = _lo(Y(0.9), Y(4.0))
            m.add((7.7, a, 8.7), (8.3, b, 9.05), metal(STEEL, 2), name=f"{name}_spine")
        else:
            n = 8
            for i in range(n):
                d0, d1 = 0.9 + L * 0.8 * i / n, 0.9 + L * 0.8 * (i + 1) / n
                k = (i + 0.5) / n
                ze = 6.6 + 2.1 * k ** 2.0                         # heavy deba: wide heel, edge curving to the point
                a, b = _lo(Y(d0), Y(d1))
                m.add((7.75, a, ze), (8.25, b, 9.2), _eb(STEEL, ze, 9.2, band=0.45, base=2, hot=3), name=f"{name}_blade{i}")
                if 9.2 - ze > 1.0:
                    m.add((7.55, a, 8.5), (8.45, b, 9.25), metal(BLACKIRON, 3), name=f"{name}_back{i}")
    def cord(m):
        cord_knots(m, lambda i: tone(TWINE, 1 + i % 2), tone(TWINE, 2))
        # the auction tag: a little wooden plank with a painted number stroke, on a loop off the cord
        seg(m, (7.6, 0.9), (6.2, -0.6), 0.3, flat("parch.2"), x=8.0, xt=0.3, name="tag_cord")
        m.add((7.6, -2.6, 4.8), (8.4, -0.6, 6.6),
              lambda t: ("hp.1" if (t.d in ("east", "west") and 1 <= t.c <= 2 and 1 <= t.r <= 2) else
                         ("wood.3" if t.r == 0 else "wood.2")), name="tag")
        diamond(m, -1.9, 9.0, 0.6, 0.5, lambda t: "cyan.5" if t.c + t.r < 2 else "cyan.3", x=8.0, name="scale_charm", emission=6)
    pair(m, one, cord)
    return m, "Fishmonger Knives: long filleting knife and hook-bellied gutting knife, riveted handles, auction tag"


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


@reg("crow_beaks", "daggers", "u")
def crow_beaks():
    """까마귀 부리 - the quarry gang's pair of hooked knives: each blade a glossy black crow's beak - thick at the root,
    curving forward and down into a hooked tip, a blue-black sheen along the top ridge and a pale honed lower edge;
    black iron collars, grips bound in black leather with a fan of black feathers at the guard, pommels shaped as a
    crow's skull with one violet-red glowing eye. A black cord with a feather between them."""
    m = HModel("crow_beaks")

    def one(m, base, sgn, name, L):
        def pom(m, y, sgn, name):
            a, b = _lo(y, y - sgn * 1.6)
            m.add((7.25, a, 7.0), (8.75, b, 9.0), metal(BLACKIRON, 2), name=f"{name}_skull")
            c = (a + b) / 2
            m.add((7.15, c - 0.2, 8.2), (8.85, c + 0.25, 8.65), flat("hp.2"), emission=10, name=f"{name}_eye")
            seg(m, (7.0, c), (6.0, c - sgn * 1.0), 0.5, metal(BLACKIRON, 1), xt=0.8, name=f"{name}_skull_beak")
        Y = dagger_hilt(m, base, sgn, name, wrap(["ink.0", "ink.1", "ink.2", "ink.3"], 1, pitch=0.6, lean=0.7),
                        metal(BLACKIRON, 3), pom, guard_w=(6.9, 9.1))
        # feathers fanned at the guard (toward -Z, the back)
        for k, (dz, dy) in enumerate(((-1.6, 0.6), (-2.1, -0.1), (-1.9, -0.9))):
            seg(m, (7.4, Y(0.2)), (7.4 + dz, Y(0.2 + dy * sgn * -1 + 0.4)), 0.55,
                by_face(flat("ink.2"), up=flat("vio.1")), xt=0.25, over=0.05, name=f"{name}_feather{k}")
        # the beak: thick at the root, arching forward (+Z) and hooking down at the tip
        pts = catmull([(8.0, 0.9), (8.5, 2.6), (9.5, 4.3), (10.9, 5.6), (12.2, 6.2), (13.0, 5.8), (13.2, 4.9)], step=0.8)
        n = len(pts) - 1
        for i, (p, q) in enumerate(zip(pts, pts[1:])):
            th = 2.9 - 2.4 * (i / max(1, n - 1)) ** 0.8

            def mat(t, i=i):
                if not t.side:
                    return "ink.4" if t.d == "up" else "ink.2"
                if t.v < 0.3:
                    return "rare.1" if (t.c + i) % 4 else "vio.1"     # blue-black gloss on the ridge
                if t.v > 0.8:
                    return "steel.3" if t.v > 0.9 else "steel.2"      # honed lower (inner) edge
                return "ink.3" if (t.c + 2 * i) % 6 else "ink.4"
            seg(m, (p[0], Y(p[1])), (q[0], Y(q[1])), th, mat, xt=min(1.3, 0.5 + th * 0.35), over=0.35, name=f"{name}_beak{i}")
        # nostril groove near the root (the beak's cere), a dark slit on both faces
        a, b = _lo(Y(1.6), Y(2.0))
        m.add((7.25, a, 8.3), (8.75, b, 9.5), flat("ink.1"), name=f"{name}_nostril")
    def cord(m):
        cord_knots(m, lambda i: tone(["ink.0", "ink.1", "ink.2", "ink.3"], 1 + i % 2), tone(["ink.0", "ink.2", "ink.3"], 1))
        seg(m, (7.4, -0.6), (5.6, -2.8), 0.7, by_face(flat("ink.2"), up=flat("rare.1")), x=8.0, xt=0.25, name="cord_feather")
    pair(m, one, cord)
    return m, "Crow Beaks: hooked glossy black beak blades, feathered guards, crow-skull pommels with a glowing eye"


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
    """천문대 관측 일지 - the dune observatory junior's logbook: navy cloth boards with brass corners, a brass
    compass-rose plate with a star chart scratched in gold round it on both covers, one corner scorched black by a
    lightning strike, loose note slips sticking out of the fore edge, a pencil pushed through the strap on the spine,
    and the static that still crawls up the cover - a small zig-zag spark (the glow)."""
    m = HModel("observatory_log")
    stars = ((5.0, 10.4), (6.2, 4.6), (11.0, 11.0), (10.3, 3.0), (4.6, 7.3))

    def board(t):
        if t.d in ("east", "west"):
            if t.c == 0 or t.r == 0:
                return "dye_indigo.2"
            if t.c == t.w - 1 or t.r == t.h - 1:
                return "dye_indigo.0"
            if (t.z - Z0) + (Y1 - t.y) < 3.2:
                return "ink.1" if (t.z - Z0) + (Y1 - t.y) < 2.4 else "ink.3"     # lightning scorch at the top spine corner
            for sz, sy in stars:
                if abs(t.z - sz) < 0.3 and abs(t.y - sy) < 0.3:
                    return "gold.4"
            return "dye_indigo.1"
        return "dye_indigo.2" if t.d == "up" else "dye_indigo.1"
    book(m, board, metal(NAVY, 2), bands=(2.0, 6.0, 10.0), spine_ramp=BRASS)
    corners(m, metal(BRASS, 3), size=1.25)
    s = len(m.boxes)
    octagon_ring(m, 6.6, 8.0, 2.7, 0.35, metal(BRASS, 3, rim=False), x=10.4, xt=0.3, name="rose_ring", n=12, phase=0)
    for ang in (0, 45):
        m.add((10.35, 4.2, 7.7), (10.65, 9.0, 8.3), metal(BRASS, 3, rim=False),
              rot=("x", ang if ang else 0.001, (10.5, 6.6, 8.0)), name=f"rose_arm{ang}")
    m.add((10.35, 6.3, 5.6), (10.6, 6.9, 10.4), metal(BRASS, 2, rim=False), name="rose_bar")
    diamond(m, 6.6, 8.0, 0.6, 0.45, gem(AMBER, "legendary.3"), x=10.75, name="rose_jewel")
    both_boards(m, s)
    # spark crawling up the front cover's fore edge (front board only)
    for i, (a, b) in enumerate(((11.6, 2.0), (10.8, 3.2), (11.7, 4.2), (10.9, 5.4))):
        pass
    pts = [(11.7, 1.6), (10.9, 2.8), (11.8, 3.9), (11.0, 5.1)]
    for i, (p, q) in enumerate(zip(pts, pts[1:])):
        seg(m, p, q, 0.3, flat("lightning.2" if i % 2 else "lightning.1"), x=10.5, xt=0.25, over=0.08, name=f"spark{i}", emission=12)
    # loose note slips from the fore edge
    for i, (y, dz, c) in enumerate(((3.2, 1.4, "parch.5"), (8.6, 1.0, "parch.4"), (10.4, 1.7, "physical.1"))):
        m.add((7.2 + i * 0.6, y, Z1 - 0.5), (7.4 + i * 0.6, y + 1.6, Z1 + dz), by_face(flat(c), side=lambda t, c=c: "ink.4" if t.r == 1 and t.c > 1 else c),
              name=f"slip{i}")
    # pencil through the spine strap
    m.add((7.6, -1.4, 2.4), (8.4, 12.4, 2.9), lambda t: "parch.4" if t.y > 11.6 else ("ink.2" if t.y < -0.8 else "lightning.0"),
          name="pencil")
    m.add((5.6, 5.4, 2.3), (10.4, 6.4, 3.05), metal(LEATHER, 2), name="pencil_strap")
    m.hold = TOME_HOLD
    return m, "Observatory Log: navy logbook with brass compass rose and star chart, scorched corner, slips, pencil, spark"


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
    """압수한 찬송가 - the silent order's hymnal the knights carried off as evidence: black boards with a gold bell
    device half scraped off, gold corner caps, pages edged with empty staves (music without words), a violet
    silence-seal clasp (the glow), and the knights' evidence tag still tied on: a buff card on red string hanging off
    the lower fore corner, with a red wax stamp on it."""
    m = HModel("confiscated_hymnal")

    def board(t):
        if t.d in ("east", "west"):
            if t.c == 0 or t.r == 0:
                return "ink.5"
            if t.c == t.w - 1 or t.r == t.h - 1:
                return "ink.1"
            return "ink.3"
        return "ink.4"

    def pages(t):
        if t.d in ("up", "down", "south"):
            return "ink.4" if (int(t.y * 2) % 3 == 0 and t.d == "south") else "parch.4"
        return "parch.2"
    book(m, board, metal(BLACKIRON, 2), bands=(1.5, 5.5, 9.5), pages=pages, spine_ramp=GOLD)
    corners(m, metal(GOLD, 3), size=1.5)
    s = len(m.boxes)
    # the bell device, its right half scraped back to the board (scratches)
    for i, (y0, y1, hw) in enumerate(((3.0, 3.6, 2.3), (3.6, 5.6, 1.8), (5.6, 7.4, 1.5), (7.4, 8.2, 1.0), (8.2, 8.8, 0.45))):
        m.add((10.25, y0, 8.0 - hw), (10.5, y1, 8.0), metal(GOLD, 3 if i == 0 else 2, rim=False), name=f"bell_l{i}")
        m.add((10.25, y0, 8.0), (10.5, y1, 8.0 + hw),
              lambda t: ("gold.2" if (t.c + t.r) % 3 else "ink.4") if t.d in ("east", "west") else "gold.2",
              name=f"bell_scrape{i}")                       # the right half scored through by a knife
    m.add((10.25, 2.2, 7.6), (10.5, 3.0, 8.4), metal(GOLD, 3, rim=False), name="bell_clapper")
    both_boards(m, s)
    # violet silence-seal clasp across the fore edge
    m.add((5.55, 6.1, Z1 - 0.7), (10.45, 7.1, Z1 + 0.25), metal(GOLD, 3), name="clasp")
    octo(m, (7.3, 5.85, Z1 + 0.1), (8.7, 7.35, Z1 + 0.9), gem(VIO, "vio.5"), "z", name="seal", emission=10)
    # evidence tag on red string from the lower fore corner
    seg(m, (Z1 - 0.2, 0.6), (Z1 + 1.2, -2.4), 0.3, flat("hp.1"), x=10.5, xt=0.3, name="tag_string")

    def tag(t):
        if t.d in ("east", "west"):
            if 1 <= t.c <= 2 and t.r in (1, 2):
                return "hp.1"                       # wax stamp
            if t.r == 4 and 1 <= t.c <= t.w - 2:
                return "ink.4"                      # written line
            return "parch.4" if t.r else "parch.5"
        return "parch.3"
    m.add((10.4, -5.4, Z1 + 0.1), (10.65, -2.4, Z1 + 2.6), tag, name="tag")
    m.hold = TOME_HOLD
    return m, "Confiscated Hymnal: black hymnal with a half-scraped gold bell, violet seal clasp, evidence tag on red string"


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
@reg("rat_fire_fans", "twin_fans", "u")
def rat_fire_fans():
    """쥐불 부채 - the fields children's new-year fire fans: two plain mulberry-paper fans on bamboo sticks, one
    painted with a running rat in soot, one with a whirl of red fire; every rib tip scorched and the outer rim eaten
    black by the embers, little ember beads still glowing on the rib tips (the glow), a twine binding and a tiny tin
    can charm (the 쥐불 깡통 they replaced) hanging off the cord."""
    m = HModel("rat_fire_fans")
    R, rin = 11.0, 3.0

    def leaf_for(k):
        def leaf(i, r, p, z, y, t):
            f = t.c == (0 if t.d == "west" else t.w - 1)
            edge = R - 1.2 - 0.5 * math.sin(i * 1.7 + k)       # charred rim, uneven
            if r > edge + 0.5:
                return "ink.2"
            if r > edge:
                return "fire.0" if (i + k) % 2 else "rust.1"
            if r < rin:
                return "dye_ochre.2"
            # pictures: rat (soot) on fan 0, fire whirl on fan 1
            pc = -56 if k == 0 else 56
            dt = (p - pc) * math.radians(1) * r
            dr = r - 7.0
            if k == 0:
                if (dt / 2.2) ** 2 + (dr / 1.2) ** 2 < 1:
                    return "ink.3"                               # body
                if (abs(dt - 2.6 * (1 if pc > 0 else -1) * -1) < 0.6 and abs(dr - 0.6) < 0.6):
                    return "ink.3"                               # head
                if abs(dr + 0.2 + 0.3 * math.sin(dt)) < 0.25 and 2.0 < -dt < 5.5:
                    return "ink.4"                               # tail
            else:
                ang = math.atan2(dr, dt)
                rr = math.hypot(dt, dr)
                if rr < 2.6 and abs(((ang + rr * 1.1) % (math.pi * 2 / 3)) - 0.6) < 0.35:
                    return "hp.2" if rr < 1.4 else "fire.1"
            return ("parch.5" if f else ("parch.4" if i % 2 else "parch.3"))
        return leaf

    def tip(m, k, i, z, y, x):
        if i % 2 == 0:
            m.add((x - 0.25, y - 0.3, z - 0.3), (x + 0.25, y + 0.3, z + 0.3), flat("fire.2"), emission=11, name=f"ember{k}_{i}")
    twin(m, leaf_for, R=R, n=7, edge="dye_ochre.1", stick=metal(BAMBOO, 2), tip=tip, pivot=metal(BRASS, 2),
         grip=wrap(BAMBOO, 2, pitch=0.8, lean=0.0), cord=wrap(TWINE, 2, pitch=0.5, lean=1.0),
         tassel=lambda m: (seg(m, (8.6, -0.2), (9.6, -3.4), 0.4, flat("parch.2"), x=10.0, xt=0.4, name="can_cord"),
                           m.add((9.5, -5.4, 9.0), (10.5, -3.6, 10.4),
                                 lambda t: "steel.3" if t.r == 0 or t.c == 0 else ("rust.2" if (t.r + t.c) % 4 == 0 else "steel.2"),
                                 name="tin_can")))
    return m, "Rat-Fire Fans: mulberry paper fans with a soot rat and a fire whirl, scorched rims, glowing ember tips, tin-can charm"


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
    """늪 뱃사공 닻줄 - the mire boatmen's anchor line (set weapon): a thick twisted hemp rope, tarred dark at the
    root and bleached toward the end, whipped with set-teal cord every few turns (the set mark), a rope-wrapped stock
    with a teal-lashed iron eye for a knob, and at the end a three-fluke iron grapnel."""
    m = HModel("mire_boatman_weapon")
    stock(m, wrap(TAR, 2, pitch=0.7, lean=1.0),
          lambda m: (octagon_ring(m, -7.6, 8.0, 1.1, 0.45, metal(BLACKIRON, 3), x=8.0, xt=0.9, name="eye", n=8, phase=22.5),),
          metal(BLACKIRON, 3))
    m.add((7.0, -6.6, 7.0), (9.0, -5.8, 9.0), wrap(SETC, 2, pitch=0.4, lean=0.0), name="eye_lash")
    pts = catmull(THONG, step=1.6)
    n = len(pts) - 1
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        th = thick_at(pts, i, 1.5, 0.75)
        ramp = TAR if i < n * 0.35 else (HEMP if i > n * 0.6 else ["ink.2", "wood.1", "dye_linen.1", "dye_linen.2"])
        seg(m, a, b, th, wrap(ramp, 2 if i % 2 else 1, pitch=0.6, lean=1.4), xt=th, over=0.3, name=f"rope{i}")
        if i % 3 == 1:
            seg(m, a, ((a[0] + b[0]) / 2, (a[1] + b[1]) / 2), th + 0.3, wrap(SETC, 2, pitch=0.35, lean=0.0), xt=th + 0.3,
                over=0.0, name=f"whipping{i}")
    p, d = end_dir(pts)
    c = along(p, d, 0.6)
    m.add((7.3, c[1] - 0.8, c[0] - 0.8), (8.7, c[1] + 0.8, c[0] + 0.8), metal(BLACKIRON, 3), name="grapnel_hub")
    q = along(p, d, 2.4)
    seg(m, c, q, 0.6, metal(BLACKIRON, 3), xt=0.6, name="grapnel_shank")
    for k, ang in enumerate((-130, 130)):
        a = math.radians(ang)
        dd = (d[0] * math.cos(a) - d[1] * math.sin(a), d[0] * math.sin(a) + d[1] * math.cos(a))
        e = along(q, dd, 1.6)
        seg(m, q, e, 0.5, metal(STEEL, 2), xt=0.5, over=0.1, name=f"fluke{k}")
        diamond(m, e[1], e[0], 0.4, 0.6, flat("steel.3"), name=f"fluke_tip{k}")
    seg(m, q, along(q, d, -1.0), 0.5, metal(STEEL, 2), x=9.1, xt=1.6, over=0.0, name="fluke_x")
    m.hold = WHIP_HOLD
    return m, "Mire Boatman's Anchor Line: tarred-to-bleached hemp rope whipped in set teal, iron eye stock, grapnel end"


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
    """줄광대 합죽선 - the tightrope troupe's big folding fan (set weapon): pale bamboo ribs under cream mulberry paper,
    painted with the act itself - a rope line strung between two poles across the leaf with a little walker on it in
    ink and red - a lacquered outer guard stick, a brass pivot, and the set-teal tassel (선추) with a knot hanging
    from the grip."""
    m = HModel("tightrope_troupe_weapon")
    R, rin = 14.0, 4.6

    def leaf(i, r, p, z, y, t):
        f = fold(t)
        if r > R - 0.7:
            return "parch.3" if f else "parch.2"                 # paper hem, slightly toned
        if r < rin:
            return "dye_ochre.3" if f else "dye_ochre.2"        # bare bamboo ribs
        # rope: a gentle catenary between the two poles across the leaf
        dz = z - WPZ
        rope_y = WPY + 10.2 - 0.03 * dz * dz
        if abs(y - rope_y) < 0.22 and abs(dz) < 10.5:
            return "ink.3"
        for pz in (-8.0, 8.0):
            if abs(dz - pz) < 0.3 and WPY + 4.8 < y < WPY + 10.6 + 0.6:
                return "wood.1"
        # the walker: body, head, balancing fan (red)
        if abs(dz - 1.2) < 0.4 and rope_y < y < rope_y + 1.8:
            return "ink.2"
        if abs(dz - 1.2) < 0.45 and rope_y + 1.8 <= y < rope_y + 2.5:
            return "ink.2"
        if abs(y - (rope_y + 1.4)) < 0.3 and -0.6 < dz - 1.2 < 0.0 or (0.4 < dz - 1.2 < 1.8 and abs(y - (rope_y + 1.6 + (dz - 1.6) * 0.5)) < 0.35):
            return "hp.1"
        return "parch.5" if f else ("parch.4" if i % 2 else "parch.3")
    war_fan(m, leaf, n=13, R=R, a0=-62, a1=62, edge="dye_ochre.2", guard=metal(["ink.1", "ink.2", "wood.0", "wood.1"], 2),
            guard_xt=0.6, grip=wrap(BAMBOO, 2, pitch=0.9, lean=0.0), cap=metal(BRASS, 2),
            pivot=lambda m: (m.add((6.3, WPY - 0.7, WPZ - 0.7), (9.9, WPY + 0.7, WPZ + 0.7), metal(BRASS, 3), name="pivot"),
                             m.add((6.1, WPY - 0.35, WPZ - 0.35), (10.1, WPY + 0.35, WPZ + 0.35), gem(SETC, "set.3"), name="pivot_gem")),
            t=0.25, dx=0.2)
    # set-teal tassel: cord from the grip cap, a knot, a hanging fringe
    m.add((7.75, -7.6, 7.75), (8.25, -5.5, 8.25), flat("set.1"), name="tassel_cord")
    m.add((7.3, -8.6, 7.3), (8.7, -7.6, 8.7), wrap(SETC, 2, pitch=0.4, lean=1.0), name="tassel_knot")
    m.add((7.4, -11.6, 7.4), (8.6, -8.6, 8.6), lambda t: "set.2" if t.c % 2 else "set.1", name="tassel")
    m.hold = WF_HOLD
    return m, "Tightrope Fan: bamboo-ribbed mulberry paper fan painted with a rope walker, lacquer guards, set-teal tassel"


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
