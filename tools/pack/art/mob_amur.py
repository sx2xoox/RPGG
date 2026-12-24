#!/usr/bin/env python3
"""Amur, the master of the pit: the abyss floor got up and walked, mine and all (docs/modules/mob_remake.md §10.7).

    python3 tools/pack/art/mob_amur.py && python3 tools/pack/art/mob_finish.py amur

Concept: docs/concepts/bosses/06_amur_*.webp. A jaw split four ways. Phase 2: the dark comes out through the cracks in
its back. The four beasts it falls apart into walk in the same body at half size, each with a head of its own.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import IRON, make, mottle
from mob_round import SIDE, V3, flat, hx, look, noise, ramp, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID = "devourer_amur"
SCALE = 3.4
SWING = ["atk_wind", "atk_in"]
FRAMES = ["", "a", "b", "atk", "cast", *SWING, "p2", "p2_a", "p2_b", "p2_atk", "p2_cast", *("p2_" + x for x in SWING)]


def hang(cols, seed, f=.34, top=.16):
    """Stone skin: blotches drawn long downwards, like dripstone."""
    cols = [hx(c) for c in cols]
    return lambda p, n: ramp(-.06 + .66 * noise(p * V3(1, .30, 1), f, seed) + .34 * noise(p * V3(1, .4, 1), f * 2.7, seed + 1) + top * max(0, n[1]) + .04, cols)


ROCK = hang(["2f2b31", "4d484b", "6f6966", "8d867e"], 111, .42)
ROCKD = hang(["1d1b22", "2b2830", "3a363e"], 112, top=.05)
RUBBLE = mottle(["17161c", "25242b", "35333b", "494650"], seed=113, f=.35, top=.25)
BONE = mottle(["6d645f", "8b817a", "a59b90", "bcb3a5"], seed=114, f=.3)
TOOTH = mottle(["a79c7c", "c6bd9c", "ddd6b9", "ece7d2"], seed=115, f=.4)
GUM = mottle(["2c0e2c", "431643", "5a2158"], seed=116, f=.35)
VOID1, VOID2 = flat("180720"), flat("09030d")
TIMBER = mottle(["593615", "77491f", "95602b", "ad7739"], seed=117, f=.4)
TIMBERD = mottle(["3d240e", "533318", "6a4320"], seed=118, f=.4)
STEEL = mottle(["6d7076", "8d9096", "abaeb2"], seed=119, f=.5)
TENT = mottle(["140a20", "22112f", "34194b", "512a74"], seed=120, f=.45, top=.1)
F2, F3 = flat("ff9f2b"), flat("ffe27a")


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    return dict(p2=p2, k=k, st=st,
                open={"atk_wind": 40, "atk_in": 24, "atk": 3, "cast": 46}.get(k, 22 + 2 * st),
                push={"atk_wind": 8, "atk_in": -8, "atk": -17, "cast": 2}.get(k, 0),
                nod={"atk_wind": 9, "atk_in": 0, "atk": -6, "cast": 5}.get(k, 1.2 * st),
                lift=1.2 * abs(st) + (5 if k == "atk_wind" else 0))


# ---------------------------------------------------------------------------------------------------- body
def trunk(s, P):
    y = P["lift"]
    s.box("core", (0, 52 + y, -8), (30, 24, 50), ROCKD)
    s.box("bel", (0, 30 + y, 8), (24, 7, 34), ROCKD)
    for i, (z, hl, w, t) in enumerate(((-52, 9, 33, 78), (-34, 11, 36, 81), (-12, 13, 38, 84), (14, 14, 38, 84), (38, 11, 34, 77))):
        s.box(f"tp{i}", (0, t - 5 + y, z), (w - 2, 5, hl), ROCK, rot(x=(-2, -1, 0, 1, 4)[i]))
        for x, k in SIDE:
            for j in range(3):             # slabs of skin, their lower edge ragged
                L = 17 + 4 * sin(i * 2.7 + j * 1.9) - (5 if i in (0, 4) else 0)
                s.box(f"sl{i}{k}{j}", ((w - .6 + .5 * (j % 2)) * x, t - L + y, z + (j - 1) * hl * .66), (2.6, L, hl * .36), ROCK, rot(z=-2.5 * x))
            s.box(f"ed{i}{k}", ((w - 5) * x, t - 1 + y, z), (4.4, 3.4, hl + .6), ROCK, rot(z=-24 * x))
            s.box(f"lo{i}{k}", ((w - 6) * x, 42 + y, z), (3.6, 12, hl), ROCKD, rot(z=9 * x))
    s.box("nk", (0, 50 + y, -61), (27, 22, 8), ROCKD)
    for i in range(7):
        s.box(f"nf{i}", (-24 + 8 * i, 68 - (i % 2) * 3 + y, -64.5), (4.4, 10 + 2 * sin(i * 2), 3), ROCK, rot(x=-4))
    if P["p2"]:                             # the dark stands in the cracks
        for x, k in SIDE:
            for i, (z, yy, L, a) in enumerate(((-24, 62, 13, 12), (0, 56, 17, -9), (22, 62, 14, 15), (-6, 70, 9, 58), (30, 50, 8, -40))):
                s.box(f"ck{k}{i}", (39.6 * x, yy + y, z), (.9, L, 2.0), TENT, rot(x=a))
                s.box(f"cg{k}{i}", (40.3 * x, yy + y, z), (.6, L * .7, .7), flat("7a3fb4"), rot(x=a), glow=9)


def fore(side):
    x = 1 if side == "r" else -1

    def draw(s, P):
        y = P["lift"]
        st = P["st"] * x
        sw = {"atk_wind": (12, -8), "atk_in": (4, -10), "atk": (0, -14), "cast": (0, 2)}.get(P["k"], (5 * max(0, st), -9 * st))
        sh, el = V3(39 * x, 66 + y, -36), V3(58 * x, 42 + sw[0] * .6 + y * .5, -28 + sw[1] * .4)
        ft = V3(62 * x, 8 + sw[0], -40 + sw[1])
        s.beam("up", sh, el, 13.5, 14, ROCK, over=5)
        s.beam("up2", sh + V3(0, -9, 1), el + V3(-1 * x, -8, 1), 11, 9, ROCKD, over=2)
        s.box("cap", el + V3(1 * x, 1, 0), (13, 11, 13), ROCK, look(ft - el) @ rot(z=8 * x))
        s.beam("lo", el + V3(0, -4, 0), ft + V3(0, 9, 0), 11, 11.5, ROCK, over=1)
        s.beam("lo2", el + V3(0, -8, 0), ft, 8.4, 9, ROCKD, over=3)
        s.box("pw", ft + V3(0, -1.5, 0), (9, 6.4, 10), ROCKD, rot(x=6, y=-10 * x))
        # a miner's pick for a hand: bone to the front and to the back, curved up at the points
        q = rot(y=-24 * x, x={"atk_wind": 16, "atk": -5}.get(P["k"], 0))
        for d, n in ((-1, "f"), (1, "b")):
            pts = [(9, 0, 5.6, 4.4), (21, -1.6, 5.0, 3.9), (32, -.8, 4.2, 3.2), (41, 2.6, 3.2, 2.5), (47, 7.0, 2.0, 1.7)]
            for i in range(len(pts)):
                z0, y0, w, h = pts[i]
                z1, y1 = pts[i + 1][:2] if i + 1 < len(pts) else (50, 10.5)
                a, b = q @ V3(0, y0 - 2, z0 * d), q @ V3(0, y1 - 2, z1 * d)
                s.beam(f"cl{n}{i}", ft + a, ft + b, w, h, BONE, over=1.6)
        s.box("clm", ft + V3(0, -2.4, 0), (6.6, 5.2, 12.5), BONE, q)
    return draw


def rear(s, P):
    y = P["lift"] * .4
    for x, k in SIDE:
        st = -P["st"] * x
        hp, kn = V3(27 * x, 56 + y, 62), V3(39 * x, 34 + 2 * max(0, st), 54 - 5 * st)
        an = V3(37 * x, 9 + 3 * max(0, st), 68 - 7 * st)
        s.beam("th" + k, hp, kn, 12, 14.5, ROCK, over=6)
        s.beam("sh" + k, kn + V3(0, -2, 0), an, 9, 9.5, ROCKD, over=4)
        s.box("kn" + k, kn + V3(1 * x, 0, -2), (10.4, 9, 10), ROCK, rot(x=-24))
        s.box("ft" + k, an + V3(0, -3.6, -6), (9.6, 5.2, 13), ROCKD, rot(y=-6 * x))
        for j in range(3):
            s.box(f"to{k}{j}", an + V3((-6 + 6 * j), -5.4, -20.5), (2.6, 3.2, 3.6), BONE)
    n = 9
    for i in range(n):
        t = i / (n - 1)
        w, h, z = 33 * (1 - t) + 7 * t, 25 * (1 - t) + 7 * t, 54 + 15.2 * i
        c = V3(2.6 * P["st"] * t * t * 4, 50 - 12 * t + y * (1 - t), z)
        q = rot(y=-3.0 * P["st"] * t * 3, x=2)
        s.box(f"tl{i}", c, (w - 3, h * .92, 9.4), ROCKD, q)
        s.box(f"tt{i}", c + V3(0, h * .60, 0), (w, h * .42, 8.6), ROCK, q)
        for x, k in SIDE:
            for j in range(2):
                L = h * (.42 + .14 * sin(i * 2.3 + j * 3 + x))
                s.box(f"ts{i}{k}{j}", c + q @ V3((w - .4) * x, h * .5 - L * .8, -4 + 8 * j), (1.5, L, 3.8), ROCK, q)


def lantern(s, n, h, z=1.0):
    h = V3(*h)
    s.chain(n + "c", [h + V3(0, -2.6 * i * z, 0) for i in range(4)], IRON, .62 * z)
    c = h + V3(0, -13.5 * z, 0)
    s.box(n + "t", c + V3(0, 5.6, 0) * z, (3.4 * z, 1.2 * z, 3.4 * z), IRON)
    s.box(n + "b", c + V3(0, -5.6, 0) * z, (3.6 * z, .9 * z, 3.6 * z), IRON)
    s.box(n + "g", c, (2.7 * z, 4.6 * z, 2.7 * z), F2, glow=15)
    s.box(n + "h", c + V3(0, -.6, 0) * z, (1.7 * z, 3.0 * z, 2.9 * z), F3, glow=15)
    for i in range(4):
        s.box(f"{n}p{i}", c + rot(y=90 * i) @ V3(3.0, 0, 3.0) * z, (.55 * z, 5.2 * z, .55 * z), IRON)


def gallows(s, n, o, q, w, h, d, brace=True):
    """A pit prop: four posts, beams across, a plank deck."""
    o = V3(*o)
    b = lambda m, p, e, t, r=np.eye(3): s.box(n + m, o + q @ V3(*p), e, t, q @ r)  # noqa: E731
    for x, k in SIDE:
        for z, m in ((-1, "f"), (1, "b")):
            b("p" + k + m, ((w - 1.6) * x, h / 2, (d - 1.6) * z), (1.9, h / 2, 1.9), TIMBER)
        b("t" + k, (w * x, h + .6, 0), (1.9, 1.7, d + 3), TIMBER)
        if brace:
            L = math.hypot(d, h * .42)
            b("x" + k, ((w - .8) * x, h * .5, 0), (.9, 1.2, L), TIMBERD, rot(x=math.degrees(math.atan2(h * .42, d))))
    for z, m in ((-1, "f"), (1, "b")):
        b("l" + m, (0, h - 1.4, (d - .6) * z), (w + 3, 1.6, 1.5), TIMBER)
        if brace:
            L = math.hypot(w, h * .4)
            b("y" + m, (0, h * .48, (d - .4) * z), (1.1, L, .9), TIMBERD, rot(z=math.degrees(math.atan2(w, h * .4)) * z))
    for i in range(int(d // 2.2)):
        b(f"d{i}", (0, h + 2.9, -d + 2.2 + 4.4 * i), (w + 2.4, .8, 1.95), TIMBER if i % 2 else TIMBERD)


def mine(s, P):
    y = P["lift"]
    rng = np.random.default_rng(6)
    for i in range(46):                     # spoil heap, highest behind the shoulders
        z = -44 + 100 * (i / 45)
        top = 21 * math.exp(-((z + 4) / 34) ** 2) + 3
        x = rng.uniform(-1, 1)
        e = rng.uniform(5, 9.5)
        s.box(f"rk{i}", (27 * x, 83 + y + top * (1 - .75 * abs(x)) - e * .4 - max(0, z - 30) * .22, z), (e, e * .75, e), RUBBLE, rot(rng.uniform(-28, 28), rng.uniform(0, 90), rng.uniform(-28, 28)))
    for i in range(12):                     # and down the tail
        z = 62 + 7.6 * i
        s.box(f"rt{i}", (rng.uniform(-9, 9) * (1 - i / 14), 76 - 2.9 * i + y * .4, z), (6.5 - .3 * i, 4.6 - .2 * i, 5), RUBBLE, rot(rng.uniform(-20, 20), rng.uniform(0, 90), rng.uniform(-20, 20)))
    sway = 1.5 * P["st"]
    gallows(s, "A", (-15, 92 + y, -16), rot(y=14, z=9 + sway), 13, 21, 9, False)
    gallows(s, "B", (20, 88 + y, 12), rot(z=-10 + sway, x=4, y=6), 10, 48, 9)
    q = rot(z=-10 + sway, x=4, y=6)
    arm = V3(20, 88 + y, 12) + q @ V3(0, 46, 0)
    s.beam("ga", arm, arm + q @ V3(23, -1, 0), 1.8, 1.6, TIMBER)
    s.beam("gb", arm + q @ V3(9, -12, 0), arm + q @ V3(17, -2, 0), 1.1, 1.1, TIMBERD)
    lantern(s, "L", arm + q @ V3(21, -2, 0))
    r = rot(z=-13, x=-14)
    for x, k in SIDE:
        s.box("Cp" + k, V3(0, 84, 58) + r @ V3(15 * x, 6, 0), (1.9, 13, 1.9), TIMBER, r)
    s.box("Ct", V3(0, 84, 58) + r @ V3(0, 19.5, 0), (20, 2.0, 2.1), TIMBER, r)
    s.box("Cb", V3(0, 84, 58) + r @ V3(-9, 13, 0), (1.1, 8, 1.0), TIMBERD, r @ rot(z=-48))
    # the ore track, from the prop down to the neck
    a, b = V3(-10, 104 + y, -22), V3(-1, 85 + y, -66)
    d = look(b - a)
    L = np.linalg.norm(b - a) / 2
    for x, k in SIDE:
        s.box("rl" + k, (a + b) / 2 + d @ V3(5.2 * x, 1.4, 0), (.75, .9, L), STEEL, d)
    for i in range(9):
        s.box(f"sl{i}", a + (b - a) * (i + .5) / 9 + d @ V3(0, 0, 0), (8, .8, 1.5), TIMBER, d)
    s.beam("rs", (-10, 88 + y, -28), (-8, 99 + y, -34), 1.4, 1.4, TIMBERD)
    if P["p2"]:
        t2 = {"atk_wind": -.35, "atk_in": .2, "atk": .6, "cast": 1.0}.get(P["k"], .22 * P["st"])
        for i, (x, yy, z, a, L) in enumerate(((-30, 84, -30, 212, 1.0), (30, 84, -26, 338, 1.05), (-8, 100, 4, 160, 1.15), (12, 98, 26, 55, 1.0), (-34, 80, 24, 195, .95),
                                              (35, 74, 20, 8, 1.1), (-39, 56, -6, 184, 1.0), (39, 54, 2, 352, .95), (4, 94, -40, 268, .7))):
            tentacle(s, f"T{i}", V3(x, yy + y, z), a, L, yy < 60, t2 + .3 * sin(i * 2.1))


def tentacle(s, n, o, a, L, low, t):
    """Rises out of the crack and rolls in at the tip."""
    d = V3(cos(rad(a)), 0, sin(rad(a)))
    side = V3(-d[2], 0, d[0])
    p, el = o - d * 4, (-10 if low else 58)
    for i in range(9):
        el += (4 if low else -8) + (0 if i < 5 else (30 if not low else 26)) + 6 * t * sin(i * .8)
        v = d * cos(rad(el)) + V3(0, 1, 0) * sin(rad(el)) + side * .5 * sin(i * .7 + 2 * t + a)
        q = p + v / np.linalg.norm(v) * (9.4 - .5 * i) * L
        w = 5.4 - .46 * i
        s.beam(f"{n}{i}", p, q, w, w, TENT, over=1.4, roll=12 * i)
        p = q


# ---------------------------------------------------------------------------------------------------- heads
def throat(s, P, w=17):
    s.box("tb", (0, 0, 6), (w + 4, w + 4, 9), GUM)
    for i in range(4):
        q = rot(z=90 * i)
        s.box(f"tw{i}", q @ V3(0, w - 1, -4), (w, 2.4, 9), GUM, q)
        s.box(f"tv{i}", q @ V3(0, w - 6, -2.4), (w - 5, 2.2, 5), VOID1, q)
    s.box("tv", (0, 0, -3.2), (w - 7, w - 7, .8), VOID2)


def tooth(s, n, c, r, L, w=2.4):
    s.box(n, c + r @ V3(0, -L / 2, 0), (w, L / 2 + .8, w), TOOTH, r)
    s.box(n + "t", c + r @ V3(0, -L - .4, 0), (w * .66, .9, w * .66), TOOTH, r)


def jaws(s, P):
    """Four jaws: each a corner of the mouth, folded back."""
    with s.turn(rot(x=P["nod"]), (0, 0, 0), V3(0, 50 + P["lift"], -66 + P["push"])):
        throat(s, P)
        for i, z in enumerate((45, 135, 225, 315)):
            op = P["open"] + (3 if i % 2 else 0)
            q = rot(z=z)
            o = q @ V3(0, 15, -4)
            with s.turn(q @ rot(x=op), (0, 0, 0), o):
                up = z in (45, 315)
                s.box(f"j{i}", (0, 8.5, -23), (17.5, 7, 25), ROCK if up else ROCKD)
                s.box(f"jn{i}", (0, 9.6, -46.6), (14, 5.4, 4), ROCK)
                s.box(f"jt{i}", (0, 15.4, -20), (13, 2.6, 21), ROCK)
                for x, k in SIDE:
                    s.box(f"je{i}{k}", (14.2 * x, 11.6, -23), (4.6, 6.4, 24), ROCK, rot(z=-38 * x))
                s.box(f"jg{i}", (0, .6, -23), (16.4, 1.7, 25.4), GUM)
                s.box(f"jl{i}", (0, -1.2, -20), (10, 1.0, 21), VOID1)
                for x, k in SIDE:           # teeth along both edges and across the tip
                    for j in range(4):
                        tooth(s, f"jk{i}{k}{j}", V3(14.4 * x, 0, -10 - 11 * j), rot(z=7 * x), 7.4 - (j % 2) * 1.6, 2.9)
                for j in range(3):
                    tooth(s, f"jf{i}{j}", V3(-7.4 + 7.4 * j, 0, -47.2), rot(x=-6), 6.6 + (j % 2) * 1.6, 2.7)


def two_jaws(s, P, up, down, w, L, fill=None):
    """The common head of the other three beasts: an upper and a lower jaw."""
    with s.turn(rot(x=P["nod"] + (up - down) * .15), (0, 0, 0), V3(0, 50 + P["lift"], -66 + P["push"])):
        throat(s, P)
        for i, (sg, op) in enumerate(((1, up), (-1, down))):
            q = rot(z=0 if sg > 0 else 180) @ rot(x=op)
            with s.turn(q, (0, 0, 0), V3(0, 5 * sg, -2)):
                s.box(f"j{i}", (0, 12, -L / 2), (w, 9, L / 2 + 2), ROCK if sg > 0 else ROCKD)
                s.box(f"jt{i}", (0, 21, -L / 2 + 3), (w - 5, 2.4, L / 2 - 3), ROCK)
                for x, k in SIDE:
                    s.box(f"je{i}{k}", ((w - 3) * x, 17, -L / 2 + 1), (4.6, 6, L / 2), ROCK, rot(z=-34 * x))
                    s.box(f"jb{i}{k}", (w * .55 * x, 23, -L + 9), (6, 3, 7), ROCK, rot(x=8))
                s.box(f"jg{i}", (0, 2.6, -L / 2), (w - .8, 1.9, L / 2 + 2.4), GUM)
                for x, k in SIDE:
                    for j in range(5):
                        tooth(s, f"jk{i}{k}{j}", V3((w - 3.4) * x, 1.6, -7 - (L - 10) / 4.2 * j), rot(z=5 * x), 6.6 - (j % 2) * 1.8, 2.8)
                for j in range(5):
                    tooth(s, f"jf{i}{j}", V3((w - 9) * (j - 2) / 2, 1.6, -L - .4), rot(x=-4), 6.4 - (j % 2) * 1.6, 2.7)
        if fill:
            fill(s, P)


def digger(s, P):
    k = P["k"]
    two_jaws(s, P, {"atk_wind": 20, "atk_in": 10, "cast": 14}.get(k, 3), {"atk_wind": 20, "atk_in": 10, "cast": 14}.get(k, 3), 25, 44)


def spitter(s, P):
    k = P["k"]
    o = {"atk_wind": 26, "atk_in": 40, "atk": 48, "cast": 34}.get(k, 32 + P["st"])

    def stones(s, P):
        if k == "atk":
            return
        for i, (x, y, z, e) in enumerate(((-8, -10, -20, 7.6), (8, -11, -22, 7), (0, 0, -17, 8.4), (-2, -13, -33, 6.4), (11, -2, -13, 6))):
            s.box(f"st{i}", (x, y, z), (e, e * .9, e), RUBBLE, rot(20 * i, 33 * i, 15 * i))
    two_jaws(s, P, o + 6, o - 8, 27, 34, stones)


def hider(s, P):
    k = P["k"]
    o = {"atk_wind": 28, "atk": 14, "cast": 28}.get(k, 19)

    def heart(s, P):
        b = 1 + .05 * P["st"]
        s.box("hr", (0, 0, -29), (9.5 * b, 9.5 * b, 9.5 * b), mottle(["d8a93a", "f0cf62", "fbe89a", "fff6cf"], seed=121, f=.3), rot(y=14, z=6), glow=13)
        s.box("hr2", (0, 1, -29), (10.4 * b, 3.0, 4), F3, rot(y=14, z=20), glow=15)
    two_jaws(s, P, o, o, 24, 40, heart)


BODY = {"trunk": trunk, "forer": fore("r"), "forel": fore("l"), "rear": rear, "mine": mine}

def main():
    at = make(ID, "06_deep.yml", SCALE, {f"{ID}_jaws_rm": jaws, **{f"{ID}_{n}_rm": f for n, f in BODY.items()}}, FRAMES, pose)
    one = FRAMES[:7]
    make("amur_biter", "06_deep.yml", SCALE, {}, one, pose, (), share=at)
    at.pop(f"{ID}_jaws_rm")
    for n, f in (("digger", digger), ("spitter", spitter), ("hider", hider)):
        make(f"amur_{n}", "06_deep.yml", SCALE, {f"amur_{n}_rm": f}, one, pose, (), share=at)


if __name__ == "__main__":
    main()
