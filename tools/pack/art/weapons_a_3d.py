#!/usr/bin/env python3
"""Legendary 3D weapons of batch A (first_toll, frozen_vow, bellsplitter, whisper_of_wind, glass_tear,
silent_volley) as sculpted voxel Blockbench models.

    python3 tools/pack/art/weapons_a_3d.py

Writes, per weapon:
  resourcepack/models/weapon/<id>.json              Blockbench model (+ <id>_pulling_<n>.json for bows)
  resourcepack/sprites/item/weapon/<id>_3d.yml      its texture (palette-indexed design, 32 px/block)
The flat 16x16 inventory icons are drawn in weapons_a.py (<id>.yml).

Designs are drawn on the same diagonal frame as the flat items (grip bottom-left, tip top-right), at
twice the density and bigger than a 16-px sprite, so the vanilla hand-held / bow poses apply directly
and the grip sits in the hand. Depth per part (half-thickness, model units) sculpts the volume.
"""
from __future__ import annotations

import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from voxel import dump, extrude, model_json  # noqa: E402
from wpn_canvas import Canvas  # noqa: E402

ROOT = HERE.parents[2]
MODELS = ROOT / "resourcepack" / "models" / "weapon"
SPRITES = ROOT / "resourcepack" / "sprites" / "item" / "weapon"

# ------------------------------------------------------------------------------------- display
# Hand poses follow vanilla minecraft:item/handheld and minecraft:item/bow; the designs are larger
# than 16 units, so ground / fixed / head scale them back to a sensible size. gui is listed for
# completeness - the item definition shows the flat 16x16 icon in GUIs.
HANDHELD_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 4.0, 0.5], "scale": [0.85, 0.85, 0.85]},
    "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 4.0, 0.5], "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
    "gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [0.8, 0.8, 0.8]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
}
BOW_DISPLAY = {
    "thirdperson_righthand": {"rotation": [-80, 260, -40], "translation": [-1, -2, 2.5], "scale": [0.9, 0.9, 0.9]},
    "thirdperson_lefthand": {"rotation": [-80, -280, 40], "translation": [-1, -2, 2.5], "scale": [0.9, 0.9, 0.9]},
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.45, 0.45, 0.45]},
    "gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.85, 0.85, 0.85]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [0.85, 0.85, 0.85]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.85, 0.85, 0.85]},
}


def _rot(rx, ry, rz):
    """Matrix of Quaternionf().rotationXYZ(rx, ry, rz) - the order ItemTransform applies (degrees)."""
    import math
    a, b, c = (math.radians(v) for v in (rx, ry, rz))
    X = [[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]
    Y = [[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]
    Z = [[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]]

    def mul(m, n):
        return [[sum(m[i][k] * n[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    return mul(mul(X, Y), Z)


def rescaled(display, grip, scales):
    """Copies `display`, changing the scale of the given contexts while keeping the model point `grip`
    (model units) where it was: translation += R * (s_old - s_new) * (grip - 8)."""
    out = {k: {kk: list(vv) for kk, vv in v.items()} for k, v in display.items()}
    for ctx, s_new in scales.items():
        if ctx.endswith("_lefthand"):
            continue
        tr = out[ctx]
        s_old = tr["scale"][0]
        R = _rot(*tr["rotation"])
        g = [grip[0] - 8, grip[1] - 8, (grip[2] if len(grip) > 2 else 8) - 8]
        delta = [sum(R[i][j] * g[j] for j in range(3)) * (s_old - s_new) for i in range(3)]
        tr["translation"] = [round(tr["translation"][i] + delta[i], 3) for i in range(3)]
        tr["scale"] = [s_new] * 3
    # left hand mirrors the right-hand pose exactly like vanilla (same translation, y/z rotation negated)
    for side in ("thirdperson", "firstperson"):
        r, l = out[f"{side}_righthand"], out[f"{side}_lefthand"]
        l["translation"] = list(r["translation"])
        l["scale"] = list(r["scale"])
    return out


def outlined_depth(base_depth):
    """Outline pixels take the depth of the thickest part they border, so the rim wraps the volume."""
    def make(rows):
        H, W = len(rows), len(rows[0])

        def depth(k, x, y):
            if k != "o":
                return base_depth(k)
            best = 0.0
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                xx, yy = x + dx, y + dy
                if 0 <= yy < H and 0 <= xx < W and rows[yy][xx] not in ".o":
                    best = max(best, base_depth(rows[yy][xx]))
            return best or 0.25
        return depth
    return make


def write_weapon(name, states, depth_of, display, comment, keys):
    """states: list of outlined Canvas (1 = static, 4 = bow base + pulling_0..2), all the same size.

    Packs the states side by side into one texture sprite and writes one model per state."""
    w, h = states[0].w, states[0].h
    atlas = Canvas(keys, w * len(states), h)
    for i, c in enumerate(states):
        atlas.overlay(c, i * w, 0)
    SPRITES.mkdir(parents=True, exist_ok=True)
    (SPRITES / f"{name}_3d.yml").write_text(atlas.sprite_yaml(comment + "\n3D texture (32 px/block), states left to right."),
                                            encoding="utf-8")
    for i, c in enumerate(states):
        rows = c.rows()
        els = extrude(rows, depth_of(rows), ORIGIN[name], (atlas.w, atlas.h), (i * w, 0))
        suffix = "" if i == 0 else f"_pulling_{i - 1}"
        doc = model_json(els, (atlas.w, atlas.h), display, f"weapon/{name}{suffix}")
        dump(MODELS / f"{name}{suffix}.json", doc)
        print(f"  {name}{suffix}: {len(els)} elements")


ORIGIN = {}

# ======================================================================================= designs
import weapons_legendary as L  # noqa: E402


def main(argv=None):
    """Superseded: the six legendaries are now part-built box models (tools/pack/art/legendary_a.py). The voxel
    extrusion stays available with --voxel for comparison only; BOW_DISPLAY / rescaled() are still used by
    hero_display.bow_display()."""
    argv = sys.argv[1:] if argv is None else argv
    if "--voxel" not in argv:
        print("weapons_a_3d.py: legendaries are built by tools/pack/art/legendary_a.py (pass --voxel to write the "
              "old voxel models)")
        return
    for name, spec in L.LEGENDARIES.items():
        states = spec["draw"]()
        ORIGIN[name] = spec["origin"]
        display = BOW_DISPLAY if spec["kind"] == "bow" else HANDHELD_DISPLAY
        if spec.get("hand_scales"):
            display = rescaled(display, spec["grip"], spec["hand_scales"])
        for ctx, (rot, tr, sc) in (spec.get("hand_poses") or {}).items():
            # explicit right-hand pose (calibrated in the client); the left hand mirrors it like vanilla
            display = {k: dict(v) for k, v in display.items()}
            display[ctx] = {"rotation": list(rot), "translation": list(tr), "scale": [sc] * 3}
            display[ctx.replace("righthand", "lefthand")] = {"rotation": [rot[0], -rot[1], -rot[2]],
                                                             "translation": list(tr), "scale": [sc] * 3}
        write_weapon(name, states, outlined_depth(spec["depth"]), display, spec["comment"], states[0].keys)


if __name__ == "__main__":
    main()
