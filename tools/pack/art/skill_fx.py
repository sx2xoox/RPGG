#!/usr/bin/env python3
"""Skill effect display models fx/* and fx/ult/* (skills-fx batch).

    python3 tools/pack/art/skill_fx.py              # write models, atlases, items/fx_skills.yml, previews
    python3 tools/pack/art/skill_fx.py --preview    # previews only
    python3 tools/pack/art/skill_fx.py frost_lance  # only these

Outputs
    resourcepack/models/fx_skills/<name>.json, models/fx_skills/ult/<name>.json   Blockbench Java JSON
    resourcepack/sprites/item/fx_skills/<name>.yml                                atlases / flat sprite
    resourcepack/items/fx_skills.yml                                              item declarations
    resourcepack/build/previews/skills/fx_<name>.png                              orthographic views

How the plugin shows them (FxPlayer / SkillRuntime, read from the 26.4 code paths):
- ItemDisplay, display context FIXED (= the model's display.fixed), brightness forced to 15.
- spin: false  -> Billboard.CENTER: the model always turns its south (+Z) face to the camera, so these are
                  built as "impostors": a 3D object pre-tilted towards the viewer (traps) or upright (totem).
- spin: true / show -> Billboard.FIXED: entity yaw = cast direction; the renderer turns the model 180 degrees,
                  so model north (-Z) points forward and the caster looks at the south (+Z) face. Spin is a
                  rotation about the entity's local up axis.
- The model origin (8, 8, 8) sits on the entity position; display height offsets are set in content YAML.
Ground decals are single zero-thickness planes (up face only) with alpha for glows.
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from wb_common import ROOT, SPRITES, load_palette, write_sprite  # noqa: E402
from wb_model import Box, Model, render, write_model  # noqa: E402

MODEL_DIR = ROOT / "resourcepack" / "models" / "fx_skills"
TEX_DIR = "item/fx_skills"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "skills"
DIRS = ("north", "east", "south", "west", "up", "down")


# ---------------------------------------------------------------------------- painters
def solid(ref):
    return lambda w, h: [[ref] * w for _ in range(h)]


def bands(rows):
    return lambda w, h: [[rows[min(y, len(rows) - 1)]] * w for y in range(h)]


def vbands(cols):
    return lambda w, h: [[cols[min(x, len(cols) - 1)] for x in range(w)] for _ in range(h)]


def grid(rows, keys):
    def f(w, h):
        assert len(rows) == h and all(len(r) == w for r in rows), (len(rows), h, w)
        return [[keys.get(c) if c != "." else None for c in r] for r in rows]
    return f


def faces(side=None, up=None, down=None, **kw):
    d = {}
    for k in ("north", "east", "south", "west"):
        if side is not None:
            d[k] = side
    if up is not None:
        d["up"] = up
    if down is not None:
        d["down"] = down
    d.update(kw)
    return d


def skip(*dirs):
    return {d: "skip" for d in dirs}


def canvas(n):
    return [[None] * n for _ in range(n)]


T225 = math.tan(math.radians(22.5))


def oct_prism(m, axis, c, r, a0, a1, fc, name, **kw):
    """Solid regular octagonal prism (flat-to-flat 2r) along `axis` = union of four slabs 2r x 2r*tan(22.5):
    two axis-aligned, two turned +-45 about the prism axis.  c = centre in the other two axes."""
    w = r * T225
    other = {"y": ("x", "z"), "z": ("x", "y"), "x": ("y", "z")}[axis]
    idx = {"x": 0, "y": 1, "z": 2}

    def box(h0, h1):   # half extents in other[0], other[1]
        f, t = [0, 0, 0], [0, 0, 0]
        f[idx[axis]], t[idx[axis]] = a0, a1
        f[idx[other[0]]], t[idx[other[0]]] = c[0] - h0, c[0] + h0
        f[idx[other[1]]], t[idx[other[1]]] = c[1] - h1, c[1] + h1
        return tuple(f), tuple(t)
    org = [0, 0, 0]
    org[idx[axis]] = (a0 + a1) / 2
    org[idx[other[0]]], org[idx[other[1]]] = c
    for (h0, h1), ang in (((r, w), None), ((w, r), None), ((r, w), 45), ((r, w), -45)):
        f, t = box(h0, h1)
        m.add(f, t, None, rot=(axis, ang, tuple(org)) if ang else None, faces=fc, name=name, **kw)


def oct_ring_y(m, cx, cz, r, t, y0, y1, outside, inside, name, **kw):
    """Hollow octagonal wall around the Y axis: 8 panels (width 2r*tan(22.5)), outer flat at r, thickness t."""
    w = r * T225 + 0.05
    o = (cx, (y0 + y1) / 2, cz)
    north = dict(outside, south=inside)
    south = dict(outside, north=inside)
    west = dict(outside, east=inside)
    east = dict(outside, west=inside)
    for ang in (None, 45, -45):
        rot = ("y", ang, o) if ang else None
        m.add((cx - w, y0, cz - r), (cx + w, y1, cz - r + t), None, rot=rot, faces=north, name=name, **kw)
        m.add((cx - w, y0, cz + r - t), (cx + w, y1, cz + r), None, rot=rot, faces=south, name=name, **kw)
        if ang is None:
            m.add((cx - r, y0, cz - w), (cx - r + t, y1, cz + w), None, faces=west, name=name, **kw)
            m.add((cx + r - t, y0, cz - w), (cx + r, y1, cz + w), None, faces=east, name=name, **kw)


def seg_xy(m, p0, p1, th, z0, z1, fc, name, **kw):
    """Straight bar between two points in the XY plane (thickness th), as one box turned about Z."""
    (x0, y0), (x1, y1) = p0, p1
    L = math.hypot(x1 - x0, y1 - y0)
    ang = math.degrees(math.atan2(y1 - y0, x1 - x0))
    mx, my = (x0 + x1) / 2, (y0 + y1) / 2
    while ang > 90:
        ang -= 180
    while ang <= -90:
        ang += 180
    if abs(ang) <= 45:
        f, t = (mx - L / 2, my - th / 2, z0), (mx + L / 2, my + th / 2, z1)
    else:
        ang = ang - 90 if ang > 0 else ang + 90
        f, t = (mx - th / 2, my - L / 2, z0), (mx + th / 2, my + L / 2, z1)
    rot = ("z", round(ang, 3), (mx, my, (z0 + z1) / 2)) if abs(ang) > 1e-3 else None
    return m.add(f, t, None, rot=rot, faces=fc, name=name, **kw)


def disc_painter(n, fn):
    """n x n texture from fn(dx, dy, r, ang) -> ref | None, centred on the texture."""
    def f(w, h):
        g = canvas(n)
        c = (n - 1) / 2
        for y in range(n):
            for x in range(n):
                dx, dy = x - c, y - c
                g[y][x] = fn(dx, dy, math.hypot(dx, dy), math.atan2(dy, dx))
        return g
    return f


# ---------------------------------------------------------------------------- display presets
def disp(fixed_rot=(0, 0, 0), fixed_scale=1.0, fixed_tr=(0, 0, 0), gui_rot=(30, 225, 0), gui_scale=0.625,
         gui_tr=(0, 0, 0), ground_scale=0.25):
    s = fixed_scale
    return {
        "fixed": {"rotation": list(fixed_rot), "translation": list(fixed_tr), "scale": [s, s, s]},
        "gui": {"rotation": list(gui_rot), "translation": list(gui_tr), "scale": [gui_scale] * 3},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [ground_scale] * 3},
        "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [0.8] * 3},
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 2, 1], "scale": [0.4] * 3},
        "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 2, 1], "scale": [0.4] * 3},
        "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1, 3, 1], "scale": [0.4] * 3},
        "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1, 3, 1], "scale": [0.4] * 3},
    }


DECAL_DISPLAY = dict(gui_rot=(-90, 0, 0), gui_scale=0.5)   # gui: look straight down on the plane


def decal(m, size, painter, y=8.0, name="decal", emission=15):
    """Horizontal zero-thickness plane centred on the origin column, up face only."""
    h = size / 2
    m.add((8 - h, y, 8 - h), (8 + h, y, 8 + h), None, faces={"up": painter}, emission=emission, shade=False,
          name=name)


# ---------------------------------------------------------------------------- fx/fireball (flat sprite)
FIREBALL = [   # white-hot core low and left of centre (top-left light), flame tongues licking upward
    "................",
    "........f.......",
    ".......fF...f...",
    "....f..FY..fF...",
    "...fF.FYF.fYF...",
    "...FYFFYYFFYFf..",
    "..fFYYYLLYYYYF..",
    "..FYYLLLLLLYYF..",
    ".fFYLLHHHLLLYFf.",
    ".FYLLHHHHHLLYYF.",
    ".FYLHHHHHHLLYYF.",
    ".fYLLHHHHLLLYFf.",
    "..FYLLLLLLLYYF..",
    "..fFYYYYYYYYFf..",
    "...ffFFFFFFff...",
    "................",
]
FIREBALL_KEYS = {"H": "holy.2", "L": "lightning.2", "Y": "fire.2", "F": "fire.1", "f": "fire.0@200"}


# ---------------------------------------------------------------------------- 3D models
FROST = ["frost.0", "frost.1", "frost.2", "physical.2"]
ICE_A = ["frost.0@235", "frost.1@225", "frost.2@235"]


def frost_lance():
    """Ice lance along Z, point at -Z (forward), 16 long: octagonal faceted head, fin collar, haft, butt crystal."""
    m = Model("frost_lance")
    def ice(top, side, back, front):
        return {"up": solid(top), "east": solid(side), "west": solid(side), "down": solid(back),
                "north": solid(front), "south": solid(back)}
    # head: three octagonal steps widening back from the point
    oct_prism(m, "z", (8, 8), 0.6, 0.0, 2.0, ice("holy.2", "frost.2", "frost.1", "holy.2"), "tip")
    oct_prism(m, "z", (8, 8), 1.3, 2.0, 4.0, ice("frost.2", "frost.1", "frost.0", "frost.2"), "head")
    oct_prism(m, "z", (8, 8), 2.1, 4.0, 6.5, ice("frost.2", "frost.1", "cyan.2", "frost.1"), "head")
    # collar fins: four ice blades flaring back
    fin = ice("frost.2", "frost.1", "cyan.2", "frost.2")
    m.add((3.5, 7.5, 6.0), (12.5, 8.5, 8.0), None, faces=fin, name="fin_x")
    m.add((7.5, 3.5, 6.0), (8.5, 12.5, 8.0), None, faces=fin, name="fin_y")
    # haft: frozen, ringed with darker ice bands
    ring = lambda w, h: [["cyan.3" if (y % 3 == 2) else "frost.1"] * w for y in range(h)]
    m.add((7.3, 7.3, 7.5), (8.7, 8.7, 13.5), None,
          faces={"up": lambda w, h: [["cyan.3" if (y % 3 == 2) else "frost.2"] * w for y in range(h)],
                 "down": ring, "east": lambda w, h: [["cyan.3" if (x % 3 == 2) else "frost.1" for x in range(w)]
                                                      for _ in range(h)],
                 "west": lambda w, h: [["cyan.3" if (x % 3 == 2) else "frost.1" for x in range(w)]
                                       for _ in range(h)]}, name="haft")
    # butt crystal + small trailing shard
    oct_prism(m, "z", (8, 8), 1.2, 13.5, 15.0, ice("frost.2", "frost.1", "frost.0", "frost.1"), "butt")
    oct_prism(m, "z", (8, 8), 0.5, 15.0, 16.0, ice("frost.1", "frost.0", "cyan.2", "frost.1"), "butt_tip")
    m.display = disp(gui_rot=(0, 90, -45), gui_scale=0.9)
    return m, "Frost Lance projectile - faceted octagonal ice point, fin collar, ringed haft (points -Z, flies point first)."


def snare_trap():
    """Open jaw trap lying flat (ring of teeth, leaf springs, centre pan), pre-tilted toward the viewer."""
    m = Model("snare_trap")
    st = ["steel.0", "steel.1", "steel.2", "steel.3"]
    y0 = 6.0
    # octagonal jaw ring: 4 straight bars + 4 diagonal bars
    R, t = 6.0, 1.0
    for rot in (None, ("y", 45, (8, y0, 8))):
        m.add((8 - R, y0, 8 - R), (8 + R, y0 + 1, 8 - R + t), st, rot=rot, name="jaw")
        m.add((8 - R, y0, 8 + R - t), (8 + R, y0 + 1, 8 + R), st, rot=rot, name="jaw")
        m.add((8 - R, y0, 8 - R + t), (8 - R + t, y0 + 1, 8 + R - t), st, rot=rot, name="jaw")
        m.add((8 + R - t, y0, 8 - R + t), (8 + R, y0 + 1, 8 + R - t), st, rot=rot, name="jaw")
    # teeth standing on the inner edge of the axis-aligned bars
    tooth = faces(side=bands(["steel.3", "steel.2", "steel.1"]), up=solid("physical.2"), down=solid("steel.0"))
    for i in range(4):
        x = 8 - R + 1.5 + i * 2.6
        m.add((x, y0 + 1, 8 - R + 0.2), (x + 0.8, y0 + 3, 8 - R + 1.0), None, faces=tooth, name="tooth")
        m.add((x, y0 + 1, 8 + R - 1.0), (x + 0.8, y0 + 3, 8 + R - 0.2), None, faces=tooth, name="tooth")
        z = 8 - R + 1.5 + i * 2.6
        m.add((8 - R + 0.2, y0 + 1, z), (8 - R + 1.0, y0 + 3, z + 0.8), None, faces=tooth, name="tooth")
        m.add((8 + R - 1.0, y0 + 1, z), (8 + R - 0.2, y0 + 3, z + 0.8), None, faces=tooth, name="tooth")
    # leaf springs out to both sides with eye loops
    m.add((-1, y0, 7), (2, y0 + 1, 9), st, name="spring_l")
    m.add((14, y0, 7), (17, y0 + 1, 9), st, name="spring_r")
    m.add((-2.5, y0 - 0.5, 6.5), (-1, y0 + 1.5, 9.5), st, name="eye_l")
    m.add((17, y0 - 0.5, 6.5), (18.5, y0 + 1.5, 9.5), st, name="eye_r")
    # centre pan + trigger dog
    m.add((5.5, y0 + 0.2, 5.5), (10.5, y0 + 0.8, 10.5), st,
          faces=faces(side=solid("steel.1"), up=grid([
              "33333",
              "32223",
              "32123",
              "32223",
              "33333"], {"1": "steel.3", "2": "steel.2", "3": "steel.1"}), down=solid("steel.0")), name="pan")
    m.add((7.5, y0 + 0.8, 7.5), (8.5, y0 + 1.8, 8.5), st, name="trigger")
    # chain to a stake
    for i, (x, z) in enumerate(((18.5, 8), (20, 8), (21.5, 8))):
        m.add((x, y0 - 0.2, z - 0.5), (x + 1.5, y0 + 0.6, z + 0.5), ["steel.0", "steel.1", "steel.2"], name="link")
    # lifted 4 px: tilted -50 deg about the model centre the front jaw bar drops 5.9 px, and the content places the
    # display only 0.15 above the ground at scale 0.9 - at -1 the whole front half of the ring sank into the grass
    m.display = disp(fixed_rot=(-50, 0, 0), fixed_tr=(0, 4, 0), gui_rot=(-50, 0, 0), gui_scale=0.5)
    return m, "Snare Trap zone - steel jaw ring with teeth, leaf springs, centre pan, chain; tilted to face the camera."


def time_warp():
    """Ground sigil: a violet clock face with twelve gold ticks and spiralling hands (32x32 plane)."""
    m = Model("time_warp")

    def px(dx, dy, r, a):
        ang = (math.degrees(a) + 90) % 360        # 0 = north (12 o'clock)
        if 14.2 <= r < 15.6:
            return "void.2@235" if (ang < 200 and ang > 20) else "void.1@235"
        if 13.0 <= r < 14.2:
            return "vio.2@200"
        if 11.0 <= r < 13.0:
            near = min(abs(ang - k * 30) for k in range(13))
            if near < 4.5:
                return "gold.4" if int(round(ang / 30)) % 3 == 0 else "gold.3"
            return "vio.1@150"
        if 10.0 <= r < 11.0:
            return "void.1@210"
        if r < 10.0:
            # two spiral arms (hands bent by the warp) + hub
            if r < 1.8:
                return "holy.2"
            if r < 2.6:
                return "gold.4"
            for k, (w, col) in enumerate(((1.6, "void.2"), (1.1, "holy.1"))):
                spiral = (math.degrees(a) + r * 26 + k * 180) % 360
                if spiral < 22 * w and r < (9.5 if k == 0 else 7.0):
                    return col
            return "vio.1@110" if r > 6 else "vio.2@120"
        return None
    decal(m, 32, disc_painter(32, px), y=8)
    m.display = disp(**DECAL_DISPLAY)
    return m, "Time Warp zone - ground clock sigil, gold hour ticks, warped spiral hands (32x32 plane, spins)."


def guardian_totem():
    """Little bell tower on a stone plinth (about 20 px tall), teal runes on every face of the plinth."""
    m = Model("guardian_totem")
    stone = ["ash.1", "ash.2", "ash.3", "ash.4"]
    gold = ["gold.1", "gold.2", "gold.3", "gold.4", "gold.5"]
    rune = grid([
        "aaaaaaaaaa",
        "a5555555a5",
        "a5tT5Tt5a5",
        "a55T55T5a5",
        "a5tT5Tt5a5",
        "a5555555a5",
    ], {"a": "ash.3", "5": "ash.2", "t": "set.2", "T": "set.3"})
    m.add((3, 0, 3), (13, 6, 13), stone, faces=faces(side=rune, up=solid("ash.4"), down=solid("ash.1")),
          name="plinth")
    m.add((4, 6, 4), (12, 7, 12), stone, faces=faces(side=solid("ash.3"), up=solid("ash.4"), down=solid("ash.1")),
          name="step")
    pillar = faces(side=bands(["ash.4", "ash.3", "ash.3", "ash.3", "ash.3", "ash.3", "ash.2", "ash.2"]),
                   up=solid("ash.4"), down=solid("ash.1"))
    for (x, z) in ((4.5, 4.5), (9.5, 4.5), (4.5, 9.5), (9.5, 9.5)):
        m.add((x, 7, z), (x + 2, 15, z + 2), stone, faces=pillar, name="pillar")
    # lintel with a teal band, then a stepped roof with a gold finial
    m.add((4, 15, 4), (12, 17, 12), stone,
          faces=faces(side=bands(["set.3", "set.2"]), up=solid("ash.4"), down=solid("ash.1")), name="lintel")
    m.add((5, 17, 5), (11, 19, 11), stone,
          faces=faces(side=bands(["rust.2", "rust.1"]), up=solid("rust.3"), down=solid("rust.0")), name="roof1")
    m.add((6, 19, 6), (10, 21, 10), stone,
          faces=faces(side=bands(["rust.2", "rust.1"]), up=solid("rust.3"), down=solid("rust.0")), name="roof2")
    m.add((7, 21, 7), (9, 23, 9), gold, name="finial")
    m.add((7.5, 23, 7.5), (8.5, 24, 8.5), gold, faces=faces(side=solid("gold.5"), up=solid("holy.2")), name="tip")
    # bell hanging in the belfry
    bell = faces(side=bands(["gold.4", "gold.3", "gold.3", "gold.2"]), up=solid("gold.4"), down=solid("ink.0"))
    m.add((7, 13.5, 7), (9, 15, 9), gold, faces=bell, name="bell_crown")
    m.add((6.5, 11, 6.5), (9.5, 13.5, 9.5), gold, faces=bell, name="bell")
    m.add((6, 10, 6), (10, 11, 10), gold, faces=faces(side=solid("gold.2"), up=solid("gold.3"), down=solid("ink.0")),
          name="bell_lip")
    m.add((7.6, 9, 7.6), (8.4, 10, 8.4), None, faces=faces(side=solid("gold.1"), down=solid("gold.2")),
          name="clapper")
    m.display = disp(gui_rot=(20, 225, 0), gui_scale=0.6)
    return m, "Guardian Totem zone - stone plinth with teal runes, four pillars, gold bell, rust roof (impostor, upright)."


def blast_trap():
    """16x16 pressure plate with hazard stripes, two red powder kegs, fuse and spark; tilted to the viewer."""
    m = Model("blast_trap")
    st = ["steel.0", "steel.1", "steel.2", "steel.3"]
    stripe = lambda w, h: [["lightning.1" if ((x + y) // 2) % 2 == 0 else "ink.1" for x in range(w)]
                           for y in range(h)]
    top = []
    for y in range(16):
        row = []
        for x in range(16):
            edge = x < 2 or y < 2 or x > 13 or y > 13
            if edge:
                row.append("lightning.1" if ((x + y) // 2) % 2 == 0 else "ink.1")
            elif x in (2, 13) or y in (2, 13):
                row.append("steel.1")
            else:
                row.append("steel.2" if (x + y) % 6 else "steel.1")
        top.append(row)
    m.add((0, 4, 0), (16, 6, 16), st, faces=faces(side=stripe, up=lambda w, h: top, down=solid("steel.0")),
          name="plate")
    keg_side = grid([
        "pPPPp",
        "qGGGq",
        "pPPPd",
        "pPPPd",
        "pPPPd",
        "qGGGq",
        "dpppd",
    ], {"P": "hp.2", "p": "hp.1", "d": "hp.0", "G": "gold.3", "q": "gold.1"})
    for (x0, z0) in ((2.5, 5.5), (8.5, 5.5)):
        for rot in (None, ("y", 45, (x0 + 2.5, 6, z0 + 2.5))):
            m.add((x0, 6, z0), (x0 + 5, 13, z0 + 5), None, rot=rot,
                  faces=faces(side=keg_side, up=grid([
                      "qqqqq",
                      "q000q",
                      "q090q",
                      "q000q",
                      "qqqqq"], {"q": "gold.1", "0": "wood.1", "9": "wood.2"}), down=solid("hp.0")), name="keg")
    # fuse cord between the kegs, rising into a spark
    m.add((5, 13, 7.6), (11, 13.6, 8.4), None, faces=faces(side=solid("leather.1"), up=solid("leather.2"),
          down=solid("leather.0")), name="fuse")
    m.add((10.4, 13.6, 7.6), (11, 15, 8.4), None, faces=faces(side=solid("leather.1"), up=solid("fire.1")),
          name="fuse_up")
    m.add((10, 15, 7.2), (11.4, 16.4, 8.8), None, emission=15, shade=False,
          faces=faces(side=solid("fire.2"), up=solid("lightning.2"), down=solid("fire.1")), name="spark")
    m.add((10.4, 16.4, 7.6), (11, 17.4, 8.4), None, emission=15, shade=False,
          faces=faces(side=solid("lightning.2"), up=solid("holy.2")), name="spark_tip")
    # lifted 6 px: tilted -35 deg the plate's front edge drops 7.9 px and the content places the display 0.1 above
    # the ground at scale 0.7 - unlifted, the hazard-striped plate was buried and only the kegs showed
    m.display = disp(fixed_rot=(-35, 0, 0), fixed_tr=(0, 6, 0), gui_rot=(30, 225, 0), gui_scale=0.6)
    return m, "Blast Trap zone - steel pressure plate with hazard edge, two red powder kegs, lit fuse (tilted to viewer)."


# ---------------------------------------------------------------------------- ultimates
def titan_blade():
    """Colossal black-iron greatsword, 32 long down -Y (tip at y = -8), red resonance cracks, gold-rimmed hilt."""
    m = Model("titan_blade")
    iron = ["ink.1", "ash.0", "ash.1", "ash.2"]

    def blade_face(w, h, mirror=False):
        g = []
        mid = (w - 1) / 2
        for y in range(h):
            row = []
            for x in range(w):
                xx = (w - 1 - x) if mirror else x
                edge = xx == 0 or xx == w - 1
                c = "ash.2" if edge else ("ash.1" if xx < mid else "ash.0")
                # crack: zigzag down the fuller with short branches
                cx = round(mid + (1 if (y // 3) % 2 else -1) * 0.6)
                if xx == cx and y % 11 != 10:
                    c = "hp.3" if y % 4 == 0 else "hp.2"
                elif y % 7 == 3 and abs(xx - cx) == 1:
                    c = "hp.1"
                row.append(c)
            g.append(row)
        return g
    blade = faces(north=lambda w, h: blade_face(w, h, True), south=blade_face, east=solid("ash.2"),
                  west=solid("ash.3"), up=solid("ash.2"), down=solid("ash.1"))
    m.add((5, -2, 7.25), (11, 14, 8.75), iron, faces=blade, emission=6, name="blade")
    m.add((6, -5, 7.4), (10, -2, 8.6), iron, faces=blade, emission=6, name="blade_taper")
    m.add((7, -7, 7.5), (9, -5, 8.5), iron, faces=faces(side=solid("ash.2"), down=solid("ash.3")), name="tip")
    m.add((7.5, -8, 7.6), (8.5, -7, 8.4), iron, faces=faces(side=solid("ash.3"), down=solid("ash.4")), name="tip2")
    gold = ["gold.1", "gold.2", "gold.3", "gold.4"]
    m.add((0, 14, 6.5), (16, 16, 9.5), iron,
          faces=faces(side=lambda w, h: [["gold.4" if (x in (0, w - 1) or y == 0) else "ash.1" for x in range(w)]
                                         for y in range(h)], up=solid("gold.3"), down=solid("ash.0")),
          name="guard")
    m.add((-1, 13.5, 7), (1, 16.5, 9), gold, name="guard_l")
    m.add((15, 13.5, 7), (17, 16.5, 9), gold, name="guard_r")
    m.add((7, 16, 7), (9, 22, 9), None, faces=faces(side=lambda w, h: [["leather.2" if y % 2 else "leather.1"] * w
                                                                    for y in range(h)], up=solid("leather.1")),
          name="grip")
    m.add((6.5, 22, 6.5), (9.5, 24, 9.5), gold, faces=faces(side=bands(["gold.4", "gold.2"]), up=solid("gold.4"),
          down=solid("gold.1")), name="pommel")
    m.add((7.25, 22.75, 6.4), (8.75, 23.25, 9.6), None, emission=12, shade=False,
          faces=faces(side=solid("hp.2")), name="pommel_gem")
    m.display = disp(gui_rot=(0, 0, -45), gui_scale=0.45)
    return m, "Titan's Fall - colossal black-iron greatsword, tip down, red resonance crack, gold-rimmed hilt."


def titan_crater():
    m = Model("titan_crater")
    cracks = [k * 45 + (9 if k % 2 else -7) for k in range(8)]

    def px(dx, dy, r, a):
        ang = math.degrees(a) % 360
        if r >= 15.8:
            return None
        if r >= 13.5:
            return "hp.1@" + str(int(150 - (r - 13.5) * 50))
        for i, c in enumerate(cracks):
            jitter = 6 * math.sin(r * 0.9 + i)
            d = abs(((ang - c - jitter) + 180) % 360 - 180)
            width = 9 - r * 0.35
            if d < width and r > 3:
                return "hp.3" if d < width * 0.35 else ("hp.2" if d < width * 0.7 else "hp.1@230")
        if r < 3.5:
            return "ink.0"
        if r < 6:
            return "ink.1@235"
        if r < 9:
            return "ash.0@215"
        return "ash.1@" + str(int(200 - (r - 9) * 25))
    decal(m, 32, disc_painter(32, px), y=8)
    m.display = disp(**DECAL_DISPLAY)
    return m, "Titan's Fall crater - burnt-out centre, eight radial red cracks, glowing red rim (32x32 ground plane)."


def sky_bow():
    """Translucent green resonance bow 32 wide in the XY plane, drawn and aimed down: curved limbs, gold grip,
    string pulled back to a nock point, a fan of three light arrows pointing at the ground."""
    m = Model("sky_bow")
    lim = {"north": solid("uncommon.2@225"), "south": solid("uncommon.2@225"), "up": solid("uncommon.3@235"),
           "down": solid("uncommon.1@220"), "east": solid("uncommon.1@220"), "west": solid("uncommon.1@220")}
    tipf = dict(lim, north=solid("uncommon.3@235"), south=solid("uncommon.3@235"))
    pts = [(10.5, 6.6), (14.5, 7.4), (18.0, 9.2), (21.0, 12.0), (23.0, 15.5), (23.8, 19.5)]
    for side in (1, -1):
        P = [((8 + (x - 8) * side), y) for (x, y) in pts]
        for i in range(len(P) - 1):
            th = 2.4 if i < 2 else (2.0 if i < 4 else 1.6)
            seg_xy(m, P[i], P[i + 1], th, 7.0, 9.0, tipf if i == len(P) - 2 else lim, "limb", emission=10,
                   shade=False)
        tx, ty = P[-1]
        m.add((tx - 1, ty - 0.5, 6.8), (tx + 1, ty + 1.5, 9.2), None, emission=12, shade=False,
              faces={d: solid("gold.4") for d in DIRS}, name="nock_tip")
    # grip
    m.add((5.5, 4.8, 6.5), (10.5, 8.2, 9.5), None, emission=12, shade=False,
          faces={"north": bands(["gold.4", "gold.3", "gold.2"]), "south": bands(["gold.4", "gold.3", "gold.2"]),
                 "east": solid("gold.2"), "west": solid("gold.3"), "up": solid("gold.4"), "down": solid("gold.1")},
          name="grip")
    m.add((7.25, 5.5, 6.3), (8.75, 7.5, 9.7), None, emission=15, shade=False,
          faces={"north": solid("cyan.4"), "south": solid("cyan.4")}, name="grip_gem")
    # drawn string: tips -> nock point
    nock = (8.0, 25.5)
    strf = {d: solid("holy.2@230") for d in DIRS}
    for side in (1, -1):
        seg_xy(m, (8 + 15.8 * side, 20.0), nock, 0.5, 7.8, 8.2, strf, "string", emission=15, shade=False)
    # three light arrows fanned from the nock
    shaft = {"north": solid("xp.3@235"), "south": solid("xp.3@235"), "east": solid("xp.2@230"),
             "west": solid("xp.2@230"), "down": solid("holy.2"), "up": solid("holy.2")}
    head = {d: solid("holy.2") for d in DIRS}
    head2 = dict(head, north=solid("holy.1"), south=solid("holy.1"))
    fl = {d: solid("uncommon.3@210") for d in DIRS}
    for ang in (0, 17, -17):
        rot = ("z", ang, (nock[0], nock[1], 8)) if ang else None
        x = nock[0]
        m.add((x - 0.5, -1.0, 7.6), (x + 0.5, nock[1], 8.4), None, rot=rot, faces=shaft, emission=15, shade=False,
              name="arrow")
        m.add((x - 1.5, -2.0, 7.4), (x + 1.5, 0.0, 8.6), None, rot=rot, faces=head, emission=15, shade=False,
              name="arrow_head")
        m.add((x - 0.75, -3.5, 7.5), (x + 0.75, -2.0, 8.5), None, rot=rot, faces=head2, emission=15, shade=False,
              name="arrow_point")
        m.add((x - 1.25, nock[1] - 4.0, 7.7), (x + 1.25, nock[1] - 1.0, 8.3), None, rot=rot, faces=fl, emission=12,
              shade=False, name="fletch")
    m.display = disp(gui_rot=(0, 0, 0), gui_scale=0.45)
    return m, "Storm of Arrows - translucent green sky bow drawn and aimed down, gold grip, fan of three light arrows."


def arrow_sigil():
    """Ground sigil: green target rings with eight arrows pointing at the centre (heads, shafts, fletching)."""
    m = Model("arrow_sigil")

    def px(dx, dy, r, a):
        ang = math.degrees(a) % 360
        k = round(ang / 45) % 8
        da = math.radians(abs(((ang - k * 45) + 180) % 360 - 180))
        off = r * math.sin(da)                     # distance from the spoke centre line
        if 6.6 <= r < 9.0 and off < (r - 6.6) * 0.95 + 0.35:
            return "uncommon.3"                    # arrow head, tip pointing inward
        if 9.0 <= r < 12.6 and off < 0.6:
            return "uncommon.2"                    # shaft
        if 11.0 <= r < 12.8 and 0.9 < off < 1.9 and (r - 11.0) > (off - 0.9) * 1.2:
            return "uncommon.2"                    # fletching
        if 14.3 <= r < 15.6:
            return "uncommon.2@235"
        if 13.4 <= r < 14.3:
            return "uncommon.1@170"
        if 4.6 <= r < 5.8:
            return "uncommon.2@235"
        if r < 2.3:
            return "uncommon.3"
        if r < 3.2:
            return "uncommon.1@200"
        if r < 13.4:
            return "uncommon.0@" + str(int(70 + r * 4))
        return None
    decal(m, 32, disc_painter(32, px), y=8)
    m.display = disp(**DECAL_DISPLAY)
    return m, "Storm of Arrows ground sigil - green target rings, eight arrows pointing at the centre (32x32 plane)."


def singularity_core():
    """Black core (three crossed octagonal prisms = a rounded voxel ball) + violet accretion disc tilted 22.5."""
    m = Model("singularity_core")
    blk = {"north": solid("ink.0"), "south": solid("ink.0"), "east": solid("ink.0"), "west": solid("ink.0"),
           "up": solid("ink.1"), "down": solid("ink.0")}
    oct_prism(m, "y", (8, 8), 3.6, 5.0, 11.0, blk, "core")
    oct_prism(m, "x", (8, 8), 3.0, 4.6, 11.4, blk, "core")
    oct_prism(m, "z", (8, 8), 3.0, 4.6, 11.4, blk, "core")

    def disc(dx, dy, r, ang):
        if r < 4.6 or r >= 11.6:
            return None
        spiral = (math.degrees(ang) + r * 30) % 90
        if r < 5.6:
            return "holy.2"                          # hot inner edge right against the black core
        if r >= 10.2:
            return "void.2@235" if spiral < 50 else "vio.4@210"
        if r >= 8.2:
            return "vio.4@225" if spiral < 45 else "void.1@200"
        if r >= 6.4:
            return "void.1@210" if spiral < 40 else "vio.3@190"
        return "vio.5@220"
    m.add((-4, 8, -4), (20, 8, 20), None, rot=("x", 22.5, (8, 8, 8)), emission=15, shade=False,
          faces={"up": disc_painter(24, disc), "down": disc_painter(24, disc)}, name="disc")
    m.display = disp(gui_rot=(20, 30, 0), gui_scale=0.55)
    return m, "Singularity core - rounded black voxel ball, white-hot inner edge, tilted violet accretion disc."


def singularity_ring():
    """Thin ring 16 across, 2 thick, standing in the XY plane: violet / white particle bands streaking inward."""
    m = Model("singularity_ring")
    band = lambda w, h: [[("void.2" if (x + 2 * y) % 5 == 0 else "vio.4") if y == 0 else
                          ("holy.2" if (x + y) % 7 == 0 else "void.1") for x in range(w)] for y in range(h)]
    inner = lambda w, h: [["vio.2" if (x % 3) else "void.0" for x in range(w)] for _ in range(h)]
    R = 7.0
    for rot in (None, ("z", 45, (8, 8, 8))):
        f = faces(side=band, up=band, down=inner)
        m.add((8 - R + 2, 8 + R - 2, 7), (8 + R - 2, 8 + R, 9), None, rot=rot, faces=f, emission=15, shade=False,
              name="top")
        m.add((8 - R + 2, 8 - R, 7), (8 + R - 2, 8 - R + 2, 9), None, rot=rot,
              faces=faces(side=band, up=inner, down=band), emission=15, shade=False, name="bottom")
        m.add((8 - R, 8 - R + 2, 7), (8 - R + 2, 8 + R - 2, 9), None, rot=rot,
              faces=faces(side=band, west=band, east=inner), emission=15, shade=False, name="left")
        m.add((8 + R - 2, 8 - R + 2, 7), (8 + R, 8 + R - 2, 9), None, rot=rot,
              faces=faces(side=band, east=band, west=inner), emission=15, shade=False, name="right")
    m.display = disp(gui_rot=(0, 30, 0), gui_scale=0.7)
    return m, "Singularity ring - thin octagonal violet ring with white particle streaks (three orbit the core)."


def grand_bell():
    """Great golden bell, 24 tall (y -4..20): octagonal crown, engraved waist, hollow flared skirt, steel clapper."""
    m = Model("grand_bell")

    def engraved(w, h):
        g = []
        c = (w - 1) / 2
        for y in range(h):
            row = []
            for x in range(w):
                col = "gold.3" if y < h - 2 else "gold.2"
                if y == 0:
                    col = "gold.4"
                if y == h - 1:
                    col = "gold.1"
                r = math.hypot(x - c, (y - (h - 1) / 2) * 1.1)
                if abs(r - 2.1) < 0.45 or r < 0.7:
                    col = "cyan.4"
                row.append(col)
            g.append(row)
        return g
    sides = lambda rows: {"north": bands(rows), "south": bands(rows), "east": bands(rows), "west": bands(rows)}
    # yoke (crown loops)
    m.add((5, 18.5, 7.25), (11, 20, 8.75), None, faces=dict(sides(["gold.4", "gold.2"]), up=solid("gold.5")),
          name="yoke")
    m.add((7, 17.5, 6), (9, 20.5, 10), None, faces=dict(sides(["gold.4", "gold.3", "gold.2"]), up=solid("gold.5")),
          name="yoke2")
    # dome, shoulder, waist
    oct_prism(m, "y", (8, 8), 3.5, 16, 18, dict(sides(["gold.5", "gold.4"]), up=solid("gold.5")), "dome")
    oct_prism(m, "y", (8, 8), 4.8, 13, 16, dict(sides(["gold.5", "gold.4", "gold.3"]), up=solid("gold.5")), "shoulder")
    oct_prism(m, "y", (8, 8), 5.3, 7, 13, {"north": engraved, "south": engraved, "east": engraved, "west": engraved},
              "waist")
    # sound bow: a raised band, then the flared skirt and the lip
    oct_prism(m, "y", (8, 8), 6.0, 5.5, 7, dict(sides(["gold.5", "gold.3"]), up=solid("gold.4")), "band")
    inside = solid("gold.0")
    oct_ring_y(m, 8, 8, 6.6, 1.0, 1.5, 5.5, dict(sides(["gold.3", "gold.3", "gold.2", "gold.2"])), inside, "skirt")
    oct_ring_y(m, 8, 8, 7.6, 1.4, -2.5, 1.5, dict(sides(["gold.3", "gold.4", "gold.4", "gold.3"]),
               down=solid("gold.2")), inside, "flare")
    oct_ring_y(m, 8, 8, 8.4, 1.4, -4, -2.5, dict(sides(["gold.5", "gold.2"]), down=solid("gold.1"),
               up=solid("gold.4")), inside, "lip")
    m.add((2.5, 5.4, 2.5), (13.5, 5.5, 13.5), None, faces={"down": solid("ink.1")}, name="ceiling")
    # clapper
    m.add((7.5, -1, 7.5), (8.5, 5.4, 8.5), None, faces=dict(sides(["steel.1"]), down=solid("steel.0")),
          name="clapper_rod")
    oct_prism(m, "y", (8, 8), 1.6, -3.5, -1, dict(sides(["steel.3", "steel.2", "steel.1"]), up=solid("steel.2"),
              down=solid("steel.0")), "clapper")
    m.display = disp(gui_rot=(20, 30, 0), gui_scale=0.5)
    return m, "Grand Toll - great golden bell, engraved cyan resonance rings, hollow flared skirt, steel clapper."


def toll_wave():
    m = Model("toll_wave")

    def px(dx, dy, r, a):
        for (r0, w, cols) in ((5.0, 1.6, ("holy.2", "gold.4")), (9.0, 1.5, ("gold.5@210", "gold.3@200")),
                              (13.6, 1.4, ("gold.4@140", "gold.2@120"))):
            d = r - r0
            if 0 <= d < w:
                return cols[0] if d < w / 2 else cols[1]
            if -0.9 <= d < 0:
                return "gold.2@" + str(int(110 * (1 - r0 / 16)) + 30)
        return None
    decal(m, 32, disc_painter(32, px), y=8)
    m.display = disp(**DECAL_DISPLAY)
    return m, "Grand Toll ground wave - three golden sound rings, fading outward (32x32 plane)."


MODELS = {
    "frost_lance": frost_lance, "snare_trap": snare_trap, "time_warp": time_warp,
    "guardian_totem": guardian_totem, "blast_trap": blast_trap,
    "ult/titan_blade": titan_blade, "ult/titan_crater": titan_crater, "ult/sky_bow": sky_bow,
    "ult/arrow_sigil": arrow_sigil, "ult/singularity_core": singularity_core,
    "ult/singularity_ring": singularity_ring, "ult/grand_bell": grand_bell, "ult/toll_wave": toll_wave,
}


def write_items():
    lines = ["# GENERATED by tools/pack/art/skill_fx.py - skill effect displays (ItemDisplay, context FIXED).",
             "# Content: skill display.model / show.display (content/skills/*.yml). Models: resourcepack/models/fx_skills/.",
             "items:",
             "  fx/fireball: {type: generated, texture: {sprite: item/fx_skills/fireball}}"]
    for name in MODELS:
        tex = f"{TEX_DIR}/{name.replace('/', '_')}"
        lines.append(f"  fx/{name}: {{type: model, model: fx_skills/{name}, textures: {{\"0\": {{sprite: {tex}}}}}}}")
    (ROOT / "resourcepack" / "items" / "fx_skills.yml").write_text("\n".join(lines) + "\n", encoding="utf-8")


def preview(name, m, pal):
    from PIL import Image
    views = [render(m, pal, (0, 0, 0)), render(m, pal, (0, 90, 0)), render(m, pal, (30, -35, 0)),
             render(m, pal, (60, 20, 0)), render(m, pal, (-30, 150, 0))]
    W = sum(v.width for v in views) + m.image.width * 4 + 40
    H = max(max(v.height for v in views), m.image.height * 4) + 16
    sheet = Image.new("RGBA", (W, H), (20, 18, 20, 255))
    x = 8
    for v in views:
        sheet.alpha_composite(v, (x, 8))
        x += v.width + 4
    sheet.alpha_composite(m.image.resize((m.image.width * 4, m.image.height * 4), Image.NEAREST), (x + 8, 8))
    PREVIEW.mkdir(parents=True, exist_ok=True)
    out = PREVIEW / f"fx_{name.replace('/', '_')}.png"
    sheet.save(out)
    return out


def main(argv):
    pal = load_palette()
    only = [a for a in argv if not a.startswith("-")]
    write = "--preview" not in argv
    if write and not only:
        write_sprite(f"{TEX_DIR}/fireball", "Fireball projectile - camera-facing white-hot fire orb (billboard).",
                     FIREBALL_KEYS, FIREBALL, "Generated by tools/pack/art/skill_fx.py; edit there and re-run.")
        write_items()
    for name, fn in MODELS.items():
        if only and name.split("/")[-1] not in only and name not in only:
            continue
        m, comment = fn()
        m.build(pal)
        if write:
            write_model(m, MODEL_DIR / f"{name}.json", f"resona:item/fx/{name}")
            p = SPRITES / f"{TEX_DIR}/{name.replace('/', '_')}.yml"
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(m.sprite_text(f"fx/{name} - {comment}").replace(
                "tools/pack/art/weapons_b_models.py", "tools/pack/art/skill_fx.py"), encoding="utf-8")
        out = preview(name, m, pal)
        print(out, f"{len(m.boxes)} elements, atlas {m.size}px")


if __name__ == "__main__":
    main(sys.argv[1:])
