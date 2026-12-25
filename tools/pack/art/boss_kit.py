#!/usr/bin/env python3
"""Shared kit of the great bosses (docs/modules/mob_remake.md §10): parts drawn in world units, then fitted.

A boss file draws every part of every pose in one space: 1 unit = 1/16 block at the size he has in game, ground y 0,
x to his right, -z ahead of him. ``make`` fits each part into the 48 unit model box, writes the sculpts, declares the
items and puts ``at``/``scale``/frames into the content file between the ``#<id:...>`` markers.
"""
from __future__ import annotations

import re
from contextlib import contextmanager
from pathlib import Path

import numpy as np

from mob_boss import Boss
from mob_round import V3, hx, look, noise, ramp

RP = Path(__file__).resolve().parents[3] / "resourcepack"
MOBS = RP.parent / "plugin/src/main/resources/content/mobs"


def mottle(cols, f=.22, seed=0, top=.16, wear=None):
    """Hand-placed looking blotches, two sizes; ``wear`` lightens upper faces."""
    cols = [hx(c) for c in cols]
    return lambda p, n: ramp(.06 + .80 * (.60 * noise(p, f, seed) + .40 * noise(p, f * 3.1, seed + 1)) + top * n[1], cols)


def local(paint, r, c):
    """Paint in the frame of a turned body."""
    return lambda p, n: paint((p - c) @ r, n @ r)


def fur(cols, seed=0, top=.18, run=.28, f=.85):
    """Coat of short hairs: single-texel streaks that run downwards on the flanks and backwards on the back."""
    cols = [hx(c) for c in cols]

    def paint(p, n):
        k = V3(f, f * run, f) if abs(n[1]) < .75 else V3(f, f, f * run)
        return ramp(.04 + .62 * noise(p * k, 1, seed) + .26 * noise(p, .16, seed + 1) + top * n[1], cols)
    return paint


def grain(cols, seed=0, top=.1, f=.9, run=.12, axis=2):
    """Old wood: streaks along one axis of the frame it is painted in (see ``Part.held``)."""
    cols = [hx(c) for c in cols]
    k = V3(f, f, f)
    k[axis] = f * run
    return lambda p, n: ramp(.05 + .60 * noise(p * k, 1, seed) + .25 * noise(p, .3, seed + 1) + top * n[1], cols)


def nrm(v):
    v = V3(*v)
    return v / np.linalg.norm(v)


def bend(a, b, l1, l2, to):
    """Elbow or knee between a and b, turned towards ``to``; b comes back pulled in when out of reach."""
    a, b = V3(*a), V3(*b)
    d = b - a
    L = min(np.linalg.norm(d), l1 + l2 - .2)
    d = d / np.linalg.norm(d)
    x = (l1 * l1 - l2 * l2 + L * L) / (2 * L)
    to = V3(*to) - d * (V3(*to) @ d)
    return a + d * x + to / np.linalg.norm(to) * max(0, l1 * l1 - x * x) ** .5, a + d * L


# ---------------------------------------------------------------------------------------------------- parts
IRON = mottle(["17171d", "25252e", "353541", "4a4a59"], seed=6, top=.2)


class Part(Boss):
    """A part in world units, fitted into the model box when written."""
    def __init__(self, name, scale, kmax=.62):
        super().__init__()
        self.name, self.scale, self.kmax, self.texel = name, scale, kmax, 0

    def frame(self, name):
        super().frame(name)
        self.stack = [(np.eye(3), V3(0, 0, 0))]
        self.base = self.stack[-1]
        return self

    def beam(self, name, a, b, w, h, paint, over=.6, roll=0, glow=0, soft=False):
        a, b = V3(*a), V3(*b)
        self.box(name, (a + b) / 2, (w, h, np.linalg.norm(b - a) / 2 + over), paint, look(b - a, roll), glow, soft=soft)

    @contextmanager
    def swell(self, k):
        """Everything added inside comes out k times as large about the turned origin."""
        at = len(self.cur)
        yield
        R, d = self.base
        for i in range(at, len(self.cur)):
            n, c, r, h, *rest = self.cur[i]
            self.cur[i] = (n, (c - d) * k + d, r, h * k, *rest)

    def held(self, paint, r, c):
        """``local`` for a body added inside ``turn``."""
        return local(paint, self.base[0] @ r, self.at(c))

    def drum16(self, name, c, r, h, paint, q=None):
        self.drum(name, c, r, h, paint, q, k=8)

    def chain(self, name, pts, paint=IRON, s=1.0):
        """Links between the points (one link per gap), every other one turned a quarter."""
        for i in range(len(pts) - 1):
            a, b = V3(*pts[i]), V3(*pts[i + 1])
            r = look(b - a, 90 * (i % 2))
            L = np.linalg.norm(b - a) / 2 + 1.0 * s
            m = (a + b) / 2
            for x in (-1, 1):
                self.box(f"{name}{i}s{x}", m + r @ V3(1.75 * s * x, 0, 0), (.62 * s, .62 * s, L), paint, r)
                self.box(f"{name}{i}e{x}", m + r @ V3(0, 0, (L - .6 * s) * x), (1.2 * s, .60 * s, .62 * s), paint, r)

    def fit(self):
        lo, hi = np.full(3, 1e9), np.full(3, -1e9)
        for els in self.frames.values():
            for _, c, r, h, *_ in els:
                e = np.maximum(np.abs(r) @ h, h)
                lo, hi = np.minimum(lo, c - e), np.maximum(hi, c + e)
        k = min(self.kmax, 46.5 / (hi - lo).max())
        return (lo + hi) / 2, k

    def export(self):
        C, k = self.fit()
        for fr, els in self.frames.items():
            self.frames[fr] = [(n, (c - C) * k + 8, r, h * k, (lambda p, q, f=paint: f((p - 8) / k + C, q)), g, a)
                               for n, c, r, h, paint, g, a in els]
        self.dens = min(3., max(1., self.texel / k))
        self.write(self.name)
        return [round(float(v) / 16 / self.scale, 4) for v in (C[0], C[1], -C[2])], round(float(1 / k / self.scale), 4)


def make(mob, file, scale, parts, frames, pose, phases=(("frames1", ""), ("frames2", "p2")), extra=None, share=None, texel=0, plain=False):
    """parts: {name: draw(s, P)}. frames: pose names; "" is rest, a/b the walk, <x>_atk, <x>_cast, *_atk_wind, *_atk_in.
    ``texel``: at least this many texels per world unit (giants, whose parts are shrunk a lot to fit).
    ``plain``: a body whose frames are shown by name only: no walk, no blow.
    ``share``: parts of another body worn as they are, as returned by its make."""
    at = {}
    for name, draw in parts.items():
        s = Part(name, scale)
        s.texel = texel
        for fr in frames:
            draw(s.frame(fr), pose(fr))
        at[name] = s.export()
    lines = [f"# {mob} (tools/pack/art/mob_{mob.split('_')[-1]}.py). Generated.", "items:"]
    for n in parts:
        for fr in frames:
            m = f"{n}_{fr}" if fr else n
            lines += [f"  mob_body/{m}:", "    type: model", f"    model: mob_body/{m}",
                      f'    textures: {{"0": {{png: item/mob_body/{n}.png}}}}',
                      '    tints: [{type: "minecraft:custom_model_data", index: 0, default: 16777215}]']
    (RP / "items" / f"mob_boss_{mob}.yml").write_text("\n".join(lines) + "\n", encoding="utf-8")
    f = MOBS / file
    t = f.read_text(encoding="utf-8")
    m = lambda n, x="": f"mob_body/{n}{'_' + x if x else ''}"  # noqa: E731
    out = {"parts": [f"      - {{model: {m(n)}, at: {p}, scale: {k}{(extra or {}).get(n, '')}}}" if plain else
                     f"      - {{model: {m(n)}, at: {p}, scale: {k}, walk: [{m(n, 'a')}, {m(n)}, {m(n, 'b')}, {m(n)}], attack: {m(n, 'atk')}{(extra or {}).get(n, '')}}}"
                     for n, (p, k) in {**at, **(share or {})}.items()]}
    for tag, pre in phases:
        q = lambda x, z=pre: "_".join(v for v in (z, x) if v)  # noqa: E731
        out[tag] = [f"          - {{cast: {m(n, q('cast'))}}}" if not pre else
                    f"          - {{model: {m(n, pre)}, walk: [{m(n, q('a'))}, {m(n, pre)}, {m(n, q('b'))}, {m(n, pre)}], attack: {m(n, q('atk'))}, cast: {m(n, q('cast'))}}}"
                    for n in at]
    for tag, ls in out.items():
        t, c = re.subn(rf"(#<{mob}:{tag}>[^\n]*\n).*?([ ]*#</{mob}:{tag}>)", lambda g: g[1] + "\n".join(ls) + "\n" + g[2], t, flags=re.S)
        assert c == 1, (mob, tag)
    f.write_text(t, encoding="utf-8")
    for n, v in at.items():
        print(n, *v)
    return at
