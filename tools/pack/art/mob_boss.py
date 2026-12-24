#!/usr/bin/env python3
"""Archbishop Serban, sculpted with free rotations, and the ``Boss`` helpers (docs/modules/mob_remake.md §9.4).

    python3 tools/pack/art/mob_boss.py && python3 tools/pack/art/mob_finish.py serban

Design space: ground at y 0, 48 units tall, centre x = z = 8, facing -Z, the figure's right hand at +X.
Concept: docs/concepts/serban_concept_full.png. Velkar: mob_velkar.py.
"""
from __future__ import annotations

import math
from contextlib import contextmanager

import numpy as np

from mob_round import SIDE, Sculpt, V3, flat, hx, look, mat, noise, ramp, rot

sin, cos, pi = math.sin, math.cos, math.pi
GROUND = -16


# ---------------------------------------------------------------------------------------------------- paint
def void(p, n):
    """Starry night: deep indigo, a violet nebula, single bright stars."""
    neb = noise(p, .28, 31)
    c = ramp(.15 + .55 * noise(p, .5, 30) + .12 * n[1], [hx("0c0a22"), hx("1a1647"), hx("2a2470"), hx("3c3796")])
    c = np.where((neb > .60)[:, None], c * .55 + hx("6a35b4") * .45, c)
    q = np.floor(p * 1.02 + 200)
    h = np.sin(q @ V3(12.9898, 78.233, 37.719)) * 43758.5453
    h = h - np.floor(h)
    c = np.where((h > .984)[:, None], hx("d8ccff"), c)
    return np.where((h > .994)[:, None], hx("9ff4ff"), c)


def cloth(dark, base, light, period=2.6, seed=0):
    """Heavy cloth: vertical folds running down, lighter on the ridge."""
    cols = [hx(dark), hx(base), hx(base), hx(light)]

    def f(p, n):
        u = p[:, 0] * abs(n[2]) + p[:, 2] * abs(n[0]) + .5 * (p[:, 0] + p[:, 2]) * abs(n[1])
        fold = .5 + .5 * np.sin(u * 2 * pi / period + 1.5 * noise(p, .12, seed))
        return ramp(.10 + .55 * fold + .30 * noise(p, .5, seed + 1) + .08 * n[1], cols)
    return f


GOLD = mat("7a4f14", "c08a2a", "ecc04e", "fff0a8", f=.7, top=.22)
STEEL = mat("23262f", "444a57", "6b7280", "a7b0bd", f=.5, top=.22)
DARK = mat("14151b", "23262f", "3a3f4b", f=.6, top=.12)
IRON = mat("1b1d24", "343843", "565d6b", "8d97a6", f=.6, top=.2)
BRONZE = mat("6a3a16", "a5652a", "cf8f42", "f2c67c", f=.34, top=.22, seed=3)
VERDIN = mat("3c2412", "6a4220", "8c5c2e", f=.5)
PURPLE = cloth("26103a", "4a2274", "7d48b8", seed=2)
PLUM = cloth("1c0c28", "351648", "56286e", seed=5)
LINING = cloth("12081c", "22102f", "3a1c50", seed=6)


class Boss(Sculpt):
    def frame(self, name):
        super().frame(name)
        self.stack = [(np.eye(3), V3(0, GROUND, 0))]
        self.base = self.stack[-1]
        return self

    @contextmanager
    def turn(self, r=None, pivot=(8, 0, 8), move=(0, 0, 0)):
        r = np.eye(3) if r is None else r
        R, d = self.base
        pivot = V3(*pivot)
        self.stack.append((R @ r, R @ (pivot - r @ pivot + V3(*move)) + d))
        self.base = self.stack[-1]
        yield
        self.stack.pop()
        self.base = self.stack[-1]

    def drum(self, name, c, r, h, paint, q=None, glow=0, k=4):
        """Upright prism with 2k sides."""
        q = np.eye(3) if q is None else q
        for j in range(k):
            self.box(f"{name}.{j}", c, (r * cos(pi / 2 / k), h - .02 * j, r * sin(pi / 2 / k)), paint, q @ rot(y=180 / k * j), glow)

    def shell(self, name, c, prof, m, paint, thick=.6, q=None, squash=1.0, skip=(), push=None, over=.12, glow=0, arc=None):
        """Curved skin of plates: profile [(y, radius)], m plates round. ``arc`` limits the headings (degrees, 0 = front)."""
        q = np.eye(3) if q is None else q
        c = V3(*c)
        for i in range(len(prof) - 1):
            (y0, r0), (y1, r1) = prof[i], prof[i + 1]
            for j in range(m):
                if (i, j) in skip:
                    continue
                a = 2 * pi * (j + .5) / m
                if arc:
                    a = math.radians(arc[0] + (arc[1] - arc[0]) * (j + .5) / m)
                d = V3(sin(a), 0, -cos(a) * squash)
                lo, up = V3(0, y0, 0) + d * r0, V3(0, y1, 0) + d * r1
                yy = (up - lo) / np.linalg.norm(up - lo)
                x = V3(cos(a), 0, sin(a) * squash)
                x = x / np.linalg.norm(x)
                z = np.cross(x, yy)
                x = np.cross(yy, z)
                span = (2 * pi if not arc else math.radians(arc[1] - arc[0])) / m
                w = max(r0, r1) * math.tan(span / 2) * 1.03
                off = push(i, j, a) if push else 0
                self.box(f"{name}{i}_{j}", c + q @ ((lo + up) / 2 - z * thick * np.sign(z @ d) + d * off), (w, np.linalg.norm(up - lo) / 2 + over, thick),
                         paint, q @ np.stack([x, yy, z], 1), glow, soft=True)

    def strip(self, name, pts, w, t, paint, edge=None, up=(0, 0, -1), ew=.32):
        """Hanging band of cloth through pts, half width w (or one per point), half thickness t, gold edges."""
        w = w if isinstance(w, (list, tuple)) else [w] * len(pts)
        for i in range(len(pts) - 1):
            a, b = V3(*pts[i]), V3(*pts[i + 1])
            y = (a - b) / np.linalg.norm(a - b)
            z = V3(*up)
            z = z - y * (z @ y)
            z /= np.linalg.norm(z)
            r = np.stack([np.cross(y, z), y, z], 1)
            hw, L = (w[i] + w[i + 1]) / 2, np.linalg.norm(a - b) / 2 + .25
            self.box(f"{name}{i}", (a + b) / 2, (hw, L, t), paint, r)
            if edge:
                for s, k in SIDE:
                    self.box(f"{name}e{k}{i}", (a + b) / 2 + r @ V3(s * (hw - ew * .5), 0, 0), (ew, L + .02, t + .14), edge, r)

    def fist(self, name, c, el, d, paint, size=1.0, claws=None):
        """Right fist round a shaft along d through c, the forearm coming from el."""
        x = V3(*d) / np.linalg.norm(d)
        y = V3(*el) - V3(*c)
        y = y - x * (x @ y)
        y /= np.linalg.norm(y)
        r = np.stack([x, y, np.cross(x, y)], 1)
        self.hand(name, V3(*c) + r @ V3(0, 1.05 * size, 1.15 * size), r, paint, 150, 2, size, claws, mirror=-1)

    def hand(self, name, c, r, paint, curl=60, spread=8, size=1.0, claws=None, fingers=(1, 1, 1, 1), thumb=30, mirror=1):
        """Hand at c: fingers run along the rotated -y, palm looks along -z. ``fingers`` scales every length (0 = stump)."""
        c = V3(*c)
        self.box(name + "palm", c, (1.25 * size, 1.2 * size, .62 * size), paint, r)
        for i, ln in enumerate(fingers):
            q = r @ rot(z=(i - 1.5) * spread)
            o = c + r @ V3((i - 1.5) * .68 * size, -1.1 * size, 0)
            for j in range(3):
                q = q @ rot(x=curl * (.55 if j == 0 else 1) * .55)
                L = (.72 - .08 * j) * size * max(.45, ln)
                if ln < .9 and j == 2:
                    break
                o2 = o + q @ V3(0, -2 * L, 0)
                last = j == 2
                self.box(f"{name}f{i}{j}", (o + o2) / 2, (.31 * size, L + .1, .31 * size), claws if last and claws else paint, q)
                o = o2
        for s, j in ((0, 0), (1, 1)):
            q = r @ rot(z=(-thumb - 14) * mirror) @ rot(x=min(curl, 90) * .5 * (1 + s))
            o = c + r @ V3(-1.35 * size * mirror, -.1, -.2) + (q @ V3(0, -1.2 * size, 0)) * s
            self.box(f"{name}t{j}", o + q @ V3(0, -.6 * size, 0), (.36 * size, .72 * size, .36 * size), paint, q)


# ==================================================================================================== 대주교 세르반
def serban():
    s = Boss()
    rng0 = 7
    for fr, (st, atk, cast) in {"": (0, 0, 0), "a": (1, 0, 0), "b": (-1, 0, 0), "atk": (0, 1, 0), "cast": (0, 0, 1)}.items():
        s.frame(fr)
        up = .35 * abs(st)
        lean = 9 * atk - 6 * cast
        # ---- legs: sabatons and greaves under the open robe
        for x, k in SIDE:
            f = 3.0 * st * x + (3.4 if x > 0 else -2.4) * atk
            hip, knee, ankle = V3(8 + 2.7 * x, 20 + up, 8), V3(8 + 3.0 * x, 11.2, 7.2 - f * .8), V3(8 + 3.1 * x, 2.6 + .5 * max(0, -f) * .3, 8.4 - f)
            s.ring("thigh" + k, hip, knee, 2.5, 2.6, DARK)
            s.ring("greave" + k, knee, ankle, 1.95, 2.1, STEEL)
            s.box("shin" + k, (knee + ankle) / 2 + V3(0, .3, -1.9), (.5, 3.8, .5), STEEL, look(knee - ankle) @ rot(x=90))
            s.blob("knee" + k, knee + (0, 0, -1.2), (2.0, 1.8, 1.5), STEEL, fine=False)
            s.box("sole" + k, (8 + 3.2 * x, .9, 6.4 - f), (2.1, .9, 3.6), STEEL)
            s.box("toe" + k, (8 + 3.2 * x, 1.5, 4.9 - f), (1.75, .85, 2.0), STEEL, rot(x=14))
            s.box("cap" + k, (8 + 3.2 * x, 1.2, 2.7 - f), (1.5, .75, .8), GOLD, rot(x=14))
        with s.turn(rot(x=lean), (8, 19, 8), (0, up, -1.2 * atk)):
            # ---- robe: panels flaring from the belt, split in front over a tabard
            m = 13
            for i in range(m):
                a = 2 * pi * (i + .5) / m
                front = cos(a)
                if front > .9:
                    continue
                sway = (2.4 * st * (1 if sin(a) > 0 else -1) * front) + 2.2 * atk * -front + (1.3 * cast)
                d = V3(sin(a), 0, -cos(a) * .86)
                p0, p1, p2 = V3(8, 21.5, 8) + d * 4.9, V3(8, 13.5, 8) + d * (6.5 + .35 * sway), V3(8, 4.6 + (1.2 if front > .3 else 0), 8) + d * (8.5 + sway)
                g = V3(d[0], 0, d[2])
                w = [1.45, 1.85, 2.35]
                pt = PURPLE if i % 2 else PLUM
                s.strip(f"robe{i}_", [p0, p1, p2], w, .42, pt, up=g)
                y = (p1 - p2) / np.linalg.norm(p1 - p2)
                z = g - y * (g @ y)
                z /= np.linalg.norm(z)
                r = np.stack([np.cross(y, z), y, z], 1)
                s.box(f"hem{i}", p2 + y * .35, (2.36, .55, .58), GOLD, r)
                s.box(f"hemb{i}", p2 + y * 2.1, (2.28, .22, .52), GOLD, r)
                s.box(f"mark{i}", p2 + y * 4.0, (.5, .5, .5), GOLD, r @ rot(z=45))
            tz = -.8 * st * 0 - 1.6 * atk
            s.strip("tab", [(8, 21, 2.9), (8, 14, 2.0 + tz * .4), (8, 7.0, 1.4 + tz)], [1.9, 2.0, 2.2], .4, PURPLE, GOLD)
            s.box("tabp", (8, 6.6, 1.35 + tz), (1.55, 1.55, .42), PURPLE, rot(z=45))
            s.box("tabh", (8, 6.4, 1.25 + tz), (1.1, 1.1, .5), GOLD, rot(z=45))
            # ---- belt and cuirass
            s.shell("belt", (8, 21, 8), [(0, 5.2), (1.7, 5.2)], 10, GOLD, .5, squash=.82)
            s.drum("bucklea", (8, 21.9, 3.3), 1.5, .5, GOLD, rot(x=90))
            s.box("buckleb", (8, 21.9, 2.75), (.65, .65, .3), flat("b98cff"), rot(z=45), 11)
            s.ring("waist", (8, 21.5, 8), (8, 26, 8), 4.8, 3.9, STEEL, over=.4)
            s.ring("chest", (8, 25.6, 8), (8, 33.4, 7.8), 6.3, 4.7, STEEL, over=.3)
            for i in range(3):
                s.box(f"lame{i}", (8, 23.2 + 1.5 * i, 3.75 - .22 * i), (3.4 + .35 * i, .5, .5), STEEL, rot(x=-16))
            for x, k in SIDE:
                s.box("pec" + k, (8 + 2.5 * x, 30.2, 3.4), (2.45, 2.3, .8), STEEL, rot(x=7, y=-9 * x, z=5 * x))
            # the knights' bell on the breastplate, struck through
            s.box("bellm", (8, 30.6, 2.5), (.95, 1.0, .3), DARK)
            s.box("bellr", (8, 29.5, 2.45), (1.45, .32, .32), DARK)
            s.box("strike", (8, 30.3, 2.3), (.18, 2.5, .22), mat("8d97a6", "cfd8e2"), rot(z=52))
            # ---- chain across the breast
            for i in range(11):
                t = (i - 5) / 5
                s.box(f"chain{i}", (8 + 4.5 * t, 29.6 + 3.7 * t * t - (1.4 if i == 5 else 0) * 0, 2.35 + 1.0 * t * t), (.42, .42, .3), GOLD, rot(z=45, y=-14 * t))
            s.box("pend", (8, 28.3, 2.0), (.8, .8, .35), GOLD, rot(z=45))
            s.box("pendg", (8, 28.3, 1.75), (.42, .42, .3), flat("b98cff"), rot(z=45), 12)
            # ---- stole: two long gold-edged bands from the shoulders over the breast
            for x, k in SIDE:
                fw = tz * .7 + 1.2 * st * -x
                s.strip("stole" + k, [(8 + 4.2 * x, 34.6, 6.6), (8 + 4.4 * x, 33.6, 3.6), (8 + 4.0 * x, 27, 2.7), (8 + 3.9 * x, 21, 2.7), (8 + 4.7 * x, 10.5, .4 + fw)], [1.6, 1.6, 1.55, 1.55, 1.9], .42, PURPLE, GOLD)
                s.box("stoleh" + k, (8 + 4.7 * x, 10.3, .3 + fw), (1.95, .6, .58), GOLD)
                s.box("stolec" + k, (8 + 4.45 * x, 13.6, .75 + fw * .7), (.3, 1.25, .5), GOLD)
                s.box("stoled" + k, (8 + 4.45 * x, 14.0, .75 + fw * .7), (.85, .3, .5), GOLD)
            # ---- cape: folds falling from the shoulders
            for i in range(9):
                t = (i - 4) / 4
                back = 2.0 * abs(st) + 6.0 * atk + 4.5 * cast
                dz = .8 if i % 2 else 0
                pts = [(8 + 6.6 * t, 34.4 - 1.0 * abs(t), 12.0 - 1.7 * abs(t)), (8 + 7.4 * t, 24, 13.4 + dz - 1.6 * abs(t) + back * .25),
                       (8 + 8.6 * t, 12, 14.6 + dz - 1.4 * abs(t) + back * .6), (8 + 10.0 * t, 1.6 + .25 * back, 16.6 + dz - 1.2 * abs(t) + back)]
                s.strip(f"cape{i}_", pts, [.95, 1.05, 1.2, 1.38], .38, PLUM if i % 2 else PURPLE, up=(.25 * t, 0, 1))
                s.box(f"capeh{i}", V3(*pts[3]) + (0, .5, 0), (1.42, .65, .52), GOLD, rot(x=-10))
            # ---- high collar framing the head
            s.shell("collar", (8, 33.6, 7.6), [(0, 4.6), (6.4, 6.6)], 7, PURPLE, .4, arc=(68, 292), squash=.9)
            s.shell("collarg", (8, 33.6, 7.6), [(6.0, 6.55), (7.0, 6.95)], 7, GOLD, .5, arc=(68, 292), squash=.9)
            # ---- pauldrons: three folded shells over plate
            for x, k in SIDE:
                lift = (10 if (cast or atk) and x > 0 else 0)
                r = rot(z=(-24 + lift) * x) @ rot(y=0)
                c = V3(8 + 8.0 * x, 32.6, 7.8)
                for i, (dx, dy, w, h, d) in enumerate([(-.4, 1.5, 3.1, 1.2, 3.9), (.9, .1, 3.2, 1.2, 4.4), (2.0, -1.5, 3.1, 1.3, 4.7)]):
                    q = r @ rot(z=-12 * i * x)
                    p = c + r @ V3(dx * x, dy, 0)
                    s.box(f"pa{k}{i}", p, (w, h, d), PURPLE, q)
                    s.box(f"pb{k}{i}", p + q @ V3(0, .3, 0), (w * .82, h, d + .55), PURPLE, q)
                    if i == 2:
                        s.box(f"pg{k}", p + q @ V3(.25 * x, -h, 0), (w + .15, .38, d + .25), GOLD, q)
                        s.box(f"ph{k}", p + q @ V3(.1 * x, -h, 0), (w * .84, .38, d + .8), GOLD, q)
                s.box("pcrest" + k, c + r @ V3(-.2 * x, 2.9, 0), (.45, .55, 3.7), GOLD, r)
            # ---- arms
            sh = V3(8 + 8.6 * 1, 31.2, 7.6)
            if atk:
                el, ha, d = V3(17.6, 29.6, .8), V3(14.6, 30.6, -6.0), V3(-.10, .80, -.62)
            elif cast:
                el, ha, d = V3(20.4, 33.6, 3.6), V3(19.0, 38.6, -.4), V3(.10, 1, -.10)
            else:
                el, ha, d = V3(18.6, 24.6, 7.4), V3(19.6, 22.4 + .3 * st, .4), V3(.03, 1, -.03)
            arm(s, "r", sh, el, ha)
            staff(s, ha, look(d) @ rot(x=90), cast, 21.6 if not (atk or cast) else 14.0)
            s.fist("hr", ha, el, d, void, 1.05)
            sh = V3(8 - 8.6, 31.2, 7.6)
            if atk:
                el, ha, r = V3(-3.2, 27.4, 4.0), V3(-1.4, 30.6, -2.6), rot(x=-155, y=-12)
            elif cast:
                el, ha, r = V3(-4.6, 29.4, 2.6), V3(-4.8, 35.0, -2.2), rot(x=-150, y=24)
            else:
                el, ha, r = V3(-2.8, 24.8, 5.4), V3(-.6, 29.6 + .3 * st, -.4), rot(x=180, y=0)
            arm(s, "l", sh, el, ha)
            if cast:
                s.hand("hl", ha, r, void, curl=16, spread=16, size=1.15)
                s.blob("orb", ha + V3(.2, 4.6, -1.8), (1.7, 1.7, 1.7), flat("c79bff"), glow=15, fine=False)
                for i in range(5):
                    a = 2 * pi * i / 5
                    s.box(f"spark{i}", ha + V3(.2 + 3.2 * cos(a), 4.6 + 3.2 * sin(a), -1.8), (.4, .4, .4), flat("ecdcff"), rot(z=45, x=30), 15)
            else:  # blessing: two fingers up, two folded
                s.hand("hl", ha, r, void, curl=10, spread=5, size=1.1, fingers=(1.15, 1.15, .5, .5))
            # ---- head
            with s.turn(rot(x=(6 if not cast else -12) - lean * .6, y=0), (8, 34, 8)):
                head_serban(s)
    s.write("archbishop_serban_rm")


def arm(s, k, sh, el, ha):
    d = (ha - el) / np.linalg.norm(ha - el)
    s.ring("up" + k, sh, el, 2.0, 2.0, STEEL, over=.6)
    s.blob("elb" + k, el, (2.2, 2.2, 2.2), STEEL, fine=False)
    w = el + (ha - el) * .72
    s.ring("fore" + k, el, w, 1.75, 1.75, STEEL)
    s.ring("cuff" + k, el + (ha - el) * .42, w, 2.7, 2.7, PURPLE)  # wide sleeve end with gold rims
    s.ring("cuffa" + k, w - d * .25, w + d * .35, 2.95, 2.95, GOLD, over=.05)
    s.ring("cuffb" + k, el + (ha - el) * .38 - d * .3, el + (ha - el) * .38 + d * .2, 2.75, 2.75, GOLD, over=.05)
    s.ring("wr" + k, w, ha, 1.0, 1.0, void, over=.3)


def staff(s, c, r, cast, low):
    """Crozier: grip at c, shaft along the local y."""
    c = V3(*c)
    P = lambda x, y, z: c + r @ V3(x, y, z)  # noqa: E731
    high = 12.0
    s.box("rod", P(0, (high - low) / 2, 0), (.62, (high + low) / 2, .62), IRON, r)
    s.box("rodb", P(0, (high - low) / 2, 0), (.62, (high + low) / 2 - .05, .62), IRON, r @ rot(y=45))
    for i, y in enumerate((-low + .9, -low * .62, -low * .55, 3.2, 8.6)):
        s.drum(f"band{i}", P(0, y, 0), 1.25 if i else 1.45, .5 if i else .9, GOLD, r)
    # lantern: six bronze bars round a purple light
    y = 11.6
    s.drum("lana", P(0, y, 0), 2.3, .5, GOLD, r)
    s.drum("lanb", P(0, y + 5.0, 0), 2.3, .5, GOLD, r)
    s.drum("lanc", P(0, y + 5.8, 0), 1.6, .5, BRONZE, r)
    for i in range(6):
        q = r @ rot(y=60 * i)
        s.box(f"bar{i}", P(0, y + 2.5, 0) + q @ V3(0, 0, 1.95), (.36, 2.3, .36), BRONZE, q)
    s.drum("lamp", P(0, y + 2.5, 0), 1.25, 1.9, flat("d9b4ff" if cast else "7d46c8"), r, 15 if cast else 9, k=2)
    # curled iron horns
    for x, k in SIDE:
        pts = [P(0, y + 6.6, 0), P(2.2 * x, y + 6.8, 0), P(3.7 * x, y + 8.0, 0), P(3.6 * x, y + 9.6, 0), P(2.6 * x, y + 9.9, 0)]
        s.limb("horn" + k, pts, [(.42, .42), (.38, .38), (.32, .32), (.26, .26)], IRON, over=.2)
    s.box("neck", P(0, y + 7.6, 0), (.5, 1.7, .5), IRON, r)
    s.drum("knop", P(0, y + 9.2, 0), 1.2, .5, GOLD, r)
    s.shell("bell", P(0, y + 9.8, 0), [(0, 3.2), (.9, 2.55), (3.0, 2.0), (4.4, 1.5), (5.0, .6)], 8, BRONZE, .35, q=r)
    s.drum("bellin", P(0, y + 10.3, 0), 2.2, .4, flat("e6ccff" if cast else "3a1c50"), r, 15 if cast else 0)
    s.drum("bellt", P(0, y + 15.2, 0), .75, .6, GOLD, r, k=2)


def head_serban(s):
    s.ring("nape", (8, 32.6, 7.8), (8, 35.6, 7.6), 1.9, 1.9, void)
    s.blob("skull", (8, 38.4, 7.6), (3.1, 3.5, 3.3), void)
    s.box("brow", (8, 40.0, 4.55), (2.9, .5, .55), void, rot(x=-12))
    s.box("nose", (8, 38.0, 4.2), (.42, 1.2, .5), void, rot(x=-12))
    s.box("chin", (8, 35.4, 5.4), (1.35, .85, 1.3), void, rot(x=14))
    for x, k in SIDE:
        s.box("cheek" + k, (8 + 1.75 * x, 36.6, 5.4), (.75, 1.6, 1.0), void, rot(z=-20 * x, x=10))
        r = rot(z=17 * x, y=-10 * x)
        c = V3(8 + 1.42 * x, 38.95, 4.4)
        s.box("halo" + k, c, (1.18, .52, .3), flat("48d8ff"), r, 12)
        s.box("eye" + k, c + (0, 0, -.18), (.86, .27, .3), flat("ffffff"), r, 15)
        s.box("lid" + k, c + r @ V3(0, .72, -.2), (1.45, .32, .5), flat("0a0818"), r)
        s.strip("lap" + k, [(8 + 1.6 * x, 41.0, 11.0), (8 + 2.0 * x, 35, 12.6), (8 + 2.3 * x, 29.6, 13.8)], .8, .25, PURPLE, GOLD, up=(0, 0, 1), ew=.24)
    # ---- mitre: two peaked shields leaning together, gold frame, a bell and a stone in front
    s.shell("band", (8, 40.9, 7.6), [(0, 3.75), (1.5, 3.85)], 10, GOLD, .45)
    for i in range(5):
        a = math.radians((i - 2) * 24)
        s.box(f"stud{i}", (8 + 3.9 * sin(a), 41.7, 7.6 - 3.9 * cos(a)), (.38, .38, .3), flat("b98cff" if i % 2 == 0 else "8ff0ff"), rot(y=-math.degrees(a)) @ rot(z=45), 10)
    for z, k in ((-1, "f"), (1, "b")):
        q = rot(x=-9 * z) if z < 0 else rot(x=-9)
        q = rot(x=9 * -z)
        o = V3(8, 42.2, 7.6 + 3.0 * z)
        s.box("shield" + k, o + q @ V3(0, 2.1, 0), (3.75, 2.3, .5), PURPLE, q)
        for x, j in SIDE:  # sides swell out, then run to a point
            e0, e1, e2 = V3(3.6 * x, -.2, 0), V3(4.35 * x, 3.9, 0), V3(0, 10.0, 0)
            for n, (a, b) in enumerate(((e0, e1), (e1, e2))):
                d = (b - a) / np.linalg.norm(b - a)
                ang = math.degrees(math.atan2(-d[0], d[1]))
                s.box(f"edge{k}{j}{n}", o + q @ ((a + b) / 2), (.42, np.linalg.norm(b - a) / 2 + .3, .78), GOLD, q @ rot(z=ang))
                if n:
                    inn = q @ rot(z=ang)
                    s.box(f"wing{k}{j}", o + q @ ((a + b) / 2) + inn @ V3(-1.35 * x, -.5, 0), (1.35, np.linalg.norm(b - a) / 2 - .4, .46), PURPLE, inn)
        s.box("mid" + k, o + q @ V3(0, 4.8, 0), (1.0, 4.0, .48), PURPLE, q)
        s.box("post" + k, o + q @ V3(0, 4.6, .32 * z), (.42, 4.6, .5), GOLD, q)
        if z < 0:
            s.box("mb0", o + q @ V3(0, 4.7, -.8), (1.0, 1.2, .45), GOLD, q)
            s.box("mb1", o + q @ V3(0, 3.5, -.85), (1.55, .38, .55), GOLD, q)
            s.box("mb2", o + q @ V3(0, 6.0, -.8), (.55, .4, .4), GOLD, q)
            s.box("mbg", o + q @ V3(0, 7.7, -.65), (.62, .62, .4), flat("b98cff"), q @ rot(z=45), 13)
    s.box("gusset", (8, 44.4, 7.6), (3.1, 2.4, 2.3), PLUM)
    s.box("gusseu", (8, 47.0, 7.6), (1.8, 1.6, 1.7), PLUM)
    with s.turn(rot(x=.01), (8, 50, 7.6)):
        s.box("cross0", (8, 53.4, 7.6), (.36, 1.7, .36), GOLD, rot(y=.5))
        s.box("cross1", (8, 53.8, 7.6), (1.15, .36, .36), GOLD, rot(y=.5))


if __name__ == "__main__":
    serban()
