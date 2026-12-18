"""Mob bodies batch 3: humanoid shells (S), 3D heads, accessory parts (P) and new hand models of the Ashen Mire and the
Hollow Deep (docs/modules/mob_bodies.md §5.5-5.6). Imported by mob_bodies_3.py (run that).

Shells: mob_bodies_common.Shell, 64x32 vanilla armor UV (chest = body + arms, feet = lower legs, legs = waist + legs).
A mob shell paints the hands and soles too: the vanilla body must not show anywhere.
Heads: the NPC hat convention of batch 1 (Body kind="head", display.head scale 1.6, one unit = one skin texel, the head
spans 4..12, face = north, +X = the wearer's right).
Parts (P, on visible vanilla bodies) are drawn in vanilla model pixels (1 unit = 1 mob texel) so that part scale 1
matches the base's texel density at any content scale; model centre (8, 8, 8) = the part's ``at`` point.
"""
from __future__ import annotations

import mob_bodies_common as mb
from mob_bodies_common import Body, Shell, flat, over, pts, shade

SIDES4 = ("north", "south", "east", "west")
FACES4 = ("right", "front", "left", "back")


def pal():
    return mb.palette()


def paint_part(s, layer, part, fn, faces=("top", "bottom") + FACES4):
    """fn(face, x, y, w, h) on every face of a part."""
    for f in faces:
        s.face(layer, part, f, lambda x, y, w, h, f=f: fn(f, x, y, w, h))


# ============================================================================================ Ashen Mire: bogkeepers
ASH = {"lit": "ash.3", "base": "ash.2", "dark": "ash.1", "wet": "ash.0", "mud": "leather.0", "root": "wood.1",
       "root_lit": "wood.2", "bandage": "ash.4"}


def rag(face, x, y, w, h, c=ASH):
    """Wet ash rags: overlapping strips running down (2-texel columns, every other one a step darker), the lower
    third soaked dark, a lit top row."""
    if face == "top":
        return c["lit"]
    if face == "bottom":
        return c["wet"]
    if y == 0:
        return c["lit"]
    if y >= h - 3:
        return c["wet"] if (x + y) % 3 else c["dark"]                     # soaked hem
    return c["base"] if (x // 2) % 2 == 0 else c["dark"]


def bogkeeper_shell(ident="ash_bogkeeper", hunter=False):
    s = Shell(ident, ("Mire hunter (Ashen Mire, drowned): the bogkeepers' wet ash rags under a leather harness, a heron\n"
                      "feather cloak (wings layer), mangrove root wound round the waist, mud-wrapped hands and feet."
                      if hunter else
                      "Ash bogkeeper (Ashen Mire, drowned): wet ash rags in overlapping strips, a mangrove root wound round\n"
                      "the waist, an ember crack glowing in the gap of the rags over the chest, mud-wrapped hands and feet."))
    c = ASH

    def body(face, x, y, w, h):
        if face in ("front", "back", "left", "right") and y in (7, 8):
            k = (x + (0 if y == 7 else 2)) % 4
            return c["root_lit"] if k == 0 else (c["root"] if k in (1, 2) else c["mud"])   # twisted mangrove root
        if face == "front":
            if not hunter and 3 <= x <= 4 and 1 <= y <= 6:                # gap in the rags over the chest
                return "fire.1" if (x == 3 and y in (2, 3)) or (x == 4 and y in (4, 5)) else "ink.0"
            if hunter and (x + 2 == y or x + 1 == y) and y <= 9:          # harness strap across the chest
                return "leather.1" if x + 2 == y else "leather.0"
            if hunter and (x, y) == (5, 4):
                return "steel.2"                                          # strap buckle
        if face == "back" and hunter and (w - 1 - x + 2 == y or w - 1 - x + 1 == y) and y <= 9:
            return "leather.1" if w - 1 - x + 2 == y else "leather.0"
        if y >= 10:
            return c["wet"] if x % 2 else c["dark"]                       # tattered hem: alternating strip ends
        return rag(face, x, y, w, h)
    paint_part(s, "humanoid", "body", body)

    def arm(face, x, y, w, h):
        if face == "bottom":
            return c["mud"]
        if y >= 9:
            return c["lit"] if (y + x) % 3 == 0 else ("ash.2" if (y + x) % 3 == 1 else c["mud"])   # mud-caked wrappings
        if y == 8:
            return c["wet"]
        return rag(face, x, y, w, h)
    paint_part(s, "humanoid", "arm", arm)

    def boot(face, x, y, w, h):
        if face == "bottom":
            return c["mud"]
        if face == "top":
            return None
        if y < 7:
            return None
        if y >= 10:
            return c["mud"] if (x + y) % 2 else "leather.1"
        return c["lit"] if (y + x) % 3 == 0 else ("ash.2" if (y + x) % 3 == 1 else c["mud"])
    paint_part(s, "humanoid", "leg", boot)

    def trouser(face, x, y, w, h):
        if face == "bottom":
            return c["mud"]
        if y >= 7:
            return "leather.1" if (x + y) % 4 == 0 else c["wet"]          # soaked from the bog up to the knee
        return rag(face, x, y, w, h)
    paint_part(s, "humanoid_leggings", "leg", trouser)
    for face in FACES4:
        s.face("humanoid_leggings", "body", face, lambda x, y, w, h: (c["dark"] if y >= 9 else None))
    if hunter:
        # heron feather cloak: rows of grey-black feathers, every row's tips a light grey step, darker at the hem
        def cloak(x, y, w, h):
            row = y // 4
            if x in (0, w - 1):
                return "ash.0"
            if y % 4 == 3:
                return "ash.3" if (x + row) % 3 else "ash.4"            # pale feather tips closing each row
            return "ash.1" if (x + row) % 2 == 0 else "ash.2"            # overlapping grey-black feathers
        s.wings(cloak, front=lambda x, y, w, h: "ash.0" if y % 3 else "ash.1")
    return s


def bogkeeper_helm():
    """A verdigris bell fragment worn as a helmet - a cracked bell crown with one jagged piece broken off the left
    side - over a wet-rag-wrapped face with ember glints in the eye gaps and a lotus leaf stuck to the lips."""
    b = Body("bogkeeper_helm", pal(), "bogkeeper helm: verdigris bell fragment worn as a helmet, rag-wrapped face, lotus leaf on the lips",
             kind="head")
    b.pose("main")

    def face_p(f, x, y, w, h):
        if f == "north":
            if y == 3 and x in (1, 2, 5, 6):
                return "fire.1" if x in (2, 5) else "ink.0"               # eye gaps with ember glints
            if y in (5, 6) and 2 <= x <= 5:
                return "dye_moss.2" if y == 5 else ("dye_moss.1" if x in (2, 5) else "xp.1")   # lotus leaf on the lips
        return rag({"north": "front", "south": "back", "east": "left", "west": "right", "up": "top", "down": "bottom"}[f],
                   x, y, w, h)
    b.box((3.75, 3.75, 3.75), (12.25, 12.25, 12.25), face_p, name="face")

    def bell(f, x, y, w, h):
        if f == "up":
            return "cyan.2" if (x + y) % 4 else "set.1"
        if f == "down":
            return "cyan.0"
        if y == 0:
            return "cyan.2"
        if (x * 2 + y) % 11 == 0:
            return "rust.1"                                               # rust blooms through the verdigris
        return "cyan.1" if y < h - 1 else "cyan.0"
    # bell: flared lip ring, waist, shoulder, crown; the left side (-x) is broken off below the shoulder
    b.box((5, 9, 2.75), (13.25, 10.5, 13.25), bell, name="lip_r")          # lip, missing on the left
    b.box((2.75, 9, 7.5), (5, 10.5, 13.25), bell, name="lip_back_l")
    b.box((3.5, 10.5, 3.5), (12.5, 13, 12.5), bell, name="waist")
    b.box((4.5, 13, 4.5), (11.5, 14.5, 11.5), bell, name="shoulder")
    b.box((6.5, 14.5, 6.5), (9.5, 15.5, 9.5), bell, name="crown")
    # jagged break: two teeth hanging on the broken edge
    b.box((5, 8, 2.75), (5.75, 9, 3.5), flat("cyan.1"), name="shard0")
    b.box((2.75, 8.25, 7.5), (3.5, 9, 8.25), flat("cyan.1"), name="shard1")
    return b


def mire_hunter_head():
    """A mask of woven mangrove roots over the face (two dark eye slits, a gold ring in the right ear - the elite's one
    gold point), heron feathers fanned behind the head like a crest."""
    b = Body("mire_hunter_head", pal(), "mire hunter head: woven mangrove-root mask, eye slits, gold earring, heron feather crest",
             kind="head")
    b.pose("main")

    def root_mask(f, x, y, w, h):
        if f == "north":
            if y == 3 and x in (1, 2, 5, 6):
                return "ink.0"                                            # eye slits
            if (x + y) % 3 == 0 or (x - y) % 4 == 0:
                return "wood.2"                                           # woven roots
            return "wood.1" if y % 2 else "leather.1"
        if f == "up":
            return "ash.2"
        if f == "down":
            return "ash.0"
        return "ash.2" if y < 6 else "ash.1"                              # wet ash hood
    b.box((3.75, 3.75, 3.75), (12.25, 12.25, 12.25), root_mask, name="mask")
    # root strands looping over the forehead
    b.box((3.5, 11, 3.5), (12.5, 12.5, 4.5), over(flat("wood.1"), {"north": lambda x, y, w, h: "wood.2" if x % 3 == 0 else None}),
          name="brow_root")
    # heron feathers fanned behind the head
    for i, (x, top) in enumerate(((5, 16), (7.25, 18), (9.5, 16))):
        b.box((x, 9, 12), (x + 1.5, top, 12.5), over(flat("ash.1"), {s: (lambda X, Y, W, H: "ash.4" if Y <= 1 else None) for s in SIDES4}),
              rot=("x", 22.5, (x + 0.75, 9, 12.25)), name=f"feather{i}", key=f"feather{top}")
    # gold earring on the right ear (+x = the wearer's right)
    b.box((12.25, 5.5, 7.5), (12.75, 7, 8.5), flat("gold.4"), name="earring")
    return b


# ============================================================================================ ash_bellringer
def bellringer_shell():
    s = Shell("ash_bellringer", "Ash bellringer (Ashen Mire, zombie): a soot-black bell-ringer's robe charred along the sleeve\n"
              "ends (ember cracks in the cuffs), a thick bell rope knotted round the waist, the robe hanging to the boots.")
    robe = {"lit": "ash.1", "base": "ink.3", "dark": "ink.2"}

    def robe_p(face, x, y, w, h):
        if face == "top":
            return robe["lit"]
        if face == "bottom":
            return robe["dark"]
        if y == 0:
            return robe["lit"]
        return robe["base"] if (x + 1) % 4 else robe["dark"]             # long pleats

    def body(face, x, y, w, h):
        if face in FACES4 and y in (7, 8):
            return "parch.2" if (x + y) % 3 else "parch.1"                # twisted bell rope
        if face == "front" and y in (9, 10, 11) and x in (5, 6):
            return "parch.2" if (y + x) % 2 else "parch.1"                # the rope's knotted end hanging down
        return robe_p(face, x, y, w, h)
    paint_part(s, "humanoid", "body", body)

    def sleeve(face, x, y, w, h):
        if face == "bottom":
            return "ink.1"
        if y >= 10:
            return "ash.0"                                                # sooted hands
        if y in (8, 9):
            return "fire.1" if (x + y) % 3 == 0 else ("fire.0" if (x + y) % 3 == 1 else "ink.1")   # charred cuff
        return robe_p(face, x, y, w, h)
    paint_part(s, "humanoid", "arm", sleeve)
    paint_part(s, "humanoid", "leg", lambda face, x, y, w, h: None if face == "top" or y < 9 else ("ink.1" if y > 9 else "ash.1"))
    paint_part(s, "humanoid_leggings", "leg", lambda face, x, y, w, h: "ink.1" if face == "bottom" else robe_p(face, x, y, w, h))
    for face in FACES4:
        s.face("humanoid_leggings", "body", face, lambda x, y, w, h: (robe["base"] if y >= 9 else None))
    return s


def soot_bell_hood():
    """Bell-shaped soot hood: the bell's lip falls to the shoulders, the bell narrows up over the head to a crown with a
    rope loop; one ember-lit eye slit across the front (the accent, light 15)."""
    b = Body("soot_bell_hood", pal(), "soot bell hood: bell-shaped charred hood down to the shoulders, ember eye slit, rope loop",
             kind="head")
    b.pose("main")

    def cloth(f, x, y, w, h):
        if f == "up":
            return "ash.1"
        if f == "down":
            return "ink.1"
        if y == 0:
            return "ash.1"
        return "ink.3" if (x // 2) % 2 == 0 else "ink.2"
    b.box((2.5, 2, 2.5), (13.5, 4.5, 13.5), cloth, name="lip")             # lip on the shoulders
    b.box((3.5, 4.5, 3.5), (12.5, 12.5, 12.5), over(cloth, {"north": lambda x, y, w, h: "ink.0" if y == 3 and 1 <= x <= w - 2 else None}),
          name="waist")
    b.box((4.5, 12.5, 4.5), (11.5, 14, 11.5), cloth, name="shoulder")
    b.box((6, 14, 6), (10, 15.5, 10), cloth, name="crown")
    b.box((7.5, 15.5, 7), (8.5, 17.5, 9), over(flat("parch.2"), {"up": lambda x, y, w, h: "parch.3"}), name="loop")
    # ember eye slit: a glowing plate just inside the slit row
    b.box((4.5, 8.25, 3.45), (11.5, 9.25, 3.45), lambda f, x, y, w, h: "fire.1" if x % 3 else "fire.2", faces=("north",),
          name="slit", glow=15)
    return b


# ============================================================================================ Hollow Deep: miners
WORK = {"lit": "leather.2", "base": "leather.1", "dark": "leather.0", "dust": "dye_slate.2", "dust2": "dye_slate.1"}


def workwear(face, x, y, w, h, c=WORK):
    """Miner's canvas, dusted grey with deepslate from the knees / waist down (regular speckle), a lit top row."""
    if face == "top":
        return c["lit"]
    if face == "bottom":
        return c["dark"]
    if y == 0:
        return c["lit"]
    if y >= h - 3 and (x + y) % 2 == 0:
        return c["dust"] if y == h - 3 else c["dust2"]                  # deepslate dust gathered at the hem
    return c["base"]


def miner_shell(ident="entranced_miner", foreman=False):
    s = Shell(ident, ("Lost foreman (Hollow Deep, zombie): the miners' dusted work jacket with brass epaulettes and a brass\n"
                      "whistle on a cord at the neck; leather knee pads, heavy boots. Not entranced: no amethyst."
                      if foreman else
                      "Entranced miner (Hollow Deep, zombie): deepslate-dusted canvas work jacket and trousers, leather knee\n"
                      "pads, tool belt; amethyst breaking through the jacket at the right shoulder (the crystals themselves\n"
                      "are a part, miner_crystals)."))

    def body(face, x, y, w, h):
        if face in FACES4 and y == 8:
            return "ink.3" if face != "front" or x not in (3, 4) else "steel.2"   # belt + buckle
        if face == "front":
            if x in (3, 4) and y < 8:
                return "leather.0" if x == 3 else WORK["base"]            # placket
            if foreman and (x, y) in ((5, 1), (5, 2), (6, 3)):
                return "bronze.3" if y == 3 else "parch.3"                # whistle on its cord
            if not foreman and (x, y) in ((0, 0), (1, 0), (0, 1)):
                return "vio.3" if (x, y) == (0, 0) else "vio.2"           # amethyst breaking through at the shoulder
        return workwear(face, x, y, w, h)
    paint_part(s, "humanoid", "body", body)

    def sleeve(face, x, y, w, h):
        if face == "bottom":
            return "leather.0"
        if y >= 9:
            return "leather.3" if y == 9 else "leather.2"                 # work gloves
        if foreman and (face == "top" or y <= 1):
            return "bronze.3" if face == "top" or y == 0 else "bronze.2"  # brass epaulettes
        return workwear(face, x, y, w, h)
    paint_part(s, "humanoid", "arm", sleeve)

    def boot(face, x, y, w, h):
        if face == "top":
            return None
        if face == "bottom":
            return "ink.2"
        if y < 8:
            return None
        return "ink.3" if y == 8 else ("ink.2" if y < 11 else "ink.1")
    paint_part(s, "humanoid", "leg", boot)

    def trouser(face, x, y, w, h):
        if face == "bottom":
            return "ink.2"
        if face == "front" and 4 <= y <= 6:
            return "leather.0" if y != 5 else "steel.1"                   # knee pad + rivet row
        return workwear(face, x, y, w, h, dict(WORK, base="dye_slate.1", lit="dye_slate.2", dark="dye_slate.0",
                                                     dust="dye_slate.2", dust2="dye_slate.0"))
    paint_part(s, "humanoid_leggings", "leg", trouser)
    for face in FACES4:
        s.face("humanoid_leggings", "body", face, lambda x, y, w, h: ("dye_slate.1" if y >= 9 else None))
    return s


def miner_helm(ident="miner_lamp_helm", foreman=False):
    """Miner's hard hat with a short brim and a lamp on the front. Entranced: the lamp glass is overgrown with amethyst
    and glows violet; the face under it slack, violet eyes. Foreman: a brass band round the hat, the lamp still burns
    cyan (the only light in the Deep that has not turned), a grey stubbled face."""
    b = Body(ident, pal(), ("lost foreman helm: hard hat with a brass band, lamp still burning cyan, stubbled face" if foreman
                            else "entranced miner helm: hard hat, lamp glass overgrown with amethyst glowing violet, slack face"),
             kind="head")
    b.pose("main")
    skin = ["dye_slate.1", "dye_slate.2", "physical.0"] if not foreman else ["skin_c.1", "skin_c.2", "skin_c.3"]

    def face_p(f, x, y, w, h):
        if f == "north":
            if y == 4 and x in (1, 2, 5, 6):
                return ("vio.3" if x in (2, 5) else "ink.1") if not foreman else ("ink.1" if x in (2, 5) else "skin_c.1")
            if y == 6 and 2 <= x <= 5:
                return "ink.2"                                            # slack mouth
            if foreman and y >= 6:
                return "hair_grey.1" if (x + y) % 2 else "hair_grey.2"    # stubble
            return skin[1]
        if f == "up":
            return skin[2]
        if f == "down":
            return skin[0]
        return skin[1] if y < h - 1 else skin[0]
    b.box((3.8, 3.8, 3.8), (12.2, 11.5, 12.2), face_p, name="face")

    def hat(f, x, y, w, h):
        if f == "up":
            return "leather.2" if (x + y) % 5 else "leather.1"
        if f == "down":
            return "leather.0"
        if foreman and y == h - 1:
            return "bronze.3"                                             # brass band
        if (x + y) % 6 == 0:
            return "dye_slate.2"                                          # deepslate dust
        return "leather.1" if y else "leather.2"
    b.box((3.5, 10.5, 3.5), (12.5, 13.5, 12.5), hat, name="dome")
    b.box((4.5, 13.5, 4.5), (11.5, 14.5, 11.5), hat, name="crown")
    b.box((2.75, 10, 2.75), (13.25, 10.75, 13.25), hat, name="brim")
    # lamp on the front
    b.box((6.5, 10.75, 2.5), (9.5, 13.5, 3.5), flat("bronze.2"), name="lamp_case")
    if foreman:
        b.box((7, 11.25, 2.4), (9, 13, 2.5), flat("cyan.4"), faces=("north",), name="lamp_glass", glow=15)
    else:
        b.box((7, 11.25, 2.4), (9, 13, 2.5), flat("vio.3"), faces=("north",), name="lamp_glass", glow=15)
        crys = over(flat("vio.2"), {s: (lambda x, y, w, h: "vio.4" if y == 0 else None) for s in SIDES4})
        b.box((6.75, 12.5, 1.75), (7.75, 15.5, 2.75), crys, rot=("z", 22.5, (7.25, 12.5, 2.25)), name="crys0", glow=8)
        b.box((8.25, 12, 1.5), (9.25, 14.5, 2.5), crys, rot=("x", 22.5, (8.75, 12, 2)), name="crys1", glow=8)
        b.box((9, 11, 1.75), (10, 12.75, 2.75), crys, rot=("z", -22.5, (9.5, 11, 2.25)), name="crys2", glow=8)
    return b


def miner_crystals():
    """P part on the entranced miner: amethyst clusters grown out of both shoulders, bigger on the right. Vanilla model
    pixels (zombie shoulders 4 px either side of the centre, 24 px up)."""
    b = Body("miner_crystals", pal(), "miner crystals: amethyst clusters growing out of both shoulders, larger on the right")
    b.pose("main")
    crys = over(shade(["vio.1", "vio.2", "vio.3"], top="vio.4"), {s: (lambda x, y, w, h: "vio.4" if y == 0 else None) for s in SIDES4})
    # right shoulder (+x): three crystals
    b.box((12, 8, 7), (14, 13, 9), crys, rot=("z", -22.5, (13, 8, 8)), name="r0", glow=6)
    b.box((10.5, 8, 6.5), (12, 11.5, 8), crys, rot=("x", -22.5, (11.25, 8, 7.25)), name="r1", glow=6)
    b.box((13.5, 8, 8.5), (15, 10.5, 10), crys, rot=("z", -45, (14.25, 8, 9.25)), name="r2", glow=6)
    # left shoulder: two smaller
    b.box((2.5, 8, 7.5), (4, 11, 9), crys, rot=("z", 22.5, (3.25, 8, 8.25)), name="l0", glow=6)
    b.box((4, 8, 8.5), (5, 10, 9.5), crys, rot=("x", 22.5, (4.5, 8, 9)), name="l1", glow=6)
    return b


# ============================================================================================ abyss_archer
def abyss_archer_shell():
    s = Shell("abyss_archer", "Shaft archer (Hollow Deep, skeleton): gallery prop planks strapped on as armour - three planks\n"
              "across the chest, a chain crossing them -, dark rag sleeves with plank splints, plank greaves.")

    def plank(x, y, row_h=4):
        r = y % row_h
        if r == row_h - 1:
            return "wood.0"                                               # gap between planks
        if r == 0:
            return "wood.3"
        return "wood.2" if (x + y // row_h) % 5 else "wood.1"             # grain knots

    def body(face, x, y, w, h):
        if face == "top":
            return "wood.2"
        if face == "bottom":
            return "ink.2"
        if face in ("front", "back"):
            if (x + y) % 6 in (0, 1) and y <= 9:
                return "steel.2" if (x + y) % 6 == 0 else "steel.0"       # chain across the planks
            if y <= 8:
                return plank(x, y)
            return "dye_slate.0" if y < 11 else "ink.2"
        return "dye_slate.0" if y % 4 else "ink.2"                        # rag sides
    paint_part(s, "humanoid", "body", body)

    def sleeve(face, x, y, w, h):
        if face == "bottom":
            return "parch.3"                                              # bone fingers
        if face == "front" and 2 <= y <= 8:
            return plank(x, y, 7)                                         # splint
        if y >= 10:
            return "parch.3" if (x + y) % 2 else "parch.2"                # bare finger bones
        return "dye_slate.0" if (y // 2) % 2 else "dye_slate.1"
    paint_part(s, "humanoid", "arm", sleeve)

    def greave(face, x, y, w, h):
        if face == "bottom":
            return "parch.2"
        if face == "top":
            return None
        if y < 6:
            return None
        if face == "front":
            return plank(x, y - 6, 3)
        return "dye_slate.0" if y < 11 else "parch.2"
    paint_part(s, "humanoid", "leg", greave)
    paint_part(s, "humanoid_leggings", "leg", lambda face, x, y, w, h: "ink.2" if face == "bottom" else
               ("dye_slate.1" if (x + y // 3) % 3 else "dye_slate.0"))
    for face in FACES4:
        s.face("humanoid_leggings", "body", face, lambda x, y, w, h: ("ink.3" if y >= 9 else None))
    return s


def abyss_archer_head():
    """A soft miner's cap with a stiff short peak over a bare skull; violet light deep in the eye sockets (glowing plates
    set back in the sockets)."""
    b = Body("abyss_archer_head", pal(), "abyss archer head: soft miner cap with a peak, bare skull, violet light in the sockets",
             kind="head")
    b.pose("main")

    def skull(f, x, y, w, h):
        if f == "north":
            if y in (3, 4) and x in (1, 2, 5, 6):
                return "ink.0"                                            # sockets
            if y == 5 and x in (3, 4):
                return "ink.1"                                            # nose hole
            if y == 7 and 1 <= x <= 6:
                return "parch.4" if x % 2 else "ink.1"                    # teeth
            return "parch.4" if y < 7 else "parch.3"
        if f == "up":
            return "parch.5"
        if f == "down":
            return "parch.2"
        return "parch.4" if y < h - 2 else "parch.3"
    b.box((3.8, 3.8, 3.8), (12.2, 12.2, 12.2), skull, name="skull")
    b.box((4.6, 7.4, 3.7), (6.4, 9.2, 3.7), flat("vio.3"), faces=("north",), name="eye_r", glow=12)
    b.box((9.6, 7.4, 3.7), (11.4, 9.2, 3.7), flat("vio.3"), faces=("north",), name="eye_l", glow=12)

    def cap(f, x, y, w, h):
        if f == "up":
            return "dye_slate.1" if (x + y) % 4 else "dye_slate.0"
        if f == "down":
            return "ink.2"
        return "dye_slate.0" if y else "dye_slate.1"
    b.box((3.4, 10, 3.4), (12.6, 13.5, 12.6), cap, name="cap")
    b.box((4.5, 13.5, 5), (11.5, 14.25, 12), cap, name="cap_top")
    b.box((4.5, 10, 1), (11.5, 10.75, 3.4), cap, name="peak")
    return b


# ============================================================================================ toads (P)
def boils(ident="plague_boils", pale=False, big=False):
    """Plague boils on a frog's back (vanilla frog pixels): a mound of grey-green lumps, three sulphur pus points on
    the tallest ones. Pale: the same lumps washed out. Big (toad mother): more and larger lumps."""
    note = ("pale plague boils: washed-out grey-green lumps, pale pus points" if pale else
            ("toad mother boils: large heaped grey-green lumps, sulphur pus" if big else
             "plague boils: grey-green lumps on the back, three sulphur pus points"))
    b = Body(ident, pal(), note)
    b.pose("main")
    lumps = ["dye_moss.1", "dye_moss.2", "dye_moss.3"] if pale else ["dye_moss.0", "dye_moss.1", "ash.2"]
    pus = "gold.4" if pale else "lightning.1"

    def lump(dot):
        base = shade(lumps, belly=lumps[0])

        def f(face, x, y, w, h):
            if dot and face == "up" and (x, y) == (w // 2, h // 2):
                return pus
            if dot and face == "up" and (x, y) == (w // 2 - 1, h // 2):
                return "lightning.0" if not pale else "gold.3"
            return base(face, x, y, w, h)
        return f
    sc = 1.3 if big else 1.0

    def L(x0, z0, w, d, hgt, dot, nm):
        x0 = 8 + (x0 - 8) * sc
        z0 = 8 + (z0 - 8) * sc
        b.box((x0, 0, z0), (x0 + w * sc, hgt * sc, z0 + d * sc), lump(dot), name=nm)
    L(5.5, 6, 4, 4, 3, True, "big")
    L(8.5, 8.5, 3, 3, 2.5, True, "mid")
    L(4.5, 9.5, 2.5, 2.5, 2, False, "small0")
    L(8.5, 5, 2.5, 2.5, 1.5, False, "small1")
    L(6.5, 10, 2, 2, 1.75, True, "small2")
    if big:
        L(10, 6.5, 2, 2, 2, False, "small3")
        L(4, 6.5, 2, 2, 1.5, False, "small4")
    return b


def toad_mother_eggs():
    """A translucent green egg mass clinging to the toad mother's back and slumping over both flanks: clustered egg
    blobs with dark embryo dots (the eggs are drawn before the clear jelly that binds them)."""
    b = Body("toad_mother_eggs", pal(), "toad mother eggs: translucent green egg mass on the back, dark embryo dots")
    b.pose("main")
    egg = lambda face, x, y, w, h: "dye_moss.0" if (x, y) == (w // 2, h // 2) and face in ("up",) + SIDES4 else "xp.2@190"  # noqa: E731
    for i, (x, z, y) in enumerate(((5, 5, 1), (8, 6, 1.5), (6, 8.5, 1), (9.5, 9, 0.5), (4, 9, 0), (7.5, 4, 0.5), (10.5, 6, 0))):
        b.box((x, y, z), (x + 2.5, y + 2.5, z + 2.5), egg, name=f"egg{i}", key="egg")
    b.box((3.5, -2, 4), (4.5, 1.5, 11), flat("xp.1@150"), name="slump_l")      # jelly slumping down the flanks
    b.box((11.5, -2, 4.5), (12.5, 1.5, 10.5), flat("xp.1@150"), name="slump_r")
    b.box((4, 0, 4), (12.5, 2.5, 11.5), lambda face, x, y, w, h: "xp.1@120" if face != "down" else None, name="jelly")
    return b


def toad_mother_sac():
    """The toad mother's swollen vocal sac under the chin: a pale, taut bulge (rounded: two crossed boxes) with a few
    thin dark-red veins branching up its sides (the elite's big mass)."""
    b = Body("toad_mother_sac", pal(), "toad mother sac: swollen pale vocal sac under the chin, thin branching veins")
    b.pose("main")

    def sac(face, x, y, w, h):
        if face == "down":
            return "parch.3"
        if face == "up":
            return "parch.5"
        vein = (x == 1 and y >= 2) or (x == 2 and y == 1) or (x == w - 3 and y >= 3) or (x == w - 2 and y == 2)
        if face in SIDES4 and vein:
            return "cloth.1"
        if y == 0:
            return "parch.5"
        return "parch.4" if y < h - 1 else "parch.3"
    b.box((4, 5, 5.5), (12, 10, 10), sac, name="sac_x")
    b.box((5, 5, 4.5), (11, 10, 11), sac, name="sac_z")
    b.box((5.5, 4, 6), (10.5, 5, 9.5), sac, name="sac_low")
    return b


def toad_king_crown():
    """Rare toad king: a lotus leaf worn as a crown (round, notched, rim turned up, a violet ribbon tied round its base
    - the rare mark) and a beard of reeds hanging from the chin. Vanilla frog pixels; the crown sits on the head, the
    beard hangs in front of the mouth."""
    b = Body("toad_king_crown", pal(), "toad king crown: lotus leaf crown with a violet ribbon, reed beard")
    b.pose("main")

    # round leaf: three stacked crossed slabs (a stepped disc), the rim edge lit, a notch cut as a dark wedge
    def leaf2(face, x, y, w, h):
        if face == "up":
            if x == w // 2 and y <= h // 2 - 1:
                return "dye_moss.0"                                       # the notch
            if x in (0, w - 1) or y in (0, h - 1):
                return "dye_moss.3"                                       # lit rim
            return "dye_moss.1" if (x == w // 2 or y == h // 2) else "dye_moss.2"
        if face == "down":
            return "dye_moss.0"
        return "dye_moss.3" if y == 0 else "dye_moss.1"
    b.box((2.5, 9, 5.5), (13.5, 10, 10.5), leaf2, name="leaf_x")
    b.box((5.5, 9, 2.5), (10.5, 10, 13.5), leaf2, name="leaf_z")
    b.box((3.5, 9, 3.5), (12.5, 9.75, 12.5), leaf2, name="leaf_d")
    b.box((5.5, 8, 5.5), (10.5, 9, 10.5), over(flat("vio.2"), {s: (lambda x, y, w, h: "vio.3" if x % 3 == 0 else None) for s in SIDES4}),
          name="ribbon")
    b.box((10.5, 7.5, 5), (11.5, 8.5, 6.5), flat("vio.2"), rot=("z", -22.5, (11, 8, 5.75)), name="ribbon_tail")
    # reed beard hanging in front of the mouth: the crown centre sits 1.5 px behind the snout tip and 4 px above the
    # mouth line, so the reeds hang from y 4 at z 5.5 (2.5 px ahead of the centre)
    for i, x in enumerate((5.5, 6.75, 8, 9.25, 10.5)):
        ln = (2, 2.5, 3, 2.5, 2)[i]
        b.box((x, 4 - ln, 5.25), (x + 0.75, 4, 6), over(flat("parch.2"), {s: (lambda X, Y, W, H: "dye_moss.2" if Y == 0 else ("parch.1" if Y == H - 1 else None)) for s in SIDES4}),
              name=f"reed{i}", key=f"reed{ln}")
    return b


# ============================================================================================ hands
def hand_rows():
    """name -> (note, keys, rows). 16x16 handheld sprites, grip bottom-left, light from the top left, ink.1 outline."""
    return {
        "bog_hook": ("Bogkeeper's hook pole: a mangrove pole wrapped with rope at the grip, a rusted iron hook bent back\n"
                     "at the top (for dragging bells out of the mud). Carrier stick.",
                     {"o": "ink.1", "W": "wood.3", "V": "wood.2", "U": "wood.1", "r": "rust.3", "R": "rust.2", "q": "rust.1",
                      "p": "parch.3", "P": "parch.2"},
                     ["........ooooo...",
                      ".......orRRRqo..",
                      "........ooooRqo.",
                      "..........oorqo.",
                      ".........oVoqo..",
                      "........oVUoo...",
                      ".......oVUo.....",
                      "......oVUo......",
                      ".....oVUo.......",
                      "....oWVo........",
                      "...opPo.........",
                      "..oPpo..........",
                      "..opPo..........",
                      ".oVUo...........",
                      "oVUo............",
                      ".oo............."]),
        "miner_pick_cracked": ("Entranced miner's pickaxe: a worn iron head split by a fresh crack with a violet glint in it,\n"
                               "ash handle bound with dark cord. Carrier iron_pickaxe.",
                               {"o": "ink.1", "T": "steel.3", "S": "steel.2", "s": "steel.1", "k": "ink.0", "v": "vio.3",
                                "W": "wood.3", "V": "wood.2", "U": "wood.1", "c": "ink.3"},
                               ["....oooooo......",
                                "...oTTSSSsoo....",
                                "..oTSoooSSsso...",
                                "..oSo...ooSso...",
                                "..oo...oVokvo...",
                                "......oVUoskso..",
                                ".....oVUo.oSso..",
                                "....oVUo...oso..",
                                "...ocVo.....oo..",
                                "..occo..........",
                                "..oWVo..........",
                                ".oVUo...........",
                                "oVUo............",
                                "oUo.............",
                                ".o..............",
                                "................"]),
    }


def void_bow_frames():
    """The shaft archer's bow: the glass bow's frame shape (items/mob.yml) re-cut in a black stave with a violet string,
    an iron grip band; 4 sprites (rest + 3 pulling)."""
    import yaml
    from pathlib import Path
    src = Path(__file__).resolve().parents[3] / "resourcepack" / "sprites" / "item" / "mob"
    remap = {"frost.2": "ink.5", "frost.1": "ink.3", "frost.0": "ink.2", "mp.1": "vio.1", "common.3": "ink.6",
             "gold.2": "steel.1", "gold.4": "steel.2", "parch.5": "vio.3"}
    out = {}
    for nm in ("glass_bow", "glass_bow_pulling_0", "glass_bow_pulling_1", "glass_bow_pulling_2"):
        d = yaml.safe_load((src / f"{nm}.yml").read_text(encoding="utf-8"))
        keys = {k: remap.get(v, v) for k, v in d["keys"].items()}
        rows = d["pixels"].strip("\n").split("\n")
        out[nm.replace("glass_bow", "void_bow")] = (
            "Shaft archer's bow: black stave, violet string, iron grip band (the glass bow's frame, re-cut)." if nm == "glass_bow"
            else "Shaft archer's bow, drawn.", keys, rows)
    return out


# ============================================================================================ collections
def shells():
    return [bogkeeper_shell(), bogkeeper_shell("mire_hunter", hunter=True), bellringer_shell(),
            miner_shell(), miner_shell("miner_foreman_lost", foreman=True), abyss_archer_shell()]


def heads():
    return {"ash_bogkeeper": bogkeeper_helm(), "mire_hunter": mire_hunter_head(), "ash_bellringer": soot_bell_hood(),
            "entranced_miner": miner_helm(), "miner_foreman_lost": miner_helm("miner_foreman_helm", foreman=True),
            "abyss_archer": abyss_archer_head()}


def parts():
    return [boils(), boils("plague_boils_pale", pale=True), boils("toad_mother_boils", big=True), toad_mother_eggs(),
            toad_mother_sac(), toad_king_crown(), miner_crystals()]
