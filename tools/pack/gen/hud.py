"""RESONA HUD kit (part A): resource bars, skill bar, status frames, top HUD, toasts, nameplates, HUD numerals.

Every piece is drawn with master-palette colours only, light from the top-left, 1 px ink outlines.
Images are registered as generator images ``hud/<id>`` and declared as glyphs in
resourcepack/glyphs/hud.yml, which is *generated* from CATALOG below
(``python3 tools/pack/hud_catalog.py``) so that names, sources and ascents have one source of truth.

Alignment model (see docs/ART.md "HUD layout"): pieces that stack on top of each other share one
canvas height and one ascent per group, so the HUD module only has to manage horizontal pen
positions. E.g. every resource-bar piece (frame, fill runs, edge, shield) is a 9 px tall canvas whose
fill pixels sit on rows 2..6, all with the same ascent; fills are simply drawn after the frame.

Horizontal fills use run glyphs of width 1, 2, 4, 8, 16, 32, 64 (and 128 for the boss bar): any
fill width is a sum of at most 7-8 runs. A glyph's advance is (right-most opaque column + 1) + 1,
so a run of width n advances n + 1: follow every run with Space -1 to keep the fill contiguous.
"""
from __future__ import annotations

import math

import numpy as np
from PIL import Image

from .draw import Canvas, bevel_tones, gem_tones, parse_grid

# --------------------------------------------------------------------------- ramps
GOLD = ["gold.1", "gold.2", "gold.3", "gold.4", "gold.5"]          # bevel tone 0..3 (+4 spec)
OLD_GOLD = ["gold.0", "gold.1", "gold.2", "gold.3", "gold.4"]
STEEL = ["steel.0", "steel.1", "steel.2", "steel.3", "ui.3"]
IRON_DARK = ["ink.1", "steel.0", "steel.1", "steel.2", "steel.3"]  # blackened iron (dissonant pieces)


def gem_ramp(r: str) -> list[str]:
    """Gem colours for gem_tones 0..4 from a 4-step palette ramp (+ cream specular).
    "ink" = an extinguished gem (spent boss phase)."""
    if r == "ink":
        return ["ink.1", "ink.2", "ink.2", "ink.3", "ink.4"]
    return [f"{r}.0", f"{r}.1", f"{r}.2", f"{r}.3", "parch.5"]


# resource-bar fills: 7 rows top -> bottom (highlight, 4 body, lower body, bottom shade)
FILL7 = {
    "hp":        ["hp.3", "hp.2", "hp.2", "hp.2", "hp.2", "hp.1", "hp.0"],
    "hp_low":    ["parch.5", "hp.3", "hp.3", "hp.2", "hp.2", "hp.2", "hp.1"],
    "hp_edge":   ["parch.5", "hp.3", "hp.3", "hp.3", "hp.3", "hp.2", "hp.1"],
    "trail":     ["parch.5", "parch.4", "parch.4", "parch.4", "parch.4", "parch.3", "parch.2"],
    "shield":    ["cyan.5", "cyan.4", "cyan.4", "cyan.4", "cyan.4", "cyan.3", "cyan.2"],
    "shield_edge": ["cyan.5", "cyan.5", "cyan.5", "cyan.5", "cyan.5", "cyan.4", "cyan.3"],
    "mp":        ["mp.3", "mp.2", "mp.2", "mp.2", "mp.2", "mp.1", "mp.0"],
    "mp_edge":   ["cyan.5", "mp.3", "mp.3", "mp.3", "mp.3", "mp.2", "mp.1"],
}
# 5-row fills (boss bar): top highlight, body, body, lower body, bottom shade
FILL5 = {
    "hp":        ["hp.3", "hp.2", "hp.2", "hp.1", "hp.0"],
    "hp_low":    ["parch.5", "hp.3", "hp.2", "hp.2", "hp.1"],        # low-HP pulse frame (alternate with hp)
    "hp_edge":   ["parch.5", "hp.3", "hp.3", "hp.2", "hp.1"],        # 1 px leading edge (meniscus)
    "trail":     ["parch.5", "parch.4", "parch.4", "parch.3", "parch.2"],   # recently lost amount
    "shield":    ["cyan.5", "cyan.4", "cyan.4", "cyan.3", "cyan.2"],
    "shield_edge": ["cyan.5", "cyan.5", "cyan.5", "cyan.4", "cyan.3"],
    "mp":        ["mp.3", "mp.2", "mp.2", "mp.1", "mp.0"],
    "mp_edge":   ["cyan.5", "mp.3", "mp.3", "mp.2", "mp.1"],
    "boss":      ["hp.3", "hp.2", "hp.2", "hp.1", "hp.0"],
    "boss_enrage": ["vio.4", "vio.3", "vio.3", "vio.2", "vio.1"],
    "boss_edge": ["parch.5", "hp.3", "hp.3", "hp.2", "hp.1"],
    "boss_enrage_edge": ["vio.5", "vio.4", "vio.4", "vio.3", "vio.2"],
}
FILL3 = {   # mob nameplate bar: 3 rows
    "hostile": ["hp.3", "hp.2", "hp.1"],
    "ally":    ["xp.3", "xp.2", "xp.1"],
    "trail":   ["parch.5", "parch.4", "parch.3"],
    "shield":  ["cyan.5", "cyan.4", "cyan.3"],
}

RUNS = [1, 2, 4, 8, 16, 32, 64]


# --------------------------------------------------------------------------- helpers
def diamond_mask(w, h, cx, cy, r):
    ys, xs = np.mgrid[0:h, 0:w]
    return (np.abs(xs - cx) + np.abs(ys - cy)) <= r


def outline_of(mask: np.ndarray, diagonal=False) -> np.ndarray:
    """Pixels outside ``mask`` that touch it (4-neighbourhood, optionally 8)."""
    h, w = mask.shape
    p = np.pad(mask, 1)
    n = p[0:h, 1:w + 1] | p[2:h + 2, 1:w + 1] | p[1:h + 1, 0:w] | p[1:h + 1, 2:w + 2]
    if diagonal:
        n |= p[0:h, 0:w] | p[0:h, 2:w + 2] | p[2:h + 2, 0:w] | p[2:h + 2, 2:w + 2]
    return n & ~mask


def paint_metal(cv: Canvas, mask: np.ndarray, ramp, ox=0, oy=0):
    tone = bevel_tones(mask)
    ys, xs = np.nonzero(mask)
    for y, x in zip(ys, xs):
        cv.px(ox + x, oy + y, ramp[tone[y, x]])


def components(mask: np.ndarray) -> list[np.ndarray]:
    """4-connected components of a boolean mask."""
    seen = np.zeros_like(mask, bool)
    comps = []
    h, w = mask.shape
    for y0, x0 in zip(*np.nonzero(mask)):
        if seen[y0, x0]:
            continue
        comp = np.zeros_like(mask, bool)
        stack = [(y0, x0)]
        seen[y0, x0] = True
        while stack:
            y, x = stack.pop()
            comp[y, x] = True
            for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                yy, xx = y + dy, x + dx
                if 0 <= yy < h and 0 <= xx < w and mask[yy, xx] and not seen[yy, xx]:
                    seen[yy, xx] = True
                    stack.append((yy, xx))
        comps.append(comp)
    return comps


def gem_tones_multi(mask: np.ndarray) -> np.ndarray:
    """gem_tones evaluated per connected gem (several sockets on one canvas)."""
    tone = np.full(mask.shape, -1)
    for comp in components(mask):
        t = gem_tones(comp)
        tone[comp] = t[comp]
    return tone


def paint_gem(cv: Canvas, mask: np.ndarray, ramp, ox=0, oy=0):
    tone = gem_tones_multi(mask)
    ys, xs = np.nonzero(mask)
    for y, x in zip(ys, xs):
        cv.px(ox + x, oy + y, ramp[tone[y, x]])


def paint_mask(cv: Canvas, mask: np.ndarray, ref, alpha=None, ox=0, oy=0):
    ys, xs = np.nonzero(mask)
    for y, x in zip(ys, xs):
        cv.px(ox + x, oy + y, ref, alpha)


def grid_mask(rows: list[str], ch="#") -> np.ndarray:
    g = parse_grid(rows)
    return g == ch


def paint_grid(cv: Canvas, rows: list[str], keys: dict, ox=0, oy=0):
    g = parse_grid(rows)
    for y in range(g.shape[0]):
        for x in range(g.shape[1]):
            k = g[y, x]
            if k in keys:
                ref = keys[k]
                if isinstance(ref, tuple):
                    cv.px(ox + x, oy + y, ref[0], ref[1])
                else:
                    cv.px(ox + x, oy + y, ref)


def fill_run(width: int, height: int, rows: list[str], top: int, pal) -> Image.Image:
    cv = Canvas(width, height, pal)
    for i, ref in enumerate(rows):
        cv.hline(0, width - 1, top + i, ref)
    return cv.image()


# =========================================================================== resource bars
BAR_W, BAR_H = 81, 13     # body rows 1..11 (outline, trim, 7 fill rows, trim, outline); socket uses 0..12
BAR_FILL_TOP = 3          # fill rows 3..9
BAR_FILL_ROWS = 7
BAR_SOCK = 6              # gem socket radius (diamond centred on x = 6, y = 6)
BAR_X0 = 13               # first interior (fill) column, HP orientation (socket on the left)
BAR_X1 = 77               # last interior column  -> 65 px of fill


def resource_roles() -> np.ndarray:
    """Role grid of the HP bar frame (socket on the left). See paint_roles for the role letters."""
    W, H = BAR_W, BAR_H
    r = BAR_SOCK
    g = np.full((H, W), ".", dtype="<U1")
    g[1, r:W - 1] = "o"
    g[11, r:W - 1] = "o"
    g[2, r:W - 1] = "T"
    g[10, r:W - 1] = "B"
    g[3, BAR_X0:BAR_X1 + 1] = "s"
    g[4:9, BAR_X0:BAR_X1 + 1] = "b"
    g[9, BAR_X0:BAR_X1 + 1] = "l"
    g[3:10, BAR_X0] = "s"
    span = BAR_X1 - BAR_X0 + 1
    for q in (1, 2, 3):                       # engraved quarter notches on the trough floor
        x = BAR_X0 + round(span * q / 4)
        g[4:9, x] = "n"
        g[9, x] = "N"
    # inner end cap: 2 px bevelled gold block, chamfered outline
    g[2:11, BAR_X1 + 1:BAR_X1 + 3] = "m"
    g[2:11, W - 1] = "o"
    g[2, W - 2] = "o"
    g[10, W - 2] = "o"
    ys, xs = np.mgrid[0:H, 0:W]
    d = np.abs(xs - r) + np.abs(ys - r)
    g[d == r] = "o"
    g[(d == r - 1) | (d == r - 2)] = "R"
    g[d <= r - 3] = "g"
    collar = (slice(3, 10), slice(r + 1, BAR_X0))
    sub = g[collar]
    sub[d[collar] >= r] = "m"                 # collar joining socket and trough (the bezel stays whole)
    return g


def bezel_tones(roles: np.ndarray) -> np.ndarray:
    """Tones for 'R' pixels: the 2-layer metal bezel ring around a diamond gem socket.

    bevel_tones() on a thin diagonal band alternates light/dark pixel by pixel along the staircase
    (visible chatter). A bezel is instead shaded by facing: each ring pixel belongs to the nearest gem
    (centre = centroid of its 'g' component); the outer layer faces outward (lit on the top-left
    faces, shaded bottom-right), the inner layer slopes toward the gem (top-left inner face in shade).
    Tones index the metal ramp (0 deep .. 3 highlight, 4 = single glint)."""
    tone = np.full(roles.shape, -1)
    gem = roles == "g"
    centres = []
    for comp in components(gem):
        ys, xs = np.nonzero(comp)
        centres.append((ys.mean(), xs.mean()))
    if not centres:
        return tone
    ring = roles == "R"
    ys, xs = np.nonzero(ring)
    owner = {}
    rmax = [0] * len(centres)
    for y, x in zip(ys, xs):
        i = min(range(len(centres)), key=lambda k: abs(centres[k][0] - y) + abs(centres[k][1] - x))
        d = abs(centres[i][0] - y) + abs(centres[i][1] - x)
        owner[(y, x)] = (i, d)
        rmax[i] = max(rmax[i], d)
    for y, x in zip(ys, xs):
        i, d = owner[(y, x)]
        cy, cx = centres[i]
        dy, dx = float(y - cy), float(x - cx)
        sy, sx = int(dy > 0.25) - int(dy < -0.25), int(dx > 0.25) - int(dx < -0.25)
        lit = -(sx + sy)                       # +2 faces top-left .. -2 faces bottom-right
        if d >= rmax[i] - 0.5:                 # outer layer: faces outward
            tone[y, x] = {2: 3, 1: 3, 0: 2, -1: 1, -2: 1}[lit]
        else:                                  # inner layer: slopes down toward the gem
            tone[y, x] = {2: 3, 1: 2, 0: 2, -1: 1, -2: 1}[lit]
    return tone


def despeckle(tone: np.ndarray, mask: np.ndarray) -> np.ndarray:
    """Removes single-pixel tone islands inside a metal region (a pixel whose in-mask 4-neighbours all
    share one other tone takes that tone) - bevels on staircase boundaries otherwise leave stray dots."""
    out = tone.copy()
    h, w = mask.shape
    for y, x in zip(*np.nonzero(mask)):
        nb = [tone[y + dy, x + dx] for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1))
              if 0 <= y + dy < h and 0 <= x + dx < w and mask[y + dy, x + dx]]
        if len(nb) >= 3 and len(set(nb)) == 1 and nb[0] != tone[y, x]:
            out[y, x] = nb[0]
    return out


def paint_roles(pal, roles: np.ndarray, colors: dict, metal=GOLD, gem="hp", post=GOLD) -> Image.Image:
    """Paints a role grid (already in its final orientation, so bevels light from the top-left).

    Roles: o outline, T/B top/bottom trim, s/b/l trough shadow/body/lip, n/N notch groove/lip,
    m metal (bevelled), R gem bezel ring (facing-shaded metal), g gem, p end post, G glow (alpha).
    """
    h, w = roles.shape
    cv = Canvas(w, h, pal)
    # the collar is bevelled as one solid with its socket, so it has no fake edges where it meets the bezel
    mt = bevel_tones(np.isin(roles, ("m", "R", "g")))
    bt = bezel_tones(roles)
    metal_px = np.isin(roles, ("m", "R"))
    both = np.where(roles == "R", bt, mt)
    mt = np.where(roles == "m", despeckle(both, metal_px), mt)
    gt = gem_tones_multi(roles == "g")
    gr = gem_ramp(gem)
    base = {"o": "ink.1", "s": "ink.0", "b": "ink.2", "l": "ink.3", "n": "ink.1", "N": "ink.2"}
    base.update(colors)
    for y in range(h):
        for x in range(w):
            r = roles[y, x]
            if r == ".":
                continue
            if r == "m":
                cv.px(x, y, metal[mt[y, x]])
            elif r == "R":
                cv.px(x, y, metal[bt[y, x]])
            elif r == "g":
                cv.px(x, y, gr[gt[y, x]])
            elif r == "p":
                cv.px(x, y, post[3] if y == 1 else post[0] if y == h - 2 else post[1])
            else:
                ref = base[r]
                if isinstance(ref, tuple):
                    cv.px(x, y, ref[0], ref[1])
                else:
                    cv.px(x, y, ref)
    return cv.image()


def resource_frame(pal, gem: str, trim=("gold.3", "gold.1"), socket=GOLD, glow=None, mirrored=False):
    """81x9 resource-bar frame: gem socket (diamond) + collar on the outer end, gold post on the inner
    end, recessed ink trough between gold trims, engraved quarter notches. ``mirrored`` = MP side."""
    roles = resource_roles()
    if glow:
        roles[3, BAR_X0 + 1:BAR_X1 + 1] = "G"
        roles[4:9, BAR_X0 + 1] = "G"
    if mirrored:
        roles = roles[:, ::-1].copy()
        # mirroring moved the trough's shadowed wall to the right; the recess must still be lit from
        # the top-left, so the shadow wall (and the low-HP glow column) go back to the left side.
        x0, x1 = BAR_W - 1 - BAR_X1, BAR_W - 1 - BAR_X0       # interior columns 3..67
        notch = {BAR_X0 + round((BAR_X1 - BAR_X0 + 1) * q / 4) for q in (1, 2, 3)}
        roles[4:9, x1] = "n" if (BAR_W - 1 - x1) in notch else "b"
        roles[9, x1] = "l"
        roles[3:10, x0] = "s"
        if glow:
            roles[3, x0 + 1:x1 + 1] = "G"
            roles[4:9, BAR_W - 1 - (BAR_X0 + 1)] = "b"
            roles[4:9, x0 + 1] = "G"
    return paint_roles(pal, roles, {"T": trim[0], "B": trim[1], "G": glow or "ink.0"}, metal=socket, gem=gem)


def bar_fills(pal) -> dict:
    out = {}
    for key in ("hp", "hp_low", "trail", "shield", "mp"):
        for n in RUNS:
            out[f"bar/{key}_{n}"] = fill_run(n, BAR_H, FILL7[key], BAR_FILL_TOP, pal)
    for key in ("hp_edge", "mp_edge", "shield_edge"):
        out[f"bar/{key}"] = fill_run(1, BAR_H, FILL7[key], BAR_FILL_TOP, pal)
    return out


# =========================================================================== skill bar
SLOT = 20


def slot_frame(pal, trim_lit="gold.3", trim_dim="gold.1", corner=GOLD, corner_gem=None, recess=True,
               motif=False) -> Image.Image:
    """20x20 skill slot: chamfered ink outline, bevelled trim, 16x16 recess (icon area at 2..17)."""
    cv = Canvas(SLOT, SLOT, pal)
    n = SLOT
    # outline with 1 px chamfer
    cv.hline(1, n - 2, 0, "ink.1")
    cv.hline(1, n - 2, n - 1, "ink.1")
    cv.vline(0, 1, n - 2, "ink.1")
    cv.vline(n - 1, 1, n - 2, "ink.1")
    # trim ring: top/left lit, bottom/right shade
    cv.hline(1, n - 2, 1, trim_lit)
    cv.vline(1, 1, n - 2, trim_lit)
    cv.hline(1, n - 2, n - 2, trim_dim)
    cv.vline(n - 2, 1, n - 2, trim_dim)
    if recess:
        cv.rect(2, 2, n - 3, n - 3, "ink.2")
        cv.hline(2, n - 3, 2, "ink.0")
        cv.vline(2, 2, n - 3, "ink.0")
        cv.hline(3, n - 3, n - 3, "ink.3")
        cv.vline(n - 3, 3, n - 3, "ink.3")
    if motif:
        # engraved bell watermark for an empty / locked slot (ink.1 groove + ink.3 lip below-right)
        bell = [
            ".....##.....",
            "....#..#....",
            "...#....#...",
            "...#....#...",
            "..#......#..",
            "..#......#..",
            ".#........#.",
            ".##########.",
            ".....##.....",
        ]
        m = grid_mask(bell)
        h, w = m.shape
        ox, oy = (n - w) // 2, (n - h) // 2
        lip = np.zeros_like(m)
        lip[1:, 1:] = m[:-1, :-1]
        paint_mask(cv, lip & ~m, "ink.3", ox=ox, oy=oy)
        paint_mask(cv, m, "ink.1", ox=ox, oy=oy)
    # corner rivets: tiny bevelled studs on the trim corners
    for (x, y) in ((1, 1), (n - 2, 1), (1, n - 2), (n - 2, n - 2)):
        cv.px(x, y, corner[2])
    cv.px(1, 1, corner[3])
    cv.px(n - 2, n - 2, corner[0])
    if corner_gem:
        g = gem_ramp(corner_gem)
        cv.px(1, 1, g[3])
        cv.px(n - 2, 1, g[2])
        cv.px(1, n - 2, g[2])
        cv.px(n - 2, n - 2, g[1])
    return cv.image()


def slot_glow(pal, ref, alpha) -> Image.Image:
    """Inner 1 px glow ring over the icon edge + brighter corners (drawn after the icon)."""
    cv = Canvas(SLOT, SLOT, pal)
    for x in range(2, SLOT - 2):
        cv.px(x, 2, ref, alpha)
        cv.px(x, SLOT - 3, ref, alpha * 3 // 4)
    for y in range(3, SLOT - 3):
        cv.px(2, y, ref, alpha)
        cv.px(SLOT - 3, y, ref, alpha * 3 // 4)
    for (x, y) in ((3, 3), (SLOT - 4, 3), (3, SLOT - 4), (SLOT - 4, SLOT - 4)):
        cv.px(x, y, ref, alpha // 2)
    return cv.image()


def cooldown_overlay(pal, eighths: int) -> Image.Image:
    """Radial (clock) cooldown over the 16x16 icon area. ``eighths`` = remaining eighths (1..8).
    The covered sector runs from the sweep hand clockwise back to 12 o'clock and shrinks clockwise.
    Sweep hand is a 1 px bright line (45 degree steps give clean pixel lines)."""
    cv = Canvas(SLOT, SLOT, pal)
    cx = cy = 9.5 + 0.0       # centre between pixels 9 and 10 (icon spans 2..17)
    start = (8 - eighths) / 8.0 * 360.0     # uncovered from 0 deg to start
    for y in range(2, 18):
        for x in range(2, 18):
            dx, dy = x + 0.5 - (cx + 0.5), y + 0.5 - (cy + 0.5)
            ang = (math.degrees(math.atan2(dx, -dy)) + 360.0) % 360.0     # 0 = up, clockwise
            if ang >= start - 1e-6:
                cv.px(x, y, "ink.0", 168)
    if eighths < 8:
        # sweep hand from centre to the edge at angle `start`
        a = math.radians(start)
        ux, uy = math.sin(a), -math.cos(a)
        for t in np.arange(0.0, 11.5, 0.25):
            x = int(math.floor(cx + 0.5 + ux * t))
            y = int(math.floor(cy + 0.5 + uy * t))
            if 2 <= x <= 17 and 2 <= y <= 17:
                cv.px(x, y, "cyan.4", 150)
    return cv.image()


def tint_overlay(pal, ref, alpha) -> Image.Image:
    cv = Canvas(SLOT, SLOT, pal)
    cv.rect(2, 2, 17, 17, ref, alpha)
    return cv.image()


# keybind tabs: 3x5 digits on a small engraved plate that hangs below the slot
KEY_DIGITS = {
    "1": [".#.", "##.", ".#.", ".#.", "###"],
    "2": ["##.", "..#", ".#.", "#..", "###"],
    "3": ["##.", "..#", ".#.", "..#", "##."],
    "4": ["#.#", "#.#", "###", "..#", "..#"],
    "5": ["###", "#..", "##.", "..#", "##."],
    "6": [".##", "#..", "###", "#.#", "###"],
}
KEY_LETTERS = {
    "0": [".#.", "#.#", "#.#", "#.#", ".#."], "7": ["###", "..#", ".#.", ".#.", ".#."],
    "8": [".#.", "#.#", ".#.", "#.#", ".#."], "9": [".##", "#.#", ".##", "..#", "##."],
    "A": [".#.", "#.#", "###", "#.#", "#.#"], "B": ["##.", "#.#", "##.", "#.#", "##."],
    "C": [".##", "#..", "#..", "#..", ".##"], "D": ["##.", "#.#", "#.#", "#.#", "##."],
    "E": ["###", "#..", "##.", "#..", "###"], "F": ["###", "#..", "##.", "#..", "#.."],
    "G": [".###", "#...", "#.##", "#..#", ".###"], "H": ["#.#", "#.#", "###", "#.#", "#.#"],
    "I": ["###", ".#.", ".#.", ".#.", "###"], "J": ["..#", "..#", "..#", "#.#", ".#."],
    "K": ["#.#", "#.#", "##.", "#.#", "#.#"], "L": ["#..", "#..", "#..", "#..", "###"],
    "M": ["#...#", "##.##", "#.#.#", "#...#", "#...#"], "N": ["#..#", "##.#", "#.##", "#..#", "#..#"],
    "O": [".##.", "#..#", "#..#", "#..#", ".##."], "P": ["##.", "#.#", "##.", "#..", "#.."],
    "Q": [".##.", "#..#", "#..#", "#.#.", ".#.#"], "R": ["##.", "#.#", "##.", "#.#", "#.#"],
    "S": [".##", "#..", ".#.", "..#", "##."], "T": ["###", ".#.", ".#.", ".#.", ".#."],
    "U": ["#.#", "#.#", "#.#", "#.#", "###"], "V": ["#.#", "#.#", "#.#", "#.#", ".#."],
    "W": ["#...#", "#...#", "#.#.#", "##.##", "#...#"], "X": ["#.#", "#.#", ".#.", "#.#", "#.#"],
    "Y": ["#.#", "#.#", ".#.", ".#.", ".#."], "Z": ["###", "..#", ".#.", "#..", "###"],
    # mouse buttons 3-5; any other key: three dots
    **{f"M{n}": [m + "." + d for m, d in zip(["#...#", "##.##", "#.#.#", "#...#", "#...#"], KEY_DIGITS[str(n)])] for n in (3, 4, 5)},
    "OTHER": [".....", ".....", "#.#.#", ".....", "....."],
}
KEY_W, KEY_H = 7, 8
KEY_CANVAS_H = 23          # slot canvas (20) + 3 px overhang; tab drawn at rows 15..22


def key_tab(pal, digit: str) -> Image.Image:
    cv = Canvas(SLOT, KEY_CANVAS_H, pal)
    m = grid_mask(KEY_DIGITS.get(digit) or KEY_LETTERS[digit])
    w, h = m.shape[1] + 4, KEY_H
    ox, oy = (SLOT - w) // 2, KEY_CANVAS_H - KEY_H
    cv.hline(ox + 1, ox + w - 2, oy, "ink.1")
    cv.hline(ox + 1, ox + w - 2, oy + h - 1, "ink.1")
    cv.vline(ox, oy + 1, oy + h - 2, "ink.1")
    cv.vline(ox + w - 1, oy + 1, oy + h - 2, "ink.1")
    cv.rect(ox + 1, oy + 1, ox + w - 2, oy + h - 2, "ink.3")
    cv.hline(ox + 1, ox + w - 2, oy + 1, "ink.4")
    cv.hline(ox + 1, ox + w - 2, oy + h - 2, "ink.2")
    for y in range(5):
        for x in range(m.shape[1]):
            if m[y, x]:
                cv.px(ox + 2 + x, oy + 1 + y, "gold.5" if y < 2 else "gold.4")
    return cv.image()


# =========================================================================== status frames
def status_frame(pal, lit, base, dim, back_alpha=235, harmful=False) -> Image.Image:
    """10x10 status frame: coloured bevelled ring around an 8x8 dark backdrop. Beneficial frames have
    rounded (chamfered) corners, harmful frames square corners with dark corner studs - the shape
    differs as well as the colour."""
    cv = Canvas(10, 10, pal)
    cv.rect(1, 1, 8, 8, "ink.1", back_alpha)
    cv.hline(1, 8, 0, lit)
    cv.vline(0, 1, 8, lit)
    cv.hline(1, 8, 9, dim)
    cv.vline(9, 1, 8, dim)
    cv.px(9, 1, base)
    cv.px(1, 9, base)
    cv.px(8, 0, base)
    cv.px(0, 8, base)
    if harmful:
        cv.px(0, 0, base)
        cv.px(9, 0, dim)
        cv.px(0, 9, dim)
        cv.px(9, 9, dim)
    return cv.image()


# =========================================================================== HUD numerals (hud.font.*)
# 4x5 tabular digits (letters may be wider), baked 1 px ink outline -> (w+2) x 7.
HUD_FONT = {
    "0": [".##.", "#..#", "#..#", "#..#", ".##."],
    "1": [".##.", "..#.", "..#.", "..#.", ".###"],
    "2": ["###.", "...#", ".##.", "#...", "####"],
    "3": ["###.", "...#", ".##.", "...#", "###."],
    "4": ["#..#", "#..#", "####", "...#", "...#"],
    "5": ["####", "#...", "###.", "...#", "###."],
    "6": [".##.", "#...", "###.", "#..#", ".##."],
    "7": ["####", "...#", "..#.", ".#..", ".#.."],
    "8": [".##.", "#..#", ".##.", "#..#", ".##."],
    "9": [".##.", "#..#", ".###", "...#", ".##."],
    "k": ["#..#", "#.#.", "##..", "#.#.", "#..#"],
    "m": ["#...#", "##.##", "#.#.#", "#...#", "#...#"],
    "b": ["###.", "#..#", "###.", "#..#", "###."],
    "slash": ["...#", "..#.", ".##.", ".#..", "#..."],
    "percent": ["#...#", "...#.", "..#..", ".#...", "#...#"],
    "plus": ["...", ".#.", "###", ".#.", "..."],
    "minus": ["...", "...", "###", "...", "..."],
    "dot": ["." , ".", ".", ".", "#"],
    "comma": ["..", "..", "..", ".#", "#."],
    "colon": [".", "#", ".", "#", "."],
    "x": ["...", "#.#", ".#.", "#.#", "..."],
    "s": ["...", ".##", "#..", "..#", "##."],
}
HUD_FONT_FILL = ["parch.5", "parch.5", "ui.3", "ui.3", "parch.4"]

# hud.small.*: compact 3x5 set for dense numbers (resource bars, status stacks); tabular digits.
HUD_SMALL = {
    "0": ["###", "#.#", "#.#", "#.#", "###"],
    "1": [".#.", "##.", ".#.", ".#.", "###"],
    "2": ["##.", "..#", ".#.", "#..", "###"],
    "3": ["##.", "..#", ".#.", "..#", "##."],
    "4": ["#.#", "#.#", "###", "..#", "..#"],
    "5": ["###", "#..", "##.", "..#", "##."],
    "6": [".##", "#..", "###", "#.#", "###"],
    "7": ["###", "..#", ".#.", ".#.", ".#."],
    "8": ["###", "#.#", "###", "#.#", "###"],
    "9": ["###", "#.#", "###", "..#", "##."],
    "k": ["#.#", "#.#", "##.", "#.#", "#.#"],
    "m": ["#...#", "##.##", "#.#.#", "#...#", "#...#"],
    "b": ["##.", "#.#", "##.", "#.#", "##."],
    "slash": ["..#", "..#", ".#.", "#..", "#.."],
    "percent": ["#.#", "..#", ".#.", "#..", "#.#"],
    "plus": ["...", ".#.", "###", ".#.", "..."],
    "minus": ["...", "...", "###", "...", "..."],
    "dot": [".", ".", ".", ".", "#"],
    "comma": [".", ".", ".", "#", "#"],
    "colon": [".", "#", ".", "#", "."],
    "x": ["...", "#.#", ".#.", "#.#", "..."],
}


def outlined(mask: np.ndarray, pal, fill_rows) -> Image.Image:
    h, w = mask.shape
    cv = Canvas(w + 2, h + 2, pal)
    big = np.pad(mask, 1)
    ol = outline_of(big, diagonal=False)
    paint_mask(cv, ol, "ink.1")
    for y in range(h):
        for x in range(w):
            if mask[y, x]:
                cv.px(x + 1, y + 1, fill_rows[y])
    return cv.image()


def hud_font(pal) -> dict:
    out = {}
    for name, rows in HUD_FONT.items():
        out[f"font/{name}"] = outlined(grid_mask(rows), pal, HUD_FONT_FILL)
    for name, rows in HUD_SMALL.items():
        out[f"small/{name}"] = outlined(grid_mask(rows), pal, HUD_FONT_FILL)
    return out


# =========================================================================== shared: socketed ribbon
def ribbon_roles(width: int, height: int, top: int, x0: int, x1: int, sock_r: int, sockets=(True, True),
                 interior=True, in0=None, in1=None) -> np.ndarray:
    """Generic horizontal ribbon: rows top (outline), top+1 (trim T), body, bottom trim B, outline.
    Optional diamond gem sockets (radius sock_r) centred on the left/right ends with collars."""
    g = np.full((height, width), ".", dtype="<U1")
    bot = height - 1 - top
    g[top, x0:x1 + 1] = "o"
    g[bot, x0:x1 + 1] = "o"
    g[top + 1, x0:x1 + 1] = "T"
    g[bot - 1, x0:x1 + 1] = "B"
    if interior:
        g[top + 2, x0:x1 + 1] = "s"
        g[top + 3:bot - 2, x0:x1 + 1] = "b"
        g[bot - 2, x0:x1 + 1] = "l"
    else:
        g[top + 2:bot - 1, x0:x1 + 1] = "b"
    ys, xs = np.mgrid[0:height, 0:width]
    cy = (height - 1) // 2
    for side, on in zip((0, 1), sockets):
        if not on:
            continue
        cx = sock_r if side == 0 else width - 1 - sock_r
        d = np.abs(xs - cx) + np.abs(ys - cy)
        g[d == sock_r] = "o"
        g[(d >= sock_r - 2) & (d < sock_r)] = "R"
        g[d <= sock_r - 3] = "g"
        # collar: bevelled metal between the socket and the interior start (no bare trough notches)
        a = in0 if in0 is not None else cx + sock_r + 1
        b = in1 if in1 is not None else cx - sock_r - 1
        cols = slice(cx + 1, a) if side == 0 else slice(b + 1, cx)
        rows = slice(top + 2, bot - 1)
        sub = g[rows, cols]
        sub[d[rows, cols] >= sock_r] = "m"
    return g


# =========================================================================== compass (top HUD line)
CMP_H = 15                 # rows 0-1 above-chevrons, ribbon rows 2..12, rows 13-14 below-chevrons
CMP_TOP = 2
CMP_W = 161                # full frame width incl. sockets
CMP_SOCK = 5               # socket radius -> ribbon x range 5..155, readable span 11..149
CMP_X0, CMP_X1 = 11, 149   # first/last column where marks may be drawn (inside the collars)


def compass_frame(pal) -> Image.Image:
    roles = ribbon_roles(CMP_W, CMP_H, CMP_TOP, CMP_SOCK, CMP_W - 1 - CMP_SOCK, CMP_SOCK)
    # the ribbon is a see-through strip: body at ~85 % so the sky still reads through
    img = paint_roles(pal, roles, {"T": "gold.3", "B": "gold.1", "s": ("ink.0", 230), "b": ("ink.1", 215),
                                   "l": ("ink.2", 225)}, metal=GOLD, gem="cyan")
    cv = Canvas(CMP_W, CMP_H, pal)
    cv.a[:] = np.asarray(img)
    # engraved centre notch on both trims (where the needle sits)
    c = CMP_W // 2
    cv.px(c, CMP_TOP + 1, "gold.5")
    cv.px(c, CMP_H - 1 - CMP_TOP - 1, "gold.3")
    return cv.image()


def cmp_canvas(pal, w):
    return Canvas(w, CMP_H, pal)


LETTERS = {
    "n": ["#..#", "##.#", "#.##", "#..#", "#..#"],
    "e": ["####", "#...", "###.", "#...", "####"],
    "s": [".###", "#...", ".##.", "...#", "###."],
    "w": ["#...#", "#...#", "#.#.#", "##.##", "#...#"],
}


def compass_letter(pal, ch) -> Image.Image:
    m = grid_mask(LETTERS[ch])
    fill = ["hp.3", "hp.2", "hp.2", "hp.2", "hp.1"] if ch == "n" else HUD_FONT_FILL
    glyph = outlined(m, pal, fill)
    cv = cmp_canvas(pal, glyph.width)
    cv.paste(glyph, 0, CMP_TOP + 2)     # body rows 5..9, outline 4..10
    return cv.image()


def compass_tick(pal, major: bool) -> Image.Image:
    if major:   # intercardinal: small bevelled gold diamond on the bottom half
        cv = cmp_canvas(pal, 3)
        cy = CMP_TOP + 6
        cv.px(1, cy - 1, "gold.4")
        cv.px(0, cy, "gold.3")
        cv.px(1, cy, "gold.3")
        cv.px(2, cy, "gold.2")
        cv.px(1, cy + 1, "gold.1")
        return cv.image()
    cv = cmp_canvas(pal, 1)
    cv.vline(0, CMP_TOP + 7, CMP_TOP + 8, "ui.2")
    return cv.image()


def compass_needle(pal) -> Image.Image:
    """Fixed centre indicator: gold arrowhead over the top trim + small tick under the bottom trim."""
    cv = cmp_canvas(pal, 5)
    paint_grid(cv, [
        "ooooo",
        "o453o",
        ".o3o.",
        "..o..",
    ], {"o": "ink.1", "4": "gold.4", "5": "gold.5", "3": "gold.3"}, 0, 0)
    paint_grid(cv, [
        "..o..",
        ".o3o.",
        "o321o",
    ], {"o": "ink.1", "3": "gold.3", "2": "gold.2", "1": "gold.1"}, 0, CMP_H - 3)
    return cv.image()


def marker(pal, ramp, glyph=None, r=3) -> Image.Image:
    """Diamond map marker (outlined, bevelled gem) centred on the ribbon body, optional ink sigil.
    ramp is a palette ramp name, or a ready 5-step tone list for ramps whose dark end is too dark."""
    size = 2 * r + 1
    cv = cmp_canvas(pal, size)
    m = diamond_mask(size, size, r, r, r - 1)
    oy = CMP_TOP + 1 + (9 - size) // 2
    paint_mask(cv, outline_of(m), "ink.1", ox=0, oy=oy)
    paint_gem(cv, m, ramp if isinstance(ramp, list) else gem_ramp(ramp), ox=0, oy=oy)
    if glyph:
        paint_grid(cv, glyph, {"k": "ink.1", "w": "parch.5"}, 0, oy)
    return cv.image()


def world_boss_marker(pal) -> Image.Image:
    """World boss: a crimson skull under wide gold horns, 11x9. The lair pin of the world map is its small cousin."""
    cv = cmp_canvas(pal, 11)
    paint_grid(cv, ["oo.......oo", "oGo.....oGo", "oGgoooooggo", ".oggHhhggo.", "..oHhhhho..", "..owohowo..",
                    "..ohhohdo..", "...owdwo...", "....ooo...."],
               {"o": "ink.1", "G": "gold.5", "g": "gold.3", "H": "hp.3", "h": "hp.2", "d": "hp.1", "w": "parch.5"},
               0, CMP_TOP + 1)
    return cv.image()


def party_marker(pal) -> Image.Image:
    """Party member: 5x5 round lime bead (rounder and smaller than the diamond objective markers)."""
    cv = cmp_canvas(pal, 5)
    paint_grid(cv, [".ooo.", "oabbo", "obbco", "obcco", ".ooo."],
               {"o": "ink.1", "a": "xp.3", "b": "xp.2", "c": "xp.1"}, 0, CMP_TOP + 3)
    return cv.image()


def chevron(pal, up: bool, ramp="gold") -> Image.Image:
    """Target above / below: a solid gold arrowhead sitting on the ribbon's top / bottom outline
    (the ribbon outline row doubles as the arrowhead's base)."""
    cv = cmp_canvas(pal, 5)
    keys = {"o": "ink.1", "5": f"{ramp}.5", "4": f"{ramp}.4", "3": f"{ramp}.3", "2": f"{ramp}.2"}
    if up:
        paint_grid(cv, [".o5o.", "o543o", "ooooo"], keys, 0, 0)
    else:
        paint_grid(cv, ["ooooo", "o432o", ".o2o."], keys, 0, CMP_H - 3)
    return cv.image()


def edge_arrow(pal, left: bool) -> Image.Image:
    cv = cmp_canvas(pal, 5)
    rows = ["...o.", "..o4o", ".o43o", "o432o", ".o32o", "..o2o", "...o."] if left else \
           [".o...", "o4o..", "o43o.", "o332o", "o32o.", "o2o..", ".o..."]
    paint_grid(cv, rows, {"o": "ink.1", "4": "gold.5", "3": "gold.4", "2": "gold.2"}, 0, CMP_TOP + 2)
    return cv.image()


# =========================================================================== name plate (zone / boss name)
PL_H = 14                  # rows 0 outline, 1 trim, 2..11 body, 12 trim, 13 outline; text rows 3..10
PL_CAP = 13                # cap width
PL_EDGE = {0: 10, 1: 9, 2: 9, 3: 8, 4: 8, 5: 7, 6: 6}   # chevron point outline x per row (mirrored below)
PL_RUNS = [1, 2, 4, 8, 16, 32, 64, 128]

PLATE_STYLES = {
    "plate": dict(trim=("gold.3", "gold.1"), arc=("cyan.4", "cyan.2"), gem="cyan", metal=GOLD),
    "plate_hostile": dict(trim=("vio.3", "vio.1"), arc=("vio.4", "vio.2"), gem="vio", metal=IRON_DARK),
}


def plate_cap(pal, st) -> Image.Image:
    """Left cap: chevron point with a trim following the edge, a stud gem at the point, and two
    resonance arcs ('( (') ringing outward. Right cap = mirrored roles (shading re-evaluated)."""
    W, H = PL_CAP, PL_H
    g = np.full((H, W), ".", dtype="<U1")
    for r in range(H):
        e = PL_EDGE[min(r, H - 1 - r)]
        g[r, e] = "o"
        if r in (0, H - 1):
            g[r, e:] = "o"
        elif r in (1,):
            g[r, e + 1:] = "T"
        elif r == H - 2:
            g[r, e + 1:] = "B"
        else:
            g[r, e + 1] = "T" if r < H // 2 else "B"
            g[r, e + 2:] = "b"
    # stud gem at the point (2x2) with metal collar
    for (y, x, role) in ((6, 8, "g"), (7, 8, "g"), (6, 9, "g"), (7, 9, "g")):
        g[y, x] = role
    g[5, 8] = g[8, 8] = "m"
    g[6, 7] = g[7, 7] = "m"
    # resonance arcs
    arc_in = {4: 4, 5: 3, 6: 3, 7: 3, 8: 3, 9: 4}
    arc_out = {2: 2, 3: 1, 4: 1, 5: 0, 6: 0, 7: 0, 8: 0, 9: 1, 10: 1, 11: 2}
    for r, x in arc_in.items():
        g[r, x] = "1"
    for r, x in arc_out.items():
        g[r, x] = "2"
    return g


def plate_pieces(pal, name, st) -> dict:
    out = {}
    colors = {"T": st["trim"][0], "B": st["trim"][1], "b": ("ink.1", 225), "1": st["arc"][0], "2": st["arc"][1]}
    g = plate_cap(pal, st)
    out[f"{name}/left"] = paint_roles(pal, g, colors, metal=st["metal"], gem=st["gem"])
    out[f"{name}/right"] = paint_roles(pal, g[:, ::-1], colors, metal=st["metal"], gem=st["gem"])
    for n in PL_RUNS:
        cv = Canvas(n, PL_H, pal)
        cv.hline(0, n - 1, 0, "ink.1")
        cv.hline(0, n - 1, PL_H - 1, "ink.1")
        cv.hline(0, n - 1, 1, st["trim"][0])
        cv.hline(0, n - 1, PL_H - 2, st["trim"][1])
        cv.rect(0, 2, n - 1, PL_H - 3, "ink.1", 225)
        out[f"{name}/mid_{n}"] = cv.image()
    return out


# =========================================================================== toast
TOAST_KINDS = {"info": "cyan", "quest": "legendary", "loot": "epic", "level": "xp", "warn": "hp",
               "achieve": "mythic"}
# sigils engraved on the toast gem (kind reads by shape as well as colour), centred on the gem (7, 7)
TOAST_SIGILS = {
    "info":    (5, [".#.", "...", "##.", ".#.", "###"]),             # i (serifed: never confused with !)
    "quest":   (5, ["#", "#", "#", ".", "#"]),                     # !
    "loot":    (6, [".#.", "###", ".#."]),                          # sparkle
    "level":   (5, [".#.", "###", "#.#"]),                          # up chevron
    "warn":    (6, ["#.#", ".#.", "#.#"]),                          # cross
    "achieve": (6, ["#.#.#", "#####", ".###."]),                    # crown
}


def toast_pieces(pal) -> dict:
    """Notification bar, same metrics as the plate (text rows 3..10). Left cap = gem socket in the
    kind's colour; right cap = small bevelled gold end block."""
    out = {}
    H = PL_H + 1          # 15 rows: socket r7 needs an odd height; ribbon rows 0..13 + gem overhang
    for kind, ramp in TOAST_KINDS.items():
        W = 14
        g = np.full((H, W), ".", dtype="<U1")
        g[0, 7:] = "o"
        g[13, 7:] = "o"
        g[1, 7:] = "T"
        g[12, 7:] = "B"
        g[2:12, 7:] = "b"
        ys, xs = np.mgrid[0:H, 0:W]
        d = np.abs(xs - 7) + np.abs(ys - 7)
        g[d == 7] = "o"
        g[(d == 5) | (d == 6)] = "R"
        g[d <= 4] = "g"
        sub = g[3:11, 8:W]
        sub[d[3:11, 8:W] >= 7] = "m"
        g[14, :] = np.where(d[14, :] == 7, "o", ".")
        img = paint_roles(pal, g, {"T": "gold.3", "B": "gold.1", "b": ("ink.1", 235)}, metal=GOLD, gem=ramp)
        cv = Canvas(W, H, pal)
        cv.a[:] = np.asarray(img)
        top, rows = TOAST_SIGILS[kind]
        sw = len(rows[0])
        left = 7 - sw // 2
        m = grid_mask(rows)
        sh = np.zeros((m.shape[0] + 1, m.shape[1] + 1), bool)
        sh[1:, 1:] = m
        sh[:-1, :-1] &= ~m
        paint_mask(cv, sh, f"{ramp}.0", ox=left, oy=top)           # engraved shadow below-right
        paint_mask(cv, m, "parch.5", ox=left, oy=top)
        out[f"toast/left_{kind}"] = cv.image()
    W = 6
    g = np.full((H, W), ".", dtype="<U1")
    g[0, 0:W - 2] = "o"
    g[13, 0:W - 2] = "o"
    g[1, 0:W - 3] = "T"
    g[12, 0:W - 3] = "B"
    g[2:12, 0:W - 3] = "b"
    g[1:13, W - 3:W - 1] = "m"
    g[1:13, W - 1] = "o"
    g[0, W - 2] = g[13, W - 2] = "."
    g[1, W - 1] = g[12, W - 1] = "."
    g[1, W - 2] = g[12, W - 2] = "o"
    g[0, W - 3] = g[13, W - 3] = "o"
    out["toast/right"] = paint_roles(pal, g, {"T": "gold.3", "B": "gold.1", "b": ("ink.1", 235)}, metal=GOLD)
    for n in PL_RUNS:
        cv = Canvas(n, H, pal)
        cv.hline(0, n - 1, 0, "ink.1")
        cv.hline(0, n - 1, 13, "ink.1")
        cv.hline(0, n - 1, 1, "gold.3")
        cv.hline(0, n - 1, 12, "gold.1")
        cv.rect(0, 2, n - 1, 11, "ink.1", 235)
        out[f"toast/mid_{n}"] = cv.image()
    return out


# =========================================================================== boss bar
BOSS_H = 15                # sockets r7 rows 0..14; ribbon rows 3..11; fill rows 5..9
BOSS_TOP = 3
BOSS_FILL_TOP = 5
BOSS_SOCK = 7
BOSS_IN = 160              # interior (fill) width
BOSS_X0 = 2 * BOSS_SOCK + 1          # 15: first column right of the left socket's vertex
BOSS_X1 = BOSS_X0 + BOSS_IN - 1       # 174
BOSS_W = BOSS_X1 + 2 * BOSS_SOCK + 2  # 190


def boss_frame(pal, enraged=False) -> Image.Image:
    g = ribbon_roles(BOSS_W, BOSS_H, BOSS_TOP, BOSS_SOCK, BOSS_W - 1 - BOSS_SOCK, BOSS_SOCK,
                     in0=BOSS_X0, in1=BOSS_X1)
    g[BOSS_TOP + 2, BOSS_X0:BOSS_X1 + 1] = "s"
    g[BOSS_TOP + 2:BOSS_H - BOSS_TOP - 2, BOSS_X0] = "s"
    # tenth notches (every 10 %) on the trough floor, deeper at the quarters
    for t in range(1, 10):
        x = BOSS_X0 + round(BOSS_IN * t / 10)
        g[BOSS_FILL_TOP + 2:BOSS_FILL_TOP + 4, x] = "n"
        g[BOSS_FILL_TOP + 4, x] = "N"
    trim = ("hp.2", "hp.0") if enraged else ("vio.3", "vio.1")
    return paint_roles(pal, g, {"T": trim[0], "B": trim[1]}, metal=IRON_DARK if not enraged else OLD_GOLD,
                       gem="hp" if enraged else "vio")


def boss_pip(pal, lit: bool) -> Image.Image:
    """Phase marker: 7x7 socketed diamond straddling the top edge of the trough at a phase threshold.
    Place its left edge at (threshold x - 3). Lit = phase still ahead, spent = phase passed."""
    g = np.full((BOSS_H, 7), ".", dtype="<U1")
    ys, xs = np.mgrid[0:BOSS_H, 0:7]
    d = np.abs(xs - 3) + np.abs(ys - (BOSS_TOP - 0))
    g[d == 3] = "o"
    g[d == 2] = "R"
    g[d <= 1] = "g"
    # engraved phase notch continuing the pip down through the trough (drawn over the fill)
    g[BOSS_TOP + 4:BOSS_FILL_TOP + 5, 3] = "G"
    if lit:
        img = paint_roles(pal, g, {"G": ("ink.0", 170)}, metal=OLD_GOLD, gem="legendary")
    else:
        img = paint_roles(pal, g, {"G": ("ink.0", 120)}, metal=IRON_DARK, gem="ink")
    return img


def boss_fills(pal) -> dict:
    out = {}
    for key, rows in (("fill", FILL5["boss"]), ("enrage", FILL5["boss_enrage"]), ("trail", FILL5["trail"]),
                      ("shield", FILL5["shield"])):
        for n in RUNS + [128]:
            out[f"boss/{key}_{n}"] = fill_run(n, BOSS_H, rows, BOSS_FILL_TOP, pal)
    out["boss/edge"] = fill_run(1, BOSS_H, FILL5["boss_edge"], BOSS_FILL_TOP, pal)
    out["boss/enrage_edge"] = fill_run(1, BOSS_H, FILL5["boss_enrage_edge"], BOSS_FILL_TOP, pal)
    return out


# =========================================================================== mob nameplate bar (TextDisplay)
MOB_W, MOB_H = 46, 8       # rows 0 outline, 1 trim, 2..5 fill (4 rows), 6 trim, 7 outline
MOB_X0, MOB_X1 = 3, 42     # 40 px interior
FILL4 = {
    "hostile": ["hp.3", "hp.2", "hp.2", "hp.1"],
    "ally": ["xp.3", "xp.2", "xp.2", "xp.1"],
    "trail": ["parch.5", "parch.4", "parch.4", "parch.3"],
    "shield": ["cyan.5", "cyan.4", "cyan.4", "cyan.3"],
}
MOB_STYLES = {           # trim lit/dim, end-cap metal, cap gem
    "normal": (("steel.2", "steel.1"), STEEL, None),
    "elite": (("gold.3", "gold.1"), GOLD, "legendary"),
    "rare": (("vio.3", "vio.1"), GOLD, "vio"),
}


def mob_frame(pal, style) -> Image.Image:
    trim, metal, gem = MOB_STYLES[style]
    W, H = MOB_W, MOB_H
    g = np.full((H, W), ".", dtype="<U1")
    g[0, 1:W - 1] = "o"
    g[H - 1, 1:W - 1] = "o"
    g[1:H - 1, 0] = "o"
    g[1:H - 1, W - 1] = "o"
    g[1, 1:W - 1] = "T"
    g[H - 2, 1:W - 1] = "B"
    g[2, MOB_X0:MOB_X1 + 1] = "s"
    g[3:5, MOB_X0:MOB_X1 + 1] = "b"
    g[5, MOB_X0:MOB_X1 + 1] = "l"
    for t in (1, 2, 3):
        x = MOB_X0 + round(40 * t / 4)
        g[3:5, x] = "n"
        g[5, x] = "N"
    g[1:H - 1, 1:MOB_X0] = "m"
    g[1:H - 1, MOB_X1 + 1:W - 1] = "m"
    if gem:
        for x in (1, W - 3):
            g[3:5, x:x + 2] = "g"
    return paint_roles(pal, g, {"T": trim[0], "B": trim[1]}, metal=metal, gem=gem or "hp")


def mob_fills(pal) -> dict:
    out = {}
    for key, rows in FILL4.items():
        for n in (1, 2, 4, 8, 16, 32):
            out[f"mob/{key}_{n}"] = fill_run(n, MOB_H, rows, 2, pal)
    return out


# =========================================================================== registry
# Group -> ascent. Pieces of one group share a canvas height, so one ascent aligns them all.
# Action-bar groups: the action bar text line starts at y = H - 72 (verified: Hud.extractOverlayMessage
# translates to H - 68 and draws at y - 4), glyph top = line top + 7 - ascent, so top = H - 65 - ascent.
# Top-HUD groups are relative to a boss-bar title line (line top y = 3 + 19 * index).
GROUPS = {
    "bar":    dict(ascent=-22, h=BAR_H, doc="resource bars: canvas top H-43, body H-42..H-32, fill H-40..H-34"),
    "skill":  dict(ascent=1, h=SLOT, doc="skill slots: top H-66 (icon area H-64..H-49), key tabs hang to H-44"),
    "status": dict(ascent=13, h=10, doc="status frames: H-78..H-69 (icons icon.status.*@hud at H-77)"),
    "compass": dict(ascent=10, h=CMP_H, doc="top line (y 3): canvas y 0..14, ribbon y 2..12"),
    "plate":  dict(ascent=10, h=PL_H, doc="any title line: plate from line top-3, text rows inside"),
    "toast":  dict(ascent=10, h=PL_H + 1, doc="any title line: same metrics as the plate"),
    "boss":   dict(ascent=-5, h=BOSS_H, doc="line of the boss name plate: frame 12 px below the line top"),
    "mob":    dict(ascent=7, h=MOB_H, doc="TextDisplay nameplate line: bar on its own line"),
}
# hud.font.* variants (font resona:hud_<variant>): rows the numerals are used on
FONT_BASE_ASCENT = 6       # body on the text baseline (chat, TextDisplay)
FONT_VARIANTS = {
    "bar": -25,     # inside the HP/MP trough: body on fill rows 1..5 (cell H-40..H-34)
    "skill": -5,    # cooldown seconds centred on a skill icon (cell H-60..H-54)
    "stack": 8,     # status stack count on the frame's lower-right (cell H-73..H-67)
    "boss": -9,     # inside the boss trough (cell = line top + 16)
}
# toast-strip variants for the action-bar notification rows (docs/modules/hud.md section 2): the same
# strip raised above the status row, row r strip top at H-96-17r. shift is relative to the toast
# group's ascent 10, so the variant ascents are 31/48/65; the pack build pads transparent rows.
TOAST_VARIANTS = {"toast0": -21, "toast1": -38, "toast2": -55}


def build_all(pal) -> dict:
    """glyph name -> (image, group). group None = hud.font (uses FONT_VARIANTS)."""
    g = {}

    def put(name, img, group):
        assert img.height == GROUPS[group]["h"] if group else True, (name, img.size)
        g[name] = (img, group)

    # resource bars
    put("hud.hp.frame", resource_frame(pal, "hp"), "bar")
    put("hud.hp.frame_low", resource_frame(pal, "hp", trim=("hp.2", "hp.0"), glow="hp.1"), "bar")
    put("hud.mp.frame", resource_frame(pal, "mp", mirrored=True), "bar")
    put("hud.mp.frame_low", resource_frame(pal, "mp", trim=("mp.2", "mp.0"), glow="mp.1", mirrored=True), "bar")
    fills = bar_fills(pal)
    for n in RUNS:
        put(f"hud.hp.fill_{n}", fills[f"bar/hp_{n}"], "bar")
        put(f"hud.hp.low_{n}", fills[f"bar/hp_low_{n}"], "bar")
        put(f"hud.hp.shield_{n}", fills[f"bar/shield_{n}"], "bar")
        put(f"hud.mp.fill_{n}", fills[f"bar/mp_{n}"], "bar")
        put(f"hud.bar.trail_{n}", fills[f"bar/trail_{n}"], "bar")
    put("hud.hp.edge", fills["bar/hp_edge"], "bar")
    put("hud.hp.shield_edge", fills["bar/shield_edge"], "bar")
    put("hud.mp.edge", fills["bar/mp_edge"], "bar")
    # skill bar
    put("hud.skill.slot", slot_frame(pal), "skill")
    put("hud.skill.slot_active", slot_frame(pal, "gold.5", "gold.2", corner_gem="legendary"), "skill")
    put("hud.skill.slot_ready", slot_frame(pal, "cyan.4", "cyan.2", corner_gem="cyan"), "skill")
    put("hud.skill.slot_empty", slot_frame(pal, "ink.6", "ink.4", corner=IRON_DARK, motif=True), "skill")
    put("hud.skill.glow_ready", slot_glow(pal, "cyan.5", 170), "skill")
    for k in range(1, 9):
        put(f"hud.skill.cooldown_{k}", cooldown_overlay(pal, k), "skill")
    put("hud.skill.no_mana", tint_overlay(pal, "mp.0", 150), "skill")
    put("hud.skill.silenced", tint_overlay(pal, "vio.0", 165), "skill")
    for d in (*KEY_DIGITS, *KEY_LETTERS):
        g[f"hud.skill.key_{d.lower()}"] = (key_tab(pal, d), "skill")
    # status frames
    put("hud.status.frame_buff", status_frame(pal, "gold.4", "gold.2", "gold.1"), "status")
    put("hud.status.frame_buff_flash", status_frame(pal, "gold.5", "gold.4", "gold.3"), "status")
    put("hud.status.frame_debuff", status_frame(pal, "hp.2", "hp.1", "hp.0", harmful=True), "status")
    put("hud.status.frame_debuff_flash", status_frame(pal, "hp.3", "hp.2", "hp.1", harmful=True), "status")
    # compass
    put("hud.compass.frame", compass_frame(pal), "compass")
    for ch in LETTERS:
        put(f"hud.compass.{ch}", compass_letter(pal, ch), "compass")
    put("hud.compass.tick", compass_tick(pal, False), "compass")
    put("hud.compass.tick_major", compass_tick(pal, True), "compass")
    put("hud.compass.needle", compass_needle(pal), "compass")
    put("hud.compass.quest", marker(pal, "legendary", r=4), "compass")
    # main-story quest: gold gem (side quests keep the orange one) with an ink star sigil, so the main
    # objective reads as main on the compass too, not only in the journal
    put("hud.compass.quest_main", marker(pal, ["gold.2", "gold.3", "gold.4", "gold.5", "parch.5"], glyph=[
        ".........",
        "....k....",
        "....k....",
        "..k.k.k..",
        "...kkk...",
        "...k.k...",
        ".........",
        ".........",
        ".........",
    ], r=4), "compass")
    put("hud.compass.waypoint", marker(pal, "cyan"), "compass")
    put("hud.compass.danger", marker(pal, "vio"), "compass")
    put("hud.compass.world_boss", world_boss_marker(pal), "compass")
    put("hud.compass.party", party_marker(pal), "compass")
    put("hud.compass.above", chevron(pal, True), "compass")
    put("hud.compass.below", chevron(pal, False), "compass")
    put("hud.compass.edge_left", edge_arrow(pal, True), "compass")
    put("hud.compass.edge_right", edge_arrow(pal, False), "compass")
    # plates and toasts
    for style, st in PLATE_STYLES.items():
        for k, img in plate_pieces(pal, style, st).items():
            put("hud." + k.replace("/", "."), img, "plate")
    for k, img in toast_pieces(pal).items():
        put("hud." + k.replace("/", "."), img, "toast")
    # boss
    put("hud.boss.frame", boss_frame(pal), "boss")
    put("hud.boss.frame_enrage", boss_frame(pal, True), "boss")
    put("hud.boss.pip", boss_pip(pal, True), "boss")
    put("hud.boss.pip_spent", boss_pip(pal, False), "boss")
    for k, img in boss_fills(pal).items():
        put("hud." + k.replace("/", "."), img, "boss")
    # mob nameplate
    put("hud.mob.frame", mob_frame(pal, "normal"), "mob")
    put("hud.mob.frame_elite", mob_frame(pal, "elite"), "mob")
    put("hud.mob.frame_rare", mob_frame(pal, "rare"), "mob")
    for k, img in mob_fills(pal).items():
        put("hud." + k.replace("/", "."), img, "mob")
    # numerals
    for k, img in hud_font(pal).items():
        fam, ch = k.split("/")
        g[f"hud.{'font' if fam == 'font' else 'small'}.{ch}"] = (img, None)
    return g


def generate(ctx):
    for name, (img, _group) in build_all(ctx.palette).items():
        ctx.gen_images[name] = img
