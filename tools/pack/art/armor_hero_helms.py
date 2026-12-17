"""3D helmets of the hero armor sets (docs/ART.md "방어구 디자인 언어"): Blockbench item models worn in the head
slot. A helmet whose equippable component has no asset_id is drawn by CustomHeadLayer as its item model with the
'head' display context, so the helmet can leave the 8x8x8 box: crests, brims, bell lips, fur ruffs, hood tails.

Scale: display head scale 2.0 -> 1 model unit = 0.625 x 2 = 1.25 player px, the same texel size as the vanilla
+1.0 armor shell (8 texels over 10 px). The armor shell is the cube 4..12 on every axis (head centre = model
(8, 8, 8)); the player's head is 4.8..11.2 and the skin hat layer 4.4..11.6, so every closed surface stays at or
outside 4..12. Model north (-z) faces forward, model east (+x) is the wearer's right. Every element is axis
aligned with whole-unit faces (uniform texel density); offsets of 0.5 are used only for plates standing proud.

Light: the client shades item faces by direction (up 1.0, sides 0.6-0.8, down 0.5); the textures add the
form on top: lit upper edges (rime on steel), shaded lower edges, dark recesses (slits, the inside of hoods).
"""
from __future__ import annotations

from wb_model import Model

HEAD_DISPLAY = {
    "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [2, 2, 2]},
}


# ---------------------------------------------------------------------------- tiny face painter
class Face:
    """w x h grid of palette refs (None = transparent), rows top -> bottom as seen from outside."""

    def __init__(self, w, h, fill=None):
        self.w, self.h = w, h
        self.g = [[fill] * w for _ in range(h)]

    def row(self, y, ref, x0=0, x1=None):
        for x in range(x0, self.w if x1 is None else x1):
            self.g[y][x] = ref
        return self

    def col(self, x, ref, y0=0, y1=None):
        for y in range(y0, self.h if y1 is None else y1):
            self.g[y][x] = ref
        return self

    def px(self, x, y, ref):
        self.g[y][x] = ref
        return self

    def draw(self, rows, keys, x0=0, y0=0):
        """Overlay hand-drawn rows; '.' keeps what is below, '_' clears to transparent."""
        for dy, r in enumerate(rows):
            for dx, c in enumerate(r):
                if c == ".":
                    continue
                self.g[y0 + dy][x0 + dx] = None if c == "_" else keys[c]
        return self

    def __call__(self, w, h):
        assert (w, h) == (self.w, self.h), f"face is {self.w}x{self.h}, box face needs {w}x{h}"
        return [list(r) for r in self.g]


def drawn(rows, keys):
    rows = [r.strip() for r in rows.split("\n")]
    rows = [r for r in rows if r]
    f = Face(len(rows[0]), len(rows))
    for y, r in enumerate(rows):
        assert len(r) == f.w, (r, f.w)
        for x, c in enumerate(r):
            f.g[y][x] = None if c in "._" else keys[c]
    return f


def bands(w, h, refs):
    """Rows painted top -> bottom from refs (last ref repeats)."""
    f = Face(w, h)
    for y in range(h):
        f.row(y, refs[min(y, len(refs) - 1)])
    return f


def solid(w, h, ref):
    return Face(w, h, ref)


# ---------------------------------------------------------------------------- palettes
STEEL = {"w": "frost.2", "1": "steel.3", "2": "steel.2", "3": "steel.1", "4": "steel.0",
         "k": "ink.0", "i": "ink.2", "o": "ink.1", "x": "frost.1", "z": "frost.0"}
BRONZE = {"B": "bronze.3", "C": "bronze.2", "D": "bronze.1", "E": "bronze.0"}
FUR = {"p": "parch.5", "q": "parch.4", "r": "parch.3", "s": "parch.2"}
LEATHER = {"L": "leather.3", "M": "leather.2", "N": "leather.1", "O": "leather.0"}
WOOL = {"A": "common.3", "G": "common.2", "H": "common.1", "J": "common.0"}  # robe wool (veil / binding)
ASHW = {"5": "ash.4", "6": "ash.3", "7": "ash.2", "8": "ash.1", "9": "ash.0"}  # cold grey wool (robe)
NAVY = {"a": "mp.2", "b": "mp.1", "c": "mp.0"}


def K(*maps):
    out = {}
    for m in maps:
        out.update(m)
    return out


# ============================================================================ heavy (vanguard): hounskull great helm
def heavy_vanguard():
    """Frost-steel hounskull: a closed can with a stepped crown and a swept ice-steel comb, and a visor that
    projects forward in two steps to a blunt beak. ONE sight slit runs unbroken across the visor and around
    the beak (two separate eye holes either side of a projection read as a face with a nose - the first
    in-game review); the beak's ridge carries on up from the brow. Breaths are a small cluster of holes on
    the wearer's right cheek only (asymmetry, a working detail), never on the beak's front (two dots there
    read as nostrils). A lobster neck guard flares over the nape. Rime (frost.2) only on upward ledges;
    every plate darkens toward its lower edge."""
    k = K(STEEL)
    m = Model("armor/heavy_helmet_tundra")
    # can: 8 x 8 (y 4..12, the vanilla shell: it must enclose the skin's hat layer 4.4..11.6 or hair shows
    # through); its front is mostly covered by the visor (y 5..9)
    front = drawn("""
        21111112
        32222223
        32222223
        33333333
        33333333
        33333333
        33333333
        43333334
    """, k)
    side = drawn("""
        21111112
        32222222
        32222222
        32222223
        33222223
        33322233
        33333333
        43333334
    """, k)
    back = drawn("""
        21111112
        32222223
        32222223
        32222223
        33222233
        33333333
        34444443
        44444444
    """, k)
    top = drawn("""
        11111111
        12222221
        12222221
        12222221
        12222221
        12222221
        12222221
        11111111
    """, k)
    m.add((4, 4, 4), (12, 12, 12), name="can",
          faces={"north": front, "south": back, "east": side, "west": side, "up": top,
                 "down": solid(8, 8, "ink.1")})
    m.add((5, 12, 5), (11, 13, 11), name="crown",
          faces={"north": drawn("w1111w", k), "south": drawn("222222", k), "east": drawn("w11112", k),
                 "west": drawn("21111w", k),
                 "up": drawn("""
                    w1111w
                    122221
                    122221
                    122221
                    122221
                    222222
                 """, k), "down": "skip"})
    # visor plate: 8 x 4 (y 5..9), 0.5 proud. Row y8-9 = brow, y7-8 = the sight slit (continues across the
    # beak), y5-7 = cheeks; breaths on the wearer's right cheek (north face column 0 = +x = wearer's right)
    m.add((4, 5, 3.5), (12, 9, 4), name="visor",
          faces={"north": drawn("""
                    21111112
                    4kkkkkk4
                    k3k22223
                    3k333334
                 """, k), "up": drawn("wwwwwwww", k), "down": drawn("44444444", k),
                 "east": drawn("2\nk\n3\n4", k), "west": drawn("2\nk\n3\n4", k)})
    # beak, two steps: 4 x 4 x 1 (its top continues the brow) then 2 x 3 x 1; the slit wraps round both
    m.add((6, 5, 2.5), (10, 9, 3.5), name="beak1",
          faces={"north": drawn("""
                    2112
                    kkkk
                    3223
                    4334
                 """, k), "up": drawn("wwww", k), "down": drawn("4444", k),
                 "east": drawn("1\nk\n2\n3", k), "west": drawn("2\nk\n3\n4", k)})
    m.add((7, 5, 1.5), (9, 8, 2.5), name="beak2",
          faces={"north": drawn("kk\n1w\n23", k), "up": drawn("ww", k), "down": drawn("44", k),
                 "east": drawn("k\n1\n3", k), "west": drawn("k\n2\n4", k)})
    # lobster neck guard: two lames at the back, the lower one flaring out over the nape
    m.add((4, 4, 11), (12, 5, 12.5), name="nape1",
          faces={"south": drawn("1wwwwww1", k), "up": drawn("11111111\nw111111w", k), "down": "skip",
                 "east": drawn("11", k), "west": drawn("11", k)})
    m.add((4, 3, 11.5), (12, 4, 13), name="nape2",
          faces={"south": drawn("13333331", k), "up": drawn("22222222\n1wwwwww1", k),
                 "down": drawn("44444444\n44444444", k), "east": drawn("33", k), "west": drawn("33", k),
                 "north": drawn("44444444", k)})
    # comb: a steel fin with a rimed spine, tallest over the brow and sweeping down to the back in three
    # steps (the side profile reads at 25 m; one step read as a stub)
    m.add((7.5, 13, 5), (8.5, 16, 7), name="comb_front",
          faces={"east": drawn("1w\n21\n32", k), "west": drawn("w1\n12\n23", k),
                 "north": drawn("w\n1\n2", k), "up": drawn("w\nw", k), "south": drawn("1\n2\n3", k)})
    m.add((7.5, 13, 7), (8.5, 15, 10), name="comb_mid",
          faces={"east": drawn("w11\n322", k), "west": drawn("11w\n223", k), "up": drawn("w\n1\n1", k),
                 "south": drawn("1\n3", k), "north": "skip"})
    m.add((7.5, 13, 10), (8.5, 14, 11), name="comb_back",
          faces={"east": drawn("2", k), "west": drawn("2", k), "up": drawn("1", k),
                 "south": drawn("3", k), "north": "skip"})
    m.display = HEAD_DISPLAY
    return m, ("Frost-steel hounskull great helm (vanguard / heavy hero): stepped crown, swept three-step comb, visor "
               "projecting to a two-step beak with one unbroken sight slit, breaths on one cheek, lobster neck guard.")


# ============================================================================ heavy (cantor): bell helm
def heavy_cantor():
    """Bell helm: the helm IS a bell - a straight waist (can), a shoulder stepping in twice, the hanging loop
    (canon) on top, and a mouth that flares out in two rings at the bottom. T-shaped visor (eye slit + a
    vertical breath slit = the crack of the First Toll). Bronze (bell metal) only where a bell is thickest
    and where it hangs: the sound bow (lowest waist row + the two lip rings) and the canon. Steel from the
    sound bow up to the crown in one run: alternating bronze/steel bands up the crown read as a stacked cake
    in the first review. Bronze is drawn as metal, not wood: bronze.2 body, bronze.3 only on the lit rim and
    a single glint, bronze.1/0 below - a body of bronze.3 read as pale timber."""
    k = K(STEEL, BRONZE)
    m = Model("armor/heavy_helmet_tundra__cantor")
    # waist up to y 12 (the shell top): the hat layer of the skin (4.4..11.6) must stay inside, so the bell's
    # taper (shoulder, crown, loop) sits above the head
    front = drawn("""
        21111112
        32222223
        32222223
        3kkkkkk3
        322kk223
        322kk223
        3333k333
        DCCBCCCD
    """, k)
    side = drawn("""
        21111112
        32222223
        32222223
        32222223
        32222223
        33222233
        33333333
        DCCCBCCD
    """, k)
    back = drawn("""
        21111112
        32222223
        32222223
        32222223
        33222233
        33322333
        33333333
        DCCCCCCD
    """, k)
    m.add((4, 4, 4), (12, 12, 12), name="waist",
          faces={"north": front, "south": back, "east": side, "west": side, "down": solid(8, 8, "ink.1"),
                 "up": drawn("""
                    w111111w
                    1......1
                    1......1
                    1......1
                    1......1
                    1......1
                    1......1
                    w111111w
                 """.replace(".", "2"), k)})
    # shoulder: 6x1x6 then 4x1x4, stepping in (one material, rime on each ledge)
    sh = drawn("w1111w", k)
    m.add((5, 12, 5), (11, 13, 11), name="shoulder",
          faces={"north": sh, "south": drawn("122221", k), "east": sh, "west": sh, "down": "skip",
                 "up": drawn("""
                    w1111w
                    1....1
                    1....1
                    1....1
                    1....1
                    w1111w
                 """.replace(".", "2"), k)})
    m.add((6, 13, 6), (10, 14, 10), name="crown",
          faces={"north": drawn("1ww1", k), "south": drawn("2112", k), "east": drawn("1ww1", k),
                 "west": drawn("1ww1", k), "up": drawn("1ww1\nw11w\nw11w\n1ww1", k), "down": "skip"})
    # canon: the bronze hanging loop (the cut-out keeps it a loop, not a knob)
    m.add((7, 14, 7.5), (9, 15.5, 8.5), name="canon",
          faces={"north": drawn("BC\nC_", k),
                 "south": drawn("CD\n_D", k), "up": drawn("BC", k), "east": drawn("C\nD", k),
                 "west": drawn("C\nD", k), "down": "skip"})
    # the mouth: a 9x1x9 ring 0.5 proud, then a thin 10x0.5x10 lip 1 proud - the bell's flare
    m.add((3.5, 4.5, 3.5), (12.5, 5.5, 12.5), name="sound_bow",
          faces={"north": drawn("DCCCBCCCD", k), "south": drawn("DCCCCCCCD", k), "east": drawn("DCCCCCCBD", k),
                 "west": drawn("DBCCCCCCD", k), "down": "skip", "up": drawn("""
                    BCCCCCCCB
                    C.......C
                    C.......C
                    C.......C
                    C.......C
                    C.......C
                    C.......C
                    C.......C
                    BCCCCCCCB
                 """.replace(".", "_"), k)})
    # lip: a thin dark rim (half a unit), so the flare reads as the bell's mouth, not a tray on the shoulders
    m.add((3, 4, 3), (13, 4.5, 13), name="lip",
          faces={"north": drawn("EDDDCDDDDE", k), "south": drawn("EEDDDDDDEE", k), "east": drawn("EDDDDDDCDE", k),
                 "west": drawn("EDCDDDDDDE", k), "down": drawn("""
                    EEEEEEEEEE
                    E........E
                    E........E
                    E........E
                    E........E
                    E........E
                    E........E
                    E........E
                    E........E
                    EEEEEEEEEE
                 """.replace(".", "_"), k), "up": drawn("""
                    DCCCCCCCCD
                    C........C
                    C........C
                    C........C
                    C........C
                    C........C
                    C........C
                    C........C
                    C........C
                    DCCCCCCCCD
                 """.replace(".", "_"), k)})
    m.display = HEAD_DISPLAY
    return m, ("Bell helm (cantor class variant of the tundra heavy helm): straight steel waist, shoulder stepping in "
               "twice, bronze hanging loop, bronze sound bow flaring in two rings at the mouth; T visor = the crack.")


# ============================================================================ light: fur-lined hood
def light_hood():
    """Tracker's hood: dark leather hood with an open face, a white fur frame standing proud around the
    opening, a fur ruff at the throat (wider than the hood: a soft silhouette), and a short tail falling
    from the back of the hood over the nape. Rounded, low crown - no point (that is the robe's)."""
    k = K(LEATHER, FUR, STEEL)
    m = Model("armor/light_helmet_tundra")
    # hood shell: north face has the face opening (cols 1..6, rows 1..6) -> transparent
    north = drawn("""
        MLLLLLLM
        M______M
        N______N
        N______N
        N______N
        N______N
        O______O
        O______O
    """, k)
    side = drawn("""
        MLLLLLLL
        NMMMMMMM
        NMMMMMMM
        NNMMMMMN
        NNMMMMNN
        NNNMMNNN
        ONNNNNNO
        OOOOOOOO
    """, k)
    back = drawn("""
        MLLLLLLM
        NMMMMMMN
        NMMMMMMN
        NNMMMMNN
        NNMMMMNN
        NNNNNNNN
        ONNNNNNO
        OOOOOOOO
    """, k)
    m.add((4, 4, 4), (12, 12, 12), name="hood",
          faces={"north": north, "south": back, "east": side, "west": side, "down": "skip",
                 "up": drawn("""
                    LLLLLLLL
                    LLLLLLLL
                    LMMMMMML
                    LMMMMMML
                    MMMMMMMM
                    MMMMMMMM
                    MNNNNNNM
                    NNNNNNNN
                 """, k)})
    # rounded crown: hood fabric bunched over the top, a little back of centre
    m.add((5, 12, 6), (11, 12.5, 12), name="crown",
          faces={"north": drawn("LLLLLL", k), "south": drawn("MMMMMM", k), "east": drawn("LLLLLM", k),
                 "west": drawn("MLLLLL", k), "up": drawn("""
                    LLLLLL
                    LLLLLL
                    LMMMML
                    LMMMML
                    MMMMMM
                    MNNNNM
                 """, k), "down": "skip"})
    # fur frame around the opening, a full unit proud: a thick brow roll, uneven sides (the wearer's right
    # runs lower than the left) and two clumps that fall over the brow. An even ring of one
    # thickness read as a picture frame round the face in the first in-game review.
    m.add((4.5, 10, 3), (11.5, 11, 4), name="fur_brow",
          faces={"north": drawn("pqppqpq", k), "up": drawn("ppqpppq", k), "down": drawn("srrsrrs", k),
                 "east": drawn("q", k), "west": drawn("r", k), "south": "skip"})
    m.add((10.5, 5, 3), (11.5, 10, 4), name="fur_r",          # wearer's right (+x): long, down to the jaw
          faces={"north": drawn("p\nq\np\nq\nr", k), "east": drawn("q\nr\nq\nr\ns", k),
                 "west": drawn("r\ns\nr\ns\ns", k), "down": drawn("s", k), "south": "skip", "up": "skip"})
    m.add((4.5, 6, 3), (5.5, 10, 4), name="fur_l",            # wearer's left: shorter, ends at the cheek
          faces={"north": drawn("q\np\nq\nr", k), "east": drawn("r\ns\nr\ns", k),
                 "west": drawn("q\nr\nq\nr", k), "down": drawn("r", k), "south": "skip", "up": "skip"})
    # (a clump on the cheek was tried and read as a box stuck to the face in game: brow clumps only)
    for (x0, y0), nm in (((6.5, 9), "clump_brow1"), ((8.5, 9), "clump_brow2")):
        m.add((x0, y0, 3.25), (x0 + 1, y0 + 1, 4), name=nm,
              faces={"north": drawn("q" if nm != "clump_brow2" else "r", k), "east": drawn("r", k),
                     "west": drawn("r", k), "down": drawn("s", k), "up": drawn("p", k), "south": "skip"})
    # fur ruff at the throat: 9x2x9 ring, ragged lower edge
    ruff_side = drawn("""
        pqppqppqp
        qrqrsqrqr
    """, k)
    m.add((3.5, 3, 3.5), (12.5, 5, 12.5), name="ruff",
          faces={"north": drawn("""
                    pqppqppqp
                    qrq_r_qrq
                 """.replace("_", "s"), k), "south": ruff_side, "east": ruff_side, "west": ruff_side,
                 "up": drawn("""
                    ppqppqppq
                    q.......p
                    p.......q
                    q.......p
                    p.......q
                    q.......p
                    p.......q
                    q.......p
                    qppqppqpp
                 """.replace(".", "_"), k), "down": drawn("""
                    sssssssss
                    s.......s
                    s.......s
                    s.......s
                    s.......s
                    s.......s
                    s.......s
                    s.......s
                    sssssssss
                 """.replace(".", "_"), k)})
    # tail falling from the back of the hood over the nape
    m.add((6, 2, 12), (10, 9, 13), name="tail",
          faces={"south": drawn("""
                    MLLM
                    NMMN
                    NMMN
                    NMMN
                    NNNN
                    ONNO
                    _OO_
                 """, k), "east": drawn("M\nN\nN\nN\nN\nO\nO", k), "west": drawn("M\nN\nN\nN\nN\nO\nO", k),
                 "down": drawn("OOOO", k), "up": drawn("LLLL", k)})
    m.display = HEAD_DISPLAY
    return m, ("Tracker's hood (light hero): dark leather hood with an open face, white fur frame proud of the "
               "opening, a fur ruff at the throat and a short tail over the nape. Low rounded crown.")


# ============================================================================ robe: deep cowl, veil, mantle
def robe_cowl():
    """Hermit's cowl: grey wool cowl with a deep brim standing a full unit proud over the brow (the face sits in
    shadow), a peak that leans back in three steps, a navy veil over mouth and chin, and a short wool mantle
    falling onto the shoulders with a frost-embroidered (navy + frost) border. Cloth = low contrast, long soft
    folds, no specular."""
    k = K(ASHW, WOOL, NAVY, {"x": "frost.1", "y": "frost.0", "k": "ink.0", "i": "ink.2", "o": "ink.1"})
    m = Model("armor/robe_helmet_tundra")
    north = drawn("""
        66666666
        7______7
        7______7
        7______7
        7______7
        8______8
        8______8
        8______8
    """, k)
    side = drawn("""
        56666666
        66667666
        66677666
        66677766
        77777766
        77787777
        77887777
        88888888
    """, k)
    back = drawn("""
        66666666
        66766766
        67766776
        67766776
        77766777
        77877877
        78877887
        88888888
    """, k)
    m.add((4, 4, 4), (12, 12, 12), name="cowl",
          faces={"north": north, "south": back, "east": side, "west": side, "down": "skip",
                 "up": drawn("""
                    66666666
                    66666666
                    66666666
                    66666666
                    66666666
                    66666666
                    66666666
                    66666666
                 """, k)})
    # deep brim: 8 wide, 1.5 proud, 1 high, lit on top, dark underside (the shadow over the face)
    m.add((4, 10, 2.5), (12, 11, 4), name="brim",
          faces={"north": drawn("56666665", k), "up": drawn("66666666\n55555555", k),
                 "down": drawn("kkkkkkkk\niiiiiiii", k), "east": drawn("56", k), "west": drawn("65", k)})
    for x0, nm in ((4, "jamb_r"), (11, "jamb_l")):
        m.add((x0, 4, 2.5), (x0 + 1, 10, 4), name=nm,
              faces={"north": drawn("6\n6\n7\n7\n7\n8", k), "east": drawn("""
                        i6
                        i6
                        i7
                        i7
                        i7
                        i8
                     """ if nm == "jamb_r" else """
                        66
                        66
                        77
                        77
                        77
                        88
                     """, k), "west": drawn("""
                        66
                        66
                        77
                        77
                        77
                        88
                     """ if nm == "jamb_r" else """
                        6i
                        6i
                        7i
                        7i
                        7i
                        8i
                     """, k), "down": drawn("8\n8", k)})
    # veil over mouth and chin: navy wool (the colour of the mantle border and the robe's opening), soft
    # vertical folds. A white veil read as a white beard in the first in-game review.
    m.add((5, 4, 3.5), (11, 7, 4), name="veil",
          faces={"north": drawn("""
                    cbcccc
                    cbccbc
                    ccccbc
                 """, k), "up": drawn("bbbbbb", k), "down": drawn("cccccc", k)})
    # peak leaning back in three steps
    m.add((5, 12, 6), (11, 13, 12), name="peak1",
          faces={"north": drawn("555555", k), "south": drawn("666666", k), "east": drawn("556666", k),
                 "west": drawn("666655", k), "up": drawn("555555\n555555\n566665\n566665\n666666\n666666", k),
                 "down": "skip"})
    m.add((6, 13, 8), (10, 14, 12), name="peak2",
          faces={"north": drawn("5555", k), "south": drawn("6666", k), "east": drawn("5566", k),
                 "west": drawn("6655", k), "up": drawn("5555\n5665\n6666\n6666", k), "down": "skip"})
    m.add((7, 14, 10), (9, 15, 12), name="peak3",
          faces={"north": drawn("55", k), "south": drawn("66", k), "east": drawn("56", k), "west": drawn("65", k),
                 "up": drawn("55\n56", k), "down": "skip"})
    # mantle on the shoulders: 10x2x10 ring below the cowl, navy border with a frost stitch line
    mside = drawn("""
        6666666666
        bxbbxbbxbb
    """, k)
    m.add((3, 2.5, 3), (13, 4.5, 13), name="mantle",
          faces={"north": drawn("""
                    6666666666
                    bxbbxbbxbb
                 """, k), "south": mside, "east": mside, "west": mside,
                 "up": drawn("""
                    5555555555
                    5........5
                    5........5
                    5........5
                    5........5
                    5........5
                    5........5
                    5........5
                    5........5
                    5555555555
                 """.replace(".", "_"), k), "down": drawn("""
                    cccccccccc
                    c........c
                    c........c
                    c........c
                    c........c
                    c........c
                    c........c
                    c........c
                    c........c
                    cccccccccc
                 """.replace(".", "_"), k)})
    m.display = HEAD_DISPLAY
    return m, ("Hermit's cowl (robe hero): grey wool cowl with a deep brim shading the face, a peak leaning back "
               "in three steps, a navy wool veil over the mouth, a wool mantle with a navy/frost border.")


HELMS = {
    "armor/heavy_helmet_tundra": heavy_vanguard,
    "armor/heavy_helmet_tundra__cantor": heavy_cantor,
    "armor/light_helmet_tundra": light_hood,
    "armor/robe_helmet_tundra": robe_cowl,
}
