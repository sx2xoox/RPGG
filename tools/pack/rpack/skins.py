"""NPC skins (resourcepack/npc_skins.yml -> assets/resona/textures/entity/npc/<id>.png).

Declaration (written by tools/pack/art/npc_skins.py)::

    skins:
      garon: {model: wide, region: lumen_harbor, kind: merchant, src: entity/npc/garon.png, hat: npc/straw_hat}

The plugin (gg.resona.npc.runtime.NpcEntities.profile) points a mannequin's profile texture at
``resona:entity/npc/<id>`` only when the bundled pack contains that file, so a skin is live as soon as it is built.

Checks (docs/modules/npc_presentation.md §3.1, §3.7): 64x64; every body-layer face texel opaque (pack textures are
not made opaque by the client the way downloaded skins are, a clear texel is a hole); alpha 0 or 255 only;
slim skins leave the unused 4th arm column clear; palette colours only (the generic palette check);
the id is an NPC in plugin content (``content/npcs``) or a listed exception (training_dummy); the model
matches the content's ``skin.model``; ``hat`` names a declared item model.
"""
from __future__ import annotations

from pathlib import Path

import numpy as np
import yaml
from PIL import Image

from .ctx import NS, BuildContext

EXTRA_IDS = {"training_dummy"}    # mannequins outside content/npcs (combat/dummy/TrainingDummies)
KINDS = {"merchant", "facility", "trainer", "rift", "guard", "villager", "prop"}


def _boxes(slim: bool):
    a = 3 if slim else 4
    return {
        # name: (u, v, w, h, d, outer)
        "head": (0, 0, 8, 8, 8, False), "hat": (32, 0, 8, 8, 8, True),
        "body": (16, 16, 8, 12, 4, False), "jacket": (16, 32, 8, 12, 4, True),
        "rarm": (40, 16, a, 12, 4, False), "rsleeve": (40, 32, a, 12, 4, True),
        "larm": (32, 48, a, 12, 4, False), "lsleeve": (48, 48, a, 12, 4, True),
        "rleg": (0, 16, 4, 12, 4, False), "rpants": (0, 32, 4, 12, 4, True),
        "lleg": (16, 48, 4, 12, 4, False), "lpants": (0, 48, 4, 12, 4, True),
    }


def _face_mask(slim: bool):
    """(body-layer mask, all-used mask) of the texels the client samples."""
    body = np.zeros((64, 64), bool)
    used = np.zeros((64, 64), bool)
    for _, (u, v, w, h, d, outer) in _boxes(slim).items():
        m = np.zeros((64, 64), bool)
        m[v:v + d, u + d:u + d + 2 * w] = True          # top + bottom
        m[v + d:v + d + h, u:u + 2 * d + 2 * w] = True  # four sides
        used |= m
        if not outer:
            body |= m
    return body, used


def _content_npcs(root: Path):
    out = {}
    for p in sorted((root / "plugin" / "src" / "main" / "resources" / "content" / "npcs").glob("*.yml")):
        with open(p, encoding="utf-8") as f:
            data = yaml.safe_load(f) or {}
        for ident, d in data.items():
            if isinstance(d, dict):
                out[str(ident)] = d
    return out


def _event_skins(root: Path):
    """Mannequin skins used by world events (adventure module: wandering merchants, caravan masters).
    Maps skin id -> 'slim' | 'wide' from `skin:` / `slim:` keys anywhere in content/world_events/*.yml."""
    out = {}

    def walk(node):
        if isinstance(node, dict):
            sk = node.get("skin")
            if isinstance(sk, str) and sk:
                out[sk] = "slim" if node.get("slim") else "wide"
            for v in node.values():
                walk(v)
        elif isinstance(node, list):
            for v in node:
                walk(v)

    for p in sorted((root / "plugin" / "src" / "main" / "resources" / "content" / "world_events").glob("*.yml")):
        with open(p, encoding="utf-8") as f:
            walk(yaml.safe_load(f) or {})
    return out


def build_npc_skins(ctx: BuildContext):
    path = ctx.rp / "npc_skins.yml"
    if not path.exists():
        return
    with open(path, encoding="utf-8") as f:
        decl = (yaml.safe_load(f) or {}).get("skins") or {}
    content = _content_npcs(ctx.root)
    events = _event_skins(ctx.root)
    item_defs = {p[len(f"assets/{NS}/items/"):-5] for p in ctx.files if p.startswith(f"assets/{NS}/items/")}
    ids = []
    for ident, d in decl.items():
        where = f"resourcepack/npc_skins.yml: {ident}"
        d = d or {}
        model = d.get("model")
        if model not in ("wide", "slim"):
            ctx.error(f"{where}: model must be wide or slim")
            continue
        if d.get("kind") not in KINDS:
            ctx.error(f"{where}: kind must be one of {sorted(KINDS)}")
        if ident in events and ident not in content:
            if events[ident] != model:
                ctx.error(f"{where}: model {model} but content/world_events says {events[ident]}")
        elif ident not in content and ident not in EXTRA_IDS:
            ctx.error(f"{where}: no NPC '{ident}' in plugin content/npcs or content/world_events")
        elif ident in content:
            cm = str(((content[ident].get("skin") or {}).get("model")) or "wide")
            if cm != model:
                ctx.error(f"{where}: model {model} but content/npcs says {cm}")
        hat = d.get("hat")
        if hat and hat not in item_defs:
            ctx.error(f"{where}: hat '{hat}' is not a declared item model")
        src = d.get("src") or f"entity/npc/{ident}.png"
        img = ctx.resolve_image({"png": src}, where)
        if img is None:
            continue
        if img.size != (64, 64):
            ctx.error(f"{where}: skin is {img.width}x{img.height}, must be 64x64")
            continue
        a = np.asarray(img)[..., 3]
        body, used = _face_mask(model == "slim")
        holes = int(((a < 255) & body).sum())
        if holes:
            ys, xs = np.nonzero((a < 255) & body)
            ctx.error(f"{where}: {holes} body-layer texel(s) not opaque (e.g. {xs[0]},{ys[0]}): they show as holes")
        semi = int(((a > 0) & (a < 255)).sum())
        if semi:
            ctx.error(f"{where}: {semi} semi-transparent texel(s); outer-layer alpha must be 0 or 255")
        if model == "slim":
            stray = int(((a > 0) & ~used).sum())
            if stray:
                ctx.error(f"{where}: {stray} texel(s) outside the slim UV net (4th arm column must stay clear)")
        ctx.put_png(ctx.texture_path(NS, f"entity/npc/{ident}"), img)
        ctx.add_preview("npc_skins", ident, img, model=model)
        ids.append(ident)
    # NPCs without a skin show their vanilla fallback (planned NPCs get one when their content lands, §9)
    ctx.manifest["npc_skins"] = sorted(ids)
    ctx.manifest["npc_skins_missing"] = sorted(set(content) - set(decl))
