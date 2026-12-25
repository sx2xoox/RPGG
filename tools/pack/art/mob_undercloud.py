#!/usr/bin/env python3
"""Undercloud, the ray that swims through sky islands (docs/modules/mob_remake.md §11.7).

    python3 tools/pack/art/mob_undercloud.py && python3 tools/pack/art/mob_finish.py undercloud

Concept: docs/concepts/region/07_undercloud_*.webp. Wings 10.0 blocks across, body 6.0 long and 1.6 thick, tail 6.0. Bits of the belfry it
broke through have stuck to its back: roof tiles, balustrades and, in its second look, a broken spire. The right wing is torn then.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import make, mottle, nrm
from mob_round import SIDE, V3, flat, hx, look, noise, ramp, rot

sin, cos, pi = math.sin, math.cos, math.pi
E3, O3 = np.eye(3), (0, 0, 0)
ID, F, SCALE = "undercloud", "13_region_bosses.yml", 1.0
ONE = ["", "a", "b", "atk", "cast", "atk_wind", "atk_in", "low", "rise"]
FRAMES = [*ONE, *("p2" + ("_" + x if x else "") for x in ONE)]

BLUE = mottle(["4f6883", "64809b", "7b97b0", "93adc2"], seed=150, f=.24, top=.12)
PALE = mottle(["8b929b", "a1a7ae", "b5babf", "c6cacd"], seed=151, f=.24, top=.1)
EDGE = mottle(["93b1c4", "b4cbd8", "d2e0e6"], seed=152, f=.5, top=.12)
RAILC = mottle(["5f5a52", "7a746a", "959084", "aca79b"], seed=153, f=.6, top=.2)
BRICK0 = mottle(["66645f", "7e7b75", "96938c", "aaa7a0"], seed=154, f=.5, top=.16)
MAW, SLIT, WHITE, PUPIL = mottle(["15161c", "23252e"], seed=155), flat("1c1e25"), flat("e6e8e6"), flat("131318")
BLOOD = mottle(["8d8a88", "a8a3a0", "bdb7b2"], seed=156, f=.7)


def tiles(p, n):
    """Roof tiles: rows along z, set off half a tile, with a dark lip at the end of each."""
    r = np.floor(p[:, 2] / 3.0)
    u = p[:, 0] / 2.6 + (r % 2) * .5
    c = np.floor(u)
    h = np.sin(r * 12.99 + c * 78.2) * 43758.5
    k = .18 + .62 * (h - np.floor(h))
    out = ramp(np.clip(k, 0, .999), [hx("332c4e"), hx("463c66"), hx("5a4e7d"), hx("6f6291")])
    lip = ((p[:, 2] / 3.0 - r) > .74) | ((u - c) < .14)
    return np.where(lip[:, None], out * .62, out)


def brick(p, n):
    r = np.floor(p[:, 1] / 2.6)
    a = p[:, 0] + p[:, 2]
    m = ((p[:, 1] / 2.6 - r) < .17) | (((a / 5.0 + (r % 2) * .5) % 1) < .10)
    return np.where(m[:, None], BRICK0(p, n) * .62, BRICK0(p, n))


def two(line=0.0):
    """Blue above, pale below; the border is ragged."""
    def f(p, n):
        if n[1] > .6:
            return BLUE(p, n)
        if n[1] < -.6:
            return PALE(p, n)
        e = line + 2.2 * (noise(p, .4, 157) - .5)
        return np.where((p[:, 1] < e)[:, None], EDGE(p, n), BLUE(p, n))
    return f


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    #      pitch roll yaw  height  wing r/l (added to the root)  bend of the tips
    v = {"": (0, 0, 0, 26, 0, 0, 0), "a": (-3, 0, 0, 23, 17, 17, 8), "b": (3, 0, 0, 29, -17, -17, -14),
         "atk_wind": (8, 28, -10, 38, 10, 14, 8), "atk_in": (4, 6, -4, 34, 0, 0, -4), "atk": (-2, -26, 14, 36, 12, 4, -6),
         "cast": (34, 0, 0, 44, 24, 24, 12), "low": (0, 0, 0, 11, -5, -5, -6), "rise": (52, 0, 0, 46, -26, -26, -16)}[k]
    return dict(p2=p2, k=k, R=rot(y=v[2]) @ rot(z=v[1]) @ rot(x=v[0]), O=V3(0, v[3], 0), wr=v[4], wl=v[5], tip=v[6])


def T(P, q):
    return P["O"] + P["R"] @ V3(*q)


# ---------------------------------------------------------------------------------------------------- hull, head, horns
def trunk(s, P):
    with s.turn(P["R"], O3, P["O"]):
        h = lambda c=(0, 0, 0), l=0.0: s.held(two(l), E3, c)  # noqa: E731
        s.box("h0", (0, 0, -8), (17.5, 7.6, 21), h())
        s.box("h1", (0, 1.2, 22), (13.5, 5.8, 12), h())
        s.box("h2", (0, 1.4, 38), (8.6, 4.4, 7.5), h())
        s.box("h3", (0, 1.4, 48), (4.6, 3.3, 5.0), h())
        s.box("d0", (0, 8.4, -4), (12.5, 1.8, 18), h(l=-20))
        s.box("d1", (0, 7.4, 20), (8.5, 1.6, 12), h(l=-20))
        s.box("d2", (0, 6.2, 37), (4.2, 1.6, 8), h(l=-20))
        for x, d in SIDE:
            s.box("s0" + d, (20 * x, 1.6, -6), (4, 5.2, 18), h())
        # belly plate with five slits a side
        s.box("pl", (0, -8.6, -10), (16.4, 1.6, 15.5), PALE)
        s.box("pm", (0, -8.0, 11), (11.5, 1.5, 9), PALE)
        s.box("pn", (0, -5.2, 28), (7.5, 1.4, 11), PALE)
        s.box("pf", (0, -8.2, -25.8), (16.8, 2.2, .9), EDGE)
        for x, d in SIDE:
            s.box("pe" + d, (16.6 * x, -8.4, -10), (.8, 2.0, 15.7), EDGE)
            for i in range(5):
                s.box(f"gl{d}{i}", ((10.2 - .5 * i) * x, -10.2, -20.6 + 4.9 * i), (5.4 - .3 * i, .35, .95), SLIT)
                s.box(f"gm{d}{i}", (17.5 * x, -8.2, -20.6 + 4.9 * i), (.35, 1.5, .95), SLIT)
        # head: a wide open mouth between two lips
        s.box("hd", (0, 4.2, -33), (14.5, 5.2, 6.4), h(l=-2))
        s.box("he", (0, 7.6, -36.6), (11.6, 1.9, 6.0), h(l=2))
        s.box("mw", (0, -.4, -33.6), (10.6, 4.4, 6.0), MAW)
        s.box("li", (0, -6.4, -35.8), (11.8, 1.5, 7.2), PALE)
        s.box("lj", (0, -5.4, -42.4), (11.4, 1.5, 1.0), EDGE)
        s.box("lk", (0, 5.0, -42.0), (11.0, 1.1, .9), EDGE)
        for x, d in SIDE:
            s.box("ck" + d, (13.6 * x, .2, -36.4), (2.7, 6.4, 6.4), h(l=-2.5))
            s.box("ew" + d, (16.6 * x, 2.8, -36.4), (.5, 2.9, 2.9), WHITE)
            s.box("ep" + d, (17.1 * x, 2.8, -36.4), (.35, 1.7, 1.7), PUPIL)
            # horn fins, curling in
            a = V3(12.4 * x, 3.6, -41.0)
            for i, (up, inw, L, w) in enumerate(((10, 0, 7.0, 3.7), (48, .1, 6.6, 3.4), (84, .45, 6.0, 3.0), (128, 1.0, 5.4, 2.6))):
                t = math.radians(up)
                dr = nrm((-inw * .8 * x + (.28 * x if i < 2 else 0), sin(t), -cos(t)))
                b = a + dr * L
                s.beam(f"hn{d}{i}", a, b, w, w * .62, BLUE if i < 3 else EDGE, over=.8, roll=0)
                a = b
        for x, d in SIDE:                                                # hip fins
            r = rot(y=-34 * x, z=-12 * x)
            s.box("hf" + d, V3(11 * x, .4, 45) + r @ V3(2.5 * x, 0, 4), (4.4, 1.1, 7.0), h(l=.4), r)


# ---------------------------------------------------------------------------------------------------- wings
def lead(u):
    return -22 + 20 * u ** 1.25 + 9 * max(0, u - .62)


def trail(u):
    return 30 - 14 * u ** .9 - 12 * max(0, u - .55)


def wing(x):
    def draw(s, P):
        root = T(P, (19.5 * x, .8, 0))
        add = P["wr"] if x > 0 else P["wl"]
        base = P["R"]
        angs = (5 + add * .55, 13 + add * .9 + P["tip"] * .4, 40 + add * .8 + P["tip"], 58 + add * .7 + P["tip"] * 1.3)
        W = (6, 4, 3, 2)
        w = 4.35
        a, j = root, 0
        total = sum(W)
        for g, (n, an) in enumerate(zip(W, angs)):
            q = base @ rot(z=an * x)
            for i in range(n):
                u = (j + .5) / total
                z0, z1 = lead(u) + 1.4 * ((j * 7) % 3 - 1) * .5, trail(u) + 1.6 * ((j * 5) % 3 - 1)
                th = 3.6 * (1 - u) ** 1.1 + .85
                c = a + q @ V3(w * (i + .5) * x, 0, (z0 + z1) / 2)
                torn = P["p2"] and x > 0 and j >= total - 5
                if torn:
                    t = j - (total - 5)
                    z1 = z0 + (z1 - z0) * (.74, .46, .52, .22, .12)[t]
                    if t == 4:
                        j += 1
                        continue
                    c = a + q @ V3(w * (i + .5) * x, 0, (z0 + z1) / 2)
                    for m in range(3):
                        L = (3.6, 2.2, 4.4, 1.6)[(m + t) % 4]
                        s.box(f"rg{j}{m}", a + q @ V3(w * (i + .2 + .3 * m) * x, -.3 * m, z1 + L), (.8, .45, L), BLOOD if m % 2 else PALE, q @ rot(x=9 * (m - 1), y=8 * (t - 1)))
                s.box(f"w{j}", c, (w / 2 + .3, th, (z1 - z0) / 2), s.held(two(-th * .1), q, c), q)
                s.box(f"l{j}", a + q @ V3(w * (i + .5) * x, 0, z0 - .5), (w / 2 + .15, th * .72 + .2, .9), EDGE, q)
                if g < 1 and i < 5:                                      # thicker towards the body
                    s.box(f"v{j}", c + q @ V3(0, th + .1, -2.0), (w / 2 + .1, .9, (z1 - z0) / 2 - 6 - i), s.held(two(-9), q, c), q)
                j += 1
            a = a + q @ V3(w * n * x, 0, 0)
    return draw


# ---------------------------------------------------------------------------------------------------- what it carries
def rail(s, n, a, yaw, L, posts, tilt=0, broken=False):
    """A length of balustrade: foot rail, posts, hand rail."""
    q = rot(y=yaw, z=tilt)
    s.box(n + "b", a + q @ V3(0, .7, 0), (1.3, .7, L), RAILC, q)
    s.box(n + "t", a + q @ V3(0, 7.2, 0), (1.6, .8, L * (.72 if broken else 1)), RAILC, q)
    for i in range(posts):
        z = (i - (posts - 1) / 2) * 2 * L / posts
        h = 2.6 if not broken or i < posts - 1 else 1.4
        s.box(f"{n}p{i}", a + q @ V3(0, 1.3 + h, z), (.65, h, .65), RAILC, q)
        s.box(f"{n}q{i}", a + q @ V3(0, 1.3 + h * .9, z), (.95, .7, .95), RAILC, q)


def roof(s, P):
    with s.turn(P["R"], O3, P["O"]):
        tl = lambda c, r=E3: s.held(tiles, r, c)  # noqa: E731
        for i, (x, y, z, w, l) in enumerate(((-7.6, 10.4, -10, 4.6, 7.4), (8.0, 10.4, -14, 4.2, 5.6), (7.2, 10.4, 5, 5.0, 6.6), (-4.4, 9.2, 19, 3.6, 7.2), (3.6, 9.2, 25, 3.2, 4.8))):
            r = rot(y=(-1) ** i * 3)
            s.box(f"ti{i}", (x, y, z), (w, .55, l), tl((x, y, z), r), r)
            s.box(f"tj{i}", (x + .8, y + .5, z - 1.4), (w * .72, .4, l * .62), tl((x, y, z), r), r)
        rail(s, "r0", V3(-13.4, 9.0, -17), 14, 9.5, 6, 8)
        rail(s, "r1", V3(13.4, 9.0, -17), -14, 9.5, 6, -8)
        rail(s, "r2", V3(-14.0, 8.6, 5), -17, 8.5, 5, 13, True)
        rail(s, "r3", V3(13.6, 8.6, 7), 11, 7.4, 4, -10, True)
        for i, (x, y, z, a, b, L) in enumerate(((18.6, 7.2, 20, 60, 6, 5.4), (20.4, 8.2, 18, -24, 9, 4.2), (-19.0, 7.2, 16, 24, 0, 3.6), (-21.6, 7.4, 21, 96, 8, 2.8), (-17.6, 7.6, -4, 70, 5, 3.2))):
            s.box(f"db{i}", (x, y, z), (1.2, .9, L), RAILC, rot(y=a, x=b))


def back(s, P):
    """What the spire is stuck in: a part of its own, so that it can come off. Before that only a brick inside the body."""
    with s.turn(P["R"], O3, P["O"]):
        if P["p2"]:
            spire(s)
        else:
            s.box("in", (0, 4.0, 4.0), (1.5, .8, 1.5), BRICK0)


def spire(s):
    q = rot(x=-13, z=-9)
    o = V3(1.0, 8.6, 4.0)
    b = lambda n, c, h, m=None, r=E3: s.box(n, o + q @ V3(*c), h, s.held(m or brick, q @ r, o + q @ V3(*c)), q @ r)  # noqa: E731
    b("s0", (0, 1.0, 0), (6.6, 2.4, 6.6))
    for x in (-1, 1):
        for z in (-1, 1):
            b(f"s1{x}{z}", (4.6 * x, 7.6, 4.6 * z), (1.6, 4.6, 1.6))
    b("s2", (0, 13.2, 0), (7.0, 1.4, 7.0))
    b("s3", (0, 15.2, 0), (5.8, 1.0, 5.8))
    b("s4", (.2, 19.6, 0), (4.6, 3.6, 4.6))
    b("s5", (.5, 25.4, .2), (3.5, 2.8, 3.5))
    b("s6", (.9, 30.4, .4), (2.4, 2.6, 2.4))
    b("s7", (1.4, 35.2, .6), (1.4, 2.6, 1.4), None, rot(z=-6))
    b("s8", (2.0, 41.0, .8), (.55, 3.8, .55), RAILC, rot(z=-10))
    b("s9", (-3.4, 23.6, -2.6), (1.2, 1.4, 1.2), None, rot(z=20))
    b("sa", (5.6, 17.0, 3.6), (1.4, .9, 1.4), None, rot(z=-24))
    for i in range(10):
        a = 2 * pi * i / 10 + .3
        r = 9.4 + 1.8 * (i % 3)
        k = 1.0 + .45 * ((i * 7) % 4)
        s.box(f"rb{i}", o + V3(r * cos(a), .5 + .3 * (i % 2), r * sin(a)), (k, k * .75, k), BRICK0, rot(x=31 * i, y=47 * i, z=17 * i))


# ---------------------------------------------------------------------------------------------------- tail
def tail(s, P):
    k = P["k"]
    a = T(P, (0, 1.4, 50))
    bend_ = {"": -4, "a": -8, "b": 1, "atk_wind": 6, "atk": -6, "atk_in": 0, "cast": 10, "low": 0, "rise": 9}[k]
    side = {"atk_wind": 6, "atk": -8, "a": 1.5, "b": -1.5}.get(k, 0)
    d0 = P["R"] @ V3(0, 0, 1)
    pitch, yaw = math.degrees(math.asin(np.clip(d0[1], -1, 1))), math.degrees(math.atan2(d0[0], d0[2]))
    n = 10
    for i in range(n):
        pitch += bend_ if i < 6 else -bend_ * .8 + 5
        yaw += side
        t, y = math.radians(pitch), math.radians(yaw)
        d = V3(cos(t) * sin(y), sin(t), cos(t) * cos(y))
        L = 9.4
        b = a + d * L
        if b[1] < 2.2:                                                   # it lies on the ground rather than in it
            b = V3(b[0], 2.2, b[2])
            pitch = max(pitch, 0)
        w = 3.5 * (1 - i / (n + 1.2)) ** 1.1 + .45
        s.beam(f"t{i}", a, b, w, w * .85, BLUE, over=.7)
        if i < 6:
            s.box(f"u{i}", (a + b) / 2 - V3(0, w * .85, 0), (w * .62, .35, L * .46), PALE, look(nrm(b - a)))
        a = b
    fl = lambda c0, c1: (lambda p, m: ramp(np.clip(.25 + .8 * noise(p, .8, 158), 0, .999), [hx(c0), hx(c1), hx("ffffff")]))  # noqa: E731
    sway = {"a": 10, "b": -10}.get(k, 0)
    for i, (y, w, h) in enumerate(((.6, 2.3, 1.7), (3.0, 1.9, 1.7), (5.4, 1.35, 1.6), (7.7, .8, 1.3))):
        s.box(f"f{i}", a + rot(z=sway) @ V3(.3 * (-1) ** i, y, .3), (w, h, w), fl("a8e6e0", "e2fbf6"), rot(y=22 * i, z=sway), glow=15)
    for i, (x, y, z) in enumerate(((1.6, 10.6, .4), (-1.2, 12.6, -.5))):
        s.box(f"g{i}", a + V3(x, y, z), (.5, .5, .5), fl("8fd8cf", "c9f3ec"), glow=15)


PARTS = {f"{ID}_{n}_rm": d for n, d in (("trunk", trunk), ("roof", roof), ("spire", back), ("wingr", wing(1)), ("wingl", wing(-1)), ("tail", tail))}

if __name__ == "__main__":
    make(ID, F, SCALE, PARTS, FRAMES, pose, texel=.7)
