"""Profession raw materials, part 2: logs and foraged plants (docs/modules/profession.md §11.3).

Logs share one lying-log skeleton (end grain to the viewer's left, bark barrel to the right, light from the
top-left) - the bark ramp, the end-grain rings and one signature mark tell them apart:
  young (thin, pale bark, lenticel dashes, faint rings)  rust-stained (dark bark, rust drips, stained sapwood)
  dry (grey, split along the barrel, radial checks)  frozen (snow cap, ice in the rings)  bog (black-green,
  moss, wet glint, drip)  dark (pale bark, very tight rings)  hard (red-brown, two iron nail heads)
  lightning (charred, a zig-zag split glowing with the strike).
Plants are single drawings, each built around one readable shape (the flower head, the cap, the root).
"""
from __future__ import annotations

from misc_prof_metals import ov

LOG = [
    "................",
    "................",
    "................",
    "...aaa11111111..",
    "..aWWWa22222222.",
    ".aWwwwWa2222222.",
    ".aWwWwWa3333333.",
    ".aWwhwWa3333333.",
    ".aWwhwWa3333333.",
    ".aWwWwWa3333333.",
    ".aWwwwWa4444444.",
    "..aWWWa44444444.",
    "...aaa44444444..",
    "................",
    "................",
    "................",
]
# bark furrows shared by the thick logs (dark dashes that run along the barrel)
FURROW = [
    "", "", "", "",
    "..........xx....",
    "...............",
    ".........xxx..x.",
    "............xx..",
    "..........x.....",
    "........xx...xx.",
    "...........xx...",
    ".........x......",
]


def logs(Icon):
    out = []
    k = {"a": "parch.1", "W": "parch.4", "w": "parch.3", "h": "parch.2", "1": "parch.5", "2": "parch.4",
         "3": "parch.3", "4": "parch.2", "x": "ash.2"}
    out.append(Icon("material/young_log", [
        "................",
        "................",
        "................",
        "................",
        "...aa111111111..",
        "..aWWa222222222.",
        ".aWwwWa2x22xx22.",
        ".aWhhWa333x3333.",
        ".aWwwWa3xx33x33.",
        "..aWWa444444x44.",
        "...aa44444444...",
        "................",
        "................",
        "................",
        "................",
        "................",
    ], k, "Young log: a slim sapling log with pale, smooth bark marked by short dark lenticel dashes; the cut\n"
          "end shows faint cream rings."))

    k = {"a": "wood.0", "W": "wood.3", "w": "rust.2", "h": "wood.2", "1": "wood.2", "2": "wood.1", "3": "wood.1",
         "4": "wood.0", "x": "wood.0", "r": "rust.2", "s": "rust.1"}
    out.append(Icon("material/rust_stained_log", ov(LOG, FURROW, [
        "", "", "",
        "........r....r..",
        "........r....r..",
        "........s...rs..",
        ".........r..s...",
        ".........s..r...",
        ".............s..",
    ]), k, "Rust-stained log: a dark log streaked with rust-red runs that drip from the top of the bark; the\n"
           "cut end is ringed with a red stain."))

    k = {"a": "ash.1", "W": "ash.4", "w": "ash.3", "h": "ash.2", "1": "ash.4", "2": "ash.3", "3": "ash.2",
         "4": "ash.1", "x": "ash.1", "c": "ash.0", "l": "ash.4"}
    out.append(Icon("material/dry_log", ov(LOG, [
        "", "", "", "",
        "...c............",
        "....c...........",
        "......cc.cc.....",
        "..c....lccllcc..",
        "...c.......ll...",
        "....c...........",
        "...c..c.........",
        "",
    ]), k, "Dry log: a sun-bleached grey-brown log split open along the barrel (dark crack, lit lower lip),\n"
           "radial checks cracking the cut end."))

    k = {"a": "wood.0", "W": "frost.2", "w": "wood.3", "h": "frost.1", "1": "common.3", "2": "wood.1",
         "3": "wood.1", "4": "wood.0", "x": "wood.0", "s": "frost.2", "i": "frost.1"}
    out.append(Icon("material/frozen_log", ov(LOG, FURROW, [
        "",
        "",
        "...sss..ssss....",
        "..sssssssssssss.",
        ".s.....ssisssss.",
        "........i..i..i.",
    ]), k, "Frozen log: a dark spruce log under a cap of snow with short icicles along its top; ice glazes the\n"
           "rings of the cut end."))

    k = {"a": "ash.0", "W": "wood.2", "w": "wood.1", "h": "wood.0", "1": "xp.0", "2": "ash.1", "3": "ash.1",
         "4": "ash.0", "x": "ash.0", "m": "xp.1", "n": "xp.2", "g": "mp.3", "d": "mp.2"}
    out.append(Icon("material/bog_log", ov(LOG, FURROW, [
        "", "", "",
        "........mnnm....",
        "........mmm..nm.",
        ".............m..",
        "...........g....",
        "..........g.....",
        "", "", "",
        "",
        "...........d....",
    ]), k, "Bog log: a waterlogged black-green log with moss growing on its back, a wet glint on the bark and\n"
           "a drop of bog water falling from its belly."))

    k = {"a": "ash.2", "W": "parch.4", "w": "parch.1", "h": "parch.0", "1": "common.3", "2": "common.2",
         "3": "ash.4", "4": "ash.3", "x": "ash.3"}
    out.append(Icon("material/dark_log", ov(LOG, FURROW, [
        "", "", "", "",
        "................",
        "..www...........",
        "..wWw...........",
        "..whw...........",
        "..whw...........",
        "..wWw...........",
        "..www...........",
    ]), k, "Lightless old log: ghost-pale bark that never saw the sun; the cut end is packed with very tight\n"
           "dark rings around a dark pith."))

    k = {"a": "leather.0", "W": "leather.3", "w": "leather.2", "h": "leather.1", "1": "cloth.2", "2": "leather.2",
         "3": "leather.1", "4": "leather.0", "x": "leather.0", "n": "steel.3", "m": "steel.1"}
    out.append(Icon("material/hard_log", ov(LOG, FURROW, [
        "", "", "", "", "",
        "..........n.....",
        "..........m.....",
        "................",
        ".............n..",
        ".............m..",
    ]), k, "Belfry hardwood: a dense red-brown log with two iron nail heads still driven into the bark from the\n"
           "tower beams it was cut for."))

    k = {"a": "ash.0", "W": "wood.2", "w": "ash.1", "h": "ash.0", "1": "ash.2", "2": "ash.1", "3": "ash.1",
         "4": "ash.0", "x": "ash.0", "y": "lightning.1", "z": "lightning.2", "e": "fire.1"}
    out.append(Icon("material/lightning_log", ov(LOG, [
        "", "", "",
        ".........z......",
        "........yz......",
        ".........yy.....",
        "..........yz....",
        ".........yy.....",
        "........yz......",
        ".........ye.....",
        "..........y.....",
        "",
        "",
    ]), k, "Lightning-struck log: a charred black log split by a zig-zag scar that still glows with the strike;\n"
           "an ember smoulders at its foot."))
    return out


def plants(Icon):
    out = []
    k = {"1": "gold.5", "2": "gold.4", "3": "gold.3", "4": "gold.2", "w": "holy.2", "b": "wood.2", "c": "wood.1",
         "d": "wood.0"}
    out.append(Icon("material/pine_resin", [
        "................",
        "................",
        "...bbbbbbbc.....",
        "..bbcbbbccc.....",
        "..bc12bbcbc.....",
        "..b1w23bcc......",
        "..b1223cbc......",
        "..bc12bbc12.....",
        "..bbc2bc1w23....",
        "..bcb3bc1223....",
        "...dbbcd1223....",
        ".....1..1223....",
        "....1w2..123....",
        "....1223..3.....",
        ".....33.........",
        "................",
    ], k, "Pine resin: golden resin oozing from a chip of pine bark - beads gather on the bark and drip off\n"
          "its foot, each bead with a wet white glint on the lit side."))

    k = {"1": "legendary.3", "2": "legendary.2", "3": "legendary.1", "4": "legendary.0", "k": "leather.0",
         "q": "legendary.1", "w": "holy.2"}
    out.append(Icon("material/amber_chip", [
        "................",
        "................",
        "................",
        ".......11.......",
        "......1w12......",
        ".....1122222....",
        "....11222k2223..",
        "...1222kq22223..",
        "...122qkk22233..",
        "..1222kk2q2333..",
        "..12222222333...",
        "...2222233334...",
        "....22333344....",
        ".....3344.......",
        "................",
        "................",
    ], k, "Amber chip: a clear orange flake of old amber with a tiny insect caught inside (dark body, legs)."))

    k = {"a": "rare.3", "b": "rare.2", "c": "rare.1", "d": "rare.0", "s": "xp.2", "t": "xp.1", "u": "xp.0",
         "y": "vio.2"}
    out.append(Icon("material/cornflower_herb", [
        "................",
        "................",
        ".....a..a.......",
        "...a.ab.ab.a....",
        "...abbbbbbbc....",
        "..aabbyybbcc....",
        "....bbyyycc.....",
        "...abbccccc.....",
        ".....c.s.c......",
        ".......s........",
        "..ss...s...tt...",
        "...ss..s..tt....",
        "....ts.s.tt.....",
        "......tst.......",
        ".......t........",
        "................",
    ], k, "Cornflower: one ragged blue cornflower head (fringed petal tips, violet eye) on a straight stem with\n"
          "two narrow grey-green leaves."))

    k = {"1": "parch.4", "2": "parch.3", "3": "bronze.2", "4": "bronze.1", "s": "bronze.1", "t": "parch.4",
         "u": "parch.3", "v": "parch.2"}
    out.append(Icon("material/parasol_mushroom", [
        "................",
        "................",
        "................",
        "......1112......",
        "....11s22s22....",
        "..112222222s23..",
        ".12s22s22s22233.",
        ".4333333333334..",
        "......tuv.......",
        ".....ttuvv......",
        "......tuv.......",
        "......tuv.......",
        "......tuv.......",
        "......tuv.......",
        ".....ttuvv......",
        "................",
    ][:14] + ["................", "................"], k,
        "Parasol mushroom: a wide, flat light-brown cap with darker scales, on a tall slender cream stem with a\n"
        "loose ring and a bulbous foot."))

    k = {"1": "uncommon.3", "2": "uncommon.2", "3": "uncommon.1", "4": "uncommon.0", "p": "mythic.3",
         "q": "mythic.2", "r": "mythic.1", "y": "legendary.3", "w": "frost.2", "n": "parch.4"}
    out.append(Icon("material/cactus_bloom", [
        "................",
        "................",
        "....p.....p.....",
        "...pqp...pq.....",
        "....pqqpqqr.....",
        "...pqqyyqqrr....",
        "..wpqqyyqrr.....",
        "...pqqqrrrr.....",
        ".....qrr.r......",
        "......121.......",
        ".....12223......",
        "....122n233.....",
        "....12223n3.....",
        "....n222333.....",
        ".....22333......",
        "................",
    ], k, "Cactus bloom: a pink cactus flower with a golden heart and a bead of water on one petal, still set\n"
          "on the round green cactus pad it grew from (cream spines)."))

    k = {"w": "common.3", "v": "common.2", "u": "common.1", "s": "xp.2", "t": "xp.1", "l": "uncommon.2",
         "m": "uncommon.1", "n": "uncommon.0"}
    out.append(Icon("material/lily_of_valley", [
        "................",
        "................",
        ".......sss......",
        "......s...ss....",
        ".....s......s...",
        "....s.wv..wv.s..",
        "...wv.uu..uu.wv.",
        "...uu........uu.",
        "...s............",
        "..lls...........",
        "..llls..........",
        "..lllms.........",
        "...lllms........",
        "....llmms.......",
        "......mmn.......",
        "................",
    ], k, "Lily of the valley: an arching stem hung with small white bell flowers, cupped by two broad leaves\n"
          "rising from the base."))

    k = {"a": "frost.2", "b": "frost.1", "c": "frost.0", "d": "epic.2", "e": "epic.1", "w": "common.3",
         "s": "xp.2", "t": "xp.1", "r": "parch.2", "m": "leather.1", "n": "leather.0"}
    out.append(Icon("material/marsh_orchid", [
        "................",
        "......ab........",
        ".....abb........",
        "..ab.abc..ab....",
        "..abb.b..abc....",
        "...abbwwbbc.....",
        "....bbwdbc......",
        "...abc.dd.bc....",
        "..abc..de..bc...",
        "........s.......",
        ".......s..t.....",
        "......s..tt.....",
        ".....mrmrm......",
        "....mmnmmnn.....",
        ".....r.r..r.....",
        "................",
    ], k, "Marsh orchid: a blue orchid bloom (spread sepals, white throat, violet lip) on a thin stem whose\n"
          "pale roots still hold a clump of bog mud."))

    k = {"1": "cyan.5", "2": "cyan.4", "3": "cyan.3", "4": "cyan.2", "g": "cyan.4@140", "s": "parch.4",
         "t": "parch.3", "u": "parch.2", "m": "ash.2"}
    out.append(Icon("material/lantern_mushroom", [
        "................",
        "................",
        "....g...........",
        "......122.......",
        ".....12223......",
        "....1223333.....",
        "....4333334.g...",
        "......tsu.......",
        "......tsu.123...",
        "......tsu12233..",
        "......tsu43334..",
        "......tsu.tu....",
        "......tsu.tu....",
        ".....mmmmmmmm...",
        "................",
        "................",
    ], k, "Lantern mushroom: two pale-stemmed mushrooms whose caps glow cyan in the dark, with two faint glow\n"
          "motes drifting off them.", noline="g"))

    k = {"w": "common.3", "v": "common.2", "u": "common.1", "y": "lightning.1", "s": "xp.2", "t": "xp.1"}
    out.append(Icon("material/windflower", [
        "................",
        "................",
        "................",
        "........ww......",
        "....wwvwwvv.....",
        "...wwwvyvvvvu...",
        "....wvyyyvvu....",
        ".....wvyvvuu....",
        ".....uvvvu......",
        "......s.........",
        ".......s........",
        ".......s........",
        "....tt..s.......",
        ".....tt.s.tt....",
        "......tts.t.....",
        "................",
    ], k, "Windflower: a white anemone whose petals stream to the right in the wind, on a stem that bends\n"
          "with it, two cut leaves at its foot."))

    k = {"1": "parch.4", "2": "parch.3", "3": "parch.2", "4": "parch.1", "r": "hp.2", "q": "hp.3", "s": "xp.1",
         "t": "xp.2"}
    out.append(Icon("material/wild_ginseng", [
        "................",
        "..........qr....",
        ".........qrr....",
        "..........rr....",
        ".........ts.....",
        ".....tt..s......",
        "......tts.......",
        ".......s........",
        "......122.......",
        ".....12223......",
        ".....12233......",
        "....12.4233.....",
        "...12...4.33....",
        "..1.2...3..3....",
        "..2..2..3...4...",
        "................",
    ], k, "Wild ginseng: a forked, man-shaped cream root with thread-thin rootlets, its stalk crowned with a\n"
          "cluster of red berries."))

    k = {"1": "xp.3", "2": "xp.2", "3": "xp.1", "4": "xp.0", "w": "uncommon.3", "s": "uncommon.1"}
    out.append(Icon("material/four_leaf_clover", [
        "................",
        "................",
        "....12..12......",
        "...1222122w.....",
        "...12w22223.....",
        "....1222233.....",
        "..12.2233.12....",
        ".1222.33.1222...",
        ".12w2233.1w23...",
        "..12233..1233...",
        "...33.....33....",
        "......s.........",
        ".......s........",
        ".......s........",
        "........s.......",
        "................",
    ], k, "Four-leaf clover: four heart-shaped leaves (each with a pale chevron) on a single curved stem."))
    return out


def icons(Icon):
    return logs(Icon) + plants(Icon)
