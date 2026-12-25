#!/usr/bin/env python3
"""Rino Maren, hunter at the Wind Gate (docs/modules/mob_remake.md §11.9).

    python3 tools/pack/art/mob_rinomaren.py && python3 tools/pack/art/mob_finish.py rinomaren

Concept: docs/concepts/region/09_rinomaren_*.webp. 1.75 blocks tall, a horn bow in the left hand and two folded traps on the back.
Second look: the bow goes on the back and both knives come out, held point down.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import grain, mottle, nrm
from duel_kit import E3, INK, Man, arm, axes, boot, eyes, fist, head, leg, show, split
from mob_round import SIDE, V3, flat, look, rot

ID, F = "rinomaren", "14_duelists.yml"
M = Man(hip=24.5, hw=4.0, sy=39.2, sw=8.0, au=9.0, al=9.0, lu=10.6, ll=10.5, neck=42.6, ankle=3.6)

SKIN = mottle(["9a6146", "b1755a", "c4886c"], seed=190, f=.3, top=.08)
SKIND = mottle(["7c4c36", "8f5a42"], seed=191, f=.4)
HAIR = grain(["2b1c13", "3d2a1d", "543a28", "6a4b33"], seed=192, axis=1)
VEST = mottle(["8f8052", "a99a68", "c0b27f", "d1c594"], seed=193, f=.3, top=.12)
PATCH, STITCH = mottle(["776839", "887a48"], seed=194, f=.6), flat("574a26")
PANTS = mottle(["34190c", "472411", "5a301a"], seed=195, f=.28, top=.1)
STRAP = mottle(["3e2a1c", "523a28", "6a4c36"], seed=196, f=.4, top=.12)
WRAPC = mottle(["5a4430", "725a42", "8b7054"], seed=197, f=.5, top=.12)
BOOT = mottle(["4c301e", "65432c", "7e583c"], seed=198, f=.4, top=.14)
SOLE = mottle(["33200f", "44301d"], seed=199, f=.4)
WOOD = mottle(["5c341a", "7a4826", "985f35"], seed=200, f=.6, top=.14)
HORN = mottle(["a89465", "c5b283", "dccda2"], seed=201, f=.6, top=.12)
CORD, STEELC = flat("b9ae95"), mottle(["8b9298", "abb2b8", "cdd3d7"], seed=202, f=.6, top=.12)
STEELD = mottle(["565b61", "6f757b"], seed=203, f=.6)
RED, GRASS, NOSE = mottle(["8e1c1c", "b52a27", "cf3b35"], seed=204, f=.7), mottle(["3b7a28", "55993a"], seed=205, f=.6), mottle(["ab6350", "bd7261"], seed=206, f=.4)
LATH = mottle(["6d4826", "8a6036", "a67a49"], seed=207, f=.6, top=.14)


def pose(fr):
    p2, k, st = split(fr)
    K = dict(r=(13.5, 21.5, -1.5), l=(-13.0, 22.5, -3.5), ld=(.18, .42, -.88), le=(-.35, -.80, -.45), rd=(0, -.3, -1), draw=0)
    if p2:
        K = dict(o=(0, -2.5, 0), lean=(-13, 0, 0), head=(4, 10, 0), r=(14, 29, -8), rd=(.12, -.95, -.25), re=(.2, .25, -1), l=(-13.5, 25.5, -7), ld=(-.62, -.72, -.30), le=(-.3, .3, -1),
                 rf=(8, 0, 2, -24), lf=(-7.5, 0, -4), draw=0)
    v = {"": {}, "a": {}, "b": {},
         "atk_wind": dict(o=(0, 1, 3), lean=(4, -52, 0), head=(2, 46, 0), l=(-20, 40.5, -7.5), ld=(.02, .99, -.1), le=(-.94, 0, -.33), r=(9, 40, -9.5), rd=(-1, 0, 0), er=(1, .1, .5), draw=.45, rf=(6, 0, 6, -40), lf=(-5, 0, -5)),
         "atk_in": dict(o=(0, 8, 7), lean=(12, -58, 0), head=(-4, 52, 0), l=(-23.5, 41.5, -7.5), ld=(.02, .99, -.1), le=(-.96, 0, -.28), r=(7.0, 41.5, -7.5), rd=(-1, 0, 0), er=(1, .15, .6), draw=1, rf=(5, 6, 13, -20, -38), lf=(-6, 9, -3, 0, -14)),
         "atk": dict(o=(0, 9, 9), lean=(8, -54, 0), head=(-2, 48, 0), l=(-23.5, 41.5, -7.5), ld=(.02, .99, -.1), le=(-.96, 0, -.28), r=(14, 40, 1), rd=(-1, 0, 0), er=(1, -.1, .4), draw=0, loose=1, rf=(5, 6, 15, -20, -38), lf=(-6, 8, 0, 0, -20)),
         "cast": dict(o=(0, -6, 0), lean=(-34, 0, 0), head=(16, 0, 0), r=(6, 20, -14), rd=(0, -.8, -.6), l=(-14, 26, 1), ld=(.1, .3, .95), rf=(6, 0, 7, -10, -24), lf=(-6, 0, -7))}[k] if k != "roll" else dict(o=(0, -11.5, 0), lean=(-66, 0, 0), head=(-22, 0, 0), r=(9, 22, -11), l=(-10, 22, -8), ld=(0, .2, 1), rf=(4.5, 0, 7, 0, -28), lf=(-4.5, 0, -4))
    if p2 and k in ("atk_wind", "atk_in", "atk", "cast"):
        v = {"atk_wind": dict(o=(0, -3.5, 2), lean=(-6, -30, 0), head=(0, 28, 0), r=(16, 37, 1), rd=(.6, -.7, .3), l=(-5, 34, -12), ld=(.8, -.5, -.3), le=(.2, 0, -1)),
             "atk_in": dict(o=(0, -3, -3), lean=(-14, 14, 0), head=(4, -10, 0), r=(9, 35, -15), rd=(.4, -.75, -.5), re=(-.8, 0, -.6), l=(-12, 32, -9), ld=(-.6, -.6, -.5)),
             "atk": dict(o=(0, -5, -6), lean=(-20, 36, 0), head=(6, -30, 0), r=(-4, 30, -15), rd=(-.75, -.55, -.35), re=(-.4, .1, -1), l=(-17, 34, 1), ld=(-.6, -.6, .5), rf=(8, 0, 9, -26, -20), lf=(-6.5, 0, -10)),
             "cast": dict(o=(0, -5, 0), lean=(-26, 0, 0), head=(14, 0, 0), r=(10, 32, -12), rd=(-.6, -.7, -.4), l=(-10, 32, -12), ld=(.6, -.7, -.4))}[k]
    K = {**K, **v}
    if st:
        w = 6.5 if p2 else 4.2
        K.update(rf=(w, 1.6 if st < 0 else 0, -7 * st, -8 if p2 else 0, 12 if st < 0 else -10), lf=(-w, 1.6 if st > 0 else 0, 7 * st, 0, 12 if st > 0 else -10),
                 o=(0, K.get("o", (0, 0, 0))[1] - .8, 0), lean=(K.get("lean", (0, 0, 0))[0] - 3, 5 * st, 0))
        if not p2:
            K["r"] = (12.8, 22.4, -1.5 + 6 * st)
    return M.pose(fr, **K)


def body(s, P):
    with s.turn(P["R"], V3(0, M.hip, 0), P["O"]):
        s.box("ch", (0, 36.2, 0), (6.6, 5.0, 3.6), SKIN)
        s.box("wa", (0, 29.6, 0), (5.7, 3.4, 3.2), SKIN)
        s.box("nk", (0, 42.0, .3), (2.9, 1.6, 2.7), SKIN)
        s.box("pl", (0, 36.6, -3.6), (.4, 3.8, .25), SKIND)
        for i, (x, y) in enumerate(((-1.4, 34.4), (1.1, 38.2), (.6, 31.2), (-1.6, 40.0))):
            s.box(f"fk{i}", (x, y, -3.7), (.35, .35, .1), SKIND)
        for x, d in SIDE:                                                # short patched vest, open in front
            s.box("vf" + d, (5.2 * x, 35.6, -3.7), (2.3, 5.6, .8), VEST, rot(y=-3 * x))
            s.box("vg" + d, (3.4 * x, 37.8, -3.8), (.9, 3.2, .7), VEST, rot(z=9 * x))
            s.box("vh" + d, (4.6 * x, 29.8, -3.6), (2.2, .8, .7), VEST)
            s.box("vs" + d, (7.0 * x, 35.0, 0), (.7, 5.6, 3.9), VEST)
            s.box("vt" + d, (5.4 * x, 41.4, 0), (2.0, .7, 3.9), VEST, rot(z=-7 * x))
            s.box("pt" + d, (5.4 * x, 32.0, -4.6), (1.4, 1.4, .2), PATCH, rot(z=8 * x))
            for i in range(3):
                s.box(f"sq{d}{i}", ((4.2 + 1.2 * i) * x, 33.4, -4.75), (.2, .6, .15), STITCH, rot(z=14 * x))
        s.box("vb", (0, 35.4, 3.6), (6.8, 6.2, .8), VEST)
        s.box("bd", (0, 40.4, 4.5), (6.0, .6, .3), STRAP)
        # two folded traps strapped across the back
        if not (P["p2"] and P["k"] == "roll"):
            for i, (x, z) in enumerate(((3.4, -13), (-3.6, -13))):
                trap(s, f"t{i}", V3(x, 35.4 - .6 * i, 6.7), rot(z=z))
        if P["p2"]:
            bow(s, V3(0, 34, 10.0), axes((.62, .78, 0), (.78, -.62, 0)), 0)
    with s.turn(P["B"], V3(0, M.hip, 0), P["O"]):
        s.box("pv", (0, 24.2, 0), (5.7, 2.6, 3.5), PANTS)
        s.box("b0", (0, 26.8, 0), (6.3, .8, 4.1), STRAP, rot(z=3))
        s.box("b1", (0, 25.2, 0), (6.4, .8, 4.2), STRAP, rot(z=-7))
        # quiver at the right hip, red fletching
        q = rot(z=9, x=-6)
        o = V3(8.0, 21.6, -.4)
        s.box("qv", o, (1.5, 4.4, 1.5), BOOT, q)
        s.box("qr", o + q @ V3(0, 3.9, 0), (1.75, .7, 1.75), HORN, q)
        for i, (x, z, y) in enumerate(((-.7, -.5, 6.2), (.6, -.3, 6.8), (0, .7, 6.5))):
            s.box(f"qa{i}", o + q @ V3(x, y - 1.2, z), (.18, 1.6, .18), WOOD, q)
            s.box(f"qf{i}", o + q @ V3(x, y, z), (.6, 1.3, .18), RED, q @ rot(y=50 * i))
        if not P["p2"]:                                                  # the knives crossed behind the belt
            for i, sg in enumerate((1, -1)):
                r = axes((-.86 * sg, -.42, 0), (0, -1, 0))
                knife(s, f"k{i}", V3(4.6 * sg, 26.4, 4.7 + .7 * i), r)
        else:
            for i, sg in enumerate((1, -1)):
                s.box(f"sc{i}", (-1.2 * sg, 24.6, 4.6 + .7 * i), (4.4, 1.0, .5), STRAP, rot(z=24 * sg))


def trap(s, n, c, q):
    for x in (-1, 1):
        s.box(f"{n}s{x}", c + q @ V3(2.8 * x, 0, 0), (.42, 6.2, 1.9), LATH, q)
    for i, y in enumerate((-5.6, -1.9, 1.9, 5.6)):
        s.box(f"{n}r{i}", c + q @ V3(0, y, .1), (3.3, .42, 1.6), LATH, q)
    for x in (-1, 1):
        s.box(f"{n}m{x}", c + q @ V3(1.0 * x, 0, 0), (.32, 5.8, 1.2), WOOD, q)
    s.box(n + "b", c + q @ V3(0, .8, .2), (3.6, .5, 2.2), HORN, q @ rot(z=8))
    s.box(n + "c", c + q @ V3(0, -.4, .2), (3.6, .4, 2.2), HORN, q @ rot(z=-6))


def knife(s, n, h, q):
    """Handle at h; blade along +y, edge along -z, a notch near the point."""
    b = lambda m, c, hs, p, r=E3: s.box(n + m, h + q @ V3(*c), hs, p, q @ r)  # noqa: E731
    b("g", (0, -.4, 0), (.6, 2.6, .75), STRAP)
    b("p", (0, -3.4, 0), (.85, .7, 1.0), STEELD)
    b("x", (0, 2.6, 0), (.8, .5, 2.0), STEELD)
    b("b", (0, 6.6, -.1), (.34, 3.7, 1.25), STEELC)
    b("c", (0, 11.2, .2), (.32, 1.4, .95), STEELC)
    b("d", (0, 13.0, .6), (.3, .9, .5), STEELC)
    b("s", (0, 6.6, .9), (.44, 3.6, .35), STEELD)


def bow(s, h, q, draw, string=None):
    """Horn bow, 1.5 blocks: +y up the stave, -z away from the archer. draw 0..1 bends the limbs and pulls the string to ``string``."""
    P = lambda y, z: h + q @ V3(0, y, z)  # noqa: E731
    for sg in (-1, 1):
        pts = [(3.0, -1.0), (7.0, -2.4), (11.5, -2.2), (15.5, .2), (19.0 - 2.2 * draw, 3.6 + 2.8 * draw), (22.2 - 4.0 * draw, 6.6 + 4.6 * draw)]
        if draw:
            pts = [(a, z + draw * 1.6 * (i / 5) ** 1.4) for i, (a, z) in enumerate(pts)]
        w = (1.3, 1.25, 1.1, .95, .85)
        for i in range(5):
            s.beam(f"bw{sg}{i}", P(pts[i][0] * sg, pts[i][1]), P(pts[i + 1][0] * sg, pts[i + 1][1]), w[i] * .8, w[i], WOOD, over=.45)
        tip = P(pts[5][0] * sg, pts[5][1])
        s.box(f"bt{sg}", tip, (.9, .9, .9), HORN, q)
        a = P(5.6 * sg, -2.2)
        s.box(f"bo{sg}", a, (1.45, 1.0, 1.7), HORN, q)
        s.beam(f"bh{sg}", a, P(6.4 * sg, -5.6), .75, .85, HORN, over=.3)
        s.beam(f"bi{sg}", P(6.4 * sg, -5.4), P(9.2 * sg, -6.6), .55, .6, HORN, over=.3)
        end = string if string is not None else P(0, (pts[5][1]) * 1.0)
        s.beam(f"bs{sg}", tip, end, .2, .2, CORD, over=.1)
    s.box("bg", h + q @ V3(0, 0, -1.0), (1.0, 3.4, 1.1), STRAP, q)


def face(s, P):
    put, at, q = head(s, P, (5.6, 5.9, 5.6), SKIN)
    # one eye shows; the fringe covers the other
    put("ewl", (-2.5, 5.6), (1.35, .85), .3, flat("ece8e0"))
    put("eil", (-2.3, 5.55), (.62, .83), .5, flat("3a1f12"))
    put("ebl", (-2.5, 7.2), (1.7, .55), .8, HAIR, -6 if P["p2"] else 3)
    put("no", (.1, 4.2), (1.0, .7), 1.2, NOSE)
    put("mo", (.2, 2.2), (1.5, .28), .25, SKIND)
    for i, (x, y) in enumerate(((-1.7, 4.0), (-3.0, 3.5), (-3.9, 4.2), (1.8, 3.7), (2.9, 4.1), (3.6, 3.2), (-2.4, 2.9))):
        put(f"fk{i}", (x, y), (.25, .25), .2, SKIND)
    for x, d in SIDE:
        put("ea" + d, (.6, 5.2), (1.0, 1.5), 1.1, SKIN, 0, x)
        put("si" + d, (-2.6, 8.4), (3.2, 3.6), .8, HAIR, 0, x)
        put("sj" + d, (2.6, 9.6), (3.2, 2.4), .8, HAIR, 0, x)
        put("sk" + d, (3.2, 6.4), (.8, 1.9), .7, HAIR, 0, x)
        put("sl" + d, (-3.6, 3.6), (1.9, 2.0), .7, HAIR, 0, x)
    for i, (x, y, w, h) in enumerate(((4.6, 7.6, 1.2, 4.6), (2.9, 7.4, 1.0, 4.8), (1.4, 8.6, .9, 3.5), (.1, 9.4, .8, 2.7), (-1.4, 10.4, 1.0, 1.7), (-3.2, 10.7, 1.1, 1.4), (-4.9, 9.6, .8, 2.4))):
        put(f"fr{i}", (x, y), (w, h), 1.1 + .3 * (i % 2), HAIR, -3 if i < 4 else 2)
    s.box("ht", at((0, 12.2, 0)), (6.0, .9, 6.0), HAIR, q)
    s.box("hu", at((.3, 13.1, .4)), (4.6, .4, 4.8), HAIR, q)
    put("hb", (0, 7.4), (5.9, 5.3), 1.2, HAIR, 0, 2)
    put("hc", (0, 1.8), (4.0, .9), .8, HAIR, 0, 2)
    # blade of grass in the mouth
    g0 = at((-1.2, 2.1, -5.7))
    r = q @ rot(y=16, z=24)
    s.box("g0", g0 + r @ V3(-1.4, 0, -1.0), (1.7, .22, .25), GRASS, r)
    s.box("g1", g0 + r @ V3(-3.6, .1, -1.2), (.9, .5, .3), GRASS, r @ rot(z=24))
    s.box("g2", g0 + r @ V3(-3.4, -.8, -1.2), (.8, .3, .3), GRASS, r @ rot(z=-34))


def limbs(s, P):
    for x, d in SIDE:
        arm(s, P, d, SKIN, SKIN, (2.2, 2.4), (2.0, 2.2))
        s.box("sh" + d, P["S" + d], (2.4, 2.3, 2.7), SKIN, P["R"] @ rot(z=-10 * x), soft="arm")
        e, h = P["E" + d], P["H" + d]
        a = nrm(h - e)
        s.beam("wr" + d, h - a * 4.4, h - a * 2.4, 2.35, 2.5, STRAP, over=.2)
        fist(s, P, d, SKIN, 1.95, SKIND)
        leg(s, P, d, PANTS, SKIN, (2.9, 3.1), (2.3, 2.5))
        kn, an, jo = P["K" + d], P["A" + d], P["J" + d]
        u, c = nrm(kn - jo), nrm(an - kn)
        s.beam("kw" + d, kn - u * 2.4, kn + c * 1.0, 3.35, 3.55, WRAPC, over=.3)
        s.beam("kx" + d, kn - u * 1.6, kn - u * .8, 3.5, 3.7, STRAP, over=.1)
        if x > 0:
            s.beam("ky", jo + u * 4.6, jo + u * 5.8, 3.2, 3.4, WRAPC, over=.1)
        s.beam("bc" + d, an - c * 4.6, an - c * 3.0, 3.1, 3.3, WRAPC, over=.2)
        s.beam("bd" + d, an - c * 3.2, an, 2.8, 3.0, BOOT, over=.6)
        boot(s, P, d, BOOT, SOLE, 2.9, 4.5, 1.9, -1.4)


def arms(s, P):
    if P["p2"]:
        for x, d in SIDE:
            knife(s, "k" + d, P["H" + d], P["Q" + d])
        return
    dr = P["draw"]
    st = P["Hr"] + P["Qr"] @ V3(0, 0, -.6) if dr else None
    bow(s, P["Hl"], P["Ql"], dr, st)
    if dr:
        a, b = st, P["Hl"] + P["Ql"] @ V3(1.2, .8, -4.5)
        q = look(b - a)
        s.beam("ar", a, b, .28, .28, WOOD, over=1.0)
        s.box("ah", b + nrm(b - a) * 1.8, (.35, .9, 1.3), STEELC, q)
        for i in range(3):
            s.box(f"af{i}", a + nrm(b - a) * 2.4, (.14, .9, 1.4), RED, q @ rot(z=120 * i))


PARTS = {f"{ID}_{n}_rm": d for n, d in (("body", body), ("head", face), ("limbs", limbs), ("arms", arms))}

if __name__ == "__main__":
    show(ID, F, PARTS, pose)
