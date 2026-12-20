#!/usr/bin/env python3
"""Modelling kit for the Fields / Rustwood mob remake (docs/modules/mob_remake.md §4).

Builds on mob_bodies_common.Body (same model grammar, tintindex 0 on every face, one atlas per body) and adds:

* a transform stack (``with rig.rot(axis, angle, pivot):``) so limbs can be posed hierarchically - shoulder ->
  elbow -> fist -> weapon. At emit time the composed rotation is split into an exact 90-degree permutation
  (applied to the box coordinates) and one residual element rotation of -45/-22.5/0/22.5/45 on a single axis,
  which is all the item model format allows. Rotations that cannot be expressed that way are snapped to the
  nearest legal one (and reported with ``--strict-rot``);
* painters: 3-4 value ramps with a lit top row, a mid band and a shaded lower band per side face, plus regular
  overlay patterns (straw strands, weave, rivets, seams, grain, fur strokes) - no noise;
* a frames sheet writer (model alone, every frame, four views) used next to tools/pack/preview_mobs.py.

Model space: feet on y = 0, front = -Z, x centred on 8, 16 units = 1 block, coordinates in -16..32.
Model +X is the body's right.
"""
from __future__ import annotations

import math
import sys
from contextlib import contextmanager
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import mob_bodies_common as mb  # noqa: E402
from mob_bodies_common import Body  # noqa: E402

SIDES = ("north", "south", "east", "west")
ALLOWED = (-45.0, -22.5, 0.0, 22.5, 45.0)
SNAPS: list[str] = []
FIT_SCALE = 1.0  # extra shrink applied by build() when a pose leaves the -16..32 model space


def rot(axis, ang):
    a = math.radians(ang)
    c, s = math.cos(a), math.sin(a)
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def _decompose(R):
    """R ~= A(axis, r) @ P with P a signed permutation. Returns (axis, r, P, error)."""
    best = None
    for axis in "xyz":
        for r in ALLOWED:
            M = rot(axis, r).T @ R
            P = np.round(M)
            ok = all(sorted(abs(P[i]).tolist()) == [0, 0, 1] for i in range(3)) and abs(abs(np.linalg.det(P)) - 1) < 1e-6
            if not ok:
                continue
            err = float(np.abs(M - P).sum())
            if best is None or err < best[3] - 1e-9:
                best = (axis, r, P, err)
    return best


class _AlphaPal:
    """Palette wrapper: "ref@170" paints ref with alpha 170 (translucent shells - ooze bodies)."""

    def __init__(self, pal):
        self.pal = pal

    def rgba(self, ref):
        if "@" in ref:
            r, a = ref.split("@")
            c = self.pal.rgba(r)
            return (c[0], c[1], c[2], int(a))
        return self.pal.rgba(ref)


class Rig(Body):
    """A remade mob body. ``frame(name)`` starts a pose; boxes go through the transform stack."""

    def __init__(self, ident, note, tex=128):
        super().__init__(ident, mb.palette(), note, kind="rig", tex=tex)
        self.atlas.pal = _AlphaPal(self.atlas.pal)
        self.fit = 1.0  # authoring scale: coordinates shrink about (8, 0, 8); content part scale divides by it
        self.stack = [(np.eye(3), np.zeros(3))]

    # ------------------------------------------------------------------ poses / transforms
    def frame(self, name):
        self.pose(name)
        self.stack = [(np.eye(3), np.zeros(3))]

    @contextmanager
    def rot(self, axis, ang, pivot):
        R0, t0 = self.stack[-1]
        p = np.array(pivot, float)
        Rl = rot(axis, ang)
        # local: x -> Rl (x - p) + p ; composed: R0 (Rl (x - p) + p) + t0
        self.stack.append((R0 @ Rl, R0 @ (p - Rl @ p) + t0))
        try:
            yield
        finally:
            self.stack.pop()

    @contextmanager
    def move(self, d):
        R0, t0 = self.stack[-1]
        self.stack.append((R0, R0 @ np.array(d, float) + t0))
        try:
            yield
        finally:
            self.stack.pop()

    def point(self, p):
        """World position of local point p under the current transform."""
        R0, t0 = self.stack[-1]
        return R0 @ np.array(p, float) + t0

    def box(self, frm, to, paint, faces=mb.FACES, rot=None, name="", glow=0, key=None):  # noqa: A002
        R, t = self.stack[-1]
        lo = np.minimum(np.array(frm, float), np.array(to, float))
        hi = np.maximum(np.array(frm, float), np.array(to, float))
        if rot:  # an extra local rotation given the old way
            axis, ang, origin = rot
            if ang:
                p = np.array(origin, float)
                Rl = globals()["rot"](axis, ang)
                R, t = R @ Rl, R @ (p - Rl @ p) + t
        c, e = (lo + hi) / 2, (hi - lo) / 2
        axis, r, P, err = _decompose(R)
        if err > 0.08:
            SNAPS.append(f"{self.id}/{self.cur_name}/{name}: rotation snapped (err {err:.2f})")
        o = R @ c + t
        e2 = np.abs(P) @ e
        f = self.fit * FIT_SCALE
        if f != 1.0:
            ctr = np.array([8.0, 0.0, 8.0])
            o = (o - ctr) * f + ctr
            e2 = e2 * f
        nlo, nhi = o - e2, o + e2
        k = key if key is not None else (name or None)
        el = super().box(tuple(nlo), tuple(nhi), paint, faces, (axis, r, tuple(o)) if r else None, name, glow, k)
        return el

    def pose(self, name):
        super().pose(name)
        self.cur_name = name


# ============================================================================================ painters
def ramp(name, *idx):
    pal = mb.palette()
    if not idx:
        n = 0
        while True:
            try:
                pal.rgba(f"{name}.{n}")
            except Exception:  # noqa: BLE001
                break
            n += 1
        idx = range(n)
    return [f"{name}.{i}" for i in idx]


def mat(r, pat=None, top=None, bottom=None, band=True):
    """Shaded material. r: refs dark -> light (3-5). Up = lightest, down = darkest; sides: lit top row, base,
    a darker lower band (lower third on faces 6+ tall) and a shaded bottom row. ``pat(face, x, y, w, h)`` is
    drawn first (None = fall through)."""
    n = len(r)
    lit, base = r[-1], r[-2] if n >= 2 else r[0]
    low = r[-3] if n >= 3 else r[0]
    dark = r[-4] if n >= 4 else r[0]

    def f(face, x, y, w, h):
        if pat:
            v = pat(face, x, y, w, h)
            if v is not None:
                return v or None
        if face == "up":
            return top or lit
        if face == "down":
            return bottom or r[0]
        if h >= 3 and y == 0:
            return lit
        if h >= 3 and y == h - 1:
            return dark if h >= 6 else low
        if band and h >= 6 and y >= h - max(2, h // 3):
            return low
        return base
    return f


def solid(ref):
    return lambda face, x, y, w, h: ref


def lay(*pats):
    """First pattern that returns a value wins (use as ``pat`` of mat)."""
    def f(face, x, y, w, h):
        for p in pats:
            if p is None:
                continue
            v = p(face, x, y, w, h)
            if v is not None:
                return v
        return None
    return f


def on(faces, fn):
    faces = (faces,) if isinstance(faces, str) else faces
    return lambda face, x, y, w, h: fn(x, y, w, h) if face in faces else None


def vstripes(ref, every=3, off=0, faces=SIDES, skip_edges=True):
    def f(face, x, y, w, h):
        if face in faces and (x + off) % every == 0 and (not skip_edges or 0 < y < h - 1):
            return ref
        return None
    return f


def hstripes(ref, every=3, off=0, faces=SIDES):
    def f(face, x, y, w, h):
        if face in faces and (y + off) % every == every - 1 and y < h - 1:
            return ref
        return None
    return f


def straw(refs, faces=SIDES + ("up",)):
    """Straw / thatch strands: vertical strands cycling through refs, a darker knot every 4th row on odd strands."""
    def f(face, x, y, w, h):
        if face not in faces:
            return None
        if face == "up":
            return refs[(x + y) % 2 + 1] if len(refs) > 2 else refs[-1]
        i = (x * 2 + (y // 3)) % len(refs)
        if y == 0:
            return refs[-1]
        return refs[i]
    return f


def weave(a, b, faces=SIDES):
    return lambda face, x, y, w, h: (a if (x + y) % 2 == 0 else b) if face in faces else None


def rivets(ref, ex=3, ey=3, ox=1, oy=1, faces=SIDES):
    def f(face, x, y, w, h):
        if face in faces and x % ex == ox % ex and y % ey == oy % ey and 0 < x < w - 1 and 0 < y < h - 1:
            return ref
        return None
    return f


def edge(ref, faces=SIDES, top=True, bottom=True, sides=True):
    def f(face, x, y, w, h):
        if face not in faces:
            return None
        if (top and y == 0) or (bottom and y == h - 1) or (sides and (x == 0 or x == w - 1)):
            return ref
        return None
    return f


def rag(cut_every=2, depth=1, faces=SIDES):
    """Ragged bottom edge: transparent notches (returns '' = cut)."""
    def f(face, x, y, w, h):
        if face in faces and y >= h - depth and (x // cut_every) % 2 == 1:
            return ""
        return None
    return f


def pts(table, faces=("north",)):
    """{(x, y): ref}; negative coords count from the right / bottom edge."""
    def f(face, x, y, w, h):
        if face not in faces:
            return None
        for (px, py), ref in table.items():
            if (px if px >= 0 else w + px) == x and (py if py >= 0 else h + py) == y:
                return ref
        return None
    return f


def rows(table, faces=("north",)):
    """Face drawn from strings: {row: "string"} chars map to refs via table['_'] dict, '.' = no mark.
    Rows/cols are centred on the face."""
    key = table["_"]
    lines = table["rows"]

    def f(face, x, y, w, h):
        if face not in faces:
            return None
        H = len(lines)
        W = max(len(l) for l in lines)
        oy = table.get("y", (h - H) // 2)
        ox = (w - W) // 2
        yy, xx = y - oy, x - ox
        if 0 <= yy < H and 0 <= xx < len(lines[yy]):
            ch = lines[yy][xx]
            if ch != ".":
                return key[ch]
        return None
    return f


# ============================================================================================ previews
def frames_sheet(bodies, out: Path, scale=7, size=(230, 230)):
    return mb.body_sheet(bodies, out, scale, size)


def write(bodies, decl: Path, header: str):
    mb.write_bodies(bodies, decl, header)
    if SNAPS:
        print(f"{len(SNAPS)} snapped rotation(s):")
        for s in SNAPS[:40]:
            print("  " + s)


# ============================================================================================ finishing
def ground(rig: Rig, floating=False):
    """Lifts any frame whose lowest point dips below y = 0 (swinging boots, crouches) back onto the ground."""
    if floating:
        return
    for fr, els in rig.frames.items():
        lo, _ = rig.bbox(fr)
        dy = -float(lo[1])
        if dy > 0.01:
            for el in els:
                el["from"][1] = round(el["from"][1] + dy, 4)
                el["to"][1] = round(el["to"][1] + dy, 4)
                if "rotation" in el:
                    el["rotation"]["origin"][1] = round(el["rotation"]["origin"][1] + dy, 4)
                assert el["to"][1] <= 32, f"{rig.id}/{fr}: lifted coordinate {el['to'][1]} outside -16..32"


# ============================================================================================ limbs
def leg(r: Rig, x0, x1, z0, z1, hip, knee, swing, bend, thigh, shin, boot, toe=2.0, boot_h=2.5, name="leg",
        sole=None, cuff=None):
    """Hip-pivoted leg: thigh hip..knee, shin knee..0 with a boot whose toe sticks out ``toe`` to the front.
    swing > 0 = leg forward; bend < 0 = shin folds back (knee)."""
    cx, cz = (x0 + x1) / 2, (z0 + z1) / 2
    with r.rot("x", swing, (cx, hip, cz)):
        r.box((x0, knee, z0), (x1, hip, z1), thigh, name=f"{name}_thigh")
        with r.rot("x", bend, (cx, knee, cz)):
            r.box((x0 + 0.15, boot_h, z0 + 0.15), (x1 - 0.15, knee + 0.01, z1 - 0.15), shin, name=f"{name}_shin")
            if cuff:
                r.box((x0 - 0.2, boot_h, z0 - 0.2), (x1 + 0.2, boot_h + 1, z1 + 0.2), cuff, name=f"{name}_cuff")
            r.box((x0 - 0.1, 0, z0 - toe), (x1 + 0.1, boot_h, z1 + 0.1), boot, name=f"{name}_boot")
            if sole:
                r.box((x0 - 0.15, 0, z0 - toe - 0.05), (x1 + 0.15, 0.5, z1 + 0.15), sole, name=f"{name}_sole")


def arm(r: Rig, x0, x1, z0, z1, top, elbow, wrist, swing, bend, upper, fore, fist, fist_h=2.5, name="arm",
        hold=None, cuff=None, fist_paint_key=None):
    """Shoulder-pivoted arm hanging from ``top``. swing > 0 = arm forward/up (90 = pointing forward); bend > 0 =
    forearm lifts forward at the elbow. ``hold(r, cx, y, cz)`` draws a held item in the fist frame (fist centre)."""
    cx, cz = (x0 + x1) / 2, (z0 + z1) / 2
    with r.rot("x", swing, (cx, top - 1, cz)):
        r.box((x0, elbow, z0), (x1, top, z1), upper, name=f"{name}_upper")
        with r.rot("x", bend, (cx, elbow, cz)):
            r.box((x0 + 0.1, wrist, z0 + 0.1), (x1 - 0.1, elbow + 0.01, z1 - 0.1), fore, name=f"{name}_fore")
            if cuff:
                r.box((x0 - 0.2, wrist, z0 - 0.2), (x1 + 0.2, wrist + 1.2, z1 + 0.2), cuff, name=f"{name}_cuff")
            r.box((x0 - 0.05, wrist - fist_h, z0 - 0.05), (x1 + 0.05, wrist, z1 + 0.05), fist,
                  name=fist_paint_key or f"{name}_fist")
            if hold:
                hold(r, cx, wrist - fist_h / 2, cz)


# ============================================================================================ content
def set_body(path: Path, ident: str, body_yaml: str):
    """Replaces the ``body:`` block of mob ``ident`` in a content file (keeps every other line)."""
    lines = path.read_text(encoding="utf-8").split("\n")
    start = next(i for i, l in enumerate(lines) if l.rstrip() == f"{ident}:")
    end = next((i for i in range(start + 1, len(lines)) if lines[i] and not lines[i].startswith(" ")
                and not lines[i].startswith("#")), len(lines))
    # trailing comments / blanks before the next mob belong to the gap, not to this mob
    while end - 1 > start and (not lines[end - 1].strip() or lines[end - 1].startswith("#")):
        end -= 1
    b0 = next((i for i in range(start + 1, end) if lines[i].rstrip() == "  body:" or lines[i].startswith("  body: ")),
              None)
    new = ["  body:"] + ["    " + l for l in body_yaml.strip("\n").split("\n")]
    if b0 is None:
        lines[end:end] = new
    else:
        b1 = b0 + 1
        while b1 < end and (lines[b1].startswith("    ") or not lines[b1].strip()):
            b1 += 1
        while b1 - 1 > b0 and not lines[b1 - 1].strip():
            b1 -= 1
        lines[b0:b1] = new
    path.write_text("\n".join(lines), encoding="utf-8")


def body_yaml(model, ps, frames, shadow=0.45, extra="", walk=None, attack="atk", parts_extra=""):
    """Standard body block for a remade rig ``mob_body/<model>`` at part scale ps (feet on the ground)."""
    w = walk if walk is not None else [f"mob_body/{model}_{f}" for f in frames if f in ("a", "b", "c")]
    at = round(0.5 * ps, 4)
    walk_s = f", walk: [{', '.join(w)}]" if w else ""
    atk_s = f", attack: mob_body/{model}_{attack}" if attack else ""
    s = f"hide_base: true\nshadow: {shadow}\n{extra}".rstrip("\n") + "\nparts:\n"
    s += f"  - {{model: mob_body/{model}, at: [0, {at}, 0], scale: {round(ps, 4)}{walk_s}{atk_s}}}\n"
    s += parts_extra
    return s


# ============================================================================================ close-up sheet
def zoom(bodies, out: Path, cell=300, views=None):
    """Close look at every frame of each body with the composite renderer's lighting (tools/pack/preview_mobs.py):
    row per body = frames from the 3/4 front, then side / back 3/4 / front of the first frame and a 2-block
    player bar for scale."""
    sys.path.insert(0, str(HERE.parent))
    import preview_mobs as pm
    from PIL import Image, ImageDraw
    views = views or [(35, 18), (90, 0), (215, 18), (0, 6)]
    rows_ = []
    for b in bodies:
        fr = list(b.frames)
        mids = [b.model_id(f) for f in fr]
        pm.load_model.cache_clear()
        sets = [(f"{f}", pm.part_faces(m, [0, 0.5, 0], 1.0), views[0]) for f, m in zip(fr, mids)]
        base = pm.part_faces(mids[0], [0, 0.5, 0], 1.0)
        names = ["side", "back", "front"]
        sets += [(names[i], base, v) for i, v in enumerate(views[1:])]
        allp = np.concatenate([f[0] for _, fs, _ in sets for f in fs])
        span = max(float(allp.max(axis=0)[i] - allp.min(axis=0)[i]) for i in range(3))
        ppb = (cell - 30) / max(span, 2.0)
        cells = []
        for name, fs, v in sets:
            right, up, c = pm.camera(*v)
            pts_ = np.concatenate([f[0] for f in fs])
            sx, sy = pts_ @ right, -(pts_ @ up)
            ox = cell / 2 - (sx.min() + sx.max()) / 2 * ppb
            oy = cell - 12 - sy.max() * ppb
            img, z = pm.raster([], v, ppb, (cell, cell), (ox, oy))
            tr = []
            pm.raster(fs, v, ppb, (cell, cell), (ox, oy), img, z, trans=tr)
            pm.blend(img, z, tr)
            g = int(cell - 12)
            img[g:g + 1, :, :3] = (70, 64, 60)
            im = Image.fromarray(img, "RGBA")
            d = ImageDraw.Draw(im)
            d.rectangle([2, g - 2 * ppb, 6, g], fill=(78, 84, 96))
            d.text((10, 4), name, fill=(200, 190, 180))
            cells.append(im)
        rows_.append((b.id, cells))
    W = max(len(c) for _, c in rows_) * cell
    sheet = Image.new("RGB", (W, len(rows_) * (cell + 16)), (22, 20, 21))
    d = ImageDraw.Draw(sheet)
    for i, (t, cs) in enumerate(rows_):
        y = i * (cell + 16)
        d.text((6, y + 2), t, fill=(240, 232, 210))
        for j, c in enumerate(cs):
            sheet.paste(c, (j * cell, y + 16))
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out)
    return out


# ============================================================================================ round parts
def disc(r: Rig, c, radius, thick, paint, axis="z", name="disc", teeth=0, tooth=None, tooth_len=1.2, tooth_w=1.0,
         spokes=None, hub=None, hub_r=1.2, phase=0.0):
    """Octagonal disc (two boxes, one turned 45 degrees about the disc normal) with optional teeth (16 or 8 around
    the rim), spokes and a hub. axis = disc normal ("z" faces front, "x" faces the side, "y" lies flat)."""
    cx, cy, cz = c
    a = radius * 0.8284 / 2 * 1.0  # half side of the octagon's square so that corners sit near radius
    s = radius * 0.7071 + a * 0.0
    h = thick / 2
    ext = {"z": ((s, s, h)), "x": ((h, s, s)), "y": ((s, h, s))}[axis]
    lo = (cx - ext[0], cy - ext[1], cz - ext[2])
    hi = (cx + ext[0], cy + ext[1], cz + ext[2])
    with r.rot(axis, phase, c):
        r.box(lo, hi, paint, name=f"{name}_a")
        with r.rot(axis, 45, c):
            r.box(tuple(v + 0.01 * (i != "xyz".index(axis)) * 0 for i, v in enumerate(lo)), hi, paint, name=f"{name}_b")
        if teeth:
            step = 360 / teeth
            for i in range(teeth):
                ang = i * step
                tl = {"z": ((-tooth_w / 2, s - 0.2, -h * 0.8), (tooth_w / 2, s + tooth_len, h * 0.8)),
                      "x": ((-h * 0.8, s - 0.2, -tooth_w / 2), (h * 0.8, s + tooth_len, tooth_w / 2)),
                      "y": ((-tooth_w / 2, -h * 0.8, s - 0.2), (tooth_w / 2, h * 0.8, s + tooth_len))}[axis]
                with r.rot(axis, ang, c):
                    r.box((cx + tl[0][0], cy + tl[0][1], cz + tl[0][2]), (cx + tl[1][0], cy + tl[1][1], cz + tl[1][2]),
                          tooth or paint, name=f"{name}_tooth")
        if spokes:
            sp_paint, n = spokes
            for i in range(n):
                with r.rot(axis, i * 180 / n, c):
                    sl = {"z": ((-0.5, -s + 0.3, -h - 0.2), (0.5, s - 0.3, h + 0.2)),
                          "x": ((-h - 0.2, -s + 0.3, -0.5), (h + 0.2, s - 0.3, 0.5)),
                          "y": ((-0.5, -h - 0.2, -s + 0.3), (0.5, h + 0.2, s - 0.3))}[axis]
                    r.box((cx + sl[0][0], cy + sl[0][1], cz + sl[0][2]), (cx + sl[1][0], cy + sl[1][1], cz + sl[1][2]),
                          sp_paint, name=f"{name}_spoke")
        if hub:
            hh = {"z": (hub_r, hub_r, h + 0.5), "x": (h + 0.5, hub_r, hub_r), "y": (hub_r, h + 0.5, hub_r)}[axis]
            r.box((cx - hh[0], cy - hh[1], cz - hh[2]), (cx + hh[0], cy + hh[1], cz + hh[2]), hub, name=f"{name}_hub")


def quad_legs(r: Rig, legs, swing, name="leg"):
    """legs: [(x0, x1, z0, z1, hip_y, knee_y, phase, thigh, shin, hoof, bend)] - x swing about the hip,
    diagonal pairs by phase (+1 / -1); bend folds the lower leg (negative = back, hind legs positive)."""
    for i, (x0, x1, z0, z1, hip, knee, ph, thigh, shin, hoof, bend) in enumerate(legs):
        cx, cz = (x0 + x1) / 2, (z0 + z1) / 2
        with r.rot("x", swing * ph, (cx, hip, cz)):
            r.box((x0, knee, z0), (x1, hip, z1), thigh, name=f"{name}{i}_thigh")
            with r.rot("x", bend, (cx, knee, cz)):
                r.box((x0 + 0.2, 1.2, z0 + 0.2), (x1 - 0.2, knee + 0.01, z1 - 0.2), shin, name=f"{name}{i}_shin")
                r.box((x0 - 0.1, 0, z0 - 0.3), (x1 + 0.1, 1.4, z1 + 0.1), hoof, name=f"{name}{i}_hoof")


def spider_leg(r: Rig, root, yaw, length, drop, femur, tibia, knee=None, w=1.2, name="sleg", claw=None, lift=0.0):
    """Clockwork arthropod leg in one yaw: horizontal femur out along local +x from ``root``, a knee joint
    (raised by ``lift``), tibia straight down ``drop`` to the foot. yaw (degrees about y, multiples of 22.5) aims
    the leg; the walk adds +-22.5 to it."""
    x, y, z = root
    with r.rot("y", yaw, (x, y, z)):
        r.box((x, y - w / 2, z - w / 2), (x + length, y + w / 2, z + w / 2), femur, name=f"{name}_femur")
        jx = x + length
        r.box((jx - w * 0.75, y - w * 0.75, z - w * 0.75), (jx + w * 0.75, y + w * 0.75 + lift, z + w * 0.75),
              knee or femur, name=f"{name}_knee")
        r.box((jx - w / 2 + 0.1, y - drop, z - w / 2 + 0.1), (jx + w / 2 - 0.1, y, z + w / 2 - 0.1), tibia,
              name=f"{name}_tibia")
        if claw:
            claw(r, jx, y - drop, z)


def build(fn, *args):
    """Runs a body builder; if a pose leaves the -16..32 model space, shrinks the authoring scale 4% at a time.
    The returned rig carries ``scale_fit`` (total authoring scale) for the content part scale."""
    global FIT_SCALE
    FIT_SCALE = 1.0
    while True:
        try:
            r = fn(*args)
            r.scale_fit = r.fit * FIT_SCALE
            FIT_SCALE = 1.0
            return r
        except AssertionError as e:
            if "outside -16..32" not in str(e) or FIT_SCALE < 0.6:
                raise
            FIT_SCALE = round(FIT_SCALE - 0.04, 3)
