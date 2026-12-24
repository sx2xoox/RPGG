#!/usr/bin/env python3
"""The Chain Winch (docs/modules/mob_remake.md §10.15).

    python3 tools/pack/art/mob_winch.py && python3 tools/pack/art/mob_finish.py rift_winch

Concept: docs/concepts/bosses/14_chain_winch_*.webp, brought down to 3.5 times a player. The lever stands beside the empty
seat with a red grip, so the way it leans can be read across the hall (the moving one is a prop, mob/rule/WinchRule.java).
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import make, mottle
from mob_round import SIDE, V3, flat, look, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID, F, SCALE = "rift_winch", "12_rift_guardians.yml", 1.75
SWING = ["atk_wind", "atk_in"]
ONE = ["", "a", "b", "atk", "cast", *SWING]
FRAMES = [*ONE, *("p2" + ("_" + x if x else "") for x in ONE)]

IRON = mottle(["35322f", "494541", "5d5853", "716b64"], seed=80, f=.5, top=.16)
IROND = mottle(["1c1b1a", "2a2826", "383532"], seed=81, f=.5, top=.12)
PLATE = mottle(["4f4b46", "66615a", "7c766e"], seed=82, f=.6, top=.14)
YEL = mottle(["8a5a16", "c0891f", "dba52a", "eebd3c"], seed=83, f=.42, top=.16)
RUST = mottle(["5c2f1d", "7c4128", "955336"], seed=84, f=.5, top=.12)
LINK = mottle(["44413d", "5f5b55", "7a746c"], seed=85, f=.9, top=.2)
RED, HOT, HOT2 = flat("b3261c"), flat("ff6a1a"), flat("ffc24a")
C = V3(0, 54, 0)


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    pitch = {"atk_wind": 7, "atk_in": -5, "atk": -11, "cast": 2}.get(k, 0)
    return dict(p2=p2, k=k, st=st, R=rot(x=pitch, z=2.2 * st), O=V3(1.0 * st, 54 - {"atk": 3}.get(k, 0), {"atk": -4, "atk_in": -2, "atk_wind": 2}.get(k, 0)))


def turned(s, P):
    return s.turn(P["R"], (0, 0, 0), P["O"] - P["R"] @ C)


def T(P, q):
    return P["O"] + P["R"] @ (V3(*q) - C)


def girder(s, n, a, b, w=2.5):
    """An I-beam."""
    a, b = V3(*a), V3(*b)
    q, m, L = look(b - a), (a + b) / 2, np.linalg.norm(b - a) / 2 + .6
    s.box(n + "w", m, (w * .55, w, L), IROND, q)
    for x in (-1, 1):
        s.box(f"{n}f{x}", m + q @ V3(w * .8 * x, 0, 0), (.55, w * 1.15, L), IRON, q)


def legs(s, P):
    k, st = P["k"], P["st"]
    for x, d in SIDE:
        hub = T(P, (26 * x, 47, 0))
        s.box("sa" + d, hub, (2.2, 5.0, 9.8), PLATE, P["R"])
        for z in (-6.5, 6.5):
            s.box(f"bo{d}{z}", hub + P["R"] @ V3(2.4 * x, 0, z), (.6, 1.3, 1.3), LINK, P["R"])
        feet = {}
        for z, e in ((-1, "f"), (1, "b")):
            up = 3.2 if st * x * z > 0 else 0
            f = V3((29.5 + (2.5 if P["p2"] and x < 0 and z < 0 else 0)) * x, up, 21 * z - 4 * st * x * z + (-5 if k == "atk" and z < 0 else 0))
            feet[z] = f
            a = hub + P["R"] @ V3(.6 * x, -3, 5.4 * z)
            if P["p2"] and x < 0 and z < 0:                       # this one has buckled
                kn = a * .45 + f * .55 + V3(4 * x, 0, -5)
                girder(s, f"l{d}{e}", a, kn)
                girder(s, f"m{d}{e}", kn + V3(0, -1, .6), f + V3(0, 3, 0))
            else:
                girder(s, f"l{d}{e}", a, f + V3(0, 3, 0))
                s.box(f"m{d}{e}w", a * .5 + f * .5, (.1, .1, .1), IROND)
            s.box(f"p{d}{e}", f + V3(0, .9, 0), (6.0, .9, 4.8), RUST)
            s.box(f"q{d}{e}", f + V3(0, 3.2, 0), (3.6, 2.0, 2.6), PLATE)
            s.box(f"g{d}{e}", a * .44 + f * .56 + V3(1.6 * x, 1, 0), (1.6, 3.0, 3.3), PLATE, look(f - a) @ rot(x=90))
        a, b = feet[-1] * .58 + hub * .42, feet[1] * .58 + hub * .42
        m = (a + b) / 2 + V3(0, -3.6, 0)
        for z, e, q in ((-1, "f", a), (1, "b", b)):
            s.beam(f"x{d}{e}", q, m, 1.1, 1.5, IRON)
            s.beam(f"y{d}{e}", m, feet[z] + V3(0, 6, -1.5 * z), 1.0, 1.3, IRON)
        s.box("xg" + d, m, (1.9, 3.4, 3.4), PLATE)


def around(r, a):
    return V3(0, r * cos(rad(a)), -r * sin(rad(a)))


def drum(s, P):
    k = P["k"]
    spin = {"a": 9, "b": -9, "cast": 24, "atk": 14, "atk_wind": -12, "atk_in": 4}.get(k, 0)
    Z = rot(z=90)
    with turned(s, P), s.turn(rot(x=spin), (0, 0, 0), C):
        core = 13.4 if not P["p2"] else 7.2
        s.drum("co" + "2" * P["p2"], (0, 0, 0), core, 21, IROND, Z, k=6)
        for x, d in SIDE:
            s.drum("fl" + d, (22.3 * x, 0, 0), 16.2, 1.0, IROND, Z, k=6)
            for i in range(12):                                   # yellow rim
                q = rot(x=30 * i)
                s.box(f"ri{d}{i}", q @ V3(22.4 * x, 17.2, 0), (2.9, 1.5, 4.9), YEL, q)
                s.box(f"rk{d}{i}", q @ V3(22.4 * x, 18.4, 4.5), (3.1, .5, .7), RUST, q)
            for i in range(6):
                q = rot(x=60 * i)
                s.box(f"sp{d}{i}", q @ V3(23.5 * x, 10.5, 0), (.7, 5.8, 1.1), PLATE, q)
        if P["p2"]:
            for i, x in enumerate((-9, 9)):
                s.drum(f"cr{i}", (x, 0, 0), 11.5, 1.9, PLATE, Z @ rot(y=10 * i), k=4)
            for i in range(5):
                q = rot(x=72 * i)
                s.box(f"cb{i}", q @ V3(0, 8.4, 0), (8, .8, 1.1), PLATE, q)
        n = 8 if not P["p2"] else 0
        for i in range(8):                                       # the wound chain
            x = -17.4 + 4.95 * i
            for j in range(11):
                if i >= n or (k == "cast" and i > 4):
                    s.box(f"w{i}{j}", (x, 0, 0), (.3, .3, .3), LINK)
                    continue
                q = rot(x=360 / 11 * (j + .5 * (i % 2)))
                flat_ = j % 2 == 0
                s.box(f"w{i}{j}", q @ V3(x, 14.6, 0), (1.9 if flat_ else .75, .8 if flat_ else 1.8, 4.6), LINK, q)
    with turned(s, P):
        for x, d in SIDE:                                        # bearing housings, warm inside
            s.box("ho" + d, (28.2 * x, 54, 0), (3.8, 6.2, 7.6), YEL)
            s.box("hp" + d, (28.2 * x, 60.4, 0), (3.6, 1.6, 5.2), YEL)
            s.box("hq" + d, (28.3 * x, 48.6, 0), (3.95, .8, 7.8), RUST)
            s.drum("hx" + d, (32.0 * x, 54, 0), 4.0, .9, PLATE, Z)
            s.drum("hy" + d, (32.6 * x, 54, 0), 1.8, 1.0, IROND, Z)
            s.drum("hh" + d, (24.2 * x, 54, 0), 8.6 if P["p2"] or k == "cast" else 7.9, .8, HOT, Z, 13)


def crane(s, P):
    k = P["k"]
    sw = {"a": 7, "b": -7, "atk": 34, "atk_wind": -26, "atk_in": 16}.get(k, 0)
    with turned(s, P):
        for x, d in SIDE:
            f, a = V3(8.2 * x, 71, -8), V3(6.2 * x, 88.5, -11.5)
            s.beam("po" + d, f, a, 1.9, 2.5, YEL)
            s.box("pb" + d, a, (2.4, 2.1, 2.1), PLATE)
            b0, b1, b2 = V3(7.6 * x, 71, 13), V3(5.2 * x, 91, -8), V3(3.6 * x, 107, -28)
            girder(s, "bm" + d, b0, b1, 2.0)
            s.beam("bn" + d, b1, b2, 1.8, 2.7, YEL)
            s.box("bk" + d, b1, (2.5, 2.8, 2.8), PLATE, look(b2 - b1))
            s.box("bh" + d, b0, (2.4, 2.4, 3.0), PLATE)
            s.beam("st" + d, V3(5.6 * x, 84, 0), V3(5.8 * x, 93, 8), 1.5, 1.6, IRON)
        s.box("cx", (0, 80, 4), (6.4, 1.2, 1.2), IRON)
        s.box("cy", (0, 93, 8), (7.4, 1.6, 1.6), PLATE)
        s.box("cz", (0, 71, 13), (9, 1.5, 1.5), IRON)
        s.drum("sh", (0, 106.5, -28), 5.4, 1.2, IRON, rot(z=90), k=4)
        s.drum("si", (0, 93, 8), 3.4, 2.0, IRON, rot(z=90))
        for i, (a, b) in enumerate((((0, 111, -26), (0, 95.5, 9)), ((0, 94, 11), (0, 72, 14)))):
            s.beam(f"ro{i}", a, b, .7, .7, RUST)
        top_ = V3(0, 105, -33.2)
        with s.turn(P["R"].T @ rot(x=sw), (0, 0, 0), top_):
            s.beam("rh", (0, 0, 0), (0, -23, 0), .75, .75, RUST)
            s.box("hb", (0, -25.4, 0), (2.5, 2.7, 2.5), PLATE)
            s.box("hc", (0, -25.4, 0), (2.8, 1.0, 1.0), LINK)
            hook(s, "hk", V3(0, -28, 0), np.eye(3), 1.25)


def hook(s, n, c, q, k=1.0):
    """Opens toward -z of q, hanging down its -y."""
    pts = [(0, 0, 0), (0, -3, 0), (0, -5.6, 1.6), (0, -8.4, 1.0), (0, -9.6, -1.8), (0, -8.2, -4.4), (0, -5.6, -5.0)]
    for i in range(6):
        a, b = (c + q @ (V3(*p) * k) for p in pts[i:i + 2])
        s.beam(f"{n}{i}", a, b, (1.05 - .05 * i) * k, (1.05 - .05 * i) * k, LINK, over=.5 * k)


def seat(s, P):
    k = P["k"]
    with turned(s, P):
        s.box("fl", (-35.5, 43.5, 0), (6.8, .8, 5.8), IRON)
        for z in (-3.4, 3.4):
            s.beam(f"su{z}", (-30, 45.5, z), (-41, 45.5, z), .9, .9, IRON)
        s.box("cu", (-36.0, 51.2, 1), (5.0, 1.3, 4.6), RUST)
        s.box("ped", (-36, 47.6, 1), (1.6, 3.0, 1.6), IRON)
        s.box("bk", (-39.6, 56.6, 1), (1.3, 5.2, 4.8), RUST, rot(z=7))
        s.box("lb", (-33.6, 45.6, -5.6), (1.8, 1.6, 1.8), PLATE)
        a = {"cast": 24, "atk": -20}.get(k, 0)
        with s.turn(rot(x=a), (0, 0, 0), (-33.6, 46, -5.6)):
            s.beam("lv", (0, 0, 0), (0, 13, 0), .8, .8, PLATE)
            s.box("lk", (0, 14.2, 0), (1.7, 1.9, 1.7), RED)


def chains(s, P):
    k = P["k"]
    R = P["R"]
    if not P["p2"]:
        if k in ("cast", "atk", "atk_in"):
            far = {"cast": 1, "atk": 1, "atk_in": .55}[k]
            for i, (x, y, z) in enumerate(((1, .45, -.9), (-1, .45, -.9), (1, -.55, .8), (-1, -.55, .8))):
                a = T(P, (13 * x, 54 + 14 * (1 if y > 0 else -1), 8 * z))
                d = V3(x, y, z) / np.linalg.norm((x, y, z))
                pts = [a + d * (4.4 * j * far) + V3(0, -1.3 * sin(pi * j / 7), 0) for j in range(8)]
                s.chain(f"c{i}", pts, LINK, .95)
                hook(s, f"h{i}", pts[-1], look(d) @ rot(x=90) if y > 0 else look(d) @ rot(x=-90), 1.0)
        else:
            for i, (x, z, L) in enumerate(((7, -14, 5), (-11, -12, 6), (12, 13, 6), (-5, 14, 4))):
                st = P["st"] * 1.6
                a = T(P, (x, 46, z))
                pts = [a + V3(st * j * .5, -4.4 * j, 0) for j in range(L + 1)] + [a + V3(st * L * .5, -4.4 * L - .1 * j, 0) for j in range(1, 8 - L)]
                s.chain(f"c{i}", pts, LINK, .95)
                hook(s, f"h{i}", pts[-1], np.eye(3), 1.0)
        return
    t = {"a": 1, "b": 2, "cast": 3, "atk": 4, "atk_wind": 5, "atk_in": 6}.get(k, 0)
    for i in range(8):                                           # torn, whipping about
        a0 = 45 * i + 12
        a = T(P, (-14 + 4 * i, 54 + 9 * cos(rad(a0)), 9 * sin(rad(a0))))
        d = V3(.9 * cos(rad(77 * i + 15 * t)), .75 * cos(rad(a0)) + .2, sin(rad(a0)) + .3 * sin(77 * i))
        d /= np.linalg.norm(d)
        pts, p = [a], a
        for j in range(5):
            d = d + V3(0, .16 * (1 if (i + t) % 2 else -1), 0) + rot(y=90) @ d * .12 * sin(t + i)
            d /= np.linalg.norm(d)
            p = p + d * 4.5
            pts.append(p)
        s.chain(f"e{i}", pts, LINK, .95)
        if i % 3 == 0:
            hook(s, f"k{i}", pts[-1], look(d) @ rot(x=90), .9)


if __name__ == "__main__":
    n = lambda x: f"{ID}_{x}_rm"  # noqa: E731
    make(ID, F, SCALE, {n("legs"): legs, n("drum"): drum, n("crane"): crane, n("seat"): seat, n("chains"): chains}, FRAMES, pose, texel=.9)
