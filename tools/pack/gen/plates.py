"""World name plates (font ``resona:plate``): NPC name plates and every other world hologram
(shrine names, ground item names, training dummies, rift entrances, statue plaques).

docs/modules/npc_presentation.md §4-§5. A plate is two billboarded text displays: the back layer draws the
plate (left cap + power-of-two body runs + right cap, ``gg.resona.mob.logic.GlyphLine``), the front layer,
0.015 blocks closer to the camera, draws the kind gems and the text (Galmuri line fonts
``resona:screen/heading_5`` / ``body_22`` / ``body_6`` on the same text line). Both layers end at the same
advance so they centre identically.

Vertical model (glyph top = text line top + 7 - ascent, docs/ART.md §9): every plate's top row sits 5 px
above the line top, so the heading line font (glyph tops at line top - 1) lands on plate row 4.

  tall  (33 px)  row 0 brass trim, 1 light, 2-3 pad, 4-14 name, 15-20 gap, 21-29 role, 30-31 pad, 32 rim
  short (18 px)  row 0 brass trim, 1 light, 2-3 pad, 4-14 name, 15-16 pad, 17 rim
                 (a body-font line, glyph tops at line top + 0, is centred in the same short plate)

Light comes from the top-left: brass trim lit at the left end and shaded toward the right, a lit inner
row under the trim, ink side rims, a darker bottom rim. Corners are cut (1 px) so the silhouette reads as a
small enamel sign, not a box. Gems are 3x3 faceted diamonds riding the trim over each end; a gem whose colour
is close to the trim (brass/gold kinds) gets an ink ring so it separates from the brass.

NPC and training-dummy plates also hang a pointer under the middle of the bottom rim: a 9x5 enamel tag in the
kind colour that points down at its owner (front layer, ``plate.pointer.<kind>`` short / ``@tall``). It gives the
plate a tag silhouette instead of a bare bar, carries the kind colour at C/D distances where the gems are a few
pixels and the role row is gone, and tells which head a plate belongs to where NPCs stand close together.
"""
from __future__ import annotations

from PIL import Image

from .draw import Canvas

ASCENT = 12            # plate top = line top - 5
CAP = 3                # cap width (columns 0..2 of the plate)
RUNS = [1, 2, 4, 8, 16, 32, 64, 128]
HEIGHTS = {"tall": 33, "short": 18}

# trim: brass, lit at the left cap, plain over the body, shaded at the right cap
TRIM_LIT, TRIM, TRIM_SHADE = "gold.4", "gold.3", "gold.2"
LIGHT = "ink.4"        # lit inner row under the trim
BODY = "ink.2"
RIM = "ink.1"
SIDE_LIT = "ink.3"     # left inner column (lit side)

# gem colour ramps: (light, base, shade, ring) - ring None = no ink ring
GEMS = {
    # NPC kinds (gg.resona.npc.model.NpcKind)
    "merchant": ("gold.5", "gold.4", "gold.2", "ink.1"),
    "facility": ("mp.3", "feedback.3", "mp.1", None),
    "trainer": ("hp.3", "hp.2", "hp.1", None),
    "rift": ("vio.5", "vio.4", "vio.2", None),
    "guard": ("steel.3", "steel.2", "steel.0", None),
    "resident": ("parch.5", "parch.4", "parch.2", None),
    # world holograms
    "shrine": ("cyan.5", "cyan.4", "cyan.2", None),
    "shrine_idle": ("ui.3", "ui.2", "ui.1", None),
    "statue": ("gold.5", "gold.4", "gold.2", "ink.1"),
}
for _r in ("common", "uncommon", "rare", "epic", "legendary", "mythic", "set"):
    GEMS[f"rarity_{_r}"] = (f"{_r}.3", f"{_r}.2", f"{_r}.1", None)
GEMS["rarity_legendary"] = ("legendary.3", "legendary.2", "legendary.1", "ink.1")

# pointer: the NPC kinds and the training dummy (guard); same ramps as the gems
POINTERS = ("merchant", "facility", "trainer", "rift", "guard", "resident")
POINTER_W, POINTER_H = 9, 5

GEM_SIZE = 7           # canvas 7x7: 5x5 faceted diamond in a 1 px ink ring
GEM_ASCENT = 15        # canvas top = line top - 8 -> gem centre on plate row 0 (the trim)
GEM_X = 1              # left gem canvas x (centre on plate column 4); right gem at width - GEM_X - GEM_SIZE


def plate_column(h: int, kind: str) -> list[str | None]:
    """Colours of one plate column top -> bottom. kind: body | edge (cut corner, outer rim) | lit | shade."""
    col: list[str | None] = []
    for y in range(h):
        if kind == "edge":
            col.append(None if y in (0, h - 1) else RIM)
        elif y == 0:
            col.append({"lit": TRIM_LIT, "shade": TRIM_SHADE}.get(kind, TRIM))
        elif y == h - 1:
            col.append(RIM)
        elif y == 1:
            col.append(LIGHT)
        elif kind == "lit":
            col.append(SIDE_LIT)
        else:
            col.append(BODY)
    return col


def _draw_cols(pal, h, kinds) -> Image.Image:
    cv = Canvas(len(kinds), h, pal)
    for x, k in enumerate(kinds):
        for y, ref in enumerate(plate_column(h, k)):
            if ref:
                cv.px(x, y, ref)
    return cv.image()


def cap_left(pal, h):
    return _draw_cols(pal, h, ["edge", "lit", "body"])


def cap_right(pal, h):
    # mirrored silhouette, but no lit inner column (light stays top-left)
    img = _draw_cols(pal, h, ["body", "body", "edge"])
    cv = Canvas(CAP, h, pal)
    cv.paste(img, 0, 0)
    cv.px(0, 0, TRIM)
    cv.px(1, 0, TRIM_SHADE)
    return cv.image()


def run(pal, h, n):
    return _draw_cols(pal, h, ["body"] * n)


def gem(pal, name) -> Image.Image:
    """Faceted diamond (Manhattan radius 2) in an ink ring, centred on the canvas: lit facets top-left,
    shaded bottom-right, one specular pixel."""
    light, base, shade, _ring = GEMS[name]
    c = GEM_SIZE // 2
    cv = Canvas(GEM_SIZE, GEM_SIZE, pal)
    for y in range(GEM_SIZE):
        for x in range(GEM_SIZE):
            dx, dy = x - c, y - c
            d = abs(dx) + abs(dy)
            if d == 3:
                cv.px(x, y, "ink.1")
            elif d <= 2:
                s = dx + dy
                cv.px(x, y, light if s < 0 else base if s == 0 else shade)
    cv.px(c - 1, c, "parch.5")
    return cv.image()


def pointer(pal, name) -> Image.Image:
    """Downward enamel tag under the plate's bottom rim, 9x5: ink outline, lit left facet, shaded right facet,
    a parchment glint on the lit side. Row 0 sits right under the rim, so the tag reads as part of the plate."""
    light, base, shade, _ring = GEMS[name]
    i, L, B, S = "ink.1", light, base, shade
    rows = [
        [i, L, L, L, B, B, S, S, i],
        [None, i, L, L, B, S, S, i, None],
        [None, None, i, L, B, S, i, None, None],
        [None, None, None, i, S, i, None, None, None],
        [None, None, None, None, i, None, None, None, None],
    ]
    cv = Canvas(POINTER_W, POINTER_H, pal)
    for y, row in enumerate(rows):
        for x, ref in enumerate(row):
            if ref:
                cv.px(x, y, ref)
    cv.px(2, 0, "parch.5")
    return cv.image()


def images(pal) -> dict[str, Image.Image]:
    out = {}
    for size, h in HEIGHTS.items():
        out[f"plate/{size}_left"] = cap_left(pal, h)
        out[f"plate/{size}_right"] = cap_right(pal, h)
        for n in RUNS:
            out[f"plate/{size}_run_{n}"] = run(pal, h, n)
    for g in GEMS:
        out[f"plate/gem_{g}"] = gem(pal, g)
    for k in POINTERS:
        out[f"plate/pointer_{k}"] = pointer(pal, k)
    return out


def generate(ctx):
    for name, img in images(ctx.palette).items():
        ctx.gen_images[name] = img


# --------------------------------------------------------------------------- preview mock
def mock_plate(pal, width: int, size: str, gem_name: str, with_pointer: bool = False) -> Image.Image:
    """Assembles a plate exactly like gg.resona.ui.world.PlateLayout (back layer + gems, optional pointer), for
    previews."""
    h = HEIGHTS[size]
    cv = Canvas(width, h + 3 + POINTER_H, pal)
    imgs = images(pal)
    cv.paste(imgs[f"plate/{size}_left"], 0, 3)
    x, rem = CAP, width - 2 * CAP
    for n in reversed(RUNS):
        while rem >= n:
            cv.paste(imgs[f"plate/{size}_run_{n}"], x, 3)
            x += n
            rem -= n
    cv.paste(imgs[f"plate/{size}_right"], width - CAP, 3)
    g = imgs[f"plate/gem_{gem_name}"]
    cv.paste(g, GEM_X, 0)
    cv.paste(g, width - GEM_X - GEM_SIZE, 0)
    if with_pointer and gem_name in POINTERS:
        cv.paste(imgs[f"plate/pointer_{gem_name}"], (width - POINTER_W) // 2, 3 + h)
    return cv.image()
