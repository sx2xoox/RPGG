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

Hats that only wrap the head (scarf, hood, head wrap, goggles) are painted on the skin hat layer instead.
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

    def box(self, frm, to, paint, faces=FACES, name=""):
        """paint(face, x, y, w, h) -> palette ref or None (texel coords on that face, y = 0 at the top edge;
        for up/down y = 0 at the north (front) edge)."""
        el = {"name": name, "from": list(frm), "to": list(to), "faces": {}}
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
    h.box((6.5, 10.75, 2.25), (10.5, 13.25, 3.25), lamp, faces=("north", "east", "west", "up", "down"), name="lamp")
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
