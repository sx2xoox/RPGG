#!/usr/bin/env python3
"""Region 6 공허 심연 (Hollow Deep) monster remakes (docs/modules/mob_remake.md §3.6, §7 progress).

Fourteen standalone rig models - no vanilla body, head, pose or proportion: tendrils rise out of floor cracks
(no enderman), the crawler is a flat many-legged wall centipede (no spider), oozes are lumpy translucent slugs with
swallowed stones (no cube), the boar is a blind low-slung cave hog (no zoglin), the devourer a half-buried pit mouth
(no ravager); priests, miners and the archer are deep folk with heads modelled into the rig.
Palette: band Dp (mob_bodies.md §3.1) - deep stone ``ink``/``dye_slate``/``steel`` dark steps, void violet
``vio``/``void`` (enemies only: eyes, cracks, crystals), resonant cyan (miners' lamps only), bone ``dye_linen``.

Run: python3 tools/pack/art/mob_remake_deep.py [--no-yaml] [ids...]
"""
from __future__ import annotations

import argparse
import math
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import mob_remake_kit_md as K  # noqa: E402
from mob_remake_kit_md import (RBody, art, bottom, cube, dots, edges, glowbox, grain, hlines, mat, octo,  # noqa: E402,F401
                               on, pdir, scales, sdir, seg, solid, tatter, top, vlines, zig, SIDES, ALL)
from mob_remake_mire import arm, legs, rot_pt, skirt_tiers  # noqa: E402

ROOT = HERE.parents[2]
ITEMS = ROOT / "resourcepack" / "items" / "mob_remake_deep.yml"
MOBS = ROOT / "plugin" / "src" / "main" / "resources" / "content" / "mobs"
HEADER = """Region 6 (공허 심연) remade monster rigs - tools/pack/art/mob_remake_deep.py (docs/modules/mob_remake.md).
One standalone model per monster: mob_body/remake/<id> (rest), _a/_b(/_c) walk, _atk attack or cast."""

Z = 8.0

# ------------------------------------------------------------------------------------------------ palette (band Dp)
STONE = ["ink.1", "dye_slate.0", "dye_slate.1", "dye_slate.2"]
STONE_D = ["ink.0", "ink.1", "dye_slate.0", "dye_slate.1"]
ROBE = ["ink.0", "ink.1", "ink.2", "ink.3"]
SILVER = ["steel.1", "steel.2", "steel.3", "frost.2"]
AMETH = ["vio.1", "vio.2", "vio.3", "vio.4"]
BONE = ["dye_linen.0", "dye_linen.1", "dye_linen.2", "dye_linen.3"]
WOOD = ["wood.0", "wood.1", "wood.2", "wood.3"]
LEATH = ["leather.0", "leather.1", "leather.2", "leather.3"]
IRON = ["steel.0", "ink.3", "steel.1", "steel.2"]
SLATE = ["dye_slate.0", "dye_slate.1", "dye_slate.2", "dye_slate.3"]
GREYSKIN = ["hair_grey.0", "hair_grey.1", "hair_grey.2", "hair_grey.3"]
GOLD = ["gold.1", "gold.2", "gold.3", "gold.4"]
BRASS = ["bronze.0", "bronze.1", "bronze.2", "bronze.3"]
V1, V2, V3 = "vio.3", "vio.4", "vio.5"       # void glow steps
CY1, CY2 = "cyan.4", "cyan.5"                 # resonant miner light


def amethyst(b, base, h, w, lean, name, glow=False):
    """An amethyst point: a w x w column and a narrower tip, leaning (axis, angle) about its foot."""
    x, y, z = base
    p = mat(AMETH, on(SIDES, lambda xx, yy, ww, hh: "vio.4" if xx == 0 else ("vio.1" if yy >= hh - 1 else None)))
    tip = mat(["vio.2", "vio.3", "vio.4", "vio.5"])
    rot = (lean[0], lean[1], (x, y, z)) if lean else None
    b.box((x - w / 2, y, z - w / 2), (x + w / 2, y + h * 0.7, z + w / 2), p, rot=rot, name=name, glow=15 if glow else 0)
    t = w * 0.28
    b.box((x - w / 2 + t, y + h * 0.7, z - w / 2 + t), (x + w / 2 - t, y + h, z + w / 2 - t), tip, rot=rot,
          name=name + "_t", glow=15 if glow else 0)


def disc_xy(b, c, r, depth, paint, paint2, name, rot=None):
    """A round disc facing -z (octagon from three boxes in the x-y plane), centre c = (x, y, z_front)."""
    x, y, z = c
    rr = [(r, r * 0.56), (r * 0.86, r * 0.86), (r * 0.56, r)]
    for i, (rx, ry) in enumerate(rr):
        b.box((x - rx, y - ry, z + (0.0 if i == 1 else 0.05)), (x + rx, y + ry, z + depth), paint if i == 1 else paint2,
              rot=rot, name=f"{name}{i}")


def tentacle(b, start, dirs, widths, ln, paint, name, tip=None):
    """A tapering tentacle: one segment per direction vector, widths taper; returns the tip point."""
    p = np.asarray(start, float)
    for i, d in enumerate(dirs):
        d = np.asarray(d, float)
        d = d / np.linalg.norm(d)
        w = widths[min(i, len(widths) - 1)]
        e = seg(b, p, p + d * ln[min(i, len(ln) - 1)], w, w, paint, f"{name}{i}", ext=0.6)
        p = np.asarray(e)
    return p


# ================================================================================================ hollow tendril
def tendril_skin():
    return mat(["ink.0", "ink.1", "ink.3", "vio.1"], on(SIDES, lambda x, y, w, h: "vio.2" if x == (y // 2) % max(1, w) and y % 2 == 0 else
                                                       ("vio.0" if x == 0 else None)), dots("vio.1", 3, 2, 1, ("up",), 0))


def void_eye(b, c, r, name, look=(0, 0, -1)):
    """A bulb with one big eye on its front: pale sclera ring, violet glowing iris, black slit."""
    x, y, z = c
    bulb = mat(["ink.0", "ink.1", "ink.3", "vio.1"], dots("vio.1", 3, 2, 1, ALL, 0))
    cube(b, c, (r, r * 0.9, r), bulb, f"{name}_bulb")
    cube(b, c, (r * 0.75, r * 1.1, r * 0.75), bulb, f"{name}_bulb2")
    eye = art("north", ["..SSS..", ".SVVVS.", "SVVkVVS", "SVVkVVS", "SVVkVVS", ".SVVVS.", "..SSS.."],
              {"S": "dye_linen.2", "V": V2, "k": "ink.0"})
    b.box((x - r * 0.85, y - r * 0.85, z - r - 0.15), (x + r * 0.85, y + r * 0.85, z - r + 0.25), mat(["ink.1"] * 4, eye),
          name=f"{name}_eye", glow=15)


def crack_floor(b, r, name, shift=0.0):
    """The floor crack a tendril rises from: a ring of tilted slate shards round a glowing violet fissure (y >= 0)."""
    shard = mat(STONE, top("dye_slate.3", 1), edges("ink.1", SIDES))
    b.box((8 - r * 0.7, 0.0, 8 - 0.6), (8 + r * 0.7, 0.3, 8 + 0.6), solid(V2), name=f"{name}_glow", glow=15)
    b.box((8 - 0.6, 0.0, 8 - r * 0.6), (8 + 0.6, 0.3, 8 + r * 0.6), solid(V1), name=f"{name}_glow2", glow=15)
    for i in range(7):
        a = i / 7 * 2 * math.pi + shift
        cx, cz = 8 + math.cos(a) * r, 8 + math.sin(a) * r
        w = 2.5 + (i % 3) * 0.75
        hgt = 1.5 + (i % 2) * 1.25
        tilt = 22.5 if math.cos(a) > 0.3 else (-22.5 if math.cos(a) < -0.3 else 0)
        b.box((cx - w / 2, 0.0, cz - 1.0), (cx + w / 2, hgt, cz + 1.0), shard,
              rot=("z", -tilt, (cx, 0.0, cz)) if tilt else None, name=f"{name}{i}")


def hollow_tendril():
    """A bundle of void tendrils rising from a glowing floor crack, braided round each other, the tallest ending in
    a single violet-irised eye bulb; two smaller tendrils curl at its feet. Crawls: the bundle sways between walk
    frames; atk (lash): the eye tendril whips forward and down."""
    b = RBody("hollow_tendril", "hollow_tendril: tendril bundle rising from a floor crack, one eye")
    b.k = 0.85
    skin = tendril_skin()
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        sw = {"main": 0.0, "a": 1.0, "b": -1.0, "atk": 0.0}[fr]
        crack_floor(b, 6.0, "crack", shift=0.2 * sw)
        # base knot
        octo(b, 8, 8, 0.0, 3.5, 4.0, 3.5, skin, "knot")
        if fr == "atk":
            dirs = [(0, 1, 0.2), (0, 1, 0.5), (0, 0.6, -1), (0, 0, -1), (0, -0.4, -1)]
        else:
            dirs = [(0.2 * sw, 1, 0.15), (-0.25 * sw, 1, -0.1), (0.3 * sw, 1, 0.2), (-0.2 * sw, 1, -0.25),
                    (0.1 * sw, 1, -0.35)]
        tip = tentacle(b, (8, 3.0, 8), dirs, [3.5, 3.0, 2.75, 2.5, 2.25], [6.0, 6.0, 5.5, 5.0, 4.0], skin, "main")
        void_eye(b, tuple(tip + np.array([0, 1.0, -1.0 if fr == "atk" else 0.0])), 2.75, "eye")
        # two braided companions
        for k, (x0, z0, side) in enumerate(((5.0, 9.5, -1), (11.0, 7.0, 1))):
            dd = [(side * 0.4, 1, 0.2), (-side * 0.5 + 0.2 * sw, 1, -0.2), (side * 0.6, 0.8, 0.3)]
            tp = tentacle(b, (x0, 2.5, z0), dd, [2.25, 1.75, 1.25], [6.0, 5.5, 4.5 + k], skin, f"side{k}")
            b.box(tuple(tp - 0.6), tuple(tp + 0.6), solid(V2), name=f"sidetip{k}", glow=15)
        # low curling feelers on the floor
        for k, sgn in enumerate((-1, 1)):
            tentacle(b, (8 + sgn * 3, 1.0, 6.5), [(sgn, 0.1, -0.6), (sgn * 0.3, 0.2, -1)], [1.5, 1.0], [5.0, 3.5],
                     skin, f"feel{k}")
    return b


# ================================================================================================ abyss priest / hierarch
def priest(ident):
    """Abyss priest: robed in black with silver concentric-ring embroidery, a slate stole, and in place of a face a
    silver disc with a hollow centre where a violet light stirs. Holds a hovering cage lantern over the palm. Cast
    (void orbs / dark_mending): lantern raised high, the other hand lifted open.
    Hierarch (elite): taller; a tall cylinder hat with a hole emblem, a black cape with a gold clasp, and two void
    discs orbiting the shoulders that swing in front of the hands for void_lance."""
    hier = ident == "abyss_hierarch"
    b = RBody(ident, "abyss hierarch: cylinder crown, two void discs" if hier else "abyss priest: hollow disc face, hovering lantern")
    b.k = 0.85 if hier else 1.0
    def ring_emb(face, x, y, w, h):
        if face != "north" or h < 6:
            return None
        d = max(abs(x - (w - 1) / 2), abs(y - h * 0.4))
        return "steel.2" if d in (1.5, 3.5) or (d == 2.0 and w % 2 == 1) else None
    robe = mat(ROBE, K.folds("ink.3", "ink.0", 5), bottom("steel.1", 1), flat_sides=True)
    robe_up = mat(ROBE, K.folds("ink.3", "ink.0", 5))
    stole = mat(SLATE, on(("north",), lambda x, y, w, h: "steel.3" if x == 0 else None), bottom("steel.2", 1))
    face_ring = art("north", [".####.", "#-..-#", "#.kk.#", "#.kk.#", "#-..-#", ".####."],
                    {"#": "steel.3", "-": "steel.1", ".": None, "k": "ink.0"})
    disc_front = mat(SILVER, face_ring)
    disc_side = mat(SILVER)
    hood = mat(ROBE, top("ink.3", 1))
    skin = mat(GREYSKIN)
    cage = mat(IRON, on(SIDES, lambda x, y, w, h: "steel.2" if x in (0, w - 1) or y in (0, h - 1) else "vio.3"), flat_sides=True)
    hat = mat(ROBE, art("north", ["  ####  ", " #....# ", " #.kk.# ", " #....# ", "  ####  "], {"#": "steel.3", ".": "ink.2", "k": "ink.0"}, dy=2),
              on(SIDES, lambda x, y, w, h: "steel.2" if y in (0, h - 2) else None))
    cape = mat(["ink.0", "ink.0", "ink.1", "ink.2"], K.folds("ink.2", "ink.0", 4), tatter("ink.0", None, n=1))
    vdisc = mat(["vio.0", "vio.1", "ink.1", "vio.2"], art("north", [".####.", "#....#", "#.kk.#", "#.kk.#", "#....#", ".####."],
                                                          {"#": "vio.3", ".": "vio.1", "k": "ink.0"}))
    boot = mat(["ink.0", "ink.1", "ink.2", "ink.3"])
    tall = 1.0
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 1, "b": -1, "atk": 0}[fr]
        for side, x in ((1, 10.0), (-1, 6.0)):
            dz = -1.5 * sw * side
            b.box((x - 1.25, 0, Z - 3 + dz), (x + 1.25, 1.25, Z + 1 + dz), boot, name=f"foot{side}")
        skirt_tiers(b, 8, Z + 0.5, 13.0, [(4.25, 3.5, 4.5), (5.0, 4.25, 4.5), (5.75, 5.0, 3.75)], robe, "robe",
                    dz=0.5 * sw, dx=0.3 * sw)
        b.box((4.0, 12.5, Z - 2.25), (12.0, 22.0, Z + 3.0), robe_up, name="chest")
        b.box((5.0, 4.0, Z - 5.2), (6.5, 22.0, Z - 4.4), stole, name="stole_l")
        b.box((9.5, 4.0, Z - 5.2), (11.0, 22.0, Z - 4.4), stole, name="stole_r")
        b.box((3.5, 19.5, Z - 2.75), (12.5, 22.5, Z + 3.5), robe_up, name="mantle")
        if hier:
            b.box((2.5, 4.0, Z + 3.0), (13.5, 22.5, Z + 4.25), cape, name="cape")
            b.box((7.0, 20.5, Z - 3.2), (9.0, 22.0, Z - 2.7), mat(GOLD), name="clasp")
        # head: hood + the hollow disc face
        hx, hy, hz = 8, 25.5, Z - 0.5
        b.box((hx - 3.5, hy - 3.75, hz - 3), (hx + 3.5, hy + 3.25, hz + 3.25), hood, name="hood")
        b.box((hx - 3.75, hy - 3.75, hz - 3.6), (hx - 2.75, hy + 3.25, hz - 2.9), hood, name="hood_lip_l")
        b.box((hx + 2.75, hy - 3.75, hz - 3.6), (hx + 3.75, hy + 3.25, hz - 2.9), hood, name="hood_lip_r")
        disc_xy(b, (hx, hy - 0.5, hz - 3.3), 2.75, 0.5, disc_front, disc_side, "disc")
        glowbox(b, (hx, hy - 0.5, hz - 3.4), (0.75, 0.75, 0.15), V2, "hollow")
        # silver ring pendant on the chest (smaller echo of the face)
        b.box((hx - 1.25, 16.5, Z - 2.75), (hx + 1.25, 19.0, Z - 2.25), mat(SILVER), name="pendant")
        glowbox(b, (hx, 17.75, Z - 2.8), (0.4, 0.4, 0.1), V2, "pendant_c")
        if hier:
            octo(b, hx, hz, hy + 2.5, hy + 10.5, 3.25, 3.25, hat, "hat")
            b.box((hx - 3.5, hy + 10.5, hz - 3.5), (hx + 3.5, hy + 11.25, hz + 3.5), mat(SILVER), name="hat_rim")
        else:
            b.box((hx - 2.0, hy + 3.0, hz - 2.0), (hx + 2.0, hy + 4.25, hz + 2.75), hood, name="hood_peak")
        sh_r, sh_l = (12.75, 21.0, Z + 0.5), (3.25, 21.0, Z + 0.5)
        if atk:
            if hier:
                hr = arm(b, sh_r, 90, 90, 4.0, 4.0, 2.25, robe_up, skin, skin, "arm_r")
                hl = arm(b, sh_l, 90, 90, 4.0, 4.0, 2.25, robe_up, skin, skin, "arm_l")
                for k, hp_ in enumerate((hr, hl)):
                    disc_xy(b, (hp_[0], hp_[1], hp_[2] - 3.0), 2.75, 0.5, vdisc, mat(AMETH), f"vd{k}")
                    glowbox(b, (hp_[0], hp_[1], hp_[2] - 3.1), (0.8, 0.8, 0.15), V3, f"vdc{k}")
            else:
                hr = arm(b, sh_r, 135, 157.5, 4.0, 3.5, 2.25, robe_up, skin, skin, "arm_r")
                hl = arm(b, sh_l, 135, 157.5, 4.0, 4.0, 2.25, robe_up, skin, skin, "arm_l")
                lp = hr + np.array([0, 1.5, -1.0])
                b.box(tuple(lp - [1.5, 2.0, 1.5]), tuple(lp + [1.5, 2.0, 1.5]), cage, name="lantern")
                glowbox(b, lp, (1.6, 1.9, 1.6), V2, "lantern_flame")
                b.box(tuple(lp + [-1.0, 2.0, -1.0]), tuple(lp + [1.0, 2.75, 1.0]), mat(IRON), name="lantern_cap")
                glowbox(b, hl + np.array([0, 1.75, 0]), (0.6, 0.6, 0.6), V1, "mend")
        else:
            hr = arm(b, sh_r, 22.5 - 11.25 * sw, 90, 4.0, 4.0, 2.25, robe_up, skin, skin, "arm_r")
            arm(b, sh_l, 11.25 * sw, 22.5, 4.0, 4.0, 2.25, robe_up, skin, skin, "arm_l")
            if hier:
                for k, side in enumerate((1, -1)):
                    cx = 8 + side * 8.5
                    disc_xy(b, (cx, 23.0 + 0.5 * sw * side, Z - 0.5), 2.75, 0.5, vdisc, mat(AMETH), f"vd{k}",
                            rot=("y", 22.5 * side, (cx, 23.0, Z)))
                    glowbox(b, (cx, 23.0 + 0.5 * sw * side, Z - 0.6), (0.8, 0.8, 0.15), V3, f"vdc{k}")
            else:
                lp = hr + np.array([0, 3.25, -0.5])
                b.box(tuple(lp - [1.5, 2.0, 1.5]), tuple(lp + [1.5, 2.0, 1.5]), cage, name="lantern")
                glowbox(b, lp, (1.6, 1.9, 1.6), V2, "lantern_flame")
                b.box(tuple(lp + [-1.0, 2.0, -1.0]), tuple(lp + [1.0, 2.75, 1.0]), mat(IRON), name="lantern_cap")
    return b


# ================================================================================================ hollow crawler
def hollow_crawler():
    """Wall crawler: a flat, long-bodied centipede of deep stone plates (seven segments), seven pairs of long
    jointed legs splayed low, two long whip antennae curling forward, a flat head with pincer mandibles and a violet
    crack down the back. Walk: leg pairs ripple; atk (void_leap / bite): front half rears, mandibles spread, first
    legs raised."""
    b = RBody("hollow_crawler", "hollow_crawler: flat many-legged wall centipede, long antennae")
    plate = mat(STONE_D, on(("up",), lambda x, y, w, h: V1 if x == w // 2 and y % 3 != 0 else ("dye_slate.2" if y == 0 else None)),
                on(SIDES, lambda x, y, w, h: "dye_slate.2" if y == 0 else None))
    leg = mat(["ink.0", "ink.1", "dye_slate.0", "dye_slate.1"])
    tipp = mat(["ink.0", "vio.0", "vio.1", "vio.2"])
    head = mat(STONE_D, art("north", [".V..V.", "......", ".=..=."], {"V": V2, "=": "ink.0"}, dy=0))
    mand = mat(BONE)
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        ph = {"main": 0, "a": 1, "b": -1, "atk": 0}[fr]
        n = 7
        L = 4.0
        z0 = 8 - n * L / 2 + 2
        rise = [7.0, 4.5, 2.25, 0.75, 0, 0, 0] if fr == "atk" else [0] * n
        for i in range(n):
            w = [8.0, 9.0, 9.5, 9.5, 9.0, 8.0, 6.5][i]
            zz = z0 + i * L
            y0 = 2.0 + rise[i]
            b.box((8 - w / 2, y0, zz), (8 + w / 2, y0 + 2.5, zz + L + 0.3), plate, name=f"seg{i}")
            # leg pair: upper segment out and up, lower segment out and down to the floor
            for side in (-1, 1):
                st = ph * side * (1 if i % 2 == 0 else -1) * 1.25
                hip = np.array([8 + side * (w / 2 - 0.25), y0 + 1.0, zz + L / 2])
                if fr == "atk" and i < 2:
                    kn = seg(b, hip, hip + np.array([side * 3.5, 4.0, -2.5]), 0.9, 0.9, leg, f"lu{i}{side}")
                    seg(b, kn, np.array(kn) + np.array([side * 1.0, 1.5, -3.5]), 0.7, 0.7, tipp, f"ll{i}{side}")
                    continue
                kn = seg(b, hip, hip + np.array([side * 4.5, 2.5, st]), 0.9, 0.9, leg, f"lu{i}{side}")
                seg(b, kn, (kn[0] + side * 2.5, 0.0, kn[2] + st * 0.5), 0.7, 0.7, tipp, f"ll{i}{side}")
        # head, mandibles, antennae
        hy = 2.0 + rise[0]
        hz = z0 - 3.5
        b.box((4.5, hy - 0.25, hz), (11.5, hy + 2.5, z0 + 0.5), head, name="head")
        spread = 22.5 if fr == "atk" else 0
        for side in (-1, 1):
            mx = 8 + side * 2.25
            b.box((mx - 0.6, hy, hz - 3.0), (mx + 0.6, hy + 1.0, hz + 0.25), mand,
                  rot=("y", -spread * side, (mx, hy, hz)) if spread else None, name=f"mand{side}")
            a0 = np.array([8 + side * 2.0, hy + 2.25, hz + 0.5])
            curl = 0.6 * ph * side
            e = seg(b, a0, a0 + np.array([side * 2.0, 3.0, -4.0]), 0.5, 0.5, leg, f"ant0{side}")
            e = seg(b, e, np.array(e) + np.array([side * (1.5 + curl), 0.5, -5.0]), 0.45, 0.45, leg, f"ant1{side}")
            seg(b, e, np.array(e) + np.array([side * 0.5, -1.5, -3.0]), 0.4, 0.4, tipp, f"ant2{side}")
        # tail cerci
        zt = z0 + n * L
        for side in (-1, 1):
            seg(b, (8 + side * 2, 3.0, zt), (8 + side * 4, 3.75, zt + 4.0), 0.6, 0.6, leg, f"cerc{side}")
    return b


# ================================================================================================ null ooze
def null_ooze(ident):
    """Stone-swallowing ooze (§7 polish: a tall sack, not a flat slab): a heavy translucent black drop sagging over a
    wide foot, swallowed grey stones bulging half out of its skin, a violet void heart behind a vertical gullet - a
    dark slot rimmed in violet on the front that it swallows through - and two pale violet eye-glints above it.
    Clear (variant): smoky clear glass ooze with cyan ore melting inside. Squash by the rig; atk: the upper sack
    folds forward over a gaping gullet while the foot surges out."""
    clear = ident == "null_ooze_clear"
    b = RBody(ident, "clear ooze with melting cyan ore" if clear else "null ooze: translucent black sack with swallowed stones")
    if clear:
        shell = mat(["dye_slate.1@150", "dye_slate.2@140", "dye_slate.3@125", "frost.1@140"],
                    on(SIDES, lambda x, y, w, h: "frost.2@170" if (x * 2 + y) % 9 == 0 else None), flat_sides=True)
        rim, gul = "cyan.3", "hair_grey.0"
    else:
        shell = mat(["ink.0@200", "ink.1@175", "ink.2@165", "ink.3@170"],
                    on(SIDES, lambda x, y, w, h: "vio.1@200" if (x * 2 + y) % 9 == 0 else None),
                    on(("up",), lambda x, y, w, h: "vio.2@180" if (x * 2 + y) % 7 == 0 else None), flat_sides=True)
        rim, gul = "vio.2", "ink.0"
    stone = mat(["dye_slate.0", "dye_slate.1", "dye_slate.2", "dye_slate.3"], dots("dye_slate.0", 3, 2, 1))
    ore = mat(["cyan.1", "cyan.2", "cyan.3", "cyan.4"])
    for fr in ("main", "atk"):
        b.pose(fr)
        atk = fr == "atk"
        # sack: wide foot -> belly -> narrowing shoulders; the attack folds the top forward and stretches the foot
        layers = [(8.5, 8.0, 3.0, 0.0), (8.0, 7.5, 3.0, -0.3), (7.0, 6.5, 2.75, -0.6), (5.75, 5.5, 2.5, -1.0),
                  (4.25, 4.0, 2.0, -1.4), (2.75, 2.5, 1.5, -1.8)]
        if atk:
            layers = [(9.5, 9.0, 2.5, -1.0), (8.0, 7.5, 2.75, -2.0), (7.0, 6.5, 2.75, -3.25), (6.0, 5.5, 2.5, -4.5),
                      (4.75, 4.5, 2.25, -5.75), (3.25, 3.0, 1.75, -6.75)]
        octo(b, 8, 8.5, 0.0, 0.6, 9.5 if not atk else 10.5, 9.0, shell, "foot")
        y = 0.6
        tops = []
        for i, (rx, rz, h, dz) in enumerate(layers):
            octo(b, 8, 8.5 + dz, y, y + h, rx, rz, shell, f"sack{i}")
            tops.append((y, y + h, rx, rz, dz))
            y += h
        # swallowed stones bulging half out of the skin (read from every side), ore for the clear one
        bulge = [(0, 1, 0.5, 2.5), (1, -1, 0.15, 2.25), (2, 1, -0.5, 1.9), (0, -1, -0.6, 2.0), (3, -1, 0.5, 1.5), (4, 1, 0.3, 1.25)]
        for i, (li, sx, fz, r) in enumerate(bulge):
            y0, y1, rx, rz, dz = tops[li]
            c = (8 + sx * (rx * 0.8), (y0 + y1) / 2 + 0.3, 8.5 + dz + fz * rz * 0.8)
            if clear and i % 2 == 0:
                cube(b, c, r * 0.8, ore, f"ore{i}", glow=15)
            else:
                cube(b, c, (r, r * 0.8, r), stone, f"stone{i}")
        glowbox(b, (8.0, 5.5, 8.5 + layers[2][3]), (1.4, 1.4, 1.4), CY2 if clear else V2, "heart")
        # the gullet: a vertical dark slot with a violet rim on the front, eye-glints above
        # side lobes slumping off the sack (breaks the round silhouette)
        for i, (x, z, rx_, h_) in enumerate(((1.0, 11.0, 3.0, 3.25), (15.0, 6.5, 2.75, 2.75), (11.0, 16.5, 2.5, 2.0))):
            octo(b, x, z + (-1.5 if atk else 0), 0.0, h_, rx_, rx_, shell, f"lobe{i}")
        # the gullet: a round hole with a violet rim on the front (it swallows through it); wider on the attack
        y0, y1, rx, rz, dz = tops[2]
        zf = 8.5 + dz - rz - 0.15
        gr = 2.25 if atk else 1.5
        gy = (y0 + y1) / 2 - (0.75 if atk else 0)
        b.box((8 - gr, gy - gr, zf - 0.05), (8 + gr, gy + gr, zf + 0.6), solid(gul), name="gullet")
        for i, (a, bb) in enumerate((((8 - gr - 0.5, gy - gr), (8 - gr, gy + gr)), ((8 + gr, gy - gr), (8 + gr + 0.5, gy + gr)),
                                     ((8 - gr, gy + gr), (8 + gr, gy + gr + 0.5)), ((8 - gr, gy - gr - 0.5), (8 + gr, gy - gr)))):
            b.box((a[0], a[1], zf - 0.1), (bb[0], bb[1], zf + 0.4), solid(rim), name=f"rim{i}", glow=9)
        gh = gr * 2
        y0, y1, rx, rz, dz = tops[3]
        ze = 8.5 + dz - rz - 0.15
        for i, x in enumerate((5.75, 9.25)):
            b.box((x, y0 + 0.75, ze - 0.05), (x + 1.0, y0 + 1.5, ze + 0.3), solid("vio.4" if not clear else "cyan.4"), name=f"eye{i}", glow=12)
        if atk:  # strings of ooze across the open gullet
            for i, x in enumerate((7.25, 8.4)):
                b.box((x, gy - gr + 0.5, zf - 0.3), (x + 0.4, gy + gr - 0.5, zf), solid("ink.2" if not clear else "frost.1"), name=f"string{i}")
    return b


# ================================================================================================ miners
def miner(ident):
    """Entranced miner: a slack-armed digger in a dust-grey work coat with leather knee pads, his helmet split open
    by amethyst that grows out of his skull (the lamp glass grown over, glowing violet), vacant violet eyes, a jaw
    hanging open; a cracked pickaxe drags in one hand. atk: pickaxe heaved high overhead for the swing.
    Lost foreman (variant): brass armband, a whistle on a cord, a coil of broken rope over the shoulder and his lamp
    still burning resonant cyan - only a few small crystals on the shoulder; eyes dark, not violet."""
    fore = ident == "miner_foreman_lost"
    b = RBody(ident, "lost foreman: armband, broken rope, cyan lamp" if fore else "entranced miner: amethyst bursting from the helmet")
    b.k = 0.9
    coat = mat(SLATE, dots("hair_grey.2", 5, 4, 2, SIDES, 1), K.folds("dye_slate.3", "dye_slate.1", 6), bottom("dye_slate.0", 1))
    pants = mat(["ink.1", "dye_indigo.0", "dye_indigo.1", "dye_indigo.2"], on(SIDES, lambda x, y, w, h: "leather.2" if 2 <= y <= 3 else None))
    boot = mat(["ink.0", "leather.0", "leather.1", "leather.2"])
    skin = mat(GREYSKIN)
    eyec = "ink.1" if fore else V2
    face = art("north", ["......", ".EE.EE", "......", "..ss..", ".=kk=.", "..kk.."], {"E": eyec, "s": "hair_grey.1", "=": "hair_grey.0", "k": "ink.0"})
    if fore:
        face = art("north", ["......", ".kE.kE", "......", "..ss..", ".====.", "......"], {"E": "dye_linen.3", "k": "ink.1", "s": "hair_grey.1", "=": "hair_grey.0"})
    head = mat(GREYSKIN, face)
    helm = mat(IRON, top("steel.3", 1), dots("rust.1", 4, 3, 1, SIDES, 1))
    pickh = mat(IRON, dots("steel.3", 3, 2, 1), zig("ink.1", SIDES, (0.5,), 1, 0))
    haft = mat(WOOD, hlines("wood.0", 4, 1))
    belt = mat(LEATH, on(SIDES, lambda x, y, w, h: "bronze.2" if x % 5 == 2 else None))
    rope = mat(["wood.1", "dye_ochre.0", "dye_ochre.1", "dye_ochre.2"], on(ALL, lambda x, y, w, h: "wood.1" if (x + y) % 3 == 0 else None))
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        legs(b, sw if not atk else 22.5, 12, (5.75, 10.25), 6, 6, 3.0, pants, pants, boot)
        o = (8, 12, Z + 0.5)
        lean = -22.5
        b.box((4.0, 11.0, Z - 2.0), (12.0, 21.0, Z + 3.0), coat, rot=("x", lean, o), name="torso")
        b.box((3.75, 11.0, Z - 2.4), (12.25, 12.5, Z + 3.4), belt, name="belt")
        b.box((3.5, 8.0, Z - 2.25), (12.5, 11.5, Z + 3.25), coat, name="coat_tail")
        if fore:
            b.box((2.6, 15.0, Z - 0.5), (4.1, 17.0, Z + 2.0), mat(BRASS), rot=("x", lean, o), name="armband")
            octo(b, 12.5, Z + 2.0, 18.0, 20.0, 2.75, 2.75, rope, "rope")
            b.box((12.5, 13.0, Z + 4.0), (13.5, 18.5, Z + 5.0), rope, name="rope_end")
            b.box((7.25, 17.0, Z - 3.6), (8.75, 18.0, Z - 3.0), mat(BRASS), rot=("x", lean, o), name="whistle")
            amethyst(b, rot_pt((4.5, 20.5, Z + 1.0), "x", lean, o), 2.5, 1.25, ("z", 22.5), "cr0")
        else:
            amethyst(b, rot_pt((4.0, 20.5, Z + 1.0), "x", lean, o), 4.5, 2.0, ("z", 22.5), "cr0")
            amethyst(b, rot_pt((5.5, 20.5, Z + 2.5), "x", lean, o), 3.0, 1.25, ("x", 22.5), "cr1")
        nk = rot_pt((8, 21.0, Z - 0.25), "x", lean, o)
        hx, hy, hz = 8, nk[1] + 3.0 - (1.0 if not fore else 0.0), nk[2] - 1.5
        b.box((hx - 3, hy - 3, hz - 3), (hx + 3, hy + 3, hz + 3), head, name="head")
        # helmet: dome + brim + lamp
        b.box((hx - 3.5, hy + 1.5, hz - 3.5), (hx + 3.5, hy + 3.75, hz + 3.5), helm, name="helm")
        b.box((hx - 4.0, hy + 1.25, hz - 4.25), (hx + 4.0, hy + 1.75, hz + 3.75), helm, name="brim")
        b.box((hx - 1.25, hy + 1.75, hz - 4.25), (hx + 1.25, hy + 3.5, hz - 3.5), mat(BRASS), name="lamp")
        glowbox(b, (hx, hy + 2.6, hz - 4.35), (0.9, 0.7, 0.15), CY2 if fore else V2, "lamp_glass")
        if not fore:
            amethyst(b, (hx - 1.5, hy + 3.5, hz + 0.5), 6.0, 2.25, ("z", 22.5), "crh0", glow=False)
            amethyst(b, (hx + 1.25, hy + 3.5, hz - 0.5), 7.5, 2.5, ("x", -22.5), "crh1")
            amethyst(b, (hx + 2.0, hy + 3.25, hz + 2.0), 4.5, 1.75, ("z", -22.5), "crh2")
            amethyst(b, (hx - 0.5, hy - 0.75, hz - 3.4), 1.6, 1.0, None, "crf", glow=True)
        sh_r = rot_pt((13.0, 20.0, Z + 0.5), "x", lean, o)
        sh_l = rot_pt((3.0, 20.0, Z + 0.5), "x", lean, o)
        if atk:
            hr = arm(b, sh_r, -157.5, -157.5, 4.5, 4.0, 2.5, coat, skin, skin, "arm_r")
            arm(b, sh_l, -135, -157.5, 4.5, 4.0, 2.5, coat, skin, skin, "arm_l")
            top_ = seg(b, (hr[0] - 1.5, hr[1] - 1.0, hr[2] - 1.0), (hr[0] - 1.5, hr[1] + 1.0, hr[2] + 8.0), 1.25, 1.25, haft, "haft")
            b.box((hr[0] - 2.25, top_[1] - 5.0, top_[2] - 0.75), (hr[0] - 0.75, top_[1] + 4.0, top_[2] + 0.75), pickh,
                  rot=("x", 22.5, (hr[0] - 1.5, top_[1], top_[2])), name="pick")
        else:
            limp = 22.5 if not fore else 0.0
            arm(b, sh_l, limp - sw, limp - sw + 22.5, 4.5, 4.0, 2.5, coat, skin, skin, "arm_l")
            hr = arm(b, sh_r, limp + sw * 0.5, limp + 22.5, 4.5, 4.0, 2.5, coat, skin, skin, "arm_r")
            end = seg(b, (hr[0] + 0.5, hr[1] + 1.0, hr[2] - 1.0), (hr[0] + 0.5, 1.5, hr[2] - 6.5), 1.25, 1.25, haft, "haft")
            b.box((hr[0] - 0.25, end[1] - 0.5, end[2] - 4.5), (hr[0] + 1.25, end[1] + 1.25, end[2] + 4.0), pickh, name="pick")
    return b


# ================================================================================================ hollow boar
BOARS = {
    "hollow_boar": dict(hide=["ink.1", "dye_slate.0", "dye_slate.1", "hair_grey.1"], plate="dye_slate.2", belly="dye_slate.0",
                        snout=["hair_grey.0", "hair_grey.1", "hair_grey.2", "hair_grey.3"]),
    "hollow_boar_pale": dict(hide=["hair_grey.1", "hair_grey.2", "dye_linen.2", "dye_linen.3"], plate="parch.5",
                             belly="hair_grey.2", snout=["cloth.1", "cloth.2", "cloth.3", "hp.3"]),
}


def hollow_boar(ident):
    """Blind cliff boar: low-slung and long, a high hunched shoulder, the long head hanging low with smooth blind
    plates where eyes should be, flared pale snout, long tusks curving down and forward; a row of amethyst points along
    the spine. Thin legs, cloven hooves. Walk: diagonal pairs; atk (abyss_gore): head dropped and thrust forward.
    Pale (variant): hairless white hide, pink snout."""
    c = BOARS[ident]
    b = RBody(ident, "pale cliff boar (variant)" if ident.endswith("pale") else "hollow cliff boar: blind, crystal spine, long tusks")
    hide = mat(c["hide"], on(SIDES, lambda x, y, w, h: c["plate"] if y == 1 and x % 3 == 0 else None),
               on(("up",), lambda x, y, w, h: c["plate"] if (x + y) % 4 == 0 else None))
    blind = mat(c["hide"], art("north", ["##..##", "......", ".=..=."], {"#": c["plate"], "=": c["hide"][0]}, dy=1))
    snout = mat(c["snout"], art("north", ["....", ".kk.", "...."], {"k": "ink.1"}, dy=0))
    tusk = mat(BONE, top("parch.5", 1))
    hoof = mat(["ink.0", "ink.1", "ink.2", "ink.3"])
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        atk = fr == "atk"
        ph = {"main": 0, "a": 1, "b": -1, "atk": 0}[fr]
        # body: hunched shoulder mass, long back, rump
        octo(b, 8, 6.0, 9.0, 18.0, 5.0, 4.5, hide, "shoulder")
        b.box((4.0, 18.0, 2.5), (12.0, 19.5, 9.5), hide, name="hump")
        octo(b, 8, 14.0, 8.0, 16.0, 4.6, 5.5, hide, "back")
        octo(b, 8, 20.0, 7.5, 14.0, 4.0, 3.0, hide, "rump")
        b.box((4.5, 7.0, 3.5), (11.5, 9.5, 20.0), mat([c["belly"]] * 4), name="belly")
        b.box((7.5, 10.0, 23.0), (8.5, 13.0, 24.0), hide, name="tail")
        # spine crystals
        for i, (z, hgt, w) in enumerate(((3.5, 5.0, 2.0), (6.5, 6.5, 2.25), (9.5, 5.5, 2.0), (12.5, 4.0, 1.75), (15.5, 3.0, 1.5))):
            ybase = 19.0 if z < 10 else 16.0
            amethyst(b, (8 + (0.75 if i % 2 else -0.75), ybase - 0.5, z), hgt, w, ("x", -22.5), f"sp{i}")
        # head hanging low and forward (lower and further out on the gore)
        hd = 3.0 if atk else 0.0
        hz = 2.0 - hd
        b.box((5.0, 8.0 - hd * 0.5, hz - 3.0), (11.0, 15.0 - hd * 0.3, hz + 4.0), hide, rot=("x", -22.5, (8, 11.0, hz + 1.0)), name="neck")
        b.box((4.5, 6.0 - hd * 0.7, hz - 8.0), (11.5, 13.0 - hd * 0.7, hz + 1.0), blind, name="head")
        b.box((5.5, 4.0 - hd * 0.7, hz - 10.5), (10.5, 8.5 - hd * 0.7, hz - 7.5), snout, name="snout")
        for side in (-1, 1):
            x = 8 + side * 3.25
            yb = 5.0 - hd * 0.7
            e = seg(b, (x, yb + 1.0, hz - 8.0), (x + side * 0.5, yb - 2.5, hz - 9.5), 1.0, 1.0, tusk, f"tusk0{side}")
            seg(b, e, np.array(e) + np.array([0, 1.0, -2.5]), 0.8, 0.8, tusk, f"tusk1{side}")
            b.box((x - side * 0.25 - 0.75, 12.0 - hd * 0.7, hz - 1.5), (x - side * 0.25 + 0.75, 14.0 - hd * 0.7, hz + 0.5), hide,
                  name=f"ear{side}")
        # legs: thin, diagonal pairs swing
        for i, (x, z, p) in enumerate(((5.0, 5.0, 1), (11.0, 5.0, -1), (5.0, 19.5, -1), (11.0, 19.5, 1))):
            a = 22.5 * ph * p
            top_y = 10.0
            kn = seg(b, (x, top_y, z), np.array([x, top_y, z]) + pdir(a) * 5.5, 3.0, 3.0, hide, f"leg{i}")
            ft = seg(b, kn, np.array(kn) + pdir(-a * 0.5) * 4.0, 2.0, 2.0, hide, f"shin{i}")
            b.box((ft[0] - 1.1, max(0.0, ft[1] - 0.5), ft[2] - 1.25), (ft[0] + 1.1, max(0.0, ft[1] - 0.5) + 1.25, ft[2] + 1.0),
                  hoof, name=f"hoof{i}")
    return b


# ================================================================================================ abyss archer
def abyss_archer():
    """Mine-shaft archer (§7 polish, no skeleton): a broad, hunched miner wrapped head to foot in tarred canvas
    strips, his face gone - in its place a round hole into the void (violet rim, black depth), the same holes his
    arrows leave in the floor. Over the wrappings: a cuirass of three shoring planks bound with iron and chain, plank
    pauldrons, a black oilskin coat with a ragged skirt, knee pads; a dented lamp helmet whose lamp is dead; a tin
    canister of violet-fletched arrows on the back; a heavy bow of pit-prop timber with a violet void string.
    atk: full draw - bow arm out, string hand at the hood, body turned into the shot."""
    b = RBody("abyss_archer", "abyss_archer: canvas-wrapped miner with a void hole for a face, plank cuirass, timber bow")
    canvas = mat(["leather.0", "dye_linen.0", "dye_linen.1", "dye_linen.2"],
                 on(ALL, lambda x, y, w, h: "leather.1" if (x + y) % 4 == 0 else None))
    coat = mat(["ink.0", "ink.1", "dye_slate.0", "dye_slate.1"], K.folds("dye_slate.2", "ink.1", 4), tatter("ink.0", None, n=2))
    plank = mat(WOOD, vlines("wood.0", 3, 1, SIDES, 0), on(SIDES, lambda x, y, w, h: "steel.2" if y in (1, h - 2) else None))
    chain = mat(IRON, on(ALL, lambda x, y, w, h: "steel.3" if (x + y) % 2 == 0 else None))
    boot = mat(["ink.0", "leather.0", "leather.1", "leather.2"])
    hood = mat(["leather.0", "dye_linen.0", "dye_linen.1", "dye_linen.2"],
               on(("east", "west", "south", "up"), lambda x, y, w, h: "leather.1" if (x + y * 2) % 5 == 0 else None),
               art("north", ["..vvvv..", ".vkkkkv.", "vkkKKkkv", "vkKKKKkv", "vkkKKkkv", ".vkkkkv.", "..vvvv.."],
                   {"v": V1, "k": "ink.0", "K": "vio.0"}, dy=0))
    helm = mat(IRON, top("steel.3", 1), dots("rust.1", 3, 3, 1, SIDES, 1))
    bow = mat(WOOD, hlines("wood.0", 3, 1), on(SIDES, lambda x, y, w, h: "steel.2" if y % 6 == 0 else None))
    tin = mat(["steel.0", "steel.1", "steel.2", "steel.3"], hlines("rust.1", 4, 1), dots("rust.2", 3, 3, 1, SIDES, 0))
    string = solid(V2)
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        legs(b, sw if not atk else -22.5, 11.5, (5.75, 10.25), 5.75, 5.75, 3.0, canvas, canvas, boot)
        o = (8, 11.5, Z + 0.5)
        lean = -22.5  # hunched forward from the hips
        b.box((3.25, 8.0, Z - 2.5), (12.75, 12.5, Z + 3.5), coat, name="coat_skirt")
        b.box((3.75, 11.0, Z - 2.0), (12.25, 20.5, Z + 3.0), coat, rot=("x", lean, o), name="torso")
        for i, (x0, x1) in enumerate(((3.75, 6.5), (6.75, 9.25), (9.5, 12.25))):
            b.box((x0, 12.5, Z - 3.0), (x1, 20.0, Z - 2.0), plank, rot=("x", lean, o), name=f"plank{i}")
        b.box((3.5, 15.5, Z - 3.25), (12.5, 16.5, Z + 3.25), chain, rot=("x", lean, o), name="chain")
        b.box((3.5, 11.25, Z - 2.75), (12.5, 12.5, Z + 3.5), mat(LEATH), name="belt")
        b.box((2.0, 18.5, Z - 2.5), (5.25, 21.0, Z + 3.0), plank, rot=("x", lean, o), name="pauldron_l")
        b.box((10.75, 18.5, Z - 2.5), (14.0, 21.0, Z + 3.0), plank, rot=("x", lean, o), name="pauldron_r")
        # tin arrow canister on the back, violet fletchings
        b.box((9.0, 13.0, Z + 3.0), (12.0, 21.0, Z + 6.0), tin, rot=("x", lean, o), name="canister")
        for i in range(3):
            p0 = rot_pt((9.6 + i * 0.9, 21.0, Z + 4.5), "x", lean, o)
            b.box((p0[0] - 0.3, p0[1], p0[2] - 0.3), (p0[0] + 0.3, p0[1] + 2.5, p0[2] + 0.3), solid("wood.2"), name=f"shaft{i}")
            b.box((p0[0] - 0.5, p0[1] + 2.0, p0[2] - 0.5), (p0[0] + 0.5, p0[1] + 3.25, p0[2] + 0.5), solid(V1), name=f"fletch{i}", glow=6)
        # wrapped head: canvas hood with the void hole for a face, dead lamp helmet, a trailing wrap
        nk = rot_pt((8, 20.5, Z - 0.25), "x", lean, o)
        hx, hy, hz = 8, nk[1] + 3.25, nk[2] - 1.0
        b.box((hx - 3.5, hy - 3.25, hz - 3.25), (hx + 3.5, hy + 3.0, hz + 3.25), hood, name="hood")
        glowbox(b, (hx, hy - 0.5, hz - 3.3), (1.0, 1.0, 0.05), V1, "void_glint")
        b.box((hx - 4.0, hy + 1.75, hz - 3.75), (hx + 4.0, hy + 4.0, hz + 3.75), helm, name="helm")
        b.box((hx - 4.5, hy + 1.5, hz - 4.5), (hx + 4.5, hy + 2.0, hz + 4.0), helm, name="brim")
        b.box((hx - 1.25, hy + 2.0, hz - 4.75), (hx + 1.25, hy + 3.75, hz - 3.75), mat(["ink.1", "ink.2", "ink.3", "ink.4"]), name="dead_lamp")
        b.box((hx - 1.5, hy - 6.0, hz + 3.0), (hx + 0.5, hy, hz + 4.0), canvas, name="wrap_tail")
        sh_r = rot_pt((13.0, 19.5, Z + 0.5), "x", lean, o)
        sh_l = rot_pt((3.0, 19.5, Z + 0.5), "x", lean, o)
        if atk:
            hl = arm(b, sh_l, 90, 90, 4.5, 4.0, 2.5, coat, canvas, canvas, "arm_l", 1.4)
            hr = arm(b, sh_r, 90, -67.5, 4.0, 3.5, 2.5, coat, canvas, canvas, "arm_r", 1.4)
            bx, by, bz = hl[0], hl[1], hl[2] - 0.5
            seg(b, (bx, by, bz), (bx, by + 9.0, bz + 3.0), 1.75, 1.75, bow, "bow_u")
            seg(b, (bx, by, bz), (bx, by - 9.0, bz + 3.0), 1.75, 1.75, bow, "bow_d")
            sz = hr[2]
            seg(b, (bx, by + 9.0, bz + 3.0), (bx, by, sz), 0.35, 0.35, string, "str_u", glow=15)
            seg(b, (bx, by - 9.0, bz + 3.0), (bx, by, sz), 0.35, 0.35, string, "str_d", glow=15)
            seg(b, (bx, by, sz + 0.5), (bx, by, bz - 3.5), 0.6, 0.6, solid("vio.3"), "arrow", glow=15)
            glowbox(b, (bx, by, bz - 3.8), (0.6, 0.6, 0.6), V2, "arrow_tip")
        else:
            arm(b, sh_r, -sw * 0.5, -sw * 0.5 + 22.5, 4.5, 4.0, 2.5, coat, canvas, canvas, "arm_r", 1.4)
            hl = arm(b, sh_l, sw * 0.5 + 22.5, 45, 4.5, 4.0, 2.5, coat, canvas, canvas, "arm_l", 1.4)
            bx, by, bz = hl[0] - 0.25, hl[1], hl[2]
            seg(b, (bx, by, bz), (bx, by + 9.5, bz + 1.5), 1.75, 1.75, bow, "bow_u")
            seg(b, (bx, by, bz), (bx, max(1.0, by - 9.5), bz + 1.5), 1.75, 1.75, bow, "bow_d")
            seg(b, (bx, by + 9.5, bz + 2.4), (bx, max(1.0, by - 9.5), bz + 2.4), 0.35, 0.35, string, "str", glow=15)
    return b


# ================================================================================================ tendril mass
def tendril_mass():
    """Elite: a round colony of void flesh knotted from many tendrils, bound by a corroded gold ring, four eye
    bulbs on tendrils looking different ways and two more eyes sunk in the mass; feelers drag on the floor. Walk:
    the crown of tendrils sways; atk (grasp / hollow_spread): the tendrils lunge forward together."""
    b = RBody("tendril_mass", "tendril_mass: knotted tendril colony with many eyes, gold ring")
    skin = tendril_skin()
    flesh = mat(["ink.0", "vio.0", "ink.3", "vio.1"], on(SIDES, lambda x, y, w, h: "vio.2" if (x + y * 2) % 5 == 0 else None),
                on(("up",), lambda x, y, w, h: "vio.2" if (x * 3 + y) % 7 == 0 else None))
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        sw = {"main": 0.0, "a": 1.0, "b": -1.0, "atk": 0.0}[fr]
        crack_floor(b, 8.5, "crack", shift=0.15 * sw)
        octo(b, 8, 8, 0.0, 5.0, 8.0, 7.5, flesh, "mass0")
        octo(b, 8, 8, 5.0, 10.0, 7.0, 6.5, flesh, "mass1")
        octo(b, 8, 8.5, 10.0, 13.0, 5.0, 4.5, flesh, "mass2")
        octo(b, 8, 8, 6.5, 8.0, 7.4, 6.9, mat(GOLD, dots("gold.0", 3, 1, 1, SIDES, 0)), "ring")
        for k, (x, y) in enumerate(((5.0, 4.0), (11.0, 9.0))):
            glowbox(b, (x, y, 8 - (7.0 if y < 6 else 6.0) - 0.1), (1.1, 0.8, 0.15), V2, f"sunk{k}")
        eyes = [((4.5, 12.0, 8.0), [(-0.6, 1, 0.1), (-0.5, 1, -0.4), (-0.3, 0.6, -1)]),
                ((11.5, 12.0, 8.0), [(0.6, 1, 0.2), (0.6, 1, -0.2), (0.4, 0.4, -1)]),
                ((8.0, 12.5, 10.0), [(0.0, 1, 0.3), (0.2, 1, 0.0), (0.0, 0.8, -0.5)]),
                ((8.0, 10.0, 13.0), [(0.0, 0.6, 1.0), (0.0, 1, 0.5), (0.0, 0.6, 1.0)])]
        for k, (st, dd) in enumerate(eyes):
            if fr == "atk" and k < 3:
                dd = [(dd[0][0] * 0.5, 1, -0.3), (dd[0][0] * 0.3, 0.3, -1), (0, -0.2, -1)]
            else:
                dd = [(d[0] + 0.25 * sw * (1 if k % 2 else -1), d[1], d[2]) for d in dd]
            tp = tentacle(b, st, dd, [2.5, 2.0, 1.75], [5.0, 4.5, 4.0], skin, f"t{k}")
            void_eye(b, tuple(tp), 1.9, f"e{k}")
        for k, sgn in enumerate((-1, 1)):
            tentacle(b, (8 + sgn * 6, 1.0, 5.0), [(sgn, 0.1, -0.5), (sgn * 0.2, 0.0, -1)], [1.75, 1.25], [5.0, 4.0], skin, f"feel{k}")
    return b


# ================================================================================================ devourer amur
def amur():
    """Boss: the pit's owner, half risen out of the floor - a wide low back of deep-stone plates crusted with
    stalagmites and amethyst clusters, the whole front one huge round maw ringed with three circles of teeth and a
    violet glow deep in the throat, two massive clawed forelegs; the rear sinks into a skirt of rubble. Walk:
    forelegs heave in turn; atk: the maw gapes wider (tooth rings spread, lips peel back)."""
    b = RBody("devourer_amur", "devourer_amur: half-buried pit mouth, tooth rings, crystal back")
    b.k = 0.92
    plate = mat(STONE_D, on(("up",), lambda x, y, w, h: "dye_slate.2" if x % 5 == 0 or y % 5 == 0 else None),
                on(SIDES, lambda x, y, w, h: "dye_slate.2" if y == 0 else ("ink.0" if x % 6 == 0 else None)))
    rubble = mat(["ink.0", "ink.1", "dye_slate.0", "dye_slate.1"], dots("dye_slate.2", 3, 2, 1, ALL, 0))
    lip = mat(["ink.0", "vio.0", "ink.3", "vio.1"], dots("vio.2", 3, 2, 1, SIDES, 0))
    tooth = mat(BONE, top("parch.5", 1), bottom("dye_linen.0", 1))
    throat = mat(["vio.0", "vio.0", "vio.1", "vio.1"])
    stal = mat(STONE, top("dye_slate.3", 1))
    claw = mat(BONE)
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        atk = fr == "atk"
        ph = {"main": 0, "a": 1, "b": -1, "atk": 0}[fr]
        heave = 0.75 * abs(ph) + (2.0 if atk else 0.0)  # atk (§7): the whole front rears up out of the floor
        # rubble skirt at the rear (half-buried look), low wide back
        octo(b, 8, 18.0, 0.0, 3.0, 17.0, 11.0, rubble, "rubble")
        octo(b, 8, 13.0, 2.0 + heave, 12.0 + heave, 14.5, 12.0, plate, "back0")
        octo(b, 8, 13.5, 12.0 + heave, 17.0 + heave, 11.5, 9.5, plate, "back1")
        octo(b, 8, 14.0, 17.0 + heave, 20.0 + heave, 7.5, 6.0, plate, "back2")
        # stalagmites and crystal clusters on the back
        for i, (x, z, hgt) in enumerate(((1.0, 16.0, 6.0), (15.0, 12.0, 5.0), (6.0, 20.0, 4.0), (12.0, 21.0, 5.5))):
            yb = (12.0 if abs(x - 8) > 6 else 17.0) + heave
            b.box((x - 1.25, yb, z - 1.25), (x + 1.25, yb + hgt * 0.6, z + 1.25), stal, name=f"stal{i}")
            b.box((x - 0.6, yb + hgt * 0.6, z - 0.6), (x + 0.6, yb + hgt, z + 0.6), stal, name=f"stalt{i}")
        for i, (x, z, hgt, lean) in enumerate(((5.0, 11.0, 8.0, ("z", 22.5)), (10.5, 10.0, 9.5, ("x", -22.5)),
                                                (8.0, 14.0, 7.0, None), (3.5, 15.0, 5.0, ("z", 45)),
                                                (12.5, 16.5, 6.0, ("z", -22.5)))):
            yb = (17.0 if abs(x - 8) < 6 else 12.0) + heave
            amethyst(b, (x, yb + 2.5, z), hgt, 2.75 if i < 3 else 2.0, lean, f"am{i}", glow=(i == 1))
        # the maw: thick lip ring, three tooth rings, glowing throat
        open_ = 3.25 if atk else 0.0
        mz = -2.5 if atk else 0.0
        my = 10.0 + heave + (1.5 if atk else 0.0)
        R = 9.0 + open_
        disc_xy(b, (8, my, mz + 1.5), R - 2.5, 2.0, throat, throat, "throat")
        glowbox(b, (8, my, mz + 3.0), (3.0 + open_, 3.0 + open_, 0.2), V2, "gullet")
        glowbox(b, (8, my, mz + 2.9), (1.5, 1.5, 0.2), V3, "gullet_c")
        # lip ring (8 blocks round the opening)
        for i in range(8):
            a = i / 8 * 2 * math.pi
            cx, cy = 8 + math.cos(a) * (R - 0.25), my + math.sin(a) * (R - 0.25)
            b.box((cx - 2.25, max(0.0, cy - 2.25), mz - 0.5), (cx + 2.25, cy + 2.25, mz + 3.0), lip, name=f"lip{i}")
        for ring, (rr, n, ln, zz) in enumerate(((R - 2.0, 12, 2.5, mz - 0.25), (R - 4.0, 10, 2.0, mz + 0.75), (R - 5.75, 8, 1.5, mz + 1.75))):
            for i in range(n):
                a = (i + 0.5 * ring) / n * 2 * math.pi
                cx, cy = 8 + math.cos(a) * rr, my + math.sin(a) * rr
                tip = (8 + math.cos(a) * (rr - ln), my + math.sin(a) * (rr - ln), zz - (0.75 if atk else 0.0))
                if cy < 0.5:
                    continue
                seg(b, (cx, cy, zz), tip, 0.9, 0.9, tooth, f"tooth{ring}_{i}")
        if atk:  # a ribbed violet tongue lolls out of the gaping maw
            t0 = (8, my - 3.0, mz + 2.0)
            t1 = seg(b, t0, (8, my - 6.0, mz - 4.0), 3.5, 2.0, throat, "tongue0")
            t2 = seg(b, t1, (8, max(1.5, my - 8.5), mz - 9.0), 2.75, 1.5, throat, "tongue1")
            glowbox(b, (t2[0], t2[1], t2[2]), (1.25, 0.6, 1.25), V2, "tongue_tip")
        # forelegs with claws (atk: both flung forward and up, claws spread for the slam)
        for side in (-1, 1):
            x = 8 + side * 12.0
            if atk:
                sh = (x, 12.0 + heave, 5.0)
                kn = seg(b, sh, (x + side * 2.5, 13.0 + heave, -3.0), 5.0, 5.0, plate, f"arm{side}")
                ft = seg(b, kn, (x + side * 1.5, 8.0 + heave, -8.5), 4.0, 4.0, plate, f"fore{side}")
                b.box((ft[0] - 3.0, ft[1] - 1.0, ft[2] - 3.0), (ft[0] + 3.0, ft[1] + 1.0, ft[2] + 2.0), plate, name=f"paw{side}")
                for t, dx in enumerate((-2.0, 0.0, 2.0)):
                    seg(b, (ft[0] + dx, ft[1], ft[2] - 2.5), (ft[0] + dx * 1.5, ft[1] - 2.5, ft[2] - 5.5), 1.0, 1.0, claw, f"claw{side}{t}")
                continue
            st = 2.5 * ph * side
            sh = (x, 10.0 + heave, 6.0)
            kn = seg(b, sh, (x + side * 2.0, 5.0, 3.0 + st), 5.0, 5.0, plate, f"arm{side}")
            ft = seg(b, kn, (x + side * 1.5, 1.0, 0.0 + st), 4.0, 4.0, plate, f"fore{side}")
            b.box((ft[0] - 3.0, 0.0, ft[2] - 3.0), (ft[0] + 3.0, 2.0, ft[2] + 2.0), plate, name=f"paw{side}")
            for t, dx in enumerate((-2.0, 0.0, 2.0)):
                seg(b, (ft[0] + dx, 1.0, ft[2] - 2.5), (ft[0] + dx, 0.25, ft[2] - 5.5), 1.0, 1.0, claw, f"claw{side}{t}")
    return b


# ================================================================================================ lamp eater
def lamp_eater():
    """Champion: a hunched long-armed stalker of the deep with a huge forward-jutting maw. From its brow a long
    lure-stalk dangles a stolen miner's lamp still glowing cyan in front of its face (the focal point); its sagging
    translucent belly shows two more swallowed lamps, dying grey-blue. snuff / dark_pulse (atk): jaw drops wide,
    lure flares up, claws spread."""
    b = RBody("rare_lamp_eater", "rare_lamp_eater: hunched angler-maw stalker with a stolen lamp lure and lamps in its belly")
    b.k = 0.7
    hide = mat(["ink.1", "dye_slate.0", "dye_slate.1", "dye_slate.2"],
               on(SIDES, lambda x, y, w, h: "dye_slate.0" if (x + y * 2) % 7 == 0 else None),
               on(("up",), lambda x, y, w, h: "dye_slate.3" if (x * 3 + y) % 5 == 0 else None))
    spine = mat(["ink.0", "ink.1", "vio.0", "vio.1"], top("vio.2", 1))
    belly = mat(["ink.1@150", "dye_slate.1@110", "dye_slate.2@95", "dye_slate.3@105"])
    tooth = mat(BONE, top("parch.5", 1))
    mouth = mat(["hp.0", "hp.0", "hp.1", "hp.1"], dots("hp.2", 2, 2, 1, ALL, 0))
    stalk = mat(["ink.1", "dye_slate.0", "dye_slate.1", "dye_slate.2"])
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        # digitigrade legs
        for side, x in ((1, 11.5), (-1, 4.5)):
            s = sw * side
            hip = np.array([x, 19.0, Z + 4.0])
            kn = seg(b, hip, hip + pdir(45 + s) * 8.0, 4.0, 4.0, hide, f"thigh{side}")
            an = seg(b, kn, np.array(kn) + pdir(-30 + s * 0.5) * 8.0, 2.5, 2.5, hide, f"shin{side}")
            ft = seg(b, an, (an[0], 0.5, an[2] - 3.0), 2.0, 2.0, hide, f"meta{side}")
            b.box((ft[0] - 1.75, 0.0, ft[2] - 4.0), (ft[0] + 1.75, 1.25, ft[2] + 1.0), hide, name=f"foot{side}")
            for t, dx in enumerate((-1.0, 1.0)):
                b.box((ft[0] + dx - 0.4, 0.0, ft[2] - 5.0), (ft[0] + dx + 0.4, 0.75, ft[2] - 4.0), tooth, name=f"toe{side}{t}")
        # hunched torso: pelvis block, chest pitched forward, ridge of violet spines along the back
        b.box((3.0, 17.0, Z + 1.0), (13.0, 24.0, Z + 8.0), hide, name="pelvis")
        chest_end = seg(b, (8.0, 21.0, Z + 4.5), (8.0, 31.0, Z - 2.5), 12.0, 9.0, hide, "chest")
        for i in range(4):
            t = (i + 0.5) / 4
            px, py, pz = 8.0, 22.0 + t * 9.5 + 4.0, Z + 7.5 - t * 7.0
            seg(b, (px, py - 1.0, pz), (px, py + 2.5 - i * 0.25, pz + 1.5), 1.25, 2.0, spine, f"spine{i}")
        # sagging translucent belly with two swallowed lamps
        b.box((4.5, 12.5, Z - 4.0), (11.5, 20.0, Z + 3.0), belly, name="belly")
        for k, (x, y, z, col) in enumerate(((6.5, 15.0, Z - 1.5, "frost.1"), (9.5, 14.0, Z + 0.5, "hair_grey.2"))):
            glowbox(b, (x, y, z), (1.25, 1.5, 1.25), col, f"blamp{k}")
            b.box((x - 0.5, y + 1.25, z - 0.5), (x + 0.5, y + 1.9, z + 0.5), mat(BRASS), name=f"bcap{k}")
        # head: wide flat skull jutting forward, separate lower jaw; red maw and two rows of teeth between
        hx, hy, hz = 8.0, chest_end[1] - 0.5, chest_end[2] - 1.0
        drop = 4.5 if atk else 1.5
        b.box((hx - 5.0, hy, hz - 8.0), (hx + 5.0, hy + 4.0, hz + 1.0), hide, name="skull")
        b.box((hx - 4.0, hy + 4.0, hz - 6.0), (hx + 4.0, hy + 5.0, hz + 1.0), hide, name="brow")
        b.box((hx - 4.5, hy - drop - 1.0, hz - 7.5), (hx + 4.5, hy - drop + 1.0, hz + 0.5), hide, name="jaw")
        b.box((hx - 4.0, hy - drop + 1.0, hz - 6.0), (hx + 4.0, hy, hz + 0.0), mouth, name="maw")
        for t in range(5):
            tx = hx - 4.0 + t * 2.0
            b.box((tx, hy - 1.5, hz - 8.0), (tx + 1.0, hy, hz - 6.75), tooth, name=f"ut{t}")
            b.box((tx + 1.0, hy - drop + 1.0, hz - 7.5), (tx + 2.0, hy - drop + 2.5, hz - 6.25), tooth, name=f"lt{t}")
        for side in (-1, 1):   # small white blind eyes high on the skull sides
            b.box((hx + side * 4.25 - 0.75, hy + 2.0, hz - 6.5), (hx + side * 4.25 + 0.75, hy + 3.25, hz - 5.0), solid("frost.2"), name=f"eye{side}", glow=8)
        # lure: stalk arching up from the brow and forward, lamp hanging in front of the face
        base = np.array([hx, hy + 5.0, hz - 3.0])
        lift = 30.0 if atk else 0.0
        p1 = seg(b, base, base + pdir(157.5 - lift * 0.25) * 6.0, 1.0, 1.0, stalk, "lure0")
        p2 = seg(b, p1, np.array(p1) + pdir(112.5 - lift) * 6.0, 0.9, 0.9, stalk, "lure1")
        p3 = seg(b, p2, np.array(p2) + pdir(22.5 if not atk else 67.5) * 3.0, 0.6, 0.6, solid("ink.1"), "lure2")
        lx, ly, lz = p3
        b.box((lx - 1.5, ly - 0.75, lz - 1.5), (lx + 1.5, ly, lz + 1.5), mat(BRASS), name="lamp_cap")
        glowbox(b, (lx, ly - 2.5, lz), (1.25, 1.75, 1.25), CY2, "lamp")
        b.box((lx - 1.5, ly - 4.75, lz - 1.5), (lx + 1.5, ly - 4.25, lz + 1.5), mat(BRASS), name="lamp_base")
        # long arms reaching to the ground, three hooked claws each
        for side in (-1, 1):
            sh = np.array([8 + side * 6.5, 28.0, Z - 0.5])
            a1 = 22.5 - sw * side * 0.5 if not atk else 90.0
            el = seg(b, sh, sh + pdir(a1) * 9.0, 2.75, 2.75, hide, f"arm{side}")
            wr = seg(b, el, np.array(el) + pdir(a1 + 22.5 if not atk else 135.0) * 9.0, 2.25, 2.25, hide, f"fore{side}")
            for t, dx in enumerate((-1.0, 0.0, 1.0)):
                d = pdir(22.5) if not atk else pdir(112.5)
                seg(b, wr, np.array(wr) + d * 3.0 + np.array([dx * side * 0.5 + dx, 0, 0]), 0.7, 0.7, tooth, f"claw{side}{t}")
    return b


# humanoid mass pass (docs/modules/mob_remake.md §7): mob -> (width x, depth z); heights raised in BUILDERS
HUMANOID_MASS = {
    "abyss_priest": (1.3, 1.25),
    "abyss_hierarch": (1.25, 1.2),
    "entranced_miner": (1.25, 1.2),
    "miner_foreman_lost": (1.25, 1.2),
    "abyss_archer": (1.15, 1.15),
}
K.mb.MASS.update({f"remake/{m}": v for m, v in HUMANOID_MASS.items()})

BUILDERS = {
    "hollow_tendril": (hollow_tendril, dict(height=2.6, shadow=0.45, death="fade")),
    "abyss_priest": (lambda: priest("abyss_priest"), dict(height=2.15, shadow=0.45)),
    "hollow_crawler": (hollow_crawler, dict(ps=0.8, shadow=0.7)),
    "null_ooze": (lambda: null_ooze("null_ooze"), dict(ps=0.36, shadow=0.35, walk=[], squash=True, death="fade")),
    "entranced_miner": (lambda: miner("entranced_miner"), dict(height=2.15, shadow=0.45)),
    "hollow_boar": (lambda: hollow_boar("hollow_boar"), dict(ps=0.85, shadow=0.7)),
    "abyss_archer": (abyss_archer, dict(height=2.15, shadow=0.45)),
    "abyss_hierarch": (lambda: priest("abyss_hierarch"), dict(height=2.85, shadow=0.55, plate=0.4)),
    "tendril_mass": (tendril_mass, dict(height=2.6, shadow=0.7, death="fade")),
    "devourer_amur": (amur, dict(ps=0.85, shadow=1.6, walk=["a", "main", "b", "main"])),
    "null_ooze_clear": (lambda: null_ooze("null_ooze_clear"), dict(ps=0.37, shadow=0.35, walk=[], squash=True, death="fade")),
    "hollow_boar_pale": (lambda: hollow_boar("hollow_boar_pale"), dict(ps=0.85, shadow=0.7)),
    "miner_foreman_lost": (lambda: miner("miner_foreman_lost"), dict(height=2.3, shadow=0.5)),
    "rare_lamp_eater": (lamp_eater, dict(height=3.7, shadow=0.6, plate=0.2)),
}


def build_all(only=None):
    return [(fn(), meta) for ident, (fn, meta) in BUILDERS.items() if not only or ident in only]


def yaml_file(ident):
    for f in ("06_deep.yml", "09_variants.yml", "10_rares.yml"):
        p = MOBS / f
        if any(l.rstrip() == f"{ident}:" for l in p.read_text(encoding="utf-8").splitlines()):
            return p
    raise KeyError(ident)


def base_scale(ident):
    import yaml
    d = yaml.safe_load(yaml_file(ident).read_text(encoding="utf-8"))[ident]
    s = float(d.get("scale", 1) or 1)
    if d.get("entity") in ("slime", "magma_cube"):
        s *= float(d.get("size", 1) or 1)
    return s


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--no-yaml", action="store_true")
    ap.add_argument("only", nargs="*")
    a = ap.parse_args(argv)
    allb = build_all()
    K.write([b for b, _ in allb], ITEMS, HEADER)
    built = [x for x in allb if not a.only or x[0].mob in a.only]
    if not a.no_yaml:
        for b, meta in built:
            m = dict(meta)
            ps = m.pop("ps", None)
            hgt = m.pop("height", None)
            if ps is None:
                ps = hgt / (float(b.bbox("main")[1][1]) / 16) / base_scale(b.mob)
            frames = list(b.frames)
            walk = m.pop("walk", [f for f in frames if f in ("a", "b", "c")])
            atk = "atk" if "atk" in frames else None
            K.replace_body(yaml_file(b.mob), b.mob, K.body_yaml(b.mob, ps, walk=walk, atk=atk, **m))
    for b, _ in built:
        print(b.mob, {f: len(v) for f, v in b.frames.items()}, "top", round(float(b.bbox("main")[1][1]), 2))
    return 0


if __name__ == "__main__":
    sys.exit(main())
