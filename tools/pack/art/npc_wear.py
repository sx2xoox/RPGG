"""Garment and feature builders for NPC skins (painted with skinlib.Skin).

Order of calls = layering order (later pieces lie over earlier ones and are shaded accordingly):
body -> face -> hair -> trousers -> boots -> shirt -> outerwear -> belts/straps -> accessories.

Coordinates: head front x 0 = the wearer's right (viewer's left), row 0 = top. Body front fx 0..7 likewise,
body back bx 0 = the wearer's left. Limbs use limb-relative faces (skinlib module doc).
"""
from __future__ import annotations

from skinlib import SIDES

# ---------------------------------------------------------------------------------------------- body


def body(sk, skin):
    """Bare body: every body-layer face in the skin ramp (no holes anywhere)."""
    sk.skin_ramp = skin
    c = sk.cell(skin, 2, "skin")
    for part in ("head", "body", "rarm", "larm", "rleg", "lleg"):
        sk.rows(part, 0, 11, c)
        sk.cap(part, "top", c)
        sk.cap(part, "bottom", c)


def sk_px(sk, tone, fixed=True):
    return sk.cell(sk.skin_ramp, tone, "skin", fixed)


# ---------------------------------------------------------------------------------------------- face

IRIS = {
    "brown": ("hair_brown", 1), "dark": ("hair_dark", 1), "hazel": ("dye_ochre", 1), "green": ("dye_moss", 2),
    "blue": ("dye_indigo", 2), "grey": ("dye_slate", 2), "amber": ("dye_ochre", 2), "black": ("ink", 1),
}
WHITE = ("dye_linen", 3)
DIM_WHITE = ("dye_linen", 2)


def face(sk, iris="brown", eyes="open", brows="flat", mouth="flat", age=0, hair=None, lashes=False,
         blush=False, brow_row=3, lips=None, freckles=False, scar=None, look=0, mouth_x=0, lip=False,
         nose="bridge", brow_lift=False, eye_row=4):
    """Eyes on ``eye_row`` (4), brows on ``brow_row``, nose rows 4-5, mouth row 6 (+ row 7 for curved mouths).

    eyes:  open (white outside, iris inside) | narrow (dimmer white: a squint, older) | wide (iris outside, white
           inside: a round, open look, kids) | tall (2-row eyes, kids) | closed (lid line: a contented squint)
    brows: flat | arched | heavy | frown | thin | worried | none
    mouth: flat (2 px) | line (3 px) | smile (U, corners up) | grin (open smile, teeth showing) | frown (corners down)
           | small (1 px) | smirk (one corner up) | pout (lip colour only) | none (hidden by a beard)
    Mouths are a lip line one tone under the face (never the darkest tone: a dark slot reads as a gaping hole at
    distance), ``lip`` adds the lit lower lip under it; ``mouth_x`` shifts the mouth one texel (asymmetry).
    nose:  bridge (lit bridge, shaded tip) | broad (3 px shaded tip) | button (tip only) | long (bridge from row 3)
    age:   0 none, 1 under-eye line, 2 + cheek folds, 3 + forehead line
    look:  -1 / 0 / +1: irises toward the viewer's left / inside (forward) / outside
    brow_lift: a lit texel row above the brows (separates dark brows from dark skin; pair with dark skin tones)
    """
    s = sk.skin_ramp
    F = "front"
    ir = sk.cell(*IRIS[iris], "skin", True)
    wh = sk.cell(*WHITE, "skin", True)
    dw = sk.cell(*DIM_WHITE, "skin", True)
    lid = sk_px(sk, 1)
    ey = eye_row
    # (x of the white, x of the iris) for the wearer's right eye (viewer's left) and left eye
    if look < 0:
        pairs = ((2, 1), (6, 5))
    elif look > 0:
        pairs = ((1, 2), (5, 6))
    else:
        pairs = ((1, 2), (6, 5))
    if eyes in ("open", "narrow", "tall"):
        w = dw if eyes == "narrow" else wh
        for wx, ix in pairs:
            sk.fset("head", F, wx, ey, w)
            sk.fset("head", F, ix, ey, ir)
            if eyes == "tall":
                sk.fset("head", F, wx, ey - 1, w)
                sk.fset("head", F, ix, ey - 1, ir)
        if eyes == "narrow":
            # heavy upper lid: the eye row above the white shades one step (unless a brow sits there)
            for wx, _ in pairs:
                if brow_row != ey - 1:
                    sk.fset("head", F, wx, ey - 1, lid)
    elif eyes == "wide":
        for x, c in ((1, ir), (2, wh), (5, wh), (6, ir)):
            sk.fset("head", F, x, ey, c)
    elif eyes == "closed":
        for x in (1, 2, 5, 6):
            sk.fset("head", F, x, ey, lid)
        for x in (1, 6):
            sk.fset("head", F, x, ey - 1, sk_px(sk, 3))
    if lashes:
        dk = sk.cell(hair or "hair_dark", 0, "skin", True)
        sk.fset("head", F, 1, ey - 1, dk)
        sk.fset("head", F, 6, ey - 1, dk)
    hb = hair or "hair_dark"
    b1 = sk.cell(hb, 1, "skin", True)
    b0 = sk.cell(hb, 0, "skin", True)
    by = brow_row
    if brow_lift:
        for x in (1, 2, 5, 6):
            sk.fset("head", F, x, by - 1, sk_px(sk, 3))
    if brows == "flat":
        for x in (1, 2, 5, 6):
            sk.fset("head", F, x, by, b1)
    elif brows == "heavy":
        for x in (1, 2, 5, 6):
            sk.fset("head", F, x, by, b0)
    elif brows == "thin":
        for x in (2, 5):
            sk.fset("head", F, x, by, b1)
        for x in (1, 6):
            sk.fset("head", F, x, by, sk_px(sk, 1))
    elif brows == "arched":
        for x in (1, 6):
            sk.fset("head", F, x, by, b1)
        for x in (2, 5):
            sk.fset("head", F, x, by - 1, b1)
    elif brows == "frown":
        for x in (2, 5):
            sk.fset("head", F, x, by, b0)
        for x in (1, 6):
            sk.fset("head", F, x, by - 1, b1)
    elif brows == "worried":
        # inner ends raised: an anxious, apologetic look
        for x in (2, 5):
            sk.fset("head", F, x, by - 1, b1)
        for x in (1, 6):
            sk.fset("head", F, x, by, b1)
    # nose
    if nose == "bridge":
        sk.fset("head", F, 3, 4, sk_px(sk, 3))
        sk.fset("head", F, 4, 4, sk_px(sk, 2))
        sk.fset("head", F, 3, 5, sk_px(sk, 2))
        sk.fset("head", F, 4, 5, sk_px(sk, 1))
    elif nose == "broad":
        sk.fset("head", F, 3, 4, sk_px(sk, 3))
        sk.fset("head", F, 2, 5, sk_px(sk, 1))
        sk.fset("head", F, 3, 5, sk_px(sk, 3))
        sk.fset("head", F, 4, 5, sk_px(sk, 1))
    elif nose == "button":
        sk.fset("head", F, 3, 5, sk_px(sk, 3))
        sk.fset("head", F, 4, 5, sk_px(sk, 1))
    elif nose == "long":
        sk.fset("head", F, 3, 3, sk_px(sk, 3))
        sk.fset("head", F, 3, 4, sk_px(sk, 3))
        sk.fset("head", F, 4, 4, sk_px(sk, 2))
        sk.fset("head", F, 4, 5, sk_px(sk, 1))
        sk.fset("head", F, 3, 5, sk_px(sk, 1))
    # mouth: a lip line one tone under the face
    m = sk.cell(lips[0], lips[1], "skin", True) if lips else sk_px(sk, 1)
    hi = sk_px(sk, 3)
    mx = mouth_x
    put = lambda x, y, c: sk.fset("head", F, x + mx, y, c)
    under = []
    if mouth == "flat":
        put(3, 6, m), put(4, 6, m)
        under = [3, 4]
    elif mouth == "line":
        for x in (2, 3, 4):
            put(x, 6, m)
        under = [2, 3, 4]
    elif mouth == "wide":
        for x in (2, 3, 4, 5):
            put(x, 6, m)
        under = [3, 4]
    elif mouth == "smile":
        put(2, 6, m), put(5, 6, m), put(3, 7, m), put(4, 7, m)
        put(3, 6, hi), put(4, 6, hi)
    elif mouth == "grin":
        put(2, 6, m), put(5, 6, m)
        put(3, 6, sk.cell(*DIM_WHITE, "skin", True)), put(4, 6, sk.cell(*DIM_WHITE, "skin", True))
        put(3, 7, m), put(4, 7, m)
    elif mouth == "small":
        put(4, 6, m)
        under = [4]
    elif mouth == "smirk":
        put(3, 6, m), put(4, 6, m), put(5, 5, m)
        under = [3]
    elif mouth == "frown":
        put(3, 6, m), put(4, 6, m), put(2, 7, m), put(5, 7, m)
    elif mouth == "pout":
        lc = sk.cell(*(lips or ("cloth", 2)), "skin", True)
        put(3, 6, lc), put(4, 6, lc)
    if lip:
        for x in under:
            put(x, 7, hi)
    if age >= 1:
        for x in (1, 6):
            sk.fset("head", F, x, 5, sk_px(sk, 1))
    if age >= 2:
        for x in (2, 5):
            if sk.fget("head", F, x, 6) is None or sk.fget("head", F, x, 6)[2] == "skin" and \
                    sk.fget("head", F, x, 6)[:2] == (s, 2):
                sk.fset("head", F, x, 6, sk_px(sk, 1))
    if age >= 3:
        for x in (2, 3, 4, 5):
            sk.fset("head", F, x, 2, sk_px(sk, 1))
    if blush:
        bl = sk.cell("cloth", 3, "skin", True)
        sk.fset("head", F, 1, 5, bl)
        sk.fset("head", F, 6, 5, bl)
    if freckles:
        for x in (1, 6):
            sk.fset("head", F, x, 5, sk_px(sk, 1))
        sk.fset("head", F, 2, 5, sk_px(sk, 3))
        sk.fset("head", F, 5, 5, sk_px(sk, 3))
    if scar:
        for (x, y) in scar:
            sk.fset("head", F, x, y, sk_px(sk, 3))


def ears(sk, cut_left=False):
    """Ears on both side faces (rows 4-5): a lit rim and a shaded inner fold."""
    for face in ("right", "left"):
        # side-face local x: right face x0 = back .. x7 = front; left face x0 = front .. x7 = back
        ex = 3 if face == "right" else 4
        inner = 4 if face == "right" else 3
        sk.fset("head", face, ex, 4, sk_px(sk, 3))
        sk.fset("head", face, ex, 5, sk_px(sk, 2))
        sk.fset("head", face, inner, 5, sk_px(sk, 1))
        sk.fset("head", face, inner, 4, sk_px(sk, 1))
    if cut_left:
        # the left ear's top half is gone: a healed notch (lighter scar tissue) where the rim was
        sk.fset("head", "left", 4, 4, sk_px(sk, 2))
        sk.fset("head", "left", 3, 4, sk_px(sk, 3))
        sk.fset("head", "left", 3, 5, sk_px(sk, 1))


# ---------------------------------------------------------------------------------------------- hair
# Grids: front (x0 = wearer's right), side (right face: x0 = back edge .. x7 = front edge; the left face is its
# mirror), back (x0 = wearer's left). hat_* = outer layer: volume and loose locks with ragged ends.
# H base, h light, d shade (fixed), '.' keep. Rows not listed are left as they are (skin).

HAIR = {
    "crop": dict(
        front=["HHHHHHHH", "HHHHHHHH", "H......H"],
        side=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHH.", "HHH..HH.", "HH...H..", "H.......", "........"],
        back=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", ".H.HH.H."],
        hat_front=["HHH.HHHH"], hat_side=["HHHHHHHH", "HH.H..H."], hat_back=["HHHHHHHH", "HHHHHHHH", "H.HH.H.H"],
    ),
    "sidepart": dict(
        front=["HHHHHHHH", "HHHHHHHH", "HHHH...H", "H.......", "H......."],
        side=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHH..HHH", "HH...H..", "H.......", "........"],
        back=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "H.HHH.HH"],
        hat_front=["HHHHHHHH", "HHH....."], hat_side=["HHHHHHHH", "HHH.HH.H"],
        hat_back=["HHHHHHHH", "HHHHHHHH", "HH.HHH.H"],
    ),
    "messy": dict(
        front=["HHHHHHHH", "HHHHHHHH", "HH.HH..H", "H......H"],
        side=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHH..HHH", "HH...HH.", "HH......", "........"],
        back=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "H.HH.H.H"],
        hat_front=["HHHHHHHH", "H.HH.HH."], hat_side=["HHHHHHHH", "HHH.HH.H", "H....H.."],
        hat_back=["HHHHHHHH", "HHHHHHHH", "HH.HH.HH", "H..H...H"],
    ),
    "fringe": dict(
        front=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "H......H"],
        side=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHH..HHH", "HHH..HHH", "HHHHHH..", "HHHHH..."],
        back=["HHHHHHHH"] * 8,
        hat_front=["HHHHHHHH", "HHHHHHHH", "H.HH.H.H"], hat_side=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HH.HH..."],
        hat_back=["HHHHHHHH"] * 6 + ["HH.HHH.H", "H...H..."],
    ),
    "bob": dict(
        front=["HHHHHHHH", "HHHHHHHH", "HHHH...H", "H......H", "H......H", "H......H", "H......H"],
        side=["HHHHHHHH"] * 6 + ["HHHHHHH.", "HHHHHH.."],
        back=["HHHHHHHH"] * 8,
        hat_front=["HHHHHHHH", "HHHH...."], hat_side=["HHHHHHHH"] * 5 + ["HHHHHHH.", "HHHHHH..", "H.HH.H.."],
        hat_back=["HHHHHHHH"] * 7 + ["H.HH.HH."],
    ),
    "long": dict(
        front=["HHHHHHHH", "HHHHHHHH", "HHH....H", "H......H", "H......H", "H......H", "H......H", "H......H"],
        side=["HHHHHHHH"] * 8,
        back=["HHHHHHHH"] * 8,
        hat_front=["HHHHHHHH", "HHH....H"], hat_side=["HHHHHHHH"] * 7 + ["HH.HHH.H"],
        hat_back=["HHHHHHHH"] * 8,
        drape=4,
    ),
    "updo": dict(   # pulled up into a bun on the crown (hat layer)
        front=["HHHHHHHH", "HHHHHHHH", "H......H"],
        side=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHH.", "HHH..H..", "HH......", "H.......", "........"],
        back=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "........"],
        hat_front=["..HHHH.."], hat_side=["HHHH....", "HHH....."], hat_back=["..HHHH..", ".HHHHHH.", ".HHHHHH.", "..HHHH.."],
        hat_top=["..HHHH..", ".HHHHHH.", ".HHHHHH.", ".HHHHHH.", "..HHHH..", "........", "........", "........"],
    ),
    "braid": dict(
        front=["HHHHHHHH", "HHHHHHHH", "HHH....H", "H......H", "H......."],
        side=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHH..HHH", "HH...HH.", "H.......", "........"],
        back=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH"],
        hat_front=["HHHHHHHH", "HH......"], hat_side=["HHHHHHHH", "HHH.HHH."],
        hat_back=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "...HH...", "...HH...", "...HH...", "...HH...", "...HH..."],
    ),
    "ponytail": dict(
        front=["HHHHHHHH", "HHHHHHHH", "HH....HH", "H......H"],
        side=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHH..HHH", "HH...H..", "H.......", "........"],
        back=["HHHHHHHH"] * 7 + [".HHHHHH."],
        hat_front=["HHHHHHHH"], hat_side=["HHHHHHHH", "HHHHH.H."],
        hat_back=["HHHHHHHH", "HHHHHHHH", ".HHHHHH.", "..HHHH..", "...HH...", "...HH...", "...HH...", "...HH..."],
    ),
    "receding": dict(
        front=["HHHHHHHH", "HH....HH", "H......H"],
        side=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHH.", "HHH..HH.", "HH...H..", "H.......", "........"],
        back=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "........"],
        top_bald=True,
        hat_side=["....HH.H", "HHHHHHH."], hat_back=["........", "HHHHHHHH", "H.HHH.HH"],
    ),
    "bald": dict(
        front=[], side=["........", "........", "........", "HHHH....", "HHH.....", "HH......", "H.......", "........"],
        back=["........", "........", "........", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "........"],
        top_bald=True, bald=True,
    ),
    "tied": dict(   # pulled back tight into a knot at the nape
        front=["HHHHHHHH", "HHHHHHHH", "H......H"],
        side=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHH.", "HHH..H..", "HH......", "H.......", "........"],
        back=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "........"],
        hat_back=["........", "........", "........", "..HHHH..", ".HHHHHH.", "..HHHH..", "........", "........"],
    ),
    "curly": dict(
        front=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "H......H"],
        side=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHH..HHH", "HHH..HH.", "HHH.....", "........"],
        back=["HHHHHHHH"] * 7 + ["H.HH.HH."],
        hat_front=["HHHHHHHH", "H.HH.HH."], hat_side=["HHHHHHHH", "HHHHHHHH", "H.HH.HH."],
        hat_back=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "H.HH.HH."],
        curl=True,
    ),
    "short_f": dict(  # short crop with a side-swept fringe
        front=["HHHHHHHH", "HHHHHHHH", "HHHH...H", "H.......", "H......."],
        side=["HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHHHHHHH", "HHH..HH.", "HH...H..", "H.......", "........"],
        back=["HHHHHHHH"] * 7 + ["H.HH.HH."],
        hat_front=["HHHHHHHH", "HHH.H..."], hat_side=["HHHHHHHH", "HH.HHH.."], hat_back=["HHHHHHHH", "HHHHHHHH", "H.HH.HH."],
    ),
}

HAIR_PIECES = ("hair", "hair_o", "hairback")


def _strands(sk):
    """Hair texture: 1 px strands 3 rows long, staggered, light on the crown side; curls for 'curly'."""
    curly = HAIR.get(getattr(sk, "hair_style", ""), {}).get("curl")
    grey = getattr(sk, "hair_ramp", "") == "hair_grey"

    def f(part, x, y):
        if curly:
            return (0, 1, 0, -1)[(x + 2 * (y // 2)) % 4]
        if grey:   # the light grey ramp turns a +1 strand into a white speck: grey hair only darkens
            return (0, 0, 0, 0, -1, 0)[(x + 2 * (y // 3)) % 6]
        return (0, 1, 0, 0, -1, 0)[(x + 2 * (y // 3)) % 6]
    from skinlib import texture
    texture(sk, HAIR_PIECES, f)
    # base hair hidden under the outer layer is one step darker (shows only through the gaps: depth)
    h, o = sk.s["head"], sk.s["hat"]
    for y in range(h.h):
        for x in range(h.W):
            c = h.wrap[y][x]
            if c is not None and c[2] == "hair" and o.wrap[y][x] is not None and o.wrap[y][x][2] == "hair_o":
                h.wrap[y][x] = (c[0], c[1] - 1, c[2], c[3])


def hair(sk, style, ramp, base=2, front_override=None, hat=True):
    st = HAIR[style]
    sk.hair_ramp = ramp
    sk.hair_style = style
    keys = {"H": (ramp, base, "hair"), "h": (ramp, base + 1, "hair", True), "d": (ramp, base - 1, "hair", True)}
    keys_o = {"H": (ramp, base, "hair_o"), "h": (ramp, base + 1, "hair_o", True), "d": (ramp, base - 1, "hair_o", True)}
    if not st.get("top_bald"):
        sk.cap("head", "top", sk.cell(ramp, base, "hair"))
        if hat and "hat_front" in st:
            sk.cap("hat", "top", sk.cell(ramp, base, "hair_o"))
            # crown: lighter toward the front edge, a darker whorl at the back
            for x in range(8):
                for y in range(5, 8):
                    if (x + y) % 3:
                        sk.fset("hat", "top", x, y, sk.cell(ramp, base + 1, "hair_o", True))
            sk.fset("hat", "top", 3, 1, sk.cell(ramp, base - 1, "hair_o", True))
            sk.fset("hat", "top", 4, 2, sk.cell(ramp, base - 1, "hair_o", True))
    else:
        if not st.get("bald"):
            for x in range(8):
                for y in range(0, 3):
                    sk.fset("head", "top", x, y, sk.cell(ramp, base, "hair"))
            for y in range(3, 6):
                for x in (0, 7):
                    sk.fset("head", "top", x, y, sk.cell(ramp, base, "hair"))
        sk.fset("head", "top", 3, 5, sk_px(sk, 3))
        sk.fset("head", "top", 4, 5, sk_px(sk, 3))
        sk.fset("head", "top", 4, 4, sk_px(sk, 3))
    fr = front_override or st.get("front", [])
    sk.grid("head", "front", fr, keys)
    sk.grid("head", "right", st["side"], keys)
    sk.grid("head", "left", [r[::-1] for r in st.get("lside", st["side"])], keys)
    sk.grid("head", "back", st["back"], keys)
    if hat:
        if "hat_front" in st:
            sk.grid("hat", "front", st["hat_front"], keys_o)
        if "hat_side" in st:
            sk.grid("hat", "right", st["hat_side"], keys_o)
            sk.grid("hat", "left", [r[::-1] for r in st["hat_side"]], keys_o)
        if "hat_back" in st:
            sk.grid("hat", "back", st["hat_back"], keys_o)
        if "hat_top" in st:
            sk.cap("hat", "top", None)
            sk.grid("hat", "top", st["hat_top"], keys_o)
    if _strands not in sk.post:
        sk.post.append(_strands)


def hair_drape(sk, rows=4):
    """Long hair falling over the upper back (jacket layer), ragged ends."""
    r = sk.hair_ramp
    for y in range(rows):
        for bx in range(1, 7):
            if y == rows - 1 and bx % 2 == 0:
                continue
            sk.fset("jacket", "back", bx, y, sk.cell(r, 2, "hairback"))


def ponytail(sk, rows=3, tie=None):
    r = sk.hair_ramp
    for y in range(rows):
        for bx in (3, 4):
            sk.fset("jacket", "back", bx, y, sk.cell(r, 2, "hairback"))
    if tie:
        for bx in (3, 4):
            sk.fset("hat", "back", bx, 3, sk.cell(tie[0], tie[1], "hair_tie", True))


def braid(sk, rows=6, tie=("cloth", 2)):
    """Three-strand braid down the back: alternating light/shade pairs read as plaits."""
    r = sk.hair_ramp
    for y in range(rows):
        for bx in (3, 4):
            t = 3 if (y + bx) % 2 == 0 else 1
            sk.fset("jacket", "back", bx, y, sk.cell(r, t, "hairback", True))
    for bx in (3, 4):
        sk.fset("jacket", "back", bx, rows, sk.cell(tie[0], tie[1], "hairback", True))
    sk.fset("jacket", "back", 3, rows + 1, sk.cell(r, 2, "hairback", True))
    sk.fset("jacket", "back", 4, rows + 1, sk.cell(r, 1, "hairback", True))



BEARD = {
    # front rows from row 5 down; side faces (right, x0 back .. x7 front)
    "full": dict(front=["........", "HdHHHHdH", "HHH..HHH", "HHHHHHHH"],   # rows 4-7 (row 4 untouched)
                 side=["........", "......HH", ".....HHH", "....HHHH"]),
    "short": dict(front=["........", "........", "HH....HH", "HHHHHHHH"],
                  side=["........", "........", "......HH", ".....HHH"]),
    "moustache": dict(front=["........", "..HddH..", "........", "........"], side=None),
    "goatee": dict(front=["........", "..H..H..", "........", "..HHHH.."], side=None),
    "walrus": dict(front=["........", ".HHddHH.", ".H....H.", "........"], side=None),
    "stubble": dict(front=["........", "........", "d......d", "dddddddd"], side=["........", "........", "......dd", ".....ddd"]),
}


def beard(sk, style, ramp=None, base=2):
    ramp = ramp or sk.hair_ramp
    st = BEARD[style]
    keys = {"H": (ramp, base, "beard"), "d": (ramp, base - 1, "beard", True), "h": (ramp, base + 1, "beard", True)}
    if style == "stubble":
        keys = {"d": (sk.skin_ramp, 1, "skin", True)}
    sk.grid("head", "front", st["front"], keys, y0=4)
    if st.get("side"):
        sk.grid("head", "right", st["side"], keys, y0=4)
        sk.grid("head", "left", [r[::-1] for r in st["side"]], keys, y0=4)
    if style == "full":
        # the lips show through the beard: a skin-tone line (a dark slot here read as a gaping mouth)
        sk.fset("head", "front", 3, 6, sk.cell(sk.skin_ramp, 1, "skin", True))
        sk.fset("head", "front", 4, 6, sk.cell(sk.skin_ramp, 1, "skin", True))


# ---------------------------------------------------------------------------------------------- clothes


def trousers(sk, ramp, tone=2, rows=(0, 11), piece="trousers", short=False, knee=True):
    c = sk.cell(ramp, tone, piece)
    y1 = 5 if short else rows[1]
    for leg in ("rleg", "lleg"):
        sk.rows(leg, rows[0], y1, c)
        sk.cap(leg, "top", c)
    if not short and knee:
        # a fold behind each knee and across the front at the knee
        for leg in ("rleg", "lleg"):
            sk.lset(leg, "front", 1, 6, sk.cell(ramp, tone - 1, piece, True))
            sk.lset(leg, "front", 2, 6, sk.cell(ramp, tone - 1, piece, True))
            sk.lset(leg, "back", 1, 5, sk.cell(ramp, tone - 1, piece, True))
            sk.lset(leg, "back", 2, 5, sk.cell(ramp, tone - 1, piece, True))


def skirt(sk, ramp, tone=2, rows=10, piece="skirt", hem=None):
    """Long skirt on the leg layers (body layer) with a hem band on the pants layer."""
    c = sk.cell(ramp, tone, piece)
    for leg in ("rleg", "lleg"):
        sk.rows(leg, 0, rows, c)
        sk.cap(leg, "top", c)
        # fold lines on the front and back
        for y in range(2, rows):
            sk.lset(leg, "front", 3, y, sk.cell(ramp, tone - 1, piece, True))
            sk.lset(leg, "back", 1, y, sk.cell(ramp, tone - 1, piece, True))
    if hem:
        h = sk.cell(hem[0], hem[1], "skirt_hem")
        for leg in ("rpants", "lpants"):
            sk.rows(leg, rows - 1, rows, h)


def boots(sk, ramp, height=3, tone=1, cuff=None, toe=True, piece="boots"):
    c = sk.cell(ramp, tone, piece)
    y0 = 12 - height
    for leg in ("rleg", "lleg"):
        sk.rows(leg, y0, 11, c)
        sk.cap(leg, "bottom", sk.cell(ramp, max(0, tone - 1), piece))
        if toe:
            # toe cap catches the light on the front
            sk.lset(leg, "front", 1, 11, sk.cell(ramp, tone + 1, piece, True))
            sk.lset(leg, "front", 2, 11, sk.cell(ramp, tone + 1, piece, True))
        # sole
        for f in ("outer", "front", "inner", "back"):
            for x in range(4):
                sk.lset(leg, f, x, 11, sk.cell(ramp, max(0, tone - 1), piece, True)) if not (toe and f == "front" and x in (1, 2)) else None
    if cuff:
        cc = sk.cell(cuff[0], cuff[1], "boot_cuff")
        for leg in ("rpants", "lpants"):
            sk.rows(leg, y0, y0, cc)


def shoes(sk, ramp, tone=1):
    boots(sk, ramp, height=2, tone=tone)


def shirt(sk, ramp, tone=2, sleeve="long", neck="round", piece="shirt", cuff=True, hands=3):
    c = sk.cell(ramp, tone, piece)
    sk.rows("body", 0, 11, c)
    sk.cap("body", "top", c)
    sk.cap("body", "bottom", c)
    s_end = {"long": 11 - hands, "elbow": 5, "short": 3, "rolled": 4, "none": -1}[sleeve]
    for arm in ("rarm", "larm"):
        if s_end >= 0:
            sk.rows(arm, 0, s_end, c)
            sk.cap(arm, "top", c)
        if sleeve == "long" and cuff:
            for f in ("outer", "front", "inner", "back"):
                for x in range(4):
                    sk.lset(arm, f, x, s_end, sk.cell(ramp, tone - 1, piece, True))
    if sleeve == "rolled":
        # the roll sits on the sleeve layer, one row proud of the forearm
        rc = sk.cell(ramp, tone + 1, piece + "_roll")
        for sl in ("rsleeve", "lsleeve"):
            sk.rows(sl, 4, 5, rc)
            for f in ("outer", "front", "inner", "back"):
                for x in range(4):
                    sk.lset(sl, f, x, 5, sk.cell(ramp, tone, piece + "_roll", True))
    neckline(sk, neck)


def neckline(sk, neck):
    S = lambda t: sk_px(sk, t)
    if neck == "v":
        for x in (2, 3, 4, 5):
            sk.fset("body", "front", x, 0, S(2))
        sk.fset("body", "front", 3, 1, S(1))
        sk.fset("body", "front", 4, 1, S(1))
        sk.fset("body", "front", 3, 0, S(1))
        sk.fset("body", "front", 4, 0, S(1))
    elif neck == "round":
        for x in (3, 4):
            sk.fset("body", "front", x, 0, S(1))
    elif neck == "deep":
        for x in (2, 3, 4, 5):
            sk.fset("body", "front", x, 0, S(2))
        for x in (3, 4):
            sk.fset("body", "front", x, 1, S(2))
            sk.fset("body", "front", x, 2, S(1))


def collar(sk, ramp, tone=3, piece="collar", style="flat"):
    """Shirt collar points on the jacket layer (row 0-1 front, row 0 round the back)."""
    c = sk.cell(ramp, tone, piece)
    if style == "flat":
        for x in (1, 2, 5, 6):
            sk.fset("jacket", "front", x, 0, c)
        sk.fset("jacket", "front", 2, 1, sk.cell(ramp, tone - 1, piece, True))
        sk.fset("jacket", "front", 5, 1, sk.cell(ramp, tone - 1, piece, True))
        for bx in range(8):
            sk.fset("jacket", "back", bx, 0, c)
    elif style == "stand":
        for x in (0, 1, 2, 5, 6, 7):
            sk.fset("jacket", "front", x, 0, c)
        for bx in range(8):
            sk.fset("jacket", "back", bx, 0, c)
        for f in ("right", "left"):
            for x in range(4):
                sk.fset("jacket", f, x, 0, c)


def vest(sk, ramp, tone=2, to_row=10, opening=(3, 4), piece="vest", buttons=None, back_seam=True, open_rows=None):
    c = sk.cell(ramp, tone, piece)
    for f in SIDES:
        for x in range(sk.s["jacket"].fw(f)):
            for y in range(0, to_row + 1):
                sk.fset("jacket", f, x, y, c)
    sk.cap("jacket", "top", c)
    # armholes: shoulders stay on the sleeve, vest top on the body is narrower at the sides
    open_rows = open_rows if open_rows is not None else range(0, to_row + 1)
    for y in open_rows:
        for x in opening:
            sk.fset("jacket", "front", x, y, None)
    # neck
    for x in (2, 5):
        sk.fset("jacket", "front", x, 0, None)
    # lapel shade along the opening
    for y in range(1, to_row + 1):
        if y in open_rows:
            sk.fset("jacket", "front", opening[0] - 1, y, sk.cell(ramp, tone + 1, piece, True) if y < 4 else c)
    if back_seam:
        for y in range(to_row - 3, to_row + 1):
            sk.fset("jacket", "back", 3, y, sk.cell(ramp, tone - 1, piece, True))
    if buttons:
        b = sk.cell(buttons[0], buttons[1], piece, True)
        for y in range(3, to_row, 3):
            sk.fset("jacket", "front", opening[1] + 1, y, b)


def coat(sk, ramp, tone=2, to_leg=6, trim=None, sleeves=True, piece="coat", cuff=None, opening=True,
         sleeve_rows=8, edge=None, edge_w=2, hood_back=False):
    """Coat on the jacket layer, its skirt on the pants layers down to leg row ``to_leg``.

    to_leg: -1 = waist length, 1 = hip (villager max), 5+ = knee (facility / rift only, §3.3).
    trim:   2 px vertical front edge (gold.3 for facilities).
    edge:   coloured band along the whole hem and front edge (rift vio.3, 2 px).
    """
    c = sk.cell(ramp, tone, piece)
    for f in SIDES:
        for x in range(sk.s["jacket"].fw(f)):
            for y in range(12):
                sk.fset("jacket", f, x, y, c)
    sk.cap("jacket", "top", c)
    for x in (3, 4):
        sk.fset("jacket", "front", x, 0, None)
    if to_leg >= 0:
        for leg in ("rpants", "lpants"):
            for f in ("outer", "front", "back", "inner"):
                for x in range(4):
                    for y in range(0, to_leg + 1):
                        sk.lset(leg, f, x, y, c)
        # the skirt hangs from the waist: back vent and side folds
        for leg in ("rpants", "lpants"):
            for y in range(1, to_leg + 1):
                sk.lset(leg, "outer", 1, y, sk.cell(ramp, tone - 1, piece, True))
                sk.lset(leg, "back", 3, y, sk.cell(ramp, tone - 1, piece, True))
    if sleeves:
        for sl in ("rsleeve", "lsleeve"):
            for f in ("outer", "front", "inner", "back"):
                for x in range(4):
                    for y in range(0, sleeve_rows + 1):
                        sk.lset(sl, f, x, y, c)
            sk.cap(sl, "top", c)
            if cuff:
                cc = sk.cell(cuff[0], cuff[1], piece + "_cuff")
                for f in ("outer", "front", "inner", "back"):
                    for x in range(4):
                        sk.lset(sl, f, x, sleeve_rows, cc)
    if trim:
        t = sk.cell(trim[0], trim[1], piece + "_trim")
        for y in range(1, 12):
            for x in (3, 4):
                sk.fset("jacket", "front", x, y, t)
        for y in range(0, to_leg + 1):
            for leg in ("rpants", "lpants"):
                sk.lset(leg, "front", 3, y, t)
    if edge:
        e = sk.cell(edge[0], edge[1], piece + "_edge")
        # front edges either side of the opening
        # edge_w px of edge colour either side of a 2 px dark opening (torso 1-2 | 3-4 | 5-6 for edge_w 2)
        for y in range(0, 12):
            for x in list(range(3 - edge_w, 3)) + list(range(5, 5 + edge_w)):
                sk.fset("jacket", "front", x, y, e)
        for x in (3, 4):
            sk.fset("jacket", "front", x, 0, None)
            for y in range(1, 12):
                sk.fset("jacket", "front", x, y, sk.cell(ramp, max(0, tone - 1), piece + "_in"))
        # hem band round the skirt
        if to_leg >= 0:
            for leg in ("rpants", "lpants"):
                for f in ("outer", "front", "back", "inner"):
                    for x in range(4):
                        for y in range(to_leg - edge_w + 1, to_leg + 1):
                            sk.lset(leg, f, x, y, e)
                for y in range(0, to_leg + 1):
                    for x in range(3 - edge_w, 3):
                        sk.lset(leg, "front", x, y, e)
                    if y < to_leg - edge_w + 1:
                        sk.lset(leg, "front", 3, y, sk.cell(ramp, max(0, tone - 1), piece + "_in"))
                # inner lining shows at the split between the legs
                for y in range(0, to_leg - edge_w + 1):
                    sk.lset(leg, "inner", 0, y, sk.cell(ramp, max(0, tone - 1), piece + "_in"))
        if sleeves:
            for sl in ("rsleeve", "lsleeve"):
                for f in ("outer", "front", "inner", "back"):
                    for x in range(4):
                        sk.lset(sl, f, x, sleeve_rows, e)
                        sk.lset(sl, f, x, sleeve_rows - 1, e)


def belt(sk, ramp, row=9, h=1, tone=1, buckle=None, piece="belt", buckle_x=3):
    c = sk.cell(ramp, tone, piece)
    for f in SIDES:
        for x in range(sk.s["jacket"].fw(f)):
            for y in range(row, row + h):
                sk.fset("jacket", f, x, y, c)
    if buckle:
        b = sk.cell(buckle[0], buckle[1], piece + "_buckle")
        bd = sk.cell(buckle[0], buckle[1] - 1, piece + "_buckle", True)
        for y in range(row, row + h):
            sk.fset("jacket", "front", buckle_x, y, b)
            sk.fset("jacket", "front", buckle_x + 1, y, bd if h > 1 and y == row + h - 1 else b)


def sash(sk, ramp, tone=2, layer="jacket", shoulder="right", piece="sash", w=3):
    """Diagonal band from one shoulder to the opposite hip, continuous front -> side -> back (§3.3)."""
    s = sk.s[layer]
    c = sk.cell(ramp, tone, piece)
    lit = sk.cell(ramp, tone + 1, piece, True)
    dk = sk.cell(ramp, tone - 1, piece, True)
    # wrap x: front 4..11, left side 12..15, back 16..23 for shoulder=right (mirror for left)
    for x in range(s.W):
        if shoulder == "right":
            k = x - 4 if 4 <= x <= 13 else (23 - x if 14 <= x <= 23 else None)
        else:
            # over the left shoulder: front from fx7 (x=11) toward fx0, right side, back from bx0 (x=16)
            if 2 <= x <= 11:
                k = 11 - x
            elif x >= 16:
                k = x - 16
            elif x <= 1:
                k = 8 + x  # right side face back half continues the band
            else:
                k = None
        if k is None:
            continue
        for t in range(w):
            y = k + t
            if 0 <= y < s.h:
                s.wrap[y][x] = lit if t == 0 else (dk if t == w - 1 else c)
    # over the shoulder top
    cols = (0, 1) if shoulder == "right" else (6, 7)
    for y in range(4):
        for x in cols:
            sk.fset(layer, "top", x, y, c)


def apron(sk, ramp, tone=2, top=2, legs=4, back_x=True, piece="apron", x0=1, x1=6, strap=None, pocket=True):
    """Merchant apron (§3.3): front panel fx x0..x1 rows top..11 + leg tops, neck straps, X straps on the back."""
    c = sk.cell(ramp, tone, piece)
    for y in range(top, 12):
        for x in range(x0, x1 + 1):
            sk.fset("jacket", "front", x, y, c)
    for leg in ("rpants", "lpants"):
        for y in range(0, legs):
            for lx in range(4):
                # leg front limb-relative x from the outer edge: panel covers the inner three columns
                if lx >= 1:
                    sk.lset(leg, "front", lx, y, c)
        sk.lset(leg, "front", 1, legs - 1, sk.cell(ramp, tone - 1, piece, True))
    st = sk.cell(*(strap or (ramp, tone - 1)), piece + "_strap")
    for y in range(0, top):
        sk.fset("jacket", "front", x0 + 1, y, st)
        sk.fset("jacket", "front", x1 - 1, y, st)
    # waist ties round the sides
    for f in ("right", "left"):
        for x in range(4):
            sk.fset("jacket", f, x, 8, st)
    if back_x:
        for i in range(8):
            y = i
            for dx in (0, 1):
                a, b = i + dx, 7 - i - dx
                if 0 <= a < 8:
                    sk.fset("jacket", "back", a, y, st)
                if 0 <= b < 8:
                    sk.fset("jacket", "back", b, y, st)
        for bx in range(8):
            sk.fset("jacket", "back", bx, 8, st)
    if pocket:
        pk = sk.cell(ramp, tone - 1, piece, True)
        for x in range(x0 + 1, x1):
            sk.fset("jacket", "front", x, 7, pk)


def stripes(sk, a, b, part_rows=(2, 11), arms=True, piece="shirt"):
    """Horizontal sailor stripes, 2 px bands (stay readable as one blue mass at 16 blocks)."""
    for y in range(part_rows[0], part_rows[1] + 1):
        ramp, tone = (a if ((y - part_rows[0]) // 2) % 2 == 0 else b)
        c = sk.cell(ramp, tone, piece)
        for f in SIDES:
            for x in range(sk.s["body"].fw(f)):
                cur = sk.fget("body", f, x, y)
                if cur is not None and cur[2] == piece:
                    sk.fset("body", f, x, y, c)
    if arms:
        for arm in ("rarm", "larm"):
            for y in range(0, 12):
                ramp, tone = (a if ((y + part_rows[0]) // 2) % 2 == 0 else b)
                c = sk.cell(ramp, tone, piece)
                for f in SIDES:
                    for x in range(sk.s[arm].fw(f)):
                        cur = sk.fget(arm, f, x, y)
                        if cur is not None and cur[2] == piece:
                            sk.fset(arm, f, x, y, c)


def gloves(sk, ramp, tone=1, rows=3, cuff=True, piece="gloves"):
    c = sk.cell(ramp, tone, piece)
    for arm in ("rarm", "larm"):
        sk.rows(arm, 12 - rows, 11, c)
        sk.cap(arm, "bottom", c)
    if cuff:
        cc = sk.cell(ramp, tone + 1, piece + "_cuff")
        for sl in ("rsleeve", "lsleeve"):
            sk.rows(sl, 12 - rows, 12 - rows, cc)


def elbows(sk, piece="shirt"):
    """Fold at the inside of each elbow (sleeve rows 5-6, inner face)."""
    for arm in ("rarm", "larm"):
        for y, x in ((5, 1), (5, 2), (6, 2)):
            c = sk.fget(arm, *sk.limb_face(arm, "inner", x), y)
            if c is not None and c[2] == piece:
                sk.lset(arm, "inner", x, y, sk.cell(c[0], c[1] - 1, piece, True))


def fur_trim(sk, ramp, rows=(0, 1), piece="fur", sleeves_at=None):
    c = sk.cell(ramp, 3, piece)
    d = sk.cell(ramp, 2, piece, True)
    for f in SIDES:
        for x in range(sk.s["jacket"].fw(f)):
            for y in range(rows[0], rows[1] + 1):
                sk.fset("jacket", f, x, y, c)
            # ragged lower edge
            if (x % 2) == 0:
                sk.fset("jacket", f, x, rows[1] + 1, d)
    sk.cap("jacket", "top", c)
    for x in (3, 4):
        sk.fset("jacket", "front", x, 0, None)
    if sleeves_at is not None:
        for sl in ("rsleeve", "lsleeve"):
            for f in ("outer", "front", "inner", "back"):
                for x in range(4):
                    sk.lset(sl, f, x, sleeves_at, c)
                    if x % 2 == 0:
                        sk.lset(sl, f, x, sleeves_at + 1, d)


def shawl(sk, ramp, tone=2, piece="shawl", depth=5):
    c = sk.cell(ramp, tone, piece)
    dk = sk.cell(ramp, tone - 1, piece, True)
    for y in range(depth + 1):
        # front: V point at the centre
        for x in range(8):
            if abs(x - 3.5) + 0.5 > (depth - y) * 0.9 + 0.5 and y > 1:
                continue
            sk.fset("jacket", "front", x, y, c)
        for bx in range(8):
            if y <= depth + 1:
                sk.fset("jacket", "back", bx, y, c)
    for y in range(depth + 2):
        for bx in range(8):
            if abs(bx - 3.5) + 0.5 > (depth + 2 - y) * 1.0 + 0.5 and y > 2:
                continue
            sk.fset("jacket", "back", bx, y, c)
    for f in ("right", "left"):
        for x in range(4):
            for y in range(0, 3):
                sk.fset("jacket", f, x, y, c)
    sk.cap("jacket", "top", c)
    for x in (3, 4):
        sk.fset("jacket", "front", x, 0, None)
    # over the shoulders
    for sl in ("rsleeve", "lsleeve"):
        for f in ("outer", "front", "back"):
            for x in range(4):
                sk.lset(sl, f, x, 0, c)
                sk.lset(sl, f, x, 1, c if f != "front" or x > 1 else c)
        sk.cap(sl, "top", c)
    return dk


def scarf(sk, ramp, tone=2, piece="scarf", tail=("right", 4)):
    c = sk.cell(ramp, tone, piece)
    for f in SIDES:
        for x in range(sk.s["jacket"].fw(f)):
            sk.fset("jacket", f, x, 0, c)
            sk.fset("jacket", f, x, 1, c)
    sk.cap("jacket", "top", c, rows=(0, 1, 2, 3))
    side, n = tail
    tx = (1, 2) if side == "right" else (5, 6)
    for y in range(2, 2 + n):
        for x in tx:
            sk.fset("jacket", "front", x, y, c)
    sk.fset("jacket", "front", tx[0], 2 + n - 1, sk.cell(ramp, tone - 1, piece, True))


def hood(sk, ramp, tone=2, piece="hood", cowl=True, low=False, rim=True, inner=None):
    """Hood on the hat layer, framing the face; shade one ring of face texels inside it (§3.3 rift)."""
    c = sk.cell(ramp, tone, piece)
    for f in ("right", "left", "back"):
        for x in range(8):
            for y in range(8):
                sk.fset("hat", f, x, y, c)
    sk.cap("hat", "top", c)
    top_rows = 2 if low else 1
    for x in range(8):
        for y in range(top_rows + 1):
            sk.fset("hat", "front", x, y, c)
    for y in range(top_rows + 1, 8):
        sk.fset("hat", "front", 0, y, c)
        sk.fset("hat", "front", 7, y, c)
    # hood peak catches the light, inner edge darker
    for x in range(1, 7):
        sk.fset("hat", "front", x, top_rows, sk.cell(ramp, tone - 1, piece, True))
    sk.fset("hat", "front", 0, 7, sk.cell(ramp, tone - 1, piece, True))
    sk.fset("hat", "front", 7, 7, sk.cell(ramp, tone - 1, piece, True))
    # back seam
    for y in range(1, 7):
        sk.fset("hat", "back", 3, y, sk.cell(ramp, tone - 1, piece, True))
    if rim:
        # the head beneath: one texel ring of shadow round the face, hair hidden under the hood
        for y in range(top_rows + 1, 8):
            sk.fset("head", "front", 1, y, sk_px(sk, 1)) if sk.fget("head", "front", 1, y) is None or sk.fget("head", "front", 1, y)[2] == "skin" and not sk.fget("head", "front", 1, y)[3] else None
            sk.fset("head", "front", 6, y, sk_px(sk, 1)) if sk.fget("head", "front", 6, y) is None or sk.fget("head", "front", 6, y)[2] == "skin" and not sk.fget("head", "front", 6, y)[3] else None
        for x in range(1, 7):
            sk.fset("head", "front", x, top_rows + 1, sk_px(sk, 1)) if (sk.fget("head", "front", x, top_rows + 1) or (0, 0, "skin", False))[2] in ("skin", "hair") else None
        inner = inner or (ramp, max(0, tone - 2))
        ic = sk.cell(inner[0], inner[1], piece + "_in", True)
        for x in range(8):
            for y in range(top_rows + 1):
                sk.fset("head", "front", x, y, ic)
        for y in range(top_rows + 1, 8):
            sk.fset("head", "front", 0, y, ic)
            sk.fset("head", "front", 7, y, ic)
    if cowl:
        for f in SIDES:
            for x in range(sk.s["jacket"].fw(f)):
                sk.fset("jacket", f, x, 0, c)
        for bx in range(8):
            sk.fset("jacket", "back", bx, 1, c)
            if 1 <= bx <= 6:
                sk.fset("jacket", "back", bx, 2, c)
            if 2 <= bx <= 5:
                sk.fset("jacket", "back", bx, 3, sk.cell(ramp, tone - 1, piece, True))
        for x in (3, 4):
            sk.fset("jacket", "front", x, 0, None)
        sk.cap("jacket", "top", c)
        for sl in ("rsleeve", "lsleeve"):
            sk.cap(sl, "top", c, rows=(0, 1, 2, 3))


def head_wrap(sk, ramp, tone=2, piece="wrap", tail=True, face_cover=False, band=None):
    """Cloth wound round the head (hat layer). Bands of the wrap slope one texel per two across."""
    c = sk.cell(ramp, tone, piece)
    lit = sk.cell(ramp, tone + 1, piece, True)
    dk = sk.cell(ramp, tone - 1, piece, True)
    for f in ("right", "left", "back", "front"):
        for x in range(8):
            for y in range(0, 4 if f != "front" else 3):
                sk.fset("hat", f, x, y, c)
    sk.cap("hat", "top", c)
    # wound turns
    for x in range(8):
        sk.fset("hat", "front", x, 2, dk if x % 3 == 0 else c)
        sk.fset("hat", "front", x, 0, lit if x % 4 in (1, 2) else c)
    for f in ("right", "left", "back"):
        for x in range(8):
            yy = 1 + (x // 3) % 2
            sk.fset("hat", f, x, yy, dk)
    if band:
        b = sk.cell(band[0], band[1], piece + "_band", True)
        for x in range(8):
            sk.fset("hat", "front", x, 2, b)
            for f in ("right", "left", "back"):
                sk.fset("hat", f, x, 3, b)
    if tail:
        for y in range(4, 8):
            for x in (5, 6):
                sk.fset("hat", "back", x, y, c if y < 7 else dk)
        for y in range(0, 3):
            for bx in (5, 6):
                sk.fset("jacket", "back", bx, y, sk.cell(ramp, tone, piece + "_tail"))
    if face_cover:
        for x in range(8):
            for y in range(5, 8):
                sk.fset("hat", "front", x, y, c)
        for x in range(8):
            sk.fset("hat", "front", x, 5, lit if x not in (0, 7) else c)
        for f in ("right", "left"):
            for x in range(8):
                for y in range(4, 8):
                    sk.fset("hat", f, x, y, c)
        for x in range(8):
            for y in range(4, 8):
                sk.fset("hat", "back", x, y, c)
        for y in range(4, 8):
            sk.fset("hat", "back", 3, y, dk)
    # hair hidden: forehead edge under the wrap is shaded
    for x in range(8):
        cur = sk.fget("head", "front", x, 3)
        if cur is not None and cur[2] == "skin" and not cur[3]:
            sk.fset("head", "front", x, 3, sk_px(sk, 1))


def goggles(sk, strap=("leather", 1), rim=("bronze", 2), lens=("dye_slate", 3), row=2):
    st = sk.cell(strap[0], strap[1], "goggle_strap")
    for f in ("right", "left", "back"):
        for x in range(8):
            sk.fset("hat", f, x, row, st)
    for x in range(8):
        sk.fset("hat", "front", x, row, st)
    r = sk.cell(rim[0], rim[1], "goggles")
    rl = sk.cell(rim[0], rim[1] + 1, "goggles", True)
    ln = sk.cell(lens[0], lens[1], "goggles", True)
    lh = sk.cell(lens[0], lens[1] + 1 if lens[1] < 3 else lens[1], "goggles", True)
    for x0 in (1, 5):
        sk.fset("hat", "front", x0, row - 1, rl)
        sk.fset("hat", "front", x0 + 1, row - 1, rl)
        sk.fset("hat", "front", x0, row, ln)
        sk.fset("hat", "front", x0 + 1, row, lh)
        sk.fset("hat", "front", x0, row + 1, r)
        sk.fset("hat", "front", x0 + 1, row + 1, r)
    sk.fset("hat", "front", 0, row, r)
    sk.fset("hat", "front", 7, row, r)


def pouch(sk, ramp, tone=2, side="right", row=9, w=2, h=2, flap=None, piece=None, face="front"):
    piece = piece or f"pouch_{side}_{row}"
    c = sk.cell(ramp, tone, piece)
    fl = sk.cell(*(flap or (ramp, tone + 1)), piece, True)
    if face == "front":
        xs = range(0, w) if side == "right" else range(8 - w, 8)
    elif face == "back":
        xs = range(8 - w, 8) if side == "right" else range(0, w)
    else:
        xs = range(0, w)
    for y in range(row, row + h):
        for x in xs:
            sk.fset("jacket", face, x, y, fl if y == row else c)


def bottles(sk, colors, row=8, start=1, piece="bottles"):
    """Small potion bottles hanging on the belt (jacket layer): cork, glass body."""
    x = start
    for col in colors:
        sk.fset("jacket", "front", x, row, sk.cell("wood", 3, piece, True))
        sk.fset("jacket", "front", x, row + 1, sk.cell(col[0], col[1], piece, True))
        sk.fset("jacket", "front", x, row + 2, sk.cell(col[0], col[1] - 1, piece, True))
        x += 2


def knee_pads(sk, ramp, tone=2, rows=(5, 7), piece="knee"):
    c = sk.cell(ramp, tone, piece)
    for leg in ("rpants", "lpants"):
        for y in range(rows[0], rows[1] + 1):
            for x in range(4):
                sk.lset(leg, "front", x, y, c)
            for x in (2, 3):
                sk.lset(leg, "outer", x, y, c)
        for x in range(4):
            sk.lset(leg, "front", x, rows[0], sk.cell(ramp, tone + 1, piece, True))


def strap(sk, ramp, tone=1, shoulder="left", piece="strap"):
    """Thin 1 px bag strap over a shoulder (back + front), cross-body."""
    sash(sk, ramp, tone, shoulder=shoulder, piece=piece, w=2)


def patch(sk, part, face, cells, ramp, tone, piece="patch", fixed=True):
    for (x, y) in cells:
        sk.lset(part, face, x, y, sk.cell(ramp, tone, piece, fixed))


# ---------------------------------------------------------------------------------------------- details


def suspenders(sk, ramp, tone=1, piece="braces", x=(1, 6)):
    """Two straight braces front and back (not the merchant X), buttoned to the trousers."""
    c = sk.cell(ramp, tone, piece)
    for y in range(0, 12):
        for fx in x:
            sk.fset("jacket", "front", fx, y, c)
        for bx in (2, 5):
            sk.fset("jacket", "back", bx, y, c)
    for fx in x:
        sk.fset("jacket", "front", fx, 11, sk.cell("bronze", 2, piece + "_btn", True))
    sk.cap("jacket", "top", c, rows=(0, 1, 2, 3), cols=(x[0], x[1]))


def tattoo(sk, arm, cells, ramp=("dye_indigo", 1)):
    for (face, x, y) in cells:
        sk.lset(arm, face, x, y, sk.cell(ramp[0], ramp[1], "skin", True))


def spectacles(sk, rim=("bronze", 2), lens=None):
    """Round rims round both eyes on the hat layer (one texel proud of the face)."""
    r = sk.cell(rim[0], rim[1], "specs", True)
    for x in (0, 3, 4, 7):
        sk.fset("hat", "front", x, 4, r)
    for x in (1, 2, 5, 6):
        sk.fset("hat", "front", x, 3, r)
        sk.fset("hat", "front", x, 5, r)
    if lens:
        ln = sk.cell(lens[0], lens[1], "specs", True)
        for x in (1, 6):
            sk.fset("hat", "front", x, 4, ln)


def pipe(sk):
    """Short wooden pipe at the right corner of the mouth."""
    sk.fset("head", "front", 2, 6, sk.cell("wood", 1, "skin", True))
    sk.fset("head", "front", 1, 6, sk.cell("wood", 1, "skin", True))
    sk.fset("hat", "front", 0, 6, sk.cell("wood", 2, "pipe", True))
    sk.fset("hat", "front", 0, 5, sk.cell("wood", 3, "pipe", True))
    sk.fset("hat", "right", 7, 6, sk.cell("wood", 1, "pipe", True))


def earrings(sk, ramp=("gold", 4)):
    for f, x in (("right", 3), ("left", 4)):
        sk.fset("head", f, x, 6, sk.cell(ramp[0], ramp[1], "skin", True))


def kerchief(sk, ramp, tone=2, piece="kerchief", knot="front"):
    """Neckerchief: a band at the collar (jacket rows 0-1) with the knot and a small point on the front."""
    c = sk.cell(ramp, tone, piece)
    for f in SIDES:
        for x in range(sk.s["jacket"].fw(f)):
            sk.fset("jacket", f, x, 0, c)
    for x in (2, 3, 4, 5):
        sk.fset("jacket", "front", x, 1, c)
    sk.fset("jacket", "front", 3, 2, c)
    sk.fset("jacket", "front", 4, 2, sk.cell(ramp, tone - 1, piece, True))
    sk.fset("jacket", "front", 3, 3, sk.cell(ramp, tone - 1, piece, True))
    sk.cap("jacket", "top", c)
    for x in (3, 4):
        sk.fset("jacket", "front", x, 0, sk.cell(ramp, tone + 1, piece, True))


def quilt(sk, pieces, step=3, style="diamond"):
    """Quilting on padded garments, stitched lines one step darker: a diamond lattice, or horizontal channels
    every ``step`` rows (style="rows", calmer at range)."""
    from skinlib import texture

    def f(part, x, y):
        if style == "rows":
            return -1 if y % step == step - 1 else 0
        return -1 if ((x + y) % (step * 2) == 0 or (x - y) % (step * 2) == 0) else 0
    sk.post.append(lambda s: texture(s, pieces, f))


def stains(sk, part, face, cells, ramp, tone, piece="stain"):
    for (x, y) in cells:
        sk.lset(part, face, x, y, sk.cell(ramp, tone, piece, True))


def bracer(sk, arm, ramp, tone=1, rows=(7, 9), piece="bracer", buckle=None):
    """Leather bracer on one forearm (sleeve layer)."""
    sl = "rsleeve" if arm == "r" else "lsleeve"
    c = sk.cell(ramp, tone, piece)
    for y in range(rows[0], rows[1] + 1):
        for f in ("outer", "front", "inner", "back"):
            for x in range(4):
                sk.lset(sl, f, x, y, c)
    for f in ("outer", "front", "inner", "back"):
        for x in range(4):
            sk.lset(sl, f, x, rows[0], sk.cell(ramp, tone + 1, piece, True))
    if buckle:
        sk.lset(sl, "outer", 1, rows[0] + 1, sk.cell(buckle[0], buckle[1], piece, True))


def bandage(sk, leg, rows=(5, 7), ramp=("dye_linen", 2)):
    """Cloth wound round one knee (pants layer), sloped turns."""
    pl = "rpants" if leg == "r" else "lpants"
    for y in range(rows[0], rows[1] + 1):
        for f in ("outer", "front", "inner", "back"):
            for x in range(4):
                t = ramp[1] + (1 if (x // 2 + y) % 3 == 0 else (-1 if (x // 2 + y) % 3 == 2 else 0))
                sk.lset(pl, f, x, y, sk.cell(ramp[0], t, "bandage", True))


def knot_cord(sk, side="right", ramp=("hair_blond", 2), length=5, row=9):
    """Counting cord hanging from the belt: a 1 px cord with lighter knots every other texel."""
    fx = 1 if side == "right" else 6
    for i in range(length):
        y = row + 1 + i
        tone = ramp[1] + (1 if i % 2 == 0 else -1)
        if y < 12:
            sk.fset("jacket", "front", fx, y, sk.cell(ramp[0], tone, "cord", True))
        else:
            leg = "rpants" if side == "right" else "lpants"
            sk.lset(leg, "front", 0, y - 12, sk.cell(ramp[0], tone, "cord", True))


def satchel(sk, ramp=("leather", 2), shoulder="left", side="right", row=8, flap=None):
    """Bag on a cross-body strap: the strap (2 px sash) and the bag at the opposite hip."""
    sash(sk, ramp[0], ramp[1] - 1, shoulder=shoulder, piece="satchel_strap", w=2)
    c = sk.cell(ramp[0], ramp[1], "satchel")
    fl = sk.cell(*(flap or (ramp[0], ramp[1] + 1)), "satchel", True)
    face = "right" if side == "right" else "left"
    for x in range(4):
        for y in range(row, row + 3):
            sk.fset("jacket", face, x, y, fl if y == row else c)
    xs = (0, 1) if side == "right" else (6, 7)
    for x in xs:
        for y in range(row, row + 3):
            sk.fset("jacket", "front", x, y, fl if y == row else c)


def bundles(sk, colors, row=9, piece="herbs"):
    """Herb bundles tied to the belt: stalks (2 rows) with a darker tie."""
    xs = [0, 2, 5, 7]
    for x, col in zip(xs, colors):
        sk.fset("jacket", "front", x, row, sk.cell(col[0], col[1] + 1, piece, True))
        sk.fset("jacket", "front", x, row + 1, sk.cell(col[0], col[1], piece, True))
        sk.fset("jacket", "front", x, row + 2, sk.cell(col[0], col[1] - 1, piece, True))


def soot(sk, cells_by_part, ramp=("ash", 1)):
    for part, face, cells in cells_by_part:
        for (x, y) in cells:
            cur = sk.fget(part, *sk.limb_face(part, face, x), y) if part in ("rarm", "larm", "rleg", "lleg") else sk.fget(part, face, x, y)
            if cur is not None:
                sk.lset(part, face, x, y, sk.cell(ramp[0], ramp[1], cur[2], True))


def gambeson(sk, ramp, tone=2, to_row=11, piece="gambeson", skirt=1):
    """Padded jacket (light armour): vertical quilted channels, a stand collar, short skirt over the hips."""
    c = sk.cell(ramp, tone, piece)
    for f in SIDES:
        for x in range(sk.s["jacket"].fw(f)):
            for y in range(0, to_row + 1):
                sk.fset("jacket", f, x, y, c)
    sk.cap("jacket", "top", c)
    for leg in ("rpants", "lpants"):
        for f in ("outer", "front", "back", "inner"):
            for x in range(4):
                for y in range(0, skirt + 1):
                    sk.lset(leg, f, x, y, c)
    for sl in ("rsleeve", "lsleeve"):
        for f in ("outer", "front", "inner", "back"):
            for x in range(4):
                for y in range(0, 9):
                    sk.lset(sl, f, x, y, c)
        sk.cap(sl, "top", c)
    from skinlib import texture

    def channels(part, x, y):
        return -1 if x % 3 == 2 else 0
    sk.post.append(lambda s: texture(s, (piece,), channels))


def pauldron(sk, side, ramp, tone=2, piece="pauldron", trim=None):
    """Hardened leather shoulder plate (sleeve layer rows 0-3, two lames)."""
    sl = "rsleeve" if side == "r" else "lsleeve"
    c = sk.cell(ramp, tone, piece + side)
    for y in range(0, 4):
        for f in ("outer", "front", "inner", "back"):
            for x in range(4):
                if f == "inner" and y > 0:
                    continue
                sk.lset(sl, f, x, y, c)
    for f in ("outer", "front", "back"):
        for x in range(4):
            sk.lset(sl, f, x, 2, sk.cell(ramp, tone - 1, piece + side, True))
            if trim:
                sk.lset(sl, f, x, 3, sk.cell(trim[0], trim[1], piece + side, True))
    sk.cap(sl, "top", c)
