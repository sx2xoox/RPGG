"""Tiny Blockbench-format model builder + software preview renderer (weapons batch B).

A model is a list of ``Box`` elements in Minecraft model units (1 unit = 1 texel: every model is
authored at 16 px/block, so texel density is uniform). Each face is painted from a palette ramp
(light from above: up faces brightest, down faces darkest, side faces get a lit top row and a
shaded bottom row when tall enough) or from a hand-drawn grid. Faces are packed into one square
atlas; the atlas is written as a palette-indexed sprite (resourcepack/sprites/...), the model as
Blockbench Java JSON (resourcepack/models/...). ``render()`` draws orthographic previews with
Minecraft-like directional face shading so shapes can be judged before going in-game.
"""
from __future__ import annotations

import json
import math
from dataclasses import dataclass, field

import numpy as np
from PIL import Image, ImageDraw

DIRS = ("north", "east", "south", "west", "up", "down")
SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6}


@dataclass
class Box:
    frm: tuple
    to: tuple
    ramp: list | None = None            # palette refs dark -> light
    rot: tuple | None = None            # (axis, angle, origin)
    faces: dict = field(default_factory=dict)   # dir -> grid (list[str]) | "skip" | tone index | callable
    keys: dict = field(default_factory=dict)    # grid key -> palette ref
    emission: int = 0
    name: str = ""
    shade: bool = True
    tone: dict = field(default_factory=dict)    # per-face base tone override (index into ramp)

    def size(self):
        return tuple(self.to[i] - self.frm[i] for i in range(3))

    def face_dims(self, d):
        sx, sy, sz = self.size()
        return {"north": (sx, sy), "south": (sx, sy), "east": (sz, sy), "west": (sz, sy),
                "up": (sx, sz), "down": (sx, sz)}[d]


def _ramp_face(box: Box, d, w, h):
    r = box.ramp
    n = len(r)
    base = box.tone.get(d)
    if base is None:
        base = {"up": n - 1, "down": 0}.get(d, max(0, n - 2))
    grid = [[r[base]] * w for _ in range(h)]
    if d not in ("up", "down") and h >= 3:
        grid[0] = [r[min(n - 1, base + 1)]] * w
        grid[-1] = [r[max(0, base - 1)]] * w
    return grid


def paint(box: Box, d):
    w, h = box.face_dims(d)
    w, h = max(1, int(math.ceil(w - 1e-6))), max(1, int(math.ceil(h - 1e-6)))
    spec = box.faces.get(d)
    if spec == "skip" or (spec is None and box.ramp is None):
        return None
    if callable(spec):
        return spec(w, h)
    if isinstance(spec, int):
        r = box.ramp
        g = [[r[spec]] * w for _ in range(h)]
        return g
    if isinstance(spec, list):
        rows = [r.ljust(w, ".")[:w] for r in spec]
        assert len(rows) == h, f"{box.name} {d}: grid {len(rows)} rows, face needs {h}x{w}"
        return [[(box.keys.get(c) or (box.ramp[int(c)] if c.isdigit() else None)) for c in row] for row in rows]
    return _ramp_face(box, d, w, h)


class Model:
    def __init__(self, ident):
        self.ident = ident
        self.boxes: list[Box] = []
        self.display = {}

    def add(self, *a, **k):
        b = Box(*a, **k)
        self.boxes.append(b)
        return b

    # ------------------------------------------------------------------ atlas
    def build(self, pal):
        faces = []
        for bi, b in enumerate(self.boxes):
            for d in DIRS:
                g = paint(b, d)
                if g is None:
                    continue
                faces.append((bi, d, g))
        # shelf pack, tallest first
        order = sorted(range(len(faces)), key=lambda i: (-len(faces[i][2]), -len(faces[i][2][0])))
        for size in (16, 32, 64, 128):
            pos = {}
            x = y = shelf = 0
            ok = True
            for i in order:
                g = faces[i][2]
                h, w = len(g), len(g[0])
                if x + w > size:
                    x, y, shelf = 0, y + shelf, 0
                if y + h > size or w > size:
                    ok = False
                    break
                pos[i] = (x, y)
                x += w
                shelf = max(shelf, h)
            if ok:
                break
        tex = [[None] * size for _ in range(size)]
        uv = {}
        for i, (bi, d, g) in enumerate(faces):
            x0, y0 = pos[i]
            for yy, row in enumerate(g):
                for xx, ref in enumerate(row):
                    tex[y0 + yy][x0 + xx] = ref
            s = 16.0 / size
            uv[(bi, d)] = [x0 * s, y0 * s, (x0 + len(g[0])) * s, (y0 + len(g)) * s]
        self.size = size
        self.tex = tex
        self.uv = uv
        img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        for yy in range(size):
            for xx in range(size):
                if tex[yy][xx]:
                    img.putpixel((xx, yy), pal.rgba(tex[yy][xx]))
        self.image = img
        return img

    def to_json(self, tex_ref):
        els = []
        for bi, b in enumerate(self.boxes):
            el = {"name": b.name or f"e{bi}", "from": [round(v, 4) for v in b.frm], "to": [round(v, 4) for v in b.to]}
            if b.rot:
                axis, ang, origin = b.rot
                el["rotation"] = {"angle": ang, "axis": axis, "origin": list(origin)}
            if not b.shade:
                el["shade"] = False
            if b.emission:
                el["light_emission"] = b.emission
            fs = {}
            for d in DIRS:
                if (bi, d) in self.uv:
                    fs[d] = {"uv": [round(v, 4) for v in self.uv[(bi, d)]], "texture": "#0"}
            el["faces"] = fs
            els.append(el)
        return {
            "credit": "RESONA - authored with tools/pack/art/weapons_b_models.py",
            "format_version": "1.21.11",
            "texture_size": [self.size, self.size],
            "textures": {"0": tex_ref, "particle": tex_ref},
            "elements": els,
            "display": self.display,
        }

    def sprite_text(self, comment):
        refs = sorted({r for row in self.tex for r in row if r})
        chars = "abcdefghijklmnpqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        assert len(refs) <= len(chars), f"{self.ident}: too many colors ({len(refs)})"
        key = {r: chars[i] for i, r in enumerate(refs)}
        lines = [f"# {comment}", f"# {self.size}x{self.size} atlas for the 3D model (generated by tools/pack/art/weapons_b_models.py).",
                 "keys:"]
        for r in refs:
            lines.append(f"  {key[r]}: {r}")
        lines.append("pixels: |")
        for row in self.tex:
            lines.append("  " + "".join(key[r] if r else "." for r in row).rstrip(".") or "  .")
        # keep full width rows so the sprite size is exact
        lines = lines[:-self.size] + ["  " + "".join(key[r] if r else "." for r in row) for row in self.tex]
        return "\n".join(lines) + "\n"


# ---------------------------------------------------------------------------- preview renderer
def _rot_matrix(axis, ang):
    a = math.radians(ang)
    c, s = math.cos(a), math.sin(a)
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


FACE_CORNERS = {  # corners (in box-local 0/1 per axis) ordered: top-left, top-right, bottom-right, bottom-left as seen from outside
    "north": [(1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0)],
    "south": [(0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1)],
    "west": [(0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0)],
    "east": [(1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1)],
    "up": [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)],
    "down": [(0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)],
}
NORMALS = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}


def render(model: Model, pal, view=(30, -45, 0), scale=6, bg=(32, 30, 34, 255), size=None, center=None):
    """Orthographic render. view = (pitch, yaw, roll) degrees applied to the world (like a GUI transform)."""
    rx, ry, rz = view
    V = _rot_matrix("x", rx) @ _rot_matrix("y", ry) @ _rot_matrix("z", rz)
    quads = []
    for bi, b in enumerate(model.boxes):
        R = np.eye(3)
        org = np.zeros(3)
        if b.rot:
            axis, ang, origin = b.rot
            R = _rot_matrix(axis, ang)
            org = np.array(origin, float)
        f = np.array(b.frm, float)
        t = np.array(b.to, float)
        for d in DIRS:
            if (bi, d) not in model.uv:
                continue
            u0, v0, u1, v1 = model.uv[(bi, d)]
            k = model.size / 16.0
            px0, py0, px1, py1 = int(round(u0 * k)), int(round(v0 * k)), int(round(u1 * k)), int(round(v1 * k))
            cs = [f + (t - f) * np.array(c, float) for c in FACE_CORNERS[d]]
            cs = [R @ (c - org) + org for c in cs]
            n = R @ np.array(NORMALS[d], float)
            nv = V @ n
            if nv[2] <= 1e-6:     # camera sits at +z looking toward -z: keep faces pointing at it
                continue
            light = SHADE[d] if b.shade else 1.0
            if b.emission:
                light = 1.0
            tl, tr, br, bl = [V @ (c - np.array([8, 8, 8])) for c in cs]
            W, H = px1 - px0, py1 - py0
            for yy in range(H):
                for xx in range(W):
                    ref = model.tex[py0 + yy][px0 + xx]
                    if not ref:
                        continue
                    a0, a1 = xx / W, (xx + 1) / W
                    b0, b1 = yy / H, (yy + 1) / H

                    def P(a, bb):
                        top = tl + (tr - tl) * a
                        bot = bl + (br - bl) * a
                        return top + (bot - top) * bb
                    pts = [P(a0, b0), P(a1, b0), P(a1, b1), P(a0, b1)]
                    depth = sum(p[2] for p in pts) / 4
                    rgba = pal.rgba(ref)
                    col = tuple(int(c * light) for c in rgba[:3]) + (rgba[3],)
                    quads.append((depth, [(p[0], -p[1]) for p in pts], col))
    if not quads:
        return Image.new("RGBA", (16, 16), bg)
    xs = [p[0] for q in quads for p in q[1]]
    ys = [p[1] for q in quads for p in q[1]]
    if center is None:
        cx, cy = (min(xs) + max(xs)) / 2, (min(ys) + max(ys)) / 2
    else:
        cx, cy = center
    if size is None:
        Wd = int((max(xs) - min(xs)) * scale) + 16
        Hd = int((max(ys) - min(ys)) * scale) + 16
    else:
        Wd, Hd = size
    img = Image.new("RGBA", (Wd, Hd), bg)
    dr = ImageDraw.Draw(img)
    quads.sort(key=lambda q: q[0])   # far (small z) first
    for depth, pts, col in quads:
        dr.polygon([((x - cx) * scale + Wd / 2, (y - cy) * scale + Hd / 2) for x, y in pts], fill=col)
    return img


def write_model(model: Model, path_json, tex_ref):
    path_json.parent.mkdir(parents=True, exist_ok=True)
    path_json.write_text(json.dumps(model.to_json(tex_ref), indent=2) + "\n", encoding="utf-8")
