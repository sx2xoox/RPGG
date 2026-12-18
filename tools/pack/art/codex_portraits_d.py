"""Codex portraits: Fallen Belfry (band B), the world boss, variants (09_variants) and rares (10_rares).
See codex_portraits.py for the conventions. Rows are 14x14; ruler: 0123456789abcd. Variants reuse the base
drawing (codex_portraits_a/b/c) with the recolour and marks of their body brief; '?' in a patch keeps the base."""
from codex_portraits import add, ramp, variant
import codex_portraits_a  # noqa: F401
import codex_portraits_b  # noqa: F401
import codex_portraits_c  # noqa: F401

CLOTH = {"K": "ink.4", "k": "ink.2"}
GOLD = {"g": "gold.4", "G": "gold.3"}
SKIN = ramp("Ssz", "skin_a", (2, 1, 0))
BRASS = ramp("GHIJ", "bronze", (3, 2, 1, 0))
EMBER = {"e": "fire.1", "E": "fire.2"}

# ====================================================================================== belfry (band B)
add("hush_zealot", [
    "..............",
    ".....JJKK.....",
    "....JJKKKk....",
    "...JJKKKKKk...",
    "...JKxxKxxk...",
    "...JKKKKKKk...",
    "...JKgKKgKk...",
    "...JKKggKKk...",
    "...JKgKKgKk...",
    "..JJKKKKKKkk..",
    ".JJKKKKKKKKkk.",
    "JJgggggggggGGk",
    "JKKVVVVVVVVvkk",
    "JKKKKKKKKKKkkk",
], dict(CLOTH, **GOLD, J="ink.6", x="ink.0", V="vio.2", v="vio.1"),
    "a hush zealot: a black hood-mask with gold thread stitched in an X over the mouth, a dull black cult robe "
    "with one gold band, a violet sash.")

add("hush_cantor", [
    "..............",
    ".....KKKK.....",
    "....KkkkkK....",
    "...KkggggkK...",
    "...KggggggK...",
    "...KgxggxGK...",
    "...KggggGGK...",
    "...KggxxgGK...",
    "...KggxxgGK...",
    "...KKgxxGKK...",
    "..KKKKggKKKK..",
    ".KVKKKKKKKKVK.",
    "KKVKKKgKKKKVKK",
    "KKVKKKgKKKKVKK",
], dict(CLOTH, **GOLD, x="ink.0", V="vio.2"),
    "a hush cantor: a gold mask with its mouth stretched wide open and black inside - a song with no sound - in "
    "a black chant robe with a violet stole and gold bell buttons.")

add("bell_ember", [
    "..............",
    "..b.......b...",
    "......GGH.....",
    "....GGHHHI....",
    "...GHHHHIIJ...",
    "..GHHHHIIJJ.b.",
    "..GHHHIIJJeE..",
    "..HHHIIJJeE...",
    "..HHIIJeEe....",
    "..HIIJeE......",
    "..eEeEe.......",
    "...eEe..b.....",
    "....e.........",
    "....E.........",
], dict(BRASS, **EMBER, b="bronze.2"),
    "a bell ember: one thick curved shard of broken bell bronze, its broken edge glowing orange, three small "
    "fragments circling it, a tail of embers below.")

add("hush_executioner", [
    "........JK....",
    ".......JKkK...",
    "......JKk.Kg..",
    ".....JKkK..gG.",
    "....JKKKk.....",
    "...JKKKKkk....",
    "...JxxKxxk....",
    "...JKKKKKkk...",
    "..JKKKKKKKkk..",
    ".JKKKKKKKKKkk.",
    "SBJKLLLLLLKkBS",
    "SBBJLlLLlLkBBS",
    "BSBJLLLLLLkBSB",
    "BBSJLLLLLLkSBB",
], dict(CLOTH, **GOLD, J="ink.6", x="ink.0", L="leather.1", l="leather.2", S="skin_b.2", B="parch.3"),
    "a hush executioner: a black cone hood with only eye holes, its point flopping back with a gold bell on the "
    "end, a black leather vest, bandaged bare arms.")

add("belfry_gargoyle", [
    "JJJ........KKK",
    "JmmJ.g..g.KmmK",
    "JmJmJg..gKmKmK",
    "JmJmJJKKKkmKmK",
    "JmJ.JvKKvk.KmK",
    "Jm..JKKKKk..mK",
    "J...JwkkwK...K",
    "J....JKKk....K",
    "...JJKgKKkk...",
    "..JJKKKgKKkk..",
    ".JJKKKKKgKKkk.",
    "JJKKgKKKKKKkkk",
    "JKKKKgKKKKKkkk",
    "JKKKKKKKKKKkkk",
], dict(GOLD, J="ink.6", K="ink.5", k="ink.3", m="ink.2", v="void.1", w="parch.4"),
    "a belfry gargoyle: polished blackstone hide veined with gold, gold-tipped horns, violet eyes, bat wings of "
    "blackstone bone and dark membrane spread behind it to the frame's corners.")

add("hush_crossbowman", [
    "..............",
    ".....LLLL.....",
    "....LMMMMN....",
    "..gLMMMMMMNg..",
    ".gggggggggggg.",
    "...SSSSSSSz...",
    "...SkSSkSSz...",
    "...SSSzSSzz...",
    "....SzzzSz....",
    "..KKKSSSSKKjj.",
    ".KKKKKKKKKjwj.",
    "KKKKgKKgKKKjKK",
    "KKKKKKKKKKKKKK",
    "KKKKKKKKKKKKKK",
], dict(CLOTH, **SKIN, g="gold.4", L="steel.1", M="steel.0", N="ink.1", j="wood.2", w="parch.4"),
    "a hush crossbowman: a black iron kettle hat with a gold rim over a plain face, bolts wrapped in slips of "
    "paper over one shoulder, a black cult tunic with gold buttons.")

add("hush_echo", [
    "..............",
    "..............",
    "...WW....WW...",
    "..WwwW..WwwW..",
    ".Ww..WWWW..wW.",
    ".W..........W.",
    ".W....pp....W.",
    ".Ww..pqqp..wW.",
    "..Ww..pp..wW..",
    "...WwwwwwwW...",
    ".....WWWW.....",
    ".....W..W.....",
    "....W....W....",
    "..............",
], dict(W="parch.5@230", w="dye_linen.2@230", p="dye_linen.3", q="frost.2"),
    "a hush echo: a blank strip of white paper looping in the outline of an open human mouth, a pearly core "
    "hanging in it, the strip's two ends trailing below.")

add("archbishop_serban", [
    "..RrR.gg.RrR..",
    ".RF..VGGV..FR.",
    "RF..VVGGVV..FR",
    "rF..VVGGVV..Fr",
    "R...VVGGVV...R",
    "rF.GGGGGGGG.Fr",
    "RF..SSSSSz..FR",
    ".F..SkSSkz..F.",
    ".RF.SSzSSz.FR.",
    "..RFhSSSShFR..",
    ".VVVVGGGGVVVV.",
    "VVVVVGkkGVVVVV",
    "VVKVVGGGGVVKVV",
    "VVKVVGVVGVVKVV",
], dict(SKIN, G="gold.4", g="gold.5", V="vio.2", K="ink.3", k="ink.2", R="vio.3", r="mythic.2", F="ink.2",
        h="hair_grey.3"),
    "Serban, the archbishop: a tall violet mitre with a gold band and a gold bell finial, a grey beard, violet "
    "and black vestments with gold embroidery and a half-erased bell crest on the chest, and behind his head "
    "the broken ring of a rose window in violet and magenta glass.")

add("herald_of_silence", [
    "..............",
    "...GGGGGGGGG..",
    "...kkkkkkkkk..",
    "...GHHHHHHIJ..",
    "....HvHHvIJ...",
    "....HvHHvIJ...",
    ".....HvHvJ....",
    "..VVXHHHIJXX..",
    ".VvVVXIJXXXXX.",
    "VvVGHHHHHIJXXX",
    "VVGHkkkkkkIJXX",
    "VvGHkkkkkkkIXX",
    "VVGHkkvvkkkIXX",
    "VVGHkkkkkkkIJX",
], dict(BRASS, V="cyan.3", X="cyan.2", v="void.1", k="ink.0"),
    "the Herald of Silence: a colossus of broken bells - for a face a small bell worn upside down, weeping "
    "obsidian-violet tears, shoulders of verdigris copper, and for a body a great bell whose hollow mouth holds "
    "darkness and a violet light.")

# ================================================================================== variants (09_variants)
variant("echo_rat_white", "echo_rat", dict(A="dye_linen.3", B="dye_linen.2", C="dye_linen.1", D="dye_linen.0",
                                           W="parch.5", k="hp.2", Y="hair_blond.2", y="hair_blond.1"),
        "the white echo rat: snow-white fur, red eyes, a single wheat ear stuck through its ear (the rat the miller "
        "never catches).", patch=[(0, "..Y..........."), (1, "...yY........."), (2, "....y........."),
                                  (3, ".....?????????")])

variant("song_boar_gilded", "song_boar", dict(T="gold.4", t="gold.3", Y="gold.2", W="gold.5", w="gold.3"),
        "the gilded song boar: its reed mane the colour of wheat at sunset, gold-rimmed tusks.")

add("bandit_duelist", [
    "..............",
    "....AAAAAB....",
    "...ABBBBBBC...",
    "..CCCCCCCCCD..",
    "...SSSSSSSz...",
    "...SkSShkSz...",
    "...SSShSSzz...",
    "...SShSSSzz...",
    "....SSzzSz....",
    "...RRRRRRRr...",
    "..WWRRRRrWVV..",
    ".WWWWRrRWWVVV.",
    "WWWWWWrWWWVV..",
    "WWWVWWWWWVV...",
], dict(ramp("ABCD", "leather", (2, 1, 0, 0)), **{"S": "skin_b.2", "z": "skin_b.1", "h": "cloth.2"},
        R="hp.2", r="hp.1", W="dye_linen.3", V="dye_linen.1"),
    "the bandit duelist: a flat cap, a diagonal scar across the face, the red scarf knotted over a white "
    "duelling shirt, its left sleeve empty and tied off.")

variant("cog_hound_soot", "cog_hound", dict(B="hair_grey.1", C="hair_grey.0", A="hair_grey.2", W="hair_grey.2",
                                            U="ash.2", V="ash.1", X="ash.0"),
        "the soot cog hound: the cog hound's leather cover blackened with soot, darker grey coat.")

variant("rust_ooze_verdigris", "rust_ooze", dict(U="cyan.3@200", V="cyan.2@220", X="cyan.1", L="bronze.3",
                                                 M="bronze.2", N="bronze.1"),
        "the verdigris ooze: translucent green-blue instead of rust, copper coins drowned in it instead of nails.")

variant("logger_veteran", "rusted_logger", dict(V="cyan.2", G="bronze.3"),
        "the logger veteran: the same work coat with verdigris spreading over it and a brass name badge for twenty "
        "years' service; the iron bark has grown over the whole face.", patch=[
            (4, "..fLMNMLMNNf.."),
            (5, "..fMeNLMeNNf.."),
            (6, "..fLMVNLMNNf.."),
            (7, "...LMNVMNN...."),
            (8, "....MNNMNN...."),
            (11, "CCKGGKCCLMNUVX"),
        ])

variant("glass_jackal_spotted", "glass_jackal", dict(s="leather.2"),
        "the spotted glass jackal: the glass jackal with brown spots in its coat.", patch=[
            (4, "????????s?????"),
            (6, "???????s??s???"),
            (8, "?????????s????"),
            (11, "?????????s????"),
            (12, "???????s??s???"),
        ])

variant("prism_scorpion_dusk", "prism_scorpion", dict(A="dye_ochre.2", B="rust.2", C="rust.1", D="rust.0",
                                                      c="fire.1", v="hp.2", w="fire.2"),
        "the dusk prism scorpion: a red-sand shell and crystals faceted orange and red.")

variant("dune_ghoul_waterbearer", "dune_ghoul", dict(Y="wood.2", y="wood.1", b="leather.2", c="cyan.4"),
        "the dune ghoul water-bearer: the ghoul with a carrying pole across its shoulders and a leaking water "
        "bucket hanging from each end.", patch=[
            (8, "YYYY??????YYYY"),
            (9, "bb.??????????b"),
            (10, "bbc??????????b"),
            (11, "?c???????????c"),
        ])

variant("frost_wolf_black", "frost_wolf", dict(A="hair_dark.3", B="hair_dark.2", C="hair_dark.1",
                                               W="hair_dark.3", f="frost.1"),
        "the black frost wolf: black fur with a rim of frost along the mane.", patch=[
            (6, "?????????????f"),
            (8, "?????????????f"),
            (10, "?????????????f"),
        ])

variant("frosthorn_goat_screamer", "frosthorn_goat", dict(P="cloth.3", p="cloth.2"),
        "the screaming frosthorn goat: the same icicle horns and a swollen throat sac bulging under the jaw.",
        patch=[
            (9, "..A.PPPPPC.C.."),
            (10, ".AAPPpppPpCCC."),
            (11, "AAAAPppppCCCCC"),
        ])

variant("snow_stalker_elder", "snow_stalker", dict(W="parch.5", V="hair_grey.3"),
        "the elder snow stalker: the same two faces, the bear's muzzle grown over with white grizzled fur.",
        patch=[
            (6, ".AVAVAVABBgGg."),
            (7, "..AVWVWABBGgG."),
        ])

variant("plague_toad_pale", "plague_toad", dict(A="dye_moss.3", B="dye_linen.1", C="dye_moss.2", G="hair_grey.3",
                                                g="hair_grey.2", W="parch.5"),
        "the pale plague toad: a paler wart lump and a white belly.")

variant("ash_crow_scarlet", "ash_crow", dict(R="hp.2", r="hp.1"),
        "the scarlet ash crow: the ash crow with a crest of red head feathers.", patch=[
            (0, "......R.R....."),
            (1, "......RRR....."),
            (2, ".....RrrrM...."),
        ])

variant("ember_ooze_swollen", "ember_ooze", {},
        "the swollen ember ooze: the ember ooze blown up larger, its cracks split wide open.", patch=[
            (1, "......kkkk...."),
            (2, "....kkNhNkk..."),
            (3, "...kNhNNNNNk.."),
            (4, "..kNhNNeNNNNk."),
            (5, ".kNNNNeEeNNNNk"),
            (6, ".kNNNeEEENNNNk"),
            (7, ".kNNNNeEeNeNNk"),
            (8, "kNNNNNNeNeEeNk"),
            (9, "kNNeENNNNeEeNk"),
            (10, "kNeEEeNNNNeNNk"),
            (11, "kNNeENNNNNNNNk"),
        ])

variant("null_ooze_clear", "null_ooze", dict(N="steel.3@140", k="steel.1@120", c="cyan.3", C="cyan.4"),
        "the clear null ooze: clear grey all the way through, a lump of cyan ore dissolving inside.", patch=[
            (8, "?????cC???????"),
            (9, "????cCCc??????"),
            (10, "?????cc???????"),
        ])

variant("hollow_boar_pale", "hollow_boar", dict(A="dye_linen.3", B="dye_linen.2", C="dye_linen.1",
                                                D="dye_linen.0", b="parch.5"),
        "the pale hollow boar: hairless white skin over the same blind face and amethyst spine.")

variant("miner_foreman_lost", "entranced_miner", dict(v="cyan.3", V="cyan.4", H="bronze.3", h="bronze.2",
                                                      Q="parch.4"),
        "the lost miner foreman: the same work clothes with brass epaulettes and a whistle on a cord, and a lamp "
        "that still burns cyan - the only light in the deep not taken.", patch=[
            (6, "...SkSSkSSz..."),
            (7, "...SSSzSSzz..."),
            (8, "....SSzzSz...."),
            (9, "..HHDzzzzDHH.."),
            (10, ".DDdDQDDDDDDD."),
            (11, "DDdDDQDDDDDDDD"),
        ])

variant("bell_ember_cold", "bell_ember", dict(G="cyan.3", H="cyan.2", I="cyan.1", J="cyan.0", e="frost.1",
                                              E="frost.2", b="cyan.2"),
        "the cold bell ember: a shard of verdigris bell whose broken edge burns a cold sky blue.")

variant("belfry_gargoyle_moss", "belfry_gargoyle", dict(M="dye_moss.3"),
        "the mossy belfry gargoyle: pale moss spotting its wings.", patch=[
            (1, "?M??????????M?"),
            (3, "?M??????????M?"),
            (5, "?M??????????M?"),
        ])

variant("zealot_flagellant", "hush_zealot", dict(R="hp.2", r="hp.1", W="leather.2"),
        "the zealot flagellant: the zealot's robe torn open across the back over red welts, a whip in hand.",
        patch=[
            (9, "..JJKKKKKKkkW."),
            (10, ".JRKKrKKKKKWk."),
            (11, "JJgRggrgggWGGk"),
            (12, "JKKVRVVrVWVvkk"),
        ])

variant("hush_vanguard", "hushed_knight", dict(W="ink.6", S="ink.4", s="ink.3", z="ink.2", f="gold.4",
                                               N="vio.2", n="vio.1", M="vio.0", g="gold.4"),
        "the hush vanguard: the bell wardens' helm and plate in black, new oath marks cut in gold, a gold bell "
        "where a crest would be, a violet cult cape - a knight taken from the order.", patch=[
            (0, "......g......."),
            (1, "......gg......"),
            (11, "SSSSgSgSgSsssz"),
            (12, "SSWSSgSgSSssz."),
        ])

variant("grand_cantor", "hush_cantor", dict(V="vio.2", B="vio.3"),
        "the grand cantor: the cantor's gold mask under a tall choirmaster's crown, a violet cape, a baton tipped "
        "with a gold bell.", patch=[
            (0, "....g.g.g....."),
            (1, "....gGgGg....."),
            (2, "....gkkkg....."),
            (10, "BBKKKKggKKKKBB"),
            (11, "BVBKKKKKKKKVBB"),
        ])

# ===================================================================================== rares (10_rares)
variant("rare_reed_king", "song_boar", dict(A="hair_grey.3", B="hair_grey.2", C="leather.2", D="leather.1",
                                            u="epic.2"),
        "the Reed King: a boar with a whole reed bed grown on its back, a white-grizzled face, a violet cord "
        "knotted round its tusks.", patch=[
            (0, "T.T.TtT.T.T.T."),
            (1, "TtTtTtTtTtTtT."),
            (2, "tTtCtCtCtCtT.."),
            (9, "wuAPCppCPCDuw."),
        ])

variant("rare_saw_mother", "cog_spider", dict(P="steel.3", u="epic.2", c="bronze.2"),
        "the Saw Mother: a cog spider whose eight legs are all logging-saw blades, three baby cog spiders clinging "
        "to her back, one violet band.", patch=[
            (0, ".c.L.L..L.L.c."),
            (1, "ccLLLL..LLLLcc"),
            (3, "P..LL.GG.LL..P"),
            (4, "PP...GHHI...PP"),
            (5, "P.PPGHHHHIPP.P"),
            (6, "PP.GHeHHeHI.PP"),
            (8, ".P.GHHkkHHIJP."),
            (9, "P..uuuuuuuuJ.P"),
            (10, "PP.PHJIIIJJ.PP"),
        ])

add("rare_salt_widow", [
    "..............",
    ".....WWWW.....",
    "....WwWWwW....",
    "...WwKKKKwW...",
    "...WKSSSSKW...",
    "...wKkSSkKw...",
    "...WKSzzSKW...",
    "..WwKKSSKKwW..",
    "..wWWvvvvWWw..",
    ".WwWKKKKKKWwW.",
    "WwWWKKKKKKWWwW",
    "WWwKKKWWKKKwWW",
    "wWKKWwWWwWKKWw",
    "WWKWwWWWWwWKWW",
], dict(W="parch.5", w="ash.4", K="ink.3", S="skin_d.2", z="skin_d.1", v="epic.2"),
    "the Salt Widow: a mourning dress crusted solid with white salt crystals, black cloth showing through the "
    "cracks, a crystal-beaded lace veil falling to her shoulders, a violet ribbon at the throat.")

add("rare_old_horn", [
    "GGG...........",
    "GHHG..........",
    "GH.HG.........",
    "GH..HG...ss...",
    ".GH.AHAAAAs...",
    "..GHABBBBBC...",
    "...kABBBBBCk..",
    "...ABBBBBCC...",
    "....ABBBCC.PP.",
    "...WABBBCCWPu.",
    "..WWWBBCCWWPu.",
    ".WWWWWWWWWWPu.",
    "..WWWWWWWWWW..",
    "...WWWWWWWW...",
], dict(ramp("ABC", "hair_grey", (3, 2, 1)), G="ash.3", H="ash.2", s="ash.2", W="parch.5", P="parch.3",
        u="epic.2"),
    "Old Horn: a goat with one huge curved horn of grey stone and only a broken stump on the other side, a "
    "long white beard, a scrap of an old order banner with a violet edge on its back.")

variant("rare_toad_king", "plague_toad", dict(L="xp.2", l="xp.1", r="parch.2", u="epic.2"),
        "the Toad King: a plague toad crowned with a lily pad, a beard of reeds and a violet band.", patch=[
            (0, "...LlLLlLL...."),
            (1, "..AAALlLAAA..."),
            (2, ".AwkA.LL.AwkA."),
            (8, "AkkkkuuukkkkkC"),
            (10, ".ArWrWrWrWrC.."),
            (11, ".ArBrWrWrBrC.."),
        ])

add("rare_lamp_eater", [
    "..............",
    ".....NNNN.....",
    "....NnnnnM....",
    "....NnnnnM....",
    "....NkkkkM....",
    "....kvwvwk....",
    "....NkkkkM....",
    ".....NnnM.....",
    "...NNnccnMM...",
    "..Nn.NcCnMnM..",
    "..Nn.NGnHMnM..",
    ".Nn..GHnGHunM.",
    ".n...NnnM...M.",
    "Nn...NnnM...nM",
], dict(N="steel.2", n="steel.1", M="steel.0", k="ink.0", v="void.1", w="parch.4", c="cyan.3", C="cyan.5",
        G="ash.3", H="ash.2", u="epic.2"),
    "the Lamp Eater: a long hollow figure with a mouth torn across its face, and through its belly the three "
    "miner's lamps it swallowed - one still cyan, two going out grey - and a violet trim.")

add("rare_bell_thief", [
    "..............",
    ".....AAAA.....",
    "....ABBBBC....",
    "...ABBBBBCC...",
    "...ABxxxxCC...",
    "...ABuuxxCC...",
    "...ABxxxxCC...",
    "...ABBBBBCC...",
    "..AABBBBBCCC..",
    ".AABBBBBBBCCD.",
    "AABBBBBBBBCCDD",
    "ABRRRRRRRRRRDD",
    "ABBGBBGBBGBCDD",
    "ABBHBBHBBHBCDD",
], dict(ramp("ABCD", "ash", (4, 3, 2, 1)), x="ink.1", u="epic.2", R="leather.1", G="bronze.3", H="bronze.1"),
    "the Bell Thief: a grey thief's cloak and a grey hood pulled over the face, a scrap of violet cloth stitched "
    "on it, three stolen bell clappers hanging from the belt.")
