#!/usr/bin/env python3
"""Offline preview of structure plans (docs/WORLD.md §7.1 step 4: review silhouettes without a client).

Reads a dump written by the PlanDump dev test (RESONA_PLAN_DUMP=<ids> gradle test --tests '*PlanDump*'), merges the
plan with the generated ground around it and renders:
  iso   isometric view from one of four corners, real block textures from the client jar, simple shading
  ortho orthographic elevation along any compass angle (silhouette check, flat-shaded)

    python3 tools/world/planview.py dump/ram_knoll.txt --iso se --scale 8 -o ram_se.png
    python3 tools/world/planview.py dump/ram_knoll.txt --ortho 212 --scale 10 -o ram_front.png

Textures: /home/user/mcclient/client.jar (override with --jar). Biome tints use Whispering Fields colours.
"""
from __future__ import annotations

import argparse
import io
import math
import zipfile
from functools import lru_cache

from PIL import Image, ImageDraw

GRASS = (0x91, 0xc4, 0x57)
FOLIAGE = (0x6d, 0xb2, 0x42)
WATER = (0x3e, 0x90, 0xdc)

TINT = {"grass_block_top": GRASS, "short_grass": GRASS, "tall_grass_top": GRASS, "tall_grass_bottom": GRASS, "fern": GRASS,
        "large_fern_top": GRASS, "large_fern_bottom": GRASS, "oak_leaves": FOLIAGE, "dark_oak_leaves": FOLIAGE,
        "jungle_leaves": FOLIAGE, "acacia_leaves": FOLIAGE, "mangrove_leaves": FOLIAGE, "vine": FOLIAGE,
        "birch_leaves": (0x80, 0xa7, 0x55), "spruce_leaves": (0x61, 0x99, 0x61), "water_still": WATER, "lily_pad": (0x20, 0x80, 0x30),
        "bush": FOLIAGE, "grass_block_side_overlay": GRASS}

PLANT = ("SHORT_GRASS", "TALL_GRASS", "FERN", "LARGE_FERN", "POPPY", "DANDELION", "TULIP", "ORCHID", "ALLIUM", "AZURE_BLUET",
         "OXEYE_DAISY", "CORNFLOWER", "LILY_OF_THE_VALLEY", "ROSE_BUSH", "PEONY", "LILAC", "SUNFLOWER", "WHEAT", "CARROTS",
         "POTATOES", "BEETROOTS", "SWEET_BERRY", "DEAD_BUSH", "SAPLING", "TORCHFLOWER", "PITCHER", "BUSH", "WILDFLOWERS",
         "PINK_PETALS", "LEAF_LITTER", "DRY_GRASS", "OPEN_EYEBLOSSOM", "CLOSED_EYEBLOSSOM", "SEAGRASS", "KELP", "CACTUS_FLOWER")
THIN = ("_FENCE", "_WALL", "_PANE", "IRON_BARS", "_BARS", "CHAIN", "LANTERN", "TORCH", "END_ROD", "LIGHTNING_ROD",
        "FLOWER_POT", "POTTED_", "_BUTTON", "_SIGN", "_BANNER", "BELL", "CANDLE", "LADDER", "_CARPET", "PRESSURE_PLATE",
        "_DOOR", "_TRAPDOOR", "CAMPFIRE", "DECORATED_POT", "_HEAD", "SKULL", "_ROD", "SCAFFOLDING", "COBWEB", "_SHELF")
GLASSY = ("GLASS", "ICE")


class Tex:
    def __init__(self, jar: str):
        self.z = zipfile.ZipFile(jar)
        self.names = {n[len("assets/minecraft/textures/block/"):-4] for n in self.z.namelist()
                      if n.startswith("assets/minecraft/textures/block/") and n.endswith(".png")}

    @lru_cache(maxsize=None)
    def image(self, name: str) -> Image.Image | None:
        if name not in self.names:
            return None
        im = Image.open(io.BytesIO(self.z.read(f"assets/minecraft/textures/block/{name}.png"))).convert("RGBA")
        im = im.crop((0, 0, 16, 16)) if im.height > 16 else im
        t = TINT.get(name)
        if t:
            px = im.load()
            for y in range(im.height):
                for x in range(im.width):
                    r, g, b, a = px[x, y]
                    px[x, y] = (r * t[0] // 255, g * t[1] // 255, b * t[2] // 255, a)
        return im

    def resolve(self, mat: str, face: str) -> str | None:
        n = mat.lower()
        crop = {"wheat": "wheat_stage7", "carrots": "carrots_stage3", "potatoes": "potatoes_stage3", "beetroots": "beetroots_stage3",
                "tall_grass": "tall_grass_top", "rose_bush": "rose_bush_top", "peony": "peony_top"}
        if n in crop:
            return crop[n]
        special = {"grass_block": {"top": "grass_block_top", "side": "grass_block_side"},
                   "dirt_path": {"top": "dirt_path_top", "side": "dirt_path_side"},
                   "hay_block": {"top": "hay_block_top", "side": "hay_block_side"},
                   "water": {"top": "water_still", "side": "water_still"},
                   "farmland": {"top": "farmland_moist", "side": "dirt"},
                   "podzol": {"top": "podzol_top", "side": "podzol_side"},
                   "bookshelf": {"top": "oak_planks", "side": "bookshelf"},
                   "barrel": {"top": "barrel_top", "side": "barrel_side"},
                   "crafting_table": {"top": "crafting_table_top", "side": "crafting_table_front"},
                   "smooth_stone_slab": {"top": "smooth_stone", "side": "smooth_stone_slab_side"},
                   "quartz_block": {"top": "quartz_block_top", "side": "quartz_block_side"},
                   "target": {"top": "target_top", "side": "target_side"},
                   "composter": {"top": "composter_top", "side": "composter_side"},
                   "furnace": {"top": "furnace_top", "side": "furnace_front"},
                   "smoker": {"top": "smoker_top", "side": "smoker_front"},
                   "bee_nest": {"top": "bee_nest_top", "side": "bee_nest_front"},
                   "mycelium": {"top": "mycelium_top", "side": "mycelium_side"},
                   "sandstone": {"top": "sandstone_top", "side": "sandstone"},
                   "carved_pumpkin": {"top": "pumpkin_top", "side": "carved_pumpkin"},
                   "pumpkin": {"top": "pumpkin_top", "side": "pumpkin_side"},
                   "melon": {"top": "melon_top", "side": "melon_side"},
                   "copper_bulb": {"top": "copper_bulb_lit", "side": "copper_bulb_lit"}}
        for k in list(special):
            if n == k or n == "waxed_" + k:
                return special[k][face]
        if n.startswith("waxed_"):
            n = n[6:]
        n = n.replace("_bulb", "_bulb_lit") if n.endswith("_bulb") else n
        for suf in ("_stairs", "_slab", "_wall", "_fence_gate", "_fence", "_pressure_plate", "_button"):
            if n.endswith(suf):
                n = n[: -len(suf)]
                break
        cands = []
        if face == "top":
            cands += [n + "_top", n + "_end"]
        else:
            cands += [n + "_side", n + "_front"]
        cands += [n, n + "_bottom", n + "s", n + "_planks", n + "_block", n.replace("brick", "bricks"), n.replace("tile", "tiles"),
                  n.replace("_wood", "_log"), n.replace("_hyphae", "_stem"), n + "_still"]
        if n.endswith("_log") or n.endswith("_wood"):
            base = n.replace("_wood", "_log")
            cands = ([base + "_top"] if face == "top" and n.endswith("_log") else []) + [base] + cands
        for c in cands:
            if c in self.names:
                return c
        return None


def parse(path: str):
    cells, terrain, anchors = {}, {}, []
    with open(path) as f:
        for line in f:
            p = line.split()
            if not p or p[0] == "#":
                continue
            if p[0] == "B":
                cells[(int(p[1]), int(p[2]), int(p[3]))] = (p[4], p[5] if len(p) > 5 else "")
            elif p[0] == "T":
                terrain[(int(p[1]), int(p[2]))] = (int(p[3]), int(p[4]), int(p[5]), float(p[6]))
            elif p[0] == "A":
                anchors.append(p[1:])
    return cells, terrain, anchors


def world(cells, terrain, ground_depth=3):
    """Ground blocks (only the visible skin) merged with the plan (plan wins, AIR removes)."""
    blocks = {}
    for (x, z), (top, water, road, rock) in terrain.items():
        low = top
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = terrain.get((x + dx, z + dz))
            if n:
                low = min(low, n[0])
        top_mat = "DIRT_PATH" if road else ("STONE" if rock > 0.6 else "GRASS_BLOCK")
        for y in range(min(low, top - ground_depth + 1), top + 1):
            blocks[(x, y, z)] = (top_mat if y == top else ("STONE" if rock > 0.6 else "DIRT"), "")
        if water > top + 1:
            blocks[(x, water - 1, z)] = ("WATER", "")
    for k, v in cells.items():
        if v[0] in ("AIR", "CAVE_AIR", "LIGHT"):
            blocks.pop(k, None)
        else:
            blocks[k] = v
    return blocks


def kind(mat: str) -> str:
    if mat == "WATER":
        return "water"
    if any(p in mat for p in PLANT) and not mat.endswith("_BLOCK") and "POTTED" not in mat:
        return "plant"
    if mat.endswith("_SLAB"):
        return "slab"
    if mat.endswith("_STAIRS"):
        return "stairs"
    if any(t in mat for t in THIN):
        return "thin"
    return "full"


ROT = {"se": 0, "sw": 1, "nw": 2, "ne": 3}
DIRS = ["north", "east", "south", "west"]


def rot_xz(x, z, k):
    for _ in range(k):
        x, z = -z, x
    return x, z


def rot_dir(d, k):
    if d not in DIRS:
        return d
    return DIRS[(DIRS.index(d) + k) % 4]


def boxes(mat, state, k):
    """Sub-boxes (x0,y0,z0,x1,y1,z1) in unit space for a block in the rotated frame."""
    kd = kind(mat)
    props = dict(kv.split("=") for kv in state.split(",") if "=" in kv)
    if kd == "slab":
        t = props.get("type", "bottom")
        return [(0, 0.5, 0, 1, 1, 1)] if t == "top" else ([(0, 0, 0, 1, 1, 1)] if t == "double" else [(0, 0, 0, 1, 0.5, 1)])
    if kd == "stairs":
        top = props.get("half") == "top"
        f = rot_dir(props.get("facing", "north"), k)
        base = (0, 0.5, 0, 1, 1, 1) if top else (0, 0, 0, 1, 0.5, 1)
        y0, y1 = (0, 0.5) if top else (0.5, 1)
        half = {"north": (0, y0, 0, 1, y1, 0.5), "south": (0, y0, 0.5, 1, y1, 1), "east": (0.5, y0, 0, 1, y1, 1),
                "west": (0, y0, 0, 0.5, y1, 1)}[f]
        return [base, half]
    if kd == "thin":
        if "CARPET" in mat or "PRESSURE" in mat:
            return [(0, 0, 0, 1, 0.07, 1)]
        if "TRAPDOOR" in mat:
            if props.get("open") == "true":
                f = rot_dir(props.get("facing", "north"), k)
                return [{"north": (0, 0, 0.8, 1, 1, 1), "south": (0, 0, 0, 1, 1, 0.2), "east": (0, 0, 0, 0.2, 1, 1),
                         "west": (0.8, 0, 0, 1, 1, 1)}[f]]
            return [(0, 0.8, 0, 1, 1, 1)] if props.get("half") == "top" else [(0, 0, 0, 1, 0.2, 1)]
        if "LANTERN" in mat or "POT" in mat or "CANDLE" in mat or "CAMPFIRE" in mat or "BELL" in mat:
            return [(0.3, 0, 0.3, 0.7, 0.55, 0.7)]
        bx = [(0.375, 0, 0.375, 0.625, 1, 0.625)]
        for d, b in (("north", (0.4, 0.2, 0, 0.6, 0.9, 0.4)), ("south", (0.4, 0.2, 0.6, 0.6, 0.9, 1)),
                     ("east", (0.6, 0.2, 0.4, 1, 0.9, 0.6)), ("west", (0, 0.2, 0.4, 0.4, 0.9, 0.6))):
            v = props.get(d)
            if v in ("true", "low", "tall"):
                rb = b
                rd = rot_dir(d, k)
                rb = {"north": (0.4, 0.2, 0, 0.6, 0.9, 0.4), "south": (0.4, 0.2, 0.6, 0.6, 0.9, 1),
                      "east": (0.6, 0.2, 0.4, 1, 0.9, 0.6), "west": (0, 0.2, 0.4, 0.4, 0.9, 0.6)}[rd]
                bx.append(rb)
        return bx
    return [(0, 0, 0, 1, 1, 1)]


def avg(im: Image.Image | None, fallback=(255, 0, 255)):
    if im is None:
        return fallback
    px = [p for p in (im.get_flattened_data() if hasattr(im, "get_flattened_data") else im.getdata()) if p[3] > 40]
    if not px:
        return fallback
    return tuple(sum(c[i] for c in px) // len(px) for i in range(3))


def render_iso(blocks, tex: Tex, view: str, scale: int, out: str, sun=True):
    k = ROT[view]
    S = scale
    cx, sy = S * math.cos(math.radians(30)), S * 0.5
    rb = {}
    for (x, y, z), v in blocks.items():
        rx, rz = rot_xz(x, z, k)
        rb[(rx, y, rz)] = v
    solid = {p for p, v in rb.items() if kind(v[0]) == "full" and not any(g in v[0] for g in GLASSY) and "LEAVES" not in v[0]}
    vis = []
    for p, v in rb.items():
        x, y, z = p
        if p in solid and (x + 1, y, z) in solid and (x, y + 1, z) in solid and (x, y, z + 1) in solid:
            continue
        vis.append((x + y + z, y, p, v))
    vis.sort()
    xs = [p[0] for p in rb] or [0]
    zs = [p[2] for p in rb] or [0]
    ys = [p[1] for p in rb] or [0]

    def proj(x, y, z):
        return ((x - z) * cx, (x + z) * sy - y * S)

    corners = [proj(x, y, z) for x in (min(xs), max(xs) + 1) for z in (min(zs), max(zs) + 1) for y in (min(ys), max(ys) + 1)]
    minx = min(c[0] for c in corners) - 4
    miny = min(c[1] for c in corners) - 4
    W = int(max(c[0] for c in corners) - minx + 8)
    H = int(max(c[1] for c in corners) - miny + 8)
    img = Image.new("RGB", (W, H), (178, 204, 236))
    d = ImageDraw.Draw(img, "RGBA")
    col_cache = {}

    def color(mat, face):
        key = (mat, face)
        if key not in col_cache:
            name = tex.resolve(mat, face)
            col_cache[key] = avg(tex.image(name) if name else None)
        return col_cache[key]

    for _, _, (x, y, z), (mat, state) in vis:
        kd = kind(mat)
        if kd == "plant":
            name = tex.resolve(mat, "side") or tex.resolve(mat.replace("TALL_", "SHORT_"), "side")
            c = avg(tex.image(name)) if name else (90, 160, 60)
            px, py = proj(x + 0.5, y + 0.6, z + 0.5)
            r = S * 0.35
            d.polygon([(px - r - minx, py - miny), (px - minx, py - r - miny), (px + r - minx, py - miny), (px - minx, py + r * 0.6 - miny)],
                      fill=c + (255,))
            continue
        alpha = 150 if any(g in mat for g in GLASSY) or kd == "water" else 255
        for (x0, y0, z0, x1, y1, z1) in boxes(mat, state, k):
            top = color(mat, "top")
            side = color(mat, "side")
            faces = [
                ([(x + x0, y + y1, z + z0), (x + x1, y + y1, z + z0), (x + x1, y + y1, z + z1), (x + x0, y + y1, z + z1)], top, 1.0),
                ([(x + x1, y + y0, z + z0), (x + x1, y + y1, z + z0), (x + x1, y + y1, z + z1), (x + x1, y + y0, z + z1)], side, 0.78),
                ([(x + x0, y + y0, z + z1), (x + x1, y + y0, z + z1), (x + x1, y + y1, z + z1), (x + x0, y + y1, z + z1)], side, 0.62),
            ]
            for pts, c, sh in faces:
                if kd == "water" and sh < 1:
                    continue
                poly = [(proj(*p)[0] - minx, proj(*p)[1] - miny) for p in pts]
                emis = any(e in mat for e in ("LANTERN", "FROGLIGHT", "GLOWSTONE", "SEA_LANTERN", "TORCH", "LIT", "CAMPFIRE", "BULB"))
                f = 1.0 if emis else sh
                d.polygon(poly, fill=(int(c[0] * f), int(c[1] * f), int(c[2] * f), alpha))
    img.save(out)
    return img


def render_ortho(blocks, tex: Tex, angle: float, scale: int, out: str):
    """Elevation looking along compass angle (degrees, 0 = looking east... use the statue's facing + 180 for front)."""
    a = math.radians(angle)
    fx, fz = math.cos(a), math.sin(a)          # view direction (camera looks along this)
    rx, rz = -fz, fx                           # screen right
    S = scale
    pts = []
    for (x, y, z), (mat, state) in blocks.items():
        depth = (x + 0.5) * fx + (z + 0.5) * fz
        u = (x + 0.5) * rx + (z + 0.5) * rz
        pts.append((-depth, u, y, mat, state))
    pts.sort()
    us = [p[1] for p in pts]
    ys = [p[2] for p in pts]
    W = int((max(us) - min(us) + 3) * S)
    H = int((max(ys) - min(ys) + 3) * S)
    img = Image.new("RGB", (W, H), (178, 204, 236))
    d = ImageDraw.Draw(img)
    dmin = min(p[0] for p in pts)
    dmax = max(p[0] for p in pts)
    for nd, u, y, mat, state in pts:
        name = tex.resolve(mat, "side")
        c = avg(tex.image(name)) if name else (255, 0, 255)
        kd = kind(mat)
        fog = 0.25 * (nd - dmin) / max(1, dmax - dmin)
        c = tuple(int(ch * (1 - fog) + 205 * fog) for ch in c)
        px = (u - min(us) + 1) * S
        py = (max(ys) - y + 1) * S
        h = S * (0.5 if kd == "slab" else 1)
        w = S * (0.35 if kd in ("thin", "plant") else 1)
        d.rectangle([px - w / 2, py + (S - h) if "type=bottom" in state or kd != "slab" else py, px + w / 2, py + S],
                    fill=c)
    img.save(out)


def render_map(cells, terrain, tex, scale, out):
    xs = [k[0] for k in terrain] + [k[0] for k in cells]
    zs = [k[1] for k in terrain] + [k[2] for k in cells]
    x0, x1, z0, z1 = min(xs), max(xs), min(zs), max(zs)
    img = Image.new("RGB", ((x1 - x0 + 1) * scale, (z1 - z0 + 1) * scale), (0, 0, 0))
    d = ImageDraw.Draw(img)
    tops = {}
    for (x, y, z), (mat, st) in cells.items():
        if mat in ("AIR", "LIGHT", "CAVE_AIR"):
            continue
        if (x, z) not in tops or y > tops[(x, z)][0]:
            tops[(x, z)] = (y, mat)
    for (x, z), (top, water, road, rock) in terrain.items():
        n = terrain.get((x - 1, z - 1))
        shade = 0 if n is None else max(-1, min(1, (top - n[0]) / 2))
        if water > top + 1:
            c = (50, 110, 200) if water - top < 3 else (30, 70, 160)
        elif road:
            c = (150, 120, 80) if road == 1 else (170, 150, 110)
        elif rock > 0.6:
            c = (130, 130, 130)
        else:
            g = 110 + int((top - 60) * 3)
            c = (70, max(60, min(220, g)), 50)
        c = tuple(max(0, min(255, int(v * (1 + 0.25 * shade)))) for v in c)
        if (x, z) in tops:
            name = tex.resolve(tops[(x, z)][1], "top")
            c = avg(tex.image(name)) if name else (255, 0, 255)
        if x % 10 == 0 or z % 10 == 0:
            c = tuple(int(v * 0.8) for v in c)
        d.rectangle([(x - x0) * scale, (z - z0) * scale, (x - x0 + 1) * scale - 1, (z - z0 + 1) * scale - 1], fill=c)
    img.save(out)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("dump")
    ap.add_argument("--iso", choices=list(ROT))
    ap.add_argument("--ortho", type=float)
    ap.add_argument("--map", action="store_true", help="top-down map: height shading, roads, water, plan cells, 10-block grid")
    ap.add_argument("--scale", type=int, default=8)
    ap.add_argument("--crop", help="x0,z0,x1,z1 world box to keep")
    ap.add_argument("--ymin", type=int)
    ap.add_argument("--jar", default="/home/user/mcclient/client.jar")
    ap.add_argument("-o", "--out", required=True)
    a = ap.parse_args()
    cells, terrain, anchors = parse(a.dump)
    if a.crop:
        x0, z0, x1, z1 = map(int, a.crop.split(","))
        cells = {k: v for k, v in cells.items() if x0 <= k[0] <= x1 and z0 <= k[2] <= z1}
        terrain = {k: v for k, v in terrain.items() if x0 <= k[0] <= x1 and z0 <= k[1] <= z1}
    blocks = world(cells, terrain)
    if a.ymin is not None:
        blocks = {k: v for k, v in blocks.items() if k[1] >= a.ymin}
    tex = Tex(a.jar)
    if a.map:
        render_map(cells, terrain, tex, a.scale, a.out)
        print(a.out)
        return
    if a.ortho is not None:
        blocks = {k: v for k, v in blocks.items() if (k in cells) or k[1] >= min(p[1] for p in cells) - 1}
        render_ortho(blocks, tex, a.ortho, a.scale, a.out)
    else:
        render_iso(blocks, tex, a.iso or "se", a.scale, a.out)
    print(a.out, len(cells), "cells", len(blocks), "blocks")


if __name__ == "__main__":
    main()
