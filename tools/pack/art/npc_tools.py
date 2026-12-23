#!/usr/bin/env python3
"""Authoring script for the NPC hand items (docs/modules/npc_presentation.md §3.3, §3.5: life tools and wares).

    python3 tools/pack/art/npc_tools.py           # writes resourcepack/models/npc/<tool>.json,
                                                  #        resourcepack/textures/item/npc/<tool>.png,
                                                  #        resourcepack/items/npc_tools.yml
    python3 tools/pack/art/npc_tools.py --check
    python3 tools/pack/art/npc_tools.py --preview # + resourcepack/build/previews/npc_tools.png

Held by mannequins in the main hand (``equipment: {main_hand: {model: npc/<tool>}}``: a paper stack with
``item_model = resona:npc/<tool>``). They replace the vanilla items NPCs held (critic1: an oak boat for a punting
pole, a vanilla lantern, shears, bottles, sticks...). Merchants hold what they sell, villagers a life tool, facility
NPCs a low object (ledger, papers, spyglass) - §3.3.

Authoring frame: every tool stands up +Y, the side facing the NPC's front is model north (-Z), +X is the wearer's
outside (right hand). One model unit = one skin texel at scale 1 (texel density of the skins), textures 1 texel per
unit. ``pose(hold, world, scale)`` puts model point ``hold`` in the fist (hero_display.FIST) and tilts model +Y to
``world`` degrees above the horizon in front of the NPC: the held-item arm pose already pitches the arm 18 deg
forward (hero_display), so item-space elevation = world - 18. world 90 = upright / hanging straight down; items
taller than the fist lean forward a little (72-84) so they stand clear of the arm, which slopes back as it rises.
The left-hand entry is the same as the right (ItemTransform mirrors it, hero_display.third_person).
"""
from __future__ import annotations

import argparse
import json
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(ROOT / "tools" / "pack"))

from PIL import Image  # noqa: E402

from rpack.palette import Palette  # noqa: E402
import hero_display as HD  # noqa: E402

MODELS = ROOT / "resourcepack" / "models" / "npc"
TEXTURES = ROOT / "resourcepack" / "textures" / "item" / "npc"
DECL = ROOT / "resourcepack" / "items" / "npc_tools.yml"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "npc_tools.png"
FACES = ("north", "south", "east", "west", "up", "down")
ARM_PITCH = 18.0


def face_size(frm, to, face):
    dx, dy, dz = (abs(to[i] - frm[i]) for i in range(3))
    return {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy),
            "up": (dx, dz), "down": (dx, dz)}[face]


class AtlasFull(ValueError):
    pass


class Atlas:
    def __init__(self, pal, size):
        self.pal = pal
        self.size = size
        self.img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        self.x = self.y = self.row_h = 0

    def alloc(self, w, h):
        if self.x + w > self.size:
            self.x, self.y, self.row_h = 0, self.y + self.row_h, 0
        if self.y + h > self.size or w > self.size:
            raise AtlasFull("atlas full")
        r = (self.x, self.y, w, h)
        self.x += w
        self.row_h = max(self.row_h, h)
        return r

    def paint(self, rect, fn):
        x0, y0, w, h = rect
        px = self.img.load()
        for y in range(h):
            for x in range(w):
                ref = fn(x, y, w, h)
                if ref:
                    ramp, _, i = ref.partition(".")
                    n = len(self.pal.ramp(ramp))
                    px[x0 + x, y0 + y] = self.pal.rgba(f"{ramp}.{min(int(i), n - 1)}")


class Tool:
    def __init__(self, ident, note, hold, world=90.0, scale=1.0, lean=0.0):
        self.id = ident
        self.note = note
        self.hold = hold
        self.world = world
        self.scale = scale
        # roll about the forward axis, tip outward (+X). The idle arm sways a few degrees outward at the hand, which
        # tips anything standing up from the fist inward across the face (fix1 g2/11 esa, g2/20 mor): long items
        # lean outward a little more than the sway.
        self.lean = lean
        self.boxes = []          # (from, to, paint, faces, name, extra)

    def box(self, frm, to, paint, faces=FACES, name="", glow=0, rot=None):
        """paint(face, x, y, w, h) -> palette ref or None (face texel coords, y = 0 at the top edge; for up / down
        y = 0 at the north edge). ``glow`` = element light_emission. ``rot`` = (axis, angle, origin)."""
        self.boxes.append((tuple(frm), tuple(to), paint, faces, name, dict(glow=glow, rot=rot)))
        return self

    # ------------------------------------------------------------------ build
    def build(self, pal):
        for size in (32, 64, 128):
            try:
                return self._build(pal, size)
            except AtlasFull:
                continue
        raise ValueError(f"{self.id}: atlas over 128")

    def _build(self, pal, size):
        atlas = Atlas(pal, size)
        uv = 16 / size
        els = []
        # tall faces first: shelf packing wastes less
        order = []
        for bi, (frm, to, paint, faces, name, extra) in enumerate(self.boxes):
            for f in faces:
                w, h = face_size(frm, to, f)
                order.append((max(1, int(math.ceil(h - 1e-6))), bi, f))
        order.sort(key=lambda t: -t[0])
        rects = {}
        for _, bi, f in order:
            frm, to, paint, faces, name, extra = self.boxes[bi]
            w, h = face_size(frm, to, f)
            tw, th = max(1, int(math.ceil(w - 1e-6))), max(1, int(math.ceil(h - 1e-6)))
            r = atlas.alloc(tw, th)
            atlas.paint(r, lambda x, y, W, H, f=f, p=paint: p(f, x, y, W, H))
            rects[(bi, f)] = r
        for bi, (frm, to, paint, faces, name, extra) in enumerate(self.boxes):
            el = {"name": name, "from": [_r(v) for v in frm], "to": [_r(v) for v in to], "faces": {}}
            for f in faces:
                x0, y0, rw, rh = rects[(bi, f)]
                w, h = face_size(frm, to, f)
                el["faces"][f] = {"uv": [_r(x0 * uv), _r(y0 * uv), _r((x0 + w) * uv), _r((y0 + h) * uv)],
                                  "texture": "#0"}
            if extra["glow"]:
                el["light_emission"] = extra["glow"]
            if extra["rot"]:
                axis, ang, origin = extra["rot"]
                el["rotation"] = {"angle": ang, "axis": axis, "origin": list(origin)}
            els.append(el)
        self.atlas = atlas
        self.elements = els
        return self

    def display(self):
        rot = HD._euler_xyz(self.rotation())
        s = self.scale
        hand = HD.pose(rot, HD._land(rot, s, self.hold), s)
        lo = [min(b[0][i] for b in self.boxes) for i in range(3)]
        hi = [max(b[1][i] for b in self.boxes) for i in range(3)]
        span = max(hi[i] - lo[i] for i in range(3))
        c = [(lo[i] + hi[i]) / 2 for i in range(3)]
        g = round(min(1.0, 15.0 / span), 3)
        # gui / frame: centre the bounding box
        gt = [round((8 - c[0]) * g, 3), round((8 - c[1]) * g, 3), 0]
        return {
            "thirdperson_righthand": hand,
            "thirdperson_lefthand": dict(hand),
            "firstperson_righthand": HD.pose((0, -90, 25), (1.13, 3.2, 1.13), round(0.68 * g, 3)),
            "firstperson_lefthand": HD.pose((0, 90, -25), (1.13, 3.2, 1.13), round(0.68 * g, 3)),
            "gui": HD.pose((15, -30, 0), gt, g),
            "fixed": HD.pose((0, 180, 0), gt, g),
            "ground": HD.pose((0, 0, 0), (0, 2, 0), round(0.5 * g, 3)),
        }

    def rotation(self):
        """model -> item space (third person, right hand)."""
        R = HD._axis_rot((1.0, 0.0, 0.0), self.world - ARM_PITCH)
        if self.lean:
            R = HD._mul(HD._axis_rot((0.0, 1.0, 0.0), self.lean), R)
        return R

    def world_down(self):
        """World down as a model-space direction (item space: world up has elevation ARM_PITCH above +Y)."""
        a = math.radians(90.0 - ARM_PITCH)
        up = (0.0, math.cos(a), math.sin(a))
        R = self.rotation()
        return [-sum(R[j][i] * up[j] for j in range(3)) for i in range(3)]

    def model(self):
        size = self.atlas.size
        return {
            "credit": "RESONA npc_tools.py",
            "texture_size": [size, size],
            "textures": {"0": f"resona:item/npc/{self.id}", "particle": f"resona:item/npc/{self.id}"},
            "elements": self.elements,
            "display": self.display(),
        }


def _r(v):
    v = round(v, 4)
    return int(v) if v == int(v) else v


# ------------------------------------------------------------------------------------------ painters
# Light from above, no outlines: tops one step lighter, undersides one step darker; the game's face shading adds the
# rest. Parts separate by value (two steps) or a different ramp.

def mat(ramp, base, top=None, bottom=None, grain=None):
    """Plain material: sides ``base`` (optional ``grain(x, y) -> delta``), up face +1, down face -1."""
    hi = min(base + 1, 5)

    def f(face, x, y, w, h):
        if face == "up":
            return f"{ramp}.{top if top is not None else hi}"
        if face == "down":
            return f"{ramp}.{bottom if bottom is not None else max(0, base - 1)}"
        d = grain(x, y) if grain else 0
        return f"{ramp}.{max(0, base + d)}"
    return f


def wood(base=2):
    # long grain: a darker streak every third column, a knot now and then
    return mat("wood", base, grain=lambda x, y: -1 if x % 3 == 2 or (x * 7 + y * 3) % 23 == 0 else 0)


def leather(base=1):
    return mat("leather", base, grain=lambda x, y: 1 if (x * 5 + y * 3) % 11 == 0 else 0)


def steel(base=2):
    return mat("steel", base, grain=lambda x, y: 1 if y == 0 else 0)


def bronze(base=2):
    return mat("bronze", base, grain=lambda x, y: 1 if y == 0 else 0)


def gold(base=3):
    return mat("gold", base, grain=lambda x, y: 1 if y == 0 and base < 5 else 0)


def rows(*bands, default=None, caps=None):
    """Horizontal bands on the side faces: bands = (y0, y1, ref) in face rows (y from the top)."""
    def f(face, x, y, w, h):
        if face in ("up", "down"):
            return caps(face, x, y, w, h) if caps else default(face, x, y, w, h)
        for y0, y1, ref in bands:
            if y0 <= y < y1:
                return ref(face, x, y, w, h) if callable(ref) else ref
        return default(face, x, y, w, h)
    return f


def solid(ref):
    return lambda face, x, y, w, h: ref


# ------------------------------------------------------------------------------------------ tools

def punting_pole():
    """mor (ashen mire boatman): a long bamboo punting pole, iron-shod foot dark with mire mud, rope grip.
    2.7 blocks tall, 2 px thick: reads as a pole at 16 blocks (the oak boat it replaces read as a boat)."""
    t = Tool("punting_pole", "bamboo punting pole, iron foot, mud, rope grip", hold=(8, 1, 8), world=84, lean=10)

    def bamboo(face, x, y, w, h):
        if face in ("up", "down"):
            return "dye_ochre.1"
        yy = h - 1 - y                       # from the foot up
        if yy < 6:                           # mire mud on the wet end
            return "ash.2" if (x + yy) % 3 else "dye_moss.1"
        if yy < 8:
            return "dye_moss.1" if x % 2 else "ash.3"
        node = (yy - 8) % 7
        if node == 0:
            return "dye_ochre.1"             # node ring
        if node == 1:
            return "hair_blond.3"            # lit swell above the ring
        return "dye_ochre.3" if x == 0 else "dye_ochre.2"
    t.box((7, -12, 7), (9, 30, 9), bamboo, name="shaft")
    t.box((6.75, -14, 6.75), (9.25, -12, 9.25), rows((0, 1, "steel.2"), default=steel(1)), name="shoe")

    def rope(face, x, y, w, h):
        if face in ("up", "down"):
            return "dye_linen.1"
        return "dye_linen.2" if (x + y) % 2 == 0 else "dye_linen.1"
    t.box((6.75, -1, 6.75), (9.25, 3, 9.25), rope, faces=("north", "south", "east", "west"), name="grip")
    return t


def rift_lantern():
    """zaha (rift warden): RESONA hand lantern - bronze frame, resonance-cyan panes that glow (light_emission),
    hung from a ring. Replaces the vanilla lantern; cyan is the friendly resonance colour, never vio."""
    t = Tool("rift_lantern", "bronze hand lantern, glowing cyan resonance panes", hold=(8, 12.25, 8), world=90,
             scale=1.15)
    t.box((7.25, 11.25, 7.75), (8.75, 13.25, 8.25), bronze(3), name="ring")
    t.box((7, 10, 7), (9, 11.25, 9), bronze(3), name="knob")

    def roof(face, x, y, w, h):
        if face == "up":
            ring = min(x, y, w - 1 - x, h - 1 - y)
            return "bronze.3" if ring else "bronze.2"
        if face == "down":
            return "bronze.0"
        return "bronze.2"
    t.box((5.5, 9, 5.5), (10.5, 10, 10.5), roof, name="roof")

    def glass(face, x, y, w, h):
        if face in ("up", "down"):
            return "bronze.1"
        if x == 0 or x == w - 1:
            return "bronze.1"                # corner posts
        if y == h // 2:
            return "bronze.2"                # mid bar
        return "cyan.5" if (x, y) in ((1, 1), (1, h // 2 + 1)) else "cyan.4"
    t.box((6, 3, 6), (10, 9, 10), glass, name="panes", glow=12)
    t.box((5.5, 2, 5.5), (10.5, 3, 10.5), bronze(2), name="base")
    t.box((6.5, 1.25, 6.5), (9.5, 2, 9.5), bronze(1), name="foot")
    return t


def armor_helm():
    """emi (armourer): a visored steel helm carried on the fist (the hand inside the open bottom), face to the front:
    a dark T opening (eye slit and breath slot) in a bright steel face, a bronze brow band and rim, a red crest from
    brow to nape. Round 1 (padded leather) read as a brown cake, round 2 (small nasal helmet hung from a strap) as a
    grey lump with a red tuft (critic2 g2/03, g2/06): a head-sized dome with the T face, held up at hip height where
    it is not lost against the legs, reads as a helmet at 3 and 8 blocks."""
    t = Tool("armor_helm", "visored steel helm with a T face, bronze brow band and rim, red crest, carried on the fist",
             hold=(8, 2.5, 8.5), world=88, scale=1.0)

    def dome(face, x, y, w, h):
        if face == "up":
            return "steel.3"
        if face == "down":
            return "leather.1"                 # padded lining in the open bottom
        if face == "north":                    # the face plate: T opening, brow band, rivets
            if y == 0:
                return "steel.3"
            if y == 1:
                return "bronze.3" if x not in (0, w - 1) else "bronze.2"
            if y == 2 and 1 <= x <= w - 2:
                return "ink.0"                 # eye slit
            if y in (3, 4) and x == w // 2:
                return "ink.0"                 # breath slot
            if y == 5 and x == w // 2:
                return "ink.1"
            if y == 4 and x in (1, w - 2):
                return "bronze.3"              # cheek rivets
            if x in (0, w - 1):
                return "steel.2"
            return "steel.3" if y <= 3 else "steel.2"
        # sides and back
        if y == 0:
            return "steel.3"
        if face in ("east", "west") and x == w // 2 and y >= 2:
            return "steel.1"                   # hinge line of the visor
        if y == h - 2 and x % 2 == 1:
            return "bronze.3"                  # rivets above the rim
        return "steel.2" if (x + y) % 5 else "steel.3"
    t.box((4.5, 2, 4.5), (11.5, 9, 11.5), dome, name="dome")
    t.box((5.5, 9, 5.5), (10.5, 10, 10.5), mat("steel", 3, top=3), name="crown")
    t.box((4.15, 1, 4.15), (11.85, 2.2, 11.85), rows((0, 1, "bronze.3"), default=bronze(2)), name="rim")
    t.box((4.35, 7, 4.2), (11.65, 8, 4.5), bronze(3), faces=("north", "east", "west", "up", "down"), name="brow")

    def crest(face, x, y, w, h):
        if face == "up":
            return "hp.2"
        if face == "down":
            return "hp.0"
        if y == 0:
            return "hp.2"
        return "hp.1" if (x + y) % 3 else "hp.0"
    t.box((7.4, 10, 5), (8.6, 12.5, 11.5), crest, name="crest")
    t.box((7.4, 6.5, 11.5), (8.6, 11, 12.75), crest, name="crest_tail")
    t.box((7.6, 9, 4.6), (8.4, 10, 11.4), bronze(3), name="ridge")
    return t


def potion_flask():
    """pio (potion seller): a round-bellied glass flask, two thirds full of red healing draught, cork stopper and a
    bronze wire at the neck, standing on the open hand. Round 2 still read as a chunky pink-red box (critic2 g2/03):
    the belly is stepped round from the front, the glass above the draught is pale and clear, the draught is a deep
    red (hp.1) with one bright meniscus line, and the long thin neck and cork stand above it."""
    t = Tool("potion_flask", "round glass flask of red draught, cork, bronze neck wire", hold=(8, 0.6, 8),
             world=86, scale=1.0)
    LIQ = 4.0      # draught level (model y)

    def layer(y0, y1):
        def f(face, x, y, w, h):
            if face == "up":
                return "cyan.5" if y1 > LIQ else "hp.2"
            if face == "down":
                return "hp.0"
            yy = y1 - y - 0.5               # model y of this texel row
            if yy > LIQ:
                if x == 0 and face in ("north", "east"):
                    return "cyan.5"         # glint on the glass
                return "cyan.4" if x == w - 1 else "cyan.5"
            if LIQ - 1 < yy <= LIQ:
                return "hp.2"               # meniscus, lit
            if x == 1 and face == "north" and yy > 2:
                return "hp.2"               # glint through the draught
            return "hp.1" if yy > 1.5 else "hp.0"
        return f
    for y0, y1, hw in ((0, 1, 2), (1, 2, 3), (2, 5, 3.5), (5, 6, 3), (6, 7, 2)):
        t.box((8 - hw, y0, 8 - hw), (8 + hw, y1, 8 + hw), layer(y0, y1), name=f"belly{y0}")

    def neck(face, x, y, w, h):
        if face in ("up", "down"):
            return "cyan.4"
        return "cyan.5" if x == 0 else "cyan.4"
    t.box((7.1, 7, 7.1), (8.9, 10, 8.9), neck, faces=("north", "south", "east", "west"), name="neck")
    t.box((6.9, 8.25, 6.9), (9.1, 8.9, 9.1), bronze(3), faces=("north", "south", "east", "west"), name="wire")
    t.box((6.6, 10, 6.6), (9.4, 10.8, 9.4), mat("cyan", 4, top=5), name="lip")
    t.box((7.2, 10.8, 7.2), (8.8, 12.4, 8.8), rows((0, 1, "wood.3"), default=wood(2)), name="cork")
    return t


def brass_compass():
    """ben (general goods, thirty unsold compasses): a round brass pocket compass hung from its bow ring, dial to
    the front: cream dial, a bold red-and-slate needle widest at the pivot, east and west ticks. Round 2 was a flat
    square with a thin diagonal needle and read as a game board or a map (critic2 g2/03, g2/06): the case is
    stepped round, the needle runs straight up and down and fills the dial, and the brass rim frames it."""
    t = Tool("brass_compass", "round brass pocket compass, cream dial, red and slate needle, bow ring",
             hold=(8, 12.1, 8.1), world=90, scale=1.0)

    def case(face, x, y, w, h):
        if face == "up":
            return "gold.4"
        if face == "down":
            return "bronze.1"
        if face == "south":                                         # engraved back
            return "gold.3" if (x + y) % 3 else "bronze.2"
        if y == 0:
            return "gold.4"
        return "gold.3" if y < h - 1 else "bronze.2"
    for (x0, y0, x1, y1) in ((3.5, 3, 12.5, 8), (5.5, 1, 10.5, 10), (4.5, 2, 11.5, 9)):
        t.box((x0, y0, 7.2), (x1, y1, 9.2), case, name=f"case{x0}")

    DIAL = ["#..R..#",
            "...R...",
            "..RRR..",
            "k..o..k",
            "..sss..",
            "...s...",
            "#..s..#"]
    keys = {"#": "gold.3", ".": "parch.4", "R": "hp.2", "o": "gold.4", "s": "dye_slate.1", "k": "ink.1"}

    def dial(face, x, y, w, h):
        if face == "north":
            if (x, y) == (1, 1):
                return "parch.5"                                    # glass glint
            return keys[DIAL[y][x]]
        return "gold.3"
    t.box((4.5, 2, 6.95), (11.5, 9, 7.2), dial, faces=("north", "east", "west", "up", "down"), name="dial")
    t.box((7.1, 10, 7.5), (8.9, 11, 8.9), mat("gold", 3, top=4), name="crown")
    t.box((6.7, 11, 7.85), (7.4, 12.6, 8.35), gold(3), name="bow_l")
    t.box((8.6, 11, 7.85), (9.3, 12.6, 8.35), gold(3), name="bow_r")
    t.box((6.7, 12.6, 7.85), (9.3, 13.3, 8.35), gold(4), name="bow_top")
    return t


def ledger(ident, note, cover, corner, band, extra):
    t = Tool(ident, note, hold=(8.5, 9.25, 8.25), world=90)

    def book(face, x, y, w, h):
        cr, ct = cover
        if face == "up":
            return "parch.4" if 0 < y < h - 1 and x < w - 1 else f"{cr}.{ct}"
        if face == "down":
            return "parch.3" if 0 < y < h - 1 and x < w - 1 else f"{cr}.{max(0, ct - 1)}"
        if face == "west":                                  # fore-edge: pages
            return "parch.3" if y % 2 else "parch.4"
        if face == "east":                                  # spine
            if y in (1, h - 2):
                return f"{band[0]}.{band[1]}"
            return f"{cr}.{max(0, ct - 1)}"
        # covers (north / south)
        if (x in (0, w - 1)) and (y in (0, h - 1)):
            return f"{corner[0]}.{corner[1]}"
        if y == h // 2 and face == "north":
            return f"{band[0]}.{band[1]}"
        return f"{cr}.{ct}" if (x + y) % 5 else f"{cr}.{min(5, ct + 1)}"
    t.box((5.5, 1, 7), (11.5, 10, 9.5), book, name="book")
    extra(t)
    return t


def ledger_market():
    """rahim (exchange keeper): a fat, worn trade ledger - leather cover, bronze corners, slips of paper sticking
    out of the top."""
    def slips(t):
        t.box((6.5, 10, 7.5), (8, 11.25, 9), mat("parch", 4), faces=("north", "south", "east", "west", "up"),
              name="slip_a")
        t.box((9, 10, 7.75), (10.5, 10.75, 8.75), mat("parch", 3), faces=("north", "south", "east", "west", "up"),
              name="slip_b")
    return ledger("ledger_market", "worn trade ledger, bronze corners, paper slips", ("leather", 1), ("bronze", 3),
                  ("gold", 3), slips)


def ledger_bank():
    """cecil (banker): a neat indigo account book with gold corners, a gold clasp and a red ribbon marker."""
    def clasp(t):
        t.box((11.5, 4.5, 7.5), (12, 6.5, 9), gold(4), faces=("north", "south", "east", "up", "down"), name="clasp")
        t.box((7, -1.5, 7.75), (7.75, 1, 8.25), mat("hp", 1), faces=("north", "south", "east", "west", "down"),
              name="ribbon")
    return ledger("ledger_bank", "indigo account book, gold clasp, ribbon", ("dye_indigo", 1), ("gold", 3),
                  ("gold", 4), clasp)


def bread_basket():
    """masa (provisions): a woven basket of bread with a leek and an apple, carried by its handle."""
    t = Tool("bread_basket", "woven basket, bread loaves, leek, apple", hold=(8, 10.5, 8), world=90)

    def handle(face, x, y, w, h):
        return "wood.3" if face == "up" else ("wood.1" if face == "down" else "wood.2")
    t.box((7.5, 6, 5.25), (8.5, 10, 6), handle, name="post_n")
    t.box((7.5, 6, 10), (8.5, 10, 10.75), handle, name="post_s")
    t.box((7.5, 10, 5.25), (8.5, 11, 10.75), handle, name="bar")

    def weave(face, x, y, w, h):
        if face == "up":
            return "dye_ochre.1"
        if face == "down":
            return "dye_ochre.0"
        return ("hair_blond.2", "dye_ochre.2")[(x + y) % 2] if y else "dye_ochre.3"
    t.box((5, 1, 5), (11, 6, 11), weave, name="basket")
    t.box((4.75, 5.25, 4.75), (11.25, 6.25, 11.25), mat("wood", 3, top=3), faces=("north", "south", "east", "west",
                                                                                   "up"), name="rim")

    def loaf(face, x, y, w, h):
        if face == "up":
            return "parch.4" if x % 3 == 1 else "dye_ochre.3"       # scored crust
        return "dye_ochre.3" if y == 0 else "dye_ochre.2"
    t.box((5.5, 6.25, 6), (8.5, 7.75, 9.75), loaf, name="loaf_a")
    t.box((8.25, 6.25, 6.75), (10.75, 7.25, 10.25), loaf, name="loaf_b")

    def leek(face, x, y, w, h):
        if face == "up":
            return "dye_moss.3"
        return "dye_moss.3" if y < h - 2 else "dye_linen.3"
    t.box((9.5, 6.25, 5.5), (10.25, 10.75, 6.25), leek, name="leek")
    t.box((5.75, 6.25, 9.75), (7.25, 7.5, 10.75), mat("hp", 2, top=3), name="apple")
    return t


def hand_lens():
    """selma (Glass Company branch head): a bronze-rimmed hand lens of company glass, a wooden handle."""
    t = Tool("hand_lens", "bronze-rimmed hand lens, wood handle", hold=(8, 3.5, 8), world=76)
    t.box((7.25, 0.5, 7.25), (8.75, 7, 8.75), wood(1), name="handle")
    t.box((7, 6.5, 7), (9, 8, 9), bronze(2), name="ferrule")

    def lens(face, x, y, w, h):
        if face in ("north", "south"):
            if x in (0, w - 1) or y in (0, h - 1):
                return "bronze.1" if (x in (0, w - 1)) and (y in (0, h - 1)) else "bronze.3"
            if (x, y) == (1, 1) or (x, y) == (2, 1):
                return "cyan.5"
            return "cyan.4" if x + y < w else "cyan.3"
        return "bronze.2"
    t.box((5, 8, 7.5), (11, 14, 8.5), lens, name="lens")
    return t


def clipboard():
    """felix (guild clerk, loves forms): a guild clipboard - a filled-in form under a bronze clip, red wax seal."""
    t = Tool("clipboard", "wooden clipboard, form, bronze clip, wax seal", hold=(8, 9.75, 7.6), world=90)

    def board(face, x, y, w, h):
        if face == "north":
            if 0 < x < w - 1 and 1 < y < h - 1:
                if (x, y) == (w - 2, h - 3) or (x, y) == (w - 3, h - 3):
                    return "hp.1"                                    # wax seal
                return "ink.4" if y % 2 == 0 and x < w - 2 else "parch.4"   # written lines
            return "wood.2"
        return wood(2)(face, x, y, w, h)
    t.box((5, 1, 7.25), (11, 10, 8), board, name="board")
    t.box((6.5, 9, 7), (9.5, 10.5, 8.25), bronze(3), name="clip")
    return t


def notice_bundle():
    """nuri (quest board keeper): a bundle of notices tied crosswise with twine, a red pin through the top."""
    t = Tool("notice_bundle", "tied stack of notices, twine, red pin", hold=(8, 9, 8), world=90)
    t.box((7.5, 8, 7.75), (8.5, 9.75, 8.25), mat("dye_ochre", 1), faces=("north", "south", "east", "west", "up"),
          name="knot")

    def stack(face, x, y, w, h):
        cx = w // 2
        if face == "up":
            return "dye_ochre.1" if x == cx or y == h // 2 else "parch.4"
        if face == "down":
            return "parch.2"
        if x == cx and face in ("north", "south"):
            return "dye_ochre.1"
        if y == h // 2 and face in ("north", "south", "east", "west"):
            return "dye_ochre.1"
        if face in ("east", "west"):
            return "parch.3" if y % 2 else "parch.4"
        if face == "north" and (x, y) == (1, 1):
            return "hp.2"                                            # pin head
        return "parch.4" if (x + 2 * y) % 7 else "parch.3"
    t.box((5.5, 1, 6.5), (10.5, 8, 9.5), stack, name="stack")
    return t


def brass_spyglass():
    """mira (lighthouse keeper): a three-draw brass spyglass, leather grip, the objective glass catching cyan
    light. Held pointing forward: from the front the lens is a bright disc."""
    t = Tool("brass_spyglass", "three-draw brass spyglass, leather grip, cyan objective", hold=(8, -1, 8), world=12)
    t.box((7.25, -6, 7.25), (8.75, -4, 8.75), bronze(1), name="eyepiece")

    def grip(face, x, y, w, h):
        if face in ("up", "down"):
            return "bronze.2"
        if y in (0, h - 1):
            return "bronze.3"
        return "leather.1" if (x + y) % 3 else "leather.2"
    t.box((6.75, -4, 6.75), (9.25, 3, 9.25), grip, name="draw1")

    def tube(face, x, y, w, h):
        if face in ("up", "down"):
            return "bronze.2"
        if y == 1:
            return "gold.4"
        return "bronze.3" if x == 0 else "bronze.2"
    t.box((6.5, 3, 6.5), (9.5, 9, 9.5), tube, name="draw2")

    def objective(face, x, y, w, h):
        if face == "up":
            ring = min(x, y, w - 1 - x, h - 1 - y)
            if ring == 0:
                return "bronze.3"
            return "cyan.5" if (x, y) == (1, 1) else "cyan.4"
        if face == "down":
            return "bronze.1"
        return "bronze.3" if y == 0 else "bronze.2"
    t.box((6.25, 9, 6.25), (9.75, 12, 9.75), objective, name="objective")
    return t


def survey_rod():
    """ibra (company surveyor): a banded survey rod (red and linen every 4 texels), bronze sight vane on top,
    iron spike foot."""
    t = Tool("survey_rod", "banded survey rod, bronze sight vane, iron spike", hold=(8, 0, 8), world=86, lean=10)

    def bands(face, x, y, w, h):
        if face in ("up", "down"):
            return "cloth.1"
        k = (y // 4) % 2
        return ("dye_linen.3", "cloth.2")[k] if x else ("dye_linen.2", "cloth.1")[k]
    t.box((7, -12, 7), (9, 26, 9), bands, name="rod")
    t.box((7.5, -14, 7.5), (8.5, -12, 8.5), steel(1), faces=("north", "south", "east", "west", "down"), name="spike")
    t.box((5, 26, 7.5), (11, 27, 8.5), bronze(3), name="vane")
    t.box((7, 27, 7), (9, 28.25, 9), bronze(2), name="cap")
    return t


def fishing_rod():
    """esa (angler): a bamboo rod with a cork grip and a bronze reel, a fine line hanging plumb from the tip to a
    red-and-white float. critic2 g2/11: the stepped run of line boxes read as a chain or a ladder, and the rod (held
    forward at 50 deg) crossed the hat brim and the face in the front line-up. Now the rod stands steeper (world 80)
    and is leaned outward in the model itself (element roll about Z, 22.5 deg), so the display needs no roll and the
    line is one thin element rotated about X only, hanging straight down to the float."""
    t = Tool("fishing_rod", "bamboo rod, cork grip, bronze reel, fine line and float", hold=(8, -1, 8), world=80)
    LEAN = -22.5                                    # about Z: tips +Y toward +X (outward)
    O = (8, -1, 8)
    rot = ("z", LEAN, O)

    def rod(face, x, y, ww, h):
        if face in ("up", "down"):
            return "dye_ochre.1"
        return "dye_ochre.1" if (h - y) % 8 == 0 else ("dye_ochre.3" if x == 0 else "dye_ochre.2")
    t.box((7.4, 3, 7.4), (8.6, 30, 8.6), rod, name="rod", rot=rot)

    def cork(face, x, y, ww, h):
        return "parch.2" if (x + y) % 3 else "parch.1"
    t.box((7, -4, 7), (9, 3, 9), cork, name="grip", rot=rot)
    t.box((9, 0.5, 7.25), (10.25, 3, 8.75), bronze(2), name="reel", rot=rot)
    t.box((7.25, 29.5, 7.25), (8.75, 30.25, 8.75), bronze(3), name="tip", rot=rot)
    # tip position after the roll
    a = math.radians(LEAN)
    ty = 30.0 - O[1]
    tip = (O[0] - ty * math.sin(a), O[1] + ty * math.cos(a), O[2])
    dx, dy, dz = t.world_down()                      # lean 0: no X part
    ang = math.degrees(math.atan2(-dz, -dy))
    L = 17.0
    lrot = ("x", round(ang, 3), tuple(round(v, 4) for v in tip))
    t.box((tip[0] - 0.2, tip[1] - L, tip[2] - 0.2), (tip[0] + 0.2, tip[1], tip[2] + 0.2), solid("dye_linen.3"),
          faces=("north", "south", "east", "west"), name="line", rot=lrot)

    def flt(face, x, y, w, h):
        if face == "up":
            return "dye_linen.3"
        if face == "down":
            return "hp.1"
        return "dye_linen.3" if y == 0 else "hp.2"
    t.box((tip[0] - 0.7, tip[1] - L - 1.6, tip[2] - 0.7), (tip[0] + 0.7, tip[1] - L, tip[2] + 0.7), flt,
          name="float", rot=lrot)
    return t


def reins_coil():
    """tobi (carter, horse named Bori): a coil of leather reins with a bronze bit ring and a loose end."""
    t = Tool("reins_coil", "coiled leather reins, bronze bit ring, loose end", hold=(8, 9.75, 8), world=90)
    st = leather(2)
    t.box((5, 9, 7.25), (11, 10.25, 8.75), st, name="top")
    t.box((5, 2, 7.25), (11, 3.25, 8.75), st, name="bottom")
    t.box((5, 3.25, 7.25), (6.25, 9, 8.75), st, name="side_r")
    t.box((9.75, 3.25, 7.25), (11, 9, 8.75), st, name="side_l")
    t.box((6.25, 8.25, 6.75), (10.5, 9.25, 7.25), leather(1), name="second_turn")
    t.box((5.5, 0, 6.5), (7.5, 2, 7.25), bronze(3), name="bit_ring")
    t.box((9.5, -3.5, 7.6), (10.5, 2, 8.4), leather(1), name="loose_end")
    return t


def shepherd_crook():
    """popo (shepherd child): a wooden crook with the hook turned outward (a J from the front) and a moss ribbon."""
    t = Tool("shepherd_crook", "wooden shepherd's crook, moss ribbon", hold=(8, 0, 8), world=82, lean=8)
    t.box((7.25, -11, 7.25), (8.75, 25, 8.75), wood(2), name="shaft")
    t.box((7.25, 25, 7.25), (13, 26.5, 8.75), wood(3), name="hook_top")
    t.box((11.5, 21.5, 7.25), (13, 25, 8.75), wood(2), name="hook_tip")
    t.box((7, 19, 7), (9, 20, 9), mat("dye_moss", 2, top=3), name="ribbon")
    t.box((8.75, 16, 7.6), (9.5, 19, 8.4), mat("dye_moss", 2), name="ribbon_tail")
    return t


def waterskin():
    """tali (desert guide child): a stitched leather waterskin with a bronze stopper and an ochre band."""
    t = Tool("waterskin", "leather waterskin, bronze stopper, ochre band", hold=(8, 10, 8), world=90)
    t.box((7.5, 8, 7.6), (8.5, 11, 8.4), leather(2), name="strap")
    t.box((7.25, 6.5, 7.25), (8.75, 8, 8.75), bronze(3), name="stopper")

    def bag(face, x, y, w, h):
        if face == "up":
            return "leather.3"
        if face == "down":
            return "leather.0"
        if x == w // 2 and face in ("east", "west"):
            return "leather.3"                                       # stitched seam
        if y == 1:
            return "dye_ochre.2"
        return "leather.2" if (x + y) % 4 else "leather.1"
    t.box((5.5, 0.5, 6.5), (10.5, 6.5, 9.5), bag, name="bag")
    t.box((5, 1, 6), (11, 4, 10), mat("leather", 2), faces=("north", "south", "east", "west", "down"), name="belly")
    return t


def flour_sack():
    """gord (miller): a plump linen flour sack carried by its tied neck - slumped wider at the bottom, two indigo mill
    stripes round it, flour dust on the cloth and a white puff at the gathered mouth. critic2 g2/12: the gold
    double-barred wheat mark on the flat front read as a religious or grave sign at 3 blocks; the sack now carries no
    emblem, its shape, the stripes and the flour say what it is."""
    t = Tool("flour_sack", "plump linen flour sack, indigo mill stripes, tied neck, flour dust", hold=(8, 10.2, 8),
             world=90)

    def body(face, x, y, w, h):
        if face == "up":
            return "dye_linen.3"
        if face == "down":
            return "dye_linen.1"
        if y in (h - 3, h - 5):
            return "dye_indigo.2" if y == h - 3 else "dye_indigo.1"   # mill stripes, all round
        if y == h - 1:
            return "dye_linen.1"
        if (x * 5 + y * 3) % 7 == 0 or (x + 2 * y) % 9 == 0:
            return "dye_linen.3"                                       # flour dust
        return "dye_linen.2"
    t.box((4, 0.5, 5), (12, 6.5, 11), body, name="bulge")
    t.box((4.6, 0, 5.6), (11.4, 0.5, 10.4), mat("dye_linen", 1), faces=("north", "south", "east", "west", "down"),
          name="foot")

    def upper(face, x, y, w, h):
        if face == "up":
            return "dye_linen.3"
        if y == 0:
            return "dye_linen.3"
        return "dye_linen.2" if (x + y) % 4 else "dye_linen.3"
    t.box((4.6, 6.5, 5.6), (11.4, 8.5, 10.4), upper, name="upper")
    t.box((5.8, 8.5, 6.6), (10.2, 9.2, 9.4), mat("dye_linen", 2, top=3), name="shoulder")

    def gather(face, x, y, w, h):
        if face in ("up", "down"):
            return "dye_linen.2"
        return "dye_linen.1" if x % 2 else "dye_linen.2"            # folds of the gathered cloth
    t.box((7, 9.2, 7), (9, 10.6, 9), gather, name="neck")
    t.box((6.7, 9.6, 6.7), (9.3, 10.2, 9.3), rows((0, 1, "dye_ochre.2"), default=solid("dye_ochre.1")),
          faces=("north", "south", "east", "west", "up", "down"), name="tie")
    t.box((6.5, 10.6, 7.2), (8, 11.6, 8.8), mat("dye_linen", 2, top=3), name="ear_r")
    t.box((8.2, 10.6, 7.2), (9.6, 11.9, 8.8), mat("dye_linen", 2, top=3), name="ear_l")
    t.box((7.6, 10.6, 7.6), (8.6, 11.3, 8.6), solid("dye_linen.3"), name="flour")
    return t


def wildflower_bunch():
    """ona (wildflower pilgrim): a hand-tied bunch of field flowers - pink, yellow, white daisies, blue."""
    t = Tool("wildflower_bunch", "hand-tied bunch of field flowers", hold=(8, 0, 8), world=82)

    def stems(face, x, y, w, h):
        return "dye_moss.1" if x % 2 else "dye_moss.2"
    t.box((7.25, -3, 7.25), (8.75, 6, 8.75), stems, name="stems")
    t.box((7, 2, 7), (9, 3, 9), mat("dye_ochre", 3), name="tie")
    t.box((6, 5, 8.5), (7, 7, 9.25), mat("dye_moss", 3), name="leaf")
    t.box((9, 4.5, 6.75), (10, 6.5, 7.5), mat("dye_moss", 3), name="leaf2")
    t.box((5.75, 6, 7), (7.75, 8, 9), mat("cloth", 3, top=3), name="pink")
    t.box((8, 6.5, 6.5), (10.25, 8.5, 8.5), mat("gold", 4, top=5), name="yellow")

    def daisy(face, x, y, w, h):
        if face == "north" and (x, y) == (1, 1):
            return "gold.4"
        return "dye_linen.3"
    t.box((6.75, 8, 7.25), (9.25, 10.25, 9.25), daisy, name="daisy")
    t.box((5.25, 7.75, 8.75), (6.75, 9.25, 10.25), mat("dye_indigo", 3), name="blue")
    t.box((9, 8.25, 8.25), (10.5, 9.75, 9.75), mat("cloth", 2, top=3), name="red")
    return t


def winding_key():
    """pippin (clockmaker): a big brass clock-winding key - a butterfly bow of two open loops facing front, a round
    shaft with a collar and a square steel socket. critic2 g2/13: the pierced chequer of the old flat lobes read as a
    perforated cracker on a stick; the loops are now open rings (the background shows through them), polished brass,
    which is what makes a key read as a key at 3 and 8 blocks."""
    t = Tool("winding_key", "brass winding key, butterfly bow of two open loops, collar, square steel socket",
             hold=(8, 0.5, 8), world=82, lean=6)
    Z0, Z1 = 7.3, 8.7
    br = mat("gold", 3, top=4, bottom=2)
    lit = mat("gold", 4, top=4, bottom=2)
    for a, b in ((2.4, 7.4), (8.6, 13.6)):
        y0, y1 = 8.0, 13.0
        t.box((a + 1, y1 - 1, Z0), (b - 1, y1, Z1), lit, name=f"top{a}")
        t.box((a + 1, y0, Z0), (b - 1, y0 + 1, Z1), br, name=f"bot{a}")
        t.box((a, y0 + 1, Z0), (a + 1, y1 - 1, Z1), br if a > 8 else lit, name=f"side_a{a}")
        t.box((b - 1, y0 + 1, Z0), (b, y1 - 1, Z1), lit if a > 8 else br, name=f"side_b{a}")
    t.box((7, 8.6, 7.1), (9, 12.4, 8.9), mat("gold", 3, top=4, bottom=2), name="boss")
    t.box((7.35, -3, 7.35), (8.65, 8.6, 8.65), rows((0, 1, "gold.4"), default=mat("gold", 3)), name="shaft")
    t.box((6.9, 3, 6.9), (9.1, 4, 9.1), bronze(2), name="collar")

    def socket(face, x, y, w, h):
        if face == "down":
            return "ink.0" if 0 < x < w - 1 and 0 < y < h - 1 else "steel.1"
        if face == "up":
            return "steel.2"
        return "steel.2" if y == 0 else "steel.1"
    t.box((6.9, -5.6, 6.9), (9.1, -3, 9.1), socket, name="socket")
    return t


def herb_bundle():
    """bori (herbalist): a bundle of drying herbs hung upside down, twine at the stems, a few yellow flowers."""
    t = Tool("herb_bundle", "drying herb bundle, twine, yellow flowers", hold=(8, 9, 8), world=90)
    t.box((7.25, 7, 7.25), (8.75, 10, 8.75), rows((1, 2, "dye_ochre.1"), default=solid("dye_moss.1")), name="stems")

    def leaves(face, x, y, w, h):
        if face == "up":
            return "dye_moss.1"
        if face == "down":
            return "dye_moss.1" if (x + y) % 2 else None
        if y == h - 1 and x % 2:
            return None                                              # ragged tips
        if (x * 3 + y) % 7 == 0:
            return "gold.4"
        return ("dye_moss.2", "dye_moss.3", "dye_moss.1")[(x + y * 2) % 3]
    t.box((5.5, 1, 6.5), (10.5, 7, 9.5), leaves, name="leaves")
    t.box((6.25, -1.5, 7), (9.75, 1, 9), leaves, name="tips")
    return t


def miner_pick():
    """gren (old miner): a worn pick - one point turned outward (a T from the front), short hammer back, bronze
    collar, a chip of cyan crystal stuck in the head."""
    t = Tool("miner_pick", "worn miner's pick, outward point, cyan chip", hold=(8, 0, 8), world=80, lean=8)
    t.box((7.25, -4, 7.25), (8.75, 12, 8.75), wood(2), name="haft")
    t.box((6.75, 11, 6.75), (9.25, 13.25, 9.25), bronze(1), name="collar")

    def arm(face, x, y, w, h):
        if face == "up":
            return "steel.3"
        if face == "down":
            return "steel.1"
        if face == "north" and (x, y) == (1, 0):
            return "cyan.4"
        return "steel.2" if y else "steel.3"
    t.box((9.25, 11.25, 7.25), (15, 12.75, 8.75), arm, name="point")
    t.box((15, 10.25, 7.5), (16.5, 12, 8.5), steel(3), name="tip")
    t.box((4.5, 11, 7), (6.75, 13, 9), steel(1), name="hammer_back")
    return t


def strongbox():
    """lupo (smuggler): a small locked strongbox - dark wood, bronze bands, a gold padlock, iron handle."""
    t = Tool("strongbox", "dark wood strongbox, bronze bands, gold padlock", hold=(9, 10, 8), world=90)
    t.box((8, 9.5, 7.5), (10, 10.5, 8.5), steel(2), name="handle")

    def body(face, x, y, w, h):
        if face == "up":
            return "wood.2"
        if face == "down":
            return "wood.0"
        if x in (1, w - 2):
            return "bronze.2"
        return "wood.1" if y % 2 else "wood.0"
    t.box((6, 2, 6), (12, 8, 10), body, name="body")

    def lid(face, x, y, w, h):
        if face == "up":
            return "bronze.2" if x in (1, w - 2) else "wood.2"
        if face == "down":
            return "wood.0"
        return "bronze.3" if x in (1, w - 2) else "wood.2"
    t.box((5.75, 8, 5.75), (12.25, 9.5, 10.25), lid, name="lid")
    t.box((8.25, 4.5, 5.5), (9.75, 6.75, 6), rows((0, 1, "gold.4"), default=solid("gold.3")),
          faces=("north", "east", "west", "up", "down"), name="padlock")
    return t


def reed_pipes():
    """brita (Reedpipe village chief): a set of five reed pipes, longest on the inside, bound with moss cord -
    the village's name in her hand."""
    t = Tool("reed_pipes", "five reed pipes bound with moss cord", hold=(8, 1.5, 8), world=82)
    xs = (4.8, 6.1, 7.4, 8.7, 10.0)
    for i, (x, top) in enumerate(zip(xs, (10, 9, 8, 7, 6))):
        def reed(face, xx, y, w, h):
            if face == "up":
                return "dye_ochre.0" if (xx, y) == (0, 0) else "dye_ochre.2"
            if face == "down":
                return "dye_ochre.1"
            return "dye_ochre.1" if y == 3 else ("hair_blond.2" if xx == 0 else "dye_ochre.3")
        t.box((x, -1, 7.4), (x + 1.2, top, 8.6), reed, name=f"reed{i}")
    cord = mat("dye_moss", 2, top=3)
    t.box((4.6, 1, 7.2), (11.4, 2, 8.8), cord, faces=("north", "south", "east", "west"), name="cord_a")
    t.box((4.6, 3.5, 7.2), (11.4, 4.25, 8.8), cord, faces=("north", "south", "east", "west"), name="cord_b")
    return t


def smith_hammer():
    """orban (blacksmith): a forging hammer - steel head across (face outward, peen inward: a T from the front),
    ash haft with a leather grip, soot on the head. The bellhammer weapon it replaces read as a bell."""
    # Held out forward-up (world 35) at the grip: standing up from the fist (world 72) the head sat beside the face
    # (fix1 g2/04).
    t = Tool("smith_hammer", "forging hammer, steel head across, leather grip", hold=(8, -1.5, 8), world=35,
             scale=0.85)
    t.box((7.25, -4, 7.25), (8.75, 10, 8.75), wood(2), name="haft")
    t.box((7, -4, 7), (9, 1, 9), leather(1), name="grip")

    def head(face, x, y, w, h):
        if face == "up":
            return "steel.3" if x < w - 2 else "ash.2"
        if face == "down":
            return "steel.1"
        if face == "east":
            return "steel.3"                                         # struck face, polished
        if (x * 5 + y * 3) % 7 == 0:
            return "ash.2"                                           # soot
        return "steel.2" if y else "steel.3"
    t.box((5.5, 10, 6.5), (12.5, 13, 9.5), head, name="head")
    t.box((4.25, 10.75, 7), (5.5, 12.25, 9), steel(1), name="peen")
    t.box((7.5, 13, 7.5), (8.5, 13.5, 8.5), bronze(2), name="wedge")
    return t


def sheathed_sword():
    """garon (arms dealer): a one-handed sword in its scabbard, held by the scabbard to show the customer - gold
    cross guard (a cross from the front), wrapped grip, bronze fittings. Not wielded, so no edge-forward pose; the
    bare greatsword it replaces read as a thin grey line at 3 blocks (the blade is edge-on)."""
    # Carried by the grip, scabbard trailing down and back past the leg: held by the scabbard (world 74) the hilt
    # crossed the face (fix1 g2/03).
    t = Tool("sheathed_sword", "sword in leather scabbard, gold guard, bronze fittings", hold=(8, 11.75, 8), world=58,
             scale=0.8)

    def scab(face, x, y, w, h):
        if face in ("up", "down"):
            return "leather.0"
        if y in (3, 4):
            return "bronze.2"                                        # locket band
        return "leather.1" if x else "leather.2"
    t.box((7, -8, 7), (9, 8, 9), scab, name="scabbard")
    t.box((6.75, -9.5, 6.75), (9.25, -8, 9.25), bronze(2), name="chape")
    t.box((6.75, 7, 6.75), (9.25, 8.5, 9.25), bronze(3), name="throat")
    t.box((4.25, 8.5, 7.5), (11.75, 9.75, 8.5), gold(3), name="guard")

    def wrap(face, x, y, w, h):
        return "leather.2" if (x + y) % 2 else "leather.3"
    t.box((7.25, 9.75, 7.25), (8.75, 14, 8.75), wrap, name="grip")
    t.box((6.75, 14, 6.75), (9.25, 15.5, 9.25), gold(3), name="pommel")
    return t


def smith_tongs():
    """hilda, torben (village smiths): long steel tongs closed on a glowing billet. Held out forward and up like the
    hammer so the billet stays clear of the face."""
    t = Tool("smith_tongs", "steel tongs closed on a glowing billet", hold=(8, -1, 8), world=35, scale=0.85)
    t.box((6.25, -5, 7.4), (7.5, 5, 8.6), steel(1), name="rein_r")
    t.box((8.5, -5, 7.4), (9.75, 5, 8.6), steel(2), name="rein_l")
    t.box((6.75, 5, 7), (9.25, 7, 9), rows((0, 1, "steel.3"), default=solid("steel.2")), name="pivot")
    t.box((7.5, 5.5, 6.6), (8.5, 6.5, 7), solid("bronze.3"), faces=("north", "east", "west", "up", "down"), name="rivet")
    t.box((6, 7, 7.4), (7.25, 12, 8.6), steel(2), name="jaw_r")
    t.box((8.75, 7, 7.4), (10, 12, 8.6), steel(2), name="jaw_l")

    def hot(face, x, y, w, h):
        return "fire.2" if (x + y) % 3 else "fire.1"
    t.box((7.25, 9, 6), (8.75, 13.5, 10), hot, name="billet", glow=9)
    return t


def wooden_waster():
    """dain, rena (drill instructors): a wooden practice sword, cord grip, nicked edges."""
    t = Tool("wooden_waster", "wooden practice sword, cord grip, nicked edge", hold=(8, -5, 8), world=52, scale=0.85,
             lean=6)

    def blade(face, x, y, w, h):
        if face in ("east", "west") and y % 5 == 3 and x == 0:
            return "wood.0"                                          # nicks along the edge
        return "wood.3" if (y + x) % 4 else "wood.2"
    t.box((7.4, 0, 6.75), (8.6, 16, 9.25), blade, name="blade")
    t.box((7.5, 16, 7.25), (8.5, 17, 8.75), wood(3), name="tip")
    t.box((7, -1.25, 4.5), (9, 0, 11.5), wood(1), name="guard")

    def cord(face, x, y, w, h):
        return "dye_linen.2" if (x + y) % 2 else "dye_linen.1"
    t.box((7.25, -8, 7.25), (8.75, -1.25, 8.75), cord, name="grip")
    t.box((7, -9.25, 7), (9, -8, 9), wood(1), name="pommel")
    return t


def key_ring():
    """farid, ibet (keepers of the store rooms): an iron ring with three big keys, one of them brass."""
    t = Tool("key_ring", "iron ring, two iron keys and one brass key", hold=(8, 10, 8), world=90)
    st = steel(2)
    t.box((5.5, 10.5, 7.5), (10.5, 11.5, 8.5), st, name="ring_top")
    t.box((5.5, 6.5, 7.5), (10.5, 7.5, 8.5), st, name="ring_bottom")
    t.box((5.5, 7.5, 7.5), (6.5, 10.5, 8.5), st, name="ring_r")
    t.box((9.5, 7.5, 7.5), (10.5, 10.5, 8.5), st, name="ring_l")
    for i, (x, z, ln, m) in enumerate(((5.25, 7, 6.5, steel(2)), (7.25, 7.9, 8, bronze(3)), (9.25, 7, 5.5, steel(3)))):
        t.box((x, 6.5 - 2, z), (x + 1.75, 6.5, z + 1), m, name=f"bow{i}")
        t.box((x + 0.4, 4.5 - ln, z), (x + 1.35, 4.5, z + 1), m, name=f"shank{i}")
        t.box((x + 1.35, 4.5 - ln, z), (x + 2.6, 5.75 - ln, z + 1), m, name=f"bit{i}")
        t.box((x + 1.35, 6.75 - ln, z), (x + 2.1, 7.75 - ln, z + 1), m, name=f"bit_b{i}")
    return t


def medicine_case():
    """maren, ronan (field medics): a leather medicine case with a linen roll strapped on top and two vials."""
    t = Tool("medicine_case", "leather medicine case, linen roll on top, vials in the front loops", hold=(8, 11, 8),
             world=90)
    t.box((6.5, 10.5, 7.5), (9.5, 11.5, 8.5), leather(1), name="handle")

    def body(face, x, y, w, h):
        if face == "down":
            return "leather.0"
        if y == 0 or face == "up":
            return "leather.3"
        return "leather.1" if x in (0, w - 1) else "leather.2"
    t.box((4.5, 1.5, 6), (11.5, 8.5, 10), body, name="body")
    t.box((4, 8.5, 6.75), (12, 10.5, 9.25), rows(default=solid("dye_linen.3")), name="linen_roll")
    for x in (5.5, 9.25):
        t.box((x, 8.4, 6.6), (x + 1.25, 10.65, 9.4), leather(1), name="strap")
    t.box((5.75, 3, 5.25), (7, 6, 6), rows((0, 1, "wood.3"), default=solid("hp.2")),
          faces=("north", "east", "west", "up", "down"), name="vial_red")
    t.box((9, 3, 5.25), (10.25, 6, 6), rows((0, 1, "wood.3"), default=solid("mp.2")),
          faces=("north", "east", "west", "up", "down"), name="vial_blue")
    t.box((5, 3.5, 4.9), (11, 4.25, 5.25), leather(3), name="loop")
    return t


def gem_tray():
    """jamil (jeweller): a velvet-lined tray with cut stones, held level in front."""
    t = Tool("gem_tray", "bronze-edged tray, indigo velvet, five cut stones", hold=(8, 2, 5), world=90)

    def tray(face, x, y, w, h):
        if face == "up":
            return "bronze.3" if min(x, y, w - 1 - x, h - 1 - y) == 0 else "dye_indigo.1"
        return "bronze.1" if face == "down" else "bronze.2"
    t.box((3, 1.5, 6), (13, 3, 14), tray, name="tray")
    for i, (x, z, c, s) in enumerate(((4.5, 7.5, "hp", 2), (7.25, 7.25, "mp", 1.5), (10, 7.75, "xp", 2),
                                      (5.5, 11, "gold", 1.5), (8.75, 10.75, "vio", 2))):
        t.box((x, 3, z), (x + s, 3 + s * 0.6, z + s), mat(c, 2, top=3), faces=("north", "south", "east", "west", "up"),
              name=f"stone{i}")
        t.box((x + s / 4, 3 + s * 0.6, z + s / 4), (x + s * 0.75, 3 + s, z + s * 0.75), mat(c, 3, top=3),
              faces=("north", "south", "east", "west", "up"), name=f"table{i}")
    return t


def all_tools():
    return [punting_pole(), rift_lantern(), armor_helm(), potion_flask(), brass_compass(), ledger_market(),
            ledger_bank(), bread_basket(), hand_lens(), clipboard(), notice_bundle(), brass_spyglass(), survey_rod(),
            fishing_rod(), reins_coil(), shepherd_crook(), waterskin(), flour_sack(), wildflower_bunch(),
            winding_key(), herb_bundle(), miner_pick(), strongbox(), reed_pipes(), smith_hammer(), sheathed_sword(),
            smith_tongs(), wooden_waster(), key_ring(), medicine_case(), gem_tray()]


# ------------------------------------------------------------------------------------------ preview

def preview(tools, path, S=6):
    """Front (north) and side (east) orthographic views of every tool, painter's order, on a mid background."""
    from PIL import ImageDraw
    cell = 48 * S // 2
    cols = 7
    rows_n = (len(tools) + cols - 1) // cols
    img = Image.new("RGBA", (cols * cell * 2, rows_n * (cell + 14)), (96, 100, 96, 255))
    d = ImageDraw.Draw(img)
    for i, t in enumerate(tools):
        ox = (i % cols) * cell * 2
        oy = (i // cols) * (cell + 14)
        tex = t.atlas.img
        sz = t.atlas.size
        for view in (0, 1):
            vx = ox + view * cell
            # project: front = (x, y) looking from -z (draw far boxes first: larger z first)
            order = sorted(range(len(t.elements)),
                           key=lambda k: -(t.elements[k]["from"][2] if view == 0 else -t.elements[k]["to"][0]))
            for k in order:
                el = t.elements[k]
                f = "north" if view == 0 else "east"
                if f not in el["faces"]:
                    continue
                u0, v0, u1, v1 = el["faces"][f]["uv"]
                crop = tex.crop((int(u0 * sz / 16), int(v0 * sz / 16), max(int(u0 * sz / 16) + 1, int(round(u1 * sz / 16))),
                                 max(int(v0 * sz / 16) + 1, int(round(v1 * sz / 16)))))
                a, b = (el["from"][0], el["to"][0]) if view == 0 else (el["from"][2], el["to"][2])
                y0, y1 = el["from"][1], el["to"][1]
                rot = el.get("rotation")
                if rot:  # element roll/pitch (fishing rod): scatter face texels at their rotated positions
                    ang = math.radians(rot["angle"]); o = rot["origin"]
                    frm, to = el["from"], el["to"]
                    cw, ch = crop.size
                    for j in range(ch):
                        for i2 in range(cw):
                            col = crop.getpixel((i2, j))
                            if col[3] < 26:
                                continue
                            yy = to[1] - (j + 0.5) / ch * (to[1] - frm[1])
                            if view == 0:
                                pt = [frm[0] + (i2 + 0.5) / cw * (to[0] - frm[0]), yy, frm[2]]
                            else:
                                pt = [to[0], yy, to[2] - (i2 + 0.5) / cw * (to[2] - frm[2])]
                            x, y, z = (pt[q] - o[q] for q in range(3))
                            if rot["axis"] == "z":
                                x, y = x * math.cos(ang) - y * math.sin(ang), x * math.sin(ang) + y * math.cos(ang)
                            elif rot["axis"] == "x":
                                y, z = y * math.cos(ang) - z * math.sin(ang), y * math.sin(ang) + z * math.cos(ang)
                            x, y, z = x + o[0], y + o[1], z + o[2]
                            px = vx + int(((x + 16) if view == 0 else (32 - z)) * S / 2)
                            py = oy + int((32 - y) * S / 2)
                            r = max(1, S // 2)
                            d.rectangle([px, py, px + r - 1, py + r - 1], fill=col)
                    continue
                w = max(1, int(round((b - a) * S / 2)))
                h = max(1, int(round((y1 - y0) * S / 2)))
                crop = crop.resize((w, h), Image.NEAREST)
                px = vx + int((a + 16) * S / 2)
                if view == 1:
                    px = vx + int((32 - b + 0) * S / 2)
                py = oy + int((32 - y1) * S / 2)
                img.alpha_composite(crop, (max(0, px), max(0, py)))
        d.text((ox + 4, oy + cell), t.id, fill=(255, 255, 255, 255))
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--preview", action="store_true")
    args = ap.parse_args(argv)
    pal = Palette(ROOT / "resourcepack" / "palette.yml")
    tools = [t.build(pal) for t in all_tools()]
    for t in tools:
        for el in t.elements:
            for v in el["from"] + el["to"]:
                if not -16 <= v <= 32:
                    raise SystemExit(f"{t.id}/{el['name']}: coordinate {v} outside -16..32")
    if args.check:
        print(f"OK (check): {len(tools)} tools")
        return 0
    MODELS.mkdir(parents=True, exist_ok=True)
    TEXTURES.mkdir(parents=True, exist_ok=True)
    lines = ["# NPC hand items (docs/modules/npc_presentation.md §3.3). Written by tools/pack/art/npc_tools.py: edit there.",
             "# Held by mannequins in the main hand: content/npcs equipment {main_hand: {model: npc/<tool>}}.",
             "items:"]
    for t in tools:
        (MODELS / f"{t.id}.json").write_text(json.dumps(t.model(), indent=1) + "\n")
        t.atlas.img.save(TEXTURES / f"{t.id}.png", optimize=True)
        lines += [f"  npc/{t.id}:            # {t.note}", "    type: model", f"    model: npc/{t.id}",
                  f'    textures: {{"0": {{png: item/npc/{t.id}.png}}}}']
    DECL.write_text("\n".join(lines) + "\n")
    if args.preview:
        preview(tools, PREVIEW)
        print(f"preview -> {PREVIEW.relative_to(ROOT)}")
    print(f"wrote {len(tools)} tools")
    return 0


if __name__ == "__main__":
    sys.exit(main())
