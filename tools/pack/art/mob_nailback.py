#!/usr/bin/env python3
"""Motdeung, the rat that wears the smithy (docs/modules/mob_remake.md §11.2).

    python3 tools/pack/art/mob_nailback.py && python3 tools/pack/art/mob_finish.py nailback

Concept: docs/concepts/region/02_nailback_*.webp. 3.4 blocks high, 3.6 wide, 4.6 long; without its scrap 2.0 by 1.8. The four
bundles on its back are parts of their own (sign, shield, two sheaves of nails), because each can be beaten off it. Cast: it
rolls its back forward until every nail points ahead. Second look: a cart wheel where the sign hung, bare front teeth.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import bend, grain, make, mottle, nrm
from mob_round import SIDE, V3, flat, hx, look, noise, rot

sin, cos, pi = math.sin, math.cos, math.pi
ID, F, SCALE = "nailback", "13_region_bosses.yml", 1.0
SWING = ["atk_wind", "atk_in"]
ONE = ["", "a", "b", "atk", "cast", *SWING]
FRAMES = [*ONE, "sweep", "ram", *("p2" + ("_" + x if x else "") for x in ONE), "p2_ram"]

SKIN = mottle(["7e5653", "98706b", "ad847d", "c29a91"], seed=20, f=.5, top=.12)
SKIND = mottle(["5c3b3a", "744f4c", "8b625d"], seed=21, f=.5, top=.1)
DARKI = mottle(["232227", "2f2e34", "3c3b42", "4a4951"], seed=22, f=.55, top=.16)
BARE = mottle(["55545a", "6c6b71", "85848a", "9c9b9f"], seed=23, f=.6, top=.16)
RUST = mottle(["5c2a1e", "7a3a29", "934a36"], seed=24, f=.6, top=.1)
NAILC = mottle(["26252b", "33323a", "42414a"], seed=25, f=.5, top=.2)
MUSTARD = grain(["65583a", "7f6e44", "938152", "a59465"], seed=26, axis=0)
OAK, OAKD = grain(["4d3d25", "6a5532", "857043"], seed=27), grain(["3a3027", "51453a", "685a4a"], seed=28)
INK, WHITE, NOSE = flat("0f0d0e"), flat("e8e2da"), mottle(["2a1a1c", "3c2629"], seed=29, f=.6)
CAP, TOOTH, GUM = mottle(["7f878c", "a9b1b4", "c9cfcf"], seed=30, f=.6, top=.2), mottle(["b39c62", "d6c28b", "ebdcae"], seed=31, f=.6), flat("5b2a2b")


def plated(p, n):
    """Black iron plate with brick-red rust eating in from its corners."""
    k = .6 * noise(p, .20, 32) + .4 * noise(p, .7, 33)
    return np.where((k > .635)[:, None], RUST(p, n), DARKI(p, n))


PIV = V3(0, 12, -8)


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    pitch = {"atk_wind": 11, "atk_in": -4, "atk": -8, "cast": -20, "ram": -10, "sweep": 0}.get(k, 0)       # + = chest up
    yaw = {"sweep": 30, "atk_wind": -6, "atk": 5, "ram": -16}.get(k, 0)
    roll = 2.0 * st + {"sweep": -7, "ram": 6}.get(k, 0)
    O = {"atk_wind": V3(0, 1.5, 3), "atk_in": V3(0, 0, -3), "atk": V3(0, -1, -6), "cast": V3(0, 2.0, 5), "ram": V3(0, -1, -4)}.get(k, V3(.6 * st, .6 * abs(st), 0))
    nod = {"atk_wind": -20, "atk_in": 4, "atk": 14, "cast": 14, "ram": 4}.get(k, 0)
    return dict(p2=p2, k=k, st=st, R=rot(x=pitch, y=yaw, z=roll), O=O, nod=nod, open={"atk_wind": 20, "atk_in": 24, "atk": 4}.get(k, 5))


def T(P, q):
    return P["O"] + PIV + P["R"] @ (V3(*q) - PIV)


def turned(s, P):
    return s.turn(P["R"], PIV, P["O"])


# ---------------------------------------------------------------------------------------------------- body
def trunk(s, P):
    with turned(s, P):
        s.box("skin0", (0, 13.6, -3), (12.6, 5.6, 15.5), SKIN)
        s.box("skin1", (0, 12.4, 14), (11.0, 4.8, 8.5), SKIN)
        s.box("belly", (0, 7.8, 3), (9.8, 1.2, 14), SKIND)
        s.box("neckp", (0, 21.6, -15.6), (12.6, 7.0, 4.8), plated, rot(x=6))
        s.box("chest", (0, 21.8, -5.4), (14.0, 8.0, 7.4), plated, rot(x=3))
        s.box("mid", (0, 21.4, 7.0), (13.2, 8.2, 6.6), plated, rot(x=-2))
        s.box("rump", (0, 18.6, 18.8), (12.4, 7.6, 6.6), plated, rot(x=9))
        for i, (y, z, w, d) in enumerate(((30.2, -4.5, 11.0, 5.6), (31.0, 4.6, 10.2, 5.0), (28.6, 13.4, 9.6, 4.8), (32.6, .4, 6.4, 5.2))):
            s.box(f"rdg{i}", (0, y, z), (w, 1.9, d), DARKI, rot(x=(-4, 2, 9, 0)[i]))
        s.box("rd4", (0, 25.6, 21.8), (8.4, 1.5, 3.2), DARKI, rot(x=12))
        for x, k in SIDE:
            s.box("seam" + k, (13.7 * x, 22, 1.2), (.8, 7.0, 1.2), RUST)
            s.box("seam2" + k, (12.7 * x, 20, 13.4), (.8, 6.4, 1.1), RUST, rot(x=8))
            for j in range(3):
                s.box(f"rv{k}{j}", (14.2 * x, 26.4 - 4.4 * j, -9.6), (.4, .7, .7), BARE)
        # iron cap on the nape
        s.box("nape", (0, 26.6, -20.0), (6.6, 1.8, 4.6), DARKI, rot(x=22))
        s.box("nape2", (0, 23.6, -23.0), (6.2, 2.0, 1.3), DARKI, rot(x=14))
        w = 1.2 * P["st"]
        s.beam("tl0", (0, 17.0, 24.4), (w, 12.8, 30.4), 3.0, 2.6, SKIN)
        s.beam("tl1", (w, 12.8, 30.4), (2.2 * w, 9.6, 35.0), 2.3, 2.1, SKIN)


def head(s, P):
    q = P["R"] @ rot(x=-6 - P["nod"], y=-P["st"] * 2)
    r = rot(x=P["open"])
    with s.turn(q, (0, 0, 0), T(P, (0, 18.4, -18.6))):
        s.box("skull", (0, .6, -5.4), (8.4, 6.2, 6.0), SKIN)
        s.box("top", (0, 6.6, -4.6), (7.4, .9, 5.0), SKIN)
        s.box("jowl", (0, -5.0, -3.8), (11.2, 3.0, 5.8), SKIN)
        s.box("jow2", (0, -5.6, 1.0), (12.2, 3.0, 2.6), SKIND)
        s.box("snout", (0, -.7, -14.4), (6.4, 3.8, 4.8), SKIN)
        s.box("snt2", (0, 2.0, -11.8), (5.0, 1.8, 4.4), SKIN, rot(x=-12))
        s.box("nose", (0, 1.9, -19.1), (3.6, 1.8, 1.0), NOSE)
        s.box("lip", (0, -4.0, -17.2), (5.2, .8, 1.8), SKIND)
        for x, k in SIDE:
            s.box("nl" + k, (1.7 * x, 1.6, -20.0), (.8, .7, .3), INK)
            s.box("ey" + k, (6.7 * x, 2.7, -11.7), (2.0, .85, .35), INK)
            s.box("ew" + k, (8.6 * x, 2.7, -10.6), (.35, .8, 1.0), WHITE)
            s.box("eb" + k, (6.4 * x, 4.0, -11.6), (2.6, .7, .8), SKIND, rot(z=-7 * x))
            s.box("er" + k, (9.0 * x, 6.6, -2.4), (2.2, 3.0, 1.2), SKIN, rot(z=-6 * x))
            s.box("ei" + k, (9.0 * x, 6.4, -3.7), (1.4, 2.0, .3), SKIND, rot(z=-6 * x))
            s.box("ch" + k, (6.8 * x, -2.4, -11.8), (1.6, 2.2, 2.0), SKIN)
        h = V3(0, -5.0, -6.6)
        s.box("jaw", h + r @ V3(0, -1.2, -5.6), (5.0, 1.5, 6.0), SKIND, r)
        s.box("maw", h + r @ V3(0, .5, -5.6), (4.2, .45, 5.2), GUM, r)
        # two front teeth: iron caps while the smithy holds
        c = CAP if not P["p2"] else TOOTH
        for x, k in SIDE:
            s.box("in" + k + "t" * P["p2"], (1.75 * x, -5.6 - (.6 if P["p2"] else 0), -18.0), (1.55, 2.4 + (.6 if P["p2"] else 0), .7), c)
            s.box("bt" + k, (3.8 * x, -4.8, -15.6), (.5, 1.0, .8), TOOTH)
            s.box("bu" + k, (4.4 * x, -4.8, -12.4), (.5, .9, 1.0), TOOTH)
            s.box("lo" + k, h + r @ V3(1.3 * x, 1.3, -10.6), (1.0, 1.3, .5), TOOTH, r)


def legs(s, P):
    st, k = P["st"], P["k"]
    for x, d in SIDE:
        for n, X, z, ph, w in (("f", 13.2, -9.5, 1, 5.0), ("h", 12.0, 17.5, -1, 4.8)):
            lift = 2.6 if st * x * ph < 0 else 0
            f = V3(X * x, lift, z - 5.0 * st * x * ph)
            if n == "f" and k in ("atk", "atk_in", "ram"):
                f = f + V3(0, 0, -4)
            if k == "cast" and n == "f":
                f = f + V3(1.5 * x, 0, -5)
            hp = T(P, (X * x, 14.5, z))
            s.beam(f"{n}l{d}", hp, f + V3(0, 3, .6), w * .92, 4.4, SKIN, over=1.2)
            q = P["R"] @ rot(x=(4 if n == "f" else 9), z=4 * x)
            c = hp + P["R"] @ V3(1.9 * x, .8, .3)                       # iron skirt over the limb
            s.box(f"{n}a{d}", c, (3.0, 7.0, 5.7 if n == "f" else 6.4), plated, q)
            s.box(f"{n}b{d}", c + q @ V3(.5 * x, -6.2, 0), (3.0, 1.0, 5.9 if n == "f" else 6.6), RUST, q)
            r = rot(y=-6 * x)
            s.box(f"{n}p{d}", f + r @ V3(0, 1.9, -1.4), (w, 1.9, 5.4), SKIN, r)
            for i in range(4):
                s.box(f"{n}t{d}{i}", f + r @ V3((i - 1.5) * w * .5, 1.2, -7.2), (w * .19, 1.1, .9), SKIND if i % 2 else SKIN, r)


# ---------------------------------------------------------------------------------------------------- the four bundles
def board(s, P):
    """His right shoulder: an old shop sign on its two posts; later a whole cart wheel."""
    with turned(s, P):
        if P["p2"]:
            return wheel(s, V3(17.5, 34.0, -10.0), rot(y=-52) @ rot(x=-10))
        q = rot(y=-10) @ rot(x=14) @ rot(z=-21)
        c = V3(14.5, 38.4, -17.0)
        for i, (w, o) in enumerate(((11.0, .4), (11.6, -.5), (10.8, .2))):
            b = c + q @ V3(o, 4.0 - 4.0 * i, .1 * i)
            s.box(f"pl{i}", b, (w, 1.9, .9), s.held(MUSTARD, q, b), q)
            s.box(f"pn{i}", c + q @ V3(o + (w - .6) * (1 if i % 2 else -1), 4.0 - 4.0 * i + .9, 0), (1.3, .8, .95), s.held(MUSTARD, q, b), q)
        for i, x in enumerate((-6.6, 5.6)):
            a, e = c + q @ V3(x, 5.8, 1.9), V3((7.4, 14.0)[i], 25.0, -13.6)
            m = c + q @ V3(x, -5.6, 1.9)
            s.beam(f"po{i}", a, m, 1.25, .95, OAK, over=.8)
            s.beam(f"pq{i}", m, e, 1.25, 1.25, OAK, over=.8)
            s.box(f"cl{i}", c + q @ V3(x, 5.8, .4), (1.6, 1.3, 1.9), OAKD, q)
            s.box(f"cm{i}", c + q @ V3(x, -5.4, .2), (1.6, 1.8, 1.8), BARE, q)
            s.box(f"cn{i}", c + q @ V3(x, -5.4, -1.7), (.6, .6, .3), DARKI, q)


def wheel(s, c, q, R=11.5):
    for i in range(10):
        r = q @ rot(z=36 * i)
        s.box(f"wr{i}", c + r @ V3(0, R, 0), (R * .345, 1.25, 1.35), OAKD, r)
        s.box(f"wt{i}", c + r @ V3(0, R + 1.3, 0), (R * .375, .45, 1.1), BARE if i % 3 else RUST, r)
        s.box(f"ws{i}", c + r @ V3(0, R * .5, 0), (.75, R * .5, .7), s.held(OAK, r @ rot(x=90), c), r)
    s.box("wh", c, (2.3, 2.3, 2.1), OAKD, q)
    s.box("wi", c, (1.2, 1.2, 2.7), BARE, q @ rot(z=45))


def shield(s, P):
    """His left shoulder: a round shield, rim eaten by rust."""
    with turned(s, P):
        q = rot(y=48) @ rot(x=13)
        c, R = V3(-17.6, 30.6, -8.0), 9.6
        round_shield(s, c, q, R)
        s.beam("arm", (-11, 28, -4), c + q @ V3(0, 0, 1.0), 1.7, 1.7, DARKI)
        s.beam("arm2", (-12, 23, -8), c + q @ V3(0, -5, 1.0), 1.3, 1.3, RUST)


def round_shield(s, c, q, R):
    for i, (w, h) in enumerate(((R, R * .42), (R * .92, R * .66), (R * .72, R * .88), (R * .44, R))):
        s.box(f"sd{i}", c + q @ V3(0, 0, -.02 * i), (w, h, .85 + .02 * i), BARE, q)
    for i, (w, h) in enumerate(((R * .74, R * .30), (R * .62, R * .54), (R * .36, R * .74))):
        s.box(f"se{i}", c + q @ V3(0, 0, -1.0 - .02 * i), (w, h, .5), mottle(["46454b", "56555b", "68676d"], seed=34, f=.6), q)
    s.box("sf", c + q @ V3(0, 0, -1.8), (3.0, 3.0, .9), BARE, q)
    s.box("sg", c + q @ V3(0, 0, -2.7), (1.4, 1.4, .8), CAP, q)
    for i in range(8):
        r = q @ rot(z=45 * i + 22.5)
        s.box(f"sr{i}", c + r @ V3(0, R * .93, -.7), (R * (.18 if i % 2 else .26), .9, .65), RUST if i % 3 != 1 else BARE, r)


def nail(s, n, a, d, L, w=1.35):
    d = nrm(d)
    q = look(d, 20)
    a = V3(*a)
    s.box(n, a + d * L / 2, (w, w, L / 2), NAILC, q)
    s.box(n + "h", a + d * (L + .5), (w * 2.3, w * 2.3, .8), NAILC, q)
    s.box(n + "i", a + d * (L + 1.4), (w * 1.6, w * 1.6, .35), DARKI, q)
    s.box(n + "r", a + d * 2.6, (w * 1.35, w * 1.35, 2.2), RUST, q)


def blade(s, n, a, d, L, w=1.8):
    d = nrm(d)
    q = look(d, 8)
    a = V3(*a)
    s.box(n, a + d * L / 2, (w, w * .62, L / 2), BARE, q)
    s.box(n + "x", a + d * L / 2, (w * .62, w, L / 2 - .3), BARE, q)
    s.box(n + "t", a + d * (L + 1.0), (w * .5, w * .5, 1.4), BARE, q)
    s.box(n + "r", a + d * 2.4, (w * 1.3, w * 1.3, 1.9), RUST, q)


#        base            direction          length kind
SHEAF = [((5.0, 30, -2), (.40, 1, -.22), 21.5, blade), ((8.0, 29, 1.0), (.80, 1, -.10), 17.5, nail), ((3.0, 31, 2.0), (.16, 1, -.02), 19.0, nail),
         ((6.0, 30, 5.0), (.44, 1, .22), 20.5, nail), ((9.0, 28, 8.0), (.90, .9, .36), 17.0, blade), ((3.4, 29, 10.0), (.18, 1, .62), 20.0, nail),
         ((6.6, 28, 13.0), (.42, .82, .92), 20.0, blade), ((9.4, 26, 14.6), (.92, .52, .66), 14.6, nail), ((4.2, 27, 17.0), (.20, .52, 1), 18.0, blade),
         ((7.8, 25, 18.6), (.56, .34, .9), 13.6, nail)]


def nails(x):
    """One of the two sheaves on its hindquarters."""
    def draw(s, P):
        roll = rot(x={"cast": -46, "atk_wind": 6}.get(P["k"], 0))            # the back curls: every nail comes round to the front
        with turned(s, P), s.turn(roll, (0, 21, 1), V3(0, -1.5, -4) if P["k"] == "cast" else V3(0, 0, 0)):
            for i, (a, d, L, kind) in enumerate(SHEAF):
                j = 1 if x > 0 else -1
                w = .96 if (i % 3 == 0) == (x > 0) else 1.03                # the two sheaves are not copies of each other
                kind(s, f"n{i}", (a[0] * x, a[1], a[2] + .6 * j), (d[0] * x + .05 * (-1) ** i, d[1], d[2] + .07 * j * (-1) ** i), L * w)
            s.box("bd0", (7.0 * x, 30.4, 3.6), (4.2, 1.5, 6.6), RUST, rot(x=2, z=-10 * x))
            s.box("bd1", (7.2 * x, 27.4, 15.0), (4.4, 1.4, 5.0), RUST, rot(x=14, z=-14 * x))
    return draw


# ---------------------------------------------------------------------------------------------------- rolled into a ball
BALL = ["", *(f"r{i}" for i in range(1, 6))]


def ball(s, i):
    """Curled up and rolling on the cart wheel: 60 degrees a frame."""
    with s.turn(rot(x=-60 * i), (0, 0, 0), (0, 25, 0)):
        s.drum("core", (0, 0, 0), 14.5, 11.5, plated, rot(z=90) @ rot(y=11), k=5)
        s.drum("cor2", (0, 0, 0), 12.0, 13.4, DARKI, rot(z=90), k=5)
        s.box("sn", (0, 11.0, -11.5), (6.2, 4.4, 4.4), SKIN, rot(x=45))
        s.box("sm", (0, 8.6, -16.0), (3.4, 1.6, 1.4), NOSE, rot(x=45))
        for x, k in SIDE:
            for j, a in enumerate((20, 84, 148, 212, 276, 332)):
                r = rot(x=a)
                d = r @ V3(.38 * x + (.2 if j % 2 else 0) * x, 1, 0)
                (nail if (j + (x > 0)) % 2 else blade)(s, f"q{k}{j}", r @ V3(6.4 * x, 12.0, 0), d, 9.0 + 1.4 * (j % 3), 1.5)
        wheel(s, V3(14.8, 0, 0), rot(y=90), 13.6)
        round_shield(s, V3(-14.6, 0, 0), rot(y=90), 9.6)


# ---------------------------------------------------------------------------------------------------- without its scrap
def bare_pose(fr):
    st = {"a": 1, "b": -1}.get(fr, 0)
    k = fr
    pitch = {"atk_wind": 12, "atk_in": -3, "atk": -7, "cast": 6}.get(k, 0)
    return dict(p2=True, k=k, st=st, R=rot(x=pitch, z=2.4 * st), O=V3(.6 * st, .8 * abs(st), {"atk": -4, "atk_wind": 2}.get(k, 0)),
                nod={"atk_wind": -14, "atk": 10, "cast": -16}.get(k, 0), open={"atk_wind": 18, "atk_in": 20, "cast": 14}.get(k, 3))


def bare_body(s, P):
    with s.swell(.80):
        with turned(s, P):
            s.box("b0", (0, 15.4, -7), (11.2, 8.0, 9.0), SKIN, rot(x=3))
            s.box("b1", (0, 15.6, 6), (12.0, 8.6, 8.4), SKIN)
            s.box("b2", (0, 14.0, 17), (11.0, 7.6, 6.6), SKIN, rot(x=8))
            s.box("b3", (0, 7.0, 3), (9.8, 1.2, 13), SKIND)
            for i in range(6):                                        # the marks the bindings left
                s.box(f"sc{i}", (((-1) ** i) * (3 + i % 3 * 2.6), 24.0 - .5 * abs(i - 2), -9 + 5 * i), (2.0, .5, .7), SKIND, rot(y=30 * (-1) ** i))
            for x, k in SIDE:
                for i in range(3):
                    s.box(f"rb{k}{i}", (12.0 * x, 15, -1 + 5 * i), (.5, 5.6 - i * .6, .7), SKIND, rot(x=6))
                s.box("bn" + k, (6 * x, 24.6, 1 + 2 * x), (.9, 1.9, .9), RUST, rot(z=20 * x))       # a few stubs that stayed in
            w = 1.4 * P["st"]
            s.beam("tl0", (0, 14.0, 23), (w, 11, 29.4), 2.9, 2.5, SKIN)
            s.beam("tl1", (w, 11, 29.4), (2.2 * w, 8.6, 34.4), 2.2, 2.0, SKIN)


def bare_head(s, P):
    with s.swell(.80):
        head(s, {**P, "O": P["O"] + V3(0, -2.0, 1.5)})


def bare_legs(s, P):
    st = P["st"]
    with s.swell(.80):
        for x, d in SIDE:
            for n, X, z, ph, w in (("f", 9.6, -9.0, 1, 4.6), ("h", 9.4, 15.5, -1, 4.6)):
                f = V3(X * x, 3.0 if st * x * ph < 0 else 0, z - 5.5 * st * x * ph)
                hp = T(P, (X * x, 12.5, z))
                s.beam(f"{n}l{d}", hp, f + V3(0, 3, .6), w * .9, 4.6, SKIN, over=1.4)
                s.box(f"{n}p{d}", f + V3(0, 1.9, -1.4), (w, 1.9, 5.2), SKIN)
                for i in range(4):
                    s.box(f"{n}t{d}{i}", f + V3((i - 1.5) * w * .5, 1.2, -7.0), (w * .19, 1.1, .9), SKIND)


PARTS = {f"{ID}_{n}_rm": d for n, d in (("trunk", trunk), ("head", head), ("legs", legs), ("board", board), ("shield", shield), ("nailr", nails(1)), ("naill", nails(-1)))}
BARES = {f"{ID}_bare_{n}_rm": d for n, d in (("body", bare_body), ("head", bare_head), ("legs", bare_legs))}

if __name__ == "__main__":
    make(ID, F, SCALE, PARTS, FRAMES, pose, texel=1.0)
    make(ID + "_bare", F, SCALE, BARES, ONE, bare_pose, (), texel=1.0)
    make(ID + "_ball", F, SCALE, {f"{ID}_ball_rm": ball}, BALL, lambda fr: int(fr[1:] or 0), (), texel=1.0, plain=True)
