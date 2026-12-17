"""Post-build validation over the in-memory output tree."""
from __future__ import annotations

import json
import re
from pathlib import Path

from .ctx import NS, BuildContext

VANILLA_ASSETS = Path("/home/user/mcclient/assets/assets")
TEX_REF = re.compile(r"^(?:([a-z0-9_.-]+):)?([a-z0-9_./-]+)$")


def _tex_exists(ctx: BuildContext, ref: str) -> bool:
    m = TEX_REF.match(ref)
    if not m:
        return False
    ns = m.group(1) or "minecraft"
    path = f"assets/{ns}/textures/{m.group(2)}.png"
    if path in ctx.files:
        return True
    if ns == "minecraft" and VANILLA_ASSETS.exists():
        return (VANILLA_ASSETS / "minecraft" / "textures" / f"{m.group(2)}.png").exists()
    return ns == "minecraft"  # cannot verify without vanilla assets


def _model_exists(ctx: BuildContext, ref: str) -> bool:
    ns, _, path = ref.partition(":") if ":" in ref else ("minecraft", "", ref)
    if f"assets/{ns}/models/{path}.json" in ctx.files:
        return True
    if ns == "minecraft" and VANILLA_ASSETS.exists():
        return (VANILLA_ASSETS / "minecraft" / "models" / f"{path}.json").exists()
    return ns == "minecraft"


def _definition_models(node):
    """Every model reference inside an item-definition tree (model / condition / select / range_dispatch)."""
    if isinstance(node, dict):
        if node.get("type") in ("minecraft:model", "model") and isinstance(node.get("model"), str):
            yield node["model"]
        for k, v in node.items():
            if k != "model" or not isinstance(v, str):
                yield from _definition_models(v)
    elif isinstance(node, list):
        for v in node:
            yield from _definition_models(v)


def validate(ctx: BuildContext):
    # 1. every JSON output parses; collect parsed objects
    parsed = {}
    for path, data in ctx.files.items():
        if path.endswith(".json") or path.endswith(".mcmeta"):
            try:
                parsed[path] = json.loads(data.decode("utf-8"))
            except (UnicodeDecodeError, json.JSONDecodeError) as e:
                ctx.error(f"{path}: invalid JSON ({e})")

    # 2. pack.mcmeta / pack.png present
    for req in ("pack.mcmeta", "pack.png"):
        if req not in ctx.files:
            ctx.error(f"missing {req}")
    meta = parsed.get("pack.mcmeta", {}).get("pack", {})
    if not ("min_format" in meta and "max_format" in meta):
        ctx.error("pack.mcmeta: pack.min_format and pack.max_format are required for 26.x clients")

    # 3. font providers reference existing textures; ascent/height constraints
    for path, obj in parsed.items():
        if not re.match(r"^assets/[^/]+/font/.+\.json$", path):
            continue
        for i, p in enumerate(obj.get("providers", [])):
            if p.get("type") == "bitmap":
                f = p.get("file", "")
                ns, _, rel = f.partition(":")
                if f"assets/{ns}/textures/{rel}" not in ctx.files:
                    ctx.error(f"{path}: provider {i} file '{f}' missing")
                h = p.get("height", 8)
                if h > 256 or p.get("ascent", 0) > h:
                    ctx.error(f"{path}: provider {i} violates ascent <= height <= 256")

    # 4. item definitions -> models -> textures
    for path, obj in parsed.items():
        if re.match(rf"^assets/{NS}/items/.+\.json$", path):
            for ref in _definition_models(obj.get("model", {})):
                if not _model_exists(ctx, ref):
                    ctx.error(f"{path}: model '{ref}' missing")
        if re.match(r"^assets/[^/]+/models/.+\.json$", path):
            parent = obj.get("parent")
            if parent and not parent.startswith("builtin/") and not _model_exists(ctx, parent):
                ctx.error(f"{path}: parent '{parent}' missing")
            for key, ref in (obj.get("textures") or {}).items():
                if isinstance(ref, str) and not ref.startswith("#") and not _tex_exists(ctx, ref):
                    ctx.error(f"{path}: texture '{key}' -> '{ref}' missing")
        if re.match(r"^assets/[^/]+/equipment/.+\.json$", path):
            for layer_type, layers in obj.get("layers", {}).items():
                for layer in layers:
                    ns, _, name = layer["texture"].partition(":")
                    t = f"assets/{ns}/textures/entity/equipment/{layer_type}/{name}.png"
                    if t not in ctx.files:
                        ctx.error(f"{path}: layer texture {t} missing")

    # 5. gui sprite mcmeta sanity (nine-slice borders fit the declared size)
    for path, obj in parsed.items():
        if path.endswith(".png.mcmeta") and "gui" in obj:
            sc = obj["gui"].get("scaling", {})
            if sc.get("type") == "nine_slice":
                b = sc.get("border")
                bl = (b, b, b, b) if isinstance(b, int) else (b["left"], b["top"], b["right"], b["bottom"])
                if bl[0] + bl[2] >= sc["width"] or bl[1] + bl[3] >= sc["height"]:
                    ctx.error(f"{path}: nine-slice borders exceed declared size")
                img = ctx.images.get(path[:-7])
                if img is not None and (img.width, img.height) != (sc["width"], sc["height"]):
                    ctx.warn(f"{path}: declared {sc['width']}x{sc['height']} but texture is {img.width}x{img.height}")

    # 6. palette discipline on authored textures
    for path, img in ctx.images.items():
        if path in ctx.palette_exempt:
            continue
        bad = ctx.offpalette_pixels(img)
        if bad:
            ctx.warn(f"{path}: {bad} color(s) outside the master palette")

    # 7. unreferenced sources
    tex_root = ctx.rp / "textures"
    for p in sorted(tex_root.glob("**/*.png")):
        rel = p.relative_to(tex_root).as_posix()
        if rel not in ctx.used_textures:
            ctx.error(f"resourcepack/textures/{rel} is not referenced by any glyph/item/equipment declaration")
    for p in sorted((ctx.rp / "sprites").glob("**/*.yml")):
        sid = p.relative_to(ctx.rp / "sprites").with_suffix("").as_posix()
        if sid not in ctx.used_sprites:
            ctx.warn(f"resourcepack/sprites/{sid}.yml is not referenced")
    for gid in sorted(set(ctx.gen_images) - ctx.used_gen):
        ctx.warn(f"generator image '{gid}' is not referenced by any declaration")

    # 8. zip paths are valid resource locations
    for path in ctx.files:
        if path.startswith("assets/"):
            parts = path.split("/", 2)
            if not re.match(r"^[a-z0-9_.-]+$", parts[1]) or not re.match(r"^[a-z0-9_./-]+$", parts[2]):
                ctx.error(f"invalid resource path '{path}' (lower-case [a-z0-9_./-] only)")
