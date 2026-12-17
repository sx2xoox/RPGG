"""Potions: consumable/health_potion_1..8 and consumable/mana_potion_1..8 (content/items/potions.yml).

One bottle per tier, shared by both lines; only the liquid changes (hp ramp = health, mp ramp = mana), as
docs/modules/item.md §8.3 asks. Each tier is a new silhouette and gains decoration so the tier reads at 1x:
  1 corked vial  2 small round flask  3 large round flask, twine-tied cork  4 conical flask, leather neck wrap,
  wax-sealed cork  5 square-shouldered bottle, bronze cap + band  6 tall faceted bottle, steel cap and base
  7 large round flask in a gold filigree cage  8 gold-rimmed resonance crystal bottle with a crystal stopper.
Glass above the liquid is a translucent frost tint (alpha) with a white glint column on the lit left side.
"""
from __future__ import annotations

LIQUID = {"health": {"a": "hp.3", "b": "hp.2", "c": "hp.1", "d": "hp.0"},
          "mana": {"a": "mp.3", "b": "mp.2", "c": "mp.1", "d": "mp.0"}}
GLASS = {"g": "physical.2", "e": "frost.1@110", "f": "frost.0@150", "w": "physical.2",
         "k": "wood.3", "m": "wood.2", "n": "wood.1"}

TIERS = {
    1: ([
        "................",
        "................",
        "................",
        "......kmmn......",
        "......kmnn......",
        "......geef......",
        "......geef......",
        "......gaab......",
        "......wabc......",
        "......abbc......",
        "......abcc......",
        "......abcd......",
        "......bbcd......",
        ".......cd.......",
        "................",
        "................",
    ], {}, "corked glass vial"),
    2: ([
        "................",
        "................",
        ".......km.......",
        "......kmmn......",
        "......kmnn......",
        ".......ef.......",
        ".......ef.......",
        ".....geeeff.....",
        "....gaaabbcc....",
        "....wabbbbcd....",
        "....abbbbccd....",
        "....abbbcccd....",
        ".....bccccd.....",
        "......cddd......",
        "................",
        "................",
    ], {}, "small round flask, cork stopper"),
    3: ([
        "................",
        "......kmmn......",
        "......kmnn......",
        ".....ttttuu.....",
        ".......ef.......",
        "......geff......",
        ".....geeeff.....",
        "....geeeeeff....",
        "...gaaaabbbcc...",
        "...wabbbbbbcd...",
        "...abbbbbbccd...",
        "...abbbbbcccd...",
        "...abbbbcccdd...",
        "....bbcccccd....",
        ".....cccddd.....",
        "................",
    ], {"t": "parch.3", "u": "parch.2"}, "large round flask, cork tied down with twine"),
    4: ([
        "................",
        "......kmmn......",
        "......xxyy......",
        "......llll......",
        "......llll......",
        ".......ef.......",
        "......geef......",
        "......geef......",
        ".....geeeff.....",
        ".....aaabbc.....",
        "....wabbbccd....",
        "....abbbbccd....",
        "...abbbbbcccd...",
        "...abbbbcccdd...",
        "...bbcccccddd...",
        "................",
    ], {"l": "leather.2", "x": "cloth.3", "y": "cloth.2"}, "conical flask, leather neck wrap, wax-sealed cork"),
    5: ([
        "................",
        "......1223......",
        "......1233......",
        ".......ef.......",
        ".......ef.......",
        "....geeeeeff....",
        "...geeeeeeeff...",
        "...gaaaabbbcc...",
        "...1122223333...",
        "...wabbbbbbcd...",
        "...abbbbbbccd...",
        "...abbbbbcccd...",
        "...abbbbcccdd...",
        "...bbbcccccdd...",
        "....1122333.....",
        "................",
    ], {"1": "bronze.3", "2": "bronze.2", "3": "bronze.1"}, "square-shouldered bottle, bronze cap, band and foot"),
    6: ([
        "......1223......",
        "......1233......",
        ".....112233.....",
        ".......ef.......",
        "......geef......",
        ".....geeeef.....",
        "....geeeeeef....",
        "....gaaabbcc....",
        "....wabbabcd....",
        "....abbbabcd....",
        "....abbbabcd....",
        "....abbbaccd....",
        "....abbbcccd....",
        "....bbccccdd....",
        ".....112233.....",
        "................",
    ], {"1": "steel.3", "2": "steel.2", "3": "steel.1"}, "tall faceted bottle (lit facet edge), steel cap, collar and base"),
    7: ([
        "......1223......",
        "......2334......",
        ".....122334.....",
        ".......ef.......",
        ".....1geef4.....",
        "....1eee2eff....",
        "...1geee2eeff4..",
        "...2aaaa2bbbc3..",
        "..12abbb2bbbcd4.",
        "..2wbbbb2bbccd3.",
        "..122222222223..",
        "..2abbbb2bcccd3.",
        "...2bbbb2cccd3..",
        "...12bcc2cdd34..",
        ".....122334.....",
        "................",
    ], {"1": "gold.5", "2": "gold.4", "3": "gold.3", "4": "gold.2"}, "large round flask in a gold filigree cage, gold stopper"),
    8: ([
        ".......rs.......",
        "......rrst......",
        "......rstt......",
        ".....122334.....",
        ".......ef.......",
        "......2eef3.....",
        ".....2geeef3....",
        "....2gaaabbc3...",
        "...2waabbbbcc3..",
        "..12abbbbbbccd4.",
        "...2abbbbbccd3..",
        "....2bbbbccd3...",
        ".....2bcccd3....",
        "......2ccd3.....",
        ".......234......",
        "................",
    ], {"1": "gold.5", "2": "gold.4", "3": "gold.3", "4": "gold.2", "r": "cyan.5", "s": "cyan.4", "t": "cyan.3"},
        "gold-rimmed lozenge bottle of resonance glass, cut resonance-crystal stopper"),
}


def icons(Icon):
    out = []
    for kind in ("health", "mana"):
        for t in range(1, 9):
            rows, extra, desc = TIERS[t]
            k = dict(GLASS)
            k.update(LIQUID[kind])
            k.update(extra)
            liquid = "red life" if kind == "health" else "blue resonance"
            out.append(Icon(f"consumable/{kind}_potion_{t}", rows, k, f"Tier {t} {kind} potion: {desc}, {liquid} draught."))
    return out
