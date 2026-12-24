#!/usr/bin/env python3
"""The Millkeeper (docs/modules/mob_remake.md §10.14).

    python3 tools/pack/art/mob_millstone.py && python3 tools/pack/art/mob_finish.py rift_millstone

Concept: docs/concepts/bosses/13_millstone_*.webp. The eye sits down in the hopper's front. Phase 2: the runner stone floats
over a fountain of grain. rift_millstone_dust is what is left standing while it rolls (the wheel itself is a prop).
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import make, mottle
from mob_round import SIDE, V3, flat, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID, F, SCALE = "rift_millstone", "12_rift_guardians.yml", 1.7
SWING = ["atk_wind", "atk_in"]
ONE = ["", "a", "b", "atk", "cast", *SWING]
FRAMES = [*ONE, *("p2" + ("_" + x if x else "") for x in ONE)]

STONE = mottle(["565450", "6d6a65", "85827c", "9d9a94"], seed=70, f=.5, top=.14)
STONED = mottle(["45433f", "595651", "6d6a64"], seed=71, f=.5, top=.12)
RIM = mottle(["8b8882", "a19e98", "b9b6b0"], seed=72, f=.6, top=.12)
WOOD = mottle(["4e2f18", "6b4223", "85552f", "9c683c"], seed=73, f=.45, top=.14)
STRAW = mottle(["a07a2c", "bd953e", "d6b052", "e8c86c"], seed=74, f=.8, top=.12)
STRAWD = mottle(["7e5f22", "98752c", "b18c3a"], seed=75, f=.8, top=.12)
GRAIN = mottle(["c8942a", "e2b23c", "f4cf60"], seed=76, f=1.2)
PIT, EYE, EYE2 = flat("191714"), flat("f2cf2e"), flat("fff29c")


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    pitch = {"atk_wind": 14, "atk_in": -16, "atk": -34, "cast": 5}.get(k, 0)
    roll = {"atk_wind": -8, "atk": 10}.get(k, 0) + 3 * st
    O = V3(1.2 * st, 30 + .8 * abs(st) - {"atk": 6, "atk_in": 2}.get(k, 0), {"atk": -7, "atk_in": -3, "atk_wind": 3}.get(k, 0))
    return dict(p2=p2, k=k, st=st, R=rot(x=pitch, y={"atk_wind": -14, "atk_in": 8, "atk": 16}.get(k, 0), z=roll), O=O)


def turned(s, P):
    return s.turn(P["R"], (0, 0, 0), P["O"] - P["R"] @ V3(0, 30, 0))


def T(P, q):
    return P["O"] + P["R"] @ (V3(*q) - V3(0, 30, 0))


def stone(s, n, y, h, q=None, r=24, top=True):
    """An eight-sided stone with a paler worn rim."""
    q = np.eye(3) if q is None else q
    s.drum(n + "d", (0, y, 0), r, h, STONE, q)
    for j, yy in enumerate((y + h - .9, y - h + .9)):
        s.drum(n + f"r{j}", (0, yy, 0), r + .35, .9, RIM, q)
    if top:                                                      # furrows of the dressing
        for j in range(8):
            s.box(f"{n}f{j}", rot(y=45 * j + 12) @ V3(r / 6, y + h + .1, -.58 * r), (.5, .25, .29 * r), STONED, rot(y=45 * j + 12) @ rot(y=16))


def hopper(s, y):
    for x, z, a, b in ((0, -4.6, 5.4, .9), (0, 4.6, 5.4, .9), (-4.8, 0, .9, 4.0), (4.8, 0, .9, 4.0)):
        s.box(f"hp{x}{z}", (x, y + .3, z), (a, .7, b), RIM)
    s.box("ho", (0, y + .05, 0), (4.2, .3, 4.0), PIT)
    s.box("hg", (1.2, y + .3, .8), (2.2, .25, 1.6), GRAIN, rot(y=20))


def eye(s, y, big=1.0):
    s.box("ek", (0, y, -22.0), (3.2, 3.2, .7), PIT)
    for i, (x, dy, a, b) in enumerate(((0, 3.5, 3.9, .6), (0, -3.5, 3.9, .6), (3.5, 0, .6, 3.2), (-3.5, 0, .6, 3.2))):
        s.box(f"ef{i}", (x, y + dy, -22.4), (a, b, .7), STONED)
    s.box("ee", (0, y, -22.6), (1.7 * big, 1.7 * big, .5), EYE, glow=15)
    s.box("ei", (-.2, y + .2, -22.9), (.9 * big, .9 * big, .4), EYE2, glow=15)


def runner(s, P):
    """Runner stone; it rises off its bed in phase 2."""
    k = P["k"]
    with turned(s, P):
        if not P["p2"]:
            a = {"a": 5, "b": -5, "cast": 10}.get(k, 0)
            stone(s, "u", 63.6, 8.4, rot(y=a))
            hopper(s, 72)
            eye(s, 63, 1.25 if k == "cast" else 1)
            return
        lift = {"cast": 34, "atk": 12, "atk_wind": 26, "a": 21, "b": 19}.get(k, 20)
        a = {"a": 14, "b": -8, "cast": 30, "atk": 22}.get(k, 0)
        with s.turn(rot(x=11 + (4 if k == "a" else 0), z=5), (0, 0, 0), (0, 63.6 + lift, 0)):
            stone(s, "u", 0, 8.4, rot(y=a))
            hopper(s, 8.4)
            s.box("un", (0, -8.6, 0), (4.5, .4, 4.5), PIT)
            s.box("uo", (0, -8.9, 0), (2.2, .8, 2.2), RIM)
            eye(s, 0, 1.2)


def grain(s, P):
    """What comes up between the stones."""
    k = P["k"]
    with turned(s, P):
        if not P["p2"]:
            for i in range(10):
                a = rad(36 * i + 8)
                s.box(f"g{i}", (22.4 * sin(a), 53.8, 22.4 * cos(a)), (3.2, .4, 1.2), GRAIN, rot(y=math.degrees(a)))
            return
        t = {"a": 1, "b": 2, "cast": 3, "atk": 4, "atk_wind": 5, "atk_in": 6}.get(k, 0)
        for i in range(10):                                      # the heap in the bed stone
            a = rad(36 * i + 8)
            s.box(f"g{i}", (11 * sin(a), 53.5 + 1.2 * (i % 3), 11 * cos(a)), (6.5, 1.6, 6.0), GRAIN, rot(y=math.degrees(a), x=12))
        for i in range(54):                                      # the fountain
            u = ((i * .618 + t * .17) % 1.0)
            a = rad(137.5 * i + 20 * t)
            r = 2 + 27 * u ** 1.1 * (.55 + .45 * ((i * 7) % 5) / 4)
            y = 55 + 74 * u * (1 - u) * (.62 + .1 * ((i * 3) % 5)) - 9 * u
            s.box(f"p{i}", (r * sin(a), y, r * cos(a)), (.75, 1.25, .75), GRAIN, rot(x=40 * i, z=25 * i), 6)


def tuft(s, n, c, w, L, m, q, seed=0, paint=(STRAW, STRAWD)):
    """A sheaf: m strips side by side hanging from c."""
    for i in range(m):
        x = -w + 2 * w * (i + .5) / m
        l = L * (.84 + .1 * ((i * 5 + seed) % 4))
        r = q @ rot(z=7 * x / w, x=-3 * ((i + seed) % 3))
        s.box(f"{n}{i}", c + q @ V3(x, 0, -.6 * ((i + seed) % 2)) + r @ V3(0, -l / 2, 0), (w / m * 1.18, l / 2, .9), paint[(i + seed) % 3 == 0], r)


def body(s, P):
    k = P["k"]
    with turned(s, P):
        stone(s, "l", 44.8, 7.6, top=False)
        s.drum("gap", (0, 53.6, 0), 19.5, 2.0, PIT)
        s.drum("wa", (0, 35.6, 0), 17.5, 2.2, STONED)
        sw = {"a": 6, "b": -6, "atk": -12, "atk_wind": 8}.get(k, 0)
        for j, (r0, L, m, y, fl) in enumerate(((17.8, 17.5, 22, 37.0, 15), (15.0, 20.5, 18, 36.0, 9))):
            for i in range(m):
                a = 360 / m * (i + .5 * j)
                l = L * (.82 + .09 * ((i * 7 + j) % 4))
                q = rot(y=a) @ rot(x=fl + sw * cos(rad(a)))
                c = rot(y=a) @ V3(0, y, -r0) + q @ V3(0, -l / 2, 0)
                s.box(f"s{j}{i}", c, (2.75, l / 2, .8), STRAWD if (i + j) % 3 == 0 else STRAW, q)


def legs(s, P):
    k, st = P["k"], P["st"]
    for x, d in SIDE:
        hip = T(P, (9.5 * x, 33, 0))
        f = V3(10.5 * x, 4.5 if st * x < 0 else 0, -7 * st * x + (7 * x if k == "atk" else 0))
        up = f + V3(0, 16, .6)
        s.beam("th" + d, hip, up, 5.2, 5.4, STONED)
        s.box("sh" + d, f + V3(0, 11.2, .5), (6.6, 6.6, 6.4), STONE)
        s.box("kn" + d, f + V3(2.2 * x, 17.0, -1.0), (3.8, 2.4, 5.6), RIM)
        s.box("ft" + d, f + V3(0, 3.2, -1), (7.8, 3.2, 8.4), STONE)
        s.box("fr" + d, f + V3(0, 6.0, -1), (7.9, .6, 8.5), RIM)
        for i in (-1, 1):
            s.box(f"fc{d}{i}", f + V3(2.7 * i, 3.0, -9.3), (.45, 2.6, .5), PIT)


def arms(s, P):
    """Left: a stone fist. Right: the crank that nobody turns."""
    k, st = P["k"], P["st"]
    a = T(P, (-25, 59, 0))
    if k == "atk":
        e, h = T(P, (-34, 44, -16)), T(P, (-28, 36, -34))
    elif k == "atk_wind":
        e, h = T(P, (-37, 62, 10)), T(P, (-38, 80, 14))
    elif k == "atk_in":
        e, h = T(P, (-38, 56, -10)), T(P, (-36, 60, -28))
    elif k == "cast":
        e, h = T(P, (-37, 58, -4)), T(P, (-42, 74, -8))
    else:
        e, h = T(P, (-32.5, 40, 1 - 5 * st)), T(P, (-36, 25, -3 - 9 * st))
    from mob_round import look
    s.beam("lu", a, e, 3.6, 3.8, STONED)
    m = e + (h - e) * .35
    s.beam("lf", e, m, 5.0, 5.2, STONE, over=2)
    q = look(h - e)
    s.box("lr", e + (h - e) * .5, (5.9, 6.0, 1.0), RIM, q)
    s.box("lh", h, (6.6, 6.7, 6.2), STONE, q)
    d = (e - a) / np.linalg.norm(e - a)
    u = P["R"]
    tilt = {"atk_wind": -60, "atk": -10, "cast": -50, "atk_in": -40}.get(k, -20)
    tuft(s, "ls", a + u @ V3(2.5, 6.0, -5.5), 0.1 + 4.6, 17, 7, u @ rot(z=tilt) @ rot(y=90), 1)
    tuft(s, "lt", a + u @ V3(1.0, 7.0, 0), 6.8, 19, 9, u @ rot(z=tilt) @ rot(y=90), 2)
    s.box("lc", a + u @ V3(1.0, 5.0, 0), (4.6, 4.2, 7.4), STRAW, u @ rot(z=tilt))
    for z in (-7.2, 7.2):
        tuft(s, f"lz{z}", a + u @ V3(-.5, 7.0, z), 5.6, 18, 5, u @ rot(z=tilt * .9), 4)
        tuft(s, f"rz{z}", T(P, (26.5, 65, z)), 5.4, 18, 5, u @ rot(z=15), 5)
    # the right side
    tuft(s, "rt", T(P, (25.5, 65, 0)), 6.4, 19, 9, u @ rot(z=17) @ rot(y=-90), 3)
    s.box("rc", T(P, (24.5, 63, 0)), (3.6, 3.6, 6.8), STRAW, u @ rot(z=14))
    spin = {"a": 16, "b": -16, "cast": 60, "atk_wind": -30, "atk_in": 20, "atk": 50}.get(k, 0)
    with turned(s, P), s.turn(rot(x=spin), (0, 0, 0), (27, 60, 0)):
        s.box("ax", (7, 0, 0), (9.5, 2.5, 2.5), WOOD, rot(z=-6))
        s.box("ab", (13.6, .4, 0), (1.0, 3.1, 3.1), STONED, rot(z=-6))
        s.box("ar", (12.4, 13.2, 0), (2.2, 13.0, 2.2), WOOD, rot(z=9))
        s.box("aj", (10.2, 24.6, 0), (3.4, 3.7, 3.4), WOOD, rot(z=9))
        s.box("ah", (20.0, 27.0, 0), (9.0, 2.2, 2.2), WOOD, rot(z=9))


def dust(s, P):
    """Chaff round the wheel as it rolls."""
    t = {"a": 1, "b": 2, "atk": 3, "cast": 4}.get(P["k"], 0)
    for i in range(22):
        a = rad(137.5 * i + 40 * t)
        r = 10 + 14 * ((i * 5) % 7) / 6
        s.box(f"d{i}", (r * sin(a), 2 + 12 * ((i * 3 + t) % 5) / 5, 6 + r * cos(a)), (1.8, .4, .5), STRAW if i % 2 else GRAIN, rot(y=50 * i, z=30 * i + 20 * t))


def wheel(s, c):
    """The whole keeper on edge, for the stage prop: stones, tucked skirt, crank."""
    with s.turn(rot(z=90), (0, 0, 0), c):
        stone(s, "u", 8.6, 7.4, r=16)
        stone(s, "l", -7.4, 6.8, top=False, r=16)
        s.drum("gap", (0, .4, 0), 13, 1.6, PIT)
        hopper(s, 16)
        for i in range(16):
            q = rot(y=22.5 * i) @ rot(x=68)
            s.box(f"s{i}", rot(y=22.5 * i) @ V3(0, -14.6, -8) + q @ V3(0, -4.5, 0), (2.3, 5.4, .8), STRAWD if i % 3 == 0 else STRAW, q)
        for i in range(8):
            a = rad(45 * i)
            s.box(f"g{i}", (13.5 * sin(a), .6, 13.5 * cos(a)), (2.6, .5, 1.4), GRAIN, rot(y=45 * i))


if __name__ == "__main__":
    n = lambda x: f"{ID}_{x}_rm"  # noqa: E731
    make(ID, F, SCALE, {n("body"): body, n("runner"): runner, n("grain"): grain, n("legs"): legs, n("arms"): arms}, FRAMES, pose, texel=.9)
    make(ID + "_dust", F, SCALE, {ID + "_dust_rm": dust}, ONE, pose, ())
