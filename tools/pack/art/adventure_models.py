#!/usr/bin/env python3
"""Adventure display models adventure/* (docs/modules/diversity_world.md §10): world events, treasure and puzzles.

    python3 tools/pack/art/adventure_models.py              # write models, atlases, items/adventure_models.yml, previews
    python3 tools/pack/art/adventure_models.py --preview    # previews only
    python3 tools/pack/art/adventure_models.py caravan_cart # only these
    python3 tools/pack/art/adventure_models.py --sheet      # resourcepack/build/previews/diversity_world.png

Outputs
    resourcepack/models/adventure/<name>.json          Blockbench Java JSON
    resourcepack/sprites/item/adventure_models/<name>.yml  atlases
    resourcepack/items/adventure_models.yml            item declarations (ids adventure/<name>)
    resourcepack/build/previews/adventure/model_<name>.png

How the plugin shows them (gg.resona.adventure.fx.Displays.item): ItemDisplay, context FIXED, the model point
(8, 8, 8) on the entity, uniform scale from the Java call. Every model below is drawn at 16 texels per block in the
world (model units x display scale), and its ground line is placed from the Java offset:
    ground model y = 8 - offset * 16 / scale
    shard_fall    offset 1.65  scale 1.2  -> ground -14     shard_node  0.55 1.1 -> ground 0
    rift_tear     offset 2.4   scale 1.6  -> ground -16     (Billboard.VERTICAL: south face to the camera)
    caravan_cart  offset 1.5   scale 1.0  -> ground -16     (entity yaw = heading; the renderer turns the model
                                                             180 degrees, so the shafts point model north -Z)
    treasure_chest 0.45 0.95 -> ground 0.4   puzzle_bell 1.55 -> pivot (8,8,8), bell hangs below
    puzzle_bell_frame 0.5 -> ground 0         listening_stone / beam_emitter / beam_blocker 0.6 -> ground -1.6
    rune_plate_N  0.04 -> ground 7.36         clue_tablet / beam_target 0.7 -> ground -3.2
    beam_mirror   0.75 -> ground -4 (mirror centre at the beam height, model y 8; the plane runs along model X)
    beam_emitter  lens on model -X (world +X at yaw 0 after the renderer's 180 degree turn), centre y 10.4
    light_beam    0..16 cube, stretched by the plugin to (0.18, 0.18, length)
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from wb_common import ROOT, SPRITES, load_palette  # noqa: E402
from wb_model import Model, render, write_model  # noqa: E402
from skill_fx import bands, canvas, decal, disc_painter, disp, faces, oct_prism, oct_ring_y, solid  # noqa: E402

MODEL_DIR = ROOT / "resourcepack" / "models" / "adventure"
TEX_DIR = "item/adventure_models"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "adventure"
SIDES = ("north", "east", "south", "west")


# ---------------------------------------------------------------------------- painters
def h32(*a):
    """Small deterministic hash -> 0..1."""
    x = 2166136261
    for v in a:
        x = ((x ^ (int(v) & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    x ^= x >> 13
    x = (x * 1274126177) & 0xFFFFFFFF
    return (x & 0xFFFF) / 65535.0


def speck(base, spots, rate=0.18, seed=0, top=None, bottom=None):
    """Stone / soil: base colour with scattered spot colours; optional lit top row and dark bottom row."""
    def f(w, h):
        g = []
        for y in range(h):
            row = []
            for x in range(w):
                c = base
                r = h32(x, y, seed, w * 31 + h)
                if r < rate:
                    c = spots[int(r / rate * len(spots)) % len(spots)]
                if top and y == 0 and h >= 3:
                    c = top
                if bottom and y == h - 1 and h >= 3:
                    c = bottom
                row.append(c)
            g.append(row)
        return g
    return f


def sides_of(p, **kw):
    d = {k: p for k in SIDES}
    d.update(kw)
    return d


def planks(cols, plank=4, vertical=False, seed=0, nail=None):
    """Wood boards: alternating tones per board, dark seams, scattered grain."""
    def f(w, h):
        g = []
        for y in range(h):
            row = []
            for x in range(w):
                u, v = (x, y) if vertical else (y, x)
                b = u // plank
                c = cols[1] if b % 2 else cols[2]
                if u % plank == plank - 1:
                    c = cols[0]
                elif h32(v // 3, b, seed) < 0.22 and (v % 3 == 0):
                    c = cols[0] if h32(v, b) < 0.4 else cols[1]
                if nail and u % plank == 1 and v % 8 == 2:
                    c = nail
                row.append(c)
            g.append(row)
        return g
    return f


def crystal(light, mid, dark, sparkle, base=None, base_rows=2):
    """Crystal facet: lit left edge, dark right edge, a bright vertical streak, sparkles; tinted base rows."""
    def f(w, h):
        g = []
        for y in range(h):
            row = []
            for x in range(w):
                c = mid
                if x == 0:
                    c = light
                elif x == w - 1 and w > 2:
                    c = dark
                elif w >= 4 and x == 1 and (y + x) % 5 != 0:
                    c = light
                if h32(x, y, w, 7) < 0.05:
                    c = sparkle
                if base and y >= h - base_rows:
                    c = base[0] if x == w - 1 else base[1]
                row.append(c)
            g.append(row)
        return g
    return f


# ---------------------------------------------------------------------------- shared bits
def shard(m, x, y0, z, w, hgt, axis, ang, cols, name, em=12):
    """Square crystal shard with a two-step tip, all turned about its own foot."""
    rot = (axis, ang, (x, y0, z)) if ang else None
    side = crystal(*cols)
    top = solid(cols[0])
    m.add((x - w / 2, y0, z - w / 2), (x + w / 2, y0 + hgt, z + w / 2), None, rot=rot,
          faces=sides_of(side, up=top, down="skip"), emission=em, name=name)
    t = w * 0.62
    m.add((x - t / 2, y0 + hgt, z - t / 2), (x + t / 2, y0 + hgt + w * 0.7, z + t / 2), None, rot=rot,
          faces=sides_of(solid(cols[1]), up=solid(cols[0]), down="skip"), emission=em, name=name + "_tip")
    q = w * 0.26
    m.add((x - q / 2, y0 + hgt + w * 0.7, z - q / 2), (x + q / 2, y0 + hgt + w * 1.15, z + q / 2), None, rot=rot,
          faces=sides_of(solid(cols[0]), up=solid(cols[3]), down="skip"), emission=em, name=name + "_pt")


def rock(m, f, t, seed, ramp=("ash.1", "ash.2", "ash.3"), rot=None, moss=None, name="rock"):
    side = speck(ramp[1], [ramp[0], ramp[2]], 0.2, seed, top=ramp[2], bottom=ramp[0])
    up = speck(ramp[2], [ramp[1]] + ([moss] if moss else []), 0.3, seed + 1)
    m.add(f, t, None, rot=rot, faces=sides_of(side, up=up, down=solid(ramp[0])), name=name)


GEM_CYAN = ("cyan.5", "cyan.4", "cyan.2", "holy.2", ("vio.2", "vio.3"))
GEM_CYAN2 = ("cyan.4", "cyan.3", "cyan.1", "cyan.5", ("vio.1", "vio.2"))


# ---------------------------------------------------------------------------- world events
def shard_fall():
    """Fallen resonance crystal: a tall octagonal spire with a sharp tip, side shards, rubble, scorched ground."""
    m = Model("shard_fall")
    G = -14.0

    def scorch(dx, dy, r, a):
        deg = (math.degrees(a) + 360) % 360
        k = int((deg + 22.5) // 45) % 8
        off = abs(deg - k * 45 if deg - k * 45 < 22.5 else deg - k * 45 - 360) if k == 0 else abs(deg - k * 45)
        wob = math.sin(r * 0.9 + k) * 2.2
        if r < 21 and abs(off + wob) < 2.4 * (1 - r / 26) and r > 3:
            return "cyan.4" if r < 12 else "cyan.3@200"
        if r < 7:
            return "ink.1"
        if r < 11:
            return "ash.0" if h32(dx, dy) > 0.25 else "ink.2"
        if r < 16:
            return ("ash.1@220" if h32(dx, dy, 3) > 0.45 else "ash.0@200") if h32(dx, dy, 9) < 0.85 - (r - 11) * 0.1 else None
        if r < 21 and h32(dx, dy, 5) < 0.12:
            return "ash.1@150"
        return None
    decal(m, 48, disc_painter(48, scorch), y=G + 0.15, name="scorch", emission=0)
    # rubble thrown up around the foot
    for i, (x, z, w, d, hh, ang) in enumerate(((-2, 3, 5, 4, 3, 22.5), (14, -3, 6, 4, 4, -22.5), (16, 13, 4, 5, 3, 22.5),
                                                (0, 15, 5, 3, 2, -22.5), (7, -6, 4, 3, 2, 0), (20, 6, 3, 3, 2, 22.5))):
        rock(m, (x, G, z), (x + w, G + hh, z + d), 40 + i, rot=("y", ang, (x + w / 2, G, z + d / 2)) if ang else None)
    # the spire: octagonal body + tapering tip
    body = crystal("cyan.5", "cyan.4", "cyan.2", "holy.2", ("vio.2", "vio.3"), 4)
    oct_prism(m, "y", (8, 8), 4.2, G + 0.5, 14, sides_of(body, up=solid("cyan.5"), down="skip"), "spire", emission=12)
    oct_prism(m, "y", (8, 8), 3.2, 14, 21, sides_of(crystal("cyan.5", "cyan.4", "cyan.3", "holy.2"),
              up=solid("cyan.5"), down="skip"), "spire2", emission=12)
    oct_prism(m, "y", (8, 8), 2.1, 21, 26, sides_of(crystal("holy.2", "cyan.5", "cyan.4", "holy.2"),
              up=solid("holy.2"), down="skip"), "spire3", emission=14)
    oct_prism(m, "y", (8, 8), 1.0, 26, 30, sides_of(solid("holy.2"), up=solid("holy.2"), down="skip"), "spire4",
              emission=15)
    m.add((7.6, 30, 7.6), (8.4, 32, 8.4), None, faces=sides_of(solid("holy.2"), up=solid("holy.2"), down="skip"),
          emission=15, name="point")
    # side shards leaning out
    shard(m, 2.5, G + 1, 6, 3.4, 9, "z", 30, GEM_CYAN, "s1")
    shard(m, 13.5, G + 1, 10, 3.0, 8, "z", -32, GEM_CYAN2, "s2")
    shard(m, 8, G + 1, 1.5, 2.8, 7, "x", -30, GEM_CYAN, "s3")
    shard(m, 9, G + 1, 14.5, 3.2, 10, "x", 28, GEM_CYAN2, "s4")
    shard(m, 1, G + 0.5, 13, 2.2, 4, "x", 35, ("vio.4", "vio.3", "vio.1", "vio.5"), "s5")
    shard(m, 15.5, G + 0.5, 2.5, 2.0, 4, "z", -35, ("vio.4", "vio.3", "vio.1", "vio.5"), "s6")
    # violet core veins
    m.add((7.2, G + 2, 3.7), (8.8, 10, 3.9), None, faces={"north": solid("vio.4")}, emission=15, name="vein")
    m.display = disp(gui_rot=(20, 30, 0), gui_scale=0.36, gui_tr=(0, 1, 0))
    return m, "Fallen resonance shard - tall cyan crystal spire with a white-hot tip, leaning side shards, rubble and a scorched, cracked crater."


def shard_node():
    """Small shard cluster on a rock (harvest node)."""
    m = Model("shard_node")
    rock(m, (3, 0, 4), (13, 3, 12), 3, name="base")
    rock(m, (1, 0, 9), (5, 2, 13), 4, rot=("y", 22.5, (3, 0, 11)), name="pebble")
    rock(m, (11, 0, 2), (14, 2, 5), 5, rot=("y", -22.5, (12.5, 0, 3.5)), name="pebble2")
    oct_prism(m, "y", (8, 8), 2.2, 2.5, 10, sides_of(crystal("cyan.5", "cyan.4", "cyan.2", "holy.2", ("vio.2", "vio.3")),
              up=solid("cyan.5"), down="skip"), "c", emission=12)
    oct_prism(m, "y", (8, 8), 1.4, 10, 12.5, sides_of(solid("cyan.5"), up=solid("holy.2"), down="skip"), "c2", emission=13)
    m.add((7.6, 12.5, 7.6), (8.4, 14, 8.4), None, faces=sides_of(solid("holy.2"), up=solid("holy.2"), down="skip"),
          emission=15, name="c3")
    shard(m, 5, 2.5, 7, 2.2, 4.5, "z", 28, GEM_CYAN2, "l")
    shard(m, 11, 2.5, 9, 2.0, 3.5, "z", -30, GEM_CYAN, "r")
    shard(m, 8, 2.5, 11, 1.6, 2.5, "x", 32, ("vio.4", "vio.3", "vio.1", "vio.5"), "b")
    m.display = disp(gui_rot=(25, 30, 0), gui_scale=0.9)
    return m, "Resonance shard node - small cyan crystal cluster growing from a grey rock."


def rift_tear():
    """A vertical tear in the air: black inside with stars, violet layers, white-hot jagged rim, flying stone."""
    m = Model("rift_tear")
    W, H = 24, 44
    cxs, hws = [], []
    for y in range(H):
        t = (y + 0.5) / H
        hw = 10.6 * math.sin(math.pi * t) ** 0.75
        hw += (h32(y // 2, 11) - 0.5) * 2.4 * min(1, hw / 4)
        cxs.append(11.5 + math.sin(t * 7.0) * 1.3)
        hws.append(max(0.0, hw))

    def tear(w, h):
        g = canvas_wh(w, h)
        for y in range(h):
            yy = h - 1 - y          # faces paint top row first; the shape is symmetric enough either way
            cx, hw = cxs[yy], hws[yy]
            for x in range(w):
                d = abs(x - cx)
                e = hw - d
                c = None
                if hw <= 0.4:
                    c = None
                elif e > 4.5:
                    r = h32(x, y, 77)
                    c = "ink.0"
                    if r < 0.035:
                        c = "vio.5"
                    elif r < 0.06:
                        c = "cyan.4"
                    elif (x + y * 2) % 11 == 0 and e > 6:
                        c = "vio.0"
                elif e > 2.6:
                    c = "vio.1"
                elif e > 1.4:
                    c = "vio.3"
                elif e > 0.4:
                    c = "vio.5"
                elif e > -0.6:
                    c = "holy.2"
                elif e > -2.2:
                    c = "vio.4@170"
                elif e > -3.6 and h32(x, y, 5) < 0.5:
                    c = "vio.3@90"
                g[y][x] = c
        # cracks running out of the rim
        for (y0, side, ln) in ((9, 1, 5), (16, -1, 6), (24, 1, 4), (31, -1, 5), (37, 1, 3)):
            yy = h - 1 - y0
            cx, hw = cxs[y0], hws[y0]
            for i in range(ln):
                x = int(round(cx + side * (hw + 1 + i)))
                y = yy - (i // 2) * side
                if 0 <= x < w and 0 <= y < h and g[y][x] is None:
                    g[y][x] = "vio.4@200" if i < ln - 1 else "vio.3@120"
        return g
    m.add((-4, -14, 7.75), (20, 30, 8.25), None, faces={"south": tear, "north": tear}, emission=15, shade=False,
          name="tear")
    # stones pulled into the air around it
    for i, (x, y, z, s, ang) in enumerate(((-5, -6, 6, 2.4, 22.5), (19, 2, 9, 2.0, -22.5), (-3, 14, 10, 1.6, 45),
                                           (20, 20, 6, 1.8, 22.5), (2, -12, 11, 1.4, -45), (15, -10, 5, 2.2, 0),
                                           (-6, 24, 8, 1.2, 22.5))):
        side = speck("ash.2", ["ash.1", "vio.3"], 0.25, 90 + i, top="ash.3")
        m.add((x, y, z), (x + s, y + s, z + s), None, rot=("z", ang, (x + s / 2, y + s / 2, z + s / 2)) if ang else None,
              faces=sides_of(side, up=solid("vio.4"), down=solid("ash.0")), emission=6, name=f"stone{i}")
    m.display = disp(gui_rot=(0, 0, 0), gui_scale=0.34, gui_tr=(0, 0, 0))
    return m, "Discord rift tear - jagged black slit with stars inside, violet layers, a white-hot rim and stones pulled into the air."


def canvas_wh(w, h):
    return [[None] * w for _ in range(h)]


def caravan_cart():
    """Covered merchant wagon, front (shafts) to model north -Z."""
    m = Model("caravan_cart")
    G = -16.0
    W = ("wood.0", "wood.1", "wood.2", "wood.3")

    def wheel(w, h):
        g = canvas_wh(w, h)
        c = (w - 1) / 2
        for y in range(h):
            for x in range(w):
                dx, dy = x - c, y - c
                r = math.hypot(dx, dy)
                a = (math.degrees(math.atan2(dy, dx)) + 360) % 45
                if r > 8.1:
                    continue
                if r > 7.0:
                    g[y][x] = "steel.1" if r > 7.6 else "steel.2"
                elif r > 5.6:
                    g[y][x] = "wood.1" if (int(math.degrees(math.atan2(dy, dx)) + 360) // 30) % 2 else "wood.2"
                elif r < 1.6:
                    g[y][x] = "steel.3" if r < 0.8 else "steel.1"
                elif r < 2.6:
                    g[y][x] = "wood.3"
                elif a < 7 or a > 38:
                    g[y][x] = "wood.2" if a < 3.5 or a > 41.5 else "wood.1"
        return g
    for wx in (-5.0, 19.0):
        for wz in (-6.0, 18.0):
            m.add((wx, G, wz - 8), (wx + 2, G + 16, wz + 8), None,
                  faces={"east": wheel, "west": wheel}, name="wheel")
            m.add((wx - 0.5 if wx < 0 else wx + 2, G + 7, wz - 1), (wx if wx < 0 else wx + 2.5, G + 9, wz + 1), None,
                  faces=sides_of(solid("steel.2"), up=solid("steel.3"), down=solid("steel.0")), name="hub")
    for wz in (-6.0, 18.0):
        m.add((-3, G + 7.3, wz - 0.7), (19, G + 8.7, wz + 0.7), None,
              faces=sides_of(solid("steel.1"), up=solid("steel.2"), down=solid("steel.0")), name="axle")
    # bed and boards
    m.add((-2, -6, -11), (18, -3, 27), None,
          faces=dict(sides_of(bands(["wood.2", "wood.1", "wood.0"])), up=planks(W, 4, vertical=True, seed=2),
                     down=solid("wood.0")), name="bed")
    sideboard = planks(W, 3, vertical=False, seed=3, nail="steel.2")
    m.add((-2.5, -3, -11), (-1, 5, 27), None, faces=dict(sides_of(sideboard), up=solid("wood.3"), down=solid("wood.0")),
          name="side_l")
    m.add((17, -3, -11), (18.5, 5, 27), None, faces=dict(sides_of(sideboard), up=solid("wood.3"), down=solid("wood.0")),
          name="side_r")
    m.add((-1, -3, 25.5), (17, 4, 27), None, faces=dict(sides_of(sideboard), up=solid("wood.3"), down=solid("wood.0")),
          name="tailboard")
    for z in (-11.2, 7.8, 26.8):
        for x0 in (-2.8, 18.2):
            m.add((x0, -6.5, z), (x0 + 0.6, 5.2, z + 1.4), None,
                  faces=sides_of(solid("steel.1"), up=solid("steel.2")), name="strap")
    # driver's bench and footboard at the front
    m.add((0, 1, -10), (16, 2.5, -6), None, faces=dict(sides_of(solid("wood.1")), up=planks(W, 4, seed=5)),
          name="bench")
    m.add((0, -3, -11), (16, 1, -10), None, faces=dict(sides_of(planks(W, 4, seed=6)), up=solid("wood.3")),
          name="front")
    # shafts
    for x in (2.0, 13.0):
        m.add((x, -6.5, -16), (x + 1.2, -5.3, -11), None, rot=("x", -12, (x, -6, -11)),
              faces=sides_of(solid("wood.2"), up=solid("wood.3"), down=solid("wood.0")), name="shaft")
    # canvas cover: octagonal arch (flats at x -2 / 18, top at y 23) over z -6..22
    def canvas_p(w, h, along_z=True):
        g = []
        for y in range(h):
            row = []
            for x in range(w):
                u = x if along_z else y
                c = "parch.4" if (u // 3) % 2 else "parch.3"
                if u % 9 in (4, 5):
                    c = "cloth.2"
                if h32(x, y, 21) < 0.06:
                    c = "parch.2"
                row.append(c)
            g.append(row)
        return g
    cv = lambda w, h: canvas_p(w, h)
    under = solid("parch.1")
    z0, z1 = -6.0, 22.0
    m.add((-2.6, 4.5, z0), (-1.6, 17.2, z1), None, faces={"west": cv, "east": under, "north": cv, "south": cv},
          name="cover_l")
    m.add((17.6, 4.5, z0), (18.6, 17.2, z1), None, faces={"east": cv, "west": under, "north": cv, "south": cv},
          name="cover_r")
    m.add((3.8, 22.6, z0), (12.2, 23.6, z1), None, faces={"up": lambda w, h: canvas_p(w, h, False), "down": under,
                                                          "north": cv, "south": cv}, name="cover_top")
    L = 8.4
    for sx, ang in ((0.9, 45), (15.1, -45)):
        my = 20.0
        m.add((sx - L / 2, my - 0.5, z0), (sx + L / 2, my + 0.5, z1), None, rot=("z", ang, (sx, my, (z0 + z1) / 2)),
              faces={"up": lambda w, h: canvas_p(w, h, False), "down": under, "north": cv, "south": cv},
              name="cover_slope")
    # wooden hoops proud of the canvas
    for z in (-6.6, 7.6, 21.4):
        hoop = dict(sides_of(solid("wood.1")), up=solid("wood.2"), down=solid("wood.0"))
        m.add((-2.9, 4.5, z), (-1.4, 17.4, z + 1.2), None, faces=hoop, name="hoop")
        m.add((17.4, 4.5, z), (18.9, 17.4, z + 1.2), None, faces=hoop, name="hoop")
        m.add((3.7, 22.4, z), (12.3, 23.9, z + 1.2), None, faces=hoop, name="hoop")
        for sx, ang in ((0.9, 45), (15.1, -45)):
            m.add((sx - L / 2, 19.3, z), (sx + L / 2, 20.8, z + 1.2), None, rot=("z", ang, (sx, 20.0, z + 0.6)),
                  faces=hoop, name="hoop")
    # cargo peeking out the back and the dark inside
    m.add((-1, 5, 21.9), (17, 22, 22.0), None, faces={"south": solid("ink.2")}, name="inside")
    m.add((-1, 5, -6.0), (17, 22, -5.9), None, faces={"north": solid("ink.2")}, name="inside_f")
    crate = speck("wood.2", ["wood.1", "wood.3"], 0.25, 8, top="wood.3", bottom="wood.0")
    m.add((1, -3, 18), (8, 4, 25), None, faces=dict(sides_of(crate), up=planks(W, 3, seed=9)), name="crate")
    m.add((9, -3, 19), (15, 2, 25), None, faces=dict(sides_of(speck("parch.2", ["parch.1", "parch.3"], 0.25, 11)),
                                                    up=solid("parch.3")), name="sack")
    m.add((10, 2, 20), (14, 6, 24), None, faces=dict(sides_of(speck("dye_ochre.2", ["dye_ochre.1"], 0.2, 12)),
                                                    up=solid("dye_ochre.3")), name="bundle")
    # lantern hanging from the front hoop
    m.add((7.4, 19.5, -8.2), (8.6, 22.4, -7.0), None, faces=sides_of(solid("steel.1")), name="lantern_hook")
    m.add((6.8, 16, -8.8), (9.2, 19.5, -6.4), None, faces=dict(sides_of(bands(["steel.1", "gold.5", "gold.4", "gold.5", "steel.1"])),
                                                               up=solid("steel.2"), down=solid("steel.0")),
          emission=12, name="lantern")
    m.display = disp(gui_rot=(25, 135, 0), gui_scale=0.34)
    return m, "Merchant caravan wagon - covered canvas wagon with red-striped cover, iron-rimmed spoked wheels, crates and a lantern."


def treasure_chest():
    """Dug-up chest, lid ajar on coins, sitting in a ring of turned soil. Lock to model south +Z."""
    m = Model("treasure_chest")
    G = 0.4

    def soil(dx, dy, r, a):
        if r > 11.6:
            return None
        if r > 9.8:
            return "leather.1@200" if h32(dx, dy) < 0.55 else None
        rr = h32(dx, dy, 3)
        return "wood.0" if rr < 0.3 else "leather.0" if rr < 0.75 else "leather.1"
    decal(m, 24, disc_painter(24, soil), y=G + 0.1, name="soil", emission=0)
    W = ("wood.0", "wood.1", "wood.2", "wood.3")
    body = planks(W, 3, vertical=False, seed=31)
    m.add((2, G, 4), (14, G + 8, 12), None, faces=dict(sides_of(body), down=solid("wood.0"),
                                                      up=speck("gold.4", ["gold.5", "gold.3", "holy.2"], 0.45, 32)),
          name="body")
    m.add((2.4, G + 7.4, 4.4), (13.6, G + 7.6, 11.6), None, faces={"up": speck("gold.4", ["gold.5", "gold.2"], 0.4, 33)},
          emission=10, name="coins")
    for x in (3.0, 11.8):     # iron bands round the body (their inner faces hide inside the box)
        m.add((x, G - 0.2, 3.75), (x + 1.2, G + 8.05, 12.25), None, faces={"north": bands(["steel.2", "steel.1"]),
              "south": bands(["steel.2", "steel.1"])}, name="band")
    for x in (1.75, 14.0):   # corner caps
        for z in (3.75, 11.5):
            m.add((x, G - 0.2, z), (x + 0.25, G + 2.2, z + 0.75), None, faces=sides_of(solid("steel.2")), name="cap")
    m.add((7, G + 4.5, 11.95), (9, G + 7.5, 12.5), None,
          faces=dict(sides_of(solid("gold.3")), south=["gg", "g0", "gg"], up=solid("gold.4")),
          keys={"g": "gold.4", "0": "ink.1"}, name="lock")
    # lid, hinged at the back edge and opened 30 degrees
    lid_rot = ("x", -30, (8, G + 8, 4))
    m.add((2, G + 8, 4), (14, G + 11, 12), None, rot=lid_rot,
          faces=dict(sides_of(planks(W, 3, seed=34)), up=planks(W, 3, vertical=True, seed=35), down=solid("wood.1")),
          name="lid")
    m.add((3, G + 11, 4.5), (13, G + 12.5, 11.5), None, rot=lid_rot,
          faces=dict(sides_of(solid("wood.2")), up=solid("wood.3")), name="lid_top")
    for x in (3.0, 11.8):
        m.add((x, G + 8, 3.75), (x + 1.2, G + 11.25, 12.25), None, rot=lid_rot,
              faces={"north": solid("steel.1"), "south": solid("steel.1"), "up": solid("steel.2")}, name="lid_band")
    # a few coins and a gem spilled in front
    for i, (x, z) in enumerate(((4, 13), (6.5, 14.5), (10, 13.2), (12, 15), (8.5, 16))):
        m.add((x, G + 0.1, z), (x + 1.6, G + 0.6, z + 1.6), None,
              faces=dict(sides_of(solid("gold.3")), up=solid("gold.5")), emission=8, name=f"coin{i}")
    m.add((2.5, G + 0.1, 13.5), (4, G + 1.4, 15), None, rot=("y", 45, (3.25, G, 14.25)),
          faces=dict(sides_of(solid("cyan.4")), up=solid("cyan.5")), emission=12, name="gem")
    m.display = disp(gui_rot=(30, 200, 0), gui_scale=0.7)
    return m, "Treasure chest - iron-banded wooden chest, lid ajar on glowing coins, spilled coins and a gem on dug soil."


# ---------------------------------------------------------------------------- puzzles
def puzzle_bell():
    """Bronze bell hanging from the pivot (8, 8, 8)."""
    m = Model("puzzle_bell")
    B = lambda rows: sides_of(bands(rows))

    def waist(w, h):
        g = []
        for y in range(h):
            row = []
            for x in range(w):
                c = "bronze.3" if x < 2 else "bronze.2"
                if x == w - 1:
                    c = "bronze.1"
                if y == h - 2 and x % 2 == 0:
                    c = "cyan.3"            # verdigris rune band
                if h32(x, y, w) < 0.07:
                    c = "set.1"             # patina spots
                row.append(c)
            g.append(row)
        return g
    m.add((6.5, 8, 7.4), (9.5, 10.5, 8.6), None, faces=dict(B(["bronze.3", "bronze.2"]), up=solid("bronze.3")),
          name="crown")
    m.add((7.4, 7.5, 7.4), (8.6, 11, 8.6), None, faces=dict(B(["steel.2", "steel.1"])), name="hanger")
    oct_prism(m, "y", (8, 8), 2.6, 6.2, 8, dict(B(["bronze.3", "bronze.2"]), up=solid("bronze.3")), "dome")
    oct_prism(m, "y", (8, 8), 3.4, 2.5, 6.2, sides_of(waist), "waist")
    oct_ring_y(m, 8, 8, 4.2, 0.8, -0.5, 2.5, B(["bronze.3", "bronze.2", "bronze.2"]), solid("bronze.0"), "skirt")
    oct_ring_y(m, 8, 8, 5.0, 1.0, -2.5, -0.5, dict(B(["bronze.3", "bronze.2"]), down=solid("bronze.1")),
               solid("bronze.0"), "flare")
    oct_ring_y(m, 8, 8, 5.5, 1.0, -3.5, -2.5, dict(B(["gold.4"]), down=solid("bronze.1"), up=solid("bronze.3")),
               solid("bronze.0"), "lip")
    m.add((4.6, 2.4, 4.6), (11.4, 2.5, 11.4), None, faces={"down": solid("ink.1")}, name="ceiling")
    m.add((7.6, -2, 7.6), (8.4, 2.5, 8.4), None, faces=sides_of(solid("steel.1")), name="rod")
    oct_prism(m, "y", (8, 8), 1.1, -4, -2, dict(sides_of(solid("steel.2")), down=solid("steel.0"), up=solid("steel.3")),
              "clapper")
    m.display = disp(gui_rot=(20, 30, 0), gui_scale=0.8, gui_tr=(0, 2, 0))
    return m, "Puzzle bell - small bronze bell with a verdigris rune band and an iron clapper."


def puzzle_bell_frame():
    """Wooden gallows frame the bell hangs from (separate static display at ground + 0.5)."""
    m = Model("puzzle_bell_frame")
    W = ("wood.0", "wood.1", "wood.2", "wood.3")
    grain = planks(W, 2, vertical=True, seed=41)
    for x in (-1.5, 15.5):
        rock(m, (x - 1, 0, 6), (x + 3, 2.5, 10), 42 + int(x), moss="uncommon.1", name="foot")
        m.add((x, 2.5, 7), (x + 2, 25, 9), None, faces=dict(sides_of(grain), up=solid("wood.3")), name="post")
    m.add((-3.5, 25, 6.5), (19.5, 28, 9.5), None,
          faces=dict(sides_of(planks(W, 3, seed=43)), up=planks(W, 3, vertical=True, seed=44), down=solid("wood.1")),
          name="beam")
    for x, ang, cx in ((2.4, 45, 2.0), (13.6, -45, 14.0)):
        m.add((cx - 3, 22.4, 7.4), (cx + 3, 23.6, 8.6), None, rot=("z", ang, (cx, 23, 8)),
              faces=dict(sides_of(solid("wood.2")), up=solid("wood.3"), down=solid("wood.0")), name="brace")
    m.add((6.5, 24.6, 6.2), (9.5, 28.4, 9.8), None,
          faces=dict(sides_of(bands(["parch.3", "parch.2", "parch.3", "parch.2"])), up=solid("parch.3")), name="rope")
    m.add((-3.8, 25.6, 7.2), (-3.4, 27.4, 8.8), None, faces={"west": solid("bronze.2")},
          name="cap_l")
    m.add((19.4, 25.6, 7.2), (19.8, 27.4, 8.8), None, faces={"east": solid("bronze.2")}, name="cap_r")
    m.display = disp(gui_rot=(20, 30, 0), gui_scale=0.4, gui_tr=(0, -2, 0))
    return m, "Bell frame - two weathered wooden posts on mossy stones, a crossbeam with braces and a rope binding."


def listening_stone():
    m = Model("listening_stone")
    S = ("ash.1", "ash.2", "ash.3", "ash.4")

    def ear(w, h):
        g = speck(S[1], [S[0], S[2]], 0.18, w * 7 + h)(w, h)
        cx, cy = (w - 1) / 2, h * 0.42
        for y in range(h):
            for x in range(w):
                dx, dy = x - cx, (y - cy) * 0.9
                r = math.hypot(dx, dy)
                a = math.atan2(dy, dx)
                spiral = (r - (a + math.pi) / (2 * math.pi) * 1.6) % 1.6
                if r < 3.6 and spiral < 0.55:
                    g[y][x] = "cyan.4"
                elif r < 4.3 and r > 3.6 and h32(x, y) < 0.5:
                    g[y][x] = "cyan.2"
        for x in range(2, w - 2):       # rune line under the ear
            y = int(h * 0.78)
            if x % 3 != 2 and y < h:
                g[y][x] = "cyan.3"
        return g
    rock(m, (1.5, -2, 3), (14.5, 2, 13), 51, ramp=S[:3], moss="uncommon.1", name="base")
    m.add((3, 2, 4.5), (13, 15, 11.5), None,
          faces={"south": ear, "north": ear, "east": speck(S[1], [S[0], S[2]], 0.2, 52, top=S[2]),
                 "west": speck(S[1], [S[0], S[2]], 0.2, 53, top=S[2]), "up": solid(S[2])}, name="body")
    m.add((4, 15, 5.2), (12, 19, 10.8), None, rot=("z", 8, (8, 15, 8)),
          faces=dict(sides_of(speck(S[2], [S[1], S[3]], 0.2, 54)), up=speck(S[3], ["uncommon.1", "uncommon.2"], 0.45, 55)),
          name="top")
    m.add((6, 19, 6.5), (10, 20, 9.5), None, rot=("z", 8, (8, 15, 8)),
          faces=dict(sides_of(solid(S[3])), up=speck("uncommon.2", ["uncommon.1", S[3]], 0.4, 56)), name="cap")
    m.add((3.4, 6, 11.5), (12.6, 13, 11.6), None, faces={"south": ear}, emission=10, name="glow_s")
    m.add((3.4, 6, 4.4), (12.6, 13, 4.5), None, faces={"north": ear}, emission=10, name="glow_n")
    m.display = disp(gui_rot=(20, 30, 0), gui_scale=0.55)
    return m, "Listening stone - mossy standing stone carved with a glowing cyan ear spiral and rune line."


# 12x12 rune pictures, two-pixel strokes so they read from standing height (the old 10x10 one-pixel
# drawings were specks at 3+ blocks). Same shapes as the inline legend icons sprites/icon/rune/N.
PLATE_PICS = {
    1: ("물결", [".##......##.",
               "####....####",
               "#..##..##..#",
               "....####....",
               ".....##.....",
               "............",
               ".##......##.",
               "####....####",
               "#..##..##..#",
               "....####....",
               ".....##.....",
               "............"]),
    2: ("바퀴", ["....####....",
               "..##.##.##..",
               ".#...##...#.",
               ".#...##...#.",
               "#....##....#",
               "############",
               "############",
               "#....##....#",
               ".#...##...#.",
               ".#...##...#.",
               "..##.##.##..",
               "....####...."]),
    3: ("이삭", [".....##.....",
               "....####....",
               "...##..##...",
               "....####....",
               "...##..##...",
               "....####....",
               "...##..##...",
               "....####....",
               ".....##.....",
               ".....##.....",
               "....#..#....",
               "...#....#..."]),
    4: ("종", [".....##.....",
              "....####....",
              "...######...",
              "..########..",
              "..########..",
              "..########..",
              "..########..",
              ".##########.",
              "############",
              "............",
              ".....##.....",
              ".....##....."]),
    5: ("눈송이", [".....##.....",
                ".##..##..##.",
                ".###.##.###.",
                "..########..",
                "...######...",
                "############",
                "############",
                "...######...",
                "..########..",
                ".###.##.###.",
                ".##..##..##.",
                ".....##....."]),
    6: ("별", [".....##.....",
              ".....##.....",
              "....####....",
              "....####....",
              "############",
              ".##########.",
              "..########..",
              "...######...",
              "..###..###..",
              "..##....##..",
              ".##......##.",
              ".#........#."]),
}


def rune_plate(n):
    def build():
        m = Model(f"rune_plate_{n}")
        G = 7.36
        name, pic = PLATE_PICS[n]
        top = speck("ash.3", ["ash.2", "ash.4"], 0.22, 60 + n)

        def top_face(w, h):
            g = top(w, h)
            for i in range(w):        # bevel: lit north/west edge, dark south/east edge
                g[0][i] = "ash.4"
                g[h - 1][i] = "ash.2"
            for j in range(h):
                g[j][0] = "ash.4"
                g[j][w - 1] = "ash.2"
            return g
        m.add((1, G, 1), (15, G + 1.1, 15), None,
              faces=dict(sides_of(bands(["ash.3", "ash.2"])), up=top_face, down="skip"), name="slab")

        def recess(w, h):
            # a soot-dark inlay under the picture: the bright rune reads against it from across the site
            g = canvas_wh(w, h)
            for y in range(h):
                for x in range(w):
                    g[y][x] = "ash.1" if 0 < x < w - 1 and 0 < y < h - 1 else "ash.2"
            return g
        m.add((1.5, G + 1.12, 1.5), (14.5, G + 1.12, 14.5), None, faces={"up": recess}, shade=False, name="recess")

        def pic_face(w, h):
            g = canvas_wh(w, h)
            for y in range(h):
                for x in range(w):
                    if pic[y][x] != "#":
                        continue
                    edge = any(not (0 <= y + dy < h and 0 <= x + dx < w) or pic[y + dy][x + dx] != "#"
                               for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)))
                    g[y][x] = "cyan.5" if edge else "cyan.6"
            return g
        m.add((2, G + 1.16, 2), (14, G + 1.16, 14), None, faces={"up": pic_face}, emission=15, shade=False, name="rune")

        def corners(w, h):
            g = canvas_wh(w, h)
            for (x, y) in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2), (2, 1), (1, 2), (w - 3, 1), (w - 2, 2),
                           (1, h - 3), (2, h - 2), (w - 3, h - 2), (w - 2, h - 3)):
                g[y][x] = "cyan.2"
            return g
        m.add((1, G + 1.13, 1), (15, G + 1.13, 15), None, faces={"up": corners}, emission=8, shade=False,
              name="corners")
        m.display = disp(gui_rot=(70, 0, 0), gui_scale=0.9)
        return m, f"Rune plate {n} ({name}) - weathered stone floor plate with a glowing cyan {name} picture."
    return build


def clue_tablet():
    m = Model("clue_tablet")
    S = ("ash.1", "ash.2", "ash.3", "ash.4")

    def text(w, h):
        g = speck(S[2], [S[1], S[3]], 0.16, w * 13 + h)(w, h)
        for y in range(h):
            for x in range(w):
                if x in (0, w - 1) or y == 0:
                    g[y][x] = S[3] if (x == 0 or y == 0) else S[1]
        # a compass mark, then lines of carved writing
        cx = w // 2
        for (dx, dy, c) in ((0, 2, "gold.3"), (0, 3, "gold.4"), (-1, 3, S[0]), (1, 3, S[0]), (0, 4, S[0]), (0, 5, S[0])):
            if 0 <= cx + dx < w:
                g[dy][cx + dx] = c
        for y in range(7, h - 2, 2):
            x0 = 2 + int(h32(y, 3) * 2)
            x1 = w - 2 - int(h32(y, 4) * 3)
            for x in range(x0, x1):
                if h32(x, y, 9) > 0.22:
                    g[y][x] = S[0]
        return g
    rock(m, (1, -3.5, 4), (15, -0.5, 12), 71, ramp=S[:3], moss="uncommon.1", name="plinth")
    m.add((2.5, -0.5, 6), (13.5, 14.5, 10), None,
          faces={"south": text, "north": text, "east": speck(S[2], [S[1]], 0.2, 72, top=S[3]),
                 "west": speck(S[2], [S[1]], 0.2, 73, top=S[3]), "up": solid(S[3])}, name="stele")
    m.add((4, 14.5, 6.2), (12, 16, 9.8), None, faces=dict(sides_of(solid(S[3])), up=speck(S[3], ["uncommon.1"], 0.3, 74)),
          name="crown")
    m.add((6, 16, 6.5), (10, 16.8, 9.5), None, faces=dict(sides_of(solid(S[3])), up=solid(S[3])), name="crown2")
    m.add((2.3, 9, 9.6), (3.2, 13, 10.3), None, faces=sides_of(solid("uncommon.1")), name="lichen")
    m.display = disp(gui_rot=(15, 20, 0), gui_scale=0.6)
    return m, "Clue tablet - old stone stele on a mossy plinth with a carved compass mark and lines of worn writing."


def beam_emitter():
    m = Model("beam_emitter")
    S = ("ash.1", "ash.2", "ash.3", "ash.4")
    CY, CZ = 10.4, 8.0
    rock(m, (2, -2, 2), (14, 2, 14), 81, ramp=S[:3], name="base")
    m.add((4, 2, 4), (12, 6.6, 12), None, faces=dict(sides_of(speck(S[2], [S[1], S[3]], 0.2, 82, top=S[3])),
                                                    up=solid(S[3])), name="column")
    BR = sides_of(bands(["bronze.3", "bronze.2", "bronze.1"]))
    oct_prism(m, "x", (CY, CZ), 3.4, 2, 13, dict(BR, east=solid("bronze.2"), west=solid("bronze.1")), "barrel")
    oct_prism(m, "x", (CY, CZ), 3.9, 2.5, 4, dict(sides_of(solid("gold.3")), west=solid("gold.2"), east=solid("gold.2")),
              "ring_front")
    oct_prism(m, "x", (CY, CZ), 3.9, 10.5, 12, dict(sides_of(solid("gold.3")), west=solid("gold.2"), east=solid("gold.2")),
              "ring_back")

    def lens(w, h):
        g = canvas_wh(w, h)
        c = ((w - 1) / 2, (h - 1) / 2)
        for y in range(h):
            for x in range(w):
                r = math.hypot(x - c[0], y - c[1])
                if r <= w / 2:
                    g[y][x] = "holy.2" if r < w * 0.18 else "cyan.5" if r < w * 0.32 else "cyan.4"
        return g
    oct_prism(m, "x", (CY, CZ), 2.6, -0.5, 2, dict(sides_of(solid("cyan.3")), west=lens, east=solid("cyan.2")), "lens",
              emission=15)
    m.add((-0.6, CY - 2.2, CZ - 2.2), (-0.5, CY + 2.2, CZ + 2.2), None, faces={"west": lens}, emission=15, shade=False,
          name="lens_face")
    # sight vanes and a crank at the back
    m.add((5, CY + 3.2, CZ - 0.5), (9, CY + 5, CZ + 0.5), None, faces=dict(sides_of(solid("bronze.2")), up=solid("bronze.3")),
          name="vane")
    m.add((13, CY - 0.6, CZ - 0.6), (15, CY + 0.6, CZ + 0.6), None, faces=sides_of(solid("steel.2")), name="crank")
    m.add((14.6, CY - 3, CZ - 0.6), (15.6, CY + 0.6, CZ + 0.6), None, faces=sides_of(solid("steel.2")), name="crank2")
    m.add((14.4, CY - 4, CZ - 0.9), (15.8, CY - 2.6, CZ + 0.9), None, faces=sides_of(solid("wood.2")), name="handle")
    m.display = disp(gui_rot=(25, 30, 0), gui_scale=0.6)
    return m, "Light emitter - bronze lens barrel with gold rings on a stone column, a glowing cyan lens and a hand crank."


def beam_mirror():
    m = Model("beam_mirror")
    S = ("ash.1", "ash.2", "ash.3", "ash.4")
    oct_prism(m, "y", (8, 8), 5.2, -4, -1.5, dict(sides_of(speck(S[2], [S[1], S[3]], 0.2, 91, top=S[3])),
              up=speck(S[3], [S[2]], 0.2, 92), down=solid(S[0])), "base")
    m.add((6.8, -1.5, 6.8), (9.2, 0, 9.2), None, faces=dict(sides_of(solid("bronze.2")), up=solid("bronze.3")), name="pin")
    BR = dict(sides_of(bands(["bronze.3", "bronze.2"])), up=solid("bronze.3"), down=solid("bronze.1"))
    m.add((-2.5, -1.5, 7), (18.5, 0, 9), None, faces=BR, name="fork_base")
    for x in (-2.5, 17):
        m.add((x, 0, 7), (x + 1.5, 9.5, 9), None, faces=BR, name="fork")
        m.add((x - 0.3, 7.4, 6.6), (x + 1.8, 9.6, 9.4), None, faces=dict(sides_of(solid("gold.4")), up=solid("gold.5")),
              name="pivot")
    FR = dict(sides_of(bands(["wood.3", "wood.2", "wood.1"])), up=solid("wood.3"), down=solid("wood.1"))
    m.add((-1, -0.5, 7.2), (17, 1, 8.8), None, faces=FR, name="frame_b")
    m.add((-1, 15.5, 7.2), (17, 17, 8.8), None, faces=FR, name="frame_t")
    m.add((-1, 1, 7.2), (0.5, 15.5, 8.8), None, faces=FR, name="frame_l")
    m.add((15.5, 1, 7.2), (17, 15.5, 8.8), None, faces=FR, name="frame_r")

    def glass(w, h):
        g = []
        for y in range(h):
            row = []
            for x in range(w):
                s = (x + (h - y)) % 13
                c = "frost.2" if s < 2 else "frost.1" if s < 5 else "cyan.3" if (x + y) % 9 == 0 else "frost.0"
                if y == 0 or x == 0:
                    c = "frost.2"
                row.append(c)
            g.append(row)
        return g
    m.add((0.5, 1, 7.6), (15.5, 15.5, 8.4), None, faces={"north": glass, "south": glass}, emission=6, name="glass")
    m.add((7, 16.8, 7.6), (9, 18, 8.4), None, faces=dict(sides_of(solid("gold.4")), up=solid("gold.5")), name="crest")
    m.display = disp(gui_rot=(15, 20, 0), gui_scale=0.55)
    return m, "Turning mirror - polished pale-blue glass in a wooden frame on a bronze fork and round stone base."


def beam_target():
    m = Model("beam_target")
    S = ("ash.1", "ash.2", "ash.3", "ash.4")
    oct_prism(m, "y", (8, 8), 5.0, -3.5, 0, dict(sides_of(speck(S[2], [S[1], S[3]], 0.2, 101, top=S[3])),
              up=speck(S[3], [S[2], "uncommon.1"], 0.25, 102), down=solid(S[0])), "base")
    oct_prism(m, "y", (8, 8), 3.4, 0, 3, dict(sides_of(bands(["bronze.3", "bronze.2", "bronze.1"])), up=solid("bronze.2")),
              "cup")
    for i, (x, z, axis, ang) in enumerate(((4.4, 8, "z", 18), (11.6, 8, "z", -18), (8, 4.4, "x", -18), (8, 11.6, "x", 18))):
        m.add((x - 0.6, 2.5, z - 0.6), (x + 0.6, 11, z + 0.6), None, rot=(axis, ang, (x, 2.5, z)),
              faces=dict(sides_of(solid("bronze.2")), up=solid("gold.4")), name=f"prong{i}")
    gem = crystal("holy.2", "gold.5", "gold.3", "holy.2")
    oct_prism(m, "y", (8, 8), 2.6, 3, 11.5, sides_of(gem, up=solid("gold.5"), down="skip"), "gem", emission=9)
    oct_prism(m, "y", (8, 8), 1.6, 11.5, 13.5, sides_of(solid("gold.5"), up=solid("holy.2"), down="skip"), "gem2",
              emission=10)
    m.add((7.6, 13.5, 7.6), (8.4, 14.6, 8.4), None, faces=sides_of(solid("holy.2"), up=solid("holy.2")), emission=12,
          name="gem3")
    m.display = disp(gui_rot=(20, 30, 0), gui_scale=0.6)
    return m, "Light target - amber crystal held by four bronze prongs on a round mossy stone base; it glows when lit."


def beam_blocker():
    m = Model("beam_blocker")
    S = ("ash.1", "ash.2", "ash.3", "ash.4")
    side = speck(S[2], [S[1], S[3], "uncommon.1"], 0.22, 111, top=S[3], bottom=S[1])
    moss = speck("uncommon.1", ["uncommon.2", S[3]], 0.35, 112)
    rock(m, (1, -2, 1), (15, 1, 15), 113, ramp=S[:3], moss="uncommon.1", name="footing")
    m.add((3, 1, 3), (13, 12, 13), None, faces=dict(sides_of(side), up=moss), name="drum1")
    m.add((3.5, 12, 3.5), (12.5, 16, 10), None, rot=("y", 8, (8, 12, 7)), faces=dict(sides_of(side), up=moss), name="drum2")
    m.add((3.5, 12, 10), (8, 18, 12.5), None, faces=dict(sides_of(side), up=moss), name="shard")
    for i, (x, z, s) in enumerate(((13, 2, 2.5), (0.5, 12, 2), (12, 13, 3))):
        rock(m, (x, 1, z), (x + s, 1 + s * 0.7, z + s), 114 + i, ramp=S[:3], moss="uncommon.1", name=f"rubble{i}")
    for (x, y0, y1) in ((3.0, 6, 12), (9.0, 8, 12), (12.95, 4, 12)):
        m.add((x, y0, 12.95), (x + 1, y1, 13.05), None, faces={"south": solid("uncommon.1")}, name="drip")
    m.add((6, 3, 2.95), (6.2, 10, 3.05), None, faces={"north": solid(S[0])}, name="crack")
    m.display = disp(gui_rot=(20, 30, 0), gui_scale=0.6)
    return m, "Broken pillar - mossy cracked stone drums with rubble; it stops the light."


def light_beam():
    m = Model("light_beam")
    along = lambda w, h: [["holy.2" if 4 <= y < 12 else "gold.5@230" if 2 <= y < 14 else "gold.4@190"
                           for x in range(w)] for y in range(h)]
    across = lambda w, h: [["holy.2" if 4 <= x < 12 and 4 <= y < 12 else "gold.5@230" for x in range(w)]
                           for y in range(h)]
    ud = lambda w, h: [["holy.2" if 4 <= x < 12 else "gold.5@230" if 2 <= x < 14 else "gold.4@190"
                        for x in range(w)] for y in range(h)]
    m.add((0, 0, 0), (16, 16, 16), None, faces={"east": along, "west": along, "up": ud, "down": ud,
                                                "north": across, "south": across}, emission=15, shade=False,
          name="beam")
    m.display = disp(gui_rot=(30, 45, 0), gui_scale=0.4)
    return m, "Light beam bar - white-gold core with a soft golden rim (stretched along Z by the plugin)."


MODELS = {
    "shard_fall": shard_fall, "shard_node": shard_node, "rift_tear": rift_tear, "caravan_cart": caravan_cart,
    "treasure_chest": treasure_chest, "puzzle_bell": puzzle_bell, "puzzle_bell_frame": puzzle_bell_frame,
    "listening_stone": listening_stone, "clue_tablet": clue_tablet, "beam_emitter": beam_emitter,
    "beam_mirror": beam_mirror, "beam_target": beam_target, "beam_blocker": beam_blocker, "light_beam": light_beam,
}
for _n in range(1, 7):
    MODELS[f"rune_plate_{_n}"] = rune_plate(_n)


def write_items():
    lines = ["# GENERATED by tools/pack/art/adventure_models.py - adventure displays (ItemDisplay, context FIXED).",
             "# Used by gg.resona.adventure (events, treasure, puzzles) via Displays.model(\"adventure/<name>\").",
             "items:"]
    for name in MODELS:
        lines.append(f"  adventure/{name}: {{type: model, model: adventure/{name}, "
                     f"textures: {{\"0\": {{sprite: {TEX_DIR}/{name}}}}}}}")
    (ROOT / "resourcepack" / "items" / "adventure_models.yml").write_text("\n".join(lines) + "\n", encoding="utf-8")


def preview(name, m, pal):
    from PIL import Image
    views = [render(m, pal, (0, 0, 0), scale=5), render(m, pal, (0, 90, 0), scale=5),
             render(m, pal, (28, -35, 0), scale=5), render(m, pal, (28, 145, 0), scale=5)]
    W = sum(v.width for v in views) + m.image.width * 3 + 40
    H = max(max(v.height for v in views), m.image.height * 3) + 16
    sheet = Image.new("RGBA", (W, H), (20, 18, 20, 255))
    x = 8
    for v in views:
        sheet.alpha_composite(v, (x, 8))
        x += v.width + 4
    sheet.alpha_composite(m.image.resize((m.image.width * 3, m.image.height * 3), Image.NEAREST), (x + 8, 8))
    PREVIEW.mkdir(parents=True, exist_ok=True)
    out = PREVIEW / f"model_{name}.png"
    sheet.save(out)
    return out


def build_all(pal, only=()):
    out = {}
    for name, fn in MODELS.items():
        if only and name not in only:
            continue
        m, comment = fn()
        m.build(pal)
        out[name] = (m, comment)
    return out


def world_sheet(pal):
    """resourcepack/build/previews/diversity_world.png: every adventure model, icon, compass marker and the menu."""
    from PIL import Image, ImageDraw
    sys.path.insert(0, str(ROOT / "tools" / "pack"))
    from gen import adventure as gen_adv  # noqa: E402
    bg = (24, 21, 24, 255)
    tiles = []
    for name, (m, _c) in build_all(pal).items():
        v = render(m, pal, (28, -35, 0), scale=4, bg=bg)
        tiles.append((name, v))
    cell_w, cell_h = 250, 250
    cols = 7
    rows = (len(tiles) + cols - 1) // cols
    icons = [Image.open(PREVIEW / f"icons_{k}.png") for k in ("trophies", "maps", "gui")
             if (PREVIEW / f"icons_{k}.png").exists()]
    compass = [gen_adv.marker(pal, gen_adv.TREASURE, gen_adv.TREASURE_KEYS),
               gen_adv.marker(pal, gen_adv.EVENT, gen_adv.EVENT_KEYS)]
    menu = gen_adv.menus.build_layout("adventure", pal)
    menu2 = menu.resize((menu.width * 3, menu.height * 3), Image.NEAREST)
    W = max(cols * cell_w + 16, sum(i.width for i in icons[:2]) + 32, menu2.width + 400)
    H = 40 + rows * (cell_h + 18) + 24 + sum(i.height + 26 for i in icons) + menu2.height + 60
    sheet = Image.new("RGBA", (W, H), (14, 12, 14, 255))
    d = ImageDraw.Draw(sheet)
    d.text((10, 10), "RESONA - open world surprises (adventure): display models, icons, compass markers, journal menu",
           fill=(240, 230, 210, 255))
    y = 36
    for i, (name, v) in enumerate(tiles):
        cx, cy = 8 + (i % cols) * cell_w, y + (i // cols) * (cell_h + 18)
        k = min(1.0, (cell_w - 8) / v.width, (cell_h - 8) / v.height)
        vv = v.resize((max(1, int(v.width * k)), max(1, int(v.height * k))), Image.NEAREST) if k < 1 else v
        d.rectangle([cx, cy, cx + cell_w - 6, cy + cell_h - 6], fill=bg)
        sheet.alpha_composite(vv, (cx + (cell_w - 6 - vv.width) // 2, cy + (cell_h - 6 - vv.height) // 2))
        d.text((cx + 2, cy + cell_h - 4), name, fill=(200, 190, 170, 255))
    y += rows * (cell_h + 18) + 16
    for im, label in zip(icons, ("variant trophies", "treasure maps", "journal icons")):
        d.text((10, y), label, fill=(200, 190, 170, 255))
        sheet.alpha_composite(im.convert("RGBA"), (8, y + 14))
        y += im.height + 26
    d.text((10, y), "journal menu (x3) and compass markers (x8)", fill=(200, 190, 170, 255))
    sheet.alpha_composite(menu2.convert("RGBA"), (8, y + 14))
    x = menu2.width + 40
    for c in compass:
        cc = c.resize((c.width * 8, c.height * 8), Image.NEAREST).convert("RGBA")
        d.rectangle([x - 4, y + 10, x + cc.width + 4, y + 18 + cc.height], fill=(60, 52, 44, 255))
        sheet.alpha_composite(cc, (x, y + 14))
        x += cc.width + 30
    out = ROOT / "resourcepack" / "build" / "previews" / "diversity_world.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out)
    return out


def main(argv):
    pal = load_palette()
    if "--sheet" in argv:
        print(world_sheet(pal))
        return
    only = [a for a in argv if not a.startswith("-")]
    write = "--preview" not in argv
    if write and not only:
        write_items()
    for name, (m, comment) in build_all(pal, only).items():
        if write:
            write_model(m, MODEL_DIR / f"{name}.json", f"resona:item/adventure/{name}")
            p = SPRITES / f"{TEX_DIR}/{name}.yml"
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(m.sprite_text(f"adventure/{name} - {comment}").replace(
                "tools/pack/art/weapons_b_models.py", "tools/pack/art/adventure_models.py"), encoding="utf-8")
        out = preview(name, m, pal)
        print(out.name, f"{len(m.boxes)} elements, atlas {m.size}px")


if __name__ == "__main__":
    main(sys.argv[1:])
