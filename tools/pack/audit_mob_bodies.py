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
    by the rig itself (the region remake rigs draw weapon and head in the model; mob_remake.md),
  - has no walk frame and no surge/bob movement, or no attack frame on any part.

Run: python3 tools/pack/audit_mob_bodies.py
"""
from __future__ import annotations

import glob
import sys
from pathlib import Path

import yaml

ROOT = Path(__file__).resolve().parents[2]
MODELS = ROOT / "resourcepack" / "models"


def model_exists(model_id: str) -> bool:
    return (MODELS / f"{model_id}.json").exists()


def main() -> int:
    mobs: dict[str, dict] = {}
    for f in sorted(glob.glob(str(ROOT / "plugin/src/main/resources/content/mobs/*.yml"))):
        d = yaml.safe_load(Path(f).read_text(encoding="utf-8")) or {}
        for k, v in (d.get("mobs") or d).items():
            if isinstance(v, dict) and "entity" in v:
                mobs[k] = v
    problems: list[str] = []
    for ident, v in sorted(mobs.items()):
        body = v.get("body") or {}
        if body.get("hide_base") is False:
            problems.append(f"{ident}: hide_base false - vanilla body/pose visible")
        parts = body.get("parts") or []
        if not parts and v.get("nameplate") is False and "summoned" in (v.get("tags") or []):
            continue  # the hit box of a prop a boss rule puts down
        if not parts:
            problems.append(f"{ident}: no body parts")
            continue
        for slot, spec in (v.get("equipment") or {}).items():
            spec = {"material": spec} if isinstance(spec, str) else (spec or {})
            if spec.get("asset"):
                problems.append(f"{ident}: equipment shell asset {spec['asset']} on {slot}")
            else:
                problems.append(f"{ident}: {slot} item would show on the hidden base - carry it in the rig")
        for part in parts:
            for model_id in [part.get("model")] + list(part.get("walk") or []) + [part.get("attack")]:
                if model_id and not model_exists(model_id):
                    problems.append(f"{ident}: model {model_id} missing from resourcepack/models")
        if not any(p.get("walk") for p in parts) and not body.get("bob") and v.get("move") != "surge":
            problems.append(f"{ident}: no walk frames and no surge/bob movement")
        if not any(p.get("attack") for p in parts):
            problems.append(f"{ident}: no attack/cast frame on any part")
    print(f"audited {len(mobs)} mobs")
    if problems:
        print(f"{len(problems)} problem(s):")
        for p in problems:
            print(f"  - {p}")
        return 1
    print("OK: 0 mobs show a vanilla body/pose/item; all rigs have walk frames (or surge/bob) + attack/cast frames")
    return 0


if __name__ == "__main__":
    sys.exit(main())
