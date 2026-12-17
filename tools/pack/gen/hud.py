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
IRON_DARK = ["ink.1", "ink.3", "ink.5", "ink.6", "ui.2"]            # blackened iron (dissonant pieces)


def gem_ramp(r: str) -> list[str]:
    """Gem colours for gem_tones 0..4 from a 4-step palette ramp (+ cream specular)."""
    return [f"{r}.0", f"{r}.1", f"{r}.2", f"{r}.3", "parch.5"]


# fill columns: 5 rows top -> bottom (top highlight, body, body, lower body, bottom shade)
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


def paint_gem(cv: Canvas, mask: np.ndarray, ramp, ox=0, oy=0):
    tone = gem_tones(mask)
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


def mirror_img(img: Image.Image) -> Image.Image:
    return img.transpose(Image.FLIP_LEFT_RIGHT)


def fill_run(width: int, height: int, rows: list[str], top: int, pal) -> Image.Image:
    cv = Canvas(width, height, pal)
    for i, ref in enumerate(rows):
        cv.hline(0, width - 1, top + i, ref)
    return cv.image()


# =========================================================================== resource bars
BAR_W, BAR_H = 81, 11     # bar body is rows 1..9; the gem socket uses the full 11 rows
BAR_FILL_TOP = 3          # fill rows 3..7
BAR_X0 = 11               # first interior (fill) column, HP orientation (gem socket on the left)
BAR_X1 = 77               # last interior column  -> 67 px of fill


def resource_roles() -> np.ndarray:
    """Role grid of the HP bar frame (socket on the left). See paint_roles for the role letters."""
    W, H = BAR_W, BAR_H
    g = np.full((H, W), ".", dtype="<U1")
    g[1, 6:W - 1] = "o"
    g[9, 6:W - 1] = "o"
    g[2, 6:W - 1] = "T"
    g[8, 6:W - 1] = "B"
    g[3, BAR_X0:BAR_X1 + 1] = "s"
    g[4:7, BAR_X0:BAR_X1 + 1] = "b"
    g[7, BAR_X0:BAR_X1 + 1] = "l"
    g[3:8, BAR_X0] = "s"
    span = BAR_X1 - BAR_X0 + 1
    for q in (1, 2, 3):                       # engraved quarter notches on the trough floor
        x = BAR_X0 + round(span * q / 4)
        g[4:7, x] = "n"
        g[7, x] = "N"
    # inner end cap: 2 px bevelled gold block, chamfered outline
    g[2:9, BAR_X1 + 1:BAR_X1 + 3] = "m"
    g[2:9, W - 1] = "o"
    g[1, W - 1] = "."
    g[9, W - 1] = "."
    g[2, W - 2] = "o"
    g[8, W - 2] = "o"
    ys, xs = np.mgrid[0:H, 0:W]
    d = np.abs(xs - 5) + np.abs(ys - 5)
    g[d == 5] = "o"
    g[(d == 3) | (d == 4)] = "m"
    g[d <= 2] = "g"
    collar = (slice(3, 8), slice(6, BAR_X0))
    sub = g[collar]
    sub[d[collar] > 2] = "m"                  # collar joining socket and trough
    return g


def paint_roles(pal, roles: np.ndarray, colors: dict, metal=GOLD, gem="hp", post=GOLD) -> Image.Image:
    """Paints a role grid (already in its final orientation, so bevels light from the top-left).

    Roles: o outline, T/B top/bottom trim, s/b/l trough shadow/body/lip, n/N notch groove/lip,
    m metal (bevelled), g gem, p end post, G glow (alpha).
    """
    h, w = roles.shape
    cv = Canvas(w, h, pal)
    mt = bevel_tones(roles == "m")
    gt = gem_tones(roles == "g")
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
    if mirrored:
        roles = roles[:, ::-1]
    return paint_roles(pal, roles, {"T": trim[0], "B": trim[1], "G": glow or "ink.0"}, metal=socket, gem=gem)


def bar_fills(pal) -> dict:
    out = {}
    for key in ("hp", "hp_low", "trail", "shield", "mp"):
        for n in RUNS:
            out[f"bar/{key}_{n}"] = fill_run(n, BAR_H, FILL5[key], BAR_FILL_TOP, pal)
    for key in ("hp_edge", "mp_edge", "shield_edge"):
        out[f"bar/{key}"] = fill_run(1, BAR_H, FILL5[key], BAR_FILL_TOP, pal)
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
KEY_W, KEY_H = 7, 8
KEY_CANVAS_H = 23          # slot canvas (20) + 3 px overhang; tab drawn at rows 15..22


def key_tab(pal, digit: str) -> Image.Image:
    cv = Canvas(SLOT, KEY_CANVAS_H, pal)
    ox, oy = (SLOT - KEY_W) // 2, KEY_CANVAS_H - KEY_H
    w, h = KEY_W, KEY_H
    cv.hline(ox + 1, ox + w - 2, oy, "ink.1")
    cv.hline(ox + 1, ox + w - 2, oy + h - 1, "ink.1")
    cv.vline(ox, oy + 1, oy + h - 2, "ink.1")
    cv.vline(ox + w - 1, oy + 1, oy + h - 2, "ink.1")
    cv.rect(ox + 1, oy + 1, ox + w - 2, oy + h - 2, "ink.3")
    cv.hline(ox + 1, ox + w - 2, oy + 1, "ink.4")
    cv.hline(ox + 1, ox + w - 2, oy + h - 2, "ink.2")
    m = grid_mask(KEY_DIGITS[digit])
    for y in range(5):
        for x in range(3):
            if m[y, x]:
                cv.px(ox + 2 + x, oy + 1 + y + (1 if False else 0), "gold.5" if y < 2 else "gold.4")
    return cv.image()


# =========================================================================== status frames
def status_frame(pal, lit, base, dim, back_alpha=235) -> Image.Image:
    """10x10 status frame: coloured bevelled ring (chamfered) around an 8x8 dark backdrop."""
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
    "percent": ["#..#", "...#", "..#.", ".#..", "#..#"],
    "plus": ["...", ".#.", "###", ".#.", "..."],
    "minus": ["...", "...", "###", "...", "..."],
    "dot": ["." , ".", ".", ".", "#"],
    "comma": ["..", "..", "..", ".#", "#."],
    "colon": [".", "#", ".", "#", "."],
    "x": ["...", "#.#", ".#.", "#.#", "..."],
    "s": ["...", ".##", "#..", "..#", "##."],
}
HUD_FONT_FILL = ["parch.5", "parch.5", "ui.3", "ui.3", "parch.4"]


def outlined(mask: np.ndarray, pal, fill_rows) -> Image.Image:
    h, w = mask.shape
    cv = Canvas(w + 2, h + 2, pal)
    big = np.pad(mask, 1)
    ol = outline_of(big, diagonal=True)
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
    return out


# =========================================================================== shared: socketed ribbon
def ribbon_roles(width: int, height: int, top: int, x0: int, x1: int, sock_r: int, sockets=(True, True),
                 interior=True) -> np.ndarray:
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
        g[(d >= sock_r - 2) & (d < sock_r)] = "m"
        g[d <= sock_r - 3] = "g"
        # collar: from the socket centre to the ribbon interior start
        cols = slice(cx + 1, x0 + 1) if side == 0 else slice(x1, cx)
        rows = slice(top + 2, bot - 1)
        sub = g[rows, cols]
        sub[d[rows, cols] > sock_r - 3] = "m"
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
    glyph = outlined_img(m, pal, fill)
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


def marker(pal, ramp: str, glyph=None, r=3) -> Image.Image:
    """Diamond map marker (outlined, bevelled gem) centred on the ribbon body, optional ink sigil."""
    size = 2 * r + 1
    cv = cmp_canvas(pal, size)
    m = diamond_mask(size, size, r, r, r - 1)
    oy = CMP_TOP + 1 + (9 - size) // 2 + 1
    paint_mask(cv, outline_of(m), "ink.1", ox=0, oy=oy)
    paint_gem(cv, m, gem_ramp(ramp), ox=0, oy=oy)
    if glyph:
        paint_grid(cv, glyph, {"k": "ink.1", "w": "parch.5"}, 0, oy)
    return cv.image()


def chevron(pal, up: bool, ramp="gold") -> Image.Image:
    cv = cmp_canvas(pal, 5)
    rows = ["..4..", ".4.3.", "4...2"] if up else ["4...2", ".3.2.", "..2.."]
    rows = [r.replace(".", " ") for r in rows]
    keys = {"4": f"{ramp}.4", "3": f"{ramp}.3", "2": f"{ramp}.2"}
    y = 0 if up else CMP_H - 3
    for yy, row in enumerate(rows):
        for xx, ch in enumerate(row):
            if ch in keys:
                cv.px(xx, y + yy, keys[ch])
    # dark backing so the chevron reads on the sky
    a = cv.a
    mask = a[..., 3] > 0
    ol = outline_of(mask)
    for yy, xx in zip(*np.nonzero(ol)):
        cv.px(xx, yy, "ink.1", 200)
    return cv.image()


def edge_arrow(pal, left: bool) -> Image.Image:
    cv = cmp_canvas(pal, 5)
    rows = ["...o.", "..o4o", ".o43o", "o432o", ".o32o", "..o2o", "...o."] if left else \
           [".o...", "o4o..", "o43o.", "o332o", "o32o.", "o2o..", ".o..."]
    paint_grid(cv, rows, {"o": "ink.1", "4": "gold.5", "3": "gold.4", "2": "gold.2"}, 0, CMP_TOP + 2)
    return cv.image()


def outlined_img(mask, pal, fill_rows):
    return outlined(mask, pal, fill_rows)


# =========================================================================== name plate (zone / boss name)
PL_H = 14                  # rows 0 outline, 1 trim, 2..11 body, 12 trim, 13 outline; text rows 3..10
PL_CAP = 13                # cap width
PL_EDGE = {0: 10, 1: 9, 2: 9, 3: 8, 4: 8, 5: 7, 6: 6}   # chevron point outline x per row (mirrored below)
PL_RUNS = [1, 2, 4, 8, 16, 32, 64, 128]

PLATE_STYLES = {
    "plate": dict(trim=("gold.3", "gold.1"), arc=("cyan.3", "cyan.2"), gem="cyan", metal=GOLD),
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
    arc_in = {3: 4, 4: 3, 5: 3, 6: 3, 7: 3, 8: 3, 9: 3, 10: 4}
    arc_out = {2: 1, 3: 0, 4: 0, 5: 0, 6: 0, 7: 0, 8: 0, 9: 0, 10: 0, 11: 1}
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
TOAST_KINDS = {"info": "cyan", "quest": "gold", "loot": "legendary", "level": "xp", "warn": "hp",
               "hush": "vio"}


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
        g[(d == 5) | (d == 6)] = "m"
        g[d <= 4] = "g"
        sub = g[3:11, 8:W]
        sub[d[3:11, 8:W] > 4] = "m"
        g[14, :] = np.where(d[14, :] == 7, "o", ".")
        ramp_name = "gold" if ramp == "gold" else ramp
        gem = {"gold": "legendary"}.get(ramp_name, ramp_name)
        out[f"toast/left_{kind}"] = paint_roles(pal, g, {"T": "gold.3", "B": "gold.1", "b": ("ink.1", 235)},
                                                metal=GOLD, gem=gem)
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
BOSS_X0 = BOSS_SOCK + 6    # 13
BOSS_X1 = BOSS_X0 + BOSS_IN - 1
BOSS_W = BOSS_X1 + 6 + BOSS_SOCK + 1


def boss_frame(pal, enraged=False) -> Image.Image:
    g = ribbon_roles(BOSS_W, BOSS_H, BOSS_TOP, BOSS_SOCK, BOSS_W - 1 - BOSS_SOCK, BOSS_SOCK)
    g[BOSS_TOP + 2, BOSS_X0:BOSS_X1 + 1] = "s"
    g[BOSS_TOP + 2:BOSS_H - BOSS_TOP - 2, BOSS_X0] = "s"
    # tenth notches (every 10 %) on the trough floor, deeper at the quarters
    for t in range(1, 10):
        x = BOSS_X0 + round(BOSS_IN * t / 10)
        g[BOSS_FILL_TOP + 2:BOSS_FILL_TOP + 4, x] = "n"
        g[BOSS_FILL_TOP + 4, x] = "N"
    # dissonant spikes: shards above/below each socket
    for cx in (BOSS_SOCK, BOSS_W - 1 - BOSS_SOCK):
        pass
    trim = ("hp.2", "hp.0") if enraged else ("vio.3", "vio.1")
    return paint_roles(pal, g, {"T": trim[0], "B": trim[1]}, metal=IRON_DARK if not enraged else OLD_GOLD,
                       gem="hp" if enraged else "vio")


def boss_pip(pal, lit: bool) -> Image.Image:
    cv = Canvas(5, BOSS_H, pal)
    m = diamond_mask(5, 5, 2, 2, 1)
    paint_mask(cv, outline_of(m), "ink.1", oy=BOSS_TOP - 1)
    if lit:
        paint_gem(cv, m, gem_ramp("legendary"), oy=BOSS_TOP - 1)
    else:
        paint_metal(cv, m, IRON_DARK, oy=BOSS_TOP - 1)
    return cv.image()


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
MOB_W, MOB_H = 44, 6       # interior 40 px (x 2..41), fill rows 1..4
MOB_X0, MOB_X1 = 2, 41
FILL4 = {
    "hostile": ["hp.3", "hp.2", "hp.1", "hp.0"],
    "ally": ["xp.3", "xp.2", "xp.1", "xp.0"],
    "trail": ["parch.5", "parch.4", "parch.3", "parch.2"],
    "shield": ["cyan.5", "cyan.4", "cyan.3", "cyan.2"],
}
MOB_STYLES = {"normal": (STEEL, None), "elite": (GOLD, "legendary"), "rare": (GOLD, "vio")}


def mob_frame(pal, style) -> Image.Image:
    metal, gem = MOB_STYLES[style]
    cv = Canvas(MOB_W, MOB_H, pal)
    cv.hline(1, MOB_W - 2, 0, "ink.1")
    cv.hline(1, MOB_W - 2, MOB_H - 1, "ink.1")
    cv.vline(0, 1, MOB_H - 2, "ink.1")
    cv.vline(MOB_W - 1, 1, MOB_H - 2, "ink.1")
    cv.hline(MOB_X0, MOB_X1, 1, "ink.0")
    cv.rect(MOB_X0, 2, MOB_X1, 3, "ink.2")
    cv.hline(MOB_X0, MOB_X1, 4, "ink.3")
    # end posts
    for x, lit in ((1, True), (MOB_W - 2, False)):
        cv.vline(x, 1, MOB_H - 2, metal[2] if lit else metal[1])
        cv.px(x, 1, metal[3] if lit else metal[2])
        cv.px(x, MOB_H - 2, metal[1] if lit else metal[0])
    for t in (1, 2, 3):
        x = MOB_X0 + round(40 * t / 4)
        cv.vline(x, 2, 3, "ink.1")
    img = cv.image()
    if gem:
        # elite / rare: corner gems on the end posts (3x3 diamonds overhanging by one pixel)
        big = Canvas(MOB_W, MOB_H, pal)
        big.a[:] = np.asarray(img)
        gr = gem_ramp(gem)
        for x in (1, MOB_W - 2):
            big.px(x, 2, gr[3])
            big.px(x, 3, gr[1])
        img = big.image()
    return img


def mob_fills(pal) -> dict:
    out = {}
    for key, rows in FILL4.items():
        for n in (1, 2, 4, 8, 16, 32):
            out[f"mob/{key}_{n}"] = fill_run(n, MOB_H, rows, 1, pal)
    return out


# =========================================================================== registry
def build_all(pal) -> dict:
    imgs = {}
    # resource bars
    imgs["bar/hp_frame"] = resource_frame(pal, "hp")
    imgs["bar/hp_frame_low"] = resource_frame(pal, "hp", trim=("hp.2", "hp.0"), socket=GOLD, glow="hp.1")
    imgs["bar/mp_frame"] = resource_frame(pal, "mp", mirrored=True)
    imgs["bar/mp_frame_low"] = resource_frame(pal, "mp", trim=("mp.2", "mp.0"), glow="mp.1", mirrored=True)
    imgs.update(bar_fills(pal))
    # skill bar
    imgs["skill/slot"] = slot_frame(pal)
    imgs["skill/slot_active"] = slot_frame(pal, "gold.5", "gold.2", corner_gem="gold")
    imgs["skill/slot_ready"] = slot_frame(pal, "cyan.4", "cyan.2", corner_gem="cyan")
    imgs["skill/slot_empty"] = slot_frame(pal, "ink.6", "ink.4", corner=IRON_DARK, motif=True)
    imgs["skill/glow_ready"] = slot_glow(pal, "cyan.5", 170)
    for k in range(1, 9):
        imgs[f"skill/cooldown_{k}"] = cooldown_overlay(pal, k)
    imgs["skill/no_mana"] = tint_overlay(pal, "mp.0", 150)
    imgs["skill/silenced"] = tint_overlay(pal, "vio.0", 165)
    for d in KEY_DIGITS:
        imgs[f"skill/key_{d}"] = key_tab(pal, d)
    # status frames
    imgs["status/frame_buff"] = status_frame(pal, "gold.4", "gold.2", "gold.1")
    imgs["status/frame_buff_flash"] = status_frame(pal, "gold.5", "gold.4", "gold.3")
    imgs["status/frame_debuff"] = status_frame(pal, "hp.2", "hp.1", "hp.0")
    imgs["status/frame_debuff_flash"] = status_frame(pal, "hp.3", "hp.2", "hp.1")
    # top HUD
    imgs["compass/frame"] = compass_frame(pal)
    for ch in LETTERS:
        imgs[f"compass/{ch}"] = compass_letter(pal, ch)
    imgs["compass/tick"] = compass_tick(pal, False)
    imgs["compass/tick_major"] = compass_tick(pal, True)
    imgs["compass/needle"] = compass_needle(pal)
    imgs["compass/quest"] = marker(pal, "legendary", ["...", "...", "...k", "...k", "...", "...k"])
    imgs["compass/waypoint"] = marker(pal, "cyan")
    imgs["compass/danger"] = marker(pal, "vio")
    imgs["compass/party"] = marker(pal, "xp", r=2)
    imgs["compass/above"] = chevron(pal, True)
    imgs["compass/below"] = chevron(pal, False)
    imgs["compass/edge_left"] = edge_arrow(pal, True)
    imgs["compass/edge_right"] = edge_arrow(pal, False)
    for name, st in PLATE_STYLES.items():
        imgs.update(plate_pieces(pal, name, st))
    imgs.update(toast_pieces(pal))
    imgs["boss/frame"] = boss_frame(pal)
    imgs["boss/frame_enrage"] = boss_frame(pal, True)
    imgs["boss/pip"] = boss_pip(pal, True)
    imgs["boss/pip_spent"] = boss_pip(pal, False)
    imgs.update(boss_fills(pal))
    for st in MOB_STYLES:
        imgs[f"mob/frame_{st}" if st != "normal" else "mob/frame"] = mob_frame(pal, st)
    imgs.update(mob_fills(pal))
    # numerals
    imgs.update(hud_font(pal))
    return imgs


def generate(ctx):
    for k, img in build_all(ctx.palette).items():
        ctx.gen_images[f"hud/{k}"] = img
