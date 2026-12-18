#!/usr/bin/env python3
"""Codex monster portraits ``gui/codex/mob/<id>`` (progression CodexMenu, docs/ART.md "도감 몬스터 초상").

    python3 tools/pack/art/codex_portraits.py            # sprites + resourcepack/items/codex_portraits.yml + previews
    python3 tools/pack/art/codex_portraits.py --preview  # previews only (resourcepack/build/previews/codex/)
    python3 tools/pack/art/codex_portraits.py --only rat # limit the zoom sheet to ids containing a substring

Every codex monster gets one 16x16 framed bust. The frame is shared so the 7x5 codex list reads as one set:

* outline ink.1, corners cut; a one-texel rim whose metal is the monster's rank
  (normal steel, elite gold, champion violet, boss gold + red corner gems, world boss gold + resonance-cyan gems);
* the 12x12 field is the monster's zone colour, lighter in the upper half (the zone band of docs/modules/
  mob_bodies.md 3.1: fields moss, rustwood rust-black, dunes sea-glass teal, tundra indigo, mire bog teal, deep violet,
  belfry dusk amber - picked so the warm sand and bog bodies stand off their field), with a one-texel cast shadow under the top and left rim (light from the top-left);
* the bust is a hand-drawn 14x14 motif laid over the rim + field. Below the middle row the rim crops the bust
  (shoulders end at the frame); above it horns, ears, hat brims and crowns may break out over the rim, which
  is what gives each portrait its own silhouette at 1x.

Motif rows: '.' empty (gets the automatic ink.1 outline when it touches the bust), '_' empty without an
outline, '*' forced outline, 'o' ink.1 drawn, other characters = keys of the portrait's key map. Digits are
reserved for the frame. Every portrait follows its in-world body brief (docs/modules/mob_bodies.md 5): the same
silhouette motif, materials and single accent colour, so the codex entry matches the monster you fought.
Variants (09_variants) and rares (10_rares) reuse their base drawing with the brief's recolour and marks.
"""
from __future__ import annotations

import argparse
import shutil
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(ROOT / "tools" / "pack"))

SPRITES = ROOT / "resourcepack" / "sprites" / "item" / "codex" / "mob"
ITEMS = ROOT / "resourcepack" / "items" / "codex_portraits.yml"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "codex"
MOBS = ROOT / "plugin" / "src" / "main" / "resources" / "content" / "mobs"

N4 = ((-1, 0), (1, 0), (0, -1), (0, 1))

# ----------------------------------------------------------------------------------------------- frame
RIMS = {   # glint, lit, shade
    "normal": ("steel.2", "steel.1", "steel.0"),
    "elite": ("gold.5", "gold.4", "gold.2"),
    "champion": ("epic.3", "epic.2", "epic.1"),
    "boss": ("gold.5", "gold.4", "gold.2"),
    "world_boss": ("gold.5", "gold.4", "gold.2"),
}
GEMS = {"boss": ("hp.3", "hp.2"), "world_boss": ("cyan.5", "cyan.3")}
FIELDS = {  # upper half, lower half (+ cast shadow uses the lower colour)
    "fields": ("dye_moss.1", "dye_moss.0"),
    "rustwood": ("rust.0", "ink.1"),
    "dunes": ("cyan.1", "cyan.0"),
    "tundra": ("dye_indigo.1", "dye_indigo.0"),
    "mire": ("set.1", "set.0"),
    "deep": ("vio.1", "vio.0"),
    "belfry": ("legendary.1", "cloth.1"),
}
FILE_ZONE = {"01": "fields", "02": "rustwood", "03": "dunes", "04": "tundra", "05": "mire", "06": "deep",
             "07": "belfry", "08": "belfry"}
FIELD_CH = set("567")


def frame(rank, zone):
    """16x16 frame rows + keys. 1 outline, 2 glint, 3 rim lit, 4 rim shade, 5/6 field, 7 field shadow,
    8/9 corner gem."""
    g = [["."] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            if x in (0, 15) and y in (0, 15):
                continue
            if x in (0, 15) or y in (0, 15) or (x in (1, 14) and y in (1, 14)):
                g[y][x] = "1"
            elif x == 1 or y == 1:
                g[y][x] = "2" if (x, y) in ((2, 1), (3, 1), (1, 2), (1, 3)) else "3"
            elif x == 14 or y == 14:
                g[y][x] = "4"
            elif x == 2 or y == 2:
                g[y][x] = "7"
            else:
                g[y][x] = "5" if y <= 7 else "6"
    hi, mid, lo = RIMS[rank]
    top, bot = FIELDS[zone]
    keys = {"1": "ink.1", "2": hi, "3": mid, "4": lo, "5": top, "6": bot, "7": bot}
    if rank in GEMS:
        for cx, cy in ((1, 1), (14, 1), (1, 14), (14, 14)):
            g[cy][cx] = "9" if (cx, cy) == (1, 1) else "8"
        keys["8"], keys["9"] = GEMS[rank][1], GEMS[rank][0]
    return g, keys


def compose(rows, rank, zone):
    """Lay the 14x14 motif over the frame at (1, 1). Returns 16 rows (keys are frame digits + motif keys)."""
    rows = [r.ljust(14, ".") for r in rows] + ["." * 14] * (14 - len(rows))
    assert len(rows) == 14 and all(len(r) == 14 for r in rows), [len(r) for r in rows]
    g, fkeys = frame(rank, zone)

    def drawable(x, y):           # absolute coordinates
        if x in (0, 15) or y in (0, 15):
            return False
        if x in (1, 14) or y in (1, 14):
            return y <= 7          # breaks out over the rim only in the upper half
        return True

    def filled(mx, my):
        if not (0 <= mx < 14 and 0 <= my < 14):
            return False
        ch = rows[my][mx]
        return ch not in "._*o" and drawable(mx + 1, my + 1)

    out = [r[:] for r in g]
    for my in range(14):
        for mx in range(14):
            ch = rows[my][mx]
            x, y = mx + 1, my + 1
            if not drawable(x, y):
                continue
            if ch == "*" or ch == "o":
                out[y][x] = "o"
            elif ch == "_":
                pass
            elif ch == ".":
                if any(filled(mx + dx, my + dy) for dx, dy in N4):
                    if g[y][x] in FIELD_CH or (y <= 7 and g[y][x] in "234"):
                        out[y][x] = "o"
            else:
                out[y][x] = ch
    return ["".join(r) for r in out], fkeys


# -------------------------------------------------------------------------------------------- registry
BASE_KEYS = {"o": "ink.1", "k": "ink.0", "n": "ink.2", "w": "parch.5"}
PORTRAITS: dict[str, dict] = {}


def ramp(letters, name, idx):
    """ramp("ABC", "leather", (3, 2, 1)) -> {"A": "leather.3", ...}; letters are written lit -> dark."""
    assert len(letters) == len(idx)
    return {ch: f"{name}.{i}" for ch, i in zip(letters, idx)}


def add(mid, rows, keys, note, zone=None):
    assert mid not in PORTRAITS, mid
    rows = list(rows)
    assert len(rows) == 14, f"{mid}: {len(rows)} rows"
    for i, r in enumerate(rows):
        assert len(r) == 14, f"{mid}: row {i} has {len(r)} cols: {r!r}"
    PORTRAITS[mid] = {"rows": list(rows), "keys": dict(keys), "note": note, "zone": zone}


def variant(mid, base, keys, note, patch=None, zone=None):
    """Recolour of ``base``. ``patch`` = list of (row, string) overlays where '?' keeps the base pixel."""
    b = PORTRAITS[base]
    rows = [r.ljust(14, ".") for r in b["rows"]] + ["." * 14] * (14 - len(b["rows"]))
    for (ry, s) in patch or ():
        r = list(rows[ry])
        for i, ch in enumerate(s):
            if ch != "?":
                r[i] = ch
        rows[ry] = "".join(r)
    k = dict(b["keys"])
    k.update(keys)
    add(mid, rows, k, note, zone=zone or b["zone"])


REGION_HEADERS = {"속삭이는 들판": "fields", "녹슨 숲": "rustwood", "유리 사구": "dunes", "숨죽인 설원": "tundra",
                  "잿빛 늪": "mire", "텅 빈 심층": "deep", "무너진 종탑": "belfry"}


def header_zones(text):
    """09_variants / 10_rares group their monsters under region comment headers: id -> zone."""
    out, zone = {}, None
    for line in text.splitlines():
        if line.startswith("#"):
            for name, z in REGION_HEADERS.items():
                if name in line:
                    zone = z
        elif line and not line[0].isspace() and line.rstrip().endswith(":") and zone:
            out[line.rstrip()[:-1]] = zone
    return out


def content_mobs():
    """id -> (rank, zone) for every codex monster in content/mobs/*.yml."""
    import yaml
    out = {}
    for f in sorted(MOBS.glob("*.yml")):
        text = f.read_text(encoding="utf-8")
        hz = header_zones(text)
        d = yaml.safe_load(text)
        mobs = d.get("mobs", d) if isinstance(d, dict) else d
        items = mobs.items() if isinstance(mobs, dict) else [(m.get("id"), m) for m in mobs]
        for mid, m in items:
            if not isinstance(m, dict) or not m.get("codex"):
                continue
            out[mid] = (m.get("rank") or "normal", FILE_ZONE.get(f.name[:2]) or hz.get(mid))
    return out


def build():
    sys.modules.setdefault("codex_portraits", sys.modules[__name__])   # run as a script: one registry
    import codex_portraits_a  # noqa: F401  fields + rustwood
    import codex_portraits_b  # noqa: F401  dunes + tundra
    import codex_portraits_c  # noqa: F401  mire + deep
    import codex_portraits_d  # noqa: F401  belfry + world boss + variants + rares
    mobs = content_mobs()
    icons = []
    for mid, (rank, fzone) in mobs.items():
        if mid not in PORTRAITS:
            continue
        p = PORTRAITS[mid]
        zone = p["zone"] or fzone
        px, fkeys = compose(p["rows"], rank, zone)
        keys = dict(BASE_KEYS)
        keys.update(p["keys"])
        keys.update(fkeys)
        used = {ch for r in px for ch in r if ch != "."}
        missing = used - set(keys)
        assert not missing, f"{mid}: keys missing for {sorted(missing)}"
        icons.append({"id": mid, "px": px, "keys": {k: keys[k] for k in used}, "note": p["note"],
                      "rank": rank, "zone": zone})
    return icons, mobs


def sprite_yaml(ic):
    out = [f"# gui/codex/mob/{ic['id']} - {ic['rank']} / {ic['zone']}: {ic['note']}",
           "# Generated by tools/pack/art/codex_portraits.py (hand-drawn bust + shared frame); edit there and re-run.",
           "keys:"]
    for k in sorted(ic["keys"], key=lambda s: (s.isdigit(), not s.isalpha(), s.lower(), s)):
        out.append(f'  "{k}": {ic["keys"][k]}')
    out.append("pixels: |")
    out += ["  " + r for r in ic["px"]]
    return "\n".join(out) + "\n"


def write(icons):
    if SPRITES.exists():
        shutil.rmtree(SPRITES)
    SPRITES.mkdir(parents=True)
    for ic in icons:
        (SPRITES / f"{ic['id']}.yml").write_text(sprite_yaml(ic), encoding="utf-8")
    lines = ["# Codex monster portraits (progression CodexMenu: Ui.icon(\"gui/codex/mob/\" + id)). One framed 16x16 bust per",
             "# codex monster; sprites resourcepack/sprites/item/codex/mob/ authored with tools/pack/art/codex_portraits.py.",
             "defaults: {type: generated}",
             "items:"]
    for ic in sorted(icons, key=lambda i: i["id"]):
        lines.append(f"  gui/codex/mob/{ic['id']}: {{texture: {{sprite: item/codex/mob/{ic['id']}}}}}")
    ITEMS.write_text("\n".join(lines) + "\n", encoding="utf-8")


def render(ic, pal):
    from PIL import Image
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, r in enumerate(ic["px"]):
        for x, ch in enumerate(r):
            if ch != ".":
                im.putpixel((x, y), pal.rgba(ic["keys"][ch]))
    return im


def previews(icons, only=None):
    from PIL import Image, ImageDraw
    from rpack.palette import Palette
    pal = Palette(ROOT / "resourcepack" / "palette.yml")
    PREVIEW.mkdir(parents=True, exist_ok=True)
    outs = []
    # 1) codex-size sheet: every portrait in an 18 px menu well at x2 and x3 (GUI scale 2 / 3), grouped by zone
    order = list(FIELDS)
    sel = [ic for ic in icons if not only or any(o in ic["id"] for o in only)]
    for s in (2, 3):
        cols = 11
        rows = (len(sel) + cols - 1) // cols
        S = Image.new("RGBA", (cols * 18 * s + 8, rows * 18 * s + 8), pal.rgba("ink.3"))
        for n, ic in enumerate(sorted(sel, key=lambda i: (order.index(i["zone"]), i["id"]))):
            x0, y0 = 4 + (n % cols) * 18 * s, 4 + (n // cols) * 18 * s
            S.paste(pal.rgba("ink.1"), (x0, y0, x0 + 18 * s, y0 + s))
            S.paste(pal.rgba("ink.1"), (x0, y0, x0 + s, y0 + 18 * s))
            S.paste(pal.rgba("ink.2"), (x0 + s, y0 + s, x0 + 18 * s, y0 + 18 * s))
            S.alpha_composite(render(ic, pal).resize((16 * s, 16 * s), Image.NEAREST), (x0 + s, y0 + s))
        p = PREVIEW / f"codex_portraits_x{s}.png"
        S.save(p)
        outs.append(p)
    # 2) zoom sheet with names (x8) for review
    k = 8
    cols = 8
    cw, ch = 16 * k + 8, 16 * k + 16
    rows = (len(sel) + cols - 1) // cols
    S = Image.new("RGBA", (cols * cw + 8, rows * ch + 8), (20, 18, 20, 255))
    d = ImageDraw.Draw(S)
    for n, ic in enumerate(sorted(sel, key=lambda i: (order.index(i["zone"]), i["id"]))):
        x0, y0 = 4 + (n % cols) * cw, 4 + (n // cols) * ch
        S.alpha_composite(render(ic, pal).resize((16 * k, 16 * k), Image.NEAREST), (x0, y0))
        d.text((x0, y0 + 16 * k + 2), ic["id"][:22], fill=(237, 230, 214, 255))
    p = PREVIEW / ("codex_portraits_zoom.png" if not only else "codex_portraits_zoom_sel.png")
    S.save(p)
    outs.append(p)
    return outs


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview", action="store_true")
    ap.add_argument("--only", nargs="*")
    a = ap.parse_args(argv)
    icons, mobs = build()
    missing = sorted(set(mobs) - {i["id"] for i in icons})
    print(f"{len(icons)} portraits, {len(missing)} codex monsters without one: {' '.join(missing)}")
    if not a.preview and not a.only:
        write(icons)
    for p in previews(icons, a.only):
        print(p)


if __name__ == "__main__":
    main()
