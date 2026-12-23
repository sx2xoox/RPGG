#!/usr/bin/env python3
"""Renders the world map pages with every pin, name and (optionally) fog, without a client.

    python3 tools/pack/preview_mapbook.py OUT_DIR [--scale 3] [--fog region,region] [view ...]
"""
import argparse
import sys
from pathlib import Path
from types import SimpleNamespace

import yaml
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen import mapbook as mb  # noqa: E402
from rpack.palette import Palette  # noqa: E402


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("out")
    ap.add_argument("--scale", type=int, default=3)
    ap.add_argument("--fog", default="")
    ap.add_argument("views", nargs="*")
    args = ap.parse_args()
    ctx = SimpleNamespace(palette=Palette(mb.ROOT / "resourcepack/palette.yml"), gen_images={}, gen_glyphs=[], gen_sheets=[], gen_resources={})
    mb.generate(ctx)
    g, cfg = ctx.gen_images, mb.views()
    art = ctx.gen_resources["world/map_art.json"]
    win = cfg["window"]
    fog = [f for f in args.fog.split(",") if f]
    pois, stones = {}, {}
    for f in (mb.RES / "content/points_of_interest").glob("*.yml"):
        pois.update(yaml.safe_load(f.read_text(encoding="utf-8")))
    for f in (mb.RES / "content/waystones").glob("*.yml"):
        stones.update(yaml.safe_load(f.read_text(encoding="utf-8")))
    sites = yaml.safe_load((mb.RES / "world/layout.yml").read_text(encoding="utf-8"))["sites"]
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    for vid in args.views or cfg["views"]:
        view = cfg["views"][vid]
        im = Image.new("RGBA", (cfg["panel"]["w"], cfg["panel"]["h"]))
        half = cfg["panel"]["w"] // 2
        im.alpha_composite(g[f"map/page/{vid}_l"], (0, 0))
        im.alpha_composite(g[f"map/page/{vid}_r"], (half, 0))

        def put(name, x, z, dy=0, anchor="c"):
            px, py = mb.to_px(view, win, x, z)
            i = g[name]
            if not (6 <= px <= win["w"] - 6 and 6 <= py <= win["h"] - 6):
                return
            im.alpha_composite(i, (max(0, round(win["x"] + px - i.width / 2)), round(win["y"] + py - i.height / 2 + dy)))
        words = []
        for rid in fog:
            for p in art["fog"][vid].get(rid, []):
                im.alpha_composite(g[p["glyph"].replace(".", "/")], (p["x"], p["y"]))
        if vid != "world":
            for p in pois.values():
                if p["zone"] == vid:
                    put("map/pin/" + ("secret" if p.get("hidden") else "landmark"), *p["location"][:2])
            for s in sites:
                if s["kind"] == "arena" and s["region"] == vid:
                    put("map/pin/lair", *s["at"][:2])
            for s in stones.values():
                if s["zone"] == vid or vid == "whispering_fields" and s["zone"] == "lumen_harbor":
                    put("map/pin/waystone", *s["location"][:2])
        for s in sites + [{"kind": "town", "id": "lumen_harbor", "at": [0, 0], "region": "whispering_fields"}]:
            if s["kind"] == "town" and (vid == "world" or s["region"] == vid):
                put("map/pin/town", *s["at"][:2])
                if vid != "world":
                    words += art["town"][s["id"]]["parts"]
        if vid == "world":
            for rid, v in cfg["views"].items():
                if "label" in v and rid not in fog:
                    words += art["name"][rid]["parts"]
        put("map/self/3", *(view["center"]))
        t = g[f"map/title/{vid}"]
        im.alpha_composite(t, (win["x"] + 3, win["y"] + 3))
        for k, tid in enumerate(cfg["views"]):
            i = g[f"map/tab/{tid}" + ("_on" if tid == vid else "_locked" if tid in fog else "")]
            im.alpha_composite(i.resize((21, 21), Image.NEAREST) if i.width > 60 else i, (6, 9 + 22 * k))
        n = args.scale
        im = im.resize((im.width * n, im.height * n), Image.NEAREST)
        for p in words + art["title"][vid]:                    # nearest texel, as the client samples fonts
            i = g[p["glyph"].replace(".", "/")]
            im.alpha_composite(i.resize((i.width * n // mb.FINE, i.height * n // mb.FINE), Image.NEAREST), (p["x"] * n, p["y"] * n))
        im.save(out / f"{vid}.png")


main()
