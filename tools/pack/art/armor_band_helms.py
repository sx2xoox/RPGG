"""3D helmets for every armor band and set (docs/ART.md "방어구 디자인 언어" -> "밴드 전개"). The tundra hero helmets
(armor_hero_helms.py) are the reference; this module carries the same construction to the other seven bands and
the four sets, so that every helmet in the game is a 3D head item:

    heavy (vanguard)   one closed / half-open helm per band, each with its own silhouette (see VANGUARD)
    heavy (cantor)     the bell helm in the band's metals, with one band feature on the bell (cantor())
    light              the tracker's hood in the band's leather and trim, with one band feature (hood())
    robe               the cowl in the band's cloth, with one band feature (cowl())
    sets               bellwarden_oath (heavy), windrunner (light), prism_sage (robe), ashen_choir (heavy)

Construction rules are the hero rules (armor_hero_helms.py docstring, ART.md "3D 투구"): the shell covers the
4..12 cube (or the hair shows), the narrowing parts sit above y 12, model north = the wearer's front, model
east (+x) = the wearer's right. North faces: column 0 = wearer's right. East faces: column 0 = back. West
faces: column 0 = front. Up faces: row 0 = front, column 0 = wearer's left. South faces: column 0 = wearer's
left. Down faces: row 0 = back.

Role letters (each band's key map P[band] fills them):
    w 1 2 3 4   plate metal, lit edge -> dark          B C D E   accent metal (bronze / gold / iron)
    a b c       band cloth, light -> dark              x y z     glow / gem (ember, void, frost, crystal)
    L M N O     hood leather / cloth                   p q r s   trim (fur, rope, scarf, embroidery)
    5 6 7 8 9   robe cloth                             A G H J   binding / veil / second cloth
    k i o       ink 0 / 2 / 1 (recesses, slits, outline)
"""
from __future__ import annotations

from armor_hero_helms import HEAD_DISPLAY, K, drawn, solid
from wb_model import Model

INK = {"k": "ink.0", "i": "ink.2", "o": "ink.1"}

# ---------------------------------------------------------------------------- band key maps
P = {
    # settlers: plain iron, mail, bronze fittings, tan leather, russet wool, rope
    "fields": K(INK, {
        "w": "physical.1", "1": "steel.3", "2": "steel.2", "3": "steel.1", "4": "steel.0",
        "B": "bronze.3", "C": "bronze.2", "D": "bronze.1", "E": "bronze.0",
        "a": "cloth.2", "b": "cloth.1", "c": "cloth.0",
        "x": "uncommon.2", "y": "uncommon.1", "z": "uncommon.0",
        "L": "uncommon.1", "M": "uncommon.0", "N": "xp.0", "O": "ink.3",
        "p": "leather.3", "q": "leather.2", "r": "leather.1", "s": "leather.0",
        "5": "cloth.2", "6": "cloth.1", "7": "cloth.0", "8": "ink.2", "9": "ink.1",
        "A": "parch.4", "G": "parch.3", "H": "parch.2", "J": "parch.1",
        "F": "physical.2", "T": "physical.1", "U": "common.2"}),
    # rust forest: corroded iron with bright iron on the worn edges, bronze teeth and cogs, bark, moss
    "rustwood": K(INK, {
        "w": "steel.3", "1": "rust.3", "2": "rust.2", "3": "rust.1", "4": "rust.0",
        "B": "bronze.3", "C": "bronze.2", "D": "bronze.1", "E": "bronze.0",
        "a": "xp.1", "b": "xp.0", "c": "ink.3",
        "x": "bronze.3", "y": "bronze.2", "z": "bronze.1",
        "L": "wood.2", "M": "wood.1", "N": "wood.0", "O": "ink.2",
        "p": "xp.1", "q": "xp.0", "r": "ink.4", "s": "ink.3",
        "5": "rust.2", "6": "rust.1", "7": "cloth.0", "8": "rust.0", "9": "ink.2",
        "A": "wood.3", "G": "wood.2", "H": "wood.1", "J": "wood.0",
        "F": "steel.2", "T": "steel.1", "U": "steel.0"}),
    # glass dunes: pale sky-glass plate in brass frames, sand cloth, gold coins, spectrum prisms
    "dunes": K(INK, {
        "w": "cyan.5", "1": "frost.2", "2": "cyan.4", "3": "cyan.3", "4": "cyan.2",
        "B": "gold.4", "C": "gold.3", "D": "gold.2", "E": "gold.1",
        "a": "parch.4", "b": "parch.3", "c": "parch.2",
        "x": "hp.2", "y": "lightning.1", "z": "vio.3",
        "L": "parch.4", "M": "parch.3", "N": "parch.2", "O": "parch.1",
        "p": "leather.2", "q": "leather.1", "r": "leather.0", "s": "ink.3",
        "5": "parch.5", "6": "parch.4", "7": "parch.3", "8": "parch.2", "9": "parch.1",
        "A": "gold.4", "G": "gold.3", "H": "gold.2", "J": "gold.1",
        "F": "cyan.4", "T": "cyan.3", "U": "cyan.2",
        "V": "cyan.2", "X": "cyan.1", "Y": "cyan.0"}),      # V X Y: the indigo-teal face veil (light hood)
    # ash mire: soot steel, ember light in every crack, charred maroon cloth, small gold bells
    "mire": K(INK, {
        "w": "ash.4", "1": "ash.3", "2": "ash.2", "3": "ash.1", "4": "ash.0",
        "B": "steel.2", "C": "steel.1", "D": "steel.0", "E": "ink.1",
        "a": "cloth.1", "b": "cloth.0", "c": "ink.2",
        "x": "fire.2", "y": "fire.1", "z": "fire.0",
        "L": "ash.3", "M": "ash.2", "N": "ash.1", "O": "ash.0",
        "p": "xp.1", "q": "xp.0", "r": "ink.4", "s": "ink.3",
        "5": "ash.4", "6": "ash.3", "7": "ash.2", "8": "ash.1", "9": "ash.0",
        "A": "gold.4", "G": "gold.3", "H": "gold.2", "J": "gold.1",
        "F": "cloth.1", "T": "cloth.0", "U": "ink.2"}),
    # the deep: violet void steel, glowing fissures, horns and hooks, ink wraps
    "deep": K(INK, {
        "w": "vio.3", "1": "vio.2", "2": "vio.1", "3": "vio.0", "4": "ink.1",
        "B": "steel.2", "C": "steel.1", "D": "steel.0", "E": "ink.1",
        "a": "vio.2", "b": "vio.1", "c": "vio.0",
        "x": "void.2", "y": "void.1", "z": "void.0",
        "L": "vio.2", "M": "vio.1", "N": "vio.0", "O": "ink.1",
        "p": "ink.6", "q": "ink.5", "r": "ink.4", "s": "ink.3",
        "5": "vio.3", "6": "vio.2", "7": "vio.1", "8": "vio.0", "9": "ink.1",
        "A": "ink.6", "G": "ink.5", "H": "ink.4", "J": "ink.3",
        "F": "bronze.2", "T": "bronze.1", "U": "bronze.0"}),
    # belfry: bright steel, engraved gold, crimson cloth, ruby; the silent order's black and violet (robe)
    "belfry": K(INK, {
        "w": "physical.2", "1": "steel.3", "2": "steel.2", "3": "steel.1", "4": "steel.0",
        "B": "gold.4", "C": "gold.3", "D": "gold.2", "E": "gold.1",
        "a": "hp.2", "b": "hp.1", "c": "hp.0",
        "x": "hp.3", "y": "hp.2", "z": "hp.1",
        "L": "ink.5", "M": "ink.4", "N": "ink.3", "O": "ink.2",
        "p": "hp.2", "q": "hp.1", "r": "hp.0", "s": "ink.2",
        "5": "ink.6", "6": "ink.5", "7": "ink.4", "8": "ink.3", "9": "ink.2",
        "A": "vio.3", "G": "vio.2", "H": "vio.1", "J": "vio.0",
        "F": "gold.5", "T": "gold.4", "U": "gold.3"}),
    # resonant: deep teal enamel, gold rings, cream silk, faceted resonance crystals
    "resonant": K(INK, {
        "w": "cyan.4", "1": "cyan.3", "2": "cyan.2", "3": "cyan.1", "4": "cyan.0",
        "B": "gold.4", "C": "gold.3", "D": "gold.2", "E": "gold.1",
        "a": "parch.5", "b": "parch.4", "c": "parch.3",
        "x": "cyan.5", "y": "cyan.4", "z": "cyan.3",
        "L": "cyan.2", "M": "cyan.1", "N": "cyan.0", "O": "ink.1",
        "p": "gold.4", "q": "gold.3", "r": "gold.2", "s": "gold.1",
        "5": "cyan.3", "6": "cyan.2", "7": "cyan.1", "8": "cyan.0", "9": "ink.1",
        "A": "parch.5", "G": "parch.4", "H": "parch.3", "J": "parch.2",
        "F": "physical.2", "T": "cyan.5", "U": "cyan.4"}),
}

# sets (set colour rarity.set is used only on sets)
PS = {
    "bellwarden_oath": K(INK, {
        "w": "physical.2", "1": "steel.3", "2": "steel.2", "3": "steel.1", "4": "steel.0",
        "B": "gold.4", "C": "gold.3", "D": "gold.2", "E": "gold.1",
        "a": "set.2", "b": "set.1", "c": "set.0", "x": "set.3", "y": "set.2", "z": "set.1"}),
    "ashen_choir": K(INK, {
        "w": "ash.4", "1": "ash.3", "2": "ash.2", "3": "ash.1", "4": "ash.0",
        "B": "holy.2", "C": "holy.1", "D": "holy.0", "E": "gold.1",
        "a": "common.3", "b": "common.2", "c": "common.1",
        "x": "holy.2", "y": "holy.1", "z": "holy.0"}),
    "windrunner": K(INK, {
        "L": "leather.2", "M": "leather.1", "N": "leather.0", "O": "ink.2",
        "p": "set.3", "q": "set.2", "r": "set.1", "s": "set.0",
        "1": "steel.3", "2": "steel.2", "3": "steel.1",
        "A": "physical.2", "G": "common.2", "H": "common.1", "J": "common.0",
        "B": "leather.3", "C": "leather.2", "D": "leather.1", "E": "leather.0",
        "F": "physical.2", "T": "physical.1", "U": "common.2"}),
    "prism_sage": K(INK, {
        "5": "common.3", "6": "common.2", "7": "common.1", "8": "ink.5", "9": "ink.4",
        "a": "epic.2", "b": "epic.1", "c": "epic.0",
        "x": "set.3", "y": "set.2", "z": "set.1",
        "A": "hp.2", "G": "lightning.1", "H": "cyan.4", "J": "vio.3",
        "B": "gold.4", "C": "gold.3", "D": "gold.2", "E": "gold.1", "F": "physical.2"}),
}


# ---------------------------------------------------------------------------- helpers
def doc_line(doc, band):
    """The docstring line that starts with the band name (the band's feature), or ''."""
    for line in doc.splitlines():
        t = line.strip()
        if t.startswith(band + " "):
            return t[len(band):].strip()
    return ""


def ring(n, edge, fill="_"):
    """n x n up/down face of a hollow ring box: the edge letter round a transparent centre."""
    rows = [edge * n] + [edge + fill * (n - 2) + edge for _ in range(n - 2)] + [edge * n]
    return "\n".join(rows)


def checker(w, h, a, b, phase=0):
    """Mail rings as a 1 px two-tone checker (rows top -> bottom)."""
    return "\n".join("".join(a if (x + y + phase) % 2 == 0 else b for x in range(w)) for y in range(h))


def step(m, k, x0, y0, z0, x1, y1, z1, name, side, up, back=None, east=None, west=None):
    """A box seen from the four sides + top (crown steps, plates). side / up are row strings."""
    m.add((x0, y0, z0), (x1, y1, z1), name=name,
          faces={"north": drawn(side, k), "south": drawn(back or side, k),
                 "east": drawn(east or _sw(side, z1 - z0), k), "west": drawn(west or _sw(side, z1 - z0), k),
                 "up": drawn(up, k), "down": "skip"})


def _sw(rows, d):
    """Side rows of depth d derived from the first column of a front drawing (same tone per row)."""
    import math
    d = int(math.ceil(d - 1e-6))
    out = []
    for r in [r.strip() for r in rows.split("\n") if r.strip()]:
        out.append(r[0] * d)
    return "\n".join(out)


def box(m, k, frm, to, name, **faces):
    spec = {}
    for d, v in faces.items():
        spec[d] = v if v == "skip" else drawn(v, k)
    m.add(frm, to, name=name, faces=spec)


# ============================================================================ heavy (vanguard), one per band
def heavy_fields():
    """Settler's nasal cap over a mail coif: the oldest, plainest helm in the game. Open face (the wearer is a
    person, not a machine), an iron cap in four riveted segments with bronze spangen strips that run unbroken
    from the brow band to the knob, a nasal bar, and a mail coif that hangs to the shoulders as an aventail.
    Mail (1 px checker) is darker than the plates around it. Silhouette: a low point and a wide mail skirt."""
    k = P["fields"]
    m = Model("armor/heavy_helmet_fields")
    # coif: mail all round, face opening y 5..9 (rows 3..6), chin covered
    north = drawn("""
        32323232
        23232323
        32323232
        3______2
        2______3
        3______2
        2______3
        43434343
    """, k)
    side = drawn(checker(8, 7, "2", "3") + "\n" + "43434343", k)
    m.add((4, 4, 4), (12, 12, 12), name="coif",
          faces={"north": north, "south": side, "east": side, "west": side, "down": "skip",
                 "up": drawn(checker(8, 8, "3", "3"), k)})
    # leather edge round the face opening (stands 0.25 proud so it reads as a padded rim)
    box(m, k, (4.75, 5, 3.75), (5.5, 9, 4), "rim_r", north="r\nq\nr\nr", east="q\nr\nr\ns",
        west="q\nr\nr\ns", down="s")
    box(m, k, (10.5, 5, 3.75), (11.25, 9, 4), "rim_l", north="q\nq\nr\nr", east="q\nr\nr\ns",
        west="q\nr\nr\ns", down="s")
    box(m, k, (5.5, 4.5, 3.75), (10.5, 5.5, 4), "rim_chin", north="rqqqr", up="qqqqq", down="sssss")
    # aventail: the coif falling onto the shoulders, longer at the back
    av = checker(9, 2, "3", "4", 1)
    m.add((3.5, 2.5, 3.5), (12.5, 4.5, 12.5), name="aventail",
          faces={"north": drawn(av, k), "south": drawn(checker(9, 2, "3", "4"), k),
                 "east": drawn(av, k), "west": drawn(av, k),
                 "up": drawn(ring(9, "2"), k), "down": drawn(ring(9, "4"), k)})
    m.add((5, 1.5, 12), (11, 2.5, 12.5), name="aventail_back",
          faces={"south": drawn("434343", k), "down": drawn("444444", k), "east": drawn("4", k),
                 "west": drawn("4", k)})
    # cap: four segments; bronze strips at the front, back and both sides, bronze brow band
    capf = """
        2111B1112
        3222C2223
        DCCCBCCCD
    """
    m.add((3.5, 9, 3.5), (12.5, 12, 12.5), name="cap",
          faces={"north": drawn(capf, k), "south": drawn("""
                    2222C2222
                    3333C3333
                    DCCCCCCCD
                 """, k), "east": drawn(capf, k), "west": drawn(capf, k), "down": "skip",
                 "up": drawn("""
                    w111C111w
                    1.......1
                    1.......1
                    1.......1
                    C.......C
                    1.......1
                    1.......1
                    1.......1
                    w111C1112
                 """.replace(".", "2"), k)})
    step(m, k, 4.5, 12, 4.5, 11.5, 13, 11.5, "cap2", "w11B11w", """
        w11B112
        1222222
        1222222
        B22222C
        1222222
        1222222
        2222C22
    """, back="222C222")
    step(m, k, 5.5, 13, 5.5, 10.5, 14, 10.5, "cap3", "11B11", """
        w1B11
        12222
        B222C
        12222
        22C22
    """, back="22C22")
    step(m, k, 6.5, 14, 6.5, 9.5, 15, 9.5, "cap4", "1B1", "wB1\nB2C\n2C2", back="2C2")
    box(m, k, (7.5, 15, 7.5), (8.5, 15.5, 8.5), "knob", north="B", south="D", east="C", west="C", up="B")
    # nasal: from the brow band down over the nose
    box(m, k, (7.5, 6, 3), (8.5, 10, 3.5), "nasal", north="C\n1\n2\n3", east="D\n2\n3\n4",
        west="D\n2\n3\n4", down="4", up="B")
    m.display = HEAD_DISPLAY
    return m, ("Settler's nasal helm (fields heavy): segmented iron cap with bronze spangen strips and brow band, "
               "nasal bar, mail coif with a leather face rim, mail aventail on the shoulders.")


def heavy_rustwood():
    """Rust-iron barbute: a tall rounded can with the Y opening of a barbute (the eyes and mouth show through
    one continuous cut-out: an open helm, not a face of holes), a bronze saw-tooth comb from brow to nape (the
    rustwood mark - a saw blade reads from the side at 25 m), a single bronze cog boss on the wearer's left
    temple (asymmetric), and a flared neck rim. Worn edges show bright iron (w) where the rust has rubbed off:
    on the lit top edges and round the opening."""
    k = P["rustwood"]
    m = Model("armor/heavy_helmet_rustwood")
    front = drawn("""
        21111112
        32222223
        32222223
        3______3
        32____23
        322__223
        332__233
        433__334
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
    m.add((4, 4, 4), (12, 12, 12), name="can",
          faces={"north": front, "south": back, "east": side, "west": side, "down": solid(8, 8, "ink.1"),
                 "up": drawn("""
                    w111111w
                    12222221
                    12222221
                    12222221
                    12222221
                    12222221
                    12222221
                    21111112
                 """, k)})
    # rounded crown above the can
    step(m, k, 4.5, 12, 4.5, 11.5, 13, 11.5, "crown", "w11111w", """
        w11111w
        1222221
        1222221
        1222221
        1222221
        1222221
        2222222
    """, back="2222222")
    # saw comb: a bronze blade from brow to nape, its upper edge cut into teeth (transparent notches on every
    # face of the blade, so the teeth read from the side, the front and above)
    m.add((7.5, 13, 4.5), (8.5, 15, 11.5), name="saw",
          faces={"east": drawn("__B_B_B\nCCCCCCC", k), "west": drawn("B_B_B__\nCCCCCCC", k),
                 "north": drawn("B\nC", k), "south": drawn("_\nD", k), "up": drawn("B\n_\nB\n_\nB\n_\n_", k),
                 "down": "skip"})
    # flared neck rim
    m.add((3.5, 3.5, 3.5), (12.5, 4.5, 12.5), name="rim",
          faces={"north": drawn("333333333", k), "south": drawn("444444444", k),
                 "east": drawn("344444443", k), "west": drawn("344444443", k),
                 "up": drawn(ring(9, "2"), k), "down": drawn(ring(9, "4"), k)})
    m.display = HEAD_DISPLAY
    return m, ("Rust-iron barbute (rustwood heavy): Y opening with worn bright-iron edges, bronze saw-tooth comb, "
               "one bronze cog boss on the left temple, flared neck rim.")


def heavy_dunes():
    """Glass-steel spired helm: a domed cap of pale sky glass in a brass frame, stepping up to a tall brass
    spire (the dunes mark: the tallest point of any heavy helm), a brass brow band with a nasal, glass cheek
    plates, and a sand-cloth havelock that hangs from the rim over the ears and the nape to the shoulders.
    A diagonal glint streak (w) crosses the dome on the lit side only - glass, not polished steel."""
    k = P["dunes"]
    m = Model("armor/heavy_helmet_dunes")
    front = drawn("""
        1w222222
        w2222223
        DCCBCCCD
        3______3
        2______3
        3______4
        3______4
        4______4
    """, k)
    side = drawn("""
        1w222222
        2w222222
        DCCCCCCD
        22222222
        23222222
        33322222
        33333333
        44444444
    """, k)
    m.add((4, 4, 4), (12, 12, 12), name="can",
          faces={"north": front, "south": side, "east": side, "west": side, "down": "skip",
                 "up": drawn(checker(8, 8, "2", "2"), k)})
    # dome in three glass steps with brass seams, glint on the front-left
    step(m, k, 4.5, 12, 4.5, 11.5, 13, 11.5, "dome1", "w122223", """
        w12222D
        1w2222D
        12w222D
        DDDDDDD
        1222223
        1222223
        2222233
    """, back="2222233")
    step(m, k, 5.5, 13, 5.5, 10.5, 14, 10.5, "dome2", "w1223", """
        w122D
        1w22D
        DDDDD
        12223
        22233
    """, back="22333")
    step(m, k, 6.5, 14, 6.5, 9.5, 15, 9.5, "dome3", "w12", "w1D\n1DD\n2D3", back="223")
    # brass spire with a collar and a pointed finial
    box(m, k, (7, 15, 7), (9, 15.5, 9), "collar", north="BC", south="CD", east="CD", west="BC", up="BC\nCD")
    box(m, k, (7.5, 15.5, 7.5), (8.5, 18, 8.5), "spire", north="B\nB\nC", south="C\nD\nD", east="C\nC\nD",
        west="B\nC\nD", up="B")
    box(m, k, (7.75, 18, 7.75), (8.25, 19, 8.25), "finial", north="B", south="C", east="C", west="B", up="B")
    # nasal (brass) and glass cheek plates hinged at the brow band
    box(m, k, (7.5, 6.5, 3.25), (8.5, 10, 3.75), "nasal", north="B\nC\nC\nD", east="C\nD\nD\nE",
        west="C\nD\nD\nE", down="E", up="B")
    for x0, nm in ((10.5, "cheek_r"), (4, "cheek_l")):
        box(m, k, (x0, 5, 3.5), (x0 + 1.5, 9, 4), nm, north="w2\n23\n33\n34", down="44", up="DD",
            east="2\n3\n3\n4", west="2\n3\n3\n4")
    # havelock: sand cloth from the rim to the shoulders, ragged hem cut into the bottom row
    hav_side = """
        aaaaaaa
        abaabab
        bbabbab
        bbbbbbb
        bcbbcbb
        cbc_cbc
    """
    m.add((3.5, 3, 5.5), (4, 9, 12.5), name="havelock_l",
          faces={"west": drawn(hav_side, k), "east": drawn(hav_side, k), "north": drawn("a\nb\nb\nb\nc\nc", k)})
    m.add((12, 3, 5.5), (12.5, 9, 12.5), name="havelock_r",
          faces={"east": drawn(hav_side, k), "west": drawn(hav_side, k), "north": drawn("a\nb\nb\nb\nc\nc", k)})
    m.add((3.5, 3, 12), (12.5, 9, 12.5), name="havelock_back",
          faces={"south": drawn("""
                    aaaaaaaaa
                    abaabaaba
                    bbabbabba
                    bbbbbbbbb
                    bcbbcbbcb
                    c_cbc_cbc
                 """, k), "north": drawn(checker(9, 6, "c", "c"), k)})
    m.display = HEAD_DISPLAY
    return m, ("Glass-steel spired helm (dunes heavy): sky-glass dome in brass seams with a glint, tall brass spire, "
               "brass brow band and nasal, glass cheek plates, ragged sand-cloth havelock.")


def heavy_mire():
    """Soot-steel bucket helm: a flat-topped great helm with a lid that stands out past the can (flat top =
    the mire silhouette), a centre ridge, an ember-lit sight slit (fire inside the helm, the brightest pixels on
    a black helm), breaths on the wearer's right cheek, and a charred maroon mantling that falls ragged from
    under the lid down the back - burnt at the hem."""
    k = P["mire"]
    m = Model("armor/heavy_helmet_mire")
    front = drawn("""
        21111112
        32222223
        3zyxxyz3
        33322333
        3kk32333
        33332333
        3kk32333
        43333334
    """, k)
    side = drawn("""
        21111112
        32222222
        3z222222
        32222223
        33222223
        33322233
        33333333
        43333334
    """, k)
    m.add((4, 4, 4), (12, 12, 12), name="can",
          faces={"north": front, "south": drawn(checker(8, 8, "3", "3"), k), "east": side, "west": side,
                 "down": solid(8, 8, "ink.1"), "up": drawn(checker(8, 8, "2", "2"), k)})
    # breaths: a tight cluster on the wearer's right cheek (north col 0..2), drawn into the can face above
    # flat lid: 9x1x9, a full half unit past the can on every side
    m.add((3.5, 12, 3.5), (12.5, 13, 12.5), name="lid",
          faces={"north": drawn("w1111111w", k), "south": drawn("222222222", k), "east": drawn("211111112", k),
                 "west": drawn("211111112", k), "down": drawn(ring(9, "4"), k), "up": drawn("""
                    w1111111w
                    122222221
                    122222221
                    122222221
                    122222221
                    122222221
                    122222221
                    122222221
                    222222222
                 """, k)})
    box(m, k, (6, 13, 6), (10, 13.5, 10), "boss", north="1111", south="2222", east="1112", west="2111",
        up="w111\n1111\n1111\n2222")
    # centre ridge: the slit runs over it (one continuous line)
    box(m, k, (7.5, 4, 3.5), (8.5, 12, 4), "ridge", north="w\n1\nx\n2\n2\n3\n3\n4", east="1\n2\nk\n2\n3\n3\n3\n4",
        west="1\n2\nk\n2\n3\n3\n3\n4", down="4", up="w")
    # mantling: charred maroon cloth from under the lid at the back, ragged burnt hem
    m.add((4, 2, 12), (12, 12, 13), name="mantling",
          faces={"south": drawn("""
                    aaaaaaaa
                    abaabaab
                    bbabbaba
                    babbabbb
                    bbbbbbbb
                    bbcbbcbb
                    bcbbcbbc
                    cbccbcbc
                    zcczcc_c
                    _z__z___
                 """, k), "east": drawn("a\nb\nb\nb\nb\nb\nc\nc\nz\n_", k),
                 "west": drawn("a\nb\nb\nb\nb\nb\nc\nc\nz\n_", k), "down": "skip", "north": "skip"})
    m.display = HEAD_DISPLAY
    return m, ("Soot-steel bucket helm (mire heavy): flat lid standing past the can, centre ridge, ember-lit sight "
               "slit, breaths on one cheek, charred maroon mantling with a burnt ragged hem.")


def heavy_deep():
    """Void-steel horned helm: a closed helm whose visor drops to a point under the chin, two heavy horns that
    leave the temples, sweep out and up and turn their tips forward (the deep mark: the widest heavy helm),
    three hooked spines down the crown, and one glowing sight slit with a fissure that climbs to the brow. The
    plate is kept dark so the void glow is the brightest thing on the helm."""
    k = P["deep"]
    m = Model("armor/heavy_helmet_deep")
    front = drawn("""
        21111112
        32222x23
        322222x3
        3zyxxyz3
        33222233
        33322333
        33332333
        43333334
    """, k)
    side = drawn("""
        21111112
        32222222
        32222222
        3z222223
        33222223
        33322233
        33333333
        43333334
    """, k)
    m.add((4, 4, 4), (12, 12, 12), name="can",
          faces={"north": front, "south": side, "east": side, "west": side, "down": solid(8, 8, "ink.1"),
                 "up": drawn(checker(8, 8, "2", "2"), k)})
    step(m, k, 4.5, 12, 4.5, 11.5, 13, 11.5, "crown", "w11111w", """
        w11111w
        1222221
        1222221
        1222221
        1222221
        1222221
        2222222
    """, back="2222222")
    # visor point under the chin
    box(m, k, (5, 3, 3.5), (11, 4, 4), "chin", north="333333", down="444444", east="4", west="4")
    box(m, k, (6.5, 2, 3.5), (9.5, 3, 4), "chin2", north="434", down="444", east="4", west="4")
    # horns (wearer's right built at +x, mirrored for the left): a thick root on the temple, a segment
    # tilted up and out, an upright shaft, and a tip that turns forward. Lit tops, dark undersides; the
    # horn is horn (bone-dark violet with a pale ridge), not plate.
    for s in (1, -1):
        def X(a, b):
            return (a, b) if s > 0 else (16 - b, 16 - a)
        xa, xb = X(11.5, 14)
        box(m, k, (xa, 8.5, 6), (xb, 10.5, 9), f"horn{s}_root", north=("112" if s > 0 else "211") + "\n" + ("334" if s > 0 else "433"),
            south=("223" if s > 0 else "322") + "\n" + ("444"), up="w11\nw11\n111" if s > 0 else "11w\n11w\n111",
            down="333\n333\n333", **({"east": "111\n334"} if s > 0 else {"west": "111\n433"}))
        xa, xb = X(13, 15.5)
        piv = (13, 10, 7.5) if s > 0 else (3, 10, 7.5)
        m.add((xa, 9.5, 6.25), (xb, 11.5, 8.75), name=f"horn{s}_mid", rot=("z", 22.5 * s, piv),
              faces={"north": drawn("w11\n233" if s > 0 else "11w\n332", k),
                     "south": drawn("122\n344" if s > 0 else "221\n443", k),
                     "up": drawn("ww1\nw11\n111" if s > 0 else "1ww\n11w\n111", k),
                     "down": drawn("333\n333\n333", k),
                     ("east" if s > 0 else "west"): drawn("111\n333", k)})
        xa, xb = X(14.5, 16.5)
        box(m, k, (xa, 11, 6.5), (xb, 13.5, 8.5), f"horn{s}_up", north="w1\n12\n23" if s > 0 else "1w\n21\n32",
            south="12\n23\n34" if s > 0 else "21\n32\n43", up="w1\n11" if s > 0 else "1w\n11",
            east="11\n22\n33", west="11\n22\n33")
        xa, xb = X(14.75, 16.25)
        box(m, k, (xa, 13, 4.5), (xb, 14.5, 7), f"horn{s}_tip", north="w1\n12" if s > 0 else "1w\n21",
            up="ww\nw1\n11", down="33\n33\n33", east="2w1\n322", west="1w2\n223", south="skip")
        xa, xb = X(15, 16)
        box(m, k, (xa, 13.5, 3.5), (xb, 14.5, 4.5), f"horn{s}_point", north="w", up="w", down="3",
            east="1", west="1")
    # hooked spines down the crown
    for i, (z, h) in enumerate(((5.5, 2), (8, 1.5), (10.5, 1))):
        box(m, k, (7.5, 13, z), (8.5, 13 + h, z + 1.5), f"spine{i}",
            east="w1\n12" if h > 1 else "12", west="1w\n21" if h > 1 else "21",
            north="1\n2" if h > 1 else "1", south="3\n4" if h > 1 else "3", up="w\nw" if i == 0 else "1\n1")
    m.display = HEAD_DISPLAY
    return m, ("Void-steel horned helm (deep heavy): closed helm with a pointed chin, heavy horns sweeping out and up "
               "with forward-turned tips, three hooked spines down the crown, one glowing slit with a fissure.")


def heavy_belfry():
    """Bright-steel close helm of the belfry wardens: a round skull with a lifting visor whose upper edge is
    a sharp horizontal brow (no beak - that is the tundra helm's), an engraved gold band carrying a small
    gold bell on the brow, a plain lower visor plate, a gold-edged gorget, and a
    crimson plume rising from a gold socket at the back of the crown and falling back over the nape (the
    belfry mark: colour and movement above the head). One ruby in the plume socket."""
    k = P["belfry"]
    m = Model("armor/heavy_helmet_belfry")
    front = drawn("""
        21111112
        32222223
        DCCBBCCD
        3kkkkkk3
        11111111
        32222223
        32222223
        43333334
    """, k)
    side = drawn("""
        21111112
        32222222
        DCCCCCCD
        32222223
        32222223
        33222223
        33322233
        43333334
    """, k)
    back = drawn("""
        21111112
        32222223
        DCCCCCCD
        32222223
        33222233
        33322333
        33333333
        44444444
    """, k)
    m.add((4, 4, 4), (12, 12, 12), name="skull",
          faces={"north": front, "south": back, "east": side, "west": side, "down": solid(8, 8, "ink.1"),
                 "up": drawn(checker(8, 8, "2", "2"), k)})
    step(m, k, 4.5, 12, 4.5, 11.5, 13, 11.5, "crown", "w11111w", """
        w11111w
        1222221
        1222221
        1222221
        1222221
        1222221
        2222222
    """, back="2222222")
    step(m, k, 5.5, 13, 5.5, 10.5, 13.5, 10.5, "crown2", "w111w", "w111w\n12221\n12221\n12221\n22222",
         back="22222")
    # bell on the brow: a small gold bell standing proud of the band
    box(m, k, (6.5, 9, 3.25), (9.5, 11.5, 3.75), "bell", north="_B_\nBCD\nCDE",
        up="BCD", east="C\nC\nD", west="B\nC\nD", down="EEE")
    # visor: the lower face plate, half a unit proud, sharp brow ledge on top. Plain: a 1 x 2 breath slot read as a
    # hole, two side by side as a second pair of eyes under the slit (art-director critique)
    box(m, k, (4, 4.5, 3.5), (12, 7.5, 4), "visor", north="w1111112\n32222223\n33222233", up="wwwwwwww",
        down="44444444", east="1\n3\n4", west="1\n3\n4")
    # gorget with a gold edge
    m.add((3.5, 3, 3.5), (12.5, 4.5, 12.5), name="gorget",
          faces={"north": drawn("DCCCBCCCD\n333333333", k), "south": drawn("DCCCCCCCD\n444444444", k),
                 "east": drawn("DCCCCCCCD\n344444443", k), "west": drawn("DCCCCCCCD\n344444443", k),
                 "up": drawn(ring(9, "C"), k), "down": drawn(ring(9, "4"), k)})
    # plume socket (gold, ruby) and the crimson plume sweeping back and down
    box(m, k, (7, 13.5, 9), (9, 14.5, 11), "socket", north="xC", south="CD", east="CD", west="BC", up="BC\nCD")
    box(m, k, (7.25, 14.5, 9.25), (8.75, 17, 10.75), "plume1", north="ab\nab\nbb", south="bc\nbc\ncc",
        east="ab\nbb\nbc", west="ab\nab\nbb", up="aa\nab")
    box(m, k, (7.25, 15.5, 10.75), (8.75, 16.5, 13), "plume2", up="aa\nab\nbb", down="cc\ncc\ncc",
        east="abb", west="bba", south="bc", north="skip")
    box(m, k, (7.25, 13.5, 13), (8.75, 16, 14), "plume3", south="ab\nbb\nbc", east="a\nb\nc", west="a\nb\nc",
        up="ab", down="cc", north="bc\ncc\ncc")
    box(m, k, (7.5, 12, 13.25), (8.5, 13.5, 14), "plume4", south="b\nc", east="b\nc", west="b\nc", down="c",
        north="c\nc")
    m.display = HEAD_DISPLAY
    return m, ("Belfry warden close helm (belfry heavy): bright steel skull with a gold band and a gold bell on the "
               "brow, a sharp visor ledge over a plain lower plate, gold-edged gorget, crimson plume in a ruby socket.")


def heavy_resonant():
    """Teal-enamel crowned helm: the last band's helm is smooth and calm - a rounded skull of deep teal enamel
    in a gold frame (gold keel and gold circlet), one wide sight slit that glows pale cyan, and a crown of three
    faceted resonance crystals standing on the circlet over the brow (the tallest in the middle, the side ones
    leaning out). Two gold rings hang at the temples. Crystal faces use two tones split on the diagonal so
    they read as facets, not boxes."""
    k = P["resonant"]
    m = Model("armor/heavy_helmet_resonant")
    front = drawn("""
        21111112
        32222223
        DCCCBCCD
        32222223
        4xxxxxx4
        32222223
        33222233
        43322334
    """, k)
    side = drawn("""
        21111112
        32222222
        DCCCCCCD
        32222223
        3x222223
        33222223
        33322233
        43333334
    """, k)
    back = drawn("""
        21111112
        32222223
        DCCCCCCD
        32222223
        33222233
        33322333
        33333333
        44444444
    """, k)
    m.add((4, 4, 4), (12, 12, 12), name="skull",
          faces={"north": front, "south": back, "east": side, "west": side, "down": solid(8, 8, "ink.1"),
                 "up": drawn("""
                    w111111w
                    12222221
                    12222221
                    12222221
                    12222221
                    12222221
                    12222221
                    21111112
                 """, k)})
    step(m, k, 4.5, 12, 4.5, 11.5, 12.5, 11.5, "crown", "w11111w", """
        w11111w
        1222221
        1222221
        1222221
        1222221
        1222221
        2222222
    """, back="2222222")
    # circlet: a gold band half a unit proud at the brow line
    m.add((3.5, 9, 3.5), (12.5, 10, 12.5), name="circlet",
          faces={"north": drawn("DCCCBCCCD", k), "south": drawn("DDCCCCCDD", k), "east": drawn("DCCCCCCCD", k),
                 "west": drawn("DCCCCCCCD", k), "up": drawn(ring(9, "B"), k), "down": drawn(ring(9, "E"), k)})
    # crystals on the circlet: centre tall, sides leaning out (faceted: two tones split down the middle)
    box(m, k, (7.25, 10, 3), (8.75, 14, 4), "crystal_c", north="xF\nxy\nyz\nyz", east="y\ny\nz\nz",
        west="x\nx\ny\ny", up="Fx", south="zz\nzz\nzz\nzz", down="zz")
    box(m, k, (7.5, 14, 3.25), (8.5, 15, 3.75), "crystal_tip", north="F", east="y", west="x", up="F",
        south="z")
    for x0, nm, rot in ((9.5, "crystal_r", -22.5), (5.5, "crystal_l", 22.5)):
        m.add((x0, 10, 3.25), (x0 + 1, 12.5, 3.75), name=nm, rot=("z", rot, (x0 + 0.5, 10, 3.5)),
              faces={"north": drawn("F\nx\ny", k), "east": drawn("y\ny\nz", k), "west": drawn("x\nx\ny", k),
                     "up": drawn("x", k), "south": drawn("z\nz\nz", k)})
    # second crown step: the skull is round, not a box
    step(m, k, 5.5, 12.5, 5.5, 10.5, 13, 10.5, "crown2", "w111w", "w111w\n12221\n12221\n12221\n22222",
         back="22222")
    # swept crystal fins at the temples: a gold leading edge rising from the brow toward the back, faceted
    # crystal behind it (a triangle cut by transparency - no rotation needed)
    for x0, nm in ((12, "fin_r"), (3.5, "fin_l")):
        east = "B____\nxCB__\nzyxCB"
        west = "____B\n__BCx\nBCxyz"
        m.add((x0, 9.5, 6), (x0 + 0.5, 12.5, 11), name=nm,
              faces={"east": drawn(east, k), "west": drawn(west, k),
                     "up": drawn("_\n_\n_\n_\nB", k), "down": drawn("z\nz\nz\nz\nz", k),
                     "north": drawn("_\n_\nB", k), "south": drawn("B\nx\nz", k)})
    # nape guard: one lame flaring over the neck at the back, gold edge
    m.add((4, 3, 11.5), (12, 5, 13), name="nape",
          faces={"south": drawn("11111111\nDCCCCCCD", k), "up": drawn("11111111\nw111111w", k),
                 "down": drawn("44444444\n44444444", k), "east": drawn("12\nDC", k), "west": drawn("21\nCD", k)})
    m.display = HEAD_DISPLAY
    return m, ("Teal-enamel crowned helm (resonant heavy): deep teal skull with a gold keel and circlet, one glowing "
               "sight slit, three faceted resonance crystals over the brow, gold rings at the temples.")


# ============================================================================ heavy (cantor): the bell helm per band
def cantor(band, k=None, ident=None):
    """The cantor's bell helm (armor_hero_helms.heavy_cantor) in the band's metals: plate metal for the
    waist, shoulder and crown, the accent metal for the sound bow, lip and canon. One band feature per helm:
        fields    rope-bound canon (leather), plain iron
        rustwood  the sound bow cut into cog teeth
        dunes     a sand havelock behind the bell, brass spire-canon
        mire      the T crack glows with ember light
        deep      the T crack glows void
        belfry    gold bell metal, a ruby in the canon, a crimson bell rope down the back
        resonant  a resonance crystal stands in place of the canon loop"""
    k = k or P[band]
    glow = band in ("mire", "deep")
    t = "x" if glow else "k"      # the crack
    u = "y" if glow else "k"
    m = Model(ident or f"armor/heavy_helmet_{band}__cantor")
    front = drawn(f"""
        21111112
        32222223
        32222223
        3{t}{t}{t}{t}{t}{t}3
        322{u}{u}223
        322{u}{u}223
        3333{u}333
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
                 "up": drawn("w111111w\n" + "12222221\n" * 6 + "w111111w", k)})
    sh = drawn("w1111w", k)
    m.add((5, 12, 5), (11, 13, 11), name="shoulder",
          faces={"north": sh, "south": drawn("122221", k), "east": sh, "west": sh, "down": "skip",
                 "up": drawn("w1111w\n122221\n122221\n122221\n122221\nw1111w", k)})
    m.add((6, 13, 6), (10, 14, 10), name="crown",
          faces={"north": drawn("1ww1", k), "south": drawn("2112", k), "east": drawn("1ww1", k),
                 "west": drawn("1ww1", k), "up": drawn("1ww1\nw11w\nw11w\n1ww1", k), "down": "skip"})
    # canon (the hanging loop) - band variants
    if band == "fields":
        box(m, k, (7, 14, 7.5), (9, 15.5, 8.5), "canon", north="pq\nq_", south="qr\n_r", up="pq",
            east="q\nr", west="q\nr")
        box(m, k, (6.75, 14, 7.25), (9.25, 14.5, 8.75), "rope", north="rqr",
            south="rqr", east="qr", west="rq", up="pqp\nqpq")
    elif band == "dunes":
        box(m, k, (7.5, 14, 7.5), (8.5, 16.5, 8.5), "canon", north="B\nC\nD", south="C\nD\nE", east="C\nC\nD",
            west="B\nC\nD", up="B")
        box(m, k, (7.75, 16.5, 7.75), (8.25, 17.5, 8.25), "finial", north="B", south="C", east="C", west="B",
            up="B")
    elif band == "resonant":
        box(m, k, (7.25, 14, 7.25), (8.75, 17, 8.75), "crystal", north="Fx\nxy\nyz", south="yz\nzz\nzz",
            east="xy\nyz\nzz", west="Fx\nxy\nyz", up="Fx\nxy")
        box(m, k, (7.5, 17, 7.5), (8.5, 17.5, 8.5), "crystal_tip", north="F", south="y", east="x", west="F",
            up="F")
    else:
        top = "Bx" if band == "belfry" else "BC"
        box(m, k, (7, 14, 7.5), (9, 15.5, 8.5), "canon", north=f"{top}\nC_", south="CD\n_D", up="BC",
            east="C\nD", west="C\nD")
    # sound bow and lip (the flare); rustwood cuts the lip into cog teeth
    m.add((3.5, 4.5, 3.5), (12.5, 5.5, 12.5), name="sound_bow",
          faces={"north": drawn("DCCCBCCCD", k), "south": drawn("DCCCCCCCD", k), "east": drawn("DCCCCCCBD", k),
                 "west": drawn("DBCCCCCCD", k), "down": "skip", "up": drawn(ring(9, "C").replace("C", "B", 1), k)})
    lip = "E_D_C_D_E_" if band == "rustwood" else None
    m.add((3, 4, 3), (13, 4.5, 13), name="lip",
          faces={"north": drawn(lip or "EDDDCDDDDE", k), "south": drawn(lip or "EEDDDDDDEE", k),
                 "east": drawn(lip or "EDDDDDDCDE", k), "west": drawn(lip or "EDCDDDDDDE", k),
                 "down": drawn(ring(10, "E"), k), "up": drawn(ring(10, "D"), k)})
    if band == "rustwood":
        # teeth standing on the lip between the cuts (so the toothed rim reads from above, too)
        m.add((3, 3.5, 3), (13, 4, 13), name="teeth",
              faces={"north": drawn("E_E_E_E_E_", k), "south": drawn("E_E_E_E_E_", k),
                     "east": drawn("E_E_E_E_E_", k), "west": drawn("E_E_E_E_E_", k), "down": drawn(ring(10, "E"), k)})
    if band == "dunes":
        hav = """
            aaaaaaa
            abaabab
            bbabbab
            bcbbcbb
            cbc_cbc
        """
        m.add((3.5, 3, 6), (3.75, 8, 12.5), name="havelock_l",
              faces={"west": drawn(hav, k), "east": drawn(hav, k)})
        m.add((12.25, 3, 6), (12.5, 8, 12.5), name="havelock_r",
              faces={"east": drawn(hav, k), "west": drawn(hav, k)})
        m.add((3.5, 3, 12.25), (12.5, 8, 12.5), name="havelock_back",
              faces={"south": drawn("""
                        aaaaaaaaa
                        abaabaaba
                        bbabbabba
                        bcbbcbbcb
                        c_cbc_cbc
                     """, k), "north": drawn(checker(9, 5, "c", "c"), k)})
    if band == "belfry":
        # the bell rope: a crimson cord from the canon over the crown and down the back, ending in a tassel
        box(m, k, (7.5, 14, 8.5), (8.5, 14.5, 10), "rope1", up="a\nb", east="ab", west="ba", south="b")
        box(m, k, (7.5, 13, 10), (8.5, 14, 11), "rope2", up="a", east="b", west="b", south="b")
        box(m, k, (7.5, 12, 11), (8.5, 13, 12), "rope3", up="a", east="b", west="b", south="b")
        box(m, k, (7.5, 6.5, 12), (8.5, 12.5, 12.5), "rope4", south="a\nb\nb\nb\nb\nb", east="b\nb\nb\nb\nc\nc",
            west="b\nb\nb\nb\nc\nc")
        box(m, k, (7.25, 4.5, 12), (8.75, 6.5, 13), "tassel", north="BC\nab", south="BC\nab", east="C\nb",
            west="C\nb", down="cc", up="BC")
    m.display = HEAD_DISPLAY
    return m, (f"Bell helm ({band} cantor variant): the bell's waist, shoulder and crown in the band plate, sound bow "
               f"and lip in the accent metal, T visor = the crack of the First Toll; {doc_line(cantor.__doc__, band)}.")


# ============================================================================ light: the hood per band
COLLAR = {"resonant": "AGHJ"}     # collar cloth letters (default: the trim p q r s)
HOOD = {
    # band: (fur frame? , feature)
    "fields": (False, "feather"), "rustwood": (False, "clasp"), "dunes": (False, "veil"),
    "mire": (True, "ragged"), "deep": (False, "tentacles"), "belfry": (False, "scarf"),
    "resonant": (False, "crystal"),
}


def hood(band, k=None, ident=None, feature=None, fur=None):
    """The tracker's hood (armor_hero_helms.light_hood) in the band's leather (L M N O) and trim (p q r s).
    Fur frames (tundra, mire's matted moss) keep the hero's uneven clumps; cloth and leather frames are a wrap
    whose loose end falls over the wearer's right shoulder instead (an even cloth ring reads as a frame).
    The cloth opening is a shadowed arch (low brow roll, cloth top corners, the face-side column in the hood's
    darkest tone) - flush hood-coloured sides read as dyed hair (critique 2).
        fields     green wool hood, tan leather collar, a white feather tucked on the left
        rustwood   bark-leather hood, moss scarf, a bronze clasp at the throat
        dunes      sand-cloth hood, an indigo-teal face veil to the nose, a gold coin band on the brow
        mire       soot hood, ragged moss frame and ruff (cut hem)
        deep       violet hood, ink wrap collar, the tail split into two tentacles with void-lit tips
        belfry     black leather hood, a crimson scarf
        resonant   teal hood, a cream silk collar, a crystal clasp at the throat"""
    k = k or P[band]
    fur_frame, feat = HOOD.get(band, (True, None))
    if fur is not None:
        fur_frame = fur
    feat = feature or feat
    m = Model(ident or f"armor/light_helmet_{band}")
    trim = "M"
    north = drawn(f"""
        MLLLLLLM
        {trim}______{trim}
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
                 "up": drawn("LLLLLLLL\nLLLLLLLL\nLMMMMMML\nLMMMMMML\nMMMMMMMM\nMMMMMMMM\nMNNNNNNM\nNNNNNNNN", k)})
    m.add((5, 12, 6), (11, 12.5, 12), name="crown",
          faces={"north": drawn("LLLLLL", k), "south": drawn("MMMMMM", k), "east": drawn("LLLLLM", k),
                 "west": drawn("MLLLLL", k), "up": drawn("LLLLLL\nLLLLLL\nLMMMML\nLMMMML\nMMMMMM\nMNNNNM", k),
                 "down": "skip"})
    if fur_frame:
        m.add((4.5, 10, 3), (11.5, 11, 4), name="fur_brow",
              faces={"north": drawn("pqppqpq", k), "up": drawn("ppqpppq", k), "down": drawn("srrsrrs", k),
                     "east": drawn("q", k), "west": drawn("r", k), "south": "skip"})
        m.add((10.5, 5, 3), (11.5, 10, 4), name="fur_r",
              faces={"north": drawn("p\nq\np\nq\nr", k), "east": drawn("q\nr\nq\nr\ns", k),
                     "west": drawn("r\ns\nr\ns\ns", k), "down": drawn("s", k), "south": "skip", "up": "skip"})
        m.add((4.5, 6, 3), (5.5, 10, 4), name="fur_l",
              faces={"north": drawn("q\np\nq\nr", k), "east": drawn("r\ns\nr\ns", k),
                     "west": drawn("q\nr\nq\nr", k), "down": drawn("r", k), "south": "skip", "up": "skip"})
        for (x0, y0), nm in (((6.5, 9), "clump_brow1"), ((8.5, 9), "clump_brow2")):
            m.add((x0, y0, 3.25), (x0 + 1, y0 + 1, 4), name=nm,
                  faces={"north": drawn("q" if nm != "clump_brow2" else "r", k), "east": drawn("r", k),
                         "west": drawn("r", k), "down": drawn("s", k), "up": drawn("p", k), "south": "skip"})
        ruff_n = "pqppqppqp\nqrqsrsqrq"
        ruff_s = "pqppqppqp\nqrqrsqrqr"
        if feat == "ragged":
            ruff_n = "pqppqppqp\nq_qr_rq_q"
            ruff_s = "pqppqppqp\nqr_rs_rq_"
        m.add((3.5, 3, 3.5), (12.5, 5, 12.5), name="ruff",
              faces={"north": drawn(ruff_n, k), "south": drawn(ruff_s, k), "east": drawn(ruff_s, k),
                     "west": drawn(ruff_s, k),
                     "up": drawn(ring(9, "p").replace("pp", "pq", 3), k), "down": drawn(ring(9, "s"), k)})
    else:
        # cloth / leather wrap: the hood's own cloth rolled round the opening (thicker on the wearer's right),
        # and a collar of the trim cloth at the throat, knotted on the right. A frame in a contrasting colour
        # read as a picture frame round the face; the contrast goes to the collar instead.
        fr = str.maketrans("pqrs", "LMNO")
        co = str.maketrans("pqrs", COLLAR.get(band, "pqrs"))

        def F(t):
            return drawn(t.translate(fr), k)

        def C(t):
            return drawn(t.translate(co), k)
        # The front edge is a rolled fold standing well proud of the face: lit on top, a dark lip on the face
        # side (the shadow inside the opening) and a dark underside. Flush sides in the hood colour and a flat
        # top read as dyed hair (a bob cut) at 3-10 m on every cloth hood (armor-bands critique 2).
        m.add((4.5, 9.5, 3.25), (11.5, 11.25, 4), name="wrap_brow",
              faces={"north": F("qpppppq\nrqqrqqr"), "up": F("ppppppp"), "down": F("sssssss"),
                     "east": F("p\nq"), "west": F("p\nq"), "south": "skip"})
        m.add((10.25, 4.5, 3), (11.5, 9.5, 4), name="wrap_r",
              faces={"north": F("qs\nqs\nrs\nrs\nrr"), "east": F("q\nq\nr\nr\ns"),
                     "west": F("s\ns\ns\ns\ns"), "down": F("ss"), "south": "skip", "up": "skip"})
        m.add((4.5, 5.5, 3), (5.75, 9.5, 4), name="wrap_l",
              faces={"north": F("sq\nsq\nsr\nsr"), "east": F("s\ns\ns\ns"),
                     "west": F("q\nq\nr\nr"), "down": F("ss"), "south": "skip", "up": "skip"})
        # arch: the opening's top corners are cloth, so the hood curves round the brow instead of a square fringe
        for x0, nm in ((5.75, "arch_l"), (9.5, "arch_r")):
            m.add((x0, 8.75, 3.25), (x0 + 0.75, 9.5, 4), name=nm,
                  faces={"north": F("s"), "down": F("s"), "east": F("s"), "west": F("s"), "up": "skip", "south": "skip"})
        m.add((3.5, 3, 3.5), (12.5, 5, 12.5), name="collar",
              faces={"north": C("pqqpqqpqq\nqrrqrrqrr"), "south": C("qqpqqpqqp\nrrqrrqrrq"),
                     "east": C("pqqpqqpqq\nqrrqrrqrr"), "west": C("qqpqqpqqp\nrrqrrqrrq"),
                     "up": C(ring(9, "p")), "down": C(ring(9, "s"))})
        # the knot on the wearer's right, standing proud of the collar, one short end hanging
        m.add((9.5, 2.5, 3), (11.5, 4.5, 3.5), name="knot",
              faces={"north": C("pq\nqr"), "east": C("q\nr"), "west": C("p\nq"), "up": C("pq"), "down": C("rs")})
        m.add((10.5, 1.5, 3.1), (11.5, 2.5, 3.5), name="knot_end",
              faces={"north": C("r"), "east": C("s"), "west": C("r"), "down": C("s")})
    # tail over the nape
    if feat == "tentacles":
        for x0, nm, tip in ((6, "tail_r", "x"), (8.5, "tail_l", "y")):
            m.add((x0, 1, 12), (x0 + 1.5, 9, 13), name=nm,
                  faces={"south": drawn(f"ML\nNM\nNM\nNN\nON\nON\nO{tip}\n_{tip}", k),
                         "east": drawn("M\nN\nN\nN\nO\nO\nO\n" + tip, k), "west": drawn("M\nN\nN\nN\nO\nO\nO\n" + tip, k),
                         "down": drawn(tip + tip, k), "up": drawn("LL", k)})
    else:
        tail_s = "MLLM\nNMMN\nNMMN\nNMMN\nNNNN\nONNO\n_OO_"
        if feat == "ragged":
            tail_s = "MLLM\nNMMN\nNMMN\nNMMN\nNNNN\nO_NO\n_O__"
        m.add((6, 2, 12), (10, 9, 13), name="tail",
              faces={"south": drawn(tail_s, k), "east": drawn("M\nN\nN\nN\nN\nO\nO", k),
                     "west": drawn("M\nN\nN\nN\nN\nO\nO", k), "down": drawn("OOOO", k), "up": drawn("LLLL", k)})
    # band features
    if feat == "feather":
        # a white feather tucked into the wrap on the wearer's left, leaning back
        m.add((3.25, 9, 8), (3.75, 14, 9), name="feather", rot=("x", 22.5, (3.5, 9, 8.5)),
              faces={"west": drawn("F\nF\nT\nT\nU", k), "east": drawn("F\nT\nT\nU\nU", k), "north": drawn("F\nF\nT\nT\nU", k),
                     "south": drawn("T\nT\nU\nU\nU", k), "up": drawn("F", k)})
        m.add((3.25, 11, 9), (3.75, 13, 9.75), name="vane", rot=("x", 22.5, (3.5, 9, 8.5)),
              faces={"west": drawn("F\nT", k), "east": drawn("T\nU", k), "south": drawn("T\nU", k), "up": drawn("F", k)})
    elif feat == "clasp":
        box(m, k, (7, 3.5, 3), (9, 5, 3.5), "clasp", north="xy\nyz", up="xy", down="zz", east="y\nz", west="x\ny")
    elif feat == "veil":
        # indigo-teal face veil up to the nose (the glass colour), gold coin band across the brow (one continuous
        # strip). A brown veil on the sand hood read as a beard, its lighter checks as whiskers (critique).
        box(m, k, (5, 4, 3.5), (11, 7, 3.75), "veil", north="VVVXVV\nXXVXXX\nYYXYYY", up="VVVVVV", down="YYYYYY")
        box(m, k, (4.5, 10.5, 3), (11.5, 11, 3.25), "coins", north="BCBCBCB", up="BBBBBBB", down="DDDDDDD")
    elif feat == "crystal":
        box(m, k, (7.25, 3.25, 3), (8.75, 5, 3.5), "crystal", north="Tx\nxy", up="Tx", down="yy", east="x\ny",
            west="T\nx")
    m.display = HEAD_DISPLAY
    return m, f"Tracker's hood ({band} light): {doc_line(hood.__doc__, band)}."


# ============================================================================ robe: the cowl per band
COWL = {
    "fields": dict(veil=None, peak="droop"), "rustwood": dict(veil=None, peak="lean", ragged=True),
    "dunes": dict(veil=None, peak="finial"), "mire": dict(veil="abc", peak="lean", bells=True, scorch=True),
    "deep": dict(veil="kio", peak="lean", tassels=True, eye=True), "belfry": dict(veil="AGH", peak="lean", lock=True),
    "resonant": dict(veil=None, peak="crystal"),
}


def cowl(band, k=None, ident=None, opts=None):
    """The hermit's cowl (armor_hero_helms.robe_cowl) in the band's robe cloth (5 6 7 8 9), with the mantle
    border in the binding cloth (A G H). The peak's tip is the band mark (ART.md robe row):
        fields     russet wool, the tip droops and hangs down the back (liripipe), rope-bordered mantle
        rustwood   rust-dyed hermit's cowl, a bark patch, the mantle hem torn, a bronze cog pendant
        dunes      cream silk, a gold brow band with a prism jewel, a gold finial on the peak
        mire       ash wool, a maroon veil, small gold bells on the mantle, the hem scorched
        deep       violet, an ink veil, a void eye on the brow, tentacle tassels from the mantle
        belfry     the silent order: black wool, a violet seal veil, a gold lock at the throat
        resonant   teal silk with a gold brim, a resonance crystal at the tip"""
    k = k or P[band]
    o = dict(COWL.get(band, {}))
    o.update(opts or {})
    m = Model(ident or f"armor/robe_helmet_{band}")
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
                 "up": drawn(checker(8, 8, "6", "6"), k)})
    brim = o.get("brim") or ("B" if band in ("dunes", "resonant") else "6")
    m.add((4, 10, 2.5), (12, 11, 4), name="brim",
          faces={"north": drawn(f"5{brim * 6}5" if brim == "6" else brim * 8, k),
                 "up": drawn("66666666\n55555555", k), "down": drawn("kkkkkkkk\niiiiiiii", k),
                 "east": drawn("56", k), "west": drawn("65", k)})
    for x0, nm in ((4, "jamb_r"), (11, "jamb_l")):
        # the inner wall in the cloth's own shadow tone (ink read as a hard black bar beside the face on the
        # pale dunes / prism cowls; critique)
        inner = "96\n96\n97\n97\n97\n98" if nm == "jamb_r" else "69\n69\n79\n79\n79\n89"
        outer = "66\n66\n77\n77\n77\n88"
        m.add((x0, 4, 2.5), (x0 + 1, 10, 4), name=nm,
              faces={"north": drawn("6\n6\n7\n7\n7\n8", k), "east": drawn(inner if nm == "jamb_r" else outer, k),
                     "west": drawn(outer if nm == "jamb_r" else inner, k), "down": drawn("8\n8", k)})
    if o.get("veil"):
        a, b, c = o["veil"]
        m.add((5, 4, 3.5), (11, 7, 4), name="veil",
              faces={"north": drawn(f"{c}{b}{c}{c}{c}{c}\n{c}{b}{c}{c}{b}{c}\n{c}{c}{c}{c}{b}{c}", k),
                     "up": drawn(b * 6, k), "down": drawn(c * 6, k)})
    # peak
    m.add((5, 12, 6), (11, 13, 12), name="peak1",
          faces={"north": drawn("555555", k), "south": drawn("666666", k), "east": drawn("556666", k),
                 "west": drawn("666655", k), "up": drawn("555555\n555555\n566665\n566665\n666666\n666666", k),
                 "down": "skip"})
    pk = o.get("peak")
    if pk == "droop":
        # the liripipe: the peak runs back past the crown and hangs down the back as a tail
        m.add((6, 12.5, 8), (10, 13.5, 13), name="peak2",
              faces={"north": drawn("5555", k), "east": drawn("55566", k), "west": drawn("66555", k),
                     "up": drawn("5555\n5665\n6666\n6666\n6666", k), "south": drawn("6666", k), "down": "skip"})
        # the tail lies on the back of the cowl (a gap behind it read as a loose stick from the side; a light tip
        # read as a lone dot between the shoulders - armor-worn critique)
        m.add((6.5, 9, 12), (9.5, 13, 13), name="tail1",
              faces={"south": drawn("666\n676\n777\n777", k), "east": drawn("6\n7\n7\n8", k),
                     "west": drawn("6\n7\n7\n8", k), "up": drawn("566", k), "down": drawn("888", k),
                     "north": drawn("777\n777\n888\n888", k)})
        m.add((7, 6, 12), (9, 9, 13), name="tail2",
              faces={"south": drawn("77\n78\n88", k), "east": drawn("7\n8\n8", k), "west": drawn("7\n8\n8", k),
                     "down": drawn("88", k), "north": drawn("88\n88\n88", k)})
    else:
        m.add((6, 13, 8), (10, 14, 12), name="peak2",
              faces={"north": drawn("5555", k), "south": drawn("6666", k), "east": drawn("5566", k),
                     "west": drawn("6655", k), "up": drawn("5555\n5665\n6666\n6666", k), "down": "skip"})
        m.add((7, 14, 10), (9, 15, 12), name="peak3",
              faces={"north": drawn("55", k), "south": drawn("66", k), "east": drawn("56", k), "west": drawn("65", k),
                     "up": drawn("55\n56", k), "down": "skip"})
        if pk == "finial":
            box(m, k, (7.5, 15, 10.5), (8.5, 16.5, 11.5), "finial", north="B\nC", south="C\nD", east="C\nD",
                west="B\nC", up="B")
            box(m, k, (7.25, 16.5, 10.25), (8.75, 17.5, 11.75), "finial_ball", north="BC", south="CD", east="CD",
                west="BC", up="BC\nCD", down="DD\nDD")
        elif pk == "crystal":
            box(m, k, (7.25, 15, 10.25), (8.75, 17.5, 11.75), "crystal", north="Fx\nxy\nyz", south="yz\nzz\nzz",
                east="xy\nyz\nzz", west="Fx\nxy\nyz", up="Fx\nxy")
    # mantle on the shoulders
    border = "A"
    mb = f"6666666666\n{border}G{border}{border}G{border}{border}G{border}{border}"
    if o.get("ragged"):
        mb = "6666666666\n6_76_6676_"
    if o.get("scorch"):
        mb = "6666666666\nzy6zy6z6yz"
    m.add((3, 2.5, 3), (13, 4.5, 13), name="mantle",
          faces={"north": drawn(mb, k), "south": drawn(mb, k), "east": drawn(mb, k), "west": drawn(mb, k),
                 "up": drawn(ring(10, "5"), k), "down": drawn(ring(10, "8"), k)})
    # features
    if band == "rustwood":
        box(m, k, (12, 6, 7), (12.5, 9, 10), "patch", east="HGG\nGHG\nGGJ", west="HGG\nGHG\nGGJ", up="G\nG\nG")
        box(m, k, (7, 1.5, 2.5), (9, 3.5, 3), "cog", north="xy\nyz", east="y\nz", west="x\ny", down="zz", up="xy")
    if band == "dunes" or o.get("prism"):
        box(m, k, (7, 10, 2.25), (9, 11, 2.5), "prism", north="xy", up="xz", down="zz")
    if o.get("eye"):
        box(m, k, (6.5, 10.25, 2.25), (9.5, 11, 2.5), "eye", north="zxz", up="zxz", down="zzz")
    if o.get("lock"):
        box(m, k, (7, 1.5, 2.5), (9, 3.5, 3), "lock", north="FT\nTU", east="T\nU", west="F\nT", down="UU", up="FT")
    if o.get("bells"):
        for i, (x0, z0) in enumerate(((3.5, 2.5), (11.5, 2.5), (2.5, 8), (12.5, 8), (7.5, 12.5))):
            box(m, k, (x0, 1.5, z0), (x0 + 1, 2.5, z0 + 1), f"bell{i}", north="A", south="H", east="G", west="G",
                down="J")
    if o.get("tassels"):
        for i, (x0, z0, h) in enumerate(((4, 2.75, 3), (10.5, 2.75, 2), (7, 12.75, 3))):
            # the back tassel ends dark: a void-lit tip between the shoulders read as a lone dot (critique)
            tip, tip_s = ("x", "y") if i < 2 else ("8", "8")
            box(m, k, (x0, 2.5 - h, z0), (x0 + 1, 2.5, z0 + 0.5), f"tassel{i}",
                north="\n".join(["7"] + ["8"] * (h - 2) + [tip]),
                south="\n".join(["7"] + ["8"] * (h - 2) + [tip_s]), east="\n".join(["7"] + ["8"] * (h - 2) + [tip_s]),
                west="\n".join(["7"] + ["8"] * (h - 2) + [tip_s]), down=tip)
    m.display = HEAD_DISPLAY
    return m, f"Hermit's cowl ({band} robe): {doc_line(cowl.__doc__, band)}."


# ============================================================================ sets
def set_bellwarden():
    """Bellwarden's oath (heavy set): a bright-steel great helm with the set's teal enamel brow band, the
    gold bell in relief on the brow band (the set's mark on every piece), and a small gold bell hanging
    in a gold yoke on top. The cantor's helm IS a bell; this one carries one."""
    k = PS["bellwarden_oath"]
    m = Model("armor/bellwarden_oath_helmet")
    front = drawn("""
        21111112
        32222223
        abbabbab
        3kkkkkk3
        32222223
        32222223
        33222233
        43333334
    """, k)
    side = drawn("""
        21111112
        32222222
        abbbbbba
        32222223
        32222223
        33222223
        33322233
        43333334
    """, k)
    m.add((4, 4, 4), (12, 12, 12), name="can",
          faces={"north": front, "south": side, "east": side, "west": side, "down": solid(8, 8, "ink.1"),
                 "up": drawn(checker(8, 8, "2", "2"), k)})
    step(m, k, 4.5, 12, 4.5, 11.5, 13, 11.5, "crown", "w11111w", """
        w11111w
        1222221
        1222221
        1222221
        1222221
        1222221
        2222222
    """, back="2222222")
    # the cracked bell in relief on the face
    # (on the face, under the slit, the bell with its dark crack read as a keyhole: art-director critique)
    box(m, k, (6.5, 9.5, 3.5), (9.5, 12.5, 4), "bell", north="_B_\nBCD\nDEE", up="_B_", down="DEE",
        east="B\nC\nE", west="B\nC\nD")
    # gorget: teal enamel ring with a gold edge
    m.add((3.5, 3, 3.5), (12.5, 4.5, 12.5), name="gorget",
          faces={"north": drawn("DCCCBCCCD\nbbbabbbbb", k), "south": drawn("DCCCCCCCD\nbbbbbbbbb", k),
                 "east": drawn("DCCCCCCCD\nbbbbbbbbb", k), "west": drawn("DCCCCCCCD\nbbbbbbbbb", k),
                 "up": drawn(ring(9, "C"), k), "down": drawn(ring(9, "c"), k)})
    # a small gold bell sitting on the crown as the finial (lip, waist, shoulder, canon)
    box(m, k, (6.5, 13, 6.5), (9.5, 13.5, 9.5), "fbell_lip", north="DCD", south="EDE", east="DDE", west="CDD",
        up="CCC\nCCC\nCCC", down="EEE\nEEE\nEEE")
    box(m, k, (7, 13.5, 7), (9, 15, 9), "fbell", north="BC\nCD", south="CD\nDE", east="CD\nDE", west="BC\nCD",
        up="BC\nCD")
    box(m, k, (7.5, 15, 7.75), (8.5, 15.75, 8.25), "fbell_canon", north="B", south="D", east="C", west="B", up="B")
    m.display = HEAD_DISPLAY
    return m, ("Bellwarden's oath helm (set): bright steel great helm, teal enamel brow band and gorget, the gold bell "
               "in relief on the brow band, a small gold bell hanging in a yoke on the crown.")


def set_ashen_choir():
    """Ashen choir (heavy set): soot steel with the choir's white gold. A closed great helm with one sight slit
    and a plain face; the choir's mark stands on the crown: a transverse rank of five gilt organ pipes on a gold
    rail, tallest in the middle (a pipe-organ front seen from ahead, a thin fin from the side), and the sacred
    flame burns out of the centre pipe (light-emitting so it reads at night). The first version put the pipes
    over the face on a black grille: from the front that read as a row of teeth (art-director critique)."""
    k = PS["ashen_choir"]
    m = Model("armor/ashen_choir_helmet")
    front = drawn("""
        21111112
        32222223
        3kkkkkk3
        32222223
        32222223
        33222233
        33333333
        43333334
    """, k)
    side = drawn("""
        21111112
        32222222
        3k222222
        32222223
        33222223
        33322233
        33333333
        43333334
    """, k)
    m.add((4, 4, 4), (12, 12, 12), name="can",
          faces={"north": front, "south": side, "east": side, "west": side, "down": solid(8, 8, "ink.1"),
                 "up": drawn(checker(8, 8, "2", "2"), k)})
    step(m, k, 4.5, 12, 4.5, 11.5, 13, 11.5, "crown", "w11111w", """
        w11111w
        1222221
        1222221
        1222221
        1222221
        1222221
        2222222
    """, back="2222222")
    # white-gold brow line over the slit: the choir metal on the face, one continuous strip
    box(m, k, (4, 10.5, 3.75), (12, 11, 4), "brow", north="DDDDDDDD", up="CCCCCCCC", down="EEEEEEEE")
    # the organ front: a gold rail across the crown and five pipes standing on it
    box(m, k, (4.5, 13, 7.25), (11.5, 13.5, 8.75), "pipe_rail", north="DDDDDDD", south="EEEEEEE",
        east="DE", west="DE", up="CCCCCCC\nDDDDDDD", down="EEEEEEE\nEEEEEEE")
    for i, (x0, top) in enumerate(((4.75, 15), (6.125, 16.5), (7.5, 18), (8.875, 16.5), (10.25, 15))):
        n = int(-(-(top - 13.5) // 1))
        # gilt bodies, no bright cap (white tops read as candle flames); the open pipe end is dark from above
        body = ["D"] * (n - 1) + ["E"]
        box(m, k, (x0, 13.5, 7.5), (x0 + 1, top, 8.5), f"pipe{i}", north="\n".join(body),
            south="\n".join(["D"] * (n - 1) + ["E"]), east="\n".join(["D"] * (n - 1) + ["E"]),
            west="\n".join(["C"] + ["D"] * (n - 1)), up="E" if i != 2 else "y", down="E")
    # the sacred flame rises out of the centre pipe
    for i, (a, b2, y0, y1, nt, up) in enumerate(((7.625, 8.375, 18, 19, "y", "x"), (7.75, 8.25, 19, 20, "x", "x"))):
        m.add((a, y0, a), (b2, y1, b2), name=f"flame{i}", emission=12,
              faces={"north": drawn(nt, k), "south": drawn(nt, k), "east": drawn(nt, k), "west": drawn(nt, k),
                     "up": drawn(up, k)})
    m.display = HEAD_DISPLAY
    return m, ("Ashen choir helm (set): soot steel great helm with a white-gold brow line over the slit, a rank of "
               "five gilt organ pipes standing across the crown, the sacred flame rising out of the centre pipe.")


def set_windrunner():
    """Windrunner (light set): the tracker's hood in dark leather with a set-teal collar, two set-teal ribbons
    streaming back from the nape (the set's mark), and a white feather charm tucked on the left."""
    k = PS["windrunner"]
    m, _ = hood("windrunner", k=k, ident="armor/windrunner_helmet", feature="feather", fur=False)
    # ribbons: tied at the nape, streaming back and down (rotated back so they lift off the shoulders)
    for x0, nm, ln, piv in ((6.25, "ribbon_r", 6, -22.5), (8.75, "ribbon_l", 5, -45)):
        m.add((x0, 9 - ln, 12.5), (x0 + 1, 9, 13), name=nm, rot=("x", piv, (x0 + 0.5, 9, 12.5)),
              faces={"south": drawn("\n".join(["p", "q"] + ["q"] * (ln - 4) + ["r", "_" if nm == "ribbon_r" else "r"]), k),
                     "north": drawn("\n".join(["r"] * ln), k), "east": drawn("\n".join(["q"] * ln), k),
                     "west": drawn("\n".join(["q"] * ln), k), "down": drawn("s", k)})
    box(m, k, (6, 8.5, 12.25), (10, 9.5, 13), "knot", south="pqqp", up="pppp", down="ssss", east="q", west="q")
    return m, ("Windrunner hood (set): dark leather hood, set-teal collar knotted on the right, two set-teal ribbons "
               "streaming back from the nape, a white feather charm on the left.")


def set_prism_sage():
    """Prism sage (robe set): the cowl in cold white silk with a violet brim, the spectrum (red, yellow, cyan,
    violet) round the mantle border, a teal prism on the brow and a teal prism crystal at the tip."""
    k = PS["prism_sage"]
    m, _ = cowl("prism_sage", k=k, ident="armor/prism_sage_helmet",
                opts={"veil": None, "peak": "crystal", "brim": "a", "prism": True})
    return m, ("Prism sage cowl (set): white silk cowl with a violet brim, spectrum mantle border, a teal prism on the "
               "brow and a prism crystal at the peak.")


# ============================================================================ registry
BANDS = ["fields", "rustwood", "dunes", "mire", "deep", "belfry", "resonant"]   # tundra = armor_hero_helms


def _bind(f, *a):
    return lambda: f(*a)


HELMS = {}
for _b in BANDS:
    HELMS[f"armor/heavy_helmet_{_b}"] = globals()[f"heavy_{_b}"]
    HELMS[f"armor/heavy_helmet_{_b}__cantor"] = _bind(cantor, _b)
    HELMS[f"armor/light_helmet_{_b}"] = _bind(hood, _b)
    HELMS[f"armor/robe_helmet_{_b}"] = _bind(cowl, _b)
HELMS["armor/bellwarden_oath_helmet"] = set_bellwarden
HELMS["armor/ashen_choir_helmet"] = set_ashen_choir
HELMS["armor/windrunner_helmet"] = set_windrunner
HELMS["armor/prism_sage_helmet"] = set_prism_sage

# the class sets of the endgame pass (commit 8ecbcc4): drawn in gear_unique_armor.py
from gear_unique_armor import HELMS as _GU_HELMS  # noqa: E402

HELMS.update(_GU_HELMS)
