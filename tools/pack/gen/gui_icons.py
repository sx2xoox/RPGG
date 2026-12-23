"""GUI button / feature-tile item textures (16x16, item models ``resona:gui/<name>``).

One consistent family, like a set of enamel badges:

* **badge** - chamfered 16x16 plate in a category enamel (bevelled, light from the top-left) with a
  hand-placed 10x10-ish symbol inlaid in ivory or gold (bevel computed from the mask, ink outline).
  Category enamels match the main-menu banners: hero = hp red, ascension = cyan, world = xp green,
  fellowship = mp blue, system = steel, forge = bronze.
* **ghost** - empty-slot placeholders (``gui/slot_<equip slot>``): a low-contrast engraved silhouette
  with no plate, like vanilla's empty armour slots, readable on the dark well floor.
* **gem** - rarity filter buttons (``gui/rarity/<rarity>``): a large faceted gem.

Symbols are authored here as masks ('#' = symbol, '+' = accent colour, '*' = bright accent).
Images are registered as generator images ``gui/<name>`` and declared in resourcepack/items/gui.yml.
"""
from __future__ import annotations

import numpy as np

from .draw import Canvas, bevel_tones, gem_tones, parse_grid

ENAMEL = {  # (deep, base, lit, rim-lit, rim-dim)
    "hero": ("hp.0", "hp.1", "hp.2", "gold.3", "gold.1"),
    "ascension": ("cyan.0", "cyan.1", "cyan.2", "gold.3", "gold.1"),
    "world": ("xp.0", "xp.1", "xp.2", "gold.3", "gold.1"),
    "fellowship": ("mp.0", "mp.1", "mp.2", "gold.3", "gold.1"),
    "system": ("steel.0", "steel.1", "steel.2", "steel.3", "steel.1"),
    "forge": ("bronze.0", "bronze.1", "bronze.2", "gold.3", "gold.1"),
    "confirm": ("xp.0", "xp.1", "xp.2", "gold.3", "gold.1"),
    "danger": ("hp.0", "hp.1", "hp.2", "gold.3", "gold.1"),
    "info": ("mp.0", "mp.1", "mp.2", "gold.3", "gold.1"),
    "dark": ("ink.1", "ink.2", "ink.4", "steel.2", "steel.0"),
    "vanguard": ("hp.0", "hp.1", "hp.2", "gold.4", "gold.2"),
    "seeker": ("xp.0", "xp.1", "xp.2", "gold.4", "gold.2"),
    "arcanist": ("mp.0", "mp.1", "mp.2", "gold.4", "gold.2"),
    "cantor": ("cyan.0", "cyan.1", "cyan.2", "gold.4", "gold.2"),
    "lasher": ("legendary.0", "legendary.1", "legendary.2", "gold.4", "gold.2"),
    "dancer": ("mythic.0", "mythic.1", "mythic.2", "gold.4", "gold.2"),
}
INLAY = {
    "ivory": ["parch.2", "parch.3", "parch.4", "parch.5"],
    "gold": ["gold.2", "gold.3", "gold.4", "gold.5"],
    "steel": ["steel.1", "steel.2", "steel.3", "ui.3"],
}

# ------------------------------------------------------------------------------------- symbols
S = {
    "character": [
        "....###...",
        "...#####..",
        "...#####..",
        "...#####..",
        "....###...",
        "..#######.",
        ".#########",
        ".#########",
        ".#########",
    ],
    "equipment": [
        "###....###",
        "####..####",
        "##########",
        ".########.",
        "..######..",
        "..######..",
        "..######..",
        "...####...",
    ],
    "skills": [
        "....#.....",
        "....#.....",
        "...###..#.",
        "#########.",
        "..#####...",
        "...###....",
        "..##.##...",
        ".##...##..",
        ".#.....#..",
    ],
    "talents": [
        "....##....",
        "...####...",
        "...####...",
        "....##....",
        "...#..#...",
        "..#....#..",
        ".##....##.",
        "####..####",
        "####..####",
        ".##....##.",
    ],
    "journal": [
        "#######.#.",
        "#.....#.#.",
        "#.###.#.#.",
        "#.....#.#.",
        "#.###.#.#.",
        "#.....#.#.",
        "#######.#.",
        "........#.",
        ".......###",
    ],
    "codex": [
        ".###..###.",
        "#...##...#",
        "#.#.##.#.#",
        "#...##...#",
        "#.#.##.#.#",
        "#...##...#",
        "##########",
        "....##....",
    ],
    "achievements": [
        "##########",
        "#.######.#",
        "#.######.#",
        ".########.",
        "..######..",
        "...####...",
        "....##....",
        "...####...",
        "..######..",
    ],
    "constellation": [
        "#.........",
        "##........",
        "#.#.......",
        "...#...##.",
        "....#.###.",
        ".....#.##.",
        "......#...",
        "....#.#...",
        "...###....",
        "....#.....",
    ],
    "reputation": [
        "..##..##..",
        ".#......#.",
        "#..####..#",
        "#.#.##.#.#",
        "#..####..#",
        "#...##...#",
        ".#......#.",
        "..#....#..",
        "...####...",
    ],
    "season": [
        "...####...",
        "..#....#..",
        ".#.####.#.",
        ".#.####.#.",
        ".#.####.#.",
        "..#....#..",
        "...####...",
        "..##..##..",
        ".##....##.",
    ],
    "party": [
        "....##....",
        "...####...",
        ".#.####.#.",
        "###.##.###",
        "###....###",
        "..######..",
        ".########.",
        "#########.",
    ],
    "guild": [
        "#.#.#.#.#.",
        "#########.",
        ".#######..",
        ".###.###..",
        ".##...##..",
        ".##...##..",
        ".#######..",
        "#########.",
    ],
    "mail": [
        "##########",
        "##......##",
        "#.#....#.#",
        "#..#..#..#",
        "#...##...#",
        "#........#",
        "##########",
    ],
    "bank": [
        ".########.",
        "#........#",
        "##########",
        "#...++...#",
        "####++####",
        "#........#",
        "##########",
    ],
    "settings": [
        "....##....",
        ".##.##.##.",
        ".########.",
        "..##..##..",
        "###....###",
        "###....###",
        "..##..##..",
        ".########.",
        ".##.##.##.",
        "....##....",
    ],
    # collection: a keepsake under a glass bell jar on a plinth (a showcase, not a chest or a book)
    "collection": [
        "....##....",
        "..######..",
        ".##....##.",
        ".#..##..#.",
        ".#.#++#.#.",
        ".#.#++#.#.",
        ".#..##..#.",
        ".#......#.",
        "##########",
        ".########.",
    ],
    # wardrobe: a tunic on a coat hanger (hook, bar, sleeved body)
    "wardrobe": [
        "....##....",
        ".....#....",
        "....#.....",
        "..######..",
        ".##++++##.",
        "###.##.###",
        "#..####..#",
        "...####...",
        "...####...",
        "...####...",
    ],
    "character_select": [
        "......++..",
        ".....++++.",
        ".....++++.",
        "..##..++..",
        ".####++++.",
        ".####+++++",
        "..##.+++++",
        ".######...",
        "########..",
        "########..",
    ],
    "waystones": [
        "....##....",
        "...####...",
        "...#++#...",
        "...#++#...",
        "...####...",
        "...####...",
        "..######..",
        ".########.",
    ],
    "market": [
        "....##....",
        "##########",
        ".#..##..#.",
        "###.##.###",
        "###.##.###",
        "....##....",
        "..######..",
    ],
    "forge_enhance": [
        ".######...",
        "########..",
        "########..",
        ".######...",
        "...##.....",
        "...##...#.",
        "...##..###",
        "...##...#.",
        "...##.....",
    ],
    "forge_gems": [
        "..######..",
        ".#.####.#.",
        "##########",
        ".########.",
        "..######..",
        "...####...",
        "....##....",
    ],
    "forge_reforge": [
        "...####...",
        "..#....#.#",
        ".#......##",
        ".#.....###",
        ".#........",
        "........#.",
        "###.....#.",
        "##......#.",
        "#.#....#..",
        "...####...",
    ],
    "forge_salvage": [
        ".######...",
        "########..",
        "########..",
        ".######...",
        "...##.....",
        "...##..+..",
        "...##.+++.",
        "...##++.++",
        "...##.+.+.",
        "...##..+..",
    ],
    # buttons
    "close": [
        "##......##",
        "###....###",
        ".###..###.",
        "..######..",
        "...####...",
        "..######..",
        ".###..###.",
        "###....###",
        "##......##",
    ],
    "confirm": [
        "........##",
        ".......###",
        "......###.",
        "##...###..",
        "###.###...",
        ".#####....",
        "..###.....",
        "...#......",
    ],
    "back": [
        "...#......",
        "..##......",
        ".########.",
        "#########.",
        ".##.....##",
        "..#......#",
        "........##",
        "...######.",
        "...#####..",
    ],
    "arrow_next": [
        "..##......",
        "..###.....",
        "...###....",
        "....###...",
        ".....###..",
        "....###...",
        "...###....",
        "..###.....",
        "..##......",
    ],
    "arrow_prev": [
        "......##..",
        ".....###..",
        "....###...",
        "...###....",
        "..###.....",
        "...###....",
        "....###...",
        ".....###..",
        "......##..",
    ],
    "arrow_up": [
        "....##....",
        "...####...",
        "..######..",
        ".###..###.",
        "###....###",
        "##......##",
    ],
    "arrow_down": [
        "##......##",
        "###....###",
        ".###..###.",
        "..######..",
        "...####...",
        "....##....",
    ],
    "info": [
        "....##....",
        "....##....",
        "..........",
        "...###....",
        "....##....",
        "....##....",
        "....##....",
        "...####...",
    ],
    "sort": [
        "########..",
        "########..",
        "..........",
        "######....",
        "######....",
        "..........",
        "####......",
        "####......",
    ],
    "slot_locked": [
        "...####...",
        "..#....#..",
        "..#....#..",
        ".########.",
        ".###++###.",
        ".###++###.",
        ".####+###.",
        ".########.",
    ],
    "equipment_stats": [
        "##########",
        "#........#",
        "#......#.#",
        "#...#..#.#",
        "#...#..#.#",
        "#.#.#..#.#",
        "#.#.#..#.#",
        "#........#",
        "##########",
    ],
}

# Class crests (gui/class/<id>, also the 16x16 inline emblems icon.class.<id>.emblem): hand-painted in
# material colours instead of a single inlay ramp. Keys are palette refs; the ink outline is added
# automatically around the painted shape. Light from the top-left on every part.
PAINT_KEYS = {
    "W": "steel.3", "S": "steel.2", "s": "steel.1",
    "G": "gold.5", "g": "gold.4", "d": "gold.3", "D": "gold.2", "k": "gold.1",
    "L": "leather.3",
    "a": "wood.3", "w": "wood.3", "v": "wood.2", "V": "wood.1",
    "f": "xp.3", "F": "xp.2",
    "C": "cyan.5", "b": "cyan.4", "B": "cyan.3", "e": "cyan.2", "c": "cyan.4",
    "h": "leather.2", "H": "leather.1", "P": "parch.5", "p": "parch.4",
    "M": "mythic.3", "m": "mythic.2", "n": "mythic.1", "X": "frost.2", "x": "frost.1",
    "Q": "parch.4", "q": "parch.3", "r": "parch.2", "o": "ink.1",
}
PAINTED = {
    # page indicator (nav slot 49 between the page arrows): two parchment leaves, the front one with three ink text
    # lines, the one behind showing along the top and right edge. Its own shape so it never shares the help "i"
    # (slot 53) or the sort bars on one screen (uiux critique 3).
    "page": [
        "...rrrrrr.",
        "..PPPPPPrq",
        "..PppppPrq",
        "..PooooPrq",
        "..PppppPrq",
        "..PoooPPrq",
        "..PppppPq.",
        "..PooooPq.",
        "..qqqqqq..",
    ],
    # party: two people, the front one bright and whole, the one behind a step darker and cut off by the front
    # figure's ink edge. Heads stand clear of the shoulders (the old three-figure mask merged into one blob at 1x).
    "party": [
        "..Qq......",
        ".Qqqr..PP.",
        ".qqqr.PPPp",
        "..qr..PPPp",
        ".......Pp.",
        ".Qqqr.....",
        "Qqqqr.PPP.",
        "Qqqo.PPPPp",
        "Qqo.PPPPPp",
        "Qqo.PPPPPp",
    ],
    # greatsword, point up-right: lit edge / body / shaded edge per row, gold guard with a cyan
    # resonance stone, leather grip, gold pommel
    "vanguard": [
        "........WW",
        ".......WSs",
        "......WSs.",
        ".....WSs..",
        "....WSs...",
        ".G.WSs....",
        "..gcs.....",
        "..Ldd.....",
        ".L...D....",
        "gd........",
    ],
    # two crossed arrows: steel broadheads up, green fletching down
    "seeker": [
        "WWs....WWW",
        "WS......Ss",
        "s.a....a.s",
        "...a..a...",
        "....aa....",
        "....aa....",
        "...a..a...",
        ".ff....ff.",
        "fF......Ff",
        "F........F",
    ],
    # staff crowned by a resonance crystal held in gold prongs
    "arcanist": [
        "....C....",
        "...CbB...",
        ".d.bBe.D.",
        ".g.BBe.d.",
        "..g.e.d..",
        "...gdD...",
        "....w....",
        "....v....",
        "....v....",
        "....D....",
    ],
    # the cracked bell of Resona between two resonance arcs
    "cantor": [
        "....gd....",
        "...GggD...",
        "C.gGggdD.C",
        "C.gGgkdD.C",
        "c.gGggkD.c",
        "..gGgdkD..",
        ".GgggdddD.",
        "....kk....",
    ],
    # lasher: a leather thong curling up from a gold grip and bursting into a white crack star
    "lasher": [
        "........P.",
        ".......PPP",
        "......h.P.",
        ".....h....",
        "..hh.h....",
        ".h..hH....",
        ".h........",
        "..d.......",
        ".gd.......",
        "gd........",
    ],
    # dancer: a half-open fan of cream and rose pleats (pivot low left, rose rim), a wind arc lifting over it
    "dancer": [
        "XXXX......",
        "....XX....",
        "..nn..XX..",
        "..PPnn..x.",
        "..PPmmn...",
        "..PmmPPn..",
        "..PmPPPn..",
        "..mPPPmmn.",
        "..gPmmmmn.",
        "...g......",
    ],
}

# name -> (style, enamel, symbol, inlay, accent)
BADGES = {
    "feature/character": ("hero", "character", "ivory", None),
    "feature/equipment": ("hero", "equipment", "ivory", None),
    "feature/skills": ("hero", "skills", "gold", None),
    "feature/talents": ("hero", "talents", "gold", None),
    "feature/constellation": ("ascension", "constellation", "ivory", None),
    "feature/season": ("ascension", "season", "gold", None),
    "feature/achievements": ("ascension", "achievements", "gold", None),
    "feature/reputation": ("ascension", "reputation", "gold", None),
    "feature/journal": ("world", "journal", "ivory", None),
    "feature/codex": ("world", "codex", "ivory", None),
    "feature/waystones": ("world", "waystones", "ivory", "cyan.4"),
    "feature/market": ("world", "market", "gold", None),
    "feature/party": ("fellowship", "party", "ivory", None),
    "feature/guild": ("fellowship", "guild", "ivory", None),
    "feature/mail": ("fellowship", "mail", "ivory", None),
    "feature/bank": ("fellowship", "bank", "gold", "ink.1"),
    "feature/settings": ("system", "settings", "ivory", None),
    "feature/character_select": ("system", "character_select", "ivory", "parch.2"),
    "feature/collection": ("system", "collection", "ivory", "cyan.3"),
    "feature/wardrobe": ("system", "wardrobe", "ivory", None),
    "feature/forge_enhance": ("forge", "forge_enhance", "steel", None),
    "feature/forge_gems": ("forge", "forge_gems", "ivory", None),
    "feature/forge_reforge": ("forge", "forge_reforge", "ivory", None),
    "feature/forge_salvage": ("forge", "forge_salvage", "steel", "cyan.3"),
    "close": ("system", "close", "ivory", None),
    "cancel": ("danger", "close", "ivory", None),
    "confirm": ("confirm", "confirm", "ivory", None),
    "back": ("system", "back", "ivory", None),
    "arrow_next": ("system", "arrow_next", "ivory", None),
    "arrow_prev": ("system", "arrow_prev", "ivory", None),
    "arrow_up": ("system", "arrow_up", "ivory", None),
    "arrow_down": ("system", "arrow_down", "ivory", None),
    "info": ("info", "info", "ivory", None),
    "sort": ("system", "sort", "ivory", None),
    "page": ("system", "page", "ivory", None),
    "slot_locked": ("dark", "slot_locked", "steel", "gold.3"),
    "equipment_stats": ("hero", "equipment_stats", "ivory", None),
    "class/vanguard": ("vanguard", "vanguard", "steel", None),
    "class/seeker": ("seeker", "seeker", "ivory", None),
    "class/arcanist": ("arcanist", "arcanist", "ivory", None),
    "class/cantor": ("cantor", "cantor", "gold", None),
    "class/lasher": ("lasher", "lasher", "gold", None),
    "class/dancer": ("dancer", "dancer", "gold", None),
}


# Profession emblems (profession/<id>, docs/modules/profession.md §11.2): gathering trades on the green
# "world" enamel, crafting trades on the bronze "forge" enamel; '+' = the trade's accent material.
S.update({
    "prof_mining": [
        "..####....",
        ".#....###.",
        "......##..",
        ".....#.#..",
        "....#...#.",
        "...#......",
        "..#...++..",
        ".#...++++.",
        "#.....++..",
    ],
    "prof_woodcutting": [
        ".###......",
        "####......",
        "#####.....",
        ".####.....",
        "...##.....",
        ".....#....",
        "..++..#...",
        ".+##+..#..",
        ".+##+...#.",
        "..++.....#",
    ],
    "prof_herbalism": [
        "+.+.+..##.",
        "+++++.#...",
        ".+++..#...",
        "..#...#..#",
        ".###...##.",
        "..#....#..",
        "..#...#...",
        "......#...",
    ],
    "prof_fishing": [
        ".........#",
        "........##",
        ".......#.#",
        "......#..#",
        ".....#...+",
        "....#...++",
        "...#...+++",
        "..#.....++",
        ".#.....++.",
        "#.......+.",
    ],
    "prof_smithing": [
        ".###......",
        ".###...+..",
        "..#..+....",
        "..#....+..",
        "##########",
        ".########.",
        "...####...",
        "..######..",
    ],
    "prof_alchemy": [
        "...+..+...",
        "....+.....",
        "...###....",
        "....#.....",
        "...#.#....",
        "..#...#...",
        ".#+++++#..",
        ".#+++++#..",
        "..#####...",
    ],
    "prof_cooking": [
        "..+.+.....",
        "...+.+.#..",
        "......#...",
        ".########.",
        "#.######.#",
        "..######..",
        "..######..",
        "...####...",
    ],
    "prof_jewelcrafting": [
        ".+++......",
        "+++++.##..",
        ".+++.#..#.",
        "..+..#..#.",
        "......##..",
        ".....#....",
        "....#.....",
        "...#......",
    ],
})
BADGES.update({
    "profession/mining": ("world", "prof_mining", "steel", "gold.4"),
    "profession/woodcutting": ("world", "prof_woodcutting", "steel", "wood.3"),
    "profession/herbalism": ("world", "prof_herbalism", "ivory", "uncommon.3"),
    "profession/fishing": ("world", "prof_fishing", "ivory", "mp.3"),
    "profession/smithing": ("forge", "prof_smithing", "steel", "fire.2"),
    "profession/alchemy": ("forge", "prof_alchemy", "ivory", "cyan.4"),
    "profession/cooking": ("forge", "prof_cooking", "steel", "parch.5"),
    "profession/jewelcrafting": ("forge", "prof_jewelcrafting", "ivory", "rare.3"),
})

# empty equipment-slot ghosts (14x14 silhouettes)
GHOSTS = {
    # empty list / nothing to show (middle of a list grid, with the reason in the tooltip): a dashed engraved
    # frame. The help "i" used to stand here and repeated the slot-53 help badge on the same screen (uiux critique 3).
    "empty": [
        "##.##.##.##.",
        "#..........#",
        "............",
        "#..........#",
        "#..........#",
        "............",
        "#..........#",
        "#..........#",
        "............",
        "#..........#",
        "##.##.##.##.",
    ],
    # empty party seat: head-and-shoulders bust (a lock here read as "locked", not "free to invite")
    "member": [
        "....####....",
        "...######...",
        "...######...",
        "...######...",
        "...######...",
        "....####....",
        ".....##.....",
        "..########..",
        ".##########.",
        "############",
        "############",
    ],
    "helmet": [
        "....####....",
        "..########..",
        ".##########.",
        ".##########.",
        "############",
        "##...##...##",
        "###..##..###",
        "####....####",
        "###......###",
        ".##......##.",
    ],
    "chest": [
        "####......####",
        "#####....#####",
        "##############",
        "##############",
        ".####....####.",
        "..##########..",
        "..##########..",
        "..##########..",
        "..##########..",
        "..##########..",
        "...########...",
    ],
    "legs": [
        "############",
        "############",
        "#####..#####",
        "####....####",
        "####....####",
        "####....####",
        "####....####",
        "####....####",
        "####....####",
        "####....####",
        "####....####",
    ],
    "boots": [
        "####....####",
        "####....####",
        "####....####",
        "####....####",
        "####....####",
        "#####...####",
        "######..#####",
        "######..######",
        "######..######",
    ],
    "ring": [
        "....###....",
        "...#####...",
        "....###....",
        "..#######..",
        ".##.....##.",
        "##.......##",
        "##.......##",
        ".##.....##.",
        "..#######..",
    ],
    "amulet": [
        "#.........#",
        "#.........#",
        ".#.......#.",
        "..#.....#..",
        "...##.##...",
        "....###....",
        "...#####...",
        "..#######..",
        "...#####...",
        "....###....",
        ".....#.....",
    ],
    "relic": [
        ".....#.....",
        "....###....",
        "...#####...",
        "...#####...",
        "..#######..",
        "..#######..",
        "...#####...",
        "#...###...#",
        ".#.......#.",
        "..#######..",
        "...#####...",
        ".....#.....",
        "...#####...",
    ],
    "main_hand": [
        "..........###",
        ".........####",
        "........####.",
        ".......####..",
        "......####...",
        ".##..####....",
        "..######.....",
        "...####......",
        "..######.....",
        ".###..##.....",
        "###...........",
        "##............",
    ],
}

RARITIES = ("common", "uncommon", "rare", "epic", "legendary", "mythic", "set")


def _mask(rows):
    g = parse_grid(rows)
    return g


def badge(pal, style, symbol, inlay, accent):
    deep, base, lit, rim_lit, rim_dim = ENAMEL[style]
    cv = Canvas(16, 16, pal)
    inside = np.ones((16, 16), dtype=bool)
    for j in range(16):
        for i in range(16):
            if min(i + j, 15 - i + j, i + 15 - j, 30 - i - j) < 2:
                inside[j, i] = False
    pad = np.pad(inside, 1)
    edge = inside & ~(pad[:-2, 1:-1] & pad[2:, 1:-1] & pad[1:-1, :-2] & pad[1:-1, 2:])
    inner = inside & ~edge
    pad2 = np.pad(inner, 1)
    rim = inner & ~(pad2[:-2, 1:-1] & pad2[2:, 1:-1] & pad2[1:-1, :-2] & pad2[1:-1, 2:])
    field = inner & ~rim
    for j in range(16):
        for i in range(16):
            if edge[j, i]:
                cv.px(i, j, "ink.1")
            elif rim[j, i]:
                cv.px(i, j, rim_lit if i + j < 15 else rim_dim)
            elif field[j, i]:
                # enamel: one lit step along the top-left, deep step along the bottom-right
                if i + j <= 4:
                    cv.px(i, j, lit)
                elif i + j >= 25:
                    cv.px(i, j, deep)
                else:
                    cv.px(i, j, base)
    painted = symbol in PAINTED
    g = _mask(PAINTED[symbol] if painted else S[symbol])
    h, w = g.shape
    ox, oy = (16 - w) // 2, (16 - h) // 2
    sym = (g != ".")
    full = np.zeros((16, 16), dtype=bool)
    full[oy:oy + h, ox:ox + w] = sym
    # drop shadow (1 px down-right, deep enamel) then outline, then the bevelled inlay
    fp = np.pad(full, 1)
    near = (fp[:-2, 1:-1] | fp[2:, 1:-1] | fp[1:-1, :-2] | fp[1:-1, 2:]) & ~full
    for j in range(16):
        for i in range(16):
            if near[j, i] and field[j, i]:
                cv.px(i, j, "ink.1")
    tone = bevel_tones(full)
    ramp = INLAY[inlay]
    for j in range(h):
        for i in range(w):
            ch = g[j, i]
            if ch == ".":
                continue
            X, Y = ox + i, oy + j
            t = tone[Y, X]
            if painted:
                cv.px(X, Y, PAINT_KEYS[ch])
            elif ch == "+" and accent:
                cv.px(X, Y, accent)
            elif ch == "*":
                cv.px(X, Y, accent or "parch.5")
            else:
                cv.px(X, Y, ramp[min(3, t + 1) if t < 3 else 3] if t >= 0 else ramp[1])
    return cv.image()


def ghost(pal, rows):
    g = _mask(rows) != "."
    h, w = g.shape
    cv = Canvas(16, 16, pal)
    ox, oy = (16 - w) // 2, (16 - h) // 2
    full = np.zeros((16, 16), dtype=bool)
    full[oy:oy + h, ox:ox + w] = g
    tone = bevel_tones(full)
    for j in range(16):
        for i in range(16):
            if full[j, i]:
                t = tone[j, i]
                cv.px(i, j, "ink.6" if t == 3 else ("ink.4" if t <= 1 else "ink.5"))
    return cv.image()


def gem_button(pal, rarity):
    cv = Canvas(16, 16, pal)
    r = 6
    yy, xx = np.mgrid[0:16, 0:16]
    d = np.abs(xx - 7.5) + np.abs(yy - 7.5)
    gm = d <= r + 0.5
    tone = gem_tones(gm)
    ramp = [f"{rarity}.0", f"{rarity}.1", f"{rarity}.2", f"{rarity}.3", "parch.5"]
    for j in range(16):
        for i in range(16):
            if gm[j, i]:
                cv.px(i, j, ramp[tone[j, i]])
            elif d[j, i] <= r + 1.5:
                cv.px(i, j, "ink.1")
    # facet lines: table edge
    for j in range(16):
        for i in range(16):
            if gm[j, i] and abs(d[j, i] - 3.0) < 0.5 and tone[j, i] >= 2 and (i + j) < 15:
                cv.px(i, j, ramp[3])
    return cv.image()


def season_progress(pal, filled=True):
    """Progress-rail segment for the season menu (fills the recessed rail in row 2)."""
    cv = Canvas(16, 16, pal)
    ramp = ("cyan.1", "cyan.2", "cyan.3", "cyan.5") if filled else ("ink.2", "ink.3", "ink.4", "ink.5")
    cv.rect(0, 5, 15, 10, ramp[1])
    cv.hline(0, 15, 5, ramp[3])
    cv.hline(0, 15, 6, ramp[2])
    cv.hline(0, 15, 10, ramp[0])
    cv.hline(0, 15, 4, "ink.1")
    cv.hline(0, 15, 11, "ink.1")
    return cv.image()


def toggle(pal, on):
    cv = Canvas(16, 16, pal)
    track = ("xp.0", "xp.1", "xp.2") if on else ("ink.1", "ink.2", "ink.3")
    cv.rect(1, 4, 14, 11, track[1])
    cv.hline(2, 13, 4, track[2])
    cv.hline(2, 13, 11, track[0])
    for x, y in ((1, 4), (14, 4), (1, 11), (14, 11)):
        cv.a[y, x] = 0
    for i in range(2, 14):
        cv.px(i, 3, "ink.1")
        cv.px(i, 12, "ink.1")
    for j in range(5, 11):
        cv.px(0, j, "ink.1")
        cv.px(15, j, "ink.1")
    for x, y in ((1, 4), (14, 4), (1, 11), (14, 11)):
        cv.px(x, y, "ink.1")
    kx = 8 if on else 2
    knob = [".oooo.", "o4433o", "o4332o", "o3321o", "o3221o", "o2211o", ".oooo."]
    keys = {"o": "ink.1", "4": "parch.5", "3": "parch.4", "2": "parch.3", "1": "parch.2"}
    for j, row in enumerate(knob):
        for i, ch in enumerate(row):
            if ch != ".":
                cv.px(kx + i, 4 + j, keys[ch])
    return cv.image()


# Profession perk medallion (``gui/perk_pips/<chosen>_<ready>``): sits inside the bronze trait ring of
# menu.bg.professions (row under each profession badge). Four gem pips = the 25/50/75/100 milestones, filled
# clockwise from the top: gold = perk chosen, green = milestone reached and a perk waiting to be picked,
# carved = not reached; the waiting pip is hollow so it differs by shape too. Replaces a toggle switch that read as "settings" on a round socket.
PERK_PIPS = ((7.5, 3.5), (11.5, 7.5), (7.5, 11.5), (3.5, 7.5))   # centres of 4x4 pips
PIP_TONES = {  # (top-left lit, mid, bottom-right shade, outline)
    "chosen": ("gold.5", "gold.3", "gold.1", "ink.1"),
    "ready": ("xp.3", "xp.3", "xp.2", "ink.1"),        # bright all round so the hollow ring stays a ring
    "locked": ("ink.0", "ink.0", "ink.4", None),       # carved hole with a lit lip, no rim (rims read as cartwheel spokes)
}


def perk_pips(pal, chosen, ready):
    """Four 4x4 gem pips in a rosette (N, E, S, W) around a bronze stud, clockwise from the top."""
    cv = Canvas(16, 16, pal)
    states = ["chosen"] * chosen + ["ready"] * ready
    states += ["locked"] * (4 - len(states))
    for (cx, cy), st in zip(PERK_PIPS, states):
        lit, mid, shade, rim = PIP_TONES[st]
        for j in range(16):
            for i in range(16):
                dx, dy = i - cx, j - cy
                d = abs(dx) + abs(dy)
                if d <= 1.0 and st == "ready":
                    cv.px(i, j, "ink.0")          # hollow: "open, pick one" reads by shape, not colour alone
                elif d <= 2.0:
                    cv.px(i, j, lit if dx + dy < -1.0 else shade if dx + dy > 1.0 else mid)
                elif d <= 3.0 and rim:
                    cv.px(i, j, rim)
    cv.px(7, 7, "bronze.3")
    cv.px(8, 7, "bronze.2")
    cv.px(7, 8, "bronze.2")
    cv.px(8, 8, "bronze.1")
    return cv.image()

# activities (docs/modules/diversity_activities.md §12): a festival pennant on a pole, red stripe through it
S["activities"] = [
    "##........",
    "#####.....",
    "#++######.",
    "#++++#####",
    "#++######.",
    "#####.....",
    "##........",
    "#.........",
    "#.........",
    "##........",
]
BADGES["feature/activities"] = ("world", "activities", "gold", "hp.2")

# world map (docs/modules/worldmap.md): a location pin standing on a chart
S["map"] = [
    "...####...",
    "..######..",
    "..##++##..",
    "..##++##..",
    "..######..",
    "...####...",
    "#...##...#",
    "##..##..##",
    "##########",
]
BADGES["feature/map"] = ("world", "map", "ivory", "cyan.4")


def generate(ctx):
    pal = ctx.palette
    out = {}
    for name, (style, sym, inlay, accent) in BADGES.items():
        out[name] = badge(pal, style, sym, inlay, accent)
    for slot, rows in GHOSTS.items():
        out[f"slot_{slot}"] = ghost(pal, rows)
    for r in RARITIES:
        out[f"rarity/{r}"] = gem_button(pal, r)
    out["season_progress"] = season_progress(pal, True)
    out["season_progress_empty"] = season_progress(pal, False)
    out["toggle_on"] = toggle(pal, True)
    out["toggle_off"] = toggle(pal, False)
    for chosen in range(5):
        for ready in range(5 - chosen):
            out[f"perk_pips/{chosen}_{ready}"] = perk_pips(pal, chosen, ready)
    for name, img in out.items():
        ctx.gen_images[f"gui/{name}"] = img
