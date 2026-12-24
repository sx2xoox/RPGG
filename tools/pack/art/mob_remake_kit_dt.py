#!/usr/bin/env python3
"""Modelling kit for the dunes / tundra monster remake (docs/modules/mob_remake.md §4, batch 2).

Every remade monster is ONE standalone rig model with its head, body, limbs and props baked into each frame
(no vanilla body, no neck part). This kit gives the generators (mob_remake_dunes.py, mob_remake_tundra.py):

``Rig``      a Body wrapper (mob_bodies_common.Body grammar: 16 units = 1 block, x centred on 8, front = -Z) with
             - ``feet``: the model y of the ground. Designs are written with the ground at y = 0; the rig shifts every
               element by ``feet`` so tall bodies (bosses) can use the whole -16..32 range. ``at_y(scale)`` gives the
               content ``at`` height that puts the ground under the base entity.
             - ``obox``: an oriented box. Any multiple of 22.5 degrees about one axis: 90-degree turns swap the box
               dimensions (no element rotation), the remaining -45..45 goes into the element rotation.
             - ``seg``: a limb segment from a point along an angle in one plane (yz: 0 = down, 90 = forward;
               xy: 0 = down, 90 = the body's right +x; xz: 0 = forward, 90 = right), returns its end point.
             - ``lean``: a transform context (rotation about an axis through an origin) for hunched torsos and
               tilted heads; boxes inside compose with it.
             - auto texture keys: a box named the same in several frames shares its texels (one atlas per body).
painters    ``mat`` (2-3 value-step shading: lit top row, base, darker lower third, contact shadow row) with
             overlays (streaks, bands, wraps, rims, spots, pixel decals for faces and emblems).

Model ids are ``mob_body/<mob>_rm`` (rest), ``_rm_a`` / ``_rm_b`` (walk), ``_rm_atk`` (attack / cast) and per body
extras (``_rm_c`` 4-beat gait, ``_rm_up`` / ``_rm_down`` wing beats). The old ``*_rig`` models of the previous
generators are left untouched and unused (other batches still share those files).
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
from cosmetic_models import rot_matrix  # noqa: E402
from mob_bodies_common import Body  # noqa: E402

FACES = mb.FACES
SIDES = mb.SIDES
_PAL = None
FACE_K = {"north": 11, "south": 23, "east": 37, "west": 41, "up": 53, "down": 67}


def pal():
    global _PAL
    if _PAL is None:
        _PAL = mb.palette()
    return _PAL


# ============================================================================================ geometry
def _rot(axis, ang, v):
    a = math.radians(ang)
    c, s = math.cos(a), math.sin(a)
    x, y, z = v
    if axis == "x":
        return (x, c * y - s * z, s * y + c * z)
    if axis == "y":
        return (c * x + s * z, y, -s * x + c * z)
    return (c * x - s * y, s * x + c * y, z)


def _q(a):
    """Snaps to the 22.5-degree grid."""
    return round(a / 22.5) * 22.5


class Rig:
    def __init__(self, mob, note, tex=256, feet=0.0):
        self.mob = mob
        self.b = Body(f"{mob}_rm", pal(), note, tex=tex)
        self.feet = feet
        self.xf = []                     # transform stack: (axis, angle, origin)
        self.frame_name = None
        self.ksfx = ""                   # texture key suffix: frames that repaint same-named boxes (phase looks)

    # ------------------------------------------------------------------ frames / ids
    def frame(self, name):
        self.frame_name = name
        self.b.pose(name)
        self.xf = []

    def mid(self, frame=None):
        return self.b.model_id(frame or next(iter(self.b.frames)))

    def at_y(self, scale=1.0):
        """Content ``at`` height (blocks, base scale 1) that puts model y = ``feet`` on the ground."""
        return round((8 - self.feet) / 16 * scale, 4)

    # ------------------------------------------------------------------ transforms
    @contextmanager
    def lean(self, origin, ang, axis="x"):
        self.xf.append((axis, _q(ang), tuple(origin)))
        try:
            yield
        finally:
            self.xf.pop()

    def pt(self, p):
        """A point of the current transform context in model space (ground at 0)."""
        for axis, ang, o in reversed(self.xf):
            d = _rot(axis, ang, (p[0] - o[0], p[1] - o[1], p[2] - o[2]))
            p = (d[0] + o[0], d[1] + o[1], d[2] + o[2])
        return p

    # ------------------------------------------------------------------ boxes
    def obox(self, c, size, paint, axis="x", ang=0.0, name="", glow=0, faces=FACES, key=None):
        ang = _q(ang)
        c = tuple(c)
        turn, mixed = rot_matrix(axis, ang), False
        for t_axis, t_ang, o in reversed(self.xf):
            d = _rot(t_axis, t_ang, (c[0] - o[0], c[1] - o[1], c[2] - o[2]))
            c = (d[0] + o[0], d[1] + o[1], d[2] + o[2])
            if t_ang:
                turn = rot_matrix(t_axis, t_ang) @ turn
                if ang == 0 or axis == t_axis:
                    axis, ang = t_axis, ang + t_ang
                else:  # two axes: the full turn goes along for mob_finish.py
                    mixed = True
        k = math.floor((ang + 45) / 90)
        r = ang - 90 * k
        sx, sy, sz = size
        if k % 2:
            if axis == "x":
                sy, sz = sz, sy
            elif axis == "y":
                sx, sz = sz, sx
            else:
                sx, sy = sy, sx
        frm = (c[0] - sx / 2, c[1] - sy / 2 + self.feet, c[2] - sz / 2)
        to = (c[0] + sx / 2, c[1] + sy / 2 + self.feet, c[2] + sz / 2)
        rot = (axis, r, (c[0], c[1] + self.feet, c[2])) if r else None
        el = self.b.box(frm, to, paint, faces=faces, rot=rot, name=name, glow=glow,
                        key=key if key is not None else ((name + self.ksfx) if name else None))
        if mixed and el is not None:
            turn = turn @ rot_matrix(axis, -90 * k)  # the box above already took the whole quarter turns
            el["matrix"] = [round(float(v), 5) for v in np.asarray(turn).ravel()]
        return el

    def box(self, frm, to, paint, axis="x", ang=0.0, origin=None, name="", glow=0, faces=FACES, key=None):
        """Axis box frm..to, optionally turned ``ang`` about ``axis`` through ``origin`` (default its centre)."""
        c = tuple((frm[i] + to[i]) / 2 for i in range(3))
        size = tuple(abs(to[i] - frm[i]) for i in range(3))
        if ang and origin is not None:
            d = _rot(axis, _q(ang), (c[0] - origin[0], c[1] - origin[1], c[2] - origin[2]))
            c = (d[0] + origin[0], d[1] + origin[1], d[2] + origin[2])
        return self.obox(c, size, paint, axis, ang, name, glow, faces, key)

    def cube(self, c, size, paint, **kw):
        return self.obox(c, size, paint, **kw)

    def seg(self, p0, ang, length, w, d=None, paint=None, plane="yz", name="", glow=0, ext=0.0, key=None):
        """Limb segment from ``p0`` along ``ang`` (see module doc), cross-section w x d, returns the end point.
        ``ext`` lengthens the box at both ends (closes joints)."""
        ang = _q(ang)
        d = w if d is None else d
        a = math.radians(ang)
        if plane == "yz":
            v = (0.0, -math.cos(a), -math.sin(a))
            size, axis, rang = (w, length + 2 * ext, d), "x", ang
        elif plane == "xy":
            v = (math.sin(a), -math.cos(a), 0.0)
            size, axis, rang = (length + 2 * ext, w, d), "z", ang - 90
        else:  # xz
            v = (math.sin(a), 0.0, -math.cos(a))
            size, axis, rang = (w, d, length + 2 * ext), "y", -ang
        c = tuple(p0[i] + v[i] * length / 2 for i in range(3))
        self.obox(c, size, paint, axis, rang, name, glow, key=key)
        return tuple(p0[i] + v[i] * length for i in range(3))

    def sym(self, fn):
        """Calls fn(side, mx) for both sides: side -1 = left (-x), +1 = right; mx(x) mirrors an x about 8."""
        for s in (-1, 1):
            fn(s, (lambda x, s=s: x if s > 0 else 16 - x))


def mirror_x(x):
    return 16 - x


# ============================================================================================ painters
def H(x, y, k=0):
    """Deterministic small hash for structured variation (patterned, not noise)."""
    v = (x * 374761393 + y * 668265263 + k * 2246822519) & 0xFFFFFFFF
    v = (v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF
    return (v ^ (v >> 16)) & 0xFFFF


def mat(r, *ov, top=None, bottom=None, low=True, rim=True):
    """Shaded material. r = refs dark -> light (3-5). Up face = lightest, down = darkest; side faces: lit top row,
    base tone, the lower third one step darker (tall faces), a contact-shadow bottom row. Overlays (first hit wins)
    are f(face, x, y, w, h) -> ref | None."""
    n = len(r)
    lit = top or r[-1]
    base = r[-2] if n >= 2 else r[0]
    mid_ = r[-3] if n >= 3 else r[0]
    dark = bottom or r[0]

    def f(face, x, y, w, h):
        for o in ov:
            v = o(face, x, y, w, h)
            if v:
                return v
        if face == "up":
            return lit
        if face == "down":
            return dark
        if rim and h >= 3 and y == 0:
            return lit
        if h >= 3 and y == h - 1:
            return r[1] if n >= 4 else dark
        if low and h >= 6 and y >= h - max(2, h // 3):
            return mid_
        return base
    return f


def flat(ref):
    return lambda face, x, y, w, h: ref


def lit_flat(dark, light):
    """Two-tone small part: lit up/north-west faces, dark others."""
    return lambda face, x, y, w, h: light if face in ("up", "north", "west") or y == 0 else dark


def on(faces, fn):
    """Restricts an overlay to some faces."""
    fs = set([faces] if isinstance(faces, str) else faces)
    return lambda face, x, y, w, h: fn(x, y, w, h) if face in fs else None


def streaks(ref, every=3, faces=SIDES, phase=0, start=1, k=0):
    """Hanging fur / fibre streaks: every ``every`` columns a streak of varying length from ``start``."""
    fs = set(faces)

    def o(face, x, y, w, h):
        if face not in fs or (x + phase) % every:
            return None
        ln = 2 + H(x, k, 7) % max(2, h - start)
        return ref if start <= y < start + ln else None
    return o


def tips(ref, every=2, faces=SIDES, rows=1, phase=0):
    """Ragged bottom edge (fur tips, frayed cloth): alternate columns darker/lighter in the last rows."""
    fs = set(faces)

    def o(face, x, y, w, h):
        if face in fs and y >= h - rows and (x + phase) % every == 0:
            return ref
        return None
    return o


def hbands(ref, every, offset=0, faces=SIDES, width=1):
    fs = set(faces)
    return lambda face, x, y, w, h: ref if face in fs and (y + offset) % every < width else None


def vbands(ref, every, offset=0, faces=SIDES, width=1):
    fs = set(faces)
    return lambda face, x, y, w, h: ref if face in fs and (x + offset) % every < width else None


def wraps(ref, every=4, faces=SIDES, slope=1, offset=0):
    """Diagonal wrap lines (bandage / cloth windings)."""
    fs = set(faces)
    return lambda face, x, y, w, h: ref if face in fs and (x * slope + y + offset) % every == 0 else None


def border(ref, faces=SIDES, sides="tblr"):
    fs = set(faces)

    def o(face, x, y, w, h):
        if face not in fs:
            return None
        if ("t" in sides and y == 0) or ("b" in sides and y == h - 1) or ("l" in sides and x == 0) or \
                ("r" in sides and x == w - 1):
            return ref
        return None
    return o


def spots(ref, density=9, faces=FACES, k=0, size=1):
    """Patterned spots (coat markings, rime flecks): a fixed lattice jittered by the hash."""
    fs = set(faces)

    def o(face, x, y, w, h):
        if face not in fs:
            return None
        cx, cy = x // 3, y // 3
        hv = H(cx, cy, k + FACE_K[face])
        if hv % density:
            return None
        px, py = cx * 3 + hv % 3, cy * 3 + (hv >> 3) % 3
        return ref if (px <= x < px + size and py <= y < py + size) else None
    return o


def rime(ref, faces=SIDES, rows=1):
    """Frost / snow cap: the top rows of side faces (the up face is painted by the caller's lit tone)."""
    fs = set(faces)

    def o(face, x, y, w, h):
        if face in fs and y < rows + (1 if (H(x, 3) % 3 == 0 and rows) else 0):
            return ref
        return None
    return o


def decal(rows, key, face="north", top=0, left=None, flip_on=None):
    """Pixel-art decal on one face. rows: strings, '.' = transparent; key: char -> ref. ``left`` None = centred.
    ``flip_on``: another face that gets the decal mirrored (e.g. south)."""
    hgt = len(rows)
    wid = max(len(r) for r in rows)

    def o(f, x, y, w, h):
        if f != face and f != flip_on:
            return None
        lx = (w - wid) // 2 if left is None else (left if left >= 0 else w - wid + left + 1)
        ty = top if top >= 0 else h - hgt + top + 1
        xx, yy = x - lx, y - ty
        if f == flip_on:
            xx = wid - 1 - xx
        if 0 <= yy < hgt and 0 <= xx < len(rows[yy]):
            ch = rows[yy][xx]
            if ch != "." and ch != " ":
                return key[ch]
        return None
    return o


def faces_only(paint, faces):
    """Paint only some faces (others transparent: an open-backed panel)."""
    fs = set(faces)
    return lambda face, x, y, w, h: paint(face, x, y, w, h) if face in fs else None


def ramp(name, *idx):
    return [f"{name}.{i}" for i in idx]


def alpha(refs, a):
    return [f"{r}@{a}" for r in refs]


# ============================================================================================ output
def write(rigs, decl, header):
    mb.write_bodies([r.b for r in rigs], decl, header)


def sheet(rigs, out, scale=6, size=(230, 230)):
    return mb.body_sheet([r.b for r in rigs], out, scale=scale, size=size)


def count(r):
    return {f: len(els) for f, els in r.b.frames.items()}


# ============================================================================================ limbs
def chain(rig, p0, segs, plane="yz", name="limb", ground=None, joints=None):
    """A jointed limb: segs = [(angle, length, w, d, paint)], the last length may be None = reach ``ground``
    (model y) along its angle. joints: paint for a small knuckle cube at each inner joint (closes the bend).
    Returns the end point."""
    p = p0
    for i, (ang, ln, w, d, paint) in enumerate(segs):
        if ln is None:
            a = math.radians(_q(ang))
            ca = math.cos(a) if plane in ("yz", "xy") else 1.0
            ln = max(0.5, (p[1] - (ground or 0.0)) / max(0.2, ca))
        q = rig.seg(p, ang, ln, w, d, paint, plane=plane, name=f"{name}{i}", ext=0.25)
        if joints is not None and i < len(segs) - 1:
            j = min(w, d if d else w) * 0.55 + 0.2
            rig.obox(q, (j * 2, j * 2, j * 2), joints, name=f"{name}{i}j")
        p = q
    return p


# ============================================================================================ content
MOBS_DIR = HERE.parents[2] / "plugin" / "src" / "main" / "resources" / "content" / "mobs"


def body_lines(rig, opts):
    """``body:`` block lines for a rig. opts: shadow, plate_lift, bob, death, pitch, vanilla_horns, scale,
    walk (frame names), attack (frame name), extra (list of flow-style part strings)."""
    sc = opts.get("scale", 1)
    walk = opts.get("walk", ["a", "b"])
    atk = opts.get("attack", "atk")
    lines = ["  body:", "    hide_base: true", f"    shadow: {opts.get('shadow', 0.45)}"]
    for key in ("plate_lift", "bob", "death", "pitch", "vanilla_horns"):
        if key in opts:
            v = opts[key]
            v = str(v).lower() if isinstance(v, bool) else v
            lines.append(f"    {key}: {v}")
    lines.append("    parts:")
    ws = ", ".join(rig.mid(f) for f in walk)
    y = opts.get("y", rig.at_y(sc))
    part = f"      - {{model: {rig.mid()}, at: [0, {y}, {opts.get('z', 0)}], scale: {sc}, walk: [{ws}]"
    if atk:
        part += f", attack: {rig.mid(atk)}"
    lines.append(part + "}")
    for e in opts.get("extra", []):
        lines.append(f"      - {e}")
    lines += opts.get("tail", [])          # extra body keys after the parts (ambient, fx), already indented
    return lines


def apply_content(builds):
    """Rewrites the ``body:`` section of each built mob in the content yml that defines it."""
    import re
    todo = {r.mob: (r, o) for r, o in builds}
    for path in sorted(MOBS_DIR.glob("*.yml")):
        lines = path.read_text(encoding="utf-8").split("\n")
        out, i, changed = [], 0, False
        while i < len(lines):
            m = re.match(r"^([a-z0-9_]+):\s*$", lines[i])
            if not m or m.group(1) not in todo:
                out.append(lines[i])
                i += 1
                continue
            mob = m.group(1)
            j = i + 1
            while j < len(lines) and not re.match(r"^[a-z0-9_]+:\s*$", lines[j]):
                j += 1
            block = lines[i + 1:j]
            new, b = [], 0
            replaced = False
            while b < len(block):
                if re.match(r"^  body:\s*$", block[b]):
                    b += 1
                    while b < len(block) and (not block[b].strip() or block[b].startswith("   ")
                                              or block[b].lstrip().startswith("#") and block[b].startswith("    ")):
                        if not block[b].strip():
                            break
                        b += 1
                    new += body_lines(*todo[mob])
                    replaced = True
                    continue
                new.append(block[b])
                b += 1
            if not replaced:
                # insert before trailing blank lines
                t = len(new)
                while t > 0 and not new[t - 1].strip():
                    t -= 1
                new = new[:t] + body_lines(*todo[mob]) + new[t:]
            out.append(lines[i])
            out += new
            changed = True
            todo.pop(mob)
            i = j
        if changed:
            path.write_text("\n".join(out), encoding="utf-8")
    if todo:
        raise SystemExit(f"content: mobs not found: {sorted(todo)}")


# ============================================================================================ bipeds
BIPED = {
    "foot": (2.5, 1.25, 3.75), "shin": 6.0, "shin_w": 2.5, "thigh": 6.0, "thigh_w": 3.0, "leg_gap": 2.0,
    "pelvis": (7.0, 2.5, 4.5), "torso": (8.0, 8.0, 4.5), "waist": 6.5, "shoulder_in": 0.25,
    "upper": 5.5, "upper_w": 2.5, "fore": 5.0, "fore_w": 2.25, "hand": (2.25, 2.5, 2.25),
    "neck": 1.25, "neck_w": 3.0,
}


def biped(r, S, pose, P, head=None, under=None, over=None, arms=True):
    """Generic upright body, written with the ground at y = 0.

    S: skeleton dims (BIPED keys). pose: leg_l / leg_r = (thigh angle, shin angle) yz-plane (+ forward), arm_l /
    arm_r = (upper angle, fore angle) yz-plane or ("xy", upper, fore) sideways (+ = outward), lean (torso pitch, +
    = back), head = (pitch, yaw). The hip height follows the legs so the lower foot stands on the ground (bent legs
    lower the body). P: paints thigh, shin, foot, pelvis, waist, torso, upper, fore, hand, neck. Hooks get the point
    dict: head(r, pts) draws the head (centre of the neck top in pts["neck"], already inside the head turn),
    under(r, pts) inside the torso lean before the torso (belts, skirts), over(r, pts) after everything.
    Returns pts: hip, chest (torso centre), neck, sh_l / sh_r, hand_l / hand_r (fist centres), foot_l / foot_r."""
    S = dict(BIPED, **S)
    fw, fh, fl = S["foot"]

    def drop(t, s):
        return S["thigh"] * math.cos(math.radians(_q(t))) + S["shin"] * math.cos(math.radians(_q(s)))
    ll, lr = pose.get("leg_l", (0, 0)), pose.get("leg_r", (0, 0))
    hip_y = max(drop(*ll), drop(*lr)) + fh * 0.85
    hz = 8 + S.get("hip_z", 0.0)
    pts = {"hip": (8, hip_y, hz)}
    # legs
    for side, (t, s) in ((-1, ll), (1, lr)):
        if S.get("no_legs"):
            break
        hx = 8 + side * S["leg_gap"]
        knee = r.seg((hx, hip_y, hz), t, S["thigh"], S["thigh_w"], S.get("thigh_d", S["thigh_w"]), P["thigh"],
                     name=f"thigh{side}", ext=0.3)
        r.obox(knee, (S["shin_w"] + 0.4, 1.4, S["shin_w"] + 0.4), P.get("knee", P["shin"]), name=f"knee{side}")
        ank = r.seg(knee, s, S["shin"], S["shin_w"], S.get("shin_d", S["shin_w"]), P["shin"], name=f"shin{side}",
                    ext=0.2)
        fy = max(fh / 2, ank[1] - fh * 0.35)
        r.obox((ank[0], fy, ank[2] - fl * 0.25), (fw, fh, fl), P["foot"], name=f"foot{side}")
        pts["foot_l" if side < 0 else "foot_r"] = (ank[0], fy, ank[2])
    pw, ph, pd = S["pelvis"]
    tw, th, td = S["torso"]
    lean = pose.get("lean", 0.0)
    with r.lean((8, hip_y, hz), lean):
        top = hip_y + ph * 0.5
        pts["pelvis"] = r.pt((8, hip_y, hz))
        pts["chest"] = r.pt((8, top + th * 0.5, hz))
        pts["waist_y"] = top
        pts["torso_top"] = top + th
        if under:
            under(r, pts)
        r.box((8 - pw / 2, hip_y - ph * 0.5, hz - pd / 2), (8 + pw / 2, top, hz + pd / 2), P["pelvis"], name="pelvis")
        wy = top + th * 0.45
        r.box((8 - S["waist"] / 2, top - 0.25, hz - td / 2 + 0.25), (8 + S["waist"] / 2, wy, hz + td / 2 - 0.25),
              P.get("waist", P["torso"]), name="waist")
        r.box((8 - tw / 2, wy - 0.25, hz - td / 2), (8 + tw / 2, top + th, hz + td / 2), P["torso"], name="torso")
        sy = top + th - 1.25
        si = S["shoulder_in"]
        sh = [r.pt((8 - tw / 2 - S["upper_w"] / 2 + si, sy, hz)), r.pt((8 + tw / 2 + S["upper_w"] / 2 - si, sy, hz))]
        pts["sh_l"], pts["sh_r"] = sh
        neck0 = (8, top + th - 0.25, hz + S.get("neck_z", 0.0))
        pts["neck_base"] = r.pt(neck0)
        hp, hyaw = pose.get("head", (0, 0)) if isinstance(pose.get("head", (0, 0)), tuple) else (pose["head"], 0)
        nk = r.seg(neck0, 180 + S.get("neck_ang", 0), S["neck"] + 0.75, S["neck_w"], S["neck_w"], P["neck"],
                   name="neck")
        pts["neck_local"] = nk
        if head:
            with r.lean(nk, hp):
                with r.lean(nk, hyaw, "y"):
                    pts["neck"] = r.pt(nk)
                    head(r, dict(pts, neck=nk))
    # arms (world angles, from the leaned shoulders)
    if arms:
        for side, key in ((-1, "arm_l"), (1, "arm_r")):
            a = pose.get(key, (0, 0))
            shp = pts["sh_l" if side < 0 else "sh_r"]
            r.obox(shp, (S["upper_w"] + 0.6, S["upper_w"] + 0.4, S["upper_w"] + 0.6), P.get("shoulder", P["upper"]),
                   name=f"shoulder{side}")
            if a[0] == "xy":
                _, ua, fa = a
                el = r.seg(shp, ua * side, S["upper"], S["upper_w"], S["upper_w"], P["upper"], plane="xy",
                           name=f"upper{side}", ext=0.25)
                hd = r.seg(el, fa * side, S["fore"], S["fore_w"], S["fore_w"], P["fore"], plane="xy",
                           name=f"fore{side}", ext=0.25)
                hv = (math.sin(math.radians(fa * side)), -math.cos(math.radians(fa * side)), 0)
            else:
                ua, fa = a
                el = r.seg(shp, ua, S["upper"], S["upper_w"], S["upper_w"], P["upper"], name=f"upper{side}", ext=0.25)
                hd = r.seg(el, fa, S["fore"], S["fore_w"], S["fore_w"], P["fore"], name=f"fore{side}", ext=0.25)
                hv = (0, -math.cos(math.radians(_q(fa))), -math.sin(math.radians(_q(fa))))
            hw, hh, hdp = S["hand"]
            hc = tuple(hd[i] + hv[i] * hh * 0.45 for i in range(3))
            if a[0] == "xy":
                r.obox(hc, (hw, hh, hdp), P["hand"], axis="z", ang=fa * side, name=f"hand{side}")
            else:
                r.obox(hc, (hw, hh, hdp), P["hand"], axis="x", ang=fa, name=f"hand{side}")
            pts["hand_l" if side < 0 else "hand_r"] = hc
            pts["elbow_l" if side < 0 else "elbow_r"] = el
            pts["dir_l" if side < 0 else "dir_r"] = hv
    if over:
        over(r, pts)
    return pts
