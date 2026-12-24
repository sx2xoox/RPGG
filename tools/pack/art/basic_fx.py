"""Basic-attack drawings of the twelve specializations (registered in slash_fx.effects).

Same canvas, tones and timing as the shared crescents, so reach and judged area do not change with the art. What sets a
specialization apart is form and motion only: a chosen attribute decides the colour.

arcs     crag (breaker), aegis (guardian), scope (sniper), thorn (trapper), plume (hymnist), verdict (judicator),
         links (binder), storm (thunderlash), ribs (bladedancer), petals (rhythmist)
whips    chainlash (binder), voltlash (thunderlash)
flights  prism, dial, chime, lance, needle, barb, razor, sway
daggers  knife (thrown or stuck), stab (thrust): the seeker's twin-dagger skills
"""
from __future__ import annotations

import math

import numpy as np

from slash_fx import ARC_H, ARC_W, RIM, Canvas, noise, smooth, tint

# head, tail, erosion of the seven frames
TIME = ((.42, 0, 0), (.86, 0, .02), (1, .06, .1), (1, .24, .3), (1, .44, .5), (1, .64, .7), (1, .82, .88))
EDGE = 243


class Sweep:
    """One frame of an unrolled crescent: ``u`` runs 0..1 along the sweep, ``d`` texels below the cutting edge."""

    def __init__(self, sweep, f, dip=20):
        self.c = c = Canvas(ARC_W, ARC_H)
        self.f, self.sweep = f, sweep
        self.head, self.tail, self.er = TIME[f]
        self.u = ((c.x / ARC_W - .5) * 180 + sweep / 2) / sweep
        self.r = RIM - c.y
        self.dip = dip
        self.d = EDGE - dip * (1 - np.clip(self.u, 0, 1)) ** 2 - self.r
        self.v = np.clip((self.u - self.tail) / max(1e-3, self.head - self.tail), 0, 1)
        self.on = (self.u > self.tail) & (self.u < self.head) & (self.u > 0) & (self.u < 1)
        self.px = ARC_W * sweep / 180           # texels along the whole sweep

    def x(self, u):
        return ((u - .5) * self.sweep / 180 + .5) * ARC_W

    def y(self, u, d):
        return RIM - (EDGE - self.dip * (1 - min(1, max(0, u))) ** 2) + d

    def local(self, u, d, deg=0.0):
        """Coordinates round a point of the sweep, x along it and y inwards, turned by ``deg``."""
        X, Y = self.c.x - self.x(u), self.c.y - self.y(u, d)
        a = math.radians(deg)
        return X * math.cos(a) + Y * math.sin(a), -X * math.sin(a) + Y * math.cos(a)

    def age(self, u):
        """How long ago the head passed ``u``: < 0 not yet, 0 now, 1 gone."""
        reach = (.42, .86, 1.12, 1.4, 1.7, 2.0, 2.3)[self.f]
        return (reach - u) / 1.45

    def edge(self, w=2.4, k=0.0, fade=1.0):
        t = np.abs(self.d - 1) / np.maximum(w * self.v ** 1.1 * (1 - self.v ** 16) + .3, .1)
        tint(self.c, self.on & (t < 1), k + .1 * t, (.25 + .75 * self.v) * (1 - .8 * self.er) * fade)

    def veil(self, depth, seed, power=1.0, lo=.35, fine=1.5):
        n = .6 * noise(self.u * self.sweep / 26, self.r / fine, seed) + .4 * noise(self.u * self.sweep / 13, self.r / 4, seed + 5)
        q = self.d / np.maximum(depth * self.v ** .8 * (1 - self.v ** 8) ** .6, .3)
        a = np.clip(1 - q, 0, 1) ** .8 * (.35 + .65 * self.v) * smooth((n - (.14 + .32 * q + .45 * self.er)) / .24) * power
        tint(self.c, self.on & (q >= 0) & (q < 1), np.clip(lo + q * .6 + .4 * (n - .5) + .2 * self.er, 0, 1), a)

    def image(self):
        return self.c.image()


def _fade(age):
    """Opacity of something the head has laid down."""
    return 0 if age < 0 else min(1, .55 + age * 4) * max(0, 1 - max(0, age - .22) / .68) ** 1.2


def crag(seed=3):
    """Broken stone edge: the blade is a run of angular slabs that split along their cracks and tumble inwards."""
    rng = np.random.default_rng(seed)
    slabs, u = [], .02
    while u < .97:
        w = rng.uniform(.05, .095) * (.6 + .6 * u)
        slabs.append((u + w / 2, w, rng.uniform(46, 78) * (.4 + .75 * u), rng.uniform(-.35, .35), rng.uniform(-14, 14), rng.uniform(.6, 1.5)))
        u += w * .84
    chips = [(rng.uniform(.15, 1), rng.uniform(20, 80), rng.uniform(4, 10), rng.uniform(0, 180), rng.uniform(.5, 1.6)) for _ in range(26)]
    out = []
    for f in range(7):
        s = Sweep(158, f)
        s.veil(96, seed, .95, .5, 3)
        for cu, w, h, skew, turn, slip in slabs:
            g = s.age(cu)
            al = _fade(g)
            if al <= 0:
                continue
            fall = max(0, g - .12)
            X, Y = s.local(cu, h / 2 + 46 * fall * slip, turn * (.25 + 2.6 * fall))
            hw = w * s.px / 2 * (1 - .35 * fall)
            hh = h / 2 * (1 - .3 * fall)
            q = np.maximum(np.abs(X + skew * Y * .7) / hw, np.maximum(-Y / hh, (Y + np.abs(X + 6 * skew) * .9) / hh))
            m = q < 1
            t = (Y + hh) / (2 * hh)
            lit = np.where(X * .7 - Y * .3 > hw * .12, .16, 0)
            tint(s.c, m, np.clip(.24 + .62 * t + lit, 0, 1), np.full_like(X, al))
            tint(s.c, m & (Y < -hh + 4.2 * (1 - .6 * fall)), np.full_like(X, .02), np.full_like(X, min(1.0, al * 1.02)))
            s.c.a[m & (q > .93) & (Y > -hh + 4)] *= .25           # the crack between two slabs
        for cu, dd, z, turn, sp in chips:
            g = s.age(cu)
            al = _fade(g * .9)
            if al <= 0:
                continue
            X, Y = s.local(cu + .05 * g * sp, dd + 70 * g * sp, turn + 220 * g * sp)
            tint(s.c, np.abs(X) + np.abs(Y) * 1.5 + np.abs(X + Y) * .4 < z, np.where(X > Y, .12, .55), np.full_like(X, al))
        out.append(s.image())
    return out


def aegis(seed=5):
    """Shield wall: two ruled rims with a row of plates between them that light up one after the other."""
    out = []
    n = 7
    for f in range(7):
        s = Sweep(140, f, 6)
        s.veil(92, seed, .6, .55, 3)
        X = s.u * n
        cell = np.floor(X)
        x = np.abs(X - cell - .5) * 2
        for i in range(n):
            g = s.age((i + .5) / n)
            al = _fade(g)
            if al <= 0:
                continue
            grow = min(1, .55 + g * 3.2)
            top, bot = 5, 5 + 86 * grow
            # heater shield: straight top, sides that run to a point
            y = (s.d - top) / (bot - top)
            side = np.where(y < .45, .94, .94 * np.sqrt(np.clip((1 - y) / .55, 0, 1)))
            m = (cell == i) & (y > 0) & (y < 1) & (x < side)
            rim = (cell == i) & m & ((x > side - .075) | (y < .045) | ((x > side - .17) & (x < side - .13)))
            tint(s.c, m, np.clip(.36 + .38 * y + (.12 if g > .25 else 0), 0, 1), al * (.72 - .35 * np.clip(y, 0, 1)))
            tint(s.c, m & (np.abs(X - cell - .5) < .016 + .05 * np.clip(1 - np.abs(y - .4) / .32, 0, 1)) & (y > .1) & (y < .74), np.full_like(x, .14), np.full_like(x, al * .9))
            tint(s.c, rim, np.full_like(x, .03 if g < .22 else .2), np.full_like(x, min(1, al * 1.05)))
        s.edge(3.4)
        q = np.abs(s.d + 7) / 1.3
        tint(s.c, s.on & (q < 1), np.full_like(q, .2), .8 * s.v * (1 - s.er))
        out.append(s.image())
    return out


def scope(seed=7):
    """One hair-thin line with range marks; a sighted point runs ahead and lingers at the end."""
    out = []
    for f in range(7):
        s = Sweep(128, f, 10)
        s.veil(40, seed, .95, .34)
        s.edge(2.1)
        for i in range(17):
            u = .04 + .92 * i / 16
            al = _fade(s.age(u))
            if al <= 0:
                continue
            X, Y = s.local(u, 0)
            ln = 21 if i % 4 == 0 else 10
            tint(s.c, (np.abs(X) < (1.3 if i % 4 == 0 else .9)) & (Y > 5) & (Y < 5 + ln), np.full_like(X, .12), np.full_like(X, al * .9))
        X, Y = s.local(min(.955, s.head), 16)
        R = np.hypot(X, Y)
        k = (1, 1, 1, .85, .6, .35, .15)[f]
        z = (17, 19, 22, 19, 17, 16, 15)[f]
        tint(s.c, np.abs(R - z) < 1.5, np.full_like(R, .05), np.full_like(R, k))
        tint(s.c, np.abs(R - z * .5) < .8, np.full_like(R, .25), np.full_like(R, k * .8))
        cross = ((np.abs(X) < 1.1) | (np.abs(Y) < 1.1)) & (R > z * .62) & (R < z * 1.5)
        tint(s.c, cross, np.full_like(R, .05), np.full_like(R, k))
        tint(s.c, R < 3, np.zeros_like(R), np.full_like(R, k))
        out.append(s.image())
    return out


def thorn(seed=9):
    """Barbed vine: hooked thorns along the edge, drops that tear off and run down."""
    rng = np.random.default_rng(seed)
    barbs = [(.05 + .92 * i / 15 + rng.uniform(-.012, .012), rng.uniform(38, 60) * (.5 + .6 * i / 15)) for i in range(16)]
    drops = [(rng.uniform(.12, 1), rng.uniform(14, 34), rng.uniform(2.2, 4.6), rng.uniform(.6, 1.4)) for _ in range(20)]
    out = []
    for f in range(7):
        s = Sweep(132, f, 14)
        s.veil(56, seed, .85, .45, 2.4)
        wob = 3.2 * np.sin(s.u * 34)
        q = np.abs(s.d - 3 - wob) / np.maximum(4.2 * s.v ** .7, .4)
        tint(s.c, s.on & (q < 1), .16 + .34 * q, np.full_like(q, 1 - s.er * .85))
        q = np.abs(s.d - 3 + wob) / np.maximum(2.6 * s.v ** .7, .4)
        tint(s.c, s.on & (q < 1), .4 + .3 * q, np.full_like(q, .95 - s.er * .85))
        for u, h in barbs:
            al = _fade(s.age(u))
            if al <= 0:
                continue
            X, Y = s.local(u, 2)
            t = np.clip(Y / h, 0, 1)
            mid = -h * .62 * t ** 2                            # the hook trails behind the sweep
            w = 8.5 * (1 - t) ** .8
            m = (Y > 0) & (Y < h) & (np.abs(X - mid) < w)
            tint(s.c, m, np.where(X - mid > w * .15, .04, .5) + .12 * t, np.full_like(X, al))
        for u, dd, z, sp in drops:
            g = s.age(u)
            al = _fade(g * .85)
            if al <= 0:
                continue
            X, Y = s.local(u, dd + 78 * g * g * sp + 10 * g)
            w = z * np.clip(1 + Y / (z * 2.6), 0, 1)
            tint(s.c, (Y > -z * 2.6) & (np.where(Y > 0, np.hypot(X, Y), np.abs(X)) < np.where(Y > 0, z, w)), np.where(X < -z * .1, .05, .42), np.full_like(X, al))
        out.append(s.image())
    return out


def _feather(s, u, d, deg, ln, w, al, k=0.0):
    X, Y = s.local(u, d, deg)
    t = Y / ln
    m = (t > 0) & (t < 1)
    bend = 5 * np.sin(np.clip(t, 0, 1) * 2.2)
    x = X - bend
    wd = w * np.clip(t * 5, 0, 1) ** .6 * np.clip((1 - t) / .4, 0, 1) ** .55
    barb = np.sin((Y + np.abs(x) * 1.2) * 1.15)
    tint(s.c, m & (np.abs(x) < wd), np.clip(k + .1 + .5 * np.abs(x) / np.maximum(wd, .1) + .18 * (barb > .2) + .15 * t, 0, 1), np.full_like(X, al * .95))
    tint(s.c, m & (np.abs(x) < 1.0), np.full_like(X, .0), np.full_like(X, min(1, al * 1.03)))


def plume(seed=11):
    """A wing beat: overlapping feathers unfold behind the head and drift off one by one."""
    out = []
    n = 24
    for f in range(7):
        s = Sweep(150, f, 16)
        s.veil(70, seed, .6, .5)
        for i in range(n):
            u = .03 + .95 * i / (n - 1)
            g = s.age(u)
            al = _fade(g)
            if al <= 0:
                continue
            late = max(0, g - .2)
            swing = 66 - 24 * min(1, g * 2.4) + (16 if i % 2 else -14) * late * 2
            _feather(s, u, 1 + late * (34 if i % 2 else 16), swing, (54 + 62 * u) * (1 if i % 2 else .7) * min(1, .6 + g * 2), 9 + 4 * u, al * (.95 if i % 2 else 1), .12 if i % 2 else .0)
        s.edge(2.0)
        out.append(s.image())
    return out


def verdict(seed=13):
    """Judgement: straight shafts of light drop from a heavy ruled edge, long and short in turn."""
    out = []
    n = 21
    for f in range(7):
        s = Sweep(150, f, 4)
        s.veil(64, seed, .75, .5)
        for i in range(n):
            u = .025 + .95 * i / (n - 1)
            g = s.age(u)
            al = _fade(g)
            if al <= 0:
                continue
            big = i % 4 == 2
            h = (112 if big else 66 if i % 2 == 0 else 40) * min(1, .3 + g * 4.5)
            w = (7.5 if big else 3.6) * (1 - .55 * max(0, g - .2))
            X, Y = s.local(u, 4)
            t = Y / h
            taper = w * np.clip((1 - t) / .3, 0, 1) ** .8
            m = (t > 0) & (t < 1) & (np.abs(X) < taper)
            tint(s.c, m, np.clip(.12 + .5 * np.abs(X) / np.maximum(taper, .1) + .3 * t, 0, 1), al * (1 - .55 * np.clip(t, 0, 1)))
            tint(s.c, m & (np.abs(X) < taper * .3), np.full_like(X, .0), al * (1 - .35 * np.clip(t, 0, 1)))
            if big:                                          # cross guard: the shaft reads as a sword
                tint(s.c, (np.abs(Y - 15) < 2.0) & (np.abs(X) < 14 * min(1, .3 + g * 4)), np.full_like(X, .04), np.full_like(X, al))
        s.edge(4.4)
        q = np.abs(s.d - 9) / 1.0
        tint(s.c, s.on & (q < 1), np.full_like(q, .15), np.full_like(q, .9 * (1 - s.er)))
        out.append(s.image())
    return out


def _links(s, d0, size, al0, phase, u0=0.0, k0=0.0):
    """A run of chain links parallel to the edge, ``d0`` texels inside it."""
    step = size * 1.72
    n = int(s.px / step)
    for i in range(n):
        u = (i + .5 + phase) / n
        if not u0 < u < 1:
            continue
        g = s.age(u)
        al = _fade(g) * al0
        if al <= 0:
            continue
        late = max(0, g - .28)
        X, Y = s.local(u, d0 + 30 * late * (1 if i % 3 else 1.8), (i * 47 % 50 - 25) * late * 2)
        if i % 2:
            m = (np.abs(X) < size * 1.05) & (np.abs(Y) < size * .2)
            k = np.where(Y < 0, .08, .5)
        else:
            q = (np.abs(X) / (size * 1.16)) ** 2.6 + (np.abs(Y) / (size * .68)) ** 2.6
            q2 = (np.abs(X) / (size * .72)) ** 2.6 + (np.abs(Y) / (size * .3)) ** 2.6
            m = (q < 1) & (q2 > 1)
            k = np.where(Y < -size * .34, .03, np.where(Y > size * .3, .72, .4))
        tint(s.c, m, np.clip(k + k0 + (0 if g < .2 else .1), 0, 1), np.full_like(X, al))


def links(seed=15):
    """Two chains drawn round on parallel arcs, the inner one late; the links come loose at the end."""
    out = []
    for f in range(7):
        s = Sweep(146, f, 12)
        s.veil(84, seed, .85, .45)
        _links(s, 58, 11, .85, .3, .16, .2)
        _links(s, 19, 18, 1, 0)
        s.edge(1.7)
        out.append(s.image())
    return out


def storm(seed=17):
    """The edge itself is lightning: a jagged main stroke with forks that strike inwards, redrawn every frame pair."""
    out = []
    for f in range(7):
        rng = np.random.default_rng(seed + f // 2)
        s = Sweep(150, f, 14)
        s.veil(90, seed, .9, .5)
        n = 40
        kick = _zig(rng, n, 13)
        pts = [(s.x(i / n), s.y(i / n, 13 + kick[i])) for i in range(n + 1)]
        lo, hi = max(0, int(s.tail * n)), min(n, int(s.head * n))
        strokes = [(pts[lo:hi + 1], .45, 1.25)]
        second = _zig(rng, n, 9)
        strokes.append(([(s.x(i / n), s.y(i / n, 30 + second[i])) for i in range(lo, hi + 1)], .2, .55))
        for i in range(lo + 2, hi, 3):
            x, y = pts[i]
            fork, k = [(x, y)], .35 + .75 * i / n
            for j in range(int(rng.integers(4, 8))):
                x, y = x - rng.choice([-7, 3, 12, 19]) * k, y + rng.uniform(9, 19) * k
                fork.append((x, y))
                if j == 2:
                    strokes.append(([(x, y), (x + 10 * k, y + 9 * k), (x + 6 * k, y + 20 * k)], .4, .1))
            strokes.append((fork, .8 * k + .15, .12))
        dist, core = _bolts(s.c, strokes)
        _glow(s.c, dist, core, (2.3, 2.6, 2.2, 1.8, 1.5, 1.1, .8)[f], (1, 1, .95, .8, .6, .42, .22)[f])
        out.append(s.image())
    return out


def ribs(seed=19):
    """Fan ribs: a row of slim leaf blades opens behind the head, each its own clean cut."""
    out = []
    n = 13
    for f in range(7):
        s = Sweep(150, f, 14)
        for i in range(n):
            u = .05 + .93 * i / (n - 1)
            g = s.age(u)
            al = _fade(g)
            if al <= 0:
                continue
            lean = 74 - 26 * min(1, g * 2) - 30 * max(0, g - .25)
            ln = (78 + 58 * u) * min(1, .5 + 2.6 * g)
            X, Y = s.local(u, 0, lean)
            t = Y / ln
            w = 11 * np.sin(np.clip(t, 0, 1) * math.pi) ** .75 * np.clip(1.25 - t, 0, 1) * (1 - .6 * max(0, g - .2))
            x = X + 9 * np.clip(t, 0, 1) ** 2
            m = (t > 0) & (t < 1)
            tint(s.c, m & (x > -w) & (x < w), np.clip(.3 + .4 * (x + w) / (2 * w + .1) + .2 * t, 0, 1), np.full_like(X, al * .85))
            tint(s.c, m & (np.abs(x + w) < 1.7), np.full_like(X, .02), np.full_like(X, min(1, al * 1.03)))
        s.edge(1.9)
        out.append(s.image())
    return out


def petals(seed=21):
    """A ribbon in time: one waving band with a hairline of its own, petals thrown off every beat."""
    rng = np.random.default_rng(seed)
    leaves = [(.06 + .92 * i / 21 + rng.uniform(-.015, .015), rng.uniform(8, 88), rng.uniform(10, 16), rng.uniform(0, 360), rng.uniform(.5, 1.4)) for i in range(22)]
    out = []
    for f in range(7):
        s = Sweep(150, f, 16)
        s.veil(86, seed, .6, .55)
        ph = s.u * 6 * math.pi - f * .55
        for amp, base, wd, k0, a0 in ((15, 24, 19, .22, .9), (20, 56, 11, .42, .75)):
            mid = base + amp * np.sin(ph + base * .08)
            w = wd * s.v ** .6 * (1 - s.v ** 10) * (.45 + .55 * np.abs(np.cos(ph + base * .08))) * (1 - .5 * s.er)
            q = np.abs(s.d - mid) / np.maximum(w, .3)
            n = noise(s.u * 30, s.r / 2.2, seed)
            tint(s.c, s.on & (q < 1), np.clip(k0 + .4 * q + .2 * (n - .5), 0, 1), a0 * (1 - s.er) * smooth((n + .5 - s.er) / .3) * (1 - q) ** .3)
            q = np.abs(s.d - mid + w) / 1.1
            tint(s.c, s.on & (q < 1), np.full_like(q, .03), np.full_like(q, 1 - s.er))
        for u, dd, z, turn, sp in leaves:
            g = s.age(u)
            al = _fade(g * .8)
            if al <= 0:
                continue
            X, Y = s.local(u + .03 * g * sp, dd + 26 * g * sp, turn + 170 * g * sp)
            t = (Y + z) / (2 * z)
            w = z * .62 * np.sin(np.clip(t, 0, 1) ** .7 * math.pi) ** .7
            notch = np.abs(X) < (t - .82) * z * .9
            m = (t > 0) & (t < 1) & (np.abs(X) < w) & ~notch
            tint(s.c, m, np.where(X < 0, .08, .34) + .15 * (1 - t), np.full_like(X, al))
        s.edge(1.7)
        out.append(s.image())
    return out


# ---------------------------------------------------------------- whips (left = hand, right = tip)

def _zig(rng, n, amp):
    """Angular path: every point kicks to the other side, some much further than others."""
    out, side = [0.0], 1
    for _ in range(n - 1):
        out.append(side * amp * rng.choice([.25, .45, .7, 1.0]))
        side = -side if rng.random() < .8 else side
    return np.array(out + [0.0])


def _bolts(c, strokes):
    """Distance to a set of (points, start width, end width) strokes, in units of their local width."""
    dist, core = np.full_like(c.x, 1e9), np.full_like(c.x, 1e9)
    for line, w0, w1 in strokes:
        n = len(line) - 1
        for i, ((x0, y0), (x1, y1)) in enumerate(zip(line, line[1:])):
            dx, dy = x1 - x0, y1 - y0
            q = np.clip(((c.x - x0) * dx + (c.y - y0) * dy) / (dx * dx + dy * dy + 1e-6), 0, 1)
            e = np.hypot(c.x - x0 - dx * q, c.y - y0 - dy * q)
            w = w0 + (w1 - w0) * (i + q) / n
            dist = np.minimum(dist, e + 5 * (1 - w))
            core = np.minimum(core, e / np.maximum(w, .15))
    return dist, core


def _glow(c, dist, core, w, al, halo=15):
    tint(c, dist < halo, np.clip(.36 + dist / (halo * 1.7), 0, 1), .62 * al * np.clip(1 - np.maximum(dist, 0) / halo, 0, 1) ** 1.8)
    tint(c, core < w * 1.8, np.full_like(dist, .2), np.full_like(dist, al * .9))
    tint(c, core < w, np.zeros_like(dist), np.full_like(dist, min(1, al * 1.03)))


LASH = ((.45, 30, 0), (.82, 22, 0), (1.0, 3, .05), (1.0, 5, .3), (1.0, 6, .5), (1.0, 7, .7), (1.0, 8, .87))


def _cord(p, am, uu):
    return 56 - am * np.exp(-((uu - p) / .13) ** 2) * np.sin(np.clip((uu - p) / .2 + .5, 0, 1) * math.pi) - am * .25 * np.sin(uu * 5)


def chainlash(seed=23):
    """The whip as a chain with a hooked spike; a claw closes where it lands."""
    out = []
    for f, (pos, amp, er) in enumerate(LASH):
        c = Canvas(512, 112)
        reach = min(1, pos + .1)
        n = 19
        for i in range(n):
            u = (i + .5) / n
            if u > min(reach, .9):
                break
            size = 14 * (1 - .25 * u)
            y0 = _cord(pos, amp, u)
            a = math.atan2(_cord(pos, amp, u + .01) - _cord(pos, amp, u - .01), .02 * 512)
            drop = er * er * (10 + 9 * (i % 3))
            X0, Y0 = c.x - u * 512, c.y - y0 - drop
            X, Y = X0 * math.cos(a) + Y0 * math.sin(a), -X0 * math.sin(a) + Y0 * math.cos(a)
            if i % 2:
                m, k = (np.abs(X) < size * 1.25) & (np.abs(Y) < size * .2), np.where(Y < 0, .1, .55)
            else:
                m = ((np.abs(X) / (size * 1.32)) ** 2.6 + (np.abs(Y) / (size * .66)) ** 2.6 < 1) & ((np.abs(X) / (size * .85)) ** 2.6 + (np.abs(Y) / (size * .28)) ** 2.6 > 1)
                k = np.where(Y < -size * .32, .03, np.where(Y > size * .3, .75, .42))
            tint(c, m, k, np.full_like(X, (1 - er) ** .8))
        tip = min(reach, .985) * 512 - 26
        X, Y = c.x - tip, c.y - _cord(pos, amp, tip / 512)
        q = np.abs(Y) / np.maximum(9 * np.clip(1 - np.abs(X) / 27, 0, 1), .1)
        tint(c, q < 1, np.where(Y < 0, .02, .4), np.full_like(X, (1 - er) ** .7))
        if 2 <= f <= 5:                                      # three claws snap shut round the target
            k = (f - 2) / 3
            for i in range(3):
                a0 = 2 * math.pi * i / 3 + .5 + k * .9
                R, A = np.hypot(X, Y), np.mod(np.arctan2(Y, X) - a0, 2 * math.pi)
                rad = 44 - 17 * k
                t = A / 1.75
                w = 6 * np.sin(np.clip(t, 0, 1) * math.pi) ** .6 * (1 - .4 * k)
                m = (t < 1) & (np.abs(R - rad * (1 - .28 * t)) < w)
                tint(c, m, np.where(R > rad * (1 - .28 * t), .04, .38), np.full_like(R, 1 - k * .75))
        out.append(c.image())
    return out


def voltlash(seed=25):
    """The whip as a bolt: a jagged cord that jumps about, forks along it and a branching discharge at the tip."""
    out = []
    for f, (pos, amp, er) in enumerate(LASH):
        rng = np.random.default_rng(seed + f)
        c = Canvas(512, 112)
        reach = min(1, pos + .1) * 505
        n = 30
        path = _zig(rng, n, 13)
        pts = [(505 * i / n, float(_cord(pos, amp * .7, i / n)) + path[i]) for i in range(n + 1) if 505 * i / n <= reach]
        strokes = [(pts, 1.3, .8)]
        for i in range(3, len(pts) - 2, 3):
            x, y = pts[i]
            sgn, fork = rng.choice([-1, 1]), [(x, y)]
            for _ in range(4):
                x, y = x + rng.choice([2, 9, 16]), y + sgn * rng.uniform(4, 11)
                fork.append((x, y))
            strokes.append((fork, .7, .12))
        if f >= 2:
            for i in range(10):
                a0 = 2 * math.pi * i / 10 + rng.uniform(-.25, .25)
                x, y, ray = 456, 56, [(456, 56)]
                for j in range(5):
                    a = a0 + (.75 if j % 2 else -.75) * rng.uniform(.5, 1.2)
                    ln = rng.uniform(8, 15) * (1 - .3 * er)
                    x, y = x + ln * math.cos(a), y + ln * math.sin(a)
                    ray.append((x, y))
                strokes.append((ray, 1.0, .1))
        dist, core = _bolts(c, strokes)
        _glow(c, dist, core, 2.3 * (1 - .55 * er), (1 - er) ** .7, 12)
        out.append(c.image())
    return out


# ---------------------------------------------------------------- flights (right = front, loop of three)

def _head(c, x, r, k=1.0):
    R = np.hypot(c.x - x, c.y - c.h / 2)
    tint(c, R < r * 2.4, .22 + R / (r * 5), np.clip(1 - R / (r * 2.4), 0, 1) ** 1.2 * .9 * k)
    tint(c, R < r, np.where(R < r * .7, 0, .1), np.full_like(R, k))


def prism(seed=31):
    """Three strands braid behind a faceted core."""
    out = []
    for f in range(3):
        c = Canvas(192, 72)
        t = np.clip((150 - c.x) / 146, 0, 1)
        for i in range(3):
            ph = c.x / 15 + 2 * math.pi * i / 3 + f * 2 * math.pi / 3
            z = np.cos(ph)
            q = np.abs(c.y - 36 - 19 * np.sin(ph) * np.clip(t * 3, 0, 1) * (1 - .45 * t)) / np.maximum((5 + 1.6 * z) * (1 - t) ** .7, .3)
            tint(c, (c.x < 152) & (q < 1), np.clip(.16 + .4 * q + .2 * (z < 0) + .2 * t, 0, 1), (1 - t) ** .5 * (1 - q ** 3) * np.where(z > 0, .97, .75))
        X, Y = np.abs(c.x - 160), np.abs(c.y - 36)
        q = X / 25 + Y / 19
        tint(c, q < 1.5, .3 + .2 * q, np.clip(1.5 - q, 0, 1) * .7)
        tint(c, q < 1, np.where(c.y < 36, np.where(c.x < 160, .1, .0), np.where(c.x < 160, .5, .24)), np.ones_like(q))
        out.append(c.image())
    return out


def dial(seed=33):
    """Clock hand flying through its own echoes: rings that lag behind, each fainter and smaller."""
    out = []
    for f in range(3):
        c = Canvas(192, 72)
        for i in range(5):
            x = 146 - 27 * i - 9 * f
            g = (146 - x) / 140
            if x < 8:
                continue
            q = np.hypot((c.x - x) / .42, c.y - 36)
            rad = 31 * (1 - .5 * g)
            tint(c, np.abs(q - rad) < 2.6 * (1 - .5 * g), np.full_like(q, .08 + .4 * g), np.full_like(q, (1 - g) ** .8))
            for k in range(8):
                a = math.pi * k / 4
                tx, ty = x + .42 * rad * .8 * math.cos(a), 36 + rad * .8 * math.sin(a)
                tint(c, np.hypot(c.x - tx, c.y - ty) < 1.5, np.full_like(q, .15), np.full_like(q, (1 - g) * .9))
        t = (c.x - 30) / 156
        w = np.where(t > .82, (1 - t) / .18 * 8, 1.4 + 1.8 * np.clip(t, 0, 1))
        q = np.abs(c.y - 36) / np.maximum(w, .2)
        tint(c, (t > 0) & (t < 1) & (q < 1), np.where(q < .5, 0, .14), np.clip(t * 2.2, 0, 1))
        out.append(c.image())
    return out


def chime(seed=35):
    """A small light between two beating wings."""
    out = []
    for f in range(3):
        c = Canvas(192, 72)
        beat = (1, .62, .8)[f]
        for sgn in (-1, 1):
            Y = (c.y - 36) * sgn
            for i in range(6):
                a = math.radians((13 + 3.4 * i) * beat)
                ln = 104 - 12 * i
                X0, Y0 = 156 - c.x, Y - 3
                al, ac = X0 * math.cos(a) + Y0 * math.sin(a), -X0 * math.sin(a) + Y0 * math.cos(a)
                q = al / ln
                bend = 6 * np.clip(q, 0, 1) ** 2
                w = 4.6 * np.clip(q * 5, 0, 1) ** .6 * np.clip((1 - q) / .4, 0, 1) ** .6
                x = ac + bend
                m = (q > 0) & (q < 1) & (np.abs(x) < w)
                tint(c, m, np.clip(.12 + .06 * i + .35 * np.abs(x) / np.maximum(w, .1), 0, 1), (1 - .5 * np.clip(q, 0, 1)) * np.full_like(q, .95))
                tint(c, m & (np.abs(x) < .8), np.zeros_like(q), 1.0 - .4 * np.clip(q, 0, 1))
        _head(c, 160, 11)
        out.append(c.image())
    return out


def lance(seed=37):
    """A sword of light, point first."""
    out = []
    for f in range(3):
        c = Canvas(192, 72)
        Y = np.abs(c.y - 36)
        n = noise((c.x + f * 30) / 18, c.y / 1.8, seed)
        w = np.where(c.x > 150, (188 - c.x) / 38 * 8.5, 8.5)
        tint(c, (c.x > 62) & (c.x < 188) & (Y < w + 7), .35 + Y / 40, np.clip(1 - (Y - w) / 7, 0, 1) * .5)
        tint(c, (c.x > 62) & (c.x < 188) & (Y < w), np.where(c.y < 36, .04, .3), np.ones_like(w))
        tint(c, (c.x > 66) & (c.x < 160) & (Y < 1.3), np.full_like(w, .5), np.full_like(w, 1.01))
        c.a = np.minimum(c.a, 1)
        tint(c, (np.abs(c.x - 60) < 3.6 + Y * .1) & (Y < 24), np.where(c.x < 60, .3, .05), np.ones_like(w))
        tint(c, (c.x > 36) & (c.x < 58) & (Y < 3), np.full_like(w, .35), np.ones_like(w))
        tint(c, np.hypot(c.x - 34, Y) < 5, np.full_like(w, .08), np.ones_like(w))
        t = np.clip((34 - c.x) / 34, 0, 1)
        tint(c, (c.x < 60) & (Y < 15), .4 + .4 * t, (1 - t) * smooth((n - .45) / .2) * np.clip(1 - Y / 15, 0, 1) * .8)
        out.append(c.image())
    return out


def needle(seed=39):
    """A shot that has already passed: a dead straight line, a hard point and two thin shock rings."""
    out = []
    for f in range(3):
        c = Canvas(256, 56)
        u, Y = c.x / 256, np.abs(c.y - 28)
        w = np.where(u > .9, (1 - u) / .1 * 4.6, .7 + 1.7 * u ** 3)
        tint(c, Y < w * 3, .3 + .15 * Y / np.maximum(w, .1), np.clip(1 - Y / np.maximum(w * 3, .1), 0, 1) * u ** 1.5 * .8)
        tint(c, Y < w, np.zeros_like(u), np.clip(u * 1.5, 0, 1))
        for i in range(3):
            x = 226 - 46 * i - 15 * f
            g = (226 - x) / 170
            q = np.abs(np.hypot((c.x - x) / .3, c.y - 28) - (9 + 15 * g))
            tint(c, (q < 1.8) & (g < 1), .06 + .2 * q, np.full_like(q, (1 - g) * .95))
        out.append(c.image())
    return out


def barb(seed=41):
    """Hooked dart that drips as it flies."""
    out = []
    rng = np.random.default_rng(seed)
    drops = [(rng.uniform(20, 170), rng.uniform(-1, 1), rng.uniform(2.2, 4)) for _ in range(12)]
    for f in range(3):
        c = Canvas(256, 56)
        Y = c.y - 28
        wob = 5 * np.sin(c.x / 13 + f * 2.1)
        u = c.x / 256
        for s in (-1, 1):
            q = np.abs(Y - s * wob * (1.1 - u)) / np.maximum(2.6 * u ** .5, .3)
            tint(c, (u < .86) & (q < 1), .2 + .3 * q + (.2 if s < 0 else 0), np.clip(u * 1.5, 0, 1))
        a = np.abs(Y)
        for x0, ln, h in ((250, 40, 12), (202, 26, 14), (168, 22, 11)):
            t = (x0 - c.x) / ln
            m = (t > 0) & (t < 1) & (a < h * t) & (a > h * (t - .55) * 1.6)
            tint(c, m, np.where(Y < 0, .02, .36), np.ones_like(t))
        for x, s, z in drops:
            X = c.x - ((x - 22 * f) % 176 + 4)
            yy = Y - s * 17
            tint(c, np.hypot(X * .6, yy) < z, np.where(yy < 0, .06, .4), np.full_like(X, .9))
        out.append(c.image())
    return out


def razor(seed=43):
    """Slipstream of a thrown fan: crescents flung off to both sides."""
    out = []
    for f in range(3):
        c = Canvas(192, 72)
        for i in range(6):
            x = 158 - 25 * i - 8.3 * f
            g = (158 - x) / 158
            if x < 6:
                continue
            Y = (c.y - 36) / 31
            mid = x - 25 * Y ** 2
            w = 5.4 * np.clip(1 - np.abs(Y), 0, 1) ** .6 * (1 - .6 * g)
            q = (c.x - mid) / np.maximum(w, .1)
            tint(c, (np.abs(Y) < 1) & (q > -2.4) & (q < 1), np.clip(.3 - .3 * q, 0, .85), (1 - g) * np.clip((q + 2.4) / 2.4, 0, 1))
            tint(c, (np.abs(Y) < 1) & (np.abs(q - .7) < .35), np.zeros_like(q), np.full_like(q, 1 - g))
        out.append(c.image())
    return out


def sway(seed=45):
    """Slipstream of a thrown fan: a swaying ribbon with petals."""
    out = []
    rng = np.random.default_rng(seed)
    leaves = [(rng.uniform(0, 160), rng.uniform(-24, 24), rng.uniform(5, 7.5), rng.uniform(0, 6)) for _ in range(9)]
    for f in range(3):
        c = Canvas(192, 72)
        t = np.clip((165 - c.x) / 162, 0, 1)
        for s, w0, k0 in ((1, 6.5, .14), (-1, 4, .36)):
            ph = c.x / 19 + f * 2 * math.pi / 3
            mid = 36 + s * 15 * np.sin(ph) * np.clip(t * 2.5, 0, 1)
            w = w0 * (1 - t) ** .6 * (.45 + .55 * np.abs(np.cos(ph)))
            q = np.abs(c.y - mid) / np.maximum(w, .3)
            tint(c, (c.x < 165) & (q < 1), k0 + .35 * q, (1 - t) ** .5 * .92 * (1 - q ** 3))
        for x, y, z, a in leaves:
            X0, Y0 = c.x - ((x - 53.3 * f) % 160 + 6), c.y - 36 - y
            a += f * 1.1
            X, Y = X0 * math.cos(a) + Y0 * math.sin(a), -X0 * math.sin(a) + Y0 * math.cos(a)
            q = (Y + z) / (2 * z)
            m = (q > 0) & (q < 1) & (np.abs(X) < z * .6 * np.sin(np.clip(q, 0, 1) ** .7 * math.pi) ** .7)
            tint(c, m, np.where(X < 0, .05, .32), np.full_like(X, .97))
        out.append(c.image())
    return out


def knife(seed=47):
    """A dagger in flight or stuck fast (right = point): leaf blade with a fuller, short guard, wrapped grip, ring pommel."""
    out = []
    for f in range(3):
        c = Canvas(256, 56)
        x, Y = c.x, c.y - 28
        A = np.abs(Y)
        n = noise((x + f * 45) / 22, c.y / 1.5, seed)
        for s in (-1, 1):                                                       # wind off the guard, one turn per loop
            yy = s * (9 + 9 * (1 - x / 128)) * np.cos(x / 21 + f * 2.1)
            e = np.abs(Y - yy) / 2.2
            tint(c, (e < 1) & (x < 118), .35 + .3 * e, (1 - e) * np.clip(x / 118, 0, 1) ** 1.4 * (.35 + .65 * n))
        t = np.clip((x - 118) / 134, 0, 1)
        w = 12.5 * np.clip(1 - t, 0, 1) ** .72 * (.8 + .5 * np.sin(np.clip(t * 1.6, 0, 1) * math.pi) ** 2)
        blade = (x > 116) & (x < 252) & (A < w)
        tint(c, (x > 112) & (A < w + 7), np.full_like(x, .72), np.clip(1 - (A - w) / 7, 0, 1) ** 2 * .5)
        tint(c, blade, np.where(A > w - 2.4, 0, np.where(A < 1.5, .5, np.where(Y < 0, .1, .34))), np.full_like(x, 1.0))
        tint(c, (np.abs(x - 112) < 4.6 - A * .08) & (A < 21), np.where(x > 112, .12, .42), np.full_like(x, 1.0))
        tint(c, (x > 66) & (x < 109) & (A < 4.8), np.where((x + Y * .8) % 9 < 3, .85, .45), np.full_like(x, 1.0))
        q = np.hypot(x - 57, Y)
        tint(c, (q < 9.5) & (q > 4.2), np.where(Y < 0, .15, .5), np.full_like(x, 1.0))
        out.append(c.image())
    return out


def stab(seed=49):
    """One thrust (right = as deep as it goes): a white spike that shoots out, then splits into two sprung hairlines."""
    out = []
    for head, tail, w, gap in ((.6, 0, 1, 0), (1, .06, 1.15, 0), (1, .3, .8, 3), (1, .55, .5, 8), (1, .78, .3, 13)):
        c = Canvas(256, 56)
        u, Y = c.x / 256, c.y - 28
        v = np.clip((u - tail) / (head - tail), 0, 1)
        on = (u > tail) & (u < head)
        n = noise(c.x / 34, c.y / 1.4, seed)
        body = 11 * w * v ** .9 * np.clip((1 - v) / .22, 0, 1) ** .8
        for s in ((0,) if gap == 0 else (-1, 1)):
            A = np.abs(Y - s * gap * np.sin(v * math.pi))
            k = body if gap == 0 else body * .45
            tint(c, on & (A < k + 9), np.full_like(u, .7), np.clip(1 - (A - k) / 9, 0, 1) ** 2 * v * .55 * w)
            tint(c, on & (A < k), np.clip(A / np.maximum(k, .1) * .5 + .25 * (n - .5), 0, 1), np.clip(v * 2, 0, 1))
        for s in (-1, 1):                                                       # air pushed aside at the point
            X = c.x - 256 * (tail + (head - tail) * .72)
            q = np.abs(np.abs(Y) - (6 + gap + (22 - X) * .42)) / 2.6
            tint(c, (X > -16) & (X < 14) & (s * Y > 0) & (q < 1), .1 + .3 * q, (1 - q) * w)
        out.append(c.image())
    return out


ARCS = {"crag": crag, "aegis": aegis, "scope": scope, "thorn": thorn, "plume": plume, "verdict": verdict, "links": links,
        "storm": storm, "ribs": ribs, "petals": petals}
LASHES = {"chainlash": chainlash, "voltlash": voltlash}
COMETS = {"prism": prism, "dial": dial, "chime": chime, "lance": lance, "razor": razor, "sway": sway}
DARTS = {"needle": needle, "barb": barb, "knife": knife}
THRUSTS = {"stab": stab}
