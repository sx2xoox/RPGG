#!/usr/bin/env python3
"""Gudrun, gatekeeper of the Wolf Pass (docs/modules/mob_remake.md §11.8).

    python3 tools/pack/art/mob_gudrun.py && python3 tools/pack/art/mob_finish.py gudrun

Concept: docs/concepts/region/08_gudrun_*.webp. 2.1 blocks tall. Her greatsword is a gate bolt with its hinge still on it.
Second look: coat thrown off, both hands low on the grip.
"""
from __future__ import annotations

import math

from boss_kit import make, mottle, nrm  # noqa: F401
from duel_kit import E3, FRAMES, Man, arm, axes, boot, eyes, fist, head, leg, panel, show, skirt, split
from mob_round import SIDE, V3, flat, rot

ID, F = "gudrun", "14_duelists.yml"
M = Man(hip=29, hw=6.0, sy=48.5, sw=12.0, au=11.5, al=11.0, lu=12.7, ll=12.6, neck=52.0, ankle=4.0)

SKIN = mottle(["8d837b", "a3988f", "b4a99f"], seed=170, f=.35, top=.08)
SKIND = mottle(["6f6660", "857b74"], seed=171, f=.4)
HAIR = mottle(["b9bab8", "d2d3d0", "e8e8e5"], seed=172, f=.5, top=.1)
NOSE = mottle(["a57c70", "b88d80"], seed=173, f=.4)
WOOL = mottle(["1d2433", "272f42", "323c53", "3f4a63"], seed=174, f=.28, top=.1)
SHIRT = mottle(["1c2130", "282e40", "343b50"], seed=175, f=.28, top=.1)
FUR = mottle(["a89d87", "c9bea6", "e0d7c1", "eee7d5"], seed=176, f=.7, top=.12)
STEEL = mottle(["303136", "434449", "56585e", "71737a"], seed=177, f=.3, top=.22)
STEELD = mottle(["1f2023", "2c2d31", "3a3c41"], seed=178, f=.4, top=.14)
BOLT = mottle(["3f4148", "54575f", "6a6e77", "868a93"], seed=179, f=.26, top=.18)
LEATHER = mottle(["33271f", "463629", "594636"], seed=180, f=.4, top=.12)
WRAP = mottle(["4c2d1c", "6b4128", "845436"], seed=181, f=.8, top=.12)
MOUTH, TEETH = flat("3c2a27"), flat("ddd8cc")


def pose(fr):
    p2, k, st = split(fr)
    if not p2:
        K = dict(r=(18.5, 27.5, -5), rd=(-.70, -.30, -.62), re=(-.3, -.9, .1), l=(-17.5, 27, -2.5))
        v = {"": {}, "a": {}, "b": {},
             "atk_wind": dict(o=(0, -1, 1), lean=(5, -20, 0), head=(-4, 20, 0), r=(15.5, 45.5, -7), rd=(-.80, .46, .55), re=(.45, .85, -.2), er=(.8, -.8, .3), l=(-17, 29, -7), rf=(8, 0, 6, -22), lf=(-7.5, 0, -7)),
             "atk_in": dict(o=(0, -1, -3), lean=(-10, 8, 0), head=(-2, -6, 0), r=(8, 57, -13), rd=(-.15, .72, -.66), re=(0, -.66, -.72), l=(3.5, 50.5, -9), rf=(7, 0, 4, -10), lf=(-7.5, 0, -10)),
             "atk": dict(o=(0, -5, -6), lean=(-30, 6, 0), head=(14, -4, 0), r=(3, 33, -18), rd=(-.05, .13, -.98), re=(0, -.98, -.13), l=(-1.5, 34.5, -10.5), rf=(8, 0, 9, -18), lf=(-7.5, 0, -14)),
             "cast": dict(o=(0, 0, 0), lean=(8, 0, 0), head=(10, 0, 0), r=(10, 33, -14), rd=(0, -1, -.05), re=(0, 0, -1), l=(5.5, 40, -14.5), rf=(8.5, 0, 0, -8), lf=(-8.5, 0, 0)),
             "roll": dict(o=(0, -14, 0), lean=(-62, 10, 0), head=(-16, 0, 0), r=(12, 25, -10), rd=(-.6, -.1, .8), re=(0, -1, 0), l=(-8, 27, -14), rf=(7, 0, 9, 0, -28), lf=(-7, 0, -5))}[k]
    else:
        K = dict(o=(0, -3, 0), lean=(-9, 14, 0), head=(-3, -14, 0), r=(3.5, 27.5, -13), rd=(.90, .20, -.42), re=(.1, -.9, -.3), er=(1, -.2, .4), el=(-1, -.2, .2), rf=(9.5, 0, 3, -20), lf=(-9.5, 0, -4))
        v = {"": {}, "a": {}, "b": {},
             "atk_wind": dict(o=(0, -5, 2), lean=(-4, 42, 0), head=(-6, -38, 0), r=(12, 28, -7), rd=(.80, -.05, .62), re=(.6, -.2, -.8)),
             "atk_in": dict(o=(0, -4, -2), lean=(-12, 4, 0), head=(-2, -6, 0), r=(7, 30, -15), rd=(.62, .05, -.78), re=(-.78, 0, -.62)),
             "atk": dict(o=(0, -5, -5), lean=(-16, -36, 0), head=(0, 30, 0), r=(-3, 34, -15), rd=(-.72, .30, -.62), re=(-.6, .1, .8), rf=(9, 0, 8, -30), lf=(-9.5, 0, -10)),
             "cast": dict(o=(0, -1, 1), lean=(9, 0, 0), head=(8, 0, 0), r=(5, 55, -8), rd=(.12, .96, .22), re=(0, 0, -1)),
             "roll": dict(o=(0, -14, 0), lean=(-62, 10, 0), head=(-16, 0, 0), r=(12, 25, -10), rd=(-.6, -.1, .8), re=(0, -1, 0), rf=(7, 0, 9, 0, -28), lf=(-7, 0, -5))}[k]
    K = {**K, **v}
    if (p2 and k != "roll") or k in ("atk_in", "atk", "cast"):          # both hands on the grip
        d = nrm(K["rd"])
        K["l"] = tuple(V3(*K["r"]) - d * 6.6)
        K["ld"], K["le"] = K["rd"], K["re"]
    if st:
        w = 9.5 if p2 else 8.0
        K.update(rf=(w if p2 else 6.2, 1.8 if st < 0 else 0, -7.5 * st, 0, 10 if st < 0 else -8), lf=(-w if p2 else -6.2, 1.8 if st > 0 else 0, 7.5 * st, 0, 10 if st > 0 else -8))
        b = K.get("o", (0, 0, 0))
        K["o"] = (0, b[1] - .8, 0)
        a = K.get("lean", (0, 0, 0))
        K["lean"] = (a[0] - 2, a[1] + 4 * st, 0)
        if not p2:
            K["l"] = (-17, 28, -3 - 5 * st)
    return M.pose(fr, **K)


def body(s, P):
    p2 = P["p2"]
    with s.turn(P["R"], V3(0, M.hip, 0), P["O"]):
        s.box("ch" + "k" * p2, (0, 43, 0), (10.0, 7.6, 6.4), SHIRT if p2 else WOOL)
        s.box("wa" + "k" * p2, (0, 34.5, 0), (9.0, 4.0, 5.8), SHIRT if p2 else WOOL)
        s.box("nk", (0, 51.6, .6), (4.6, 2.6, 4.4), STEELD)
        # breastplate with its ridge, laps and riveted straps
        for x, d in SIDE:
            s.box("bp" + d, (4.6 * x, 43.4, -6.5), (4.8, 5.6, 1.4), STEEL, rot(y=-9 * x))
            s.box("bq" + d, (3.8 * x, 36.2, -6.4), (4.0, 3.8, 1.5), STEEL, rot(y=-11 * x))
            s.box("br" + d, (4.4 * x, 49.0, -6.0), (4.0, 1.2, 1.3), STEEL, rot(y=-7 * x, z=-10 * x))
            s.box("st" + d, (9.4 * x, 36.6, -1.5), (.6, 1.2, 4.6), LEATHER)
            s.box("su" + d, (9.7 * x, 36.6, -3.4), (.5, 1.0, .9), WRAP)
        s.box("rg", (0, 43.6, -8.2), (.6, 5.4, .5), STEEL)
        s.box("rh", (0, 36.4, -8.1), (.5, 3.6, .5), STEEL)
        s.box("lp", (0, 39.6, -7.5), (7.8, .6, .9), STEELD)
        s.box("b0", (0, 43.8, 6.6), (9.0, 5.8, 1.0), STEEL)
        s.box("b1", (0, 36.6, 6.0), (8.4, 2.6, 1.0), STEEL)
        s.box("b2", (0, 39.4, 6.9), (8.6, .6, .9), STEELD)
        s.box("bz", (0, 43.4, 7.6), (.5, 5.2, .4), STEELD)
        if not p2:
            for x, d in SIDE:                                            # fur collar and lapels
                for i, (X, y, z, w, h) in enumerate(((6.2, 51.2, -4.6, 1.7, 1.9), (7.2, 48.6, -7.4, 1.8, 2.3), (7.0, 44.6, -8.3, 1.7, 2.4), (6.4, 40.6, -8.5, 1.4, 2.4))):
                    s.box(f"fu{d}{i}", (X * x, y, z), (w, h, 1.2), FUR, rot(z=(7 - 4 * i) * x))
                s.box("fs" + d, (7.4 * x, 52.0, 1.0), (1.6, 1.6, 5.0), FUR, rot(z=-14 * x))
            s.box("fb", (0, 52.0, 6.2), (7.4, 1.9, 1.7), FUR, rot(x=8))
        else:
            for x, d in SIDE:
                s.box("sr" + d, (6.8 * x, 50.4, -.6), (3.2, .8, 5.8), LEATHER, rot(z=-16 * x))
    with s.turn(P["B"], V3(0, M.hip, 0), P["O"]):
        s.box("pv", (0, 28.8, 0), (8.6, 3.4, 5.4) if p2 else (7.4, 2.6, 4.2), LEATHER)
        s.box("be", (0, 32.4, 0), (9.8, 1.1, 6.8), LEATHER)
        s.box("bu", (0, 32.4, -7.0), (1.7, 1.5, .6), STEEL)
    if not p2:
        at = skirt(s, P, 32.0, 14.5, (9.4, 6.4), (12.4, 8.8), WOOL, n=(4, 2), gap=3.0, hem=FUR, hh=1.3)
        for i, u in enumerate((-1, 1)):
            e = u * 3.0 / 12.4
            for r in range(2):
                panel(s, f"tr{i}{r}", at("f", e, .5 * r) + V3(-.9 * u - .9, 0, -.7), at("f", e, .5 * r) + V3(-.9 * u + .9, 0, -.7), at("f", e, .5 * r + .5) + V3(-.9 * u - .9, 0, -.7), at("f", e, .5 * r + .5) + V3(-.9 * u + .9, 0, -.7), .8, FUR)
    # ring of keys at her left hip in front, where the concept hangs it
    a = P["U"]((-8.8, 31.0, -7.2 if p2 else -8.0))
    sw = rot(z=6 * P["st"], x={"atk": -22, "atk_wind": 12}.get(P["k"], 0))
    s.box("kh", a + V3(0, .4, 0), (.7, 1.3, .8), STEEL)
    for i, (x, y, w, h) in enumerate(((0, -1.2, 1.6, .5), (0, -5.0, 1.6, .5), (1.8, -3.1, .5, 1.6), (-1.8, -3.1, .5, 1.6))):
        s.box(f"kr{i}", a + sw @ V3(x, y, 0), (w, h, .5), BOLT, sw)
    for i, z in enumerate((-20, -5, 9, 22)):
        q = sw @ rot(z=z)
        o = a + sw @ V3((i - 1.5) * .9, -5.2, -.3 * (i % 2))
        s.box(f"ks{i}", o + q @ V3(0, -3.0, 0), (.42, 3.0, .42), BOLT, q)
        s.box(f"kt{i}", o + q @ V3(.8, -5.2, 0), (.7, .42, .36), BOLT, q)
        s.box(f"ku{i}", o + q @ V3(.7, -4.0, 0), (.5, .36, .36), BOLT, q)


def face(s, P):
    put, at, q = head(s, P, (6.0, 7.2, 6.4), SKIN)
    k, mad = P["k"], P["p2"] or P["k"].startswith("atk")
    eyes(put, 7.2, 2.9, 1.5, .85, brow=HAIR, bt=14 if mad else 9, by=1.7, bw=2.4, lid=SKIND)
    put("nb", (0, 7.0), (.9, 1.6), .9, SKIN)
    put("no", (0, 5.2), (1.5, .9), 1.7, NOSE)
    put("mo", (0, 2.7), (2.4, .45 if not mad else .8), .3, MOUTH, 0)
    if mad:
        put("te", (0, 2.7), (1.9, .4), .5, TEETH)
    put("ml", (0, 3.7), (2.8, .3), .5, SKIND)
    put("cn", (0, .9), (3.0, .9), .8, SKIN)
    for x, d in SIDE:
        put("ln" + d, (3.4 * x, 3.9), (.3, 1.3), .35, SKIND, 16 * x)
        put("ch" + d, (4.6 * x, 5.0), (1.1, .9), .5, SKIN)
        put("jw" + d, (-1.0, 1.7), (4.6, 1.7), .5, SKIN, 0, x)
        put("ea" + d, (.4, 6.4), (1.3, 1.9), 1.3, SKIN, 0, x)
        put("sd" + d, (-3.2, 9.0), (3.2, 4.2), .7, HAIR, 0, x)
        put("sb" + d, (2.6, 11.2), (3.2, 2.0), .6, HAIR, 0, x)
    for i, (x, w) in enumerate(((-3.6, 1.7), (-.6, 1.5), (2.8, 2.0))):
        put(f"fr{i}", (x, 13.0 - .5 * (i % 2)), (w, 1.2), .6, HAIR)
    put("f1", (0, 10.7), (2.4, .28), .25, SKIND)
    put("f2", (.6, 11.7), (1.7, .28), .25, SKIND)
    s.box("ht", at((0, 14.6, .3)), (5.9, 1.0, 6.5), HAIR, q)
    s.box("hu", at((.4, 15.6, .8)), (4.6, .5, 5.2), HAIR, q)
    put("hb", (0, 9.0), (5.9, 5.4), 1.1, HAIR, 0, 2)
    put("hc", (0, 3.0), (4.6, .9), .6, HAIR, 0, 2)


def limbs(s, P):
    p2 = P["p2"]
    for x, d in SIDE:
        cl = SHIRT if p2 else WOOL
        arm(s, P, d, cl, cl, (3.7, 3.9), (3.4, 3.5), tag="k" * p2)
        e, h = P["E" + d], P["H" + d]
        a = nrm(h - e)
        if x > 0:
            s.box("sh" + d + "k" * p2, P["S" + d] + P["R"] @ V3(-.4 * x, .4, 0), (3.9, 3.9, 4.7), cl, P["R"] @ rot(z=-14 * x), soft="arm")
        if not p2:
            s.beam("cu" + d, h - a * 5.2, h - a * 2.4, 4.2, 4.2, FUR, over=.4)
            if x > 0:
                u = nrm(e - P["S" + d])
                s.beam("bd", P["S" + d] + u * 6.0, P["S" + d] + u * 7.6, 4.2, 4.4, FUR, over=.2)
        else:
            s.beam("cv" + d, h - a * 4.2, h - a * 2.6, 3.7, 3.8, SHIRT, over=.2)
        fist(s, P, d, SKIN, 2.7, SKIND)
        leg(s, P, d, LEATHER, STEELD, (4.1, 4.4), (4.1, 4.3))
        kn, an = P["K" + d], P["A" + d]
        c = nrm(an - kn)
        s.beam("gr" + d, kn + c * 1.0, kn + c * 4.6, 4.7, 4.9, STEEL, over=.3)
        f, q = boot(s, P, d, STEELD, STEELD, 4.3, 6.4, 2.4, -2.2)
        s.box("bl" + d, f((0, 1.6, -1.4)), (4.6, 1.0, 4.9), STEEL, q @ rot(x=-14))
        s.box("bm" + d, f((0, .4, -4.6)), (4.5, .9, 3.4), STEEL, q @ rot(x=-10))
        s.box("bn" + d, f((0, -1.4, -7.8)), (4.0, 1.6, 1.4), STEEL, q)
    # the one pauldron, on her left shoulder
    q = P["R"] @ rot(z=17)
    o = P["Sl"]
    u = nrm(P["El"] - o)
    q2 = axes(-u, P["R"] @ V3(0, 0, -1))
    s.box("p0", o + q @ V3(.6, 4.0, 0), (4.6, 1.2, 6.6), STEEL, q)
    s.box("p1", o + q @ V3(-.6, 2.0, 0), (5.2, 1.7, 6.9), STEEL, q)
    s.box("p2", o + q2 @ V3(-1.0, -2.6, 0), (4.6, 1.9, 6.4), STEEL, q2 @ rot(z=-6))
    s.box("p3", o + q2 @ V3(-1.3, -5.6, 0), (4.4, 1.5, 5.9), STEEL, q2 @ rot(z=-9))
    s.box("p4", o + q2 @ V3(-1.6, -7.8, 0), (4.0, 1.1, 5.2), STEELD, q2 @ rot(z=-12))
    s.box("p5", o + q @ V3(4.6, 4.6, 0), (.8, 3.4, 5.6), STEEL, q @ rot(z=-8))
    s.box("p6", o + q @ V3(3.4, -1.4, -6.6), (2.0, 1.9, .9), STEEL, q)
    s.box("p7", o + q @ V3(3.4, -1.4, -7.6), (.8, .8, .4), BOLT, q)


def sword(s, P):
    q, h = P["Qr"], P["Hr"]
    if P["k"] in ("",) or P["st"]:
        pass
    b = lambda n, c, hs, m, r=E3: s.box(n, h + q @ V3(*c), hs, s.held(m, q @ r, h + q @ V3(*c)), q @ r)  # noqa: E731
    b("gp", (0, -3.4, 0), (1.15, 8.4, 1.25), WRAP)
    for i in range(6):
        b(f"gw{i}", (0, -10.2 + 2.7 * i, 0), (1.3, .45, 1.4), LEATHER)
    b("po", (0, -12.9, 0), (2.0, 1.6, 2.2), BOLT)
    b("gd", (0, 5.4, 0), (1.5, 1.2, 7.4), BOLT)
    for z in (-1, 1):
        b(f"ge{z}", (0, 5.4, 7.6 * z), (1.9, 1.7, 1.2), BOLT)
    b("bl", (0, 31.0, 0), (1.05, 25.0, 4.9), BOLT)
    b("bk", (0, 31.0, 3.9), (1.45, 24.8, 1.1), STEEL)
    b("bc", (0, 30.0, -.8), (1.25, 22.0, .9), STEEL)
    b("bn", (0, 9.0, 0), (1.5, 2.2, 5.2), STEEL)
    # the hinge it hung from
    b("h0", (0, 49.4, 0), (1.9, 1.0, 5.7), STEELD)
    for i, y in enumerate((46.4, 52.4)):
        b(f"h{i + 1}", (0, y, .2), (1.75, 2.3, 4.0), STEEL)
        for z in (-2.2, 2.4):
            for x in (-1, 1):
                b(f"r{i}{z}{x}", (1.9 * x, y, z), (.35, .7, .7), STEELD)


PARTS = {f"{ID}_{n}_rm": d for n, d in (("body", body), ("head", face), ("limbs", limbs), ("sword", sword))}

if __name__ == "__main__":
    show(ID, F, PARTS, pose)
