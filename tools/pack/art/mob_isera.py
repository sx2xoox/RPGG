#!/usr/bin/env python3
"""Isera, the mirror queen: a lord's daughter turned to glass with her garden (docs/modules/mob_remake.md §10.3).

    python3 tools/pack/art/mob_isera.py && python3 tools/pack/art/mob_finish.py mirror_queen_isera

Concept: docs/concepts/bosses/03_isera_*.webp. Phase 2: the skirt opens upwards; the girl she was sleeps inside.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import local, make, mottle
from mob_round import SIDE, V3, flat, hx, look, noise, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID = "mirror_queen_isera"
SCALE = 2.9
SWING = ["atk_wind", "atk_in"]
FRAMES = ["", "a", "b", "atk", "cast", *SWING, "p2", "p2_a", "p2_b", "p2_atk", "p2_cast", *("p2_" + x for x in SWING)]

ROSE = mottle(["b98f8d", "d3aeaa", "e6cac4", "f4e4dd"], seed=41, f=.22, top=.16)
ROSED = mottle(["92696a", "ae8785", "c6a19c"], seed=42, f=.3)
ROSEL = mottle(["dcc0ba", "ecd8d1", "f7ebe5", "fffaf5"], seed=43, f=.25)
CRACK, WHITE, MASK, MASKD = flat("6d4540"), flat("f6f2f0"), mottle(["cfd3dc", "e2e5ea", "f3f4f6"], seed=44, f=.2), flat("9f8fa6")
SUN, SUNL = mottle(["d6c67c", "efe19c", "fbf4c6"], seed=45, f=.3), flat("fff6cf")
SKIN, SKIND = mottle(["d79c7d", "eab594", "f5cbab"], seed=46), flat("a5694f")
DRESS, DRESSD = mottle(["cfc4b4", "e6ddce", "f6f0e4"], seed=47), mottle(["a99c8b", "c1b5a3"], seed=48)
HAIR = mottle(["7b4a35", "9a6146", "b57a59"], seed=49, f=.5)
LEAF = mottle(["7f939a", "a3b6bb", "c6d5d7"], seed=50, f=.5)
nrm = lambda v: v / np.linalg.norm(v)  # noqa: E731


def cracked(base, seed, cut=.045):
    def f(p, n):
        v = np.abs(noise(p, .13, seed) - .5)
        return np.where((v < cut)[:, None] & (noise(p, .07, seed + 5) > .52)[:, None], hx("8a5f58"), base(p, n))
    return f


SKINGL = cracked(ROSE, 51)


def pane(c, r, h, dark=0):
    """Mirror pane: white cut edge, slanting streaks of light. Axes 0 and 1 span the pane."""
    a, b = hx("cdbabb") * (1 - dark), hx("e7dcdb") * (1 - dark)
    rim = hx("fbf8f6") * (1 - dark * .6)

    def f(p, n):
        q = (p - c) @ r
        edge = np.minimum(h[0] - np.abs(q[:, 0]), h[1] - np.abs(q[:, 1]))
        s = (q[:, 0] + q[:, 1] * .9 + 50) % 7.5
        col = np.where((s < 2.6)[:, None], b, a)
        col = np.where(((s > 4.2) & (s < 5.0))[:, None], (a + b) / 2, col)
        return np.where((edge < 1.15)[:, None], rim, col)
    return f


def glass(s, name, c, r, h, dark=0, glow=0):
    c = V3(*c)
    s.box(name, c, h, pane(s.at(c), s.base[0] @ r, h, dark), r, glow)


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    P = dict(p2=p2, k=k, st=st, y=7 + 1.6 * st)
    lean = {"atk_wind": rot(x=-6, y=-26), "atk_in": rot(x=2, y=4), "atk": rot(x=9, y=24), "cast": rot(x=-7)}.get(k, rot(x=1.5 * st))
    P["lean"], P["nod"] = lean, {"atk": -8, "atk_wind": 6, "cast": 7}.get(k, 0)
    rest = lambda x: (V3(16.5 * x, 60, -1.5), V3(20.0 * x + st, 50, -4), V3(.42 * x, -.9, -.10))  # noqa: E731
    if p2:
        rest = lambda x: (V3(17.5 * x, 63, -4), V3(24 * x, 56 + st, -10), V3(.74 * x, -.52, -.42))  # noqa: E731
    A = {1: rest(1), -1: rest(-1)}
    if k == "atk_wind":
        A[1] = (V3(17, 72, 10), V3(18, 78, 0), V3(-.05, .05, -1))
    if k == "atk_in":
        A[1] = (V3(17, 74, -4), V3(15, 76, -15), V3(-.08, -.05, -1))
    if k == "atk":
        A[1] = (V3(12, 75, -14), V3(7, 75, -27), V3(-.10, -.12, -1))
        A[-1] = (V3(-18, 64, 7), V3(-23, 56, 12), V3(-.55, -.7, .45))
    if k == "cast":
        A = {x: (V3(18 * x, 76, -2), V3(23 * x, 87, -6), V3(.32 * x, .93, -.15)) for x in (1, -1)}
    P["arm"] = A
    # halo of mirrors: spread angle, where the fan gathers in the thrust
    P["halo"] = {"atk_wind": -34, "atk_in": -12, "atk": 26, "cast": 0}.get(k, 4 * st)
    P["open"] = {"cast": 12, "atk": -6}.get(k, 2 * st)
    P["O"] = V3(0, (36 if p2 else 48) + P["y"], 5 if p2 else 0)
    return P


def up(P, q):
    """Torso space: origin at the waist."""
    return P["O"] + P["lean"] @ V3(q[0], q[1] - 48, q[2])


# ---------------------------------------------------------------------------------------------------- torso and head
def torso(s, P):
    with s.turn(P["lean"], (0, 0, 0), P["O"]):
        o = lambda y: y - 48  # noqa: E731
        s.box("hip0", (0, o(49), 0), (9.4, 1.6, 6.6), ROSEL)
        s.box("hip1", (0, o(52), 0), (8.4, 1.6, 5.9), ROSE)
        s.box("waist", (0, o(57), 0), (6.1, 4.6, 4.4), SKINGL)
        s.box("rib", (0, o(63), 0), (7.6, 2.8, 5.2), SKINGL)
        # breast plate: a stiff glass bodice, cut in facets
        s.box("bod", (0, o(70), 0), (9.6, 5.6, 6.0), SKINGL)
        for x, k in SIDE:
            s.box("fac" + k, (4.6 * x, o(69.5), -5.7), (4.4, 4.2, 1.5), ROSEL, rot(y=-8 * x))
            s.box("col" + k, (4.8 * x, o(76), -3.0), (4.5, 1.0, 2.6), ROSEL, rot(z=-8 * x))
            s.box("edge" + k, (7.4 * x, o(63), -3.2), (.9, 3.4, 1.7), ROSED, rot(z=-12 * x))
            s.box("bk" + k, (4.6 * x, o(69), 5.6), (4.2, 5.0, .9), ROSE, rot(y=6 * x))
        s.box("seam", (0, o(68.5), -7.0), (.7, 5.0, .6), ROSED)
        s.box("gem", (0, o(74.6), -6.6), (1.5, 1.5, .8), SUN, rot(z=45), glow=9)
        s.box("nk0", (0, o(77.6), 0), (4.2, 1.2, 3.8), ROSEL)
        s.box("nk1", (0, o(82), 0), (2.7, 4.6, 2.7), ROSE)
        s.box("nkr", (0, o(81.6), 0), (3.1, .6, 3.1), ROSED)
        h = V3(0, o(92), -1.2)
        with s.turn(rot(x=P["nod"]), (0, 0, 0), h):
            head(s, P)


def head(s, P):
    s.box("skull", (0, 1.4, 2.0), (6.3, 6.6, 5.4), ROSED if P["p2"] else ROSE)
    s.box("nape", (0, -5.0, 2.6), (4.2, 1.6, 3.6), ROSED)
    if P["p2"]:       # the face is hollow, its shards drift
        s.box("void", (0, .8, -3.2), (5.3, 5.4, .4), flat("4a2a28"))
        s.box("voidb", (.8, 1.4, -3.5), (3.4, 3.4, .3), flat("2d1716"))
    drift = 1 if P["p2"] else 0
    # five shards of mirror: brow r, brow l, cheek r, cheek l, chin; one of them blank
    sh = [("br", (3.0, 3.6), (2.8, 3.1), 0, (3.2, 2.6, -4.6), 14), ("bl", (-3.0, 3.6), (2.8, 3.1), 0, (-.3, .4, -.5), -4),
          ("cr", (3.1, -1.6), (2.7, 1.9), 0, (5.2, -1.6, -3.6), 30), ("cl", (-3.1, -1.6), (2.7, 1.9), 0, (-.4, 0, -.4), 5),
          ("ch", (0, -5.0), (3.3, 1.4), 0, (0, -.8, -.8), 0)]
    for i, (n, (x, y), (a, b), _, d, tw) in enumerate(sh):
        c = V3(x, y, -4.1) + V3(*d) * drift
        q = rot(z=tw * drift + (3 if x > 0 else -2) * (1 if abs(x) > .1 else 0), y=-(tw * .8) * drift)
        s.box("f" + n, c, (a - .12, b - .12, .8), MASK, q)
        fz = -.95
        if n in ("br", "bl"):
            sx = 1 if x > 0 else -1
            s.box("lid" + n, c + q @ V3(0, -1.0, fz), (1.7, .75, .25), MASKD, q @ rot(z=6 * sx if n == "br" else -14))
            s.box("eye" + n, c + q @ V3(-.1 * sx, -1.4, fz - .12), (1.2, .5, .22), flat("4e3d58") if n == "br" else SUN, q, glow=0 if n == "br" else 8)
            s.box("brow" + n, c + q @ V3(0, .8, fz), (1.8, .4, .25), MASKD, q @ rot(z=(-10 if n == "br" else 16) * sx))
        if n == "ch":
            s.box("mouth", c + q @ V3(.4, .7, fz), (1.3, .35, .25), flat("93707c"), q @ rot(z=-5))
        if n == "cr":
            s.box("tear", c + q @ V3(.2, .4, fz), (.35, 1.2, .2), WHITE, q)
    if not P["p2"]:   # cracks between them
        for i, (x, y, L, a) in enumerate(((.1, 4.0, 2.9, 4), (3.2, .8, 2.8, 97), (-3.2, .4, 2.8, 80), (1.8, -3.2, 2.3, 62), (-1.9, -3.3, 2.3, -60), (.2, -.8, 2.1, -20))):
            s.box(f"k{i}", (x, y, -4.8), (.32, L, .35), CRACK, rot(z=a))
    for x, k in SIDE:
        s.box("loc" + k, (6.4 * x, -.6, .4), (.9, 4.4, 2.4), ROSED)
        s.box("fr" + k, (3.0 * x, 8.0, -3.6), (3.2, 1.2, 1.6), ROSEL, rot(z=-14 * x, x=14))
    s.box("frm", (0, 8.8, -3.8), (1.5, 1.5, 1.6), ROSE, rot(x=16))
    # hair: a burst of cut glass rods
    i = 0
    for ring, (n, tilt, L, z) in enumerate(((9, 78, 9.0, 1.0), (8, 50, 11.0, 1.6), (7, 24, 12.6, 2.4), (6, -4, 11.0, 4.0), (5, -34, 9.0, 4.6))):
        for j in range(n):
            a = -84 + 168 * (j + (.5 if ring % 2 else 0) * .6) / (n - 1)
            if a > 92:
                continue
            q = rot(z=-a) @ rot(x=90 - tilt - 8)
            d = q @ V3(0, 1, 0)
            l = L * (1 + .16 * sin(i * 2.7))
            c = V3(0, 3.6, z) + d * (3.4 + l / 2)
            s.box(f"h{i}", c, (1.05, l / 2, 1.05), ROSE if i % 3 else ROSEL, q @ rot(y=20 * (i % 3)))
            s.box(f"ht{i}", c + d * (l / 2 + .2), (.75, .5, .75), WHITE, q @ rot(y=20 * (i % 3)))
            i += 1


# ---------------------------------------------------------------------------------------------------- arms
def arm(s, P, x):
    el, wr, d = P["arm"][x]
    el, wr = up(P, el), up(P, wr)
    d = nrm(P["lean"] @ d)
    sh = up(P, (11.0 * x, 73.5, 0))
    q = look(el - sh)
    s.box("pad", sh + V3(1.2 * x, 1.0, 0), (3.9, 4.0, 4.6), ROSEL, P["lean"] @ rot(z=-24 * x))
    s.box("padu", sh + V3(1.6 * x, 4.0, 0), (3.2, .9, 3.8), ROSE, P["lean"] @ rot(z=-24 * x))
    s.beam("up", sh, el, 2.5, 2.5, local(SKINGL, q, sh), over=.2)
    s.box("elb", el, (2.0, 2.0, 2.0), ROSED, q)
    q2 = look(wr - el)
    s.beam("fo", el + (wr - el) * .15, wr, 2.6, 2.6, local(SKINGL, q2, el), over=0)
    s.box("cuff", wr - (wr - el) * .12, (3.4, 3.4, .9), ROSEL, q2)
    # the prism: hexagon rod with a point of sunlight
    L = 25.0
    r = look(d)
    lit = P["k"] in ("atk", "atk_in", "cast") and (x > 0 or P["k"] == "cast")
    for j in range(3):
        qq = r @ rot(z=60 * j)
        s.box(f"rod{j}", wr + d * (L * .42), (3.7, 2.13, L * .42), ROSEL if j else ROSE, qq)
        s.box(f"tip{j}", wr + d * (L * .84 + 2.0), (3.0, 1.73, 2.6), SUN, qq, glow=13 if lit else 7)
        s.box(f"tip2{j}", wr + d * (L * .84 + 6.2), (1.9, 1.1, 2.4), SUN, qq, glow=14 if lit else 9)
        s.box(f"tip3{j}", wr + d * (L * .84 + 9.8), (.8, .46, 1.9), SUNL, qq, glow=15)
    s.box("glint", wr + d * (L * .38) + r @ V3(0, 0, 0), (.6, 3.0, L * .38), WHITE, r @ rot(z=30))
    fin = r @ rot(y=0) @ rot(z=35 * x)
    glass(s, "fin", wr + d * 5.5 + fin @ V3(0, 4.3, 0), fin @ rot(x=90) @ rot(z=16 * x), V3(4.2, 5.4, .55))


# ---------------------------------------------------------------------------------------------------- skirt
def skirt(s, P):
    y0 = P["y"]
    sw = 3 * P["st"]
    if not P["p2"]:
        lag = {"atk_wind": rot(x=4, y=-10), "atk_in": rot(x=8), "atk": rot(x=15, y=10), "cast": rot(x=-3)}.get(P["k"], rot(x=1.2 * P["st"]))
        top = V3(0, y0 + 47, 0)
        with s.turn(lag, (0, 0, 0), top):
            s.box("core", (0, -9, 0), (7.6, 10, 7.6), ROSED, rot(y=22.5))
            s.box("core2", (0, -24, 0), (12.5, 10, 12.5), ROSED, rot(y=22.5))
            for t, (y1, r1, y2, r2, w, off) in enumerate(((0, 8.4, -14, 15.4, 5.4, 22.5), (-13.0, 14.0, -32, 22.0, 7.5, 0), (-31, 20.5, -39.5, 30.5, 7.3, 0))):
                for i in range(8):
                    a = 45 * i + off
                    q = rot(y=a)
                    A, B = q @ V3(0, y1, -r1), q @ V3(0, y2, -r2 - (1.4 * sin(i * 1.7) if t == 2 else 0) - (sw * .5 if t == 2 and i % 2 else 0))
                    n = nrm(np.cross(q @ V3(1, 0, 0), B - A))
                    r = np.stack([q @ V3(1, 0, 0), nrm(A - B), np.cross(q @ V3(1, 0, 0), nrm(A - B))], 1)
                    h = V3(w, np.linalg.norm(B - A) / 2 + .6, .8)
                    glass(s, f"p{t}{i}", (A + B) / 2 + n * (.5 if i % 2 else 0), r, h, dark=.05 * (i % 2))
            s.box("belt", (0, 1.2, 0), (9.0, 1.2, 9.0), ROSEL, rot(y=22.5))
        return
    # phase 2: the flower opens upwards
    c = V3(0, y0 + 8, 0)
    s.box("cup", c + V3(0, -3.5, 0), (13, 2.5, 13), ROSED)
    s.box("cup2", c + V3(0, -3.5, 0), (13, 2.4, 13), ROSED, rot(y=45))
    s.box("cup3", c + V3(0, -6.4, 0), (7, 1.6, 7), ROSED, rot(y=22.5))
    op = P["open"]
    for t, (r1, y1, tilt, L, w, off) in enumerate(((13, 0, 50, 13.5, 8.2, 22.5), (15, -2.4, 68, 13.0, 8.6, 0), (12, 2.0, 27, 12.0, 6.6, 0))):
        for i in range(8):
            a = 45 * i + off
            if t == 2 and i in (3, 4, 5, 0):
                if i == 0:
                    continue
            tl = tilt + op + 5 * sin(i * 2.1 + t)
            if (t, i) in ((0, 0), (0, 7), (1, 0)):     # the front ones lie low: the girl shows
                tl += 24 if t == 0 else 12
            r = rot(y=a) @ rot(x=-tl)
            o = c + rot(y=a) @ V3(0, y1, -r1)
            glass(s, f"q{t}{i}", o + r @ V3(0, L, 0), r, V3(w, L, .85), dark=.04 * (i % 2))
    for i in range(9):                    # frozen flowers
        a = rad(40 * i + 14)
        f = c + V3(12.2 * sin(a), 3.0 + 1.5 * sin(i * 2), -12.2 * cos(a))
        s.beam(f"st{i}", c + V3(9 * sin(a), -1, -9 * cos(a)), f, .5, .5, LEAF)
        for j in range(3):
            s.box(f"fl{i}{j}", f + V3(0, .7, 0), (2.5, .35, 1.0), WHITE, rot(y=60 * j + 17 * i) @ rot(z=0))
        s.box(f"fp{i}", f + V3(0, 1.5, 0), (.8, .7, .8), SUN, glow=8)
        s.box(f"lf{i}", f + V3(1.6 * cos(a), -1.8, 1.6 * sin(a)), (.4, 1.9, 1.2), LEAF, rot(y=40 * i, z=24))
    girl(s, c + V3(0, 6.4, -4.0))


def girl(s, o):
    """She lies curled on her side in a plain dress, asleep."""
    b = lambda n, p, h, m, q=np.eye(3): s.box("g" + n, o + V3(*p), h, m, q)  # noqa: E731
    b("body", (0.5, 1.6, 1.6), (5.2, 2.7, 3.2), DRESS, rot(z=16, y=10))
    b("skirt", (5.8, 1.0, 0), (4.4, 2.9, 4.6), DRESS, rot(z=-6, y=26))
    b("hem", (8.4, .8, -3.2), (3.4, 2.5, 1.2), DRESSD, rot(z=-6, y=26))
    b("sash", (2.6, 1.8, .9), (.9, 3.0, 3.6), DRESSD, rot(z=10, y=14))
    b("shin", (4.4, -.2, -4.6), (4.6, 1.3, 1.4), SKIN, rot(y=14))
    b("foot", (-.6, -.4, -5.4), (1.4, 1.0, 1.9), SKIND, rot(y=20))
    b("armu", (-3.4, 3.6, -1.4), (1.3, 1.3, 3.2), DRESS, rot(x=-16, y=22))
    b("arml", (-4.8, 2.2, -5.0), (3.0, 1.05, 1.1), SKIN, rot(y=-24, z=12))
    q = rot(z=52, y=14)
    h = V3(-7.0, 4.4, -.6)
    b("head", h, (3.6, 3.5, 3.5), SKIN, q)
    b("hair", h + q @ V3(0, 1.4, 1.0), (4.0, 2.7, 3.5), HAIR, q)
    b("hairb", h + q @ V3(0, -1.6, 2.7), (3.9, 3.4, 1.4), HAIR, q)
    b("fringe", h + q @ V3(0, 2.4, -3.0), (3.9, 1.4, .8), HAIR, q)
    for x, k in SIDE:
        b("eye" + k, h + q @ V3(1.5 * x, -.1, -3.55), (.9, .28, .2), SKIND, q)


# ---------------------------------------------------------------------------------------------------- halo
def halo(s, P):
    c = V3(0, P["y"] + 66, 13.5)
    k = P["k"]
    if P["p2"]:          # the mirrors join the flower as its outermost petals
        for i in range(10):
            a = 36 * i + 18
            r = rot(y=a) @ rot(x=-(80 + P["open"] * .6))
            o = V3(0, P["y"] + 3.5, 0) + rot(y=a) @ V3(0, 0, -20)
            glass(s, f"m{'rl'[i // 5]}{i % 5}", o + r @ V3(0, 11, 0), r, V3((3.6, 3.2, 4.2, 3.1, 3.4)[i % 5] * 1.5, (7.0, 5.4, 7.4, 5.4, 6.2)[i % 5] * 1.25, .7), glow=5 if k in ("atk", "cast") else 0)
        return
    for x, sd in SIDE:
        for i, (a, r, w, h) in enumerate(((33, 26, 3.6, 7.0), (58, 27, 3.2, 5.4), (84, 28, 4.2, 7.4), (112, 25.5, 3.1, 5.4), (138, 24, 3.4, 6.2))):
            ang = (a * x + P["halo"])
            if k in ("atk", "atk_in") and x > 0:      # his right-hand fan follows the lance
                f = 1 if k == "atk" else .45
                p = V3(9 + 3.2 * i, 8 - 5.5 * i, 9 - 12 * i) * f + V3(r * sin(rad(ang)), r * cos(rad(ang)), 0) * (1 - f)
                q = rot(y=62 * f) @ rot(z=-ang)
            else:
                p = V3(r * sin(rad(ang)), r * cos(rad(ang)), -2.4 * abs(sin(rad(ang))))
                q = rot(y=-12 * x) @ rot(z=-ang)
            glass(s, f"m{sd}{i}", c + p, q, V3(w, h, .7), glow=5 if k in ("atk", "cast") else 0)


if __name__ == "__main__":
    make(ID, "03_dunes.yml", SCALE, {f"{ID}_body_rm": torso, f"{ID}_armr_rm": lambda s, P: arm(s, P, 1), f"{ID}_arml_rm": lambda s, P: arm(s, P, -1),
                                     f"{ID}_skirt_rm": skirt, f"{ID}_halo_rm": halo}, FRAMES, pose)
