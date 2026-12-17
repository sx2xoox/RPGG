"""Palette-indexed text sprites (resourcepack/sprites/**/*.yml).

Format::

    # optional comment lines
    keys:                 # one character -> palette reference
      o: ink.1
      g: gold.3
      G: gold.4@200       # alpha suffix allowed
    pixels: |
      ..oooo..
      .ogGGgo.
    scale: 1              # optional integer nearest-neighbour upscale on export

'.' and ' ' are always transparent. Every row must have the same length. The sprite id is the
path below resourcepack/sprites without extension, e.g. ``icon/currency/gold``.
"""
from __future__ import annotations

from pathlib import Path

import numpy as np
import yaml
from PIL import Image

from .palette import Palette, PaletteError

TRANSPARENT = {".", " "}


class SpriteError(ValueError):
    pass


def parse_sprite(path: Path, palette: Palette) -> tuple[Image.Image, list[str]]:
    """Returns (RGBA image, warnings)."""
    warnings: list[str] = []
    with open(path, encoding="utf-8") as f:
        data = yaml.safe_load(f) or {}
    keys = data.get("keys") or {}
    rows_src = data.get("pixels")
    if not isinstance(rows_src, str):
        raise SpriteError(f"{path}: 'pixels' block missing")
    rows = [r.rstrip("\n") for r in rows_src.split("\n")]
    while rows and rows[-1].strip() == "":
        rows.pop()
    if not rows:
        raise SpriteError(f"{path}: empty sprite")
    width = max(len(r) for r in rows)   # shorter rows are padded with transparency (trimmed trailing '.')
    colors = {}
    for k, ref in keys.items():
        k = str(k)
        if len(k) != 1 or k in TRANSPARENT:
            raise SpriteError(f"{path}: key '{k}' must be a single non-transparent character")
        try:
            colors[k] = palette.rgba(str(ref))
        except PaletteError as e:
            raise SpriteError(f"{path}: {e}") from None
        if not palette.contains(colors[k]):
            warnings.append(f"{path}: key '{k}' color {ref} is outside the master palette")
    arr = np.zeros((len(rows), width, 4), dtype=np.uint8)
    used = set()
    for y, row in enumerate(rows):
        row = row.ljust(width)
        for x, ch in enumerate(row):
            if ch in TRANSPARENT:
                continue
            if ch not in colors:
                raise SpriteError(f"{path}: row {y + 1} col {x + 1}: undefined key '{ch}'")
            arr[y, x] = colors[ch]
            used.add(ch)
    unused = set(colors) - used
    if unused:
        warnings.append(f"{path}: unused keys {sorted(unused)}")
    img = Image.fromarray(arr, "RGBA")
    size = data.get("size")
    if size:
        w, h = (int(v) for v in (size if isinstance(size, list) else str(size).lower().split("x")))
        if (w, h) != img.size:
            raise SpriteError(f"{path}: declared size {w}x{h} but pixels are {img.size[0]}x{img.size[1]}")
    scale = int(data.get("scale", 1))
    if scale > 1:
        img = img.resize((img.width * scale, img.height * scale), Image.NEAREST)
    return img, warnings
