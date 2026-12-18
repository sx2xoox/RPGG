"""Activity menu background (docs/modules/diversity_activities.md §12).

Glyph (font resona:menu_activity, declared in resourcepack/glyphs/menu_activity.yml)
    menu.bg.activity   활동: five tab seats in column 0 (commissions, fishing, races, arena, explore), a pennant
                       medallion on the column-1 divider, a gold-trimmed 7x5 well grid (cols 2-8, rows 0-4) shared by
                       every tab, and the bottom bar seats 45 (close), 48/50 (pages), 49 (page), 53 (ledger)

Slot positions mirror gg.resona.activity.menu.ActivityMenu (TAB_SLOTS, GRID, set(45/48/49/50/53)). Same frame
family as the other catalog menus (tools/pack/gen/menus.py catalog()).
"""
from __future__ import annotations

from . import menus
from .menu_kit import Painter

menus.G.setdefault("pennant", [
    "##.......",
    "#####....",
    "#..#####.",
    "#...#####",
    "#..#####.",
    "#####....",
    "##.......",
    "#........",
    "#........",
])

GRID = [r * 9 + c for r in range(5) for c in range(2, 9)]
SLOTS = {0: "button:gui/activity/tab_commissions_on", 9: "button:gui/activity/tab_fishing",
         18: "button:gui/activity/tab_races", 27: "button:gui/activity/tab_arena",
         36: "button:gui/activity/tab_explore",
         5: "button:gui/activity/commission_header", 12: "button:gui/activity/commission_craft",
         14: "button:gui/activity/commission_gather", 16: "button:gui/activity/commission_fish",
         23: "button:gui/activity/commission_header_weekly", 30: "button:gui/activity/commission_fish_weekly",
         32: "button:gui/activity/commission_craft_weekly", 34: "button:gui/activity/commission_done",
         40: "button:gui/activity/commission_clock",
         45: "button:gui/close", 53: "button:gui/activity/ledger"}


@menus.layout("activity", 6, SLOTS, "Commissions")
def _activity(p: Painter):
    menus.catalog(p, "pennant", "hp")
    p.nav_bar(menus.NAV6)


NAMES = ("activity",)


def generate(ctx):
    for name in NAMES:
        ctx.gen_images[f"menu/{name}"] = menus.build_layout(name, ctx.palette)
