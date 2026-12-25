#!/usr/bin/env python3
"""Things the great bosses leave on their stage (docs/modules/mob_remake.md §10, mob/rule/Props.java).

    python3 tools/pack/art/mob_props.py && python3 tools/pack/art/mob_finish.py prop_

World units like the bosses (16 = 1 block), foot on y 0. Every prop is exported at half size about a point 16 above its
foot, so the plugin shows them all at scale 2, lifted one block.
"""
from __future__ import annotations

import math
import sys

import numpy as np

import mob_amur as A
import mob_isolde as Q
import mob_nailback as B
import mob_ransha as R
import mob_rinomaren as J
import mob_soundowl as S
import mob_undercloud as E
import mob_catcher as K
import mob_clocara as C
import mob_herald as T
import mob_hessa as H
import mob_isera as I
import mob_orvin as O
import mob_millstone as M
import mob_ox as X
import mob_serban as Z
import mob_whale as W
import mob_winch as Y
import mob_tailor as G
import mob_warden as D
import mob_sluice as U
import mob_conductor as N
import mob_veil as V
import mob_velkar as L
from boss_kit import RP, Part
from mob_round import SIDE, V3, flat, rot

PROPS = {}
sin, cos, pi, rad = math.sin, math.cos, math.pi, math.radians


def prop(f):
    PROPS[f.__name__] = f
    return f


@prop
def crate(s):
    s.box("core", (0, 12, 0), (10.6, 10.6, 10.6), H.TIMBERD)
    for i in range(4):
        r = rot(y=90 * i)
        for j in range(4):
            s.box(f"pl{i}{j}", r @ V3(0, 4.2 + 5.2 * j, 10.9), (9.6, 2.35, .7), H.TIMBER, r @ rot(z=.6 * (-1) ** j))
        s.box(f"cr{i}", r @ V3(0, 12, 11.9), (12.6, 1.3, .6), H.TIMBERD, r @ rot(z=43))
        s.box(f"ps{i}", r @ V3(10.9, 12, 10.9), (1.7, 12, 1.7), H.TIMBERD)
        for y in (1.7, 22.3):
            s.box(f"ra{i}{y}", r @ V3(0, y, 11.4), (9.8, 1.6, 1.2), H.TIMBERD, r)
            s.box(f"ir{i}{y}", r @ V3(10.9, y, 10.9), (2.1, 1.5, 2.1), H.IRON)
    for j in range(4):
        s.box(f"lid{j}", (-7.6 + 5.1 * j, 23.2, 0), (2.3, .8, 10.4), H.TIMBER)


@prop
def cart_wheel(s):
    c = V3(0, 16, 0)
    for i in range(12):
        q = rot(x=30 * i)
        s.box(f"rim{i}", c + q @ V3(0, 14, 0), (2.0, 1.7, 4.1), H.TIMBER if i % 5 else H.TIMBERD, q)
        s.box(f"tyre{i}", c + q @ V3(0, 15.7, 0), (2.3, .5, 4.35), H.IRON, q)
    for i in range(6):
        if i == 4:           # one spoke lost
            continue
        q = rot(x=60 * i)
        s.box(f"sp{i}", c + q @ V3(0, 7.4, 0), (1.0, 6.6, 1.2), H.TIMBER, q)
    s.box("hub", c, (3.6, 3.0, 3.0), H.TIMBERD, rot(x=45))
    s.box("cap", c, (4.4, 1.5, 1.5), H.IRON)


@prop
def cog(s):
    c = V3(0, 16, 0)
    s.drum("rim", c, 12.6, 5.0, C.STEEL, rot(z=90), k=6)
    s.drum("face", c, 9.0, 6.0, C.BRASS, rot(z=90), k=4)
    for i in range(12):
        q = rot(x=30 * i)
        s.box(f"t{i}", c + q @ V3(0, 13.6, 0), (2.6, 2.4, 2.3), C.STEEL, q)
    for i in range(3):
        s.box(f"sp{i}", c, (3.3, 8.6, 1.2), C.BRASSD, rot(x=60 * i))
    s.box("hub", c, (4.2, 2.8, 2.8), C.STEELD, rot(x=45))


@prop
def cog_egg(s):
    s.drum("b", (0, 9, 0), 6.6, 9, C.BRASS, k=4)
    for i in range(8):
        q = rot(y=45 * i)
        s.box(f"t{i}", q @ V3(0, 9, 7.2), (1.5, 6.4, 1.3), C.BRASSD, q)
        s.box(f"g{i}", rot(y=45 * i + 22.5) @ V3(0, 9, 6.5), (.45, 5.2, .5), C.AMBER, rot(y=45 * i + 22.5), glow=11)
    s.drum("lo", (0, 1.4, 0), 7.8, 2.4, C.STEELD, k=4)
    s.drum("hi", (0, 17.6, 0), 5.6, 1.6, C.STEEL, k=4)
    s.box("key", (0, 20, 0), (3.2, 1.9, .7), C.BRASS)


@prop
def mirror(s):
    s.box("glass", (0, 25, 0), (9.6, 18, .7), I.pane(V3(0, 25, 0), np.eye(3), V3(9.6, 18, .7)))
    s.box("back", (0, 25, 1.0), (9.0, 17.4, .5), I.ROSED)
    s.box("top", (0, 44, .2), (5.0, 1.4, 1.3), I.ROSE)
    s.box("tip", (0, 46.4, .2), (1.6, 1.6, 1.2), I.SUN, rot(z=45), glow=11)
    for x, k in SIDE:
        s.box("sd" + k, (10.4 * x, 25, .2), (1.1, 17, 1.4), I.ROSE)
        s.box("co" + k, (8.0 * x, 43.0, .2), (3.6, 1.2, 1.2), I.ROSEL, rot(z=-28 * x))
        s.box("ft" + k, (6.0 * x, 5.4, .2), (5.2, 1.4, 1.6), I.ROSE, rot(z=24 * x))
        s.box("sh" + k, (9.0 * x, 2.2, 0), (1.6, 3.4, .8), I.ROSEL, rot(z=22 * x))
    s.box("stem", (0, 3.6, .2), (1.6, 3.6, 1.6), I.ROSED)


@prop
def ice_pillar(s):
    for i, (x, z, h, w, a) in enumerate(((0, 0, 26, 6.4, 0), (5.6, 2, 18, 4.4, 9), (-5.4, -1.6, 20, 4.6, -8), (1.4, -5.6, 13, 3.8, 3), (-1.6, 6, 15, 4.0, -4), (8.8, -3.4, 8, 3.0, 16), (-9, 3.6, 9, 3.2, -15))):
        q = rot(z=-a, y=17 * i)
        s.box(f"c{i}", V3(x, 0, z) + q @ V3(0, h, 0), (w, h, w), O.ICE if i % 2 else O.ICED, q)
        s.box(f"d{i}", V3(x, 0, z) + q @ V3(0, h, 0), (w * 1.02, h * .96, w * .6), O.ICE, q @ rot(y=45))
        s.box(f"t{i}", V3(x, 0, z) + q @ V3(0, 2 * h + 1.0, 0), (w * .62, 1.8, w * .62), O.ICE, q)
    s.box("helm", (0, 20, -6.2), (3.2, 3.6, 1.0), O.STEEL, rot(z=12, x=-5))      # a knight stands inside
    s.box("slit", (0, 20.6, -7.3), (2.2, .5, .3), O.DARK, rot(z=12, x=-5))


@prop
def cradle(s):
    for x, k in SIDE:
        for i in range(5):
            a = -40 + 20 * i
            s.box(f"rk{k}{i}", (11 * x, 21 - 19.5 * cos(rad(a)), 19.5 * sin(rad(a))), (1.1, 1.3, 3.8), H.TIMBERD, rot(x=-a))
    s.box("bot", (0, 7.4, 0), (11.4, 1.0, 8.4), H.TIMBERD)
    for i in range(4):
        r = rot(y=90 * i)
        w, d = (11.6, 8.6) if i % 2 == 0 else (8.6, 11.6)
        s.box(f"rl{i}", r @ V3(0, 19.4, d), (w, 1.0, 1.0), H.TIMBER, r)
        s.box(f"lo{i}", r @ V3(0, 8.6, d), (w, 1.0, .9), H.TIMBER, r)
        n = 6 if i % 2 == 0 else 4
        for j in range(n):
            s.box(f"br{i}{j}", r @ V3(-w + 2 * w * (j + .5) / n, 14, d), (.7, 5.0, .6), H.TIMBER, r)
        s.box(f"ps{i}", ((-1) ** (i // 2) * 11.6, 15, (-1) ** (i % 2) * 8.6), (1.3, 8.4, 1.3), H.TIMBER)
    s.box("bed", (0, 10.4, 0), (10.2, 2.2, 7.4), H.WOOL)
    s.box("emb", (3.4, 12.6, 0), (4.2, 1.4, 4.0), H.F1, rot(y=20), glow=10)
    s.box("emb2", (3.0, 13.6, .4), (2.2, 1.0, 2.4), H.F2, rot(y=48), glow=13)
    s.box("hood", (-10.6, 23.4, 0), (1.0, 4.6, 8.6), H.TIMBER)
    s.box("hood2", (-7.0, 27.4, 0), (4.6, .9, 9.0), H.SHING, rot(z=-9))


@prop
def ember_child(s):
    COAL = H.BARKD
    s.box("bod", (0, 5.4, 1), (4.2, 3.6, 5.2), COAL, rot(x=8))
    s.box("wrap", (0, 5.6, 3.4), (4.6, 3.9, 2.6), H.WOOLD, rot(x=8))
    s.box("hed", (0, 9.2, -5.4), (4.4, 4.2, 4.2), COAL)
    s.box("cap", (0, 11.8, -3.8), (4.8, 2.2, 4.0), H.WOOL, rot(x=-10))
    for x, k in SIDE:
        s.box("eye" + k, (1.8 * x, 9.2, -9.7), (.9, 1.1, .3), H.F3, glow=15)
        s.box("arm" + k, (3.8 * x, 2.6, -5.0), (1.4, 2.7, 1.5), COAL, rot(x=28 * x))
        s.box("leg" + k, (3.0 * x, 1.6, 5.4), (1.5, 1.6, 2.6), COAL)
        s.box("ck" + k, (3.0 * x, 5.4, -3.0), (.6, 2.0, .5), H.F2, rot(z=30 * x), glow=13)
    s.box("mou", (0, 6.9, -9.7), (1.2, .4, .3), H.F2, glow=13)
    H.flame(s, "fl", (0, 12.6, -2.4), 7, 3.4, 2)


@prop
def pit_prop(s):
    A.gallows(s, "g", (0, 0, 0), rot(z=-6), 11, 25, 7)
    for i, (x, z, e) in enumerate(((-13, 3, 5), (11, -7, 4.2), (4, 8, 5.4), (-5, -9, 3.6))):
        s.box(f"r{i}", (x, e * .6, z), (e, e * .8, e), A.RUBBLE, rot(20 * i, 31 * i, 12))


@prop
def boulder(s):
    for i in range(4):
        s.box(f"b{i}", (0, 9, 0), (8.6 - .5 * i, 8.2 - .4 * i, 8.4), A.RUBBLE, rot(22 * i, 40 * i, 15 * i))


@prop
def lamp(s):
    A.lantern(s, "l", (0, 24.8, 0), 1.25)


@prop
def rampart(s):
    """One bay of town wall, as long as 1.9 blocks; the row of them is the arm it laid down."""
    s.box("w", (0, 9, 0), (8, 9, 15.4), s.held(T.STONE, np.eye(3), (3, 4, 5)))
    s.box("c", (0, 18.6, 0), (9.2, 1.2, 15.8), T.ROUGH)
    for z in (-1, 1):
        s.box(f"m{z}", (0, 23, 8 * z), (6.4, 3.6, 4.4), s.held(T.STONE, np.eye(3), (0, 2, 3 * z)))


@prop
def masonry(s):
    """A lump of the tower: courses still bonded, broken all round."""
    for i, (x, y, z, a, b, c) in enumerate(((0, 13, 0, 8.6, 5.2, 7.8), (-1.5, 20, .6, 6.2, 3, 6), (1.6, 6.6, -.8, 5.6, 2.8, 6.4), (6.4, 15.5, 3, 4, 3.2, 3.4), (-6.8, 11, -3, 3.2, 3.6, 4))):
        s.box(f"b{i}", (x, y, z), (a, b, c), s.held(T.STONE if i % 3 else T.ROUGH, np.eye(3), (x + 2, y, z)))


@prop
def log(s):
    """Lies along z, two blocks long."""
    for i in range(3):
        s.box(f"l{i}", (0, 6.4, 0), (5.9, 3.4, 15.6), X.BARK, rot(z=60 * i))
    for e in (-1, 1):
        s.drum16(f"e{e}", (0, 6.4, 15.7 * e), 5.4, .3, X.growth, rot(x=90))
    for z in (-9, 9):
        for i in range(3):
            s.box(f"b{z}{i}", (0, 6.4, z), (6.2, 3.6, 1.0), X.IRON, rot(z=60 * i))


@prop
def stump(s):
    """What is left of an iron oak: the mill never got its blade through."""
    for i in range(4):
        q = rot(y=45 * i)
        s.box(f"t{i}", (0, 12, 0), (11.4, 12, 4.9), X.BARK, q)
        s.box(f"r{i}", q @ V3(10, 3, 0), (5.4, 3.2, 3.2), X.BARK, q @ rot(z=-24))
        s.box(f"u{i}", q @ V3(-10, 2.6, 0), (5.0, 2.8, 2.9), X.BARK, q @ rot(z=24))
        s.box(f"h{i}", (0, 17, 0), (11.9, 1.5, 5.2), X.IRON, q)
    s.drum16("top", (0, 24.2, 0), 10.6, .4, s.held(lambda p, n: X.growth(p[:, [0, 2, 1]], n), np.eye(3), (0, 24, 0)))
    s.box("saw", (4.5, 25.5, 2), (.35, 7.5, 8), X.STEEL, rot(x=20, z=-8))


@prop
def glass_spine(s):
    W.shard(s, "a", 0, 1, 27, dict(p2=False), 0, 6)
    W.shard(s, "b", 5, 1, 14, dict(p2=False), 4, 20)
    W.shard(s, "c", -4, 1, 11, dict(p2=False), -5, -12)


DEEP, SHEEN, GLINT = flat("40596a"), flat("587689"), flat("8fb0c0")
SHADE, SHADE2, FACE, GLOW = flat("0b0f14"), flat("131a21"), flat("b9c4c8"), flat("ffd98a")


def shade(s, k):
    """The crane as the water shows it: flat on the ground, feet at its feet, head toward whoever looks on."""
    for i in range(9):
        a = rad(40 * i)
        s.box(f"o{i}", (15 * sin(a), .25, -19 + 19 * cos(a)), (11, .25 + .03 * (i % 3), 6.5), DEEP, rot(y=-40 * i))
    s.box("om", (0, .3, -19), (17, .3, 17), DEEP)
    for i, (x, z, w) in enumerate(((-17, -6, 5), (15, -9, 6), (-12, -37, 7), (13, -33, 5), (2, 1, 6))):
        s.box(f"r{i}", (x, .75, z), (w, .1, .5), SHEEN if i % 2 else GLINT)
    for x, sd in SIDE:
        s.beam("l" + sd, V3(3.2 * x, .9, 2), V3(2.8 * x, .9, -12), .7, .3, SHADE)
        s.box("f" + sd, (3.4 * x, .9, 2.2), (2.2, .3, .7), SHADE)
    s.box("b0", (0, 1.0, -16), (4.4, .4, 6.4), SHADE)
    s.box("b1", (0, 1.05, -19), (5.2, .4, 3.4), SHADE2)
    reach = k == "lance"
    pts = [(0, -22), (1.4, -27), (-.6, -31.5), (0, -35)] if not reach else [(0, -22), (.6, -26.5), (0, -31), (0, -35.6)]
    for i in range(3):
        s.beam(f"n{i}", V3(pts[i][0], 1.0, pts[i][1]), V3(pts[i + 1][0], 1.0, pts[i + 1][1]), 1.3, .4, SHADE)
    h = pts[-1][1]
    s.box("h", (0, 1.1, h - 1), (1.9, .45, 2.0), FACE, glow=9)
    for x, sd in SIDE:
        s.box("e" + sd, (.9 * x, 1.6, h - 1.4), (.5, .1, .4), SHADE)
    s.box("bk", (0, 1.05, h - 5.6 - 1.5 * reach), (.6 + .5 * reach, .4, 3 + 1.5 * reach), FACE if reach else SHADE2, glow=9 if reach else 0)
    s.box("la", (0, 1.4, -21), (1.0, .35, 1.2), GLOW, glow=15)
    for x, sd in SIDE:
        if (k == "right" and x > 0) or (k == "left" and x < 0):       # this wing is out
            a = V3(4.4 * x, 1.0, -20)
            e = V3(14 * x, 1.0, -27)
            s.beam("w" + sd, a, e, 1.5, .4, SHADE, over=1)
            for i in range(9):
                p = a + (e - a) * (.1 + .11 * i)
                q = rot(y=(4 + 6 * i) * x)
                L = 5 + .7 * i
                s.box(f"q{sd}{i}", p + q @ V3(0, .05 * (i % 2), L), (.95, .3, L), FACE if i % 2 else SHADE, q, 9 if i % 2 else 0)
            for i in range(5):
                q = rot(y=(56 + 19 * i) * x)
                s.box(f"t{sd}{i}", e + q @ V3(0, .1 + .05 * (i % 2), 5.5), (1.1, .3, 5.5), SHADE if i % 2 else FACE, q, 0 if i % 2 else 9)
        else:
            s.box("w" + sd, (5.8 * x, 1.0, -14), (1.3, .35, 7), SHADE2, rot(y=-6 * x))


@prop
def shade_lance(s):
    shade(s, "lance")


@prop
def shade_right(s):
    shade(s, "right")


@prop
def shade_left(s):
    shade(s, "left")


@prop
def fare(s):
    """A coin on the water: step here to pay."""
    for i in range(6):
        s.box(f"c{i}", (0, 1.3, 0), (9.2, 1.0, 5.4 if i % 2 else 5.2), flat("b39a52" if i % 2 else "a48b46"), rot(y=30 * i))
        s.box(f"e{i}", (8.4 * cos(rad(60 * i)), 2.4, 8.4 * sin(rad(60 * i))), (.9, .3, 4.6), flat("d8c078"), rot(y=-60 * i), 10)
    s.box("h", (0, 2.6, 0), (2.4, .25, 2.4), flat("4b3f22"))
    for i in range(4):
        q = rot(y=90 * i)
        s.box(f"m{i}", q @ V3(0, 2.6, 5.2), (.6, .25, 1.5), flat("5f5030"), q)


@prop
def tally_heap(s):
    """What the Catcher throws from hand to hand."""
    K.heap(s, V3(0, 0, 0), .84)


@prop
def tally_stone(s):
    q = rot(x=9, y=20, z=-7)
    c = V3(0, 10, 0)
    s.box("s", c, (9.6, 9.0, 9.4), K.counted(K.STONE, q, c, 9.4, 2), q)


@prop
def mill_wheel(s):
    M.wheel(s, V3(0, 16, 0))


@prop
def bale(s):
    c = V3(0, 9, 0)
    s.box("b", c, (12.5, 8.6, 8.8), M.STRAW)
    for i in range(18):
        a = 1 if i % 2 else -1
        s.box(f"t{i}", c + V3(-11 + 2.6 * (i // 2), -4 + 3.1 * ((i * 5) % 4), 8.9 * a), (1.1, 4.4, .45), M.STRAWD if i % 3 else M.STRAW, rot(z=22 * ((i * 7) % 5 - 2)))
    for i in range(10):
        s.box(f"e{i}", c + V3(12.6 * (1 if i % 2 else -1), -5 + 2.4 * (i // 2), -5 + 2.7 * ((i * 3) % 5)), (1.8, .5, .5), M.STRAW, rot(y=30 * (i % 4) - 40, z=20 * (i % 3) - 20))
        s.box(f"u{i}", c + V3(-9 + 2 * i, 8.7, -5 + 2.6 * ((i * 3) % 5)), (3.2, .45, .6), M.STRAWD if i % 2 else M.STRAW, rot(y=37 * i))
    for x in (-5.5, 5.5):
        s.box(f"r{x}", c + V3(x, 0, 0), (.8, 9.1, 9.3), K.ROPE)


@prop
def furrow(s):
    """Ground the stone has gone over."""
    for i in range(16):
        a = 137.5 * i
        r = 3.2 * math.sqrt(i) * 1.9
        s.box(f"g{i}", (r * sin(rad(a)), .35 + .1 * (i % 3), r * cos(rad(a))), (6.2 - .1 * i, .35 + .1 * (i % 3), 5.4 - .1 * i), M.STONED, rot(y=a))
    for i in range(14):
        s.box(f"l{i}", (-19 + 2.9 * i, .95, 2 * sin(i * 2.1)), (.45, .15, 13 - abs(i - 6.5)), M.PIT if i % 2 else M.RIM, rot(y=6))
    for i in range(9):
        a = rad(40 * i + 9)
        s.box(f"c{i}", (17 * sin(a), 1.4, 17 * cos(a)), (1.6, 1.3, 1.4), M.STONE, rot(y=33 * i, x=20 * i))


@prop
def runner_stone(s):
    with s.turn(np.eye(3), (0, 0, 0), (0, 5, 0)):
        M.stone(s, "u", 0, 5.4, r=16)
        M.hopper(s, 5.4)


@prop
def chain_line(s):
    s.chain("c", [(.35 * sin(i * 2.4), 2.4, -46 + 7.1 * i) for i in range(14)], Y.LINK, 1.55)


@prop
def lever(s):
    s.box("b", (0, 1.6, 0), (3.4, 1.6, 3.4), Y.PLATE)
    s.beam("l", (0, 2, 0), (0, 24, 0), 1.5, 1.5, Y.PLATE)
    s.box("k", (0, 26, 0), (3.6, 4.0, 3.6), Y.RED, rot(y=45))
    s.box("m", (0, 26, 0), (4.0, 1.0, 4.0), Y.YEL, rot(y=45))


@prop
def great_hook(s):
    Y.hook(s, "h", V3(0, 27, 0), np.eye(3), 2.6)
    s.box("b", (0, 32, 0), (5.2, 5.2, 5.2), Y.PLATE)
    s.box("c", (0, 32, 0), (5.7, 1.8, 1.8), Y.LINK)
    s.beam("r", (0, 36, 0), (0, 60, 0), 1.2, 1.2, Y.RUST)


@prop
def tape(s):
    c = V3(0, 8, 0)
    s.box("t", c, (3.4, .5, 24.3), G.ruled(c, rot(x=90)))
    for z in (-24, 24):
        s.box(f"e{z}", c + V3(0, 0, z), (3.6, .7, .7), G.PIN)


def grave(k):
    """A headstone with k notches and as many candles' worth of glow: the number reads from across the hall."""
    def f(s):
        s.box("m", (0, 1.4, 0), (11, 1.4, 6.5), D.SNOW)
        s.box("b", (0, 13, 0), (8.6, 12, 2.6), D.STEEL)
        s.box("t", (0, 26, 0), (6.4, 2.2, 2.5), D.STEEL)
        s.box("c", (0, 28.6, 0), (6.8, .9, 3.0), D.SNOW)
        s.box("d", (7.6, 25.4, 0), (1.6, .8, 2.9), D.SNOW)
        s.box("e", (-7.6, 25.4, 0), (1.6, .8, 2.9), D.SNOW)
        spots = {1: ((0, 0),), 2: ((-3, 0), (3, 0)), 3: ((0, 4), (-3.6, -3), (3.6, -3)), 4: ((-3.2, 3.6), (3.2, 3.6), (-3.2, -3.6), (3.2, -3.6)),
                 5: ((-3.8, 4.4), (3.8, 4.4), (0, 0), (-3.8, -4.4), (3.8, -4.4)), 6: ((-3.4, 5.4), (3.4, 5.4), (-3.4, 0), (3.4, 0), (-3.4, -5.4), (3.4, -5.4))}[k]
        for z in (-1, 1):
            s.box(f"p{z}", (0, 14.6, 2.5 * z), (7.0, 8.6, .4), D.INK)
            for i, (x, y) in enumerate(spots):
                s.box(f"n{z}{i}", (x, 14.6 + y, 2.9 * z), (1.9, 1.9, .5), D.LAMP, rot(z=45), 14)
        for i in range(5):
            s.box(f"g{i}", (-8 + 4 * i, 2.8, -4 + (i % 2) * 8), (2.2, 1.0, 1.8), D.SNOW, rot(y=30 * i))
    return f


for _k in range(1, 7):
    PROPS[f"grave_{_k}"] = grave(_k)


@prop
def coffin_lid(s):
    D.lid(s, V3(0, 1.6, 0), rot(x=90), k=.62)


@prop
def root_spike(s):
    p, w = V3(0, 0, 0), 5.0
    for i in range(6):
        q = p + V3((3, -4, 2.5, -2, 2, 0)[i], 7.4 - .5 * i, (1.5, -1, -2, 1.5, 0, -1)[i])
        s.beam(f"r{i}", p, q, w, w * .92, U.BARK if i % 2 else U.BARKD, over=1.4)
        if i in (1, 2, 3):
            s.beam(f"t{i}", q, q + V3(6.5 * (-1) ** i, 5, 2), 1.4, 1.3, U.BARK)
        p, w = q, w * .76
    for i in range(6):
        a = rad(60 * i)
        s.box(f"c{i}", (6 * sin(a), 1.2, 6 * cos(a)), (2.6, 1.6, 2.2), U.BARKD, rot(y=60 * i, x=24))


@prop
def flood(s):
    """A quarter of the hall's water, seen through."""
    ink = K.mottle(["22343a", "2c444a", "3b5a5d", "567a78"], seed=128, f=.12, top=0)
    s.box("w", (0, 0, 0), (48, .3, 48), ink, alpha=150)


def hood(mouth):
    """An empty hood of the choir. How it opens says what the next bar will be."""
    out, dark, rim = K.mottle(["2f2c4a", "433f66", "565180", "6a6596"], seed=140, f=.35, top=.2), flat("0a0812"), flat("d9b6ff")

    def f(s):
        c = V3(0, 16, 0)
        b = lambda n, p, h, paint, r=None, g=0: s.box(n, c + V3(*p), h, paint, r, g)  # noqa: E731
        b("in", (0, 0, 3), (9.5, 11.5, 8), dark)
        b("bk", (0, 0, 11), (10.5, 12, 1.6), out)
        for x, d in SIDE:
            b("s" + d, (10.6 * x, 1, 0), (1.6, 11, 11.6), out)
            b("t" + d, (12.4 * x, -4.6, 1.5), (1.2, 5.4, 10), out)
            b("u" + d, (8.6 * x, 11.4, -.6), (2.2, 2.0, 11.6), out, rot(z=-40 * x))
            b("v" + d, (8.2 * x, -11.6, -.4), (2.4, 1.8, 11.4), out, rot(z=40 * x))
            b("c" + d, (8.6 * x, 8.6, -11.4), (1.4, 1.6, .7), out)
        b("tp", (0, 13.4, 0), (8.0, 1.4, 11.8), out)
        b("tq", (0, 15.2, 2), (5.6, .9, 8.8), out)
        b("bt", (0, -13.0, 0), (7.6, 1.4, 11.4), out)
        w, h, y = {"idle": (0, 0, 0), "high": (3.4, 9.0, 0), "mid": (4.4, 4.4, 0), "low": (7.6, 2.6, -4.5)}[mouth]
        if not w:
            b("e", (2.4, 2, -5.4), (1.1, 1.1, .5), flat("a45cff"), None, 15)
            return
        for x in (-1, 1):
            b(f"m{x}", (w * x, y, -8.4), (.9, h - .9, .7), rim, None, 15)
            b(f"n{x}", (0, y + h * x, -8.4), (w - .9, .9, .7), rim, None, 15)
            for z in (-1, 1):
                b(f"o{x}{z}", ((w - .9) * x, y + (h - .9) * z, -8.4), (.7, .7, .7), rim, rot(z=45), 15)
    return f


for _k in ("idle", "high", "mid", "low"):
    PROPS["hood_" + _k] = hood(_k)


@prop
def curtain(s):
    """Five blocks of drawn cloth."""
    for i in range(16):
        x = -43.5 + 5.8 * i
        z = 2.6 * sin(i * 1.3)
        for j, (y0, y1) in enumerate(((60, 41), (41, 23), (23, 6 + 3 * ((i * 5) % 4) / 3))):
            s.box(f"c{i}{j}", (x + .6 * (j % 2), (y0 + y1) / 2, z + .8 * sin(i * .9 + j)), (3.4, (y0 - y1) / 2 + .4, 1.3), V.robe(6, -44), rot(y=14 * cos(i * 1.3)))
        for k in range(2):
            L = 3 + 3 * ((i * 3 + k) % 3)
            s.box(f"r{i}{k}", (x - 1.6 + 3.2 * k, 6.5 - L * .5, z), (1.2, L * .5 + 1, .8), V.robe(6, -4))
    for i in range(12):
        s.box(f"t{i}", (-41.8 + 7.6 * i, 60.4 + .8 * sin(i), 0), (4.4, 1.4, 3.6), V.COWL if i % 2 else V.COWLD, rot(z=6 * sin(i * 2)))


def king_hand(side):
    """One of the two bronze hands: palm ahead, fingers up."""
    def f(s):
        was, L.HAND = L.HAND, 1.62
        L.bronze_hand(s, "h", V3(0, 18, 0), rot(z=180), 11, 11, side < 0)
        L.HAND = was
    return f


PROPS["king_hand_r"], PROPS["king_hand_l"] = king_hand(1), king_hand(-1)


@prop
def bell_shard(s):
    """A piece of the great bell, driven into the floor."""
    q = rot(x=9, z=-7)
    with s.turn(q, (0, 0, 0), (0, -3, 0)):
        for j, (y0, y1, r, h0, h1) in enumerate(((0, 10, 30, -40, 34), (10, 20, 27, -44, 38), (20, 31, 24.5, -38, 46), (31, 42, 22.5, -30, 50), (42, 52, 21, -8, 52), (52, 60, 20, 12, 40))):
            n = 7
            for i in range(n):
                a = rad(h0 + (h1 - h0) * (i + .5) / n)
                w = (r + 1.2) * rad(h1 - h0) / n / 2 + .5
                s.box(f"p{j}{i}", (r * sin(a), (y0 + y1) / 2, 20 - r * cos(a)), (w, (y1 - y0) / 2 + .2 + .9 * ((i * 3 + j) % 2), 1.7), L.RIM if j in (0, 3) else L.SOOT if i % 3 else L.SOOTD, rot(y=-math.degrees(a)))
        for i in range(3):
            s.box(f"gl{i}", (-9 + 8 * i, 24 + 7 * i, -6.0 + 1.2 * (i % 2)), (.7, 5.0, .6), L.LIGHT, rot(z=-24 + 30 * (i % 2)), 13)
    for i in range(12):
        a = i * 2.4
        z = 1.6 + 1.6 * ((i * 7) % 5) / 4
        s.box(f"r{i}", ((11 + 1.1 * i) * sin(a), z * .7, -2 + (9 + .8 * i) * cos(a)), (z * 1.4, z, z), (L.SOOT, L.SOOTD, L.RIM)[i % 3], rot(x=30 * i, y=50 * i))


def pool(s, n, r, h, paint, seed):
    """Flat uneven puddle."""
    for i in range(n):
        a = rad(360 / n * i + 11 * seed)
        d = r * (.42 + .16 * sin(i * 2.7 + seed))
        w = r * (.36 + .12 * sin(i * 1.7 + seed))
        s.box(f"p{i}", (d * cos(a), h * (.5 + .12 * (i % 3)), d * sin(a)), (w, h * (.5 + .12 * (i % 3)), w * .8), paint, rot(y=47 * i))
    s.box("pm", (0, h * .6, 0), (r * .5, h * .6, r * .5), paint, rot(y=20))


@prop
def candle(s):
    pool(s, 7, 6.5, 1.1, Z.WAX, 2)
    for i, (x, z, h, w) in enumerate(((0, 0, 7.5, 2.1), (3.6, 1.2, 4.2, 1.5), (-2.8, 2.6, 3.2, 1.4))):
        s.box(f"c{i}", (x, h, z), (w, h, w), Z.WAX, rot(y=17 + 31 * i))
        s.box(f"d{i}", (x + w * .7, h * 1.1, z - w * .8), (.6, h * .55, .6), Z.WAX)
        s.box(f"w{i}", (x, 2 * h + .9, z), (.3, 1.1, .3), Z.BLACK)
        s.box(f"f{i}", (x, 2 * h + 2.9, z), (.95, 1.7, .95), flat("ffcf6e"), rot(y=45), glow=15)
        s.box(f"g{i}", (x, 2 * h + 2.4, z), (.55, .9, .55), flat("fff2c8"), rot(y=10), glow=15)


@prop
def wax(s):
    pool(s, 9, 15, .9, Z.WAX, 5)
    for i in range(4):
        a = rad(90 * i + 30)
        s.box(f"e{i}", (7 * cos(a), 1.25, 7 * sin(a)), (1.6, .2, 1.1), flat("ffb84a"), rot(y=70 * i), glow=9)


@prop
def hush(s):
    """Ground a snuffer has covered: a ring of soot with a dead wick in it."""
    for i in range(20):
        a = rad(18 * i)
        s.box(f"r{i}", (21.5 * cos(a), .35, 21.5 * sin(a)), (1.0 + .3 * (i % 3), .35, 3.6), Z.SNUFF if i % 4 else Z.STOLE, rot(y=-18 * i))
    for i in range(6):
        a = rad(60 * i + 15)
        s.box(f"m{i}", (12 * cos(a), .25, 12 * sin(a)), (3.6, .2, .4), Z.VIO, rot(y=-60 * i - 15), glow=8)
    s.box("w", (0, 1.2, 0), (2.2, 1.2, 2.0), Z.WAX, rot(y=30))
    s.box("k", (.5, 3.0, 0), (.3, .9, .3), Z.BLACK, rot(z=-20))


@prop
def old_serban(s):
    """What sat inside the vestments: a small old man with his hands over his ears."""
    S, T_ = Z.SKIN, Z.V3
    for x, k in SIDE:
        s.box("leg" + k, (3.0 * x, 1.6, -2.6), (1.5, 1.6, 4.6), Z.CLOTHD, rot(y=-14 * x))
        s.box("foot" + k, (4.2 * x, 1.1, -7.4), (1.2, 1.1, 1.8), S)
        s.box("robe" + k, (4.8 * x, 2.2, 1.8), (3.4, 2.2, 5.0), Z.CLOTH, rot(y=20 * x, z=-6 * x))
        el = T_(6.6 * x, 10.5, -2.6)
        s.beam("ua" + k, (3.4 * x, 11.0, .6), el, 1.4, 1.4, Z.CLOTH)
        s.beam("fa" + k, el, (4.7 * x, 15.2, -1.0), 1.0, 1.0, S)
        Z.hand(s, "h" + k, (4.5 * x, 14.6, -1.0), (0, 1, 0), (-x, 0, 0), 1.05, 12, 6, mirror=x)
    s.box("bd", (0, 7.2, .6), (3.8, 4.8, 2.9), Z.CLOTH, rot(x=10))
    s.box("st", (0, 6.4, -2.6), (1.2, 4.2, .5), Z.STOLE, rot(x=10))
    s.box("rag", (0, 1.0, 3.5), (9.5, 1.0, 5.5), Z.CLOTHD, rot(y=8))
    s.box("rag2", (3, 1.6, 6), (4.5, 1.0, 3.0), Z.STOLE, rot(y=-22))
    s.box("hd", (0, 16.4, -1.0), (3.4, 3.5, 3.3), S, rot(x=8))
    s.box("br", (0, 17.3, -4.5), (3.0, .5, .5), Z.HAIRD)
    s.box("ns", (0, 15.9, -4.8), (.7, 1.1, .8), S)
    WHITE = Z.mottle(["b9b2a4", "d6d0c4", "efebe2"], seed=91, f=.5, top=.2)
    for x, k in SIDE:
        s.box("ey" + k, (1.4 * x, 16.5, -4.55), (.75, .2, .3), Z.BLACK, rot(z=-10 * x))
        s.box("wr" + k, (1.5 * x, 15.4, -4.5), (.9, .15, .25), Z.mottle(["9c7a62", "b08c72"], seed=92))
        s.box("sh" + k, (3.2 * x, 15.4, 1.0), (.8, 2.6, 2.2), WHITE)
    for i in range(7):
        L = 3.0 + 1.6 * (1 - abs(i - 3) / 3)
        s.box(f"bd{i}", (-2.6 + .87 * i, 13.4 - L * .6, -4.0 - .3 * (i % 2)), (.5, L * .75, .6), WHITE, rot(x=-6, z=2 * (3 - i)))
    s.box("mu", (0, 14.2, -4.6), (1.9, .5, .5), WHITE)


# ---------------------------------------------------------------------------------- region bosses and duelists (§11)
SOIL, SOILD, SOILL = K.mottle(["4a3624", "5d452e", "70563a"], seed=300, f=.5, top=.1), K.mottle(["2c1f14", "38281a"], seed=301, f=.5), K.mottle(["6b5136", "836544", "9a7a54"], seed=302, f=.6, top=.15)


@prop
def soil(s):
    """Two blocks of a furrow, running along z: a dark trench with the turned earth on both sides."""
    for i in range(5):
        s.box(f"t{i}", (.8 * (-1) ** i, .3, -13 + 6.5 * i), (5.0, .3 + .05 * (i % 2), 3.6), SOILD, rot(y=5 * (-1) ** i))
    for x, d in SIDE:
        for i in range(8):
            z = -14 + 4.0 * i
            h = 2.2 + .9 * ((i * 5 + (x > 0)) % 3)
            s.box(f"r{d}{i}", ((8.6 + .9 * ((i * 3) % 3)) * x, h * .55, z), (3.5 + .5 * (i % 2), h, 2.9), (SOIL, SOILL)[(i * 5 + (x > 0)) % 3 == 0], rot(y=(23 * i) % 50 - 25, z=-24 * x))
        for i in range(5):
            s.box(f"c{d}{i}", ((13.4 + (i * 7) % 4) * x, .9, -13 + 6.4 * i), (1.3, 1.1, 1.2), SOILL if i % 2 else SOIL, rot(x=31 * i, y=40 * i))


@prop
def lynx_shadow(s):
    """The shadow of a lynx on the ground, head towards -z."""
    K0 = flat("1a1210")
    b = lambda n, x, z, w, d, a=0: s.box(n, (x, .3, z), (w, .12, d), K0, rot(y=a), alpha=190)  # noqa: E731
    b("bd", 0, 4, 7.0, 15)
    b("ch", 0, -9, 7.8, 6)
    b("nk", 0, -17, 4.6, 6)
    b("hd", 0, -25, 5.8, 5.4)
    b("mz", 0, -31, 3.0, 2.4)
    b("hp", 0, 18, 7.4, 6)
    b("tl", 1.5, 27, 2.0, 5, -12)
    for x, d in SIDE:
        b("ea" + d, 5.6 * x, -21.5, 1.5, 5.0, 38 * x)
        b("wh" + d, 5.6 * x, -28.5, 5.0, .6, -12 * x)
        b("fl" + d, 8.4 * x, -13.5, 2.4, 8.0, 16 * x)
        b("hl" + d, 8.6 * x, 21.5, 2.6, 8.0, -18 * x)


@prop
def scrap_board(s):
    q = rot(y=12)
    for i, (w, o) in enumerate(((18.0, .8), (19.0, -.8), (17.4, .4))):
        s.box(f"p{i}", q @ V3(o, 2.6 + .3 * (i % 2), -8 + 8.0 * i), (w, 1.4, 3.7), B.MUSTARD, q @ rot(x=2 * (-1) ** i))
    for x in (-10, 9):
        s.box(f"b{x}", q @ V3(x, 4.6, 0), (2.0, 1.1, 14), B.OAK, q @ rot(y=3))
        s.box(f"n{x}", q @ V3(x, 6.0, -8), (.9, .6, .9), B.DARKI, q)
    s.box("f", (4, 1.2, 15), (9, 1.2, 2.0), B.RUST, rot(y=-31))


@prop
def scrap_shield(s):
    B.round_shield(s, V3(0, 5.0, 0), rot(x=81, z=8), 15.5)
    s.box("f", (12, 1.4, -13), (6.5, 1.4, 1.8), B.RUST, rot(y=40))


@prop
def scrap_nails(s):
    for i in range(9):
        a = 40 * i + 11 * (i % 3)
        d = rot(y=a) @ V3(0, .16 + .22 * (i % 3), -1)
        (B.blade if i % 3 == 0 else B.nail)(s, f"n{i}", rot(y=a) @ V3(0, 2.4 + 1.5 * (i % 3), 5), d, 15 + 2.5 * (i % 4), 1.5)
    s.box("k", (0, 2.6, 0), (6, 2.6, 5), B.RUST, rot(y=20))


@prop
def steeple(s):
    """The spire once it stands in the floor by itself."""
    E.spire(s)


@prop
def puddle(s):
    ink = K.mottle(["2c3a40", "384a50", "47605f"], seed=305, f=.1, top=0)
    for i in range(7):
        a = 360 / 7 * i + 8
        d = 19 + 3 * (i % 3)
        s.box(f"w{i}", rot(y=a) @ V3(0, .16 + .03 * i, -d), (13 + 2 * (i % 2), .16, 17 - 2 * (i % 3)), ink, rot(y=a), alpha=200)
    s.box("wm", (0, .42, 0), (22, .16, 22), ink, rot(y=20), alpha=200)
    for i in range(16):
        a = 22.5 * i
        s.box(f"m{i}", rot(y=a) @ V3(0, .7, -(39 + 2.5 * ((i * 5) % 3))), (7.6 + (i % 3), .7 + .3 * (i % 2), 2.4), SOILD, rot(y=a + 8 * (-1) ** i))


@prop
def lure_bell(s):
    """A stolen bell on a chain from the ceiling."""
    s.chain("ch", [V3(0, 64 - 6.4 * i, 0) for i in range(6)], S.CHAINC, .8)
    k = 5.4
    S.bell(s, "b", V3(0, 26, 0), rot(z=4), k)
    s.box("lip", (0, 8.8, 0), (12.6, .9, 12.6), S.BRASS, rot(z=4, y=45))


@prop
def spent_arrow(s):
    q = rot(x=-24, z=8)
    a = V3(0, 0, 0)
    s.box("w", a + q @ V3(0, 11, 0), (.55, 11, .55), J.WOOD, q)
    for i in range(3):
        s.box(f"f{i}", a + q @ V3(0, 19.5, 0), (.25, 2.9, 2.0), J.RED, q @ rot(y=120 * i))
    s.box("e", (0, .5, 0), (1.8, .5, 1.8), SOIL, rot(y=30))


@prop
def snare(s):
    with s.swell(1.7):
        J.trap(s, "t", V3(0, 1.6, 0), rot(x=90))
    for i in range(8):
        a = 45 * i
        s.box(f"o{i}", rot(y=a) @ V3(0, .8, -12.5), (4.6, .5, .5), J.HORN, rot(y=a))


@prop
def drawn_line(s):
    """Three blocks of a line scored into the ground along x."""
    for i in range(12):
        s.box(f"l{i}", (-22 + 4 * i, .35, .5 * sin(i * 1.9)), (2.3, .3, 1.3 + .2 * (i % 2)), SOILD, rot(y=7 * (-1) ** i))
        s.box(f"e{i}", (-22 + 4 * i, .8, 2.4 * (-1) ** i), (1.3, .7, .8), SOILL if i % 3 else SOIL, rot(y=33 * i, x=20 * i))
    for i in range(6):
        s.box(f"g{i}", (-20 + 8 * i, .72, 0), (3.2, .08, .45), flat("cfc8b8"))


def spell_slate(mark):
    def f(s):
        """One slate, its line replaced by a sign one can read from across the ring."""
        s.box("a", (0, 16, 0), (12.6, 15, 1.2), Q.SLATE)
        for y in (30.8, 1.2):
            s.box(f"b{y}", (0, y, 0), (12.8, 1.1, 1.7), Q.SLATEE)
        for x in (-12, 12):
            s.box(f"d{x}", (x, 16, 0), (1.1, 14.6, 1.7), Q.SLATEE)
        ink = flat("a9e6ff")
        for z in (-1.45, 1.45):
            for i, (x, y, w, h, r) in enumerate(mark):
                s.box(f"m{z}{i}", (x, 16 + y, z), (w, h, .2), ink, rot(z=r), glow=15)
    return f


PROPS["slate_fire"] = spell_slate(((0, -7.4, 5.4, 1.2, 0), (-5.6, -3.4, 1.2, 4.2, 14), (5.6, -3.4, 1.2, 4.2, -14), (-3.4, 3.2, 1.2, 4.0, -30), (3.0, 1.6, 1.2, 2.6, 30), (.8, 6.4, 1.2, 3.8, 18), (0, -3.6, 1.6, 2.4, 0)))
PROPS["slate_ice"] = spell_slate(((0, 0, 1.0, 9.4, 0), (0, 0, 1.0, 9.0, 60), (0, 0, 1.0, 9.0, -60), (-2.2, 7.0, .8, 2.2, 45), (2.2, 7.0, .8, 2.2, -45), (-2.2, -7.0, .8, 2.2, -45), (2.2, -7.0, .8, 2.2, 45)))
PROPS["slate_bolt"] = spell_slate(((1.6, 6.0, 1.4, 4.6, -28), (0, 1.4, 4.6, 1.2, 8), (-1.0, -4.2, 1.4, 6.2, -28)))


@prop
def ring_stake(s):
    """Corner of a duel ring: an iron stake and the rope to the next one (4.4 blocks along +x)."""
    s.box("p", (0, 8, 0), (1.3, 9, 1.3), B.BARE, rot(y=45))
    s.box("k", (0, 17.4, 0), (2.0, 1.2, 2.0), B.DARKI)
    s.box("r0", (0, 14.0, 0), (1.9, 1.3, 1.9), K.ROPE, rot(y=20))
    n = 11
    for i in range(n):
        x0, x1 = 70 * i / n, 70 * (i + 1) / n
        y = lambda x: 14 - 5.0 * (1 - (2 * x / 70 - 1) ** 2)  # noqa: E731
        s.beam(f"r{i}a", (x0 - 0, y(x0), 0), (x1, y(x1), 0), .55, .55, K.ROPE, over=.3)
    s.box("fl", (6, 9.4, .3), (1.1, 3.6, .25), flat("a8372c"), rot(z=5))


@prop
def open_fan(s):
    with s.swell(1.8):
        R.fan(s, "f", V3(0, 3, 6), rot(x=-90), 118)


def main():
    """All props, or only the named ones (the item list is always whole)."""
    only = sys.argv[1:]
    C0, k = V3(0, 16, 0), .5
    lines = ["# Stage props of the bosses (tools/pack/art/mob_props.py). Generated.", "items:"]
    for n, draw in PROPS.items():
        name = "prop_" + n
        lines += [f"  mob_body/{name}:", "    type: model", f"    model: mob_body/{name}", f'    textures: {{"0": {{png: item/mob_body/{name}.png}}}}',
                  '    tints: [{type: "minecraft:custom_model_data", index: 0, default: 16777215}]']
        if only and n not in only:
            continue
        s = Part(name, 1)
        draw(s.frame(""))
        s.frames[""] = [(e, (c - C0) * k + 8, r, h * k, (lambda p, q, f=paint: f((p - 8) / k + C0, q)), g, a)
                        for e, c, r, h, paint, g, a in s.frames[""]]
        s.dens = 2. if n.startswith("tally") else 1.
        s.write(name)
    (RP / "items/mob_props.yml").write_text("\n".join(lines) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
