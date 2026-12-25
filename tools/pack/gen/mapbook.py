"""World map pages (docs/modules/worldmap.md): one painted chart per page plus fog pieces, tabs and pins.

The land is the *generated* continent: ``art/worldmap/terrain.png`` and ``roads.json`` are exported from the
Java terrain model (test tool ``WorldMapExport``), and every page uses the projection in
``plugin/src/main/resources/world/map_views.yml`` that the plugin also reads, so pins land on the drawn ground.

Style: a hand-inked atlas in the RESONA ink-and-gold frame. Relief is hill-shaded and snapped to five tones per
region, coasts carry an ink line and echo lines, roads are pale strokes, and small region symbols (grass, rust
conifers, dunes, peaks, reeds, spires) are scattered by a fixed seed. Light comes from the top-left.

Output images (``ctx.gen_images``): map/page/<view>_{l,r}, map/fog/<view>/<region>_<n>, map/name/<region>,
map/town/<id>, map/tab/<view>[_on|_locked], map/title/<view>[_name|_level], map/pin/*, map/self/<0..7>. Positions of the fixed
pieces go to ``plugin/src/main/resources/world/map_art.json``.
"""
from __future__ import annotations

import json
import math
from functools import lru_cache
from pathlib import Path

import numpy as np
import yaml
from PIL import Image, ImageDraw, ImageFont

from . import worldmap as symbols
from .draw import parse_grid
from .screens import chamfer, frame_corners, mk, paint_frame

ROOT = Path(__file__).resolve().parents[3]
RES = ROOT / "plugin/src/main/resources"
ART = ROOT / "tools/pack/art/worldmap"
LETTERS = ROOT / "resourcepack/fonts/map/hahmlet.ttf"      # SIL OFL 1.1, only drawn into images, not shipped

RAMP = {"lumen_harbor": "chart_harbor", "whispering_fields": "chart_fields", "rustwood": "chart_rust",
        "ashen_mire": "chart_mire", "glass_dunes": "chart_dunes", "hushed_tundra": "chart_tundra",
        "hollow_deep": "chart_deep", "fallen_belfry": "chart_belfry"}
INK = "ink.1"


@lru_cache(maxsize=1)
def views():
    return yaml.safe_load((RES / "world/map_views.yml").read_text(encoding="utf-8"))


@lru_cache(maxsize=1)
def zone_defs():
    out = {}
    for f in sorted((RES / "content/zones").glob("*.yml")):
        out.update(yaml.safe_load(f.read_text(encoding="utf-8")) or {})
    return out


# ------------------------------------------------------------------------------------------ terrain sampling
class Land:
    def __init__(self):
        a = np.asarray(Image.open(ART / "terrain.png").convert("RGB")).astype(np.int32)
        meta = json.loads((ART / "roads.json").read_text())
        self.region, self.height, self.flags = a[..., 0], a[..., 1].astype(float), a[..., 2]
        self.x0, self.z0, self.res = meta["x0"], meta["z0"], meta["res"]
        self.ids = meta["regions"]
        self.roads = meta["roads"]

    def page(self, view, win):
        """Per-pixel region index (0 = open sea), height, water kind (0 land, 1 fresh, 2 sea, 3 ice), sky flag."""
        s, (cx, cz) = view["scale"], view["center"]
        n = 4
        off = (np.arange(n) + 0.5) / n
        xs = cx + ((np.arange(win["w"])[:, None] + off[None]) - win["w"] / 2) * s
        zs = cz + ((np.arange(win["h"])[:, None] + off[None]) - win["h"] / 2) * s
        i = np.floor((xs - self.x0) / self.res).astype(int).ravel()
        j = np.floor((zs - self.z0) / self.res).astype(int).ravel()
        H, W = self.region.shape
        inside = ((i >= 0) & (i < W))[None, :] & ((j >= 0) & (j < H))[:, None]
        ii, jj = np.clip(i, 0, W - 1), np.clip(j, 0, H - 1)
        grab = lambda a: a[np.ix_(jj, ii)]
        fl = np.where(inside, grab(self.flags), 2)
        sea = (fl & 2) > 0
        sky = (fl & 8) > 0
        reg = np.where(inside & (~sea | sky), grab(self.region), 0)

        def cells(a):
            return a.reshape(win["h"], n, win["w"], n).transpose(0, 2, 1, 3).reshape(win["h"], win["w"], n * n)

        def share(m):
            return cells(m.astype(float)).mean(-1)

        counts = np.stack([share(reg == k) for k in range(len(self.ids) + 1)], -1)
        region = counts.argmax(-1)
        fresh = share(((fl & 1) > 0) & ~sea & ((fl & 4) == 0) & ~sky)
        ice = share((fl & 4) > 0)
        height = cells(np.where(sea & ~sky, 63.0, grab(self.height))).mean(-1)
        water = np.zeros(region.shape, int)
        water[fresh > 0.3] = 1
        water[ice > 0.5] = 3
        water[region == 0] = 2
        return region, height, water, share(sky) > 0.45


def dist_to(mask, limit):
    """Chamfer-free ring distance (4/8-neighbour alternating) from mask, up to limit."""
    d = np.full(mask.shape, limit + 1)
    cur = mask.copy()
    d[cur] = 0
    for k in range(1, limit + 1):
        p = np.pad(cur, 1)
        g = cur | p[:-2, 1:-1] | p[2:, 1:-1] | p[1:-1, :-2] | p[1:-1, 2:]
        if k % 2 == 0:
            g |= p[:-2, :-2] | p[2:, 2:] | p[:-2, 2:] | p[2:, :-2]
        d[g & ~cur] = k
        cur = g
    return d


def to_px(view, win, x, z):
    return (win["w"] / 2 + (x - view["center"][0]) / view["scale"],
            win["h"] / 2 + (z - view["center"][1]) / view["scale"])


# ------------------------------------------------------------------------------------------ page painting
SPIRE = ["..o..", ".o5o.", ".o4o.", ".o4do", "o54do", "ooooo"]
SHARD = ["..o..", ".oVo.", ".oVo.", "oVvvo", "oVvvo", ".ooo."]
TREE = [".ooo.", "o55do", "o5ddo", ".ono.", "..n.."]


def stamp_set(region, close):
    s = symbols
    if region == "whispering_fields":
        return [(s.GRASS, "chart_fields", 5), (TREE, "chart_fields", 2)]
    if region == "rustwood":
        return [(TREE, "rust", 5), (s.CONIFERS, "rust", 2 if close else 1)]
    if region == "glass_dunes":
        return [(s.DUNES, "chart_dunes", 1)]
    if region == "hushed_tundra":
        return [(s.MOUNTAINS, "chart_tundra", 1)]
    if region == "ashen_mire":
        return [(s.MIRE, "chart_mire", 1)]
    if region == "hollow_deep":
        return [(SHARD, "vio", 1)]
    return []


def stamp_keys(ramp):
    if ramp == "rust":
        return {"o": "chart_rust.0", "5": "rust.3", "d": "rust.2", "n": "wood.0", "R": "rust.3", "r": "rust.2",
                "q": "rust.1"}
    if ramp == "vio":
        return {"o": "chart_deep.0", "V": "vio.3", "v": "vio.2"}
    r = ramp
    return {"o": f"{r}.0", "5": f"{r}.4", "d": f"{r}.1", "g": f"{r}.0", "n": "wood.0", "p": "chart_sea.3",
            "4": f"{r}.3"}


def scatter(rng, allowed, w, h, gap, tries):
    """Poisson-like stamp centres on allowed pixels (whole footprint must be allowed)."""
    out = []
    H, W = allowed.shape
    integral = np.pad((~allowed).astype(int).cumsum(0).cumsum(1), ((1, 0), (1, 0)))
    for _ in range(tries):
        x, y = int(rng.integers(0, W - w)), int(rng.integers(0, H - h))
        bad = integral[y + h, x + w] - integral[y, x + w] - integral[y + h, x] + integral[y, x]
        if bad:
            continue
        if all((x - a) ** 2 + ((y - b) * 1.35) ** 2 >= gap * gap for a, b in out):
            out.append((x, y))
    return sorted(out, key=lambda q: q[1])


def paint_page(pal, land: Land, vid, view, win, places):
    region, height, water, sky = land.page(view, win)
    h, w = region.shape
    world = vid == "world"
    rgb = np.zeros((h, w, 3), np.uint8)
    tone_of = {i + 1: [pal.rgb(f"{RAMP[r]}.{k}") for k in range(5)] for i, r in enumerate(land.ids)}
    sea = [pal.rgb(f"chart_sea.{k}") for k in range(5)]

    # relief: light from the north-west, exaggeration grows with blocks per pixel
    gy, gx = np.gradient(np.pad(height, 1, mode="edge"))
    slope = (gx + gy)[1:-1, 1:-1] / view["scale"]
    shade = np.tanh(slope * 2.6)
    level = np.digitize(shade, [-0.55, -0.17, 0.2, 0.6])          # 0 dark .. 4 lit (uphill to the SE faces the light)
    # quiet grain so flat ground is not one flat tone
    rng = np.random.default_rng(4177 + sorted(views()["views"]).index(vid))
    grain = rng.random((h, w))
    flat = np.abs(shade) < 0.13
    level = np.where(flat & (grain > 0.965), 3, level)
    level = np.where(flat & (grain < 0.03), 1, level)
    if not world:                                                  # neighbours step back so the page's region leads
        level = np.where(region == land.ids.index(vid) + 1, level, np.maximum(0, level - 1))
    for i, tones in tone_of.items():
        for k in range(5):
            rgb[(region == i) & (level == k)] = tones[k]

    # sea: depth rings that follow the coast
    coast = dist_to(region > 0, 14)
    s = water == 2
    rgb[s] = sea[1]
    rgb[s & (coast <= 9)] = sea[2]
    rgb[s & (coast <= 2)] = sea[3]
    rgb[s & (coast == 5)] = sea[3]
    rgb[s & (coast == 11)] = sea[2]
    deep = s & (coast > 13)
    yy, xx = np.mgrid[0:h, 0:w]
    rgb[deep & ((xx + 7 * (yy // 9)) % 23 < 5) & (yy % 9 == 4)] = sea[2]
    fresh = water == 1
    rgb[fresh] = sea[4]
    pf = np.pad(fresh, 1)
    rgb[fresh & ~pf[:-2, 1:-1]] = sea[2]
    ice = water == 3
    rgb[ice] = pal.rgb("chart_tundra.4")
    rgb[ice & ((xx * 2 + yy) % 13 == 0)] = pal.rgb("frost.1")

    # coast ink and region borders
    land_m = region > 0
    p = np.pad(land_m, 1, mode="edge")
    edge = land_m & ~(p[:-2, 1:-1] & p[2:, 1:-1] & p[1:-1, :-2] & p[1:-1, 2:])
    rgb[edge] = pal.rgb(INK)
    pr = np.pad(region, 1, mode="edge")
    bord = land_m & ~edge & (((pr[1:-1, 2:] != region) & (pr[1:-1, 2:] > 0)) | ((pr[2:, 1:-1] != region) & (pr[2:, 1:-1] > 0)))
    rgb[bord & ((xx + yy) % 4 < 2)] = pal.rgb("ink.2")

    # roads
    road = np.zeros((h, w), bool)
    img = Image.fromarray(road.astype(np.uint8))
    d = ImageDraw.Draw(img)
    for pts in land.roads.values():
        d.line([to_px(view, win, *q) for q in pts], fill=1, width=1 if world or view["scale"] > 9 else 2)
    road = np.asarray(img).astype(bool)
    under = np.zeros_like(road)
    under[1:] = road[:-1]
    rgb[under & ~road & land_m] = pal.rgb("ink.3")
    rgb[road & land_m] = pal.rgb("parch.4")
    rgb[road & s] = pal.rgb("parch.2")                             # bridges between the sky islands

    # symbols, kept off roads, water, borders and the places themselves
    keep = land_m & (water == 0) & ~edge & (dist_to(road, 2) > 2) & ~bord
    for x, y, r in places:
        yy0, yy1 = max(0, int(y - r)), max(0, int(y + r + 1))
        xx0, xx1 = max(0, int(x - r)), max(0, int(x + r + 1))
        keep[yy0:yy1, xx0:xx1] = False
    for i, rid in enumerate(land.ids):
        if not (world or rid == vid):
            sets = stamp_set(rid, False)[:1]
        else:
            sets = stamp_set(rid, not world)
        allowed = keep & (region == i + 1)
        for rows, ramp, dense in sets:
            g = parse_grid(rows)
            gh, gw = g.shape
            keys = {k: pal.rgb(v) for k, v in stamp_keys(ramp).items()}
            gap = (13 if world else 17) / math.sqrt(dense) + max(gw, gh) * 0.55
            for x, y in scatter(rng, allowed, gw, gh, gap, 1600):
                for (jy, jx), c in np.ndenumerate(g):
                    if c != "." and c in keys:
                        rgb[y + jy, x + jx] = keys[c]
                allowed[max(0, y - 1):y + gh + 1, max(0, x - 1):x + gw + 1] = False
    return Image.fromarray(rgb, "RGB"), region


def frame(pal, chart: Image.Image, win, panel):
    p = mk(panel["w"], panel["h"], pal)
    paint_frame(p, chamfer(np.ones((panel["h"], panel["w"]), dtype=bool)))
    # tab column
    p.rect(5, 5, win["x"] - 5, panel["h"] - 6, "ink.2")
    p.vline(5, 5, panel["h"] - 6, "ink.0")
    p.hline(5, win["x"] - 5, 5, "ink.0")
    # chart recess
    x0, y0, x1, y1 = win["x"] - 1, win["y"] - 1, win["x"] + win["w"], win["y"] + win["h"]
    p.rect(x0 - 1, y0 - 1, x1 + 1, y1 + 1, "gold.1")
    p.hline(x0 - 1, x1 + 1, y0 - 1, "gold.3")
    p.vline(x0 - 1, y0 - 1, y1 + 1, "gold.3")
    p.rect(x0, y0, x1, y1, "ink.0")
    p.a[win["y"]:win["y"] + win["h"], win["x"]:win["x"] + win["w"], :3] = np.asarray(chart)
    p.a[win["y"]:win["y"] + win["h"], win["x"]:win["x"] + win["w"], 3] = 255
    frame_corners(p, panel["w"], panel["h"], arm=14)
    compass_rose(p, win["x"] + win["w"] - 15, win["y"] + win["h"] - 16)
    return p.image()


def compass_rose(p, cx, cy):
    for r, col in ((8, "ink.1"), (7, "gold.2"), (6, "ink.1")):
        for a in range(0, 360, 3):
            p.px(round(cx + r * math.cos(math.radians(a))), round(cy + r * math.sin(math.radians(a))), col)
    for t in range(1, 10):
        n = max(0, 2 - t // 3)
        for k in range(-n, n + 1):
            p.px(cx + k, cy - t, "gold.5" if k <= 0 else "gold.3")
            if t < 8:
                p.px(cx + k, cy + t, "parch.2" if k <= 0 else "parch.0")
                p.px(cx - t, cy + k, "parch.2" if k <= 0 else "parch.0")
                p.px(cx + t, cy + k, "parch.2" if k <= 0 else "parch.0")
    p.px(cx, cy, "cyan.4")


# ------------------------------------------------------------------------------------------ fog
def fog_image(pal, mask, seed):
    """Unsurveyed ground: ink wash with scalloped cloud strokes."""
    h, w = mask.shape
    a = np.zeros((h, w, 4), np.uint8)
    c = [pal.rgb(f"chart_fog.{k}") for k in range(5)]
    yy, xx = np.mgrid[0:h, 0:w]
    base = np.full((h, w), 1)
    row = yy // 9
    ph = (xx + row * 11) % 22
    arc = 7 - np.sqrt(np.maximum(0, 64 - (ph - 11.0) ** 2)) * 0.8
    dy = yy % 9 - arc
    base[(dy >= 0) & (dy < 1)] = 3
    base[(dy >= 1) & (dy < 3)] = 2
    for k in range(5):
        a[(base == k) & mask, :3] = c[k]
    a[mask, 3] = 255
    p = np.pad(mask, 1)
    edge = mask & ~(p[:-2, 1:-1] & p[2:, 1:-1] & p[1:-1, :-2] & p[1:-1, 2:])
    a[edge, :3] = c[4]
    return a


# ------------------------------------------------------------------------------------------ text plates
FINE = 6                     # texels per map pixel of lettering: the map is shown enlarged, its letters must not be blocks
PIECE = 40                   # map px per glyph of a name (client limit: 256 texels)


def lettering(pal, text, size, fill, halo=0.7):
    """Smooth serif lettering ``size`` map px high, with a soft ink halo. FINE texels per map px, both sides whole map px."""
    f = ImageFont.truetype(str(LETTERS), round(size * FINE))
    f.set_variation_by_axes([700])
    stroke = round(halo * FINE)
    box = f.getbbox(text, stroke_width=stroke)
    w, h = (-(-(box[k + 2] - box[k]) // FINE) * FINE for k in (0, 1))
    at = ((w - box[0] - box[2]) / 2, (h - box[1] - box[3]) / 2)
    im = Image.new("RGBA", (w, h), (*pal.rgb("ink.0"), 0))
    if stroke:
        a = Image.new("L", (w, h), 0)
        ImageDraw.Draw(a).text(at, text, font=f, fill=255, stroke_width=stroke, stroke_fill=255)
        im.putalpha(a.point(lambda v: v * 235 // 255))
    a = Image.new("L", (w, h), 0)
    ImageDraw.Draw(a).text(at, text, font=f, fill=255)
    top = Image.new("RGBA", (w, h), (*pal.rgb(fill), 0))
    top.putalpha(a)
    return Image.alpha_composite(im, top)


def label(g, name, img, x, y):
    """Registers lettering as a row of glyphs with its top-left map px at (x, y)."""
    parts = []
    for n, a in enumerate(range(0, img.width, PIECE * FINE)):
        part = img.crop((a, 0, min(img.width, a + PIECE * FINE), img.height))
        if part.getextrema()[3][1]:
            g[f"{name}_{n}".replace(".", "/")] = part
            parts.append({"glyph": f"{name}_{n}", "x": x + a // FINE, "y": y})
    return {"x": x, "y": y, "w": img.width // FINE, "h": img.height // FINE, "parts": parts}


def title(pal, g, vid, name, level, x, y):
    """The plate (pixel frame like the panel) and its lettering."""
    m = lettering(pal, name, 9.5, "gold.4", 0)
    lv = lettering(pal, level, 7, "ui.3", 0) if level else None
    mw = m.width // FINE
    w, h = mw + (lv.width // FINE + 6 if lv else 0) + 22, 19
    p = mk(w, h, pal)
    paint_frame(p, chamfer(np.ones((h, w), dtype=bool)))
    p.rect(3, 3, w - 4, h - 4, "ink.1")
    p.diamond(0 + 5, h // 2, 2, "gold", "cyan", 0)
    p.diamond(w - 6, h // 2, 2, "gold", "cyan", 0)
    g[f"map/title/{vid}"] = p.image()
    out = [label(g, f"map.title.{vid}_name", m, x + 11, y + (h - m.height // FINE) // 2)]
    if lv:
        out.append(label(g, f"map.title.{vid}_level", lv, x + 17 + mw, y + (h - lv.height // FINE + 1) // 2))
    return [q for o in out for q in o["parts"]]


# ------------------------------------------------------------------------------------------ pins and tabs
TAB_TOP, TAB_PITCH = 9, 22

PINS = {
    "town": (["....o......", "...oGo.ooo.", "..oGgdooGdo", ".oGgdddoGdo", "ooooooooooo", ".o545o54oo.", ".o5n5o5no..",
              ".o4n4o4no..", ".oooooooo.."],
             {"G": "gold.5", "g": "gold.4", "d": "gold.3", "5": "parch.5", "4": "parch.3", "n": "wood.1"}),
    "waystone": (["...o...", "..oCo..", ".oCcbo.", ".oCcbo.", ".ocbbo.", "..obo..", ".ooooo.", "ogggddo", "ooooooo"],
                 {"C": "cyan.5", "c": "cyan.4", "b": "cyan.3", "g": "gold.4", "d": "gold.2"}),
    "waystone_off": (["...o...", "..oCo..", ".oCcbo.", ".oCcbo.", ".ocbbo.", "..obo..", ".ooooo.", "ogggddo", "ooooooo"],
                     {"C": "steel.3", "c": "steel.2", "b": "steel.1", "g": "steel.2", "d": "steel.1"}),
    "landmark": ([".ooooo.", "o54443o", "o4oo43o", "o4o443o", "o44433o", ".o333o.", "..o3o..", "...o..."],
                 {"5": "parch.5", "4": "parch.4", "3": "parch.2"}),
    "unknown": ([".ooooo.", "o2222wo", "o2w22wo", "o22ww2o", "o2w222o", ".o222o.", "..o2o..", "...o..."],
                {"2": "chart_fog.3", "w": "parch.3"}),
    "secret": (["....o....", "...oGo...", "oooGgooo.", "oGGggggdo", ".oGgggdo.", "..oggdo..", ".oGgogdo.", ".ooo.ooo."],
               {"G": "gold.5", "g": "gold.4", "d": "gold.2"}),
    "lair": (["oo.....oo", "oHo...oHo", "oHhooohho", ".oHhhhho.", ".ohwohwo.", ".ohoohoo.", "..ohhdo..", "..owdwo..", "...ooo..."],
             {"H": "hp.3", "h": "hp.2", "d": "hp.1", "w": "parch.5"}),
    "lair_off": (["oo.....oo", "oHo...oHo", "oHhooohho", ".oHhhhho.", ".ohwohwo.", ".ohoohoo.", "..ohhdo..", "..owdwo..", "...ooo..."],
                 {"H": "steel.2", "h": "steel.1", "d": "steel.0", "w": "steel.3"}),
    "rift": (["..ooo..", ".oVVvo.", "oVoovvo", "oVo.ovo", "ovo.ovo", "ovvoodo", ".ovddo.", "..ooo.."],
             {"V": "vio.5", "v": "vio.4", "d": "vio.3"}),
}


def grid_image(pal, rows, keys, ink="ink.0"):
    g = parse_grid(rows)
    a = np.zeros((*g.shape, 4), np.uint8)
    for (j, i), c in np.ndenumerate(g):
        if c == ".":
            continue
        a[j, i] = pal.rgba(ink if c == "o" else keys[c])
    return Image.fromarray(a, "RGBA")


def self_arrow(pal, k):
    """Own position: cyan-white arrowhead in a dark halo, heading k * 45 degrees clockwise from north."""
    n, c = 13, 6
    t = math.radians(45 * k)
    ux, uy = math.sin(t), -math.cos(t)
    a = np.zeros((n, n), int)
    for j in range(n):
        for i in range(n):
            x, y = i - c, j - c
            f, s = x * ux + y * uy, x * -uy + y * ux              # forward, right
            if -5.2 <= f <= 5.8 and abs(s) <= (5.8 - f) * 0.4 and not (f < -2.2 and abs(s) < (-2.2 - f) * 1.25):
                a[j, i] = 1 if s < 0.01 else 2
    p = np.pad(a > 0, 1)
    halo = np.zeros_like(p)
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            halo |= np.roll(np.roll(p, dy, 0), dx, 1)
    out = np.zeros((n + 2, n + 2, 4), np.uint8)
    out[halo] = pal.rgba("ink.0")
    b = np.pad(a, 1)
    out[b == 1] = pal.rgba("cyan.5")
    out[b == 2] = pal.rgba("cyan.4")
    return Image.fromarray(out, "RGBA")


TAB_SYMBOL = {"whispering_fields": symbols.GRASS, "rustwood": symbols.CONIFERS, "glass_dunes": symbols.DUNES,
              "hushed_tundra": symbols.MOUNTAINS, "ashen_mire": symbols.MIRE, "hollow_deep": SHARD,
              "fallen_belfry": symbols.BELFRY}
GLOBE = ["...ooooo...", "..o55454o..", ".o5454444o.", "o545444433o", "o444444433o", "ooooooooooo", "o444444333o",
         "o444433333o", ".o3433333o.", "..o33333o..", "...ooooo..."]


def tab(pal, vid, state):
    w, h = 22, 20
    p = mk(w, h, pal)
    ramp = "chart_sea" if vid == "world" else RAMP[vid]
    locked = state == "locked"
    lit = state == "on"
    p.rect(0, 0, w - 1, h - 1, "ink.0")
    p.rect(1, 1, w - 2, h - 2, "gold.4" if lit else "ink.4" if locked else "gold.1")
    p.rect(2, 2, w - 3, h - 3, "ink.0")
    p.rect(3, 3, w - 4, h - 4, "chart_fog.1" if locked else f"{ramp}.2")
    if not locked:
        p.hline(3, w - 4, 3, f"{ramp}.3")
        p.hline(3, w - 4, h - 4, f"{ramp}.1")
    if lit:
        for x, y in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
            p.px(x, y, "gold.4")
    rows = GLOBE if vid == "world" else TAB_SYMBOL[vid]
    keys = {"o": "parch.4", "5": "cyan.4", "4": "cyan.3", "3": "cyan.2"} if vid == "world" else \
        stamp_keys("rust" if vid == "rustwood" else "vio" if vid == "hollow_deep" else ramp)
    if vid == "world":
        keys["o"] = "ink.0"
    keys = {**keys, "G": "gold.4", "g": "gold.3"}
    if locked:
        im = p.image()
        im = im.resize((im.width * FINE, im.height * FINE), Image.NEAREST)
        m = lettering(pal, "?", 10, "chart_fog.4", 0)
        im.alpha_composite(m, ((im.width - m.width) // 2, (im.height - m.height) // 2))
        return im
    g = parse_grid(rows)
    oy, ox = (h - g.shape[0]) // 2, (w - g.shape[1]) // 2
    for (j, i), c in np.ndenumerate(g):
        if c != "." and c in keys:
            p.px(ox + i, oy + j, keys[c])
    return p.image()


def placed(g, name, img, view, win, at, dy):
    w, h = img.width // FINE, img.height // FINE
    x, y = to_px(view, win, *at[:2])
    return label(g, name, img, int(round(win["x"] + x - w / 2)),
                 int(min(win["y"] + win["h"] - h, round(win["y"] + y - h / 2 + dy))))


# ------------------------------------------------------------------------------------------ entry
def generate(ctx):
    pal, g = ctx.palette, ctx.gen_images
    cfg = views()
    panel, win = cfg["panel"], cfg["window"]
    land = Land()
    zones = zone_defs()
    sites = {s["id"]: s for s in yaml.safe_load((RES / "world/layout.yml").read_text(encoding="utf-8"))["sites"]}
    art = {"fog": {}, "name": {}, "town": {}, "title": {}}
    for vid, view in cfg["views"].items():
        near = []
        for s in sites.values():
            x, y = to_px(view, win, *s["at"][:2])
            near.append((x, y, 9 if s["kind"] == "town" else 6))
        if vid == "world":
            for rid, v in cfg["views"].items():
                if "label" in v:
                    x, y = to_px(view, win, *v["label"])
                    near += [(x + dx, y, 8) for dx in range(-24, 25, 8)]
        chart, region = paint_page(pal, land, vid, view, win, near)
        img = frame(pal, chart, win, panel)
        half = panel["w"] // 2
        g[f"map/page/{vid}_l"] = img.crop((0, 0, half, panel["h"]))
        g[f"map/page/{vid}_r"] = img.crop((half, 0, panel["w"], panel["h"]))
        pieces = {}
        for i, rid in enumerate(land.ids):
            if rid == "lumen_harbor":
                continue
            mask = region == i + 1
            if mask.sum() < 12:
                continue
            full = fog_image(pal, mask, i)
            ys, xs = np.nonzero(mask)
            y0, y1 = ys.min(), ys.max() + 1
            out = []
            for n, a in enumerate(range(0, win["w"], 132)):
                sub = mask[:, a:a + 132]
                if not sub.any():
                    continue
                cols = np.nonzero(sub.any(0))[0]
                xa, xb = a + cols[0], a + cols[-1] + 1
                name = f"{rid}_{n}"
                g[f"map/fog/{vid}/{name}"] = Image.fromarray(full[y0:y1, xa:xb], "RGBA")
                out.append({"glyph": f"map.fog.{vid}.{name}", "x": int(win["x"] + xa), "y": int(win["y"] + y0)})
            pieces[rid] = out
        art["fog"][vid] = pieces
        for state in ("", "_on") + (() if vid == "world" else ("_locked",)):
            g[f"map/tab/{vid}{state}"] = tab(pal, vid, state[1:])
        z = zones.get(vid)
        lv = z.get("level") if z else None
        art["title"][vid] = title(pal, g, vid, z["name"] if z else "공명 대륙", f"Lv.{lv[0]}–{lv[1]}" if lv else None, win["x"] + 3, win["y"] + 3)
        if z:
            art["name"][vid] = placed(g, f"map.name.{vid}", lettering(pal, z["name"], 9, "parch.5"), cfg["views"]["world"], win, view["label"], 0)
    for sid, home in cfg["towns"].items():
        at = sites[sid]["at"] if sid in sites else [0, 0]
        art["town"][sid] = {**placed(g, f"map.town.{sid}", lettering(pal, zones[sid]["name"], 8, "gold.5"), cfg["views"][home], win, at, 11), "view": home,
                            "at": [int(at[0]), int(at[1])]}
    for name, (rows, keys) in PINS.items():
        g[f"map/pin/{name}"] = grid_image(pal, rows, keys)
    for k in range(8):
        g[f"map/self/{k}"] = self_arrow(pal, k)
    declare(ctx, cfg, art)


MARKERS = ("party", "waypoint", "danger", "world_boss", "treasure", "event", "quest", "quest_main")
ORIGIN = 39                  # a glyph with ascent 39 has its top on the panel's first row (book line y 32 + 7)


def declare(ctx, cfg, art):
    """Fixed pieces carry their one ascent; pins and markers can stand on any even panel row (fonts map_y<top>)."""
    panel = cfg["panel"]
    glyphs = {}

    def fixed(name, top, fine=False):
        glyphs[name] = {"gen": name.replace(".", "/"), "ascent": ORIGIN - top, "preview_group": "map"}
        if fine:
            glyphs[name]["height"] = ctx.gen_images[name.replace(".", "/")].height // FINE
            tex = f"assets/resona/textures/font/map/{name.replace('.', '/')}"
            ctx.palette_exempt.update((f"{tex}.png", f"{tex}_pad{ORIGIN - top}.png"))          # antialiased edges

    for k, vid in enumerate(cfg["views"]):
        fixed(f"map.page.{vid}_l", 0)
        fixed(f"map.page.{vid}_r", 0)
        fixed(f"map.title.{vid}", cfg["window"]["y"] + 3)
        for state in ("", "_on") + (() if vid == "world" else ("_locked",)):
            fixed(f"map.tab.{vid}{state}", TAB_TOP + TAB_PITCH * k, state == "_locked")
        for pieces in art["fog"][vid].values():
            for p in pieces:
                fixed(p["glyph"], p["y"])
    for kind in ("name", "town"):
        for p in art[kind].values():
            for q in p["parts"]:
                fixed(q["glyph"], q["y"], True)
    for parts in art["title"].values():
        for q in parts:
            fixed(q["glyph"], q["y"], True)
    ctx.gen_glyphs.append({"font": "map", "glyphs": glyphs})
    pins = {f"map.pin.{n}": f"map/pin/{n}" for n in PINS}
    pins.update({f"map.self.{k}": f"map/self/{k}" for k in range(8)})
    pins.update({f"map.marker.{m}": f"hud.compass.{m}" for m in MARKERS})
    ctx.gen_sheets.append({"font": "map", "origin": ORIGIN, "cell": 15, "tops": list(range(0, panel["h"], 2)),
                           "glyphs": pins})
    art["tabs"] = {"x": 6, "top": TAB_TOP, "pitch": TAB_PITCH}
    art["title_x"] = cfg["window"]["x"] + 3
    ctx.gen_resources["world/map_art.json"] = art
