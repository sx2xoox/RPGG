#!/usr/bin/env python3
"""The Bell without a Clapper (docs/modules/mob_remake.md §10.20).

    python3 tools/pack/art/mob_bell.py && python3 tools/pack/art/mob_finish.py rift_tongueless_bell

Concept: docs/concepts/bosses/19_clapperless_bell_*.webp at 3.6 times a player. rift_tongueless_bell_shut is the bell set
down on the floor with somebody in it: hollow, so that they see its inside (mob/rule/BellRule.java). Phase 2: cracks.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import make, mottle
from mob_round import V3, flat, hx, noise, ramp, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID, F, SCALE = "rift_tongueless_bell", "12_rift_guardians.yml", 1.8
SWING = ["atk_wind", "atk_in"]
ONE = ["", "a", "b", "atk", "cast", *SWING]
FRAMES = [*ONE, *("p2" + ("_" + x if x else "") for x in ONE)]

BRASS = mottle(["9a6a1f", "bd882a", "d6a637", "e6bf52"], seed=150, f=.26, top=.16)
BRASSD = mottle(["7a5118", "99701f", "b88b2c"], seed=151, f=.4, top=.12)
LIP = mottle(["c4902e", "e0b244", "f2d06c"], seed=152, f=.5, top=.12)
SOOT = mottle(["141313", "211f1e", "33302d"], seed=153, f=.8, top=.1)
DARK, EYE, CRACK, CRACK2 = flat("08060c"), flat("a45cff"), flat("a044e0"), flat("e0a0ff")
#        y0   y1   radius
TIERS = ((34, 48.5, 38.5), (48.5, 55.5, 34), (55.5, 62.5, 30), (62.5, 84, 26), (84, 88.5, 23), (88.5, 92, 17))


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    tip = {"atk_wind": 17, "atk_in": -6, "atk": -16, "cast": 20}.get(k, 8)
    dy = {"atk_wind": 5, "atk_in": 2, "atk": -9, "cast": 3}.get(k, 0)
    return dict(p2=p2, k=k, st=st, R=rot(x=tip, z=4 * st + (4 if p2 else 0)), O=V3(1.5 * st, 45 + dy, {"atk": -8, "atk_in": -5, "atk_wind": 3}.get(k, 0)))


C = V3(0, 45, 0)


def T(P, q):
    return P["O"] + P["R"] @ (V3(*q) - C)


def bell(s, P):
    q = P["R"]
    at = lambda x, y, z: T(P, (x, y, z))  # noqa: E731
    for i, (a, b, r) in enumerate(TIERS):
        s.drum(f"d{i}", at(0, (a + b) / 2, 0), r, (b - a) / 2, BRASS if i % 2 == 0 or i == 3 else BRASSD, q @ rot(y=22.5))
        s.drum(f"e{i}", at(0, b - .5, 0), r + .35, .55, LIP, q @ rot(y=22.5))
    s.drum("lo", at(0, 34.4, 0), 38.9, .8, LIP, q @ rot(y=22.5))
    s.drum("in", at(0, 34.2, 0), 33.5, 1.1, DARK, q @ rot(y=22.5))
    for i in range(8):                                           # raised panels round the waist
        r = q @ rot(y=45 * i)
        s.box(f"pa{i}", at(0, 0, 0) + r @ V3(0, 73, -24.3), (7.6, 8.4, .8), LIP, r)
    s.drum("ib", at(0, 32.6, 0), 30, 1.2, DARK, q @ rot(y=22.5))
    for i, x in enumerate((-5.5, 5.5)):                          # what looks out from under the lip
        s.box(f"ey{i}", at(x, 32.4, -28.4), (1.5, 1.4, .8), EYE, q, 15)
    # crown, one half of it gone
    s.box("c0", at(0, 97, 0), (4.0, 6.2, 4.0), BRASS, q)
    pts = [(2, 97, 0), (9, 98, 0), (9.6, 106, 0), (8.2, 113, 0), (2, 115.4, 0), (-2.4, 115.6, 0)]
    for i in range(5):
        s.beam(f"c1{i}", at(*pts[i]), at(*pts[i + 1]), 2.6 - .12 * i, 2.8 - .2 * i, LIP if i % 2 else BRASS, over=1.2)
    pts = [(-2, 96, 0), (-8, 98, 0), (-10.2, 103, 0), (-9.6, 109, 0)]
    for i in range(3):
        s.beam(f"c2{i}", at(*pts[i]), at(*pts[i + 1]), 2.4 - .3 * i, 2.6 - .3 * i, BRASSD if i % 2 else BRASS, over=1.0)
    s.box("c3", at(-6.2, 103.6, 0), (1.1, 2.0, 1.2), BRASSD, q @ rot(z=20))
    # soot on its right cheek
    r = q @ rot(y=-45)
    for i in range(16):
        a = 137.5 * i
        d = 2.0 * math.sqrt(i)
        x, y = d * cos(rad(a)) * 1.15, 65 + d * sin(rad(a)) * 1.3
        z = 24.6 if y > 62.5 else 28.4 if y > 55.5 else 32.4
        s.box(f"so{i}", at(0, 0, 0) + r @ V3(x, y, -z), (3.0 - .07 * i, 2.9 - .07 * i, .8), SOOT, r @ rot(z=30 * (i % 3)))
    if not P["p2"]:
        return
    s.box("ga", at(-7, 41, -34.6), (4.4, 7.6, 2.2), DARK, q @ rot(z=8))
    s.box("gb", at(-5, 50.5, -31), (2.8, 4.4, 1.8), DARK, q @ rot(z=-12))
    # cracks, a piece for every step of the bell; they go right round it
    path = ((0, ((-3, 48.5), (-6, 43)), ((9, 48.5), (12, 42), (10, 35))), (1, ((-1, 55.5), (-3, 48.5)), ((6, 53), (9, 48.5))), (2, ((-4, 62.5), (-1, 55.5)), ((-1, 58), (6, 55.5))),
            (3, ((3, 84), (4, 77), (-2, 71), (-4, 62.5)), ((-2, 71), (-8, 74), (-9, 80)), ((4, 77), (9, 73), (8, 67))), (4, ((3, 84), (1, 88.5)),))
    n = 0
    o = at(0, 0, 0)
    for turned in (0, 90, 180, -90):
        r = q @ rot(y=turned)
        for tier, *lines in path if turned == 0 else path[1:]:
            z = TIERS[tier][2] * cos(rad(22.5)) + (1.3 if tier == 3 else .5)
            for ln in lines:
                for a, b in zip(ln, ln[1:]):
                    f = -1 if turned in (90, 180) else 1
                    A, B = V3(f * a[0], a[1], -z), V3(f * b[0], b[1], -z)
                    s.beam(f"cr{n}", o + r @ A, o + r @ B, .85, .5, CRACK, over=.5, glow=12)
                    s.beam(f"cs{n}", o + r @ (A - V3(0, 0, .3)), o + r @ (B - V3(0, 0, .3)), .4, .5, CRACK2, over=.2, glow=15)
                    n += 1


def legs(s, P, shut=False):
    k, st = P["k"], P["st"]
    for i in range(6):
        a = 60 * i + 30
        q = rot(y=a)
        up = 5.5 if (st > 0) == (i % 2 == 0) and st else 0
        if k == "atk":
            up = 0
        spread = {"atk": 1.10, "atk_wind": .92, "cast": .96}.get(k, 1.0)
        z = V3(P["O"][0], 0, P["O"][2]) * .5 if k in ("atk", "atk_in", "atk_wind") else V3(0, 0, 0)
        h = T(P, V3(0, 34, 0) + q @ V3(0, 0, -23))
        p1 = z + q @ V3(0, 25 + up * .4 + (P["O"][1] - 45) * .8, -31 * spread)
        p2 = z + q @ V3(0, 37 + up + (P["O"][1] - 45) * .4, -43 * spread)
        p3 = q @ V3(0, 16 + up, -52 * spread)
        p4 = q @ V3(0, .8 + up, -49 * spread)
        for j, (x, y, w) in enumerate(((h, p1, 4.0), (p1, p2, 4.2), (p2, p3, 4.3), (p3, p4, 3.7))):
            s.beam(f"l{i}{j}", x, y, w, w * .95, BRASS if j % 2 else BRASSD, over=1.4 if j < 3 else 0)
        s.box(f"lk{i}", p2, (4.7, 3.0, 4.6), LIP, q)
        s.box(f"lj{i}", p3, (4.6, 1.3, 4.5), LIP, q)


def shut(s, P):
    """Hollow, the lip on the floor, rocking when it is struck."""
    k = P["k"]
    q = rot(x={"a": 3, "b": -3, "atk": 6, "cast": -6}.get(k, 0), z={"a": -3, "b": 3, "atk": 4, "cast": 5}.get(k, 0))
    at = lambda v: q @ (V3(*v) - V3(0, 34, 0))  # noqa: E731
    for i, (a, b, r) in enumerate(TIERS[:5]):
        for j in range(8):
            t = rot(y=45 * j)
            w = r * math.tan(rad(22.5)) * math.cos(rad(22.5)) + .7
            z = r * cos(rad(22.5))
            s.box(f"w{i}{j}", at(t @ V3(0, (a + b) / 2, -z + 1.2)), (w, (b - a) / 2, 1.5), BRASS if (i + j) % 2 else BRASSD, q @ t)
            s.box(f"x{i}{j}", at(t @ V3(0, b - .5, -z + 1.0)), (w + .2, .6, 2.0 if i > 0 else 2.6), LIP, q @ t)
            if i == 3:
                s.box(f"y{j}", at(t @ V3(0, 73, -z - .2)), (6.6, 8.0, .8), LIP if j % 2 else BRASS, q @ t)
    s.drum("tp", at((0, 90, 0)), 17, 2.0, BRASS, q @ rot(y=22.5))
    s.box("c0", at((0, 97, 0)), (4.0, 6.2, 4.0), BRASS, q)
    pts = [(2, 97, 0), (9, 98, 0), (9.6, 106, 0), (8.2, 113, 0), (2, 115.4, 0), (-2.4, 115.6, 0)]
    for i in range(5):
        s.beam(f"c1{i}", at(pts[i]), at(pts[i + 1]), 2.6 - .12 * i, 2.8 - .2 * i, LIP if i % 2 else BRASS, over=1.2)
    pts = [(-2, 96, 0), (-8, 98, 0), (-10.2, 103, 0), (-9.6, 109, 0)]
    for i in range(3):
        s.beam(f"c2{i}", at(pts[i]), at(pts[i + 1]), 2.4 - .3 * i, 2.6 - .3 * i, BRASSD if i % 2 else BRASS, over=1.0)


def shutlegs(s, P):
    """Folded out flat, claws dug in."""
    for i in range(6):
        q = rot(y=60 * i + 30)
        t = 1.5 if {"a": 1, "b": -1}.get(P["k"], 0) * (-1) ** i > 0 else 0
        pts = [q @ V3(*p) for p in ((0, 3.5, -34), (0, 14 + t, -42), (0, 11 + t, -52), (0, .8, -58))]
        for j in range(3):
            s.beam(f"l{i}{j}", pts[j], pts[j + 1], 4.1 - .2 * j, 3.9 - .2 * j, BRASS if j % 2 else BRASSD, over=1.4 if j < 2 else 0)
        s.box(f"lk{i}", pts[1], (4.6, 2.6, 4.4), LIP, q)


if __name__ == "__main__":
    n = lambda x: f"{ID}_{x}_rm"  # noqa: E731
    make(ID, F, SCALE, {n("bell"): bell, n("legs"): legs}, FRAMES, pose, texel=.7)
    make(ID + "_shut", F, SCALE, {n("shut"): shut, n("shut_legs"): shutlegs}, ONE, pose, ())
