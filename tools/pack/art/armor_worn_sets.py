"""Set worn armor: resona:set_<bellwarden_oath|windrunner|prism_sage|ashen_choir>. Layout: armor_worn.py.

Each set repeats one emblem on helm, chest, legs and boots (docs/ART.md "세트" table) and uses the
rarity.set green-teal only here. Role letters follow the weight class of the set (heavy / light / robe
modules); a set adds its emblem colours in x y z / p q r s.
"""

# ================================================================================== bellwarden oath
def bellwarden_oath(W):
    k = {"1": "steel.3", "2": "steel.2", "3": "steel.1", "4": "steel.0",
         "a": "gold.5", "b": "gold.4", "c": "gold.3", "d": "gold.2", "e": "gold.1",
         "p": "set.3", "q": "set.2", "r": "set.1", "s": "set.0"}
    w = W("set_bellwarden_oath", k,
          "Bellwarden's Oath (heavy set): bright steel plate with gold rims and set-teal enamel bands; the\n"
          "set emblem - a cracked gold bell (dark crack, gold clapper) - on the helm brow (hat shell), large on\n"
          "an enamel field on the breastplate, small on each knee cop and on the boot straps.")
    w.head(
        top="""
22222222
22222222
22222222
22223222
22223222
22222222
22222222
11111111
""",
        sides="""
11111111 11111111 11111111
22222222 22222222 22222222
qqqqqqqq qqqqqqqq qqqqqqqq
22222222 2kkkkkk2 22222222
2222c222 22222222 22222222
22222222 22222222 22222222
33333333 33333333 33333333
dddddddd dddddddd dddddddd
""",
        hat="""
........ ...ab... ........
........ ..abce.. ........
........ .abcede. ........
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
cccc cccccccc cccccccc
1111 1qqqqqq1 11111111
2222 2qqabqq2 22222222
2222 2qabbcq2 2222c222
2c22 2qbecdq2 22cdd222
2222 2qbceeq2 22222222
2222 2abbcce2 22222222
3333 3rrddrr3 33333333
dddd dddddddd dddddddd
2222 22222222 22222222
3333 33333333 33333333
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
qqqq qqqq rrrr qqqq
cccc cccc dddd cccc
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
dddd dbcd dddd dddd
3333 3dd3 3333 3333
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
dddd dddddddd dddddddd
qqqq qqqqqqqq qqqqqqqq
rrrr rrrrrrrr rrrrrrrr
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
qqqq qqqq rrrr qqqq
rrrr rrrr ssss rrrr
2222 2222 3333 2222
3333 3333 3333 3333
2222 2bc2 3333 2222
cccc bced dddd cccc
2222 2de2 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
3333 3333 3333 3333
4444 4444 4444 4444
""")
    return w


# ======================================================================================= windrunner
def windrunner(W):
    k = {"1": "leather.2", "2": "leather.1", "3": "leather.0", "4": "ink.1",
         "p": "set.3", "q": "set.2", "r": "set.1", "s": "set.0",
         "a": "bronze.2", "b": "bronze.1",
         "w": "physical.2", "v": "physical.0"}
    w = W("set_windrunner", k,
          "Windrunner (light set): dark leather hood and jerkin; the set emblem - set-teal wind ribbons with\n"
          "streaming ends - bound round the hood and trailing from its back (hat shell), across the chest, round\n"
          "the forearms, knees and boot tops; white feather charms on the hood and chest.")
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
qqqqqqqq qqqqqqqq qqqqqqqq
22222222 2......2 22222222
22222222 2......2 22222222
22222222 2......2 22222222
33333333 3......3 33333333
44444444 4......4 44444444
""",
        hat="""
........ ........ ........
........ ........ ........
.....w.. ........ ........
...wwv.. ........ ..pq....
..wv.... ........ ..qr....
........ ........ ...qr...
........ ........ ...rs...
........ ........ ....s...
""")
    w.body(
        top="""
22222222
22222222
22222222
22222222
""",
        sides="""
1111 11111pq1 1pq11111
2222 2222pqr2 2rqp2222
2222 222pqr22 22rqp222
2222 22pqr222 222rqp22
2222 2pqr2w22 2222rqp2
2222 pqr22w22 22222rqp
2222 qr22wv22 222222rq
3333 r33v3333 3333333r
aaaa aaaabaaa aaaaaaaa
2222 22222222 22222222
2222 22222222 22222222
3333 33333333 33333333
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
3333 3333 3333 3333
pppp pppp qqqq pppp
qqqq qqqq rrrr qqqq
2qr2 2222 3333 2222
22r2 2222 3333 2222
3333 3333 3333 3333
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
pppp pppp qqqq pppp
qqqq qqqq rrrr qqqq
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
aaaa aaaabaaa aaaaaaaa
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
pppp pppp qqqq pppp
qqqq qqqq rrrr qqqq
2222 2qr2 3333 2222
2222 2r22 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
4444 4444 4444 4444
""")
    return w


# ======================================================================================= prism sage
def prism_sage(W):
    import armor_worn_robe as R
    k = {"1": "common.3", "2": "common.2", "3": "common.1", "4": "common.0",
         "a": "epic.3", "b": "epic.2", "c": "epic.1", "d": "epic.0",
         "x": "cyan.5", "y": "cyan.4", "z": "cyan.3",
         "p": "hp.2", "q": "lightning.1", "r": "set.2", "s": "vio.3"}
    w = W("set_prism_sage", k,
          "Prism Sage (robe set): cold white silk robe and peaked hat (common ramp) edged in violet (epic);\n"
          "the set emblem - a faceted teal prism crystal casting a four-colour spectrum ray (red, yellow,\n"
          "teal, violet) - on the hat band, at the breast with the ray fanning down the robe, and on the hems.")
    w.head(
        top="\n".join(["33333333"] * 8),
        sides="""
33333333 33333333 33333333
33333333 33333333 33333333
33333333 3......3 33333333
22222222 b......b 22222222
22222222 b......b 22222222
33333333 c......c 33333333
33333333 c......c 33333333
bbbbbbbb c......c bbbbbbbb
""",
        hat_top=R.pyramid("1", "2", "3", "3", "x", "y"),
        hat="""
........ ...11... ........
........ ..1112.. ........
........ .111122. ........
bbbbbbbb bbbxybbb bbbbbbbb
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
""")
    w.body(
        top="""
22222222
2bb22bb2
2bb22bb2
22222222
""",
        sides="""
1111 1b1111b1 1b1111b1
2222 2b2xy2b2 2b2222b2
2222 2b2yz2b2 2b2222b2
2222 2b2pqrs2 2b2222b2
2222 2b22pqrs 2b2222b2
2222 2b222pqr 2b2222b2
2222 2b2222pq 2b2222b2
3333 3b33333p 3b3333b3
bbbb bbbbbbbb bbbbbbbb
2222 2b2222b2 2b2222b2
2222 2b2222b2 2b2222b2
3333 3c3333c3 3c3333c3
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
bbbb bbbb cccc bbbb
cccc cccc dddd cccc
3333 3333 4444 3333
4444 4444 4444 4444
""")
    w.boots(
        bottom="""
cccc
cccc
cccc
cccc
""",
        sides="""
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
.... .... .... ....
2222 2222 3333 2222
bbbb bbbb cccc bbbb
cccc cccc cccc cccc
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
2222 2b2222b2 2b2222b2
2222 2b2222b2 2b2222b2
2222 2b2222b2 2b2222b2
3333 3c3333c3 3c3333c3
""")
    w.legs(
        top="""
2222
2222
2222
2222
""",
        sides="""
2222 222b 2222 2222
2222 222b 3333 2222
2222 222b 3333 2222
2222 222b 3333 2222
2222 222b 3333 2222
2222 222b 3333 2222
2222 222b 3333 2222
2222 222b 3333 2222
3333 333b 3333 3333
bbbb bbbb cccc bbbb
pqrs pqrs cccc pqrs
cccc cccc cccc cccc
""")
    return w


# ===================================================================================== ashen choir
def ashen_choir(W):
    k = {"1": "ash.3", "2": "ash.2", "3": "ash.1", "4": "ash.0",
         "a": "holy.2", "b": "holy.1", "c": "holy.0", "d": "gold.1",
         "x": "holy.1", "y": "fire.2", "z": "fire.1", "k": "ink.0"}
    w = W("set_ashen_choir", k,
          "Ashen Choir (heavy set): soot-steel plate (ash ramp) with white-gold (holy) rims; the set emblems -\n"
          "a pipe-organ grille of white-gold pipes rising to a peak (helm visor, waist plate) and a sacred flame\n"
          "(white core, warm fire edges) on the helm crown (hat shell), the breastplate and the knee cops.")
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
22222222 222ab222 22222222
22222222 22abbc22 22222222
22222222 2abkkbc2 22222222
2222b222 2bkbbkc2 22222222
22222222 2bkbckc2 22222222
33333333 3bkbckc3 33333333
cccccccc cccccccc cccccccc
""",
        hat_top="""
........
........
...zy...
..zyxz..
..zxxz..
...zz...
........
........
""",
        hat="""
........ ...xy... ........
........ ...zy... ........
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
cccc cccccccc cccccccc
1111 1111z111 11111111
2222 222zy222 22222222
2222 22zyxz22 22222222
2c22 22yxaxz2 22c22c22
2222 2zyaaxz2 22222222
2222 22zxxz22 22222222
3333 333zz333 33333333
cccc ccccbccc cccccccc
3333 3kkabkk3 33333333
3333 kbkbckck 33333333
4444 kckcdkck 44444444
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
bbbb bbbb cccc bbbb
4444 4444 4444 4444
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
2222 2222 3333 2222
2222 2222 3333 2222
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
cccc cccc cccc cccc
2222 2222 3333 2222
2222 2ab2 3333 2222
3333 3bc3 3333 3333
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
cccc ccccbccc cccccccc
3333 3kkabkk3 33333333
3333 kbkbckck 33333333
3333 kbkbckck 33333333
4444 kckcdkck 44444444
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
2222 2zy2 3333 2222
cccc zxxz cccc cccc
2222 2zz2 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
3333 3333 3333 3333
4444 4444 4444 4444
""")
    return w


def assets(W):
    return [bellwarden_oath(W), windrunner(W), prism_sage(W), ashen_choir(W)]
