"""Mob bodies batch 4, the Hush cult of the Fallen Belfry (docs/modules/mob_bodies.md §5.7): 3D heads for illager and
piglin-brute heads, robe / cloak parts (P) worn over the vanilla illager body, piglin-brute shells (S) and new hand
models. Band B material language (§3.1): black iron and matte black cloth (ink, steel.0-1), engraved gold, cult violet,
bell bronze, verdigris. Light from above; patterns are regular (no noise).

Head geometry (display.head scale 1.6 -> 1 model unit = 1 entity texel, the head item anchor (8, 8, 8) sits 4 texels
above the neck pivot, model north = the face):
  illager (vindicator, evoker, illusioner, pillager; IllagerRenderer uses the default CustomHeadLayer transforms):
    head x 4..12, y 4..14, z 4..12; nose x 7..9, y 3..7, z 2..4; hat layer (+0.45) down to y 2.
  piglin brute (PiglinRenderer: horizontal scale 1.002): head x 3..13, y 4..12, z 4..12; snout z 3..4, y 4..8;
    ears hang from y 10 at x 3.5 / 12.5 outwards, 30-40 degrees, to x -0.6 / 16.6, down to y 5.2, z 6..10.
    The chest shell (+1.0) tops out at y 5, so nothing below y 5.2 may be wider than the head.
Robe parts (P, rig `hide_base: false`): authored in illager texels with the ground at y = 0 and the body centred on
x = z = 8 (-z = front); content scale 0.9375 (IllagerRenderer draws the model at 0.9375), at y = 0.46875 (model
centre 8 texels up). Illager body: top at y 24, jacket (+0.5) x 3.5..12.5, z 4.5..11.5 down to y 3.5; crossed arms
x 0..16, y 15.2..23.8, z 1.45..9.8; legs from y 12 down. A robe therefore covers x -0.5..16.5 and z <= 1.2 above
y 15 (the mantle) and the legs' upper third below (the skirt): the attack / spell arms come out through the mantle
front and sides like arms through cloak slits.
"""
from __future__ import annotations

import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import mob_bodies_common as mb  # noqa: E402
from mob_bodies_common import Body, Shell, flat, over, pts, shade  # noqa: E402

BLACK = ["ink.1", "ink.2", "ink.3", "ink.4"]        # matte cult cloth, dark -> lit
IRON = ["ink.1", "steel.0", "steel.1", "steel.2"]   # black iron
GOLD = ["gold.1", "gold.2", "gold.3", "gold.4"]
VIO = ["vio.0", "vio.1", "vio.2", "vio.3"]
GREY = ["ash.1", "ash.2", "ash.3", "ash.4"]
BRONZE = ["bronze.1", "bronze.2", "bronze.3", "gold.4"]


def pal():
    return mb.palette()


def faces(base, **marks):
    """base painter + per-face mark functions fn(x, y, w, h) -> ref | None (``sides`` applies to all four sides)."""
    m = {}
    if "sides" in marks:
        for s in ("north", "south", "east", "west"):
            m[s] = marks["sides"]
    for k, v in marks.items():
        if k != "sides":
            m[k] = v
    return over(base, m)


def folds(dark, every=4, start=1):
    """Vertical cloth folds: a darker column every ``every`` texels (not on the lit top row)."""
    return lambda x, y, w, h: dark if y > 0 and (x + start) % every == 0 and y < h - 1 else None


def chain(*fns):
    def f(x, y, w, h):
        for fn in fns:
            if fn:
                r = fn(x, y, w, h)
                if r:
                    return r
        return None
    return f


def ear_flaps(b, paint):
    """Wide side flaps burying the piglin ears after the §4.5 swap (x -0.6..3.5 / 12.5..16.6, y 5.2..10)."""
    b.box((-0.8, 4.8, 5.4), (3.8, 10.8, 10.6), paint, name="ear_flap_l", key="ear_flap")
    b.box((12.2, 4.8, 5.4), (16.8, 10.8, 10.6), paint, name="ear_flap_r", key="ear_flap")


# ============================================================================================ illager heads
def hood_frame(b, cloth, top=15.0, inner=None):
    """Hood lip standing 1 texel proud round the face (brow bar and two cheek bars), so the face sits back in the
    hood's shadow, and a rounded crown on top."""
    sh = shade(cloth)
    b.box((3.2, 12.6, 2.4), (12.8, top, 3.5), faces(sh, north=lambda x, y, w, h: cloth[-1] if y == 0 else None),
          name="brow", key="brow")
    for i, x0 in enumerate((3.2, 11.4)):
        b.box((x0, 3.2, 2.4), (x0 + 1.4, 12.6, 3.5), sh, name=f"cheek{i}", key="cheek")
    b.box((4.4, top - 0.2, 4.0), (11.6, top + 0.8, 12.0), sh, name="crown", key="crown")


def zealot_hood():
    """Matte black hood mask: two narrow eye holes, a muzzle flap over the nose with the mouth sewn shut by a gold X
    (the one gold note), a short point at the back of the crown, a collar falling over the hat layer."""
    b = Body("zealot_hood", pal(), "hush zealot hood: black hood mask, mouth flap sewn shut with a gold X", kind="head", tex=128)
    b.pose("main")
    fold = folds("ink.2", 3)

    def front(x, y, w, h):                                     # 9 x 12
        if y in (4, 5) and x in (1, 2, 6, 7):
            return "ink.0" if y == 5 else "ink.1"              # eye holes (deep shadow, a lit rim above)
        if y == 3 and x in (1, 2, 6, 7):
            return "ink.4"
        return None
    b.box((3.4, 3.4, 3.4), (12.6, 15, 12.6), faces(shade(BLACK), north=chain(front, lambda x, y, w, h: "ink.2"),
                                                     east=fold, west=fold, south=folds("ink.2", 3, 2)), name="hood")
    hood_frame(b, BLACK)
    # crown point leaning back
    b.box((5.5, 15.2, 7.0), (10.5, 17.2, 12.0), shade(BLACK), rot=("x", -22.5, (8, 15.2, 9.5)), name="point")

    def muzzle(x, y, w, h):                                    # 4 x 6: the gold X over the mouth
        if 1 <= y <= 4 and (x == y - 1 or x == w - y):
            return "gold.4" if y <= 2 else "gold.3"
        return None
    b.box((5.5, 2.4, 1.8), (10.5, 8.4, 3.5), faces(shade(BLACK), north=muzzle), name="muzzle")
    b.box((5.7, 2.2, 1.6), (10.3, 2.6, 3.4), flat("ink.1"), name="muzzle_hem")
    # collar over the shoulders' hat layer
    b.box((2.8, 1.6, 2.8), (13.2, 3.6, 13.2), faces(shade(BLACK), sides=folds("ink.1", 3)), name="collar")
    ear_flaps(b, shade(BLACK))
    return b


def bell_thief_hood():
    """Grey thief's hood pulled low, a grey wrap over nose and mouth (eyes only), one violet cloth patch sewn on the
    left side (the rare violet edge), a frayed tail of cloth hanging behind."""
    b = Body("bell_thief_hood", pal(), "bell thief hood: low grey hood and face wrap, violet patch, frayed tail",
             kind="head", tex=128)
    b.pose("main")

    def front(x, y, w, h):                                     # 9 x 11
        if y <= 1:
            return "ash.4" if y == 0 else None                 # hood brim, lit
        if y == 2:
            return "ash.1"                                     # brim shadow
        if y in (4, 5) and x in (1, 2, 6, 7):
            return "ink.1" if y == 5 else "ink.0"
        return None

    def patch(x, y, w, h):                                     # left side seen from outside, 9 x 11
        if 2 <= x <= 5 and 3 <= y <= 6:
            if x in (2, 5) or y in (3, 6):
                return "vio.2" if (x + y) % 2 else "vio.3"     # stitched edge
            return "vio.1"
        return None
    b.box((3.4, 3.6, 3.2), (12.6, 14.6, 12.6), faces(shade(GREY), north=front, east=folds("ash.2", 3), west=patch,
                                                     south=folds("ash.2", 3, 2)), name="hood")
    b.box((3.2, 13.8, 2.8), (12.8, 14.8, 7.0), shade(GREY), name="brim")

    def wrap(x, y, w, h):                                      # face wrap with diagonal wraps
        return "ash.2" if (x + y) % 3 == 0 else None
    b.box((5.4, 2.6, 1.7), (10.6, 8.0, 3.5), faces(shade(GREY), north=wrap), name="wrap")
    b.box((3.0, 2.0, 3.0), (13.0, 3.8, 13.0), shade(GREY), name="collar")
    b.box((7.0, 4.0, 12.4), (9.0, 10.0, 13.4), faces(shade(GREY), south=pts({(0, -1): "ash.1", (1, -2): "ash.1"})),
          rot=("x", 22.5, (8, 10, 12.9)), name="tail")
    ear_flaps(b, shade(GREY))
    return b


def cantor_mask(ident="cantor_mask", crown=False):
    """Black choir hood with a gold mask: high brows, hollow eyes and a mouth opened wide in a song nobody hears
    (black inside). ``crown``: the grand cantor's tall choirmaster crown - a violet drum ringed by small gold bells,
    one gold bell on top."""
    note = ("grand cantor head: gold open-mouthed mask, tall violet choirmaster crown ringed with gold bells" if crown
            else "hush cantor mask: black choir hood, gold mask with a wide-open silent mouth")
    b = Body(ident, pal(), note, kind="head", tex=128)
    b.pose("main")
    b.box((3.4, 3.4, 3.6), (12.6, 14.8, 12.6), faces(shade(BLACK), sides=folds("ink.2", 3)), name="hood")
    hood_frame(b, BLACK, top=14.8)

    def mask(x, y, w, h):                                      # 8 x 10 gold face plate
        if y == 1 and 1 <= x <= w - 2:
            return "gold.4"                                    # brow ridge, lit
        if y in (3, 4) and x in (1, 2, w - 3, w - 2):
            return "ink.0" if y == 4 else "ink.1"              # hollow eyes
        if 6 <= y <= 9 and 2 <= x <= w - 3:
            if y == 6 and x in (2, w - 3):
                return "gold.2"
            return "ink.0" if y >= 7 or 3 <= x <= w - 4 else "gold.2"   # the open mouth, black inside
        if y == 5 and 2 <= x <= w - 3:
            return "gold.2"                                    # upper lip shadow
        if x in (0, w - 1):
            return "gold.2"
        return "gold.3"
    b.box((4.4, 3.6, 1.6), (11.6, 13.4, 2.6), faces(shade(GOLD), north=mask), name="mask")
    b.box((6.5, 2.6, 1.8), (9.5, 3.6, 2.6), shade(GOLD), name="chin")
    b.box((2.8, 1.6, 2.8), (13.2, 3.6, 13.2), faces(shade(BLACK), sides=folds("ink.1", 3)), name="collar")
    if crown:
        def drum(x, y, w, h):
            if y == h - 1:
                return "gold.2"                                # gold rim at the base
            return "vio.1" if x % 3 == 0 else None
        b.box((4.2, 15.4, 4.4), (11.8, 20.0, 11.8), faces(shade(VIO), sides=drum), name="drum")
        b.box((5.0, 20.0, 5.2), (11.0, 23.4, 11.0), faces(shade(VIO), sides=lambda x, y, w, h: "gold.3" if y == 1 else (
            "vio.1" if x % 2 == 0 else None)), name="drum_up")
        for i, (x0, z0) in enumerate(((5.0, 5.2), (9.6, 5.2), (5.0, 9.6), (9.6, 9.6), (7.3, 5.2), (7.3, 9.6))):
            b.box((x0, 23.4, z0), (x0 + 1.4, 24.8, z0 + 1.4), shade(GOLD), name=f"tooth{i}", key="tooth")
        # small gold bells round the lower drum (front, sides, back)
        for i, (x, z) in enumerate(((8, 4.4), (4.2, 8.1), (11.8, 8.1), (8, 11.8))):
            dx = 0.75 if z in (4.4, 11.8) else 0.55
            dz = 0.55 if z in (4.4, 11.8) else 0.75
            b.box((x - dx, 16.6, z - dz), (x + dx, 18.4, z + dz), shade(GOLD), name=f"bell{i}", key="bell")
        b.box((7.1, 23.4, 7.1), (8.9, 25.6, 8.9), shade(GOLD), name="top_bell")
        b.box((6.7, 23.4, 6.7), (9.3, 23.9, 9.3), flat("gold.2"), name="top_lip")
    return b


def serban_mitre():
    """Archbishop Serban's head: a full face (he does not hide it) - a long, pale, aged face with deep-set eyes and a
    white beard over the vanilla nose and chin - under a tall violet mitre with gold orphrey bands, two lappets down
    the back and a gold bell finial (16-block silhouette: the tallest head of the zone)."""
    b = Body("serban_mitre", pal(), "archbishop serban: aged face, white beard, tall violet mitre, gold bell finial",
             kind="head", tex=128)
    b.pose("main")
    SKIN = ["skin_a.0", "skin_a.1", "skin_a.2", "skin_a.3"]

    def hair(x, y, w, h):                                      # long white hair under the mitre, combed strands
        if y < 2:
            return "gold.2" if y == 0 else "gold.1"
        return "hair_grey.2" if x % 3 == 0 else "hair_grey.3"

    def face(x, y, w, h):                                      # 9 x 10, the face front
        if y <= 1:
            return "gold.3" if y == 0 else "gold.2"            # mitre rim band shadowing the brow
        if y == 2:
            return "skin_a.1"                                  # brow shadow
        if y == 3 and x in (1, 2, 6, 7):
            return "ink.1" if x in (2, 6) else "skin_a.1"     # deep-set eyes
        if y == 4 and x in (1, 2, 6, 7):
            return "skin_a.1"                                  # bags
        if x in (0, w - 1):
            return "skin_a.1"
        return None
    b.box((3.6, 4.0, 3.6), (12.4, 14.0, 12.4), faces(shade(SKIN), north=face,
                                                    east=hair, west=hair, south=hair),
          name="head")
    b.box((7.0, 5.6, 2.4), (9.0, 9.4, 3.7), shade(SKIN), name="nose")
    # beard: covers the vanilla nose bottom and chin, falls to the collar

    def beard(x, y, w, h):
        return "hair_grey.2" if (x + (y // 2)) % 3 == 0 and y > 0 else None
    b.box((4.6, 1.2, 2.2), (11.4, 6.4, 4.6), faces(shade(["hair_grey.1", "hair_grey.2", "hair_grey.3", "hair_grey.3"]),
                                                  north=beard), name="beard")
    b.box((6.2, 0.0, 2.4), (9.8, 1.4, 4.2), shade(["hair_grey.1", "hair_grey.2", "hair_grey.3"]), name="beard_tip")
    b.box((3.4, 1.8, 3.4), (12.6, 4.2, 12.6), faces(shade(VIO), sides=lambda x, y, w, h: "gold.3" if y == 0 else None),
          name="collar")
    # mitre: two tiers narrowing to a peak (front and back shields), gold orphrey bands

    def orphrey(x, y, w, h):
        c = w // 2
        if x in (c - 1, c) or y == h - 1:
            return "gold.3" if y % 3 else "gold.4"
        return None

    def rim(x, y, w, h):
        return "gold.4" if y == 0 else "gold.2"
    b.box((3.4, 13.4, 3.4), (12.6, 15.2, 12.6), faces(shade(GOLD), sides=rim), name="mitre_rim")
    b.box((3.8, 15.2, 4.6), (12.2, 20.4, 11.4), faces(shade(VIO), north=orphrey, south=orphrey,
                                                     east=folds("vio.1", 3), west=folds("vio.1", 3)), name="mitre")

    def shield(x, y, w, h):                                    # one leaning half of the peak: gold leading edge
        if x in (0, w - 1):
            return "gold.3"
        return "vio.1" if x % 3 == 0 else None
    # the peak: two halves leaning together, the split between them dark (reads from the side)
    b.box((3.9, 19.6, 4.8), (8.3, 25.6, 11.2), faces(shade(VIO), sides=shield), rot=("z", -22.5, (3.9, 19.6, 8)),
          name="peak_r")
    b.box((7.7, 19.6, 4.8), (12.1, 25.6, 11.2), faces(shade(VIO), sides=shield), rot=("z", 22.5, (12.1, 19.6, 8)),
          name="peak_l")
    # gold bell finial
    b.box((7.6, 25.6, 7.6), (8.4, 26.4, 8.4), flat("gold.2"), name="finial_yoke")
    b.box((6.9, 26.2, 6.9), (9.1, 28.4, 9.1), shade(GOLD), name="finial_bell")
    b.box((6.5, 26.2, 6.5), (9.5, 26.7, 9.5), flat("gold.2"), name="finial_lip")
    # lappets down the back
    for i, x in enumerate((5.0, 9.6)):
        b.box((x, 6.0, 12.4), (x + 1.4, 14.0, 13.0), faces(flat("vio.2"),
                                                          south=lambda X, Y, W, H: "gold.3" if Y == H - 1 else None),
              name=f"lappet{i}", key="lappet")
    return b


def hush_kettle_hat():
    """Belfry crossbowman: a black iron kettle hat with a gold-edged brim over a black face cloth (the cult does not
    show its mouth)."""
    b = Body("hush_kettle_hat", pal(), "hush crossbowman: black iron kettle hat, gold brim edge, black face cloth",
             kind="head", tex=128)
    b.pose("main")

    def bowl(x, y, w, h):
        return "steel.0" if y > 0 and x % 4 == 0 else None     # riveted seams
    b.box((4.2, 13.0, 4.2), (11.8, 17.4, 11.8), faces(shade(IRON), sides=bowl), name="bowl")
    b.box((6.0, 17.4, 6.0), (10.0, 18.2, 10.0), shade(IRON), name="crown")
    b.box((1.8, 12.6, 1.8), (14.2, 13.6, 14.2),
          faces(shade(IRON), up=lambda x, y, w, h: "gold.3" if x in (0, w - 1) or y in (0, h - 1) else None,
                sides=lambda x, y, w, h: "gold.2"), name="brim")

    def cloth(x, y, w, h):
        return "ink.2" if (x + y) % 4 == 0 else None
    b.box((3.6, 2.4, 2.0), (12.4, 8.2, 4.0), faces(shade(BLACK), north=cloth), name="face_cloth")
    b.box((3.6, 2.2, 3.6), (12.4, 4.2, 12.4), shade(BLACK), name="neck_cloth")
    return b


# ============================================================================================ piglin heads
def executioner_hood():
    """A tall black cone hood over the whole piglin head (the ears vanish under the wide hem): two eye holes, the
    point drooping backwards with a small gold bell hanging from it - the 16-block silhouette of the executioner."""
    b = Body("executioner_hood", pal(), "hush executioner: tall black cone hood, eye holes, drooping point, gold bell",
             kind="head", tex=128)
    b.pose("main")
    stitch = folds("ink.1", 4, 2)

    def eyes(x, y, w, h):                                      # tier 2 front, 15 x 3
        if y in (1, 2) and x in (4, 5, 9, 10):
            return "ink.0"
        if y == 0 and x in (4, 5, 9, 10):
            return "ink.1"
        return None
    # eight shallow tiers from the wide hem (over the ears) to the crown: reads as one sloping cone of cloth
    n = 8
    for i in range(n):
        t0, t1 = i / n, (i + 1) / n
        y0, y1 = 5.2 + 11.2 * t0, 5.2 + 11.2 * t1
        hw = 8.8 - 5.6 * t0
        zf, zb = 2.6 + 3.4 * t0, 13.0 - 2.4 * t0
        cx = 8.0

        def north(x, y, w, h, hw=hw, i=i):
            c = (w - 1) / 2
            if i in (2, 3) and 1.5 <= abs(x - c) <= 3.5:
                return "ink.0"                                 # eye holes across two tiers
            return "ink.1" if (x + 1) % 4 == 0 else None
        b.box((cx - hw, y0, zf), (cx + hw, y1 + 0.05, zb), faces(shade(BLACK), north=north, east=stitch, west=stitch,
                                                                 south=stitch), name=f"tier{i}", key=f"tier{i}")
    b.box((5.8, 15.6, 7.0), (10.2, 19.0, 11.2), shade(BLACK), rot=("x", -22.5, (8, 15.8, 9.1)), name="point")
    b.box((6.7, 17.8, 9.6), (9.3, 20.2, 12.4), shade(BLACK), rot=("x", -45, (8, 17.8, 11)), name="tip")
    # gold bell hanging from the drooping tip
    b.box((7.7, 15.6, 13.6), (8.3, 16.8, 14.2), flat("ink.3"), name="cord")
    b.box((7.0, 14.0, 13.0), (9.0, 15.8, 14.8), shade(GOLD), name="bell")
    b.box((6.7, 14.0, 12.7), (9.3, 14.5, 15.1), flat("gold.2"), name="bell_lip")
    return b


def vanguard_helm():
    """The silent knights' bell helm (batch 2 hushed_knight_helm) re-forged for the cult: black steel, gold oath
    lines engraved round it, a visor slit and breath slit, a gold bell where the knights wear a crest. Widened to the
    piglin head: the flared rim hides the ears."""
    b = Body("vanguard_helm", pal(), "hush vanguard: black bell helm, gold oath engraving, gold bell finial",
             kind="head", tex=128)
    b.pose("main")
    BL = ["ink.1", "ink.2", "steel.0", "steel.1"]

    def skirt(x, y, w, h):                                     # 16 x 3 front: visor slit band
        if y == 1 and 2 <= x <= w - 3:
            return "ink.0"
        return None

    def oath(x, y, w, h):                                      # engraved gold line round the body tier
        if y == 1:
            return "gold.3" if x % 3 else "gold.2"
        if y == 2 and x % 3 == 1:
            return "gold.2"
        return None

    def breath(x, y, w, h):
        c = w // 2
        if x == c and y >= 1:
            return "ink.0"
        return oath(x, y, w, h)
    b.box((-0.8, 5.2, 2.2), (16.8, 6.8, 13.8), faces(shade(BL), sides=lambda x, y, w, h: "gold.2" if y == 0 else None),
          name="rim")
    b.box((0.2, 6.8, 2.8), (15.8, 9.8, 13.2), faces(shade(BL), north=skirt), name="skirt")
    b.box((1.4, 9.8, 3.6), (14.6, 15.0, 12.4), faces(shade(BL), north=breath, east=oath, west=oath, south=oath),
          name="body")
    b.box((2.6, 15.0, 4.6), (13.4, 17.2, 11.4), shade(BL), name="shoulder")
    b.box((4.2, 17.2, 5.8), (11.8, 18.8, 10.2), shade(BL), name="dome")
    b.box((5.8, 18.8, 6.8), (10.2, 19.6, 9.2), shade(BL), name="cap")
    b.box((7.4, 19.6, 7.4), (8.6, 20.4, 8.6), flat("gold.2"), name="yoke")
    b.box((6.6, 20.2, 6.6), (9.4, 22.8, 9.4), shade(GOLD), name="finial_bell")
    b.box((6.2, 20.2, 6.2), (9.8, 20.7, 9.8), flat("gold.2"), name="finial_lip")
    return b


# ============================================================================================ robes (P)
MANTLE = ((-0.5, 14.5, 0.9), (16.5, 24.8, 12.1))


def robe(ident, note, cloth, *, mantle_front=None, mantle_back=None, mantle_side=None, skirt_front=None,
         skirt_back=None, hem=8.0, sash=None, wide_skirt=False, cape=None, tex=128, extra=None, cuff=None,
         cowl=True, skirt_cloth=None, mantle_pad=0.0):
    """Illager robe part: a wide mantle over the shoulders and crossed arms, the two sleeve cuffs meeting in front
    (the arms read as folded inside the sleeves), a heavy hem band, a cowl lying on the back, a skirt over the legs'
    upper part flaring at its hem, an optional sash and back cape. ``cape``: (painter, hem y) hanging from the
    shoulders; a hem below y 10 flares backwards from the knee. ``cuff``: ramp of the sleeve-cuff trim.
    ``mantle_pad``: extra width each side - the crossed illager arms are as wide as the mantle and poke through its
    sides (the illusioner's blue sleeves showed in the real client); batch 4 robes use 0.7. A robe on a hidden base
    (vindicator / evoker with ``hide_base: true``: the head and hand layers still draw, the arms and legs do not) goes
    down to ``hem`` 0.3 so no empty gap shows under it; the illusioner draws its body even when invisible, so the
    cantors keep a visible base and a hem just above the feet."""
    b = Body(ident, pal(), note, tex=tex)
    b.pose("main")
    base = shade(cloth)
    side = mantle_side or folds(cloth[0], 4)
    (mx0, my0, mz0), (mx1, my1, mz1) = MANTLE
    b.box((mx0 - mantle_pad, my0, mz0), (mx1 + mantle_pad, my1, mz1),
          faces(base, north=mantle_front, south=mantle_back or folds(cloth[0], 4, 2), east=side, west=side),
          name="mantle")
    # heavy hem band round the mantle's lower edge
    b.box((-0.8 - mantle_pad, 14.3, 0.6), (16.8 + mantle_pad, 15.3, 12.4), shade([cloth[0], cloth[0], cloth[1], cloth[2]]),
          name="mantle_hem")
    # sleeve cuffs: the folded arms inside the mantle, a dark opening along the bottom
    cr = cuff or cloth

    def cuff_paint(face, x, y, w, h):
        if face == "down":
            return "ink.0"
        if face in ("north", "east", "west") and y == 0:
            return cr[-1]
        if face == "north" and y == h - 1:
            return cr[0]
        return shade(cr)(face, x, y, w, h)
    for i, (x0, x1) in enumerate(((0.6, 7.5), (8.5, 15.4))):
        b.box((x0, 15.0, 0.2), (x1, 18.0, 1.0), cuff_paint, name=f"cuff{i}", key="cuff")
    if cowl:
        def cowl_paint(face, x, y, w, h):
            if face == "up":
                return "ink.0" if 1 <= x <= w - 2 and y <= h - 2 else cloth[-1]   # the empty hood's opening
            return shade(cloth)(face, x, y, w, h)
        b.box((3.0, 20.4, 11.6), (13.0, 25.4, 13.8), faces(cowl_paint, south=folds(cloth[0], 3)), name="cowl")
    sk = ((2.5, hem, 3.0), (13.5, 14.6, 13.0)) if wide_skirt else ((3.0, hem, 3.6), (13.0, 14.6, 12.4))
    sc = skirt_cloth or cloth
    b.box(*sk, faces(shade(sc), north=skirt_front, south=skirt_back or folds(sc[0], 3, 1),
                     east=folds(sc[0], 3), west=folds(sc[0], 3)), name="skirt")
    lo, hi = sk
    # the skirt flares at its hem
    b.box((lo[0] - 0.7, hem - 0.3, lo[2] - 0.7), (hi[0] + 0.7, hem + 1.7, hi[2] + 0.7),
          faces(shade([sc[0], sc[1], sc[2], sc[2]]), north=skirt_front and (lambda x, y, w, h: skirt_front(x - 1, y, w - 2, h)) or None,
                sides=folds(sc[0], 3)), name="skirt_hem")
    if sash:
        b.box((lo[0] - 0.2, 12.0, lo[2] - 0.2), (hi[0] + 0.2, 13.6, hi[2] + 0.2), sash, name="sash")
    if cape:
        paint, chem = cape
        top = 24.4
        knee = max(chem, 10.0)
        b.box((0.4, knee, 12.1), (15.6, top, 13.1), paint, name="cape")
        if chem < 10:
            # lower cape flares back from the knee (pivot on the knee line)
            b.box((0.4, chem, 12.1), (15.6, knee + 0.2, 13.1), paint, rot=("x", 22.5, (8, knee, 12.6)), name="cape_low")
    if extra:
        extra(b)
    return b


def zealot_robe(ident="zealot_robe", flagellant=False):
    """Black robe of the cult's zealots: one engraved gold band down the front, a violet sash. The flagellant's back is
    torn open on red welts."""
    def band(x, y, w, h):
        c = w // 2
        if x == c:
            return "gold.4" if y % 3 == 0 else "gold.2"
        return folds("ink.1", 4)(x, y, w, h)

    def welts(x, y, w, h):
        c = w // 2
        if abs(x - c) <= w // 3 and 1 <= y <= h - 2:
            if abs(x - c) == w // 3:
                return "ink.0"                                  # torn edge
            if (x + y) % 4 == 0:
                return "hp.1"                                   # welt
            if (x + y) % 4 == 1:
                return "hp.0"
            return "skin_b.1"
        return folds("ink.1", 4, 2)(x, y, w, h)

    def sash(face, x, y, w, h):
        if face == "north" and x == w // 2 + 2:
            return "vio.3"                                      # knot
        return shade(VIO)(face, x, y, w, h)
    note = ("zealot flagellant robe: the zealot robe torn open on a welted back" if flagellant
            else "hush zealot robe: matte black mantle and skirt, engraved gold band, violet sash")
    return robe(ident, note, BLACK, mantle_front=band, skirt_front=band, sash=sash,
                mantle_back=welts if flagellant else None, skirt_back=welts if flagellant else None, hem=0.3,
                mantle_pad=0.7)


def bell_thief_cloak():
    """Grey thief's cloak over a darker skirt, a rope belt with three stolen bell clappers hanging from it (the rare's
    big part), a violet trim along the mantle hem."""
    def hem(x, y, w, h):
        if y == h - 1:
            return "vio.2" if x % 2 else "vio.3"              # violet hem trim
        return folds("ash.1", 4)(x, y, w, h)

    def rope(face, x, y, w, h):
        return "parch.2" if (x + y) % 2 else "parch.1"

    def clappers(b):
        for i, (x, z) in enumerate(((4.2, 2.6), (8.0, 2.4), (11.8, 2.6))):
            drop = (0.0, 1.2, 0.4)[i]
            b.box((x - 0.4, 9.8 - drop, z), (x + 0.4, 12.4, z + 0.8), flat("ink.3"), name=f"cord{i}", key="cord")
            b.box((x - 1.0, 8.2 - drop, z - 0.3), (x + 1.0, 10.0 - drop, z + 1.1), shade(BRONZE), name=f"ring{i}",
                  key="ring")
            b.box((x - 1.3, 5.6 - drop, z - 0.6), (x + 1.3, 8.4 - drop, z + 1.4), shade(IRON), name=f"ball{i}",
                  key="ball")
    return robe("bell_thief_cloak", "bell thief cloak: grey cloak, rope belt, three stolen bell clappers, violet hem",
                GREY, mantle_front=hem, mantle_side=hem, mantle_back=hem, sash=rope, hem=0.3, extra=clappers, mantle_pad=0.7,
                skirt_front=folds("ash.1", 3))


def cantor_robe(ident="cantor_robe", grand=False):
    """Black choir robe: a violet stole down both sides of the front, gold bell buttons down the middle. The grand
    cantor adds a long violet cape to the ground."""
    def stole(x, y, w, h):
        c = w // 2
        if x in (c - 4, c - 3, c + 3, c + 4):
            return "vio.3" if y == 0 else ("vio.1" if x in (c - 4, c + 4) else "vio.2")
        if x == c and y % 3 == 1:
            return "gold.4"
        if x == c and y % 3 == 2:
            return "gold.2"
        return None

    def cape_paint(face, x, y, w, h):
        if face == "south":
            if x in (0, w - 1):
                return "vio.3"
            return "vio.1" if x % 3 == 0 else "vio.2"
        return shade(VIO)(face, x, y, w, h)
    note = ("grand cantor robe: black choir robe, violet stole, gold bell buttons, long violet cape" if grand
            else "hush cantor robe: black choir robe, violet stole, gold bell buttons")
    return robe(ident, note, BLACK, mantle_front=stole, skirt_front=stole, hem=2.0 if grand else 2.5, mantle_pad=0.7,
                cape=(cape_paint, 0.6) if grand else None)


def serban_vestment():
    """Archbishop's vestments: a violet chasuble with gold orphrey borders over a long black cassock, the knights'
    bell emblem on the chest half scraped away, gold shoulder clasps, a violet stole hanging below the chasuble, a
    long black cape edged in gold flaring to the ground."""
    def chasuble(x, y, w, h):
        c = w // 2
        if y == 0:
            return "gold.4"
        if y == h - 1 or x in (0, w - 1):
            return "gold.3"
        if x in (c - 1, c, c + 1) and y >= 2:                  # orphrey column
            return "gold.3" if x == c else "gold.2"
        # the knights' bell emblem, left half scraped off (gold outline right half, scratches left)
        ex, ey = c - 5, 2
        bell = {(2, 0), (3, 0), (1, 1), (4, 1), (1, 2), (4, 2), (0, 3), (5, 3), (0, 4), (1, 4), (2, 4), (3, 4), (4, 4), (5, 4)}
        lx, ly = x - ex, y - ey
        if (lx, ly) in bell:
            return "gold.3" if lx >= 3 else ("vio.1" if (lx + ly) % 2 else None)
        if 0 <= lx <= 2 and 0 <= ly <= 4 and (lx + ly) % 3 == 0:
            return "ink.3"                                      # scratch marks
        return "vio.1" if (x % 4 == 1 and y > 1) else None

    def cassock(x, y, w, h):
        c = w // 2
        if x == c:
            return "gold.2" if y % 2 else "gold.3"
        return folds("ink.1", 3)(x, y, w, h)

    def cape_paint(face, x, y, w, h):
        if face in ("south", "north", "east", "west"):
            if face == "south" and (x in (0, w - 1) or y == h - 1):
                return "gold.3"
            if face in ("east", "west") and face != "north":
                return "gold.2"
            if face == "south":
                return "ink.2" if x % 3 == 0 else "ink.3"
            return "vio.1"                                       # violet lining (front face of the cape)
        return shade(BLACK)(face, x, y, w, h)

    def extra(b):
        # stole ends below the chasuble, gold-fringed
        for i, x in enumerate((5.0, 9.6)):
            b.box((x, 6.0, 2.4), (x + 1.4, 14.8, 2.9), faces(flat("vio.2"),
                                                            north=lambda X, Y, W, H: "gold.3" if Y >= H - 1 else (
                                                                "vio.3" if Y == 0 else None)),
                  name=f"stole{i}", key="stole")
        # gold shoulder clasps holding the cape
        for i, x in enumerate((1.0, 13.6)):
            b.box((x, 22.6, 10.6), (x + 1.4, 24.0, 12.4), shade(GOLD), name=f"clasp{i}", key="clasp")
        # a cord with a small bell at the belt (the bell he would not let ring)
        b.box((11.6, 8.8, 2.4), (12.2, 13.2, 3.0), flat("gold.2"), name="cord")
        b.box((11.0, 7.0, 1.8), (12.8, 9.0, 3.6), shade(GOLD), name="belt_bell")

    def sash(face, x, y, w, h):
        return shade(["ink.0", "ink.1", "ink.2", "gold.2"])(face, x, y, w, h)
    return robe("serban_vestment", "archbishop serban vestments: violet chasuble with gold orphreys, scraped bell "
                "emblem, black cassock, violet stole, long gold-edged black cape", VIO,
                mantle_front=chasuble, mantle_back=lambda x, y, w, h: "gold.3" if y == 0 else None,
                mantle_side=lambda x, y, w, h: "gold.3" if y in (0, h - 1) else None,
                skirt_front=cassock, hem=0.3, wide_skirt=True, sash=sash, cape=(cape_paint, 0.4), extra=extra,
                tex=128, skirt_cloth=BLACK, cuff=GOLD, mantle_pad=0.7)


def hush_tunic():
    """Belfry crossbowman: a black tunic over the torso only (the arms stay free for the crossbow) and a short
    studded shoulder mantle."""
    b = Body("hush_tunic", pal(), "hush crossbowman tunic: black torso tunic, violet sash, studded shoulder mantle")
    b.pose("main")

    def front(x, y, w, h):
        if x == w // 2:
            return "ink.1"
        return None
    b.box((3.4, 9.0, 4.2), (12.6, 24.4, 11.8), faces(shade(BLACK), north=front, south=folds("ink.1", 3)), name="tunic")
    b.box((3.2, 12.0, 4.0), (12.8, 13.4, 12.0), shade(VIO), name="sash")

    def studs(x, y, w, h):
        return "steel.2" if y == 1 and x % 3 == 1 else None
    b.box((-0.4, 21.2, 3.6), (16.4, 24.8, 12.4), faces(shade(BLACK), sides=studs), name="mantle")
    return b


def hush_quiver():
    """Black bolt case slung on the back; the bolt shafts carry little rolled paper slips (blank)."""
    b = Body("hush_quiver", pal(), "hush crossbowman quiver: black bolt case, bolts wrapped in blank paper slips")
    b.pose("main")
    b.box((6, 2, 7), (10, 13, 10), faces(shade(BLACK), sides=lambda x, y, w, h: "steel.1" if y in (2, h - 3) else None),
          rot=("z", -22.5, (8, 7, 8.5)), name="case")
    for i, x in enumerate((6.6, 8.0, 9.4)):
        b.box((x - 0.25, 13, 8.2), (x + 0.25, 16.0, 8.7), flat("wood.2"), rot=("z", -22.5, (8, 7, 8.5)),
              name=f"shaft{i}", key="shaft")
        b.box((x - 0.5, 13.6 + i * 0.4, 8.0), (x + 0.5, 14.6 + i * 0.4, 8.9), flat("dye_linen.3"),
              rot=("z", -22.5, (8, 7, 8.5)), name=f"slip{i}", key="slip")
    return b


def serban_rose():
    """A broken rose window floating behind the archbishop's shoulders: violet and magenta glass in black iron
    tracery (lit from inside - the boss's one glowing accent), a wedge missing at the lower right, two shards drifting
    beside the gap. Vertical disc in the XY plane, 26 units across."""
    b = Body("serban_rose", pal(), "serban rose window: broken violet-magenta glass in black tracery, glowing", tex=64)
    b.pose("main")
    import math
    R = 12.0

    def glass(x, y, w, h):                                     # 24 x 24 disc, cut-out outside the circle
        cx, cy = (w - 1) / 2, (h - 1) / 2
        dx, dy = x - cx, y - cy
        r = math.hypot(dx, dy)
        if r > 11.6:
            return None
        a = (math.degrees(math.atan2(dy, dx)) + 360) % 360
        if 20 < a < 62 and r > 4.5:                            # the broken wedge (lower right seen from the front)
            return None
        if r < 2.2:
            return "gold.3" if r < 1.2 else "ink.1"           # boss of the window
        if 6.0 <= r < 7.0 or 10.6 <= r:
            return "ink.1"                                     # tracery rings
        petal = int(a // 30)
        if abs(a - (petal * 30 + 15)) < 2.5:
            return "ink.1"                                     # spokes
        if r < 6.0:
            return "mythic.2" if petal % 2 else "vio.3"
        return "vio.2" if petal % 2 else "mythic.1"
    b.box((8 - R, 8 - R, 7.6), (8 + R, 8 + R, 8.4), lambda face, x, y, w, h: glass(x, y, w, h),
          faces=("north", "south"), glow=15, name="glass")
    # iron rim segments (octagon) for depth
    seg = shade(IRON)
    for i, (x0, y0, x1, y1) in enumerate(((3.4, 19.4, 12.6, 20.6), (3.4, -4.6, 12.6, -3.4),
                                          (-4.6, 3.4, -3.4, 12.6), (19.4, 3.4, 20.6, 12.6))):
        b.box((x0, y0, 7.2), (x1, y1, 8.8), seg, name=f"rim{i}", key="rim" + ("h" if i < 2 else "v"))
    for i, (ang, cx, cy) in enumerate(((45, 8 - 8.3, 8 + 8.3), (-45, 8 + 8.3, 8 + 8.3), (-45, 8 - 8.3, 8 - 8.3))):
        b.box((cx - 3.4, cy - 0.6, 7.2), (cx + 3.4, cy + 0.6, 8.8), seg, rot=("z", ang, (cx, cy, 8)), name=f"rimd{i}",
              key="rimd")
    # drifting shards beside the gap (lower right seen from the front = model -x, -y)
    b.box((-3.0, -1.5, 7.7), (-0.6, 0.9, 8.3), flat("mythic.1"), rot=("z", 22.5, (-1.8, -0.3, 8)), glow=15, name="shard0")
    b.box((-5.2, 1.8, 7.8), (-3.6, 3.4, 8.2), flat("vio.2"), rot=("z", -22.5, (-4.4, 2.6, 8)), glow=15, name="shard1")
    return b


# ============================================================================================ piglin shells (S)
def executioner_shell():
    s = Shell("hush_executioner", "Hush executioner (piglin brute): black leather vest laced up the front, bare arms\n"
              "wrapped in linen bandages, black leather gloves, black trousers, heavy iron-capped boots.")
    V = ["ink.1", "ink.2", "ink.3", "ink.4"]
    SK = ["skin_b.0", "skin_b.1", "skin_b.2"]

    def vest_front(x, y, w, h):                                  # 8 x 12
        if y == 0:
            return "skin_b.1" if x in (3, 4) else "ink.4"
        if y in (9, 10):
            if x in (3, 4):
                return "steel.3" if y == 9 else "steel.1"       # buckle
            return "leather.1" if y == 9 else "leather.0"
        if x in (3, 4) and y < 9:
            return "parch.2" if (x + y) % 2 == 0 else "ink.1"  # cross lacing
        if y == 11:
            return "ink.1"
        return "ink.3" if x in (1, 6) else "ink.2"
    s.face("humanoid", "body", "front", vest_front)
    s.face("humanoid", "body", "back", lambda x, y, w, h: ("leather.1" if y == 9 else "leather.0") if y in (9, 10)
           else ("ink.1" if x in (3, 4) and 1 <= y <= 8 else ("ink.4" if y == 0 else "ink.2")))
    for f in ("right", "left"):
        s.face("humanoid", "body", f, lambda x, y, w, h: ("leather.1" if y == 9 else "leather.0") if y in (9, 10)
               else ("ink.4" if y == 0 else "ink.2"))
    s.face("humanoid", "body", "top", lambda x, y, w, h: "ink.4")
    s.face("humanoid", "body", "bottom", lambda x, y, w, h: "ink.1")

    def arm(x, y, w, h):                                         # 4 x 12
        if y <= 3:
            return SK[2] if y == 0 else SK[1]
        if y <= 8:
            return "dye_linen.1" if (x + y) % 3 == 0 else ("dye_linen.3" if y == 4 else "dye_linen.2")
        if y == 9:
            return "ink.4"
        return "ink.2" if y < 11 else "ink.1"
    for f in ("front", "back", "right", "left"):
        s.face("humanoid", "arm", f, arm)
    s.face("humanoid", "arm", "top", lambda x, y, w, h: SK[2])
    s.face("humanoid", "arm", "bottom", lambda x, y, w, h: "ink.2")

    def boot(x, y, w, h):
        if y < 6:
            return None
        if y == 6:
            return "ink.4"
        if y >= 10:
            return "steel.1" if y == 10 else "steel.0"          # iron toe cap / sole
        return "ink.2" if x % 3 else "ink.3"
    for f in ("front", "back", "right", "left"):
        s.face("humanoid", "leg", f, boot)
    s.face("humanoid", "leg", "bottom", lambda x, y, w, h: "steel.0")

    def trousers(x, y, w, h):
        if y == 4 and x in (1, 2):
            return "ink.3"                                       # knee patch edge
        return "steel.0" if x % 2 else "ink.3"
    for f in ("front", "back", "right", "left"):
        s.face("humanoid_leggings", "leg", f, trousers)
    s.face("humanoid_leggings", "leg", "bottom", lambda x, y, w, h: "ink.2")
    for f in ("front", "back", "right", "left"):
        s.face("humanoid_leggings", "body", f, lambda x, y, w, h: "ink.3" if y >= 8 else None)
    return s


def vanguard_shell():
    s = Shell("hush_vanguard", "Hush vanguard (piglin brute): the silent knights' plate blackened, gold oath lines\n"
              "engraved over it, a gold-outlined bell on the chest, gauntlets and sabatons; a violet cult cloak\n"
              "(wings) with a gold edge.")

    def plate(x, y, w, h, gold_rows=()):
        if y in gold_rows:
            return "gold.3" if x % 2 else "gold.2"
        if y % 4 == 0:
            return "steel.1"                                     # lit plate edge
        if y % 4 == 3:
            return "ink.1"
        return "ink.3" if x % 4 == 0 else "ink.2"

    def chest(x, y, w, h):                                       # gold outline bell on the breastplate
        bell = {(3, 1), (4, 1), (2, 2), (5, 2), (2, 3), (5, 3), (1, 4), (6, 4), (1, 5), (2, 5), (3, 5), (4, 5),
                (5, 5), (6, 5)}
        if (x, y) in bell:
            return "gold.3"
        if (x, y) in ((3, 6), (4, 6)):
            return "gold.2"
        if y in (9, 10):
            return "vio.2" if y == 9 else "vio.1"                # cult sash
        return plate(x, y, w, h)
    s.face("humanoid", "body", "front", chest)
    s.face("humanoid", "body", "back", lambda x, y, w, h: ("vio.2" if y == 9 else "vio.1") if y in (9, 10)
           else plate(x, y, w, h))
    for f in ("right", "left"):
        s.face("humanoid", "body", f, lambda x, y, w, h: ("vio.2" if y == 9 else "vio.1") if y in (9, 10)
               else plate(x, y, w, h))
    s.face("humanoid", "body", "top", lambda x, y, w, h: "steel.1")
    s.face("humanoid", "body", "bottom", lambda x, y, w, h: "ink.1")

    def arm(x, y, w, h):
        if y <= 3:
            return "gold.3" if y == 3 else ("steel.1" if y == 0 else "ink.2")   # pauldron with gold rim
        if y >= 9:
            return "gold.2" if y == 9 else ("ink.3" if x % 2 else "ink.2")      # gauntlet
        return plate(x, y, w, h)
    for f in ("front", "back", "right", "left"):
        s.face("humanoid", "arm", f, arm)
    s.face("humanoid", "arm", "top", lambda x, y, w, h: "steel.1")
    s.face("humanoid", "arm", "bottom", lambda x, y, w, h: "ink.2")

    def sabaton(x, y, w, h):
        if y < 7:
            return None
        if y == 7:
            return "gold.2"
        return "steel.1" if y == 8 else ("ink.3" if x % 2 else "ink.2")
    for f in ("front", "back", "right", "left"):
        s.face("humanoid", "leg", f, sabaton)
    s.face("humanoid", "leg", "bottom", lambda x, y, w, h: "ink.1")

    def cuisse(x, y, w, h):
        if y in (4, 5):
            return "gold.3" if y == 4 else "steel.1"             # knee cop
        return plate(x, y, w, h)
    for f in ("front", "back", "right", "left"):
        s.face("humanoid_leggings", "leg", f, cuisse)
    s.face("humanoid_leggings", "leg", "bottom", lambda x, y, w, h: "ink.1")
    for f in ("front", "back", "right", "left"):
        s.face("humanoid_leggings", "body", f, lambda x, y, w, h: plate(x, y, w, h) if y >= 8 else None)

    def cloak(x, y, w, h):
        if x == w - 1 or y == h - 1:
            return "gold.3"
        if y == 0:
            return "vio.3"
        return "vio.1" if x % 3 == 0 else "vio.2"
    s.wings(cloak, front=lambda x, y, w, h: "vio.0" if x % 3 else "vio.1")
    return s


# ============================================================================================ hand models
def hands():
    import mob_bodies_2_hands as h2
    Hand = h2.Hand
    out = []
    keys = {"L": "leather.3", "M": "leather.2", "N": "leather.1", "R": "hp.2", "r": "hp.1", "k": "ink.3",
            "s": "steel.2", "S": "steel.3"}
    out.append(Hand("flagellant_scourge", [
        "................",
        "......r.........",
        ".....rN...r.....",
        ".....N...rN.....",
        "....N....N......",
        "....N...N...r...",
        "...N...N...rN...",
        "...N..N...N.....",
        "..sS.N...N......",
        "..sSN..NN.......",
        ".kSkkNN.........",
        ".kkk............",
        "kMk.............",
        "kLk.............",
        "MLk.............",
        "kk..............",
    ], keys, "Zealot flagellant's scourge: a short black leather grip with an iron ring, three knotted thongs\n"
             "tipped red. Carrier iron_axe (vindicators only draw it while attacking)."))
    keys = {"g": "gold.4", "G": "gold.3", "H": "gold.2", "w": "ink.3", "W": "ink.2"}
    out.append(Hand("cantor_baton", [
        "................",
        "............gG..",
        "...........gGGH.",
        "...........GGHH.",
        "............HH..",
        "...........w....",
        "..........w.....",
        ".........w......",
        "........w.......",
        ".......w........",
        "......W.........",
        ".....W..........",
        "....GW..........",
        "...WG...........",
        "..WW............",
        "................",
    ], keys, "Grand cantor's baton: a thin black rod with a gold collar at the grip and a small gold bell at\n"
             "the tip (no clapper). Carrier stick."))
    keys = {"g": "gold.4", "G": "gold.3", "H": "gold.2", "h": "gold.1", "v": "vio.3", "V": "vio.2", "w": "ink.3",
            "W": "ink.2"}
    out.append(Hand("serban_crozier", [
        ".........gGGG...",
        "........gGHHHG..",
        "........GH..hG..",
        "...........gGH..",
        "..........gGHh..",
        ".........gGGHHh.",
        ".........GvVVHh.",
        "..........HHHh..",
        ".........wH.....",
        "........wW......",
        ".......wW.......",
        "......wW........",
        ".....wW.........",
        "....wW..........",
        "...wW...........",
        "..WW............",
    ], keys, "Archbishop Serban's crozier: a gold crook over a bell-shaped knop with a violet band, a black\n"
             "staff. Carrier stick (evokers draw it while casting)."))
    return out


def all_heads():
    return [zealot_hood(), bell_thief_hood(), cantor_mask(), cantor_mask("grand_cantor_head", crown=True),
            serban_mitre(), hush_kettle_hat(), executioner_hood(), vanguard_helm()]


def all_parts():
    return [zealot_robe(), zealot_robe("flagellant_robe", flagellant=True), bell_thief_cloak(), cantor_robe(),
            cantor_robe("grand_cantor_robe", grand=True), serban_vestment(), serban_rose(), hush_tunic(),
            hush_quiver()]


def all_shells():
    return [executioner_shell(), vanguard_shell()]
