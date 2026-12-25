"""One health bar per boss: rail, name board and two ornaments made of what the boss is made of (docs/ART.md §13.2).

A bar is one glyph of W x H px drawn under a boss-bar title line. The name is written on the board, the fill runs in the
trough, both by the plugin (``hud/render/TopRenderer``). Everything is painted with palette ramps, light from the top left,
1 px ink outlines like the rest of the HUD kit. ``python3 tools/pack/preview_boss_bars.py`` shows them all.
"""
from __future__ import annotations

import math

import numpy as np
from PIL import Image, ImageDraw

from .draw import bevel_tones

W, H = 250, 40
IN = 176                                   # width of the fill
X0 = (W - IN) // 2                         # 37: its first column
FILL_TOP, FILL_H = 21, 7                   # rows of the fill
BOARD = (48, 1, 201, 16)                   # name board, inclusive
ASCENT = 12                                # canvas top 5 px above the title line's top
RUNS = [1, 2, 4, 8, 16, 32, 64, 128]
OX = W - 48                                # origin of the right ornament box

R = {  # ramps: deep, shade, base, light
    "steel": ["steel.0", "steel.1", "steel.2", "steel.3"], "iron": ["ink.0", "ink.2", "steel.0", "steel.1"],
    "gold": ["gold.1", "gold.2", "gold.3", "gold.4"], "dgold": ["gold.0", "gold.1", "gold.2", "gold.3"],
    "bronze": ["bronze.0", "bronze.1", "bronze.2", "bronze.3"], "rust": ["rust.0", "rust.1", "rust.2", "rust.3"],
    "wood": ["wood.0", "wood.1", "wood.2", "wood.3"], "dwood": ["ink.1", "wood.0", "wood.1", "wood.2"],
    "bone": ["parch.1", "parch.3", "parch.4", "parch.5"], "stone": ["ash.1", "ash.2", "ash.3", "ash.4"],
    "slate": ["ash.0", "ash.1", "ash.2", "ash.3"], "cloth": ["cloth.0", "cloth.1", "cloth.2", "cloth.3"],
    "red": ["hp.0", "hp.1", "hp.2", "hp.3"], "vio": ["vio.1", "vio.2", "vio.3", "vio.4"], "dvio": ["vio.0", "vio.1", "vio.2", "vio.3"],
    "cyan": ["cyan.1", "cyan.2", "cyan.4", "cyan.5"], "ice": ["mp.0", "frost.0", "frost.1", "frost.2"],
    "blue": ["mp.0", "mp.1", "mp.2", "mp.3"], "navy": ["dye_indigo.0", "dye_indigo.1", "dye_indigo.2", "dye_indigo.3"],
    "moss": ["dye_moss.0", "dye_moss.1", "dye_moss.2", "dye_moss.3"], "straw": ["dye_ochre.0", "dye_ochre.1", "dye_ochre.2", "dye_ochre.3"],
    "sand": ["hair_blond.0", "hair_blond.1", "hair_blond.2", "hair_blond.3"], "grey": ["hair_grey.0", "hair_grey.1", "hair_grey.2", "hair_grey.3"],
    "dslate": ["dye_slate.0", "dye_slate.1", "dye_slate.2", "dye_slate.3"], "black": ["ink.0", "ink.1", "ink.2", "ink.4"],
    "fire": ["legendary.0", "legendary.1", "legendary.2", "legendary.3"], "rose": ["cloth.1", "cloth.3", "skin_a.3", "parch.5"],
    "green": ["uncommon.0", "uncommon.1", "uncommon.2", "uncommon.3"], "teal": ["set.0", "set.1", "set.2", "set.3"],
    "crim": ["mythic.0", "mythic.1", "mythic.2", "mythic.3"], "brick": ["rust.0", "cloth.1", "cloth.2", "cloth.3"],
    "skin": ["skin_b.0", "skin_b.1", "skin_b.2", "skin_b.3"], "glass": ["dye_slate.2", "dye_slate.3", "frost.2", "parch.5"],
}


class Art:
    def __init__(self, pal, rage=False):
        self.pal, self.rage = pal, rage
        self.a = np.zeros((H, W, 4), np.uint8)
        self.ox = 0

    def rgba(self, ref):
        return self.pal.rgba(ref, 255)

    def mask(self, draw):
        im = Image.new("1", (W + 40, H + 40))
        draw(ImageDraw.Draw(im), lambda p: [(x + self.ox + 20, y + 20) for x, y in p])
        return np.asarray(im)[20:20 + H, 20:20 + W].copy()

    def fill(self, m, ramp, line="ink.0", rough=0.0, tone=0, flat=False):
        """Bevelled shape with a 1 px outline; ``rough`` = share of worn pixels one tone darker."""
        ref = R[ramp]
        if line:
            p = np.pad(m, 1)
            o = (p[:-2, 1:-1] | p[2:, 1:-1] | p[1:-1, :-2] | p[1:-1, 2:]) & ~m
            self.a[o] = self.rgba(line)
        t = np.where(m, 2, -1) if flat else bevel_tones(m)
        if rough:
            ys, xs = np.mgrid[0:H, 0:W]
            h = (np.sin(xs * 12.9898 + ys * 78.233 + len(ramp)) * 43758.5453) % 1
            t = np.where(m & (t == 2) & (h < rough), 1, t)
        for k in range(4):
            self.a[m & (np.clip(t + tone, 0, 3) == k)] = self.rgba(ref[k])
        return m

    # shapes, in the coordinates of the current ornament box
    def poly(self, pts, ramp, **k):
        return self.fill(self.mask(lambda d, q: d.polygon(q(pts), fill=1, outline=1)), ramp, **k)

    def rect(self, x0, y0, x1, y1, ramp, **k):
        return self.poly([(x0, y0), (x1, y0), (x1, y1), (x0, y1)], ramp, **k)

    def disc(self, x, y, r, ramp, ry=None, **k):
        ry = ry or r
        ys, xs = np.mgrid[0:H, 0:W]
        return self.fill(((xs - x - self.ox) / (r + .3)) ** 2 + ((ys - y) / (ry + .3)) ** 2 <= 1, ramp, **k)

    def ring(self, x, y, r, w, ramp, **k):
        ys, xs = np.mgrid[0:H, 0:W]
        d = np.hypot(xs - x - self.ox, ys - y)
        return self.fill((d <= r + .3) & (d > r - w + .3), ramp, **k)

    def line(self, pts, w, ramp, **k):
        return self.fill(self.mask(lambda d, q: d.line(q(pts), fill=1, width=w)), ramp, **k)

    def gear(self, x, y, r, n, ramp, hub="iron", turn=0.0, tooth=2, **k):
        ys, xs = np.mgrid[0:H, 0:W]
        dx, dy = xs - x - self.ox, ys - y
        d, a = np.hypot(dx, dy), np.arctan2(dy, dx) * n / (2 * math.pi) + turn
        self.fill((d <= r - tooth + .3) | ((d <= r + .3) & ((a % 1) < .52)), ramp, **k)
        if hub:
            self.disc(x, y, max(1, r * .28), hub)

    def px(self, x, y, ref):
        x += self.ox
        if 0 <= x < W and 0 <= y < H:
            self.a[y, x] = self.rgba(ref)

    def eye(self, x, y, ramp="fire", w=2, h=2):
        ref = R["red" if self.rage else ramp]
        for i in range(w):
            for j in range(h):
                self.px(x + i, y + j, ref[3] if i + j == 0 else ref[2])

    def flame(self, x, y, h=6, ramp="fire"):
        ref = R["red" if self.rage else ramp]
        self.poly([(x - 2, y), (x - 2, y - h // 2), (x, y - h), (x + 2, y - h // 2), (x + 2, y)], "red" if self.rage else ramp, line=ref[0])
        self.px(x, y - 1, "parch.5")
        self.px(x, y - 2, ref[3])

    def chain(self, x0, y0, x1, y1, ramp="steel"):
        n = max(2, round(math.hypot(x1 - x0, y1 - y0) / 4))
        for i in range(n + 1):
            x, y = round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n)
            if i % 2:
                self.rect(x, y - 1, x + 1, y + 1, ramp)
            else:
                self.ring(x, y, 2, 1, ramp)

    def left(self):
        self.ox = 0

    def right(self):
        self.ox = OX

    def body(self):
        self.ox = 0


# ------------------------------------------------------------------------------------------------ rail and board
def rail(g, ramp, trim, rough=.12, ends=4):
    g.body()
    g.rect(X0 - ends, 17, X0 + IN + ends - 1, 31, ramp, rough=rough)
    t = R["red" if g.rage else trim]
    g.a[19, X0 - 1:X0 + IN + 1] = g.rgba(t[2])
    g.a[29, X0 - 1:X0 + IN + 1] = g.rgba(t[1])
    g.a[19:30, X0 - 2] = g.rgba(t[2])
    g.a[19:30, X0 + IN + 1] = g.rgba(t[1])
    g.a[20:29, X0 - 1:X0 + IN + 1] = g.rgba("ink.0")
    g.a[FILL_TOP:FILL_TOP + FILL_H, X0:X0 + IN] = g.rgba("ink.1")
    g.a[FILL_TOP:FILL_TOP + 2, X0:X0 + IN] = g.rgba("ink.0")
    for t_ in range(1, 10):
        x = X0 + round(IN * t_ / 10)
        g.a[FILL_TOP + 3:FILL_TOP + FILL_H, x] = g.rgba("ink.3")


def board(g, ramp, trim, cut=6, rough=.1, field="ink.1"):
    """Name board; ``cut`` shapes its ends (0 square, + pointed, - notched like a cloth banner)."""
    g.body()
    x0, y0, x1, y1 = BOARD
    m = (y0 + y1) / 2
    if cut >= 0:
        pts = [(x0 + cut, y0), (x1 - cut, y0), (x1, m), (x1 - cut, y1), (x0 + cut, y1), (x0, m)]
        inner = [(x0 + cut + 2, y0 + 2), (x1 - cut - 2, y0 + 2), (x1 - 3, m), (x1 - cut - 2, y1 - 2), (x0 + cut + 2, y1 - 2), (x0 + 3, m)]
    else:
        pts = [(x0, y0), (x1, y0), (x1 + cut, m), (x1, y1), (x0, y1), (x0 - cut, m)]
        inner = [(x0 + 4 - cut // 2, y0 + 2), (x1 - 4 + cut // 2, y0 + 2), (x1 - 3 + cut, m), (x1 - 4 + cut // 2, y1 - 2), (x0 + 4 - cut // 2, y1 - 2), (x0 + 3 - cut, m)]
    g.poly(pts, ramp, rough=rough)
    t = R["red" if g.rage else trim]
    k = g.mask(lambda d, q: d.polygon(q(inner), fill=1, outline=1))
    p = np.pad(k, 1)
    e = k & ~(p[:-2, 1:-1] & p[2:, 1:-1] & p[1:-1, :-2] & p[1:-1, 2:])
    g.a[k] = g.rgba(field)
    g.a[e] = g.rgba(t[1])


def along(step, x0=X0 + 4, x1=X0 + IN - 4):
    return range(x0, x1, step)


def rivets(g, ramp="steel", step=22):
    for x in along(step, X0 + 11):
        for y in (18, 30):
            g.px(x, y, R[ramp][3])
            g.px(x + 1, y, R[ramp][1])


def bands(g, ramp, step=44):
    """Straps round the rail, above and below the trough."""
    for x in along(step, X0 + 21):
        for a, b in ((16, 18), (30, 32)):
            g.rect(x, a, x + 4, b, ramp)
            g.px(x + 2, a + 1, R[ramp][3])


# ------------------------------------------------------------------------------------------------ the bosses
def bran(g):
    rail(g, "wood", "gold", .25)
    bands(g, "iron")
    board(g, "cloth", "gold", -6)
    g.left()
    g.disc(17, 26, 11, "wood", rough=.2)                                  # barrel lid
    for x in (12, 17, 22):
        g.a[17:36, x] = g.rgba("wood.0")
    g.ring(17, 26, 11, 2, "iron")
    g.line([(29, 38), (17, 20)], 3, "dwood")                              # cleaver over it
    g.poly([(20, 21), (13, 25), (2, 9), (4, 3), (14, 2), (19, 12)], "steel", rough=.12)
    g.disc(8, 7, 1, "black")
    g.line([(17, 16), (3, 16)], 1, "steel", line=None, tone=-1)
    g.poly([(24, 30), (30, 27), (31, 30), (26, 33)], "red")               # rag on the grip
    g.right()
    g.line([(13, 5), (20, 14)], 3, "dwood")                               # hook
    g.ring(27, 22, 11, 3, "steel")
    m = g.mask(lambda d, q: d.polygon(q([(15, 9), (28, 9), (25, 22), (14, 24)]), fill=1))
    g.a[m] = 0
    rail_end(g, "wood", "gold")
    g.line([(12, 3), (21, 14), (24, 13)], 3, "dwood")
    g.poly([(20, 11), (30, 12), (37, 20), (36, 30), (28, 35), (18, 31), (15, 24), (20, 28), (28, 30), (32, 26), (31, 20), (26, 16), (20, 15)], "steel", rough=.1)
    for x, y in ((38, 36), (32, 38), (44, 38)):
        g.disc(x, y, 2, "gold")


def rail_end(g, ramp, trim):
    """Repairs the right end of the rail after something was cut out over it."""
    ox = g.ox
    g.body()
    g.rect(X0 + IN, 17, X0 + IN + 3, 31, ramp)
    g.a[19:30, X0 + IN + 1] = g.rgba(R["red" if g.rage else trim][1])
    g.ox = ox


def clocara(g):
    for x in along(12, X0 + 2):
        g.rect(x, 14, x + 5, 18, "rust")
        g.rect(x, 30, x + 5, 33, "rust")
    rail(g, "bronze", "gold", .15)
    rivets(g, "gold", 12)
    board(g, "rust", "gold", 5, .25)
    g.left()
    g.gear(18, 20, 18, 12, "rust", None, rough=.3, tooth=3)
    g.ring(18, 20, 13, 2, "gold")
    g.disc(18, 20, 10, "black", flat=True)
    for x, k in ((18 - 1, -1), (18 + 1, 1)):                              # legs hooked over the rim
        for i in range(3):
            g.line([(x + 6 * k, 20 + 3 * i), (x + 13 * k, 13 + 6 * i), (x + 17 * k, 24 + 6 * i)], 2, "steel")
    g.poly([(10, 12), (26, 12), (25, 24), (18, 30), (11, 24)], "steel", rough=.15)
    for x in (11, 14, 18, 22, 25):
        g.rect(x, 8 + (x % 3), x, 12, "gold")
    for x, y in ((13, 16), (21, 16), (12, 20), (22, 20)):
        g.eye(x, y, "gold")
    g.eye(16, 23, "gold")
    g.eye(19, 23, "gold")
    g.poly([(14, 29), (12, 36), (17, 32)], "bone")
    g.poly([(22, 29), (24, 36), (19, 32)], "bone")
    g.right()
    g.gear(26, 21, 15, 12, "gold", "steel", rough=.1, tooth=3)
    g.ring(26, 21, 9, 2, "dgold")
    g.gear(40, 8, 7, 8, "rust", "gold")
    g.gear(39, 34, 6, 8, "bronze", "steel")


def isera(g):
    for i, x in enumerate(along(14, X0 + 6)):
        g.poly([(x, 17), (x + 3, 12 + i % 2 * 2), (x + 6, 17)], "glass")
    rail(g, "rose", "rose", .06)
    board(g, "glass", "rose", 7, .05)
    g.left()
    for a in range(-150, 151, 30):                                        # mirrors in a halo
        t = math.radians(a - 90)
        cx, cy = 19 + 14.5 * math.cos(t), 20 + 14.5 * math.sin(t)
        u, v = (math.cos(t), math.sin(t)), (-math.sin(t), math.cos(t))
        g.poly([(cx + u[0] * p + v[0] * q, cy + u[1] * p + v[1] * q) for p, q in ((-3, -2), (4, -3), (4, 3), (-3, 2))], "glass")
    g.poly([(12, 14), (26, 14), (26, 23), (19, 32), (12, 23)], "rose")
    for x in (12, 15, 19, 23, 26):
        g.poly([(x - 1, 14), (x + (x - 19) // 3, 6 + abs(x - 19) // 3), (x + 1, 14)], "rose")
    g.eye(14, 19, "crim", 3, 1)
    g.eye(22, 19, "crim", 3, 1)
    for p in ((19, 14), (18, 16), (19, 18), (20, 20), (19, 22), (18, 24), (19, 27)):     # the crack
        g.px(*p, "cloth.1")
    g.right()
    for i, (x, y, s, l) in enumerate(((22, 10, -.5, 13), (28, 5, -.15, 17), (36, 9, .25, 14), (42, 18, .6, 9))):
        g.poly([(x - 3, y + 6), (x, y), (x + 3, y + 5), (x + 2 - s * l, y + l + 8), (x - 1 - s * l, y + l + 9)], "glass" if i % 2 else "rose")
    g.poly([(12, 24), (26, 15), (45, 24), (26, 33)], "rose")
    g.poly([(17, 24), (26, 19), (39, 24), (26, 29)], "glass")
    for i in range(5):
        g.px(24 + i, 27 - i, "parch.5")


def orvin(g):
    for i, x in enumerate(along(9, X0 + 2)):
        L = (6, 3, 7, 4, 2)[i % 5]
        g.poly([(x, 31), (x + 4, 31), (x + 2, 31 + L)], "ice")
    rail(g, "dslate", "ice", .15)
    board(g, "navy", "ice", 6, .15)
    for x in range(BOARD[0] + 8, BOARD[2] - 8):                           # rime on the top edge
        if (x * 7 % 11) < 7:
            g.a[1, x] = g.rgba("frost.2")
        if (x * 5 % 13) < 4:
            g.a[2, x] = g.rgba("frost.1")
    g.left()
    g.line([(34, 38), (34, 1)], 1, "steel")                               # his torn banner
    g.poly([(33, 3), (22, 4), (24, 9), (21, 14), (26, 17), (33, 16)], "navy")
    g.poly([(6, 12), (11, 5), (22, 5), (27, 12), (27, 26), (21, 35), (12, 35), (6, 26)], "dslate", rough=.12)
    g.poly([(15, 2), (18, 2), (19, 14), (14, 14)], "ice")
    g.rect(9, 17, 24, 20, "black", line=None)
    g.eye(11, 18, "ice", 3, 2)
    g.eye(20, 18, "ice", 3, 2)
    g.rect(16, 14, 17, 32, "steel")
    for y in (24, 27, 30):
        for x in (12, 14, 19, 21):
            g.px(x, y, "ink.0")
    g.poly([(4, 13), (1, 4), (7, 10)], "ice")
    g.poly([(5, 28), (1, 37), (9, 33)], "ice")
    g.right()
    g.poly([(14, 21), (46, 23), (46, 25), (14, 28)], "steel")             # lance
    g.poly([(17, 13), (24, 18), (24, 31), (17, 36), (13, 24)], "dslate", rough=.1)
    for x, y, h in ((27, 16, 8), (33, 15, 12), (38, 18, 7)):
        g.poly([(x, y + 6), (x + 3, y - h + 6), (x + 5, y + 6)], "ice")
    for x, h in ((28, 9), (34, 6), (39, 8)):
        g.poly([(x, 27), (x + 4, 27), (x + 2, 27 + h)], "ice")


def hessa(g):
    rail(g, "dwood", "moss", .3)
    for i, x in enumerate(along(17, X0 + 3)):                             # moss hangs from the beam
        L = (4, 7, 3, 6)[i % 4]
        g.poly([(x, 30), (x + 7, 30), (x + 5, 30 + L // 2), (x + 3, 30 + L), (x + 1, 31)], "moss")
    board(g, "wood", "moss", 3, .3)
    g.left()
    g.line([(5, 39), (9, 30), (4, 22)], 3, "dwood")
    g.line([(33, 39), (28, 31), (34, 24)], 3, "dwood")
    g.rect(23, 0, 28, 9, "stone", rough=.3)                               # chimney, thatched hood, face
    g.poly([(18, 3), (36, 18), (34, 22), (18, 11), (2, 22), (0, 18)], "straw", rough=.4)
    g.poly([(18, 12), (29, 20), (28, 31), (22, 38), (14, 38), (8, 31), (7, 20)], "grey", rough=.1)
    g.poly([(18, 16), (25, 21), (24, 29), (18, 34), (12, 29), (11, 21)], "black", flat=True)
    g.poly([(18, 18), (23, 22), (22, 28), (18, 32), (14, 28), (13, 22)], "stone")
    g.eye(14, 23, "fire")
    g.eye(20, 23, "fire")
    g.line([(16, 29), (20, 29)], 1, "black", line=None)
    g.right()
    g.line([(12, 36), (20, 24), (22, 10), (32, 4), (41, 7)], 3, "wood", rough=.3)
    g.line([(21, 14), (15, 6)], 2, "wood")
    g.line([(22, 25), (30, 34), (40, 37)], 3, "wood")
    g.chain(38, 8, 38, 13, "iron")
    g.poly([(33, 17), (43, 17), (45, 20), (31, 20)], "iron")
    g.rect(33, 20, 43, 30, "fire" if not g.rage else "red")
    g.flame(38, 29, 7, "gold")
    for x in (33, 43):
        g.rect(x, 20, x, 30, "iron")
    g.rect(32, 31, 44, 32, "iron")


def amur(g):
    rail(g, "slate", "vio", .35)
    board(g, "stone", "vio", 8, .35)
    for i, x in enumerate(along(8, X0 + 1)):                              # teeth round the trough
        g.poly([(x, 30), (x + 4, 30), (x + 2, 34 + i % 2)], "bone")
        if not BOARD[0] - 2 < x < BOARD[2] - 2:
            g.poly([(x, 18), (x + 4, 18), (x + 2, 14)], "bone")
    g.left()
    for sx, sy in ((-1, -1), (1, -1), (1, 1), (-1, 1)):                   # four jaws open in a cross
        c = lambda u, v: (18 + sx * u, 20 + sy * v)  # noqa: E731
        g.poly([c(1, 5), c(5, 1), c(18, 8), c(17, 14), c(13, 17), c(8, 18)], "stone", rough=.3)
        g.poly([c(3, 5), c(5, 3), c(13, 9), c(9, 13)], "dvio")
    g.disc(18, 20, 7, "dvio")
    g.disc(18, 20, 4, "black", flat=True)
    for sx, sy in ((-1, -1), (1, -1), (1, 1), (-1, 1)):
        for u, v in ((6, 12), (9, 14), (13, 10), (14, 6)):
            x, y = 18 + sx * u, 20 + sy * v
            g.poly([(x, y), (x - sx * 2, y), (x - sx * 2, y - sy * 2)], "bone")
    g.eye(17, 19, "vio", 3, 3)
    g.right()
    g.poly([(10, 34), (14, 22), (24, 16), (36, 20), (47, 30), (47, 38), (12, 38)], "slate", rough=.4)
    g.line([(19, 28), (24, 2)], 2, "wood")
    g.line([(35, 28), (31, 2)], 2, "wood")
    g.line([(21, 22), (33, 10)], 2, "wood")
    g.line([(33, 22), (22, 10)], 2, "wood")
    g.line([(18, 2), (40, 2)], 3, "wood")
    g.line([(39, 3), (39, 8)], 1, "iron")
    g.rect(37, 9, 41, 15, "gold")
    g.eye(38, 11, "gold", 3, 3)


def serban(g):
    rail(g, "black", "gold", 0)
    for i, x in enumerate(along(16, X0 + 7)):                             # candles stand along the hem
        L = (4, 6, 3)[i % 3]
        g.rect(x, 32, x + 2, 32 + L, "bone")
    board(g, "dvio", "gold", 5, 0)
    g.left()
    for i, h in enumerate((8, 2, 5, 11, 6)):                              # organ pipes
        x = 3 + 7 * i
        g.rect(x, h, x + 4, 30, "gold")
        g.poly([(x + 1, 24), (x + 3, 24), (x + 2, 21)], "black", line=None)
    g.poly([(6, 39), (8, 22), (18, 12), (28, 22), (30, 39)], "black")
    g.poly([(18, 15), (24, 21), (24, 29), (18, 38), (12, 29), (12, 21)], "bone", rough=.12)   # hair over the face
    for x in (15, 18, 21):
        g.line([(x, 20), (x, 33)], 1, "bone", line=None, tone=-1)
    g.poly([(14, 27), (18, 24), (22, 27), (18, 30)], "skin")
    g.right()
    g.line([(26, 39), (26, 12)], 2, "iron")                               # staff with its snuffer
    g.poly([(18, 2), (34, 2), (30, 9), (28, 14), (24, 14), (22, 9)], "iron")
    g.rect(16, 0, 36, 2, "gold")
    for x, y, h in ((14, 30, 9), (34, 27, 12), (41, 32, 7)):
        g.rect(x, y, x + 4, 38, "bone")
        g.flame(x + 2, y - 2, h - 2 if h < 9 else 7, "gold")


def herald(g):
    rail(g, "stone", "bronze", .1)
    for i, x in enumerate(along(12, X0 - 2, X0 + IN + 2)):
        for y in ((17, 18), (30, 31)):
            g.a[y[0]:y[1] + 1, x + (y[0] > 20) * 6] = g.rgba("ash.1")
    board(g, "stone", "bronze", 0, .15)
    for x in range(BOARD[0] + 2, BOARD[2], 10):
        g.a[1, x] = g.a[16, x + 4] = g.rgba("ash.1")
    g.left()
    g.poly([(18, 0), (29, 9), (7, 9)], "slate")
    g.rect(9, 9, 27, 20, "stone", rough=.2)
    g.rect(15, 11, 20, 17, "black", flat=True)
    g.eye(17, 13, "cyan", 2, 3)
    g.rect(4, 20, 32, 38, "stone", rough=.2)
    g.poly([(10, 38), (10, 27), (18, 21), (26, 27), (26, 38)], "black", flat=True)
    g.poly([(16, 25), (20, 25), (22, 33), (24, 36), (12, 36), (14, 33)], "bronze")
    g.disc(18, 37, 1, "gold")
    for y in (24, 30, 35):
        g.a[y, 5:9] = g.a[y, 28:32] = g.rgba("ash.1")
    g.right()
    g.poly([(12, 18), (28, 16), (30, 33), (12, 32)], "stone", rough=.25)  # its fist of masonry
    for i in range(4):
        g.rect(27, 13 + 6 * i, 42 - abs(i - 1) * 2, 17 + 6 * i, "stone", rough=.2)
        g.a[13 + 6 * i:18 + 6 * i, OX + 35] = g.rgba("ash.1")
    g.poly([(20, 24), (24, 20), (35, 22), (35, 27), (24, 29)], "stone", rough=.2, tone=1)   # thumb across the fingers
    g.rect(8, 13, 13, 36, "slate", rough=.3)


def ox(g):
    rail(g, "iron", "rust", .1)
    rivets(g, "steel", 11)
    m = np.zeros((H, W), bool)
    for x in along(1, X0, X0 + IN):                                       # what is left of the red paint
        if (math.sin(x * .19) + math.sin(x * .53)) > .3:
            m[17:19 - (x % 3 == 0), x] = True
    g.fill(m, "red", line=None, tone=-1)
    board(g, "iron", "rust", 4, .1)
    g.left()
    ys, xs = np.mgrid[0:H, 0:W]
    g.gear(18, 13, 14, 22, "steel", None, tooth=2)
    g.ring(18, 13, 9, 1, "grey", line=None)
    for k in (-1, 1):
        x = 18 + 9 * k
        g.line([(x, 21), (x + 6 * k, 21), (x + 6 * k, 9)], 4, "iron")
        g.rect(x + 6 * k - 3, 6, x + 6 * k + 3, 9, "steel")
    g.poly([(9, 16), (27, 16), (29, 27), (24, 38), (12, 38), (7, 27)], "iron")
    g.poly([(9, 16), (15, 16), (14, 24), (9, 22)], "red", tone=-1)
    g.poly([(21, 16), (27, 16), (27, 21), (22, 25)], "red", tone=-1)
    g.rect(17, 12, 19, 24, "black", line=None)
    g.eye(10, 24, "fire", 3, 2)
    g.eye(23, 24, "fire", 3, 2)
    g.rect(12, 29, 24, 36, "steel")
    g.rect(13, 30, 23, 35, "red" if g.rage else "fire", line=None, flat=True)
    for x in (13, 15, 17, 19, 21, 23):
        g.a[30:36, x] = g.rgba("ink.0")
    g.right()
    g.gear(28, 20, 18, 26, "steel", None, tooth=2, rough=.05)
    for r in (13, 9):
        g.ring(28, 20, r, 1, "grey", line=None, tone=-1)
    g.disc(28, 20, 5, "iron")
    g.disc(28, 20, 1, "steel")


def whale(g):
    for i, x in enumerate(along(9, X0 + 30, X0 + IN - 20)):
        if not BOARD[0] - 3 < x < BOARD[2] - 1:
            g.poly([(x, 17), (x + 3, 9), (x + 5, 17)], "glass")
    rail(g, "sand", "bone", .2)
    for x in along(1, X0 - 3, X0 + IN + 3):                               # laid bands and a white belly
        y = 30 + (math.sin(x * .16) > .2)
        g.a[y:32, x] = g.rgba("parch.5" if y == 31 else "parch.4")
        if math.sin(x * .11 + 1) > .1:
            g.a[18, x] = g.rgba("hair_blond.1")
    board(g, "sand", "glass", 7, .2)
    g.left()
    g.poly([(37, 9), (22, 7), (9, 9), (3, 14), (1, 22), (6, 25), (37, 25)], "sand", rough=.15)
    g.poly([(2, 24), (37, 24), (37, 34), (22, 35), (10, 32)], "bone")
    for i in range(4):
        g.line([(8 + 2 * i, 27 + 2 * i), (36, 27 + 2 * i)], 1, "bone", line=None, tone=-2)
    g.line([(8, 14), (35, 13)], 1, "sand", line=None, tone=-1)
    g.line([(5, 18), (24, 18)], 1, "sand", line=None, tone=-1)
    g.line([(1, 23), (27, 24)], 1, "black", line=None)
    g.disc(29, 20, 3, "sand", tone=-1)
    g.rect(28, 19, 30, 20, "black", line=None)
    g.eye(28, 19, "glass", 1, 1)
    for x, h in ((17, 5), (23, 7), (30, 9)):
        g.poly([(x, 8), (x + 3, 8 - h), (x + 5, 8)], "glass")
    g.right()
    g.poly([(8, 17), (24, 20), (24, 28), (8, 31)], "sand", rough=.2)
    g.poly([(22, 21), (30, 14), (44, 3), (47, 6), (42, 12), (46, 14), (38, 21), (36, 24), (38, 27), (46, 34), (42, 36), (45, 39), (30, 34), (22, 27)], "sand", rough=.15)
    for y1, y2 in ((21, 9), (23, 15), (25, 33), (26, 37)):
        g.line([(28, y1), (40, y2)], 1, "sand", line=None, tone=-1)


def crane(g):
    rail(g, "black", "dslate", 0)
    for i, x in enumerate(along(7, X0)):                                  # feathers
        g.poly([(x, 30), (x + 6, 30), (x + 5, 33 + i % 3), (x + 2, 36 + i % 2)], "dslate" if i % 3 == 1 else "black")
    board(g, "black", "gold", 6, 0)
    g.left()
    g.line([(30, 38), (32, 27), (24, 20), (22, 11), (27, 6)], 5, "black")
    g.poly([(17, 4), (22, 1), (30, 2), (31, 9), (24, 12), (17, 9)], "dslate")
    g.poly([(18, 5), (18, 9), (2, 17), (1, 15)], "wood")                  # beak, an old pole
    g.eye(21, 5, "gold")
    g.poly([(26, 1), (31, 0), (32, 5)], "red", tone=-1)
    g.line([(5, 16), (9, 16), (9, 19)], 1, "wood")
    g.poly([(5, 20), (13, 20), (15, 23), (3, 23)], "iron")
    g.rect(5, 23, 13, 33, "red" if g.rage else "gold")
    g.flame(9, 32, 7, "fire")
    for x in (5, 13):
        g.rect(x, 23, x, 33, "iron")
    g.rect(4, 34, 14, 35, "iron")
    g.right()
    for i, (x, y) in enumerate(((46, 2), (47, 10), (46, 18), (43, 26), (38, 33), (31, 38))):
        g.poly([(10, 18 + i), (18, 16 + 2 * i), (x, y), (x - 2, y + 5), (20, 22 + 2 * i)], "dslate" if i % 2 else "black")
    g.poly([(8, 16), (20, 14), (26, 20), (22, 29), (10, 31)], "black")
    g.line([(12, 20), (22, 19)], 1, "dslate", line=None)


def catcher(g, ):
    rail(g, "slate", "fire", .35)
    board(g, "stone", "fire", 3, .35)
    for x in along(44, X0 + 21):                                          # rope lashings with frayed ends
        for a, b in ((16, 18), (30, 32)):
            g.rect(x, a, x + 6, b, "rust")
            g.px(x + 2, a + 1, "rust.0")
            g.px(x + 5, a + 1, "rust.0")
        g.rect(x + 1, 33, x + 1, 37, "rust")
        g.rect(x + 5, 33, x + 5, 35, "rust")

    def hand(k, c):
        q = lambda p: [(c + k * x, y) for x, y in p]  # noqa: E731
        for i, (x, y0, y1) in enumerate(((-13, 9, 24), (-6, 3, 22), (1, 2, 22), (8, 5, 24))):   # cupped fingers
            g.poly(q([(x, y1), (x - 1, y0 + 5), (x + 1, y0), (x + 5, y0), (x + 6, y0 + 5), (x + 5, y1)]), "stone", rough=.25)
            g.poly(q([(x, y0 + 8), (x + 5, y0 + 8)]), "slate", line=None)
        g.poly(q([(-14, 20), (14, 20), (13, 32), (7, 38), (-8, 38), (-14, 31)]), "stone", rough=.3)
        g.poly(q([(12, 26), (19, 17), (22, 20), (17, 31), (11, 35)]), "stone", rough=.2)
        g.disc(c, 28, 4, "black")
        g.eye(c - 1, 27, "fire", 3, 3)
    g.left()
    hand(1, 16)
    g.right()
    hand(-1, 31)


def millstone(g):
    rail(g, "stone", "straw", .25)
    for x in along(6, X0, X0 + IN):                                       # straw under the beam
        g.poly([(x, 31), (x + 3, 31), (x + 1, 35 + x % 3)], "straw")
    board(g, "stone", "straw", 2, .3)
    g.left()
    g.disc(18, 20, 17, "stone", rough=.25)
    for i in range(8):
        a = i * math.pi / 4 + .3
        g.line([(18 + 6 * math.cos(a), 20 + 6 * math.sin(a)), (18 + 15 * math.cos(a + .35), 20 + 15 * math.sin(a + .35))], 1, "slate", line=None, tone=-1)
    g.disc(18, 20, 6, "slate")
    g.rect(15, 17, 21, 23, "black", flat=True)
    g.eye(16, 18, "gold", 5, 5)
    g.poly([(2, 30), (10, 34), (4, 39)], "straw")
    g.poly([(26, 34), (34, 30), (32, 39)], "straw")
    g.right()
    g.disc(20, 24, 10, "stone", rough=.25)
    g.line([(20, 24), (36, 12)], 5, "wood", rough=.3)
    g.line([(36, 14), (36, 1)], 4, "wood", rough=.2)
    g.disc(20, 24, 2, "iron")
    for i in range(5):
        g.line([(38 + i, 38), (36 + 3 * i, 24 + abs(i - 2) * 2)], 1, "straw")
    g.rect(37, 32, 44, 34, "cloth")


def winch(g):
    rail(g, "iron", "gold", 0)
    for x in along(8, X0 - 2, X0 + IN + 2):                               # hazard stripes on the rail
        for y in (17, 18, 30, 31):
            for i in range(4):
                xx = x + i + (y % 13)
                if xx < X0 + IN + 3:
                    g.a[y, xx] = g.rgba("gold.3" if y in (17, 30) else "gold.2")
    board(g, "iron", "gold", 6, 0)
    g.left()
    g.poly([(4, 39), (12, 24), (24, 24), (32, 39), (26, 39), (18, 30), (10, 39)], "iron")
    g.disc(18, 18, 16, "iron")
    g.ring(18, 18, 16, 3, "gold", rough=.15)
    for i in range(8):
        a = i * math.pi / 4
        g.px(round(18 + 14.5 * math.cos(a)), round(18 + 14.5 * math.sin(a)), "ink.0")
    for y in (9, 13, 17, 21, 25):
        w = 8 if y in (9, 25) else 11
        for x in range(18 - w, 18 + w, 5):
            g.rect(x, y, x + 3, y + 1, "steel")
    g.disc(18, 18, 4, "gold")
    g.disc(18, 18, 1, "iron")
    g.right()
    g.line([(10, 36), (40, 4)], 4, "gold", rough=.15)
    for t in (.25, .5, .75):
        x, y = 10 + 30 * t, 36 - 32 * t
        g.line([(x - 1, y - 2), (x + 2, y + 1)], 2, "iron", line=None)
    g.chain(40, 6, 40, 17)
    g.rect(37, 19, 43, 23, "gold")
    g.poly([(39, 24), (42, 24), (44, 29), (43, 35), (37, 38), (31, 35), (30, 30), (33, 31), (36, 34), (40, 32), (40, 29)], "steel")


def tailor(g):
    rail(g, "glass", "crim", .05)
    for x in along(4, X0, X0 + IN):                                       # a tape measure along the bottom
        g.a[30, x:x + 4] = g.a[31, x:x + 4] = g.rgba("gold.3")
        g.a[31, x] = g.rgba("ink.1")
        if (x - X0) % 16 == 4:
            g.a[30, x] = g.rgba("ink.1")
    board(g, "cloth", "gold", -5, .1)
    for x in range(BOARD[0] + 8, BOARD[2] - 8, 5):
        g.a[15, x:x + 3] = g.rgba("gold.4")
    g.left()
    for x0, y0, x, y, c in ((18, 16, 3, 5, "gold"), (18, 16, 10, 1, "steel"), (18, 16, 19, 0, "gold"), (18, 16, 28, 2, "steel"), (18, 16, 34, 8, "gold")):
        g.line([(x0, y0), (x, y + 1)], 1, "steel")
        g.disc(x, y + 1, 1, c)
    g.disc(18, 19, 11, "cloth", ry=9)
    for x in (12, 18, 24):
        g.line([(18, 11), (x, 27)], 1, "cloth", line=None, tone=-1)
    g.line([(11, 20), (15, 20)], 1, "bone", line=None)
    g.line([(21, 20), (25, 20)], 1, "bone", line=None)
    g.eye(12, 19, "gold", 2, 3)
    g.eye(22, 19, "gold", 2, 3)
    g.poly([(5, 39), (8, 30), (18, 27), (28, 30), (31, 39)], "cloth", tone=-1)
    g.poly([(14, 39), (16, 29), (20, 29), (22, 39)], "glass")
    for y in (31, 34, 37):
        g.px(9 + (37 - y) // 3, y, "gold.4")
        g.px(27 - (37 - y) // 3, y, "gold.4")
    g.right()
    g.ring(15, 13, 6, 2, "cloth")
    g.ring(15, 33, 6, 2, "cloth")
    g.poly([(19, 16), (23, 20), (47, 31), (45, 35), (22, 27)], "steel")
    g.poly([(19, 30), (23, 26), (47, 12), (45, 9), (22, 19)], "glass")
    g.disc(24, 23, 2, "gold")


def crypt(g):
    rail(g, "wood", "steel", .3)
    bands(g, "iron", 44)
    board(g, "wood", "ice", 7, .3)
    for x in range(BOARD[0] + 7, BOARD[2] - 6):                           # snow
        d = 1 + (math.sin(x * .33) + math.sin(x * .13) > .4)
        g.a[0:d, x] = g.rgba("parch.5")
        g.a[d, x] = g.rgba("frost.2")
    g.left()
    g.poly([(12, 1), (24, 1), (32, 12), (26, 39), (10, 39), (4, 12)], "wood", rough=.35)
    g.poly([(14, 5), (22, 5), (28, 13), (23, 35), (13, 35), (8, 13)], "dwood", rough=.2)
    g.rect(16, 6, 19, 34, "iron")
    g.rect(9, 13, 26, 16, "iron")
    g.disc(18, 14, 3, "steel")
    g.eye(17, 13, "gold", 2, 2)
    for x, y in ((11, 14), (24, 14), (17, 8), (17, 31)):
        g.px(x, y, "steel.3")
    g.line([(11, 0), (25, 0)], 2, "glass", line=None)
    g.right()
    g.line([(8, 36), (34, 13)], 3, "wood", rough=.2)
    g.poly([(29, 11), (36, 19), (46, 11), (47, 3), (44, 0), (36, 2)], "steel", rough=.12)
    g.line([(34, 15), (43, 5)], 1, "steel", line=None, tone=-1)
    g.poly([(18, 39), (24, 31), (34, 28), (43, 32), (47, 39)], "glass")
    g.poly([(26, 39), (30, 35), (38, 34), (42, 39)], "slate")


def sluice(g):
    rail(g, "brick", "moss", .1)
    for i, x in enumerate(along(10, X0 - 3, X0 + IN + 3)):
        g.a[17:19, x] = g.rgba("rust.0")
        g.a[30:32, min(W - 1, x + 5)] = g.rgba("rust.0")
    for i, x in enumerate(along(29, X0 + 8)):
        g.line([(x, 31), (x + 6, 34), (x + 4, 38)], 2, "wood")
        g.rect(x + 9, 30, x + 14, 31, "moss")
    board(g, "wood", "moss", 4, .3)
    g.left()
    g.rect(5, 3, 31, 31, "brick", rough=.1)
    for j, y in enumerate(range(8, 31, 5)):
        g.a[y, 5:32] = g.rgba("rust.0")
        for x in range(9 + 4 * (j % 2), 32, 8):
            g.a[y - 4:y, x] = g.rgba("rust.0")
    g.ring(18, 17, 11, 2, "bronze")
    for i in range(4):
        a = i * math.pi / 4
        g.line([(18 - 10 * math.cos(a), 17 - 10 * math.sin(a)), (18 + 10 * math.cos(a), 17 + 10 * math.sin(a))], 2, "bronze")
    g.disc(18, 17, 3, "gold")
    g.poly([(3, 2), (16, 2), (12, 6), (8, 5), (6, 10), (3, 8)], "moss")
    for p in (((8, 30), (3, 35), (5, 39)), ((15, 30), (13, 39)), ((22, 30), (25, 35), (23, 39)), ((29, 30), (34, 34), (33, 39))):
        g.line(p, 3, "wood", rough=.2)
    g.right()
    g.rect(12, 4, 16, 38, "wood", rough=.3)
    g.rect(38, 4, 42, 38, "wood", rough=.3)
    g.rect(10, 1, 44, 5, "wood", rough=.3)
    g.rect(17, 9, 37, 25, "steel", rough=.15)
    g.rect(26, 5, 28, 14, "iron")
    for x in (19, 35):
        for y in (11, 23):
            g.px(x, y, "ink.0")
    g.poly([(17, 28), (22, 26), (27, 28), (32, 26), (37, 28), (37, 38), (17, 38)], "teal", tone=-1)
    g.line([(19, 31), (26, 31)], 1, "teal", line=None, tone=1)
    g.line([(27, 35), (34, 35)], 1, "teal", line=None, tone=1)


def conductor(g):
    rail(g, "black", "navy", 0)
    board(g, "bone", "navy", 0, .06)                                      # a sheet of music
    for i, x in enumerate(along(21, X0 + 9)):
        y = 34 + (i % 2)
        g.line([(x + 3, 30), (x + 3, y)], 1, "navy")
        g.disc(x + 2, y + 1, 1, "navy", ry=1)
        if i % 3 == 0:
            g.line([(x + 3, 32), (x + 7, 33)], 1, "navy")
    g.left()

    def hood(x, y, s, r="navy"):
        q = lambda p: [(x + a * s, y + b * s) for a, b in p]  # noqa: E731
        g.poly(q([(0, -10), (7, -6), (9, 4), (6, 10), (-6, 10), (-9, 4), (-7, -6)]), r)
        g.poly(q([(0, -5), (4, -2), (4, 5), (0, 8), (-4, 5), (-4, -2)]), "black", flat=True)
    hood(6, 9, .7, "dvio")
    hood(30, 9, .7, "dvio")
    hood(6, 31, .65, "dvio")
    hood(30, 31, .65, "dvio")
    hood(18, 21, 1.15, "navy")
    g.eye(15, 19, "vio", 2, 2)
    g.eye(20, 19, "vio", 2, 2)
    g.disc(18, 25, 1, "red", ry=2, tone=-1)
    g.right()
    for i in range(4):                                                    # staff lines swept by the baton
        g.line([(8, 10 + 6 * i), (22, 7 + 6 * i), (34, 10 + 6 * i), (47, 6 + 6 * i)], 1, "gold")
    g.line([(14, 36), (45, 4)], 2, "bone")
    g.poly([(8, 39), (12, 31), (18, 29), (21, 33), (17, 39)], "black")
    g.poly([(12, 33), (17, 30), (20, 33), (16, 37)], "skin")
    for x, y in ((26, 30), (36, 27)):
        g.disc(x, y, 3, "navy", ry=2)
        g.rect(x + 3, y - 12, x + 3, y, "navy")
    g.line([(29, 18), (39, 15)], 2, "navy")


def bell(g):
    rail(g, "gold", "gold", .08)
    rivets(g, "dgold", 14)
    board(g, "gold", "dgold", 6, .08)
    for x, y in ((60, 2), (61, 3), (60, 4), (62, 5), (190, 15), (189, 14), (190, 13), (188, 12)):
        g.a[y, x] = g.rgba("gold.0")

    def shape(c, y0, s, leg=True):
        q = lambda p: [(c + x * s, y0 + y * s) for x, y in p]  # noqa: E731
        if leg:
            for k in (-1, 1):
                for u, v in ((10, 17), (5, 13)):
                    g.line(q([(k * u, 23), (k * v, 25), (k * v, 34)]), 3, "dgold")
        g.poly(q([(-2, -3), (2, -3), (2, 2), (-2, 2)]), "dgold")
        g.poly(q([(-5, 1), (5, 1), (9, 6), (10, 17), (14, 22), (14, 26), (-14, 26), (-14, 22), (-10, 17), (-9, 6)]), "gold", rough=.06)
        g.poly(q([(-11, 18), (11, 18)]), "dgold", line=None)
        g.poly(q([(-9, 7), (9, 7)]), "dgold", line=None)
    g.left()
    shape(18, 5, 1.0)
    g.poly([(8, 13), (13, 11), (11, 16), (15, 19), (10, 22), (8, 18)], "black", flat=True)
    g.eye(13, 28, "vio", 2, 2)
    g.eye(22, 28, "vio", 2, 2)
    g.right()
    for r in (18, 13, 8):                                                 # a stroke without a sound: broken rings
        ys, xs = np.mgrid[0:H, 0:W]
        dx, dy = xs - OX - 8, ys - 24
        d, a = np.hypot(dx, dy), np.degrees(np.arctan2(dy, dx))
        g.fill((abs(d - r) < 1.2) & (abs(a) < 62) & ((a // 9) % 4 != 1) & (dx > 4), "gold")
    shape(37, 6, .8, False)
    g.poly([(35, 27), (39, 27), (37, 34)], "black", flat=True)


def veil(g):
    for i, x in enumerate(along(8, X0 - 2, X0 + IN - 4)):                 # the hem, falling in folds
        g.poly([(x, 30), (x + 7, 30), (x + 7, 34 + (i * 5) % 4), (x + 4, 38 - (i * 3) % 4), (x, 35 + i % 3)], "navy" if i % 2 else "dslate")
    rail(g, "dslate", "ice", .05)
    board(g, "dslate", "ice", -4, .05)
    g.left()
    g.poly([(4, 4), (12, 0), (24, 0), (32, 4), (35, 30), (31, 39), (26, 35), (20, 39), (14, 36), (8, 39), (1, 31)], "grey")
    g.poly([(2, 24), (35, 24), (35, 31), (31, 39), (26, 35), (20, 39), (14, 36), (8, 39), (1, 31)], "navy", line=None)
    for x0, x1 in ((9, 5), (27, 31), (12, 10), (24, 27)):
        g.line([(x0, 4), (x1, 34)], 1, "dslate", line=None, tone=-1)
    g.poly([(18, 4), (24, 19), (18, 35), (12, 19)], "ice")
    g.poly([(18, 8), (22, 19), (18, 31), (14, 19)], "black", flat=True)
    for x, y in ((18, 12), (16, 18), (20, 16), (18, 25), (20, 22)):
        g.px(x, y, "frost.2")
    g.eye(17, 19, "ice", 2, 2)
    g.right()
    g.poly([(8, 16), (22, 9), (46, 1), (40, 11), (47, 16), (38, 21), (46, 29), (35, 30), (36, 39), (22, 33), (8, 32)], "navy")
    g.poly([(8, 16), (22, 11), (36, 9), (30, 16), (34, 21), (27, 24), (28, 30), (8, 30)], "grey")
    for a, b in (((10, 19), (30, 13)), ((10, 23), (29, 20)), ((10, 27), (26, 27))):
        g.line([a, b], 1, "dslate", line=None)
    for x, y in ((39, 6), (42, 26), (32, 34), (38, 17)):
        g.px(x, y, "frost.2")


def velkar(g):
    rail(g, "bone", "cyan", .12)
    for x in along(16, X0 + 4):                                           # ribs clasp the bar
        g.poly([(x, 15), (x + 3, 15), (x + 4, 19), (x - 1, 19)], "bone")
        g.poly([(x - 1, 29), (x + 4, 29), (x + 3, 34), (x + 1, 36), (x, 33)], "bone")
    board(g, "bronze", "cyan", 6, .25)
    g.left()
    g.line([(5, 30), (4, 39)], 2, "iron")
    g.poly([(8, 13), (28, 13), (30, 21), (26, 28), (24, 29), (24, 35), (12, 35), (12, 29), (10, 28), (6, 21)], "bone", rough=.1)
    g.poly([(5, 14), (3, 3), (9, 8), (12, 1), (18, 7), (24, 1), (27, 8), (33, 3), (31, 14)], "bronze", rough=.3)
    g.rect(5, 12, 31, 15, "bronze", tone=-1)
    g.eye(17, 9, "cyan", 2, 3)
    g.poly([(10, 19), (16, 21), (15, 25), (10, 24)], "black", flat=True)
    g.poly([(26, 19), (20, 21), (21, 25), (26, 24)], "black", flat=True)
    g.eye(12, 22, "cyan")
    g.eye(22, 22, "cyan")
    g.poly([(18, 25), (17, 28), (19, 28)], "black", line=None)
    for x in (14, 16, 18, 20, 22):
        g.a[31:35, x] = g.rgba("parch.0")
    g.right()
    g.chain(12, 34, 25, 38, "iron")
    q = lambda p: [(30 + x, 4 + y) for x, y in p]  # noqa: E731
    g.poly(q([(-2, -4), (2, -4), (2, 1), (-2, 1)]), "iron")
    g.poly(q([(-6, 0), (6, 0), (10, 6), (11, 18), (16, 25), (16, 30), (-16, 30), (-16, 25), (-11, 18), (-10, 6)]), "bronze", rough=.25)
    g.poly(q([(-12, 20), (12, 20)]), "bronze", line=None, tone=-1)
    g.poly(q([(-10, 7), (10, 7)]), "bronze", line=None, tone=1)
    c = "red" if g.rage else "cyan"
    g.line(q([(3, 1), (0, 7), (4, 12), (0, 18), (3, 24), (1, 29)]), 1, c, line="ink.0")
    g.disc(30, 36, 2, "iron")


# id: (frame, fill ramp, 8 px fill pattern, pip gem)
# pattern rows are the 7 fill rows: digits = tone 0..3 of the ramp; the first and last row are the common light and shade
BARS = {
    "bandit_king_bran": (bran, "red", ["33333333", "22222222", "22122212", "21222122", "22122212", "11111111", "00000000"], "gold"),
    "cog_queen_clocara": (clocara, "gold", ["33333333", "22222222", "22212221", "22112211", "21112111", "11111111", "00000000"], "fire"),
    "mirror_queen_isera": (isera, "rose", ["33333333", "22322223", "23222232", "32222322", "22223222", "11121111", "11111111"], "crim"),
    "silent_king_orvin": (orvin, "ice", ["33333333", "22232222", "22322222", "23222122", "22221222", "11111111", "00000000"], "cyan"),
    "bog_matron_hessa": (hessa, "moss", ["33333333", "22222222", "22322222", "22222232", "21222222", "11111111", "00000000"], "green"),
    "devourer_amur": (amur, "vio", ["33333333", "22222222", "22122222", "21112221", "22122211", "11111111", "00000000"], "gold"),
    "archbishop_serban": (serban, "gold", ["33333333", "22322222", "22322222", "22222222", "22222222", "11111111", "00000000"], "vio"),
    "herald_of_silence": (herald, "bronze", ["33333333", "22222222", "12222222", "21111111", "22221222", "11111111", "00000000"], "cyan"),
    "sawmill_ox": (ox, "fire", ["33333333", "22232222", "23222322", "22222232", "12221222", "11111111", "00000000"], "red"),
    "dune_whale": (whale, "sand", ["33333333", "22222222", "23322222", "32233223", "22222332", "11111111", "00000000"], "blue"),
    "ferry_crane": (crane, "blue", ["33333333", "22222222", "22112222", "21221221", "12222112", "11111111", "00000000"], "gold"),
    "pit_catcher": (catcher, "rust", ["33333333", "22222222", "12221222", "21222122", "22122212", "11111111", "00000000"], "fire"),
    "velkar": (velkar, "cyan", ["33333333", "22322222", "23222232", "22222322", "22222222", "11111111", "00000000"], "vio"),
    "rift_millstone": (millstone, "straw", ["33333333", "23222322", "22322232", "22232223", "22322232", "11111111", "00000000"], "gold"),
    "rift_winch": (winch, "gold", ["33333333", "22221111", "12222111", "11222211", "11122221", "11111111", "00000000"], "fire"),
    "rift_mirror_tailor": (tailor, "crim", ["33333333", "22222222", "22122122", "22222222", "12212212", "11111111", "00000000"], "gold"),
    "rift_crypt_warden": (crypt, "blue", ["33333333", "22222222", "22322222", "22222223", "22222222", "11111111", "00000000"], "ice"),
    "rift_sluice_root": (sluice, "teal", ["33333333", "22222222", "22332222", "23223223", "32222332", "11111111", "00000000"], "green"),
    "rift_choir_conductor": (conductor, "vio", ["33333333", "22222222", "11111111", "22222222", "11111111", "22222222", "00000000"], "gold"),
    "rift_tongueless_bell": (bell, "gold", ["33333333", "22322222", "23222222", "22222322", "22223222", "11111111", "00000000"], "vio"),
    "rift_veil_fold": (veil, "navy", ["33333333", "22222222", "22232222", "22222222", "32222222", "11111311", "00000000"], "ice"),
}


def frame(pal, boss, rage=False) -> Image.Image:
    g = Art(pal, rage)
    BARS[boss][0](g)
    if rage:                                   # the whole bar smoulders
        m = g.a[..., 3] > 0
        p = np.pad(m, 1)
        o = (p[:-2, 1:-1] | p[2:, 1:-1] | p[1:-1, :-2] | p[1:-1, 2:]) & ~m
        g.a[o] = pal.rgba("hp.2", 190)
    return Image.fromarray(g.a, "RGBA")


def tile(pal, ramp, rows, n, edge=False) -> Image.Image:
    a = np.zeros((H, n, 4), np.uint8)
    for j, row in enumerate(rows):
        for x in range(n):
            a[FILL_TOP + j, x] = pal.rgba(R[ramp][min(3, int(row[x % len(row)]) + edge)], 255)
    return Image.fromarray(a, "RGBA")


PLAIN = ["3", "2", "2", "2", "2", "1", "0"]


def pip(pal, metal, gem, lit) -> Image.Image:
    a = np.zeros((H, 7, 4), np.uint8)
    ys, xs = np.mgrid[0:H, 0:7]
    d = np.abs(xs - 3) + np.abs(ys - 18)
    lt = (xs - 3) + (ys - 18) <= 0
    a[21:28, 3] = pal.rgba("ink.0", 190 if lit else 120)
    a[d == 3] = pal.rgba("ink.0", 255)
    m = R[metal] if lit else R["iron"]
    a[(d == 2) & lt], a[(d == 2) & ~lt] = pal.rgba(m[3], 255), pal.rgba(m[1], 255)
    c = R[gem] if lit else R["black"]
    a[d == 1] = pal.rgba(c[2], 255)
    a[17, 3] = a[18, 2] = pal.rgba(c[3], 255)
    a[18, 3] = pal.rgba("parch.5" if lit else c[3], 255)
    return Image.fromarray(a, "RGBA")


def build(pal) -> dict:
    """glyph name -> image, all on the canvas height H."""
    out = {}
    for boss, (_, ramp, rows, gem) in BARS.items():
        n = f"hud.bossbar.{boss}."
        out[n + "frame"], out[n + "frame_enrage"] = frame(pal, boss), frame(pal, boss, True)
        for r in RUNS:
            out[f"{n}fill_{r}"] = tile(pal, ramp, rows, r)
        out[n + "edge"] = tile(pal, ramp, PLAIN, 1, True)
        out[n + "pip"], out[n + "pip_spent"] = pip(pal, "gold", gem, True), pip(pal, "gold", gem, False)
    for key, ramp in (("trail", "bone"), ("shield", "cyan"), ("enrage", "crim")):
        for r in RUNS:
            out[f"hud.bossbar.{key}_{r}"] = tile(pal, ramp, PLAIN, r)
    out["hud.bossbar.enrage_edge"] = tile(pal, "crim", PLAIN, 1, True)
    return out
