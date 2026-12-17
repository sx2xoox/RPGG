"""Light worn armor (leather / cloth, hooded): resona:<band>_light. Layout: see armor_worn.py.

Role letters (shared by every light band; the band's key map decides the colours):
    1 2 3 4   primary leather (1 lit, 2 face, 3 shade, 4 crease / seam)
    a b c d   trim (belts, buckles, toggles, embroidery, ornaments)
    p q r s   secondary cloth (hood, shirt, wraps, fur, scarf; p lit ... s dark)
    x y z     accent (feather, beads, studs, glowing eyes, embers)
    v w       feather / glint tones
    k         face shadow / opening (ink.0)
Hoods: the head box is the hood, the hat shell (+1.5) carries what sits proud of it (a feather, a coin
chain, a fur ruff, a gold rim). Light is top-lit and left/right symmetric like the heavy set.
"""

# ============================================================================================ fields
def fields(W):
    k = {"p": "uncommon.2", "q": "uncommon.1", "r": "uncommon.0",
         "1": "leather.3", "2": "leather.2", "3": "leather.1", "4": "leather.0",
         "a": "wood.3", "b": "wood.2", "c": "wood.1",
         "w": "physical.2", "v": "physical.0"}
    w = W("fields_light", k,
          "Ranger: green wool hood and shirt (uncommon ramp) with a white feather tucked in the hood (hat\n"
          "shell), tan leather vest with crossed lacing, wooden-toggle belt, leather bracers, leather trousers\n"
          "with green knee wraps, soft turned-down leather boots.")
    w.head(
        top="""
qqqqqqqq
qqqqqqqq
qqqqqqqq
qqqqqqqq
qqqqqqqq
qqqqqqqq
qqqqqqqq
pppppppp
""",
        sides="""
pppppppp pppppppp pppppppp
qqqqqqqq qqqqqqqq qqqqqqqq
qqrqqqqq qqqqqqqq qqqqqqqq
qqqrqqqq qq....qq qqqqqqqq
qqqqrqqq q......q qqqqqqqq
rqqqqrqq q......q qqqqqqqq
rrqqqqrq r......r rrqqqqrr
rrrrrrrr r......r rrrrrrrr
""",
        hat="""
.w...... ........ ........ ........
.ww..... ........ ........ ........
..vww... ........ ........ ........
....vw.. ........ ........ ........
......v. ........ ........ ........
........ ........ ........ ........
........ ........ ........ ........
........ ........ ........ ........
""")
    w.body(
        top="""
11111111
11qqqq11
11qqqq11
11111111
""",
        sides="""
1111 11qqqq11 11111111
2222 122qq221 22222222
2222 12211221 22222222
2222 122qq221 22222222
2222 12211221 22222222
2222 12222221 22222222
2222 22222222 22222222
3333 33333333 33333333
bbbb bbbacbbb bbbbbbbb
2222 22244222 22222222
2222 22244222 22222222
3333 33344333 33333333
"""
)
    w.arm(
        top="""
pppp
pppp
pppp
pppp
""",
        sides="""
pppp pppp qqqq pppp
qqqq qqqq qqqq qqqq
qqqq qqqq rrrr qqqq
qqqq qqqq rrrr qqqq
qqqq qqqq rrrr qqqq
qqqq qqqq rrrr qqqq
qqqq qqqq rrrr qqqq
rrrr rrrr rrrr rrrr
1111 1111 2222 1111
3333 3333 4444 3333
2222 2222 3333 2222
3333 3333 4444 3333
""")
    w.boots(
        bottom="""
4444
4444
4444
4444
""",
        sides="""
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
1111 1111 1111 1111
3333 3333 3333 3333
2222 2222 3333 2222
2222 2222 3333 2222
4444 4444 4444 4444
""")
    w.waist(
        sides="""
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
bbbb bbbacbbb bbbbbbbb
2222 22222222 22222222
2222 22222222 22222222
2222 22222222 22222222
3333 33333333 33333333
""")
    w.legs(
        top="""
2222
2222
2222
2222
""",
        sides="""
1111 1111 2222 1111
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
pppp pppp qqqq pppp
qqqq qqqq rrrr qqqq
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
4444 4444 4444 4444
""")
    return w


# ========================================================================================== rustwood
def rustwood(W):
    from armor_worn import grain
    k = {"1": "wood.3", "2": "wood.2", "3": "wood.1", "4": "wood.0",
         "p": "rust.3", "q": "rust.2", "r": "rust.1", "s": "rust.0",
         "a": "bronze.3", "b": "bronze.2", "c": "bronze.1",
         "y": "rust.3"}
    w = W("rustwood_light", k,
          "Bark leather: wood-ramp leather with dark vertical bark grain in a regular offset (brick) rhythm,\n"
          "rust-dyed hood rim (hat shell) and shirt with pale running stitches, bronze buckles and studs,\n"
          "rust knee patches, buckled bark boots.",
          patterns={"G": grain("2", "3"), "H": grain("3", "4")})
    w.head(
        top="""
GGGGGGGG
GGGGGGGG
GGGGGGGG
GGGGGGGG
GGGGGGGG
GGGGGGGG
GGGGGGGG
11111111
""",
        sides="""
11111111 11111111 11111111
GGGGGGGG GGGGGGGG GGGGGGGG
GGGGGGGG GG....GG GGGGGGGG
GGGGGGGG G......G GGGGGGGG
GGGGGGGG G......G GGGGGGGG
HHHHHHHH H......H HHHHHHHH
HHHHHHHH H......H HHHHHHHH
44444444 4......4 44444444
""",
        hat="""
........ ........ ........
........ ........ ........
........ .qqqqqq. ........
........ q......q ........
........ q......q ........
........ r......r ........
........ r......r ........
........ s......s ........
""")
    w.body(
        top="""
GGGGGGGG
GrrrrrrG
GrrrrrrG
GGGGGGGG
""",
        sides="""
1111 1qqqqqq1 11111111
GGGG GGqrrqGG GGGGGGGG
GGGG GGGrrGGG GGGGGGGG
GGGG GGGbbGGG GGGGGGGG
GGGG GGGGGGGG GGGGGGGG
GGGG GGGGGGGG GGGGGGGG
HHHH HHHHHHHH HHHHHHHH
HHHH HHHHHHHH HHHHHHHH
cccc ccbaabcc cccccccc
GGGG GGGGGGGG GGGGGGGG
HHHH HHHHHHHH HHHHHHHH
4444 44444444 44444444
""")
    w.arm(
        top="""
qqqq
qqqq
qqqq
qqqq
""",
        sides="""
qqqq qqqq rrrr qqqq
rrrr rrrr ssss rrrr
ryrr rrrr ssss rrry
rrrr rrrr ssss rrrr
ryrr rrrr ssss rrry
rrrr rrrr ssss rrrr
ryrr rrrr ssss rrry
ssss ssss ssss ssss
1111 1111 2222 1111
GGGG GbGG HHHH GGGG
HHHH HHHH HHHH HHHH
4444 4444 4444 4444
""")
    w.boots(
        bottom="""
4444
4444
4444
4444
""",
        sides="""
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
1111 1111 1111 1111
GGGG GGGG HHHH GGGG
cccc cbac cccc cccc
HHHH HHHH HHHH HHHH
4444 4444 4444 4444
""")
    w.waist(
        sides="""
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
cccc ccbaabcc cccccccc
GGGG GGGGGGGG GGGGGGGG
GGGG GGGGGGGG GGGGGGGG
HHHH HHHHHHHH HHHHHHHH
4444 44444444 44444444
""")
    w.legs(
        top="""
GGGG
GGGG
GGGG
GGGG
""",
        sides="""
GGGG GGGG HHHH GGGG
GGGG GGGG HHHH GGGG
GGGG GGGG HHHH GGGG
GGGG GGGG HHHH GGGG
GGGG qqqq HHHH GGGG
GGGG ryrr HHHH GGGG
GGGG rrrr HHHH GGGG
GGGG GGGG HHHH GGGG
GGGG GGGG HHHH GGGG
HHHH HHHH HHHH HHHH
HHHH HHHH HHHH HHHH
4444 4444 4444 4444
""")
    return w


# ============================================================================================= dunes
def dunes(W):
    from armor_worn import wraps
    k = {"p": "parch.4", "q": "parch.3", "r": "parch.2", "s": "parch.1",
         "1": "leather.3", "2": "leather.2", "3": "leather.1", "4": "leather.0",
         "a": "gold.4", "b": "gold.3", "c": "gold.2",
         "x": "cyan.4", "y": "cyan.2", "e": "parch.5"}
    w = W("dunes_light", k,
          "Sand wraps: parch cloth wound in diagonal turns over the head, body, sleeves and shins, a face veil\n"
          "over nose and mouth, a chain of gold coins with a glass bead hanging across the brow (hat shell),\n"
          "brown leather baldric and bracers, coin belt with glass beads.",
          patterns={"W": wraps("e", "p", "q")})
    w.head(
        top="""
WWWWWWWW
WWWWWWWW
WWWWWWWW
WWWWWWWW
WWWWWWWW
WWWWWWWW
WWWWWWWW
pppppppp
""",
        sides="""
pppppppp pppppppp pppppppp
WWWWWWWW WWWWWWWW WWWWWWWW
WWWWWWWW WWWWWWWW WWWWWWWW
WWWWWWWW p......p WWWWWWWW
WWWWWWWW q......q WWWWWWWW
WWWWWWWW pppppppp WWWWWWWW
WWWWWWWW qqrqqrqq WWWWWWWW
rrrrrrrr rrsrrsrr rrrrrrrr
""",
        hat="""
........ ........ ........
........ ........ ........
........ a.b.b.a. ........
.......a .c.xy.c. ........
........ ...cc... ........
........ ........ ........
........ ........ ........
........ ........ ........
""")
    w.body(
        top="""
pppppppp
WWWWWWWW
WWWWWWWW
pppppppp
""",
        sides="""
pppp 12pppppp pppppp12
WWWW W12WWWWW WWWWW12W
WWWW WW12WWWW WWWW12WW
WWWW WWW12WWW WWW12WWW
WWWW WWWW12WW WW12WWWW
WWWW WWWWW12W W12WWWWW
WWWW WWWWWW12 12WWWWWW
qqqq qqqqqqq2 2qqqqqqq
aaaa abaxabaa aabaabaa
WWWW WWWWWWWW WWWWWWWW
WWWW WWWWWWWW WWWWWWWW
rrrr rsrrsrrs rsrrsrrs
""")
    w.arm(
        top="""
pppp
pppp
pppp
pppp
""",
        sides="""
pppp pppp pppp pppp
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
rrrr rrrr rrrr rrrr
1111 1111 2222 1111
2222 2c22 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
4444 4444 4444 4444
""")
    w.boots(
        bottom="""
4444
4444
4444
4444
""",
        sides="""
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
rrrr rrrr rrrr rrrr
4444 4444 4444 4444
""")
    w.waist(
        sides="""
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
aaaa abaxabaa aabaabaa
pppp pppppppp pppppppp
pppp WWWWWWWW pppppppp
pppp WWWWWWWW pppppppp
qqqq qqqqqqqq qqqqqqqq
""")
    w.legs(
        top="""
pppp
pppp
pppp
pppp
""",
        sides="""
pppp pppp qqqq pppp
pppp pppp qqqq pppp
pppp WWWW qqqq pppp
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
qqqq qqqq rrrr qqqq
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
rrrr rrrr rrrr rrrr
""")
    return w


# ============================================================================================ tundra
def tundra(W):
    k = {"p": "parch.5", "q": "parch.4", "r": "parch.3", "s": "parch.2",
         "1": "leather.2", "2": "leather.1", "3": "leather.0", "4": "ink.1",
         "a": "bronze.2", "b": "bronze.1",
         "x": "frost.2", "y": "frost.1", "z": "frost.0"}
    w = W("tundra_light", k,
          "Fur-lined trapper: dark brown leather hood and parka (leather.1/.0) with a thick white fur ruff\n"
          "around the face (hat shell), fur collar, cuffs, ragged hem and boot tops (clumped tufts), a string of\n"
          "frost beads slung across the chest, bronze toggles.")
    w.head(
        top="""
22222222
22222222
22222222
22222222
22222222
22222222
22222222
11111111
""",
        sides="""
11111111 11111111 11111111
22222222 22222222 22222222
22222222 2......2 22222222
22222222 2......2 22222222
22222222 3......3 22222222
22222222 3......3 22222222
ppqppqpp p......p ppqppqpp
qqrqqrqq q......q qqrqqrqq
""",
        hat="""
........ ........ ........
......pq ppqppqpp ........
......qr q......q ........
......p. p......p ........
......q. q......q ........
......p. p......p ........
......q. qr....rq ........
........ ........ ........
""")
    w.body(
        top="""
ppqppqpp
qqrqqrqq
ppqppqpp
qqrqqrqq
""",
        sides="""
ppqp ppqppqpp ppqppqpp
qqrq qqrqqrqq qqrqqrqq
r11r r11r1xr1 r11r11r1
2222 2222y222 22222222
2222 2a2x222a 22222222
2222 222y2222 22222222
2222 22x22222 22222222
3333 3y333333 33333333
2222 2a22222a 22222222
ppqp ppqppqpp ppqppqpp
qqrq qqrqqrqq qqrqqrqq
r.rr r.rr.rr. r.rr.rr.
""")
    w.arm(
        top="""
1111
1111
1111
1111
""",
        sides="""
1111 1111 2222 1111
2222 2222 2222 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
2222 2222 3333 2222
ppqp ppqp qqrq ppqp
qqrq qqrq rrsr qqrq
rsrr rsrr ssss rsrr
""")
    w.boots(
        bottom="""
4444
4444
4444
4444
""",
        sides="""
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
ppqp ppqp qqrq ppqp
qqrq qqrq rrsr qqrq
r22r r22r 3333 r22r
2222 2a22 3333 2222
4444 4444 4444 4444
""")
    w.waist(
        sides="""
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
3333 333ab333 33333333
2222 22222222 22222222
2222 22222222 22222222
2222 22222222 22222222
3333 33333333 33333333
""")
    w.legs(
        top="""
2222
2222
2222
2222
""",
        sides="""
1111 1111 2222 1111
2222 2222 2222 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2332 3333 2222
2222 3223 3333 2222
2222 2332 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
4444 4444 4444 4444
""")
    return w


# ============================================================================================== mire
def mire(W):
    k = {"1": "ash.3", "2": "ash.2", "3": "ash.1", "4": "ash.0",
         "p": "xp.1", "q": "xp.0", "r": "ink.2",
         "x": "fire.2", "y": "fire.0", "z": "fire.1"}
    w = W("mire_light", k,
          "Mire stalker: soot-black leather hood whose shadowed face shows two ember eyes, tattered moss-green\n"
          "scarf and hem wraps (xp ramp, ragged edges), soot leather laced up the front with a glowing ember\n"
          "cord and an ember-lit belt (fire ramp), moss cuff and shin wraps.")
    w.head(
        top="""
22222222
22222222
22232222
22232222
22232222
22232222
22222222
11111111
""",
        sides="""
11111111 11111111 11111111
22222222 22222222 22222222
22222222 2kkkkkk2 22222222
22222222 2kkkkkk2 22222222
22222222 3kxkkxk3 22222222
22222222 3kkkkkk3 22222222
pqppqppq pqpppqpp pqppqppq
qrqqrqqr qrq.qrqq qrqqrqqr
"""
)
    w.body(
        top="""
pqppqppq
qqqqqqqq
qqqqqqqq
pqppqppq
""",
        sides="""
pqpp pqpppqpp pqpppqpp
qrqq qrqqqrqq qrqqqrqq
r22r .r2yy2r. .r2222r.
2222 222y2222 22222222
2222 2222y222 22222222
2222 222y2222 22222222
2222 2222y222 22222222
3333 333y3333 33333333
4444 44zyyz44 44444444
2222 22222222 22222222
qpqq qpqqqpqq qpqqqpqq
r.rq .rq.r.rq r.rq.rq.
""")
    w.arm(
        top="""
1111
1111
1111
1111
""",
        sides="""
1111 1111 2222 1111
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
pqpp pqpp qqqq pqpp
qrqq qrqq rrrr qrqq
pqpp pqpp qqqq pqpp
qr.q .rqr r.rr qr.q
""")
    w.boots(
        bottom="""
4444
4444
4444
4444
""",
        sides="""
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
pqpp pqpp qqqq pqpp
qrqq qrqq rrrr qrqq
2222 2222 3333 2222
3333 2112 3333 3333
4444 4444 4444 4444
""")
    w.waist(
        sides="""
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
4444 44zyyz44 44444444
2222 22222222 22222222
2222 22222222 22222222
2222 22222222 22222222
3333 33333333 33333333
""")
    w.legs(
        top="""
2222
2222
2222
2222
""",
        sides="""
1111 1111 2222 1111
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2112 3333 2222
2222 3223 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
4444 4444 4444 4444
""")
    return w


# ============================================================================================== deep
def deep(W):
    from armor_worn import wraps
    k = {"1": "vio.3", "2": "vio.2", "3": "vio.1", "4": "vio.0",
         "t": "ink.5", "p": "ink.4", "q": "ink.3", "r": "ink.2", "s": "ink.1",
         "x": "void.2", "y": "void.1"}
    w = W("deep_light", k,
          "Abyss skulker: violet leather hood with a shadowed face and two glowing void eyes, ink-black wraps\n"
          "wound in diagonal turns over the mouth, forearms and shins (ink ramp), rows of glowing void studs\n"
          "along the jerkin seams.",
          patterns={"W": wraps("t", "p", "r")})
    w.head(
        top="""
22222222
22222222
22222222
22222222
22222222
22222222
22222222
11111111
""",
        sides="""
11111111 11111111 11111111
22222222 22222222 22222222
22222222 2kkkkkk2 22222222
22222222 2kkkkkk2 22222222
22222222 3kxkkxk3 22222222
33333333 3kkkkkk3 33333333
WWWWWWWW WWWWWWWW WWWWWWWW
qrqqrqqr rqqrqqrq qrqqrqqr
""")
    w.body(
        top="""
22222222
22222222
22222222
22222222
""",
        sides="""
1111 11111111 11111111
2222 22222222 22222222
2y22 2y2222y2 2y2222y2
2222 22pq2222 22222222
2222 222pq222 2y2222y2
2y22 2y22pq22 22222222
2222 22222pq2 2y2222y2
3333 3y3333p3 33333333
WWWW WWWWWWWW WWWWWWWW
3333 33333333 33333333
3333 3y3333y3 33333333
4444 44444444 44444444
""")
    w.arm(
        top="""
1111
1111
1111
1111
""",
        sides="""
1111 1111 2222 1111
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
rrrr rrrr rrrr rrrr
""")
    w.boots(
        bottom="""
ssss
ssss
ssss
ssss
""",
        sides="""
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
ssss ssss ssss ssss
""")
    w.waist(
        sides="""
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
WWWW WWWWWWWW WWWWWWWW
2222 22222222 22222222
2222 22222222 22222222
2y22 2y2222y2 2y2222y2
3333 33333333 33333333
""")
    w.legs(
        top="""
2222
2222
2222
2222
""",
        sides="""
1111 1111 2222 1111
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2xy2 3333 2222
2222 2yy2 3333 2222
2222 2222 3333 2222
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
WWWW WWWW qqqq WWWW
rrrr rrrr rrrr rrrr
""")
    return w


# ============================================================================================ belfry
def belfry(W):
    k = {"1": "ink.6", "2": "ink.5", "3": "ink.4", "4": "ink.3",
         "a": "gold.5", "b": "gold.4", "c": "gold.3", "d": "gold.2",
         "p": "hp.2", "q": "hp.1", "r": "hp.0"}
    w = W("belfry_light", k,
          "Bell-tower scout: black leather hood rimmed in gold (hat shell), crimson scarf (hp ramp) wound\n"
          "high over the mouth with one tail hanging on the chest, crossed gold-studded bandolier, gold belt\n"
          "plate, gold-rimmed bracers and boot buckles, gold knee studs.")
    w.head(
        top="""
33333333
33333333
33333333
33333333
33333333
33333333
33333333
22222222
""",
        sides="""
22222222 22222222 22222222
33333333 33333333 33333333
33333333 3......3 33333333
33333333 3......3 33333333
33343333 3......3 33333333
33334333 pqppqppq 33333333
pqppqppq qppqppqp pqppqppq
qrqqrqqr rqqrqqrq qrqqrqqr
""",
        hat="""
........ ........ ........
........ .bbbbbb. ........
........ c......c ........
........ c......c ........
........ d......d ........
........ ........ ........
........ ........ ........
........ ........ ........
""")
    w.body(
        top="""
pqpppqpp
33333333
33333333
33333333
""",
        sides="""
pqpp pqppqppq pqppqppq
3333 3pq3333c 3333333c
3333 3pq333b3 333333b3
3333 3pq33c33 33333c33
3333 3qr3b333 3333b333
3333 33rc3333 3333c333
3333 33b33333 333b3333
4444 4c444444 44c44444
aaaa bbbaabbb bbbbbbbb
3333 33333333 33333333
3333 33333333 33333333
4444 44444444 44444444
""")
    w.arm(
        top="""
2222
2222
2222
2222
""",
        sides="""
2222 2222 3333 2222
3333 3333 3333 3333
3333 3333 4444 3333
3333 3333 4444 3333
3333 3333 4444 3333
3333 3333 4444 3333
3333 3333 4444 3333
cccc cccc dddd cccc
3333 3333 4444 3333
3b33 3333 4444 33b3
3333 3333 4444 3333
cccc cccc dddd cccc
""")
    w.boots(
        bottom="""
4444
4444
4444
4444
""",
        sides="""
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
2222 2222 2222 2222
3333 3333 4444 3333
cccc cbac dddd cccc
3333 3333 4444 3333
4444 4444 4444 4444
""")
    w.waist(
        sides="""
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
cccc cccbbccc cccccccc
3333 33333333 33333333
3333 33333333 33333333
3333 33333333 33333333
4444 44444444 44444444
""")
    w.legs(
        top="""
3333
3333
3333
3333
""",
        sides="""
2222 2222 3333 2222
3333 3333 3333 3333
3333 3333 4444 3333
3333 3333 4444 3333
3333 3bc3 4444 3333
3333 3cd3 4444 3333
3333 3333 4444 3333
3333 3333 4444 3333
3333 3333 4444 3333
3333 3333 4444 3333
4444 4444 4444 4444
4444 4444 4444 4444
""")
    return w


# ========================================================================================== resonant
def resonant(W):
    k = {"1": "cyan.4", "2": "cyan.3", "3": "cyan.2", "4": "cyan.1",
         "a": "gold.5", "b": "gold.4", "c": "gold.3",
         "p": "parch.5", "q": "parch.4", "r": "parch.3",
         "x": "cyan.5", "y": "cyan.4", "z": "cyan.2"}
    w = W("resonant_light", k,
          "Resonance courier: teal leather hood and vest (cyan ramp) embroidered with gold resonance arcs,\n"
          "cream linen shirt (parch) at the neck and sleeves, a faceted crystal clasp at the throat, gold side\n"
          "seams down the trousers, teal bracers and boots with gold rims.")
    w.head(
        top="""
33333333
33333333
33333333
33333333
33333333
33333333
33333333
22222222
""",
        sides="""
22222222 22222222 22222222
33333333 3bbbbbb3 33333333
33bc3333 3......3 33333333
3b33c333 3......3 33333333
3b333c33 3......3 33333333
33333333 3......3 33333333
33333333 3......3 33333333
44444444 4......4 44444444
""")
    w.body(
        top="""
33333333
33pppp33
33pppp33
33333333
""",
        sides="""
3333 33pppp33 33333333
3333 c33pp33b 3bc33cb3
3333 b3xyyz3c 3b3333c3
3bb3 b32yz23c 3b3333c3
3333 c333333b 3bc33cb3
3333 33333333 33333333
3333 33333333 33333333
4444 44444444 44444444
cccc cccbbccc cccccccc
3333 33333333 33333333
3333 33333333 33333333
4444 44444444 44444444
""")
    w.arm(
        top="""
pppp
pppp
pppp
pppp
""",
        sides="""
pppp pppp pppp pppp
qqqq qqqq qqqq qqqq
qqqq qqqq rrrr qqqq
qrqq qqqq rrrr qqrq
qrqq qqqq rrrr qqrq
qqqq qqqq rrrr qqqq
rrrr rrrr rrrr rrrr
bbbb bbbb cccc bbbb
3333 3333 4444 3333
3333 3333 4444 3333
3333 3333 4444 3333
cccc cccc cccc cccc
""")
    w.boots(
        bottom="""
4444
4444
4444
4444
""",
        sides="""
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
bbbb bbbb cccc bbbb
3333 3333 4444 3333
3333 3xy3 4444 3333
3333 3333 4444 3333
4444 4444 4444 4444
""")
    w.waist(
        sides="""
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
.... ........ ........
cccc cccbbccc cccccccc
3333 33333333 33333333
3333 33333333 33333333
3333 33333333 33333333
4444 44444444 44444444
""")
    w.legs(
        top="""
3333
3333
3333
3333
""",
        sides="""
2b22 2222 3333 22b2
3b33 3333 3333 33b3
3b33 3333 3333 33b3
3b33 3333 3333 33b3
3b33 3333 3333 33b3
3c33 3333 3333 33c3
3b33 3333 3333 33b3
3b33 3333 3333 33b3
3b33 3333 3333 33b3
3b33 3333 3333 33b3
3c33 3333 3333 33c3
4444 4444 4444 4444
""")
    return w


def assets(W):
    return [fields(W), rustwood(W), dunes(W), tundra(W), mire(W), deep(W), belfry(W), resonant(W)]
