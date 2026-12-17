"""Robe worn armor (cloth robes, cowls and peaked hats): resona:<band>_robe. Layout: see armor_worn.py.

Role letters (shared by every robe band; the band's key map decides the colours):
    1 2 3 4   main cloth (1 lit fold, 2 face, 3 shade fold, 4 deep fold / sleeve mouth)
    a b c d   trim (hems, stoles, sashes, gold work; a lit ... d dark)
    p q r s   secondary (front panel, veil, patches, lining)
    x y z     accent (gems, bells, embers, eyes, beads; x bright ... z dark)
    k         inner shadow (sleeve mouths, face opening edge)
Construction: the head box is the cowl, the hat shell (+1.5) is the peaked hat - a faceted pyramid seen
from above (lit right-hand facet, darker back/left facets, ornament at the peak) and a triangle on the front
face with clipped top corners so the hat narrows against the dark cowl top; the hat band sits on row 3. The
shell's side and back faces are transparent above the band: a cut-out triangle there shows as a thin
floating spike at grazing angles, and a solid strip rises 0.5 px above the cowl as dark "ears" (both seen
in game); the cowl behind the triangle's clipped corners keeps the hood shade (3).
Wide sleeves end in a trim band and a dark sleeve mouth; the leggings layer carries the robe skirt down to the ankle with the front panel continuing
on the inner edge of each leg (the mirrored left leg completes the panel).
"""


def pyramid(lit, front, back, dark, tip, tip2=None):
    """8x8 top face of the peaked hat shell: a diamond (|dx| + |dy| <= 4 around the centre) split into four
    facets by nearest corner (row 0 = back, col 0 = entity right; right-hand facet lit, back and left
    facets dark), a 2x2 peak in the middle. Outside the diamond is transparent so the darker cowl top shows
    and the hat narrows to its point from above."""
    rows = []
    for r in range(8):
        line = []
        for c in range(8):
            dx, dy = c - 3.5, r - 3.5
            if abs(dx) + abs(dy) > 4:
                line.append(".")
                continue
            if r in (3, 4) and c in (3, 4):
                line.append(tip if (tip2 is None or (r, c) != (4, 4)) else tip2)
                continue
            if abs(dx) >= abs(dy):
                line.append(lit if dx < 0 else dark)
            else:
                line.append(front if dy > 0 else back)
        rows.append("".join(line))
    return "\n".join(rows)


# ============================================================================================ fields
def fields(W):
    k = {"1": "cloth.2", "2": "cloth.1", "3": "cloth.0", "4": "ink.1",
         "a": "parch.3", "b": "parch.2", "c": "parch.1",
         "p": "leather.2", "q": "leather.1"}
    w = W("fields_robe", k,
          "Village hedge-mage: red-brown wool robe and peaked hat (cloth ramp) with raw-linen hems (parch),\n"
          "a drooping hat peak folded toward the back, rope belt with a knotted hanging end, linen-trimmed\n"
          "bell sleeves, plain wool skirt with a linen front panel, leather shoes.")
    w.head(
        top="""
33333333
33333333
33333333
33333333
33333333
33333333
33333333
33333333
""",
        sides="""
33333333 33333333 33333333
33333333 33333333 33333333
33333333 3......3 33333333
22222222 a......a 22222222
22222222 a......a 22222222
22222222 a......a 22222222
33333333 b......b 33333333
aaaaaaaa b......b aaaaaaaa
""",
        hat_top=pyramid("1", "2", "3", "3", "3", "4"),
        hat="""
........ ...11... ........
........ ..1112.. ........
........ .111122. ........
aaaaaaaa aaaaaaaa aaaaaaaa
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
""")
    w.body(
        top="""
22222222
22aaaa22
22aaaa22
22222222
""",
        sides="""
1111 111aa111 11111111
2222 222ab222 22222222
2222 222ab222 22222222
2222 222ab222 22222222
2222 222ab222 22222222
2222 222ab222 22222222
2222 222ab222 22222222
3333 333ab333 33333333
bbbb bbbbaabb bbbbbbbb
2222 cc22ab22 22222222
2222 c222ab22 22222222
3333 3333ab33 33333333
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
aaaa aaaa bbbb aaaa
bbbb bbbb bbbb bbbb
3333 3333 4444 3333
4444 4444 4444 4444
""")
    w.boots(
        bottom="""
qqqq
qqqq
qqqq
qqqq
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
pppp pppp pppp pppp
pppp pppp qqqq pppp
qqqq qqqq qqqq qqqq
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
2222 222ab222 22222222
2222 222ab222 22222222
2222 222ab222 22222222
3333 333ab333 33333333
""")
    w.legs(
        top="""
2222
2222
2222
2222
""",
        sides="""
2222 222a 2222 2222
2222 222a 3333 2222
2222 222a 3333 2222
2222 222a 3333 2222
2222 222a 3333 2222
2222 222a 3333 2222
2222 222a 3333 2222
2222 222a 3333 2222
2222 222a 3333 2222
3333 333b 3333 3333
aaaa aaaa bbbb aaaa
bbbb bbbb bbbb bbbb
""")
    return w


# ========================================================================================== rustwood
def rustwood(W):
    k = {"1": "rust.2", "2": "rust.1", "3": "rust.0", "4": "ink.1",
         "a": "parch.2", "b": "parch.1",
         "p": "wood.2", "q": "wood.1", "r": "wood.0",
         "x": "bronze.3", "y": "bronze.2", "z": "bronze.1"}
    w = W("rustwood_robe", k,
          "Rust hermit: rust-dyed robe and hat (rust ramp, dark) patched with sewn-on bark squares (wood ramp,\n"
          "lit top-left), rope belt with a bronze cog pendant hanging at the front, frayed ragged hems with\n"
          "gaps, a fraying peak.")
    w.head(
        top="""
33333333
33333333
33333333
33333333
33333333
33333333
33333333
33333333
""",
        sides="""
33333333 33333333 33333333
33333333 33333333 33333333
33333333 3......3 33333333
22222222 2......2 22222222
22222222 2......2 22222222
33333333 3......3 33333333
33333333 3......3 33333333
3.33.333 3......3 333.33.3
""",
        hat_top=pyramid("1", "2", "3", "3", "q", "r"),
        hat="""
........ ...11... ........
........ ..1111.. ........
........ .111122. ........
bbbbbbbb bbbbbbbb bbbbbbbb
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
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
2222 2222pppq 2pppq222
2222 2222pqqr 2pqqr222
2222 2222qqrr 2qqrr222
2222 22222222 22222222
2222 22222222 22222222
3333 33333333 33333333
3333 33333333 33333333
bbbb bbbabbbb bbbbbbbb
3333 333zy333 33333333
2222 2222x222 22222222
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
2ppq 2222 3333 ppq2
2pqr 2222 3333 pqr2
2qrr 2222 3333 qrr2
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
2222 2222 3333 2222
3333 3333 3333 3333
4444 4444 4444 4444
4.44 44.4 4444 4.44
""")
    w.boots(
        bottom="""
rrrr
rrrr
rrrr
rrrr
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
pppp pppp qqqq pppp
qqqq qyqq qqqq qqqq
rrrr rrrr rrrr rrrr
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
bbbb bbbabbbb bbbbbbbb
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
2222 2222 2222 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 pppq 3333 2222
2222 pqqr 3333 2222
2222 qqrr 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
3333 3333 3333 3333
3.33 33.3 3333 3.33
""")
    return w


# ============================================================================================= dunes
def dunes(W):
    k = {"1": "parch.5", "2": "parch.4", "3": "parch.3", "4": "parch.2",
         "a": "gold.4", "b": "gold.3", "c": "gold.2", "d": "gold.1",
         "p": "hp.2", "q": "lightning.1", "r": "cyan.3", "s": "vio.3",
         "w": "physical.2"}
    w = W("dunes_robe", k,
          "Prism scholar: cream silk robe and tall hat (parch.5..2) with gold sash, hems and stole edges,\n"
          "a gold finial on the hat peak, and a spectrum band of four prism stones (red, yellow, teal, violet)\n"
          "on the hat band, the stole and the skirt hem.")
    w.head(
        top="""
33333333
33333333
33333333
33333333
33333333
33333333
33333333
33333333
""",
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
        hat_top=pyramid("1", "2", "3", "3", "a", "b"),
        hat="""
........ ...11... ........
........ ..1112.. ........
........ .111122. ........
bbbbbbbb bpqbbrsb bbbbbbbb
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
1111 1ab11ab1 1ab11ab1
2222 2ab22ab2 2ab22ab2
2222 2p2222b2 2b2222b2
2222 2q2222b2 2b2222b2
2222 2r2222b2 2b2222b2
2222 2s2222b2 2b2222b2
2222 2b2222b2 2b2222b2
3333 3b3333b3 3b3333b3
aaaa aaabbaaa aaaaaaaa
bbbb bbcddcbb bbbbbbbb
2222 2b2222b2 2b2222b2
3333 3b3333b3 3b3333b3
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
aaaa aaaa bbbb aaaa
bbbb bbbb cccc bbbb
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
aaaa aaaaaaaa aaaaaaaa
2222 2b2222b2 2b2222b2
2222 2b2222b2 2b2222b2
2222 2b2222b2 2b2222b2
3333 3b3333b3 3b3333b3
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
aaaa aaaa bbbb aaaa
bpqb brsb bbbb bpqb
cccc cccc cccc cccc
""")
    return w


# ============================================================================================ tundra
def tundra(W):
    k = {"1": "steel.3", "2": "steel.2", "3": "steel.1", "4": "steel.0",
         "a": "mp.1", "b": "mp.0",
         "p": "parch.5", "q": "parch.4", "r": "parch.3",
         "x": "frost.2", "y": "frost.1", "z": "frost.0"}
    w = W("tundra_robe", k,
          "Frost hermit: cold grey wool habit and rounded hat (steel ramp), a white veil drawn over the mouth\n"
          "and down the chest (parch), a navy sash (mp), a rosary of frost beads looping across the chest and\n"
          "around the wrists, a frost bead on the hat peak.")
    w.head(
        top="""
33333333
33333333
33333333
33333333
33333333
33333333
33333333
33333333
""",
        sides="""
33333333 33333333 33333333
33333333 33333333 33333333
33333333 3......3 33333333
22222222 2......2 22222222
22222222 2......2 22222222
222222pp pppppppp 22222222
33333qqq qqqqqqqq 33333333
33333rrr rrqqqqrr 33333333
""",
        hat_top=pyramid("1", "2", "3", "3", "x", "y"),
        hat="""
........ ...11... ........
........ ..1112.. ........
........ .111122. ........
........ .111122. ........
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
""")
    w.body(
        top="""
22222222
22pppp22
22pppp22
22222222
""",
        sides="""
1111 11pppp11 11111111
2222 22pqqp22 22222222
2222 2xpqqpx2 22222222
2222 22ypqy22 22222222
2222 222xy222 22222222
2222 22222222 22222222
2222 22222222 22222222
3333 33333333 33333333
aaaa aaaaaaaa aaaaaaaa
bbbb bbbbbbab bbbbbbbb
2222 222222a2 22222222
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
2222 2222 3333 2222
3333 3333 3333 3333
2222 2222 3333 2222
xyxy xyxy yzyz xyxy
3333 3333 4444 3333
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
.... .... .... ....
.... .... .... ....
qqqq qqqq rrrr qqqq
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
aaaa aaaaaaaa aaaaaaaa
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
2222 2222 2222 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
pppp pppp qqqq pppp
qrqq qrqq rrrr qrqq
""")
    return w


# ============================================================================================== mire
def mire(W):
    k = {"1": "ash.3", "2": "ash.2", "3": "ash.1", "4": "ash.0",
         "a": "gold.4", "b": "gold.3", "c": "gold.2",
         "x": "fire.2", "y": "fire.1", "z": "fire.0"}
    w = W("mire_robe", k,
          "Ash priest: ash-grey vestment and hat (ash ramp), tiny gold bells on the hat peak, the stole ends and\n"
          "the sleeve hems (gold), a hem singed black and still glowing with embers (fire ramp) where it burns\n"
          "away into ragged gaps.")
    w.head(
        top="""
33333333
33333333
33333333
33333333
33333333
33333333
33333333
33333333
""",
        sides="""
33333333 33333333 33333333
33333333 33333333 33333333
33333333 3......3 33333333
22222222 2......2 22222222
22222222 2......2 22222222
33333333 3......3 33333333
33333333 3......3 33333333
44444444 4......4 44444444
""",
        hat_top=pyramid("1", "2", "3", "3", "a", "b"),
        hat="""
........ ...ab... ........
........ ..1cc1.. ........
........ .111122. ........
44444444 44444444 44444444
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
""")
    w.body(
        top="""
22222222
22444422
22444422
22222222
""",
        sides="""
1111 11411411 11111111
2222 22422422 22222222
2222 22422422 22222222
2222 22422422 22222222
2222 22422422 22222222
2222 22422422 22222222
2222 2ab22ab2 22222222
3333 3cc33cc3 33333333
4444 44444444 44444444
3333 33333333 33333333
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
2222 2222 3333 2222
3333 3333 3333 3333
4444 4444 4444 4444
2ab2 2ab2 3333 2ab2
3cc3 3cc3 4444 3cc3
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
.... .... .... ....
.... .... .... ....
4444 4444 4444 4444
zyyz zyyz 4444 zyyz
4.44 44.4 4444 4.44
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
4444 44444444 44444444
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
2222 2222 2222 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
2222 2222 3333 2222
3333 3333 3333 3333
3333 3333 3333 3333
4444 4444 4444 4444
4444 4444 4444 4444
""")
    return w


# ============================================================================================== deep
def deep(W):
    k = {"1": "vio.3", "2": "vio.2", "3": "vio.1", "4": "vio.0",
         "p": "ink.0", "q": "void.2", "r": "void.1",
         "a": "vio.4", "b": "vio.3",
         "x": "void.2", "y": "void.1", "z": "vio.1"}
    w = W("deep_robe", k,
          "Abyss priest: violet vestment and hat (vio ramp) with lighter violet piping, an open void eye on the\n"
          "chest and on the hat (white-violet sclera, void iris, ink pupil), tentacle tassels hanging from the\n"
          "sash and the sleeve hems with glowing suckers (void).")
    w.head(
        top="""
33333333
33333333
33333333
33333333
33333333
33333333
33333333
33333333
""",
        sides="""
33333333 33333333 33333333
33333333 33333333 33333333
33333333 3......3 33333333
22222222 2......2 22222222
22222222 2......2 22222222
33333333 3......3 33333333
33333333 3......3 33333333
44444444 4......4 44444444
""",
        hat_top=pyramid("1", "2", "3", "3", "x", "y"),
        hat="""
........ ...11... ........
........ ..qrrq.. ........
........ .qrppqr. ........
bbbbbbbb bbbbbbbb bbbbbbbb
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
""")
    w.body(
        top="""
22222222
22222222
22222222
22222222
""",
        sides="""
1111 1a1111a1 11111111
2222 2a2222a2 22222222
2222 2aqrrqa2 22222222
2222 2qrppqr2 22222222
2222 2arrrra2 22222222
2222 2a2222a2 22222222
2222 2a2222a2 22222222
3333 3a3333a3 33333333
bbbb bbbbbbbb bbbbbbbb
3333 3b33b3b3 3b3b33b3
2222 2y22y2y2 2y2y22y2
3333 3b33b3b3 3b3b33b3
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
bbbb bbbb bbbb bbbb
3b3b 3b3b 4444 b3b3
4y4y 4y4y 4444 y4y4
4b4b 4b4b 4444 b4b4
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
.... .... .... ....
.... .... .... ....
3333 3333 3333 3333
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
bbbb bbbbbbbb bbbbbbbb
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
2222 222a 2222 2222
2222 222a 3333 2222
2222 222a 3333 2222
2222 222a 3333 2222
2222 222a 3333 2222
2222 222a 3333 2222
2222 222a 3333 2222
2222 222a 3333 2222
3333 333a 3333 3333
3333 333a 3333 3333
bbbb bbbb bbbb bbbb
4444 4444 4444 4444
""")
    return w


# ============================================================================================ belfry
def belfry(W):
    k = {"1": "ink.4", "2": "ink.3", "3": "ink.2", "4": "ink.1",
         "p": "vio.3", "q": "vio.2", "r": "vio.1",
         "a": "gold.4", "b": "gold.3", "c": "gold.2", "d": "gold.1"}
    w = W("belfry_robe", k,
          "Silent Order: black habit and hat (ink ramp), a violet sealing veil drawn across the mouth and a\n"
          "violet stole hanging to the hem (vio ramp), a gold padlock on the chest locking the stole, gold\n"
          "keyhole clasp on the hat band, violet-banded sleeves.")
    w.head(
        top="""
33333333
33333333
33333333
33333333
33333333
33333333
33333333
33333333
""",
        sides="""
33333333 33333333 33333333
33333333 33333333 33333333
33333333 3......3 33333333
22222222 2......2 22222222
22222222 2......2 22222222
22222qqq pppppppp 22222222
33333qqq qqqqqqqq 33333333
33333rrr rrrqqrrr 33333333
""",
        hat_top=pyramid("1", "2", "3", "3", "3", "4"),
        hat="""
........ ...11... ........
........ ..1112.. ........
........ .111122. ........
qqqqqqqq qqqcbqqq qqqqqqqq
........ ........ ........
........ ........ ........
........ ........ ........
........ ........ ........
""")
    w.body(
        top="""
22222222
2pp22pp2
2pp22pp2
22222222
""",
        sides="""
1111 1pq11qp1 1pq11qp1
2222 2pq22qp2 2pq22qp2
2222 2pqbbqp2 2pq22qp2
2222 2pbccbp2 2pq22qp2
2222 2pacdbp2 2pq22qp2
2222 2pbdcbp2 2pq22qp2
2222 2pq22qp2 2pq22qp2
3333 3pq33qp3 3pq33qp3
4444 4pq44qp4 4pq44qp4
2222 2pq22qp2 2pq22qp2
2222 2pq22qp2 2pq22qp2
3333 3qr33rq3 3qr33rq3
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
pppp pppp qqqq pppp
qqqq qqqq rrrr qqqq
3333 3333 4444 3333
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
.... .... .... ....
.... .... .... ....
2222 2222 3333 2222
3333 3bc3 4444 3333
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
4444 44444444 44444444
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
2222 2pq2 2222 2222
2222 2pq2 3333 2222
2222 2pq2 3333 2222
2222 2pq2 3333 2222
2222 2pq2 3333 2222
2222 2pq2 3333 2222
2222 2pq2 3333 2222
2222 2pq2 3333 2222
2222 2pq2 3333 2222
3333 3pq3 3333 3333
3333 3pq3 3333 3333
4444 4qr4 4444 4444
""")
    return w


# ========================================================================================== resonant
def resonant(W):
    k = {"1": "cyan.4", "2": "cyan.3", "3": "cyan.2", "4": "cyan.1",
         "a": "gold.5", "b": "gold.4", "c": "gold.3",
         "p": "parch.5", "q": "parch.4", "r": "parch.3",
         "x": "cyan.5", "y": "cyan.4", "z": "cyan.2"}
    w = W("resonant_robe", k,
          "Resonance chanter: teal silk robe and hat (cyan ramp) with a cream front panel (parch) bordered in\n"
          "gold, a faceted cyan crystal at the breast and on the hat peak, gold hat band and hems, gold\n"
          "sleeve hems and skirt hem.")
    w.head(
        top="""
33333333
33333333
33333333
33333333
33333333
33333333
33333333
33333333
""",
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
        hat_top=pyramid("1", "2", "3", "3", "x", "y"),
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
22bppb22
22bppb22
22222222
""",
        sides="""
1111 11bppb11 11111111
2222 22bppb22 22222222
2222 22bxyb22 22222222
2222 22xyyz22 22222222
2222 22byzb22 22222222
2222 22bqqb22 22222222
2222 22bqqb22 22222222
3333 33bqqb33 33333333
bbbb bbbbbbbb bbbbbbbb
2222 22bqqb22 22222222
2222 22bqqb22 22222222
3333 33brrb33 33333333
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
2222 2222 3333 2222
3333 3333 4444 3333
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
.... .... .... ....
.... .... .... ....
bbbb bbbb cccc bbbb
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
bbbb bbbbbbbb bbbbbbbb
2222 22bqqb22 22222222
2222 22bqqb22 22222222
2222 22bqqb22 22222222
3333 33brrb33 33333333
""")
    w.legs(
        top="""
2222
2222
2222
2222
""",
        sides="""
2222 22bq 2222 2222
2222 22bq 3333 2222
2222 22bq 3333 2222
2222 22bq 3333 2222
2222 22bq 3333 2222
2222 22bq 3333 2222
2222 22bq 3333 2222
2222 22bq 3333 2222
2222 22bq 3333 2222
3333 33br 3333 3333
bbbb bbbb cccc bbbb
4444 4444 4444 4444
""")
    return w


def assets(W):
    return [fields(W), rustwood(W), dunes(W), tundra(W), mire(W), deep(W), belfry(W), resonant(W)]
