"""Screen framework art (gg.resona.ui.screen): panel frames, slot pieces, plates, portrait and banner.

Glyphs are declared in resourcepack/glyphs/screen.yml (single pieces) and screen_rows.yml (pieces that
sit on a slot row, with variants ``@r1..@r5`` shifted 18 px per row). Asset names are listed in
docs/modules/screen.md; keep them stable (the plugin refers to them by name, see ``Art.java``).

Coordinates below are GUI pixels relative to the chest's top-left (x 0..175), like the plugin's
``Grid``. Panels are 304 px wide (chest x -64..239) and split into two 152 px halves ``.l`` / ``.r``
because the client's glyph atlas pages are 256 px wide.

Panels:

* ``frame.full``             chest 6 rows, covers the player inventory (limbo screens: inventories are
                             empty). Steel rail at y 125..138 with the brass plate behind the vanilla
                             "Inventory" label (#404040 at (8, 128)), lower text tray y 139..217.
* ``frame.inventory``        wide upper panel (y 0..130) over a standard 176 px inventory section with
                             the brass label plate; for screens shown in the world.
* ``frame.input``            anvil (176x166) covering its inventory: transparent hole where the anvil's
                             name field is drawn (59..168, 20..35), wells for its three slots, rail at
                             y 70..81 with the label plate (label at (8, 72)), lower text tray.
* ``frame.input_inventory``  anvil with the player inventory visible.

The anvil's name field sprite (``container/anvil/text_field[_disabled]``) is re-skinned in ink so the
typed text sits in a dark recess.
"""
from __future__ import annotations

import numpy as np
import yaml
from PIL import Image

from .draw import Canvas, bevel_tones
from .menu_kit import BODY, BODY_LIT, BODY_SHADE, BODY_DARK, METAL, Painter

OX = 64                      # chest x 0 -> panel canvas x 64
PW = 304
HALF = 152
CHEST_H = 222                # 6-row chest
ANVIL_H = 166
TEXT_TRAY = "ink.2"


def mk(w: int, h: int, pal) -> Painter:
    p = Painter(1, pal)
    p.a = np.zeros((h, w, 4), dtype=np.uint8)
    p.w, p.h = w, h
    return p


def erode(m: np.ndarray) -> np.ndarray:
    p = np.pad(m, 1)
    return m & p[:-2, 1:-1] & p[2:, 1:-1] & p[1:-1, :-2] & p[1:-1, 2:]


def chamfer(m: np.ndarray, n: int = 2):
    """Cuts the convex corners of a mask by a diagonal of n pixels (vanilla-like rounded corners)."""
    h, w = m.shape
    out = m.copy()
    for y in range(h):
        for x in range(w):
            if not m[y, x]:
                continue
            for dx, dy in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
                # steps to the outside along x and along y
                ax = 0
                while ax <= n and 0 <= x + dx * (ax + 1) < w and m[y, x + dx * (ax + 1)]:
                    ax += 1
                ay = 0
                while ay <= n and 0 <= y + dy * (ay + 1) < h and m[y + dy * (ay + 1), x]:
                    ay += 1
                if ax + ay < n:
                    # make sure it is a convex corner: the diagonal neighbour is outside too
                    xx, yy = x + dx * (ax + 1), y + dy * (ay + 1)
                    if not (0 <= xx < w and 0 <= yy < h) or not m[yy, xx]:
                        out[y, x] = False
    return out


def paint_frame(cv: Canvas, mask: np.ndarray):
    """Ink outline, engraved gold line (lit top/left), ink rim and a bevelled plate inside ``mask``."""
    lv = [mask]
    for _ in range(4):
        lv.append(erode(lv[-1]))
    h, w = mask.shape

    def exposure(level, y, x):
        up = y == 0 or not level[y - 1, x]
        left = x == 0 or not level[y, x - 1]
        down = y == h - 1 or not level[y + 1, x]
        right = x == w - 1 or not level[y, x + 1]
        return (up or left), (down or right)

    tones = {
        0: ("ink.1", "ink.1", "ink.1"),
        1: ("gold.3", "gold.1", "gold.2"),
        2: ("ink.0", "ink.0", "ink.0"),
        3: (BODY_LIT, BODY_SHADE, BODY),
    }
    for k in range(4):
        ring = lv[k] & ~lv[k + 1]
        lit, dim, mid = tones[k]
        ys, xs = np.nonzero(ring)
        for y, x in zip(ys, xs):
            ul, dr = exposure(lv[k], y, x)
            cv.px(x, y, mid if (ul and dr) else (lit if ul else dim))
    ys, xs = np.nonzero(lv[4])
    for y, x in zip(ys, xs):
        cv.px(x, y, BODY)


def corner_gems(p: Painter, pts, gem="cyan"):
    for cx, cy in pts:
        p.diamond(cx, cy, 3, "gold", gem, 1)


def recess(p: Painter, x0, y0, x1, y1, floor=TEXT_TRAY):
    """Recessed tray: shadow rim top/left, lit lip bottom/right."""
    p.rect(x0, y0, x1, y1, floor)
    p.hline(x0, x1, y0, "ink.1")
    p.vline(x0, y0, y1, "ink.1")
    p.hline(x0 + 1, x1, y1, BODY_LIT)
    p.vline(x1, y0 + 1, y1, BODY_LIT)


def header(p: Painter, x0, x1):
    """Title band y 4..15 (heading text 5..15) with a gold hairline under it."""
    p.rect(x0, 4, x1, 15, "ink.2")
    p.hline(x0, x1, 4, "ink.1")
    p.hline(x0, x1, 16, "ink.1")
    p.hline(x0 + 6, x1 - 6, 15, "gold.1")
    p.px(x0 + 5, 15, "gold.0")
    p.px(x1 - 5, 15, "gold.0")


def rail(p: Painter, x0, x1, y0, y1, label_y):
    """Steel rail with the brass plate behind the fixed #404040 vanilla inventory label (text rows
    label_y..label_y+7; docs/ART.md: the label always sits on a brass plate)."""
    p.rect(x0, y0, x1, y1, "common.0")
    p.hline(x0, x1, y0, "ink.1")
    p.hline(x0, x1, y1, "ink.1")
    p.hline(x0, x1, y0 + 1, "steel.1")
    p.hline(x0, x1, y1 - 1, "ink.2")
    mid = (y0 + y1) // 2
    for cx in (x0 + 5, x1 - 5):
        p.diamond(cx, mid, 2, "steel")
    for cx in range(OX + 84, x1 - 12, 24):
        p.px(cx, mid, "ink.1")
        p.px(cx, mid + 1, "steel.1")
    p.name_plate(OX + 5, label_y - 1, 60)


def wells_inventory(p: Painter, y):
    """Player inventory section (3 rows + hotbar) at chest y, centre 176 px."""
    p.tray(OX + 6, y - 1, OX + 169, y + 54)
    p.tray(OX + 6, y + 57, OX + 169, y + 76)
    for r in range(3):
        for c in range(9):
            p.well(OX + 7 + 18 * c, y + 18 * r)
    for c in range(9):
        p.well(OX + 7 + 18 * c, y + 58)


def label_plate(p: Painter, y):
    """Brass plate behind the vanilla inventory label (text rows y+1..y+8) and an engraved rule."""
    p.name_plate(OX + 5, y, 60)
    mid = y + 4
    p.hline(OX + 72, OX + 169, mid, "ink.1")
    p.hline(OX + 72, OX + 169, mid + 1, BODY_LIT)
    p.diamond(OX + 167, mid, 2, "gold")


def split(img: Image.Image):
    return img.crop((0, 0, HALF, img.height)), img.crop((HALF, 0, PW, img.height))


# ------------------------------------------------------------------------------------------ panels
def frame_full(pal) -> Image.Image:
    p = mk(PW, CHEST_H, pal)
    m = chamfer(np.ones((CHEST_H, PW), dtype=bool))
    paint_frame(p, m)
    header(p, 4, PW - 5)
    recess(p, 4, 16, PW - 5, 124)          # content: rows 0..5 (y 17..124)
    rail(p, 4, PW - 5, 125, 138, 128)
    recess(p, 4, 139, PW - 5, 217)          # lower text (tops 142..202)
    corner_gems(p, ((3, 3), (PW - 4, 3), (3, CHEST_H - 4), (PW - 4, CHEST_H - 4)))
    return p.image()


def frame_inventory(pal) -> Image.Image:
    p = mk(PW, CHEST_H, pal)
    m = np.zeros((CHEST_H, PW), dtype=bool)
    m[0:131, :] = True
    m[:, OX:OX + 176] = True
    m = chamfer(m)
    paint_frame(p, m)
    header(p, 4, PW - 5)
    recess(p, 4, 16, PW - 5, 124)
    label_plate(p, 127)
    wells_inventory(p, 138)
    corner_gems(p, ((3, 3), (PW - 4, 3), (3, 127), (PW - 4, 127)))
    for x in (OX + 3, OX + 172):
        p.diamond(x, CHEST_H - 4, 2, "gold")
    return p.image()


FIELD = (59, 20, 168, 35)    # anvil name field (text_field sprite 110x16)
ANVIL_SLOTS = ((26, 46), (75, 46), (133, 46))


def anvil_top(p: Painter, full: bool):
    header(p, 4, PW - 5)
    bottom = 69 if full else 68
    recess(p, 4, 16, PW - 5, bottom)
    fx0, fy0, fx1, fy1 = FIELD
    x0, x1 = OX + fx0, OX + fx1
    # gold ring around the field
    p.bevel_rect(x0 - 3, fy0 - 3, x1 + 3, fy1 + 3, "ink.1", "ink.1")
    p.bevel_rect(x0 - 2, fy0 - 2, x1 + 2, fy1 + 2, "gold.2", "gold.0", corner="gold.1")
    p.bevel_rect(x0 - 1, fy0 - 1, x1 + 1, fy1 + 1, "gold.3", "gold.1", corner="gold.2")
    # slot wells: subject (ornate), cancel seat, confirm seat
    sx, sy = ANVIL_SLOTS[0]
    X, Y = OX + sx, sy
    p.bevel_rect(X - 3, Y - 3, X + 20, Y + 20, "ink.1", "ink.1")
    p.bevel_rect(X - 2, Y - 2, X + 19, Y + 19, "gold.2", "gold.0", corner="gold.1")
    p.bevel_rect(X - 1, Y - 1, X + 18, Y + 18, "gold.3", "gold.1", corner="gold.2")
    p.well(X, Y)
    for cx, cy in ((X - 2, Y - 2), (X + 19, Y - 2), (X - 2, Y + 19), (X + 19, Y + 19)):
        p.diamond(cx, cy, 2, "gold", "cyan", 0)
    p.seat(OX + ANVIL_SLOTS[1][0], ANVIL_SLOTS[1][1])
    p.seat(OX + ANVIL_SLOTS[2][0], ANVIL_SLOTS[2][1], active=True)
    # engraved channel subject -> confirm, passing under the cancel seat
    cy = 46 + 9
    p.groove_h(OX + 50, OX + 72, cy)
    p.arrow_right(OX + 96, OX + 129, cy)
    # transparent hole for the vanilla field sprite + EditBox text
    p.a[fy0:fy1 + 1, x0:x1 + 1] = 0


def frame_input(pal) -> Image.Image:
    p = mk(PW, ANVIL_H, pal)
    m = chamfer(np.ones((ANVIL_H, PW), dtype=bool))
    paint_frame(p, m)
    rail(p, 4, PW - 5, 70, 81, 72)
    recess(p, 4, 82, PW - 5, ANVIL_H - 5)
    corner_gems(p, ((3, 3), (PW - 4, 3), (3, ANVIL_H - 4), (PW - 4, ANVIL_H - 4)))
    anvil_top(p, True)
    return p.image()


def frame_input_inventory(pal) -> Image.Image:
    p = mk(PW, ANVIL_H, pal)
    m = np.zeros((ANVIL_H, PW), dtype=bool)
    m[0:75, :] = True
    m[:, OX:OX + 176] = True
    m = chamfer(m)
    paint_frame(p, m)
    label_plate(p, 71)
    wells_inventory(p, 84)
    corner_gems(p, ((3, 3), (PW - 4, 3), (3, 71), (PW - 4, 71)))
    anvil_top(p, False)
    return p.image()


# ------------------------------------------------------------------------------------------ pieces
def well(pal):
    p = mk(18, 18, pal)
    p.well(0, 0)
    return p.image()


def seat(pal, active):
    p = mk(18, 18, pal)
    p.seat(0, 0, active=active)
    return p.image()


def ornate(pal):
    """28x28 focus frame; the well is at (5, 5) -> draw at slotX - 5."""
    p = mk(28, 28, pal)
    x = y = 5
    p.bevel_rect(x - 3, y - 3, x + 20, y + 20, "ink.1", "ink.1")
    p.bevel_rect(x - 2, y - 2, x + 19, y + 19, "gold.2", "gold.0", corner="gold.1")
    p.bevel_rect(x - 1, y - 1, x + 18, y + 18, "gold.3", "gold.1", corner="gold.2")
    p.well(x, y)
    for cx, cy in ((x - 2, y - 2), (x + 19, y - 2), (x - 2, y + 19), (x + 19, y + 19)):
        p.diamond(cx, cy, 2, "gold", "cyan", 0)
    return p.image()


BUTTON_STYLES = {
    # rim lit / mid / dim, face, face lit line, underline
    "": ("gold.2", "gold.1", "gold.0", "ink.3", "ink.4", None),
    "primary": ("gold.4", "gold.3", "gold.1", "ink.3", "ink.5", ("cyan.1", "cyan.3")),
    "danger": ("hp.3", "hp.2", "hp.0", "ink.2", "ink.3", ("hp.0", "hp.1")),
}


def plate_mask(w, h, cut=2):
    m = np.ones((h, w), dtype=bool)
    for j in range(h):
        for i in range(w):
            if min(i + j, w - 1 - i + j, i + h - 1 - j, (w - 1 - i) + (h - 1 - j)) < cut:
                m[j, i] = False
    return m


def raised_plate(p: Painter, x, y, w, h, lit, mid, dim, face, face_lit):
    m = plate_mask(w, h)
    e1 = erode(m)
    e2 = erode(e1)
    for j in range(h):
        for i in range(w):
            if not m[j, i]:
                continue
            X, Y = x + i, y + j
            if not e1[j, i]:
                p.px(X, Y, "ink.1")
            elif not e2[j, i]:
                up = not e1[j - 1, i] if j > 0 else True
                left = not e1[j, i - 1] if i > 0 else True
                down = not e1[j + 1, i] if j < h - 1 else True
                right = not e1[j, i + 1] if i < w - 1 else True
                ul, dr = up or left, down or right
                p.px(X, Y, mid if (ul and dr) else (lit if ul else dim))
            else:
                p.px(X, Y, face)
    # lit inner line under the top rim
    for i in range(3, w - 3):
        if e2[2, i]:
            p.px(x + i, y + 2, face_lit)


def button(pal, cells, style):
    w = 18 * cells
    p = mk(w, 18, pal)
    lit, mid, dim, face, face_lit, under = BUTTON_STYLES[style]
    raised_plate(p, 0, 0, w, 18, lit, mid, dim, face, face_lit)
    if under:
        a, b = under
        p.hline(5, w - 6, 15, b)
        p.px(4, 15, a)
        p.px(w - 5, 15, a)
    # end studs
    for cx in (5, w - 6):
        p.px(cx, 8, "gold.2" if style != "danger" else "hp.1")
        p.px(cx, 9, "gold.1" if style != "danger" else "hp.0")
    return p.image()


OPTION_W = 164               # chest x 6..169


def option(pal, selected):
    p = mk(OPTION_W, 18, pal)
    if selected:
        raised_plate(p, 0, 0, OPTION_W, 18, "gold.3", "gold.2", "gold.1", "ink.4", "ink.5")
        p.hline(22, OPTION_W - 6, 15, "cyan.2")
        p.px(21, 15, "cyan.1")
        p.px(OPTION_W - 5, 15, "cyan.1")
    else:
        raised_plate(p, 0, 0, OPTION_W, 18, "ink.5", "ink.4", "ink.2", "ink.3", "ink.4")
    p.well(1, 0)                              # icon well at chest x 7 (slot column 0)
    # end stud
    p.diamond(OPTION_W - 7, 9, 1, "gold")
    return p.image()


CARD_W = 138                 # chest x -58..79 (left) / 97..234 (right)


def card(pal, side):
    """Class card spanning two slot rows: plate + two wells at the inner end (col 3 or col 5)."""
    p = mk(CARD_W, 36, pal)
    if side == "l":
        px0, wx = 0, CARD_W - 19
    else:
        px0, wx = 18, 1
    pw = CARD_W - 18
    raised_plate(p, px0, 1, pw, 34, "ink.5", "ink.4", "ink.2", "ink.3", "ink.4")
    # gold hairline along the plate's outer side
    gx = px0 + 4 if side == "l" else px0 + pw - 5
    p.vline(gx, 6, 29, "gold.1")
    p.px(gx, 5, "gold.2")
    p.px(gx, 30, "gold.0")
    # wells column
    p.rect(wx - 1, 0, wx + 18, 35, "ink.1")
    p.well(wx, 0)
    p.well(wx, 18)
    return p.image()


def card_accent(pal):
    """Light bar tinted by the class colour (Canvas.glyph tint), drawn on the card's outer edge."""
    p = mk(2, 24, pal)
    p.vline(0, 0, 23, "parch.5")
    p.vline(1, 0, 23, "parch.4")
    return p.image()


DIVIDER_W = 284              # chest x -54..229


def divider(pal):
    p = mk(DIVIDER_W, 5, pal)
    c = DIVIDER_W // 2
    p.hline(6, c - 6, 2, "ink.1")
    p.hline(6, c - 6, 3, BODY_LIT)
    p.hline(c + 6, DIVIDER_W - 7, 2, "ink.1")
    p.hline(c + 6, DIVIDER_W - 7, 3, BODY_LIT)
    p.diamond(c, 2, 2, "gold", "cyan", 0)
    p.diamond(3, 2, 1, "gold")
    p.diamond(DIVIDER_W - 4, 2, 1, "gold")
    return p.image()


def portrait_frame(pal):
    """56x56 frame; the 48x48 portrait sits at (4, 4)."""
    p = mk(56, 56, pal)
    p.bevel_rect(0, 0, 55, 55, "ink.1", "ink.1")
    p.bevel_rect(1, 1, 54, 54, "gold.3", "gold.1", corner="gold.2")
    p.bevel_rect(2, 2, 53, 53, "gold.2", "gold.0", corner="gold.1")
    p.bevel_rect(3, 3, 52, 52, "ink.0", "ink.0")
    p.rect(4, 4, 51, 51, "ink.1")
    for cx, cy in ((2, 2), (53, 2), (2, 53), (53, 53)):
        p.diamond(cx, cy, 2, "gold", "cyan", 0)
    p.diamond(28, 54, 2, "gold", "cyan", 0)
    return p.image()


def portrait_unknown(pal):
    """Hooded silhouette on a dark backdrop (fallback for speakers without portrait art)."""
    p = mk(48, 48, pal)
    p.rect(0, 0, 47, 47, "ink.2")
    for j in range(48):
        for i in range(48):
            d = ((i - 24) ** 2 + (j - 20) ** 2) ** 0.5
            if d < 20:
                p.px(i, j, "ink.2" if d > 14 else "ink.3" if d > 8 else "ink.3")
    head = np.zeros((48, 48), dtype=bool)
    for j in range(48):
        for i in range(48):
            if ((i - 24) / 8.5) ** 2 + ((j - 19) / 10) ** 2 <= 1:
                head[j, i] = True
            if j >= 31 and abs(i - 24) <= 6 + (j - 31) * 1.4:
                head[j, i] = True
    tone = bevel_tones(head)
    ramp = ["ink.4", "ink.4", "ink.5", "ink.6"]
    for j in range(48):
        for i in range(48):
            if head[j, i]:
                p.px(i, j, ramp[tone[j, i]] if tone[j, i] >= 0 else "ink.4")
    # face shadow under the hood
    for j in range(15, 27):
        for i in range(18, 31):
            if ((i - 24) / 5.5) ** 2 + ((j - 21) / 6) ** 2 <= 1:
                p.px(i, j, "ink.1")
    p.px(21, 20, "cyan.3")
    p.px(27, 20, "cyan.3")
    return p.image()


BANNER_W, BANNER_H = 56, 100


def banner(pal, ramp):
    p = mk(BANNER_W, BANNER_H, pal)
    cloth = (f"{ramp}.0", f"{ramp}.1", f"{ramp}.2")
    p.banner(5, 50, 0, BANNER_H - 1, cloth, notch=8, embroider=True)
    # emblem seat (the emblem glyph is drawn at banner x + 20, y + 22)
    p.bevel_rect(18, 20, 37, 39, "ink.1", "ink.1")
    p.rect(19, 21, 36, 38, f"{ramp}.0")
    p.bevel_rect(19, 21, 36, 38, "gold.3", "gold.1", corner="gold.2")
    return p.image()


def blank(pal):
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0))


def option_bullet(pal):
    p = mk(16, 16, pal)
    p.diamond(8, 8, 4, "gold", "cyan", 2)
    return p.image()


def text_field(pal, enabled):
    p = mk(110, 16, pal)
    p.rect(0, 0, 109, 15, "ink.1" if enabled else "ink.0")
    p.hline(0, 109, 0, "ink.0")
    p.vline(0, 0, 15, "ink.0")
    p.hline(1, 109, 1, "ink.0" if enabled else "ink.0")
    return p.image()


# ------------------------------------------------------------------------------------------ build
def class_ramps(ctx) -> dict[str, str]:
    path = ctx.root / "plugin/src/main/resources/content/classes/classes.yml"
    with open(path, encoding="utf-8") as f:
        data = yaml.safe_load(f) or {}
    return {cid: str(c.get("color", "common")) for cid, c in data.items() if isinstance(c, dict)}


def generate(ctx):
    pal = ctx.palette
    g = ctx.gen_images
    for name, fn in (("full", frame_full), ("inventory", frame_inventory), ("input", frame_input),
                     ("input_inventory", frame_input_inventory)):
        left, right = split(fn(pal))
        g[f"screen/frame/{name}_l"] = left
        g[f"screen/frame/{name}_r"] = right
    g["screen/well"] = well(pal)
    g["screen/seat"] = seat(pal, False)
    g["screen/seat_active"] = seat(pal, True)
    g["screen/ornate"] = ornate(pal)
    for cells in (3, 5):
        for style in BUTTON_STYLES:
            g[f"screen/button_{cells}{'_' + style if style else ''}"] = button(pal, cells, style)
    g["screen/option"] = option(pal, False)
    g["screen/option_selected"] = option(pal, True)
    g["screen/card_l"] = card(pal, "l")
    g["screen/card_r"] = card(pal, "r")
    g["screen/card_accent"] = card_accent(pal)
    g["screen/divider"] = divider(pal)
    g["screen/portrait_frame"] = portrait_frame(pal)
    g["screen/portrait_unknown"] = portrait_unknown(pal)
    for ramp in sorted(set(class_ramps(ctx).values())):
        g[f"screen/banner/{ramp}"] = banner(pal, ramp)
    for cid in class_ramps(ctx):
        crest = g.get(f"gui/class/{cid}")
        if crest is not None:
            g[f"screen/emblem/{cid}"] = crest
    g["screen/item/blank"] = blank(pal)
    g["screen/item/option"] = option_bullet(pal)
    ctx.put_png("assets/minecraft/textures/gui/sprites/container/anvil/text_field.png", text_field(pal, True))
    ctx.put_png("assets/minecraft/textures/gui/sprites/container/anvil/text_field_disabled.png", text_field(pal, False))
