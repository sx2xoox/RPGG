#!/usr/bin/env python3
"""Worn-armor preview: renders equipment textures (64x32 humanoid + humanoid_leggings) on a player.

    python3 tools/pack/preview_armor.py fields_heavy tundra_robe ...   # -> resourcepack/build/previews/armor_worn/<id>.png
    python3 tools/pack/preview_armor.py --all                         # every resona equipment asset in the built pack
    python3 tools/pack/preview_armor.py --zip other.zip fields_heavy

Reads the textures from the BUILT pack (resourcepack/build/resona-pack.zip), i.e. exactly what ships.
Geometry follows the 26.4 client (HumanoidModel.createArmorMeshSet): helmet = head (+1.0) and its hat child
(+1.5, so a helmet may paint a second shell in the hat region), chestplate = body + arms (+1.0), leggings =
body + legs (+0.5, humanoid_leggings layer), boots = legs (+1.0, humanoid layer). Left limbs use the right
limb's UVs mirrored (texOffs(...).mirror()), exactly like the client.

Each sheet: front / back / right side / left side / front 3/4 / back 3/4 at 6 px per texel on dark and mid
backgrounds, plus a 2x "screen-size" strip (how it reads at normal camera distance) and the raw textures at x8
with the UV net outlined. Shading is the vanilla entity approximation (top 1.0, front/back 0.8, sides 0.6,
bottom 0.5) plus a mild directional term; it is a review aid, the real client is the final check.
The base body is the vanilla 'steve' skin from the local client assets, used only as an underlay in this
preview (never shipped).
"""
from __future__ import annotations

import argparse
import io
import math
import sys
import zipfile
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
ZIP = ROOT / "resourcepack" / "build" / "resona-pack.zip"
OUT = ROOT / "resourcepack" / "build" / "previews" / "armor_worn"
SKIN = Path("/home/user/mcclient/assets/assets/minecraft/textures/entity/player/wide/steve.png")

# (name, uv origin, dims w h d, model min corner x y z, mirror)
BASE_BOXES = [
    ("head", (0, 0), (8, 8, 8), (-4, 24, -4), False),
    ("hat", (32, 0), (8, 8, 8), (-4, 24, -4), False),
    ("body", (16, 16), (8, 12, 4), (-4, 12, -2), False),
    ("rarm", (40, 16), (4, 12, 4), (-8, 12, -2), False),
    ("larm", (32, 48), (4, 12, 4), (4, 12, -2), False),
    ("rleg", (0, 16), (4, 12, 4), (-4, 0, -2), False),
    ("lleg", (16, 48), (4, 12, 4), (0, 0, -2), False),
]
SKIN_INFL = {"hat": 0.5}

# armor: (slot, layer, part, uv, dims, min corner, mirror, inflation)
ARMOR_BOXES = [
    ("legs", "humanoid_leggings", "body", (16, 16), (8, 12, 4), (-4, 12, -2), False, 0.5),
    ("legs", "humanoid_leggings", "rleg", (0, 16), (4, 12, 4), (-4, 0, -2), False, 0.5),
    ("legs", "humanoid_leggings", "lleg", (0, 16), (4, 12, 4), (0, 0, -2), True, 0.5),
    ("feet", "humanoid", "rleg", (0, 16), (4, 12, 4), (-4, 0, -2), False, 1.0),
    ("feet", "humanoid", "lleg", (0, 16), (4, 12, 4), (0, 0, -2), True, 1.0),
    ("chest", "humanoid", "body", (16, 16), (8, 12, 4), (-4, 12, -2), False, 1.0),
    ("chest", "humanoid", "rarm", (40, 16), (4, 12, 4), (-8, 12, -2), False, 1.0),
    ("chest", "humanoid", "larm", (40, 16), (4, 12, 4), (4, 12, -2), True, 1.0),
    ("head", "humanoid", "head", (0, 0), (8, 8, 8), (-4, 24, -4), False, 1.0),
    ("head", "humanoid", "hat", (32, 0), (8, 8, 8), (-4, 24, -4), False, 1.5),
]

FACE_LIGHT = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "west": 0.6, "east": 0.6}


def box_faces(uv, dims, mn, mirror, infl):
    """Yields (face name, uv rect (u0, v0, w, h), corners callback) for the six faces of a cube.

    Model axes: +x = entity's left, +y = up, +z = entity's front. Each face is returned as
    (origin, du, dv): 3D corner of texel (0, 0) and the 3D step per texel column/row."""
    u, v = uv
    w, h, d = dims
    x0, y0, z0 = mn[0] - infl, mn[1] - infl, mn[2] - infl
    sx, sy, sz = (w + 2 * infl) / w, (h + 2 * infl) / h, (d + 2 * infl) / d
    X, Y, Z = x0 + (w + 2 * infl), y0 + (h + 2 * infl), z0 + (d + 2 * infl)
    faces = {
        # name: (uv rect, origin of texel (0,0) top-left, du (per column), dv (per row))
        "south": ((u + d, v + d, w, h), (x0, Y, Z), (sx, 0, 0), (0, -sy, 0)),            # front
        "north": ((u + 2 * d + w, v + d, w, h), (X, Y, z0), (-sx, 0, 0), (0, -sy, 0)),   # back
        "west": ((u, v + d, d, h), (x0, Y, z0), (0, 0, sz), (0, -sy, 0)),               # entity right (-x)
        "east": ((u + d + w, v + d, d, h), (X, Y, Z), (0, 0, -sz), (0, -sy, 0)),        # entity left (+x)
        "up": ((u + d, v, w, d), (x0, Y, z0), (sx, 0, 0), (0, 0, sz)),
        "down": ((u + d + w, v, w, d), (x0, y0, Z), (sx, 0, 0), (0, 0, -sz)),
    }
    if mirror:
        # mirror(): UVs flipped horizontally and the west/east regions swapped
        m = {}
        for name, (rect, o, du, dv) in faces.items():
            m[name] = (rect, o, du, dv, True)
        rw, rwo, rwdu, rwdv = faces["west"]
        re_, reo, redu, redv = faces["east"]
        m["west"] = (re_, rwo, rwdu, rwdv, True)
        m["east"] = (rw, reo, redu, redv, True)
        for name, val in m.items():
            yield name, *val
    else:
        for name, (rect, o, du, dv) in faces.items():
            yield name, rect, o, du, dv, False


def quads_for(tex, uv, dims, mn, mirror, infl, tag):
    out = []
    for name, rect, o, du, dv, flip in box_faces(uv, dims, mn, mirror, infl):
        u0, v0, fw, fh = rect
        normal = {"south": (0, 0, 1), "north": (0, 0, -1), "west": (-1, 0, 0), "east": (1, 0, 0),
                  "up": (0, 1, 0), "down": (0, -1, 0)}[name]
        for r in range(fh):
            for c in range(fw):
                tc = (fw - 1 - c) if flip else c
                px = tex.getpixel((u0 + tc, v0 + r))
                if px[3] < 26:
                    continue
                p = [o[i] + du[i] * c + dv[i] * r for i in range(3)]
                corners = [
                    p,
                    [p[i] + du[i] for i in range(3)],
                    [p[i] + du[i] + dv[i] for i in range(3)],
                    [p[i] + dv[i] for i in range(3)],
                ]
                out.append((corners, normal, px[:3], name, tag))
    return out


def render(quads, yaw, pitch, scale, size, bg):
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))

    def tf(p):
        x, y, z = p
        x, z = x * cy + z * sy, -x * sy + z * cy           # yaw (turn the model)
        y, z = y * cp - z * sp, y * sp + z * cp            # pitch (camera looks down)
        return x, y, z

    W, H = size
    img = Image.new("RGBA", (W, H), bg)
    d = ImageDraw.Draw(img)
    items = []
    for corners, normal, rgb, face, tag in quads:
        n = tf(normal)
        if n[2] <= 1e-6:
            continue                                        # back-facing
        pts = [tf(c) for c in corners]
        depth = sum(p[2] for p in pts) / 4 + (0.001 if tag == "armor" else 0)
        light = FACE_LIGHT[face]
        col = tuple(min(255, int(c * light)) for c in rgb)
        poly = [(W / 2 + p[0] * scale, H - 12 - (p[1] + 1.5) * scale - (0 if pitch == 0 else 6 * scale)) for p in pts]
        items.append((depth, poly, col))
    items.sort(key=lambda t: t[0])
    for _, poly, col in items:
        d.polygon(poly, fill=col)
    return img


def load_pack(zpath):
    z = zipfile.ZipFile(zpath)
    names = set(z.namelist())

    def get(layer, ident):
        p = f"assets/resona/textures/entity/equipment/{layer}/{ident}.png"
        if p in names:
            return Image.open(io.BytesIO(z.read(p))).convert("RGBA")
        return None

    idents = sorted({n.split("/")[-1][:-5] for n in names
                     if n.startswith("assets/resona/equipment/") and n.endswith(".json")})
    return get, idents


def net_overlay(tex, k=8):
    """Raw texture at xk with every face rect outlined (UV net)."""
    im = Image.new("RGBA", (tex.width * k, tex.height * k), (52, 50, 56, 255))
    im.alpha_composite(tex.resize((tex.width * k, tex.height * k), Image.NEAREST))
    d = ImageDraw.Draw(im)
    for _, uv, dims, _, _ in [(b[0], b[1], b[2], b[3], b[4]) for b in BASE_BOXES if b[0] not in ("larm", "lleg")]:
        for _n, rect, *_ in box_faces(uv, dims, (0, 0, 0), False, 0):
            u0, v0, fw, fh = rect
            d.rectangle([u0 * k, v0 * k, (u0 + fw) * k - 1, (v0 + fh) * k - 1], outline=(120, 118, 128, 255))
    return im


def sheet(ident, get, skin, slots=("head", "chest", "legs", "feet")):
    layers = {"humanoid": get("humanoid", ident), "humanoid_leggings": get("humanoid_leggings", ident)}
    base = []
    for name, uv, dims, mn, mir in BASE_BOXES:
        base += quads_for(skin, uv, dims, mn, mir, SKIN_INFL.get(name, 0), "skin")
    armor = []
    for slot, layer, part, uv, dims, mn, mir, infl in ARMOR_BOXES:
        if slot not in slots or layers[layer] is None:
            continue
        armor += quads_for(layers[layer], uv, dims, mn, mir, infl, "armor")
    quads = base + armor
    views = [("front", 0, 0), ("back", 180, 0), ("right", -90, 0), ("left", 90, 0),
             ("3/4 front", -32, 14), ("3/4 back", 148, 14)]
    S = 6
    cw, ch = 22 * S, 40 * S
    rows = []
    for bg in ((30, 28, 32, 255), (112, 112, 118, 255)):
        row = Image.new("RGBA", (cw * len(views), ch), bg)
        for i, (_, yaw, pitch) in enumerate(views):
            row.alpha_composite(render(quads, yaw, pitch, S, (cw, ch), bg), (i * cw, 0))
        rows.append(row)
    # small "screen size" strip: 2 px per texel, grass + sky backgrounds
    small = []
    for bg in ((91, 135, 58, 255), (150, 190, 240, 255), (30, 28, 32, 255)):
        for _, yaw, pitch in views[:4]:
            small.append(render(quads, yaw, pitch, 2, (18 * 2 + 4, 40 * 2), bg))
    strip = Image.new("RGBA", (sum(s.width for s in small), small[0].height), (0, 0, 0, 255))
    x = 0
    for s in small:
        strip.alpha_composite(s, (x, 0))
        x += s.width
    nets = [net_overlay(t) for t in layers.values() if t is not None]
    W = max(rows[0].width, strip.width, sum(n.width for n in nets) + 8)
    H = sum(r.height for r in rows) + strip.height + max(n.height for n in nets) + 24
    out = Image.new("RGBA", (W, H), (18, 16, 18, 255))
    y = 0
    for r in rows:
        out.alpha_composite(r, (0, y))
        y += r.height
    out.alpha_composite(strip, (0, y + 4))
    y += strip.height + 12
    x = 0
    for n in nets:
        out.alpha_composite(n, (x, y))
        x += n.width + 8
    return out


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("ids", nargs="*")
    ap.add_argument("--all", action="store_true")
    ap.add_argument("--zip", default=str(ZIP))
    ap.add_argument("--slots", default="head,chest,legs,feet", help="comma list of worn slots")
    a = ap.parse_args(argv)
    get, idents = load_pack(a.zip)
    ids = idents if a.all else a.ids
    skin = Image.open(SKIN).convert("RGBA")
    OUT.mkdir(parents=True, exist_ok=True)
    slots = tuple(a.slots.split(","))
    for ident in ids:
        if ident not in idents:
            print(f"skip {ident}: not in pack")
            continue
        p = OUT / f"{ident}.png"
        sheet(ident, get, skin, slots).save(p)
        print(p.relative_to(ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main())
