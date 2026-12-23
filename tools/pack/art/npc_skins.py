#!/usr/bin/env python3
"""Authoring script for the NPC skins (docs/modules/npc_presentation.md §3, SKINS track).

    python3 tools/pack/art/npc_skins.py            # writes resourcepack/textures/entity/npc/<id>.png + npc_skins.yml
    python3 tools/pack/art/npc_skins.py --check    # paints and checks only (no writes)
    python3 tools/pack/art/npc_skins.py garon mira # only these
    python3 tools/pack/build.py --strict && python3 tools/pack/preview_skins.py    # review sheets

Each NPC is a function below that paints a skinlib.Skin with the npc_wear builders, in layering order.
Role cues (§3.3): merchant = light apron panel + X straps on the back, facility = knee-length dark coat with a
2 px gold front line, trainer = 3 px diagonal sash in the class colour (continuous front/back), rift = long
coat with a 2 px vio.3 edge and a hood, guard = RESONA armour (equipment), villager = hip-length clothes and
none of the reserved marks. Region cues follow §3.4.
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(ROOT / "tools" / "pack"))

import yaml  # noqa: E402

from rpack.palette import Palette  # noqa: E402
from skinlib import Skin  # noqa: E402
import npc_wear as W  # noqa: E402

OUT = ROOT / "resourcepack" / "textures" / "entity" / "npc"
DECL = ROOT / "resourcepack" / "npc_skins.yml"

NPCS = {}


def npc(ident, model, region, kind, hat=None):
    def deco(fn):
        NPCS[ident] = dict(fn=fn, model=model, region=region, kind=kind, hat=hat)
        return fn
    return deco


# ============================================================================================== role cues

CLASS_SASH = {"vanguard": ("hp", 2), "seeker": ("uncommon", 2), "arcanist": ("rare", 2), "cantor": ("set", 2),
              "lasher": ("legendary", 2), "dancer": ("mythic", 2), "all": ("gold", 4), "camp": ("leather", 3)}


def merchant_apron(sk, ramp, tone, **kw):
    W.apron(sk, ramp, tone, **kw)


def facility_coat(sk, ramp, tone, **kw):
    kw.setdefault("trim", ("gold", 3))
    kw.setdefault("to_leg", 6)
    W.coat(sk, ramp, tone, **kw)


def trainer_sash(sk, cls, shoulder="right"):
    r, t = CLASS_SASH[cls]
    W.sash(sk, r, t, shoulder=shoulder)


def jacket_rows(sk, ramp, tone, rows, faces=("front", "back", "right", "left"), piece="jkt"):
    c = sk.cell(ramp, tone, piece)
    for f in faces:
        for x in range(sk.s["jacket"].fw(f)):
            for y in rows:
                sk.fset("jacket", f, x, y, c)


def sleeves(sk, ramp, tone, rows, piece="slv"):
    c = sk.cell(ramp, tone, piece)
    for sl in ("rsleeve", "lsleeve"):
        for f in ("outer", "front", "inner", "back"):
            for x in range(4):
                for y in rows:
                    sk.lset(sl, f, x, y, c)
        if 0 in rows:
            sk.cap(sl, "top", c)


def face_post(sk, rows, keys, part="head", face="front", beard=True):
    """Final texels of the face, set after shading (critic2 #7, #8: dark-haired, dark-skinned and bearded faces merged
    into one dark mass from 8 blocks on). The value plan: hair, brows and beard stay dark (hair .0-.2, never the lit
    .3 that sits at the skin's value), the face keeps its skin tone and gets the light from above - a lit forehead
    row under the hairline, lit cheekbones and nose - so a light mask of skin reads between a dark cap and a dark
    beard; eye whites stay bright. Skin tones are never lightened, only shaded. '.' keeps the shaded texel.
    ``beard`` also darkens the beard on the side faces (its lit top row merged with the cheek)."""
    def fn(s):
        if beard:
            for f in ("right", "left", "back"):
                for y in range(8):
                    for x in range(8):
                        c = s.fget(part, f, x, y)
                        if c is not None and c[2] == "beard":
                            s.fset(part, f, x, y, (c[0], min(c[1], 1 if y > 5 else 2), c[2], True))
        for y, r in enumerate(rows):
            for x, ch in enumerate(r):
                if ch in ". ":
                    continue
                ramp, tone = keys[ch]
                s.fset(part, face, x, y, (ramp, tone, "face_fix", True))
    sk.post.append(fn)


def face_keys(skin, hair, iris=("hair_brown", 1), white=("dye_linen", 3), **extra):
    k = {"S": (skin, 2), "L": (skin, 3), "D": (skin, 1), "K": (hair, 0), "H": (hair, 1), "M": (hair, 2),
         "W": white, "w": ("dye_linen", 2), "I": iris, "G": ("dye_slate", 1)}
    k.update(extra)
    return k


def hip_coat(sk, ramp, tone, piece="hipcoat", sleeves_to=8, cuff=None, open_front=True):
    """Villager outer layer: hip length (body to row 11 + 1 pants row), never knee length (§3.3)."""
    W.coat(sk, ramp, tone, to_leg=1, piece=piece, sleeve_rows=sleeves_to, cuff=cuff, sleeves=sleeves_to >= 0)
    if not open_front:
        c = sk.cell(ramp, tone, piece)
        for y in range(1, 12):
            for x in (3, 4):
                sk.fset("jacket", "front", x, y, c)
    else:
        for y in range(1, 12):
            for x in (3, 4):
                sk.fset("jacket", "front", x, y, None)
        for leg in ("rpants", "lpants"):
            for y in range(0, 2):
                sk.lset(leg, "front", 3, y, None)


# ============================================================================================== Lumen Harbor
# linen shirts, indigo waistcoats, gold accents; sailors in 2 px stripes; head scarves and sailor caps.


@npc("garon", "wide", "lumen_harbor", "merchant")
def garon(sk):
    """50s ex-mercenary arms dealer: cropped dark hair, a cheek scar, indigo waistcoat under a leather apron,
    a bandaged right knee (the old wound)."""
    W.body(sk, "skin_c")
    W.face(sk, iris="dark", eyes="narrow", brows="heavy", mouth="line", mouth_x=1, age=1, hair="hair_dark", nose="broad", scar=[(6, 3), (6, 5)])
    W.ears(sk)
    W.hair(sk, "crop", "hair_dark")
    W.beard(sk, "stubble")
    W.trousers(sk, "dye_slate", 1)
    W.boots(sk, "leather", height=4, tone=1)
    W.shirt(sk, "dye_linen", 2, sleeve="rolled", neck="v")
    W.elbows(sk)
    W.vest(sk, "dye_indigo", 1, to_row=10, buttons=("gold", 3))
    merchant_apron(sk, "leather", 2, top=3, legs=4, strap=("leather", 1))
    W.belt(sk, "leather", row=9, tone=0, buckle=("bronze", 3))
    W.bracer(sk, "l", "leather", 1, rows=(7, 9), buckle=("bronze", 3))
    W.bandage(sk, "r", rows=(5, 7))
    # lit brow line under the dark crop, brows broken by the scar, stubble on the jaw (critic2 #8)
    face_post(sk, ["........",
                   "........",
                   "HLLLLLLH",
                   "DKKLSKLD",
                   "SwILSIwS",
                   "SLDLDSLS",
                   "DSSDDDSD",
                   "DDDDDDDD"], face_keys("skin_c", "hair_dark", iris=("hair_dark", 1)))


@npc("emi", "slim", "lumen_harbor", "merchant")
def emi(sk):
    """40s armourer from a sail-mender family: red kerchief over tied auburn hair, linen blouse, indigo apron,
    a pin cushion on the left wrist and a tape measure round the neck."""
    W.body(sk, "skin_b")
    W.face(sk, iris="hazel", eyes="open", brows="arched", mouth="smile", age=1, hair="hair_auburn", lashes=True)
    W.ears(sk)
    W.hair(sk, "ponytail", "hair_auburn", hat=False)
    # kerchief: hat layer over the crown, knot at the nape
    c = sk.cell("cloth", 2, "kerchief")
    for f in ("front", "right", "left", "back"):
        for x in range(8):
            for y in range(0, 2 if f == "front" else 3):
                sk.fset("hat", f, x, y, c)
    sk.cap("hat", "top", c)
    for x in range(8):
        sk.fset("hat", "front", x, 1, sk.cell("cloth", 1, "kerchief", True) if x % 3 == 0 else c)
    for x in (3, 4):
        sk.fset("hat", "back", x, 3, sk.cell("cloth", 1, "kerchief", True))
        sk.fset("hat", "back", x, 4, sk.cell("cloth", 2, "kerchief"))
    W.ponytail(sk, 3)
    W.skirt(sk, "dye_slate", 1, rows=10)
    W.boots(sk, "leather", height=2, tone=1)
    W.shirt(sk, "dye_linen", 3, sleeve="long", neck="round")
    W.elbows(sk)
    merchant_apron(sk, "dye_indigo", 2, top=2, legs=5, strap=("dye_indigo", 1))
    # tape measure: ochre band round the neck, ends hanging down the front
    tm = sk.cell("dye_ochre", 3, "tape")
    for x in range(4):
        sk.fset("jacket", "right", x, 0, tm)
        sk.fset("jacket", "left", x, 0, tm)
    for bx in range(8):
        sk.fset("jacket", "back", bx, 0, tm)
    for y in range(0, 4):
        sk.fset("jacket", "front", 1, y, tm)
        sk.fset("jacket", "front", 6, y, tm)
    # pin cushion on the left wrist
    pc = sk.cell("cloth", 3, "cushion")
    for f, x in (("outer", 0), ("outer", 1), ("front", 0), ("front", 1), ("front", 2)):
        sk.lset("lsleeve", f, x, 8, pc)
    sk.lset("lsleeve", "outer", 0, 7, sk.cell("steel", 3, "cushion", True))


@npc("pio", "wide", "lumen_harbor", "merchant")
def pio(sk):
    """20s apprentice alchemist: untidy brown hair, round bronze spectacles, moss shirt, stained linen apron,
    three potion bottles on the belt."""
    W.body(sk, "skin_d")
    W.face(sk, iris="brown", eyes="open", brows="worried", mouth="small", mouth_x=-1, hair="hair_brown", nose="long", brow_lift=True)
    W.ears(sk)
    W.hair(sk, "messy", "hair_brown")
    W.spectacles(sk, rim=("bronze", 3))
    W.trousers(sk, "dye_ochre", 1)
    W.boots(sk, "leather", height=3, tone=2)
    W.shirt(sk, "dye_moss", 2, sleeve="rolled", neck="round")
    W.elbows(sk)
    merchant_apron(sk, "dye_linen", 3, top=1, legs=4, strap=("dye_linen", 2))
    W.stains(sk, "jacket", "front", [(2, 6), (5, 9), (5, 10)], "dye_moss", 2)
    W.stains(sk, "jacket", "front", [(3, 4)], "rare", 1)
    W.belt(sk, "leather", row=8, tone=1, buckle=("bronze", 2))
    W.bottles(sk, [("hp", 2), ("mp", 2), ("dye_moss", 3)], row=9, start=1)


@npc("ben", "wide", "lumen_harbor", "merchant")
def ben(sk):
    """60s retired boatswain: grey receding hair and walrus moustache, ochre shirt with an anchor tattoo on the
    right forearm, red neckerchief, indigo apron."""
    W.body(sk, "skin_a")
    W.face(sk, iris="blue", eyes="narrow", brows="heavy", mouth="none", age=2, hair="hair_grey", look=-1)
    W.ears(sk)
    W.hair(sk, "receding", "hair_grey")
    W.beard(sk, "walrus", "hair_grey", base=2)
    W.trousers(sk, "dye_slate", 2)
    W.boots(sk, "leather", height=3, tone=1)
    W.shirt(sk, "dye_ochre", 2, sleeve="rolled", neck="v")
    W.elbows(sk)
    W.tattoo(sk, "rarm", [("front", 1, 6), ("front", 0, 7), ("front", 1, 7), ("front", 2, 7), ("front", 1, 8),
                          ("front", 0, 9), ("front", 1, 9), ("front", 2, 9)], ramp=("dye_indigo", 1))
    merchant_apron(sk, "dye_indigo", 2, top=3, legs=4, strap=("dye_indigo", 1))
    W.kerchief(sk, "cloth", 2)


@npc("rahim", "wide", "lumen_harbor", "merchant")
def rahim(sk):
    """50s exchange keeper from the Glass Dunes: full black beard, linen tunic, indigo apron, wide gold sash belt.
    The beard is trimmed to the jaw under lit cheekbones and a lit brow line, so the face reads between the black
    hair and the black beard at 8 blocks (critic2 #8)."""
    W.body(sk, "skin_e")
    W.face(sk, iris="dark", eyes="open", brows="arched", mouth="none", age=1, hair="hair_dark", look=1, brow_lift=True)
    W.ears(sk)
    W.hair(sk, "sidepart", "hair_dark")
    W.beard(sk, "full", "hair_dark")
    W.trousers(sk, "dye_linen", 2)
    W.boots(sk, "leather", height=2, tone=2)
    W.shirt(sk, "dye_linen", 3, sleeve="long", neck="v")
    W.elbows(sk)
    merchant_apron(sk, "dye_indigo", 2, top=2, legs=5, strap=("dye_indigo", 1), pocket=False)
    W.belt(sk, "gold", row=8, h=2, tone=3, buckle=("bronze", 3))
    W.earrings(sk)
    face_post(sk, ["........",
                   "........",
                   "HLLLLLLH",
                   "HKKLSKKH",
                   "HWILSWIH",
                   "HLSLDSLH",
                   "HHKDDKHH",
                   "HMHYHYMH"], face_keys("skin_e", "hair_dark", iris=("hair_dark", 1), Y=("hair_grey", 1)))


@npc("masa", "slim", "lumen_harbor", "merchant")
def masa(sk):
    """50s grocer from a Fields farm: black bob, linen blouse with rolled sleeves, moss apron, ochre skirt."""
    W.body(sk, "skin_c")
    W.face(sk, iris="brown", eyes="narrow", brows="flat", mouth="smile", age=1, hair="hair_dark", lashes=True, nose="button")
    W.ears(sk)
    W.hair(sk, "bob", "hair_dark")
    W.skirt(sk, "dye_ochre", 2, rows=10)
    W.boots(sk, "wood", height=2, tone=2)
    W.shirt(sk, "dye_linen", 2, sleeve="rolled", neck="round")
    W.elbows(sk)
    merchant_apron(sk, "dye_moss", 3, top=2, legs=5, strap=("dye_moss", 2))
    W.belt(sk, "dye_moss", row=8, tone=1)


@npc("cecil", "slim", "lumen_harbor", "facility")
def cecil(sk):
    """30s banker: black hair in a tight bun, indigo knee coat with gold front line and buttons, high linen collar."""
    W.body(sk, "skin_e")
    W.face(sk, iris="dark", eyes="open", brows="thin", mouth="line", hair="hair_dark", lashes=True, lips=("cloth", 1), nose="long", brow_lift=True)
    W.ears(sk)
    W.hair(sk, "updo", "hair_dark")
    W.trousers(sk, "dye_slate", 1)
    W.boots(sk, "ink", height=3, tone=3)
    W.shirt(sk, "dye_linen", 3, sleeve="long", neck="round")
    facility_coat(sk, "dye_indigo", 1, cuff=("dye_indigo", 0))
    W.collar(sk, "dye_linen", 3, style="stand")
    for y in (3, 6, 9):
        sk.fset("jacket", "front", 2, y, sk.cell("gold", 4, "coat_btn", True))
    W.earrings(sk, ("gold", 4))


@npc("orban", "wide", "lumen_harbor", "merchant")
def orban(sk):
    """60s blacksmith: black beard, soot on bare forearms, heavy leather apron from chest to knee, thick gloves."""
    W.body(sk, "skin_c")
    W.face(sk, iris="brown", eyes="narrow", brows="heavy", mouth="none", age=2, hair="hair_dark", nose="broad")
    W.ears(sk)
    W.hair(sk, "crop", "hair_dark")
    W.beard(sk, "full", "hair_dark", base=2)
    W.trousers(sk, "dye_slate", 1)
    W.boots(sk, "leather", height=4, tone=0)
    W.shirt(sk, "dye_linen", 1, sleeve="rolled", neck="round")
    merchant_apron(sk, "leather", 1, top=0, legs=6, x0=0, x1=7, strap=("leather", 0))
    W.belt(sk, "leather", row=9, tone=1, buckle=("steel", 2))
    W.gloves(sk, "leather", 2, rows=4)
    W.soot(sk, [("rarm", "front", [(1, 5), (2, 6)]), ("larm", "front", [(2, 5), (1, 7)]),
                ("head", "front", [(6, 2)])])
    # lit brow line (one soot smudge), lit cheekbones above a dark beard: the face reads at 8 blocks (critic2 #8)
    face_post(sk, ["........",
                   "........",
                   "HLLLLLAH",
                   "DKKLSKKD",
                   "SwILSIwS",
                   "HLDLDSLH",
                   "HHKDDKHH",
                   "HMHYHYMH"], face_keys("skin_c", "hair_dark", A=("ash", 2), Y=("hair_grey", 2)))


@npc("felix", "wide", "lumen_harbor", "facility")
def felix(sk):
    """40s guild clerk: neat blond side part, indigo knee coat with gold front line, guild badge on the chest."""
    W.body(sk, "skin_b")
    W.face(sk, iris="blue", eyes="open", brows="flat", mouth="flat", lip=True, age=1, hair="hair_blond", nose="long")
    W.ears(sk)
    W.hair(sk, "sidepart", "hair_blond")
    W.trousers(sk, "dye_slate", 2)
    W.boots(sk, "ink", height=3, tone=3)
    W.shirt(sk, "dye_linen", 3, sleeve="long", neck="round")
    facility_coat(sk, "dye_indigo", 2, cuff=("dye_indigo", 1))
    W.collar(sk, "dye_linen", 3, style="flat")
    # guild badge 2x2 (gold.5) on the left breast
    for x, y, t in ((5, 2, 5), (6, 2, 4), (5, 3, 4), (6, 3, 3)):
        sk.fset("jacket", "front", x, y, sk.cell("gold", t, "badge", True))


@npc("nuri", "slim", "lumen_harbor", "facility")
def nuri(sk):
    """20s quest-board keeper from a fishing family: brown braid, slate knee coat with gold line, satchel of notices."""
    W.body(sk, "skin_a")
    W.face(sk, iris="brown", eyes="open", brows="flat", mouth="flat", mouth_x=1, lip=True, hair="hair_brown", freckles=True, nose="button")
    W.ears(sk)
    W.hair(sk, "braid", "hair_brown")
    W.trousers(sk, "dye_indigo", 1)
    W.boots(sk, "leather", height=3, tone=1)
    W.shirt(sk, "dye_linen", 3, sleeve="long", neck="round")
    facility_coat(sk, "dye_slate", 2, cuff=("dye_slate", 1))
    W.braid(sk, rows=5, tie=("gold", 3))
    W.satchel(sk, ("leather", 2), shoulder="left", side="right", row=8, flap=("leather", 3))
    # a folded notice sticking out of the satchel
    for y in (7, 8):
        sk.fset("jacket", "right", 1, y, sk.cell("parch", 4, "notice", True))
    sk.fset("jacket", "right", 2, 7, sk.cell("parch", 3, "notice", True))


@npc("ivan", "wide", "lumen_harbor", "trainer")
def ivan(sk):
    """40s drill instructor (all classes): grey crew cut, left ear half gone. Harbour colours (critic2 #5: the worn
    Fields leggings drew a green and white striped tunic from chest to knee that drowned the trainer sash): an indigo
    quilted gambeson over a linen shirt, slate trousers, a steel shoulder plate and bracer on the sword arm (RESONA
    light armour painted on the skin, §3.6), and the reserved gold.4 sash as the one bright diagonal on the dark
    indigo, front and back."""
    W.body(sk, "skin_c")
    W.face(sk, iris="grey", eyes="narrow", brows="frown", mouth="line", age=1, hair="hair_grey", nose="broad")
    W.ears(sk, cut_left=True)
    W.hair(sk, "crop", "hair_grey", base=1)
    W.trousers(sk, "dye_slate", 1)
    W.boots(sk, "leather", height=5, tone=1, cuff=("leather", 2))
    W.shirt(sk, "dye_linen", 2, sleeve="long", neck="round")
    W.gambeson(sk, "dye_indigo", 1, skirt=2)
    W.collar(sk, "dye_indigo", 2, style="flat")
    W.pauldron(sk, "r", "steel", 2, trim=("leather", 1))
    trainer_sash(sk, "all", shoulder="left")
    W.belt(sk, "leather", row=9, tone=1, buckle=("steel", 3))
    W.bracer(sk, "r", "steel", 2, rows=(6, 8))
    W.bracer(sk, "l", "leather", 1, rows=(6, 8))
    W.gloves(sk, "leather", 1, rows=3)


@npc("zaha", "slim", "lumen_harbor", "rift")
def zaha(sk):
    """30s rift warden, back alone from the rift. Reads as a warden, not a cultist (critic1): a weathered slate
    travelling hood and knee coat, a warm leather belt and bag, the fringe showing under the hood. critic2 #7: the
    face read as a black hole in the hood at night and the vio stripe as one robe panel from collar to feet. Now the
    hood's inner shadow stays on the hood (no shaded ring on the face), the face has a lit brow line, cheekbones and
    nose and bright eye whites; the 2 px vio.3 edge band runs where a coat has edges - round the hem, the cuffs and
    down the parted skirt below the belt - and the closed wrap above the belt is plain slate. The RESONA lantern is
    her hand item."""
    W.body(sk, "skin_e")
    W.face(sk, iris="brown", eyes="open", brows="thin", mouth="small", hair="hair_dark", brow_lift=True)
    W.ears(sk)
    W.hair(sk, "long", "hair_dark", hat=False)
    W.trousers(sk, "dye_slate", 1)
    W.boots(sk, "leather", height=4, tone=1, cuff=("leather", 2))
    W.shirt(sk, "dye_linen", 2, sleeve="long", neck="round")
    W.coat(sk, "dye_slate", 2, to_leg=7, cuff=("dye_slate", 1), sleeve_rows=9)
    vio = sk.cell("vio", 3, "coat_edge")
    seam = sk.cell("dye_slate", 1, "coat_in", True)
    # closed wrap above the belt: the overlap is a darker slate fold line, no colour
    for y in range(0, 12):
        for x in (3, 4):
            sk.fset("jacket", "front", x, y, None)
        sk.fset("jacket", "front", 4, y, seam if y else None)
        sk.fset("jacket", "front", 3, y, sk.cell("dye_slate", 2, "coat") if y else None)
    # skirt parted below the belt: 1 px vio edge on each panel, the slate trousers between them
    for y in range(0, 8):
        sk.lset("rpants", "front", 3, y, None)
        sk.lset("lpants", "front", 3, y, None)
        sk.lset("rpants", "front", 2, y, vio)
        sk.lset("lpants", "front", 2, y, vio)
    # 2 px hem band all round the skirt (front, sides, back: readable from every side)
    for leg in ("rpants", "lpants"):
        for f in ("outer", "front", "back", "inner"):
            for x in range(4):
                if f == "front" and x == 3:
                    continue
                for y in (6, 7):
                    sk.lset(leg, f, x, y, vio)
    # 2 px cuffs
    for sl in ("rsleeve", "lsleeve"):
        for f in ("outer", "front", "inner", "back"):
            for x in range(4):
                for y in (8, 9):
                    sk.lset(sl, f, x, y, vio)
    W.hood(sk, "dye_slate", 3, inner=("dye_slate", 2), rim=True)
    W.belt(sk, "leather", row=8, tone=2, buckle=("bronze", 3))
    W.pouch(sk, "leather", 2, side="right", row=9, w=2, h=2)
    face_post(sk, ["........",
                   "........",
                   "GMMLLMLG",
                   "GSHLSHSG",
                   "gWILSIWg",
                   "gLSLDSLg",
                   "gDSSDSDg",
                   "gDDSSDDg"], face_keys("skin_e", "hair_dark", M=("hair_dark", 2), g=("dye_slate", 2)),
              beard=False)


@npc("mira", "slim", "lumen_harbor", "facility")
def mira(sk):
    """50s lighthouse keeper: auburn hair tied low, indigo knee coat with gold line, a short slate sea cape."""
    W.body(sk, "skin_a")
    W.face(sk, iris="green", eyes="narrow", brows="arched", mouth="smile", age=2, hair="hair_auburn", lashes=True)
    W.ears(sk)
    W.hair(sk, "ponytail", "hair_auburn")
    W.trousers(sk, "dye_slate", 1)
    W.boots(sk, "leather", height=4, tone=1)
    W.shirt(sk, "dye_linen", 3, sleeve="long", neck="round")
    facility_coat(sk, "dye_indigo", 1, cuff=("dye_indigo", 0))
    # short cape over the shoulders and upper back, clasped at the throat
    c = sk.cell("dye_slate", 2, "cape")
    for f in ("right", "left", "back"):
        for x in range(sk.s["jacket"].fw(f)):
            for y in range(0, 5):
                if f == "back" and y == 4 and x % 2:
                    continue
                sk.fset("jacket", f, x, y, c)
    for x in (0, 1, 6, 7):
        for y in range(0, 3):
            sk.fset("jacket", "front", x, y, c)
    sk.fset("jacket", "front", 2, 0, sk.cell("gold", 4, "clasp", True))
    sk.fset("jacket", "front", 5, 0, sk.cell("gold", 4, "clasp", True))
    sk.cap("jacket", "top", c)
    for sl in ("rsleeve", "lsleeve"):
        for f in ("outer", "front", "back"):
            for x in range(3):
                for y in range(0, 3):
                    sk.lset(sl, f, x, y, c)
        sk.cap(sl, "top", c)
    W.ponytail(sk, 2)
    W.belt(sk, "leather", row=8, tone=1, buckle=("gold", 3))


@npc("bao", "wide", "lumen_harbor", "villager", hat="npc/sailor_cap")
def bao(sk):
    """70s deep-sea sailor: grey beard, pipe, indigo-striped shirt, trousers rolled to the calf, bare shins."""
    W.body(sk, "skin_d")
    W.face(sk, iris="grey", eyes="narrow", brows="heavy", mouth="none", age=3, hair="hair_grey")
    W.ears(sk)
    W.hair(sk, "crop", "hair_grey", hat=False)
    W.beard(sk, "full", "hair_grey", base=2)
    W.pipe(sk)
    W.trousers(sk, "dye_linen", 1, rows=(0, 7))
    for pl in ("rpants", "lpants"):
        sk.rows(pl, 7, 7, sk.cell("dye_linen", 2, "roll"))
    W.boots(sk, "leather", height=2, tone=1)
    W.shirt(sk, "dye_linen", 3, sleeve="elbow", neck="round")
    W.stripes(sk, ("dye_linen", 3), ("dye_indigo", 2), part_rows=(1, 11))
    W.belt(sk, "leather", row=10, tone=1, buckle=("bronze", 2))


@npc("esa", "slim", "lumen_harbor", "villager", hat="npc/straw_hat_indigo")
def esa(sk):
    """20s fisher: long blond hair under a straw hat, linen shirt, moss waistcoat, knee-high wading boots."""
    W.body(sk, "skin_b")
    W.face(sk, iris="blue", eyes="open", brows="thin", mouth="small", hair="hair_blond", lashes=True, look=1)
    W.ears(sk)
    W.hair(sk, "long", "hair_blond", hat=False)
    W.hair_drape(sk, 3)
    W.trousers(sk, "dye_indigo", 2)
    W.boots(sk, "leather", height=7, tone=1, cuff=("leather", 2))
    W.shirt(sk, "dye_linen", 3, sleeve="rolled", neck="v")
    W.elbows(sk)
    W.vest(sk, "dye_moss", 1, to_row=10, opening=(3, 4))
    W.belt(sk, "leather", row=10, tone=2)
    W.pouch(sk, "leather", 2, side="left", row=10, w=2, h=2)


@npc("lu", "slim", "lumen_harbor", "villager")
def lu(sk):
    """8-year-old from the fish shop by the lighthouse: brown bob, freckles, indigo-striped shirt, short trousers."""
    W.body(sk, "skin_c")
    W.face(sk, iris="dark", eyes="tall", brows="thin", brow_row=2, mouth="grin", hair="hair_brown", freckles=True, nose="button")
    W.ears(sk)
    W.hair(sk, "bob", "hair_brown")
    W.trousers(sk, "dye_ochre", 2, short=True)
    W.boots(sk, "leather", height=2, tone=2)
    W.shirt(sk, "dye_linen", 3, sleeve="short", neck="round")
    W.stripes(sk, ("dye_linen", 3), ("cloth", 2), part_rows=(1, 11))
    W.belt(sk, "dye_indigo", row=11, tone=1)


@npc("tobi", "wide", "lumen_harbor", "villager", hat="npc/drover_hood")
def tobi(sk):
    """30s carter, an innkeeper's son from the Fields: curly brown hair, ochre shirt, leather jerkin, red scarf."""
    W.body(sk, "skin_b")
    W.face(sk, iris="hazel", eyes="open", brows="flat", mouth="grin", hair="hair_brown", nose="button")
    W.ears(sk)
    W.hair(sk, "curly", "hair_brown")
    W.beard(sk, "stubble")
    W.trousers(sk, "dye_moss", 1)
    W.boots(sk, "leather", height=4, tone=1, cuff=("leather", 2))
    W.shirt(sk, "dye_ochre", 2, sleeve="long", neck="round")
    W.elbows(sk)
    W.vest(sk, "leather", 1, to_row=11, opening=(3, 4))
    W.scarf(sk, "cloth", 2, tail=("left", 3))
    W.gloves(sk, "leather", 2, rows=2)


@npc("kasim", "wide", "lumen_harbor", "trainer")
def kasim(sk):
    """50s whip trainer, a caravan driver from the Dunes: black hair tied in a knot, goatee, leather vest over an
    ochre shirt, orange (lasher) sash. Brows thinned to one dark texel each over a lit brow line, the goatee kept to
    the moustache corners and the chin (critic2 #8: the heavy brows and lit goatee merged with the dark face)."""
    W.body(sk, "skin_e")
    W.face(sk, iris="brown", eyes="open", brows="flat", mouth="flat", lip=True, age=1, hair="hair_dark", nose="broad", brow_lift=True)
    W.ears(sk)
    W.hair(sk, "tied", "hair_dark")
    W.beard(sk, "goatee", "hair_dark")
    W.trousers(sk, "dye_linen", 2)
    W.boots(sk, "leather", height=5, tone=1)
    W.shirt(sk, "dye_ochre", 2, sleeve="long", neck="v")
    W.vest(sk, "leather", 1, to_row=10, opening=(2, 3, 4, 5))
    trainer_sash(sk, "lasher", shoulder="right")
    W.belt(sk, "leather", row=10, tone=0, buckle=("bronze", 3))
    W.bracer(sk, "r", "leather", 1, rows=(7, 9))
    W.bracer(sk, "l", "leather", 1, rows=(7, 9))
    face_post(sk, ["........",
                   "........",
                   "HLLLLLLH",
                   "DDHLSHDD",
                   "SWILSIWS",
                   "SLHLDHLS",
                   "SSHDDHSS",
                   "SSHYMYSS"], face_keys("skin_e", "hair_dark", Y=("hair_grey", 1)))


@npc("haneui", "slim", "lumen_harbor", "trainer")
def haneui(sk):
    """30s dance teacher from the Fields festival village: black updo with a gold pin, linen wrap top,
    crimson (dancer) sash, wide moss trousers."""
    W.body(sk, "skin_a")
    W.face(sk, iris="dark", eyes="open", brows="arched", mouth="smile", hair="hair_dark", lashes=True, lips=("cloth", 2))
    W.ears(sk)
    W.hair(sk, "updo", "hair_dark")
    sk.fset("hat", "top", 1, 2, sk.cell("gold", 4, "pin", True))
    sk.fset("hat", "top", 0, 2, sk.cell("gold", 3, "pin", True))
    sk.fset("hat", "right", 6, 0, sk.cell("gold", 4, "pin", True))
    W.trousers(sk, "dye_moss", 2, knee=False)
    for pl in ("rpants", "lpants"):
        # wide trouser legs gathered at the ankle
        sk.rows(pl, 4, 9, sk.cell("dye_moss", 2, "wide"))
        sk.rows(pl, 9, 9, sk.cell("dye_moss", 1, "wide"))
    W.boots(sk, "leather", height=2, tone=2)
    W.shirt(sk, "dye_linen", 3, sleeve="long", neck="v")
    # wrap top: the left panel crosses over the right
    c = sk.cell("dye_linen", 2, "wrap")
    for y in range(1, 9):
        for x in range(8):
            if x >= 7 - y // 1 - 0 and x >= 2:
                sk.fset("jacket", "front", x, y, c)
    trainer_sash(sk, "dancer", shoulder="right")
    W.belt(sk, "dye_moss", row=9, h=1, tone=1)


# ============================================================================================== Whispering Fields
# ochre, moss, linen; straw belts; straw and reed hats.


@npc("popo", "slim", "whispering_fields", "villager", hat="npc/straw_hat")
def popo(sk):
    """10-year-old shepherd: auburn mop under a frayed straw hat, moss shirt, straw belt, short trousers."""
    W.body(sk, "skin_b")
    W.face(sk, iris="brown", eyes="tall", brows="thin", brow_row=2, mouth="grin", hair="hair_auburn", blush=True, nose="button")
    W.ears(sk)
    W.hair(sk, "messy", "hair_auburn", hat=False)
    W.trousers(sk, "dye_ochre", 1, short=True)
    W.boots(sk, "leather", height=3, tone=2)
    W.shirt(sk, "dye_moss", 2, sleeve="elbow", neck="round")
    W.belt(sk, "hair_blond", row=9, tone=2, buckle=("wood", 2))
    # a sheep-wool tuft caught on the shirt
    sk.fset("jacket", "front", 2, 4, sk.cell("dye_linen", 3, "wool", True))


@npc("gord", "wide", "whispering_fields", "villager")
def gord(sk):
    """50s miller: grey thinning hair, moustache, linen shirt with two scattered flour smudges, leather braces."""
    W.body(sk, "skin_a")
    W.face(sk, iris="hazel", eyes="narrow", brows="worried", mouth="none", age=2, hair="hair_grey")
    W.ears(sk)
    W.hair(sk, "receding", "hair_grey", base=2)
    W.beard(sk, "moustache", "hair_grey")
    W.trousers(sk, "dye_moss", 1)
    W.boots(sk, "wood", height=3, tone=1)
    W.shirt(sk, "dye_linen", 2, sleeve="rolled", neck="round")
    W.elbows(sk)
    W.suspenders(sk, "leather", 1)
    W.stains(sk, "body", "front", [(2, 6), (3, 6), (2, 7)], "dye_linen", 3, piece="flour")
    W.stains(sk, "body", "back", [(5, 3), (6, 3)], "dye_linen", 3, piece="flour")


@npc("ona", "slim", "whispering_fields", "villager", hat="npc/reed_hat")
def ona(sk):
    """60s wildflower pilgrim: long brown hair under a reed hat, hip-length linen pilgrim's smock tied with ochre,
    a moss shawl."""
    W.body(sk, "skin_c")
    W.face(sk, iris="green", eyes="closed", brows="flat", mouth="smile", age=2, hair="hair_brown")
    W.ears(sk)
    W.hair(sk, "long", "hair_brown", hat=False)
    W.hair_drape(sk, 4)
    W.skirt(sk, "dye_moss", 1, rows=10)
    W.boots(sk, "leather", height=2, tone=2)
    W.shirt(sk, "dye_linen", 2, sleeve="long", neck="round")
    hip_coat(sk, "dye_linen", 3, piece="smock", sleeves_to=8, open_front=False)
    W.shawl(sk, "dye_moss", 2, depth=4)
    W.belt(sk, "dye_ochre", row=8, h=2, tone=2)
    # a wildflower in the shawl
    sk.fset("jacket", "front", 1, 2, sk.cell("rare", 3, "flower", True))
    sk.fset("jacket", "front", 1, 3, sk.cell("dye_moss", 3, "flower", True))


@npc("brita", "slim", "whispering_fields", "villager", hat="npc/reed_hat_ribbon")
def brita(sk):
    """50s village head and baker: grey updo, moss hip coat, ochre shawl, linen skirt dusted with flour,
    a knotted counting cord at the belt."""
    W.body(sk, "skin_a")
    W.face(sk, iris="brown", eyes="narrow", brows="flat", mouth="smirk", age=2, hair="hair_grey", lashes=True)
    W.ears(sk)
    W.hair(sk, "updo", "hair_grey", hat=False)
    W.skirt(sk, "dye_linen", 2, rows=10)
    W.boots(sk, "wood", height=2, tone=1)
    W.shirt(sk, "dye_linen", 3, sleeve="long", neck="round")
    hip_coat(sk, "dye_moss", 1, piece="hipcoat", sleeves_to=8, cuff=("dye_moss", 0))
    W.shawl(sk, "dye_ochre", 2, depth=4)
    W.belt(sk, "leather", row=9, tone=1, buckle=("bronze", 2))
    W.knot_cord(sk, side="left", length=5, row=9)


# ============================================================================================== Rustwood
# rust, leather, cloth; thick leather fronts, rolled sleeves, gloves; goggles.


@npc("dorka", "slim", "rustwood", "trainer")
def dorka(sk):
    """60s logging-camp boss: short auburn crop going grey, rust shirt, leather vest, leather camp sash,
    heavy gloves and boots."""
    W.body(sk, "skin_b")
    W.face(sk, iris="hazel", eyes="narrow", brows="frown", mouth="frown", age=2, hair="hair_auburn")
    W.ears(sk)
    W.hair(sk, "short_f", "hair_auburn", base=1)
    W.trousers(sk, "dye_slate", 1)
    W.boots(sk, "ink", height=5, tone=3, cuff=("leather", 2))
    W.shirt(sk, "rust", 2, sleeve="rolled", neck="round")
    W.elbows(sk)
    W.vest(sk, "leather", 1, to_row=10, opening=(3, 4))
    trainer_sash(sk, "camp", shoulder="left")
    W.belt(sk, "leather", row=10, tone=0, buckle=("steel", 2))
    W.gloves(sk, "leather", 2, rows=4)


@npc("pippin", "wide", "rustwood", "villager", hat="npc/work_goggles")
def pippin(sk):
    """40s clockmaker living in the woods: tousled blond hair, brass work goggles pushed up, linen shirt rolled,
    a dark leather work front (no straps on the back) and a tool belt."""
    W.body(sk, "skin_a")
    W.face(sk, iris="blue", eyes="open", brows="flat", mouth="smirk", age=1, hair="hair_blond")
    W.ears(sk)
    W.hair(sk, "messy", "hair_blond")
    W.goggles(sk, strap=("leather", 1), rim=("bronze", 2), lens=("dye_slate", 3), row=2)
    W.trousers(sk, "rust", 1)
    W.boots(sk, "leather", height=4, tone=1)
    W.shirt(sk, "dye_linen", 2, sleeve="rolled", neck="v")
    W.elbows(sk)
    # leather work front: dark, chest to hip, tied at the sides (no back straps: not a merchant apron)
    c = sk.cell("leather", 1, "front")
    for y in range(2, 12):
        for x in range(1, 7):
            sk.fset("jacket", "front", x, y, c)
    for x in range(1, 7):
        sk.fset("jacket", "front", x, 2, sk.cell("leather", 2, "front", True))
    W.belt(sk, "leather", row=9, h=2, tone=2, buckle=("bronze", 3))
    # tools hanging from the belt: screwdriver, small hammer, wrench
    for x, ramp in ((0, "steel"), (6, "steel"), (7, "bronze")):
        sk.fset("jacket", "front", x, 11, sk.cell(ramp, 3, "tools", True))
        sk.lset("rpants" if x < 4 else "lpants", "front", 0 if x in (0, 7) else 1, 0, sk.cell(ramp, 2, "tools", True))
    W.gloves(sk, "leather", 2, rows=2, cuff=False)


# ============================================================================================== Glass Dunes
# linen, ochre, bronze; loose robes, waist cloths, head wraps, face cloths.


@npc("ibra", "slim", "glass_dunes", "villager", hat="npc/head_wrap")
def ibra(sk):
    """30s survey officer of the Glass Company: linen head wrap with an ochre band, loose linen tunic to the hip,
    indigo waist cloth, leather map satchel, dark ochre trousers."""
    W.body(sk, "skin_d")
    W.face(sk, iris="dark", eyes="open", brows="flat", mouth="line", hair="hair_dark", lashes=True, look=1, brow_lift=True)
    W.ears(sk)
    W.hair(sk, "tied", "hair_dark", hat=False)
    W.head_wrap(sk, "dye_linen", 2, tail=True, band=("dye_ochre", 2))
    W.trousers(sk, "dye_ochre", 1, knee=False)
    W.boots(sk, "leather", height=3, tone=2)
    W.shirt(sk, "dye_linen", 3, sleeve="long", neck="v")
    hip_coat(sk, "dye_linen", 2, piece="tunic", sleeves_to=9, open_front=False)
    W.belt(sk, "dye_indigo", row=7, h=2, tone=2)
    sk.fset("jacket", "front", 2, 9, sk.cell("dye_indigo", 2, "belt_tail", True))
    sk.fset("jacket", "front", 2, 10, sk.cell("dye_indigo", 1, "belt_tail", True))
    W.satchel(sk, ("leather", 2), shoulder="left", side="right", row=8)


@npc("tali", "wide", "glass_dunes", "villager")
def tali(sk):
    """Mid-teens desert guide, camel-driver family: indigo face cloth over nose and mouth, ochre tunic,
    linen waist cloth, leather boots."""
    W.body(sk, "skin_d")
    W.face(sk, iris="amber", eyes="open", brows="frown", mouth="flat", hair="hair_dark", brow_lift=True)
    W.ears(sk)
    W.hair(sk, "messy", "hair_dark")
    W.head_wrap(sk, "dye_indigo", 2, tail=False, face_cover=True)
    # the wrap only covers the face: clear its crown so the hair shows on top
    sk.cap("hat", "top", None)
    for f in ("front", "right", "left", "back"):
        for x in range(8):
            for y in range(0, 4):
                sk.fset("hat", f, x, y, None)
    W.hair(sk, "messy", "hair_dark")
    W.trousers(sk, "dye_linen", 2, knee=False)
    W.boots(sk, "leather", height=4, tone=1)
    W.shirt(sk, "dye_ochre", 2, sleeve="long", neck="round")
    hip_coat(sk, "dye_ochre", 3, piece="tunic", sleeves_to=-1, open_front=False)
    W.belt(sk, "dye_linen", row=8, h=2, tone=3)
    sk.fset("jacket", "front", 6, 10, sk.cell("dye_linen", 3, "belt_tail", True))
    sk.fset("jacket", "front", 6, 11, sk.cell("dye_linen", 2, "belt_tail", True))


@npc("selma", "slim", "glass_dunes", "villager", hat="npc/head_wrap_indigo")
def selma(sk):
    """40s branch head of the Glass Company: indigo head wrap with a gold band, linen coat to the hip with
    bronze buttons, wide gold belt, ochre skirt, gold earrings."""
    W.body(sk, "skin_d")
    W.face(sk, iris="dark", eyes="open", brows="arched", mouth="flat", lip=True, age=1, hair="hair_dark", lashes=True, lips=("cloth", 1), brow_lift=True)
    W.ears(sk)
    W.hair(sk, "tied", "hair_dark", hat=False)
    W.head_wrap(sk, "dye_indigo", 2, tail=True, band=("gold", 3))
    W.skirt(sk, "dye_ochre", 2, rows=10)
    W.boots(sk, "leather", height=2, tone=2)
    W.shirt(sk, "dye_linen", 3, sleeve="long", neck="round")
    hip_coat(sk, "dye_linen", 2, piece="coat", sleeves_to=8, cuff=("bronze", 2), open_front=False)
    for y in (2, 4, 6):
        sk.fset("jacket", "front", 4, y, sk.cell("bronze", 3, "btn", True))
    W.belt(sk, "gold", row=8, h=2, tone=3, buckle=("bronze", 2))
    W.earrings(sk, ("gold", 4))


# ============================================================================================== Hushed Tundra
# slate, indigo, grey fur; quilted coats, fur collars and cuffs; fur caps.


@npc("norman", "wide", "hushed_tundra", "trainer", hat="npc/fur_cap")
def norman(sk):
    """70s retired fan-bearer of the bell knights: white beard, quilted slate coat to the hip with fur collar and
    cuffs, crimson (dancer) sash."""
    W.body(sk, "skin_a")
    W.face(sk, iris="blue", eyes="narrow", brows="heavy", mouth="none", age=3, hair="hair_grey")
    W.ears(sk)
    W.hair(sk, "crop", "hair_grey", base=2, hat=False)
    W.beard(sk, "full", "hair_grey", base=3)
    W.trousers(sk, "dye_indigo", 1)
    W.boots(sk, "leather", height=4, tone=1, cuff=("hair_grey", 2))
    W.shirt(sk, "dye_indigo", 1, sleeve="long", neck="round")
    W.coat(sk, "dye_slate", 2, to_leg=1, piece="quilt", sleeve_rows=9, opening=False)
    for y in range(1, 12):
        for x in (3, 4):
            sk.fset("jacket", "front", x, y, sk.cell("dye_slate", 1, "quilt_edge"))
    W.quilt(sk, ("quilt",), step=3, style="rows")
    W.fur_trim(sk, "hair_grey", rows=(0, 1), sleeves_at=8)
    trainer_sash(sk, "dancer", shoulder="right")
    W.belt(sk, "leather", row=9, tone=1, buckle=("bronze", 3))


@npc("isu", "slim", "hushed_tundra", "guard", hat="npc/scout_helm_tundra")
def isu(sk):
    """20s scout of the bell knights (wears RESONA tundra light armour over this): brown hair, indigo quilted coat."""
    W.body(sk, "skin_b")
    W.face(sk, iris="brown", eyes="open", brows="flat", mouth="line", hair="hair_brown", lashes=True, nose="button")
    W.ears(sk)
    W.hair(sk, "ponytail", "hair_brown")
    W.trousers(sk, "dye_slate", 1)
    W.boots(sk, "leather", height=5, tone=1, cuff=("hair_grey", 2))
    W.shirt(sk, "dye_indigo", 2, sleeve="long", neck="round")
    W.coat(sk, "dye_indigo", 2, to_leg=1, piece="quilt", sleeve_rows=9, opening=False)
    W.quilt(sk, ("quilt",), step=3, style="rows")
    W.fur_trim(sk, "hair_grey", rows=(0, 0), sleeves_at=None)
    W.ponytail(sk, 3)
    W.belt(sk, "leather", row=9, tone=1, buckle=("steel", 3))
    W.gloves(sk, "leather", 2, rows=3)


# ============================================================================================== Ashen Mire
# ash, moss, leather; oiled coats, thigh boots; hoods.


@npc("mor", "wide", "ashen_mire", "villager", hat="npc/souwester")
def mor(sk):
    """50s ferryman: waxed ochre sou'wester with a long back brim (head model, critic2 #6: no longer the shared hood
    frame), moss neckerchief, oiled ash coat to the hip, thigh-high boots, a coil of rope on the shoulder."""
    W.body(sk, "skin_c")
    W.face(sk, iris="grey", eyes="narrow", brows="heavy", mouth="frown", age=2, hair="hair_dark")
    W.ears(sk)
    W.hair(sk, "crop", "hair_dark")
    W.beard(sk, "short", "hair_dark")
    W.trousers(sk, "ash", 2)
    W.boots(sk, "leather", height=9, tone=1, cuff=("leather", 2))
    W.shirt(sk, "dye_moss", 1, sleeve="long", neck="round")
    hip_coat(sk, "ash", 3, piece="oilcoat", sleeves_to=9, cuff=("ash", 2))
    W.scarf(sk, "dye_moss", 2, piece="neckerchief", tail=("left", 2))
    # rope coil over the right shoulder (diagonal 2 px, rope colour)
    W.sash(sk, "dye_ochre", 2, shoulder="right", piece="rope", w=2)
    W.belt(sk, "leather", row=9, tone=0)
    face_post(sk, ["........",
                   "........",
                   "HLLLLLLH",
                   "DKKLSKKD",
                   "SwILSIwS",
                   "SLDLDSLS",
                   "HSDDDDSH",
                   "HHMHHMHH"], face_keys("skin_c", "hair_dark", I=("dye_slate", 2)))


@npc("bori", "slim", "ashen_mire", "villager", hat="npc/herb_band")
def bori(sk):
    """40s herbalist from the reed village: ash hood with a twine band and sprigs of yarrow, mint and dry grass tucked
    at the temple (head model, critic2 #6), moss coat to the hip, herb bundles and pouches at the waist."""
    W.body(sk, "skin_a")
    W.face(sk, iris="green", eyes="open", brows="arched", mouth="grin", age=1, hair="hair_brown", lashes=True)
    W.ears(sk)
    W.hair(sk, "long", "hair_brown", hat=False)
    W.skirt(sk, "ash", 2, rows=10)
    W.boots(sk, "leather", height=4, tone=1)
    W.shirt(sk, "dye_linen", 1, sleeve="rolled", neck="round")
    hip_coat(sk, "dye_moss", 2, piece="coat", sleeves_to=4)
    W.hood(sk, "ash", 3, cowl=True, rim=False)
    # hair framing the face under the open hood
    for y in (2, 3, 5, 6):
        for x in (0, 7):
            sk.fset("head", "front", x, y, sk.cell("hair_brown", 2, "hair", True))
    W.belt(sk, "leather", row=8, tone=1)
    W.bundles(sk, [("dye_moss", 2), ("hair_blond", 2), ("xp", 1), ("dye_moss", 3)], row=9)
    W.pouch(sk, "leather", 2, side="left", row=9, w=2, h=2, face="back")


# ============================================================================================== Hollow Deep
# slate, ash, one cyan light; work clothes, knee pads; miner's caps.


@npc("gren", "wide", "hollow_deep", "villager", hat="npc/miner_helmet")
def gren(sk):
    """60s last miner of the edge camp: grey stubble beard, slate work coat, leather knee pads, soot."""
    W.body(sk, "skin_d")
    W.face(sk, iris="grey", eyes="narrow", brows="heavy", mouth="smile", age=3, hair="hair_grey", nose="broad")
    W.ears(sk)
    W.hair(sk, "crop", "hair_grey", hat=False)
    W.beard(sk, "short", "hair_grey")
    W.trousers(sk, "dye_slate", 1)
    W.boots(sk, "leather", height=4, tone=0)
    W.shirt(sk, "dye_slate", 2, sleeve="long", neck="round")
    W.elbows(sk)
    W.suspenders(sk, "leather", 1, x=(2, 5))
    W.knee_pads(sk, "leather", 2, rows=(5, 7))
    W.belt(sk, "leather", row=9, tone=1, buckle=("steel", 2))
    W.soot(sk, [("body", "front", [(1, 4), (6, 7), (2, 8)]), ("head", "front", [(1, 6), (6, 2)]),
                ("rleg", "front", [(2, 3)])])
    W.gloves(sk, "leather", 1, rows=3)


@npc("edel", "slim", "hollow_deep", "villager")
def edel(sk):
    """30s defector from the Silent Order: prematurely grey short hair, ash coat to the hip whose front edges show
    a faded violet lining (2 px), slate trousers."""
    W.body(sk, "skin_a")
    W.face(sk, iris="grey", eyes="narrow", brows="thin", mouth="small", mouth_x=-1, hair="hair_grey", lashes=True)
    W.ears(sk)
    W.hair(sk, "short_f", "hair_grey", base=2)
    W.trousers(sk, "dye_slate", 1)
    W.boots(sk, "ink", height=4, tone=3)
    W.shirt(sk, "dye_slate", 3, sleeve="long", neck="round")
    hip_coat(sk, "ash", 2, piece="coat", sleeves_to=9, cuff=("ash", 1))
    # faded violet lining at the turned-back front edges (2 px each side)
    for y in range(0, 7):
        sk.fset("jacket", "front", 2, y, sk.cell("vio", 1, "lining", True))
        sk.fset("jacket", "front", 5, y, sk.cell("vio", 1, "lining", True))
    W.belt(sk, "ash", row=9, tone=1)


@npc("magda", "slim", "hollow_deep", "villager", hat="npc/work_goggles")
def magda(sk):
    """50s expedition chief under contract to the Glass Company: dark hair gone grey at the temples in a tight updo
    (survey goggles pushed up on the head model), weathered face, an ochre canvas field coat to the hip with a
    leather map case on a cross strap, slate trousers, knee-high boots, a bronze compass buckle."""
    W.body(sk, "skin_b")
    W.face(sk, iris="grey", eyes="narrow", brows="flat", mouth="line", age=2, hair="hair_dark", lashes=True, nose="long")
    W.ears(sk)
    W.hair(sk, "updo", "hair_grey", base=1, hat=False)
    W.trousers(sk, "dye_slate", 1)
    W.boots(sk, "leather", height=6, tone=1, cuff=("leather", 2))
    W.shirt(sk, "dye_linen", 2, sleeve="long", neck="round")
    hip_coat(sk, "dye_ochre", 1, piece="coat", sleeves_to=9, cuff=("dye_ochre", 0))
    W.collar(sk, "dye_ochre", 2, style="stand")
    W.satchel(sk, ("leather", 2), shoulder="right", side="left", row=8, flap=("leather", 3))
    W.belt(sk, "leather", row=9, tone=1, buckle=("bronze", 3))
    W.pouch(sk, "leather", 2, side="right", row=10, w=2, h=2)
    W.soot(sk, [("rleg", "front", [(1, 8), (2, 9)]), ("lleg", "front", [(2, 7)])])


@npc("niko", "wide", "hollow_deep", "villager", hat="npc/miner_helmet")
def niko(sk):
    """20s rope-runner of the hanging village, Kit's younger brother: messy brown hair under the miner's cap, a young
    unlined face with a soot smudge, slate shirt with rolled sleeves, a leather climbing harness (braces + a belt with
    rings), a rope coil over the left shoulder, padded knees and leather gloves."""
    W.body(sk, "skin_c")
    W.face(sk, iris="brown", eyes="open", brows="flat", mouth="smirk", hair="hair_brown", nose="button", look=1)
    W.ears(sk)
    W.hair(sk, "messy", "hair_brown", hat=False)
    W.trousers(sk, "dye_slate", 2)
    W.boots(sk, "leather", height=4, tone=0)
    W.shirt(sk, "dye_slate", 1, sleeve="rolled", neck="v")
    W.suspenders(sk, "leather", 2, x=(1, 6))
    W.sash(sk, "dye_ochre", 2, shoulder="left", piece="rope", w=2)
    W.belt(sk, "leather", row=9, h=1, tone=1, buckle=("steel", 3))
    W.knee_pads(sk, "leather", 1, rows=(5, 7))
    W.gloves(sk, "leather", 2, rows=2)
    W.soot(sk, [("head", "front", [(6, 6)]), ("body", "front", [(2, 5), (5, 10)]), ("lleg", "front", [(1, 2)])])


# ============================================================================================== Fallen Belfry
# bronze, gold, ink; bell knights in RESONA armour; smugglers in low hoods.


@npc("seel", "slim", "fallen_belfry", "guard")
def seel(sk):
    """40s bell knight (wears RESONA belfry heavy armour over this): dark hair tied back, bronze belt."""
    W.body(sk, "skin_c")
    W.face(sk, iris="dark", eyes="narrow", brows="flat", mouth="line", age=1, hair="hair_dark", lashes=True)
    W.ears(sk)
    W.hair(sk, "tied", "hair_dark")
    W.trousers(sk, "ink", 3)
    W.boots(sk, "ink", height=4, tone=2)
    W.shirt(sk, "cloth", 1, sleeve="long", neck="round")
    W.gambeson(sk, "cloth", 1, skirt=1)
    W.belt(sk, "bronze", row=9, h=1, tone=2, buckle=("gold", 4))


@npc("lupo", "wide", "fallen_belfry", "villager", hat="npc/peaked_hood")
def lupo(sk):
    """40s shard smuggler, once a broker of the Glass Company: a sly trader, not a villain (critic1: the dark hood and
    purple shard read as an enemy). A brown leather hood with a low rolled brow and a peak folding back into a short
    tail (head model, critic2 #6: mor and lupo wore near-identical green hood frames), auburn stubble, a weathered
    ochre travelling coat to the hip, criss-crossing leather straps and pouches, a locked strongbox in hand (content
    equipment)."""
    W.body(sk, "skin_b")
    W.face(sk, iris="hazel", eyes="narrow", brows="flat", mouth="smirk", age=1, hair="hair_auburn", look=-1)
    W.ears(sk)
    W.hair(sk, "crop", "hair_auburn", hat=False)
    W.beard(sk, "stubble")
    W.trousers(sk, "leather", 1)
    W.boots(sk, "leather", height=5, tone=0, cuff=("leather", 2))
    W.shirt(sk, "dye_linen", 2, sleeve="long", neck="v")
    hip_coat(sk, "dye_ochre", 1, piece="coat", sleeves_to=9, cuff=("leather", 2))
    W.hood(sk, "leather", 1, cowl=True, rim=False, inner=("dye_ochre", 1))
    W.sash(sk, "leather", 2, shoulder="left", piece="strap_a", w=2)
    W.belt(sk, "leather", row=9, tone=2, buckle=("bronze", 3))
    W.pouch(sk, "leather", 2, side="right", row=10, w=2, h=2)
    W.pouch(sk, "leather", 1, side="left", row=10, w=2, h=2, face="back")
    # lit brow line and cheekbones: the peaked hood's shadow must not swallow the face (critic2 #6/#8)
    face_post(sk, ["........",
                   "........",
                   "HLLLLLLH",
                   "DKKLSKKD",
                   "SwILSIwS",
                   "SLDLDSLS",
                   "DSSDDSSD",
                   "DDDDDDDD"], face_keys("skin_b", "hair_auburn", iris=("hair_brown", 1)))


@npc("hagen", "wide", "fallen_belfry", "villager")
def hagen(sk):
    """70s quartermaster of the bell knights: receding white hair, a white walrus moustache, ruddy weathered face, a
    faded crimson knight's gambeson under a leather work vest, a bandaged right knee, bronze-buckled belt with a ration
    tally cord, worn boots."""
    W.body(sk, "skin_a")
    W.face(sk, iris="blue", eyes="narrow", brows="heavy", mouth="none", age=3, hair="hair_grey", nose="broad")
    W.ears(sk)
    W.hair(sk, "receding", "hair_grey", base=2, hat=False)
    W.beard(sk, "walrus", "hair_grey", base=3)
    W.trousers(sk, "ink", 4)
    W.boots(sk, "leather", height=4, tone=1)
    W.shirt(sk, "cloth", 1, sleeve="long", neck="round")
    W.gambeson(sk, "cloth", 2, skirt=1)
    W.vest(sk, "leather", 1, to_row=10, opening=(3, 4))
    W.belt(sk, "leather", row=9, tone=0, buckle=("bronze", 3))
    W.knot_cord(sk, side="left", ramp=("dye_linen", 2), length=4, row=10)
    W.bandage(sk, "r", rows=(5, 7))


@npc("kaya", "slim", "fallen_belfry", "villager")
def kaya(sk):
    """30s duelling instructor of the bell knights: black hair tied back short, a pale scar through the left brow, a
    deep indigo gambeson with bronze shoulder pieces, leather bracers on both forearms, a bronze belt, tall boots."""
    W.body(sk, "skin_d")
    W.face(sk, iris="dark", eyes="narrow", brows="flat", mouth="line", age=1, hair="hair_dark", lashes=True, brow_lift=True,
           scar=[(5, 2), (5, 3)])
    W.ears(sk)
    W.hair(sk, "tied", "hair_dark")
    W.trousers(sk, "ink", 3)
    W.boots(sk, "leather", height=6, tone=0, cuff=("bronze", 2))
    W.shirt(sk, "dye_indigo", 1, sleeve="long", neck="round")
    W.gambeson(sk, "dye_indigo", 2, skirt=1)
    W.pauldron(sk, "r", "bronze", 2, trim=("gold", 3))
    W.pauldron(sk, "l", "bronze", 2, trim=("gold", 3))
    W.bracer(sk, "r", "leather", 1, rows=(7, 9))
    W.bracer(sk, "l", "leather", 1, rows=(7, 9))
    W.belt(sk, "bronze", row=9, h=1, tone=2, buckle=("gold", 4))


# ============================================================================================== props


@npc("training_dummy", "wide", "training", "prop")
def training_dummy(sk):
    """Training dummy (combat/dummy/TrainingDummies): burlap sack head with a stitched face under a straw hat,
    straw-stuffed body in a patched moss vest tied with rope, a target and a small bell painted on the chest
    (outer layer), wooden post legs. Player-facing (tutorial training yard), so it carries the bell motif."""
    sk.skin_ramp = "dye_ochre"
    burlap = lambda t: sk.cell("dye_linen", t, "burlap")
    # burlap: lit top rows, a fine twill (every fourth texel on a diagonal one step lighter), the sack gathered
    # (one step darker) above the neck rope, a dark stitched seam down the back
    for f in ("front", "right", "left", "back"):
        for x in range(8):
            for y in range(7):
                t = 2 if y == 0 else 1
                if 1 <= y <= 5 and (x + y) % 4 == 0:
                    t += 1
                if y == 6:
                    t = 0 if x % 2 == 0 else 1
                if f == "back" and x == 4 and 1 <= y <= 5:
                    t = 0 if y % 2 else 1
                sk.fset("head", f, x, y, sk.cell("dye_linen", t, "burlap", True))
    sk.cap("head", "top", burlap(1))
    sk.cap("head", "bottom", burlap(0))
    # the sack is tied off at the neck with rope; tuft of straw out of the top seam
    for f in ("front", "right", "left", "back"):
        for x in range(8):
            sk.fset("head", f, x, 7, sk.cell("leather", 1, "rope", True))
    for x in (2, 3, 5):
        sk.fset("hat", "top", x, 3, sk.cell("hair_blond", 3, "straw", True))
        sk.fset("hat", "top", x + 1, 4, sk.cell("hair_blond", 2, "straw", True))
    # stitched face: cross-stitch eyes and a sewn mouth, so the sack reads as a made thing, not a blank head
    for ex in (1, 5):
        for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            sk.fset("head", "front", ex + dx, 3 + dy, sk.cell("leather", 0, "stitch", True))
        sk.fset("head", "front", ex, 3, sk.cell("dye_linen", 3, "stitch", True))
        sk.fset("head", "front", ex + 1, 4, sk.cell("dye_linen", 3, "stitch", True))
    for x in range(2, 6):
        sk.fset("head", "front", x, 6, sk.cell("leather", 0 if x % 2 == 0 else 1, "stitch", True))
    # cheek patch, sewn on with light thread
    for x in (6, 7):
        for y in (5, 6):
            sk.fset("head", "front", x, y, sk.cell("dye_ochre", 1, "patch", True))
    # straw hat on the outer layer: dark woven brim band over a leather hatband
    for f in ("front", "right", "left", "back"):
        for x in range(8):
            sk.fset("hat", f, x, 0, sk.cell("hair_blond", 2, "hat", True))
            sk.fset("hat", f, x, 1, sk.cell("hair_blond", 1 if x % 2 else 2, "hat", True))
            sk.fset("hat", f, x, 2, sk.cell("leather", 1, "hatband", True))
    sk.cap("hat", "top", sk.cell("hair_blond", 2, "hat", True))
    # body: straw sack, rope bands
    # straw: vertical stalks (lit, base, shade every three columns), the bundle shifts by one column below each rope
    for part in ("body", "rarm", "larm"):
        for f in ("front", "right", "left", "back"):
            for x in range(sk.s[part].fw(f)):
                for y in range(12):
                    k = (x + (1 if y > 3 else 0) + (1 if y > 9 else 0)) % 3
                    t = (3, 2, 1)[k] if y > 0 else 3
                    sk.fset(part, f, x, y, sk.cell("hair_blond", t, "straw", True))
        sk.cap(part, "top", sk.cell("hair_blond", 2, "straw", True))
        sk.cap(part, "bottom", sk.cell("hair_blond", 1, "straw", True))
    for part, rows in (("body", (3, 10)), ("rarm", (2, 9)), ("larm", (2, 9))):
        for y in rows:
            for f in ("front", "right", "left", "back"):
                for x in range(sk.s[part].fw(f)):
                    sk.fset(part, f, x, y, sk.cell("leather", 1, "rope", True))
    # target rings on the chest (jacket layer, front and back)
    target = ["..oooo..", ".owwwwo.", "owrrrrwo", "owrkkrwo", "owrkkrwo", "owrrrrwo", ".owwwwo.", "..oooo.."]
    keys = {"o": ("hp", 1, "target", True), "w": ("dye_linen", 3, "target", True), "r": ("hp", 2, "target", True),
            "k": ("hp", 1, "target", True)}
    # patched moss vest over the straw: sides and back in cloth, front edges framing the target
    for f in ("right", "left", "back"):
        for x in range(sk.s["jacket"].fw(f)):
            for y in range(9):
                t = 1 + (1 if (x + y) % 5 == 0 else 0)
                sk.fset("jacket", f, x, y, sk.cell("dye_moss", t, "vest", True))
    for x in (0, 7):
        for y in range(9):
            sk.fset("jacket", "front", x, y, sk.cell("dye_moss", 1, "vest", True))
    # back patch in ochre cloth with stitch corners
    for x in (2, 3, 4):
        for y in (4, 5, 6):
            sk.fset("jacket", "back", x, y, sk.cell("dye_ochre", 1, "patch", True))
    # cloth sleeves on the upper arms, straw hands below
    for part in ("rsleeve", "lsleeve"):
        for f in ("front", "right", "left", "back"):
            for x in range(sk.s[part].fw(f)):
                for y in range(5):
                    sk.fset(part, f, x, y, sk.cell("dye_moss", 1, "vest", True))
        sk.grid("jacket", "front", target, keys, y0=1)
    # a small painted bell under the target, on the rope belt: the Resona motif
    bell = [".gg.", "gggg", "gggg", ".kk."]
    bkeys = {"g": ("gold", 3, "bell", True), "k": ("gold", 1, "bell", True)}
    sk.grid("jacket", "front", bell, bkeys, x0=2, y0=9)
    # legs: a wooden post (both legs) set in an iron-banded foot
    for leg in ("rleg", "lleg"):
        for f in ("front", "right", "left", "back"):
            for x in range(4):
                for y in range(12):
                    # vertical grain: lit centre line, darker edges, one knot on the outer side
                    t = 2 + (1 if x == 1 else 0) - (1 if x == 3 else 0)
                    if leg == "rleg" and f == "right" and (x, y) == (2, 6):
                        t = 0
                    sk.fset(leg, f, x, y, sk.cell("wood", t, "post", True))
        sk.cap(leg, "top", sk.cell("wood", 1, "post", True))
        sk.cap(leg, "bottom", sk.cell("wood", 0, "post", True))
        sk.rows(leg, 10, 11, sk.cell("steel", 1, "band", True))
        sk.rows(leg, 10, 10, sk.cell("steel", 2, "band", True))


# ============================================================================================== other modules
# wandering merchants and caravan masters of the adventure module (tools/pack/art/adventure_skins.py)

import adventure_skins  # noqa: E402

adventure_skins.register(npc, W, merchant_apron, hip_coat)

# merchants, smiths, keepers and trainers of the regional towns (tools/pack/art/town_skins.py)
import town_skins  # noqa: E402

town_skins.register(npc, W, merchant_apron, trainer_sash, facility_coat, hip_coat)


# ============================================================================================== writer


def paint(ident, pal):
    d = NPCS[ident]
    sk = Skin(ident, d["model"] == "slim", pal)
    d["fn"](sk)
    sk.shade()
    return sk


def check(sk):
    errs = []
    holes = sk.holes()
    if holes:
        errs.append(f"{sk.id}: {len(holes)} unpainted body-layer texels, e.g. {holes[:4]}")
    return errs


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("ids", nargs="*")
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args(argv)
    pal = Palette(ROOT / "resourcepack" / "palette.yml")
    ids = args.ids or list(NPCS)
    errs = []
    imgs = {}
    for ident in ids:
        sk = paint(ident, pal)
        errs += check(sk)
        imgs[ident] = sk.image()
    for e in errs:
        print("error:", e)
    if errs:
        return 1
    if args.check:
        print(f"OK (check): {len(imgs)} skins")
        return 0
    OUT.mkdir(parents=True, exist_ok=True)
    for ident, img in imgs.items():
        img.save(OUT / f"{ident}.png", optimize=True)
    decl = {"skins": {}}
    for ident, d in NPCS.items():
        e = {"model": d["model"], "region": d["region"], "kind": d["kind"], "src": f"entity/npc/{ident}.png"}
        if d["hat"]:
            e["hat"] = d["hat"]
        decl["skins"][ident] = e
    header = ("# NPC skins (docs/modules/npc_presentation.md §3.7). Written by tools/pack/art/npc_skins.py; edit the\n"
              "# drawings there, not this file. Built by tools/pack/rpack/skins.py into\n"
              "# assets/resona/textures/entity/npc/<id>.png (64x64, player format). hat = head item model the NPC wears.\n")
    DECL.write_text(header + yaml.safe_dump(decl, sort_keys=False, allow_unicode=True), encoding="utf-8")
    print(f"wrote {len(imgs)} skins -> {OUT.relative_to(ROOT)}, {DECL.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
