#!/usr/bin/env python3
"""Review sheet for the appearance & collection bundle: resourcepack/build/previews/diversity_cosmetics.png.

    python3 tools/pack/art/cosmetic_models.py && python3 tools/pack/art/cosmetic_icons.py
    python3 tools/pack/build.py --strict
    python3 tools/pack/art/cosmetic_preview.py

Panels: GUI icons + dye bottles, the four menu backgrounds (from the built pack's glyph sources), worn-armor
dye zones (base, then three dyes multiplied over the <id>_dye mask exactly as the client tints it), and the
pet / mount model renders.
"""
from __future__ import annotations

import io
import sys
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(ROOT / "tools" / "pack"))

PREV = ROOT / "resourcepack" / "build" / "previews"
PACK = ROOT / "resourcepack" / "build" / "resona-pack.zip"
DYE_IDS = ["fields_robe", "belfry_light", "tundra_heavy", "dunes_light", "deep_robe", "mire_heavy"]
DYE_COLS = [(0x41, 0x5a, 0x92), (0xad, 0x21, 0x4c), (0x58, 0x72, 0x45)]   # indigo, rose, moss


def dye_panel():
    from PIL import Image, ImageChops
    z = zipfile.ZipFile(PACK)
    im = lambda p: Image.open(io.BytesIO(z.read(p))).convert("RGBA")
    k = 4
    cells = []
    for i in DYE_IDS:
        base = im(f"assets/resona/textures/entity/equipment/humanoid/{i}.png")
        ov = im(f"assets/resona/textures/entity/equipment/humanoid/{i}_dye.png")
        row = [base]
        for c in DYE_COLS:
            m = ImageChops.multiply(ov, Image.new("RGBA", ov.size, c + (255,)))
            m.putalpha(ov.getchannel("A"))
            t = base.copy()
            t.alpha_composite(m)
            row.append(t)
        cells.append(row)
    w, h = cells[0][0].size
    out = Image.new("RGBA", (4 * (w * k + 8), len(cells) * (h * k + 8)), (0, 0, 0, 0))
    for r, row in enumerate(cells):
        for c, t in enumerate(row):
            out.alpha_composite(t.resize((w * k, h * k), Image.NEAREST), (c * (w * k + 8), r * (h * k + 8)))
    return out


def menus_panel():
    from PIL import Image
    from rpack.palette import Palette
    from gen import cosmetic_menus, menus
    pal = Palette(str(ROOT / "resourcepack" / "palette.yml"))
    ims = [menus.build_layout(n, pal) for n in cosmetic_menus.NAMES]
    k = 2
    out = Image.new("RGBA", (len(ims) * (176 * k + 12), ims[0].height * k), (0, 0, 0, 0))
    for n, i in enumerate(ims):
        out.alpha_composite(i.resize((i.width * k, i.height * k), Image.NEAREST), (n * (176 * k + 12), 0))
    return out


def main():
    from PIL import Image, ImageDraw
    panels = [("GUI icons and dye bottles", Image.open(PREV / "cosmetics" / "icons.png").convert("RGBA")),
              ("Menu backgrounds: collection, wardrobe, companions, exchange", menus_panel()),
              ("Dye zones: base, indigo, rose, moss", dye_panel()),
              ("Pets (frame a, frame b, side, back)", Image.open(PREV / "cosmetics" / "models_pets.png").convert("RGBA")),
              ("Mounts (idle, a, b, side, back)", Image.open(PREV / "cosmetics" / "models_mounts.png").convert("RGBA"))]
    left = panels[:3]
    right = panels[3:]
    colw = lambda ps: max(p.width for _, p in ps)
    colh = lambda ps: sum(p.height + 28 for _, p in ps)
    W = colw(left) + colw(right) + 48
    H = max(colh(left), colh(right)) + 24
    sheet = Image.new("RGBA", (W, H), (28, 25, 24, 255))
    dr = ImageDraw.Draw(sheet)
    for x0, ps in ((12, left), (colw(left) + 36, right)):
        y = 12
        for title, p in ps:
            dr.text((x0, y), title, fill=(230, 200, 120, 255))
            sheet.alpha_composite(p, (x0, y + 16))
            y += p.height + 28
    out = PREV / "diversity_cosmetics.png"
    sheet.save(out)
    print(out, sheet.size)


if __name__ == "__main__":
    main()
