"""Heavy worn armor (plate / mail): resona:<band>_heavy. Layout and role letters: see armor_worn.py.

Role letters (shared by every heavy band; the band's key map decides the colours):
    1 2 3 4 5 primary plate ramp (1 lit edge, 2 face, 3 shade, 4 crease / under-edge, 5 deepest)
    a b c d   trim (rims, bands, straps, brass/bronze/gold; a lit ... d dark)
    p q r s   secondary (mail, cloth, fur, exposed iron; p lit ... s dark)
    x y z     accent (rivets, gems, glow, embers, rime; x bright ... z dark)
    w         glint
    k         slit / opening (ink.0)
    L M N     mail checker (lit / mid / shade) where the band has mail
Light: top-lit and left/right symmetric (limbs share mirrored UVs, the client adds its own directional
light); the lower edge of every plate darkens, ridges carry a lit/shade pixel pair.
"""

# ============================================================================================ fields
FIELDS = {"1": "steel.3", "2": "steel.2", "3": "steel.1", "4": "steel.0",
          "a": "leather.3", "b": "leather.2", "c": "leather.1", "d": "leather.0",
          "p": "steel.3", "q": "steel.2", "r": "steel.1", "s": "steel.0",
          "x": "bronze.3", "y": "bronze.2", "z": "bronze.1"}
MAIL = {"L": ("p", "q"), "M": ("q", "r"), "N": ("r", "s")}


def fields(W):
    w = W("fields_heavy", FIELDS,
          "Settler's mail: steel ring coif + hauberk + chausses, plain iron nasal cap (hat shell),\n"
          "leather shoulder pads / bracers / belt / boot cuffs, iron knee cops, bronze buckles and rivets.",
          patterns=MAIL)
    w.head(
        top="""
MMMMMMMM
MMMMMMMM
MMMMMMMM
MMMMMMMM
MMMMMMMM
MMMMMMMM
MMMMMMMM
MMMMMMMM
""",
        sides="""
LLLLLLLL LLLLLLLL LLLLLLLL
MMMMMMMM MMMMMMMM MMMMMMMM
MMMMMMMM MMMMMMMM MMMMMMMM
MMMMMMMM M......M MMMMMMMM
MMMMMMMM M......M MMMMMMMM
MMMMMMMM M......M MMMMMMMM
MMMMMMMM MM....MM NNNNNNNN
NNNNNNNN NMMMMMMN NNNNNNNN
""",
        hat_top="""
22213222
11113111
11113111
11113111
11113111
11113111
11113111
22213222
""",
        hat="""
11111111 11111111 11111111
22222222 22213222 22213222
22222222 22213222 22213222
bbbbybbb bybbbbyb bbbbbbbb
........ ...13... ........
........ ...33... ........
........ ........ ........
........ ........ ........
""")
    w.body(
        top="""
MMMMMMMM
LLLLLLLL
LLLLLLLL
LLLLLLLL
""",
        sides="""
LLLL LLLLLLLL LLLLLLLL
LLLL LLLLLLLL LLLLLLLL
MMMM MMMMMMMM MMMMMMMM
MMMM MMMMMMMM MMMMMMMM
MMMM MMMMMMMM MMMMMMMM
MMMM MMMMMMMM MMMMMMMM
MMMM MMMMMMMM MMMMMMMM
MMMM MMMMMMMM MMMMMMMM
bbbb bbbxzbbb bbbbbbbb
NNNN NNNNNNNN NNNNNNNN
MMMM MMMMMMMM MMMMMMMM
NNNN NNNNNNNN NNNNNNNN
""")
    w.arm(
        top="""
aaaa
aaaa
aaaa
aaaa
""",
        sides="""
aaaa aaaa bbbb aaaa
bbbb bbbb cccc bbbb
bybb bbbb cccc bbbb
cccc cccc dddd cccc
NNNN NNNN NNNN NNNN
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
aaaa aaaa bbbb aaaa
bbbb bbbb cccc bbbb
cccc cccc dddd cccc
""")
    w.boots(
        bottom="""
dddd
dddd
dddd
dddd
""",
        sides="""
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
aaaa aaaa bbbb aaaa
bbyb bbbb cccc bbbb
2222 2112 3333 2222
3333 2222 3333 3333
dddd dddd dddd dddd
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
bbbb bbbxzbbb bbbbbbbb
NNNN NNNNNNNN NNNNNNNN
MMMM MMMMMMMM MMMMMMMM
MMMM MMMMMMMM MMMMMMMM
MMMM MMMMMMMM MMMMMMMM
""")
    w.legs(
        top="""
MMMM
MMMM
MMMM
MMMM
""",
        sides="""
LLLL LLLL NNNN LLLL
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
MMMM 2112 NNNN MMMM
cccc 3223 cccc cccc
MMMM M33M NNNN MMMM
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
MMMM MMMM NNNN MMMM
NNNN NNNN NNNN NNNN
NNNN NNNN NNNN NNNN
""")
    return w


# ========================================================================================== rustwood
RUSTWOOD = {"1": "rust.3", "2": "rust.2", "3": "rust.1", "4": "rust.0",
            "p": "steel.3", "q": "steel.2", "r": "steel.1", "s": "steel.0",
            "a": "bronze.3", "b": "bronze.2", "c": "bronze.1"}


def rustwood(W):
    w = W("rustwood_heavy", RUSTWOOD,
          "Rust-iron plate: corroded iron (rust ramp, lit upper half / dark lower half of every plate), rubbed\n"
          "back to bright iron on the gorget, waist rim, elbow and knee cops; T-visor great helm with steel ear\n"
          "bosses and a toothed bronze cog comb (hat shell); steel cog boss on the breastplate; bronze rivets.")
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
22222222 11111111 22222222
22222222 22222222 22222222
2222q222 22222222 22222222
222qpr22 3kkkkkk3 22222222
2222r322 222kk222 2a2222a2
33333333 2a3kk3a2 33333333
33333333 333kk333 33333333
44444444 44444444 44444444
""",
        hat_top="""
...ab...
...cc...
...ab...
...cc...
...ab...
...cc...
...ab...
...cc...
""",
        hat="""
........ ...ab... ...ab...
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
""")
    w.body(
        top="""
qqqqqqqq
11111111
11111111
qqqqqqqq
""",
        sides="""
qqqq rqqqqqqr rqqqqqqr
1111 41111114 41111114
2222 42213224 42222224
2222 422pq224 42a22a24
2a22 42pqqr24 42222224
3333 42qssr24 43333334
3333 423rr324 43333334
3333 43333334 43333334
qqqq rqqqqqqr rqqqqqqr
2222 42222224 42222224
3333 4a3333a4 43333334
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
2a22 2222 3333 2222
3333 3333 3333 3333
4444 4444 4444 4444
2222 2222 3333 2222
3333 3333 3333 3333
qpqr qqqq rrrr qpqr
2222 2222 3333 2222
2a22 2222 3333 2222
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
qqqq qqqq rrrr qqqq
2222 2222 3333 2222
2a22 2pq2 3333 2222
3333 3qr3 3333 3333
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
cccc cccacccc cccccccc
2222 22222222 22222222
3333 33333333 33333333
2222 22222222 22222222
4444 44444444 44444444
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
3333 3333 3333 3333
3333 qppq 3333 3333
4444 rqqr 4444 4444
2222 2222 3333 2222
2222 2222 3333 2222
2a22 2222 3333 2222
3333 3333 3333 3333
3333 3333 3333 3333
4444 4444 4444 4444
""")
    return w


# ============================================================================================= dunes
DUNES = {"1": "frost.2", "2": "frost.1", "3": "cyan.3", "4": "cyan.2", "5": "cyan.1",
         "a": "gold.4", "b": "gold.3", "c": "gold.2", "d": "gold.1",
         "p": "parch.4", "q": "parch.3", "r": "parch.2", "s": "parch.1",
         "w": "physical.2"}


def dunes(W):
    w = W("dunes_heavy", DUNES,
          "Glass-steel: sky-glass reflector plates (frost/cyan, diagonal white glints) in brass (gold) frames;\n"
          "brass-ribbed glass dome (hat shell) over a sand-cloth head wrap with a face veil; sand sash across\n"
          "the breastplate; sand-cloth sleeves, skirt and trousers with vertical folds; glass vambraces,\n"
          "knee plates and greaves.")
    w.head(
        top="""
pppppppp
pppppppp
pppppppp
pppppppp
pppppppp
pppppppp
pppppppp
pppppppp
""",
        sides="""
pppppppp pppppppp pppppppp
pppppppp pppppppp pppppppp
pqpppqpp pppppppp pqpppqpp
pqpppqpp p......p pqpppqpp
pqppbqpp q......q pqpppqpp
pqppcqpp pppppppp pqpppqpp
qrqqqrqq qqrqqrqq qrqqqrqq
rsrrrsrr rrsrrsrr rsrrrsrr
""",
        hat_top="""
3333b333
3w23b333
3223b333
bbbbabbb
3333b333
3333b333
3333b333
3333b333
""",
        hat="""
3w23b333 3w2ab333 3333b333
32234333 32a33343 33334333
44444444 44a44444 44444444
bbbbbbbb bbbbbbbb bbbbbbbb
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
""")
    w.body(
        top="""
pqbbbbbb
pq333333
pq333333
pqbbbbbb
""",
        sides="""
bbbb bbbbbbbb bbbbbbbb
3w23 pq3333w3 3w3333pq
3223 3pq33233 33233pq3
3333 33pq3333 3333pq33
4444 444pq444 444pq444
4444 4w44pq44 44pq44w4
5225 25555pq5 5pq55552
5555 555555pq pq555555
bbbb bbbbbbbb bbbbbbbb
pqpp pqpppqpp pqpppqpp
pqpp pqpppqpp pqpppqpp
qrqq qrqqqrqq qrqqqrqq
""")
    w.arm(
        top="""
aaaa
aaaa
aaaa
aaaa
""",
        sides="""
aaaa aaaa bbbb aaaa
bbbb bbbb cccc bbbb
bbbb bbbb cccc bbbb
dddd dddd dddd dddd
pqpp pqpp qrqq pqpp
pqpp pqpp qrqq pqpp
qrqq qrqq rsrr qrqq
bbbb bbbb cccc bbbb
3w23 3w23 4444 3w23
3223 3223 4444 3223
4444 4444 5555 4444
5555 5555 5555 5555
""")
    w.boots(
        bottom="""
dddd
dddd
dddd
dddd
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
3w23 3w23 4444 3223
3223 3223 4444 4444
4444 4444 5555 4444
dddd dddd dddd dddd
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
bbbb bbbbbbbb bbbbbbbb
pqpp pqpppqpp pqpppqpp
pqpp pqpppqpp pqpppqpp
pqpp pqpppqpp pqpppqpp
qrqq qrqqqrqq qrqqqrqq
""")
    w.legs(
        top="""
pppp
pppp
pppp
pppp
""",
        sides="""
pqpp pqpp qrqq pqpp
pqpp pqpp qrqq pqpp
pqpp pqpp qrqq pqpp
pqpp bbbb qrqq pqpp
pqpp 3w23 qrqq pqpp
qrqq 4334 rsrr qrqq
pqpp bbbb qrqq pqpp
pqpp pqpp qrqq pqpp
pqpp pqpp qrqq pqpp
pqpp pqpp qrqq pqpp
qrqq qrqq rsrr qrqq
rsrr rsrr rsrr rsrr
""")
    return w


# ============================================================================================ tundra
TUNDRA = {"1": "frost.2", "2": "steel.3", "3": "steel.2", "4": "steel.1", "5": "steel.0",
          "p": "parch.5", "q": "parch.4", "r": "parch.3", "s": "parch.2",
          "a": "mp.1", "b": "mp.0",
          "x": "frost.2", "y": "frost.1", "z": "frost.0"}


def tundra(W):
    w = W("tundra_heavy", TUNDRA,
          "Frost-steel: cold steel plate with white rime on the top ledges and short icicles hanging in a\n"
          "regular 3-px rhythm (frost ramp); white fur (parch.5..2, clumped 3-px tufts, ragged hem) framing the\n"
          "face, on the collar, pauldrons, cuffs and boot tops; navy belt (mp) with an ice-crystal buckle; ice\n"
          "crystal on the chest and a crystal crest on the helm (hat shell).")
    w.head(
        top="""
11111111
11111111
11111111
11111111
11111111
11111111
11111111
11111111
""",
        sides="""
11111111 11111111 11111111
3x33x33x 3x33x3x3 x33x33x3
3y33333y 3y33y333 y33333y3
33333333 p......p 33333333
44444444 p......p 44444444
ppqppqpp q......q ppqppqpp
qqrqqrqq rq....qr qqrqqrqq
r.rr.rr. srqrrqrs .rr.rr.r
""",
        hat_top="""
........
...xy...
...yz...
.xxxyyz.
.yyyzzz.
...yz...
...yz...
........
""",
        hat="""
........ ...xy... ........
........ ...yz... ........
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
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
r22r r22r22r2 r22r22r2
2222 22213222 22222222
3333 333xy333 33333333
3333 33xyyz33 33333333
3333 333yz333 33333333
4444 44444444 44444444
aaaa aaaxyaaa aaaaaaaa
2222 22222222 22222222
3x33 3x33x33x 3x33x33x
4y44 4y44444y 4y44444y
""")
    w.arm(
        top="""
ppqp
qqrq
ppqp
qqrq
""",
        sides="""
ppqp ppqp qqrq ppqp
qqrq qqrq rrsr qqrq
1111 1111 2222 1111
3333 3333 4444 3333
4444 4444 4444 4444
4x44 x44x 4444 44x4
4y44 y444 4444 44y4
3333 3333 4444 3333
2222 2222 3333 2222
3333 3333 4444 3333
ppqp ppqp qqrq ppqp
qqrq qqrq rrsr qqrq
""")
    w.boots(
        bottom="""
5555
5555
5555
5555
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
r33r r33r 4444 r33r
3333 2222 4444 3333
5555 5555 5555 5555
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
aaaa aaaxyaaa aaaaaaaa
bbbb bbbbbbbb bbbbbbbb
2222 22222222 22222222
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
3333 3333 4444 3333
3333 3333 4444 3333
4444 1111 4444 4444
3333 2332 4444 3333
3333 x44x 4444 3333
3333 y33y 4444 3333
2222 2222 3333 2222
3333 3333 4444 3333
3333 3333 4444 3333
4444 4444 4444 4444
5555 5555 5555 5555
""")
    return w


# ============================================================================================== mire
MIRE = {"1": "ash.3", "2": "ash.2", "3": "ash.1", "4": "ash.0",
        "a": "steel.2", "b": "steel.1", "c": "steel.0",
        "p": "cloth.2", "q": "cloth.1", "r": "cloth.0",
        "x": "fire.2", "y": "fire.1", "z": "fire.0", "w": "ash.4"}


def mire(W):
    w = W("mire_heavy", MIRE,
          "Ash steel: soot-black plate (ash ramp) with glowing ember seams (fire) in the helm eye slits,\n"
          "a jagged ember crack across the breastplate and at the knees, flat-topped bucket helm with breath\n"
          "embers, charred maroon cloth tabard (cloth ramp) with burnt, ember-lit tatters.")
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
22222222 2b2222b2 22222222
22222222 2zyy2yyz 22222222
2222b222 22222222 2b2222b2
22222222 22z22z22 22222222
33333333 3z3333z3 33333333
44444444 44444444 44444444
""")
    w.body(
        top="""
aaaaaaaa
11111111
11111111
aaaaaaaa
""",
        sides="""
aaaa aaaaaaaa aaaaaaaa
1111 111111z1 11111111
2222 22222xz2 22z22222
2222 2222xz22 22yz2222
2b22 2222yxz2 2b2xz2b2
2222 222xz2y2 222yxz22
2222 22yz2222 2222yz22
3333 3zx33333 33333z33
cccc ccccaccc cccccccc
4444 44pqqp44 44pqqp44
3333 33pqqp33 33pqqp33
4444 44rzyr44 44ryzr44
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
2yz2 2222 3333 2zy2
3333 3333 3333 3333
4444 4444 4444 4444
2222 2222 3333 2222
2222 2222 3333 2222
aaaa aaaa bbbb aaaa
2222 2222 3333 2222
22y2 2222 3333 2y22
3333 3333 3333 3333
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
aaaa aaaa bbbb aaaa
2222 2222 3333 2222
2y22 2112 3333 22y2
3z33 3223 3333 33z3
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
cccc cccbcccc cccccccc
2222 22222222 22222222
3333 33333333 33333333
pqpq 1111pq11 11pq1111
4444 3333qr33 33qr3333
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
3333 3333 3333 3333
2222 2yz2 3333 2222
3333 3zy3 4444 3333
4444 4444 4444 4444
2222 2222 3333 2222
2222 2222 3333 2222
2z22 2222 3333 22z2
3333 3333 3333 3333
4444 4444 4444 4444
""")
    return w


# ============================================================================================== deep
DEEP = {"1": "vio.3", "2": "vio.2", "3": "vio.1", "4": "vio.0", "5": "ink.0",
        "a": "steel.2", "b": "steel.1", "c": "steel.0",
        "p": "ink.5", "q": "ink.4", "r": "ink.3",
        "x": "void.2", "y": "void.1"}


def deep(W):
    w = W("deep_heavy", DEEP,
          "Void steel: violet-black plate (vio ramp) split by continuous glowing void fissures (void.2 core,\n"
          "void.1 rim) on the breastplate, back, pauldrons and greaves; glowing visor slit; dark-iron horns\n"
          "swept back along the helm's outer shell; dark-iron hook spikes on the pauldrons and claw toes.")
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
22222222 11111111 22222222
22222222 22222222 22222222
33333333 33322333 33333333
33333333 5yxxxxy5 333y3333
33333333 3333y333 333xy333
44444444 44443444 4444y444
44444444 44444444 444yx444
55555555 55555555 5555y555
""",
        hat="""
ab...... ........ ......ba
cab..... ........ .....bac
.cbaa... ........ ...aabc.
..ccbba. a......a .abbcc..
....ccbb b......b bbcc....
......cc c......c cc......
........ ........ ........
........ ........ ........
""")
    w.body(
        top="""
22222222
11111111
11111111
22222222
""",
        sides="""
1111 11111111 11111111
2222 2y222222 22222y22
2222 2xy22222 2222yx22
3333 33xy3333 3333y333
3333 333x3333 333yx333
3333 333xy333 33yx3333
3333 3333xy33 33x33333
4444 4444yx44 44xy4444
bbbb bbbbbxbb bbbbbbbb
3333 33333y33 33333333
3333 33333333 33333333
5555 55555555 55555555
""")
    w.arm(
        top="""
1111
1ab1
1bc1
1111
""",
        sides="""
11a1 1111 2222 1a11
2ab2 2222 3333 2ba2
2bc2 2222 3333 2cb2
3333 3333 3333 3333
4444 4444 4444 4444
pppp pppp qqqq pppp
3333 3333 3333 3333
3y33 3333 3333 33y3
3xy3 3333 3333 3yx3
33x3 3333 3333 3x33
4444 4444 4444 4444
bbbb bbbb cccc bbbb
""")
    w.boots(
        bottom="""
5555
5555
5555
5555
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
3333 3333 3333 3333
3y33 3333 3333 33y3
4x44 4444 4444 44x4
5555 a5a5 5555 5555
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
bbbb bbbbbbbb bbbbbbbb
pppp pppppppp pppppppp
3333 33333333 33333333
3333 33333333 33333333
5555 55555555 55555555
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
3333 3y33 3333 3333
3333 3xy3 3333 3333
4444 2a12 4444 4444
4444 3bb3 4444 4444
3333 33x3 3333 3333
3333 33xy 3333 3333
3333 3y33 3333 3333
3333 3x33 3333 3333
4444 4444 4444 4444
5555 5555 5555 5555
""")
    return w


# ============================================================================================ belfry
BELFRY = {"1": "steel.3", "2": "steel.2", "3": "steel.1", "4": "steel.0",
          "a": "gold.5", "b": "gold.4", "c": "gold.3", "d": "gold.2", "e": "gold.1",
          "p": "hp.2", "q": "hp.1", "r": "hp.0",
          "x": "hp.2", "z": "hp.0"}


def belfry(W):
    w = W("belfry_heavy", BELFRY,
          "Belfry warden: bright steel sallet and plate with engraved gold rims and a gold bell on the brow,\n"
          "gold-crested outer shell, crimson tabard (hp ramp) over the breastplate and between the legs with a\n"
          "gold bell emblem, gold-edged pauldrons and knee cops, ruby studs.")
    w.head(
        top="""
11111111
11111111
11111111
11111111
11111111
11111111
11111111
11111111
""",
        sides="""
11111111 111bc111 11111111
22222222 22bccd22 22222222
22222222 22cdde22 22222222
22222222 2kkkkkk2 22222222
22222222 22222222 22222222
2222x222 22233222 22222222
33333333 33333333 33333333
cccccccc dddddddd cccccccc
""",
        hat_top="""
...bc...
...bc...
...bc...
...bc...
...bc...
...bc...
...bc...
...bc...
""",
        hat="""
........ ...bc... ...bc...
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
""")
    w.body(
        top="""
cccccccc
11111111
11111111
cccccccc
""",
        sides="""
cccc bcppppcb cccccccc
1111 12pppp21 11111111
2222 22pbcp22 22pppp22
2222 22bccd22 22pppp22
2222 22cdde22 22pppp22
2x22 2pcddeq2 22pppp22
2222 22qeeq22 22pppp22
3333 33qqqq33 33qqqq33
dddd ddqqqqdd ddqqqqdd
3333 33pppp33 33pppp33
2222 22pppp22 22pppp22
4444 44qrrq44 44qrrq44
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
cxcc cccc dddd ccxc
4444 4444 4444 4444
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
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
cccc cccc dddd cccc
2222 2222 3333 2222
2x22 2112 3333 22x2
3333 3cd3 3333 3333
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
dddd ddqqqqdd ddqqqqdd
2222 22pppp22 22pppp22
3333 33pppp33 33pppp33
2222 22pppp22 22pppp22
4444 44qrrq44 44qrrq44
""")
    w.legs(
        top="""
2222
2222
2222
2222
""",
        sides="""
1111 11pp 2222 11pp
2222 22pp 3333 22pp
2222 22pp 3333 22pp
3333 33qr 3333 33qr
2222 bccd 3333 2222
cccc cdde dddd cccc
1111 1111 2222 1111
2222 2222 3333 2222
2x22 2222 3333 22x2
3333 3333 3333 3333
3333 3333 3333 3333
4444 4444 4444 4444
""")
    return w


# ========================================================================================== resonant
RESONANT = {"1": "cyan.4", "2": "cyan.3", "3": "cyan.2", "4": "cyan.1", "5": "cyan.0",
            "a": "gold.5", "b": "gold.4", "c": "gold.3", "d": "gold.2",
            "x": "cyan.5", "y": "cyan.4", "z": "cyan.2", "w": "physical.2"}


def resonant(W):
    w = W("resonant_heavy", RESONANT,
          "Resonance steel: teal enamel plate (cyan ramp) with gold rims; a faceted cyan crystal on the\n"
          "breastplate between two gold resonance arcs ( ) and a crystal on the helm brow (outer shell) above\n"
          "a gold circlet; crystal studs set in the pauldrons, knee cops and boot toes.")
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
22222222 11111111 22222222
22222222 22222222 22222222
bbbbbbbb bbbbbbbb bbbbbbbb
33333333 3kkkkkk3 33333333
333xy333 33333333 33333333
333yz333 33333333 33333333
44444444 34444443 44444444
dddddddd dddddddd dddddddd
""",
        hat="""
........ ...ab... ........
........ ..axyb.. ........
........ ..byzc.. ........
........ ...cc... ........
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
""")
    w.body(
        top="""
bbbbbbbb
11111111
11111111
bbbbbbbb
""",
        sides="""
bbbb bbbbbbbb bbbbbbbb
1111 11111111 11111111
2222 2b2222b2 2b2222b2
2222 b22xy22c b222222c
2222 b2xwyz2c b22bc22c
2222 b22yz22c b222222c
2222 2c2zz2c2 2c2222c2
3333 33333333 33333333
cccc cccbbccc cccccccc
3333 33333333 33333333
2222 22222222 22222222
4444 44444444 44444444
""")
    w.arm(
        top="""
1111
1xy1
1yz1
1111
""",
        sides="""
1111 1111 2222 1111
2xy2 2222 3333 2xy2
2yz2 2222 3333 2yz2
cccc cccc dddd cccc
4444 4444 4444 4444
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
bbbb bbbb cccc bbbb
""")
    w.boots(
        bottom="""
5555
5555
5555
5555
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
2222 2222 3333 2222
2222 2xy2 3333 2222
3333 3yz3 3333 3333
5555 5555 5555 5555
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
2222 22222222 22222222
3333 33333333 33333333
2222 22222222 22222222
4444 44444444 44444444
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
3333 3333 3333 3333
3333 bxyc 3333 3333
4444 cyzd 4444 4444
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
3333 3333 3333 3333
4444 4444 4444 4444
""")
    return w


def assets(W):
    return [fields(W), rustwood(W), dunes(W), tundra(W), mire(W), deep(W), belfry(W), resonant(W)]
