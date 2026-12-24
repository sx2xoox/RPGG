#!/usr/bin/env python3
"""Authoring helper for the 8x8 status icons (icon.status.*).

The *source of truth* is resourcepack/sprites/icon/status/<id>.yml (palette-indexed text sprites).
This helper holds the hand-placed interior drawings and writes those sprite files with a clean
4-neighbour ink.1 outline added (pixels marked '*' in a drawing force an outline pixel, '_' forbid
one). Re-run only when redesigning: python3 tools/pack/art/status_icons.py
"""
from __future__ import annotations

from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
OUT = ROOT / "resourcepack" / "sprites" / "icon" / "status"

# id -> (comment, keys, 8x8 drawing). Letters are palette keys; '.' empty.
ICONS = {
    "burn": ("Burn - flame licking up and to the right; hot gold core low in the flame.",
             {"a": "fire.2", "b": "fire.1", "c": "fire.0", "y": "gold.5", "r": "hp.1"},
             [
                 "........",
                 "...b....",
                 "...ab..b",
                 "..abb.bc",
                 "..aybbc.",
                 ".abyybc.",
                 ".bayybc.",
                 "..rccr..",
             ]),
    "chill": ("Chill - six-armed frost flake, white core, light arms, deep tips.",
              {"w": "frost.2", "l": "frost.1", "d": "frost.0"},
              [
                  "........",
                  "...l....",
                  ".l.l.l..",
                  "..lwl...",
                  ".lwwwl..",
                  "..lwl...",
                  ".d.l.d..",
                  "...d....",
              ]),
    "freeze": ("Freeze - solid ice block: lit top/left rim, deep bottom/right rim, one diagonal glint.",
               {"w": "frost.2", "a": "frost.1", "b": "frost.0", "d": "cyan.2"},
               [
                  "........",
                  ".wwwwwa.",
                  ".wawaab.",
                  ".aawaab.",
                  ".aaawab.",
                  ".aaaaab.",
                  ".abbbbd.",
                  "........",
              ]),
    "shock": ("Shock - zig-zag bolt, bright face on the left of each stroke.",
              {"a": "lightning.2", "b": "lightning.1", "c": "lightning.0"},
              [
                  "........",
                  "....ab..",
                  "...ab...",
                  "..abbb..",
                  "....bc..",
                  "...bc...",
                  "..bc....",
                  "........",
              ]),
    "bleed": ("Bleed - single blood drop: 1 px tip, round belly, sheen top-left, deep core bottom-right.",
              {"a": "hp.3", "b": "hp.2", "c": "hp.1", "d": "hp.0"},
              [
                  "........",
                  "...b....",
                  "..abc...",
                  ".aabbc..",
                  ".abbbc..",
                  ".bbbcc..",
                  "..ccd...",
                  "........",
              ]),
    "stun": ("Stun - four-point star burst with two orbiting sparks.",
             {"w": "parch.5", "a": "gold.5", "b": "gold.4", "c": "gold.2"},
             [
                  "........",
                  "...ab...",
                  ".aawbbc.",
                  "..abbc..",
                  "..abbc..",
                  ".ab..bc.",
                  "........",
                  "........",
              ]),
    "erosion": ("Erosion - a violet crescent eaten away towards the lower right, crumbs falling off.",
                {"w": "void.2", "a": "void.1", "b": "void.0", "d": "vio.2"},
                [
                    "........",
                    "..waa...",
                    ".waab...",
                    ".wab..b.",
                    ".aab....",
                    ".abbb.d.",
                    "..bbd...",
                    "........",
                ]),
    "brand": ("Brand - a burning gold cross-star branded on the target, white heart.",
              {"w": "holy.2", "a": "holy.1", "b": "holy.0"},
              [
                  "........",
                  "...a....",
                  "...w....",
                  ".awwwab.",
                  "...w....",
                  "...a....",
                  "...b....",
                  "........",
              ]),
    "ward": ("Ward - heater shield of holy light in a gold rim.",
             {"r": "gold.5", "s": "gold.4", "t": "gold.2", "a": "holy.2", "b": "holy.1", "c": "holy.0"},
             [
                 "........",
                 ".rrrrs..",
                 ".rabct..",
                 ".raabt..",
                 ".sbbct..",
                 "..sct...",
                 "...t....",
                 "........",
             ]),
    "weaken": ("Weaken - upright steel sword beside a falling red arrow (attack down).",
               {"w": "steel.3", "s": "steel.2", "g": "gold.3", "G": "gold.2", "h": "leather.2", "r": "hp.3",
                "R": "hp.2"},
               [
                  "........",
                  "..w.....",
                  "..w..r..",
                  "..s..r..",
                  ".gGG.R..",
                  "..h.rRR.",
                  "..h..R..",
                  "........",
              ]),
    "silence": ("Silence - a lifeless iron bell struck through by a bright red mute slash (upper right to lower left).",
                {"a": "steel.3", "b": "steel.2", "c": "steel.1", "d": "steel.0", "r": "hp.3", "R": "hp.2"},
                [
                    "........",
                    "...abr..",
                    "..abrc..",
                    "..arbc..",
                    ".arbbcc.",
                    ".R.dd...",
                    "........",
                    "........",
                ]),
    "haste": ("Haste - double chevron in lime, swept forward.",
              {"a": "xp.3", "b": "xp.2", "c": "xp.1"},
              [
                  "........",
                  ".a..a...",
                  "..b..b..",
                  "...b..b.",
                  "..c..c..",
                  ".c..c...",
                  "........",
                  "........",
              ]),
    "shield": ("Shield (absorb) - heater shield with a resonance-crystal face and steel rim.",
               {"r": "steel.3", "s": "steel.2", "t": "steel.1", "a": "cyan.5", "b": "cyan.4", "c": "cyan.3",
                "d": "cyan.2"},
               [
                   "........",
                   ".rrrrs..",
                   ".rabct..",
                   ".rbbct..",
                   ".scccd..",
                   "..sdt...",
                   "...t....",
                   "........",
               ]),
    "regen": ("Regen - green cross with a lit top-left bevel.",
              {"a": "uncommon.3", "b": "uncommon.2", "c": "uncommon.1"},
              [
                  "........",
                  "...ab...",
                  "...bc...",
                  ".aabbbc.",
                  ".bbbbcc.",
                  "...bc...",
                  "...cc...",
                  "........",
              ]),
    "empower": ("Empower - upright blade flaring orange-gold, gold guard.",
                {"w": "legendary.3", "a": "legendary.2", "g": "gold.4", "h": "leather.2", "l": "gold.3", "s": "parch.5"},
                [
                  "........",
                  "......w.",
                  ".s...wa.",
                  "..g.wa..",
                  "...ga...",
                  "..h.g...",
                  ".l......",
                  "........",
              ]),
    "fortify": ("Fortify - bronze cuirass with shoulder plates and a lit sternum ridge.",
                {"a": "bronze.3", "b": "bronze.2", "c": "bronze.1", "d": "bronze.0"},
                [
                    "........",
                    ".ab..bc.",
                    ".abbbbc.",
                    "..abbc..",
                    "..abcc..",
                    "..abcc..",
                    "...cd...",
                    "........",
                ]),
    "disrupted_echo": ("Disrupted Echo (death debuff) - violet bell split by a zig-zag crack from crown to lip.",
                       {"a": "vio.5", "b": "vio.4", "c": "vio.3", "d": "vio.2", "k": "ink.1"},
                       [
                          "........",
                          "...ab...",
                          "..abkc..",
                          "..akbc..",
                          ".aabkcc.",
                          "...dd...",
                          "........",
                          "........",
                      ]),
    "bind": ("Bind (root) - amber cord wound twice round an ankle above a leather boot.",
             {"A": "legendary.3", "a": "legendary.1", "p": "parch.3", "q": "parch.2", "h": "leather.2"},
             [
                 "........",
                 "...pq...",
                 "..AAAa..",
                 "...pq...",
                 "..AAAa..",
                 "...pqh..",
                 "...hhhh.",
                 "........",
             ]),
    "tempo": ("Tempo (dancer beat stacks) - rose eighth note with two beat dots beside it.",
              {"M": "mythic.3", "m": "mythic.2", "n": "mythic.1"},
              [
                  "........",
                  "...Mm...",
                  "...M.m..",
                  "...M....",
                  ".MMm..M.",
                  ".Mmn....",
                  "......M.",
                  "........",
              ]),
}


def outline(rows):
    h, w = len(rows), len(rows[0])
    grid = [list(r) for r in rows]
    filled = lambda y, x: 0 <= y < h and 0 <= x < w and rows[y][x] not in ".*_"  # noqa: E731
    out = []
    for y in range(h):
        line = []
        for x in range(w):
            ch = grid[y][x]
            if ch == "*":
                line.append("o")
            elif ch == "_":
                line.append(".")
            elif ch != ".":
                line.append(ch)
            elif any(filled(y + dy, x + dx) for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1))):
                line.append("o")
            else:
                line.append(".")
        out.append("".join(line))
    return out


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for sid, (comment, keys, rows) in ICONS.items():
        assert len(rows) == 8 and all(len(r) == 8 for r in rows), sid
        px = outline(rows)
        used = sorted(set("".join(px)) - {"."})
        lines = [f"# icon.status.{sid} - {comment}",
                 "# 8x8, light from the top-left, full ink.1 outline (generated by tools/pack/art/status_icons.py).",
                 "keys:", "  o: ink.1"]
        for k in sorted(keys):
            if k in used:
                lines.append(f"  {k}: {keys[k]}")
        lines.append("pixels: |")
        lines += ["  " + r for r in px]
        (OUT / f"{sid}.yml").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"wrote {len(ICONS)} sprites to {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
