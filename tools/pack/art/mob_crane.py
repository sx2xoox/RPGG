#!/usr/bin/env python3
"""The Ferry Crane, which took over the ferryman's lamp (docs/modules/mob_remake.md §10.12).

    python3 tools/pack/art/mob_crane.py && python3 tools/pack/art/mob_finish.py ferry_crane

Concept: docs/concepts/bosses/11_ferry_crane_*.webp. Attack: the oar beak goes out at full neck. Cast: on one leg. Phase 2:
the mask opens its eyes and the wings stay spread, twice as wide as it is tall, their tips on fire.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import IRON, make, mottle
from mob_round import SIDE, V3, flat, look, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID = "ferry_crane"
SCALE = 2.6
SWING = ["atk_wind", "atk_in"]
FRAMES = ["", "a", "b", "atk", "cast", *SWING, "p2", "p2_a", "p2_b", "p2_atk", "p2_cast", *("p2_" + x for x in SWING)]

COAT = mottle(["1b1a20", "26252d", "33323b", "43424c"], seed=90, f=.34, top=.18)
QUILL = mottle(["17161c", "211f27", "2c2a33"], seed=91, f=.5, top=.14)
PALE = mottle(["3b3b42", "4b4b53", "5c5c64"], seed=92, f=.4, top=.12)
SHIN = mottle(["5f4636", "7b5c47", "97745a", "ad8a6d"], seed=93, f=.45, top=.12)
WOOD = mottle(["523f33", "6b5445", "867060"], seed=94, f=.5, top=.12)
MASK = mottle(["bdbcb4", "d6d5cd", "ebeae2", "f7f6ef"], seed=95, f=.35, top=.12)
COIN = mottle(["6c5a2c", "8f793c", "b39a52"], seed=96, f=.6, top=.2)
LAMP, LAMP2 = flat("ffd98a"), flat("fff4cf")
INK, WET = flat("0d0c10"), flat("f8f8f4")
F1, F2, F3 = flat("ff7a1e"), flat("ffb638"), flat("ffe48c")


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    pitch = {"atk_wind": -12, "atk_in": 9, "atk": 24, "cast": -6}.get(k, 0)      # + = breast down
    O = V3(1.6 * st, 56 + .8 * abs(st) - {"atk": 8, "atk_in": 3}.get(k, 0), {"atk_wind": 5, "atk_in": -4, "atk": -10}.get(k, 0))
    return dict(p2=p2, k=k, st=st, R=rot(x=-pitch, z=1.8 * st), O=O)


def turned(s, P):
    return s.turn(P["R"], (0, 0, 0), P["O"] - P["R"] @ V3(0, 56, 0))


def T(P, q):
    return P["O"] + P["R"] @ (V3(*q) - V3(0, 56, 0))


# ---------------------------------------------------------------------------------------------------- legs
def legs(s, P):
    k, st = P["k"], P["st"]
    for x, sd in SIDE:
        hip = T(P, (7.5 * x, 43, 3))
        fz, up = -10 * st * x + (-6 * x if k in ("atk", "atk_in") else 0), (5 if st * x < 0 else 0)
        if k == "cast" and x > 0:                                # one leg drawn up
            kn, an = V3(8.5, 33, -2), V3(9, 30, -23)
        else:
            f = V3(9.2 * x, up, fz)
            kn, an = V3(9.0 * x, 28 + up * .8, fz * .55 + 3.5), f + V3(0, 3, 0)
        s.beam("th" + sd, hip, kn, 1.7, 1.8, SHIN)
        s.box("kn" + sd, kn, (2.4, 3.2, 2.6), SHIN, look(an - kn) @ rot(x=90))
        s.beam("sh" + sd, kn, an, 1.45, 1.55, SHIN)
        s.box("pf" + sd, hip + V3(0, 1, 0), (4.2, 6.5, 5.4), QUILL, P["R"] @ rot(x=16))
        for i in range(3):
            s.beam(f"pg{sd}{i}", hip + V3((-2.6 + 2.6 * i), -3, -2 + i), hip + V3((-2.8 + 2.8 * i), -10.5 - (i % 2), 0 + i), 1.2, .9, QUILL)
        if k == "cast" and x > 0:                                # toes hang
            for i, (dx, dz) in enumerate(((-2.4, -5), (0, -6), (2.4, -5))):
                s.beam(f"to{sd}{i}", an, an + V3(dx, -7.5, dz), 1.1, 1.1, SHIN)
            s.beam("tb" + sd, an, an + V3(0, -4.5, 3), 1.0, 1.0, SHIN)
            t = kn + (an - kn) * .55
        else:
            s.box("an" + sd, f + V3(0, 2.6, 0), (2.2, 1.6, 2.2), SHIN)
            for i, a in enumerate((-24, 0, 24)):
                q = rot(y=-a)
                s.box(f"to{sd}{i}", f + V3(0, 1.0, 0) + q @ V3(0, 0, -6.6), (1.5, 1.0, 6.4), SHIN, q)
            s.box("tb" + sd, f + V3(0, .9, 3.6), (1.4, .9, 3.4), SHIN)
            t = kn + (an - kn) * .70
        if x < 0:                                                # what passengers paid with
            s.box("cr", t, (2.4, 1.0, 2.5), COIN)
            for i in range(3):
                c = t + V3(-2.8 - 1.0 * i, -1.4 - 1.5 * i, -1.2 + .8 * i)
                s.box(f"co{i}", c, (.35, 1.5, 1.5), COIN, rot(z=24 + 20 * i, x=18 * i))


# ---------------------------------------------------------------------------------------------------- body, lamp and tail
BACK = rot(x=38)


def body(s, P):
    k = P["k"]
    with turned(s, P):
        c = V3(0, 59, 1)
        B = lambda *q: c + BACK @ V3(*q)  # noqa: E731
        s.box("b0", B(0, 0, -7), (8.4, 8.4, 9.5), COAT, BACK)
        s.box("b1", B(0, .6, 6), (7.9, 7.6, 8.5), COAT, BACK)
        s.box("b2", B(0, .8, 15), (6.2, 5.8, 5), COAT, BACK)
        s.box("pl0", B(0, 8.8, -8.5), (8.8, .9, 8.0), PALE, BACK)          # two weathered plates on the back
        s.box("pl1", B(0, 8.7, 6.4), (8.2, .8, 6.2), PALE, BACK)
        s.box("br", B(0, -2.5, -15.5), (6.4, 6.8, 3.0), COAT, BACK)
        s.box("nb", B(0, 3, -17), (3.9, 4.4, 4), COAT, BACK)
        sw = {"a": 5, "b": -5, "atk": 18}.get(k, 0)
        for i in range(9):                                                # tail
            x = -6 + 1.5 * i
            q = rot(x=52 - sw + 3 * (i % 2), y=-2.2 * (i - 4))
            L = 13 - .55 * abs(i - 4) - 1.2 * (i % 2)
            s.box(f"t{i}", B(0, 1.2 - .5 * (i % 2), 17) + V3(x, 0, 0) + q @ V3(0, 0, L), (1.0, .7, L), QUILL, q)
        # the ferryman's yoke with his lamp on it
        yo = V3(0, 78, -14)
        q = rot(x=36)
        for x, sd in SIDE:
            s.box("y" + sd, yo + q @ V3(5.4 * x, 0, 0), (1.1, 1.2, 6.8), WOOD, q)
        for i, z in enumerate((-6.6, 6.6)):
            s.box(f"yz{i}", yo + q @ V3(0, 0, z), (6.4, 1.2, 1.1), WOOD, q)
        h = yo + q @ V3(0, 0, -6.6)
        s.beam("ha", h, h + V3(0, -.5, -5.5), 1.0, 1.0, WOOD)
        s.beam("hb", h + V3(0, -.5, -5.5), h + V3(0, -4.2, -6.4), .9, .9, WOOD)
        a = h + V3(0, -4.4, -6.4)
        with s.turn(P["R"].T @ rot(z={"a": 9, "b": -9, "atk": 0}.get(k, 0), x={"atk": -18, "atk_wind": 14, "cast": -8}.get(k, 0)), (0, 0, 0), a):
            for i in range(2):
                s.box(f"l{i}", (0, -1.4 - 2.3 * i, 0), ((1.5, .5, .5) if i else (.5, 1.5, .5)), IRON)
            s.box("ca", (0, -5.6, 0), (2.6, 1.0, 2.6), WOOD)
            s.box("cb", (0, -7.4, 0), (4.9, 1.0, 4.9), WOOD)
            s.box("cc", (0, -19.6, 0), (4.9, 1.1, 4.9), WOOD)
            for x, sd in SIDE:
                for z, zd in SIDE:
                    s.box(f"cp{sd}{zd}", (3.7 * x, -13.5, 3.7 * z), (.75, 5.4, .75), WOOD)
            bright = 1.25 if k == "cast" else 1
            s.box("fl", (0, -13.6, 0), (1.9 * bright, 2.3 * bright, 1.9 * bright), LAMP, glow=15)
            s.box("fm", (0, -13.6, 0), (1.1 * bright, 1.3 * bright, 2.1 * bright), LAMP2, glow=15)


# ---------------------------------------------------------------------------------------------------- neck and mask
def neck(s, P):
    k, st = P["k"], P["st"]
    if k == "atk":
        pts, d = [(0, 78, -12), (0, 80, -22), (0, 74, -34), (0, 65, -46), (0, 55, -57), (0, 47, -66)], V3(0, -.62, -1)
        pts = [T(P, q) if i < 1 else V3(*q) for i, q in enumerate(pts)]
    else:
        w = {"atk_wind": 9, "atk_in": -12, "cast": 3}.get(k, 0)
        pts = [(0, 76, -10), (0, 85, -18), (0, 94, -15), (0, 102, -8.5), (0, 110, -9.5), (0, 114, -17)]
        pts = [T(P, (x + 1.5 * st * i / 5, y, z + w * i / 5)) for i, (x, y, z) in enumerate(pts)]
        d = V3(0, {"atk_wind": -.1, "atk_in": -.5, "cast": -.75}.get(k, -.42), -1)
    for i in range(5):
        a, b = pts[i], pts[i + 1]
        s.beam(f"n{i}", a, b, 3.1 - .10 * i, 3.4 - .12 * i, COAT, over=1.6)
    r = look(d / np.linalg.norm(d))
    if (r @ V3(0, 0, -1)) @ d < 0:
        r = r @ rot(y=180)
    h = pts[-1] + r @ V3(0, 0, -2.5)
    with s.turn(r, (0, 0, 0), h):
        s.box("sk", (0, 1.0, .5), (4.4, 4.2, 5.2), COAT)
        s.box("cr", (0, 4.8, 1.5), (3.0, 1.0, 5.0), PALE)
        s.box("ma", (0, .8, -5.2), (5.5, 5.0, 1.0), MASK)
        s.box("mb", (0, -2.8, -5.8), (3.0, 1.8, 1.0), MASK)
        for x, sd in SIDE:
            s.box("mc" + sd, (5.1 * x, 1.0, -2.4), (.7, 4.8, 3.0), MASK)
            s.box("md" + sd, (5.2 * x, -3.0, -3.4), (.6, 1.6, 1.8), MASK)
            if P["p2"]:                                         # it looks now
                s.box("eo" + sd, (3.1 * x, 1.4, -6.3), (1.8, 1.6, .3), INK)
                s.box("ep" + sd, (3.1 * x, 1.4, -6.6), (.9, .9, .3), WET, glow=14)
            else:
                s.box("ec" + sd, (3.1 * x, 1.0, -6.2), (1.9, .5, .3), INK, rot(z=-7 * x))
                s.box("ef" + sd, (4.5 * x, 1.7, -6.2), (.5, .5, .3), INK)
        for i in range(3):                                      # an oar for a beak: shaft, then blade
            s.box(f"bk{i}", (0, -.6 - .15 * i, -11 - 7.5 * i), (1.7 - .1 * i, 1.4 - .15 * i, 5), WOOD if i == 1 else SHIN)
        s.box("bl", (0, -1.0, -31), (2.0, .9, 4.6), SHIN)
        s.box("bm", (0, -1.0, -35.4), (1.4, .7, 1.6), WOOD)


# ---------------------------------------------------------------------------------------------------- wings
def ember(s, n, p, q, k, i):
    """Fire at a feather tip."""
    w = 1 + .25 * sin(i * 1.7 + {"a": 2, "b": 4, "atk": 1, "cast": 5}.get(k, 0))
    s.box(n + "a", p, (1.7, 1.2, 3.6 * w), F1, q, 15)
    s.box(n + "b", p + q @ V3(.2, .3, 1.8), (1.2, 1.0, 2.8 * w), F2, q, 15)
    s.box(n + "c", p + q @ V3(0, .2, 3.2), (.7, 1.3, 1.7), F3, q, 15)
    for j in range(2):
        s.box(f"{n}d{j}", p + q @ V3(1.8 * (-1) ** j, .8 + j, -4 - 3 * j), (.5, .5, .6), F1 if j else F2, q, 13)


def wing(x):
    def draw(s, P):
        k, st = P["k"], P["st"]
        sh = T(P, (8.6 * x, 69, -5))
        if not P["p2"] and k not in ("cast",):
            # folded: a long shield over the flank
            o = {"atk": 14, "atk_in": 6, "atk_wind": 4}.get(k, 2 + 2 * st * x)
            q = P["R"] @ rot(z=(o + 6) * x) @ rot(x=-14)
            m = sh + q @ V3(3.0 * x, -12, 3)
            s.box("w0", m, (1.9, 14.5, 8.4), COAT, q)
            s.box("w1", m + q @ V3(1.6 * x, 6, -1), (1.2, 9.5, 7.6), PALE, q)
            s.box("w2", sh + q @ V3(1.8 * x, 0, 0), (2.8, 3.6, 5.6), COAT, q)
            for i in range(10):
                z = -6.4 + 1.55 * i
                r = q @ rot(x=-4 - 2.4 * i)
                L = 11.5 + .75 * i - 1.4 * (i % 2)
                s.box(f"f{i}", m + q @ V3((-.6 + .5 * (i % 2)) * x, -11, z) + r @ V3(0, -L, 0), (.8, L, 1.1), QUILL, r)
            for i in range(6):
                r = q @ rot(x=-22 - 3 * i)
                s.box(f"g{i}", m + q @ V3(-1.6 * x, -6, 5.5) + r @ V3(0, -11 - i, 0), (.7, 12 + i, 1.1), QUILL, r)
            return
        up = {"atk_wind": 26, "atk": -12, "atk_in": 6, "cast": 30, "a": 8, "b": -4}.get(k, 14)
        if not P["p2"]:
            up = 24
        fwd = {"atk": 16, "atk_in": 8, "cast": 4}.get(k, 0)
        a0 = P["R"] @ rot(y=fwd * x) @ rot(z=up * x)
        el = sh + a0 @ V3(29 * x, 0, 0)
        a1 = P["R"] @ rot(y=(fwd * 1.4 + 6) * x) @ rot(z=(up * .4 + 22) * x)
        wr = el + a1 @ V3(26 * x, 0, 0)
        s.beam("w0", sh, el, 2.4, 4.4, COAT, over=2.5)
        s.box("w1", (sh + el) / 2 + a0 @ V3(0, 1.6, -2), (13.5, 3.6, 1.8), PALE, a0)
        s.beam("w2", el, wr, 2.1, 4.0, COAT, over=2.0)
        s.box("w3", (el + wr) / 2 + a1 @ V3(0, 1.4, -1.8), (12, 3.2, 1.6), PALE, a1)
        for i in range(9):                                        # secondaries hang from the arm
            t = .06 + .115 * i
            r = a0 @ rot(z=(-4 + 3 * i) * x)
            L = 11.5 + .6 * i - 1.2 * (i % 2)
            s.box(f"f{i}", sh + (el - sh) * t + r @ V3(0, -L, .8 * (i % 2)), (1.7, L, .7), QUILL, r)
        for i in range(8):
            t = .06 + .125 * i
            r = a1 @ rot(z=(12 + 4 * i) * x)
            L = 14 + .7 * i - 1.2 * (i % 2)
            s.box(f"g{i}", el + (wr - el) * t + r @ V3(0, -L, .8 * (i % 2)), (1.7, L, .7), QUILL, r)
        for i in range(7):                                        # primaries, spread like fingers
            ang = 34 - 13.5 * i
            r = a1 @ rot(z=(ang - 14) * x)
            L = 23 - .5 * abs(i - 2) - 1.2 * i
            s.box(f"p{i}", wr + r @ V3(L * x, 0, .7 * (i % 2)), (L, 1.8 - .1 * i, .7), QUILL, r)
            if P["p2"]:
                q = r @ rot(y=90 * x)
                ember(s, f"e{i}", wr + r @ V3((2 * L + 1) * x, 0, 0), q, k, i)
    return draw


if __name__ == "__main__":
    n = lambda x: f"{ID}_{x}_rm"  # noqa: E731
    make(ID, "08_world_bosses.yml", SCALE, {n("body"): body, n("neck"): neck, n("legs"): legs, n("wingr"): wing(1), n("wingl"): wing(-1)}, FRAMES, pose, texel=.62)
