"""Vanilla widget + toast reskin (assets/minecraft/textures/gui/sprites/{widget,toast}/...).

Buttons, sliders, checkboxes, scrollers, tabs and text fields appear on every vanilla screen (pause menu,
options, dialogs, recipe book). They are restyled with the RESONA ink-panel vocabulary (docs/ART.md §6, §15):
ink plate, 1 px gold trim lit on the top/left, chamfered corners; hover = brighter trim + cyan underline;
disabled = iron trim. Nine-slice borders are our own (the sprite .mcmeta is written with each texture), and the
stretched centre of every nine-slice sprite is flat colour so it scales cleanly.

Toasts: advancement / recipe (160x32, fixed: icon at (8, 8), text from x = 30), tutorial / now playing
(nine-slice), system (nine-slice, 160x64).
"""
from __future__ import annotations

import numpy as np

from .draw import Canvas
from .menu_kit import BODY_LIT, METAL, Painter

SPR = "assets/minecraft/textures/gui/sprites"


def mk(w, h, pal) -> Painter:
    p = Painter(1, pal)
    p.a = np.zeros((h, w, 4), dtype=np.uint8)
    p.w, p.h = w, h
    return p


def nine(w, h, border):
    b = border if isinstance(border, int) else dict(border)
    return {"gui": {"scaling": {"type": "nine_slice", "width": w, "height": h, "border": b}}}


def chamfer(p: Canvas, w, h, outline="ink.1"):
    """Removes the four outer corner pixels and puts the outline one pixel inside (rounded look)."""
    for x, y in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
        p.a[y, x] = 0


# --------------------------------------------------------------------------------------------- buttons
BUTTON_STATES = {
    #            trim lit / dim / corner,              fill,    bevel lit, bevel dim, underline
    "normal":   (("gold.3", "gold.1", "gold.2"),       "ink.3", "ink.4",   "ink.2",   None),
    "hover":    (("gold.5", "gold.2", "gold.3"),       "ink.4", "ink.5",   "ink.3",   "cyan.3"),
    "disabled": (("ink.6", "ink.4", "ink.5"),          "ink.2", "ink.3",   "ink.1",   None),
}


def button(pal, state, w=200, h=20) -> Canvas:
    (tl, td, tc), fill, bl, bd, under = BUTTON_STATES[state]
    p = mk(w, h, pal)
    p.rect(0, 0, w - 1, h - 1, fill)
    p.bevel_rect(0, 0, w - 1, h - 1, "ink.1", "ink.1")
    p.bevel_rect(1, 1, w - 2, h - 2, tl, td, corner=tc)
    p.bevel_rect(2, 2, w - 3, h - 3, bl, bd)
    if under:
        p.hline(3, w - 4, h - 3, under)
        p.px(2, h - 3, "cyan.1")
        p.px(w - 3, h - 3, "cyan.1")
    chamfer(p, w, h)
    for x, y in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
        p.px(x, y, "ink.1")
    return p


def small_button(pal, state, w=20, h=20):
    return button(pal, state, w, h)


# --------------------------------------------------------------------------------------------- slider
def slider_track(pal, hover) -> Canvas:
    w, h = 200, 20
    p = mk(w, h, pal)
    trim = ("gold.3", "gold.1", "gold.2") if hover else ("gold.2", "gold.0", "gold.1")
    p.rect(0, 0, w - 1, h - 1, "ink.2")
    p.bevel_rect(0, 0, w - 1, h - 1, "ink.1", "ink.1")
    p.bevel_rect(1, 1, w - 2, h - 2, trim[0], trim[1], corner=trim[2])
    p.bevel_rect(2, 2, w - 3, h - 3, "ink.0", BODY_LIT)       # recessed: shadow top/left, lit lip
    chamfer(p, w, h)
    for x, y in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
        p.px(x, y, "ink.1")
    return p


def slider_handle(pal, hover) -> Canvas:
    w, h = 8, 20
    p = mk(w, h, pal)
    r = METAL["gold"]
    lit, mid, base, dim = (r[4], r[3], r[3], r[1]) if hover else (r[3], r[2], r[2], r[0])
    p.rect(1, 1, w - 2, h - 2, base)
    p.bevel_rect(0, 0, w - 1, h - 1, "ink.1", "ink.1")
    p.bevel_rect(1, 1, w - 2, h - 2, lit, dim, corner=mid)
    # grip: two engraved notches in the middle (inside the stretched centre? no: border 2/3 keeps them fixed
    # only when the handle is exactly 20 tall, which is the vanilla size)
    for y in (8, 11):
        p.hline(2, w - 3, y, dim)
        p.hline(2, w - 3, y + 1, lit)
    chamfer(p, w, h)
    if hover:
        p.px(3, 2, "gold.5")
    return p


# --------------------------------------------------------------------------------------------- checkbox
CHECK = [
    "........oo",
    ".......o4o",
    "......o43o",
    "oo...o43o.",
    "o4o.o43o..",
    "o34o43o...",
    ".o3432o...",
    "..o32o....",
    "...oo.....",
]


def checkbox(pal, selected, hover) -> Canvas:
    p = mk(20, 20, pal)
    trim = ("gold.5", "gold.2", "gold.3") if hover else ("gold.3", "gold.1", "gold.2")
    p.rect(0, 0, 19, 19, "ink.1")
    p.bevel_rect(0, 0, 19, 19, "ink.1", "ink.1")
    p.bevel_rect(1, 1, 18, 18, trim[0], trim[1], corner=trim[2])
    p.rect(2, 2, 17, 17, "ink.2")
    p.hline(2, 17, 2, "ink.0")
    p.vline(2, 2, 17, "ink.0")
    p.hline(3, 17, 3, "ink.1")
    p.vline(3, 3, 17, "ink.1")
    p.hline(3, 17, 17, BODY_LIT)
    p.vline(17, 3, 17, BODY_LIT)
    chamfer(p, 20, 20)
    if hover:
        p.hline(4, 15, 16, "cyan.2")
    if selected:
        keys = {"o": "ink.1", "4": "xp.3", "3": "xp.2", "2": "xp.1"}
        for j, row in enumerate(CHECK):
            for i, ch in enumerate(row):
                if ch != ".":
                    p.px(5 + i, 5 + j, keys[ch])
    return p


# --------------------------------------------------------------------------------------------- scroller
def scroller(pal) -> Canvas:
    p = mk(6, 32, pal)
    p.rect(0, 0, 5, 31, "gold.2")
    p.bevel_rect(0, 0, 5, 31, "ink.1", "ink.1")
    p.bevel_rect(1, 1, 4, 30, "gold.4", "gold.1", corner="gold.2")
    chamfer(p, 6, 32)
    return p


def scroller_bg(pal) -> Canvas:
    p = mk(6, 32, pal)
    p.rect(0, 0, 5, 31, "ink.1", 230)
    p.bevel_rect(0, 0, 5, 31, "ink.0", "ink.3")
    return p


# --------------------------------------------------------------------------------------------- tabs
def tab(pal, selected, hover) -> Canvas:
    w, h = 130, 24
    p = mk(w, h, pal)
    fill = "ink.4" if selected else ("ink.3" if hover else "ink.2")
    trim = ("gold.4", "gold.2") if (selected or hover) else ("gold.2", "gold.0")
    p.rect(0, 0, w - 1, h - 1, fill)
    p.hline(1, w - 2, 0, "ink.1")
    p.vline(0, 1, h - 1, "ink.1")
    p.vline(w - 1, 1, h - 1, "ink.1")
    p.hline(1, w - 2, 1, trim[0])
    p.vline(1, 1, h - 1, trim[0])
    p.vline(w - 2, 1, h - 1, trim[1])
    p.hline(2, w - 3, 2, "ink.5" if selected else "ink.4")
    if not selected:
        p.hline(0, w - 1, h - 1, "ink.1")
    if selected:
        p.hline(3, w - 4, h - 2, "cyan.3")
    elif hover:
        p.hline(3, w - 4, h - 2, "cyan.1")
    return p


def text_field(pal, focused) -> Canvas:
    w, h = 200, 20
    p = mk(w, h, pal)
    p.rect(0, 0, w - 1, h - 1, "ink.0")
    p.bevel_rect(0, 0, w - 1, h - 1, "gold.4" if focused else "gold.1", "gold.2" if focused else "gold.0")
    return p


# --------------------------------------------------------------------------------------------- toasts
def toast_panel(pal, w, h, socket=False) -> Canvas:
    p = mk(w, h, pal)
    p.rect(0, 0, w - 1, h - 1, "ink.2")
    p.bevel_rect(0, 0, w - 1, h - 1, "ink.1", "ink.1")
    p.bevel_rect(1, 1, w - 2, h - 2, "gold.3", "gold.1", corner="gold.2")
    p.bevel_rect(2, 2, w - 3, h - 3, "ink.0", "ink.3")
    chamfer(p, w, h)
    for x, y in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
        p.px(x, y, "ink.1")
    if socket:
        # icon well (icon at 8..23): outline + gold ring + recessed floor, then a gold rule
        p.bevel_rect(5, 5, 26, 26, "ink.1", "ink.1")
        p.bevel_rect(6, 6, 25, 25, "gold.4", "gold.1", corner="gold.2")
        p.well(7, 7)
        p.vline(28, 6, h - 7, "ink.1")
        p.vline(29, 6, h - 7, BODY_LIT)
    return p


def generate(ctx):
    pal = ctx.palette
    put = lambda path, cv, meta=None: ctx.put_png(f"{SPR}/{path}.png", cv.image(), meta)  # noqa: E731

    put("widget/button", button(pal, "normal"), nine(200, 20, 4))
    put("widget/button_highlighted", button(pal, "hover"), nine(200, 20, 4))
    put("widget/button_disabled", button(pal, "disabled"), nine(200, 20, 4))
    put("widget/slider", slider_track(pal, False), nine(200, 20, 4))
    put("widget/slider_highlighted", slider_track(pal, True), nine(200, 20, 4))
    hb = {"left": 2, "top": 3, "right": 2, "bottom": 3}
    put("widget/slider_handle", slider_handle(pal, False), nine(8, 20, hb))
    put("widget/slider_handle_highlighted", slider_handle(pal, True), nine(8, 20, hb))
    put("widget/checkbox", checkbox(pal, False, False))
    put("widget/checkbox_highlighted", checkbox(pal, False, True))
    put("widget/checkbox_selected", checkbox(pal, True, False))
    put("widget/checkbox_selected_highlighted", checkbox(pal, True, True))
    put("widget/scroller", scroller(pal), nine(6, 32, 2))
    put("widget/scroller_background", scroller_bg(pal), nine(6, 32, 1))
    tb = {"left": 3, "top": 3, "right": 3, "bottom": 2}
    put("widget/tab", tab(pal, False, False), nine(130, 24, tb))
    put("widget/tab_highlighted", tab(pal, False, True), nine(130, 24, tb))
    put("widget/tab_selected", tab(pal, True, False), nine(130, 24, tb))
    put("widget/tab_selected_highlighted", tab(pal, True, True), nine(130, 24, tb))
    put("widget/text_field", text_field(pal, False), nine(200, 20, 1))
    put("widget/text_field_highlighted", text_field(pal, True), nine(200, 20, 1))

    put("toast/advancement", toast_panel(pal, 160, 32, socket=True))
    put("toast/recipe", toast_panel(pal, 160, 32, socket=True))
    put("toast/tutorial", toast_panel(pal, 160, 32), nine(160, 32, 4))
    put("toast/now_playing", toast_panel(pal, 160, 32), nine(160, 32, 4))
    put("toast/system", toast_panel(pal, 160, 64), nine(160, 64, {"left": 17, "top": 30, "right": 4, "bottom": 4}))

    for name in ("button", "button_highlighted", "button_disabled", "checkbox_selected_highlighted",
                 "slider_highlighted"):
        ctx.add_preview("vanilla_widgets", name, ctx.images[f"{SPR}/widget/{name}.png"])
