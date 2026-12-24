#!/usr/bin/env python3
"""Effect drawings of the tome (sheets, letters, clock hands, a closing book) and the bell staff (a hanging bell).

Same flipbook rules as slash_fx.py: greyscale six-tone pictures, coloured by the plugin."""
from __future__ import annotations

import math

import numpy as np

TAU = 2 * math.pi


def _kit():
    import slash_fx as s
    return s


def _sheet(c, X, Y, w, h, alpha=1.0, curl=0.0, seed=1, char=0.0):
    """One parchment leaf in local coordinates (centre 0/0): lit paper, dark rim, written lines, a dog-ear and a burnt edge."""
    s = _kit()
    Yb = Y - curl * h * ((X / w) ** 2 - .4)
    n = s.noise(X / 5 + 40, Yb / 5 + 40, seed)
    front = w * (1 - char * (.10 + .34 * n))                       # the leading edge is eaten by fire
    m = (X > -w) & (X < front) & (np.abs(Yb) < h) & ~((X + w) + (Yb + h) < w * .45)
    if not m.any():
        return
    rim = np.minimum(np.minimum(X + w, front - X), h - np.abs(Yb))
    line = (np.abs(np.mod(Yb + h, h * .36) - h * .18) < h * .055) & (np.abs(X) < w * (.62 + .16 * np.sin(np.floor((Yb + h) / (h * .36)) * 2.3)))
    k = np.where(rim < 1.5, .02, np.where(line, .72, .12 + .16 * n))
    s.tint(c, m, k, np.full_like(X, alpha))
    if char:
        e = np.abs(X - front) / (w * .12)
        s.tint(c, (np.abs(Yb) < h) & (X > -w) & (e < 1) & (X >= front - 1), .02 + .3 * e, (1 - e) * alpha)


def _turned(c, x, y, a):
    X, Y = c.x - x, c.y - y
    return X * math.cos(a) + Y * math.sin(a), -X * math.sin(a) + Y * math.cos(a)


def page(seed=61):
    """A leaf in flight, its leading edge alight (right = front): slipstream and two loose scraps behind."""
    s = _kit()
    out = []
    for f in range(3):
        c = s.Canvas(192, 72)
        ph = f * TAU / 3
        t = np.clip((150 - c.x) / 146, 0, 1)
        for k, (off, w0) in enumerate(((13, 3.4), (-12, 2.8), (1, 2.2))):
            mid = 36 + off * (.5 + .5 * (1 - t)) + 4 * np.sin(c.x / 17 + ph + k * 2) * t
            q = np.abs(c.y - mid) / np.maximum(w0 * (1 - t) ** .5, .3)
            s.tint(c, (c.x < 132) & (q < 1), .2 + .5 * q, (1 - t) ** .8 * .8 * (1 - q ** 2))
        for i, (x, y, z) in enumerate(((58, 20, 6), (34, 50, 4.5))):
            X, Y = _turned(c, x - 5 * f, y + 3 * math.sin(ph + i), .5 + ph * .5 + i)
            _sheet(c, X, Y, z, z * .75, .8, 0, seed + i)
        X, Y = _turned(c, 142, 36, .10 * math.sin(ph))
        _sheet(c, X, Y, 32, 23, 1.0, .22 * math.sin(ph + .6), seed, .5)
        out.append(c.image())
    return out


def leaves(seed=67):
    """Leaves circling the body (the picture is one full turn round a drum, seamless)."""
    s = _kit()
    out = []
    n = 15
    # small, and mostly below the eyes: the reader has to see past their own pages
    spots = [(i / n, 88 + 42 * math.sin(i * 2.4), .92 + .16 * math.cos(i * 1.7)) for i in range(n)]
    for f in range(6):
        c = s.Canvas(432, 144)
        shift = f / 6 * (2 / n)
        for i, (u, y, z) in enumerate(spots):
            # after a whole loop leaf i stands where leaf i+2 started: height follows the place, not the leaf
            a = f / 6
            y2, z2 = spots[(i + 2) % n][1:]
            yy, zz = y + (y2 - y) * a, z + (z2 - z) * a
            x = (u + shift) % 1 * 432
            for wrap in (-432, 0, 432):
                X = c.x - x - wrap
                t = np.clip(-X / 28, 0, 1)
                for off in (-5, 0, 5):
                    q = np.abs(c.y - yy - off * (1 - .5 * t)) / 1.1
                    s.tint(c, (X < -5) & (X > -28) & (q < 1), .25 + .4 * q, (1 - t) * .7)
                q = np.abs(c.y - yy) / 8
                s.tint(c, (X < -4) & (X > -26) & (q < 1), .72 + .2 * q, (1 - t) * .42 * (1 - q))
                Xr, Yr = _turned(c, x + wrap, yy, .16 * math.sin(i * 2.1 + a * TAU))
                _sheet(c, Xr, Yr, 7 * zz, 9 * zz, .97, 0, seed + i)
        out.append(c.image())
    return out


def _arc(cx, cy, r, a0, a1, n=9):
    return [(cx + r * math.cos(math.radians(a0 + (a1 - a0) * i / n)), cy + r * math.sin(math.radians(a0 + (a1 - a0) * i / n))) for i in range(n + 1)]


# an invented letter: a crescent hung on a leaning stem, an eye inside it, a tail that hooks back, two dots
GLYPH = (_arc(-.06, -.18, .56, 250, 40), [(.20, -.92), (.02, -.2), (-.16, .56)], _arc(-.06, -.18, .20, 200, 520, 11),
         _arc(.12, .52, .30, 170, -20), [(.62, -.44), (.66, -.40)], [(-.62, .62), (-.58, .66)])


def glyph(seed=71):
    """A letter written in the air stroke by stroke; it glows, then snaps. Upright, faces the viewer."""
    s = _kit()
    out = []
    for f, (drawn, w, glow, br) in enumerate(((2, 1.0, .25, 0), (4.4, 1.0, .35, 0), (6, 1.0, .5, 0), (6, 1.7, 1.0, .12), (6, .8, .35, .5))):
        c = s.Canvas(176, 176)
        R, A = s.polar(c)
        H = 88
        s.tint(c, R < .9, np.full_like(R, .8), glow * .5 * np.clip(1 - R / .9, 0, 1) ** 1.3)
        for r, ww in ((.90, 1.1), (.83, .6)):                      # the circle it is set in, open where the pen started
            open_ = np.abs(np.mod(A + .9 + f * .5, TAU) - math.pi) > .35 + br * 1.4
            s.tint(c, (np.abs(R - r) < ww * 1.6 / H) & open_, np.full_like(R, .12), np.full_like(R, .95 - br))
        for i, pts in enumerate(GLYPH):
            part = np.clip(drawn - i, 0, 1) * (len(pts) - 1)
            best, rim = np.full_like(R, 9.0), np.full_like(R, 1e3)   # the stroke is one shape: joints must not show
            for j, (p, q1) in enumerate(zip(pts, pts[1:])):
                g = min(1, part - j)
                if g <= 0:
                    break
                k = .66 * (1 + br * .4) * H
                ax, ay, dx, dy = H + p[0] * k, H + p[1] * k, (q1[0] - p[0]) * k * g, (q1[1] - p[1]) * k * g
                q = np.clip(((c.x - ax) * dx + (c.y - ay) * dy) / (dx * dx + dy * dy + 1e-6), 0, 1)
                d = np.hypot(c.x - ax - q * dx, c.y - ay - q * dy)
                u = (j + q) / (len(pts) - 1)
                # brush: lands thin, swells, leaves as a hair
                wd = w * (6.0 if len(pts) == 2 else 1.2 + 5.2 * np.sin(np.clip(.12 + u * .86, 0, 1) * math.pi) ** .8)
                if br > .3 and (j + i) % 3 == 0:
                    continue
                best, rim = np.minimum(best, d / wd), np.minimum(rim, d - wd)
            s.tint(c, rim < 6, np.full_like(R, .66), np.clip(1 - rim / 6, 0, 1) ** 2 * .6 * (1 - br))
            s.tint(c, best < 1, best * .45, np.full_like(R, 1.01 - br))
        out.append(c.image())
    return out


def hand(seed=73):
    """A clock hand thrown like a javelin (right = point): spade tip, pierced ring, counterweight and a wake of tick marks."""
    s = _kit()
    out = []
    for f in range(3):
        c = s.Canvas(256, 64)
        x, Y = c.x, c.y - 32
        A = np.abs(Y)
        for i in range(5):                                         # minute marks left hanging in the air
            X = x - (96 - 22 * i - 7.3 * f)
            a = np.clip(1 - (i + f / 3) / 5, 0, 1)
            s.tint(c, (np.abs(X) < 1.5) & (A > 9) & (A < 21 - 1.6 * i), np.full_like(x, .2), np.full_like(x, a))
        s.tint(c, (A < 2.6) & (x > 20) & (x < 116), .3 + .15 * A, np.clip((x - 20) / 96, 0, 1))
        q = np.hypot(x - 108, Y)
        s.tint(c, (q < 13) & (q > 6.5), np.where(Y < 0, .05, .4), np.ones_like(x))
        s.tint(c, (x > 120) & (x < 196) & (A < 4.4 - (x - 120) * .022), np.where(Y < -.6, .06, .36), np.ones_like(x))
        q = np.hypot(x - 176, Y)
        s.tint(c, (q < 11) & (q > 5), np.where(Y < 0, .05, .4), np.ones_like(x))
        t = np.clip((x - 192) / 60, 0, 1)
        w = 13 * np.clip(np.sin(t ** .55 * math.pi), 0, 1) ** .8
        s.tint(c, (x > 192) & (x < 252) & (A < w + 6), np.full_like(x, .7), np.clip(1 - (A - w) / 6, 0, 1) ** 2 * .5)
        s.tint(c, (x > 192) & (x < 252) & (A < w), np.where(A > w - 2.2, 0, np.where(Y < 0, .1, .36)), np.ones_like(x))
        out.append(c.image())
    return out


def _bell(c, cx, top, z, tilt, clap, alpha):
    s = _kit()
    X, Y = _turned(c, cx, top, tilt)
    X, Y = X / z, Y / z                                            # bell space: 0 = crown, 100 = lip
    v = np.clip(Y / 100, 0, 1)
    w = 19 + 15 * v ** .7 + 26 * v ** 5.5
    dome = np.sqrt(np.clip(1 - np.clip(1 - Y / 16, 0, 1) ** 2, 0, 1))
    w = np.where(Y < 16, w * dome, w)
    u = X / np.maximum(w, .1)
    body = (Y > 0) & (Y < 100) & (np.abs(u) < 1)
    shade = np.where(u < -.72, .3, np.where(u < -.30, .04, np.where(u < .25, .22, np.where(u < .7, .45, .7))))
    band = ((np.abs(Y - 30) < 1.6) | (np.abs(Y - 76) < 1.6) | (np.abs(Y - 82) < 1.1))
    s.tint(c, body, np.where(band, .02, shade), np.full_like(X, alpha))
    s.tint(c, body & (np.abs(np.abs(u) - 1) < .06), np.full_like(X, .01), np.full_like(X, min(1, alpha * 1.05)))
    star = np.abs(X) / 7 + np.abs(Y - 54) / 13
    s.tint(c, body & (np.abs(star - 1) < .22), np.full_like(X, .03), np.full_like(X, min(1, alpha * 1.05)))
    lip = (Y > 98) & (Y < 105) & (np.abs(X) < 62)
    s.tint(c, lip, np.where(Y < 100.5, 0, .4), np.full_like(X, alpha))
    q = np.hypot(X, Y + 7)
    s.tint(c, (q < 9.5) & (q > 5), np.where(X < 0, .05, .4), np.full_like(X, alpha))
    q = np.hypot(X - clap, Y - 111)
    s.tint(c, (q < 7) & (Y > 103), np.where(X < clap, .03, .4), np.full_like(X, alpha))


def toll(seed=79):
    """A hanging bell that swings and gives off rings of sound. Upright, faces the viewer, loops."""
    s = _kit()
    out = []
    for tilt, clap, rings in ((-.20, 18, (.62,)), (0, 4, (.74,)), (.20, -18, (.62, .88)), (0, -4, (.74, .96))):
        c = s.Canvas(224, 224)
        R, A = s.polar(c)
        s.tint(c, R < .95, np.full_like(R, .82), .34 * np.clip(1 - R / .95, 0, 1))
        for r in rings:                                            # sound leaves to both sides
            side = np.abs(np.cos(A))
            q = np.abs(R - r) / .022
            s.tint(c, (q < 1) & (side > .62), .15 + .4 * q, np.clip((side - .62) / .25, 0, 1) * (1.25 - r))
        _bell(c, 112, 44, 1.22, tilt, clap, 1.0)
        out.append(c.image())
    return out


def folio(seed=83):
    """An open book seen from the front that gathers its light and claps shut."""
    s = _kit()
    out = []
    for wide, lift, glow, shut in ((1.0, .30, .35, 0), (.92, .42, .6, 0), (.58, .66, .8, 0), (0, 0, 1.0, 1), (0, 0, .5, 2)):
        c = s.Canvas(224, 224)
        R, A = s.polar(c)
        X, Y = c.x - 112, c.y - 128
        s.tint(c, R < .95, np.full_like(R, .8), glow * .5 * np.clip(1 - R / .95, 0, 1) ** 1.2)
        W, hh = 84 * wide + 5, 47
        for side in (-1, 1) if not shut else ():
            u = np.clip(X * side / W, 0, 1)
            on = (X * side >= 0) & (X * side < W)
            bow = -lift * 34 * u - 13 * np.sin(u * math.pi) * (1 - lift * .6)
            Yb = Y - bow
            cover = on & (np.abs(Yb - 3) < hh + 6)
            s.tint(c, cover, np.where(np.abs(Yb - 3) > hh + 3.6, .05, .85), np.ones_like(X))
            leaf = (X * side < W - 4 * wide - 1) & on & (np.abs(Yb) < hh)
            ln = (np.abs(np.mod(Yb + hh, 13) - 6.5) < 1.5) & (u > .16) & (u < .84) & (np.abs(Yb) < hh - 6)
            s.tint(c, leaf, np.where(ln, .62, np.where(u < .07, .45, .10 + .14 * u)), np.ones_like(X) * 1.01)
        if shut:
            k = 1 if shut == 1 else .5
            flat = np.ones_like(X) * 1.01
            box = lambda x0, x1, y0, y1: (X > x0) & (X < x1) & (Y > y0) & (Y < y1)
            for g in range(3):                                     # light squeezed out of the pages
                yy = -30 + 30 * g
                s.tint(c, (X > 40) & (X < 40 + 58 * k) & (np.abs(Y - yy) < 4 * (1 - (X - 40) / (58 * k + 1))), .05 + X * 0, flat)
            s.tint(c, box(-42, 46, -54, 58), np.full_like(X, .95), flat)          # back cover
            s.tint(c, box(-38, 43, -50, 54), np.where(np.mod(X + Y, 5) < 1.6, .45, .08), flat)   # page block
            s.tint(c, box(-46, 38, -58, 50), np.where(X < -34, .82, .62 + .1 * (Y + 58) / 108), flat)   # front cover
            edge = box(-29, 33, -53, 45) & ~box(-26, 30, -50, 42)
            gem = np.abs(X - 2) / 15 + np.abs(Y + 4) / 23
            s.tint(c, edge | ((gem > .72) & (gem < 1)) | (gem < .4) | (box(-46, -34, -40, -36) | box(-46, -34, 28, 32)), np.full_like(X, .1), flat)
            r = .62 if shut == 1 else .9
            q = np.abs(R - r) / (.045 * k)
            s.tint(c, q < 1, .1 + .4 * q, (1 - q) * k)
        out.append(c.image())
    return out


def effects():
    s = _kit()
    return {
        "page": (page, (), s.shaft(6, 12, -4, 30)[:2] , None),
        "leaves": (leaves, (), s.drum(11, 20), None),
        "glyph": (glyph, (), s.face(), None),
        "hand": (hand, (), s.shaft(4.4, 14, -3.6), None),
        "toll": (toll, (), s.face(), None),
        "folio": (folio, (), s.face(), None),
    }


if __name__ == "__main__":                                         # preview: python3 script_fx.py out.png
    import sys
    from PIL import Image
    s = _kit()
    looks = [((229, 72, 77), (253, 233, 168)), ((169, 120, 255), (234, 218, 255)), ((242, 196, 109), (255, 253, 242)),
             ((120, 90, 220), (230, 220, 255)), ((242, 196, 109), (255, 253, 242)), ((169, 120, 255), (234, 218, 255))]
    rows = [(n, s.frames_of(e[0], e[1], e[3])) for n, e in effects().items()]
    H = sum(f[0][0].height * 2 + 8 for _, f in rows)
    W = Image.new("RGB", (max(f[0][0].width * 2 * len(f) for _, f in rows), H), "#3c4a3a")
    y = 0
    for (n, fr), look in zip(rows, looks):
        for i, (v, l) in enumerate(fr):
            im = s.composite(v, l, *look)
            im = im.resize((im.width * 2, im.height * 2), 0)
            W.paste(im, (i * im.width, y), im)
        y += fr[0][0].height * 2 + 8
    W.save(sys.argv[1])
