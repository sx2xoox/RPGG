"""Mob equipment and projectile drawings (batch mob-visuals, docs/modules/mob.md 9.2).

Every hand-held piece is a 16x16 item in the vanilla hand-held frame: grip at the bottom-left, tip at the top-right.
Geometry is placed in the diagonal frame d = x - y (along the weapon, grows toward the tip) and t = x + y (across:
low t = the upper-left edge that faces the top-left light, high t = the lower-right edge in shadow), then the
drawings are hand-touched pixel by pixel. Projectiles are flat billboards (ItemDisplay 0.6x, CENTER billboard,
brightness 15): front silhouette only, no ink outline (they are light sources), each element with its own shape.

Zone material language follows docs/ART.md (band tables of the weapon / armor batches):
    fields   - honest iron, ash wood, rope, bronze, cheap cloth (bandits)
    rustwood - corroded iron (rust ramp), saw teeth, bronze
    dunes    - sea glass (frost ramp) + brass (gold) + sand cloth
    tundra   - cold steel + white frost rims + navy grip
    mire     - soot (ash ramp) + ember (fire) + rope
    belfry   - black iron + engraved gold bell motifs (Order of Hush), violet seal = dissonance
"""
from __future__ import annotations

from wpn_canvas import Canvas


def _canvas(keys):
    c = Canvas(dict(keys))
    return c


def _rows(c: Canvas):
    return ["".join(k if k else "." for k in row) for row in c.px]


def put(c: Canvas, block: list[str], x0=0, y0=0):
    """Stamps hand-drawn rows: '.' keeps, '_' clears, other keys set."""
    for dy, row in enumerate(block):
        for dx, ch in enumerate(row):
            if ch == ".":
                continue
            c.set(x0 + dx, y0 + dy, None if ch == "_" else ch)


# ---------------------------------------------------------------------------------------------- fields
def bandit_dagger():
    keys = {"A": "steel.3", "B": "steel.2", "C": "steel.1", "r": "rust.2", "R": "rust.1",
            "g": "bronze.3", "G": "bronze.2", "h": "bronze.1", "W": "cloth.1", "w": "cloth.2", "p": "steel.2",
            "P": "steel.1"}
    # short blade whose tip bends up (curved), rust bloom on the spine near the base, bronze guard, cloth grip
    return keys, [
        "................",
        ".............A..",
        "............AB..",
        "............ABC.",
        "...........ABC..",
        "..........ABBC..",
        ".........ABrC...",
        "........ABrR....",
        ".......ABRC.....",
        ".....gGABC......",
        "......Gh........",
        ".....wW.........",
        "....Ww..........",
        "...wW...........",
        "..pP............",
        "................",
    ]


def bandit_cleaver():
    keys = {"A": "steel.3", "B": "steel.2", "C": "steel.1", "D": "steel.0", "r": "rust.2", "R": "rust.1",
            "w": "wood.3", "W": "wood.2", "X": "wood.1", "l": "leather.2", "L": "leather.1"}
    # butcher's cleaver head beside the top of a long ash haft: edge to the upper-left with a bite out of it
    return keys, [
        "................",
        "................",
        ".......AA.......",
        "......ABBC.wW...",
        ".....A.BBCwWX...",
        "....ABBBrDwX....",
        "....ABBBCRX.....",
        ".....ABCDwX.....",
        "......CDwX......",
        "......DwX.......",
        ".....wWX........",
        "....wWX.........",
        "...lLX..........",
        "..lLL...........",
        ".wLX............",
        ".WX.............",
    ]


def bran_cleaver():
    keys = {"A": "steel.3", "B": "steel.2", "C": "steel.1", "D": "steel.0", "k": "ink.2", "g": "gold.4",
            "G": "gold.2", "h": "hp.2", "H": "hp.1", "j": "hp.0", "l": "leather.2", "L": "leather.1"}
    # two-handed kitchen cleaver: broad 45-degree slab with a squared tip and a hanging hole, black bolster,
    # gold rivet pair, leather grip, red rag knotted under the bolster
    return keys, [
        "................",
        "...........A....",
        "..........ABB...",
        ".........ABBBC..",
        "........ABBBBkC.",
        ".......ABBBBBCD.",
        "......ABBBBBCD..",
        ".....ABBBBBCD...",
        "....ABBBBBCD....",
        "....DgBBBCD.....",
        ".....DGBCD......",
        "....lLDCD.......",
        "...lLLhD........",
        "..lLL.Hh........",
        ".CD....jH.......",
        "........j.......",
    ]


def thrown_knife():
    keys = {"A": "steel.3", "B": "steel.2", "C": "steel.1", "W": "cloth.1", "w": "cloth.2", "r": "steel.2",
            "R": "steel.1"}
    # leaf blade, cloth-wrapped grip, ring pommel: reads billboarded at 0.6 block
    return keys, [
        "................",
        "..............A.",
        ".............AC.",
        "............ABC.",
        "...........ABBC.",
        "..........ABBC..",
        ".........ABBC...",
        "........ABBC....",
        ".......ABC......",
        "......wW........",
        ".....Ww.........",
        "....wW..........",
        "...rR...........",
        "..r.R...........",
        "..RR............",
        "................",
    ]


# ---------------------------------------------------------------------------------------------- rustwood
def rust_greataxe():
    keys = {"s": "steel.3", "S": "steel.2", "b": "rust.3", "B": "rust.2", "C": "rust.1", "D": "rust.0", "E": "ink.2",
            "w": "wood.2", "W": "wood.1", "X": "wood.0", "q": "bronze.2", "Q": "bronze.1"}
    # bearded felling head of corroded iron; a two-tone honed bevel whose edge is a saw (teeth alternate x 3 / 4)
    return keys, [
        "................",
        ".....sSb........",
        "....sSbBBC......",
        "...sSBBBBCDEwWX.",
        "....sSBBCCDwWX..",
        "...sSBBCCDwWX...",
        "....sSBCCwWX....",
        "...sSCCDwWX.....",
        "....sSDwWX......",
        ".....swWX.......",
        ".....wWX........",
        "....qqQ.........",
        "...wWX..........",
        "..wWX...........",
        ".wWX............",
        "................",
    ]


# ---------------------------------------------------------------------------------------------- dunes
BOW_KEYS = {"A": "frost.2", "B": "frost.1", "C": "frost.0", "D": "mp.1", "y": "common.3",
            "g": "gold.4", "G": "gold.2", "s": "parch.5", "f": "wood.3", "F": "wood.2",
            "t": "steel.3", "T": "steel.2", "e": "parch.4", "E": "parch.2"}

def _bow_frame(pull):
    """Glass recurve in the vanilla bow frame; pull = 0 rest, 1..3 draw states (string + arrow)."""
    keys = dict(BOW_KEYS)
    # limb pixels (upper limb toward the top-right, lower limb toward the bottom-left, belly to the upper-left)
    limb = [
        "................",
        "...........yAAB.",
        "........yAABBCD.",
        "......yABBC..CD.",
        ".....ABBC.....D.",
        "....ABC.........",
        "...ABC..........",
        "...ABC..........",
        "..ABC...........",
        "..ggG...........",
        "..gGG...........",
        ".ABC............",
        ".ABC............",
        ".BC.............",
        ".CD.............",
        "................",
    ]
    c = _canvas(keys)
    put(c, limb)
    # string from the upper nock (14,4) to the lower nock (4,14); drawn states pull its vertex toward the
    # bottom-right (vanilla bow frame) and lay the arrow along x = y with the head toward the top-left
    back = {0: 0, 1: 1, 2: 2, 3: 3}[pull]
    nock_top, nock_bot = (14, 4), (3, 14)
    n = 9 + back
    c.line(nock_top[0], nock_top[1], n, n, "s")
    c.line(n, n, nock_bot[0], nock_bot[1], "s")
    if pull:
        for i in range(n - 8, n):
            c.set(i, i, "f" if i % 2 else "F")
        c.set(n - 9, n - 9, "t")
        c.set(n - 8, n - 9, "T")
        c.set(n - 9, n - 8, "T")
        c.set(n - 1, n - 2, "e")
        c.set(n - 2, n - 1, "E")
    return c


# ---------------------------------------------------------------------------------------------- tundra
def hushed_blade():
    keys = {"f": "common.3", "A": "frost.2", "B": "steel.3", "C": "steel.2", "g": "steel.3", "G": "steel.1",
            "n": "mp.1", "N": "mp.0", "p": "frost.1", "P": "frost.0"}
    # longsword: hoarfrost along the lit edge (white runs), cold steel, steel cross guard, navy grip, frost pommel
    return keys, [
        "................",
        ".............fB.",
        "............fBC.",
        "...........fBC..",
        "..........ABC...",
        ".........ABC....",
        "........fBC.....",
        "....g..fBC......",
        "....GgABC.......",
        ".....Gg.........",
        "....nNGg........",
        "...nN..Gg.......",
        "..nN............",
        ".pP.............",
        ".P..............",
        "................",
    ]


def hushed_greatsword():
    keys = {"f": "common.3", "A": "frost.2", "B": "steel.3", "C": "steel.2", "D": "steel.1", "g": "steel.3",
            "G": "steel.1", "p": "frost.1", "P": "frost.0", "n": "mp.1", "N": "mp.0"}
    # frost-steel greatsword: four-pixel blade, long guard with a frost bell inlay at the cross, navy grip
    return keys, [
        "................",
        ".............f..",
        "............fC..",
        "...........fBpD.",
        "..........ABpD..",
        ".........ABpD...",
        "...g....fBpD....",
        "...Gg..fBpD.....",
        "....GgABCD......",
        ".....pP.........",
        "....nNGg........",
        "...nN..Gg.......",
        "..nN....G.......",
        ".pP.............",
        ".P..............",
        "................",
    ]


def orvin_blade():
    keys = {"A": "steel.3", "B": "steel.1", "C": "steel.0", "i": "frost.2", "I": "frost.1", "J": "frost.0",
            "v": "vio.3", "V": "vio.2", "g": "gold.4", "G": "gold.2"}
    # king's blade of dark steel; ice shards grow out of the spine, gold crown guard (raised tips), violet grip
    return keys, [
        "................",
        ".............AB.",
        "............ABC.",
        "...........ABCi.",
        "..........ABCiJ.",
        ".........ABC.J..",
        "........ABCiI...",
        "...g...ABCIJ....",
        "...Gg.ABC..J....",
        "....GiG.........",
        "....vVgg........",
        "...vV..gG.......",
        "..vV....G.......",
        ".gG.............",
        ".Gi.............",
        "................",
    ]


# ---------------------------------------------------------------------------------------------- mire
def bell_clapper():
    keys = {"a": "ash.4", "A": "ash.3", "B": "ash.2", "C": "ash.1", "D": "ash.0", "e": "fire.2", "E": "fire.1",
            "S": "steel.2", "T": "steel.1", "h": "wood.1", "H": "wood.0", "r": "parch.3", "R": "parch.1"}
    # a sooty iron bell clapper (teardrop, hang ring on top, ember crack) bolted onto a charred shaft, rope grip
    return keys, [
        "................",
        "............S...",
        "...........S.T..",
        "..........aAAT..",
        ".........aAABBC.",
        ".........AABeBC.",
        ".........ABBEBD.",
        ".........BBeCCD.",
        ".........CCCDD..",
        "........TTDD....",
        ".......hHT......",
        "......hH........",
        ".....hH.........",
        "....rR..........",
        "...Rr...........",
        "..hH............",
    ]


def ash_harpoon():
    keys = {"A": "ash.4", "B": "ash.3", "C": "ash.2", "D": "ash.1", "s": "steel.3", "S": "steel.2", "T": "steel.1",
            "r": "parch.3", "R": "parch.2", "q": "parch.1"}
    # long ash-grey shaft; barbed head (point + two back-hooked wings), steel socket, rope lashing + trailing loop
    return keys, [
        "................",
        ".............s..",
        "............sS..",
        "...........sST..",
        ".........ssST...",
        "........S.STsT..",
        ".........rTR..T.",
        "........rRq.....",
        ".......BDq......",
        "......BD.R......",
        ".....BD..q......",
        "....BD..........",
        "...BD...........",
        "..BD............",
        ".BD.............",
        ".C..............",
    ]


# ---------------------------------------------------------------------------------------------- belfry (Order of Hush)
HUSH = {"A": "steel.2", "B": "steel.1", "C": "steel.0", "D": "ink.2", "e": "steel.3", "g": "gold.4", "G": "gold.3",
        "h": "gold.2", "H": "gold.1", "w": "ink.4", "W": "ink.3", "X": "ink.2", "v": "vio.3", "V": "vio.2"}


def hush_axe():
    keys = dict(HUSH)
    # Order of Hush battle axe: bearded black-iron head, polished edge, engraved gold bell, back spike,
    # slim black haft with gold ferrules
    return keys, [
        "................",
        ".....eAA........",
        "....eABBC....wX.",
        "...eABgBCD..wX..",
        "...eAgGhCDDwX...",
        "...eAhhHCDwXBC..",
        "....eABCDwX.....",
        "....eACDwX......",
        ".....eDwX.......",
        "......wX........",
        ".....GH.........",
        "....wX..........",
        "...wX...........",
        "..wX............",
        ".GH.............",
        "................",
    ]


def executioner_axe():
    keys = dict(HUSH)
    keys.update({"k": "ink.5", "K": "ink.4", "l": "ink.6"})
    keys.update({"w": "wood.2", "W": "wood.1", "X": "wood.0"})
    c = _canvas(keys)
    c.diag(-14, 3, 15, 17, lambda d, t: "w" if t == 15 else "W" if t == 16 else "X")
    c.diag(-13, -13, 15, 17, "G")
    # half-moon blade: a crescent sweeping round the haft top on the upper-left, polished rim
    put(c, [
        "......eeA.......",
        "....eeABBB......",
        "...eABBBBC......",
        "..eABBhBC.......",
        "..eABBBC........",
        ".eABBBC.........",
        ".eABBC..........",
        ".eABC...........",
        "..eAC...........",
        "...eC...........",
    ], 0, 0)
    # socket where the crescent meets the haft
    put(c, ["CCD", "BCD", ".CD"], 9, 2)
    # black cloth knotted under the blade, two tails
    put(c, [
        "lk....",
        "kKk...",
        ".kKk..",
        "..k.K.",
        "..K..K",
    ], 7, 6)
    return c


def hush_halberd():
    keys = dict(HUSH)
    c = _canvas(keys)
    # long black pole with gold rings
    c.diag(-15, 9, 15, 16, lambda d, t: "w" if t == 15 else "X")
    for d in (-11, -3, 4):
        c.diag(d, d, 15, 16, "G")
    # top spike
    put(c, ["..e", ".eA", "eAB"], 12, 0)
    # axe blade on the upper-left, hook on the lower-right
    put(c, [
        ".....eA..",
        "...eeAB..",
        "..eABBB..",
        "..eABBC..",
        "...eBCC..",
        "....CC...",
    ], 5, 1)
    put(c, ["B.", "CB", ".C"], 13, 4)
    # gold bell hanging from the socket on a short chain
    put(c, [
        "h.",
        ".g",
        "gGh",
        "GGH",
    ], 11, 6)
    return c


# ---------------------------------------------------------------------------------------------- projectiles
def orb_lightning():
    keys = {"r": "lightning.2", "y": "lightning.1", "Y": "lightning.0", "c": "common.3", "w": "lightning.2",
            "h": "lightning.1@150"}
    # 8 px ball: bright 1 px rim all round, yellow body shading to dark gold lower-right inside the rim,
    # white core toward the light; two zigzag bolts (NE, SW) and two loose sparks
    rows = [
        "................",
        ".............c..",
        "............y...",
        "...h.......yy...",
        "......rrrr......",
        ".....ryyyyr.....",
        "....rycc wyYr....".replace(" ", ""),
        "....rwccwyYr....",
        "....rywwyyYr....",
        "....ryyyyYYr....",
        ".....ryYYYr.....",
        "......rrrr......",
        "....yy......h...",
        "....y...........",
        "...c............",
        "................",
    ]
    return rows, keys


def orb_prism():
    keys = {"w": "common.3", "a": "frost.2", "b": "frost.1", "c": "frost.0", "v": "vio.3", "x": "vio.2",
            "h": "frost.2@120"}
    # octahedral crystal seen point-on: four facets (lit frost / frost / violet / deep violet) meeting on white
    # ridges, a spectral glint on the lit facet, faint sparkle at the four tips
    grid = [["." for _ in range(16)] for _ in range(16)]
    for y in range(16):
        for x in range(16):
            if abs(x - 7.5) + abs(y - 7.5) <= 6.0:
                left, top = x <= 7, y <= 7
                grid[y][x] = "a" if left and top else "b" if top else "v" if left else "x"
    for i in range(2, 14):
        if grid[7][i] != ".":
            grid[7][i] = "w" if i <= 7 else "b"
        if grid[i][7] != "." and i <= 7:
            grid[i][7] = "w"
    for (x, y, k) in ((4, 5, "w"), (5, 5, "w"), (11, 10, "v"), (10, 11, "v")):
        grid[y][x] = k
    for (x, y) in ((7, 0), (0, 7), (15, 8), (8, 15)):
        grid[y][x] = "h"
    return ["".join(r) for r in grid], keys


def orb_frost():
    keys = {"W": "common.3", "w": "frost.2", "a": "frost.1", "c": "frost.0", "h": "frost.2@120"}
    # eight-armed frost crystal centred on (7, 7): white diamond heart, long orthogonal arms ending in a
    # V branch, short diagonal arms; arms toward the light (up / left) one tone brighter than the others
    g = [["." for _ in range(16)] for _ in range(16)]
    cx = cy = 7
    for dx, dy in ((0, -1), (0, 1), (-1, 0), (1, 0)):
        k = "w" if dx < 0 or dy < 0 else "a"
        for i in range(1, 7):
            g[cy + dy * i][cx + dx * i] = k
        for side in (-1, 1):            # V branch two pixels from the tip
            bx, by = cx + dx * 5 + dy * side, cy + dy * 5 + dx * side
            g[by][bx] = k
            g[by + dy][bx + dx] = "h"
    for dx, dy in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
        k = "w" if dx < 0 and dy < 0 else "a" if dx > 0 and dy > 0 else "a"
        for i in range(2, 4):
            g[cy + dy * i][cx + dx * i] = k
    for x, y in ((7, 6), (6, 7), (7, 7), (8, 7), (7, 8)):
        g[y][x] = "W"
    for x, y in ((6, 6), (8, 8), (6, 8), (8, 6)):
        g[y][x] = "w" if (x, y) == (6, 6) else "a"
    return ["".join(r) for r in g], keys

def orb_fire():
    keys = {"w": "fire.2", "W": "lightning.2", "f": "fire.1", "F": "fire.0", "e": "hp.1",
            "h": "fire.1@150", "H": "fire.0@110"}
    rows = [
        "................",
        "........H.......",
        ".....H..hh......",
        "......hfFh.H....",
        "....hffFfFh.....",
        "...hfFfwwfFh....",
        "...fFfwwWwfFh...",
        "..hfFwwWWWwfF...",
        "..hfFwWWWWwfFh..",
        "..hfFfwWWwwfF...",
        "...fFfwwwwfFe...",
        "...hFFffffFFh...",
        "....heFFFFeh....",
        "......heeh......",
        "................",
        "................",
    ]
    return rows, keys


def orb_void():
    keys = {"a": "vio.4", "b": "vio.3", "c": "vio.2", "d": "vio.1", "k": "vio.0", "K": "ink.0",
            "w": "void.2", "h": "vio.3@140", "H": "vio.2@110"}
    rows = [
        "................",
        "......H...H.....",
        "....h.hbbbh.....",
        ".....bbaaabb.H..",
        "...hbaccccdbh...",
        "....bcdkkkdcb...",
        "...hacdkKKkdcah.",
        "..H.acdkKKKdca..",
        "...hacdKKKkdcah.",
        "....bcdkkkdcb...",
        "...hbcwddcdbh...",
        ".....bbaaabb....",
        "....H.hbbbh.H...",
        "........h.......",
        "................",
        "................",
    ]
    return rows, keys


# ---------------------------------------------------------------------------------------------- registry
NOTES = {
    "bandit_dagger": "Field bandit's short curved dagger: swept-back iron blade, rust bloom by the spine, bronze guard,\n"
                     "cloth-wrapped grip. Carrier iron_sword (field_bandit).",
    "bandit_cleaver": "Bandit captain's butcher-cleaver axe: rectangular iron slab with two chips out of the edge,\n"
                      "rust run from the spine, iron collar, leather-wrapped ash haft. Carrier iron_axe.",
    "bran_cleaver": "Bran's two-handed kitchen cleaver: broad squared blade, gold rivets on the tang, black bolster,\n"
                    "long leather grip, red cloth knotted at the bolster. Carrier iron_axe (bandit_king_bran).",
    "thrown_knife": "Throwing knife (Bran's knife fan): leaf blade + cloth grip + ring pommel, one clean diagonal\n"
                    "that reads billboarded at 0.6 block.",
    "rust_greataxe": "Logger foreman's rusted felling axe: flared bearded head of corroded iron, sharpened steel\n"
                     "saw-tooth edge, bronze collars on a dark haft. Carrier iron_axe.",
    "glass_bow": "Dune sniper's sea-glass recurve: frost-glass limbs with white glints, brass grip, pale string.\n"
                 "Carrier bow (skeleton); draw states _pulling_0..2 carry a wood arrow.",
    "hushed_blade": "Hushed knight's longsword: cold steel with a hoarfrost rim on the lit edge, steel guard,\n"
                    "navy grip, frost pommel. Carrier iron_sword.",
    "hushed_greatsword": "Hushed captain's frost-steel greatsword: wide blade with a frost fuller, inverted-bell\n"
                         "guard, two-hand navy grip. Carrier diamond_sword.",
    "orvin_blade": "Silent King Orvin's blade: dark king's steel with ice crystals growing from the spine, gold\n"
                   "crown guard, violet grip, gold pommel with an ice drop. Carrier netherite_sword.",
    "bell_clapper": "Ash bellringer's club: charred shaft with iron bands, a sooty bell clapper bolted on the end\n"
                    "(hang loop on top, ember crack), rope grip. Carrier iron_shovel.",
    "ash_harpoon": "Mire hunter's harpoon: ash-grey shaft, barbed steel head with two back-swept hooks, rope\n"
                   "lashing and a loose coil. Carrier iron_sword.",
    "hush_axe": "Order of Hush battle axe: black iron bearded head with polished edge and engraved gold bell,\n"
                "back spike, black haft with gold ferrules. Carrier iron_axe (hush_zealot).",
    "executioner_axe": "Hush executioner's half-moon axe: crescent black-iron blade with a polished rim and a gold\n"
                       "rivet, black cloth knotted under the blade. Carrier golden_axe.",
    "hush_halberd": "Hush vanguard's halberd: black pole with three gold rings, top spike, axe blade + back hook,\n"
                    "small gold bell hanging from the socket. Carrier netherite_axe.",
    "orb_lightning": "Lightning orb: white core, yellow ball with a bright 1 px rim, translucent spark ticks.\n"
                     "Billboard ItemDisplay 0.6x (reed_wisp, sand_breeze).",
    "orb_prism": "Prism orb: an octahedral crystal split frost-blue (lit) / violet (shade) with a white ridge.\n"
                 "Billboard (mirror_queen_isera, prism_matriarch).",
    "orb_frost": "Frost orb: six-armed snowflake star with a white hollow core. Billboard (frozen_chorister).",
    "orb_fire": "Fire orb: yellow-white core, orange body, dark-red base and flame tongues licking upward.\n"
                "Billboard (bell_ember, bog_matron_hessa).",
    "orb_void": "Void orb: violet shell around a black core, one light crack, translucent wisps.\n"
                "Billboard (abyss priests, mire_witch, hush cantors, archbishop_serban, devourer_amur).",
}

HANDHELD = ["bandit_dagger", "bandit_cleaver", "bran_cleaver", "rust_greataxe", "hushed_blade", "hushed_greatsword",
            "orvin_blade", "bell_clapper", "ash_harpoon", "hush_axe", "executioner_axe", "hush_halberd"]
PROJECTILES = ["thrown_knife", "orb_lightning", "orb_prism", "orb_frost", "orb_fire", "orb_void"]


def drawings(Drawing):
    out = []
    g = globals()
    for name in HANDHELD + ["thrown_knife"]:
        r = g[name]()
        if isinstance(r, tuple):
            keys, rows = r
            out.append(Drawing("mob/" + name, rows, keys, NOTES[name]))
        else:
            out.append(Drawing("mob/" + name, _rows(r), r.keys, NOTES[name]))
    for name in PROJECTILES[1:]:
        rows, keys = g[name]()
        out.append(Drawing("mob/" + name, rows, keys, NOTES[name], line=False))
    bow = []
    for pull in range(4):
        c = _bow_frame(pull)
        ident = "mob/glass_bow" if pull == 0 else f"mob/glass_bow_pulling_{pull - 1}"
        note = NOTES["glass_bow"] if pull == 0 else f"Glass bow draw state {pull - 1} (see mob/glass_bow)."
        bow.append(Drawing(ident, _rows(c), c.keys, note, noline="sfFtTeE"))
    out += bow

    lines = [
        "# Batch mob-visuals: mob equipment and projectile models referenced by content/mobs (docs/modules/mob.md 9.2).",
        "# Sprites: resourcepack/sprites/item/mob/ (authored with tools/pack/art/mob_visuals.py).",
        "# Hand-held pieces use the vanilla handheld pose (mobs render thirdperson_righthand); the glass bow parents",
        "# minecraft:item/bow and animates its draw states while a skeleton aims. Projectiles are flat billboards.",
        "defaults: {type: handheld}",
        "items:",
    ]
    for name in HANDHELD:
        lines.append(f"  mob/{name}: {{texture: {{sprite: item/mob/{name}}}}}")
    lines.append("  mob/glass_bow:")
    lines.append("    type: bow")
    lines.append("    texture: {sprite: item/mob/glass_bow}")
    lines.append("    pulling:")
    for i in range(3):
        lines.append(f"      - {{sprite: item/mob/glass_bow_pulling_{i}}}")
    for name in PROJECTILES:
        lines.append(f"  mob/{name}: {{type: generated, texture: {{sprite: item/mob/{name}}}}}")
    return out, "\n".join(lines) + "\n"
