"""Item models (resourcepack/items/*.yml) and equipment assets (resourcepack/equipment/*.yml).

Item declaration file::

    defaults: {type: generated}
    items:
      gui/coin_pouch:                    # model id -> assets/resona/items/gui/coin_pouch.json
        texture: {sprite: item/gui/coin_pouch}
      weapon/rustwood_blade:
        type: handheld                   # generated | handheld | handheld_rod | model
        texture: {sprite: item/weapon/rustwood_blade}
      weapon/bell_hammer:
        type: model
        model: weapon/bell_hammer        # Blockbench JSON at resourcepack/models/weapon/bell_hammer.json
        textures:                        # every texture key used by the model's faces
          "0": {sprite: item/weapon/bell_hammer}
          particle: {sprite: item/weapon/bell_hammer}
        display: {...}                   # optional: overrides the model's display block
        oversized_in_gui: false          # optional item-definition flags
        hand_animation_on_swap: true

Content references the id (``model: weapon/rustwood_blade``); the plugin sets
``item_model = resona:<id>``.

Equipment declaration file::

    equipment:
      bellwarden_plate:                  # -> assets/resona/equipment/bellwarden_plate.json
        humanoid: {sprite: equipment/bellwarden_plate}            # 64x32 (or 2:1 multiple)
        humanoid_leggings: {png: equipment/bellwarden_plate_legs.png}
        dyeable: {color_when_undyed: -6265536}                    # optional, applies to every layer
"""
from __future__ import annotations

import copy
import json
import re

import yaml

from .ctx import NS, BuildContext

ID_RE = re.compile(r"^[a-z0-9_]+(/[a-z0-9_]+)*$")
PARENTS = {
    "generated": "minecraft:item/generated",
    "handheld": "minecraft:item/handheld",
    "handheld_rod": "minecraft:item/handheld_rod",
}
DEF_FLAGS = ("oversized_in_gui", "hand_animation_on_swap", "swap_animation_scale")
EQUIP_LAYERS = {
    "humanoid": "humanoid",
    "humanoid_leggings": "humanoid_leggings",
    "humanoid_baby": "humanoid_baby",
    "wings": "wings",
    "horse_body": "horse_body",
}
STRIP_MODEL_KEYS = {"groups", "credit", "format_version", "texture_size_note"}


def _load_decls(ctx: BuildContext, sub: str, key: str):
    for path in sorted((ctx.rp / sub).glob("**/*.yml")):
        rel = path.relative_to(ctx.root)
        with open(path, encoding="utf-8") as f:
            data = yaml.safe_load(f) or {}
        defaults = data.get("defaults") or {}
        for ident, decl in (data.get(key) or {}).items():
            d = dict(defaults)
            d.update(decl or {})
            yield rel, str(ident), d


def build_items(ctx: BuildContext):
    seen = {}
    ids = []
    for rel, ident, d in _load_decls(ctx, "items", "items"):
        where = f"{rel}: {ident}"
        if not ID_RE.match(ident):
            ctx.error(f"{where}: item model ids are lower-case paths ([a-z0-9_/])")
            continue
        if ident in seen:
            ctx.error(f"{where}: duplicate item model id (also in {seen[ident]})")
            continue
        seen[ident] = str(rel)
        typ = d.get("type", "generated")
        model_path = f"assets/{NS}/models/item/{ident}.json"
        if typ in PARENTS:
            img = ctx.resolve_image(d.get("texture"), where)
            if img is None:
                continue
            if img.width != img.height:
                ctx.warn(f"{where}: item texture is {img.width}x{img.height}; flat items should be square")
            ctx.put_png(ctx.texture_path(NS, f"item/{ident}"), img)
            model = {"parent": PARENTS[typ], "textures": {"layer0": f"{NS}:item/{ident}"}}
            if d.get("display"):
                model["display"] = d["display"]
            ctx.put_json(model_path, model)
            ctx.add_preview("items", ident, img, type=typ)
        elif typ == "model":
            src_id = d.get("model") or ident
            src = ctx.rp / "models" / f"{src_id}.json"
            if not src.exists():
                ctx.error(f"{where}: missing 3D model resourcepack/models/{src_id}.json")
                continue
            try:
                model = json.loads(src.read_text(encoding="utf-8"))
            except json.JSONDecodeError as e:
                ctx.error(f"{where}: {src.name}: invalid JSON: {e}")
                continue
            model = {k: v for k, v in model.items() if k not in STRIP_MODEL_KEYS}
            tex_map = {}
            for key, spec in (d.get("textures") or {}).items():
                img = ctx.resolve_image(spec, f"{where} texture '{key}'")
                if img is None:
                    continue
                rel_tex = f"item/{ident}" if key == "0" else f"item/{ident}_{key}"
                tex_path = ctx.texture_path(NS, rel_tex)
                if tex_path not in ctx.files:
                    ctx.put_png(tex_path, img)
                tex_map[str(key)] = f"{NS}:{rel_tex}"
                ctx.add_preview("items_3d_textures", f"{ident}#{key}", img)
            if "particle" not in tex_map and tex_map:
                tex_map["particle"] = next(iter(tex_map.values()))
            model["textures"] = tex_map
            if d.get("display"):
                model["display"] = d["display"]
            _validate_elements(ctx, where, model)
            ctx.put_json(model_path, model)
        else:
            ctx.error(f"{where}: unknown type '{typ}' (generated, handheld, handheld_rod, model)")
            continue
        definition = {"model": {"type": "minecraft:model", "model": f"{NS}:item/{ident}"}}
        for flag in DEF_FLAGS:
            if flag in d:
                definition[flag] = d[flag]
        ctx.put_json(f"assets/{NS}/items/{ident}.json", definition)
        ids.append(ident)
    ctx.manifest["item_models"] = sorted(f"{NS}:{i}" for i in ids)


def _validate_elements(ctx, where, model):
    keys = set(model.get("textures", {}))
    for i, el in enumerate(model.get("elements", [])):
        for axis in ("from", "to"):
            v = el.get(axis)
            if not (isinstance(v, list) and len(v) == 3 and all(-16 <= c <= 32 for c in v)):
                ctx.error(f"{where}: element {i} '{axis}' must be 3 numbers within -16..32")
        rot = el.get("rotation")
        if rot and "angle" in rot and abs(float(rot["angle"])) > 45:
            ctx.error(f"{where}: element {i} rotation angle must be within -45..45")
        for face, fd in (el.get("faces") or {}).items():
            tex = fd.get("texture", "")
            if not tex.startswith("#") or tex[1:] not in keys:
                ctx.error(f"{where}: element {i} face {face} references undefined texture '{tex}'")


def build_equipment(ctx: BuildContext):
    ids = []
    seen = {}
    for rel, ident, d in _load_decls(ctx, "equipment", "equipment"):
        where = f"{rel}: {ident}"
        if not re.match(r"^[a-z0-9_]+$", ident):
            ctx.error(f"{where}: equipment ids are [a-z0-9_]")
            continue
        if ident in seen:
            ctx.error(f"{where}: duplicate equipment id (also in {seen[ident]})")
            continue
        seen[ident] = str(rel)
        layers = {}
        dye = d.get("dyeable")
        for key, layer_type in EQUIP_LAYERS.items():
            if key not in d:
                continue
            img = ctx.resolve_image(d[key], f"{where} layer {key}")
            if img is None:
                continue
            if img.width != img.height * 2 or img.width % 64:
                ctx.error(f"{where}: layer {key} must be 64x32 (or a 2:1 multiple), got {img.width}x{img.height}")
            ctx.put_png(ctx.texture_path(NS, f"entity/equipment/{layer_type}/{ident}"), img)
            layer = {"texture": f"{NS}:{ident}"}
            if dye:
                layer["dyeable"] = copy.deepcopy(dye)
            layers[layer_type] = [layer]
            ctx.add_preview("equipment", f"{ident}/{layer_type}", img)
        if not layers:
            ctx.error(f"{where}: no layers declared")
            continue
        ctx.put_json(f"assets/{NS}/equipment/{ident}.json", {"layers": layers})
        ids.append(ident)
    ctx.manifest["equipment"] = sorted(f"{NS}:{i}" for i in ids)
