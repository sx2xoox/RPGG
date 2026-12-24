#!/usr/bin/env python3
"""The Hem of the Veil and its two halves (docs/modules/mob_remake.md §10.21).

    python3 tools/pack/art/mob_veil.py && python3 tools/pack/art/mob_finish.py rift_veil_fold

Concept: docs/concepts/bosses/20_veil_hem_*.webp at 3.5 times a player: a flat robe with nobody in it and a slit onto the
night sea. Phase 2: the mast of a drowned ship has come through. rift_veil_fold_half / _other are the halves torn apart.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import make, mottle
from mob_round import SIDE, V3, flat, hx, noise, ramp, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID, F, SCALE = "rift_veil_fold", "12_rift_guardians.yml", 1.75
SWING = ["atk_wind", "atk_in"]
ONE = ["", "a", "b", "atk", "cast", *SWING]
FRAMES = [*ONE, *("p2" + ("_" + x if x else "") for x in ONE)]

EDGE = mottle(["b8cdd6", "d4e6ea", "f0fafa"], seed=160, f=.8, top=.1)
COWL = mottle(["75787e", "8f9296", "a8aaac"], seed=161, f=.5, top=.3)
COWLD = mottle(["55585f", "6a6d74", "7f8288"], seed=162, f=.5, top=.2)
MAST = mottle(["3b2814", "56391c", "704c27", "5a5a2c"], seed=163, f=.35, top=.14)
MASTD = mottle(["2c1c0e", "432b14", "5a3b1d"], seed=164, f=.4, top=.1)
ROPE = mottle(["7a6440", "9a8156", "b89c6c"], seed=165, f=.9, top=.16)
HEIGHTS = [hx(c) for c in ("14142e", "272a55", "3f4c78", "5c6d97", "7f88a4", "8c8f9c", "a0a2a4")]
STEPS = (0, 10, 26, 44, 62, 80, 112)


def robe(seed=0.0, lift=0.0, k=1.0):
    """Grey at the shoulder, sea-blue below, ink at the hem, in long folds."""
    def paint(p, n):
        y = p[:, 1] - lift + 7 * (noise(p * [1, .12, 1], .55, 3 + seed) - .5)
        c = np.stack([np.interp(y, STEPS, [h[i] for h in HEIGHTS]) for i in range(3)], 1)
        fold = noise(p * [1, .07, 1], .75, 9 + seed)
        return c * (k * (.80 + .42 * fold) + .06 * n[1])[:, None]
    return paint


def void(p, n):
    """The sea outside, at night: navy going deeper upward, and stars on it."""
    c = ramp(.62 - p[:, 1] / 150 + .35 * (noise(p * [.5, 1.6, .5], .5, 5) - .5), [hx("060818"), hx("0b1030"), hx("121c50"), hx("1d3174")])
    h = np.sin(np.floor(p * 1.02 + 200) @ V3(12.9898, 78.233, 37.719)) * 43758.5453
    h = h - np.floor(h)
    c = np.where((h > .972)[:, None], hx("7f9ae0"), c)
    return np.where((h > .990)[:, None], hx("eaf2ff"), c)


CLOTH, SLEEVE = robe(), robe(4, 16)
ROWS = (110, 97, 84, 71, 58, 45, 32, 19, 8)


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    return dict(p2=p2, k=k, st=st, half=0, R=rot(x={"atk_wind": 10, "atk": -22, "atk_in": -8, "cast": 6}.get(k, 0), y={"atk_wind": 16, "atk": -18}.get(k, 0), z=2 * st),
                dy={"atk": -7, "atk_wind": 3, "cast": 5, "atk_in": -2}.get(k, 0))


def sway(P, x, y):
    """How far the cloth at (x, y) has blown out of its plane."""
    d = (1 - y / 112) ** 1.6
    t = {"": 0, "a": 1, "b": -1, "cast": .4, "atk_wind": -1.6, "atk_in": 1.2, "atk": 2.2}[P["k"]]
    return V3(1.6 * t * d + 1.2 * sin(y * .09 + x * .3) * d, 0, (7.5 * t * sin(x * .13 + 1.0) + 5 * sin(x * .42 + t * 1.3) + (13 if P["k"] == "atk" else 0)) * d)


def slit(P, y):
    """Half the width of the tear at height y."""
    if P["p2"] and not P["half"]:
        return max(0.0, 24 * ((102 - y) / 102)) if y < 102 else 0.0
    if y > 94 or y < 30:
        return 0.0
    w = (94 - y) / 30 if y > 64 else (y - 30) / 34
    return (6.4 + {"cast": 4, "atk_wind": 2}.get(P["k"], 0)) * w * (1 + .16 * sin(y * .7))


def outer(P, y):
    return 17.2 + 5.2 * (1 - y / 110) ** 1.2 + ((14 * (1 - y / 110) ** 1.3) if P["p2"] and not P["half"] else 0) + (6 * (1 - y / 110) if P["k"] == "atk" else 0)


def T(P, v):
    v = V3(*v) + V3(0, P["dy"] * min(1, max(0, v[1]) / 60), 0)
    c = V3(0, 60, 0)
    top = min(1, max(0, (v[1] - 6) / 60))                        # the hem stays, the shoulders move
    out = c + P["R"] @ (v - c)
    v = v * (1 - top) + out * top
    return v + V3(-11.5 * P["half"], 0, 0) if P["half"] else v


def sides(P):
    return [(x, d) for x, d in SIDE if not P["half"] or x == P["half"]]


def cloth(s, P):
    n = 5
    for x, d in sides(P):
        for r in range(len(ROWS) - 1):
            y0, y1 = ROWS[r], ROWS[r + 1]
            i0, i1, o0, o1 = slit(P, y0), slit(P, y1), outer(P, y0), outer(P, y1)
            for i in range(n):
                u = (i + .5) / n
                a, b = x * (i0 + (o0 - i0) * u), x * (i1 + (o1 - i1) * u)
                w = max((o0 - i0), (o1 - i1)) / n / 2 + .45
                z = .9 * ((i + 1) % 2)
                s.beam(f"c{d}{r}{i}", T(P, V3(a, y0, z) + sway(P, a, y0)), T(P, V3(b, y1, z) + sway(P, b, y1)), w, 4.2 + .5 * (i % 2), CLOTH, over=.9)
        for i in range(9):                                       # the hem, in rags
            u = (i + .5) / 9
            i1, o1 = slit(P, 10), outer(P, 6)
            a = x * (i1 + (o1 + 1 - i1) * u)
            L = 5.5 + 3.4 * ((i * 5) % 4) / 3
            p = V3(a, 10, 0) + sway(P, a, 10)
            e = V3(a * 1.02, 10 - L, 0) + sway(P, a, 10 - L)
            s.beam(f"h{d}{i}", T(P, p), T(P, e), 1.35, 3.6 - .5 * (i % 3), CLOTH, over=.3)
            for z in (-3.8, 3.8):
                s.beam(f"i{d}{i}{z}", T(P, p + V3(.9, 8, z)), T(P, e + V3(.9, 2.4 - (i % 3), z * 1.15)), .95, .5, CLOTH, over=.3)
        ys = [94, 86, 78, 71, 64, 56, 48, 39, 30] if not (P["p2"] and not P["half"]) else [100, 90, 80, 70, 60, 50, 40, 30, 20]
        if P["half"]:
            ys = [96, 86, 75, 64, 52, 40, 28, 16]
        for i in range(8 if not P["half"] else 7):
            a, b = (V3(x * slit(P, y), y, 0) + sway(P, x * slit(P, y), y) for y in ys[i:i + 2])
            a, b = T(P, a), T(P, b)
            v = a - b
            L = np.linalg.norm(v)
            r = rot(z=math.degrees(math.asin(-v[0] / L))) @ rot(x=math.degrees(math.atan2(v[2], v[1])))
            s.box(f"e{d}{i}", (a + b) / 2, (.75, L / 2 + .5, 5.9), EDGE, r, 5)
        if P["half"]:
            for i in range(7):                                   # night still clings to the torn side
                y = 92 - 11 * i
                s.box(f"n{i}", T(P, V3(x * -.9, y, 0) + sway(P, 0, y)), (1.7 + 1.1 * ((i * 3) % 4) / 3, 6.0, 2.4), void, P["R"], 4)


def night(s, P):
    """What there is behind the slit."""
    if P["half"]:
        return
    ys = (94, 84, 74, 64, 54, 44, 34) if not P["p2"] else (98, 85, 72, 59, 46, 33, 20)
    for i in range(6):
        y0, y1 = ys[i], ys[i + 1]
        w = max(slit(P, y0), slit(P, y1), 1.0) + 1.0
        m = (y0 + y1) / 2
        s.box(f"v{i}", T(P, V3(0, m, 0) + sway(P, 0, m)), (w, (y0 - y1) / 2 + .8, 2.6), void, P["R"], 4)
    if P["p2"]:
        s.box("v6", T(P, V3(0, 14, 0) + sway(P, 0, 14)), (22, 7, 2.6), void, None, 4)


def cowl(s, P):
    for x, d in sides(P):
        for j in range(5):                                       # swags, one over another
            rx, ry = 17.6 - 1.5 * j, 17.0 - 3.6 * j
            m = 6
            for z in (-1, 1):
                pts = []
                for i in range(m + 1):
                    a = rad(90 * i / m)
                    gap = 1.5 if P["p2"] and not P["half"] else 0
                    pts.append(V3(x * max(rx * cos(a) + .001, gap), 110.5 - ry * sin(a) * (1 if z < 0 else .72), z * (5.0 + .55 * j + 1.4 * sin(a))))
                for i in range(m):
                    s.beam(f"w{d}{j}{i}{z}", T(P, pts[i]), T(P, pts[i + 1]), 1.0, 1.75, COWL if j % 2 == 0 else COWLD, over=.6)
        s.box("ws" + d, T(P, (15.0 * x, 109.4, 0)), (5.0, 1.8, 5.2), COWL, P["R"] @ rot(z=-6 * x))
        s.box("wt" + d, T(P, (8.4 * x, 111.4, 0)), (3.6, 1.8, 6.0), COWLD, P["R"])
        s.box("wu" + d, T(P, (5.0 * x, 108.6, 2.0)), (5.0, 1.6, 3.4), COWLD, P["R"])


def sleeve(s, P, x, d, a, e, h):
    """Shoulder, elbow and hem; flat, hanging open, with nothing in it."""
    for i in range(3):
        o = V3((i - 1) * 3.2, 0, 0)
        g = V3((i - 1) * 3.9, 0, 0)
        s.beam(f"u{d}{i}", a + o, e + g, 2.1, 4.0 - .4 * (i % 2), SLEEVE, over=1.4)
        s.beam(f"f{d}{i}", e + g, h + g * 1.12, 2.3, 4.7 - .4 * (i % 2), SLEEVE, over=1.0)
    v = (h - e) / np.linalg.norm(h - e)
    for i in range(7):
        g = V3((i - 3) * 1.85, 0, 0)
        L = 6 + 3 * ((i * 3 + (x > 0)) % 4)
        s.beam(f"r{d}{i}", h + g - v, h + g * 1.1 + v * L, 1.0, 3.8 - .6 * (i % 2), SLEEVE, over=.2)


def blade(s, P, x, d, h, t):
    """In anger the cloth winds itself into a point."""
    v = (t - h) / np.linalg.norm(t - h)
    L = np.linalg.norm(t - h)
    for i, (w, b0, b1) in enumerate(((3.0, 0, .34), (2.3, .3, .60), (1.6, .56, .82), (.9, .78, 1.0))):
        s.beam(f"b{d}{i}", h + v * L * b0, h + v * L * b1, w, w * .7, COWL, over=.3)


def arms(s, P):
    k, st = P["k"], P["st"]
    w = 5 if P["p2"] and not P["half"] else 0
    for x, d in sides(P):
        a = T(P, (21.5 * x, 106, 0))
        b = None
        if k == "cast":
            e, h, b = T(P, (37 * x, 80, -5)), T(P, (43 * x, 96, -9)), T(P, (50 * x, 138, -12))
        elif k == "atk_wind":
            e, h, b = T(P, (36 * x, 84, 6)), T(P, (40 * x, 103, 8)), T(P, (43 * x, 140, 10))
        elif k == "atk_in":
            e, h, b = T(P, (33 * x, 88, -12)), T(P, (28 * x, 90, -28)), T(P, (20 * x, 92, -56))
        elif k == "atk":
            e, h, b = T(P, (30 * x, 82, -14)), T(P, (20 * x, 66, -28)), T(P, (8 * x, 44, -54))
        else:
            s1 = 2.5 * st * x
            e, h = T(P, ((25.5 + w) * x, 80, -1 + s1)), T(P, ((29 + 1.8 * w) * x, 54, -2 + 2.4 * s1))
        sleeve(s, P, x, d, a, e, h)
        if b is not None:
            blade(s, P, x, d, h, b)
        else:
            for i in range(4):
                s.box(f"b{d}{i}", h, (.3, .3, .3), COWL)


def wreck(s, P):
    """The mast that has come through, with its yards and its rigging."""
    if not P["p2"]:
        return
    t = {"atk": -10, "atk_in": -6, "atk_wind": 8, "cast": 3}.get(P["k"], 0)
    a, b = T(P, (4, 70, 8)), T(P, (12, 38, -46 + t))
    v = (b - a) / np.linalg.norm(b - a)
    s.beam("ma", a, b, 4.2, 4.2, MAST, over=0, roll=20)
    for i in range(6):
        q = rot(z=60 * i)
        s.beam(f"mb{i}", b - v * 2 + q @ V3(2.6, 0, 0), b + v * (3 + 2.4 * (i % 3)) + q @ V3(2.8, 0, 0), 1.3, 1.3, MASTD if i % 2 else MAST, over=.2)
    for j, (u, L) in enumerate(((.40, 19), (.74, 26))):
        c = a + (b - a) * u
        p, q = c + V3(.80, .56, -.05) * L, c + V3(-.80, -.56, .05) * L
        s.beam(f"ya{j}", p, q, 2.0, 2.0, MASTD, over=0)
        for i in range(4):
            e = p if i < 2 else q
            w = (e - c) / L
            s.beam(f"ys{j}{i}", e - w, e + w * (2 + i % 2 * 1.6) + V3(0, 1.2 * (-1) ** i, 0), .85, .85, MAST, over=.1)
        for i, z in enumerate((-2.6, 0, 2.6)):
            s.box(f"ro{j}{i}", c + v * z, (4.9, 4.9, .9), ROPE, rot(y=math.degrees(math.atan2(v[0], v[2])), x=-math.degrees(math.asin(v[1]))) @ rot(z=20))
        for i, u2 in enumerate((.55, .85)):
            for m, e in enumerate((p, q)):
                g = c + (e - c) * u2
                s.beam(f"rh{j}{i}{m}", g, g + V3(.6 * (-1) ** i, -9 - 3 * ((i + m + j) % 3), 0), .5, .5, ROPE)
    ends = [a + (b - a) * u + V3(.80, .56, -.05) * L * f for u, L, f in ((.40, 19, .9), (.74, 26, .9), (.40, 19, -.9), (.74, 26, -.9))]
    for j, (p, q, dip) in enumerate(((ends[0], ends[1], 9), (ends[2], ends[3], 12), (ends[1], ends[3], 26))):
        n = 11
        pts = [p + (q - p) * i / n + V3(0, -dip * 4 * (i / n) * (1 - i / n), 0) for i in range(n + 1)]
        for i in range(n):
            s.beam(f"rg{j}{i}", pts[i], pts[i + 1], .6, .6, ROPE, over=.3)


def half(x, part):
    return lambda s, P: part(s, {**P, "half": x, "p2": False})


if __name__ == "__main__":
    n = lambda y: f"{ID}_{y}_rm"  # noqa: E731
    make(ID, F, SCALE, {n("cloth"): cloth, n("night"): night, n("cowl"): cowl, n("arms"): arms, n("wreck"): wreck}, FRAMES, pose, texel=.7)
    for x, i in ((1, "half"), (-1, "other")):
        make(f"{ID}_{i}", F, SCALE, {n(i + "_cloth"): half(x, cloth), n(i + "_cowl"): half(x, cowl), n(i + "_arms"): half(x, arms)}, ONE, pose, ())
