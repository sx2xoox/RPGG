#!/usr/bin/env python3
"""Pipeline self-test on a throw-away fixture pack: python3 tools/pack/selftest.py

Exercises every declaration path (sprites, glyph variants incl. auto-padding, flat/handheld/3D item
models, equipment layers) and the validation rules, without touching resourcepack/.
"""
from __future__ import annotations

import json
import shutil
import sys
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from rpack.ctx import BuildContext  # noqa: E402
from rpack.fonts import build_glyph_fonts, build_space_font, glyphs_json  # noqa: E402
from rpack.items import build_equipment, build_items  # noqa: E402
from rpack.palette import Palette  # noqa: E402
from rpack.validate import validate  # noqa: E402

SPRITE16 = "keys: {o: ink.1, s: steel.2, l: steel.3, w: wood.2}\npixels: |\n" + "\n".join(
    "  " + ("." * (15 - i) + "o" + "." * i if i < 13 else "." * (15 - i) + "w" + "." * i) for i in range(16)) + "\n"
ARMOR = "keys: {s: steel.2}\npixels: |\n" + "\n".join("  " + "s" * 64 for _ in range(32)) + "\n"
ICON = "keys: {o: ink.1, g: gold.3}\npixels: |\n  .oo.\n  oggo\n  oggo\n  .oo.\n"
MODEL = {
    "credit": "Made with Blockbench", "texture_size": [16, 16],
    "textures": {"0": "blockbench:placeholder"},
    "elements": [{"from": [7, 0, 7], "to": [9, 16, 9],
                  "faces": {f: {"uv": [0, 0, 2, 16], "texture": "#0"} for f in ("north", "south", "east", "west")}}],
    "groups": [0],
}


def fixture(root: Path):
    rp = root / "resourcepack"
    for d in ("sprites/item", "sprites/icon", "glyphs", "items", "models/weapon", "equipment", "textures", "src"):
        (rp / d).mkdir(parents=True, exist_ok=True)
    shutil.copy(HERE.parent.parent / "resourcepack" / "palette.yml", rp / "palette.yml")
    (rp / "sprites/item/sword.yml").write_text(SPRITE16)
    (rp / "sprites/item/plate.yml").write_text(ARMOR)
    (rp / "sprites/icon/dot.yml").write_text(ICON)
    (rp / "glyphs/test.yml").write_text(
        "font: hud\ndefaults: {ascent: 3}\nvariants: {high: {shift: -20}, low: {shift: 20}}\n"
        "glyphs:\n  hud.test.dot: {sprite: icon/dot}\n  hud.test.big: {sprite: icon/dot, height: 8, ascent: 8}\n")
    (rp / "items/test.yml").write_text(
        "items:\n  gui/dot: {texture: {sprite: icon/dot}}\n"
        "  weapon/sword: {type: handheld, texture: {sprite: item/sword}}\n"
        "  weapon/staff: {type: model, model: weapon/staff, textures: {'0': {sprite: item/sword}}, oversized_in_gui: true}\n")
    (rp / "models/weapon/staff.json").write_text(json.dumps(MODEL))
    (rp / "equipment/test.yml").write_text(
        "equipment:\n  test_plate: {humanoid: {sprite: item/plate}, humanoid_leggings: {sprite: item/plate}}\n")


def main():
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        fixture(root)
        ctx = BuildContext(root=root)
        ctx.palette = Palette(root / "resourcepack/palette.yml")
        ctx.put_json("pack.mcmeta", {"pack": {"description": "t", "min_format": 104, "max_format": 104}})
        ctx.put_bytes("pack.png", b"")
        build_space_font(ctx)
        build_glyph_fonts(ctx)
        build_items(ctx)
        build_equipment(ctx)
        validate(ctx)
        errors = [i.msg for i in ctx.issues if i.level == "error"]
        f = ctx.files
        checks = {
            "no errors": not errors,
            "space font": "assets/resona/font/space.json" in f,
            "space advances": len(json.loads(f["assets/resona/font/space.json"])["providers"][0]["advances"]) == 2048,
            "hud font": "assets/resona/font/hud.json" in f,
            "variant fonts": "assets/resona/font/hud_high.json" in f and "assets/resona/font/hud_low.json" in f,
            "auto padding": "assets/resona/textures/font/hud/hud/test/dot_pad23.png" in f,
            "padded ascent": any(p["ascent"] == 23 and p["height"] == 23 for p in
                                 json.loads(f["assets/resona/font/hud_high.json"])["providers"]),
            "advance (4px dot)": ctx.glyphs["hud.test.dot"]["width"] == 5,
            "advance scaled (h8)": ctx.glyphs["hud.test.big"]["width"] == 9,
            "scaled padding": "assets/resona/textures/font/hud/hud/test/big_pad28.png" in f
                              and ctx.images["assets/resona/textures/font/hud/hud/test/big_pad28.png"].height == 14,
            "variant same char": ctx.glyphs["hud.test.dot@low"]["char"] == ctx.glyphs["hud.test.dot"]["char"],
            "pua range": all(0xE000 <= ord(g["char"]) < 0xF000 for g in ctx.glyphs.values()),
            "glyphs.json shape": set(glyphs_json(ctx)["glyphs"]["hud.test.dot"]) >= {"font", "char", "width"},
            "flat item": json.loads(f["assets/resona/models/item/gui/dot.json"])["parent"] == "minecraft:item/generated",
            "handheld": json.loads(f["assets/resona/models/item/weapon/sword.json"])["parent"] == "minecraft:item/handheld",
            "item def": json.loads(f["assets/resona/items/weapon/staff.json"]) ==
                        {"model": {"type": "minecraft:model", "model": "resona:item/weapon/staff"}, "oversized_in_gui": True},
            "3d textures rewritten": json.loads(f["assets/resona/models/item/weapon/staff.json"])["textures"]["0"] ==
                                     "resona:item/weapon/staff",
            "blockbench keys stripped": "groups" not in json.loads(f["assets/resona/models/item/weapon/staff.json"]),
            "equipment": json.loads(f["assets/resona/equipment/test_plate.json"])["layers"]["humanoid"] ==
                         [{"texture": "resona:test_plate"}],
            "equipment texture": "assets/resona/textures/entity/equipment/humanoid_leggings/test_plate.png" in f,
        }
        # negative: a duplicate glyph name and a bad ascent must be reported
        (root / "resourcepack/glyphs/dup.yml").write_text(
            "font: icons\nglyphs:\n  hud.test.dot: {sprite: icon/dot, ascent: 1}\n  icon.bad: {sprite: icon/dot, ascent: 5, height: 3}\n")
        ctx2 = BuildContext(root=root)
        ctx2.palette = ctx.palette
        build_glyph_fonts(ctx2)
        msgs = " | ".join(i.msg for i in ctx2.issues)
        checks["duplicate detected"] = "duplicate glyph name" in msgs
        checks["bad ascent detected"] = "ascent 5 > height 3 and cannot be padded" in msgs
        ok = all(checks.values())
        for k, v in checks.items():
            print(f"{'PASS' if v else 'FAIL'}  {k}")
        if errors:
            print("errors:", *errors, sep="\n  ")
        return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
