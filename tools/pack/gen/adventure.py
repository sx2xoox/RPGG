"""Adventure module HUD and menu art (docs/modules/diversity_world.md §10).

Glyphs
    hud.compass.treasure   compass marker of a decoded treasure map: a hand-inked red X on a scrap of parchment
    hud.compass.event      compass marker of an open-world event: a small gold bell with a cyan ring
    menu.bg.adventure      모험 수첩 background: catalog layout (tab column 0, medallion, 7x5 grid) with a
                           compass-rose medallion and a parchment field, the same frame family as the codex

The compass pieces share the compass group canvas (tools/pack/gen/hud.py: 15 rows, ribbon rows 2..12) so the
HUD centres them like the other markers. Declarations: resourcepack/glyphs/adventure_hud.yml (font hud) and
resourcepack/glyphs/adventure_menu.yml (font menu).
"""
from __future__ import annotations

from . import hud, menus
from .menu_kit import Painter, slot_xy

# compass rose for the medallion (9x9, inlay)
menus.G.setdefault("compass_rose", [
    "....#....",
    "...###...",
    "#..#.#..#",
    ".#######.",
    "###.#.###",
    ".#######.",
    "#..#.#..#",
    "...###...",
    "....#....",
])

ADVENTURE_SLOTS = {0: "button:gui/adventure/tab_events_on", 9: "button:gui/adventure/tab_treasure",
                   18: "button:gui/adventure/tab_puzzles", 27: "button:gui/adventure/tab_variants",
                   **{i: "item" for i in (2, 3, 4, 5, 11, 12, 20)},
                   45: "button:gui/close", 48: "button:gui/arrow_prev", 49: "item",
                   50: "button:gui/arrow_next", 53: "button:gui/adventure/journal"}


@menus.layout("adventure", 6, ADVENTURE_SLOTS, "Adventure Journal")
def _adventure(p: Painter):
    menus.catalog(p, "compass_rose", "cyan", parchment=True)
    # the empty fifth tab seat gets a small brass compass pin instead of looking unfinished
    x, y = slot_xy(36)
    cx, cy = x + 8, y + 8
    for dx, dy, ref in ((0, -3, "gold.4"), (0, -2, "hp.2"), (0, -1, "hp.2"), (0, 0, "gold.5"),
                        (0, 1, "steel.2"), (0, 2, "steel.2"), (0, 3, "gold.2"),
                        (-3, 0, "gold.3"), (-2, 0, "gold.3"), (2, 0, "gold.3"), (3, 0, "gold.3")):
        p.px(cx + dx, cy + dy, ref)
    p.nav_bar(menus.NAV6)


# --------------------------------------------------------------------------------------------- compass
TREASURE = [
    ".ooooooo.",
    "oPPPPPPpo",
    "oPRPPPRpo",
    "oPPRPRPpo",
    "oPPPrPPpo",
    "oPPrPRPpo",
    "oPRPPPrpo",
    "oppppppqo",
    ".ooooooo.",
]
TREASURE_KEYS = {"o": "ink.1", "P": "parch.5", "p": "parch.3", "q": "parch.2", "R": "hp.2", "r": "hp.1"}

EVENT = [
    "....o....",
    "...oGo...",
    "..oGGgo..",
    "c.oGGgo.c",
    "c.oGGgo.c",
    "coGGGggoc",
    ".oDDDDDo.",
    "..oo3oo..",
    "....o....",
]
EVENT_KEYS = {"o": "ink.1", "G": "gold.5", "g": "gold.3", "D": "gold.2", "3": "gold.1", "c": "cyan.3"}


def marker(pal, rows, keys):
    cv = hud.cmp_canvas(pal, len(rows[0]))
    hud.paint_grid(cv, rows, keys, 0, hud.CMP_TOP + 1)
    return cv.image()


def generate(ctx):
    pal = ctx.palette
    ctx.gen_images["hud.compass.treasure"] = marker(pal, TREASURE, TREASURE_KEYS)
    ctx.gen_images["hud.compass.event"] = marker(pal, EVENT, EVENT_KEYS)
    ctx.gen_images["menu/adventure"] = menus.build_layout("adventure", pal)
