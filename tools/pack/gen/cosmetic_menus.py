"""Appearance & collection menu backgrounds (docs/modules/diversity_cosmetics.md §8).

Glyphs (font resona:menu_cosmetic, declared in resourcepack/glyphs/menu_cosmetic.yml)
    menu.bg.cosmetic_collection   수집 장부: five ledger rows (kind seat + name plate with an engraved progress
                                  track; the plugin draws names, counts and the gold fill), nav seats for back,
                                  info and the token exchange with a plate for the token balance
    menu.cosmetic.fill_<n>        progress fill runs (n = 1..32 px, 2 px tall), row variants @r0..@r4
    menu.bg.cosmetic_wardrobe     옷장: slot tabs in column 0, round dye wells + weapon switch on a side plate in
                                  column 1, a gold-trimmed 7x5 appearance grid
    menu.bg.cosmetic_companions   동료/탈것: two tab seats over carved posts, a paw medallion, an ornate
                                  "current" slot on the divider, the 7x5 grid and a seven-seat footer
    menu.bg.cosmetic_exchange     증표 교환: three tab seats, a token medallion, the "current" slot and the grid

Slot positions mirror gg.resona.cosmetic.ui.* (CosmeticMenu.TABS/GRID, WardrobeMenu.WELLS/WEAPON_SWITCH,
CompanionMenu.CURRENT, CollectionMenu.SLOT_*). Same frame family as the other menus (tools/pack/gen/menus.py).
"""
from __future__ import annotations

from . import menus
from .menu_kit import BODY_LIT, Painter, slot_xy
from .menus import srect

GRID = [r * 9 + c for r in range(5) for c in range(2, 9)]

menus.G.setdefault("paw", [
    "..##.##..",
    "..##.##..",
    "##.....##",
    "##.###.##",
    "..#####..",
    ".#######.",
    ".#######.",
    "..##.##..",
])
menus.G.setdefault("token", [
    "..#####..",
    ".##...##.",
    "##..#..##",
    "#..###..#",
    "#.#####.#",
    "#..#.#..#",
    "##.....##",
    ".##...##.",
    "..#####..",
])

COLLECTION_SLOTS = {0: "button:gui/cosmetic/tab_appearance", 9: "button:gui/cosmetic/tab_dye",
                    18: "button:gui/cosmetic/tab_pet", 27: "button:gui/cosmetic/tab_mount",
                    36: "button:gui/cosmetic/tab_title", 45: "button:gui/close", 49: "button:gui/info",
                    53: "button:gui/cosmetic/tab_exchange"}

# Ledger rows (gg.resona.cosmetic.ui.CollectionMenu): kind seat in column 0, then a name plate whose text the plugin
# draws (name at x 30, count right-aligned at x 166, body font top 22 + 18 * row) with an engraved progress track
# between them. The plugin fills the track with menu.cosmetic.fill_<2^k>@r<row> glyphs (BAR_X .. BAR_X + BAR_W - 1,
# rows BAR_DY, BAR_DY + 1 of the well). Keep these numbers in step with CollectionMenu.BAR_X / BAR_W.
BAR_X, BAR_W, BAR_DY = 56, 56, 8
FILL_PIECES = (1, 2, 4, 8, 16, 32)
TOKEN_PLATE = (98, 151)       # nav row plate (x0, x1) for the token balance, between the info and exchange seats


@menus.layout("cosmetic_collection", 6, COLLECTION_SLOTS, "Collection")
def _collection(p: Painter):
    for r in range(5):
        x, y = slot_xy(9 * r)
        p.seat(x, y)
        x0, x1 = x + 19, 169
        p.plate(x0, y, x1, y + 17, inner=False)
        # name / count recesses read as one engraved band; the track sits between them
        p.hline(x0 + 2, x1 - 2, y + 2, "ink.3")
        p.hline(x0 + 2, x1 - 2, y + 15, "ink.5")
        tx0, tx1 = BAR_X - 1, BAR_X + BAR_W
        ty0, ty1 = y + BAR_DY - 1, y + BAR_DY + 2
        p.rect(tx0, ty0, tx1, ty1, "ink.1")
        p.hline(tx0, tx1, ty0, "ink.0")
        p.hline(tx0, tx1, ty1 + 1, BODY_LIT)
        p.vline(tx1 + 1, ty0, ty1 + 1, BODY_LIT)
        for k in range(1, 4):             # quarter ticks under the track
            px = BAR_X + BAR_W * k // 4
            p.px(px, ty1 + 2, "ink.2")
        p.diamond(x0, y + 8, 1, "gold")
        p.diamond(x1, y + 8, 1, "gold")
    p.nav_bar({45: "seat", 49: "seat", 53: "seat"})
    _, ny = slot_xy(45)
    p.plate(TOKEN_PLATE[0], ny + 1, TOKEN_PLATE[1], ny + 16, inner=False)
    p.hline(TOKEN_PLATE[0] + 2, TOKEN_PLATE[1] - 2, ny + 3, "ink.3")


def fill_piece(pal, width: int):
    """One run of the collection progress fill: 2 px tall, lit gold over mid gold (tiles seamlessly)."""
    from PIL import Image
    img = Image.new("RGBA", (width, 2), (0, 0, 0, 0))
    lit, mid = pal.rgba("gold.4"), pal.rgba("gold.2")
    for x in range(width):
        img.putpixel((x, 0), lit)
        img.putpixel((x, 1), mid)
    return img


WARDROBE_SLOTS = {0: "button:gui/cosmetic/slot_helmet", 9: "button:gui/cosmetic/slot_chest",
                  18: "button:gui/cosmetic/slot_legs", 27: "button:gui/cosmetic/slot_boots",
                  36: "button:gui/cosmetic/slot_main_hand", 1: "button:cosmetic/dye/indigo",
                  10: "button:gui/cosmetic/well_empty", 19: "button:cosmetic/dye/moss",
                  28: "button:gui/cosmetic/well_empty", 37: "button:gui/cosmetic/weapon_switch",
                  2: "button:gui/cosmetic/own_look", 3: "item", 4: "item", 5: "button:gui/cosmetic/locked_look",
                  45: "button:gui/back", 48: "button:gui/arrow_prev", 49: "button:gui/page",
                  50: "button:gui/arrow_next", 53: "button:gui/cosmetic/tab_exchange"}


@menus.layout("cosmetic_wardrobe", 6, WARDROBE_SLOTS, "Wardrobe")
def _wardrobe(p: Painter):
    for r in range(5):
        p.seat_slot(9 * r)
    x0, y0 = slot_xy(1)
    _, y1 = slot_xy(37)
    p.plate(x0 - 1, y0 - 1, x0 + 17, y1 + 18)
    p.well_tray(GRID, metal="gold")
    # the dye wells sit on top of the grid trim so their rims read as whole circles
    for i in (1, 10, 19, 28):
        p.round_slot(i)
    p.seat_slot(37)
    p.nav_bar(menus.NAV6)


COMPANION_SLOTS = {0: "button:gui/cosmetic/tab_pet", 9: "button:gui/cosmetic/tab_mount",
                   19: "item", **{i: "item" for i in (2, 3, 4, 5, 6, 11)},
                   45: "button:gui/back", 47: "button:gui/cancel", 48: "button:gui/arrow_prev",
                   49: "button:gui/page", 50: "button:gui/arrow_next", 51: "button:gui/cosmetic/eye_open",
                   53: "button:gui/cosmetic/tab_exchange"}


def _divider(p: Painter, symbol, gem):
    x, y = slot_xy(1)
    menus.medallion(p, 1, symbol, gem)
    cx = x + 8
    _, y19 = slot_xy(19)
    p.gold_v(cx, y + 18, y19 - 2)
    p.ornate(19)
    bottom = 17 + 18 * 5 - 3
    p.gold_v(cx, y19 + 19, bottom)
    p.diamond(cx, bottom, 2, "gold")


@menus.layout("cosmetic_companions", 6, COMPANION_SLOTS, "Companions")
def _companions(p: Painter):
    p.seat_slot(0)
    p.seat_slot(9)
    menus.side_posts(p, [0], 3, 4)
    _divider(p, "paw", "xp")
    p.well_tray(GRID, metal="gold")
    p.nav_bar({45: "seat", 47: "seat", 48: "prev", 49: "seat", 50: "next", 51: "seat", 53: "seat"})


EXCHANGE_SLOTS = {0: "button:gui/cosmetic/tab_pet", 9: "button:gui/cosmetic/tab_mount",
                  18: "button:gui/cosmetic/tab_dye", 19: "button:gui/cosmetic/token",
                  **{i: "item" for i in (2, 3, 4, 11)},
                  45: "button:gui/back"}


@menus.layout("cosmetic_exchange", 6, EXCHANGE_SLOTS, "Token Exchange")
def _exchange(p: Painter):
    for i in (0, 9, 18):
        p.seat_slot(i)
    menus.side_posts(p, [0], 3, 4)
    _divider(p, "token", "mp")
    x0, y0, x1, y1 = srect(2, 44)
    p.parchment(x0 - 3, y0 - 2, x1 + 3, y1 + 2)
    p.well_tray(GRID)
    # back only: the exchange list has no pages and the token medallion (19) already carries the help, so the NAV6
    # page arrows and the 49/53 seats would be holes with nothing in them (ART 17.2, uiux critique 3)
    p.nav_bar({45: "seat"})


NAMES = ("cosmetic_collection", "cosmetic_wardrobe", "cosmetic_companions", "cosmetic_exchange")


def generate(ctx):
    for name in NAMES:
        ctx.gen_images[f"menu/{name}"] = menus.build_layout(name, ctx.palette)
    for w in FILL_PIECES:
        ctx.gen_images[f"menu/cosmetic_fill_{w}"] = fill_piece(ctx.palette, w)
