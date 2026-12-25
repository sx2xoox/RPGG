#!/usr/bin/env python3
"""What the region bosses and the duelists leave behind (docs/modules/region_bosses.md): seven head ornaments and the
duelists' own six weapons, cut from the same sculpts as the bosses themselves.

    python3 tools/pack/art/boss_trophies.py [names] && python3 tools/pack/art/mob_finish.py trophy_
    python3 tools/pack/art/boss_trophies.py --items        # displays into the finished models + items/boss_trophies.yml

Head ornaments are drawn in player pixels about the centre of the head (the head is -4..4, -z ahead, +x its right);
weapons in the sculpt's world units about the grip, blade up, edge along z.
"""
from __future__ import annotations

import json
import math
import sys

import numpy as np

import hero_display as HD
import mob_camillo as CA
import mob_coldember as CO
import mob_emptyshadow as EM
import mob_gudrun as GU
import mob_isolde as IS
import mob_nailback as NA
import mob_ottma as OT
import mob_plowbadger as PB
import mob_ransha as RA
import mob_rinomaren as RI
import mob_soundowl as SO
import mob_spareleg as SP
import mob_undercloud as UN
from armor_hero_helms import HEAD_DISPLAY
from boss_kit import RP, Part, local, nrm
from mob_round import V3, look, rot

E3 = np.eye(3)
HEADS, ARMS = {}, {}
SIDES = (-1, 1)


def head(f):
    HEADS[f.__name__] = f
    return f


def arm(family, hold, grip, k, turn=E3):
    def deco(f):
        ARMS[f.__name__] = (family, V3(*hold), V3(*grip), k, turn, f)
        return f
    return deco


# ---------------------------------------------------------------------------------------------------- heads
@head
def plowbadger(s):
    """A badger's pelt, its face over the brow and its paws down past the ears."""
    s.box("cap", (0, 4.75, .4), (4.75, .85, 4.7), PB.FUR)
    s.box("cap2", (0, 5.7, .8), (3.9, .6, 3.8), PB.FURS)
    s.box("sk", (0, 5.7, -3.5), (3.5, 1.5, 2.3), PB.BLACK)
    s.box("st", (0, 6.0, -3.7), (.95, 1.45, 2.5), PB.CREAM)
    for x in SIDES:
        s.box(f"ck{x}", (3.35 * x, 5.0, -3.3), (.55, 1.0, 2.2), PB.CREAM)
        s.box(f"ey{x}", (2.0 * x, 6.0, -5.85), (.5, .28, .12), PB.INK)
        s.box(f"ea{x}", (3.7 * x, 7.4, -1.7), (1.0, .95, .55), PB.BLACK, rot(z=-14 * x))
        s.box(f"et{x}", (3.85 * x, 8.35, -1.7), (.8, .3, .6), PB.CREAM, rot(z=-14 * x))
        s.box(f"fl{x}", (4.75 * x, 2.4, 1.4), (.5, 2.6, 2.7), PB.FUR)
        s.box(f"pw{x}", (4.95 * x, -1.6, -1.6), (.65, 2.3, .95), PB.FURD, rot(x=-6))
        for i in SIDES + (0,):
            s.box(f"cl{x}{i}", (4.95 * x, -4.4, -1.9 + .62 * i), (.2, .85, .2), PB.CLAW, rot(x=-10))
    s.box("sn", (0, 5.2, -7.0), (1.6, 1.0, 1.7), PB.CREAMD)
    s.box("sn2", (0, 5.75, -6.8), (1.0, .7, 1.6), PB.CREAM)
    s.box("ns", (0, 5.75, -8.8), (.85, .6, .45), PB.NOSE)
    for x in SIDES:
        s.box(f"tt{x}", (1.1 * x, 4.1, -8.0), (.22, .5, .22), PB.TEETH)
    s.box("bk", (0, .6, 4.9), (4.7, 4.4, .55), PB.FUR)
    s.box("bk2", (0, -4.4, 5.2), (3.7, 2.0, .5), PB.FURS, rot(x=-7))
    s.box("bk3", (0, .4, 5.4), (1.0, 4.2, .35), PB.CREAM)
    s.box("tl", (0, -7.2, 5.7), (1.2, 1.5, .5), PB.FURD, rot(x=-10))


@head
def nailback(s):
    """An iron cap that every loose nail in the wood has come to live on."""
    s.box("a", (0, 4.7, 0), (4.8, .8, 4.8), NA.DARKI)
    s.box("b", (0, 5.9, .1), (3.9, .7, 3.9), NA.DARKI)
    s.box("c", (0, 6.7, .2), (2.6, .5, 2.6), NA.DARKI)
    for z in SIDES:
        s.box(f"rz{z}", (0, 3.9, 4.75 * z), (5.0, .55, .35), NA.BARE)
        s.box(f"rx{z}", (4.75 * z, 3.9, 0), (.35, .55, 4.5), NA.BARE)
    s.box("vi", (0, 3.6, -5.6), (3.6, .35, .9), NA.RUST, rot(x=16))
    for x in SIDES:
        s.box(f"gd{x}", (4.7 * x, 1.4, -1.5), (.35, 2.2, 1.7), NA.RUST, rot(x=6))
        s.box(f"gr{x}", (5.05 * x, 2.4, -1.5), (.3, .4, .4), NA.NAILC)
    s.box("nk", (0, 1.6, 4.9), (4.2, 1.9, .35), NA.RUST, rot(x=-8))
    n = 0
    for z, y, row in ((-2.6, 5.6, ((-2.4, 3.0), (0, 4.2), (2.2, 3.4))), (-.2, 6.2, ((-3.2, 4.0), (-1.2, 5.6), (1.0, 6.4), (3.0, 4.2))),
                      (2.6, 5.4, ((-3.0, 4.4), (-1.0, 6.2), (1.2, 5.2), (3.2, 3.6)))):
        for x, L in row:
            d = nrm((x * .20 + .06 * (-1) ** n, 1, .34 + .10 * z))
            q, a = look(d, 23 * n), V3(x, y, z)
            s.box(f"n{n}", a + d * L / 2, (.34, .34, L / 2), NA.RUST if n % 4 == 1 else NA.BARE, q)
            if n % 5 == 3:                                                   # a bent one
                s.box(f"n{n}h", a + d * L + q @ V3(.5, 0, .2), (.9, .3, .3), NA.BARE, q @ rot(y=20))
            else:
                s.box(f"n{n}h", a + d * (L + .15), (.95, .95, .3), NA.NAILC, q)
            n += 1


@head
def emptyshadow(s):
    """The lynx's ears and half of its glass face; what is behind them shows through."""
    s.box("bf", (0, 4.1, -4.75), (4.9, .5, .35), EM.SAND)
    s.box("bb", (0, 4.1, 4.75), (4.9, .5, .35), EM.SAND)
    for x in SIDES:
        s.box(f"bs{x}", (4.75 * x, 4.1, 0), (.35, .5, 4.5), EM.SAND)
        q = rot(z=-13 * x, y=-14 * x)
        o = V3(3.1 * x, 4.6, -.6)
        EM.glass(s, f"e{x}", o + q @ V3(0, 2.4, 0), (1.9, 2.6, .5), q)
        EM.glass(s, f"f{x}", o + q @ V3(.1 * x, 5.8, 0), (1.25, 1.3, .45), q)
        s.box(f"g{x}", o + q @ V3(0, 2.2, .1), (.8, 2.0, .25), EM.SAND, q)
        for i in range(3):
            s.box(f"t{x}{i}", o + q @ rot(z=(i - 1) * 9) @ V3(0, 8.4 + .4 * (i == 1), 0), (.2, 1.6 + .3 * (i == 1), .2), EM.FROST, q @ rot(z=(i - 1) * 9))
        EM.glass(s, f"m{x}", (2.3 * x, 2.9, -5.2), (2.2, 1.5, .35), rot(y=-9 * x, z=-9 * x))
        s.box(f"y{x}", (2.2 * x, 2.9, -5.6), (1.0, .32, .15), EM.EYE, rot(y=-9 * x, z=-15 * x), glow=12)
        for i in range(3):
            EM.glass(s, f"r{x}{i}", (5.2 * x, 1.6 - 1.7 * i, -2.4 + 1.1 * i), (.35, 1.5 - .2 * i, 1.0), rot(z=(12 + 5 * i) * x))
    EM.glass(s, "ns", (0, 1.7, -5.6), (.8, .6, .6), rot(x=-14))


@head
def soundowl(s):
    """An owl's face pushed up on the brow, its ear trumpets of feather, and two bells it had not finished listening to."""
    s.box("cap", (0, 4.75, .4), (4.75, .8, 4.6), SO.SNOW)
    s.box("cap2", (0, 5.8, .9), (3.9, .7, 3.6), SO.SNOW)
    s.box("bk", (0, 1.2, 4.9), (4.4, 3.8, .5), SO.DOWN)
    for i in range(5):
        s.box(f"bf{i}", (-3.4 + 1.7 * i, -3.4 + .7 * (i % 2), 5.2), (.75, 1.5, .3), SO.SNOW, rot(x=-9, z=3 * (i - 2)))
    for x in SIDES:
        q = rot(z=8 * x, y=10 * x, x=-12)
        c = V3(2.3 * x, 5.9, -4.2)
        s.box(f"d{x}", c, (2.1, 2.0, .5), SO.FACEC, q)
        for i in range(6):
            a = math.radians(-60 + 48 * i) if x > 0 else math.radians(240 - 48 * i)
            s.box(f"r{x}{i}", c + q @ V3(2.15 * math.cos(a), 2.05 * math.sin(a), -.1), (1.05, .35, .75), SO.RIM, q @ rot(z=math.degrees(a) + 90))
        s.box(f"l{x}", c + q @ V3(0, .1, -.6), (1.0, .2, .15), SO.HOLE, q @ rot(z=-10 * x))
        o = V3(3.6 * x, 6.0, .4)
        for i in range(5):
            r = rot(z=-(16 + 15 * i) * x, y=-(10 + 7 * i) * x)
            L = (2.9, 3.6, 3.7, 3.2, 2.4)[i]
            s.box(f"f{x}{i}", o + r @ V3(0, L, .35 * i - .6), (.85, L, .28), SO.SNOW if i % 2 else SO.DOWN, r)
            s.box(f"h{x}{i}", o + r @ V3(0, 2 * L - .4, .35 * i - .6), (.9, .55, .33), SO.RIM, r)
        s.beam(f"cd{x}", (4.9 * x, 4.4, -1.4), (5.2 * x, 1.6, -1.4), .18, .18, SO.CHAINC, over=0)
        SO.bell(s, f"b{x}", V3(5.2 * x, 1.2, -1.4), E3, .72)
    s.box("bk0", (0, 5.0, -5.3), (.6, 1.1, .8), SO.HORN, rot(x=-24))
    s.box("bk1", (0, 3.9, -5.6), (.4, .6, .45), SO.HORN, rot(x=8))


@head
def coldember(s):
    """Charcoal that went out long ago, on the outside."""
    s.box("in", (0, 4.8, 0), (4.35, 1.0, 4.35), CO.ember, glow=10)
    s.box("in2", (0, 6.0, .3), (2.9, .9, 2.9), CO.ember, glow=12)
    for z in SIDES:
        s.box(f"bz{z}", (0, 4.0, 4.7 * z), (4.95, .6, .4), CO.COAL)
        s.box(f"bx{z}", (4.7 * z, 4.0, 0), (.4, .6, 4.4), CO.COAL)
    L = [(-3.0, 5.6, -2.7, 1.6, 1.15, 1.7), (.6, 5.8, -3.0, 1.55, 1.35, 1.5), (3.6, 5.4, -2.2, 1.0, 1.0, 1.9), (-3.4, 5.6, 1.0, 1.25, 1.2, 1.6),
         (3.2, 5.8, 1.6, 1.4, 1.3, 1.5), (-1.6, 5.7, 3.4, 1.8, 1.2, 1.2), (2.2, 5.4, 4.0, 1.5, 1.0, .8), (-.9, 7.2, -.3, 1.7, 1.0, 1.6), (1.4, 7.0, .8, 1.1, 1.1, 1.3)]
    for i, (x, y, z, a, b, c) in enumerate(L):
        s.box(f"c{i}", (x, y, z), (a, b, c), CO.COAL, rot(x=5 * (-1) ** i, y=11 * ((i * 3) % 5 - 2), z=6 * (-1) ** (i // 2)))
    for x in SIDES:
        s.box(f"ck{x}", (4.7 * x, 2.1, -.2), (.4, 1.5, 1.9), CO.COAL, rot(x=8))
        s.box(f"cg{x}", (4.85 * x, 2.4, -.2), (.4, .25, 1.4), CO.ember, rot(x=24), glow=10)
        for i in range(3):
            a, b, c = V3(4.6 * x, 3.4 - 1.5 * i, 1.8 + .5 * i), V3(7.2 * x, 5.0 - 2.1 * i, 3.4 + .4 * i), V3(9.0 * x, 7.0 - 2.9 * i, 4.4 + .3 * i)
            s.beam(f"g{x}{i}", a, b, .42, .5, CO.PURPLE, over=.3)
            s.beam(f"h{x}{i}", b, c, .3, .38, CO.PURPLE, over=.3)
            for j in range(5):
                t = .15 + .2 * j
                p = a + (b - a) * min(1, 2 * t) + (c - b) * max(0, 2 * t - 1)
                s.box(f"k{x}{i}{j}", p + V3(0, -.75, .15), (.14, .8 - .08 * j, .5), CO.PURPLE, rot(x=14, z=10 * x))


@head
def spareleg(s):
    """A very small bridge. It opens its eyes when nobody is walking on it."""
    s.box("ar", (0, 4.7, 0), (4.8, .8, 4.7), SP.STONE)
    for z in SIDES:
        s.box(f"az{z}", (0, 3.8, 4.7 * z), (4.95, .7, .4), SP.STONE2)
        s.box(f"ax{z}", (4.7 * z, 3.8, 0), (.4, .7, 4.4), SP.STONE2)
    for i in range(3):
        for x in SIDES:
            s.box(f"ey{x}{i}", (x * (1.0 + 1.35 * i), 4.0 + .12 * i, -5.15), (.36, .26, .12), SP.EYE, glow=13)
    n = 11
    X = lambda i: -10 + 2.0 * i  # noqa: E731
    Y = lambda x: 6.1 + .016 * x * x  # noqa: E731
    for i in range(n):
        x = X(i)
        s.box(f"p{i}", (x, Y(x), .12 * ((i * 5) % 3 - 1)), (.82, .32, 3.2 - .2 * (i % 2)), SP.BONE, rot(z=math.degrees(.032 * x), y=2 * ((i * 7) % 3 - 1)))
    for z in SIDES:
        for i in range(n - 1):
            a, b = X(i), X(i + 1)
            s.beam(f"b{z}{i}", (a, Y(a) - .5, 2.2 * z), (b, Y(b) - .5, 2.2 * z), .3, .3, SP.IRON, over=.1)
            s.beam(f"r{z}{i}", (a, Y(a) + 2.3 - .012 * (100 - a * a) * .5, 2.9 * z), (b, Y(b) + 2.3 - .012 * (100 - b * b) * .5, 2.9 * z), .2, .2, SP.IRON, over=.1)
        for x in (-10, 10):
            s.box(f"q{z}{x}", (x, Y(x) + 1.4, 2.9 * z), (.5, 2.4, .5), SP.RAIL)
            s.box(f"qc{z}{x}", (x, Y(x) + 4.0, 2.9 * z), (.7, .35, .7), SP.STONE)
    for x in SIDES:
        for z in SIDES:
            s.box(f"lg{x}{z}", (10.2 * x, 5.4, 2.6 * z), (.3, 1.6, .3), SP.BONE, rot(z=16 * x))
            s.box(f"lh{x}{z}", (10.9 * x, 3.2, 2.7 * z), (.22, 1.0, .22), SP.BONE, rot(z=-14 * x))


@head
def undercloud(s):
    """The top of somebody's belfry, worn a little crooked because that is how it grew."""
    q = rot(z=-7, x=-4)
    o = V3(0, 4.2, 0)
    b = lambda n, c, h, m, r=E3, g=0: s.box(n, o + q @ V3(*c), h, local(m, s.base[0] @ q @ r, s.at(o + q @ V3(*c))) if m in (UN.brick, UN.tiles) else m, q @ r, glow=g)  # noqa: E731
    for z in SIDES:
        s.box(f"rz{z}", (0, 3.7, 4.75 * z), (5.0, .6, .4), UN.BLUE)
        s.box(f"rx{z}", (4.75 * z, 3.7, 0), (.4, .6, 4.5), UN.BLUE)
    b("dr", (0, 1.6, 0), (4.5, 1.7, 4.5), UN.brick)
    for i in range(4):
        r = rot(y=90 * i)
        b(f"w{i}", r @ V3(0, 1.8, -4.55), (.8, .95, .12), UN.SLIT, r)
        b(f"wl{i}", r @ V3(0, .7, -4.7), (1.1, .2, .25), UN.RAILC, r)
    b("ev", (0, 3.5, 0), (5.5, .35, 5.5), UN.RAILC)
    for i, (w, y) in enumerate(((5.0, 4.3), (4.0, 5.7), (3.0, 7.1), (2.0, 8.5), (1.1, 9.9))):
        b(f"t{i}", (.06 * i * i, y, 0), (w, .8, w), UN.tiles)
    b("po", (.9, 12.2, 0), (.28, 2.0, .28), UN.RAILC, rot(z=-8))
    b("ba", (1.15, 13.0, 0), (.6, .6, .6), UN.RAILC, rot(y=45))
    b("va", (1.5, 14.0, .4), (.12, .55, 1.6), UN.RAILC, rot(z=-8))
    b("vt", (1.5, 14.3, 2.2), (.12, .9, .5), UN.RAILC, rot(z=-8))
    for x in SIDES:
        for i in range(3):
            r = rot(z=-(10 + 13 * i) * x, y=(12 + 7 * i) * x)
            p = V3(4.9 * x, 3.6, .8) + V3(1.9 * i * x, -.55 * i * i * .5, .5 * i)
            s.box(f"f{x}{i}", p + r @ V3(1.1 * x, 0, 0), (1.35, .3, 2.0 - .5 * i), UN.BLUE, r)
            s.box(f"e{x}{i}", p + r @ V3(1.1 * x, .05, -(2.0 - .5 * i)), (1.35, .22, .3), UN.EDGE, r)


# ---------------------------------------------------------------------------------------------------- arms
HAND = {"Qr": E3, "Hr": V3(0, 0, 0), "k": "", "st": 0, "p2": False}


@arm("greatsword", (8, -4, 8), (0, -3.6, 0), .60)
def gudrun(s, fr):
    GU.sword(s, HAND)


BOWQ = np.column_stack([(0, 0, -1), (.5 ** .5, .5 ** .5, 0), (.5 ** .5, -.5 ** .5, 0)])


@arm("bow", (4, 11.5, 8), (0, 0, -1), .62, BOWQ)
def rinomaren(s, fr):
    k = None if fr == "" else int(fr[-1])
    nock = None if k is None else V3(0, 0, (11.0, 14.0, 17.0)[k])
    RI.bow(s, V3(0, 0, 0), E3, 0 if k is None else (.45, .75, 1.0)[k], nock)
    for i, (y, a) in enumerate(((-4.4, 14), (-5.0, -10))):                 # grass from the pass
        s.box(f"gr{i}", (1.3, y - 1.6, -.6 + .5 * i), (.12, 1.9, .35), RI.GRASS, rot(x=a))
    if k is not None:
        a, b = nock, V3(.0, 0, -8.0)
        s.beam("ar", a, b, .3, .3, RI.LATH, over=0)
        s.box("ah", b + V3(0, 0, -1.2), (.55, .55, 1.4), RI.STEELC, rot(z=45))
        s.box("ai", b + V3(0, 0, -3.0), (.3, .3, .8), RI.STEELC, rot(z=45))
        for i in range(3):
            s.box(f"af{i}", a + rot(z=120 * i) @ V3(0, .75, 0) + V3(0, 0, -2.0), (.1, .7, 1.7), RI.RED, rot(z=120 * i))


@arm("staff", (8, 1.5, 8), (0, 0, 0), .60)
def isolde(s, fr):
    s.box("st", (0, 6.5, 0), (.85, 32.0, .85), IS.STAFF)
    for n, y in (("a", 38.4), ("b", -25.4), ("c", 30.0)):
        s.box("s" + n, (0, y, 0), (1.15, .8, 1.15), IS.BRASS)
    s.box("sd", (0, 40.2, 0), (.6, 1.2, .6), IS.BRASS, rot(y=45))
    for i in range(5):
        s.box(f"w{i}", (0, -3.2 + 1.7 * i, 0), (1.05, .6, 1.05), IS.CORD)
    s.box("ha", (0, 35.0, 0), (.45, .45, 7.4), IS.BRASS)
    for z, y, lit, r in ((-6.6, 25.0, True, 4), (6.6, 23.0, False, -5)):
        s.beam(f"co{z}", (0, 34.8, z), (0, y + 5.2, z), .18, .18, IS.CORD, over=0)
        with s.swell(.56):
            at = len(s.cur)
            IS.slate(s, f"sl{z}", V3(0, y / .56, z / .56), rot(y=90) @ rot(z=r), lit)
            for j in range(at, len(s.cur)):                                  # writing on both faces
                e = s.cur[j]
                if "w" in e[0][len(f"sl{z}"):] or "v" in e[0][len(f"sl{z}"):]:
                    c = np.array(e[1])
                    s.cur.append((e[0] + "x", V3(-c[0], c[1], c[2]), *e[2:]))


@arm("bellhammer", (8, -4, 8), (0, -8, 0), .80)
def ottma(s, fr):
    at = len(s.cur)
    OT.held(s, {**HAND, "Hl": V3(0, 0, 0)})
    s.cur[at:] = [e for e in s.cur[at:] if not (e[0][0] == "b" and e[0][1:].isdigit())]
    for i in range(6):
        s.box(f"wr{i}", (0, -14.0 + 2.0 * i, 0), (1.45, .55, 1.45), OT.ROPE, rot(z=5))
    s.box("co", (1.7, 14.5, 0), (.25, 3.6, .7), OT.STRAP, rot(z=-6))
    s.box("cp", (2.1, 10.2, 0), (.5, .9, .9), OT.COTTON)


@arm("chain_sickle", (8, 2, 8), (0, 0, 0), .72)
def camillo(s, fr):
    s.box("ha", (0, 1.5, 0), (.95, 9.5, .95), CA.BOOT)
    for i in range(8):
        s.box(f"hw{i}", (0, -5.6 + 1.8 * i, 0), (1.1, .5, 1.1), CA.RUBBER, rot(x=7))
    s.box("hb", (0, 10.8, 0), (1.3, .9, 1.3), CA.STEEL)
    s.box("hc", (0, -8.6, 0), (1.2, .7, 1.2), CA.STEEL)
    with s.swell(1.9):
        at = len(s.cur)
        CA.hook(s, V3(0, 5.6, 0), V3(0, 1, 0), (0, 0, -1))
        assert len(s.cur) > at
    pts = [(0, -9.0, 0), (0, -13.0, 1.4), (0, -15.8, 5.2), (0, -15.4, 9.6), (0, -12.0, 12.6), (0, -7.6, 13.4)]
    CA.links(s, "ch", pts, .5)
    with s.swell(.8):
        CA.anchor(s, V3(0, -7.4, 13.6) / .8, V3(0, 1, .1), (1, 0, 0))


@arm("war_fan", (8, 0, 8), (0, -.6, 0), 1.25, rot(y=90))
def ransha(s, fr):
    RA.fan(s, "f", V3(0, 0, 0), E3, 150)
    for x in SIDES:
        q = rot(z=-79 * x)
        s.box(f"gu{x}", q @ V3(0, 8.4, 0) + V3(0, -.6, 0), (.5, 8.7, .55), RA.LEAF, q)
    s.beam("co", (0, -1.2, 0), (.5, -4.6, 0), .16, .16, RA.SUN, over=.1)
    s.box("be", (.5, -5.3, 0), (.7, .7, .7), RA.BELL, rot(y=45))
    for i in range(3):
        s.box(f"ta{i}", (.5 + .45 * (i - 1), -7.6, .1 * i), (.22, 1.7, .25), RA.SUN, rot(z=6 * (i - 1)))


# ---------------------------------------------------------------------------------------------------- output
MODELS = RP / "models" / "mob_body"
TINT = '    tints: [{type: "minecraft:custom_model_data", index: 0, default: 16777215}]'


def sculpt(name, frames, draw, at, k, about, turn, dens):
    s = Part(name, 1)
    for fr in frames:
        draw(s.frame(fr), fr)
        s.frames[fr] = [(e, turn @ (c - about) * k + at, turn @ r, h * k,
                         (lambda p, n, f=paint: f((p - at) @ turn / k + about, n @ turn)), g, a)
                        for e, c, r, h, paint, g, a in s.frames[fr]]
        P = np.array([c + sg * (np.abs(r) @ h) for _, c, r, h, *_ in s.frames[fr] for sg in SIDES])
        if P.min() < -15.9 or P.max() > 31.9:
            print(f"  {name}/{fr}: outside the model box, {P.min(0).round(1)} .. {P.max(0).round(1)}")
    s.dens = dens
    s.write(name)


def items():
    lines = ["# Head ornaments and duelists' weapons (tools/pack/art/boss_trophies.py). Generated.", "items:"]

    def put(name, display):
        p = MODELS / f"{name}.json"
        d = json.loads(p.read_text(encoding="utf-8"))
        d["display"] = display
        p.write_text(json.dumps(d, separators=(",", ":")) + "\n", encoding="utf-8")

    def entry(item, name, extra=()):
        lines.extend([f"  {item}:", "    type: model", f"    model: mob_body/{name}", f'    textures: {{"0": {{png: item/mob_body/{name}.png}}}}', *extra, TINT])
    gui = {"gui": HD.pose((18, 215, 0), (0, -2.2, 0), .82), "ground": HD.pose((0, 0, 0), (0, 2, 0), .5), "fixed": HD.pose((0, 180, 0), (0, -1.5, 0), .8),
           "thirdperson_righthand": HD.pose((20, 0, 0), (0, 3, 1), .5), "thirdperson_lefthand": HD.pose((20, 0, 0), (0, 3, 1), .5),
           "firstperson_righthand": HD.pose((0, 215, 0), (0, 2, 0), .4), "firstperson_lefthand": HD.pose((0, 145, 0), (0, 2, 0), .4)}
    for n in HEADS:
        g = dict(gui)
        if n == "spareleg":
            g["gui"] = HD.pose((22, 215, 0), (0, -2.0, 0), .62)
        put(f"trophy_{n}", {**HEAD_DISPLAY, **g})
        entry(f"look/{n}", f"trophy_{n}")
    for n, (fam, hold, *_rest) in ARMS.items():
        d = HD.bow_display(tuple(hold)) if fam == "bow" else HD.display_for(fam, tuple(hold), hold[1] + 4 if fam == "greatsword" else None)
        put(f"trophy_{n}", d)
        extra = ()
        if fam == "bow":
            for i in range(3):
                put(f"trophy_{n}_pulling_{i}", d)
            extra = ("    pulling: [" + ", ".join(f"mob_body/trophy_{n}_pulling_{i}" for i in range(3)) + "]",)
        entry(f"look/{n}", f"trophy_{n}", extra)
    (RP / "items" / "boss_trophies.yml").write_text("\n".join(lines) + "\n", encoding="utf-8")


def main():
    if "--items" in sys.argv:
        return items()
    only = sys.argv[1:]
    for n, f in HEADS.items():
        if not only or n in only:
            sculpt(f"trophy_{n}", [""], lambda s, fr, f=f: f(s), V3(8, 8, 8), .8, V3(0, 0, 0), E3, 2.4)
    for n, (fam, hold, grip, k, turn, f) in ARMS.items():
        if not only or n in only:
            sculpt(f"trophy_{n}", ["", *(f"pulling_{i}" for i in range(3))] if fam == "bow" else [""], f, hold, k, grip, turn, 2.0)


if __name__ == "__main__":
    main()
