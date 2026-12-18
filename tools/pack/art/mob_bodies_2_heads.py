"""3D heads of mob bodies batch 2 (docs/modules/mob_bodies.md §5.3 유리 사구, §5.4 침묵의 설원).

Worn in the mob's head slot as ``{material: paper, model: mob_body/<name>}`` (the existing content key: a carrier
with item_model, no equippable asset - CustomHeadLayer draws the item's 'head' display context).

Scale: display head 2.0, the hero-helm convention (armor_hero_helms.py): 1 model unit = 0.625 x 2 = 1.25 mob px,
the texel size of the +1.0 armor shell, so a head reads at the same texel density as the S skins worn under it.
Model centre (8, 8, 8) = the head item anchor:
  zombie / husk / skeleton (default transforms): head 4.8..11.2 on every axis, neck at y 4.8.
  zombie_villager (VillagerRenderer.CUSTOM_HEAD_TRANSFORMS yOffset -0.1171875): the anchor sits 1.875 px above
    the 10 px villager head's centre, so the head spans y 3.3..11.3 (x, z 4.8..11.2) and the nose
    x 7.2..8.8, y 2.5..5.7, z 3.2..4.8.
The body's chest armor layer (+1.0) tops out at y 5.6 and spans x 4..12, z 5.6..10.4.
Model north (-z) = the face, east (+x) = the wearer's right (north face column 0 = wearer's right).

Light: top faces lit, undersides dark; side faces lit on the upper edge, shaded on the lower edge; rime only on
upward ledges. Glow (light_emission) only for the one accent a rank allows (boss: Orvin's eye slit).
"""
from __future__ import annotations

import math

from wb_model import Model

HEAD_DISPLAY = {
    "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [2, 2, 2]},
    "gui": {"rotation": [30, 225, 0], "translation": [0, -1.5, 0], "scale": [0.7, 0.7, 0.7]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
}


# ---------------------------------------------------------------------------- face painter (hero-helm style)
class Face:
    """w x h grid of palette refs (None = transparent), rows top -> bottom as seen from outside."""

    def __init__(self, w, h, fill=None):
        self.w, self.h = w, h
        self.g = [[fill] * w for _ in range(h)]

    def __call__(self, w, h):
        assert (w, h) == (self.w, self.h), f"face is {self.w}x{self.h}, box face needs {w}x{h}"
        return [list(r) for r in self.g]


def drawn(rows, keys):
    rows = [r.strip() for r in rows.strip("\n").split("\n")]
    rows = [r for r in rows if r]
    f = Face(len(rows[0]), len(rows))
    for y, r in enumerate(rows):
        assert len(r) == f.w, (r, f.w, rows)
        for x, c in enumerate(r):
            f.g[y][x] = None if c in "._" else keys[c]
    return f


def solid(w, h, ref):
    return Face(w, h, ref)


def ring(w, d, edge, fill=None):
    """Top/bottom face of a hollow ring: a 1-texel frame of `edge`, inside `fill` (None = see-through)."""
    f = Face(w, d, fill)
    for x in range(w):
        f.g[0][x] = f.g[d - 1][x] = edge
    for y in range(d):
        f.g[y][0] = f.g[y][w - 1] = edge
    return f


def K(*maps):
    out = {"k": "ink.0", "o": "ink.1", "i": "ink.2"}
    for m in maps:
        out.update(m)
    return out


# ---------------------------------------------------------------------------- palettes
STEEL = {"w": "frost.2", "1": "steel.3", "2": "steel.2", "3": "steel.1", "4": "steel.0", "x": "frost.1",
         "z": "frost.0"}
KING = {"w": "frost.2", "1": "steel.2", "2": "steel.1", "3": "steel.0", "4": "ink.1", "x": "frost.1",
        "z": "frost.0"}                             # Orvin: the same plate a full step darker (king's steel)
ICE = {"I": "frost.2", "J": "frost.1", "L": "cyan.3", "M": "cyan.2", "W": "physical.2"}
NAVY = {"a": "dye_indigo.3", "b": "dye_indigo.2", "c": "dye_indigo.1", "d": "dye_indigo.0"}
GOLD = {"G": "gold.4", "H": "gold.3", "E": "gold.2"}
LINEN = {"p": "dye_linen.3", "q": "dye_linen.2", "r": "dye_linen.1", "s": "dye_linen.0"}
SAND = {"A": "parch.4", "B": "parch.3", "C": "parch.2", "D": "parch.1", "F": "dye_ochre.1"}
BRASS = {"G": "bronze.3", "H": "bronze.2", "E": "bronze.1", "N": "bronze.0"}
GLASS = {"L": "cyan.4", "M": "cyan.3", "W": "physical.2", "V": "cyan.2"}


# ============================================================================ the silenced bell (hushed knight)
def _bell_helm(m, k, *, top_frost=True):
    """The Bellwarden great helm worn by the hushed knights: a bell from lip to crown - a lip flaring in two
    rings over the gorget (the brief: 종 입술이 목 가리개), an 8-wide lower waist, a 7-wide upper waist set in
    half a unit (its overhang shades the one eye slit below it), a 6-wide shoulder and a 4-wide crown: the
    10-9-8-7-6-4 taper is what makes it a bell and not a stepped can. A riveted rib runs from the slit up to
    the shoulder (one projection ABOVE the slit only - between two holes it reads as a nose). Unlike the
    players' bell helm (armor_hero_helms.heavy_cantor: bronze, hanging loop, T slit) this one is all cold
    steel, has no loop - a rime crust sits where it would hang - and its lip hangs low like a skirt. Snow
    (rime) only in patches on upward ledges: full white rings read as trays in the first preview.

    East face column 0 = the back edge, west face column 0 = the front edge (wb_model face corners)."""
    # lower waist 8 x 4: the slit is its top row, just under the upper waist's overhang
    m.add((4, 5, 4), (12, 9, 12), name="waist_low",
          faces={"north": drawn("""
                    kkkkkkkk
                    32222223
                    32222223
                    43333334
                 """, k),
                 "east": drawn("""
                    3333333o
                    32222222
                    33222222
                    44333333
                 """, k),
                 "west": drawn("""
                    o3333333
                    22222223
                    22222233
                    33333344
                 """, k),
                 "south": drawn("""
                    33333333
                    32222223
                    33222233
                    44333344
                 """, k),
                 "up": drawn("""
                    w111111w
                    11111111
                    11111111
                    11111111
                    11111111
                    11111111
                    11111111
                    1w11111w
                 """, k), "down": "skip"})
    # upper waist 7 x 4, set in 0.5
    m.add((4.5, 9, 4.5), (11.5, 13, 11.5), name="waist_up",
          faces={"north": drawn("""
                    2111112
                    3222223
                    3222223
                    4333334
                 """, k),
                 "east": drawn("""
                    2111112
                    3222222
                    3322222
                    4333333
                 """, k),
                 "west": drawn("""
                    2111112
                    2222223
                    2222233
                    3333334
                 """, k),
                 "south": drawn("""
                    2111112
                    3222223
                    3322233
                    4333334
                 """, k), "up": solid(7, 7, k["1"]), "down": "skip"})
    # shoulder 6 x 1 x 6, rime in patches
    m.add((5, 13, 5), (11, 14, 11), name="shoulder",
          faces={"north": drawn("1w1112", k), "south": drawn("222223", k), "east": drawn("211112", k),
                 "west": drawn("21111w", k), "down": "skip",
                 "up": drawn("""
                    1ww111
                    w11112
                    111112
                    111122
                    211122
                    122222
                 """, k)})
    # crown 4 x 1 x 4, a rime crust heaped a little off-centre (where a loop would hang)
    m.add((6, 14, 6), (10, 15, 10), name="crown",
          faces={"north": drawn("1ww1", k), "south": drawn("2222", k), "east": drawn("2112", k),
                 "west": drawn("21w1", k), "down": "skip",
                 "up": drawn("1ww1\nwww1\n1w11\n1112", k)})
    if top_frost:
        m.add((6.5, 15, 6.5), (8.5, 15.5, 8.5), name="rime_crust",
              faces={"north": drawn("ww", k), "east": drawn("xx", k), "west": drawn("ww", k),
                     "south": drawn("xx", k), "up": drawn("ww\nwx", k), "down": "skip"})
    # rib: riveted ridge on the upper waist, from the slit to the shoulder (0.5 proud)
    m.add((7.5, 9, 4), (8.5, 13, 4.5), name="rib",
          faces={"north": drawn("1\nw\n2\n3", k), "east": drawn("2\n2\n3\n4", k), "west": drawn("2\n2\n3\n4", k),
                 "up": drawn("w", k), "down": drawn("4", k)})
    # lip ring 1: 9 x 1 x 9, 0.5 proud, the sound bow (thickest metal)
    edge = drawn("322222223", k)
    m.add((3.5, 4, 3.5), (12.5, 5, 12.5), name="sound_bow",
          faces={"north": edge, "south": drawn("333333333", k), "east": edge, "west": edge,
                 "up": ring(9, 9, k["1"]), "down": ring(9, 9, k["4"])})
    m.boxes[-1].faces["up"].g[0][2] = k["w"]
    m.boxes[-1].faces["up"].g[0][6] = k["w"]
    # lip ring 2: the flare hanging over the gorget, 10 x 1.5 x 10, dark underside
    m.add((3, 2.5, 3), (13, 4, 13), name="lip",
          faces={"north": drawn("3333333333\n4444444444", k), "south": drawn("3333333333\n4444444444", k),
                 "east": drawn("3333333333\n4444444444", k), "west": drawn("3333333333\n4444444444", k),
                 "up": ring(10, 10, k["2"]), "down": ring(10, 10, k["4"])})


def hushed_knight_helm():
    k = K(STEEL)
    m = Model("mob_body/hushed_knight_helm")
    _bell_helm(m, k)
    m.display = HEAD_DISPLAY
    return m, ("Hushed knight: Bellwarden great helm shaped like a tall steel bell - straight waist, one rimed "
               "shoulder step, low crown with a rime crust where a loop would hang, a riveted rib above one "
               "narrow eye slit, and a lip flaring in two rings over the gorget. No bronze, no loop (the players' "
               "bell helm has both).")


def hushed_captain_helm():
    """Captain = the knight's helm + a frozen horsehair crest: a navy-black plume rising from a steel socket on
    the crown and sweeping back over the shoulder in one long frozen tail (rime on its upper edge, icicle
    points along the lower edge) - the elite's 'one bigger mass'. Two units wide: one unit read as a wire
    handle in the first preview. 16 m read: a bell with a long tail."""
    k = K(STEEL, NAVY)
    m = Model("mob_body/hushed_captain_helm")
    _bell_helm(m, k, top_frost=False)
    # plume: 2 wide, sits on the crown and rises 3, its front edge over the brow, rimed along the top; it is
    # one mass with the tail (an arch with daylight under it read as a teapot handle in the second preview)
    m.add((7, 15, 5), (9, 18, 12), name="plume",
          faces={"north": drawn("ww\nab\nbc", k),
                 "east": drawn("""
                    wwxwwwx
                    aabbbab
                    cbbcbbc
                 """, k),
                 "west": drawn("""
                    xwwwxww
                    babbbaa
                    cbbcbbc
                 """, k),
                 "up": drawn("ww\nwx\nww\nxw\nww\nwx\nww", k),
                 "down": drawn("cc\ndc\ncc\ncd\ncc\ndc\ncc", k), "south": "skip"})
    m.add((7, 12, 10), (9, 15, 12), name="plume_root",       # hair laid over the back of the crown
          faces={"east": drawn("bb\ncb\ncc", k), "west": drawn("bb\nbc\ncc", k), "down": drawn("dd\ndd", k),
                 "north": "skip", "south": "skip", "up": "skip"})
    # tail: falls from the back of the plume down the back of the helm (frozen stiff: a slab stepping out)
    tail = """
        ab
        bb
        ba
        bc
        cb
        bb
        cb
        cc
        dc
    """
    m.add((7, 8, 12), (9, 18, 14), name="tail_upper",
          faces={"south": drawn("wx\n" + tail, k), "east": drawn("ww\n" + tail, k),
                 "west": drawn("ww\n" + tail.replace("ab", "ba"), k),
                 "down": drawn("dd\ndd", k), "up": drawn("ww\nwx", k), "north": "skip"})
    m.add((7.25, 3, 13.5), (8.75, 8, 14.5), name="tail_lower",
          faces={"south": drawn("bc\ncb\ncc\ndc\nd.", k), "east": drawn("b\nc\nc\nd\nd", k),
                 "west": drawn("c\nb\nc\nc\nd", k), "up": "skip", "down": drawn("dd", k), "north": "skip"})
    # icicles under the tail's step and its foot
    for nm, frm, to in (("icicle_a", (7.25, 7, 12.25), (8, 8, 13)), ("icicle_b", (8.25, 6.5, 12.5), (8.75, 8, 13)),
                        ("icicle_c", (7.5, 2, 13.75), (8.25, 3, 14.25))):
        m.add(frm, to, name=nm, faces={"south": drawn("x" if to[1] - frm[1] <= 1 else "x\nz", k),
                                       "east": drawn("z" if to[1] - frm[1] <= 1 else "z\nz", k),
                                       "west": drawn("x" if to[1] - frm[1] <= 1 else "x\nx", k),
                                       "north": "skip", "up": "skip", "down": drawn("z", k)})
    m.display = HEAD_DISPLAY
    return m, ("Hushed captain: the knight's bell helm plus a frozen navy horsehair crest - a plume on a steel "
               "socket that sweeps back over the crown and falls stiff down the back past the lip, rime on top, "
               "icicles below.")


def _crystal(m, k, nm, base, w, h, tip_h, rot=None):
    """An ice shard: a w x w prism (lit I top rows -> J -> cyan L/M at its foot) capped by a half-width tip, so it
    ends in a point (one-unit sticks read as a bucket of straws in the first preview)."""
    x0, y0, z0 = base
    rows = []
    for yy in range(int(h)):
        t = yy / max(1, h - 1)
        rows.append(("J" if t < 0.4 else ("L" if t < 0.8 else "M")))
    face = lambda first: drawn("\n".join((first + r * (w - 1)) if w > 1 else r for r in rows), k)  # noqa: E731
    m.add((x0, y0, z0), (x0 + w, y0 + h, z0 + w), name=nm, rot=rot,
          faces={"north": face("I"), "west": face("I"), "south": face("J"), "east": face("J"),
                 "up": solid(int(w), int(w), "frost.2"), "down": "skip"})
    tw = w / 2
    tx, tz = x0 + (w - tw) / 2, z0 + (w - tw) / 2
    lit = drawn("\n".join(["I"] + ["J"] * (int(round(tip_h)) - 1)), k)
    dim = drawn("\n".join(["J"] * int(round(tip_h))), k)
    m.add((tx, y0 + h, tz), (tx + tw, y0 + h + tip_h, tz + tw), name=nm + "_tip", rot=rot,
          faces={"north": lit, "west": lit, "south": dim, "east": dim, "up": drawn("I", k), "down": "skip"})


def orvin_helm():
    """Silent King Orvin: the same Bellwarden bell, a step darker (king's steel), under a crown of ice - a gold
    circlet round the bell's shoulder and from it seven pointed ice shards rising unevenly (tallest over the
    brow, a heavier cluster on the wearer's right where the shoulder ice grows), and a cold blue light in the
    eye slit (light_emission 15: the boss's one glowing accent). 16 m read: a dark bell crowned with ice."""
    k = K(KING, ICE, GOLD)
    m = Model("mob_body/orvin_helm")
    _bell_helm(m, k, top_frost=False)
    # the slit glows: a plate just in front of the slit row
    m.add((4, 8, 3.95), (12, 9, 4), name="eye_glow", emission=15, shade=False,
          faces={"north": drawn("kLJJJJLk", k)})
    m.add((4.5, 13, 4.5), (11.5, 14, 11.5), name="circlet",
          faces={"north": drawn("HGHHHGH", k), "south": drawn("EHHHHHE", k), "east": drawn("HHGHHHE", k),
                 "west": drawn("EHHHGHH", k), "up": ring(7, 7, "gold.4"), "down": ring(7, 7, "gold.2")})
    # crystals stand on the circlet (y 14) so the gold band shows whole under them; only the outer ones lean
    _crystal(m, k, "ice_brow", (7, 14, 4.5), 2, 4, 2)
    _crystal(m, k, "ice_r1", (9.5, 14, 4.75), 2, 2, 1, rot=("z", -22.5, (10.5, 14, 5.5)))
    _crystal(m, k, "ice_r2", (9.75, 14, 7.25), 2, 3, 2, rot=("z", -22.5, (10.5, 14, 8.5)))
    _crystal(m, k, "ice_r3", (8.5, 14, 9.5), 2, 2, 1, rot=("x", 22.5, (9.5, 14, 10.5)))
    _crystal(m, k, "ice_l1", (4.75, 14, 4.75), 2, 2, 1, rot=("z", 22.5, (5.5, 14, 5.5)))
    _crystal(m, k, "ice_l2", (4.5, 14, 7.75), 2, 2, 1, rot=("z", 22.5, (5.5, 14, 9)))
    _crystal(m, k, "ice_back", (6, 14, 9.5), 2, 1, 1, rot=("x", 22.5, (7, 14, 10.5)))
    m.display = HEAD_DISPLAY
    return m, ("Silent King Orvin: the hushed knights' bell helm in darker king's steel, a gold circlet on the "
               "bell's shoulder with seven uneven pointed ice shards rising from it (tallest over the brow, "
               "heavier on the right), cold blue light in the eye slit (the boss's one glow).")


# ============================================================================ shared cloth helpers
def wrapped(w, h, lit, base, shade, phase=0, holes=()):
    """Wound cloth: 4-texel turns sloping 1 down per 2 across (the armor_worn.wraps rhythm, which reads as
    wrapping in game where a 45-degree line breaks into gravel), lit upper edge, shaded tuck. `holes`: (x, y)
    cells left see-through."""
    seq = (lit, base, base, shade)
    f = Face(w, h)
    for y in range(h):
        for x in range(w):
            f.g[y][x] = seq[(x // 2 + y + phase) % 4]
    for x, y in holes:
        f.g[y][x] = None
    return f


def over(face, rows, keys, x0=0, y0=0):
    """Overlay hand-drawn rows on a face: '.' keeps, '_' clears."""
    rows = [r.strip() for r in rows.strip("\n").split("\n") if r.strip()]
    for dy, r in enumerate(rows):
        for dx, c in enumerate(r):
            if c == ".":
                continue
            face.g[y0 + dy][x0 + dx] = None if c == "_" else keys[c]
    return face


# ============================================================================ dune ghoul: sand wrap hood
def sand_wrap_hood():
    """Dune ghoul (and the waterbearer variant): bleached linen wound round the whole head and face, one narrow
    gap left at the eyes with a faint sea-glass glow inside (the brief: 눈 틈 옅은 청록 빛). Silhouette: the
    winding stands proud of the skull, a slack turn sags under the jaw, a loose end flaps out from the wearer's
    left temple and a long tail of linen falls from the back of the head to the shoulder blades; sand is ground into
    the crown (the ghouls crawl out of the dunes - a sandstone lump there read as a loaf in the preview). No glass on the head - the shards are
    on the shoulders (skin), so the head stays cloth."""
    k = K(LINEN, SAND, {"L": "cyan.3", "M": "cyan.4"})
    m = Model("mob_body/sand_wrap_hood")
    P, Q, R, S = "dye_linen.3", "dye_linen.2", "dye_linen.1", "dye_linen.0"
    north = wrapped(8, 8, P, Q, R, phase=1)
    over(north, """
        ........
        ........
        ........
        oooooooo
        oMoooLoo
        ........
        ........
        ........
    """, k)
    m.add((4, 4, 4), (12, 12, 12), name="wrap",
          faces={"north": north, "south": wrapped(8, 8, Q, Q, R, phase=3), "east": wrapped(8, 8, P, Q, R, phase=2),
                 "west": wrapped(8, 8, P, Q, R, phase=0), "up": over(wrapped(8, 8, P, P, Q, phase=1), """
                    ....BC..
                    ...BCCB.
                    ....BC..
                    .....B..
                    ........
                    ........
                    ........
                    ........
                 """, k), "down": "skip"})
    # the turn above the eyes stands proud (brow band), the slack turn under the jaw sags forward
    m.add((3.75, 9, 3.5), (12.25, 10, 4), name="brow_turn",
          faces={"north": drawn("pqppqppqp", k),
                 "up": drawn("ppppppppp", k), "down": drawn("sssssssss", k), "east": drawn("q", k), "west": drawn("q", k)})
    m.add((5, 3.25, 3.25), (11, 4.75, 5), name="jaw_turn",
          faces={"north": drawn("qpqqpq\nrrsrrs", k), "down": drawn("ssssss\nssssss", k), "up": drawn("pppppp\nqqqqqq", k),
                 "east": drawn("qq\nrs", k), "west": drawn("qq\nsr", k), "south": "skip"})
    # loose end flapping out from the wearer's left temple (-x), tied off in a knot
    m.add((3, 8, 8), (4, 10, 9.5), name="knot",
          faces={"west": drawn("pq\nqr", k), "north": drawn("p\nr", k), "south": drawn("q\ns", k),
                 "up": drawn("p\np", k), "down": drawn("s\ns", k), "east": "skip"})
    m.add((2.25, 5, 8.5), (3.25, 8, 10.5), name="loose_end",
          faces={"west": drawn("pq\nqr\nr_", k), "east": drawn("qp\nrq\n_r", k), "north": drawn("q\nr\nr", k),
                 "south": drawn("q\nr\ns", k), "up": drawn("p\np", k), "down": drawn("s\ns", k)})
    # tail of linen down the back to the shoulder blades, ragged end
    tail = drawn("""
        pqpq
        qqrq
        qrqq
        rqqr
        qqrq
        rqsq
        qrqr
        r_s_
    """, k)
    m.add((6, 1, 12), (10, 9, 13), name="tail",
          faces={"south": tail, "north": drawn("ssss\n" * 7 + "s_s_", k), "east": drawn("q\nq\nr\nq\nr\nr\ns\ns", k),
                 "west": drawn("q\nr\nq\nr\nq\nr\ns\n_", k), "up": drawn("pppp", k), "down": drawn("s.s.".replace(".", "s"), k)})
    m.display = HEAD_DISPLAY
    return m, ("Dune ghoul: bleached linen wound round head and face, a faint sea-glass glow in the one eye gap, a "
               "proud brow turn and a slack jaw turn, a loose knotted end at the left temple, a long ragged tail "
               "down the back, sand ground into the crown.")


# ============================================================================ dune sniper: hood + goggles
def dune_sniper_head():
    """Dune sniper (skeleton): a sand-coloured hood pulled forward into a short peak, the lower face under a
    wound scarf, and brass-rimmed glass goggles over the eye sockets - two round lenses standing a unit proud
    that catch the sky (the accent: the whole lens face is sea glass with a white glint; a brass-ringed
    single glass texel read as an owl's pupil). A ragged tail falls behind (the ghillie wraps of the skin). 16 m read: a hooded head with two
    bright lenses."""
    k = K(SAND, BRASS, GLASS, {"Y": "dye_ochre.2", "Z": "dye_ochre.1", "X": "dye_ochre.0", "l": "leather.1"})
    m = Model("mob_body/dune_sniper_head")
    north = over(wrapped(8, 8, "dye_ochre.3", "dye_ochre.2", "dye_ochre.2", phase=2), """
        BBBBBBBB
        C______C
        C______C
        C______C
        C......C
        D......D
        D......D
        D......D
    """, k)
    side = drawn("""
        ABBBBBBB
        BBCBBBCB
        BBCBBBCB
        BCCBBCCB
        BCCBBCCB
        CCDCCCDC
        CDDCCDDC
        DDDDDDDD
    """, k)                                  # cloth hanging in vertical folds, darker toward the hem
    m.add((4, 4, 4), (12, 12, 12), name="hood",
          faces={"north": north, "south": side, "east": side, "west": side,
                 "up": drawn("AAAAAAAA\nAAAAAAAA\nABBBBBBA\nBBBBBBBB\nBBBCBBBB\nBBBCBBBB\nBCCCCCCB\nCCCCCCCC", k),
                 "down": "skip"})
    # the eye opening is dark inside the hood
    m.add((4.5, 8, 4.5), (11.5, 11, 4.75), name="shade", faces={"north": solid(7, 3, "ink.1")})
    # peak: pulled forward over the goggles
    m.add((4, 10.5, 2.5), (12, 11.5, 4), name="peak",
          faces={"north": drawn("ABBBBBBA", k), "up": drawn("AAAAAAAA\nBBBBBBBB", k), "down": drawn("kkkkkkkk\niiiiiiii", k),
                 "east": drawn("BC", k), "west": drawn("CB", k), "south": "skip"})
    # goggles: two lenses with brass rims, a bridge, a leather strap round the hood
    for nm, x0 in (("lens_r", 8.5), ("lens_l", 4.5)):
        m.add((x0, 8, 3), (x0 + 3, 11, 4), name=nm,
              faces={"north": drawn("WLL\nLMM\nMMV", k), "east": drawn("G\nH\nE", k), "west": drawn("G\nH\nE", k),
                     "up": drawn("GGG", k), "down": drawn("NNN", k), "south": "skip"})
    m.add((7.5, 9, 3.25), (8.5, 10, 3.75), name="bridge",
          faces={"north": drawn("H", k), "up": drawn("G", k), "down": drawn("N", k), "east": "skip", "west": "skip",
                 "south": "skip"})
    for nm, x0 in (("strap_r", 11.9), ("strap_l", 3.85)):
        m.add((x0, 8.75, 4), (x0 + 0.25, 9.75, 11.5), name=nm,
              faces={"east": solid(8, 1, "leather.1"), "west": solid(8, 1, "leather.1"), "up": "skip", "down": "skip",
                     "north": "skip", "south": "skip"})
    # a ragged tail behind (rag strips at the sides read as little legs in the preview)
    m.add((5, 2, 12), (11, 8, 13), name="tail",
          faces={"south": drawn("""
                    CBCCBC
                    CCDCCD
                    DCCDCC
                    CDCCDC
                    DCD_CD
                    D_D_D_
                 """, k), "east": drawn("C\nC\nD\nC\nD\nD", k), "west": drawn("C\nD\nC\nD\nC\n_", k),
                 "down": drawn("DDDDDD", k), "up": "skip", "north": "skip"})
    m.display = HEAD_DISPLAY
    return m, ("Dune sniper: sand hood pulled into a short peak, wound ochre scarf over the lower face, brass-rimmed "
               "glass goggles standing proud (sky glints = accent), a ragged tail.")


# ============================================================================ salt widow: crystal lace veil
def salt_widow_veil():
    """Salt widow (husk, champion): a widow's veil gone stiff with salt - a birdcage net over the face (the husk's
    face shows dimly through the mesh: she is still under there), the veil cloth draped over the crown and
    falling past the jaw onto the shoulders with a scalloped hem, salt crusted in clusters of cubes
    (heaviest over the wearer's left temple), and a violet mourning ribbon tied at the back of the head (champion's
    violet, one spot). Evenly spaced crystals along the top read as a castle's battlements in the first
    preview, holes in the side cloth as dice: the crust is now uneven cube clusters and the sides plain cloth."""
    k = K({"p": "physical.1", "q": "common.2", "r": "hair_grey.2", "s": "hair_grey.1", "W": "physical.2",
           "X": "frost.2", "n": "ink.2", "v": "vio.3", "u": "vio.2", "t": "vio.1"})
    m = Model("mob_body/salt_widow_veil")
    net = drawn("""
        pqqpqqpq
        qqqqqqqq
        q_q_q_q_
        qqqqqqqq
        _q_q_q_q
        qqqqqqqq
        q_q_q_q_
        rqqrqqrq
    """, k)
    side = drawn("""
        pqqqqqqq
        qqqqpqqq
        qqqqqqqq
        qqrqqqrq
        qqrqqqrq
        qrrqqrrq
        qrrqqrrq
        rrrrrrrr
    """, k)
    m.add((4, 5, 4), (12, 13, 12), name="veil",
          faces={"north": net, "east": side, "west": drawn("\n".join(r[::-1] for r in """
                    pqqqqqqq
                    qqqqpqqq
                    qqqqqqqq
                    qqrqqqrq
                    qqrqqqrq
                    qrrqqrrq
                    qrrqqrrq
                    rrrrrrrr
                 """.split()), k),
                 "south": drawn("pqqpqqpq\nqqqqqqqq\nqqrqqqrq\nqqrqqqrq\nqrrqqrrq\nqrrqqrrq\nrrrqrrrq\nrrrrrrrr", k),
                 "up": drawn("""
                    ppppppqq
                    pppppqqq
                    pppqqqqq
                    ppqqqqqq
                    pqqqqqqq
                    qqqqqqqq
                    qqqqqqqr
                    qqqqqqrr
                 """, k), "down": "skip"})
    # rounded crown: the cloth over the top of the head
    m.add((4.5, 13, 4.5), (11.5, 13.5, 11.5), name="crown",
          faces={"north": drawn("ppppppp", k), "south": drawn("qqqqqqq", k), "east": drawn("qqqqqqq", k),
                 "west": drawn("ppppppp", k), "up": solid(7, 7, "physical.1"), "down": "skip"})
    hem = drawn("""
        pqqpqqpqq
        qqqqqqqqq
        qqrqqrqqr
        _r_r_r_r_
    """, k)
    hem_back = drawn("""
        qqpqqpqqp
        qrqqrqqrq
        rrqrrqrrq
        _s_s_s_s_
    """, k)
    m.add((3.5, 1, 3.5), (12.5, 5, 12.5), name="drape",
          faces={"north": hem, "south": hem_back, "east": hem_back, "west": hem_back,
                 "up": ring(9, 9, "common.2"), "down": "skip"})
    # salt crust: halite grows in cubes - clusters of small white cubes, each turned its own way, heaviest over
    # the wearer's left temple (-x), a smaller heap on the right of the crown, two on the drape's shoulders.
    # (Leaning rods read as a broken horn in the second preview.)
    for nm, frm, size, rot in (
            ("salt_l1", (3.0, 9.75, 5.0), 1.5, ("y", 22.5, (3.75, 10, 5.75))),
            ("salt_l2", (3.25, 11.25, 6.25), 1, None),
            ("salt_l3", (3.25, 8.75, 6.75), 1, ("y", -22.5, (3.75, 9, 7.25))),
            ("salt_r1", (9.25, 13, 5.0), 1.5, ("y", 22.5, (10, 13, 5.75))),
            ("salt_r2", (10.5, 13, 7.0), 1, None),
            ("salt_s1", (11.75, 5, 6.0), 1, ("y", 22.5, (12.25, 5, 6.5))),
            ("salt_s2", (3.25, 5, 8.5), 1, None)):
        n = max(1, math.ceil(size - 1e-6))
        top = drawn("\n".join(["W" * n] * n), k)
        lit = drawn("\n".join(["X" * n] + ["p" * n] * (n - 1)), k)
        dim = drawn("\n".join(["p" * n] + ["q" * n] * (n - 1)), k)
        x0, y0, z0 = frm
        m.add(frm, (x0 + size, y0 + size, z0 + size), name=nm, rot=rot,
              faces={"north": lit, "west": lit, "east": dim, "south": dim, "up": top, "down": drawn("\n".join(["r" * n] * n), k)})
    # violet ribbon: a bow at the back of the head and two tails
    m.add((6, 9.5, 12), (10, 11, 12.75), name="bow",
          faces={"south": drawn("vuuv\nuttu", k), "up": drawn("vvvv", k), "down": drawn("tttt", k),
                 "east": drawn("u\nt", k), "west": drawn("u\nt", k), "north": "skip"})
    m.add((7.5, 9.5, 12.5), (8.5, 11, 13), name="knot",
          faces={"south": drawn("v\nu", k), "east": drawn("u\nt", k), "west": drawn("u\nt", k), "up": drawn("v", k),
                 "down": drawn("t", k), "north": "skip"})
    for nm, x0, y0 in (("tail_r", 8.5, 5.5), ("tail_l", 6.75, 6.5)):
        h = int(9.5 - y0)
        rows = "\n".join((["u", "u", "t", "t", "t"][:h - 1]) + ["_"])
        m.add((x0, y0, 12.25), (x0 + 0.75, 9.5, 12.75), name=nm,
              faces={"south": drawn(rows, k), "east": drawn(rows, k), "west": drawn(rows, k), "north": "skip",
                     "up": "skip", "down": drawn("t", k)})
    m.display = HEAD_DISPLAY
    return m, ("Salt widow: a salt-stiffened mourning veil - a birdcage net over the face, cloth over the crown "
               "falling to the shoulders with a scalloped hem, clusters of salt cubes (heaviest at the left temple) "
               "and a violet ribbon bow at the back (champion violet).")


# ============================================================================ frozen chorister (zombie villager)
def chorister_head():
    """Frozen chorister (zombie_villager): the whole head is a frozen face mask - long, grey-blue with frost,
    hollow eyes under rimed brows and the mouth wide open on a hymn, with ice bursting out of it in a crown of
    shards (the brief: 입 안 얼음 결정, the song froze in the throat). The burst also hides the villager's long
    nose, which hangs below its chin (x 7.2..8.8, y 2.5..5.7, z 3.2..4.8 - see the module docstring). On top a
    soft navy choir cap rimed with frost. The mask is 9 wide so its sides clear the chest armor shell (x 4..12)."""
    k = K({"S": "hair_grey.3", "T": "hair_grey.2", "U": "hair_grey.1", "V": "dye_slate.1", "w": "frost.2",
           "x": "frost.1", "z": "frost.0", "I": "frost.2", "J": "frost.1", "L": "cyan.3"}, NAVY)
    m = Model("mob_body/chorister_head")
    north = drawn("""
        TTTTTTTTT
        TSSSSSSST
        TSSSTSSST
        TwwTTTwwT
        TkkTSTkkT
        TzkTTTkzT
        TTkkkkkTT
        TkkkkkkkT
        TkkkkkkkT
        UTkkkkkTU
        UUTTTTTUU
    """, k)
    side_rows = """
        VVVVVVVVV
        VUVVVUVVT
        VUVVVUVVT
        VUVVUUVTT
        VVVVUVVTS
        VVVUVVTTT
        VVVUVTTTT
        VVVVTTTTT
        VVVTTTTTT
        VVUTTTTTU
        VUUUUUUUU
    """
    side = drawn(side_rows, k)                         # frost-stiff hair under the cap at the back, ear, jaw
    m.add((3.5, 1.5, 3.5), (12.5, 12.5, 12.5), name="mask",
          faces={"north": north, "east": side, "west": drawn("\n".join(r[::-1] for r in side_rows.split()), k),
                 "south": drawn("""
                    VVVVVVVVV
                    VUVVUVVUV
                    VUVVUVVUV
                    VUVVUVUUV
                    VVVVUVUVV
                    VVVUVVUVV
                    VVVUVVVVV
                    VVVVVVVVV
                    VVVVVVVVV
                    UVVVVVVVU
                    UUUUUUUUU
                 """, k), "up": solid(9, 9, "dye_slate.1"), "down": "skip"})
    # the ice burst: a core in the open mouth and shards fanning out of it
    m.add((6.5, 2, 2.5), (9.5, 6, 3.5), name="ice_core",
          faces={"north": drawn("JIJ\nIJL\nJLJ\nLJL", k), "up": drawn("III", k), "down": drawn("LLL", k),
                 "east": drawn("J\nJ\nL\nL", k), "west": drawn("I\nJ\nJ\nL", k), "south": "skip"})
    for nm, frm, to, rot in (("shard_up", (7.25, 5.5, 2), (8.75, 8, 3), ("x", -22.5, (8, 6, 3))),
                             ("shard_r", (9, 3, 1.75), (11, 4.5, 2.75), ("z", 22.5, (9, 4, 2.5))),
                             ("shard_l", (5, 3.5, 2), (7, 5, 3), ("z", -22.5, (7, 4, 2.5))),
                             ("shard_fwd", (7.5, 3, 0.5), (8.5, 4.5, 2.5), None),
                             ("shard_dn", (7.25, 0.5, 2.25), (8.75, 2, 3.25), ("x", 22.5, (8, 2, 3)))):
        w, h, d = (max(1, math.ceil(to[i] - frm[i] - 1e-6)) for i in range(3))
        def F(cw, ch, a="I", b="J"):
            return drawn("\n".join((a if y == 0 else b) * cw for y in range(ch)), k)
        m.add(frm, to, name=nm, rot=rot,
              faces={"north": F(w, h), "west": F(d, h), "east": F(d, h, "J", "L"), "south": F(w, h, "J", "L"),
                     "up": F(w, d, "I", "I"), "down": F(w, d, "L", "L")})
    # soft navy choir cap, frost on its crown
    m.add((4, 12.5, 4), (12, 13.5, 12), name="cap_band",
          faces={"north": drawn("abaabaab", k), "south": drawn("bbcbbcbb", k), "east": drawn("abbabbab", k),
                 "west": drawn("babbabba", k), "up": ring(8, 8, "dye_indigo.3"), "down": ring(8, 8, "dye_indigo.0")})
    m.add((4.5, 13.5, 4.5), (11.5, 14.5, 11.5), name="cap_crown",
          faces={"north": drawn("aawaaaa", k), "south": drawn("bbbbbbb", k), "east": drawn("aaaaaab", k),
                 "west": drawn("baaaaaa", k), "down": "skip",
                 "up": drawn("""
                    xwwxwwx
                    aaaaaaa
                    aaaaaaa
                    aaabaaa
                    aaaaaaa
                    aabaaba
                    bbbbbbb
                 """, k)})
    m.add((7.5, 14.5, 7.5), (8.5, 15, 8.5), name="cap_button",
          faces={"north": drawn("w", k), "south": drawn("a", k), "east": drawn("a", k), "west": drawn("w", k),
                 "up": drawn("w", k), "down": "skip"})
    m.display = HEAD_DISPLAY
    return m, ("Frozen chorister: a long frost-grey face mask with hollow eyes and a mouth open on a hymn, ice "
               "bursting out of it in shards (hides the villager nose), a soft navy choir cap rimed with frost.")


# ============================================================================ frostbitten pilgrim: wool hood
def frost_pilgrim_hood():
    """Frostbitten pilgrim (zombie): a heavy blue-grey wool hood pulled deep, the face lost in its shadow except
    two pale frost-burnt eyes, an indigo scarf wound over mouth and nose, a grey fur roll at the brow with three
    icicles hanging off it (챙 고드름), snow heaped on the crown, and the hood's long point slumped down the back.
    A short mantle covers the neck. Different from the players' tracker hood (fur frame all round an open face):
    here only the brow has fur, the face is hidden, the point falls behind."""
    k = K({"5": "dye_slate.3", "6": "dye_slate.2", "7": "dye_slate.1", "8": "dye_slate.0",
           "p": "hair_grey.3", "q": "hair_grey.2", "r": "hair_grey.1", "w": "physical.2", "W": "frost.2",
           "x": "frost.1", "z": "frost.0", "e": "frost.1", "a": "dye_indigo.2", "b": "dye_indigo.1",
           "c": "dye_indigo.0"})
    m = Model("mob_body/frost_pilgrim_hood")
    north = over(wrapped(8, 8, "dye_indigo.3", "dye_indigo.2", "dye_indigo.1", phase=1), """
        66666666
        7iiiiii7
        7ieiiei7
        7iiiiii7
        7......7
        8......8
        8......8
        8......8
    """, k)
    side = drawn("""
        56666666
        66666766
        66667766
        66677766
        67777766
        77777776
        77787777
        88888888
    """, k)
    m.add((4, 4, 4), (12, 12, 12), name="hood",
          faces={"north": north, "east": side, "west": drawn("\n".join(r[::-1] for r in """
                    56666666
                    66666766
                    66667766
                    66677766
                    67777766
                    77777776
                    77787777
                    88888888
                 """.split()), k),
                 "south": drawn("""
                    66666666
                    66766766
                    67766776
                    67776776
                    77777777
                    77877877
                    78877887
                    88888888
                 """, k),
                 "up": drawn("""
                    wwWw6666
                    wWww6w66
                    6wwwWw66
                    66ww6666
                    666w6666
                    66666666
                    66666666
                    66666666
                 """, k), "down": "skip"})
    # snow heaped on the crown, off to the wearer's right front
    m.add((7.5, 12, 4.5), (10.5, 12.5, 7.5), name="snow",
          faces={"north": drawn("wWw", k), "east": drawn("xww", k), "west": drawn("wWx", k), "south": drawn("xxx", k),
                 "up": drawn("wWw\nWww\nwwx", k), "down": "skip"})
    m.add((8, 12.5, 5), (9.5, 13, 6.5), name="snow_top",
          faces={"north": drawn("ww", k), "east": drawn("wx", k), "west": drawn("Ww", k), "south": drawn("xx", k),
                 "up": drawn("wW\nww", k), "down": "skip"})
    # fur roll at the brow, a full unit proud, and the icicles hanging off it
    m.add((3.75, 10, 3), (12.25, 11, 4), name="fur_brow",
          faces={"north": drawn("pqppqppqp", k), "up": drawn("wpwppwpqw", k), "down": drawn("rrrrrrrrr", k),
                 "east": drawn("q", k), "west": drawn("q", k), "south": "skip"})
    for nm, x0, h in (("icicle_a", 5, 1.5), ("icicle_b", 7.5, 2.5), ("icicle_c", 10, 1)):
        hh = int(round(h + 0.49))
        rows = "\n".join(["W"] + ["x"] * (hh - 2) + ["z"]) if hh > 1 else "x"
        m.add((x0, 10 - h, 3.25), (x0 + 1, 10, 3.75), name=nm,
              faces={"north": drawn(rows, k), "east": drawn(rows, k), "west": drawn(rows, k), "south": "skip",
                     "up": "skip", "down": drawn("z", k)})
    # the hood's point slumped down the back
    m.add((6, 8, 12), (10, 12.5, 13), name="point_root",
          faces={"south": drawn("6666\n6676\n6776\n7777\n7787", k), "east": drawn("6\n6\n7\n7\n8", k),
                 "west": drawn("6\n7\n7\n7\n8", k), "up": drawn("wwww", k), "down": drawn("8888", k), "north": "skip"})
    m.add((7, 4, 13), (9, 9, 14), name="point_tail",
          faces={"south": drawn("67\n77\n78\n78\n8_", k), "east": drawn("6\n7\n7\n8\n8", k),
                 "west": drawn("7\n7\n7\n8\n_", k), "up": drawn("66", k), "down": drawn("88", k), "north": "skip"})
    # short mantle over the neck, snow on its shoulders
    side_m = drawn("666666666\n777777777", k)
    m.add((3.5, 2.5, 3.5), (12.5, 4.5, 12.5), name="mantle",
          faces={"north": drawn("666666666\n787777787", k), "south": side_m, "east": side_m, "west": side_m,
                 "up": over(ring(9, 9, "dye_slate.2"), "wW......w\nw........\n.........\n.........\n.........\n.........\n.........\n........w\nw.......W", k),
                 "down": ring(9, 9, "dye_slate.0")})
    m.display = HEAD_DISPLAY
    return m, ("Frostbitten pilgrim: deep blue-grey wool hood, face in shadow but for two frost-pale eyes, indigo "
               "scarf over mouth and nose, fur roll at the brow with three icicles, snow on the crown, the point "
               "slumped down the back, a short snowy mantle.")


def all_heads():
    return [sand_wrap_hood(), dune_sniper_head(), salt_widow_veil(), hushed_knight_helm(), hushed_captain_helm(),
            orvin_helm(), chorister_head(), frost_pilgrim_hood()]
