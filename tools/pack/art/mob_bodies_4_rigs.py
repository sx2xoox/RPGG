"""Display rigs (R, hidden base) of mob bodies batch 4 (docs/modules/mob_bodies.md §5.7): the Fallen Belfry's bell
ember, gargoyle and drifting last words, and the world boss Herald of Silence. Model grammar: mob_bodies_common.Body
(feet on y = 0, facing -Z, x centred on 8, 16 units = 1 block at part scale 1, coordinates -16..32, every face
tinted for the rig's hurt flash). Band B material language: black iron / polished blackstone, engraved gold, cult
violet, bell bronze, verdigris; one accent colour per body.
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import mob_bodies_common as mb  # noqa: E402
from mob_bodies_common import Body, flat, over, pts, shade  # noqa: E402
from mob_bodies_4_cult import faces  # noqa: E402

BRONZE = ["bronze.0", "bronze.1", "bronze.2", "bronze.3"]
GOLD = ["gold.1", "gold.2", "gold.3", "gold.4"]
STONE = ["ink.1", "ink.2", "ink.3", "steel.0"]


def pal():
    return mb.palette()


def verdigris(cols=(1, 5), dark="cyan.1", lit="cyan.2"):
    """Verdigris runs down fixed columns from the top edge (longer every other column), lit head of each run."""
    def m(x, y, w, h):
        for i, c in enumerate(cols):
            if x % 8 == c:
                run = h * (0.7 if i % 2 == 0 else 0.45)
                if y < run:
                    return lit if y == 0 else dark
        return None
    return m


# ============================================================================================ bell ember
def bell_ember(ident="bell_ember", cold=False):
    """A piece of the broken great bell that never cooled: a small whole-bell silhouette (lip, sound bow, waist,
    shoulder, crown) torn open down the front and broken off at one shoulder; the tear shows the bell's insides glowing
    like a forge (fire - the one accent), hot cracks run from it, embers trail below. Bell bronze with an engraved gold
    band and verdigris runs. ``cold``: verdigris-heavy, the insides glow ice blue."""
    glow = ["frost.0", "frost.1", "frost.2"] if cold else ["fire.0", "fire.1", "fire.2"]
    body = ["bronze.0", "cyan.1", "cyan.2", "bronze.3"] if cold else ["bronze.0", "bronze.1", "bronze.2", "bronze.3"]
    note = ("cold bell shard: verdigris bell bronze torn open, ice-blue glowing insides" if cold
            else "bell ember: small bell torn open down the front, glowing insides, hot cracks, ember tail")
    b = Body(ident, pal(), note, tex=128)
    green = verdigris((3,), "cyan.1" if not cold else "bronze.1", "cyan.2" if not cold else "bronze.2")

    def tier_paint(hole_rows=(), band=False):
        def north(x, y, w, h):
            c = (w - 1) / 2
            for yy, lo, hi in hole_rows:
                if y == yy and lo <= x - c <= hi:
                    return "ink.0"                             # the tear (the glow box sits in it)
            if band and y == 0:
                return "gold.3" if x % 2 else "gold.2"
            return green(x, y, w, h)

        def side(x, y, w, h):
            if band and y == 0:
                return "gold.3" if x % 2 else "gold.2"
            return green(x, y, w, h)
        return faces(shade(body), north=north, east=side, west=side, south=side)
    for name, tail in (("main", 0), ("b", 1), ("atk", 2)):
        b.pose(name)
        # whole-bell silhouette (the right shoulder and crown broken off)
        b.box((1.5, 1.0, 1.5), (14.5, 3.0, 14.5), faces(shade(body), sides=lambda x, y, w, h: "gold.3" if y == 0 else None),
              name="lip", key="lip")
        b.box((2.0, 3.0, 2.0), (14.0, 5.0, 14.0), tier_paint([(0, -1.5, 2.5), (1, -2.5, 3.5)], band=True),
              name="bow", key="bow")
        b.box((3.0, 5.0, 3.0), (13.0, 10.0, 13.0), tier_paint([(0, -3, 3.5), (1, -3, 3), (2, -2, 3), (3, -1, 2), (4, 0, 2)]),
              name="waist", key="waist")
        b.box((3.6, 10.0, 3.6), (12.4, 13.0, 12.4), tier_paint([(0, 0, 1.5), (1, 0.5, 1.5)]), name="upper", key="upper")
        b.box((4.4, 13.0, 4.4), (9.0, 14.6, 11.6), shade(body), name="shoulder", key="shoulder")
        b.box((5.4, 14.6, 6.0), (8.4, 16.0, 10.0), shade(body), name="crown", key="crown")
        # broken shoulder: the glowing cut where the right half of the top came away
        b.box((9.0, 13.0, 4.4), (12.4, 13.5, 11.6), flat(glow[1]), glow=15, name="cut", key="cut")
        b.box((8.4, 14.6, 6.0), (9.0, 16.0, 10.0), flat(glow[1]), glow=15, name="cut2", key="cut2")
        # the glowing insides seen through the tear, and the hot cracks running out of it
        inner = glow[2] if tail == 2 else glow[1]
        b.box((6.4, 4.2, 2.75), (10.6, 9.6, 3.05), faces(flat(inner), north=lambda x, y, w, h: glow[2] if y in (2, 3) else None),
              glow=15, name="insides", key=f"insides{tail == 2}")
        b.box((6.4, 3.0, 1.75), (8.4, 4.0, 2.05), flat(glow[1]), glow=15, name="crack0", key="crack0")
        b.box((10.4, 9.8, 3.35), (11.2, 11.6, 3.65), flat(glow[1]), glow=15, name="crack1", key="crack1")
        if tail == 2:
            # attack: the broken top and the tear flare up
            for i, (x0, y0, z0, hgt) in enumerate(((9.4, 13.5, 6.0, 3.0), (10.8, 13.5, 8.8, 4.0), (7.6, 9.8, 2.2, 2.0))):
                b.box((x0, y0, z0), (x0 + 1.6, y0 + hgt, z0 + 1.6), flat(glow[2] if i % 2 else glow[1]), glow=15,
                      name=f"flame{i}", key=f"flame{i}")
        # ember tail below (flickers between the rest and walk frames, flares on attack)
        drops = ((7, -1.5, 2.0), (8.4, -4.2, 1.4), (7.2, -6.4, 0.9)) if tail != 1 else \
            ((8.2, -1.2, 2.0), (7.0, -3.8, 1.4), (8.3, -6.0, 0.9))
        if tail == 2:
            drops = ((6.6, -2.0, 2.6), (8.6, -5.0, 1.8), (7.0, -8.0, 1.2), (9.0, -10.0, 0.8))
        for i, (cx, cy, s) in enumerate(drops):
            col = glow[1] if i == 0 else (glow[2] if i == 1 else glow[0])
            b.box((cx - s / 2, cy - s / 2, 6.5 - s / 2), (cx + s / 2, cy + s / 2, 6.5 + s / 2), flat(col), glow=15,
                  name=f"ember{i}", key=f"ember{i}")
    return b


def bell_ember_shard(ident="bell_ember_shard", cold=False):
    """Three small bell-bronze chips orbiting the shard (the part spins), each with a glowing broken edge."""
    glow = "frost.1" if cold else "fire.1"
    body = ["bronze.0", "cyan.1", "cyan.2", "bronze.3"] if cold else BRONZE
    b = Body(ident, pal(), ("cold " if cold else "") + "bell ember chips: three orbiting bronze chips with glowing edges")
    b.pose("main")
    for i in range(3):
        a = math.radians(i * 120 + 15)
        cx, cz = 8 + 9 * math.cos(a), 8 + 9 * math.sin(a)
        cy = 8 + (-2.5, 1.5, 4.0)[i]
        b.box((cx - 1.2, cy - 1.6, cz - 0.5), (cx + 1.2, cy + 1.6, cz + 0.5), shade(body),
              rot=("y", (22.5, -22.5, 45)[i], (cx, cy, cz)), name=f"chip{i}", key="chip")
        b.box((cx - 1.2, cy + 1.6, cz - 0.5), (cx + 1.2, cy + 2.0, cz + 0.5), flat(glow),
              rot=("y", (22.5, -22.5, 45)[i], (cx, cy, cz)), glow=15, name=f"edge{i}", key="edge")
    return b


# ============================================================================================ belfry gargoyle
def gargoyle(ident="gargoyle", moss=False):
    """The belfry's eave gargoyle in flight: a hunched polished-blackstone body with gold veins, a horned head (gold
    horn tips, violet eyes - the accent), clawed forelimbs, a long spade tail and wide bat wings of blackstone bone and
    dark membrane. Frames: glide, wings up, wings down, attack (wings swept back, claws thrown forward).
    ``moss``: pale moss patches on the wings and back."""
    note = ("moss gargoyle: blackstone gargoyle with pale moss patches on wings and back" if moss
            else "belfry gargoyle: blackstone body with gold veins, horns, violet eyes, bat wings")
    b = Body(ident, pal(), note, tex=128)

    def vein(x, y, w, h):
        # one gold vein meandering down each face (a regular zigzag, not noise)
        if w >= 5 and 0 < y < h - 1 and x == (w // 2 + (1 if (y // 2) % 2 else -1)) % max(1, w):
            return "gold.3"
        if moss and y <= 1 and x % 3 != 1:
            return "dye_moss.3" if y == 0 else "dye_moss.2"     # moss on the upper ledges
        return None
    skin = faces(shade(STONE), sides=vein, up=vein)

    def membrane(face, x, y, w, h):
        if face in ("up", "down"):
            # scalloped trailing edge between the finger bones (every 5 texels), cut out
            k = x % 6
            cut = round(4.2 * math.sin(math.pi * k / 6))
            if y >= h - cut:
                return None
            if k == 0:
                return "steel.0" if face == "up" else "ink.2"  # finger bones
            if y >= h - cut - 1:
                return "ink.1"                                 # dark rim along the scallop
            if moss and (x // 6 + y // 3) % 3 == 0 and k in (2, 3, 4) and y % 3 == 1:
                return "dye_moss.3" if face == "up" else "dye_moss.2"
            return "ink.2" if face == "up" else "vio.0"
        return "ink.2"
    bone = shade(["ink.1", "ink.2", "steel.0", "steel.1"])

    for name, wing, atk in (("main", 0, False), ("up", 1, False), ("down", -1, False), ("atk", 0, True)):
        b.pose(name)
        hy = -1.5 if atk else 0
        # torso: hunched, shoulders high
        b.box((4.5, 5, 4), (11.5, 11, 14), skin, name="torso", key="torso")
        b.box((5, 9, 2.5), (11, 12.5, 8), skin, name="shoulders", key="shoulders")
        # head
        hr = ("x", 22.5 if atk else 0, (8, 10, 3))

        def face(x, y, w, h):
            if y == 1 and x in (0, 1, w - 2, w - 1):
                return "vio.4"                                 # eyes
            if y == 3 and 1 <= x <= w - 2:
                return "ink.0"                                 # mouth line
            if y == 4 and x in (1, w - 2):
                return "steel.2"                               # fangs
            return None
        b.box((5.0, 8.0 + hy, -3.0), (11.0, 13.5 + hy, 3), faces(shade(STONE), north=face), rot=hr, name="head", key="head")
        b.box((6.0, 8.0 + hy, -5.0), (10.0, 11 + hy, -3.0), faces(shade(STONE), north=lambda x, y, w, h: "steel.2" if y == h - 1 and x % 2 == 0 else None),
              rot=hr, name="snout", key="snout")
        b.box((4.2, 11.6 + hy, -1.0), (11.8, 12.6 + hy, 2.5), flat("ink.3"), rot=hr, name="brow", key="brow")
        for side, (x0, ang) in enumerate(((5.4, 22.5), (9.4, -22.5))):
            hx = x0 - 0.6 if side == 0 else x0 + 0.6
            b.box((hx, 13.0 + hy, 0.5), (hx + 1.4, 17.0 + hy, 1.9), shade(STONE), rot=("z", ang, (hx + 0.7, 13.0 + hy, 1.2)),
                  name=f"horn{side}", key="horn")
            tx = hx + 0.7 - 4 * math.sin(math.radians(ang))
            b.box((tx - 0.55, 16.4 + hy, 0.7), (tx + 0.55, 18.6 + hy, 1.7), flat("gold.3"), name=f"tip{side}", key="hornt")
        # forelimbs with claws (thrown forward on attack)
        for side, x0 in enumerate((4.6, 9.4)):
            fr = ("x", 45 if atk else 22.5, (x0 + 1, 7, 5))
            b.box((x0, 1.5, 4), (x0 + 2, 7, 6), skin, rot=fr, name=f"arm{side}", key="arm")
            b.box((x0 - 0.3, 0.2, 3.2), (x0 + 2.3, 1.6, 6.4), flat("steel.1"), rot=fr, name=f"claw{side}", key="claw")
        # hind legs folded under
        for side, x0 in enumerate((4.8, 9.2)):
            b.box((x0, 2.5, 10.5), (x0 + 2, 6, 14), skin, rot=("x", -22.5, (x0 + 1, 6, 12)), name=f"leg{side}", key="leg")
        # tail with spade
        b.box((7, 6.5, 14), (9, 8.5, 22), skin, rot=("x", -22.5, (8, 7.5, 14)), name="tail", key="tail")
        b.box((7.3, 9.4, 21.5), (8.7, 11.0, 27.5), skin, name="tail2", key="tail2")
        b.box((6.0, 10.4, 26.5), (10.0, 11.0, 30.0), flat("gold.2"), name="spade", key="spade")
        # wings: inner and outer panel each side, bone along the leading edge
        ia = {0: 0, 1: 22.5, -1: -22.5}[wing]
        oa = {0: 0, 1: 45, -1: -45}[wing]
        if atk:
            ia, oa = 22.5, 45
        for side in (0, 1):
            sgn = 1 if side == 0 else -1
            sx = 11 if side == 0 else 5
            # inner panel: shoulder to elbow
            x0, x1 = (sx, sx + 9) if side == 0 else (sx - 9, sx)
            r_in = ("z", sgn * ia, (sx, 10.5, 7))
            back = 4 if atk else 0
            b.box((x0, 10.2, 2.5 + back), (x1, 10.8, 17 + back), membrane, rot=r_in, name=f"wing_in{side}", key="wing_in",
                  faces=("north", "east", "west", "up", "down"))
            b.box((x0, 10.8, 2.5 + back), (x1, 12.0, 4.0 + back), bone, rot=r_in, name=f"bone_in{side}", key="bone_in")
            # outer panel: from the elbow, hinged where the inner panel ends
            ex = sx + sgn * 9 * math.cos(math.radians(ia))
            ey = 10.5 + 9 * math.sin(math.radians(ia))
            ox0, ox1 = (ex, ex + 9.5) if side == 0 else (ex - 9.5, ex)
            r_out = ("z", sgn * oa, (ex, ey, 7))
            b.box((ox0, ey - 0.3, 2.5 + back), (ox1, ey + 0.3, 14 + back), membrane, rot=r_out, name=f"wing_out{side}",
                  key="wing_out", faces=("north", "east", "west", "up", "down"))
            b.box((ox0, ey + 0.3, 2.5 + back), (ox1, ey + 1.3, 4.0 + back), bone, rot=r_out, name=f"bone_out{side}",
                  key="bone_out")
            # thumb claw at the elbow
            b.box((ex - 0.6, ey + 0.4, 2.0 + back), (ex + 0.6, ey + 2.4, 3.2 + back), flat("gold.3"), name=f"thumb{side}",
                  key="thumb")
    return b


# ============================================================================================ hush echo
def hush_echo():
    """Somebody's last words, set hard and drifting: strips of blank white paper folded into the outline of a mouth
    caught mid-word, a pearl light in the middle (the accent), three paper tails trailing. Frames: rest, rippled."""
    b = Body("hush_echo", pal(), "hush echo: blank paper strips folded into a mouth outline, pearl light, paper tails")
    PAPER = ["dye_linen.1", "dye_linen.2", "dye_linen.3", "parch.5"]

    def paper(face, x, y, w, h):
        if face in ("north", "south"):
            if y == 0:
                return "parch.5"
            if (x + 1) % 5 == 0:
                return "dye_linen.2"                           # fold creases
            return "dye_linen.3"
        return shade(PAPER)(face, x, y, w, h)
    for name, rip in (("main", 0), ("b", 1)):
        b.pose(name)
        # the mouth outline as stepped paper strips (an open mouth; frame b says the next syllable - taller, narrower)
        if not rip:
            rows = [(12.0, 5.0, 11.0), (11.0, 3.2, 5.2), (11.0, 10.8, 12.8), (8.4, 1.6, 3.4), (8.4, 12.6, 14.4),
                    (5.8, 3.2, 5.2), (5.8, 10.8, 12.8), (4.8, 5.0, 11.0)]
            hts = {12.0: 1.4, 11.0: 1.4, 8.4: 2.8, 5.8: 1.4, 4.8: 1.4}
        else:
            rows = [(13.0, 5.6, 10.4), (11.8, 3.8, 5.8), (11.8, 10.2, 12.2), (8.4, 2.6, 4.2), (8.4, 11.8, 13.4),
                    (5.0, 3.8, 5.8), (5.0, 10.2, 12.2), (3.8, 5.6, 10.4)]
            hts = {13.0: 1.4, 11.8: 1.6, 8.4: 3.4, 5.0: 1.6, 3.8: 1.4}
        for i, (y0, x0, x1) in enumerate(rows):
            b.box((x0, y0, 7.4), (x1, y0 + hts[y0], 8.6), paper, name=f"lip{i}", key=f"lip{i}{rip}")
        # loose curling ends at the corners
        cx = (1.0, 14.0) if not rip else (1.8, 13.2)
        for i, x in enumerate(cx):
            ang = 22.5 if i == 0 else -22.5
            b.box((x, 10.4, 7.8), (x + 1.0, 13.4, 8.2), paper, rot=("z", ang, (x + 0.5, 10.4, 8)), name=f"curl{i}",
                  key="curl")
        # pearl light
        b.box((6.8, 7.0, 6.8), (9.2, 9.4, 9.2), shade(["holy.0", "holy.1", "holy.2"]), glow=15, name="pearl", key="pearl")
        b.box((7.4, 6.2, 7.4), (8.6, 10.2, 8.6), flat("holy.2"), glow=15, name="pearl_v", key="pearlv")
        # tails trailing below
        for i, (x, ln, ang) in enumerate(((6.4, 6, 22.5), (8.0, 8, 0), (9.6, 5, -22.5))):
            a = ang if not rip else -ang
            top = 4.8 if not rip else 3.8
            b.box((x - 0.5, top - ln, 7.7), (x + 0.5, top, 8.3), paper, rot=("z", a, (x, top, 8)), name=f"tail{i}",
                  key=f"tail{i}{rip}")
    return b


# ============================================================================================ herald of silence
def herald():
    """World boss: a colossus Belkar assembled from the broken bell. The torso is a giant clapperless bell (the hollow
    mouth torn open in front: darkness, a violet light inside), shoulders and arms of verdigris copper plated with
    gold-bronze shards, short copper legs under the bell's lip, a small inverted bell for a head with weeping
    obsidian-violet eyes. ~7 blocks tall at the content scale 2.8. Frames: stand, stride a/b (arms and legs swing),
    attack (both arms raised forward for the toll-fall slam)."""
    b = Body("herald", pal(), "herald of silence: colossus of a clapperless bell, verdigris arms, inverted bell head",
             tex=256)
    COPPER = ["cyan.0", "cyan.1", "bronze.2", "cyan.2"]
    green = verdigris((3,))
    BELL = ["bronze.0", "bronze.1", "bronze.2", "gold.3"]

    def bell(x, y, w, h):
        return green(x, y, w, h)

    def ribbed(x, y, w, h):
        if y == 0:
            return "gold.2"                                    # lit rib: only the sound bow and the shoulder carry one
        return green(x, y, w, h)

    def inscription(x, y, w, h):
        if y == 0:
            return "gold.4"
        return "gold.3" if (x % 3 == 1) else "gold.1"         # raised letters round the lip (unreadable)

    def hole(rows, rib=False):
        """The torn front: jagged dark opening on the north face (rows: list of (y, half-width))."""
        def m(x, y, w, h):
            c = (w - 1) / 2
            for yy, hw in rows:
                if y == yy and abs(x - c) <= hw:
                    if abs(x - c) > hw - 1:
                        return "bronze.3"                      # torn lit rim
                    return "ink.0" if (x + y) % 5 else "vio.0"
            return (ribbed if rib else bell)(x, y, w, h)
        return m

    def plates(face, x, y, w, h):
        if face == "up":
            return "cyan.2"
        if face == "down":
            return "cyan.0"
        if y % 5 == 0:
            return "bronze.2" if x % 3 else "gold.3"           # copper band seam, gold rivets
        return "cyan.2" if y % 5 == 1 else "cyan.1"

    for name, sw, atk in (("main", 0, False), ("a", 22.5, False), ("b", -22.5, False), ("atk", 0, True)):
        b.pose(name)
        # legs under the lip
        for i, (x0, ph) in enumerate(((1, 1), (9, -1))):
            r = ("x", sw * ph, (x0 + 3, 2, 8))
            b.box((x0, -6.5, 4.5), (x0 + 6, 2, 11.5), plates, rot=r, name=f"leg{i}", key="leg")
            b.box((x0 - 0.5, -8, 3), (x0 + 6.5, -6.5, 12.5), shade(BRONZE), rot=r, name=f"foot{i}", key="foot")
        # the bell, lip to crown
        tiers = [(1, 3, 12, "lip"), (3, 6, 11, "bow"), (6, 11, 10, "waist1"), (11, 16, 9.2, "waist2"),
                 (16, 20, 8.5, "waist3"), (20, 22.5, 7.6, "shoulder"), (22.5, 24, 6, "crown")]
        for y0, y1, hw, nm in tiers:
            north = None
            if nm == "lip":
                paint = faces(shade(BRONZE), sides=inscription)
            else:
                rib = nm in ("bow", "shoulder")
                if nm == "bow":
                    north = hole([(0, 3), (1, 5), (2, 6)], rib=True)
                elif nm == "waist1":
                    north = hole([(0, 7), (1, 7), (2, 7), (3, 6), (4, 6)])
                elif nm == "waist2":
                    north = hole([(2, 3), (3, 5), (4, 6)])
                paint = faces(shade(BELL), sides=ribbed if rib else bell, **({"north": north} if north else {}))
            fs = ("north", "south", "east", "west", "up") + (("down",) if nm == "lip" else ())
            b.box((8 - hw, y0, 8 - hw), (8 + hw, y1, 8 + hw), paint, faces=fs, name=nm, key=nm)
        # torn bronze edges round the hole (relief)
        for i, (x0, y0, x1, y1, ang) in enumerate(((2.0, 8.5, 4.0, 13.0, 22.5), (12.0, 8.0, 14.0, 12.5, -22.5),
                                                    (6.0, 13.4, 10.0, 14.8, 0))):
            z = 8 - (10 if y0 < 11 else 9.2) - 0.6
            b.box((x0, y0, z), (x1, y1, z + 0.8), shade(BRONZE), rot=("z", ang, ((x0 + x1) / 2, (y0 + y1) / 2, z)),
                  name=f"torn{i}", key=f"torn{i}")
        # gold shard plates riveted on the bell sides
        for i, (x0, y0, z0, x1, y1, z1, ang) in enumerate(((-2.3, 13, 3, -1.4, 17, 7, 22.5), (17.4, 12, 9, 18.3, 16, 13, -22.5),
                                                           (4, 17, 16.6, 8, 19.5, 17.4, 22.5))):
            b.box((x0, y0, z0), (x1, y1, z1), shade(GOLD), rot=("z" if i < 2 else "x", ang,
                                                                 ((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2)),
                  name=f"shard{i}", key=f"shard{i}")
        # shoulder shards: curved pieces of a second bell standing up off each shoulder
        for side, (x0, ang) in enumerate(((-3.5, 22.5), (13.5, -22.5))):
            b.box((x0, 20.5, 3.5), (x0 + 6, 23.0, 12.5), shade(BRONZE), rot=("z", ang, (x0 + 3, 21.5, 8)),
                  name=f"pauldron{side}", key="pauldron")
            b.box((x0 + 1, 23.0, 5), (x0 + 5, 26.5, 6.2), faces(shade(GOLD), north=lambda x, y, w, h: "gold.1" if y == h - 1 else None),
                  rot=("z", ang, (x0 + 3, 21.5, 8)), name=f"spike{side}", key="spike")
        # arms: verdigris copper plates, gold-bronze fists
        for side, (ux0, sgn) in enumerate(((-6.0, 1), (17.0, -1))):
            a = 45 if atk else sw * (1 if side == 0 else -1)
            piv = (ux0 + 2.5, 20.5, 8)
            r = ("x", a, piv)
            b.box((ux0, 9, 5), (ux0 + 5, 21, 11), plates, rot=r, name=f"upper{side}", key="upper")
            b.box((ux0 - 1, -2, 4), (ux0 + 6, 9.5, 12), plates, rot=r, name=f"fore{side}", key="fore")
            b.box((ux0 - 1.5, -6.5, 3.5), (ux0 + 6.5, -1.5, 12.5),
                  faces(shade(BRONZE), north=lambda x, y, w, h: "gold.4" if y == 0 else ("gold.2" if x % 2 == 0 else None)),
                  rot=r, name=f"fist{side}", key="fist")
            b.box((ux0 - 2.0, 3.0, 3.5), (ux0 + 7.0, 5.0, 12.5), shade(GOLD), rot=r, name=f"cuff{side}", key="cuff")
        # violet cracks running out of the torn mouth across the bell (the accent, lit)
        for i, (x0, y0, w, hgt, zf) in enumerate(((3.2, 14.6, 1.0, 1.6, 9.2), (2.4, 16.2, 1.0, 1.4, 8.5),
                                                   (1.8, 17.6, 0.8, 1.6, 8.5), (12.0, 14.8, 1.0, 1.4, 9.2),
                                                   (12.9, 16.2, 0.9, 2.0, 8.5), (6.2, 3.1, 0.9, 1.6, 11.0),
                                                   (5.4, 1.4, 0.9, 1.7, 12.0))):
            z = 8 - zf - 0.25
            b.box((x0, y0, z), (x0 + w, y0 + hgt, z + 0.3), flat("vio.3"), glow=15, name=f"crack{i}", key=f"crack{i}")
        # the headstock: the black iron yoke the bell hung from, still bolted across its shoulders, its chains torn
        b.box((-14.0, 24.0, 10.6), (30.0, 27.0, 13.6),
              faces(shade(STONE), sides=lambda x, y, w, h: "gold.3" if (x % 11 == 5 and 0 < y < h - 1) else None),
              name="yoke", key="yoke")
        for i, x0 in enumerate((-15.0, 28.0)):
            b.box((x0, 23.4, 10.0), (x0 + 3.0, 27.6, 14.2), shade(GOLD), name=f"yoke_cap{i}", key="yoke_cap")
            # torn chain: alternating links hanging from the yoke ends (swing a little with the stride)
            r = ("x", 22.5 if atk else (sw if i == 0 else -sw), (x0 + 1.5, 23.4, 12.1))
            for k in range(4):
                y1 = 23.4 - k * 2.2
                if k % 2 == 0:
                    b.box((x0 + 0.7, y1 - 2.4, 11.1), (x0 + 2.3, y1, 13.1), shade(STONE), rot=r,
                          name=f"link{i}{k}", key="link_a")
                else:
                    b.box((x0 + 0.4, y1 - 2.4, 11.5), (x0 + 2.6, y1, 12.7), shade(STONE), rot=r,
                          name=f"link{i}{k}", key="link_b")
            b.box((x0 + 0.6, 23.4 - 4 * 2.2 - 0.6, 11.3), (x0 + 2.4, 23.4 - 4 * 2.2 + 0.4, 12.9),
                  faces(shade(STONE), north=lambda x, y, w, h: "vio.2" if y == 0 else None), rot=r,
                  name=f"link_end{i}", key="link_end")
        # neck: the bell's crown loop
        b.box((6, 24, 6.5), (10, 25.6, 9.5), shade(BRONZE), name="canon", key="canon")
        # head: a small bell worn upside down
        b.box((4.8, 25.4, 4.8), (11.2, 27.0, 11.2), shade(BRONZE), name="h_crown", key="h_crown")

        def hface(x, y, w, h):                                 # 8 x 4 face on the head bell
            if y == 1 and x in (1, 2, w - 3, w - 2):
                return "ink.0"                                 # eye sockets (the eyes themselves are lit boxes)
            if y >= 2 and x in (1, w - 2):
                return "vio.1"                                 # tears of obsidian running down
            return green(x, y, w, h)
        b.box((4.0, 27.0, 4.0), (12.0, 30.6, 12.0), faces(shade(BRONZE), sides=green, north=hface), name="h_body",
              key="h_body")

        def mouth(x, y, w, h):
            return None if 0 < x < w - 1 and 0 < y < h - 1 else "gold.3"
        b.box((3.0, 30.6, 3.0), (13.0, 32.0, 13.0), faces(shade(BRONZE), up=lambda x, y, w, h: "gold.3" if x in (0, w - 1) or y in (0, h - 1) else "ink.0"),
              name="h_mouth", key="h_mouth")
        for i, x0 in enumerate((4.9, 9.1)):
            b.box((x0, 28.3, 3.75), (x0 + 2.0, 29.2, 4.1), flat("vio.4"), glow=15, name=f"eye{i}", key="eye")
            b.box((x0 + 0.4, 26.2, 3.8), (x0 + 0.9, 28.3, 4.05), flat("vio.2"), glow=8, name=f"tear{i}", key="tear")
    return b


def herald_core():
    """The violet light inside the herald's torn bell (a separate part so it can be told apart and re-lit later)."""
    b = Body("herald_core", pal(), "herald core: violet light inside the torn bell mouth", tex=32)
    b.pose("main")
    b.box((6.0, 7.2, -2.25), (10.0, 10.8, -1.95), faces(flat("vio.3"), north=pts({(1, 1): "vio.5", (2, 1): "vio.4"})),
          glow=15, name="heart")
    b.box((7.0, 6.2, -2.35), (9.0, 11.8, -2.05), flat("vio.4"), glow=15, name="heart_v")
    return b


def herald_shards():
    """Five pieces of the great bell's broken lip orbiting the herald (the part spins slowly): curved bronze plates,
    engraved gold on the outer face, the torn edge lit violet. Wide enough to clear the arms; tilted alternately."""
    b = Body("herald_shards", pal(), "herald shards: five orbiting fragments of the broken bell lip", tex=64)
    b.pose("main")
    for i in range(5):
        a = math.radians(i * 72 + 20)
        rad = 21.0 if i % 2 == 0 else 19.5
        cx, cz = 8 + rad * math.cos(a), 8 + rad * math.sin(a)
        cy = (6.0, 14.0, 9.0, 17.5, 11.5)[i]
        hw, hh = (2.6, 3.4) if i % 2 == 0 else (2.0, 2.6)
        ang = (22.5, -22.5, 45, -45, 22.5)[i]
        piv = (cx, cy, cz)
        b.box((cx - hw, cy - hh, cz - 0.7), (cx + hw, cy + hh, cz + 0.7),
              faces(shade(BRONZE), north=lambda x, y, w, h: "gold.3" if y == 1 else None,
                    south=lambda x, y, w, h: "gold.3" if y == 1 else None),
              rot=("y", ang, piv), name=f"plate{i}", key=f"plate{i % 2}")
        b.box((cx - hw - 0.4, cy - hh - 1.0, cz - 1.1), (cx + hw + 0.4, cy - hh, cz + 1.1), shade(GOLD),
              rot=("y", ang, piv), name=f"lip{i}", key=f"lip{i % 2}")                # the thick lip of the bell
        b.box((cx - hw, cy + hh, cz - 0.7), (cx + hw, cy + hh + 0.6, cz + 0.7), flat("vio.3"),
              rot=("y", ang, piv), glow=15, name=f"edge{i}", key=f"edge{i % 2}")
    return b


def all_rigs():
    return [bell_ember(), bell_ember("bell_ember_cold", cold=True), bell_ember_shard(),
            bell_ember_shard("bell_ember_shard_cold", cold=True), gargoyle(), gargoyle("gargoyle_moss", moss=True),
            hush_echo(), herald(), herald_core(), herald_shards()]
