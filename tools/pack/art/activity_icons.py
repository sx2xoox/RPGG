#!/usr/bin/env python3
"""Authoring script for the activity icons (docs/modules/diversity_activities.md §12).

    python3 tools/pack/art/activity_icons.py         # sprites + resourcepack/items/activity_icons.yml + preview

16x16 palette-indexed drawings with the misc_items.py conventions ('.' empty, 'o' ink.1, the 1 px ink outline
is added automatically, keys in ``noline`` never spawn an outline). Light from the top-left.

Most icons are hand-drawn rows. The commission cards share one parchment notice (pin, ruled lines, curled
corner) with a hand-drawn stamp per trade printed on it, so a craft / gather / fish card reads by its stamp
alone; weekly cards swap the curl for a gold header band and a wax seal, a finished card gets a green tick.
"_on" variants (selected tab / queued arena mode) lift every tone one step and add a gold sparkle in the
emptiest corner, so the state reads even without the enchant glint.

Outputs
    resourcepack/sprites/item/activity/<id>.yml     sprites
    resourcepack/sprites/icon/currency/artisan_seal.yml  8x8 inline glyph (resourcepack/glyphs/icons_activity.yml)
    resourcepack/items/activity_icons.yml           item models gui/activity/*, currency/artisan_seal_*,
                                                    activity/festival_fishing_rod
    resourcepack/build/previews/activity/icons.png
"""
from __future__ import annotations

import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(ROOT / "tools" / "pack"))

from misc_items import Icon, render  # noqa: E402

SPRITES = ROOT / "resourcepack" / "sprites" / "item" / "activity"
GLYPH_SPRITE = ROOT / "resourcepack" / "sprites" / "icon" / "currency" / "artisan_seal.yml"
ITEMS = ROOT / "resourcepack" / "items" / "activity_icons.yml"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "activity"
PALETTE = ROOT / "resourcepack" / "palette.yml"


class AIcon(Icon):
    def __init__(self, mid, rows, keys, note, noline="", type="generated", model=None):
        super().__init__(mid, rows, keys, note, noline, type)
        self.model = model or mid

    @property
    def sprite(self):
        return "item/activity/" + self.id


def overlay(base, stamp, x0, y0):
    """Paint a small drawing onto a 16x16 drawing ('.' in the stamp keeps the base pixel)."""
    rows = [list(r) for r in base]
    for dy, line in enumerate(stamp):
        for dx, ch in enumerate(line):
            if ch != ".":
                rows[y0 + dy][x0 + dx] = ch
    return ["".join(r) for r in rows]


def check(rows, name):
    assert len(rows) == 16, f"{name}: {len(rows)} rows"
    for i, r in enumerate(rows):
        assert len(r) == 16, f"{name}: row {i} has {len(r)} cols: {r!r}"
    return rows


# ====================================================================================== commission notices
NOTE = [
    "................",
    ".......rR.......",
    "...LLLLRDLLLL...",
    "...LMMMMMMMMS...",
    "...LMllllllMS...",
    "...LMMMMMMMMS...",
    "...LMMMMMMMMS...",
    "...LMMMMMMMMS...",
    "...LMMMMMMMMS...",
    "...LMMMMMMMMS...",
    "...LMMMMMMMMS...",
    "...LMMMMMMMMS...",
    "...LMMMMMMcCS...",
    "...SSSSSSScS....",
    "................",
    "................",
]
NOTE_KEYS = {"L": "parch.5", "M": "parch.4", "S": "parch.2", "l": "parch.2", "r": "hp.3", "R": "hp.2",
             "D": "hp.1", "c": "parch.3", "C": "parch.1"}

NOTE_WEEKLY = [
    "................",
    "...aaaaaaaaaa...",
    "...AgAAAAAAgB...",
    "...BBBBBBBBBB...",
    "...LMllllllMS...",
    "...LMMMMMMMMS...",
    "...LMMMMMMMMS...",
    "...LMMMMMMMMS...",
    "...LMMMMMMMMS...",
    "...LMMMMMMMMS...",
    "...LMMMMMMMMS...",
    "...LMMMMMMwwS...",
    "...LMMMMMwWWx...",
    "...SSSSSSwWxx...",
    ".........xx.....",
    "................",
]
NOTE_WEEKLY_KEYS = dict(NOTE_KEYS, a="gold.4", A="gold.3", B="gold.2", g="gold.5", w="vio.3", W="vio.2",
                        x="vio.1")

# trade stamps, printed in two inks on the notice (rows 6-11)
STAMP_CRAFT = [   # hammer over a small anvil
    ".hHHHk..",
    ".HHHHk..",
    "...wk...",
    "...wk...",
    ".nNNNNn.",
    "..nNNn..",
    ".nNNNNn.",
]
STAMP_CRAFT_KEYS = {"h": "steel.3", "H": "steel.2", "k": "steel.1", "w": "wood.2", "n": "steel.1", "N": "steel.0"}

STAMP_GATHER = [  # sprout with two leaves out of a soil mound
    "Gg...gG.",
    "GGg.gGG.",
    ".GGgGG..",
    "...k....",
    "...k....",
    "..bBBb..",
    ".bBBBBb.",
]
STAMP_GATHER_KEYS = {"G": "uncommon.2", "g": "uncommon.1", "k": "uncommon.0", "b": "wood.2", "B": "wood.1"}

STAMP_FISH = [    # fish swimming left, forked tail
    "........",
    "..FFFF.F",
    ".FFeFFFF",
    "FFFFFFF.",
    ".ffffff.",
    "..ffff.f",
    "........",
]
STAMP_FISH_KEYS = {"F": "mp.2", "f": "mp.1", "e": "ink.1"}

STAMP_TICK = [
    ".......t",
    "......tT",
    ".....tT.",
    "t...tT..",
    "Tt.tT...",
    ".TtT....",
    "..T.....",
]
STAMP_TICK_KEYS = {"t": "uncommon.2", "T": "uncommon.1"}


def notice(stamp, skeys, weekly=False, x=4, y=6):
    base, keys = (NOTE_WEEKLY, NOTE_WEEKLY_KEYS) if weekly else (NOTE, NOTE_KEYS)
    k = dict(keys)
    k.update(skeys)
    return check(overlay(base, stamp, x, y), "notice"), k


# ====================================================================================== tabs
BOARD = [
    "................",
    "................",
    ".aaaaaaaaaaaaaB.",
    ".aCCCCCCCCCCCCB.",
    ".aCLLrLLCCLrLCB.",
    ".aCLMMMSCCLMSCB.",
    ".aCLMllSCCLlSCB.",
    ".aCLMMMSCCLMSCB.",
    ".aCLMllSCCSSSCB.",
    ".aCLMMMSCCCCCCB.",
    ".aCSSSSSCCCCCCB.",
    ".aCCCCCCCCCCCCB.",
    ".BBBBBBBBBBBBBB.",
    "..dd........dd..",
    "..dd........dd..",
    "................",
]
BOARD_KEYS = {"a": "wood.3", "B": "wood.1", "C": "leather.1", "L": "parch.5", "M": "parch.4", "S": "parch.2",
              "l": "parch.2", "r": "hp.2", "d": "wood.1"}

ROD = [
    "................",
    "............aW..",
    "...........aW.l.",
    "..........aW..l.",
    ".........aW...l.",
    "........aW....l.",
    ".......aW.....l.",
    "......aW.....rR.",
    ".....bBc.....RR.",
    "....bBBc.....pP.",
    "...gdcc.......j.",
    "..gdd.........j.",
    ".gdd........j.j.",
    ".dd..........j..",
    "................",
    "................",
]
ROD_KEYS = {"a": "wood.3", "W": "wood.2", "l": "parch.4", "r": "hp.3", "R": "hp.2", "p": "parch.5",
            "P": "parch.3", "j": "steel.3", "b": "bronze.3", "B": "bronze.2", "c": "bronze.1", "g": "leather.3",
            "d": "leather.2"}

FLAG = [
    "................",
    "..gG............",
    "..aAwwkkwwkk....",
    "..aAwwkkwwkkww..",
    "..aAkkwwkkwwkk..",
    "..aAkkwwkkwwkk..",
    "..aAwwkkwwkkww..",
    "..aAwwkkwwkk....",
    "..aA............",
    "..aA............",
    "..aA............",
    "..aA............",
    "..aA............",
    ".bBBb...........",
    "................",
    "................",
]
FLAG_KEYS = {"g": "gold.5", "G": "gold.3", "a": "wood.3", "A": "wood.1", "w": "parch.5", "k": "steel.1",
             "b": "steel.2", "B": "steel.1"}

SWORDS = [
    "................",
    ".sS..........Ss.",
    "..sS........Ss..",
    "...sS......Ss...",
    "....sS....Ss....",
    ".....sS..Ss.....",
    "......sSSs......",
    ".......SS.......",
    "......sSSs......",
    ".....Ss..sS.....",
    "...g.Ss..sS.g...",
    "....gGg..gGg....",
    "....dgG..Ggd....",
    "...dd.G..G.dd...",
    "..pp........pp..",
    "................",
]
SWORDS_KEYS = {"s": "steel.3", "S": "steel.2", "g": "gold.4", "G": "gold.2", "d": "leather.2", "p": "gold.3"}

SHIELD_SWORDS = [
    "................",
    ".s............s.",
    "..s..aaaaaa..s..",
    "...saAAAAAABs...",
    "...aAAArrAABB...",
    "...aAArRRrABB...",
    "...aAArRRrABB...",
    "...aAAArrAABB...",
    "...aAAAAAAABB...",
    "....aAAAAABB....",
    "...g.aAAABB.g...",
    "....g.aABB.g....",
    "...dd..BB..dd...",
    "..dd........dd..",
    ".pp..........pp.",
    "................",
]
SHIELD_SWORDS_KEYS = {"s": "steel.3", "a": "mp.3", "A": "mp.2", "B": "mp.1", "r": "gold.4", "R": "gold.3",
                      "g": "gold.4", "d": "leather.2", "p": "gold.3"}

COMPASS = [
    "................",
    ".....aaaaaa.....",
    "...aaAAAAAABB...",
    "..aAApprRppBBB..",
    "..aAppprRpppBB..",
    ".aAppprrRRpppBB.",
    ".aAppprrRRpppBB.",
    ".aAnnppcCppnnBB.",
    ".aApppssSSppPBB.",
    ".aApppssSSpPPBB.",
    "..aApppsSpPPBB..",
    "..aBpppsSPPPBB..",
    "...aBBPPPPBBB...",
    ".....BBBBBB.....",
    "................",
    "................",
]
COMPASS_KEYS = {"a": "bronze.3", "A": "bronze.2", "B": "bronze.1", "p": "parch.5", "P": "parch.3",
                "n": "ink.3", "r": "hp.3", "R": "hp.2", "s": "steel.3",
                "S": "steel.2", "c": "gold.4", "C": "gold.2"}

# ====================================================================================== commission header / clock
SCROLL = [
    "................",
    "................",
    "..aA........aA..",
    ".aAAbLLLLLLbAAB.",
    ".aAAbMMMMMMbAAB.",
    ".aAAbMllllMbAAB.",
    ".aAAbMMMMMMbAAB.",
    ".aAAbMllllMbAAB.",
    ".aAAbMMMMMMbAAB.",
    ".aAAbMlllMMbAAB.",
    ".aAAbMMMMMMbAAB.",
    ".aAAbSSSSSSbAAB.",
    "..BB........BB..",
    "................",
    "................",
    "................",
]
SCROLL_KEYS = {"a": "wood.3", "A": "wood.2", "B": "wood.1", "b": "parch.3", "L": "parch.5", "M": "parch.4",
               "S": "parch.2", "l": "parch.2"}

SUN = [  # small printed sun, daily board
    ".y.y.",
    "..Y..",
    "yYYYy",
    "..Y..",
    ".y.y.",
]
SUN_KEYS = {"y": "gold.3", "Y": "gold.4"}

RIBBON_SEAL = [
    "..ww..",
    ".wWWx.",
    ".WWWx.",
    "..xx..",
    ".r..r.",
    "r....r",
]
RIBBON_SEAL_KEYS = {"w": "vio.3", "W": "vio.2", "x": "vio.1", "r": "hp.2"}

HOURGLASS = [
    "................",
    "...aaaaaaaaaa...",
    "...BBBBBBBBBB...",
    "....g......h....",
    "....gyyyyyyh....",
    "....g.yyyy.h....",
    "....g..yy..h....",
    "....g..yy..h....",
    "....g..y...h....",
    "....g.y....h....",
    "....g.yyyy.h....",
    "....gyyyyyyh....",
    "...aaaaaaaaaa...",
    "...BBBBBBBBBB...",
    "................",
    "................",
]
HOURGLASS_KEYS = {"a": "wood.3", "B": "wood.1", "g": "cyan.4@200", "h": "cyan.2@200", "y": "gold.4"}

LEDGER = [
    "................",
    "................",
    "................",
    "..LLLLL.LLLLLr..",
    ".LMMMMMLMMMMMrS.",
    ".LMlllMLMlllMrS.",
    ".LMMMMMLMMMMMrS.",
    ".LMllMMLMlllMrS.",
    ".LMMMMMLMMMMMrS.",
    ".LMlllMLMllMMrS.",
    ".LMMMMMLMMMMMRS.",
    ".bbbbbbbbbbbbRb.",
    ".BBBBBBBBBBBBBB.",
    "................",
    "................",
    "................",
]
LEDGER_KEYS = {"L": "parch.5", "M": "parch.4", "S": "parch.2", "l": "parch.2", "r": "hp.2", "R": "hp.1",
               "b": "leather.2", "B": "leather.1"}

# ====================================================================================== fishing
ROSETTE = [
    "................",
    ".....aAaAa......",
    "....aAbbbbAa....",
    "...aAbFFFFbAa...",
    "...AbFFeFFFbA...",
    "...aFFFFFFFFa...",
    "...AbffffffbA...",
    "...aAbffffbAa...",
    "....aAbbbbAa....",
    ".....aAaAa......",
    ".....rr.rr......",
    "....rrR.Rrr.....",
    "....rR...Rr.....",
    "...rR.....Rr....",
    "...R.......R....",
    "................",
]
ROSETTE_KEYS = {"a": "mp.3", "A": "mp.2", "b": "parch.5", "F": "mp.2", "f": "mp.1", "e": "ink.1",
                "r": "mp.2", "R": "mp.1"}
ROSETTE_LIVE_KEYS = {"a": "gold.5", "A": "gold.3", "b": "parch.5", "F": "hp.2", "f": "hp.1", "e": "ink.1",
                     "r": "hp.2", "R": "hp.1"}

SPLASH = [   # the "live" corner: a bobber dipping with a splash ring
    ".c..c.",
    "..rR..",
    "c.pP.c",
    ".cccc.",
]
SPLASH_KEYS = {"c": "cyan.4", "r": "hp.3", "R": "hp.2", "p": "parch.5", "P": "parch.3"}

FISH_UNKNOWN = [
    "................",
    "................",
    "......FFF.......",
    "....FFFFFFF...F.",
    "...FFFFFFFFF.FF.",
    "..FFFFFFFFFFFFF.",
    ".FFeFFFFFFFFFF..",
    ".FFFFFFFFFFFF...",
    ".FFFFFFFFFFFFF..",
    "..fffffffffff.f.",
    "...fffffffff.ff.",
    ".....fffffff....",
    "................",
    "................",
    "................",
    "................",
]
FISH_UNKNOWN_KEYS = {"F": "ink.5", "f": "ink.4", "e": "ink.2", "q": "parch.4"}
QUESTION = [".qqq.", "q...q", "....q", "..qq.", "..q..", ".....", "..q.."]

# ====================================================================================== medals / races
MEDAL = [
    "................",
    "...rr......bb...",
    "...rRr....bBb...",
    "....rRr..bBb....",
    ".....rRrbBb.....",
    "......rRbB......",
    ".....aaaaaB.....",
    "....aAAAAAAB....",
    "...aAAAsAAAAB...",
    "...aAAsssAAAB...",
    "...aAsssssAAB...",
    "...aAAsssAAAB...",
    "...aAAsAsAAAB...",
    "....aAAAAAAB....",
    ".....BBBBBB.....",
    "................",
]
MEDAL_RIBBON = {"r": "hp.2", "R": "hp.1", "b": "mp.2", "B": "mp.1"}
MEDAL_METAL = {
    "gold": {"a": "gold.5", "A": "gold.4", "s": "gold.3", "B": "gold.2"},
    "silver": {"a": "steel.3", "A": "common.2", "s": "steel.2", "B": "steel.1"},
    "bronze": {"a": "bronze.3", "A": "bronze.2", "s": "bronze.1", "B": "bronze.0"},
}

WING_BOOT = [
    "................",
    "..........ww....",
    "......LLL.wWw...",
    "......LMMwWfWw..",
    "......LMMwWWfWww",
    "......LMMSwWWfW.",
    "......LMMS.wWW..",
    "......LMMS......",
    ".....LMMMS......",
    "....LMMMMS......",
    "..LLMMMMMSS.....",
    ".LMMMMMMMMS.....",
    ".LMMMMMMMMS.....",
    ".ddddddddddd....",
    "................",
    "................",
]
WING_BOOT_KEYS = {"L": "leather.3", "M": "leather.2", "S": "leather.1", "d": "leather.0", "w": "parch.5",
                  "W": "parch.4", "f": "parch.2"}

HORSE = [
    "................",
    ".......nn.......",
    "......nMMn......",
    ".....mMMMMn.....",
    "....mMMMMMMS....",
    "...mMMeMMMMMS...",
    "..mMMMMMMMMMSS..",
    ".mMMMMMMMMMMMS..",
    ".MMMMSSMMMMMMS..",
    ".tMMS..SMMMMMS..",
    "..tt...SMMMMMS..",
    ".......SMMMMSS..",
    "......SMMMMMS...",
    "......SSSSSS....",
    "................",
    "................",
]
HORSE_KEYS = {"n": "ink.3", "m": "ink.4", "M": "leather.2", "S": "leather.1", "e": "ink.1", "t": "leather.0"}

STOPWATCH = [
    "................",
    "......aAA.......",
    ".......B........",
    ".....aaaaa......",
    "...aaAAAAAAB....",
    "..aApppppppBB...",
    "..AppppnpppPB...",
    ".aApppppppppBB..",
    ".aAppppnnnnpBB..",
    ".aApppppppppBB..",
    ".aAppppppppPBB..",
    "..AppppnppPPB...",
    "..aBpppppPPBB...",
    "...BBBBBBBBB....",
    "................",
    "................",
]
STOPWATCH_KEYS = {"a": "steel.3", "A": "steel.2", "B": "steel.1", "p": "parch.5", "P": "parch.3", "n": "ink.2"}

# ====================================================================================== arena
TWO_SHIELDS = [
    "................",
    "................",
    ".aaaaaa.........",
    ".aAAAAB.ccccc...",
    ".aAgAAB.cCCCCD..",
    ".aAgggBcCCyCCD..",
    ".aAAgABcCyyyCD..",
    ".aAAgABcCCyCCD..",
    "..aAABBcCCyCCD..",
    "...aB..cCCCCCD..",
    "........cCCCD...",
    ".........cCD....",
    "..........D.....",
    "................",
    "................",
    "................",
]
TWO_SHIELDS_KEYS = {"a": "mp.3", "A": "mp.2", "B": "mp.1", "g": "parch.5", "c": "hp.3", "C": "hp.2",
                    "D": "hp.1", "y": "gold.4"}

RULE_BOOK = [
    "................",
    "................",
    "...aaaaaaaaaa...",
    "..aAAAAAAAAAAp..",
    "..aAAAAsAAAAAp..",
    "..aAAAAsAAAAAp..",
    "..aAAAAsAAAAAp..",
    "..aAAAAsAAAAAp..",
    "..aAAAgGgAAAAp..",
    "..aAAAAdAAAAAp..",
    "..aAAAAAAAAAAp..",
    "..aBBBBBBBBBBp..",
    "..LLLLLLLLLLLp..",
    "...BBBBBBBBBB...",
    "................",
    "................",
]
RULE_BOOK_KEYS = {"a": "hp.2", "A": "hp.1", "B": "hp.0", "p": "parch.3", "L": "parch.5", "s": "steel.3",
                  "g": "gold.4", "G": "gold.3", "d": "leather.3"}

PLAQUE = [
    "................",
    "......gGg.......",
    ".....gGGGg......",
    "..aaaaaaaaaaB...",
    "..aAAAAAAAAAB...",
    "..aAyyyAvvvAB...",
    "..aAAAAAAAAAB...",
    "..aAsssAvvAAB...",
    "..aAAAAAAAAAB...",
    "..aAbbbAvAAAB...",
    "..aAAAAAAAAAB...",
    "..BBBBBBBBBBB...",
    "................",
    "................",
    "................",
    "................",
]
PLAQUE_KEYS = {"g": "gold.4", "G": "gold.3", "a": "wood.3", "A": "wood.1", "B": "wood.0", "y": "gold.4",
               "s": "steel.3", "b": "bronze.2", "v": "parch.3"}

WHITE_FLAG = [
    "................",
    "..b.............",
    "..bwwww.........",
    "..bwWWWww.ww....",
    "..bwWWWWwwWw....",
    "..bwWWWWWWWw....",
    "..bwWWWWWWWS....",
    "..bwWWSSWWWS....",
    "..bWWS..SWS.....",
    "..bSS....S......",
    "..b.............",
    "..b.............",
    "..b.............",
    "..b.............",
    ".BBB............",
    "................",
]
WHITE_FLAG_KEYS = {"b": "wood.2", "B": "wood.1", "w": "physical.2", "W": "physical.1", "S": "physical.0"}

BADGE = [   # rank shield; chevrons drawn per rank
    "................",
    "...aaaaaaaaaa...",
    "...aAAAAAAAAB...",
    "...aAAAAAAAAB...",
    "...aAAAAAAAAB...",
    "...aAAAAAAAAB...",
    "...aAAAAAAAAB...",
    "...aAAAAAAAAB...",
    "...aAAAAAAAAB...",
    "....aAAAAAAB....",
    ".....aAAAAB.....",
    "......aAAB......",
    ".......BB.......",
    "................",
    "................",
    "................",
]
CHEVRON = ["c......c", "cC....Cc", ".cC..Cc.", "..cCCc..", "...cc..."]
RANKS = [   # (shield ramp, chevron ramp, chevron count, crown)
    ({"a": "wood.3", "A": "wood.2", "B": "wood.1"}, {"c": "bronze.3", "C": "bronze.2"}, 1, False),
    ({"a": "steel.3", "A": "steel.2", "B": "steel.1"}, {"c": "parch.5", "C": "parch.3"}, 2, False),
    ({"a": "gold.4", "A": "gold.3", "B": "gold.1"}, {"c": "parch.5", "C": "hp.2"}, 3, False),
    ({"a": "cyan.4", "A": "cyan.2", "B": "cyan.1"}, {"c": "parch.5", "C": "gold.4"}, 3, True),
]
CROWN = ["k.k.k", "kKkKk", "KKKKK"]
CROWN_KEYS = {"k": "gold.5", "K": "gold.3"}

# ====================================================================================== explore
PIN_MAP = [
    "................",
    "......rrrr......",
    ".....rRRRRD.....",
    ".....RRhhRD.....",
    ".....RRhhRD.....",
    ".....DRRRDD.....",
    "......DRDD......",
    ".......DD.......",
    "..gggggDggggg...",
    ".gGGGGGgGGGGGg..",
    ".gGGyGGGGGgGGG..",
    "..GGGGGGGGGGGd..",
    "...GGdGGGGdGd...",
    "....dddddddd....",
    "................",
    "................",
]
PIN_MAP_KEYS = {"r": "hp.3", "R": "hp.2", "D": "hp.1", "h": "parch.5", "g": "uncommon.2", "G": "uncommon.1",
                "y": "gold.4", "d": "uncommon.0"}

FOLDED_MAP = [
    "................",
    "................",
    "..LLLlMMMLLLlM..",
    "..LMMlMMMLMMlM..",
    "..LMrlMMMLMMlS..",
    "..LMMrMMrLMMlS..",
    "..LMMlrMMrMMlS..",
    "..LMMlMMMLrMlS..",
    "..LMMlMMMLMrlS..",
    "..LMMlMMMLMxlx..",
    "..LMMlMMMLMMxS..",
    "..LMMlMMMLMxlx..",
    "..SSSsSSSSSSsS..",
    "................",
    "................",
    "................",
]
FOLDED_MAP_KEYS = {"L": "parch.5", "M": "parch.4", "S": "parch.2", "l": "parch.3", "s": "parch.1",
                   "r": "hp.2", "x": "hp.1"}

QUILL_SCROLL = [
    "................",
    "............ww..",
    "...........wWW..",
    "..........wWW...",
    ".........wWW....",
    "..LLLLLLwWWLL...",
    ".LMMMMMwWWMMS...",
    ".LMllllWWlMMS...",
    ".LMMMMkMMMMMS...",
    ".LMlllklllMMS...",
    ".LMMMkMMMMMMS...",
    ".LMllllllMMMS...",
    ".LMMMMMMMMMMS...",
    "..SSSSSSSSSS....",
    "................",
    "................",
]
QUILL_SCROLL_KEYS = {"w": "physical.2", "W": "physical.1", "k": "ink.2", "L": "parch.5", "M": "parch.4",
                     "S": "parch.2", "l": "parch.2"}

STAR_ROSE = [
    "................",
    ".......y........",
    ".......yY.......",
    "......yYY.......",
    "..s...yYY...s...",
    "...s.yYYYY.s....",
    "....yYYhYYY.....",
    ".yyyYYhhhYYYYY..",
    "..YYYYYhYYYYY...",
    "....YYYYYYY.....",
    "...s.YYYYY.s....",
    "..s...YYY...s...",
    "......YYY.......",
    ".......YY.......",
    ".......Y........",
    "................",
]
STAR_ROSE_KEYS = {"y": "gold.5", "Y": "gold.3", "h": "holy.2", "s": "gold.5"}

# ====================================================================================== currency / goods
SEAL = [  # one artisan seal: violet wax disc, bronze anvil pressed into it
    "......",
]
SEAL_SMALL = [
    "................",
    "................",
    "................",
    "................",
    "......wwww......",
    ".....wWWWWx.....",
    "....wWbbbbWx....",
    "....wWWbBWWx....",
    "....wWbbbBWx....",
    "....wWWWWWxx....",
    ".....xWWWxx.....",
    "......xxxx......",
    "................",
    "................",
    "................",
    "................",
]
SEAL_MEDIUM = [
    "................",
    "................",
    "................",
    "........wwww....",
    ".......wWWWWx...",
    "...wwwwWbbbbWx..",
    "..wWWWWxWbBWWx..",
    ".wWbbbbWxbbBWx..",
    ".wWWbBWWxWWWxx..",
    ".wWbbbBWxWWxx...",
    ".wWWWWWxxxxx....",
    "..xWWWxx........",
    "...xxxx.........",
    "................",
    "................",
    "................",
]
SEAL_LARGE = [
    "................",
    ".....wwww.......",
    "....wWWWWx......",
    "...wWbbbbWx.....",
    "...wWWbBWWx.....",
    "...wWbbbBWx.....",
    "...wWWWWWxwwww..",
    "..wwwwWWxwWWWWx.",
    ".wWWWWxxwWbbbbWx",
    "wWbbbbWxwWWbBWWx",
    "wWWbBWWxwWbbbBWx",
    "wWbbbBWxwWWWWWxx",
    "wWWWWWxx.xWWWxx.",
    ".xWWWxx...xxxx..",
    "..xxxx..........",
    "................",
]
SEAL_KEYS = {"w": "vio.4", "W": "vio.3", "x": "vio.1", "b": "gold.4", "B": "gold.2"}

SEAL_GLYPH = [   # 8x8, outline drawn in
    ".oooooo.",
    "o344442o",
    "o4bbbb2o",
    "o44bB42o",
    "o4bbbB2o",
    "o422221o",
    ".o2111o.",
    "..oooo..",
]
SEAL_GLYPH_KEYS = {"o": "ink.1", "3": "vio.5", "4": "vio.4", "2": "vio.2", "1": "vio.1", "b": "gold.4",
                   "B": "gold.2"}

FESTIVAL_ROD = [
    ".............aa.",
    "............aAx.",
    "...........aA.l.",
    "..........aA..l.",
    ".........aA...l.",
    "........aA....l.",
    ".......aA.....l.",
    "......aA.....rR.",
    ".....gGc.....pP.",
    "....gGGc......j.",
    "...hhcc....j..j.",
    "..hHh.......jj..",
    ".tHh.T..........",
    "tHh..tT.........",
    "hh....T.........",
    "................",
]
FESTIVAL_ROD_KEYS = {"a": "gold.5", "A": "gold.3", "x": "gold.2", "l": "parch.4", "r": "hp.3", "R": "hp.2",
                     "p": "parch.5", "P": "parch.3", "j": "steel.3", "g": "gold.4", "G": "gold.3", "c": "gold.1",
                     "h": "mp.2", "H": "mp.1", "t": "hp.2", "T": "hp.1"}

# ====================================================================================== fish trophies
# A mounted fish on a rounded wooden plaque. The rim and the little name plate are the size tier: bronze = big one
# (top 20 %), silver = 월척 (top 5 %), gold with a sparkle = record class (top 1 %). Shown in the fishing tab for a
# species whose best catch reached that tier, so the trophy wall reads at a glance.
PLAQUE_FISH_BOARD = [
    "................",
    "....aaaaaaaa....",
    "..aaAAAAAAAAbb..",
    ".aAAwwwwwwwwBBb.",
    ".aAwWWWWWWWWwBb.",
    ".aAwWWWWWWWWwBb.",
    ".aAwWWWWWWWWwBb.",
    ".aAwWWWWWWWWwBb.",
    ".aAwWWWWWWWWwBb.",
    ".aAwWWWWWWWWwBb.",
    ".aABwwwwwwwwBBb.",
    "..abBBnnnnBBbb..",
    "....bbNNNNbb....",
    "................",
    "................",
    "................",
]
MOUNTED_FISH = [   # facing left, forked tail; the back catches the light, pale belly
    "..ddd....",
    ".FFFFF..T",
    "FeFFFFFT.",
    ".hhhhf..T",
    "..dd.....",
]
MOUNTED_FISH_KEYS = {"F": "cyan.3", "f": "cyan.2", "d": "cyan.1", "h": "cyan.4", "T": "cyan.2", "e": "ink.1",
                     "w": "wood.1", "W": "wood.2"}
PLAQUE_METAL = {
    "big": {"a": "bronze.3", "A": "bronze.2", "B": "bronze.1", "b": "bronze.0", "n": "bronze.3", "N": "bronze.1"},
    "trophy": {"a": "common.2", "A": "steel.3", "B": "steel.2", "b": "steel.1", "n": "common.2", "N": "steel.2"},
    "record": {"a": "gold.5", "A": "gold.4", "B": "gold.3", "b": "gold.2", "n": "gold.4", "N": "gold.2"},
}

# ====================================================================================== codex: choice record
# A sealed sheet with a forked path inked on it: the branch that was taken is solid gold, the other a faded pencil
# line. Marks the codex pages that only open for one answer of a quest choice (content/codex/lore_choices.yml).
CHOICE_NOTE = [
    "................",
    "................",
    "..LLLLLLLLLLL...",
    "..LMMMMMMMMMS...",
    "..LMGgMMMqqMS...",
    "..LMggMMMqqMS...",
    "..LMMMgMqMMMS...",
    "..LMMMMgMMMMS...",
    "..LMMMMgMMMMS...",
    "..LMMMMgMMMMS...",
    "..LMMMMgMMrrS...",
    "..LMMMMMMrRhr...",
    "..SSSSSSSrRRr...",
    "..........rr....",
    "................",
    "................",
]
CHOICE_NOTE_KEYS = {"L": "parch.5", "M": "parch.4", "S": "parch.2", "g": "gold.2", "G": "gold.3", "q": "parch.2",
                    "r": "hp.1", "R": "hp.2", "h": "hp.3"}


# ====================================================================================== variants
CORNERS = [(12, 0), (0, 0), (12, 12), (0, 12)]
SPARKLE = [".Z.", "ZzZ", ".Z."]


def lifted(keys):
    """Every ramp ref one tone brighter (selected state)."""
    from rpack.palette import Palette
    pal = Palette(str(PALETTE))
    out = {}
    for k, v in keys.items():
        if k == "o" or "." not in v or "@" in v:
            out[k] = v
            continue
        ramp, idx = v.rsplit(".", 1)
        try:
            n = int(idx)
            pal.rgba(f"{ramp}.{n + 1}")
            out[k] = f"{ramp}.{n + 1}"
        except Exception:
            out[k] = v
    return out


def selected(rows, keys):
    """Lifted tones plus a gold sparkle in the emptiest 4x4 corner."""
    best = None
    for cx, cy in CORNERS:
        filled = sum(rows[y][x] != "." for y in range(cy, cy + 4) for x in range(cx, cx + 4))
        if best is None or filled < best[0]:
            best = (filled, cx, cy)
    _, cx, cy = best
    out = [list(r) for r in rows]
    for dy, line in enumerate(SPARKLE):
        for dx, ch in enumerate(line):
            if ch != ".":
                out[cy + dy][cx + dx] = ch
    k = lifted(keys)
    k.update({"Z": "gold.4", "z": "holy.2"})
    return ["".join(r) for r in out], k


# ====================================================================================== assemble
def icons():
    out = []

    def add(mid, rows, keys, note, noline="", model=None, type="generated"):
        out.append(AIcon(mid, check(rows, mid), keys, note, noline, type, model))

    def add_tab(name, rows, keys, note, noline=""):
        add(f"gui/tab_{name}", rows, keys, note, noline, f"gui/activity/tab_{name}")
        r2, k2 = selected(rows, keys)
        add(f"gui/tab_{name}_on", r2, k2, note + " Selected: lifted tones and a gold sparkle.", noline + "Zz",
            f"gui/activity/tab_{name}_on")

    add_tab("commissions", BOARD, BOARD_KEYS, "Commissions tab: a cork board on legs with two pinned notices.")
    add_tab("fishing", ROD, ROD_KEYS, "Fishing tab: a wooden rod with a bronze reel, line, float and hook.", "lj")
    add_tab("races", FLAG, FLAG_KEYS, "Races tab: a chequered finish flag on a wooden pole.")
    add_tab("arena", SHIELD_SWORDS, SHIELD_SWORDS_KEYS,
            "Arena tab: a blue heater shield with a gold boss over two crossed swords.")
    add_tab("explore", COMPASS, COMPASS_KEYS, "Explore tab: a bronze compass, red needle pointing north-east.")

    for kind, stamp, skeys, what in (("craft", STAMP_CRAFT, STAMP_CRAFT_KEYS, "a hammer over an anvil"),
                                     ("gather", STAMP_GATHER, STAMP_GATHER_KEYS, "a sprout on a soil mound"),
                                     ("fish", STAMP_FISH, STAMP_FISH_KEYS, "a blue fish")):
        r, k = notice(stamp, skeys)
        add(f"gui/commission_{kind}", r, k, f"Daily {kind} commission: a pinned notice stamped with {what}.",
            model=f"gui/activity/commission_{kind}")
        r, k = notice(stamp, skeys, weekly=True)
        add(f"gui/commission_{kind}_weekly", r, k,
            f"Weekly {kind} commission: gold-banded notice with a violet wax seal, stamped with {what}.",
            model=f"gui/activity/commission_{kind}_weekly")
    r, k = notice(STAMP_TICK, STAMP_TICK_KEYS)
    add("gui/commission_done", r, k, "Commission handed in: the notice with a green tick.",
        model="gui/activity/commission_done")
    add("gui/commission_header", check(overlay(SCROLL, SUN, 6, 9), "h"), dict(SCROLL_KEYS, **SUN_KEYS),
        "Daily commissions header: an open scroll with a small printed sun.", model="gui/activity/commission_header")
    add("gui/commission_header_weekly", check(overlay(SCROLL, RIBBON_SEAL, 8, 8), "hw"),
        dict(SCROLL_KEYS, **RIBBON_SEAL_KEYS), "Weekly commissions header: the scroll with a violet seal and ribbon.",
        model="gui/activity/commission_header_weekly")
    add("gui/commission_clock", HOURGLASS, HOURGLASS_KEYS, "Reset timer: a wooden hourglass, sand running.",
        model="gui/activity/commission_clock")
    add("gui/ledger", LEDGER, LEDGER_KEYS, "Activity ledger: an open book with ruled pages and a red ribbon.",
        model="gui/activity/ledger")

    add("gui/tournament", ROSETTE, ROSETTE_KEYS, "Fishing tournament: a blue prize rosette with a fish on it.",
        model="gui/activity/tournament")
    add("gui/tournament_live", check(overlay(ROSETTE, SPLASH, 10, 12), "tl"), dict(ROSETTE_LIVE_KEYS, **SPLASH_KEYS),
        "Tournament running now: the rosette in red and gold, a float dipping in a splash.",
        model="gui/activity/tournament_live", noline="c")
    add("gui/fish_unknown", check(overlay(FISH_UNKNOWN, QUESTION, 6, 3), "fu"), FISH_UNKNOWN_KEYS,
        "Fish not caught yet: a stone fish silhouette with a question mark.", model="gui/activity/fish_unknown")
    for tier, what in (("big", "bronze rim: a big one (top 20 %)"), ("trophy", "silver rim: 월척 (top 5 %)"),
                       ("record", "gold rim and a sparkle: record class (top 1 %)")):
        rows = overlay(PLAQUE_FISH_BOARD, MOUNTED_FISH, 3, 4)
        keys = dict(MOUNTED_FISH_KEYS, **PLAQUE_METAL[tier])
        noline = ""
        if tier == "record":
            rows = overlay(rows, SPARKLE, 12, 0)
            keys.update({"Z": "gold.4", "z": "holy.2"})
            noline = "Zz"
        add(f"gui/fish_plaque_{tier}", check(rows, tier), keys, f"Fish trophy plaque, {what}.", noline,
            model=f"gui/activity/fish_plaque_{tier}")

    for metal, mk in MEDAL_METAL.items():
        add(f"gui/medal_{metal}", MEDAL, dict(MEDAL_RIBBON, **mk),
            f"Race {metal} medal: a {metal} star medal on a red and blue ribbon.", model=f"gui/activity/medal_{metal}")
    add("gui/race_foot", WING_BOOT, WING_BOOT_KEYS, "Race on foot: a leather boot with a white wing.",
        model="gui/activity/race_foot")
    add("gui/race_mount", HORSE, HORSE_KEYS, "Mounted race: a horse head in profile, dark mane.",
        model="gui/activity/race_mount")
    add("gui/race_any", STOPWATCH, STOPWATCH_KEYS, "Open race (any way you like): a steel stopwatch.",
        model="gui/activity/race_any")

    for mode, rows, keys, note in (("1v1", SWORDS, SWORDS_KEYS, "1v1 duel: two crossed swords, gold guards."),
                                   ("2v2", TWO_SHIELDS, TWO_SHIELDS_KEYS,
                                    "2v2 team match: a blue and a red shield side by side.")):
        add(f"gui/arena_{mode}", rows, keys, note, model=f"gui/activity/arena_{mode}")
        r2, k2 = selected(rows, keys)
        add(f"gui/arena_{mode}_on", r2, k2, note + " Queued: lifted tones and a gold sparkle.", "Zz",
            f"gui/activity/arena_{mode}_on")
    add("gui/arena_rules", RULE_BOOK, RULE_BOOK_KEYS, "Arena rules: a red-bound book with a sword on the cover.",
        model="gui/activity/arena_rules")
    add("gui/arena_board", PLAQUE, PLAQUE_KEYS,
        "Arena ladder: a wooden plaque under a gold crest with gold, silver and bronze rows.",
        model="gui/activity/arena_board")
    add("gui/arena_forfeit", WHITE_FLAG, WHITE_FLAG_KEYS, "Forfeit: a white flag on a stick.",
        model="gui/activity/arena_forfeit")
    for n, (shield, chev, count, crown) in enumerate(RANKS):
        rows = list(BADGE)
        for i in range(count):
            rows = overlay(rows, CHEVRON, 4, 2 + i * 3 + (1 if count == 1 else 0) + (1 if crown else 0))
        if crown:
            rows = overlay(rows, CROWN, 5, 0)
            rows[0] = rows[0]
        k = dict(shield, **chev)
        if crown:
            k.update(CROWN_KEYS)
        add(f"gui/rank_{n}", rows, k, f"Arena rank {n}: shield badge with {count} chevron(s)"
            + (" and a crown." if crown else "."), model=f"gui/activity/rank_{n}")

    add("gui/explore_pois", PIN_MAP, PIN_MAP_KEYS, "Places found: a red map pin over a patch of grass.",
        model="gui/activity/explore_pois")
    add("gui/explore_zones", FOLDED_MAP, FOLDED_MAP_KEYS,
        "Regions walked: a folded map with a dashed red route ending in an X.", model="gui/activity/explore_zones")
    add("gui/explore_lore", QUILL_SCROLL, QUILL_SCROLL_KEYS, "Codex pages: a written sheet with a white quill.",
        model="gui/activity/explore_lore")
    r, k = notice(STAMP_TICK, STAMP_TICK_KEYS)
    k = dict(FOLDED_MAP_KEYS)
    k.update(STAMP_TICK_KEYS)
    add("gui/explore_done", check(overlay(FOLDED_MAP, STAMP_TICK, 4, 5), "ed"), k,
        "Exploration milestone claimed: the folded map with a green tick.", model="gui/activity/explore_done")
    add("gui/explore_bonus", STAR_ROSE, STAR_ROSE_KEYS, "Exploration total: a gold compass star.", "s",
        model="gui/activity/explore_bonus")

    for size, rows, what in (("small", SEAL_SMALL, "one seal"), ("medium", SEAL_MEDIUM, "two seals overlapping"),
                             ("large", SEAL_LARGE, "three seals stacked")):
        add(f"currency/artisan_seal_{size}", rows, SEAL_KEYS,
            f"Artisan seals ({size} pile): {what}, violet wax pressed with a gold anvil.",
            model=f"currency/artisan_seal_{size}")
    add("gui/codex_lore_choice", CHOICE_NOTE, CHOICE_NOTE_KEYS,
        "Codex page left by one quest answer: a sheet with a forked path (taken branch gold, the other faded pencil) "
        "and a red wax seal.", model="gui/codex/lore_choice")
    add("festival_fishing_rod", FESTIVAL_ROD, FESTIVAL_ROD_KEYS,
        "Festival rod: a gilded rod with a blue cloth grip and a red prize ribbon tied under the reel.", "lj",
        model="activity/festival_fishing_rod", type="handheld_rod")
    return out


def write(ics):
    import shutil
    if SPRITES.exists():
        shutil.rmtree(SPRITES)
    for ic in ics:
        p = SPRITES / f"{ic.id}.yml"
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(ic.yaml().replace("tools/pack/art/misc_items.py", "tools/pack/art/activity_icons.py"),
                     encoding="utf-8")
    g = ["# icon.currency.artisan_seal - violet wax seal pressed with a gold anvil (artisan seals, activity module).",
         "# 8x8 inline icon (ascent 7, like the other currencies). Generated by tools/pack/art/activity_icons.py.",
         "keys:"]
    used = {c for r in SEAL_GLYPH for c in r if c != "."}
    for k in sorted(used):
        g.append(f'  "{k}": {SEAL_GLYPH_KEYS[k]}')
    g.append("pixels: |")
    g += ["  " + r for r in SEAL_GLYPH]
    GLYPH_SPRITE.write_text("\n".join(g) + "\n", encoding="utf-8")
    lines = [
        "# Activity icons (docs/modules/diversity_activities.md §12). Sprites: resourcepack/sprites/item/activity/",
        "# (authored with tools/pack/art/activity_icons.py; do not edit by hand). 3D displays: activity_models.yml.",
        "defaults: {type: generated}",
        "items:",
    ]
    for ic in ics:
        extra = f", type: {ic.type}" if ic.type != "generated" else ""
        lines.append(f"  {ic.model}: {{texture: {{sprite: {ic.sprite}}}{extra}}}")
    ITEMS.write_text("\n".join(lines) + "\n", encoding="utf-8")


def preview(ics, pal):
    from PIL import Image, ImageDraw
    k = 5
    cols = 10
    cell = 16 * k + 14
    rows = (len(ics) + cols - 1) // cols
    sheet = Image.new("RGBA", (cols * cell + 12, rows * (cell + 12) + 12), (36, 32, 30, 255))
    dr = ImageDraw.Draw(sheet)
    for i, ic in enumerate(ics):
        x = 12 + (i % cols) * cell
        y = 12 + (i // cols) * (cell + 12)
        dr.rectangle([x - 2, y - 2, x + 16 * k + 1, y + 16 * k + 1], fill=(52, 46, 42, 255))
        im = render(ic, pal).resize((16 * k, 16 * k), Image.NEAREST)
        sheet.alpha_composite(im, (x, y))
        dr.text((x, y + 16 * k + 2), ic.id.split("/")[-1][:17], fill=(200, 190, 170, 255))
    PREVIEW.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW / "icons.png")
    return sheet


def main():
    from rpack.palette import Palette
    pal = Palette(str(PALETTE))
    ics = icons()
    for ic in ics:
        ic.pixels()
    write(ics)
    preview(ics, pal)
    print(f"wrote {len(ics)} icons")


if __name__ == "__main__":
    main()
