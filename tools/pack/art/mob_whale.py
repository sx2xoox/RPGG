#!/usr/bin/env python3
"""The Dune Whale: a dune that swims (docs/modules/mob_remake.md §10.11).

    python3 tools/pack/art/mob_whale.py && python3 tools/pack/art/mob_finish.py dune_whale

Concept: docs/concepts/bosses/10_sandwhale_*.webp. It swims half under the sand; the strike pose is the breach, the cast
pose lies stranded with a flat back people can walk on (WhaleRule). Phase 2: the hide splits and pours sand.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import IRON, make, mottle
from mob_round import SIDE, V3, flat, hx, look, noise, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID = "dune_whale"
SCALE = 2.4
SWING = ["atk_wind", "atk_in"]
FRAMES = ["", "a", "b", "atk", "cast", *SWING, "p2", "p2_a", "p2_b", "p2_atk", "p2_cast", *("p2_" + x for x in SWING)]

SANDS = [hx(c) for c in ("b98a45", "cfa257", "e0b96b", "edcb82")]
BANDS = [hx(c) for c in ("a9683a", "bd7d49", "c98e58")]
WHITE = [hx(c) for c in ("9f9a92", "bdb8ae", "d6d1c6", "e6e2d8")]
WOOD = mottle(["5a4531", "755c42", "8f7355", "a88b69"], seed=70, f=.35, top=.1)
GUM = mottle(["3a1416", "54201f", "6e2d2a"], seed=71, f=.2)
TOOTH = mottle(["b8b2a6", "d4cfc2", "ebe7da"], seed=72, f=.4)
GLASS = mottle(["b9bcb2", "d3d5ca", "ebebe0", "fbfaf0"], seed=73, f=.35, top=.12)
LIT = mottle(["ffd59a", "ffe9c0", "fff7e2"], seed=74, f=.3)
FALL = mottle(["c08d3c", "dba950", "eec573"], seed=75, f=.5)
CLOTH = mottle(["6f6557", "8b8070", "a69a87"], seed=76, f=.4)
BLACK, GLINT = flat("171311"), flat("f4efe2")


def pick(t, cols):
    i = np.clip(t, 0, .999) * (len(cols) - 1)
    lo = i.astype(int)
    return np.array(cols)[lo] * (1 - (i - lo))[:, None] + np.array(cols)[lo + 1] * (i - lo)[:, None]


def dune(z0=0.0, belly=-9.0, pleat=False):
    """Hide in the frame of the spine: sand on top, laid bands along the flank, a white belly with folds. y 0 is the spine."""
    def f(p, n):
        q = p + V3(0, 0, z0)
        wob = 7 * (noise(q * V3(.3, 1, 1), .05, 77) - .5) + 2.2 * np.sin(q[:, 2] * .11)
        y = p[:, 1] + wob
        g = noise(q * V3(1, 1, .45), .30, 78)
        c = pick(.10 + .62 * g + .22 * (n[1] > .5) + .10 * np.clip(y / 30, -1, 1), SANDS)
        s = np.sin(y * .62 + 1.2 * noise(q, .06, 79))
        band = (s > .52) & (y < 14) & (y > belly) & (abs(n[1]) < .75)
        c = np.where(band[:, None], pick(.15 + .7 * g, BANDS), c)
        w = pick(.15 + .55 * g + .25 * np.clip((belly - y) / 14, 0, 1), WHITE)
        if pleat:
            fold = np.abs(np.sin((p[:, 1] * .9 + p[:, 2] * .28))) < .28
            w = np.where(fold[:, None], w * .82 + np.array(BANDS[2]) * .12, w)
        return np.where((y < belly)[:, None], w, c)
    return f


# stations along the spine: z behind the eye, half width, half height
NOSE, CHEST, MID, AFT, STOCK, TIP = -80.0, 0.0, 66.0, 112.0, 176.0, 204.0


def spine(fr):
    """Height of the spine at a station and where that station is; poses bend the whole animal."""
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    z = np.array([NOSE, CHEST, MID, AFT, STOCK, TIP + 60])
    if k in ("atk", "atk_in"):                                    # out of the sand
        t = {"atk": 1, "atk_in": .55}[k]
        ang = np.array([-34, -52, -66, -58, -40]) * t              # slope of each stretch, + = nose down
        ys = {"atk": 104, "atk_in": 50}[k]
        pts = [V3(0, ys, 6)]
        for i in range(1, 5):
            L = z[i + 1] - z[i]
            pts.append(pts[-1] + L * V3(0, sin(rad(ang[i])), cos(rad(ang[i]))))
        L = z[1] - z[0]
        pts.insert(0, pts[0] - L * V3(0, sin(rad(ang[0])), cos(rad(ang[0]))))
    else:
        base = {"": 15, "a": 15, "b": 15, "cast": 17, "atk_wind": -4}[k]
        ph = {"a": 0, "b": pi}.get(k)
        dy = [0] * 6 if ph is None else [3.5 * sin(ph + .9 * i) * (1 + .25 * i) for i in range(6)]
        drop = [0, 0, 0, -1.5, -5, -7] if k != "cast" else [-2, 0, 3, -1, -14, -18]
        pts = [V3(0, base + dy[i] + drop[i] * 1.0, z[i]) for i in range(6)]
        if k == "atk_wind":
            pts[0] = pts[0] - V3(0, 8, 0)
    gape = {"atk": 30, "atk_in": 16, "cast": 7}.get(k, 0) + (5 if p2 and k not in ("atk",) else 0)
    return dict(p2=p2, k=k, pts=pts, gape=gape, st={"a": 1, "b": -1}.get(k, 0))


def seg(s, P, i):
    a, b = P["pts"][i], P["pts"][i + 1]
    r = look(b - a)
    return s.turn(r, (0, 0, 0), a)                   # local +z runs back along the spine, y up


def local(s, name, c, h, paint, r=np.eye(3), **kw):
    """Painted in the segment's frame, so bands run on from box to box."""
    base = s.base
    s.box(name, c, h, lambda p, n: paint((p - base[1]) @ base[0], n @ base[0]), r, **kw)


def hull(s, name, z0, z1, w0, h0, w1, h1, off, belly=-9.0, pleat=False, steps=1):
    """A stretch of body: stepped plates, crossed boxes for a rounded section."""
    f = dune(off, belly, pleat)
    for j in range(steps):
        t = (j + .5) / steps
        w, h = w0 + (w1 - w0) * t, h0 + (h1 - h0) * t
        c, L = z0 + (z1 - z0) * t, (z1 - z0) / steps / 2
        local(s, f"{name}{j}m", (0, 0, c), (w, h * .72, L + .6), f)
        local(s, f"{name}{j}t", (0, h * .82, c), (w * .74, h * .14, L + .4), f)
        local(s, f"{name}{j}u", (0, h * .97, c + 1), (w * .48, h * .07, L * .92), f)
        local(s, f"{name}{j}b", (0, -h * .84, c), (w * .80, h * .16, L + .5), f)


def shard(s, n, z, y, h, P, x=0.0, lean=20, w=None):
    """Old lightning in the back: a blade of glass, thicker at the foot, chipped along its rear edge."""
    w = w or h * .17
    r = rot(x=lean, z=-x * 1.1)
    n = n + "p" * P["p2"]                  # a box keeps the paint of its first frame
    p, g = (LIT, 13) if P["p2"] else (GLASS, 3)
    o = V3(x, y, z)
    for i, (a, b, zz, k) in enumerate(((0, .52, 0, 1), (.30, .78, .5, .72), (.6, 1.0, .9, .42))):
        s.box(f"{n}{i}", o + r @ V3(0, h * (a + b) / 2, w * zz), (w * .42 * (1 - .22 * i), h * (b - a) / 2, w * k), p, r, g)
    s.box(n + "e", o + r @ V3(0, h * .3, w * 1.25), (w * .3, h * .22, w * .4), p, r @ rot(x=16), g)
    s.box(n + "s", o, (w * .9, 1.6, w * 1.9), flat("ffe6b8") if P["p2"] else SANDP, r, 9 if P["p2"] else 0)


SANDP = mottle(["b98a45", "cfa257", "e0b96b"], seed=80, f=.3)


# ---------------------------------------------------------------------------------------------------- head
CUTS = (0, 4, 9, 15, 23, 34, 49, 86)


def girth(z):
    """Half width of the head ``z`` behind the nose, and how full its section is there (0..1): a round snout."""
    u = math.sqrt(max(0, 1 - (1 - min(1, (z + 5) / 58)) ** 2))
    return 10 + 22.4 * u, min(1, (z + 7) / 82) ** .72


def skull(s, P):
    f = dune(NOSE, belly=-5)
    with seg(s, P, 0):
        with s.turn(rot(x=P["gape"] * .55), (0, 0, 0), V3(0, 4, 74)):
            o = -74                                                 # local z of the nose, hinge at 0
            for i in range(len(CUTS) - 1):
                z0, z1 = CUTS[i], CUTS[i + 1]
                c, L = o + (z0 + z1) / 2, (z1 - z0) / 2
                w, u = girth((z0 + z1) / 2)
                top = 2.5 + 21 * u                                  # the brow runs down to the snout
                local(s, f"h{i}", (0, (top - 11) / 2, c), (w, (top + 11) / 2, L + .5), f)
                local(s, f"g{i}", (0, -1.5, c), (w + .7, 5 + 4 * u, L + .3), f)
                local(s, f"k{i}", (0, (top - 11) / 2 + 1, c), (w * .9, (top + 11) / 2 + 1.3 * u, L + .4), f)
                local(s, f"i{i}", (0, top + 2.4 * u, c + .5), (w * .82, 3.4 * u, L + .4), f)
                local(s, f"j{i}", (0, top + 5.8 * u, c + 1), (w * .56, 2.4 * u, L + .3), f)
            w = girth(1)[0]
            local(s, "lip", (0, -2.2, o - 1.0), (w * .78, 5.4, 1.8), f)
            s.box("gum", (0, -10.6, o + 32), (20, 1.6, 30), GUM)
            for i in range(11):
                for x, sd in SIDE:
                    s.box(f"t{sd}{i}", ((girth(3 + 5.6 * i)[0] - 4.2) * x, -10.6 - .5 * (i % 2), o + 3 + 5.6 * i), (1.5, 2.2, 1.7), TOOTH)
            for i in range(5):
                s.box(f"tf{i}", (-8 + 4 * i, -10.8 - .5 * (i % 2), o + 4.2), (1.7, 2.3, 1.4), TOOTH)
            for x, sd in SIDE:
                e = V3(32.2 * x, 1, 2)
                s.box("ea" + sd, e, (.8, 5.6, 6.8), mottle(["9c6a38", "b98149"], seed=81))
                s.box("eb" + sd, e + V3(.8 * x, 0, 0), (.7, 3.9, 5.0), SANDP)
                s.box("ec" + sd, e + V3(1.4 * x, 0, 0), (.6, 2.3, 3.4), BLACK)
                s.box("ed" + sd, e + V3(1.9 * x, .7, -1), (.4, .9, 1.0), GLINT, glow=6)
                s.box("ee" + sd, e + V3(1.6 * x, 3.2, 0), (1.0, 1.0, 5.4), mottle(["9c6a38", "b98149"], seed=81), rot(x=4))
        for i, (z, h) in enumerate(((50, 9), (63, 14))):
            shard(s, f"s{i}", z, 29, h, P)


def jaw(s, P):
    f = dune(NOSE, belly=60, pleat=True)
    with seg(s, P, 0):
        with s.turn(rot(x=-P["gape"]), (0, 0, 0), V3(0, -3, 74)):
            o = -74
            for i in range(len(CUTS) - 1):                          # the chin sweeps up to the lip
                z0, z1 = max(2, CUTS[i]), CUTS[i + 1]
                w, u = girth((z0 + z1) / 2)
                w, h = w - 1.6, 11.0 + 10.6 * u
                c, L = o + (z0 + z1) / 2, (z1 - z0) / 2
                local(s, f"j{i}", (0, -3.4 - h / 2, c), (w, h / 2, L + .5), f)
                local(s, f"k{i}", (0, -2.4 - h - 1.6 * u, c + 1), (w * .78, 1.9 * u, L + .3), f)
                local(s, f"l{i}", (0, -2.4 - h - 4.6 * u, c + 2), (w * .5, 1.5 * u, L + .2), f)
            s.box("gum", (0, -2.2, o + 32), (15.5, 1.2, 27), GUM)
            for i in range(10):
                for x, sd in SIDE:
                    s.box(f"t{sd}{i}", ((girth(5 + 5.2 * i)[0] - 5.6) * x, .2 + .5 * (i % 2), o + 5 + 5.2 * i), (1.4, 2.4, 1.6), TOOTH)
            for i in range(4):
                s.box(f"tf{i}", (-7.5 + 5 * i, .2 + .5 * (i % 2), o + 3.4), (1.5, 2.4, 1.3), TOOTH)


# ---------------------------------------------------------------------------------------------------- body
def split(s, n, P, z, w, h):
    """Where the hide has burst: light inside, sand running out of it."""
    if not P["p2"]:
        return
    for i, (k, a) in enumerate(((1.012, .3), (.99, .75))):
        s.box(f"{n}g{i}", (0, 1, z), (w * k, h * (.76 if i == 0 else .98), 1.4 + i), LIT if i == 0 else mottle(["7c3f22", "a8592c"], seed=82), glow=14 - 6 * i)
    way = s.base[0].T @ V3(0, -1, 0)
    for x, sd in SIDE:
        for i in range(3):
            t = {"a": .15, "b": -.15}.get(P["k"], 0) * (1 if i % 2 else -1)
            L = h * (1.0 + .35 * i) * (1 + t)
            a = V3((w + 1.4 + .5 * i) * x, h * (.45 - .2 * i), z - 3 + 3 * i)
            s.beam(f"{n}f{sd}{i}", a, a + way * L, 2.2 - .3 * i, 1.1, FALL, over=0)
            for j in range(2):
                s.box(f"{n}c{sd}{i}{j}", a + way * (L + 3 + 5 * j) + V3(.6 * j, 0, .7 * j), (.9, 1.1, .8), FALL)


def chest(s, P):
    with seg(s, P, 1):
        gap = 4 if P["p2"] else 0
        hull(s, "c", -4, 66 - gap, 33.5, 31, 33, 31, CHEST)
        for i, (z, h, x) in enumerate(((8, 24, 0), (27, 33, 0), (41, 15, 4), (52, 39, 0))):
            shard(s, f"s{i}", z, 30, h, P, x)
        split(s, "p", P, 65, 32, 29)
        sw = {"a": 14, "b": -10, "atk": -34, "atk_in": -16, "cast": 20, "atk_wind": 24}.get(P["k"], 0)
        for x, sd in SIDE:                                          # oar fins
            q = rot(z=-34 * x) @ rot(y=-(28 + sw) * x)
            o = V3(33 * x, -6, 20)
            s.box("fr" + sd, o + q @ V3(3 * x, 0, 0), (7, 4.6, 8.5), SANDP, q)
            s.box("fs" + sd, o + q @ V3(11 * x, 0, 0), (4, 3.4, 7.6), mottle(["a9683a", "bd7d49"], seed=83), q)
            for j, (z, L, y) in enumerate(((-5.8, 19, 0), (-2, 23, .5), (2, 25, 0), (6, 21.5, .5))):
                s.box(f"ft{sd}{j}", o + q @ V3((13 + L) * x, y, z), (L, 1.5, 2.1), WOOD, q)
            s.box("fb" + sd, o + q @ V3(26 * x, .4, 0), (1.4, 2.0, 8.6), IRON, q)


def mid(s, P):
    with seg(s, P, 2):
        gap = 3 if P["p2"] else 0
        hull(s, "m", 0 + gap, 46 - gap, 31, 29.5, 27.5, 27, MID, steps=2)
        for i, (z, h, x) in enumerate(((9, 27, 0), (22, 14, -4), (30, 25, 0), (42, 17, 0))):
            shard(s, f"s{i}", z, 28 - .05 * z, h, P, x)
        split(s, "p", P, 44.5, 26.5, 25)
        # what is left of a caravan that camped on it
        q = rot(y=20)
        o = V3(14, 28, 16)
        for x, sd in SIDE:
            s.box("tn" + sd, o + q @ V3(3.4 * x, 3.4, 0), (.7, 5.6, 7), CLOTH, q @ rot(z=36 * x))
        s.box("tp", o + q @ V3(0, 7.2, 0), (.6, .6, 8.2), WOOD, q)
        for i in range(3):
            s.drum16(f"jr{i}", o + V3(3 + 5 * (i % 2), .8, 13 + 3.6 * i), 2.3, 2.6, mottle(["5e3120", "7c4530"], seed=84))


def aft(s, P):
    with seg(s, P, 3):
        hull(s, "a", 0, 64, 25.5, 25, 13.5, 13, AFT, steps=3)
        for i, (z, h) in enumerate(((8, 15), (21, 12), (33, 9), (43, 7), (53, 5))):
            shard(s, f"s{i}", z, 24 - .19 * z, h, P)


def fluke(s, P):
    k = P["k"]
    tip = {"a": -14, "b": 14, "atk": 24, "atk_wind": -18, "cast": 0}.get(k, 0)
    with seg(s, P, 4):
        hull(s, "k", 0, 26, 11, 11, 8.2, 7.6, STOCK, steps=2)
        with s.turn(rot(x=-tip), (0, 0, 0), V3(0, 0, 24)):
            f = dune(TIP, belly=-60)
            local(s, "r", (0, 0, 5), (9, 4.6, 8), f)
            for x, sd in SIDE:
                for j in range(6):
                    q = rot(y=(18 + 11.5 * j) * x)
                    L = 25 - 1.3 * j + (2 if j == 4 else 0)
                    local(s, f"b{sd}{j}", V3(4 * x, .3 * (j % 2), 6) + q @ V3(0, 0, L), (3.4, 2.4 - .16 * j, L), f, q)
                    local(s, f"e{sd}{j}", V3(4 * x, .3 * (j % 2), 6) + q @ V3(0, 0, 2 * L + 1.2), (2.2, 1.5, 2.0), f, q)


def ridge(s, P):
    """All that shows while it is under: the glass and the sand it lifts."""
    st = P["st"]
    for i in range(9):
        z = -44 + 22 * i
        y = 2.5 * sin(i * 1.1 + st * 1.2)
        h = 13 + 19 * math.exp(-((i - 3.4) / 2.3) ** 2)
        shard(s, f"s{i}", z, y - 1, h, P)
        for j in range(3):
            w = (19 + 5 * j) * (1 - .075 * i)
            s.box(f"d{i}{j}", (0, y * .4 - 1.2 - 1.2 * j, z), (w, 2.6, 12.5), SANDP, rot(y=5 * (-1) ** (i + j)))
    for i in range(4):
        for x, sd in SIDE:
            s.box(f"w{sd}{i}", ((14 + 6 * i) * x, .4, -50 + 10 * i), (6.5, 2.4 - .3 * i, 4), SANDP, rot(y=-38 * x, z=8 * x))


if __name__ == "__main__":
    n = lambda x: f"{ID}_{x}_rm"  # noqa: E731
    make(ID, "08_world_bosses.yml", SCALE, {n("skull"): skull, n("jaw"): jaw, n("chest"): chest, n("mid"): mid, n("aft"): aft, n("fluke"): fluke}, FRAMES, spine, texel=.55)
    make("dune_whale_ridge", "08_world_bosses.yml", SCALE, {"dune_whale_ridge_rm": ridge}, ["", "a", "b", "atk", "cast"], spine, phases=(), texel=.55)
