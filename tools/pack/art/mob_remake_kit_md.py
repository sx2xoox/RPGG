"""Shared kit for the region 5/6 monster remakes (docs/modules/mob_remake.md §4, 잿빛 늪 / 공허 심연).

Used by mob_remake_mire.py and mob_remake_deep.py. Every monster is ONE standalone rig model (head, body, limbs,
weapon/props baked in) with frames ``main`` (rest), ``a``/``b`` (walk), optional ``c``, and ``atk`` (attack / cast),
written as ``mob_body/remake/<id>{,_a,_b,_c,_atk}`` with one atlas ``textures/item/mob_body/remake/<id>.png``.

Model grammar (mob_bodies_common.Body): feet on y = 0 (nothing below), facing -Z, x centred on 8, +x = body right,
16 units = 1 block, coordinates in -16..32, element rotations on one axis in 22.5 degree steps, every face tintindex 0.

Geometry helpers
    seg(b, p0, p1, w, d, paint)   box running from p0 to p1: the long axis and a single <=45 degree rotation are picked
                                  so the box points as close as possible to p1 (22.5 degree grid); returns the real end
    limb chains                   ``chain`` walks a list of (pitch, length) from a start point in the y-z plane
                                  (pitch 0 = straight down, 90 = forward (-z), 180 = up, -45 = back)
    octo / dome                   octagonal prisms and stacked domes for round bodies (box + the same box turned 45)
Painters  ``mat(R, *patterns)``: shaded material (up lit, down dark, side faces lit top row / dark bottom rows) with
          regular patterns layered on top (no noise, ART.md §3); ``art`` paints ASCII pixel art on one face.
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import mob_bodies_common as mb  # noqa: E402
from mob_bodies_common import Body  # noqa: E402
from cosmetic_models import rot_matrix  # noqa: E402
import cosmetic_models as cmod  # noqa: E402

RP = mb.RP
SIDES = ("north", "south", "east", "west")
ALL = SIDES + ("up", "down")
ANGLES = (-45.0, -22.5, 0.0, 22.5, 45.0)
_PAL = None


def pal():
    global _PAL
    if _PAL is None:
        _PAL = mb.palette()
    return _PAL


# ============================================================================================ body
class RBody(Body):
    """One remade monster: id ``remake/<mob>``; frame ``main`` first."""

    def __init__(self, mob, note, tex=256):
        super().__init__(f"remake/{mob}", pal(), note, tex=tex)
        self.mob = mob
        self.auto = 0

    k = 1.0          # drawing scale about (8, 0, 8): nominal units -> model units (texel counts stay nominal)

    def S(self, p):
        k = self.k
        mx, mz = self.mass or (1.0, 1.0)
        return [8 + (p[0] - 8) * k * mx, p[1] * k, 8 + (p[2] - 8) * k * mz]

    def box(self, frm, to, paint, faces=mb.FACES, rot=None, name="", glow=0, key=None):
        frm = [float(v) for v in frm]
        to = [float(v) for v in to]
        lo = [min(a, c) for a, c in zip(frm, to)]
        hi = [max(a, c) for a, c in zip(frm, to)]
        if key is None:
            key = name or None
        slo, shi = self.S(lo), self.S(hi)
        slo = [max(-16.0, v) for v in slo]
        shi = [min(32.0, v) for v in shi]
        if not rot:
            slo[1] = max(0.0, slo[1])                            # nothing below the feet
        slo = [min(v, 31.95) for v in slo]
        shi = [max(h_, l_ + 0.05) for h_, l_ in zip(shi, slo)]
        el = {"name": name, "from": [round(v, 4) for v in slo], "to": [round(v, 4) for v in shi], "faces": {}}
        if rot:
            axis, ang, origin = rot
            assert ang in ANGLES, f"{self.id}/{name}: angle {ang}"
            if ang:
                el["rotation"] = {"angle": ang, "axis": axis, "origin": [round(v, 4) for v in self.S(origin)]}
        if glow:
            el["light_emission"] = glow
        uvk = 16 / self.atlas.size
        for f in faces:
            w, h = cmod.face_size(lo, hi, f)
            tw, th = max(1, int(round(w))), max(1, int(round(h)))
            fk = None if key is None else (key, f)
            r = self.atlas.face(tw, th, lambda x, y, W, H, f=f: paint(f, x, y, W, H), fk)
            x0, y0, rw, rh = r
            el["faces"][f] = {"uv": [x0 * uvk, y0 * uvk, (x0 + rw) * uvk, (y0 + rh) * uvk], "texture": "#0",
                              "tintindex": 0}
        self.cur.append(el)
        return el

    def models(self):
        return [self.model_id(f) for f in self.frames]

    def mid(self, frame):
        return self.model_id(frame)


def write(bodies, decl: Path, header: str):
    (mb.TEXTURES / "remake").mkdir(parents=True, exist_ok=True)
    (mb.MODELS / "remake").mkdir(parents=True, exist_ok=True)
    for b in bodies:
        n = sum(len(v) for v in b.frames.values())
        for fr, els in b.frames.items():
            assert len(els) <= 150, f"{b.mob}/{fr}: {len(els)} elements"
    mb.write_bodies(bodies, decl, header)
    # credit line: point at the remake generators
    for b in bodies:
        if b.id in mb.ROUND:
            continue
        for fr in b.frames:
            p = mb.MODELS / f"{b.model_id(fr).removeprefix('mob_body/')}.json"
            t = p.read_text(encoding="utf-8").replace("tools/pack/art/mob_bodies_*.py",
                                                     "tools/pack/art/mob_remake_*.py")
            p.write_text(t, encoding="utf-8")


# ============================================================================================ geometry
def _best(u):
    u = np.asarray(u, float)
    u = u / (np.linalg.norm(u) + 1e-12)
    best = None
    for ax in "xyz":
        for a in ANGLES:
            R = rot_matrix(ax, a)
            for L in range(3):
                for sg in (1, -1):
                    v = R[:, L] * sg
                    score = float(v @ u) - abs(a) * 1e-6
                    if best is None or score > best[0]:
                        best = (score, ax, a, L, sg)
    return best


def seg(b, p0, p1, w, d, paint, name, glow=0, ext=0.0, key=None):
    """Box from p0 to p1 with cross-section (w, d) (first / second remaining axis). Returns the real end point."""
    p0, p1 = np.asarray(p0, float), np.asarray(p1, float)
    v = p1 - p0
    ln = float(np.linalg.norm(v))
    _, ax, a, L, sg = _best(v)
    m = p0 + v / 2
    size = [0.0, 0.0, 0.0]
    rest = [i for i in range(3) if i != L]
    size[L] = ln + ext
    size[rest[0]], size[rest[1]] = w, d
    half = np.array(size) / 2
    rot = (ax, a, tuple(m)) if a else None
    b.box(tuple(m - half), tuple(m + half), paint, rot=rot, name=name, glow=glow, key=key)
    R = rot_matrix(ax, a)
    e = np.zeros(3)
    e[L] = sg * ln / 2
    return tuple(m + R @ e)


def pdir(pitch):
    """Unit direction in the y-z plane: pitch 0 = down, 90 = forward (-z), 180 = up, -90 = back."""
    t = math.radians(pitch)
    return np.array([0.0, -math.cos(t), -math.sin(t)])


def sdir(roll, side):
    """Unit direction in the x-y plane: roll 0 = down, 90 = straight out to ``side`` (+1 right / -1 left)."""
    t = math.radians(roll)
    return np.array([math.sin(t) * side, -math.cos(t), 0.0])


def chain(b, start, steps, paint, name, joint=None):
    """steps: [(dir vector or pitch, length, w, d)] -> list of joint points (start included)."""
    pts = [tuple(start)]
    p = np.asarray(start, float)
    for i, (dr, ln, w, d) in enumerate(steps):
        u = pdir(dr) if not hasattr(dr, "__len__") else np.asarray(dr, float) / np.linalg.norm(dr)
        e = seg(b, p, p + u * ln, w, d, paint if not isinstance(paint, (list, tuple)) else paint[i], f"{name}{i}")
        p = np.asarray(e)
        if joint and i < len(steps) - 1:
            j = min(w, d) / 2 + 0.15
            b.box(tuple(p - j), tuple(p + j), joint, name=f"{name}j{i}")
        pts.append(tuple(p))
    return pts


def cube(b, c, half, paint, name, glow=0, rot=None):
    c = np.asarray(c, float)
    h = np.asarray(half if hasattr(half, "__len__") else (half, half, half), float)
    r = (rot[0], rot[1], tuple(c)) if rot else None
    b.box(tuple(c - h), tuple(c + h), paint, name=name, glow=glow, rot=r)


def octo(b, cx, cz, y0, y1, rx, rz, paint, name, paint45=None, k=None):
    """Rounded prism: three axis boxes (wide-short, middle, narrow-long) - an octagon-like outline without rotation."""
    b.box((cx - rx, y0, cz - rz * 0.56), (cx + rx, y1, cz + rz * 0.56), paint, name=name)
    if min(rx, rz) > 1.0:
        b.box((cx - rx * 0.56, y0, cz - rz), (cx + rx * 0.56, y1, cz + rz), paint45 or paint, name=name + "_o")
        b.box((cx - rx * 0.86, y0, cz - rz * 0.86), (cx + rx * 0.86, y1, cz + rz * 0.86), paint45 or paint,
              name=name + "_m")


def dome(b, cx, cz, y0, layers, paint, name, octagonal=True, paints=None):
    """layers: [(rx, rz, h)] from the bottom up; each an octagonal (or plain) slab on the previous."""
    y = y0
    for i, (rx, rz, h) in enumerate(layers):
        p = paints[i] if paints else paint
        if octagonal and min(rx, rz) > 1.2:
            octo(b, cx, cz, y, y + h, rx, rz, p, f"{name}{i}")
        else:
            b.box((cx - rx, y, cz - rz), (cx + rx, y + h, cz + rz), p, name=f"{name}{i}")
        y += h
    return y


# ============================================================================================ painters
def mat(R, *pats, flat_sides=False):
    """R: 4 refs dark -> light. up = R[3], down = R[0], sides R[2] with a lit top row and dark bottom rows."""
    def f(face, x, y, w, h):
        for p in pats:
            if p is None:
                continue
            r = p(face, x, y, w, h)
            if r:
                return r
        if face == "up":
            return R[3]
        if face == "down":
            return R[0]
        if flat_sides:
            return R[2]
        if h >= 3 and y == 0:
            return R[3]
        if h >= 4 and y == h - 1:
            return R[0]
        if h >= 7 and y == h - 2:
            return R[1]
        return R[2]
    return f


def solid(ref):
    return lambda face, x, y, w, h: ref


def on(faces, fn):
    """Restrict a mark fn(x, y, w, h) to ``faces``."""
    faces = (faces,) if isinstance(faces, str) else faces
    return lambda face, x, y, w, h: fn(x, y, w, h) if face in faces else None


def vlines(ref, every=3, off=1, faces=SIDES, top=1, bottom=0):
    return on(faces, lambda x, y, w, h: ref if (x + off) % every == 0 and top <= y < h - bottom else None)


def hlines(ref, every=3, off=1, faces=SIDES):
    return on(faces, lambda x, y, w, h: ref if (y + off) % every == 0 else None)


def dots(ref, px=4, py=3, shift=2, faces=ALL, off=0):
    return on(faces, lambda x, y, w, h: ref if y % py == off % py and (x + (y // py) * shift) % px == 0 else None)


def bottom(ref, n=1, faces=SIDES):
    return on(faces, lambda x, y, w, h: ref if y >= h - n else None)


def top(ref, n=1, faces=SIDES):
    return on(faces, lambda x, y, w, h: ref if y < n else None)


def edges(ref, faces=SIDES):
    return on(faces, lambda x, y, w, h: ref if x in (0, w - 1) else None)


def tatter(ref_a, ref_b, faces=SIDES, n=2):
    """Ragged hem: the last ``n`` rows alternate two darker refs in a saw pattern."""
    def m(x, y, w, h):
        if y >= h - n:
            k = (x + (h - 1 - y)) % 3
            return ref_a if k == 0 else (ref_b if k == 1 else None)
        return None
    return on(faces, m)


def zig(ref, faces=SIDES, cols=(0.3, 0.7), every=2, start=1):
    """Fissure lines: a zig-zag down each listed fraction of the face width."""
    def m(x, y, w, h):
        if y < start:
            return None
        for c in cols:
            x0 = int(c * w)
            if x == x0 + ((y // every) % 2):
                return ref
        return None
    return on(faces, m)


def scales(ref, every=3, faces=ALL):
    return on(faces, lambda x, y, w, h: ref if y % 2 == 0 and (x + (y // 2) % 2 * (every // 2 + 1)) % every == 0 else None)


def grain(ref, faces=ALL, every=3):
    return on(faces, lambda x, y, w, h: ref if x % every == 1 and (x * 3 + y) % 7 != 0 else None)


def ring_rows(refs, faces=SIDES):
    """Horizontal bands from the top: refs[i] for row i (None = keep)."""
    return on(faces, lambda x, y, w, h: refs[y] if y < len(refs) else None)


def art(face, rows, key, anchor="c", dy=0, dx=0):
    """ASCII art on one face: rows of characters, ``key`` maps characters to refs ('.' / ' ' = keep).
    anchor: c (centred), l, r horizontally; dy rows from the top (negative = from the bottom)."""
    H, W = len(rows), max(len(r) for r in rows)

    def m(x, y, w, h):
        x0 = (w - W) // 2 if anchor == "c" else (0 if anchor == "l" else w - W)
        x0 += dx
        y0 = dy if dy >= 0 else h + dy - H + 1
        yy, xx = y - y0, x - x0
        if 0 <= yy < H and 0 <= xx < len(rows[yy]):
            ch = rows[yy][xx]
            return key.get(ch)
        return None
    return on(face, m)


def glowbox(b, c, half, ref, name):
    cube(b, c, half, solid(ref), name, glow=15)


# ============================================================================================ content
def body_yaml(ident, ps, walk=("a", "b"), atk="atk", shadow=0.45, plate=0.0, extra=None, death=None, squash=False,
              pitch=False, bob=0.0, at_z=0.0):
    """The ``body:`` block text (2-space mob indent) for a remade mob."""
    base = f"mob_body/remake/{ident}"
    lines = ["  body:", "    hide_base: true", f"    shadow: {shadow}"]
    if plate:
        lines.append(f"    plate_lift: {plate}")
    if squash:
        lines.append("    squash: true")
    if pitch:
        lines.append("    pitch: true")
    if bob:
        lines.append(f"    bob: {bob}")
    if death:
        lines.append(f"    death: {death}")
    w = ", ".join(f"{base}_{x}" if x != "main" else base for x in walk) if walk else ""
    part = f"{{model: {base}, at: [0, {round(0.5 * ps, 4)}, {at_z}], scale: {round(ps, 4)}"
    if walk:
        part += f", walk: [{w}]"
    if atk:
        part += f", attack: {base}_{atk}"
    part += "}"
    lines += ["    parts:", f"      - {part}"]
    if extra:
        lines += extra
    return "\n".join(lines)


def replace_body(path: Path, ident: str, block: str):
    """Replaces the ``body:`` section of mob ``ident`` in a content yml (keeps everything else and comments)."""
    lines = path.read_text(encoding="utf-8").split("\n")
    start = next(i for i, l in enumerate(lines) if l.rstrip() == f"{ident}:")
    end = next((i for i in range(start + 1, len(lines)) if lines[i] and not lines[i].startswith(" ")
                and not lines[i].startswith("#")), len(lines))
    # trailing comment / blank lines before the next mob belong to the next mob
    while end - 1 > start and (not lines[end - 1].strip() or lines[end - 1].startswith("#")):
        end -= 1
    b0 = next((i for i in range(start + 1, end) if lines[i].startswith("  body:")), None)
    new = block.split("\n")
    if b0 is None:
        lines[end:end] = new
    else:
        b1 = next((i for i in range(b0 + 1, end) if lines[i].startswith("  ") and not lines[i].startswith("   ")),
                  end)
        lines[b0:b1] = new
    path.write_text("\n".join(lines), encoding="utf-8")


def folds(light, dark, every=4, faces=SIDES, top=1, bottom=0):
    """Cloth folds: a lit column then a shadow column every ``every`` texels."""
    def m(x, y, w, h):
        if y < top or y >= h - bottom:
            return None
        k = x % every
        return light if k == 0 else (dark if k == every - 1 else None)
    return on(faces, m)


def strips(b, x0, x1, z0, z1, y_top, lens, paint, name, t=0.5, gap=0.25, side="all"):
    """Hanging cloth tatters round a rectangle (x0..x1, z0..z1): strips of length lens[i % len] hanging from y_top
    just outside the edge (front/back rows along x, left/right rows along z)."""
    i = 0
    rows = []
    if side in ("all", "front"):
        rows.append(("f", x0, x1, z0 - t, None))
    if side in ("all", "back"):
        rows.append(("b", x0, x1, z1, None))
    if side in ("all", "sides"):
        rows += [("l", z0, z1, x0 - t, None), ("r", z0, z1, x1, None)]
    for kind, a0, a1, fixed, _ in rows:
        n = max(1, int((a1 - a0) / 2.0))
        wdt = (a1 - a0) / n
        for k in range(n):
            ln = lens[i % len(lens)]
            i += 1
            s0, s1 = a0 + k * wdt + gap / 2, a0 + (k + 1) * wdt - gap / 2
            if kind in ("f", "b"):
                b.box((s0, y_top - ln, fixed), (s1, y_top, fixed + t), paint, name=f"{name}{kind}{k}")
            else:
                b.box((fixed, y_top - ln, s0), (fixed + t, y_top, s1), paint, name=f"{name}{kind}{k}")
