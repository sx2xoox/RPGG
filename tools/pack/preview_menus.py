#!/usr/bin/env python3
"""Menu background / UI icon review sheets: python3 tools/pack/preview_menus.py [names...]

Runs the full pack pipeline in memory (like preview.py) and renders, into
resourcepack/build/previews/menus/:

  <name>.png            the background composited exactly like the client draws it: vanilla
                        generic_54 underneath (proves full coverage), the glyph, the white title at
                        (8, 6), the vanilla #404040 "Inventory" label, sample items in the slots the
                        layout declares as item/button slots, x3
  screen_gui1.png       three menus on a 1280x720 screen at GUI scale 1, and screen_gui2.png at scale 2
  sheet_all.png         every background side by side, x2

Sample item art is read from the local vanilla client assets for the mock only (never packed).
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from PIL import Image, ImageFilter  # noqa: E402

import build  # noqa: E402
from gen import menus  # noqa: E402
from rpack.mock import VANILLA, McFont  # noqa: E402

FONT = McFont()
SAMPLE_ITEMS = ["iron_sword", "bow", "golden_apple", "diamond", "book", "emerald", "iron_helmet", "potion",
                "blaze_rod", "amethyst_shard", "compass", "map", "bread", "ender_pearl", "gold_ingot", "paper"]


def item_tex(name):
    p = VANILLA / "textures/item" / f"{name}.png"
    if p.exists():
        im = Image.open(p).convert("RGBA")
        return im.crop((0, 0, 16, 16))
    return None


def compose(bg: Image.Image, title: str, filled: list[int], gui_items: dict | None = None,
            hover: int | None = None, label="Inventory") -> Image.Image:
    rows = (bg.height - 113) // 18
    h = 114 + rows * 18
    out = Image.new("RGBA", (176, max(h, bg.height)), (0, 0, 0, 0))
    van = Image.open(VANILLA / "textures/gui/container/generic_54.png").convert("RGBA")
    out.alpha_composite(van.crop((0, 0, 176, rows * 18 + 17)), (0, 0))
    out.alpha_composite(van.crop((0, 126, 176, 222)), (0, rows * 18 + 17))
    out.alpha_composite(bg, (0, 0))
    FONT.draw(out, 8, 6, title, (255, 255, 255), shadow=False)
    FONT.draw(out, 8, h - 94, label, (64, 64, 64), shadow=False)
    items = [t for t in (item_tex(n) for n in SAMPLE_ITEMS) if t]
    for k, i in enumerate(filled):
        x, y = menus.slot_xy(i)
        tex = (gui_items or {}).get(i) or (items[k % len(items)] if items else None)
        if tex is not None:
            out.alpha_composite(tex, (x + 1, y + 1))
    # a few player-inventory items + hotbar
    for k in range(5):
        x, y = 8 + 18 * k, rows * 18 + 31 + 58
        if items:
            out.alpha_composite(items[(k + 3) % len(items)], (x, y))
    if hover is not None:
        x, y = menus.slot_xy(hover)
        hl = Image.new("RGBA", (16, 16), (255, 255, 255, 128))
        out.alpha_composite(hl, (x + 1, y + 1))
    return out


def screen(menus_list, scale: int, size=(1280, 720)) -> Image.Image:
    """Full screen at a GUI scale: blurred, darkened world + the menus centred side by side."""
    W, H = size
    gw, gh = W // scale, H // scale
    world = Image.new("RGBA", (gw, gh), (121, 166, 255, 255))
    world.paste((91, 135, 58, 255), (0, gh * 3 // 5, gw, gh))
    world.paste((110, 80, 52, 255), (0, gh * 4 // 5, gw, gh))
    world = world.filter(ImageFilter.GaussianBlur(3))
    world.alpha_composite(Image.new("RGBA", (gw, gh), (16, 16, 16, 150)))
    total = sum(m.width for m in menus_list) + 8 * (len(menus_list) - 1)
    x = (gw - total) // 2
    for m in menus_list:
        world.alpha_composite(m, (x, max(0, (gh - m.height) // 2)))
        x += m.width + 8
    return world.resize((gw * scale, gh * scale), Image.NEAREST)


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("names", nargs="*")
    args = ap.parse_args(argv)
    ctx = build.run(check=True)
    for i in ctx.issues:
        print(f"{i.level}: {i.msg}")
    out = ctx.rp / "build" / "previews" / "menus"
    out.mkdir(parents=True, exist_ok=True)
    gui = {}
    for path, img in ctx.images.items():
        if path.startswith("assets/resona/textures/item/gui/"):
            gui[path[len("assets/resona/textures/item/"):-4]] = img
    done = []
    for name, spec in menus.LAYOUTS.items():
        if args.names and name not in args.names:
            continue
        bg = ctx.gen_images.get(f"menu/{name}")
        if bg is None:
            continue
        gi = {}
        filled = []
        for slot, kind in (spec.get("slots") or {}).items():
            if kind.startswith("button:"):
                model = kind[len("button:"):]
                if model in gui:
                    gi[slot] = gui[model]
                    filled.append(slot)
            elif kind == "item":
                filled.append(slot)
        filled.sort()
        im = compose(bg, spec.get("mock_title", name.replace("_", " ").title()), filled, gi,
                     hover=spec.get("mock_hover"))
        im.resize((im.width * 3, im.height * 3), Image.NEAREST).save(out / f"{name}.png")
        done.append((name, im))
    if done and not args.names:
        sheet_w = 8 + sum(im.width + 8 for _, im in done[:8])
        rows = [done[i:i + 8] for i in range(0, len(done), 8)]
        sheet_h = 8 + sum(max(im.height for _, im in r) + 8 for r in rows)
        sheet = Image.new("RGBA", (sheet_w, sheet_h), (40, 38, 42, 255))
        y = 8
        for r in rows:
            x = 8
            for _, im in r:
                sheet.alpha_composite(im, (x, y))
                x += im.width + 8
            y += max(im.height for _, im in r) + 8
        sheet.resize((sheet.width * 2, sheet.height * 2), Image.NEAREST).save(out / "sheet_all.png")
    pick = [im for n, im in done if n in ("equipment", "main", "generic_3")] or [im for _, im in done[:3]]
    if pick:
        screen(pick, 1).save(out / "screen_gui1.png")
        screen(pick[:2] if len(pick) > 2 else pick, 2, (1280, 720)).save(out / "screen_gui2.png")
    for n, _ in done:
        print(out.relative_to(ctx.root) / f"{n}.png")
    return 0


if __name__ == "__main__":
    sys.exit(main())
