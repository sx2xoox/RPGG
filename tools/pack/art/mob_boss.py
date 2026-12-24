#!/usr/bin/env python3
"""``Boss``: a sculpt of freely turned boxes with the helpers every great boss is built from (docs/modules/mob_remake.md §9.4).

Design space: ground at y 0, 48 units tall, centre x = z = 8, facing -Z, the figure's right hand at +X.
World-unit kit on top of it: boss_kit.py.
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
