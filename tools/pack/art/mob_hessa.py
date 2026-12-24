#!/usr/bin/env python3
"""Hessa, the bog matron: a stump that wears a house and rocks the drowned village (docs/modules/mob_remake.md §10.5).

    python3 tools/pack/art/mob_hessa.py && python3 tools/pack/art/mob_finish.py bog_matron_hessa

Concept: docs/concepts/bosses/05_hesa_*.webp. Phase 2: she drops the village, opens her arms, and the house burns.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import IRON, make, mottle
from mob_round import SIDE, V3, flat, hx, look, noise, ramp, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID = "bog_matron_hessa"
SCALE = 3.2
SWING = ["atk_wind", "atk_in"]
FRAMES = ["", "a", "b", "atk", "cast", *SWING, "p2", "p2_a", "p2_b", "p2_atk", "p2_cast", *("p2_" + x for x in SWING)]


def grain(cols, seed, fx=.9, fy=.10):
    """Bark and weathered wood: streaks along the body's own y."""
    cols = [hx(c) for c in cols]
    return lambda p, n: ramp(.05 + .75 * noise(p * V3(fx, fy, fx) / .5, .5, seed) + .2 * noise(p, .2, seed + 1) + .06 * n[1], cols)


BARK = grain(["241a15", "382920", "4a382b", "5d4837"], 91)
BARKD = grain(["17110e", "241a15", "32261d"], 92)
FLESH = mottle(["7f776e", "9c948a", "b5ada2", "cbc4b9"], seed=93, f=.2)
FLESHD = mottle(["5e564f", "786f66", "8f867c"], seed=94, f=.3)
WOOL = grain(["48443c", "656054", "7d776a", "959081"], 95, .5, .16)
WOOLD = grain(["2c2924", "3e3a33", "504b42"], 96, .6, .2)
TIMBER = mottle(["523219", "6e4624", "885a30", "a1713f"], seed=97, f=.4)
TIMBERD = mottle(["35200f", "4a2f19", "5f3e22"], seed=98, f=.4)
SHING = mottle(["1c1613", "2b221d", "3a2f27", "4b3d32"], seed=99, f=.4)
PLASTER = mottle(["65645b", "807f74", "9a988b"], seed=100, f=.2)
STONE = mottle(["5d605e", "777b78", "939792", "acafa9"], seed=101, f=.35)
DARK, MOUTH = flat("0f0c0b"), flat("3a2826")
F1, F2, F3 = flat("d9501a"), flat("ff9428"), flat("ffdb62")
nrm = lambda v: v / np.linalg.norm(v)  # noqa: E731


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    P = dict(p2=p2, k=k, st=st)
    P["R"] = {"atk_wind": rot(x=-4, y=14, z=4), "atk_in": rot(x=2, y=-4), "atk": rot(x=7, y=-20, z=-3), "cast": rot(x=4)}.get(k, rot(z=2.5 * st, x=.8 * abs(st)))
    P["O"] = V3(0, 46, 0)
    P["rock"] = st
    # thin arms: hand points; +x ladle, -x lantern
    P["ladle"] = {"cast": V3(24, 104, -20), "atk": V3(46, 78, 6)}.get(k, V3(43, 79 + st, -5))
    P["lamp"] = {"atk_wind": V3(-30, 124, 6), "atk_in": V3(-32, 108, -26), "atk": V3(-16, 74, -46), "cast": V3(-46, 92, -6)}.get(k, V3(-43, 84 - st, -5))
    P["swing"] = {"atk_wind": rot(x=-30), "atk_in": rot(x=-95), "atk": rot(x=-62), "cast": rot(z=8)}.get(k, rot(z=7 * st))
    return P


def T(P, q):
    return P["O"] + P["R"] @ (V3(*q) - V3(0, 46, 0))


def up(s, P):
    return s.turn(P["R"], (0, 0, 0), P["O"] - P["R"] @ V3(0, 46, 0))


def flame(s, n, c, h, w, seed=0):
    """Blocky fire: three tongues, hot at the foot."""
    c = V3(*c)
    for i in range(5):
        a = 2.4 * i + seed
        f = h * (1 - .16 * i) * (.8 + .2 * sin(seed * 3 + i * 2))
        o = c + V3(w * .55 * cos(a), f / 2, w * .55 * sin(a))
        s.box(f"{n}{i}", o, (w * (.42 - .04 * i), f / 2, w * (.42 - .04 * i)), (F2, F1, F3, F1, F2)[i], rot(y=25 * i + 10 * seed), glow=14)
    s.box(n + "h", c + V3(0, h * .24, 0), (w * .5, h * .24, w * .5), F3, rot(y=12 * seed), glow=15)


# ---------------------------------------------------------------------------------------------------- stump
def stump(s, P):
    s.drum("tr0", (0, 24, 1), 21, 22, BARK, k=4)
    s.drum("tr1", (0, 8, 1), 24.5, 8, BARKD, k=4)
    for i in range(10):                     # ribs of bark
        a = rad(36 * i + 9)
        s.box(f"rb{i}", (21.4 * sin(a), 22 + 2 * sin(i), 1 - 21.4 * cos(a)), (3.2, 20 - 2 * (i % 3), 1.8), BARK if i % 2 else BARKD, rot(y=-36 * i - 9) @ rot(x=0))
    for i, (a, L) in enumerate(((22, 1), (-22, 1), (64, 1.12), (-64, 1.12), (108, 1), (-108, 1), (158, .9), (-158, .9))):
        creep = 2.2 * P["st"] * (1 if i % 2 else -1)
        q = rot(y=-a)
        o = lambda r, y: V3(0, y, 1) + q @ V3(0, 0, -r)  # noqa: E731
        s.beam(f"rt{i}a", o(18, 24), o(27, 11), 6.4, 4.4, BARK, over=2)
        s.beam(f"rt{i}b", o(26, 11), o(33 * L + creep * .5, 5), 5.2, 4.0, BARK, over=1.8)
        s.beam(f"rt{i}c", o(32 * L + creep * .5, 4), o(45 * L + creep, 2.4), 3.9, 2.6, BARKD, over=.6)
        s.box(f"rt{i}d", o(46 * L + creep, 2.2), (3.0, 1.9, 1.0), TIMBER, q)
        s.beam(f"rt{i}e", o(29 * L, 5) + q @ V3(4, 0, 0), o(39 * L + creep, 2) + q @ V3(8, 0, 0), 2.0, 1.7, BARK)
    # ragged wool skirt, front and back tongues lowest
    for i in range(16):
        a = 22.5 * i
        L = 13 + 6 * abs(cos(rad(a))) ** 3 + 3 * sin(i * 2.4)
        q = rot(y=-a) @ rot(x=7)
        s.box(f"sk{i}", V3(0, 50 - L, 1) + rot(y=-a) @ V3(0, 0, -23.0 - (i % 2) * .6), (4.9, L, .9), WOOL if i % 3 else WOOLD, q)
        s.box(f"sj{i}", V3(0, 50 - 2 * L - 1.5, 1) + rot(y=-a) @ V3(1.5 * (-1) ** i, 0, -24.8), (2.0, 2.4, .7), WOOLD, q)


# ---------------------------------------------------------------------------------------------------- body and head
def body(s, P):
    with up(s, P):
        s.box("tor", (0, 62, -2), (17, 17, 13), WOOLD)
        s.box("torb", (0, 72, -3), (19, 10, 13), WOOL)
        s.box("belt", (0, 48.5, 0), (19.5, 3.0, 18.5), WOOLD, rot(y=0))
        for x, k in SIDE:                       # layered shawl over the shoulders
            s.box("sh1" + k, (14.5 * x, 80, -3), (10.5, 2.2, 13), WOOL, rot(z=-30 * x))
            s.box("sh2" + k, (18.5 * x, 74, -3), (8.0, 2.0, 12), WOOLD, rot(z=-52 * x))
            for j in range(4):
                s.box(f"shf{k}{j}", (22.6 * x, 67.5 - (j % 2) * 1.6, -11 + 5.4 * j), (.9, 3.4, 2.4), WOOL, rot(z=-10 * x))
        for i in range(5):
            s.box(f"bib{i}", ((i - 2) * 5.4, 69 - 2.6 * abs(2 - i) * -1 - (i % 2) * 2, -16.4), (2.9, 7.5, .9), WOOL if i % 2 else WOOLD, rot(x=-6))
        if P["p2"]:                             # her chest is the front wall, burnt through
            s.box("hole", (0, 58, -15.6), (13, 7.5, .6), DARK)
            for i in range(6):
                flame(s, f"cf{i}", (-10 + 4 * i, 51.5, -17), 9 + 4 * sin(i * 1.7), 4.6, i)
            for x, k in SIDE:
                s.box("jamb" + k, (14.6 * x, 58, -16.6), (1.5, 9.5, 1.4), TIMBER, rot(z=3 * x))
                s.box("plas" + k, (11.8 * x, 53, -16.2), (2.2, 3.5, .7), PLASTER, rot(z=14 * x))
            s.box("sill", (0, 49.6, -17), (17, 1.5, 1.6), TIMBER)
        nod = {"atk": rot(x=6, y=10), "atk_wind": rot(x=-8, y=-10), "cast": rot(x=12)}.get(P["k"], rot(z=-4 * P["st"], x=4))
        with s.turn(nod, (0, 0, 0), V3(0, 87, -20)):
            head(s, P)


def head(s, P):
    b = lambda n, p, h, m, r=np.eye(3), g=0: s.box("h" + n, p, h, m, r, g)  # noqa: E731
    b("nk", (0, -4, 8), (8, 7, 8), WOOLD)
    b("sk", (0, 5, -1), (8.4, 10.6, 8.0), FLESHD)
    # hood
    b("ht", (0, 17.6, 1), (9.6, 1.6, 11), WOOL, rot(x=4))
    b("hb", (0, 7, 11.4), (10.2, 11.5, 1.6), WOOL, rot(x=-8))
    for x, k in SIDE:
        b("hs" + k, (11.0 * x, 6.6, 1), (1.7, 11.8, 11.0), WOOL, rot(z=5 * x))
        b("hc" + k, (9.0 * x, 15.9, .8), (2.8, 1.5, 11), WOOL, rot(z=-42 * x))
        b("hf" + k, (10.0 * x, 5.0, -10.2), (1.6, 11.6, 1.6), WOOLD, rot(z=4 * x))
        b("hj" + k, (7.2 * x, -7.6, -6.6), (4.2, 2.0, 6), WOOLD, rot(z=32 * x))
    b("hbr", (0, 16.2, -10.4), (9.2, 1.7, 1.7), WOOL)
    # face: brow, nose, cheeks, wide lids over empty sockets
    F = -9.0
    b("fc", (0, 8.8, F), (7.6, 5.6, 1.2), FLESH)
    b("jw", (0, -1.8, F + .2), (6.0, 4.4, 1.5), FLESH)
    b("ch", (0, -5.8, F - .2), (3.6, 1.7, 1.3), FLESH)
    for j in range(2):
        b(f"wr{j}", (0, 11.0 + 1.9 * j, F - 1.3), (5.2 - j, .35, .3), FLESHD)
    b("ns", (0, 2.8, F - 2.2), (1.5, 3.9, 1.7), FLESH, rot(x=9))
    b("nt", (0, -.2, F - 3.0), (2.0, 1.5, 1.6), FLESH)
    for x, k in SIDE:
        b("bw" + k, (3.9 * x, 8.0, F - 1.4), (3.1, 1.0, 1.1), FLESHD, rot(z=(-10 if not P["p2"] else 12) * x))
        b("so" + k, (3.9 * x, 4.8, F - .75), (2.6, 2.1, .7), DARK)
        b("li" + k, (3.9 * x, 6.3, F - 1.5), (2.7, .8, .6), FLESH, rot(z=-7 * x))
        b("bg" + k, (4.2 * x, 2.4, F - 1.2), (2.5, .6, .6), FLESHD, rot(z=9 * x))
        b("ck" + k, (5.4 * x, .4, F - 1.0), (2.1, 2.6, 1.3), FLESH, rot(z=10 * x))
        up_ = -18 if not P["p2"] else 16        # a kind smile, then none
        b("mc" + k, (3.0 * x, -3.1 + (.4 if not P["p2"] else -.4), F - 1.5), (1.2, .4, .4), MOUTH, rot(z=-up_ * x))
    b("mm", (0, -3.5 + (0 if not P["p2"] else .6), F - 1.6), (2.4, .4, .4), MOUTH)


# ---------------------------------------------------------------------------------------------------- the house on her back
def house(s, P):
    with up(s, P):
        with s.turn(rot(x=9), (0, 0, 0), V3(0, 62, 14)):
            s.box("wl", (0, 11, 3), (15.0, 12, 12.5), PLASTER)
            for x, k in SIDE:
                for z in (-9, 3, 15.6):
                    s.box(f"ps{k}{z}", (15.4 * x, 11, z), (1.4, 12.8, 1.4), TIMBER)
                s.box("wa" + k, (15.7 * x, 11, 3), (.8, 1.2, 13), TIMBERD)
                s.box("br" + k, (8 * x, 17, 16.0), (1.2, 7.6, .8), TIMBERD, rot(z=50 * x))
            s.box("gb", (0, 27, 15.0), (11.5, 5.0, .9), PLASTER)
            s.box("gb2", (0, 33.5, 15.0), (5.5, 3.6, .9), PLASTER)
            for y in (-1.4, 11, 23):
                s.box(f"rail{y}", (0, y, 15.8), (16.6, 1.4, 1.4), TIMBER)
            s.box("kp", (0, 20, 16.2), (1.4, 22, 1.2), TIMBER)
            for x, z in ((-8, 0), (6, 1)):
                s.box(f"hole{x}", (x, 5 + z, 15.6), (3.6, 3.4, .7), DARK)
            # shingled roof, two slopes in steps; torn open in phase 2
            for x, k in SIDE:
                q = rot(z=-38 * x)
                for i in range(6):
                    for j in range(5):
                        if P["p2"] and x < 0 and 1 <= i <= 4 and j < 3:
                            continue
                        z = -14.5 + 8.4 * j + (1.4 if i % 2 else -1)
                        c = V3(0, 39.5, 0) + q @ V3((3.6 + 6.0 * i) * x, .8 - .3 * i, z)
                        s.box(f"rf{k}{i}{j}", c, (3.6, .9 + .15 * ((i + j) % 2), 4.3), SHING, q @ rot(z=5 * x, y=3 * sin(i * 3 + j)))
                for zz, n in ((-19, "f"), (24.4, "b")):       # barge boards
                    s.box(f"bg{k}{n}", V3(0, 40.4, zz) + q @ V3(18.5 * x, 0, 0), (19.5, 1.6, 1.4), TIMBER, q)
            s.box("rdg", (0, 41.4, 2.7), (2.2, 2.0, 24), TIMBER, rot(z=45))
            if P["p2"]:
                for i in range(6):
                    flame(s, f"rfl{i}", (-7 - 3.4 * (i % 3), 33 - 2.6 * (i % 3), -12 + 7 * (i // 2)), 13 + 3 * sin(i), 6, i)
                s.box("emb", (-9, 27, -2), (7, 2, 12), F1, rot(z=38), glow=12)
            for i in range(5):                                 # chimney
                s.box(f"cm{i}", (15.0, 29 + 5.0 * i, 0), (4.6 - .1 * (i % 2), 2.6, 4.6 - .1 * ((i + 1) % 2)), STONE, rot(x=-9))
            s.box("cmt", (15.0, 52.4, 0), (5.6, 1.5, 5.6), STONE, rot(x=-9))
            s.box("cmh", (15.0, 53.7, 0), (3.2, .5, 3.2), DARK if not P["p2"] else F2, rot(x=-9), glow=12 if P["p2"] else 0)


def hut(s, n, c, q, z=1.0, lit=False):
    """A drowned village house, a hand high."""
    c = V3(*c)
    b = lambda m, p, h, t, r=np.eye(3), g=0: s.box(n + m, c + q @ (V3(*p) * z), V3(*h) * z, t, q @ r, g)  # noqa: E731
    b("w", (0, 2.4, 0), (3.6, 2.6, 3.0), PLASTER if lit else TIMBERD)
    b("g", (0, 5.6, 0), (2.1, 1.4, 2.8), TIMBERD)
    for x in (-1, 1):
        b(f"r{x}", (2.4 * x, 6.0, 0), (3.6, .6, 4.0), SHING, rot(z=-42 * x))
        b(f"p{x}", (3.6 * x, 2.4, -3.1), (.5, 2.7, .4), TIMBER)
    b("wd", (0, 2.9, -3.15), (1.2, 1.3, .3), F2 if lit else DARK, g=13 if lit else 0)


# ---------------------------------------------------------------------------------------------------- four heavy arms
def arms(s, P):
    rock = rot(z=5 * P["rock"])
    for f, zz in (("f", -1), ("b", 1)):
        spread = P["p2"] and f == "f"
        for x, k in SIDE:
            sh = T(P, (21 * x, 78, -8 if zz < 0 else 6))
            if spread:
                w = {"atk_wind": (6, 16), "atk_in": (-4, 0), "atk": (-22, -26), "cast": (4, 26)}.get(P["k"], (0, 2 * P["st"]))
                el = T(P, (35 * x, 65 + w[1] * .4, -13))
                wr = T(P, ((48 + w[0]) * x, 57 + w[1], -21 - (14 if P["k"] == "atk" else 0)))
            else:
                el = T(P, (29 * x, 61, 14.5 * zz))
                wr = T(P, (16 * x, 55 + 1.5 * P["rock"] * x, (31 if zz < 0 else 30) * zz))
            m = (sh + el) / 2
            s.beam(f"u{f}{k}", sh, m, 5.6, 5.6, WOOL, over=2.4)
            s.beam(f"v{f}{k}", m, el, 4.8, 4.8, FLESH, over=1.4)
            s.box(f"s{f}{k}", m, (6.2, 6.2, 1.1), WOOLD, look(el - sh))
            s.beam(f"w{f}{k}", el, wr, 4.7, 4.7, FLESH, over=1.0)
            d = nrm(wr - el)
            if spread:
                y = -d
                z = V3(0, .25, 1.0) - y * (V3(0, .25, 1.0) @ y)
                z = nrm(z)
                r = np.stack([np.cross(y, z), y, z], 1)
                s.hand(f"h{f}{k}", wr + d * 4.6, r, FLESH, 12, 15, 4.2, thumb=52, mirror=x)
            else:
                y = nrm(V3(1.0 * x, .05, 0))
                z = V3(0, 0, -zz)
                r = np.stack([np.cross(y, z), y, z], 1)
                s.hand(f"h{f}{k}", wr + V3(-4.4 * x, -.4, 1.0 * zz), r, FLESH, 38, 4, 3.9, thumb=24, mirror=x * -zz)
        if spread:
            continue
        # bundle with the village
        o = T(P, (0, 57, 30 * zz))
        q = P["R"] @ rock @ (np.eye(3) if zz < 0 else rot(y=180))
        for i, (px, py, a) in enumerate(((-11, 1.2, 24), (0, -1.6, 0), (11, 1.2, -24))):
            s.box(f"bn{f}{i}", o + q @ V3(px, py, .5), (7.2, 6.0, 7.2), WOOL if i % 2 else WOOLD, q @ rot(z=-a))
        s.box(f"bk{f}", o + q @ V3(2, 0, -7.0), (9, 4.2, 1.0), WOOL, q @ rot(z=28))
        hut(s, f"h1{f}", o + q @ V3(-9, 6.2, 0), q @ rot(y=18, z=5), 1.15)
        hut(s, f"h2{f}", o + q @ V3(8.6, 6.4, -.4), q @ rot(y=-14, z=-6), 1.25)
        hut(s, f"h3{f}", o + q @ V3(-.4, 5.2, -2.4), q @ rot(y=4), .95, True)


# ---------------------------------------------------------------------------------------------------- lantern, ladle
def thin(s, P):
    for x, k, hand in ((1, "r", P["ladle"]), (-1, "l", P["lamp"])):
        sh, h = T(P, (20 * x, 82, 3)), T(P, hand)
        mid = (sh + h) / 2 + V3(3 * x, -8, 2)
        s.box("cuff" + k, sh + (mid - sh) * .28, (3.6, 3.6, 3.4), WOOL, look(mid - sh))
        s.beam("ta" + k, sh, mid, 2.3, 2.3, FLESH, over=.8)
        s.beam("tb" + k, mid, h, 2.1, 2.1, FLESH, over=.4)
        s.box("tk" + k, mid, (2.6, 2.6, 2.6), FLESHD, look(h - mid))
    h = T(P, P["lamp"])
    d = nrm(h - T(P, (-20, 82, 3)))
    s.box("lh", h, (3.0, 2.4, 3.0), FLESH, look(d))
    for j in range(3):
        s.box(f"lf{j}", h + V3(-1.9 + 1.9 * j, -2.4, -2.2), (.8, 1.7, 1.0), FLESH, rot(x=20))
    q = P["R"] @ P["swing"]
    s.chain("lc", [h + q @ V3(0, -3 - 2.8 * i, 0) for i in range(3)], IRON, .75)
    with s.turn(q, (0, 0, 0), h):                 # box lantern with bars
        s.box("lt", (0, -10.4, 0), (4.0, .9, 4.0), IRON)
        s.box("ltt", (0, -9.2, 0), (2.2, .8, 2.2), IRON)
        s.box("lb", (0, -23.0, 0), (6.0, 1.0, 6.0), IRON)
        s.box("lu", (0, -11.8, 0), (6.0, .9, 6.0), IRON)
        for i in range(4):
            r = rot(y=90 * i)
            s.box(f"lp{i}", r @ V3(5.3, -17.4, 5.3), (.8, 5.4, .8), IRON)
            for j in (-1.7, 1.7):
                s.box(f"lv{i}{j}", r @ V3(j, -17.4, 5.6), (.45, 5.2, .35), IRON, r)
            s.box(f"lx{i}", r @ V3(0, -17.4, 5.7), (5.2, .45, .35), IRON, r)
        s.box("glow", (0, -18.8, 0), (3.4, 3.4, 3.4), F2, rot(y=20), glow=15)
        s.box("glow2", (0, -17.0, 0), (2.0, 4.4, 2.0), F3, rot(y=50), glow=15)
    # ladle, its bowl a square of wood
    h = T(P, P["ladle"])
    a = {"cast": rot(z=20, x=-18 + 14 * P["st"]), "atk": rot(z=30, x=16)}.get(P["k"], rot(z=14, x=5 + 4 * P["st"]))
    s.box("dh", h, (2.9, 2.9, 2.9), FLESH, P["R"] @ a)
    for j in range(4):
        s.box(f"df{j}", h + P["R"] @ a @ V3(-.4, -2.1 + 1.4 * j, -2.7), (2.4, .62, 1.0), FLESH, P["R"] @ a)
    with s.turn(P["R"] @ a, (0, 0, 0), h):
        s.box("ds", (0, -4, 0), (1.35, 18, 1.35), TIMBER)
        s.box("dt", (0, 14.5, 0), (1.9, 1.6, 1.9), TIMBERD)
        s.box("db", (0, -23.6, -2), (4.6, 1.0, 4.6), TIMBERD)
        for i in range(4):
            r = rot(y=90 * i)
            s.box(f"dw{i}", V3(0, -21.0, -2) + r @ V3(0, 0, 4.4), (4.9, 2.6, .8), TIMBER, r)


# ---------------------------------------------------------------------------------------------------- yoke and cradles
def yoke(s, P):
    with up(s, P):
        for x, k in SIDE:
            s.beam("y1" + k, (12 * x, 57, 0), (28 * x, 56, -1), 2.4, 2.4, TIMBER, over=1)
            s.beam("y2" + k, (28 * x, 56, -1), (43 * x, 59, -1), 2.1, 2.1, TIMBER, over=1)
    for x, k in SIDE:
        t = T(P, (38 * x, 57, -1))
        q = rot(z=4 * P["st"] * x + {"atk": 12, "atk_wind": -10}.get(P["k"], 0), x=3 * P["st"])
        s.box("yk" + k, t, (1.6, 3.0, 3.0), IRON)
        with s.turn(q, (0, 0, 0), t):
            for i in range(4):
                cx, cz = (-1, 1)[i % 2] * 8.2, (-1, 1)[i // 2] * 8.2
                s.chain(f"ch{k}{i}", [V3(cx * j / 4, -2.6 - 2.9 * j, cz * j / 4) for j in range(5)], IRON, .55)
            s.box("cb" + k, (0, -25.4, 0), (9.6, .9, 9.6), TIMBERD)
            for i in range(4):
                r = rot(y=90 * i)
                s.box(f"cp{k}{i}", r @ V3(9.2, -19.4, 9.2), (1.2, 6.8, 1.2), TIMBER)
                s.box(f"ct{k}{i}", r @ V3(0, -14.2, 9.3), (8.6, 1.0, .9), TIMBER, r)
                s.box(f"cl{k}{i}", r @ V3(0, -24.2, 9.3), (8.6, 1.0, .9), TIMBER, r)
                for j in range(5):
                    s.box(f"cs{k}{i}{j}", r @ V3(-6.4 + 3.2 * j, -19.4, 9.3), (.65, 4.6, .5), TIMBER, r)
            s.box("bl" + k, (0, -23.4, 0), (7.6, 1.4, 7.6), WOOL)
            if P["p2"]:
                for i in range(4):
                    flame(s, f"bf{k}{i}", (-4 + 8 * (i % 2), -23, -4 + 8 * (i // 2)), 15 + 4 * sin(i * 2 + x), 6, i + x)


if __name__ == "__main__":
    make(ID, "05_mire.yml", SCALE, {f"{ID}_stump_rm": stump, f"{ID}_body_rm": body, f"{ID}_house_rm": house, f"{ID}_arms_rm": arms, f"{ID}_thin_rm": thin, f"{ID}_yoke_rm": yoke}, FRAMES, pose)
