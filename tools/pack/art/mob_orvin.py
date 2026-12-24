#!/usr/bin/env python3
"""Orvin, the soundless knight king, frozen into one body with his warhorse (docs/modules/mob_remake.md §10.4).

    python3 tools/pack/art/mob_orvin.py && python3 tools/pack/art/mob_finish.py silent_king_orvin

Concept: docs/concepts/bosses/04_orvin_*.webp. Phase 2: the helm is gone, the armour empty; dead knights reach out of the horse.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import local, make, mottle
from mob_round import SIDE, V3, flat, hx, look, noise, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID = "silent_king_orvin"
SCALE = 2.9
SWING = ["atk_wind", "atk_in"]
FRAMES = ["", "a", "b", "atk", "cast", *SWING, "p2", "p2_a", "p2_b", "p2_atk", "p2_cast", *("p2_" + x for x in SWING)]

ICE = mottle(["9dbccb", "c2dbe4", "e2f0f3", "fbffff"], seed=63, f=.3, top=.14)
ICED = mottle(["7296ad", "93b4c6", "b9d3de"], seed=64, f=.35)


# the game shades sides to .6-.8: the steel is painted lighter than the concept so that it lands on it
STEEL = mottle(["3a3e4f", "4d5165", "62667c", "7d8297"], seed=61, f=.26, top=.16)
STEELD = mottle(["1f222f", "2c3042", "3d4257"], seed=62, f=.3)
CLOTH = mottle(["262d42", "38435f", "4e5b7a"], seed=65, f=.35)
LEATH = mottle(["2a2020", "3b2c2a", "4f3c37"], seed=66, f=.4)
BONE = mottle(["8c8676", "b4ad9a", "d2ccb9"], seed=67, f=.35)
DARK, BLUE = flat("05060c"), flat("2f55e8")
nrm = lambda v: v / np.linalg.norm(v)  # noqa: E731


def rimed(base, seed, lo, hi, up=True):
    """Ice creeping over steel from the top (or hem) of a plate; lo..hi in the plate's own y."""
    def f(p, n):
        t = (p[:, 1] - lo) / (hi - lo)
        t = t if up else 1 - t
        j = noise(p, .55, seed) * .9 - .45
        c = base(p, n)
        return np.where((t + j > .60)[:, None], ICE(p, n), np.where((t + j > .47)[:, None], ICED(p, n), c))
    return f


def plate(s, name, c, h, r=np.eye(3), up=True, base=STEEL, seed=70):
    c = V3(*c)
    s.box(name, c, h, s.held(rimed(base, seed, -h[1], h[1], up), r, c), r)


def fringe(s, name, a, b, n, L, m=ICE, seed=0, w=.9):
    """Icicles / torn hem hanging from the line a-b."""
    a, b = V3(*a), V3(*b)
    for i in range(n):
        l = L * (.55 + .45 * abs(sin(i * 2.3 + seed)))
        p = a + (b - a) * ((i + .5) / n)
        s.box(f"{name}{i}", p + V3(0, -l / 2, 0), (w, l / 2 + .3, w * .8), m, rot(y=10 * i))


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    P = dict(p2=p2, k=k, st=st)
    pitch = {"atk_wind": 21, "atk_in": 6, "atk": -7, "cast": 13}.get(k, 0)      # + rears up
    P["R"] = rot(x=pitch) if pitch == 0 else rot(x=pitch)
    P["piv"] = V3(0, 40, 15)
    P["O"] = V3(0, 40 + {"atk_wind": 2, "atk": -3, "cast": 1}.get(k, .7 * abs(st)), 15 + {"atk": -9, "atk_in": -4, "atk_wind": 3}.get(k, 0))
    P["pitch"] = pitch
    P["lance"] = {"": V3(.10, .36, -1), "atk_wind": V3(.05, .05, -1), "atk_in": V3(-.10, -.05, -1), "atk": V3(-.16, -.16, -1), "cast": V3(.12, 1, -.25)}.get(k, V3(.10, .36, -1))
    P["hand"] = {"atk_wind": V3(17, 63, 8), "atk_in": V3(16, 61, -3), "atk": V3(13, 58, -13), "cast": V3(19, 74, -5)}.get(k, V3(17.5, 59, -5 + st))
    if p2 and k in ("", "a", "b"):
        P["lance"], P["hand"] = V3(.55, -.36, -.72), V3(21, 60, -2 + st)
    return P


def T(P, q):
    return P["O"] + P["R"] @ (V3(*q) - P["piv"])


def turned(s, P):
    return s.turn(P["R"], (0, 0, 0), P["O"] - P["R"] @ P["piv"])


# ---------------------------------------------------------------------------------------------------- the horse
def horse(s, P):
    with turned(s, P):
        s.box("barrel", (0, 40, 0), (8.0, 9.0, 20.0), STEELD)
        s.box("belly", (0, 31.5, 2), (5.6, 2.0, 13), LEATH)
        for i in range(4):
            s.box(f"rib{i}", (0, 39, -8 + 5.4 * i), (8.5, 8.4, .7), STEEL)
        # croup armour and its frozen skirts
        plate(s, "croup", (0, 48, 17), (10.6, 5.4, 7.8), seed=71)
        plate(s, "croup2", (0, 50.6, 19), (8.0, 4.4, 7.0), seed=72)
        s.box("ctrim", (0, 42.6, 17), (11.0, .7, 8.2), ICE)
        for x, k in SIDE:
            s.box("cl" + k, (10.2 * x, 37.5, 17), (.7, 5.2, 7.0), CLOTH, rot(z=2 * x))
            fringe(s, "ci" + k, (10.4 * x, 33, 10.4), (10.4 * x, 33, 23.6), 8, 7, ICE if x else ICE, seed=x)
            # breast plate wings
            q = rot(y=16 * x)
            plate(s, "bw" + k, (8.4 * x, 42, -17.5), (1.2, 5.6, 7.0), q @ rot(z=-5 * x), up=False, seed=73)
            s.box("bwt" + k, (8.8 * x, 48.0, -17.5), (1.4, .7, 7.4), ICE, q)
            fringe(s, "bi" + k, (8.6 * x, 36.6, -23), (9.6 * x, 36.6, -11.5), 6, 6, seed=2 + x)
        plate(s, "bf", (0, 42, -24.4), (7.6, 5.4, 1.2), up=False, seed=74)
        s.box("bft", (0, 47.6, -24.4), (8.2, .7, 1.5), ICE)
        fringe(s, "bfi", (-7, 36.8, -24.4), (7, 36.8, -24.4), 7, 7, seed=5)
        s.box("cloth", (0, 34, -20), (7.0, 4.5, 3.2), CLOTH)
        # tail of icicles
        for i, (dx, L, a) in enumerate(((-2.0, 9, 17), (0, 12, 13), (2.0, 10, 19), (-1.0, 11, 25), (1.2, 9, 8))):
            q = rot(x=-a + 3 * P["st"], z=dx * 2)
            s.box(f"tl{i}", V3(dx, 49, 25.5) + q @ V3(0, -L, 0), (1.25, L, 1.1), ICE if i % 2 else ICED, q)
        neck(s, P)
    hooves(s, P)
    if P["p2"]:
        dead(s, P)


def neck(s, P):
    down = {"atk_wind": -16, "atk_in": 0, "atk": 14, "cast": -12}.get(P["k"], 2 * P["st"])
    with s.turn(rot(x=-down), (0, 0, 0), V3(0, 49, -19)):
        s.beam("nk", (0, -2, 4), (0, 6, -15), 4.8, 7.4, STEELD, over=1)
        for i in range(4):          # crinet plates and the mane of icicles
            z, y = 1.5 - 5.0 * i, 6.0 + 1.9 * i
            plate(s, f"cr{i}", (0, y, z), (5.8 - .3 * i, 4.4, 2.4), rot(x=-20), seed=75 + i)
            s.box(f"crl{i}", (0, y - 2.6, z + 2.0), (6.0 - .3 * i, 2.0, .5), LEATH, rot(x=-20))
            for j, dx in enumerate((-1.1, 1.1)):
                L = 3.4 + 1.6 * abs(sin(i * 2 + j))
                s.box(f"mn{i}{j}", (dx, y + 5.0 + L / 2, z + 1.8 * j), (1.0, L / 2 + .8, 1.1), ICE, rot(x=28, z=-7 * dx))
        with s.turn(rot(x=-34), (0, 0, 0), V3(0, 8.0, -17.5)):     # y runs up the face, muzzle down
            s.box("hd", (0, -4.6, -1.6), (4.2, 7.0, 4.4), STEELD)
            s.box("mz", (0, -12.6, -1.4), (3.4, 4.4, 3.4), STEELD)
            s.box("ns", (0, -16.2, -2.6), (3.0, 1.0, 2.3), DARK)
            s.box("ch", (0, -4.4, -6.2), (3.4, 7.4, .8), ICE)       # chanfron
            s.box("ch2", (0, -12.6, -5.2), (2.5, 3.4, .8), ICE, rot(x=5))
            s.box("horn", (0, 4.2, -7.0), (1.0, 3.8, 1.0), ICE, rot(x=-24))
            for x, k in SIDE:
                s.box("er" + k, (3.0 * x, 4.4, .4), (1.0, 2.4, .9), STEEL, rot(z=-12 * x))
                s.box("sk" + k, (4.3 * x, -2.4, -3.2), (.35, 1.9, 1.7), DARK)
                s.box("ey" + k, (4.55 * x, -2.4, -3.4), (.3, .85, .95), BLUE, glow=12)
                s.box("br" + k, (4.4 * x, -9.0, -1.2), (.4, .6, 4.0), LEATH)
                s.box("ck" + k, (4.4 * x, -5.4, .8), (.5, 3.2, 2.0), STEEL)


def hooves(s, P):
    k = P["k"]
    for x, sd in SIDE:
        for f, fz in (("f", -17.5), ("h", 18.5)):
            hip = T(P, (6.4 * x, 35, fz))
            sw = P["st"] * x * (1 if f == "f" else -1)
            foot = V3(6.6 * x, 0, fz + 7.0 * sw + (P["O"][2] - 15))
            lift = 2.5 if sw < 0 else 0
            if k in ("atk_wind", "cast") and f == "f":
                foot = V3(6.8 * x, 21 if x > 0 else 14, fz - 15 - (3 if x > 0 else 0))
                lift = 0
            if k == "atk_in" and f == "f":
                foot = V3(6.8 * x, 7 if x > 0 else 3, fz - 16)
            if k == "atk":
                foot = V3(6.6 * x, 0, fz - (13 + 3 * x if f == "f" else 1))
            up = k in ("atk_wind", "cast") and f == "f"
            kn = (hip + foot) / 2 + V3(.8 * x, 3 if not up else 5, (-3.0 if f == "f" else 4.2) if not up else -5)
            ft = foot + V3(0, lift, 0)
            an = ft + V3(0, 7, .6) if not up else ft + nrm(kn - ft) * 7
            n = sd + f
            s.beam("th" + n, hip + V3(0, 3, 0), kn, 4.0, 4.6, CLOTH if f == "f" else STEELD, over=1)
            s.beam("ca" + n, kn, an, 2.9, 3.0, STEELD, over=1)
            q = look(an - kn)
            s.box("kn" + n, kn, (3.6, 3.7, 3.0), ICE, q)
            s.box("gr" + n, kn + (an - kn) * .55, (3.3, 3.4, 2.6), STEEL, q)
            s.box("gi" + n, kn + (an - kn) * .32, (3.45, 3.55, .8), ICED, q)
            s.box("st" + n, kn + (an - kn) * .8, (3.4, 3.5, .6), LEATH, q)
            r = np.eye(3) if not up else look(kn - ft) @ rot(x=90)
            s.box("fe" + n, ft + r @ V3(0, 5.2, .2), (4.1, 2.6, 4.2), ICE, r)
            s.box("ho" + n, ft + r @ V3(0, 1.6, -1.0), (4.0, 1.6, 4.8), STEEL, r)
            s.box("sh" + n, ft + r @ V3(0, .35, -1.0), (4.3, .4, 5.1), ICED, r)


def dead(s, P):
    """The household knights he rode home with: arms and swords out of the flanks."""
    with turned(s, P):
        w = 5 * P["st"] + {"atk": 16, "cast": -18, "atk_wind": -10}.get(P["k"], 0)
        for i, (x, y, z, ax, az, L) in enumerate(((1, 41, 9, 10, 62, 1), (1, 37, -7, -18, 78, 0), (-1, 42, 6, 14, 70, 1), (-1, 38, -9, -24, 60, 1), (-1, 36, 14, 34, 86, 0))):
            q = rot(z=-(90 - az) * x * -1) @ rot(x=0)
            d = nrm(V3(x * cos(rad(ax + w)), .12 + .1 * sin(i), -sin(rad(ax + w))))
            o = V3(8.4 * x, y, z)
            s.box(f"dw{i}", o, (1.0, 3.6, 3.6), DARK, rot(x=20 * i))
            s.beam(f"da{i}", o, o + d * 8, 1.7, 1.7, BONE)
            s.box(f"dc{i}", o + d * 5.5, (2.3, 2.3, 1.5), STEELD, look(d))
            h = o + d * 9.6
            s.box(f"dh{i}", h, (1.9, 2.1, 1.9), BONE, look(d))
            for j in range(3):
                s.box(f"df{i}{j}", h + look(d) @ V3(-1.3 + 1.3 * j, -.6, 2.6), (.5, .6, 1.3), BONE, look(d) @ rot(x=14 * j))
            if L:
                b = nrm(V3(x * .55, -.18 if i else .5, -1 if i % 2 else -.7))
                q = look(b)
                s.box(f"dg{i}", h, (.8, .8, 3.2), LEATH, q)
                s.box(f"dq{i}", h + b * 3.6, (3.6, .8, .7), STEEL, q)
                s.box(f"db{i}", h + b * 12, (1.6, .45, 8.0), ICE, q)
                s.box(f"dt{i}", h + b * 21, (.9, .4, 1.6), ICE, q)


# ---------------------------------------------------------------------------------------------------- the rider
def rider(s, P):
    with turned(s, P):
        s.box("sad", (0, 51, 2), (7.4, 1.6, 8.0), LEATH)
        s.box("hips", (0, 54.5, 2), (7.6, 3.4, 5.6), STEELD)
        s.box("gird", (0, 57.4, 2), (7.8, 1.2, 5.8), LEATH)
        for x, k in SIDE:               # legs frozen to the barrel, only the tassets and greaves show
            q = rot(x=24, z=-6 * x)
            for j in range(3):
                s.box(f"tas{k}{j}", V3(9.0 * x, 52 - 3.8 * j, -.5 - 1.8 * j), (1.6, 2.3, 4.4), STEEL if j % 2 else STEELD, q)
                s.box(f"tai{k}{j}", V3(9.0 * x, 52 - 3.8 * j, -.5 - 1.8 * j) + q @ V3(0, -2.2, 0), (1.75, .45, 4.55), ICED, q)
            plate(s, "knee" + k, (10.6 * x, 44.5, -8), (2.6, 2.8, 2.8), rot(x=-12), seed=80)
            s.box("shin" + k, (10.6 * x, 37.0, -6.5), (2.5, 5.4, 2.6), STEEL, rot(x=-12))
            s.box("ank" + k, (10.6 * x, 31.6, -6.4), (2.9, 1.2, 3.4), ICE)
            s.box("bt" + k, (10.6 * x, 29.8, -8), (2.4, 1.4, 4.2), STEELD)
            fringe(s, "bti" + k, (9.4 * x, 28.8, -10), (11.6 * x, 28.8, -5), 3, 5, seed=x)
        tw = rot(y={"atk_wind": -20, "atk_in": -4, "atk": 18}.get(P["k"], 0), x=-P["pitch"] * .55)
        with s.turn(tw, (0, 0, 0), V3(0, 57, 2)):
            s.box("wst", (0, 4, 0), (6.8, 4.0, 4.8), STEELD)
            plate(s, "cui", (0, 13, -.4), (9.6, 6.6, 6.0), up=True, seed=81)
            s.box("cuim", (0, 11.5, -6.4), (.9, 6.0, .7), ICED)
            for x, k in SIDE:
                s.box("cuf" + k, (4.6 * x, 14.4, -6.2), (3.9, 3.6, .8), STEEL, rot(y=-8 * x, z=-5 * x))
                s.box("fl" + k, (4.4 * x, 6.6, -5.2), (3.8, 1.5, .8), STEEL, rot(z=-16 * x))
                s.box("cl" + k, (6.8 * x, 18.4, -5.6), (1.9, 1.9, 1.0), STEELD)
                s.box("clr" + k, (6.8 * x, 18.4, -6.5), (1.0, 1.0, .4), ICE)
            s.box("cape", (0, 10, 6.4), (8.4, 9.0, .8), CLOTH, rot(x=-5))
            fringe(s, "capi", (-7.8, 1.6, 7.4), (7.8, 1.6, 7.4), 8, 6, CLOTH, seed=3, w=1.1)
            s.box("scarf", (0, 19.6, -.6), (6.4, 1.8, 5.8), CLOTH)
            s.box("scarf2", (0, 17.8, -5.8), (4.0, 1.4, 1.0), CLOTH)
            if not P["p2"]:
                helm(s, V3(0, 28.4, -.6))
            else:                    # empty collar
                s.box("gor", (0, 21.4, -.4), (4.8, 1.4, 4.6), STEEL, rot(y=45))
                s.box("gorv", (0, 22.4, -.4), (3.8, .7, 3.6), DARK, rot(y=45))
                for i in range(6):
                    a = rad(60 * i)
                    s.box(f"gs{i}", (4.6 * sin(a), 23.2, -.4 + 4.6 * cos(a)), (1.6, 1.2 + .8 * (i % 2), .6), CLOTH, rot(y=60 * i))
                s.box("cold", (0, 23.0, -.4), (1.2, .5, 1.2), BLUE, glow=12)


def helm(s, c):
    b = lambda n, p, h, m, q=np.eye(3), g=0: s.box("h" + n, c + V3(*p), h, m, q, g)  # noqa: E731
    b("bar", (0, 0, .3), (6.2, 7.2, 6.0), s.held(rimed(STEEL, 86, -14, 12), np.eye(3), c + V3(0, 0, .3)))
    b("top", (0, 7.4, .3), (5.4, .8, 5.2), ICE)
    b("rim", (0, -6.8, .1), (6.6, .9, 6.4), STEELD)
    b("bandv", (0, 1.4, -6.1), (1.0, 7.0, .6), ICED)
    b("bandh", (0, 4.0, -6.0), (6.3, .9, .5), STEELD)
    for x, k in SIDE:
        b("slit" + k, (3.2 * x, 1.6, -5.9), (2.1, .75, .4), DARK)
        b("eye" + k, (3.0 * x, 1.6, -6.15), (1.2, .4, .3), BLUE, g=13)
        for j in range(2):
            b(f"vent{k}{j}", ((2.0 + 2.0 * j) * x, -3.0, -5.95), (.45, 2.0, .4), DARK)
        # the ears: ice grown thick, and up into horns
        b("ear" + k, (7.6 * x, .4, .4), (2.0, 5.4, 3.6), ICE)
        b("ear2" + k, (8.6 * x, -1.6, .4), (1.6, 3.2, 2.6), ICED)
        b("hrn" + k, (7.8 * x, 8.4, .4), (1.6, 4.0, 1.9), ICE, rot(z=-4 * x))
        b("hrt" + k, (8.0 * x, 12.8, .4), (1.0, 1.6, 1.2), ICE, rot(z=-4 * x))


# ---------------------------------------------------------------------------------------------------- lance, shield, banner
def lance(s, P):
    h = T(P, P["hand"])
    sh = T(P, (12.5, 72, 2))
    el = (sh + h) / 2 + P["R"] @ V3(5, -6.5, 4)
    plate(s, "pau", sh + V3(1.4, 1.6, 0), (4.6, 4.6, 5.6), P["R"] @ rot(z=-16), seed=84)
    s.box("paut", sh + V3(1.2, 6.0, 0), (4.0, .8, 5.0), ICE, P["R"] @ rot(z=-16))
    s.beam("up", sh, el, 3.2, 3.2, STEELD)
    s.box("cou", el, (3.7, 3.7, 3.7), ICE, look(h - el))
    s.beam("fo", el, h, 3.1, 3.1, STEEL)
    d = nrm(P["R"] @ P["lance"] if P["k"] not in ("atk", "atk_in") else P["lance"])
    q = look(d)
    s.box("hnd", h, (2.9, 2.9, 2.9), STEELD, q)
    s.box("butt", h - d * 9, (1.4, 1.4, 6.5), LEATH, q)
    s.box("butc", h - d * 15.8, (2.2, 2.2, 1.0), ICE, q)
    # the spire: bell, then four diminishing storeys, each with a gallery
    z = 5.0
    plate(s, "vamp", h + d * z, (5.6, 5.6, 2.2), q, seed=85)
    z += 5.2
    s.box("vam2", h + d * z, (4.6, 4.6, 3.4), STEEL, q)
    z += 3.4
    for i, (w, L) in enumerate(((3.7, 6.2), (3.0, 6.0), (2.3, 5.6), (1.6, 4.8))):
        s.box(f"gal{i}", h + d * z, (w + .9, w + .9, .8), ICE, q)
        c = h + d * (z + L)
        s.box(f"sto{i}", c, (w * .72, w * .72, L), STEELD, q)
        for a in range(4):
            r = q @ rot(z=90 * a)
            for u in (-1, 1):
                s.box(f"pil{i}{a}{u}", c + r @ V3(w * .82 * u, w * .82, 0), (w * .22, w * .22, L), ICED if (a + i) % 2 else STEEL, r) if u > 0 else None
        z += 2 * L
    s.box("sp0", h + d * (z + 2.5), (1.1, 1.1, 3.0), ICE, q @ rot(z=45))
    s.box("sp1", h + d * (z + 7.4), (.6, .6, 2.6), ICE, q @ rot(z=45))


def shield(s, P):
    c = T(P, (-20.5, {"cast": 66, "atk_wind": 62}.get(P["k"], 60), {"atk": -2, "atk_wind": -10, "cast": -8}.get(P["k"], -5)))
    sh = T(P, (-12.5, 72, 2))
    plate(s, "pau", sh + V3(-1.4, 1.6, 0), (4.6, 4.6, 5.6), P["R"] @ rot(z=16), seed=84)
    s.box("paut", sh + V3(-1.2, 6.0, 0), (4.0, .8, 5.0), ICE, P["R"] @ rot(z=16))
    el = (sh + c) / 2 + V3(-1, -4, 5)
    s.beam("up", sh, el, 3.2, 3.2, STEELD)
    s.beam("fo", el, c + V3(2.5, 0, 0), 3.0, 3.0, STEEL)
    r = P["R"] @ rot(y=52, z=9)
    b = lambda n, p, h, m, q=np.eye(3): s.box(n, c + r @ V3(*p), h, m, r @ q)  # noqa: E731
    b("fld", (0, 0, 0), (7.6, 14.0, 1.0), local(rimed(STEEL, 87, -26, 20), r, c))
    b("bck", (0, 0, 1.2), (6.8, 13.0, .4), LEATH)
    for u in (-1, 1):
        b(f"rv{u}", (8.0 * u, 0, -.3), (.9, 14.8, 1.5), ICE)
        b(f"rh{u}", (0, 14.2 * u, -.3), (8.6, .9, 1.5), ICE)
    for i, (x, y, L, a) in enumerate(((2.6, 9.4, 4.0, -24), (2.0, 3.0, 3.6, 34), (-.6, -2.6, 3.8, 12), (1.0, -8.6, 3.6, -30), (-3.0, 1.0, 2.6, 66), (4.2, -4.4, 2.4, -62))):
        b(f"ck{i}", (x, y, -1.05), (.6, L, .25), DARK, rot(z=a))
    fringe(s, "si", c + r @ V3(-6, -14.6, 0), c + r @ V3(6, -14.6, 0), 5, 5, seed=4)


def banner(s, P):
    with turned(s, P):
        q = rot(x=-7, z=2 * P["st"])
        o = V3(3.4, 50, 14.5)
        b = lambda n, p, h, m, r=np.eye(3): s.box(n, o + q @ V3(*p), h, m, q @ r)  # noqa: E731
        b("pole", (0, 26, 0), (1.3, 27, 1.3), STEELD)
        b("poli", (0, 14, 0), (1.7, 9, 1.7), ICED)
        b("polt", (0, 53.5, 0), (2.8, 2.6, 2.8), ICE)
        b("spk", (0, 61, 0), (1.0, 6.0, 1.0), ICE)
        b("spk2", (0, 67.4, 0), (.55, 1.8, .55), ICE)
        sw = {"atk": 16, "atk_in": 9, "atk_wind": -8}.get(P["k"], 4 * P["st"])
        bar = rot(x=0)
        b("bar", (0, 52, 10), (1.0, 1.1, 10.5), ICE, rot(x=5))
        b("bare", (0, 51, 21), (1.5, 1.7, 1.2), ICE)
        for i in range(5):
            z = 3.2 + 3.7 * i
            L = 13.5 + 2.4 * sin(i * 1.9)
            r = rot(z=sw * .5 + 3 * sin(i * 2)) @ rot(x=0)
            t = V3(0, 50.6 - .3 * i, z)
            b(f"cl{i}", t + r @ V3(.5 * (i % 2), -L, 0), (.55, L, 2.0), CLOTH, r)
            b(f"cm{i}", t + r @ V3(.5 * (i % 2), -2 * L - 2.2, 0), (.5, 2.8, 1.3), ICED, r)
            b(f"ct{i}", t + r @ V3(.5 * (i % 2), -2 * L - 5.6, .4), (.45, 1.6, .7), ICE, r)
        b("knot", (0, 47.5, 6.5), (.95, .8, 3.8), ICE, rot(x=-34))


if __name__ == "__main__":
    make(ID, "04_tundra.yml", SCALE, {f"{ID}_horse_rm": horse, f"{ID}_rider_rm": rider, f"{ID}_lance_rm": lance, f"{ID}_shield_rm": shield, f"{ID}_flag_rm": banner}, FRAMES, pose)
