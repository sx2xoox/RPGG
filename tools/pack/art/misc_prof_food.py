"""Profession goods: cooked dishes and the five tonic lines (docs/modules/profession.md §11.3).

Dishes are seen from 45 degrees above, on one of four vessels so the menu reads at 1x:
  plate (white glazed oval), clay pot (dark ttukbaegi - stews and broths), hotpot (wide bronze pan with two
  handles - jeongol), tray / skewer / board (grills). The food on top carries the recipe's fish and garnish.
Tonics share one bottle per stage (colour = kind, bottle = stage, as the spec asks):
  1 small apothecary vial half full  2 square-shouldered bottle, full  3 the same bottle with darker draught
  and a red wax seal dripping over the cork  4 an old earthenware crock with a cloth stopper tied with twine,
  the draught showing as a glaze band and a drip at the lip.
Kinds: ox dark brown, swallow teal, owl violet (rarity epic ramp - vio stays reserved for dissonance),
crane silver-white, bear red-brown.
"""
from __future__ import annotations

from misc_prof_metals import ov

STEAM = {"v": "common.3@120", "u": "common.3@80"}
PLATE = {"P": "common.3", "p": "common.2", "q": "common.1", **STEAM}
CLAY = {"r": "leather.2", "R": "leather.1", "K": "leather.1", "k": "leather.0", "h": "leather.3"}

PLATE_ROWS = [
    "", "", "", "", "", "", "", "",
    "...pppppppppp...",
    ".pPPPPPPPPPPPPp.",
    ".pPPPPPPPPPPPPp.",
    ".qpPPPPPPPPPPpq.",
    "..qqpppppppqq...",
    "....qqqqqqqq....",
]
POT_ROWS = [
    "", "", "", "", "",
    "...hhhhhhhhhh...",
    "..hSSSSSSSSSSr..",
    "..rSSSSSSSSSSR..",
    "..RrrrrrrrrrrR..",
    ".kKKKKKKKKKKKKk.",
    ".kKKKKKKKKKKKKk.",
    ".kKKKKKKKKKKKKk.",
    "..kKKKKKKKKKKk..",
    "...kkkkkkkkkk...",
]
HOTPOT_ROWS = [
    "", "", "", "", "",
    "...gggggggggg...",
    ".ggSSSSSSSSSSgg.",
    "hgSSSSSSSSSSSSgh",
    "hgSSSSSSSSSSSSgh",
    ".GggggggggggggG.",
    "..GGGGGGGGGGGG..",
    "...GGGGGGGGGG...",
]
HOTPOT = {"g": "bronze.3", "G": "bronze.1", "h": "bronze.2"}


def blank():
    return ["................"] * 16


def dishes(Icon):
    out = []

    def add(mid, base, food, keys, note, **kw):
        out.append(Icon(mid, ov(blank(), base, food), keys, note, noline="vu", **kw))

    add("material/grilled_mackerel", PLATE_ROWS, [
        "", "", "", "", "",
        "..........ss....",
        ".........s.s....",
        "..ff.BkBBkBBB...",
        "..fffbbbbbbbbie.",
        "..ffLLLLLLLLLL..",
        "..f..LLLLLLLL...",
    ], dict(PLATE, B="mp.1", b="legendary.1", k="ink.2", L="legendary.2", f="mp.1", i="common.3", e="ink.0",
            s="xp.2"),
        "Grilled mackerel: a golden-crisped mackerel with charred grill bars on a white oval plate, a\n"
        "song-grass sprig at its head.")

    add("material/steamed_crucian", PLATE_ROWS, [
        "....v.....v.....",
        ".....v.....v....",
        ".....v.....v....",
        "....u.....u.....",
        "................",
        "......BBBBB.....",
        "..f.BbbbbbbbB...",
        "..ffbbbbbbbgie..",
        "..ffLLLLLLLgLm..",
        "...ssLLLLLLLss..",
        "....sssssssss...",
    ], dict(PLATE, B="rust.1", b="rust.2", L="bronze.3", f="rust.1", g="rust.1", i="common.3", e="ink.0",
            m="ink.0", s="rust.1"),
        "Steamed crucian carp: a whole crucian in a red-brown sauce on a white plate, steam curling up.")

    add("material/catfish_stew", POT_ROWS, [
        "....v.....v.....",
        ".....v.....v....",
        ".....v.....v....",
        "....u.....u.....",
        "",
        "",
        "....Ss..ggS.....",
        "...ff.SSwwSS.g..",
    ], dict(CLAY, **STEAM, S="fire.0", s="fire.1", f="ash.3", g="xp.2", w="parch.4"),
        "Spicy catfish stew: a dark earthen pot of red, bubbling broth with a pale fish chunk and green\n"
        "onion, steam rising.")

    add("material/mandarin_fish_steam", PLATE_ROWS, [
        "", "", "", "", "",
        "................",
        "....mm.....mm...",
        "...mnnBBBBBnn...",
        "..ffbkbbkbbbie..",
        "..ffLLkLLLLLLm..",
        "...mmLLLLLLmm...",
        "...nn......nn...",
    ], dict(PLATE, B="wood.1", b="lightning.0", k="wood.0", L="gold.3", f="wood.1", i="common.3", e="ink.0",
            m="parch.3", n="bronze.1"),
        "Mandarin fish steamed with mushrooms: the spotted fish laid on a white plate, ringed by small\n"
        "parasol mushroom caps.")

    k = {"1": "wood.3", "2": "wood.2", "a": "legendary.2", "b": "legendary.1", "c": "rust.1", "s": "mythic.3",
         "t": "mythic.2", "w": "parch.5"}
    out.append(Icon("material/carp_skewer", [
        "................",
        "..............1.",
        ".............12.",
        "..........tsa...",
        ".........sabbc..",
        "........tabbc...",
        "........bcc.....",
        "......tsa.......",
        ".....sabbc......",
        "....tabbc.......",
        "....bcc.........",
        "..12............",
        ".12.............",
        ".2..............",
        "................",
        "................",
    ], k, "Carp skewer: two golden grilled carp chunks threaded on a wooden skewer, glazed with pink sauce.",
        type="handheld"))

    add("material/fried_gudgeon", PLATE_ROWS, [
        "", "", "",
        "................",
        "......aab.......",
        "....aabbbcaab...",
        "...abbbcaabbbc..",
        "..aabbcaabbbcc..",
        "..abbcaabbbcbc..",
        "...bcaabbcbcc...",
        "....cbbcbbcc....",
    ], dict(PLATE, a="legendary.3", b="legendary.2", c="legendary.1"),
        "Fried gudgeon: a heap of crunchy golden battered gudgeon piled on a white plate.")

    k = {"a": "legendary.3", "b": "legendary.2", "c": "legendary.1", "f": "legendary.1", "e": "ink.0",
         "l": "xp.2", "m": "xp.1", "n": "xp.0"}
    out.append(Icon("material/fried_smelt", [
        "................",
        "................",
        "................",
        "............ff..",
        "........aabbf...",
        "...ff..aabbcff..",
        "..f.eaabbcc.....",
        "..ffaabbcc..ff..",
        ".....ebbcaabbf..",
        "...ff.aabbbcff..",
        "..f.eaabbcc.....",
        "..ffaabbcc......",
        "...lllllllllll..",
        "..lmmmmmmmmmmmn.",
        "...nnnnnnnnnnn..",
        "................",
    ], k, "Fried smelt: a bundle of little golden battered smelts laid head to tail on a green leaf, tails\n"
          "flicking out at the ends."))

    BOWL = {"P": "common.3", "p": "common.2", "q": "common.1", "c": "mp.1"}
    add("material/lenok_soup", [
        "", "", "", "",
        "................",
        "...pppppppppp...",
        "..pSSSSSSSSSSp..",
        "..pSSSSSSSSSSq..",
        "..qpppppppppqq..",
        ".cPPPPPPPPPPPPc.",
        ".PPPPPPPPPPPPPq.",
        "..PPPPPPPPPPPq..",
        "...PPPPPPPPPq...",
        "....qqqqqqqq....",
    ], [
        ".....v....v.....",
        "......v....v....",
        ".....u....u.....",
        "................",
        "................",
        "................",
        "....ff....g.....",
        "....fFF..g......",
    ], dict(BOWL, **STEAM, S="frost.1@200", f="cloth.3", F="parch.4", g="xp.2"),
        "Lenok clear soup: a white bowl with a blue rim stripe holding a clear broth, a pink-white fish\n"
        "piece and a green herb leaf.")

    k = {"1": "wood.3", "2": "wood.2", "3": "wood.1", "a": "rust.2", "b": "rust.1", "c": "rust.0", "h": "fire.2",
         "s": "xp.2"}
    out.append(Icon("material/glazed_eel", [
        "................",
        "................",
        "................",
        "................",
        "................",
        "...haah.haah....",
        "..aabbbaabbbc...",
        "..abhbcabhbcc.s.",
        "..bbbccbbbcc.ss.",
        "................",
        ".11111111111112.",
        ".12222222222223.",
        ".23333333333333.",
        "................",
        "................",
        "................",
    ], k, "Glazed eel: two glossy soy-glazed eel fillets (bright glaze highlights) on a long wooden board, a\n"
          "green garnish at the end."))

    add("material/snakehead_broth", POT_ROWS, [
        "....v.....v.....",
        ".....v.....v....",
        ".....v.....v....",
        "....u.....u.....",
        "",
        "",
        "....s....gg.....",
        "...sss..g.......",
    ], dict(CLAY, **STEAM, S="common.2", s="common.3", g="xp.2"),
        "Snakehead bone broth: a dark earthen pot brimming with milky-white broth, chopped green onion on\n"
        "top, steam rising.")

    k = {"1": "wood.3", "2": "wood.2", "a": "legendary.2", "b": "legendary.1", "c": "wood.1", "k": "ash.1",
         "e": "ink.0", "i": "common.3", "f": "wood.1", "h": "steel.2", "v": "ash.3@120", "u": "ash.3@80"}
    k = {"1": "wood.3", "a": "wood.3", "b": "wood.2", "c": "wood.1", "k": "wood.0", "f": "wood.1",
         "h": "steel.2", "t": "parch.3", "v": "ash.3@120", "u": "ash.3@80", "p": "cloth.3"}
    out.append(Icon("material/smoked_cavefish", [
        ".......t........",
        ".......t...v....",
        "......hh....v...",
        "......h.....v...",
        ".....ff.ff.u....",
        "......fbf.......",
        "......abc.......",
        ".....aabbc......",
        ".....akkkc......",
        "....faabbcf.....",
        ".....akkkc......",
        ".....aabbc......",
        ".....akkkc......",
        "......abc.......",
        "......pbp.......",
        "................",
    ], k,
        "Smoked cavefish: an eyeless cavefish hung head-up from a hook, smoked golden-brown with dark bands\n"
        "where the smoke settled, a last wisp curling off it.", noline="vu"))

    add("material/lamprey_hotpot", HOTPOT_ROWS, [
        "....v.....v.....",
        ".....v.....v....",
        "....u.....u.....",
        "",
        "",
        "",
        "....cc..mmmm....",
        "...cddc.....cc..",
        "....ab.....cddc.",
    ], dict(HOTPOT, **STEAM, S="rust.1", c="cyan.3", d="cyan.2", m="steel.2", a="steel.1", b="steel.1"),
        "Lamprey and mushroom hotpot: a wide bronze pan with two handles, dark broth, lamprey slices and\n"
        "glowing cyan lantern-mushroom caps floating on top.")

    k = {"1": "wood.3", "2": "wood.2", "3": "wood.1", "B": "xp.0", "b": "legendary.1", "L": "legendary.2",
         "k": "ink.2", "r": "hp.2", "f": "xp.0", "e": "ink.0", "i": "common.3", "l": "frost.2"}
    out.append(Icon("material/grilled_trout", [
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "......BBBBBB....",
        ".ff.BkbbkbbkBB..",
        "..ffbbrbbbrbbie.",
        ".ff.LLkLLLkLLL..",
        ".....LLLLLLL..l.",
        "..1111111111111.",
        "..2222222222222.",
        "..3333333333333.",
        "................",
        "................",
    ][:11] + ["..111111111111..", "..222222222222..", "..333333333333..", "................", "................"],
        k, "Grilled trout: a whole trout grilled with charred bars across its golden-olive skin, red spots still\n"
           "showing, on a plank with a lemon-pale wedge."))

    add("material/braised_masu", PLATE_ROWS, [
        "", "", "", "", "",
        "................",
        "......BBBBBB....",
        "..ff.BbbbbbbbB..",
        "..fffbmbbmbbie..",
        "..ffssLLLLLLLss.",
        "...sssssssssss..",
    ], dict(PLATE, B="wood.0", b="wood.1", m="wood.0", L="wood.2", f="wood.0", i="wood.3", e="ink.0",
            s="leather.1"),
        "Braised masu salmon: a masu glossy with dark soy braise lying in its own sauce on a white plate.")

    add("material/golden_carp_sashimi", PLATE_ROWS, [
        "", "", "", "", "",
        "................",
        "................",
        "...aab.aab.aab..",
        "..aabbaabbaabb..",
        "..ggbbggbbggh.s.",
        "...gg..gg..gg.s.",
    ], dict(PLATE, a="mythic.3", b="parch.5", g="gold.4", h="gold.5", s="xp.2"),
        "Golden carp sashimi: three fanned slices of pink-white raw fish, each edged with shining golden\n"
        "skin, on a white plate with a green leaf.")

    add("material/ginseng_carp_steam", PLATE_ROWS, [
        "", "",
        "..........r.....",
        ".........rq.....",
        ".........s......",
        "......BBnnBB....",
        "..f.BbnnnnbbB...",
        "..ffbbbnbnbgie..",
        "..ffLLLLLLLgLm..",
        "..f.LLLLLLLLL...",
        "",
    ], dict(PLATE, B="bronze.1", b="bronze.2", L="bronze.3", f="bronze.1", g="bronze.1", i="common.3",
            e="ink.0", m="ink.0", n="parch.4", r="hp.2", q="hp.3", s="xp.1"),
        "Ginseng-steamed carp: a whole carp on a white plate with a forked wild-ginseng root laid on its back,\n"
        "red berries on the ginseng stalk.")

    k = {"1": "wood.3", "2": "wood.2", "3": "wood.1", "4": "wood.0", "a": "mp.1", "b": "legendary.1",
         "c": "steel.2", "d": "steel.3", "r": "hp.1", "s": "hp.2", "e": "ink.0", "g": "xp.2"}
    out.append(Icon("material/harbor_grill_platter", [
        "................",
        "................",
        "................",
        "................",
        "...aaaaab.......",
        "..aabbbbbe......",
        "...........g....",
        "..ccccccdd.gg...",
        ".cccddddde......",
        "....rrrrrs......",
        "...rrssssse.....",
        ".11111111111111.",
        ".12222222222223.",
        ".33333333333334.",
        "..44........44..",
        "................",
    ], k, "Harbour grill platter: three grilled fish - blue mackerel, silver horse mackerel, red sea bream -\n"
          "stacked on a wooden tray with a herb garnish."))

    add("material/mushroom_hotpot", HOTPOT_ROWS, [
        "....v......v....",
        ".....u......u...",
        "...112..u..12...",
        "..11222...1222..",
        "..4s34.112.4s34.",
        "....s.11222..s..",
        "..12..44s34.12..",
        ".1222..s...1222.",
        ".4334......4334.",
    ], dict(HOTPOT, S="wood.1", **{"1": "parch.4", "2": "parch.3", "3": "bronze.2", "4": "bronze.1",
                                     "s": "parch.4"}, **STEAM),
        "Parasol mushroom hotpot: a wide bronze pan overflowing with parasol-mushroom caps on stems, steam\n"
        "rising.")
    return out


TONIC_KINDS = {
    "ox": ({"a": "wood.2", "b": "wood.1", "c": "wood.0", "d": "ink.2"}, "dark brown ox"),
    "swallow": ({"a": "set.3", "b": "set.2", "c": "set.1", "d": "set.0"}, "teal swallow"),
    "owl": ({"a": "epic.3", "b": "epic.2", "c": "epic.1", "d": "epic.0"}, "violet owl"),
    "crane": ({"a": "common.3", "b": "common.2", "c": "common.1", "d": "steel.1"}, "silver-white crane"),
    "bear": ({"a": "rust.3", "b": "rust.2", "c": "rust.1", "d": "rust.0"}, "red-brown bear"),
}
TONIC_GLASS = {"g": "physical.2", "e": "frost.1@110", "f": "frost.0@150", "k": "wood.3", "m": "wood.2",
               "n": "wood.1"}
TONIC_STAGES = {
    1: ([
        "................",
        "................",
        "................",
        "................",
        "................",
        "......kmn.......",
        "......kmn.......",
        ".....geeef......",
        "....geeeeff.....",
        "....geeeeff.....",
        "....wabbbcc.....",
        "....abbbbcd.....",
        "....abbbccd.....",
        ".....bcccd......",
        "................",
        "................",
    ], {"w": "physical.2"}, "a small apothecary vial, half full"),
    2: ([
        "................",
        "................",
        "......kmmn......",
        "......kmmn......",
        ".......ef.......",
        "....geeeeeff....",
        "...gaaabbbbcc...",
        "...wabbbbbbcd...",
        "...abbbbbbbcd...",
        "...abbbbbbccd...",
        "...abbbbbbccd...",
        "...abbbbbcccd...",
        "...bbbbbccccd...",
        "....cccccddd....",
        "................",
        "................",
    ], {"w": "physical.2"}, "a square-shouldered medicine bottle, full"),
    3: ([
        "................",
        "................",
        "......rrrq......",
        "......rmnq......",
        "......r.eq......",
        "....geeeeeff....",
        "...gbbbccccdd...",
        "...wbccccccdd...",
        "...bcccccccdd...",
        "...bcccccccdd...",
        "...bccccccddd...",
        "...bcccccdddd...",
        "...cccccdddddd..",
        "....dddddddd....",
        "................",
        "................",
    ][:12] + ["...ccccdddddd...", "....dddddddd....", "................", "................"],
        {"w": "physical.2", "r": "hp.2", "q": "hp.1"}, "the same bottle, a thicker, darker draught and red wax\n"
                                                       "sealed over the cork"),
    4: ([
        "................",
        "......ssss......",
        ".....sssttt.....",
        "....yyyyyyyy....",
        ".....tsttt......",
        "....1122223.....",
        "...112222233....",
        "...aabbbbbcc....",
        "..12abbbbcc33...",
        "..122a22223333..",
        "..1222222233 3..",
        "..122222223333..",
        "...2222223333...",
        "....33333344....",
        "................",
        "................",
    ][:10] + ["..122a22223333..", "..122222223333..", "...2222223333...", "....33333344....",
              "................", "................"],
        {"1": "ash.4", "2": "ash.3", "3": "ash.2", "4": "ash.1", "s": "parch.4", "t": "parch.3",
         "y": "wood.2"},
        "an old earthenware crock, cloth stopper tied with twine; the draught shows as a glaze band round the\n"
        "shoulder and a drip at the lip"),
}


def tonics(Icon):
    out = []
    for kind, (ramp, desc) in TONIC_KINDS.items():
        for st in range(1, 5):
            rows, extra, sdesc = TONIC_STAGES[st]
            k = dict(TONIC_GLASS)
            k.update(ramp)
            k.update(extra)
            out.append(Icon(f"material/{kind}_tonic_{st}", rows, k, f"Stage {st} {desc} tonic: {sdesc}."))
    return out


def icons(Icon):
    return dishes(Icon) + tonics(Icon)
