#!/usr/bin/env python3
"""Icon review sheets: python3 tools/pack/preview_icons.py [sprite-prefix ...]

Renders every palette sprite under resourcepack/sprites/<prefix> (default: icon, gen:gui) - "gen:<prefix>" renders generator images into
resourcepack/build/previews/icons/<prefix>.png: each sprite x8 on dark and mid backgrounds, plus a
1x strip (x3 upscale) of all sprites inline after vanilla text, the way they appear in lore/chat.
"""
from __future__ import annotations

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
FONT = McFont()
BGS = [(32, 30, 34, 255), (110, 110, 116, 255), (91, 135, 58, 255)]


def sheet(prefix: str, pal: Palette) -> Path:
    sprites = []
    if prefix.startswith("gen:"):
        import build
        ctx = build.run(check=True)
        want = prefix[4:]
        sprites = sorted((k, v) for k, v in ctx.gen_images.items() if k.startswith(want))
    else:
        for f in sorted((RP / "sprites" / prefix).glob("**/*.yml")):
            img, warns = parse_sprite(f, pal)
            for w in warns:
                print("warn:", w)
            sprites.append((f.relative_to(RP / "sprites").with_suffix("").as_posix(), img))
    if not sprites:
        return None
    k = 8 if max(i.width for _, i in sprites) <= 16 else 4
    cell_w = max(max(i.width for _, i in sprites) * k + 12, 120)
    cell_h = max(i.height for _, i in sprites) * k * 1 + 30
    cols = max(1, 1500 // (cell_w * 2))
    rows = (len(sprites) + cols - 1) // cols
    W, H = cols * cell_w * 2, rows * cell_h
    out = Image.new("RGBA", (W, H), (20, 20, 22, 255))
    for n, (name, img) in enumerate(sprites):
        cx, cy = (n % cols) * cell_w * 2, (n // cols) * cell_h
        for b in range(2):
            out.paste(BGS[b], (cx + b * cell_w, cy, cx + (b + 1) * cell_w, cy + cell_h))
            big = img.resize((img.width * k, img.height * k), Image.NEAREST)
            out.alpha_composite(big, (cx + b * cell_w + 6, cy + 4))
        lab = Image.new("RGBA", (cell_w * 2, 10))
        FONT.draw(lab, 0, 0, "/".join(name.split("/")[-2:]) if name.startswith("gui/") else name.split("/")[-1], (237, 230, 214))
        out.alpha_composite(lab, (cx + 6, cy + cell_h - 12))
    # inline 1x strip: "Name: 12" lines with the icon before the text, on three backgrounds
    lines = []
    for name, img in sprites:
        lines.append((name.split("/")[-1], img))
    lw = 230
    per_col = 16
    ncols = (len(lines) + per_col - 1) // per_col
    strip = Image.new("RGBA", (lw * ncols * 3, per_col * 11 + 6), (0, 0, 0, 255))
    for b in range(3):
        for c in range(ncols):
            x0 = (b * ncols + c) * lw
            strip.paste(BGS[b] if b else (24, 20, 18, 255), (x0, 0, x0 + lw, strip.height))
            for r, (name, img) in enumerate(lines[c * per_col:(c + 1) * per_col]):
                y = 3 + r * 11
                # glyph top = text y + 7 - ascent; ascent 7 for 8px, 8 for 9px icons
                asc = img.height - 1
                strip.alpha_composite(img, (x0 + 4, y + 7 - asc))
                FONT.draw(strip, x0 + 4 + img.width + 2, y, f"{name} +12", (237, 230, 214))
    strip = strip.resize((strip.width * 3, strip.height * 3), Image.NEAREST)
    out_dir = RP / "build" / "previews" / "icons"
    out_dir.mkdir(parents=True, exist_ok=True)
    tag = prefix.replace("/", "_").replace(":", "_")
    p1, p2 = out_dir / f"{tag}.png", out_dir / f"{tag}_inline.png"
    out.save(p1)
    strip.save(p2)
    return p1, p2


def main(argv=None):
    args = (argv if argv is not None else sys.argv[1:]) or ["icon", "gen:gui"]
    pal = Palette(RP / "palette.yml")
    for a in args:
        r = sheet(a, pal)
        if r:
            for p in r:
                print(p.relative_to(ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main())
