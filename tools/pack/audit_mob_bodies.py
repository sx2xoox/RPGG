#!/usr/bin/env python3
"""Audit: every mob must show only a fully custom rig body (docs/modules/mob_bodies.md §6.9/§6.10).

Fails (exit 1) if any of the 99 content mobs:
  - does not hide its base entity (body.hide_base false; absent = parser default true),
  - has no body parts, or any part model / walk / attack frame model is missing from
    resourcepack/models/ (a missing main model leaves the vanilla base visible at runtime,
    BodyRigs.drawable; a missing side part silently drops that part),
  - wears an equipment shell asset (chest/legs/feet/body `asset:` - a vanilla-posed layer),
  - wears equipment without a custom model (the vanilla carrier item would show), or whose
    equipment model has no item definition in resourcepack/items/ (runtime falls back to the
    vanilla carrier, EquipSpec) - except the two crossbowmen below, whose vanilla crossbow
    is kept on purpose for the pillager aim pose (mob_bodies.md §6.9),
  - has no walk frame and no squash/bob movement, or no attack frame on any part
    (documented exceptions below: squash oozes move by squash, the beetle/echo have no
    attack pose by design - see mob_bodies.md §7).

Head-slot 3D models and hand weapons are allowed (they render on the hidden base and are
custom models, not vanilla body/pose). Run: python3 tools/pack/audit_mob_bodies.py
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
# vanilla crossbow kept for the aim pose (mob_bodies.md §6.9); the only vanilla item left on a mob
VANILLA_EQUIPMENT_OK = {"field_bandit_archer", "hush_crossbowman"}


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
    for ident, v in sorted(mobs.items()):
        body = v.get("body") or {}
        if body.get("hide_base") is False:
            problems.append(f"{ident}: hide_base false - vanilla body/pose visible")
        parts = body.get("parts") or []
        if not parts:
            problems.append(f"{ident}: no body parts")
            continue
        for slot, spec in (v.get("equipment") or {}).items():
            if isinstance(spec, dict) and spec.get("asset"):
                problems.append(f"{ident}: equipment shell asset {spec['asset']} on {slot}")
            elif isinstance(spec, dict) and spec.get("model"):
                if spec["model"] not in item_defs and not model_exists(spec["model"]):
                    problems.append(f"{ident}: equipment model {spec['model']} on {slot} has no "
                                    "item definition - vanilla carrier would show")
            elif ident not in VANILLA_EQUIPMENT_OK:
                problems.append(f"{ident}: equipment on {slot} has no custom model - vanilla item visible")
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
    print(f"audited {len(mobs)} mobs")
    if problems:
        print(f"{len(problems)} problem(s):")
        for p in problems:
            print(f"  - {p}")
        return 1
    print("OK: 0 mobs show a vanilla body/pose; all rigs have walk + attack/cast frames "
          f"(exceptions: {len(NO_ATTACK_OK)} squash/spin/bob mobs, see docstring)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
