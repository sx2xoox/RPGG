"""pack.png - the RESONA emblem: the cracked First Toll inside a gold-rimmed medallion, with
resonance rings radiating from it.

Authored as 64x64 pixel art (light from the top-left, palette colors only) and exported at x2
(128x128) so the pixel density matches the rest of the UI. Shapes are hand-specified (bell profile
table, crack path, shard positions); only the medallion rim and field banding are computed.
"""
from __future__ import annotations

import math

import numpy as np
from PIL import Image

from .draw import Canvas, upscale

N = 64
CX, CY = 31.5, 31.5          # medallion centre (between pixels -> perfectly symmetric circles)

# bell half-widths per row: span x in [32-hw, 31+hw]
BELL = {
    11: 4, 12: 6, 13: 7, 14: 8, 15: 8, 16: 8, 17: 8, 18: 8, 19: 9, 20: 9, 21: 9, 22: 9, 23: 9,
    24: 10, 25: 10, 26: 10, 27: 10, 28: 11, 29: 11, 30: 11, 31: 12, 32: 12, 33: 13, 34: 13,
    35: 14, 36: 15, 37: 16, 38: 17, 39: 18, 40: 18, 41: 18, 42: 17,
}
LIP_ROWS = (39, 40, 41, 42)
BAND_ROW = 18                # engraved shoulder band

# crown loop (canon) above the shoulder, rows 6..10, centred on x 31/32; '#' metal, 'o' outline
CROWN = [
    "...oooooo...",
    "..o######o..",
    ".o##oooo##o.",
    ".o#o....o#o.",
    ".o#o....o#o.",
]
CROWN_X0, CROWN_Y0 = 26, 6

# crack: list of (x, y) core pixels from the lip upward (hand placed zig-zag)
CRACK = [(36, 42), (36, 41), (35, 40), (35, 39), (36, 38), (37, 37), (37, 36), (36, 35), (35, 34),
         (35, 33), (34, 32), (34, 31), (35, 30), (36, 29), (36, 28), (35, 27), (34, 26), (34, 25),
         (33, 24), (33, 23)]
CRACK_BRANCH = [(35, 30), (36, 31), (37, 31), (38, 32)]

# floating shards escaping the crack (top-left pixel, rows)
SHARDS = [
    (44, 21, [".a.", "abc", "bcd", ".d."]),
    (46, 13, ["a.", "bc"]),
]


RIM = ["gold.1", "gold.2", "gold.3", "gold.4", "gold.5"]


def _rim_tone(x, y, bias=0):
    ang = math.atan2(y - CY, x - CX)
    lit = (math.cos(ang - math.radians(-135)) + 1) / 2      # 1 = facing the top-left light
    return min(4, max(0, int(lit * 4.999) + bias))


def _field(cv: Canvas):
    for y in range(N):
        for x in range(N):
            d = math.hypot(x - CX, y - CY)
            if d > 31.0:
                continue
            if d > 29.9:
                cv.px(x, y, "ink.1")
            elif d > 28.9:
                cv.px(x, y, RIM[_rim_tone(x, y)])            # outer half of the rim
            elif d > 27.7:
                cv.px(x, y, RIM[_rim_tone(x, y, 1)])         # inner half, one step brighter (rounded)
            elif d > 26.7:
                # engraved inner edge: the bevel faces away from the light where the rim is lit
                cv.px(x, y, "ink.0" if _rim_tone(x, y) >= 2 else "gold.0")
            else:
                dg = math.hypot(x - 31.5, (y - 29.5) * 1.08)
                if dg < 15.5:
                    cv.px(x, y, "cyan.1")
                elif dg < 21.0:
                    cv.px(x, y, "cyan.0")
                elif d < 25.0:
                    cv.px(x, y, "ink.2")
                else:
                    cv.px(x, y, "ink.1")


def _rings(cv: Canvas):
    """Sound-wave arcs left and right of the bell."""
    for radius, col in ((18.5, "cyan.3"), (22.5, "cyan.2")):
        for y in range(N):
            for x in range(N):
                d = math.hypot(x - 31.5, y - 29.5)
                if abs(d - radius) >= 0.5:
                    continue
                ang = math.degrees(math.atan2(y - 29.5, x - 31.5))
                a = abs(ang) if x >= 32 else 180 - abs(ang)
                if a < 36:            # arcs span +-36 degrees around the horizontal
                    cv.px(x, y, col)


def _bell(cv: Canvas):
    body = np.zeros((N, N), dtype=bool)
    for y, hw in BELL.items():
        body[y, 32 - hw:32 + hw] = True
    # shading: lambert on a vertical cylinder, light from the upper left and slightly in front
    ramp = ["gold.0", "gold.1", "gold.2", "gold.3", "gold.4", "gold.5"]
    lx, lz = -0.80, 0.60
    for y, hw in BELL.items():
        for x in range(32 - hw, 32 + hw):
            nx = (x + 0.5 - 32) / hw
            nz = math.sqrt(max(0.0, 1 - nx * nx))
            lum = max(0.0, lx * nx + lz * nz)
            lum += 0.10 * (1 - (y - 11) / 31.0) - 0.05     # shoulder catches more light than the flare
            if y in LIP_ROWS:
                lum += {39: 0.12, 40: 0.04, 41: -0.02, 42: -0.12}[y]
            idx = min(5, max(1, int(lum * 5.4)))
            cv.px(x, y, ramp[idx])
    # specular streak (vertical, upper-left of the body)
    for y in range(14, 34):
        hw = BELL[y]
        x = 32 - hw + max(2, hw // 3)
        cv.px(x, y, "gold.5")
    # engraved shoulder band: dark groove + lit lower lip
    hw = BELL[BAND_ROW]
    for x in range(32 - hw + 1, 32 + hw - 1):
        cv.px(x, BAND_ROW, "gold.1")
    hw = BELL[BAND_ROW + 1]
    for x in range(32 - hw + 1, 32 + hw - 2):
        nx = (x + 0.5 - 32) / hw
        if nx < 0.3:
            cv.px(x, BAND_ROW + 1, "gold.5" if nx < -0.2 else "gold.4")
    # lip: groove above the band
    hw = BELL[38]
    for x in range(32 - hw + 1, 32 + hw - 1):
        cv.px(x, 38, "gold.1")
    # reflected resonance light on the right rim
    for y, hw in BELL.items():
        if 20 <= y <= 41:
            cv.px(31 + hw - 1, y, "cyan.2")
    # outline (selective: ink everywhere outside the body)
    _outline(cv, body)
    # crown
    for j, row in enumerate(CROWN):
        for i, ch in enumerate(row):
            X, Y = CROWN_X0 + i, CROWN_Y0 + j
            if ch == "o":
                cv.px(X, Y, "ink.1")
            elif ch == "#":
                cv.px(X, Y, "gold.4" if i < 6 and j < 3 else ("gold.3" if i < 8 else "gold.2"))
    # crown sits on the shoulder: shade the join
    for x in range(28, 36):
        cv.px(x, 11, "gold.2" if x > 31 else "gold.3")
    # clapper under the lip
    clapper = [
        ".oooo.",
        "oabbco",
        "obbcco",
        ".oooo.",
    ]
    cmap = {"o": "ink.1", "a": "bronze.3", "b": "bronze.2", "c": "bronze.1"}
    for j, row in enumerate(clapper):
        for i, ch in enumerate(row):
            if ch != ".":
                cv.px(29 + i, 43 + j, cmap[ch])
    # lip underside shadow line
    for x in range(32 - 16, 32 + 16):
        if cv.a[43, x, 3] == 0:
            cv.px(x, 43, "ink.1")


def _outline(cv: Canvas, mask: np.ndarray):
    pad = np.pad(mask, 1)
    near = pad[:-2, 1:-1] | pad[2:, 1:-1] | pad[1:-1, :-2] | pad[1:-1, 2:]
    ys, xs = np.nonzero(near & ~mask)
    for y, x in zip(ys, xs):
        cv.px(x, y, "ink.1")


def _crack(cv: Canvas):
    for x, y in CRACK + CRACK_BRANCH:
        cv.px(x, y, "cyan.5")
    # glow halo: left side darkened edge (split metal), right side cyan bleed
    core = set(CRACK + CRACK_BRANCH)
    for x, y in core:
        if (x - 1, y) not in core:
            cv.px(x - 1, y, "ink.1" if y % 3 else "gold.0")
        if (x + 1, y) not in core:
            cv.px(x + 1, y, "cyan.3")
    # crack mouth chips out of the lip
    for x, y, c in ((35, 42, "ink.1"), (37, 42, "ink.1"), (36, 43, "cyan.4")):
        cv.px(x, y, c)


def _shards(cv: Canvas):
    ramp = {"a": "cyan.5", "b": "cyan.4", "c": "cyan.3", "d": "cyan.2"}
    for x0, y0, rows in SHARDS:
        solid = set()
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != ".":
                    solid.add((x0 + i, y0 + j))
        for (x, y) in solid:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                if (x + dx, y + dy) not in solid:
                    cv.px(x + dx, y + dy, "ink.1")
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != ".":
                    cv.px(x0 + i, y0 + j, ramp[ch])


def build(pal) -> Image.Image:
    cv = Canvas(N, N, pal)
    _field(cv)
    _rings(cv)
    _bell(cv)
    _crack(cv)
    _shards(cv)
    return cv.image()


def generate(ctx):
    art = build(ctx.palette)
    ctx.gen_images["emblem"] = art
    ctx.used_gen.add("emblem")
    ctx.put_png("pack.png", upscale(art, 2))
    ctx.add_preview("emblem", "pack.png (64px art, x2)", art)
