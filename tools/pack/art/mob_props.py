#!/usr/bin/env python3
"""Things the great bosses leave on their stage (docs/modules/mob_remake.md §10, mob/rule/Props.java).

    python3 tools/pack/art/mob_props.py && python3 tools/pack/art/mob_finish.py prop_

World units like the bosses (16 = 1 block), foot on y 0. Every prop is exported at half size about a point 16 above its
foot, so the plugin shows them all at scale 2, lifted one block.
"""
from __future__ import annotations

import math

import numpy as np

import mob_amur as A
import mob_clocara as C
import mob_herald as T
import mob_hessa as H
import mob_isera as I
import mob_orvin as O
import mob_ox as X
import mob_serban as Z
import mob_whale as W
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


def main():
    C0, k = V3(0, 16, 0), .5
    lines = ["# Stage props of the bosses (tools/pack/art/mob_props.py). Generated.", "items:"]
    for n, draw in PROPS.items():
        name = "prop_" + n
        s = Part(name, 1)
        draw(s.frame(""))
        s.frames[""] = [(e, (c - C0) * k + 8, r, h * k, (lambda p, q, f=paint: f((p - 8) / k + C0, q)), g, a)
                        for e, c, r, h, paint, g, a in s.frames[""]]
        s.write(name)
        lines += [f"  mob_body/{name}:", "    type: model", f"    model: mob_body/{name}", f'    textures: {{"0": {{png: item/mob_body/{name}.png}}}}',
                  '    tints: [{type: "minecraft:custom_model_data", index: 0, default: 16777215}]']
    (RP / "items/mob_props.yml").write_text("\n".join(lines) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
