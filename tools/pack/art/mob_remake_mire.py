#!/usr/bin/env python3
"""Region 5 잿빛 늪 (Ashen Mire) monster remakes (docs/modules/mob_remake.md §3.5, §7 progress).

Fourteen standalone rig models - no vanilla body, head, pose or proportion: bogkeepers, witches and the matron are
stooped mire folk with heads modelled into the rig; toads are flat warty mud toads (not frogs); oozes are tar drops
with a puddle skirt (not cubes); the crow is a heavy-beaked ash crow; the leech a swollen segmented worm.
Palette: band M (mob_bodies.md §3.1) - soot ``ash``, ember cracks ``fire``, sulphur ``lightning``/``dye_ochre``,
mud and mangrove ``wood``/``leather``, verdigris bell shards ``cyan`` low steps, bog moss ``dye_moss``.

Run: python3 tools/pack/art/mob_remake_mire.py [--no-yaml]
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
from mob_remake_kit_md import (RBody, art, bottom, chain, cube, dome, dots, edges, glowbox, grain, hlines, mat, octo,  # noqa: E402,F401
                               on, pdir, scales, sdir, seg, solid, tatter, top, vlines, zig, SIDES, ALL)

ROOT = HERE.parents[2]
ITEMS = ROOT / "resourcepack" / "items" / "mob_remake_mire.yml"
MOBS = ROOT / "plugin" / "src" / "main" / "resources" / "content" / "mobs"
HEADER = """Region 5 (잿빛 늪) remade monster rigs - tools/pack/art/mob_remake_mire.py (docs/modules/mob_remake.md).
One standalone model per monster: mob_body/remake/<id> (rest), _a/_b(/_c) walk, _atk attack or cast."""

Z = 8.0  # body centre on z (the part point); forward = -z

# ------------------------------------------------------------------------------------------------ palette (band M)
ASH = ["ash.0", "ash.1", "ash.2", "ash.3"]
ASH_L = ["ash.1", "ash.2", "ash.3", "ash.4"]
MUD = ["wood.0", "wood.1", "leather.1", "leather.2"]
MUDD = ["ink.1", "wood.0", "wood.1", "leather.1"]
WOOD = ["wood.0", "wood.1", "wood.2", "wood.3"]
LEATH = ["leather.0", "leather.1", "leather.2", "leather.3"]
VERD = ["cyan.0", "set.0", "cyan.1", "set.1"]
RUST = ["rust.0", "rust.1", "rust.2", "rust.3"]
IRON = ["steel.0", "ink.3", "steel.1", "steel.2"]
MOSS = ["dye_moss.0", "dye_moss.1", "dye_moss.2", "dye_moss.3"]
SKIN = ["skin_e.0", "skin_e.1", "skin_e.2", "skin_e.3"]
CRONE = ["hair_grey.0", "dye_slate.1", "dye_slate.2", "hair_grey.1"]
HAIR = ["hair_grey.0", "hair_grey.1", "hair_grey.2", "hair_grey.3"]
LINEN = ["dye_linen.0", "dye_linen.1", "dye_linen.2", "dye_linen.3"]
EMB, EMB2, EMB3 = "fire.0", "fire.1", "fire.2"
SUL, SUL2 = "lightning.0", "lightning.1"


def rot_pt(p, axis, ang, o):
    R = K.rot_matrix(axis, ang)
    p, o = np.asarray(p, float), np.asarray(o, float)
    return tuple(R @ (p - o) + o)


# ================================================================================================ humanoid parts
def legs(b, swing, hip, xs, l1, l2, w, thigh, shin, boot, d=None, foot_len=3.0, name="leg"):
    """Two legs from (x, hip, Z): thigh and shin in the y-z plane, a foot box pointing forward at the shin end.
    swing > 0: right leg forward, left leg back. Feet never go below y = 0 (l1 + l2 = hip)."""
    d = d or w
    for side, x in ((1, xs[1]), (-1, xs[0])):
        s = swing * side
        a1 = s
        a2 = 0.0 if s >= 0 else s
        p0 = (x, hip, Z + 0.5)
        k = seg(b, p0, np.array(p0) + pdir(a1) * l1, w, d, thigh, f"{name}_t{side}")
        e = seg(b, k, np.array(k) + pdir(a2) * l2, w - 0.3, d - 0.3, shin, f"{name}_s{side}")
        fy = max(0.0, e[1] - 0.25)
        b.box((x - w / 2 - 0.15, fy, e[2] - foot_len + 0.5), (x + w / 2 + 0.15, fy + 1.75, e[2] + 1.5), boot,
              name=f"{name}_f{side}")


def arm(b, sh, a1, a2, l1, l2, w, upper, fore, hand, name, hand_size=1.2, roll=None):
    """Arm from shoulder ``sh``: upper arm at pitch a1, forearm at pitch a2 (or vectors). Returns the hand point."""
    d1 = pdir(a1) if not hasattr(a1, "__len__") else np.asarray(a1, float)
    d2 = pdir(a2) if not hasattr(a2, "__len__") else np.asarray(a2, float)
    e = seg(b, sh, np.array(sh) + d1 / np.linalg.norm(d1) * l1, w, w, upper, f"{name}_u")
    h = seg(b, e, np.array(e) + d2 / np.linalg.norm(d2) * l2, w - 0.25, w - 0.25, fore, f"{name}_f")
    cube(b, h, hand_size, hand, f"{name}_h")
    return np.asarray(h)


# ================================================================================================ ash_bogkeeper
def bell_helm(b, c, r, paint, lip, name, crack=None):
    """A broken bell worn as a helmet: lip ring, two dome tiers and a crown knob, centred on c (x, y_bottom, z)."""
    x, y, z = c
    octo(b, x, z, y, y + 1.0, r + 0.6, r + 0.6, lip, f"{name}_lip")
    octo(b, x, z, y + 1.0, y + 3.0, r, r, paint, f"{name}_d0")
    octo(b, x, z, y + 3.0, y + 4.5, r - 1.0, r - 1.0, paint, f"{name}_d1")
    b.box((x - 0.75, y + 4.5, z - 0.75), (x + 0.75, y + 5.5, z + 0.75), lip, name=f"{name}_knob")


def bogkeeper():
    """Stooped bog warden: ash-caked ragged coat with drooping tatters, mud waders, a sunken bell worn as a helmet and
    a verdigris shard mask with ember eye slits, a long mangrove pole ending in a rusted bell hook. Attack
    (ember_grasp charge / melee): lunging spear thrust with the hook levelled forward, free arm flung back."""
    b = RBody("ash_bogkeeper", "ash_bogkeeper: stooped bog warden, bell helmet, shard mask, hooked pole", tex=256)
    coat = mat(ASH, K.folds("ash.3", "ash.1", 4), tatter("ash.0", None, n=2), dots("ash.4", 7, 5, 3, SIDES, 2))
    coat_up = mat(ASH, K.folds("ash.3", "ash.1", 4))
    rag = mat(ASH, K.folds("ash.3", "ash.0", 3), dots("ash.4", 5, 4, 2, SIDES, 1), tatter("ash.0", None, n=1))
    wader = mat(MUDD, hlines("wood.0", 4, 2), top("leather.2", 1), dots("dye_moss.1", 4, 3, 2, SIDES, 1))
    boot = mat(MUDD, top("leather.1", 1))
    shirt = mat(MUD, zig(EMB2, ("north",), (0.5,), 2, 1), vlines("wood.0", 2, 0, ("east", "west")))
    hood = mat(ASH, art("north", ["#      #",
                                   "##    ##"], {"#": "ash.3"}, dy=0))
    mask_face = art("north", [" ###### ",
                              "#oo##oo#",
                              "#.=..=.#",
                              "#......#",
                              " #.==.# ",
                              "  #..#  "], {"#": "set.0", "o": EMB, "=": "ink.1", ".": None})
    mask = mat(VERD, mask_face)
    bell = mat(VERD, zig("ink.2", ("north", "east"), (0.4,), 1, 0), dots("set.1", 3, 2, 1, SIDES, 0))
    lip = mat(["cyan.0", "cyan.1", "set.1", "cyan.3"])
    rope = mat(["wood.0", "wood.1", "wood.2", "wood.3"], hlines("wood.0", 2, 0))
    pole = mat(WOOD, hlines("wood.0", 5, 2), dots("dye_moss.2", 6, 4, 3, SIDES, 0))
    hook = mat(RUST, dots("rust.3", 3, 2, 1))
    skin = mat(SKIN)
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        atk = fr == "atk"
        lean = -22.5
        legs(b, 22.5 if atk else sw, 12, (5.5, 10.5), 6, 6, 3, wader, wader, boot)
        o = (8, 12, Z + 0.5)
        # coat skirt (upright) with tatters, leaning torso, shawl, root belt
        b.box((3.25, 6.5, Z - 2.5), (12.75, 13.5, Z + 3.5), coat, name="skirt")
        K.strips(b, 3.25, 12.75, Z - 2.5, Z + 3.5, 7.0, (3.0, 1.5, 2.25, 3.5, 1.0), rag, "hem")
        b.box((3.5, 12, Z - 2), (12.5, 21, Z + 3), coat_up, rot=("x", lean, o), name="torso")
        b.box((5.5, 13, Z - 2.3), (10.5, 20.5, Z - 2), shirt, rot=("x", lean, o), name="shirt")
        b.box((3.4, 12.5, Z - 2.7), (12.6, 14, Z + 3.7), rope, name="belt")
        b.box((7.5, 9.5, Z - 3.2), (9.5, 12.5, Z - 2.7), lip, name="belt_bell")
        b.box((2.25, 18.0, Z - 3.25), (13.75, 21.5, Z + 4.25), rag, rot=("x", lean, o), name="shawl")
        K.strips(b, 2.25, 13.75, Z - 3.25, Z + 4.25, 18.0, (2.5, 4.0, 1.5, 3.0), rag, "shawl_t", side="back")
        # head: hood, ember-slit mask, sunken bell helmet
        neck = rot_pt((8, 21, Z - 0.5), "x", lean, o)
        hc = (8, neck[1] + 2.0, neck[2] - 2.0 - (1.0 if atk else 0))
        b.box((hc[0] - 3.5, hc[1] - 3, hc[2] - 3.5), (hc[0] + 3.5, hc[1] + 3.5, hc[2] + 3.5), hood, name="hood")
        b.box((hc[0] - 3.0, hc[1] - 3.0, hc[2] - 3.9), (hc[0] + 3.0, hc[1] + 2.5, hc[2] - 3.5), mask, name="mask")
        glowbox(b, (hc[0] - 1.5, hc[1] + 1.25, hc[2] - 4.0), (0.75, 0.35, 0.2), EMB2, "eye_l")
        glowbox(b, (hc[0] + 1.5, hc[1] + 1.25, hc[2] - 4.0), (0.75, 0.35, 0.2), EMB2, "eye_r")
        bell_helm(b, (hc[0], hc[1] + 2.25, hc[2] + 0.25), 3.6, bell, lip, "helm")
        sh_r = rot_pt((13.25, 20, Z + 0.5), "x", lean, o)
        sh_l = rot_pt((2.75, 20, Z + 0.5), "x", lean, o)
        if atk:
            hr = arm(b, sh_r, 90, 90, 4.5, 4.5, 2.5, coat_up, coat_up, skin, "arm_r")
            arm(b, sh_l, -45, -22.5, 4.5, 4.5, 2.5, coat_up, coat_up, skin, "arm_l")
            px = hr[0] + 1.0
            end = seg(b, (px, hr[1], hr[2] + 10), (px, hr[1], -14.5), 1.25, 1.25, pole, "pole")
            seg(b, (px, end[1] - 0.5, end[2] + 0.25), (px, end[1] + 3.5, end[2] + 0.25), 1.5, 1.5, hook, "hook0")
            seg(b, (px, end[1] + 3.0, end[2]), (px, end[1] + 3.0, end[2] + 3.5), 1.25, 1.25, hook, "hook1")
            seg(b, (px, end[1] + 3.0, end[2] + 3.25), (px, end[1] + 1.5, end[2] + 3.25), 1, 1, hook, "hook2")
        else:
            asw = -sw
            arm(b, sh_l, asw, asw + 22.5, 4.5, 4.5, 2.5, coat_up, coat_up, skin, "arm_l")
            hr = arm(b, sh_r, 22.5, 67.5, 4.5, 4.0, 2.5, coat_up, coat_up, skin, "arm_r")
            px, pz = hr[0] + 0.75, hr[2]
            seg(b, (px, 0.5, pz), (px, 29, pz), 1.25, 1.25, pole, "pole")
            seg(b, (px, 28.5, pz + 0.25), (px, 28.5, pz - 4.0), 1.5, 1.5, hook, "hook0")
            seg(b, (px, 29.0, pz - 3.75), (px, 25.5, pz - 3.75), 1.25, 1.25, hook, "hook1")
            seg(b, (px, 25.75, pz - 3.75), (px, 25.75, pz - 2.25), 1, 1, hook, "hook2")
    return b


# ================================================================================================ shared mire folk
def skirt_tiers(b, cx, cz, y_top, tiers, paint, name, dz=0.0, dx=0.0):
    """Long skirt: octagonal tiers from the waist down, each wider; (rx, rz, h). dz/dx sway the lower tiers."""
    y = y_top
    for i, (rx, rz, h) in enumerate(tiers):
        k = i / max(1, len(tiers) - 1)
        octo(b, cx + dx * k, cz + dz * k, y - h, y, rx, rz, paint, f"{name}{i}")
        y -= h
    return y


def roof(b, x0, x1, z0, z1, y0, rise, paint, ridge, name):
    """A-frame shingle roof: two slabs pitched 45 degrees about z meeting at the ridge (x centre)."""
    cx = (x0 + x1) / 2
    hw = (x1 - x0) / 2
    t = 1.0
    ln = hw * 1.42
    # left slab: from the left eave up to the ridge
    for side in (-1, 1):
        mx = cx + side * hw / 2
        my = y0 + rise / 2
        b.box((mx - ln / 2, my - t / 2, z0), (mx + ln / 2, my + t / 2, z1), paint,
              rot=("z", -45 * side, (mx, my, (z0 + z1) / 2)), name=f"{name}{side}")
    b.box((cx - 0.75, y0 + rise - 0.6, z0 - 0.3), (cx + 0.75, y0 + rise + 0.6, z1 + 0.3), ridge, name=f"{name}_ridge")


def shingles(R):
    return mat(R, on(("up", "down"), lambda x, y, w, h: R[1] if y % 2 == 0 and (x + y // 2) % 3 == 0 else
                     (R[3] if y % 2 == 1 else None)), on(SIDES, lambda x, y, w, h: R[1] if x % 2 == 0 else None))


# ================================================================================================ mire_witch
def mire_witch():
    """Hunchbacked bog crone carrying a whole shingled hut roof on her hump (smoking chimney with an ember mouth),
    stringy grey hair falling round a narrow sulphur-eyed face, mud-hemmed skirt to the ground, wicker basket on the
    hip and a long iron ladle. Cast (hex_cloud / void orbs): ladle raised overhead, the free hand thrust forward."""
    b = RBody("mire_witch", "mire_witch: hunchback crone with a hut roof on her back, ladle, basket", tex=256)
    skirt = mat(["ash.0", "dye_moss.1", "dye_moss.2", "dye_moss.3"], bottom("wood.1", 1), top("dye_moss.1", 1),
                K.folds("dye_moss.3", "dye_moss.1", 5), dots("wood.1", 7, 2, 3, SIDES, 1), flat_sides=True)
    apron = mat(LINEN, bottom("wood.1", 2), dots("dye_moss.1", 3, 3, 1, ("north",), 1), edges("dye_linen.0", ("north",)))
    shawl = mat(["ink.2", "ash.1", "ash.2", "ash.3"], K.folds("ash.3", "ash.1", 4), tatter("ink.2", None, n=1))
    face = art("north", ["#....#",
                         "#Y..Y#",
                         ".o..o.",
                         "..ss..",
                         ".=TT=.",
                         "..==.."], {"#": "hair_grey.1", "Y": SUL2, "o": "ink.1", "s": "skin_d.1", "=": "ink.1",
                                    "T": "dye_linen.2"})
    head = mat(["skin_d.0", "skin_d.1", "skin_d.2", "skin_d.3"], face)
    hair = mat(["hair_grey.0", "hair_grey.0", "hair_grey.1", "hair_grey.2"], vlines("ash.1", 2, 0, SIDES, 0))
    sh = shingles(["wood.0", "wood.1", "leather.1", "leather.2"])
    wall = mat(MUD, grain("wood.0", SIDES), art("south", ["####", "#oo#", "#oo#", "####"], {"#": "wood.0", "o": SUL}, dy=1))
    brick = mat(["ink.2", "rust.0", "rust.1", "rust.2"], hlines("ink.2", 2, 0), on(SIDES, lambda x, y, w, h: "ink.2" if (x + (y // 2) * 2) % 4 == 0 and y % 2 else None))
    ladle = mat(IRON, dots("steel.3", 4, 2, 1))
    basket = mat(["wood.0", "dye_ochre.0", "dye_ochre.1", "dye_ochre.2"], on(SIDES, lambda x, y, w, h: "dye_ochre.0" if (x + y) % 2 == 0 else None))
    skin = mat(["skin_d.0", "skin_d.1", "skin_d.2", "skin_d.3"])
    boot = mat(MUDD)
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 1, "b": -1, "atk": 0}[fr]
        # feet peeking under the skirt
        for side, x in ((1, 10.0), (-1, 6.0)):
            dz = -1.5 * sw * side
            b.box((x - 1.25, 0, Z - 3 + dz), (x + 1.25, 1.5, Z + 1 + dz), boot, name=f"foot{side}")
        skirt_tiers(b, 8, Z + 0.5, 11.5, [(4.5, 3.5, 3.5), (5.25, 4.25, 3.5), (6.0, 5.0, 3.5)], skirt, "skirt",
                    dz=0.6 * sw, dx=0.4 * sw)
        b.box((5.0, 2.0, Z - 4.9), (11.0, 11.5, Z - 3.6), apron, name="apron")
        # hunched torso: waist, chest leaning forward, a big hump
        o = (8, 11, Z + 0.5)
        lean = -45 if not atk else -22.5
        b.box((4.0, 10.5, Z - 2.5), (12.0, 18.5, Z + 3.0), shawl, rot=("x", lean, o), name="torso")
        b.box((3.5, 15.0, Z - 0.5), (12.5, 21.0, Z + 6.0), shawl, rot=("x", -22.5, o), name="hump")
        # hut roof on the hump with a brick chimney
        rc = rot_pt((8, 21.0, Z + 3.0), "x", -22.5, o)
        roof(b, 1.5, 14.5, rc[2] - 4.5, rc[2] + 5.5, rc[1] - 1.0, 6.0, sh, mat(WOOD), "roof")
        b.box((3.5, rc[1] - 3.0, rc[2] - 3.5), (12.5, rc[1] + 0.5, rc[2] + 4.5), wall, name="hutwall")
        b.box((10.0, rc[1] + 2.5, rc[2] + 1.0), (12.5, rc[1] + 8.0, rc[2] + 3.5), brick, name="chimney")
        glowbox(b, (11.25, rc[1] + 8.1, rc[2] + 2.25), (1.0, 0.15, 1.0), EMB2, "chim_fire")
        # head hanging forward under the eave, hair falling around it
        hc = rot_pt((8, 19.5, Z - 3.5), "x", lean, o) if not atk else rot_pt((8, 20.5, Z - 2.5), "x", lean, o)
        hx, hy, hz = hc
        b.box((hx - 3, hy - 3.5, hz - 3), (hx + 3, hy + 2.5, hz + 3), head, name="head")
        b.box((hx - 3.5, hy + 1.5, hz - 3.25), (hx + 3.5, hy + 3.25, hz + 3.5), hair, name="hair_top")
        for i, (x0, ln) in enumerate(((-3.6, 7.0), (2.85, 7.5), (-2.4, 2.5), (1.4, 3.0))):
            zf = hz - 3.3 if i >= 2 else hz - 2.0
            b.box((hx + x0, hy + 2.0 - ln, zf), (hx + x0 + 0.75, hy + 2.0, zf + (0.6 if i >= 2 else 4.5)), hair,
                  name=f"hair{i}")
        glowbox(b, (hx - 1.25, hy + 0.5, hz - 3.1), (0.5, 0.35, 0.15), SUL2, "eye_l")
        glowbox(b, (hx + 1.25, hy + 0.5, hz - 3.1), (0.5, 0.35, 0.15), SUL2, "eye_r")
        sh_r = rot_pt((12.5, 17.5, Z + 0.5), "x", lean, o)
        sh_l = rot_pt((3.5, 17.5, Z + 0.5), "x", lean, o)
        if atk:
            hr = arm(b, sh_r, 157.5, 180, 4.0, 4.0, 2.25, shawl, skin, skin, "arm_r")
            hl = arm(b, sh_l, 90, 112.5, 4.0, 4.0, 2.25, shawl, skin, skin, "arm_l")
            glowbox(b, hl + np.array([0, 0, -1.6]), (0.9, 0.9, 0.4), "vio.4", "hex")
            top_ = seg(b, hr + np.array([0, -3, 0]), np.array([hr[0], min(30.5, hr[1] + 8.5), hr[2]]), 1, 1, ladle, "ladle")
            b.box((hr[0] - 1.75, top_[1] - 0.5, hr[2] - 3.5), (hr[0] + 1.75, top_[1] + 1.5, hr[2] - 0.5), ladle,
                  name="ladle_bowl")
        else:
            hr = arm(b, sh_r, 22.5 - 22.5 * sw, 67.5, 4.0, 4.0, 2.25, shawl, skin, skin, "arm_r")
            arm(b, sh_l, 0 + 22.5 * sw, 22.5, 4.0, 4.0, 2.25, shawl, skin, skin, "arm_l")
            seg(b, (hr[0], hr[1] - 7.5, hr[2]), (hr[0], hr[1] + 3.0, hr[2]), 1, 1, ladle, "ladle")
            b.box((hr[0] - 1.75, hr[1] - 9.0, hr[2] - 1.75), (hr[0] + 1.75, hr[1] - 7.0, hr[2] + 1.75), ladle,
                  name="ladle_bowl")
        # basket on the left hip with two mushrooms
        b.box((1.0, 7.0, Z - 2.0), (4.0, 10.5, Z + 2.0), basket, name="basket")
        b.box((1.5, 10.5, Z - 1.25), (2.75, 11.5, Z + 0.0), mat(["hp.0", "hp.1", "fire.0", "fire.1"]), name="shroom0")
        b.box((2.5, 10.5, Z + 0.25), (3.5, 12.0, Z + 1.25), mat(LINEN), name="bottle")
    return b


# ================================================================================================ ash_bellringer
def ash_bellringer():
    """Gaunt soot-black bellringer with a gallows yoke on his back holding a small verdigris bell over his own head,
    ears bound in rags (deafened), ember eyes, rope belt, a heavy bronze-headed mallet. Attack (melee / toll_slam):
    mallet raised high overhead for the ground slam."""
    b = RBody("ash_bellringer", "ash_bellringer: gaunt bellringer, bell on a yoke above the head, mallet", tex=256)
    b.k = 0.84
    robe = mat(["ink.1", "ash.0", "ash.1", "ash.2"], K.folds("ash.2", "ash.0", 4), zig(EMB, SIDES, (0.5,), 2, 4),
               tatter("ink.1", None, n=2))
    sleeve = mat(["ink.1", "ash.0", "ash.1", "ash.2"], K.folds("ash.2", "ash.0", 4), bottom(EMB, 1))
    face = art("north", ["......",
                         ".=..=.",
                         ".oo.oo",
                         "......",
                         "..ss..",
                         ".====.",
                         "......"], {"=": "ash.0", "o": EMB2, "s": "ash.2", "o2": EMB})
    head = mat(["ash.1", "ash.2", "ash.3", "ash.4"], face)
    band = mat(LINEN, hlines("dye_linen.0", 2, 0), dots("wood.1", 3, 2, 1, SIDES, 0))
    rope = mat(["wood.1", "dye_ochre.0", "dye_ochre.1", "dye_ochre.2"], on(SIDES, lambda x, y, w, h: "wood.1" if (x + y) % 3 == 0 else None))
    yoke = mat(WOOD, grain("wood.0", ALL))
    bell = mat(VERD, dots("set.1", 3, 2, 1, SIDES, 0), zig("ink.2", ("north",), (0.6,), 1, 1))
    lip = mat(["cyan.0", "cyan.1", "set.1", "cyan.3"])
    mallet = mat(["bronze.0", "bronze.1", "bronze.2", "bronze.3"], hlines("bronze.0", 3, 1), dots("bronze.3", 4, 3, 1))
    haft = mat(WOOD, hlines("wood.0", 4, 1))
    skin = mat(["ash.1", "ash.2", "ash.3", "ash.4"])
    leg = mat(["ink.1", "ash.0", "ash.1", "ash.2"], on(SIDES, lambda x, y, w, h: "wood.1" if y in (1, 2) else None))
    boot = mat(MUDD)
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        legs(b, sw, 13, (6.0, 10.0), 6.5, 6.5, 2.5, leg, leg, boot)
        o = (8, 13, Z + 0.5)
        lean = -22.5
        # long robe: skirt to the shins, narrow chest, rope belt
        b.box((4.0, 5.0, Z - 2.25), (12.0, 14.0, Z + 3.25), robe, name="robe_low")
        b.box((4.5, 13.0, Z - 1.75), (11.5, 23.0, Z + 2.75), robe, rot=("x", lean, o), name="chest")
        b.box((3.9, 13.0, Z - 2.4), (12.1, 14.25, Z + 3.4), rope, name="belt")
        b.box((9.5, 8.5, Z - 2.75), (10.5, 13.0, Z - 2.25), rope, name="belt_end")
        # yoke: a post up the back, an arm forward over the head, the bell hanging from it
        bk = rot_pt((8, 22.0, Z + 3.25), "x", lean, o)
        post_top = (8, 37.5, bk[2] + 1.0)
        seg(b, (8, bk[1] - 8, bk[2] + 0.5), post_top, 1.5, 1.5, yoke, "post")
        arm_end = (8, post_top[1] - 0.5, post_top[2] - 11.0)
        seg(b, (8, post_top[1] - 0.5, post_top[2] + 0.5), arm_end, 1.5, 1.5, yoke, "yoke")
        sway = {"main": 0, "a": 0.6, "b": -0.6, "atk": 0}[fr]
        bx, by, bz = arm_end[0] + sway, arm_end[1] - 1.0, arm_end[2] + 1.0
        b.box((bx - 0.4, by - 1.0, bz - 0.4), (bx + 0.4, by + 0.5, bz + 0.4), rope, name="bell_rope")
        octo(b, bx, bz, by - 4.0, by - 1.0, 1.75, 1.75, bell, "bell")
        octo(b, bx, bz, by - 4.75, by - 4.0, 2.5, 2.5, lip, "bell_lip")
        b.box((bx - 0.4, by - 5.5, bz - 0.4), (bx + 0.4, by - 4.5, bz + 0.4), mat(IRON), name="clapper")
        # head: bald, ears bound in a rag band, ember eyes
        nk = rot_pt((8, 23.0, Z + 0.25), "x", lean, o)
        hx, hy, hz = 8, nk[1] + 2.75, nk[2] - 1.0
        b.box((hx - 3, hy - 3, hz - 3), (hx + 3, hy + 3.5, hz + 3), head, name="head")
        b.box((hx - 3.4, hy - 0.5, hz - 2.0), (hx + 3.4, hy + 1.5, hz + 3.4), band, name="earband")
        b.box((hx - 4.0, hy - 1.0, hz - 0.5), (hx - 3.2, hy + 2.0, hz + 1.5), band, name="earpad_l")
        b.box((hx + 3.2, hy - 1.0, hz - 0.5), (hx + 4.0, hy + 2.0, hz + 1.5), band, name="earpad_r")
        glowbox(b, (hx - 1.5, hy + 0.25 - 1.5, hz - 3.05), (0.75, 0.3, 0.15), EMB2, "eye_l")
        glowbox(b, (hx + 1.5, hy + 0.25 - 1.5, hz - 3.05), (0.75, 0.3, 0.15), EMB2, "eye_r")
        sh_r = rot_pt((12.5, 22.0, Z + 0.5), "x", lean, o)
        sh_l = rot_pt((3.5, 22.0, Z + 0.5), "x", lean, o)
        if atk:
            hr = arm(b, sh_r, -157.5, -135, 4.5, 4.0, 2.0, sleeve, skin, skin, "arm_r")
            arm(b, sh_l, -157.5, -135, 4.5, 4.0, 2.0, sleeve, skin, skin, "arm_l")
            hx_ = hr[0] - 1.5
            end = seg(b, (hx_, hr[1] + 1.0, hr[2] - 1.0), (hx_, hr[1] - 6.0, hr[2] + 6.0), 1.25, 1.25, haft, "haft")
            b.box((hx_ - 2.0, end[1] - 3.0, end[2] - 1.0), (hx_ + 2.0, end[1] + 3.0, end[2] + 3.0), mallet,
                  rot=("x", 45, (hx_, end[1], end[2] + 1.0)), name="mallet")
        else:
            arm(b, sh_l, -sw, -sw + 22.5, 5.0, 4.5, 2.0, sleeve, skin, skin, "arm_l")
            hr = arm(b, sh_r, 22.5 + sw * 0.5, 157.5, 5.0, 4.5, 2.0, sleeve, skin, skin, "arm_r")
            end = seg(b, (hr[0] + 0.5, hr[1] - 2.0, hr[2] - 1.0), (hr[0] + 0.5, hr[1] + 5.0, hr[2] + 6.0), 1.25, 1.25,
                      haft, "haft")
            b.box((hr[0] - 1.5, end[1] - 3.0, end[2] - 1.0), (hr[0] + 2.5, end[1] + 3.0, end[2] + 3.0), mallet,
                  rot=("x", 45, (hr[0] + 0.5, end[1], end[2] + 1.0)), name="mallet")
    return b


# ================================================================================================ mire_hunter
def mire_hunter():
    """Elite bog hunter crouched under a cloak of reed bundles and grey heron feathers (spiky reed silhouette),
    a mask of twisted mangrove roots with sulphur eye holes, one gold earring, a coiled net at the hip and a barbed
    iron harpoon on a rope. Attack (harpoon_volley / ambush): harpoon cocked back over the shoulder, free arm aiming."""
    b = RBody("mire_hunter", "mire_hunter: reed-cloaked bog hunter, root mask, harpoon, net", tex=256)
    b.k = 0.9
    cloak = mat(["ink.2", "ash.1", "dye_moss.1", "dye_moss.2"], vlines("ash.1", 2, 0, SIDES, 1),
                tatter("ink.2", None, n=2), dots("hair_grey.2", 4, 3, 1, SIDES, 2))
    feather = mat(["ash.1", "hair_grey.1", "hair_grey.2", "hair_grey.3"], hlines("hair_grey.1", 2, 0))
    reed = mat(["dye_moss.0", "dye_ochre.0", "dye_ochre.1", "dye_ochre.2"], top("dye_ochre.3", 1))
    tunic = mat(LEATH, dots("leather.3", 4, 3, 2, SIDES, 1), vlines("leather.1", 4, 2, SIDES, 2))
    leg = mat(MUDD, on(SIDES, lambda x, y, w, h: "leather.1" if y == 2 else None))
    boot = mat(MUDD, top("dye_moss.1", 1))
    mask_art = art("north", ["#.#..#.#",
                             ".##..##.",
                             "#Y#..#Y#",
                             ".##..##.",
                             "..#..#..",
                             "...##..."], {"#": "wood.0", "Y": SUL2})
    rootmask = mat(WOOD, mask_art, grain("wood.0", SIDES))
    skin = mat(SKIN)
    harp = mat(IRON, dots("steel.3", 3, 2, 1))
    shaft = mat(WOOD, hlines("wood.0", 4, 1))
    net = mat(["wood.0", "dye_linen.0", "dye_linen.1", "dye_linen.2"], on(ALL, lambda x, y, w, h: "wood.0" if (x + y) % 2 == 0 else None))
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        legs(b, sw if not atk else 22.5, 11, (5.5, 10.5), 5.5, 5.5, 3.0, leg, leg, boot)
        o = (8, 11, Z + 0.5)
        lean = -22.5
        b.box((4.0, 10.0, Z - 2.0), (12.0, 19.5, Z + 3.0), tunic, rot=("x", lean, o), name="torso")
        b.box((4.5, 10.0, Z - 2.4), (11.5, 11.5, Z + 3.4), mat(LEATH), name="belt")
        # net coiled on the left hip
        octo(b, 3.0, Z + 1.0, 6.5, 10.5, 1.75, 1.75, net, "net")
        # reed-and-feather cloak over shoulders and back, reed bundles standing up behind
        b.box((2.5, 13.5, Z - 2.5), (13.5, 20.5, Z + 5.0), cloak, rot=("x", lean, o), name="cloak")
        b.box((3.0, 5.5, Z + 3.0), (13.0, 14.5, Z + 5.5), cloak, name="cloak_back")
        K.strips(b, 3.0, 13.0, Z + 3.0, Z + 5.5, 5.5, (2.5, 1.0, 3.5, 1.75), feather, "plume", side="back")
        for i, (x, hgt, tilt) in enumerate(((3.5, 9, 22.5), (5.5, 12, 0), (8.0, 13, 0), (10.5, 11, 0), (12.5, 8, -22.5))):
            base = rot_pt((x, 19.0, Z + 4.0), "x", lean, o)
            seg(b, base, np.array(base) + np.array([math.sin(math.radians(-tilt)) * hgt * 0.4, hgt, 1.5]), 1.0, 1.0,
                reed, f"reed{i}")
        # head under the cloak hood, root mask, gold earring
        nk = rot_pt((8, 19.5, Z - 0.25), "x", lean, o)
        hx, hy, hz = 8, nk[1] + 2.75, nk[2] - 1.5
        b.box((hx - 3.25, hy - 3, hz - 3), (hx + 3.25, hy + 3.25, hz + 3), skin, name="head")
        b.box((hx - 3.75, hy - 1.0, hz - 2.5), (hx + 3.75, hy + 4.25, hz + 3.75), cloak, name="hood")
        b.box((hx - 4.0, hy - 3.25, hz - 3.6), (hx + 4.0, hy + 2.75, hz - 3.0), rootmask, name="mask")
        for i, (dx, dy) in enumerate(((-3.5, 2.5), (3.0, 3.0), (-1.0, 3.5))):
            seg(b, (hx + dx, hy + dy, hz - 3.3), (hx + dx * 1.3, hy + dy + 2.5, hz - 4.3), 0.75, 0.75, mat(WOOD),
                f"root{i}")
        b.box((hx + 3.25, hy - 2.5, hz - 0.5), (hx + 3.75, hy - 1.5, hz + 0.0), mat(["gold.1", "gold.2", "gold.3", "gold.4"]),
              name="earring")
        glowbox(b, (hx - 2.0, hy + 0.5 - 0.75, hz - 3.65), (0.35, 0.35, 0.1), SUL2, "eye_l")
        glowbox(b, (hx + 2.0, hy + 0.5 - 0.75, hz - 3.65), (0.35, 0.35, 0.1), SUL2, "eye_r")
        sh_r = rot_pt((12.75, 18.5, Z + 0.5), "x", lean, o)
        sh_l = rot_pt((3.25, 18.5, Z + 0.5), "x", lean, o)
        if atk:
            hr = arm(b, sh_r, -157.5, 180, 4.5, 4.0, 2.5, tunic, skin, skin, "arm_r")
            arm(b, sh_l, 90, 90, 4.5, 4.0, 2.5, tunic, skin, skin, "arm_l")
            tail = (hr[0] + 0.5, hr[1] - 1.5, hr[2] + 6.0)
            tip = seg(b, tail, (hr[0] + 0.5, hr[1] + 3.0, hr[2] - 12.0), 1.0, 1.0, shaft, "harp_shaft")
            hd = seg(b, tip, np.array(tip) + pdir(112.5) * 3.5, 1.5, 1.5, harp, "harp_head")
            seg(b, np.array(tip) + pdir(112.5) * 1.0, np.array(tip) + pdir(112.5) * 1.0 + pdir(-22.5) * 1.75, 0.6, 0.6, harp, "barb")
        else:
            arm(b, sh_l, -sw, -sw + 22.5, 4.5, 4.0, 2.5, tunic, skin, skin, "arm_l")
            hr = arm(b, sh_r, 22.5 + sw * 0.5, 67.5, 4.5, 4.0, 2.5, tunic, skin, skin, "arm_r")
            px = hr[0] + 0.75
            tip = seg(b, (px, hr[1] - 10.0, hr[2] + 3.0), (px, hr[1] + 10.0, hr[2] - 1.5), 1.0, 1.0, shaft, "harp_shaft")
            seg(b, tip, np.array(tip) + np.array([0, 3.5, -0.75]), 1.5, 1.5, harp, "harp_head")
            seg(b, np.array(tip) + [0, 1.0, 0], np.array(tip) + [0, -0.5, 1.75], 0.6, 0.6, harp, "barb")
    return b


# ================================================================================================ bog_matron_hessa
def hessa():
    """Boss: a towering bog matron carrying an entire stilt hut on her back (plank walls, a glowing window, shingle
    roof), a tall stovepipe-chimney hat growing out of her head-shawl with embers in its mouth, broad ash-stained
    apron over a black skirt, an old heavy face with ember eyes, and a huge iron ladle dripping fire. Cast (fire orbs):
    ladle raised two-handed over the head, embers in the bowl."""
    b = RBody("bog_matron_hessa", "bog_matron_hessa: giant matron with a hut on her back and a chimney hat", tex=256)
    b.k = 0.8
    skirt = mat(["ink.1", "ash.0", "ash.1", "ash.2"], bottom("wood.1", 1), top("ash.0", 1),
                K.folds("ash.2", "ash.0", 5), dots("ash.3", 7, 3, 3, SIDES, 2), flat_sides=True)
    apron = mat(LINEN, K.folds("dye_linen.3", "dye_linen.1", 4, ("north",)), bottom("wood.1", 2),
                dots("rust.1", 5, 3, 2, ("north",), 2), dots("ash.2", 4, 5, 1, ("north",), 4))
    shawl = mat(["ink.1", "ash.1", "ash.2", "ash.3"], K.folds("ash.3", "ash.1", 6), tatter("ash.0", None, n=2))
    face = art("north", ["##########",
                         "#........#",
                         ".==....==.",
                         ".oO....Oo.",
                         "....ss....",
                         "...ssss...",
                         "..=....=..",
                         "...====...",
                         "..........",
                         "...wwww..."], {"#": "ash.1", "=": "skin_c.0", "o": EMB, "O": EMB2, "s": "skin_c.1",
                                        "w": "hair_grey.2"})
    head = mat(["skin_c.0", "skin_c.1", "skin_c.2", "skin_c.3"], face)
    stove = mat(["ink.1", "ink.3", "steel.0", "steel.1"], hlines("ink.1", 4, 1), dots("rust.1", 3, 4, 1, SIDES, 2))
    plank = mat(WOOD, vlines("wood.0", 3, 1, SIDES, 0), dots("dye_moss.2", 5, 4, 2, SIDES, 1))
    sh = shingles(["wood.0", "wood.1", "leather.1", "leather.2"])
    window = art("south", ["#####", "#ooo#", "#o#o#", "#ooo#", "#####"], {"#": "wood.0", "o": "fire.1"}, dy=2)
    wall = mat(WOOD, window, vlines("wood.0", 3, 1, ("east", "west"), 0), on(("east",), lambda x, y, w, h: "wood.0" if y % 3 == 0 else None))
    stilt = mat(WOOD, hlines("wood.0", 3, 1))
    ladle = mat(IRON, dots("steel.3", 4, 2, 1))
    skin = mat(["skin_c.0", "skin_c.1", "skin_c.2", "skin_c.3"])
    boot = mat(MUDD)
    for fr in ("main", "a", "c", "b", "atk"):
        b.pose(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 1, "c": 0, "b": -1, "atk": 0}[fr]
        for side, x in ((1, 11.0), (-1, 5.0)):
            dz = -2.0 * sw * side
            b.box((x - 2.0, 0, Z - 4 + dz), (x + 2.0, 2.0, Z + 1.5 + dz), boot, name=f"foot{side}")
        skirt_tiers(b, 8, Z + 0.5, 13.5, [(6.0, 5.0, 4.5), (7.0, 6.0, 4.5), (7.75, 6.75, 4.0)], skirt, "skirt",
                    dz=0.75 * sw, dx=0.5 * sw)
        b.box((4.0, 1.5, Z - 6.6), (12.0, 15.0, Z - 5.1), apron, name="apron")
        # massive upright torso, shawl over the shoulders
        b.box((2.5, 13.0, Z - 4.0), (13.5, 23.5, Z + 4.5), shawl, name="torso")
        b.box((1.5, 19.5, Z - 4.5), (14.5, 24.0, Z + 5.0), shawl, name="shawl")
        K.strips(b, 1.5, 14.5, Z - 4.5, Z + 5.0, 19.5, (3.0, 4.5, 2.0, 3.5), shawl, "shawl_t", side="front")
        b.box((5.0, 15.0, Z - 4.6), (11.0, 19.5, Z - 4.0), apron, name="bib")
        # the hut on her back: stilts on her shoulders, plank box, window, roof
        hz0, hz1 = Z + 5.0, Z + 15.0
        for i, x in enumerate((3.0, 13.0)):
            seg(b, (x, 14.0, Z + 5.5), (x, 20.0, Z + 6.5), 1.25, 1.25, stilt, f"stilt{i}")
        b.box((1.0, 13.5, hz0), (15.0, 24.5, hz1), wall, name="hut")
        b.box((0.5, 13.0, hz0 - 0.5), (15.5, 14.0, hz1 + 0.5), plank, name="hut_floor")
        roof(b, -1.0, 17.0, hz0 - 1.0, hz1 + 1.0, 24.5, 7.0, sh, mat(WOOD), "roof")
        b.box((-0.5, 14.0, hz1), (2.0, 16.5, hz1 + 1.5), mat(LINEN), name="jar")
        b.box((13.5, 15.0, hz1), (15.5, 18.0, hz1 + 1.25), mat(["gold.0", "gold.1", "gold.2", "gold.3"]), name="bellcharm")
        # head with shawl wrap and the stovepipe chimney hat
        hx, hy, hz = 8, 27.0, Z - 0.5
        b.box((hx - 4.0, hy - 3.5, hz - 4.0), (hx + 4.0, hy + 4.0, hz + 4.0), head, name="head")
        b.box((hx - 4.5, hy + 1.0, hz - 3.0), (hx + 4.5, hy + 4.75, hz + 4.5), shawl, name="wrap")
        b.box((hx - 4.5, hy - 3.5, hz - 1.5), (hx - 3.8, hy + 1.0, hz + 4.5), shawl, name="wrap_l")
        b.box((hx + 3.8, hy - 3.5, hz - 1.5), (hx + 4.5, hy + 1.0, hz + 4.5), shawl, name="wrap_r")
        octo(b, hx, hz + 0.5, hy + 4.5, hy + 5.25, 4.25, 4.25, stove, "brim")
        octo(b, hx, hz + 0.5, hy + 5.25, hy + 12.0, 2.75, 2.75, stove, "pipe")
        glowbox(b, (hx, hy + 11.9, hz + 0.5), (2.0, 0.15, 2.0), EMB2, "pipe_fire")
        glowbox(b, (hx - 1.75, hy + 0.0, hz - 4.05), (0.75, 0.4, 0.15), EMB2, "eye_l")
        glowbox(b, (hx + 1.75, hy + 0.0, hz - 4.05), (0.75, 0.4, 0.15), EMB2, "eye_r")
        sh_r, sh_l = (14.5, 22.0, Z + 0.5), (1.5, 22.0, Z + 0.5)
        if atk:
            hr = arm(b, sh_r, 157.5, 180, 5.5, 5.0, 3.0, shawl, skin, skin, "arm_r", 1.5)
            hl = arm(b, sh_l, 157.5, 180, 5.5, 5.0, 3.0, shawl, skin, skin, "arm_l", 1.5)
            yy = hr[1]
            seg(b, (2.0, yy, hr[2]), (14.0, yy, hr[2]), 1.25, 1.25, ladle, "ladle")
            b.box((-3.0, yy - 1.0, hr[2] - 2.5), (1.5, yy + 2.0, hr[2] + 2.5), ladle, name="ladle_bowl")
            glowbox(b, (-0.75, yy + 2.1, hr[2]), (1.75, 0.3, 2.0), EMB2, "ladle_fire")
        else:
            hr = arm(b, sh_r, 22.5 - 22.5 * sw, 67.5, 5.5, 5.0, 3.0, shawl, skin, skin, "arm_r", 1.5)
            arm(b, sh_l, 22.5 * sw, 22.5, 5.5, 5.0, 3.0, shawl, skin, skin, "arm_l", 1.5)
            px = hr[0] + 0.5
            seg(b, (px, hr[1] - 12.0, hr[2]), (px, hr[1] + 3.0, hr[2]), 1.25, 1.25, ladle, "ladle")
            b.box((px - 2.25, max(0.0, hr[1] - 14.5), hr[2] - 2.25), (px + 2.25, max(0.0, hr[1] - 14.5) + 2.5, hr[2] + 2.25),
                  ladle, name="ladle_bowl")
            glowbox(b, (px, max(0.0, hr[1] - 14.5) + 2.6, hr[2]), (1.5, 0.2, 1.5), EMB2, "ladle_fire")
    return b


# ================================================================================================ toads
TOADS = {
    "plague_toad": dict(skin=["ink.2", "dye_moss.0", "dye_moss.1", "dye_moss.2"], wart="dye_moss.3",
                        wart_lo="ash.0", belly=["wood.1", "dye_linen.0", "dye_linen.1", "dye_linen.2"],
                        sac=["dye_moss.1", "dye_ochre.1", "dye_ochre.2", "lightning.0"], sac_hi="lightning.1",
                        iris="gold.4", pupil="ink.0"),
    "plague_toad_pale": dict(skin=["dye_moss.0", "dye_moss.1", "hair_grey.1", "hair_grey.2"], wart="hair_grey.3",
                             wart_lo="dye_moss.1", belly=["dye_linen.1", "dye_linen.2", "dye_linen.3", "parch.5"],
                             sac=["dye_linen.0", "dye_linen.1", "dye_ochre.2", "dye_ochre.3"], sac_hi="parch.5",
                             iris="gold.3", pupil="ink.0"),
    "toad_mother": dict(skin=["ink.2", "dye_moss.0", "dye_moss.1", "dye_moss.2"], wart="dye_moss.3",
                        wart_lo="ash.0", belly=["wood.1", "dye_linen.0", "dye_linen.1", "dye_linen.2"],
                        sac=["dye_moss.1", "dye_ochre.1", "dye_ochre.2", "lightning.0"], sac_hi="lightning.1",
                        iris="gold.4", pupil="ink.0", eggs=True),
    "rare_toad_king": dict(skin=["ink.2", "ash.1", "dye_moss.0", "dye_moss.1"], wart="dye_moss.2",
                           wart_lo="ink.2", belly=["wood.0", "wood.1", "dye_linen.0", "dye_linen.1"],
                           sac=["dye_moss.1", "dye_ochre.1", "dye_ochre.2", "lightning.0"], sac_hi="lightning.1",
                           iris="dye_linen.3", pupil="ink.1", king=True),
}


def warty(c, base=None):
    """Toad skin: shaded, regular warts (a lit bump with a dark under-shadow) on the up and side faces."""
    def wart(face, x, y, w, h):
        if face == "down":
            return None
        if (x * 2 + y * 3) % 7 == 0 and (y % 3 == 1 or face == "up"):
            return c["wart"]
        if face != "up" and (x * 2 + (y - 1) * 3) % 7 == 0 and y % 3 == 2:
            return c["wart_lo"]
        return None
    return mat(base or c["skin"], wart)


def sac_paint(c):
    return mat(c["sac"], on(("up",), lambda x, y, w, h: c["sac_hi"] if (x, y) == (w // 2, h // 2) or (x + y) % 5 == 0 else None),
               top(c["sac"][3], 1), bottom(c["sac"][0], 1))


def toad(ident):
    """Squat mud toad (never frog-proportioned): a wide flat warty body that is mostly head, eyes on top bumps,
    sulphur pus sacs swelling on the back and behind the eyes, thick bowed forelegs, huge folded hind legs.
    Frames: main, a (crouch), b (hop: body thrown up, hind legs kicked out), atk (mouth gaping, throat sac blown
    up, sacs swollen - bile_pool / great_bile / belly_flop). Mother: a clutch of translucent eggs on the back.
    King: lily-pad crown on a violet band, long moss beard, milky old eyes."""
    c = TOADS[ident]
    note = {"plague_toad": "plague toad: flat warty mud toad with sulphur pus sacs",
            "plague_toad_pale": "pale-bellied plague toad (variant)",
            "toad_mother": "toad mother: giant plague toad with an egg clutch on the back",
            "rare_toad_king": "old toad king: lily-pad crown, moss beard"}[ident]
    b = RBody(ident, note, tex=256)
    skin = warty(c)
    belly = mat(c["belly"], on(SIDES, lambda x, y, w, h: c["belly"][1] if y % 2 == 0 and x % 3 == 0 else None))
    sac = sac_paint(c)
    eye_face = lambda x, y, w, h: (c["pupil"] if y == h // 2 and 0 < x < w - 1 else "gold.5" if (x, y) == (0, 0) else c["iris"])  # noqa: E731
    eye = mat([c["pupil"], c["iris"], c["iris"], c["iris"]], on(("north", "east", "west", "south"), eye_face))
    lip = mat([c["skin"][0], c["skin"][0], c["skin"][1], c["skin"][2]], on(("north", "east", "west"),
              lambda x, y, w, h: "ink.1" if y == h - 1 else None))
    mouth_in = mat(["hp.0", "hp.0", "hp.1", "hp.1"], dots("hp.2", 3, 2, 1))
    egg = mat(["xp.0@200", "xp.1@185", "xp.2@170", "xp.3@170"], on(ALL, lambda x, y, w, h: "ink.2" if (x, y) == (w // 2, h // 2) else None))
    lily = mat(["dye_moss.0", "dye_moss.1", "xp.1", "xp.2"], on(("up",), lambda x, y, w, h: "dye_moss.1" if x == w // 2 or y == h // 2 else None))
    band = mat(["vio.0", "vio.1", "vio.2", "vio.3"], dots("vio.4", 2, 1, 1, SIDES, 0))
    beard = mat(MOSS, vlines("dye_moss.0", 2, 0, SIDES, 0), bottom("dye_moss.3", 1))
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        dy = {"main": 0.0, "a": -1.0, "b": 2.5, "atk": 0.5}[fr]
        fy = {"main": 0.0, "a": 0.0, "b": 1.5, "atk": 1.5}[fr]       # extra lift of the head end
        swell = 1.0 if fr == "atk" else 0.0
        # belly + body dome (rear part) and the broad head (front part)
        b.box((-0.5, 1.5 + dy, 2.0), (16.5, 5.0 + dy, 17.5), belly, name="belly")
        octo(b, 8, 10.5, 3.0 + dy, 7.5 + dy, 9.0, 7.5, skin, "body0")
        octo(b, 8, 10.5, 7.5 + dy, 10.0 + dy, 7.5, 6.0, skin, "body1")
        b.box((2.5, 10.0 + dy, 6.5), (13.5, 11.0 + dy, 14.5), skin, name="body2")
        hy = dy + fy
        b.box((-0.5, 5.0 + hy, -2.5), (16.5, 9.0 + hy, 4.5), skin, name="head")
        b.box((0.5, 9.0 + hy, -1.5), (15.5, 10.0 + hy, 4.5), skin, name="head_top")
        b.box((-0.75, 4.25 + hy, -2.75), (16.75, 5.25 + hy, 4.0), lip, name="lip")
        if fr == "atk":
            b.box((0.5, 3.0 + hy - 1.5, -2.25), (15.5, 4.5 + hy, 3.0), mouth_in, name="mouth")
            b.box((-0.25, 1.0 + hy - 1.5, -2.5), (16.25, 3.0 + hy - 1.5, 3.5), skin, rot=("x", -22.5, (8, 3.0 + hy, 3.5)), name="jaw")
            b.box((5.0, 3.0 + hy - 1.0, -3.0), (11.0, 4.0 + hy - 1.0, 1.0), mat(["hp.1", "hp.1", "hp.2", "hp.3"]), name="tongue")
            octo(b, 8, 3.5, max(0.0, 0.5 + hy - 2.0), 3.0 + hy - 1.5, 5.0, 3.5, belly, "throat")
        else:
            b.box((-0.25, 2.5 + hy, -2.5), (16.25, 4.5 + hy, 4.0), skin, name="jaw")
        # eye bumps and parotoid sacs behind them
        for side, x0 in ((-1, 1.0), (1, 11.0)):
            b.box((x0, 9.0 + hy, -1.25), (x0 + 4.0, 11.0 + hy, 2.75), skin, name=f"eyebump{side}")
            b.box((x0 + 0.5, 10.5 + hy, -1.6), (x0 + 3.5, 13.0 + hy, 1.75), eye, name=f"eye{side}")
            b.box((x0 + 0.25, 12.75 + hy, -1.0), (x0 + 3.75, 13.5 + hy, 2.25), skin, name=f"lid{side}")
            s0 = swell * 0.5
            b.box((x0 - 0.5 - s0, 8.5 + dy, 3.5 - s0), (x0 + 3.5 + s0, 11.0 + dy + swell, 8.5 + s0), sac, name=f"gland{side}")
        # pus sacs on the back
        for i, (x, z, r) in enumerate(((5.0, 9.5, 1.75), (10.5, 8.5, 2.0), (8.0, 13.0, 2.25), (4.0, 14.0, 1.5),
                                       (12.0, 13.5, 1.5))):
            rr = r + swell * 0.5
            cube(b, (x, 10.25 + dy + rr * 0.6, z), (rr, rr * 0.8, rr), sac, f"sac{i}")
        # forelegs: thick, bowed out, three splayed toes
        for side, x in ((-1, 0.5), (1, 15.5)):
            reach = {"main": 0.0, "a": 1.0, "b": -2.5, "atk": 0.0}[fr]
            sh = (x, 6.0 + hy, 1.0)
            foot = (x - side * 1.5, 0.75, -2.0 + reach)
            seg(b, sh, foot, 3.0, 3.0, skin, f"arm{side}")
            b.box((foot[0] - 2.0, 0.0, foot[2] - 2.0), (foot[0] + 2.0, 1.0, foot[2] + 1.5), skin, name=f"hand{side}")
            for t, dx in enumerate((-1.5, 0.0, 1.5)):
                b.box((foot[0] + dx - 0.5, 0.0, foot[2] - 3.25), (foot[0] + dx + 0.5, 0.75, foot[2] - 1.75),
                      mat(c["belly"]), name=f"toe{side}{t}")
        # hind legs: folded thigh on the flank, shin + long webbed foot along the ground (kicked back in b)
        for side, x in ((-1, -1.5), (1, 17.5)):
            if fr == "b":
                hip = (x, 6.0 + dy, 14.0)
                knee = seg(b, hip, (x, 3.0, 20.0), 4.0, 4.0, skin, f"thigh{side}")
                ank = seg(b, knee, (x, 0.75, 25.0), 3.0, 3.0, skin, f"shin{side}")
                b.box((x - 2.25, 0.0, 24.0), (x + 2.25, 1.0, 29.5), mat(c["skin"]), name=f"hfoot{side}")
            else:
                tuck = 0.75 if fr == "a" else 0.0
                b.box((x - 2.25 + side * -tuck, 2.0 + dy * 0.5, 9.5), (x + 2.25 + side * -tuck, 8.5 + dy, 18.5), skin,
                      name=f"thigh{side}")
                b.box((x - 1.75, 0.5, 6.0), (x + 1.75, 3.0, 16.0), skin, name=f"shin{side}")
                b.box((x - 2.5, 0.0, 2.5), (x + 2.5, 1.0, 9.0), mat(c["skin"]), name=f"hfoot{side}")
                for t, dx in enumerate((-1.75, 0.0, 1.75)):
                    b.box((x + dx - 0.5, 0.0, 1.0), (x + dx + 0.5, 0.75, 2.75), mat(c["belly"]), name=f"htoe{side}{t}")
        if c.get("eggs"):
            for i, (x, y, z) in enumerate(((5.5, 11.5, 15.5), (8.0, 12.25, 16.5), (10.5, 11.5, 15.5), (6.75, 13.5, 15.0),
                                           (9.25, 13.5, 15.25), (8.0, 11.75, 12.0), (4.5, 11.0, 12.5), (11.5, 11.0, 12.5),
                                           (8.0, 14.75, 14.5), (6.5, 12.5, 18.0), (9.5, 12.5, 18.0))):
                cube(b, (x, y + dy, z), 1.35 + swell * 0.15, egg, f"egg{i}")
        if c.get("king"):
            octo(b, 8, 1.0, 12.0 + hy, 13.0 + hy, 5.0, 5.0, band, "crown_band")
            octo(b, 8, 1.0, 13.0 + hy, 13.75 + hy, 6.5, 6.5, lily, "lily")
            b.box((7.0, 13.75 + hy, -0.5), (9.0, 15.75 + hy, 1.5), mat(["cloth.1", "cloth.2", "cloth.3", "hp.3"]), name="flower")
            b.box((7.5, 15.75 + hy, 0.0), (8.5, 16.5 + hy, 1.0), mat(["gold.2", "gold.3", "gold.4", "gold.5"]), name="flower_c")
            for i, (x, ln) in enumerate(((4.0, 2.0), (6.25, 2.75), (8.0, 3.0), (9.75, 2.75), (12.0, 2.0))):
                yb = (3.0 if fr != "atk" else 1.0) + hy
                b.box((x - 1.0, max(0.25, yb - ln), -3.5), (x + 1.0, yb, -2.0), beard, name=f"beard{i}")
    return b


# ================================================================================================ oozes
def ember_ooze(ident):
    """Tar drop (no cube): a glossy black dome that slumps into a puddle skirt, drips running down its flanks,
    ember fissures glowing through the crust and burning bubbles popping on top. Swollen: wider, more fissures, a
    second ring of bubbles. Squash is done by the rig; atk: the dome rears into a forward wave with a burning maw."""
    swollen = ident == "ember_ooze_swollen"
    b = RBody(ident, f"{ident}: glossy tar drop with ember fissures and burning bubbles", tex=256)
    tar = mat(["ink.0", "ink.1", "ink.2", "ink.3"], zig(EMB2 if swollen else EMB, SIDES, (0.25, 0.7) if swollen else (0.55,), 1, 0),
              on(SIDES, lambda x, y, w, h: "ink.4" if y == 0 else None), flat_sides=True)
    gloss = mat(["ink.0", "ink.1", "ink.3", "steel.1"], on(("up",), lambda x, y, w, h: "steel.2" if x == y or x == y + 1 else None))
    puddle = mat(["ink.0", "ink.0", "ink.1", "ink.2"], on(("up",), lambda x, y, w, h: "steel.1" if (x + y) % 9 == 0 else None))
    drip = mat(["ink.0", "ink.1", "ink.2", "steel.1"])
    for fr in ("main", "atk"):
        b.pose(fr)
        atk = fr == "atk"
        g = 1.12 if swollen else 1.0
        octo(b, 8, 8, 0.0, 1.0, 11.5 * g, 11.0 * g, puddle, "puddle")
        # §7 polish: a tall slumped tar cone (not a flat dome) with a smoking vent crater on top
        tiers = [(9.75, 9.25, 2.75), (10.0, 9.5, 3.5), (9.5, 9.0, 3.0), (8.5, 8.0, 2.5), (7.0, 6.5, 2.25), (5.25, 5.0, 2.0),
                 (4.0, 3.75, 1.5)]
        HS = 1.2 if atk else 1.0
        DZ = -2.0 if atk else -0.35  # rest: a slight forward slump; atk: rears into a forward wave
        y = 1.0
        for i, (rx, rz, h) in enumerate(tiers):
            dz = DZ * i
            octo(b, 8, 8 + dz * 0.7, y, y + h * HS, rx * g, rz * g, tar if i < 4 else gloss, f"tier{i}", k=0.9)
            y += h * HS
        # vent crater: a rim of four tar lips round a burning core
        cz = 8 + DZ * (len(tiers) - 1) * 0.7
        for i, (dx, dzz, w_, d_) in enumerate(((-2.75, 0, 1.25, 4.5), (2.75, 0, 1.25, 4.5), (0, -2.75, 4.5, 1.25), (0, 2.75, 4.5, 1.25))):
            b.box((8 + dx - w_ / 2, y, cz + dzz - d_ / 2), (8 + dx + w_ / 2, y + 1.5, cz + dzz + d_ / 2), gloss, name=f"lip{i}")
        glowbox(b, (8, y + 0.5, cz), (1.6, 0.6, 1.6), EMB2, "vent")
        glowbox(b, (8, y + 0.8, cz), (0.8, 0.5, 0.8), EMB3, "vent_core")
        # two ember eye slits on the front crust
        ey = 1.0 + (2.75 + 3.5 + 3.0) * HS + 0.5
        ez = 8 + DZ * 3 * 0.7 - 8.0 * g - 0.15
        for i, x in enumerate((5.25, 9.25)):
            glowbox(b, (x + 0.75, ey, ez), (1.0, 0.45, 0.2), EMB3, f"eye{i}")
        # drips down the flanks into the puddle
        for i, (x, z, top_) in enumerate(((-0.75, 6.0, 7.0), (16.75, 9.0, 6.5), (6.0, 16.75, 6.0), (11.0, -0.75, 5.0))):
            x = 8 + (x - 8) * g
            z = 8 + (z - 8) * g
            b.box((x - 0.75, 0.5, z - 0.75), (x + 0.75, top_, z + 0.75), drip, name=f"drip{i}")
            b.box((x - 1.1, 0.5, z - 1.1), (x + 1.1, 2.0, z + 1.1), drip, name=f"dripb{i}")
        # burning bubbles (glowing) sitting on the crust, and glowing fissures down the flanks
        tops, yy_ = [], 1.0
        for rx, rz, h in tiers:
            yy_ += h * HS
            tops.append((rx * g, yy_))
        def surf(x, z):
            d = max(abs(x - 8), abs(z - 8))
            return max([t for r, t in tops if r > d + 0.5] or [1.0])
        bubs = [(5.5, 7.0, 1.25), (10.0, 9.5, 1.0), (8.0, 5.0, 0.9), (11.5, 6.0, 0.8), (5.0, 11.0, 0.8)]
        if swollen:
            bubs += [(13.5, 9.0, 0.9), (7.0, 12.5, 0.8), (3.0, 7.0, 0.7)]
        for i, (x, z, r) in enumerate(bubs):
            dz = -3.0 if atk else 0.0
            X, Zz = 8 + (x - 8) * g, 8 + (z - 8) * g + dz
            glowbox(b, (X, surf(X, Zz - dz) + r * 0.4, Zz), (r, r, r), EMB2 if i % 2 == 0 else EMB3, f"bub{i}")
        cracks = [(1, 0), (-1, 0), (0, -1), (0, 1)] + ([(1, 0.6), (-1, -0.6)] if swollen else [])
        for j, (sx, sz) in enumerate(cracks):
            yb = 3.0
            for t in range(4):
                rx, rz, h = tiers[t + 1]
                h *= HS
                dz = DZ * (t + 1) * 0.7
                off = (0.5 if t % 2 else -0.5) + (sz * 4.0 if sx else 0.0)
                if sx:
                    X = 8 + sx * (rx * g + 0.05)
                    b.box((X - 0.12, yb, 8 + off - 0.4 + dz), (X + 0.12, yb + h, 8 + off + 0.4 + dz),
                          solid(EMB2), name=f"crack{j}{t}", glow=15)
                else:
                    Zc = 8 + sz * (rz * g + 0.05) + dz
                    b.box((8 + off - 0.4, yb, Zc - 0.12), (8 + off + 0.4, yb + h, Zc + 0.12),
                          solid(EMB2), name=f"crack{j}{t}", glow=15)
                yb += h
        if atk:
            glowbox(b, (8, 7.5, 8 + DZ * 2 * 0.7 - 9.6 * g), (3.75, 2.0, 0.3), EMB2, "maw")
            glowbox(b, (8, 7.5, 8 + DZ * 2 * 0.7 - 9.7 * g), (2.25, 1.0, 0.3), EMB3, "maw_core")
    return b


# ================================================================================================ ash_crow
def crow(ident):
    """Big carrion crow of the ash mire: heavy hooked beak, ember-red eyes, soot feathers whose tips crumble to pale
    ash in steps, ragged tail fan. Frames: main (perched), up / down (wing beat), atk (dive: wings swept back,
    talons thrown forward, beak down). Scarlet: a red crest of raised feathers."""
    scarlet = ident == "ash_crow_scarlet"
    b = RBody(ident, f"{ident}: heavy-beaked ash crow, crumbling ash wing tips" + (", scarlet crest" if scarlet else ""), tex=256)
    fe = ["ink.1", "ash.0", "ash.1", "ash.2"]
    feather = mat(fe, scales("ink.1", 3, ALL), on(("down",), lambda x, y, w, h: "ash.1" if (x + y) % 3 == 0 else None))
    head_f = mat(fe, scales("ash.2", 3, ("up", "east", "west")))
    wing = mat(fe, on(("up", "down"), lambda x, y, w, h: ("ash.3" if x >= w - 2 and (y + x) % 2 == 0 else
                                                          ("ash.2" if x >= w - 3 and y % 2 == 0 else
                                                           ("ink.1" if y % 2 == 1 else None)))),
               on(SIDES, lambda x, y, w, h: "ash.3" if x >= w - 2 and y % 2 == 0 else None))
    prim = mat(["ash.1", "ash.2", "ash.3", "ash.4"], on(("up", "down"), lambda x, y, w, h: "ash.1" if x < w // 2 else None))
    beak = mat(["ink.0", "ink.2", "ink.3", "ink.5"], top("ink.6", 1))
    leg = mat(["ink.0", "ink.1", "ink.2", "ink.3"])
    crest = mat(["hp.0", "hp.1", "hp.2", "hp.3"])
    for fr in ("main", "up", "down", "atk"):
        b.pose(fr)
        fly = fr != "main"
        lift = 3.0 if fly else 0.0
        # body: chest, back, belly fluff; head with hackles
        b.box((4.5, 5.0 + lift, 1.5), (11.5, 12.0 + lift, 12.0), feather, name="body")
        b.box((5.0, 4.0 + lift, 3.0), (11.0, 6.0 + lift, 10.0), feather, name="belly")
        b.box((5.0, 11.0 + lift, 0.5), (11.0, 13.0 + lift, 7.0), feather, name="shoulders")
        hdz = -1.5 if fr == "atk" else 0.0
        hdy = -1.5 if fr == "atk" else 0.0
        hy = 12.0 + lift + hdy
        b.box((5.25, hy, -3.0 + hdz), (10.75, hy + 5.0, 2.0 + hdz), head_f, name="head")
        b.box((4.75, hy - 1.5, -1.0 + hdz), (11.25, hy + 1.5, 3.0 + hdz), feather, name="hackles")
        # beak: heavy base, tapering, hooked tip
        b.box((6.5, hy + 1.0, -7.0 + hdz), (9.5, hy + 3.25, -3.0 + hdz), beak, name="beak0")
        b.box((7.0, hy + 1.25, -9.5 + hdz), (9.0, hy + 3.0, -7.0 + hdz), beak, name="beak1")
        b.box((7.25, hy + 0.25, -10.25 + hdz), (8.75, hy + 2.25, -9.0 + hdz), beak, name="beak_hook")
        b.box((6.75, hy + 0.25, -6.5 + hdz), (9.25, hy + 1.0, -3.0 + hdz), mat(["ink.0", "ink.1", "ink.2", "ink.3"]), name="beak_lo")
        glowbox(b, (5.1, hy + 3.0, -1.25 + hdz), (0.25, 0.6, 0.6), EMB2, "eye_l")
        glowbox(b, (10.9, hy + 3.0, -1.25 + hdz), (0.25, 0.6, 0.6), EMB2, "eye_r")
        if scarlet:
            for i, (z, hgt) in enumerate(((-2.0, 3.5), (0.0, 4.0), (2.0, 3.0))):
                b.box((7.25, hy + 4.5, z + hdz), (8.75, hy + 4.5 + hgt, z + 1.5 + hdz), crest, rot=("x", 22.5, (8, hy + 4.5, z + hdz)), name=f"crest{i}")
        # tail fan
        tail_dy = {"main": -2.0, "up": 0.0, "down": 0.0, "atk": 1.0}[fr]
        for i, dx in enumerate((-2.5, 0.0, 2.5)):
            seg(b, (8 + dx, 8.0 + lift, 11.0), (8 + dx * 1.6, 7.0 + lift + tail_dy, 20.0), 2.75, 0.75, wing, f"tail{i}")
        # legs + talons
        if fr == "main":
            for side, x in ((-1, 6.5), (1, 9.5)):
                seg(b, (x, 5.0, 6.5), (x, 0.75, 6.5), 1.0, 1.0, leg, f"leg{side}")
                for t, dz in enumerate((-2.0, 0.0)):
                    b.box((x - 0.4 + (t - 0.5) * 0.9, 0.0, 6.5 + dz - 0.5), (x + 0.4 + (t - 0.5) * 0.9, 0.6, 6.5 + dz + 1.5), leg, name=f"talon{side}{t}")
                b.box((x - 0.4, 0.0, 6.5), (x + 0.4, 0.6, 8.5), leg, name=f"talonb{side}")
        elif fr == "atk":
            for side, x in ((-1, 6.5), (1, 9.5)):
                e = seg(b, (x, 5.0 + lift, 5.0), (x, 3.0 + lift, -1.0), 1.0, 1.0, leg, f"leg{side}")
                for t, dx in enumerate((-0.7, 0.7)):
                    seg(b, e, (x + dx, e[1] - 1.5, e[2] - 1.5), 0.6, 0.6, leg, f"talon{side}{t}")
        else:
            for side, x in ((-1, 6.5), (1, 9.5)):
                seg(b, (x, 5.0 + lift, 8.0), (x, 3.5 + lift, 12.0), 1.0, 1.0, leg, f"leg{side}")
        # wings: arm, hand and a fan of primaries per side
        for side in (-1, 1):
            sx = 8 + side * 3.25
            sh = np.array([sx, 11.0 + lift, 3.5])
            if fr == "main":
                e1 = seg(b, sh + [side * 0.5, -0.5, 0.5], sh + [side * 0.75, -3.5, 8.5], 1.25, 5.0, wing, f"wing0{side}")
                for k, dz in enumerate((0.0, 1.5)):
                    seg(b, np.array(e1) + [0, k * 0.5, -1.5 + dz], np.array(e1) + [side * 0.25, -1.0 + k * 0.5, 7.5 + dz], 1.0, 2.25, prim, f"prim{side}{k}")
                continue
            r1, r2 = {"up": (135.0, 157.5), "down": (67.5, 45.0), "atk": (112.5, 112.5)}[fr]
            zb = 4.0 if fr == "atk" else 0.0
            e1 = seg(b, sh, sh + sdir(r1, side) * 8.0 + [0, 0, zb], 1.0, 7.0, wing, f"wing0{side}")
            e2 = seg(b, e1, np.array(e1) + sdir(r2, side) * 6.5 + [0, 0, zb], 0.9, 6.0, wing, f"wing1{side}")
            for k, dz in enumerate((-2.0, 0.0, 2.0)):
                base = np.array(e2) + [0, 0, dz + 0.5]
                seg(b, base, base + sdir(r2 + (k - 1) * 22.5 * (1 if fr != "down" else -1), side) * 4.5 + [0, 0, zb * 0.5 + k * 0.75], 0.75, 1.5, prim, f"prim{side}{k}")
    return b


# ================================================================================================ bog_leech
def bog_leech():
    """Swollen bog leech: seven blood-fat segments (olive-black back with two sulphur stripes, rust-red belly),
    pinched rings between them, a round front sucker with a ring of pale teeth round a red throat, a smaller rear
    sucker. Frames: main, a (inchworm bunch: segments close, middle arched up), b (stretched flat), atk (front third
    rears up, sucker gaping forward)."""
    b = RBody("bog_leech", "bog_leech: swollen segmented leech, toothed round sucker", tex=256)
    back = ["ink.1", "ink.2", "dye_moss.0", "dye_moss.1"]
    seg_p = mat(back, on(("up",), lambda x, y, w, h: "dye_ochre.2" if x in (w // 2 - 2, w // 2 + 1) else ("ash.2" if (x + 2 * y) % 5 == 0 else None)),
                on(("east", "west"), lambda x, y, w, h: "rust.1" if y >= h - 2 else ("dye_moss.2" if y == 0 else None)),
                on(("north", "south"), lambda x, y, w, h: "rust.1" if y >= h - 2 else None))
    ring = mat(["ink.0", "ink.1", "ink.2", "dye_moss.0"])
    belly = mat(["rust.0", "rust.0", "rust.1", "rust.2"])
    mouth = art("north", ["..TTT..",
                          ".T...T.",
                          "T.rrr.T",
                          "T.rRr.T",
                          "T.rrr.T",
                          ".T...T.",
                          "..TTT.."], {"T": "dye_linen.3", "r": "hp.0", "R": "ink.0"})
    disc = mat(back, mouth, edges("dye_moss.2", ("north",)))
    disc45 = mat(back)
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        L = {"main": 4.0, "a": 3.2, "b": 4.6, "atk": 3.8}[fr]
        widths = [6.0, 7.5, 9.0, 10.0, 9.5, 8.0, 6.5]
        heights = [4.5, 5.5, 6.75, 7.5, 7.0, 5.75, 4.5]
        arch = [0, 1.0, 2.5, 3.0, 2.5, 1.0, 0] if fr == "a" else [0] * 7
        rise = [9.0, 5.5, 2.5, 0.5, 0, 0, 0] if fr == "atk" else [0] * 7
        z = 8 - 3.5 * L
        for i in range(7):
            w, h = widths[i], heights[i]
            y0 = arch[i] + rise[i]
            zz = z + i * L
            b.box((8 - w / 2, y0, zz), (8 + w / 2, y0 + h, zz + L + 0.2), seg_p, name=f"seg{i}")
            if arch[i] or rise[i]:
                b.box((8 - w / 2 + 1.0, max(0.0, y0 - 0.01) if y0 > 0 else 0.0, zz + 0.5), (8 + w / 2 - 1.0, y0 + 0.6, zz + L - 0.5), belly, name=f"belly{i}")
            if i < 6:
                w2 = min(w, widths[i + 1]) - 1.0
                h2 = min(h, heights[i + 1]) - 0.75
                y2 = (y0 + arch[i + 1] + rise[i + 1]) / 2
                b.box((8 - w2 / 2 - 0.3, y2, zz + L - 0.4), (8 + w2 / 2 + 0.3, y2 + h2 + 0.3, zz + L + 0.6), ring, name=f"ring{i}")
        # front sucker disc facing forward (an octagon: box + box turned 45 about z)
        fy = 2.5 + rise[0]
        fz = z - 1.5
        r = 3.5 if fr != "atk" else 4.25
        b.box((8 - r, fy - r * 0.8, fz), (8 + r, fy + r * 0.8 + 0.5, fz + 1.75), disc, name="disc")
        rr = r * 0.78
        b.box((8 - rr, fy - rr + 0.25, fz + 0.1), (8 + rr, fy + rr + 0.25, fz + 1.7), disc45, rot=("z", 45, (8, fy + 0.25, fz + 1)), name="disc45")
        # rear sucker on the ground
        zr = z + 7 * L
        octo(b, 8, zr + 1.0, 0.0, 2.0, 3.0, 2.5, mat(back), "rear")
    return b


# humanoid mass pass (docs/modules/mob_remake.md §7): mob -> (width x, depth z); heights raised in BUILDERS
HUMANOID_MASS = {
    "ash_bogkeeper": (1.28, 1.22),
    "mire_witch": (1.25, 1.2),
    "ash_bellringer": (1.45, 1.3),
    "mire_hunter": (1.25, 1.2),
}
K.mb.MASS.update({f"remake/{m}": v for m, v in HUMANOID_MASS.items()})

BUILDERS = {
    "ash_bogkeeper": (bogkeeper, dict(height=2.1, shadow=0.45)),
    "mire_witch": (mire_witch, dict(height=1.9, shadow=0.5)),
    "ash_bellringer": (ash_bellringer, dict(height=2.15, shadow=0.45, plate=0.1)),
    "mire_hunter": (mire_hunter, dict(height=2.55, shadow=0.5)),
    "bog_matron_hessa": (hessa, dict(height=3.7, shadow=0.8, walk=["a", "c", "b", "c"], plate=0.4)),
    "plague_toad": (lambda: toad("plague_toad"), dict(ps=1 / 2.2, shadow=0.55)),
    "plague_toad_pale": (lambda: toad("plague_toad_pale"), dict(ps=1.1 / 2.31, shadow=0.6)),
    "toad_mother": (lambda: toad("toad_mother"), dict(ps=1.55 / 3.3, shadow=0.85, walk=["a", "main", "b", "main"])),
    "rare_toad_king": (lambda: toad("rare_toad_king"), dict(ps=1.65 / 3.4, shadow=0.9, walk=["a", "main", "b", "main"])),
    "ember_ooze": (lambda: ember_ooze("ember_ooze"), dict(ps=0.36, shadow=0.35, walk=[], squash=True, death="fade")),
    "ember_ooze_swollen": (lambda: ember_ooze("ember_ooze_swollen"), dict(ps=0.42, shadow=0.42, walk=[], squash=True, death="fade")),
    "ash_crow": (lambda: crow("ash_crow"), dict(ps=0.6, shadow=0.25, walk=["up", "down"], pitch=True)),
    "ash_crow_scarlet": (lambda: crow("ash_crow_scarlet"), dict(ps=0.6, shadow=0.25, walk=["up", "down"], pitch=True)),
    "bog_leech": (bog_leech, dict(ps=0.5, shadow=0.3)),
}


def build_all(only=None):
    out = []
    for ident, (fn, meta) in BUILDERS.items():
        if only and ident not in only:
            continue
        r = fn()
        for x in (r if isinstance(r, list) else [r]):
            out.append((x, meta))
    return out


def yaml_file(ident):
    for f in ("05_mire.yml", "09_variants.yml", "10_rares.yml"):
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
    built = build_all(a.only)
    if not a.only:
        K.write([b for b, _ in built], ITEMS, HEADER)
    else:
        # partial run: keep the other declarations
        allb = build_all()
        K.write([b for b, _ in allb], ITEMS, HEADER)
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
