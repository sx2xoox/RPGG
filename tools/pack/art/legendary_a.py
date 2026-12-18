#!/usr/bin/env python3
"""Batch A legendary weapons as part-built box models (hero-weapon standard, docs/ART.md "무기 배치 A").

    python3 tools/pack/art/legendary_a.py            # models + atlases + previews
    python3 tools/pack/art/legendary_a.py --preview  # previews only (build/previews/legendary_a/<id>.png)
    python3 tools/pack/art/legendary_a.py first_toll # only these

The six legendaries (first_toll, frozen_vow, bellsplitter = greatsword; whisper_of_wind, glass_tear,
silent_volley = bow) are built part by part with hero_kit (2 texels per unit, 32 px/block): every blade has an
edge, a flat and a spine layer of real thickness, guards and pommels stand proud, ornaments are their own
boxes. They outrank the band hero weapons, so each carries more structure, not just more glow: a legendary
has a story part (the cracked bell guard, the vow seal, the bell-shard blade, the flute body, the fulgurite
vein + tear, the sealed eyes) that no band weapon has.

Frames (same as the hero weapons so the calibrated hand / ground transforms apply unchanged):
  greatsword  stands up +Y, grip centred on x = z = 8, broad side in the YZ plane, hold (8, -4, 8)
  bow         vanilla bow layout in the XY plane (string top-right -> bottom-left), hold (4, 11.5, 8)

Outputs
  resourcepack/models/weapon/<id>.json (+ <id>_pulling_<n>.json)   Blockbench Java models
  resourcepack/sprites/item/weapon/<id>_3d.yml                       shared atlas (palette keys)
  resourcepack/build/previews/legendary_a/<id>.png                   profile / back / 3/4 / edge / top views
The 16x16 inventory icons stay in weapons_a.py (<id>.yml).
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
from hero_kit import HModel, metal, flat, tone, wrap, gem, by_face, overlay, seg, seg_xy, diamond, catmull, clamp  # noqa: E402
import hero_display as HDISP  # noqa: E402
from hero_designs import (STEEL, BRIGHT, GOLD, DARKLEATHER, BLACKIRON, BRONZE, CYAN, VIO, ICE, SAND,  # noqa: E402
                          GREEN, engraved, edge_bevel, diamond_bevel, bell, ring)

MODEL_DIR = ROOT / "resourcepack" / "models" / "weapon"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "legendary_a"
CREDIT = "RESONA - authored with tools/pack/art/legendary_a.py"
DESIGNS: dict = {}

COLDSTEEL = ["steel.0", "steel.1", "steel.2", "steel.3", "frost.2"]
BELLBRONZE = ["bronze.0", "bronze.1", "bronze.2", "bronze.3", "gold.5"]
IVORY = ["parch.2", "parch.3", "parch.4", "parch.5", "holy.2"]
LACQUER = ["ink.1", "ink.2", "ink.3", "ink.4", "ink.5"]
FULGURITE = ["cyan.2", "frost.0", "frost.1", "frost.2", "holy.2"]


def design(ident):
    def deco(fn):
        DESIGNS[ident] = fn
        return fn
    return deco


def on_line(t, zc, slope, half=0.25):
    """True when a texel (0.5 units) is crossed by the line z = zc(y) with dz/dy = slope: keeps a thin
    painted crack connected (one texel wide when shallow, widened by the row's run when steep)."""
    return abs(t.z - zc) < half + 0.25 * abs(slope)


def tri(v):
    """Triangle wave in [-1, 1] with period 1."""
    f = v - math.floor(v)
    return 4 * abs(f - 0.5) - 1


def blade_layers(m, y0, y1, z_lo, z_hi, edge_ramp, flat_mat, spine_mat, spine_w=2.5, flat_inset=1.0,
                 spine_top=None, edge_x=0.3, flat_x=0.55, spine_x=0.8, tip_half=None, name="blade"):
    """Three-layer greatsword blade: sharpened edge plate (thinnest, full width), flat (inset), spine (thickest)
    + a diamond point per layer. Returns the tip centre y."""
    zc = (z_lo + z_hi) / 2
    m.add((8 - edge_x, y0, z_lo), (8 + edge_x, y1, z_hi), edge_bevel(edge_ramp, z_lo, z_hi, band=1.0, base=3, hot=3),
          name=f"{name}_edge")
    m.add((8 - flat_x, y0, z_lo + flat_inset), (8 + flat_x, y1, z_hi - flat_inset), flat_mat, name=f"{name}_flat")
    st = y1 - 4.0 if spine_top is None else spine_top
    m.add((8 - spine_x, y0, zc - spine_w / 2), (8 + spine_x, st, zc + spine_w / 2), spine_mat, name=f"{name}_spine")
    half = (z_hi - z_lo) / 2 if tip_half is None else tip_half
    diamond(m, y1, zc, half, edge_x * 2 - 0.12, diamond_bevel(edge_ramp, 3, 3), name=f"{name}_tip_edge")
    diamond(m, y1, zc, half - flat_inset, flat_x * 2 - 0.12, flat_mat, name=f"{name}_tip_flat")
    diamond(m, st, zc, spine_w / 2, spine_x * 2 - 0.12, spine_mat, name=f"{name}_tip_spine")
    return y1


def broad(mat_side, up=None, down=None, ns=None):
    """Material for blade layers: mat_side on the broad faces (east/west), plain tones elsewhere."""
    def f(t):
        if t.d in ("east", "west"):
            return mat_side(t)
        if t.d == "up":
            return up or "steel.3"
        if t.d == "down":
            return down or "steel.1"
        return ns or "steel.3"
    return f


# ======================================================================================== GREATSWORDS
@design("first_toll")
def first_toll():
    """The First Toll: broad steel greatsword whose blade carries the crack of the first bell - a cyan fissure
    zig-zagging up the flat, stitched shut with gold staples. The guard is a gold bell turned mouth-down
    toward the hand (its own crack picked out in cyan), the grip comes out of the bell like its clapper; a
    gold pommel holds a cyan resonance stone."""
    m = HModel("first_toll")
    G = engraved(GOLD, 2)
    Gm = metal(GOLD, 3)
    # pommel: gold knot + disc with cyan cabochons on both broad faces
    m.add((7.4, -15.5, 7.4), (8.6, -14.75, 8.6), metal(GOLD, 2), name="pommel_knot")
    m.add((6.6, -14.75, 6.0), (9.4, -11.25, 10.0), G, name="pommel_disc")
    m.add((6.9, -11.25, 6.9), (9.1, -10.5, 9.1), Gm, name="pommel_neck")
    for x0, x1, nm in ((9.4, 9.9, "stone_e"), (6.1, 6.6, "stone_w")):
        m.add((x0, -14.0, 7.0), (x1, -12.0, 9.0), gem(CYAN, "cyan.5"), name=nm, emission=8)
    # grip: dark leather spiral, gold ring between the hands
    m.add((7.1, -10.5, 7.1), (8.9, -2.25, 8.9), wrap(DARKLEATHER, 2, pitch=1.25, lean=0.6), name="grip")
    ring(m, -6.5, -5.75, 1.1, Gm, name="grip_ring")
    # bell guard, mouth down: lip ring, waist, shoulder, crown under the blade
    def bell_crack(t):
        if t.d not in ("west", "east") or not (-1.75 < t.y < 0.75):
            return None
        return "cyan.4" if abs(t.z - (10.25 - 0.5 * (t.y + 1.75))) < 0.26 else None

    def bell_mat(base):
        g = metal(GOLD, base)
        return lambda t: bell_crack(t) or g(t)
    m.add((5.9, -2.5, 2.75), (10.1, -1.75, 13.25), metal(GOLD, 2), name="bell_lip")        # flared lip
    m.add((6.2, -1.75, 3.5), (9.8, -0.75, 12.5), bell_mat(3), name="bell_soundbow")       # sound bow
    m.add((6.5, -0.75, 4.5), (9.5, 1.0, 11.5), bell_mat(3), name="bell_waist")             # narrower waist
    m.add((6.75, 1.0, 5.0), (9.25, 1.75, 11.0), metal(GOLD, 4), name="bell_shoulder")      # rounded shoulder
    m.add((7.0, 1.75, 6.25), (9.0, 2.5, 9.75), G, name="bell_crown")
    m.add((6.0, -2.55, 3.0), (10.0, -2.5, 13.0), flat("ink.1"), name="bell_mouth")        # dark mouth round the grip
    # blade: the crack of the first toll + gold staples, on edge / flat / spine broad faces
    def crack(t):
        if t.y < 3.75 or t.y > 23.75:
            return None
        P = 7.0
        zc = 8.0 + 1.0 * tri((t.y - 2.0) / P)
        slope = 4 * 1.0 / P
        dz = t.z - zc
        for ys in (8.0, 13.5, 19.0):                 # three gold staples stitching the crack shut
            if abs(t.y - ys) < 0.26 and abs(dz) < 1.0:
                return "gold.4"
            if abs(t.y - ys + 0.5) < 0.26 and abs(dz) < 1.0:
                return "gold.1"
        if abs(dz) < 0.26:
            return "cyan.5" if 10.5 < t.y < 16.5 else "cyan.4"
        return None

    def flat_face(t):
        c = crack(t)
        if c:
            return c
        if t.c in (0, t.w - 1):
            return "steel.1"
        return "steel.2"

    def spine_face(t):
        c = crack(t)
        if c:
            return c
        if t.c in (0, t.w - 1):
            return "steel.2"
        return "steel.3"
    blade_layers(m, 2.5, 27.0, 4.0, 12.0, STEEL, broad(flat_face), broad(spine_face, ns="steel.2"),
                 spine_w=3.0, spine_top=23.5, name="blade")
    # ricasso collar
    m.add((7.1, 2.5, 6.75), (8.9, 3.5, 9.25), Gm, name="collar")
    m.hold = (8.0, -4.0, 8.0)
    return m, "First Toll (legendary greatsword): cracked-bell guard, cyan fissure stitched with gold staples"


@design("frozen_vow")
def frozen_vow():
    """Frozen Vow: a cold steel greatsword left standing in a snowfield. The ice grew where the snow lay: a lumpy
    crust swallows the guard end of the leading (-Z) edge and thins out a third of the way up, two blunt shards
    pushing out of it, a little rime on the other edge; frost creeps up both flats from the guard, highest on the
    iced side; a snow crust sits on the crossguard, deepest over the iced quillon. Kept from the first design:
    the ice-filled blue fuller, icicles under the guard, the diamond seal crystal caged as the pommel.
    (r11: the old five edge crystals at even heights, mirrored left / right, read as a spiked sword.)"""
    m = HModel("frozen_vow")
    FS = metal(COLDSTEEL, 2)
    # pommel: seal crystal in a four-bar steel cage
    m.add((7.6, -15.75, 7.6), (8.4, -15.0, 8.4), gem(ICE, "holy.2"), name="seal_point")
    diamond(m, -12.9, 8.0, 2.3, 2.0, gem(ICE, "holy.2"), name="seal", emission=7)
    for zz in (6.0, 10.0):
        m.add((7.6, -14.6, zz - 0.3), (8.4, -11.2, zz + 0.3), FS, name=f"cage_{zz:g}")
    m.add((6.9, -11.2, 6.9), (9.1, -10.4, 9.1), FS, name="cage_cap")
    # grip: blue cord wrap, frost-steel ring
    m.add((7.1, -10.4, 7.1), (8.9, -2.0, 8.9), wrap(["ink.2", "mp.0", "mp.1", "mp.2"], 2, pitch=1.0, lean=0.5),
          name="grip")
    ring(m, -6.3, -5.6, 1.1, FS, name="grip_ring")
    # guard: frost-steel bar, ice-capped ends (the iced side's cap larger), icicles hanging under it
    m.add((6.9, -2.0, 6.5), (9.1, 0.5, 9.5), FS, name="guard_block")
    m.add((7.2, -1.5, 2.0), (8.8, 0.0, 14.0), FS, name="guard_bar")
    for zc, hz, hx, nm in ((2.0, 1.6, 2.0, "l"), (14.0, 1.2, 1.5, "r")):
        diamond(m, 0.3, zc, hz, hx, gem(ICE, "holy.2"), name=f"guard_ice_{nm}")
    for zc, ln in ((3.5, 2.4), (5.0, 1.4), (11.2, 1.8), (12.7, 2.8)):
        m.add((7.6, -1.5 - ln, zc - 0.35), (8.4, -1.5, zc + 0.35), gem(ICE), name=f"icicle_{zc:g}")
        m.add((7.75, -1.5 - ln - 0.6, zc - 0.15), (8.25, -1.5 - ln, zc + 0.15), flat("frost.2"), name=f"icicle_tip_{zc:g}")

    # r12 (vanguard critic r2: "the ice crust is limited to one edge near the guard, the upper blade is plain steel
    # with no night glow - almost indistinguishable from greatsword_tundra"): the frost now climbs the whole blade.
    # The flats are rimed pale blue from the guard to about two thirds up (highest on the iced edge), frost ferns
    # reach on into the steel above it, the ice-filled fuller glows cold at night, and the crust on the leading edge
    # thins out in lumps all the way to the shoulder of the point, with a little rime on the other edge.
    def frost_h(z):
        u = min(1.0, max(0.0, (z - 4.5) / 7.0))
        h = 9.0 + 9.5 * (1 - u) ** 1.2 + 2.0 * abs(math.sin((z - 4.5) * 1.7)) * (1 - u) ** 0.5
        return max(h, 8.5 + 1.2 * abs(math.sin(z * 2.3)))

    def fern(t):
        # thin rime ferns above the frost line: diagonal strokes leaning up and in from both edges
        zc = 8.0
        d = abs(t.z - zc)
        return ((t.y * 2 + d * 3) % 5.0) < 0.7 and d > 0.9 and t.y < 23.0

    def frosted(mat):
        def f(t):
            if t.d in ("east", "west"):
                h = frost_h(t.z)
                if t.y < h - 3.0:
                    return "frost.2" if (int(t.y * 2) + int(t.z * 2)) % 7 else "frost.1"
                if t.y < h - 1.0:
                    return "frost.1"
                if t.y < h:
                    return "frost.1" if (int(t.z * 2) % 2) else "frost.2"
                if fern(t):
                    return "frost.1"
            return mat(t)
        return f

    # blade: cold steel, ice fuller in the spine
    def flat_face(t):
        if t.c in (0, t.w - 1):
            return "steel.1"
        return "steel.2"

    def spine_face(t):
        if t.y > 22.5:
            return "frost.2"
        if t.c in (0, t.w - 1):
            return "frost.1"
        return "frost.2" if t.c == 1 else ("frost.1" if t.c < t.w - 2 else "frost.0")
    n0 = len(m.boxes)
    blade_layers(m, 0.5, 26.5, 4.5, 11.5, COLDSTEEL, broad(flat_face), broad(spine_face, ns="frost.1"),
                 spine_w=2.5, spine_top=23.0, name="blade")
    for bx in m.boxes[n0:]:
        if bx.name in ("blade_edge", "blade_flat"):
            bx.mat = frosted(bx.mat)
        if bx.name in ("blade_spine", "blade_tip_spine"):
            bx.emission = 9                                   # the ice in the fuller glows cold at night

    # ice crust on the leading edge: overlapping lumps, biggest at the guard, wrapping onto both flats
    def ice(t):
        if t.d == "up":
            return "frost.2"
        if t.d == "down":
            return "frost.0"
        if t.r == 0:
            return "frost.2"
        if t.r >= t.h - 1:
            return "frost.0"
        return "frost.1"
    # (lumps overlap at uneven heights and bulge out again on the way up, so the crust never steps like stairs; above
    # the old crust a thinner seam of ice keeps climbing the edge in uneven beads up to the point's shoulder)
    for k, (y0, y1, z0, z1, hx) in enumerate(((0.5, 3.0, 2.2, 5.8, 1.15), (1.8, 4.6, 2.9, 5.3, 1.0),
                                               (4.0, 5.7, 2.6, 4.9, 0.9), (5.2, 7.6, 3.4, 5.4, 0.84),
                                               (7.0, 8.3, 3.0, 4.8, 0.7), (7.8, 9.9, 3.9, 5.25, 0.62),
                                               (9.6, 10.7, 3.6, 4.75, 0.5), (10.4, 12.1, 4.2, 5.0, 0.42),
                                               (11.8, 14.2, 4.0, 4.9, 0.44), (13.9, 15.1, 4.25, 5.1, 0.4),
                                               (14.9, 17.6, 4.05, 4.8, 0.38), (17.3, 18.4, 4.3, 4.95, 0.36),
                                               (18.2, 20.6, 4.15, 4.75, 0.34), (20.9, 22.0, 4.35, 4.85, 0.33),
                                               (0.5, 2.0, 10.5, 11.8, 0.7), (1.6, 2.7, 10.9, 11.6, 0.5),
                                               (5.5, 7.4, 11.0, 11.65, 0.45), (11.2, 12.4, 11.05, 11.6, 0.4),
                                               (16.0, 17.8, 11.1, 11.55, 0.36))):
        m.add((8 - hx, y0, z0), (8 + hx, y1, z1), ice, name=f"ice_lump{k}")
    # tilted chunks break the box outline of the crust
    seg(m, (3.0, 0.9), (2.1, 3.7), 1.7, ice, xt=2.1, over=0.0, name="ice_chunk0")
    seg(m, (4.3, 5.9), (3.1, 7.3), 1.1, ice, xt=1.5, over=0.0, name="ice_chunk1")
    seg(m, (4.4, 15.6), (3.7, 17.0), 0.7, ice, xt=0.9, over=0.0, name="ice_chunk2")
    # two blunt shards pushing out of the crust (out and up), one small one in the other edge's rime; the crystals
    # carry a faint glow so the iced edge still reads at night
    for k, (a, b, th, xt) in enumerate((((3.1, 2.4), (0.9, 4.6), 1.4, 1.3), ((3.6, 6.6), (2.5, 9.0), 0.9, 0.9),
                                        ((11.4, 1.3), (12.4, 2.4), 0.7, 0.7))):
        seg(m, a, b, th, gem(ICE, "holy.2"), xt=xt, over=0.1, name=f"shard{k}", emission=6)
        tip = (b[0] + (b[0] - a[0]) * 0.18, b[1] + (b[1] - a[1]) * 0.18)
        seg(m, b, tip, th * 0.45, flat("frost.2"), xt=xt * 0.55, over=0.1, name=f"shard{k}_tip", emission=6)

    # snow crust on the crossguard: soft mounds on top of the bar, bulging past both faces, deepest over the iced
    # quillon and thinning toward the other end
    def snow(t):
        if t.d == "up":
            return "holy.2"
        if t.d == "down":
            return "frost.1"
        return "frost.2" if t.r >= t.h - 1 else "physical.2"
    for k, (y0, y1, z0, z1, x0, x1) in enumerate(((0.0, 0.9, 1.2, 4.3, 6.8, 9.2), (0.0, 1.3, 2.0, 3.6, 7.0, 9.0),
                                                   (0.0, 0.6, 4.2, 6.5, 6.95, 9.05), (0.5, 0.95, 6.4, 7.4, 6.85, 9.15),
                                                   (0.0, 0.42, 9.5, 11.1, 7.1, 8.9), (0.0, 0.25, 11.0, 12.6, 7.2, 8.8))):
        m.add((x0, y0, z0), (x1, y1, z1), snow, name=f"snow{k}")
    m.hold = (8.0, -4.0, 8.0)
    return m, "Frozen Vow (legendary greatsword): snowfield-frozen cold steel, ice crust on one edge, frost from the guard, snow on the guard"


@design("bellsplitter")
def bellsplitter():
    """Bellsplitter: a cleaver forged from a shard of the broken bell. The bronze blade widens toward a broken,
    stepped end; its back is the bell's thick gold-rolled lip, two pairs of the bell's incised rings cross the
    flat, a white-gold crack runs down from the break. Black iron guard with gold rivets, clapper pommel."""
    m = HModel("bellsplitter")
    BI = metal(BLACKIRON, 2)
    # pommel: bell clapper - stem + ball
    m.add((7.5, -12.0, 7.5), (8.5, -10.5, 8.5), metal(BRONZE, 2), name="clapper_stem")
    m.add((6.9, -14.5, 6.9), (9.1, -12.0, 9.1), metal(BELLBRONZE, 3), name="clapper_ball")
    m.add((7.2, -15.25, 7.2), (8.8, -14.5, 8.8), metal(BELLBRONZE, 2), name="clapper_cap")
    # grip: dark leather, black iron ferrules
    m.add((7.15, -10.5, 7.15), (8.85, -2.0, 8.85), wrap(DARKLEATHER, 2, pitch=1.25, lean=0.6), name="grip")
    ring(m, -10.75, -10.25, 1.1, BI, name="ferrule_low")
    ring(m, -6.25, -5.6, 1.05, BI, name="grip_ring")
    # guard: heavy black iron bar, squared lugs, gold rivets on both faces
    m.add((6.6, -2.0, 4.0), (9.4, 0.5, 12.5), BI, name="guard")
    m.add((6.9, 0.5, 4.75), (9.1, 1.25, 11.5), BI, name="guard_top")
    for zz in (5.0, 8.25, 11.5):
        for x0, x1 in ((9.4, 9.7), (6.3, 6.6)):
            m.add((x0, -1.15, zz - 0.4), (x1, -0.35, zz + 0.4), metal(GOLD, 3), name=f"rivet_{zz:g}_{x0:g}")
    # blade: bronze slab widening upward in steps; back (+Z) = gold-rolled bell lip; broken stepped top
    CRACK_PTS = [(9.5, 27.0), (8.2, 24.5), (9.4, 22.0), (7.6, 19.0), (8.6, 16.5), (7.2, 14.0)]

    def crack(t):
        for (za, ya), (zb, yb) in zip(CRACK_PTS, CRACK_PTS[1:]):
            if yb <= t.y <= ya:
                k = (t.y - yb) / (ya - yb)
                zc = zb + (za - zb) * k
                if abs(t.z - zc) < 0.3:
                    return "holy.2"
                if abs(t.z - zc) < 0.55:
                    return "holy.0"
        return None

    def rings(t):
        # incised bell rings: dark groove with verdigris pooled in it, a lit lower rim
        for y in (7.0, 8.0, 18.0, 19.0):
            if abs(t.y - y) < 0.26:
                return "set.0" if abs(t.z - 8.0) < 2.0 else "set.1"
            if abs(t.y - (y + 0.5)) < 0.26:
                return "bronze.3"
        return None

    def gleam(t):
        # polished-metal reflection: two diagonal sheen bands across the flat (reads as metal, not wood)
        for c in (10.5, 22.0):
            u = t.y + (t.z - 8.0) * 0.9 - c
            if abs(u) < 0.3:
                return "gold.4"
            if abs(u) < 1.1:
                return "bronze.3"
        return None

    def bronze_face(t):
        c = crack(t) or rings(t)
        if c:
            return c
        if 4.0 < t.z <= 11.5:
            g = gleam(t)
            if g:
                return g
        if t.z > 11.5:
            return "bronze.1"          # shadow line under the rolled lip
        if t.z < zl_at(t.y) + 0.5:
            return "bronze.3"          # honed edge catches the light
        return "bronze.2"
    def zl_at(y):
        for ya, yb, zl in steps:
            if ya <= y < yb:
                return zl
        return 3.5
    steps = [(1.25, 6.0, 5.5), (6.0, 11.0, 5.0), (11.0, 16.0, 4.5), (16.0, 21.0, 4.0), (21.0, 25.0, 3.5)]
    z_back = 12.0
    for i, (ya, yb, zl) in enumerate(steps):
        m.add((7.65, ya, zl), (8.35, yb, z_back), broad(bronze_face, up="bronze.3", down="bronze.1", ns="bronze.3"),
              name=f"slab{i}")
        m.add((7.85, ya, zl - 0.5), (8.15, yb, zl), flat("bronze.3"), name=f"honed{i}")   # thin honed edge
    # broken end: three stepped teeth of different heights
    for z0, z1, top in ((3.5, 6.5, 26.0), (6.5, 9.5, 27.5), (9.5, 12.0, 25.75)):
        m.add((7.65, 25.0, z0), (8.35, top, z1), broad(bronze_face, up="bronze.3", down="bronze.1", ns="bronze.2"),
              name=f"tooth{z0:g}")
    # rolled bell lip on the back: thick gold bar along the whole back, rounded by a narrower cap
    m.add((7.1, 1.25, 12.0), (8.9, 25.75, 13.4), metal(GOLD, 3), name="lip")
    m.add((7.35, 1.25, 13.4), (8.65, 25.75, 13.9), metal(GOLD, 2), name="lip_round")
    m.hold = (8.0, -4.0, 8.0)
    return m, "Bellsplitter (legendary greatsword): bell-bronze cleaver, gold-rolled lip back, white-gold crack"


# ======================================================================================== BOWS
_A = (math.sqrt(0.5), math.sqrt(0.5))      # +s  toward the upper-right tip
_B = (-math.sqrt(0.5), math.sqrt(0.5))     # +n  toward the bulge (arrow tip side)
_C = (7.55, 7.95)                           # string centre at rest (vanilla bow layout)


def bp(s, n):
    return (_C[0] + s * _A[0] + n * _B[0], _C[1] + s * _A[1] + n * _B[1])


DRAW = {None: 0.0, 0: 2.6, 1: 3.8, 2: 5.0}
FLEX = {None: 0.0, 0: 0.5, 1: 0.8, 2: 1.1}


def limb_chain(m, pts, th0, th1, mat, zt, name, skip_root=2, step=1.3, emission=0):
    cl = catmull(pts, step=step)
    n = max(1, len(cl) - 2)
    for i, (a, b) in enumerate(zip(cl, cl[1:])):
        if i < skip_root:
            continue
        th = th0 + (th1 - th0) * i / n
        seg_xy(m, bp(*a), bp(*b), th, mat, z=8.0, zt=zt, over=0.3, name=f"{name}{i}", emission=emission)
    return cl


def string_and_arrow(m, tip_up, tip_lo, pull, string_mat, shaft="wood.2", head=None, fletch="parch.4",
                     fletch2=None):
    """String nock to nock (pulled back to the nock point while drawing) + the nocked arrow."""
    draw = DRAW[pull]
    up, lo = bp(*tip_up), bp(*tip_lo)
    tip_n = tip_up[1]
    if pull is None:
        mid = ((up[0] + lo[0]) / 2, (up[1] + lo[1]) / 2)
    else:
        mid = bp(0.0, tip_n - 0.6 - draw * 1.6)
    seg_xy(m, up, mid, 0.3, string_mat, z=8.0, zt=0.3, over=0.1, name="string_up")
    seg_xy(m, mid, lo, 0.3, string_mat, z=8.0, zt=0.3, over=0.1, name="string_low")
    if pull is None:
        return
    nb = tip_n - 0.6 - draw * 1.6
    a0, a1 = bp(0.0, nb), bp(0.0, 9.6)
    seg_xy(m, a0, a1, 0.4, flat(shaft), z=8.0, zt=0.4, over=0.0, name="arrow")
    hx, hy = bp(0.0, 10.2)
    m.add((hx - 0.6, hy - 0.6, 7.7), (hx + 0.6, hy + 0.6, 8.3), head or flat("steel.3"), rot=("z", 45, (hx, hy, 8.0)),
          name="arrow_head")
    f0, f1 = bp(0.0, nb + 0.3), bp(0.0, nb + 2.0)
    seg_xy(m, f0, f1, 1.0, flat(fletch), z=8.0, zt=0.2, over=0.0, name="fletch")
    if fletch2:
        seg_xy(m, f0, f1, 0.2, flat(fletch2), z=8.0, zt=1.0, over=0.0, name="fletch_cross")


def bow_variants(ident, fn, comment):
    DESIGNS[ident] = lambda: (fn(None), comment)
    for p in (0, 1, 2):
        DESIGNS[f"{ident}_pulling_{p}"] = (lambda p=p: (fn(p), f"{comment} - draw state {p}"))


def whisper_of_wind(pull=None):
    """Whisper of Wind: an ivory flute-bow. Round ivory limbs pierced along their length by gold-ringed
    finger holes (the wind plays it as it flies), gold caps at the riser, each tip ends in a gold gust-curl
    holding a white feather, and a green ribbon tied under the grip streams back in the wind."""
    ident = "whisper_of_wind" if pull is None else f"whisper_of_wind_pulling_{pull}"
    m = HModel(ident)
    fl = FLEX[pull]
    def limb(sg):
        pts = [(0.0, 5.0), (2.8, 4.9), (5.8, 4.3), (8.6, 3.1 - fl * 0.6), (10.8, 1.9 - fl), (12.0, 1.6 - fl)]
        return [(sg * s * (1 - fl * 0.02), n) for s, n in pts]
    for sg, nm in ((1, "up"), (-1, "low")):
        cl = limb_chain(m, limb(sg), 1.5, 1.05, metal(IVORY, 2), 1.5, f"limb_{nm}")
        # gold-ringed flute holes on both broad faces, three per limb
        for k in (4, 6):
            if k >= len(cl):
                continue
            hx, hy = bp(*cl[k])
            def hole(t):
                if t.d in ("north", "south"):
                    return "ink.1" if (t.c == 1 and t.r == 1) else ("gold.4" if t.c + t.r < 2 else "gold.2")
                return "gold.3"
            m.add((hx - 0.75, hy - 0.75, 7.2), (hx + 0.75, hy + 0.75, 8.8), hole, name=f"hole_{nm}{k}")
        # gust curl: gold hook curling back toward the string side, feather held in it
        s_end, n_end = cl[-1]
        curl = [(s_end, n_end), (s_end + sg * 0.9, n_end - 0.2), (s_end + sg * 1.5, n_end + 0.6),
                (s_end + sg * 1.1, n_end + 1.4)]
        for i, (a, b) in enumerate(zip(curl, curl[1:])):
            seg_xy(m, bp(*a), bp(*b), 0.75 - 0.1 * i, metal(GOLD, 3), z=8.0, zt=1.0, over=0.2, name=f"curl_{nm}{i}")
        fx, fy = bp(s_end + sg * 1.1, n_end + 1.4)
        fdir = bp(s_end + sg * 2.4, n_end + 3.4)
        def vane(t):
            if t.d not in ("north", "south"):
                return "parch.4"
            return "holy.2" if t.c < t.w // 2 else "parch.5"
        seg_xy(m, (fx, fy), fdir, 1.6, vane, z=8.0, zt=0.2, over=0.0, name=f"feather_{nm}")
        seg_xy(m, (fx, fy), fdir, 0.3, flat("parch.3"), z=8.0, zt=0.35, over=0.1, name=f"quill_{nm}")
    # riser: ivory core, gold caps at both ends, cream cord grip
    seg_xy(m, bp(-3.0, 5.0), bp(3.0, 5.0), 2.0, metal(IVORY, 3), z=8.0, zt=1.7, over=0.0, name="riser")
    seg_xy(m, bp(-1.5, 5.2), bp(1.3, 5.2), 2.05, wrap(SAND, 2, pitch=0.75, lean=0.0, axis="x"), z=8.0, zt=1.9,
           over=0.0, name="grip")
    for sv in (-3.2, 3.2):
        seg_xy(m, bp(sv - 0.4, 5.0), bp(sv + 0.4, 5.0), 2.3, metal(GOLD, 3), z=8.0, zt=1.95, over=0.0,
               name=f"cap{sv:g}")
    # green ribbon: knot under the grip, one long swallowtail streaming down along the lower limb
    kx, ky = bp(-1.7, 4.0)
    m.add((kx - 0.55, ky - 0.55, 6.9), (kx + 0.55, ky + 0.55, 9.1), tone(GREEN, 2), rot=("z", 45, (kx, ky, 8.0)), name="knot")
    tail = [(-1.7, 4.0), (-2.5, 2.9), (-2.7, 1.7), (-3.4, 0.6), (-3.7, -0.4)]
    RIB = by_face(tone(GREEN, 1), north=lambda t: clamp(GREEN, 2 if t.r < t.h - 1 else 1),
                  south=lambda t: clamp(GREEN, 2 if t.r < t.h - 1 else 1))
    for i, (a, b) in enumerate(zip(tail, tail[1:])):
        seg_xy(m, bp(*a), bp(*b), 1.0 - 0.06 * i, RIB, z=8.0 + (0.25 if i % 2 else -0.25), zt=0.2, over=0.15,
               name=f"ribbon{i}")
    end = tail[-1]
    for k, dn in enumerate((0.45, -0.45)):        # swallowtail fork
        seg_xy(m, bp(*end), bp(end[0] - 0.9, end[1] + dn), 0.45, tone(GREEN, 1), z=8.0, zt=0.2, over=0.1,
               name=f"ribbon_fork{k}")
    tip_up = limb(1)[-1]
    tip_lo = limb(-1)[-1]
    string_and_arrow(m, tip_up, tip_lo, pull, flat("holy.2"), shaft="wood.3", head=flat("steel.3"),
                     fletch="holy.2", fletch2="uncommon.2")
    m.hold = (4.0, 11.5, 8.0)
    return m


bow_variants("whisper_of_wind", whisper_of_wind,
             "Whisper of Wind (legendary bow): ivory flute limbs with gold-ringed holes, gust-curl tips, feathers, green ribbon")


def glass_tear(pull=None):
    """Glass Tear: a bow of fulgurite - sand fused to glass by lightning. Knobbly pale-glass limbs with a forked
    lightning vein glowing inside, a sand-wrapped sleeve at the grip, tips that split into two crystal prongs,
    and a single glass tear hanging on a gold chain from the grip."""
    ident = "glass_tear" if pull is None else f"glass_tear_pulling_{pull}"
    m = HModel(ident)
    fl = FLEX[pull]
    def limb(sg):
        pts = [(0.0, 5.0), (2.6, 4.8), (5.4, 4.1), (8.2, 3.0 - fl * 0.6), (10.4, 2.0 - fl), (11.8, 1.8 - fl)]
        return [(sg * s * (1 - fl * 0.02), n) for s, n in pts]
    GLASS = metal(FULGURITE, 2)
    for sg, nm in ((1, "up"), (-1, "low")):
        cl = catmull(limb(sg), step=1.1)
        for i, (a, b) in enumerate(zip(cl, cl[1:])):
            if i < 2:
                continue
            th = (1.7 if i % 2 else 1.35) - 0.04 * i          # knobbly fused glass: thick / thin beads
            seg_xy(m, bp(*a), bp(*b), th, GLASS, z=8.0, zt=1.4, over=0.25, name=f"limb_{nm}{i}")
            # lightning vein just proud of both broad faces, offset across the limb in a zig-zag
            off = 0.3 * (1 if i % 2 else -1)
            va, vb = bp(a[0], a[1] + off), bp(b[0], b[1] - off)
            seg_xy(m, va, vb, 0.3, flat("lightning.1"), z=8.0, zt=1.52, over=0.08, name=f"vein_{nm}{i}", emission=10)
        # fork of the vein near the riser
        fa = cl[3]
        seg_xy(m, bp(*fa), bp(fa[0] + sg * 1.2, fa[1] - 1.0), 0.3, flat("lightning.2"), z=8.0, zt=1.52, over=0.05,
               name=f"fork_{nm}", emission=10)
        # two-pronged crystal tip
        s_end, n_end = cl[-1]
        for k, (ds, dn) in enumerate(((1.5, 0.7), (1.2, -0.9))):
            seg_xy(m, bp(s_end, n_end), bp(s_end + sg * ds, n_end + dn), 0.7, gem(FULGURITE, "holy.2"), z=8.0,
                   zt=0.9, over=0.15, name=f"prong_{nm}{k}")
    # sand sleeve at the grip, bronze collars
    seg_xy(m, bp(-2.8, 5.0), bp(2.8, 5.0), 2.15, wrap(SAND, 2, pitch=0.6, lean=0.4, axis="x"), z=8.0, zt=1.8, over=0.0,
           name="sleeve")
    for sv in (-3.0, 3.0):
        seg_xy(m, bp(sv - 0.3, 5.0), bp(sv + 0.3, 5.0), 2.4, metal(BRONZE, 2), z=8.0, zt=1.95, over=0.0, name=f"collar{sv:g}")
    # gold chain from under the grip + the tear (narrow top, round belly)
    links = [(-0.4, 3.8), (-0.6, 3.1), (-0.8, 2.4)]
    for i, (s, n) in enumerate(links):
        x, y = bp(s, n)
        m.add((x - 0.3, y - 0.3, 7.6), (x + 0.3, y + 0.3, 8.4), metal(GOLD, 3), name=f"chain{i}")
    tx, ty = bp(-1.0, 1.4)
    m.add((tx - 0.4, ty + 0.2, 7.6), (tx + 0.4, ty + 0.8, 8.4), gem(ICE, "holy.2"), name="tear_top", emission=6)
    m.add((tx - 0.8, ty - 0.8, 7.2), (tx + 0.8, ty + 0.2, 8.8), gem(["mp.1", "frost.0", "frost.1", "frost.2"], "holy.2"),
          name="tear_belly", emission=6)
    m.add((tx - 0.5, ty - 1.2, 7.5), (tx + 0.5, ty - 0.8, 8.5), gem(["mp.1", "frost.0", "frost.1"]), name="tear_base",
          emission=6)
    string_and_arrow(m, limb(1)[-1], limb(-1)[-1], pull, flat("frost.2"), shaft="parch.3",
                     head=gem(FULGURITE, "holy.2"), fletch="frost.1")
    m.hold = (4.0, 11.5, 8.0)
    return m


bow_variants("glass_tear", glass_tear,
             "Glass Tear (legendary bow): fulgurite glass limbs with a forked lightning vein, crystal prongs, hanging tear")


def silent_volley(pull=None):
    """Silent Volley: the Silent Order's matte black longbow. Long lacquered limbs inlaid with a violet line,
    a steel-banded grip, two sealed-eye plates (gold lids shut over violet lashes) on the limbs near the riser,
    and steel blade tips that make the bow a weapon even unstrung. Draws a violet-fletched arrow."""
    ident = "silent_volley" if pull is None else f"silent_volley_pulling_{pull}"
    m = HModel(ident)
    fl = FLEX[pull]
    def limb(sg):
        pts = [(0.0, 5.0), (3.0, 4.95), (6.2, 4.4), (9.2, 3.2 - fl * 0.6), (11.6, 1.9 - fl), (12.6, 1.5 - fl)]
        return [(sg * s * (1 - fl * 0.02), n) for s, n in pts]
    LAQ = metal(LACQUER, 3)
    for sg, nm in ((1, "up"), (-1, "low")):
        cl = limb_chain(m, limb(sg), 1.4, 0.95, LAQ, 1.3, f"limb_{nm}")
        # violet inlay line proud of both broad faces along the limb
        for i, (a, b) in enumerate(zip(cl, cl[1:])):
            if i < 3 or i >= len(cl) - 2:
                continue
            seg_xy(m, bp(*a), bp(*b), 0.3, flat("vio.3"), z=8.0, zt=1.42, over=0.05, name=f"inlay_{nm}{i}", emission=4)
        # steel blade tip: a flat leaf blade continuing the limb, sharp diamond point
        s_end, n_end = cl[-1]
        s_prev, n_prev = cl[-2]
        ds, dn = s_end - s_prev, n_end - n_prev
        L = math.hypot(ds, dn) or 1.0
        ds, dn = ds / L, dn / L
        seg_xy(m, bp(s_end, n_end), bp(s_end + ds * 2.0, n_end + dn * 2.0), 1.0, metal(BRIGHT, 2), z=8.0, zt=0.5,
               over=0.1, name=f"blade_{nm}")
        px, py = bp(s_end + ds * 2.2, n_end + dn * 2.2)
        m.add((px - 0.5, py - 0.5, 7.8), (px + 0.5, py + 0.5, 8.2), flat("physical.2"), rot=("z", 45, (px, py, 8.0)),
              name=f"point_{nm}")
        seg_xy(m, bp(s_end - ds * 0.3, n_end - dn * 0.3), bp(s_end + ds * 0.3, n_end + dn * 0.3), 1.6, metal(STEEL, 2),
               z=8.0, zt=1.5, over=0.0, name=f"socket_{nm}")
        # sealed eye plate on the limb near the riser: gold lid arc over violet lashes on lacquer
        es, en = cl[3]
        ex, ey = bp(es, en)
        def eye(t):
            if t.d not in ("north", "south"):
                return "gold.2"
            u, v = t.c, t.r          # 6 x 4 texels
            if v == 0 or v == t.h - 1 or u == 0 or u == t.w - 1:
                return "gold.3"
            if v == 1:
                return "gold.5" if 1 <= u <= t.w - 2 else "gold.3"
            return "vio.3" if u % 2 == 1 else "ink.1"
        ang = math.degrees(math.atan2(*(bp(*cl[4])[i] - bp(*cl[2])[i] for i in (1, 0))))
        ang = max(-45.0, min(45.0, ang if abs(ang) <= 90 else ang - 180 * (1 if ang > 0 else -1)))
        m.add((ex - 1.75, ey - 1.0, 7.2), (ex + 1.75, ey + 1.0, 8.8), eye, rot=("z", round(ang, 2), (ex, ey, 8.0)),
              name=f"seal_{nm}")
    # riser + steel-banded grip
    seg_xy(m, bp(-3.2, 5.0), bp(3.2, 5.0), 2.0, metal(LACQUER, 3), z=8.0, zt=1.6, over=0.0, name="riser")
    seg_xy(m, bp(-1.6, 5.2), bp(1.4, 5.2), 2.1, wrap(["ink.1", "ink.2", "ink.3", "ink.4"], 2, pitch=0.7, lean=0.0,
                                                     axis="x"), z=8.0, zt=1.8, over=0.0, name="grip")
    for sv in (-1.9, -0.2, 1.6):
        seg_xy(m, bp(sv - 0.2, 5.2), bp(sv + 0.2, 5.2), 2.3, metal(STEEL, 2), z=8.0, zt=1.95, over=0.0, name=f"band{sv:g}")
    string_and_arrow(m, limb(1)[-1], limb(-1)[-1], pull, flat("vio.2"), shaft="ink.4", head=metal(BRIGHT, 2),
                     fletch="vio.3", fletch2="vio.2")
    m.hold = (4.0, 11.5, 8.0)
    return m


bow_variants("silent_volley", silent_volley,
             "Silent Volley (legendary bow): matte black lacquer, violet inlay, sealed-eye plates, steel blade tips")


# ======================================================================================== output
SCALE = 10
VIEWS = (("profile", (0, 90, 0)), ("back", (0, -90, 0)), ("3/4", (25, 55, 0)), ("3/4 back", (25, -125, 0)),
         ("edge", (0, 0, 0)), ("top", (80, 90, 0)))
BOW_VIEWS = (("front", (0, 0, 0)), ("back", (0, 180, 0)), ("3/4", (20, 35, 0)), ("3/4 low", (-20, -35, 0)),
             ("side", (0, 90, 0)), ("top", (80, 0, 0)))


def sheet(models, pal, bow):
    from PIL import Image, ImageDraw
    wb_model.SHADE.update({"east": 0.92, "west": 0.92, "north": 0.92, "south": 0.92, "up": 1.0, "down": 0.55})
    rows = []
    for m in models:
        tiles = []
        for n, v in (BOW_VIEWS if bow else VIEWS):
            t = wb_model.render(m, pal, view=v, scale=SCALE)
            ImageDraw.Draw(t).text((4, 2), f"{m.ident.split('_pulling')[-1] if '_pulling' in m.ident else ''} {n}",
                                   fill=(200, 190, 170, 255))
            tiles.append(t)
        rows.append(tiles)
    W = max(sum(t.width for t in r) + 8 * (len(r) + 1) for r in rows)
    H = sum(max(t.height for t in r) + 8 for r in rows) + 8
    out = Image.new("RGBA", (W, H), (20, 18, 22, 255))
    y = 8
    for r in rows:
        x = 8
        for t in r:
            out.paste(t, (x, y))
            x += t.width + 8
        y += max(t.height for t in r) + 8
    return out


def write(ident, pal, preview_only=False):
    m, comment = DESIGNS[ident]()
    bow = ident in ("whisper_of_wind", "glass_tear", "silent_volley")
    states = []
    if bow:
        m.display = HDISP.bow_display(m.hold)
        for k in range(3):
            sm, _ = DESIGNS[f"{ident}_pulling_{k}"]()
            sm.display = HDISP.bow_display(sm.hold)
            states.append(sm)
        m.share_atlas(states, pal)
    else:
        m.display = HDISP.display_for("greatsword", m.hold, HDISP.grip_top_of(m))
        m.build(pal)
    PREVIEW.mkdir(parents=True, exist_ok=True)
    sheet([m] + ([states[2]] if bow else []), pal, bow).save(PREVIEW / f"{ident}.png")
    lo, hi = m.bounds()
    print(f"{ident}: {len(m.boxes)} boxes, atlas {m.size}, bounds {[round(v, 2) for v in lo]} .. {[round(v, 2) for v in hi]}")
    if preview_only:
        return
    MODEL_DIR.mkdir(parents=True, exist_ok=True)
    for mm in [m] + states:
        (MODEL_DIR / f"{mm.ident}.json").write_text(
            json.dumps(mm.to_json(f"resona:item/weapon/{ident}_3d", CREDIT), indent=1) + "\n", encoding="utf-8")
    text = m.sprite_text(comment).replace("tools/pack/art/hero_weapons.py", "tools/pack/art/legendary_a.py")
    (SPRITES / "item" / "weapon" / f"{ident}_3d.yml").write_text(text, encoding="utf-8")


LEGENDARIES = ["first_toll", "frozen_vow", "bellsplitter", "whisper_of_wind", "glass_tear", "silent_volley"]


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("ids", nargs="*")
    ap.add_argument("--preview", action="store_true")
    a = ap.parse_args(argv)
    pal = load_palette()
    for ident in LEGENDARIES:
        if a.ids and ident not in a.ids:
            continue
        write(ident, pal, a.preview)


if __name__ == "__main__":
    main()
