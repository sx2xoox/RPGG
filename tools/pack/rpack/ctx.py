"""Build context shared by every pipeline stage.

All outputs are collected in memory (``files``: zip path -> bytes) so that ``--check`` can run
the complete pipeline without touching the working tree, and so the zip is deterministic.
"""
from __future__ import annotations

import io
import json
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np
from PIL import Image

from .palette import Palette
from .sprite import SpriteError, parse_sprite

NS = "resona"


@dataclass
class Issue:
    level: str  # "error" | "warn"
    msg: str


def png_bytes(img: Image.Image) -> bytes:
    """Deterministic PNG encoding (no timestamps / text chunks)."""
    img = img.convert("RGBA")
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def json_bytes(obj) -> bytes:
    return (json.dumps(obj, indent=2, ensure_ascii=True, sort_keys=False) + "\n").encode("utf-8")


@dataclass
class BuildContext:
    root: Path                      # repository root
    palette: Palette = None
    files: dict = field(default_factory=dict)          # zip path -> bytes
    images: dict = field(default_factory=dict)         # zip path -> PIL image (for previews/validation)
    gen_images: dict = field(default_factory=dict)     # generator image id -> PIL image
    sprites: dict = field(default_factory=dict)        # sprite id -> PIL image (lazy)
    used_sprites: set = field(default_factory=set)
    used_textures: set = field(default_factory=set)    # resourcepack/textures relative paths
    used_gen: set = field(default_factory=set)
    issues: list = field(default_factory=list)
    manifest: dict = field(default_factory=dict)
    glyphs: dict = field(default_factory=dict)         # name -> glyph record (for glyphs.json)
    previews: dict = field(default_factory=dict)       # preview group -> list of (label, image, meta)
    gen_glyphs: list = field(default_factory=list)     # glyph declarations made by generators (glyphs/*.yml format)
    gen_sheets: list = field(default_factory=list)     # fonts.build_row_sheet specs
    gen_resources: dict = field(default_factory=dict)  # plugin resource path -> JSON object
    palette_exempt: set = field(default_factory=set)   # zip paths exempt from palette check

    @property
    def rp(self) -> Path:
        return self.root / "resourcepack"

    def error(self, msg: str):
        self.issues.append(Issue("error", msg))

    def warn(self, msg: str):
        self.issues.append(Issue("warn", msg))

    # ------------------------------------------------------------------ outputs
    def put_bytes(self, path: str, data: bytes):
        if path in self.files:
            self.error(f"output written twice: {path}")
        self.files[path] = data

    def put_json(self, path: str, obj):
        self.put_bytes(path, json_bytes(obj))

    def put_png(self, path: str, img: Image.Image, mcmeta: dict | None = None, palette_check: bool = True):
        img = img.convert("RGBA")
        self.put_bytes(path, png_bytes(img))
        self.images[path] = img
        if not palette_check:
            self.palette_exempt.add(path)
        if mcmeta is not None:
            self.put_json(path + ".mcmeta", mcmeta)

    def texture_path(self, ns: str, rel: str) -> str:
        return f"assets/{ns}/textures/{rel}.png"

    # ------------------------------------------------------------------ sources
    def sprite(self, sprite_id: str) -> Image.Image:
        if sprite_id not in self.sprites:
            path = self.rp / "sprites" / (sprite_id + ".yml")
            if not path.exists():
                raise SpriteError(f"sprite '{sprite_id}' not found ({path.relative_to(self.root)})")
            img, warns = parse_sprite(path, self.palette)
            for w in warns:
                self.warn(w)
            self.sprites[sprite_id] = img
        self.used_sprites.add(sprite_id)
        return self.sprites[sprite_id]

    def resolve_image(self, spec, where: str) -> Image.Image | None:
        """Resolves an image source spec: {sprite: id} | {png: rel} | {gen: id} | "sprite:id" shorthand."""
        if isinstance(spec, str):
            if ":" not in spec:
                self.error(f"{where}: image source '{spec}' needs a prefix (sprite:, png:, gen:)")
                return None
            kind, _, val = spec.partition(":")
            spec = {kind: val}
        if isinstance(spec, dict):
            spec = {k: v for k, v in spec.items() if k != "mask"}
        if not isinstance(spec, dict) or len(spec) != 1:
            self.error(f"{where}: image source must have exactly one of sprite/png/gen")
            return None
        (kind, val), = spec.items()
        try:
            if kind == "sprite":
                return self.sprite(val)
            if kind == "png":
                path = self.rp / "textures" / val
                if not path.exists():
                    self.error(f"{where}: missing texture resourcepack/textures/{val}")
                    return None
                self.used_textures.add(val)
                return Image.open(path).convert("RGBA")
            if kind == "gen":
                if val not in self.gen_images:
                    self.error(f"{where}: generator image '{val}' was not produced by any tools/pack/gen module")
                    return None
                self.used_gen.add(val)
                return self.gen_images[val]
        except (SpriteError, OSError) as e:
            self.error(f"{where}: {e}")
            return None
        self.error(f"{where}: unknown image source kind '{kind}'")
        return None

    def add_preview(self, group: str, label: str, img: Image.Image, **meta):
        self.previews.setdefault(group, []).append((label, img, meta))

    def offpalette_pixels(self, img: Image.Image) -> int:
        arr = np.asarray(img.convert("RGBA"))
        mask = arr[..., 3] > 0
        if not mask.any():
            return 0
        rgb = arr[mask][:, :3]
        uniq = np.unique(rgb, axis=0)
        bad = [tuple(c) for c in uniq if tuple(int(v) for v in c) not in self.palette.rgb_set]
        return len(bad)
