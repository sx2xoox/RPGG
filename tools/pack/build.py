#!/usr/bin/env python3
"""RESONA resource pack build.

    python3 tools/pack/build.py            build resourcepack/build/resona-pack.zip (+ manifest, glyphs.json)
    python3 tools/pack/build.py --check    run the full pipeline + validation without writing anything;
                                           exit 1 on errors (warnings are printed)
    python3 tools/pack/build.py --strict   treat warnings as errors

Outputs (normal build):
    resourcepack/build/resona-pack.zip          deterministic zip (fixed timestamps, sorted entries)
    resourcepack/build/resona-pack.sha1
    resourcepack/build/manifest.json            glyph names, item model ids, fonts, tooltip styles, sha1
    plugin/src/main/resources/glyphs.json       consumed by gg.resona.core.text.Glyphs
    plugin/src/main/resources/<set>_fonts.json  line fonts + advance tables (resourcepack/fonts/<set>/fonts.yml)
    plugin/src/main/resources/world/map_art.json  placed pieces of the world map (gen/mapbook.py)
    plugin/src/main/resources/pack/resona-pack.zip
"""
from __future__ import annotations

import argparse
import hashlib
import importlib
import io
import json
import sys
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
sys.path.insert(0, str(HERE))

import yaml  # noqa: E402

from rpack.ctx import BuildContext, json_bytes  # noqa: E402
from rpack.fonts import build_glyph_fonts, build_space_font, glyphs_json  # noqa: E402
from rpack.items import build_equipment, build_items  # noqa: E402
from rpack.palette import Palette  # noqa: E402
from rpack.skins import build_npc_skins  # noqa: E402
from rpack.ttf import build_ttf_fonts  # noqa: E402
from rpack.validate import validate  # noqa: E402

GENERATORS = ["gen.emblem", "gen.tooltips", "gen.vanilla_hud", "gen.vanilla_gui", "gen.vanilla_widgets", "gen.digits", "gen.damage_font", "gen.menus", "gen.hud", "gen.boss_bars", "gen.gui_icons", "gen.screens", "gen.vanilla_stations", "gen.vanilla_panels", "gen.plates", "gen.portraits", "gen.hud_dialogue", "gen.adventure", "gen.cosmetic_menus", "gen.activity", "gen.menus_extra", "gen.builds_menus", "gen.mob_sounds", "gen.mapbook"]
ZIP_DATE = (1980, 1, 1, 0, 0, 0)


def build_meta(ctx: BuildContext):
    with open(ctx.rp / "pack.yml", encoding="utf-8") as f:
        cfg = yaml.safe_load(f)
    ctx.put_json("pack.mcmeta", {
        "pack": {
            "description": cfg["description"],
            "min_format": cfg["min_format"],
            "max_format": cfg["max_format"],
        }
    })
    ctx.manifest["pack_format"] = {"min": cfg["min_format"], "max": cfg["max_format"]}


def copy_static(ctx: BuildContext):
    src = ctx.rp / "src"
    for p in sorted(src.glob("**/*")):
        if p.is_file() and p.name not in (".gitkeep", "README.md"):
            rel = p.relative_to(src).as_posix()
            data = p.read_bytes()
            if p.suffix in (".json", ".mcmeta"):
                try:
                    json.loads(data.decode("utf-8"))
                except (UnicodeDecodeError, json.JSONDecodeError) as e:
                    ctx.error(f"resourcepack/src/{rel}: invalid JSON ({e})")
            ctx.put_bytes(rel, data)


def run_generators(ctx: BuildContext):
    for mod_name in GENERATORS:
        mod = importlib.import_module(mod_name)
        mod.generate(ctx)


def share_textures(ctx: BuildContext):
    """Item textures with the same bytes become one. The client stitches every item texture into one atlas of
    at most 16384 a side and doubles it when it is full, so a boss's five poses must not carry five equal skins."""
    prefix = "assets/resona/textures/item/"
    first, same = {}, {}
    for path in sorted(ctx.files):
        if path.startswith(prefix) and path.endswith(".png") and path + ".mcmeta" not in ctx.files:
            keep = first.setdefault(ctx.files[path], path)
            if keep != path:
                same["resona:item/" + path[len(prefix):-4]] = "resona:item/" + keep[len(prefix):-4]
    if not same:
        return
    others = []
    for path, data in ctx.files.items():
        if not path.endswith(".json"):
            continue
        if "/models/" not in path:
            others.append(bytes(data))
            continue
        if b"resona:item/" not in data:
            continue
        model = json.loads(data)
        tex = model.get("textures", {})
        new = {k: same.get(v, v) if isinstance(v, str) else v for k, v in tex.items()}
        if new != tex:
            model["textures"] = new
            ctx.files[path] = json_bytes(model)
    rest = b"\n".join(others)                     # fonts name a texture with its extension; those files stay
    for name in same:
        if (name + ".png").encode() not in rest:
            del ctx.files[prefix + name[len("resona:item/"):] + ".png"]


def make_zip(files: dict) -> bytes:
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as zf:
        for path in sorted(files):
            info = zipfile.ZipInfo(path, date_time=ZIP_DATE)
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o644 << 16
            zf.writestr(info, files[path])
    return buf.getvalue()


def run(check: bool = False) -> BuildContext:
    ctx = BuildContext(root=ROOT)
    ctx.check = check
    ctx.palette = Palette(ctx.rp / "palette.yml")
    build_meta(ctx)
    copy_static(ctx)
    run_generators(ctx)
    build_space_font(ctx)
    build_ttf_fonts(ctx)
    build_glyph_fonts(ctx)
    build_items(ctx)
    build_equipment(ctx)
    build_npc_skins(ctx)
    share_textures(ctx)
    validate(ctx)
    return ctx


def write_outputs(ctx: BuildContext):
    out = ctx.rp / "build"
    out.mkdir(parents=True, exist_ok=True)
    data = make_zip(ctx.files)
    sha1 = hashlib.sha1(data).hexdigest()
    (out / "resona-pack.zip").write_bytes(data)
    (out / "resona-pack.sha1").write_text(sha1 + "\n")
    ctx.manifest["sha1"] = sha1
    ctx.manifest["size"] = len(data)
    ctx.manifest["files"] = len(ctx.files)
    manifest = {k: ctx.manifest[k] for k in sorted(ctx.manifest)}
    (out / "manifest.json").write_bytes(json_bytes(manifest))
    res = ctx.root / "plugin" / "src" / "main" / "resources"
    (res / "glyphs.json").write_bytes(json_bytes(glyphs_json(ctx)))
    for sid, tables in sorted(getattr(ctx, "ttf_sets", {}).items()):
        # compact: the advance tables are long lists of small arrays
        (res / f"{sid}_fonts.json").write_text(json.dumps(tables, separators=(",", ":"), sort_keys=True) + "\n")
    for rel, obj in sorted(ctx.gen_resources.items()):
        (res / rel).write_text(json.dumps(obj, separators=(",", ":"), sort_keys=True) + "\n", encoding="utf-8")
    (res / "pack").mkdir(parents=True, exist_ok=True)
    (res / "pack" / "resona-pack.zip").write_bytes(data)
    return sha1, len(data)


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true", help="validate only, write nothing")
    ap.add_argument("--strict", action="store_true", help="warnings fail the build")
    args = ap.parse_args(argv)
    ctx = run(check=args.check)
    errors = [i for i in ctx.issues if i.level == "error"]
    warns = [i for i in ctx.issues if i.level == "warn"]
    for i in warns:
        print(f"warning: {i.msg}")
    for i in errors:
        print(f"error: {i.msg}")
    failed = bool(errors) or (args.strict and warns)
    if failed:
        print(f"FAILED: {len(errors)} error(s), {len(warns)} warning(s)")
        return 1
    if args.check:
        print(f"OK (check): {len(ctx.files)} files, {len(ctx.glyphs)} glyphs, "
              f"{len(ctx.manifest.get('item_models', []))} item models, {len(warns)} warning(s)")
        return 0
    sha1, size = write_outputs(ctx)
    print(f"OK: resourcepack/build/resona-pack.zip ({size} bytes, sha1 {sha1}), {len(ctx.files)} files, "
          f"{len(ctx.glyphs)} glyphs, {len(ctx.manifest.get('item_models', []))} item models, {len(warns)} warning(s)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
