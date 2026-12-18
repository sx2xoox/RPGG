"""Crafting materials (material/<id>), forge consumables (material/resonant_drill, material/reforge_stone_1..3)
and enhancement scrolls (scroll/protection, scroll/blessing).

One drawing per material; zone themes follow docs/GDD.md (fields = wind and singing grass, rustwood = metal
trees and cog spiders, dunes = glass sand and prism scorpions, tundra = frozen sound, mire = drowned burnt bells
and plague toads, deep = void tentacles, belfry = the Order of Hush and the great bell).
Content names: plugin/src/main/resources/content/items/materials.yml, forge.yml.
"""
from __future__ import annotations


def materials(Icon):
    out = []
    W = {"1": "physical.2", "2": "physical.1", "3": "common.2", "4": "physical.0"}

    k = {"1": "physical.2", "2": "physical.1", "3": "common.2", "4": "frost.0", "s": "parch.3", "q": "parch.2"}
    out.append(Icon("material/wind_feather", [
        "................",
        "............1...",
        "...........122..",
        "..........12223.",
        ".........122233.",
        "........1222s33.",
        ".......12_2s334.",
        "......1222s334..",
        ".....1222s3_4...",
        "....1222s334....",
        "....122s334.....",
        "....12s3_4......",
        "....1s334.......",
        "....s.44........",
        "...q............",
        "..q.............",
    ], k, "Windswept feather: a white feather on the diagonal, lit leading vane, shaded trailing vane with one\n"
          "split, cream rachis and quill."))

    k = {"1": "leather.3", "2": "leather.2", "3": "leather.1", "s": "leather.1", "k": "ink.0", "t": "cloth.3"}
    out.append(Icon("material/echo_rat_pelt", [
        "................",
        "....1.....1.....",
        "....12...12.....",
        ".....12212......",
        "......2k23......",
        "...1..2222..3...",
        "..1122222223333.",
        "...12222s222333.",
        "...12222s222333.",
        "...12222s222333.",
        "...12222s222333.",
        "..1122222s22333.",
        "...2.2223333.3..",
        "......3.33......",
        ".........t......",
        "........t.tt....",
    ], k, "Echo-rat pelt: a small stretched brown hide (ears, eye hole, leg flaps), dark spine line, the thin pink\n"
          "tail curling off the bottom."))

    k = {"1": "xp.3", "2": "xp.2", "3": "xp.1", "4": "xp.0", "t": "parch.4", "u": "parch.2"}
    out.append(Icon("material/song_grass", [
        "................",
        "..1........3....",
        "..12......12....",
        "...2...1..2..3..",
        "...12..12.2.23..",
        "....2..12.2.2...",
        "....12.12.223...",
        ".....2.2222.....",
        ".....122223.....",
        "......2233......",
        "......tuuu......",
        "......2233......",
        "......2333......",
        ".....12233......",
        ".....2..33......",
        "................",
    ], k, "Song-grass: a sheaf of long blades fanning out above a twine tie, the outer blades curling at their\n"
          "tips like notes."))

    k = {"1": "rust.3", "2": "rust.2", "3": "rust.1", "4": "rust.0", "a": "rust.0", "w": "wood.3", "x": "wood.2"}
    out.append(Icon("material/rust_bark", [
        "................",
        "...........1....",
        ".........1a22...",
        "........1a22w...",
        ".......1a223w...",
        "......1a223ax...",
        ".....1a223a2x...",
        "....1a223a22x...",
        "...1a223a223x...",
        "...1223a223ax...",
        "..1223a223ax....",
        "..123a223a2x....",
        "..23a223a22x....",
        "..33333344x.....",
        "...3444444......",
        "................",
    ], k, "Rust-iron bark: a curved slab of metal-tree bark, long rust ridges split by lengthwise fissures, the pale\n"
          "wood heartside showing on the right edge."))

    k = {"1": "rust.3", "2": "rust.2", "3": "rust.1", "4": "steel.1", "a": "steel.3", "b": "steel.2",
         "g": "bronze.3", "h": "bronze.2", "k": "bronze.0"}
    out.append(Icon("material/cog_spider_leg", [
        "................",
        "..........ghh...",
        ".........gkkhh..",
        "........1ahhkk..",
        ".......12bhkk3..",
        "......12b...23..",
        ".....12b....23..",
        "....12b.....b3..",
        "..ghh.......b3..",
        ".gkkhh......a3..",
        ".ghkkh......b3..",
        "..hhh.......23..",
        "............3...",
        "...........34...",
        "...........4....",
        "................",
    ], k, "Cog-spider leg: a rust-and-steel jointed limb, bronze gear joints at hip and knee, the lower segment\n"
          "tapering to a needle claw."))

    k = {"1": "rust.3", "2": "rust.2", "3": "rust.1", "4": "rust.0", "k": "ink.0"}
    out.append(Icon("material/rusted_gear", [
        "................",
        "......12.23.....",
        "...1..1223..3...",
        "..1212222232333.",
        "...12222222233..",
        "..112222..23333.",
        ".11122....2333..",
        "..1122.k..3334..",
        ".1122.....23334.",
        "..1222....23334.",
        "...12232233334..",
        "..122223333334..",
        "...3..33344..4..",
        "......33.44.....",
        "................",
        "................",
    ], k, "Rusted gear: a heavy eight-tooth cog with an open hub, lit teeth at the upper left, rust shading to\n"
          "the corroded lower right."))

    k = {"1": "parch.5", "2": "parch.4", "3": "parch.3", "4": "parch.2", "5": "parch.1", "a": "frost.2",
         "b": "frost.1", "w": "physical.2"}
    out.append(Icon("material/glass_sand", [
        "................",
        "................",
        "................",
        "................",
        ".......w........",
        "......1ab.......",
        ".....12bb3......",
        "....1222233.....",
        "...1a2222334....",
        "...12w223ab4....",
        "..12222233b34...",
        "..1222a223334...",
        ".12222223333445.",
        ".23333334444455.",
        "..44445555555...",
        "................",
    ], k, "Glass sand: a heap of pale desert sand studded with sky-glass grains, two catching the light."))

    k = {"a": "legendary.3", "b": "legendary.2", "c": "legendary.1", "d": "legendary.0", "1": "frost.2",
         "2": "frost.1", "3": "cyan.3", "4": "cyan.2", "k": "ink.3"}
    out.append(Icon("material/scorpion_stinger", [
        "................",
        "........kkk.....",
        "......kk...k....",
        ".....k......k...",
        ".....kab........",
        "....abbbc.......",
        "...abbbbcd......",
        "...bbbbccd......",
        "...1bbccdd......",
        "...12bcdd.......",
        "....123.........",
        "...1123.........",
        "..1223..........",
        "..123...........",
        ".1123...........",
        ".234............",
    ], k, "Prism-scorpion stinger: sky-glass tail segments rising to an amber venom bulb, the long black barb\n"
          "arching over the top."))

    k = {"1": "frost.2", "2": "frost.1", "3": "cyan.3", "4": "cyan.2", "5": "cyan.1", "w": "physical.2",
         "r": "hp.3", "y": "lightning.1", "g": "xp.2", "b": "rare.2", "v": "vio.4"}
    out.append(Icon("material/prism_shard", [
        "................",
        "...........1....",
        "..........123...",
        ".........1w234..",
        "........1w2334..",
        ".......12233r4..",
        "......122334y...",
        ".....12233g4....",
        "....12233b4.....",
        "...12233v4......",
        "...12334........",
        "..12234.........",
        "..2344..........",
        "..345...........",
        "................",
        "................",
    ], k, "Prism shard: a long sky-glass splinter, lit facet and core facet, its shaded edge breaking white light\n"
          "into a spectrum (rose, yellow, green, blue, violet)."))

    k = {"1": "parch.5", "2": "parch.4", "3": "parch.3", "4": "parch.2", "5": "parch.1", "a": "frost.2",
         "b": "frost.1", "c": "frost.0", "r": "leather.2", "s": "leather.1"}
    out.append(Icon("material/frost_fang", [
        "................",
        "................",
        "...rrs..........",
        "...rs22.........",
        "....1223........",
        ".....12234......",
        "......12234.....",
        ".......1234.....",
        "........1234....",
        "........1234....",
        ".........a24....",
        ".........ab4....",
        ".........ab.....",
        ".........bc.....",
        "..........c.....",
        "................",
    ], k, "Frost fang: a long curved ivory fang, stained root, the point rimed in blue frost."))

    k = {"1": "physical.2", "2": "physical.1", "3": "common.2", "s": "common.1", "c": "leather.1"}
    out.append(Icon("material/frost_wolf_pelt", [
        "................",
        "................",
        "........1.1.1...",
        ".......11212122.",
        "......112222223.",
        ".....1c22222233.",
        "....11c2222233..",
        "...112c222223...",
        "..1112c22223....",
        "..1ss1c2223.....",
        ".1s22s1c23......",
        ".1s2ss2c3.......",
        ".12s22s3........",
        "..1sss3.........",
        "...333..........",
        "................",
    ], k, "Frost-wolf pelt: a thick white fur roll on the diagonal, tufted top edge, the rolled end showing its\n"
          "spiral, a leather thong around the middle."))

    k = {"1": "frost.2", "2": "frost.1", "3": "frost.0", "4": "cyan.2", "5": "cyan.1", "w": "physical.2",
         "k": "mp.0", "j": "ink.1", "m": "mp.1"}
    out.append(Icon("material/silent_ice_core", [
        "................",
        "........1.......",
        ".......12.......",
        "......1122......",
        "...1.112223.3...",
        "....12222233....",
        "...1w22mm2233...",
        "..112mmkkm2334..",
        "..12mkkjkm2334..",
        "..12mkjjkm3334..",
        "...22mkkm3334...",
        "....233m3334....",
        "...3.333344.4...",
        "......3445......",
        ".......44.......",
        "................",
    ], k, "Silent ice core: a spiked ice crystal with a dark, soundless hollow frozen at its heart."))

    k = {"1": "ash.4", "2": "ash.3", "3": "ash.2", "4": "ash.1", "g": "ash.4", "x": "fire.1", "y": "fire.0"}
    out.append(Icon("material/ash_bell_shard", [
        "................",
        "................",
        "......1223......",
        "......2..3......",
        "......1223......",
        ".....122233.....",
        "....12222333....",
        "...1222x22333...",
        "...1222x223334..",
        "..1222x2223334..",
        "..12222x223334..",
        "..g2222x2x3344..",
        "..12.22x22.344..",
        "...1..2y.3..4...",
        "................",
        "................",
    ], k, "Ashen bell shard: the broken-off crown of a burnt bell - hanging loop, soot dome, jagged lower edge -\n"
          "with an ember crack still glowing down its face."))

    k = {"1": "cloth.3", "2": "cloth.2", "3": "cloth.1", "4": "cloth.0", "w": "parch.5", "x": "cloth.1",
         "v": "xp.1", "6": "xp.2", "5": "xp.3", "p": "cloth.3", "q": "cloth.1", "z": "xp.2"}
    out.append(Icon("material/toad_gland", [
        "................",
        "................",
        "................",
        "................",
        "....2222222.....",
        "..2211112223qqp.",
        ".21w1122x2233.p.",
        ".2w112x22223334.",
        ".2112v6666v3334.",
        ".212v566666v344.",
        ".222v566666v344.",
        "..23vv6666vv44..",
        "...333vvvv344...",
        "....3344433z....",
        "...........z....",
        "................",
    ], k, "Plague-toad gland: a raw oblong sac of pink flesh with a wet sheen top-left and dark veins, the\n"
          "poison showing through as a glowing green pocket in its belly, a torn duct curling off the\n"
          "upper right and a bead of green venom dripping from below.", noline="z"))

    k = {"1": "wood.2", "2": "wood.1", "3": "ash.2", "4": "ash.1", "r": "wood.0", "w": "parch.2"}
    out.append(Icon("material/mire_peat", [
        "................",
        "................",
        "................",
        "........1112....",
        "......11122223..",
        "....1112222223..",
        "..11122222222.3.",
        ".2222222222233..",
        ".3rr3333r33344..",
        ".33333rr333444..",
        ".3r3333333r444..",
        ".333rr333r344...",
        ".34444444444....",
        "..r.....r.......",
        "..r.....w.......",
        "................",
    ], k, "Mire peat: a cut brick of black-brown peat in 3/4 view, fibrous dark strata on the cut face, two root\n"
          "threads hanging from the bottom."))

    k = {"1": "vio.4", "2": "vio.3", "3": "vio.2", "4": "vio.1", "5": "vio.0", "s": "void.2", "t": "void.1"}
    out.append(Icon("material/void_tendril", [
        "................",
        "......12........",
        ".....1..2.......",
        ".....2...2......",
        "......2..2......",
        ".........2......",
        ".........23.....",
        "........123.....",
        ".......1233.....",
        "......12s33.....",
        ".....122334.....",
        "....1223s4......",
        "..112233s4......",
        ".12223s344......",
        ".2s33s444.......",
        "..3444..........",
    ], k, "Void tendril: a severed violet tentacle, thick at the cut and tapering to a curled tip, glowing suckers\n"
          "along its underside."))

    k = {"1": "leather.3", "2": "leather.2", "3": "leather.1", "4": "leather.0", "c": "parch.3",
         "a": "void.2", "b": "void.1", "v": "vio.3", "s": "vio.4"}
    out.append(Icon("material/hollow_dust", [
        "................",
        "......s...a.....",
        "........a.......",
        ".....a.aba..s...",
        "......abvba.....",
        ".....aabvvb.....",
        ".....1cccc3.....",
        "......1223......",
        ".....122233.....",
        "....12222333....",
        "...1222223334...",
        "...1222223334...",
        "...1222233334...",
        "....22333344....",
        ".....333444.....",
        "................",
    ], k, "Hollow dust: a little leather pouch, drawstring open, full of glowing violet abyss dust with motes\n"
          "drifting up.", noline="s"))

    k = {"1": "vio.3", "2": "vio.2", "3": "vio.1", "4": "vio.0", "a": "void.2", "b": "void.1", "c": "vio.3",
         "w": "physical.2", "e": "cyan.3", "k": "ink.2"}
    out.append(Icon("material/abyss_pearl", [
        "................",
        "................",
        "....1122222.....",
        "...12223333.....",
        "...1222333344...",
        "....kkkkkkkk....",
        "......waab......",
        ".....wabbbc.....",
        ".....abbbcce....",
        "..11.abbcce.33..",
        "..1222bcce22334.",
        "...1222222233344",
        "....12222333344.",
        ".....22333344...",
        "................",
        "................",
    ], k, "Abyss pearl: a half-open black-violet clam with a luminous void pearl (cyan rim light) in its lip."))

    k = {"1": "gold.5", "2": "gold.4", "3": "gold.3", "4": "gold.2", "5": "gold.1", "6": "gold.0"}
    out.append(Icon("material/bell_fragment", [
        "................",
        "................",
        ".........1......",
        "......1.122.....",
        "....11212223....",
        "....1222222233..",
        "...12222222233..",
        "...14444444443..",
        "...12222222233..",
        "..122222222333..",
        "..144444444443..",
        "..122222223333..",
        ".12222222333334.",
        ".55555555555555.",
        "..666666666666..",
        "................",
    ], k, "Great-bell fragment: a curved shard broken out of the great bell's wall - jagged broken top, two\n"
          "engraved bands, the thick flared lip along the bottom; lit on the left, turning into shade on the right."))

    k = {"1": "vio.4", "2": "vio.3", "3": "vio.2", "4": "vio.1", "5": "vio.1", "r": "ink.3", "s": "ink.2"}
    out.append(Icon("material/silent_vow_seal", [
        "................",
        ".....1112222....",
        "...11222222233..",
        "..1225555552333.",
        "..125222222543..",
        ".1252222222354..",
        ".1252222222354..",
        ".125555555553543",
        ".12525252523354.",
        "..125222223543..",
        "..1225555553433.",
        "...12223333333..",
        "....rs33333rs...",
        "....rs.....rs...",
        "...rs.......rs..",
        "...s.........s..",
    ], k, "Silent-vow seal: a thick violet wax seal, raised rim ring, pressed with the Order's sewn-shut mouth\n"
          "(one line, stitched across); two black ribbon tails beneath."))

    k = {"1": "gold.5", "2": "gold.4", "3": "gold.3", "4": "gold.2", "h": "holy.1", "w": "holy.1"}
    out.append(Icon("material/belfry_oil", [
        "................",
        ".......hh.......",
        ".......12.......",
        "....12.12.34....",
        "...1..1223..4...",
        "...1.122334.4...",
        "....12222333....",
        "...12222333344..",
        "...1222ww33334..",
        "...122wwww3334..",
        "...122w33w3344..",
        "...1222ww33344..",
        "....222333344...",
        ".....2333444....",
        "................",
        "................",
    ], k, "Belfry chrism: a round gold pilgrim's ampulla with two loop handles, an embossed holy-gold ring on its\n"
          "face and a bead of shining oil at the mouth."))
    return out


def forge(Icon):
    out = []
    k = {"1": "gold.5", "2": "gold.4", "3": "gold.3", "4": "gold.2", "5": "gold.1", "s": "steel.3", "t": "steel.2",
         "u": "steel.1", "a": "cyan.5", "b": "cyan.4", "c": "cyan.3", "d": "cyan.2"}
    out.append(Icon("material/resonant_drill", [
        "................",
        "............ab..",
        "...........abc..",
        "..........abcd..",
        ".........stcd...",
        "........stu.....",
        ".......stu......",
        "......stu.......",
        ".....334........",
        "....1234........",
        "...1223.........",
        "..12234.........",
        ".12234..........",
        ".2234...........",
        "..44............",
        "................",
    ], k, "Resonant drill: a brass-gripped awl (handheld pose), steel shank with a fluted edge, a cut resonance\n"
          "crystal for its tip.", type="handheld"))

    # whetstones: same bar skeleton in 3/4 view (lit top face, shaded front, end face), crystal vein across.
    BAR = [
        "................",
        "................",
        "................",
        "..........1112..",
        "........1112223.",
        "......1112222334",
        "....1112222233.4",
        "..1112222223344.",
        ".11222222333444.",
        ".2333344444444..",
        ".2333334444455..",
        "..33344444555...",
        "...3444555......",
        "....455.........",
        "................",
        "................",
    ]

    def bar(vein):
        return ["".join(v if v != "." else b for b, v in zip(br, vr)) for br, vr in zip(BAR, vein + ["." * 16] * (16 - len(vein)))]

    VEIN = [
        "................",
        "................",
        "................",
        "................",
        "...........v....",
        "........vw.vv...",
        "......vvx..w....",
        "....wv.....x....",
        "...vx...........",
        "..x.....xx......",
        "......xxy.......",
        "........y.......",
    ]
    stones = [
        ("material/reforge_stone_1", {"1": "ash.4", "2": "ash.3", "3": "ash.2", "4": "ash.1", "5": "ash.0",
                                      "v": "uncommon.3", "w": "uncommon.2", "x": "uncommon.1", "y": "uncommon.0"},
         "Reforge stone I: a grey whetstone bar crossed by a green crystal vein.", ""),
        ("material/reforge_stone_2", {"1": "steel.3", "2": "steel.2", "3": "steel.1", "4": "steel.0",
                                      "5": "ink.1", "v": "rare.3", "w": "rare.2", "x": "rare.1", "y": "rare.0"},
         "Reforge stone II: a dressed blue-grey whetstone with a blue crystal vein.", ""),
        ("material/reforge_stone_3", {"1": "ink.6", "2": "ink.5", "3": "ink.4", "4": "ink.3", "5": "ink.2",
                                      "v": "epic.3", "w": "epic.2", "x": "epic.1", "y": "vio.1", "g": "vio.4"},
         "Reforge stone III: an obsidian whetstone split by a glowing violet crystal vein (two motes rising).",
         "g"),
    ]
    for mid, kk, note, nl in stones:
        rows = bar(VEIN)
        if mid.endswith("_3"):
            rows[1] = "...........g...."
            rows[2] = "........g......."
        out.append(Icon(mid, rows, kk, note, noline=nl))

    # scrolls: rolled parchment on the diagonal, seal on a ribbon at the front.
    ROLL = [
        "................",
        "..........1123..",
        ".........112334.",
        "........1222234.",
        ".......12222224.",
        "......12222223..",
        ".....12222223...",
        "....12222223....",
        "...12222223.....",
        "..12222223......",
        ".112222223......",
        "1223.2223.......",
        "1233.223........",
        ".344.33.........",
        "................",
        "................",
    ]
    k = {"1": "parch.5", "2": "parch.4", "3": "parch.3", "4": "parch.2", "a": "steel.3", "b": "steel.2",
         "c": "steel.1", "d": "steel.0", "r": "mp.1", "s": "mp.0"}
    seal = [
        "................",
        "................",
        "................",
        "................",
        "................",
        "......abbc......",
        ".....abaabc.....",
        ".....bacbcc.....",
        ".....bbccdc.....",
        "......bcdd......",
        "......rs.rs.....",
        ".....rs...rs....",
        "................",
    ]
    out.append(Icon("scroll/protection", _ov(ROLL, seal), k,
                    "Protection scroll: a rolled parchment sealed with a steel-grey wax seal stamped with a shield,\n"
                    "blue ribbon tails."))
    k = {"1": "parch.5", "2": "parch.4", "3": "parch.3", "4": "parch.2", "a": "gold.5", "b": "gold.4",
         "c": "gold.3", "d": "gold.2", "r": "holy.1", "s": "holy.0", "h": "holy.2", "i": "holy.1",
         "j": "holy.2"}
    seal = [
        "................",
        "...i............",
        "..ihi...........",
        "...i............",
        "................",
        "......abbc......",
        ".....abaabc.....",
        ".....baaacc.....",
        ".....bacccc.....",
        "......cdd.......",
        "......rs.rs.....",
        ".....rs...rs.i..",
        "............iji.",
        ".............i..",
    ]
    out.append(Icon("scroll/blessing", _ov(ROLL, seal), k,
                    "Blessing scroll: a rolled parchment under a gold seal stamped with a bell, holy-gold ribbon tails,\n"
                    "two four-point glints of holy light.", noline="hij"))
    return out


def _ov(base, top):
    top = list(top) + ["................"] * (16 - len(top))
    return ["".join(t if t != "." else b for b, t in zip(br, tr)) for br, tr in zip(base, top)]


def icons(Icon):
    return materials(Icon) + forge(Icon)
