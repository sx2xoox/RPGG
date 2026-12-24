#!/usr/bin/env python3
"""Bran, the bandit king: a dock porter who carries everything he ever took (docs/modules/mob_remake.md §10.1).

    python3 tools/pack/art/mob_bran.py && python3 tools/pack/art/mob_finish.py bandit_king_bran

Concept: docs/concepts/bran_concept.png. Phase 1 stoops under the load; from phase 2 on he has thrown it off, stands up
straight and the straps hang torn. World units, see boss_kit.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import local, make, mottle
from mob_round import SIDE, V3, flat, hx, look, noise, rot

sin, cos, pi = math.sin, math.cos, math.pi
ID = "bandit_king_bran"
SCALE = 2.0
SWING = ["atk_wind", "atk_in"]
FRAMES = ["", "a", "b", "atk", "cast", *SWING, "p2", "p2_a", "p2_b", "p2_atk", "p2_cast", *("p2_" + x for x in SWING)]

SKIN = mottle(["a4664a", "c07c5c", "d08e6c", "da9d7c", "e2aa8a"], seed=11, top=.04, f=.16)
SKIND = mottle(["7d4631", "985a40", "b0704f", "c38362"], seed=12, top=.16, f=.2)
CLOTHK = mottle(["15161e", "20222c", "2d303d", "3c4050"], seed=13, f=.3)
PANTS = mottle(["1b1816", "2a2522", "3a322c", "51422f"], seed=14, f=.2)
BOOT = mottle(["241a17", "352722", "48362e", "5d473b"], seed=15, f=.25)
BELT = mottle(["3d2415", "5a3820", "78502f", "946a42"], seed=16, f=.3)
RED = mottle(["7a1512", "a82019", "cf3324", "e65a42"], seed=17, f=.6)
HAIR = mottle(["1c1613", "2b221d", "3d312a", "52433a"], seed=18, f=.5)
STEEL = mottle(["6c727c", "959ba6", "bfc5cc", "e6e9ec"], seed=19, f=.4)
WOOD = mottle(["4a2d18", "6b4425", "8a5c33", "a87643"], seed=20, f=.3)
CRATE = mottle(["6d4620", "91632f", "b0803f", "cc9c58"], seed=21, f=.25)
CRATED = mottle(["4e3116", "6d4721", "8a5f30"], seed=22, f=.3)
CANVAS = mottle(["a89a72", "c9bc93", "ded3ad", "efe7ca"], seed=23, f=.2)
CANVASD = mottle(["7d7050", "9d9068", "b9ad84"], seed=24, f=.3)
ROPE = mottle(["6b5535", "8c7249", "ab9063"], seed=25, f=.8)
WHITE, TEETH, MAW, LIP = flat("efe9df"), flat("f1ead8"), flat("3a0f10"), flat("8e3b32")


def iron(p, n):
    """Old dock iron: grey with hard-edged rust blooms."""
    c = mottle(["474b52", "646a73", "828992", "a3abb3"], seed=26, f=.35)(p, n)
    r = noise(p, .30, 27)
    c = np.where((r > .60)[:, None], c * .35 + hx("8a4a2c") * .65, c)
    return np.where((r > .74)[:, None], c * .4 + hx("6b341f") * .6, c)


def scarred(base, period=2.6):
    """Rope burns: slanted darker welts round the forearm (z runs along the arm)."""
    def f(p, n):
        c = base(p, n)
        w = (p[:, 2] + .55 * p[:, 0] + 100) % period
        hit = (w < .62) & (noise(p, .45, 28) > .34) & (abs(n[2]) < .7)
        return np.where(hit[:, None], c * .35 + hx("9c4531") * .65, c)
    return f


def nrm(v):
    return v / np.linalg.norm(v)


# ---------------------------------------------------------------------------------------------------- pose
def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    P = dict(p2=p2, key=k, st=st)
    # lean of the trunk, elbow/hand/tool direction/tool edge per arm. +x = his right (the axe)
    if not p2:
        P["lean"], P["nod"], P["duck"] = rot(x=25, z=1.2 * st), -21, 1
        R = [V3(27, 47, -10 + 3 * st), V3(33, 31, -17 + 5 * st), V3(.10, -.92, -.38), V3(.85, 0, -.55)]
        L = [V3(-28, 45, -9 - 3 * st), V3(-32, 27, -15 - 5 * st), V3(.25, -.75, -.6), V3(1, 0, .2)]
        poses = {
            "atk_wind": (rot(x=14, y=-24), -8, [V3(31, 60, 8), V3(35, 73, 18), V3(.15, .75, .65), V3(.2, .6, -.8)], [V3(-27, 45, -16), V3(-25, 38, -31), V3(.5, -.3, -.8), V3(1, 0, .2)]),
            "atk_in": (rot(x=22, y=2), -16, [V3(30, 58, -14), V3(28, 60, -31), V3(.25, .75, -.6), V3(-.1, -.7, -.7)], [V3(-28, 45, -6), V3(-32, 33, -12), V3(.2, -.6, -.7), V3(1, 0, .2)]),
            "atk": (rot(x=34, y=24), -26, [V3(23, 47, -27), V3(8, 34, -39), V3(-.45, -.35, -.82), V3(0, -1, 0)], [V3(-30, 47, 4), V3(-37, 35, 10), V3(-.2, -.8, .4), V3(1, 0, .2)]),
            "cast": (rot(x=6), -12, [V3(29, 62, -4), V3(38, 78, -8), V3(.1, .95, -.2), V3(.8, 0, -.6)], [V3(-29, 62, -4), V3(-38, 78, -8), V3(-.1, .95, -.2), V3(1, 0, .1)])}
    else:
        P["lean"], P["nod"], P["duck"] = rot(x=2 + st, z=1.0 * st), -2, 0
        R = [V3(25, 45, -5), V3(33, 55 + st, -15), V3(.22, .95, -.10), V3(.75, 0, -.66)]
        L = [V3(-25, 45, -5), V3(-33, 55 - st, -15), V3(-.12, .98, -.10), V3(1, 0, .15)]
        poses = {
            "atk_wind": (rot(x=-9, y=-16), 2, [V3(27, 66, 4), V3(27, 82, 12), V3(.05, .6, .8), V3(0, .8, -.6)], [V3(-25, 52, -14), V3(-27, 50, -30), V3(.1, .7, -.7), V3(1, 0, .15)]),
            "atk_in": (rot(x=8, y=4), -4, [V3(24, 64, -15), V3(20, 72, -31), V3(-.05, .75, -.65), V3(0, -.65, -.75)], [V3(-26, 48, -4), V3(-34, 50, -10), V3(-.1, .8, -.5), V3(1, 0, .15)]),
            "atk": (rot(x=24, y=20), -16, [V3(21, 48, -24), V3(9, 33, -36), V3(-.2, -.45, -.87), V3(0, -1, .2)], [V3(-28, 54, 6), V3(-39, 58, 12), V3(-.5, .8, .3), V3(1, 0, .15)]),
            "cast": (rot(x=-8), -8, [V3(28, 66, -2), V3(36, 84, -6), V3(.15, .97, -.1), V3(.8, 0, -.6)], [V3(-28, 66, -2), V3(-36, 84, -6), V3(-.15, .97, -.1), V3(1, 0, .1)])}
    if k in poses:
        P["lean"], P["nod"], R, L = poses[k]
    P["R"], P["L"] = R, L
    hy = (32 if not p2 else 35) - .8 * abs(st)
    P["hip"] = V3(0, hy, 2 if not p2 else 1)
    P["T"] = lambda q, H=P["hip"], A=P["lean"]: H + A @ (V3(*q) - V3(0, 35, 0))
    P["lunge"] = 1 if k == "atk" else .4 if k == "atk_in" else -.4 if k == "atk_wind" else 0
    return P


# ---------------------------------------------------------------------------------------------------- body
def legs(s, P):
    st, lu, H = P["st"], P["lunge"], P["hip"]
    for x, k in SIDE:
        f = 8.5 * st * x - 7.0 * lu * x + (1.5 * x if not P["p2"] else 0)      # + = back
        wide = 13.0 if not P["p2"] else 12.0
        lift = 1.2 if st * x < 0 else 0
        foot = V3(wide * x, 0, f)
        hip = H + V3(6.2 * x, -1, 0)
        an = foot + V3(0, 7 + lift, 1.5)
        kn = (hip + an) / 2 + V3(1.8 * x, 1, -4.5 if not P["p2"] else -2.6)
        s.beam("thigh" + k, hip, kn, 5.0, 5.2, PANTS, over=1.6)
        s.beam("shin" + k, kn, an + V3(0, 3, 0), 4.3, 4.5, PANTS, over=.8)
        d = look(kn - an)
        s.box("knee" + k, kn + V3(0, -.5, -1.2), (4.5, 3.4, 4.2), PANTS, rot(y=-8 * x))
        s.beam("boot" + k, an + V3(0, -3, 0), an + (kn - an) * .55, 5.0, 5.2, BOOT, over=.2)
        s.box("cuff" + k, an + (kn - an) * .58, (5.5, 5.6, 1.5), BOOT, d)
        s.box("strapb" + k, an + (kn - an) * .22, (5.4, 5.6, .9), BELT, d)
        q = rot(y=-13 * x)
        s.box("foot" + k, foot + q @ V3(0, 2.6 + lift, -3.0), (5.0, 2.6, 8.2), BOOT, q)
        s.box("toe" + k, foot + q @ V3(0, 3.4 + lift, -7.6), (4.4, 2.4, 3.0), BOOT, q @ rot(x=6))
        s.box("sole" + k, foot + q @ V3(0, .55 + lift, -3.2), (5.3, .6, 8.8), HAIR, q)


def trunk(s, P):
    p2 = P["p2"]
    legs(s, P)
    H = P["hip"]
    s.box("pelvis", H + V3(0, -.5, 0), (10.0, 4.6, 6.8), PANTS, P["lean"] @ rot(x=-10 if not p2 else 0))
    with s.turn(P["lean"], (0, 0, 0), H - P["lean"] @ V3(0, 35, 0)):
        # belly to shoulders: a wedge of slabs
        s.box("belly", (0, 41.5, -.3), (9.6, 5.6, 6.7), SKIN)
        s.box("waist", (0, 47.0, 0), (11.0, 4.4, 7.4), SKIN)
        s.box("chest", (0, 54.5, .4), (13.2, 5.6, 7.9), SKIN)
        s.box("yoke", (0, 59.6, 1.4), (12.2, 2.2, 6.2), SKIN)
        for x, k in SIDE:
            s.box("pec" + k, (6.2 * x, 54.6, -7.5), (5.9, 4.3, 1.7), SKIN, rot(z=-3 * x, x=4))
            s.box("pecu" + k, (6.3 * x, 50.0, -7.7), (5.4, .5, 1.2), SKIND, rot(z=-3 * x))
            s.box("lat" + k, (12.0 * x, 50.5, 1.0), (2.1, 6.2, 5.6), SKIN, rot(z=-13 * x))
            s.box("trap" + k, (6.6 * x, 62.2, 1.8), (4.6, 1.8, 4.2), SKIN, rot(z=-19 * x))
            s.box("nip" + k, (7.6 * x, 52.6, -9.1), (.7, .6, .25), LIP)
            s.box("blade" + k, (6.3 * x, 54.5, 8.0), (5.2, 5.0, 1.0), SKIN, rot(z=8 * x))
            for j in range(3):
                s.box(f"ab{k}{j}", (2.75 * x, 47.2 - 3.3 * j, -7.0 + .15 * j), (2.45, 1.45, .8), SKIN)
        s.box("breast", (0, 54.2, -8.5), (.55, 4.0, .6), SKIND)
        s.box("abl", (0, 43.6, -7.3), (.45, 5.2, .5), SKIND)
        for j in range(2):
            s.box(f"abh{j}", (0, 45.55 - 3.3 * j, -7.2), (5.0, .3, .6), SKIND)
        s.box("spine", (0, 50, 7.9), (.8, 9, .5), SKIND)
        belt(s, P)
        straps(s, P)
        s.box("neck", (0, 63.0, -1.0 - 2.5 * P["duck"]), (4.7, 3.6, 4.7), SKIND)
    head(s, P)


def belt(s, P):
    for i in range(12):
        a = 2 * pi * i / 12
        d = V3(10.4 * sin(a), 0, -7.6 * cos(a))
        s.box(f"belt{i}", V3(0, 37.0, 0) + d, (2.9, 2.1, .9), BELT, rot(y=-math.degrees(math.atan2(d[0] / 10.4, -d[2] / 7.6 + 1e-9))), soft=True)
    for z, y in ((-1, 0), (1, 0)):
        s.box(f"bk{z}", (0, 37 + 2.3 * z, -8.7), (2.9, .6, .7), STEEL)
        s.box(f"bs{z}", (2.5 * z, 37, -8.7), (.6, 2.7, .7), STEEL)
    s.box("tongue", (.6, 37, -8.9), (2.2, .4, .5), STEEL)
    for x, k in SIDE:
        s.box("pouch" + k, (10.6 * x, 36.0, -.5), (1.8, 2.8, 3.2), BELT, rot(z=4 * x))
        s.box("flap" + k, (11.4 * x, 37.9, -.5), (1.6, .9, 3.4), WOOD, rot(z=4 * x))
        for j, xx in enumerate((5.0, 8.0)):   # throwing knives: hilt up, blade bare below
            c = V3(xx * x, 37.0, -8.6 + .8 * j)
            q = rot(z=5 * x * (j + 1), y=-14 * x * j)
            s.box(f"kn{k}{j}s", c, (1.05, 2.0, 1.0), BELT, q)
            s.box(f"kn{k}{j}h", c + q @ V3(0, 4.0, 0), (.75, 2.1, .75), WOOD, q)
            s.box(f"kn{k}{j}p", c + q @ V3(0, 6.3, 0), (.95, .6, .95), STEEL, q)
            s.box(f"kn{k}{j}b", c + q @ V3(0, -4.6, 0), (1.05, 2.8, .4), STEEL, q)
            s.box(f"kn{k}{j}t", c + q @ V3(0, -7.5, 0), (.75, .75, .36), STEEL, q @ rot(z=45))


def rope(s, name, pts, r=1.15, paint=RED, lay=1.7):
    """Laid rope: short beads turned across the run."""
    pts = [V3(*p) for p in pts]
    n = 0
    for a, b in zip(pts, pts[1:]):
        L = np.linalg.norm(b - a)
        m = max(1, round(L / lay))
        q = look(b - a)
        for i in range(m):
            s.box(f"{name}{n}", a + (b - a) * (i + .5) / m, (r, r, L / m * .56), paint, q @ rot(z=45) @ rot(y=17), soft=True)
            n += 1


def straps(s, P):
    z = -9.6
    if not P["p2"]:
        rope(s, "rr", [(9.5, 60.6, 6), (10, 62.6, 0), (9.4, 60, -6.6), (7.6, 55, z - .1), (2.5, 47.5, -9.2), (-3.5, 43.6, -8.4), (-10.6, 42.4, -5.4)])
        rope(s, "rw", [(10.8, 42.2, -5), (5.5, 42.9, -8.3), (0, 44.6, -8.9), (-4.6, 46.0, -8.9), (-9.8, 47, -7.4), (-12.4, 48, -3)])
        pts = [(-9.5, 60.6, 6), (-10, 62.8, 0), (-9.6, 60, -6.8), (-7.4, 55, z), (-1.6, 47.6, -8.9), (4.6, 41.8, -7.9), (8.6, 39.2, -7.0)]
        for i in range(len(pts) - 1):
            a, b = V3(*pts[i]), V3(*pts[i + 1])
            up = nrm(V3(0, .05, -1)) if i > 1 else V3(0, 1, -.4)
            zz = nrm(b - a)
            y = nrm(up - zz * (up @ zz))
            s.box(f"ls{i}", (a + b) / 2, (1.95, .55, np.linalg.norm(b - a) / 2 + .5), BELT, np.stack([np.cross(y, zz), y, zz], 1), soft=True)
        q = rot(z=41)
        for u in (-1, 1):
            s.box(f"sb{u}", V3(-5.0, 52.0, -10.2) + q @ V3(0, 2.2 * u, 0), (2.6, .5, .5), STEEL, q)
            s.box(f"sc{u}", V3(-5.0, 52.0, -10.2) + q @ V3(2.2 * u, 0, 0), (.5, 2.4, .5), STEEL, q)
    else:  # torn: ends hang on chest and back
        sw = .6 * P["st"]
        rope(s, "rr", [(9.5, 60.6, 6), (10, 62.6, 0), (9.4, 60, -6.6), (7.4, 55, z - .1), (4.6 + sw, 50.4, -9.9), (4.2 + sw, 48.6, -10.2)])
        rope(s, "rw", [(12.6, 46.2, -3), (10.2, 44.6, -7.3), (6, 45.4, -8.8), (3.0, 47.0 + sw, -9.4)])
        rope(s, "rx", [(-12.4, 45.6, -3), (-9.8, 43.6, -7.0), (-6, 45.0, -8.7), (-3.4, 47.2 - sw, -9.4)])
        s.box("ls0", (-9.8, 61.2, 3), (1.95, .55, 4.4), BELT, rot(x=-10), soft=True)
        s.box("ls2", (-9.2, 59.6, -7.4), (1.95, 3.4, .55), BELT, rot(x=-16, z=-14), soft=True)
        s.box("ls3", (-6.9 + sw, 54.9, -9.7), (1.8, 3.1, .5), BELT, rot(z=-22), soft=True)
        s.box("ls3t", (-5.0 + sw, 51.6, -9.9), (.8, 1.0, .45), BELT, rot(z=-30))
        for i, (x, y) in enumerate([(9, 56), (-9, 56), (5, 46), (-6, 47)]):
            rope(s, f"rb{i}", [(x, y + 5, 8.4), (x * .92 + sw, y, 9.6), (x * .9 + sw * 2, y - 4.5, 9.2)])


def head(s, P):
    roar = P["p2"] or P["key"] in ("atk", "cast", "atk_in")
    c = P["T"]((0, 69.5 - 6.5 * P["duck"], -3.2 - 8.0 * P["duck"]))
    q = P["lean"] @ rot(x=P["nod"])
    f = -5.6
    with s.turn(q, (0, 0, 0), c):
        s.box("skull", (0, .8, 0), (5.4, 5.6, 5.3), SKIN)
        s.box("jaw", (0, -4.6 - (.7 if roar else 0), -.6), (4.9, 2.4, 5.0), SKIN)
        for x, k in SIDE:
            s.box("ear" + k, (5.8 * x, .2, .6), (.7, 1.6, 1.1), SKIND, rot(y=16 * x))
            s.box("eye" + k, (2.6 * x, 1.5, f), (1.45, .75, .35), WHITE)
            s.box("pup" + k, (2.35 * x, 1.45, f - .22), (.62, .72, .3), HAIR)
            s.box("lid" + k, (2.6 * x, 2.45, f - .15), (1.7, .5, .55), SKIND, rot(z=9 * x))
            s.box("brow" + k, (2.75 * x, 3.25 + (.3 if roar else 0), f - .45), (1.95, .55, .6), HAIR, rot(z=15 * x))
            s.box("cheek" + k, (3.5 * x, -.9, f + .1), (1.5, 1.1, .5), SKIN)
            s.box("side" + k, (5.15 * x, -2.6, -1.2), (.7, 3.2, 3.6), HAIR)
            s.box("burn" + k, (5.2 * x, 1.3, .2), (.55, 1.8, 1.3), HAIR)
            s.box("mous" + k, (2.1 * x, -2.0, f - .35), (2.2, .75, .6), HAIR, rot(z=-10 * x))
            s.box("bcor" + k, (4.1 * x, -4.0, f + .1), (1.2, 2.2, .75), HAIR)
        # broken and set crooked
        s.box("nose", (.15, .6, f - .9), (1.05, 1.9, 1.0), SKIN, rot(z=5, x=-8))
        s.box("nosep", (-.25, -.7, f - 1.4), (1.35, .9, 1.0), SKIND, rot(z=-10))
        s.box("scar", (3.4, .4, f - .25), (.28, 2.4, .3), LIP, rot(z=-24))
        if roar:
            s.box("maw", (0, -3.9, f + .1), (2.7, 1.6, .45), MAW)
            s.box("tup", (0, -2.95, f - .15), (2.5, .5, .4), TEETH)
            s.box("tlo", (0, -5.2, f - .15), (2.1, .4, .4), TEETH)
            s.box("tng", (0, -4.6, f - .05), (1.4, .4, .4), LIP)
        else:  # one corner of the mouth up
            s.box("maw", (.2, -3.7, f - .1), (2.6, .95, .4), MAW, rot(z=7))
            s.box("tup", (.25, -3.6, f - .3), (2.4, .7, .35), TEETH, rot(z=7))
        dy = -.8 if roar else 0
        s.box("beard", (0, -6.3 + dy, f + .3), (4.2, 1.6, 1.1), HAIR)
        s.box("chin", (0, -7.6 + dy, -2.6), (3.4, 1.0, 3.2), HAIR)
        # bandana, knotted behind
        s.box("ban", (0, 5.2, 0), (5.95, 2.1, 5.9), CLOTHK, rot(x=-3))
        s.box("bant", (0, 7.7, .2), (5.2, .9, 5.1), CLOTHK, rot(x=-3))
        s.box("bane", (0, 3.7, -.2), (6.15, .6, 6.05), CLOTHK, rot(x=-3))
        s.box("knot", (0, 3.8, 6.5), (1.5, 1.2, 1.0), CLOTHK, rot(z=20))
        for x, k in SIDE:
            s.box("tail" + k, (1.7 * x, .9, 7.0), (1.0, 3.0, .35), CLOTHK, rot(z=14 * x, x=-12))


# ---------------------------------------------------------------------------------------------------- arms
def arm(s, P, side):
    el, ha, d, edge = P["R" if side > 0 else "L"]
    sh = P["T"]((15.0 * side, 57.5, 0))
    d = nrm(d)
    # delt cap, upper arm with its muscle, elbow, thick forearm
    s.box("delt", sh + V3(1.0 * side, .3, 0), (5.3, 5.6, 5.9), SKIN, P["lean"] @ rot(z=-14 * side))
    s.beam("up", sh, el, 4.7, 4.9, SKIN, over=1.2)
    s.beam("bic", sh * .72 + el * .28, sh * .2 + el * .8, 5.2, 4.4, SKIN)
    s.box("crease", sh * .30 + el * .70, (4.9, 5.1, .7), SKIND, look(el - sh))
    s.box("elb", el, (4.6, 4.6, 4.6), SKIND, look(ha - el))
    q = look(ha - el)
    mid = (el + ha) / 2
    s.beam("fore", el, ha, 5.1, 5.2, local(scarred(SKIN), q, mid), over=.2)
    s.beam("forem", el * .82 + ha * .18, el * .35 + ha * .65, 5.7, 5.5, local(scarred(SKIN), q, mid))
    # fist round the haft
    y = el - ha
    y = nrm(y - d * (y @ d))
    r = np.stack([d, y, np.cross(d, y)], 1)
    c = ha - y * 2.2
    s.box("palm", c + r @ V3(0, .4, 1.9), (4.7, 4.4, 2.6), SKIN, r)
    s.box("kn", c + r @ V3(0, -3.6, .4), (4.7, 1.5, 3.4), SKIN, r)
    for i in range(4):
        s.box(f"f{i}", c + r @ V3((i - 1.5) * 2.4, -1.2, -3.1), (1.08, 3.0, 1.4), SKIN if i % 2 else SKIND, r)
    s.box("thumb", c + r @ V3(3.6, 1.9, -3.4), (1.3, 2.5, 1.4), SKIN, r @ rot(z=38))
    return c + r @ V3(0, -.4, -.4), d, edge


def axe(s, c, d, edge):
    """Dock cleaver-axe: short haft, broad worn bit."""
    z = nrm(edge - d * (edge @ d))
    r = np.stack([np.cross(d, z), d, z], 1)          # y along the haft, z towards the edge
    w = lambda p: local(p, r, c)  # noqa: E731
    b = lambda n, p, h, m, q=np.eye(3): s.box(n, c + r @ V3(*p), h, m, r @ q)  # noqa: E731
    b("haft", (0, 4.5, 0), (1.35, 15.5, 1.55), w(WOOD))
    b("pom", (0, -11.6, 0), (2.0, 1.9, 2.2), w(iron))
    b("wrap", (0, 7.4, 0), (1.6, 1.0, 1.8), ROPE)
    b("sock", (0, 16.5, 0), (2.5, 4.6, 3.0), w(iron))
    b("poll", (0, 16.5, -3.8), (2.0, 3.0, 1.3), w(iron))
    b("nub", (0, 21.2, 0), (1.2, .9, 1.4), w(WOOD))
    b("bit0", (0, 16.8, 5.0), (1.35, 4.9, 3.0), w(iron))
    b("bit1", (0, 16.9, 9.4), (1.1, 7.2, 2.6), w(iron))
    b("bit2", (0, 16.6, 12.6), (.85, 9.4, 1.6), w(iron))
    b("hornu", (0, 25.6, 11.6), (.95, 2.6, 1.8), w(iron), rot(x=26))
    b("hornl", (0, 7.6, 11.6), (.95, 2.6, 1.8), w(iron), rot(x=-26))
    b("edge", (0, 16.6, 14.5), (.45, 9.0, .8), STEEL)
    b("edgeu", (0, 25.8, 13.2), (.42, 2.6, .8), STEEL, rot(x=26))
    b("edgel", (0, 7.4, 13.2), (.42, 2.6, .8), STEEL, rot(x=-26))


def hook(s, c, d, edge):
    """Cargo hook: wooden grip, shank, one round claw."""
    z = nrm(edge - d * (edge @ d))
    r = np.stack([np.cross(d, z), d, z], 1)
    w = local(iron, r, c)
    s.box("grip", c + r @ V3(0, -1.5, 0), (1.5, 7.6, 1.5), WOOD, r)
    s.box("gcap", c + r @ V3(0, -9.2, 0), (2.0, 1.6, 2.0), w, r)
    s.box("coll", c + r @ V3(0, 6.6, 0), (2.1, 1.3, 2.1), w, r)
    s.box("shank", c + r @ V3(0, 9.6, 0), (1.25, 2.6, 1.35), w, r)
    R, o, n = 7.0, V3(0, 18.4, 3.6), 9
    pts = [o + V3(0, -R * cos(a), -R * sin(a)) for a in np.radians(np.linspace(28, 292, n))]
    for i in range(n - 1):
        k = 1 - .62 * max(0, i - 4) / 4
        a, b = c + r @ pts[i], c + r @ pts[i + 1]
        s.box(f"cl{i}", (a + b) / 2, (1.5 * k, 1.6 * k, np.linalg.norm(b - a) / 2 + .55), w, look(b - a) if abs(nrm(b - a)[1]) < .98 else r @ rot(x=90))
    a, b = pts[-2], pts[-1]
    s.box("tip", c + r @ (b + nrm(b - a) * .8), (.42, .5, 1.2), STEEL, look(r @ (b - a)))


def arm_r(s, P):
    axe(s, *arm(s, P, 1))


def arm_l(s, P):
    hook(s, *arm(s, P, -1))


# ---------------------------------------------------------------------------------------------------- the load
def pack(s, P):
    if P["p2"]:   # thrown off; a broken frame slat still hangs between the shoulders
        with s.turn(P["lean"], (0, 0, 0), P["hip"] - P["lean"] @ V3(0, 35, 0)):
            s.box("slat", (1.0, 52, 9.6), (7.4, 1.0, .7), CRATED, rot(z=-17 + 2 * P["st"]))
        return
    sway = rot(z=1.8 * P["st"] + (4 if P["key"] == "atk" else 0), x=-9)
    with s.turn(P["lean"] @ sway, (0, 0, 0), P["T"]((0, 56, 9))):
        # carrying frame
        for x, k in SIDE:
            s.box("post" + k, (9.5 * x, 5, 1.2), (1.0, 17, 1.0), CRATED)
        for j, y in enumerate((-9, 2, 13)):
            s.box(f"rung{j}", (0, y, 1.0), (10.6, .9, .8), CRATED)
        # rolled canvas across the shoulders
        s.box("rollq", (0, 10.0, 7.4), (18.5, 5.0, 5.0), CANVAS)
        s.box("rolld", (0, 10.0, 7.4), (18.3, 4.95, 4.95), CANVAS, rot(x=45))
        for x, k in SIDE:
            for j, (R, m) in enumerate(((4.1, CANVASD), (2.7, CANVAS), (1.3, CANVASD))):
                s.box(f"rend{k}{j}", (18.55 * x + .2 * j * x, 10.0, 7.4), (.3, R, R), m, rot(x=22 * j))
            for j, xx in enumerate((8.8,)):
                s.box(f"rst{k}{j}", (xx * x, 10.0, 7.4), (1.0, 5.4, 5.4), ROPE)
                s.box(f"rsd{k}{j}", (xx * x, 10.0, 7.4), (.95, 5.35, 5.35), ROPE, rot(x=45))
        # the crate on top, on his right
        c, q = V3(6.6, 23.6, 7.6), rot(y=9, z=-3)
        crate(s, "cr", c, q, 8.2)
        for x in (-1, 1):
            s.box(f"crr{x}", c + q @ V3(3.4 * x, 0, 0), (.7, 8.9, 8.9), ROPE, q)
        # goods under the roll
        crate(s, "cs", V3(-7.5, -3.5, 7.8), rot(z=5), 6.2)
        s.box("sack", (6.6, -3.0, 7.4), (6.2, 6.6, 5.2), CANVASD, rot(z=-6))
        s.box("sackt", (6.6, 4.0, 7.4), (3.4, 1.4, 3.0), CANVAS, rot(z=-6))
        s.box("tie", (6.4, 3.0, 7.4), (3.8, .7, 3.4), ROPE, rot(z=-6))
        s.drum("keg", (-1.5, -12.6, 7.4), 4.4, 7.6, CRATE, rot(z=90), k=4)
        for x, k in SIDE:
            s.drum("kegh" + k, (-1.5 + 5.0 * x, -12.6, 7.4), 4.75, .8, iron, rot(z=90), k=4)
        wheel(s, V3(-10.5, 23.5, 10.5), rot(y=-24, z=8))
        # coil of rope at the side
        for i in range(8):
            a = 2 * pi * i / 8
            s.box(f"coil{i}", (12.6, -7.5 + 4.6 * cos(a), 6.5 + 4.6 * sin(a)), (1.4, 2.0, .95), ROPE, rot(x=-math.degrees(a) + 90))


def crate(s, name, c, q, h):
    b = lambda n, p, e, m, r=np.eye(3): s.box(name + n, c + q @ V3(*p), e, m, q @ r)  # noqa: E731
    b("core", (0, 0, 0), (h - .7, h - .7, h - .7), CRATED)
    t = h * .17
    for i in range(4):   # planks front and back
        x = (i - 1.5) * (h - .7) / 2
        for z in (-1, 1):
            b(f"pf{i}{z}", (x, 0, z * (h - .55)), ((h - .7) / 4 - .12, h - .8, .3), CRATE)
    for x in (-1, 1):
        for y in (-1, 1):
            b(f"ex{x}{y}", (0, x * (h - t), y * (h - t)), (h, t, t), CRATE)
            b(f"ey{x}{y}", (x * (h - t), 0, y * (h - t)), (t, h, t), CRATE)
            b(f"ez{x}{y}", (x * (h - t), y * (h - t), 0), (t, t, h), CRATE)
        b(f"dg{x}", (0, 0, x * (h - .25)), (t * .8, h * 1.12, .35), CRATE, rot(z=45 * x))
        b(f"ds{x}", (x * (h - .25), 0, 0), (.35, h * 1.12, t * .8), CRATE, rot(x=45))
    b("dt", (0, h - .25, 0), (t * .8, .35, h * 1.12), CRATE, rot(y=45))


def wheel(s, c, q):
    """Cart wheel, a bite broken out of the rim at the upper right."""
    m, R = 14, 13.0
    for i in range(m):
        a = 2 * pi * (i + .5) / m
        if i in (11, 12):
            continue
        s.box(f"rim{i}", c + q @ V3(R * sin(a), R * cos(a), 0), (R * math.tan(pi / m) * 1.08, 1.25, 1.35), CRATE, q @ rot(z=-math.degrees(a)))
        s.box(f"tyre{i}", c + q @ V3((R + 1.4) * sin(a), (R + 1.4) * cos(a), 0), (R * math.tan(pi / m) * 1.18, .45, 1.1), iron, q @ rot(z=-math.degrees(a)))
    for i in range(7):
        a = 2 * pi * (i + .3) / 7
        L = R - 1 if i != 5 else R * .55
        s.box(f"spk{i}", c + q @ V3(sin(a) * L / 2, cos(a) * L / 2, 0), (.85, L / 2, .85), CRATED if i % 2 else CRATE, q @ rot(z=-math.degrees(a)))
    s.drum("hub", c, 2.9, 2.2, CRATED, q @ rot(x=90), k=4)
    s.drum("hubc", c + q @ V3(0, 0, 0), 1.7, 2.8, iron, q @ rot(x=90), k=3)


if __name__ == "__main__":
    make(ID, "01_fields.yml", SCALE, {f"{ID}_body_rm": trunk, f"{ID}_axe_rm": arm_r, f"{ID}_hook_rm": arm_l, f"{ID}_pack_rm": pack}, FRAMES, pose)
