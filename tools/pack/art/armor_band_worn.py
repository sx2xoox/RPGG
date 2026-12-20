"""Worn textures for every armor band and set in the hero design language (docs/ART.md "방어구 디자인 언어" ->
"밴드 전개"). The tundra sets (armor_hero_worn.py) are the reference; this module draws the other seven bands and the
four sets with the same construction, and gives every band its cantor class variant (<band>_heavy__cantor):

    heavy    plate (or mail) over the leggings' under layer: breastplate with a lit top ledge, belt, faulds split
             at the front (the leggings skirt shows half a pixel deeper), pauldron + lame + mail + vambrace,
             cuisses, poleyn and greave on the boot shell. Each band has its own breast and fittings (BODY):
                 fields    a mail hauberk with a leather baldric over a russet gambeson hem (no plate: settlers)
                 rustwood  rust plate rubbed back to bright iron on the edges, a bronze cog boss, toothed pauldrons
                 dunes     sky-glass plate in brass frames with a glint, a sand sash across the chest
                 mire      soot plate with an ember-lit crack down the keel, maroon cloth tassets burnt at the hem
                 deep      violet void plate split by a glowing fissure, hooked fauld points
                 belfry    bright steel with gold edges, a gold bell and ruby on the breast, crimson under the faulds
                 resonant  teal enamel in gold rims, a resonance crystal at the heart, cream silk under the plate
    cantor   the vanguard plate kept for torso and legs, with the cantor's stole, belt bell, mantle, tabard and the
             cloak (wings layer) in the band's cloth and accent metal (armor_hero_worn.heavy_cantor rows)
    light    the tracker template (armor_hero_worn.light rows) in the band's leather, collar cloth and shirt
    robe     the hermit template (armor_hero_worn.robe rows) in the band's robe cloth, binding and inner robe
    sets     bellwarden_oath / ashen_choir (heavy), windrunner (light), prism_sage (robe)

Role letters follow armor_hero_worn.py per weight. Heavy: w 1 2 3 4 plate, M N mail (pattern), p q r collar,
a b c cloth (a mid, b dark, c light), x y buckle / gem / glow, l m strap leather, B C D E accent metal.
"""
from __future__ import annotations

from armor_hero_worn import _heavy_boots, _heavy_head, _heavy_legs
from armor_worn import face_rects, grain, wraps

MAIL = {"M": ("2", "3"), "N": ("3", "4")}


def K(*maps):
    out = {}
    for m in maps:
        out.update(m)
    return out


# ============================================================================================ heavy keys
HK = {
    "fields": {"w": "physical.1", "1": "steel.3", "2": "steel.2", "3": "steel.1", "4": "steel.0",
               "p": "leather.3", "q": "leather.2", "r": "leather.1",
               "a": "cloth.1", "b": "cloth.0", "c": "cloth.2",
               "x": "bronze.3", "y": "bronze.1", "l": "leather.1", "m": "leather.0",
               "B": "bronze.3", "C": "bronze.2", "D": "bronze.1", "E": "bronze.0"},
    "rustwood": {"w": "steel.2", "1": "rust.3", "2": "rust.2", "3": "rust.1", "4": "rust.0",
                 "p": "steel.2", "q": "steel.1", "r": "steel.0",
                 "a": "uncommon.1", "b": "uncommon.0", "c": "xp.1",
                 "x": "bronze.3", "y": "bronze.1", "l": "wood.1", "m": "wood.0",
                 "B": "bronze.3", "C": "bronze.2", "D": "bronze.1", "E": "bronze.0"},
    "dunes": {"w": "frost.2", "1": "cyan.4", "2": "cyan.3", "3": "cyan.2", "4": "cyan.1",
              "p": "parch.4", "q": "parch.3", "r": "parch.2",
              "a": "parch.3", "b": "parch.2", "c": "parch.4",
              "x": "cyan.5", "y": "hp.2", "l": "leather.1", "m": "leather.0",
              "B": "gold.4", "C": "gold.3", "D": "gold.2", "E": "gold.1"},
    "mire": {"w": "ash.4", "1": "ash.3", "2": "ash.2", "3": "ash.1", "4": "ash.0",
             "p": "ash.3", "q": "ash.2", "r": "ash.1",
             "a": "cloth.1", "b": "cloth.0", "c": "cloth.2",
             "x": "fire.2", "y": "fire.1", "z": "fire.0", "l": "leather.0", "m": "ink.2",
             "B": "steel.2", "C": "steel.1", "D": "steel.0", "E": "ink.1"},
    "deep": {"w": "vio.3", "1": "vio.2", "2": "vio.1", "3": "vio.0", "4": "ink.1",
             "p": "ink.5", "q": "ink.4", "r": "ink.3",
             "a": "vio.1", "b": "vio.0", "c": "vio.2",
             "x": "void.2", "y": "void.1", "l": "ink.4", "m": "ink.2",
             "B": "steel.2", "C": "steel.1", "D": "steel.0", "E": "ink.1"},
    "belfry": {"w": "physical.2", "1": "steel.3", "2": "steel.2", "3": "steel.1", "4": "steel.0",
               "p": "hp.2", "q": "hp.1", "r": "hp.0",
               "a": "hp.1", "b": "hp.0", "c": "hp.2",
               "x": "hp.3", "y": "hp.1", "l": "ink.4", "m": "ink.2",
               "B": "gold.4", "C": "gold.3", "D": "gold.2", "E": "gold.1"},
    "resonant": {"w": "cyan.4", "1": "cyan.3", "2": "cyan.2", "3": "cyan.1", "4": "cyan.0",
                 "p": "parch.5", "q": "parch.4", "r": "parch.3",
                 "a": "parch.4", "b": "parch.3", "c": "parch.5",
                 "x": "cyan.5", "y": "physical.2", "l": "gold.2", "m": "gold.1",
                 "B": "gold.4", "C": "gold.3", "D": "gold.2", "E": "gold.1"},
}

# body (right | front | back; the left side mirrors the right) and arms (outer | front | inner | back), 12 rows
BODY = {}
ARM = {}

# --- fields: mail hauberk, leather collar, leather baldric right shoulder -> left hip, russet gambeson hem
BODY["fields"] = ("""
pqqp pqqppqqp pqqppqqp
rqqr qrrqqrrq qrrqqrrq
MMMM qrMMMMMM MMMMMMqr
MMMM MqrMMMMM MMMMMqrM
MMMM MMqrMMMM MMMMqrMM
NNNN MMMqrMMM NNNqrNNN
NNNN NNNNqrNN NNqrNNNN
llll lllxylll llllllll
mmmm mmmyymmm mmmmmmmm
MMMM MMM..MMM MMMMMMMM
NNNN NNN..NNN NNNNNNNN
aaaa aab..baa aaaaaaaa
""", """
pqqp
pqqp
pqqp
pqqp
""")
ARM["fields"] = ("""
pppp pppp qqqq pppp
qqqq qqqq rrrr qqqq
rmmr rmmr mmmm rmmr
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
NNNN NNNN NNNN NNNN
pqqp pqqp qrrq pqqp
qrrq qrrq rrrr qrrq
lxyl lxyl mmmm lxyl
rmmr rmmr mmmm rmmr
""", """
pppp
pqqp
pqqp
qqqq
""")

# --- rustwood: rust plate, bright iron on worn edges, bronze cog boss, toothed bronze pauldron edge
BODY["rustwood"] = ("""
2ww2 2wwwwww2 2wwwwww2
3443 34433443 34444443
2ww2 2w1B11w2 2wwwwww2
3223 322BCD23 32222223
3223 3BCEEDC3 32233223
3333 332CDD33 32233223
4334 4333D334 43333334
llll lllBClll llllllll
mmmm mmmCDmmm mmmmmmmm
2ww2 2ww..ww2 2wwwwww2
3223 322..223 32222223
4334 433..334 43333334
""", """
wwww
w11w
w11w
1111
""")
ARM["rustwood"] = ("""
wwww wwww 1111 wwww
2112 2112 2222 2112
3223 3223 3333 3223
BCBC BCBC DEDE BCBC
4444 4444 4444 4444
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
NNNN NNNN NNNN NNNN
1ww1 1ww1 2222 1ww1
3223 3223 3333 3223
3223 3223 3333 3223
4334 4334 4444 4334
""", None)

# --- dunes: sky-glass plate in brass frames, a glint on the left breast, sand sash right shoulder -> left hip
BODY["dunes"] = ("""
pqqp pqqppqqp pqqppqqp
rqqr qrrqqrrq qrrqqrrq
BCCB caCCCCCB BCCCCCca
2112 2ca1w112 211211ca
2112 21ca1w12 21121ca2
3223 322ca223 3223ca23
4334 4333ca34 433ca334
DDDD DDDBCDDD DDDDDDDD
bbbb bbbabbbb bbbbbbbb
BCCB BCC..CCB BCCCCCCB
2112 211..112 21111112
4334 433..334 43333334
""", """
pqqp
pqqp
pqqp
pqqp
""")
ARM["dunes"] = ("""
BCCB BCCB CCCC BCCB
2w12 2w12 2112 2112
2112 2112 2222 2112
3223 3223 3333 3223
DDDD DDDD DDDD DDDD
qrrq qrrq rrrr qrrq
qrrq qrrq rrrr qrrq
rrrr rrrr rrrr rrrr
BCCB BCCB CCCC BCCB
2w12 2w12 2222 2112
3223 3223 3333 3223
4334 4334 4444 4334
""", """
BCCB
C11C
C11C
BCCB
""")

# --- mire: soot plate, an ember crack down the keel, maroon cloth tassets burnt at the hem
BODY["mire"] = ("""
2ww2 2wwwwww2 2wwwwww2
3443 34433443 34444443
2ww2 2www1ww2 2wwwwww2
3223 3221x223 32222223
3223 322yx223 32233223
3333 3322x333 32233223
4334 4332y334 43333334
aaaa aaaBCaaa aaaaaaaa
bbbb bbbCDbbb bbbbbbbb
2ww2 2ww..ww2 2wwwwww2
caac ca2..2ac caacacca
aybz bz....zb zb.zabyb
""", """
wwww
w11w
w11w
1111
""")
ARM["mire"] = ("""
wwww wwww 1111 wwww
2112 2112 2222 2112
3223 3223 3333 3223
1ww1 1ww1 2222 1ww1
4444 4444 4444 4444
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
NNNN NNNN NNNN NNNN
1ww1 1ww1 2222 1ww1
3223 3xy3 3333 3223
3223 3223 3333 3223
4334 4334 4444 4334
""", None)

# --- deep: violet void plate, a glowing fissure from the left shoulder to the right hip, hooked fauld points
BODY["deep"] = ("""
2ww2 2wwwwww2 2wwwwww2
3443 34433443 34444443
2ww2 2wwww1x2 2wwwwww2
3223 32222x23 32222223
3223 3222xy23 32233223
3333 332x2233 32233223
4334 43yx3334 43333334
llll lllxylll llllllll
mmmm mmmyymmm mmmmmmmm
2ww2 2ww..ww2 2wwwwww2
3223 322..223 32222223
4.34 4.3..3.4 43.34.34
""", """
wwww
w11w
w11w
1111
""")
ARM["deep"] = ("""
wwww wwww 1111 wwww
2112 2112 2222 2112
3223 3223 3333 3223
4334 4334 4444 4334
4NN4 4NN4 4444 4NN4
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
NNNN NNNN NNNN NNNN
1ww1 1ww1 2222 1ww1
3223 3yx3 3333 3223
3223 3223 3333 3223
4334 4334 4444 4334
""", None)

# --- belfry: bright steel with gold edges, gold bell and ruby on the breast, crimson under the faulds
BODY["belfry"] = ("""
2ww2 2wwwwww2 2wwwwww2
3443 34433443 34444443
BCCB BCCCCCCB BCCCCCCB
2112 211BC112 21111112
2112 21BCDD12 21122112
3223 32CxDE23 32233223
4334 43DEED34 43333334
llll lllBClll llllllll
mmmm mmmCDmmm mmmmmmmm
BCCB BCC..CCB BCCCCCCB
3223 322..223 32222223
4334 433..334 43333334
""", """
wwww
w11w
w11w
1111
""")
ARM["belfry"] = ("""
wwww wwww 1111 wwww
2112 2112 2222 2112
2112 2112 2222 2112
BCCB BCCB CCCC BCCB
4444 4444 4444 4444
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
NNNN NNNN NNNN NNNN
BCCB BCCB CCCC BCCB
2112 2112 2222 2112
3223 3223 3333 3223
4334 4334 4444 4334
""", None)

# --- resonant: teal enamel in gold rims, a resonance crystal at the heart, cream silk collar
BODY["resonant"] = ("""
pqqp pqqppqqp pqqppqqp
rqqr qrrqqrrq qrrqqrrq
BCCB BCCCCCCB BCCCCCCB
2112 211xy112 21111112
2112 21xyxy12 21122112
3223 322yx223 32233223
4334 4333y334 43333334
DDDD DDDxyDDD DDDDDDDD
EEEE EEEEEEEE EEEEEEEE
BCCB BCC..CCB BCCCCCCB
3223 322..223 32222223
4334 433..334 43333334
""", """
pqqp
pqqp
pqqp
pqqp
""")
ARM["resonant"] = ("""
BCCB BCCB CCCC BCCB
2112 2112 2222 2112
2112 2112 2222 2112
3223 3223 3333 3223
DDDD DDDD DDDD DDDD
qrrq qrrq rrrr qrrq
qrrq qrrq rrrr qrrq
rrrr rrrr rrrr rrrr
BCCB BCCB CCCC BCCB
2112 2xy2 2222 2112
3223 3223 3333 3223
4334 4334 4444 4334
""", None)

ARM_TOP = """
wwww
w11w
w11w
1111
"""

NOTES = {
    "fields": "Settler's mail: a mail hauberk over a russet gambeson (its hem shows under the mail skirt), a padded\n"
              "leather collar, a leather baldric from the right shoulder to the left hip, a leather belt with a\n"
              "bronze buckle, leather shoulder caps and bracers. Legs: mail chausses with a leather garter,\n"
              "leather boots with iron knee cops.",
    "rustwood": "Rust-iron plate rubbed back to bright iron on every lit edge, an iron gorget, a bronze cog boss on\n"
                "the breastplate, a bark-leather belt with a bronze buckle, pauldrons with a toothed bronze edge.",
    "dunes": "Sky-glass plate in brass frames (a glint on the left breast), sand-cloth collar, a sand sash from\n"
             "the right shoulder to the left hip, a brass belt over sand cloth, sand-cloth sleeves between glass\n"
             "pauldrons and vambraces.",
    "mire": "Soot plate with an ember-lit crack down the keel and on the right vambrace, a maroon belt with an\n"
            "iron buckle, maroon cloth tassets under the faulds burnt and ragged at the hem.",
    "deep": "Violet void plate split by a glowing fissure from the left shoulder to the right hip, ink leather\n"
            "belt with a void-lit buckle, hooked fauld points, notched pauldron lames.",
    "belfry": "Bright steel with gold edges on every plate, a gold bell with a ruby on the breastplate, black\n"
              "leather belt with a gold buckle, crimson cloth showing through the fauld split.",
    "resonant": "Teal enamel plate in gold rims, a resonance crystal at the heart (and its glow on the belt),\n"
                "cream silk collar and sleeves.",
}


def _fields_legs(w):
    # mail chausses with a leather garter at the knee; the waist carries the mail skirt over the gambeson
    w.waist(sides="""
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
llll llllllll llllllll
mmmm mmmmmmmm mmmmmmmm
MMMM MMMMMMMM MMMMMMMM
NNNN NNNNNNNN NNNNNNNN
aaaa aaaaaaaa aaaaaaaa
""")
    w.legs(sides="""
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
NNNN NNNN NNNN NNNN
lmml lmml mmmm lmml
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
NNNN NNNN NNNN NNNN
NNNN NNNN NNNN NNNN
NNNN NNNN NNNN NNNN
NNNN NNNN NNNN NNNN
NNNN NNNN NNNN NNNN
""", top="""
MMMM
MMMM
MMMM
MMMM
""")


def _fields_boots(w):
    w.boots(bottom="""
mmmm
mllm
mllm
mmmm
""", sides="""
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... 1ww1 .... ....
.... 3223 .... ....
pqqp 4334 pqqp pqqp
qrrq qrrq qrrq qrrq
qrrq qrrq rrrr qrrq
rrrr rrrr rrrr rrrr
mmmm mmmm mmmm mmmm
""")


def _tasset_legs(w, band):
    """Plate legs (hero) with the leggings skirt in the band cloth where it shows through the fauld split."""
    _heavy_legs(w, tabard=False)
    if band in ("belfry", "mire", "resonant", "dunes"):
        # skirt rows 9..11 of the waist: band cloth instead of mail (crimson / maroon / cream / sand)
        w.waist(sides="""
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
aaaa aaaaaaaa aaaaaaaa
bbbb bbbbbbbb bbbbbbbb
caac caacaaca caacaaca
abba abbabbab abbabbab
bbbb bbbbbbbb bbbbbbbb
""")


def heavy(W, band):
    keys = HK[band]
    w = W(f"{band}_heavy", keys, f"{band} heavy (vanguard language, docs/ART.md 밴드 전개). " + NOTES[band] +
          "\nHelmet = 3D head item (armor_band_helms.py); the head texture is a fallback.", patterns=MAIL)
    _heavy_head(w)
    body, top = BODY[band]
    rows = [r.strip() for r in top.strip().splitlines()]
    if len(rows[0]) == 4:        # a 4-wide drawing: the body top is two shoulders' worth (8 x 4)
        rows = [r[:2] + r[1:3] * 2 + r[2:] for r in rows]
    w.body(sides=body, top="\n".join(rows))
    arm, atop = ARM[band]
    w.arm(sides=arm, top=atop or ARM_TOP)
    if band == "fields":
        _fields_boots(w)
        _fields_legs(w)
    else:
        _heavy_boots(w)
        _tasset_legs(w, band)
        knee_motif(w, band)
    return w


# ============================================================================================ heavy (cantor)
CANTOR_NOTE = {
    "fields": "russet wool stole, tabard and cloak, bronze bells and hems",
    "rustwood": "moss-green stole, tabard and cloak over rust plate, bronze bells and hems",
    "dunes": "sand-cloth stole, tabard and cloak over glass plate, brass bells and hems",
    "mire": "charred maroon stole, tabard and cloak (burnt hem), iron bells",
    "deep": "violet-black stole, tabard and cloak, iron bells, a void-lit hem on the cloak",
    "belfry": "crimson stole, tabard and cloak, gold bells and hems",
    "resonant": "cream silk stole, tabard and cloak over teal enamel, gold bells and hems",
}


def heavy_cantor(W, band, keys=None, ident=None):
    k = dict(keys or HK[band])
    w = W(ident or f"{band}_heavy__cantor", k,
          f"Cantor class variant of {band}_heavy (armor_hero_worn.heavy_cantor rows in the band's colours): "
          f"{CANTOR_NOTE.get(band, '')}.\nHelmet = 3D bell helm (armor_band_helms.cantor).", patterns=MAIL)
    _heavy_head(w)
    collar = "ppqp ppqppqpp ppqppqpp\nrqqr qrrqqrrq qrrqqrrq"
    w.body(top="""
ppqppqpp
pqqppqqp
pqqppqqp
ppqppqpp
""", sides=collar + """
2ww2 2caaaac2 2wwwwww2
3223 3abaaba3 32222223
3223 3abBCba3 32233223
3333 3aBCEDa3 32233223
4334 3aBECDa3 43333334
aaaa 3BCCCCD3 aaaaaaaa
llll lllBClll llllllll
2ww2 2ww..ww2 2wwwwww2
3223 322..223 32222223
4334 433..334 43333334
""")
    w.arm(top="""
aaaa
acca
acca
aaaa
""", sides="""
cccc cccc aaaa cccc
abba abba abba abba
abba abba abba abba
CBBC CBBC CCCC CBBC
DDDD DDDD DDDD DDDD
NNNN NNNN NNNN NNNN
NNNN NNNN NNNN NNNN
NNNN NNNN NNNN NNNN
1ww1 1ww1 2222 1ww1
3223 3223 3333 3223
3223 3223 3333 3223
4334 4334 4444 4334
""")
    cantor_emblem(w, band)
    if band == "fields":
        _fields_boots(w)
    else:
        _heavy_boots(w)
        knee_motif(w, band)
    _heavy_legs(w, tabard=True)
    hem = "DCCCCCCCCC\nDEDDDDDDDD\n..........\n..........\n.........."
    if band == "mire":
        hem = "aabaabbabb\nb.ba.b.bab\n.y..b..y.b\n..........\n.........."
    elif band == "deep":
        hem = "DCCCCCCCCC\nxyxxyxxyxx\n.y..y..y..\n..........\n.........."
    w.wings(back="""
CBaaaaaaaa
Cabbbaaaab
Caabbaabaa
Caaabaabba
Caaabaaabb
Caaabbaabb
Caaabbaabb
Cbaabbaabb
Cbaabbbabb
Cbaaabbabb
Cbbaabbabb
Cbbaabbbbb
Cbbaabbbbb
Cbbaaabbbb
Cbbbaabbbb
""" + hem + "\n")
    return w


# ============================================================================================ light
LK = {
    # leather L M N O, collar / cuff p q r s, shirt wool 5 6 7 8, bead x y, buckle 1 2
    "fields": {"L": "leather.3", "M": "leather.2", "N": "leather.1", "O": "leather.0",
               "p": "parch.3", "q": "parch.2", "r": "parch.1", "s": "parch.0",
               "5": "uncommon.2", "6": "uncommon.1", "7": "uncommon.0", "8": "ink.2",
               "x": "wood.3", "y": "wood.1", "1": "wood.3", "2": "wood.2"},
    "rustwood": {"L": "wood.3", "M": "wood.2", "N": "wood.1", "O": "wood.0",
                 "p": "xp.1", "q": "xp.0", "r": "ink.4", "s": "ink.3",
                 "5": "rust.3", "6": "rust.2", "7": "rust.1", "8": "rust.0",
                 "x": "bronze.3", "y": "bronze.1", "1": "bronze.3", "2": "bronze.2"},
    "dunes": {"L": "leather.3", "M": "leather.2", "N": "leather.1", "O": "leather.0",
              "p": "parch.5", "q": "parch.4", "r": "parch.3", "s": "parch.2",
              "5": "parch.4", "6": "parch.3", "7": "parch.2", "8": "parch.1",
              "x": "cyan.4", "y": "gold.3", "1": "gold.4", "2": "gold.3"},
    "mire": {"L": "leather.1", "M": "leather.0", "N": "ink.3", "O": "ink.2",
             "p": "xp.1", "q": "xp.0", "r": "ink.4", "s": "ink.3",
             "5": "ash.3", "6": "ash.2", "7": "ash.1", "8": "ash.0",
             "x": "fire.2", "y": "fire.1", "1": "steel.2", "2": "steel.1"},
    "deep": {"L": "vio.2", "M": "vio.1", "N": "vio.0", "O": "ink.1",
             "p": "ink.6", "q": "ink.5", "r": "ink.4", "s": "ink.3",
             "5": "ink.5", "6": "ink.4", "7": "ink.3", "8": "ink.2",
             "x": "void.2", "y": "void.1", "1": "steel.2", "2": "steel.1"},
    "belfry": {"L": "ink.5", "M": "ink.4", "N": "ink.3", "O": "ink.2",
               "p": "hp.2", "q": "hp.1", "r": "hp.0", "s": "ink.2",
               "5": "hp.2", "6": "hp.1", "7": "hp.0", "8": "ink.2",
               "x": "gold.4", "y": "hp.3", "1": "gold.4", "2": "gold.3"},
    "resonant": {"L": "cyan.2", "M": "cyan.1", "N": "cyan.0", "O": "ink.1",
                 "p": "parch.5", "q": "parch.4", "r": "parch.3", "s": "parch.2",
                 "5": "parch.5", "6": "parch.4", "7": "parch.3", "8": "parch.2",
                 "x": "cyan.5", "y": "cyan.4", "1": "gold.4", "2": "gold.3"},
}
LIGHT_NOTE = {
    "fields": "tan leather jerkin over a green wool shirt, suede collar and cuffs, wooden toggles",
    "rustwood": "bark leather over a rust-dyed shirt, a moss scarf collar, bronze buckles",
    "dunes": "brown leather over sand-cloth wraps, a cream collar, gold buckles and a glass bead",
    "mire": "soot-dark leather over ash wool, a matted moss collar, an ember bead",
    "deep": "violet leather over ink cloth, ink wraps, a void-lit bead",
    "belfry": "black leather over a crimson shirt, a crimson scarf, gold buckles",
    "resonant": "teal leather over cream silk, a cream collar, gold buckles and a crystal bead",
}


def light(W, band, keys=None, ident=None, note=None):
    k = dict(keys or LK[band])
    w = W(ident or f"{band}_light", k,
          f"{band} light (tracker language, armor_hero_worn.light rows): {note or LIGHT_NOTE.get(band, '')}.\n"
          "Helmet = 3D hood (armor_band_helms.hood); the head texture is a fallback.",
          patterns={"W": wraps("L", "M", "N")})
    w.head(top="""
MMMMMMMM
MLLLLLLM
MLLLLLLM
MLLLLLLM
MLLLLLLM
MMMMMMMM
MNNNNNNM
NNNNNNNN
""", sides="""
MLLLLLLL MLLLLLLM MLLLLLLM
NMMMMMMM pp....pp NMMMMMMM
NMMMMMMM q......q NMMMMMMM
NNMMMMMN q......q NNMMMMNN
NNMMMMNN p......p NNMMMMNN
NNNMMNNN q......q NNNNNNNN
pqppqppq pqpppqpp pqppqppq
qrqqrqqr qrqrrqrq qrqqrqqr
""")
    w.body(top="""
ppqppqpp
pqqppqqp
pqqppqqp
ppqppqpp
""", sides="""
ppqp ppqppqpp ppqppqpp
qrrq qrr66qrq qrrqqrrq
MNNM LMN67pqM MMNNNNLM
MNNM NLM76qrM MNNNNLMM
MNNM NNLMNqrN MNNMLMNM
MNNM MNNLMNrN MNNLMNNM
MNNM MNNNLMNN MNLMNNNM
NNNN OO1OOLMO OLMOOOOO
NNNN MMNMMNLN LMNNNNNN
MNNM MMN..NMM MNNNNNNM
NNNN NNN..NNN NNNNNNNN
ONOO ONO..ONO OONOONOO
""")
    w.arm(top="""
LLLL
LMML
LMML
MMMM
""", sides="""
LLLL LLLL MMMM LLLL
MMMM MMMM NNNN MMMM
NOON NOON OOOO NOON
6676 6766 7777 6676
6676 6766 7777 6676
6676 6766 7777 6676
7787 7877 8888 7787
LMML LMML NMMN LMML
MLLM MLLM MNNM MLLM
LMML LMML NMMN LMML
pqqp pqqp qrrq pqqp
NOON NOON OOOO NOON
""")
    w.boots(bottom="""
OOOO
ONNO
ONNO
OOOO
""", sides="""
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
p.p. .p.p p.p. .p.p
pqqp pqqp qqrq pqqp
qrrq qrrq rrsr qrrq
WWWW WWWW WWWW WWWW
WWWW WWWW WWWW WWWW
WWWW WWWW WWWW WWWW
OOOO OOOO OOOO OOOO
""")
    w.waist(sides="""
6676 66766766 66766766
6676 66766766 66766766
6676 66766766 66766766
6676 66766766 66766766
6676 66766766 66766766
6676 66766766 66766766
7787 77877877 77877877
OOOO OO1OOOOO OOOOOOOO
NNNN NNNNNNNN NNNNNNNN
6676 66766766 66766766
6676 66766766 66766766
7787 77877877 77877877
""")
    outer = ["6676", "6676", "NNNN", "NMMN", "NLLN", "6676", "6676", "6676", "6676", "6676", "7787", "7787"]
    front = ["6766", "6766", "NNNN", "6766", "6766", "MLLM", "MMMM", "NNNN", "6766", "6766", "7877", "7877"]
    inner = ["7777", "7777", "NNNN", "7777", "7777", "7777", "7777", "7777", "7777", "7777", "8888", "8888"]
    back = ["6676", "6676", "NNNN", "6676", "6676", "6676", "7787", "6676", "6676", "6676", "7787", "7787"]
    w.legs(sides="\n".join(" ".join(t) for t in zip(outer, front, inner, back)), top="""
6666
6666
6666
6666
""")
    light_motif(w, band)
    return w


# ============================================================================================ robe
RK = {
    # robe 5..9, binding A G H, inner robe a (mid) b (dark) c (light), rosary x y w, hem e f
    "fields": {"5": "cloth.2", "6": "cloth.1", "7": "cloth.0", "8": "ink.2", "9": "ink.1",
               "A": "parch.4", "G": "parch.3", "H": "parch.2",
               "a": "parch.2", "b": "parch.1", "c": "parch.3",
               "x": "wood.3", "y": "wood.1", "w": "parch.4"},
    "rustwood": {"5": "rust.2", "6": "rust.1", "7": "rust.0", "8": "ink.3", "9": "ink.2",
                 "A": "wood.3", "G": "wood.2", "H": "wood.1",
                 "a": "uncommon.1", "b": "uncommon.0", "c": "xp.1",
                 "x": "bronze.3", "y": "bronze.1", "w": "bronze.3"},
    "dunes": {"5": "parch.5", "6": "parch.4", "7": "parch.3", "8": "parch.2", "9": "parch.1",
              "A": "gold.4", "G": "gold.3", "H": "gold.2",
              "a": "cyan.3", "b": "cyan.2", "c": "cyan.4",
              "x": "hp.2", "y": "lightning.1", "w": "cyan.4"},
    "mire": {"5": "ash.4", "6": "ash.3", "7": "ash.2", "8": "ash.1", "9": "ash.0",
             "A": "gold.4", "G": "gold.3", "H": "gold.2",
             "a": "cloth.1", "b": "cloth.0", "c": "cloth.2",
             "x": "gold.4", "y": "gold.2", "w": "gold.5", "e": "fire.1", "f": "fire.0"},
    "deep": {"5": "vio.3", "6": "vio.2", "7": "vio.1", "8": "vio.0", "9": "ink.1",
             "A": "ink.6", "G": "ink.5", "H": "ink.4",
             "a": "ink.2", "b": "ink.1", "c": "ink.3",
             "x": "void.2", "y": "void.1", "w": "void.2"},
    "belfry": {"5": "ink.5", "6": "ink.4", "7": "ink.3", "8": "ink.2", "9": "ink.1",
               "A": "vio.3", "G": "vio.2", "H": "vio.1",
               "a": "vio.1", "b": "vio.0", "c": "vio.2",
               "x": "gold.4", "y": "gold.2", "w": "gold.5"},
    "resonant": {"5": "cyan.3", "6": "cyan.2", "7": "cyan.1", "8": "cyan.0", "9": "ink.1",
                 "A": "gold.4", "G": "gold.3", "H": "gold.2",
                 "a": "parch.4", "b": "parch.3", "c": "parch.5",
                 "x": "cyan.5", "y": "cyan.4", "w": "physical.2"},
}
ROBE_NOTE = {
    "fields": "russet wool over-robe open over a linen inner robe, rope binding, wooden beads",
    "rustwood": "rust-dyed hermit's robe over a moss inner robe, bark binding, a bronze chain",
    "dunes": "cream silk over a sky-blue inner robe, gold binding, a rosary of spectrum beads",
    "mire": "ash wool over a maroon inner robe, gold binding and small gold bells, the hem scorched (ember)",
    "deep": "violet robe over an ink inner robe, ink binding, void-lit beads",
    "belfry": "the silent order: black wool over violet, violet seal binding, a gold chain",
    "resonant": "teal silk over a cream inner robe, gold binding, crystal beads",
}


def robe(W, band, keys=None, ident=None, note=None):
    k = dict(keys or RK[band])
    k.setdefault("e", k["A"])
    k.setdefault("f", k["G"])
    w = W(ident or f"{band}_robe", k,
          f"{band} robe (hermit language, armor_hero_worn.robe rows): {note or ROBE_NOTE.get(band, '')}.\n"
          "Helmet = 3D cowl (armor_band_helms.cowl); the head texture is a fallback.")
    w.head(top="\n".join(["66666666"] * 8), sides="""
66666666 66666666 66666666
66677666 6......6 66766766
66677766 7......7 67766776
77777766 7......7 67766776
77787777 7......7 77766777
77887777 8......8 77877877
88888888 8......8 78877887
88888888 88888888 88888888
""")
    w.body(top="""
66666666
66666666
66666666
66666666
""", sides="""
6676 x6AbaA66 66766766
6676 6wAbaA66 66766766
6676 66xbaA66 66766766
6676 66AwaA66 66766766
6676 66AbxA66 66766766
6676 66Abaw66 66766766
7787 77AbaAx7 77877877
AAAA HGAAAAyA AAAAAAAA
GGGG GHGGGGGG GGGGGGGG
6676 A6AbaA66 66766766
6676 G6AbaA66 66766766
7787 H7AbaA77 77877877
""")
    w.arm(top="\n".join(["6666"] * 4), bottom="\n".join(["9999"] * 4), sides="""
6666 6666 7777 6666
6676 6766 7777 6676
6676 6766 7777 6676
6676 6766 7777 6676
6676 6766 7877 6676
6676 6766 7877 6676
6676 6766 7877 6676
7787 7877 8888 7787
7787 7877 8888 7787
eeee eeee ffff eeee
ffff ffff GGGG ffff
8998 8998 9999 8998
""")
    w.boots(bottom="""
9999
9889
9889
9999
""", sides="""
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
6676 67Ab 7777 6676
7787 78Ab 8888 7787
eeee eeee ffff eeee
ffff ffff GGGG ffff
9889 9889 9999 9889
""")
    w.waist(sides="""
abab aabbbbaa abababab
abab aabbbbaa abababab
abab aabbbbaa abababab
abab aabbbbaa abababab
abab aabbbbaa abababab
abab aabbbbaa abababab
bbbb bbbbbbbb bbbbbbbb
AAAA AAAAAAAA AAAAAAAA
GGGG GGGGGGGG GGGGGGGG
abab aabbbbaa abababab
abab aabbbbaa abababab
bbbb bbbbbbbb bbbbbbbb
""")
    outer = ["6676", "6676", "6676", "6676", "6676", "6676", "6676", "6676", "7787", "7787", "7787", "8888"]
    front = ["67Ab", "67Ab", "67Ab", "67Ab", "67Ab", "67Ab", "67Ab", "67Ab", "78Ab", "78Ab", "78Ab", "88Gb"]
    inner = ["7777", "7777", "7877", "7877", "7877", "7877", "8888", "8888", "8888", "8888", "8888", "8888"]
    back = ["6766", "6766", "6766", "6766", "6766", "6766", "6766", "7877", "7877", "7877", "7877", "8888"]
    w.legs(sides="\n".join(" ".join(t) for t in zip(outer, front, inner, back)), top="\n".join(["6666"] * 4))
    robe_motif(w, band)
    return w


# ============================================================================================ sets
SET_HK = {
    "bellwarden_oath": {"w": "physical.2", "1": "steel.3", "2": "steel.2", "3": "steel.1", "4": "steel.0",
                        "p": "set.2", "q": "set.1", "r": "set.0",
                        "a": "set.1", "b": "set.0", "c": "set.2",
                        "x": "set.3", "y": "set.1", "l": "ink.4", "m": "ink.2",
                        "B": "gold.4", "C": "gold.3", "D": "gold.2", "E": "gold.1", "k": "ink.0"},
    "ashen_choir": {"w": "ash.4", "1": "ash.3", "2": "ash.2", "3": "ash.1", "4": "ash.0",
                    "p": "common.3", "q": "common.2", "r": "common.1",
                    "a": "common.2", "b": "common.1", "c": "common.3",
                    "x": "holy.2", "y": "holy.1", "l": "ink.4", "m": "ink.2",
                    "B": "holy.1", "C": "holy.0", "D": "gold.2", "E": "gold.1", "k": "ink.0"},
}


def set_bellwarden(W):
    k = SET_HK["bellwarden_oath"]
    w = W("set_bellwarden_oath", k,
          "Bellwarden's oath (heavy set): bright steel with gold edges, the set's teal enamel collar and belt, the\n"
          "cracked gold bell on the breastplate (and on the vambraces and greaves), teal enamel under the faulds.\n"
          "Helmet = 3D great helm with the bell in relief and a gold bell finial.", patterns=MAIL)
    _heavy_head(w)
    w.body(top="""
pqqppqqp
pqqppqqp
pqqppqqp
pqqppqqp
""", sides="""
pqqp pqqppqqp pqqppqqp
rqqr qrrqqrrq qrrqqrrq
BCCB BCCCCCCB BCCCCCCB
2112 211BC112 21111112
2112 21BkCD12 21122112
3223 32CkDE23 32233223
4334 43DEED34 43333334
aaaa aaaBCaaa aaaaaaaa
bbbb bbbCDbbb bbbbbbbb
BCCB BCC..CCB BCCCCCCB
3223 322..223 32222223
4334 433..334 43333334
""")
    w.arm(top=ARM_TOP, sides="""
wwww wwww 1111 wwww
2112 2112 2222 2112
2112 2112 2222 2112
BCCB BCCB CCCC BCCB
4444 4444 4444 4444
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
NNNN NNNN NNNN NNNN
BCCB BCCB CCCC BCCB
21C2 2BC2 2222 2112
32D3 3kD3 3333 3223
4334 4334 4444 4334
""")
    _heavy_boots(w)
    # the cracked bell on the greaves as on the vambraces (set table: the bell on every piece)
    w.paint("leg", "front", "_BC_\nBCDD", 0, 8)
    _tasset_legs(w, "belfry")
    return w


def set_ashen_choir(W):
    k = SET_HK["ashen_choir"]
    w = W("set_ashen_choir", k,
          "Ashen choir (heavy set): soot plate with white-gold fittings, the sacred flame on the breastplate, a white\n"
          "surplice collar, and the faulds cut as a rank of organ pipes (white-gold mouths, the tallest at the\n"
          "centre). Helmet = 3D organ-pipe visor helm with a burning crown.", patterns=MAIL)
    _heavy_head(w)
    w.body(top="""
pqqppqqp
pqqppqqp
pqqppqqp
pqqppqqp
""", sides="""
pqqp pqqppqqp pqqppqqp
rqqr qrrqqrrq qrrqqrrq
2ww2 2www1ww2 2wwwwww2
3223 3221x223 32222223
3223 322xyx23 32233223
3333 332yCy33 32233223
4334 4333C334 43333334
llll lllBClll llllllll
mmmm mmmCDmmm mmmmmmmm
2BC2 BC2..2CB 2BC2BC2B
3CD3 CD3..3DC 3CD3CD3C
3k43 k43..34k 3k43k43k
""")
    w.arm(top=ARM_TOP, sides="""
wwww wwww 1111 wwww
2112 2112 2222 2112
3223 3223 3333 3223
BCCB BCCB CCCC BCCB
4444 4444 4444 4444
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
NNNN NNNN NNNN NNNN
1ww1 1ww1 2222 1ww1
3223 3223 3333 3223
3223 3223 3333 3223
4334 4334 4444 4334
""")
    _heavy_boots(w)
    _heavy_legs(w)
    return w


def set_windrunner(W):
    k = {"L": "leather.2", "M": "leather.1", "N": "leather.0", "O": "ink.2",
         "p": "set.3", "q": "set.2", "r": "set.1", "s": "set.0",
         "5": "common.3", "6": "common.2", "7": "common.1", "8": "common.0",
         "x": "physical.2", "y": "set.2", "1": "steel.3", "2": "steel.2"}
    return light(W, "windrunner", keys=k, ident="set_windrunner",
                 note="Windrunner (light set): dark leather over a pale linen shirt, the set-teal wind ribbon as the "
                      "collar, cuffs and boot tops, a white feather bead")


def set_prism_sage(W):
    k = {"5": "common.3", "6": "common.2", "7": "common.1", "8": "ink.5", "9": "ink.4",
         "A": "epic.2", "G": "epic.1", "H": "epic.0",
         "a": "set.1", "b": "set.0", "c": "set.2",
         "x": "hp.2", "y": "lightning.1", "w": "cyan.4", "e": "epic.2", "f": "epic.1"}
    return robe(W, "prism_sage", keys=k, ident="set_prism_sage",
                note="Prism sage (robe set): cold white silk over a set-teal inner robe, violet binding, a rosary "
                     "of spectrum beads (red, yellow, cyan)")


# ============================================================================================ band motifs
# The light / robe templates and the plate legs are shared by every band (same construction, docs/ART.md 무게별
# 언어); the art-director pass (armor-worn critique) found them to be pure recolours, which the bible forbids
# ("밴드 구분은 색만으로 하지 않는다"). Each band now adds one structural motif of its row in the band material
# table on the torso (and the legs for plate), drawn as decals over the template (Worn.paint, '_' keeps).

# light template baldric (right shoulder -> left hip): lit edge T, shade U on the front and back faces
_BALDRIC_F = {**{(r - 2, r): "T" for r in range(2, 9)}, **{(r - 1, r): "U" for r in range(2, 8)}}
_BALDRIC_B = {**{(8 - r, r): "T" for r in range(2, 9)}, **{(9 - r, r): "U" for r in range(2, 9)}}

LIGHT_MOTIF_KEYS = {
    "fields": {"g": "wood.1", "h": "ink.3", "j": "ink.2", "f": "parch.5", "e": "parch.3"},
    "rustwood": {},
    "dunes": {"T": "gold.4", "U": "gold.2"},
    "mire": {},
    "deep": {"T": "void.1", "U": "ink.1"},
    "belfry": {"T": "gold.4", "U": "gold.2"},
    "resonant": {"z": "cyan.2"},
    "windrunner": {},
}


def light_motif(w, band):
    k = w.keys
    k.setdefault("T", k["L"])
    k.setdefault("U", k["M"])
    k.update({kk: v for kk, v in LIGHT_MOTIF_KEYS.get(band, {}).items()})
    w.recolor("body", "front", _BALDRIC_F)
    w.recolor("body", "back", _BALDRIC_B)
    if band == "fields":
        # a quiver on the strap across the back, three cream fletchings over the shoulder (the tracker of the plains)
        w.paint("body", "back", """
_____fef
______eg
_____ghj
____ghj_
___ghj__
__ghj___
_ghj____
ghj_____
hj______
""", 0, 2)
    elif band == "rustwood":
        # bark leather: vertical dark grain over the jerkin (structured streaks, armor_worn.grain), a bronze cog buckle
        w.patterns["G"] = grain("M", "N")
        w.patterns["Q"] = grain("N", "O")
        for face in ("front", "back", "right", "left"):
            u, v, fw, fh = face_rects("body")[face]
            for y in range(v + 2, v + fh):
                for x in range(u, u + fw):
                    c = w.grid["humanoid"][y][x]
                    w.grid["humanoid"][y][x] = {"M": "G", "N": "Q"}.get(c, c)
        w.paint("body", "front", "_12_\n_21_", 1, 7)
    elif band == "dunes":
        # sand-cloth wound sleeves (the wraps of the boots on the forearms and upper arms), a coin bandolier, glass bead
        w.patterns["V"] = wraps("5", "6", "7")
        for face in ("right", "front", "left", "back"):
            w.paint("arm", face, "VVVV\nVVVV\nVVVV\nVVVV", 0, 3)
        w.recolor("body", "front", {(2, 4): "x"})
    elif band == "mire":
        # no baldric: the jerkin is laced shut with an ember thread zig-zag; a tattered moss rag hangs at the back
        w.recolor("body", "front", {xy: "N" for xy in _BALDRIC_F})
        w.paint("body", "front", "xO\nOx\nxO\nOx\nyO", 3, 2)
        w.paint("body", "back", """
pqqppqqp
qrrqqrrq
r.rr.r.r
""", 0, 9)
    elif band == "deep":
        # a void-lit strap, ink wraps on the forearms
        w.patterns["Y"] = wraps("q", "r", "s")
        for face in ("right", "front", "left", "back"):
            w.paint("arm", face, "YYYY\nYYYY\nYYYY", 0, 7)
    elif band == "belfry":
        # a gold bandolier; the crimson scarf's two tails hang over the back
        w.paint("body", "back", """
_____pq_
_____pq_
_____pq_
_____qr_
_____qr_
______r_
""", 0, 2)
    elif band == "resonant":
        # a faceted crystal clasp at the collar; gold-embroidered resonance ring (concentric ripple) on the back
        w.paint("body", "front", "xy\nyz", 3, 1)
        w.recolor("body", "back", {xy: "N" for xy in _BALDRIC_B})
        w.paint("body", "back", """
__1111__
_2____2_
_2_xy_2_
_2_yz_2_
__2222__
""", 0, 2)
    elif band == "windrunner":
        # the wind ribbon as a sash: knotted at the left hip, two tails streaming out (set table: ribbon ends)
        for face, row in (("front", "pqqpqpqq"), ("back", "qqpqqpqq"), ("right", "qpqq"), ("left", "qqpq")):
            w.paint("body", face, row, 0, 7)
        w.paint("body", "front", "_____pq_\n______pr\n_______r", 0, 8)
        w.paint("body", "back", "pq______\nrp______\nr_______", 0, 8)


ROBE_MOTIF_KEYS = {
    "dunes": {"z": "epic.2"},
    "deep": {},
    "belfry": {},
    "resonant": {"z": "cyan.2"},
    "prism_sage": {"z": "epic.2", "s": "set.2", "t": "set.1", "u": "set.0", "v": "set.3"},
}


def robe_motif(w, band):
    w.keys.update(ROBE_MOTIF_KEYS.get(band, {}))
    if band == "fields":
        # a twisted rope girdle (two-pixel strands) knotted at the right hip
        for face, a, b in (("front", "AGGAAGyA", "GGAAGGAA"), ("back", "AGGAAGGA", "GGAAGGAA"),
                           ("right", "AGGA", "GGAA"), ("left", "AGGA", "GGAA")):
            w.paint("body", face, f"{a}\n{b}", 0, 7)
    elif band == "rustwood":
        # torn hem on the skirt and the sleeves, a bark patch sewn on the back
        w.paint("leg", "right", "9.89", 0, 11)
        w.paint("leg", "front", "98.9", 0, 11)
        w.paint("leg", "left", "9.9.", 0, 11)
        w.paint("leg", "back", ".989", 0, 11)
        for face, row in (("right", "8.98"), ("front", "89.8"), ("left", "9.99"), ("back", ".998")):
            w.paint("arm", face, row, 0, 11)
        w.paint("body", "back", "AAG\nGHG\nGGH", 4, 2)
    elif band == "dunes":
        # the rosary becomes a gold sash from the right shoulder to the left hip with a spectrum prism jewel
        w.paint("body", "front", """
AG______
_AG_____
__xy____
__wz____
____AG__
_____AG_
______AG
""", 0, 0)
        w.paint("body", "back", """
_____GHH
____GHH_
___GHH__
__GHH___
_GHH____
GHH_____
HH______
""", 0, 0)
    elif band == "mire":
        # scorched hem: burnt through at the edge, the ember line above it, on the skirt and the sleeves
        w.paint("leg", "right", "f9ff\n.9..", 0, 10)
        w.paint("leg", "front", "9ff9\n9..9", 0, 10)
        w.paint("leg", "left", "ff9f\n..9.", 0, 10)
        w.paint("leg", "back", "f9ff\n.9.9", 0, 10)
        for face, row in (("right", "8.9."), ("front", ".99."), ("left", ".9.8"), ("back", "8..9")):
            w.paint("arm", face, row, 0, 11)
    elif band == "deep":
        # tentacle tassels hang from the belt (ink, void-lit tips); the void eye sigil on the back
        w.paint("body", "front", "_b____b_\nb______b\nx______x", 0, 9)
        w.paint("body", "back", "__b__b__\n_b____b_\n_x____x_", 0, 9)
        w.paint("body", "back", "___bb___\n__bxyb__\n___bb___", 0, 4)
    elif band == "belfry":
        # the silent order's gold padlock on the belt (shackle above, keyhole)
        w.paint("body", "front", "___yy___\n__wxxy__\n__xkxy__\n__yyyy__", 0, 6)
    elif band == "resonant":
        # gold-embroidered resonance ring with a crystal at its heart on the back
        w.paint("body", "back", """
__AAAA__
_G____G_
_G_xy_G_
_G_yz_G_
__HHHH__
""", 0, 2)
    elif band == "prism_sage":
        # the set's teal prism crystal on the back and the spectrum band (red, yellow, cyan, violet) at the hem
        w.paint("body", "back", "___vs___\n__vsst__\n__sttu__\n___tu___", 0, 2)
        for face in ("right", "front", "left", "back"):
            w.paint("leg", face, "xywz", 0, 9)



def cantor_emblem(w, band):
    """The tabard's chest emblem: the cantor's bronze bell in fields (the plain settler choir), the band's motif
    elsewhere, so a cantor of one band is not the other's recolour (critique: 8 identical tabards)."""
    art = {
        "rustwood": "aBCa\nBCEC\nCEDD\naDDa",       # bronze cog boss
        "dunes": "aBCa\nBxxD\nCxyD\naDDa",          # glass-and-brass sun disc
        "mire": "aaxa\naxaa\naaya\nazaa",           # the ember crack running down the cloth
        "deep": "abba\nbxyb\nabba\naaaa",           # the void eye
        "belfry": "_BC_\nBCED\nBECD\nCxyD",         # the bell with a ruby at its mouth
        "resonant": "aBCa\nBx1C\nC12D\naDDa",       # a resonance crystal in a gold setting
    }.get(band)
    if art:
        w.paint("body", "front", art, 2, 3)

def knee_motif(w, band):
    """Plate legs (armor_hero_worn._heavy_boots): one band fitting on the poleyn / greave front."""
    if band == "rustwood":
        w.paint("leg", "front", "_BC_\n_DE_", 0, 6)          # bronze cog boss on the knee
    elif band == "dunes":
        w.paint("leg", "front", "BCCB", 0, 5)                 # brass-rimmed knee cop
        w.paint("leg", "right", "BCCB", 0, 5)
        w.paint("leg", "left", "CDDC", 0, 5)
        w.paint("leg", "front", "_x__\n_x__", 0, 0, layer="humanoid_leggings")   # glass glint on the cuisse
    elif band == "mire":
        w.paint("leg", "front", "__y_\n_x__\nyz__", 0, 8)     # ember seam down the greave
    elif band == "deep":
        w.paint("leg", "front", "_x__\n__y_\n__y_", 0, 8)     # void fissure (zig-zag) down the greave
    elif band == "belfry":
        w.paint("leg", "front", "BCCB", 0, 5)                 # gold-edged knee cop and sabaton
        w.paint("leg", "right", "BCCB", 0, 5)
        w.paint("leg", "left", "CDDC", 0, 5)
        w.paint("leg", "front", "DCCD", 0, 10)
        w.paint("leg", "right", "DCCD", 0, 10)
    elif band == "resonant":
        w.paint("leg", "front", "BCCB\n_x1_\n_12_", 0, 5)           # gold rim + crystal on the knee

BANDS = ["fields", "rustwood", "dunes", "mire", "deep", "belfry", "resonant"]


def assets(W):
    out = []
    for b in BANDS:
        out += [heavy(W, b), heavy_cantor(W, b), light(W, b), robe(W, b)]
    out += [set_bellwarden(W), set_ashen_choir(W), set_windrunner(W), set_prism_sage(W)]
    import gear_unique_armor     # the endgame class sets (mire_boatman, tightrope_troupe)
    out += gear_unique_armor.assets(W)
    return out
