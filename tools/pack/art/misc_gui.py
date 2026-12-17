"""GUI button models not drawn by gen/gui_icons.py (docs/modules/clazz.md §8.1, zone.md §10.2, item.md §8.3):

  gui/character_create      empty character slot: gold portrait frame (ink recess) with an ivory "+"
  gui/slot_skill            empty skill slot: recessed ink well with a faint resonance ring
  gui/socket_empty          open gem socket: gold rhombus bezel + four claws, transparent centre (the menu
                            background's socket drawing shows through)
  gui/waystone              attuned waystone: little stone obelisk with an inset resonance crystal (cyan - the
                            art bible reserves violet for dissonance, so the resonance shrine glows cyan)
  gui/waystone_current      the same stone ringed by a gold halo at its foot (you are here)
  gui/waystone_locked       unattuned: grey stone, dead crystal
  gui/zone/<zone_id>        zone list heads, one emblem per region (GDD §1)
"""
from __future__ import annotations

STONE = {"1": "ash.4", "2": "ash.3", "3": "ash.2", "4": "ash.1"}


def icons(Icon):
    out = []
    k = {"1": "gold.5", "2": "gold.4", "3": "gold.3", "4": "gold.2", "5": "gold.1", "k": "ink.0", "j": "ink.2",
         "i": "ink.3", "p": "parch.5", "q": "parch.4", "r": "parch.3", "c": "cyan.3"}
    out.append(Icon("gui/character_create", [
        "................",
        ".....112223.....",
        "...1122c22334...",
        "..12kkkkkkkk34..",
        "..2kjjjjjjjji4..",
        "..2kjjjppjjji4..",
        "..2kjjjpqjjji4..",
        "..2kjppppqqji4..",
        "..2kjpqqqqrji4..",
        "..2kjjjpqjjji4..",
        "..2kjjjqrjjji4..",
        "..2kjjjjjjjji4..",
        "..2kiiiiiiiii4..",
        "..122222233334..",
        ".12222223333445.",
        "................",
    ], k, "Create character: an arched gold portrait frame with a cyan keystone gem, an empty ink recess and an\n"
          "ivory plus inlaid in it."))

    k = {"k": "ink.0", "j": "ink.1", "f": "ink.2", "l": "ink.3", "m": "ink.4", "c": "cyan.1", "d": "cyan.2"}
    out.append(Icon("gui/slot_skill", [
        "................",
        ".kkkkkkkkkkkkkk.",
        ".kjjjjjjjjjjjjl.",
        ".kjffffffffffml.",
        ".kjfffccccfffml.",
        ".kjffcffffcffml.",
        ".kjfcffddffcfml.",
        ".kjfcfdffdfcfml.",
        ".kjfcfdffdfcfml.",
        ".kjfcffddffcfml.",
        ".kjffcffffcffml.",
        ".kjfffccccfffml.",
        ".kjffffffffffml.",
        ".kjmmmmmmmmmmml.",
        ".klllllllllllll.",
        "................",
    ], k, "Empty skill slot: a recessed ink well (shadowed top-left inner wall, lit bottom-right lip) holding two\n"
          "faint engraved resonance rings.", noline=""))

    k = {"1": "gold.5", "2": "gold.4", "3": "gold.3", "4": "gold.2", "5": "gold.1"}
    out.append(Icon("gui/socket_empty", [
        ".......11.......",
        "......1112......",
        ".....11..23.....",
        "....11....23....",
        "...11......33...",
        "..11........33..",
        ".11..........34.",
        "112..........344",
        "223..........445",
        ".23..........45.",
        "..23........45..",
        "...23......45...",
        "....33....45....",
        ".....34..45.....",
        "......3445......",
        ".......45.......",
    ], k, "Open gem socket: a 2 px gold rhombus bezel shaded by face (upper-left face lit, upper-right and\n"
          "lower-left base, lower-right shadow - ART §3), centre left transparent so the socket under it shows."))

    def tower(crystal, glow, halo=False, dead=False):
        rows = [
            "................",
            ".......12.......",
            "......1223......",
            "......1223......",
            ".....12aa33.....",
            ".....1abbc3.....",
            ".....12bc33.....",
            ".....12cd33.....",
            ".....122333.....",
            ".....122334.....",
            ".....122334.....",
            "....11223334....",
            "...1112233344...",
            "...2222333444...",
            "................",
            "................",
        ]
        if halo:
            rows = rows[1:] + ["................"]
            rows[9] = ".hh..1223334.ii."
            rows[10] = "h...11223334...i"
            rows[11] = "h..1112233344..i"
            rows[12] = ".h.2222333444.i."
            rows[13] = "..hhhh....iiii.."
            rows[14] = "......jjjj......"
        return rows

    kc = dict(STONE, a="cyan.5", b="cyan.4", c="cyan.3", d="cyan.2")
    out.append(Icon("gui/waystone", tower(True, True), kc,
                    "Attuned waystone: a little stone obelisk on a stepped plinth, a resonance crystal glowing in its face."))
    kh = dict(kc, h="gold.5", i="gold.3", j="gold.2")
    out.append(Icon("gui/waystone_current", tower(True, True, halo=True), kh,
                    "Current waystone: the attuned obelisk standing inside a gold halo ring (you are here).",
                    noline="hij"))
    kd = {"1": "ash.3", "2": "ash.2", "3": "ash.1", "4": "ash.0", "a": "ink.5", "b": "ink.4", "c": "ink.3", "d": "ink.2"}
    out.append(Icon("gui/waystone_locked", tower(False, False), kd,
                    "Unattuned waystone: the same obelisk in cold grey, its crystal dark and lifeless."))

    # ------------------------------------------------------------------------------------- zone heads
    k = {"1": "parch.5", "2": "parch.4", "3": "parch.3", "r": "hp.2", "s": "hp.1", "y": "lightning.2",
         "z": "lightning.1", "g": "gold.4", "h": "gold.2", "u": "steel.2", "v": "steel.1", "w": "mp.1", "x": "mp.0"}
    out.append(Icon("gui/zone/lumen_harbor", [
        "................",
        ".......ss.......",
        "zz...yyyyyy...zz",
        "..z..yyyyyy..z..",
        ".......gh.......",
        "......1223......",
        "......rrrs......",
        "......1223......",
        ".....12233......",
        ".....rrrrs......",
        ".....122233.....",
        "....1222233.....",
        "....rrrrrrs.....",
        "...uuuuuuuuvv...",
        ".wwwwwwwwwwwwxx.",
        "................",
    ], k, "Lumen Harbor: the red-banded white lighthouse on its harbour wall, lamp blazing with two beams,\n"
          "dark sea at its foot.", noline="z"))

    k = {"1": "gold.5", "2": "gold.4", "3": "gold.3", "4": "gold.2", "s": "parch.3", "c": "cyan.3", "d": "cyan.2"}
    out.append(Icon("gui/zone/whispering_fields", [
        "........1.......",
        ".......1..1.....",
        "......12.12.....",
        "......2312......",
        ".....1.23.3.....",
        ".....12.23......",
        "......2312......",
        ".....1.23.3.....",
        ".....12.23......",
        "......2312......",
        ".......23.......",
        "c......s........",
        ".d....s.....c...",
        "..d..s.....d....",
        "....s...........",
        "...s............",
    ], k, "Whispering Fields: a ripe wheat ear with paired grains and awns on a bending stalk, two cyan wind\n"
          "strokes singing past.", noline="cds"))

    k = {"1": "rust.3", "2": "rust.2", "3": "rust.1", "4": "rust.0", "b": "bronze.3", "c": "bronze.2"}
    out.append(Icon("gui/zone/rustwood", [
        "................",
        ".......1........",
        "......121.......",
        "....1.122.2.....",
        "....11122233....",
        "...1.122b223.3..",
        "...112222b2333..",
        "..1.122b22b33.3.",
        "..11222b2b23333.",
        "...1222bb233.4..",
        "..1.222b22333...",
        "...1222b2333.4..",
        "....2.2b33.3....",
        "......b.........",
        ".....c..........",
        "....c...........",
    ], k, "Rustwood: a rust-iron leaf whose serrated edge is a row of cog teeth, bronze midrib and stem."))

    k = {"1": "parch.5", "2": "parch.4", "3": "parch.3", "4": "parch.2", "a": "frost.2", "b": "frost.1",
         "c": "cyan.3", "w": "physical.2", "y": "lightning.2", "z": "lightning.1"}
    out.append(Icon("gui/zone/glass_dunes", [
        "................",
        "..........zyz...",
        "..........yyy...",
        "..........zyz...",
        "................",
        "................",
        "......aw........",
        ".....abbb.......",
        "....abbccc..ab..",
        "...1222233.abbc.",
        "..12222333abbbcc",
        ".122222333122234",
        "1222222333122233",
        "2222223333222333",
        "3333334444333444",
        "................",
    ][:16], k, "Glass Dunes: two dunes whose crests have fused into sky glass, a white sun above.", noline="yz"))

    k = {"1": "frost.2", "2": "frost.1", "3": "frost.0", "4": "cyan.2", "w": "physical.2", "s": "steel.3",
         "t": "steel.2", "u": "steel.1", "k": "ink.2"}
    out.append(Icon("gui/zone/hushed_tundra", [
        "................",
        ".......st.......",
        "......s..t......",
        ".......tu.......",
        "......stuu......",
        ".....1w2223.....",
        ".....122233.....",
        ".....122233.....",
        "....11222333....",
        "...1122222333...",
        "...1222222334...",
        "..11222222333...",
        "..12222222334...",
        "..2.3.k2.3.3....",
        "....3...3...4...",
        "........3.......",
    ], k, "Hushed Tundra: a bell sheathed in clear ice hanging from its steel crown, icicles where its voice\n"
          "should be."))

    k = {"1": "ash.4", "2": "ash.3", "3": "ash.2", "4": "ash.1", "x": "fire.2", "y": "fire.1", "w": "wood.2",
         "v": "wood.1", "m": "xp.1", "n": "xp.0"}
    out.append(Icon("gui/zone/ashen_mire", [
        "................",
        "...12.......x...",
        "...23...12......",
        "...23..123......",
        "...23..233...12.",
        "...3...33...123.",
        "...w...3w...233.",
        "...w...w....33..",
        "..w....w....w...",
        "..w...w.....w...",
        "..w...w....w....",
        ".mnnmnmnnmnnmn..",
        "..nmnnmnnmnnm...",
        "................",
        "................",
        "................",
    ], k, "Ashen Mire: three ash-crusted cattail reeds leaning out of black bog water, one ember drifting.",
                    noline="x"))

    k = {"1": "vio.3", "2": "vio.2", "3": "vio.1", "4": "vio.0", "e": "parch.5", "f": "parch.4", "i": "void.2",
         "j": "void.1", "p": "ink.0", "c": "vio.4"}
    out.append(Icon("gui/zone/hollow_deep", [
        "................",
        "................",
        "..1.....1....1..",
        "...1...1....1...",
        "....1223333.....",
        "...12eeeeff3....",
        "..12eeijjeff3...",
        ".12eeijppjeff3..",
        ".22eeijppjeff33.",
        "..23eeijjeff34..",
        "...23eeeeff34...",
        "....2333344.....",
        "...3...3....3...",
        "..3.....3....3..",
        "................",
        "................",
    ], k, "Hollow Deep: a staring abyss eye (violet iris, black pupil) in a ring of void flesh, tendrils reaching\n"
          "above and below."))

    k = {"1": "ash.4", "2": "ash.3", "3": "ash.2", "4": "ash.1", "g": "gold.5", "h": "gold.4", "i": "gold.3",
         "j": "gold.2", "k": "ink.1", "v": "vio.3"}
    out.append(Icon("gui/zone/fallen_belfry", [
        "................",
        ".......1........",
        "......12...1....",
        ".....122..12....",
        ".....1223.23....",
        "....12kk2233....",
        "....12kgh233....",
        "....12ghhi33....",
        "....12ghij33....",
        "....1kkikkk3....",
        "....1223.233....",
        "....122...33....",
        "...112.....34...",
        "..11..vv.v...4..",
        "...vv....vv.....",
        "................",
    ], k, "Fallen Belfry: a ruined stone bell tower, its spire snapped in two, the gold bell still hanging in the\n"
          "dark arch, violet rubble drifting off a floating island edge."))
    return out
