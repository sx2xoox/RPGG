"""P parts of mob bodies batch 2 (docs/modules/mob_bodies.md §5.3-5.4): display parts riding a visible vanilla body
(content ``body: {hide_base: false, parts: [...]}``, rig API mob/body/**, model grammar of mob_bodies_common.Body:
16 units = 1 block, facing -Z, x centred on 8, +x = the mob's right; the part's model centre (8, 8, 8) sits at ``at``).

    orvin_ice           Silent King Orvin: asymmetric ice cluster grown out of the right shoulder (boss silhouette)
    pack_alpha_collar   pack alpha: trap-chain collar round the neck with one gold ring hanging at the throat
    pack_alpha_ears     pack alpha: ear guard (neck part) - steel cup on the left ear, torn patch over the lost right ear
    stalker_elder_muzzle snow stalker elder: white bristle muzzle with frozen chin tufts (neck part)
    waterbearer_yoke    dune ghoul waterbearer: shoulder yoke, a pole with two leaking water buckets

Placement (content ``at``, blocks at base scale 1) is written next to each builder; the mob's scale multiplies it.
"""
from __future__ import annotations

import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import mob_bodies_common as mb  # noqa: E402
from mob_bodies_common import Body, shade  # noqa: E402

ICE = ["frost.0", "frost.1", "frost.2", "cyan.5"]


def ice_paint(core=False):
    """Clear ice: lit top, pale faces with one darker vertical facet line, a deep blue foot where it meets the plate."""
    def f(face, x, y, w, h):
        if face == "up":
            return "cyan.5"
        if face == "down":
            return "frost.0"
        if h >= 4 and y >= h - 1:
            return "frost.0"
        if w >= 2 and x == w - 1:
            return "frost.1"                      # facet edge
        if core and h >= 4 and y >= h - 3:
            return "cyan.3"
        return "frost.2" if (x + y // 3) % 3 else "cyan.5"
    return f


def shard(b, x, z, w, h, base_y=4, lean=None, name="shard"):
    """A square prism ``w`` wide and ``h`` tall with a half-width tip ``h // 3`` tall, leaning by ``lean``
    (axis, angle) around its foot."""
    rot = (lean[0], lean[1], (x + w / 2, base_y, z + w / 2)) if lean else None
    body_h = h - max(1, h // 3)
    b.box((x, base_y, z), (x + w, base_y + body_h, z + w), ice_paint(core=True), rot=rot, name=name)
    t = w / 4
    b.box((x + t, base_y + body_h, z + t), (x + w - t, base_y + h, z + w - t), ice_paint(), rot=rot, name=name + "_tip")


def orvin_ice():
    """at: [0.30, 1.72, 0.0] on the skeleton (shoulder top 1.5 blocks; model y 4.5 = the plate). Boss scale 1.9 makes
    the tallest shard about 1.4 blocks over the shoulder - the asymmetric crown of his silhouette at 16 blocks."""
    b = Body("orvin_ice", mb.palette(), "Silent King Orvin: asymmetric ice cluster grown from the right shoulder")
    b.pose("main")
    # the crust that grips the pauldron (steel shows through at the edges)
    b.box((4, 3, 5), (12, 5, 11), lambda f, x, y, w, h: "steel.1" if f not in ("up", "down") and y == h - 1 else
          ("frost.2" if f == "up" else "frost.1"),
          name="crust")
    b.box((5, 5, 6), (11, 6, 10), ice_paint(), name="crust_top")
    # shards: the tallest outward and back (away from the head), smaller ones fanning
    shard(b, 8, 7, 3, 13, 5, ("z", -22.5), "main")
    shard(b, 6, 6, 2.5, 9, 5, ("x", 22.5), "back")
    shard(b, 9.5, 5, 2, 7, 5, ("z", -45), "out")
    shard(b, 5, 8.5, 2, 6, 5, ("z", 22.5), "in")
    shard(b, 7.5, 4.5, 2, 5, 5, ("x", -22.5), "front")
    return b


STEEL = ["steel.0", "steel.1", "steel.2"]


def pack_alpha_collar():
    """at: [0.0, 0.66, 0.34] on the wolf (neck between the head and the shoulders: y 7..14 px, x -4..4 px).
    Ring of alternating chain links (inner 9 x 8 px) round model (8, 8), a broken chain end and the gold ring at the
    throat - the pack's one accent."""
    b = Body("pack_alpha_collar", mb.palette(), "pack alpha: trap-chain collar with one gold ring")
    b.pose("main")
    link_a = shade(STEEL)
    link_b = shade(["steel.0", "steel.1"])

    def link(frm, to, n, flip):
        b.box(frm, to, link_a if (n % 2) == flip else link_b, name=f"link{n}")
    # top and bottom runs (along x), side runs (along y); links alternate thick/thin like real chain
    n = 0
    for i, x in enumerate((3.5, 5.5, 7.5, 9.5)):
        thick = i % 2 == 0
        link((x, 12, 7.5 if thick else 7.75), (x + 2, 13.25 if thick else 13, 8.5 if thick else 8.25), n, 0)
        n += 1
        link((x, 3 if thick else 3.25, 7.5 if thick else 7.75), (x + 2, 4.25, 8.5 if thick else 8.25), n, 1)
        n += 1
    for j, y in enumerate((3.0, 5.5, 8.0, 10.5)):
        thick = j % 2 == 1
        for x0 in (2.25, 11.5):
            link((x0, y, 7.5 if thick else 7.75), (x0 + 1.25, y + 2.75, 8.5 if thick else 8.25), n, j % 2)
            n += 1
    # the trap's broken jaw clamp on the left side (rusted teeth) and a loose chain end
    b.box((1.5, 7, 7), (3, 10, 9), lambda f, x, y, w, h: "rust.1" if (x + y) % 2 else "steel.1", name="clamp")
    b.box((1.25, 9.75, 7.25), (1.75, 10.5, 8.75), lambda f, x, y, w, h: "steel.2", name="tooth")
    # gold ring at the throat
    gold = shade(["gold.2", "gold.3", "gold.4"])
    b.box((7, 0.5, 7.6), (9, 1, 8.4), gold, name="ring_bottom")
    b.box((6.5, 1, 7.6), (7, 2.5, 8.4), gold, name="ring_left")
    b.box((9, 1, 7.6), (9.5, 2.5, 8.4), gold, name="ring_right")
    b.box((7.5, 2.5, 7.6), (8.5, 3, 8.4), gold, name="ring_top")
    return b


def pack_alpha_ears():
    """at: [0.0, 0.65625, 0.4375], neck [0.0, 0.65625, 0.4375] (the wolf head pivot = head centre: 10.5 px high,
    7 px forward; it turns with the head). Model head box x 5..11, y 5..11, z 6..10 (front z 6), ears on top at
    x 5..7 and 9..11, z 8..9; the wolf_body coat sits 0.2 out. A trapper's ear guard: an indigo strap over the
    crown, a riveted steel cup over the left ear, and over the torn right ear stump a stitched leather patch whose
    flap hangs torn down the side of the head (the ear the trap took)."""
    b = Body("pack_alpha_ears", mb.palette(), "pack alpha: ear guard - steel cup on the left ear, torn patch on the right")
    b.pose("main")
    strap = lambda f, x, y, w, h: "dye_indigo.2" if f == "up" or y == 0 else "dye_indigo.1"  # noqa: E731
    b.box((7.0, 11.25, 7.4), (9.0, 11.85, 8.6), strap, name="strap_top")
    b.box((4.55, 7.0, 7.5), (5.15, 11.85, 8.5), strap, name="strap_l")
    b.box((10.85, 7.0, 7.5), (11.45, 11.85, 8.5), strap, name="strap_r")

    def cup(f, x, y, w, h):
        if f == "up":
            return "frost.2"
        if f == "down":
            return "steel.0"
        if y == 0:
            return "frost.1"                                            # rime on the rim
        if f == "north" and x == w // 2 and y == h // 2:
            return "steel.3"                                            # rivet
        return "steel.2" if y < h - 1 else "steel.1"
    b.box((4.6, 10.8, 7.6), (7.4, 13.6, 9.4), cup, name="cup")         # left ear (model -x side)

    def patch(f, x, y, w, h):
        if f in ("north", "south", "up") and (x + y) % 3 == 0:
            return "leather.0"                                          # stitches
        return "leather.2" if f == "up" or y == 0 else "leather.1"
    b.box((8.8, 10.6, 7.4), (11.6, 12.0, 9.6), patch, name="patch")    # right ear stump
    # torn flap hanging down the outside of the head, ragged lower edge (the notch)
    b.box((11.4, 8.75, 7.6), (11.85, 11.9, 9.2), patch, name="flap", faces=("east", "west", "north", "south"))
    b.box((11.4, 7.75, 7.6), (11.85, 8.75, 8.3), patch, name="flap_tear", faces=("east", "west", "north", "south"))
    return b


def stalker_elder_muzzle():
    """at: [0.0, 0.71875, 1.28125], neck [0.0, 0.875, 1.0] (polar bear head pivot 14 px high, 16 px forward; the
    snout box 5 x 3 x 3 sits 10..13 px high, 19..22 px forward = model x 5.5..10.5, y 6.5..9.5, z 5.5..8.5). The elder's
    white bristle muzzle: a cover of stiff grey-white bristles over the snout (the black nose left showing), a chin
    beard of three frozen tufts hanging like icicles, and side whiskers. Hair grey and frost only (T band)."""
    b = Body("stalker_elder_muzzle", mb.palette(), "snow stalker elder: white bristle muzzle and frozen chin tufts")
    b.pose("main")

    def bristle(f, x, y, w, h):
        if f == "north" and y == 0 and x in (w // 2 - 1, w // 2):
            return "ink.1"                                              # nose
        if f == "up":
            return "hair_grey.3" if (x + y) % 2 else "frost.2"
        if f == "down":
            return "hair_grey.1"
        if y == h - 1:
            return "hair_grey.2"
        return "hair_grey.3" if (x + 2 * y) % 3 else "hair_grey.2"     # bristle strokes
    b.box((5.2, 6.2, 5.2), (10.8, 9.8, 8.9), bristle, name="cover")
    b.box((5.6, 9.8, 6.0), (10.4, 10.4, 8.6), lambda f, x, y, w, h: "frost.2" if f == "up" else "hair_grey.3",
          name="ridge")
    tuft = lambda f, x, y, w, h: "hair_grey.3" if y < h - 2 else ("frost.2" if y == h - 2 else "frost.1")  # noqa: E731
    for i, (x0, ln) in enumerate(((5.6, 2.75), (7.25, 3.75), (8.9, 2.5))):
        b.box((x0, 6.3 - ln, 6.0), (x0 + 1.5, 6.3, 7.6), tuft, name=f"tuft{i}")
    for i, x0 in enumerate((4.5, 10.8)):                               # side whiskers, swept back
        b.box((x0, 6.6, 6.4), (x0 + 0.7, 8.2, 9.4), tuft, name=f"whisker{i}")
    return b


WOOD = ["wood.0", "wood.1", "wood.2", "wood.3"]


def waterbearer_yoke():
    """at: [0.0, 1.03, 0.06] on the zombie (pole over the shoulders at 25 px, just behind the neck). Buckets hang
    from the pole ends outside the outstretched arms and leak (sky drips under each)."""
    b = Body("waterbearer_yoke", mb.palette(), "dune ghoul waterbearer: shoulder yoke with two leaking buckets")
    b.pose("main")

    def pole(f, x, y, w, h):
        if f in ("up", "down"):
            return "wood.2" if f == "up" else "wood.0"
        if x % 6 in (0, 1) and abs(x - w / 2) > 6:
            return "dye_linen.1"                 # rope wraps near the ends
        return "wood.1" if y else "wood.2"
    b.box((-6, 16, 7), (22, 17, 8.5), pole, name="pole")
    # neck pad (folded linen) where the pole rests
    b.box((4.5, 15.75, 6.5), (11.5, 17.25, 9), shade(["dye_linen.1", "dye_linen.2", "dye_linen.3"]), name="pad")
    for side, cx in (("r", 19.5), ("l", -3.5)):
        b.box((cx - 0.25, 11, 7.5), (cx + 0.25, 16, 8), lambda f, x, y, w, h: "dye_linen.1", name=f"rope_{side}")

        def bucket(f, x, y, w, h):
            if f == "up":
                return "cyan.2" if 0 < x < w - 1 and 0 < y < h - 1 else "wood.2"     # water inside
            if f == "down":
                return "wood.0"
            if y in (1, h - 2):
                return "bronze.2" if y == 1 else "bronze.1"                          # hoops
            return "wood.2" if x % 2 == 0 else "wood.1"                               # staves
        b.box((cx - 2.5, 5, 5.5), (cx + 2.5, 11, 10), bucket, name=f"bucket_{side}")
        b.box((cx - 2.5, 11, 7.6), (cx + 2.5, 11.5, 7.9), lambda f, x, y, w, h: "bronze.1", name=f"handle_{side}")
        # leaks: two drips under the bucket, one on the side seam
        b.box((cx - 1, 3.5, 7), (cx - 0.5, 5, 7.5), lambda f, x, y, w, h: "cyan.4", name=f"drip_{side}")
        b.box((cx + 0.75, 2, 8.5), (cx + 1.25, 3, 9), lambda f, x, y, w, h: "cyan.3", name=f"drop_{side}")
        b.box((cx + 2.5, 6, 6.5), (cx + 2.75, 8, 7), lambda f, x, y, w, h: "cyan.4", name=f"seam_{side}")
    return b


GREY = ["hair_grey.0", "hair_grey.1", "hair_grey.2", "hair_grey.3"]


def stalker_mask():
    """at: [0.0, 0.84, -0.81] on the polar bear (rump surface 13 px behind the centre, rump 8..19 px high). A second
    face looking backwards: a snow-capped bark mask tied over the rump, hollow eyes, a carved down-turned mouth -
    the lore's two lines of footprints (which end is the head?). Faces +Z (the mob's back)."""
    b = Body("snow_stalker_mask", mb.palette(), "snow stalker: bark mask tied on the rump, looking backwards")
    b.pose("main")
    # a bark carving of a bear's face, pale birch-like bark under snow - from behind the bear it reads as a second
    # head (ears, snout, eyes), close up it is wood: vertical grain, cut marks, frost in the eye holes
    def bark(f, x, y, w, h):
        if f == "up":
            return "physical.2"
        if f == "down":
            return "ash.1"
        return "ash.2" if x % 3 == 1 and y % 4 != 3 else "common.2"

    def face(f, x, y, w, h):           # south face 8 x 7, seen from behind the bear (x 0 = viewer's left)
        if f == "south":
            if y == 3 and x in (1, 2, 5, 6):
                return "ink.1" if x in (2, 5) else "ash.0"          # eye holes, cut edge
            if y == 4 and x in (2, 5):
                return "frost.1"                                    # frost glint in the holes
        return bark(f, x, y, w, h)
    b.box((4, 4, 8), (12, 11, 9.5), face, name="mask")
    b.box((3.5, 10.5, 8.25), (5.5, 12.5, 9.25), bark, name="ear_l")
    b.box((10.5, 10.5, 8.25), (12.5, 12.5, 9.25), bark, name="ear_r")

    def snout(f, x, y, w, h):
        if f == "south":
            return "ink.1" if y == 0 and x in (1, 2) else ("ash.2" if y == h - 1 else "common.2")
        return bark(f, x, y, w, h)
    b.box((6, 4.5, 9.5), (10, 7.5, 11.5), snout, name="snout")
    # snow lying on the top edge and the ears
    b.box((4, 11, 7.75), (12, 11.75, 9.75), lambda f, x, y, w, h: "physical.2" if f == "up" else "physical.1",
          name="snow")
    # the cords that tie it on, running forward along both haunches
    for side, x0 in (("l", 1.0), ("r", 14.5)):
        b.box((x0, 8, 1), (x0 + 0.5, 8.75, 8.5), lambda f, x, y, w, h: "dye_linen.1" if (y + x) % 2 else "dye_linen.0",
              name=f"cord_{side}")
    return b


def stalker_mane(elder=False):
    """at: [0.0, 1.19, -0.06] on the polar bear (back surface 19 px, body -13..13 px long). Long grey guard hair down
    the spine from the hump to the rump, ragged at both ends; the elder's is paler and longer."""
    ident = "snow_stalker_mane_elder" if elder else "snow_stalker_mane"
    b = Body(ident, mb.palette(), "snow stalker: long grey mane down the back" + (" (elder, paler)" if elder else ""))
    b.pose("main")
    r = (["hair_grey.1", "hair_grey.2", "hair_grey.3", "physical.1"] if elder else GREY)

    def hair(f, x, y, w, h):
        if f == "up":
            return r[3] if x % 3 == 1 else r[2]
        if f == "down":
            return r[0]
        return r[2] if y == 0 else (r[1] if (x + y) % 3 else r[0])
    n = 9 if elder else 8
    b.box((5, 8, 8 - n), (11, 10, 8 + n), hair, name="mane")
    b.box((4, 7, 10 - n), (5, 9.5, 6 + n), hair, name="fall_l")      # locks falling over the sides
    b.box((11, 7, 10 - n), (12, 9.5, 6 + n), hair, name="fall_r")
    b.box((6, 10, 9 - n), (10, 11, 4 + n // 2), hair, name="crest")  # standing crest over the hump
    for i, z in enumerate((8 + n, 8 + n + 1.5)):                      # ragged tail end
        b.box((6 + i, 7.5 - i, z), (10 - i, 9.5 - i, z + 1.5), hair, name=f"tail{i}")
    return b


# ---------------------------------------------------------------------------------------------- goats (neck parts)
# 26.4 GoatModel: head pivot (1, 14, 0) -> neck [0, 0.625, 0] like batch 1's old_ram_horns; vanilla horns (2 x 7 x 2,
# head-local y -16..-9, z -10..-8) stand 19..26 px high and 8..10 px forward; the goatee hangs 13..14 px forward,
# 6..13 px high. Model y 2 = the top of the skull (19 px): at y = 19/16 + 6/16 = 1.5625, forward 9/16 = 0.56.

def icicle_horn(b, x, name, h=11, lean=None):
    """Straight ice horn in three tiers (2, 1.5, 1 px), clear sky tip."""
    tiers = [(2.0, 0.45), (1.5, 0.35), (1.0, 0.2)]
    y = 2.0
    for i, (w, frac) in enumerate(tiers):
        hh = round(h * frac * 2) / 2
        x0 = x + (2 - w) / 2
        z0 = 7 + (2 - w) / 2
        rot = (lean[0], lean[1], (x + 1, 2, 8)) if lean else None
        paint = ice_paint(core=(i == 0)) if i < 2 else (lambda f, X, Y, W, H: "cyan.5" if f != "down" else "frost.2")
        b.box((x0, y, z0), (x0 + w, y + hh, z0 + w), paint, rot=rot, name=f"{name}{i}")
        y += hh


def frosthorn_horns(screamer=False):
    """at: [-0.03, 1.5625, 0.56], neck [0, 0.625, 0], vanilla_horns: false. A pair of straight ice horns (three
    icicle tiers, clear tips) and an ice goatee under the chin; the screamer adds the swollen throat sac."""
    ident = "frosthorn_horns_screamer" if screamer else "frosthorn_horns"
    b = Body(ident, mb.palette(), "frosthorn goat: straight ice horns, ice goatee" +
             (", swollen throat sac (screamer)" if screamer else ""))
    b.pose("main")
    icicle_horn(b, 5.5, "horn_l")
    icicle_horn(b, 8.5, "horn_r")
    # frost cap where the horns grow from the skull
    b.box((5, 1.5, 6.5), (11, 2.25, 9.5), lambda f, x, y, w, h: "frost.2" if f == "up" else "frost.1", name="cap")
    # ice goatee: three icicles hanging from the chin (13 px forward, 8 px high -> model z 3..4, y -9..-3)
    for i, (x, hh) in enumerate(((7, 4), (7.75, 5.5), (8.5, 3.5))):
        b.box((x, -3 - hh, 3), (x + 0.75, -3, 3.75), lambda f, X, Y, W, H: "frost.2" if Y < H - 1 else "cyan.5",
              name=f"beard{i}")
    if screamer:
        # throat sac: a swollen pale pouch under the jaw, veined, half-frozen
        # T band only: pale grey goat hide stretched thin, blue frost veins, an icy rim along the bottom
        def sac(f, x, y, w, h):
            if f == "up":
                return "hair_grey.3"
            if f == "down":
                return "hair_grey.2"
            if y == h - 1:
                return "frost.2"
            if x in (0, w - 1):
                return "hair_grey.2"
            return "frost.1" if (x + 2 * y) % 5 == 0 else "hair_grey.3"
        b.box((5.5, -8, 4), (10.5, -3.5, 8), sac, name="sac")
    return b


def old_horn_horn():
    """at: [-0.03, 1.5625, 0.56], neck [0, 0.625, 0], vanilla_horns: false. One huge grey stone horn curling back
    and out over the right side, a snapped stump on the left, a long white beard."""
    b = Body("old_horn_horn", mb.palette(), "rare old horn: one huge curled stone horn, broken stump, long white beard")
    b.pose("main")
    stone = shade(["ash.0", "ash.1", "ash.2", "ash.3"])

    def ringed(f, x, y, w, h):
        if f in ("up", "down"):
            return "ash.4" if f == "up" else "ash.1"
        return "ash.2" if y % 2 == 0 else "ash.3"                 # growth rings
    # the big horn (mob's right = +x): up from the skull, back, down behind the ear and forward under it - a ram's
    # curl in overlapping segments, thinning and drifting outwards
    segs = [((8.5, 2, 7), (11, 6.5, 9.5)),
            ((9, 5, 8.5), (11.5, 8, 12.5)),
            ((9.5, 2.5, 11), (12, 7, 13.75)),
            ((10, -0.5, 9.5), (12.25, 3, 13)),
            ((10.5, -1.5, 7), (12.5, 1, 10)),
            ((11, -0.5, 5.5), (12.5, 1.5, 7.25))]
    for i, (frm, to) in enumerate(segs):
        b.box(frm, to, ringed, name=f"h{i}")
    b.box((11.25, 1.5, 5.5), (12.25, 2.5, 6.5), lambda f, x, y, w, h: "ash.4", name="tip")
    # the broken stump on the left, jagged top
    b.box((5, 2, 7), (7.5, 4.5, 9.5), ringed, name="stump")
    b.box((5, 4.5, 7), (6.25, 5.25, 8.25), lambda f, x, y, w, h: "ash.3", name="stump_jag")
    # long white beard (longer than the goatee, to the chest)
    for i, (x, hh) in enumerate(((6.5, 6), (7.5, 8), (8.5, 7), (9.5, 5))):
        b.box((x, -3 - hh, 3), (x + 1, -3, 4.25), lambda f, X, Y, W, H: "physical.2" if (X + Y) % 3 else "physical.1",
              name=f"beard{i}")
    return b


def old_horn_banner():
    """at: [0.0, 1.5, 0.0] on the goat's back (body top 18 px). A broken Bellwarden standard tied to the back: a
    leaning splintered pole and a torn grey banner with a violet border and the bell sign."""
    b = Body("old_horn_banner", mb.palette(), "rare old horn: torn Bellwarden banner tied to the back")
    b.pose("main")
    # pole leaning back, splintered top
    b.box((7.5, 2, 9), (8.5, 18, 10), lambda f, x, y, w, h: "wood.1" if y % 5 else "wood.0",
          rot=("x", 22.5, (8, 2, 9.5)), name="pole")
    # lashing on the back
    b.box((4, 1.5, 6), (12, 2.5, 12), lambda f, x, y, w, h: "leather.2" if f == "up" else "leather.1", name="saddle")
    rows = [                 # banner seen from the right side (east face), x 0 = towards the head
        "vvvvvvvv",
        "vggggggv",
        "vggGGggv",
        "vgGHHGgv",
        "vgGHHGgv",
        "vggHHggv",
        "vgggggg.",
        "vggg.gg.",
        "v.gg..g.",
        "..g.....",
    ]
    keys = {"v": "vio.2", "g": "common.2", "G": "gold.3", "H": "gold.2"}

    def banner(f, x, y, w, h):
        row = rows[min(len(rows) - 1, y)]
        c = row[min(len(row) - 1, x if f == "east" else len(row) - 1 - x)]
        return keys.get(c) if c != "." else None
    b.box((8, 8, 9.5), (8.25, 18, 17.5), banner, faces=("east", "west"), rot=("x", 22.5, (8, 2, 9.5)), name="banner")
    return b


def all_parts():
    return [orvin_ice(), pack_alpha_collar(), pack_alpha_ears(), waterbearer_yoke(), stalker_mask(), stalker_mane(),
            stalker_mane(elder=True), frosthorn_horns(), frosthorn_horns(screamer=True), old_horn_horn(),
            old_horn_banner(), stalker_elder_muzzle()]
