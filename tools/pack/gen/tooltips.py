"""Tooltip styles: assets/resona/textures/gui/sprites/tooltip/<style>_{background,frame}.png.

Client facts (verified in 26.4 TooltipRenderUtil): the item component ``tooltip_style: resona:<style>``
resolves to sprites ``resona:tooltip/<style>_background`` and ``resona:tooltip/<style>_frame``; both are
blitted over the rect (x-12, y-12, w+24, h+24) where (x, y, w, h) is the text box. Hence:

    sprite offset 0..5   free margin (ornaments may extend here)
    offset 6             outer ink outline
    offset 7             frame line (rarity color)
    offset 8             inner dark rim
    offset 9             inner glow (epic and above)
    offset 12            first text pixel

Corners are 16x16 ornament zones (nine-slice border 16, tile period 8). A one-line tooltip is exactly
32 px tall, so the corners never overlap vertically.
"""
from __future__ import annotations

import numpy as np

from .draw import Canvas, bevel_tones, gem_tones, parse_grid

SIZE = 40          # sprite size
BORDER = 16        # frame nine-slice border
BG_BORDER = 8
C = 7              # ornament centre (on the frame corner)

METALS = {
    "steel": ["steel.0", "steel.1", "steel.2", "steel.3", "ui.3"],
    "bronze": ["bronze.0", "bronze.1", "bronze.2", "bronze.3", "gold.5"],
    "gold": ["gold.1", "gold.2", "gold.3", "gold.4", "gold.5"],
    "old_gold": ["gold.0", "gold.1", "gold.2", "gold.3", "gold.4"],
}

# style -> parameters. line_lit / line_dim: frame line on lit (top/left) and shaded (bottom/right) sides.
STYLES = {
    "common":    dict(r="common",    line_lit="common.1",    line_dim="common.0",    ornament="chamfer"),
    "uncommon":  dict(r="uncommon",  line_lit="uncommon.1",  line_dim="uncommon.0",  ornament="bead"),
    "rare":      dict(r="rare",      line_lit="rare.2",      line_dim="rare.1",      ornament="diamond", metal="steel", dr=3, gr=1),
    "epic":      dict(r="epic",      line_lit="epic.2",      line_dim="epic.1",      ornament="diamond", metal="steel", dr=4, gr=2,
                      glow=True),
    "legendary": dict(r="legendary", line_lit="legendary.2", line_dim="legendary.1", ornament="diamond", metal="old_gold", dr=5, gr=2,
                      glow=True),
    "mythic":    dict(r="mythic",    line_lit="mythic.2",    line_dim="mythic.1",    ornament="diamond", metal="gold", dr=5, gr=3,
                      glow=True),
    "set":       dict(r="set",       line_lit="set.2",       line_dim="set.1",       ornament="diamond", metal="bronze", dr=4, gr=2,
                      glow=True),
}


def _corner_roles(st) -> np.ndarray:
    """Builds the 16x16 top-left corner as a role grid.

    Roles: '.' empty, 'o' outline, 'f' frame line, 'i' inner rim, 'h' inner glow, 'm' metal, 'g' gem.
    """
    g = np.full((BORDER, BORDER), ".", dtype="<U1")
    # base L-shaped frame with a square corner
    g[6, 6:] = "o"
    g[6:, 6] = "o"
    g[7, 7:] = "f"
    g[7:, 7] = "f"
    g[8, 8:] = "i"
    g[8:, 8] = "i"
    if st.get("glow"):
        g[9, 9:] = "h"
        g[9:, 9] = "h"
    orn = st["ornament"]
    if orn == "chamfer":
        g[6, 6] = g[6, 7] = g[7, 6] = "."
        g[7, 7] = "o"
    elif orn == "bead":
        bead = parse_grid([
            "..ooo..",
            ".ogggo.",
            "ogggggo",
            "ogggggo",
            "ogggggo",
            ".ogggo.",
            "..ooo..",
        ])
        for y in range(7):
            for x in range(7):
                ch = bead[y, x]
                if ch != ".":
                    g[C - 3 + y, C - 3 + x] = ch
                elif g[C - 3 + y, C - 3 + x] != "." and (x < 3 or y < 3):
                    g[C - 3 + y, C - 3 + x] = "."
    elif orn == "diamond":
        dr, gr = st["dr"], st["gr"]
        for y in range(BORDER):
            for x in range(BORDER):
                d = abs(x - C) + abs(y - C)
                if d <= gr:
                    g[y, x] = "g"
                elif d <= dr:
                    g[y, x] = "m"
                elif d == dr + 1:
                    g[y, x] = "o"
                elif g[y, x] == "h" and d <= dr + 2:
                    g[y, x] = "."       # keep the glow line off the ornament outline
    return g


def _paint_corner(cv: Canvas, roles: np.ndarray, ox: int, oy: int, st, side_h: str, side_v: str):
    """Paints a (mirrored) role grid at a canvas offset; shading is computed in final orientation."""
    r = st["r"]
    metal = METALS[st.get("metal", "steel")]
    gem = [f"{r}.0", f"{r}.1", f"{r}.2", f"{r}.3", "parch.5"]
    mtone = bevel_tones(roles == "m")
    gtone = gem_tones(roles == "g")
    h, w = roles.shape
    for y in range(h):
        for x in range(w):
            ch = roles[y, x]
            X, Y = ox + x, oy + y
            if ch == "m":
                cv.px(X, Y, metal[mtone[y, x]])
            elif ch == "g":
                cv.px(X, Y, gem[gtone[y, x]])
            elif ch in ("F", "V"):
                lit = side_v == "top" if ch == "F" else side_h == "left"
                cv.px(X, Y, st["line_lit"] if lit else st["line_dim"])
            else:
                _paint_simple(cv, ch, X, Y, st)


def _paint_simple(cv, ch, x, y, st):
    r = st["r"]
    if ch == "o":
        cv.px(x, y, "ink.1")
    elif ch == "i":
        cv.px(x, y, "ink.0")
    elif ch == "h":
        cv.px(x, y, f"{r}.1", 110)


def build_frame(pal, st):
    cv = Canvas(SIZE, SIZE, pal)
    base = _corner_roles(st)
    # tag frame-line pixels with the arm they belong to (horizontal arm -> top/bottom side)
    for y in range(BORDER):
        for x in range(BORDER):
            if base[y, x] == "f":
                base[y, x] = "F" if x >= y else "V"
    # straight edges replicate the last column of the corner's horizontal arm
    edge = base[:, BORDER - 1]
    for t in range(BORDER, SIZE - BORDER):
        for d in range(BORDER):
            ch = edge[d]
            for (x, y, side) in ((t, d, "top"), (t, SIZE - 1 - d, "bottom"), (d, t, "left"), (SIZE - 1 - d, t, "right")):
                if ch == "F":
                    cv.px(x, y, st["line_lit"] if side in ("top", "left") else st["line_dim"])
                else:
                    _paint_simple(cv, ch, x, y, st)
    _paint_corner(cv, base, 0, 0, st, "left", "top")
    _paint_corner(cv, base[:, ::-1], SIZE - BORDER, 0, st, "right", "top")
    _paint_corner(cv, base[::-1, :], 0, SIZE - BORDER, st, "left", "bottom")
    _paint_corner(cv, base[::-1, ::-1], SIZE - BORDER, SIZE - BORDER, st, "right", "bottom")
    return cv.image()


def build_background(pal):
    cv = Canvas(SIZE, SIZE, pal)
    # 250, not 242: at 242 the gold seats and lock icons of the menu behind showed through as boxes around
    # tooltip words (art-director critique of the uiux pass, professions menu)
    cv.rect(7, 7, SIZE - 8, SIZE - 8, "ink.1", 250)
    for x, y in ((7, 7), (SIZE - 8, 7), (7, SIZE - 8), (SIZE - 8, SIZE - 8)):
        cv.a[y, x] = 0
    return cv.image()


def generate(ctx):
    pal = ctx.palette
    bg = build_background(pal)
    for style, st in STYLES.items():
        base = f"assets/resona/textures/gui/sprites/tooltip/{style}"
        ctx.put_png(base + "_background.png", bg, {
            "gui": {"scaling": {"type": "nine_slice", "width": SIZE, "height": SIZE, "border": BG_BORDER,
                                "stretch_inner": True}}})
        frame = build_frame(pal, st)
        ctx.put_png(base + "_frame.png", frame, {
            "gui": {"scaling": {"type": "nine_slice", "width": SIZE, "height": SIZE, "border": BORDER,
                                "stretch_inner": True}}})
        ctx.add_preview("tooltips", style, frame, background=bg, border=BORDER, bg_border=BG_BORDER,
                        rarity=st["r"])
    ctx.manifest["tooltip_styles"] = [f"resona:{s}" for s in STYLES]
