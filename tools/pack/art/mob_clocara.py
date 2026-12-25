#!/usr/bin/env python3
"""Clocara, the cog queen: a clockwork spider whose abdomen is one great wheel (docs/modules/mob_remake.md §10.2).

    python3 tools/pack/art/mob_clocara.py && python3 tools/pack/art/mob_finish.py cog_queen_clocara

Concept: docs/concepts/bosses/02_clokara_*.webp. Phase 2: the wheel splits into four petals round a burning mainspring.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import local, make, mottle
from mob_round import SIDE, V3, flat, hx, look, noise, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID = "cog_queen_clocara"
SCALE = 2.4
SWING = ["atk_wind", "atk_in"]
FRAMES = ["", "a", "b", "atk", "cast", *SWING, "p2", "p2_a", "p2_b", "p2_atk", "p2_cast", *("p2_" + x for x in SWING)]


def rusted(cols, seed, cut=.60):
    base = mottle(cols, seed=seed, f=.25, top=.18)

    def f(p, n):
        c = base(p, n)
        r = noise(p, .22, seed + 3)
        c = np.where((r > cut)[:, None], c * .35 + hx("6e4032") * .60, c)
        return np.where((r > cut + .13)[:, None], c * .4 + hx("4d2c24") * .6, c)
    return f


STEEL = rusted(["2f3230", "464a47", "5f645f", "7b807a"], 31)
STEELD = rusted(["1b1d1d", "2a2c2c", "3a3d3c", "4d504e"], 32, .68)
FACE = mottle(["565b59", "747a76", "8f9590", "adb2ac"], seed=33, f=.3)
BRASS = mottle(["5c3d17", "85602a", "ab7f3a", "cda252"], seed=34, f=.4)
BRASSD = mottle(["33220f", "4f3717", "6e4f24"], seed=35, f=.4)
BLADE = mottle(["8d918f", "b9bcb8", "dcddd6", "f2f1ea"], seed=36, f=.5)
DARK = mottle(["0e0c0b", "171310", "221b15"], seed=37, f=.3)
AMBER, HOT, CORE = flat("ffc65a"), flat("ff9430"), flat("ffe9a8")
nrm = lambda v: v / np.linalg.norm(v)  # noqa: E731

# leg roots on the thorax (x, z), heading, reach
LEGS = [(7.0, -11, 34, 34), (7.6, -4, 10, 31), (7.6, 4, -14, 32), (7.0, 11, -40, 36)]


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    P = dict(p2=p2, k=k, st={"a": 1, "b": -1}.get(k, 0))
    P["pitch"] = {"atk_wind": 17, "atk_in": 9, "atk": -11, "cast": 6}.get(k, 0)
    P["y"] = {"atk_wind": 3, "atk": -4, "cast": -2}.get(k, .5 * abs(P["st"]))
    P["raise"] = {"atk_wind": 1.0, "atk_in": .62, "atk": -.35}.get(k, 0)
    P["roll"] = {"atk_wind": -20, "atk_in": 8, "atk": 24, "cast": 45, "a": 10, "b": -10}.get(k, 0)   # wheel turn
    P["R"] = rot(x=-P["pitch"])
    P["O"] = V3(0, 25 + P["y"], 0)
    return P


def body(P, q):
    return P["O"] + P["R"] @ V3(*q)


def turned(s, P):
    return s.turn(P["R"], (0, 0, 0), P["O"])


# ---------------------------------------------------------------------------------------------------- thorax, head
def trunk(s, P):
    with turned(s, P):
        s.box("keel", (0, -1.5, 0), (8.0, 4.2, 15.5), STEELD)
        s.box("shell", (0, 3.6, 1), (7.0, 3.6, 13.0), STEEL)
        s.box("ridge", (0, 7.2, 3), (3.8, 1.4, 9.0), STEEL)
        for x, k in SIDE:
            s.box("rail" + k, (8.4 * x, .4, 0), (1.3, 1.7, 14.5), STEEL)
            s.box("trim" + k, (7.2 * x, 5.9, 1), (.7, .7, 12.0), BRASS)
            for j, z in enumerate((-10, -3.5, 3.5, 10)):
                s.box(f"boss{k}{j}", (9.2 * x, -1.2, z), (1.8, 2.7, 2.7), BRASSD)
        gear(s, "mid", V3(0, 9.0, 6), 5.6, 1.4, BRASS, rot(y=90, z=P["roll"] * 2), 10)
        # neck and head
        s.box("neck", (0, 2.0, -16.5), (5.0, 4.2, 4.0), STEELD)
        h = V3(0, 2.6, -23)
        q = rot(x=-4 + (8 if P["k"] in ("atk", "cast") else 0))
        with s.turn(q, (0, 0, 0), h):
            s.box("skull", (0, 1.4, 1.8), (6.6, 5.4, 5.6), STEEL)
            for x, k in SIDE:     # wedge of two plates meeting on the nose
                s.box("mask" + k, (3.2 * x, .6, -4.6), (3.6, 6.0, .9), FACE, rot(y=-15 * x))
                s.box("jaw" + k, (2.0 * x, -5.6, -4.4), (2.0, 1.6, .85), FACE, rot(y=-15 * x, z=24 * x))
                s.box("brim" + k, (4.2 * x, 6.8, -3.4), (3.8, .9, 2.2), STEEL, rot(y=-15 * x, z=5 * x))
                for j, (ex, ey, e) in enumerate(((2.0, -2.2, 1.12), (4.5, .5, .92), (5.2, 3.8, .62), (2.6, 2.6, .55))):
                    c = V3(ex * x, ey, -6.45 + .27 * ex)
                    s.box(f"sock{k}{j}", c, (e + .5, e + .5, .35), DARK, rot(y=-15 * x))
                    s.box(f"eye{k}{j}", c + V3(0, 0, -.32), (e, e, .3), AMBER, rot(y=-15 * x), glow=12)
                    s.box(f"hot{k}{j}", c + V3(-.25 * x, .25, -.55), (e * .45, e * .45, .2), CORE, rot(y=-15 * x), glow=15)
                # shears: outer pair long, inner pair short; they gape before a blow
                op = 22 if P["k"] in ("atk_wind", "atk_in", "cast") else 3 if P["k"] == "atk" else 11
                for j, (bx, L, a) in enumerate(((5.0, 6.6, op), (2.2, 3.8, op * .6))):
                    b = V3(bx * x, -6.0, -3.4 - j)
                    r = rot(x=18) @ rot(z=(-26 + a) * x)
                    s.box(f"hinge{k}{j}", b, (1.4, 1.4, 1.4), BRASS, r)
                    s.box(f"bl{k}{j}", b + r @ V3(.4 * x, -L * .55, 0), (1.35, L * .5, .5), BLADE, r)
                    s.box(f"bt{k}{j}", b + r @ V3(-.5 * x, -L * 1.12, 0), (.8, L * .22, .42), BLADE, r @ rot(z=-20 * x))
            # crown of broken gear teeth
            for i, (cx, cz, hh) in enumerate(((-5.4, -2, 3.2), (-3.6, -3, 5.0), (-1.4, -3.4, 3.6), (1.0, -3.4, 5.8), (3.2, -3, 3.0),
                                              (5.2, -2, 4.6), (-5.6, 2, 4.4), (5.6, 2, 2.8), (-2.6, 5, 3.6), (2.4, 5, 4.6))):
                s.box(f"cr{i}", (cx, 6.6 + hh / 2, cz), (.85, hh / 2 + .6, .7), BRASS if i % 3 == 1 else STEEL, rot(z=(cx * 1.4), x=-cz))


def gear(s, name, c, r, t, m, q, n, tooth=1.0, hole=None):
    s.drum(name, c, r * .82, 2 * t, m, q @ rot(x=90), k=4)
    for i in range(n):
        a = 2 * pi * i / n
        s.box(f"{name}t{i}", c + q @ V3(sin(a) * r * .95, cos(a) * r * .95, 0), (r * .15 * tooth, r * .17, t), m, q @ rot(z=-math.degrees(a)))
    s.box(name + "h", c, (r * .26, r * .26, t + .5), hole or STEEL, q @ rot(z=45))


# ---------------------------------------------------------------------------------------------------- legs
def leg(s, P, x, i):
    rx, rz, head, reach = LEGS[i]
    side = "r" if x > 0 else "l"
    n = f"{side}{i}"
    root = body(P, (rx * x, -.6, rz))
    a = rad(head)
    out = V3(cos(a) * x, 0, -sin(a))
    swing = P["st"] * (1 if (i + (x > 0)) % 2 else -1)
    foot = V3(root[0], 0, root[2]) + out * reach + V3(0, 2.2 if swing > 0 else 0, -5.0 * swing)
    knee_h = 45 if i in (0, 3) else 43
    up = P["raise"] if i < 2 else 0
    if up > 0:                       # front four reared up and curled over
        w = (1.0, .82)[i] * up
        kn = root + out * 13 + V3(0, 14 + 20 * w, -6 * w)
        mid = kn + V3(3 * x, 15 * w - 4 * (1 - w), -10 * w - 4)
        foot = mid + V3(-1.5 * x, 7 * w - 13 * (1 - w), -15)
    elif up < 0:                     # driven in ahead
        kn = root + V3(9 * x, 20, -13 - 3 * (1 - i))
        foot = V3((9 + 9 * i) * x, 0, -47 + 9 * i)
        mid = kn * .42 + foot * .58 + V3(3 * x, 3, -2)
    else:
        kn = V3(root[0], 0, root[2]) + out * reach * .46 + V3(0, knee_h * .92 + P["y"], -1.5 * swing)
        mid = kn * .42 + foot * .58 + out * 4.2
    d1 = look(kn - root)
    s.beam(n + "a", root, kn, 1.35, 1.35, STEELD, over=1)
    for u in (-1, 1):                # leaf spring and piston run along the strut
        s.beam(n + f"ap{u}", root + d1 @ V3(1.35 * u, .9, 0), kn + d1 @ V3(1.2 * u, .5, 0), .5, .5, BRASSD if u < 0 else STEEL)
    s.box(n + "ac", root + (kn - root) * .34, (1.9, 1.9, 1.4), BRASS, d1)
    s.box(n + "k", kn, (2.5, 2.4, 2.6), STEEL, look(mid - kn))
    d2 = look(mid - kn)
    s.beam(n + "b", kn, mid, 1.35, 1.35, STEELD, over=.6)
    s.beam(n + "bs", kn + (mid - kn) * .30, kn + (mid - kn) * .66, 1.85, 1.8, STEEL, over=0)
    s.box(n + "j", mid, (2.2, 2.2, 2.1), STEEL, d2)
    s.box(n + "jr", mid, (2.45, 1.0, 1.0), FACE, d2)
    ank = mid + (foot - mid) * .62
    s.beam(n + "c", mid, ank, 1.45, 1.45, STEEL, over=.4)
    s.box(n + "cr", ank, (1.75, 1.75, .6), STEELD, look(foot - mid))
    tipd = nrm(foot - ank)
    s.beam(n + "n1", ank, ank + (foot - ank) * .6 + out * .7, 1.0, 1.0, FACE, over=.4)
    s.beam(n + "n2", ank + (foot - ank) * .55 + out * .7, foot + tipd * .2, .6, .6, BLADE, over=.2)


def legs_r(s, P):
    for i in range(4):
        leg(s, P, 1, i)


def legs_l(s, P):
    for i in range(4):
        leg(s, P, -1, i)


# ---------------------------------------------------------------------------------------------------- the wheel
WR, WC = 21.0, V3(0, 19.0, 33.0)         # radius over the plates; centre from the thorax origin


def seg(s, name, a, R, w, pivot=None, tilt=0, spin=0):
    """One twelfth of the rim: plate, brass lip on both sides, tooth."""
    q = rot(x=a)                          # local y points outwards
    c = V3(0, R * cos(rad(a)), R * sin(rad(a)))
    b = lambda n, p, h, m, r=np.eye(3), g=0: s.box(name + n, c + q @ V3(*p), h, m, q @ r, g)  # noqa: E731
    L = (R + 1.6) * math.tan(pi / 12) + .15
    b("p", (0, 0, 0), (w, 1.7, L), STEEL)
    b("pd", (0, -1.9, 0), (w - .5, .8, L * .9), STEELD)
    for x, k in SIDE:
        b("e" + k, (x * (w + .3), -.9, 0), (.9, 2.6, L * .985), STEEL)
        b("l" + k, (x * (w + .5), -4.0, 0), (.7, .75, L * .84), BRASS)
        b("r" + k, (x * (w + 1.25), -.7, 0), (.35, .6, .6), BRASSD)
    if spin % 2 == 0:
        b("t", (0, 3.6, 0), (3.6, 2.6, 2.9), STEEL)
        b("tc", (0, 5.4, 0), (3.0, 1.0, 2.3), STEELD)


def wheel(s, P):
    with turned(s, P):
        s.beam("stalk", (0, 2, 11), WC + V3(0, -6, -10), 4.4, 3.8, STEELD)
        s.beam("stalk2", (0, -2, 11), WC + V3(0, -15, -4), 5.4, 3.0, STEEL)
        w = 8.6
        if not P["p2"]:
            with s.turn(rot(x=P["roll"]), (0, 0, 0), WC):
                for i in range(12):
                    seg(s, f"s{i}", i * 30, WR - 1.7, w, spin=0)
                s.box("axle", (0, 0, 0), (w + 2.0, 1.9, 1.9), STEEL, rot(x=45))
                for x, k in SIDE:
                    f = rot(y=90)
                    s.box("back" + k, (1.2 * x, 0, 0), (.4, 13.4, 13.4), DARK)
                    s.box("back2" + k, (1.2 * x, 0, 0), (.4, 13.4, 13.4), DARK, rot(x=45))
                    for j in range(3):
                        s.box(f"spk{k}{j}", (3.4 * x, 0, 0), (.8, 16.4, 1.3), STEELD, rot(x=60 * j + 15))
                    gear(s, "main" + k, V3((w - .6) * x, 0, 0), 6.4, 1.2, BRASS, f, 12)
                    for j, (a, d, r) in enumerate(((38, 11.2, 4.0), (128, 10.8, 4.6), (218, 11.4, 3.6), (306, 11.0, 4.2))):
                        gear(s, f"g{k}{j}", V3(5.6 * x, d * cos(rad(a)), d * sin(rad(a))), r, .9, BRASS if j % 2 else BRASSD, f @ rot(z=j * 13), 8)
                    s.box("spring" + k, (5.2 * x, -1.5, 9.8), (1.0, 3.0, 2.0), AMBER, glow=6)
                    for j in range(3):
                        s.box(f"coil{k}{j}", (6.0 * x, -3.6 + 2.1 * j, 9.8), (.8, .55, 2.6), BRASS)
        else:
            bloom(s, P, w)


def bloom(s, P, w):
    """Phase 2: four petals of three plates each, hinged at the bottom ring; the mainspring burns in the middle."""
    k = P["k"]
    op = {"atk_wind": 44, "atk_in": 54, "atk": 60, "cast": 68}.get(k, 52 + 3 * P["st"])
    base = WC + V3(0, -11, 0)
    s.drum("cup", base + V3(0, -2.6, 0), 8.6, 5.0, STEELD, k=4)
    s.drum("cupr", base + V3(0, .4, 0), 9.6, 2.0, BRASS, k=4)
    for i, yaw in enumerate((45, 135, 225, 315)):
        R = rot(y=yaw) @ rot(x=-op)       # petal's y runs up its length, its back faces out (-z)
        o = base + rot(y=yaw) @ V3(0, 0, -7.6)
        b = lambda n, p, h, m, r=np.eye(3), g=0: s.box(f"pt{i}{n}", o + R @ V3(*p), h, m, R @ r, g)  # noqa: E731
        for j, (y, z, ww, a) in enumerate(((4.6, 0, 7.2, 0), (13.4, 1.4, 8.0, 14), (21.2, 5.2, 5.6, 34))):
            q = rot(x=a)
            b(f"p{j}", (0, y, z), (ww, 4.7, 1.5), STEEL, q)
            b(f"i{j}", (0, y, z + 1.7), (ww - 1.7, 4.0, .4), BRASSD, q)
            b(f"g{j}", (0, y, z + 2.0), (ww - 4.2, 2.8, .3), DARK, q)
            for x, sd in SIDE:
                b(f"e{sd}{j}", (x * (ww - .5), y, z + 1.6), (.7, 4.7, .9), BRASS, q)
            b(f"t{j}", tuple(V3(0, y, z) + q @ V3(0, 0, -3.0)), (2.9, 2.4, 2.0), STEEL, q)
    # mainspring heart: stacked glowing coil in a cage of gears
    c = base + V3(0, 9.5, 0)
    s.box("hot", c, (4.0, 8.0, 4.0), CORE, rot(y=20), glow=15)
    for j in range(7):
        y = -8.2 + 2.7 * j
        s.box(f"hc{j}", c + V3(0, y, 0), (6.2 - .25 * abs(j - 3), .75, 6.2 - .25 * abs(j - 3)), HOT, rot(y=20 + 13 * j + P["roll"]), glow=13)
    for j in range(4):
        a = rad(90 * j + P["roll"])
        s.box(f"cage{j}", c + V3(7.2 * sin(a), 0, 7.2 * cos(a)), (.9, 9.6, .9), BRASS, rot(y=math.degrees(a)))
    gear(s, "top", c + V3(0, 10.6, 0), 9.0, 1.2, BRASS, rot(x=90, y=0) @ rot(z=P["roll"]), 12)
    s.box("topc", c + V3(0, 12.4, 0), (3.0, 1.0, 3.0), STEEL, rot(y=45))
    # egg spools pushed out like ribs
    for x, k2 in SIDE:
        for j, (y, z, a) in enumerate(((-1.0, -5, 12), (-5.5, 3, -14), (1.5, 8, 26))):
            m = V3(x * 18.5, WC[1] + y - 7, WC[2] + z)
            q = rot(z=90 + a * x)
            s.beam(f"arm{k2}{j}", base + V3(5 * x, -2, z * .4), m, 1.5, 1.5, STEELD)
            s.drum(f"egg{k2}{j}", m, 4.0, 7.4, BRASS, q, k=4)
            for t in range(8):
                ta = 2 * pi * t / 8
                s.box(f"egt{k2}{j}{t}", m + q @ V3(4.1 * sin(ta), 0, 4.1 * cos(ta)), (.75, 3.6, .75), BRASSD, q @ rot(y=math.degrees(ta)))
            s.box(f"egc{k2}{j}", m, (1.3, 5.6, 1.3), AMBER, q, glow=8)


if __name__ == "__main__":
    make(ID, "02_rustwood.yml", SCALE, {f"{ID}_body_rm": trunk, f"{ID}_legr_rm": legs_r, f"{ID}_legl_rm": legs_l, f"{ID}_wheel_rm": wheel}, FRAMES, pose)
