#!/usr/bin/env python3
"""Band weapons in 3D - the hero-weapon design language propagated to every band of every family, plus the
batch C legendaries and the batch A set weapons (docs/ART.md "무기 3D 전파").

    python3 tools/pack/art/band_weapons.py                  # write every model + atlas + icon + preview
    python3 tools/pack/art/band_weapons.py --preview        # previews only (nothing in resourcepack/ changes)
    python3 tools/pack/art/band_weapons.py greatsword_fields bow_tundra ...    # only these
    python3 tools/pack/art/band_weapons.py --family greatsword                 # one family (+ its sheet)
    python3 tools/pack/art/band_weapons.py --yml            # point weapons_{a,b,c}.yml at the 3D models

Designs live in band_a.py (greatsword, sword and shield, daggers, bow, set weapons), band_b.py (staff,
bellstaff, bellhammer, tome) and band_c.py (whip, chain sickle, war fan, twin fans, batch C legendaries);
all of them are built with the hero kit (hero_kit.py, 2 texels per unit) and the family frames of
hero_designs.py (same hold point, length and asymmetric-ornament slot per family, so one hand transform
per family fits every band).

Outputs
    resourcepack/models/weapon3d/<id>.json (+ <id>_pulling_0..2 for bows)
    resourcepack/sprites/item/weapon3d/<id>.yml          atlas
    resourcepack/sprites/item/weapon3d/icon/<id>.yml     only for icons redrawn to the 3D silhouette
    resourcepack/build/previews/weapon3d/<id>.png        review sheet (hero_weapons.sheet)
    resourcepack/build/previews/weapon3d/_<family>.png   all bands of a family side by side (profile, 3/4)
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image, ImageDraw  # noqa: E402

import hero_weapons as HW  # noqa: E402  (also sets the preview face shading)
from wb_common import ROOT, SPRITES, load_palette, write_sprite, to_image  # noqa: E402
from wb_model import render  # noqa: E402
import hero_display as HDISP  # noqa: E402
import hero_icons as HI  # noqa: E402
import band_reg as R  # noqa: E402
import band_a  # noqa: E402,F401
import band_b  # noqa: E402,F401
import band_c  # noqa: E402,F401
import band_e  # noqa: E402,F401  (redraws whip, fans, tome)
import band_f  # noqa: E402,F401  (redraws the bows)
import band_g  # noqa: E402,F401  (redraws the blades: greatsword, sword of sword and shield, daggers)
import band_h  # noqa: E402,F401  (redraws the staffs and chain sickles)

MODEL_DIR = ROOT / "resourcepack" / "models" / "weapon3d"
TEX_DIR = "item/weapon3d"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "weapon3d"
CREDIT = "RESONA - authored with tools/pack/art/band_weapons.py"
ICON_COLOURS = [(k, i) for k, n in (("ink", 7), ("parch", 6), ("gold", 6), ("cyan", 6), ("vio", 6), ("hp", 4), ("mp", 4), ("uncommon", 4),
                                    ("legendary", 4), ("mythic", 4), ("set", 4), ("fire", 3), ("frost", 3), ("lightning", 3), ("holy", 3),
                                    ("steel", 4), ("bronze", 4), ("wood", 4), ("leather", 4), ("rust", 4), ("ash", 5)) for i in range(n)]
BANDS = ("fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry", "resonant")


def drawn_icon(m, fam, pal):
    """16x16 inventory icon read off the model itself, so the icon always shows the weapon that is held: the broad
    side turned like the family's icon, every cell the colour that covers most of it, one dark line around."""
    im = render(m, pal, view=(0, 0, 0) if fam == "bow" else (0, 90, 0), scale=12, bg=(0, 0, 0, 0))
    im = im.crop(im.getbbox())
    if fam == "staff":                          # the head and the upper half of the pole, or the head is five pixels wide
        im = im.crop((0, 0, im.width, int(im.height * 0.62)))
    turn = {"war_fan": -45, "whip": -18, "twin_fans": 0, "staff": -45}.get(fam, 0)
    if turn:
        im = im.rotate(turn, expand=True, resample=Image.NEAREST)
        im = im.crop(im.getbbox())
    n = 14
    cell = max(im.size) / n
    ox, oy = (n - im.width / cell) / 2, (n - im.height / cell) / 2
    ramp = [(k, i, pal.ramps[k][i]) for k, i in ICON_COLOURS]
    grid = [[None] * 16 for _ in range(16)]
    px = im.load()
    for gy in range(n):
        for gx in range(n):
            votes, hit, tot = {}, 0, 0
            for sy in range(6):
                for sx in range(6):
                    x, y = int((gx - ox + (sx + 0.5) / 6) * cell), int((gy - oy + (sy + 0.5) / 6) * cell)
                    tot += 1
                    if 0 <= x < im.width and 0 <= y < im.height and px[x, y][3] > 128:
                        hit += 1
                        c = px[x, y][:3]
                        votes[c] = votes.get(c, 0) + 1
            if hit / tot > (0.3 if fam in ("whip", "bow", "staff", "chain_sickle") else 0.45):
                best = {}
                for c, v in votes.items():
                    k = min(ramp, key=lambda r: sum(w * (a - b) ** 2 for w, a, b in zip((3, 4, 2), r[2], c)))
                    best[f"{k[0]}.{k[1]}"] = best.get(f"{k[0]}.{k[1]}", 0) + v
                grid[gy + 1][gx + 1] = max(best, key=best.get)
    refs = sorted({c for r in grid for c in r if c})
    chars = dict(zip(refs, "ABCDEFGHIJKLMNPQRSTUVWXYZabcdefghijklmnpqrstuvwxyz0123456789"))
    rows = []
    for y in range(16):
        row = ""
        for x in range(16):
            if grid[y][x]:
                row += chars[grid[y][x]]
            elif any(0 <= y + dy < 16 and 0 <= x + dx < 16 and grid[y + dy][x + dx] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                row += "o"
            else:
                row += "."
        rows.append(row)
    return rows, {v: k for k, v in chars.items()}


REDRAWN = ("whip_", "staff_", "mire_boatman_weapon")       # weapons whose icon is read off the new model (the others keep their drawn icons)


def icon_of(ident):
    """(rows, keys, sprite id) of the inventory icon."""
    d = R.DESIGNS[ident]
    kept = SPRITES / TEX_DIR / "icon" / f"{ident}.yml"
    if ident not in R.ICONS and kept.exists():      # drawn by hand to the 3D silhouette earlier: keep it
        rows, keys = HI.load_band(f"weapon3d/icon/{ident}")
        return rows, keys, f"{TEX_DIR}/icon/{ident}"
    if ident in R.ICONS:
        rows, keys = R.ICONS[ident]
        return rows, keys, f"item/weapon3d/icon/{ident}"
    sid = d["icon"]
    rows, keys = HI.load_band(sid.removeprefix("item/"))
    return rows, keys, sid


def display(m, fam):
    if fam == "bow":
        return HDISP.bow_display(m.hold)
    return HDISP.display_for(fam, m.hold, HDISP.grip_top_of(m))


def build(ident, pal):
    d = R.DESIGNS[ident]
    fam = d["family"]
    if fam == "bow":
        m, comment = d["fn"](None)
        states = []
        for k in range(3):
            sm, _ = d["fn"](k)
            sm.ident = f"{ident}_pulling_{k}"
            sm.display = display(sm, fam)
            states.append(sm)
        m.display = display(m, fam)
        m.share_atlas(states, pal)
    else:
        m, comment = d["fn"]()
        states = []
        m.display = display(m, fam)
        if "single" in d:                      # one of the pair, held in each hand; drawn from the pair's atlas
            states = [d[k]() for k in ("single", "second") if k in d]
            for one in states:
                one.display = display(one, fam)
            m.share_atlas(states, pal)
        else:
            m.build(pal)
    if ident.startswith(REDRAWN):
        R.ICONS[ident] = drawn_icon(m, fam, pal)
    m.ident = ident
    return m, states, comment


def lashes(d):
    return d["family"] == "whip" and d["batch"] in ("c", "u")


def strikes(ident, pal):
    """The whip's strike poses, on an atlas of their own (texture "1")."""
    import band_e
    d = R.DESIGNS[ident]
    models = []
    for suffix, m in band_e.strikes(d["fn"]):
        m.ident = ident + suffix
        m.display = display(m, "whip")
        if "_fp" in suffix:
            m.display.update(HDISP.first_person(HDISP.STRIKE_HOLD, m.hold))
        models.append(m)
    models[0].share_atlas(models[1:], pal)
    return models


def write_strikes(ident, pal, preview_only):
    models = strikes(ident, pal)
    tiles = [render(m, pal, view=(0, 90, 0), scale=5) for m in models]
    w, h = max(t.width for t in tiles) + 6, max(t.height for t in tiles) + 6
    out = Image.new("RGBA", (w * 7, h * 2), (40, 36, 44, 255))
    for i, t in enumerate(tiles):
        out.alpha_composite(t, (i % 7 * w, i // 7 * h))
    out.save(PREVIEW / f"{ident}_strike.png")
    if preview_only:
        return
    for m in models:
        j = m.to_json(f"resona:{TEX_DIR}/{ident}", CREDIT)
        for e in j["elements"]:
            for f in e["faces"].values():
                f["texture"] = "#1"
        j["textures"] = {"1": f"resona:{TEX_DIR}/{ident}_strike", "particle": f"resona:{TEX_DIR}/{ident}"}
        (MODEL_DIR / f"{m.ident}.json").write_text(json.dumps(j, separators=(",", ":")) + "\n", encoding="utf-8")
    (SPRITES / TEX_DIR / f"{ident}_strike.yml").write_text(models[0].sprite_text(f"{ident} - strike poses").replace(
        "tools/pack/art/hero_weapons.py", "tools/pack/art/band_weapons.py"), encoding="utf-8")


def write(ident, m, states, comment, pal, preview_only):
    rows, keys, sid = icon_of(ident)
    PREVIEW.mkdir(parents=True, exist_ok=True)
    HW.sheet(m, pal, rows, keys).save(PREVIEW / f"{ident}.png")
    for s in states:
        HW.sheet(s, pal).save(PREVIEW / f"{s.ident}.png")
    if lashes(R.DESIGNS[ident]):
        write_strikes(ident, pal, preview_only)
    if preview_only:
        return
    MODEL_DIR.mkdir(parents=True, exist_ok=True)
    for mm in [m] + states:
        (MODEL_DIR / f"{mm.ident}.json").write_text(json.dumps(mm.to_json(f"resona:{TEX_DIR}/{ident}", CREDIT), indent=1)
                                                    + "\n", encoding="utf-8")
    HW.write_tp_variants(MODEL_DIR, ident, R.DESIGNS[ident]["family"])
    p = SPRITES / TEX_DIR / f"{ident}.yml"
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(m.sprite_text(comment).replace("tools/pack/art/hero_weapons.py", "tools/pack/art/band_weapons.py"),
                 encoding="utf-8")
    if ident in R.ICONS:
        write_sprite(f"item/weapon3d/icon/{ident}", comment + " - 16x16 inventory icon (tools/pack/art/band_weapons.py)",
                     keys, rows)


def family_sheet(fam, models, pal):
    """Every band of one family in a row: profile (in-hand side) on top, 3/4 below, icon x3 under them."""
    tiles = []
    sc = {"daggers": 7, "whip": 6, "chain_sickle": 6, "tome": 8, "bow": 6}.get(fam, 4)
    views = ((0, 0, 0), (25, -35, 0), (0, 180, 0)) if fam == "bow" else ((0, 90, 0), (25, 55, 0), (0, -90, 0))
    for ident, m in models:
        a, b, c = (render(m, pal, view=v, scale=sc) for v in views)
        rows, keys, _ = icon_of(ident)
        ic = to_image(rows, keys, pal).resize((48, 48), Image.NEAREST)
        tiles.append((ident, a, b, ic, c))
    w = sum(max(a.width, b.width) + 10 for _, a, b, _, _ in tiles) + 10
    hb = max(b.height for _, _, b, _, _ in tiles)
    h = max(a.height for _, a, _, _, _ in tiles) + hb + max(c.height for *_, c in tiles) + 96
    out = Image.new("RGBA", (w, h), (20, 18, 22, 255))
    dr = ImageDraw.Draw(out)
    x = 10
    ha = max(a.height for _, a, _, _, _ in tiles)
    for ident, a, b, ic, c in tiles:
        out.alpha_composite(a, (x, 18))
        out.alpha_composite(b, (x, 24 + ha))
        out.alpha_composite(c, (x, 30 + ha + hb))
        bg = Image.new("RGBA", (52, 52), (110, 106, 100, 255))
        bg.alpha_composite(ic, (2, 2))
        out.alpha_composite(bg, (x, h - 58))
        dr.text((x, 4), ident.replace(fam + "_", ""), fill=(220, 200, 160, 255))
        x += max(a.width, b.width) + 10
    out.save(PREVIEW / f"_{fam}.png")


YML = {"a": ROOT / "resourcepack/items/weapons_a.yml", "b": ROOT / "resourcepack/items/weapons_b.yml",
       "c": ROOT / "resourcepack/items/weapons_c.yml"}


def yml_entry(ident):
    d = R.DESIGNS[ident]
    _, _, sid = icon_of(ident)
    part = d.get("particle") or d["icon"]
    lines = [f"  weapon/{ident}:", "    type: model", f"    model: weapon3d/{ident}",
             f'    textures: {{"0": {{sprite: {TEX_DIR}/{ident}}}, particle: {{sprite: {part}}}}}']
    if lashes(d):
        lines[3] = lines[3][:-1] + f', "1": {{sprite: {TEX_DIR}/{ident}_strike}}}}'
        for view in ("fp", "tp"):
            lines.append(f"    strike_{view}: [" + ", ".join(f"weapon3d/{ident}_strike_{view}{i}" for i in range(7)) + "]")
    if d["family"] == "bow":
        lines.append(f"    pulling: [weapon3d/{ident}_pulling_0, weapon3d/{ident}_pulling_1, weapon3d/{ident}_pulling_2]")
    lines += [f"    icon: {{sprite: {sid}}}", "    icon_contexts: [gui, fixed, on_shelf]"]
    lines += HW.tp_variant_yml("weapon3d", ident, d["family"])
    tex = lines[3].split("textures: ", 1)[1]
    lines += HW.offhand_yml("weapon3d", ident, d["family"], tex)
    if "single" in d:
        lines += ["    context_models:", f"      - {{when: {HW.HAND_CONTEXTS}, model: weapon3d/{ident}_main}}",
                  f"  weapon/{ident}_offhand:", "    type: model", f"    model: weapon3d/{ident}_{'second' if 'second' in d else 'main'}",
                  f"    textures: {tex}", f"    icon: {{sprite: {sid}}}", "    icon_contexts: [gui, fixed, on_shelf]"]
    return lines


def patch_yml(idents):
    """Replace each weapon's declaration block (one-line or indented block) with the 3D entry; idempotent."""
    for batch, path in YML.items():
        text = path.read_text(encoding="utf-8").splitlines()
        out, i, changed = [], 0, 0
        while i < len(text):
            line = text[i]
            mm = re.match(r"^  weapon/([a-z_]+):", line)
            if mm and mm.group(1).endswith("_offhand") and mm.group(1)[:-len("_offhand")] in idents:
                j = i + 1                      # written again with its weapon's entry (yml_entry)
                while j < len(text) and text[j].startswith("    "):
                    j += 1
                i = j
                continue
            if mm and mm.group(1) in idents and R.DESIGNS[mm.group(1)]["batch"] == batch:
                j = i + 1
                while j < len(text) and text[j].startswith("    "):
                    j += 1
                # drop a leading comment that belonged to the old block ("# hero model ...")
                if out and out[-1].strip().startswith("# hero model"):
                    out.pop()
                out += yml_entry(mm.group(1))
                i = j
                changed += 1
                continue
            out.append(line)
            i += 1
        path.write_text("\n".join(out) + "\n", encoding="utf-8")
        print(f"{path.name}: {changed} entries -> weapon3d")


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("ids", nargs="*")
    ap.add_argument("--preview", action="store_true")
    ap.add_argument("--family")
    ap.add_argument("--yml", action="store_true")
    a = ap.parse_args(argv)
    if a.yml:
        for ident, d in R.DESIGNS.items():      # designs register their redrawn icons (R.ICONS) when built
            if ident.startswith(REDRAWN):
                R.ICONS[ident] = ([], {})
            elif d["family"] != "bow":
                d["fn"]()
        patch_yml(set(R.DESIGNS))
        return
    pal = load_palette()
    fams = {}
    for ident, d in R.DESIGNS.items():
        if a.ids and ident not in a.ids:
            continue
        if a.family and d["family"] != a.family and not ident.startswith(a.family):
            continue
        m, states, comment = build(ident, pal)
        write(ident, m, states, comment, pal, a.preview)
        lo, hi = m.bounds()
        print(f"{ident}: {len(m.boxes)} boxes, atlas {m.size}, y {lo[1]:.1f}..{hi[1]:.1f}, z {lo[2]:.1f}..{hi[2]:.1f}, "
              f"x {lo[0]:.1f}..{hi[0]:.1f}")
        fams.setdefault(d["family"], []).append((ident, m))
    for fam, ms in fams.items():
        if len(ms) > 1:
            order = {b: i for i, b in enumerate(BANDS)}
            ms.sort(key=lambda t: order.get(t[0].rsplit("_", 1)[-1], 99))
            family_sheet(fam, ms, pal)


if __name__ == "__main__":
    main()
