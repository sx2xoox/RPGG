#!/usr/bin/env python3
"""NPC skin preview sheets (docs/modules/npc_presentation.md §3.7).

    python3 tools/pack/preview_skins.py                 # every skin in resourcepack/npc_skins.yml
    python3 tools/pack/preview_skins.py garon mira      # only these (detail sheets only)
    python3 tools/pack/preview_skins.py --zip resourcepack/build/resona-pack.zip   # read the built pack

Outputs (resourcepack/build/previews/):
    npc_skins.png            every NPC, grouped by region: front, 3/4, side, back at 4 px/texel on a mid
                             background, then a "16 blocks" strip (2 px per texel ~ 58 px tall, grass + sky + night)
    npc_skins/<id>.png       one NPC: front / back / right / left / 3/4 front / 3/4 back at 8 px/texel on dark
                             and mid backgrounds, the 16-block strip, and the raw texture at x8 with the UV net

Geometry: 26.4 PlayerModel (body layer + outer layer inflated 0.5 hat / 0.25 jacket, sleeves, pants;
slim arms 3 px). The head item (hat model) is drawn from the built pack when a skin declares ``hat:``.
Shading is the vanilla entity approximation from preview_armor.py; the real client is the final check.
"""
from __future__ import annotations

import argparse
import io
import sys
import zipfile
from pathlib import Path

import yaml
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
sys.path.insert(0, str(HERE))

import preview_armor as pa  # noqa: E402
from rpack.mock import McFont  # noqa: E402

DECL = ROOT / "resourcepack" / "npc_skins.yml"
TEX = ROOT / "resourcepack" / "textures"
OUT = ROOT / "resourcepack" / "build" / "previews"
ZIP = ROOT / "resourcepack" / "build" / "resona-pack.zip"
FONT = McFont()

REGION_ORDER = ["lumen_harbor", "whispering_fields", "rustwood", "glass_dunes", "hushed_tundra", "ashen_mire",
                "hollow_deep", "fallen_belfry", "training"]
REGION_LABEL = {
    "lumen_harbor": "Lumen Harbor", "whispering_fields": "Whispering Fields", "rustwood": "Rustwood",
    "glass_dunes": "Glass Dunes", "hushed_tundra": "Hushed Tundra", "ashen_mire": "Ashen Mire",
    "hollow_deep": "Hollow Deep", "fallen_belfry": "Fallen Belfry", "training": "Training",
}


def boxes(slim):
    a = 3 if slim else 4
    rx = -7 if slim else -8
    yo = 0  # slim arms sit 0.5 lower in the client; ignored here
    return [
        # name, uv, dims, min corner, inflation
        ("head", (0, 0), (8, 8, 8), (-4, 24, -4), 0.0),
        ("hat", (32, 0), (8, 8, 8), (-4, 24, -4), 0.5),
        ("body", (16, 16), (8, 12, 4), (-4, 12, -2), 0.0),
        ("jacket", (16, 32), (8, 12, 4), (-4, 12, -2), 0.25),
        ("rarm", (40, 16), (a, 12, 4), (rx, 12 + yo, -2), 0.0),
        ("rsleeve", (40, 32), (a, 12, 4), (rx, 12 + yo, -2), 0.25),
        ("larm", (32, 48), (a, 12, 4), (4, 12 + yo, -2), 0.0),
        ("lsleeve", (48, 48), (a, 12, 4), (4, 12 + yo, -2), 0.25),
        ("rleg", (0, 16), (4, 12, 4), (-4, 0, -2), 0.0),
        ("rpants", (0, 32), (4, 12, 4), (-4, 0, -2), 0.25),
        ("lleg", (16, 48), (4, 12, 4), (0, 0, -2), 0.0),
        ("lpants", (0, 48), (4, 12, 4), (0, 0, -2), 0.25),
    ]


def skin_quads(tex, slim, scale=1.0):
    out = []
    for name, uv, dims, mn, infl in boxes(slim):
        tag = "armor" if infl else "skin"
        qs = pa.quads_for(tex, uv, dims, mn, False, infl, tag)
        out += qs
    if scale != 1.0:
        out = [([[c * scale for c in p] for p in q[0]], *q[1:]) for q in out]
    return out


def label(text, color=(237, 230, 214), k=2):
    w = max(1, FONT.width(text) + 1)
    im = Image.new("RGBA", (w, 10), (0, 0, 0, 0))
    FONT.draw(im, 0, 0, text, color)
    return im.resize((im.width * k, im.height * k), Image.NEAREST)


VIEWS = [("front", 0, 0), ("3/4", -35, 10), ("side", -90, 0), ("back", 180, 0)]


def figure(quads, yaw, pitch, S, bg, w=22, h=40):
    return pa.render(quads, yaw, pitch, S, (w * S, h * S), bg)


class _SourcePack:
    """Hat models/textures straight from resourcepack/ sources, in the built pack's path layout, so the
    preview sheet can never go stale against an old build zip (critic2 #10). Only the paths
    preview_armor._head_model asks for: items/npc/<hat>.json, models/item/npc/<hat>.json,
    textures/item/npc/<hat>.png."""

    def __init__(self):
        self.names = set()
        for m in (ROOT / "resourcepack" / "models" / "npc").glob("*.json"):
            self.names.add(f"assets/resona/items/npc/{m.stem}.json")
            self.names.add(f"assets/resona/models/item/npc/{m.stem}.json")
        for t in (ROOT / "resourcepack" / "textures" / "item" / "npc").glob("*.png"):
            self.names.add(f"assets/resona/textures/item/npc/{t.name}")

    def read(self, path):
        import json
        if path.startswith("assets/resona/items/npc/"):
            stem = path.rsplit("/", 1)[1][:-5]
            return json.dumps({"model": {"type": "minecraft:model",
                                         "model": f"resona:item/npc/{stem}"}}).encode()
        if path.startswith("assets/resona/models/item/npc/"):
            return (ROOT / "resourcepack" / "models" / "npc" / path.rsplit("/", 1)[1]).read_bytes()
        if path.startswith("assets/resona/textures/item/npc/"):
            return (ROOT / "resourcepack" / "textures" / "item" / "npc" / path.rsplit("/", 1)[1]).read_bytes()
        raise KeyError(path)


def _source_getter():
    def get(layer, ident):
        return None
    get.zip = _SourcePack()
    get.names = get.zip.names
    return get


def load_sources(zip_path=None):
    with open(DECL, encoding="utf-8") as f:
        decl = yaml.safe_load(f) or {}
    skins = decl.get("skins") or {}
    get = None
    z = None
    if zip_path and Path(zip_path).exists():
        z = zipfile.ZipFile(zip_path)
        get, _ = pa.load_pack(z.filename)
    else:
        # skins and hats from sources: a stale build zip must not make the sheet stale
        get = _source_getter()
    out = {}
    for ident, d in skins.items():
        if zip_path and z is not None:
            p = f"assets/resona/textures/entity/npc/{ident}.png"
            if p not in z.namelist():
                continue
            img = Image.open(io.BytesIO(z.read(p))).convert("RGBA")
        else:
            src = TEX / d["src"]
            if not src.exists():
                continue
            img = Image.open(src).convert("RGBA")
        out[ident] = (img, d)
    return out, get


def all_quads(ident, img, d, get):
    q = skin_quads(img, d.get("model") == "slim")
    hat = d.get("hat")
    if hat and get is not None:
        hq = pa.head_quads(get, hat)
        if hq:
            q = q + hq
    return q


def overview(sources, get, path):
    S = 4
    groups = {}
    for ident, (img, d) in sources.items():
        groups.setdefault(d.get("region", "training"), []).append(ident)
    rows = []
    for region in REGION_ORDER + sorted(set(groups) - set(REGION_ORDER)):
        if region not in groups:
            continue
        cells = []
        for ident in groups[region]:
            img, d = sources[ident]
            q = all_quads(ident, img, d, get)
            bg = (112, 112, 118, 255)
            fig = Image.new("RGBA", (len(VIEWS) * 18 * S, 42 * S), bg)
            for i, (_, yaw, pitch) in enumerate(VIEWS):
                fig.alpha_composite(figure(q, yaw, pitch, S, bg, w=18, h=42), (i * 18 * S, 0))
            # 16-block strip: 2 px per texel
            small = []
            for sbg in ((91, 135, 58, 255), (150, 190, 240, 255), (24, 26, 40, 255)):
                for _, yaw, pitch in (VIEWS[0], VIEWS[3]):
                    small.append(figure(q, yaw, pitch, 1, sbg, w=18, h=36))
            sw = sum(s.width for s in small)
            strip = Image.new("RGBA", (sw, small[0].height), (0, 0, 0, 255))
            x = 0
            for s in small:
                strip.alpha_composite(s, (x, 0))
                x += s.width
            lab = label(f"{ident}  ({d.get('kind', '')}, {d.get('model')})")
            cw = max(fig.width, strip.width + 8, lab.width) + 12
            cell = Image.new("RGBA", (cw, fig.height + lab.height + 10), (40, 38, 44, 255))
            cell.alpha_composite(lab, (4, 2))
            cell.alpha_composite(fig, (4, lab.height + 6))
            cell.alpha_composite(strip, (fig.width + 8, lab.height + 6 + fig.height - strip.height))
            cell = Image.new("RGBA", (fig.width + strip.width + 16, fig.height + lab.height + 10), (40, 38, 44, 255))
            cell.alpha_composite(lab, (4, 2))
            cell.alpha_composite(fig, (4, lab.height + 6))
            cell.alpha_composite(strip, (fig.width + 10, lab.height + 6 + fig.height - strip.height))
            cells.append(cell)
        per_row = 3
        title = label(REGION_LABEL.get(region, region), (242, 196, 109), 3)
        lines = [cells[i:i + per_row] for i in range(0, len(cells), per_row)]
        for n, line in enumerate(lines):
            w = sum(c.width for c in line) + 8 * (len(line) + 1)
            h = max(c.height for c in line) + 8 + (title.height + 8 if n == 0 else 0)
            row = Image.new("RGBA", (w, h), (24, 22, 26, 255))
            y = 4
            if n == 0:
                row.alpha_composite(title, (8, 4))
                y += title.height + 8
            x = 8
            for c in line:
                row.alpha_composite(c, (x, y))
                x += c.width + 8
            rows.append(row)
    W = max(r.width for r in rows)
    H = sum(r.height for r in rows)
    sheet = Image.new("RGBA", (W, H), (24, 22, 26, 255))
    y = 0
    for r in rows:
        sheet.alpha_composite(r, (0, y))
        y += r.height
    path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(path)
    return sheet.size


def detail(ident, img, d, get, path):
    q = all_quads(ident, img, d, get)
    S = 8
    views = [("front", 0, 0), ("back", 180, 0), ("right", -90, 0), ("left", 90, 0), ("3/4 front", -32, 14),
             ("3/4 back", 148, 14)]
    rows = []
    for bg in ((30, 28, 32, 255), (112, 112, 118, 255)):
        row = Image.new("RGBA", (20 * S * len(views), 42 * S), bg)
        for i, (_, yaw, pitch) in enumerate(views):
            row.alpha_composite(figure(q, yaw, pitch, S, bg, w=20, h=42), (i * 20 * S, 0))
        rows.append(row)
    small = []
    for sbg in ((91, 135, 58, 255), (150, 190, 240, 255), (24, 26, 40, 255)):
        for _, yaw, pitch in views[:4]:
            small.append(figure(q, yaw, pitch, 2, sbg, w=20, h=40))
    strip = Image.new("RGBA", (sum(s.width for s in small), small[0].height), (0, 0, 0, 255))
    x = 0
    for s in small:
        strip.alpha_composite(s, (x, 0))
        x += s.width
    net = pa.net_overlay(img)
    W = max(rows[0].width, strip.width, net.width)
    H = sum(r.height for r in rows) + strip.height + net.height + 24
    out = Image.new("RGBA", (W, H), (18, 16, 18, 255))
    y = 0
    for r in rows:
        out.alpha_composite(r, (0, y))
        y += r.height
    out.alpha_composite(strip, (0, y + 4))
    y += strip.height + 12
    out.alpha_composite(net, (0, y))
    path.parent.mkdir(parents=True, exist_ok=True)
    out.save(path)


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("ids", nargs="*")
    ap.add_argument("--zip", help="read skins from a built pack zip instead of resourcepack/textures")
    ap.add_argument("--no-detail", action="store_true")
    args = ap.parse_args(argv)
    sources, get = load_sources(args.zip)
    if args.ids:
        sources = {k: v for k, v in sources.items() if k in args.ids}
    if not args.ids:
        size = overview(sources, get, OUT / "npc_skins.png")
        print(f"npc_skins.png {size[0]}x{size[1]} ({len(sources)} skins)")
    if not args.no_detail:
        for ident, (img, d) in sources.items():
            detail(ident, img, d, get, OUT / "npc_skins" / f"{ident}.png")
        print(f"detail sheets: {len(sources)} -> {OUT / 'npc_skins'}")


if __name__ == "__main__":
    main()
