#!/usr/bin/env python3
"""Audit: every mob must show only a fully custom rig body (docs/modules/mob_bodies.md §6.9/§6.10).

Fails (exit 1) if any of the 99 content mobs:
  - does not hide its base entity (body.hide_base false; absent = parser default true),
  - has no body parts, or any part model / walk / attack frame model is missing from
    resourcepack/models/ (a missing main model leaves the vanilla base visible at runtime,
    BodyRigs.drawable; a missing side part silently drops that part),
  - wears an equipment shell asset (chest/legs/feet/body `asset:` - a vanilla-posed layer),
  - shows any vanilla item on its hidden base: a hidden (invisible) base still renders its equipment on the
    invisible vanilla bones (a floating axe / crossbow / helmet beside the rig), so weapons and heads are carried
    by the rig itself (mob_bodies_weapons.py, neck parts; mob_bodies.md §6.11). The only equipment allowed is a
    plain bow / crossbow in main_hand (no model) on a vanilla-ranged mob (skeleton / pillager base, ranged, physical
    element): the vanilla ranged goal needs it, and MobFactory draws it with the empty `mob/hidden` model, which
    must be declared in resourcepack/items/,
  - has no walk frame and no squash/bob movement, or no attack frame on any part
    (documented exceptions below: squash oozes move by squash, the beetle/echo have no
    attack pose by design - see mob_bodies.md §7).

Run: python3 tools/pack/audit_mob_bodies.py
"""
from __future__ import annotations

import glob
import sys
from pathlib import Path

import yaml

ROOT = Path(__file__).resolve().parents[2]
MODELS = ROOT / "resourcepack" / "models"

# mobs whose movement is not frame-based, by design (mob_bodies.md §6.9/§7)
NO_WALK_OK = {"rust_ooze", "rust_ooze_verdigris", "ember_ooze", "ember_ooze_swollen",
              "null_ooze", "null_ooze_clear"}  # squash: true
NO_ATTACK_OK = NO_WALK_OK | {"clockwork_beetle", "hush_echo"}  # spin key / bob scroll
# launchers the vanilla ranged goals check for (MobBrain.vanillaAttack / MobFactory.keptOnHiddenBase)
LAUNCHERS = {"bow", "crossbow"}
RANGED_BASES = {"skeleton", "stray", "bogged", "wither_skeleton", "pillager"}
HIDDEN_MODEL = "mob/hidden"


def vanilla_ranged(v: dict) -> bool:
    a = v.get("attack")
    style = a if isinstance(a, str) else (a or {}).get("style") if isinstance(a, dict) else None
    element = (a or {}).get("element", "physical") if isinstance(a, dict) else "physical"
    return style == "ranged" and element == "physical" and v.get("entity") in RANGED_BASES


def model_exists(model_id: str) -> bool:
    return (MODELS / f"{model_id}.json").exists()


def item_definitions() -> set[str]:
    """Item model ids defined in resourcepack/items/*.yml (what PackModels finds in the pack)."""
    out: set[str] = set()

    def walk(node) -> None:
        if isinstance(node, dict):
            for k, v in node.items():
                if isinstance(k, str) and "/" in k:
                    out.add(k)
                walk(v)

    for f in sorted(glob.glob(str(ROOT / "resourcepack/items/*.yml"))):
        walk(yaml.safe_load(Path(f).read_text(encoding="utf-8")) or {})
    return out


def main() -> int:
    mobs: dict[str, dict] = {}
    for f in sorted(glob.glob(str(ROOT / "plugin/src/main/resources/content/mobs/*.yml"))):
        d = yaml.safe_load(Path(f).read_text(encoding="utf-8")) or {}
        for k, v in (d.get("mobs") or d).items():
            if isinstance(v, dict) and "entity" in v:
                mobs[k] = v
    item_defs = item_definitions()
    problems: list[str] = []
    launchers = 0
    for ident, v in sorted(mobs.items()):
        body = v.get("body") or {}
        if body.get("hide_base") is False:
            problems.append(f"{ident}: hide_base false - vanilla body/pose visible")
        parts = body.get("parts") or []
        if not parts:
            problems.append(f"{ident}: no body parts")
            continue
        for slot, spec in (v.get("equipment") or {}).items():
            spec = {"material": spec} if isinstance(spec, str) else (spec or {})
            if spec.get("asset"):
                problems.append(f"{ident}: equipment shell asset {spec['asset']} on {slot}")
            elif (slot != "main_hand" or spec.get("material") not in LAUNCHERS or spec.get("model")
                  or spec.get("item")):
                problems.append(f"{ident}: {slot} item would show on the hidden base - carry it in the rig")
            elif not vanilla_ranged(v):
                problems.append(f"{ident}: {slot} launcher kept but no vanilla ranged goal uses it")
            else:
                launchers += 1
        main_part = parts[0]
        for part in parts:
            for model_id in [part.get("model")] + list(part.get("walk") or []) + [part.get("attack")]:
                if model_id and not model_exists(model_id):
                    problems.append(f"{ident}: model {model_id} missing from resourcepack/models")
        if not main_part.get("walk") and not (body.get("squash") or body.get("bob")) \
                and ident not in NO_WALK_OK:
            problems.append(f"{ident}: no walk frames and no squash/bob")
        if not any(p.get("attack") for p in parts) and ident not in NO_ATTACK_OK:
            problems.append(f"{ident}: no attack/cast frame on any part")
    if launchers and HIDDEN_MODEL not in item_defs:
        problems.append(f"{HIDDEN_MODEL} is not declared in resourcepack/items/ - kept launchers would show")
    print(f"audited {len(mobs)} mobs")
    if problems:
        print(f"{len(problems)} problem(s):")
        for p in problems:
            print(f"  - {p}")
        return 1
    print(f"OK: 0 mobs show a vanilla body/pose/item ({launchers} launchers kept invisible for vanilla ranged AI); "
          "all rigs have walk + attack/cast frames "
          f"(exceptions: {len(NO_ATTACK_OK)} squash/spin/bob mobs, see docstring)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
