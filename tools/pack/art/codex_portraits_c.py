"""Codex portraits: Ashen Mire (band M) and the Hollow Deep (band Dp). See codex_portraits.py for the conventions.
Rows are 14x14; ruler: 0123456789abcd. Rim = column 0 / 13 and row 0 / 13 (drawn over only in rows 0-6)."""
from codex_portraits import add, ramp, variant
import codex_portraits_a  # noqa: F401  (hollow boar reuses the song boar drawing)

ASH = ramp("ABC", "ash", (3, 2, 1))
SOOT = ramp("NnM", "ash", (2, 1, 0))
EMBER = {"e": "fire.1", "E": "fire.2"}
MOSS = ramp("ABCD", "dye_moss", (3, 2, 1, 0))
VERD = ramp("VvX", "cyan", (3, 2, 1))
VOID = {"v": "void.1", "V": "void.0"}
DEEP = ramp("NnM", "steel", (2, 1, 0))

# ======================================================================================== mire (band M)
add("ash_bogkeeper", [
    "..............",
    ".....VVVV.....",
    "....VvVVVX....",
    "...VvVVVVXX...",
    "..LLVVVVVXXL..",
    "..lLXXXXXXlL..",
    "...AkAAAkAB...",
    "...AAAAAABB...",
    "...BAABABBC...",
    "..BBCBBCBBCC..",
    ".ABBBBeeBBBCC.",
    "ABBCBBEeBBCBCC",
    "ABRRrRRrRRrRCC",
    "ABCBCBBCBCBCCC",
], dict(ASH, **VERD, **EMBER, L="xp.2", l="xp.1", R="wood.2", r="wood.1"),
    "an ash bogkeeper: a verdigris bell shard worn as a helmet with a lotus leaf caught on its lip, a soot-grey "
    "face under it, wet ash rags, an ember crack glowing in the chest, mangrove root wound round the waist.")

add("plague_toad", [
    "..............",
    "..AAA....AAA..",
    ".AwkA....AwkA.",
    ".AkkBGgGGAkkB.",
    ".ABBGgYgGGBBC.",
    "ABBBBGgYGBBBCC",
    "ABBBBBBBBBBBCC",
    "ABBBBBBBBBBBCC",
    "AkkkkkkkkkkkkC",
    "ABWWWWWWWWWBCC",
    ".ABWWWWWWWBCC.",
    ".AABWWWWWBCCC.",
    "AABBCCCCCCCCCC",
    "ABBC.ABBC.ABCC",
], dict(MOSS, G="hair_grey.2", g="hair_grey.1", Y="lightning.1", W="dye_linen.2"),
    "a plague toad head-on: bulging eyes on top, a grey-green lump of warts on its back with sulphur-yellow "
    "pustules, a wide flat mouth, pale throat.")

variant("toad_mother", "plague_toad", dict(E="xp.2@190", e="xp.3", u="xp.0", P="dye_linen.3", p="dye_linen.2",
                                            Q="parch.5"),
        "the plague toad mother: the plague toad's warty back carrying a clutch of translucent green eggs that "
        "rises over the frame, and under the mouth a swollen pale vocal sac that fills the whole bottom of the bust.",
        patch=[
            (0, "....eEeEeE...."),
            (1, "..AAAEuEuAAA.."),
            (2, ".AwkAeEEEAwkA."),
            (9, "ABPPPPPPPPPBCC"),
            (10, "APQPPPPPPPPpCC"),
            (11, "APQPPPPPPPPpC."),
            (12, "APPPPPPPPPppCC"),
            (13, "ABpPPPPPPPpBCC"),
        ])

add("ember_ooze", [
    "..............",
    "..............",
    "..............",
    "......kkkk....",
    "....kNhNNkk...",
    "...kNhNNNNNk..",
    "..kNNNNeNNNNk.",
    "..kNNNeENNNNk.",
    ".kNNNNNeNNeNNk",
    ".kNNeNNNNeENNk",
    ".kNNEeNNNNeNNk",
    "kNNNNeNNNNNNNk",
    "kNNNNNNNNNNNkk",
    "kkNkkNNkNNkkkk",
], dict(EMBER, N="ink.3", h="ash.3", k="ink.1"),
    "an ember ooze: a lump of black bell oil with one line of gloss on top, ember cracks glowing orange through "
    "it from inside.")

add("mire_witch", [
    ".....QQQQ.....",
    "...QQqQQQQR...",
    ".QQqQQQOQQQRR.",
    "QqQQOQQQQQOQRR",
    "RRRRRRRRRRRRRR",
    ".GG.SSSSSz.GG.",
    ".Gg.SkSSkz.Gg.",
    ".Gg.SSzSSz.gG.",
    ".gG..SzzS..Gg.",
    ".Gg.AAzzAA.gG.",
    ".gGAAABBAAAGg.",
    "..AABpBBqBAAA.",
    ".AAABpBBqBBAA.",
    "AABBBBBBBBBBAA",
], dict(S="skin_c.2", s="skin_c.1", z="skin_c.0", A="dye_moss.2", B="dye_moss.1", Q="leather.2", q="leather.3",
        R="leather.1", O="fire.1", G="hair_grey.2", g="hair_grey.1", p="xp.2"),
    "a mire witch: a drooping mushroom-cap hat dotted with orange mushroom-fire, long grey braids, a lined old "
    "face, a moss-and-mud stained apron dress with bottles hanging at the waist.")

add("ash_bellringer", [
    "..............",
    "......NN......",
    ".....NnnN.....",
    "....NnnnnM....",
    "....NnnnnM....",
    "...NneNneMM...",
    "...NnnnnnnM...",
    "..NnnnnnnnnM..",
    ".NnnnnnnnnnMM.",
    ".MMMMMMMMMMMM.",
    "NNnnnnnnnnnnMM",
    "NnnnRRrRRnnnMM",
    "NnneEnnnnneEMM",
    "NnnnnnnnnnnnMM",
], dict(SOOT, **EMBER, R="parch.2", r="parch.1"),
    "an ash bellringer: a soot hood shaped like a bell whose lip falls to the shoulders, ember light in the eye "
    "slits, burnt black robe with embers at the sleeve ends, thick rope belt.")

add("ash_crow", [
    "..............",
    "......NNN.....",
    ".....NnnnM....",
    "....NnenMM....",
    "..KKNnnnnMM...",
    "KKKKKnnnnnM...",
    ".kkkkNnnnnMM..",
    "...NnnnnnnnMM.",
    "..NnnnnnnnnMMh",
    "..NnnnnnnnMMhh",
    "..NnnMnnnnMMh.",
    ".NnnMMnnnMMhh.",
    ".NnnMMnnnMhhh.",
    "NnnMMnnnMMhh..",
], dict(SOOT, **EMBER, K="steel.1", h="ash.4"),
    "an ash crow in profile: a heavy black beak, an ember eye, feathers of ash whose edges fade to pale grey "
    "as if blowing away.")

add("bog_leech", [
    "..............",
    "..AAAA........",
    ".ABwkwB.......",
    ".AwkkkwB......",
    ".AkkkkkB......",
    ".ABwkwBBC.....",
    "..ABBBBYCC....",
    "...ABYBBCCC...",
    "....ABBYBCCD..",
    ".....ABBYBCDD.",
    "......ABBYCCD.",
    ".......ABBCDD.",
    "......ABBCDD..",
    ".....ABBCDD...",
], dict(A="dye_moss.3", B="dye_moss.2", C="dye_moss.1", D="leather.1", w="parch.4", Y="hair_blond.2"),
    "a bog leech rearing up: its front sucker turned to you with a ring of teeth, flat segmented body curving "
    "away, two sulphur-yellow stripes down the back, mud-brown belly.")

add("mire_hunter", [
    ".....r...r....",
    "....rRr.rRr...",
    "...rRRRrRRRr..",
    "...RRrRRRrRR..",
    "...RkkrRrkkR..",
    "...rRRRrRRRrg.",
    "...RrRrRrRrR..",
    "....RRrRrRR...",
    "..fHHrRRrHHf..",
    ".fHFFHFrHFFHf.",
    "fHFFfHFFHfFFHf",
    "HFFfHFFfFHfFFH",
    "FFfHFFfHFFfHFF",
    "FfHFFfHFFfHFFf",
], dict(R="wood.3", r="wood.1", g="gold.4", H="ash.4", F="ash.2", f="ash.1"),
    "the mire hunter: a mask woven from mangrove roots with two eye holes, one gold earring, a cape of grey-black "
    "heron feathers over the shoulders.")

add("bog_matron_hessa", [
    ".h.Hb.hH.y....",
    ".hWHWWbWhWW...",
    ".WwWwKKKKwWw..",
    ".wWwKKkkkKKw..",
    "..WKKSSSSKKW..",
    "..wKSeSSeSKw..",
    "..WKSSzSSSKW..",
    "..wKKSzzSKKw..",
    "...KKKSSKKK...",
    "..KKKAAAAKKK..",
    ".KKKAAAAAAKKK.",
    "KKKAAAqAAAAKKK",
    "KKAAAqqAAAqAKK",
    "KKAAAAAAAqqAKK",
], dict(EMBER, h="xp.1", H="xp.2", b="frost.1", y="bronze.3", W="wood.2", w="wood.1", K="ink.3", k="ink.2",
        S="skin_a.2", z="skin_a.1", A="dye_linen.2", q="cloth.1"),
    "Hessa, the bog matron: a black shawl wrapped round her head, an old face with ember eyes, an ash-stained "
    "white apron with red-brown stains, and on her back the great herb basket - dried herbs, a bottle and a "
    "small bell - rising over her head.")

# ======================================================================================= deep (band Dp)
add("hollow_tendril", [
    "..............",
    ".....NNNN.....",
    "....NnnnnM....",
    "....NvvvvM....",
    "....vkkkkv....",
    "....vkkkkv....",
    "....NvvvvM....",
    ".....NnnM.....",
    "...NNnnnnMM...",
    "..Nn.NnnM.nM..",
    "..Nn.NnnM.nM..",
    ".Nn..NnnM..nM.",
    ".n...NnnM...M.",
    "Nn...NnnM...nM",
], dict(DEEP, **VOID, k="ink.0"),
    "a hollow tendril: a tall, thin grey-black figure of deepslate grain, a hole ringed in violet where the face "
    "should be, two tendril arms hanging from the shoulders to the ground.")

add("abyss_priest", [
    "..............",
    ".....KKKK.....",
    "....KkkkkK....",
    "...KkSsssSK...",
    "...KksSSSsK...",
    "...KksSkSsK...",
    "...KksSkSsK...",
    "...KksSSSsK...",
    "...KKSsssSK...",
    "..KKKKKKKKKK..",
    ".KKkGKKKKGkKK.",
    "KKkKGKSSKGKkKK",
    "KkKKGSKKSGKKkK",
    "KKKKGKSSKGKKKK",
], dict(K="ink.3", k="ink.2", S="steel.3", s="steel.2", G="steel.1"),
    "an abyss priest: black cloth, a veil of silver thread pierced in rings of holes hanging over the face, a "
    "deepslate-grey stole, a silver ring-of-holes worked on the chest.")

add("hollow_crawler", [
    "..NN......NN..",
    ".N..N....N..N.",
    "N....N..N....N",
    "N....N..N....N",
    "N.....NN.....N",
    "N....NNNN....N",
    "N...NnvvnN...N",
    "....NnnvnN....",
    "....NnnnnN....",
    "...N.NkkN.N...",
    "..N..N..N..N..",
    ".N...N..N...N.",
    ".N...N..N...N.",
    "..............",
], dict(DEEP, **VOID, k="ink.0"),
    "a hollow crawler: a small body slung between legs three times its length that arch out past the frame, "
    "a violet crack down its back.")

add("null_ooze", [
    "..............",
    "..............",
    "..............",
    "......vvvv....",
    "....vNhNNvv...",
    "...vNhNNNNNv..",
    "..vNNkkkkkNNv.",
    "..vNkkkkkkkNv.",
    ".vNNkkkkkkkNNv",
    ".vNkkkkkkkkNNv",
    ".vNNkkkkkkNNNv",
    "vNNNNkkkkNNNNv",
    "vNNNNNNNNNNNvv",
    "vvNvvNNvNNvvvv",
], dict(N="steel.1@200", h="steel.3", k="ink.0", v="void.1"),
    "a null ooze: a translucent grey-black skin over an inside that does not let light through, a one-texel "
    "violet edge.")

add("entranced_miner", [
    "......vV......",
    ".....vVvV.....",
    "...YYYvVYYY...",
    "..YYYYYYYYYY..",
    "..ZZZZZZZZZZ..",
    "...SSSSSSSz...",
    "...SvSSvSSz...",
    "...SSSzSSzz..v",
    "....SSzzSz..vV",
    "..DDDzzzzD.vVv",
    ".DDdDDDDDDvVvV",
    "DDdDDDDDDDDvVD",
    "DdDDdDDDDDDDDD",
    "DDDDDDDDdDDDDD",
], dict(VOID, Y="steel.2", Z="steel.0", S="skin_c.2", z="skin_c.1", D="dye_slate.2", d="dye_slate.1"),
    "an entranced miner: a lamp helmet whose glass has grown over with amethyst and glows violet, the same "
    "violet in his eyes, dusty deepslate work clothes, amethyst crystals growing out of one shoulder.")

variant("hollow_boar", "song_boar", dict(A="steel.3", B="steel.2", C="steel.1", D="steel.0", T="void.1",
                                         t="vio.2", P="ink.3", p="ink.2", W="parch.3", w="parch.2", b="steel.3"),
        "a hollow boar head-on: the song boar's build in grey-black deepslate hide, smooth blind patches where the "
        "eyes should be, a row of amethyst crystals along the spine instead of reeds, tusks curving down.",
        patch=[(6, "???b????b?????"), (11, "w?w??????????w"), (12, "?????????????w")])

add("abyss_archer", [
    "..............",
    ".....YYYY.....",
    "....YYYYYZ....",
    "..ZZZZZZZZZZ..",
    "...WWWWWWWV...",
    "...WkkWkkV....",
    "...WkvWkvV....",
    "....WWkWV.....",
    "....WwVwV.....",
    "..JjJ.WV.JjJ..",
    ".JjjJIIIIJjjJ.",
    "JjjjJLlLlJjjjJ",
    "JjjJIIIIIIJjjJ",
    "JjjJJlLlLJJjjJ",
], dict(Y="steel.2", Z="steel.0", W="parch.4", V="parch.3", w="parch.2", v="void.1", J="wood.2", j="wood.3",
        I="wood.1", L="steel.2", l="steel.1"),
    "an abyss archer: a skeleton in a miner's cap, violet light in its eye sockets, mine-prop planks strapped over "
    "its ribs with a length of chain.")

add("abyss_hierarch", [
    "......SK......",
    ".....SSSK.....",
    "....SSkSSK....",
    "....SkkkSK....",
    "...SSSkSSSK...",
    "...KKKKKKKK...",
    "...KksSSSsK...",
    "...KksSkSsK...",
    "...KKSsssSK...",
    ".PPKKKKKKKKPP.",
    "PPKkGKKKKGkKPP",
    "PKkKGKSSKGKkKP",
    "PKKKGSKKSGKKKP",
    "PKKKGKSSKGKKKP",
], dict(K="ink.3", k="ink.2", S="steel.3", s="steel.2", G="steel.1", P="ink.2"),
    "the abyss hierarch: the priest's veil raised into a tall mitre-like hood with one large hole worked on its "
    "front, a black cape over the shoulders.")

add("tendril_mass", [
    "......NNN.....",
    ".NN..NvvvM....",
    "NvvM.vkkkv.NN.",
    "vkkv.NvvvMNvvM",
    "NvvM..NnM.vkkv",
    ".NnM.NNnMMNvvM",
    "..NnNnnnnMNnM.",
    "...NnnYYnnMM..",
    "...NnnnnnnM...",
    "..NnNnnnnMnM..",
    ".Nn.NnnnnM.nM.",
    ".n..NnnnnM..M.",
    "Nn..NnM.NnM.nM",
    "n...NnM.NnM..M",
], dict(DEEP, **VOID, k="ink.0", Y="gold.4"),
    "a tendril mass: three tendril figures grown into one, their three face holes looking three ways, a small "
    "gold ring where they are bound together.")

add("devourer_amur", [
    "..v..vV...v...",
    ".vV.NvVvN.vV..",
    "NNNNNNNNNNNNNN",
    "NnnWwWwWwWwnnN",
    "NnWwkkkkkkwWnN",
    "NWwkWwWwWkkwWN",
    "NwkWkkkkkWkkwN",
    "NWkwkkVVkkwkWN",
    "NwkWkVvvVkWkwN",
    "NWkwkkVVkkwkWN",
    "NwkWkkkkkWkkwN",
    "NWwkWwWwWkkwWN",
    "NnWwkkkkkkwWnN",
    "NnnWwWwWwWwnnN",
], dict(N="steel.1", n="steel.0", W="parch.4", w="parch.3", k="ink.0", v="void.1", V="vio.3"),
    "Amur the devourer: a vast round mouth with three rings of teeth and violet light deep inside, deepslate "
    "plates and amethyst clusters along the low back above it.")
