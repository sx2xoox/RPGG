#!/usr/bin/env python3
"""The Empty Shadow, a lynx of old glass (docs/modules/mob_remake.md §11.3).

    python3 tools/pack/art/mob_emptyshadow.py && python3 tools/pack/art/mob_finish.py emptyshadow

Concept: docs/concepts/region/03_emptyshadow_*.webp. 2.4 blocks high, 3.0 to the ear tufts, 4.4 long. Clear amber panes with
white ground edges; red sand has run together inside them as spine, ribs and bones. Only the eye slits glow. Second look: the
left shoulder is cracked, the tail is off and sand runs out of the stump.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import bend, make, mottle, nrm
from mob_round import SIDE, V3, flat, hx, look, noise, rot

sin, cos, pi = math.sin, math.cos, math.pi
ID, F, SCALE = "emptyshadow", "13_region_bosses.yml", 1.0
SWING = ["atk_wind", "atk_in"]
ONE = ["", "a", "b", "atk", "cast", *SWING, "leap"]
FRAMES = [*ONE, *("p2" + ("_" + x if x else "") for x in ONE)]

SAND = mottle(["8d3f2c", "ab523b", "c4694e", "d98468"], seed=40, f=.6, top=.12)
FROST = mottle(["bfc6cc", "dfe4e6", "f8f9f7"], seed=41, f=.6, top=.2)
NOSEP = flat("8b3d31")
SLIT, EYE, CORE = flat("2a1310"), flat("ff9a1f"), flat("ffd56a")
CRACK = flat("fbf8ea")


def pane(c, h, r, tint=("cdb877", "ddca8e", "eadba8"), a=66, edge="f6efd2", ea=205, frost=0.0):
    """Clear glass: the ground rim is milky, the face lets the sand show through, one slanting streak of light."""
    e, lo, mid, hi = hx(edge), *(hx(x) for x in tint)

    def paint(p, n):
        q = (p - c) @ r
        k = int(np.argmax(np.abs(n @ r)))
        o = [i for i in range(3) if i != k]
        t = noise(q, .7, 42)
        w = (q[:, o[0]] * .7 + q[:, o[1]] + 90) % 11
        rgb = np.where((t < .42)[:, None], lo, np.where((t < .72)[:, None], mid, hi))
        al = np.full(len(p), float(a)) + 20 * (t > .72)
        s = w < 1.6
        rgb, al = np.where(s[:, None], hx("f4e9c4"), rgb), np.where(s, a + 48, al)
        for i in o:
            if h[i] > 1.5:
                m = h[i] - np.abs(q[:, i]) < .95
                rgb, al = np.where(m[:, None], e * (.93 + .09 * noise(q, 1.1, 43))[:, None], rgb), np.where(m, ea, al)
        if frost:
            m = noise(q, .5, 44) > 1 - frost
            rgb, al = np.where(m[:, None], hx("f2f1e6"), rgb), np.where(m, 170, al)
        return np.concatenate([rgb, al[:, None]], 1)
    return paint


def glass(s, n, c, h, r=None, **kw):
    r = rot() if r is None else r
    h = V3(*h)
    s.box(n, c, h, _abs(s, pane(np.zeros(3), h, np.eye(3), **kw), r, c), r, soft=True)


def _abs(s, paint, r, c):
    R, C = s.base[0] @ r, s.at(c)
    return lambda p, n: paint((p - C) @ R, n @ R)


def tube(s, n, a, b, w, d, bone=True, over=.3, bw=.42):
    """Glass limb with a bone of sand in it."""
    a, b = V3(*a), V3(*b)
    q = look(b - a)
    L = np.linalg.norm(b - a) / 2
    if bone:
        s.box(n + "o", (a + b) / 2, (w * bw, d * bw, L - .4), SAND, q)
    glass(s, n, (a + b) / 2, (w, d, L + over), q)


PIV = V3(0, 24, 4)


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    pitch = {"atk_wind": -10, "atk_in": 14, "atk": -6, "leap": 9, "cast": -4}.get(k, 0)
    O = {"atk_wind": V3(0, -12.5, 5), "atk_in": V3(0, -2, -5), "atk": V3(0, -5, -10), "leap": V3(0, 3, -3), "cast": V3(0, -3, 1)}.get(k, V3(0, .6 * abs(st), 0))
    neck = {"atk_wind": -44, "atk_in": -30, "atk": -40, "leap": -34, "cast": -22}.get(k, -9 * p2) + 2 * st       # lowers the neck
    return dict(p2=p2, k=k, st=st, R=rot(x=pitch, z=1.2 * st), O=O, neck=neck)


def T(P, q):
    return P["O"] + PIV + P["R"] @ (V3(*q) - PIV)


def neck_frame(P):
    """Neck base, its turn, and the head's own frame (the head stays level)."""
    b = V3(0, 28.4, -10.5)
    q = P["R"] @ rot(x=P["neck"])
    top = T(P, b) + q @ V3(0, 8.6, -10.0)
    level = {"atk_wind": -4, "atk_in": 4, "atk": -14, "leap": 2, "cast": -16}.get(P["k"], 0)
    return T(P, b), q, top, rot(x=level, y=-3 * P["st"], z={"cast": 8}.get(P["k"], 0))


def trunk(s, P):
    with s.turn(P["R"], PIV, P["O"]):
        # what is inside
        s.box("sp0", (0, 27.2, 12.6), (1.7, 1.3, 8.8), SAND, rot(x=5))
        s.box("sp1", (0, 28.6, -2.6), (1.7, 1.3, 7.4), SAND, rot(x=4))
        s.box("pel", (0, 23.6, 16.2), (4.2, 1.6, 2.4), SAND, rot(x=12))
        for i in range(6):
            z = 8.4 - 3.1 * i
            top, h = 27.0 + .22 * (5 - i) * (-1) + .35 * i, (3.6, 4.2, 4.5, 4.6, 4.4, 3.8)[i]
            for x, k in SIDE:
                s.box(f"rb{k}{i}", (5.0 * x, top - h, z), (.75, h, .92), SAND, rot(x=-7, z=5 * x))
                s.box(f"rt{k}{i}", (2.9 * x, top + .1, z - .2), (2.4, .7, .92), SAND, rot(z=-14 * x))
                if i > 2:
                    s.box(f"rc{k}{i}", (3.0 * x, top - 2 * h + .8, z + .9), (2.4, .6, .85), SAND, rot(z=9 * x))
        s.box("ster", (0, 18.9, -5.0), (.9, .8, 5.0), SAND)
        # panes
        glass(s, "loin", (0, 24.0, 13.0), (6.4, 5.2, 9.4), rot(x=4))
        glass(s, "cage", (0, 24.6, -2.6), (7.2, 6.3, 7.4), rot(x=5))
        glass(s, "chest", (0, 26.0, -11.4), (7.0, 6.6, 4.4), rot(x=-22))
        for i, (y, z, a) in enumerate(((29.9, 18.5, 10), (30.4, 14.6, 12), (30.8, 10.7, 14), (31.2, 6.8, 16), (32.4, 1.4, 40), (33.2, -3.0, 44), (34.0, -7.2, 46))):
            s.box(f"fin{i}", (0, y, z), (.75, 1.7 if i < 4 else 2.4, .85), FROST, rot(x=a))
    b, q, top, h = neck_frame(P)
    a = b + q @ V3(0, -1.0, 1.4)
    d = top - V3(0, 1.8, -1.4)
    r = look(d - a)
    L = np.linalg.norm(d - a) / 2
    s.box("nko", (a + d) / 2 + r @ V3(0, .6, 0), (1.7, 1.5, L), SAND, r)
    for i in range(3):
        s.box(f"nkv{i}", a + (d - a) * (.25 + .24 * i) + r @ V3(0, .2, 0), (3.0, 1.0, .8), SAND, r)
        s.box(f"nkf{i}", a + (d - a) * (.22 + .25 * i) + r @ V3(0, 5.0, 0), (.7, 1.5, .8), FROST, r @ rot(x=24))
    glass(s, "neck", (a + d) / 2, (4.6, 4.2, L + 1.0), r)
    tail(s, P)
    if P["p2"]:
        with s.turn(P["R"], PIV, P["O"]):
            crack(s)


def tail(s, P):
    k, w = P["k"], 1.6 * P["st"]
    a = T(P, (0, 27.0, 21.4))
    if k in ("leap", "atk", "atk_in"):
        b, c = a + V3(w, -1.0, 9.6), a + V3(1.5, .6, 18.4)
    elif k == "atk_wind":
        b, c = a + V3(1.0, -5.0, 8.4), a + V3(3.4, -4.4, 16.6)
    elif k == "cast":
        b, c = a + V3(2.0, 3.5, 8.8), a + V3(-1.0, 9.5, 14.0)
    else:
        b, c = a + V3(w, -8.6, 4.8), a + V3(2 * w, -12.4, 12.6)
    if P["p2"]:                                                        # sand trickles from the stump
        e = a + (b - a) * .72
        tube(s, "t0", a, e, 1.7, 1.7)
        for i, (dy, sz) in enumerate(((-1.4, .8), (-3.6, .62), (-5.6, .7), (-8.0, .5), (-10.6, .55), (-13.0, .4))):
            s.box(f"gr{i}", e + V3(.35 * sin(i * 2.1 + P["st"]), dy, .8 + .3 * cos(i * 1.7)), (sz, sz * 1.5, sz), SAND, rot(y=30 * i))
        return
    tube(s, "t0", a, b, 1.7, 1.7)
    tube(s, "t1", b, c, 1.6, 1.6)


def crack(s):
    """Star crack over the left shoulder; the hole in its middle shows sand."""
    c, q = V3(-11.35, 26.8, -9.6), rot(x=-28)
    s.box("ck", c, (.3, 1.2, 1.1), SAND, q)
    for i, (a, L, k) in enumerate(((10, 6.4, 22), (52, 4.6, -26), (98, 5.4, 18), (140, 6.2, -20), (188, 7.0, 24), (232, 4.4, -30), (282, 5.6, 20), (326, 5.2, -22))):
        r = q @ rot(x=a)
        m = c + r @ V3(0, 1.0 + L * .27, 0)
        s.box(f"ca{i}", m, (.32, L * .27, .28), CRACK, r)
        e = c + r @ V3(0, 1.0 + L * .52, 0)
        r2 = r @ rot(x=k)
        s.box(f"cb{i}", e + r2 @ V3(0, L * .22, 0), (.32, L * .24, .24), CRACK, r2)
        r3 = r @ rot(x=-k * 1.6)
        s.box(f"cc{i}", e + r3 @ V3(0, L * .13, 0), (.32, L * .14, .2), CRACK, r3)


def head(s, P):
    _, _, top, q = neck_frame(P)
    k = P["k"]
    back = {"atk_wind": 58, "atk": 62, "atk_in": 40, "leap": 50, "cast": -8}.get(k, 0)
    gape = {"atk_in": 24, "atk": 16, "cast": 20, "leap": 12}.get(k, 0)
    with s.turn(q, (0, 0, 0), top):
        # skull of sand inside, panes around it
        s.box("ski", (0, .6, -3.6), (3.6, 2.6, 3.6), SAND)
        s.box("skn", (0, -1.0, -9.8), (1.5, 1.0, 3.0), SAND)
        glass(s, "skl", (0, .6, -3.4), (6.0, 4.6, 5.2))
        glass(s, "brw", (0, 3.6, -7.2), (5.4, 1.5, 2.0), rot(x=14))
        glass(s, "muz", (0, -1.7, -10.4), (3.7, 2.1, 3.5), rot(x=-4))
        s.box("nos", (0, -.2, -13.9), (1.5, .85, .6), NOSEP)
        s.box("nod", (0, -1.4, -14.0), (.45, .7, .4), NOSEP)
        r = rot(x=gape)
        h = V3(0, -3.6, -4.4)
        glass(s, "jaw", h + r @ V3(0, -.6, -4.8), (3.0, .95, 4.2), r)
        for x, e in SIDE:
            t = rot(z=-9 * x)
            s.box("sl" + e, (3.7 * x, .9, -8.7), (2.2, .72, .45), SLIT, t)
            s.box("ey" + e, (3.0 * x, .9, -9.1), (1.15, .42, .25), EYE, t, 15)
            s.box("ec" + e, (2.7 * x, .9, -9.3), (.42, .42, .2), CORE, t, 15)
            s.box("fg" + e, (2.0 * x, -4.0, -12.8), (.42, 1.1, .45), FROST)
            glass(s, "chk" + e, (5.4 * x, -2.2, -5.4), (1.9, 2.5, 2.7), rot(y=18 * x))
            for i, (a, L) in enumerate(((13, 7.0), (-9, 8.0), (-31, 6.2))):         # whiskers: splinters of clear glass
                w = rot(z=a * x, y=(16 + 5 * i) * x)
                s.box(f"wh{e}{i}", V3(6.2 * x, -.9 - 1.5 * i, -7.4) + w @ V3(L * .5 * x, 0, 0), (L * .5, .55, .5), FROST, w)
            with s.turn(rot(z=-13 * x) @ rot(x=back), (0, 0, 0), (4.7 * x, 4.4, -2.0)):
                glass(s, "e0" + e, (0, 1.8, 0), (2.4, 2.4, 1.25))
                glass(s, "e1" + e, (.4 * x, 5.0, 0), (1.7, 2.0, 1.05))
                s.box("ei" + e, (.1 * x, 3.0, -.2), (1.0, 2.6, .5), SAND)
                s.box("e2" + e, (.8 * x, 7.6, 0), (.7, 1.6, .7), FROST)
                s.box("e3" + e, (1.0 * x, 9.6, 0), (.45, 1.2, .45), FROST)
                s.box("e4" + e, (-.5 * x, 7.0, 0), (.45, 1.0, .5), FROST)


def foot(s, n, f, q, w=3.4):
    s.box(n + "o", f + q @ V3(0, 1.3, -1.2), (w * .5, .6, 2.6), SAND, q)
    glass(s, n, f + q @ V3(0, 1.5, -1.6), (w, 1.5, 4.0), q)
    for i in (-1, 0, 1):
        s.box(f"{n}c{i}", f + q @ V3(i * w * .62, .9, -6.2), (.62, .85, 1.0), FROST, q)
        s.box(f"{n}d{i}", f + q @ V3(i * w * .62, .45, -7.3), (.45, .5, .5), FROST, q)


def fore(s, P):
    k, st = P["k"], P["st"]
    for x, d in SIDE:
        lift = 2.4 if st * x < 0 else 0
        f, q = V3(6.9 * x, lift, -10.0 - 6.5 * st * x), rot(y=-3 * x)
        if k == "atk_wind":
            f = V3(7.6 * x, 0, -26 + 3 * (x > 0))
        elif k == "atk_in":
            f, q = T(P, (9.5 * x, 33 if x > 0 else 25, -27)), rot(x=52 if x > 0 else 25)
        elif k == "atk":
            f, q = (V3(-1.0, 5.0, -35), rot(x=-18, y=16)) if x > 0 else (V3(-8.0, 0, -22), rot())
        elif k == "leap":
            f, q = T(P, (6.0 * x, 17 - 2 * x, -29)), rot(x=-22)
        elif k == "cast":
            f = V3(8.4 * x, 0, -13)
        sh = T(P, (8.3 * x, 26.4, -9.6))
        wr = f + q @ V3(0, 2.8, .8)
        el, _ = bend(sh, wr, 12.0, 12.6, (0, 0, 1) if k != "atk_in" else (.3 * x, -1, .6))
        tube(s, "ua" + d, sh, el, 2.9, 3.1)
        tube(s, "la" + d, el, wr, 2.4, 2.2)
        s.box("blo" + d, T(P, (8.8 * x, 26.8, -9.8)), (.9, 3.4, 1.9), SAND, P["R"] @ rot(x=-28))
        glass(s, "bl" + d, T(P, (8.9 * x, 26.8, -9.8)), (2.5, 5.0, 4.3), P["R"] @ rot(x=-28), frost=.22 if P["p2"] and x < 0 else 0.)
        foot(s, "f" + d, f, q)


def hind(s, P):
    k, st = P["k"], P["st"]
    for x, d in SIDE:
        lift = 2.4 if st * x > 0 else 0
        f, q = V3(6.6 * x, lift, 18.4 + 6.5 * st * x), rot(y=-3 * x)
        back = 1.0
        if k == "atk_wind":
            f = V3(8.4 * x, 0, 15 + 3 * x)
        elif k == "atk_in":
            f = V3(7.0 * x, 0, 20)
        elif k == "atk":
            f = V3(7.4 * x, 0, 21 - 2 * x)
        elif k == "leap":
            f, q = T(P, (6.0 * x, 10 + 2 * x, 39)), rot(x=-58)
        hp = T(P, (7.6 * x, 24.0, 15.4))
        an = f + q @ V3(0, 2.6, 1.6)
        hk = an + (V3(0, 6.6, 3.8 * back) if k != "leap" else q @ V3(0, 5.6, 3.2))       # hock
        kn, _ = bend(hp, hk, 10.4, 9.8, (0, 0, -1))
        r = look(kn - hp) @ rot(x=90)
        s.box("tho" + d, hp + (kn - hp) * .46, (1.1, 5.6, 1.4), SAND, r)
        glass(s, "th" + d, hp + (kn - hp) * .42, (2.7, 6.4, 4.6), r)
        tube(s, "sn" + d, kn, hk, 2.4, 2.6)
        tube(s, "hk" + d, hk, an, 2.1, 2.1)
        foot(s, "f" + d, f, q)


PARTS = {f"{ID}_{n}_rm": d for n, d in (("trunk", trunk), ("head", head), ("fore", fore), ("hind", hind))}

if __name__ == "__main__":
    make(ID, F, SCALE, PARTS, FRAMES, pose, texel=1.0)
