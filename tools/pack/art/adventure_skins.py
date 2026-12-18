"""NPC skins of the adventure module (docs/modules/diversity_world.md §2.1): the four wandering merchants and the
five caravan masters of the escort events. Painted with the same builders as tools/pack/art/npc_skins.py, which
imports this file and calls ``register`` so the skins land in the same npc_skins.yml / textures/entity/npc/.

Role cues follow docs/modules/npc_presentation.md §3.3: the wandering merchants are merchants (light apron front,
X straps on the back); the caravan masters are villagers in their region's clothes (§3.4) with no reserved marks.
The mannequins of the adventure module wear no head item, so every look here works without a hat model.
Content ids: content/world_events/merchants.yml (skin:) and events.yml (caravan_escort.skin).
"""
from __future__ import annotations


def register(npc, W, merchant_apron, hip_coat):
    # ------------------------------------------------------------------ wandering merchants (kind merchant)

    @npc("wanderer_oso", "wide", "rustwood", "merchant")
    def wanderer_oso(sk):
        """50s travelling tinker: dark hair, grey stubble, work goggles pushed up on the forehead, slate shirt with
        rolled sleeves and soot on the forearms, heavy leather apron, tool pouch and a patched knee."""
        W.body(sk, "skin_c")
        W.face(sk, iris="grey", eyes="narrow", brows="heavy", mouth="smirk", age=2, hair="hair_dark", nose="broad")
        W.ears(sk)
        W.hair(sk, "messy", "hair_dark")
        W.beard(sk, "stubble", "hair_grey")
        W.goggles(sk, strap=("leather", 1), rim=("bronze", 2), lens=("dye_slate", 3), row=1)
        W.trousers(sk, "dye_slate", 1)
        W.patch(sk, "lpants", "front", [(1, 6), (2, 6), (1, 7), (2, 7)], "dye_ochre", 2)
        W.boots(sk, "leather", height=4, tone=1)
        W.shirt(sk, "dye_slate", 2, sleeve="rolled", neck="v")
        W.elbows(sk)
        W.soot(sk, [("rarm", "front", [(1, 7), (2, 9)]), ("rarm", "outer", [(1, 8)]),
                    ("larm", "front", [(0, 8), (2, 7)])])
        merchant_apron(sk, "leather", 2, top=2, legs=4, strap=("leather", 1))
        W.belt(sk, "leather", row=9, tone=0, buckle=("steel", 3))
        W.pouch(sk, "leather", 1, side="right", row=9, w=2, h=2, flap=("leather", 2))
        W.gloves(sk, "leather", 1, rows=2)

    @npc("wanderer_safira", "slim", "glass_dunes", "merchant")
    def wanderer_safira(sk):
        """30s spice trader from the dunes: ochre head wrap with a bronze band, loose linen blouse, ochre apron
        over a slate skirt, spice bundles at the waist, gold earrings."""
        W.body(sk, "skin_e")
        W.face(sk, iris="amber", eyes="open", brows="arched", mouth="smile", hair="hair_dark", lashes=True,
               lips=("cloth", 1), brow_lift=True)
        W.ears(sk)
        W.hair(sk, "tied", "hair_dark", hat=False)
        W.head_wrap(sk, "dye_ochre", 2, tail=True, band=("bronze", 3))
        W.skirt(sk, "dye_slate", 1, rows=10)
        W.boots(sk, "leather", height=2, tone=2)
        W.shirt(sk, "dye_linen", 3, sleeve="long", neck="v")
        merchant_apron(sk, "dye_ochre", 3, top=2, legs=5, strap=("dye_ochre", 2), pocket=False)
        W.belt(sk, "bronze", row=8, h=1, tone=2)
        W.bundles(sk, [("hp", 2), ("dye_ochre", 1), ("dye_moss", 2), ("rust", 2)], row=9)
        W.earrings(sk, ("gold", 4))

    @npc("wanderer_bello", "wide", "whispering_fields", "merchant")
    def wanderer_bello(sk):
        """20s map seller: untidy blond hair, round spectacles, moss shirt, linen apron with ink stains, a leather
        satchel stuffed with rolled maps and an indigo scarf."""
        W.body(sk, "skin_b")
        W.face(sk, iris="blue", eyes="wide", brows="arched", mouth="grin", hair="hair_blond", freckles=True)
        W.ears(sk)
        W.hair(sk, "messy", "hair_blond")
        W.spectacles(sk, rim=("bronze", 3))
        W.trousers(sk, "dye_ochre", 1)
        W.boots(sk, "leather", height=3, tone=2)
        W.shirt(sk, "dye_moss", 2, sleeve="long", neck="round")
        W.elbows(sk)
        merchant_apron(sk, "dye_linen", 3, top=2, legs=4, strap=("dye_linen", 2))
        W.stains(sk, "jacket", "front", [(2, 7), (5, 5), (5, 6)], "ink", 1)
        W.scarf(sk, "dye_indigo", 2, tail=("right", 4))
        W.satchel(sk, ("leather", 2), shoulder="left", side="right", row=8, flap=("leather", 3))
        # map rolls sticking out of the satchel (parchment ends on the right side)
        for y, t in ((6, 3), (7, 2)):
            sk.fset("jacket", "right", 1, y, sk.cell("dye_linen", t, "maproll", True))
            sk.fset("jacket", "right", 2, y, sk.cell("dye_linen", t - 1, "maproll", True))

    @npc("wanderer_hera", "slim", "hushed_tundra", "merchant")
    def wanderer_hera(sk):
        """70s curio dealer: white hair in a bun, deep-lined face, indigo shawl with a fur edge, slate skirt,
        linen apron with a pocket for loupes, bronze spectacles and gold earrings."""
        W.body(sk, "skin_a")
        W.face(sk, iris="grey", eyes="narrow", brows="thin", mouth="flat", age=3, hair="hair_grey", lashes=True,
               nose="long")
        W.ears(sk)
        W.hair(sk, "updo", "hair_grey", base=3)
        W.spectacles(sk, rim=("bronze", 2))
        W.skirt(sk, "dye_slate", 1, rows=10)
        W.boots(sk, "leather", height=3, tone=1, cuff=("hair_grey", 2))
        W.shirt(sk, "dye_indigo", 1, sleeve="long", neck="round")
        W.shawl(sk, "dye_indigo", 2, depth=4)
        merchant_apron(sk, "dye_linen", 3, top=4, legs=5, strap=("dye_linen", 2))
        W.fur_trim(sk, "hair_grey", rows=(0, 0), sleeves_at=None)
        W.earrings(sk, ("gold", 4))

    # ------------------------------------------------------------------ caravan masters (kind villager)

    @npc("hans_grain", "wide", "whispering_fields", "villager")
    def hans_grain(sk):
        """40s grain dealer from the Fields: brown crop and full beard, linen shirt with rolled sleeves, ochre
        waistcoat, moss trousers, straw belt and braces."""
        W.body(sk, "skin_c")
        W.face(sk, iris="brown", eyes="open", brows="heavy", mouth="none", age=1, hair="hair_brown", nose="broad")
        W.ears(sk)
        W.hair(sk, "crop", "hair_brown")
        W.beard(sk, "full", "hair_brown")
        W.trousers(sk, "dye_moss", 1)
        W.boots(sk, "leather", height=3, tone=1)
        W.shirt(sk, "dye_linen", 2, sleeve="rolled", neck="v")
        W.elbows(sk)
        W.suspenders(sk, "leather", 1)
        W.vest(sk, "dye_ochre", 1, to_row=9, buttons=("wood", 3))
        W.belt(sk, "hair_blond", row=9, tone=2, buckle=("bronze", 2))

    @npc("irma_timber", "wide", "rustwood", "villager")
    def irma_timber(sk):
        """40s timber merchant of Rustwood: auburn braid, goggles band on the brow, dark rust shirt with rolled sleeves,
        thick leather waistcoat, leather gloves and a rope coil across the chest."""
        W.body(sk, "skin_b")
        W.face(sk, iris="green", eyes="open", brows="flat", mouth="line", age=1, hair="hair_auburn", lashes=True,
               freckles=True)
        W.ears(sk)
        W.hair(sk, "braid", "hair_auburn")
        W.braid(sk, 6, tie=("leather", 2))
        W.goggles(sk, strap=("leather", 1), rim=("steel", 2), lens=("dye_slate", 3), row=1)
        W.trousers(sk, "cloth", 1)
        W.boots(sk, "leather", height=4, tone=1)
        W.shirt(sk, "rust", 1, sleeve="rolled", neck="round")
        W.elbows(sk)
        W.vest(sk, "leather", 2, to_row=10, buttons=("steel", 3))
        W.sash(sk, "dye_ochre", 2, shoulder="left", piece="rope", w=2)
        W.belt(sk, "leather", row=9, tone=0, buckle=("steel", 3))
        W.gloves(sk, "leather", 2, rows=3)

    @npc("karim_caravan", "wide", "glass_dunes", "villager")
    def karim_caravan(sk):
        """50s head of a dune trading house: linen head wrap with an indigo band, black beard, ochre robe to the hip
        over linen, a wide bronze-buckled waist cloth and a ledger satchel."""
        W.body(sk, "skin_e")
        W.face(sk, iris="dark", eyes="narrow", brows="heavy", mouth="none", age=2, hair="hair_dark", brow_lift=True)
        W.ears(sk)
        W.hair(sk, "crop", "hair_dark", hat=False)
        W.head_wrap(sk, "dye_linen", 3, tail=True, band=("dye_indigo", 2))
        W.beard(sk, "full", "hair_dark")
        W.trousers(sk, "dye_linen", 2, knee=False)
        W.boots(sk, "leather", height=3, tone=2)
        W.shirt(sk, "dye_linen", 3, sleeve="long", neck="v")
        hip_coat(sk, "dye_ochre", 2, piece="robe", sleeves_to=9, cuff=("bronze", 2), open_front=True)
        W.belt(sk, "dye_indigo", row=8, h=2, tone=2, buckle=("bronze", 3))
        W.satchel(sk, ("leather", 1), shoulder="right", side="left", row=8)

    @npc("elsa_supply", "wide", "hushed_tundra", "villager")
    def elsa_supply(sk):
        """30s supply officer of the tundra camps: blond braid, quilted slate coat to the hip with grey fur at the
        collar and cuffs, indigo trousers, fur-cuffed boots, leather gloves and a tally pouch."""
        W.body(sk, "skin_a")
        W.face(sk, iris="blue", eyes="open", brows="flat", mouth="line", hair="hair_blond", lashes=True, blush=True)
        W.ears(sk)
        W.hair(sk, "braid", "hair_blond")
        W.braid(sk, 5, tie=("dye_indigo", 2))
        W.trousers(sk, "dye_indigo", 1)
        W.boots(sk, "leather", height=5, tone=1, cuff=("hair_grey", 2))
        W.shirt(sk, "dye_indigo", 2, sleeve="long", neck="round")
        W.coat(sk, "dye_slate", 2, to_leg=1, piece="quilt", sleeve_rows=9, opening=False)
        W.quilt(sk, ("quilt",), step=3, style="rows")
        W.fur_trim(sk, "hair_grey", rows=(0, 1), sleeves_at=8)
        W.belt(sk, "leather", row=9, tone=1, buckle=("steel", 3))
        W.pouch(sk, "leather", 2, side="left", row=9, w=2, h=2, flap=("leather", 3))
        W.gloves(sk, "leather", 1, rows=3)

    @npc("tun_herbs", "wide", "ashen_mire", "villager")
    def tun_herbs(sk):
        """70s herb dealer of the mire: grey goatee under a moss hood, oiled ash coat to the hip, thigh boots,
        herb bundles and a bottle belt."""
        W.body(sk, "skin_d")
        W.face(sk, iris="green", eyes="narrow", brows="worried", mouth="none", age=3, hair="hair_grey", nose="long")
        W.ears(sk)
        W.hair(sk, "receding", "hair_grey", hat=False)
        W.beard(sk, "goatee", "hair_grey", base=2)
        W.trousers(sk, "ash", 2)
        W.boots(sk, "leather", height=8, tone=1, cuff=("leather", 2))
        W.shirt(sk, "dye_moss", 1, sleeve="long", neck="round")
        hip_coat(sk, "ash", 3, piece="oilcoat", sleeves_to=9, cuff=("ash", 2))
        W.hood(sk, "dye_moss", 2, cowl=True)
        W.belt(sk, "leather", row=8, tone=0)
        W.bundles(sk, [("dye_moss", 2), ("hair_blond", 2), ("dye_moss", 1), ("xp", 2)], row=9)
        W.bottles(sk, [("dye_moss", 2), ("rare", 2)], row=9, start=5)
