#!/usr/bin/env python3
"""Batch B legendary + set weapons as part-built box models (hero-weapon standard, docs/ART.md "무기 배치 B").

    python3 tools/pack/art/legendary_b.py            # models + atlases + previews
    python3 tools/pack/art/legendary_b.py --preview  # previews only (build/previews/legendary_b/<id>.png)
    python3 tools/pack/art/legendary_b.py last_toll  # only these

Replaces the first-pass 16 px/block models of tools/pack/art/weapons_b_models.py (flat-ramp boxes, ~20 parts,
the bell heads lying on their side) with hero_kit builds (2 texels per unit, 32 px/block): every part has its
own section, material and thickness, glow only on crystals / eyes / cracks / flames, and each legendary carries
a story part no band weapon has (the claws and split light of Prism Heart, the lancet censer cage of Ashen
Hymn, the four-way eye of Eye of Hollow, the astrolabe of the Prism Sage, the sunrise of Dawn Bell, the two
dead bells of Mire Requiem, the cracked great bell of Last Toll, the white-gold choir band and holy flame of
the Ashen Choir).

Frames (the hero-weapon frames, so hero_display's calibrated hand / ground / frame poses apply unchanged):
  staff       stands up +Y, shaft on x = z = 8, broad side in the YZ plane, hold (8, 1.5, 8)
  bellhammer  bell head standing mouth-down on the haft (bell mace), hold (8, -4, 8)

Outputs (paths unchanged, resourcepack/items/weapons_b.yml needs no edit)
  resourcepack/models/weapon_b/<id>.json             Blockbench Java model
  resourcepack/sprites/item/weapon_b/3d/<id>.yml     atlas (palette keys)
  resourcepack/build/previews/legendary_b/<id>.png   profile / back / 3/4 / 3/4 back / edge / top + icon
The 16x16 inventory icons stay in weapons_b.py (sprites/item/weapon_b/icon/<id>.yml).
"""
from __future__ import annotations

import argparse
import json
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from wb_common import ROOT, SPRITES, load_palette  # noqa: E402
import wb_model  # noqa: E402
from hero_kit import (HModel, metal, flat, wrap, grain, gem, by_face, overlay, seg, seg_xy, diamond,  # noqa: E402
                      catmull, clamp)
import hero_display as HDISP  # noqa: E402
from hero_designs import (GOLD, BRONZE, RUST, ASH, CYAN, VIO, ICE, SAND, CLOTH, LEATHER, DARKLEATHER,  # noqa: E402
                          BLACKIRON, STEEL, engraved, ring, octo, octagon_ring, spiral_inlay, rusted_iron, pits)

MODEL_DIR = ROOT / "resourcepack" / "models" / "weapon_b"
TEX_DIR = SPRITES / "item" / "weapon_b" / "3d"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "legendary_b"
CREDIT = "RESONA - authored with tools/pack/art/legendary_b.py"
DESIGNS: dict = {}

IVORY = ["parch.2", "parch.3", "parch.4", "parch.5", "holy.2"]
WHITEGOLD = ["gold.3", "gold.4", "gold.5", "holy.1", "holy.2"]
VOIDSTEEL = ["ink.1", "vio.0", "vio.1", "vio.2", "vio.3"]
SOOT = ["ink.2", "ash.0", "ash.1", "ash.2", "ash.3"]
ASHWOOD = ["wood.1", "wood.2", "wood.3", "parch.3"]
PALEASH = ["parch.1", "parch.2", "parch.3", "parch.4"]
SETCLOTH = ["set.0", "set.1", "set.2", "set.3"]
SPECTRUM = ["hp.2", "legendary.2", "lightning.1", "xp.2", "mp.2", "vio.3"]


def design(ident, family):
    def deco(fn):
        DESIGNS[ident] = (fn, family)
        return fn
    return deco


def glass(lit="holy.2", base="frost.1", shine="frost.2", shade="frost.0"):
    """Clear crystal face: lit upper-left edge, a saturated ice-blue body (a near-white body greys out under the
    item shading and reads as slate), one bright vertical glint a texel in from the lit edge, shaded far edge."""
    def f(t):
        if t.d == "up":
            return lit
        if t.d == "down":
            return shade
        if t.r == 0 or t.c == 0:
            return lit
        if t.c >= t.w - 1 or t.r >= t.h - 1:
            return shade
        if t.c == 1 and 1 < t.r < t.h - 2:
            return shine
        return base
    return f


def spectral(t):
    """Prism face splitting light: clean diagonal colour bands two texels wide (no noise), lit top row."""
    if t.d in ("up", "down"):
        return "holy.2" if t.d == "up" else "frost.1"
    if t.r == 0 or t.c == 0:
        return "holy.2"
    if t.r < t.h * 0.42:
        return "frost.2" if t.c == 1 else "frost.1"   # clear glass above: the light enters here
    k = ((t.r - int(t.h * 0.42)) // 2) % len(SPECTRUM)
    return SPECTRUM[k]                        # ... and leaves split into bands below


def crystal(m, cy0, cy1, half, faces, name, emission=12, steps=(0.7, 0.35), shade=False, core=None):
    """Octagonal-section crystal (an axis box + the same box turned 45 degrees about Y, 0.83) with stepped points
    at both ends. faces: material of the turned box; core: material of the axis box (default = faces).
    In the 26.4 hand pose the camera looks straight at the axis box's west face, which the item light catches
    fully; the turned faces alone sat at half light and a glass prism made only of them read as grey slate."""
    hs = [half * s for s in steps]
    tip = (cy1 - cy0) * 0.12
    parts = [(cy0, cy0 + tip * 0.5, hs[1]), (cy0 + tip * 0.5, cy0 + tip, hs[0]), (cy0 + tip, cy1 - tip, half),
             (cy1 - tip, cy1 - tip * 0.5, hs[0]), (cy1 - tip * 0.5, cy1, hs[1])]
    for i, (y0, y1, h) in enumerate(parts):
        m.add((8 - h, y0, 8 - h), (8 + h, y1, 8 + h), core or faces, emission=emission, shade=shade,
              name=f"{name}{i}")
        k = h * 0.83
        m.add((8 - k, y0 + 0.02, 8 - k), (8 + k, y1 - 0.02, 8 + k), faces, rot=("y", 45, (8, (y0 + y1) / 2, 8)),
              emission=emission, shade=shade, name=f"{name}{i}_45")


def claw(m, pts, t0, mat, plane, name, x=8.0, z=8.0):
    """Curved prong through (a, y) points: plane 'yz' (a = z) or 'xy' (a = x), thinning toward the tip."""
    pts = catmull(pts, step=1.3)
    n = len(pts) - 1
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        th = max(0.45, t0 - (t0 - 0.5) * i / max(1, n - 1))
        if plane == "yz":
            seg(m, a, b, th, mat, x=x, xt=th, over=0.28, name=f"{name}{i}")
        else:
            seg_xy(m, a, b, th, mat, z=z, zt=th, over=0.28, name=f"{name}{i}")


def stacked(m, layers, mat_at, cx=8.0, cz=8.0, name="bell", axis="y", emission=0):
    """Octagonal body from (y0, y1, r) layers (bell bodies, censers, eyes)."""
    for i, (y0, y1, r) in enumerate(layers):
        octo(m, (cx - r, y0, cz - r), (cx + r, y1, cz + r), mat_at(i), axis, name=f"{name}{i}", emission=emission)


def staff_foot(m, ramp, y_tip=-15.5):
    m.add((7.5, y_tip, 7.5), (8.5, y_tip + 1.5, 8.5), metal(ramp, 2), name="butt_tip")
    m.add((7.0, y_tip + 1.5, 7.0), (9.0, y_tip + 4.0, 9.0), engraved(ramp, 2), name="butt_ferrule")


# ======================================================================================== STAFFS
@design("prism_heart", "staff")
def prism_heart():
    """Prism Heart (dunes): brass shaft, sand-cloth grip, a sandstone collar cup from which four gold claws curl
    up around - never touching - a tall prism turned 45 degrees. Its two spectral faces split the light into
    colour bands and three thin rays of split light (red, yellow, blue) fan out from its side: the heart that
    breaks sunlight apart."""
    m = HModel("prism_heart")
    Gm = metal(GOLD, 3)
    staff_foot(m, BRONZE)
    m.add((7.25, -11.5, 7.25), (8.75, 18.0, 8.75), metal(BRONZE, 2), name="shaft")
    for yy in (-8.5, 9.5, 14.5):
        ring(m, yy, yy + 0.5, 0.9, Gm, name=f"band_{yy}")
    # sea-glass beads set into the shaft (one per side, the dunes glass)
    for yy in (12.0,):
        for x0, x1, z0, z1, nm in ((6.9, 7.25, 7.6, 8.4, "w"), (8.75, 9.1, 7.6, 8.4, "e"),
                                   (7.6, 8.4, 6.9, 7.25, "n"), (7.6, 8.4, 8.75, 9.1, "s")):
            m.add((x0, yy, z0), (x1, yy + 0.8, z1), gem(["frost.0", "frost.1", "frost.2"], "holy.2"), name=f"bead_{nm}")
    m.add((7.0, -2.0, 7.0), (9.0, 5.5, 9.0), wrap(SAND, 2, pitch=1.0, lean=0.5), name="grip")
    ring(m, -2.75, -2.0, 1.15, Gm, name="grip_ring_low")
    ring(m, 5.5, 6.25, 1.15, Gm, name="grip_ring_high")
    # sandstone collar cup (octagonal, widening), gold rim
    stacked(m, ((18.0, 19.0, 1.25), (19.0, 20.2, 1.8)), lambda i: metal(SAND, 2), name="cup")
    octo(m, (8 - 2.05, 20.2, 8 - 2.05), (8 + 2.05, 20.8, 8 + 2.05), engraved(GOLD, 3), "y", name="cup_rim")
    # four claws, two in the broad (YZ) plane, two in the XY plane; tips turn in but stay clear of the prism
    for sgn, nm in ((1, "s"), (-1, "n")):
        claw(m, [(8 + sgn * 1.6, 20.4), (8 + sgn * 3.2, 22.0), (8 + sgn * 3.5, 25.0), (8 + sgn * 2.4, 27.6)],
             1.0, Gm, "yz", f"claw_{nm}")
    for sgn, nm in ((1, "e"), (-1, "w")):
        claw(m, [(8 + sgn * 1.5, 20.4), (8 + sgn * 2.8, 21.8), (8 + sgn * 3.0, 24.0), (8 + sgn * 2.1, 25.8)],
             0.9, Gm, "xy", f"claw_{nm}")
    # the prism: clear faces west/east, spectral faces north/south (one of each seen from either side)
    crystal(m, 21.0, 31.8, 1.25, glass(), "prism", steps=(0.62, 0.28), core=by_face(glass(), west=spectral, east=spectral))
    # split light: three thin rays fanning out of the prism's +Z side (unshaded, glowing)
    for k, (ang, ref) in enumerate(((22.5, "hp.2"), (0.0, "lightning.1"), (-22.5, "mp.2"))):
        a = math.radians(ang)
        z0, y0 = 9.6, 26.4
        z1, y1 = z0 + 3.6 * math.cos(a), y0 + 3.6 * math.sin(a)
        b = seg(m, (z0, y0), (z1, y1), 0.3, flat(ref), x=8.0, xt=0.3, over=0.0, name=f"ray{k}", emission=12)
        b.shade = False
    m.hold = (8.0, 1.5, 8.0)
    return m, "Prism Heart (legendary staff): brass shaft, sand grip, four gold claws round a floating spectral prism, split-light rays"


@design("ashen_hymn", "staff")
def ashen_hymn():
    """Ashen Hymn (mire): charred shaft with two ember seams, black mourning-cloth grip, a soot-iron censer whose
    embers glow under a lancet cage (four ribs meeting in a pointed arch, gold keystone), and inside it the hymn
    flame - an ember core rising into a grey ash tip."""
    m = HModel("ashen_hymn")
    staff_foot(m, SOOT)

    def charred(t):
        if t.d in ("up", "down"):
            return clamp(ASH, 2 if t.d == "up" else 0)
        a = t.z if t.d in ("east", "west") else t.x
        # two ember seams that wander gently across the face (fixed sine path, one texel wide)
        if abs(a - (8.0 + 0.4 * math.sin(t.y * 0.45))) < 0.26 and int(t.y) % 9 not in (0, 1, 2):
            return "fire.1" if int(t.y) % 9 == 5 else "fire.0"
        if t.edge_top and t.h >= 3:
            return "ash.2"
        return "ash.1"
    m.add((7.25, -11.5, 7.25), (8.75, 17.5, 8.75), charred, name="shaft")
    m.add((7.0, -2.0, 7.0), (9.0, 5.5, 9.0), wrap(["ink.1", "ink.2", "ink.3", "ash.1"], 2, pitch=1.0, lean=0.5),
          name="grip")
    for yy in (-2.75, 5.5, 11.0):
        ring(m, yy, yy + 0.75, 1.1, metal(SOOT, 3), name=f"ring_{yy}")
    # censer: octagonal soot-iron bowl with a gold rim, embers heaped inside
    stacked(m, ((17.5, 18.3, 1.2), (18.3, 19.3, 2.0), (19.3, 20.6, 2.55)), lambda i: metal(SOOT, 3), name="censer")
    octo(m, (8 - 2.8, 20.6, 8 - 2.8), (8 + 2.8, 21.2, 8 + 2.8), metal(GOLD, 3), "y", name="censer_rim")
    m.add((6.4, 20.9, 6.4), (9.6, 21.6, 9.6), by_face(flat("fire.1"), up=lambda t: "fire.2" if (t.c + t.r) % 3 else "fire.1"),
          name="embers", emission=12)
    # lancet cage: four ribs from the rim corners up into a pointed arch
    for sgn, nm in ((1, "s"), (-1, "n")):
        claw(m, [(8 + sgn * 2.5, 21.0), (8 + sgn * 2.7, 24.5), (8 + sgn * 1.9, 28.0), (8 + sgn * 0.3, 30.6)],
             0.8, metal(SOOT, 3), "yz", f"rib_{nm}")
    for sgn, nm in ((1, "e"), (-1, "w")):
        claw(m, [(8 + sgn * 2.5, 21.0), (8 + sgn * 2.7, 24.5), (8 + sgn * 1.9, 28.0), (8 + sgn * 0.3, 30.6)],
             0.7, metal(SOOT, 3), "xy", f"rib_{nm}")
    diamond(m, 30.8, 8.0, 0.9, 1.4, metal(GOLD, 3), name="keystone")
    m.add((7.6, 31.2, 7.6), (8.4, 31.9, 8.4), metal(GOLD, 4), name="finial")
    # hymn flame (turned 45 so the cage frames a diamond): a tapering tongue, orange skin round a pale-gold core,
    # unshaded so it reads as light, not as a jar; the "ash" of the hymn is two grey cinders drifting off the tip
    def tongue(skin, core):
        def f(t):
            if t.d in ("up", "down"):
                return core
            return core if 0 < t.c < t.w - 1 else skin
        return f
    for i, (y0, y1, h, skin, core, em) in enumerate(((21.6, 23.0, 1.3, "fire.0", "fire.1", 13),
                                                     (23.0, 24.6, 1.0, "fire.1", "fire.2", 14),
                                                     (24.6, 26.0, 0.65, "fire.1", "holy.1", 14),
                                                     (26.0, 27.3, 0.35, "fire.2", "holy.2", 12))):
        m.add((8 - h, y0, 8 - h), (8 + h, y1, 8 + h), tongue(skin, core), emission=em, shade=False, name=f"flame{i}")
        k = h * 0.83
        m.add((8 - k, y0 + 0.02, 8 - k), (8 + k, y1 - 0.02, 8 + k), tongue(skin, core),
              rot=("y", 45, (8, (y0 + y1) / 2, 8)), emission=em, shade=False, name=f"flame{i}_45")
    for k, (x, y, z) in enumerate(((8.5, 28.2, 7.7), (7.6, 29.3, 8.3))):
        m.add((x - 0.25, y - 0.25, z - 0.25), (x + 0.25, y + 0.25, z + 0.25), flat("ash.3" if k else "ash.4"),
              name=f"cinder{k}")
    m.hold = (8.0, 1.5, 8.0)
    return m, "Ashen Hymn (legendary staff): charred shaft with ember seams, censer under a lancet cage, ember-to-ash hymn flame"


@design("eye_of_hollow", "staff")
def eye_of_hollow():
    """Eye of Hollow (deep): a twisted void-steel shaft (offset segments + violet spiral inlay), four two-knuckle
    claws, and the floating eye of the Hollow between them - a pale lavender eyeball with one glowing iris and
    slit pupil on each of its two edge faces (west = toward the holder's view, east = outward), never two at once."""
    m = HModel("eye_of_hollow")
    staff_foot(m, VOIDSTEEL)
    # twisted shaft: offset straight segments; a violet inlay line spirals round each one (one texel, no dots)
    def twisted(t):
        if t.d in ("up", "down"):
            return clamp(VOIDSTEEL, 3 if t.d == "up" else 1)
        k = (t.y * 0.8 + t.c * 0.5) % 3.0
        if k < 0.5:
            return "vio.3"
        if t.c == 0:
            return "vio.2"
        return "vio.1"
    pts = [(8.0, -11.5), (8.2, -4.0), (7.85, 3.5), (8.2, 10.5), (7.9, 17.0), (8.0, 19.5)]
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        seg(m, a, b, 1.5, twisted, xt=1.5, over=0.35, name=f"shaft{i}")
    m.add((6.95, -2.0, 6.95), (9.05, 5.5, 9.05), wrap(["ink.1", "ink.2", "vio.0", "vio.1"], 2, pitch=1.0, lean=0.5),
          name="grip")
    for yy in (-2.75, 5.5, 12.0):
        ring(m, yy, yy + 0.75, 1.15, metal(VOIDSTEEL, 3), name=f"ring_{yy}")
    # claw socket
    stacked(m, ((19.2, 20.2, 1.3), (20.2, 21.0, 1.75)), lambda i: metal(VOIDSTEEL, 3), name="socket")
    # four claws, each two knuckles, tips hooked in
    for sgn, nm in ((1, "s"), (-1, "n")):
        claw(m, [(8 + sgn * 1.4, 20.6), (8 + sgn * 3.6, 22.0), (8 + sgn * 4.0, 25.4), (8 + sgn * 2.8, 28.4),
                 (8 + sgn * 1.6, 29.2)], 1.0, metal(VOIDSTEEL, 3), "yz", f"claw_{nm}")
        m.add((7.4, 24.9, 8 + sgn * 4.0 - 0.6), (8.6, 25.9, 8 + sgn * 4.0 + 0.6), metal(VIO, 3), name=f"knuckle_{nm}")
    for sgn, nm in ((1, "e"), (-1, "w")):
        claw(m, [(8 + sgn * 1.4, 20.6), (8 + sgn * 3.2, 21.8), (8 + sgn * 3.5, 24.6)], 0.9, metal(VOIDSTEEL, 3),
             "xy", f"claw_{nm}")
    # the eye: octagonal sphere; iris + slit pupil on the west and east faces of the middle band only
    cy = 25.4

    def iris(t):
        if t.d in ("up", "down"):
            return "vio.4" if t.d == "up" else "vio.2"
        if t.d in ("north", "south"):                      # broad faces: bare sclera (two irises seen at
            return "holy.2" if (t.r == 0 or t.c == 0) else "vio.5"   # once from a 3/4 view read as a face)
        a = t.z
        r = math.hypot(a - 8.0, t.y - cy)
        if abs(a - 8.0) < 0.3 and abs(t.y - cy) < 1.05:
            return "ink.0"                                 # slit pupil
        if r < 0.75:
            return "void.2"                                # hot centre round the slit
        if r < 1.25:
            return "void.1"
        if r < 1.7:
            return "void.0"                                # dark iris rim
        return "holy.2" if (t.r == 0 or t.c == 0) else "vio.5"
    sclera = metal(["vio.3", "vio.4", "vio.5", "holy.2"], 2, rim=False)
    for i, (y0, y1, r) in enumerate(((cy - 2.55, cy - 2.05, 1.2), (cy - 2.05, cy - 1.55, 2.0), (cy + 1.55, cy + 2.05, 2.0),
                                     (cy + 2.05, cy + 2.55, 1.2))):
        octo(m, (8 - r, y0, 8 - r), (8 + r, y1, 8 + r), sclera, "y", name=f"eye_cap{i}", emission=6)
    m.add((8 - 2.5, cy - 1.55, 8 - 2.5), (8 + 2.5, cy + 1.55, 8 + 2.5), iris, name="eye_band", emission=11)
    k = 2.5 * 0.68                                       # corners stay inside the axis faces (irises unbroken)
    m.add((8 - k, cy - 1.5, 8 - k), (8 + k, cy + 1.5, 8 + k), sclera, rot=("y", 45, (8, cy, 8)), name="eye_band45",
          emission=6)
    m.hold = (8.0, 1.5, 8.0)
    return m, "Eye of Hollow (legendary staff): twisted void-steel shaft, four knuckled claws, floating slit-pupil eye"


@design("prism_sage_weapon", "staff")
def prism_sage_weapon():
    """Prism Sage staff (set): ivory shaft ringed in white gold, set-teal cloth grip, and an astrolabe head - a
    white-gold meridian ring (broad plane) crossed by a horizontal equator ring - holding a small floating prism,
    with three spectral orbs (red, yellow, blue) riding the meridian."""
    m = HModel("prism_sage_weapon")
    WG = metal(WHITEGOLD, 2)
    staff_foot(m, WHITEGOLD)
    m.add((7.25, -11.5, 7.25), (8.75, 18.5, 8.75), metal(IVORY, 2), name="shaft")
    for yy in (-8.5, 9.0, 13.5, 16.5):
        ring(m, yy, yy + 0.5, 0.9, WG, name=f"band_{yy}")
    m.add((7.0, -2.0, 7.0), (9.0, 5.5, 9.0), wrap(SETCLOTH, 2, pitch=1.0, lean=0.5), name="grip")
    ring(m, -2.75, -2.0, 1.15, WG, name="grip_ring_low")
    ring(m, 5.5, 6.25, 1.15, WG, name="grip_ring_high")
    # astrolabe mount: stepped collar + a short post under the ring
    stacked(m, ((18.5, 19.4, 1.15), (19.4, 20.0, 1.6)), lambda i: engraved(WHITEGOLD, 1), name="collar")
    # meridian ring in the broad plane, centred above the collar
    cy, R = 25.4, 4.6
    octagon_ring(m, cy, 8.0, R, 0.6, metal(WHITEGOLD, 2, rim=False), x=8.0, xt=0.6, name="meridian", n=12, phase=0)
    # equator ring: 8 straight bars around the Y axis (XZ plane)
    for i in range(8):
        a = math.radians(i * 45)
        xc, zc = 8 + (R - 0.6) * math.cos(a) * 0.92, 8 + (R - 0.6) * math.sin(a) * 0.92
        L = 2 * (R - 0.6) * math.tan(math.radians(22.5)) * 0.92 + 0.35
        rot = (i * 45) % 90
        rr = -45 if rot == 45 else 0
        # bar along the tangent: tangent of a = (-sin, cos); bars at 0/90/180/270 are axis aligned
        if i % 2 == 0:
            if i in (0, 4):
                frm, to = (xc - 0.25, cy - 0.25, zc - L / 2), (xc + 0.25, cy + 0.25, zc + L / 2)
            else:
                frm, to = (xc - L / 2, cy - 0.25, zc - 0.25), (xc + L / 2, cy + 0.25, zc + 0.25)
            m.add(frm, to, metal(GOLD, 3, rim=False), name=f"equator{i}")
        else:
            m.add((xc - L / 2, cy - 0.25, zc - 0.25), (xc + L / 2, cy + 0.25, zc + 0.25), metal(GOLD, 3, rim=False),
                  rot=("y", 45 if i in (3, 7) else -45, (xc, cy, zc)), name=f"equator{i}")
    # the floating prism (clear + spectral faces)
    crystal(m, cy - 2.6, cy + 2.6, 1.0, glass(), "prism", steps=(0.6, 0.3), core=by_face(glass(), west=spectral, east=spectral))
    # three spectral orbs riding the meridian
    for k, (deg, ramp) in enumerate(((-55, ["hp.1", "hp.2", "hp.3"]), (0, ["lightning.0", "lightning.1", "lightning.2"]),
                                     (55, ["mp.1", "mp.2", "mp.3"]))):
        a = math.radians(deg)
        oz, oy = 8 + R * math.sin(a), cy + R * math.cos(a)
        octo(m, (7.35, oy - 0.65, oz - 0.65), (8.65, oy + 0.65, oz + 0.65), gem(ramp, "holy.2"), "x", name=f"orb{k}",
             emission=12)
    m.hold = (8.0, 1.5, 8.0)
    return m, "Prism Sage staff (set): ivory + white-gold shaft, set-teal grip, astrolabe rings round a prism, three spectral orbs"


# ======================================================================================== BELLHAMMERS
def haft(m, ramp_mat, grip_mat, collar_mat, top=15.5, pommel=None):
    m.add((7.1, -8.6, 7.1), (8.9, -0.5, 8.9), grip_mat, name="grip")
    ring(m, -0.75, 0.0, 1.1, collar_mat, name="grip_collar")
    ring(m, -9.3, -8.6, 1.1, collar_mat, name="grip_end")
    m.add((7.3, 0.0, 7.3), (8.7, top, 8.7), ramp_mat, name="haft")
    if pommel:
        pommel(m)


def bell_body(m, layers, mat_at, mouth_y, mouth_r, lip_mat, mouth="ink.0", name="bell"):
    """Bell standing mouth-down: octagonal layers from the lip up, a lip band and a dark mouth disc."""
    for i, (y0, y1, r) in enumerate(layers):
        octo(m, (8 - r, y0, 8 - r), (8 + r, y1, 8 + r), mat_at(i), "y", name=f"{name}{i}")
    octo(m, (8 - mouth_r, mouth_y, 8 - mouth_r), (8 + mouth_r, mouth_y + 0.7, 8 + mouth_r), lip_mat, "y", name=f"{name}_lip")
    # the mouth reads as a hollow, not a black lid: stepped rings darkening toward the centre (where the haft enters)
    def hollow(t):
        d = min(t.r, t.c, t.h - 1 - t.r, t.w - 1 - t.c)
        return "ink.4" if d < 1 else "ink.2" if d < 3 else "ink.1" if d < 5 else mouth
    m.add((8 - mouth_r + 0.6, mouth_y - 0.02, 8 - mouth_r + 0.6), (8 + mouth_r - 0.6, mouth_y, 8 + mouth_r - 0.6),
          by_face(flat(mouth), down=hollow), name=f"{name}_mouth")


@design("dawn_bell", "bellhammer")
def dawn_bell():
    """Dawn Bell (fields legendary): pale ash haft with a cream wrap, a gilded bell mace head with an engraved
    sun band, and the sunrise - nine dawn rays fanning over the crown in the broad plane (two more across it),
    glowing like first light."""
    m = HModel("dawn_bell")
    G3 = metal(GOLD, 3)
    haft(m, grain(ASHWOOD, 2), wrap(PALEASH, 2, pitch=1.25, lean=0.6), G3)
    m.add((7.4, -10.6, 7.4), (8.6, -9.3, 8.6), metal(GOLD, 3), name="pommel_knob")
    ring(m, 6.0, 6.6, 0.9, G3, name="haft_band")
    stacked(m, ((13.4, 14.6, 1.25), (14.6, 15.4, 1.8)), lambda i: engraved(GOLD, 2), name="collar")
    # gilded bell, mouth down at y 15.4, crown at ~25
    def gilt(i):
        if i == 1:
            # engraved sun band: a row of small lit discs between incised lines
            def f(t):
                if not t.side:
                    return clamp(GOLD, 3)
                if t.r in (0, t.h - 1):
                    return "gold.1"
                return "gold.5" if (t.c % 4) in (1, 2) and t.r in (2, 3) else "gold.3"
            return f
        return metal(GOLD, 3)
    bell_body(m, ((16.1, 17.2, 5.0), (17.2, 19.0, 4.45), (19.0, 22.4, 4.0), (22.4, 23.6, 3.5), (23.6, 24.6, 2.6),
                  (24.6, 25.3, 1.5)), gilt, 15.4, 5.6, engraved(GOLD, 3))
    m.add((7.3, 25.3, 7.3), (8.7, 26.4, 8.7), metal(GOLD, 4), name="crown_knob")
    # sunrise: rays in the broad plane from just above the shoulder, plus two across it
    cy, cz = 21.0, 8.0
    for k, deg in enumerate((-80, -60, -40, -20, 0, 20, 40, 60, 80)):
        a = math.radians(deg)
        r0, r1 = 5.6, 7.6 if k % 2 == 0 else 6.9
        p0 = (cz + r0 * math.sin(a), cy + r0 * math.cos(a))
        p1 = (cz + r1 * math.sin(a), cy + r1 * math.cos(a))
        b = seg(m, p0, p1, 0.55 if k % 2 == 0 else 0.4, flat("holy.1" if k % 2 == 0 else "holy.2"), x=8.0, xt=0.5,
                over=0.0, name=f"ray{k}", emission=10)
        b.shade = False
    for sgn, nm in ((1, "e"), (-1, "w")):
        for deg in (-35, 35):
            a = math.radians(deg)
            p0 = (8 + sgn * 5.0 * math.cos(math.radians(90 - abs(deg))), cy + 5.0 * math.cos(a))
            b = seg_xy(m, (8 + sgn * 4.6 * math.sin(abs(a)), cy + 4.6 * math.cos(a)),
                       (8 + sgn * 6.4 * math.sin(abs(a)), cy + 6.4 * math.cos(a)), 0.45, flat("holy.1"), z=8.0, zt=0.45,
                       over=0.0, name=f"ray_{nm}{deg}", emission=10)
            b.shade = False
    m.hold = (8.0, -4.0, 8.0)
    return m, "Dawn Bell (legendary bellhammer): pale ash haft, gilded bell mace with an engraved sun band, dawn rays over the crown"


@design("mire_requiem", "bellhammer")
def mire_requiem():
    """Mire Requiem (mire legendary): black-iron haft with rust bands and a leather grip, a rusted funeral bell
    (rust runs, pits, a pooled-rust ledge) with a ring crown, and two small dead bells hanging on chains from
    its lip - one long chain, one short - the asymmetric mourning ornament."""
    m = HModel("mire_requiem")
    BI = metal(BLACKIRON, 2)
    haft(m, pits(BLACKIRON, 2, spots=((4.0, 8.5), (10.5, 7.6))), wrap(LEATHER, 1, pitch=1.5, lean=0.8), BI)
    m.add((7.3, -10.8, 7.3), (8.7, -9.3, 8.7), metal(RUST, 2), name="pommel")
    for yy in (3.0, 9.0):
        m.add((7.05, yy, 7.05), (8.95, yy + 0.9, 8.95), metal(RUST, 2), name=f"band{yy}")
    stacked(m, ((14.2, 15.5, 1.3),), lambda i: BI, name="socket")
    BR = rusted_iron(spots=((21.5, 4.6), (19.0, 11.4), (23.4, 9.6), (18.2, 5.6)), seed=3)
    bell_body(m, ((16.2, 17.4, 5.1), (17.4, 19.0, 4.55), (19.0, 23.0, 4.1), (23.0, 24.2, 3.6), (24.2, 25.2, 2.8),
                  (25.2, 25.9, 1.7)), lambda i: BR if i else metal(RUST, 1), 15.5, 5.7, metal(RUST, 1))
    # crown ring (hanging loop of a funeral bell) in the broad plane
    octagon_ring(m, 27.4, 8.0, 1.4, 0.55, metal(BLACKIRON, 3), x=8.0, xt=0.7, name="crown_ring", n=8)
    # two small dead bells on chains from the lip, at -Z (short) and +Z (long)
    for sgn, links, nm in ((-1, 2, "short"), (1, 6, "long")):
        z = 8 + sgn * 4.9
        y = 15.4
        for li in range(links):
            if li % 2 == 0:
                m.add((7.75, y - 1.0, z - 0.35), (8.25, y, z + 0.35), metal(BLACKIRON, 3), name=f"chain_{nm}{li}")
            else:
                m.add((7.65, y - 1.0, z - 0.25), (8.35, y, z + 0.25), metal(BLACKIRON, 3), name=f"chain_{nm}{li}")
            y -= 0.9
        by = y - 2.0
        for i, (y0, y1, r) in enumerate(((by, by + 0.45, 1.25), (by + 0.45, by + 1.5, 1.0), (by + 1.5, by + 2.1, 0.6))):
            octo(m, (8 - r, y0, z - r), (8 + r, y1, z + r), metal(RUST, 1 if i == 0 else 2), "y", name=f"dead_{nm}{i}")
        m.add((7.6, by - 0.7, z - 0.35), (8.4, by, z + 0.35), metal(BLACKIRON, 2), name=f"dead_{nm}_clapper")
    m.hold = (8.0, -4.0, 8.0)
    return m, "Mire Requiem (legendary bellhammer): black-iron haft, rusted funeral bell, two small dead bells on chains"


@design("last_toll", "bellhammer")
def last_toll():
    """Last Toll (belfry legendary): black-iron haft with gold rings and an engraved gold collar, a great gilded
    bell (a quarter larger than the band bells) with two engraved bands, split from lip to shoulder by a glowing
    cyan crack edged in dark gold on both broad faces, and a gold finial and spire."""
    m = HModel("last_toll")
    G3 = metal(GOLD, 3)
    haft(m, metal(BLACKIRON, 2), wrap(DARKLEATHER, 2, pitch=1.25, lean=0.6), G3, top=14.5)
    m.add((7.3, -11.2, 7.3), (8.7, -9.3, 8.7), engraved(GOLD, 2), name="pommel")
    for yy in (3.5, 8.0):
        ring(m, yy, yy + 0.6, 0.9, G3, name=f"haft_ring{yy}")
    stacked(m, ((12.0, 13.4, 1.3), (13.4, 14.5, 1.9)), lambda i: engraved(GOLD, 2), name="collar")
    # crack path on the broad faces: z(y) zig-zag from the lip (y 15.4) to the shoulder (y 25)
    path = [(15.4, 9.4), (17.0, 8.6), (18.6, 9.9), (20.4, 8.4), (22.2, 9.2), (24.2, 8.0), (25.4, 8.5)]

    def zc(y):
        for (y0, z0), (y1, z1) in zip(path, path[1:]):
            if y0 <= y <= y1:
                return z0 + (z1 - z0) * (y - y0) / (y1 - y0)
        return None

    def body(base):
        g = metal(GOLD, base)

        def f(t):
            if t.d in ("east", "west"):
                c = zc(t.y)
                if c is not None and abs(t.z - c) < 0.5:
                    return "gold.1"                     # dark gold edging round the glowing crack
            return g(t)
        return f

    def banded(t):
        if t.side and t.r in (1, t.h - 2):
            return "gold.1"
        return metal(GOLD, 3)(t)
    layers = ((16.1, 17.6, 6.25), (17.6, 19.6, 5.6), (19.6, 23.8, 5.0), (23.8, 25.2, 4.35), (25.2, 26.4, 3.3),
              (26.4, 27.2, 1.9))
    bell_body(m, layers, lambda i: banded if i == 0 else body(3), 15.4, 6.9, engraved(GOLD, 3))
    # the crack itself: thin glowing segments just proud of both broad faces, clipped to each body layer
    def clip(y0, y1):
        pts = []
        for (ya, za), (yb, zb) in zip(path, path[1:]):
            lo, hi = max(ya, y0), min(yb, y1)
            if hi - lo < 0.05:
                continue
            za2 = za + (zb - za) * (lo - ya) / (yb - ya)
            zb2 = za + (zb - za) * (hi - ya) / (yb - ya)
            pts.append(((za2, lo), (zb2, hi)))
        return pts
    n = 0
    for (y0, y1, r) in layers[:4]:
        for sgn, nm in ((1, "e"), (-1, "w")):
            for (a, b) in clip(y0 + 0.05, y1 - 0.05):
                sg = seg(m, a, b, 0.55, flat("cyan.5" if n % 2 else "cyan.4"), x=8 + sgn * (r + 0.04), xt=0.08,
                         over=0.1, name=f"crack_{nm}{n}", emission=15)
                sg.shade = False
                n += 1
    # finial + clapper
    m.add((7.25, 27.2, 7.25), (8.75, 28.2, 8.75), engraved(GOLD, 3), name="finial")
    for i, (y0, y1, r) in enumerate(((28.2, 29.4, 0.6), (29.4, 30.6, 0.35))):
        m.add((8 - r, y0, 8 - r), (8 + r, y1, 8 + r), metal(GOLD, 4), name=f"spire{i}")
    m.hold = (8.0, -4.0, 8.0)
    return m, "Last Toll (legendary bellhammer): black iron + gold haft, great gilded bell split by a glowing cyan crack"


@design("ashen_choir_weapon", "bellhammer")
def ashen_choir_weapon():
    """Ashen Choir bellhammer (set): soot-steel haft and cream grip, a soot-steel bell girdled by a white-gold
    choir band (incised with a row of small bells' mouths) and a white-gold lip, and a holy flame burning on the
    crown in a white-gold cup."""
    m = HModel("ashen_choir_weapon")
    WG = metal(WHITEGOLD, 2)
    haft(m, metal(SOOT, 3), wrap(PALEASH, 2, pitch=1.25, lean=0.6), WG)
    m.add((7.3, -10.8, 7.3), (8.7, -9.3, 8.7), engraved(WHITEGOLD, 1), name="pommel")
    ring(m, 6.0, 6.6, 0.9, WG, name="haft_band")
    stacked(m, ((14.0, 15.4, 1.3),), lambda i: metal(SOOT, 3), name="socket")

    def choir(t):
        if not t.side:
            return clamp(WHITEGOLD, 3)
        if t.r in (0, t.h - 1):
            return "gold.3"
        return "ink.2" if (t.c % 4 == 2 and t.r == t.h - 2) else ("holy.1" if t.r == 1 else "gold.5")
    soot = metal(SOOT, 3)

    def mat(i):
        return choir if i == 2 else soot
    bell_body(m, ((16.1, 17.2, 4.9), (17.2, 19.2, 4.35), (19.2, 20.6, 4.15), (20.6, 23.0, 3.9), (23.0, 24.2, 3.4),
                  (24.2, 25.1, 2.5)), mat, 15.4, 5.5, metal(WHITEGOLD, 2))
    # crown cup + holy flame
    stacked(m, ((25.1, 25.9, 1.1), (25.9, 26.5, 1.6)), lambda i: metal(WHITEGOLD, 2), name="cup")
    for i, (y0, y1, h, ref, em) in enumerate(((26.5, 27.9, 1.05, "holy.1", 13), (27.9, 29.3, 0.75, "holy.2", 12),
                                              (29.3, 30.4, 0.4, "lightning.2", 10))):
        m.add((8 - h, y0, 8 - h), (8 + h, y1, 8 + h), flat(ref), rot=("y", 45, (8, (y0 + y1) / 2, 8)), emission=em,
              name=f"flame{i}")
    m.hold = (8.0, -4.0, 8.0)
    return m, "Ashen Choir bellhammer (set): soot-steel bell with a white-gold choir band and lip, holy flame on the crown"


# ======================================================================================== output
SCALE = 7
VIEWS = (("profile", (0, 90, 0)), ("back", (0, -90, 0)), ("3/4", (25, 55, 0)), ("3/4 back", (25, -125, 0)),
         ("edge", (0, 0, 0)), ("top", (80, 90, 0)))


def icon_image(ident, pal):
    import weapons_b as WB
    from wb_common import outline, to_image
    comment, keys, fn, *rest = WB.ICONS[f"icon/{ident}"]
    rows = fn() if callable(fn) else fn
    return to_image(outline(rows, noline=rest[0] if rest else ""), keys, pal)


def sheet(m, pal):
    from PIL import Image, ImageDraw
    wb_model.SHADE.update({"east": 0.92, "west": 0.92, "north": 0.75, "south": 0.75, "up": 1.0, "down": 0.55})
    tiles = []
    for n, v in VIEWS:
        t = wb_model.render(m, pal, view=v, scale=SCALE)
        ImageDraw.Draw(t).text((4, 2), n, fill=(200, 190, 170, 255))
        tiles.append(t)
    icon = icon_image(m.ident, pal)
    hmax = max(t.height for t in tiles)
    W = sum(t.width for t in tiles) + 8 * (len(tiles) + 1)
    out = Image.new("RGBA", (max(W, 900), hmax + 16 + 152), (20, 18, 22, 255))
    x = 8
    for t in tiles:
        out.paste(t, (x, 8))
        x += t.width + 8
    y = hmax + 16
    out.paste(icon.resize((128, 128), Image.NEAREST), (8, y))
    x = 150
    for bg in [(32, 30, 34, 255), (110, 106, 100, 255), (150, 190, 240, 255), (90, 140, 60, 255), (240, 240, 235, 255)]:
        for s in (1, 2, 3):
            tile = Image.new("RGBA", (18 * s, 18 * s), bg)
            tile.alpha_composite(icon.resize((16 * s, 16 * s), Image.NEAREST), (s, s))
            out.paste(tile, (x, y))
            x += 18 * s + 4
        x += 8
    at = m.image if m.size > 64 else m.image.resize((m.size * 2, m.size * 2), Image.NEAREST)
    if at.height <= 144 and x + at.width < out.width:
        out.alpha_composite(at, (out.width - at.width - 8, y))
    return out


def write(ident, pal, preview_only=False):
    fn, fam = DESIGNS[ident]
    m, comment = fn()
    m.display = HDISP.display_for(fam, m.hold, HDISP.grip_top_of(m))
    m.build(pal)
    PREVIEW.mkdir(parents=True, exist_ok=True)
    sheet(m, pal).save(PREVIEW / f"{ident}.png")
    lo, hi = m.bounds()
    print(f"{ident}: {len(m.boxes)} boxes, atlas {m.size}, bounds {[round(v, 2) for v in lo]} .. {[round(v, 2) for v in hi]}")
    if preview_only:
        return
    MODEL_DIR.mkdir(parents=True, exist_ok=True)
    (MODEL_DIR / f"{ident}.json").write_text(json.dumps(m.to_json(f"resona:item/weapon_b/3d/{ident}", CREDIT), indent=1)
                                             + "\n", encoding="utf-8")
    TEX_DIR.mkdir(parents=True, exist_ok=True)
    text = m.sprite_text(comment).replace("tools/pack/art/hero_weapons.py", "tools/pack/art/legendary_b.py")
    (TEX_DIR / f"{ident}.yml").write_text(text, encoding="utf-8")


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("ids", nargs="*")
    ap.add_argument("--preview", action="store_true")
    a = ap.parse_args(argv)
    pal = load_palette()
    for ident in DESIGNS:
        if a.ids and ident not in a.ids:
            continue
        write(ident, pal, a.preview)


if __name__ == "__main__":
    main()
