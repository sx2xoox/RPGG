#!/usr/bin/env python3
"""Batgari, the plough badger of the fallow field (docs/modules/mob_remake.md §11.1).

    python3 tools/pack/art/mob_plowbadger.py && python3 tools/pack/art/mob_finish.py plowbadger

Concept: docs/concepts/region/01_plowbadger_*.webp. 2.2 blocks at the shoulder, plough up to 3.2, 4.2 long. Attack: it
rears up and comes down with both paws. Second look: the share has snapped off and sits in its right forepaw.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import bend, fur, grain, make, mottle, nrm
from mob_round import SIDE, V3, flat, hx, look, noise, rot

sin, cos, pi = math.sin, math.cos, math.pi
ID, F, SCALE = "plowbadger", "13_region_bosses.yml", 1.0
SWING = ["atk_wind", "atk_in"]
FRAMES = ["", "a", "b", "atk", "cast", *SWING, "p2", "p2_a", "p2_b", "p2_atk", "p2_cast", *("p2_" + x for x in SWING)]

FUR = fur(["4b4239", "675c51", "7d7164", "978a7b"], seed=1)
FURD = fur(["332d27", "463e36", "595047"], seed=2)
FURL = fur(["6f6355", "8f8170", "ab9b86", "c4b49c"], seed=3)
FURS = fur(["564c42", "74685b", "897c6e", "a29483"], seed=13)
CREAM, CREAMD = fur(["b09a78", "d3c09b", "e8dabb", "f3e9d2"], seed=4, top=.1), fur(["6a5844", "8f7a5f", "a8926f"], seed=5)
BLACK = fur(["1b1a20", "26252d", "33323c"], seed=6)
NOSE, INK = mottle(["151317", "252228", "3a363c"], seed=7, f=.6), flat("0c0b0d")
CLAW = mottle(["2b2a2e", "474448", "6d675f", "9b9282"], seed=8, f=.5, top=.3)
PAD = mottle(["211e22", "302b2f"], seed=9, f=.6)
WOOD = grain(["46301c", "64472a", "80603a", "9b7a4e"], seed=10)
RUST = mottle(["6d2d21", "8c3e2c", "a34d38", "b86148"], seed=11, f=.55, top=.1)
IRONG = mottle(["55524f", "716d69", "8f8b86"], seed=12, f=.6, top=.2)
MAW, TEETH = flat("5b2226"), flat("eee5cf")


def face(p, n):
    """Badger mask in head space: a white blaze, black bands through the eyes, white cheeks, brown jaw line."""
    x, y, z = np.abs(p[:, 0]), p[:, 1], p[:, 2]
    j = noise(p, .9, 21) - .5
    out = CREAM(p, n)
    band = (x + .8 * j > 2.5 + .10 * np.maximum(0, -z - 6)) & (y > .1 + .16 * np.maximum(0, -z - 8) + 1.0 * j) & (z < .5)
    out = np.where(band[:, None], BLACK(p, n), out)
    dirt = (y < -5.0 + 1.6 * j) | (z > 1.2 + 2.5 * j)
    return np.where(dirt[:, None], CREAMD(p, n), out)


def snout(p, n):
    x, y, z = np.abs(p[:, 0]), p[:, 1], p[:, 2]
    j = noise(p, .9, 22) - .5
    out = CREAM(p, n)
    out = np.where(((x > 2.0 + .6 * j) & (y > -.2 + .8 * j) & (z < -12.4) & (z > -16.5 + j))[:, None], BLACK(p, n), out)
    return np.where((y < -2.2 + j)[:, None], CREAMD(p, n), out)


def big(paint, k=1.12):
    return lambda p, n: paint(p / k, n)


PIV = V3(0, 18, 16)


def pose(fr):
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "", 1).strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    rear = {"atk_wind": 52, "atk_in": 24, "atk": -7, "cast": -9}.get(k, 0)      # + = chest up
    nod = {"atk_wind": 30, "atk_in": 10, "atk": 6, "cast": 16}.get(k, 0) + 2 * st
    O = V3(.7 * st, 0, 0) + {"atk_wind": V3(0, 5, 6), "atk_in": V3(0, 3, 0), "atk": V3(0, -2.5, -5), "cast": V3(0, -1, 0)}.get(k, V3(0, .5 * abs(st), 0))
    return dict(p2=p2, k=k, st=st, R=rot(x=rear, z=1.8 * st), O=O, nod=nod)


def T(P, q):
    return P["O"] + PIV + P["R"] @ (V3(*q) - PIV)


def turned(s, P):
    return s.turn(P["R"], PIV, P["O"])


# ---------------------------------------------------------------------------------------------------- trunk and plough
A0, A1 = V3(3.2, 33.6, -11.5), V3(-4.6, 50.0, 24.0)


def trunk(s, P):
    with turned(s, P):
        s.box("chest", (0, 24.2, -5.2), (9.6, 9.7, 7.6), FUR, rot(x=-9.8))
        s.box("chestw", (0, 22.6, -5.4), (10.2, 8.4, 6.2), FUR, rot(x=-9.8))
        s.box("bel0", (0, 13.6, -4.6), (8.4, 1.5, 6.6), FURD, rot(x=-6))
        s.box("mid", (0, 22.6, 6.0), (9.0, 9.4, 6.9), FUR, rot(x=8))
        s.box("midw", (0, 20.8, 6.2), (10.3, 7.3, 6.4), FUR, rot(x=8))
        s.box("bel1", (0, 12.6, 6.0), (8.0, 1.3, 6.2), FURD)
        s.box("rump", (0, 19.6, 17.0), (8.6, 8.3, 6.3), FUR, rot(x=15))
        s.box("rumpw", (0, 18.4, 16.8), (9.7, 6.4, 5.6), FUR, rot(x=15))
        s.box("nape", (0, 24.8, -14.4), (7.8, 7.0, 5.0), FUR, rot(x=16))
        s.box("throat", (0, 18.6, -14.6), (6.2, 2.2, 4.6), FURD, rot(x=14))
        for x, k in SIDE:                                              # loose hair where the plates of the coat meet
            s.box("tf" + k, (9.9 * x, 15.4, 1.2), (.9, 3.0, 3.2), FUR, rot(x=10, z=-6 * x))
        plough(s, P)
    w, up = .6 * P["st"], {"atk_wind": 1, "atk_in": .5}.get(P["k"], 0)      # the tail trails behind, also when it stands up
    t0 = T(P, (0, 22 - 6 * up, 22.4))
    t1 = t0 + V3(w, -6.6 + 3 * up, 6.0 + 3 * up)
    s.beam("tail0", t0, t1, 3.2, 2.7, FUR)
    s.beam("tail1", t1, t1 + V3(w, -6.4 + 2 * up, 3.0 + 2 * up), 2.5, 2.2, FURL)


def share(s, n, o, q, k=1.0):
    """The rusted share: a crescent of stepped slabs in the x = 0 plane of q; z runs along the beam, -y away from it."""
    rows = [(1.6, 27.6, 37.4), (3.2, 26.2, 38.0), (4.9, 24.4, 37.2), (6.6, 22.6, 35.8), (8.3, 20.8, 33.8), (9.9, 19.0, 31.2), (11.3, 17.4, 27.6), (12.4, 16.2, 22.6)]
    for i, (v, a, b) in enumerate(rows):
        c = o + q @ (V3(0, -v, (a + b) / 2 - 27) * k)
        s.box(f"{n}{i}", c, (.75 * k, .98 * k, (b - a) / 2 * k), s.held(RUST, q, o), q)
        s.box(f"{n}e{i}", o + q @ (V3(0, -v - .1, a - 27) * k), (.5 * k, .9 * k, .7 * k), IRONG if i > 3 else RUST, q)
        s.box(f"{n}t{i}", o + q @ (V3(0, -v - .3, b - 27 + .5) * k), (.5 * k, .62 * k, .7 * k), RUST, q)


def bracket(s, n, o, q, k=1.0):
    """Riveted iron shoe that holds the share to the beam."""
    s.box(n + "b", o, (2.5 * k, 2.6 * k, 3.0 * k), RUST, q)
    s.box(n + "c", o + q @ (V3(0, -3.6, .6) * k), (1.5 * k, 2.2 * k, 2.0 * k), RUST, q)
    for x in (-1, 1):
        for z in (-1, 1):
            s.box(f"{n}r{x}{z}", o + q @ (V3(2.6 * x, .9 * z, 1.7 * z) * k), (.35 * k, .6 * k, .6 * k), IRONG, q)
        s.box(f"{n}s{x}", o + q @ (V3(1.6 * x, -4.2, .6) * k), (.3 * k, .6 * k, .6 * k), IRONG, q)


def plough(s, P):
    d = nrm(A1 - A0)
    q = look(d)
    L = np.linalg.norm(A1 - A0)
    w = s.held(WOOD, q, A0)
    end = 24.0 if P["p2"] else L
    s.box("sock", A0 + d * 5.2 + V3(0, -1.6, 0), (3.0, 3.4, 2.5), IRONG, q)
    s.box("sock2", (2.0, 31.6, -6.0), (3.6, 1.4, 3.6), IRONG, rot(x=-9.8))
    for x in (-1, 1):
        s.box(f"sockr{x}", A0 + d * 5.2 + q @ V3(3.1 * x, .2, 0), (.35, .7, .7), CLAW, q)
    s.box("beam", A0 + d * 12, (1.75, 1.75, 12), w, q)                # the half that stays
    if not P["p2"]:
        s.box("beam2", A0 + d * (12 + L / 2), (1.72, 1.72, L / 2 - 12), w, q)
        o = A0 + d * 27.5
        bracket(s, "br", o, q)
        share(s, "sh", A0 + d * 27, q)
    else:
        for i, (x, y, l) in enumerate(((-1, .9, 3.0), (.2, 1.1, 1.6), (1.1, .5, 2.6), (-.9, -.9, 1.2), (.5, -1.0, 3.4))):
            s.box(f"spl{i}", A0 + d * (24 + l / 2) + q @ V3(x, y, 0), (.5, .5, l), w, q)


# ---------------------------------------------------------------------------------------------------- head
def head(s, P):
    q = P["R"] @ rot(x=-24 - P["nod"], z=-1.5 * P["st"])
    open_ = {"atk_wind": 17, "atk_in": 20, "atk": 12, "cast": 0}.get(P["k"], 4 if P["p2"] else 0)
    with s.turn(q, (0, 0, 0), T(P, (0, 24.8, -18.0))), s.swell(1.12):
        f, g = (s.held(big(x), np.eye(3), (0, 0, 0)) for x in (face, snout))
        s.box("skull", (0, 1.3, -5.6), (6.6, 4.7, 6.2), f)
        s.box("cheek", (0, -2.6, -4.4), (7.2, 3.6, 5.6), f)
        s.box("brow", (0, 4.4, -8.2), (5.0, 1.8, 3.6), f, rot(x=12))
        s.box("ruff", (0, .2, .8), (6.9, 6.1, 1.6), s.held(CREAMD, np.eye(3), (0, 0, 0)))
        s.box("muz", (0, .1, -13.4), (3.7, 2.6, 4.6), g, rot(x=-5))
        s.box("muz2", (0, .1, -16.6), (3.0, 2.2, 2.6), g, rot(x=-5))
        s.box("nose", (0, .7, -19.3), (2.6, 1.7, 1.2), NOSE)
        s.box("nosed", (0, -1.1, -18.9), (1.0, .8, .9), NOSE)
        for x, k in SIDE:
            s.box("nl" + k, (1.35 * x, .5, -20.4), (.6, .55, .3), INK)
            s.box("nd" + k, (1.0 * x, 1.9, -19.0), (1.0, .6, 1.0), s.held(CREAMD, np.eye(3), (0, 0, 0)))       # soil on the nose
            s.box("eye" + k, (4.6 * x, .9, -11.7), (1.4, .42, .5), INK)
            s.box("lid" + k, (4.6 * x, 1.8, -11.6), (1.8, .55, .7), BLACK, rot(z=-7 * x))
            s.box("bag" + k, (4.6 * x, .1, -11.5), (1.6, .4, .6), BLACK)
            torn = P["p2"] and x > 0
            r = rot(z=-14 * x, y=-10 * x)
            s.box("ear" + k, (5.9 * x, 6.4 - (.9 if torn else 0), -2.8), (1.9, 1.9 - (.8 if torn else 0), .9), BLACK, r)
            s.box("eart" + k, (5.9 * x + (-1.0 * x if torn else 0), 8.4 - (1.0 if torn else 0), -2.8), (2.1 - (1.1 if torn else 0), .75, 1.1), CREAM, r)
            s.box("eari" + k, (5.8 * x, 6.0 - (.6 if torn else 0), -3.8), (1.2, 1.1 - (.4 if torn else 0), .3), CREAMD, r)
            if torn:
                s.box("rip", (7.0, 6.2, -2.8), (.5, 1.0, .8), MAW, rot(z=-34))
        r = rot(x=open_)
        h = V3(0, -3.2, -7.4)
        s.box("jaw", h + r @ V3(0, -.9, -5.0), (3.3, 1.2, 5.2), s.held(CREAMD, np.eye(3), (0, 0, 0)), r)
        if open_:
            s.box("maw", h + r @ V3(0, .5, -5.2), (2.6, .5, 4.4), MAW, r)
            for x, k in SIDE:
                s.box("fl" + k, h + r @ V3(2.4 * x, 1.2, -9.0), (.5, 1.2, .5), TEETH, r)
                s.box("fu" + k, (2.6 * x, -3.0, -16.6), (.5, 1.3, .5), TEETH)
                for i in range(2):
                    s.box(f"ft{k}{i}", (.6 * x + 1.0 * x * i, -2.6, -18.2 + .5 * i), (.4, .7, .35), TEETH)


# ---------------------------------------------------------------------------------------------------- legs
def paw(s, n, c, q, x, w=5.0, claws=5, L=4.6, spread=9, pad=False):
    """Broad digging paw: c = wrist end on the ground, claws ahead along q's -z."""
    s.box(n + "p", c + q @ V3(0, 2.2, -2.2), (w, 2.2, 4.8), FUR, q)
    s.box(n + "k", c + q @ V3(0, 1.8, -7.2), (w * .98, 1.7, 1.2), FURD, q)
    if pad:
        s.box(n + "d", c + q @ V3(0, -.1, -2.4), (w * .62, .3, 2.6), PAD, q)
    for i in range(claws):
        u = i - (claws - 1) / 2
        r = q @ rot(y=-spread * u * .8)
        a = c + q @ V3(u * w * 2 / claws, 1.7, -7.6)
        s.box(f"{n}t{i}", a + r @ V3(0, .1, -.9), (w / claws * .82, 1.3, 1.2), FURD, r)
        s.box(f"{n}c{i}", a + r @ V3(0, -.2, -1.4 - L * .5), (w / claws * .70, .72, L * .5), CLAW, r @ rot(x=-10))
        s.box(f"{n}e{i}", a + r @ V3(0, -.75, -1.5 - L * .96), (w / claws * .52, .42, L * .2), CLAW, r @ rot(x=-20))


def fore(s, P):
    k, st = P["k"], P["st"]
    for x, d in SIDE:
        sh = T(P, (13.4 * x, 24.0, -6.6))
        lift = 3.0 if st * x < 0 else 0
        q = rot(y=-7 * x)
        f = V3(13.6 * x, lift, -8.8 - 5.5 * st * x)                     # wrist on the ground
        if k == "atk_wind":
            f, q = T(P, (22 * x, 33, -23)), rot(z=-12 * x, y=-12 * x) @ rot(x=66)
        elif k == "atk_in":
            f, q = T(P, (15 * x, 24, -27)), rot(x=18, y=-6 * x)
        elif k == "atk":
            f, q = V3(12.5 * x, 0, -20), rot(y=5 * x)
        elif k == "cast":                                                # one paw digs, the other throws soil back
            f, q = V3(10 * x, 1.5 if x > 0 else 4.0, -21 if x > 0 else -12), rot(x=-20 if x > 0 else 26, y=3 * x)
        r0 = P["R"] @ rot(x=-11, z=13 * x)
        wr = f + q @ V3(0, 3.8, 1.4)
        el, _ = bend(sh, wr, 12.5, 11.5, (.35 * x, -.1, 1) if k != "atk_wind" else (.8 * x, -.7, .3))
        up = look(el - sh) @ rot(x=90)
        far = k in ("atk_wind", "atk_in")
        s.box("sh" + d, sh + (el - sh) * (.36 if far else .16), (3.6, 7.4, 5.6), FURS, up if far else r0)
        s.beam("ua" + d, sh, el, 4.0, 4.4, FUR, over=1.4)
        s.beam("fa" + d, el, wr, 4.7, 4.9, FUR, over=1.6)
        s.box("cf" + d, wr + (el - wr) * .06, (5.0, 5.2, 1.0), FURD, look(el - wr))
        if P["p2"] and x > 0:
            # what is left of the plough: the share bound to the paw like one more claw
            b = q @ rot(y=-20, x=-3)
            o = f + q @ V3(5.4, 8.6, -2.0)
            s.box("stk", o + b @ V3(0, 0, -5), (1.9, 1.9, 13.5), s.held(WOOD, b, o), b)
            bracket(s, "bp", o + b @ V3(0, 0, -9.5), b, 1.1)
            share(s, "sp", o + b @ V3(0, 0, -9.5), b @ rot(z=62), 1.2)
            for i in range(3):
                s.box(f"bnd{i}", f + q @ V3(1.4, 2.8, 1.8 - 2.3 * i), (6.4, 2.7, .7), RUST if i % 2 else FURD, q @ rot(y=4 * i - 4))
        paw(s, "pw" + d, f, q, x, pad=k == "atk_wind")


def hind(s, P):
    st, k = P["st"], P["k"]
    for x, d in SIDE:
        hp = T(P, (11.2 * x, 17.6, 17.2))
        lift = 2.4 if st * x > 0 else 0
        f = V3(11.6 * x, lift, 20.5 + 5.0 * st * x + (2 if k == "atk_wind" else 0))
        q = rot(y=-8 * x)
        an = f + V3(0, 3.6, 1.2)
        kn, _ = bend(hp, an, 9.5, 9.5, (.2 * x, 0, -1))
        r0 = P["R"] @ rot(x=15, z=6 * x)
        s.box("th" + d, hp + (kn - hp) * .16, (3.4, 7.2, 5.7), FURS, r0 if k != "atk_wind" else look(kn - hp) @ rot(x=90))
        s.beam("sk" + d, hp, kn, 3.5, 4.4, FUR, over=1)
        s.beam("sn" + d, kn, an, 3.9, 4.2, FUR, over=1.4)
        paw(s, "ft" + d, f, q, x, 4.3, 5, 2.4, 6)


PARTS = {f"{ID}_{n}_rm": d for n, d in (("trunk", trunk), ("head", head), ("fore", fore), ("hind", hind))}

if __name__ == "__main__":
    make(ID, F, SCALE, PARTS, FRAMES, pose, texel=1.0)
