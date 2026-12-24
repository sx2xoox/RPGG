#!/usr/bin/env python3
"""The Cathedral Conductor (docs/modules/mob_remake.md §10.19).

    python3 tools/pack/art/mob_conductor.py && python3 tools/pack/art/mob_finish.py rift_choir_conductor

Concept: docs/concepts/bosses/18_conductor_*.webp at three times a player. The six hoods of the choir are props
(mob_props.py, mob/rule/ConductorRule.java), since each of them has to open its own mouth. Phase 2: four arms, no baton.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import make, mottle
from mob_round import SIDE, V3, flat, hx, look, noise, rot
from mob_tailor import bend

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID, F, SCALE = "rift_choir_conductor", "12_rift_guardians.yml", 1.5
SWING = ["atk_wind", "atk_in"]
ONE = ["", "a", "b", "atk", "cast", *SWING]
FRAMES = [*ONE, *("p2" + ("_" + x if x else "") for x in ONE)]

COAT = mottle(["17141c", "221e29", "2e2936", "3c3646"], seed=130, f=.32, top=.16)
COATD = mottle(["100e14", "1a171f", "25212b"], seed=131, f=.35, top=.12)
VEST = mottle(["26222c", "37313e", "474050"], seed=132, f=.5, top=.12)
SKIN = mottle(["9c7468", "b98d7e", "cda294", "dbb5a7"], seed=133, f=.3, top=.1)
SKIND = mottle(["6f4d47", "8a635a", "a37a6e"], seed=134, f=.4, top=.1)
BAND = mottle(["9a9058", "b8ad72", "cfc68c"], seed=135, f=.5, top=.12)
BATON = mottle(["5d6058", "7b7e73", "999c8e"], seed=136, f=.6, top=.16)
TOOTH, BLACK, SHOE = flat("d9cda0"), flat("08070a"), mottle(["121014", "1f1c22", "302c34"], seed=137, f=.7, top=.3)


def sheet(c, r):
    """A page of music: five lines, then a gap, with a few notes left on it."""
    def paint(p, n):
        q = (p - c) @ r
        v = (q[:, 1] + 60) % 9.0
        line = (v < 6.6) & (v % 2.2 < .8)
        note = (noise(q, .8, 5) > .80) & (v < 7)
        base = hx("c9b678") * (.86 + .24 * noise(q, .3, 6))[:, None]
        return np.where((line | note)[:, None], hx("5d4d2c"), base)
    return paint


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    lean = {"atk_wind": -4, "atk_in": -18, "atk": -30, "cast": -4}.get(k, -14)
    tw = {"atk_wind": 20, "atk_in": 2, "atk": -20, "cast": 0}.get(k, 4 * st)
    return dict(p2=p2, k=k, st=st, R=rot(x=lean, y=tw, z=1.8 * st), O=V3(0, 50 - {"atk": 5, "atk_in": 2}.get(k, 0) + .7 * abs(st), {"atk": 1}.get(k, 4)))


HIP = V3(0, 50, 0)


def T(P, q):
    return P["O"] + P["R"] @ (V3(*q) - HIP)


def body(s, P):
    q = P["R"]
    st, k = P["st"], P["k"]
    b = lambda n, p, h, paint, r=None: s.box(n, T(P, p), h, paint, q if r is None else q @ r)  # noqa: E731
    b("pe", (0, 51, 0), (8.0, 4.4, 5.6), COATD)
    b("ab", (0, 59, .4), (8.0, 6.0, 5.6), COAT)
    u = rot(x=-12)                                               # the shoulders stoop farther than the back
    b("ch", (0, 71, -.6), (9.8, 8.6, 6.6), COAT, u)
    b("sh", (0, 79.4, -2.6), (11.8, 2.8, 6.2), COATD, u)
    b("ve", (0, 58.8, -5.4), (5.0, 5.8, .8), VEST)
    for i in range(3):
        b(f"bt{i}", (0, 62 - 3.6 * i, -6.4), (.6, .6, .4), BATON)
    for x, d in SIDE:
        b("la" + d, (6.4 * x, 70, -7.4), (2.2, 8.4, .8), COATD, u @ rot(z=-9 * x))
        b("lb" + d, (6.8 * x, 58.6, -5.8), (2.0, 5.4, .8), COATD, rot(z=9 * x))
        b("pt" + d, (4.6 * x, 51.4, -6.0), (2.9, 1.7, .7), VEST, rot(z=-24 * x))
    # sheet music tucked under the chin
    for i, (x, y, w, h, rz, z) in enumerate(((-4.4, 67.6, 4.4, 7.4, 9, -8.6), (4.4, 67.8, 4.4, 7.2, -9, -8.9), (0, 65.6, 3.8, 7.6, 2, -9.6), (-1.6, 70, 3.6, 5.8, -6, -10.0))):
        r = q @ u @ rot(z=rz, x=-3 * i)
        c = T(P, (x, y, z))
        s.box(f"sm{i}", c, (w, h, .4), sheet(c, r), r)
        for j in range(3):
            s.box(f"sn{i}{j}", c + r @ V3(-w * .6 + w * .6 * j, -h - .6 - .6 * ((i + j) % 2), 0), (w * .26, 1.1, .4), sheet(c, r), r)
    # tails, long enough to drag
    sw = {"atk": 14, "atk_wind": -8, "cast": 4}.get(k, 0)
    for x, d in SIDE:
        for j, (dx, w) in enumerate(((2.6, 2.7), (7.4, 2.5))):
            p = T(P, (dx * x, 57 - j, 6.2 - .6 * j))
            for i in range(6):
                a = (4, 6, 9, 16, 34, 70)[i] + sw * (i / 5) * (1 if i < 4 else .2) + 3 * st * x
                e = p + rot(z=(2.4 + 1.6 * j) * x * (1 + .3 * i)) @ rot(x=-a) @ V3(0, -(12, 11, 10.5, 9.5, 8, 9)[i], 0)
                e[1] = max(e[1], .9 + .2 * j)
                s.beam(f"t{d}{j}{i}", p, e, w + .28 * i, .8, COAT if (i + j) % 2 else COATD, over=.5)
                p = e
            for m in range(3):
                f = p + V3((-1.9 + 1.9 * m) + .6 * x, 0, 3.4 + (m % 2) * 1.4)
                s.beam(f"tt{d}{j}{m}", p + V3(-1.7 + 1.7 * m, 0, -.5), f, .85, .5, COATD)


def head(s, P):
    k = P["k"]
    n0, c = T(P, (0, 81.5, -6)), T(P, (0, 88 if k in ("cast", "atk_wind") else 86.5, -13.5 if k not in ("cast", "atk_wind") else -10))
    s.beam("nk", n0, c + V3(0, 1, 1), 3.4, 3.4, SKIN, over=1)
    s.beam("nl", n0 + V3(0, -2, -.4), c + V3(0, -3, -1), 1.5, 2.4, SKIND)
    q = rot(y={"atk_wind": 14, "atk": -12}.get(k, 5 * P["st"]), x={"cast": 13, "atk_wind": 8, "atk": -14, "atk_in": -6}.get(k, 5), z=2 * P["st"])
    o = {"cast": 26, "atk": 20, "atk_wind": 14, "atk_in": 18}.get(k, 13)
    b = lambda n, p, h, paint, r=None: s.box(n, c + q @ V3(*p), h, paint, q if r is None else q @ r)  # noqa: E731
    b("sk", (0, 6.4, 0), (5.7, 4.6, 6.6), SKIN)
    b("sc", (0, 11.0, .2), (4.8, .8, 5.6), SKIN)
    for i, (y, w) in enumerate(((7.4, 6.1), (5.2, 6.3), (3.0, 6.1))):
        b(f"bd{i}", (0, y, -.1), (w, 1.05, 7.0), BAND)
    b("bk", (0, 5.2, 7.3), (1.7, 1.5, .8), BAND)
    for i in (-1, 1):
        b(f"be{i}", (1.4 * i, 1.6, 7.8), (.9, 3.6, .5), BAND, rot(z=14 * i))
    b("no", (0, 3.0, -7.3), (1.3, 1.6, .9), BAND)
    b("ul", (0, 1.3, -.9), (5.2, .9, 5.8), SKIN)
    for i in range(5):
        b(f"tu{i}", (-3.4 + 1.7 * i, .3, -6.2), (.62, .8, .5), TOOTH)
    b("mo", (0, -2.0, .8), (4.2, 3.6 + o * .1, 4.0), BLACK)
    h = q @ rot(x=-o)                                            # a jaw that hangs much too far
    j = c + q @ V3(0, 1.0, 3.6)
    J = lambda n, p, hh, paint: s.box(n, j + h @ V3(*p), hh, paint, h)  # noqa: E731
    J("jb", (0, -8.2, -5.2), (4.7, 1.3, 4.8), SKIN)
    J("jc", (0, -8.6, -9.4), (3.4, 1.7, 1.1), SKIN)
    J("jt", (0, -6.6, -4.6), (2.8, .5, 3.6), SKIND)
    for x, d in SIDE:
        J("js" + d, (4.6 * x, -4.4, -2.4), (.9, 4.6, 2.5), SKIN)
        J("jk" + d, (4.4 * x, -3.6, -4.8), (.5, 3.2, .8), SKIND)
    for i in range(5):
        J(f"tl{i}", (-3.4 + 1.7 * i, -6.4, -9.4), (.62, .9, .5), TOOTH)


def legs(s, P):
    k, st = P["k"], P["st"]
    wide = {"atk": 2.5, "atk_wind": 1.5}.get(k, 0) + (1.5 if P["p2"] else 0)
    for x, d in SIDE:
        hip = T(P, (4.6 * x, 49, 0))
        f = V3((6.4 + wide) * x, 5 + (3.6 if st * x < 0 else 0), -9 * st * x + 2 + (-7 * x if k == "atk" else 0))
        kn, f = bend(hip, f, 23.5, 23, (.1 * x, 0, -1))
        s.beam("th" + d, hip, kn, 4.3, 4.7, COATD, over=1.4)
        s.beam("sh" + d, kn, f, 3.8, 4.1, COAT, over=1.4)
        s.box("cu" + d, f + V3(0, .6, 0), (4.4, 1.0, 4.7), COATD)
        s.box("fo" + d, f + V3(0, -3.0, -3.0), (3.5, 1.9, 7.6), SHOE)
        s.box("fs" + d, f + V3(0, -4.5, -3.0), (3.8, .5, 8.0), BLACK)
        s.box("fl" + d, f + V3(0, -.8, -4.6), (2.2, .4, 2.4), COATD)


def hand(s, n, h, q, spread=1.0, curl=16, side=1):
    """Long fingers down q's -y, palm to -z; side is where the thumb goes (+1: +x)."""
    s.box(n + "p", h + q @ V3(0, -2.6, 0), (2.9, 3.2, 1.5), SKIN, q)
    for i in range(4):
        x = -2.1 + 1.4 * i
        r = q @ rot(z=x * 7 * spread, x=curl * .6)
        a = h + q @ V3(x, -5.4, 0)
        for j, L in enumerate((3.6, 3.0, 2.4)):
            L *= (.9, 1.06, 1.1, .92)[i]
            b = a + r @ V3(0, -L, 0)
            s.beam(f"{n}f{i}{j}", a, b, .78 - .08 * j, .82 - .08 * j, SKIND if j == 1 else SKIN, over=.35)
            a, r = b, r @ rot(x=curl)
    a = h + q @ V3(2.6 * side, -1.6, -.4)
    r = q @ rot(z=42 * side, x=curl * .5)
    b = a + r @ V3(0, -3.6, 0)
    s.beam(n + "ta", a, b, .9, .9, SKIN, over=.4)
    s.beam(n + "tb", b, b + r @ rot(z=-22 * side, x=curl) @ V3(0, -3, 0), .78, .78, SKIND, over=.3)


def fist(s, n, h, q):
    s.box(n + "p", h, (2.6, 3.0, 2.4), SKIN, q)
    for i in range(4):
        s.box(f"{n}i{i}", h + q @ V3(-1.0, -2.2 + 1.5 * i, -2.7), (2.6, .62, .8), SKIND if i % 2 else SKIN, q)


def arm(s, n, a, h, to, q, back=False):
    e, h = bend(a, h, 21, 22, to)
    c = COATD if back else COAT
    s.beam(n + "u", a, e, 3.7, 3.9, c, over=1.6)
    s.beam(n + "f", e, h, 3.1, 3.3, COATD if not back else COAT, over=.4)
    v = look(h - e) @ rot(x=90)
    s.box(n + "c", h + v @ V3(0, 0, 0), (3.7, 1.2, 3.9), c, v)
    return h - v @ V3(0, 0, 0), v


def arms(s, P):
    k, st, R = P["k"], P["st"], P["R"]
    a = T(P, (12.2, 78.6, -3))
    if k == "atk":
        h, to, q = V3(12, 50, -32), (1, .4, .2), rot(x=70, y=16)
    elif k == "atk_wind":
        h, to, q = V3(29, 101, 2), (1, -.6, .2), rot(x=170, z=-16)
    elif k == "atk_in":
        h, to, q = V3(21, 84, -28), (1, -.4, 0), rot(x=110, z=-6)
    elif k == "cast":
        h, to, q = V3(35, 94, -11), (.6, -1, .3), rot(x=160, z=-30)
    elif P["p2"]:
        h, to, q = V3(38, 86 + 2 * st, -14), (.3, -1, .4), rot(x=150, z=-52)
    else:
        h, to, q = V3(19.5, 43.5, -9 - 5 * st), (.45, 0, 1), rot(x=10, z=3)
    w, v = arm(s, "r", a, h, to, q)
    if P["p2"]:
        hand(s, "rh", w, q, 1.4, 20, -1)
    else:
        d = {"atk": V3(-.1, -.4, -1), "atk_wind": V3(-.3, 1, .35), "atk_in": V3(-.2, .5, -1), "cast": V3(-.35, 1, -.25)}.get(k, V3(-.26, -.5, -1))
        d = d / np.linalg.norm(d)
        g = w + v @ V3(0, 3.6, 0)
        fist(s, "rg", g, look(d) @ rot(x=90))
        s.beam("ba", g - d * 8, g + d * 20, 1.15, 1.15, BATON, over=0)
        s.beam("bb", g + d * 20, g + d * 44, .95, .95, BATON, over=0)
        s.beam("bc", g + d * 22, g + d * 24, 1.4, 1.4, BLACK, over=0)
        for i in range(3):
            s.beam(f"bs{i}", g + d * 43.4, g + d * (45 + i) + V3(.8 * i - .8, .5 * (i % 2), 0), .4, .4, BATON, over=0)
    a = T(P, (-12.2, 78.6, -3))
    if k == "atk":
        h, to, q = V3(-24, 66, -18), (-1, 0, .6), rot(x=60, z=10)
    elif k == "atk_wind":
        h, to, q = V3(-26, 74, -20), (-1, -.4, .4), rot(x=80, z=10)
    elif k == "atk_in":
        h, to, q = V3(-24, 78, -20), (-1, -.4, .4), rot(x=100, z=12)
    elif k == "cast":
        h, to, q = V3(-33, 96, -12), (-.6, -1, .3), rot(x=164, z=30)
    elif P["p2"]:
        h, to, q = V3(-31, 97 - 2 * st, -13), (-.7, -1, .2), rot(x=166, z=22)
    else:
        h, to, q = V3(-20, 43.5, -5 + 6 * st), (-.45, 0, 1), rot(x=6, z=-3)
    w, v = arm(s, "l", a, h, to, q)
    hand(s, "lh", w, q, 1.0, 20, 1)
    if P["p2"]:                                                  # the second pair keeps another time
        t = {"cast": 1, "atk": -1}.get(k, 0)
        w, v = arm(s, "m", T(P, (10.4, 68, 0)), V3(33, 56 + 14 * t - 3 * st, -16), (.2, -1, .6), R, True)
        hand(s, "mh", w, rot(x=74 + 30 * t, z=-46), 1.3, 18, -1)
        w, v = arm(s, "o", T(P, (-10.4, 68, 0)), V3(-32, 50 + 16 * t + 3 * st, -10), (-.6, .7, .5), R, True)
        hand(s, "oh", w, rot(x=30 + 40 * t, z=16), 1.2, 20, 1)


if __name__ == "__main__":
    n = lambda x: f"{ID}_{x}_rm"  # noqa: E731
    make(ID, F, SCALE, {n("body"): body, n("head"): head, n("arms"): arms, n("legs"): legs}, FRAMES, pose, texel=.8)
