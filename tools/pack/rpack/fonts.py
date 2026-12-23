"""Fonts: resona:space (spacing) and bitmap glyph fonts declared in resourcepack/glyphs/*.yml.

Glyph declaration file::

    font: hud                     # -> font id resona:hud (assets/resona/font/hud.json)
    defaults: {ascent: 7}         # optional per-file defaults (ascent, height)
    variants:                     # optional, applied to every glyph in the file
      row2: {shift: 10}           #   copy rendered 10 px lower  -> font resona:hud_row2, name "<name>@row2"
      top: {ascent: 40}           #   or absolute ascent
    glyphs:
      hud.hp.frame:
        sprite: hud/hp_frame      # or png: hud/hp_frame.png  /  gen: hud.hp.frame
        ascent: -20
        height: 9                 # optional, default = image height (glyph is scaled by height/imageHeight)
                                  # ascent may exceed height: the build pads the bitmap with transparent
                                  # rows (client rule: ascent <= height <= 256)
        variants: {low: {shift: 20}}   # optional per-glyph variants (merged over file variants)

Code points are assigned per font in sorted-name order from U+E000 (then plane-15 PUA U+F0000),
deliberately avoiding U+F000..U+FFFF which the space font owns. Variant fonts reuse the base
glyph's code point. Advance width follows the client (BitmapProvider):
``advance = floor(0.5 + actualWidth * height / imageHeight) + 1`` where actualWidth is the index of
the right-most column containing a non-transparent pixel, plus one.
"""
from __future__ import annotations

import math
import re

import numpy as np
import yaml
from PIL import Image

from .ctx import NS, BuildContext

SPACE_RIGHT_BASE = 0xF000   # U+F000 + n -> advance +n   (n = 1..1024)  keep in sync with Space.java
SPACE_LEFT_BASE = 0xF800    # U+F800 + n -> advance -n
SPACE_MAX = 1024
RIGHT_TO_LEFT = "\u202e"      # invisible here; the world map page starts with it (gg.resona.zone.map.MapPage)

NAME_RE = re.compile(r"^[a-z0-9_]+(\.[a-z0-9_]+)*$")
FONT_RE = re.compile(r"^[a-z0-9_]+$")
VARIANT_RE = re.compile(r"^[a-z0-9_]+$")
RESERVED_FONTS = {"space"}


def codepoint_seq():
    for cp in range(0xE000, 0xF000):
        yield cp
    for cp in range(0xF0000, 0xFFFFE):
        yield cp


def _check_space_java(ctx: BuildContext):
    """Space.java (plugin) and this font must agree on bases and range."""
    java = ctx.root / "plugin/src/main/java/gg/resona/core/text/Space.java"
    if not java.exists():
        ctx.warn("Space.java not found; cannot cross-check the space font")
        return
    src = java.read_text(encoding="utf-8")
    want = {"0xF800": SPACE_LEFT_BASE, "0xF000": SPACE_RIGHT_BASE}
    for lit, val in want.items():
        if lit not in src:
            ctx.error(f"Space.java no longer uses base {lit}; update tools/pack/rpack/fonts.py to match")
    m = re.search(r"MAX\s*=\s*(\d+)", src)
    if not m or int(m.group(1)) != SPACE_MAX:
        ctx.error(f"Space.java MAX differs from SPACE_MAX={SPACE_MAX}")


def build_space_font(ctx: BuildContext):
    _check_space_java(ctx)
    advances = {}
    for n in range(1, SPACE_MAX + 1):
        advances[chr(SPACE_RIGHT_BASE + n)] = n
    for n in range(1, SPACE_MAX + 1):
        advances[chr(SPACE_LEFT_BASE + n)] = -n
    advances[RIGHT_TO_LEFT] = 0
    ctx.put_json(f"assets/{NS}/font/space.json", {"providers": [{"type": "space", "advances": advances}]})
    ctx.manifest["space"] = {"font": f"{NS}:space", "right_base": "U+F000", "left_base": "U+F800", "max": SPACE_MAX}


def actual_width(img) -> int:
    a = np.asarray(img.convert("RGBA"))[..., 3]
    cols = np.where(a.any(axis=0))[0]
    return int(cols[-1]) + 1 if len(cols) else 0


def advance_for(img, height: int) -> int:
    scale = height / img.height
    return int(math.floor(0.5 + actual_width(img) * scale)) + 1


def _variant_ascent(base_ascent: int, spec, where, ctx) -> int | None:
    if isinstance(spec, int):
        return spec
    if isinstance(spec, dict):
        if "ascent" in spec:
            return int(spec["ascent"])
        if "shift" in spec:
            return base_ascent - int(spec["shift"])
    ctx.error(f"{where}: variant must be an int ascent or {{ascent: N}} / {{shift: N}}")
    return None


def build_row_sheet(ctx: BuildContext, sheet: dict, font_providers: dict, glyph_records: dict, seen_names: dict):
    """Small glyphs that may stand on any of many rows (world map pins): one shared cell sheet and one font per
    row, ``resona:<font>_y<top>`` with ascent ``origin - top``, instead of one bitmap per glyph and row.
    ``sheet``: {font, origin, tops, cell, glyphs: {name: generator image id}}. The glyph record names the font of the first row."""
    font, origin, cell = sheet["font"], sheet["origin"], sheet["cell"]
    glyphs = {name: ctx.resolve_image({"gen": gen}, f"{font}: {name}") for name, gen in sheet["glyphs"].items()}
    if None in glyphs.values():
        return
    names = sorted(glyphs)
    cols = 12
    names_by_row = [names[i:i + cols] for i in range(0, len(names), cols)]
    if len(names) % cols:
        ctx.error(f"{font}: a row sheet needs a multiple of {cols} glyphs, got {len(names)}")
        return
    seq = codepoint_seq()
    chars = [chr(next(seq)) for _ in names]
    for name, ch in zip(names, chars):
        img = glyphs[name]
        if img.width > cell or img.height > cell:
            ctx.error(f"{font}: {name} is {img.width}x{img.height}, larger than the {cell} px cell")
            return
        if not NAME_RE.match(name) or name in seen_names:
            ctx.error(f"{font}: bad or duplicate glyph name {name}")
            return
        seen_names[name] = font
        glyph_records[name] = {"font": f"{NS}:{font}_y{sheet['tops'][0]}", "char": ch,
                               "width": advance_for(img, img.height), "height": img.height, "ascent": origin - sheet["tops"][0]}
        ctx.add_preview(font, name, img, font=f"{NS}:{font}", cp=f"U+{ord(ch):04X}", width=img.width + 1,
                        ascent=origin, height=img.height)
    for top in sheet["tops"]:
        ascent = origin - top
        height = max(cell, ascent)                     # client rule: ascent <= height
        rel = f"font/{font}/row_{height}"
        path = ctx.texture_path(NS, rel)
        if path not in ctx.files:
            im = Image.new("RGBA", (cell * cols, height * len(names_by_row)), (0, 0, 0, 0))
            for j, row in enumerate(names_by_row):
                for i, name in enumerate(row):
                    im.paste(glyphs[name], (i * cell, j * height))
            ctx.put_png(path, im)
        font_providers[f"{font}_y{top}"] = [(ord(chars[0]), {
            "type": "bitmap", "file": f"{NS}:{rel}.png", "ascent": ascent, "height": height, 
            "chars": ["".join(chars[i:i + cols]) for i in range(0, len(chars), cols)]})]


def build_glyph_fonts(ctx: BuildContext):
    decl_dir = ctx.rp / "glyphs"
    fonts: dict[str, dict] = {}          # font -> name -> record
    seen_names: dict[str, str] = {}
    docs = []
    for path in sorted(decl_dir.glob("*.yml")):
        with open(path, encoding="utf-8") as f:
            docs.append((path.relative_to(ctx.root), yaml.safe_load(f) or {}))
    docs += [(f"generated:{d.get('font')}", d) for d in ctx.gen_glyphs]      # same format, declared by a generator
    for rel, data in docs:
        font = data.get("font")
        if not font or not FONT_RE.match(str(font)) or font in RESERVED_FONTS:
            ctx.error(f"{rel}: invalid or reserved font id '{font}'")
            continue
        defaults = data.get("defaults") or {}
        file_variants = data.get("variants") or {}
        for name, g in (data.get("glyphs") or {}).items():
            where = f"{rel}: {name}"
            if not NAME_RE.match(name):
                ctx.error(f"{where}: glyph names are lower-case dotted identifiers ([a-z0-9_.])")
                continue
            if name in seen_names:
                ctx.error(f"{where}: duplicate glyph name (also in {seen_names[name]})")
                continue
            seen_names[name] = str(rel)
            g = dict(g or {})
            src = {k: g[k] for k in ("sprite", "png", "gen") if k in g}
            img = ctx.resolve_image(src, where)
            if img is None:
                continue
            height = int(g.get("height", defaults.get("height", img.height)))
            if "ascent" not in g and "ascent" not in defaults:
                ctx.error(f"{where}: ascent is required")
                continue
            ascent = int(g.get("ascent", defaults.get("ascent")))
            variants = dict(file_variants)
            variants.update(g.get("variants") or {})
            fonts.setdefault(font, {})[name] = {
                "img": img, "height": height, "ascent": ascent, "variants": variants, "where": where,
                "group": g.get("preview_group"),
            }

    font_providers: dict[str, list] = {}
    glyph_records = {}
    for font in sorted(fonts):
        seq = codepoint_seq()
        for name in sorted(fonts[font]):
            rec = fonts[font][name]
            cp = next(seq)
            ch = chr(cp)
            img, height, ascent, where = rec["img"], rec["height"], rec["ascent"], rec["where"]
            if height > 256 or height < 1:
                ctx.error(f"{where}: height {height} outside 1..256")
                continue
            tex_rel = f"font/{font}/{name.replace('.', '/')}"
            tex_path = ctx.texture_path(NS, tex_rel)
            ctx.put_png(tex_path, img)
            adv = advance_for(img, height)
            entries = [(None, font, ascent)]
            for vname, vspec in sorted(rec["variants"].items()):
                if not VARIANT_RE.match(str(vname)):
                    ctx.error(f"{where}: bad variant name '{vname}'")
                    continue
                va = _variant_ascent(ascent, vspec, f"{where}@{vname}", ctx)
                if va is not None:
                    entries.append((vname, f"{font}_{vname}", va))
            for vname, vfont, va in entries:
                gname = name if vname is None else f"{name}@{vname}"
                file_rel, h_eff = tex_rel, height
                if va > height:
                    # The client requires ascent <= height. To raise a glyph further, pad the bitmap with
                    # transparent rows below it, keeping the glyph's scale (height / image height).
                    rows = va * img.height / height
                    if va > 256 or rows != int(rows):
                        ctx.error(f"{where}{'' if vname is None else '@' + vname}: ascent {va} > height {height} "
                                  f"and cannot be padded (needs ascent <= 256 and ascent*imageHeight/height integral)")
                        continue
                    file_rel, h_eff = f"{tex_rel}_pad{va}", va
                    pad_path = ctx.texture_path(NS, file_rel)
                    if pad_path not in ctx.files:
                        padded = Image.new("RGBA", (img.width, int(rows)), (0, 0, 0, 0))
                        padded.paste(img, (0, 0))
                        ctx.put_png(pad_path, padded)
                font_providers.setdefault(vfont, []).append((cp, {
                    "type": "bitmap",
                    "file": f"{NS}:{file_rel}.png",
                    "ascent": va,
                    "height": h_eff,
                    "chars": [ch],
                }))
                glyph_records[gname] = {
                    "font": f"{NS}:{vfont}", "char": ch, "width": adv,
                    "height": height, "ascent": va,
                }
            ctx.add_preview(rec["group"] or ".".join(name.split(".")[:2]), name, img,
                            font=f"{NS}:{font}", cp=f"U+{cp:04X}", width=adv, ascent=ascent, height=height)

    for sheet in ctx.gen_sheets:
        build_row_sheet(ctx, sheet, font_providers, glyph_records, seen_names)
    for vfont, provs in sorted(font_providers.items()):
        provs.sort(key=lambda p: p[0])
        cps = [p[0] for p in provs]
        if len(cps) != len(set(cps)):
            ctx.error(f"font {NS}:{vfont}: duplicate code points")
        ctx.put_json(f"assets/{NS}/font/{vfont}.json", {"providers": [p[1] for p in provs]})


    ctx.glyphs = dict(sorted(glyph_records.items()))
    ctx.manifest["fonts"] = sorted(f"{NS}:{f}" for f in font_providers) + [f"{NS}:space"]
    ctx.manifest["glyphs"] = {k: {"font": v["font"], "codepoint": f"U+{ord(v['char']):04X}", "width": v["width"],
                                  "height": v["height"], "ascent": v["ascent"]} for k, v in ctx.glyphs.items()}


def glyphs_json(ctx: BuildContext) -> dict:
    """Format consumed by gg.resona.core.text.Glyphs: {"glyphs": {name: {font, char, width, ...}}}."""
    return {"glyphs": {k: {"font": v["font"], "char": v["char"], "width": v["width"],
                           "height": v["height"], "ascent": v["ascent"]} for k, v in ctx.glyphs.items()}}
