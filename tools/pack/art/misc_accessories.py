"""Accessories (accessory/ring_<band>, accessory/amulet_<band>) and relics (relic/relic_<band>).

Rings share one band skeleton (12 px ellipse, thin back edge, 2-3 px front face, transparent hole) so the
family reads at 1x; the band material and the setting carry the zone theme. Amulets share the V of the
chain/cord (from the top corners to a bail at x 7-8) and a pendant hanging in rows 6-15. Relics are
free-standing curios, one silhouette per zone, drawn bigger (12-14 px).

Content names (plugin/src/main/resources/content/items/accessories.yml):
  ring    fields 구리 반지 | rustwood 톱니 반지 | dunes 유리 구슬 반지 | tundra 서리꽃 반지 | mire 잿불 반지 |
          deep 심연 진주 반지 | belfry 기사단 인장 반지 | resonant 공명편 반지
  amulet  바람 부적 | 쇠도토리 목걸이 | 모래시계 목걸이 | 고드름 목걸이 | 재 묻은 성물함 | 사제의 묵주 |
          종지기 명패 목걸이 | 관문 열쇠 목걸이
  relic   노래하는 조개껍데기 | 녹슨 태엽 | 프리즘 렌즈 | 얼어붙은 음표 | 그을린 종추 | 소리 먹는 돌 |
          입 막은 종 | 균열 나침반
"""
from __future__ import annotations


def ov(base, top):
    top = list(top) + ["................"] * (16 - len(top))
    return ["".join(t if t != "." else b for b, t in zip(br, tr)) for br, tr in zip(base, top)]


def ramp(r, hi=None, offset=0):
    k = {"1": f"{r}.{3 + offset}", "2": f"{r}.{2 + offset}", "3": f"{r}.{1 + offset}", "4": f"{r}.{0 + offset}"}
    if hi:
        k["h"] = hi
    return k


# ------------------------------------------------------------------------------------------- rings
# 1 lit .. 4 dark band ramp, h = one specular pixel on the lit front-left.
BAND = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "......2233......",
    "....12....34....",
    "...12......34...",
    "..12........34..",
    "..12........34..",
    "..h12......344..",
    "...1122223344...",
    "....22223333....",
    "......3344......",
    "................",
    "................",
]


def rings(Icon):
    out = []

    k = ramp("bronze", "gold.5")
    k.update({"a": "xp.3", "b": "xp.2", "c": "xp.1", "x": "uncommon.3", "y": "uncommon.2", "z": "uncommon.1",
              "w": "uncommon.3", "5": "bronze.3", "6": "bronze.2", "7": "bronze.1"})
    out.append(Icon("accessory/ring_fields", ov(BAND, [
        "................",
        "................",
        "................",
        "......6556......",
        "....a5xyyz6.....",
        "...ab6yzzz7bc...",
        "....b.6777.c....",
    ]), k, "Field copper ring: plain copper band, low copper bezel with a green field-glass bead, two song-grass\n"
            "leaves tucked against the bezel."))

    k = ramp("rust", "rust.3")
    k.update({"5": "steel.3", "6": "steel.2", "7": "steel.1", "k": "ink.0", "r": "bronze.2"})
    out.append(Icon("accessory/ring_rustwood", ov(BAND, [
        "......5.6.......",
        ".....555667.....",
        "....556..667....",
        "...556.kk.677...",
        "....56....77....",
        ".....566777.....",
        "......6.7.......",
        "................",
        "................",
        "................",
        "................",
        "........r.......",
    ]), k, "Cog ring: rust-iron band with a bronze rivet, an eight-tooth steel gear (dark hub) as the setting."))

    k = ramp("gold", "gold.5")
    k.update({"a": "frost.2", "b": "frost.1", "c": "cyan.3", "d": "cyan.2", "s": "lightning.1", "t": "hp.3",
              "5": "gold.4", "6": "gold.3", "7": "gold.2"})
    out.append(Icon("accessory/ring_dunes", ov(BAND, [
        ".......ab.......",
        "......aabc......",
        "......abcd......",
        "......abcs......",
        "......abct......",
        ".....5abcd6.....",
        ".....5666776....",
    ]), k, "Prism ring: brass band, two brass claws holding a tall sky-glass prism; spectral pixels (yellow, rose)\n"
            "split on its shaded face."))

    k = ramp("steel", "steel.3")
    k.update({"a": "frost.2", "b": "frost.1", "c": "frost.0", "w": "physical.2", "5": "steel.3", "6": "steel.2"})
    out.append(Icon("accessory/ring_tundra", ov(BAND, [
        "................",
        ".......a........",
        ".....a.ab.b.....",
        "......abbc......",
        "....aabwbbcc....",
        "......bbcc......",
        ".....b5cc6c.....",
    ]), k, "Frost-flower ring: cold steel band crowned with an eight-petal rime flower (white heart)."))

    k = ramp("ash", None, offset=1)
    k.update({"h": "ash.4", "a": "fire.2", "b": "fire.1", "c": "hp.2", "d": "hp.1", "e": "fire.1",
              "5": "ash.4", "6": "ash.3", "7": "ash.2"})
    rows = ov(BAND, [
        "................",
        "................",
        ".......ab.......",
        "....5.abbc.6....",
        "....56bccd76....",
        ".....5cdd77.....",
        "......5667......",
    ])
    rows[11] = "...1122e23344..."
    rows[12] = "....222e3333...."
    out.append(Icon("accessory/ring_mire", rows, k,
                    "Ember ring: soot-iron band split by one glowing seam, three soot claws gripping a live coal."))

    k = ramp("vio", "vio.4")
    k.update({"a": "void.2", "b": "void.1", "c": "vio.3", "d": "vio.2", "e": "vio.1", "5": "steel.2",
              "6": "steel.1", "7": "steel.0"})
    out.append(Icon("accessory/ring_deep", ov(BAND, [
        "................",
        "......5..6......",
        ".....5.ab.6.....",
        ".....5abcd6.....",
        ".....5bcde6.....",
        "......cdee......",
        "......5667......",
    ]), k, "Abyss ring: void-steel band, two hooked iron prongs closing over a black-violet void pearl."))

    k = ramp("gold", "gold.5", offset=-0)
    k.update({"1": "gold.3", "2": "gold.2", "3": "gold.1", "4": "gold.0", "h": "gold.5", "k": "ink.3",
              "a": "gold.5", "b": "gold.3", "5": "gold.5", "6": "gold.4", "7": "gold.2", "8": "gold.3"})
    out.append(Icon("accessory/ring_belfry", ov(BAND, [
        ".....566667.....",
        "....5kkkkkk7....",
        "....5kkaakk7....",
        "....5kaabbk7....",
        "....6kabbbk7....",
        "...6kaabbbbk7...",
        "...6kkkkbkkk7...",
        "....68877777....",
    ]), k, "Belfry signet: heavy gold band, black signet face engraved with the gold bell of the Order."))

    k = ramp("gold", "gold.5")
    k.update({"a": "cyan.5", "b": "cyan.4", "c": "cyan.3", "d": "cyan.2", "e": "cyan.3", "f": "cyan.2",
              "5": "gold.4", "6": "gold.3", "7": "gold.2"})
    out.append(Icon("accessory/ring_resonant", ov(BAND, [
        ".......ab.......",
        "......aabc......",
        "..e..abbccd..f..",
        ".e....bccd....f.",
        ".e....5cd6....f.",
        "..e...5667...f..",
    ]), k, "Resonant band: gold ring with a faceted resonance crystal and two outline-free echo arcs.", noline="ef"))
    return out


# ------------------------------------------------------------------------------------------ amulets
def amulets(Icon):
    out = []
    # chain: alternating link tones (c lit link / d dark link), no outline so the chain stays fine.
    k = {"c": "leather.3", "d": "leather.1", "1": "parch.5", "2": "parch.4", "3": "parch.3", "4": "parch.2",
         "s": "parch.1", "f": "ui.3", "g": "physical.0", "x": "uncommon.2"}
    out.append(Icon("accessory/amulet_fields", [
        "..c.........c...",
        "..d........d....",
        "...c......c.....",
        "...d......d.....",
        "....c....c......",
        ".....dx.xd......",
        "......1222......",
        ".....122223.....",
        "....12sss2s3....",
        "....122222s3....",
        "....12ssss23....",
        "....2s222233....",
        ".....233333.....",
        "......2334......",
        "........fg......",
        ".......fgg......",
    ], k, "Wind charm: leather cord with two green beads, a bone disc carved with three gust lines, a white\n"
          "feather tuft below.", noline="cdfg"))

    k = {"c": "rust.3", "d": "rust.1", "1": "bronze.3", "2": "bronze.2", "3": "bronze.1", "4": "bronze.0",
         "a": "rust.3", "b": "rust.2", "e": "rust.1", "f": "rust.0", "h": "steel.3"}
    out.append(Icon("accessory/amulet_rustwood", [
        "..c.........c...",
        "..d........d....",
        "...c......c.....",
        "...d......d.....",
        "....c....c......",
        ".....d..d.......",
        "......1223......",
        ".....112233.....",
        ".....233334.....",
        "......abbe......",
        ".....ahbbef.....",
        ".....abbbef.....",
        ".....abbeef.....",
        "......beef......",
        ".......ef.......",
        "................",
    ], k, "Rust-iron pendant: a rust chain and an iron acorn from the metal forest, latticed bronze cup, one\n"
          "steel glint where the rust has worn off.", noline="cd"))

    k = {"c": "gold.4", "d": "gold.2", "1": "gold.5", "2": "gold.4", "3": "gold.3", "4": "gold.2",
         "g": "frost.2", "h": "frost.1", "s": "parch.4", "t": "parch.3"}
    out.append(Icon("accessory/amulet_dunes", [
        "..c.........c...",
        "..d........d....",
        "...c......c.....",
        "...d......d.....",
        "....c....c......",
        ".....d..d.......",
        "......1234......",
        ".....122334.....",
        "......ghhh......",
        "......gsth......",
        ".......th.......",
        "......gtth......",
        "......ssst......",
        ".....122334.....",
        "......2334......",
        "................",
    ], k, "Hourglass necklace: gold chain, a brass-capped hourglass of sky glass with sand running from the top\n"
          "bulb to the heap below.", noline="cd"))

    k = {"c": "steel.3", "d": "steel.1", "1": "steel.3", "2": "steel.2", "a": "frost.2", "b": "frost.1",
         "e": "frost.0", "f": "cyan.2", "w": "physical.2"}
    out.append(Icon("accessory/amulet_tundra", [
        "..c.........c...",
        "..d........d....",
        "...c......c.....",
        "...d......d.....",
        "....c....c......",
        ".....d..d.......",
        "......122.......",
        ".......a........",
        "......aab.......",
        ".....aawbb......",
        ".....awabbe.....",
        "....aaabbbee....",
        "....abbbbeef....",
        ".....bbbeef.....",
        "......beef......",
        "................",
    ], k, "Ice-tear necklace: steel chain and bail, a clear frozen teardrop catching the light at its upper-left.",
                    noline="cd"))

    k = {"c": "ash.3", "d": "ash.1", "1": "gold.4", "2": "gold.3", "3": "gold.2", "a": "ash.4", "b": "ash.3",
         "e": "ash.2", "f": "ash.1", "x": "fire.2", "y": "fire.1", "z": "fire.0"}
    out.append(Icon("accessory/amulet_mire", [
        "..c.........c...",
        "..d........d....",
        "...c......c.....",
        "...d......d.....",
        "....c....c......",
        ".....d..d.......",
        ".......1........",
        "......122.......",
        ".....12223......",
        "....aabbbef.....",
        "....abxxyef.....",
        "....abxyzef.....",
        "....abyzzef.....",
        "....2222233.....",
        "................",
        "................",
    ], k, "Ash reliquary: soot chain, a little peaked-roof reliquary box with a gold roof and an ember-lit window.",
                    noline="cd"))

    k = {"c": "vio.2", "d": "vio.0", "1": "ash.3", "2": "ash.2", "3": "ash.1", "w": "parch.5", "e": "parch.4",
         "i": "vio.4", "j": "vio.3", "p": "ink.0", "g": "void.1"}
    out.append(Icon("accessory/amulet_deep", [
        "..c.........c...",
        "..d........d....",
        "...c......c.....",
        "...d......d.....",
        "....c....c......",
        ".....d..d.......",
        "......1223......",
        ".....1....3.....",
        "...12eewee33....",
        "..12eeijjee33...",
        "..1eeijppjee3...",
        "..12eejjjee33...",
        "...12eeeee33....",
        ".....2....3.....",
        "......2233......",
        "................",
    ], k, "Abyssal-eye necklace: violet chain, a dark iron almond frame around a staring eye (violet iris,\n"
          "black pupil).", noline="cd"))

    k = {"c": "gold.4", "d": "gold.2", "1": "gold.5", "2": "gold.4", "3": "gold.3", "4": "gold.2", "5": "gold.1",
         "r": "hp.3", "s": "hp.2", "t": "hp.1"}
    out.append(Icon("accessory/amulet_belfry", [
        "..c.........c...",
        "..d........d....",
        "...c......c.....",
        "...d......d.....",
        "....c....c......",
        ".....d..d.......",
        ".......12.......",
        "......1223......",
        ".....122334.....",
        ".....122r34.....",
        ".....12rst4.....",
        ".....122t34.....",
        "....11222334....",
        "...1122233344...",
        ".......45.......",
        "................",
    ], k, "Bell-heart necklace: gold chain, a little gold bell with a crimson heart-shaped gem set in its waist\n"
          "and the clapper showing at the mouth.", noline="cd"))

    k = {"c": "gold.4", "d": "gold.2", "1": "gold.5", "2": "gold.4", "3": "gold.3", "a": "cyan.5", "b": "cyan.4",
         "e": "cyan.3", "f": "cyan.2", "g": "cyan.1", "r": "cyan.3", "s": "cyan.2"}
    out.append(Icon("accessory/amulet_resonant", [
        "..c.........c...",
        "..d........d....",
        "...c......c.....",
        "...d......d.....",
        "....c....c......",
        ".....d..d.......",
        "......1223......",
        ".......ab.......",
        "......abbe......",
        "..r..abbeef..s..",
        ".r..1abeeff3..s.",
        ".r...beeffg...s.",
        "..r...effg...s..",
        ".......fg.......",
        "................",
        "................",
    ], k, "Resonant necklace: gold chain and cap, a long resonance crystal pendant between two echo arcs.",
                    noline="cdrs"))
    return out


# ------------------------------------------------------------------------------------------- relics
def relics(Icon):
    out = []
    k = {"1": "parch.5", "2": "parch.4", "3": "parch.3", "4": "parch.2", "5": "parch.1", "p": "cloth.3",
         "q": "cloth.2", "r": "cloth.1"}
    out.append(Icon("relic/relic_fields", [
        "................",
        "................",
        "......12222.....",
        "....112222333...",
        "...1225555333...",
        "..1225.....533..",
        "..125.1223.533..",
        "..125.2..3.533p.",
        "..125.2.53.53pq.",
        "..1225.553.53pq.",
        "...22555..533pqr",
        "...223333333pqr.",
        "....2333344pqr..",
        "......34444qr...",
        "................",
        "................",
    ], k, "Singing shell: a cream spiral seashell, the whorl groove winding into the centre, rosy aperture lip\n"
          "opening to the lower right."))

    k = {"1": "bronze.3", "2": "bronze.2", "3": "bronze.1", "4": "bronze.0", "a": "rust.3", "b": "rust.2",
         "c": "rust.1", "d": "rust.0", "k": "ink.0"}
    out.append(Icon("relic/relic_rustwood", [
        "................",
        "...1222...1222..",
        "..12k223.12k223.",
        "..122233.122233.",
        "...2333abb2333..",
        "......abbbc.....",
        "......abbbc.....",
        ".......bbc......",
        ".......abc......",
        ".......abc......",
        ".......abc......",
        "......aabcc.....",
        ".......bbc......",
        "......abbcd.....",
        ".......bcd......",
        "................",
    ], k, "Rusted winding key: bronze butterfly bow with two holes, a corroded shaft and notched bit, still\n"
          "turning very slowly."))

    k = {"1": "gold.5", "2": "gold.4", "3": "gold.3", "4": "gold.2", "5": "gold.1", "a": "frost.2",
         "b": "frost.1", "c": "cyan.3", "w": "physical.2", "r": "hp.3", "y": "lightning.1", "g": "xp.2",
         "v": "vio.4", "s": "cyan.4"}
    out.append(Icon("relic/relic_dunes", [
        "................",
        ".....12223......",
        "....12aaab33....",
        "...12awaabb34...",
        "...2awaabbbc4...",
        "..12aaabbbbc34..",
        "..2aaabbbbcc4...",
        "..2abbbbrygsv4..",
        "..3bbbbcc...4...",
        "...3bbbcc..4....",
        "...34cccc44.....",
        "....344444......",
        "......45........",
        ".....3445.......",
        "....234455......",
        "................",
    ], k, "Prism lens: a brass-ringed lens on a little stand; light enters at the top-left and leaves the lower\n"
          "right edge split into a seven-colour spectrum.", noline="rygsv"))

    k = {"a": "frost.2", "b": "frost.1", "c": "frost.0", "d": "cyan.2", "w": "physical.2", "n": "ink.1",
         "m": "mp.0"}
    out.append(Icon("relic/relic_tundra", [
        "................",
        "....aaaaaab.....",
        "...awaaaaabbb...",
        "..aaaabbbmnbbc..",
        "..aabbbbbmnnbc..",
        "..abbbwbbmbnnc..",
        "..abbbbabmbbbc..",
        "..abbbbbamcbbc..",
        "..abbbbbmbcbbc..",
        "..abbbmmmbbcbc..",
        "..abbmnnnbbbcc..",
        "..abbmnnmbbbcd..",
        "...bbbmmbbbcd...",
        "....bbbbbbccd...",
        ".....cccccdd....",
        "................",
    ], k, "Frozen note: a single eighth note (stem and flag) trapped in a chipped chunk of clear ice; two fracture\n"
          "lines and a glint on the lit face."))

    k = {"1": "ash.4", "2": "ash.3", "3": "ash.2", "4": "ash.1", "5": "ash.0", "x": "fire.2", "y": "fire.1",
         "k": "ink.0"}
    out.append(Icon("relic/relic_mire", [
        "................",
        "..12............",
        ".1k23...........",
        ".2k34...........",
        "..345...........",
        "....23..........",
        ".....23.........",
        "......1223......",
        ".....122334.....",
        ".....12xx334....",
        "......223x34....",
        "......233xy45...",
        ".......344y5....",
        "........4455....",
        "................",
        "................",
    ], k, "Scorched clapper: the soot-black tongue of a drowned bell lying diagonally - hanging eye, shank and\n"
          "heavy bob split by one glowing ember crack."))

    k = {"a": "void.2", "b": "void.1", "c": "vio.3", "d": "vio.2", "e": "vio.1", "f": "vio.0", "k": "ink.0",
         "g": "vio.4"}
    out.append(Icon("relic/relic_deep", [
        "................",
        ".........a......",
        "........abd.....",
        ".......abcde....",
        "......abckde....",
        ".....abcckdef...",
        "....abccckdef...",
        "...abcckkkdef...",
        "...bcckkkddef...",
        "....cckkddeef...",
        "....dckddeeff...",
        ".....dddeeff....",
        "......deeff.....",
        ".......eff......",
        "........f.......",
        "................",
    ], k, "Void fragment: a jagged black-violet shard with a hollow dark heart and a lit violet edge."))

    k = {"1": "gold.5", "2": "gold.4", "3": "gold.3", "4": "gold.2", "5": "gold.1", "s": "steel.3", "t": "steel.2",
         "u": "steel.1", "v": "vio.4", "w": "vio.3", "x": "vio.2", "k": "ink.3"}
    out.append(Icon("relic/relic_belfry", [
        "................",
        ".......12.......",
        "......1223......",
        "......2334......",
        ".....s2tt4u.....",
        "....1st22tu4....",
        "....12svwut4....",
        "....1tvwwxu4....",
        "....1uwxxxt4....",
        "...12tuxxut45...",
        "...1us2222tu5...",
        "...12222333345..",
        "......kkkk......",
        "................",
        "................",
        "................",
    ], k, "Order of Hush relic: a gold hand-bell bound shut with steel chains crossing at a violet wax seal -\n"
          "the silenced bell of the Order."))

    k = {"1": "gold.5", "2": "gold.4", "3": "gold.3", "4": "gold.2", "a": "cyan.5", "b": "cyan.4", "c": "cyan.3",
         "d": "cyan.2", "e": "cyan.1", "r": "cyan.3", "s": "cyan.2"}
    out.append(Icon("relic/relic_resonant", [
        "................",
        "......1223......",
        "....12....34....",
        "...1...ab...4...",
        "..1...abbc...4..",
        "..2..abbccd..4..",
        ".12.abbcccde.34.",
        ".2..bbcccdde..4.",
        ".2...cccdde...4.",
        "..2...cdde...4..",
        "..3....de....4..",
        "...3........4...",
        "....33....44....",
        "......3344......",
        "................",
        "................",
    ], k, "Resonant core: a glowing resonance heart floating inside a gold gyroscope ring."))
    return out


def icons(Icon):
    return rings(Icon) + amulets(Icon) + relics(Icon)
