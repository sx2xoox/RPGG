"""NPC skins of the regional towns: merchants, smiths, store keepers, medics and drill instructors
(content/npcs/town_services.yml). Painted with the same builders as tools/pack/art/npc_skins.py, which imports this
file and calls ``register`` so the skins land in the same npc_skins.yml / textures/entity/npc/.

Role cues follow docs/modules/npc_presentation.md §3.3 (merchant = light apron + X straps, keeper of a facility =
knee coat with a gold front line, trainer = 3 px sash in the class colour), region cues §3.4.
"""
from __future__ import annotations


def register(npc, W, merchant_apron, trainer_sash, facility_coat, hip_coat):

    def quilted(sk, ramp, tone, fur="hair_grey", sleeves_at=8):
        """Hushed Tundra winter coat: quilted rows, fur collar and cuffs."""
        W.coat(sk, ramp, tone, to_leg=1, piece="quilt", sleeve_rows=9, opening=False)
        W.quilt(sk, ("quilt",), step=3, style="rows")
        W.fur_trim(sk, fur, rows=(0, 1), sleeves_at=sleeves_at)

    # ------------------------------------------------------------------ Whispering Fields: ochre, moss, linen

    @npc("marlo", "wide", "whispering_fields", "merchant", hat="npc/straw_hat_red")
    def marlo(sk):
        """40s village storekeeper: round ruddy face and auburn moustache under a straw hat, ochre shirt, linen
        apron, a pencil stub behind the pocket and a bunch of price tags at the belt."""
        W.body(sk, "skin_b")
        W.face(sk, iris="hazel", eyes="open", brows="arched", mouth="none", age=1, hair="hair_auburn", nose="broad", blush=True)
        W.ears(sk)
        W.hair(sk, "crop", "hair_auburn", hat=False)
        W.beard(sk, "moustache", "hair_auburn")
        W.trousers(sk, "dye_moss", 1)
        W.boots(sk, "leather", height=3, tone=2)
        W.shirt(sk, "dye_ochre", 2, sleeve="rolled", neck="v")
        W.elbows(sk)
        merchant_apron(sk, "dye_linen", 2, top=3, legs=4, strap=("dye_linen", 1))
        W.belt(sk, "leather", row=9, tone=1, buckle=("wood", 3))
        sk.fset("jacket", "front", 5, 5, sk.cell("cloth", 2, "pencil", True))
        sk.fset("jacket", "front", 5, 4, sk.cell("wood", 3, "pencil", True))
        for x, y in ((6, 10), (7, 10), (6, 11)):
            sk.fset("jacket", "front", x, y, sk.cell("dye_linen", 3, "tags", True))

    @npc("nella", "slim", "whispering_fields", "merchant")
    def nella(sk):
        """20s hearth cook: blond bob tied with a moss kerchief, freckles, cream blouse with sleeves pushed up, a
        scorched ochre apron, one bandaged finger (glove tip)."""
        W.body(sk, "skin_a")
        W.face(sk, iris="green", eyes="open", brows="worried", mouth="grin", hair="hair_blond", lashes=True, blush=True,
               freckles=True, nose="button")
        W.ears(sk)
        W.hair(sk, "bob", "hair_blond")
        # kerchief tied over the crown
        c = sk.cell("dye_moss", 2, "kerchief")
        sk.cap("hat", "top", c)
        for f in ("right", "left", "back", "front"):
            for x in range(8):
                for y in range(0, 2 if f != "back" else 4):
                    sk.fset("hat", f, x, y, c)
        for x in (1, 4, 6):
            sk.fset("hat", "front", x, 1, sk.cell("dye_linen", 3, "kerchief", True))
        W.skirt(sk, "dye_moss", 1, rows=10)
        W.boots(sk, "wood", height=2, tone=2)
        W.shirt(sk, "dye_linen", 3, sleeve="rolled", neck="round")
        W.elbows(sk)
        merchant_apron(sk, "dye_ochre", 3, top=2, legs=5, strap=("dye_ochre", 2))
        W.belt(sk, "dye_ochre", row=8, tone=1)
        W.soot(sk, [("rleg", "front", [(1, 2)]), ("head", "front", [(6, 5)])])
        W.stains(sk, "jacket", "front", [(2, 6), (3, 6), (5, 9)], "ash", 2, piece="scorch")
        sk.lset("lsleeve", "front", 1, 10, sk.cell("dye_linen", 3, "bandage", True))
        sk.lset("lsleeve", "front", 1, 11, sk.cell("dye_linen", 2, "bandage", True))

    @npc("dain", "wide", "whispering_fields", "trainer")
    def dain(sk):
        """30s drill instructor, once one of Bran's bandits: shaggy dark hair, a scar over the mouth corner, plain
        linen pilgrim shirt under a moss gambeson, gold instructor sash, an old faded brand hidden by a wrist wrap."""
        W.body(sk, "skin_c")
        W.face(sk, iris="brown", eyes="narrow", brows="flat", mouth="line", age=1, hair="hair_dark", scar=[(2, 5), (2, 6), (1, 7)])
        W.ears(sk)
        W.hair(sk, "messy", "hair_dark")
        W.beard(sk, "stubble")
        W.trousers(sk, "dye_ochre", 1)
        W.boots(sk, "leather", height=5, tone=1, cuff=("leather", 2))
        W.shirt(sk, "dye_linen", 2, sleeve="rolled", neck="v")
        W.elbows(sk)
        W.gambeson(sk, "dye_moss", 1, skirt=1)
        trainer_sash(sk, "all", shoulder="right")
        W.belt(sk, "leather", row=9, tone=1, buckle=("bronze", 2))
        W.bracer(sk, "l", "dye_linen", 2, rows=(7, 9))
        W.knee_pads(sk, "leather", 2, rows=(5, 7))

    # ------------------------------------------------------------------ Rustwood: rust, leather, cloth

    @npc("hilda", "wide", "rustwood", "merchant")
    def hilda(sk):
        """50s smith of Cogvale: broad, grey hair cropped short under a red cloth band, a burn mark on the cheek,
        bare forearms, full leather apron from collar to knee, thick gloves."""
        W.body(sk, "skin_b")
        W.face(sk, iris="grey", eyes="narrow", brows="heavy", mouth="smirk", age=2, hair="hair_grey", nose="broad",
               scar=[(6, 5), (6, 6)])
        W.ears(sk)
        W.hair(sk, "short_f", "hair_grey", base=1)
        c = sk.cell("cloth", 2, "band")
        for f in ("right", "left", "back", "front"):
            for x in range(8):
                sk.fset("hat", f, x, 2, c)
        for y in (3, 4, 5):
            sk.fset("hat", "back", 5, y, sk.cell("cloth", 1, "band", True))
        W.trousers(sk, "dye_slate", 1)
        W.boots(sk, "ink", height=4, tone=3)
        W.shirt(sk, "rust", 1, sleeve="rolled", neck="round")
        W.elbows(sk)
        merchant_apron(sk, "leather", 1, top=0, legs=6, x0=0, x1=7, strap=("leather", 0))
        W.belt(sk, "leather", row=9, tone=0, buckle=("bronze", 3))
        W.gloves(sk, "leather", 1, rows=4)
        W.soot(sk, [("rarm", "front", [(1, 5), (2, 6)]), ("larm", "front", [(1, 6)]), ("head", "front", [(1, 5)])])

    @npc("osk", "slim", "rustwood", "facility")
    def osk(sk):
        """30s scrap broker and yard clerk: slicked auburn side part, round bronze spectacles, slate knee coat with the
        gold front line, rust waistcoat, a brass plumb weight on a cord."""
        W.body(sk, "skin_a")
        W.face(sk, iris="hazel", eyes="open", brows="arched", mouth="smirk", hair="hair_auburn", nose="long")
        W.ears(sk)
        W.hair(sk, "sidepart", "hair_auburn")
        W.spectacles(sk, rim=("bronze", 3))
        W.trousers(sk, "rust", 1)
        W.boots(sk, "leather", height=3, tone=0)
        W.shirt(sk, "dye_linen", 3, sleeve="long", neck="round")
        W.vest(sk, "rust", 2, to_row=10, buttons=("bronze", 3))
        facility_coat(sk, "dye_slate", 1, cuff=("rust", 2))
        W.collar(sk, "dye_linen", 3, style="flat")
        W.knot_cord(sk, side="left", ramp=("bronze", 2), length=5, row=8)

    @npc("rena", "slim", "rustwood", "trainer")
    def rena(sk):
        """20s drill instructor of the Cogvale watch, new to the post: high brown ponytail, wide eyes, a plaster on
        the nose, rust gambeson a size too big, gold sash, leather bracers."""
        W.body(sk, "skin_b")
        W.face(sk, iris="brown", eyes="open", brows="frown", mouth="small", hair="hair_brown", lashes=True, nose="button")
        W.ears(sk)
        W.hair(sk, "ponytail", "hair_brown")
        W.trousers(sk, "dye_slate", 2)
        W.boots(sk, "leather", height=5, tone=1, cuff=("bronze", 2))
        W.shirt(sk, "dye_linen", 2, sleeve="long", neck="round")
        W.gambeson(sk, "rust", 2, skirt=1)
        W.ponytail(sk, 3, tie=("cloth", 2))
        trainer_sash(sk, "all", shoulder="left")
        W.belt(sk, "leather", row=9, tone=0, buckle=("steel", 3))
        W.bracer(sk, "r", "leather", 2, rows=(7, 9), buckle=("bronze", 3))
        W.bracer(sk, "l", "leather", 2, rows=(7, 9), buckle=("bronze", 3))
        for x in (3, 4):
            sk.fset("hat", "front", x, 5, sk.cell("dye_linen", 3, "plaster", True))

    # ------------------------------------------------------------------ Glass Dunes: linen, ochre, indigo, bronze

    @npc("jamil", "slim", "glass_dunes", "merchant")
    def jamil(sk):
        """60s jeweller: bald crown, long white goatee, one bronze loupe over the right eye, indigo robe, linen
        apron, rings and gold earrings."""
        W.body(sk, "skin_e")
        W.face(sk, iris="amber", eyes="narrow", brows="arched", mouth="none", age=3, hair="hair_grey", nose="long", brow_lift=True)
        W.ears(sk)
        W.hair(sk, "bald", "hair_grey", base=2)
        W.beard(sk, "goatee", "hair_grey", base=3)
        W.skirt(sk, "dye_indigo", 1, rows=10, hem=("gold", 3))
        W.boots(sk, "leather", height=2, tone=2)
        W.shirt(sk, "dye_indigo", 2, sleeve="long", neck="v")
        merchant_apron(sk, "dye_linen", 3, top=4, legs=4, strap=("dye_linen", 2))
        W.belt(sk, "gold", row=8, tone=3, buckle=("bronze", 3))
        W.earrings(sk, ("gold", 4))
        # loupe on the wearer's right eye
        for x, y in ((0, 4), (3, 4), (1, 3), (2, 3), (1, 5), (2, 5)):
            sk.fset("hat", "front", x, y, sk.cell("bronze", 3, "loupe", True))
        for arm in ("rsleeve", "lsleeve"):
            sk.lset(arm, "front", 1, 10, sk.cell("gold", 4, "ring", True))

    @npc("hasna", "slim", "glass_dunes", "merchant", hat="npc/head_wrap_ochre")
    def hasna(sk):
        """30s remedy seller and mother of three: ochre head wrap, brisk dark brows, cloth-red dress, linen apron
        with a row of little bottles, a child's wooden toy stuck in the belt."""
        W.body(sk, "skin_d")
        W.face(sk, iris="dark", eyes="open", brows="frown", mouth="flat", lip=True, hair="hair_dark", lashes=True, brow_lift=True)
        W.ears(sk)
        W.hair(sk, "tied", "hair_dark", hat=False)
        W.head_wrap(sk, "dye_ochre", 2, tail=True, band=("cyan", 3))
        W.skirt(sk, "cloth", 1, rows=10)
        W.boots(sk, "leather", height=2, tone=2)
        W.shirt(sk, "cloth", 2, sleeve="rolled", neck="round")
        W.elbows(sk)
        merchant_apron(sk, "dye_linen", 2, top=2, legs=5, strap=("dye_ochre", 1))
        W.belt(sk, "dye_ochre", row=7, tone=1)
        W.bottles(sk, [("hp", 2), ("mp", 2), ("xp", 1)], row=8, start=1)
        sk.fset("jacket", "back", 5, 8, sk.cell("wood", 3, "toy", True))
        sk.fset("jacket", "back", 5, 9, sk.cell("wood", 2, "toy", True))
        W.earrings(sk, ("bronze", 3))

    @npc("farid", "wide", "glass_dunes", "facility", hat="npc/head_wrap_cloth")
    def farid(sk):
        """50s innkeeper: wine-red head wrap, full dark moustache, heavy smiling cheeks, ochre knee coat with the gold
        front line over a round belly sash."""
        W.body(sk, "skin_d")
        W.face(sk, iris="brown", eyes="narrow", brows="arched", mouth="none", age=2, hair="hair_dark", nose="broad", brow_lift=True)
        W.ears(sk)
        W.hair(sk, "crop", "hair_dark", hat=False)
        W.head_wrap(sk, "cloth", 2, tail=True, band=("bronze", 3))
        W.beard(sk, "walrus", "hair_dark", base=1)
        W.trousers(sk, "dye_linen", 2, knee=False)
        W.boots(sk, "leather", height=3, tone=1)
        W.shirt(sk, "dye_linen", 3, sleeve="long", neck="v")
        facility_coat(sk, "dye_ochre", 2, cuff=("cloth", 2))
        W.belt(sk, "cloth", row=7, h=3, tone=2)
        sk.fset("jacket", "front", 6, 10, sk.cell("cloth", 1, "belt_tail", True))
        sk.fset("jacket", "front", 6, 11, sk.cell("cloth", 1, "belt_tail", True))

    @npc("raila", "slim", "glass_dunes", "trainer")
    def raila(sk):
        """40s drill instructor of the caravan guard: dark braid, sun-lined eyes, rope burns on the forearms, sleeveless
        linen tunic, orange lasher sash, coiled whip loop at the hip."""
        W.body(sk, "skin_d")
        W.face(sk, iris="amber", eyes="narrow", brows="flat", mouth="line", age=1, hair="hair_dark", lashes=True, brow_lift=True)
        W.ears(sk)
        W.hair(sk, "braid", "hair_dark")
        W.trousers(sk, "dye_ochre", 1, knee=False)
        W.boots(sk, "leather", height=6, tone=1, cuff=("leather", 2))
        W.shirt(sk, "dye_linen", 2, sleeve="none", neck="v")
        W.vest(sk, "leather", 2, to_row=9, opening=(3, 4))
        W.braid(sk, 6, tie=("legendary", 2))
        trainer_sash(sk, "lasher", shoulder="right")
        W.belt(sk, "leather", row=9, tone=0, buckle=("bronze", 3))
        W.bracer(sk, "r", "leather", 1, rows=(6, 9), buckle=("bronze", 3))
        W.tattoo(sk, "larm", [("front", 0, 5), ("front", 1, 6), ("front", 2, 7), ("outer", 1, 6), ("outer", 2, 7)],
                 ramp=("cloth", 2))
        for x, y in ((0, 10), (1, 10), (0, 11), (1, 11)):
            sk.fset("jacket", "right", x + 1, y, sk.cell("leather", 3 if x == 0 else 1, "coil", True))

    @npc("bakir", "wide", "glass_dunes", "merchant")
    def bakir(sk):
        """30s arms dealer who tells a new story about his scar every day: slick curly dark hair, trimmed goatee, open
        linen shirt, indigo waistcoat, leather apron worn low, too many gold buttons."""
        W.body(sk, "skin_d")
        W.face(sk, iris="hazel", eyes="open", brows="arched", mouth="smirk", hair="hair_dark", brow_lift=True,
               scar=[(6, 3), (6, 5), (5, 6)])
        W.ears(sk)
        W.hair(sk, "curly", "hair_dark")
        W.beard(sk, "goatee", "hair_dark")
        W.trousers(sk, "cloth", 1, knee=False)
        W.boots(sk, "leather", height=4, tone=2, cuff=("gold", 3))
        W.shirt(sk, "dye_linen", 3, sleeve="rolled", neck="v")
        W.elbows(sk)
        W.vest(sk, "dye_indigo", 2, to_row=10, buttons=("gold", 4))
        merchant_apron(sk, "leather", 3, top=7, legs=4, strap=("leather", 1))
        W.belt(sk, "gold", row=7, tone=3)
        W.bracer(sk, "r", "leather", 2, rows=(7, 9), buckle=("gold", 4))
        W.earrings(sk, ("gold", 4))

    # ------------------------------------------------------------------ Hushed Tundra: slate, indigo, fur

    @npc("torben", "wide", "hushed_tundra", "merchant")
    def torben(sk):
        """60s camp smith of few words: bald, long full grey beard with frost in it, indigo quilted coat with rolled
        cuffs under a leather apron, fur-cuffed boots."""
        W.body(sk, "skin_a")
        W.face(sk, iris="blue", eyes="narrow", brows="heavy", mouth="none", age=3, hair="hair_grey", nose="broad")
        W.ears(sk)
        W.hair(sk, "bald", "hair_grey", base=1)
        W.beard(sk, "full", "hair_grey", base=2)
        W.trousers(sk, "dye_slate", 1)
        W.boots(sk, "leather", height=5, tone=0, cuff=("hair_grey", 2))
        W.shirt(sk, "dye_slate", 1, sleeve="rolled", neck="round")
        quilted(sk, "dye_indigo", 1, sleeves_at=None)
        merchant_apron(sk, "leather", 2, top=2, legs=6, x0=0, x1=7, strap=("leather", 1))
        W.belt(sk, "leather", row=9, tone=0, buckle=("steel", 3))
        W.gloves(sk, "leather", 1, rows=4)

    @npc("maren", "slim", "hushed_tundra", "merchant")
    def maren(sk):
        """30s camp medic: short auburn crop, wind-red cheeks, slate quilted coat with fur collar, white apron with a
        cloth-red band, a row of vials."""
        W.body(sk, "skin_a")
        W.face(sk, iris="grey", eyes="open", brows="frown", mouth="line", age=1, hair="hair_auburn", lashes=True, blush=True)
        W.ears(sk)
        W.hair(sk, "short_f", "hair_auburn")
        W.trousers(sk, "dye_indigo", 1)
        W.boots(sk, "leather", height=5, tone=1, cuff=("hair_grey", 2))
        W.shirt(sk, "dye_linen", 3, sleeve="long", neck="round")
        quilted(sk, "dye_slate", 2)
        merchant_apron(sk, "dye_linen", 3, top=3, legs=5, strap=("dye_linen", 2))
        W.belt(sk, "cloth", row=8, tone=2)
        W.bottles(sk, [("hp", 2), ("rare", 2), ("hp", 2)], row=9, start=1)
        # red band on the right arm (medic)
        for f in ("outer", "front", "inner", "back"):
            for x in range(3):
                sk.lset("rsleeve", f, x, 3, sk.cell("cloth", 2, "armband", True))
                sk.lset("rsleeve", f, x, 4, sk.cell("cloth", 1, "armband", True))

    @npc("sigri", "wide", "hushed_tundra", "facility", hat="npc/fur_cap")
    def sigri(sk):
        """40s head porter who came up from the south coast: fur cap, brown braid, broad smile, ochre-lined slate knee
        coat with gold line, a rope over the shoulder and heavy mittens."""
        W.body(sk, "skin_c")
        W.face(sk, iris="brown", eyes="narrow", brows="arched", mouth="grin", age=1, hair="hair_brown", lashes=True, blush=True)
        W.ears(sk)
        W.hair(sk, "braid", "hair_brown", hat=False)
        W.trousers(sk, "dye_ochre", 1)
        W.boots(sk, "leather", height=5, tone=1, cuff=("hair_grey", 3))
        W.shirt(sk, "dye_ochre", 2, sleeve="long", neck="round")
        facility_coat(sk, "dye_slate", 1, cuff=("hair_grey", 2))
        W.fur_trim(sk, "hair_grey", rows=(0, 1), sleeves_at=8)
        W.sash(sk, "dye_linen", 1, shoulder="left", piece="rope", w=2)
        W.belt(sk, "leather", row=9, tone=1, buckle=("bronze", 3))
        W.gloves(sk, "leather", 2, rows=3)

    # ------------------------------------------------------------------ Ashen Mire: ash, moss, leather

    @npc("gasper", "wide", "ashen_mire", "merchant")
    def gasper(sk):
        """50s mender of rusted things: thin grey hair, long worried face, moss shirt patched at the elbow, tarred
        leather apron, thigh boots, a file and a rag at the belt."""
        W.body(sk, "skin_b")
        W.face(sk, iris="green", eyes="narrow", brows="worried", mouth="frown", age=3, hair="hair_grey", nose="long")
        W.ears(sk)
        W.hair(sk, "receding", "hair_grey", base=1)
        W.beard(sk, "stubble")
        W.trousers(sk, "ash", 2)
        W.boots(sk, "leather", height=8, tone=1, cuff=("leather", 2))
        W.shirt(sk, "dye_moss", 2, sleeve="rolled", neck="round")
        W.elbows(sk)
        merchant_apron(sk, "ash", 3, top=2, legs=4, strap=("leather", 1))
        W.belt(sk, "leather", row=9, tone=1, buckle=("rust", 3))
        for y in (10, 11):
            sk.fset("jacket", "front", 0, y, sk.cell("steel", 3, "file", True))
            sk.fset("jacket", "front", 7, y, sk.cell("dye_ochre", 3, "rag", True))
        W.patch(sk, "rsleeve", "outer", [(1, 4), (2, 4), (1, 5), (2, 5)], "dye_ochre", 1)
        W.stains(sk, "jacket", "front", [(2, 5), (3, 5), (5, 8)], "rust", 2, piece="rust_stain")

    @npc("hanne", "slim", "ashen_mire", "trainer")
    def hanne(sk):
        """30s captain of the ash hunters: ash-dyed hood, moss scarf over the chin, pale scar across the nose, dark
        gambeson, green seeker sash, thigh boots."""
        W.body(sk, "skin_a")
        W.face(sk, iris="grey", eyes="narrow", brows="flat", mouth="line", hair="hair_blond", lashes=True, scar=[(3, 5), (4, 5)])
        W.ears(sk)
        W.hair(sk, "bob", "hair_blond", hat=False)
        W.trousers(sk, "ash", 2)
        W.boots(sk, "leather", height=8, tone=0, cuff=("leather", 1))
        W.shirt(sk, "dye_moss", 1, sleeve="long", neck="round")
        W.gambeson(sk, "ash", 2, skirt=1)
        W.hood(sk, "ash", 3, cowl=True, rim=True)
        W.scarf(sk, "dye_moss", 2, tail=("left", 3))
        trainer_sash(sk, "seeker", shoulder="right")
        W.belt(sk, "leather", row=9, tone=1, buckle=("steel", 2))
        W.gloves(sk, "leather", 1, rows=3)
        W.pouch(sk, "leather", 2, side="right", row=10, w=2, h=2)

    @npc("ibet", "slim", "ashen_mire", "facility")
    def ibet(sk):
        """70s keeper of the ferry store house: white bun, deep smile lines, moss knee coat with the gold front line, an
        ash-grey shawl, wooden clogs."""
        W.body(sk, "skin_c")
        W.face(sk, iris="brown", eyes="closed", brows="arched", mouth="smile", age=3, hair="hair_grey")
        W.ears(sk)
        W.hair(sk, "updo", "hair_grey", base=2)
        W.skirt(sk, "ash", 2, rows=10)
        W.boots(sk, "wood", height=2, tone=2)
        W.shirt(sk, "dye_linen", 2, sleeve="long", neck="round")
        facility_coat(sk, "dye_moss", 1, cuff=("dye_moss", 2))
        W.shawl(sk, "ash", 4, depth=4)
        W.belt(sk, "leather", row=8, tone=1, buckle=("bronze", 3))

    # ------------------------------------------------------------------ Hollow Deep: slate, ash, one cyan light

    @npc("wend", "slim", "hollow_deep", "facility")
    def wend(sk):
        """40s keeper of the miners' guild counter: flat black fringe, spectacles, slate knee coat with gold line, a
        cyan lamp charm on the breast, ink-stained cuffs."""
        W.body(sk, "skin_a")
        W.face(sk, iris="dark", eyes="narrow", brows="flat", mouth="flat", age=1, hair="hair_dark", lashes=True)
        W.ears(sk)
        W.hair(sk, "fringe", "hair_dark")
        W.spectacles(sk, rim=("steel", 3))
        W.trousers(sk, "ink", 4)
        W.boots(sk, "leather", height=4, tone=0)
        W.shirt(sk, "dye_linen", 2, sleeve="long", neck="round")
        facility_coat(sk, "dye_slate", 1, cuff=("ink", 2))
        W.collar(sk, "dye_linen", 3, style="stand")
        for x, y, t in ((5, 3, 5), (5, 4, 3), (6, 3, 3), (6, 4, 2)):
            sk.fset("jacket", "front", x, y, sk.cell("cyan", t, "lamp", True))
        W.belt(sk, "leather", row=9, tone=1, buckle=("steel", 3))

    @npc("mirel", "slim", "hollow_deep", "merchant")
    def mirel(sk):
        """20s medic who studies what the abyss does to people: curly auburn hair, bright eyes under pushed-up goggles,
        slate shirt, linen apron spotted with cyan, sample vials."""
        W.body(sk, "skin_b")
        W.face(sk, iris="green", eyes="wide", brows="arched", mouth="grin", hair="hair_auburn", lashes=True, freckles=True, nose="button")
        W.ears(sk)
        W.hair(sk, "curly", "hair_auburn")
        W.goggles(sk, strap=("leather", 1), rim=("steel", 3), lens=("cyan", 3), row=1)
        W.trousers(sk, "dye_slate", 1)
        W.boots(sk, "leather", height=4, tone=1)
        W.shirt(sk, "dye_slate", 3, sleeve="rolled", neck="round")
        W.elbows(sk)
        merchant_apron(sk, "dye_linen", 2, top=2, legs=5, strap=("leather", 1))
        W.belt(sk, "leather", row=8, tone=1)
        W.bottles(sk, [("cyan", 4), ("hp", 2), ("vio", 3)], row=9, start=1)
        W.stains(sk, "jacket", "front", [(5, 4), (2, 6)], "cyan", 3, piece="sample")
        W.gloves(sk, "leather", 2, rows=3)

    @npc("ruk", "wide", "hollow_deep", "merchant")
    def ruk(sk):
        """30s guild smith deafened by the echo: shaved head, thick brown beard, linen ear plugs on a cord, bare arms,
        dark leather apron, a cyan-lit rivet row on the belt."""
        W.body(sk, "skin_d")
        W.face(sk, iris="brown", eyes="open", brows="heavy", mouth="none", hair="hair_brown", nose="broad", brow_lift=True)
        W.ears(sk)
        W.hair(sk, "bald", "hair_brown", base=1)
        W.beard(sk, "full", "hair_brown", base=2)
        for f, x in (("right", 4), ("left", 3)):
            sk.fset("hat", f, x, 4, sk.cell("dye_linen", 3, "plug", True))
            sk.fset("hat", f, x, 5, sk.cell("dye_linen", 2, "plug", True))
        W.trousers(sk, "dye_slate", 1)
        W.boots(sk, "ink", height=5, tone=3)
        W.shirt(sk, "dye_slate", 2, sleeve="none", neck="round")
        merchant_apron(sk, "ink", 5, top=1, legs=6, x0=0, x1=7, strap=("leather", 0))
        W.belt(sk, "steel", row=9, tone=1, buckle=("cyan", 3))
        W.gloves(sk, "leather", 1, rows=4)
        W.knee_pads(sk, "leather", 1, rows=(6, 8))
        W.soot(sk, [("rarm", "front", [(1, 3), (2, 5)]), ("larm", "outer", [(1, 4), (2, 6)]), ("head", "front", [(1, 5)])])

    @npc("signe", "slim", "hollow_deep", "trainer")
    def signe(sk):
        """50s rope instructor, once a travelling acrobat: silver ponytail, laughing eyes, faded crimson tights and a
        slate jerkin, gold sash, harness straps, chalk on the gloves."""
        W.body(sk, "skin_c")
        W.face(sk, iris="blue", eyes="open", brows="arched", mouth="smirk", age=2, hair="hair_grey", lashes=True)
        W.ears(sk)
        W.hair(sk, "ponytail", "hair_grey", base=2)
        W.trousers(sk, "cloth", 1)
        W.boots(sk, "leather", height=4, tone=2)
        W.shirt(sk, "dye_linen", 2, sleeve="elbow", neck="round")
        W.vest(sk, "dye_slate", 1, to_row=10, opening=(3, 4))
        W.ponytail(sk, 4, tie=("cloth", 2))
        trainer_sash(sk, "all", shoulder="right")
        W.belt(sk, "leather", row=9, h=1, tone=1, buckle=("steel", 3))
        W.knee_pads(sk, "leather", 2, rows=(5, 7))
        W.gloves(sk, "dye_linen", 2, rows=2)
        W.earrings(sk, ("cyan", 4))

    # ------------------------------------------------------------------ Fallen Belfry: bronze, gold, ink

    @npc("ada", "slim", "fallen_belfry", "merchant")
    def ada(sk):
        """40s field smith of the bell knights: cropped blond hair with a burnt lock, steady eyes, crimson gambeson under
        a leather apron, one bronze pauldron, worn gloves."""
        W.body(sk, "skin_b")
        W.face(sk, iris="blue", eyes="narrow", brows="flat", mouth="line", age=1, hair="hair_blond", lashes=True)
        W.ears(sk)
        W.hair(sk, "short_f", "hair_blond")
        W.trousers(sk, "ink", 4)
        W.boots(sk, "leather", height=5, tone=0, cuff=("bronze", 2))
        W.shirt(sk, "cloth", 1, sleeve="rolled", neck="round")
        W.gambeson(sk, "cloth", 1, skirt=1)
        merchant_apron(sk, "leather", 2, top=3, legs=5, strap=("leather", 0))
        W.pauldron(sk, "r", "bronze", 2, trim=("gold", 3))
        W.belt(sk, "bronze", row=9, tone=2, buckle=("gold", 4))
        W.gloves(sk, "leather", 1, rows=4)
        W.soot(sk, [("larm", "front", [(1, 5), (1, 6)]), ("head", "front", [(6, 6)])])

    @npc("colette", "slim", "fallen_belfry", "facility")
    def colette(sk):
        """60s skipper of the sky barge who hates heights: weathered face, silver bob, indigo knee coat with a gold line,
        wide leather harness clipped to nothing in particular, sea boots."""
        W.body(sk, "skin_c")
        W.face(sk, iris="green", eyes="narrow", brows="thin", mouth="grin", age=2, hair="hair_grey", lashes=True)
        W.ears(sk)
        W.hair(sk, "short_f", "hair_grey", base=2)
        W.trousers(sk, "dye_linen", 1)
        W.boots(sk, "ink", height=6, tone=3, cuff=("leather", 2))
        W.shirt(sk, "dye_linen", 3, sleeve="long", neck="v")
        facility_coat(sk, "dye_indigo", 1, cuff=("gold", 3))
        W.scarf(sk, "cloth", 2, tail=("right", 4))
        W.belt(sk, "leather", row=8, h=2, tone=2, buckle=("bronze", 3))
        W.sash(sk, "leather", 2, shoulder="left", piece="harness", w=2)
        W.earrings(sk, ("gold", 4))

    @npc("ronan", "wide", "fallen_belfry", "merchant")
    def ronan(sk):
        """20s medic who walked out of the Silent Order's novitiate: shorn dark hair, downcast brows, a faded violet hem
        under a linen apron, bronze knights' badge pinned crooked, prayer cord turned into a bandage tie."""
        W.body(sk, "skin_a")
        W.face(sk, iris="dark", eyes="open", brows="worried", mouth="small", hair="hair_dark", look=-1)
        W.ears(sk)
        W.hair(sk, "crop", "hair_dark", base=1)
        W.trousers(sk, "ink", 3)
        W.boots(sk, "leather", height=3, tone=1)
        W.shirt(sk, "ash", 3, sleeve="long", neck="round")
        merchant_apron(sk, "dye_linen", 3, top=2, legs=5, strap=("dye_linen", 1))
        W.belt(sk, "dye_linen", row=8, tone=1)
        for leg in ("rpants", "lpants"):
            for x in range(4):
                sk.lset(leg, "front", x, 5, sk.cell("vio", 1, "hem", True))
        for x, y, t in ((5, 4, 3), (6, 4, 2), (6, 5, 2)):
            sk.fset("jacket", "front", x, y, sk.cell("bronze", t, "badge", True))
        W.bottles(sk, [("hp", 2), ("mp", 2)], row=9, start=2)
        W.bandage(sk, "l", rows=(8, 9))
