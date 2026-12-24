#!/usr/bin/env python3
"""Frame-by-frame combat effects shared by every class: slashes, impacts, waves, sigils, bolts, links, projectiles.

    python3 tools/pack/art/slash_fx.py            # textures, models, items/fx_slash.yml, preview sheet

Each effect is a flipbook: one texture and one item model per frame, swapped by the plugin every tick
(clazz/engine/Flipbook). A slash is a hair-thin white-gold edge with a faint
halo, trailing a translucent veil of fine strands that darkens and dissolves.

The art is colourless: every frame is two greyscale masks, the veil (tint 0, the skill's colour) and the light on
top of it (tint 1, a pale version of it). The plugin sets both tints per effect (clazz/engine/Tone), so one drawing
serves every class and follows element engravings.
"""
from __future__ import annotations

import json
import math
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image, ImageOps

sys.path.insert(0, str(Path(__file__).resolve().parent))
from wb_common import ROOT  # noqa: E402

np.seterr(invalid="ignore")
SS = 2
ARC_W, ARC_H, RIM = 768, 144, 252          # unrolled crescent canvas; RIM = rim radius in texels
TEX = ROOT / "resourcepack" / "textures" / "item" / "fx_slash"
MODELS = ROOT / "resourcepack" / "models" / "fx_slash"
ITEMS = ROOT / "resourcepack" / "items" / "fx_slash.yml"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "skills" / "slash_fx.png"

# Six tones, light to dark. 0-2 end up in the light mask, 3-5 in the veil mask (see split).
TONES = [np.array([v, v, v], float) for v in (250, 200, 160, 120, 80, 40)]
RAMPS = {"ember": TONES}


def hexes(ramp):
    return list(ramp)


def smooth(x):
    x = np.clip(x, 0, 1)
    return x * x * (3 - 2 * x)


def noise(a, b, seed):
    """Value noise in [0, 1] at real coordinates."""
    ia, ib = np.floor(a).astype(np.int64), np.floor(b).astype(np.int64)
    fa, fb = smooth(a - ia), smooth(b - ib)

    def h(x, y):
        n = (x * 374761393 + y * 668265263 + seed * 982451653) & 0xFFFFFFFF
        n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
        return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0
    return (h(ia, ib) * (1 - fa) + h(ia + 1, ib) * fa) * (1 - fb) + (h(ia, ib + 1) * (1 - fa) + h(ia + 1, ib + 1) * fa) * fb


class Canvas:
    def __init__(self, w, h):
        self.w, self.h = w, h
        self.rgb = np.zeros((h * SS, w * SS, 3))
        self.a = np.zeros((h * SS, w * SS))
        y, x = np.mgrid[0:h * SS, 0:w * SS]
        self.x, self.y = (x + .5) / SS, (y + .5) / SS

    def put(self, mask, color, alpha=1.0):
        self.rgb[mask] = color
        self.a[mask] = np.maximum(self.a[mask], alpha) if alpha < 1 else 1.0

    def image(self):
        h, w = self.h, self.w
        a = self.a.reshape(h, SS, w, SS).mean((1, 3))
        c = (self.rgb * self.a[..., None]).reshape(h, SS, w, SS, 3).sum((1, 3)) / np.maximum(self.a.reshape(h, SS, w, SS).sum((1, 3)), 1e-6)[..., None]
        a = np.where(a < 0.06, 0, a)
        # blended texels snap back to the painted colours; only the alpha keeps the soft edge
        paint = np.unique(self.rgb[self.a > 0], axis=0)
        if len(paint):
            c = paint[((c[:, :, None, :] - paint[None, None]) ** 2).sum(-1).argmin(-1)]
        # colour bleeds under transparent texels so filtering never shows a dark fringe
        out = np.dstack([np.where(a[..., None] > 0, c, 0), a * 255]).round().astype(np.uint8)
        return Image.fromarray(out, "RGBA")


def arc(ramp, seed, sweep, thick, head, tail, erode, thin=1.0, specks=0.0):
    """Crescent swept left to right, drawn unrolled: x is the angle over half a turn, y the distance below the rim.

    ``shell`` bends it into a flaring ring segment, so the blade shows its width from any side."""
    c = Canvas(ARC_W, ARC_H)
    cols = np.array(hexes(RAMPS[ramp]))
    r = RIM - c.y
    ang = (c.x / ARC_W - .5) * 180
    u = (ang + sweep / 2) / sweep
    ro = 243 - 20 * (1 - np.clip(u, 0, 1)) ** 2
    v = (u - tail) / max(1e-3, head - tail)
    vv = np.clip(v, 1e-4, 1)
    th = 2 * thick * thin * vv ** 0.9 * (1 - vv ** 5) ** 0.75
    # strands follow the sweep: very long along the angle, about a texel across
    strand = .5 * noise(ang / 26, r / 1.5, seed) + .3 * noise(ang / 14, r / 3.4, seed + 7) + .2 * noise(ang / 40, r / 9, seed + 3)
    d = (ro - r) / np.maximum(th, 1e-3)
    on = (v > 0) & (v < 1)
    veil = on & (d >= 0) & (d < 1)
    age = 1 - vv
    k = np.clip(d * 1.05 + .42 * age + .62 * (strand - .5) + .3 * erode, 0, 1)
    idx = np.digitize(k, [.045, .12, .23, .46, .74])
    # the veil thins out inwards and with age, and tears along the strands as it erodes
    a = np.clip(1 - d, 0, 1) ** .75 * (1 - .55 * age) * (1 - .35 * erode)
    a *= smooth((strand - (.18 + .34 * d + .42 * erode * (.4 + age))) / .2)
    c.rgb[veil] = cols[idx[veil]]
    c.a[veil] = np.clip(a * 1.15, 0, .94)[veil]
    # cutting edge: 2-3 texels of light, widest just behind the head
    edge = (2.6 * np.clip(vv * 1.2, 0, 1) ** 1.4 * (1 - vv ** 14) + .25) * (1 - .45 * erode)
    e = on & (np.abs(ro - r - 1) < edge) & (vv > .12 + .3 * erode)
    c.rgb[e] = np.where((vv > .55)[e][:, None], cols[0], cols[1])
    c.a[e] = np.clip(.35 + vv, 0, 1)[e]
    # halo just outside the edge
    out = ro - r
    h = on & (out < 0) & (out > -11)
    c.rgb[h] = cols[2]
    c.a[h] = np.maximum(c.a, .34 * np.clip(1 + out / 11, 0, 1) ** 1.6 * vv ** 1.5 * (1 - erode))[h]
    # two loose hairlines, one ahead of the edge and one deep in the veil
    for off, t0, t1, wd, ci in ((7, .3, .94, 1.0, 1), (-2.35 * thick, .35, .9, 1.0, 2), (-2.7 * thick, .55, .95, .8, 3)):
        lv = np.clip((v - t0) / (t1 - t0), 0, 1)
        m = (v > t0) & (v < t1) & (np.abs(r - (ro + off * (.5 + .5 * vv))) < wd * np.sin(np.pi * lv) * (1 - erode * .5))
        c.rgb[m] = cols[ci]
        c.a[m] = np.maximum(c.a, .75 * np.sin(np.pi * lv) * (1 - .6 * erode))[m]
    rng = np.random.default_rng(seed + int(head * 100) + int(tail * 1000))
    for _ in range(int(specks)):
        q = (rng.uniform(max(tail, head - .5), min(1.03, head + .05)) - .5) * sweep
        px, py, w, l = (q / 180 + .5) * ARC_W, rng.uniform(4, 90), rng.uniform(.8, 1.5), rng.uniform(5, 15)
        lean = rng.uniform(-.12, .2)
        dx, dy = c.x - px, c.y - py
        al, ac = dx * math.cos(lean) + dy * math.sin(lean), -dx * math.sin(lean) + dy * math.cos(lean)
        c.put(np.abs(al) / l + np.abs(ac) / w < 1, cols[int(rng.integers(0, 3))])
    return c.image()


def arc_book(ramp, seed, sweep, thick, mirror=False):
    k = [(.46, .0, .0, .85, 0), (.88, .0, .04, 1., 4), (1., .08, .18, 1., 9), (1., .24, .40, .88, 12), (1., .42, .60, .70, 11),
         (1., .60, .78, .50, 8), (1., .77, .92, .30, 5)]
    out = [arc(ramp, seed, sweep, thick, h, t, e, th, sp) for h, t, e, th, sp in k]
    return [ImageOps.mirror(im) for im in out] if mirror else out


def impact_book(ramp, seed):
    """A single clean cut across the body: one long glint, a short counter-glint, fine needles and a thin ring."""
    cols = hexes(RAMPS[ramp])
    out = []
    rng = np.random.default_rng(seed)
    needles = [(rng.uniform(0, 2 * math.pi), rng.uniform(.5, 1), rng.uniform(.7, 1.2)) for _ in range(14)]
    for f, (cut, wide, ring, r0, r1, w) in enumerate(((92, 9, 14, 10, 44, 2.2), (126, 7.5, 34, 26, 92, 2.1), (118, 4.5, 56, 52, 114, 1.7),
                                                      (88, 2.2, 72, 82, 122, 1.2), (0, 0, 0, 104, 126, .9))):
        c = Canvas(256, 256)
        X, Y = c.x - 128, c.y - 128
        R, A = np.hypot(X, Y), np.arctan2(Y, X)
        glow = np.clip(1 - R / 62, 0, 1) ** 2 * (.5, .55, .3, .1, 0)[f]
        c.rgb[glow > 0], c.a = cols[2], np.maximum(c.a, glow)
        if ring:
            # broken ring, heaviest across the cut
            t = (3.2 - f * .8) * np.clip(np.abs(np.sin(A + .62)) ** 3, 0, 1)
            m = np.abs(R - ring) < t
            c.rgb[m] = cols[3] if f > 1 else cols[2]
            c.a[m] = (.75, .7, .5, .3, 0)[f]
        for a, ln, ww in needles:
            al, ac = X * math.cos(a) + Y * math.sin(a), -X * math.sin(a) + Y * math.cos(a)
            q = (al - r0 * ln) / max(1, (r1 - r0) * ln)
            wd = w * ww * np.clip(np.where(q < .75, q / .75, (1 - q) / .25), 0, 1)
            c.put((q > 0) & (q < 1) & (np.abs(ac) < wd * 1.7), cols[3], .7)
            c.put((q > 0) & (q < 1) & (np.abs(ac) < wd), cols[1 if f < 3 else 2])
        if cut:
            for scale, ci, al_ in ((1.7, 3, .55), (1.15, 2, .9), (.75, 1, 1), (.45, 0, 1)):
                for ang, l, t in ((-.62, cut, wide), (.98, cut * .42, wide * .7)):
                    al, ac = X * math.cos(ang) + Y * math.sin(ang), -X * math.sin(ang) + Y * math.cos(ang)
                    c.put(np.abs(ac) < t * scale * np.clip(1 - np.abs(al) / (l * (.55 + .27 * scale)), 0, 1) ** 1.8, cols[ci], al_)
        out.append(c.image())
    return out


def streak_book(ramp, seed):
    """Long cut left on the ground by a dash (texture right = where the dash ended)."""
    cols = np.array(hexes(RAMPS[ramp]))
    out = []
    for head, tail, w, er in ((.55, .0, 1, .0), (1, .05, 1.05, .08), (1, .18, .9, .3), (1, .36, .65, .5), (1, .56, .42, .7), (1, .76, .25, .85)):
        c = Canvas(512, 96)
        v = np.clip((c.x / 512 - tail) / (head - tail), 0, 1)
        n = .6 * noise(c.x / 90, c.y / 1.5, seed) + .4 * noise(c.x / 40, c.y / 3.5, seed + 3)
        for cy, tk, a0 in ((48, 17, 0), (17, 4, .25), (80, 5, .12)):
            vv = np.clip((v - a0) / (1 - a0), 0, 1)
            d = np.abs(c.y - cy) / np.maximum(tk * w * vv ** .8 * (1 - vv ** 9) ** .6, 1e-3)
            m = (vv > 0) & (vv < 1) & (d < 1)
            k = np.clip(d * .95 + .4 * (1 - vv) + .5 * (n - .5) + er * .2, 0, 1)
            a = np.clip(1 - d, 0, 1) ** .6 * (.45 + .55 * vv) * smooth((n - (.16 + .3 * d + .4 * er)) / .2) * (1 - .3 * er)
            c.rgb[m] = cols[np.digitize(k, [.07, .16, .28, .5, .76])[m]]
            c.a[m] = np.clip(a * 1.2, 0, .96)[m]
        out.append(c.image())
    return out


# ---------------------------------------------------------------- shapes drawn from their centre

def polar(c):
    """Distance from the centre (1 = the edge of the picture) and angle."""
    X, Y = c.x - c.w / 2, c.y - c.h / 2
    return np.hypot(X, Y) / (c.w / 2), np.arctan2(Y, X)


def tint(c, m, k, a, cuts=(.07, .16, .30, .55, .8)):
    """Paints mask ``m`` with tone by ``k`` (0 = hottest) where it is more opaque than what is there."""
    cols = np.array(TONES)
    m = m & (a > c.a)
    c.rgb[m] = cols[np.digitize(k, cuts)[m]]
    c.a[m] = np.clip(a, 0, 1)[m]


def gust_book(seed, sweep, mirror=False):
    """Wind off a fan: separate ribbons that peel apart instead of one solid blade."""
    out = []
    rng = np.random.default_rng(seed)
    ribs = [(rng.uniform(-3, 3) + 18 * i, rng.uniform(.0, .16), rng.uniform(.82, 1.0), 15 - 1.7 * i) for i in range(6)]
    for head, tail, er in ((.5, 0, 0), (.92, .02, .05), (1, .14, .15), (1, .32, .35), (1, .5, .55), (1, .68, .75), (1, .84, .9)):
        c = Canvas(ARC_W, ARC_H)
        r = RIM - c.y
        ang = (c.x / ARC_W - .5) * 180
        u = (ang + sweep / 2) / sweep
        n = .6 * noise(ang / 24, r / 1.6, seed) + .4 * noise(ang / 12, r / 4, seed + 5)
        for i, (off, t0, t1, w) in enumerate(ribs):
            h, t = min(head, t1), max(tail, t0)
            if h <= t:
                continue
            v = np.clip((u - t) / (h - t), 0, 1)
            mid = 240 - off * (.75 + .5 * u + .25 * er) - 16 * (1 - np.clip(u, 0, 1)) ** 2 + 3 * np.sin(u * 7 + i)
            wd = w * np.clip(v, 0, 1) ** .7 * (1 - v ** 7) ** .7 * (1 - .4 * er)
            d = (mid - r) / np.maximum(wd, .3)
            m = (v > 0) & (v < 1) & (d > -.35) & (d < 1)
            a = np.clip(1 - np.abs(d), 0, 1) ** .7 * (.35 + .65 * v) * (1 - .12 * i) * smooth((n - (.1 + .3 * d + .4 * er)) / .25)
            tint(c, m, np.clip(np.abs(d) * .9 + .06 * i + .5 * (n - .5) + .25 * (1 - v), 0, 1), a * 1.15)
        for _ in range(int(9 * min(1, head * 1.2) * (1 - er))):
            q = rng.uniform(tail, head)
            px, py = ((q - .5) * sweep / 180 + .5) * ARC_W, rng.uniform(10, 120)
            c.put(np.abs(c.x - px) / rng.uniform(6, 16) + np.abs(c.y - py) / rng.uniform(.7, 1.3) < 1, TONES[int(rng.integers(0, 3))])
        out.append(c.image())
    return [ImageOps.mirror(im) for im in out] if mirror else out


def spin_book(seed):
    """Two blades chasing each other all the way round (the picture is a full turn)."""
    out = []
    for f, (ln, er) in enumerate(((.3, .1), (.46, 0), (.48, .02), (.44, .15), (.4, .5), (.3, .8))):
        c = Canvas(ARC_W, 96)
        r = c.y
        n = .55 * noise(c.x / 70, r / 1.6, seed + f) + .45 * noise(c.x / 34, r / 4, seed + 3 + f)
        for k in (0, .5):
            v = np.mod(c.x / ARC_W - k + ln, 1) / ln
            on = v < 1
            th = 46 * np.clip(v, 1e-4, 1) ** .9 * (1 - np.clip(v, 0, 1) ** 9) ** .6
            d = (r - 8) / np.maximum(th, .3)
            a = np.clip(1 - d, 0, 1) ** .75 * (.3 + .7 * v) * smooth((n - (.12 + .3 * d + .4 * er)) / .22) * (1 - .3 * er)
            tint(c, on & (d >= 0) & (d < 1), np.clip(d * .95 + .4 * (1 - v) + .55 * (n - .5) + er * .2, 0, 1), a * 1.15)
            tint(c, on & (np.abs(r - 8) < 2.4 * v ** 1.3 * (1 - v ** 14) * (1 - .5 * er)), np.zeros_like(r), .2 + .8 * v)
        out.append(c.image())
    return out


def wave_book(seed):
    """Shock ring running outward over the ground."""
    out = []
    for rad, w, er in ((.30, .22, 0), (.55, .30, .05), (.75, .30, .2), (.88, .24, .4), (.95, .16, .62), (.985, .09, .82)):
        c = Canvas(256, 256)
        R, A = polar(c)
        n = .5 * noise((A + 4) * 14, R * 3.2, seed) + .5 * noise((A + 4) * 33, R * 5, seed + 1)
        d = (rad - R) / w
        a = np.clip(1 - d, 0, 1) ** 1.1 * smooth((n - (.08 + .45 * d + .3 * er)) / .25) * (1 - .55 * er)
        tint(c, (d > 0) & (d < 1), np.clip(d * .85 + .4 * (n - .5) + .25 * er, 0, 1), a)
        tint(c, np.abs(R - rad) < .011 * (1.5 - er), np.full_like(R, .1 * (er > .5)), np.full_like(R, 1 - .7 * er))
        tint(c, (R > rad) & (R < rad + .03), np.full_like(R, .25), .35 * (1 - (R - rad) / .03) * (1 - er))
        out.append(c.image())
    return out


def rim_book():
    """One thin ring: closes in on the spot where something is about to land."""
    c = Canvas(256, 256)
    R, A = polar(c)
    e = np.abs(R - .97) / .014
    tint(c, e < 1, e * .3, 1 - .3 * e)
    e = (.95 - R) / .12
    tint(c, (e > 0) & (e < 1), np.full_like(e, .5), .45 * (1 - e) ** 2)
    return [c.image()]


def _line(c, x0, y0, x1, y1, w):
    dx, dy = x1 - x0, y1 - y0
    q = np.clip(((c.x - x0) * dx + (c.y - y0) * dy) / max(1e-6, dx * dx + dy * dy), 0, 1)
    return np.hypot(c.x - x0 - dx * q, c.y - y0 - dy * q) < w


def sigil_book(kind):
    """Drawn circle that marks a lasting area. Thin inlaid lines over a faint wash, a bright rim at the judged edge."""
    c = Canvas(288, 288)
    R, A = polar(c)
    H = 144

    def ring(r, w, k, a=1.0):
        tint(c, np.abs(R - r) < w / H, np.full_like(R, k), np.full_like(R, a))

    def at(r, deg):
        t = math.radians(deg - 90)
        return H + math.cos(t) * r * H, H + math.sin(t) * r * H

    def line(p, q, w, k, a=1.0):
        tint(c, _line(c, *p, *q, w), np.full_like(R, k), np.full_like(R, a))

    def ticks(n, r0, r1, w, k, a=1.0, off=0.0):
        for i in range(n):
            t = off + 360 * i / n
            line(at(r0, t), at(r1, t), w, k, a)

    def poly(n, r, w, k, a=1.0, step=1, off=0.0):
        for i in range(n):
            line(at(r, off + 360 * i / n), at(r, off + 360 * (i + step) / n), w, k, a)

    n = noise((A + 4) * 5, R * 7, 5)
    tint(c, R < .97, np.full_like(R, .6), np.clip(.05 + .42 * np.clip((R - .72) / .25, 0, 1) ** 2, 0, 1) * (.65 + .5 * n))
    ring(.965, 2.0, 0)
    ring(.925, .8, .4, .9)
    if kind == "rune":
        ring(.80, 1.2, .2)
        ring(.44, 1.2, .2)
        poly(3, .80, 1.1, .1, 1, 1, 0)
        poly(3, .80, 1.1, .1, 1, 1, 60)
        rng = np.random.default_rng(4)
        for i in range(12):                       # letters between the two outer rings
            t = 30 * i + 15
            for _ in range(3):
                a0, a1 = rng.uniform(-3.4, 3.4, 2)
                r0, r1 = rng.choice([.825, .862, .90], 2)
                line(at(r0, t + a0), at(r1, t + a1), 1.1, .2)
        ring(.18, 1.0, .4)
        ticks(6, .18, .44, .8, .4, .8, 30)
    elif kind == "bell":
        for i in range(8):                        # overlapping toll rings: a rosette
            x, y = at(.42, 45 * i)
            tint(c, np.abs(np.hypot(c.x - x, c.y - y) - .42 * H) < 1.0, np.full_like(R, .22), np.where(R < .85, 1.0, 0))
        ring(.84, 1.3, .1)
        ticks(24, .85, .90, 1.0, .25)
        ticks(8, .80, .92, 2.0, .05, 1, 22.5)
        ring(.14, 1.6, .1)
    elif kind == "clock":
        ring(.82, 1.2, .1)
        ticks(60, .84, .885, .8, .3)
        ticks(12, .80, .90, 2.0, .05)
        ring(.55, .9, .3)
        for i in range(6):                        # escapement teeth
            line(at(.55, 60 * i), at(.68, 60 * i + 22), 1.2, .15)
            line(at(.68, 60 * i + 22), at(.55, 60 * i + 32), 1.2, .15)
        line(at(-.1, 10), at(.74, 10), 2.4, .02)
        line(at(-.1, 125), at(.48, 125), 3.0, .02)
        ring(.05, 4, .02)
    elif kind == "petal":
        for i in range(5):
            for s in (-1, 1):                     # each petal is two arcs meeting at a notch
                pts = [at(.10 + .72 * math.sin(math.pi / 2 * q), 72 * i + s * 30 * math.sin(math.pi * q ** .8) * (1 - .25 * q)) for q in np.linspace(0, 1, 13)]
                for p, q in zip(pts, pts[1:]):
                    line(p, q, 1.2, .12)
            line(at(.14, 72 * i), at(.52, 72 * i), .8, .35, .9)
            line(at(.88, 72 * i + 36), at(.78, 72 * i + 36), 2.2, .05)
        ring(.10, 1.2, .1)
    elif kind == "hunt":
        ring(.70, 1.0, .3)
        for i in range(4):
            t = 90 * i
            line(at(.30, t), at(.90, t), 1.2, .1)
            line(at(.62, t), at(.78, t - 9), 2.0, .05)
            line(at(.62, t), at(.78, t + 9), 2.0, .05)
        ticks(36, .86, .90, .8, .35)
        poly(4, .30, 1.2, .15, 1, 1, 45)
    elif kind == "snare":
        for i in range(18):
            t = 20 * i
            line(at(.90, t), at(.70, t + 10), 1.6, .08)
            line(at(.70, t + 10), at(.90, t + 20), 1.6, .08)
        ring(.58, 1.2, .2)
        ticks(9, .26, .58, 1.0, .3)
        ring(.26, 1.4, .1)
    base = c.image()
    out = []
    for a in (.33, .75, 1.0, .75, .33):          # frames alike share one texture
        im = np.asarray(base).astype(float)
        im[..., 3] *= a
        out.append(Image.fromarray(im.round().astype(np.uint8), "RGBA"))
    return out


def cone_book(seed):
    """Front rolling out over a 100 degree fan; the pivot is the middle of the lower edge."""
    out = []
    for f, (rad, w, er) in enumerate(((.34, .30, 0), (.62, .42, 0), (.82, .46, .12), (.93, .42, .35), (.97, .34, .6), (.985, .22, .82))):
        c = Canvas(288, 192)
        X, Y = c.x - 144, 192 - c.y
        R, A = np.hypot(X, Y) / 188, np.degrees(np.arctan2(X, Y))
        side = np.clip((50 - np.abs(A)) / 9, 0, 1)
        n = .6 * noise((A + 90) / 2.3, R * 2.2 - f * .3, seed) + .4 * noise((A + 90) / 1.1, R * 4 - f * .5, seed + 2)
        d = (rad - R) / w
        a = np.clip(1 - d, 0, 1) ** .9 * side ** .6 * smooth((n - (.14 + .34 * d + .34 * er)) / .22) * (1 - .5 * er)
        tint(c, (d > 0) & (d < 1), np.clip(d * .8 + .55 * (n - .5) + .25 * er, 0, 1), a)
        rim = rad + .012 * np.sin(np.radians(A) * 9 + f)
        tint(c, np.abs(R - rim) < .009 * side * (1.4 - er), np.full_like(R, .05), side * (1 - .75 * er))
        out.append(c.image())
    return out


def _jag(rng, n, amp):
    """Midpoint-displaced path along 0..1: offsets at n + 1 points."""
    y = np.zeros(n + 1)
    step, a = n, amp
    while step > 1:
        for i in range(step // 2, n, step):
            y[i] = (y[i - step // 2] + y[i + step // 2]) / 2 + rng.uniform(-a, a)
        step //= 2
        a *= .58
    return y


def bolt_book(seed, w, h, vertical):
    """Lightning: a white core with a halo and a few side branches, redrawn from a new path every other frame."""
    out = []
    for f, (core, halo, er) in enumerate(((1.3, 1.0, 0), (1.9, 1.0, 0), (1.3, .8, .1), (1.1, .5, .35), (.7, .3, .65))):
        rng = np.random.default_rng(seed + f // 2)
        c = Canvas(w, h)
        L, W = (h, w) if vertical else (w, h)
        along, across = (c.y, c.x) if vertical else (c.x, c.y)
        path = _jag(rng, 16, W * .2) * (1 if vertical else np.sin(np.linspace(0, math.pi, 17)) ** .4) + W / 2
        strokes = [([(L * i / 16, path[i]) for i in range(17)], 1.0)]
        for _ in range(4 if vertical else 3):
            i = int(rng.integers(2, 13))
            x, y, s, pts = L * i / 16, path[i], rng.choice([-1, 1]), [(L * i / 16, path[i])]
            for _ in range(3):
                x, y = x + L * rng.uniform(.03, .07), y + s * W * rng.uniform(.03, .12)
                pts.append((x, y))
            strokes.append((pts, .45))
        dist = np.full_like(c.x, 1e9)
        for pts, k in strokes:
            for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
                dx, dy = x1 - x0, y1 - y0
                q = np.clip(((along - x0) * dx + (across - y0) * dy) / (dx * dx + dy * dy + 1e-6), 0, 1)
                dist = np.minimum(dist, np.hypot(along - x0 - dx * q, across - y0 - dy * q) / k)
        n = noise(along / 5, across / 5, seed + 9 + f)
        tint(c, dist < 15, np.clip(.32 + dist / 26, 0, 1), halo * .62 * (1 - dist / 15) ** 1.7 * (1 - er * .5))
        tint(c, dist < core * 1.9, np.full_like(dist, .2), np.full_like(dist, 1 - er * .4))
        tint(c, dist < core * (1 if er < .3 else n * 1.6), np.zeros_like(dist), np.full_like(dist, 1.0))
        out.append(c.image())
    return out


def pillar_book(seed):
    """Column of light standing on its lower edge."""
    out = []
    for f, (w, top, er) in enumerate(((.25, .5, 0), (.85, 1, 0), (1, 1, .05), (.8, 1, .25), (.55, 1, .5), (.28, 1, .75))):
        c = Canvas(112, 224)
        u, v = np.abs(c.x - 56) / 54, 1 - c.y / 224
        n = .6 * noise(c.x / 2.2, v * 3 - f * .7, seed) + .4 * noise(c.x / 5, v * 5 - f * .9, seed + 1)
        d = u / (w * (.82 + .18 * (1 - v)))
        a = np.clip(1 - d, 0, 1) ** .8 * np.clip((top - v) / .45, 0, 1) ** .8 * smooth((n - (.05 + .35 * d + .3 * er)) / .3) * (1 - .4 * er)
        tint(c, d < 1, np.clip(d * .95 + .35 * (n - .5) + .15 * v, 0, 1), a)
        tint(c, d < .16, np.zeros_like(d), np.clip((top - v) / .5, 0, 1) * (1 - er))
        out.append(c.image())
    return out


def aura_book(seed):
    """Ribbons and motes climbing round the body (unrolled, seamless); the frames climb, so it can loop."""
    out = []
    for f in range(6):
        c = Canvas(288, 144)
        u, v = c.x / 288, 1 - c.y / 144
        env = np.clip(v / .08, 0, 1) * np.clip((1 - v) / .5, 0, 1) ** 1.2
        for i, (o, sp, w) in enumerate(((0, 1, 9), (.33, 1, 6), (.66, 1, 11))):
            mid = np.mod(o + v * .42 * sp + f / 18, 1)
            d = np.abs(np.mod(u - mid + .5, 1) - .5) * 288 / (w * (1.15 - v))
            tint(c, d < 1, d * .75, (1 - d) ** .8 * env * .95)
        rng = np.random.default_rng(seed)
        for _ in range(20):
            x, y0, s = rng.uniform(8, 280), rng.uniform(0, 1), rng.uniform(1.4, 3.2)
            y = (y0 + f / 6) % 1
            a = math.sin(math.pi * y) ** .7
            q = np.abs(c.x - x) / s + np.abs(v - y) * 144 / (s * 2.6)
            tint(c, q < 1, q * .3, np.full_like(q, a))
        out.append(c.image())
    return out


def bubble_book(seed):
    """Guarding sphere seen from anywhere: a lit rim, a faint honeycomb towards it, one highlight."""
    out = []
    for rad, er in ((.78, .1), (.97, 0), (.94, 0), (.95, .3), (.97, .65)):
        c = Canvas(256, 256)
        R, A = polar(c)
        q = R / rad
        z = np.sqrt(np.clip(1 - q * q, 0, 1))
        px, py = (c.x - 128) / 128 / (.45 + .55 * z), (c.y - 128) / 128 / (.45 + .55 * z)
        s = 5.2
        gx, gy = px * s, py * s
        best = np.full_like(q, 9.0)
        second = np.full_like(q, 9.0)
        for ox in range(-9, 10):
            for oy in range(-10, 11):
                hx, hy = ox * .866 * 1.2, (oy + .5 * (ox % 2)) * 1.2
                if hx * hx + hy * hy > 110:
                    continue
                dd = np.hypot(gx - hx, gy - hy)
                second = np.where(dd < best, best, np.minimum(second, dd))
                best = np.minimum(best, dd)
        rimk = np.clip((q - .45) / .55, 0, 1)
        tint(c, q < 1, np.full_like(q, .62) - .25 * rimk, (.05 + .62 * rimk ** 3.2) * (1 - er))
        tint(c, (q < .99) & (second - best < .07), np.full_like(q, .3), .75 * rimk ** 1.5 * (1 - er))
        tint(c, (q < 1) & (q > .972 - .012 * np.cos(A + 2.2)), np.zeros_like(q), np.full_like(q, 1 - er))
        hl = np.hypot((c.x - 128) / 128 + .42, (c.y - 128) / 128 + .5)
        tint(c, (np.abs(q - .84) < .035 * np.clip(1 - hl / .42, 0, 1)), np.full_like(q, .02), .95 * np.clip(1 - hl / .42, 0, 1) * (1 - er))
        out.append(c.image())
    return out


def burst_book(seed):
    """Round hit for bolts, blunt weapons and spells: a hot core that breaks into tapering rays."""
    out = []
    rng = np.random.default_rng(seed)
    rays = [(2 * math.pi * (i + rng.uniform(-.3, .3)) / 13, rng.uniform(.55, 1), rng.uniform(.7, 1.25)) for i in range(13)]
    for r0, r1, w, core, ring, er in ((0, .42, 1.1, .26, .30, 0), (.06, .78, 1.15, .28, .52, 0), (.30, .95, .9, .16, .72, .2),
                                      (.56, 1, .6, 0, .86, .45), (.76, 1, .4, 0, .94, .7)):
        c = Canvas(208, 208)
        R, A = polar(c)
        n = noise((A + 4) * 6, R * 6, seed)
        if core:
            d = R / (core * 1.9)
            tint(c, d < 1, np.clip(d * .7, 0, 1), (1 - d) ** .8 * .9)
            tint(c, R < core * (.55 + .3 * n), np.zeros_like(R), np.ones_like(R))
        for a, ln, ww in rays:
            da = np.abs(np.mod(A - a + math.pi, 2 * math.pi) - math.pi)
            q = (R - r0) / max(.01, r1 * ln - r0)
            wd = .085 * w * ww * np.where(q < .3, q / .3 * .5 + .5, 1) * np.clip(1 - q, 0, 1)
            m = (q > 0) & (q < 1)
            e = R * da / np.maximum(wd, 1e-4)
            tint(c, m & (e < 1), np.clip(e * .5 + .25 * q + .2 * er, 0, 1), 1 - .75 * er * q)
        e = np.abs(R - ring) / (.03 * (1.2 - er))
        tint(c, e < 1, .25 + .4 * e, (1 - e) * .8 * (1 - er))
        out.append(c.image())
    return out


def flare_book():
    """Four-point glint for blessings, heals and charged casts."""
    out = []
    for s, t, er in ((.45, .0, 0), (.95, .12, 0), (1, .25, .1), (.78, .4, .35), (.45, .5, .6)):
        c = Canvas(160, 160)
        R, A = polar(c)
        X, Y = (c.x - 80) / 80, (c.y - 80) / 80
        g = R / (.62 * s)
        tint(c, g < 1, .35 + .4 * g, (1 - np.minimum(g, 1)) ** 2 * .75 * (1 - er))
        for ln, wd, rot in ((.98 * s, .075, 0), (.98 * s, .075, math.pi / 2), (.42 * s, .05, math.pi / 4), (.42 * s, .05, -math.pi / 4)):
            al, ac = X * math.cos(rot) + Y * math.sin(rot), -X * math.sin(rot) + Y * math.cos(rot)
            q = np.abs(ac) / np.maximum(wd * np.clip(1 - np.abs(al) / ln, 0, 1) ** 2.2, 1e-4)
            tint(c, (q < 1) & (np.abs(al) < ln * .96), q * .28, np.full_like(q, 1 - er * .6))
        e = np.abs(R - t * 1.8) / .02
        if t:
            tint(c, e < 1, np.full_like(e, .25), (1 - e) * .8 * (1 - er))
        out.append(c.image())
    return out


def boom_book(seed):
    """Blast: a flash, a boiling fireball, then torn smoke."""
    out = []
    rng = np.random.default_rng(seed)
    puffs = [(2.4 * i + rng.uniform(-.25, .25), .3 + .5 * (i % 3) / 2 * rng.uniform(.85, 1.1), rng.uniform(.22, .34), rng.uniform(0, .3)) for i in range(21)]
    for f, (grow, heat, er) in enumerate(((.35, 1, 0), (.68, .92, 0), (.86, .68, .05), (.95, .42, .2), (1, .2, .42), (1.02, .05, .62), (1.03, 0, .82))):
        c = Canvas(256, 256)
        R, A = polar(c)
        X, Y = (c.x - 128) / 128, (c.y - 128) / 128
        depth = np.full_like(R, 9.0)
        for a, r, s, late in puffs:
            px, py, s = math.cos(a) * r * grow * .85, math.sin(a) * r * grow * .85 - .05 * f / 6, s * grow
            depth = np.minimum(depth, np.hypot(X - px, Y - py) / s + late * .3)
        depth = np.minimum(depth, R / (.42 * grow))
        n = .6 * noise(X * 7 + 30, Y * 7 + 30 + f * .4, seed) + .4 * noise(X * 17 + 60, Y * 17 + 60 + f * .5, seed + 1)
        dd = depth + .55 * (n - .5)
        a = smooth((1 - dd) / .22) * smooth((n - er * .95 + .1) / .22) * (1 - .35 * er)
        k = np.clip(1 - heat + dd * .62 - .12 + .2 * (n - .5), 0, 1)
        tint(c, dd < 1, k, a * .96)
        if f < 3:
            e = np.abs(R - (.5, .8, .96)[f]) / .025
            tint(c, e < 1, np.full_like(e, .1), (1 - e) * (.9, .7, .4)[f])
        out.append(c.image())
    return out


def puff_book(seed):
    """Low dust thrown outward: soft clods, no light in it."""
    out = []
    rng = np.random.default_rng(seed)
    puffs = [(2 * math.pi * (i + rng.uniform(-.2, .2)) / 16, (1, .82)[i % 2] * rng.uniform(.95, 1.05), rng.uniform(.17, .24)) for i in range(16)]
    for f, (rad, sz, er) in enumerate(((.3, .7, 0), (.52, 1, .05), (.66, 1.15, .2), (.74, 1.25, .4), (.78, 1.3, .6), (.8, 1.3, .8))):
        c = Canvas(192, 192)
        X, Y = (c.x - 96) / 96, (c.y - 96) / 96
        dep = np.full_like(X, 9.0)
        for a, r, s in puffs:
            dep = np.minimum(dep, np.hypot(X - math.cos(a) * r * rad, Y - math.sin(a) * r * rad) / (s * sz))
        n = .6 * noise(X * 6 + 20, Y * 6 + 20, seed) + .4 * noise(X * 14 + 20, Y * 14 + 20, seed + 1)
        dd = dep + .5 * (n - .5)
        tint(c, dd < 1, np.clip(.4 + .5 * dd + .1 * er, 0, 1), smooth((1 - dd) / .5) * smooth((n - er * .9 + .15) / .3) * .72)
        out.append(c.image())
    return out


def beam_book(seed):
    """Stream along the picture (left = source); the frames run forward and loop."""
    out = []
    for f in range(4):
        c = Canvas(256, 64)
        v = np.abs(c.y - 32 - 1.5 * np.sin(c.x / 256 * 4 * math.pi + f * math.pi / 2)) / 30
        n = .6 * noise(np.mod(c.x - f * 64, 256) / 22, c.y / 1.8, seed) + .4 * noise(np.mod(c.x - f * 64, 256) / 9, c.y / 4, seed + 1)
        ends = np.clip(c.x / 10, 0, 1) * np.clip((256 - c.x) / 14, 0, 1)
        tint(c, v < 1, np.clip(v * 1.05 + .4 * (n - .5), 0, 1), np.clip(1 - v, 0, 1) ** .9 * smooth((n - .5 * v) / .35) * ends)
        tint(c, v < .17, np.zeros_like(v), ends)
        out.append(c.image())
    return out


def chain_book():
    """Iron links with a lit edge, flashing once and then loosening."""
    out = []
    for f, er in enumerate((0, 0, .1, .45, .8)):
        c = Canvas(384, 32)
        for i in range(16):
            x0 = 24 * i + 12
            X, Y = c.x - x0, c.y - 16
            if i % 2:
                m = (np.abs(X) < 14) & (np.abs(Y) < 2.6)
                k = np.where(Y < -.5, .22, .62)
            else:
                q = (np.abs(X) / 15) ** 2.6 + (np.abs(Y) / 9) ** 2.6
                q2 = (np.abs(X) / 9.5) ** 2.6 + (np.abs(Y) / 4.4) ** 2.6
                m = (q < 1) & (q2 > 1)
                k = np.where(Y + X * .15 < -2, .2, np.where(Y > 4, .85, .6))
            if f == 0:
                k = np.minimum(k, .12)
            tint(c, m, k, np.full_like(c.x, 1 - er))
        out.append(c.image())
    return out


def lash_book(seed, mirror=False):
    """Whip: a loop runs down the cord and snaps at the tip (left = hand, right = tip)."""
    out = []
    for f, (pos, amp, trail, er) in enumerate(((.45, 34, .2, 0), (.82, 24, .6, 0), (1.0, 3, 1, .05), (1.0, 5, .8, .3), (1.0, 6, .6, .5), (1.0, 7, .4, .7), (1.0, 8, .2, .87))):
        c = Canvas(512, 112)
        u = c.x / 512
        reach = min(1, pos + .1)
        q = np.clip(u / reach, 0, 1)

        def cord(p, am, uu):
            return 56 - am * np.exp(-((uu - p) / .13) ** 2) * np.sin(np.clip((uu - p) / .2 + .5, 0, 1) * math.pi) - am * .25 * np.sin(uu * 5)
        mid = cord(pos, amp, u)
        slope = np.gradient(mid, axis=1) * SS
        w = (4.2 * (1 - .8 * q) + .7) * (1 - .5 * er)
        d = np.abs(c.y - mid) / np.sqrt(1 + slope ** 2) / w
        on = u < reach
        n = noise(c.x / 16, c.y / 2, seed + f)
        if f and trail:                           # ghost of where the cord just was
            for g in range(1, 5):
                gm = cord(pos - .06 * g, amp + 7 * g, u) - 2.2 * g
                gd = np.abs(c.y - gm) / (5.5 - .6 * g)
                tint(c, on & (gd < 1) & (u < reach - .03 * g), np.clip(.45 + .1 * g + .3 * (n - .5), 0, 1), (1 - gd) * (.6 - .1 * g) * trail * (1 - er) * smooth((n - .2) / .3) * np.clip(u / .15, 0, 1))
        tint(c, on & (d < 1.9), np.full_like(d, .45), np.clip(1.9 - d, 0, 1) * (1 - er))
        tint(c, on & (d < 1), np.where(c.y < mid, .05, .3), np.full_like(d, 1 - er) * (n > er * .8))
        if f in (2, 3, 4):                        # the crack, when the held whip is at full reach
            X, Y = c.x - 458, c.y - 56
            R, A = np.hypot(X, Y), np.arctan2(Y, X)
            s = (1, .8, .5)[f - 2]
            star = R / (5 + 46 * s * np.abs(np.cos(A * 2 + .5)) ** 26 + 24 * s * np.abs(np.cos(A * 2 + 1.9)) ** 26)
            tint(c, star < 1, star * .3, np.full_like(star, 1 - er * .8))
            e = np.abs(R - (16, 30, 44)[f - 2]) / 2.2
            tint(c, e < 1, np.full_like(e, .25), (1 - e) * (.9, .7, .4)[f - 2])
        out.append(c.image())
    return [ImageOps.flip(im) for im in out] if mirror else out


def comet_book(seed):
    """Flying spell (right = front): round hot head, flickering tail. Loops."""
    out = []
    for f in range(3):
        c = Canvas(192, 72)
        X, Y = c.x - 156, c.y - 36
        n = .6 * noise((c.x + f * 23) / 15, c.y / 2.2, seed) + .4 * noise((c.x + f * 31) / 6, c.y / 4, seed + 1)
        t = np.clip(-X / 152, 0, 1)
        d = np.abs(Y - 3 * np.sin(c.x / 17 + f * 2.1) * t) / np.maximum(25 * (1 - t) ** 1.15, .3)
        tint(c, (X < 0) & (d < 1), np.clip(d * .62 + t * .55 + .4 * (n - .5), 0, 1), np.clip(1 - d, 0, 1) ** .7 * (1 - t) ** .5 * smooth((n - (.05 + .5 * t)) / .3))
        R = np.hypot(X, Y)
        tint(c, R < 32, .2 + R / 60, np.clip(1 - R / 32, 0, 1) ** 1.2 * .95)
        tint(c, R < 13 + 2 * n, np.where(R < 9, 0, .1), np.ones_like(R))
        out.append(c.image())
    return out


def dart_book(seed):
    """Flying arrow of light (right = tip): needle, feather wake and one turn of wind. Loops."""
    out = []
    for f in range(3):
        c = Canvas(256, 56)
        u, Y = c.x / 256, c.y - 28
        n = noise((c.x + f * 40) / 24, c.y / 1.6, seed)
        w = np.where(u > .86, (1 - u) / .14 * 7, 2 + 2.5 * u)
        d = np.abs(Y) / np.maximum(w, .2)
        tint(c, d < 2.4, np.clip(.2 + d * .2, 0, 1), np.clip(1 - d / 2.4, 0, 1) * u ** 1.2)
        tint(c, d < 1, np.where(d < .5, 0, .1), np.clip(u * 1.6 - .1, 0, 1))
        for s in (-1, 1):
            yy = s * 17 * np.sin(u * 9 + f * 2.1) * (1 - u) ** .5
            e = np.abs(Y - yy) / 2.4
            tint(c, (e < 1) & (u < .9), .3 + .3 * e, (1 - e) * np.clip(u * 1.4, 0, 1) * np.clip((.9 - u) / .3, 0, 1) * (.4 + .6 * n))
        out.append(c.image())
    return out


def rift_book(seed):
    """One deep crack racing forward (right = far end): dark lips, molten bed that cools."""
    rng = np.random.default_rng(seed)
    path = _jag(rng, 32, 16) + 48
    path[0] = 48
    side = [(int(rng.integers(5, 28)), rng.choice([-1, 1]), rng.uniform(16, 34), rng.uniform(.5, 1.1)) for _ in range(9)]
    out = []
    for reach, heat, er in ((.45, 1, 0), (.85, 1, 0), (1, 1, 0), (1, .7, 0), (1, .45, .05), (1, .2, .3), (1, 0, .65)):
        c = Canvas(512, 96)
        segs = [(512 * i / 32, path[i], 512 * (i + 1) / 32, path[i + 1], 1 - (i / 32) ** 3) for i in range(32)]
        for i, s, ln, lean in side:
            x, y = 512 * i / 32, path[i]
            for k in range(3):
                nx, ny = x + ln / 3 * math.cos(lean) * rng.uniform(.8, 1.2), y + s * ln / 3 * math.sin(lean)
                segs.append((x, y, nx, ny, .5 - .15 * k))
                x, y = nx, ny
        dist = np.full_like(c.x, 1e9)
        for x0, y0, x1, y1, w in segs:
            if x0 / 512 > reach:
                continue
            dx, dy = x1 - x0, y1 - y0
            q = np.clip(((c.x - x0) * dx + (c.y - y0) * dy) / (dx * dx + dy * dy), 0, 1)
            dist = np.minimum(dist, np.hypot(c.x - x0 - dx * q, c.y - y0 - dy * q) / max(.12, w))
        on = c.x / 512 < reach
        tint(c, on & (dist < 17), np.full_like(dist, .7), (1 - dist / 17) ** 2 * .75 * heat)
        tint(c, on & (dist < 8.4), np.full_like(dist, .95), np.full_like(dist, 1 - er))
        if heat > .1:
            m = on & (dist < 5.4 * (.55 + .45 * heat))
            c.rgb[m] = np.array(TONES)[np.digitize(dist / 5.4 + (1 - heat) * .6, [.22, .4, .62, .85, 1.2])[m]]
        out.append(c.image())
    return out


def rock_book(seed, ice=False):
    """Facet texture for the 3D shards: three tones by column plus lit edges."""
    c = Canvas(32, 64)
    n = .5 * noise(c.x / 5, c.y / 9, seed) + .5 * noise(c.x / 2.2, c.y / 4, seed + 1)
    k = np.where(c.x < 11, .42, np.where(c.x < 22, .62, .85)) + (.22 if ice else .5) * (n - .5)
    tint(c, c.x > -1, np.clip(k, .31, 1), np.full_like(k, .86 if ice else 1.0))
    e = np.minimum(np.abs(c.x - 11), np.abs(c.x - 22))
    tint(c, (e < (1.1 if ice else .6)) & (n > (.3 if ice else .55)), np.full_like(k, .2), np.full_like(k, 1.01))
    c.a = np.minimum(c.a, 1)
    if ice:
        tint(c, c.y < 7, np.full_like(k, .05), np.full_like(k, 1.0))
    return [c.image()]


# ---------------------------------------------------------------- two masks per frame

def split(im, size=None):
    """(veil, light) greyscale masks of a six-tone picture; both are multiplied by a tint in game."""
    a = np.asarray(im).astype(float)
    lum, al = a[..., 0], a[..., 3] / 255
    light = lum > 140
    mid = light & (lum < 180)                     # the warm band between edge and veil: light thinned over full veil
    va = np.where(light & ~mid, al * .35, al)
    vv = np.where(light, 255, np.select([lum > 100, lum > 60], [255, 176], 104))
    la = np.where(mid, al * .62, np.where(light, al, 0))
    lv = np.where(lum > 225, 255, 238)
    out = []
    for v, x in ((vv, va), (lv, la)):
        img = Image.merge("LA", (Image.fromarray(v.astype(np.uint8)), Image.fromarray((x * 255).round().astype(np.uint8))))
        if size:
            pre = Image.fromarray((v * x).round().astype(np.uint8)).resize(size, Image.BOX)
            ra = np.asarray(img.getchannel("A").resize(size, Image.BOX)).astype(float)
            g = np.where(ra > 0, np.asarray(pre).astype(float) * 255 / np.maximum(ra, 1), np.median(v))
            ra = np.where(ra < 10, 0, ra)
            img = Image.merge("LA", (Image.fromarray(np.clip(g, 0, 255).astype(np.uint8)), Image.fromarray(ra.astype(np.uint8))))
        out.append(img)
    return out


# ---------------------------------------------------------------- geometry

EPS = .03                                         # the light mask floats this far off the veil, on both sides


def plate(axis, a, b, uv=(0, 0, 16, 16), rotation=None):
    """Veil quad plus the light quad just off it. axis y: a/b = (x, z) corners; axis z: (x, y); axis x: (z, y)."""
    out = []
    u0, v0, u1, v1 = uv
    for tex, e in (("#0", 0), ("#1", EPS)):
        if axis == "y":
            fr, to = [a[0], 8 - e, a[1]], [b[0], 8 + e, b[1]]
            faces = {"up": [u0, v0, u1, v1], "down": [u0, v1, u1, v0]}
        elif axis == "z":
            fr, to = [a[0], a[1], 8 - e], [b[0], b[1], 8 + e]
            faces = {"south": [u0, v0, u1, v1], "north": [u1, v0, u0, v1]}
        else:
            fr, to = [8 - e, a[1], a[0]], [8 + e, b[1], b[0]]
            faces = {"east": [u1, v0, u0, v1], "west": [u0, v0, u1, v1]}
        el = {"from": [round(x, 4) for x in fr], "to": [round(x, 4) for x in to], "shade": False, "light_emission": 15,
              "faces": {k: {"uv": [round(x, 4) for x in t], "texture": tex, "tintindex": int(tex[1])} for k, t in faces.items()}}
        if rotation:
            el["rotation"] = rotation
        out.append(el)
    return out


def disc(units=16):
    """Flat on the ground, one block from pivot to edge."""
    return plate("y", (8 - units, 8 - units), (8 + units, 8 + units))


def face(units=8):
    """Upright picture (billboards)."""
    return plate("z", (8 - units, 8 - units), (8 + units, 8 + units))


def fan():
    """Flat, pivot on the middle of the near edge, reaching one block ahead (-Z)."""
    return plate("y", (8 - 12, 8 - 16), (8 + 12, 8))


def column(width, planes, height=24):
    """Upright planes crossing on the pivot's axis, standing on it."""
    out = []
    for i in range(planes):
        out += plate("z", (8 - width / 2, 8), (8 + width / 2, 8 + height), rotation={"origin": [8, 8, 8], "x": 0, "y": 180 * i / planes, "z": 0})
    return out


def shaft(width, start=0.0, end=-16.0, tilt=45):
    """Two planes crossing along the aim. Picture left at ``start``, right at ``end`` (units ahead of the pivot, -Z)."""
    out = []
    lo, hi = 8 + min(start, end), 8 + max(start, end)
    for roll in ((tilt, tilt + 90) if tilt is not None else (0,)):
        for tex, e in (("#0", 0), ("#1", EPS)):
            out.append({"from": [8 - width / 2, 8 - e, lo], "to": [8 + width / 2, 8 + e, hi], "shade": False, "light_emission": 15,
                        "rotation": {"origin": [8, 8, 8], "x": 0, "y": 0, "z": roll},
                        "faces": {"up": {"uv": [0, 0, 16, 16], "rotation": 270, "texture": tex, "tintindex": int(tex[1])},
                                  "down": {"uv": [0, 0, 16, 16], "rotation": 90, "texture": tex, "tintindex": int(tex[1])}}})
    return out


def drum(radius, height, segments=16):
    """Open cylinder standing on the pivot."""
    out = []
    half = radius * math.tan(math.pi / segments)
    for i in range(segments):
        for tex, e in (("#0", 0), ("#1", EPS)):
            uv = [round(16 * i / segments, 4), 0, round(16 * (i + 1) / segments, 4), 16]
            out.append({"from": [round(8 - half, 4), 8, round(8 - radius - e, 4)], "to": [round(8 + half, 4), 8 + height, round(8 - radius + e, 4)],
                        "shade": False, "light_emission": 15,
                        "rotation": {"origin": [8, 8, 8], "x": 0, "y": round(-360 * i / segments, 4), "z": 0},
                        "faces": {"north": {"uv": [uv[2], 0, uv[0], 16], "texture": tex, "tintindex": int(tex[1])},
                                  "south": {"uv": uv, "texture": tex, "tintindex": int(tex[1])}}})
    return out


def shard(seed, ice):
    """Leaning cluster of tapering prisms standing on the pivot; tallest 1.3 blocks."""
    rng = np.random.default_rng(seed)
    out = []
    for i, (w, h, x, z, lean, turn) in enumerate(((7, 21, 0, 0, 6, 12), (5, 14, 5, 2, 24, 50), (4.6, 12, -5, 1, -26, -25), (3.6, 9, 1, 5.5, 14, 80))):
        y, steps = 0.0, 4
        for k in range(steps):
            sw = w * (1, .82, .56, .26)[k]
            sh = h * (.34, .28, .22, .16)[k]
            for tex, e in (("#0", 0), ("#1", EPS)):
                v0, v1 = 16 * (1 - (y + sh) / h), 16 * (1 - y / h)
                el = {"from": [round(8 + x - sw / 2 - e, 3), round(8 + y - (2 if k == 0 else 0), 3), round(8 + z - sw / 2 - e, 3)],
                      "to": [round(8 + x + sw / 2 + e, 3), round(8 + y + sh + e, 3), round(8 + z + sw / 2 + e, 3)],
                      "shade": not ice, "light_emission": 15 if ice else 6,
                      "rotation": {"origin": [8 + x, 8, 8 + z], "x": lean * .4, "y": turn, "z": -lean},
                      "faces": {f: {"uv": [u, round(max(0, v0), 3), u + 5.5, round(min(16, v1), 3)], "texture": tex, "tintindex": int(tex[1])}
                                for f, u in (("north", 0), ("east", 5.5), ("south", 10.5), ("west", 5.5), ("up", 0))}}
                out.append(el)
            y += sh
    return out


def shell(segments=48, flare=42, turn=180, depth=None, mirror=False):
    """Half ring (or full, ``turn=360``) of radius one block around the pivot, its rim level with it, the inside sloping down.

    Items are lit by the axis each quad faces most, so ``flare`` stays below 45: every piece then counts as facing
    up. Steeper, the pieces ahead flip to a horizontal axis and the blade shows steps of light and dark."""
    f, depth = math.radians(flare), depth or 16 * ARC_H / RIM
    y = 8 - 16 * math.sin(f)
    z = 8 - 16 * math.cos(f)
    half = 16 * math.tan(math.radians(turn) / segments / 2) * .96    # between rim and veil, so neighbours neither gap nor overlap visibly
    out = []
    for tex, e in (("#0", 0), ("#1", EPS)):
        for i in range(segments):
            u0, u1 = 16 * i / segments, 16 * (i + 1) / segments
            if mirror:
                u0, u1 = 16 - u0, 16 - u1
            out.append({"from": [round(8 - half, 4), round(y - e, 4), round(z, 4)], "to": [round(8 + half, 4), round(y + e, 4), round(z + depth, 4)],
                        "rotation": {"origin": [8, 8, 8], "x": flare, "y": round(turn / 2 - turn * (i + .5) / segments, 4), "z": 0},
                        "shade": False, "light_emission": 15,
                        "faces": {"up": {"uv": [u0, 0, u1, 16], "texture": tex, "tintindex": int(tex[1])},
                                  "down": {"uv": [u0, 16, u1, 0], "texture": tex, "tintindex": int(tex[1])}}})
    return out


ARC = (576, 108)
SPEC_ARC = (400, 76)                              # a specialization's own sweeps: drawn coarser, so finer texels buy nothing


# effect: (draw, arguments, model elements, texture size or None), or (effect whose frames it shows, model elements). Models reach one block; the plugin scales them.
def effects():
    import basic_fx
    blade, back = shell(), shell(mirror=True)
    fx = {
        "slash_a": (arc_book, ("ember", 11, 138, 44), blade, ARC),
        "slash_b": ("slash_a", back),
        "cleave": (arc_book, ("ember", 83, 164, 62), blade, ARC),
        "slam": (arc_book, ("ember", 47, 172, 54), blade, ARC),
        "nick_a": (arc_book, ("ember", 131, 112, 20), blade, ARC),
        "nick_b": ("nick_a", back),
        "gust_a": (gust_book, (7, 150), blade, ARC),
        "gust_b": ("gust_a", back),
        "spin": (spin_book, (3,), shell(48, 30, 360, 7.5), (576, 72)),
        "wave": (wave_book, (3,), disc(), None),
        "rim": (rim_book, (), disc(), None),
        "cone": (cone_book, (5,), fan(), None),
        "lane": (streak_book, ("ember", 61), shaft(8), (288, 56)),
        "streak": (streak_book, ("ember", 23), shaft(6, tilt=None), (384, 72)),
        "rift": (rift_book, (9,), shaft(5, 0, -16, None), (384, 72)),
        "impact": (impact_book, ("ember", 5), face(), (192, 192)),
        "burst": (burst_book, (5,), face(), None),
        "flare": (flare_book, (), face(), None),
        "boom": (boom_book, (5,), face(), (208, 208)),
        "puff": (puff_book, (5,), face(), None),
        "bubble": (bubble_book, (5,), face(16), None),
        "bolt": (bolt_book, (5, 112, 256, True), column(10, 2), None),
        "pillar": (pillar_book, (5,), column(12, 3), None),
        "aura": (aura_book, (5,), drum(11, 20), None),
        "zap": (bolt_book, (31, 288, 72, False), shaft(5), None),
        "beam": (beam_book, (5,), shaft(5), None),
        "chain": (chain_book, (), shaft(1.6), None),
        "lash_a": (lash_book, (5,), shaft(3.5, 0, -16, 30)[:2], None),
        "lash_b": ("lash_a", shaft(3.5, 0, -16, -30)[:2]),
        "comet": (comet_book, (5,), shaft(6, 12, -4), None),
        "dart": (dart_book, (5,), shaft(3.4, 14, -2), None),
        "rock": (rock_book, (5,), shard(3, False), None),
        "ice": (rock_book, (15, True), shard(9, True), None),
    }
    for kind in ("rune", "bell", "clock", "petal", "hunt", "snare"):
        fx["sigil_" + kind] = (sigil_book, (kind,), disc(), None)
    for name, draw in basic_fx.ARCS.items():
        fx[name + "_a"], fx[name + "_b"] = (draw, (), blade, SPEC_ARC), (name + "_a", back)
    for name, draw in basic_fx.LASHES.items():
        fx[name + "_a"] = (draw, (), shaft(3.5, 0, -16, 30)[:2], (352, 78))
        fx[name + "_b"] = (name + "_a", shaft(3.5, 0, -16, -30)[:2])
    for name, draw in basic_fx.COMETS.items():
        fx[name] = (draw, (), shaft(6, 12, -4), None)
    for name, draw in basic_fx.DARTS.items():
        fx[name] = (draw, (), shaft(3.4, 14, -2), None)
    for name, draw in basic_fx.THRUSTS.items():
        fx[name] = (draw, (), shaft(2.6, 0, -16), None)
    import omen_fx
    import script_fx
    fx.update(omen_fx.effects())
    fx.update(script_fx.effects())
    return fx


def frames_of(draw, args, size):
    return [split(im, size) for im in draw(*args)]


def composite(veil, light, main, pale):
    """What the game shows for these two tints (previews)."""
    out = Image.new("RGBA", veil.size)
    for m, col in ((veil, main), (light, pale)):
        g, a = [np.asarray(x).astype(float) for x in m.split()]
        rgb = (g[..., None] / 255 * np.array(col)).round().astype(np.uint8)
        out.alpha_composite(Image.fromarray(np.dstack([rgb, a.astype(np.uint8)]), "RGBA"))
    return out


def main():
    for d in (TEX, MODELS):
        d.mkdir(parents=True, exist_ok=True)
        for old in d.iterdir():
            old.unlink()
    with ProcessPoolExecutor(4) as pool:
        plan = effects()
        jobs = {n: pool.submit(frames_of, e[0], e[1], e[3]) for n, e in plan.items() if len(e) == 4}
        fx = {n: (jobs[n if len(e) == 4 else e[0]].result(), e[2] if len(e) == 4 else e[1]) for n, e in plan.items()}
        source = {n: n if len(e) == 4 else e[0] for n, e in plan.items()}
    items = ["# GENERATED by tools/pack/art/slash_fx.py - tinted flipbook frames of combat effects (clazz/engine/FxPlayer).", "items:"]
    ident = {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}
    tints = "[{type: custom_model_data, index: 0, default: [0.9, 0.3, 0.3]}, {type: custom_model_data, index: 1, default: [1.0, 0.95, 0.8]}]"
    for name, (frames, elements) in fx.items():
        src = source[name]
        (MODELS / f"{name}.json").write_text(json.dumps({"credit": "RESONA - tools/pack/art/slash_fx.py", "textures": {
            "0": f"resona:item/fx_slash/{src}_0", "1": f"resona:item/fx_slash/{src}_0_l", "particle": f"resona:item/fx_slash/{src}_0"},
            "elements": elements, "display": {"fixed": ident}}, separators=(",", ":")) + "\n")
        seen = {}                                    # the items atlas is nearly full: never store a picture twice
        first = [seen.setdefault((v.tobytes(), l.tobytes()), i) for i, (v, l) in enumerate(frames)]
        for i, (veil, light) in enumerate(frames):
            j = first[i]
            if src == name and i == j:
                veil.save(TEX / f"{name}_{i}.png", optimize=True)
                light.save(TEX / f"{name}_{i}_l.png", optimize=True)
            items.append(f'  fx/slash/{name}_{i}: {{type: model, model: fx_slash/{name}, textures: {{"0": {{png: item/fx_slash/{src}_{j}.png, mask: true}}, '
                         f'"1": {{png: item/fx_slash/{src}_{j}_l.png, mask: true}}}}, tints: {tints}}}')
    ITEMS.write_text("\n".join(items) + "\n")
    looks = [((229, 72, 77), (253, 233, 168)), ((93, 184, 238), (227, 248, 255)), ((242, 196, 109), (255, 253, 242)), ((169, 120, 255), (234, 218, 255))]
    rows, y = [], 0
    for r, (n, (frames, _)) in enumerate(fx.items()):
        rows.append((y, frames, looks[r % 4]))
        y += frames[0][0].height + 6
    W = Image.new("RGB", (7 * 582, y), "#4a6a3c")
    for y, frames, look in rows:
        w = max(frames[0][0].width + 6, 0)
        for i, (v, l) in enumerate(frames):
            im = composite(v, l, *look)
            W.paste(im, (i * w, y), im)
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    W.save(PREVIEW)
    texels = sum(2 * f[0].width * f[0].height for n, (fr, _) in fx.items() if source[n] == n for f in fr)
    print(f"{len(fx)} effects, {sum(len(f) for n, (f, _) in fx.items() if source[n] == n)} drawn frames, {texels / 1e6:.1f} M texels -> {PREVIEW}")


if __name__ == "__main__":
    main()
