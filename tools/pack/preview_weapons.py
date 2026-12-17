#!/usr/bin/env python3
"""Review sheets for hand-held weapon sprites: python3 tools/pack/preview_weapons.py [PREFIX ...]

Renders every resourcepack/sprites/item/<PREFIX>*.yml (default: weapon/) to
resourcepack/build/previews/weapons/<tag>.png:
  - x8 on dark and mid backgrounds side by side (pixel inspection),
  - x1 / x2 / x3 inside a vanilla-sized 18px inventory slot on the ink hotbar colour and on a
    snow-white and grass background (silhouette check at real size),
  - optional --grid N: columns per row.
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from PIL import Image  # noqa: E402

from rpack.mock import McFont  # noqa: E402
from rpack.palette import Palette  # noqa: E402
from rpack.sprite import parse_sprite  # noqa: E402

ROOT = HERE.parent.parent
RP = ROOT / "resourcepack"
BGS = [(32, 30, 34, 255), (110, 110, 116, 255)]
SLOT_BGS = [(36, 29, 25, 255), (236, 240, 245, 255), (91, 135, 58, 255)]
FONT = McFont()


def label(text, scale=2, color=(237, 230, 214)):
    w = max(1, FONT.width(text) + 1)
    im = Image.new("RGBA", (w, 10), (0, 0, 0, 0))
    FONT.draw(im, 0, 0, text, color)
    return im.resize((w * scale, 10 * scale), Image.NEAREST)


def cell(name, img):
    k = 8
    big = img.resize((img.width * k, img.height * k), Image.NEAREST)
    pad = 6
    small_w = sum((18 * s + 3) * len(SLOT_BGS) + 6 for s in (1, 2, 3))
    W = max(big.width * 2 + pad * 3, small_w + pad * 2)
    small_h = 18 * 3 + 6
    lab = label(name)
    H = big.height + pad * 2 + small_h + lab.height + 6
    c = Image.new("RGBA", (max(W, lab.width + 8), H), (20, 18, 20, 255))
    for i, bg in enumerate(BGS):
        x = pad + i * (big.width + pad)
        c.paste(bg, (x, pad, x + big.width, pad + big.height))
        c.alpha_composite(big, (x, pad))
    y = pad * 2 + big.height
    x = pad
    for s in (1, 2, 3):
        for bg in SLOT_BGS:
            sz = 18 * s
            c.paste(bg, (x, y, x + sz, y + sz))
            im = img.resize((img.width * s, img.height * s), Image.NEAREST) if s > 1 else img
            c.alpha_composite(im, (x + s, y + s))
            x += sz + 3
        x += 6
    c.alpha_composite(lab, (pad, y + small_h + 2))
    return c


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("prefix", nargs="*", default=["weapon/"])
    ap.add_argument("--cols", type=int, default=4)
    ap.add_argument("--tag", default=None)
    a = ap.parse_args(argv)
    pal = Palette(RP / "palette.yml")
    files = []
    for pre in a.prefix:
        base = RP / "sprites" / "item"
        files += sorted(p for p in base.glob("**/*.yml") if p.relative_to(base).as_posix().startswith(pre))
    if not files:
        print("no sprites")
        return 1
    cells = []
    for p in files:
        img, warns = parse_sprite(p, pal)
        for w in warns:
            print("warning:", w)
        cells.append(cell(p.relative_to(RP / "sprites" / "item").with_suffix("").as_posix(), img))
    cols = a.cols
    cw = max(c.width for c in cells)
    ch = max(c.height for c in cells)
    rows = (len(cells) + cols - 1) // cols
    sheet = Image.new("RGBA", (cw * cols, ch * rows), (20, 18, 20, 255))
    for i, c in enumerate(cells):
        sheet.alpha_composite(c, ((i % cols) * cw, (i // cols) * ch))
    out = RP / "build" / "previews" / "weapons"
    out.mkdir(parents=True, exist_ok=True)
    tag = a.tag or "_".join(x.strip("/").replace("/", "_") for x in a.prefix)
    path = out / f"{tag}.png"
    sheet.save(path)
    print(path.relative_to(ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main())
