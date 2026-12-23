#!/usr/bin/env python3
"""Paints the client mod's textures (client-mod/src/main/resources/assets/resona_client/textures) from the pack's
palette and painters, so the minimap and the server's world map share their icons. Run after changing either."""
from pathlib import Path
import io
import sys
import zipfile

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen import mapbook as mb  # noqa: E402
from gen.screens import chamfer, frame_corners, mk, paint_frame  # noqa: E402
from rpack.palette import Palette  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "client-mod/src/main/resources/assets/resona_client"
OUT = RES / "textures/map"
WINDOW, RIM = 84, 6          # Minimap.WINDOW, Minimap.RIM


def frame(pal):
    n = WINDOW + 2 * RIM
    p = mk(n, n, pal)
    paint_frame(p, chamfer(np.ones((n, n), dtype=bool)))
    a, b = RIM, RIM + WINDOW - 1
    p.rect(a - 2, a - 2, b + 2, b + 2, "gold.1")
    p.hline(a - 2, b + 2, a - 2, "gold.3")
    p.vline(a - 2, a - 2, b + 2, "gold.3")
    p.rect(a - 1, a - 1, b + 1, b + 1, "ink.0")
    p.a[a:b + 1, a:b + 1] = 0
    frame_corners(p, n, n, arm=12)
    # the window's own corners are cut, so the map does not end in hard points
    for i in range(3):
        for j in range(3 - i):
            for x, y in ((a + j, a + i), (b - j, a + i), (a + j, b - i), (b - j, b - i)):
                p.px(x, y, "gold.1" if i + j == 2 else "ink.1")
    # north mark: a gold tab in the upper rim
    c = n // 2
    p.rect(c - 5, 0, c + 4, 9, "ink.0")
    p.rect(c - 4, 1, c + 3, 8, "ink.2")
    p.hline(c - 4, c + 3, 1, "gold.4")
    for y, row in enumerate(("#..#", "##.#", "#.##", "#..#", "#..#")):
        for x, ch in enumerate(row):
            if ch == "#":
                p.px(c - 2 + x, 3 + y, "gold.5")
    return p.image()


def main():
    pal = Palette(ROOT / "resourcepack/palette.yml")
    OUT.mkdir(parents=True, exist_ok=True)
    frame(pal).save(OUT / "frame.png")
    mb.self_arrow(pal, 0).save(OUT / "self.png")
    for name, (rows, keys) in mb.PINS.items():
        mb.grid_image(pal, rows, keys).save(OUT / f"{name}.png")
    with zipfile.ZipFile(ROOT / "resourcepack/build/resona-pack.zip") as z:
        for m in mb.MARKERS:
            img = Image.open(io.BytesIO(z.read(f"assets/resona/textures/font/hud/hud/compass/{m}.png"))).convert("RGBA")
            img.crop(img.getbbox()).save(OUT / f"marker_{m}.png")
        (RES / "icon.png").write_bytes(z.read("pack.png"))
    print(len(list(OUT.glob("*.png"))), "textures", [p.name + str(Image.open(p).size) for p in OUT.glob("*.png")])


if __name__ == "__main__":
    main()
