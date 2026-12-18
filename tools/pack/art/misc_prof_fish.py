"""Profession materials, part 3: fish, fishing junk and fishing rods (docs/modules/profession.md §11.3).

Every fish faces right in side profile (light from the top-left: lit back ridge, dark belly edge stays
shaded only by the outline). Three body skeletons so species read by silhouette first, pattern second:
  slender (mackerel, horse mackerel, pale chub, smelt, lenok, trout, masu salmon, sand gudgeon, cavefish)
  deep    (crucian carp, carp, golden carp, mandarin fish)
  long    (catfish, snakehead, eel, lamprey) - each drawn on its own.
The signature marks come from the spec: mackerel wavy back bars, horse-mackerel scute line, chub red belly
band, smelt see-through body with its spine showing, lenok red eye ring, trout red spots, masu parr marks,
gudgeon sand spots and low mouth, blind cavefish pink-white with no eye.
"""
from __future__ import annotations

from misc_prof_metals import ov

SLENDER = [
    "................",
    "................",
    "................",
    "................",
    "................",
    ".......dd.......",
    ".f...BBBBBBB....",
    ".ff.BbbbbbbbBB..",
    "..ffbbbbbbbgieb.",
    "..ffLLLLLLLgLLL.",
    ".ff.wwwwwwwgww..",
    ".f...wwwwwww....",
    ".......pp.......",
    "................",
    "................",
    "................",
]
DEEP = [
    "................",
    "................",
    "................",
    "......ddd.......",
    ".....dBBBBBB....",
    ".f..BBbbbbbbBB..",
    ".ff.Bbbbbbbgbbb.",
    ".fffbbbbbbgiebb.",
    ".fffLLLLLLgLLLm.",
    ".ff.LLLLLLLgLL..",
    ".f..wwwwwwwwww..",
    ".....wwwwwwww...",
    "......pp..pp....",
    "................",
    "................",
    "................",
]


def fish(Icon):
    out = []

    def add(mid, rows, keys, note, **kw):
        k = {"e": "ink.0", "i": "common.3", "m": "ink.0"}
        k.update(keys)
        out.append(Icon(mid, rows, k, note, **kw))

    SILVER = {"L": "steel.3", "w": "common.3", "g": "steel.2"}
    add("material/mackerel", ov(SLENDER, [
        "", "", "", "", "", "",
        ".......k..k.....",
        "......k..k..k...",
        ".......k..k.....",
    ]), dict(SILVER, B="rare.1", b="mp.2", k="mp.0", d="rare.1", f="rare.1", p="steel.2"),
        "Mackerel: a slim blue-green fish with dark wavy bars across its back and a bright silver belly.")

    add("material/horse_mackerel", ov(SLENDER, [
        "", "", "", "", "", "", "", "",
        "................",
        "..ffssssssslLLL.",
        "....rrrrrrr.....",
    ]), dict(SILVER, B="steel.1", b="steel.2", d="steel.1", f="steel.2", p="steel.2", s="steel.1",
             r="steel.3", l="steel.2"),
        "Horse mackerel: a silvery fish whose lateral line is armoured by a ridge of dark spiny scutes toward\n"
        "the tail, each with a lit lower edge.")

    add("material/pale_chub", ov(SLENDER, [
        "", "", "", "", "", "", "",
        "....bbbbbbbbbb..",
        "",
        "....LmmLmmLgLLL.",
        "....rrrrrrrgrr..",
    ]), dict(SILVER, B="set.0", b="set.1", m="set.2", d="set.1", f="mythic.2", p="mythic.2", r="mythic.2"),
        "Pale chub: a slender minnow with blue-green bars on its silver flank and a red band along its belly\n"
        "and fins.")

    add("material/smelt", [
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "..f...ddd.......",
        "..ff.aaaaaaaa...",
        "...fasssssssaee.",
        "..ff.aaaaaagaa..",
        "..f....pp.......",
        "................",
        "................",
        "................",
        "................",
    ], {"a": "frost.1@170", "s": "steel.2", "g": "steel.2", "d": "frost.1@200", "f": "frost.1@200",
        "p": "frost.1@200", "e": "ink.0"},
        "Smelt: a small see-through fish - the pale glassy body lets its dark spine show through; black eye.")

    add("material/lenok", ov(SLENDER, [
        "", "", "", "", "", "",
        "......k...k.....",
        ".....k..k...rr..",
        "...........grer.",
        "............r...",
    ]), dict(B="wood.1", b="bronze.2", L="bronze.3", w="parch.4", g="bronze.1", d="wood.1", f="bronze.1",
             p="bronze.2", k="wood.0", r="hp.2"),
        "Lenok: a golden-brown trout-like fish freckled with dark spots, a red flush around its eye.")

    add("material/trout", ov(SLENDER, [
        "", "", "", "", "", "",
        ".....k..k.k.....",
        "......r...k.....",
        "....k...r.......",
        ".....r.....r....",
    ]), dict(B="xp.0", b="xp.1", L="parch.4", w="common.3", g="xp.0", d="xp.0", f="xp.1", p="xp.1",
             k="xp.0", r="hp.2"),
        "Trout: an olive-backed fish with dark freckles above and bright red spots on its pale flank.")

    add("material/masu_salmon", ov(SLENDER, [
        "", "", "", "", "", "",
        "................",
        ".....m..m..m....",
        "....mm.mm.mm....",
        "....mm.mm.mm....",
    ]), dict(B="steel.0", b="steel.1", L="steel.3", w="common.3", g="steel.1", d="steel.0", f="steel.1",
             p="cloth.2", m="steel.1"),
        "Masu salmon: a dark-backed silver fish with a row of oval parr marks along its side.")

    add("material/sand_gudgeon", [
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "........dd......",
        ".f....BBBBBBB...",
        ".ff..BbkbbkbbB..",
        "..ffbbbbbkbbbeb.",
        "..ffLkLLLLLLgLLb",
        ".ff.wwwwwwwgwwm.",
        ".f....pp...pp...",
        "................",
        "................",
        "................",
    ][:10] + [
        "..ffLkLLLLLLgLL.",
        ".ff.wwwwwwwgwwm.",
        ".f....pp...pp...",
        "................",
        "................",
        "................",
    ], {"B": "parch.2", "b": "parch.3", "L": "parch.4", "w": "parch.5", "g": "parch.1", "k": "leather.1",
        "d": "parch.2", "f": "parch.2", "p": "parch.2", "m": "leather.1", "e": "ink.0"},
        "Sand gudgeon: a low, flat-bellied bottom fish the colour of river sand, dark spots on its back and a\n"
        "downturned mouth.")

    add("material/blind_cavefish", ov(SLENDER, [
        "", "", "", "", "", "", "", "",
        ".............b..",
    ]), {"B": "cloth.3", "b": "parch.5", "L": "common.3", "w": "common.3", "g": "cloth.3", "d": "cloth.3",
         "f": "cloth.3", "p": "cloth.3"},
        "Blind cavefish: a pink-white fish with no eye at all - smooth skin where the eye should be, pale\n"
        "pink fins.")

    # ---------------------------------------------------------------------------------------- deep bodied
    add("material/crucian_carp", ov(DEEP, [
        "", "", "", "",
        "",
        "......hhh.......",
        ".....h..........",
    ]), {"h": "bronze.3", "B": "bronze.1", "b": "bronze.2", "L": "bronze.3", "w": "parch.4", "g": "bronze.1", "d": "wood.1",
         "f": "wood.1", "p": "wood.2", "s": "bronze.1"},
        "Crucian carp: a round, flat, tan-gold fish with faint scale rows.")

    add("material/carp", ov(DEEP, [
        "", "", "", "",
        "................",
        "................",
        "......s..s......",
        ".....s..s.......",
        "......s..s......",
        ".....s..s.......",
        "",
        "",
        "",
    ]), {"B": "wood.1", "b": "bronze.2", "L": "bronze.3", "w": "gold.4", "g": "bronze.1", "d": "wood.1",
         "f": "wood.2", "p": "wood.2", "s": "bronze.1", "m": "bronze.1"},
        "Carp: a heavy golden-brown fish clad in large scales (one dark arc each, in offset rows), a barbel\n"
        "at its lip.")

    add("material/golden_carp", ov(DEEP, [
        "", "", "",
        "................",
        "......hhhhh.....",
        ".....h..........",
        "....h...........",
        "......s..s......",
        ".....s..s.......",
        "",
        "",
        "",
    ]), {"B": "gold.2", "b": "gold.4", "L": "gold.4", "w": "gold.5", "g": "gold.2", "d": "gold.2", "f": "gold.2",
         "p": "gold.2", "s": "gold.3", "h": "holy.2", "m": "ink.0"},
        "Golden carp: a carp of shining gold - bright highlight along the back and fin, warm scale arcs, no\n"
        "enchantment glint needed.")

    add("material/mandarin_fish", ov(DEEP, [
        "",
        "................",
        ".....d.d.d......",
        ".....ddddd......",
        "................",
        "......kk..k.....",
        ".....kk..k......",
        "........k.......",
        "......k..kk.....",
        ".....kk.k.......",
        ".......k..k.....",
    ]), {"B": "wood.1", "b": "lightning.0", "L": "gold.3", "w": "parch.4", "g": "wood.1", "d": "wood.1",
         "f": "wood.2", "p": "wood.2", "k": "wood.0"},
        "Mandarin fish: a deep-bodied yellow-olive fish with leopard blotches, a spiny dorsal fin and a big\n"
        "mouth.")

    # ---------------------------------------------------------------------------------------- long bodied
    add("material/catfish", [
        "................",
        "................",
        "................",
        "................",
        "................",
        "........d.......",
        ".f.....ddBBBB...",
        ".ff..BBBbbbbbBB.",
        "..ffBbbbbbbbbieb",
        "..ffLLLLLLLLLLLL",
        ".ff.wwwwwwwwwwmm",
        ".f..pppppp..mm..",
        "...........m....",
        "................",
        "................",
        "................",
    ][:8] + [
        "..ffBbbbbbbbbie.",
        "..ffLLLLLLLLLLL.",
        ".ff.wwwwwwwwwwm.",
        ".f..pppppp..mm..",
        "..........m.....",
        "................",
        "................",
        "................",
    ], {"B": "ash.0", "b": "ash.1", "L": "ash.2", "w": "ash.3", "d": "ash.1", "f": "ash.1", "p": "ash.1",
        "m": "parch.3", "e": "ink.0", "i": "parch.3"},
        "Catfish: a long, scaleless near-black fish with a broad flat head, a long anal fin and pale whiskers\n"
        "trailing from its mouth.")

    add("material/snakehead", [
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        ".....dddddddd...",
        ".ff..BBBBBBBBB..",
        ".fffBbkkbbkkbie.",
        ".fffbLkkLLkkLLm.",
        ".ff..wwwwwwwww..",
        "......ppppppp...",
        "................",
        "................",
        "................",
        "................",
    ], {"B": "ash.2", "b": "ash.3", "L": "parch.2", "w": "parch.3", "d": "ash.0", "f": "ash.0", "p": "ash.0",
        "k": "ash.0", "e": "ink.0", "i": "parch.4", "m": "ink.0"},
        "Snakehead: a long round-tailed dark fish with python-like blotches, fins running the length of its\n"
        "back and belly.")

    add("material/eel", [
        "................",
        "................",
        "................",
        "...........BBb..",
        "..........Bbbbe.",
        "..........bbLL..",
        ".........bbL....",
        "........bbL.....",
        ".......bbL......",
        "..bb..bbL.......",
        ".bbbbbbL........",
        ".bLLLLL.........",
        "..LL............",
        "................",
        "................",
        "................",
    ], {"B": "xp.0", "b": "xp.0", "L": "lightning.0", "e": "ink.0"},
        "Eel: a long, slippery dark-olive eel bending in an S across the slot, its yellowish belly catching\n"
        "the light.")

    add("material/lamprey", [
        "................",
        "................",
        "................",
        "................",
        "................",
        "........BBBBB...",
        "......BBbbbbbB..",
        ".....BbbkLkLkbm.",
        "....BbLLLLLLLmom",
        "...BbLwwwwwwwwm.",
        "..dbLww.........",
        ".ddbLw..........",
        ".dbLw...........",
        "..ww............",
        "................",
        "................",
    ][:8] + [
        "....BbLLLLLLLmo.",
        "...BbLwwwwwwwm..",
        "..dbLww.........",
        ".ddbLw..........",
        ".dbLw...........",
        "..ww............",
        "................",
        "................",
    ], {"B": "steel.0", "b": "steel.1", "L": "steel.2", "w": "parch.3", "d": "steel.1", "k": "ink.0",
        "m": "cloth.2", "o": "ink.0"},
        "Lamprey: a long eel-like body with a row of gill pores along its side and a round sucker mouth\n"
        "ringed in pink.")
    return out


def junk(Icon):
    out = []
    k = {"1": "leather.3", "2": "leather.2", "3": "leather.1", "4": "leather.0", "s": "wood.1", "h": "ink.0",
         "d": "mp.3", "w": "frost.2"}
    out.append(Icon("material/old_boot", [
        "................",
        "................",
        "....1222........",
        "....12w3........",
        "....1223........",
        "....1223........",
        "....1223........",
        "....12233.......",
        "....122333......",
        "...12223333.....",
        "...122223333....",
        "...12222233333..",
        "...ssshhsssss...",
        "...........d....",
        "................",
        "................",
    ], k, "Old boot: a soaked leather boot fished from the water - creased shaft, wet glint, a hole worn\n"
          "through the sole, a drop still falling from the toe."))

    k = {"a": "common.3", "b": "common.2", "c": "common.1", "r": "hp.2", "q": "common.3", "h": "steel.2"}
    out.append(Icon("material/tangled_line", [
        "................",
        "................",
        "......ab........",
        "....aa..bb.ab...",
        "...a...a..ba.b..",
        "..b...a.ab...c..",
        "..b..b..rr..bc..",
        "..a.b..arqa.b...",
        "...ab.a.b..bc...",
        "....ba.ab.c.....",
        "...b..bb.cb.....",
        "...c.cc..c......",
        "....c...c...h...",
        "........c..hh...",
        "...........h....",
        "................",
    ], k, "Tangled line: a snarled hank of pale fishing line looping around a small red float, the hook\n"
          "dangling off one loose end.", noline="abc"))

    k = {"1": "ash.3", "2": "ash.2", "3": "ash.1", "4": "ash.0", "m": "xp.1", "d": "mp.3", "g": "mp.3"}
    out.append(Icon("material/soggy_branch", [
        "................",
        "................",
        "............12..",
        "...........123..",
        "..12......123...",
        "...123...1233...",
        "....1232123.....",
        ".....g22233.....",
        "......12233.....",
        ".....1223m......",
        "....12233mm.....",
        "...1223.........",
        "..1223..........",
        "..233...........",
        "...d............",
        "................",
    ], k, "Soggy branch: a water-swollen, blackened forked branch with a wet glint, a scrap of weed hanging on\n"
          "it and a drip at its end."))
    return out


def rods(Icon):
    out = []
    k = {"1": "wood.3", "2": "wood.2", "3": "wood.1", "c": "cloth.2", "d": "cloth.1", "l": "common.2",
         "h": "steel.2", "f": "hp.2", "g": "common.3"}
    out.append(Icon("material/oak_fishing_rod", [
        "................",
        ".............12.",
        "............12l.",
        "...........12.l.",
        "..........12..l.",
        ".........12...l.",
        "........12....l.",
        ".......12.....l.",
        "......12......f.",
        ".....12.......g.",
        "....cd.........h",
        "...cd.........hh",
        "..cd............",
        ".23.............",
        ".3..............",
        "................",
    ][:10] + [
        "....cd........h.",
        "...cd........hh.",
        "..cd............",
        ".23.............",
        ".3..............",
        "................",
    ], k, "Oak fishing rod: a plain oak rod with line wound round its grip; the line falls from the tip to a\n"
          "red-and-white float and a steel hook.", noline="l", type="handheld_rod"))

    k = {"1": "steel.3", "2": "steel.2", "3": "steel.1", "c": "leather.2", "d": "leather.1", "l": "common.2",
         "h": "steel.2", "f": "hp.2", "g": "common.3", "r": "bronze.3", "s": "bronze.2", "t": "bronze.1"}
    out.append(Icon("material/steel_fishing_rod", [
        "................",
        ".............12.",
        "............1.l.",
        "...........12.l.",
        "..........1...l.",
        ".........12...l.",
        "........1.....l.",
        ".......12.....l.",
        "......rs......f.",
        ".....rst......g.",
        "....cdst......h.",
        "...cd.......hh..",
        "..cd............",
        ".cd.............",
        ".d..............",
        "................",
    ], k, "Steel fishing rod: a slender steel rod with ring guides and a small bronze reel above its leather\n"
          "grip; float and hook hang from the line.", noline="l", type="handheld_rod"))
    return out


def icons(Icon):
    return fish(Icon) + junk(Icon) + rods(Icon)
