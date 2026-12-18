"""Dye zones for worn armor (docs/modules/diversity_cosmetics.md §6).

For every equipment asset listed in resourcepack/equipment/dye_zones.yml the build writes a second,
grayscale layer ``<id>_dye`` holding only the pixels painted with the listed palette ramps (the cloth or
leather of that armor), and appends it to the asset as ``{"dyeable": {}}``. A dyeable layer without
``color_when_undyed`` is not drawn while the item has no ``dyed_color``, so undyed armor looks exactly as
authored; with a dye the zone is redrawn as ``gray * dye colour``. The gray keeps the ramp's shading:
ramp index 0 (darkest) maps to GRAY_LO, the lightest entry to 255.

``<id>__cantor`` variants use the zones of their base id unless listed themselves.

An entry is a ramp list (both layers) or ``{body: [...], legs: [...]}`` when the coat and the trousers are cut
from different cloth: one ramp per layer keeps the authored two-tone contrast instead of flattening it.
"""
from __future__ import annotations

import yaml

GRAY_LO = 96


def load(ctx) -> dict[str, list[str]]:
    path = ctx.rp / "equipment" / "dye_zones.yml"
    if not path.exists():
        return {}
    data = yaml.safe_load(path.read_text(encoding="utf-8")) or {}
    out = {}
    for ident, ramps in (data.get("dye_zones") or {}).items():
        if isinstance(ramps, dict):
            out[str(ident)] = {k: [str(r) for r in ([v] if isinstance(v, str) else v or [])] for k, v in ramps.items()}
            continue
        if isinstance(ramps, str):
            ramps = [ramps]
        out[str(ident)] = [str(r) for r in ramps]
    return out


LAYER_KEYS = {"humanoid": "body", "humanoid_leggings": "legs"}


def for_layer(zones, layer_key: str):
    """Ramps of one equipment layer (``humanoid`` -> body, ``humanoid_leggings`` -> legs), or None."""
    if zones is None:
        return None
    if isinstance(zones, dict):
        return zones.get(LAYER_KEYS.get(layer_key, layer_key)) or None
    return zones


def zones_for(table: dict[str, list[str]], ident: str):
    if ident in table:
        return table[ident]
    base = ident.split("__", 1)[0]
    return table.get(base)


def _ramp(pal, name):
    cols = []
    while True:
        try:
            cols.append(pal.rgba(f"{name}.{len(cols)}")[:3])
        except Exception:
            return cols


def overlay(ctx, img, ramps, where):
    """Grayscale dye layer for ``img`` (RGBA), or None when no pixel uses the ramps."""
    from PIL import Image
    lut = {}
    for name in ramps:
        cols = _ramp(ctx.palette, name)
        if not cols:
            ctx.error(f"{where}: dye zone ramp '{name}' is not in palette.yml")
            continue
        n = len(cols)
        for i, c in enumerate(cols):
            g = 255 if n == 1 else round(GRAY_LO + (255 - GRAY_LO) * i / (n - 1))
            lut.setdefault(c, g)
    src = img.convert("RGBA")
    out = Image.new("RGBA", src.size, (0, 0, 0, 0))
    hits = 0
    px, po = src.load(), out.load()
    for y in range(src.height):
        for x in range(src.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            v = lut.get((r, g, b))
            if v is not None:
                po[x, y] = (v, v, v, a)
                hits += 1
    return out if hits else None
