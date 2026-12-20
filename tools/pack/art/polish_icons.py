#!/usr/bin/env python3
"""Authoring script for the GUI models the plugin asks for but the pack lacked (docs/ART.md "빠진 아트 보충"):
character-sheet stat tiles ``gui/stat/*``, tutorial buttons ``gui/tutorial/*``, rift gate / leaderboard buttons
``gui/rift/*`` and the cosmetic shop choice ``gui/shop``.

    python3 tools/pack/art/polish_icons.py            # writes sprites + resourcepack/items/polish_icons.yml + previews
    python3 tools/pack/art/polish_icons.py --preview  # previews only (resourcepack/build/previews/polish/)

Object icons like misc_menu_buttons.py (no enamel plate: the plates belong to gui/feature/* navigation). Hand-drawn
16x16 palette-indexed rows, '.' empty, the 1 px ink.1 outline is added automatically (misc_items.outline), keys in
``noline`` never spawn an outline. Light from the top-left; ramps are written lit -> dark. Each stat tile repeats the
motif of its inline ``icon.stat.*`` glyph at tile size so the sheet and the chat read as one set.
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(ROOT / "tools" / "pack"))

from misc_items import Icon, render  # noqa: E402

SPRITES = ROOT / "resourcepack" / "sprites" / "item" / "polish"
ITEMS = ROOT / "resourcepack" / "items" / "polish_icons.yml"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "polish"

PARCH = {"P": "parch.5", "p": "parch.4", "q": "parch.3", "r": "parch.2", "l": "parch.1"}
GOLD = {"G": "gold.5", "g": "gold.4", "d": "gold.3", "D": "gold.2", "k": "gold.1"}
STEEL = {"W": "steel.3", "S": "steel.2", "s": "steel.1", "z": "steel.0"}
RED = {"A": "hp.2", "B": "hp.1", "C": "hp.0"}
CYAN = {"E": "cyan.4", "e": "cyan.3", "f": "cyan.2", "F": "cyan.1"}
VIO = {"V": "vio.4", "v": "vio.3", "u": "vio.2", "U": "vio.1"}
WOOD = {"w": "wood.3", "x": "wood.2", "y": "wood.1"}


class PIcon(Icon):
    @property
    def sprite(self):
        return "item/polish/" + self.id[4:]


def pad(rows):
    rows = list(rows) + [""] * (16 - len(rows))
    assert len(rows) == 16, rows
    out = []
    for r in rows:
        assert len(r) <= 16, r
        out.append(r.ljust(16, "."))
    return out


def icons():
    out = []

    def add(mid, rows, keys, note, **kw):
        out.append(PIcon("gui/" + mid, pad(rows), keys, note, **kw))

    import polish_icons_stat
    import polish_icons_tutorial
    import polish_icons_rift
    import polish_icons_missing
    for mod in (polish_icons_stat, polish_icons_tutorial, polish_icons_rift, polish_icons_missing):
        mod.icons(add, globals())

    add("shop", [
        "",
        ".AAPPAAPPAAPPAA.",
        "AAPPAAPPAAPPAAPP",
        "BBqqBBqqBBqqBBqq",
        ".B.q.B.q.B.q.B..",
        "..x..........x..",
        "..x...dddd...x..",
        "..x..dGggDk..x..",
        "..x..dgkkDk..x..",
        "..x..dgDDDk..x..",
        "..x...kkkk...x..",
        "wwwwwwwwwwwwwwww",
        "wxxxxxxxxxxxxxxy",
        ".y............y.",
    ], dict(RED, **PARCH, **GOLD, **WOOD),
        "Shop: a market stall under a red-and-cream striped awning, a gold coin on display above the counter.")
    return out


def write(icons):
    import shutil
    if SPRITES.exists():
        shutil.rmtree(SPRITES)
    for ic in icons:
        p = ROOT / "resourcepack" / "sprites" / f"{ic.sprite}.yml"
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(ic.yaml().replace("misc_items.py", "polish_icons.py"), encoding="utf-8")
    lines = [
        "# GUI models the plugin referred to but the pack lacked: gui/stat/* (character sheet), gui/tutorial/*,",
        "# gui/rift/* (rift gate, leaderboard), gui/shop (cosmetic shop choice). Sprites: resourcepack/sprites/item/polish/",
        "# (authored with tools/pack/art/polish_icons.py). Flat 16x16.",
        "defaults: {type: generated}",
        "items:",
    ]
    for ic in icons:
        lines.append(f"  {ic.id}: {{texture: {{sprite: {ic.sprite}}}}}")
    lines.append("  # rift gate tier steppers at their limit (dark enamel badge, tools/pack/gen/menus_extra.py)")
    for d in ("up", "down"):
        lines.append(f"  gui/arrow_{d}_disabled: {{texture: {{gen: gui/arrow_{d}_disabled}}}}")
    ITEMS.write_text("\n".join(lines) + "\n", encoding="utf-8")


def previews(icons):
    from PIL import Image, ImageDraw
    from rpack.palette import Palette
    pal = Palette(ROOT / "resourcepack" / "palette.yml")
    PREVIEW.mkdir(parents=True, exist_ok=True)
    groups = {}
    for ic in icons:
        groups.setdefault(ic.id.split("/")[1], []).append(ic)
    outs = []
    for g, ics in groups.items():
        cols = 6
        k = 6
        cw, ch = 16 * k * 2 + 26 + 60, 16 * k + 22
        rows = (len(ics) + cols - 1) // cols
        S = Image.new("RGBA", (cols * cw + 8, rows * ch + 8), (20, 18, 20, 255))
        d = ImageDraw.Draw(S)
        for n, ic in enumerate(ics):
            im = render(ic, pal)
            x0, y0 = 4 + (n % cols) * cw, 4 + (n // cols) * ch
            for j, bg in enumerate(((36, 29, 25, 255), (110, 110, 116, 255))):
                xx = x0 + j * (16 * k + 4)
                S.paste(bg, (xx, y0, xx + 16 * k, y0 + 16 * k))
                S.alpha_composite(im.resize((16 * k, 16 * k), Image.NEAREST), (xx, y0))
            # in-slot sizes x1/x2/x3 on the menu well floor (ink.2)
            xx = x0 + 2 * (16 * k + 4)
            for s, yy in ((1, y0), (2, y0 + 20), (3, y0 + 54)):
                S.paste(pal.rgba("ink.2"), (xx, yy, xx + 18 * s, yy + 18 * s))
                S.alpha_composite(im.resize((16 * s, 16 * s), Image.NEAREST), (xx + s, yy + s))
            d.text((x0, y0 + 16 * k + 4), ic.id[4:], fill=(237, 230, 214, 255))
        p = PREVIEW / f"icons_{g}.png"
        S.save(p)
        outs.append(p)
    return outs


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview", action="store_true")
    a = ap.parse_args(argv)
    ics = icons()
    for ic in ics:
        ic.pixels()
    if not a.preview:
        write(ics)
    for p in previews(ics):
        print(p)


if __name__ == "__main__":
    main()
