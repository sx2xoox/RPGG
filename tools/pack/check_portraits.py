#!/usr/bin/env python3
"""Dialogue portrait coverage (docs/modules/npc_presentation.md §6.3). Warnings, not errors.

    python3 tools/pack/check_portraits.py      print the warnings (the pack build runs the same check)

* an NPC that speaks on the dialogue screen (owns or speaks in a dialogue, or is a quest NPC) with neither a skin
  (resourcepack/npc_skins.yml) nor a hand-finished portrait (resourcepack/textures/portrait/<id>.png): the player
  sees the kind emblem ``generic_<kind>``;
* resourcepack/glyphs/portraits.yml out of date with the content (a portrait or a requested mood missing, or a
  glyph for an NPC that no longer speaks): run ``python3 tools/pack/gen/portraits.py --write-decl``.
"""
from __future__ import annotations

import sys
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
if str(HERE) not in sys.path:
    sys.path.insert(0, str(HERE))


def issues(root: Path) -> list[str]:
    from gen.portraits import DECL, expected_glyphs, portrait_id
    rp = root / "resourcepack"
    want, info = expected_glyphs(root)
    out = []
    for nid in info["talk"]:
        pid = portrait_id(nid, info["npcs"][nid])
        if nid not in info["skins"] and not (rp / "textures" / "portrait" / f"{pid}.png").exists():
            out.append(f"NPC '{nid}' speaks in dialogue but has neither a skin nor a portrait "
                       f"(the dialogue shows its kind emblem)")
    decl = rp / DECL
    have = {}
    if decl.exists():
        with open(decl, encoding="utf-8") as f:
            have = (yaml.safe_load(f) or {}).get("glyphs") or {}
    want_names = {n for n, _ in want}
    missing = sorted(want_names - set(have))
    extra = sorted(n for n in set(have) - want_names)
    if missing:
        out.append(f"{DECL} lacks {len(missing)} portrait(s) ({', '.join(missing[:6])}{' ...' if len(missing) > 6 else ''}): "
                   f"run python3 tools/pack/gen/portraits.py --write-decl")
    if extra:
        out.append(f"{DECL} declares {len(extra)} portrait(s) no speaker needs ({', '.join(extra[:6])}"
                   f"{' ...' if len(extra) > 6 else ''}): run python3 tools/pack/gen/portraits.py --write-decl")
    for (pid, mood) in sorted(info["moods"]):
        from gen.portraits import MOODS
        if mood not in MOODS:
            out.append(f"a dialogue asks portrait '{pid}' for unknown mood '{mood}' ({', '.join(MOODS)})")
    return out


def check(ctx):
    for msg in issues(ctx.root):
        ctx.warn(msg)


def main():
    root = HERE.parent.parent
    msgs = issues(root)
    for m in msgs:
        print(f"warning: {m}")
    print(f"{len(msgs)} warning(s)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
