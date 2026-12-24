#!/usr/bin/env python3
"""The Glass Tailor and its reflections (docs/modules/mob_remake.md §10.16).

    python3 tools/pack/art/mob_tailor.py && python3 tools/pack/art/mob_finish.py rift_mirror_tailor

Concept: docs/concepts/bosses/15_glass_tailor_*.webp at three times a player. Phase 2: a second tailor stands half a step
behind the first, and the two share one great pair of shears. The reflections (tailor_reflection) are that second one alone.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import make, mottle
from mob_round import SIDE, V3, flat, hx, look, noise, rot

sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians
ID, F, SCALE = "rift_mirror_tailor", "12_rift_guardians.yml", 2.8
SWING = ["atk_wind", "atk_in"]
ONE = ["", "a", "b", "atk", "cast", *SWING]
FRAMES = [*ONE, *("p2" + ("_" + x if x else "") for x in ONE)]

CLOTH = mottle(["40141f", "5c1d2c", "742838", "8a3646"], seed=90, f=.45, top=.12)
CUSH = mottle(["4a121e", "6f1c2c", "8e2a3b"], seed=91, f=.5, top=.2)
JOINT = mottle(["1d1a1e", "2c282d", "3b363c"], seed=92, f=.7, top=.16)
STEEL = mottle(["55525e", "6f6c79", "8a8795"], seed=93, f=.6, top=.12)
EDGE = mottle(["c9cbd4", "e6e8ee", "ffffff"], seed=94, f=.8, top=.1)
PIN, THREAD = mottle(["8a8a90", "b4b5bb", "d2d3d8"], seed=95, f=.9, top=.2), flat("17131a")


K = [1.0]                                                       # the reflections are drawn smaller


def ruled(c, r):
    """Tape: a mark every so often along its length."""
    k = K[0]

    def paint(p, n):
        q = (p / k - c) @ r
        return np.where((((q[:, 1] + 50) % 2.4 < .75) & (q[:, 0] > -.2))[:, None], hx("2b2416"), hx("d9a92e") * (.93 + .12 * noise(p, .5, 3))[:, None])
    return paint


def pane(c, h, r, ghost=False):
    """Glass with a ground edge and slanting light in it."""
    big = K[0]
    e, a, b, l = (hx(x) for x in (("dcebea", "8fb0b4", "a9c6c8", "c4dbdb") if ghost else ("d3dedd", "8b9999", "a2afaf", "bcc8c7")))

    def paint(p, n):
        q = (p / big - c) @ r
        k = int(np.argmax(np.abs(n @ r)))
        o = [i for i in range(3) if i != k]
        w = (q[:, o[0]] * .8 + q[:, o[1]] + q[:, k] * .3 + 90) % 9
        out = np.where((w < 2.6)[:, None], b, a)
        out = np.where((noise(q, .3, 7) > .62)[:, None], b, out)
        out = np.where((w < 1.5)[:, None], l, out)
        for i in o:
            if h[i] > 1.4:
                out = np.where((h[i] - np.abs(q[:, i]) < .8 / big)[:, None], e, out)
        return out
    return paint


def glass(s, n, c, h, r=None, ghost=False):
    r = rot() if r is None else r
    s.box(n, c, h, pane(c, h, r, ghost), r, 1 if ghost else 0)


def seam(s, n, a, b, q, m=5):
    """Black stitches from a to b, lying in the face whose normal is q's -z."""
    a, b = V3(*a), V3(*b)
    s.beam(n, a, b, .32, .3, THREAD, over=0)
    d = look(b - a)
    for i in range(m):
        s.box(f"{n}s{i}", a + (b - a) * (i + .5) / m, (.32, 1.05, .3) if abs(q @ d[:, 1])[2] < .5 else (1.05, .32, .3), THREAD, d)


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    lean = {"atk_wind": 9, "atk_in": -12, "atk": -24, "cast": 4}.get(k, -3 if p2 else 0)
    tw = {"atk_wind": 24, "atk_in": -14, "atk": -26, "cast": 0}.get(k, 4 * st)
    low = {"atk": 6, "atk_wind": 2, "atk_in": 3}.get(k, 0) + (1.5 if p2 else 0)
    return dict(p2=p2, k=k, st=st, R=rot(x=lean, y=tw, z=1.6 * st), O=V3(0, 52 - low + .7 * abs(st), {"atk": -4, "atk_wind": 3}.get(k, 0)))


HIP = V3(0, 52, 0)


def T(P, q):
    return P["O"] + P["R"] @ (V3(*q) - HIP)


def second(P):
    """The one behind: half a step back and to its right, turned a little away."""
    d = {"atk": 7, "atk_wind": -6, "cast": 10}.get(P["k"], 0)
    return {**P, "p2": False, "R": rot(y=13 + d, z=-5) @ P["R"], "O": P["O"] + V3(9.5, -.5, 8)}


def bend(a, b, l1, l2, to):
    """Elbow or knee between a and b."""
    d = b - a
    L = min(np.linalg.norm(d), l1 + l2 - .2)
    d = d / np.linalg.norm(d)
    x = (l1 * l1 - l2 * l2 + L * L) / (2 * L)
    to = V3(*to) - d * (V3(*to) @ d)
    return a + d * x + to / np.linalg.norm(to) * math.sqrt(max(0, l1 * l1 - x * x)), a + d * L


def torso(s, P, g=False):
    q = P["R"]
    n = "g" if g else ""
    glass(s, n + "ch", T(P, (0, 78.8, 0)), (11.4, 6.6, 6.0), q, g)
    glass(s, n + "ri", T(P, (0, 68.3, 0)), (8.6, 4.4, 5.2), q, g)
    glass(s, n + "wa", T(P, (0, 60.2, 0)), (6.6, 4.0, 4.4), q, g)
    glass(s, n + "pe", T(P, (0, 52.2, 0)), (8.6, 4.3, 5.4), q, g)
    glass(s, n + "ne", T(P, (0, 86.4, 0)), (4.0, 1.6, 3.6), q, g)
    for i, (a, b, m) in enumerate((((-.5, 85, -6.2), (-.5, 73, -6.2), 6), ((10.5, 72.6, -6.0), (2, 72.6, -6.0), 5), ((8, 55, -5.6), (2.4, 48.6, -5.6), 4), ((-8, 55, -5.6), (-2.4, 48.6, -5.6), 4), ((0, 85, 6.2), (0, 73, 6.2), 6), ((0, 56, 5.6), (0, 48.6, 5.6), 4))):
        seam(s, f"{n}se{i}", T(P, a), T(P, b), q, m)
    if not g:                                                    # half a coat, on the figure's left
        for i, (x, w, y0, y1) in enumerate(((-3.2, 2.0, 85.6, 58), (-6.8, 2.0, 85.8, 55.5), (-10.4, 2.0, 85.6, 58.5))):
            for z in (-1, 1):
                k = 0 if z < 0 else (2.4 if i != 1 else -1)
                s.box(f"ct{i}{z}", T(P, (x, (y0 + y1 + k) / 2, 6.7 * z)), (w - .02 * i, (y0 - y1 - k) / 2, .75), CLOTH, q)
            s.box(f"cr{i}", T(P, (x - .4, 56.4 + (i % 2) * -2, -6.7)), (.9, 2.6, .7), CLOTH, q)
        s.box("cb", T(P, (-1.0, 74, 6.6)), (1.4, 11.5, .7), CLOTH, q)
        for i in range(5):
            s.box(f"cs{i}", T(P, (-12.4, 71.4 + (i % 2) * 1.2, -5.0 + 2.5 * i)), (.75, 14.0 - (i % 2) * 1.2, 1.35), CLOTH, q)
        s.box("cu", T(P, (-6.6, 86.0, 0)), (6.2, .8, 7.2), CLOTH, q)
        s.beam("cl", T(P, (-1.6, 84.5, -7.4)), T(P, (-5.4, 60, -7.5)), 1.1, .5, CUSH)
        seam(s, "cse", T(P, (-12.0, 70.5, -7.5)), T(P, (-6.0, 71.5, -7.5)), q, 4)
        seam(s, "csf", T(P, (-12.0, 73, 7.5)), T(P, (-.5, 72, 7.5)), q, 7)


def head(s, P, g=False):
    n = "g" if g else ""
    tilt = {"cast": 14, "atk_wind": 8, "atk": -8}.get(P["k"], 3 * P["st"]) + (-9 if g else 0)
    q = P["R"] @ rot(z=tilt, x={"atk": 18}.get(P["k"], 0))
    c = T(P, (0, 88, 0))
    s.drum(n + "h0", c + q @ V3(0, 4.6, 0), 6.9, 3.3, CUSH, q @ rot(y=22.5))
    s.drum(n + "h1", c + q @ V3(0, 8.3, 0), 5.6, 1.0, CUSH, q @ rot(y=22.5))
    s.drum(n + "h2", c + q @ V3(0, 1.3, 0), 5.6, .8, CLOTH, q @ rot(y=22.5))
    for i in range(8):                                           # quilting
        r = q @ rot(y=45 * i)
        s.box(f"{n}hq{i}", c + r @ V3(0, 4.8, -6.6), (.4, 3.2, .5), CLOTH, r)
    for i, (y, x, L) in enumerate(((0, 8, 6.2), (62, 40, 5.6), (-58, 42, 5.8), (20, 52, 4.8), (140, 38, 5.6), (-140, 46, 5.4), (-22, 28, 6.4), (95, 62, 4.8), (-96, 64, 5.0))):
        r = q @ rot(y=y) @ rot(x=-x)
        a = c + V3(0, 0, 0) + q @ V3(0, 5.2, 0) + r @ V3(0, 4.6, 0)
        s.beam(f"{n}pi{i}", a, a + r @ V3(0, L, 0), .5, .5, PIN)
        s.box(f"{n}pk{i}", a + r @ V3(0, L + .5, 0), (1.0, 1.0, 1.0), PIN if i % 3 else EDGE, r)
    # the tape round the neck and down the front
    t = P["R"]
    for i, (x, z, w, y, tz) in enumerate(((0, 6.6, 7.6, 87.2, 0), (0, -6.8, 5.0, 85.4, 0), (6.9, 0, 6.6, 87.0, 90), (-6.9, 0, 6.6, 87.0, 90))):
        r = t @ rot(y=tz) @ rot(z=90)
        s.box(f"{n}tn{i}", T(P, (x, y, z)), (1.35, w, .75), ruled(T(P, (x, y, z)), r), r)
    sw = P["st"] * 5 + {"atk": 26, "atk_wind": -16, "cast": 6}.get(P["k"], 0)
    for x, L, e in ((8.0, 57, 0), (-8.6, 47, 1)):
        p = T(P, (x * .92, 86.6, -7.0))
        s.box(f"{n}tk{e}", p, (1.7, 2.0, .9), ruled(p, t), t)
        for j in range(8):
            d = V3(.05 * x / 8 + .06 * sin(j * 1.3 + e), -1, -.03 + sin(rad(sw)) * (j / 8))
            b = p + d / np.linalg.norm(d) * L / 8
            zz = look(b - p) @ rot(x=90)
            s.box(f"{n}ta{e}{j}", (p + b) / 2, (1.45, L / 16 + .35, .45), ruled((p + b) / 2, zz), zz)
            p = b
        s.box(f"{n}te{e}", p, (1.5, .9, .5), PIN, zz)


def legs(s, P, g=False):
    k, st = P["k"], P["st"]
    n = "g" if g else ""
    spread = {"atk": 1, "atk_wind": .6, "atk_in": .8}.get(k, 0)
    base = V3(9.5, 0, 9) if g is True else V3(0, 0, 0)
    for x, d in SIDE:
        hip = T(P, (5.0 * x, 49, 0))
        f = V3((6.6 + 4 * spread + (1.5 if P["p2"] or g else 0)) * x, 6.2 + (3.6 if st * x < 0 else 0), -8 * st * x + 9 * x * spread * (-1) + 1) + base
        kn, f = bend(hip, f, 21, 21, (.1 * x, 0, -1))
        for i, (a, b, w) in enumerate(((hip, kn, 3.5), (kn, f, 2.7))):
            q = look(b - a) @ rot(x=90)
            L = np.linalg.norm(b - a) / 2 - (1.0 if i == 0 else 1.6)
            glass(s, f"{n}l{d}{i}", (a + b) / 2 + (V3(0, 1, 0) if i == 0 else V3(0, 0, 0)), (w, L, w * .95), q, g)
            if (i + (x > 0)) % 2 == 0:
                m = (a + b) / 2 + q @ V3(0, 0, w + .1) * (1 if (q @ V3(0, 0, 1))[2] < 0 else -1)
                seam(s, f"{n}ls{d}{i}", m + q @ V3(-w, 0, 0), m + q @ V3(w, 0, 0), q, 3)
        s.box(f"{n}k{d}", kn, (2.6, 1.7, 2.6), JOINT, look(f - kn) @ rot(x=90))
        s.box(f"{n}an{d}", f, (2.0, 1.4, 2.0), JOINT)
        glass(s, f"{n}f{d}", f + V3(0, -3.6, -3.2), (3.2, 2.5, 6.6), None, g)
        glass(s, f"{n}e{d}", f + V3(0, -2.2, 1.0), (3.1, 2.4, 3.0), None, g)


def arm(s, n, a, h, to, q, sleeve=False, g=False, grip=None):
    """Upper arm, elbow, forearm, hand; the hand's block follows the shears."""
    e, h = bend(a, h, 22, 21, to)
    u, v = look(e - a) @ rot(x=90), look(h - e) @ rot(x=90)
    glass(s, n + "s", a, (3.4, 3.6, 3.5), u if sleeve else q, g)
    glass(s, n + "u", a + (e - a) * .56, (2.4, 7.6, 2.4), u, g)
    s.box(n + "e", e, (2.5, 2.0, 2.5), JOINT, u)
    glass(s, n + "f", e + (h - e) * .50, (2.3, 7.8, 2.3), v, g)
    s.box(n + "w", h + (e - h) * .10, (1.8, 1.2, 1.8), JOINT, v)
    glass(s, n + "h", h - v @ V3(0, 0, 0), (3.2, 3.3, 3.0), v if grip is None else grip, g)
    if sleeve:
        s.box(n + "c0", a + (e - a) * .02 + q @ V3(0, .6, 0), (4.3, 4.4, 4.4), CLOTH, u)
        s.box(n + "c1", a + (e - a) * .36, (3.6, 5.4, 3.6), CLOTH, u)
        for i in range(4):
            r = u @ rot(y=90 * i)
            for j in (-1, 1):
                s.box(f"{n}cc{i}{j}", a + (e - a) * (.64 + .04 * ((i + j) % 3)) + r @ V3(1.8 * j, 0, -3.1), (1.3, 2.4, .5), CLOTH, r)
        for j in range(4):
            r = u @ rot(y=90 * j)
            seam(s, f"{n}cd{j}", a + (e - a) * .38 + r @ V3(-3, 0, -3.8), a + (e - a) * .38 + r @ V3(3, 0, -3.8), r, 3)
    return h


def shears(s, n, c, q, ang=8, k=1.0):
    """Pivot at c; blades down q's -y, opening sideways."""
    s.box(n + "p", c, (1.8 * k, 1.8 * k, 1.5 * k), JOINT, q)
    s.box(n + "o", c, (.9 * k, .9 * k, 1.9 * k), EDGE, q)
    for x in (-1, 1):
        r = q @ rot(z=ang * x)
        z = .45 * x * k
        for j, (w, y, l) in enumerate(((2.0, -4.6, 3.4), (2.2, -10.4, 3.4), (1.9, -15.6, 2.8), (1.4, -20, 2.4), (.8, -23.4, 1.8))):
            s.box(f"{n}b{x}{j}", c + r @ (V3((1.0 + (2.2 - w) * .8) * x * -1 + 1.5 * x, y, z) * k), (w * k, l * k, .5 * k), STEEL, r)
            s.box(f"{n}g{x}{j}", c + r @ (V3(-.6 * x + (2.2 - w) * .1 * x, y, z) * k), (.45 * k, l * k, .62 * k), EDGE, r)
        h = q @ rot(z=(ang + 10) * x)
        pts = [(0, 1, 0), (-1.4, 5, 0), (-4.6, 8, 0), (-5.2, 13, 0), (-2.6, 15.6, 0), (.4, 14, 0), (.4, 8, 0), (-1.4, 5, 0)]
        for j in range(7):
            a, b = (c + h @ (V3(p[0] * -x, p[1], z) * k) for p in pts[j:j + 2])
            s.beam(f"{n}r{x}{j}", a, b, .95 * k, .95 * k, JOINT, over=.5 * k)


def hands(P):
    """(right hand, its shears' frame, opening), (left ...)."""
    k, st = P["k"], P["st"]
    t = P["R"]
    if k == "atk":
        return (T(P, (4, 62, -27)), rot(z=-62) @ rot(x=78), 24), (T(P, (-8, 60, -27)), rot(z=62) @ rot(x=78), 24)
    if k == "atk_wind":
        return (T(P, (24, 84, 9)), t @ rot(x=150, z=-16), 20), (T(P, (-25, 82, 7)), t @ rot(x=150, z=16), 20)
    if k == "atk_in":
        return (T(P, (16, 74, -22)), t @ rot(x=100, z=-14), 26), (T(P, (-17, 72, -22)), t @ rot(x=100, z=14), 26)
    if k == "cast":
        return (T(P, (29, 78, -16)), t @ rot(x=128, z=-34), 15), (T(P, (-29, 78, -16)), t @ rot(x=128, z=34), 15)
    return (T(P, (23, 43, -2 - 5 * st)), t @ rot(z=6, x=-4 - 6 * st), 7), (T(P, (-23, 43, -2 + 5 * st)), t @ rot(z=-6, x=-4 + 6 * st), 7)


def arms(s, P):
    if P["p2"]:
        return great(s, P)
    (r, rq, ro), (l, lq, lo) = hands(P)
    h = arm(s, "r", T(P, (14.6, 81.6, 0)), r, (.5, 0, 1), P["R"], grip=rq)
    shears(s, "sr", h + rq @ V3(0, -13, 0), rq, ro)
    h = arm(s, "l", T(P, (-14.6, 81.6, 0)), l, (-.5, 0, 1), P["R"], True, grip=lq)
    shears(s, "sl", h + lq @ V3(0, -13, 0), lq, lo)


def great(s, P):
    """Phase 2: one great pair; the second one's hand is on it as well."""
    k, st = P["k"], P["st"]
    t = P["R"]
    B = second(P)
    if k == "atk":
        r, q, o, l = T(P, (10, 58, -24)), rot(y=-14) @ rot(x=84), 4, T(P, (-19, 66, -20))
    elif k == "atk_wind":
        r, q, o, l = T(P, (21, 76, 2)), t @ rot(x=66, y=10), 30, T(P, (-26, 70, -10))
    elif k == "atk_in":
        r, q, o, l = T(P, (15, 68, -18)), rot(y=-4) @ rot(x=78), 24, T(P, (-24, 66, -16))
    elif k == "cast":
        r, q, o, l = T(P, (19, 82, -14)), t @ rot(x=140, z=-8), 24, T(P, (-27, 84, -12))
    else:
        r, q, o, l = T(P, (15, 56 + st, -13)), t @ rot(z=68) @ rot(x=22), 9, T(P, (-25, 47, -7 + 4 * st))
    h = arm(s, "r", T(P, (14.6, 81.6, 0)), r, (1, -.2, .8), t, grip=q)
    shears(s, "sg", h + q @ V3(0, -14, 0), q, o, 1.35)
    arm(s, "l", T(P, (-14.6, 81.6, 0)), l, (-.6, 0, 1), t, True)
    arm(s, "g", T(B, (14.6, 81.6, 0)), h + q @ V3(4.4, 5, 2), (1, -.3, .6), B["R"], g=True, grip=q)


def body(s, P):
    torso(s, P)
    if P["p2"]:
        torso(s, second(P), True)


def heads(s, P):
    head(s, P)
    if P["p2"]:
        head(s, second(P), True)


def feet(s, P):
    legs(s, P)
    if P["p2"]:
        legs(s, second(P), True)


def small(draw):
    def part(s, P):
        K[0] = .62
        with s.swell(K[0]):
            draw(s, P)
        K[0] = 1.0
    return part


@small
def gbody(s, P):
    torso(s, P, True)
    head(s, P, True)


@small
def garms(s, P):
    (r, rq, ro), (l, lq, lo) = hands(P)
    h = arm(s, "r", T(P, (14.6, 81.6, 0)), r, (.5, 0, 1), P["R"], g=True, grip=rq)
    shears(s, "sr", h + rq @ V3(0, -13, 0), rq, ro)
    arm(s, "l", T(P, (-14.6, 81.6, 0)), l, (-.5, 0, 1), P["R"], g=True)


@small
def glegs(s, P):
    legs(s, {**P, "second": 0}, "s")


if __name__ == "__main__":
    n = lambda x: f"{ID}_{x}_rm"  # noqa: E731
    make(ID, F, SCALE, {n("body"): body, n("head"): heads, n("arms"): arms, n("legs"): feet}, FRAMES, pose, texel=.9)
    n = lambda x: f"tailor_reflection_{x}_rm"  # noqa: E731
    make("tailor_reflection", F, 1.6, {n("body"): gbody, n("arms"): garms, n("legs"): glegs}, ONE, pose, ())
