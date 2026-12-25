#!/usr/bin/env python3
"""Cold Ember, the salamander that lives in a drowned fireplace (docs/modules/mob_remake.md §11.5).

    python3 tools/pack/art/mob_coldember.py && python3 tools/pack/art/mob_finish.py coldember

Concept: docs/concepts/region/05_coldember_*.webp. 2.0 blocks high, 3.0 wide, 7.5 long with 3.0 of tail. Wet black skin, a back of
twelve loose coal plates; the embers under them show only in the gaps. Second look: three plates and one left gill are gone.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import bend, make, mottle, nrm
from mob_round import SIDE, V3, flat, hx, look, noise, ramp, rot

sin, cos, pi = math.sin, math.cos, math.pi
ID, F, SCALE = "coldember", "13_region_bosses.yml", 1.0
SWING = ["atk_wind", "atk_in"]
ONE = ["", "a", "b", "atk", "cast", *SWING]
FRAMES = [*ONE, *("p2" + ("_" + x if x else "") for x in ONE)]

SKIN = mottle(["28272a", "343336", "424146", "504f55"], seed=110, f=.5, top=.16)
COAL = mottle(["1f1f21", "2d2d2f", "3d3d3f", "545453"], seed=111, f=.65, top=.22)
BELLY = mottle(["77746c", "918d83", "a8a499"], seed=112, f=.5, top=.1)
PURPLE = mottle(["5f3d63", "7b527f", "986c9b"], seed=113, f=.7, top=.14)
MOUTH, TONGUE = mottle(["6f3f44", "8c545a"], seed=114, f=.6), mottle(["99626a", "b67a81"], seed=115, f=.6, top=.1)
INK, GLINT = flat("0d0c0d"), flat("dcdcd8")


def ember(p, n):
    k = .6 * noise(p, .45, 116) + .4 * noise(p, 1.3, 117)
    return ramp(k * 1.05, [hx("7a2208"), hx("c9430f"), hx("f07a1c"), hx("ffb648")])


def bellied(line):
    """Black back over a grey belly, ragged where they meet."""
    def f(p, n):
        e = line + 2.6 * (noise(p, .35, 118) - .5)
        return np.where((p[:, 1] < e)[:, None], BELLY(p, n), SKIN(p, n))
    return f


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    h = {"": (0, 0, 5), "a": (-9, 0, 5), "b": (9, 0, 5), "atk_wind": (34, 9, 40), "atk_in": (4, 5, 44), "atk": (-22, -7, 9), "cast": (0, 26, 34)}[k]    # head yaw, pitch, gape
    return dict(p2=p2, k=k, st=st, yaw=h[0], pitch=h[1], gape=h[2], y={"atk_wind": -1.5, "atk": -3, "cast": 1.5}.get(k, 0), z={"atk_wind": 5, "atk_in": -4, "atk": -9}.get(k, 0),
                bow={"atk_wind": 1.0, "atk": -.7, "atk_in": .2}.get(k, 0), chest={"cast": 8, "atk_wind": 3, "atk": -3}.get(k, 0))


def spine(P, z):
    """Place and turn of the body at length z (it swings like a lizard's when it walks)."""
    def x(z):
        w = P["st"] * (1.0 + .055 * max(0, z)) * 2.6 * sin(z / 17.0)
        return w + P["bow"] * (3.4 * cos(z / 24.0) - 2.4 + (.004 * z * z if z > 0 else 0))
    lift = math.radians(P["chest"]) * max(0, 20 - z) * .55 + (.6 * abs(P["st"]))
    yaw = -math.degrees(math.atan((x(z + 1) - x(z - 1)) / 2)) * -1
    return V3(x(z), P["y"] + lift, z + P["z"]), rot(y=yaw) @ rot(x=P["chest"] * .55 if z < 20 else 0)


MISSING = ("t2", "l2", "t3")


def trunk(s, P):
    secs = ((-9.9, 4.6, 9.6), (.9, 6.2, 10.6), (11.7, 4.6, 10.2), (20.5, 4.2, 9.0))
    for i, (z, L, w) in enumerate(secs):
        o, r = spine(P, z)
        with s.turn(r, (0, 0, 0), o):
            s.box(f"bo{i}", (0, 15.6, 0), (w, 6.6, L + .9), s.held(bellied(12.6), np.eye(3), (0, 0, 0)))
            s.box(f"be{i}", (0, 9.6, 0), (w - 2.2, 1.4, L + 1.0), BELLY)
            s.box(f"em{i}", (0, 23.6, 0), (w - .4, 4.6, L + .2), ember, glow=14)
            s.box(f"en{i}", (0, 26.8, 0), (w - 2.6, 3.0, L + .2), ember, glow=14)
            if i in (0, 3):                                              # the ends of the shell are closed
                e = -1 if i == 0 else 1
                s.box(f"ec{i}", (0, 23.4, (L + .5) * e), (w + .5, 5.0, .7), COAL)
                s.box(f"ed{i}", (0, 27.6, (L + .4) * e), (w - 2.4, 2.8, .7), COAL)
            tilt = (5, 0, -3, -6)[i]
            top = (29.6, 30.6, 29.9, 28.2)[i]
            gone = MISSING if P["p2"] else ()
            if f"t{i}" not in gone:
                s.box(f"pt{i}", (0, top, 0), (w - 3.6, 1.7, L - .65), COAL, rot(x=tilt))
                s.box(f"pu{i}", (.3 * (-1) ** i, top + 1.7, .2), (w - 5.4, .8, L - 1.7), COAL, rot(x=tilt))
            for x, d in SIDE:
                if f"{d}{i}" in gone:
                    continue
                if x < 0 and f"l{i}" in gone:
                    continue
                q = rot(z=-24 * x)
                s.box(f"ps{d}{i}", ((w + .2) * x, 24.6, 0), (1.5, 4.3, L - .65), COAL, q)
                s.box(f"pv{d}{i}", ((w + 1.0) * x, 18.0 - .5 * (i % 2), .3), (1.2, 2.7 + .4 * (i % 2), L - .8), COAL, rot(z=-5 * x))
            if P["p2"] and i in (2, 3):                                  # crumbs of the lost plates
                for j in range(3):
                    s.box(f"cr{i}{j}", (-5 + 4.4 * j, 29.6 - .6 * j, -2.6 + 2.4 * j), (1.1, .8, 1.0), COAL, rot(x=20 * j, y=31 * j, z=14))
    # neck
    o, r = spine(P, -16.5)
    with s.turn(r, (0, 0, 0), o):
        s.box("nk", (0, 18.4, -2.6), (9.6, 7.4, 5.4), s.held(bellied(13.0), np.eye(3), (0, 0, 0)), rot(x=-3))
        s.box("nl", (0, 11.0, -1.0), (8.2, 1.6, 6.2), BELLY)
    # tail
    zs = (29.8, 38.6, 47.4, 56.6)
    for i, z in enumerate(zs):
        o, r = spine(P, z)
        with s.turn(r, (0, 0, 0), o):
            h, y, w = (7.4, 6.3, 5.1, 3.7)[i], (18.6, 18.4, 18.5, 18.6)[i], (6.6, 5.4, 4.0, 2.6)[i]
            s.box(f"ta{i}", (0, y, 0), (w, h, 5.2 if i < 3 else 6.2), s.held(bellied((14.4, 14.8, 15.6, 16.6)[i]), np.eye(3), (0, 0, 0)))
            s.box(f"tb{i}", (0, y + h + .3, 0), (w * .42, 1.0, 4.4), COAL)
    o, r = spine(P, 64.5)
    with s.turn(r, (0, 0, 0), o):
        s.box("ta4", (0, 18.4, 0), (1.5, 2.5, 2.9), SKIN)


def head(s, P):
    o, r = spine(P, -20.5)
    q = rot(y=P["yaw"]) @ rot(x=P["pitch"])
    with s.turn(r @ q, (0, 0, 0), o + r @ V3(0, 19.6, 0)):
        up = rot(x=P["gape"] * .32)
        J = V3(0, -1.2, -3.0)
        with s.turn(up, (0, 0, 0), J):
            s.box("sk", (0, 5.0, -4.6), (11.6, 4.6, 7.4), SKIN)
            s.box("sk2", (0, 9.2, -4.6), (8.4, 1.2, 6.0), SKIN)
            s.box("sn", (0, 3.6, -17.6), (11.0, 4.0, 6.4), SKIN)
            s.box("sf", (0, 3.0, -24.2), (9.4, 3.2, 1.3), SKIN)
            s.box("sw", (0, 2.4, -10.0), (12.4, 2.2, 11.0), SKIN)
            s.box("pal", (0, -.4, -13.4), (10.2, .7, 10.4), MOUTH)
            for x, e in SIDE:
                s.box("no" + e, (3.8 * x, 4.0, -25.4), (.8, .8, .3), INK)
                s.box("kn" + e, (6.6 * x, 11.0, -8.6), (2.0, 1.5, 2.4), COAL)            # small eyes on knobs
                s.box("ey" + e, (11.5 * x, 6.0, -13.0), (.5, 1.3, 1.5), INK)
                s.box("eg" + e, (12.0 * x, 6.5, -13.5), (.25, .6, .6), GLINT)
                s.box("br" + e, (10.6 * x, 7.8, -12.6), (1.6, .8, 2.4), SKIN)
                s.box("ck" + e, (12.0 * x, 2.6, -3.4), (1.3, 3.0, 3.8), SKIN)
        lo = rot(x=-P["gape"] * .62)
        with s.turn(lo, (0, 0, 0), J):
            s.box("ja", (0, -2.7, -11.6), (11.6, 1.7, 11.2), BELLY)
            s.box("jb", (0, -2.6, -23.0), (9.8, 1.5, 1.2), BELLY)
            s.box("jc", (0, -4.4, -7.6), (9.0, 1.2, 7.6), BELLY)
            s.box("to", (0, -.7, -11.0), (7.6, .7, 8.4), TONGUE)
            s.box("gu", (0, -1.1, -11.4), (10.4, .4, 10.8), MOUTH)
            for x, e in SIDE:                                             # skin that stretches at the corner of the mouth
                s.box("co" + e, (10.6 * x, 1.0, -2.6), (.8, 3.4, 2.2), MOUTH, rot(x=P["gape"] * .3))
        fan = {"atk_wind": 14, "cast": 16, "atk": -14}.get(P["k"], 0)
        for x, e in SIDE:
            for i, (a, L) in enumerate(((58, 15.5), (24, 15.0), (-10, 12.6))):
                if P["p2"] and x < 0 and i == 1:
                    s.box("gx", (11.6 * x, 3.6, .6), (1.0, 1.1, 1.1), PURPLE, rot(z=20))
                    continue
                gill(s, f"g{e}{i}", V3(10.6 * x, 6.2 - 3.0 * i, .6 + .5 * i), x, a + fan * (1 if i < 2 else -1) + 4 * P["st"] * (1 if i % 2 else -1), L)


def gill(s, n, a, x, up, L):
    """One thick feathery gill: three joints curling up, violet at the end, nubs along its back edge."""
    for j in range(3):
        t = math.radians(up + 9 * j)
        d = nrm((x * cos(t), sin(t), .42 + .08 * j))
        b = a + d * L / 3
        w = (1.75, 1.6, 1.45)[j]
        s.beam(f"{n}{j}", a, b, w, w, SKIN if j < 2 else PURPLE, over=.35)
        q = look(d)
        for m in range(2):
            c = a + d * L / 3 * (.3 + .5 * m) + V3(0, -.2, 0) + nrm(np.cross(d, (0, 0, 1)) * -x + V3(0, 0, 1.1)) * (w + .7)
            s.box(f"{n}{j}n{m}", c, (.7, .7, .75), PURPLE, q)
        a = b


def legs(s, P):
    k, st = P["k"], P["st"]
    for n, z, ph, toes in (("f", -11.5, 1, 4), ("h", 21.0, -1, 5)):
        o, r = spine(P, z)
        for x, d in SIDE:
            go = st * x * ph
            hp = o + r @ V3(9.6 * x, 16.0, 0)
            f = V3(18.2 * x, 2.4 if go < 0 else 0, z + (-4.5 if n == "f" else 2.0) - 6.0 * go + P["z"] * .35)
            if n == "f" and k in ("atk", "atk_in"):
                f = f + V3(1.5 * x, 0, -5)
            if n == "f" and k == "cast":
                f = f + V3(1.0 * x, 0, 2)
            an = f + V3(-.6 * x, 3.6, .8)
            kn, _ = bend(hp, an, 9.4, 9.4, (1.0 * x, 1.0, .35 if n == "f" else .1))
            s.beam(f"{n}u{d}", hp, kn, 3.4, 3.7, SKIN, over=1.4)
            s.beam(f"{n}l{d}", kn, an, 3.1, 3.3, SKIN, over=1.3)
            q = rot(y=(-24 if n == "f" else -34) * x)
            s.box(f"{n}p{d}", f + q @ V3(0, 1.3, -.6), (3.3, 1.3, 3.2), SKIN, q)
            for i in range(toes):
                t = q @ rot(y=-(i - (toes - 1) / 2) * (24 if toes == 4 else 22))
                s.box(f"{n}t{d}{i}", f + q @ V3(0, 0, -1.0) + t @ V3(0, .9, -4.6), (.95, .9, 2.8), SKIN, t)
                s.box(f"{n}e{d}{i}", f + q @ V3(0, 0, -1.0) + t @ V3(0, .8, -7.6), (1.15, .8, .8), COAL, t)


PARTS = {f"{ID}_{n}_rm": d for n, d in (("trunk", trunk), ("head", head), ("legs", legs))}

if __name__ == "__main__":
    make(ID, F, SCALE, PARTS, FRAMES, pose, texel=.9)
