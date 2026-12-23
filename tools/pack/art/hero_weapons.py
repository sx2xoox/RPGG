#!/usr/bin/env python3
"""Hero weapons - one fully modelled reference weapon per weapon family (see docs/ART.md "영웅 무기").

    python3 tools/pack/art/hero_weapons.py              # write models + atlases + icons + previews
    python3 tools/pack/art/hero_weapons.py --preview    # previews only (nothing written to resourcepack/)
    python3 tools/pack/art/hero_weapons.py bellhammer_rustwood ...   # only these

Outputs
    resourcepack/models/hero/<id>.json            Blockbench Java model (32 px/block, hero_kit.py)
    resourcepack/sprites/item/hero/3d/<id>.yml     model atlas (palette keys)
    resourcepack/sprites/item/hero/icon/<id>.yml   16x16 inventory icon (hero_icons.py)
    resourcepack/build/previews/hero/<id>.png      review sheet: profile, back, 3/4 front, 3/4 back, edge,
                                                   top, icon x1/x2/x8 on dark / mid / sky / grass
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image, ImageDraw  # noqa: E402

from wb_common import ROOT, SPRITES, load_palette  # noqa: E402
import wb_model  # noqa: E402
from wb_model import render  # noqa: E402

# preview lighting closer to the in-hand item light (both broad faces lit) than block face shading
wb_model.SHADE.update({"east": 0.92, "west": 0.92, "north": 0.75, "south": 0.75, "up": 1.0, "down": 0.55})
import hero_kit as K  # noqa: E402
import hero_designs as HD  # noqa: E402
import hero_icons as HI  # noqa: E402
import hero_display as HDISP  # noqa: E402

MODEL_DIR = ROOT / "resourcepack" / "models" / "hero"
TEX_DIR = "item/hero/3d"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "hero"
CREDIT = "RESONA - authored with tools/pack/art/hero_weapons.py"

VIEWS = (
    ("profile", (0, 90, 0)),       # looking at the broad side (+X toward the camera)
    ("back", (0, -90, 0)),
    ("3/4", (25, 55, 0)),
    ("3/4 back", (25, -125, 0)),
    ("edge", (0, 0, 0)),           # looking along -Z: blade edge / side thickness
    ("top", (80, 90, 0)),
)


def _label(img, text, pal):
    d = ImageDraw.Draw(img)
    d.text((4, 2), text, fill=(200, 190, 170, 255))
    return img


def sheet(m, pal, icon_rows=None, icon_keys=None, scale=5):
    tiles = [_label(render(m, pal, view=v, scale=scale), n, pal) for n, v in VIEWS]
    hmax = max(t.height for t in tiles)
    row_w = sum(t.width for t in tiles) + 8 * (len(tiles) + 1)
    icon = HI.icon_image(icon_rows, icon_keys, pal) if icon_rows else None
    ih = 0
    if icon:
        ih = 16 * 8 + 24
    out = Image.new("RGBA", (max(row_w, 900), hmax + 16 + ih), (20, 18, 22, 255))
    x = 8
    for t in tiles:
        out.paste(t, (x, 8))
        x += t.width + 8
    if icon:
        y = hmax + 16
        out.paste(icon.resize((128, 128), Image.NEAREST), (8, y))
        bgs = [(32, 30, 34, 255), (110, 106, 100, 255), (150, 190, 240, 255), (90, 140, 60, 255), (240, 240, 235, 255)]
        x = 150
        for bg in bgs:
            for s in (1, 2, 3):
                tile = Image.new("RGBA", (18 * s, 18 * s), bg)
                tile.alpha_composite(icon.resize((16 * s, 16 * s), Image.NEAREST), (s, s))
                out.paste(tile, (x, y))
                x += 18 * s + 4
            x += 8
        # atlas
        at = m.image.resize((m.size * 2, m.size * 2), Image.NEAREST) if m.size <= 64 else m.image
        if x + at.width < out.width and at.height <= ih:
            out.alpha_composite(at, (out.width - at.width - 8, y))
    return out


def family(ident):
    return ident.rsplit("_", 1)[0]


def write_tp_variants(model_dir, ident, fam):
    """sword_shield split models (hero_display "sword_shield (vanguard fix2)"): <id>_blade, the sword the main hand
    draws in every hand context, and <id>_offhand, the shield the plugin shows in the off-hand."""
    if fam != "sword_shield":
        return
    base = json.loads((model_dir / f"{ident}.json").read_text(encoding="utf-8"))
    for suffix, v in (("blade", HDISP.blade_only(base)), ("offhand", HDISP.offhand_shield(base))):
        (model_dir / f"{ident}_{suffix}.json").write_text(json.dumps(v, indent=1) + "\n", encoding="utf-8")
    for hand in "rl":                                  # r9-r12 forearm variants (shield on the sword arm)
        (model_dir / f"{ident}_tp_{hand}.json").unlink(missing_ok=True)


HAND_CONTEXTS = "[thirdperson_righthand, thirdperson_lefthand, firstperson_righthand, firstperson_lefthand]"


def tp_variant_yml(model_sub, ident, fam):
    if fam != "sword_shield":
        return []
    return ["    context_models:",
            f"      - {{when: {HAND_CONTEXTS}, model: {model_sub}/{ident}_blade}}"]


def offhand_yml(model_sub, ident, fam, textures):
    """Item entry of the display-only off-hand shield (same atlas as the weapon); [] for other families."""
    if fam != "sword_shield":
        return []
    return [f"  weapon/{ident}_offhand:", "    type: model", f"    model: {model_sub}/{ident}_offhand",
            f"    textures: {textures}"]


def write(m, icon_rows, icon_keys, comment, pal, preview_only=False):
    if not m.display and m.ident.startswith("bow_"):
        m.display = HDISP.bow_display(m.hold)
    if not m.display and family(m.ident) in HDISP.PRESETS:
        m.display = HDISP.display_for(family(m.ident), m.hold, HDISP.grip_top_of(m))
    states = []
    if m.ident.startswith("bow_"):
        # draw states share the rest model's atlas (one texture set per item definition)
        for k in range(3):
            sm, _ = HD.DESIGNS[f"{m.ident}_pulling_{k}"]()
            sm.display = HDISP.bow_display(sm.hold)
            states.append(sm)
        m.share_atlas(states, pal)
    else:
        m.build(pal)
    PREVIEW.mkdir(parents=True, exist_ok=True)
    sheet(m, pal, icon_rows, icon_keys).save(PREVIEW / f"{m.ident}.png")
    if preview_only:
        return
    MODEL_DIR.mkdir(parents=True, exist_ok=True)
    for mm in [m] + states:
        (MODEL_DIR / f"{mm.ident}.json").write_text(json.dumps(mm.to_json(f"resona:item/hero/{m.ident}", CREDIT), indent=1)
                                                    + "\n", encoding="utf-8")
    write_tp_variants(MODEL_DIR, m.ident, family(m.ident))
    p = SPRITES / TEX_DIR / f"{m.ident}.yml"
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(m.sprite_text(comment), encoding="utf-8")
    if icon_rows:
        HI.write_icon(m.ident, icon_rows, icon_keys, comment)


# drawn again for the band set (band_e.py, band_f.py -> models/weapon3d); kept here only as the frames the
# family geometry was calibrated on, never written
SUPERSEDED = {"whip_belfry", "war_fan_rustwood", "twin_fans_resonant", "tome_deep", "bow_dunes",
              "greatsword_belfry", "sword_shield_tundra", "daggers_mire",
              "staff_resonant", "chain_sickle_deep"}


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("ids", nargs="*")
    ap.add_argument("--preview", action="store_true")
    a = ap.parse_args(argv)
    pal = load_palette()
    if not a.preview and not a.ids:
        HI.build_all()
    for ident, fn in HD.DESIGNS.items():
        if "_pulling_" in ident or ident in SUPERSEDED:
            continue                                  # written with their rest model (shared atlas)
        if a.ids and ident not in a.ids:
            continue
        m, comment = fn()
        rows, keys = HI.ICONS.get(ident, (None, None))
        write(m, rows, keys, comment, pal, a.preview)
        lo, hi = m.bounds()
        print(f"{ident}: {len(m.boxes)} boxes, atlas {m.size}, bounds {lo} .. {hi}")


if __name__ == "__main__":
    main()
