"""Codex portraits: Glass Dunes (band D) and Silent Tundra (band T). See codex_portraits.py for the conventions.
Rows are 14x14; ruler: 0123456789abcd. Rim = column 0 / 13 and row 0 / 13 (drawn over only in rows 0-6)."""
from codex_portraits import add, ramp, variant

SAND = ramp("ABCD", "dye_ochre", (3, 2, 1, 0))
LINEN = ramp("LlM", "dye_linen", (3, 2, 1))
BRASS = ramp("GHIJ", "bronze", (3, 2, 1, 0))
GLASS = {"F": "frost.2@230", "f": "frost.1@190", "g": "frost.0@210"}
PRISM = {"c": "frost.1", "v": "void.1", "w": "parch.5"}
STEEL = ramp("WSsz", "steel", (3, 2, 1, 0))
INDIGO = ramp("NnM", "dye_indigo", (2, 1, 0))
FUR_W = ramp("ABC", "hair_grey", (3, 2, 1))
SKIN = ramp("Ssz", "skin_a", (2, 1, 0))

# ======================================================================================= dunes (band D)
add("prism_scorpion", [
    "....FfBC......",
    "...Ff..BC.....",
    ".AB....BC..BC.",
    "A..B..ABC.C..D",
    "A..B..ABC.C..D",
    ".AB...ABC..CD.",
    "..AB..ABC.CD..",
    "...AB.ABCCD...",
    "..AABcvwcvBC..",
    ".ABBBBBBBBBCC.",
    ".ABkBBBBBkBCC.",
    "..ABBCCCCCCC..",
    ".A.B.C..C.C.D.",
    "..............",
], dict(SAND, **GLASS, **PRISM),
    "a prism scorpion head-on: sandstone segmented shell with three prism crystals (white, sky, violet faces) on "
    "its back, the tail arched high over it ending in a glass sting, two open pincers.")

add("glass_wraith", [
    "..............",
    ".....FFFF.....",
    "....FfffffG...",
    "...FfFkkFffG..",
    "...FfkkkkffG..",
    "...FwFkkFwfG..",
    "...FfkkkkwfG..",
    "....FkkkkwG...",
    ".....FffwG....",
    "..FFFffffGGG..",
    ".FfffffffffGg.",
    ".Fff.ffff.fGg.",
    "..f..F.ff..g..",
    ".....f..f.....",
], dict(GLASS, w="parch.5", G="cyan.2@200", g="cyan.1@200", k="ink.0@210"),
    "a glass wraith: a sky-glass bust with no arms, the face a cracked pane with the dark shape of the person "
    "trapped inside, breaking into loose shards below.")

add("dune_ghoul", [
    "..............",
    ".....LLLL.....",
    "....LlLLlM....",
    "...LlLLlLlM...",
    "...lLlLLlMM...",
    "...LkcckccM...",
    "...lLLlLLlM...",
    "...MlLLlLMM...",
    "....MlLlMM....",
    "..AALlLMMBB...",
    ".AABLLlLMBBCf.",
    "AABfBLlLMMBCC.",
    "ABBBLlLlLMMBCC",
    "ABCLlLlLlMMCCD",
], dict(SAND, **LINEN, c="cyan.4", f="frost.1"),
    "a dune ghoul: faded linen wound diagonally over the whole head, a pale cyan glow in the eye slit, a "
    "sandstone crust over the shoulders with two bits of fused glass glinting in it.")

add("sand_breeze", [
    "..............",
    "....AAAAAA....",
    "..AB......BA..",
    ".A..GGGGGG..B.",
    "A..GHHHHHHI..B",
    "A.GHkkHHkkIJ.B",
    "B.GHHHHHHHIJ.B",
    ".B.GkHHHHkJ.B.",
    "..B.GkkkkJ.B..",
    "..CB.IJJJ.BC..",
    "...CBB..BBC...",
    ".....CAAC.....",
    "......BC......",
    "......C.......",
], dict(SAND, **BRASS),
    "a sand breeze: three bands of blowing sand circling a cracked, grinning brass festival mask, the sand "
    "narrowing to a tail below.")

add("glass_jackal", [
    ".......k..k...",
    ".......kB.kB..",
    "......ApBApB..",
    ".....ABBBccBC.",
    "....ABBBBBcwC.",
    "...ABkeBBBBBCC",
    "..ABBBBBBBBCCD",
    ".kWWBBBBBBBCCD",
    ".WWWWWBBBBCcDD",
    "..WWWWBBBCCCwD",
    "...nWWWBBCCcDD",
    "....WWWBBCCDcD",
    "...WWWWBBCCDDD",
    "..WWWWBBBCCDDD",
], dict(SAND, c="frost.1", w="parch.5", W="dye_linen.3", p="cloth.1", e="lightning.1"),
    "a glass jackal head-on: lean sand-coloured face, black-tipped ears, a stripe of glass dust glittering sky "
    "and white down its brow and back.")

add("dune_sniper", [
    "..............",
    ".....AAAA.....",
    "....ABBBBC....",
    "...ABCCCCCC...",
    "..ABCGGCGGCD..",
    "..ABGcwGcwGD..",
    "..ABCGGCGGCD..",
    "..ABCWWWWWCD..",
    "..ABCWkWkWCD..",
    ".AABBCCCCCBDD.",
    "A.ABBCBBCBCD.D",
    "AB.ABBCBBCC.DD",
    "ABA.BCBBCC.CDD",
    "ABBABCBCCCDCDD",
], dict(SAND, **BRASS, c="frost.2", w="parch.5", W="parch.4", k="ink.1"),
    "a dune sniper: a skeleton in sand-coloured camouflage rags, hood drawn low, two brass-rimmed glass goggles "
    "catching the sky, bone teeth under them.")

add("sand_burrower", [
    "..............",
    "..............",
    ".....AAAA.....",
    "...AABBBBCC...",
    "..ABBwkwkBCC..",
    "..ABwkkkkwCC..",
    ".ABwkkvvkkwCD.",
    ".ABkkvkkvkkCD.",
    ".ABwkkvvkkwCD.",
    "..ABwkkkkwCD..",
    "..ACBwkwkCCD..",
    ".TTABCBBCCDTT.",
    "TtTTtTTtTTtTTt",
    "tTttTttTttTttT",
], dict(SAND, w="frost.2", v="vio.0", T="dye_ochre.3", t="dye_ochre.2"),
    "a sand burrower rising mouth-first: a round maw ringed with glass teeth like a star, segment lines on the "
    "sandstone body, the lower third still buried in sand.")

variant("prism_matriarch", "prism_scorpion", {"G": "gold.4", "g": "gold.2"}, "the prism matriarch: the scorpion's "
        "body under a crown of seven crystals, a forked crystal sting and gold-rimmed pincers.", patch=[
            (0, "..F.FfBC......"),
            (1, "..fFf..BC....."),
            (2, ".GG????????Gg."),
            (3, "G??g??????G??g"),
            (4, "G??g??????G??g"),
            (5, ".Gg????????Gg."),
            (7, "...ABcwABCvw.."),
            (8, "..AcvwcvwcvwC."),
        ])

variant("wraith_lord", "glass_wraith", {"Y": "gold.4", "m": "frost.2", "M": "cyan.3"},
        "the wraith lord: the glass wraith with a gold rim round its face pane and a fan of five mirror shards "
        "standing behind its shoulders.", patch=[
            (0, ".m.M.m..M.m..."),
            (1, "mMm.YYYY.MmM.."),
            (2, ".mMYfffffYM..."),
            (3, "..MYFkkFffY..."),
            (4, "..mYkkkkffY..."),
            (5, "...YwFkkFwfY.."),
            (6, "...YfkkkkwfY.."),
            (7, "....YkkkkwY..."),
            (8, ".....YYYYY...."),
        ])

add("mirror_queen_isera", [
    "..c..v..c..w..",
    "..cw.vw.cw.c..",
    "..GcGGvGGcGG..",
    "...hhhhhhhh...",
    "..hSSSSmmmmh..",
    "..hSkSSmkwmh..",
    "..hSSSzmmmmh..",
    "..hhSzzmwmhh..",
    ".ccchSSSmhccc.",
    "cwcwLLGGLLcwcw",
    "cccLLLGGLLLccc",
    "wcLLLLGGLLLLcw",
    "ccLLLGGGGLLLcc",
    "cLLLLLGGLLLLLc",
], dict(PRISM, **SKIN, G="gold.4", h="hair_dark.2", m="frost.2", L="dye_linen.3"),
    "Isera, the mirror queen: a crown of broken mirror shards (five prisms) above dark hair, a cracked mirror mask "
    "over half her face, white silk with gold inlay, the mirror-shard cape spread behind her shoulders.")

# ====================================================================================== tundra (band T)
add("frost_wolf", [
    ".......A..A...",
    ".......AB.AB..",
    "......ApBApB..",
    ".....ABBBBBBC.",
    "....ABBBBBBBCC",
    "...ABkeBBBBBCC",
    "..ABBBBBBBBCCC",
    ".kWWBBBBBBBACC",
    ".WWWWWBBBBAACC",
    "fWfWWWBBBAAACC",
    ".f.nWWWBAAAACC",
    "....WWWAAAAACC",
    "...WWWAAAAAACC",
    "..WWWAAAAAACCC",
], dict(FUR_W, W="hair_grey.3", f="frost.1", F="frost.2", p="dye_indigo.1", e="frost.1"),
    "a frost wolf head-on: frosted grey-white face, a long mane of frost-stiff fur falling from neck to "
    "shoulders, ice whiskers at the mouth.")

add("hushed_knight", [
    "..............",
    "......WW......",
    ".....WSSs.....",
    "....WSSSss....",
    "....WSSSss....",
    "...WSSSSSss...",
    "...WkkkkkkS...",
    "..WSSSSSSSss..",
    ".WSSSSSSSSssz.",
    ".zzzzzzzzzzzz.",
    "fSSWSSSSSSSssz",
    "SSSSs.s.sSsssz",
    "SSWS.s.s.Sssz.",
    "NNNNNNNNNNNNNM",
], dict(STEEL, **INDIGO, f="frost.1"),
    "a hushed knight: the bell-shaped closed helm of the bell wardens, the bell lip flaring into a neck guard, "
    "one narrow eye slit, frosted cold steel plate whose chest crest has been scraped out with three strokes.")

add("snow_stalker", [
    "...........W..",
    ".AB......XWWX.",
    ".ABAAAAB.XkXkX",
    "..AAAAAABXXXXY",
    ".AAAAAAABBYXY.",
    ".AkAAAAkBBGgG.",
    ".AAAAAAABBgGg.",
    "..AAWWWABBGgG.",
    "..AWWkkWBBgGgG",
    "...WWWWWBGgGgG",
    ".AAAWWWBBBgGgG",
    "AAAAABBBBBGgGg",
    "AAAABBBBBCCgGg",
    "AAABBBBBCCCGgG",
], dict(ramp("ABC", "dye_linen", (3, 2, 1)), W="parch.5", X="wood.2", Y="wood.1", G="hair_grey.2",
        g="hair_grey.1"),
    "a snow stalker: a white bear's face, and over its shoulder the second face - a snow-capped bark mask on "
    "its rump - so you cannot tell which end is the head; long grey fur along the back.")

add("frozen_chorister", [
    "..............",
    "....NNNNNN....",
    "...NnnnnnnM...",
    "..NNNNNNNNMM..",
    "...fSfSSfSf...",
    "...SkSSSkSs...",
    "...SSSSSSSs...",
    "...SSkkkkSs...",
    "...SSkcwkSs...",
    "....SkkkkS....",
    "..WWWSSSSWWW..",
    ".WWLWWWWWWLWW.",
    "NWWWLWWWWLWWWN",
    "NNWWWLWWLWWWNN",
], dict(INDIGO, S="skin_a.3", s="skin_a.2", f="frost.1", c="frost.1", w="frost.2", W="dye_linen.3",
        L="dye_linen.2"),
    "a frozen chorister: an indigo choir cap with icicles at its edge, a pale face frozen with its mouth wide "
    "open and an ice crystal where the song stopped, the white surplice stiff with frost.")

add("frosthorn_goat", [
    "...F......F...",
    "...fF....Ff...",
    "...fg....gf...",
    "..Ffg....gfF..",
    "..fFgAAAAgFf..",
    "...ABBBBBBC...",
    "..kABBBBBBCk..",
    "...ABBBBBCC...",
    "....ABBBCC....",
    "..A.ABBBCC.C..",
    ".AAA.BBCC.CCC.",
    "AAAAAfFfFCCCCC",
    "AAAAfFfFfFCCCC",
    "AAAAAfF.fCCCCC",
], dict(FUR_W, **GLASS),
    "a frosthorn goat: a pair of straight icicle horns standing up in three tiers with clear sky tips, long "
    "grey-white face, a beard of ice.")

add("rime_wing", [
    "W.W.......W.W.",
    ".WWW.....WWW..",
    "W.WWW...WWWW.W",
    ".WWWWW.WWWWWW.",
    "..WWWWcWWWWW..",
    "...WWcFcWWW...",
    "....cFwFc.....",
    ".....cFc......",
    "......c.......",
    "..............",
    "..............",
    "..............",
    "..............",
    "..............",
], dict(W="parch.5@200", c="frost.1", F="frost.2", w="parch.5"),
    "a rime wing: no body, only a cold frost crystal with two pale, cloth-like wings whose edges break up into "
    "drifting flakes.")

add("frostbitten_pilgrim", [
    "..............",
    ".....NNNN.....",
    "....NnnnnM....",
    "...NnHHHHnM...",
    "..NnHSSSSHnM..",
    "..NnHkSSkHnM..",
    "..NnHSSSzHMM..",
    "..NNHHzzHHMM..",
    "..fNfNHHMfMf..",
    ".WWNNNyNNMMWW.",
    "WWNNnNNNNMMMWW",
    "NNnNNNNNNNMMMM",
    "NnNNNNNNNMMMMM",
    "NNNNNNNNNMMMMM",
], dict(ramp("NnM", "dye_slate", (2, 1, 0)), **SKIN, H="hair_grey.3", f="frost.1", W="parch.5",
        y="hair_blond.2"),
    "a frostbitten pilgrim: a heavy grey-blue cloak with snow on the shoulders, fur-lined hood with icicles at "
    "the brim, and at the throat a faded yellow wildflower, the pilgrims' token and the only warm colour.")

variant("hushed_captain", "hushed_knight", {"g": "gold.4", "h": "frost.2", "H": "parch.4", "V": "dye_indigo.1"},
        "the hushed captain: the bell helm with a frozen horsehair crest swept far back, an indigo fur cape over "
        "the shoulders, a gold bell inlaid where the crest was scraped away.", patch=[
            (0, "......hHHH...."),
            (1, "......WWhHHH.."),
            (2, "?????????.hHH."),
            (3, "??????????.hH."),
            (10, "V??????????ssV"),
            (11, "VV??s.g.s?ssVV"),
            (12, "VV?S.ggg.SssVV"),
        ])

variant("pack_alpha", "frost_wolf", {"g": "gold.4", "L": "steel.2", "l": "steel.0"},
        "the pack alpha: the frost wolf with a torn ear and a length of trap chain round its neck, one gold ring "
        "in the chain.", patch=[
            (0, "...........***"),
            (1, "..........A..."),
            (9, "?????LlLlgLlL?"),
        ])

add("silent_king_orvin", [
    "...c.F.c......",
    "...cFcFcF.....",
    "...zSSSSz..fF.",
    "..zSSSSSsz.fcF",
    "..zWSSSSszfFcF",
    "..zkbbkbbz.fcF",
    "..zSSSSSSzfFcf",
    "..zSSSSSszfcFc",
    ".VzzssssszfFcf",
    "VVSSSSSSSzfcFc",
    "VSSWSgSSszzfc.",
    "VSSSSSSSszVVf.",
    "VVSSSSSSszVVV.",
    "VVVSSSSSzVVVV.",
], dict(W="steel.2", S="steel.1", s="steel.0", z="ink.1", b="frost.1", V="vio.2", g="gold.4",
        f="frost.1", F="frost.2", c="frost.0"),
    "Orvin, the silent king: dark royal steel, a helm with ice crystals rising from it like a crown and blue "
    "light in the eye slit, a cluster of ice grown huge out of one shoulder, the torn violet cape of his house.")
