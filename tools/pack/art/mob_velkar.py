#!/usr/bin/env python3
"""Velkar, the Hushed King: a giant of bone under his own broken bell (docs/modules/mob_remake.md §9.4).

    python3 tools/pack/art/mob_velkar.py && python3 tools/pack/art/mob_finish.py velkar

Concept: docs/concepts/velkar_concept_king.png (phase 1), docs/concepts/velkar_concept_king_p2.png (attack, phase 2).
Everything is authored in one world space: 1 unit = 1/16 block at the size he has in game, ground y 0, x to his right,
-z ahead of him, about 160 units (5.5 players) tall. Each part is then fitted into the 48 unit model box on its own;
``export`` prints and writes the ``at``/``scale`` of every part into content/mobs/11_velkar.yml.
"""
from __future__ import annotations

import math
import re
from pathlib import Path

import numpy as np

from boss_kit import Part, local, mottle
from mob_round import SIDE, V3, flat, hx, look, noise, ramp, rot

sin, cos, pi = math.sin, math.cos, math.pi
RP = Path(__file__).resolve().parents[3] / "resourcepack"
CONTENT = RP.parent / "plugin/src/main/resources/content/mobs/11_velkar.yml"
SCALE = 2.6  # scale: of the mob in the content file (hitbox 1.6 x 5.1)
# the swing of the weapon arm is posed by hand: a chain that unwinds cannot be interpolated link by link
SWING = ["atk_wind", "atk_in", "p2_atk_wind", "p2_atk_in"]
FRAMES = ["", "a", "b", "atk", "cast", "p2", "p2_a", "p2_b", "p2_atk", "p2_cast"]


# ---------------------------------------------------------------------------------------------------- paint
BONE = mottle(["82785f", "aea58b", "cfc6ac", "e2dac3", "f1ebd9"], seed=1, top=.20)
BONED = mottle(["6b624d", "8f866d", "b3aa90", "cdc4aa"], seed=2)
SOOT = mottle(["2c201a", "493629", "66503e", "7d6450", "977b63"], seed=3, top=.16)
SOOTD = mottle(["1d1511", "32261e", "49382c", "5e4a3b"], seed=4)
RIM = mottle(["574234", "7a614d", "997e66", "b0957c"], seed=5, top=.2)
IRON = mottle(["17171d", "25252e", "353541", "4a4a59"], seed=6, top=.2)
CLOTH = mottle(["070708", "0f0f11", "18181b", "242428"], seed=7, f=.3)
PIT = flat("050507")
EYE = flat("c9f8ff")
LIGHT = lambda p, n: ramp(.25 + .8 * noise(p, .3, 9), [hx("4fc3e8"), hx("86e2fb"), hx("c4f5ff"), hx("f4feff")])  # noqa: E731


def bell_paint(base, cracks=((0.35, 0), (3.6, 4))):
    """Bronze with black cracks running down it: jagged lines at the given headings (rad, 0 = front)."""
    def f(p, n):
        c = base(p, n)
        a = np.arctan2(p[:, 0], -p[:, 2])
        r = np.hypot(p[:, 0], p[:, 2])
        y = p[:, 1]
        for a0, seed in cracks:
            j = np.floor((y + 500) / 3.0)
            zig = (np.sin(j * 12.9 + seed * 7.7) * .5 + np.sin(j * 4.1 + seed)) * 2.0
            slope = .55 * y * (1 if seed % 2 == 0 else -1)
            d = ((a - a0 + pi) % (2 * pi) - pi) * r - zig - slope
            hit = (np.abs(d) < 1.05) & (np.abs(y) < 22)
            edge = (np.abs(d) < 2.0) & (np.abs(y) < 22)
            c = np.where(edge[:, None], c * .72, c)
            c = np.where(hit[:, None], hx("0b0807"), c)
        return c
    return f


# ---------------------------------------------------------------------------------------------------- pose
def pose(fr):
    """Joints of a frame. ``lean`` turns the trunk about the hips; arms are world points."""
    p2 = fr.startswith("p2")
    k = fr.replace("p2", "").strip("_")
    st = {"a": 1, "b": -1}.get(k, 0)
    P = dict(p2=p2, st=st, atk=k == "atk", cast=k == "cast", key=k)
    r = rot(x=0)
    if not p2:
        P["lean"] = rot(x=1.0 * st, z=.8 * st)
        P["rarm"] = [V3(31, 77, 1 + st), V3(33, 60, -5 + 2 * st)]
        P["larm"] = [V3(-34, 76, -7), V3(-14.5, 91.5, -27)]
        if P["atk"]:
            P["lean"] = rot(x=9, y=16, z=-4)
            P["rarm"] = [V3(39, 82, -16), V3(42, 72, -36)]
        if P["cast"]:
            P["lean"] = rot(x=-9)
            P["rarm"] = [V3(38, 92, 2), V3(46, 112, -8)]
            P["larm"] = [V3(-39, 88, -2), V3(-48, 104, -14)]
    else:
        P["lean"] = rot(x=-4 + st, z=.8 * st)
        P["rarm"] = [V3(36, 81, 0), V3(47, 66 + 1.5 * st, -8)]
        P["larm"] = [V3(-36, 81, 0), V3(-47, 66 - 1.5 * st, -8)]
        if P["atk"]:
            P["lean"] = rot(x=14, y=14)
            P["rarm"] = [V3(36, 88, -20), V3(30, 74, -44)]
            P["larm"] = [V3(-40, 86, 8), V3(-52, 78, 2)]
        if P["cast"]:
            P["lean"] = rot(x=-12)
            P["rarm"] = [V3(40, 98, 0), V3(50, 118, -10)]
            P["larm"] = [V3(-40, 98, 0), V3(-50, 118, -10)]
    if k == "atk_wind":
        P["lean"] = rot(x=-3, y=-6, z=1.5) if not p2 else rot(x=-9, y=-5)
        P["rarm"] = [V3(32, 78, 8), V3(37, 63, 13)] if not p2 else [V3(38, 85, 9), V3(47, 80, 22)]
        P["hand"] = (V3(.45, .75, -.35), V3(-.1, .3, -1), 22, 13)
    if k == "atk_in":
        P["lean"] = rot(x=4.5, y=8, z=-2) if not p2 else rot(x=5, y=7)
        P["rarm"] = [V3(37, 80, -7), V3(43, 67, -21)] if not p2 else [V3(38, 86, -10), V3(43, 73, -27)]
        P["hand"] = (V3(.35, .25, -1), V3(0, .15, -1), 18, 14)
    hip = V3(0, 60, 3)
    P["T"] = lambda q, R=P["lean"]: R @ (V3(*q) - hip) + hip
    P["hip"] = hip
    return P


# ---------------------------------------------------------------------------------------------------- body
def trunk(s, P):
    R = P["lean"]
    with s.turn(R, P["hip"]):
        # spine: knuckled, bowed back
        sp = [V3(0, 63, 4), V3(0, 72, 8), V3(0, 82, 10), V3(0, 92, 9), V3(0, 101, 5), V3(0, 107, 0)]
        for i in range(11):
            t = i / 10 * (len(sp) - 1)
            j = min(int(t), len(sp) - 2)
            c = sp[j] + (sp[j + 1] - sp[j]) * (t - j)
            q = rot(x=-math.degrees(math.atan2((sp[j + 1] - sp[j])[2], (sp[j + 1] - sp[j])[1])) * -1)
            s.box(f"vert{i}", c, (3.0, 1.75, 2.9), BONE, q)
            s.box(f"spur{i}", c + q @ V3(0, -.4, 3.9), (1.0, 1.35, 1.7), BONED, q @ rot(x=-20))
        # five pairs of ribs: out of the spine, round the side, down to the breastbone
        for i, (y, w, zf, ys) in enumerate([(100, 14, -9.5, 97.5), (93.5, 17.5, -12, 90.5), (86.5, 18.5, -13, 83), (79.5, 17.5, -12.5, 76.5), (73, 14.5, -9, 0)]):
            zb = 8.5 - .35 * abs(i - 2)
            for x, k in SIDE:
                pts = [V3(2 * x, y + 1.5, zb), V3(w * .72 * x, y + 1.8, zb - 1.0), V3(w * x, y - .4, 0), V3(w * .86 * x, y - 3.4, zf * .75)]
                pts.append(V3(2.2 * x, ys, zf - .6) if ys else V3(w * .5 * x, y - 5.4, zf - .5))
                for j in range(len(pts) - 1):
                    s.beam(f"rib{i}{k}{j}", pts[j], pts[j + 1], 1.55, 1.95 - .1 * j, BONE if j else BONED, over=.9)
        for j, (y, h, w) in enumerate([(97.5, 3.2, 3.6), (91.2, 3.3, 2.9), (84.8, 3.3, 2.7), (78.4, 3.2, 2.5), (73.6, 1.9, 1.7)]):
            s.box(f"stern{j}", (0, y, (-10.6, -12.6, -13.6, -13.2, -12.2)[j]), (w, h, 1.5), BONE, rot(x=(-14, -10, -2, 6, 12)[j]))
        for x, k in SIDE:
            s.beam("clav" + k, (2.4 * x, 99.5, -10), (13 * x, 103.5, -8), 1.8, 1.8, BONE)
            s.beam("clavo" + k, (13 * x, 103.5, -8), (22 * x, 103, -1), 1.8, 1.9, BONE)
            # shoulder blade: a broad worn plate with its ridge
            s.box("scap" + k, (13.5 * x, 95, 12.0), (6.4, 6.6, 1.2), BONE, rot(y=14 * x, z=12 * x))
            s.box("scapb" + k, (11.4 * x, 87, 12.2), (3.4, 4.2, 1.1), BONED, rot(y=14 * x, z=24 * x))
            s.box("scapr" + k, (15 * x, 98.6, 13.4), (7.2, 1.3, 1.2), BONE, rot(y=14 * x, z=22 * x))
            # shoulder: cap plates round the joint
            s.box("sho" + k, (22.5 * x, 101.5, 0), (5.0, 4.2, 5.0), BONE, rot(z=-7 * x))
            s.box("shot" + k, (23.5 * x, 106.2, 0), (4.0, 1.7, 4.0), BONE, rot(z=-12 * x))
            s.box("shof" + k, (22.8 * x, 101, -5.2), (3.6, 3.0, 1.0), BONED, rot(z=-7 * x))
        # neck: torn bronze collar the shard stuck in
        for i in range(9):
            a = 2 * pi * (i + .5) / 9
            if cos(a) > .8:
                continue
            s.box(f"collar{i}", (8.2 * sin(a), 105 + 1.6 * sin(i * 2.4), 1 - 8.2 * cos(a)), (3.1, 2.6 + .8 * cos(i * 1.7), .9), SOOTD, rot(y=-math.degrees(a)) @ rot(x=12))
    # belt of bell pieces on the hips
    for i in range(12):
        a = 2 * pi * i / 12
        big = 1.25 if i in (0, 6) else (1.0 if i % 2 else 1.1)
        d = V3(sin(a), 0, -cos(a) * .82)
        c = V3(0, 57 + (.8 if i % 2 else -.6) - (1.6 if i == 0 else 0), 2) + d * 12.2
        q = rot(y=-math.degrees(math.atan2(d[0], -d[2]))) @ rot(x=5 * (-1) ** i, z=3 * sin(i * 3.1))
        s.box(f"belt{i}", c, (3.75, 5.4 * big, 2.2 + .9 * (i % 2 == 0)), SOOT if i % 3 else SOOTD, q)
        s.box(f"beltt{i}", c + q @ V3(0, 5.0 * big, -.5), (3.9, 1.15, 2.6 + .9 * (i % 2 == 0)), RIM, q)
        s.box(f"beltb{i}", c + q @ V3(0, -4.4 * big, -.6), (3.85, .9, 2.3), RIM, q)
    s.drum("pelvis", (0, 58, 2), 9.5, 4.5, PIT, k=4)
    s.box("sacrum", (0, 63.5, 3.5), (5.4, 2.4, 4.4), BONED)


def head(s, P):
    """Bell-crown helm, empty inside: two slanted lights and nothing else."""
    k = P["key"]
    H = P["T"]((0, 113, -12))
    tilt = 10 if not P["p2"] else 2
    q = P["lean"] @ rot(x=tilt + (4 if k == "atk" else -6 if k == "cast" else 0))
    with s.turn(q, (0, 0, 0), H), s.swell(1.1):
        s.shell("void", (0, 0, 0), [(-11, 6.4), (9.5, 7.2)], 10, PIT, thick=.8)
        s.drum("voidt", (0, 6.2, .6), 7.2, .8, PIT, k=4)
        s.box("voidb", (0, -1, 1.5), (5.6, 9, 4.2), PIT)
        m = 14
        jag = lambda j: 2.6 * sin(j * 2.3) + 1.2 * sin(j * 5.1)  # noqa: E731
        for j in range(m):
            a = 2 * pi * j / m
            front = min(j, m - j)
            hq = rot(y=-math.degrees(a))
            d = V3(sin(a), 0, -cos(a))
            top = 9.5
            bot = -13.5 + jag(j) * .6 if front > 2 else (-15.0 if front == 2 else (6.2 if front == 0 else 5.0))
            if front == 1:  # brow, cut on a slant over the eyes
                s.box(f"brow{j}", d * 8.9 + V3(0, 6.6, 0), (2.3, 2.9, 1.0), SOOT, hq @ rot(z=-16 if j == 1 else 16))
                # cheek guard, ragged on the inside
                s.box(f"cheek{j}", d * 8.7 + V3((1.25 if j == 1 else -1.25), -9.0, .6), (1.15, 4.2, 1.0), SOOT, hq @ rot(z=6 if j == 1 else -6))
                s.box(f"cheekb{j}", d * 8.9 + V3((1.5 if j == 1 else -1.5), -13.8, .7), (1.0, 1.8, .9), SOOTD, hq @ rot(z=-12 if j == 1 else 12))
                continue
            s.box(f"helm{j}", d * 9.0 + V3(0, (top + bot) / 2, 0), (2.12, (top - bot) / 2, 1.05), SOOT, hq)
            if front == 2:
                s.box(f"jaw{j}", d * 9.6 + V3(0, -9.5, 0), (2.2, 5.2, 1.0), RIM, hq @ rot(z=5 if j < 7 else -5))
        # the nose of the brow: a blunt wedge
        s.box("nose", (0, 4.4, -9.6), (1.5, 3.0, 1.0), RIM, rot(z=45) @ rot(x=0))
        s.shell("band", (0, 0, 0), [(8.2, 10.0), (11.4, 10.4)], m, RIM, thick=1.0)
        s.shell("bandl", (0, 0, 0), [(-15.4, 9.7), (-12.8, 9.6)], m, RIM, thick=.9, skip=[(0, j) for j in (0, 13, 5, 8)])
        for j in range(m):
            a = 2 * pi * (j + .5) / m
            h = (5.0, 2.2, 3.6, 1.6, 4.4, 2.6, 3.4)[(j * 3) % 7] + (1.8 if j in (0, 13) else 0)
            d = V3(sin(a), 0, -cos(a))
            s.box(f"spike{j}", d * 10.4 + V3(0, 11 + h / 2, 0), (1.45, h / 2 + .4, .95), SOOT if j % 3 else RIM, rot(y=-math.degrees(a)) @ rot(x=-6, z=7 * sin(j * 2.2)))
            if h > 3:
                s.box(f"tip{j}", d * 10.7 + V3(.6 * sin(j * 1.7), 11 + h, 0), (.75, 1.3, .7), RIM, rot(y=-math.degrees(a)) @ rot(x=-10, z=12 * sin(j * 2.2)))
        big = 1.18 if P["p2"] or k in ("cast", "atk") else 1.0
        for x, n in SIDE:
            s.box("eye" + n, (3.7 * x, .9, -7.4), (2.7 * big, .78 * big, .5), EYE, rot(z=20 * x) , 15)
            s.box("eyeb" + n, (2.7 * x, -.7, -7.3), (1.6 * big, .62 * big, .45), LIGHT, rot(z=8 * x), 15)


def fist(s, name, c, el, size, paint, side, dirx=None):
    """Bone fist: a block of knuckles, four curled fingers, thumb across; forearm comes from el."""
    c, el = V3(*c), V3(*el)
    y = (el - c) / np.linalg.norm(el - c)
    x = V3(*(dirx if dirx is not None else (1, 0, 0)))
    x = x - y * (x @ y)
    x /= np.linalg.norm(x)
    r = np.stack([x, y, np.cross(x, y)], 1)
    s.box(name + "p", c, (4.6 * size, 4.4 * size, 3.4 * size), paint, r)
    for i in range(4):
        o = V3((i - 1.5) * 2.35, 0, 0)
        s.box(f"{name}k{i}", c + r @ ((o + V3(0, -3.9, -2.2)) * size), (1.05 * size, 1.5 * size, 2.7 * size), paint, r @ rot(x=8))
        if name.startswith("lfist") and i == (1 if side < 0 else 2):
            continue  # the joint he gave for the shard
        s.box(f"{name}f{i}", c + r @ ((o + V3(0, -1.0, -4.6)) * size), (1.02 * size, 2.5 * size, 1.05 * size), BONED, r)
    s.box(name + "t", c + r @ (V3(4.6 * -side, -.4, -3.6) * size), (1.2 * size, 1.4 * size, 2.7 * size), paint, r @ rot(y=26 * side))


def arm(s, P, side, k):
    """Upper arm of bare bone, a heavy plated forearm. Returns the wrist frame."""
    sh = P["T"]((23 * side, 100, 0))
    el, wr = P["rarm" if side > 0 else "larm"]
    s.beam(k + "up", sh, el, 2.9, 2.9, BONE)
    s.beam(k + "upr", sh * .8 + el * .2, sh * .25 + el * .75, 1.2, 3.6, BONED)
    s.box(k + "ball", sh, (3.8, 3.8, 3.8), BONED, look(el - sh, 45))
    s.box(k + "elb", el, (3.9, 3.7, 3.7), BONE, look(wr - el, 20))
    d = wr - el
    s.beam(k + "fore", el, el + d * .92, 3.6, 3.6, BONED)
    for i, (a, b, w) in enumerate([(.10, .42, 5.1), (.44, .70, 5.6), (.72, .93, 5.0)]):
        s.beam(f"{k}pl{i}", el + d * a, el + d * b, w, w * .92, BONE, over=.1)
    return el, wr


def right_arm(s, P):
    el, wr = arm(s, P, 1, "r")
    if P["p2"]:
        big_hand(s, "rh", wr, el, P, 1)
        # the chain has snapped: a few links swing from the forearm
        c0 = el * .35 + wr * .65 + V3(0, -5, 0)
        sw = V3(-2.5 * P["st"], 0, 2 * P["st"])
        s.chain("ch", [c0 + V3(-1.6 * i, -5.0 * i, 2.2 * i) + sw * i * .25 for i in range(5)])
        return
    d = (wr - el) / np.linalg.norm(wr - el)
    c = wr + d * 4.5
    fist(s, "rfist", c, el, 1.12, BONE, 1, (1, 0, .2))
    # sixteen links: most are wound round the forearm until he swings
    N = 16
    u = np.cross(d, V3(0, 0, 1))
    u /= np.linalg.norm(u)
    v = np.cross(d, u)
    half = P["key"] == "atk_in"
    if P["atk"] or half:
        a, b = c + V3(-2, -5, -3), V3(-37, 27, -47)
        mid = V3(12, 34, -66)
        if half:
            a, b, mid = c + V3(0, -5, -2), V3(38, 25, -66), V3(48, 22, -26)
        ts = np.linspace(0, 1, N + 1)
        pts = [a * (1 - t) ** 2 + mid * 2 * t * (1 - t) + b * t * t for t in ts]
        end, ed = pts[-1], pts[-1] - pts[-2]
    else:
        hang = 5
        wound = N - hang
        pts = []
        for i in range(wound):
            t = i / wound
            an = t * 2 * pi * 2.1
            pts.append(el + (wr - el) * (.30 + .72 * t) + (u * cos(an) + v * sin(an)) * 6.7)
        o = c + d * 4
        sw = V3(3.2 * P["st"], 0, -2.2 * P["st"])
        if P["cast"] or P["key"] == "atk_wind":
            sw = V3(4, 0, 5) if P["cast"] else V3(5, 1, 7)
        for i in range(hang + 1):
            pts.append(o + V3(0, -5.3 * i, 0) + sw * (i / hang))
        pts = pts[:N + 1]
        end, ed = pts[-1], pts[-1] - pts[-2]
    s.chain("ch", pts)
    censer(s, end, ed / np.linalg.norm(ed))


def censer(s, at, d):
    """The clapper he tore out of the great bell: black iron, hung mouth down on the chain."""
    y = -V3(*d)
    x = np.cross(y, V3(0, 0, 1))
    x /= np.linalg.norm(x)
    q = np.stack([x, y, np.cross(x, y)], 1)
    with s.turn(q, (0, 0, 0), at):
        for x, k in SIDE:
            s.box("ring" + k, (2.4 * x, -3.2, 0), (.8, 2.6, .8), IRON)
        s.box("ringt", (0, -1.0, 0), (2.9, .8, .85), IRON)
        s.drum("cap", (0, -7.0, 0), 5.0, 1.4, IRON, k=6)
        s.drum("body", (0, -15.4, 0), 7.4, 7.2, IRON, k=6)
        s.drum("hoop", (0, -9.8, 0), 7.95, .9, IRON, k=6)
        s.drum("skirt", (0, -22.4, 0), 8.8, 1.5, IRON, k=6)
        s.drum("lip", (0, -25.0, 0), 10.2, 1.5, IRON, k=6)
        s.drum("tongue", (0, -28.4, 0), 3.0, 2.4, IRON, k=3)


def left_arm(s, P):
    el, wr = arm(s, P, -1, "l")
    if P["p2"]:
        big_hand(s, "lh", wr, el, P, -1)
        c0 = el * .35 + wr * .65 + V3(0, -5, 0)
        s.chain("ch", [c0 + V3((1.6 + .5 * P["st"]) * i, -5.0 * i, 2.2 * i) for i in range(4)])
        return
    d = (wr - el) / np.linalg.norm(wr - el)
    c = wr + d * 4.6
    fist(s, "lfist", c, el, 1.12, BONE, -1, (.25, 0, 1))
    if not P["cast"]:  # the shard in his throat
        q = rot(y=-28, z=38) @ rot(x=16)
        o = c + V3(5.5, 4.0, 1.5)
        s.box("shard", o, (4.6, 10.6, 2.1), SOOT, q)
        s.box("shardr", o + q @ V3(4.1, .6, 0), (1.4, 9.4, 2.4), RIM, q)
        s.box("shardt", o + q @ V3(-1.4, 11.4, 0), (2.9, 2.6, 1.8), SOOT, q @ rot(z=16))
        s.box("shardb", c + V3(-3.6, -7.6, -2.2), (2.6, 3.4, 1.7), SOOT, q)


# ---------------------------------------------------------------------------------------------------- the bell's hands
HAND = 1.24


def bronze_hand(s, name, c, r, curl, spread, left):
    """Great hand cast of bell bronze, wrist torn off. Fingers along the rotated -y, palm along -z."""
    c = V3(*c)
    M = -1 if left else 1  # thumb side
    B = lambda n, cc, h, paint, q: s.box(n, cc, V3(*h) * HAND, paint, q)  # noqa: E731
    B(name + "palm", c, (6.2, 6.0, 3.0), local(crack_block(SOOT, M), r, c), r)
    B(name + "back", c + HAND * r @ V3(0, .6, 2.9), (5.2, 4.8, 1.0), RIM, r)
    B(name + "heel", c + HAND * r @ V3(0, 5.8, .1), (5.0, 2.2, 3.2), SOOT, r)
    B(name + "mound", c + HAND * r @ V3(4.2 * M, 1.6, -2.4), (2.6, 3.8, 1.9), SOOT, r @ rot(z=12 * M))
    for i in range(5):  # torn wrist
        B(f"{name}w{i}", c + HAND * r @ V3((i - 2) * 2.1, 8.6 + 1.1 * sin(i * 2.7), .3 * (-1) ** i), (1.05, 1.9 + .7 * cos(i * 1.9), 2.5), SOOTD if i % 2 else SOOT, r @ rot(z=5 * (i - 2)))
    for i in range(4):
        idx = i == (0 if left else 3)  # index finger lies next to the thumb
        ln = (.86, 1.0, 1.06, .94)[3 - i if left else i]
        q = r @ rot(z=(i - 1.5) * spread)
        o = c + HAND * r @ V3((i - 1.5) * 3.15, -5.2, .2)
        B(f"{name}kn{i}", o + HAND * q @ V3(0, -.6, .9), (1.75, 1.6, 1.9), RIM, q)
        for j in range(3):
            if idx and left and j == 2:
                break  # the missing joint
            q = q @ rot(x=curl * (.5, 1.0, .8)[j])
            L = (3.5, 2.9, 2.4)[j] * ln
            o2 = o + HAND * q @ V3(0, -2 * L, 0)
            w = (1.62, 1.5, 1.36)[j]
            B(f"{name}f{i}{j}", (o + o2) / 2, (w, L - .1, w), (SOOT, RIM, SOOT)[j], q)
            o = o2
    q = r @ rot(z=48 * M) @ rot(x=curl * .3)
    o = c + HAND * r @ V3(5.4 * M, 1.4, -1.6)
    for j, L in enumerate((3.3, 2.9)):
        q = q @ rot(x=curl * .45, z=-14 * M * j)
        o2 = o + HAND * q @ V3(0, -2 * L, 0)
        B(f"{name}t{j}", (o + o2) / 2, (1.85 - .15 * j, L, 1.85 - .15 * j), (SOOT, RIM)[j], q)
        o = o2


def crack_block(base, M):
    def f(p, n):
        c = base(p, n)
        d = p[:, 0] * M + .7 * np.sin(np.floor(p[:, 1] / 2.4) * 2.9) + .40 * p[:, 1]
        hit = (np.abs(d) < .85) & (abs(n[2]) > .7)
        return np.where(hit[:, None], hx("0c0806"), c)
    return f


def big_hand(s, name, wr, el, P, side):
    """Phase 2: the bell's hands have closed on his wrists; palms offered up, or striking."""
    d = (wr - el) / np.linalg.norm(wr - el)
    if side > 0 and "hand" in P:
        fx, want, curl, spr = P["hand"]
    elif P["atk"] and side > 0:
        fx = V3(-.25, -.45, -1)
        curl, spr = 16, 15
    elif P["cast"]:
        fx, curl, spr = V3(.35 * side, 1, -.25), 16, 13
    else:
        fx, curl, spr = V3(.85 * side, .02, -.55), 20, 12
    # fingers along fx (= -y of the hand), palm (-z) up, or ahead of him when he strikes and casts
    y = -fx / np.linalg.norm(fx)
    if not (side > 0 and "hand" in P):
        want = V3(0, 1, 0) if not (P["atk"] and side > 0 or P["cast"]) else V3(0, -.35, -1)
    pz = want - y * (want @ y)
    z = -pz / np.linalg.norm(pz)
    r = np.stack([np.cross(y, z), y, z], 1)
    bronze_hand(s, name, wr + d * 3 - y * 8.5 * HAND, r, curl, spr, side < 0)
    s.beam(name + "cuff", wr - d * 2.5, wr + d * 3.5, 6.0, 5.6, SOOTD)
    s.beam(name + "glow", wr - d * 3.4, wr - d * 2.4, 5.3, 5.0, LIGHT, over=.1, glow=13)


def palm(s, P, side):
    """Phase 1: a hand hangs in the air behind each shoulder. Phase 2: only crumbs are left in its place."""
    k = P["key"]
    if P["p2"]:
        crumbs(s, "cr", V3(38 * side, 116, 14), 7, 13, 5 + side)
        return
    c = V3(41 * side, 120 + 1.6 * P["st"] * side, 11)
    r = rot(y=26 * side) @ rot(z=180 + 9 * side) @ rot(x=6)
    curl, spr = 22 + 3 * P["st"], 10
    if k == "cast":  # comes down flat beside him
        c, r, curl, spr = V3(40 * side, 62, -30), rot(y=-14 * side) @ rot(x=78), 9, 16
    elif k == "atk":
        c, r, curl = V3(39 * side, 118, 2), rot(y=18 * side) @ rot(z=180 + 14 * side) @ rot(x=-16), 34
    # palm side ahead of him: turn about the finger axis
    if k != "cast":
        r = r @ rot(y=0)
    bronze_hand(s, "h", c, r, curl, spr, side < 0)
    crumbs(s, "cr", c + V3(3 * side, -21, 0) if k != "cast" else V3(39 * side, 108, 6), 5, 7, 5 + side)


def crumbs(s, name, c, n, r, seed):
    for i in range(n):
        f = lambda j: sin(seed * 12.9 + i * 78.2 + j * 37.7)  # noqa: E731, B023
        z = 1.0 + .7 * abs(f(4))
        s.box(f"{name}{i}", c + V3(f(1), f(2) * .7, f(3) * .7) * r, (z, z * .8, z * .9), (SOOT, RIM, SOOTD)[i % 3], rot(x=80 * f(5), y=80 * f(6), z=60 * f(7)))


# ---------------------------------------------------------------------------------------------------- skirt, bell, wings, core
def skirt(s, P):
    st, k = P["st"], P["key"]
    drag = V3(0, 0, 0) + (V3(0, 0, 7) if k == "atk" else V3(0, 0, -5) if k == "cast" else 0)
    for ring, (m, r0, r1, y1) in enumerate([(17, 11.5, 18.5, 25), (13, 8.5, 12.5, 18)]):
        for i in range(m):
            a = 2 * pi * (i + .5 * ring) / m
            d = V3(sin(a), 0, -cos(a) * .86)
            ln = 6.5 * sin(i * 2.39 + ring) + 4.0 * sin(i * 5.3)
            w = 2 * pi * r0 / m
            wave = V3(cos(a), 0, sin(a)) * (1.8 * st * sin(2 * a + 1)) + d * (1.4 * st * cos(3 * a)) + V3(1.6 * st, 0, 0)
            pts = [V3(0, 55, 2) + d * r0, V3(0, 44, 2) + d * (r0 * .55 + r1 * .45) + wave * .4 + drag * .25,
                   V3(0, 33, 2) + d * (r0 * .2 + r1 * .8) + wave + drag * .6, V3(0, y1 + ln, 2) + d * r1 + wave * 1.7 + drag]
            s.strip(f"cl{ring}_{i}_", pts, [w * .62, w * .66, w * .55, w * .22], .55, CLOTH, up=d)
            if i % 2 == 0:  # torn point
                e = pts[-1]
                s.strip(f"cp{ring}_{i}_", [e, e + V3(0, -6 - 2 * sin(i), 0) + d * .8 + wave * .6], [w * .16, w * .10], .42, CLOTH, up=d)
    for i, (x, z, y, n) in enumerate([(8, -7, 40, 7), (-7, -8, 36, 4), (-9, 9, 40, 6), (6, 11, 34, 4)]):
        sw = V3(1.7 * st * (1 if i % 2 else -1), 0, 1.2 * st) + drag * .16
        s.chain(f"hc{i}_", [V3(x * 1.2, y, z * 1.2) + V3(0, -5.2 * j, 0) + sw * j for j in range(n + 1)], s=.95)


def bell(s, P):
    """Phase 1: the great bell hangs behind his head like a halo, mouth down, empty. Phase 2: burst."""
    k = P["key"]
    if P["p2"]:
        flare = 1.0 + (.18 if k == "cast" else 0) + .03 * P["st"]
        for i in range(13):
            a = 2 * pi * (i + .3) / 13
            r = (20 + 5 * sin(i * 2.7)) * flare
            c = V3(r * sin(a) * 1.15, 112 + (10 + 13 * cos(a)) * flare, 17 + 4 * sin(i * 1.9))
            z = 2.2 + 1.5 * abs(sin(i * 4.1))
            s.box(f"sh{i}", c, (z * 1.1, z * 1.5, 1.2), (SOOT, RIM, SOOT, SOOTD)[i % 4], rot(z=-math.degrees(a) + 20 * sin(i * 3)) @ rot(y=30 * sin(i * 1.3), x=20 * cos(i * 2.1)))
        return
    c = V3(0, 131, 24.5)
    q = rot(x=-3 + 1.3 * P["st"], z=1.6 * P["st"])
    if k == "atk":
        q, c = rot(x=8, z=-7), c + V3(-2, 1, -3)
    if k == "cast":
        q, c = rot(x=-10), c + V3(0, 4, 1)
    pt, pr = (local(bell_paint(lambda p, n, f=x: f(p, n) * .74), q, c) for x in (SOOT, RIM))  # darker than the helm in front of it
    with s.turn(q, (0, 0, 0), c):
        # crown loop
        for x, n in SIDE:
            s.box("lug" + n, (3.6 * x, 23.4, 0), (1.5, 3.4, 1.7), SOOT, rot(z=-8 * x))
            s.box("lugb" + n, (0, 23.0, 3.6 * x), (1.6, 3.0, 1.4), SOOTD, rot(x=8 * x))
        s.box("lugt", (0, 27.0, 0), (4.4, 1.6, 2.0), RIM)
        s.drum16("top0", (0, 19.6, 0), 7.5, 1.1, pr)
        s.drum16("top1", (0, 17.4, 0), 11.6, 1.2, pt)
        s.drum16("top2", (0, 14.8, 0), 14.6, 1.5, pt)
        s.drum16("band", (0, 12.4, 0), 16.1, 1.0, pr)
        s.drum16("wall", (0, 3.0, 0), 15.4, 8.6, pt)
        # below that he is hollow: thick plates, black inside
        ps = lambda name, y0, r0, y1, r1, paint, th, skip=(): s.shell(name, (0, 0, 0), [(y0, r0), (y1, r1)], 16, paint, thick=th, skip=skip)  # noqa: E731
        ps("lowa", -9.0, 17.4, -5.2, 15.6, pt, 1.6)
        ps("hoop", -11.4, 18.8, -8.6, 18.4, pr, 1.5)
        ps("lowb", -17.0, 20.2, -11.0, 18.0, pt, 1.6)
        ps("lip", -23.0, 23.0, -16.8, 22.4, pr, 2.2, skip=((0, 2), (0, 9)))
        s.box("chip2", (13.4, -18.6, -17.6), (2.6, 2.0, 1.4), SOOTD, rot(y=-52, z=14))
        s.box("chip9", (-8.6, -18.2, 20.0), (2.4, 2.2, 1.4), SOOTD, rot(y=-24, z=-10))
        s.shell("in", (0, 0, 0), [(-21, 17.6), (-6, 12.8)], 16, PIT, thick=.5)
        s.drum("inn", (0, -5.8, 0), 14.6, .5, PIT, k=6)
        s.chain("stub", [V3(0, -5 - 5 * i, 0) for i in range(4)], s=1.1)


def wing(s, P, side):
    """Phase 1: a few shards that stopped in mid air. Phase 2: the bell spread out as a pair of wings."""
    k, st = P["key"], P["st"]
    R = V3(17 * side, 97, 14)
    if not P["p2"]:
        for i, (x, y, z, w, h) in enumerate([(50, 100, 14, 2.4, 1.9), (31, 145, 20, 1.6, 2.4), (54, 133, 8, 1.5, 1.2), (28, 92, 22, 1.6, 1.3)]):
            s.box(f"idle{i}", (x * side, y + (2 if side > 0 else -3) * (i % 2), z), (w, h, 1.1), (SOOT, RIM)[i % 2], rot(z=30 * i * side, y=40 * i))
        return
    flap = 7 * st + (-22 if k == "atk" else 20 if k == "cast" else 0)
    sweep = 16 + (26 if k == "atk" else -8 if k == "cast" else 0)
    q = rot(y=sweep * side) if side < 0 else rot(y=sweep)
    q = rot(z=0) @ q @ rot(z=flap * side)
    with s.turn(q, R):
        n = 0
        for a, radii in [(68, (30, 44, 58, 71)), (52, (25, 38, 51, 65, 77)), (35, (22, 34, 46, 58, 69)), (17, (22, 33, 45, 56, 66)), (-2, (22, 32, 43, 53)), (-21, (22, 31, 40))]:
            for i, r in enumerate(radii):
                t = i / (len(radii) - 1)
                an = math.radians(a + 5 * sin(n * 2.1))
                r = r + 3 * sin(n * 5.7)
                L = 4.0 + 3.1 * t + 1.6 * sin(n * 3.3)
                w = 4.9 - 1.9 * t + 1.1 * sin(n * 1.7)
                c = R + V3(cos(an) * r * side, sin(an) * r, 2.5 * sin(n * 2.9) + 5 * t * t)
                tw = rot(z=(math.degrees(an) + (26 - 18 * t) * sin(n * 4.3)) * side) @ rot(x=22 * sin(n * 1.3), y=16 * cos(n * 2.2))
                s.box(f"sh{n}", c, (L, w, 1.25), (SOOT, SOOT, SOOTD)[n % 3], tw)
                if n % 3 == 1:
                    s.box(f"bk{n}", c + tw @ V3(-L * .55 * side, -w * .75, .1), (L * .42, w * .5, 1.1), SOOTD, tw @ rot(z=11))
                s.box(f"rm{n}", c + tw @ V3(L * .10 * side, w * .82, -.35), (L * .92, w * .26, 1.3), RIM, tw)
                if t > .3:  # split tip
                    s.box(f"tp{n}", c + tw @ V3((L + 1.0) * side, -w * .25, 0), (1.9, w * .55, 1.0), SOOT, tw @ rot(z=-16 * side))
                n += 1
        for i in range(15):
            a, r = math.radians(-25 + 100 * ((i * .618) % 1)), 24 + 44 * ((i * .381 + .2) % 1)
            z = .9 + .7 * abs(sin(i * 2.3))
            s.box(f"b{i}", R + V3(cos(a) * r * side, sin(a) * r, 6 * sin(i * 1.9)), (z, z, z * .8), (RIM, SOOT)[i % 2], rot(x=40 * i, z=25 * i))


def core(s, P):
    """Sound without a sound: the light in his chest. Full bright and breathing in game."""
    k = P["key"]
    c = P["T"]((0, 82, -2))
    b = 1.0 if not P["p2"] else 1.45
    if k in ("cast", "atk"):
        b *= 1.22
    for i, (h, r) in enumerate([((4.8, 6.4, 4.0), rot(z=0)), ((6.4, 4.2, 4.2), rot(z=0)), ((4.6, 4.6, 5.2), rot(z=45, y=30)), ((3.2, 8.6, 3.0), rot(z=8)), ((2.4, 2.4, 6.4), rot(x=20))]):
        s.box(f"c{i}", c, V3(*h) * b, LIGHT, P["lean"] @ r, 15)
    for i in range(7):  # slivers standing round it
        a = 2 * pi * i / 7
        s.box(f"r{i}", c + P["lean"] @ (V3(sin(a) * 9.2, cos(a) * 8.6, 0) * (b * .92)), (.7 * b, 1.7 * b, .7 * b), LIGHT, P["lean"] @ rot(z=-math.degrees(a)), 15)


def build():
    parts = {"velkar_rm": lambda s, P: (trunk(s, P), head(s, P)), "velkar_arm_r_rm": right_arm, "velkar_arm_l_rm": left_arm,
             "velkar_skirt_rm": skirt, "velkar_core_rm": core, "velkar_bell_rm": bell,
             "velkar_palm_r_rm": lambda s, P: palm(s, P, 1), "velkar_palm_l_rm": lambda s, P: palm(s, P, -1),
             "velkar_wing_r_rm": lambda s, P: wing(s, P, 1), "velkar_wing_l_rm": lambda s, P: wing(s, P, -1)}
    at = {}
    for name, draw in parts.items():
        s = Part(name, SCALE)
        for fr in FRAMES + (SWING if name == "velkar_arm_r_rm" else []):
            draw(s.frame(fr), pose(fr))
        at[name] = s.export()
    return at


def declare(names):
    lines = ["# Final boss Velkar (tools/pack/art/mob_velkar.py): ten parts, ten poses each. Generated.", "items:"]
    for n in names:
        for fr in FRAMES + (SWING if n == "velkar_arm_r_rm" else []):
            m = f"{n}_{fr}" if fr else n
            lines += [f"  mob_body/{m}:", "    type: model", f"    model: mob_body/{m}",
                      f'    textures: {{"0": {{png: item/mob_body/{n}.png}}}}',
                      '    tints: [{type: "minecraft:custom_model_data", index: 0, default: 16777215}]']
    (RP / "items" / "mob_remake_velkar.yml").write_text("\n".join(lines) + "\n", encoding="utf-8")


def content(at):
    """Part list and phase frame sets between the markers of the content file."""
    t = CONTENT.read_text(encoding="utf-8")
    m = lambda n, f="": f"mob_body/{n}{'_' + f if f else ''}"  # noqa: E731
    parts, one, two = [], [], []
    for n, (p, k) in at.items():
        extra = ", glow: 15, pulse: 0.09" if "core" in n else ""
        parts.append(f"      - {{model: {m(n)}, at: {p}, scale: {k}, walk: [{m(n, 'a')}, {m(n)}, {m(n, 'b')}, {m(n)}], attack: {m(n, 'atk')}{extra}}}")
        one.append(f"          - {{cast: {m(n, 'cast')}}}")
        two.append(f"          - {{model: {m(n, 'p2')}, walk: [{m(n, 'p2_a')}, {m(n, 'p2')}, {m(n, 'p2_b')}, {m(n, 'p2')}], attack: {m(n, 'p2_atk')}, cast: {m(n, 'p2_cast')}}}")
    bare = [f"{p[:-1]}, cast: {m(n, 'cast')}}}" for p, n in zip(parts, at) if "palm" not in n]
    for tag, lines in (("parts", parts), ("handless", bare), ("frames1", one), ("frames2", two)):
        t, c = re.subn(rf"(#<{tag}>[^\n]*\n).*?([ ]*#</{tag}>)", lambda g: g[1] + "\n".join(lines) + "\n" + g[2], t, flags=re.S)
        assert c == 1, tag
    CONTENT.write_text(t, encoding="utf-8")


if __name__ == "__main__":
    pos = build()
    declare(pos)
    content(pos)
    for n, v in pos.items():
        print(n, *v)
