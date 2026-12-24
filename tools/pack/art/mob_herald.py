#!/usr/bin/env python3
"""The Herald of Silence, a belfry that got up and walked (docs/modules/mob_remake.md §10.9).

    python3 tools/pack/art/mob_herald.py && python3 tools/pack/art/mob_finish.py herald

Concept: docs/concepts/bosses/08_herald_*.webp. Cast pose: both arms folded over the bell. Phase 2: split from the spire down.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import IRON, make, mottle
from mob_round import SIDE, V3, flat, hx, look, noise, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID = "herald_of_silence"
SCALE = 4.2
SWING = ["atk_wind", "atk_in"]
FRAMES = ["", "a", "b", "atk", "cast", *SWING, "p2", "p2_a", "p2_b", "p2_atk", "p2_cast", *("p2_" + x for x in SWING)]


def masonry(cols, seed, course=4.4, length=9.5, moss=0.0):
    """Laid stone: courses in bond, each block its own grey, mortar in the joints, a worn light upper edge."""
    cols = [hx(c) for c in cols]
    mort, green = cols[0] * .84, hx("55645d")

    def f(p, n):
        side = np.abs(n[1]) < .72
        u = np.where(np.abs(n[0]) > np.abs(n[2]), p[:, 2], p[:, 0]) if side else p[:, 0]
        v = p[:, 1] if side else p[:, 2]
        row = np.floor(v / course)
        a = u / length + .5 * (row % 2) + .13 * np.sin(row * 2.3)
        h = np.sin(np.floor(a) * 12.99 + row * 78.23 + seed) * 43758.5
        t = .30 + .42 * (h - np.floor(h)) + .26 * (noise(p, .5, seed) - .5) + .12 * n[1]
        i = np.clip(t, 0, .999) * (len(cols) - 1)
        lo = i.astype(int)
        c = np.array(cols)[lo] * (1 - (i - lo))[:, None] + np.array(cols)[lo + 1] * (i - lo)[:, None]
        fv, fu = v / course - row, a - np.floor(a)
        c = np.where((fv > .80)[:, None], c * 1.10, c)
        joint = (fv < .20) | (fu < .09)
        c = np.where(joint[:, None], c * .35 + mort * .65, c)
        if moss:
            m = noise(p, .16, seed + 5) > 1 - moss
            c = np.where((m & ~joint)[:, None], c * .55 + green * .45, c)
        return np.clip(c, 0, 1 if c.max() <= 1.5 else 255)
    return f


STONE = masonry(["55585a", "6e7272", "848887", "9b9e9b"], 11, 5.6, 11.5, moss=.24)
DARKS = masonry(["3f4246", "525659", "666a6c"], 12, 5.6, 11.5)
ROOF = masonry(["1d1f24", "2a2c32", "383a41", "474950"], 13, 3.6, 7.0)
ROUGH = mottle(["4c5553", "5f6a67", "737d79", "868e8a"], seed=14, f=.22, top=.12)
BRONZE = mottle(["6e3d1c", "96572a", "bb743a", "d99a57"], seed=15, f=.2, top=.16)
WOOD = mottle(["3a2614", "54381d", "6f4b28"], seed=16, f=.35)
VOID, EYE, EYE2 = flat("050608"), flat("bdfff4"), flat("5fc9c4")
nrm = lambda v: V3(*v) / np.linalg.norm(V3(*v))  # noqa: E731


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    lean = {"atk_wind": -6, "atk_in": 5, "atk": 15, "cast": 3}.get(k, 0)
    return dict(p2=p2, k=k, st=st, R=rot(x=-lean, z=2.2 * st), O=V3(1.5 * st, 48 + 1.4 * abs(st) - 4 * (k == "atk"), -6 if k == "atk" else 0))


def turned(s, P):
    return s.turn(P["R"], (0, 0, 0), P["O"] - P["R"] @ V3(0, 48, 0))


def T(P, q):
    return P["O"] + P["R"] @ (V3(*q) - V3(0, 48, 0))


def block(s, name, c, h, paint=STONE, r=np.eye(3)):
    s.box(name, c, h, s.held(paint, r, c) if paint is not ROUGH else paint, r)


# ---------------------------------------------------------------------------------------------------- legs
def legs(s, P):
    k, st = P["k"], P["st"]
    for x, sd in SIDE:
        fz = -11 * st * x + (-9 * x if k in ("atk", "atk_in") else 0)
        up = 5.0 if st * x < 0 else 0
        f = V3(16.8 * x, up, fz + P["O"][2] * .3)
        hip = T(P, (12.0 * x, 49, 0))
        kn = V3(16.4 * x, 33 + up, f[2] * .8 - 2)
        block(s, "ft" + sd, f + V3(0, 2.2, -1), (13.4, 2.2, 14.0))
        block(s, "ft2" + sd, f + V3(0, 6.4, 0), (11.2, 2.2, 11.4))
        q = look(kn - f - V3(0, 8, 0)) @ rot(x=90)
        m = (kn + f + V3(0, 8, 0)) / 2
        L = np.linalg.norm(kn - f - V3(0, 8, 0)) / 2 + 1
        block(s, "sh" + sd, m, (7.2, L, 7.2), STONE, q)
        for i in range(4):                          # buttresses stepping up the shin
            r = q @ rot(y=90 * i)
            block(s, f"bu{sd}{i}", m + r @ V3(0, -L * .22, 7.6), (4.0, L * .78, 2.4), DARKS if i % 2 else STONE, r)
            s.box(f"bc{sd}{i}", m + r @ V3(0, L * .58, 7.4), (4.4, .9, 2.7), ROUGH, r)
        block(s, "kn" + sd, kn, (8.4, 3.2, 8.2), ROUGH, q)
        q2 = look(hip - kn) @ rot(x=90)
        block(s, "th" + sd, (hip + kn) / 2, (7.0, np.linalg.norm(hip - kn) / 2 + 2, 7.4), ROUGH, q2)


# ---------------------------------------------------------------------------------------------------- the open belfry
def halves(s, P, ang, at=(0, 60, 0), gap=1.6):
    """Phase 2 draws a thing twice, each half leaning away from the crack."""
    if not P["p2"]:
        return [(0, None)]
    return [(x, s.turn(rot(z=-ang * x), (0, 0, 0), V3(gap * x, 0, 0) + V3(*at) - rot(z=-ang * x) @ V3(*at))) for x in (1, -1)]


class _Same:
    def __enter__(self): pass
    def __exit__(self, *a): pass


def belfry(s, P):
    with turned(s, P):
        for hx_, ctx in halves(s, P, 3.2, (0, 56, 0), 1.2):
            with ctx or _Same():
                only = (lambda x: True) if hx_ == 0 else (lambda x, h=hx_: x * h > 0)
                n = {0: "", 1: "R", -1: "L"}[hx_]
                w = lambda full: (full, 0) if hx_ == 0 else (full / 2, full / 2 * hx_)  # noqa: E731
                for i, (y, h, a) in enumerate(((50.6, 3.6, 24.0), (56.4, 2.4, 22.6))):
                    hw, cx = w(a)
                    block(s, f"sl{i}{n}", (cx, y, 0), (hw, h, a), STONE)
                hw, cx = w(17.4)
                block(s, "fl" + n, (cx, 59.4, 0), (hw, .8, 17.4), DARKS)
                for x, sd in SIDE:
                    if not only(x):
                        continue
                    for z, zd in SIDE:
                        block(s, f"po{sd}{zd}", (16.6 * x, 85, 16.6 * z), (5.0, 27, 5.0), STONE)
                        s.box(f"pi{sd}{zd}", (11.2 * x, 78, 16.0 * z), (.9, 19, 3.6), ROUGH)      # inner jamb
                        s.box(f"pj{sd}{zd}", (16.0 * x, 78, 11.2 * z), (3.6, 19, .9), ROUGH)
                    for z, zd in SIDE:                       # pointed arch: two leaning voussoirs a side
                        for j, (ax, ay, L, t) in enumerate(((9.6, 96.6, 4.6, 24), (5.2, 103.6, 5.0, 44))):
                            block(s, f"ar{sd}{zd}{j}", (ax * x, ay, 17.6 * z), (2.4, L, 4.2), ROUGH, rot(z=t * x))
                            block(s, f"as{sd}{zd}{j}", (17.6 * x, ay, ax * z), (4.2, L, 2.4), ROUGH, rot(x=-t * z))
                        block(s, f"sp{sd}{zd}", (10.6 * x, 107.5, 17.0 * z), (5.0, 4.6, 4.4), STONE)
                        block(s, f"sq{sd}{zd}", (17.0 * x, 107.5, 10.6 * z), (4.4, 4.6, 5.0), STONE)
                        block(s, f"sr{sd}{zd}", (11.4 * x, 101.6, 18.0 * z), (2.4, 4.2, 3.2), STONE)
                        block(s, f"ss{sd}{zd}", (18.0 * x, 101.6, 11.4 * z), (3.2, 4.2, 2.4), STONE)
                hw, cx = w(22.4)
                block(s, "top" + n, (cx, 111.4, 0), (hw, 2.6, 21.6), STONE)
                hw, cx = w(17.2)
                block(s, "st" + n, (cx, 115.4, 0), (hw, 2.0, 17.2), STONE)
        if P["p2"]:
            s.box("dark", (0, 82, 6), (9.5, 24, 7), VOID)
            for i in range(11):                      # broken courses along the crack
                y = 48 + 6.3 * i
                if 60 < y < 104:
                    continue
                for x, sd in SIDE:
                    block(s, f"ck{sd}{i}", ((2.4 + 1.3 * sin(i * 2.7 + x)) * x, y, -21.6 + .3 * (i % 2)), (2.0, 2.0, 1.8), DARKS, rot(z=14 * sin(i * 3.1) * x))


def bell(s, P):
    k = P["k"]
    sway = {"atk": 14, "atk_wind": -10, "atk_in": -3, "a": 9, "b": -9}.get(k, 0)
    side = 8 * P["st"] + (13 if P["p2"] else 0)
    with turned(s, P):
        s.box("beam", (0, 92.8, 0), (13.5, 1.7, 2.0), WOOD)
        s.box("beamz", (0, 93.4, 0), (1.8, 1.4, 13.5), WOOD)
        with s.turn(rot(x=sway, z=side), (0, 0, 0), V3(0, 93, 0)):
            for x, sd in SIDE:
                s.box("yk" + sd, (3.4 * x, -1.8, 0), (1.0, 3.6, 2.5), IRON)
            s.box("yo", (0, -5.0, 0), (5.0, 1.0, 2.0), IRON)
            s.drum16("cr", (0, -7.0, 0), 4.4, 1.6, BRONZE)
            for i, (y, r, h) in enumerate(((-9.4, 6.4, 1.6), (-13.4, 7.0, 3.2), (-18.4, 7.7, 2.6), (-21.6, 8.7, 1.4), (-23.8, 10.2, 1.2))):
                s.drum16(f"b{i}", (0, y, 0), r, h, BRONZE)
            s.drum16("rib", (0, -16.2, 0), 7.9, .5, BRONZE)
            s.drum16("in", (0, -25.1, 0), 8.6, .2, VOID)
            s.box("cl", (0, -25.0, 0), (.8, 2.2, .8), IRON)                    # the clapper's stump
        if P["p2"]:                              # stones it no longer holds on to
            tw = {"a": 9, "b": -9, "atk": 26, "atk_in": 14, "atk_wind": -12, "cast": 18}.get(k, 0)
            for i in range(16):
                a = rad(360 / 16 * i * 5 + tw)
                r = 44 + 13 * abs(sin(i * 1.9))
                e = 1.9 + 4.2 * abs(sin(i * 2.7 + 1)) ** 1.5
                q = rot(23 * i, 41 * i + tw, 17 * i)
                block(s, f"fs{i}", (r * cos(a), 52 + 72 * ((i * 7) % 16) / 15 + 1.5 * sin(tw / 9 + i), r * sin(a)), (e, e * .9, e), STONE if i % 3 else ROUGH, q)


# ---------------------------------------------------------------------------------------------------- lantern storey and spire
def spire(s, P):
    k = P["k"]
    with turned(s, P):
        for hx_, ctx in halves(s, P, 8.0, (0, 112, 0), 2.4):
            with ctx or _Same():
                n = {0: "", 1: "R", -1: "L"}[hx_]
                w = lambda full: (full, 0) if hx_ == 0 else (full / 2, full / 2 * hx_)  # noqa: E731
                hw, cx = w(13.6)
                block(s, "ba" + n, (cx, 120, 0), (hw, 3.2, 13.6), STONE)
                block(s, "ti" + n, (cx, 143, 0), (hw, 3.4, 13.6), STONE)
                hw, cx = w(12.2)
                s.box("co" + n, (cx, 131, 0), (hw - .6, 9, 11.6), VOID)
                for x, sd in SIDE:
                    if hx_ and x != hx_:
                        continue
                    for z, zd in SIDE:
                        block(s, f"cp{sd}{zd}", (9.6 * x, 131.2, 9.6 * z), (4.1, 8.8, 4.1), STONE)
                        s.box(f"ja{sd}{zd}", (5.4 * x, 130, 13.4 * z), (.9, 8.6, .9), ROUGH)
                        s.box(f"jb{sd}{zd}", (13.4 * x, 130, 5.4 * z), (.9, 8.6, .9), ROUGH)
                        s.box(f"li{sd}{zd}", (4.4 * x, 138.9, 13.2 * z), (1.8, 1.4, 1.0), ROUGH, rot(z=-18 * x))
                        s.box(f"lj{sd}{zd}", (13.2 * x, 138.9, 4.4 * z), (1.0, 1.4, 1.8), ROUGH, rot(x=18 * z))
                        s.box(f"se{sd}{zd}", (3.4 * x, 122.6, 13.8 * z), (3.0, .8, 1.2), ROUGH)
                    s.box(f"sf{sd}", (13.8 * x, 122.6, 0), (1.2, .8, 6.2), ROUGH)
                for i in range(11):
                    a, y = 18.6 - 1.62 * i, 147.6 + 2.72 * i
                    if i == 0:
                        a, y = 18.8, 147.2
                    hw, cx = w(a)
                    block(s, f"rf{i}{n}", (cx, y, 0), (hw, 1.5, a), ROOF)
                hw, cx = w(2.2)
                block(s, "fi" + n, (cx, 178, 0), (hw, 4.2, 2.2), DARKS)
                hw, cx = w(2.8)
                block(s, "fj" + n, (cx, 183, 0), (hw, 1.1, 2.8), DARKS)
        if not P["p2"]:
            g = {"atk": 1.35, "atk_wind": 1.2, "cast": .7}.get(k, 1)
            s.box("ey2", (0, 130.4, -11.9), (2.5 * g, 2.5 * g, .35), EYE2, glow=11)
            s.box("ey", (0, 130.4, -12.4), (1.5 * g, 1.5 * g, .4), EYE, glow=15)
        else:
            s.box("ey2", (0, 124.5, -8.0), (1.0, 7.5, .5), EYE2, rot(z=6), glow=10)
            for i in range(8):
                y = 118 + 3.6 * i
                for x, sd in SIDE:
                    if (i + (x > 0)) % 2:
                        block(s, f"rg{sd}{i}", ((1.6 + .27 * (y - 112) * .55 + 1.2 * abs(sin(i * 2.1))) * x, y, -12.8), (1.7, 1.6, 1.8), DARKS, rot(z=11 * sin(i * 4) * x))


# ---------------------------------------------------------------------------------------------------- rampart arms
def arm(x):
    def draw(s, P):
        k, st = P["k"], P["st"]
        sh = T(P, (31.0 * x, 101.5, 0))
        el, ha, open_ = {
            "atk_wind": (T(P, (33 * x, 140, 4)), T(P, (11 * x, 174, -4)), 0),
            "atk_in": (T(P, (35 * x, 122, -22)), T(P, (11 * x, 138, -50)), 0),
            "atk": (T(P, (33 * x, 78, -34)), V3(10.5 * x, 13, -72), 0),
            "cast": (T(P, (34 * x, 76, -26)), T(P, (3 * x, 77 + 11 * x, -36)), 0),
        }.get(k, (T(P, (34.5 * x, 68, 3 + 5 * st * x)), T(P, (37.5 * x, 29, -3 + 13 * st * x)), 0))
        if P["p2"] and k in ("", "a", "b"):
            el, ha, open_ = T(P, (43 * x, 72, -3 + 6 * st * x)), T(P, (61 * x, 36, -13 + 10 * st * x)), 1
        q = P["R"] @ rot(z=-6 * x)
        block(s, "sho", sh, (8.8, 8.8, 8.8), ROUGH, q)
        for n, a, b, w in (("up", sh, el, 7.0), ("fo", el, ha, 7.4)):
            r = look(b - a) @ rot(x=90)
            m, L = (a + b) / 2, np.linalg.norm(b - a) / 2
            block(s, n, m, (w, L - 1.0, w), STONE, r)
            s.box(n + "c", m + r @ V3(0, -L + 1.0, 0), (w - 1.2, 1.2, w - 1.2), DARKS, r)
            for u in (-1, 1):                       # merlons: the arm was a stretch of town wall
                s.box(f"{n}m{u}", m + r @ V3(0, L * .45 * u, w + .8), (w * .8, L * .20, 1.2), ROUGH, r)
        d = nrm(ha - el)
        r = look(d, 0) @ rot(x=90)
        z = r @ V3(0, 0, 1)
        c = ha + d * 8
        block(s, "ha", c, (8.6, 7.0, 8.6), ROUGH, r)
        for i in range(4):
            f = r @ rot(x=(38 if open_ else 88)) if True else r
            o = c + r @ V3(-6.3 + 4.2 * i, -7.0 * (-1 if d @ (r @ V3(0, 1, 0)) > 0 else 1), -4.5)
            dd = nrm(d + (r @ V3(0, 0, -1)) * (.25 if open_ else 1.6))
            s.beam(f"fi{i}", o, o + dd * (8.5 if open_ else 6.0), 1.8, 2.2, ROUGH, over=.8)
        t = c + r @ V3(-8.8 * x, 0, -3)
        s.beam("th", t, t + nrm(d * .8 + r @ V3(-x * .7, 0, -.6)) * 8, 2.2, 2.4, ROUGH, over=.8)
    return draw


if __name__ == "__main__":
    n = lambda x: f"{ID}_{x}_rm"  # noqa: E731
    make(ID, "08_world_bosses.yml", SCALE, {n("legs"): legs, n("belfry"): belfry, n("bell"): bell, n("spire"): spire, n("armr"): arm(1), n("arml"): arm(-1)}, FRAMES, pose, texel=.62)
