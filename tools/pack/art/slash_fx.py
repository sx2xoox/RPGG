#!/usr/bin/env python3
"""Frame-by-frame combat effects: weapon slashes, impacts, ground cracks, dash streaks.

    python3 tools/pack/art/slash_fx.py            # textures, models, items/fx_slash.yml, preview sheet

Each effect is a flipbook: one texture and one item model per frame, swapped by the plugin every tick
(clazz/engine/Flipbook). A slash is a hair-thin white-gold edge with a faint
halo, trailing a translucent veil of fine strands that darkens and dissolves; colours come from the master palette
and all softness from alpha. Planes are single quads drawn on both sides.
"""
from __future__ import annotations

import json
import math
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image, ImageOps

sys.path.insert(0, str(Path(__file__).resolve().parent))
from wb_common import ROOT, load_palette  # noqa: E402

SS = 2
ARC_W, ARC_H, RIM = 768, 144, 252          # unrolled crescent canvas; RIM = rim radius in texels
TEX = ROOT / "resourcepack" / "textures" / "item" / "fx_slash"
MODELS = ROOT / "resourcepack" / "models" / "fx_slash"
ITEMS = ROOT / "resourcepack" / "items" / "fx_slash.yml"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "skills" / "slash_fx.png"

# cutting edge -> tail: white-hot, pale gold, gold, then the weapon's own colour sinking into the dark
RAMPS = {
    "ember": ["physical.2", "gold.5", "gold.4", "hp.2", "hp.1", "hp.0"],
}


def hexes(refs):
    pal = load_palette()
    out = [np.array(pal.rgb(r), float) for r in refs]
    return out


def smooth(x):
    x = np.clip(x, 0, 1)
    return x * x * (3 - 2 * x)


def noise(a, b, seed):
    """Value noise in [0, 1] at real coordinates."""
    ia, ib = np.floor(a).astype(np.int64), np.floor(b).astype(np.int64)
    fa, fb = smooth(a - ia), smooth(b - ib)

    def h(x, y):
        n = (x * 374761393 + y * 668265263 + seed * 982451653) & 0xFFFFFFFF
        n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
        return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0
    return (h(ia, ib) * (1 - fa) + h(ia + 1, ib) * fa) * (1 - fb) + (h(ia, ib + 1) * (1 - fa) + h(ia + 1, ib + 1) * fa) * fb


class Canvas:
    def __init__(self, w, h):
        self.w, self.h = w, h
        self.rgb = np.zeros((h * SS, w * SS, 3))
        self.a = np.zeros((h * SS, w * SS))
        y, x = np.mgrid[0:h * SS, 0:w * SS]
        self.x, self.y = (x + .5) / SS, (y + .5) / SS

    def put(self, mask, color, alpha=1.0):
        self.rgb[mask] = color
        self.a[mask] = np.maximum(self.a[mask], alpha) if alpha < 1 else 1.0

    def image(self):
        h, w = self.h, self.w
        a = self.a.reshape(h, SS, w, SS).mean((1, 3))
        c = (self.rgb * self.a[..., None]).reshape(h, SS, w, SS, 3).sum((1, 3)) / np.maximum(self.a.reshape(h, SS, w, SS).sum((1, 3)), 1e-6)[..., None]
        a = np.where(a < 0.06, 0, a)
        # blended texels snap back to the painted colours; only the alpha keeps the soft edge
        paint = np.unique(self.rgb[self.a > 0], axis=0)
        if len(paint):
            c = paint[((c[:, :, None, :] - paint[None, None]) ** 2).sum(-1).argmin(-1)]
        # colour bleeds under transparent texels so filtering never shows a dark fringe
        out = np.dstack([np.where(a[..., None] > 0, c, 0), a * 255]).round().astype(np.uint8)
        return Image.fromarray(out, "RGBA")


def arc(ramp, seed, sweep, thick, head, tail, erode, thin=1.0, specks=0.0):
    """Crescent swept left to right, drawn unrolled: x is the angle over half a turn, y the distance below the rim.

    ``shell`` bends it into a flaring ring segment, so the blade shows its width from any side."""
    c = Canvas(ARC_W, ARC_H)
    cols = np.array(hexes(RAMPS[ramp]))
    r = RIM - c.y
    ang = (c.x / ARC_W - .5) * 180
    u = (ang + sweep / 2) / sweep
    ro = 243 - 20 * (1 - np.clip(u, 0, 1)) ** 2
    v = (u - tail) / max(1e-3, head - tail)
    vv = np.clip(v, 1e-4, 1)
    th = 2 * thick * thin * vv ** 0.9 * (1 - vv ** 5) ** 0.75
    # strands follow the sweep: very long along the angle, about a texel across
    strand = .5 * noise(ang / 26, r / 1.5, seed) + .3 * noise(ang / 14, r / 3.4, seed + 7) + .2 * noise(ang / 40, r / 9, seed + 3)
    d = (ro - r) / np.maximum(th, 1e-3)
    on = (v > 0) & (v < 1)
    veil = on & (d >= 0) & (d < 1)
    age = 1 - vv
    k = np.clip(d * 1.05 + .42 * age + .62 * (strand - .5) + .3 * erode, 0, 1)
    idx = np.digitize(k, [.045, .12, .23, .46, .74])
    # the veil thins out inwards and with age, and tears along the strands as it erodes
    a = np.clip(1 - d, 0, 1) ** .75 * (1 - .55 * age) * (1 - .35 * erode)
    a *= smooth((strand - (.18 + .34 * d + .42 * erode * (.4 + age))) / .2)
    c.rgb[veil] = cols[idx[veil]]
    c.a[veil] = np.clip(a * 1.15, 0, .94)[veil]
    # cutting edge: 2-3 texels of light, widest just behind the head
    edge = (2.6 * np.clip(vv * 1.2, 0, 1) ** 1.4 * (1 - vv ** 14) + .25) * (1 - .45 * erode)
    e = on & (np.abs(ro - r - 1) < edge) & (vv > .12 + .3 * erode)
    c.rgb[e] = np.where((vv > .55)[e][:, None], cols[0], cols[1])
    c.a[e] = np.clip(.35 + vv, 0, 1)[e]
    # halo just outside the edge
    out = ro - r
    h = on & (out < 0) & (out > -11)
    c.rgb[h] = cols[2]
    c.a[h] = np.maximum(c.a, .34 * np.clip(1 + out / 11, 0, 1) ** 1.6 * vv ** 1.5 * (1 - erode))[h]
    # two loose hairlines, one ahead of the edge and one deep in the veil
    for off, t0, t1, wd, ci in ((7, .3, .94, 1.0, 1), (-2.35 * thick, .35, .9, 1.0, 2), (-2.7 * thick, .55, .95, .8, 3)):
        lv = np.clip((v - t0) / (t1 - t0), 0, 1)
        m = (v > t0) & (v < t1) & (np.abs(r - (ro + off * (.5 + .5 * vv))) < wd * np.sin(np.pi * lv) * (1 - erode * .5))
        c.rgb[m] = cols[ci]
        c.a[m] = np.maximum(c.a, .75 * np.sin(np.pi * lv) * (1 - .6 * erode))[m]
    rng = np.random.default_rng(seed + int(head * 100) + int(tail * 1000))
    for _ in range(int(specks)):
        q = (rng.uniform(max(tail, head - .5), min(1.03, head + .05)) - .5) * sweep
        px, py, w, l = (q / 180 + .5) * ARC_W, rng.uniform(4, 90), rng.uniform(.8, 1.5), rng.uniform(5, 15)
        lean = rng.uniform(-.12, .2)
        dx, dy = c.x - px, c.y - py
        al, ac = dx * math.cos(lean) + dy * math.sin(lean), -dx * math.sin(lean) + dy * math.cos(lean)
        c.put(np.abs(al) / l + np.abs(ac) / w < 1, cols[int(rng.integers(0, 3))])
    return c.image()


def arc_book(ramp, seed, sweep, thick, mirror=False):
    k = [(.46, .0, .0, .85, 0), (.88, .0, .04, 1., 4), (1., .08, .18, 1., 9), (1., .24, .40, .88, 12), (1., .42, .60, .70, 11),
         (1., .60, .78, .50, 8), (1., .77, .92, .30, 5)]
    out = [arc(ramp, seed, sweep, thick, h, t, e, th, sp) for h, t, e, th, sp in k]
    return [ImageOps.mirror(im) for im in out] if mirror else out


def impact_book(ramp, seed):
    """A single clean cut across the body: one long glint, a short counter-glint, fine needles and a thin ring."""
    cols = hexes(RAMPS[ramp])
    out = []
    rng = np.random.default_rng(seed)
    needles = [(rng.uniform(0, 2 * math.pi), rng.uniform(.5, 1), rng.uniform(.7, 1.2)) for _ in range(14)]
    for f, (cut, wide, ring, r0, r1, w) in enumerate(((92, 9, 14, 10, 44, 2.2), (126, 7.5, 34, 26, 92, 2.1), (118, 4.5, 56, 52, 114, 1.7),
                                                      (88, 2.2, 72, 82, 122, 1.2), (0, 0, 0, 104, 126, .9))):
        c = Canvas(256, 256)
        X, Y = c.x - 128, c.y - 128
        R, A = np.hypot(X, Y), np.arctan2(Y, X)
        glow = np.clip(1 - R / 62, 0, 1) ** 2 * (.5, .55, .3, .1, 0)[f]
        c.rgb[glow > 0], c.a = cols[2], np.maximum(c.a, glow)
        if ring:
            # broken ring, heaviest across the cut
            t = (3.2 - f * .8) * np.clip(np.abs(np.sin(A + .62)) ** 3, 0, 1)
            m = np.abs(R - ring) < t
            c.rgb[m] = cols[3] if f > 1 else cols[2]
            c.a[m] = (.75, .7, .5, .3, 0)[f]
        for a, ln, ww in needles:
            al, ac = X * math.cos(a) + Y * math.sin(a), -X * math.sin(a) + Y * math.cos(a)
            q = (al - r0 * ln) / max(1, (r1 - r0) * ln)
            wd = w * ww * np.clip(np.where(q < .75, q / .75, (1 - q) / .25), 0, 1)
            c.put((q > 0) & (q < 1) & (np.abs(ac) < wd * 1.7), cols[3], .7)
            c.put((q > 0) & (q < 1) & (np.abs(ac) < wd), cols[1 if f < 3 else 2])
        if cut:
            for scale, ci, al_ in ((1.7, 3, .55), (1.15, 2, .9), (.75, 1, 1), (.45, 0, 1)):
                for ang, l, t in ((-.62, cut, wide), (.98, cut * .42, wide * .7)):
                    al, ac = X * math.cos(ang) + Y * math.sin(ang), -X * math.sin(ang) + Y * math.cos(ang)
                    c.put(np.abs(ac) < t * scale * np.clip(1 - np.abs(al) / (l * (.55 + .27 * scale)), 0, 1) ** 1.8, cols[ci], al_)
        out.append(c.image())
    return out


def crack_book(ramp, seed):
    """Fan of cracks seen from above, running away from the caster (texture top = forward)."""
    cols = hexes(RAMPS[ramp])
    ink = hexes(["ink.0"])[0]
    rng = np.random.default_rng(seed)
    segs = []

    def fissure(x, y, a, width, length, depth):
        """Zigzag about a straight axis, widest a third of the way along, a few short side cracks."""
        done, side = 0.0, rng.choice([-1, 1])
        w = width * .35
        while done < length:
            l = rng.uniform(13, 24) * (1 if depth == 0 else .7)
            na = a + side * rng.uniform(.18, .5)
            side = -side if rng.random() < .85 else side
            done += l
            t = min(1, done / length)
            nx, ny = x + math.sin(na) * l, y - math.cos(na) * l
            nw = width * (min(1, t / .3) * .65 + .35) * (1 - t) ** .7 * rng.uniform(.75, 1.15)
            segs.append((x, y, nx, ny, w, nw, math.hypot(nx - 128, ny - 256)))
            if depth < 2 and .15 < t < .8 and rng.random() < .5:
                fissure(nx, ny, a + side * rng.uniform(.6, 1.0), nw * .6, length * rng.uniform(.16, .3), depth + 1)
            x, y, w = nx, ny, nw
    for a, r0, ln in ((-.98, 70, 120), (-.56, 42, 185), (-.1, 58, 185), (.36, 40, 200), (.86, 66, 140)):
        a += rng.uniform(-.05, .05)
        fissure(128 + math.sin(a) * r0, 256 - math.cos(a) * r0, a, rng.uniform(10, 14), ln, 0)
    out = []
    for reach, heat, fade in ((110, 1, 1), (190, 1, 1), (250, .8, 1), (250, .5, 1), (250, .25, .95), (250, 0, .8), (250, 0, .5)):
        c = Canvas(256, 256)
        for grow_w, col, on in ((1.6, cols[5], heat > .2), (.6, ink, True), (-3.4, cols[4], heat > .2), (-4.6, cols[3], heat > .4), (-5.6, cols[2], heat > .6), (-6.8, cols[1], heat > .9)):
            if not on:
                continue
            m = np.zeros_like(c.x, bool)
            for x0, y0, x1, y1, w0, w1, dist in segs:
                if dist > reach:
                    continue
                dx, dy = x1 - x0, y1 - y0
                bb = np.s_[max(0, int((min(y0, y1) - 16) * SS)):max(0, int((max(y0, y1) + 16) * SS)), max(0, int((min(x0, x1) - 16) * SS)):max(0, int((max(x0, x1) + 16) * SS))]
                cx, cy = c.x[bb], c.y[bb]
                q = np.clip(((cx - x0) * dx + (cy - y0) * dy) / (dx * dx + dy * dy), 0, 1)
                w = (w0 + (w1 - w0) * q) * min(1, (reach - dist) / 60 + .25) + grow_w
                if w0 + grow_w <= 0:
                    continue
                m[bb] |= np.hypot(cx - x0 - dx * q, cy - y0 - dy * q) < w * .6
            c.put(m, col)
        c.a *= fade
        out.append(c.image())
    return out


def streak_book(ramp, seed):
    """Long cut left on the ground by a dash (texture right = where the dash ended)."""
    cols = np.array(hexes(RAMPS[ramp]))
    out = []
    for head, tail, w, er in ((.55, .0, 1, .0), (1, .05, 1.05, .08), (1, .18, .9, .3), (1, .36, .65, .5), (1, .56, .42, .7), (1, .76, .25, .85)):
        c = Canvas(512, 96)
        v = np.clip((c.x / 512 - tail) / (head - tail), 0, 1)
        n = .6 * noise(c.x / 90, c.y / 1.5, seed) + .4 * noise(c.x / 40, c.y / 3.5, seed + 3)
        for cy, tk, a0 in ((48, 17, 0), (17, 4, .25), (80, 5, .12)):
            vv = np.clip((v - a0) / (1 - a0), 0, 1)
            d = np.abs(c.y - cy) / np.maximum(tk * w * vv ** .8 * (1 - vv ** 9) ** .6, 1e-3)
            m = (vv > 0) & (vv < 1) & (d < 1)
            k = np.clip(d * .95 + .4 * (1 - vv) + .5 * (n - .5) + er * .2, 0, 1)
            a = np.clip(1 - d, 0, 1) ** .6 * (.45 + .55 * vv) * smooth((n - (.16 + .3 * d + .4 * er)) / .2) * (1 - .3 * er)
            c.rgb[m] = cols[np.digitize(k, [.07, .16, .28, .5, .76])[m]]
            c.a[m] = np.clip(a * 1.2, 0, .96)[m]
        out.append(c.image())
    return out


def quad(axis, w, d, oz=0.0):
    """Zero-thickness plane, both faces, in model units (16 = one block), centred on (8, 8, 8)."""
    if axis == "y":
        return {"from": [8 - w / 2, 8, 8 - d / 2 + oz], "to": [8 + w / 2, 8, 8 + d / 2 + oz], "shade": False, "light_emission": 15,
                "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#0"}, "down": {"uv": [0, 16, 16, 0], "texture": "#0"}}}
    return {"from": [8 - w / 2, 8 - d / 2, 8], "to": [8 + w / 2, 8 + d / 2, 8], "shade": False, "light_emission": 15,
            "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#0"}, "north": {"uv": [16, 0, 0, 16], "texture": "#0"}}}


def shell(segments=48, flare=42):
    """Half ring of radius one block around the pivot, its rim level with it and the inner side sloping down.

    Items are lit by the axis each quad faces most, so ``flare`` stays below 45: every piece then counts as facing
    up. Steeper, the pieces ahead flip to a horizontal axis and the blade shows steps of light and dark."""
    f, depth = math.radians(flare), 16 * ARC_H / RIM
    y = 8 - 16 * math.sin(f)
    half = 16 * math.tan(math.pi / segments / 2) * .96    # between rim and veil, so neighbours neither gap nor overlap visibly
    out = []
    for i in range(segments):
        u0, u1 = 16 * i / segments, 16 * (i + 1) / segments
        z = 8 - 16 * math.cos(f)
        out.append({"from": [round(8 - half, 4), round(y, 4), round(z, 4)], "to": [round(8 + half, 4), round(y, 4), round(z + depth, 4)],
                    "rotation": {"origin": [8, 8, 8], "x": flare, "y": round(90 - 180 * (i + .5) / segments, 4), "z": 0},
                    "shade": False, "light_emission": 15,
                    "faces": {"up": {"uv": [u0, 0, u1, 16], "texture": "#0"}, "down": {"uv": [u0, 16, u1, 0], "texture": "#0"}}})
    return out


# effect: (frames, model elements); model size is 2 blocks wide, the plugin scales it to the judged reach
def effects():
    blade = shell()
    return {
        "slash_a": (arc_book, ("ember", 11, 138, 44), blade),
        "slash_b": (arc_book, ("ember", 29, 138, 44, True), blade),
        "slam": (arc_book, ("ember", 47, 172, 54), blade),
        "cleave": (arc_book, ("ember", 83, 164, 62), blade),
        "impact": (impact_book, ("ember", 5), [quad("z", 16, 16)]),
        "crack": (crack_book, ("ember", 17), [quad("y", 23, 16, -8)]),
        "streak": (streak_book, ("ember", 23), [quad("y", 32, 6)]),
    }


def main():
    TEX.mkdir(parents=True, exist_ok=True)
    MODELS.mkdir(parents=True, exist_ok=True)
    with ProcessPoolExecutor(4) as pool:
        jobs = {n: (pool.submit(draw, *args), el) for n, (draw, args, el) in effects().items()}
        fx = {n: (j.result(), el) for n, (j, el) in jobs.items()}
    items = ["# GENERATED by tools/pack/art/slash_fx.py - flipbook frames of combat effects (clazz/engine/Flipbook).", "items:"]
    ident = {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}
    for name, (frames, elements) in fx.items():
        (MODELS / f"{name}.json").write_text(json.dumps({"credit": "RESONA - tools/pack/art/slash_fx.py", "textures": {
            "0": f"resona:item/fx_slash/{name}_0", "particle": f"resona:item/fx_slash/{name}_0"}, "elements": elements,
            "display": {"fixed": ident}}, indent=1) + "\n")
        for i, im in enumerate(frames):
            im.save(TEX / f"{name}_{i}.png", optimize=True)
            items.append(f'  fx/slash/{name}_{i}: {{type: model, model: fx_slash/{name}, textures: {{"0": {{png: item/fx_slash/{name}_{i}.png}}}}}}')
    ITEMS.write_text("\n".join(items) + "\n")
    cols = max(len(f) for f, _ in fx.values())
    W = Image.new("RGB", (cols * 776, sum(f[0].height + 8 for f, _ in fx.values())), "#4a6a3c")
    y = 0
    for frames, _ in fx.values():
        for i, im in enumerate(frames):
            W.paste(im, (i * 776, y), im)
        y += frames[0].height + 8
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    W.save(PREVIEW)
    print(f"{sum(len(f) for f, _ in fx.values())} frames -> {PREVIEW}")


if __name__ == "__main__":
    main()
