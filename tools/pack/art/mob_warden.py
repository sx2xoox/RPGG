#!/usr/bin/env python3
"""The Crypt Veteran (docs/modules/mob_remake.md §10.17).

    python3 tools/pack/art/mob_warden.py && python3 tools/pack/art/mob_finish.py rift_crypt_warden

Concept: docs/concepts/bosses/16_crypt_veteran_*.webp at three times a player: an old gravedigger with a spade and a coffin
lid for a shield. Phase 2: ice has grown out of his back and half the lid is gone.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import make, mottle
from mob_round import SIDE, V3, flat, hx, look, noise, ramp, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID, F, SCALE = "rift_crypt_warden", "12_rift_guardians.yml", 2.8
SWING = ["atk_wind", "atk_in"]
ONE = ["", "a", "b", "atk", "cast", *SWING]
FRAMES = [*ONE, *("p2" + ("_" + x if x else "") for x in ONE)]

WOOL = [hx(c) for c in ("544c40", "665c4e", "776c5c")]
SKIN = mottle(["8f5f45", "ab765a", "c08c6e", "cf9f82"], seed=100, f=.3, top=.1)
SKIND = mottle(["6c4231", "84543e", "996650"], seed=101, f=.4, top=.1)
HAIR = mottle(["a9abab", "c9cccb", "e3e5e3", "f6f7f5"], seed=102, f=.5, top=.12)
SNOW = mottle(["bcd6e2", "dbe9ef", "f1f7f9", "ffffff"], seed=103, f=.6, top=.3)
ICE = mottle(["6fa9c6", "93c7de", "bbe2ef", "e4f6fb"], seed=104, f=.35, top=.2)
FELT = mottle(["4b463e", "605a50", "756e61"], seed=105, f=.7, top=.16)
TROUS = mottle(["33352a", "45483a", "575a49"], seed=106, f=.5, top=.1)
BOOT = mottle(["2f1e18", "46302a", "5c4236"], seed=107, f=.6, top=.16)
BELT = mottle(["331a10", "4b281a", "613826"], seed=108, f=.7, top=.14)
WOOD = mottle(["41240f", "5c3617", "784a22", "8c5a2c"], seed=109, f=.55, top=.12)
WOODD = mottle(["2b170a", "3d2310", "50301a"], seed=110, f=.6, top=.1)
STEEL = mottle(["55534f", "6c6a66", "85827d", "9b9893"], seed=111, f=.6, top=.16)
KEY = mottle(["55503c", "6e684f", "8a8265"], seed=112, f=.9, top=.2)
INK, LAMP, LAMP2 = flat("1c1a1d"), flat("f7c93a"), flat("fff3b0")


def plaid(c, r, ph=0.0):
    """Checked wool, the lines running with the cloth."""
    c = V3(*c)

    def paint(p, n):
        q = (p - c) @ r
        base = ramp(.15 + .7 * noise(q, .5, 9) + .12 * n[1], WOOL)
        k = int(np.argmax(np.abs(n @ r)))
        for i in range(3):
            if i != k:
                line = np.abs((q[:, i] + ph + 60) % 6.4 - 3.2) < .52
                base = np.where(line[:, None], base * .66 + hx("3a2c20") * .10, base)
        return base
    return paint


def wool(s, n, c, h, r=None, ph=0.0):
    r = rot() if r is None else r
    s.box(n, c, h, plaid(c, r, ph), r)


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    lean = {"atk_wind": 9, "atk_in": -8, "atk": -26, "cast": 3}.get(k, -3) - (5 if p2 else 0)
    tw = {"atk_wind": 20, "atk_in": 4, "atk": -22}.get(k, 5 * st)
    low = {"atk": 6, "atk_wind": 1, "atk_in": 3}.get(k, 0) + (2.5 if p2 else 0)
    return dict(p2=p2, k=k, st=st, R=rot(x=lean, y=tw, z=2 * st), O=V3(0, 47 - low + .8 * abs(st), {"atk": -4, "atk_wind": 2}.get(k, 0)))


HIP = V3(0, 47, 0)


def T(P, q):
    return P["O"] + P["R"] @ (V3(*q) - HIP)


def torso(s, P):
    q = P["R"]
    wool(s, "ch", T(P, (0, 70.6, .4)), (13.2, 9.6, 8.4), q)
    wool(s, "be", T(P, (0, 55.6, -.4)), (13.8, 6.2, 9.4), q)
    s.box("bt", T(P, (0, 47.6, -.4)), (14.4, 2.1, 10.0), BELT, q)
    s.box("bk", T(P, (0, 47.6, -10.7)), (3.2, 2.5, .6), STEEL, q)
    s.box("bl", T(P, (0, 47.6, -11.2)), (1.7, 1.1, .5), BELT, q)
    for i in (-1, 1):                                            # open collar
        s.beam(f"co{i}", T(P, (7.5 * i, 80, -5.0)), T(P, (1.2 * i, 66, -9.3)), 2.2, .7, plaid(T(P, (4 * i, 73, -7)), q, 1))
        s.box(f"cn{i}", T(P, (6.6 * i, 81, 1)), (1.4, 3.0, 7.2), FELT, q @ rot(z=-10 * i))
    wool(s, "pk", T(P, (7.6, 60.5, -10.0)), (3.9, 3.8, 1.0), q, 2)
    wool(s, "pf", T(P, (7.6, 64.0, -10.4)), (4.2, 1.1, 1.0), q, 2)
    for i in range(4):
        s.box(f"bu{i}", T(P, (.8, 64 - 4.2 * i, -10.0)), (.6, .6, .5), INK, q)
    # snow that never slid off
    s.box("sn", T(P, (0, 79.6, 2.2)), (13.0, 2.0, 7.6), SNOW, q)
    for i in range(9):
        x = -12 + 3 * i
        L = (4.4, 6.2, 3.6, 7.0, 5.2, 7.6, 4.0, 6.0, 4.6)[i]
        s.box(f"sb{i}", T(P, (x, 80.5 - L, 9.0)), (1.55, L, .8), SNOW, q)
        if i in (0, 1, 7, 8):
            s.box(f"sf{i}", T(P, (x, 80.5 - L * .75, -8.3)), (1.55, L * .75, .8), SNOW, q)
    # the skirt of the coat, split in front
    sw = P["st"] * 5
    for x, d in SIDE:
        r = q @ rot(z=5 * x, x=-4 + sw * x)
        a = T(P, (7.6 * x, 46.5, -10.4))
        wool(s, "kf" + d, a + r @ V3(.6 * x, -10.2, -1.2), (6.7, 10.4, 1.3), r)
        r = q @ rot(z=7 * x)
        wool(s, "ks" + d, T(P, (13.6 * x, 46.5, -.4)) + r @ V3(0, -10.2, 0), (1.3, 10.4, 10.6), r)
        r = q @ rot(z=3 * x, x=6 - sw * x)
        wool(s, "kb" + d, T(P, (7.0 * x, 46.5, 8.4)) + r @ V3(0, -10.4, 0), (6.9, 10.6, 1.3), r)
    for i in range(4):                                           # keys at the hip
        r = q @ rot(z=-14 + 10 * i + 3 * P["st"], x=-6)
        a = T(P, (13.2 - 2.0 * i, 45.5, -11.2))
        s.beam(f"k{i}", a, a + r @ V3(0, -7.5 - (i % 2) * 1.6, 0), .55, .55, KEY)
        s.box(f"kr{i}", a, (1.0, 1.2, .5), KEY, r)
        s.box(f"kt{i}", a + r @ V3(1.0, -7 - (i % 2) * 1.6, 0), (1.1, 1.0, .45), KEY, r)
    for i in range(2):                                           # tags of those he has counted
        a = T(P, (-5.5 - 3.4 * i, 45, 11.0))
        s.beam(f"tg{i}", a, a + V3(0, -3.6, .4), .3, .3, STEEL)
        s.box(f"th{i}", a + V3(0, -5.6 - i, .5), (1.3, 2.0, .4), HAIR, rot(z=9 - 16 * i))
    if P["p2"]:
        for i, (x, y, z, L, w, rx, rz) in enumerate(((3, 77, 8, 15, 4.0, 34, -10), (9.5, 73, 8, 11, 3.0, 40, -38), (-4, 76, 8, 10, 2.8, 42, 16), (12, 66, 7, 9, 2.4, 60, -58), (-9.5, 72, 8, 7.5, 2.2, 50, 40), (4, 66, 9, 8, 2.4, 70, -20))):
            r = q @ rot(z=rz) @ rot(x=rx)
            a = T(P, (x, y, z))
            s.box(f"ic{i}", a + r @ V3(0, L * .5, 0), (w, L * .62, w), ICE, r @ rot(y=20 * i), 3)
            s.box(f"id{i}", a + r @ V3(0, L * 1.18, 0), (w * .62, L * .16, w * .62), ICE, r @ rot(y=20 * i), 3)
        for i, (x, y) in enumerate(((7, 57.4), (-6.5, 60.5), (2.6, 54.5), (-9.4, 54), (10.5, 66), (-3.6, 66.8))):
            s.box(f"ip{i}", T(P, (x, y, -9.9 - .3 * (i % 2))), (2.6 - .3 * (i % 3), 1.7, .9), ICE, q @ rot(z=20 * i - 40), 2)


def head(s, P):
    k = P["k"]
    q = P["R"] @ rot(x=-P.get("up", 0) + {"atk": 16, "cast": 10, "atk_in": 6}.get(k, 4), y={"atk_wind": -16, "atk": 14}.get(k, -5 * P["st"]))
    c = T(P, (0, 80, -2.4))
    b = lambda n, p, h, paint, r=None, g=0: s.box(n, c + q @ V3(*p), h, paint, q if r is None else q @ r, g)  # noqa: E731
    b("nk", (0, -.5, 1.5), (4.6, 2.4, 4.6), SKIND)
    b("hd", (0, 5.6, 0), (7.4, 5.8, 7.0), SKIN)
    b("bk", (0, 5.0, 4.4), (7.7, 4.6, 3.4), HAIR)
    for x, d in SIDE:
        b("ea" + d, (7.8 * x, 5.4, -.6), (.9, 1.9, 1.4), SKIND)
        b("so" + d, (3.4 * x, 6.4, -7.0), (2.5, 1.5, .5), SKIND)
        b("ew" + d, (3.5 * x, 6.3, -7.3), (1.7, .75, .5), HAIR)
        b("ey" + d, (3.1 * x, 6.3, -7.6), (.75, .75, .45), INK)
        b("br" + d, (3.7 * x, 8.4, -7.5), (2.7, .85, 1.0), HAIR, rot(z=9 * x))
        b("st" + d, (7.6 * x, 6.2, -4.6), (.7, 5.8, 1.1), BELT)
        b("sb" + d, (6.7 * x, 1.4, -4.8), (1.6, 3.6, 2.8), HAIR)
        b("mu" + d, (2.7 * x, 2.7, -8.1), (2.8, 1.1, 1.1), HAIR, rot(z=13 * x))
        b("ck" + d, (4.6 * x, 4.2, -7.0), (1.7, 1.0, .6), SKIN)
    b("no", (0, 4.9, -8.3), (1.35, 1.9, 1.5), SKIN)
    b("nt", (0, 3.8, -8.9), (1.7, 1.0, 1.3), SKIND)
    b("mo", (0, 1.3, -7.6), (2.0, .55, .6), SKIND)
    sway = {"a": 4, "b": -4, "atk": -16, "atk_wind": 8}.get(k, 0)
    for j, (z, w, n, L) in enumerate(((-7.4, 6.4, 7, 13.5), (-5.8, 7.0, 7, 10.5), (-8.4, 4.2, 5, 11.0))):
        for i in range(n):
            x = -w + 2 * w * i / (n - 1)
            l = L * (1 - .45 * (x / (w + 1)) ** 2) * (.88 + .08 * ((i * 3 + j) % 4))
            r = rot(z=-1.6 * x * .4, x=-4 + sway)
            p = V3(x, (.6 if j < 2 else .2) + .5 * abs(x) / w, z)
            b(f"bd{j}{i}", p + r @ V3(0, -l / 2, 0), (w / n * 1.12, l / 2, .95), HAIR, r)
    # helmet and lamp
    b("hr", (0, 10.9, 0), (10.6, .7, 10.4), FELT)
    b("hs", (0, 10.4, 0), (11.2, .4, 8.4), STEEL)
    for i, (y, w, h) in enumerate(((13.0, 8.5, 1.9), (15.9, 7.7, 1.3), (17.9, 6.1, .9), (19.2, 3.8, .6))):
        b(f"hh{i}", (0, y, 0), (w, h, w * .98), FELT, rot(y=0))
    b("hb", (0, 12.0, 0), (8.8, .8, 8.6), BELT)
    b("lm", (0, 14.6, -9.2), (2.3, 2.9, 1.3), KEY)
    b("ll", (0, 14.6, -10.4), (1.5, 1.9, .6), LAMP, None, 15)
    b("li", (0, 14.7, -10.8), (.8, 1.1, .5), LAMP2, None, 15)


def legs(s, P):
    k, st = P["k"], P["st"]
    wide = {"atk": 3.5, "atk_wind": 2.5, "atk_in": 3}.get(k, 0) + (2.5 if P["p2"] else 0)
    for x, d in SIDE:
        f = V3((8.2 + wide) * x, 3.4 if st * x < 0 else 0, -8.5 * st * x + (-1 if k != "atk" else 8 * x))
        hip = T(P, (6.6 * x, 45, 0))
        kn = (hip + f + V3(0, 14, 0)) / 2 + V3(0, 1.5, -3.2 - (2 if P["p2"] else 0))
        s.beam("th" + d, hip, kn, 6.6, 7.2, TROUS, over=2)
        s.beam("sh" + d, kn, f + V3(0, 13, 1), 6.2, 6.6, TROUS, over=1.5)
        s.box("kp" + d, kn + V3(1.0 * x, 0, -6.4), (3.6, 3.4, .9), TROUS, look(f - kn) @ rot(x=90))
        s.box("bo" + d, f + V3(0, 9.6, 1), (5.7, 6.4, 6.0), BOOT)
        s.box("bc" + d, f + V3(0, 15.2, 1), (6.2, 1.2, 6.5), BOOT)
        s.box("bf" + d, f + V3(0, 3.0, -3.2), (5.9, 3.0, 9.2), BOOT)
        s.box("bs" + d, f + V3(0, .7, -3.2), (6.3, .7, 9.6), INK)
        for i in range(3):
            s.box(f"la{d}{i}", f + V3(0, 7.4 + 2.6 * i, -5.3), (3.4, .5, .5), BELT)


def spade(s, h, d, face, grip=10.0):
    """d points to the blade; face is the way its hollow looks."""
    d = d / np.linalg.norm(d)
    x = np.cross(d, V3(*face))
    x /= np.linalg.norm(x)
    q = np.stack([x, d, np.cross(x, d)], 1)
    at = lambda y, a=0, z=0: h + q @ V3(a, y, z)  # noqa: E731
    s.beam("ss", at(-grip), at(34), 1.25, 1.25, WOOD)
    for i in (-1, 1):
        s.box(f"sg{i}", at(-grip - 3, 2.6 * i), (.8, 3.0, .9), STEEL, q)
    s.box("sh", at(-grip - 6), (3.4, .9, 1.0), STEEL, q)
    s.box("si", at(-grip - .2), (3.0, .9, 1.0), STEEL, q)
    s.box("sc", at(34, 0, 0), (1.8, 5.0, 1.7), STEEL, q)
    for i, (y, w, l) in enumerate(((41.2, 6.4, 2.4), (47, 6.8, 4.0), (52.8, 5.8, 2.2), (56, 4.2, 1.4), (58, 2.2, .9))):
        s.box(f"sb{i}", at(y, 0, 0), (w, l, .55), STEEL, q)
    for i in (-1, 1):
        s.box(f"sl{i}", at(46.6, 6.8 * i, .8), (.55, 6.0, .9), STEEL, q)
    s.box("sr", at(46, 0, -.7), (1.0, 6.5, .5), KEY, q)


EDGES = ((-7.6, 34.5), (7.6, 34.5), (14, 13.2), (8.2, -34.5), (-8.2, -34.5), (-14, 13.2))


def plank(x, top=True):
    a = abs(x)
    if top:
        return 34.5 if a <= 7.6 else 34.5 - 21.3 * (a - 7.6) / 6.4
    return -34.5 if a <= 8.2 else -34.5 + 47.7 * (a - 8.2) / 5.8


def lid(s, c, q, broken=False, n="", k=1.0):
    """A coffin lid in the plane of q's x and y; -z is its outside."""
    put = lambda m, p, h, paint, r=None: s.box(n + m, c + q @ (V3(*p) * k), V3(*h) * k, paint, q if r is None else q @ r)  # noqa: E731
    for i in range(8):
        x = -12.25 + 3.5 * i
        t, b = min(plank(x), plank(x)), plank(x, False)
        if broken and i > 2:                                     # snapped off, splinters standing
            t = min(t, (6, -1, 5, -7, -4)[i - 3])
        put(f"p{i}", (x, (t + b) / 2, 0), (1.72, (t - b) / 2, .8), WOOD if i % 2 else WOODD)
        if broken and i > 2:
            put(f"sp{i}", (x - .6, t + 1.6, 0), (.6, 2.0, .6), WOOD, rot(z=8 * (i % 3) - 8))
    for i in range(6):
        a, b = V3(*EDGES[i], 0), V3(*EDGES[(i + 1) % 6], 0)
        if broken and i == 0:
            b = a * .7 + b * .3
        if broken and i == 1:
            a = a * .1 + b * .9
        s.beam(f"{n}e{i}", c + q @ (a * k), c + q @ (b * k), 1.35 * k, 1.5 * k, STEEL, over=.8)
    put("v", (0, -11 if broken else 0, -1.0), (1.35, 23 if broken else 34, .8), STEEL)
    put("h0", (-9 if broken else 0, 13.2, -1.05), (4.4 if broken else 13.4, 1.4, .8), STEEL)
    put("h1", (0, -12, -1.05), (11.0, 1.4, .8), STEEL)
    if not broken:
        put("bo", (0, 13.2, -1.7), (2.3, 2.3, .8), STEEL)
    for i, (x, y) in enumerate(((0, 28), (0, 3), (0, -5), (0, -22), (0, -29), (-8, -12), (8, -12), (-10, 13.2))):
        put(f"n{i}", (x, y - (0 if y < 9 or not broken or x else 60), -1.9), (.55, .55, .4), INK)


def arm(s, n, a, e, h, q, grip):
    u, v = look(e - a) @ rot(x=90), look(h - e) @ rot(x=90)
    L, M = np.linalg.norm(e - a) / 2, np.linalg.norm(h - e) / 2
    wool(s, n + "u", (a + e) / 2, (5.3, L + 2.4, 5.6), u, 1)
    wool(s, n + "f", e + (h - e) * .42, (4.7, M * .95, 4.9), v, 2)
    wool(s, n + "c", e + (h - e) * .80, (5.2, 1.6, 5.4), v, 3)
    s.box(n + "h", h, (3.4, 3.5, 3.6), SKIN, grip)
    for i in range(4):
        s.box(f"{n}i{i}", h + grip @ V3(0, -2.6 + 1.75 * i, -3.7), (3.6, .72, .9), SKIND if i % 2 else SKIN, grip)
    s.box(n + "s", a + u @ V3(0, 2.6, 0), (5.9, 1.6, 6.1), SNOW, u)
    for i in range(4):
        r = u @ rot(y=90 * i)
        for j in (-1, 0, 1):
            s.box(f"{n}w{i}{j}", a + r @ V3(3.6 * j, 1.5 - ((i + j) % 3) * 1.1, -5.9), (1.7, 3.0, .6), SNOW, r)


def arms(s, P):
    k, st = P["k"], P["st"]
    a = T(P, (17.2, 74, 0))
    if k == "atk":
        h, d = T(P, (8, 55, -26)), V3(-.25, -.42, -1)
    elif k == "atk_wind":
        h, d = T(P, (25, 87, 8)), V3(-.35, .75, .75)
    elif k == "atk_in":
        h, d = T(P, (19, 78, -18)), V3(-.2, .55, -.9)
    elif k == "cast":
        h, d = T(P, (22, 66, -15)), V3(0, -1, -.12)
    elif P["p2"]:
        h, d = T(P, (22, 50, -10 - 3 * st)), V3(-.75, -.5, -.6)
    else:
        h, d = T(P, (20.5, 56.5, -13 - 3 * st)), V3(-.30, .86, .42)
    e = (a + h) / 2 + P["R"] @ V3(4.5, -6, 5.5)
    spade(s, h, d, (0, 0, -1) if abs(d[2]) < .7 else (0, 1, 0), 9 if k != "cast" else 15)
    arm(s, "r", a, e, h, P["R"], look(d) @ rot(x=90) @ rot(y=60))
    a = T(P, (-17.2, 74, 0))
    if k == "atk":
        h, q = T(P, (-24, 58, -10)), P["R"] @ rot(y=26, x=8)
    elif k == "atk_wind":
        h, q = T(P, (-16, 58, -19)), P["R"] @ rot(y=-12, z=-8)
    elif k == "cast":
        h, q = T(P, (-19, 60, -19)), P["R"] @ rot(x=-6)
    elif P["p2"]:
        h, q = T(P, (-24, 53, -13 + 3 * st)), P["R"] @ rot(y=24, z=-14, x=6)
    else:
        h, q = T(P, (-20.5, 54, -15 + 3 * st)), P["R"] @ rot(y=8, z=-3 + 2 * st, x=2)
    e = (a + h) / 2 + P["R"] @ V3(-4.0, -6, 5)
    arm(s, "l", a, e, h, P["R"], q)
    lid(s, h + q @ V3(0, -8.5, -6.2), q, P["p2"])
    for i in (-1, 1):
        s.box(f"lg{i}", h + q @ V3(0, 4.6 * i, -3.0), (.8, .8, 2.8), INK, q)
    s.box("lh", h + q @ V3(0, 0, -.4), (.9, 5.0, .9), INK, q)


if __name__ == "__main__":
    n = lambda x: f"{ID}_{x}_rm"  # noqa: E731
    make(ID, F, SCALE, {n("body"): torso, n("head"): head, n("arms"): arms, n("legs"): legs}, FRAMES, pose, texel=.9)
