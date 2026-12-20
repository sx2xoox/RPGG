"""The two class sets of commit 8ecbcc4 (content/items/set_items.yml) in the band armor language: their own 3D
helmets, worn equipment assets and inventory icons. Before this pass they borrowed the mire light / dunes robe
band pieces. Registered from armor_band_helms.HELMS, armor_band_worn.assets() and armor_band_icons.set_icons().

    mire_boatman (light, lasher)    the ferryman of the ash mire: a wide conical straw 삿갓 over a hemp head
                                    cloth with a set-teal chin cord; a straw 도롱이 rain cape over the shoulders,
                                    back and upper arms on a soot hemp jacket; knee-length 잠방이 over hemp leg
                                    wraps tied in set teal; straw 짚신
    tightrope_troupe (robe, dancer) the rope-walker troupe: a black horsehair 갓 (tall crown, wide see-through
                                    brim) with a set-teal hat band and a bead chin string; a white 두루마기 with
                                    색동 rainbow-striped sleeves and set-teal 고름 ties; white baggy trousers tied
                                    at the ankle with set-teal 대님; hemp 미투리
"""
from __future__ import annotations

from armor_hero_helms import HEAD_DISPLAY, K, drawn
from wb_model import Model

INK = {"k": "ink.0", "i": "ink.2", "o": "ink.1"}
STRAW = {"S": "dye_ochre.3", "T": "dye_ochre.2", "U": "dye_ochre.1", "V": "dye_ochre.0"}

PK = {
    "mire_boatman": K(INK, STRAW, {
        "L": "dye_linen.2", "M": "dye_linen.1", "N": "dye_linen.0", "O": "ink.3",
        "p": "set.3", "q": "set.2", "r": "set.1", "s": "set.0",
        "F": "physical.2", "T": "dye_ochre.2", "U": "dye_ochre.1"}),
    "tightrope_troupe": K(INK, {
        "a": "ink.5", "b": "ink.3", "c": "ink.1",            # horsehair: lit -> dark
        "p": "set.3", "q": "set.2", "r": "set.1",
        "B": "legendary.2", "C": "lightning.1", "D": "set.2", "E": "hp.2"}),   # chin-string beads
}


def G(k, fn):
    """A face drawn at whatever texel size the box needs: fn(w, h) -> rows of key letters ('_' = clear)."""
    def face(w, h):
        rows = fn(w, h)
        if isinstance(rows, str):
            rows = rows.split("\n")
        return [[None if c in "._" else k[c] for c in r] for r in rows]
    return face


def fill(k, ch):
    return G(k, lambda w, h: [ch * w] * h)


def _straw_side(w, h, phase=0):
    """Straw thatch seen from the side: vertical stalks, lit / mid / dark, a darker tie line every 3 rows."""
    rows = []
    for y in range(h):
        if y % 3 == 2:
            rows.append("".join("V" if (x + phase) % 2 else "U" for x in range(w)))
        else:
            rows.append("".join("STTU"[(x + y + phase) % 4] for x in range(w)))
    return "\n".join(rows)


def _straw_up(n):
    """Up face of a straw tier: radial stalks (diagonals lit, axes mid) with a dark centre."""
    c = (n - 1) / 2
    rows = []
    for y in range(n):
        r = []
        for x in range(n):
            dx, dy = x - c, y - c
            if abs(dx) < 0.6 and abs(dy) < 0.6:
                r.append("V")
            elif abs(abs(dx) - abs(dy)) < 0.6:
                r.append("S")
            else:
                r.append("T" if (x + y) % 2 else "U")
        rows.append("".join(r))
    return "\n".join(rows)


def _tier(m, k, x0, x1, y0, y1, name, phase=0):
    """One octagonal straw tier (a box plus the same box turned 45 degrees about Y) centred on 8, 8."""
    w = x1 - x0
    side = G(k, lambda w_, h_: _straw_side(w_, h_, phase))
    for i, rot in enumerate((None, ("y", 45, (8, y0, 8)))):
        s = 1.0 if i == 0 else 0.86
        a, b = 8 - w / 2 * s, 8 + w / 2 * s
        m.add((a, y0, a), (b, y1, b), name=f"{name}{'_45' if i else ''}", rot=rot,
              faces={"north": side, "south": side, "east": side, "west": side,
                     "up": G(k, lambda w_, h_: _straw_up(w_)), "down": fill(k, "V")})


def set_mire_boatman():
    """Mire boatman (light set): 삿갓 over the hemp hood."""
    from armor_band_helms import hood
    k = PK["mire_boatman"]
    m, _ = hood("mire_boatman", k=k, ident="armor/mire_boatman_helmet", feature="none", fur=False)
    # the conical hat: a wide shallow brim and three narrowing tiers, a knob at the top
    _tier(m, k, 0.5, 15.5, 12.0, 12.75, "brim")
    _tier(m, k, 2.5, 13.5, 12.75, 13.75, "tier1", 1)
    _tier(m, k, 4.5, 11.5, 13.75, 14.75, "tier2", 2)
    _tier(m, k, 6.25, 9.75, 14.75, 15.75, "tier3", 3)
    m.add((7.5, 15.75, 7.5), (8.5, 16.5, 8.5), name="knob",
          faces={d: drawn("V", k) for d in ("north", "south", "east", "west", "up")})
    # set-teal binding round the brim edge (the set mark)
    for nm, frm, to in (("bind_n", (1.5, 11.75, 0.25), (14.5, 12.25, 0.75)), ("bind_s", (1.5, 11.75, 15.25), (14.5, 12.25, 15.75)),
                        ("bind_e", (15.25, 11.75, 1.5), (15.75, 12.25, 14.5)), ("bind_w", (0.25, 11.75, 1.5), (0.75, 12.25, 14.5))):
        m.add(frm, to, name=nm, faces={"north": fill(k, "q"), "south": fill(k, "q"), "east": fill(k, "q"),
                                       "west": fill(k, "q"), "up": fill(k, "q"), "down": fill(k, "r")})
    # chin cord: from under the brim down in front of both cheeks to the collar (the hood's knot ties it)
    for x0, nm in ((4.5, "cord_r"), (11.0, "cord_l")):
        m.add((x0, 4.5, 2.6), (x0 + 0.5, 12, 3.1), name=nm,
              faces={d: G(k, lambda w_, h_: ["qqr"[y % 3] * w_ for y in range(h_)]) for d in ("north", "south", "east", "west")})
    m.display = HEAD_DISPLAY
    return m, ("Mire boatman's 삿갓 (set): a wide conical straw hat in three tiers with a set-teal bound brim, over a "
               "soot hemp hood, a set-teal chin cord knotted under the chin.")


def set_tightrope_troupe():
    """Tightrope troupe (robe set): a black horsehair 갓."""
    k = PK["tightrope_troupe"]
    m = Model("armor/tightrope_troupe_helmet")
    # 망건 / 탕건: the black horsehair headband and inner cap close round the head (a fine mesh: dark checks)
    mesh = "\n".join("".join("b" if (x + y) % 2 else "c" for x in range(8)) for y in range(3))
    m.add((4, 9, 4), (12, 12, 12), name="tanggeon",
          faces={"north": drawn("aaaaaaaa\n" + mesh.split("\n")[1] + "\ncccccccc", k), "south": drawn(mesh, k),
                 "east": drawn(mesh, k), "west": drawn(mesh, k),
                 "up": drawn("\n".join(["bcbcbcbc", "cbcbcbcb"] * 4), k), "down": "skip"})
    # the brim (양태): wide, thin, see-through horsehair - a dark rim, a solid ring round the crown and an
    # open-weave field between (cutout texels)
    def brim_up(n, h, dark="c"):
        out = []
        for y in range(h):
            r = []
            for x in range(n):
                ring_ = min(x, y, n - 1 - x, h - 1 - y)
                c = (n - 1) / 2
                if ring_ == 0 or (abs(x - c) < 3.6 and abs(y - c) < 3.6):
                    r.append("c")
                elif (x + y) % 3:
                    r.append("b" if (x * 3 + y) % 5 else dark)
                else:
                    r.append("_")
            out.append("".join(r))
        return out
    for i, rot in enumerate((None, ("y", 45, (8, 12, 8)))):
        a, b = (0, 16) if i == 0 else (1.25, 14.75)
        m.add((a, 12, a), (b, 12.5, b), name=f"brim{'_45' if i else ''}", rot=rot,
              faces={"north": fill(k, "c"), "south": fill(k, "c"), "east": fill(k, "c"), "west": fill(k, "c"),
                     "up": G(k, lambda w_, h_: brim_up(w_, h_, "a")), "down": G(k, brim_up)})
    # the crown (대우): a tall cylinder of fine horsehair, a set-teal hat band at its foot
    crown = G(k, lambda w_, h_: ["a" + "b" * (w_ - 2) + "a" if y % 3 == 0 else "".join("bc"[(x + y) % 2] for x in range(w_))
                                  for y in range(h_)])
    for i, rot in enumerate((None, ("y", 45, (8, 12.5, 8)))):
        a, b = (4.75, 11.25) if i == 0 else (5.2, 10.8)
        m.add((a, 12.5, a), (b, 17, b), name=f"crown{'_45' if i else ''}", rot=rot,
              faces={"north": crown, "south": crown, "east": crown, "west": crown,
                     "up": G(k, lambda w_, h_: ["a" * w_] + ["a" + "c" * (w_ - 2) + "a"] * (h_ - 2) + ["a" * w_]),
                     "down": "skip"})
        a2, b2 = (4.5, 11.5) if i == 0 else (4.95, 11.05)
        m.add((a2, 12.5, a2), (b2, 13.5, b2), name=f"band{'_45' if i else ''}", rot=rot,
              faces={"north": fill(k, "q"), "south": fill(k, "q"), "east": fill(k, "q"), "west": fill(k, "q"),
                     "up": "skip", "down": "skip"})
    # 갓끈: a string of beads (amber, gold, set teal, coral) from under the brim down in front of both cheeks
    for x0, nm in ((4.25, "string_r"), (11.25, "string_l")):
        m.add((x0, 2.5, 3.25), (x0 + 0.5, 12, 3.75), name=nm,
              faces={d: G(k, lambda w_, h_: ["BCDE"[y % 4] * w_ for y in range(h_)]) for d in ("north", "south", "east", "west")})
    m.display = HEAD_DISPLAY
    return m, ("Tightrope troupe 갓 (set): black horsehair hat - inner cap, wide see-through brim, tall crown with a "
               "set-teal band - and a chin string of amber, gold, teal and coral beads.")


HELMS = {
    "armor/mire_boatman_helmet": set_mire_boatman,
    "armor/tightrope_troupe_helmet": set_tightrope_troupe,
}


# ============================================================================ worn
def worn_mire_boatman(W):
    from armor_band_worn import light
    k = {"L": "dye_linen.1", "M": "dye_linen.0", "N": "ink.4", "O": "ink.3",
         "p": "set.3", "q": "set.2", "r": "set.1", "s": "set.0",
         "5": "dye_linen.2", "6": "dye_linen.1", "7": "dye_linen.0", "8": "ink.4",
         "x": "dye_linen.3", "1": "steel.2", "2": "steel.1",
         **STRAW}
    w = light(W, "mire_boatman", keys=k, ident="set_mire_boatman",
              note="Mire boatman (light set): a straw 도롱이 rain cape over a soot hemp jacket, knee-length 잠방이 "
                   "over hemp leg wraps tied in set teal, straw 짚신. Helmet = 3D 삿갓 (gear_unique_armor.py)")
    # 도롱이: straw fringe over the shoulders and back, ending in a ragged hem; on the upper arms as a short cape
    st, tie = "STUT", "VUVU"
    stalk = lambda w, rows, rag="": [(tie * 2)[:w] if r % 4 == 3 else (st * 2)[r % 2:][:w] for r in range(rows)]  # noqa: E731
    w.paint("body", "back", "\n".join(stalk(8, 10) + ["TU_TU_TU", "U__U__U_"]), 0, 0)
    w.paint("body", "front", "\n".join(r[:2] + m + r[6:] for r, m in zip(stalk(8, 6), ["qqqq", "q__q", "____", "____", "____", "____"])), 0, 0)
    w.paint("body", "front", "S______T\nU______U", 0, 6)
    for face in ("right", "left"):
        w.paint("body", face, "\n".join(stalk(4, 8) + ["S_T_"]), 0, 0)
    for face in ("right", "front", "left", "back"):
        w.paint("arm", face, "\n".join(stalk(4, 4) + ["S_T_"]) if face != "left" else "TUTU\nUVUV\nTU_U", 0, 0)
    # leg wraps (행전) below the knee in pale hemp with set-teal ties, straw sandals at the foot
    for face in ("right", "front", "left", "back"):
        w.paint("leg", face, "xLMM\nMxLM\nqqqq\nMMxL\nLMMx\nqrqr\nSTUT\nUVUV", 0, 4)
    return w


def worn_tightrope_troupe(W):
    from armor_band_worn import robe
    k = {"5": "parch.5", "6": "parch.4", "7": "parch.3", "8": "parch.2", "9": "parch.1",
         "A": "set.2", "G": "set.1", "H": "set.0",
         "a": "parch.4", "b": "parch.3", "c": "parch.5",
         "x": "set.3", "y": "set.1", "w": "set.2", "e": "set.2", "f": "set.1",
         "R": "hp.2", "Y": "lightning.1", "Q": "uncommon.2", "Z": "mp.2", "P": "epic.2"}
    w = robe(W, "tightrope_troupe", keys=k, ident="set_tightrope_troupe",
             note="Tightrope troupe (robe set): a white 두루마기 with 색동 rainbow sleeves, set-teal collar band and "
                  "고름 ties, white baggy trousers tied at the ankle with set-teal 대님, hemp 미투리. Helmet = 3D 갓")
    # 두루마기 front: the crossed collar (깃) in set teal, the long 고름 ties hanging from the right breast
    w.paint("body", "front", """
A666666A
6A6666A6
66A66A66
666AA666
6666A666
66666wx6
66666w66
66666w66
66666x66
66666666
""", 0, 0)
    w.paint("body", "back", "AAAAAAAA", 0, 0)
    # 색동 sleeves: rainbow stripes from shoulder to elbow, white cuff with a set-teal edge
    for face in ("right", "front", "left", "back"):
        w.paint("arm", face, "6666\nRRRR\n6666\nYYYY\n6666\nQQQQ\n6666\nZZZZ\n6666\nPPPP", 0, 0)
    # trousers: 대님 ties at the ankle (leggings layer), hemp 미투리 (boots)
    for face in ("right", "front", "left", "back"):
        w.paint("leg", face, "AAAA\nGHGH", 0, 9, layer="humanoid_leggings")
        w.paint("leg", face, "bbbb", 0, 11)
    return w


def assets(W):
    return [worn_mire_boatman(W), worn_tightrope_troupe(W)]


# ============================================================================ icons
ICONS = {
    "mire_boatman_helmet": ("""
................
.......V........
......UST.......
.....USSTT......
....USSTTTU.....
...USSTSTTTU....
.TSTSTSTSTSTSTU.
qqqqqqqqqqqqqqqq
...LMMMMMMML....
...q.LMMML.q....
...q.M___M.q....
...q.M___M.q....
....qN___Nq.....
.....qNNNq......
.......qp.......
................
""", "Mire boatman 삿갓: wide conical straw hat, set-teal bound brim, hemp hood, chin cord."),
    "mire_boatman_chest": ("""
................
....STSTSTST....
..STqqSTSTqqST..
.STSTqLLLLqSTST.
.TUTULLLLLLUTUT.
.STSTMLLLLMSTST.
.UVUVMLMMLMUVUV.
.ST.SMLMMLMS.ST.
.U..UMLMMLMU..U.
.....MMMMMM.....
.....MMNNMM.....
.....NNNNNN.....
................
................
................
................
""", "Mire boatman 도롱이: a straw rain cape over a soot hemp jacket, set-teal collar."),
    "mire_boatman_legs": ("""
................
...MMMMMMMMMM...
...LMMMMMMMML...
...LMMM..MMML...
...LMMM..MMML...
...MMMN..NMMM...
...UVUV..VUVU...
...xLxL..LxLx...
...LxLx..xLxL...
...qqqq..qqqq...
...xLxL..LxLx...
................
................
................
................
................
""", "Mire boatman 잠방이: knee-length hemp breeches, straw-edged hem, hemp leg wraps tied in set teal."),
    "mire_boatman_boots": ("""
................
................
................
................
...xLxL..LxLx...
...LxLx..xLxL...
...qrqr..qrqr...
...xLxL..LxLx...
...LxLx..xLxL...
..STSTS.STSTST..
..TqTUT.TUTqTU..
..UVUVU.UVUVUV..
................
................
................
................
""", "Mire boatman 짚신: woven straw sandals with set-teal thongs under hemp leg wraps."),
    "tightrope_troupe_helmet": ("""
................
.....abbbba.....
.....bcbcbb.....
.....bcbcbb.....
.....bcbcbb.....
.....pqqqqp.....
.cbcb_rrrr_bcbc.
cccccccccccccccc
....aaaaaaaa....
...B.bcbcbc.B...
...C........C...
...D........D...
...E........E...
....B......B....
.....CD..DC.....
................
""", "Tightrope troupe 갓: black horsehair hat, wide brim, tall crown with a set-teal band, bead chin string."),
    "tightrope_troupe_chest": ("""
................
....66666666....
..RA6A6666A6AR..
.RYQ66A66A66QYR.
.YQZ666AA666ZQY.
.QZP6666A666PZQ.
.ZP.66666wx6.PZ.
.66.66666w66.66.
.AA.66666w66.AA.
....66666x66....
....66666666....
....77777777....
................
................
................
................
""", "Tightrope troupe 두루마기: white overcoat, 색동 rainbow sleeves, set-teal collar and 고름 ties."),
    "tightrope_troupe_legs": ("""
................
...6666666666...
...6666666666...
...6667..7666...
..66667..76666..
..66667..76666..
..66677..77666..
..66677..77666..
...AAAA..AAAA...
...GHGH..GHGH...
...7777..7777...
................
................
................
................
................
""", "Tightrope troupe trousers: white baggy 바지 tied at the ankle with set-teal 대님."),
    "tightrope_troupe_boots": ("""
................
................
................
................
................
...AAAA..AAAA...
...6666..6666...
...7777..7777...
..LMLMLM.LMLMLM.
..MLMLML.MLMLML.
..NNNNNN.NNNNNN.
................
................
................
................
................
""", "Tightrope troupe 미투리: woven hemp shoes under the trouser ties."),
}


def icon_keys():
    base = {"o": "ink.1", "k": "ink.0", "i": "ink.2"}
    mb = {**base, **STRAW, "L": "dye_linen.1", "M": "dye_linen.0", "N": "ink.4", "x": "dye_linen.3",
          "p": "set.3", "q": "set.2", "r": "set.1"}
    tt = {**base, "a": "ink.4", "b": "ink.3", "c": "ink.1", "p": "set.3", "q": "set.2", "r": "set.1",
          "B": "legendary.2", "C": "lightning.1", "D": "set.2", "E": "hp.2",
          "6": "parch.5", "7": "parch.3", "A": "set.2", "G": "set.1", "H": "set.0", "w": "set.2", "x": "set.3",
          "R": "hp.2", "Y": "lightning.1", "Q": "uncommon.2", "Z": "mp.2", "P": "epic.2",
          "L": "dye_linen.2", "M": "dye_linen.1", "N": "dye_linen.0"}
    return mb, tt


def icons(Icon):
    mb, tt = icon_keys()
    out = []
    for ident, (art, note) in ICONS.items():
        rows = [r for r in art.strip("\n").split("\n")]
        out.append(Icon(ident, rows, mb if ident.startswith("mire") else tt, note))
    return out
