#!/usr/bin/env python3
"""Finishing pass over every mob body (docs/modules/mob_remake.md §9).

    python3 tools/pack/art/mob_finish.py              # everything (~1 min on 4 cores)
    python3 tools/pack/art/mob_finish.py rust_golem   # only sheets whose name contains this

The generators (mob_remake_*.py) sculpt with plain boxes and flat 1x paint into resourcepack/mob_src/. This tool turns
those sculpts into the shipped models (models/mob_body, textures/item/mob_body, items/mob_frames.yml):

* free edges of opaque boxes are chamfered (45 degree strips that catch the light); edges where a surface goes on
  into the next box stay closed
* 2x texture with baked ambient occlusion, light spilled from glowing parts, a gradient toward the ground, cool
  shadows, painted grain
* faces buried in other parts are dropped
* in-between frames: ``<frame>_in`` halfway from the rest pose and ``<attack>_wind``, the draw before the blow. Every
  part follows the screw motion between its two poses, so limbs swing on their joints (BodyFrames.java plays them)
"""
from __future__ import annotations

import heapq
import itertools
import json
import math
import os
import sys
import zlib
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")  # one process per core already
os.environ.setdefault("OMP_NUM_THREADS", "1")
import numpy as np  # noqa: E402
import yaml
from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
RP = ROOT / "resourcepack"
SRC = RP / "mob_src"
MODELS = RP / "models" / "mob_body"
TEXTURES = RP / "textures" / "item" / "mob_body"
DECL = RP / "items" / "mob_frames.yml"
MOBS = ROOT / "plugin" / "src" / "main" / "resources" / "content" / "mobs"

UP = 2  # texture upscale
RAYS = 26
WIND = -0.32  # how far the wind-up goes against the attack

NORMAL = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0),
          "down": (0, -1, 0)}
# texture (u, v) directions of a face in element space
UDIR = {"north": (-1, 0, 0), "south": (1, 0, 0), "west": (0, 0, 1), "east": (0, 0, -1), "up": (1, 0, 0), "down": (1, 0, 0)}
VDIR = {"north": (0, -1, 0), "south": (0, -1, 0), "west": (0, -1, 0), "east": (0, -1, 0), "up": (0, 0, 1), "down": (0, 0, -1)}
N = {k: np.array(v, float) for k, v in NORMAL.items()}
U = {k: np.array(v, float) for k, v in UDIR.items()}
V = {k: np.array(v, float) for k, v in VDIR.items()}
SIDES = {f: {o: ("u", 1) if np.dot(U[f], N[o]) > .5 else ("u", 0) if np.dot(U[f], N[o]) < -.5 else
             ("v", 1) if np.dot(V[f], N[o]) > .5 else ("v", 0) for o in N if abs(np.dot(N[f], N[o])) < .5} for f in N}
EDGES = [(a, b) for i, a in enumerate(N) for b in list(N)[i + 1:] if abs(np.dot(N[a], N[b])) < .5]


# ------------------------------------------------------------------------------------------------ rotations
def axis_rot(axis, deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def euler(r):
    """Angles of the client's rotationZYX(z, y, x)."""
    y = math.asin(max(-1, min(1, -r[2, 0])))
    if abs(r[2, 0]) < 0.99999:
        return math.degrees(math.atan2(r[2, 1], r[2, 2])), math.degrees(y), math.degrees(math.atan2(r[1, 0], r[0, 0]))
    return 0.0, math.degrees(y), math.degrees(math.atan2(-r[0, 1], r[1, 1]))


def rot_of(el):
    r = el.get("rotation") or {}
    if not r and "matrix" not in el:
        return np.eye(3), np.zeros(3)
    o = np.array(r["origin"], float) if r else (np.array(el["from"], float) + np.array(el["to"], float)) / 2
    if "matrix" in el:  # a turn about two axes, which the sculpt's single-axis rotation cannot say
        return np.array(el["matrix"], float).reshape(3, 3), o
    if "axis" in r:
        return axis_rot(r["axis"], r["angle"]), o
    return axis_rot("z", r.get("z", 0)) @ axis_rot("y", r.get("y", 0)) @ axis_rot("x", r.get("x", 0)), o


class Box:
    """An element as a rigid box: centre, rotation, half size, plus its raw faces."""

    def __init__(self, el, occ):
        self.el = el
        self.key = (el.get("name", ""), occ)
        a, b = np.array(el["from"], float), np.array(el["to"], float)
        self.r, o = rot_of(el)
        self.c = o + self.r @ ((a + b) / 2 - o)
        self.h = (b - a) / 2
        self.faces = el["faces"]
        self.glow = el.get("light_emission", 0)
        self.opaque = True


def rot_log(r):
    c = max(-1.0, min(1.0, (np.trace(r) - 1) / 2))
    a = math.acos(c)
    if a < 1e-6:
        return np.zeros(3), 0.0
    if math.pi - a < 1e-3:
        w, v = np.linalg.eigh((r + r.T) / 2)
        return v[:, 2], a
    return np.array([r[2, 1] - r[1, 2], r[0, 2] - r[2, 0], r[1, 0] - r[0, 1]]) / (2 * math.sin(a)), a


def rod(ax, a):
    k = np.array([[0, -ax[2], ax[1]], [ax[2], 0, -ax[0]], [-ax[1], ax[0], 0]])
    return np.eye(3) + math.sin(a) * k + (1 - math.cos(a)) * k @ k


CUBE = [m for m in (np.eye(3)[list(pm)] * np.array(sg)[:, None] for pm in itertools.permutations(range(3))
                    for sg in itertools.product((1., -1.), repeat=3)) if np.linalg.det(m) > 0]


def motions(pairs, exact=False):
    """The rigid motion (rotation, offset) of every (rest box, frame box) pair. A box alone cannot tell a quarter turn
    from none, and sculpts name the same pose in different ways: motions shared by many parts win, so a limb and
    everything on it move as one piece."""
    if not pairs:
        return []
    if exact:  # sculpts of mob_round.py name every pose the same way
        return [(q.r @ p.r.T, q.c - q.r @ p.r.T @ p.c) for p, q in pairs]
    P = np.array([p.c for p, _ in pairs])
    Q = np.array([q.c for _, q in pairs])
    shape = lambda b: b.r @ np.diag(b.h ** 2) @ b.r.T  # noqa: E731
    A, B = np.array([shape(p) for p, _ in pairs]), np.array([shape(q) for _, q in pairs])
    tol = np.array([.06 * (1 + p.h.max() ** 2) + 1.4 * np.abs(p.h - q.h).max() * p.h.max() for p, q in pairs])
    cand = {}
    for p, q in pairs:
        own = []
        for m in CUBE:
            if np.abs(np.abs(m) @ q.h - np.abs(np.eye(3)) @ p.h).max() > np.abs(q.h - p.h).max() + .12:
                continue
            rel = q.r @ m.T @ p.r.T
            own.append((rot_log(rel)[1], rel))
        for a, rel in sorted(own, key=lambda k: k[0])[:6]:
            d = q.c - rel @ p.c
            cand.setdefault(tuple(np.round(np.concatenate([rel.ravel() * 20, d * 5])).astype(int)), (a, rel, d))
    cand = [(0.0, np.eye(3), np.zeros(3))] + sorted(cand.values(), key=lambda k: k[0])
    fits = []
    for a, rel, d in cand:
        off = np.abs(P @ rel.T + d - Q).max(1)
        sh = np.abs(rel @ A @ rel.T - B).max((1, 2))
        fits.append((off < .3) & (sh < tol))
    fits = np.array(fits)
    angle = np.array([c[0] for c in cand])
    vote = fits * .5
    for i in range(len(pairs)):  # a part speaks first for its smallest turn
        ok = np.flatnonzero(fits[:, i])
        if len(ok):
            vote[ok[0], i] = 1
    pick = None
    for _ in range(4):  # then only for the motion it takes: a symmetric bell must not turn the cape below it round
        score = vote.sum(1) - angle * .6
        pick = [int(ok[np.argmax(score[ok] + 1 - vote[ok, i])]) if len(ok := np.flatnonzero(fits[:, i])) else -1 for i in range(len(pairs))]
        vote = np.zeros(fits.shape)
        for i, k in enumerate(pick):
            if k >= 0:
                vote[k, i] = 1
    out = []
    for (p, q), k in zip(pairs, pick):
        rel = cand[k][1] if k >= 0 else q.r @ p.r.T
        out.append((rel, q.c - rel @ p.c))
    return out


def contacts(boxes):
    """[(i, j, point)] of box pairs that touch, with a point both share (alternating projection)."""
    n = len(boxes)
    I, J = np.triu_indices(n, 1)
    C, R, H = (np.array([getattr(b, k) for b in boxes]) for k in ("c", "r", "h"))

    def onto(x, k):
        loc = np.einsum("nij,ni->nj", R[k], x - C[k])
        return C[k] + np.einsum("nij,nj->ni", R[k], np.clip(loc, -H[k], H[k]))

    x = C[J]
    for _ in range(12):
        a = onto(x, I)
        x = onto(a, J)
    ok = np.abs(a - x).max(1) < .45
    return [(int(i), int(j), p) for i, j, p in zip(I[ok], J[ok], ((a + x) / 2)[ok])]


def screw(x, motion, t):
    p = Box.__new__(Box)
    p.c, p.r = x, np.eye(3)
    return between(p, motion, t)[0]


def joints(boxes, move, touch):
    """[(parent, child, point, motion of the child)] in an order that visits parents first. Parts hang together where
    they touch both at rest and in the frame; a part the frame does not have goes with its closest neighbour."""
    n = len(boxes)
    full = {i: move[b.key] for i, b in enumerate(boxes) if b.key in move}
    links = {i: [] for i in range(n)}
    for i, j, x in touch:
        if i in full and j in full:
            gap = float(np.abs(full[i][0] @ x + full[i][1] - full[j][0] @ x - full[j][1]).max())
            if gap > 2.2:
                continue
        else:
            gap = 9.0
        links[i].append((gap, j, x))
        links[j].append((gap, i, x))
    order, done = [], set()
    for root in sorted(range(n), key=lambda i: (i not in full, -float(np.prod(boxes[i].h)))):
        if root in done:
            continue
        done.add(root)
        full.setdefault(root, (np.eye(3), np.zeros(3)))
        tick = itertools.count()
        heap = [(g, next(tick), root, j, x) for g, j, x in links[root]]
        heapq.heapify(heap)
        while heap:
            _g, _t, i, j, x = heapq.heappop(heap)
            if j in done:
                continue
            done.add(j)
            full.setdefault(j, full[i])
            order.append((i, j, x))
            for g2, q, y in links[j]:
                if q not in done:
                    heapq.heappush(heap, (g2, next(tick), j, q, y))
    return full, order


def between(p, motion, t):
    """Pose of box p moved ``t`` of the way along the screw of ``motion``."""
    rel, d = motion  # x -> rel x + d
    ax, a = rot_log(rel)
    if a < 1e-4:
        return p.c + (rel @ p.c + d - p.c) * t, p.r
    along = ax * np.dot(ax, d)
    m = np.eye(3) - rel
    point = np.linalg.lstsq(m, d - along, rcond=None)[0]
    if np.linalg.norm(point - p.c) > 40:  # nearly a pure slide
        return p.c + (rel @ p.c + d - p.c) * t, rod(ax, a * t) @ p.r
    rt = rod(ax, a * t)
    return point + rt @ (p.c - point) + along * t, rt @ p.r


# ------------------------------------------------------------------------------------------------ textures
def crop(img, uv):
    h, w = img.shape[:2]
    x = [uv[0] / 16 * w, uv[2] / 16 * w]
    y = [uv[1] / 16 * h, uv[3] / 16 * h]
    x0, x1 = round(min(x)), max(round(max(x)), round(min(x)) + 1)
    y0, y1 = round(min(y)), max(round(max(y)), round(min(y)) + 1)
    c = img[y0:y1, x0:x1]
    if x[0] > x[1]:
        c = c[:, ::-1]
    if y[0] > y[1]:
        c = c[::-1]
    return c


def scale2x(c):
    p = np.pad(c, ((1, 1), (1, 1), (0, 0)), mode="edge").astype(int)
    e, b, h, d, f = p[1:-1, 1:-1], p[:-2, 1:-1], p[2:, 1:-1], p[1:-1, :-2], p[1:-1, 2:]
    eq = lambda a, k: (a == k).all(-1)[..., None]  # noqa: E731
    out = np.zeros((c.shape[0] * 2, c.shape[1] * 2, c.shape[2]), int)
    g = ~eq(b, h) & ~eq(d, f)
    out[0::2, 0::2] = np.where(g & eq(d, b), d, e)
    out[0::2, 1::2] = np.where(g & eq(b, f), f, e)
    out[1::2, 0::2] = np.where(g & eq(d, h), d, e)
    out[1::2, 1::2] = np.where(g & eq(h, f), f, e)
    return out.astype(np.uint8)


def resize(a, h, w):
    """Bilinear resize of a (h, w, k) float grid."""
    y = np.clip((np.arange(h) + .5) / h * a.shape[0] - .5, 0, a.shape[0] - 1)
    x = np.clip((np.arange(w) + .5) / w * a.shape[1] - .5, 0, a.shape[1] - 1)
    y0, x0 = y.astype(int), x.astype(int)
    y1, x1 = np.minimum(y0 + 1, a.shape[0] - 1), np.minimum(x0 + 1, a.shape[1] - 1)
    fy, fx = (y - y0)[:, None, None], (x - x0)[None, :, None]
    return (a[y0][:, x0] * (1 - fx) + a[y0][:, x1] * fx) * (1 - fy) + (a[y1][:, x0] * (1 - fx) + a[y1][:, x1] * fx) * fy


def hemisphere():
    i = np.arange(RAYS) + .5
    phi = i * math.pi * (3 - math.sqrt(5))
    z = np.sqrt(1 - i / RAYS * .97)  # cosine weighted
    s = np.sqrt(1 - z * z)
    return np.stack([np.cos(phi) * s, np.sin(phi) * s, z], 1)


HEMI = hemisphere()


def trace(points, dirs, scene, reach):
    """(occlusion 0..1, spilled light rgb) for points with their (N, RAYS, 3) directions."""
    n, m, _ = dirs.shape
    best = np.full((n, m), reach)
    hit = np.full((n, m), -1)
    for i, b in enumerate(scene):
        o = (points - b.c) @ b.r
        if (np.abs(o) > b.h + reach).any(1).all():
            continue
        d = dirs @ b.r
        d = np.where(np.abs(d) < 1e-6, 1e-6, d)
        t1 = (-b.h - o)[:, None, :] / d
        t2 = (b.h - o)[:, None, :] / d
        lo = np.minimum(t1, t2).max(-1)
        hi = np.maximum(t1, t2).min(-1)
        t = np.where(lo > 0, lo, 0.0)
        ok = (hi > np.maximum(t, 1e-3)) & (t < best)
        best = np.where(ok, t, best)
        hit = np.where(ok, i, hit)
    occ = np.where(hit >= 0, (1 - best / reach) ** 1.2, 0)
    spill = np.zeros((n, 3))
    for i, b in enumerate(scene):
        if b.glow:
            occ = np.where(hit == i, 0, occ)
            spill += ((hit == i) * (1 - best / reach)).mean(1)[:, None] * b.colour
    return occ.mean(1), spill


class Scene(list):
    """Solid boxes of a frame with their poses stacked for fast tests."""

    def __init__(self, boxes):
        super().__init__(boxes)
        self.C = np.array([b.c for b in self]).reshape(-1, 3)
        self.R = np.array([b.r for b in self]).reshape(-1, 3, 3)
        self.H = np.array([b.h for b in self]).reshape(-1, 3)
        self.rad = np.linalg.norm(self.H, axis=1)
        self.row = {id(b): i for i, b in enumerate(self)}

    def near(self, points, reach, skip):
        c = (points.min(0) + points.max(0)) / 2
        r = np.linalg.norm(points - c, axis=1).max() + reach
        ok = np.linalg.norm(self.C - c, axis=1) < self.rad + r
        if id(skip) in self.row:
            ok[self.row[id(skip)]] = False
        return np.flatnonzero(ok)


def inside(points, scene, skip, pad=0.0):
    k = scene.near(points, pad, skip)
    if not len(k):
        return np.zeros(len(points), bool)
    loc = np.einsum("bpj,bjk->bpk", points[None] - scene.C[k][:, None], scene.R[k])
    return (np.abs(loc) <= scene.H[k][:, None] + pad).all(2).any(0)


HALF_TURNS = [np.eye(3), np.diag([1., -1, -1]), np.diag([-1., 1, -1]), np.diag([-1., -1, 1])]


def reach_out(c, r, half):
    """(error, centre in range, pivot) of a box that lands on centre c after turning by r about the pivot."""
    ax, a = rot_log(r)
    c0 = np.clip(c, -15.9 + half, 31.9 - half)
    if a > 1e-3:
        for _ in range(60):  # only offsets square to the axis can be bridged
            c0 = np.clip(c0 + ax * np.dot(ax, c - c0), -15.9 + half, 31.9 - half)
    o, *_ = np.linalg.lstsq(np.eye(3) - r, c - r @ c0, rcond=1e-6)
    return float(np.abs(o + r @ (c0 - o) - c).max()), c0, o


def turned(faces, q):
    """The faces under their new names after the box axes were turned by q (a half turn)."""
    out = {}
    for f, fc in faces.items():
        g = next(k for k in N if np.dot(q @ N[k], N[f]) > .5)
        fc = dict(fc)
        fu, fv = np.dot(q @ U[g], U[f]) < 0, np.dot(q @ V[g], V[f]) < 0
        if fc.get("rotation", 0) % 180:
            fu, fv = fv, fu
        reg, (u0, v0, u1, v1) = fc["uv"]
        fc["uv"] = (reg, [u1 if fu else u0, v1 if fv else v0, u0 if fu else u1, v0 if fv else v1])
        out[g] = fc
    return out


def lift_coplanar(b, before):
    out = np.zeros(3)
    for o in before:
        rel = o.r.T @ b.r
        d = o.r.T @ (b.c - o.c)
        if (np.abs(d) > o.h + np.abs(rel) @ b.h + .01).any():
            continue
        for ax in range(3):
            k = int(np.argmax(np.abs(rel[:, ax])))
            if abs(rel[k, ax]) < .9999 or b.h[ax] < .02:
                continue
            for s in (-1, 1):
                gap = abs(d[k] + s * rel[k, ax] * b.h[ax]) - o.h[k]
                # same plane and facing the same way
                if abs(gap) < .012 and s * rel[k, ax] * (d[k] + s * rel[k, ax] * b.h[ax]) > 0:
                    out[ax] = max(out[ax], .035)
    return out


class Sheet:
    """All frames drawn from one raw texture."""

    def __init__(self, tex):
        self.tex = tex
        self.img = np.array(Image.open(SRC / "textures" / f"{tex}.png").convert("RGBA"))
        self.regions = []  # rgba arrays
        self.index = {}
        self.cham = {}

    def boxes(self, doc):
        seen, out = {}, []
        for el in doc["elements"]:
            n = el.get("name", "")
            seen[n] = seen.get(n, -1) + 1
            b = Box(el, seen[n])
            cols = [crop(self.img, f["uv"]) for f in b.faces.values()]
            flat = np.concatenate([c.reshape(-1, 4) for c in cols])
            b.opaque = (flat[:, 3] > 250).mean() > 0.97 and b.h.min() > 0.01
            solid = flat[flat[:, 3] > 40]
            b.colour = (solid[:, :3].mean(0) if len(solid) else np.array([128., 128, 128])) / 255
            out.append(b)
        return out

    # -------------------------------------------------------------------- one box
    def chamfers(self, b, scene):
        """(size, {edge: True}) of the free edges of a box, decided once in the first frame that has it."""
        k = (b.key, tuple(np.round(b.h, 2)))
        if k in self.cham:
            return self.cham[k]
        size, edges = 0.0, set()
        m = 2 * b.h.min()
        if b.opaque and not b.glow and not b.el.get("soft") and m >= 1.9 and len(b.faces) >= 5:
            size = min(0.62, 0.17 * m)
            for fa, fb in EDGES:
                if fa not in b.faces or fb not in b.faces:
                    continue
                along = np.abs(np.cross(N[fa], N[fb]))
                corner = (N[fa] + N[fb]) * b.h
                line = np.array([corner + along * b.h * s for s in (-.7, -.25, .25, .7)])
                on = lambda x, y: (b.c + (line + N[x] * .25 - N[y] * .06) @ b.r.T)  # noqa: E731
                free = ~(inside(on(fa, fb), scene, b, .04) | inside(on(fb, fa), scene, b, .04))
                if free.mean() >= .5:
                    edges.add((fa, fb))
        self.cham[k] = (size, edges)
        return self.cham[k]

    def paint(self, b, scene, ground, height):
        """Region index per face (and per chamfer) of a box, painted once."""
        size, edges = self.chamfers(b, scene)
        got = {}
        reach = max(3.5, min(11.0, height * .3))
        for f, face in b.faces.items():
            k = (b.key, f, tuple(np.round(face["uv"], 3)), tuple(np.round(b.h, 2)))
            if k not in self.index:
                self.index[k] = self.face(b, f, face, scene, reach, ground, height, size, edges)
            got[f] = self.index[k]
        for e in edges:
            k = (b.key, e, tuple(np.round(b.h, 2)), got[e[0]], got[e[1]])
            if k not in self.index:
                self.index[k] = self.strip(b, e, got)
            got[e] = self.index[k]
        return got

    def face(self, b, f, face, scene, reach, ground, height, size, edges):
        raw = crop(self.img, face["uv"])
        if face.get("rotation"):
            raw = np.rot90(raw, -face["rotation"] // 90)
        h, w = raw.shape[:2]
        big = scale2x(raw)
        skin = b.el.get("soft") if isinstance(b.el.get("soft"), str) else None                                # facets of one round do not darken each other
        if b.glow or (b.opaque and not skin and self.buried(b, f, scene)):
            self.regions.append(big if b.glow else big // 2 + np.array([0, 0, 0, 128], np.uint8))
            return len(self.regions) - 1
        # light at raw resolution, at least 2x2 so gradients survive on tiny faces
        gh, gw = max(2, min(h, 24)), max(2, min(w, 24))
        us, vs = (np.arange(gw) + .5) / gw * 2 - 1, (np.arange(gh) + .5) / gh * 2 - 1
        hu, hv = np.dot(np.abs(U[f]), b.h), np.dot(np.abs(V[f]), b.h)
        vv, uu = np.meshgrid(vs, us, indexing="ij")
        loc = (N[f] * b.h)[None, :] + (uu.reshape(-1, 1) * hu) * U[f] + (vv.reshape(-1, 1) * hv) * V[f] + N[f] * .04
        pts = b.c + loc @ b.r.T
        n = b.r @ N[f]
        t = np.cross(n, [0, 1, 0] if abs(n[1]) < .9 else [1, 0, 0])
        t /= np.linalg.norm(t)
        frame = np.stack([t, np.cross(n, t), n], 0)
        dirs = np.broadcast_to(HEMI @ frame, (len(pts), RAYS, 3))
        occ, spill = trace(pts, dirs, [q for q in (scene[i] for i in scene.near(pts, reach, b)) if not skin or q.el.get("soft") != skin], reach)
        y = np.clip((pts[:, 1] - ground) / max(height, 1), 0, 1)
        lit = np.stack([occ, y], 1).reshape(gh, gw, 2)
        lit = resize(lit, h * UP, w * UP)
        spill = resize(spill.reshape(gh, gw, 3), h * UP, w * UP)
        rgb = big[..., :3].astype(float) / 255
        shade = 1.06 - .74 * np.clip(lit[..., 0] * 1.15, 0, .9)
        shade *= .84 + .20 * np.sqrt(lit[..., 1])
        # brushed grain: two octaves, stable per face
        rng = np.random.default_rng(zlib.crc32(repr((self.tex, b.key, f)).encode()))
        grain = rng.normal(0, 1, (h * UP, w * UP)) * .016 + resize(rng.normal(0, 1, (max(1, h // 2), max(1, w // 2), 1)), h * UP, w * UP)[..., 0] * .03
        shade = shade * (1 + grain)
        # a worn light line along free upper edges, a dark one along the lower rim
        for o, (ax, end) in SIDES[f].items():
            e = (f, o) if (f, o) in edges else (o, f) if (o, f) in edges else None
            if e is None:
                continue
            up = (b.r @ (N[f] + N[o]))[1]
            gain = .10 + .07 * up
            sl = [slice(None), slice(None)]
            sl[1 if ax == "u" else 0] = -1 if end else 0
            shade[tuple(sl)] *= 1 + gain
        s = np.clip(shade, .2, 1.4)[..., None]
        dark = np.clip(1 - s, 0, 1)
        rgb = rgb * s
        rgb = rgb * (1 - dark * np.array([.16, .07, -.10]))  # shadows lean cool
        rgb = rgb + spill * .85 * (rgb * .8 + .2)
        out = big.copy()
        out[..., :3] = np.clip(rgb * 255, 0, 255).round()
        self.regions.append(out)
        return len(self.regions) - 1

    def strip(self, b, e, got):
        """Texels of a chamfer: the two border rows it joins, brightened where it faces the sky."""
        rows = []
        for f, o in (e, e[::-1]):
            r = self.regions[got[f]]
            ax, end = SIDES[f][o]
            row = r[:, -1 if end else 0] if ax == "u" else r[-1 if end else 0]
            d = V[f] if ax == "u" else U[f]
            if d.sum() < 0:
                row = row[::-1]
            rows.append(row.astype(float))
        n = max(len(rows[0]), len(rows[1]))
        rows = [r[np.minimum((np.arange(n) + .5) / n * len(r), len(r) - 1).astype(int)] for r in rows]
        up = (b.r @ (N[e[0]] + N[e[1]]))[1]
        mix = (rows[0] + rows[1]) / 2
        mix[:, :3] = np.clip(mix[:, :3] * (1.09 + .09 * up) + 5 * (1 + up), 0, 255)
        self.regions.append(mix.round().astype(np.uint8)[None])
        return len(self.regions) - 1

    # -------------------------------------------------------------------- elements of a frame
    def emit(self, boxes, regions, notes):
        scene = Scene(b for b in boxes if b.opaque)
        out = []
        for b, got in zip(boxes, regions):
            size, edges = self.cham[(b.key, tuple(np.round(b.h, 2)))]
            ang = euler(b.r)
            faces, big = {}, {}
            for f, face in b.faces.items():
                inset = {o: size if ((f, o) in edges or (o, f) in edges) else 0.0 for o in SIDES[f]}
                if self.buried(b, f, scene):
                    continue
                big[f] = (got[f], inset, face)
            el = {}
            if b.glow:
                el["light_emission"] = b.glow
            if "shade" in b.el:
                el["shade"] = b.el["shade"]
            groups = {}
            for f, (reg, inset, face) in big.items():
                if not any(inset.values()):
                    groups.setdefault(None, {})[f] = (reg, inset, face)
                else:
                    groups[f] = {f: (reg, inset, face)}
            for g, fs in groups.items():
                lo, hi = -b.h.copy(), b.h.copy()
                if g is not None:  # an inset face is its own flat plate
                    ax = int(np.argmax(np.abs(N[g])))
                    for o, s in fs[g][1].items():
                        i = int(np.argmax(np.abs(N[o])))
                        if N[o][i] > 0:
                            hi[i] -= s
                        else:
                            lo[i] += s
                    lo[ax] = hi[ax] = N[g][ax] * b.h[ax]
                faces = {}
                for f, (reg, inset, face) in fs.items():
                    uv = [0., 0., 1., 1.]
                    for o, s in inset.items():
                        ax, end = SIDES[f][o]
                        span = 2 * np.dot(np.abs(U[f] if ax == "u" else V[f]), b.h)
                        uv[(0 if ax == "u" else 1) + (2 if end else 0)] += (-1 if end else 1) * (s / span if span else 0)
                    faces[f] = {"uv": (reg, uv), "texture": face.get("texture", "#0"), "tintindex": face.get("tintindex", 0)}
                self.place(out, el, b, lo, hi, b.r, faces, notes)
            # chamfer strips
            for e in edges:
                if e[0] not in big and e[1] not in big:
                    continue
                n1, n2 = N[e[0]], N[e[1]]
                al = np.abs(np.cross(n1, n2))
                i = int(np.argmax(al))
                mid = (n1 + n2) * (b.h - size / 2)
                # plate facing +y: x across the edge, z along it
                across = (n2 - n1) / math.sqrt(2)
                nn = (n1 + n2) / math.sqrt(2)
                if np.dot(np.cross(nn, al), across) < 0:  # keep the plate's axes right-handed
                    across = -across
                r = b.r @ np.stack([across, nn, al], 1)
                hw, hl = size / math.sqrt(2), b.h[i] - size * .5
                q = Box.__new__(Box)
                q.c, q.r, q.h = b.c + b.r @ mid, r, None
                self.place(out, el, q, np.array([-hw, 0, -hl]), np.array([hw, 0, hl]), r,
                           {"up": {"uv": (got[e], [0., 0., 1., 1.]), "texture": "#0", "tintindex": 0, "rotation": 90}}, notes)
        return out

    @staticmethod
    def buried(b, f, scene):
        hu, hv = np.dot(np.abs(U[f]), b.h), np.dot(np.abs(V[f]), b.h)
        g = np.linspace(-.97, .97, 7)
        vv, uu = np.meshgrid(g, g)
        loc = N[f] * (b.h + .02) + uu.reshape(-1, 1) * hu * U[f] + vv.reshape(-1, 1) * hv * V[f]
        return bool(inside(b.c + loc @ b.r.T, scene, b).all())

    @staticmethod
    def place(out, base, b, lo, hi, r, faces, notes):
        mid = (lo + hi) / 2
        c = b.c + r @ mid
        half = (hi - lo) / 2
        el = dict(base)
        a, z = c - half, c + half
        ang = euler(r)
        if (a < -16).any() or (z > 32).any():
            # coordinates end at -16..32, but a turn about a far pivot reaches anywhere: a half turn about one of its
            # own axes leaves a box what it is (its faces change names) and gives every box such a pivot
            err, c0, o, q = min((reach_out(c, r @ q, half) + (q,) for q in HALF_TURNS), key=lambda k: k[0])
            if err > .02:
                notes.append(round(float(err), 2))
            r = r @ q
            ang = euler(r)
            faces = turned(faces, q)
            a, z = c0 - half, c0 + half
        else:
            o = c
        el["from"], el["to"] = [round(float(v), 3) + 0 for v in a], [round(float(v), 3) + 0 for v in z]
        if max(abs(v) for v in ang) > .01:
            rot = {"origin": [round(float(v), 3) + 0 for v in o]}
            rot.update({k: round(v, 2) for k, v in zip("xyz", ang)})
            el["rotation"] = rot
        el["faces"] = faces
        out.append(el)

    # -------------------------------------------------------------------- atlas
    def pack(self):
        order = sorted(range(len(self.regions)), key=lambda i: (-self.regions[i].shape[0], -self.regions[i].shape[1]))
        area = sum((r.shape[0] + 2) * (r.shape[1] + 2) for r in self.regions)
        widest = max(r.shape[1] for r in self.regions) + 2
        w = 64
        while w < widest or w * w * 1.35 < area:
            w *= 2
        at, x, y, row = {}, 0, 0, 0
        for i in order:
            h, k = self.regions[i].shape[:2]
            if x + k + 2 > w:
                x, y, row = 0, y + row, 0
            at[i] = (x + 1, y + 1)
            x += k + 2
            row = max(row, h + 2)
        h = max(32, math.ceil((y + row) / 32) * 32)
        img = np.zeros((h, w, 4), np.uint8)
        for i, (px, py) in at.items():
            r = np.pad(self.regions[i], ((1, 1), (1, 1), (0, 0)), mode="edge")
            img[py - 1:py - 1 + r.shape[0], px - 1:px - 1 + r.shape[1]] = r
        self.size = (w, h)
        self.at = at
        return Image.fromarray(img)

    def uv(self, ref):
        reg, (u0, v0, u1, v1) = ref
        x, y = self.at[reg]
        h, w = self.regions[reg].shape[:2]
        W, H = self.size
        return [round((x + u0 * w) / W * 16, 4), round((y + v0 * h) / H * 16, 4),
                round((x + u1 * w) / W * 16, 4), round((y + v1 * h) / H * 16, 4)]


# ------------------------------------------------------------------------------------------------ frame pairs
def frame_pairs():
    """{rest model: {(frame, is_attack)}} from the content, boss phase sets included."""
    out = {}
    for f in sorted(MOBS.glob("*.yml")):
        for d in (yaml.safe_load(f.read_text(encoding="utf-8")) or {}).values():
            if not isinstance(d, dict) or "body" not in d:
                continue
            for i, p in enumerate(d["body"].get("parts") or []):
                sets = [p] + [fr[i] for ph in ((d.get("boss") or {}).get("phases") or []) if (fr := ph.get("frames")) and i < len(fr) and fr[i]]
                for s in sets:
                    rest = s.get("model") or p["model"]
                    for w in s.get("walk") or []:
                        if w != rest:
                            out.setdefault(rest, set()).add((w, False))
                    a = s.get("attack")
                    if a and a != rest:
                        out.setdefault(rest, set()).add((a, True))
    return out


def job(args):
    tex, models, pairs = args
    sh = Sheet(tex)
    docs = {m: json.loads((SRC / "models" / f"{m}.json").read_text(encoding="utf-8")) for m in models}
    frames = {m: sh.boxes(d) for m, d in docs.items()}
    rest_first = sorted(models, key=lambda m: (f"mob_body/{m}" not in pairs, len(m), m))
    painted, notes = {}, []
    grow = {}
    for m in rest_first:  # faces lying in one plane flicker in game: the later part comes out a hair further
        for i, b in enumerate(frames[m]):
            if b.key not in grow:
                grow[b.key] = lift_coplanar(b, frames[m][:i])
            b.h = b.h + grow[b.key]
    for m in rest_first:
        bs = frames[m]
        if not bs:  # a part that only shows in a later phase is empty before it
            painted[m] = []
            continue
        scene = Scene(b for b in bs if b.opaque or b.glow)
        ys = [b.c[1] + s * (np.abs(b.r[1]) @ b.h) for b in bs for s in (-1, 1)]
        lo, hi = min(ys), max(ys)
        painted[m] = [sh.paint(b, scene, lo, hi - lo) for b in bs]
    out = {m: sh.emit(frames[m], painted[m], notes) for m in models}
    like = {m: docs[m] for m in models}
    touch = {}
    made = {}
    for rest in rest_first:
        p = pairs.get(f"mob_body/{rest}")
        if not p or not frames[rest]:
            continue
        for frame, atk in sorted(p):
            fm = frame.removeprefix("mob_body/")
            if fm not in frames:
                continue
            other = {b.key: b for b in frames[fm]}
            mates = [(b, other[b.key]) for b in frames[rest]
                     if b.key in other and np.abs(np.sort(other[b.key].h) - np.sort(b.h)).max() < .35 * max(1, b.h.max())]
            move = {p.key: m for (p, q), m in zip(mates, motions(mates, "mob_round" in docs[rest].get("credit", "")))}
            if rest not in touch:
                touch[rest] = contacts(frames[rest])
            full, order = joints(frames[rest], move, touch[rest])
            for suffix, t in (("_in", .5),) + ((("_wind", WIND),) if atk else ()):
                name = fm + suffix
                if name in made or name in frames:  # drawn by hand
                    continue
                base = min(0.0, min(b.c[1] - np.abs(b.r[1]) @ b.h for b in frames[rest]))
                for k in (1, .6, .3):  # a wind-up that would push a foot or staff into the ground is made smaller
                    bs, low = [], 0.0
                    at = t * k if t < 0 else t
                    slip = {}
                    for i, j, x in order:  # close the joints: a child follows its parent's end of the joint
                        slip[j] = slip.get(i, 0) + screw(x, full[i], at) - screw(x, full[j], at)
                    for i, b in enumerate(frames[rest]):
                        n = Box.__new__(Box)
                        n.__dict__.update(b.__dict__)
                        n.c, n.r = between(b, full[i], at)
                        n.c = n.c + slip.get(i, 0)
                        low = min(low, n.c[1] - np.abs(n.r[1]) @ n.h)
                        bs.append(n)
                    if t > 0 or low > base - .8:
                        break
                if low < base - .05:
                    for b in bs:
                        b.c = b.c + np.array([0, min(1.0, base - low), 0])
                made[name] = sh.emit(bs, painted[rest], notes)
                like[name] = docs[rest]
    img = sh.pack()
    (TEXTURES / f"{tex}.png").parent.mkdir(parents=True, exist_ok=True)
    img.save(TEXTURES / f"{tex}.png", optimize=True)
    quads = 0
    for name, els in {**out, **made}.items():
        for el in els:
            for fc in el["faces"].values():
                fc["uv"] = sh.uv(fc["uv"])
                quads += 1
        doc = {k: v for k, v in like[name].items() if k not in ("elements", "texture_size", "groups")}
        doc["texture_size"] = list(sh.size)
        doc["elements"] = els
        p = MODELS / f"{name}.json"
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(json.dumps(doc, separators=(",", ":")) + "\n", encoding="utf-8")
    return tex, sorted(made), quads, sh.size, notes


def main():
    want = sys.argv[1:]
    pairs = frame_pairs()
    sheets = {}
    for f in sorted((SRC / "models").rglob("*.json")):
        d = json.loads(f.read_text(encoding="utf-8"))
        tex = next(iter(d["textures"].values())).split("item/mob_body/")[1]
        sheets.setdefault(tex, []).append(str(f.relative_to(SRC / "models"))[:-5])
    jobs = [(t, ms, pairs) for t, ms in sheets.items() if not want or any(w in t for w in want)]
    jobs.sort(key=lambda j: -len(j[1]))
    decl = {}
    quads = px = 0
    with ProcessPoolExecutor(4) as ex:
        for tex, made, q, size, notes in ex.map(job, jobs):
            decl[tex] = made
            quads += q
            px += size[0] * size[1]
            if notes:
                print(f"  {tex}: {len(notes)} plates clamped, worst {max(notes)} units")
    if not want:
        lines = ["# In-between frames of the mob bodies (walk and attack). Generated by tools/pack/art/mob_finish.py.", "items:"]
        for tex in sorted(decl):
            for m in decl[tex]:
                lines += [f"  mob_body/{m}:", "    type: model", f"    model: mob_body/{m}",
                          f'    textures: {{"0": {{png: item/mob_body/{tex}.png}}}}',
                          '    tints: [{type: "minecraft:custom_model_data", index: 0, default: 16777215}]']
        DECL.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"{len(jobs)} sheets, {sum(map(len, decl.values()))} in-between frames, {quads} quads, {px / 1e6:.1f} Mpx")


if __name__ == "__main__":
    main()
