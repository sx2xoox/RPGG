"""Codex portraits: Whispering Fields (band F) and Rustwood (band R). See codex_portraits.py for the conventions.
Rows are 14x14; ruler: 0123456789abcd. Rim = column 0 / 13 and row 0 / 13 (drawn over only in rows 0-6)."""
from codex_portraits import add, ramp

FUR = ramp("ABCD", "leather", (3, 2, 1, 0))
STRAW = ramp("TtY", "parch", (4, 3, 2))
PINK = {"P": "cloth.3", "p": "cloth.2"}
RED = ramp("RrQ", "hp", (2, 1, 0))
SKIN = ramp("Ssz", "skin_b", (2, 1, 0))
AMBER = {"e": "legendary.3", "E": "legendary.2"}
COPPER = ramp("GHIJ", "bronze", (3, 2, 1, 0))
RUST = ramp("UVX", "rust", (3, 2, 1))
IRON = ramp("LMN", "steel", (2, 1, 0))

# ===================================================================================== fields (band F)
add("echo_rat", [
    "..............",
    "....BBBB...pp.",
    "...BPPPPC.p..p",
    "...BPppPC.p...",
    "...CPpppC..p..",
    "...ACppCD..p..",
    "..AABCCDBC..p.",
    ".AAkBBBBBBC.p.",
    ".pAABBBBBBCDp.",
    "..wWABBBBBCDp.",
    "...wWABBBBCDp.",
    "...WWABBBCCD..",
    "..WWWABBCCDD..",
    ".AWWWABBCCDDD.",
], dict(FUR, **PINK, W="parch.4", E="cyan.4"),
    "a plump straw-brown field rat in three-quarter view: two big round pink-lined ears, beady eye, white "
    "incisors under the snout, cream belly, the long tail curling up behind its back.")

add("field_bandit", [
    "..............",
    "....AAAAB.....",
    "...AABBBBC....",
    "..ABBCCCCCD...",
    "..ABSSSSSCDRr.",
    "..ABkSSkzCDRrQ",
    "..ARRRRRRrD.rQ",
    "..BRRRRRrrD...",
    "..BCRRRrrQD...",
    ".ABCCrrrQDDC..",
    "AABBRRRRrQCCD.",
    "ABBCRrRrQCCDD.",
    "ABCCCrQQCCDDD.",
    "ABCCCCCCCDDDD.",
], dict(FUR, **SKIN, **RED),
    "a field bandit: brown hood, faded red cloth over nose and mouth so only the eyes show, the knot's two tails "
    "flying behind the head, quilted leather vest.")

add("field_bandit_archer", [
    ".....TTTT.....",
    "....TtTTtY....",
    "....RRRRRR....",
    "TTTTTTTTTTTTtY",
    ".YYtttttttYYY.",
    "...nnSSSSnn...",
    "...SkSSkSsz...",
    "...RRRRRRRr...",
    "...BRRRRrrD...",
    "..ABCrrrQCDC..",
    ".AABBCCCCCCDD.",
    "AABBCBCCCCDDD.",
    "ABBCCBCCCDDDD.",
    "ABBCCBCCDDDDD.",
], dict(FUR, **STRAW, **SKIN, **RED),
    "a bandit archer: wide straw hat whose brim breaks the frame, red hat band, eyes in the brim's shade, the "
    "same red scarf as the melee bandits, leather cape over the shoulders.")

add("breeze_hawk", [
    "..........D.D.",
    "........D.CDCD",
    ".....TTT.DCDCD",
    "....TttTTBCBCD",
    "...TkwTtTABCD.",
    "..yTkkTttABCD.",
    ".byTTdTttABCD.",
    ".bkdWWWtYABCD.",
    ".k.WWWWtYABCD.",
    "...WWdWtYABCD.",
    "..WWWWWtYABCDD",
    "..WdWWdtYABCDD",
    ".WWWWWWtYABCDD",
    ".WWdWWWttABCDD",
], dict(STRAW, **FUR, W="parch.5", d="leather.2", y="lightning.1", b="steel.2"),
    "a breeze hawk in profile facing left: grey hooked beak on a yellow cere, dark eye and moustache stripe, "
    "straw head, streaked cream breast, the brown wing raised behind with gaps between its primaries (the "
    "whistling slots).")

add("song_boar", [
    "..T..T.T..T...",
    "..tT.tTt.Tt...",
    "...tTCtCtCt...",
    "..ACCCDCDCD...",
    ".AABBCCCCCDD..",
    ".ABBBBBCCCDD..",
    "AABkBBBBkCCD..",
    "ABBBBBBBBCCD..",
    ".ABBCCCCCCD...",
    "wWAPCppCPCDWw.",
    "wkWCPkkPCDDkW.",
    ".WwCCCCCCDDWw.",
    "..BCCCCCCDDD..",
    ".ABCCCCCCDDDD.",
], dict(FUR, **STRAW, P="cloth.2", p="cloth.1", W="parch.4"),
    "a song boar head-on: low wide head, stiff brown bristles with dry reeds standing in the mane, short tusks "
    "shaped like pipes with a dark finger-hole each, snout with two nostrils.")

add("reed_wisp", [
    "......T.......",
    "....T.Tt.T....",
    "....TtTtTt.T..",
    "..T.TeTtTeTt..",
    "..TtTtTeTtTt..",
    "..TeTtTtTtTe..",
    "..TtTtTtTtTt..",
    "..RRRRRRRRRR..",
    "..TtTeTtTtTt..",
    "...tYtYtYtY...",
    "....m..m......",
    "...mM...m.....",
    "...M....mM....",
    "..M......M....",
], dict(STRAW, R="leather.2", e="lightning.1", m="dye_moss.3", M="dye_moss.2"),
    "a reed wisp: five bound reed pipes of different lengths floating free, pale lightning glowing in the "
    "finger-holes, a leather binding, two loose reed leaves trailing below. No face.")

add("scarecrow_sentinel", [
    "......YtY.....",
    ".....TTTTY.k..",
    "....TttttYkk..",
    "TTTTTTTTTTTTtY",
    ".YYttttttttYY.",
    "...nnnnnnnn...",
    "...TkTTTkTt...",
    "...TTkTkTtY...",
    "...tTnnnnTY...",
    "TT.ttnTnYYY.TT",
    "TtWWWWWWWWWWtT",
    "..ABBttttBCC..",
    ".AABBtYtYBCCD.",
    "AABBBtYtYBCDD.",
], dict(FUR, **STRAW, W="wood.2"),
    "a scarecrow sentinel: burlap-sack face with X-stitched button eyes and a sewn mouth, a drooping wide "
    "straw hat with one crow feather, the spruce pole across its shoulders ending in straw tufts.")

add("bandit_captain", [
    ".........w....",
    ".........Ww...",
    "....AAAABW....",
    "..AABBBBBBCD..",
    "...ARRRRRRr...",
    "...ASSSSSzC...",
    "...BkSSkSzC...",
    "...BRRRRRrC...",
    "...BRRRrrQC...",
    ".FFFCrrrQCFFF.",
    "FFfFFCCCCFFfFf",
    "FfFFFBgCCFfFff",
    "fFFfCBgCCCfFff",
    "fFfCBBgCCCDfff",
], dict(FUR, **SKIN, **RED, F="hair_grey.2", f="hair_grey.1", g="gold.4", W="parch.4"),
    "the bandit captain: brimmed hat with a white feather, red nose cloth, a grey-brown wolf pelt over both "
    "shoulders, one row of gold buttons down the leather cuirass.")

add("old_ram", [
    "..............",
    ".GGH.WTW.HGG..",
    "GHIIJTWWTJIIHG",
    "HJ.IJAAABJI.JH",
    "HJIJABBBBCJIJH",
    ".IJgABBBBCJJI.",
    "..J.kABBCk.J..",
    "....ABBBCC....",
    "....ABBBCC....",
    ".....BBCC.....",
    "..W..BppC..W..",
    ".WTWW.CC.WWTW.",
    "WTWWTW..WTWWTW",
    "WWTWWWTWWTWWWT",
], dict(ramp("ABC", "leather", (3, 2, 1)), G="parch.5", H="parch.4", I="parch.3", J="parch.2",
        W="dye_linen.3", T="dye_linen.2", p="cloth.2", g="gold.4"),
    "the old ram: a pair of great curled ivory horns breaking the frame on both sides, a gold wind chime caught "
    "in the crack of the left horn, long pale face, thick cream curls over neck and shoulders.")

add("bandit_king_bran", [
    ".WWWWW....w.w.",
    ".WXwXW...w.X.w",
    ".WwXwW..wXXWX.",
    "..KKKKKK.w.X.w",
    ".TKKKKKKKTwTwT",
    ".TSSSSSSzTTTTT",
    "..khhSkhhTTTT.",
    "..SSSzSSz.....",
    "..hhhhhhh.....",
    "SShLLLLhhSSSS.",
    "SSRhhhhhSSBSSz",
    "SSrRSSSSSBSSSz",
    "SSSrRSSSBSSzSz",
    "SzSSrRSBSSSzSS",
], dict(**SKIN, **RED, K="ink.3", T="dye_linen.2", L="dye_linen.3", B="leather.2", h="hair_brown.1", W="wood.3", w="wood.2", X="wood.1"),
    "Bran the bandit king: a dockhand's bare torso under his load - black head wrap, broken nose, dark beard and a "
    "crooked grin, red rope and leather strap crossed on the chest, crate, canvas roll and a broken cart wheel behind.")

# ==================================================================================== rustwood (band R)
add("rust_golem", [
    "WL..........LW",
    ".LM........MN.",
    "..LM......MN..",
    "...LMLMMLMN...",
    "...LMMLMMNMN..",
    "..LLMULMMNMNN.",
    "..LMMULkkMNNN.",
    "..LMMVkeEkNMN.",
    "..LMMVkEEkNMN.",
    "..LMMXMkkMNVN.",
    ".LLMMLMMNMNVNN",
    "LLMMNLMMNMNXNN",
    "LMMNNLMMNMNNNN",
    "LMMNLLMMNMNNNN",
], dict(IRON, **RUST, **AMBER, W="steel.3"),
    "a rust golem disguised as an old iron tree: grooved iron bark with orange rust running down it, two lopped "
    "branches rising from the shoulders, one amber bulb eye glowing in the trunk's split.")

add("cog_spider", [
    "...L.L..L.L...",
    "..LLLL..LLLL..",
    "..LMML..LMML..",
    "M..LL.GG.LL..M",
    ".M...GHHI...M.",
    "..MMGHHHHIMM..",
    "MM.GHeHHeHI.MM",
    "..MGeHHHHeIM..",
    ".M.GHHkkHHIJM.",
    "M..HHHHHHIIJ.M",
    "..M.HJIIIJJ.M.",
    ".M...JJJJJ...M",
    "M.....JJ.....M",
    "..............",
], dict(IRON, **COPPER, **AMBER),
    "a cog spider head-on: a copper clock-case body with two cogs standing on its back, four amber bulb eyes, "
    "a riveted seam, thin iron legs jointed outward to the frame.")

add("rust_ooze", [
    "..............",
    "..............",
    "..............",
    "......VVVV....",
    "....VUwUUVX...",
    "...VUwUUUUVX..",
    "..VUUULLUUUVX.",
    "..VUUUMLUUUVX.",
    ".VUUUUUMUUNUVX",
    ".VUULUUUUNLUVX",
    ".VUUMNUUUUUVVX",
    "VUUUUUUUUUUVVX",
    "VVUUUUUUUUVVXX",
    "XVVUVVXVVVXXXX",
], dict(IRON, U="rust.3@200", V="rust.2@220", X="rust.1", w="legendary.3"),
    "a rust ooze: a dome of translucent orange rust-water holding a drowned nail, a bolt and a small cog, a gleam "
    "on its upper left, rust running out along the bottom.")

add("rusted_logger", [
    "..............",
    "....FFFFFF....",
    "...FfFFFFfF...",
    "..FfffffffffF.",
    "..fBSSSSLMNf..",
    "..fBSkSSMeNf..",
    "..fBSSzSLMNf..",
    "...BSSzzMNN...",
    "....zSSzNN....",
    "..CCCzzzNNVV..",
    ".CCKCCCCLMUVX.",
    "CCKCCKCCLMNUVX",
    "CKCCCCKCLMNUVX",
    "CCCKCCCCLMNVXX",
], dict(IRON, **RUST, **SKIN, **AMBER, F="hair_grey.2", f="hair_grey.1", C="dye_ochre.3", K="rust.2",
        B="skin_b.3"),
    "a rusted logger: fur ear-flap logging cap, half the face grown over by iron bark with an amber eye in the "
    "crack, the bark scab climbing over one shoulder of the rust-stained canvas work coat.")

add("clockwork_beetle", [
    "......LLL.....",
    ".....LMkML....",
    "......LML.....",
    "......NMN.....",
    "...UUUUVVVV...",
    "..UVVVUVXXXX..",
    ".kUVVVUVXXXXk.",
    "k.UVVUVVXXXX.k",
    "..UVVVUVXXXX..",
    ".kUVVUVVXXXXk.",
    "k.UUVVUVXXXX.k",
    "...UVVUVXXX...",
    "...eUeUXeX....",
    "....kk..kk....",
], dict(IRON, **RUST, e="legendary.2"),
    "a clockwork beetle seen from above: two rusted copper shell halves meeting at a centre seam, the large "
    "winding key standing out of its back, six short iron legs, red-orange eyes at the front.")

add("cog_hound", [
    ".......A..A...",
    ".......AB.AB..",
    "......ApBApB..",
    ".....ABBBBBBC.",
    "....ABBBBBBBC.",
    "...ABkeBBBBBCC",
    "..ABBBBBBBBCCD",
    ".kWWBBBBBBBCCD",
    ".WWWWWBBBBCCDD",
    "..WWWWLMLMLMNN",
    "...nWLMUVVUVXX",
    "....LMUVVUVVXX",
    "...WLUVVUVVXXX",
    "..WWLUVUVVXXXX",
], dict(ramp("ABCD", "hair_grey", (3, 2, 1, 0)), **IRON, **RUST, W="hair_grey.3", p="cloth.1", e="legendary.3"),
    "a cog hound head-on: grey wolf, iron-studded collar, a rusted leather work cover over its shoulders with "
    "a rust stain spreading down the back.")

add("rust_sentry", [
    "......j.......",
    "......jR......",
    "......jRr.....",
    "M.M.M.jM.M.M.M",
    "LMNLMNLMNLMNLM",
    "...WWWWWWW....",
    "...WkkWkkV....",
    "...WkeWkeV....",
    "....WWkWV.....",
    "....WwVwV.....",
    "..GHI.WV.IHJ..",
    ".GHIIHIIHIIJJ.",
    "GHIIHIIHIIIJJJ",
    "HIIHIIHIIHIJJJ",
], dict(IRON, **COPPER, **RED, W="parch.4", V="parch.3", w="parch.2", j="wood.2", e="legendary.3"),
    "a rust sentry: a skeleton under a helmet whose brim is a cog with eight teeth (wider than the frame), a "
    "little watchtower flag on top, faint amber in the eye sockets, a weathered copper scale vest.")

add("scrap_colossus", [
    "LMN........L.L",
    "LLMN.....LMNMN",
    ".LMNN...LMNkN.",
    "..LMN.LMNMNN..",
    "..LMNLMMMNNN..",
    "..LMNMkeMkNM..",
    ".LLMNMMMMMNM..",
    "LLMNNMgggNNMN.",
    "LMMNLNkkkNLMN.",
    "LMNULMkeEkNMN.",
    "LMNVLMNkkNNMNN",
    "LMNXLMNNNNNMNN",
    "LMNULMNLMNNMNN",
    "LMNVLMNLMNNMNN",
], dict(IRON, **RUST, **AMBER, g="gold.4"),
    "the scrap colossus: three fallen golems grown together - a massive iron-tree arm on one side, a thin "
    "mechanical claw raised on the other, a small head with an amber eye, a second amber face in the chest, a "
    "band of gold rivets.")

add("logger_foreman", [
    ".....EeE......",
    "....LeweLM....",
    "..LLLLMMMMMN..",
    "LLLggggggggMNN",
    ".MMNNNNNNNNNN.",
    "...SSSSSSSz...",
    "...SkSSkSSz...",
    "...SSSzSSzz...",
    "...hhhhhhhz...",
    "..k.hhhhhh.k..",
    ".kLMMMMMMMMNk.",
    "kCLGMGMMGMNNCk",
    "CkLMMMMMMMNNkC",
    "CCkLMGMMGMNkCC",
], dict(IRON, **SKIN, **AMBER, g="gold.4", G="bronze.3", C="leather.2", h="hair_brown.2"),
    "the logger foreman: a wide hard hat with a copper lamp burning amber on its front and a gold band, beard, "
    "an iron breastplate with copper rivets over the leather apron, two chains slung across the shoulders.")

add("cog_queen_clocara", [
    "....rRrrRr....",
    "...RrLLLLrR...",
    "..RrGggggGrR..",
    "..rLg.kk.gLr..",
    "MM.rGgLgGgr.MM",
    "M.M.rGGGGr.M.M",
    "L..MGBGBGBM..L",
    "L.MrkekkekrM.L",
    "M.MLLkLLkLLM.M",
    "r.MkeLeeLekM.r",
    "r.MGkLkkLkGM.r",
    "L..NwNLLNwN..L",
    "L...wN..Nw...L",
    "N...w....w...N",
], dict(IRON, **AMBER, R="rust.2", r="rust.1", G="gold.3", g="gold.2", B="gold.4", w="parch.5"),
    "Clocara, the clock spider: a rusted spring barrel as big as herself on her back, six amber eyes in an iron mask, bone "
    "fangs, long jointed legs round the frame.")
