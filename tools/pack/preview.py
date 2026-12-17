#!/usr/bin/env python3
"""Contact sheets for art review: python3 tools/pack/preview.py [--group PREFIX]

Runs the full pack pipeline in memory (nothing is written outside resourcepack/build/previews) and
renders, per group:
  glyph groups     <group>_x4_dark.png, <group>_x4_mid.png, <group>_x8_dark.png, <group>_x8_mid.png
  items            items_x4_dark.png ... (flat item textures)
  tooltips         tooltips_mock.png (multi-line + one-line tooltips over grass and dark scenes, x3)
                   tooltips_frames_x8.png (raw sprites)
  vanilla_hud      vanilla_hud_mock.png (XP + boss bars over a sky/grass scene, x4), vanilla_hud_x8.png
  emblem           emblem.png (x8 + 1x + 32px pack-list size)
  palette          palette.png (every master-palette ramp)
Labels use the vanilla font from the local client assets (preview only).
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from PIL import Image  # noqa: E402

import build  # noqa: E402
from rpack.mock import VANILLA, McFont, nine_slice  # noqa: E402

BGS = {"dark": (32, 30, 34, 255), "mid": (110, 110, 116, 255)}
LABEL = (237, 230, 214)
FONT = McFont()

SAMPLE_NAMES = {
    "common": "Worn Bell Hammer", "uncommon": "Fieldwarden Blade", "rare": "Rustwood Longbow",
    "epic": "Prism Scorpion Staff", "legendary": "Toll of the First Dawn", "mythic": "Velkar's Hush",
    "set": "Bellwarden Plate",
}
SAMPLE_LINES = [("Item Level 42", (154, 147, 132)), ("+128 Attack", LABEL), ("+6% Critical Chance", LABEL),
                ("Socket: Empty", (94, 89, 79))]


def label_img(text: str, color=LABEL, scale=2) -> Image.Image:
    w = max(1, FONT.width(text) + 1)
    im = Image.new("RGBA", (w, 10), (0, 0, 0, 0))
    FONT.draw(im, 0, 0, text, color)
    return im.resize((im.width * scale, im.height * scale), Image.NEAREST)


def contact_sheet(entries, k: int, bg, title: str) -> Image.Image:
    """entries: list of (label, image, meta)."""
    cells = []
    for label, img, meta in entries:
        big = img.resize((img.width * k, img.height * k), Image.NEAREST)
        info = " ".join(f"{a}={meta[a]}" for a in ("cp", "width", "ascent") if a in meta)
        l1, l2 = label_img(label), label_img(info, (154, 147, 132)) if info else None
        w = max(big.width, l1.width, l2.width if l2 else 0) + 16
        h = big.height + l1.height + (l2.height if l2 else 0) + 20
        cell = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        cell.alpha_composite(big, (8, 8))
        cell.alpha_composite(l1, (8, big.height + 12))
        if l2:
            cell.alpha_composite(l2, (8, big.height + 12 + l1.height))
        cells.append(cell)
    max_w = 1400
    rows, row, x = [], [], 0
    for c in cells:
        if row and x + c.width > max_w:
            rows.append(row)
            row, x = [], 0
        row.append(c)
        x += c.width
    if row:
        rows.append(row)
    head = label_img(title, (242, 196, 109), 3)
    W = max([head.width + 16] + [sum(c.width for c in r) + 16 for r in rows])
    H = head.height + 16 + sum(max(c.height for c in r) for r in rows) + 8
    sheet = Image.new("RGBA", (W, H), bg)
    sheet.alpha_composite(head, (8, 8))
    y = head.height + 16
    for r in rows:
        x = 8
        for c in r:
            sheet.alpha_composite(c, (x, y))
            x += c.width
        y += max(c.height for c in r)
    return sheet


def tooltip_mock(ctx, out: Path, pal):
    tiles = []
    for style, frame, meta in ctx.previews.get("tooltips", []):
        col = pal.rgb(meta["rarity"] + ".2")
        name = SAMPLE_NAMES.get(style, style)
        w = max(FONT.width(name), max(FONT.width(t) for t, _ in SAMPLE_LINES))
        h = 8 + 2 + len(SAMPLE_LINES) * 10
        big = Image.new("RGBA", (w + 24, h + 24))
        big.alpha_composite(nine_slice(meta["background"], w + 24, h + 24, meta["bg_border"]))
        big.alpha_composite(nine_slice(frame, w + 24, h + 24, meta["border"]))
        FONT.draw(big, 12, 12, name, col)
        for i, (t, c) in enumerate(SAMPLE_LINES):
            FONT.draw(big, 12, 22 + i * 10, t, c)
        w1 = FONT.width(name)
        one = Image.new("RGBA", (w1 + 24, 32))
        one.alpha_composite(nine_slice(meta["background"], w1 + 24, 32, meta["bg_border"]))
        one.alpha_composite(nine_slice(frame, w1 + 24, 32, meta["border"]))
        FONT.draw(one, 12, 12, name, col)
        tiles.append((style, big, one))
    if not tiles:
        return
    colw = max(t[1].width for t in tiles) + 12
    W = colw * 2 + max(t[2].width for t in tiles) * 2 + 40
    H = sum(max(t[1].height, t[2].height) + 8 for t in tiles) + 8
    scene = Image.new("RGBA", (W, H), (0, 0, 0, 255))
    half = W // 2
    scene.paste((91, 135, 58, 255), (0, 0, half, H))          # grass
    scene.paste((24, 24, 28, 255), (half, 0, W, H))            # night
    y = 8
    for style, big, one in tiles:
        for x0 in (8, half + 8):
            scene.alpha_composite(big, (x0, y))
            scene.alpha_composite(one, (x0 + big.width + 8, y))
        y += max(big.height, one.height) + 8
    scene.resize((W * 3, H * 3), Image.NEAREST).save(out / "tooltips_mock.png")
    frames = [(s, f, {}) for s, f, _ in ctx.previews["tooltips"]]
    contact_sheet(frames, 8, BGS["mid"], "tooltip frames x8").save(out / "tooltips_frames_x8.png")


def hud_mock(ctx, out: Path):
    entries = {lab: (img, meta) for lab, img, meta in ctx.previews.get("vanilla_hud", [])}
    if not entries:
        return

    def bar(name, frac):
        bg, m = entries[name]
        im = Image.new("RGBA", bg.size)
        im.alpha_composite(bg)
        if m.get("overlay_bg"):
            im.alpha_composite(m["overlay_bg"])
        w = int(bg.width * frac)
        if w:
            im.alpha_composite(m["progress"].crop((0, 0, w, bg.height)), (0, 0))
            if m.get("overlay_fg"):
                im.alpha_composite(m["overlay_fg"].crop((0, 0, w, bg.height)), (0, 0))
        return im

    W, H = 240, 150
    scene = Image.new("RGBA", (W, H), (121, 166, 255, 255))
    scene.paste((91, 135, 58, 255), (0, 80, W, H))
    x0 = (W - 182) // 2
    hot = VANILLA / "textures/gui/sprites/hud/hotbar.png"
    if hot.exists():
        scene.alpha_composite(Image.open(hot).convert("RGBA"), (x0, H - 22))
    scene.alpha_composite(bar("experience_bar", 0.63), (x0, H - 29))
    FONT.draw(scene, x0 + 91 - FONT.width("42") // 2, H - 35, "42", (128, 255, 32))
    rows = [(n, f) for n, f in (("boss_bar/red", 0.72), ("boss_bar/purple", 0.41), ("boss_bar/red+notched_10", 0.55))
            if n in entries]
    for i, (name, frac) in enumerate(rows):
        y = 12 + i * 19
        FONT.draw(scene, x0 + 91 - FONT.width("Rust Colossus") // 2, y - 9, "Rust Colossus", (255, 255, 255))
        scene.alpha_composite(bar(name, frac), (x0, y))
    scene.resize((W * 4, H * 4), Image.NEAREST).save(out / "vanilla_hud_mock.png")
    sheet_entries = []
    for name, (bg, m) in entries.items():
        sheet_entries.append((name + " 0%", bar(name, 0).crop((0, 0, 64, 5)), {}))
        sheet_entries.append((name + " 30%", bar(name, 0.3).crop((0, 0, 64, 5)), {}))
    contact_sheet(sheet_entries, 8, BGS["mid"], "vanilla bars (left 64 px) x8").save(out / "vanilla_hud_x8.png")


def emblem(ctx, out: Path):
    ents = ctx.previews.get("emblem", [])
    if not ents:
        return
    art = ents[0][1]
    sheet = Image.new("RGBA", (art.width * 8 + art.width * 2 + 48, art.height * 8 + 16), BGS["dark"])
    sheet.alpha_composite(art.resize((art.width * 8, art.height * 8), Image.NEAREST), (8, 8))
    x = art.width * 8 + 24
    sheet.alpha_composite(art.resize((art.width * 2, art.height * 2), Image.NEAREST), (x, 8))
    sheet.alpha_composite(art.resize((32, 32), Image.BOX), (x, art.height * 2 + 24))
    sheet.save(out / "emblem.png")


def palette_sheet(ctx, out: Path):
    pal = ctx.palette
    rows = []
    for group, names in pal.groups.items():
        for name in names:
            ramp = pal.ramps[name]
            row = Image.new("RGBA", (200 + 40 * 7, 36), BGS["dark"])
            row.alpha_composite(label_img(f"{group}/{name}"), (8, 10))
            for i, c in enumerate(ramp):
                row.paste((*c, 255), (200 + i * 40, 4, 200 + i * 40 + 36, 32))
            rows.append(row)
    sheet = Image.new("RGBA", (rows[0].width, 36 * len(rows) + 8), BGS["dark"])
    for i, r in enumerate(rows):
        sheet.alpha_composite(r, (0, 4 + i * 36))
    sheet.save(out / "palette.png")


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--group", help="only glyph groups starting with this prefix")
    args = ap.parse_args(argv)
    ctx = build.run(check=True)
    for i in ctx.issues:
        print(f"{i.level}: {i.msg}")
    out = ctx.rp / "build" / "previews"
    out.mkdir(parents=True, exist_ok=True)
    special = {"tooltips", "vanilla_hud", "emblem"}
    written = []
    for group, entries in sorted(ctx.previews.items()):
        if group in special or (args.group and not group.startswith(args.group)):
            continue
        for k in (4, 8):
            for bgname, bg in BGS.items():
                p = out / f"{group}_x{k}_{bgname}.png"
                contact_sheet(entries, k, bg, f"{group}  x{k}").save(p)
                written.append(p)
    if not args.group:
        tooltip_mock(ctx, out, ctx.palette)
        hud_mock(ctx, out)
        emblem(ctx, out)
        palette_sheet(ctx, out)
    for p in sorted(out.glob("*.png")):
        print(p.relative_to(ctx.root))
    return 0


if __name__ == "__main__":
    sys.exit(main())
