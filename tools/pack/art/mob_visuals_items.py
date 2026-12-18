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
    keys = {"A": "steel.3", "B": "steel.2", "C": "steel.1", "D": "steel.0", "k": "ink.4", "K": "ink.3",
            "g": "gold.4", "G": "gold.2", "h": "hp.2", "H": "hp.1", "j": "hp.0", "l": "leather.2", "L": "leather.1",
            "q": "steel.1", "Q": "steel.0"}
    # two-handed kitchen cleaver: broad 45-degree slab, honed bright edge (upper-left), flat face with one
    # perpendicular sheen, darkened thick spine, hanging hole by the squared tip; black bolster with a gold rivet
    # pair, leather grip, red rag knotted under the bolster with two hanging tails, steel butt cap
    return keys, [
        "................",
        "..........A.....",
        ".........ABB....",
        "........ABABB...",
        ".......ABABoCC..",
        "......ABBBBCCDD.",
        ".....ABBBBCCCD..",
        "....ABBBBCCCD...",
        "....kBBBCCCD....",
        "....kgBBCCD.....",
        "....hKKCCD......",
        "...lHHKGD.......",
        "..lL.H..........",
        ".lL..j..........",
        ".qQ.............",
        "................",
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
    keys = {"s": "steel.3", "S": "steel.2", "C": "steel.1", "K": "steel.0", "b": "rust.3", "B": "rust.2",
            "D": "rust.1", "d": "rust.0", "w": "wood.2", "W": "wood.1", "X": "wood.0", "q": "bronze.3",
            "Q": "bronze.2", "R": "bronze.1"}
    # Two-handed felling axe. Silhouette first: a long straight top edge square to the haft, a deep beard that
    # hangs down the haft and is cut free of it by a notch (y 9-10), so the head never reads as a round blob.
    # Material: corroded iron (steel.1 / steel.0 cheek) with orange rust blooms spreading from the eye, a honed
    # two-tone steel edge filed into saw teeth (edge x alternates 2 / 3 every row), bronze collar under the head.
    # (Round 1 filled the whole cheek with rust.2 / rust.3 and read as a drumstick - art-director critique.)
    return keys, [
        "................",
        "......sS........",
        ".....sSCCb......",
        "....sSCKbBK.wWX.",
        "...sSCKbBDKwWX..",
        "..sSCCbBDdqWX...",
        "...sSCKBDKQX....",
        "..sSCKDdKwX.....",
        "...sSCdKwX......",
        "..sSC..wWX......",
        "..sS..wWX.......",
        ".....wWX........",
        "....qQR.........",
        "...wWX..........",
        "..wWX...........",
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
    keys = {"f": "frost.2", "A": "frost.1", "B": "steel.2", "C": "steel.1", "g": "steel.3", "G": "steel.1",
            "n": "mp.1", "N": "mp.0", "p": "frost.1", "P": "frost.0"}
    # slim longsword (2 px blade): cold dark steel with hoarfrost creeping up the lit edge (pale ice runs broken
    # by a blue patch), short straight steel cross guard, navy grip, frost pommel
    return keys, [
        "................",
        ".............fB.",
        "............fBC.",
        "...........ABC..",
        "..........fBC...",
        ".........fBC....",
        "........ABC.....",
        "....g..fBC......",
        "....GgfBC.......",
        ".....Gg.........",
        "....nNGg........",
        "...nN..G........",
        "..nN............",
        ".pP.............",
        ".P..............",
        "................",
    ]


def hushed_greatsword():
    keys = {"f": "frost.2", "A": "steel.3", "p": "frost.1", "B": "steel.2", "D": "steel.1", "g": "steel.3",
            "G": "steel.1", "b": "frost.2", "c": "frost.0", "n": "mp.1", "N": "mp.0", "q": "frost.1",
            "Q": "frost.0"}
    # frost-steel greatsword: a broad 4 px blade (ice rim, bright steel, pale-blue frost fuller, steel, shadow)
    # that tapers to a point, a long cross guard with an inlaid frost bell at the cross, two-hand navy grip,
    # frost pommel - twice the mass of the hushed knight's longsword
    return keys, [
        "................",
        ".............f..",
        "............fAp.",
        "...........fApB.",
        "..........fApBD.",
        ".........fApBD..",
        "........fApBD...",
        "....gg.fApBD....",
        ".....ggApBD.....",
        "......gbGD......",
        "......nGGG......",
        ".....nN..GG.....",
        "....nN....G.....",
        "...nN...........",
        "..qQ............",
        "..Q.............",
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
            "S": "steel.2", "T": "steel.1", "U": "steel.3", "h": "wood.2", "H": "wood.1", "X": "wood.0",
            "r": "parch.3", "R": "parch.1"}
    # A sooty iron bell clapper - a heavy 6 px pear-shaped weight, lit top-left and sinking into soot at the
    # lower-right, its hang loop still on top and an ember crack glowing down its face - bolted onto a charred
    # club with a bright iron band at the joint, rope grip, wooden butt. (Round 1's 5 px oval on a thin stick read
    # as a racket in a zombie's hand.)
    return keys, [
        "................",
        "...........U....",
        "..........T.T...",
        ".........aAAB...",
        "........aAABBC..",
        "........AABeBC..",
        "........ABBECD..",
        "........BCECDD..",
        ".......TUCDD....",
        "......hHT.......",
        ".....hHX........",
        "....rR..........",
        "...Rr...........",
        "..rR............",
        "..hX............",
        "................",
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
    # Order of Hush battle axe: bearded black-iron head - straight top edge square to the haft, polished steel
    # edge to the light, the face darkening to black iron at the eye, a beard cut free of the haft by a notch -
    # an engraved gold bell (knob, body, lip) set at the eye, a short back spike, slim black haft with gold
    # ferrules. (Round 1 drew an oval head with the bell in its centre and read as a paddle / round shield.)
    return keys, [
        "................",
        "......eA........",
        ".....eABCD...wX.",
        "....eABBgCDDwX..",
        "...eABBgGhDwX...",
        "...eABBhHDwXBC..",
        "..eABBCDDwX.....",
        "..eABCD.wX......",
        "...eAD.wX.......",
        "...eD.wX........",
        ".....GH.........",
        "....wX..........",
        "...wX...........",
        "..wX............",
        ".GH.............",
        "................",
    ]


def executioner_axe():
    keys = dict(HUSH)
    keys.update({"l": "ink.5", "k": "ink.4", "K": "ink.3"})
    keys.update({"w": "wood.2", "X": "wood.0"})
    # half-moon executioner's axe: one broad D-shaped black-iron blade whose straight back runs along the top
    # of a dark wooden haft and whose great arc faces the upper-left - polished rim (bright where it faces the
    # light), dark iron face, ink back plate with two gold rivets; a black cloth knotted under the blade with
    # two hanging tails; gold butt ferrule. The haft is wood, not black, so the cloth does not merge into it.
    return keys, [
        ".......eeeA.....",
        ".....eeABBBCD.e.",
        "...eeABBBBBCDwX.",
        "..eABBBBBBgDwX..",
        ".eABBBBBBCDwX...",
        ".eABBBBBCDwX....",
        ".eAABBBgDwX.....",
        ".AABBBCDwX......",
        "..ABBCDwX.......",
        "...ACDwX........",
        "....AwX.........",
        "....lK..........",
        "...lkK..........",
        "..wX.kK.........",
        ".GH...K.........",
        "................",
    ]


def hush_halberd():
    keys = dict(HUSH)
    # Order of Hush halberd: long black pole (ink) with two gold rings and a gold butt cap, steel top spike, a
    # flared axe bit on the upper-left joined to the socket by a dark neck, a back hook on the lower-right from
    # which a small gold bell hangs on a one-link chain (the Order's silenced bell)
    return keys, [
        "..............e.",
        ".......eeA...eA.",
        "......eABBCDDwX.",
        "......eABBCDwXB.",
        "......eABCDwX.C.",
        "......eBCDwX..h.",
        ".......CwX...gG.",
        "........wX..ghH.",
        ".......wX.......",
        "......GH........",
        ".....wX.........",
        "....wX..........",
        "...wX...........",
        "..GH............",
        ".wX.............",
        ".GH.............",
    ]


# ---------------------------------------------------------------------------------------------- projectiles
def orb_lightning():
    keys = {"W": "common.3", "w": "lightning.2", "y": "lightning.1", "Y": "lightning.0",
            "h": "lightning.1@150", "H": "lightning.0@170"}
    # crackling ball: small white-hot heart, saturated yellow plasma (round 1's wide pale core washed out against
    # day sky in game) with a soft translucent fringe that turns dark gold on the shadow side (no hard rim, so it
    # never reads as a coin), four forked zigzag bolts leaping off the surface (NE, E, SW, W), each bolt one
    # connected 8-neighbour line with a dark-gold kink so it holds on bright sky
    g = [["." for _ in range(16)] for _ in range(16)]
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            r = ((x - cx + 0.6) ** 2 + (y - cy + 0.6) ** 2) ** 0.5      # heart offset toward the light
            q = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if q <= 3.4:
                g[y][x] = "W" if r <= 0.8 else "w" if r <= 1.7 else "Y" if q > 2.4 and x + y >= 16 else "y"
            elif q <= 4.1:
                g[y][x] = "H" if x + y >= 17 else "h"      # fringe darkens on the shadow side
    bolts = {
        "y": [(11, 4), (12, 3), (12, 2), (13, 1),          # NE: up and out, forked at the elbow
              (12, 8), (13, 8), (14, 7),                   # E
              (4, 11), (3, 12), (3, 13), (2, 14),          # SW
              (3, 7), (2, 6), (1, 6)],                     # W
        "w": [(13, 1), (14, 7), (2, 14), (1, 6)],          # bright bolt tips
        "Y": [(12, 3), (3, 12), (13, 8), (2, 6)],          # dark-gold kink in each bolt
    }
    for k, pts in bolts.items():
        for x, y in pts:
            g[y][x] = k
    return ["".join(r) for r in g], keys


def orb_prism():
    keys = {"w": "common.3", "a": "frost.2", "b": "frost.1", "c": "frost.0", "v": "vio.3", "x": "vio.2"}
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
            "w": "void.2", "h": "vio.3@130"}
    # a hole in the world: violet shell lit from the top-left (vio.4 -> vio.1 toward the lower-right), a black
    # core sunk off-centre toward the shadow, one bright lavender fracture running from the core out through the
    # lit shell, and a single soft translucent halo ring - no loose specks
    g = [["." for _ in range(16)] for _ in range(16)]
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            q = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            core = ((x - cx - 0.5) ** 2 + (y - cy - 0.5) ** 2) ** 0.5
            lit = (cx - x) + (cy - y)                       # > 0 toward the top-left
            if q <= 5.0:
                if core <= 1.6:
                    g[y][x] = "K"
                elif core <= 2.7:
                    g[y][x] = "k"
                elif q >= 4.1:
                    g[y][x] = "a" if lit > 2.5 else "b" if lit > -2.5 else "c"
                else:
                    g[y][x] = "b" if lit > 3.0 else "c" if lit > -1.5 else "d"
            elif q <= 5.9:
                g[y][x] = "h"
    for x, y in ((9, 6), (10, 5), (10, 4), (11, 3)):        # fracture from the core to the upper-right rim
        g[y][x] = "w"
    return ["".join(r) for r in g], keys


# ---------------------------------------------------------------------------------------------- registry
NOTES = {
    "bandit_dagger": "Field bandit's short curved dagger: swept-back iron blade, rust bloom by the spine, bronze guard,\n"
                     "cloth-wrapped grip. Carrier iron_sword (field_bandit).",
    "bandit_cleaver": "Bandit captain's butcher-cleaver axe: rectangular iron slab with two chips out of the edge,\n"
                      "rust run from the spine, iron collar, leather-wrapped ash haft. Carrier iron_axe.",
    "bran_cleaver": "Bran's two-handed kitchen cleaver: broad squared slab (honed edge, two-tone face, thick dark\n"
                    "spine, hanging hole), black bolster + gold rivets, leather grip, red rag. Carrier iron_axe.",
    "thrown_knife": "Throwing knife (Bran's knife fan): leaf blade + cloth grip + ring pommel, one clean diagonal\n"
                    "that reads billboarded at 0.6 block.",
    "rust_greataxe": "Logger foreman's rusted felling axe: long bearded head of corroded iron with orange rust blooms\n"
                     "from the eye, honed steel saw-tooth edge, bronze collar, ash haft. Carrier iron_axe.",
    "glass_bow": "Dune sniper's sea-glass recurve: frost-glass limbs with white glints, brass grip, pale string.\n"
                 "Carrier bow (skeleton); draw states _pulling_0..2 carry a wood arrow.",
    "hushed_blade": "Hushed knight's slim longsword (2 px blade): dark cold steel with hoarfrost creeping up the lit\n"
                    "edge, short steel cross guard, navy grip, frost pommel. Carrier iron_sword.",
    "hushed_greatsword": "Hushed captain's frost-steel greatsword: broad 4 px blade with an ice rim and a pale frost\n"
                         "fuller, long cross guard with an inlaid frost bell, two-hand navy grip. Carrier diamond_sword.",
    "orvin_blade": "Silent King Orvin's blade: dark king's steel with ice crystals growing from the spine, gold\n"
                   "crown guard, violet grip, gold pommel with an ice drop. Carrier netherite_sword.",
    "bell_clapper": "Ash bellringer's club: a heavy sooty bell clapper (hang loop on top, ember crack) bolted onto a\n"
                    "charred club with an iron band, rope grip. Carrier iron_shovel.",
    "ash_harpoon": "Mire hunter's harpoon: ash-grey shaft, barbed steel head with two back-swept hooks, rope\n"
                   "lashing and a loose coil. Carrier iron_sword.",
    "hush_axe": "Order of Hush battle axe: bearded black-iron head (straight top, notched beard), polished edge,\n"
                "engraved gold bell at the eye, back spike, black haft with gold ferrules. Carrier iron_axe (hush_zealot).",
    "executioner_axe": "Hush executioner's half-moon axe: one broad D-shaped black-iron blade (polished rim, ink back\n"
                       "plate, two gold rivets) on a dark wooden haft, black cloth knotted below. Carrier golden_axe.",
    "hush_halberd": "Hush vanguard's halberd: black pole with two gold rings and a gold cap, steel top spike, flared\n"
                    "axe bit + back hook, small gold bell hanging from the hook. Carrier netherite_axe.",
    "orb_lightning": "Lightning orb: white-hot heart, yellow plasma ball with a dark-gold lower-right crescent and a\n"
                     "soft fringe, four forked zigzag bolts. Billboard ItemDisplay 0.6x (reed_wisp, sand_breeze).",
    "orb_prism": "Prism orb: an octahedral crystal split frost-blue (lit) / violet (shade) with a white ridge.\n"
                 "Billboard (mirror_queen_isera, prism_matriarch).",
    "orb_frost": "Frost orb: eight-armed snowflake (long orthogonal arms with V branches, short diagonals) around a\n"
                "white diamond heart. Billboard (frozen_chorister).",
    "orb_fire": "Fire orb: yellow-white core, orange body, dark-red base and flame tongues licking upward.\n"
                "Billboard (bell_ember, bog_matron_hessa).",
    "orb_void": "Void orb: lit violet shell around a sunken black core, one lavender fracture, soft halo ring.\n"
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
