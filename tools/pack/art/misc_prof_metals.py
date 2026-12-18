"""Profession raw materials, part 1: ores, ingots and rough gems (docs/modules/profession.md §11.3).

Content: plugin/src/main/resources/content/items/profession_materials.yml (model = material/<id>).

Family rules (same family = same silhouette skeleton, the material and one signature detail tell them apart):
  ores    faceted stone lump (lit top facet, base front facet, shadowed right facet) in the host-rock colour,
          with the metal showing as inclusions that follow the facets (nuggets / bands / veins / grains).
          Two lump shapes alternate so a mining bag does not look stamped; bog iron, bell metal and the
          meteorite get their own silhouettes (botryoidal crust, curved bell shard, thumb-printed stone).
  ingots  one 3/4 bar (lit top, bevelled front edge, shaded end face) - the metal ramp plus one surface mark:
          copper bright top streak, wrought iron hammer dents, gilt bronze peeling leaf, silver mirror band,
          steel hard edges, black iron silver rims, bell metal stamped bell, meteoric iron Widmanstatten lattice.
  rough   a clod of earth holding a raw crystal in the same rough form as the gem family's grade 2-3 stones
          (misc_gems.py): ruby pebble, sapphire hex barrel, topaz pointed prism, emerald hex column,
          amethyst point cluster, diamond octahedron - one broken face shows the clear colour inside.
"""
from __future__ import annotations


def ov(base, *layers):
    """Overlay 16-col rows: '.' and ' ' in a layer keep the base pixel."""
    g = [list(r) for r in base]
    for layer in layers:
        for y, r in enumerate(layer):
            for x, ch in enumerate(r):
                if ch not in ". ":
                    g[y][x] = ch
    return ["".join(r) for r in g]


# ---------------------------------------------------------------------------------------------- ores
ROCK_A = [
    "................",
    "................",
    "................",
    "......12222.....",
    "....1122222224..",
    "...12222222244..",
    "..1222222223444.",
    "..1222222333444.",
    ".12222233333444.",
    ".12223333333444.",
    ".12333333333444.",
    "..333333333444..",
    "...4444444444...",
    "................",
    "................",
    "................",
]
ROCK_B = [
    "................",
    "................",
    ".......112......",
    "......12222.....",
    ".....1222224....",
    "....122222244...",
    "...1222222344...",
    "...12222333444..",
    "..122233333444..",
    "..123333333444..",
    "..33333333444...",
    "..3333333444....",
    "...44444444.....",
    "................",
    "................",
    "................",
]


def metals(Icon):
    out = []
    STONE = {"1": "ash.4", "2": "ash.3", "3": "ash.2", "4": "ash.1"}

    k = dict(STONE, n="rust.3", h="fire.2", m="rust.1", v="set.1")
    out.append(Icon("material/copper_ore", ov(ROCK_A, [
        "................",
        "................",
        "................",
        "................",
        "........hn......",
        "......v.nm......",
        "..............",
        "...........hn...",
        "....hn.....nm...",
        "....nmv.........",
        "........hn......",
        "........nmv.....",
        "................",
        "................",
        "................",
        "................",
    ]), k, "Copper ore: a faceted grey stone studded with bright orange copper nuggets (lit corner, dark foot),\n"
           "verdigris specks of teal beside them."))

    k = dict(STONE, r="rust.2", s="rust.1", q="rust.3")
    out.append(Icon("material/iron_ore", ov(ROCK_B, [
        "................",
        "................",
        "................",
        "................",
        "........q.......",
        ".......qr.......",
        "......rr.s......",
        ".....rr..s......",
        "....rr..rs......",
        "...rr..rr.s.....",
        "......rr..s.....",
        ".....rr.........",
        "................",
        "................",
        "................",
        "................",
    ]), k, "Iron ore: an angular brown-grey stone crossed by two parallel red haematite bands that bend where\n"
           "they cross onto the shaded facet."))

    k = {"1": "parch.3", "2": "parch.2", "3": "parch.1", "4": "parch.0", "g": "gold.4", "h": "gold.5", "d": "gold.2"}
    out.append(Icon("material/gold_ore", ov(ROCK_A, [
        "................",
        "................",
        "................",
        "................",
        ".......hg.......",
        "......hgd.......",
        "..........hg....",
        "....hg....gd....",
        "....gd..........",
        ".........hg.....",
        "......hg.gd.....",
        "......gd........",
        "................",
        "................",
        "................",
        "................",
    ]), k, "Gold ore: sand-coloured stone with scattered gold grains (bright top pixel, dark foot) set along the\n"
           "facets."))

    k = {"1": "steel.3", "2": "steel.2", "3": "steel.1", "4": "steel.0", "w": "common.3", "x": "frost.2",
         "y": "common.2"}
    out.append(Icon("material/silver_ore", ov(ROCK_B, [
        "................",
        "................",
        "................",
        "................",
        "......w.........",
        ".......w........",
        "........xy......",
        "....w....y......",
        ".....w..........",
        "......xy...y....",
        ".......y...y....",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]), k, "Silver ore: blue-grey stone split by white crystalline veins that run with the grain of the facets."))

    k = {"1": "rust.2", "2": "rust.1", "3": "rust.0", "4": "ash.0", "h": "rust.3", "c": "hp.0"}
    out.append(Icon("material/bog_iron_ore", [
        "................",
        "................",
        "................",
        "................",
        "......11...11...",
        "....1122c1122...",
        "...12222c22223..",
        "..11222c3c22233.",
        "..1222c33c2c223.",
        ".12223333c2c334.",
        ".122c333333c334.",
        "..2233c3333334..",
        "..33333333344...",
        "...444444444....",
        "................",
        "................",
    ], dict(k), "Bog iron ore: a lumpy, botryoidal nodule of black-red limonite crust - round knobs each lit on\n"
                "their upper left, dried blood-dark pits between them."))

    k = {"1": "ash.2", "2": "ash.1", "3": "ash.0", "4": "ink.2", "f": "steel.1", "e": "steel.2"}
    out.append(Icon("material/black_iron_ore", ov(ROCK_A, [
        "................",
        "................",
        "................",
        "................",
        "................",
        ".......f........",
        "...........f....",
        ".....f..........",
        "................",
        "........f.......",
        "....f......f....",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]), k, "Black iron ore: a light-eating black stone - only the top-left rim catches light, faint grey\n"
           "mineral flecks on its faces."))

    k = {"1": "bronze.3", "2": "bronze.2", "3": "bronze.1", "4": "bronze.0", "v": "set.1", "w": "set.2",
         "m": "bronze.1", "h": "legendary.3"}
    out.append(Icon("material/bell_metal_lump", ov(ROCK_B, [
        "................",
        "................",
        "................",
        "................",
        "......h.........",
        ".....h..........",
        "....mmmm........",
        "...m....mmm.....",
        "..m.......mm....",
        "..mmm.....wm....",
        "....mmm..vw.....",
        "..vw..mmv.......",
        "................",
        "................",
        "................",
        "................",
    ]), k, "Bell metal lump: a raw lump of copper-gold bell bronze carrying a curved double moulding from the\n"
           "bell wall it was broken from; green patina collects in the lowest grooves."))

    k = {"1": "ash.3", "2": "ash.2", "3": "ash.1", "4": "ash.0", "k": "ash.0", "l": "ash.3", "r": "rust.1"}
    out.append(Icon("material/meteoric_iron", [
        "................",
        "................",
        "................",
        "......1112......",
        "....11222222....",
        "...12kk2222r3...",
        "...1k22l22223...",
        "..1222l22kk233..",
        "..12222r2k2l33..",
        ".122kk222l2r334.",
        ".12k22l2223334..",
        "..222l223kk34...",
        "...3333333l4....",
        "....44444444....",
        "................",
        "................",
    ], k, "Meteoric iron: an irregular black-brown meteorite with a fused crust, pitted by regmaglypts - each\n"
          "thumbprint is a dark upper-left crescent with a lit lower-right lip; rust blooms in a few pits."))

    # ---------------------------------------------------------------------------------------- ingots
    BAR = [
        "................",
        "................",
        "................",
        "................",
        ".....tttttttt...",
        "....tTTTTTTTTs..",
        "...tTTTTTTTTss..",
        "..eeeeeeeeesss..",
        "..FFFFFFFFFsss..",
        "..FFFFFFFFFFss..",
        ".FFFFFFFFFFFss..",
        ".FFFFFFFFFFFFs..",
        ".ddddddddddddd..",
        "................",
        "................",
        "................",
    ]

    def bar(mid, ramp, marks, note, extra=None):
        k = dict(ramp)
        k.update(extra or {})
        out.append(Icon(mid, ov(BAR, marks), k, note))

    NONE = ["................"] * 16
    bar("material/copper_ingot",
        {"t": "fire.2", "T": "rust.3", "e": "fire.2", "F": "rust.2", "d": "rust.1", "s": "rust.1"},
        ["", "", "", "", "", "......hh........", ".....hh.........", ""],
        "Copper ingot: a red-orange trapezoid bar, peach rim on the lit top and front edges, a hot highlight\n"
        "streak on the top face.", {"h": "legendary.3"})

    bar("material/wrought_iron_ingot",
        {"t": "ash.4", "T": "ash.3", "e": "ash.4", "F": "ash.2", "d": "ash.1", "s": "ash.1"},
        ["", "", "", "", "", ".......k........", "........l.k.....", "...........l....",
         "", "....k......", ".....l...k..", "..........l.", ""],
        "Wrought iron ingot: a murky grey bar beaten by hammer - a few dents, each a shadowed upper-left\n"
        "wall and a lit lower-right lip.", {"k": "ash.1", "l": "ash.4"})

    bar("material/gilt_bronze_ingot",
        {"t": "bronze.3", "T": "bronze.2", "e": "bronze.3", "F": "bronze.1", "d": "bronze.0", "s": "bronze.0"},
        ["", "", "", "", ".....ggggg......", "....gGGGGg......", "...gGGGGg.......", "..ggggggg.g.....",
         "..GGGGGG.G......", "..GGGGG.........", ".GGGG...........", ".GGG.G..........", ".DDD............"],
        "Gilt bronze ingot: a dark bronze bar half-wrapped in gold leaf - the leaf covers the left end and\n"
        "peels away in ragged flakes toward the bare bronze on the right.",
        {"g": "gold.5", "G": "gold.4", "D": "gold.2"})

    bar("material/silver_ingot",
        {"t": "common.3", "T": "common.2", "e": "common.3", "F": "steel.3", "d": "steel.2", "s": "steel.2"},
        ["", "", "", "", "", ".........ww.....", "........ww......", "",
         "......xx........", ".....xx.........", "....xx..........", "...xx...........", ""],
        "Silver ingot: a cold white bar with a strong mirror band slanting across the top and front faces.",
        {"w": "frost.2", "x": "common.3"})

    bar("material/steel_ingot",
        {"t": "steel.3", "T": "steel.2", "e": "steel.3", "F": "steel.1", "d": "steel.0", "s": "steel.0"},
        ["", "", "", "", ".....ww.........", "....w...........", "", "..ww............", "", "", "", "", ""],
        "Steel ingot: a blue-grey bar with crisp light edges and a sharp specular glint at the lit corner.",
        {"w": "frost.2"})

    bar("material/black_iron_ingot",
        {"t": "steel.2", "T": "ash.1", "e": "steel.2", "F": "ash.0", "d": "ink.2", "s": "ink.2"},
        ["", "", "", "", "", "", "", "", "", "", "", "", ""],
        "Black iron ingot: an almost black bar - only its rims show a dull silver edge.")

    bar("material/bell_metal_ingot",
        {"t": "gold.5", "T": "gold.4", "e": "gold.5", "F": "gold.3", "d": "gold.1", "s": "gold.2"},
        ["", "", "", "", "", "", "", "", "......k.........", ".....kkl........", ".....kkl........",
         "....kkkkl.......", ""],
        "Bell metal ingot: a warm brass bar with a small bell stamped into its front face (sunken dark bell,\n"
        "lit lower-right edge).", {"k": "gold.1", "l": "gold.5"})

    bar("material/meteoric_iron_ingot",
        {"t": "steel.3", "T": "steel.2", "e": "steel.3", "F": "steel.2", "d": "steel.1", "s": "steel.1"},
        ["", "", "", "", "", ".......w...w....", "........w...", "",
         "..w..w....w.....", "...wk...w...w...", "...k.w...w...", "..k...w...w..", ""],
        "Meteoric iron ingot: a silver-grey bar etched with a Widmanstatten lattice - long light lamellae\n"
        "crossing at fixed angles on the top and front.", {"w": "common.3", "k": "steel.3"})

    # ---------------------------------------------------------------------------------------- rough gems
    DIRT = {"1": "leather.2", "2": "leather.1", "3": "leather.0", "4": "wood.0"}

    def rough(gem, rows, ramp, note):
        k = dict(DIRT)
        k.update(ramp)
        out.append(Icon(f"material/rough_{gem}", rows, k, note))

    rough("ruby", [
        "................",
        "................",
        "................",
        "................",
        ".......2112.....",
        ".....112222b....",
        "....12222ab.....",
        "...1222aabcc....",
        "...122aabbccd2..",
        "..1222aabbcd22..",
        "..122222bccd222.",
        "..2222222dd2223.",
        "...22223322233..",
        "....3333333333..",
        "................",
        "................",
    ], {"a": "hp.3", "b": "hp.2", "c": "hp.1", "d": "hp.0"},
        "Rough ruby: a clod of brown earth broken open on one face - the red pebble inside shows as a lit\n"
        "split surface, the rest still crusted.")

    rough("sapphire", [
        "................",
        "................",
        "................",
        "........ab......",
        ".......abbc.....",
        ".......abbc.....",
        "......2abbc.....",
        "....112abbc2....",
        "...1222abbc22...",
        "..12222abcd222..",
        "..122221bc12222.",
        "..222222222223..",
        "...2222333333...",
        "....33333333....",
        "................",
        "................",
    ], {"a": "rare.3", "b": "rare.2", "c": "rare.1", "d": "rare.0"},
        "Rough sapphire: a hexagonal blue barrel crystal standing out of an earth clod, lit left face, dark\n"
        "right face.")

    rough("topaz", [
        "................",
        "................",
        "..........a.....",
        ".........abc....",
        "........abbc....",
        ".......abbcd....",
        "......abbbcd....",
        ".....1abbcd2....",
        "...112abbcd22...",
        "..1222abcd2222..",
        "..12222bcd22222.",
        "..222222222223..",
        "...2222333333...",
        "....33333333....",
        "................",
        "................",
    ], {"a": "lightning.2", "b": "lightning.1", "c": "lightning.0", "d": "gold.1"},
        "Rough topaz: a pointed yellow prism leaning out of the dirt, its pyramid tip catching the light.")

    rough("emerald", [
        "................",
        "................",
        "................",
        "......abbc......",
        "......abbc......",
        "......abbc......",
        "......abbc......",
        "....12abbc22....",
        "...122abbc222...",
        "..1222abbc2222..",
        "..12222bcc12222.",
        "..222222222223..",
        "...2222333333...",
        "....33333333....",
        "................",
        "................",
    ], {"a": "uncommon.3", "b": "uncommon.2", "c": "uncommon.1"},
        "Rough emerald: a flat-topped green hexagonal column set upright in a clod of earth.")

    rough("amethyst", [
        "................",
        "................",
        "................",
        "........a.......",
        "...a...abc......",
        "...ab..abc..a...",
        "..abc..abc.ab...",
        "..abc.abbcabc...",
        "..abccabbcbc2...",
        "..1abcabcbc222..",
        "..12bcabcc22222.",
        "..222222222223..",
        "...2222333333...",
        "....33333333....",
        "................",
        "................",
    ], {"a": "epic.3", "b": "epic.2", "c": "epic.1"},
        "Rough amethyst: a cluster of violet crystal points of different heights bursting from the earth.")

    rough("diamond", [
        "................",
        "................",
        "................",
        "........w.......",
        ".......wab......",
        "......waabc.....",
        ".....waabbcc....",
        "....12aabbc22...",
        "...122dabcc222..",
        "..1222ddbcc2222.",
        "..12222dcc22222.",
        "..222222222223..",
        "...2222333333...",
        "....33333333....",
        "................",
        "................",
    ], {"w": "common.3", "a": "common.2", "b": "frost.1", "c": "common.1", "d": "steel.2"},
        "Rough diamond: a cloudy white octahedron half buried in earth - only its upper edges sparkle.")
    return out


def icons(Icon):
    return metals(Icon)
