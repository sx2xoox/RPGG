#!/usr/bin/env python3
"""The owl that gathers sounds (docs/modules/mob_remake.md §11.4).

    python3 tools/pack/art/mob_soundowl.py && python3 tools/pack/art/mob_finish.py soundowl

Concept: docs/concepts/region/04_soundowl_*.webp. 4.0 blocks sitting, 2.6 wide, 2.8 deep, wings 9.0 across. It has no eyes:
rows of small feathers lie where they would be. The ear tufts are trumpets. Every sound maker it took hangs at its ankles.
Second look: the right trumpet is broken off and there are three times as many bells.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import bend, make, mottle, nrm
from mob_round import SIDE, V3, flat, hx, look, noise, rot

sin, cos, pi = math.sin, math.cos, math.pi
ID, F, SCALE = "soundowl", "13_region_bosses.yml", 1.0
SWING = ["atk_wind", "atk_in"]
ONE = ["", "a", "b", "atk", "cast", *SWING, "fly", "flap", "dive"]
FRAMES = [*ONE, *("p2" + ("_" + x if x else "") for x in ONE)]

INKC = hx("24211f")
SNOW = mottle(["bdb8ab", "d6d2c7", "e6e3da", "f2f0ea"], seed=60, f=.8, top=.12)
DOWN = mottle(["a9a496", "c4bfb2", "d8d4c9"], seed=61, f=.7, top=.1)
FACEC = mottle(["cfcabd", "e2dfd5", "f0eee7"], seed=62, f=.9, top=.08)
RIM = mottle(["6b6058", "82766c", "968a7f"], seed=63, f=.9)
HORN = mottle(["8a6d43", "ab8a58", "c9a974"], seed=64, f=.7, top=.16)
FOOT = mottle(["9c8159", "b99d72", "d2b88d"], seed=65, f=.7, top=.16)
CLAW = mottle(["332c26", "4a4139", "635748"], seed=66, f=.7, top=.2)
BRASS = mottle(["7a5a1c", "a37d2c", "c9a044", "e2c06a"], seed=67, f=.8, top=.2)
CUFF = mottle(["6d451f", "8d5f2d", "a97a40"], seed=68, f=.7, top=.1)
REED, HOLE = mottle(["6b3f22", "87552f", "9d6a3e"], seed=69, f=.7), flat("22140c")
TIN, CHAINC = mottle(["777d84", "969ca2", "b5babd"], seed=70, f=.7, top=.2), mottle(["3a3c41", "505259"], seed=71, f=.7)


def _hash(a, b, s=0):
    h = np.sin(np.floor(a) * 127.1 + np.floor(b) * 311.7 + s * 74.7) * 43758.5453
    return h - np.floor(h)


def barred(base, rows, gap=3.6, share=.55, seed=0, wide=2.4, thick=1.1):
    """Dark dashes in rows across the feathers; ``rows`` = where (along y) they are allowed."""
    def f(p, n):
        out = base(p, n)
        y = p[:, 1] + 1.0 * (_hash(p[:, 0] / wide, p[:, 0] * 0, seed) - .5) * 2
        r = np.floor(y / gap)
        on = ((y / gap - r) * gap < thick) & (_hash((p[:, 0] + p[:, 2] + 40) / wide, r, seed + 1) < share) & (p[:, 1] > rows[0]) & (p[:, 1] < rows[1])
        return np.where(on[:, None], INKC * (.9 + .5 * noise(p, .8, seed))[:, None], out)
    return f


def flecked(base, share=.16, seed=3):
    def f(p, n):
        out = base(p, n)
        on = _hash(p[:, 0] / 1.7, p[:, 1] / 1.2, seed) < share
        return np.where(on[:, None], INKC, out)
    return f


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    lean = {"atk_wind": 12, "atk_in": 24, "atk": 34, "cast": -8, "fly": -56, "flap": -50, "dive": 26}.get(k, 0)       # + = leans back
    O = {"atk_wind": V3(0, 1, 2), "atk_in": V3(0, 6, 0), "atk": V3(0, 9, -3), "cast": V3(0, -1, 0), "fly": V3(0, 14, 0), "flap": V3(0, 19, 0), "dive": V3(0, 12, 0)}.get(k, V3(0, .8 * abs(st), 0))
    return dict(p2=p2, k=k, st=st, R=rot(x=lean, z=5 * st), O=O, air=k in ("fly", "flap", "dive", "atk", "atk_in"))


PIV = V3(0, 18, 3)


def T(P, q):
    return P["O"] + PIV + P["R"] @ (V3(*q) - PIV)


# ---------------------------------------------------------------------------------------------------- body and tail
BELLY = barred(SNOW, (15.5, 31.5), 3.4, .5, 5)


def trunk(s, P):
    with s.turn(P["R"], PIV, P["O"]):
        paint = s.held(BELLY, np.eye(3), (0, 0, 0))
        s.box("b0", (0, 28.0, .4), (14.6, 11.6, 11.6), SNOW, rot(x=9))
        s.box("b1", (0, 22.4, 2.6), (13.2, 6.6, 11.4), SNOW, rot(x=14))
        s.box("b2", (0, 34.6, -.4), (13.0, 6.2, 11.0), SNOW, rot(x=4))
        s.box("bf", (0, 26.2, -10.9), (12.6, 10.6, 1.6), paint, rot(x=5))
        s.box("bg", (0, 24.2, -12.2), (9.6, 9.4, 1.2), paint, rot(x=4))
        s.box("bh", (0, 17.6, -9.0), (9.6, 2.8, 2.0), SNOW, rot(x=24))
        s.box("vent", (0, 15.8, 3.0), (10.6, 2.0, 8.6), DOWN, rot(x=8))
        for x, k in SIDE:
            s.box("bs" + k, (13.4 * x, 27.0, -5.4), (1.7, 10.4, 5.4), paint, rot(x=6, z=-2 * x))
        # bib: scalloped rows of feathers
        for r, (y, z, m, w) in enumerate(((35.6, -12.2, 5, 2.7), (32.0, -13.0, 4, 2.7), (28.6, -13.4, 3, 2.7))):
            for i in range(m):
                u = i - (m - 1) / 2
                s.box(f"bib{r}{i}", (u * w * 1.92, y - .6 * (1 if abs(u) < 1 else 0) + .5 * abs(u), z + .25 * abs(u)), (w * .95, 2.4, .6), SNOW, rot(x=9, z=-3 * u))
        s.box("back", (0, 27.0, 11.2), (9.4, 11.6, 1.6), s.held(barred(SNOW, (15, 38), 4.2, .42, 97, 2.2, 1.2), np.eye(3), (0, 0, 0)), rot(x=15))
        s.box("bac2", (0, 32.0, 10.6), (6.6, 6.0, 1.8), DOWN, rot(x=11))
        # tail: overlapping steps, barred
        open_ = 1 if P["air"] else 0
        up = {"fly": 46, "flap": 40}.get(P["k"], 8 if P["air"] else 0)
        with s.turn(rot(x=up), (0, 17, 12)):
            for i, u in enumerate((-2, 2, -1, 1, 0)):
                r = rot(x=-52 + 1.4 * abs(u)) @ rot(z=(5 + 7 * open_) * u)
                a = V3(1.6 * u, 17.2 - .3 * abs(u), 11.0 - .5 * abs(u))
                b = a + r @ V3(0, -9.8 + .9 * abs(u), 0)
                s.box(f"ta{i}", b, (2.5, 10.2 - .8 * abs(u), .55), s.held(barred(SNOW, (-10, 4), 3.8, .72, 9 + i, 1.8, 1.2), r, b), r)


# ---------------------------------------------------------------------------------------------------- head
def rimmed(p, n):
    """Face disc: feathers, a brown-grey rim and the V that runs down to the beak."""
    x, y = np.abs(p[:, 0]), p[:, 1]
    j = noise(p, .9, 72) - .5
    r = ((x / 11.4) ** 3.4 + (np.abs(y - .2) / 8.5) ** 3.4) ** (1 / 3.4)
    v = (np.abs(y - (3.0 + .62 * x)) < .75) & (x < 6.5)
    out = FACEC(p, n)
    out = np.where((v | (r > .925 + .02 * j))[:, None], RIM(p, n), out)
    return np.where((np.abs(y - (.4 + .75 * x) - 3.8) < .6) [:, None] & (x < 3)[:, None], SNOW(p, n), out)


def head(s, P):
    k = P["k"]
    lvl = {"fly": 38, "flap": 34, "dive": -30, "atk": -34, "atk_in": -24, "atk_wind": -10, "cast": 2}.get(k, 0)
    q = P["R"] @ rot(x=lvl, y={"cast": 24}.get(k, 5 * P["st"]), z={"cast": 17}.get(k, -4 * P["st"]))
    with s.turn(q, (0, 0, 0), T(P, (0, 38.5, 0))):
        s.box("h0", (0, 8.6, -.4), (12.0, 8.0, 10.6), SNOW)
        s.box("h1", (0, 8.0, .6), (13.2, 5.8, 9.2), SNOW)
        s.box("h2", (0, 16.8, -.6), (9.6, 1.3, 8.6), SNOW)
        s.box("h3", (0, 8.0, 10.2), (9.4, 6.4, 1.2), DOWN)
        s.box("h4", (0, 1.2, -1.0), (11.4, 2.2, 10.4), DOWN)
        f = s.held(rimmed, np.eye(3), (0, 7.8, 0))
        s.box("f0", (0, 7.8, -11.2), (11.4, 6.6, 1.0), f)
        s.box("f1", (0, 7.8, -11.4), (9.4, 8.4, 1.0), f)
        s.box("f2", (0, 7.6, -12.2), (7.6, 5.8, .7), s.held(FACEC, np.eye(3), (0, 0, 0)))
        for x, e in SIDE:
            s.box("bro" + e, (4.4 * x, 13.0, -12.3), (4.6, .85, .7), RIM, rot(z=26 * x))
            s.box("br2" + e, (4.2 * x, 11.4, -12.7), (4.2, .9, .8), SNOW, rot(z=26 * x))
            # no eyes: four rows of small feathers lie over the place
            for r in range(4):
                for i in range(3 if r % 2 else 2):
                    u = i - (1 if r % 2 else .5)
                    s.box(f"ef{e}{r}{i}", (x * (5.3 + u * 2.5), 10.4 - 1.75 * r, -12.9 - .16 * (3 - r)), (1.35, 1.35, .45), FACEC if (r + i) % 2 else SNOW, rot(x=12, z=-x * (6 * u + 4)))
            s.box("wk" + e, (2.5 * x, 5.4, -13.2), (1.0, 2.6, .8), SNOW, rot(z=-12 * x))
        s.box("bk0", (0, 8.4, -14.0), (1.75, 1.9, 1.7), HORN, rot(x=-14))
        s.box("bk1", (0, 5.7, -14.6), (1.35, 1.9, 1.3), HORN, rot(x=8))
        s.box("bk2", (0, 3.5, -14.2), (.8, 1.3, .8), HORN, rot(x=22))
        for x, e in SIDE:
            s.box("nz" + e, (1.0 * x, 8.8, -15.7), (.4, .4, .3), HOLE)
            trumpet(s, e, x, P)


def trumpet(s, e, x, P):
    """Ear tuft: overlapping rings of feathers that widen into a horn; the horn's mouth looks out and forward."""
    k = P["k"]
    a = V3(7.0 * x, 14.0, .5)
    lift = {"cast": 16, "atk": -14, "dive": -26, "fly": -16, "flap": -12}.get(k, 0)
    d = nrm((x, math.tan(math.radians(27 + lift)), {"dive": .7, "fly": .5, "flap": .5, "cast": -.35}.get(k, -.05)))
    q = look(d)
    broken = P["p2"] and x > 0
    rings = ((1.5, 3.3, 3.2), (4.4, 3.0, 3.2), (7.2, 2.9, 3.0), (9.8, 3.1, 3.2), (12.2, 3.6, 3.7), (14.2, 4.3, 4.4), (15.9, 5.1, 5.2))
    for i, (z, w, h) in enumerate(rings[:4] if broken else rings):
        s.box(f"tr{e}{i}", a + d * z, (w, h, 1.7), SNOW if i % 2 else DOWN, q)
        if i < 5:
            s.box(f"ts{e}{i}", a + d * z + q @ V3(0, .3, .7), (w + .4, h + .3, .8), SNOW, q)
    if broken:
        for i, (u, v, L) in enumerate(((-1.8, 1.4, 2.2), (.4, 2.0, 1.2), (1.8, -.4, 2.6), (-.6, -1.8, 1.6), (0, .2, .8))):
            s.box(f"tb{i}", a + d * (11.6 + L * .5) + q @ V3(u, v, 0), (.75, .75, L), DOWN if i % 2 else SNOW, q)
        return
    m = a + d * 17.4
    for i, (u, v, w, h) in enumerate(((0, 4.9, 5.6, .8), (0, -4.9, 5.6, .8), (4.9, 0, .8, 4.2), (-4.9, 0, .8, 4.2))):
        s.box(f"tm{e}{i}", m + q @ V3(u, v, 0), (w, h, 1.0), SNOW, q)
    s.box("tn" + e, a + d * 16.8, (4.2, 4.2, .4), mottle(["6d675d", "857e73"], seed=73, f=.6), q)


# ---------------------------------------------------------------------------------------------------- wings
def frame3(u, c):
    """x = chord (front to back), y = along the feather, z = its upper side."""
    u = nrm(u)
    c = V3(*c)
    c = nrm(c - u * (c @ u))
    return np.stack([c, u, np.cross(c, u)], 1)


def wing(x):
    def draw(s, P):
        k = P["k"]
        S = T(P, (14.6 * x, 37.0, -2.0))
        B = P["R"]
        w = lambda *v: B @ V3(v[0] * x, v[1], v[2])  # noqa: E731
        fold = k in ("", "a", "b", "cast")
        if fold:
            lift = 7 if k == "cast" else 0
            t = rot(z=lift * x)
            dn, bk = t @ w(-.04, -.86, .52), t @ w(0, .5, .86)
            fa = fb = fp = frame3(dn, bk)
            cover = fa
            out = nrm(t @ w(1, 0, 0))
            A = S + bk * 3.0 + out * 1.0
            pa, pb = A, S + dn * 9.0 + bk * 3.6 - out * .2
            prim = [(S + dn * (17.0 + .7 * i) + bk * (6.4 - 2.2 * i) - out * (1.0 + .35 * i), nrm(dn + bk * (.10 - .05 * i))) for i in range(6)]
            sec = [(S + dn * (12.0 + .9 * i) + bk * (9.4 - 2.4 * i) - out * (.6 + .22 * i), nrm(dn + bk * .05)) for i in range(5)]
            up = out
        else:
            r, dih, sweep = {"fly": (0, 8, .10), "flap": (0, -26, .16), "dive": (0, 38, .75), "atk": (0, 44, .35), "atk_in": (0, 36, .45), "atk_wind": (0, 20, .6)}[k]
            back = nrm(V3(0, .15, 1)) if k in ("fly", "flap") else nrm(B @ V3(0, -.75, .65))
            upw = V3(0, 1, 0) if k in ("fly", "flap") else nrm(B @ V3(0, .65, .75))
            ang = math.radians(dih)
            ua = nrm(V3(x, 0, 0) * cos(ang) + upw * sin(ang) + back * sweep * .3)
            ub = nrm(V3(x, 0, 0) * cos(ang * .55) + upw * sin(ang * .55) + back * sweep)
            fa, fb = frame3(ua, back), frame3(ub, back)
            pa = S + back * 4.0
            pb = S + ua * 17.0 + back * 4.6
            tip = pb + ub * 16.0
            fan = {"dive": 11, "atk_wind": 13}.get(k, 15)
            prim = []
            for i in range(6):
                th = math.radians(6 + fan * i)
                prim.append((tip - ub * (1.2 * i) + back * (-3.2 + 1.1 * i), nrm(ub * cos(th) + back * sin(th) - upw * .05 * i)))
            sec = [(pa + ua * (3.0 + 6.6 * i) + back * 3.0, nrm(back + ua * .10)) if i < 3 else (pb + ub * (3.0 + 6.6 * (i - 3)) + back * 2.6, nrm(back + ub * .16)) for i in range(5)]
            up = None
        up1 = lambda f: f[:, 2] * (1 if up is None and f[:, 2][1] >= 0 or up is not None and f[:, 2] @ up > 0 else -1)  # noqa: E731
        na, nb = up1(fa), up1(fb)
        # arm: two stepped plates of coverts; hand plate; then the long feathers
        for i, (L, C, o, off) in enumerate(((10.4, 7.6, 0, 0), (9.4, 6.0, .9, -.6), (7.8, 4.2, 1.7, -1.2))):
            c = pa + fa[:, 1] * (10.4 - 1.6 - i * .9) + na * o + fa[:, 0] * off
            s.box(f"ca{i}", c, (C, L, .9), s.held(flecked(SNOW, .05 + .035 * (2 - i), 74 + i), fa, pa), fa)
        for i, (L, C, o, off) in enumerate(((10.2, 6.8, -.2, .2), (8.6, 5.2, .7, -.5))):
            c = pb + fb[:, 1] * 8.6 + nb * o + fb[:, 0] * off
            s.box(f"cb{i}", c, (C, L, .8), s.held(barred(SNOW, (3, 21), 3.4, .5, 80 + i, 2.0, 1.1), fb, pb), fb)
        for i, (a, d) in enumerate(sec):
            f = frame3(d, V3(0, 1, 0) if abs(d[1]) < .5 and not fold else (B @ V3(0, .5, .86)))
            f = f if fold else frame3(d, ua if i < 3 else ub)
            L = 8.2 - .3 * i
            s.box(f"se{i}", a + f[:, 1] * L * .82, (3.5, L, .5), s.held(barred(SNOW, (2, 14), 3.6, .85, 84 + i, 3.0, 1.3), f, a), f)
        for i, (a, d) in enumerate(prim):
            f = frame3(d, B @ V3(0, .5, .86) if fold else back)
            L = (12.4, 12.8, 12.2, 11.2, 9.8, 8.4)[i] * (.80 if fold else 1)

            def tipd(p, n, q=barred(SNOW, (2, 26), 4.0, .9, 90 + i, 3.0, 1.5), L=L):
                return np.where((p[:, 1] > L * 1.72)[:, None], INKC * (1 + .6 * noise(p, .6, 5))[:, None], q(p, n))
            s.box(f"pr{i}", a + f[:, 1] * L * .92, (2.3, L, .5), s.held(tipd, f, a), f)
        s.box("sh", S + (B @ V3(-.6 * x, 0, 1.0)), (3.4, 4.2, 5.4), SNOW, B @ rot(z=(6 if fold else 18) * x))
    return draw


# ---------------------------------------------------------------------------------------------------- legs and what hangs from them
def legs(s, P):
    k, st = P["k"], P["st"]
    for x, d in SIDE:
        hp = T(P, (7.4 * x, 15.5, 1.5))
        lift = 3.4 if st * x < 0 else 0
        f, q = V3(7.6 * x, lift, -.5 - 5 * st * x), rot(y=-6 * x)
        if k in ("fly", "flap"):
            f, q = T(P, (6.6 * x, 6.5, 12.0)), P["R"] @ rot(x=-30)
        elif k in ("atk", "dive", "atk_in"):
            u = {"atk": 0, "dive": -3, "atk_in": -5}[k]
            f, q = T(P, (7.0 * x, 5.0 - u * .4, -13.0 - u)) + V3(0, -1.5 * x, 0), rot(x=52 if k != "atk_in" else 30, y=-5 * x)
        an = f + q @ V3(0, 7.2, 1.6)
        kn = hp * .45 + an * .55 + P["R"] @ V3(0, 0, -1.2)
        s.beam("th" + d, hp + V3(0, 1.0, 0), kn, 4.7, 4.9, SNOW, over=2.0)
        s.beam("tl" + d, kn, an, 3.3, 3.5, DOWN, over=1.4)
        s.beam("sk" + d, an, f + q @ V3(0, 2.4, 1.0), 2.3, 2.3, FOOT, over=.6)
        s.box("cu" + d, an + (f + q @ V3(0, 2.4, 1.0) - an) * .28, (2.95, 1.0, 2.95), CUFF, q)
        grip = {"atk": 26, "dive": -20, "atk_in": -26, "fly": 34, "flap": 34}.get(k, 0)
        s.box("fp" + d, f + q @ V3(0, 1.9, .4), (3.0, 1.9, 3.0), FOOT, q)
        for i, (yaw, L) in enumerate(((-24, 5.6), (0, 6.4), (24, 5.6), (180, 4.2))):
            r = q @ rot(y=yaw * (1 if yaw == 180 else -1)) @ rot(x=-grip * .5)
            a = f + q @ V3(0, 1.6, 0) + r @ V3(0, 0, -2.2)
            s.box(f"to{d}{i}", a + r @ V3(0, 0, -L * .5), (1.45, 1.35, L * .5), FOOT, r)
            r2 = r @ rot(x=-grip * .6 - 6)
            b = a + r @ V3(0, .3, -L)
            s.box(f"kn{d}{i}", b + r2 @ V3(0, .3, -.6), (1.6, 1.6, 1.2), FOOT, r2)
            r3 = r2 @ rot(x=-34)
            s.box(f"cl{d}{i}", b + r2 @ V3(0, .1, -1.8) + r3 @ V3(0, 0, -1.4), (.85, .95, 1.7), CLAW, r3)
        cu = an + (f + q @ V3(0, 2.4, 1.0) - an) * .28
        sw = 9 * st * x
        if P["p2"]:
            for i in range(5):
                a = -100 + 52 * i + 10 * x
                r = rot(y=a)
                bell(s, f"be{d}{i}", cu + r @ V3(0, -.4 - .9 * (i % 2), -4.2), rot(y=a) @ rot(x=22 + sw, z=9 * (-1) ** i), 1.0 - .12 * (i % 2))
        elif x > 0:
            bell(s, "be" + d, cu + V3(4.6 * x, -.2, .4), rot(z=16 + sw), 1.25)
        if x < 0:                                                        # his left ankle: a broken flute, a soldier's tag
            r = rot(z=-12 + sw, x=-9)
            c = cu + V3(3.6 * x, -1.6, -.8)
            s.box("fl", c, (.95, 4.0, .95), REED, r)
            for i in range(4):
                s.box(f"flh{i}", c + r @ V3(-.35, 2.4 - 1.5 * i, -.9), (.4, .4, .25), HOLE, r)
            s.box("flb", c + r @ V3(.4, -4.4, 0), (.4, .8, .6), REED, r)
            t0 = T(P, (13.0 * x, 14.0, 4.0)) if not P["air"] else cu + V3(3.6 * x, 1.0, 3.0)
            pts = [t0 + V3(sw * .05 * j, -1.7 * j, .35 * j) for j in range(5)]
            s.chain("tg", pts, CHAINC, .42)
            s.box("tag", pts[-1] + V3(0, -2.2, .2), (1.3, 1.9, .3), TIN, rot(z=-8 + sw, y=20))
            s.box("tag2", pts[-1] + V3(0, -.9, .2), (.45, .4, .4), CHAINC, rot(z=-8 + sw, y=20))


def bell(s, n, c, q, k):
    s.box(n + "a", c + q @ (V3(0, .7, 0) * k), (.45 * k, .7 * k, .45 * k), CHAINC, q)
    s.box(n + "b", c + q @ (V3(0, -.6, 0) * k), (1.3 * k, .9 * k, 1.3 * k), BRASS, q)
    s.box(n + "c", c + q @ (V3(0, -1.9, 0) * k), (1.75 * k, 1.0 * k, 1.75 * k), BRASS, q)
    s.box(n + "d", c + q @ (V3(0, -3.0, 0) * k), (2.2 * k, .42 * k, 2.2 * k), BRASS, q)
    s.box(n + "e", c + q @ (V3(0, -3.6, 0) * k), (.6 * k, .5 * k, .6 * k), HOLE, q)


PARTS = {f"{ID}_{n}_rm": d for n, d in (("trunk", trunk), ("head", head), ("legs", legs), ("wingr", wing(1)), ("wingl", wing(-1)))}

if __name__ == "__main__":
    make(ID, F, SCALE, PARTS, FRAMES, pose, texel=1.0)
