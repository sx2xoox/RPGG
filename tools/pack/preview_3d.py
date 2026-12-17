#!/usr/bin/env python3
"""Offline preview of voxel-style Blockbench item models (weapons batch A legendaries).

    python3 tools/pack/preview_3d.py weapon/first_toll weapon/glass_tear_pulling_2 ...

Rebuilds a coloured voxel grid from each model (every element is an axis-aligned box whose south face
maps 1:1 onto its texture cells, as voxel.py writes them) and draws it three ways: front, a 3/4 oblique
view from the upper left, and edge-on from the east - enough to judge silhouette, thickness and how the
parts stand off each other before checking in the real client. Writes
resourcepack/build/previews/weapons/3d_<name>.png.
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
RP = ROOT / "resourcepack"
sys.path.insert(0, str(Path(__file__).resolve().parent))
from rpack.palette import Palette  # noqa: E402
from rpack.sprite import parse_sprite  # noqa: E402

CELL = 0.5


def texture(model_id):
    name = model_id.split("/")[-1].split("_pulling_")[0]
    img, _ = parse_sprite(RP / "sprites" / "item" / "weapon" / f"{name}_3d.yml", Palette(RP / "palette.yml"))
    return img.convert("RGBA")


def voxels(doc, tex):
    tw, th = doc["texture_size"]
    vox = {}
    for e in doc["elements"]:
        (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
        u0, v0, u1, v1 = e["faces"]["south"]["uv"]
        nx = max(1, round((x1 - x0) / CELL))
        ny = max(1, round((y1 - y0) / CELL))
        for i in range(nx):
            for j in range(ny):
                px = int((u0 + (u1 - u0) * (i + 0.5) / nx) * tw / 16)
                py = int((v0 + (v1 - v0) * (j + 0.5) / ny) * th / 16)
                col = tex.getpixel((min(px, tex.width - 1), min(py, tex.height - 1)))
                if col[3] == 0:
                    continue
                gx = math.floor(x0 / CELL + 1e-3) + i
                gy = math.floor(y0 / CELL + 1e-3) + ny - 1 - j
                k0 = math.floor(z0 / CELL + 1e-3)
                for k in range(k0, k0 + max(1, round((z1 - z0) / CELL))):
                    vox[(gx, gy, k)] = col[:3]
    return vox


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def draw(vox, view, S=6):
    """view: front | oblique | east. Returns an RGBA image."""
    if view == "front":
        proj = lambda x, y, z: (x * S, -y * S)                         # noqa: E731
        order = sorted(vox, key=lambda p: p[2])
    elif view == "east":
        proj = lambda x, y, z: (-z * S, -y * S)                        # noqa: E731
        order = sorted(vox, key=lambda p: p[0])
    else:
        proj = lambda x, y, z: (x * S + z * S * 0.5, -y * S + z * S * 0.35)   # noqa: E731
        order = sorted(vox, key=lambda p: (p[2], -p[0], p[1]))
    pts = [proj(*p) for p in vox]
    minx = min(p[0] for p in pts) - 2 * S
    miny = min(p[1] for p in pts) - 2 * S
    maxx = max(p[0] for p in pts) + 3 * S
    maxy = max(p[1] for p in pts) + 3 * S
    im = Image.new("RGBA", (int(maxx - minx), int(maxy - miny)), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)

    def P(x, y, z):
        a, b = proj(x, y, z)
        return (a - minx, b - miny)
    for (x, y, z) in order:
        c = vox[(x, y, z)]
        if view == "front":
            d.rectangle([P(x, y + 1, z), (P(x + 1, y, z)[0] - 1, P(x + 1, y, z)[1] - 1)], fill=c)
        elif view == "east":
            d.polygon([P(x, y, z), P(x, y + 1, z), P(x, y + 1, z + 1), P(x, y, z + 1)], fill=shade(c, 0.8))
        else:
            if (x - 1, y, z) not in vox:   # west side
                d.polygon([P(x, y, z), P(x, y + 1, z), P(x, y + 1, z + 1), P(x, y, z + 1)], fill=shade(c, 0.72))
            if (x, y + 1, z) not in vox:   # top
                d.polygon([P(x, y + 1, z), P(x + 1, y + 1, z), P(x + 1, y + 1, z + 1), P(x, y + 1, z + 1)],
                          fill=shade(c, 1.12))
            if (x, y, z + 1) not in vox:   # south (front)
                d.polygon([P(x, y, z + 1), P(x + 1, y, z + 1), P(x + 1, y + 1, z + 1), P(x, y + 1, z + 1)], fill=c)
    return im


def main(argv=None):
    ids = (argv or sys.argv[1:])
    out = RP / "build" / "previews" / "weapons"
    out.mkdir(parents=True, exist_ok=True)
    for mid in ids:
        doc = json.loads((RP / "models" / f"{mid}.json").read_text())
        vox = voxels(doc, texture(mid))
        views = [draw(vox, v) for v in ("front", "oblique", "east")]
        W = sum(v.width for v in views) + 16 * (len(views) + 1)
        H = max(v.height for v in views) + 32
        sheet = Image.new("RGBA", (W, H), (36, 34, 38, 255))
        x = 16
        for v in views:
            sheet.alpha_composite(v, (x, 16))
            x += v.width + 16
        path = out / f"3d_{mid.split('/')[-1]}.png"
        sheet.save(path)
        print(path.relative_to(ROOT))


if __name__ == "__main__":
    main()
