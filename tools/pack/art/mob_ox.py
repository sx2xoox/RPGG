#!/usr/bin/env python3
"""The Sawmill Ox: a steam loader that kept working after the mill closed (docs/modules/mob_remake.md §10.10).

    python3 tools/pack/art/mob_ox.py && python3 tools/pack/art/mob_finish.py sawmill_ox

Concept: docs/concepts/bosses/09_sawmill_bull_*.webp. Attack: the brow saw goes down with the head. Phase 2: the saw runs out on
its boom, the fire door in its left flank hangs open and both chimneys lie back.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import IRON, make, mottle
from mob_round import SIDE, V3, flat, hx, look, mat, noise, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID = "sawmill_ox"
SCALE = 3.4
SWING = ["atk_wind", "atk_in"]
FRAMES = ["", "a", "b", "atk", "cast", *SWING, "p2", "p2_a", "p2_b", "p2_atk", "p2_cast", *("p2_" + x for x in SWING)]

DARK = mottle(["262425", "343132", "444041", "555050"], seed=40, f=.20, top=.14)
STEEL = mottle(["5a5a5c", "77777a", "959698", "b2b3b4"], seed=41, f=.22, top=.16)
ROD = mottle(["7f868c", "a3aab0", "c4cad0"], seed=42, f=.3, top=.1)
RED = [hx("4a211d"), hx("642e28"), hx("7d3a32"), hx("91483d")]
FACE, INK = flat("e9e2cf"), flat("1a1718")
FIRE, FIRE2, EMBER = flat("ffb03a"), flat("ffe28a"), flat("ff5a22")
BARK = mottle(["4a3216", "654620", "825c2b", "9c7337"], seed=43, f=.45, top=.1)
nrm = lambda v: V3(*v) / np.linalg.norm(V3(*v))  # noqa: E731


def coat(h, share=.42, seed=44):
    """Iron with what is left of its red paint: thick along the upper edge of a plate, gone lower down. For ``held``."""
    def f(p, n):
        a, b = noise(p, .13, seed), noise(p, .42, seed + 1)
        k = .55 * a + .45 * b + .30 * (p[:, 1] / max(h, 1)) + .10 * n[1]
        base = DARK(p, n)
        i = np.clip((.55 * b + .45 * a) * 1.15 - .12 + .12 * n[1], 0, .999) * 3
        lo = i.astype(int)
        red = np.array(RED)[lo] * (1 - (i - lo))[:, None] + np.array(RED)[lo + 1] * (i - lo)[:, None]
        return np.where((k > 1.07 - share * .60)[:, None], red, base)
    return f


def rings(p, n):
    """Machined face of the saw blade: turned rings."""
    r = np.hypot(p[:, 1], p[:, 2])
    t = .5 + .5 * np.sin(r * 1.35)
    return np.array(hx("77797a"))[None] * (1 - t)[:, None] + np.array(hx("b9bab8"))[None] * t[:, None]


def growth(p, n):
    """End grain."""
    r = np.hypot(p[:, 0], p[:, 1])
    t = (np.sin(r * 2.6) > .1)[:, None]
    return np.where(t, np.array(hx("c79a56"))[None], np.array(hx("9d7237"))[None])


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    pitch = {"atk_wind": -6, "atk_in": 5, "atk": 9, "cast": -4}.get(k, 0)   # + = nose down
    nod = {"atk_wind": -14, "atk_in": 22, "atk": 38, "cast": -20}.get(k, 0)
    O = V3(1.2 * st, 50 + .8 * abs(st) - {"atk": 5, "atk_in": 3}.get(k, 0), {"atk_wind": 6, "atk_in": -5, "atk": -11}.get(k, 0))
    return dict(p2=p2, k=k, st=st, R=rot(x=-pitch, z=1.4 * st), O=O, nod=nod)


def turned(s, P):
    return s.turn(P["R"], (0, 0, 0), P["O"] - P["R"] @ V3(0, 50, 10))


def T(P, q):
    return P["O"] + P["R"] @ (V3(*q) - V3(0, 50, 10))


def plate(s, name, c, h, r=np.eye(3), share=.42, seed=44):
    s.box(name, c, h, s.held(coat(h[1], share, seed), r, c), r)


def panel(s, name, c, h, r, paint=STEEL):
    s.box(name, c, h, paint, r)


TILT = rot(x=14)         # the back falls away behind


# ---------------------------------------------------------------------------------------------------- trunk
def trunk(s, P):
    k = P["k"]
    B = lambda c, q: V3(*c) + TILT @ V3(*q)  # noqa: E731
    with turned(s, P):
        c = (0, 69, -11)
        plate(s, "chest", c, (22, 26, 20.5), TILT, .46)
        for x, sd in SIDE:
            s.box("rim" + sd, B(c, (22.2 * x, 0, -18.6)), (1.0, 26.6, 2.2), DARK, TILT)
            for i in range(5):
                s.box(f"rv{sd}{i}", B(c, (23.3 * x, -21 + 10.5 * i, -18.6)), (.5, .8, .8), STEEL, TILT)
        for i in range(3):
            for x, sd in SIDE:
                panel(s, f"sp{sd}{i}", B(c, (13 * x, 26.3, -12.5 + 12.6 * i)), (6.2, .7, 5.0), TILT)
        s.box("spine", B(c, (0, 26.6, 0)), (3.2, 1.2, 20), DARK, TILT)
        # riveted bulkheads: neck and waist
        s.box("bk0", B(c, (0, -1, -23.4)), (19.4, 24.5, 3.0), DARK, TILT)
        for i in range(4):
            for x, sd in SIDE:
                s.box(f"bn{sd}{i}", B(c, (19.7 * x, -18 + 12 * i, -23.4)), (.5, 1.0, 1.0), STEEL, TILT)
        s.box("bk1", B(c, (0, -3, 23.4)), (20.6, 23.5, 3.2), DARK, TILT)
        for i in range(5):
            for x, sd in SIDE:
                s.box(f"bm{sd}{i}", B(c, (20.9 * x, -22 + 9.6 * i, 23.4)), (.5, .9, .9), STEEL, TILT)
        s.box("pan", B(c, (0, -29, 4)), (15, 4.4, 19), DARK, TILT)
        # rear boiler
        d = (0, 60, 36)
        plate(s, "rear", d, (17.5, 20.5, 16.5), TILT, .30, 47)
        for i in range(3):
            for x, sd in SIDE:
                panel(s, f"rp{sd}{i}", B(d, (10.6 * x, 20.8, -10.4 + 10.2 * i)), (5.0, .6, 4.0), TILT)
        s.box("rspine", B(d, (0, 21.0, 0)), (2.6, 1.0, 16), DARK, TILT)
        s.box("tail", B(d, (0, 4, 17.4)), (2.2, 15, 1.6), IRON, TILT)
        s.box("tailb", B(d, (0, 17, 18.0)), (7.5, 2.4, 2.6), DARK, TILT)
        for x, sd in SIDE:
            if P["p2"] and x < 0:
                continue
            g = B(d, (18.2 * x, 7.5, -8.4))              # pressure gauge
            s.box("ga" + sd, g, (.9, 6.0, 5.6), DARK, TILT)
            s.box("gb" + sd, g + V3(.7 * x, 0, 0), (.6, 4.7, 4.4), FACE, TILT)
            s.box("gc" + sd, g + V3(1.2 * x, .6, .6), (.4, .5, 2.6), INK, TILT @ rot(x={"cast": 75}.get(k, 35)))
            s.box("gd" + sd, g + V3(1.2 * x, 1.6, 2.6), (.35, 1.3, .8), flat("b3402f"), TILT, 4)
            s.box("vp" + sd, B(d, (18.6 * x, -5, -9)), (1.2, 7.5, 1.2), IRON, TILT)      # pipe down to the valve
            s.box("vq" + sd, B(d, (18.6 * x, -11.5, -4)), (1.2, 1.2, 6), IRON, TILT)
            w = B(d, (21.6 * x, -11.5, -9))              # the wheel people turn (hit) to let the steam out
            for j in range(4):
                q = TILT @ rot(x=45 * j)
                s.box(f"vw{sd}{j}", w + q @ V3(0, 4.0, 0), (.7, .8, 1.9), flat("a83a2c"), q)
                s.box(f"vx{sd}{j}", w + q @ V3(0, -4.0, 0), (.7, .8, 1.9), flat("a83a2c"), q)
            s.box("vy" + sd, w, (.6, 3.6, .6), flat("8a2d22"), TILT)
            s.box("vz" + sd, w, (.6, .6, 3.6), flat("8a2d22"), TILT)
            s.box("vh" + sd, w - V3(1.4 * x, 0, 0), (2.2, .9, .9), STEEL, TILT)
        if P["p2"]:                                       # the fire door, left flank
            f = B(d, (-17.7, 1, -1))
            s.box("fo", f, (.7, 15.5, 11.5), flat("2a0f08"), TILT)
            for i, (z, h, w, p) in enumerate(((-7, 7, 2.6, EMBER), (-2.4, 11, 2.8, FIRE), (2.6, 8.5, 2.6, EMBER), (7, 11.5, 2.4, FIRE), (-4.6, 5, 2.4, FIRE2), (4.8, 6, 2.6, FIRE2), (0, 4, 3, FIRE2))):
                w1 = 1 + .16 * sin(i * 2.3 + {"a": 2, "b": 4, "atk": 1, "cast": 3}.get(k, 0))
                s.box(f"fi{i}", B(d, (-18.6 - .25 * i, -13 + h * w1, z - 1)), (.6, h * w1, w), p, TILT, 15)
            for i in range(2):
                s.box(f"fj{i}", B(d, (-18.4, 1, -13 + 24 * i)), (1.7, 16.6, 1.5), IRON, TILT)
                s.box(f"fk{i}", B(d, (-18.4, -15.6 + 33 * i, -1)), (1.7, 1.5, 13), IRON, TILT)
            q = TILT @ rot(z=52)
            plate(s, "du", B(d, (-18.4, 18.6, -1)) + q @ V3(-9, 0, 0), (9, 1.2, 12.5), q, .5, 51)       # upper leaf, thrown up
            s.box("dub", B(d, (-18.4, 18.6, -1)) + q @ V3(-9, 1.6, 0), (6.5, .6, 9), STEEL, q)
            q = TILT @ rot(y=-62)
            plate(s, "dl", B(d, (-18.6, 0, 11.6)) + q @ V3(0, 0, 9.5), (1.2, 15.4, 9.8), q, .5, 52)      # side leaf, swung back
            s.box("dlb", B(d, (-18.6, 0, 11.6)) + q @ V3(-1.5, 0, 9.5), (.5, 11, 6.6), STEEL, q)


# ---------------------------------------------------------------------------------------------------- head
NECK = V3(0, 76, -36)


def head_frame(P):
    r = P["R"] @ rot(x=-P["nod"] + 12)
    return r, T(P, NECK)


def head(s, P):
    r, n = head_frame(P)
    k = P["k"]
    with s.turn(r, (0, 0, 0), n):
        s.box("nk", (0, -4, -2), (12.5, 14, 7), DARK)
        for i in range(2):
            s.box(f"nr{i}", (0, -4, 1.5 - 5 * i), (13.6, 15, 1.2), IRON)
        plate(s, "sk", (0, 0, -15), (15, 17, 10), rot(x=6), .55, 55)
        s.box("slot", (0, 9, -22), (2.2, 12, 7), INK)
        for x, sd in SIDE:
            plate(s, "ck" + sd, (9.2 * x, 9, -20), (5.4, 10.5, 9), rot(x=4), .62, 56)
            s.box("so" + sd, (11.2 * x, -1.2, -25.6), (4.4, 2.6, 1.2), INK, rot(z=-10 * x))
            s.box("ey" + sd, (10.4 * x, -1.6, -26.6), (1.5, .9, .5), EMBER, rot(z=-10 * x), 13)
            s.box("br" + sd, (11.2 * x, 2.4, -26.0), (5.6, 1.3, 2.2), IRON, rot(z=-14 * x))
            s.box("jw" + sd, (13.2 * x, -12, -17), (2.4, 7.5, 9), DARK)
        # muzzle: a cage with coals behind it
        s.box("mz", (0, -14, -26), (11.2, 7.2, 7), DARK)
        s.box("mv", (0, -14, -33.2), (8.8, 5.0, .4), INK)
        for i, x in enumerate((-4.4, 0, 4.2)):
            s.box(f"co{i}", (x, -16.4 + .5 * (i % 2), -33.6), (1.6, 1.4, .4), EMBER, glow=15)
        for i in range(6):
            s.box(f"ba{i}", (-7.0 + 2.8 * i, -14, -34.4), (.62, 5.6, .7), STEEL)
        for y, m in ((1, "u"), (-1, "d")):
            s.box("mr" + m, (0, -14 + 6.2 * y, -33.6), (11.6, 1.5, 2.0), STEEL if y > 0 else IRON)
        for x, sd in SIDE:
            s.box("ms" + sd, (10.6 * x, -14, -33.6), (1.4, 5, 2.0), IRON)
        # chimneys for horns
        back = 58 if P["p2"] else 0
        for x, sd in SIDE:
            a, b = V3(14 * x, 7, -15), V3(24 * x, 9, -15)
            s.limb("ho" + sd, [a, b, V3(31 * x, 14, -15)], [(4.2, 4.2), (4.0, 4.0)], IRON, over=1.2)
            q = rot(x=-back)
            o = V3(31 * x, 14, -15)
            up = lambda y: o + q @ V3(0, y, 0)  # noqa: E731
            s.box("hu" + sd, up(6), (3.9, 9, 3.9), DARK, q)
            s.box("hb" + sd, up(5), (4.4, 1.0, 4.4), STEEL, q)
            s.box("hc" + sd, up(15.5), (5.0, 2.2, 5.0), IRON, q)
            s.box("hd" + sd + ("l" if k in ("cast", "atk") or P["p2"] else ""), up(17.8), (3.4, .3, 3.4), EMBER if k in ("cast", "atk") or P["p2"] else INK, q, 12 if k in ("cast", "atk") or P["p2"] else 0)


def saw(s, P):
    r, n = head_frame(P)
    with s.turn(r, (0, 0, 0), n):
        c = V3(0, 12, -74) if P["p2"] else V3(0, 15, -27)
        if P["p2"]:
            for x, sd in SIDE:
                s.beam("bo" + sd, (3.4 * x, 5, -22), V3(3.4 * x, 0, 0) + c, 1.5, 3.0, IRON, over=2.5)
            for i in range(3):
                s.beam(f"bx{i}", (0, 5.6, -30 - 12 * i), (0, 6.8, -33 - 12 * i), 3.6, 1.4, DARK)
        a = {"a": 5, "b": 2.5, "atk": 7, "atk_in": 3, "atk_wind": 8}.get(P["k"], 0)
        with s.turn(rot(x=a), (0, 0, 0), c):
            R = 21
            for i in range(12):
                q = rot(x=15 * i)
                s.box(f"d{i}", (0, 0, 0), (.85 - .02 * (i % 3), R - .1 * (i % 2), 2.85), s.held(rings, q, (0, 0, 0)), q, soft=True)
            for i in range(30):
                q = rot(x=12 * i)
                s.box(f"t{i}", q @ V3(0, R + .6, .3), (.7, 1.7, 1.3), STEEL, q @ rot(x=24))
            s.box("hub", (0, 0, 0), (2.9, 4.0, 4.0), IRON, rot(x=22))
            s.box("nut", (0, 0, 0), (3.6, 1.9, 1.9), STEEL)


# ---------------------------------------------------------------------------------------------------- legs
def hoof(s, n, f, x, w=7.4):
    for i in (-1, 1):
        s.box(f"{n}{i}", f + V3(i * w * .52, 4.4, 0), (w * .49, 4.4, 8), STEEL)
        s.box(f"{n}f{i}", f + V3(i * w * .52, 3.2, -8.4), (w * .42, 3.2, 1.2), ROD)
    s.box(n + "k", f + V3(0, 9.6, 1.5), (w * .8, 1.6, 6.2), DARK)


def fore(s, P):
    k, st = P["k"], P["st"]
    for x, sd in SIDE:
        q = P["R"] @ rot(x=-10)
        h = T(P, (31 * x, 64, -17))
        s.box("ho" + sd, h, (8.6, 14.5, 13.5), s.held(coat(14.5, .5, 60), q, h), q)
        s.box("hp" + sd, h + q @ V3(8.9 * x, 1, 0), (.7, 5.2, 8.5), STEEL, q)
        s.box("hq" + sd, h + q @ V3(9.6 * x, 1, 0), (.5, 1.3, 6), DARK, q)
        s.box("hr" + sd, h + q @ V3(0, 13.6, 0), (9.2, 1.6, 14), s.held(coat(1, .8, 61), q, h), q)
        s.box("hs" + sd, h + q @ V3(-9.5 * x, 0, 0), (3, 8, 8), DARK, q)
        lift = 7.0 if st * x < 0 else 0
        f = V3(31 * x, lift, -27 - 9 * st * x + {"atk": -7, "atk_in": -4, "atk_wind": 3}.get(k, 0))
        if P["p2"] and k in ("", "cast") and x > 0:      # pawing
            f = V3(31 * x, 6, -33)
        if k == "cast" and x > 0:
            f = V3(31 * x, 9, -31)
        kn = V3(31 * x, 34 + lift * .7, f[2] + 14)
        for i, z in enumerate((-7, 0, 7)):
            a = h + q @ V3((1.6 if i == 1 else -.6) * x, -12, z)
            s.beam(f"rd{sd}{i}", a, kn + V3((1.6 if i == 1 else -.6) * x, 4, z * .55), 1.5, 1.5, ROD)
            s.beam(f"cy{sd}{i}", a, a + (kn + V3(0, 4, z * .55) - a) * .45, 2.6, 2.6, DARK)
        r = look(f + V3(0, 8, 0) - kn)
        s.box("kn" + sd, kn, (8.0, 7.0, 7.0), DARK, r)
        s.box("ko" + sd, kn + r @ V3(8.3 * x, 0, 0), (.8, 4.0, 4.0), STEEL, r)
        s.box("kp" + sd, kn + r @ V3(9.2 * x, 0, 0), (.5, 2.0, 2.0), INK, r)
        m, L = (kn + f + V3(0, 8, 0)) / 2, np.linalg.norm(f + V3(0, 8, 0) - kn) / 2
        s.box("sh" + sd, m + r @ V3(0, 0, 1), (6.4, 5.8, L), s.held(coat(5.8, .46, 62), r, m), r)
        s.box("si" + sd, m + r @ V3(0, 0, L * .55), (7.0, 6.4, 1.6), DARK, r)
        s.box("sj" + sd, m + r @ V3(6.6 * x, 0, -L * .1), (.8, 2.2, L * .7), DARK, r)
        hoof(s, "hf" + sd, f, x)


def hind(s, P):
    st = P["st"]
    for x, sd in SIDE:
        q = P["R"] @ rot(x=4)
        h = T(P, (22.5 * x, 50, 45))
        s.box("ho" + sd, h, (6.4, 14, 10), s.held(coat(14, .5, 63), q, h), q)
        s.box("hp" + sd, h + q @ V3(6.7 * x, .5, 0), (.6, 8.4, 5.4), STEEL, q)
        s.box("hs" + sd, h + q @ V3(-5 * x, 0, 0), (3, 9, 7), DARK, q)
        lift = 6.0 if st * x > 0 else 0
        f = V3(22.5 * x, lift, 46 + 9 * st * x)
        kn = V3(22.5 * x, 26 + lift, f[2] + 9)
        s.beam("th" + sd, h + q @ V3(0, -9, -1), kn, 5.0, 5.6, DARK, over=2)
        s.beam("ti" + sd, h + q @ V3(4.2 * x, -9, -5), kn + V3(4.2 * x, 0, -3), 1.2, 1.4, ROD)
        s.box("kn" + sd, kn, (5.8, 5.0, 5.0), IRON, rot(x=30))
        r = look(f + V3(0, 7, 0) - kn)
        m, L = (kn + f + V3(0, 7, 0)) / 2, np.linalg.norm(f + V3(0, 7, 0) - kn) / 2
        s.box("sh" + sd, m, (5.0, 4.8, L + 1), s.held(coat(4.8, .52, 64), r, m), r)
        s.box("si" + sd, m + r @ V3(0, 0, L * .7), (5.5, 5.2, 1.5), DARK, r)
        hoof(s, "hf" + sd, f, x, 6.0)


# ---------------------------------------------------------------------------------------------------- sledge
def sled(s, P):
    st = P["st"]
    y = 1.0 * abs(st)
    o = V3(-1.5 * st, y, 0)
    yaw = {"atk_wind": 14, "atk_in": -10, "atk": -20}.get(P["k"], 0)
    hitch = V3(0, 8, 74)
    with s.turn(rot(y=yaw), (0, 0, 0), hitch + o):
        for x, sd in SIDE:
            s.box("ru" + sd, (12 * x, -5.4, 27), (3.0, 2.4, 27), BARK)
            s.box("rv" + sd, (12 * x, -3.4, -2.2), (3.0, 2.2, 5), BARK, rot(x=38))
            s.box("rx" + sd, (12 * x, .4, -4.4), (3.6, 1.2, 1.2), IRON)
        for i in range(3):
            s.box(f"cr{i}", (0, -2.2, 7 + 19 * i), (15, 1.4, 2.6), BARK)
        for i, (x, yy, z) in enumerate(((-8.6, 4.6, 26), (8.6, 4.6, 25), (0, 4.4, 27), (-4.6, 13.0, 25), (4.8, 13.0, 27))):
            s.box(f"lg{i}", (x, yy, z), (4.2, 4.1, 23), BARK)
            for e in (-1, 1):
                s.box(f"le{i}{e}", (x, yy, z + 23.1 * e), (3.3, 3.2, .4), s.held(growth, np.eye(3), (x, yy, z)))
        for i, z in enumerate((10, 42)):
            for x, sd in SIDE:
                s.beam(f"st{sd}{i}", (13.4 * x, -2, z), (13.2 * x, 8.6, z), .9, 1.8, IRON)
                s.beam(f"su{sd}{i}", (13.2 * x, 8.6, z), (9.2 * x, 17.6, z), .9, 1.8, IRON)
            s.box(f"sv{i}", (0, 17.6, z), (9.4, .8, 1.8), IRON)
    for x, sd in SIDE:
        a, b = T(P, (6.5 * x, 71, 55)), hitch + o + rot(y=yaw) @ V3(12 * x, .6, -4.4)
        pts = [a + (b - a) * t + V3(0, -5.5 * sin(pi * t), 0) for t in np.linspace(0, 1, 12)]
        s.chain("ch" + sd, pts, IRON, .95)


if __name__ == "__main__":
    n = lambda x: f"{ID}_{x}_rm"  # noqa: E731
    make(ID, "08_world_bosses.yml", SCALE, {n("trunk"): trunk, n("head"): head, n("saw"): saw, n("fore"): fore, n("hind"): hind, n("sled"): sled}, FRAMES, pose, texel=.62)
