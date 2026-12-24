#!/usr/bin/env python3
"""The Catcher, who has held two hundred years of stones (docs/modules/mob_remake.md §10.13).

    python3 tools/pack/art/mob_catcher.py && python3 tools/pack/art/mob_finish.py pit_catcher

Concept: docs/concepts/bosses/12_catcher_*.webp. Whole it cups the heap in both hands; in a fight it is worn as
pit_catcher_left / _right, the heap in that hand and the other one free. Cast there: the heap is up in the air. Phase 2:
both hands empty and open, six thin arms. Apart: pit_catcher_palm and _fist walk on their fingers, pit_catcher_stump crouches.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import make, mottle
from mob_round import V3, flat, hx, look, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID, F = "pit_catcher", "08_world_bosses.yml"
SCALE = 2.5
SWING = ["atk_wind", "atk_in"]
ONE = ["", "a", "b", "atk", "cast", *SWING]
FRAMES = [*ONE, *("p2" + ("_" + x if x else "") for x in ONE)]

ROCK = mottle(["474947", "5a5c58", "6e706b", "838580"], seed=60, f=.30, top=.16)
ROCKD = mottle(["383a38", "484a47", "595b57"], seed=61, f=.34, top=.14)
HAND = mottle(["70726f", "868885", "9c9e9a", "b3b5b0"], seed=62, f=.26, top=.18)
NAIL = mottle(["a3a5a1", "bcbeb9", "d2d4cf"], seed=63, f=.4, top=.12)
STONE = mottle(["5a5c59", "6d6f6b", "81837f", "939590"], seed=64, f=.4, top=.16)
STONE2 = mottle(["4d4f4c", "5f615d", "71736e"], seed=65, f=.4, top=.16)
ROPE = mottle(["6b4c2c", "8a6438", "a67c4a"], seed=66, f=.9)
TAG = mottle(["70401f", "8f5428", "ab6a36"], seed=67, f=.5, top=.12)
DARK, PIT = flat("141512"), flat("0a0b09")
EYE, EYE2 = flat("e6cf4a"), flat("fff3a0")
V = lambda q: V3(*q)  # noqa: E731


def split(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    return p2, k, {"a": 1, "b": -1}.get(k, 0)


def pose(hold):
    def f(fr):
        p2, k, st = split(fr)
        return dict(p2=p2, k=k, st=st, hold=hold)
    return f


# ---------------------------------------------------------------------------------------------------- hand
def hand(s, n, C, R, x, curl=(28, 34, 30), spread=7, thumb=(24, 30, 26), k=1.0, long=1.0, tags=(), paint=HAND):
    """A right (x 1) or left (-1) hand: palm facing +y of R, fingers to -z, thumb out to x."""
    ends = []
    with s.turn(R, (0, 0, 0), C), s.swell(k):
        s.box(n + "p", (0, 0, 0), (15.6, 4.8, 13.2), paint)
        s.box(n + "h", (0, -.4, 13), (11.5, 5.2, 5.5), paint)
        s.box(n + "b", (0, -4.6, -1.5), (13.4, 1.4, 11), paint)
        for m, (a, b, w, d) in enumerate(((-7.6, 5.5, 6.0, 6.6), (6.4, 6.5, 7.0, 5.4), (-1, -8.2, 13.0, 3.0))):
            s.box(f"{n}m{m}", (a * x, 4.4, b), (w, 1.2, d), NAIL if paint is HAND else paint)       # pads of the palm
        for i in range(4):
            p, q = V3((-11.4 + 7.6 * i) * x, .2, -12.2), rot(y=-spread * (i - 1.5) * x)
            f = (.92, 1.06, 1.0, .8)[3 - i] * long
            for j, L in enumerate((13.2 * f, 10.8 * f, 8.6 * f)):
                q = q @ rot(x=curl[j])
                s.box(f"{n}f{i}{j}", p + q @ V3(0, 0, -L / 2), (3.75 - .2 * j, 3.9 - .3 * j, L / 2 + .5), paint, q)
                if j == 2:
                    s.box(f"{n}n{i}", p + q @ V3(0, .1, -L - .3), (3.0, 3.0, .5), NAIL if paint is HAND else paint, q)
                if j == 0 and i in (0, 3) and tags:
                    s.box(f"{n}r{i}", p + q @ V3(0, 0, -L * .62), (4.2, 4.3, .55), ROPE, q)
                    s.box(f"{n}s{i}", p + q @ V3(0, 0, -L * .8), (4.2, 4.3, .5), ROPE, q @ rot(y=7))
                p = p + q @ V3(0, 0, -L)
            ends.append(p)
        p, q = V3(14.2 * x, .5, 5), rot(y=-52 * x)
        for j, L in enumerate((12 * long, 10 * long, 8 * long)):
            q = q @ rot(x=thumb[j])
            s.box(f"{n}t{j}", p + q @ V3(0, 0, -L / 2), (4.3 - .3 * j, 4.3 - .35 * j, L / 2 + .6), paint, q)
            p = p + q @ V3(0, 0, -L)
    for i, (lx, lz, L) in enumerate(tags):                       # names of the ones who dropped them
        a = V(C) + R @ (V3(lx * x, -3, lz) * k)
        for j in range(3):
            s.box(f"{n}g{i}{j}", a + V3(.6 * (-1) ** j, -(j + .5) * L / 3, 0), (.5, L / 6 + .5, .5), ROPE, rot(z=12 * (-1) ** j))
        s.box(f"{n}w{i}", a + V3(0, -L - 4.4, 0), (2.7, 4.8, .8), TAG, rot(y=20 * i - 25))
        s.box(f"{n}v{i}", a + V3(0, -L - 1.4, 0), (.6, .6, 1.0), DARK, rot(y=20 * i - 25))
        for j in range(3):
            s.box(f"{n}u{i}{j}", a + rot(y=20 * i - 25) @ V3(0, 0, 0) + V3(0, -L - 4.0 - 1.6 * j, 0), (1.5 - .3 * j, .3, .95), DARK, rot(y=20 * i - 25))
    return ends


# ---------------------------------------------------------------------------------------------------- stones
def counted(paint, r, c, h, rich):
    """A stone with a tally cut into its sides."""
    ink = hx("23251f")

    def f(p, n):
        v = paint(p, n)
        if not rich:
            return v
        q, m = (p - c) @ r, np.asarray(n) @ r
        a = int(np.argmax(np.abs(m)))
        if a == 1:
            return v
        u, w = (q[:, 2] if a == 0 else q[:, 0]) / h, q[:, 1] / h
        bar = np.zeros(len(p), bool)
        for b in (-.42, -.14, .14, .42):
            bar |= (np.abs(u - b + .06 * w) < .065) & (np.abs(w) < .46)
        if rich > 1:
            bar |= (np.abs(w - .75 * u) < .085) & (np.abs(u) < .62)
        return np.where(bar[:, None], ink, v)
    return f


def heap(s, H, k=1.0, n="s", shake=0.):
    with s.turn(np.eye(3), (0, 0, 0), H), s.swell(k):
        i = 0
        for cnt, r, y, h, off in ((7, 18.5, 9, 9.4, 0), (6, 14.5, 23, 9.0, 24), (4, 9.2, 36, 8.4, 10), (1, 1.5, 47, 8.4, 0)):
            for j in range(cnt):
                a = rad(360 / cnt * j + off + 180)
                q = rot(y=-math.degrees(a) + 23 * ((i * 5) % 7 - 3) / 3, x=17 * ((i * 3) % 5 - 2) / 2 + shake, z=15 * ((i * 4) % 7 - 3) / 3)
                e = h * (.84 + .055 * ((i * 7) % 6))
                c = V3(r * sin(a), y + 2.2 * ((i * 3) % 4 - 1.5) * .6, r * cos(a))
                s.box(f"{n}{i}", c, (e, e * .94, e), counted(STONE if i % 3 else STONE2, s.base[0] @ q, s.at(c * k), e * k, i % 4), q)
                i += 1
        s.box(n + "c", (0, 16, 0), (13, 15, 13), STONE2, rot(y=20))


# ---------------------------------------------------------------------------------------------------- body
def lean(P):
    k = P["k"]
    p = {"atk": -22, "atk_in": -10, "atk_wind": 9, "cast": 5}.get(k, 0)
    d = {"atk": -7, "atk_in": -3, "cast": -2}.get(k, 0) + .8 * abs(P["st"])
    return rot(x=p, z=2.2 * P["st"]), V3(0, 32 + d, 0)


def top(P, q):
    R, O = lean(P)
    return O + R @ (V(q) - V3(0, 32, 0))


def body(s, P, low=0):
    R, O = lean(P)
    k, st = P["k"], P["st"]
    O = O - V3(0, low, 0)
    with s.turn(R, (0, 0, 0), O - R @ V3(0, 32, 0)):
        s.box("tc", (0, 48, 3.2), (13.4, 13.2, 9.4), ROCK)
        for x, d in ((1, "r"), (-1, "l")):
            s.box("tf" + d, (10.6 * x, 48, -9), (3.3, 13.2, 3.4), ROCK)
        s.box("tu", (0, 57.4, -9), (7.6, 3.9, 3.4), ROCK)
        s.box("td", (0, 37.9, -9), (7.6, 3.2, 3.4), ROCK)
        s.box("sill", (0, 41.6, -10.6), (6.9, .8, 2.6), NAIL)
        s.box("pit", (0, 47.5, -6.4), (7.5, 6.4, .5), PIT)
        big = 1.5 if k == "cast" else 1.0
        s.box("ey", (0, 47.6, -7.4), (2.7 * big, 2.7 * big, .8), EYE, glow=15)
        s.box("ez", (0, 47.6, -7.8), (1.5 * big, 1.5 * big, .8), EYE2, glow=15)
        s.box("cap", (1, 62.0, 1), (10.5, 1.4, 9.2), ROCK, rot(y=3))
        s.box("cap2", (-3, 63.6, 2), (6.5, .8, 6), ROCKD, rot(y=-6))
        s.box("wa", (0, 33.4, 1), (10.4, 2.6, 8.4), ROCK)
        for x, d in ((1, "r"), (-1, "l")):
            s.box("wb" + d, (9.8 * x, 36, -4), (1.2, 2.2, 3.2), NAIL)
    for x, d in ((1, "r"), (-1, "l")):
        fz = -8 * st * x + {"atk": -7, "atk_in": -3}.get(k, 0) * (-x)
        up = 4 if st * x > 0 else 0
        f = V3((14 + low * .25) * x, up, fz)
        hip = O + R @ V3(6.6 * x, -2, 0)
        kn = f + V3(-.4 * x, 16.5 - low * .35, -2.5)
        s.beam("th" + d, hip, kn, 5.0, 5.4, ROCK)
        s.box("kp" + d, kn + V3(0, .8, -1.8), (5.2, 2.0, 4.6), HAND, rot(x=-14, z=-9 * x))
        s.box("sh" + d, f + V3(0, 9.6 - low * .15, .8), (5.6, 6.6 - low * .15, 5.4), ROCK)
        s.box("ft" + d, f + V3(0, 2.4, -1.6), (7.6, 2.4, 7.6), HAND)
        for i in range(4):
            s.box(f"to{d}{i}", f + V3(-5.7 + 3.8 * i, 1.8, -9.6), (1.7, 1.8, 1.6), HAND)


def arm(s, n, a, e, w, thin=1.0):
    s.beam(n + "u", a, e, 5.6 * thin, 6.0 * thin, ROCK, over=2)
    s.box(n + "e", V(e), (6.6 * thin,) * 3, ROCKD, look(V(w) - V(e)))
    s.beam(n + "o", e, w, 7.6 * thin, 7.8 * thin, ROCK, over=1.5)
    d = V(w) - V(e)
    q = look(d)
    s.box(n + "x", V(e) + d * .16 + q @ V3(0, 0, 0), (8.6 * thin, 8.7 * thin, 1.5), ROCKD, q)


UP = rot(y=180) @ rot(x=90)          # palm ahead, fingers up
DOWN = rot(z=180)                    # palm to the ground
TAGS = ((-13, -6, 12), (3, -13, 9), (15, 6, 15))


def cupped(x):
    def draw(s, P):
        k, st = P["k"], P["st"]
        T = lambda *q: top(P, q)  # noqa: E731
        n = "r" if x > 0 else "l"
        a = T(13 * x, 47, 1)
        if P["p2"]:                                              # empty at last
            z = {"a": 4, "b": -4}.get(k, 0)
            if k == "atk":
                e, w, C, R, c = T(29 * x, 46, -8), V3(25 * x, 22, -40), V3(23 * x, 8, -58), DOWN, (6, 14, 16)
            elif k == "cast":
                e, w, C, R, c = T(28 * x, 44, -4), T(34 * x, 62, -26), T(33 * x, 70, -42), rot(x=14, z=12 * x), (16, 20, 18)
            else:
                up = {"atk_wind": 18, "atk_in": -8}.get(k, 0)
                e, w, C = T(29 * x, 43 + up * .3, 2), T(46 * x, 66 + up, z - 2), T(54 * x, 84 + up * 1.2, z - 5)
                R, c = rot(z=-26 * x) @ rot(x=-up * .6) @ UP, (9, 15, 13)
            arm(s, "", a, e, w)
            hand(s, "h", C, R, x, c, 11, (10, 14, 12), tags=TAGS[:2])
            return
        h = {"cast": 9, "atk_wind": 5, "atk": -6}.get(k, 0) + 1.2 * st * x
        e, w = T(26.5 * x, 42, 5), T(19 * x, 78 + h * .8, 3)
        arm(s, "", a, e, w)
        o = 12 if k == "cast" else 0
        hand(s, "h", T(25 * x, 91 + h, -4), rot(z=(21 - o) * x), x, (26 - o, 34 - o, 30 - o), 9, tags=TAGS)
    return draw


def whole(s, P):
    k = P["k"]
    if P["p2"]:
        s.box("sc", top(P, (0, 48, 3)), (3, 3, 3), STONE2)
        return
    y = {"cast": 30, "atk_wind": 7, "atk": -6}.get(k, 0)
    heap(s, top(P, (0, 97 + y, -5)), 1.18, shake=4 * P["st"])


def thin(s, P):
    """Six more arms, out of the big ones."""
    if not P["p2"]:
        s.box("0u", top(P, (0, 48, 3)), (2, 2, 2), ROCK)
        return
    k, st = P["k"], P["st"]
    w = {"cast": 12, "atk": -8, "a": 4, "b": -4}.get(k, 0)
    i = 0
    for x in (1, -1):
        for (a, e, c, r) in (((24, 50, 3), (31, 70, 0), (34, 86, -3), -8), ((33, 46, -2), (52, 45, -8), (68, 46 + w, -14), -78), ((25, 40, -3), (38, 27, -12), (50, 17 + w, -20), -122)):
            A, E, C = (top(P, (q[0] * x, q[1], q[2])) for q in (a, e, c))
            s.beam(f"{i}u", A, E, 2.0, 2.2, ROCK, over=1)
            s.beam(f"{i}o", E, C, 1.7, 1.9, HAND, over=1)
            hand(s, f"{i}h", C + (C - E) / np.linalg.norm(C - E) * 3, rot(z=(r + 3 * w * .5) * x) @ UP, x, (18, 28, 26), 13, (16, 24, 20), k=.34)
            i += 1


def held(h, x):
    """An arm while the heap lies in hand ``h``: the holding one, or the free one that strikes."""
    def draw(s, P):
        k, st = P["k"], P["st"]
        T = lambda *q: top(P, q)  # noqa: E731
        a = T(13 * x, 47, 1)
        if x == h:
            y = {"cast": 14, "atk_wind": -3, "atk": -4}.get(k, 0) + 1.4 * st
            e, w, C = T(29 * x, 42, 5), T(30 * x, 74 + y * .8, 3), T(29 * x, 87 + y, -3)
            if k == "atk":
                C = C + V3(3 * x, 0, 8)
                w = w + V3(3 * x, 0, 7)
            o = 14 if k == "cast" else 0
            arm(s, "", a, e, w)
            hand(s, "h", C, rot(z=(9 - .5 * o) * x), x, (30 - o, 38 - o, 32 - o), 10, (30 - o, 34 - o, 28 - o), tags=TAGS)
            return
        if k == "atk":
            e, w, C, R, c = T(28 * x, 46, -9), V3(26 * x, 24, -38), V3(24 * x, 9, -56), DOWN, (52, 78, 66)
        elif k == "atk_wind":
            e, w, C, R, c = T(31 * x, 58, 8), T(42 * x, 84, 12), T(44 * x, 103, 8), rot(x=22) @ UP, (70, 82, 60)
        elif k == "atk_in":
            e, w, C, R, c = T(31 * x, 54, -4), T(38 * x, 68, -26), T(38 * x, 66, -44), rot(x=-62) @ UP, (66, 82, 62)
        else:
            e, w, C, R, c = T(30 * x, 42, 3), T(45 * x, 60 + 2 * st * x, -8), T(51 * x, 77 + 2 * st * x, -13), rot(z=-14 * x) @ rot(x=-14) @ UP, (24, 36, 30)
        arm(s, "", a, e, w)
        hand(s, "h", C, R, x, c, 8 if k in ("", "a", "b", "cast") else 1, (24, 34, 30), tags=TAGS[:2])
    return draw


def one_heap(h):
    def draw(s, P):
        k = P["k"]
        if k == "cast":                                          # up in the air: a prop now
            s.box("sc", top(P, (29 * h, 80, 0)), (3, 3, 3), STONE2)
            return
        y = {"atk_wind": -3, "atk": -4}.get(k, 0) + 1.4 * P["st"]
        c = top(P, (29 * h, 92 + y, -3))
        heap(s, c + (V3(3 * h, 0, 8) if k == "atk" else V3(0, 0, 0)), 1.0, shake=3 * P["st"])
    return draw


# ---------------------------------------------------------------------------------------------------- apart
def stump(s, P):
    k = P["k"]
    body(s, P, low=9)
    for x, d in ((1, "r"), (-1, "l")):
        R, O = lean(P)
        T = lambda *q: O - V3(0, 9, 0) + R @ (V(q) - V3(0, 32, 0))  # noqa: E731,B023
        a, e = T(12 * x, 48, 1), T(27 * x, 52 + {"cast": 5, "a": 2, "b": -2}.get(k, 0), -1)
        s.beam("st" + d, a, e, 7.4, 7.6, ROCK)
        q = look(e - a)
        for i in range(9):
            u, v = -5 + 5 * (i % 3), -5 + 5 * (i // 3)
            L = 1.6 + 1.3 * ((i * 5) % 4)
            out = (e - a) / np.linalg.norm(e - a)
            s.box(f"sb{d}{i}", e + q @ V3(u, v, 0) + out * L * .7, (2.3, 2.3, L), ROCKD if i % 2 else HAND, q)


def walker(x):
    """A hand on its own feet."""
    def draw(s, P):
        k, st = P["k"], P["st"]
        up, pitch, c, sp = 0, 0, (-16, 60, 40), 15
        if k == "atk_wind":
            up, pitch = 17, 26
        elif k == "atk_in":
            up, pitch = 9, -6
        elif k == "atk":
            up, pitch, c, sp = (-8, 0, (50, 80, 62), 2) if x > 0 else (-4, -16, (-8, 52, 34), 18)
        elif k == "cast":
            up, pitch = -3, 8
        R = rot(x=pitch, z=5 * st)
        C = V3(0, 21.5 + up + 1.2 * abs(st), 4)
        t = (18 + 8 * st, 34, 30)
        ends = hand(s, "h", C, R @ DOWN, x, (c[0] + 5 * st, c[1], c[2] - 6 * st), sp, t if k != "atk" else (40, 50, 40), long=1.5, tags=())
        a, b = C + R @ V3(0, 3, 9), C + R @ V3(0, 27, 12)
        s.beam("fa", a, b, 8.4, 8.0, ROCK)
        q = look(b - a)
        s.box("fx", a + (b - a) * .22, (10.4, 10.0, 2.4), HAND, q)
        for i in range(9):
            u, v = -5.4 + 5.4 * (i % 3), -5.2 + 5.2 * (i // 3)
            L = 1.4 + 1.2 * ((i * 5) % 4)
            s.box(f"sb{i}", b + q @ V3(u, v, 0) + R @ V3(0, L * .7, 0), (2.4, 2.4, L), ROCKD if i % 2 else ROCK, q)
        for i, (lx, lz, L) in enumerate(((15, 2, 7), (-14, -4, 9))):
            p = C + R @ V3(lx * x, 1, lz)
            s.box(f"ro{i}", p + V3(0, -L / 2, 0), (.5, L / 2, .5), ROPE)
            s.box(f"tg{i}", p + V3(0, -L - 3.6, 0), (2.5, 4.2, .8), TAG, rot(y=30 * i - 10))
        return ends
    return draw


if __name__ == "__main__":
    n = lambda m, x: f"{m}_{x}_rm"  # noqa: E731
    make(ID, F, SCALE, {n(ID, "body"): body, n(ID, "handr"): cupped(1), n(ID, "handl"): cupped(-1), n(ID, "heap"): whole, n(ID, "thin"): thin}, FRAMES, pose(0), texel=.62)
    for h, nm in ((1, "right"), (-1, "left")):
        m = f"{ID}_{nm}"
        make(m, F, SCALE, {n(m, "body"): body, n(m, "handr"): held(h, 1), n(m, "handl"): held(h, -1), n(m, "heap"): one_heap(h)}, ONE, pose(h), (), texel=.62)
    make(f"{ID}_stump", F, SCALE, {f"{ID}_stump_rm": stump}, ONE, pose(0), (), texel=.7)
    make(f"{ID}_fist", F, SCALE, {f"{ID}_fist_rm": walker(1)}, ONE, pose(0), (), texel=.7)
    make(f"{ID}_palm", F, SCALE, {f"{ID}_palm_rm": walker(-1)}, ONE, pose(0), (), texel=.7)
