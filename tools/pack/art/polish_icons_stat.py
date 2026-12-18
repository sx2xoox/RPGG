"""gui/stat/* - character sheet stat tiles (docs/modules/ui.md §art, tutorial.md §8.1). Same motifs as the inline
icon.stat.* glyphs: strength = gauntlet fist, dexterity = feather, intelligence = blue book (+ crystal),
vitality = heart (+ leaf), spirit = bell ringing cyan arcs; groups: offense = sword, defense = shield,
resources = heart and mana drop, elements = flame and frost shard, utility = boot, progress = xp flask."""


def feather(lit, mid, dark, stem):
    """Diagonal feather (tip top-right, quill bottom-left) as rows."""
    g = [["."] * 16 for _ in range(16)]
    widths = {1: (0, 1), 2: (1, 1), 3: (2, 2), 4: (2, 2), 5: (3, 2), 6: (3, 3), 7: (3, 3), 8: (3, 2), 9: (2, 2),
              10: (2, 1), 11: (1, 1), 12: (0, 0)}
    for y in range(1, 13):
        x = 14 - y
        g[y][x] = stem
        a, b = widths[y]
        for k in range(1, a + 1):
            g[y][x - k] = lit if k < a else mid
        for k in range(1, b + 1):
            if 0 <= x + k < 16:
                g[y][x + k] = dark if k == b else mid
    g[8][14 - 8 - 2] = "."            # notch in the leading vane
    g[12][1] = stem
    g[13][0] = "."
    g[13][1] = "*"
    return ["".join(r) for r in g]


def icons(add, K):
    PARCH, GOLD, STEEL, RED, CYAN, WOOD = K["PARCH"], K["GOLD"], K["STEEL"], K["RED"], K["CYAN"], K["WOOD"]
    HP = {"H": "hp.3", "A": "hp.2", "B": "hp.1", "C": "hp.0"}
    MP = {"M": "mp.3", "m": "mp.2", "N": "mp.1", "n": "mp.0"}
    XP = {"X": "xp.3", "Y": "xp.2", "Z": "xp.1", "j": "xp.0"}

    add("stat/strength", [
        "",
        "",
        "....WWsWWsWWs...",
        "...WWWsWWsWWss..",
        "...WSSsWSsWSssz.",
        "...WSSsWSsWSssz.",
        "..WWWWWWWSsSSsz.",
        "..WSSSSSSWsSSsz.",
        "..zsssssSSSSssz.",
        "...WSSSSSSSSsz..",
        "....zSSSSSSsz...",
        "....AAAAAAAAB...",
        "....AdABBdBBC...",
        "....ABBBBBBBC...",
        "....CCCCCCCCC...",
    ], dict(STEEL, **RED, **GOLD),
        "Strength: a clenched steel gauntlet, four finger plates over a thumb, on a riveted red leather cuff.")

    add("stat/dexterity", feather("X", "Y", "Z", "p"), dict(XP, **PARCH),
        "Dexterity: a long green feather on the diagonal, parchment quill, a notch cut in the leading vane.")

    add("stat/intelligence", [
        "",
        ".......Ee.......",
        "......EEef......",
        "......Eeff......",
        ".......ff.......",
        "..PP........Pq..",
        ".PPPPq....qPPPr.",
        ".PlllPPqqPPlllr.",
        ".PPPPPPqqPPPPPr.",
        ".PlllPPqqPPlllr.",
        ".PPPPPPqqPPPPqr.",
        ".PPPPPPqqPPPqqr.",
        ".mmmmmmmNNNNNNN.",
        "..mmmmmmNNNNNn..",
    ], dict(PARCH, **MP, **CYAN),
        "Intelligence: an open book with blue boards, lines of script on both pages, a small cyan crystal\n"
        "floating over the gutter.")

    add("stat/vitality", [
        "",
        "...........XY...",
        "..........XYZ...",
        "...HHA...AZB....",
        "..HPHAA.AABBB...",
        ".HHAAAAAAAABBC..",
        ".HAAAAAAAAABBC..",
        ".AAAAAAAAABBBC..",
        "..AAAAAAABBBC...",
        "...AAAAABBBC....",
        "....AAABBBC.....",
        ".....ABBBC......",
        "......BBC.......",
        ".......C........",
    ], dict(HP, **XP, P="parch.5"),
        "Vitality: a crimson heart, lit on the upper left lobe, a green leaf sprouting from the right lobe.")

    add("stat/spirit", [
        "",
        ".......kk.......",
        "......k..k......",
        "......gGgd......",
        ".f...gGGgdD...f.",
        "f.e..gGggdD..e.f",
        "f.e.gGgggddD.e.f",
        "f.e.gGgggddD.e.f",
        ".f.gGggggdddD.f.",
        "...dddddddddDk..",
        "......kDk.......",
        ".......k........",
    ], dict(GOLD, e="cyan.4", f="cyan.2"),
        "Spirit: a small gold bell with two cyan resonance arcs on each side.", noline="ef")

    add("stat/offense", [
        "",
        ".............W..",
        "............WWs.",
        "...........WWs..",
        "..........WWs...",
        ".........WWs....",
        "........WWs.....",
        "...dk..WWs......",
        "....dkWWs.......",
        ".....dWs........",
        "......Ddk.......",
        ".....AB.dk......",
        "....AB...dk.....",
        "...dB...........",
        "..dd............",
    ], dict(STEEL, **GOLD, **RED),
        "Offense: a straight sword on the diagonal, point up-right, gold cross-guard, red-wrapped grip, gold pommel.")

    add("stat/defense", [
        "",
        "..dddddddddddk..",
        "..dWWWWWWWSSsk..",
        "..dWSSSSSSSSsk..",
        "..dWSSSggSSSsk..",
        "..dWSSgGGdSSsk..",
        "..dWSSgGddSSsk..",
        "..dWSSSddSSSsk..",
        "...dWSSSSSSsk...",
        "...dWSSSSSSsk...",
        "....dWSSSSsk....",
        ".....dWSSsk.....",
        "......dWsk......",
        ".......dk.......",
    ], dict(STEEL, **GOLD),
        "Defense: a heater shield, steel field with a gold rim and a domed gold boss.")

    add("stat/resources", [
        "",
        "...........M....",
        "..........Mmm...",
        "..HHA.AAB.MmN...",
        ".HPHAAAABMmmmN..",
        ".HAAAAAABMmmmNn.",
        ".AAAAAAABMmmNNn.",
        "..AAAAAB.MmNNn..",
        "...AAAB...Nnn...",
        "....AB..........",
        ".....C..........",
    ], dict(HP, **MP, P="parch.5"),
        "Resources: a red heart and a blue mana drop side by side (health and mana).")

    add("stat/elements", [
        "",
        "...b........X...",
        "...bab.....XXY..",
        "..baab....XXYZ..",
        "..baacb..XXYZZ..",
        ".baaacb..XYYZj..",
        ".baaaccb..YZj...",
        "bbaacccb..Zj....",
        "baaacccb...j....",
        ".bacccb.........",
        "..bbbb..........",
    ], {"a": "fire.2", "b": "fire.1", "c": "fire.0", "X": "frost.2", "Y": "frost.2", "Z": "frost.1", "j": "frost.0"},
        "Elements: a flame and a frost shard.")

    add("stat/utility", [
        "",
        "................",
        ".....hhhh.......",
        ".....hHHh.......",
        ".....hHhh.......",
        ".....hHhhd......",
        ".....hHhh.......",
        ".....hHhhh......",
        "....hHHhhhhh....",
        "....hHhhhhhhhh..",
        "....hhhhhhhhhhh.",
        "....yyyyyyyyyyy.",
    ], {"H": "leather.3", "h": "leather.2", "y": "leather.0", "d": "gold.3"},
        "Utility: a leather travelling boot with a brass buckle.")

    add("stat/progress", [
        "",
        "......wwww......",
        "......wxxx......",
        ".......qq.......",
        ".......qq.......",
        "......qPPq......",
        ".....qPXYYq.....",
        "....qPXYYYZq....",
        "....qXYYYYZq....",
        "....qYYYYZZq....",
        "....qYYYZZZq....",
        ".....qZZZZq.....",
        "......qqqq......",
    ], dict(XP, **PARCH, **WOOD),
        "Progress: a corked flask of green experience, glass rim catching the light.")
