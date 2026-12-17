"""Legendary weapon designs (batch A) for the 3D voxel models - see weapons_a_3d.py.

Canvas frame: d = x - y along the weapon (grip bottom-left -> tip top-right), t = x + y across it.
40x40 px greatswords (20 units), 36x36 px bows (18 units). Light from the top-left: small t is lit.
"""
from __future__ import annotations

import math

from wpn_canvas import Canvas


def blade(c, d0, d1, t_lo, t_hi, taper, shade, axis=None):
    """Blade from d0 to d1 across t_lo..t_hi, narrowing to the axis over the last `taper` diagonals."""
    axis = (t_lo + t_hi) / 2 if axis is None else axis
    for y in range(c.h):
        for x in range(c.w):
            d, t = x - y, x + y
            if not d0 <= d <= d1:
                continue
            lo, hi = t_lo, t_hi
            if d > d1 - taper:
                f = (d1 - d) / taper
                lo = axis - (axis - t_lo) * f - 0.5
                hi = axis + (t_hi - axis) * f + 0.5
            if lo <= t <= hi:
                k = shade(d, t)
                if k:
                    c.set(x, y, k)


def region(c, pred, key):
    for y in range(c.h):
        for x in range(c.w):
            k = pred(x - y, x + y, x, y)
            if k:
                c.set(x, y, key if key else k)


def path(c, pts, key):
    for a, b in zip(pts, pts[1:]):
        c.line(a[0], a[1], b[0], b[1], key)


def dt(d, t):
    """(d, t) -> (x, y)."""
    return (d + t) // 2, (t - d) // 2


# =============================================================================== first_toll
FIRST_TOLL_KEYS = {
    "A": "physical.2", "B": "steel.3", "C": "steel.2", "D": "steel.1", "E": "steel.0",
    "r": "cyan.4", "R": "cyan.3", "y": "gold.4",
    "g": "gold.5", "h": "gold.4", "i": "gold.3", "j": "gold.2", "k": "gold.1", "K": "gold.0",
    "w": "leather.2", "W": "leather.1", "X": "leather.0",
    "c": "cyan.5", "n": "cyan.3", "N": "cyan.2",
}


def first_toll():
    """First Toll: a broad steel greatsword split by a gold-mended crack that still glows with the
    first note (cyan); the guard is a cracked gold bell, mouth toward the hand; gold-bell pommel gem."""
    c = Canvas(FIRST_TOLL_KEYS, 40, 40)

    def sh(d, t):
        if t <= 35:
            return "A"
        if t <= 38:
            return "B"
        if t == 39:
            return "C"
        if t <= 42:
            return "D"
        return "E"
    blade(c, -9, 35, 35, 43, 9, sh, axis=39)
    # gold-mended crack, jagged across the ridge, glowing core
    crack = [(-8, 39), (-4, 37), (0, 41), (4, 38), (8, 40), (12, 37), (15, 39), (18, 38)]
    pts = [dt(d, t) for d, t in crack]
    path(c, pts, "r")
    for (x, y) in pts[1:-1]:
        c.set(x + 1, y, "y")
    c.set(*dt(18, 38), "R")
    # the bell guard: crown at the blade root, flaring to a heavy lip toward the grip
    def bell(d, t, x, y):
        if not -17 <= d <= -9:
            return None
        half = 3 + (-9 - d) * 0.9
        if d <= -16:
            half = 11
        if abs(t - 39) > half:
            return None
        if d <= -16:                                  # lip
            return "h" if t < 36 else ("k" if t > 43 else "j")
        rel = (t - 39) / max(half, 1)
        if rel < -0.6:
            return "g"
        if rel < -0.1:
            return "h"
        if rel < 0.4:
            return "i"
        if rel < 0.8:
            return "j"
        return "k"
    region(c, bell, None)
    # the crack through the bell, from the lip upward
    path(c, [dt(-17, 41), dt(-14, 40), dt(-12, 42), dt(-10, 41)], "K")
    # grip: dark leather with gold ferrules
    region(c, lambda d, t, x, y: ("W" if (d % 4 == 0 or t >= 40) else "w") if -28 <= d <= -18 and 37 <= t <= 41 else None, None)
    region(c, lambda d, t, x, y: ("h" if t <= 38 else "k") if d in (-19, -18, -28, -27) and 36 <= t <= 42 else None, None)
    # pommel: little gold bell cradling a resonance gem
    def pommel(d, t, x, y):
        r = math.hypot((d + 32) * 0.7, (t - 39) * 0.7)
        if r > 4.2:
            return None
        if r < 1.8:
            return "c" if t < 39 else ("n" if t < 41 else "N")
        return "h" if t < 38 else ("i" if t < 41 else "k")
    region(c, pommel, None)
    return [c.outlined()]


def first_toll_depth(k):
    return {"A": 0.25, "E": 0.25, "B": 0.5, "D": 0.5, "C": 0.75, "r": 0.6, "R": 0.6, "y": 0.6,
            "g": 1.75, "h": 1.75, "i": 1.75, "j": 1.75, "k": 1.75, "K": 1.5,
            "w": 0.75, "W": 0.75, "X": 0.75, "c": 1.5, "n": 1.5, "N": 1.5}.get(k, 0.5)


LEGENDARIES = {
    "first_toll": dict(kind="sword", draw=first_toll, depth=first_toll_depth, origin=(-0.25, -0.25), grip=(4, 4),
                       hand_scales={"firstperson_righthand": 0.56},
                       comment="First Toll (legendary greatsword): gold-mended glowing crack, cracked bell guard."),
}
