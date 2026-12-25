#!/usr/bin/env python3
"""Ransha, who dances at the Sunset Arch (docs/modules/mob_remake.md §11.13).

    python3 tools/pack/art/mob_ransha.py && python3 tools/pack/art/mob_finish.py ransha

Concept: docs/concepts/region/13_ransha_*.webp. 1.75 blocks tall. A peeling half mask on the right of her face; an open iron fan in the right
hand and a closed one in the left. Second look: the mask is cracked round the eye and both fans are open.
"""
from __future__ import annotations

import math

from boss_kit import grain, mottle, nrm
from duel_kit import E3, Man, arm, axes, boot, fist, head, leg, panel, show, split
from mob_round import SIDE, V3, flat, look, rot

ID, F = "ransha", "14_duelists.yml"
M = Man(hip=25, hw=3.8, sy=39.4, sw=7.0, au=9.0, al=9.0, lu=10.7, ll=10.7, neck=42.8, ankle=3.6)

SKIN = mottle(["c48f72", "d6a487", "e4b99e"], seed=270, f=.3, top=.08)
SKIND = mottle(["a87358", "b98368"], seed=271, f=.4)
HAIR = grain(["171216", "241d22", "332a30", "443940"], seed=272, axis=1)
MASK = mottle(["b8b4a6", "d0ccbf", "e2dfd4", "efece3"], seed=273, f=.45, top=.08)
SUN = mottle(["ab4a1d", "c45f25", "d97633", "e68e4a"], seed=274, f=.24, top=.1)
SUND = mottle(["8c3817", "a3481d"], seed=275, f=.4)
BAND = flat("ecc9ae")
NAVY = mottle(["26243a", "322f4b", "403c5d", "504c70"], seed=276, f=.24, top=.1)
SHOE = mottle(["1b1a29", "27253a", "35324c"], seed=277, f=.4, top=.14)
IRON = mottle(["1d1d1c", "2a2a29", "393937"], seed=278, f=.6, top=.2)
LEAF, LEAF2 = mottle(["40403e", "52524f", "666662"], seed=279, f=.6, top=.14), mottle(["2e2e2c", "3b3b39"], seed=280, f=.6)
BELL = mottle(["6d6a58", "8f8b75", "aca78e"], seed=281, f=.7, top=.2)
INK, WHITE = flat("191318"), flat("f0ede8")


def pose(fr):
    p2, k, st = split(fr)
    K = dict(r=(12.6, 22.6, -4.5), rd=(.40, -.80, -.45), re=(.5, .3, -.8), l=(-12.8, 22.4, -2.6), ld=(-.12, -.98, -.15), le=(-1, 0, 0))
    if p2:
        K = dict(o=(0, -1.4, 0), lean=(-3, 8, 0), head=(-2, -8, 0), r=(12.5, 38.5, -8.5), rd=(.38, .86, -.30), re=(.2, .2, -1), er=(.9, -1, .2), l=(-17, 27.5, -5), ld=(-.60, -.62, -.40), le=(-.3, .2, -1), rf=(6, 0, 0, -14), lf=(-6.5, 0, -1, 14))
    v = {"": {}, "a": {}, "b": {},
         "atk_wind": dict(o=(0, -1.5, 0), lean=(0, -44, 0), head=(0, 34, 0), r=(-3, 36, -12), rd=(-.8, .4, -.3), re=(.3, 0, -1), l=(-15, 31, 3), ld=(-.6, .3, .7), rf=(5, 0, 3, -30), lf=(-4.5, 0, -4, -20)),
         "atk_in": dict(o=(0, 0, 0), lean=(4, -10, 0), head=(0, 8, 0), r=(18, 33, -9), rd=(.80, -.1, -.6), re=(-.3, .3, -1), l=(-8, 35, -11), ld=(.80, .30, -.2), le=(0, 0, -1), rf=(1.5, 0, 0, -10), lf=(-5.5, 9.5, -7.5, 10, -26), kl=(-.6, .5, -1)),
         "atk": dict(o=(0, .4, 0), lean=(3, 36, 0), head=(0, -30, 0), r=(20, 34, 2), rd=(.85, -.15, .4), re=(.3, 0, -1), l=(-6, 36.5, -11.5), ld=(.85, .30, -.1), le=(0, 0, -1), rf=(1.0, 0, 0, 24), lf=(-6.5, 11, -7, 40, -30), kl=(-.6, .5, -1)),
         "cast": dict(o=(0, 0, 0), lean=(8, 0, 0), head=(6, 0, 0), r=(11, 52, -6), rd=(.2, .95, -.1), re=(0, 0, -1), l=(-11, 52, -6), ld=(-.2, .95, -.1), le=(0, 0, -1), rf=(2.5, 0, 0), lf=(-3.5, 1.6, 4, 0, -24)),
         "roll": dict(o=(0, -11.5, 0), lean=(-62, 0, 0), head=(-20, 0, 0), r=(9, 22, -10), rd=(-.4, -.3, .9), l=(-9, 22, -10), ld=(.4, -.3, .9), rf=(4, 0, 6, 0, -26), lf=(-4, 0, -4))}[k]
    K = {**K, **v}
    if st:
        w = 4.6 if p2 else 3.4
        K.update(rf=(w, 1.8 if st < 0 else 0, -7 * st, -4, 12 if st < 0 else -10), lf=(-w, 1.8 if st > 0 else 0, 7 * st, 4, 12 if st > 0 else -10), o=(0, K.get("o", (0, 0, 0))[1] - .5, 0))
        a = K.get("lean", (0, 0, 0))
        K["lean"] = (a[0] - 1, a[1] + 5 * st, 2 * st)
        if not p2:
            K["l"] = (-12.8, 22.8, -2.6 - 5 * st)
    return M.pose(fr, **K)


def body(s, P):
    with s.turn(P["R"], V3(0, M.hip, 0), P["O"]):
        s.box("ch", (0, 37.6, .2), (6.2, 4.4, 3.6), SUN)
        s.box("bu", (0, 36.6, -3.0), (5.9, 2.4, 1.6), SUN, rot(x=-10))
        s.box("bv", (0, 34.6, -3.0), (5.6, .5, 1.3), SUND, rot(x=18))
        s.box("wa", (0, 31.0, 0), (5.3, 3.4, 3.4), SUN)
        s.box("nk", (0, 42.2, .3), (2.4, 1.9, 2.3), SKIN)
        s.box("nl", (0, 41.5, -3.0), (2.6, .7, .8), SKIN)
        for x, d in SIDE:
            s.box("tr" + d, (4.8 * x, 41.7, .2), (2.0, .7, 3.0), SUN, rot(z=-9 * x))
            s.box("cl" + d, (2.9 * x, 41.7, -3.2), (.6, 1.1, .7), SUND, rot(z=-18 * x))
        s.box("bk", (0, 37.0, 3.7), (5.8, 4.4, .5), SUN)
        s.box("bs", (0, 35.4, 4.2), (.4, 5.4, .2), SUND)
    with s.turn(P["B"], V3(0, M.hip, 0), P["O"]):
        s.box("w0", (0, 27.6, 0), (5.7, .8, 3.8), NAVY)
        s.box("pv", (0, 24.8, 0), (6.7, 2.5, 4.3), NAVY)
        s.box("w1", (0, 22.2, 0), (5.8, 1.0, 3.7), NAVY)
    U = P["U"]
    sw = {"atk": V3(9, 3, 2), "atk_in": V3(4, 1, 2), "atk_wind": V3(-6, 1, 1), "cast": V3(0, 1, -2), "a": V3(1, 0, 1.4), "b": V3(-1, 0, 1.4)}.get(P["k"], V3(0, 0, 0))
    kz = lambda d: min(0, P["K" + d][2] - P["O"][2] + .2)  # noqa: E731
    for x, d, L in ((1, "r", 17.0), (-1, "l", 14.2)):                    # two strands of the sash
        a, n = U((3.0 * x, 28.0, -5.0)), 5
        pts = [a + V3(.5 * x * t + sw[0] * t * t, -L * t + sw[1] * t * t, -.7 * t + sw[2] * t * t + kz(d) * min(1, 2.6 * t)) for t in (i / n for i in range(n + 1))]
        for i in range(n):
            w = V3(1.05, 0, 0)
            panel(s, f"sa{d}{i}", pts[i] - w, pts[i] + w, pts[i + 1] - w, pts[i + 1] + w, .3, SUN if i % 2 == 0 else SUND if i == 3 else SUN)
        s.box("sn" + d, pts[-1] + V3(.45 * x, -.5, 0), (.6, .6, .3), SUND, rot(z=6 * x))
    s.box("sk", U((0, 28.2, -4.0)), (4.4, .7, .5), SUND, P["B"])


def face(s, P):
    put, at, q = head(s, P, (5.4, 5.8, 5.4), SKIN)
    p2 = P["p2"]
    # her left half is her own
    put("ewl", (-2.4, 5.4), (1.4, 1.0), .3, WHITE)
    put("eil", (-2.1, 5.4), (.75, .98), .5, INK)
    put("lal", (-2.5, 6.4), (1.75, .32), .7, INK, -4)
    put("ltl", (-4.2, 6.7), (.45, .3), .7, INK, -24)
    put("ebl", (-2.5, 7.7 if not p2 else 7.4), (1.7, .4), .6, HAIR, -5 if not p2 else -20)
    put("mo", (0, 2.2), (1.1, .42), .35, mottle(["a35a4f", "b56d5f"], seed=282, f=.6))
    put("ml", (-2.0, 3.0), (.24, .24), .3, INK)                          # the mole by her mouth
    put("no", (-.1, 4.0), (.55, .5), .7, SKIN)
    # the mask: white, peeling in strips, over the right half and part of the hair
    m = lambda n, c, hs, t=1.0, z=0, mat=MASK: put("m" + n, c, hs, t, mat, z)  # noqa: E731
    if not p2:
        m("a", (3.0, 9.4), (2.6, 2.6), 1.2)
        m("b", (.6, 9.8), (1.1, 2.0), 1.1)
        m("c", (3.1, 3.0), (2.5, 1.7), 1.2)
        m("d", (4.9, 5.6), (.8, 1.7), 1.2)
        m("e", (1.0, 5.4), (.7, 1.9), 1.2)
        m("f", (3.0, 6.7), (2.2, .5), 1.1)
        m("g", (3.0, 5.5), (1.5, .8), .5, 0, INK)
        m("h", (3.2, 4.5), (2.0, .4), 1.1)
        for i, (x, y, h) in enumerate(((1.4, 1.0, .9), (2.6, .5, 1.3), (3.9, .8, 1.0), (5.2, 2.2, 1.6), (.4, 7.4, .8))):
            m(f"s{i}", (x, y), (.5, h), 1.3 + .3 * (i % 2))
        for i, (x, y, h) in enumerate(((2.0, 10.0, 1.6), (4.2, 9.4, 1.9), (3.8, 2.6, 1.2))):
            m(f"l{i}", (x, y), (.16, h), 1.5, 0, SKIND if i == 9 else mottle(["a8a395", "bdb8aa"], seed=283, f=.6))
    else:                                                                # cracked: the eye and brow show through
        m("a", (3.4, 10.4), (2.2, 1.6), 1.2, -5)
        m("b", (.9, 10.2), (1.0, 1.6), 1.2, 8)
        m("c", (3.6, 2.8), (2.0, 1.4), 1.2, 4)
        m("d", (5.1, 5.6), (.6, 1.4), 1.2, 3)
        m("e", (.7, 6.0), (.5, 1.2), 1.2, -8)
        m("e2", (1.1, 3.2), (.6, 1.1), 1.2, 6)
        for i, (x, y, h) in enumerate(((2.4, .7, 1.1), (3.9, .9, .9), (5.0, 1.8, 1.0))):
            m(f"s{i}", (x, y), (.5, h), 1.4)
        m("ew", (2.7, 5.4), (1.4, .9), .3, 0, WHITE)
        m("ei", (2.4, 5.4), (.72, .88), .5, 0, INK)
        m("el", (2.8, 6.35), (1.7, .32), .7, 8, INK)
        m("eb", (2.7, 7.5), (1.7, .4), .6, 20, HAIR)
        for i, (x, y, L, z) in enumerate(((2.2, 8.6, 1.3, 58), (4.4, 7.8, 1.0, -36), (3.6, 4.0, 1.2, 74), (1.8, 11.0, 1.0, 30), (5.0, 3.9, .7, -40))):
            m(f"k{i}", (x, y), (L, .17), 1.55, z, INK)
    s.box("mt", at((3.0, 12.2, -3.4)), (2.4, .5, 2.2), MASK, q)
    for x, d in SIDE:
        put("ea" + d, (.2, 5.0), (.9, 1.4), 1.0, SKIN, 0, x)
        put("si" + d, (-2.4, 7.4), (2.9, 4.0), .8, HAIR, 0, x)
        put("sj" + d, (2.5, 9.6), (2.8, 2.0), .8, HAIR, 0, x)
        put("sk" + d, (2.4, 5.4), (.6, 2.6), .7, HAIR, 0, x)
        put("sl" + d, (-3.6, 2.4), (1.4, 1.2), .7, HAIR, 0, x)
    for i, (x, y, w, h, z) in enumerate(((-1.4, 10.4, 1.2, 1.2, 12), (-3.2, 9.9, 1.2, 1.4, 20), (-4.7, 8.9, .8, 1.9, 12))):
        put(f"fr{i}", (x, y), (w, h), .9, HAIR, z)
    s.box("h0", at((-.4, 12.0, .4)), (5.4, .8, 5.6), HAIR, q)
    s.box("h1", at((-.2, 12.8, .8)), (4.2, .4, 4.4), HAIR, q)
    put("hb", (0, 7.2), (5.5, 5.2), 1.2, HAIR, 0, 2)
    r = q @ rot(x=-8)
    s.box("b0", at((0, 5.2, 7.6)), (2.6, 2.3, 1.6), HAIR, r)
    s.box("b1", at((0, 5.2, 8.6)), (1.9, 1.7, 1.4), HAIR, r)
    s.box("b2", at((1.6, 7.4, 7.2)), (.9, .8, .8), HAIR, r @ rot(z=24))


def limbs(s, P):
    for x, d in SIDE:
        e, h, S = P["E" + d], P["H" + d], P["S" + d]
        a = nrm(h - e)
        s.beam("au" + d, S, e, 2.2, 2.6, SUN, over=1.1, soft="arm")
        s.box("sh" + d, S, (2.3, 2.2, 2.8), SUN, P["R"] @ rot(z=-16 * x), soft="arm")
        s.beam("al" + d, e, h - a * 1.4, 2.2, 2.5, SUN, over=1.1, soft="arm")
        s.beam("bd" + d, h - a * 5.4, h - a * 4.7, 2.4, 2.7, BAND, over=.05)
        s.beam("cu" + d, h - a * 4.0, h - a * 2.9, 2.6, 2.9, SUN, over=.2)
        fist(s, P, d, SUN, 1.8, SUND)                                    # gloves
        jo, kn, an = P["J" + d], P["K" + d], P["A" + d]
        u, c = nrm(kn - jo), nrm(an - kn)
        s.beam("lu" + d, jo, kn, 3.2, 3.8, NAVY, over=1.2)
        s.beam("ll" + d, kn - c * .8, kn + c * 5.4, 3.9, 4.3, NAVY, over=.3)   # wide trousers gathered above the ankle
        s.beam("lm" + d, kn + c * 5.2, kn + c * 7.0, 3.2, 3.6, NAVY, over=.2)
        s.beam("ln" + d, kn + c * 6.8, kn + c * 8.0, 2.5, 2.8, SHOE, over=.1)
        s.beam("sk" + d, kn + c * 7.6, an, 2.0, 2.3, SKIN, over=.2)
        f, q = boot(s, P, d, SHOE, SHOE, 2.5, 4.0, 1.4, -1.0)
        s.box("sc" + d, f((0, -.4, 1.6)), (2.6, .8, 1.4), SHOE, q)
        s.box("st" + d, f((0, .5, -.6)), (.45, .6, 1.9), SHOE, q)
    q, A = P["Fl"], P["Al"]                                              # one ankle bell
    b = A + q @ V3(-2.8, .8, 0)
    s.box("be", b, (.9, 1.0, 1.1), BELL, q)
    s.box("bf", b + q @ V3(-.3, -.5, 0), (.75, .3, 1.2), flat("2b2a22"), q)
    s.box("bg", A + q @ V3(0, 1.1, 0), (2.3, .3, 2.6), BELL, q)


def fan(s, n, h, q, w):
    """Iron fan of 1.0 block: +y is the middle rib, the leaf lies across x. w: degrees it is spread; 0 is shut."""
    if not w:
        for i in range(3):
            s.box(f"{n}s{i}", h + q @ V3(0, 7.2, (i - 1) * .62), (.95, 9.2, .3), IRON if i != 1 else LEAF, q)
        s.box(n + "p", h + q @ V3(0, -1.4, 0), (.6, .6, 1.2), LEAF, q)
        return
    m = 11
    o = h + q @ V3(0, -.6, 0)
    for i in range(m):
        t = (i / (m - 1) - .5) * w
        r = q @ rot(z=-t)
        z = .22 * (1 if i % 2 else -1)
        s.box(f"{n}r{i}", o + r @ V3(0, 7.6, z), (.34, 7.8, .28), IRON, r)
        if i < m - 1:
            r2 = q @ rot(z=-(t + w / (m - 1) / 2))
            lw = 15.0 * math.radians(w / (m - 1)) / 2 + .15
            s.box(f"{n}l{i}", o + r2 @ V3(0, 12.0, 0), (lw, 3.6, .18), LEAF if i % 2 else LEAF2, r2 @ rot(y=9 * (1 if i % 2 else -1)))
            s.box(f"{n}m{i}", o + r2 @ V3(0, 7.2, 0), (lw * .62, 2.0, .16), LEAF2 if i % 2 else LEAF, r2)
    s.box(n + "p", o, (.8, .8, .8), LEAF, q)


def fans(s, P):
    k = P["k"]
    fan(s, "r", P["Hr"], P["Qr"], 118 if k != "roll" else 0)
    fan(s, "l", P["Hl"], P["Ql"], 118 if (P["p2"] or k == "cast") and k != "roll" else 0)


PARTS = {f"{ID}_{n}_rm": d for n, d in (("body", body), ("head", face), ("limbs", limbs), ("fans", fans))}

if __name__ == "__main__":
    show(ID, F, PARTS, pose)
