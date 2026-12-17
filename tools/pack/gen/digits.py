"""HUD digit font: hand-placed 3x5 masks with a baked 1 px ink outline (5x7 cells).

Fill is a two-tone near-white (top rows ui.3 / parch.5, bottom row ui.2) so that tinting the glyph
(Glyph.component(TextColor)) keeps a subtle top-lit gradient while the outline stays dark - legible
on sky, snow, lava or night without a text shadow. Exposed as generator images ``digits/<name>``
and declared as glyphs ``font.digits.<name>`` in resourcepack/glyphs/digits.yml.
"""
from __future__ import annotations

import numpy as np

from .draw import Canvas

MASKS = {
    "0": ["###", "#.#", "#.#", "#.#", "###"],
    "1": [".#.", "##.", ".#.", ".#.", "###"],
    "2": ["###", "..#", "###", "#..", "###"],
    "3": ["###", "..#", ".##", "..#", "###"],
    "4": ["#.#", "#.#", "###", "..#", "..#"],
    "5": ["###", "#..", "###", "..#", "###"],
    "6": ["###", "#..", "###", "#.#", "###"],
    "7": ["###", "..#", "..#", ".#.", ".#."],
    "8": ["###", "#.#", "###", "#.#", "###"],
    "9": ["###", "#.#", "###", "..#", "###"],
    "slash": ["..#", "..#", ".#.", "#..", "#.."],
    "plus": ["...", ".#.", "###", ".#.", "..."],
    "minus": ["...", "...", "###", "...", "..."],
    "percent": ["#.#", "..#", ".#.", "#..", "#.#"],
    "dot": [".", ".", ".", ".", "#"],
    "comma": [".", ".", ".", "#", "#"],
    "colon": [".", "#", ".", "#", "."],
    "x": ["...", "#.#", ".#.", "#.#", "..."],
    "k": ["#..", "#.#", "##.", "#.#", "#.#"],
    "m": ["#.#", "###", "###", "#.#", "#.#"],
}

FILL = ["parch.5", "parch.5", "ui.3", "ui.3", "ui.2"]   # per mask row, top-lit


def render(mask_rows: list[str], pal) -> "Image":
    m = np.array([[c == "#" for c in r] for r in mask_rows])
    h, w = m.shape
    cv = Canvas(w + 2, h + 2, pal)
    pad = np.pad(m, 1)
    for y in range(h + 2):
        for x in range(w + 2):
            if pad[y, x]:
                continue
            if pad[max(0, y - 1):y + 2, max(0, x - 1):x + 2].any():
                cv.px(x, y, "ink.1")
    for y in range(h):
        for x in range(w):
            if m[y, x]:
                cv.px(x + 1, y + 1, FILL[y])
    return cv.image()


def generate(ctx):
    for name, rows in MASKS.items():
        ctx.gen_images[f"digits/{name}"] = render(rows, ctx.palette)
