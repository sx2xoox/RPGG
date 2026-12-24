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
      weapon/bow_fields:
        type: bow                        # flat, parent minecraft:item/bow (vanilla bow hand poses)
        texture: {sprite: item/weapon/bow_fields}
        pulling:                         # optional draw states -> <id>_pulling_0..2, driven by the item
          - {sprite: item/weapon/bow_fields_pulling_0}   # definition (using_item -> use_duration x0.05,
          - {sprite: item/weapon/bow_fields_pulling_1}   # thresholds 0.65 / 0.9 like vanilla; override
          - {sprite: item/weapon/bow_fields_pulling_2}   # with pulling_thresholds: [a, b])
      weapon/glass_tear:
        type: model
        model: weapon/glass_tear
        textures: {"0": {sprite: item/weapon/glass_tear_3d}}
        pulling: [weapon/glass_tear_pulling_0, weapon/glass_tear_pulling_1, weapon/glass_tear_pulling_2]
                                         # for type model: Blockbench sources sharing the same textures
        icon: {sprite: item/weapon/glass_tear}   # optional flat 16x16 icon used in icon_contexts
        icon_contexts: [gui]             # default [gui]; 3D model everywhere else (hand, ground, frame)
        context_models:                  # optional per-display-context variants of a type model item, sharing
          - {when: [thirdperson_righthand], model: weapon3d/sword_shield_fields_blade}   # its textures and
                                         # display (-> <id>_ctx_<n>); the icon select still wins in its contexts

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
    "bow": "minecraft:item/bow",
}
PULL_THRESHOLDS = (0.65, 0.9)
DEF_FLAGS = ("oversized_in_gui", "hand_animation_on_swap", "swap_animation_scale")
EQUIP_LAYERS = {
    "humanoid": "humanoid",
    "humanoid_leggings": "humanoid_leggings",
    "humanoid_baby": "humanoid_baby",
    "wings": "wings",
    "horse_body": "horse_body",
    "wolf_body": "wolf_body",          # mob bodies: wolf coats (docs/modules/mob_bodies.md)
}
STRIP_MODEL_KEYS = {"groups", "credit", "format_version", "texture_size_note"}

# UI states (resourcepack/items/ui_states.yml, key ``dim``: fnmatch patterns of flat item ids). A matching item
# gets a ``<id>_dim`` model (the icon remapped to a warm-grey palette ramp by luminance) chosen by
# custom_model_data strings[0] == "dim" -- the plugin marks unavailable entries (unlearned skill, locked
# feature) with it, so "not yet yours" reads at a glance without a second texture per icon.
# Outlines (luminance < DIM_OUTLINE) stay ink.1; every other pixel is stretched over the icon's own luminance
# range onto DIM_RAMP, so the glyph inside a dimmed badge keeps its contrast. The first ramp (ink.1..ui.2 by
# absolute luminance) mapped mid-tone enamel onto ink.3/ink.4 -- the colour of the well it sits in -- and
# unlearned skills vanished at GUI scale 2 (art-director critique of the uiux pass).
DIM_RAMP = ("ink.4", "ink.5", "ink.6", "ui.1", "ui.2")
DIM_OUTLINE = 0.16


def _dim_patterns(ctx: BuildContext) -> list[str]:
    path = ctx.rp / "items" / "ui_states.yml"
    if not path.exists():
        return []
    with open(path, encoding="utf-8") as f:
        data = yaml.safe_load(f) or {}
    return [str(x) for x in (data.get("dim") or [])]


def _dim_image(ctx: BuildContext, img):
    from PIL import Image
    src = img.convert("RGBA")
    out = Image.new("RGBA", src.size, (0, 0, 0, 0))
    ramp = [ctx.palette.rgb(r) for r in DIM_RAMP]
    outline = ctx.palette.rgb("ink.1")
    sp, op = src.load(), out.load()
    lum = {}
    for y in range(src.height):
        for x in range(src.width):
            r, g, b, a = sp[x, y]
            if a:
                lum[x, y] = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
    inner = [v for v in lum.values() if v >= DIM_OUTLINE]
    lo, hi = (min(inner), max(inner)) if inner else (0.0, 1.0)
    span = max(1e-6, hi - lo)
    for (x, y), v in lum.items():
        if v < DIM_OUTLINE:
            c = outline
        else:
            c = ramp[min(len(ramp) - 1, int(round((v - lo) / span * (len(ramp) - 1))))]
        op[x, y] = (*c, sp[x, y][3])
    return out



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
    import fnmatch
    seen = {}
    ids = []
    dim_patterns = _dim_patterns(ctx)
    dimmed = []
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
            states = []
            for n, spec in enumerate(d.get("pulling") or []):
                simg = ctx.resolve_image(spec, f"{where} pulling {n}")
                if simg is None:
                    continue
                sid = f"{ident}_pulling_{n}"
                ctx.put_png(ctx.texture_path(NS, f"item/{sid}"), simg)
                ctx.put_json(f"assets/{NS}/models/item/{sid}.json",
                             {"parent": f"{NS}:item/{ident}", "textures": {"layer0": f"{NS}:item/{sid}"}})
                ctx.add_preview("items", sid, simg, type=typ)
                states.append(f"{NS}:item/{sid}")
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
            states = []
            tex_map = {}
            for key, spec in (d.get("textures") or {}).items():
                img = ctx.resolve_image(spec, f"{where} texture '{key}'")
                if img is None:
                    continue
                rel_tex = f"item/{ident}" if key == "0" else f"item/{ident}_{key}"
                src_png = spec.get("png", "") if isinstance(spec, dict) else ""
                lit = src_png.startswith("item/mob_body/")
                if lit:  # one sheet for all frames of a body; mob_finish.py bakes light into it, so no palette rule
                    rel_tex = src_png.removesuffix(".png")
                tex_path = ctx.texture_path(NS, rel_tex)
                if tex_path not in ctx.files:
                    # mask: true = greyscale picture coloured in game by a tint, outside the palette rule
                    ctx.put_png(tex_path, img, palette_check=not lit and not (isinstance(spec, dict) and spec.get("mask")))
                tex_map[str(key)] = f"{NS}:{rel_tex}"
                ctx.add_preview("items_3d_textures", f"{ident}#{key}", img)
            if "particle" not in tex_map and tex_map:
                tex_map["particle"] = next(iter(tex_map.values()))
            model["textures"] = tex_map
            if d.get("display"):
                model["display"] = d["display"]
            _validate_elements(ctx, where, model)
            if ident.startswith("mob_body/"):  # thousands of plates each: no spaces, no names, three decimals
                ctx.put_bytes(model_path, json.dumps(_lean(model), separators=(",", ":")).encode("ascii"))
            else:
                ctx.put_json(model_path, model)
            for n, state_src in enumerate(d.get("pulling") or []):
                sp = ctx.rp / "models" / f"{state_src}.json"
                if not sp.exists():
                    ctx.error(f"{where}: missing 3D model resourcepack/models/{state_src}.json (pulling {n})")
                    continue
                try:
                    smodel = json.loads(sp.read_text(encoding="utf-8"))
                except json.JSONDecodeError as e:
                    ctx.error(f"{where}: {sp.name}: invalid JSON: {e}")
                    continue
                smodel = {k: v for k, v in smodel.items() if k not in STRIP_MODEL_KEYS}
                smodel["textures"] = dict(tex_map)
                if d.get("display"):
                    smodel["display"] = d["display"]
                _validate_elements(ctx, f"{where} pulling {n}", smodel)
                sid = f"{ident}_pulling_{n}"
                ctx.put_json(f"assets/{NS}/models/item/{sid}.json", smodel)
                states.append(f"{NS}:item/{sid}")
        else:
            ctx.error(f"{where}: unknown type '{typ}' (generated, handheld, handheld_rod, bow, model)")
            continue
        ctx_cases = []
        for n, cm in enumerate(d.get("context_models") or []):
            if typ != "model":
                ctx.error(f"{where}: context_models needs type model")
                break
            cp = ctx.rp / "models" / f"{cm.get('model')}.json"
            if not cm.get("when") or not cp.exists():
                ctx.error(f"{where}: context_models {n}: needs when: [...] and resourcepack/models/{cm.get('model')}.json")
                continue
            try:
                cmodel = json.loads(cp.read_text(encoding="utf-8"))
            except json.JSONDecodeError as e:
                ctx.error(f"{where}: {cp.name}: invalid JSON: {e}")
                continue
            cmodel = {k: v for k, v in cmodel.items() if k not in STRIP_MODEL_KEYS}
            cmodel["textures"] = dict(tex_map)
            if d.get("display"):
                cmodel["display"] = d["display"]
            _validate_elements(ctx, f"{where} context_models {n}", cmodel)
            cid = f"{ident}_ctx_{n}"
            ctx.put_json(f"assets/{NS}/models/item/{cid}.json", cmodel)
            ctx_cases.append({"when": list(cm["when"]), "model": {"type": "minecraft:model", "model": f"{NS}:item/{cid}"}})
        root = {"type": "minecraft:model", "model": f"{NS}:item/{ident}"}
        if d.get("tints"):  # tint sources for faces with tintindex (mob bodies: hurt tint via custom_model_data)
            root["tints"] = copy.deepcopy(d["tints"])
        if ctx_cases:
            root = {"type": "minecraft:select", "property": "minecraft:display_context",
                    "cases": ctx_cases, "fallback": root}
        if d.get("pulling"):
            if len(states) != 3:
                ctx.error(f"{where}: pulling needs exactly 3 states (got {len(states)})")
            else:
                th = list(d.get("pulling_thresholds") or PULL_THRESHOLDS)
                root = {
                    "type": "minecraft:condition",
                    "property": "minecraft:using_item",
                    "on_false": root,
                    "on_true": {
                        "type": "minecraft:range_dispatch",
                        "property": "minecraft:use_duration",
                        "scale": 0.05,
                        "entries": [
                            {"threshold": th[0], "model": {"type": "minecraft:model", "model": states[1]}},
                            {"threshold": th[1], "model": {"type": "minecraft:model", "model": states[2]}},
                        ],
                        "fallback": {"type": "minecraft:model", "model": states[0]},
                    },
                }
        if d.get("strike_fp") or d.get("strike_tp"):
            root = _strike(ctx, where, ident, d, dict(tex_map), root)
        if d.get("icon"):
            iimg = ctx.resolve_image(d["icon"], f"{where} icon")
            if iimg is not None:
                iid = f"{ident}_icon"
                ctx.put_png(ctx.texture_path(NS, f"item/{iid}"), iimg)
                ctx.put_json(f"assets/{NS}/models/item/{iid}.json",
                             {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{iid}"}})
                ctx.add_preview("items", iid, iimg, type="icon")
                root = {
                    "type": "minecraft:select",
                    "property": "minecraft:display_context",
                    "cases": [{"when": list(d.get("icon_contexts") or ["gui"]),
                               "model": {"type": "minecraft:model", "model": f"{NS}:item/{iid}"}}],
                    "fallback": root,
                }
        if typ in PARENTS and any(fnmatch.fnmatchcase(ident, pat) for pat in dim_patterns):
            did = f"{ident}_dim"
            ctx.put_png(ctx.texture_path(NS, f"item/{did}"), _dim_image(ctx, img))
            ctx.put_json(f"assets/{NS}/models/item/{did}.json",
                         {"parent": PARENTS[typ], "textures": {"layer0": f"{NS}:item/{did}"}})
            root = {"type": "minecraft:select", "property": "minecraft:custom_model_data", "index": 0,
                    "cases": [{"when": "dim", "model": {"type": "minecraft:model", "model": f"{NS}:item/{did}"}}],
                    "fallback": root}
            dimmed.append(ident)
        overlays = _cmd_overlays(ctx, where, d.get("cmd_overlays"))
        if overlays:
            root = {"type": "minecraft:composite", "models": [root] + overlays}
        definition = {"model": root}
        for flag in DEF_FLAGS:
            if flag in d:
                definition[flag] = d[flag]
        ctx.put_json(f"assets/{NS}/items/{ident}.json", definition)
        ids.append(ident)
    ctx.manifest["item_models"] = sorted(f"{NS}:{i}" for i in ids)
    ctx.manifest["item_models_dim"] = sorted(f"{NS}:{i}" for i in dimmed)


#: Share of the strike after which each pose ends: thrown back fast, full reach at 2/7 (WhipMotion.REACH), drawn in slower.
STRIKE_ENDS = (0.09, 0.18, 0.28, 0.5, 0.67, 0.83, 0.999)


def _lean(node, digits=3):
    if isinstance(node, dict):
        return {k: _lean(v) for k, v in node.items() if not (k == "name" and "faces" in node)}
    if isinstance(node, list):
        return [_lean(v) for v in node]
    if isinstance(node, float):
        node = round(node, digits)
        return int(node) if node == int(node) else node
    return node


def _strike(ctx, where, ident, d, tex_map, rest):
    """``strike_fp`` / ``strike_tp``: the poses of a lashing weapon, first and third person. The wielder's own
    client plays them off the item cooldown (gg.resona.clazz.engine.WhipMotion sets it), other viewers get the pose by
    name in ``custom_model_data.strings[0]`` ("strike_<n>") of the equipment packet."""
    refs = {}
    for view in ("fp", "tp"):
        refs[view] = []
        for n, src in enumerate(d.get(f"strike_{view}") or []):
            p = ctx.rp / "models" / f"{src}.json"
            if not p.exists():
                ctx.error(f"{where}: missing 3D model resourcepack/models/{src}.json (strike_{view} {n})")
                return rest
            m = {k: v for k, v in json.loads(p.read_text(encoding="utf-8")).items() if k not in STRIP_MODEL_KEYS}
            m["textures"] = dict(tex_map)
            _validate_elements(ctx, f"{where} strike_{view} {n}", m)
            ctx.put_json(f"assets/{NS}/models/item/{ident}_strike_{view}{n}.json", m)
            refs[view].append({"type": "minecraft:model", "model": f"{NS}:item/{ident}_strike_{view}{n}"})
    n = len(refs["fp"])
    if n != len(refs["tp"]) or n != len(STRIKE_ENDS):
        ctx.error(f"{where}: strike_fp and strike_tp need {len(STRIKE_ENDS)} poses each")
        return rest
    own = lambda poses: {"type": "minecraft:range_dispatch", "property": "minecraft:cooldown", "fallback": rest,
                         "entries": [{"threshold": round(1 - STRIKE_ENDS[i], 4), "model": poses[i]} for i in reversed(range(n))]}
    seen = {"type": "minecraft:select", "property": "minecraft:custom_model_data", "index": 0, "fallback": own(refs["tp"]),
            "cases": [{"when": f"strike_{i}", "model": refs["tp"][i]} for i in range(n)]}
    return {"type": "minecraft:select", "property": "minecraft:display_context", "fallback": seen,
            "cases": [{"when": ["firstperson_righthand", "firstperson_lefthand"], "model": own(refs["fp"])}]}


def _cmd_overlays(ctx, where, spec):
    """``cmd_overlays: [{index: N, cases: {<string>: <item id>}}]``: extra models drawn on top of the item, each chosen
    by ``custom_model_data.strings[N]`` (no match = nothing). Used by the constellation nodes to draw their links per
    direction (docs/modules/progression.md 7.3). Index 0 stays reserved for the ``dim`` UI state."""
    if not spec:
        return []
    out = []
    for n, ov in enumerate(spec):
        idx = ov.get("index") if isinstance(ov, dict) else None
        cases = ov.get("cases") if isinstance(ov, dict) else None
        if not isinstance(idx, int) or idx < 1 or not isinstance(cases, dict) or not cases:
            ctx.error(f"{where}: cmd_overlays {n}: needs index >= 1 and cases: {{value: item id}}")
            continue
        out.append({"type": "minecraft:select", "property": "minecraft:custom_model_data", "index": idx,
                    "cases": [{"when": str(k), "model": {"type": "minecraft:model", "model": f"{NS}:item/{v}"}}
                              for k, v in cases.items()],
                    "fallback": {"type": "minecraft:empty"}})
    return out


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
    from . import dye_zones
    ids = []
    seen = {}
    zone_table = dye_zones.load(ctx)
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
        zones = dye_zones.zones_for(zone_table, ident)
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
            layer_zones = dye_zones.for_layer(zones, key)
            if layer_zones and not dye:
                ov = dye_zones.overlay(ctx, img, layer_zones, f"{where} layer {key}")
                if ov is not None:  # wardrobe dye: drawn only while the item has dyed_color
                    ctx.put_png(ctx.texture_path(NS, f"entity/equipment/{layer_type}/{ident}_dye"), ov,
                                palette_check=False)  # a tint mask, not a picture
                    layers[layer_type].append({"texture": f"{NS}:{ident}_dye", "dyeable": {}})
        if not layers:
            ctx.error(f"{where}: no layers declared")
            continue
        ctx.put_json(f"assets/{NS}/equipment/{ident}.json", {"layers": layers})
        ids.append(ident)
    ctx.manifest["equipment"] = sorted(f"{NS}:{i}" for i in ids)
