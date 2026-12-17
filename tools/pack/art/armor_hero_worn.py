"""Worn textures of the hero armor sets (docs/ART.md "방어구 디자인 언어"): tundra heavy / light / robe and the
cantor class variant of the heavy set. Layout, face order and role letters: tools/pack/art/armor_worn.py.

The hero sets build depth out of the four vanilla shells instead of painting it flat:
    head +1.0 / hat +1.5   (replaced by the 3D helmet, armor_hero_helms.py; the head texture is a fallback)
    chest  body +1.0  over  leggings body ("waist") +0.5   -> the chest has cut-outs (fauld split) that show
                                                              the under layer (mail, shirt) half a pixel deeper
    boots  legs +0.9  over  leggings legs +0.4             -> knee cops, fur cuffs and hems overlap the leg
                                                              layer; open backs of the knee show it
    wings (elytra model, cantor only)                     -> a real cloak that changes the back silhouette
Cut-outs are only placed where any under layer (another band's leggings, plain skin) still reads as cloth.

Material rendering (same band = same colours, the weight decides how they are drawn):
    metal   high contrast, a frost.2 rime/specular row on every upward ledge, dark under-edge below each plate
    mail    1 px checker of two mid tones (rings), always darker than the plates around it
    leather mid contrast, warm, worn highlights (leather.3) on edges and straps, no white
    wool    low contrast, vertical fold columns (never horizontal stripes), no highlight brighter than ash.4
    fur     cream clumps (2 px), ragged edge cut into the transparent rows
"""
from __future__ import annotations

from armor_worn import wraps

E = "...."  # empty 4-px token

# ============================================================================================ keys
STEEL = {"w": "frost.2", "1": "steel.3", "2": "steel.2", "3": "steel.1", "4": "steel.0"}
FUR = {"p": "parch.5", "q": "parch.4", "r": "parch.3", "s": "parch.2"}
NAVY = {"a": "mp.1", "b": "mp.0", "c": "mp.2"}
FROST = {"x": "frost.1", "y": "frost.0"}
STRAP = {"l": "leather.1", "m": "leather.0"}
BRONZE = {"B": "bronze.3", "C": "bronze.2", "D": "bronze.1", "E": "bronze.0"}
LEATHER = {"L": "leather.3", "M": "leather.2", "N": "leather.1", "O": "leather.0"}
WOOL = {"5": "ash.4", "6": "ash.3", "7": "ash.2", "8": "ash.1", "9": "ash.0"}
WHITE = {"A": "common.3", "G": "common.2", "H": "common.1"}

MAIL = {"M": ("2", "3"), "N": ("3", "4")}


def K(*maps):
    out = {}
    for m in maps:
        out.update(m)
    return out


# ============================================================================================ heavy (vanguard)
def _heavy_head(w):
    # fallback only (the hero helm is a 3D head item): a closed great helm with a rimed brow and dark slit
    w.head(
        top="""
1ww11ww1
w111111w
w111111w
w111111w
w111111w
w111111w
w111111w
11111111
""",
        sides="""
1ww11ww1 1wwwwww1 1ww11ww1
22222222 22222222 22222222
32222223 1wwwwww1 32222223
32222223 4kkkkkk4 32222223
33222233 32211223 33222233
33322333 32211223 33322333
43333334 43322334 43333334
44444444 44444444 44444444
""")


def _heavy_legs(w, tabard=False):
    # leggings: mail haubergeon skirt on the waist (seen through the fauld split), cuisses over mail on the
    # legs, a leather strap behind each thigh. The cantor variant hangs a navy tabard panel over the fronts.
    skirt = ("abab ababbaba abababab\nabab ababbaba abababab\nbbbb bbbbbbbb bbbbbbbb" if tabard else
             "MMMM MMMMMMMM MMMMMMMM\nMMMM MMMMMMMM MMMMMMMM\nNNNN NNNNNNNN NNNNNNNN")
    w.waist(
        sides="""
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
NNNN NNNNNNNN NNNNNNNN
aaaa aaawxaaa aaaaaaaa
bbbb bbbxybbb bbbbbbbb
""" + skirt + "\n")
    front = ["1ww1", "2112", "2112", "3223", "4334", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN"]
    if tabard:
        # navy tabard panel over the thigh plate, bronze hem (the boot shell covers the leg layer from row 5)
        front = ["acca", "abba", "abba", "CBBC", "DCCD", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN"]
    outer = ["1ww1", "2222", "2222", "3333", "4444", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN"]
    inner = ["2222", "3333", "3333", "3333", "4444", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN"]
    back = ["MMMM", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN", "NNNN"]
    w.legs(sides="\n".join(" ".join(t) for t in zip(outer, front, inner, back)),
           top="""
MMMM
MMMM
MMMM
MMMM
""")


def _heavy_boots(w):
    # poleyn (knee cop) over the cuisse edge, greave with a centre ridge, two-lame sabaton; the back of the
    # knee is open (the leg layer's mail shows half a pixel deeper)
    w.boots(
        bottom="""
4444
4334
4334
4444
""",
        sides="""
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
1ww1 1ww1 2112 ....
3223 2112 3223 ....
4334 4334 4334 ....
2222 3113 3333 1ww1
2222 3113 3333 2222
3223 3223 4334 3223
4444 4444 4444 4444
""")


def heavy(W):
    w = W("tundra_heavy", K(STEEL, FUR, NAVY, FROST, STRAP),
          "Hero heavy (vanguard language): frost-steel plate over mail. Breastplate with a lit centre keel and a\n"
          "rimed top ledge, navy belt with a frost buckle, a single deep fauld split at the centre (the mail\n"
          "skirt of the leggings shows half a pixel deeper), three-row pauldron + lame + mail + vambrace + cuff,\n"
          "cuisses over mail, poleyn overlapping the cuisse edge from the boot shell, ridged greave, sabaton.\n"
          "White fur collar. Helmet = 3D crested great helm (head texture is the fallback).",
          patterns=MAIL)
    _heavy_head(w)
    w.body(
        top="""
ppqppqpp
pqqppqqp
pqqppqqp
ppqppqpp
""",
        sides="""
ppqp ppqppqpp ppqppqpp
rqqr qrrqqrrq qrrqqrrq
2ww2 2wwwwww2 2wwwwww2
3223 32211223 32222223
3223 32211223 32233223
3333 33211233 32233223
4334 43322334 43333334
aaaa aaawxaaa aaaaaaaa
bbbb bbbxybbb bbbbbbbb
2ww2 2ww..ww2 2wwwwww2
3223 322..223 32222223
4334 433..334 43333334
""")
    w.arm(
        top="""
wwww
w11w
w11w
1111
""",
        sides="""
wwww wwww 1111 wwww
2112 2112 2222 2112
2112 2112 2222 2112
1ww1 1ww1 2222 1ww1
4444 4444 4444 4444
NNNN NNNN NNNN NNNN
NNNN NNNN NNNN NNNN
NNNN NNNN NNNN NNNN
1ww1 1ww1 2222 1ww1
3223 3223 3333 3223
3223 3223 3333 3223
4334 4334 4444 4334
""")
    _heavy_boots(w)
    _heavy_legs(w)
    return w


# ============================================================================================ heavy (cantor)
def heavy_cantor(W):
    w = W("tundra_heavy__cantor", K(STEEL, FUR, NAVY, FROST, STRAP, BRONZE),
          "Cantor class variant of the tundra heavy set (same item, the wearer's class picks the asset): the\n"
          "vanguard plate kept for the torso and legs, but a navy stole runs over the breastplate from the\n"
          "shoulders to the fauld hem (bronze bells stitched at its ends), a bronze hand bell hangs at the\n"
          "belt, the three-lame pauldron gives way to a navy wool mantle with a bronze hem over one small lame,\n"
          "a navy tabard panel hangs over the leg fronts, and a long navy cloak (wings layer) with bronze\n"
          "borders falls from the shoulders. Helmet = 3D bell helm.",
          patterns=MAIL)
    _heavy_head(w)
    w.body(
        top="""
ppqppqpp
pqqppqqp
pqqppqqp
ppqppqpp
""",
        sides="""
ppqp ppqppqpp ppqppqpp
rqqr qrrqqrrq qrrqqrrq
2ww2 2caaaac2 2wwwwww2
3223 3abaaba3 32222223
3223 3abBCba3 32233223
3333 3aBCEDa3 32233223
4334 3aBECDa3 43333334
aaaa 3BCCCCD3 aaaaaaaa
llll lllwxlll llllllll
2ww2 2ww..ww2 2wwwwww2
3223 322..223 32222223
4334 433..334 43333334
""")
    w.arm(
        top="""
aaaa
acca
acca
aaaa
""",
        sides="""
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
    _heavy_boots(w)
    _heavy_legs(w, tabard=True)
    # cloak: wings back face 10 x 20 (column 0 = the shoulder / outer edge, 9 = the spine; rows 0..19 from the
    # neck down). The outer half (columns 0-4) is what shows from behind - the other wing covers the inner half.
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
DCCCCCCCCC
DEDDDDDDDD
..........
..........
..........
""")
    return w


# ============================================================================================ light
LK = K(LEATHER, FUR, WOOL, FROST, {"1": "steel.3", "2": "steel.2"})


def light(W):
    w = W("tundra_light", LK,
          "Hero light (tracker language): dark leather over grey wool, white fur. Fur collar with a scarf end\n"
          "falling on the left breast (asymmetric), leather jerkin with a V neck showing the wool shirt, a tan\n"
          "baldric from the right shoulder to the left hip with a frost bead, belt with a steel buckle and a\n"
          "pouch on the right hip, short split skirt (the leggings' wool shows through). Arms: leather shoulder\n"
          "cap, wool sleeve with vertical folds, laced bracer, fur cuff, glove. Legs: wool trousers, thigh\n"
          "strap with a pouch, leather knee pad; fur-topped boots with a ragged cuff over the trousers and\n"
          "wrapped shafts. Helmet = 3D fur-lined hood.",
          patterns={"W": wraps("L", "M", "N")})
    w.head(
        top="""
MMMMMMMM
MLLLLLLM
MLLLLLLM
MLLLLLLM
MLLLLLLM
MMMMMMMM
MNNNNNNM
NNNNNNNN
""",
        sides="""
MLLLLLLL MLLLLLLM MLLLLLLM
NMMMMMMM pp....pp NMMMMMMM
NMMMMMMM q......q NMMMMMMM
NNMMMMMN q......q NNMMMMNN
NNMMMMNN p......p NNMMMMNN
NNNMMNNN q......q NNNNNNNN
pqppqppq pqpppqpp pqppqppq
qrqqrqqr qrqrrqrq qrqqrqqr
""")
    w.body(
        top="""
ppqppqpp
pqqppqqp
pqqppqqp
ppqppqpp
""",
        sides="""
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
    w.arm(
        top="""
LLLL
LMML
LMML
MMMM
""",
        sides="""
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
    w.boots(
        bottom="""
OOOO
ONNO
ONNO
OOOO
""",
        sides="""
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
    w.waist(
        sides="""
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
    w.legs(sides="\n".join(" ".join(t) for t in zip(outer, front, inner, back)),
           top="""
6666
6666
6666
6666
""")
    return w


# ============================================================================================ robe
RK = K(WOOL, WHITE, NAVY, FROST, {"w": "frost.2"})


def robe(W):
    w = W("tundra_robe", RK,
          "Hero robe (hermit language): a grey wool over-robe open down the front over a navy inner robe,\n"
          "white binding on the opening edges, a white sash knotted on the left hip with the ends hanging,\n"
          "a frost rosary across the chest from the right shoulder (asymmetric) with a crystal pendant. Wide\n"
          "sleeves with vertical folds, a white cuff and a dark sleeve mouth that hides the hands. The skirt\n"
          "carries the opening down both legs (navy centre panel, white binding) and ends in a white hem band\n"
          "on the boot shell, flared over soft dark shoes. Helmet = 3D cowl with brim, navy veil and mantle.")
    w.head(
        top="""
66666666
66666666
66666666
66666666
66666666
66666666
66666666
66666666
""",
        sides="""
66666666 66666666 66666666
66677666 6......6 66766766
66677766 7......7 67766776
77777766 7......7 67766776
77787777 7baabbb7 77766777
77887777 8babbab8 77877877
88888888 8bbbbab8 78877887
bbbbbbbb bbbbbbbb bbbbbbbb
""")
    w.body(
        top="""
66666666
66666666
66666666
66666666
""",
        sides="""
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
    w.arm(
        top="""
6666
6666
6666
6666
""",
        bottom="""
9999
9999
9999
9999
""",
        sides="""
6666 6666 7777 6666
6676 6766 7777 6676
6676 6766 7777 6676
6676 6766 7777 6676
6676 6766 7877 6676
6676 6766 7877 6676
6676 6766 7877 6676
7787 7877 8888 7787
7787 7877 8888 7787
AAAA AAAA GGGG AAAA
GGGG GGGG HHHH GGGG
8998 8998 9999 8998
""")
    w.boots(
        bottom="""
9999
9889
9889
9999
""",
        sides="""
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
6676 67Ab 7777 6676
7787 78Ab 8888 7787
AAAA AAAA GGGG AAAA
GGGG GGGG HHHH GGGG
9889 9889 9999 9889
""")
    w.waist(
        sides="""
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
    w.legs(sides="\n".join(" ".join(t) for t in zip(outer, front, inner, back)),
           top="""
6666
6666
6666
6666
""")
    return w


def assets(W):
    return [heavy(W), heavy_cantor(W), light(W), robe(W)]
