"""Appearance & collection menu backgrounds (docs/modules/diversity_cosmetics.md §8).

Glyphs (font resona:menu_cosmetic, declared in resourcepack/glyphs/menu_cosmetic.yml)
    menu.bg.cosmetic_collection   수집 진열장: two trimmed shelves of three ornate showcase slots, each with an
                                  engraved plaque motif below it (tunic, drop, paw / horseshoe, tag, swap), a
                                  bell crest on top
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
from .menu_kit import Painter, slot_xy
from .menus import center, srect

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

MOTIFS = {
    "tunic": [
        ".##...##.",
        "####.####",
        "#########",
        ".#######.",
        "..#####..",
        "..#####..",
        "..#####..",
    ],
    "drop": [
        "....#....",
        "...###...",
        "..#####..",
        ".#######.",
        ".#######.",
        ".#######.",
        "..#####..",
    ],
    "paw": [
        ".#.....#.",
        "##.....##",
        "...###...",
        "#.#####.#",
        "..#####..",
        ".#######.",
        "..##.##..",
    ],
    "shoe": [
        "..#####..",
        ".##...##.",
        "##.....##",
        "#.......#",
        "##.....##",
        "#.......#",
        "##.....##",
    ],
    "tag": [
        "...######",
        "..#.....#",
        ".#.##...#",
        "#..##...#",
        ".#......#",
        "..#.....#",
        "...######",
    ],
    "swap": [
        "......#..",
        "#########",
        "......#..",
        ".........",
        "..#......",
        "#########",
        "..#......",
    ],
}

COLLECTION_SLOTS = {11: "button:gui/cosmetic/tab_appearance", 13: "button:gui/cosmetic/tab_dye",
                    15: "button:gui/cosmetic/tab_pet", 29: "button:gui/cosmetic/tab_mount",
                    31: "button:gui/cosmetic/tab_title", 33: "button:gui/cosmetic/tab_exchange",
                    45: "button:gui/close", 49: "button:gui/info"}


@menus.layout("cosmetic_collection", 6, COLLECTION_SLOTS, "Collection")
def _collection(p: Painter):
    menus.bell_emblem(p, 88, 25)
    for side in (-1, 1):
        x0, x1 = 88 + side * 16, 88 + side * 70
        p.gold_h(min(x0, x1), max(x0, x1), 25)
        p.diamond(x1, 25, 2, "gold", "cyan", 1)
    shelves = (((11, 13, 15), ("tunic", "drop", "paw")), ((29, 31, 33), ("shoe", "tag", "swap")))
    x0, y0, _, _ = srect(10, 10)
    _, _, x1, y1 = srect(43, 43)
    p.trim_tray(x0 - 2, y0 - 3, x1 + 2, y1 - 1, "gold")
    _, ymid = slot_xy(27)
    p.groove_h(x0 + 2, x1 - 2, ymid)
    for slots, motifs in shelves:
        for i, motif in zip(slots, motifs):
            p.ornate(i)
            cx, cy = center(i + 9)
            p.center_glyph(MOTIFS[motif], cx, cy, mode="deboss", floor="ink.1", shadow="ink.0", lip="ink.5")
        for i in (slots[0] + 1, slots[1] + 1):
            cx, cy = center(i)
            p.diamond(cx, cy, 2, "gold")
    p.nav_bar({45: "seat", 49: "seat"})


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
