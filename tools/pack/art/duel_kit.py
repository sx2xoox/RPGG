"""People: joints, fists, boots, faces and hanging cloth for the six duelists (docs/modules/mob_remake.md §11.8).

Drawn in 1/32 block (``px``), so a face has room for eyes and wrinkles; ``make`` gets scale 2 for a body of scale 1.
+x is the figure's right hand, -z is ahead. A pose says where the hands and feet are; elbows and knees follow.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import bend, make, nrm
from mob_round import SIDE, V3, flat, look, rot

PX = 2.0
E3 = np.eye(3)
FRAMES1 = ["", "a", "b", "atk", "cast", "atk_wind", "atk_in", "roll"]
FRAMES = [*FRAMES1, *("p2" + ("_" + x if x else "") for x in FRAMES1)]
WHITE, INK = flat("e9e7e2"), flat("1a1614")


def split(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    return p2, k, {"a": 1, "b": -1}.get(k, 0)


def axes(d, e):
    """Turn whose y runs along ``d`` (a handle, towards the blade) and whose -z looks along ``e`` (its edge)."""
    y = nrm(d)
    z = -V3(*e)
    z = nrm(z - y * (z @ y))
    return np.stack([np.cross(y, z), y, z], 1)


class Man:
    """Sizes in px. hip: height of the hip joints; sy: of the shoulders; au/al, lu/ll: arm and leg bones."""
    def __init__(self, hip, hw, sy, sw, au, al, lu, ll, neck, ankle=4.0):
        self.hip, self.hw, self.sy, self.sw, self.au, self.al, self.lu, self.ll, self.neck, self.ankle = hip, hw, sy, sw, au, al, lu, ll, neck, ankle

    def pose(self, fr, o=(0, 0, 0), lean=(0, 0, 0), head=(0, 0, 0), r=None, l=None, rd=(0, -1, -.2), ld=(0, -1, -.2), re=(0, 0, -1), le=(0, 0, -1),
             rf=None, lf=None, er=None, el=None, kr=None, kl=None, **more):
        """r/l: hands in the frame of the chest (as if it stood upright at the origin); rd/ld: which way what they hold points, re/le: its edge.
        rf/lf: feet on the ground (x, y, z, turn, pitch). lean: pitch (+ = back), turn, roll of the chest."""
        p2, k, st = split(fr)
        P = dict(p2=p2, k=k, st=st, O=V3(*o), **more)
        R = P["R"] = rot(y=lean[1]) @ rot(z=lean[2]) @ rot(x=lean[0])
        P["B"] = rot(y=lean[1] * .55, z=lean[2] * .4) @ rot(x=lean[0] * .25)       # hips turn less than the chest
        h = V3(0, self.hip, 0)
        T = P["T"] = lambda q: P["O"] + h + R @ (V3(*q) - h)
        U = P["U"] = lambda q: P["O"] + h + P["B"] @ (V3(*q) - h)
        P["HQ"] = rot(y=lean[1] * .4) @ rot(x=lean[0] * .3) @ rot(y=head[1]) @ rot(z=head[2]) @ rot(x=head[0])
        P["HO"] = T((0, self.neck, 0))
        for x, d, t, w, e, el_ in ((1, "r", r, rd, re, er), (-1, "l", l, ld, le, el)):
            S = V3(self.sw * x, self.sy, 0)
            t = V3(*t) if t is not None else V3((self.sw + 4) * x, self.sy - self.au - self.al + 1, -2)
            E, H = bend(S, t, self.au, self.al, el_ or (.55 * x, -.35, 1))
            P["S" + d], P["E" + d], P["H" + d] = T(S), T(E), T(H)
            P["Q" + d] = R @ axes(w, e)
            P["D" + d] = R @ nrm(w)
        for x, d, f, kn in ((1, "r", rf, kr), (-1, "l", lf, kl)):
            f = f or (self.hw * x, 0, 0)
            f = (*f, *(0,) * (5 - len(f)))
            q = rot(y=f[3] - 7 * x) @ rot(x=f[4])
            A = V3(*f[:3]) + q @ V3(0, self.ankle, 0)
            J = U((self.hw * x, self.hip, 0))
            K, A = bend(J, A, self.lu, self.ll, kn or (.12 * x, .1, -1))
            P["J" + d], P["K" + d], P["A" + d], P["F" + d] = J, K, A, q
        return P


def arm(s, P, d, up, lo, w=(3.4, 3.4), v=(3.0, 3.0), over=1.0, tag=""):
    s.beam("au" + d + tag, P["S" + d], P["E" + d], *w, up, over=over, soft="arm")
    s.beam("al" + d + tag, P["E" + d], P["H" + d] - nrm(P["H" + d] - P["E" + d]) * 1.2, *v, lo, over=over * .6, soft="arm")


def fist(s, P, d, skin, k=2.4, line=None):
    """A fist closed round what it holds: palm, four fingers in front, thumb over them."""
    q, h, x = P["Q" + d], P["H" + d], 1 if d == "r" else -1
    s.box("fi" + d, h, (k * .95, k * 1.12, k), skin, q)
    for i in range(4):
        s.box(f"fg{d}{i}", h + q @ V3(-.25 * k * x, k * (.82 - .55 * i), -k * .78), (k * .86, k * .235, k * .42), skin if not line or i % 2 == 0 else line, q)
    s.box("ft" + d, h + q @ V3(-k * .8 * x, k * .62, -k * .5), (k * .3, k * .62, k * .5), skin, q)


def palm(s, P, d, skin, k=2.2, curl=22, aim=None, spread=0):
    """An open hand carrying on from the forearm."""
    x = 1 if d == "r" else -1
    a = nrm(aim) if aim is not None else nrm(P["H" + d] - P["E" + d])
    q = axes(-a, P["R"] @ V3(-x, 0, 0))                                  # -y along the fingers, palm turned to the body
    h = P["H" + d] + a * k * .4
    s.box("pa" + d, h, (k, k * 1.05, k * .5), skin, q)
    for i in range(4):
        r = q @ rot(z=spread * (i - 1.5)) @ rot(x=curl)
        c = h + q @ V3((i - 1.5) * k * .52, -k * 1.0, 0)
        s.box(f"pf{d}{i}", c + r @ V3(0, -k * .45, 0), (k * .24, k * .62, k * .26), skin, r)
        r2 = r @ rot(x=curl)
        s.box(f"pg{d}{i}", c + r @ V3(0, -k * .95, 0) + r2 @ V3(0, -k * .3, 0), (k * .22, k * .42, k * .24), skin, r2)
    s.box("pt" + d, h + q @ V3(-k * 1.05 * -x * -1, -k * .2, -k * .5), (k * .26, k * .7, k * .28), skin, q @ rot(x=18))


def leg(s, P, d, up, lo, w=(4.0, 4.2), v=(3.6, 3.8), over=1.2):
    s.beam("lu" + d, P["J" + d], P["K" + d], *w, up, over=over)
    s.beam("ll" + d, P["K" + d], P["A" + d], *v, lo, over=over * .5)


def head(s, P, size, skin, hy=None):
    """The skull; returns (put, q) where put(name, (x, y), (half w, half h), depth, paint, turn, sink) lays something on the face."""
    w, h, dp = size
    q, o = P["HQ"], P["HO"]
    s.box("hd", o + q @ V3(0, h, 0), (w, h, dp), skin, q)

    def put(n, c, hs, t, paint, turn=0, side=0, glow=0):
        """side 0: on the face, x to his right, y from the chin up. side 1/-1: on the right/left of the head, x forwards."""
        t2 = t / 2 + .12
        if side == 0:
            s.box(n, o + q @ V3(c[0], c[1], -dp - t2 + .24), (hs[0], hs[1], t2), paint, q @ rot(z=turn), glow=glow)
        elif abs(side) == 1:
            s.box(n, o + q @ V3((w + t2 - .24) * side, c[1], -c[0]), (t2, hs[1], hs[0]), paint, q @ rot(x=turn), glow=glow)
        else:
            s.box(n, o + q @ V3(c[0], c[1], dp + t2 - .24), (hs[0], hs[1], t2), paint, q @ rot(z=turn), glow=glow)
    return put, (lambda v: o + q @ V3(*v)), q


def eyes(put, y, gap, w=1.5, h=.95, iris=INK, look_=.35, brow=None, bt=0, by=2.0, bw=2.2, lid=None):
    """Whites with an iris towards the nose, and brows that dip by ``bt`` degrees."""
    for x, d in SIDE:
        put("ew" + d, (gap * x, y), (w, h), .3, WHITE)
        put("ei" + d, ((gap - look_) * x, y - .05), (w * .46, h * .98), .55, iris)
        if lid:
            put("el" + d, (gap * x, y + h), (w + .15, .35), .7, lid)
        if brow:
            put("eb" + d, (gap * x, y + by), (bw, .6), 1.1, brow, bt * x)


def panel(s, n, t0, t1, b0, b1, th, paint, hold=True, soft=False):
    """A flat piece of cloth between a top edge and a bottom edge (its width is the mean of both)."""
    t0, t1, b0, b1 = (V3(*v) for v in (t0, t1, b0, b1))
    a, b = (t0 + t1) / 2, (b0 + b1) / 2
    y = nrm(a - b)
    x = nrm((t1 - t0) + (b1 - b0))
    x = nrm(x - y * (x @ y))
    q = np.stack([x, y, np.cross(x, y)], 1)
    c = (a + b) / 2
    s.box(n, c, ((np.linalg.norm(t1 - t0) + np.linalg.norm(b1 - b0)) / 4 + .25, np.linalg.norm(a - b) / 2, th), s.held(paint, q, c) if hold else paint, q, soft=soft)


def swell(s, n, rows, paint, cols=7, skin="skin", turn=104, e=2.5, th=.7, back=5):
    """A rounded front (belly, chest) of flat facets that meet at their edges: rows = (y, half width, depth ahead), top to bottom."""
    def at(r, i):
        y, w, f = rows[r]
        a = math.radians(-turn + 2 * turn * i / cols)
        sx, cz = math.sin(a), math.cos(a)
        k = (abs(sx) ** e + abs(cz) ** e) ** (-1 / e)
        return V3(w * sx * k, y, -(f if cz > 0 else rows[r][2] if back is None else back) * cz * k)
    for r in range(len(rows) - 1):                                      # back: depth behind (None: a full ring)
        for i in range(cols):
            a, b, c, d = at(r, i + 1), at(r, i), at(r + 1, i + 1), at(r + 1, i)
            x = nrm((a - b) + (c - d))
            m = nrm(np.cross(x, nrm((a + b) - (c + d))))                 # out of the body
            o = m * (th if m @ ((a + b + c + d) / 4 * V3(1, 0, 1)) < 0 else -th)
            panel(s, f"{n}{r}{i}", a + o, b + o, c + o, d + o, th, paint, hold=False, soft=skin)


def skirt(s, P, y0, y1, top, bot, paint, n=(3, 3), th=.7, gap=0, hem=None, hh=.9, sway=(0, 0), rows=2, flare=None, tag="sk"):
    """Cloth hanging all round from y0 to y1; top/bot = (half width, half depth). gap: half width left open in front.
    The knees push it out, so it opens when a leg goes ahead."""
    U = P["U"]
    knees = [P["K" + d] for _, d in SIDE]

    def at(f, u, v):                                                     # f: side of the ring, u: -1..1 along it, v: 0 top .. 1 bottom
        w = top[0] + (bot[0] - top[0]) * v
        z = top[1] + (bot[1] - top[1]) * v
        p = {"f": (u * w, 0, -z), "b": (-u * w, 0, z), "r": (w, 0, u * z), "l": (-w, 0, -u * z)}[f]
        q = V3(p[0] + sway[0] * v * v, y0 + (y1 - y0) * v, p[2] + sway[1] * v * v)
        q = U(q) if v < .3 else U(q) * (1 - .55 * v) + (P["O"] + q) * .55 * v
        for K in knees:                                                  # pushed ahead or behind by the knee on its side
            near = max(0, 1 - abs(q[0] - K[0]) / (w * 1.1))
            base = P["O"][2]
            if f == "f" or (f in "rl" and p[2] < 0):
                q[2] = min(q[2], q[2] + (min(0, K[2] - base + 1.5)) * near * min(1, v * 2.4))
        return q
    for f, m in (("f", n[0]), ("b", n[0]), ("r", n[1]), ("l", n[1])):
        for i in range(m):
            u0, u1 = -1 + 2 * i / m, -1 + 2 * (i + 1) / m
            if f == "f" and gap:
                e = gap / bot[0]
                u0, u1 = (-1 + (1 - e) * (2 * i / m), -1 + (1 - e) * (2 * (i + 1) / m)) if i < m / 2 else (e + (1 - e) * (2 * (i - m / 2) / m), e + (1 - e) * (2 * (i + 1 - m / 2) / m))
            for r in range(rows):
                v0, v1 = r / rows, (r + 1) / rows
                panel(s, f"{tag}{f}{i}{r}", at(f, u0, v0), at(f, u1, v0), at(f, u0, v1), at(f, u1, v1), th + .12 * (i % 2), paint)
            if hem:
                e0 = 1 - 2 * hh / abs(y0 - y1)
                panel(s, f"{tag}{f}{i}h", at(f, u0, e0), at(f, u1, e0), at(f, u0, 1.02), at(f, u1, 1.02), th + .45, hem)
    return at


def boot(s, P, d, paint, sole, w=3.6, L=6.0, h=2.2, z=-1.8):
    q, a = P["F" + d], P["A" + d]
    f = lambda v: a + q @ V3(*v)  # noqa: E731
    s.box("bt" + d, f((0, -1.6, z)), (w, h, L), paint, q)
    s.box("bs" + d, f((0, -3.5, z)), (w + .35, .55, L + .35), sole, q)
    return f, q


def show(ident, file, parts, pose, frames=FRAMES, phases=(("frames1", ""), ("frames2", "p2"))):
    make(ident, file, PX, parts, frames, pose, phases, texel=1.15)
