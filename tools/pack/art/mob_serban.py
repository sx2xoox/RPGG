#!/usr/bin/env python3
"""Archbishop Serban, who puts sounds out, and the six hands that leave him (docs/modules/mob_remake.md §10.8).

    python3 tools/pack/art/mob_serban.py && python3 tools/pack/art/mob_finish.py serban

Concept: docs/concepts/bosses/07_servan_*.webp. Phase 2: every hand comes off his face, there is nothing under it.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import IRON, make, mottle
from mob_round import SIDE, V3, flat, look, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID = "archbishop_serban"
SCALE, SMALL = 2.7, .72
SWING = ["atk_wind", "atk_in"]
FRAMES = ["", "a", "b", "atk", "cast", *SWING, "p2", "p2_a", "p2_b", "p2_atk", "p2_cast", *("p2_" + x for x in SWING)]

CLOTH = mottle(["130f17", "1c1721", "27202d", "322939"], seed=71, f=.24, top=.14)
CLOTHD = mottle(["0d0a11", "15111a", "1e1824"], seed=72, f=.3)
STOLE = mottle(["2b1f31", "3a2b41", "4a3851"], seed=73, f=.35, top=.1)
TRIM = mottle(["3b2a44", "523c5c", "644b6e"], seed=74, f=.4)
SKIN = mottle(["bd957a", "d5b094", "e5c6aa", "f0d8bf"], seed=75, f=.3, top=.16)
HAIR = mottle(["a9945a", "cdbd83", "e3d8a4", "f1eac0"], seed=76, f=.45, top=.2)
HAIRD = mottle(["8c7746", "b09c62", "cbb97e"], seed=77, f=.5)
SNUFF = mottle(["111113", "1b1b1e", "28282b", "37373a"], seed=78, f=.35, top=.18)
WAX = mottle(["c9bd88", "e2d9ac", "f3edcb"], seed=79, f=.4, top=.12)
PIPE = mottle(["3d3a35", "57534b", "716c61", "8a8476"], seed=80, f=.18, top=.1)
GOLD = mottle(["6b4a17", "a87a26", "d3a43f"], seed=81, f=.5)
PALE, BLACK, VIO, FLAME = flat("b9a3a8"), flat("09070b"), flat("7d3fc4"), flat("c79bff")
nrm = lambda v: V3(*v) / np.linalg.norm(V3(*v))  # noqa: E731


def hand(s, name, wrist, d, palm, size, curl=8, spread=9, mirror=1, fingers=(1, 1, 1, 1), thumb=30, paint=SKIN):
    """Hand from the wrist along d, the palm facing ``palm``."""
    y = -nrm(d)
    z = -(V3(*palm) - y * (y @ V3(*palm)))
    z = z / np.linalg.norm(z)
    r = np.stack([np.cross(y, z), y, z], 1)
    s.hand(name, V3(*wrist) - y * 1.5 * size, r, paint, curl, spread, size, None, fingers, thumb, mirror)
    return V3(*wrist) - y * 1.5 * size


def sleeve(s, n, sh, el, wr, w=2.9):
    s.box(n + "sh", sh, (w + .5, w + .5, w + .5), CLOTH, look(el - sh))
    s.beam(n + "u", sh, el, w, w, CLOTH, over=.8)
    s.box(n + "el", el, (w + .1, w + .1, w + .1), CLOTHD, look(wr - el))
    s.beam(n + "f", el, wr, w - .2, w - .2, CLOTH, over=.4)
    d = nrm(wr - el)
    s.box(n + "c", wr - d * .8, (w + .25, w + .25, 1.0), TRIM, look(d))


def staff(s, n, foot, d, L=80, size=1.0):
    """Candle snuffer: iron pole, and the stepped bell that comes down over flames."""
    d, foot = nrm(d), V3(*foot)
    q, r8 = look(d), look(d) @ rot(z=45)
    at = lambda t: foot + d * t * size  # noqa: E731
    b = lambda k, t, w, h, m=SNUFF, r=q: s.box(n + k, at(t), (w * size, w * size, h * size), m, r)  # noqa: E731
    b("pole", L / 2, 1.15, L / 2)
    b("foot", 1.2, 2.1, 1.3)
    b("nk", L - 1, 2.0, 1.4)
    b("nk2", L + 1.6, 1.3, 1.6)
    for i, w in enumerate((2.2, 3.2, 4.1, 5.0, 5.9)):
        t = L + 4 + 2.6 * i
        b(f"b{i}", t, w, 1.5)
        b(f"o{i}", t, w * .82, 1.4, IRON, r8)
    b("rim", L + 16.8, 7.0, .8)
    b("in", L + 17.7, 6.0, .15, BLACK)
    b("gl", L + 17.75, 2.6, .16, VIO)


# ---------------------------------------------------------------------------------------------------- pose
def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    lean = {"atk_wind": -7, "atk_in": 5, "atk": 13, "cast": -5}.get(k, 0)
    if p2:
        lean *= .6
    return dict(p2=p2, k=k, st=st, R=rot(x=-lean, y={"atk_wind": -12, "atk": 14}.get(k, 0) * (not p2)),
                O=V3(0, 39 + .5 * abs(st), {"atk": -1.5}.get(k, 0)))


def turned(s, P):
    return s.turn(P["R"], (0, 0, 0), P["O"] - P["R"] @ V3(0, 39, 0))


def T(P, q):
    return P["O"] + P["R"] @ (V3(*q) - V3(0, 39, 0))


# ---------------------------------------------------------------------------------------------------- robe
def robe(s, P):
    st, k = P["st"], P["k"]
    for x, sd in SIDE:
        s.box("ft" + sd, (4.6 * x, .9, -1.0 - 3.2 * st * x), (2.9, .95, 5.6), BLACK)
    dz = -1.2 * (k == "atk")
    s.box("plat", (0, 3.4, dz), (11.6, 1.5, 8.8), STOLE)
    s.box("plat2", (0, 4.4, dz), (12.0, .5, 9.2), TRIM)
    s.box("plgl", (0, 1.75, dz), (10.6, .15, 7.8), VIO, glow=8)
    # the skirt narrows upward in three storeys; folds stand off it
    for i, (y, w, d) in enumerate(((10.5, 9.9, 6.9), (21.5, 9.6, 6.5), (32.5, 9.2, 6.2))):
        s.box(f"sk{i}", (0, y, dz * (1 - i / 3)), (w, 6.0, d), CLOTH)
    for x, sd in SIDE:
        for i, (px, w) in enumerate(((1.5, 1.2), (8.4, 1.5))):
            s.box(f"fo{sd}{i}", (px * x, 21.5, -6.7 + dz * .5), (w, 16.6, .7), CLOTHD if i == 0 else CLOTH, rot(z=1.0 * x))
        s.box(f"fs{sd}", (9.7 * x, 20.5, 1.0), (.7, 15.5, 2.0), CLOTHD)
        s.box(f"fb{sd}", (4.6 * x, 21, 6.7), (1.6, 16, .7), CLOTHD)
    s.box("slit", (0, 20.5, -6.75 + dz * .5), (.22, 10.0, .25), VIO, glow=9)
    # candles round the hem, burnt to every length
    n = 0
    for face in range(4):
        m = 7 if face % 2 == 0 else 4
        for i in range(m):
            u = (i + .5 + .16 * sin(n * 3.1)) / m * 2 - 1
            p = {0: (10.6 * u, -7.9), 2: (10.6 * u, 7.9), 1: (10.7, 7.0 * u), 3: (-10.7, 7.0 * u)}[face]
            h = 1.1 + 1.5 * abs(sin(n * 2.4 + .8)) + (1.1 if abs(u) > .8 else 0)
            w = .78 + .2 * (n % 2)
            c = V3(p[0], 4.6 + h, p[1] + dz)
            s.box(f"cd{n}", c, (w, h, w), WAX, rot(y=17 * n))
            s.box(f"cr{n}", c + V3(.3, -h * .5, -.5 if face == 0 else .5), (w * .55, h * .5, w * .8), WAX)
            s.box(f"wk{n}", c + V3(0, h + .5, 0), (.22, .7, .22), BLACK)
            if n % 3 == 0:
                s.box(f"fl{n}", c + V3(0, h + 1.5, 0), (.42, .75, .42), FLAME, rot(y=45), glow=13)
            n += 1
    with turned(s, P):
        s.box("belt", (0, 40.2, 0), (9.0, 1.6, 6.4), STOLE)
        s.box("tor", (0, 50.5, 0), (8.7, 9.6, 5.8), CLOTH)
        s.box("chest", (0, 54.5, -.8), (8.0, 4.4, 5.8), CLOTH, rot(x=4))
        s.box("sho", (0, 59.6, .4), (8.2, 1.5, 5.4), CLOTH)
        for i in range(8):
            s.box(f"bt{i}", (0, 57.5 - 2.1 * i, -6.75 + .1 * i), (.42, .42, .4), TRIM)
        s.box("seam", (.9, 50.0, -6.2), (.2, 8.6, .45), CLOTHD)
        s.box("col", (0, 61.6, -.3), (4.4, 1.8, 4.2), CLOTHD)
        s.box("colw", (0, 61.7, -4.4), (1.4, 1.2, .35), PALE)
    # the stole hangs free of the body
    sw = {"atk": 9, "atk_in": 5, "atk_wind": -5, "cast": -3}.get(k, 0)
    for x, sd in SIDE:
        top = T(P, (5.6 * x, 60.6, -5.6))
        mid = T(P, (6.1 * x, 41, -7.3))
        lo = mid + rot(x=-sw - 2.5 * st * x) @ V3(.5 * x, -20.5, -.5)
        m2 = (mid + lo) / 2 + V3(0, 0, -.5)
        s.strip("sto" + sd, [T(P, (5.2 * x, 61.4, 3.5)), top, mid, m2, lo], 2.35, .45, STOLE, TRIM, ew=.35)
        q = look(lo - m2)
        for j in (-1, 0, 1):
            s.box(f"stp{sd}{j}", lo + V3(1.45 * j, .3, -.3), (.55, .6, .5), PALE)
            s.box(f"stf{sd}{j}", lo + V3(1.45 * j, -.9, -.1), (.45, .9, .3), STOLE)
        s.box(f"stgl{sd}", (mid + lo) / 2 + V3(-2.5 * x, 0, .5), (.18, 7.0, .25), VIO, rot(x=-sw), glow=9)


# ---------------------------------------------------------------------------------------------------- head and pipes
def head(s, P):
    p2, k = P["p2"], P["k"]
    nod = {"atk_wind": 10, "atk_in": -4, "atk": -10, "cast": 8}.get(k, -3)
    with turned(s, P):
        s.box("nk", (0, 63, .2), (2.3, 2.6, 2.3), SKIN)
        with s.turn(rot(x=nod, z=2.0 * P["st"]), (0, 0, 0), V3(0, 64, 0)):
            s.box("hd", (0, 6.0, -.4), (4.9, 5.4, 4.8), SKIN)
            s.box("chin", (0, .9, -1.4), (3.4, 1.0, 3.4), SKIN)
            if p2:                                  # nothing under the hands, not even a crease
                s.box("face", (0, 5.0, -5.2), (4.3, 5.2, .7), SKIN)
            else:
                s.box("nose", (0, 5.2, -5.7), (.8, 1.7, .8), SKIN)
            s.box("cap", (0, 11.4, 0), (5.7, 1.7, 5.6), HAIR)
            s.box("cap2", (0, 13.0, 0), (4.6, .5, 4.5), HAIR)
            s.box("bk", (0, 6.6, 3.9), (5.6, 5.4, 1.8), HAIR)
            for x, sd in SIDE:
                s.box("sd" + sd, (5.2 * x, 7.6, .6), (.75, 4.2, 4.6), HAIR)
            # bowl cut: locks of uneven length, over the eyes, drawn aside in the middle once the hands are gone
            for i in range(9):
                u = i - 4
                L = (3.3 + .7 * abs(sin(i * 2.1)) + (.9 if abs(u) == 4 else 0)) if not p2 else (.9 + .26 * abs(u) ** 1.9)
                s.box(f"fr{i}", (1.28 * u, 11.0 - L, -5.6 - .15 * (i % 2)), (.72, L, .6), HAIR if i % 2 else HAIRD, rot(z=-1.6 * u))
            for x, sd in SIDE:
                for i in range(6):
                    L = 3.6 + .9 * abs(sin(i * 1.7 + x)) + .35 * i
                    s.box(f"sl{sd}{i}", (5.75 * x, 10.6 - L, -4.6 + 1.7 * i), (.6, L, .85), HAIRD if i % 2 else HAIR)
            for i in range(7):
                L = 5.6 + .8 * abs(sin(i * 1.9))
                s.box(f"bl{i}", (-4.8 + 1.6 * i, 11 - L, 5.7), (.82, L, .6), HAIR if i % 2 else HAIRD)
        # organ pipes strapped to his back
        for i, (h, lo) in enumerate(((64, 43), (70, 41), (75, 39.5), (80, 38), (76.5, 39), (71, 42), (66, 44))):
            x, z = (i - 3) * 2.3, 8.3 + (.9 if i % 2 else 0)
            s.box(f"pp{i}", (x, (h + lo) / 2, z), (1.08, (h - lo) / 2, 1.08), PIPE)
            s.box(f"pq{i}", (x, (h + lo) / 2, z), (.82, (h - lo) / 2 - .1, .82), PIPE, rot(y=45))
            s.box(f"pg{i}", (x, h - .8, z), (1.3, .9, 1.3), GOLD)
            s.box(f"ph{i}", (x, h - 4.6, z), (1.25, .45, 1.25), GOLD)
            s.box(f"po{i}", (x, h + .12, z), (.7, .1, .7), BLACK)
            s.box(f"pm{i}", (x, lo + 5, z + 1.1), (.55, .7, .2), BLACK)
        for i in range(4):
            s.box(f"ps{i}", (0, 44.5 + 3.6 * i, 7.6), (8.6 + .2 * (i % 2), .95, 2.6), STOLE, rot(z=(-1) ** i * 4))


# ---------------------------------------------------------------------------------------------------- the six arms
LONG = (.91, 1.06, 1.0, .9)


def arms_up(s, P):
    """The pair over his ears, and the hand over his mouth."""
    if P["p2"]:
        return wheel(s, P, (0, 1))
    for x, sd in SIDE:
        press = 1.0 if P["k"] in ("atk", "cast") else 0
        sh, el, wr = T(P, (7.6 * x, 57.5, 2.2)), T(P, (18.0 * x, 60.5 + press + P["st"] * x * .4, 2.6)), T(P, (9.2 * x, 64.6, -.6))
        sleeve(s, "e" + sd, sh, el, wr, 2.6)
        hand(s, "eh" + sd, wr, P["R"] @ V3(-.12 * x, 1, -.05), P["R"] @ V3(-x, -.1, 0), 2.05, 9, 4, mirror=x)
    sh, el, wr = T(P, (-7.8, 54.5, -2.8)), T(P, (-11.6, 53.2, -11.0)), T(P, (-4.6, 63.2, -9.6))
    sleeve(s, "m", sh, el, wr, 2.6)
    hand(s, "mh", wr, P["R"] @ V3(1, .42, .12), P["R"] @ V3(.1, 0, 1), 2.25, 14, 7, mirror=1, thumb=48)


def arms_low(s, P):
    """The blessing hand; two hands on the snuffer."""
    k, st = P["k"], P["st"]
    if P["p2"]:
        return wheel(s, P, (2,))
    up = {"cast": 9, "atk_wind": 3, "atk": -3}.get(k, 0)
    sh, el, wr = T(P, (-8.0, 55.5, 1.0)), T(P, (-20.5, 51.0 + up * .5, -2.0)), T(P, (-23.0, 63.5 + up, -4.0))
    sleeve(s, "b", sh, el, wr, 2.6)
    hand(s, "bh", wr, P["R"] @ V3(-.06, 1, 0), P["R"] @ V3(0, 0, -1), 2.45, 7, 4, mirror=1, thumb=20, fingers=(1.05, 1, .45, .45))
    for j in (2, 3):
        s.box(f"bk{j}", wr + P["R"] @ V3(-(j - 1.5) * 1.7, 7.0, -1.6), (.78, .8, 1.2), SKIN, P["R"] @ rot(x=-24))
    foot, d, a, b = {
        "atk_wind": (T(P, (24, 46, 10)), V3(-.42, .55, .72), 27, 11),
        "atk_in": (T(P, (17, 50, 6)), V3(-.22, .62, -.75), 27, 11),
        "atk": (T(P, (11, 55, 3)), V3(-.10, -.34, -.93), 27, 12),
        "cast": (V3(16.5, 8, -12), V3(0, 1, -.02), 47, 34),
    }.get(k, (V3(17.0, 0, -9.0 + 1.5 * st), V3(0, 1, 0), 47, 35))
    d = nrm(d)
    staff(s, "st", foot, d)
    for n, x, t, sh in (("r", 1, a, (8.4, 53.5, 0)), ("l", -1, b, (-7.6, 47.0, -3.0))):
        sh, h = T(P, sh), foot + d * t
        el = (sh + h) / 2 + P["R"] @ (V3(6, -6.5, 4.5) if x > 0 else V3(-3.5, -5.5, -5.5))
        wr = h + nrm(el - h) * 4.0
        sleeve(s, "s" + n, sh, el, wr, 2.6)
        s.fist("sf" + n, h, el, d if x > 0 else -d, SKIN, 2.3)


def wheel(s, P, rows):
    """All six open, like spokes; ribbons of the torn robe between them."""
    k, st = P["k"], P["st"]
    for i in rows:
        a0 = (40, 4, -36)[i]
        for x, sd in SIDE:
            a = a0 + {"cast": 24 - 6 * i, "atk_wind": 12, "atk": -8, "atk_in": 2}.get(k, 3 * st * (-1) ** i)
            f = {"atk": 1.15, "atk_in": .75, "atk_wind": -.25}.get(k, .18)      # how far they close in front
            d1 = nrm(V3(x * cos(rad(a * .7)), sin(rad(a * .7)), -f * .5))
            d2 = nrm(V3(x * cos(rad(a * 1.15 + 6)) * (1 - .45 * max(0, f - .3)), sin(rad(a * 1.15 + 6)), -f))
            sh = T(P, (7.6 * x, 57.5 - 4.0 * i, 1.5 - 1.5 * i))
            el, n = sh + d1 * 14, f"w{i}{sd}"
            wr = el + d2 * 13
            sleeve(s, n, sh, el, wr, 2.6)
            hand(s, n + "h", wr, d2, V3(-x * max(0, f - .4) * 1.5, 0, -1), 2.45, 6, 15, mirror=x, thumb=44)
    if 1 in rows:
        for x, sd in SIDE:
            for i, (y, a, L) in enumerate(((60, 48, 17), (52, -18, 20), (46, -48, 19))):
                p, pts = T(P, (6.5 * x, y, 5.2)), []
                for j in range(5):
                    q = rad(a - 9 * j + 16 * sin(j * 1.9 + i + st))
                    pts.append(p.copy())
                    p = p + V3(x * cos(q), sin(q), .16) * L / 3.4
                s.strip(f"rb{sd}{i}", pts, [1.5, 1.4, 1.2, 1.2, .8], .3, STOLE)


def tatters(s, P):
    """What is left at his shoulders while the hands are away: six empty sleeves."""
    for i in range(3):
        for x, sd in SIDE:
            sh = T(P, (7.8 * x, 57.5 - 4.4 * i, 1.8 - 1.5 * i))
            d = nrm(V3(x * (.9 - .22 * i), -.75 - .2 * i, .12 + .1 * P["st"] * x - .5 * (P["k"] == "atk")))
            s.box(f"t{i}{sd}s", sh, (3.1, 3.1, 3.1), CLOTH, look(d))
            pts = [sh, sh + d * 6, sh + d * 11.5 + V3(0, -1.5, 0), sh + d * 15 + V3(0, -5, 0), sh + d * 16 + V3(0, -10, 0)]
            s.strip(f"t{i}{sd}", pts, [2.7, 2.6, 2.1, 1.3, 1.0], 1.0, CLOTH, TRIM)
            s.box(f"t{i}{sd}g", sh + d * 7, (1.6, 1.6, .8), VIO, look(d), glow=9)


# ---------------------------------------------------------------------------------------------------- the hands that walk
def bishop(kind):
    """Two arms and, for a head, the hand itself on its blond wrist."""
    def draw(s, P):
        k, st = P["k"], P["st"]
        with turned(s, P):
            s.box("cw", (0, 62.4, -3.6), (2.0, 1.5, 1.0), PALE)
            with s.turn(rot(x={"atk": -16, "atk_wind": 12, "cast": 9}.get(k, 0), z=3 * st), (0, 0, 0), V3(0, 62.5, 0)):
                s.box("wr", (0, 3.6, 0), (3.6, 4.0, 3.0), SKIN)
                for i in range(12):                      # his hair grows round the wrist like a beard
                    a = rad(30 * i)
                    L = 2.6 + 1.5 * abs(sin(i * 2.3))
                    s.box(f"hb{i}", (3.9 * sin(a), 5.6 - L * .4, 3.4 * cos(a)), (1.15, L, .7), HAIR if i % 2 else HAIRD, rot(y=30 * i))
                c, up, back = (0, 5.6, 0), (0, 1, 0), (0, 0, 1)
                if kind == "ear":
                    hand(s, "H", c, up, back, 5.7, 7, 3.4, thumb=14, fingers=LONG)
                elif kind == "hush":
                    hand(s, "H", c, up, (0, 0, -1), 5.5, 10, 3.2, thumb=16, fingers=LONG)
                elif kind == "bless":
                    hand(s, "H", c, up, (0, 0, -1), 5.4, 5, 3, fingers=(1.05, 1.0, .5, .5), thumb=40)
                    for j in (2, 3):
                        s.box(f"cu{j}", ((j - 1.5) * 3.7, 23.2, -3.4), (1.7, 1.6, 2.6), SKIN, rot(x=-24))
                else:
                    hand(s, "H", c, up, (0, 0, -1), 5.6, 128, 1, thumb=40)
        low = lambda x: (T(P, (8.2 * x, 56, 0)), T(P, (11.2 * x, 45, 1.5 - 2 * st * x)), T(P, (12.2 * x, 33.5, -1.5 - 4 * st * x)))  # noqa: E731
        free = [1, -1]
        if kind == "ear":
            for x in free:
                if k in ("atk_wind", "atk_in", "atk"):            # the clap
                    w = {"atk_wind": 24, "atk_in": 15, "atk": 4.5}[k]
                    sh, el, wr = T(P, (8.2 * x, 56, 0)), T(P, (min(17, w + 7) * x, 53, -7)), T(P, (w * x, 57, -18))
                    pal, d = V3(-x, 0, 0), V3(-.1 * x, .25, -1)
                else:
                    sh, el, wr = T(P, (8.2 * x, 56, 0)), T(P, (20 * x, 62, 0)), T(P, (9.6 * x, 71, -.5))
                    pal, d = V3(-x, -.2, 0), V3(-.3 * x, 1, 0)
                sleeve(s, f"a{x}", sh, el, wr)
                hand(s, f"h{x}", wr, P["R"] @ d, P["R"] @ pal, 2.6, 10, 6, mirror=x)
            return
        if kind == "hush":
            sh, el = T(P, (8.2, 56, 0)), T(P, (12.5, 50, -9))
            wr = T(P, {"atk": (3, 62, -24), "atk_in": (3, 64, -19), "atk_wind": (9, 70, -8)}.get(k, (3.4, 63.6, -12.5)))
            sleeve(s, "a", sh, el, wr)
            hand(s, "h", wr, P["R"] @ (V3(-.12, 1, -.1) if k not in ("atk", "atk_in") else V3(-.1, .75, -.7)), P["R"] @ V3(-1, 0, .3), 2.6, 100, 4, mirror=1)
            t = wr + (P["R"] @ V3(-.3, 1, 0)) * 4
            s.beam("idx", t, t + P["R"] @ V3(-.5, 8.2, .3), .8, .8, SKIN)
            free = [-1]
        if kind == "bless":
            up = {"cast": 6, "atk_wind": 6, "atk": -4}.get(k, 0)
            sh, el, wr = T(P, (-8.2, 56, 0)), T(P, (-17, 49 + up, -4)), T(P, (-17.5, 61 + up, -9))
            sleeve(s, "a", sh, el, wr)
            hand(s, "h", wr, P["R"] @ V3(0, 1, -.1 - .5 * (k == "atk")), P["R"] @ V3(0, 0, -1), 2.6, 8, 5, mirror=1)
            free = [1]
        if kind == "snuff":
            foot, d, a, b = {"atk_wind": (T(P, (17, 50, 9)), V3(-.3, .75, .6), 24, 9), "atk_in": (T(P, (13, 52, 4)), V3(-.2, .6, -.77), 24, 9),
                             "atk": (T(P, (9, 54, 0)), V3(-.1, -.42, -.9), 24, 10),
                             "cast": (V3(15, 7, -10), V3(0, 1, 0), 46, 33)}.get(k, (V3(15.5, 0, -8 + 1.5 * st), V3(0, 1, 0), 46, 34))
            d = nrm(d)
            staff(s, "st", foot, d, 74)
            for x, t in ((1, a), (-1, b)):
                sh, h = T(P, (8.2 * x, 56 if x > 0 else 53, 0 if x > 0 else -2)), foot + d * t
                el = (sh + h) / 2 + P["R"] @ (V3(6, -6, 4) if x > 0 else V3(-4, -5.5, -5))
                wr = h + nrm(el - h) * 4.2
                sleeve(s, f"a{x}", sh, el, wr)
                s.fist(f"h{x}", h, el, d if x > 0 else -d, SKIN, 2.4)
            free = []
        for x in free:
            sh, el, wr = low(x)
            sleeve(s, f"l{x}", sh, el, wr)
            hand(s, f"lh{x}", wr, V3(0, -1, -.15), V3(-x, 0, 0), 2.5, 60, 4, mirror=-x)
    return draw


def main():
    n = lambda x: f"{ID}_{x}_rm"  # noqa: E731
    f = "07_belfry.yml"
    at = make(ID, f, SCALE, {n("robe"): robe, n("head"): head, n("armsu"): arms_up, n("armsl"): arms_low}, FRAMES, pose)
    one = FRAMES[:7]
    make("serban_hollow", f, SCALE, {"serban_hollow_rm": tatters, "serban_bare_rm": lambda s, P: head(s, {**P, "p2": True})}, one, pose, (),
         share={n("robe"): at[n("robe")]})
    for kind in ("ear", "hush", "bless", "snuff"):
        make(f"serban_{kind}", f, SCALE, {f"serban_{kind}_rm": bishop(kind)}, one, pose, (), share={n("robe"): at[n("robe")]})


if __name__ == "__main__":
    main()
