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

Hero armor (docs/ART.md "방어구 디자인 언어"): ``--helmet <item model>`` draws a 3D head item instead of the
helmet texture (the item definition's ``head`` case, scaled like CustomHeadLayer: 0.625 x display scale per unit,
centred on the head), and an asset's ``wings`` layer is drawn as the cloak it is on the elytra model (standing
pose: 15 deg pitch back, 15 deg outward roll, 2 px behind the back). ``--class <id>`` previews the class variant
(``<asset>__<id>`` / ``<model>__<id>``) the plugin picks for that wearer.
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
    for q in quads:
        corners, normal, rgb, face, tag = q[:5]
        n = tf(normal)
        if n[2] <= 1e-6 and not (len(q) > 5 and q[5]):
            continue                                        # back-facing (cloaks render both sides: no cull)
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

    idents = sorted({n[len("assets/resona/equipment/"):-5] for n in names
                     if n.startswith("assets/resona/equipment/") and n.endswith(".json")})
    get.zip = z
    get.names = names
    return get, idents


# ------------------------------------------------------------------------------------------ wings (cloak)
def _rot(p, ax, ay, az):
    """ModelPart rotation (JOML rotationZYX(z, y, x) = Rz * Ry * Rx) in model space (y down, -z front)."""
    x, y, z = p
    c, s = math.cos(ax), math.sin(ax)
    y, z = c * y - s * z, s * y + c * z
    c, s = math.cos(ay), math.sin(ay)
    x, z = c * x + s * z, -s * x + c * z
    c, s = math.cos(az), math.sin(az)
    x, y = c * x - s * y, s * x + c * y
    return x, y, z


def wing_quads(tex, tag="armor"):
    """Both elytra wings (ElytraModel.createLayer, standing pose) as preview quads. Model space -> preview:
    x = x, y = 24 - y, z = -z. Only painted texels are emitted; faces keep their cube names for lighting."""
    out = []
    u, v, w, h, d, infl = 22, 0, 10, 20, 2, 1.0
    x0, y0, z0 = -10 - infl, 0 - infl, 0 - infl
    X, Y, Z = 0 + infl, 20 + infl, 2 + infl
    sx, sy, sz = (w + 2 * infl) / w, (h + 2 * infl) / h, (d + 2 * infl) / d
    # face: (uv rect, origin of texel (0,0), du, dv) in local model space (y down)
    faces = {
        "north": ((u + d, v + d, w, h), (X, y0, z0), (-sx, 0, 0), (0, sy, 0)),
        "south": ((u + 2 * d + w, v + d, w, h), (x0, y0, Z), (sx, 0, 0), (0, sy, 0)),
        "west": ((u, v + d, d, h), (x0, y0, z0), (0, 0, sz), (0, sy, 0)),
        "east": ((u + d + w, v + d, d, h), (X, y0, Z), (0, 0, -sz), (0, sy, 0)),
        "up": ((u + d, v, w, d), (X, y0, z0), (-sx, 0, 0), (0, 0, sz)),
    }
    # the south (back) face of the left wing: u0 at the pivot (outer) edge, seen unmirrored from behind
    faces["south"] = ((u + 2 * d + w, v + d, w, h), (X, y0, Z), (-sx, 0, 0), (0, sy, 0))
    faces["north"] = ((u + d, v + d, w, h), (x0, y0, z0), (sx, 0, 0), (0, sy, 0))
    normals = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, -1, 0)}
    rx, rz = math.pi / 12, -math.pi / 12
    for side in (1, -1):                      # left wing (pivot +5), right wing (mirrored, pivot -5)
        for name, (rect, o, du, dv) in faces.items():
            u0, v0, fw, fh = rect
            for r in range(fh):
                for c in range(fw):
                    px = tex.getpixel((u0 + c, v0 + r))
                    if px[3] < 26:
                        continue
                    p = [o[i] + du[i] * c + dv[i] * r for i in range(3)]
                    cs = [p, [p[i] + du[i] for i in range(3)], [p[i] + du[i] + dv[i] for i in range(3)],
                          [p[i] + dv[i] for i in range(3)]]
                    pts = []
                    for q in cs:
                        q = (q[0] * side, q[1], q[2])
                        q = _rot(q, rx, 0.0, rz * side)
                        q = (q[0] + 5 * side, q[1], q[2] + 2)
                        pts.append((q[0], 24 - q[1], -q[2]))
                    n = normals[name]
                    n = _rot((n[0] * side, n[1], n[2]), rx, 0.0, rz * side)
                    out.append((pts, (n[0], -n[1], -n[2]), px[:3], name, tag, True))
    return out


# ------------------------------------------------------------------------------------------ 3D head items
def _head_model(get, model_id, depth=0):
    """Item definition resona:<model_id> -> (model json, {texture key: image}) of its 'head' display case."""
    z, names = get.zip, get.names
    import json
    p = f"assets/resona/items/{model_id}.json"
    if p not in names:
        return None
    node = json.loads(z.read(p))["model"]

    def pick(n):
        t = n.get("type", "").replace("minecraft:", "")
        if t == "model":
            return n["model"]
        if t == "select" and n.get("property", "").endswith("display_context"):
            for case in n.get("cases", []):
                when = case["when"] if isinstance(case["when"], list) else [case["when"]]
                if "head" in when:
                    return pick(case["model"])
            return pick(n["fallback"])
        if "fallback" in n:
            return pick(n["fallback"])
        if "on_false" in n:
            return pick(n["on_false"])
        return None
    ref = pick(node)
    if ref is None:
        return None
    ns, path = ref.split(":", 1) if ":" in ref else ("minecraft", ref)
    mp = f"assets/{ns}/models/{path}.json"
    if mp not in names:
        return None
    m = json.loads(z.read(mp))
    tex = {}
    for k, t in (m.get("textures") or {}).items():
        tns, tpath = t.split(":", 1) if ":" in t else ("minecraft", t)
        tp = f"assets/{tns}/textures/{tpath}.png"
        if tp in names:
            tex[k] = Image.open(io.BytesIO(z.read(tp))).convert("RGBA")
    return m, tex


# minecraft block-model face uv orientation, seen from outside: (corner of texel (0,0), du axis, dv axis)
_MC_FACE = {
    "north": (lambda f, t: (t[0], t[1], f[2]), (-1, 0, 0), (0, -1, 0)),
    "south": (lambda f, t: (f[0], t[1], t[2]), (1, 0, 0), (0, -1, 0)),
    "east": (lambda f, t: (t[0], t[1], t[2]), (0, 0, -1), (0, -1, 0)),
    "west": (lambda f, t: (f[0], t[1], f[2]), (0, 0, 1), (0, -1, 0)),
    "up": (lambda f, t: (f[0], t[1], f[2]), (1, 0, 0), (0, 0, 1)),
    "down": (lambda f, t: (f[0], f[1], t[2]), (1, 0, 0), (0, 0, -1)),
}
_MC_N = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0), "up": (0, 1, 0),
         "down": (0, -1, 0)}


def head_quads(get, model_id, tag="armor"):
    """3D helmet: the model's head display (scale only) on the head, CustomHeadLayer.translateToHead space:
    item units -> 0.625 * scale preview px, model centre (8, 8, 8) at the head centre (0, 28, 0); model north
    (-z) faces forward, model east (+x) is the wearer's right (preview -x)."""
    hm = _head_model(get, model_id)
    if hm is None:
        return None
    m, texs = hm
    disp = (m.get("display") or {}).get("head") or {}
    sc = 0.625 * (disp.get("scale") or [1, 1, 1])[0]
    tr = disp.get("translation") or [0, 0, 0]

    def P(q):
        x, y, z = (q[0] - 8) * sc + tr[0] * 0.625, (q[1] - 8) * sc + tr[1] * 0.625, (q[2] - 8) * sc + tr[2] * 0.625
        return (-x, 28 + y, -z)
    out = []
    for el in m.get("elements", []):
        f, t = el["from"], el["to"]
        for name, fd in (el.get("faces") or {}).items():
            img = texs.get(fd.get("texture", "#0").lstrip("#"))
            if img is None:
                continue
            u0, v0, u1, v1 = [c * img.width / 16 for c in fd["uv"]]
            corner, du, dv = _MC_FACE[name]
            o = corner(f, t)
            span = {"north": (t[0] - f[0], t[1] - f[1]), "south": (t[0] - f[0], t[1] - f[1]),
                    "east": (t[2] - f[2], t[1] - f[1]), "west": (t[2] - f[2], t[1] - f[1]),
                    "up": (t[0] - f[0], t[2] - f[2]), "down": (t[0] - f[0], t[2] - f[2])}[name]
            cols, rows = int(round(abs(u1 - u0))), int(round(abs(v1 - v0)))
            if cols == 0 or rows == 0:
                continue
            su, sv = span[0] / cols, span[1] / rows
            for r in range(rows):
                for c in range(cols):
                    tx = int(min(u0, u1) + c) if u1 >= u0 else int(u0 - 1 - c)
                    ty = int(min(v0, v1) + r) if v1 >= v0 else int(v0 - 1 - r)
                    px = img.getpixel((tx, ty))
                    if px[3] < 26:
                        continue
                    a = [o[i] + du[i] * su * c + dv[i] * sv * r for i in range(3)]
                    b = [a[i] + du[i] * su for i in range(3)]
                    cc = [b[i] + dv[i] * sv for i in range(3)]
                    dd = [a[i] + dv[i] * sv for i in range(3)]
                    n = _MC_N[name]
                    out.append(([P(a), P(b), P(cc), P(dd)], (-n[0], n[1], -n[2]), px[:3],
                                {"east": "west", "west": "east"}.get(name, name), tag))
    return out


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


def sheet(ident, get, skin, slots=("head", "chest", "legs", "feet"), helmet=None):
    layers = {"humanoid": get("humanoid", ident), "humanoid_leggings": get("humanoid_leggings", ident)}
    base = []
    for name, uv, dims, mn, mir in BASE_BOXES:
        base += quads_for(skin, uv, dims, mn, mir, SKIN_INFL.get(name, 0), "skin")
    armor = []
    head3d = head_quads(get, helmet) if helmet and "head" in slots else None
    for slot, layer, part, uv, dims, mn, mir, infl in ARMOR_BOXES:
        if slot not in slots or layers[layer] is None or (slot == "head" and head3d is not None):
            continue
        armor += quads_for(layers[layer], uv, dims, mn, mir, infl, "armor")
    if head3d:
        armor += head3d
    wings = get("wings", ident)
    if wings is not None and "chest" in slots:
        armor += wing_quads(wings)
        layers["wings"] = wings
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
    ap.add_argument("--helmet", help="item model id of a 3D head item to wear instead of the helmet texture")
    ap.add_argument("--class", dest="clazz", help="wearer class: use <asset>__<class> / <model>__<class> if present")
    ap.add_argument("--out", help="output file name (default <id>.png)")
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
        asset, helmet = ident, a.helmet
        if a.clazz:
            if f"{ident}__{a.clazz}" in idents:
                asset = f"{ident}__{a.clazz}"
            if helmet and f"assets/resona/items/{helmet}__{a.clazz}.json" in get.names:
                helmet = f"{helmet}__{a.clazz}"
        p = OUT / (a.out or f"{asset}.png")
        sheet(asset, get, skin, slots, helmet).save(p)
        print(p.relative_to(ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main())
