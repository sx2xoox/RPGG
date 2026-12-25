#!/usr/bin/env python3
"""Round-bodied monsters: animals, worms and oozes built from turned boxes at any angle (docs/modules/mob_remake.md §9).

    python3 tools/pack/art/mob_round.py && python3 tools/pack/art/mob_finish.py

Writes the raw sculpts (resourcepack/mob_src) of the ids in mob_bodies_common.ROUND; mob_finish.py finishes them. A
body is a function pose -> parts. Parts keep their name in every frame, so all in-between frames follow; paint is a
function of the place on the body, so patterns run across the parts.
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import mob_finish as mf  # noqa: E402
from mob_bodies_common import MODELS, ROUND, TEXTURES  # noqa: E402

V3 = lambda *a: np.array(a, float)  # noqa: E731


def rot(x=0, y=0, z=0):
    return mf.axis_rot("z", z) @ mf.axis_rot("y", y) @ mf.axis_rot("x", x)


def look(d, roll=0):
    """Rotation whose z axis runs along d and whose x axis stays level."""
    z = np.array(d, float) / np.linalg.norm(d)
    x = np.cross([0, 1, 0], z)
    x = x / np.linalg.norm(x) if np.linalg.norm(x) > 1e-3 else V3(1, 0, 0)
    return np.stack([x, np.cross(z, x), z], 1) @ mf.axis_rot("z", roll)


# ---------------------------------------------------------------------------------------------------- paint
def hx(s):
    return np.array([int(s[i:i + 2], 16) for i in (0, 2, 4)], float)


def noise(p, f, seed=0):
    q = np.asarray(p) * f + 17.3 * seed + 100
    i = np.floor(q)
    w = q - i
    w = w * w * (3 - 2 * w)
    out = 0
    for c in np.ndindex(2, 2, 2):
        h = np.sin(((i + c) @ V3(127.1, 311.7, 74.7))) * 43758.5453
        out = out + (h - np.floor(h)) * np.prod(np.where(np.array(c), w, 1 - w), axis=1)
    return out


def ramp(t, cols):
    t = np.clip(t, 0, .9999) * (len(cols) - 1)
    i = t.astype(int)
    f = np.round((t - i) * 3) / 3  # stepped like a hand-picked palette
    c = np.array(cols)
    return c[i] * (1 - f)[:, None] + c[i + 1] * f[:, None]


def hide(dark, base, light, belly=None, line=3.0, spots=None, seed=0, stripes=None):
    """Skin or fur: darker back, lighter flanks, optional belly below ``line``, spots (colour, size, share) and
    stripes (colour, period, share) across the body."""
    dark, base, light = hx(dark), hx(base), hx(light)

    def f(p, n):
        v = .30 + .45 * noise(p, .42, seed) + .25 * noise(p, 1.3, seed + 1) - .22 * max(0, n[1])
        c = ramp(v, [dark, base, base, light])
        if stripes:
            col, period, share = stripes
            s = (p[:, 2] + 1.6 * (noise(p, .35, seed + 5) - .5) + .35 * np.abs(p[:, 0] - 8)) / period
            c = np.where(((s - np.floor(s)) < share)[:, None] & (p[:, 1] > line)[:, None], hx(col) * (.85 + .3 * noise(p, .9, seed + 2))[:, None], c)
        if spots:
            col, size, share = spots
            c = np.where((noise(p, 1 / size, seed + 9) > 1 - share)[:, None], hx(col) * (.88 + .24 * noise(p, 1, seed + 3))[:, None], c)
        if belly:
            edge = line + 1.6 * (noise(p, .6, seed + 4) - .5)
            c = np.where((p[:, 1] < edge)[:, None], hx(belly) * (.86 + .22 * noise(p, .8, seed + 6))[:, None], c)
        return c
    return f


def mat(*cols, f=.55, seed=0, top=.12):
    cols = [hx(c) for c in cols]
    return lambda p, n: ramp(.08 + .8 * (.65 * noise(p, f, seed) + .35 * noise(p, f * 2.7, seed + 1)) + top * n[1], cols)


# ---------------------------------------------------------------------------------------------------- sculpt
class Sculpt:
    def __init__(self):
        self.frames = {}
        self.cur = None
        self.soft, self.skin = set(), {}
        self.dens = 1.0  # texels per model unit

    def frame(self, name):
        self.cur = self.frames.setdefault(name, [])
        self.base = (np.eye(3), V3(0, 0, 0))
        return self

    def under(self, r=None, pivot=(8, 0, 8), move=(0, 0, 0)):
        """Everything added next is turned by r about the pivot and moved (nesting is up to the caller)."""
        r = np.eye(3) if r is None else r
        pivot = np.array(pivot, float)
        self.base = (r, pivot - r @ pivot + np.array(move, float))

    def at(self, p):
        return self.base[0] @ np.array(p, float) + self.base[1]

    def box(self, name, c, h, paint, r=None, glow=0, alpha=255, soft=False):
        r = np.eye(3) if r is None else r
        self.cur.append((name, self.at(c), self.base[0] @ r, np.maximum(np.array(h, float), .05), paint, glow, alpha))
        if soft:  # no chamfer: facets of one skin
            self.soft.add(name)
        if isinstance(soft, str):  # and no shadow from its neighbours in the skin of that name
            self.skin[name] = soft

    def blob(self, name, c, h, paint, r=None, glow=0, fine=True):
        """Rounded lump: crossed boxes inside an ellipsoid of half axes h."""
        h = np.array(h, float)
        sets = [(1, .60, .60), (.60, 1, .60), (.60, .60, 1)]
        sets += [(.86, .86, .50), (.86, .50, .86), (.50, .86, .86)] if fine else [(.8, .8, .8)]
        for i, k in enumerate(sets):
            self.box(f"{name}.{i}", c, h * k, paint, r, glow)

    def ring(self, name, a, b, w, h, paint, roll=0, glow=0, over=.35):
        """Slice of a round tube from a to b with half width w and half height h."""
        a, b = np.array(a, float), np.array(b, float)
        r = look(b - a, roll)
        ln = np.linalg.norm(b - a) / 2 + over
        for i, (x, y) in enumerate([(1, .56), (.56, 1), (.82, .82)]):
            self.box(f"{name}.{i}", (a + b) / 2, (w * x, h * y, ln - .06 * i), paint, r, glow)

    def tube(self, name, pts, sizes, paint, over=.35):
        for i in range(len(pts) - 1):
            w, h = sizes[i]
            self.ring(f"{name}{i}", pts[i], pts[i + 1], w, h, paint, over=over)

    def limb(self, name, pts, sizes, paint, over=.3):
        """Square-section jointed limb."""
        for i in range(len(pts) - 1):
            a, b = np.array(pts[i], float), np.array(pts[i + 1], float)
            p = paint[i] if isinstance(paint, (list, tuple)) else paint
            self.box(f"{name}{i}", (a + b) / 2, (sizes[i][0], sizes[i][1], np.linalg.norm(b - a) / 2 + over), p, look(b - a))

    def eye(self, name, c, s, iris, side, pupil="120c10", glow=9):
        """Eye of half size s looking to ``side`` (unit vector): glowing iris, slit pupil, a glint."""
        r = look(side)
        self.box(name + "i", c, (s, s, .32), lambda p, n: np.tile(hx(iris), (len(p), 1)), r, glow)
        d = np.array(side, float) / np.linalg.norm(side)
        self.box(name + "p", np.array(c) + d * .12, (s * .36, s * .82, .30), lambda p, n: np.tile(hx(pupil), (len(p), 1)), r)
        self.box(name + "g", np.array(c) + d * .2 + r @ V3(-s * .5, s * .5, 0), (s * .24, s * .24, .30),
                 lambda p, n: np.tile(hx("ffffff"), (len(p), 1)), r, 12)

    # ------------------------------------------------------------------------------------------------ output
    def write(self, ident):
        assert ident in ROUND, ident
        faces, order = {}, []
        for els in self.frames.values():
            for name, c, r, h, paint, glow, alpha in els:
                if name in faces:
                    continue
                order.append(name)
                faces[name] = {}
                for f in mf.N:
                    hu, hv = np.dot(np.abs(mf.U[f]), h), np.dot(np.abs(mf.V[f]), h)
                    w, k = max(1, round(2 * hu * self.dens)), max(1, round(2 * hv * self.dens))
                    vv, uu = np.meshgrid((np.arange(k) + .5) / k * 2 - 1, (np.arange(w) + .5) / w * 2 - 1, indexing="ij")
                    loc = mf.N[f] * h + uu.reshape(-1, 1) * hu * mf.U[f] + vv.reshape(-1, 1) * hv * mf.V[f]
                    rgb = np.clip(paint(c + loc @ r.T, r @ mf.N[f]), 0, 255)
                    if rgb.shape[1] == 3:  # a paint may bring its own alpha per texel
                        rgb = np.concatenate([rgb, np.full((len(rgb), 1), alpha)], 1)
                    px = rgb.round().astype(np.uint8).reshape(k, w, 4)
                    faces[name][f] = px
        regs = sorted(((px.shape[0], px.shape[1], n, f) for n in order for f, px in faces[n].items()), reverse=True)
        size = 64
        while True:
            at, x, y, row = {}, 0, 0, 0
            for k, w, n, f in regs:
                if x + w > size:
                    x, y, row = 0, y + row, 0
                at[n, f] = (x, y)
                x += w
                row = max(row, k)
            if y + row <= size:
                break
            size *= 2
        img = np.zeros((size, size, 4), np.uint8)
        for (n, f), (x, y) in at.items():
            px = faces[n][f]
            img[y:y + px.shape[0], x:x + px.shape[1]] = px
        out = TEXTURES / f"{ident}.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        Image.fromarray(img).save(out, optimize=True)
        first = next(iter(self.frames))
        for fr, els in self.frames.items():
            doc = {"credit": "RESONA - authored with tools/pack/art/mob_round.py", "texture_size": [size, size],
                   "textures": {"0": f"resona:item/mob_body/{ident}", "particle": f"resona:item/mob_body/{ident}"}, "elements": []}
            for name, c, r, h, paint, glow, alpha in els:
                el = {"name": name, "from": [round(float(v), 4) for v in c - h], "to": [round(float(v), 4) for v in c + h],
                      "rotation": {"origin": [round(float(v), 4) for v in c], **{a: round(v, 3) for a, v in zip("xyz", mf.euler(r))}},
                      "faces": {}}
                if name in self.soft:
                    el["soft"] = self.skin.get(name, True)
                if glow:
                    el["light_emission"] = glow
                for f, px in faces[name].items():
                    x, y = at[name, f]
                    q = 16 / size
                    el["faces"][f] = {"uv": [x * q, y * q, (x + px.shape[1]) * q, (y + px.shape[0]) * q], "texture": "#0", "tintindex": 0}
                doc["elements"].append(el)
            p = MODELS / (f"{ident}.json" if fr == first else f"{ident}_{fr}.json")
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(json.dumps(doc, separators=(",", ":")) + "\n", encoding="utf-8")
        print(f"{ident}: {len(self.frames)} frames, {max(map(len, self.frames.values()))} parts, sheet {size}")


SIDE = ((1, "l"), (-1, "r"))
flat = lambda c: (lambda p, n: np.tile(hx(c), (len(p), 1)))  # noqa: E731
sin, cos, pi = math.sin, math.cos, math.pi


# ==================================================================================================== rats
def rat(ident, coat, skin, inner, eye, wheat=False):
    s = Sculpt()
    for fr, (st, atk) in {"": (0, 0), "a": (1, 0), "b": (-1, 0), "atk": (0, 1)}.items():
        s.frame(fr)
        up = .4 * abs(st)
        s.under(rot(x=6 * atk), (8, 0, 14), (0, up + .4 * atk, -2.2 * atk))
        s.blob("rump", (8, 5.1, 12), (4.7, 4.7, 5.2), coat)
        s.blob("chest", (8, 4.5, 6), (3.8, 3.7, 4.8), coat)
        for x, k in SIDE:
            s.blob("haunch" + k, (8 + 3.9 * x, 3.4, 13), (1.5, 2.9, 3.0), coat, fine=False)
        # head: tapering to a twitching pink nose
        s.under(rot(x=6 * atk) @ rot(x=(9 if atk else 0), y=3 * st), (8, 5, 4), (0, up + .5 * atk, -2.2 * atk))
        s.blob("skull", (8, 5.6, .8), (3.1, 2.9, 3.4), coat)
        s.tube("muzzle", [(8, 5.0, -1.2), (8, 4.7, -2.7), (8, 4.5, -4.2)], [(1.9, 1.7), (1.2, 1.15)], coat)
        s.blob("nose", (8, 4.9, -4.4), (.75, .65, .6), mat(skin, "ffc0c0"), fine=False)
        s.box("jaw", (8, 3.3 - .5 * atk, -2.0), (1.0, .35, 1.6), mat(inner, skin), rot(x=-20 * atk))
        s.box("teeth", (8, 3.35, -3.6), (.45, .75, .2), mat("e8dcb8", "fff8e0"))
        for x, k in SIDE:
            s.eye("eye" + k, (8 + 2.75 * x, 6.7, -1.15), .8, eye, (x, .15, -.75), pupil="1a0f12")
            # ears: big round dishes with a rim the wind lights up
            r = rot(x=-12 - 14 * atk, y=-28 * x, z=-20 * x)
            c = V3(8 + 3.0 * x, 9.6, 1.6)
            for i, (a, b) in enumerate([(2.5, 1.5), (1.5, 2.5), (2.1, 2.1)]):
                s.box(f"ear{k}{i}", c, (a, b, .32 - .04 * i), coat, r)
            for i, (a, b) in enumerate([(1.7, 1.0), (1.0, 1.7)]):
                s.box(f"dish{k}{i}", c + r @ V3(0, 0, -.28), (a, b, .16), mat(inner, skin), r)
            for i, a in enumerate((-50, 0, 50)):
                q = rot(z=a)
                s.box(f"rim{k}{i}", c + r @ (q @ V3(0, 2.35, 0)), (.95, .22, .38), flat("9fe8ff"), r @ q, 10)
            for i in range(3):
                s.box(f"whisk{k}{i}", (8 + 2.4 * x, 4.6 + .45 * (i - 1), -2.9), (1.7, .06, .06), flat("e9dfc8"), rot(y=-22 * x, z=(i - 1) * 14 * x))
        if wheat:
            r = rot(z=-24, x=-10)
            c = V3(11.6, 11.6, 1.4)
            s.box("stalk", c, (.18, 2.8, .18), mat("b08a2c", "d8b450"), r)
            for i in range(5):
                s.box(f"grain{i}", c + r @ V3(.4 if i % 2 else -.4, 1.4 + .55 * i, 0), (.36, .55, .4), mat("c89a30", "f2d270"), r @ rot(z=-18 if i % 2 else 18))
        # paws
        s.under(move=(0, 0, -2.2 * atk))
        for x, k in SIDE:
            f = st * x * 2.0 - 1.6 * atk
            s.limb("fore" + k, [(8 + 2.6 * x, 3.0 + up, 4.4), (8 + 2.8 * x, .6, 3.2 - f)], [(.75, .75)], coat)
            s.box("paw" + k, (8 + 2.8 * x, .35, 2.4 - f), (.85, .35, 1.3), mat(skin, "ffc6c0"))
            f = -st * x * 2.0
            s.box("foot" + k, (8 + 3.9 * x, .4, 11.0 - f), (.95, .4, 2.5), mat(skin, "ffc6c0"))
        # tail: an S that whips round
        pts = []
        for i in range(10):
            t = i / 9
            pts.append((8 + (1.6 * st + 1.2) * sin(t * 5.2) * t, 4.2 + up + 7.4 * t * t - 3.4 * sin(t * pi), 16.2 + 7.0 * sin(t * 2.2) * (1 - .35 * t)))
        s.limb("tail", pts, [(.85 - .06 * i, .85 - .06 * i) for i in range(9)], mat(skin, "e8a09a", f=.9), over=.25)
    s.write(ident)


# ==================================================================================================== oozes
def ooze(ident, R, H, skin, kind, extra=1.0):
    """A heavy drop: octagonal layers on a dome curve, a skirt of drips, whatever it swallowed stuck in its side."""
    s = Sculpt()
    for fr, atk in {"": 0, "atk": 1}.items():
        s.frame(fr)
        n = 7
        lean = lambda y: V3(0, 0, -.30 * atk * y * (y / H + .35))  # noqa: E731
        rad = lambda y: R * max(0.12, 1 - (y / H) ** 2.5) ** .5 * (1 - .10 * (y / H)) * (1 + .10 * max(0, 1 - y / 2.5))  # noqa: E731
        def surf(a, y, out=0.0):  # noqa: E306 - point on the skin at heading a (0 = front)
            q = rad(y) + out
            return V3(8 + q * sin(a) * .98, y * (1 + .10 * atk), 8 - q * cos(a)) + lean(y)
        for i in range(n):
            y0, y1 = H * i / n, H * (i + 1) / n
            ym = (y0 + y1) / 2
            r = rad(ym)
            c = V3(8, ym * (1 + .10 * atk), 8) + lean(ym)
            h = (y1 - y0) / 2 * (1 + .10 * atk) + .12
            for j in range(2):  # core
                s.box(f"l{i}{j}", c, (r * .88, h, r * .60), skin, rot(y=90 * j + 22))
            m = 12
            for j in range(m):  # skin: plates that lean with the curve, each layer turned against the one below
                a = 2 * pi * j / m
                lo, up = surf(a, y0 + .02), surf(a, min(y1, H * .985))
                out = up - lo
                z = np.cross([cos(a), 0, sin(a)], out)
                z = z / np.linalg.norm(z)
                yy = out / np.linalg.norm(out)
                q = np.stack([np.cross(yy, z), yy, z], 1)
                w = pi * max(rad(y0), rad(y1)) / m * 1.03
                s.box(f"sk{i}{j}", (lo + up) / 2 - z * .5 * np.sign(np.dot(z, [sin(a), .2, -cos(a)])), (w, np.linalg.norm(out) / 2 + .12, .72), skin, q, soft=True)
        top = V3(8, H * (1 + .10 * atk), 8) + lean(H)
        for j in range(2):
            s.box(f"cap{j}", top - (0, .35, 0), (rad(H * .97) * .95, .55, rad(H * .97) * .55), skin, rot(y=90 * j))
        rng = np.random.default_rng(len(ident))
        for i in range(9):  # skirt
            a = 2 * pi * (i + .3 * rng.random()) / 9
            q = .9 + .5 * rng.random()
            s.blob(f"drip{i}", (8 + R * 1.02 * sin(a), .7 * q, 8 + R * 1.02 * cos(a)), (2.3 * q, .95 * q, 1.7 * q), skin, rot(y=math.degrees(a)), fine=False)
        if kind == "rust":
            metal = mat("4a4f58", "8b939c", "c9d2d6")
            for i, (a, y, z) in enumerate([(1.9, 5, 20), (-2.2, 7.5, -35), (2.9, 3.6, 60)]):  # swallowed cog wheels
                p, q = surf(a, y, -.3), rot(y=180 - math.degrees(a)) @ rot(z=z)
                for j in range(3):
                    s.box(f"cog{i}{j}", p, (2.3, .62, .5 - .05 * j), metal, q @ rot(z=60 * j))
                s.box(f"hub{i}", p, (.8, .8, .75), mat("a8682c", "e0a050"), q)
            for x, k in SIDE:  # eyes on soft bumps
                c = surf(.42 * x, H * .73, .1)
                s.blob("brow" + k, c + (0, .4, .4), (2.0, 2.0, 1.6), skin, fine=False)
                s.eye("eye" + k, c + (0, .4, -1.15), 1.25, "ffe9a0", (.25 * x, .05, -1), glow=8)
            y = H * .42
            c = surf(0, y, -.15)
            s.box("maw", c, (3.1, .45 + 1.9 * atk, .5), mat("2a0e0a", "4a1810"), rot(x=-14))
            for i in range(6):
                for u in (1, -1):
                    s.box(f"tooth{i}{u}", c + V3(-2.6 + 1.05 * i, u * (.35 + 1.75 * atk), -.3), (.34, .62, .28), metal, rot(z=(8 if i % 2 else -8)))
        elif kind == "ember":
            lava, hot = flat("ff7a2a"), flat("ffd27a")
            for j in range(4):
                s.box(f"rim{j}", top + (0, .2, 0), (3.6, .75, 1.5), skin, rot(y=45 * j))
            for j in range(2):
                s.box(f"lava{j}", top + (0, .55, 0), (2.5, .5, 1.15), lava, rot(y=45 + 90 * j), 13)
            s.blob("boil", top + (.5, 1.1 + .7 * atk, -.3), (1.1, .9 + .5 * atk, 1.1), hot, glow=15, fine=False)
            for i in range(8):  # fissures run down between the plates
                a, y = 2 * pi * i / 8 + .25, H * .80
                for j in range(4 + i % 2):
                    b = a + .16 * (-1) ** (i + j)
                    p, q = surf(a, y, .12), surf(b, y - H * .15, .12)
                    s.box(f"crack{i}{j}", (p + q) / 2, (.34 + .1 * (j % 2), .22, np.linalg.norm(q - p) / 2 + .1), lava if j % 2 else hot, look(q - p), 12)
                    a, y = b, y - H * .15
            for i in range(int(4 * extra)):
                a = 2.1 * i + .8
                p = surf(a, H * (.25 + .13 * (i % 4)), .2)
                q = 1.0 + .35 * (i % 3)
                s.blob(f"bub{i}", p, (q, q, q), skin, fine=False)
                s.blob(f"bubh{i}", p + V3(sin(a), .3, -cos(a)) * .55 * q, (q * .62,) * 3, lava, glow=11, fine=False)
            for x, k in SIDE:
                s.box("eye" + k, surf(.40 * x, H * .56, .12), (1.25, .5 + .2 * atk, .4), hot, rot(y=-20 * x) @ rot(z=16 * x), 15)
            c = surf(0, H * .30, -.05)
            s.box("maw", c, (2.6, .4 + 1.7 * atk, .5), lava, rot(x=-8), 13)
            for i in range(4):
                s.box(f"fang{i}", c + V3(-1.95 + 1.3 * i, .5 + 1.4 * atk, -.35), (.4, .7, .3), mat("1c1613", "3a2e28"))
        else:
            cold = kind == "clear"
            rim = flat("8ff4ff" if cold else "c49bff")
            stone = mat("5b7f96", "9cc7d6", "e6fbff") if cold else mat("4b4f5c", "868b98", "c4c8d0")
            ore = flat("5fe6ff" if cold else "a56bff")
            for i, (a, y, z) in enumerate([(1.25, 3.2, 2.3), (-1.4, 6.0, 1.9), (2.6, 5.2, 2.2), (-2.6, 2.9, 2.5), (.95, 9.2, 1.3)]):
                p, q = surf(a, y * H / 15, -.35), rot(y=37 * i, x=24 * i, z=15)
                s.blob(f"rock{i}", p, (z, z * .85, z), stone, q, fine=False)
                s.box(f"ore{i}", p + V3(sin(a), .25, -cos(a)) * z * .78, (z * .36, z * .5, z * .36), ore, q, 10)
            for i in range(10):  # the gullet: a glowing ring around a hole
                a = 2 * pi * i / 10
                w, h = 2.6 + .7 * atk, 1.5 + 2.0 * atk
                p = surf(0, H * .40, .1) + V3(w * cos(a), h * sin(a), .25 * h * sin(a))
                s.box(f"lip{i}", p, (.62, .5, .5), rim, rot(z=math.degrees(a)), 9)
            s.box("maw", surf(0, H * .40, -.1), (2.5 + .7 * atk, 1.35 + 2.0 * atk, .35), mat("050309", "150a20"), rot(x=-14))
            for x, k in SIDE:
                s.eye("eye" + k, surf(.40 * x, H * .67, .15), 1.0, "e4d2ff" if not cold else "f4ffff", (.35 * x, .15, -1), pupil="2a1050" if not cold else "0d4a66", glow=12)
    s.write(ident)


# ==================================================================================================== toads
def toad(ident, skin, belly, wart, lid, extra=None):
    s = Sculpt()
    # crouch, stretch, gape
    for fr, (cr, leap, atk) in {"": (0, 0, 0), "a": (1, 0, 0), "b": (0, 1, 0), "atk": (0, 0, 1)}.items():
        s.frame(fr)
        tilt = rot(x=-3 * cr + 9 * leap + 3 * atk)
        mv = (0, -1.0 * cr + 1.6 * leap + .5 * atk, -1.2 * leap - 1.0 * atk)
        s.under(tilt, (8, 3, 12), mv)
        s.blob("body", (8, 5.4, 9.5), (8.0, 5.1, 8.2), skin)
        s.blob("belly", (8, 3.5, 7.5), (6.8, 3.2, 7.6), belly)
        s.blob("hump", (8, 8.1, 9.8), (5.2, 3.0, 5.4), skin)
        # head: broad wedge over a loose throat
        s.under(tilt @ rot(x=17 * atk), (8, 5, 6), mv)
        s.blob("head", (8, 7.4, .2), (7.0, 2.9, 5.0), skin)
        s.blob("snout", (8, 6.9, -2.6), (5.2, 2.0, 2.5), skin)
        s.box("lipu", (8, 5.65, -1.0), (6.1, .32, 3.7), mat("e6d9a8" if belly else "ffffff", "b9a870"))
        for x, k in SIDE:
            s.blob("ball" + k, (8 + 4.6 * x, 10.0, .4), (2.2, 2.2, 2.2), lid)
            s.eye("eye" + k, V3(8 + 4.6 * x, 10.0, .4) + V3(.55 * x, .1, -1) * 1.72, 1.35, "ffd24a", (.55 * x, .1, -1), glow=9)
            s.box("nos" + k, (8 + 1.2 * x, 8.4, -4.5), (.35, .2, .3), flat("1c1a14"))
            s.blob("gland" + k, (8 + 6.2 * x, 7.6, 4.6), (1.7, 1.5, 2.7), wart, rot(y=12 * x), fine=False)
        s.under(tilt @ rot(x=-13 * atk), (8, 4.5, 5), mv)
        s.blob("jaw", (8, 4.4, -.2), (6.5, 1.5, 4.7), belly)
        s.blob("sac", (8, 3.1, .4), (4.6, 2.1 + .5 * cr, 3.9), belly)
        s.box("gum", (8, 5.35, -.6), (5.4, .3, 3.6), mat("8e2438", "c84a5a"))
        L = 7.5 * atk
        s.box("tongue", (8, 5.5, -1.0 - L * .5), (1.5, .4, 2.6), mat("c43a52", "f07a88"))
        s.blob("tip", (8, 5.7, -3.0 - L), (1.9, .8, 1.3), mat("d84a62", "ff96a0"), fine=False)
        # blisters across the back
        s.under(tilt, (8, 3, 12), mv)
        rng = np.random.default_rng(5)
        for i in range(13):
            a, t = 2 * pi * i / 13 * 2.4, .25 + .75 * ((i * 7) % 13) / 13
            p = V3(8 + 5.6 * t * cos(a), 0, 9.8 + 5.4 * t * sin(a))
            p[1] = 8.0 + 3.0 * math.sqrt(max(0, 1 - (.86 * t) ** 2)) - .2
            q = 1.0 + .75 * rng.random() - .3 * t
            s.blob(f"wart{i}", p, (q, q, q), wart, fine=False)
        # legs
        s.under()
        for x, k in SIDE:
            y = mv[1]
            hip, knee = V3(8 + 6.0 * x, 4.6 + y, 13.6), V3(8 + 9.8 * x, 5.4 + y - 1.2 * leap, 10.0 + 4.0 * leap)
            heel, toe = V3(8 + 8.6 * x, 1.3, 15.0 + 4.4 * leap), V3(8 + 10.2 * x, .5, 9.8 + 5.5 * leap)
            s.ring("thigh" + k, hip, knee, 2.5, 2.8, skin)
            s.ring("shin" + k, knee, heel, 1.7, 1.7, skin)
            s.limb("ank" + k, [heel, toe], [(1.25, .7)], skin)
            for i in range(3):
                e = toe + V3((i - 1) * 1.5 + .5 * x, -.1, -2.3)
                s.limb(f"toe{k}{i}", [toe, e], [(.5, .36)], skin)
                s.blob(f"pad{k}{i}", e, (.75, .42, .75), lid, fine=False)
            sh, el, ha = V3(8 + 5.6 * x, 4.2 + y, 3.0 - leap), V3(8 + 8.6 * x, 3.4 + y * .6, 2.6 - 1.5 * leap), V3(8 + 6.9 * x, .8, .2 - 3.4 * leap)
            s.ring("arm" + k, sh, el, 1.6, 1.6, skin)
            s.ring("fore" + k, el, ha, 1.25, 1.25, skin)
            for i in range(3):
                e = ha + V3((i - 1) * 1.35, -.35, -2.0)
                s.limb(f"fin{k}{i}", [ha, e], [(.45, .36)], skin)
                s.blob(f"tip{k}{i}", e, (.65, .42, .65), lid, fine=False)
        s.under(tilt, (8, 3, 12), mv)
        if extra == "eggs":
            egg = mat("a8c23c", "dcea7c", "faffc0", top=.3)
            for i, (x, y, z, q) in enumerate([(8, 13.2, 12, 2.3), (4.8, 12.0, 11, 2.0), (11.2, 12.0, 11.4, 2.1), (6.3, 12.4, 14.8, 2.0),
                                              (10.0, 12.2, 15.0, 1.9), (8, 14.8, 13.6, 1.7), (3.6, 10.6, 14, 1.7), (12.6, 10.6, 14.2, 1.7)]):
                s.blob(f"egg{i}", (x, y, z), (q, q, q), egg)
                s.box(f"yolk{i}", (x, y + .15, z - q * .72), (q * .4, q * .4, q * .36), flat("23331a"))
        if extra == "king":
            leaf = lambda p, n: ramp(.35 + .5 * noise(p, .5, 3) - .35 * (np.abs(((np.arctan2(p[:, 2] - 1, p[:, 0] - 8) * 8 / (2 * pi)) % 1) - .5) < .07), [hx("2f7a26"), hx("5fbf3a"), hx("9be860")])  # noqa: E731
            s.under(tilt @ rot(x=17 * atk), (8, 5, 6), mv)
            for j in range(4):
                s.box(f"pad{j}", (8, 12.6 - .04 * j, 1.0), (7.2, .4, 2.95), leaf, rot(y=22.5 + 45 * j) @ rot(x=0))
                s.box(f"padrim{j}", V3(8, 12.95, 1) + rot(y=45 * j) @ V3(0, 0, 6.6), (2.6, .5, .35), mat("a4ec68", "d2ff9a"), rot(y=45 * j))
                s.box(f"padrin{j}", V3(8, 12.95, 1) - rot(y=45 * j) @ V3(0, 0, 6.6), (2.6, .5, .35), mat("a4ec68", "d2ff9a"), rot(y=45 * j))
            for j in range(8):
                r = rot(y=45 * j) @ rot(x=38 if j % 2 else 62)
                s.box(f"petal{j}", V3(8, 13.6, 1) + r @ V3(0, 1.5, 0), (.9, 1.5, .3), mat("d86a96", "ffb6cc", "fff0f4"), r)
            s.blob("heart", (8, 14.3, 1), (.9, 1.0, .9), mat("f0b030", "ffe47a"), glow=6, fine=False)
            s.under(tilt @ rot(x=-13 * atk), (8, 4.5, 5), mv)
            for i in range(9):
                ln = 1.9 + 1.3 * sin(pi * (i + .5) / 9)
                s.box(f"beard{i}", (3.4 + 1.15 * i, 4.4 - ln, -3.6 + .16 * (i - 4) ** 2 * .6), (.62, ln, .5), mat("37591f", "76a83e", "b2d868"), rot(x=8, z=(i - 4) * 2.5))
    s.write(ident)


# ==================================================================================================== worms
def burrower():
    s = Sculpt()
    ring = hide("a87a3a", "d8b070", "f2dca4", "f4e6c0", 3.2, seed=2)
    plate = mat("7a4c22", "a8702e", "d29a4a", "ecc67c", f=.4)
    gum = mat("7a2418", "b8442c", "d86a48")
    glass = mat("7fd2e6", "c6f4ff", "ffffff", top=.4)
    for fr, (ph, atk) in {"": (None, 0), "a": (0, 0), "b": (pi, 0), "atk": (None, 1)}.items():
        s.frame(fr)
        n = 9
        pts, rad = [], []
        for i in range(n + 1):
            t = i / n
            r = 5.2 * (1 - .78 * max(0, (t - .35) / .65) ** 1.5) * (1 if t > .1 else .92)
            wave = (1.5 * (1 + sin(ph + t * 2 * pi * 1.5)) if ph is not None else .5 * (1 + sin(t * 9))) * (1 - .3 * t)
            lift = atk * 9.0 * max(0, 1 - t / .5) ** 1.6
            pts.append(V3(8 + (.9 * sin(t * 6 + (ph or 0))), r * .96 + wave + lift, -8.5 + 36 * t - 1.5 * atk * (1 - t)))
            rad.append(r)
        for i in range(n):
            a, b = pts[i], pts[i + 1]
            r = (rad[i] + rad[i + 1]) / 2
            s.ring(f"seg{i}", a, b, r, r * .94, ring, over=-.1)
            s.ring(f"fold{i}", a - (b - a) * .06, a + (b - a) * .1, r * .9, r * .85, gum, over=.1)
            q = look(b - a)
            m = (a + b) / 2
            # overlapping chitin on the back, a spike row on every second plate
            s.box(f"plate{i}", m + q @ V3(0, r * .90, .5), (r * .66, .5, 2.35), plate, q @ rot(x=-9))
            for x, k in SIDE:
                s.box(f"wing{k}{i}", m + q @ V3(x * r * .78, r * .56, .5), (.45, r * .40, 2.2), plate, q @ rot(x=-5, z=-38 * x))
                s.box(f"bris{k}{i}", m + q @ V3(x * r * .98, -r * .45, 0), (.9, .22, .3), plate, q @ rot(z=-30 * x))
            if i % 2 == 0 and i < 8:
                s.box(f"spike{i}", m + q @ V3(0, r * .92 + 1.0, .9), (.42, 1.2, .55), glass, q @ rot(x=32))
        # head: four petals round a throat of glass teeth
        a, b = pts[1], pts[0]
        q = look(b - a)
        s.ring("throat", b, b + q @ V3(0, 0, .6), 4.0, 4.0, mat("2a0c0a", "5a1a14"), over=.2)
        for j in range(8):
            u = rot(z=45 * j)
            w = q @ u @ rot(x=(-52 if atk else -12))
            root = b + q @ u @ V3(0, 4.0, .2)
            if j % 2 == 0:
                s.box(f"petal{j}", root + w @ V3(0, .5, 2.0), (2.1, .6, 2.6), plate, w)
                s.box(f"gum{j}", root + w @ V3(0, -.15, 1.9), (1.7, .3, 2.3), gum, w)
                s.box(f"fang{j}", root + w @ V3(0, -.5, 4.3), (.5, .55, 1.3), glass, w @ rot(x=16))
            else:
                w = q @ u @ rot(x=(-30 if atk else 6))
                s.box(f"tooth{j}", b + q @ u @ V3(0, 3.1, .9), (.55, .5, 1.4), glass, w)
        for j in range(6):
            u = rot(z=60 * j + 30)
            s.box(f"inner{j}", b + q @ u @ V3(0, 2.1, .7), (.35, .7, .4), glass, q @ u)
    s.write("sand_burrower")


def leech():
    s = Sculpt()
    skin = hide("1e2c17", "3c5226", "6b8038", "a8562a", 1.7, seed=4, spots=("d8892e", 2.3, .16))
    lip = mat("8a2a30", "c85058", "f0989a")
    for fr, (ph, atk) in {"": (None, 0), "a": (0, 0), "b": (pi, 0), "atk": (None, 1)}.items():
        s.frame(fr)
        n = 10
        pts, rad = [], []
        for i in range(n + 1):
            t = i / n
            r = 1.7 + 2.9 * sin(pi * min(1, .12 + t * .86)) ** .8 * (1 - .15 * t)
            hump = 3.2 * sin(pi * t) ** 2 * (1 if ph == 0 else 0)
            z = -6.5 + 31 * t
            if ph == 0:
                z = 8 + (z - 8) * .84
            if ph == pi:
                z = 8 + (z - 8) * 1.06
            pts.append(V3(8 + .8 * sin(t * 7), r * .74 + hump + atk * 8.5 * max(0, 1 - t / .45) ** 1.7, z))
            rad.append(r)
        for i in range(n):
            r = (rad[i] + rad[i + 1]) / 2
            s.ring(f"seg{i}", pts[i], pts[i + 1], r * 1.12, r * .74, skin, over=.12)
            q = look(pts[i + 1] - pts[i])
            m = (pts[i] + pts[i + 1]) / 2
            s.ring(f"band{i}", pts[i] - .28 * q[:, 2], pts[i] + .28 * q[:, 2], r * 1.16, r * .79, mat("172110", "2c3d1c"), over=0)
            if i % 2:
                s.box(f"gloss{i}", m + q @ V3(-.42 * r, .70 * r, 0), (.34 * r, .12, .8), mat("a8c070", "e2f0a8"), q @ rot(z=16))
        q = look(pts[0] - pts[1])
        c = pts[0]
        k0 = 1.25 if atk else 1.0
        s.ring("neck", pts[0] - .4 * q[:, 2], c + q @ V3(0, 0, .8), 2.6, 2.4, skin)
        for j in range(12):
            u = rot(z=30 * j)
            s.box(f"lip{j}", c + q @ u @ V3(0, 2.7 * k0, 1.2), (.85 * k0, .6, .75), lip, q @ u @ rot(x=-14))
            if j % 2 == 0:
                s.box(f"tooth{j}", c + q @ u @ V3(0, 1.85 * k0, 1.35), (.3, .62, .28), mat("e8dcb8", "fffbe6"), q @ u @ rot(x=-20))
        for j in range(2):
            s.box(f"maw{j}", c + q @ V3(0, 0, .95), (2.3 * k0, 1.0 * k0, .3), mat("22060c", "4c1018"), q @ rot(z=90 * j + 45))
        for x, k in SIDE:
            s.eye("eye" + k, pts[1] + V3(1.5 * x, rad[1] * .82, -.4), .42, "ffb040", (.5 * x, .8, -.6))
        s.blob("tailp", pts[-1] + (0, -.4, .5), (2.0, .7, 1.7), lip, fine=False)
    s.write("remake/bog_leech")


# ==================================================================================================== boar
def boar(ident, hide_, stone, bone, gem, gem2, eye):
    s = Sculpt()
    dark = mat("1f2228", "343a44")
    for fr, (st, atk) in {"": (0, 0), "a": (1, 0), "b": (-1, 0), "atk": (0, 1)}.items():
        s.frame(fr)
        up = .5 * abs(st)
        body = rot(x=9 * atk)
        mv = (0, up, -2.0 * atk)
        s.under(body, (8, 6, 16), mv)
        s.blob("rump", (8, 9.0, 17.5), (4.6, 5.0, 5.8), hide_)
        s.blob("barrel", (8, 9.2, 11), (5.0, 5.4, 6.4), hide_)
        s.blob("hump", (8, 11.6, 5.4), (5.2, 5.8, 5.6), hide_)
        # slabs of cave rock grown over the shoulders, crystals between
        for i, (x, y, z, w, l, a) in enumerate([(8, 17.0, 4.4, 2.9, 2.6, 6), (5.2, 15.6, 6.4, 2.0, 2.6, -28), (10.8, 15.6, 6.2, 2.0, 2.7, 28),
                                                (8, 15.2, 10.4, 2.5, 2.3, -10), (8, 14.0, 15.0, 2.1, 2.2, -8), (3.7, 12.6, 4.4, .8, 3.0, -62), (12.3, 12.6, 4.4, .8, 3.0, 62)]):
            s.box(f"slab{i}", (x, y, z), (w, .8, l), stone, rot(x=-10, z=-a, y=9 * i - 20))
        for i, (x, y, z, h, rx, rz) in enumerate([(7.6, 19.4, 6.2, 3.6, 24, 6), (10, 17.8, 7.2, 2.7, 30, -26), (5.8, 17.6, 8, 2.5, 34, 28),
                                                  (8.6, 17.4, 11.6, 2.6, 36, -8), (7.3, 15.8, 16, 2.0, 40, 12), (9.2, 15.4, 14.2, 1.5, 30, -22)]):
            r = rot(x=rx, z=rz)
            s.box(f"gem{i}", (x, y, z), (h * .32, h, h * .32), gem, r, 7)
            s.box(f"gemt{i}", V3(x, y, z) + r @ V3(0, h * .98, 0), (h * .2, h * .24, h * .2), gem2, r @ rot(y=45), 12)
        for i in range(6):
            s.box(f"mane{i}", (8, 14.4 - .9 * i, .2 + .2 * i - i * .15), (3.4 - .15 * i, .9, 1.1), dark, rot(x=-38 + 6 * i))
        tp = [V3(8, 10.8, 22.8), V3(8.3 + st * .5, 10.2, 24.6), V3(8.6 + st, 8.2, 25.6), V3(8.6 + 1.6 * st, 6.4, 25.4)]
        s.limb("tail", tp, [(.55, .55), (.45, .45), (.7, .7)], hide_)
        # head: low wedge behind a mask of bare skull
        s.under(body @ rot(x=(20 if atk else 0), y=2.5 * st), (8, 9.5, 2.5), mv)
        s.blob("head", (8, 8.6, -1.6), (3.9, 4.1, 5.0), hide_)
        s.tube("snout", [(8, 7.4, -4.8), (8, 6.8, -7.4), (8, 6.4, -9.8)], [(2.7, 2.5), (2.2, 2.0)], hide_)
        s.box("disc", (8, 6.5, -10.1), (1.9, 1.7, .5), mat("6a4a50", "a87a7c"))
        s.box("mask", (8, 10.6, -4.6), (2.5, .55, 3.2), bone, rot(x=24))
        s.box("ridge", (8, 8.9, -8.0), (1.45, .5, 2.2), bone, rot(x=16))
        s.box("jaw", (8, 4.7, -6.3), (1.8, .8, 3.4), hide_, rot(x=8 + 14 * atk))
        for x, k in SIDE:
            s.box("nos" + k, (8 + .8 * x, 6.6, -10.6), (.42, .55, .16), flat("1a0d10"))
            s.box("brow" + k, (8 + 2.5 * x, 10.9, -4.1), (1.1, .6, 1.7), bone, rot(x=18, z=-24 * x, y=-14 * x))
            s.eye("eye" + k, (8 + 3.0 * x, 9.5, -4.9), .75, eye, (.8 * x, .1, -.7), glow=11)
            t = [V3(8 + 2.0 * x, 5.4, -7.6), V3(8 + 3.8 * x, 5.0, -9.0), V3(8 + 4.7 * x, 6.6, -10.4), V3(8 + 4.5 * x, 9.0, -11.0)]
            s.limb("tusk" + k, t, [(.85, .85), (.7, .7), (.45, .45)], bone)
            s.box("ear" + k, (8 + 3.7 * x, 12.4, .4), (1.0, 1.7, .4), hide_, rot(x=-24, z=-38 * x, y=-20 * x))
        # legs
        s.under(move=(0, 0, 0))
        for z0, tag, ph in ((4.6, "f", 1), (18.0, "h", -1)):
            for x, k in SIDE:
                f = st * x * ph * 2.8
                off = -3.0 * atk if tag == "f" else 1.6 * atk
                y0 = 7.6 + up - (1.0 * atk if tag == "f" else -1.4 * atk)
                hip = V3(8 + 3.4 * x, y0, z0 + (-1.6 * atk))
                knee = V3(8 + 3.7 * x, 4.0 + .5 * max(0, f) * .4, z0 - f * .55 + (.9 if tag == "h" else -.7) + off * .6)
                foot = V3(8 + 3.6 * x, 1.2, z0 - f + off)
                s.ring("thigh" + tag + k, hip, knee, 1.95, 2.3, hide_)
                s.limb("shin" + tag + k, [knee, foot], [(1.2, 1.25)], hide_)
                s.box("knee" + tag + k, knee + (0, .3, -1.0), (1.35, 1.1, .5), stone, rot(x=10))
                s.box("hoof" + tag + k, foot + (0, -.35, -.35), (1.4, .85, 1.6), dark)
    s.write(ident)


# ==================================================================================================== beetle
def beetle():
    s = Sculpt()
    shell = mat("8a4a1e", "c47a32", "eaa850", "ffd890", f=.5, top=.25)
    patina = mat("1f4f58", "2f7a80", "62aaa2")
    iron = mat("3c424c", "707884", "aab4bc")
    for fr, (st, atk) in {"": (0, 0), "a": (1, 0), "b": (-1, 0), "atk": (0, 1)}.items():
        s.frame(fr)
        s.under(rot(x=6 * atk), (8, 2, 13), (0, .15 * abs(st), -.9 * atk))
        s.blob("under", (8, 3.4, 8.6), (4.9, 1.9, 6.0), iron)
        for x, k in SIDE:  # split wing cases with a seam and a patina hem
            r = rot(y=(10 * x if atk else 0), z=(9 * x if atk else 2 * x))
            c = V3(8 + 2.35 * x, 5.3 + .6 * atk, 9.4)
            s.blob("case" + k, c, (2.5, 3.0, 5.5), shell, r)
            s.box("hem" + k, c + r @ V3(1.7 * x, -1.7, 0), (.75, .5, 4.6), patina, r)
            for i in range(3):
                s.box(f"rib{k}{i}", c + r @ V3(1.15 * x, 1.95 - .1 * i, -2.6 + 2.6 * i), (1.2, .3, .3), patina, r @ rot(z=-34 * x))
                s.box(f"rivet{k}{i}", c + r @ V3(2.1 * x, .3, -2.6 + 2.6 * i), (.42, .42, .42), mat("ffe2a0", "fff4d0"), r @ rot(x=45))
        s.box("seam", (8, 8.0, 9.4), (.28, .35, 4.6), iron)
        s.blob("neckp", (8, 4.9, 3.4), (3.7, 2.4, 2.1), patina)
        s.blob("head", (8, 4.0, .9), (2.6, 1.9, 2.2), iron)
        s.box("crest", (8, 5.9, .9), (.8, .35, 1.6), shell, rot(x=-10))
        for x, k in SIDE:
            s.blob("sock" + k, (8 + 2.1 * x, 4.6, -.2), (1.0, 1.0, 1.0), shell, fine=False)
            s.box("eye" + k, (8 + 2.3 * x, 4.7, -.9), (.62, .62, .4), flat("ffdc6a"), rot(y=-30 * x), 13)
            o = 24 if atk else 4
            a = V3(8 + 1.1 * x, 3.0, -1.0)
            r1 = rot(y=-(20 + o) * x)
            m = a + r1 @ V3(0, 0, -1.9)
            r2 = rot(y=(26 - o) * x)
            s.box("man" + k, a + r1 @ V3(0, 0, -1.0), (.5, .42, 1.2), iron, r1)
            s.box("tip" + k, m + r2 @ V3(0, 0, -.8), (.36, .32, 1.1), mat("aab4bc", "e8f0f2"), r2)
            an = [V3(8 + .9 * x, 5.6, .2), V3(8 + 2.3 * x, 7.6, -1.2), V3(8 + 3.7 * x, 7.7 + .3 * st, -2.9)]
            s.limb("ant" + k, an, [(.2, .2), (.17, .17)], iron, over=.1)
            s.blob("bulb" + k, an[-1], (.5, .5, .5), flat("ffcf5a"), glow=11, fine=False)
        s.under()
        for i, z in enumerate((4.6, 8.4, 12.2)):
            for x, k in SIDE:
                f = st * x * (1 if i % 2 else -1) * 1.3
                a = V3(8 + 3.9 * x, 2.9, z)
                b = V3(8 + 6.2 * x, 4.1 + .3 * abs(f), z - f * .6 + (i - 1) * .8)
                c = V3(8 + 7.1 * x, .2, z - f + (i - 1) * 1.7)
                s.limb(f"leg{i}{k}", [a, b, c], [(.5, .5), (.36, .36)], iron)
                s.box(f"kne{i}{k}", b, (.7, .7, .7), shell, rot(x=45, z=20 * x))
    s.write("clockwork_beetle_body")


# ==================================================================================================== whale
def whale():
    s = Sculpt()
    skin = hide("5a2f1c", "8a4a28", "b46c3c", "ecd9ae", -5.5, seed=7, spots=("6b3a22", 5, .2))
    sand = mat("b08c52", "d2b074", "e8cf98", "f8e8c0", f=.28, top=.3)
    glass = mat("5fbcd6", "a4e6f6", "e6fcff", top=.5)
    bone = mat("cdb98a", "efe2bc", "fffbe8")
    barn = mat("8f8a78", "c6bfa4", "ece6cc")
    G = -16  # ground
    for fr, (st, atk, cast, p3) in {"": (0, 0, 0, 0), "a": (1, 0, 0, 0), "b": (-1, 0, 0, 0), "atk": (0, 1, 0, 0), "cast": (0, 0, 1, 0),
                                    "p3": (0, 0, 0, 1), "p3_a": (1, 0, 0, 1), "p3_b": (-1, 0, 0, 1), "p3_atk": (0, 1, 0, 1)}.items():
        s.frame(fr)
        roll = rot(z=3 * st)
        pitch = 13 * atk + 8 * cast + 1.5 * abs(st)
        # back half: tapering to a raised fluke
        s.under(roll, (8, G, 8))
        spine = [V3(8, -4, 12), V3(8, -4.6, 19), V3(8 + .8 * st, -6.4, 26), V3(8 + 2 * st, -6.8, 33), V3(8 + 3.4 * st, -2.6, 38.5), V3(8 + 4.4 * st, 4.0 + 2 * cast, 41.5)]
        for i, (w, h) in enumerate([(14.6, 13.0), (12.4, 11.0), (9.2, 8.2), (6.2, 5.6), (3.8, 3.4)]):
            s.ring(f"back{i}", spine[i], spine[i + 1], w, h, skin, over=1.0)
        f = spine[-1]
        s.blob("stock", f, (3.0, 2.6, 2.6), skin, fine=False)
        for x, k in SIDE:
            for i, (d, up, w, l) in enumerate([(3.6, 1.2, 3.4, 3.4), (8.6, 3.4, 3.4, 2.8), (13.0, 6.4, 2.6, 2.0)]):
                s.box(f"fluke{k}{i}", f + V3(d * x, up + 1.5, 1.2 + .5 * i), (w, .95 - .12 * i, l), skin, rot(x=-24, z=(18 + 7 * i) * x, y=-(8 + 6 * i) * x))
        # front half: the head rears over the open mouth
        head = roll @ rot(x=pitch)
        pv = (8, -6, 12)
        s.under(head, pv, (0, .6 * abs(st), 0))
        s.ring("chest", (8, -3.4, 13), (8, -2.8, 4), 15.4, 13.8, skin, over=1.0)
        s.ring("brow", (8, -1.2, 4), (8, -1.0, -7), 14.0, 10.6, skin, over=1.0)
        s.ring("nose", (8, -1.2, -7), (8, -1.8, -15), 11.4, 8.0, skin, over=.6)
        s.blob("rost", (8, -2.2, -16), (8.6, 5.6, 4.2), skin)
        s.box("keel", (8, 7.6, -5), (2.0, 1.3, 10.5), mat("6b3a22", "9c5a34"), rot(x=6))
        s.blob("blow", (8, 9.6, 2.4), (2.6, 1.2, 2.2), mat("3a1e14", "5a3020"), fine=False)
        for i in range(11):  # curtain of glass baleen round the upper jaw
            a = (i - 5) / 5
            for side, (px, pz) in enumerate([(a * 9.2, -17.4 + 2.2 * a * a)]):
                s.box(f"bal{i}", (8 + px, -7.6, pz), (.72, 3.4 + .5 * cos(a * 3), .5), glass, rot(y=-22 * a, x=-6), 5 if i % 3 == 0 else 0)
        for x, k in SIDE:
            for i in range(8):
                s.box(f"bs{k}{i}", (8 + (10.4 + .32 * i) * x, -8.2, -14.4 + 2.5 * i), (.5, 3.3, .85), glass, rot(z=6 * x), 5 if i % 3 == 1 else 0)
            # eye under a heavy brow, scars and barnacles behind it
            e = V3(8 + 13.3 * x, -2.4, -2.6)
            s.blob("lid" + k, e + (0.1 * x, 0, .4), (1.8, 2.7, 3.2), mat("6b3a22", "9c5a34"))
            s.box("iris" + k, e + (1.35 * x, -.1, -.1), (.7, 1.5, 1.8), flat("ffc648" if not p3 else "ff7a4a"), None, 14)
            s.box("pup" + k, e + (1.62 * x, -.1, -.1), (.6, 1.25, .55), flat("1c0e08"))
            s.box("browl" + k, e + (1.1 * x, 2.1, 0), (1.3, .7, 3.4), skin, rot(x=8, z=-16 * x))
            rng = np.random.default_rng(3 + x)
            for i in range(9):
                y, z = -6 + 13 * rng.random(), 1 + 15 * rng.random()
                w = 14.6 * math.sqrt(max(.1, 1 - ((y + 3.2) / 14.2) ** 2))
                q = .8 + .7 * rng.random()
                s.blob(f"barn{k}{i}", (8 + (w - .1) * x, y, z), (q, q, q), barn, rot(z=20), fine=False)
            for i in range(3):
                s.box(f"scar{k}{i}", (8 + 12.6 * x, 1.6 - .2 * i, 3.4 + 2.0 * i), (1.9, .25, .35), mat("d69a6a", "f0c090"), rot(z=-48 * x, y=12 * i))
        # spine of prisms, broken and burning in the last phase
        for i, (z, h, w, lean) in enumerate([(-6, 3.4, 1.1, -8), (-1, 5.4, 1.5, 6), (3.6, 7.4, 1.8, -4), (8.4, 9.0, 2.1, 8), (12.8, 7.0, 1.7, -10), (5.9, 4.6, 1.2, 26), (10.6, 5.0, 1.3, -28)]):
            cut = (.45 if i % 2 else .75) if p3 else 1
            r = rot(x=16, z=lean)
            b = V3(8 + (.0 if abs(lean) < 20 else -.11 * lean), 8.4 if z > -3 else 7.4, z)
            s.box(f"prism{i}", b + r @ V3(0, h * cut, 0), (w, h * cut, w), glass, r @ rot(y=20 * i), 9 if not p3 else 13)
            s.box(f"ptip{i}", b + r @ V3(0, 2 * h * cut, 0), (w * .62, w * .7, w * .62), flat("f4feff" if not p3 else "ffb070"), r @ rot(y=20 * i + 45), 14)
            s.blob(f"foot{i}", b, (w * 1.9, 1.2, w * 1.9), bone, r, fine=False)
        # lower jaw: a pleated scoop
        s.under(roll @ rot(x=-9 * atk - 5 * cast + 1), (8, -9, 10), (0, 0, 0))
        s.blob("jaw", (8, -11.2, -3), (12.6, 3.7, 14.6), mat("cbb284", "e6d3a4", "f8ecc8", f=.3))
        for i in range(7):
            s.box(f"pleat{i}", (8 + (i - 3) * 3.3, -13.4 + .16 * (i - 3) ** 2, -4), (.45, 1.4, 11.5 - .5 * abs(i - 3)), mat("a07c4c", "c09c68"), rot(z=(i - 3) * 6))
        s.box("gullet", (8, -8.0, -4.4), (9.6, .5, 10.4), mat("5a1c18", "8c342a"))
        for x, k in SIDE:
            s.box("lip" + k, (8 + 10.6 * x, -8.2, -3.6), (1.0, 1.0, 11.6), skin, rot(y=4 * x))
        s.box("lipf", (8, -8.2, -16.0), (8.0, 1.0, 1.1), skin)
        # flippers row through the sand
        s.under(roll, (8, G, 8))
        for x, k in SIDE:
            r = rot(z=-16 * x + 10 * st, y=(-24 - 18 * st * x + 22 * atk + 16 * cast) * x)
            o = V3(8 + 14 * x, -10.4, 6.5)
            s.box("fl0" + k, o + r @ V3(3.2 * x, 0, 0), (4.4, 1.6, 4.4), skin, r)
            s.box("fl1" + k, o + r @ V3(9.0 * x, -.2, 1.0), (4.2, 1.2, 3.4), skin, r @ rot(y=-12 * x))
            s.box("fl2" + k, o + r @ V3(14.2 * x, -.4, 2.6), (3.0, .85, 2.2), skin, r @ rot(y=-26 * x))
            for i in range(4):
                s.box(f"knuck{k}{i}", o + r @ V3((2 + 3.6 * i) * x, .9 - .2 * i, -3.6 + .9 * i), (.9, .9, .8), barn, r)
        # the dune it ploughs
        s.under()
        rng = np.random.default_rng(11)
        for i in range(16):
            a = 2 * pi * i / 16
            rx, rz = 17.5, 21
            q = .8 + .5 * rng.random()
            front = max(0, cos(a))
            s.blob(f"dune{i}", (8 + rx * sin(a), G + .5 + 1.0 * front, 11 - rz * cos(a)), (6.0 * q, (2.4 + 1.6 * front) * q, 4.8 * q), sand, rot(y=-math.degrees(a), x=0), fine=False)
        for i in range(3):
            s.box(f"bed{i}", (8, G + 1.2 + .1 * i, 11), (17.5 - 3.4 * i, 1.4, 13 + 4 * i), sand)
        for i in range(7):
            a = -1.1 + 2.2 * i / 6
            s.box(f"spray{i}", (8 + 19 * sin(a), G + 4.6 + 1.2 * ((i * 3) % 4), 10 - 23.5 * cos(a)), (.9, .9, .9), sand, rot(x=30 * i, y=45, z=20))
    s.write("dune_whale_rm")


def main():
    rat("echo_rat", hide("7a4a28", "b57a44", "dba768", "f3e4c2", 3.2, seed=1), "d9827c", "a84a52", "6a3a1c")
    rat("echo_rat_white", hide("c9c4bd", "e9e5dc", "ffffff", "ffffff", 2.8, seed=1), "eba0a0", "c0606c", "ff5148", wheat=True)
    ooze("rust_ooze_body", 9.6, 12.2, mat("7c2f10", "b04a16", "dc6e24", "f79a48", top=.3), "rust")
    ooze("rust_ooze_verdigris_body", 9.6, 12.2, mat("0f4a50", "1d7078", "3a9c9c", "86d6c4", top=.3), "rust")
    tar = mat("17110f", "2a201c", "43342c", "6e5648", top=.25)
    ooze("remake/ember_ooze", 9.8, 14.0, tar, "ember")
    ooze("remake/ember_ooze_swollen", 11.2, 14.0, tar, "ember", 2.5)
    ooze("remake/null_ooze", 9.0, 14.2, mat("120a1c", "24123a", "3d1f60", "6d3fa0", top=.25), "void")
    ooze("remake/null_ooze_clear", 9.0, 14.2, mat("5fa9c0", "93d2e2", "c6f1f8", "f2ffff", top=.25), "clear")
    green = hide("2c4a1c", "4c7a2e", "7fab48", None, 3, spots=("2a4218", 3.2, .2), seed=3)
    toad("remake/plague_toad", green, mat("a89a5c", "d2c684", "ece4b0"), mat("a87a14", "e0ae2c", "ffe070", top=.3), mat("3c6424", "6a9a3e"))
    toad("remake/plague_toad_pale", hide("8d897c", "b9b5a6", "e2dfd2", None, 3, spots=("77746a", 3.2, .2), seed=3),
         mat("e2d9c4", "f6f0e0", "ffffff"), mat("b08040", "dcae6c", "ffe2a8", top=.3), mat("9a9688", "c8c4b4"))
    toad("remake/toad_mother", hide("294a22", "3f6e30", "6c9c4c", None, 3, spots=("d0a030", 3.4, .12), seed=6), mat("b0985a", "d8c488", "f0e6b8"),
         mat("a06c10", "dca024", "ffd860", top=.3), mat("31561f", "5c8a36"), "eggs")
    toad("remake/rare_toad_king", hide("182f1c", "2a4c28", "4c7440", None, 3, spots=("66843c", 3.4, .16), seed=8), mat("8a8458", "b8b280", "dcd6a8"),
         mat("a87a14", "e0ae2c", "ffe070", top=.3), mat("20401f", "3f6a34"), "king")
    burrower()
    leech()
    slate = hide("2c323c", "4c5663", "788491", None, 3, spots=("2b3038", 3.5, .22), seed=4)
    boar("remake/hollow_boar", slate, mat("4b525c", "7c8590", "aab4bc"), mat("b9ae92", "e4dcc2", "fffbea"),
         mat("7a45c8", "a873ee", "d6b0ff"), flat("f0dcff"), "c98bff")
    boar("remake/hollow_boar_pale", hide("a59f94", "cfcabc", "f1ede2", None, 3, spots=("b8b0a2", 3.5, .2), seed=4), mat("8a8690", "b8b4bc", "e0dde2"),
         mat("c9a488", "ecd2ba", "fff2e4"), mat("9a5ad8", "c48cf4", "ecc8ff"), flat("fff0ff"), "ff6a7c")
    beetle()
    whale()


if __name__ == "__main__":
    main()
