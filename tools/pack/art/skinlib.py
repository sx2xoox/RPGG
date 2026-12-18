"""Pixel painter for 64x64 player-format skins (NPC mannequins, docs/modules/npc_presentation.md §3).

A skin is twelve boxes: six on the body layer (head, body, two arms, two legs) and six on the outer layer
(hat, jacket, sleeves, pants), at the vanilla 64x64 UV origins. Each box is painted in *wrap* coordinates:
the four side faces in UV-net order (right | front | left | back), one strip ``2d + 2w`` texels wide and ``h``
rows tall, which is continuous all the way round the box (front col w-1 touches left col 0, back col w-1
touches right col 0). Top and bottom faces are separate grids (top row 0 = back edge, bottom row 0 = front).

Cells hold ``(ramp, tone, piece)``; the colour is resolved only at the end so shading can run on the
finished garment layout (``shade``):

* every vertical run of one garment piece is lit on its top row when it is exposed to light (nothing above
  it, or it lies over the piece above) and shaded on its top row when it tucks under a piece painted later;
  the bottom row of a run is shaded when it hangs over a piece painted earlier (a hem, a belt edge);
* a body-layer cell directly under an outer-layer hem gets one step of contact shadow;
* cells painted with ``fixed=True`` (eyes, seams, buttons) keep their tone.

Light comes from above only: mannequins turn every way, so there is no left/right bias (ART.md armor-worn).
No outlines: parts separate by value (two ramp steps or a different ramp).

Limb helpers take faces as ``outer | front | inner | back`` with x measured from the *outer* edge on the
front/back faces and from the *front* edge on the side faces, so the same call paints mirror-symmetric
limbs on both sides.
"""
from __future__ import annotations

from PIL import Image

LIMB_RIGHT = {"rarm", "rleg", "rsleeve", "rpants"}
LIMB_LEFT = {"larm", "lleg", "lsleeve", "lpants"}
OUTER_OF = {"head": "hat", "body": "jacket", "rarm": "rsleeve", "larm": "lsleeve", "rleg": "rpants", "lleg": "lpants"}
BASE_OF = {v: k for k, v in OUTER_OF.items()}
SIDES = ("right", "front", "left", "back")


class Surf:
    def __init__(self, name, u, v, w, h, d):
        self.name, self.u, self.v, self.w, self.h, self.d = name, u, v, w, h, d
        self.W = 2 * d + 2 * w
        self.wrap = [[None] * self.W for _ in range(h)]
        self.top = [[None] * w for _ in range(d)]
        self.bot = [[None] * w for _ in range(d)]

    def off(self, face):
        d, w = self.d, self.w
        return {"right": 0, "front": d, "left": d + w, "back": 2 * d + w}[face]

    def fw(self, face):
        return self.d if face in ("right", "left") else self.w

    def face_of(self, x):
        for f in SIDES:
            if self.off(f) <= x < self.off(f) + self.fw(f):
                return f, x - self.off(f)
        raise ValueError(x)


class Skin:
    def __init__(self, ident, slim, pal):
        self.id = ident
        self.slim = slim
        self.pal = pal
        a = 3 if slim else 4
        self.aw = a
        spec = {
            "head": (0, 0, 8, 8, 8), "hat": (32, 0, 8, 8, 8),
            "body": (16, 16, 8, 12, 4), "jacket": (16, 32, 8, 12, 4),
            "rarm": (40, 16, a, 12, 4), "rsleeve": (40, 32, a, 12, 4),
            "larm": (32, 48, a, 12, 4), "lsleeve": (48, 48, a, 12, 4),
            "rleg": (0, 16, 4, 12, 4), "rpants": (0, 32, 4, 12, 4),
            "lleg": (16, 48, 4, 12, 4), "lpants": (0, 48, 4, 12, 4),
        }
        self.s = {k: Surf(k, *v) for k, v in spec.items()}
        self.pieces = {}
        self.top_lit = {"head", "hat", "body", "jacket", "rarm", "larm", "rsleeve", "lsleeve"}
        self.post = []          # functions (skin) run after shading: fabric / hair textures

    # ------------------------------------------------------------------ pieces / paint
    def z(self, piece):
        if piece not in self.pieces:
            self.pieces[piece] = len(self.pieces)
        return self.pieces[piece]

    def cell(self, ramp, tone, piece, fixed=False):
        self.z(piece)
        return (ramp, tone, piece, fixed)

    # ------------------------------------------------------------------ raw setters
    def wset(self, part, x, y, c):
        s = self.s[part]
        if 0 <= y < s.h:
            s.wrap[y][x % s.W] = c

    def fset(self, part, face, x, y, c):
        s = self.s[part]
        if face == "top":
            if 0 <= x < s.w and 0 <= y < s.d:
                s.top[y][x] = c
            return
        if face == "bottom":
            if 0 <= x < s.w and 0 <= y < s.d:
                s.bot[y][x] = c
            return
        if 0 <= x < s.fw(face) and 0 <= y < s.h:
            s.wrap[y][s.off(face) + x] = c

    def fget(self, part, face, x, y):
        s = self.s[part]
        if face == "top":
            return s.top[y][x]
        if face == "bottom":
            return s.bot[y][x]
        return s.wrap[y][s.off(face) + x]

    # ------------------------------------------------------------------ limb-relative faces
    def limb_face(self, part, face, x):
        """(uv face, local x) for limb-relative face names and x (see module doc)."""
        s = self.s[part]
        right = part in LIMB_RIGHT
        if face in ("top", "bottom"):
            # x from the outer edge
            return face, (x if right else s.w - 1 - x)
        if face == "front":
            return "front", (x if right else s.w - 1 - x)
        if face == "back":
            return "back", (s.w - 1 - x if right else x)
        if face == "outer":
            return ("right", s.d - 1 - x) if right else ("left", x)
        if face == "inner":
            return ("left", x) if right else ("right", s.d - 1 - x)
        raise ValueError(face)

    def lset(self, part, face, x, y, c):
        if part in LIMB_RIGHT or part in LIMB_LEFT:
            f, lx = self.limb_face(part, face, x)
            self.fset(part, f, lx, y, c)
        else:
            self.fset(part, face, x, y, c)

    # ------------------------------------------------------------------ fills
    def rows(self, part, y0, y1, c, faces=SIDES):
        s = self.s[part]
        for f in faces:
            for y in range(max(0, y0), min(s.h - 1, y1) + 1):
                for x in range(s.fw(f)):
                    s.wrap[y][s.off(f) + x] = c

    def rect(self, part, face, x0, x1, y0, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.lset(part, face, x, y, c)

    def cap(self, part, which, c, rows=None, cols=None):
        s = self.s[part]
        g = s.top if which == "top" else s.bot
        for y in range(s.d):
            for x in range(s.w):
                if (rows is None or y in rows) and (cols is None or x in cols):
                    g[y][x] = c

    def limbs(self, kind):
        return {"arm": ("rarm", "larm"), "leg": ("rleg", "lleg"), "sleeve": ("rsleeve", "lsleeve"),
                "pants": ("rpants", "lpants")}[kind]

    # ------------------------------------------------------------------ grids
    def grid(self, part, face, rows, keys, x0=0, y0=0, piece=None):
        """Paints a char grid on a face (face-local coords; limb-relative names allowed). '.' = keep.
        keys: char -> (ramp, tone[, piece[, fixed]]) or None (clear)."""
        for y, r in enumerate(rows):
            for x, ch in enumerate(r):
                if ch in ". ":
                    continue
                k = keys[ch]
                if k is None:
                    self.lset(part, face, x0 + x, y0 + y, None)
                    continue
                ramp, tone = k[0], k[1]
                pc = k[2] if len(k) > 2 else piece
                fixed = k[3] if len(k) > 3 else False
                self.lset(part, face, x0 + x, y0 + y, self.cell(ramp, tone, pc, fixed))

    # ------------------------------------------------------------------ shading
    def shade(self):
        for name, s in self.s.items():
            new = [row[:] for row in s.wrap]
            for x in range(s.W):
                y = 0
                while y < s.h:
                    c = s.wrap[y][x]
                    if c is None:
                        y += 1
                        continue
                    y1 = y
                    while y1 + 1 < s.h and s.wrap[y1 + 1][x] is not None and s.wrap[y1 + 1][x][2] == c[2]:
                        y1 += 1
                    n = y1 - y + 1
                    pz = self.pieces[c[2]]
                    above = s.wrap[y - 1][x] if y > 0 else None
                    below = s.wrap[y1 + 1][x] if y1 + 1 < s.h else None
                    # top edge
                    dt = 0
                    if above is None:
                        if y == 0:
                            dt = 1 if name in self.top_lit else -1
                        else:
                            dt = 1
                    elif self.pieces[above[2]] > pz:
                        dt = -1
                    else:
                        dt = 1
                    db = 0
                    if below is not None and self.pieces[below[2]] < pz:
                        db = -1
                    elif below is None and y1 == s.h - 1 and name in BASE_OF:
                        db = -1 if n >= 3 else 0
                    if n == 1:
                        dt = min(dt, 0) if db < 0 else dt
                        _adj(new, x, y, dt if dt else db)
                    elif n == 2:
                        _adj(new, x, y, dt)
                        _adj(new, x, y1, db if dt <= 0 else 0)
                    else:
                        _adj(new, x, y, dt)
                        _adj(new, x, y1, db)
                    y = y1 + 1
            s.wrap = new
        # contact shadow under outer-layer hems
        for base, outer in OUTER_OF.items():
            b, o = self.s[base], self.s[outer]
            for x in range(b.W):
                for y in range(1, b.h):
                    if o.wrap[y][x] is None and o.wrap[y - 1][x] is not None and b.wrap[y][x] is not None:
                        _adj(b.wrap, x, y, -1)
        for fn in self.post:
            fn(self)

    # ------------------------------------------------------------------ output
    def color(self, c):
        ramp, tone = c[0], c[1]
        r = self.pal.ramp(ramp)
        return (*r[max(0, min(len(r) - 1, tone))], 255)

    def image(self) -> Image.Image:
        img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        px = img.load()
        for s in self.s.values():
            for y in range(s.h):
                for x in range(s.W):
                    c = s.wrap[y][x]
                    if c is not None:
                        px[s.u + x, s.v + s.d + y] = self.color(c)
            for y in range(s.d):
                for x in range(s.w):
                    if s.top[y][x] is not None:
                        px[s.u + s.d + x, s.v + y] = self.color(s.top[y][x])
                    if s.bot[y][x] is not None:
                        px[s.u + s.d + s.w + x, s.v + y] = self.color(s.bot[y][x])
        return img

    def holes(self):
        """Body-layer cells left unpainted (would show as holes in game)."""
        out = []
        for name in OUTER_OF:
            s = self.s[name]
            for y in range(s.h):
                for x in range(s.W):
                    if s.wrap[y][x] is None:
                        out.append((name, x, y))
            for g, lab in ((s.top, "top"), (s.bot, "bottom")):
                for y in range(s.d):
                    for x in range(s.w):
                        if g[y][x] is None:
                            out.append((name, lab, x, y))
        return out


def texture(sk, pieces, fn, parts=None):
    """Adds tone offsets fn(part, x, y) (wrap coords) to every non-fixed cell of the given pieces."""
    for name, s in sk.s.items():
        if parts and name not in parts:
            continue
        for y in range(s.h):
            for x in range(s.W):
                c = s.wrap[y][x]
                if c is not None and c[2] in pieces and not c[3]:
                    _adj(s.wrap, x, y, fn(name, x, y))


def _adj(grid, x, y, dt):
    if not dt:
        return
    c = grid[y][x]
    if c is None or c[3]:
        return
    grid[y][x] = (c[0], c[1] + dt, c[2], c[3])
