#!/usr/bin/env python3
"""Pet and mount models (docs/modules/diversity_cosmetics.md §8): display-entity creatures, all original.

    python3 tools/pack/art/cosmetic_models.py            # models + textures + items yml + previews
    python3 tools/pack/art/cosmetic_models.py --check    # build in memory only

Writes
    resourcepack/models/pet/<id>.json, <id>_b.json              (pets: two frames)
    resourcepack/models/mount/<id>.json, <id>_a.json, <id>_b.json (mounts: idle + two stride frames)
    resourcepack/textures/item/cosmetic_model/<id>.png          (one atlas per creature, shared by its frames)
    resourcepack/items/cosmetic_models.yml                       (item models pet/*, mount/* and the 3D unlock
                                                                  icons cosmetic/pet/*, cosmetic/mount/*)
    resourcepack/build/previews/cosmetics/models_*.png

Model space: feet on y = 0, facing -Z (north), centred on x = 8. 16 units = 1 block in the item display
(transform NONE draws the model at full size; PetController/MountController scale it). Element coordinates stay
inside -16..32 and rotations on one axis in 22.5 degree steps. Light from above: up faces take the light tone,
undersides the dark one, sides get a lit top row and a shaded bottom row (ART.md §3). No noise: fur, feathers and
plates are drawn with regular patterns only.

The same model is the unlock item's icon (cosmetic/pet/<id>): its gui/ground/hand display transforms are computed
from the bounding box so a 2.5 block mount and a finch both fill an inventory slot.
"""
from __future__ import annotations

import argparse
import json
import math
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(ROOT / "tools" / "pack"))

from PIL import Image, ImageDraw  # noqa: E402

from rpack.palette import Palette  # noqa: E402

MODELS = ROOT / "resourcepack" / "models"
TEXTURES = ROOT / "resourcepack" / "textures" / "item" / "cosmetic_model"
DECL = ROOT / "resourcepack" / "items" / "cosmetic_models.yml"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "cosmetics"
FACES = ("north", "south", "east", "west", "up", "down")
SIDES = ("north", "south", "east", "west")


# ============================================================================================ builder
class Atlas:
    def __init__(self, pal, size):
        self.pal = pal
        self.size = size
        self.img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        self.x = self.y = self.row = 0
        self.cache = {}

    def alloc(self, w, h):
        if self.x + w > self.size:
            self.x, self.y, self.row = 0, self.y + self.row, 0
        if self.y + h > self.size:
            raise ValueError("atlas full")
        r = (self.x, self.y, w, h)
        self.x += w
        self.row = max(self.row, h)
        return r

    def face(self, w, h, fn, key):
        """Paints one face; identical faces (same painter key and size) share atlas space."""
        if key is not None and (key, w, h) in self.cache:
            return self.cache[(key, w, h)]
        r = self.alloc(w, h)
        px = self.img.load()
        for y in range(h):
            for x in range(w):
                ref = fn(x, y, w, h)
                if ref:
                    px[r[0] + x, r[1] + y] = self.pal.rgba(ref)
        if key is not None:
            self.cache[(key, w, h)] = r
        return r


def face_size(frm, to, f):
    dx, dy, dz = (abs(to[i] - frm[i]) for i in range(3))
    return {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy),
            "up": (dx, dz), "down": (dx, dz)}[f]


class Creature:
    """One creature: a shared atlas and several poses (frames) built by the same function."""

    def __init__(self, ident, kind, pal, note, tex=64):
        self.id = ident
        self.kind = kind            # "pet" | "mount"
        self.note = note
        self.atlas = Atlas(pal, tex)
        self.frames: dict[str, list] = {}
        self.cur = None

    def pose(self, name):
        self.cur = []
        self.frames[name] = self.cur

    def box(self, frm, to, paint, faces=FACES, rot=None, name="", glow=0, key=None):
        """paint(face, x, y, w, h) -> palette ref | None. y = 0 is the top edge of a side face; on up/down
        faces y = 0 is the north (front) edge. ``key`` lets identical parts of different poses share texels."""
        el = {"name": name, "from": [round(v, 4) for v in frm], "to": [round(v, 4) for v in to], "faces": {}}
        for v in list(frm) + list(to):
            assert -16 <= v <= 32, f"{self.id}/{name}: coordinate {v} outside -16..32"
        if rot:
            axis, ang, origin = rot
            assert ang in (-45, -22.5, 0, 22.5, 45), f"{self.id}/{name}: angle {ang}"
            if ang:
                el["rotation"] = {"angle": ang, "axis": axis, "origin": [round(v, 4) for v in origin]}
        if glow:
            el["light_emission"] = glow
        uvk = 16 / self.atlas.size
        for f in faces:
            w, h = face_size(frm, to, f)
            tw, th = max(1, int(round(w))), max(1, int(round(h)))
            fk = None if key is None else (key, f)
            r = self.atlas.face(tw, th, lambda x, y, W, H, f=f: paint(f, x, y, W, H), fk)
            x0, y0, rw, rh = r
            el["faces"][f] = {"uv": [x0 * uvk, y0 * uvk, (x0 + rw) * uvk, (y0 + rh) * uvk], "texture": "#0"}
        self.cur.append(el)
        return el

    # ------------------------------------------------------------------ output
    def bbox(self, frame):
        pts = []
        for el in self.frames[frame]:
            f, t = np.array(el["from"], float), np.array(el["to"], float)
            corners = [np.array([a, b, c]) for a in (f[0], t[0]) for b in (f[1], t[1]) for c in (f[2], t[2])]
            if "rotation" in el:
                R = rot_matrix(el["rotation"]["axis"], el["rotation"]["angle"])
                o = np.array(el["rotation"]["origin"], float)
                corners = [R @ (c - o) + o for c in corners]
            pts += corners
        pts = np.array(pts)
        return pts.min(axis=0), pts.max(axis=0)

    def display(self, frame):
        lo, hi = self.bbox(frame)
        c = (lo + hi) / 2 - 8
        size = float(max(hi - lo))

        def ctx(rot, fill, extra=(0, 0, 0)):
            s = min(4.0, fill / size)
            R = euler_xyz(*rot)
            t = -(R @ (c * s)) + np.array(extra)
            t = np.clip(t, -80, 80)
            return {"rotation": list(rot), "translation": [round(float(v), 3) for v in t], "scale": [round(s, 4)] * 3}
        return {
            "gui": ctx((25, 225, 0), 15.0),
            "fixed": ctx((0, 180, 0), 14.0),
            "ground": ctx((0, 0, 0), 7.0, (0, -2, 0)),
            "head": ctx((0, 180, 0), 10.0, (0, 6, 0)),
            "thirdperson_righthand": ctx((0, 90, 0), 7.0, (0, 1, 1)),
            "thirdperson_lefthand": ctx((0, 90, 0), 7.0, (0, 1, 1)),
            "firstperson_righthand": ctx((0, 135, 0), 8.0, (1, 2, 0)),
            "firstperson_lefthand": ctx((0, 135, 0), 8.0, (1, 2, 0)),
        }

    def model(self, frame):
        tex = f"resona:item/cosmetic_model/{self.id}"
        return {
            "credit": "RESONA - authored with tools/pack/art/cosmetic_models.py",
            "texture_size": [self.atlas.size, self.atlas.size],
            "textures": {"0": tex, "particle": tex},
            "elements": self.frames[frame],
            "display": self.display(next(iter(self.frames))),
        }


def rot_matrix(axis, ang):
    a = math.radians(ang)
    c, s = math.cos(a), math.sin(a)
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def euler_xyz(x, y, z):
    return rot_matrix("x", x) @ rot_matrix("y", y) @ rot_matrix("z", z)


# ============================================================================================ painters
def ramp(name, *idx):
    return [f"{name}.{i}" for i in idx]


def shade(r, belly=None, top=None):
    """r: refs dark -> light (2-5). Up = lightest, down = belly or darkest, sides = second lightest with a lit top
    row and a shaded bottom row when the face is 3+ texels tall."""
    n = len(r)
    base = r[-2] if n >= 2 else r[0]
    lit = top or r[-1]
    low = r[max(0, n - 3)]

    def f(face, x, y, w, h):
        if face == "up":
            return lit
        if face == "down":
            return belly or r[0]
        if h >= 3 and y == 0:
            return lit
        if h >= 3 and y == h - 1:
            return low
        return base
    return f


def flat(ref):
    return lambda face, x, y, w, h: ref


def over(paint, marks):
    """marks: {face: callable(x, y, w, h) -> ref | None} drawn on top of ``paint``."""
    def f(face, x, y, w, h):
        m = marks.get(face)
        if m:
            v = m(x, y, w, h)
            if v:
                return v
        return paint(face, x, y, w, h)
    return f


def pts(table):
    """{(x, y): ref} -> mark function (negative x / y count from the right / bottom)."""
    def m(x, y, w, h):
        for (px, py), ref in table.items():
            if (px if px >= 0 else w + px) == x and (py if py >= 0 else h + py) == y:
                return ref
        return None
    return m


def bands(paint, every, ref, faces=SIDES + ("up",), axis="y", offset=0):
    """Regular stripes (tabby fur, beetle plates): every ``every`` texels along ``axis`` of the face."""
    def f(face, x, y, w, h):
        if face in faces:
            v = y if axis == "y" else x
            if (v + offset) % every == 0:
                return ref
        return paint(face, x, y, w, h)
    return f


def eyes_on(face_w, row, gap, iris, glint=None):
    """Two eyes on a head's north face: ``gap`` texels between them, centred."""
    left = (face_w - gap) // 2 - 1

    def m(x, y, w, h):
        if y == row and x in (left, left + gap + 1):
            return iris
        if glint and y == row - 1 and x in (left, left + gap + 1):
            return glint
        return None
    return m


# ============================================================================================ parts
def legs(c, positions, size, height, paint, swing, name="leg", foot=None):
    """Legs hanging from hips at y = height. positions: [(x, z, phase)], phase +1/-1 swings opposite.
    swing: angle for this frame (0 = standing)."""
    sx, sz = size
    for i, (x, z, phase) in enumerate(positions):
        ang = swing * phase
        p = paint if foot is None else over(paint, {s: (lambda X, Y, W, H, fr=foot: fr if Y == H - 1 else None) for s in SIDES})
        c.box((x, 0, z), (x + sx, height, z + sz), p, rot=("x", ang, (x + sx / 2, height, z + sz / 2)),
              name=f"{name}{i}", key=f"{name}")


QUAD = lambda fx, bx, fz, bz: [(fx[0], fz, 1), (fx[1], fz, -1), (bx[0], bz, -1), (bx[1], bz, 1)]  # noqa: E731


def saddle(c, x0, x1, y, z0, z1, leather="leather", trim="gold", blanket=None):
    """Riding saddle on a back at height y: blanket (optional), leather seat with raised cantle and pommel."""
    L = ramp(leather, 1, 2, 3)
    if blanket:
        c.box((x0 - 0.5, y - 1, z0 - 1), (x1 + 0.5, y + 0.25, z1 + 1),
              over(shade(blanket), {s: (lambda X, Y, W, H: blanket[1] if Y == H - 1 and X % 2 == 0 else None) for s in SIDES}),
              name="blanket", key="blanket")
    c.box((x0, y, z0), (x1, y + 1, z1), over(shade(L), {"up": lambda X, Y, W, H: L[1] if X in (0, W - 1) else None}),
          name="seat", key="seat")
    c.box((x0 + 0.5, y + 1, z1 - 1.5), (x1 - 0.5, y + 2.5, z1), shade(L), name="cantle", key="cantle")
    c.box((x0 + 1.5, y + 1, z0), (x1 - 1.5, y + 2, z0 + 1), shade(ramp(trim, 1, 2, 3)), name="pommel", key="pommel")
    c.box((x0 - 0.5, y - 5, (z0 + z1) / 2 - 0.5), (x0, y, (z0 + z1) / 2 + 0.5), flat(f"{leather}.1"), name="strap_l", key="strap")
    c.box((x1, y - 5, (z0 + z1) / 2 - 0.5), (x1 + 0.5, y, (z0 + z1) / 2 + 0.5), flat(f"{leather}.1"), name="strap_r", key="strap")
    c.box((x0 - 1, y - 6, (z0 + z1) / 2 - 1), (x0 - 0.5, y - 4.5, (z0 + z1) / 2 + 1), shade(ramp(trim, 1, 2, 3)), name="stirrup_l", key="stirrup")
    c.box((x1 + 0.5, y - 6, (z0 + z1) / 2 - 1), (x1 + 1, y - 4.5, (z0 + z1) / 2 + 1), shade(ramp(trim, 1, 2, 3)), name="stirrup_r", key="stirrup")


# ============================================================================================ pets
def reedpipe_finch(pal):
    c = Creature("reedpipe_finch", "pet", pal, "round reed finch: ochre back, linen breast, moss crest, wings flap")
    body = ramp("dye_ochre", 1, 2, 3)
    breast = ramp("dye_linen", 1, 2, 3)
    for name, up in (("a", True), ("b", False)):
        c.pose(name)
        c.box((6, 2, 6), (10, 6.5, 11), over(shade(body, belly="dye_linen.2"), {
            "north": lambda x, y, w, h: breast[2] if y >= 1 else None,
            "east": lambda x, y, w, h: breast[1] if x <= 1 and y >= 2 else None,
            "west": lambda x, y, w, h: breast[1] if x >= w - 2 and y >= 2 else None}), name="body", key="body")
        c.box((6.5, 5.5, 4.5), (9.5, 8.5, 7.5), over(shade(body), {
            "north": eyes_on(3, 1, 1, "ink.1", None),
            "east": pts({(1, 1): "ink.1"}), "west": pts({(1, 1): "ink.1"})}), name="head", key="head")
        c.box((7.5, 6.5, 3.5), (8.5, 7.5, 4.5), shade(ramp("dye_ochre", 0, 1, 3)), name="beak", key="beak")
        c.box((7.5, 8.5, 5.5), (8.5, 9.5, 7), shade(ramp("dye_moss", 1, 2, 3)), name="crest", key="crest")
        c.box((7, 3.5, 11), (9, 4.5, 14), over(shade(ramp("wood", 1, 2, 3)), {"up": lambda x, y, w, h: "wood.1" if x == 0 and y % 2 else None}),
              rot=("x", 22.5, (8, 4, 11)), name="tail", key="tail")
        wing = over(shade(ramp("wood", 1, 2, 3)), {s: (lambda x, y, w, h: "dye_ochre.3" if y == 0 else ("wood.1" if x % 2 == 0 else None)) for s in ("east", "west")})
        ang = -45 if up else 22.5
        c.box((5, 3, 6.5), (6, 6, 10.5), wing, rot=("z", ang, (6, 6, 8.5)), name="wing_l", key="wing")
        c.box((10, 3, 6.5), (11, 6, 10.5), wing, rot=("z", -ang, (10, 6, 8.5)), name="wing_r", key="wing")
        c.box((7, 0, 8), (7.5, 2, 8.5), flat("dye_ochre.1"), name="leg_l", key="tarsus")
        c.box((8.5, 0, 8), (9, 2, 8.5), flat("dye_ochre.1"), name="leg_r", key="tarsus")
    return c


def meadow_lamb(pal):
    c = Creature("meadow_lamb", "pet", pal, "lamb: linen wool in ring tufts, dark face and legs, floppy ears")
    wool = ramp("dye_linen", 1, 2, 3)
    face = ramp("hair_dark", 1, 2, 3)

    def tufts(paint):
        return over(paint, {s: (lambda x, y, w, h: "dye_linen.1" if (x + 2 * (y // 2)) % 4 == 0 and y % 2 == 1 else None) for s in SIDES + ("up",)})
    for name, sw in (("a", 22.5), ("b", -22.5)):
        c.pose(name)
        c.box((5, 4, 5), (11, 9, 13), tufts(shade(wool, belly="dye_linen.1")), name="body", key="body")
        c.box((6, 7, 2), (10, 11, 6), over(shade(face), {"north": eyes_on(4, 1, 2, "dye_linen.3", None)}), name="head", key="head")
        c.box((5.5, 10, 3), (10.5, 12, 6.5), tufts(shade(wool)), name="topknot", key="topknot")
        c.box((4.5, 8.5, 3.5), (6, 9.5, 5.5), shade(face), rot=("z", 22.5, (6, 9.5, 4.5)), name="ear_l", key="ear")
        c.box((10, 8.5, 3.5), (11.5, 9.5, 5.5), shade(face), rot=("z", -22.5, (10, 9.5, 4.5)), name="ear_r", key="ear")
        c.box((7, 7, 13), (9, 9, 14.5), tufts(shade(wool)), name="tail", key="tail")
        legs(c, QUAD((5.5, 9), (5.5, 9), 5.5, 10.5), (1.5, 1.5), 4.5, shade(face), sw, foot="hair_dark.0")
    return c


def clockwork_beetle(pal):
    c = Creature("clockwork_beetle", "pet", pal, "clockwork beetle: domed bronze shell split by a rivet seam, gear on the back, steel legs")
    shell = ramp("bronze", 1, 2, 3)
    for name, sw in (("a", 22.5), ("b", -22.5)):
        c.pose(name)
        c.box((4.5, 1.5, 5), (11.5, 5, 13), over(shade(shell, belly="steel.1"), {
            "up": lambda x, y, w, h: "bronze.0" if x == w // 2 else ("gold.4" if (x, y) in ((1, 1), (w - 2, 1)) else None),
            "south": lambda x, y, w, h: "bronze.0" if x == w // 2 else None,
            "east": lambda x, y, w, h: "gold.3" if y == 1 and x % 3 == 1 else None,
            "west": lambda x, y, w, h: "gold.3" if y == 1 and x % 3 == 1 else None}), name="shell", key="shell")
        c.box((5.5, 5, 6.5), (10.5, 6, 11.5), shade(ramp("bronze", 1, 2, 3)), name="dome", key="dome")
        c.box((6.5, 6, 8), (9.5, 7, 10), over(shade(ramp("gold", 2, 3, 4)), {"up": lambda x, y, w, h: "gold.1" if (x + y) % 2 == 0 else None}), name="gear", key="gear")
        c.box((6, 2, 2.5), (10, 4.5, 5), over(shade(ramp("steel", 1, 2, 3)), {"north": eyes_on(4, 1, 2, "cyan.4", None)}), name="head", key="head")
        c.box((6.5, 4.5, 1), (7, 5, 3), flat("steel.3"), rot=("x", 22.5, (6.75, 4.5, 3)), name="antenna_l", key="antenna")
        c.box((9, 4.5, 1), (9.5, 5, 3), flat("steel.3"), rot=("x", 22.5, (9.25, 4.5, 3)), name="antenna_r", key="antenna")
        for i, z in enumerate((6, 8.5, 11)):
            ph = 1 if i % 2 == 0 else -1
            c.box((3.5, 0, z), (4.5, 2, z + 1), flat("steel.1"), rot=("x", sw * ph, (4, 2, z + 0.5)), name=f"legl{i}", key="bleg")
            c.box((11.5, 0, z), (12.5, 2, z + 1), flat("steel.1"), rot=("x", -sw * ph, (12, 2, z + 0.5)), name=f"legr{i}", key="bleg")
    return c


def rust_moth(pal):
    c = Creature("rust_moth", "pet", pal, "rust moth: furred rust body, broad ash wings with copper eye spots, feather antennae")
    for name, up in (("a", True), ("b", False)):
        c.pose(name)
        c.box((7, 2.5, 6), (9, 5, 12), over(shade(ramp("rust", 1, 2, 3)), {
            s: (lambda x, y, w, h: "rust.1" if (x + y) % 3 == 0 and y > 0 else None) for s in ("east", "west")}), name="body", key="body")
        c.box((6.5, 3, 4), (9.5, 6, 6.5), over(shade(ramp("rust", 1, 2, 3)), {"north": eyes_on(3, 1, 1, "ink.1", None)}), name="head", key="head")
        c.box((6.5, 6, 3.5), (7, 9, 4.5), flat("ash.3"), rot=("z", 22.5, (7, 6, 4)), name="feeler_l", key="feeler")
        c.box((9, 6, 3.5), (9.5, 9, 4.5), flat("ash.3"), rot=("z", -22.5, (9, 6, 4)), name="feeler_r", key="feeler")

        def wing(face, x, y, w, h):
            if face in ("up", "down"):
                spot = (x - w * 0.55) ** 2 + (y - h * 0.45) ** 2
                if spot <= 1.3:
                    return "rust.3" if face == "up" else "rust.2"
                if spot <= 3.2:
                    return "ink.2"
                if y == 0:
                    return "ash.4" if face == "up" else "ash.2"
                if x == w - 1 or y == h - 1:
                    return "ash.1"
                return "ash.3" if face == "up" else "ash.2"
            return "ash.1"
        ang = 45 if up else -22.5
        c.box((1, 4.5, 4.5), (7, 5, 11), wing, rot=("z", -ang, (7, 4.75, 8)), name="wing_l", key="wingl")
        c.box((9, 4.5, 4.5), (15, 5, 11), lambda f, x, y, w, h: wing(f, w - 1 - x, y, w, h), rot=("z", ang, (9, 4.75, 8)), name="wing_r", key="wingr")
    return c


def glass_gecko(pal):
    c = Creature("glass_gecko", "pet", pal, "glass gecko: clear cyan glass with a darker spine, prism spots, sticky toes")
    glass = ["cyan.2@210", "cyan.3@200", "cyan.4@190", "cyan.5@200"]
    for name, sw in (("a", 22.5), ("b", -22.5)):
        c.pose(name)
        body = over(shade(glass, belly="cyan.2@220"), {
            "up": lambda x, y, w, h: "cyan.1@230" if x == w // 2 else ("legendary.3" if (x, y) in ((1, 2), (w - 2, 5)) else None)})
        c.box((6, 1, 5), (10, 3, 11), body, name="body", key="body")
        c.box((6.5, 1, 2), (9.5, 3, 5), over(shade(glass), {"north": eyes_on(3, 0, 1, "ink.1", None),
                                                           "east": pts({(0, 0): "ink.1"}), "west": pts({(-1, 0): "ink.1"})}), name="head", key="head")
        c.box((7, 1, 11), (9, 2.5, 14), shade(glass), name="tail0", key="tail0")
        c.box((7.5, 1, 14), (8.5, 2, 17), shade(glass), rot=("y", 22.5 if name == "a" else -22.5, (8, 1.5, 14)), name="tail1", key="tail1")
        for i, (x, z, ph) in enumerate(QUAD((4.5, 10), (4.5, 10), 5.5, 9.5)):
            c.box((x, 0, z), (x + 1.5, 1.5, z + 1), over(shade(glass), {"down": lambda *a: "cyan.4@230"}),
                  rot=("y", sw * ph, (x + 0.75, 0.75, z + 0.5)), name=f"leg{i}", key="gleg")
    return c


def frost_owlet(pal):
    c = Creature("frost_owlet", "pet", pal, "frost owlet: round snow-white chick, frost-blue barring, big amber eyes, tufted ears")
    snow = ["hair_grey.2", "hair_grey.3", "physical.1", "physical.2"]
    for name, up in (("a", True), ("b", False)):
        c.pose(name)
        bar = lambda x, y, w, h: "dye_slate.3" if y % 3 == 2 and (x + y) % 2 == 0 else None  # noqa: E731
        c.box((5, 1.5, 5), (11, 8, 11), over(shade(snow, belly="hair_grey.3"), {"east": bar, "west": bar, "south": bar}), name="body", key="body")

        def face(x, y, w, h):
            if y == 2 and x in (1, 4):
                return "lightning.1"
            if y == 2 and x in (2, 3):
                return "physical.1"
            if y in (1, 3) and x in (1, 4):
                return "ink.1"
            if y == 3 and x in (2, 3):
                return "lightning.0"
            return None
        c.box((5, 5, 4.5), (11, 9, 5), over(flat("physical.2"), {"north": face}), name="mask", key="mask")
        c.box((5, 8, 6), (6, 9.5, 7), flat("hair_grey.2"), name="tuft_l", key="tuft")
        c.box((10, 8, 6), (11, 9.5, 7), flat("hair_grey.2"), name="tuft_r", key="tuft")
        wing = over(shade(["hair_grey.2", "hair_grey.3", "physical.1"]), {s: bar for s in ("east", "west")})
        ang = -45 if up else 0
        c.box((4, 2.5, 6), (5, 7, 10.5), wing, rot=("z", ang, (5, 7, 8)), name="wing_l", key="wing")
        c.box((11, 2.5, 6), (12, 7, 10.5), wing, rot=("z", -ang, (11, 7, 8)), name="wing_r", key="wing")
        c.box((6.5, 0, 6), (7.5, 1.5, 7.5), flat("lightning.0"), name="foot_l", key="foot")
        c.box((8.5, 0, 6), (9.5, 1.5, 7.5), flat("lightning.0"), name="foot_r", key="foot")
    return c


def lantern_toad(pal):
    c = Creature("lantern_toad", "pet", pal, "lantern toad: squat ash-and-moss toad whose throat sac glows like a lamp")
    skin = ["ash.1", "dye_moss.1", "dye_moss.2", "dye_moss.3"]
    for name, puff in (("a", False), ("b", True)):
        c.pose(name)
        warts = lambda x, y, w, h: "ash.2" if (x * 3 + y * 5) % 7 == 0 else None  # noqa: E731
        c.box((4.5, 1, 5), (11.5, 5, 12), over(shade(skin, belly="dye_linen.1"), {"up": warts, "east": warts, "west": warts}), name="body", key="body")
        c.box((5, 3, 3), (11, 6, 6), over(shade(skin), {"north": lambda x, y, w, h: "ash.1" if y == h - 1 and 1 <= x < w - 1 else None}), name="head", key="head")
        for x0 in (5, 9):
            c.box((x0, 6, 3.5), (x0 + 2, 7.5, 5.5), over(shade(skin), {"north": pts({(0, 0): "lightning.1", (1, 0): "ink.1"})}), name=f"eye{x0}", key="eye")
        g = 1.0 if puff else 0.0
        c.box((6 - g / 2, 1 - g / 2, 3.5 - g), (10 + g / 2, 3.2 + g / 2, 5.5), over(flat("lightning.1"), {
            "north": lambda x, y, w, h: "lightning.2" if (x, y) == (1, 0) else None, "down": lambda *a: "lightning.0"}),
              name="sac", glow=15 if puff else 9, key=f"sac{name}")
        c.box((3.5, 0, 4), (5.5, 2, 7), shade(skin), name="arm_l", key="arm")
        c.box((10.5, 0, 4), (12.5, 2, 7), shade(skin), name="arm_r", key="arm")
        c.box((3, 0, 9), (5.5, 2.5, 13), shade(skin), name="thigh_l", key="thigh")
        c.box((10.5, 0, 9), (13, 2.5, 13), shade(skin), name="thigh_r", key="thigh")
    return c


def drift_jelly(pal):
    c = Creature("drift_jelly", "pet", pal, "abyss drift jelly: violet glass bell with a glowing rim, four trailing ribbons that sway")
    bell = ["vio.2@190", "vio.3@180", "vio.4@170", "vio.5@190"]
    for name, sway in (("a", 22.5), ("b", -22.5)):
        c.pose(name)
        c.box((4.5, 7, 4.5), (11.5, 12, 11.5), over(shade(bell, belly="vio.1@200"), {
            s: (lambda x, y, w, h: "void.2" if y == h - 1 else ("vio.5@220" if (x + y) % 4 == 0 and y < h - 1 else None)) for s in SIDES}),
              name="bell", glow=6, key="bell")
        c.box((5.5, 12, 5.5), (10.5, 13, 10.5), shade(bell), name="crown", glow=6, key="crown")
        c.box((6.5, 8, 6.5), (9.5, 10.5, 9.5), shade(["void.0@220", "void.1@220", "void.2@230"]), name="core", glow=12, key="core")
        for i, (x, z) in enumerate(((5.5, 5.5), (9.5, 5.5), (5.5, 9.5), (9.5, 9.5))):
            ph = 1 if i in (0, 3) else -1
            rib = over(flat("vio.4@170"), {s: (lambda X, Y, W, H: "void.2@200" if Y % 3 == 0 else None) for s in SIDES})
            c.box((x, 1.5, z), (x + 1, 7, z + 1), rib, rot=("x", sway * ph, (x + 0.5, 7, z + 0.5)), name=f"ribbon{i}", glow=4, key="ribbon")
    return c


def belfry_dove(pal):
    c = Creature("belfry_dove", "pet", pal, "belfry dove: slate-grey dove, iridescent green-violet neck, tiny brass bell on a red cord")
    grey = ramp("dye_slate", 1, 2, 3)
    for name, up in (("a", True), ("b", False)):
        c.pose(name)
        c.box((6, 2, 6), (10, 6, 12), over(shade(grey, belly="dye_slate.2"), {
            "north": lambda x, y, w, h: ("set.1" if (x + y) % 2 else "epic.1") if y <= 1 else None}), name="body", key="body")
        c.box((6.5, 5, 4), (9.5, 8, 7), over(shade(grey), {"north": eyes_on(3, 1, 1, "hp.1", None),
                                                          "east": pts({(1, 1): "ink.1"}), "west": pts({(1, 1): "ink.1"})}), name="head", key="head")
        c.box((7.5, 6, 3), (8.5, 6.8, 4), flat("dye_slate.0"), name="beak", key="beak")
        c.box((6.5, 4.2, 5.2), (9.5, 4.7, 6.2), flat("hp.1"), name="cord", key="cord")
        c.box((7.5, 3, 4.8), (8.5, 4.2, 5.8), shade(ramp("gold", 2, 3, 4)), name="bell", key="bell")
        c.box((6.5, 3.5, 12), (9.5, 4.5, 15), over(shade(grey), {"up": lambda x, y, w, h: "hair_dark.2" if y == h - 1 else None}), name="tail", key="tail")
        wing = over(shade(grey), {s: (lambda x, y, w, h: "hair_dark.2" if x in (w - 1, w - 2) and y >= 1 else None) for s in ("east", "west")})
        ang = -45 if up else 22.5
        c.box((5, 3, 6.5), (6, 6, 12), wing, rot=("z", ang, (6, 6, 9)), name="wing_l", key="wing")
        c.box((10, 3, 6.5), (11, 6, 12), wing, rot=("z", -ang, (10, 6, 9)), name="wing_r", key="wing")
        c.box((7, 0, 8), (7.5, 2, 8.5), flat("hp.1"), name="leg_l", key="tarsus")
        c.box((8.5, 0, 8), (9, 2, 8.5), flat("hp.1"), name="leg_r", key="tarsus")
    return c


def harbor_cat(pal):
    c = Creature("harbor_cat", "pet", pal, "harbor cat: ginger tabby with a white bib and socks, tail held up in a hook")
    fur = ramp("dye_ochre", 1, 2, 3)
    for name, sw in (("a", 22.5), ("b", -22.5)):
        c.pose(name)
        tabby = lambda paint: bands(paint, 3, "rust.2", faces=("east", "west", "up"), axis="x")  # noqa: E731
        c.box((6, 3.5, 5), (10, 7, 13), tabby(shade(fur, belly="dye_linen.3")), name="body", key="body")
        c.box((5.5, 5.5, 1.5), (10.5, 9.5, 5.5), over(shade(fur), {
            "north": lambda x, y, w, h: "xp.2" if y == 1 and x in (1, w - 2) else ("dye_linen.3" if y >= 2 and 1 <= x <= w - 2 else None),
            "up": lambda x, y, w, h: "rust.2" if x in (1, 3) and y < 2 else None}), name="head", key="head")
        c.box((7, 6, 1), (9, 7.5, 1.5), over(flat("dye_linen.3"), {"north": pts({(0, 0): "cloth.3", (1, 0): "cloth.3"})}), name="muzzle", key="muzzle")
        c.box((6, 9.5, 3), (7.5, 11, 4), shade(fur), name="ear_l", key="ear")
        c.box((8.5, 9.5, 3), (10, 11, 4), shade(fur), name="ear_r", key="ear")
        c.box((7.5, 6, 12.5), (8.5, 12, 13.5), bands(shade(fur), 2, "rust.2"), rot=("x", 22.5, (8, 6, 13)), name="tail", key="tail")
        c.box((7.5, 11, 13.8), (8.5, 12, 15.8), over(shade(fur), {"north": lambda x, y, w, h: "rust.2"}), name="tail_tip", key="tailtip")
        legs(c, QUAD((6, 8.75), (6, 8.75), 5.5, 11), (1.25, 1.25), 4, shade(fur), sw, foot="dye_linen.3")
    return c


# ============================================================================================ mounts
def stride_set(c, build):
    """Mounts: idle pose (legs straight) + stride a / b (diagonal pairs swapped)."""
    for name, sw in (("idle", 0), ("a", 22.5), ("b", -22.5)):
        c.pose(name)
        build(sw)


def reed_ram(pal):
    c = Creature("reed_ram", "mount", pal, "reed ram: shaggy linen fleece, heavy curled horns bound with reed cord, moss blanket", tex=128)
    wool = ramp("dye_linen", 0, 1, 2, 3)
    horn = ramp("parch", 1, 2, 3, 4)

    def fleece(paint):
        return over(paint, {s: (lambda x, y, w, h: "dye_linen.1" if (x + 2 * (y // 2)) % 4 == 0 and y % 2 == 1 else None) for s in SIDES + ("up",)})

    def build(sw):
        c.box((3, 9, -2), (13, 17, 18), fleece(shade(wool, belly="dye_linen.0")), name="body", key="body")
        c.box((4.5, 12, -7), (11.5, 18, -1), fleece(shade(wool)), name="neck", key="neck")
        c.box((5, 14, -12), (11, 19, -6), over(shade(ramp("hair_brown", 1, 2, 3)), {
            "north": lambda x, y, w, h: ("ink.1" if y == 1 and x in (0, w - 1) else ("hair_brown.0" if y == h - 1 and 2 <= x <= 3 else None))}),
              name="head", key="head")
        c.box((5.5, 19, -10), (10.5, 20.5, -6), fleece(shade(wool)), name="forelock", key="forelock")
        ridged = over(shade(horn), {s: (lambda x, y, w, h: "parch.1" if (x + y) % 2 == 0 and 0 < y < h - 1 else None) for s in SIDES})
        for side, x0, s in (("l", 3, -1), ("r", 11, 1)):
            # horn: rises from the crown, sweeps back, curls down beside the cheek and forward again
            c.box((x0, 18, -9), (x0 + 2, 20.5, -5), ridged, name=f"horn_base_{side}", key="hornbase")
            c.box((x0 + s * 1, 15, -5.5), (x0 + 2 + s * 1, 20, -3), ridged, name=f"horn_back_{side}", key="hornback")
            c.box((x0 + s * 1, 13, -8), (x0 + 2 + s * 1, 15.5, -4), ridged, name=f"horn_curl_{side}", key="horncurl")
            c.box((x0 + s * 1, 15.5, -8), (x0 + 2 + s * 1, 16.5, -7), flat("parch.4"), name=f"horn_tip_{side}", key="horntip")
            c.box((x0 - 0.25, 18.5, -7.25), (x0 + 2.25, 19.25, -6.5), flat("dye_moss.2"), name=f"cord_{side}", key="cord")
        c.box((6.5, 11, 17), (9.5, 15, 20), fleece(shade(wool)), name="tail", key="tail")
        legs(c, QUAD((4, 9.5), (4, 9.5), 0, 13), (2.5, 2.5), 9.5, over(shade(ramp("hair_brown", 1, 2, 3)), {}), sw, foot="ink.2")
        saddle(c, 4, 12, 17, 2, 10, blanket=ramp("dye_moss", 1, 2, 3))
    stride_set(c, build)
    return c


def mire_buffalo(pal):
    c = Creature("mire_buffalo", "mount", pal, "mire buffalo: slate-black hide caked with peat on the legs, sweeping horns, brass nose ring", tex=128)
    hide = ["ash.0", "ash.1", "dye_slate.1", "dye_slate.2"]
    horn = ramp("ash", 2, 3, 4)

    def build(sw):
        c.box((2.5, 9, -3), (13.5, 18, 19), over(shade(hide, belly="ash.0"), {
            "up": lambda x, y, w, h: "dye_slate.3" if x == w // 2 and y % 3 == 0 else None}), name="body", key="body")
        c.box((3.5, 12, -4), (12.5, 19, 4), shade(hide), name="hump", key="hump")
        c.box((4.5, 10, -11), (11.5, 16, -3), over(shade(hide), {
            "north": lambda x, y, w, h: ("ink.1" if y == 1 and x in (0, w - 1) else ("dye_slate.3" if y >= h - 2 and 2 <= x <= w - 3 else None))}),
              name="head", key="head")
        c.box((6, 9.25, -11.25), (10, 10.25, -10.75), shade(ramp("gold", 2, 3, 4)), name="ring", key="ring")
        c.box((-3, 15, -8), (4.5, 16.5, -6), over(shade(horn), {"up": lambda x, y, w, h: "ash.2" if x % 3 == 0 else None}), rot=("z", -22.5, (4.5, 15.75, -7)), name="horn_l", key="horn")
        c.box((11.5, 15, -8), (19, 16.5, -6), over(shade(horn), {"up": lambda x, y, w, h: "ash.2" if x % 3 == 0 else None}), rot=("z", 22.5, (11.5, 15.75, -7)), name="horn_r", key="horn")
        c.box((7.5, 8, 18.5), (8.5, 16, 19.5), flat("ash.1"), rot=("x", 22.5, (8, 16, 19)), name="tail", key="tail")
        legs(c, QUAD((3.5, 9.5), (3.5, 9.5), -1, 15), (3, 3), 9.5,
             over(shade(hide), {s: (lambda x, y, w, h: "hair_brown.1" if y >= h - 4 else None) for s in SIDES}), sw, foot="hair_brown.0")
        saddle(c, 4, 12, 18, 5, 13, leather="leather", trim="bronze")
    stride_set(c, build)
    return c


def dune_strider(pal):
    c = Creature("dune_strider", "mount", pal, "dune strider: tall sand runner bird, ochre plumage, prism-glass crest, long scaled legs", tex=128)
    plume = ramp("dye_ochre", 1, 2, 3)
    scale_leg = ramp("bronze", 1, 2, 3)

    def build(sw):
        c.box((4, 13, 0), (12, 20, 14), over(shade(plume, belly="dye_linen.1"), {
            s: (lambda x, y, w, h: "dye_ochre.1" if (x + y) % 3 == 0 and y > 0 else None) for s in ("east", "west")}), name="body", key="body")
        c.box((6, 18, -4), (10, 26, 1), shade(plume), rot=("x", -22.5, (8, 18, -1.5)), name="neck", key="neck")
        c.box((5.5, 25, -8), (10.5, 29, -2), over(shade(plume), {"east": pts({(1, 1): "ink.1"}), "west": pts({(-2, 1): "ink.1"})}), name="head", key="head")
        c.box((7, 25.5, -12), (9, 27, -8), shade(ramp("bronze", 1, 2, 3)), name="beak", key="beak")
        c.box((7.5, 29, -6), (8.5, 32, -2), over(flat("cyan.4@210"), {s: (lambda x, y, w, h: "legendary.3@220" if y == 0 else None) for s in SIDES}), name="crest", glow=4, key="crest")
        c.box((3, 15, 1), (4, 19, 12), bands(shade(plume), 2, "dye_ochre.1", faces=("east", "west"), axis="x"), name="wing_l", key="wing")
        c.box((12, 15, 1), (13, 19, 12), bands(shade(plume), 2, "dye_ochre.1", faces=("east", "west"), axis="x"), name="wing_r", key="wing")
        c.box((5, 15, 13), (11, 21, 18), over(shade(plume), {"up": lambda x, y, w, h: "dye_ochre.1" if x % 2 == 0 else None}), rot=("x", 22.5, (8, 18, 13)), name="tail", key="tail")
        legs(c, [(5, 6, 1), (9, 6, -1)], (2, 2), 13.5,
             over(shade(scale_leg), {s: (lambda x, y, w, h: "bronze.1" if y % 3 == 2 else None) for s in SIDES}), sw * 1.0, foot="bronze.0")
        for i, (x, ph) in enumerate(((4.5, 1), (8.5, -1))):
            ang = sw * ph
            c.box((x, 0, 4), (x + 3, 1, 8.5), shade(scale_leg), rot=("x", ang, (x + 1.5, 13.5, 7)), name=f"foot{i}", key="foot")
        saddle(c, 4.5, 11.5, 20, 3, 10, leather="leather", trim="gold", blanket=ramp("hp", 0, 1, 2))
    stride_set(c, build)
    return c


def clockwork_stag(pal):
    c = Creature("clockwork_stag", "mount", pal, "clockwork stag: slender copper-plated deer on dark steel legs, verdigris patina, "
                 "wide branching copper antlers with gold tips and cog burrs, cyan core lamp in the chest", tex=128)
    plate = ramp("rust", 1, 2, 3)               # oxidised copper plates (the brass horse is bright gold: no mix-up)
    frame = ramp("steel", 0, 1, 2)              # dark gunmetal frame and legs
    horn = ramp("rust", 2, 3)                   # antler copper, lit top
    tip = "gold.4"

    def patina(paint):
        # verdigris flecks along the plate seams
        return over(paint, {s: (lambda x, y, w, h: "dye_moss.3" if (x * 3 + y * 5) % 11 == 0 and 0 < y < h - 1 else None)
                            for s in SIDES + ("up",)})

    def build(sw):
        # slim deer body, higher at the shoulder than the rump, steel rib seams between the copper plates
        c.box((4, 11, 0), (12, 17, 15), patina(over(shade(plate, belly="steel.1"), {
            s: (lambda x, y, w, h: "steel.1" if x % 4 == 0 and 1 <= y <= h - 2 else ("gold.4" if y == 1 and x % 4 == 2 else None))
            for s in ("east", "west")})), name="body", key="body")
        c.box((4.5, 15, 0.5), (11.5, 18, 6), patina(shade(plate)), name="withers", key="withers")
        c.box((6, 12, -0.5), (10, 15, 0), over(flat("cyan.3"), {"north": lambda x, y, w, h: "cyan.5" if (x, y) == (1, 1) else None}),
              name="core", glow=14, key="core")
        def hbox(frm, to, paint, rot=None, **kw):
            # head group sits a little lower than drawn so the short neck carries it
            dy = -1.5
            frm, to = (frm[0], frm[1] + dy, frm[2]), (to[0], to[1] + dy, to[2])
            if rot:
                rot = (rot[0], rot[1], (rot[2][0], rot[2][1] + dy, rot[2][2]))
            c.box(frm, to, paint, rot=rot, **kw)

        # upright, slender neck; small wedge head with a short muzzle (a deer, not a long horse face)
        c.box((6, 16, -3.5), (10, 22.5, 0.5), patina(shade(plate)), rot=("x", -22.5, (8, 16, -1.5)), name="neck", key="neck")
        hbox((6, 22, -8), (10, 26, -3), over(shade(plate), {
            "east": pts({(1, 1): tip}), "west": pts({(-2, 1): tip}),
            "north": lambda x, y, w, h: "steel.1" if y == h - 1 else None}), name="head", key="head")
        hbox((6.75, 22, -11), (9.25, 24.5, -8), over(shade(ramp("rust", 0, 1, 2)), {"north": lambda x, y, w, h: "ink.1" if y == 1 and x in (0, w - 1) else None}),
              name="muzzle", key="muzzle")
        # ears stick out sideways under the rack
        hbox((3, 24.5, -5.5), (6, 25.5, -4.5), shade(plate), rot=("z", -22.5, (6, 25, -5)), name="ear_l", key="ear")
        hbox((10, 24.5, -5.5), (13, 25.5, -4.5), shade(plate), rot=("z", 22.5, (10, 25, -5)), name="ear_r", key="ear")
        beam = shade(horn, top="rust.3")
        cap = flat(tip)
        cog = over(shade(ramp("bronze", 1, 2, 3)), {f: (lambda x, y, w, h: "gold.4" if (x + y) % 2 == 0 else None) for f in SIDES + ("up",)})
        for side, x0, s in (("l", 6, -1), ("r", 9, 1)):
            # wide branching rack: a cog burr on the crown, a beam that sweeps out and up, brow tine forward,
            # a long outer tine and a forked crown - the silhouette reads as antlers from any side
            hbox((x0 - 0.5, 26, -6.5), (x0 + 1.5, 27, -4.5), cog, name=f"burr_{side}", key="burr")
            o1 = (x0 + 0.5, 26.5, -5.5)
            hbox((x0, 26.5, -6), (x0 + 1, 31, -5), beam, rot=("z", -45 * s, o1), name=f"beam_lo_{side}", key="beamlo")
            bx = x0 + 0.5 + s * 3.2          # end of the lower beam (4.5 long at 45 degrees)
            hbox((bx - 0.5, 29.5, -6), (bx + 0.5, 32, -5), beam, rot=("z", -22.5 * s, (bx, 29.5, -5.5)), name=f"beam_hi_{side}", key="beamhi")
            hbox((x0 + s * 1.2, 27.5, -9.5), (x0 + s * 1.2 + 1, 28.5, -6), beam, rot=("x", 22.5, (x0 + s * 1.2 + 0.5, 28, -6)),
                  name=f"brow_{side}", key="brow")
            ox0, ox1 = (bx - 3.5, bx) if s < 0 else (bx, bx + 3.5)
            hbox((ox0, 29, -6), (ox1, 30, -5), beam, rot=("z", -22.5 * s, (bx, 29.5, -5.5)), name=f"outer_{side}", key="outer")
            tx = bx - 3.6 if s < 0 else bx + 2.6
            hbox((tx, 30.2, -6), (tx + 1, 31.2, -5), cap, name=f"outer_tip_{side}", key="outertip")
            hbox((bx + s * 0.6 - 0.5, 31.2, -7.5), (bx + s * 0.6 + 0.5, 32, -6), cap, name=f"fork_{side}", key="fork")
        # short upturned tail with a pale underside (white flag)
        c.box((7, 15, 14.5), (9, 18, 16.5), over(shade(plate), {"down": lambda x, y, w, h: "dye_linen.3", "south": lambda x, y, w, h: "dye_linen.2" if y >= h - 1 else None}),
              rot=("x", -22.5, (8, 16, 15)), name="tail", key="tail")
        # long thin legs, copper knee caps, dark hooves
        legs(c, QUAD((4.5, 10), (4.5, 10), 0.5, 12.5), (1.5, 1.5), 11,
             over(shade(frame), {s: (lambda x, y, w, h: "rust.3" if y in (4, 5) else None) for s in SIDES}), sw, foot="ink.1")
        saddle(c, 4.5, 11.5, 17, 3, 10, leather="leather", trim="gold", blanket=ramp("dye_moss", 1, 2, 3))
    stride_set(c, build)
    return c


def frost_wolf(pal):
    c = Creature("frost_wolf", "mount", pal, "frost wolf: white mane over a frost-grey coat, black lips, pale blue eyes, low wolf saddle", tex=128)
    coat = ["dye_slate.2", "hair_grey.2", "physical.1", "physical.2"]
    mane = ["physical.0", "physical.1", "physical.2"]

    def build(sw):
        c.box((3.5, 8.5, 0), (12.5, 15.5, 18), over(shade(coat, belly="dye_slate.2"), {
            "up": lambda x, y, w, h: "dye_slate.2" if x in (w // 2 - 1, w // 2) and y > 6 else None}), name="body", key="body")
        c.box((2.5, 9, -4), (13.5, 18, 5), over(shade(mane), {s: (lambda x, y, w, h: "hair_grey.2" if x % 3 == 1 and y > 1 else None) for s in SIDES + ("up",)}), name="mane", key="mane")
        c.box((5, 11, -10), (11, 17, -4), over(shade(coat), {"north": lambda x, y, w, h: ("frost.1" if y == 2 and x in (1, w - 2) else ("ink.1" if y == 2 and x in (0, w - 1) else None))}), name="head", key="head")
        c.box((6, 11, -14), (10, 14, -10), over(shade(coat), {"north": lambda x, y, w, h: "ink.1" if y == 0 and 1 <= x <= 2 else ("hair_dark.1" if y == h - 1 else None)}), name="snout", key="snout")
        c.box((5, 17, -7), (7, 20, -5.5), over(shade(coat), {"north": lambda x, y, w, h: "cloth.2" if 0 < y < h - 1 else None}), name="ear_l", key="ear")
        c.box((9, 17, -7), (11, 20, -5.5), over(shade(coat), {"north": lambda x, y, w, h: "cloth.2" if 0 < y < h - 1 else None}), name="ear_r", key="ear")
        c.box((6.5, 10, 17), (9.5, 13, 26), over(shade(mane), {"up": lambda x, y, w, h: "hair_grey.2" if y % 3 == 0 else None}), rot=("x", 22.5, (8, 13, 17)), name="tail", key="tail")
        legs(c, QUAD((4, 9.5), (4, 9.5), 0, 14.5), (2.5, 2.5), 9, shade(coat), sw, foot="dye_slate.1")
        saddle(c, 4.5, 11.5, 15.5, 5, 12, leather="leather", trim="steel", blanket=ramp("dye_indigo", 1, 2, 3))
    stride_set(c, build)
    return c


def brass_horse(pal):
    c = Creature("brass_horse", "mount", pal, "brass horse: polished gold-brass clockwork horse, wound key on the flank, steel joints, cyan eyes", tex=128)
    brass = ramp("gold", 1, 2, 3, 4)
    joint = ramp("steel", 1, 2, 3)

    def build(sw):
        c.box((3.5, 11, -2), (12.5, 18, 17), over(shade(brass, belly="gold.1"), {
            s: (lambda x, y, w, h: "gold.1" if x % 5 == 0 and 0 < y < h - 1 else ("gold.5" if y == 1 and x % 5 == 2 else None)) for s in ("east", "west")}), name="body", key="body")
        c.box((5.5, 16, -7), (10.5, 25, -1), shade(brass), rot=("x", -22.5, (8, 16, -4)), name="neck", key="neck")
        c.box((7, 22, -6), (9, 27, 1), over(shade(joint), {s: (lambda x, y, w, h: "steel.1" if y % 2 else None) for s in ("east", "west", "up")}),
              rot=("x", -22.5, (8, 16, -4)), name="mane", key="mane")
        c.box((5.5, 22, -13), (10.5, 27, -5), over(shade(brass), {"east": pts({(2, 1): "cyan.4"}), "west": pts({(-3, 1): "cyan.4"}),
                                                                 "north": lambda x, y, w, h: "gold.1" if y == h - 1 else None}), name="head", key="head")
        c.box((6, 27, -7), (7.5, 29, -6), shade(brass), name="ear_l", key="ear")
        c.box((8.5, 27, -7), (10, 29, -6), shade(brass), name="ear_r", key="ear")
        c.box((12.5, 13, 9), (14.5, 14, 11), shade(joint), name="key_shaft", key="keyshaft")
        c.box((14.5, 11.5, 8), (15.5, 15.5, 12), over(shade(brass), {"east": lambda x, y, w, h: None if (x in (1, 2) and y in (1, 2)) else None}), name="key_bow", key="keybow")
        c.box((7, 13, 16.5), (9, 17, 22), over(shade(joint), {"up": lambda x, y, w, h: "steel.1" if y % 2 else None}), rot=("x", 22.5, (8, 17, 16.5)), name="tail", key="tail")
        legs(c, QUAD((4, 10), (4, 10), -1, 14), (2, 2), 11,
             over(shade(brass), {s: (lambda x, y, w, h: "steel.2" if y in (4, 5) else None) for s in SIDES}), sw, foot="steel.1")
        saddle(c, 4.5, 11.5, 18, 2, 9, leather="leather", trim="steel", blanket=ramp("mp", 0, 1, 2))
    stride_set(c, build)
    return c


PETS = [reedpipe_finch, meadow_lamb, clockwork_beetle, rust_moth, glass_gecko, frost_owlet, lantern_toad,
        drift_jelly, belfry_dove, harbor_cat]
MOUNTS = [reed_ram, mire_buffalo, dune_strider, clockwork_stag, frost_wolf, brass_horse]


def all_creatures(pal):
    return [f(pal) for f in PETS + MOUNTS]


def frame_ids(c):
    """frame name -> item model id."""
    if c.kind == "pet":
        return {"a": f"pet/{c.id}", "b": f"pet/{c.id}_b"}
    return {"idle": f"mount/{c.id}", "a": f"mount/{c.id}_a", "b": f"mount/{c.id}_b"}


# ============================================================================================ preview
FACE_CORNERS = {
    "north": [(1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0)],
    "south": [(0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1)],
    "west": [(0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0)],
    "east": [(1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1)],
    "up": [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)],
    "down": [(0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)],
}
NORMALS = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}
SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6}


def render(c: Creature, frame, view=(25, 225, 0), scale=8, size=(260, 260), bg=(40, 36, 38, 255), center=None):
    img = c.atlas.img
    V = euler_xyz(*view)
    quads = []
    for el in c.frames[frame]:
        f, t = np.array(el["from"], float), np.array(el["to"], float)
        R, o = np.eye(3), np.zeros(3)
        if "rotation" in el:
            R = rot_matrix(el["rotation"]["axis"], el["rotation"]["angle"])
            o = np.array(el["rotation"]["origin"], float)
        for d, fc in el["faces"].items():
            n = V @ (R @ np.array(NORMALS[d], float))
            if n[2] <= 1e-6:
                continue
            k = c.atlas.size / 16
            u0, v0, u1, v1 = [int(round(v * k)) for v in fc["uv"]]
            cs = [R @ ((f + (t - f) * np.array(cc, float)) - o) + o for cc in FACE_CORNERS[d]]
            tl, tr, br, bl = [V @ (p - 8) for p in cs]
            W, H = max(1, u1 - u0), max(1, v1 - v0)
            light = 1.0 if el.get("light_emission") else SHADE[d]
            for yy in range(H):
                for xx in range(W):
                    px = img.getpixel((u0 + xx, v0 + yy))
                    if px[3] == 0:
                        continue

                    def P(a, b):
                        top = tl + (tr - tl) * a
                        bot = bl + (br - bl) * a
                        return top + (bot - top) * b
                    q = [P(xx / W, yy / H), P((xx + 1) / W, yy / H), P((xx + 1) / W, (yy + 1) / H), P(xx / W, (yy + 1) / H)]
                    depth = sum(p[2] for p in q) / 4
                    col = tuple(int(ch * light) for ch in px[:3]) + (px[3],)
                    quads.append((depth, [(p[0], -p[1]) for p in q], col))
    out = Image.new("RGBA", size, bg)
    dr = ImageDraw.Draw(out, "RGBA")
    quads.sort(key=lambda q: q[0])
    cx, cy = center if center else (0, 0)
    for _, poly, col in quads:
        dr.polygon([((x - cx) * scale + size[0] / 2, (y - cy) * scale + size[1] / 2) for x, y in poly], fill=col)
    return out


def previews(creatures):
    from rpack.mock import McFont
    font = McFont()
    PREVIEW.mkdir(parents=True, exist_ok=True)
    for group, kind, sc, sz in (("pets", "pet", 14, (240, 220)), ("mounts", "mount", 7, (330, 300))):
        cs = [c for c in creatures if c.kind == kind]
        frames = list(cs[0].frames)
        views = [(25, 225, 0), (0, 90, 0), (25, 45, 0)]
        cols = len(frames) + 2
        sheet = Image.new("RGBA", (sz[0] * cols, (sz[1] + 14) * len(cs)), (24, 21, 22, 255))
        for r, c in enumerate(cs):
            y = r * (sz[1] + 14)
            lo, hi = c.bbox(frames[0])
            ctr = (lo + hi) / 2 - 8
            Vc = euler_xyz(*views[0]) @ ctr
            for i, fr in enumerate(frames):
                sheet.paste(render(c, fr, views[0], sc, sz, center=(Vc[0], -Vc[1])), (i * sz[0], y + 14))
            for j, v in enumerate(views[1:]):
                Vv = euler_xyz(*v) @ ctr
                sheet.paste(render(c, frames[-1], v, sc, sz, center=(Vv[0], -Vv[1])), ((len(frames) + j) * sz[0], y + 14))
            font.draw(sheet, 4, y + 2, f"{c.id}  ({', '.join(frames)} | side | back)", (237, 230, 214))
        sheet.save(PREVIEW / f"models_{group}.png")


# ============================================================================================ main
def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--no-preview", action="store_true")
    args = ap.parse_args(argv)
    pal = Palette(ROOT / "resourcepack" / "palette.yml")
    creatures = all_creatures(pal)
    if args.check:
        print(f"OK (check): {len(creatures)} creatures")
        return 0
    TEXTURES.mkdir(parents=True, exist_ok=True)
    lines = ["# Pet and mount models (docs/modules/diversity_cosmetics.md §8). Written by tools/pack/art/cosmetic_models.py:",
             "# edit there. pet/<id>[_b] and mount/<id>[_a|_b] are worn by the display entities (PetController,",
             "# MountController); cosmetic/pet/<id> and cosmetic/mount/<id> are the unlock items, drawn with the same model.",
             "items:"]
    for c in creatures:
        c.atlas.img.save(TEXTURES / f"{c.id}.png", optimize=True)
        ids = frame_ids(c)
        for fr, mid in ids.items():
            p = MODELS / f"{mid}.json"
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(json.dumps(c.model(fr), indent=1) + "\n", encoding="utf-8")
            lines += [f"  {mid}:            # {c.note}", "    type: model", f"    model: {mid}",
                      f'    textures: {{"0": {{png: item/cosmetic_model/{c.id}.png}}}}']
        first = next(iter(ids.values()))
        lines += [f"  cosmetic/{c.kind}/{c.id}:", "    type: model", f"    model: {first}",
                  f'    textures: {{"0": {{png: item/cosmetic_model/{c.id}.png}}}}']
    DECL.write_text("\n".join(lines) + "\n", encoding="utf-8")
    if not args.no_preview:
        previews(creatures)
    print(f"wrote {len(creatures)} creatures")
    return 0


if __name__ == "__main__":
    sys.exit(main())
