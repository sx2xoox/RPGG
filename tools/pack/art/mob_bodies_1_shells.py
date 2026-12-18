"""Mob bodies batch 1: shells (S), 3D heads (H), accessory parts (P) and hand models besides the four
representatives (docs/modules/mob_bodies.md §5.1-5.2). Imported by mob_bodies_1.py (run that).

Heads follow the NPC hat convention (display.head scale 1.6, 1 unit = 1 skin texel, the head spans 4..12 on every
axis, face = north). Illager heads are 10 texels tall: their hats sit 2 units higher.
"""
from __future__ import annotations

import mob_bodies_common as mb
from mob_bodies_common import Body, Shell, flat, over, pts, shade

AMBER, AMBER_HI = "legendary.2", "legendary.3"


def pal():
    return mb.palette()


# ============================================================================================ scarecrow_sentinel
def burlap(x, y, w, h, base="parch.2", seam="parch.1", stitch=None):
    """Burlap sacking: coarse weave = alternating 2-texel rows of two tones, a lit top row on tall faces."""
    if stitch and stitch(x, y):
        return "ink.2"
    if h >= 4 and y == 0:
        return "parch.3"
    return base if (y // 2) % 2 == 0 else seam


def scarecrow_shell():
    s = Shell("scarecrow", "Scarecrow sentinel (Fields, zombie): burlap-sack body sewn with coarse stitches, a patched\n"
              "brown vest, straw tufts sticking out of the cuffs and trouser ends, twine belt.")
    straw = lambda x, y: "parch.4" if x % 2 == 0 else "dye_ochre.3"  # noqa: E731

    def body(face):
        def f(x, y, w, h):
            vest = face in ("front", "back", "left", "right") and y <= 9
            if y in (9, 10):
                return "dye_moss.1" if y == 9 else "dye_moss.0"         # twine belt
            if face == "front":
                if x in (3, 4) and y <= 8:
                    return burlap(x, y, w, h, stitch=lambda xx, yy: yy % 2 == 1 and xx == 4)   # sack front + stitched seam
                if vest:
                    if (x, y) in ((1, 4), (6, 4)):
                        return "wood.1"                                 # wooden buttons
                    if x in (0, 7) and 5 <= y <= 7:
                        return "leather.0"                              # patch edge
                    return "leather.2" if y > 0 else "leather.3"
            if face == "back" and vest:
                if 2 <= x <= 5 and 3 <= y <= 6:
                    return "dye_ochre.1" if (x + y) % 2 == 0 else "dye_ochre.2"   # square patch
                return "leather.2" if y > 0 else "leather.3"
            if vest:
                return "leather.1" if face in ("left", "right") else "leather.2"
            return burlap(x, y, w, h)
        return f
    for face in ("front", "back", "left", "right"):
        s.face("humanoid", "body", face, body(face))
    s.face("humanoid", "body", "top", lambda x, y, w, h: "leather.3")
    s.face("humanoid", "body", "bottom", lambda x, y, w, h: "parch.1")

    def sleeve(face):
        def f(x, y, w, h):
            if y >= 10:
                return straw(x, y)                                     # straw stuffing (no gaps: the zombie must not show)             # straw tufts from the cuff (ragged)
            if y == 9:
                return "dye_moss.1"                                     # twine tie
            return burlap(x, y, w, h, stitch=(lambda xx, yy: face == "front" and xx == 2 and yy % 3 == 1))
        return f
    for face in ("right", "front", "left", "back"):
        s.face("humanoid", "arm", face, sleeve(face))
    s.face("humanoid", "arm", "top", lambda x, y, w, h: "parch.3")
    s.face("humanoid", "arm", "bottom", lambda x, y, w, h: "dye_ochre.3")          # straw hand

    def trouser(face):
        def f(x, y, w, h):
            if y >= 10:
                return straw(x, y)                                     # straw stuffing (no gaps: the zombie must not show)
            if y == 9:
                return "dye_moss.1"
            if face == "front" and 3 <= y <= 5 and 1 <= x <= 2:
                return "cloth.1"                                        # red knee patch (cheap cloth)
            return "leather.1" if (y // 2) % 2 == 0 else "leather.0"
        return f
    for face in ("right", "front", "left", "back"):
        s.face("humanoid_leggings", "leg", face, trouser(face))
    s.face("humanoid_leggings", "leg", "bottom", lambda x, y, w, h: "dye_ochre.3")
    for face in ("right", "front", "left", "back"):
        s.face("humanoid_leggings", "body", face, lambda x, y, w, h: ("leather.1" if y >= 9 else None))
    return s


def scarecrow_head():
    """Burlap-sack face (X-stitched button eyes, a sewn mouth), a wide drooping straw hat (16 texels) with a crow
    feather in the band."""
    b = Body("scarecrow_head", pal(), "scarecrow head: burlap sack face, X button eyes, drooping wide straw hat, crow feather",
             kind="head")
    b.pose("main")

    def sack(f, x, y, w, h):
        if f == "north":
            if (x, y) in ((1, 3), (2, 4), (2, 3), (1, 4)):
                return "ink.2" if (x + y) % 2 == 0 else "wood.1"        # X-stitched button eye (right)
            if (x, y) in ((5, 3), (6, 4), (6, 3), (5, 4)):
                return "ink.2" if (x + y) % 2 == 1 else "wood.1"        # X-stitched button eye (left)
            if y == 6 and 1 <= x <= 6:
                return "ink.2" if x % 2 == 1 else "parch.1"             # sewn mouth
            if y == 7:
                return "dye_moss.1"                                     # neck tie
        if f == "down":
            return "dye_ochre.3"
        if y == 7 and f in ("east", "west", "south"):
            return "dye_moss.1"
        return burlap(x, y, w, h)
    b.box((3.75, 3.75, 3.75), (12.25, 12.25, 12.25), sack, name="sack")
    # straw tufts poking out under the neck tie
    b.box((4, 2.5, 4), (12, 3.75, 12), over(flat("dye_ochre.3"), {s: (lambda x, y, w, h: None if x % 2 else "parch.4")
          for s in ("north", "south", "east", "west")}), name="tuft")

    def straw_weave(f, x, y, w, h):
        if f == "down":
            return "dye_ochre.1"
        if f == "up":
            return "parch.4" if (x + y) % 2 == 0 else "parch.3"
        return "parch.3" if (x // 2 + y) % 2 == 0 else "dye_ochre.3"
    b.box((4.5, 12, 4.5), (11.5, 15.5, 11.5), straw_weave, name="crown")
    b.box((4.4, 12, 4.4), (11.6, 13, 11.6), flat("leather.1"), name="band")
    b.box((0, 12, 2), (16, 12.75, 14), straw_weave, name="brim")
    b.box((0, 12, 0), (16, 12.75, 2), straw_weave, rot=("x", 22.5, (8, 12.4, 2)), name="brim_front")   # drooping front
    b.box((0, 12, 14), (16, 12.75, 16), straw_weave, rot=("x", -22.5, (8, 12.4, 14)), name="brim_back")
    b.box((11.6, 12.5, 7), (12.1, 17, 8), over(flat("ink.2"), {"east": pts({(0, 0): "dye_indigo.1"})}),
          rot=("z", -22.5, (11.85, 12.5, 7.5)), name="feather")
    return b


def scarecrow_pole():
    """A spruce pole across the shoulders (P) with a straw bundle tied at each end: the cross silhouette."""
    b = Body("scarecrow_pole", pal(), "scarecrow pole: spruce pole across the shoulders, straw bundles at both ends")
    b.pose("main")
    b.box((-8, 7, 7), (24, 9, 9), over(shade(["wood.0", "wood.1", "wood.2"]), {
        s: (lambda x, y, w, h: "wood.0" if x % 6 == 0 else None) for s in ("north", "south")}), name="pole")

    def bundle(f, x, y, w, h):
        if f == "up":
            return "parch.4"
        if f == "down":
            return "dye_ochre.2" if (x + y) % 2 else None
        if y == h - 1 and x % 2 == 1:
            return None                                                 # ragged straw ends
        if y == 1:
            return "dye_moss.1"                                         # twine
        return "parch.4" if x % 2 == 0 else "dye_ochre.3"
    b.box((-10, 3, 5.5), (-6, 10, 10.5), bundle, name="straw_r")
    b.box((22, 3, 5.5), (26, 10, 10.5), bundle, name="straw_l")
    return b


# ============================================================================================ logger_foreman
def foreman_shell():
    s = Shell("logger_foreman", "Logging foreman (Rustwood, zombie): canvas work coat under a heavy leather apron, a riveted\n"
              "iron breastplate with copper rivets, two iron chains slung over the shoulders, leather gloves and boots.")

    def front(x, y, w, h):
        if y <= 5 and 1 <= x <= 6:                                      # iron breastplate
            if y == 0:
                return "steel.3"
            if (x, y) in ((1, 1), (6, 1), (1, 4), (6, 4)):
                return "bronze.3"                                       # copper rivets
            return "steel.2" if y < 3 else "steel.1"
        if (x + y) % 8 in (0, 1) and y <= 7:
            return "steel.2" if (x + y) % 8 == 0 else "steel.0"         # chain running across the chest
        if y >= 6:
            return "leather.2" if x not in (0, 7) else "leather.1"      # apron
        return "parch.2"
    s.face("humanoid", "body", "front", front)

    def back(x, y, w, h):
        if (x - y) % 8 in (0, 1) and y <= 9:
            return "steel.2" if (x - y) % 8 == 0 else "steel.0"         # the chains cross the back too
        if y in (6, 7):
            return "leather.1"                                          # apron ties
        return "parch.2" if y else "parch.3"
    s.face("humanoid", "body", "back", back)
    for side in ("left", "right"):
        s.face("humanoid", "body", side, lambda x, y, w, h: "leather.1" if y >= 6 else ("steel.1" if y <= 2 else "parch.2"))
    s.face("humanoid", "body", "top", lambda x, y, w, h: "steel.2" if x % 3 == 0 else "parch.3")
    s.face("humanoid", "body", "bottom", lambda x, y, w, h: "leather.0")

    def sleeve(face):
        def f(x, y, w, h):
            if y >= 9:
                return "leather.3" if y == 9 else "leather.1"
            if y <= 1:
                return "steel.2" if y == 0 else "steel.1"               # chain over the shoulder
            return "parch.2"
        return f
    for face in ("right", "front", "left", "back"):
        s.face("humanoid", "arm", face, sleeve(face))
    s.face("humanoid", "arm", "top", lambda x, y, w, h: "steel.2")
    s.face("humanoid", "arm", "bottom", lambda x, y, w, h: "leather.1")
    for face in ("right", "front", "left", "back"):
        s.face("humanoid", "leg", face, lambda x, y, w, h: None if y < 8 else ("leather.2" if y < 11 else "ink.2"))
    s.face("humanoid", "leg", "bottom", lambda x, y, w, h: "ink.2")

    def apron_legs(face):
        def f(x, y, w, h):
            if face == "front" and y <= 6:
                return "leather.2" if y < 6 else "leather.0"            # apron skirt over the thighs
            return "dye_slate.1" if y else "dye_slate.2"
        return f
    for face in ("right", "front", "left", "back"):
        s.face("humanoid_leggings", "leg", face, apron_legs(face))
    for face in ("right", "front", "left", "back"):
        s.face("humanoid_leggings", "body", face, lambda x, y, w, h: ("leather.2" if y >= 9 else None))
    return s


def foreman_head():
    """Wide-brimmed hard hat (dark iron, gold band) with a copper lamp on the front (amber glow, the accent) over a
    grim undead face with a heavy beard."""
    b = Body("logger_foreman_head", pal(), "logger foreman head: wide hard hat, copper lamp (amber), gold band, bearded",
             kind="head")
    b.pose("main")

    def face(f, x, y, w, h):
        if f == "north":
            if y in (3, 4) and x in (1, 2, 5, 6):
                return "ink.1" if y == 4 else "ash.2"                   # deep eye sockets
            if y >= 5:
                return "hair_dark.1" if (x + y) % 3 else "hair_dark.2"  # heavy beard
            return "dye_slate.3"
        if f == "down":
            return "hair_dark.1"
        if y >= 5:
            return "hair_dark.1"
        return "dye_slate.3" if f in ("east", "west") and y > 2 else "hair_dark.2"
    b.box((3.75, 3.75, 3.75), (12.25, 12.25, 12.25), face, name="face")
    hat = shade(["steel.0", "steel.1", "steel.2"])
    b.box((3.5, 11.5, 3.5), (12.5, 15, 12.5), over(hat, {"up": lambda x, y, w, h: "steel.1" if x == w // 2 else None}),
          name="crown")
    b.box((1, 11, 1), (15, 12, 15), over(flat("steel.1"), {"up": lambda x, y, w, h: "steel.2" if min(x, y, w - 1 - x, h - 1 - y) == 0 else None}),
          name="brim")
    b.box((3.4, 11.5, 3.4), (12.6, 12.5, 12.6), flat("gold.3"), name="band")
    b.box((6.5, 12, 2.25), (9.5, 14.5, 3.5), shade(["bronze.1", "bronze.2", "bronze.3"]), name="lamp")
    b.box((7, 12.5, 2.0), (9, 14, 2.25), flat(AMBER_HI), glow=15, name="lamp_glass")
    return b


# ============================================================================================ rust_sentry
def sentry_shell():
    s = Shell("rust_sentry", "Rust sentry (Rustwood, skeleton): a vest of rusted chain and weathered copper scales; the\n"
              "arms and legs stay bare bone so the skeleton still reads.")

    def scales(face):
        def f(x, y, w, h):
            if y == 0:
                return "steel.2"                                        # collar of chain
            if y >= 10:
                return None                                             # vest stops above the hips
            # copper scales: rows 2 texels tall, offset by one each row; lit top, dark rust edge on the right, every
            # third scale gone green with verdigris
            r = (y - 1) // 2
            sx = x + (r % 2)
            idx = sx // 2
            top = (y - 1) % 2 == 0
            if sx % 2 == 1 and not top:
                return "rust.1"
            if idx % 3 == 2 and not top:
                return "cyan.1"
            return "bronze.3" if top else "bronze.2"
        return f
    for face in ("front", "back", "left", "right"):
        s.face("humanoid", "body", face, scales(face))
    s.face("humanoid", "body", "top", lambda x, y, w, h: "steel.1")
    return s


def rust_cog_helm():
    """Cog-brimmed helmet: an iron cap whose brim is a gear ring with 8 teeth (16-block silhouette), riveted, with a
    small watchtower pennant on the back. The skull face stays open below the brim."""
    b = Body("rust_cog_helm", pal(), "rust cog helm: iron cap with a gear-ring brim (8 teeth), back pennant", kind="head")
    b.pose("main")
    cap = shade(["steel.0", "steel.1", "steel.2"])
    b.box((3.6, 9, 3.6), (12.4, 13, 12.4), over(cap, {s: (lambda x, y, w, h: "rust.2" if y == 2 and x % 3 == 1 else None)
          for s in ("north", "south", "east", "west")}), name="cap")
    b.box((3.6, 4, 9), (12.4, 9, 12.4), over(cap, {}), name="neck_guard")             # back and sides of the skull
    b.box((2, 8.5, 2), (14, 9.5, 14), over(flat("rust.2"), {"up": lambda x, y, w, h: "rust.3" if (x + y) % 2 == 0 else None}),
          name="brim")
    import math
    for i in range(8):
        a = i * math.pi / 4
        cx, cz = 8 + 6.75 * math.cos(a), 8 + 6.75 * math.sin(a)
        b.box((cx - 0.75, 8.5, cz - 0.75), (cx + 0.75, 9.5, cz + 0.75), flat("rust.3"), name=f"tooth{i}", key="tooth")
    b.box((7.5, 13, 7.5), (8.5, 14, 8.5), flat("bronze.3"), name="knob")
    b.box((10.5, 11, 12.4), (11, 18, 12.9), flat("wood.1"), name="pennant_pole")
    b.box((11, 15, 12.5), (14, 17.5, 12.8), over(flat("cloth.1"), {"east": pts({(0, 0): "cloth.2"})}), name="pennant")
    return b


# ============================================================================================ field_bandit_archer (H + P)
def bandit_archer_hat():
    """Wide straw hat (14-texel brim) for the pillager's 10-texel head: sits two units higher than a human hat."""
    b = Body("bandit_archer_hat", pal(), "bandit archer hat: wide straw hat, red band", kind="head")
    b.pose("main")

    def weave(f, x, y, w, h):
        if f == "down":
            return "dye_ochre.1"
        if f == "up":
            return "parch.4" if (x + y) % 2 == 0 else "parch.3"
        return "parch.3" if (x // 2 + y) % 2 == 0 else "dye_ochre.3"
    b.box((4.25, 13.5, 4.25), (11.75, 17, 11.75), weave, name="crown")
    b.box((4.15, 13.5, 4.15), (11.85, 14.5, 11.85), flat("hp.1"), name="band")
    b.box((1, 13.25, 1), (15, 14, 15), weave, name="brim")
    return b


def bandit_quiver():
    """Bolt quiver slung on the back: leather tube, cloth cover over the bolts, strap."""
    b = Body("bandit_quiver", pal(), "bandit quiver: leather bolt tube with a cloth cover, strap")
    b.pose("main")
    b.box((6, 2, 7), (10, 13, 10), over(shade(["leather.0", "leather.1", "leather.2"]), {
        s: (lambda x, y, w, h: "bronze.2" if y in (2, h - 3) else None) for s in ("north", "south", "east", "west")}),
          rot=("z", 22.5, (8, 7, 8.5)), name="tube")
    b.box((5.5, 13, 6.5), (10.5, 15, 10.5), shade(["cloth.0", "cloth.1", "cloth.2"]), rot=("z", 22.5, (8, 7, 8.5)), name="cover")
    for i, x in enumerate((6.5, 8, 9.5)):
        b.box((x - 0.25, 15, 8), (x + 0.25, 16.5, 8.5), flat("parch.4"), rot=("z", 22.5, (8, 7, 8.5)), name=f"fletch{i}", key="fletch")
    return b


def bandit_cape():
    """Short leather shoulder mantle with the Fields bandits' faded red scarf knotted at the throat, two scarf tails
    hanging down the back (worn over the pillager's shoulders)."""
    b = Body("bandit_cape", pal(), "bandit cape: leather shoulder mantle, faded red scarf, two tails down the back")
    b.pose("main")
    b.box((1.5, 7, 4), (14.5, 10, 12), over(shade(["leather.0", "leather.1", "leather.2"]), {
        s: (lambda x, y, w, h: "leather.0" if y == h - 1 and x % 3 == 0 else None) for s in ("north", "south", "east", "west")}),
          name="mantle")
    b.box((4.5, 9.5, 4.5), (11.5, 11, 11.5), shade(["cloth.0", "cloth.1", "cloth.2"]), name="scarf")
    b.box((7, 8, 3.6), (9, 10, 4.2), flat("cloth.2"), name="knot")
    b.box((6.5, 2, 11.6), (7.5, 9.5, 12.1), flat("cloth.1"), rot=("x", -22.5, (7, 9.5, 11.85)), name="tail_l")
    b.box((8.5, 3, 11.6), (9.5, 9.5, 12.1), flat("cloth.1"), rot=("x", -22.5, (9, 9.5, 11.85)), name="tail_r")
    return b


# ============================================================================================ hand models
def pitchfork_rows():
    return ("Scarecrow's straw pitchfork: three bent iron tines, a twine-bound socket, a long spruce haft. Carrier\n"
            "wooden_hoe.",
            {"o": "ink.1", "A": "steel.3", "B": "steel.2", "C": "steel.1", "T": "dye_moss.1", "t": "dye_moss.2",
             "w": "wood.3", "W": "wood.2", "X": "wood.1"},
            [
                "..........o.o.o.",
                ".........oAoAoA.",
                ".........oBoBoBo",
                "........oCBoBoCo",
                "........oCCBCCo.",
                ".......otTCCo...",
                "......otTto.....",
                ".....owWXo......",
                "....owWXo.......",
                "...owWXo........",
                "..owWXo.........",
                ".owWXo..........",
                "owWXo...........",
                "oWXo............",
                ".oo.............",
                "................",
            ])


def longbow_frames():
    """Rust sentry's iron-oak longbow: the glass bow's pose (sprites/item/mob/glass_bow*.yml) redrawn in dark iron-oak
    with rust blooms, a leather grip and a tallow string; arrow states taken from the same frames."""
    from pathlib import Path
    import yaml
    src = Path(__file__).resolve().parents[3] / "resourcepack" / "sprites" / "item" / "mob"
    remap = {"A": "steel.2", "B": "steel.1", "C": "steel.0", "D": "ink.2", "y": "steel.3", "g": "leather.2",
             "G": "leather.1", "s": "parch.4"}
    out = {}
    for suffix in ("", "_pulling_0", "_pulling_1", "_pulling_2"):
        d = yaml.safe_load((src / f"glass_bow{suffix}.yml").read_text(encoding="utf-8"))
        keys = {k: remap.get(k, v) for k, v in d["keys"].items()}
        rows = d["pixels"].rstrip("\n").splitlines()
        # rust blooms: every B on the even diagonal becomes rust
        rows = ["".join(("R" if c == "B" and (x + y) % 4 == 0 else c) for x, c in enumerate(r)) for y, r in enumerate(rows)]
        keys["R"] = "rust.2"
        out[f"rust_longbow{suffix}"] = ("Rust sentry's iron-oak longbow (glass bow pose redrawn: dark iron-oak limbs, rust,\n"
                                        "leather grip, tallow string). Carrier bow.", keys, rows)
    return out


def shells():
    return [scarecrow_shell(), foreman_shell(), sentry_shell()]


def heads():
    return {"scarecrow": scarecrow_head(), "logger_foreman": foreman_head(), "rust_sentry": rust_cog_helm(),
            "_archer": bandit_archer_hat()}


def parts():
    return [scarecrow_pole(), bandit_quiver(), bandit_cape()]
