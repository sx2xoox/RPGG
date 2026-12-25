#!/usr/bin/env python3
"""The Spare Leg: a centipede that passes itself off as a hanging bridge (docs/modules/mob_remake.md §11.6).

    python3 tools/pack/art/mob_spareleg.py && for i in spareleg spareleg_seg spareleg_bare spareleg_torn spareleg_tail; do python3 tools/pack/art/mob_finish.py $i; done

Concept: docs/concepts/region/06_spareleg_*.webp. 16 blocks of body in eight links of 2.0, 1.8 high, legs 2.6 across. The head, every link
and the tail are bodies of their own, so the whole can coil and rear (frames up/lean = a link standing on end, or half way).
Second look: link 4 is torn open (spareleg_torn), links 2, 5, 6 and 8 have lost their legs (spareleg_bare).
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import make, mottle, nrm
from mob_round import SIDE, V3, flat, hx, look, noise, ramp, rot

sin, cos, pi = math.sin, math.cos, math.pi
E3, O3 = np.eye(3), (0, 0, 0)
ID, F, SCALE = "spareleg", "13_region_bosses.yml", 1.0
HEADS = ["", "a", "b", "atk", "cast", "atk_wind", "atk_in", "up", "up_wind", "stab"]
LINKS = ["", "a", "b", "atk", "up", "lean", "limp"]
TAILS = ["", "a", "b", "atk"]
FRAMES = HEADS

STONE = mottle(["55574c", "6c6f61", "838675", "9c9f8c"], seed=130, f=.45, top=.18)
STONE2 = mottle(["494b42", "5f6256", "757868"], seed=131, f=.5, top=.12)
BONE = mottle(["9b8a63", "bba97e", "d3c498", "e2d6b0"], seed=132, f=.4, top=.14)
RAIL = mottle(["4b4c42", "626456", "7b7d6c"], seed=133, f=.5, top=.18)
IRON = mottle(["26272b", "383a3f", "4d5056", "696c71"], seed=138, f=.6, top=.2)
FLESH, DARK = mottle(["3f1a1e", "5c2a2e", "753c3d"], seed=134, f=.6), flat("120a0d")
RIB = mottle(["c3b48b", "dccfa8", "ece2c2"], seed=135, f=.6, top=.12)
EYE = flat("b07af0")


def planks(p, n):
    """Three old boards one over another, with the seam between them and long grain."""
    y = p[:, 1] - 15.0
    b = np.floor(y / 4.7)
    k = np.clip(.30 + .16 * np.sin(b * 2.3 + 1) + .55 * (noise(p * V3(.9, 1.6, .16), 1, 136) - .5) + .10 * n[1], 0, .999)
    c = ramp(k * 1.25, [hx("2f1c0f"), hx("472c17"), hx("5f3d20"), hx("77502c")])
    return np.where((np.abs(y - b * 4.7) < .42)[:, None] & (abs(n[1]) < .5), c * .55, c)


def split(p, n):
    return ramp(np.clip(.4 + .9 * (noise(p * V3(1, 1, .3), 1.1, 137) - .5), 0, .999), [hx("5c3a1f"), hx("7c5230"), hx("9b6d42")])


def carved(p, n):
    """Pillar stone, fluted under its head."""
    c = STONE(p, n)
    f = (p[:, 1] > 26.6) & (p[:, 1] < 30.6) & (np.sin(p[:, 0] * 2.2 + p[:, 2] * 2.2) > .35) & (abs(n[1]) < .5)
    return np.where(f[:, None], c * .62, c)


# ---------------------------------------------------------------------------------------------------- a link
def link_pose(fr):
    st = {"a": 1, "b": -1}.get(fr, 0)
    R = {"up": 90, "lean": 46}.get(fr, 0)
    return dict(k=fr, st=st, R=rot(x=R) if R else rot(z=2.5 * st), y=-5.5 if fr == "limp" else .4 * abs(st))


MID = V3(0, 19, 0)


def link(kind):
    def draw(s, P):
        with s.turn(P["R"], MID, (0, P["y"], 0)):
            shell(s, P, kind)
            if kind == "seg":
                legs(s, P)
    return draw


def shell(s, P, kind):
    torn = kind == "torn"
    H = 13.0
    if not torn:
        s.box("pk", (0, 21.6, 0), (10.6, 6.6, H), s.held(planks, E3, O3))
        s.box("pt", (0, 28.4, 0), (8.8, .9, H - .4), s.held(planks, E3, O3))
        for i in range(3):                                               # boards along the back, a little uneven
            s.box(f"pb{i}", (-6.0 + 6.0 * i, 29.4 + .2 * (i % 2), .3 * (i - 1)), (2.8, .5, H - .2 - .5 * (i % 2)), s.held(planks, E3, O3))
    else:
        s.box("pk", (0, 17.6, 0), (10.4, 2.6, H), s.held(planks, E3, O3))
        s.box("in", (0, 21.0, 0), (6.4, 4.6, H - 1.2), FLESH)
        s.box("spn", (0, 27.2, 0), (1.5, 1.3, H - .4), RIB)
        for i in range(5):
            z = -10.4 + 5.2 * i
            for x, d in SIDE:
                pts = [V3(1.0 * x, 27.4, z), V3(7.4 * x, 26.0, z + .5), V3(9.8 * x, 21.4, z + .9), V3((9.2 - .8 * (i % 2)) * x, 16.0 + 1.8 * (i % 2), z + 1.2)]
                for j in range(3):
                    s.beam(f"r{i}{d}{j}", pts[j], pts[j + 1], .85, 1.05, RIB, over=.4)
        for i, (x, y, z, a, b, c, L) in enumerate(((7.0, 29.8, -8.6, 26, 20, 14, 5.8), (-6.4, 30.4, 8.0, -30, -16, -18, 6.4), (8.8, 26.0, 9.6, -16, 24, 60, 3.6), (-9.4, 25.0, -9.6, 18, -20, -64, 4.0), (1.0, 31.0, 1.4, 40, 8, 6, 3.4))):
            s.box(f"sp{i}", (x, y, z), (1.9, .5, L), split, rot(x=a, y=b, z=c))
        for i in range(4):
            s.box(f"sq{i}", (10.0 * (-1) ** i, 20.6 + .8 * (i % 2), -9 + 6.0 * i), (.6, 1.8, 1.0), split, rot(x=22 * (-1) ** i))
    # belly: pale plates, chipped where legs are gone
    s.box("be", (0, 13.0, 0), (8.6, 2.6, H), BONE)
    s.box("bf", (0, 10.7, 0), (7.4, .8, H - 1.6), BONE)
    if kind == "bare":
        for x, d in SIDE:
            s.box("gap" + d, (8.3 * x, 12.0, .4), (.7, 1.9, 4.6), DARK)
            s.box("gaq" + d, (8.6 * x, 12.6, 1.0), (.8, 1.0, 2.2), FLESH)
            for i in range(3):
                s.box(f"chip{d}{i}", (8.9 * x, 10.6 + .9 * (i % 2), -4.6 + 4.4 * i), (.4, .7, .9), BONE, rot(x=24 * i))
    # joint block and two chain rows down each side
    for e in (-1, 1):
        s.box(f"jo{e}", (0, 19.6, 14.0 * e), (6.0, 5.0, 1.5), IRON)
        for x, d in SIDE:
            s.box(f"jp{e}{d}", (10.2 * x, 20.4, 13.4 * e), (1.0, 5.4, .8), IRON)
    for x, d in SIDE:
        X = 11.4 * x
        s.box("bo" + d, (X, 19.6, 0), (1.3, 2.5, 2.6), IRON)
        s.box("bp" + d, (12.9 * x, 19.6, 0), (.6, 1.4, 1.5), IRON)
        for r, y in enumerate((18.2, 21.2)):
            for i in range(6):
                z = -13.4 + 5.36 * i
                fl = i % 2
                s.box(f"c{d}{r}{i}", (X + .3 * x, y, z), ((1.0, .4)[fl], (.42, 1.05)[fl], 2.5), IRON)


def legs(s, P):
    k, st = P["k"], P["st"]
    for x, d in SIDE:
        hp = V3(8.4 * x, 12.6, 0)
        if k in ("up", "lean"):
            kn, ft = V3(16.4 * x, 9.6, -1.0), V3(21.0 * x, 2.4 if d == "l" else .6, 3.0)
            an = ft + V3(-.3 * x, 2.0, 0)
        elif k == "limp":
            kn, ft = V3(16.8 * x, 14.0, -2.0), V3(22.0 * x, 6.0, -6.0 * x)
            an = ft + V3(0, 1.8, 0)
        else:
            go = st * x
            reach = -6.0 * go + (-3 if k == "atk" else 0)
            ft = V3(20.4 * x, 2.6 if go < 0 else 0, reach)
            an = ft + V3(0, 2.2, 0)
            kn = V3(17.0 * x, 15.4 + (1.2 if go < 0 else 0), reach * .45)
        a = hp + (kn - hp) * .45
        s.beam("lu" + d, hp, kn, 1.75, 1.75, RAIL, over=.8)
        q = look(nrm(kn - hp))
        s.box("lv" + d, a, (2.2, 2.2, .7), STONE2, q)                    # turned like the posts of a railing
        s.box("lk" + d, kn, (2.1, 2.1, 2.1), STONE2, q)
        s.beam("ll" + d, kn, an, 1.45, 1.45, RAIL, over=.5)
        q = look(nrm(an - kn))
        m = kn + (an - kn) * .5
        s.box("lm" + d, m, (1.9, 1.9, 1.0), STONE2, q)
        s.box("lf" + d, ft + V3(.5 * x, .9, -.3), (2.4, .9, 1.9), RAIL)


# ---------------------------------------------------------------------------------------------------- head
def head_pose(fr):
    return dict(k=fr, st={"a": 1, "b": -1}.get(fr, 0), up=fr in ("up", "up_wind"),
                gape={"atk_wind": 30, "atk_in": 34, "atk": 5, "cast": 20, "up": 15, "up_wind": 32, "stab": 38}.get(fr, 0),
                claw={"atk_wind": 28, "atk_in": 34, "atk": -16, "cast": 14, "up": 18, "up_wind": 34, "stab": -22}.get(fr, 0),
                R={"atk_wind": rot(x=10), "atk_in": rot(x=-6), "atk": rot(x=-14), "cast": rot(x=6), "stab": rot(x=-78)}.get(fr, rot()),
                O={"atk_wind": V3(0, 1.5, 4), "atk_in": V3(0, .5, -2), "atk": V3(0, -.5, -7), "stab": V3(0, 3, -3)}.get(fr, V3(0, 0, 0)))


def head(s, P):
    with s.turn(P["R"] @ rot(z=2 * P["st"]), (0, 19, 8), P["O"]):
        # neck: a bone collar; behind when it lies, below when the body stands
        if P["up"]:
            s.box("nk", (0, 7.6, 3.4), (8.0, 2.8, 7.0), BONE)
            s.box("nl", (0, 3.0, 3.8), (6.6, 2.6, 5.8), IRON)
            s.box("nm", (0, 4.0, 11.4), (8.6, 4.6, 2.0), s.held(planks, E3, O3))
        else:
            s.box("nm", (0, 19.6, 13.4), (7.2, 6.0, 2.2), IRON)
            s.box("no", (0, 11.2, 7.6), (7.6, 1.8, 6.6), BONE)
        s.box("co", (0, 19.6, 9.6), (9.4, 8.0, 3.4), STONE2)
        s.box("th", (0, 20.0, 5.4), (7.0, 8.6, 1.6), FLESH)
        s.box("ti", (0, 20.0, 3.6), (4.6, 6.4, .5), DARK)
        for x, d in SIDE:
            with s.turn(rot(y=-P["gape"] * x), (9.0 * x, 0, 9.0)):
                half(s, d, x, P)
        for x, d in SIDE:                                                # the two dark mandibles under the pillar
            q = rot(y=-P["claw"] * x + 6 * x)
            with s.turn(q, (9.6 * x, 10.4, 1.0)):
                s.box("ma" + d, (9.8 * x, 10.6, -4.4), (2.0, 2.1, 5.4), IRON, rot(x=-4))
                s.box("mb" + d, (9.4 * x, 9.6, -11.4), (1.8, 1.8, 3.2), IRON, rot(x=-8, y=14 * x))
                s.box("mc" + d, (7.6 * x, 9.0, -15.4), (1.4, 1.3, 2.4), IRON, rot(x=-8, y=36 * x))
                s.box("md" + d, (9.9 * x, 10.6, 1.4), (2.7, 2.7, 2.2), IRON)


def half(s, d, x, P):
    """Half of the pillar: base, fluted neck, two mouldings and the broad slab on top; teeth along the split."""
    c = lambda w: w * .5 * x  # noqa: E731
    s.box("sh" + d, (c(10.0), 18.4, 0), (5.0, 8.6, 8.8), s.held(carved, E3, O3))
    s.box("sb" + d, (c(11.0), 11.4, .2), (5.5, 1.8, 9.4), STONE2)
    s.box("sc" + d, (c(10.8), 28.4, 0), (5.4, 1.9, 9.4), s.held(carved, E3, O3))
    s.box("sd" + d, (c(12.2), 31.2, 0), (6.1, 1.2, 10.6), STONE2)
    s.box("se" + d, (c(14.0), 34.0, 0), (7.0, 1.9, 12.0), STONE)
    s.box("sf" + d, (c(12.8), 36.2, .2), (6.4, .6, 11.0), STONE)
    s.box("sg" + d, (c(9.2), 24.6, -8.9), (4.4, .7, .6), STONE2)
    for i in range(3):
        X = (1.75 + 3.0 * i) * x
        s.box(f"ho{d}{i}", (X, 20.6, -8.75), (1.15, 1.35, .35), DARK)
        s.box(f"ey{d}{i}", (X, 20.6, -8.95), (.75, .9, .35), EYE, glow=15)
    for i in range(3):
        s.box(f"cr{d}{i}", ((10.0 - .1 * i) * x, 14.0 + 4.6 * i, -4.4 + 4.0 * i), (.35, 1.4 + .4 * i, 1.8), STONE2)
    if P["gape"] > 8:                                                    # broken edges of the split
        for i in range(8):
            y = 11.6 + 2.9 * i
            s.box(f"to{d}{i}", (-(.6 + .5 * (i % 2)) * x, y, -6.6 + .4 * (i % 3)), (1.5, .85, 1.4), STONE2 if i % 2 else STONE, rot(z=9 * (-1) ** i))
            if i % 2:
                s.box(f"tp{d}{i}", (-.5 * x, y + .6, -1.6), (1.2, .8, 1.3), STONE2)


# ---------------------------------------------------------------------------------------------------- tail
def tail(s, P):
    k, st = P["k"], P["st"]
    q = rot(y=9 * st, x=-30 if k == "atk" else 0)
    s.box("jo", (0, 19.6, -9.0), (7.6, 7.0, 1.6), IRON)
    s.box("jq", (0, 19.6, -7.0), (8.8, 8.2, 1.2), IRON)
    with s.turn(q, (0, 19.6, -8)):
        for i, (z, L, w) in enumerate(((-3.4, 2.8, 7.0), (1.8, 2.8, 5.4), (6.8, 2.6, 4.3), (11.8, 2.8, 3.1), (17.0, 3.0, 2.0), (22.4, 3.0, 1.1))):
            s.box(f"t{i}", (0, 19.6 - .15 * i, z), (w, w, L), STONE if i % 2 else STONE2)
            if i < 4:
                s.box(f"u{i}", (0, 19.6 - .15 * i, z - L + .6), (w + .6, w + .6, .6), STONE)


PARTS = {f"{ID}_head_rm": head}
pose = head_pose
LINKED = {k: {f"{ID}_{k}_body_rm": link(k)} for k in ("seg", "bare", "torn")}
TAILED = {f"{ID}_tail_body_rm": tail}

if __name__ == "__main__":
    make(ID, F, SCALE, PARTS, HEADS, head_pose, (("frames1", ""),), texel=.9)
    for _k, _p in LINKED.items():
        make(f"{ID}_{_k}", F, SCALE, _p, LINKS, link_pose, (), texel=.9)
    make(f"{ID}_tail", F, SCALE, TAILED, TAILS, lambda fr: dict(k=fr, st={"a": 1, "b": -1}.get(fr, 0)), (), texel=.9)
