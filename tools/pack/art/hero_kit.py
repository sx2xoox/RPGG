"""Hero-weapon modelling kit: box models at 2 texels per model unit (32 px/block).

A hero weapon is built part by part (blade, guard, grip, pommel, joints, ornaments) from boxes. Every
face is painted texel by texel by a *material*: a function ``mat(t) -> palette ref | None`` called with a
``Texel`` that knows the face direction, the texel's row/column on that face and its model-space
position (before the box's own rotation). Materials therefore line up across neighbouring boxes
(a wrap that spirals in model Y, an engraving placed by model Z) and stay crisp: one texel = half a unit.

The model object mimics ``wb_model.Model`` (``boxes``, ``uv``, ``tex``, ``size``) so ``wb_model.render``
draws previews of it unchanged. Output: Blockbench Java JSON + one square palette-indexed atlas.

Rules kept by every builder (vanilla model limits, ART.md section 5):
* element coordinates inside -16..32, one rotation axis per element, angle within +-45 degrees;
* weapons stand up the Y axis, grip centred on x = z = 8, the broad side in the YZ plane (the plane
  the camera sees in first and third person with the y = 90 hand transforms of batches B and C);
* thickness along X is real: blades thin at the edge and thick on the spine, guards and pommels proud.
"""
from __future__ import annotations

import json
import math
from dataclasses import dataclass, field

from PIL import Image

D = 2                       # texels per model unit (32 px per block)
DIRS = ("north", "east", "south", "west", "up", "down")
SIDE = ("north", "east", "south", "west")

# face corners (box-local 0/1 per axis): top-left, top-right, bottom-left as seen from outside
# (same convention as wb_model.FACE_CORNERS, verified in the 26.4 client by batches B and C)
_CORNERS = {
    "north": ((1, 1, 0), (0, 1, 0), (1, 0, 0)),
    "south": ((0, 1, 1), (1, 1, 1), (0, 0, 1)),
    "west": ((0, 1, 0), (0, 1, 1), (0, 0, 0)),
    "east": ((1, 1, 1), (1, 1, 0), (1, 0, 1)),
    "up": ((0, 1, 0), (1, 1, 0), (0, 1, 1)),
    "down": ((0, 0, 1), (1, 0, 1), (0, 0, 0)),
}


@dataclass
class Texel:
    d: str          # face direction
    c: int          # column (0 = left as seen from outside)
    r: int          # row (0 = top)
    w: int          # face width in texels
    h: int          # face height in texels
    x: float        # model-space centre of the texel (box-local frame, before rotation)
    y: float
    z: float
    box: "HBox"

    @property
    def edge_top(self):
        return self.r == 0

    @property
    def edge_bottom(self):
        return self.r == self.h - 1

    @property
    def edge_left(self):
        return self.c == 0

    @property
    def edge_right(self):
        return self.c == self.w - 1

    @property
    def side(self):
        return self.d in SIDE

    @property
    def u(self):     # 0..1 across the face
        return (self.c + 0.5) / self.w

    @property
    def v(self):     # 0..1 down the face
        return (self.r + 0.5) / self.h


@dataclass
class HBox:
    frm: tuple
    to: tuple
    mat: object = None
    rot: tuple | None = None
    skip: tuple = ()
    emission: int = 0
    shade: bool = True
    name: str = ""
    faces: dict = field(default_factory=dict)   # per-face material override

    def dims(self, d):
        sx, sy, sz = (self.to[i] - self.frm[i] for i in range(3))
        return {"north": (sx, sy), "south": (sx, sy), "east": (sz, sy), "west": (sz, sy),
                "up": (sx, sz), "down": (sx, sz)}[d]


class HModel:
    def __init__(self, ident):
        self.ident = ident
        self.boxes: list[HBox] = []
        self.display = {}

    def add(self, frm, to, mat, rot=None, skip=(), emission=0, shade=True, name="", faces=None):
        b = HBox(tuple(float(v) for v in frm), tuple(float(v) for v in to), mat, rot, tuple(skip), emission, shade,
                 name, dict(faces or {}))
        self.boxes.append(b)
        return b

    def extend(self, other: "HModel"):
        self.boxes.extend(other.boxes)

    # ------------------------------------------------------------------ transform helpers
    def shift(self, dx=0.0, dy=0.0, dz=0.0, start=0):
        for b in self.boxes[start:]:
            b.frm = (b.frm[0] + dx, b.frm[1] + dy, b.frm[2] + dz)
            b.to = (b.to[0] + dx, b.to[1] + dy, b.to[2] + dz)
            if b.rot:
                a, ang, o = b.rot
                b.rot = (a, ang, (o[0] + dx, o[1] + dy, o[2] + dz))

    def bounds(self):
        lo = [min(b.frm[i] for b in self.boxes) for i in range(3)]
        hi = [max(b.to[i] for b in self.boxes) for i in range(3)]
        return lo, hi

    # ------------------------------------------------------------------ painting + atlas
    def _paint(self, b: HBox, d):
        if d in b.skip:
            return None
        mat = b.faces.get(d, b.mat)
        if mat is None:
            return None
        fw, fh = b.dims(d)
        w, h = max(1, int(round(fw * D))), max(1, int(round(fh * D)))
        tl, tr, bl = (_corner(b, c) for c in _CORNERS[d])
        grid = []
        for r in range(h):
            row = []
            for c in range(w):
                a, bb = (c + 0.5) / w, (r + 0.5) / h
                p = [tl[i] + (tr[i] - tl[i]) * a + (bl[i] - tl[i]) * bb for i in range(3)]
                row.append(mat(Texel(d, c, r, w, h, p[0], p[1], p[2], b)))
            grid.append(row)
        if all(v is None for row in grid for v in row):
            return None
        return grid

    def build(self, pal):
        faces = []
        for bi, b in enumerate(self.boxes):
            for d in DIRS:
                g = self._paint(b, d)
                if g is not None:
                    faces.append((bi, d, g))
        # identical faces share one atlas cell (draw states of a bow, mirrored parts)
        first, alias = {}, {}
        for i, (bi, d, g) in enumerate(faces):
            k = tuple(tuple(r) for r in g)
            if k in first:
                alias[i] = first[k]
            else:
                first[k] = i
        uniq = [i for i in range(len(faces)) if i not in alias]
        order = sorted(uniq, key=lambda i: (-len(faces[i][2]), -len(faces[i][2][0])))
        for size in (32, 64, 128, 256):
            pos, x, y, shelf, ok = {}, 0, 0, 0, True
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
        else:
            raise SystemExit(f"{self.ident}: atlas does not fit 256x256")
        tex = [[None] * size for _ in range(size)]
        uv = {}
        s = 16.0 / size
        for i, (bi, d, g) in enumerate(faces):
            x0, y0 = pos[alias.get(i, i)]
            for yy, row in enumerate(g):
                for xx, ref in enumerate(row):
                    tex[y0 + yy][x0 + xx] = ref
            uv[(bi, d)] = [x0 * s, y0 * s, (x0 + len(g[0])) * s, (y0 + len(g)) * s]
        self.size, self.tex, self.uv = size, tex, uv
        img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        for yy in range(size):
            for xx in range(size):
                if tex[yy][xx]:
                    img.putpixel((xx, yy), pal.rgba(tex[yy][xx]))
        self.image = img
        return img

    def share_atlas(self, others, pal):
        """Build one atlas for this model and ``others`` (e.g. bow draw states, which the item definition
        renders with one texture set); every model gets the shared atlas and its own UVs."""
        n0 = len(self.boxes)
        allm = HModel(self.ident)
        allm.boxes = list(self.boxes) + [b for o in others for b in o.boxes]
        allm.build(pal)
        off = 0
        for m in [self] + list(others):
            n = len(m.boxes)
            m.size, m.tex, m.image = allm.size, allm.tex, allm.image
            m.uv = {(bi - off, d): v for (bi, d), v in allm.uv.items() if off <= bi < off + n}
            off += n
        return allm.image

    def to_json(self, tex_ref, credit):
        els = []
        for bi, b in enumerate(self.boxes):
            for i in range(3):
                assert -16 <= b.frm[i] <= 32 and -16 <= b.to[i] <= 32, f"{self.ident}:{b.name} out of bounds {b.frm} {b.to}"
            el = {"name": b.name or f"e{bi}", "from": [round(v, 4) for v in b.frm], "to": [round(v, 4) for v in b.to]}
            if b.rot:
                axis, ang, origin = b.rot
                assert abs(ang) <= 45, f"{self.ident}:{b.name} rotation {ang}"
                el["rotation"] = {"angle": round(ang, 3), "axis": axis, "origin": [round(v, 4) for v in origin]}
            if not b.shade:
                el["shade"] = False
            if b.emission:
                el["light_emission"] = b.emission
            fs = {}
            for d in DIRS:
                if (bi, d) in self.uv:
                    fs[d] = {"uv": [round(v, 4) for v in self.uv[(bi, d)]], "texture": "#0"}
            if fs:
                el["faces"] = fs
                els.append(el)
        return {"credit": credit, "format_version": "1.21.11", "texture_size": [self.size, self.size],
                "textures": {"0": tex_ref, "particle": tex_ref}, "elements": els, "display": self.display}

    def sprite_text(self, comment):
        refs = sorted({r for row in self.tex for r in row if r})
        chars = "abcdefghijklmnpqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!$%&+-=?@^~"
        assert len(refs) <= len(chars), f"{self.ident}: too many colours ({len(refs)})"
        key = {r: chars[i] for i, r in enumerate(refs)}
        out = [f"# {comment}", f"# {self.size}x{self.size} atlas (generated by tools/pack/art/hero_weapons.py - do not edit).",
               "keys:"]
        out += [f"  {json.dumps(key[r]) if not key[r].isalnum() else key[r]}: {r}" for r in refs]
        out.append("pixels: |")
        out += ["  " + "".join(key[r] if r else "." for r in row) for row in self.tex]
        return "\n".join(out) + "\n"


def _corner(b, c):
    return tuple(b.frm[i] if c[i] == 0 else b.to[i] for i in range(3))


# ---------------------------------------------------------------------------- materials
def clamp(ramp, i):
    return ramp[max(0, min(len(ramp) - 1, i))]


def metal(ramp, base=None, rim=True, down=None, up=None):
    """Lit metal / hard surface: top face brightest, down face darkest; side faces carry a 1-texel lit top
    edge and a shaded bottom edge (reads as a bevelled edge, not pillow shading)."""
    n = len(ramp)
    b0 = n - 2 if base is None else base

    def f(t):
        if t.d == "up":
            return clamp(ramp, b0 + 1 if up is None else up)
        if t.d == "down":
            return clamp(ramp, b0 - 1 if down is None else down)
        if rim and t.h >= 3 and t.edge_top:
            return clamp(ramp, b0 + 1)
        if rim and t.h >= 4 and t.edge_bottom:
            return clamp(ramp, b0 - 1)
        return clamp(ramp, b0)
    return f


def flat(ref):
    return lambda t: ref


def tone(ramp, i):
    return lambda t: clamp(ramp, i)


def wrap(ramp, base=1, pitch=1.5, lean=0.5, axis="y"):
    """Helical binding (cord / leather): one shadow texel line every ``pitch`` units, stepping ``lean`` units
    per unit across the face, plus a lit texel row above each line (the bulge of the strap)."""
    def f(t):
        if t.d in ("up", "down"):
            return clamp(ramp, base - (1 if t.d == "down" else 0))
        along = getattr(t, axis)
        across = t.z if t.d in ("east", "west") else t.x
        k = (along + across * lean) / pitch
        frac = k - math.floor(k)
        if frac < 1.0 / (pitch * D):
            return clamp(ramp, base - 1)
        if frac > 1 - 1.0 / (pitch * D):
            return clamp(ramp, base + 1)
        return clamp(ramp, base)
    return f


def grain(ramp, base=1, axis="y", seed=0, pitch=None):
    """Wood: long grain lines along ``axis`` (straight, no noise): darker line every 3rd texel across,
    broken by a deterministic knot rhythm so it does not band."""
    def f(t):
        if t.d in ("up", "down") and axis == "y":
            return clamp(ramp, base + (1 if t.d == "up" else -1))
        across = t.c
        along = getattr(t, axis)
        line = (across + seed) % 3 == 0
        breakk = (int(along * D) + across * 5 + seed) % 11 == 0
        if line and not breakk:
            return clamp(ramp, base - 1)
        if t.side and t.edge_top and t.h >= 3:
            return clamp(ramp, base + 1)
        return clamp(ramp, base)
    return f


def gem(ramp, hi=None):
    """Cut stone: upper-left facet light, lower-right facet dark, one hot texel."""
    def f(t):
        n = len(ramp)
        if t.d == "up":
            return clamp(ramp, n - 1)
        if t.d == "down":
            return clamp(ramp, 0)
        if t.c + t.r < 1 and hi:
            return hi
        if t.c + t.r <= (t.w + t.h) // 2 - 1:
            return clamp(ramp, n - 2)
        if t.c >= t.w - 1 or t.r >= t.h - 1:
            return clamp(ramp, 0)
        return clamp(ramp, n - 3)
    return f


def by_face(default, **per):
    """Different materials per face direction (keys: north/south/east/west/up/down, side=...)."""
    side = per.pop("side", None)

    def f(t):
        m = per.get(t.d) or (side if (side and t.side) else None) or default
        return m(t) if m else None
    return f


def overlay(base, *layers):
    """First layer returning a ref wins; otherwise the base material."""
    def f(t):
        for L in layers:
            v = L(t)
            if v is not None:
                return v
        return base(t)
    return f


def when(pred, mat):
    return lambda t: mat(t) if pred(t) else None


# ---------------------------------------------------------------------------- shape helpers
def seg(m, p0, p1, t, mat, x=8.0, xt=None, over=0.25, name="seg", emission=0, skip=()):
    """Box joining p0 -> p1 (points (z, y)) in the YZ plane; cross-section t across, xt thick (X).
    A segment within 45 degrees of vertical is Y-long tilted about X, otherwise Z-long tilted about X."""
    (za, ya), (zb, yb) = p0, p1
    dz, dy = zb - za, yb - ya
    L = math.hypot(dz, dy) + 2 * over
    mz, my = (za + zb) / 2, (ya + yb) / 2
    phi = math.degrees(math.atan2(dz, dy))
    while phi > 90:
        phi -= 180
    while phi <= -90:
        phi += 180
    xt = t if xt is None else xt
    if abs(phi) <= 45:
        frm, to, ang = (x - xt / 2, my - L / 2, mz - t / 2), (x + xt / 2, my + L / 2, mz + t / 2), phi
    else:
        ang = phi - 90 if phi > 0 else phi + 90
        frm, to = (x - xt / 2, my - t / 2, mz - L / 2), (x + xt / 2, my + t / 2, mz + L / 2)
    rot = ("x", round(ang, 3), (x, round(my, 4), round(mz, 4))) if abs(ang) > 0.01 else None
    return m.add(frm, to, mat, rot=rot, name=name, emission=emission, skip=skip)


def seg_xy(m, p0, p1, t, mat, z=8.0, zt=None, over=0.25, name="seg", emission=0, skip=()):
    """Same as seg() in the XY plane (points (x, y)), tilted about Z."""
    (xa, ya), (xb, yb) = p0, p1
    dx, dy = xb - xa, yb - ya
    L = math.hypot(dx, dy) + 2 * over
    mx, my = (xa + xb) / 2, (ya + yb) / 2
    phi = math.degrees(math.atan2(dx, dy))
    while phi > 90:
        phi -= 180
    while phi <= -90:
        phi += 180
    zt = t if zt is None else zt
    if abs(phi) <= 45:
        frm, to, ang = (mx - t / 2, my - L / 2, z - zt / 2), (mx + t / 2, my + L / 2, z + zt / 2), -phi
    else:
        ang = -(phi - 90 if phi > 0 else phi + 90)
        frm, to = (mx - L / 2, my - t / 2, z - zt / 2), (mx + L / 2, my + t / 2, z + zt / 2)
    rot = ("z", round(ang, 3), (round(mx, 4), round(my, 4), z)) if abs(ang) > 0.01 else None
    return m.add(frm, to, mat, rot=rot, name=name, emission=emission, skip=skip)


def diamond(m, cy, cz, half, xt, mat, x=8.0, name="diamond", emission=0, skip=()):
    """Square turned 45 degrees about X: a diamond with corners half units above/below/beside (cz, cy)."""
    s = half * math.sqrt(2) / 2
    return m.add((x - xt / 2, cy - s, cz - s), (x + xt / 2, cy + s, cz + s), mat,
                 rot=("x", 45, (x, cy, cz)), name=name, emission=emission, skip=skip)


def catmull(pts, step=2.0):
    """Resample a Catmull-Rom curve through pts [(a, b)] at ~step spacing."""
    P = [pts[0]] + list(pts) + [pts[-1]]
    dense = []
    for i in range(1, len(P) - 2):
        p0, p1, p2, p3 = P[i - 1], P[i], P[i + 1], P[i + 2]
        for k in range(24):
            t = k / 24
            dense.append(tuple(0.5 * ((2 * p1[j]) + (-p0[j] + p2[j]) * t + (2 * p0[j] - 5 * p1[j] + 4 * p2[j] - p3[j]) * t * t
                                      + (-p0[j] + 3 * p1[j] - 3 * p2[j] + p3[j]) * t ** 3) for j in range(2)))
    dense.append(tuple(pts[-1]))
    out, acc = [dense[0]], 0.0
    for a, b in zip(dense, dense[1:]):
        acc += math.dist(a, b)
        if acc >= step:
            out.append(b)
            acc = 0.0
    if math.dist(out[-1], pts[-1]) > step * 0.4:
        out.append(tuple(pts[-1]))
    else:
        out[-1] = tuple(pts[-1])
    return out


def world(t: Texel):
    """Texel centre after the box's own rotation (model space)."""
    b = t.box
    p = [t.x, t.y, t.z]
    if not b.rot:
        return tuple(p)
    axis, ang, o = b.rot
    a = math.radians(ang)
    c, s = math.cos(a), math.sin(a)
    x, y, z = p[0] - o[0], p[1] - o[1], p[2] - o[2]
    if axis == "x":
        y, z = c * y - s * z, s * y + c * z
    elif axis == "y":
        x, z = c * x + s * z, -s * x + c * z
    else:
        x, y = c * x - s * y, s * x + c * y
    return (x + o[0], y + o[1], z + o[2])


def fan(m, pivot, R, a0, a1, n, leaf, x0=7.0, dx=0.2, t=0.3, name="slat", emission=0, rin=0.0, edge=None, whole=False):
    """n rigid slats from angle a0 to a1 (degrees from +Y toward +Z) around pivot (z, y), stacked along X by dx.
    leaf(i, r, phi, z, y) -> palette ref or None paints each slat's broad faces in model coordinates, so the
    picture, pleats and rim run across the slats; slat edges take ``edge`` (or stay unpainted).
    whole=True paints each slat's full rectangle (straight, texel-aligned pleat edges; leaf gets the Texel as a
    6th argument so the visible fold column can be lit)."""
    pz, py = pivot
    step = (a1 - a0) / (n - 1) if n > 1 else 0
    half = abs(step) / 2 + 1.0
    width = 2 * R * math.sin(math.radians(half)) + 0.5
    if whole:
        width = 2 * R * math.sin(math.radians(abs(step) / 2)) + 0.6
    out = []
    for i in range(n):
        phi = a0 + step * i

        def mat(tx, i=i, phi=phi):
            if tx.d not in ("east", "west"):
                return edge
            _, y, z = world(tx)
            r = math.hypot(z - pz, y - py)
            p = math.degrees(math.atan2(z - pz, y - py))
            if r > R or r < rin or (not whole and abs(p - phi) > half):
                return None
            if whole:
                return leaf(i, r, p, z, y, tx)
            return leaf(i, r, p, z, y)
        tip = (pz + math.sin(math.radians(phi)) * R, py + math.cos(math.radians(phi)) * R)
        b = seg(m, (pz, py), tip, width, mat, x=x0 + dx * i, xt=t, over=0.0, name=f"{name}_{i}", emission=emission)
        b.shade = False
        out.append(b)
    return out
