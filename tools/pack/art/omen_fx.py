"""Warning marks of monster and boss attacks (registered in slash_fx.effects, shown by mob/ability/Omens).

One language for every shape: a thorned rim with a dark outline is where the blow lands, a brighter flood fills it while
the monster winds up and touches the rim at the moment of the hit, a low curtain of light stands on the rim so the border
reads from eye level and across steps. Pale dashes are safe ground, pale chevrons pointing inward ask the party to gather.
"""
from __future__ import annotations

import math

import numpy as np

import slash_fx as S
from slash_fx import EPS, Canvas, noise, plate, polar, smooth, tint

DARK, LOW, MAIN, WARM, PALE, HOT = .95, .7, .4, .2, .1, 0       # k values of the six tones


def flat(c, m, k, a):
    """Paints over what is there: marks need crisp overlaps, not the most opaque layer."""
    cols = np.array(S.TONES)[np.digitize(k, (.07, .16, .30, .55, .8))]
    m = m & (np.asarray(a) > .01)
    k = np.broadcast_to(cols, c.rgb.shape) if cols.ndim == 1 else cols
    c.rgb[m] = k[m]
    c.a[m] = np.maximum(np.clip(np.broadcast_to(a, c.a.shape), 0, 1)[m], c.a[m])


def _rim(c, R, A, r, w, teeth, out=1, seed=3):
    """Border at ``r`` (1 = picture edge): dark outline, coloured band, hot line, thorns pointing into the danger."""
    q = (r - R) * out
    n = noise((A + 4) * 9, R * 2, seed)
    flat(c, (q > -w * .55) & (q < w * 1.9), DARK, .5)
    flat(c, (q > 0) & (q < w), MAIN, .95)
    flat(c, (q > w * .2) & (q < w * .55), np.where(n > .4, HOT, PALE), 1.0)
    f = np.abs(((A / (2 * math.pi) * teeth) % 1) - .5) * 2                      # 0 on a thorn's axis
    long = np.where((np.floor(A / (2 * math.pi) * teeth) % 4) == 0, 3.4, 1.7)
    t = (q - w * .9) / (w * long)
    flat(c, (t > 0) & (t < 1) & (f < .62 * (1 - t) + .1), DARK, .5)
    flat(c, (t >= 0) & (t < 1) & (f < .5 * (1 - t)), np.where(f < .2 * (1 - t), PALE, MAIN), .95)


def area(size, w, teeth, hole=0.0):
    c = Canvas(size, size)
    R, A = polar(c)
    n = .6 * noise((A + 4) * 6, R * 5, 5) + .4 * noise((A + 4) * 15, R * 11, 8)
    d = (R - hole) / (1 - hole)
    stripe = ((R * 9 + A * 14 / math.pi) % 1) < .5                              # spiralled hazard stripes
    on = (R < .985) & (R > hole)
    flat(c, on, np.where(stripe, MAIN, LOW), (.17 + .20 * np.clip(d, 0, 1) ** 2) * (.75 + .5 * n) + np.where(stripe, .06, 0))
    _rim(c, R, A, .985, w, teeth)
    if hole:
        _rim(c, R, A, hole, w * .8, max(8, round(teeth * hole)), -1)
    return [c.image()]


def flood():
    """What fills a circle during the wind-up; its bright front is the clock."""
    c = Canvas(256, 256)
    R, A = polar(c)
    n = .5 * noise((A + 4) * 11, R * 3, 21) + .5 * noise((A + 4) * 26, R * 6, 22)
    flat(c, R < .97, np.where(n > .55, MAIN, LOW), .30 + .28 * np.clip(R, 0, 1) ** 3)
    g = (R - .78) / .2
    flat(c, (g > 0) & (g < 1) & (n < .25 + .75 * g), WARM, .35 + .45 * g)
    flat(c, np.abs(R - .972) < .013, HOT, 1.0)
    return [c.image()]


def edge():
    """Bright front that travels from the safe middle to the rim of a ring attack."""
    c = Canvas(256, 256)
    R, A = polar(c)
    n = noise((A + 4) * 16, R * 4, 31)
    g = (R - .86) / .11
    flat(c, (g > 0) & (g < 1) & (n < .3 + .7 * g), np.where(g > .6, WARM, MAIN), .3 + .55 * g)
    flat(c, np.abs(R - .98) < .012, HOT, 1.0)
    return [c.image()]


def _chevron(c, x, y, deg, s, w):
    """Arrow head at (x, y) pointing along ``deg``: distance field in units of the half stroke."""
    a = math.radians(deg)
    X, Y = c.x - x, c.y - y
    u, v = X * math.cos(a) + Y * math.sin(a), np.abs(-X * math.sin(a) + Y * math.cos(a))
    return np.where((v < s) & (u > -s * 1.2), np.abs(u + v * .8) / w, 9)


def safe():
    """Ground a ring attack leaves alone."""
    c = Canvas(192, 192)
    R, A = polar(c)
    flat(c, R < .93, MAIN, .10 + .10 * (1 - R))
    dash = ((A / (2 * math.pi) * 14) % 1) < .68
    flat(c, dash & (np.abs(R - .93) < .045), DARK, .5)
    flat(c, dash & (np.abs(R - .93) < .024), HOT, 1.0)
    for i in range(4):
        a = i * 90 + 45
        x, y = 96 + 58 * math.cos(math.radians(a)), 96 + 58 * math.sin(math.radians(a))
        for k in (0, 1):
            o = k * 17
            q = _chevron(c, x - o * math.cos(math.radians(a)), y - o * math.sin(math.radians(a)), a + 180, 15, 3.4)
            flat(c, q < 1.7, DARK, .5)
            flat(c, q < 1, HOT, 1 - .3 * k)
    return [c.image()]


def gather():
    """Laid over an area whose damage the players inside share: come in."""
    c = Canvas(256, 256)
    for i in range(6):
        a = i * 60 + 30
        ca, sa = math.cos(math.radians(a)), math.sin(math.radians(a))
        for k in range(3):
            r = 100 - 24 * k
            q = _chevron(c, 128 + r * ca, 128 + r * sa, a + 180, 17 - 2 * k, 3.8)
            flat(c, q < 1.7, DARK, .55)
            flat(c, q < 1, HOT if k else PALE, 1.0)
    R, _ = polar(c)
    flat(c, np.abs(R - .16) < .045, DARK, .5)
    flat(c, np.abs(R - .16) < .025, HOT, 1.0)
    return [c.image()]


def wall():
    """Curtain of light on a circular rim (unrolled, bottom = ground)."""
    c = Canvas(768, 48)
    h = 1 - c.y / 48
    n = .55 * noise(c.x / 7, c.y / 60, 41) + .45 * noise(c.x / 2.6, c.y / 44, 42)
    top = .35 + .65 * n
    q = np.clip(h / top, 0, 1)
    flat(c, h < top, np.where(q < .45, WARM, np.where(n > .55, MAIN, LOW)), (1 - q) ** 1.1 * .85)
    flat(c, h < .09, HOT, 1.0)
    return [c.image()]


def lane():
    """Path of a charge or beam (right = far end); every texel may be stretched along it."""
    c = Canvas(256, 128)
    v, e = np.abs(c.y - 64) / 64, 256 - c.x
    n = noise(c.x / 60, c.y / 5, 51)
    flat(c, v < .97, np.where(n > .5, MAIN, LOW), .15 + .2 * v ** 2 + .1 * n)
    for q in ((1 - v) * 64, e * 1.0):
        flat(c, q < 13, DARK, .5)
    for q in ((1 - v) * 64, e * 1.0):
        flat(c, (q > 1.5) & (q < 9), MAIN, .95)
    for q in ((1 - v) * 64, e * 1.0):
        flat(c, (q > 3) & (q < 6.2), HOT, 1.0)
    return [c.image()]


def laneflood():
    c = Canvas(256, 128)
    v, u = np.abs(c.y - 64) / 64, c.x / 256
    n = .5 * noise(c.x / 34, c.y / 4, 61) + .5 * noise(c.x / 14, c.y / 7, 62)
    on = v < .9
    flat(c, on, np.where(n > .5, MAIN, LOW), .26 + .24 * u ** 2)
    g = (u - .8) / .18
    flat(c, on & (g > 0) & (g < 1) & (n < .25 + .75 * g), WARM, .3 + .5 * np.clip(g, 0, 1))
    flat(c, on & (u > .972) & (u < .996), HOT, 1.0)
    return [c.image()]


def arrow():
    c = Canvas(96, 96)
    q = _chevron(c, 74, 48, 0, 36, 8.5)
    flat(c, q < 1.55, DARK, .55)
    flat(c, q < 1, MAIN, 1.0)
    flat(c, q < .45, HOT, 1.0)
    return [c.image()]


def rails():
    """Curtain along both sides of a lane."""
    c = Canvas(256, 32)
    h = 1 - c.y / 32
    n = .6 * noise(c.x / 9, c.y / 60, 71) + .4 * noise(c.x / 4, c.y / 40, 72)
    q = np.clip(h / (.35 + .65 * n), 0, 1)
    flat(c, q < 1, np.where(q < .45, WARM, np.where(n > .55, MAIN, LOW)), (1 - q) ** 1.1 * .8)
    flat(c, h < .13, HOT, 1.0)
    return [c.image()]


def turn(sign):
    """Way a sweeping beam will turn. The aim is straight up in the picture."""
    c = Canvas(256, 256)
    R, A = polar(c)
    deg = np.degrees(np.arctan2(c.x - 128, 128 - c.y)) * sign                  # 0 up, growing to the turning side
    t = (deg - 8) / 52
    w = .035 + .05 * np.clip(t, 0, 1)
    on = (t > 0) & (t < 1)
    flat(c, on & (np.abs(R - .86) < w + .03), DARK, .5)
    flat(c, on & (np.abs(R - .86) < w), MAIN, .45 + .5 * np.clip(t, 0, 1))
    flat(c, on & (np.abs(R - .86) < w * .45), HOT, np.clip(t * 1.4, 0, 1))
    h = (deg - 60) / 17                                                        # head
    f = np.abs(R - .86) / .15
    flat(c, (h > -.12) & (h < 1.12) & (f < 1.2 - h), DARK, .5)
    flat(c, (h > 0) & (h < 1) & (f < 1 - h), np.where(f < .55 * (1 - h), HOT, MAIN), 1.0)
    return [c.image()]


def hit():
    """The blow lands: the whole area flares, cracks and burns out."""
    rng = np.random.default_rng(81)
    rays = [(rng.uniform(0, 360), rng.uniform(.6, .95), S._jag(rng, 14, 9)) for _ in range(13)]
    out = []
    for f, er in enumerate((0, .12, .36, .6, .82)):
        c = Canvas(256, 256)
        R, A = polar(c)
        n = .5 * noise((A + 4) * 12, R * 4, 82) + .5 * noise((A + 4) * 29, R * 8, 83)
        a = (.85 - .3 * R if f == 0 else (.62 - .45 * er) * (.4 + .6 * R)) * smooth((n - er * .9 + .25) / .3)
        flat(c, R < .98, np.where(n > .62 + er * .3, WARM if f < 2 else MAIN, MAIN if f < 3 else LOW), a)
        for deg, ln, path in rays:
            t = R / ln
            i = np.clip((t * 14).astype(int), 0, 13)
            bend = np.asarray(path)[i] / 128
            off = np.abs(((np.degrees(A) - deg + 540) % 360 - 180)) * math.pi / 180 * R
            w = .035 * (1 - t) * (1 - er * .8)
            m = (t > .06) & (t < 1)
            flat(c, m & (np.abs(off - np.abs(bend) * t) < w * 2), DARK, .6 * (1 - er))
            flat(c, m & (np.abs(off - np.abs(bend) * t) < w), HOT if f < 3 else WARM, 1 - er * .6)
        flat(c, np.abs(R - .965) < .028 * (1 - er), HOT, 1 - er)
        out.append(c.image())
    return out


def zone():
    """Ground that hurts now: solid churn under a closed rim, turned slowly by the plugin."""
    c = Canvas(256, 256)
    R, A = polar(c)
    sw = A + 1.6 * np.log(np.clip(R, .05, 1)) + .5 * noise((A + 4) * 3, R * 4, 91)
    arm = .5 + .5 * np.cos(sw * 5)
    n = .5 * noise((A + 4) * 13, R * 7, 92) + .5 * noise((A + 4) * 31, R * 12, 93)
    flat(c, R < .95, np.where(arm * .7 + n * .5 > .72, MAIN, np.where(arm > .3, LOW, DARK)), .40 + .25 * arm * R)
    flat(c, (R < .9) & (arm > .9) & (n > .35), WARM, .75 * np.clip(R * 1.6, 0, 1))
    _rim(c, R, A, .985, .035, 20, seed=9)
    return [c.image()]


def _strip(width=16):
    """Flat strip ahead of the pivot: one block wide, one long."""
    return S.shaft(width, 0, -16, None)


def _fence(height=8):
    """Both sides of the strip, standing on it."""
    out = []
    for x in (0, 16):
        for tex, e in (("#0", 0), ("#1", EPS)):
            f = {"uv": [16, 0, 0, 16], "texture": tex, "tintindex": int(tex[1])}
            out.append({"from": [x - e, 8, -8], "to": [x + e, 8 + height, 8], "shade": False, "light_emission": 15,
                        "faces": {"east": f, "west": {**f, "uv": [0, 0, 16, 16]}}})
    return out


def effects():
    d = S.disc()
    return {
        "omen_area": (area, (256, .05, 28), d, None), "omen_field": (area, (640, .03, 56), d, None),
        "omen_ring_a": (area, (640, .026, 60, .28), d, None), "omen_ring_b": (area, (640, .026, 60, .34), d, None),
        "omen_flood": (flood, (), d, None), "omen_edge": (edge, (), d, None), "omen_safe": (safe, (), d, None),
        "omen_gather": (gather, (), d, None), "omen_wall": (wall, (), S.drum(16, 8, 32), None),
        "omen_lane": (lane, (), _strip(), None), "omen_laneflood": (laneflood, (), _strip(), None),
        "omen_arrow": (arrow, (), _strip(), None), "omen_rails": (rails, (), _fence(), None),
        "omen_turn_a": (turn, (1,), d, None), "omen_turn_b": (turn, (-1,), d, None),
        "omen_hit": (hit, (), d, None), "omen_zone": (zone, (), d, None),
    }
