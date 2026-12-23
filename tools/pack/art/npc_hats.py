#!/usr/bin/env python3
"""Authoring script for the NPC hat models (docs/modules/npc_presentation.md §3.6).

    python3 tools/pack/art/npc_hats.py          # writes resourcepack/models/npc/<hat>.json,
                                                #        resourcepack/textures/item/npc/<hat>.png,
                                                #        resourcepack/items/npc_hats.yml
    python3 tools/pack/art/npc_hats.py --check

The hats are worn in the mannequin head slot (``equipment: {head: {model: npc/<hat>}}``): a paper stack with
``item_model = resona:npc/<hat>``. The head display scale is 1.6, so one model unit = 0.625 x 1.6 = 1 skin texel
and the model centre (8, 8, 8) is the head centre: the head spans 4..12 on every axis, the hat skin layer
3.5..12.5. Model north (-z) is the face side. Texel density is one texel per unit like the skins (textures are
64x64, uv = texel / 4). Light from above: top faces lit, undersides dark (ART.md armor-worn).

Scarves and hoods that only wrap the head are painted on the skin hat layer instead; the head wrap, work goggles,
drover hood and the tundra scout helmet are models here because they change the outline (§3.6).
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(ROOT / "tools" / "pack"))

from PIL import Image  # noqa: E402

from rpack.palette import Palette  # noqa: E402

MODELS = ROOT / "resourcepack" / "models" / "npc"
TEXTURES = ROOT / "resourcepack" / "textures" / "item" / "npc"
DECL = ROOT / "resourcepack" / "items" / "npc_hats.yml"
TEX = 64
UV = 16 / TEX   # uv units per texel


class Atlas:
    """Shelf packer: hands out texel rects for faces."""

    def __init__(self, pal):
        self.pal = pal
        self.img = Image.new("RGBA", (TEX, TEX), (0, 0, 0, 0))
        self.x = self.y = self.row_h = 0

    def alloc(self, w, h):
        if self.x + w > TEX:
            self.x, self.y, self.row_h = 0, self.y + self.row_h, 0
        if self.y + h > TEX:
            raise ValueError("hat atlas full")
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
                    px[x0 + x, y0 + y] = self.pal.rgba(ref)


FACES = ("north", "south", "east", "west", "up", "down")


def face_size(frm, to, face):
    dx, dy, dz = (abs(to[i] - frm[i]) for i in range(3))
    return {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy),
            "up": (dx, dz), "down": (dx, dz)}[face]


class Hat:
    def __init__(self, ident, pal, note):
        self.id = ident
        self.note = note
        self.atlas = Atlas(pal)
        self.elements = []

    def box(self, frm, to, paint, faces=FACES, name="", rot=None):
        """paint(face, x, y, w, h) -> palette ref or None (texel coords on that face, y = 0 at the top edge;
        for up/down y = 0 at the north (front) edge). ``rot`` = (axis, angle, origin): element rotation."""
        el = {"name": name, "from": list(frm), "to": list(to), "faces": {}}
        if rot:
            el["rotation"] = {"angle": rot[1], "axis": rot[0], "origin": list(rot[2])}
        for f in faces:
            w, h = face_size(frm, to, f)
            tw, th = max(1, int(round(w))), max(1, int(round(h)))
            r = self.atlas.alloc(tw, th)
            self.atlas.paint(r, lambda x, y, W, H, f=f: paint(f, x, y, W, H))
            x0, y0, rw, rh = r
            el["faces"][f] = {"uv": [x0 * UV, y0 * UV, (x0 + rw) * UV, (y0 + rh) * UV], "texture": "#0"}
        self.elements.append(el)

    def model(self):
        return {
            "credit": "RESONA npc_hats.py",
            "texture_size": [TEX, TEX],
            "textures": {"0": f"resona:item/npc/{self.id}", "particle": f"resona:item/npc/{self.id}"},
            "elements": self.elements,
            "display": {
                "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.6, 1.6, 1.6]},
                "gui": {"rotation": [30, 45, 0], "translation": [0, -2, 0], "scale": [0.8, 0.8, 0.8]},
            },
        }


# ------------------------------------------------------------------------------------------ painters

def straw_weave(light, base, shade):
    """Plaited straw: 2-texel braids, every other row offset (brick rhythm)."""
    def f(x, y):
        k = (x + (y % 2) * 2) % 4
        return light if k == 0 else (shade if k == 3 else base)
    return f


def straw_hat(pal, ident="straw_hat", band="dye_moss", frayed=False):
    h = Hat(ident, pal, "wide plaited brim, low crown, cloth band")
    weave = straw_weave("hair_blond.3", "hair_blond.2", "dye_ochre.2")

    def brim(f, x, y, w, hh):
        if f == "up":
            # concentric plait rings toward the crown; the outer ring is a rolled edge
            ring = min(x, y, w - 1 - x, hh - 1 - y)
            if ring == 0:
                return "dye_ochre.2" if not (frayed and (x * 7 + y * 3) % 5 == 0) else "dye_ochre.1"
            return weave(x + ring, ring)
        if f == "down":
            ring = min(x, y, w - 1 - x, hh - 1 - y)
            return "dye_ochre.1" if ring else "dye_ochre.0"
        return "dye_ochre.2" if x % 2 else "hair_blond.1"
    h.box((1, 10.5, 1), (15, 11.5, 15), brim, name="brim")

    def crown(f, x, y, w, hh):
        if f == "up":
            ring = min(x, y, w - 1 - x, hh - 1 - y)
            return weave(x, ring) if ring else "hair_blond.2"
        if f == "down":
            return None
        if y == hh - 1:
            return f"{band}.2" if x % 4 else f"{band}.1"
        if y == 0:
            return "hair_blond.3" if x % 2 == 0 else "hair_blond.2"
        return weave(x, y)
    h.box((3, 11.5, 3), (13, 14.5, 13), crown, faces=("north", "south", "east", "west", "up"), name="crown")
    return h


def reed_hat(pal, ident="reed_hat", tie=None):
    h = Hat(ident, pal, "stepped conical reed hat")
    tiers = [((1, 10.5, 1), (15, 11.5, 15)), ((3, 11.5, 3), (13, 12.5, 13)), ((5, 12.5, 5), (11, 13.5, 11)),
             ((7, 13.5, 7), (9, 14.5, 9))]

    def reed(level):
        def f(face, x, y, w, hh):
            if face == "down":
                return "dye_ochre.1" if level == 0 else None
            if face == "up":
                # radial reeds: lines from the centre; alternate light / base by angle sector
                cx, cy = (w - 1) / 2, (hh - 1) / 2
                ring = min(x, y, w - 1 - x, hh - 1 - y)
                if ring >= 2:
                    return None if level < 3 else "dye_ochre.3"
                k = (x + y) % 3 if abs(x - cx) > abs(y - cy) else (x - y) % 3
                return ("dye_linen.2", "dye_ochre.3", "dye_ochre.2")[k] if level else ("dye_ochre.3", "dye_ochre.2", "dye_ochre.2")[k]
            # tier edges: lit bundle ends
            if tie and level == 1:
                return f"{tie}.2" if x % 3 else f"{tie}.1"
            return "dye_ochre.2" if x % 2 else "dye_ochre.1"
        return f
    for i, (a, b) in enumerate(tiers):
        h.box(a, b, reed(i), faces=FACES if i == 0 else ("north", "south", "east", "west", "up"), name=f"tier{i}")
    return h


def sailor_cap(pal, ident="sailor_cap"):
    h = Hat(ident, pal, "indigo wool cap, leather visor, gold cord")

    def crown(f, x, y, w, hh):
        if f == "up":
            ring = min(x, y, w - 1 - x, hh - 1 - y)
            return "dye_indigo.2" if ring == 0 else ("dye_indigo.3" if (x + y) % 4 == 0 and ring > 1 else "dye_indigo.2")
        if f == "down":
            return "dye_indigo.0"
        if y == hh - 1:
            return "gold.3" if x % 3 else "gold.2"          # cord round the band
        if y == 0:
            return "dye_indigo.3"
        return "dye_indigo.1" if x % 2 else "dye_indigo.2"   # ribbed knit
    h.box((3.25, 10.75, 3.25), (12.75, 13.75, 12.75), crown, name="crown")

    def visor(f, x, y, w, hh):
        if f == "up":
            return "leather.2" if y > 0 else "leather.3"
        if f == "down":
            return "leather.0"
        return "leather.1"
    h.box((4, 10.5, 1.25), (12, 11.0, 3.25), visor, faces=("north", "east", "west", "up", "down"), name="visor")
    return h


def fur_cap(pal, ident="fur_cap"):
    h = Hat(ident, pal, "tall dark-brown fur cap with ear flaps, slate cloth crown")

    def fur(f, x, y, w, hh):
        if f == "down":
            return "hair_brown.0"
        if f == "up":
            ring = min(x, y, w - 1 - x, hh - 1 - y)
            if ring >= 2:
                return "dye_slate.2"                                       # cloth crown
            return "hair_brown.3" if (x + 2 * y) % 3 == 0 else "hair_brown.2"
        # long pile: ragged lit tips on the top row, a darker strand every third column, shaded under-row
        if y == 0:
            return "hair_brown.3" if x % 2 == 0 else "hair_brown.2"
        if y == hh - 1:
            return "hair_brown.1"
        return "hair_brown.1" if (x + (y // 2)) % 3 == 0 else "hair_brown.2"
    h.box((3, 10, 3), (13, 15, 13), fur, name="crown")

    def flap(f, x, y, w, hh):
        if f == "up":
            return "hair_brown.2"
        if f == "down":
            return "hair_brown.0"
        return "hair_brown.1" if (x + y) % 3 == 0 else "hair_brown.2"
    h.box((2.5, 6.5, 5), (3.25, 10.5, 11), flap, name="flap_r")
    h.box((12.75, 6.5, 5), (13.5, 10.5, 11), flap, name="flap_l")
    return h


def miner_helmet(pal, ident="miner_helmet"):
    h = Hat(ident, pal, "leather miner's cap with bronze rim and a crystal lamp (cyan.4)")

    def cap(f, x, y, w, hh):
        if f == "up":
            ring = min(x, y, w - 1 - x, hh - 1 - y)
            return "leather.3" if ring > 1 and (x + y) % 5 == 0 else "leather.2"
        if f == "down":
            return "leather.0"
        if y == 0:
            return "leather.3"
        return "leather.2" if (x // 2) % 2 else "leather.1"
    h.box((3.25, 10.75, 3.25), (12.75, 13.5, 12.75), cap, name="cap")

    def rim(f, x, y, w, hh):
        if f == "up":
            return "bronze.2"
        if f == "down":
            return "bronze.0"
        return "bronze.1" if x % 3 else "ash.2"            # soot on the rim edge
    h.box((2.5, 10.25, 2.5), (13.5, 10.75, 13.5), rim, name="rim")

    def lamp(f, x, y, w, hh):
        if f == "north":
            if 0 < x < w - 1 and 0 < y < hh - 1:
                return "cyan.4" if x == 1 else "cyan.5"
            return "bronze.3" if y == 0 else "bronze.2"
        if f == "up":
            return "bronze.3"
        if f == "down":
            return "bronze.0"
        return "bronze.1"
    h.box((6, 10.5, 2.25), (10, 13.5, 3.25), lamp, faces=("north", "east", "west", "up", "down"), name="lamp")
    return h


def work_goggles(pal, ident="work_goggles"):
    """Rustwood work goggles pushed up on the forehead (§3.4): a leather strap round the head and two round
    bronze-rimmed lenses standing off the brow. They sit on head rows 1-2, above the brows: the eyes stay free."""
    h = Hat(ident, pal, "leather strap, two bronze-rimmed lenses pushed up on the brow")

    def strap(f, x, y, w, hh):
        if f in ("up", "down"):
            return "leather.1"
        return "leather.1" if (x // 2) % 2 else "leather.2"
    h.box((3.25, 9.5, 3.25), (12.75, 10.5, 12.75), strap, faces=("north", "south", "east", "west"), name="strap")

    def lens(f, x, y, w, hh):
        if f == "north":
            if x in (0, w - 1) or y in (0, hh - 1):
                return "bronze.1" if (x in (0, w - 1)) and (y in (0, hh - 1)) else "bronze.3"
            return "cyan.5" if (x, y) == (1, 1) else "cyan.3"
        if f == "up":
            return "bronze.3"
        if f == "down":
            return "bronze.0"
        return "bronze.2"
    h.box((4.25, 9, 2.25), (7.25, 12, 3.25), lens, faces=("north", "east", "west", "up", "down"), name="lens_r")
    h.box((8.75, 9, 2.25), (11.75, 12, 3.25), lens, faces=("north", "east", "west", "up", "down"), name="lens_l")
    h.box((7.25, 10, 2.75), (8.75, 10.75, 3.25), bronze_bar, faces=("north", "up", "down"), name="bridge")
    return h


def bronze_bar(f, x, y, w, hh):
    return "bronze.3" if f == "up" else ("bronze.1" if f == "down" else "bronze.2")


def head_wrap(pal, ident="head_wrap", ramp="dye_linen", pin=("bronze", 3)):
    """Glass Dunes head wrap (§3.4): cloth wound round the head in diagonal folds, a domed crown, the loose end
    tucked at the back and a pin at the front fold. The lower edge stays above the brows."""
    h = Hat(ident, pal, f"wound {ramp} head wrap, diagonal folds, tail at the back")

    def wraps(f, x, y, w, hh):
        if f == "down":
            return f"{ramp}.0"
        if f == "up":
            return f"{ramp}.3" if (x + y) % 3 else f"{ramp}.2"
        # diagonal folds: every third diagonal one step darker, the top row lit
        if y == 0:
            return f"{ramp}.3"
        return f"{ramp}.1" if (x + y) % 3 == 0 else f"{ramp}.2"
    h.box((3.1, 9.25, 3.1), (12.9, 12.25, 12.9), wraps, name="wraps")

    def crown(f, x, y, w, hh):
        if f == "up":
            ring = min(x, y, w - 1 - x, hh - 1 - y)
            return f"{ramp}.3" if ring else f"{ramp}.2"
        return f"{ramp}.2" if (x + y) % 2 else f"{ramp}.3"
    h.box((4, 12.25, 4), (12, 13.5, 12), crown, faces=("north", "south", "east", "west", "up"), name="crown")
    h.box((6.75, 6, 12.9), (9.25, 10, 13.6), wraps, faces=("south", "east", "west", "down"), name="tail")
    h.box((7.25, 10.25, 2.6), (8.75, 11.75, 3.1), lambda f, x, y, w, hh: f"{pin[0]}.{pin[1]}",
          faces=("north", "east", "west", "up", "down"), name="pin")
    return h


def drover_hood(pal, ident="drover_hood"):
    """Carter's felt hood: soft ochre-brown felt over the crown, ears and neck, a short stiff peak over the brow,
    a leather band. Open face (the sides stop behind the cheeks)."""
    h = Hat(ident, pal, "felt drover's hood, short peak, leather band")

    def felt(f, x, y, w, hh):
        if f == "down":
            return "dye_ochre.0"
        if f == "up":
            return "dye_ochre.2" if (x * 3 + y) % 5 else "dye_ochre.3"
        if y == 0:
            return "dye_ochre.3"
        return "dye_ochre.1" if (x + 2 * y) % 5 == 0 else "dye_ochre.2"
    h.box((3.2, 10, 3.2), (12.8, 13.25, 12.8), felt, name="crown")
    h.box((3.2, 5, 6.5), (3.7, 10, 12.8), felt, faces=("west", "north", "south", "down"), name="side_r")
    h.box((12.3, 5, 6.5), (12.8, 10, 12.8), felt, faces=("east", "north", "south", "down"), name="side_l")
    h.box((3.7, 5, 12.3), (12.3, 10, 12.8), felt, faces=("south", "down"), name="neck")

    def band(f, x, y, w, hh):
        return "leather.1" if f not in ("up",) else "leather.2"
    h.box((3.1, 10, 3.1), (12.9, 10.75, 12.9), band, faces=("north", "south", "east", "west"), name="band")

    def peak(f, x, y, w, hh):
        if f == "up":
            return "dye_ochre.2"
        if f == "down":
            return "dye_ochre.0"
        return "dye_ochre.1"
    h.box((4.5, 9.75, 1.75), (11.5, 10.25, 3.2), peak, faces=("north", "east", "west", "up", "down"), name="peak")
    return h


def scout_helm(pal, ident="scout_helm_tundra"):
    """Knight-order scout's open-face helmet for the tundra (isu): steel skullcap with a white fur rim and fur
    cheek flaps, an indigo crest ridge. Replaces the worn light_helmet_tundra on the mannequin, whose face frame
    crossed the eyes (critic1 g2b/13): the rim stops above the brows, the cheek fur behind the eyes."""
    h = Hat(ident, pal, "open-face steel skullcap, white fur rim and cheek flaps, indigo crest")

    def cap(f, x, y, w, hh):
        if f == "up":
            ring = min(x, y, w - 1 - x, hh - 1 - y)
            return "steel.3" if ring == 1 else "steel.2"
        if f == "down":
            return "steel.0"
        if y == 0:
            return "steel.3"
        return "steel.2" if (x // 3) % 2 else "steel.1"
    h.box((3.3, 10.25, 3.3), (12.7, 13.25, 12.7), cap, name="cap")

    def fur(f, x, y, w, hh):
        if f == "down":
            return "hair_grey.1"
        if f == "up":
            return "hair_grey.3"
        return "hair_grey.3" if (x + y) % 3 else "hair_grey.2"
    h.box((3, 9.25, 3), (13, 10.25, 13), fur, name="rim")
    h.box((2.9, 5.5, 6.75), (3.4, 9.25, 12.5), fur, faces=("west", "north", "south", "down"), name="cheek_r")
    h.box((12.6, 5.5, 6.75), (13.1, 9.25, 12.5), fur, faces=("east", "north", "south", "down"), name="cheek_l")

    def crest(f, x, y, w, hh):
        if f == "up":
            return "dye_indigo.3"
        if f == "down":
            return "dye_indigo.0"
        return "dye_indigo.2" if y else "dye_indigo.3"
    h.box((7.4, 13.25, 4.5), (8.6, 14.5, 11.5), crest, name="crest")
    return h


def souwester(pal, ident="souwester"):
    """Ashen Mire ferryman's oilskin sou'wester (mor): a low rounded crown of waxed ochre cloth, a short front brim,
    side brims and a long back brim that slopes down over the nape against the rain, leather chin ties. critic2
    g2/19, g2/20: mor, lupo and bori wore the same square skin hood; this gives mor a broad hat outline with the
    drooping back brim instead."""
    h = Hat(ident, pal, "waxed ochre oilskin sou'wester, long sloping back brim, leather chin ties")

    def wax(f, x, y, w, hh):
        if f == "down":
            return "dye_ochre.0"
        if f == "up":
            return "dye_ochre.3" if (x + 2 * y) % 5 else "dye_ochre.2"
        if y == 0:
            return "dye_ochre.3"
        return "dye_ochre.1" if x % 4 == 1 else "dye_ochre.2"           # stitched panels
    h.box((3.4, 10, 3.4), (12.6, 12.8, 12.6), wax, name="crown")
    h.box((4.4, 12.8, 4.4), (11.6, 13.6, 11.6), wax, faces=("north", "south", "east", "west", "up"), name="dome")

    def brim(f, x, y, w, hh):
        if f == "down":
            return "dye_ochre.0"
        if f == "up":
            return "dye_ochre.3" if x % 3 else "dye_ochre.2"
        return "dye_ochre.1"
    h.box((2.6, 9.7, 1.8), (13.4, 10.3, 3.4), brim, name="brim_front")
    h.box((1.6, 9.4, 2.6), (3.4, 10.0, 12.6), brim, name="brim_r")
    h.box((12.6, 9.4, 2.6), (14.4, 10.0, 12.6), brim, name="brim_l")
    h.box((1.8, 9.2, 12.6), (14.2, 9.8, 17.6), brim, name="brim_back", rot=("x", 22.5, (8, 9.5, 12.6)))
    tie = lambda f, x, y, w, hh: "leather.1" if f != "up" else "leather.2"
    h.box((3.15, 5, 6.2), (3.45, 9.4, 6.8), tie, faces=("north", "south", "west", "down"), name="tie_r")
    h.box((12.55, 5, 6.2), (12.85, 9.4, 6.8), tie, faces=("north", "south", "east", "down"), name="tie_l")
    return h


def peaked_hood(pal, ident="peaked_hood"):
    """Belfry smuggler's hood (lupo): weathered brown leather, the rolled front edge pulled low to the brows (the eyes
    stay clear), side panels behind the cheeks, a peak that folds back into a short drooping tail, a shoulder
    gorget open at the throat, ochre lining. Distinct from mor's sou'wester and bori's herb-tucked hood."""
    h = Hat(ident, pal, "brown leather hood, low rolled brow, drooping peak, shoulder gorget")

    def hide(f, x, y, w, hh):
        if f == "down":
            return "dye_ochre.1"                                            # lining
        if f == "up":
            return "leather.2" if (x * 3 + y) % 5 else "leather.3"
        if y == 0:
            return "leather.2"
        if f in ("east", "west") and x == w // 2:
            return "leather.0"                                              # side seam
        return "leather.2" if f == "north" and y == 1 else "leather.1"
    h.box((3.1, 9.6, 3.1), (12.9, 12.8, 12.9), hide, name="crown")
    h.box((3.8, 12.8, 3.8), (12.2, 13.5, 12.2), hide, faces=("north", "south", "east", "west", "up"), name="crown_top")
    h.box((3.1, 9.0, 2.6), (12.9, 10.0, 3.6), hide, name="brow_roll")
    h.box((3.1, 4.5, 4.6), (3.6, 9.6, 12.9), hide, faces=("west", "north", "south", "down"), name="side_r")
    h.box((12.4, 4.5, 4.6), (12.9, 9.6, 12.9), hide, faces=("east", "north", "south", "down"), name="side_l")
    h.box((3.6, 4.5, 12.4), (12.4, 9.6, 12.9), hide, faces=("south", "down"), name="nape")
    h.box((5.5, 13.5, 6.5), (10.5, 14.4, 12.2), hide, faces=("north", "east", "west", "up", "south"), name="peak")
    h.box((6.6, 12.4, 12.9), (9.4, 14.4, 16.0), hide, name="tail", rot=("x", 22.5, (8, 14.4, 12.9)))
    h.box((2.6, 3.4, 4.2), (13.4, 4.6, 13.4), hide, faces=("east", "west", "south", "up", "down"), name="gorget")
    h.box((2.6, 3.4, 2.8), (5.2, 4.6, 4.2), hide, faces=("north", "west", "up", "down"), name="gorget_r")
    h.box((10.8, 3.4, 2.8), (13.4, 4.6, 4.2), hide, faces=("north", "east", "up", "down"), name="gorget_l")
    return h


def herb_band(pal, ident="herb_band"):
    """Mire herbalist's cord band (bori), worn over her ash hood: twine round the brow with sprigs tucked in at the
    right temple - yarrow (white flower heads), mint leaves, a dry grass stalk - fanning up and out, and one leafy
    sprig at the back. The herbs give her head its own outline (critic2: three hoods from one template)."""
    h = Hat(ident, pal, "twine band over the hood, sprigs of yarrow, mint and dry grass tucked at the temple")
    twine = lambda f, x, y, w, hh: "dye_ochre.3" if (x + y) % 2 else "dye_ochre.2"
    h.box((3.3, 10.1, 3.3), (12.7, 10.8, 12.7), twine, faces=("north", "south", "east", "west"), name="band")
    stem = lambda f, x, y, w, hh: "dye_moss.1" if f != "up" else "dye_moss.2"

    def leaf(f, x, y, w, hh):
        if f == "up":
            return "dye_moss.3"
        if f == "down":
            return "dye_moss.0"
        return "dye_moss.2" if (x + y) % 3 else "dye_moss.3"

    def yarrow(f, x, y, w, hh):
        if f == "down":
            return "dye_linen.1"
        return "dye_linen.3" if (x + y) % 3 else "gold.4"
    r1 = ("z", -22.5, (11.6, 10.4, 5.2))
    h.box((11.3, 10.4, 4.9), (11.9, 14.6, 5.5), stem, name="yarrow_stem", rot=r1)
    h.box((10.6, 14.4, 4.3), (12.6, 15.6, 6.1), yarrow, name="yarrow_head", rot=r1)
    r2 = ("z", -45, (12.2, 10.4, 7.0))
    h.box((11.9, 10.4, 6.7), (12.5, 14.2, 7.3), stem, name="mint_stem", rot=r2)
    h.box((11.2, 11.8, 6.2), (13.2, 13.0, 7.8), leaf, name="mint_leaf_a", rot=r2)
    h.box((11.5, 13.2, 6.4), (12.9, 14.6, 7.6), leaf, name="mint_leaf_b", rot=r2)
    r3 = ("z", -11.25, (10.6, 10.4, 4.2))
    grass = lambda f, x, y, w, hh: "hair_blond.2" if f != "up" else "hair_blond.3"
    h.box((10.35, 10.4, 3.95), (10.85, 15.8, 4.45), grass, name="grass", rot=r3)
    h.box((10.1, 15.2, 3.7), (11.1, 17.0, 4.7), lambda f, x, y, w, hh: "hair_blond.3" if y % 2 else "hair_blond.1",
          name="grass_seed", rot=r3)
    r4 = ("x", 22.5, (6.3, 10.4, 12.8))
    h.box((6.0, 10.4, 12.5), (6.6, 13.6, 13.1), stem, name="back_stem", rot=r4)
    h.box((5.3, 12.2, 12.0), (7.3, 13.6, 13.6), leaf, name="back_leaf", rot=r4)
    return h


def all_hats(pal):
    return [
        straw_hat(pal, "straw_hat", band="dye_moss", frayed=True),     # popo
        straw_hat(pal, "straw_hat_indigo", band="dye_indigo"),          # esa
        reed_hat(pal, "reed_hat"),                                      # ona
        reed_hat(pal, "reed_hat_ribbon", tie="dye_moss"),               # brita
        sailor_cap(pal),                                                # bao
        fur_cap(pal),                                                   # norman
        miner_helmet(pal),                                              # gren
        work_goggles(pal),                                              # pippin
        head_wrap(pal, "head_wrap", "dye_linen", ("bronze", 3)),        # ibra
        head_wrap(pal, "head_wrap_indigo", "dye_indigo", ("gold", 4)),  # selma
        head_wrap(pal, "head_wrap_cloth", "cloth", ("bronze", 3)),      # farid
        head_wrap(pal, "head_wrap_ochre", "dye_ochre", ("cyan", 4)),    # hasna
        straw_hat(pal, "straw_hat_red", band="cloth", frayed=True),     # marlo
        drover_hood(pal),                                               # tobi
        scout_helm(pal),                                                # isu
        souwester(pal),                                                 # mor
        peaked_hood(pal),                                               # lupo
        herb_band(pal),                                                 # bori
    ]


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args(argv)
    pal = Palette(ROOT / "resourcepack" / "palette.yml")
    hats = all_hats(pal)
    if args.check:
        print(f"OK (check): {len(hats)} hats")
        return 0
    MODELS.mkdir(parents=True, exist_ok=True)
    TEXTURES.mkdir(parents=True, exist_ok=True)
    lines = ["# NPC hats (docs/modules/npc_presentation.md §3.6). Written by tools/pack/art/npc_hats.py: edit there.",
             "# Worn by mannequins in the head slot: content/npcs equipment {head: {model: npc/<hat>}}.",
             "items:"]
    for h in hats:
        (MODELS / f"{h.id}.json").write_text(json.dumps(h.model(), indent=1) + "\n")
        h.atlas.img.save(TEXTURES / f"{h.id}.png", optimize=True)
        lines += [f"  npc/{h.id}:            # {h.note}", "    type: model", f"    model: npc/{h.id}",
                  f'    textures: {{"0": {{png: item/npc/{h.id}.png}}}}']
    DECL.write_text("\n".join(lines) + "\n")
    print(f"wrote {len(hats)} hats")
    return 0


if __name__ == "__main__":
    sys.exit(main())
