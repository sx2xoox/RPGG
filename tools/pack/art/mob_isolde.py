#!/usr/bin/env python3
"""Isolde, who left the university for the glass lake (docs/modules/mob_remake.md §11.10).

    python3 tools/pack/art/mob_isolde.py && python3 tools/pack/art/mob_finish.py isolde

Concept: docs/concepts/region/10_isolde_*.webp. 1.8 blocks tall. Three slates hang behind her like an open fan; the writing is what glows.
Second look: she takes her glasses off, one slate is cracked and two have come forward.
"""
from __future__ import annotations

import numpy as np

from boss_kit import grain, mottle, nrm
from duel_kit import E3, Man, arm, axes, boot, eyes, fist, head, leg, palm, panel, show, skirt, split
from mob_round import SIDE, V3, flat, noise, rot

ID, F = "isolde", "14_duelists.yml"
M = Man(hip=27, hw=3.6, sy=39.5, sw=7.6, au=8.6, al=8.8, lu=11.4, ll=11.4, neck=43.2, ankle=3.4)

SKIN = mottle(["b98e76", "cda58c", "dcb79f"], seed=210, f=.3, top=.08)
NOSE = mottle(["d8ab93", "e8c3aa", "f3d6c0"], seed=215, f=.3, top=.1)
SKIND = mottle(["96705c", "a97f69"], seed=211, f=.4)
HAIR = grain(["5e6062", "76787a", "8f9193", "a9abac"], seed=212, axis=1)
ROBE = mottle(["41334d", "523f5f", "634d71", "745d82"], seed=213, f=.22, top=.1)
ROBED = mottle(["2f2438", "3d2f48"], seed=214, f=.3)
TRIM = mottle(["76617f", "8a7593"], seed=215, f=.4, top=.1)
CHALK = flat("a59bae")
CORD = mottle(["594527", "72593a"], seed=216, f=.6)
SHOE, SOCK = mottle(["2a1c1a", "3b2926", "4d3733"], seed=217, f=.4, top=.14), mottle(["8a7a68", "9d8c79"], seed=218, f=.5)
STAFF = grain(["4c2f16", "64401f", "7f552b"], seed=219, axis=1)
BRASS = mottle(["a37d2a", "caa03f", "e4c263"], seed=220, f=.6, top=.2)
SLATE = mottle(["24272d", "2f333a", "3b4048"], seed=221, f=.24, top=.16)
SLATEE = mottle(["1b1e22", "262a30"], seed=222, f=.4, top=.12)
FRAME, LENS = flat("5d6066"), flat("bccad1")


def chalked(p, n):
    """Mauve cloth with rubs of chalk dust."""
    c = ROBE(p, n)
    d = (noise(p * V3(.6, 1.6, .6), .5, 223) > .74) & (noise(p, .16, 224) > .56)
    return np.where(d[:, None], c * .55 + V3(165, 155, 174) * .45, c)


def pose(fr):
    p2, k, st = split(fr)
    K = dict(r=(13.0, 30.5, -9.5), rd=(.05, .985, .12), re=(0, 0, -1), l=(-12.2, 24.0, -2.0), write=0)
    if p2:
        K.update(l=(-8.5, 28.5, -9.5), ld=(0, -1, -.3))
    v = {"": {}, "a": {}, "b": {},
         "atk_wind": dict(lean=(5, -16, 0), head=(-2, 14, 0), r=(12, 40, -7), rd=(-.25, .82, .5), l=(-13, 35, -9)),
         "atk_in": dict(lean=(-6, 10, 0), head=(-2, -8, 0), r=(6, 33, -12), rd=(-.55, .36, -.75), l=(-13, 33, -10), rf=(4, 0, 2), lf=(-4.4, 0, -4)),
         "atk": dict(lean=(-8, 16, 0), head=(-2, -12, 0), r=(3.5, 32, -13), rd=(-.60, .40, -.70), l=(-14, 33.5, -10), write=1, rf=(4.4, 0, 4), lf=(-4.4, 0, -5)),
         "cast": dict(lean=(5, 0, 0), head=(9, 0, 0), r=(10, 42, -10), rd=(0, 1, 0), l=(-15.5, 42, -7), write=1),
         "roll": dict(o=(0, -11, 0), lean=(-58, 0, 0), head=(-20, 0, 0), r=(9, 24, -10), rd=(-.6, -.2, .8), l=(-8, 24, -10), rf=(4, 0, 6, 0, -26), lf=(-4, 0, -4))}[k]
    K = {**K, **v}
    if st:
        K.update(rf=(3.8, 1.2 if st < 0 else 0, -4.6 * st, 0, 9 if st < 0 else -8), lf=(-3.8, 1.2 if st > 0 else 0, 4.6 * st, 0, 9 if st > 0 else -8), o=(0, -.4, 0), lean=(-1, 3 * st, 0))
        if not p2:
            K["l"] = (-12, 24.4, -2 - 3.5 * st)
    P = M.pose(fr, **K)
    if k in ("", "a", "b"):                                              # the foot of the staff stays on the ground
        h, foot = P["Hr"], V3(P["Hr"][0] - 1.8, 1.0, P["Hr"][2] - 2.0 * (st == 0) + 3 * st)
        P["Qr"] = axes(h - foot, (0, 0, -1))
        P["reach"] = float(np.linalg.norm(h - foot))
    return P


def body(s, P):
    with s.turn(P["R"], V3(0, M.hip, 0), P["O"]):
        s.box("ch", (0, 38.2, 0), (6.4, 4.4, 4.2), chalked)
        s.box("bu", (0, 36.4, -3.6), (5.8, 3.0, 2.0), chalked, rot(x=-8))
        s.box("wa", (0, 32.0, -.2), (6.2, 2.9, 4.4), chalked)
        s.box("sm", (0, 34.6, -5.6), (.35, 5.4, .35), ROBED)
        s.box("nk", (0, 42.6, .2), (2.7, 1.8, 2.5), SKIN)
        s.box("nv", (0, 41.0, -4.2), (1.9, 1.7, .5), SKIN)
        s.box("nw", (0, 39.2, -4.5), (.9, .9, .5), ROBED)
        for x, d in SIDE:
            s.box("co" + d, (2.7 * x, 41.0, -4.6), (.95, 2.7, .7), TRIM, rot(z=-28 * x))
            s.box("cp" + d, (4.0 * x, 43.0, -.4), (1.0, .9, 4.0), TRIM, rot(z=-10 * x))
        s.box("cb", (0, 43.0, 3.6), (4.6, 1.0, .9), TRIM)
        s.box("bk", (0, 37.2, 4.2), (5.8, 5.0, .6), chalked)
    with s.turn(P["B"], V3(0, M.hip, 0), P["O"]):
        s.box("be", (0, 28.6, -.2), (6.7, .7, 5.0), ROBED)
        s.box("pv", (0, 26.6, 0), (5.6, 2.2, 3.8), ROBED)
    at = skirt(s, P, 28.6, 5.2, (6.6, 5.0), (10.6, 7.8), chalked, n=(4, 3), gap=2.6, hem=TRIM, hh=.5, rows=3)
    U = P["U"]
    for r in range(3):                                                   # inner skirt that shows between the edges
        panel(s, f"in{r}", at("f", -.30, r / 3) + V3(0, 0, 1.3), at("f", .30, r / 3) + V3(0, 0, 1.3), at("f", -.30, (r + 1) / 3) + V3(0, 0, 1.3), at("f", .30, (r + 1) / 3) + V3(0, 0, 1.3), .5, ROBED)
        for u in (-1, 1):
            e = u * 2.6 / 10.6
            panel(s, f"ed{r}{u}", at("f", e, r / 3) + V3(-.5, 0, -.5), at("f", e, r / 3) + V3(.5, 0, -.5), at("f", e, (r + 1) / 3) + V3(-.5, 0, -.5), at("f", e, (r + 1) / 3) + V3(.5, 0, -.5), .6, TRIM)
    # the one bulging pocket, on her left
    a = (at("f", -.72, .32) + at("f", -.72, .55)) / 2
    q = P["B"] @ rot(x=-6, y=8)
    s.box("po", a + V3(0, 0, -1.2), (2.5, 3.0, 1.3), chalked, q)
    s.box("pp", a + q @ V3(0, 2.7, -1.6), (2.7, .8, 1.3), TRIM, q)


def face(s, P):
    put, at, q = head(s, P, (4.9, 5.6, 5.0), SKIN)
    cross = P["k"].startswith("atk") or P["p2"]
    eyes(put, 6.0, 2.3, 1.15, .62, iris=flat("3a2c24"), look_=.2, brow=HAIR, bt=12 if cross else 7, by=1.6, bw=1.75, lid=SKIND)
    put("no", (0, 4.5), (1.0, .85), 1.3, NOSE)
    put("nn", (0, 4.0), (.8, .3), 1.45, NOSE)
    put("mo", (0, 2.2), (1.7, .28), .3, flat("7b4b3e"))
    put("mu", (0, 2.9), (1.4, .22), .35, SKIND)
    put("cn", (0, .7), (2.2, .7), .5, SKIN)
    for x, d in SIDE:
        put("ln" + d, (2.6 * x, 2.7), (.2, .9), .18, SKIND, 18 * x)
        put("ey" + d, (2.4 * x, 4.7), (.8, .15), .15, SKIND)
        put("ck" + d, (3.6 * x, 3.7), (.8, .7), .4, SKIN)
        put("ea" + d, (.4, 5.0), (.95, 1.5), 1.0, SKIN, 0, x)
        put("hs" + d, (-2.4, 7.6), (2.7, 3.2), .8, HAIR, 0, x)
        put("ht" + d, (2.6, 9.2), (2.7, 1.8), .8, HAIR, 0, x)
        put("fh" + d, (3.6 * x, 9.3), (1.6, 1.3), .8, HAIR, 24 * x)
    put("fg", (0, 10.4), (4.9, .8), .8, HAIR)
    put("w0", (0, 8.4), (1.7, .2), .25, SKIND)
    put("w1", (.4, 9.2), (1.3, .2), .25, SKIND)
    s.box("h0", at((0, 11.4, .2)), (5.2, .8, 5.4), HAIR, q)
    s.box("h1", at((0, 12.3, .8)), (4.0, .4, 4.0), HAIR, q)
    put("hb", (0, 7.2), (5.1, 4.8), 1.3, HAIR, 0, 2)
    b = q @ rot(x=-32)
    s.box("bn", at((0, 13.6, 4.4)), (2.4, 1.5, 2.4), HAIR, b)
    s.box("bo", at((0, 14.6, 4.9)), (1.7, 1.2, 1.7), HAIR, b)
    s.box("bp", at((0, 12.6, 4.0)), (1.9, .5, 1.9), SKIND, b)
    if not P["p2"]:
        g = q @ rot(x=5)
        o = at((0, 4.15, -6.6))
        glasses(s, o, g, True)


def glasses(s, o, g, on):
    for x, d in SIDE:
        s.box("gl" + d, o + g @ V3(2.1 * x, 0, 0), (1.35, .62, .16), LENS, g)
        s.box("gu" + d, o + g @ V3(2.1 * x, .78, 0), (1.6, .2, .26), FRAME, g)
        s.box("gd" + d, o + g @ V3(2.1 * x, -.78, 0), (1.6, .2, .26), FRAME, g)
        s.box("ge" + d, o + g @ V3(3.75 * x, 0, 0), (.2, .85, .26), FRAME, g)
        r = g @ (rot(x=5) if on else rot(y=-20 * x, x=-10))
        s.box("gt" + d, o + g @ V3((4.4 if on else 3.8) * x, .5, 0) + r @ V3(0, 0, 3.4), (.2, .22, 3.4), FRAME, r)
        if on:
            s.box("gj" + d, o + g @ V3(4.1 * x, .4, .1), (.5, .22, .26), FRAME, g)
    s.box("gb", o + g @ V3(0, .3, 0), (.6, .2, .26), FRAME, g)


def limbs(s, P):
    for x, d in SIDE:
        e, h, S = P["E" + d], P["H" + d], P["S" + d]
        u, a = nrm(e - S), nrm(h - e)
        s.beam("au" + d, S, e, 2.7, 2.9, chalked, over=1.2, soft="arm")
        s.box("sh" + d, S + P["R"] @ V3(-.3 * x, .2, 0), (2.7, 2.5, 3.1), chalked, P["R"] @ rot(z=-16 * x), soft="arm")
        s.beam("al" + d, e - a * .6, e + a * 2.4, 3.0, 3.1, chalked, over=.3)
        s.beam("cf" + d, e + a * 1.4, e + a * 3.2, 3.3, 3.4, TRIM, over=.2)
        s.beam("sk" + d, e + a * 2.4, h, 1.8, 2.0, SKIN, over=.4)
        c = S + u * 6.4
        s.beam("cd" + d, c - u * .3, c + u * .3, 3.05, 3.25, CORD, over=.05)
        k = P["R"] @ V3(x, 0, -.55)
        for i, z in enumerate((24, -20)):
            s.box(f"ce{d}{i}", c + k * 2.9 + P["R"] @ V3(0, -1.5, -.5 + 1.0 * i), (.28, 1.5, .28), CORD, P["R"] @ rot(z=z * x, x=8 - 14 * i))
        if d == "r" or P["p2"] and P["k"] in ("", "a", "b") or P["k"] == "roll":
            fist(s, P, d, SKIN, 1.75, SKIND)
        else:
            palm(s, P, d, SKIN, 1.65, 14 if P["k"] in ("atk", "cast", "atk_in") else 30, spread=4)
        leg(s, P, d, SOCK, SOCK, (2.0, 2.2), (1.9, 2.0))
        f, q = boot(s, P, d, SHOE, SHOE, 2.6, 4.0, 1.5, -1.0)
        s.box("bw" + d, f((0, .1, -.6)), (2.75, .5, 1.0), SHOE, q)
    if P["p2"]:
        q = P["Ql"]
        glasses(s, P["Hl"] + P["R"] @ V3(5.2, -2.2, -2.8), P["R"] @ rot(z=-24, x=18), False)


def staff(s, P):
    q, h = P["Qr"], P["Hr"]
    lo = P.get("reach", 25.0)
    hi = 63.5 - lo
    m, L = (hi - lo) / 2, (hi + lo) / 2
    s.box("st", h + q @ V3(0, m, 0), (.75, L, .75), s.held(STAFF, q, h), q)
    for n, y in (("a", hi - .6), ("b", -lo + .6)):
        s.box("s" + n, h + q @ V3(0, y, 0), (.95, 1.1, .95), BRASS, q)


RUNES = ("1101", "1011", "0110", "1110", "0111", "1010", "1100")


def slate(s, n, c, q, lit, cracked=False):
    """A slate of 0.8 x 1.1 blocks (12.8 x 17.6 half) with rows of writing on the side that looks at you (-z)."""
    B = lambda m, p, h, mat, r=E3, g=0: s.box(n + m, c + q @ V3(*p), h, mat, q @ r, glow=g)  # noqa: E731
    halves = [((0, 0, 0), E3)] if not cracked else [((3.6, .3, 0), rot(z=3)), ((-3.8, -.5, .2), rot(z=-5))]
    for i, (o, r) in enumerate(halves):
        w = 6.3 if not cracked else 2.7
        B(f"a{i}", o, (w, 8.6, .75), SLATE, r)
        B(f"b{i}", (o[0], o[1] + 8.4, o[2]), (w + .1, .55, 1.0), SLATEE, r)
        B(f"c{i}", (o[0], o[1] - 8.4, o[2]), (w + .1, .55, 1.0), SLATEE, r)
    for x in ((-1, 1)):
        B(f"d{x}", (6.0 * x + (.4 * x if cracked else 0), 0, 0), (.55, 8.3, 1.0), SLATEE, rot(z=0 if not cracked else 4 * x))
    if cracked:
        for i in range(6):
            B(f"e{i}", (-.4 + .7 * (-1) ** i, 7.0 - 2.7 * i, 0), (.75, 1.1, .72), SLATE, rot(z=32 * (-1) ** i))
    ink = flat("8fdcff" if lit else "5f93ab")
    for r in range(6):
        x = -4.6 + (r * 5 % 3) * .4
        for i in range(5):
            L = .45 + .30 * ((r * 7 + i * 5) % 4)
            if x + 2 * L > 4.6 or cracked and abs(x + L) < 1.3:
                x += 1.3
                continue
            B(f"w{r}{i}", (x + L, 6.0 - 2.35 * r + .2 * ((r + i) % 2), -.86), (L, .30 if not lit else .42, .12), ink, E3, 15 if lit else 7)
            if (r * 2 + i) % 5 == 0:
                B(f"v{r}{i}", (x + L, 5.5 - 2.35 * r, -.86), (.24, .55, .12), ink, E3, 15 if lit else 7)
            x += 2 * L + 1.0
    return


def slates(s, P):
    k, w = P["k"], P["write"]
    bob = 1.0 * P["st"]
    B = P["B"]
    o = P["O"]
    spots = [(V3(0, 52, 9.5 + bob * .3), (0, 0, 0)), (V3(15.5, 45 + bob, 7.5), (0, -12, -14)), (V3(-15.5, 45 - bob, 7.5), (0, 12, 14))]
    if P["p2"]:
        spots = [(V3(-4.0, 54, 9.5), (0, 0, -2)), (V3(18.5, 42 + bob, -3), (0, -26, -10)), (V3(-19.0, 42 - bob, -3), (0, 26, 10))]
    if k == "roll":
        spots = [(p + V3(0, -9, 3), a) for p, a in spots]
    if k == "cast":
        spots = [(V3(0, 60, 5), (0, 0, 0)), (V3(19, 50, -4), (0, -30, -20)), (V3(-19, 50, -4), (0, 30, 20))]
    if k in ("atk", "atk_in"):                                           # one comes round to the tip of the staff
        tip = P["Hr"] + P["Qr"] @ V3(0, 38.5 - 2, 0)
        spots[2] = (tip + V3(-2.4, 0, -1.6), (-10, 30, -14))
    for i, (p, a) in enumerate(spots):
        lit = w and (i == 2 or k == "cast")
        slate(s, f"s{i}", o + B @ p, B @ rot(y=a[1]) @ rot(z=a[2]) @ rot(x=a[0]), lit, P["p2"] and i == 0)


PARTS = {f"{ID}_{n}_rm": d for n, d in (("body", body), ("head", face), ("limbs", limbs), ("staff", staff), ("slates", slates))}

if __name__ == "__main__":
    show(ID, F, PARTS, pose)
