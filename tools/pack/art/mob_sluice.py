#!/usr/bin/env python3
"""The Root Keeper of the sluice (docs/modules/mob_remake.md §10.18).

    python3 tools/pack/art/mob_sluice.py && python3 tools/pack/art/mob_finish.py rift_sluice_root

Concept: docs/concepts/bosses/17_root_keeper_*.webp at 3.6 times a player: a gatehouse a mangrove has picked up and wears.
Phase 2: the wheel swings open, the trunk has grown and the house has split down the middle.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import make, mottle
from mob_round import SIDE, V3, flat, hx, look, noise, ramp, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID, F, SCALE = "rift_sluice_root", "12_rift_guardians.yml", 2.5
SWING = ["atk_wind", "atk_in"]
ONE = ["", "a", "b", "atk", "cast", *SWING]
FRAMES = [*ONE, *("p2" + ("_" + x if x else "") for x in ONE)]
GROWN = 24

BARK = mottle(["2c2215", "40321f", "55432b", "6b5638"], seed=120, f=.38, top=.14)
BARKD = mottle(["20180f", "302515", "433420"], seed=121, f=.4, top=.12)
MOSS = mottle(["2b3818", "3e4f22", "526630", "667a40"], seed=122, f=.6, top=.2)
GATE = mottle(["55565a", "74757a", "8e8f93"], seed=123, f=.5, top=.1)
RUST = mottle(["6e3a20", "93502c", "87796d", "9c958c"], seed=124, f=.28, top=.08)
DOOR = mottle(["3a2610", "553816", "6d4a1e"], seed=125, f=.6, top=.1)
LEECH = mottle(["17141b", "26222d", "3a3342"], seed=126, f=.7, top=.2)
WATER = mottle(["0d1318", "1a242c", "2b3944"], seed=127, f=.6, top=.2)
HOLE, LAMP, LAMP2, PANE = flat("0b0a0d"), flat("ff9d2e"), flat("ffe08a"), flat("5d7f92")


def brick(c, r):
    c = V3(*c)

    def paint(p, n):
        q = (p - c) @ r
        k = int(np.argmax(np.abs(n @ r)))
        u, v = (q[:, 2], q[:, 1]) if k == 0 else (q[:, 0], q[:, 2]) if k == 1 else (q[:, 0], q[:, 1])
        row = np.floor((v + 90) / 3.1)
        x = u + 200 + 3.4 * (row % 2)
        joint = (((v + 90) % 3.1) < .85) | ((x % 6.8) < .85)
        cell = np.stack([np.floor(x / 6.8), row, row * 0], 1)
        base = ramp(.12 + .70 * noise(cell, .77, 12) + .12 * noise(q, .8, 13) + .1 * n[1], [hx(h) for h in ("6e3226", "8f4735", "a65a43", "b8705a")])
        out = np.where(joint[:, None], hx("9b8a80") * (.78 + .1 * n[1]), base)
        return np.where((noise(q, .19, 14) > .74)[:, None], base * .72 + hx("a08070") * .16, out)
    return paint


def wall(s, n, c, h, r):
    s.box(n, c, h, brick(c, r), r)


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    lean = {"atk_wind": 8, "atk_in": -8, "atk": -20, "cast": 4}.get(k, 0)
    tw = {"atk_wind": -18, "atk_in": 4, "atk": 16}.get(k, 3 * st)
    up = GROWN if p2 else 0
    return dict(p2=p2, k=k, st=st, up=up, R=rot(x=lean, y=tw, z=2.4 * st), O=V3(0, 29 - (3 if k == "atk" else 0), {"atk": -3}.get(k, 0)))


HIP = V3(0, 29, 0)


def T(P, q):
    """Above the roots; y counts as in phase 1."""
    return P["O"] + P["R"] @ (V3(*q) + V3(0, P["up"], 0) - HIP)


def leech(s, n, a, q, L=11.0, sway=0.0):
    p = a
    for i in range(4):
        r = q @ rot(x=-10 + 9 * i, y=sway * (i + 1))
        b = p + r @ V3(0, 0, -L / 4)
        s.beam(f"{n}{i}", p, b, 1.9 - .15 * i, 1.7 - .1 * i, LEECH, over=.7)
        p = b
    s.box(n + "m", p + (p - a) / L * .5, (1.1, 1.1, .5), flat("7a4a58"), q @ rot(x=26, y=sway * 4))


def trunk(s, P):
    k = P["k"]
    top = 52 + P["up"]
    R = P["R"]
    at = lambda x, y, z: P["O"] + R @ (V3(x, y, z) - HIP)  # noqa: E731
    H = (top - 24) / 2
    s.beam("tr", at(0, 22, 0), at(0, top + 2, 0), 10.5, 9.5, BARKD)
    for i in range(9):                                           # staves of bark
        a = 40 * i + 12
        r = R @ rot(y=a)
        w = 1.0 + .10 * ((i * 5) % 3)
        s.beam(f"tv{i}", at(0, 21, 0) + r @ V3(0, 0, -12.0 * w), at(0, top + 1, 0) + r @ V3(0, 0, -11.4), 3.9 - .3 * (i % 3), 2.2, BARK if i % 3 else BARKD, roll=0)
    holes = [(8, 41, -11.8, -24), (-8.5, 38, -11.6, 26)]
    if P["p2"]:
        holes += [(8, 60, -11.8, -24), (-8.5, 62, -11.6, 26)]
    for i, (x, y, z, a) in enumerate(holes):
        r = R @ rot(y=a)
        s.box(f"ho{i}", at(x, y, z), (2.7, 3.0, 1.6), HOLE, r)
        for j, (dx, dy, w, h) in enumerate(((0, 3.2, 3.3, .7), (0, -3.2, 3.3, .7), (3.0, 0, .7, 3.2), (-3.0, 0, .7, 3.2))):
            s.box(f"hf{i}{j}", at(x, y, z) + r @ V3(dx, dy, -.6), (w, h, 1.4), BARK, r)
        if i != 1 or P["p2"]:
            leech(s, f"le{i}", at(x, y - .6, z - .6), r @ rot(y=0, z=0), 11, {"a": 5, "b": -5, "cast": 9}.get(k, 0) * (1 if i % 2 else -1))
    for i in range(8):                                           # the great roots
        a = 45 * i + 22.5
        q = rot(y=a)
        st = P["st"] * (1 if i % 2 else -1)
        lift = 4.0 if st > 0 else 0
        out = 1.0 + .10 * ((i * 3) % 4) - (.08 if P["p2"] else 0)
        A = P["O"] + V3(0, 3 - (i % 2) * 3, 0) + q @ V3(0, 0, -7)
        B = q @ V3(2 * (-1) ** i, 21 + lift + 2 * (i % 3), -19.5 * out) + V3(P["O"][0] * .5, 0, 0)
        C = q @ V3(4 * (-1) ** i, 1.6 + lift, -31.0 * out)
        D = q @ V3(3 * (-1) ** i, 1.1 + lift * .6, -40.0 * out)
        paint = BARK if i % 2 else BARKD
        s.beam(f"ra{i}", A, B, 5.2, 4.8, paint, over=2.4)
        s.beam(f"rb{i}", B, C, 4.2, 3.9, paint, over=1.6)
        s.beam(f"rc{i}", C, D, 2.7, 1.5, paint, over=1.2)
        for j, (x, z) in enumerate(((8, -21), (-6.5, -24))):     # side roots
            e = q @ V3(x, 1.2 + lift * .5, z * out)
            m = B * .55 + e * .45 + q @ V3(x * .25, 0, -1)
            s.beam(f"rd{i}{j}", B * .85 + C * .15, m, 2.0, 1.9, paint, over=.8)
            s.beam(f"re{i}{j}", m, e, 1.6, 1.5, paint, over=.6)
        if i % 3 == 0:
            s.beam(f"rm{i}", A * .3 + B * .7 + V3(0, 4.7, 0), B + V3(0, 4.6, 0), 3.4, .8, MOSS)


def house(s, P):
    R, k = P["R"], P["k"]
    wall(s, "bo", T(P, (0, 67.5, 0)), (18, 17.4, 16.5), R @ rot(z=-3))
    q = R @ rot(z=-3)
    c = T(P, (0, 67.5, 0))
    b = lambda n, p, h, paint, r=None, g=0: s.box(n, c + q @ V3(*p), h, paint, q if r is None else q @ r, g)  # noqa: E731
    b("mt", (0, 17.6, 0), (18.6, 1.4, 17.1), MOSS)
    for i in range(12):
        a = 30 * i + 15
        x, z = (18.4 * (1 if i % 2 else -1), -13 + 5.2 * (i // 2)) if i < 8 else (-14 + 9 * (i - 8), 16.9)
        b(f"md{i}", (x, 14.6 - 1.4 * (i % 3), z), (1.0 if i < 8 else 3.4, 2.8 + 1.2 * (i % 3), 2.6 if i < 8 else .9), MOSS)
    for i, (x, z) in enumerate(((-13, -17), (14, -17), (5.5, -17))):
        b(f"mf{i}", (x, 15.0, z), (3.6, 2.6 + (i % 2), .8), MOSS)
    # roots strapped round it
    for i, (p0, p1, w) in enumerate((((-19, 15, -17.6), (-7, 4, -18.2), 2.3), ((19, 16, -17.6), (8, 6, -18.2), 2.4), ((18.8, -7, -17.6), (9, -5, -18), 2.0), ((-18.8, -6, -17.6), (-9, -4, -18), 2.0), ((7, -18, -17.4), (4, -9, -17.8), 1.9),
                                     ((-8, -18, 17.4), (-6, 16, 17.6), 3.0), ((7, -17, 17.4), (9, 18, 17.6), 2.8), ((-18, 2, 17.4), (-5, -3, 17.8), 1.9), ((18.8, 14, -17), (19.2, 12, 17), 2.2), ((-18.8, 12, -17), (-19.2, 14, 17), 2.2), ((18.9, -7, -17), (19.1, -11, 17), 2.0), ((-18.9, -6, -17), (-19.1, -12, 17), 2.0), ((-19.0, 12, 5), (-19.0, -16, 2), 2.4), ((19.0, 13, 6), (19.0, -16, 8), 2.4))):
        s.beam(f"st{i}", c + q @ V3(*p0), c + q @ V3(*p1), w, 1.5, BARK if i % 2 else BARKD, over=1.2)
    # the wheel, or the hole behind it
    w0 = c + q @ V3(1.0 if not P["p2"] else 0, -2.5, -17.4)
    spin = {"a": 12, "b": -12, "cast": 40, "atk": 20, "atk_wind": -18}.get(k, 0)
    if P["p2"]:
        s.drum("wh", w0 + q @ V3(0, 0, -.6), 9.4, .8, HOLE, q @ rot(x=90), k=6)
        for i in range(12):
            r = q @ rot(z=30 * i)
            s.box(f"wr{i}", w0 + r @ V3(0, 10.3, -1.0), (2.9, 1.3, 1.6), RUST, r)
        for i in range(7):                                       # what still runs out
            L = 9 + 3 * ((i * 5) % 4) + {"a": 2, "b": 1, "cast": 9}.get(k, 0)
            s.box(f"wa{i}", w0 + q @ V3(-5.4 + 1.8 * i, -6.5 - L / 2, -1.6 - .5 * (i % 2)), (.95, L / 2, .7), WATER, q, 0)
        s.box("wp", w0 + q @ V3(0, -6.6, -1.0), (6.6, 1.4, 1.2), WATER, q)
        h, r0 = w0 + q @ V3(11.6, 0, -1.4), q @ rot(y=62 - spin * .4)
        w0, spin = h + r0 @ V3(11.6, 0, 0), 14
    else:
        r0 = q
        s.drum("wb", w0 + q @ V3(0, 0, .3), 10.2, .5, HOLE, q @ rot(x=90), k=6)
    f = w0 + r0 @ V3(0, 0, -2.4)
    for i in range(12):
        r = r0 @ rot(z=30 * i + spin)
        s.box(f"wo{i}", f + r @ V3(0, 11.2, 0), (3.2, 1.15, 1.2), RUST if i % 3 else GATE, r)
    for i in range(6):
        r = r0 @ rot(z=60 * i + spin)
        s.box(f"ws{i}", f + r @ V3(0, 5.6, -.3), (.95, 5.2, .8), RUST if i % 2 else GATE, r)
    s.box("wc", f + r0 @ V3(0, 0, -.8), (2.5, 2.5, 1.5), GATE, r0 @ rot(z=spin))


def window(s, n, c, q, lit):
    s.box(n + "h", c, (3.5, 3.5, .7), HOLE, q)
    for i, (x, y, w, h) in enumerate(((0, 3.6, 4.3, .75), (0, -3.6, 4.3, .75), (3.6, 0, .75, 3.6), (-3.6, 0, .75, 3.6))):
        s.box(f"{n}f{i}", c + q @ V3(x, y, -.7), (w, h, .9), GATE, q)
    s.box(n + "g", c + q @ V3(-1.6, 1.8, -.5), (1.3, 1.2, .5), PANE, q @ rot(z=30))
    s.box(n + "j", c + q @ V3(2.0, -2.0, -.5), (1.0, 1.2, .5), PANE, q @ rot(z=20))
    if lit:
        s.box(n + "l", c + q @ V3(-.6, -1.0, -.8), (1.7, 1.7, .7), LAMP, q, 15)
        s.box(n + "i", c + q @ V3(-.6, -1.0, -1.3), (1.0, 1.0, .5), LAMP2, q, 15)


def head(s, P):
    k = P["k"]
    nod = {"atk": 10, "cast": -8, "atk_wind": -6}.get(k, 0)
    q = P["R"] @ rot(z=-7 + 3 * P["st"], x=nod)
    c = T(P, (1.0, 84.5, -1.0))
    b = lambda n, p, h, paint, r=None, g=0: s.box(n, c + q @ V3(*p), h, paint, q if r is None else q @ r, g)  # noqa: E731
    jaw = {"cast": 5.0, "atk": 3.5, "atk_wind": 2}.get(k, 0)
    if not P["p2"]:
        wall(s, "hu", c + q @ V3(0, 21, 0), (13.2, 9.6, 13.0), q)
        for x, d in SIDE:
            wall(s, "hs" + d, c + q @ V3(9.2 * x, 6.2, 0), (4.0, 5.6, 13.0), q)
        wall(s, "hb", c + q @ V3(0, 6.2, 3), (6, 5.6, 9.8), q)
        window(s, "wl", c + q @ V3(5.9, 22, -13.1), q, True)
        window(s, "wr", c + q @ V3(-5.9, 22, -13.1), q, False)
        b("dr", (0, 13.6, -13.6), (4.4, 3.4, .9), DOOR)
        b("dl", (0, 13.6, -14.4), (.35, 3.2, .4), HOLE)
        b("dk", (-2.6, 12.2, -14.8), (1.2, .5, .5), LAMP)
        b("ho", (0, 6.0, -8.4), (5.0, 5.4, 1.6), HOLE)
        b("tm", (6.6, 30.8, 2), (6.8, .8, 9), MOSS)
        for i in range(4):
            b(f"tn{i}", (-12 + 3.2 * i if i < 3 else -13.6, 28.6 - (i % 2) * 1.4, -13.3), (1.6, 2.6 + (i % 2) * 1.4, .7), MOSS)
        for i, (x, z) in enumerate(((13.6, 3), (-13.6, 4), (4, 13.4), (-6, 13.4))):
            s.beam(f"hz{i}", c + q @ V3(x, 0, z), c + q @ V3(x * (.98 if i < 2 else .8), 16 + 3 * (i % 2), z), 2.0, 1.6, BARK)
    else:
        for x, d in SIDE:                                        # two halves, leaning apart
            r = q @ rot(z=-8 * x, y=4 * x)
            m = c + q @ V3(1.6 * x, 0, 0)
            for j, (y, h, w, dx) in enumerate(((27, 3.8, 6.0, 0), (19.5, 3.8, 5.2, .8), (12.6, 3.4, 5.6, .5), (5, 4.2, 4.4, 1.6))):
                wall(s, f"h{d}{j}", m + r @ V3((7.0 + dx) * x, y, 0), (w, h, 13.0), r)
            window(s, "w" + d, m + r @ V3(6.8 * x, 21, -13.1), r, False)
            b("tm" + d, (9 * x, 31, 2), (5, .8, 9), MOSS, rot(z=-8 * x))
            for j in range(3):
                s.beam(f"cr{d}{j}", m + r @ V3(2.4 * x, 25 - 7 * j, -9), m + r @ V3(-1.4 * x, 23.5 - 7 * j, -10.5), .8, .8, DOOR)
        b("in", (0, 13, 2), (5.4, 14, 8.5), HOLE)
    # the lower jaw, a sill with broken teeth
    r = q @ rot(x=-jaw * 2.4)
    j0 = c + q @ V3(0, 2.0 - jaw, -12)
    wall(s, "ja", j0 + r @ V3(0, 0, -3.8), (6.6, 1.7, 4.4), r)
    for i in range(5):
        s.box(f"jt{i}", j0 + r @ V3(-5.4 + 2.7 * i, 2.6, -7.3), (.95, 1.1 + .5 * (i % 2), .9), flat("b98a78"), r)


def arm(s, n, x, a, e, h, P):
    s.beam(n + "u", a, e, 6.4, 6.0, BARK, over=3)
    s.beam(n + "v", a + (h - e) * .02, e, 6.7, 3.0, BARKD, over=1)
    m = (e - a) / np.linalg.norm(e - a)
    s.beam(n + "m", a + V3(0, 3.8, 0) - m * 3, a + (e - a) * .62 + V3(0, 3.6, 0), 5.6, 3.2, MOSS)
    s.beam(n + "f", e, h, 5.7, 5.3, BARKD, over=2.6)
    f = (h - e) / np.linalg.norm(h - e)
    s.beam(n + "g", e + f * 3, h - f * 2, 4.2, 6.2, BARK, over=0)
    s.beam(n + "t", e + (h - e) * .3, e + (h - e) * .3 + V3(6.5 * x, 5, 2), 1.2, 1.2, BARK)


def hand(s, h, q, curl=30):
    """Five wooden fingers down q's -y, palm toward -z."""
    s.box("pa", h + q @ V3(0, -2.5, 0), (5.4, 4.6, 3.6), BARK, q)
    for i in range(4):
        r = q @ rot(z=-7.5 + 5 * i, x=curl * .5)
        a = h + q @ V3(-4.2 + 2.8 * i, -6, 0)
        b = a + r @ V3(0, -6.4, 0)
        s.beam(f"fa{i}", a, b, 1.5, 1.5, BARKD if i % 2 else BARK, over=.6)
        c = b + r @ rot(x=curl) @ V3(0, -5.2, 0)
        s.beam(f"fb{i}", b, c, 1.2, 1.2, BARK, over=.5)
    a = h + q @ V3(-5.6, -1.5, -1)
    b = a + q @ rot(z=-46, x=curl * .5) @ V3(0, -6.0, 0)
    s.beam("ta", a, b, 1.5, 1.5, BARK, over=.6)
    s.beam("tb", b, b + q @ rot(z=-8, x=curl) @ V3(0, -4.6, 0), 1.2, 1.2, BARKD, over=.5)


def gate(s, h, q):
    s.box("gp", h + q @ V3(0, -11, 0), (8.8, 14.0, .9), RUST, q)
    for i, (x, y, w, l) in enumerate(((0, 3, 9.6, 1.0), (0, -25, 9.6, 1.0), (8.9, -11, 1.0, 14.6), (-8.9, -11, 1.0, 14.6))):
        s.box(f"ge{i}", h + q @ V3(x, y, 0), (w, l, 1.6), GATE, q)
    s.box("gs", h + q @ V3(0, -6, -1.3), (1.1, 8.0, .8), GATE, q)
    s.box("gw", h + q @ V3(0, 1.5, 0), (5.8, 4.2, 4.4), BARK, q)


def arms(s, P):
    k, st, R = P["k"], P["st"], P["R"]
    a = T(P, (19.5, 78, 0))
    if k == "atk":
        e, h, q, cu = T(P, (31, 62, -14)), T(P, (22, 50, -34)), R @ rot(x=70, y=20), 10
    elif k == "atk_wind":
        e, h, q, cu = T(P, (36, 70, 8)), T(P, (44, 88, 4)), R @ rot(x=170, z=-10), 24
    elif k == "atk_in":
        e, h, q, cu = T(P, (35, 72, -8)), T(P, (33, 78, -28)), R @ rot(x=100), 14
    elif k == "cast":
        e, h, q, cu = T(P, (38, 76, -4)), T(P, (44, 97, -10)), R @ rot(x=165, z=-8), 12
    elif P["p2"]:
        e, h, q, cu = T(P, (39, 71, -4)), T(P, (50, 88 + 2 * st, -8)), R @ rot(x=160, z=-22), 26
    else:
        e, h, q, cu = T(P, (31.5, 62, -3 - 3 * st)), T(P, (34.5, 41, -9 - 6 * st)), R @ rot(x=12, z=2), 26
    arm(s, "r", 1, a, e, h, P)
    hand(s, h, q, cu)
    for i in range(3):                                           # a thing that nests on it
        s.box(f"ln{i}", a + (e - a) * .55 + V3(3.5 + i, 5.6 + .6 * i, -1 - 1.2 * i), (2.2 - .4 * i, 1.8, 2.4 - .4 * i), LEECH, rot(y=20, z=-30))
    a = T(P, (-19.5, 78, 0))
    if k == "atk":
        e, h, q = T(P, (-36, 70, -6)), T(P, (-32, 60, -26)), R @ rot(x=60, z=-10)
    elif k == "atk_wind":
        e, h, q = T(P, (-34, 68, 2)), T(P, (-38, 54, -10)), R @ rot(x=20, z=-14)
    elif k == "cast":
        e, h, q = T(P, (-38, 76, -4)), T(P, (-43, 96, -8)), R @ rot(x=172, z=12)
    elif P["p2"]:
        e, h, q = T(P, (-39, 71, -4)), T(P, (-47, 87 - 2 * st, -8)), R @ rot(x=168, z=24, y=0)
    else:
        e, h, q = T(P, (-30.5, 66, -1 + 3 * st)), T(P, (-36, 46, -5 + 6 * st)), R @ rot(z=-10, y=36, x=4)
    arm(s, "l", -1, a, e, h, P)
    gate(s, h, q)


if __name__ == "__main__":
    n = lambda x: f"{ID}_{x}_rm"  # noqa: E731
    make(ID, F, SCALE, {n("roots"): trunk, n("house"): house, n("head"): head, n("arms"): arms}, FRAMES, pose, texel=.7)
