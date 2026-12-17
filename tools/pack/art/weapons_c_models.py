#!/usr/bin/env python3
"""Weapons batch C - 3D legendaries of the lasher (whip, chain sickle) and dancer (war fan, twin fans),
plus the two dancer FX display models (Blockbench Java models + palette-indexed atlases).

    python3 tools/pack/art/weapons_c_models.py            # write models + atlases + previews
    python3 tools/pack/art/weapons_c_models.py --preview  # previews only
    python3 tools/pack/art/weapons_c_models.py dune_thunder ...   # only these

Outputs
    resourcepack/models/weapon_c/<id>.json             Blockbench JSON (elements, display, 16 px/block)
    resourcepack/sprites/item/weapon_c/3d/<id>.yml      texture atlas (palette keys)
    resourcepack/build/previews/weapons_c/3d_<id>.png   profile / back / 3-4 / edge / top views, x6

Build rules shared with batch B (weapons_b_models.py): grip on x = z = 8 around y = 0..8, the weapon
drawn in the model YZ plane, because the hand transforms (rotation y = 90) turn +X into the view
direction and +Z across it, so the YZ plane is what the camera sees in first and third person.

Element rotations are single-axis and within +-45 degrees (vanilla model rule). Curves are therefore
built from segment chains: a segment whose direction lies within 45 degrees of vertical is a Y-long
box tilted about X, any other direction a Z-long box tilted about X - together they reach every
direction in the plane. Fan leaves are rigid slats stacked like a real folding fan (each slat a
quarter texel further along X than the last); each slat face samples one painting of the whole leaf
(``leaf`` functions below, world coordinates), so pleats, rims and pictures run across the slats.
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from wb_common import ROOT, SPRITES, load_palette  # noqa: E402
from wb_model import Model, render  # noqa: E402

MODEL_DIR = ROOT / "resourcepack" / "models" / "weapon_c"
FX_DIR = ROOT / "resourcepack" / "models" / "fx"
TEX_DIR = "item/weapon_c/3d"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "weapons_c"


# ---------------------------------------------------------------------------- painters
def solid(ref):
    return lambda w, h: [[ref] * w for _ in range(h)]


def bands(rows):
    return lambda w, h: [[rows[min(y, len(rows) - 1)]] * w for y in range(h)]


def wrap(light, dark):
    return lambda w, h: [[dark if y % 3 == 2 else light for _ in range(w)] for y in range(h)]


def all_faces(fn):
    return {d: fn for d in ("north", "east", "south", "west", "up", "down")}


def sides(fn, up=None, down=None):
    d = {k: fn for k in ("north", "east", "south", "west")}
    if up:
        d["up"] = up
    if down:
        d["down"] = down
    return d


def ring_grid(w, h, ref, hole="."):
    """Hollow rectangle (a chain link seen side-on)."""
    return [[ref if (x in (0, w - 1) or y in (0, h - 1)) else None for x in range(w)] for y in range(h)]


# ---------------------------------------------------------------------------- plane sampling
def _rot_yz(y, z, ang, oy, oz):
    """Rotate the point (y, z) about the X axis by ang degrees around (oy, oz) - same sense as Minecraft."""
    a = math.radians(ang)
    c, s = math.cos(a), math.sin(a)
    dy, dz = y - oy, z - oz
    return oy + c * dy - s * dz, oz + s * dy + c * dz


def plane_face(box, face, fn):
    """Callable for an east/west face: every texel is painted by fn(z, y) in world (model) coordinates,
    after the box's own X rotation. fn returns a palette ref or None (transparent)."""
    def f(w, h):
        (x0, y0, z0), (x1, y1, z1) = box.frm, box.to
        out = []
        for r in range(h):
            row = []
            y = y1 - (r + 0.5) * (y1 - y0) / h
            for c in range(w):
                z = (z1 - (c + 0.5) * (z1 - z0) / w) if face == "east" else (z0 + (c + 0.5) * (z1 - z0) / w)
                if box.rot:
                    axis, ang, (_, oy, oz) = box.rot
                    wy, wz = _rot_yz(y, z, ang, oy, oz)
                else:
                    wy, wz = y, z
                row.append(fn(wz, wy))
            out.append(row)
        return out
    return f


def plane(m, x0, x1, z0, y0, z1, y1, fn, name, emission=0, edge=None):
    """Flat painted plate in the YZ plane (both broad faces painted by fn, edges skipped unless edge)."""
    b = m.add((x0, y0, z0), (x1, y1, z1), None, name=name, emission=emission, shade=False)
    b.faces = {"east": plane_face(b, "east", fn), "west": plane_face(b, "west", fn)}
    if edge:
        b.faces.update({"up": solid(edge), "down": solid(edge), "north": solid(edge), "south": solid(edge)})
    return b


def seg_box(m, p0, p1, t, ramp=None, x=8.0, name="seg", over=0.35, faces=None, emission=0, xt=None):
    """Box joining p0 -> p1 (points as (z, y)) in the YZ plane, cross-section t (x thickness xt or t)."""
    (za, ya), (zb, yb) = p0, p1
    dz, dy = zb - za, yb - ya
    L = math.hypot(dz, dy) + 2 * over
    mz, my = (za + zb) / 2, (ya + yb) / 2
    phi = math.degrees(math.atan2(dz, dy))         # 0 = +Y, +90 = +Z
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
    ang = round(ang, 2)
    rot = ("x", ang, (x, round(my, 4), round(mz, 4))) if abs(ang) > 0.01 else None
    return m.add(frm, to, ramp, rot=rot, name=name, faces=faces or {}, emission=emission)


def catmull(pts, step=2.4):
    """Resample a Catmull-Rom curve through pts [(z, y)] at ~step spacing."""
    P = [pts[0]] + list(pts) + [pts[-1]]
    dense = []
    for i in range(1, len(P) - 2):
        p0, p1, p2, p3 = P[i - 1], P[i], P[i + 1], P[i + 2]
        for k in range(20):
            t = k / 20
            dense.append(tuple(0.5 * ((2 * p1[j]) + (-p0[j] + p2[j]) * t + (2 * p0[j] - 5 * p1[j] + 4 * p2[j] - p3[j]) * t * t
                                      + (-p0[j] + 3 * p1[j] - 3 * p2[j] + p3[j]) * t ** 3) for j in range(2)))
    dense.append(pts[-1])
    out = [dense[0]]
    acc = 0.0
    for a, b in zip(dense, dense[1:]):
        acc += math.dist(a, b)
        if acc >= step:
            out.append(b)
            acc = 0.0
    if math.dist(out[-1], pts[-1]) > 0.6:
        out.append(pts[-1])
    else:
        out[-1] = pts[-1]
    return out


def shift(m, dy):
    """Move the whole model along Y (keeps long weapons inside the -16..32 element bounds)."""
    for b in m.boxes:
        b.frm = (b.frm[0], b.frm[1] + dy, b.frm[2])
        b.to = (b.to[0], b.to[1] + dy, b.to[2])
        if b.rot:
            axis, ang, o = b.rot
            b.rot = (axis, ang, (o[0], o[1] + dy, o[2]))


def mirror_z(m, start=0):
    """Mirror boxes[start:] across z = 8 (flip which side of the hand a curve sweeps to)."""
    fmap = {"north": "south", "south": "north"}
    for b in m.boxes[start:]:
        b.frm, b.to = (b.frm[0], b.frm[1], 16 - b.to[2]), (b.to[0], b.to[1], 16 - b.frm[2])
        b.faces = {fmap.get(d, d): v for d, v in b.faces.items()}
        if b.rot:
            axis, ang, o = b.rot
            b.rot = (axis, -ang if axis == "x" else ang, (o[0], o[1], 16 - o[2]))


# ---------------------------------------------------------------------------- displays
# Calibrated in the 26.4 client (tools/client/scripts/weapons_c_legend.yml). The whips and the sickle
# chain reach ~40 texels like the batch B staffs, so the hand scales are small. GUI / item frame / shelf
# use the 16x16 icon (icon_contexts in weapons_c.yml); the gui/fixed entries here only matter for
# displays that ignore the icon (armor stands, mannequins in frames).
WHIP_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, 90, 20], "translation": [0, 4, 1.5], "scale": [0.6, 0.6, 0.6]},
    "thirdperson_lefthand": {"rotation": [0, -90, -20], "translation": [0, 4, 1.5], "scale": [0.6, 0.6, 0.6]},
    "firstperson_righthand": {"rotation": [0, 90, -15], "translation": [0, 2.5, 0], "scale": [0.36, 0.36, 0.36]},
    "firstperson_lefthand": {"rotation": [0, -90, 15], "translation": [0, 2.5, 0], "scale": [0.36, 0.36, 0.36]},
    "ground": {"rotation": [0, 0, 90], "translation": [0, 2, 0], "scale": [0.3, 0.3, 0.3]},
    "gui": {"rotation": [0, 90, -30], "translation": [0, 0, 0], "scale": [0.38, 0.38, 0.38]},
    "fixed": {"rotation": [0, 90, -30], "translation": [0, 0, 0], "scale": [0.55, 0.55, 0.55]},
    "head": {"rotation": [0, 90, 0], "translation": [0, 4, 0], "scale": [0.7, 0.7, 0.7]},
}
SICKLE_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, 90, 10], "translation": [0, 3, 1], "scale": [0.7, 0.7, 0.7]},
    "thirdperson_lefthand": {"rotation": [0, -90, -10], "translation": [0, 3, 1], "scale": [0.7, 0.7, 0.7]},
    "firstperson_righthand": {"rotation": [0, 90, -15], "translation": [0, 3, 0], "scale": [0.38, 0.38, 0.38]},
    "firstperson_lefthand": {"rotation": [0, -90, 15], "translation": [0, 3, 0], "scale": [0.38, 0.38, 0.38]},
    "ground": {"rotation": [0, 0, 90], "translation": [0, 2, 0], "scale": [0.32, 0.32, 0.32]},
    "gui": {"rotation": [0, 90, -30], "translation": [0, 0, 0], "scale": [0.45, 0.45, 0.45]},
    "fixed": {"rotation": [0, 90, -30], "translation": [0, 0, 0], "scale": [0.65, 0.65, 0.65]},
    "head": {"rotation": [0, 90, 0], "translation": [0, 4, 0], "scale": [0.8, 0.8, 0.8]},
}
# Fans: third person needs an extra 90 about Z (applied first, in model space) so the leaf stands up above
# the fist with its face to the front (seen in the client: [0, 90, 0] laid the leaf flat along the arm and
# [0, 90, -90] stood it upside down, below the hand).
FAN_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, 90, 90], "translation": [0, 2, 1], "scale": [0.45, 0.45, 0.45]},
    "thirdperson_lefthand": {"rotation": [0, -90, -90], "translation": [0, 2, 1], "scale": [0.45, 0.45, 0.45]},
    "firstperson_righthand": {"rotation": [0, 90, -10], "translation": [0, 3, 0], "scale": [0.3, 0.3, 0.3]},
    "firstperson_lefthand": {"rotation": [0, -90, 10], "translation": [0, 3, 0], "scale": [0.3, 0.3, 0.3]},
    "ground": {"rotation": [0, 0, 90], "translation": [0, 2, 0], "scale": [0.3, 0.3, 0.3]},
    "gui": {"rotation": [0, 90, 0], "translation": [0, -1, 0], "scale": [0.5, 0.5, 0.5]},
    "fixed": {"rotation": [0, 90, 0], "translation": [0, -1, 0], "scale": [0.7, 0.7, 0.7]},
    "head": {"rotation": [0, 90, 0], "translation": [0, 4, 0], "scale": [0.8, 0.8, 0.8]},
}
# FX: shown by ItemDisplay entities (FxPlayer, FIXED transform); the model is centred on (8, 8, 8).
FX_DISPLAY = {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
              "gui": {"rotation": [30, 45, 0], "translation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]},
              "ground": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]}}


# ---------------------------------------------------------------------------- whip parts
def whip_handle(m, metal, grip, pommel, y0=-2, y1=9):
    m.add((7, y0, 7), (9, y1, 9), None, faces=sides(wrap(*grip), up=solid(grip[0]), down=solid(grip[1])), name="grip")
    m.add((6.5, y1, 6.5), (9.5, y1 + 1.5, 9.5), metal, name="collar")
    m.add((7.25, y1 + 1.5, 7.25), (8.75, y1 + 2.5, 8.75), metal, name="collar_neck")
    m.add((6.5, y0 - 1.5, 6.5), (9.5, y0, 9.5), pommel, name="pommel")
    m.add((7.25, y0 - 2.5, 7.25), (8.75, y0 - 1.5, 8.75), pommel, name="pommel_knob")
    return y1 + 2.5


def lash(m, pts, t0, t1, ramp, name="lash", ring_every=0, ring_ramp=None, joint=None, joint_emission=0):
    """Thong along the resampled path, tapering t0 -> t1. Optional rings / glowing joints every n segments."""
    n = len(pts) - 1
    for i in range(n):
        t = t0 + (t1 - t0) * i / max(1, n - 1)
        seg_box(m, pts[i], pts[i + 1], t, ramp, name=f"{name}_{i}")
        if ring_every and i % ring_every == ring_every - 1 and i < n - 1:
            a, b = pts[i], pts[i + 1]
            mid = ((a[0] + b[0]) / 2, (a[1] + b[1]) / 2)
            d = (b[0] - a[0], b[1] - a[1])
            L = math.hypot(*d)
            u = (d[0] / L * 0.4, d[1] / L * 0.4)
            seg_box(m, (mid[0] - u[0], mid[1] - u[1]), (mid[0] + u[0], mid[1] + u[1]), t + 0.6, ring_ramp, name=f"{name}_ring_{i}",
                    over=0)
        if joint and 0 < i < n:
            a = pts[i]
            s = t + 0.3
            m.add((8 - s / 2, a[1] - s / 2, a[0] - s / 2), (8 + s / 2, a[1] + s / 2, a[0] + s / 2), None,
                  faces=all_faces(joint(i)), emission=joint_emission, name=f"{name}_joint_{i}")


WHIP_PATH = [(8, 11), (8.6, 15), (10.6, 18.6), (13.6, 21), (15.6, 23.8), (15.8, 26.8), (14.2, 29), (12.4, 30.2)]


def dune_thunder():
    m = Model("dune_thunder")
    brass = ["bronze.0", "bronze.1", "bronze.2", "bronze.3"]
    gold = ["gold.1", "gold.2", "gold.3", "gold.4", "gold.5"]
    sand = ["parch.1", "parch.2", "parch.3", "parch.4"]
    y = whip_handle(m, brass, ("parch.3", "parch.1"), brass)
    m.add((6.75, 3, 6.75), (9.25, 4, 9.25), gold, name="grip_band")
    pts = catmull([(8, y - 0.5)] + WHIP_PATH[1:], step=2.3)
    lash(m, pts, 1.25, 0.6, sand, ring_every=3, ring_ramp=gold)
    # three-strand cracker, a lightning-glass bead at each end
    tip = pts[-1]
    glass = {"north": solid("lightning.1"), "south": solid("lightning.1"), "east": bands(["lightning.2", "lightning.1"]),
             "west": bands(["lightning.2", "lightning.1"]), "up": solid("lightning.2"), "down": solid("lightning.0")}
    for k, (dz, dy) in enumerate(((-2.4, 1.6), (-3.0, -0.6), (-1.0, 2.8))):
        end = (tip[0] + dz, tip[1] + dy)
        seg_box(m, tip, end, 0.5, ["parch.2", "parch.3", "parch.4"], name=f"cracker_{k}", over=0.2)
        m.add((7.4, end[1] - 0.6, end[0] - 0.6), (8.6, end[1] + 0.6, end[0] + 0.6), None, faces=glass, emission=12,
              name=f"bead_{k}")
    shift(m, -3)
    m.display = WHIP_DISPLAY
    return m, "Dune Thunder - brass grip in sand leather, gold-ringed sand thong, three lightning-glass beads on the cracker."


def breaking_note():
    m = Model("breaking_note")
    white_gold = ["gold.2", "gold.4", "gold.5", "holy.2"]
    thong = ["parch.2", "parch.3", "parch.4", "parch.5"]
    bell = ["bronze.1", "bronze.2", "bronze.3", "gold.4"]
    y = whip_handle(m, white_gold, ("holy.1", "gold.4"), white_gold)
    m.add((6.75, 3, 6.75), (9.25, 4, 9.25), ["cyan.2", "cyan.3", "cyan.4"], name="grip_band", emission=10)
    pts = catmull([(8, y - 0.5)] + WHIP_PATH[1:], step=2.6)
    crack = lambda i: (lambda w, h: [["cyan.5" if (x + y + i) % 2 == 0 else "cyan.4" for x in range(w)] for y in range(h)])
    lash(m, pts, 1.2, 0.7, thong, joint=crack, joint_emission=15)
    # split bell lip: two short flared bronze prongs with a glowing seam between them
    tip = pts[-1]
    prev = pts[-2]
    d = (tip[0] - prev[0], tip[1] - prev[1])
    L = math.hypot(*d)
    u = (d[0] / L, d[1] / L)
    nrm = (-u[1], u[0])
    cup = (tip[0] + u[0] * 1.2, tip[1] + u[1] * 1.2)
    seg_box(m, tip, cup, 1.6, bell, name="lip_cup", over=0.1, xt=1.6)
    for k, side in enumerate((1, -1)):
        root = (cup[0] + nrm[0] * 0.5 * side, cup[1] + nrm[1] * 0.5 * side)
        end = (root[0] + u[0] * 1.5 + nrm[0] * 1.1 * side, root[1] + u[1] * 1.5 + nrm[1] * 1.1 * side)
        seg_box(m, root, end, 1.0, bell, name=f"lip_{k}", over=0.25, xt=2.0)
    seg_box(m, cup, (cup[0] + u[0] * 1.3, cup[1] + u[1] * 1.3), 0.5, None,
            name="lip_seam", over=0.1, xt=1.0, faces=all_faces(solid("cyan.5")), emission=15)
    shift(m, -3)
    m.display = WHIP_DISPLAY
    return m, "Breaking Note - white-gold grip, pale thong with a glowing cyan crack at every joint, split bell-lip tip."


def mire_reaper():
    m = Model("mire_reaper")
    soot = ["ash.0", "ash.1", "ash.2", "ash.3", "ash.4"]
    rust = ["rust.0", "rust.1", "rust.2", "rust.3"]
    wood = ["ash.1", "ash.2", "ash.3"]
    # handle (charred wood, leather wrap), iron butt ring for the chain
    m.add((7, -1, 7), (9, 13, 9), wood, name="handle")
    m.add((6.75, 1, 6.75), (9.25, 6, 9.25), None, faces=sides(wrap("leather.1", "leather.0"), up=solid("leather.1"),
                                                               down=solid("leather.0")), name="wrap")
    m.add((6.5, 12, 6.5), (9.5, 14.5, 9.5), soot, name="socket")
    m.add((6.75, -2, 6.75), (9.25, -1, 9.25), rust, name="butt_cap")
    # great sickle blade: flat crescent leaving the socket toward -Z and hooking down, soot steel with a
    # bright honed inner edge, rust bloom near the root and an ember-hot notch
    cz, cy, R1 = 8.4, 8.4, 9.8              # crescent: inside the outer circle, outside the inner one
    iz, iy, R0 = 11.2, 4.6, 10.6

    def blade(z, y):
        r_out = math.hypot(z - cz, y - cy)
        r_in = math.hypot(z - iz, y - iy)
        if z > 9.2 or r_out > R1 or r_in < R0:
            return None
        if z > 7.4 and y < 15.2:   # socket area
            return None
        edge = r_in - R0
        if edge < 0.8:
            return "physical.1"                       # honed inner edge
        if edge < 1.6:
            return "steel.3"
        if r_out > R1 - 0.9:
            return "steel.1"                          # dark back of the blade
        if z > 4.6 and y > 15.4:
            return "rust.2" if (int(z * 2) + int(y)) % 3 else "rust.3"
        if -1.0 < z < 0.6 and 10.0 < y < 12.0:
            return "fire.1"                           # ember-hot notch
        if (int(z) + int(y * 0.7)) % 4 == 0:
            return "ash.3"                            # soot smudge
        return "steel.2"
    plane(m, 7.6, 8.4, -2, 3, 9.5, 18.6, blade, "blade")
    # blade spine (thicker back edge) as a short segment chain along the outer arc
    spine = []
    for a in range(-20, 135, 22):
        rad = math.radians(a)
        spine.append((cz - math.sin(rad) * (R1 - 0.5), cy + math.cos(rad) * (R1 - 0.5)))
    spine = [p for p in spine if p[0] < 8.6 and p[1] > 4.5]
    for i in range(len(spine) - 1):
        seg_box(m, spine[i], spine[i + 1], 0.9, ["steel.0", "steel.1", "steel.2"], name=f"spine_{i}", over=0.3, xt=1.2)
    # chain hanging from the butt, links alternating plane, sagging toward -Z; small dead bell weight
    path = catmull([(8, -2.5), (7.6, -5.5), (6.4, -8.5), (4.8, -11.0)], step=1.6)
    for i in range(len(path) - 1):
        (za, ya), (zb, yb) = path[i], path[i + 1]
        if i % 2 == 0:
            b = seg_box(m, (za, ya), (zb, yb), 1.4, None, name=f"link_{i}", over=0.25, xt=0.5)
            b.faces = {"east": lambda w, h: ring_grid(w, h, "rust.2"), "west": lambda w, h: ring_grid(w, h, "rust.2"),
                       "north": solid("rust.1"), "south": solid("rust.1")}
        else:
            b = seg_box(m, (za, ya), (zb, yb), 0.5, None, name=f"link_{i}", over=0.25, xt=1.4)
            b.faces = {"north": lambda w, h: ring_grid(w, h, "rust.3"), "south": lambda w, h: ring_grid(w, h, "rust.3"),
                       "east": solid("rust.1"), "west": solid("rust.1")}
    ez, ey = path[-1]
    m.add((7.25, ey - 1, ez - 0.75), (8.75, ey, ez + 0.75), rust, name="weight_crown")
    m.add((6.75, ey - 3, ez - 1.25), (9.25, ey - 1, ez + 1.25), rust, name="weight_body")
    m.add((6.25, ey - 4, ez - 1.75), (9.75, ey - 3, ez + 1.75), soot, name="weight_lip")
    m.add((7.25, ey - 4.1, ez - 0.75), (8.75, ey - 3.9, ez + 0.75), None, faces={"down": solid("ink.0")}, name="weight_mouth")
    m.display = SICKLE_DISPLAY
    return m, "Mire Reaper - charred handle, great soot-steel sickle with honed edge and ember notch, rust chain ending in a dead bell."


# ---------------------------------------------------------------------------- fans
def fan(m, pivot, R, a0, a1, n, leaf, x0=7.0, dx=0.25, t=0.4, name="slat", emission=0, rin=0.0):
    """n rigid slats from angle a0 to a1 (degrees from +Y toward +Z) around pivot (z, y), stacked along X.
    leaf(i, r, phi, z, y) -> palette ref or None paints each slat in world coordinates."""
    pz, py = pivot
    step = (a1 - a0) / (n - 1)
    half = abs(step) / 2 + 1.2                    # small overlap so no gap shows between slats
    width = 2 * R * math.sin(math.radians(half)) + 0.6
    out = []
    for i in range(n):
        phi = a0 + step * i
        x = x0 + dx * i

        def fn(z, y, i=i, phi=phi):
            r = math.hypot(z - pz, y - py)
            p = math.degrees(math.atan2(z - pz, y - py))
            if r > R or abs(p - phi) > half or r < rin:
                return None
            return leaf(i, r, p, z, y)
        tip = (pz + math.sin(math.radians(phi)) * R, py + math.cos(math.radians(phi)) * R)
        b = seg_box(m, (pz, py), tip, width, None, x=x, name=f"{name}_{i}", over=0.0, xt=t, emission=emission)
        b.faces = {"east": plane_face(b, "east", fn), "west": plane_face(b, "west", fn)}
        b.shade = False      # painted leaf: keep the silk / lacquer colours true instead of the 0.6 side shade
        out.append(b)
    return out


def guard(m, pivot, R, phi, ramp, x, name, t=0.6, w=1.0):
    pz, py = pivot
    tip = (pz + math.sin(math.radians(phi)) * (R - 0.3), py + math.cos(math.radians(phi)) * (R - 0.3))
    return seg_box(m, (pz, py), tip, w, ramp, x=x, name=name, over=0.3, xt=t)


def fan_grip(m, ramp, wrap_cols, y0, y1, w=1.6, tassel=None, rivet=None, pivot_y=None):
    """Folded stick ends below the pivot = the grip; rivet through the pivot."""
    h = w / 2
    m.add((8 - 0.9, y0, 8 - h), (8 + 0.9, y1, 8 + h), None,
          faces=sides(wrap(*wrap_cols), up=solid(wrap_cols[0]), down=solid(wrap_cols[1])), name="grip")
    m.add((8 - 1.1, y0 - 1, 8 - h - 0.2), (8 + 1.1, y0, 8 + h + 0.2), ramp, name="grip_end")
    if rivet:
        py = pivot_y if pivot_y is not None else y1
        m.add((6.3, py - 0.7, 7.3), (10.2, py + 0.7, 8.7), rivet, name="rivet")


def pilgrims_breeze():
    m = Model("pilgrims_breeze")
    pivot = (8.0, 9.0)
    R, rin = 15.0, 6.0
    flowers = {(3, 12.5): "hp.3", (5, 11.6): "xp.3", (7, 13.2): "mythic.2", (9, 12.0): "lightning.1", (11, 13.0): "hp.3",
               (2, 10.4): "xp.2", (6, 9.4): "hp.2", (10, 9.8): "mythic.3", (12, 10.6): "xp.3", (8, 7.4): "lightning.1",
               (4, 8.0): "mythic.2"}

    def leaf(i, r, p, z, y):
        if r > R - 0.9:
            return "wood.3" if i % 2 else "wood.2"           # ash-wood rim cap
        if r < rin:
            # bare sticks under the silk: a 1-texel ash stick at the centre of the slat
            d = abs(math.sin(math.radians(p - (-80 + 160 / 12 * i)))) * r
            return ("wood.3" if i % 2 else "wood.2") if d < 0.7 else None
        for (fi, fr), col in flowers.items():
            if fi == i and abs(r - fr) < 0.7:
                return col
        return "parch.5" if i % 2 else "parch.4"                # cream silk, pleat light / shade
    fan(m, pivot, R, -80, 80, 13, leaf, x0=6.9, dx=0.2, name="slat")
    wood = ["wood.1", "wood.2", "wood.3"]
    guard(m, pivot, R, -80, wood, 6.5, "guard_back", t=0.5)
    guard(m, pivot, R, 80, wood, 6.9 + 0.2 * 12 + 0.45, "guard_front", t=0.5)
    fan_grip(m, wood, ("wood.3", "wood.1"), 1.5, 9.5, rivet=["xp.1", "xp.2", "xp.3"], pivot_y=9.0)
    # green ribbon tied at the pivot, two tails trailing below
    green = ["xp.0", "xp.1", "xp.2", "xp.3"]
    seg_box(m, (8.8, 8.6), (10.6, 4.2), 1.2, green, x=10.0, name="ribbon_tail_a", xt=0.4)
    seg_box(m, (10.6, 4.2), (11.0, 1.2), 1.0, green, x=10.0, name="ribbon_tail_a2", xt=0.4)
    seg_box(m, (7.4, 8.6), (6.4, 3.6), 1.2, green, x=10.0, name="ribbon_tail_b", xt=0.4)
    m.display = FAN_DISPLAY
    return m, "Pilgrim's Breeze - ash-wood sticks under cream wildflower silk, green ribbon tied at the pivot."


def last_dance():
    m = Model("last_dance")
    pivot = (8.0, 9.0)
    R, rin = 15.0, 4.5
    n, a0, a1 = 13, -80, 80
    step = (a1 - a0) / (n - 1)

    def belfry(z, y):
        """Gold bell-tower silhouette standing on the leaf (world coords, tower centred on z = 8)."""
        u = abs(z - 8)
        if 11.0 <= y < 12.0 and u <= 5.0:
            return "gold"                                  # roofline the tower stands on
        if 12.0 <= y <= 18.0 and u <= 2.0:
            if 14.6 <= y <= 17.0 and u <= 0.9:
                return "ink.0"                             # belfry arch
            return "gold"
        if 18.0 < y <= 21.2 and u <= 2.0 - (y - 18.0) * 0.6:
            return "gold"                                  # spire
        if 21.2 < y <= 22.6 and u <= 0.4:
            return "gold"                                  # finial
        return None

    def leaf(i, r, p, z, y):
        if r > R - 1.0:
            return "gold.4" if i % 2 else "gold.3"
        if R - 2.0 < r <= R - 1.6:
            return "gold.2"                                  # fine inner rim line
        if r < rin:
            d = abs(math.sin(math.radians(p - (a0 + step * i)))) * r
            return ("ink.4" if i % 2 else "ink.3") if d < 0.75 else None
        b = belfry(z, y)
        if b == "gold":
            return "gold.4" if y > 15 else "gold.3"
        if b:
            return b
        return "ink.4" if i % 2 else "ink.3"                    # black lacquer, pleat light / shade
    fan(m, pivot, R, a0, a1, n, leaf, x0=6.9, dx=0.2, name="slat")
    gold = ["gold.1", "gold.2", "gold.3", "gold.4", "gold.5"]
    guard(m, pivot, R, a0, gold, 6.5, "guard_back", t=0.5)
    guard(m, pivot, R, a1, gold, 6.9 + 0.2 * 12 + 0.45, "guard_front", t=0.5)
    fan_grip(m, gold, ("ink.4", "ink.2"), 1.5, 9.5, rivet=["mythic.0", "mythic.1", "mythic.2"], pivot_y=9.0)
    m.display = FAN_DISPLAY
    return m, "Last Dance - black lacquer war fan, gold ceremonial rim, a gold belfry silhouette across the open leaf."


def snowfall_duet():
    m = Model("snowfall_duet")
    # back fan: white silk swept to -Z ; front fan: pale sky silk swept to +Z, stacked in front of it along X.
    # Snowflake cut-outs: a lace row of holes on every slat plus a second row on alternate slats.
    def mk(light, shade, rimc, stick, rin, R):
        def leaf(i, r, p, z, y):
            if r > R - 0.9:
                return rimc
            if r < rin:
                return stick if i % 2 == 0 else None
            if abs(r - (R - 2.6)) < 0.5 or (i % 2 and abs(r - (R - 4.6)) < 0.5):
                return None
            return light if i % 2 else shade
        return leaf
    R = 11.5
    steel = ["steel.1", "steel.2", "steel.3"]
    bp, fp = (5.6, 9.0), (10.4, 8.4)
    fan(m, bp, R, -118, 2, 9, mk("parch.5", "parch.4", "frost.1", "steel.3", 3.5, R), x0=6.6, dx=0.15, name="back")
    guard(m, bp, R, -118, steel, 6.3, "back_guard_a", t=0.4)
    guard(m, bp, R, 2, steel, 6.6 + 0.15 * 8 + 0.35, "back_guard_b", t=0.4)
    fan(m, fp, R, -2, 118, 9, mk("frost.2", "frost.1", "parch.5", "steel.3", 3.5, R), x0=8.6, dx=0.15, name="front")
    guard(m, fp, R, -2, steel, 8.3, "front_guard_a", t=0.4)
    guard(m, fp, R, 118, steel, 8.6 + 0.15 * 8 + 0.35, "front_guard_b", t=0.4)
    # the two grips held together in one hand, crossed at the cord
    seg_box(m, (bp[0], bp[1] + 0.4), (7.6, 1.0), 1.4, None, x=7.2, name="grip_back", xt=1.4,
            faces=sides(wrap("parch.4", "parch.2"), up=solid("parch.4"), down=solid("parch.2")))
    seg_box(m, (fp[0], fp[1] + 0.4), (8.4, 1.0), 1.4, None, x=8.8, name="grip_front", xt=1.4,
            faces=sides(wrap("frost.1", "frost.0"), up=solid("frost.1"), down=solid("frost.0")))
    m.add((6.0, 2.4, 6.6), (10.0, 3.4, 9.4), ["frost.0", "frost.1", "frost.2"], name="cord")
    m.add((6.0, bp[1] - 0.6, bp[0] - 0.6), (7.4, bp[1] + 0.6, bp[0] + 0.6), steel, name="rivet_back")
    m.add((8.6, fp[1] - 0.6, fp[0] - 0.6), (10.4, fp[1] + 0.6, fp[0] + 0.6), steel, name="rivet_front")
    m.display = FAN_DISPLAY
    return m, "Snowfall Duet - a pair of open dancing fans, white and pale sky silk with lace rows of cut-outs, grips crossed and bound."


# ---------------------------------------------------------------------------- FX
def fx_twin_fan():
    """Thrown twin fan: one fully open fan lying flat (XZ plane) around the model centre; FxPlayer spins it
    about Y, so it reads as a spinning disc of pleats from any angle. Built in YZ and rotated flat by the
    display? No - display FIXED is identity, so the leaf is authored horizontal directly: slats are X-long
    boxes in the XZ plane (rotation about Y)."""
    m = Model("fx_twin_fan")
    R = 7.5
    n = 12
    for i in range(n):
        phi = -150 + 300 / (n - 1) * i                  # 300 degree spread: a nearly closed disc
        rad = math.radians(phi)
        # slat along direction (sin phi, cos phi) in (x, z), as an X-long or Z-long box rotated about Y
        dx_, dz_ = math.sin(rad), math.cos(rad)
        L = R
        mx, mz = 8 + dx_ * L / 2, 8 + dz_ * L / 2
        a = math.degrees(math.atan2(dx_, dz_))
        while a > 90:
            a -= 180
        while a <= -90:
            a += 180
        y = 7.8 + 0.06 * i
        w = 2 * R * math.sin(math.radians(300 / (n - 1) / 2 + 2)) + 0.4
        if abs(a) <= 45:
            frm, to, ang = (mx - w / 2, y, mz - L / 2), (mx + w / 2, y + 0.4, mz + L / 2), a
        else:
            ang = a - 90 if a > 0 else a + 90
            frm, to = (mx - L / 2, y, mz - w / 2), (mx + L / 2, y + 0.4, mz + w / 2)
        light = "frost.2" if i % 2 else "parch.5"

        def up(wd, ht, i=i, b=None):
            return [[None] * wd for _ in range(ht)]
        b = m.add(frm, to, None, rot=("y", round(ang, 2), (round(mx, 4), y, round(mz, 4))), name=f"slat_{i}", emission=8)
        b.faces = {"up": _flat_face(b, "up", phi, R, light), "down": _flat_face(b, "down", phi, R, light)}
    m.add((7.2, 7.4, 7.2), (8.8, 9.0, 8.8), ["steel.2", "steel.3"], name="rivet", emission=8)
    # tilted 35 degrees (display, applied before the entity's Y spin): a flat disc at eye height would be
    # edge-on to the thrower; tilted it precesses as it spins and always shows some of its face
    m.display = dict(FX_DISPLAY, fixed={"rotation": [35, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]})
    return m, "fx/twin_fan - a thrown dancing fan, open flat, spun about Y by the FX display."


def _flat_face(box, face, phi, R, light):
    """Up/down face of a flat slat: paint the wedge (texels within the slat's angle) in world XZ."""
    def f(w, h):
        (x0, _, z0), (x1, _, z1) = box.frm, box.to
        axis, ang, (ox, _, oz) = box.rot
        a = math.radians(ang)
        c, s = math.cos(a), math.sin(a)
        out = []
        for r_ in range(h):
            z = (z0 + (r_ + 0.5) * (z1 - z0) / h) if face == "up" else (z1 - (r_ + 0.5) * (z1 - z0) / h)
            row = []
            for c_ in range(w):
                x = x0 + (c_ + 0.5) * (x1 - x0) / w
                dx, dz = x - ox, z - oz
                wx, wz = ox + c * dx + s * dz, oz - s * dx + c * dz
                rr = math.hypot(wx - 8, wz - 8)
                p = math.degrees(math.atan2(wx - 8, wz - 8))
                dp = (p - phi + 540) % 360 - 180
                if rr > R or abs(dp) > 300 / 11 / 2 + 2 or rr < 1.0:
                    row.append(None)
                elif rr > R - 1.0:
                    row.append("frost.1")
                else:
                    row.append(light)
            out.append(row)
        return out
    return f


def fx_tornado():
    """Wind funnel ~24 texels tall: stacked square rings, each turned a little further about Y and wider
    toward the top, alternating white and pale sky, with gaps that read as streaks when it spins."""
    m = Model("fx_tornado")
    rings = 11
    for i in range(rings):
        y = -4 + i * 2.2
        half = 1.2 + i * 0.55
        ang = (i * 22.5) % 90 - 45 if i else 0
        col = ["frost.1", "frost.2"] if i % 2 else ["physical.1", "physical.2", "frost.2"]
        t = 0.6
        o = (8, y + 0.6, 8)
        rot = ("y", ang, o) if ang else None
        # four walls; one wall left out every third ring for a ragged, spiralling read
        walls = [((8 - half, y, 8 - half), (8 + half, y + 1.2, 8 - half + t)),
                 ((8 - half, y, 8 + half - t), (8 + half, y + 1.2, 8 + half)),
                 ((8 - half, y, 8 - half + t), (8 - half + t, y + 1.2, 8 + half - t)),
                 ((8 + half - t, y, 8 - half + t), (8 + half, y + 1.2, 8 + half - t))]
        for k, (frm, to) in enumerate(walls):
            if (i + k) % 4 == 3:
                continue
            m.add(frm, to, col, rot=rot, name=f"ring_{i}_{k}", emission=10)
    m.display = FX_DISPLAY
    return m, "fx/tornado - a white and pale-sky wind funnel, about 1.5 blocks tall."


# The six legendaries are rebuilt with the hero kit in band_c.py (band_weapons.py -> models/weapon3d/); the
# functions below are kept for reference only and no longer written. Only the FX models are generated here.
MODELS_OLD = {"dune_thunder": dune_thunder, "breaking_note": breaking_note, "mire_reaper": mire_reaper,
          "pilgrims_breeze": pilgrims_breeze, "snowfall_duet": snowfall_duet, "last_dance": last_dance}
MODELS: dict = {}
FX = {"twin_fan": fx_twin_fan, "tornado": fx_tornado}


def write(m, path, tex_ref):
    data = m.to_json(tex_ref)
    data["credit"] = "RESONA - authored with tools/pack/art/weapons_c_models.py"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def preview(m, pal, out, views):
    from PIL import Image
    imgs = [render(m, pal, v) for v in views]
    W = sum(v.width for v in imgs) + m.image.width * 6 + 40
    H = max(max(v.height for v in imgs), m.image.height * 6) + 16
    sheet = Image.new("RGBA", (W, H), (20, 18, 20, 255))
    x = 8
    for v in imgs:
        sheet.alpha_composite(v, (x, 8))
        x += v.width + 4
    sheet.alpha_composite(m.image.resize((m.image.width * 6, m.image.height * 6), Image.NEAREST), (x + 8, 8))
    PREVIEW.mkdir(parents=True, exist_ok=True)
    sheet.save(out)


def main(argv):
    pal = load_palette()
    only = [a for a in argv if not a.startswith("-")]
    do_write = "--preview" not in argv
    jobs = [(k, fn, False) for k, fn in MODELS.items()] + [(k, fn, True) for k, fn in FX.items()]
    for ident, fn, is_fx in jobs:
        if only and ident not in only:
            continue
        m, comment = fn()
        m.build(pal)
        tex = f"{'fx' if is_fx else TEX_DIR}/{ident}" if not is_fx else f"item/fx/{ident}"
        if do_write:
            write(m, (FX_DIR if is_fx else MODEL_DIR) / f"{ident}.json", f"resona:{tex}")
            p = SPRITES / f"{tex}.yml"
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(m.sprite_text(f"{'fx' if is_fx else 'weapon'}/{ident} (3D) - {comment}")
                         .replace("weapons_b_models.py", "weapons_c_models.py"), encoding="utf-8")
        views = ([(0, 90, 0), (0, -90, 0), (25, 45, 0), (0, 0, 0), (70, 90, 0)] if not is_fx
                 else [(0, 0, 0), (30, 45, 0), (90, 0, 0)])
        out = PREVIEW / f"3d_{'fx_' if is_fx else ''}{ident}.png"
        preview(m, pal, out, views)
        print(out.relative_to(ROOT), f"{len(m.boxes)} elements, atlas {m.size}px")


if __name__ == "__main__":
    main(sys.argv[1:])
