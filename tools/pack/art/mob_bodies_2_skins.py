"""S skins of mob bodies batch 2 (docs/modules/mob_bodies.md §2.2, §5.3-5.4): equipment assets resona:mob_<id>
drawn with the armor_worn.Worn grammar (64x32 humanoid + humanoid_leggings [+ wings], per-face drawings).

Worn by the mob as chest (body + arms), legs (waist + legs, leggings layer) and, where the mob already wears
boots, feet (lower legs, humanoid layer). The head is a 3D model (mob_bodies_2_heads.py), so the helmet region
is left empty. Unlike player armor, the arm and leg ends are painted (hands, feet): the proto showed green zombie
hands under a player chestplate. Skeleton skins leave bone showing where the brief asks (dune sniper forearms).

Face order per row: body = right | front | left | back (left may be omitted = mirrored right), arm / boots / legs
= outer | front | inner | back (4 each). Upper-case pattern letters expand per texel (see Worn.patterns).
"""
from __future__ import annotations

import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from armor_worn import Worn, wraps  # noqa: E402


def folds(top, keys, hem, length=20):
    """Cloak back face (10 x 20): `top` rows as drawn, then hanging folds - every fold a lit column, two body
    columns and a shade column, darkening down the cloak (keys = (lit, base, shade, deep)), then the `hem` rows."""
    lit, base, shade, deep = keys
    body = length - len(top) - len(hem)
    out = list(top)
    for y in range(body):
        dark = y >= body * 2 // 3
        row = ""
        for x in range(10):
            c = (x + (1 if y >= body // 2 else 0)) % 4
            row += {0: base if dark else lit, 1: shade if dark else base, 2: shade if dark else base,
                    3: deep if dark else shade}[c]
        out.append(row)
    return "\n".join(out + list(hem))


def rows4(*cols):
    """Join four per-face column lists (12 strings each) into Worn 'outer front inner back' rows."""
    return "\n".join(" ".join(t) for t in zip(*cols))


EMPTY4 = ["...."] * 12


# ============================================================================ dune ghoul (zombie)
def dune_ghoul():
    k = {"p": "dye_linen.3", "q": "dye_linen.2", "r": "dye_linen.1", "s": "dye_linen.0",
         "A": "parch.4", "B": "parch.3", "C": "parch.2", "D": "parch.1",
         "e": "dye_ochre.2", "f": "dye_ochre.1", "E": "dye_ochre.0", "g": "cyan.4", "G": "cyan.3", "h": "frost.2"}
    w = Worn("mob_dune_ghoul", k,
             "Dune ghoul (S, zombie; also dune_ghoul_waterbearer): bleached linen wound over the whole body in\n"
             "sloping turns, a sandstone crust grown over the right shoulder and the left shoulder blade with two\n"
             "melted glass shards in it (sky glints), a faded ochre loincloth knotted at the hip, sand-caked foot\n"
             "wraps. Head = 3D sand_wrap_hood.",
             patterns={"W": wraps("p", "q", "r"), "V": wraps("q", "q", "s")})
    w.body(top="BBWWWWWW\nBCWWWWWW\nWWWWWWWW\nWWWWWWWW",
           sides="""
BCBW ABBCWWWW WWWW BWWWWWWW
CDCW BhGCWWWW WWWW CBCWWWWW
DCWW CDCWWWWW WWWW DgCBWWWW
WWWW DCWWWWWW WWWW WDCWWWWW
WWWW WWWWWWWW WWWW WWWWWWWW
WWWW WWWWWWWW WWWW WWWWWWWW
WWWW WWWWWWWW WWWW WWWWWWWW
VVVV VVVVVVVV VVVV VVVVVVVV
eeee eeeeeEee eeee eeeeeeee
ffff ffffeEff ffff ffffffff
EfEf fEfffEfE fEfE EfffEfff
E.E. .E.E.f.E .E.E E.E.E.E.
""")
    arm_outer = ["WWWW"] * 10 + ["VVVV", "rsrs"]
    arm_front = ["WWWW"] * 10 + ["VVVV", "srsr"]
    arm_inner = ["VVVV"] * 10 + ["VVVV", "ssss"]
    arm_back = ["WWWW"] * 10 + ["VVVV", "rsrs"]
    w.arm(top="pqqp\nqppq\nqppq\npqqp", bottom="rssr\nsrrs\nsrrs\nrssr",
          sides=rows4(arm_outer, arm_front, arm_inner, arm_back))
    w.waist(sides="\n".join(["WWWW WWWWWWWW WWWW WWWWWWWW"] * 12))
    leg = ["WWWW"] * 8 + ["VVVV", "CVCV", "DCDC", "DDDD"]
    leg_in = ["VVVV"] * 8 + ["VVVV", "VCVC", "CDCD", "DDDD"]
    w.legs(top="pqqp\nqppq\nqppq\npqqp", sides=rows4(leg, leg, leg_in, leg))
    # feet (humanoid layer, worn on the feet slot): thick sand-caked foot wraps over the ankles, sole painted
    ft = ["...."] * 6 + ["VVVV", "WWWW", "WVWV", "CWCW", "DCDC", "EDED"]
    ft_in = ["...."] * 6 + ["VVVV", "VVVV", "VWVW", "WCWC", "CDCD", "EDED"]
    w.boots(bottom="EDDE\nDEED\nDEED\nEDDE", sides=rows4(ft, ft, ft_in, ft))
    return w


# ============================================================================ salt widow (husk)
def _h(*v):
    """Small deterministic hash for the salt crust layout."""
    n = 2166136261
    for x in v:
        n = ((n ^ (x & 0xFFFF)) * 16777619) & 0xFFFFFFFF
    return n


def salt_crust(w, rows, offset, fill, seed, collar=False):
    """A face ``w`` x ``rows`` of salt crystal clumps over black cloth. The surface is cut into 4 x 4 cells
    (staggered every other column, ``offset`` keeps cells continuous round the body); a cell holds a 3-4 px clump
    with probability fill(y) (0..1, by row): white lit top row, pale facets, grey shadow column and row, a dark
    shadow texel under it on the cloth. Cloth = black with darker pleat columns; ``collar`` = lace top row."""
    grid = [["n"] * w for _ in range(rows)]
    for y in range(rows):
        for x in range(w):
            grid[y][x] = "m" if (x + offset) % 3 == 2 else "n"
    for y in range(rows):
        for x in range(w):
            gx = x + offset
            cx = gx // 4
            cy = (y + 2 * (cx % 2)) // 4
            hh = _h(seed, cx, cy)
            yc = cy * 4 - 2 * (cx % 2)
            if (hh % 1000) / 1000 >= fill(max(0, min(rows - 1, yc + 1))):
                continue
            cw = 3 + (hh >> 11) % 2
            x0 = cx * 4 + (0 if cw == 4 else (hh >> 10) % 2)
            ch = 3 + (hh >> 13) % 2
            y0 = yc + (0 if ch == 4 else (hh >> 12) % 2)
            if not (x0 <= gx < x0 + cw and y0 <= y < y0 + ch):
                if gx >= x0 and gx < x0 + cw and y == y0 + ch:
                    grid[y][x] = "j"                                    # shadow under the clump
                continue
            lx, ly = gx - x0, y - y0
            if ly == 0:
                c = "W" if lx < cw - 1 else "p"
            elif lx == cw - 1:
                c = "r" if ly < ch - 1 else "s"
            elif ly == ch - 1:
                c = "r"
            else:
                c = "q" if (lx + ly) % 2 else "p"
            grid[y][x] = c
    if collar:
        grid[0] = [("W" if (x + offset) % 3 == 1 else "l") for x in range(w)]
    return ["".join(r) for r in grid]


def _join(*faces):
    return "\n".join(" ".join(t) for t in zip(*faces))


def salt_widow():
    k = {"l": "ink.4", "n": "ink.3", "m": "ink.2", "j": "ink.1",
         "W": "physical.2", "p": "physical.1", "q": "common.2", "r": "hair_grey.2", "s": "hair_grey.1"}
    w = Worn("mob_salt_widow", k,
             "Salt widow (S, husk, champion): a black mourning dress gone stiff with salt - clumps of salt crystal\n"
             "(white lit tops, pale facets, grey shadows) crusted over the whole dress with the black cloth showing\n"
             "only in the gaps and pleats, thickest on the shoulders and toward the hem, a lace collar beaded with\n"
             "salt, crusted cuffs over black lace gloves, and a hem that is one solid crust. Head = 3D\n"
             "salt_widow_veil (the champion's violet is the veil's ribbon).")
    bodyf = lambda y: 0.95 if y < 4 else (0.6 if y < 8 else 0.8)  # noqa: E731
    body = [salt_crust(4, 12, 0, bodyf, 1, True), salt_crust(8, 12, 4, bodyf, 1, True),
            salt_crust(4, 12, 12, bodyf, 1, True), salt_crust(8, 12, 16, bodyf, 1, True)]
    w.body(top="""
WpWpWpWp
plWlWllp
pWlWlWlq
qpWpqpWp
""", sides=_join(*body))
    armf = lambda y: 0.95 if y < 4 else (0.55 if y < 9 else 1.0)  # noqa: E731
    arm = [salt_crust(4, 12, o, armf, 2) for o in (0, 4, 8, 12)]
    for a in arm:                                                       # black lace gloves under a crusted cuff
        a[11] = "mjmj"
    w.arm(top="WpWp\npqpq\nqpWp\npqpq", bottom="mjjm\njmmj\njmmj\nmjjm", sides=_join(*arm))
    waistf = lambda y: 0.65  # noqa: E731
    w.waist(sides=_join(salt_crust(4, 12, 0, waistf, 3), salt_crust(8, 12, 4, waistf, 3),
                        salt_crust(4, 12, 12, waistf, 3), salt_crust(8, 12, 16, waistf, 3)))
    # the skirt: crust thickening into a solid salt hem (last three rows), black pleats in the gaps above
    skf = lambda y: 0.75 if y < 6 else 1.0  # noqa: E731
    sk = [salt_crust(4, 12, o, skf, 4) for o in (0, 4, 8, 12)]
    for f in sk:
        f[9] = "".join("W" if (i % 2 == 0) else "p" for i in range(4))
        f[10] = "pqpq"
        f[11] = "rqrq"
    w.legs(top="WpWp\npWpW\nWpWp\npWpW", sides=_join(*sk))
    return w


# ============================================================================ dune sniper (skeleton)
def dune_sniper():
    k = {"A": "parch.4", "B": "parch.3", "C": "parch.2", "D": "parch.1",
         "Y": "dye_ochre.2", "Z": "dye_ochre.1", "X": "dye_ochre.0",
         "L": "leather.3", "M": "leather.2", "N": "leather.1", "O": "leather.0",
         "G": "bronze.3", "H": "bronze.2", "p": "dye_linen.3", "q": "dye_linen.2", "r": "dye_linen.1"}
    w = Worn("mob_dune_sniper", k,
             "Dune sniper (S, skeleton): a sand ghillie poncho of ragged cloth strips (the ribcage shows between the\n"
             "strips at the hem), a leather bandolier from the right shoulder to the left hip with a brass buckle\n"
             "and two pouches, upper arms and shins bound in linen, forearms and knees left bare bone (the brief:\n"
             "팔은 붕대로 반만). Head = 3D dune_sniper_head (hood + brass goggles).",
             patterns={"W": wraps("p", "q", "r")})
    w.body(top="""
ABBBBBBA
BBCBBCBB
BCBBBBCB
BBBBBBBB
""", sides="""
ABBB ALMBBBBA BBBA ABBBBBMA
BBCB BBLMBBCB BCBB BBCBBMLB
BCBC BCBLMCBB CBCB BCBBMLCB
CBCB CBBBLMCB BCBC CBCMLBCB
BCBC BCBBGHMB CBCB BCBLMCBB
CCDC CCNNCLMC CDCC CCMLCCCC
CDCD CDNMDCLM DCDC CDLMDCDC
DCDC DCNNCDCL CDCD DLMCDCDC
D.DC DCDCDCDC CD.D DC.DCD.D
D.D. D.DC.D.D .D.D D..D.D.D
..D. D..D...D .D.. .D...D..
.... ...D.... .... ....D...
""")
    up_o = ["ABBA", "BBCB", "BCBC", "CBCB", "CDCD", "DCDC", "WWWW", "WWWW", "WWWW", "....", "....", "...."]
    up_f = ["ABBA", "BCBB", "CBCB", "BCBC", "CDCD", "DCDC", "WWWW", "WWWW", "WWWW", "....", "....", "...."]
    up_i = ["BCCB", "CBCB", "BCBC", "CDCD", "DCDC", "DDDD", "WWWW", "WWWW", "WWWW", "....", "....", "...."]
    up_b = ["ABBA", "BBCB", "BCBC", "CBCB", "CDCD", "DCDC", "WWWW", "WWWW", "WWWW", "....", "....", "...."]
    w.arm(top="ABBA\nBBBB\nBBBB\nABBA", sides=rows4(up_o, up_f, up_i, up_b))
    w.waist(sides="\n".join(["ZYZY YZYZYZYZ ZYZY YZYZYZYZ"] * 2 + ["XZXZ ZXZXZXZX XZXZ ZXZXZXZX"] +
                            ["CDCD DCDCDCDC CDCD DCDCDCDC"] * 9))
    lg = ["BCBC", "CBCB", "CDCD", "D.DC", "....", "....", "WWWW", "WWWW", "WWWW", "WWWW", "WWWW", "NMNM"]
    lgi = ["CDCD", "DCDC", "DDDD", "D..D", "....", "....", "WWWW", "WWWW", "WWWW", "WWWW", "WWWW", "NNNN"]
    w.legs(top="BCBC\nCBCB\nBCBC\nCBCB", sides=rows4(lg, lg, lgi, lg))
    return w


# ============================================================================ hushed knight family (skeleton)
KNIGHT = {"1": "steel.3", "2": "steel.2", "3": "steel.1", "4": "steel.0", "w": "frost.2", "x": "frost.1",
          "z": "frost.0", "a": "dye_indigo.2", "b": "dye_indigo.1", "c": "dye_indigo.0", "d": "ink.1",
          "L": "leather.2", "N": "leather.1"}
KING = dict(KNIGHT, **{"1": "steel.2", "2": "steel.1", "3": "steel.0", "4": "ink.1", "G": "gold.4", "H": "gold.3",
                       "E": "gold.2", "v": "vio.3", "u": "vio.2", "t": "vio.1", "s": "vio.0", "I": "frost.2",
                       "J": "frost.1", "K": "cyan.3"})


def _knight_body(w, chest_mark):
    """Cuirass: rimed top edge, a centre ridge, the emblem field (chest_mark rows 2-5), two lames, navy fauld."""
    m = chest_mark
    edge = ["21", "22", "22", "32", "32", "33"]
    side = ["2112", "2222", "2222", "3223", "3333", "3333"]
    back = ["21111112", "22222222", "22122122", "32222223", "33222233", "33322333"]
    body = ["w1w1 1ww1ww11 1w1w 1w11ww1w"]
    for n in range(6):
        body.append(f"{side[n]} {edge[n]}{m[n]}{edge[n][::-1]} {side[n]} {back[n]}")
    body += ["1221 12211221 1221 12211221",
             "3443 34433443 3443 34433443",
             "abab abaabaab baba abaabaab",
             "bcbc bcbbcbbc cbcb bcbbcbbc",
             "xzxz zxzzxzzx zxzx zxzzxzzx"]
    w.body(top="w1ww1w1w\n12222221\n12222221\n22222222", sides="\n".join(body))


def _knight_arm(w, trim="w"):
    o = ["1w1w", "2112", "3223", "4334", "2222", "3223", "1ww1", "2112", "2222", "3223", "3443", "NLNL"]
    f = ["w1w1", "2112", "3223", "4334", "2222", "3223", "1ww1", "2112", "2222", "3223", "3443", "LNLN"]
    i = ["1221", "2332", "3333", "4444", "3333", "3333", "2112", "3223", "3333", "3333", "4444", "NNNN"]
    b = ["1w1w", "2112", "3223", "4334", "2222", "3223", "1221", "2112", "2222", "3223", "3443", "NLNL"]
    if trim != "w":
        o, f, b = ([r.replace("w", trim) for r in col] for col in (o, f, b))
    w.arm(top="w1w1\n1221\n1221\n1111", bottom="NLLN\nLNNL\nLNNL\nNLLN", sides=rows4(o, f, i, b))


def _knight_legs(w, sabatons):
    w.waist(sides="\n".join(["2222 22222222 2222 22222222"] * 9 + ["abab abaabaab baba abaabaab",
                                                                    "bcbc bcbbcbbc cbcb bcbbcbbc",
                                                                    "cdcd cdccdccd dcdc cdccdccd"]))
    o = ["2112", "2222", "3223", "3333", "1ww1", "2112", "3223", "2222", "2222", "3223", "3333", "4334"]
    f = ["2112", "2222", "3223", "3333", "w11w", "2xx2", "3223", "2222", "2222", "3223", "3333", "4334"]
    i = ["3333", "3333", "3443", "4444", "2222", "3333", "4444", "3333", "3333", "3443", "4444", "4444"]
    b = ["2222", "3223", "3333", "3443", "2112", "3223", "3443", "3333", "3333", "3443", "4444", "4444"]
    w.legs(top="2222\n2112\n2112\n2222", sides=rows4(o, f, i, b))
    if sabatons:
        e = ["...."] * 8
        so = e + ["1ww1", "2112", "3223", "4444"]
        sf = e + ["w11w", "2112", "3223", "4444"]
        si = e + ["2222", "3333", "3443", "4444"]
        sb = e + ["2112", "3223", "3443", "4444"]
        w.boots(bottom="4444\n4334\n4334\n4444", sides=rows4(so, sf, si, sb))


def hushed_knight():
    w = Worn("mob_hushed_knight", KNIGHT,
             "Hushed knight (S, skeleton): cold Bellwarden plate gone white with hoarfrost on every upward edge,\n"
             "the order's bell emblem on the breastplate scraped out with three diagonal gouges (they broke their\n"
             "oath), two lames over a navy fauld with a frosted hem, articulated pauldrons, gauntlets on leather\n"
             "gloves, cuisses, poleyns and greaves. Head = 3D hushed_knight_helm (bell great helm).")
    _knight_body(w, ["1332", "3k23", "23k3", "323k", "2322", "2332"])
    _knight_arm(w)
    _knight_legs(w, sabatons=False)
    return w


def hushed_captain():
    k = dict(KNIGHT, G="gold.4", H="gold.3", E="gold.2", p="hair_grey.3", q="hair_grey.2", r="hair_grey.1")
    w = Worn("mob_hushed_captain", k,
             "Hushed captain (S, skeleton, elite): the knight's frost-rimed plate with the order's bell emblem\n"
             "still on the breast, inlaid in gold (the elite's one gold point - he kept his oath to the wrong\n"
             "king), a navy wool cloak on the wings layer with a grey fur collar and a frozen hem, sabatons.\n"
             "Head = 3D hushed_captain_helm (bell helm + frozen horsehair crest).")
    _knight_body(w, ["1GG2", "2GH2", "GHHE", "GHHE", "2EE2", "2E22"])
    _knight_arm(w)
    _knight_legs(w, sabatons=True)
    w.wings(back=folds(["pqpqpqpqpq", "qrqrqrqrqr"], ("a", "b", "c", "d"),
                       ["cdzdcdzdcd", "zxzzxzzxzz", "x.x.zx.x.z"]))
    return w


def orvin():
    w = Worn("mob_orvin", KING,
             "Silent King Orvin (S, skeleton, boss): king's plate a full step darker than his knights', gold\n"
             "edging on every plate (crown work), the bell emblem in gold half-swallowed by ice growing out of\n"
             "the right shoulder (frost + sea-glass cyan; the 3D ice cluster is P part orvin_ice), a torn violet\n"
             "royal cloak on the wings layer with a frozen hem and ragged notches, sabatons. Head = 3D orvin_helm.")
    w.body(top="GHHHHHHG\nH222222H\nH222222H\n22222222", sides="""
JIJI GHHHHHHG IJIJ GHHHHHHG
KJIJ 2JI1GG12 2112 21122112
KKJ2 2KJGHHE2 2222 22222222
3K23 32KGHHE2 3223 22122122
3333 322EEE23 3333 32222223
3333 3322E233 3333 33222233
3333 33322333 3333 33322333
GHHG GHHGGHHG GHHG GHHGGHHG
3443 34433443 3443 34433443
vuvu vuvvuvvu uvuv vuvvuvvu
utut uttuttut tutu uttuttut
xzxz zxzzxzzx zxzx zxzzxzzx
""")
    _knight_arm(w, trim="G")
    _knight_legs(w, sabatons=True)
    w.wings(back=folds(["GHGHGHGHGH"], ("v", "u", "t", "s"),
                       ["tstt.ttstt", "stst.tsts.", "zxz..zxzx.", "x.x..x.x..", "x....x....", ".........."]))
    return w


# ============================================================================ frozen chorister (zombie villager)
def frozen_chorister():
    k = {"a": "dye_indigo.2", "b": "dye_indigo.1", "c": "dye_indigo.0", "d": "ink.1",
         "P": "physical.1", "Q": "common.2", "R": "hair_grey.2", "S": "hair_grey.1",
         "w": "frost.2", "x": "frost.1", "z": "frost.0", "g": "hair_grey.3", "h": "hair_grey.2"}
    w = Worn("mob_frozen_chorister", k,
             "Frozen chorister (S, zombie_villager): a navy choir gown to the feet under a white surplice frozen\n"
             "stiff in its folds, icicles hanging from the surplice hem and from the gown's hem, wide surplice\n"
             "sleeves over navy cuffs, frost-grey hands. Head = 3D chorister_head; hand = mob/frozen_hymnal.")
    w.body(top="PQQQQQQP\nQbbbbbbQ\nQbbbbbbQ\nPQQQQQQP", sides="""
PQPQ QPQbbQPQ QPQP PQPQPQPQ
QPQR PQRbbRQP RQPQ QPQRQPQR
QPQR PQRbcRQP RQPQ QPRQPQRQ
PQRQ PQRQRQPQ QRQP PQRQPQRQ
QPRQ QPRQQRPQ QRPQ QPRQQRPQ
QPRQ QPRQQRPQ QRPQ QPRQQRPQ
PQRQ PQRQQRQP QRQP PQRQQRQP
QRQR QRQRRQRQ RQRQ QRQRRQRQ
RSRS RSRSSRSR SRSR RSRSSRSR
wx.x xwx.xwxw x.xw xwx.xwxw
.x.. .x...x.x ..x. .x...x.x
.z.. .....z.. ..z. ...z...z
""")
    o = ["PQPQ", "QPQR", "QPRQ", "PQRQ", "QRQR", "RSRS", "PQPQ", "QRQR", "RSRS", "bcbc", "cdcd", "ghgh"]
    f = ["PQPQ", "PQRQ", "QPRQ", "PQRQ", "QRQR", "RSRS", "QPQP", "RQRQ", "SRSR", "cbcb", "dcdc", "hghg"]
    i = ["QRQR", "QRQR", "RQRQ", "QRQR", "RSRS", "SRSR", "RSRS", "SRSR", "SSSS", "cccc", "dddd", "hhhh"]
    b = ["PQPQ", "QPQR", "QPRQ", "PQRQ", "QRQR", "RSRS", "PQPQ", "QRQR", "RSRS", "bcbc", "cdcd", "ghgh"]
    w.arm(top="PQQP\nQPPQ\nQPPQ\nPQQP", bottom="hggh\nghhg\nghhg\nhggh", sides=rows4(o, f, i, b))
    w.waist(sides="\n".join(["abab abaabaab baba abaabaab"] * 6 + ["bcbc bcbbcbbc cbcb bcbbcbbc"] * 6))
    go = ["abab", "abab", "bbcb", "abab", "bcbb", "babc", "bcbb", "cbcb", "bccb", "cdcd", "xwxw", "x.zx"]
    gf = ["baba", "abab", "bcbb", "abab", "bbcb", "cbab", "bbcb", "bcbc", "bccb", "dcdc", "wxwx", "z.x."]
    gi = ["bcbc", "bcbc", "cbcb", "bcbc", "cbcb", "cccc", "cdcd", "dcdc", "dddd", "dddd", "xzxz", ".z.."]
    gb = ["abab", "abab", "bbcb", "abab", "bcbb", "babc", "bcbb", "cbcb", "bccb", "cdcd", "xwxw", ".x.z"]
    w.legs(top="abab\nbaba\nabab\nbaba", sides=rows4(go, gf, gi, gb))
    return w


# ============================================================================ frostbitten pilgrim (zombie)
def frostbitten_pilgrim():
    k = {"5": "dye_slate.3", "6": "dye_slate.2", "7": "dye_slate.1", "8": "dye_slate.0",
         "w": "physical.2", "W": "frost.2", "x": "frost.1", "y": "hair_blond.3", "Y": "dye_moss.2",
         "p": "parch.3", "P": "parch.2", "q": "parch.1", "g": "hair_grey.3", "h": "hair_grey.2", "j": "hair_grey.1",
         "L": "leather.2", "M": "leather.1", "N": "leather.0"}
    w = Worn("mob_frostbitten_pilgrim", k,
             "Frostbitten pilgrim (S, zombie): a heavy blue-grey pilgrim cloak with a shoulder cape heaped with\n"
             "snow, the Wildflower pilgrims' token at the throat - one faded yellow flower on a green stem, the\n"
             "only warm colour on him (accent) - a rope belt, grey fur mittens, wool leggings and leather foot\n"
             "bindings. Head = 3D frost_pilgrim_hood; hand = mob/pilgrim_staff.")
    w.body(top="wWwwWwww\nwww66www\nWw6666wW\n66666666", sides="""
wWww wwWwwWww wwWw wwWwwwWw
6w66 w66yY66w 66w6 6w66w66w
6666 666YY666 6666 66666666
7667 76677667 7667 76677667
6666 66666666 6666 66666666
6766 66766766 6676 66766766
6766 67766776 6676 67766776
pPpP PpPqPpPp PpPp PpPpPpPp
7777 77767777 7777 77777777
7787 77877877 7877 77877877
7887 78877887 7887 78877887
8888 88888888 8888 88888888
""")
    o = ["wWww", "6w66", "6666", "7667", "6666", "6766", "6766", "7777", "7877", "gggg", "hhgh", "jhhj"]
    f = ["wwWw", "66w6", "6666", "7667", "6666", "6676", "6676", "7777", "7787", "gggg", "hghh", "jhhj"]
    i = ["6666", "6666", "7777", "7777", "7777", "7777", "7777", "7887", "8888", "hhhh", "jjjj", "jjjj"]
    b = ["wWww", "6w66", "6666", "7667", "6666", "6766", "6766", "7777", "7877", "gggg", "hhhh", "jjjj"]
    w.arm(top="wWww\nwwWw\nWwww\nwwwW", bottom="jhhj\nhjjh\nhjjh\njhhj", sides=rows4(o, f, i, b))
    w.waist(sides="\n".join(["7777 77777777 7777 77777777"] * 12))
    lo = ["7777", "7677", "7777", "7767", "7777", "7877", "8787", "LLLM", "MMMM", "pPPp", "LLML", "NNNN"]
    lf = ["7777", "7767", "7777", "7677", "7777", "7787", "7878", "LLLL", "MMML", "pPPp", "LMLL", "NNNN"]
    li = ["8787", "8787", "8888", "8888", "8888", "8888", "8888", "MMMM", "MMMM", "PPPP", "MMMM", "NNNN"]
    lb = ["7777", "7677", "7777", "7767", "7777", "7877", "8787", "MLLL", "MMMM", "pPPp", "LMLL", "NNNN"]
    w.legs(top="7777\n7777\n7777\n7777", sides=rows4(lo, lf, li, lb))
    return w


def all_skins():
    return [dune_ghoul(), salt_widow(), dune_sniper(), hushed_knight(), hushed_captain(), orvin(),
            frozen_chorister(), frostbitten_pilgrim()]
