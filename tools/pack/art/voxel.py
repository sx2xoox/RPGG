"""Sculpted voxel extrusion: turns a hand-drawn diagonal pixel design into a Blockbench item model.

Every pixel of the design becomes a 0.5-unit voxel column (32 px per block, ART.md §5). Its depth
(thickness along z, centred on z = 8) comes from the part it belongs to, so a blade is thin with a
raised ridge, the guard and pommel stand proud, gems bulge out of both faces - the silhouette and the
pixel colours stay exactly the hand-drawn art while the model has real volume in hand and on the
ground. Runs of equal depth along a row are merged into one element; the south face shows the art,
the north face its mirror, and side faces sample the 1-px strip of the run so edges carry the
material colour (the game's directional face shading does the lighting).

All elements stay axis-aligned (no rotations), coordinates within -16..32.
"""
from __future__ import annotations

import json

UNIT = 0.5          # model units per design pixel (32 px / block)


def _r(v):
    v = round(v, 4)
    return int(v) if v == int(v) else v


def extrude(pixels, depth, origin, tex_size, tex_offset=(0, 0), tex_key="#0"):
    """pixels: list[str] rows of keys ('.' = empty); depth(key, x, y) -> half thickness in units.

    origin = model (x, y) of the design's bottom-left corner. tex_size = (w, h) of the whole texture
    atlas in px; tex_offset = top-left of this design inside the atlas. Returns a list of elements."""
    H = len(pixels)
    W = max(len(r) for r in pixels)
    tw, th = tex_size
    ox, oy = origin
    tx0, ty0 = tex_offset

    def key(x, y):
        if 0 <= y < H and 0 <= x < len(pixels[y]):
            k = pixels[y][x]
            return None if k in ". " else k
        return None

    def hz(x, y):
        k = key(x, y)
        return 0.0 if k is None else depth(k, x, y)

    def uv(x0, y0, x1, y1, mirror=False):
        u0, u1 = (tx0 + x0) * 16 / tw, (tx0 + x1) * 16 / tw
        v0, v1 = (ty0 + y0) * 16 / th, (ty0 + y1) * 16 / th
        if mirror:
            u0, u1 = u1, u0
        return [_r(u0), _r(v0), _r(u1), _r(v1)]

    elements = []
    for y in range(H):
        x = 0
        while x < W:
            if key(x, y) is None:
                x += 1
                continue
            d = hz(x, y)
            x1 = x
            while x1 + 1 < W and key(x1 + 1, y) is not None and hz(x1 + 1, y) == d:
                x1 += 1
            faces = {
                "south": {"uv": uv(x, y, x1 + 1, y + 1), "texture": tex_key},
                "north": {"uv": uv(x, y, x1 + 1, y + 1, mirror=True), "texture": tex_key},
            }
            # side faces only where the neighbour is thinner somewhere along the run
            if any(hz(xx, y - 1) < d for xx in range(x, x1 + 1)):
                faces["up"] = {"uv": uv(x, y, x1 + 1, y + 1), "texture": tex_key}
            if any(hz(xx, y + 1) < d for xx in range(x, x1 + 1)):
                faces["down"] = {"uv": uv(x, y, x1 + 1, y + 1), "texture": tex_key}
            if hz(x - 1, y) < d:
                faces["west"] = {"uv": uv(x, y, x + 1, y + 1), "texture": tex_key}
            if hz(x1 + 1, y) < d:
                faces["east"] = {"uv": uv(x1, y, x1 + 1, y + 1), "texture": tex_key}
            elements.append({
                "from": [_r(ox + x * UNIT), _r(oy + (H - 1 - y) * UNIT), _r(8 - d)],
                "to": [_r(ox + (x1 + 1) * UNIT), _r(oy + (H - y) * UNIT), _r(8 + d)],
                "faces": faces,
            })
            x = x1 + 1
    return elements


def model_json(elements, tex_size, display, name, gui_light="front"):
    """Blockbench (java_block) model document; the build strips groups/credit/format keys."""
    return {
        "credit": "RESONA - weapons batch A (tools/pack/art/weapons_a_3d.py)",
        "format_version": "1.21.11",
        "texture_size": list(tex_size),
        "gui_light": gui_light,
        "textures": {"0": f"resona:item/{name}", "particle": f"resona:item/{name}"},
        "elements": elements,
        "display": display,
        "groups": [{"name": name.split("/")[-1], "origin": [8, 8, 8], "color": 0,
                    "children": list(range(len(elements)))}],
    }


def dump(path, doc):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(doc, indent=1) + "\n", encoding="utf-8")
