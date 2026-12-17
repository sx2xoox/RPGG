#!/usr/bin/env python3
"""Authoring script for batch mob-visuals: mob equipment / projectile item models (resona:mob/*) and the
nameplate rank badges (icon.mob.*) referenced by docs/modules/mob.md section 9.

    python3 tools/pack/art/mob_visuals.py              # writes sprites + items/mob.yml + glyphs/icons_mob.yml + previews
    python3 tools/pack/art/mob_visuals.py --preview    # previews only

Drawings live in mob_visuals_items.py (16x16 hand-held weapons, the glass bow and its draw states, billboard
projectiles) and mob_visuals_glyphs.py (8-9 px nameplate badges). See docs/ART.md "몬스터 비주얼 배치".

Drawing conventions (same as the misc / armor batches):
    '.' empty, letters/digits = keys of the drawing's key map, 'o' = ink.1 (always available).
    The 1 px ink.1 outline is added automatically (4-neighbour) unless the drawing sets outline=False
    (glowing projectiles). '*' forces an outline pixel, '_' keeps a pixel empty. Keys listed in ``noline``
    are painted but never spawn an outline (bow string, sparks, glow).
Light comes from the top-left; ramps are written lit -> dark.

The sprite YAML files written to resourcepack/sprites/item/mob/ and resourcepack/sprites/icon/mob/ are the
shipped source.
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

ITEM_SPRITES = ROOT / "resourcepack" / "sprites" / "item" / "mob"
ICON_SPRITES = ROOT / "resourcepack" / "sprites" / "icon" / "mob"
ITEMS = ROOT / "resourcepack" / "items" / "mob.yml"
GLYPHS = ROOT / "resourcepack" / "glyphs" / "icons_mob.yml"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "mob"

N4 = ((-1, 0), (1, 0), (0, -1), (0, 1))

# Model ids referenced by plugin/src/main/resources/content/mobs/*.yml (equipment model / attack model /
# projectile_volley model) - docs/modules/mob.md 9.2.
EXPECTED_ITEMS = [
    "mob/bandit_dagger", "mob/bandit_cleaver", "mob/bran_cleaver", "mob/thrown_knife", "mob/rust_greataxe",
    "mob/glass_bow", "mob/hushed_blade", "mob/hushed_greatsword", "mob/orvin_blade", "mob/bell_clapper",
    "mob/ash_harpoon", "mob/hush_axe", "mob/executioner_axe", "mob/hush_halberd", "mob/orb_lightning",
    "mob/orb_prism", "mob/orb_frost", "mob/orb_fire", "mob/orb_void",
]
# Glyph names used by gg.resona.mob.display.Nameplates (rank badge) and content `icon:` - mob.md 9.1.
EXPECTED_GLYPHS = ["icon.mob.rank_elite", "icon.mob.rank_champion", "icon.mob.rank_boss",
                   "icon.mob.rank_world_boss", "icon.mob.enraged"]


def outline(rows, noline=""):
    h = len(rows)
    w = max(len(r) for r in rows)
    rows = [r.ljust(w, ".") for r in rows]

    def filled(y, x):
        return 0 <= y < h and 0 <= x < w and rows[y][x] not in ".*_o" and rows[y][x] not in noline

    out = []
    for y in range(h):
        line = []
        for x in range(w):
            ch = rows[y][x]
            if ch == "*":
                line.append("o")
            elif ch == "_":
                line.append(".")
            elif ch != ".":
                line.append(ch)
            elif any(filled(y + dy, x + dx) for dy, dx in N4):
                line.append("o")
            else:
                line.append(".")
        out.append("".join(line))
    return out


class Drawing:
    """A palette-indexed drawing. kind = item | icon; size checked against (w, h)."""

    def __init__(self, ident, rows, keys, note, *, size=(16, 16), noline="", line=True, kind="item"):
        self.id = ident
        self.rows = [r.replace(" ", ".") for r in rows]
        self.keys = {"o": "ink.1"}
        self.keys.update(keys)
        self.note = note
        self.size = size
        self.noline = noline
        self.line = line
        self.kind = kind

    def pixels(self):
        w, h = self.size
        assert len(self.rows) == h, f"{self.id}: {len(self.rows)} rows, want {h}"
        for i, r in enumerate(self.rows):
            assert len(r) == w, f"{self.id}: row {i} has {len(r)} cols, want {w}: {r!r}"
        px = outline(self.rows, self.noline) if self.line else [r.replace("_", ".").replace("*", "o")
                                                                for r in self.rows]
        used = {ch for r in px for ch in r if ch != "."}
        missing = used - set(self.keys)
        assert not missing, f"{self.id}: keys missing for {sorted(missing)}"
        return px

    @property
    def sprite(self):
        if self.kind == "item":
            return "item/" + self.id                       # item/mob/<name>
        return "icon/mob/" + self.id.split(".")[-1]        # icon/mob/<name>

    def path(self):
        base = ROOT / "resourcepack" / "sprites"
        return base / f"{self.sprite}.yml"

    def yaml(self):
        px = self.pixels()
        used = {ch for r in px for ch in r if ch != "."}
        out = [f"# {self.id} - {line}" if i == 0 else f"# {line}"
               for i, line in enumerate(self.note.strip().splitlines())]
        out.append("# Generated by tools/pack/art/mob_visuals.py (hand-drawn rows); edit there and re-run.")
        out.append("keys:")
        for k in sorted(used, key=lambda s: (not s.isalpha(), s.lower(), s)):
            out.append(f'  "{k}": {self.keys[k]}')
        out.append("pixels: |")
        out += ["  " + r for r in px]
        return "\n".join(out) + "\n"


def collect():
    import mob_visuals_glyphs
    import mob_visuals_items
    items, decls = mob_visuals_items.drawings(Drawing)
    glyphs, gdecls = mob_visuals_glyphs.drawings(Drawing)
    return items, decls, glyphs, gdecls


def write(items, decls, glyphs, gdecls):
    for d in (ITEM_SPRITES, ICON_SPRITES):
        if d.exists():
            shutil.rmtree(d)
    for dr in items + glyphs:
        p = dr.path()
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(dr.yaml(), encoding="utf-8")
    ITEMS.write_text(decls, encoding="utf-8")
    GLYPHS.write_text(gdecls, encoding="utf-8")


# ------------------------------------------------------------------------------------------ previews
def render(dr, pal):
    from PIL import Image
    px = dr.pixels()
    w, h = dr.size
    im = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    for y, r in enumerate(px):
        for x, ch in enumerate(r):
            if ch != ".":
                im.putpixel((x, y), pal.rgba(dr.keys[ch]))
    return im


def previews(items, glyphs):
    from PIL import Image
    from rpack.mock import McFont
    from rpack.palette import Palette

    pal = Palette(ROOT / "resourcepack" / "palette.yml")
    font = McFont()
    PREVIEW.mkdir(parents=True, exist_ok=True)
    DARK, MID = (32, 30, 34, 255), (110, 110, 116, 255)
    SLOT_BG = [(36, 29, 25, 255), (139, 139, 139, 255), (236, 240, 245, 255), (91, 135, 58, 255)]
    WORLD_BG = [(126, 170, 230, 255), (78, 96, 62, 255), (214, 222, 230, 255), (24, 22, 30, 255)]

    def up(im, k):
        return im.resize((im.width * k, im.height * k), Image.NEAREST)

    def label(text, color=(237, 230, 214)):
        w = max(1, font.width(text) + 1)
        im = Image.new("RGBA", (w, 10), (0, 0, 0, 0))
        font.draw(im, 0, 0, text, color)
        return im

    out = []
    imgs = {d.id: render(d, pal) for d in items}

    def sheet(ids, name, k=8, cols=4):
        cw = 16 * k * 2 + 24
        ch = 16 * k + 22 + 18 * 3 + 12
        rows = [ids[i:i + cols] for i in range(0, len(ids), cols)]
        S = Image.new("RGBA", (cols * cw + 10, len(rows) * ch + 10), (20, 18, 20, 255))
        for ry, row in enumerate(rows):
            for cx, iid in enumerate(row):
                im = imgs[iid]
                x0, y0 = 6 + cx * cw, 6 + ry * ch
                for j, bg in enumerate((DARK, MID)):
                    xx = x0 + j * (16 * k + 4)
                    S.paste(bg, (xx, y0, xx + 16 * k, y0 + 16 * k))
                    S.alpha_composite(up(im, k), (xx, y0))
                S.alpha_composite(up(label(iid.split("/", 1)[1]), 2), (x0, y0 + 16 * k + 2))
                yy = y0 + 16 * k + 22
                xx = x0
                for s in (1, 2, 3):
                    for bg in (SLOT_BG if s == 1 else SLOT_BG[::2] if s == 2 else SLOT_BG[:1]):
                        sz = 18 * s
                        S.paste(bg, (xx, yy, xx + sz, yy + sz))
                        S.alpha_composite(up(im, s), (xx + s, yy + s))
                        xx += sz + 2
                    xx += 4
        p = PREVIEW / f"{name}.png"
        S.save(p)
        return p

    weapons = [i for i in imgs if not i.startswith("mob/orb_") and i != "mob/thrown_knife"
               and "_pulling_" not in i]
    out.append(sheet(weapons[:8], "weapons_a"))
    out.append(sheet(weapons[8:], "weapons_b"))
    out.append(sheet([i for i in imgs if i.startswith("mob/orb_") or i == "mob/thrown_knife"], "projectiles"))
    bow = [i for i in imgs if i.startswith("mob/glass_bow")]
    out.append(sheet(bow, "glass_bow"))

    # Projectiles as they fly: ItemDisplay scale 0.6, billboard, full bright - on sky / grass / snow / night at
    # roughly 1 block = 32 screen px (close) and 12 px (mid range).
    proj = [i for i in imgs if i.startswith("mob/orb_") or i == "mob/thrown_knife"]
    S = Image.new("RGBA", (len(proj) * 110 + 10, 4 * 60 + 10), (20, 18, 20, 255))
    for n, iid in enumerate(proj):
        for j, bg in enumerate(WORLD_BG):
            x0, y0 = 6 + n * 110, 6 + j * 60
            S.paste(bg, (x0, y0, x0 + 104, y0 + 56))
            big = imgs[iid].resize((19, 19), Image.NEAREST)
            S.alpha_composite(up(big, 2), (x0 + 4, y0 + 8))
            small = imgs[iid].resize((8, 8), Image.NEAREST)
            S.alpha_composite(up(small, 2), (x0 + 64, y0 + 18))
    p = PREVIEW / "projectiles_world.png"
    S.save(p)
    out.append(p)

    # Inventory strip x1 / x2 (vanilla slot colors).
    order = list(imgs)
    for s in (1, 2):
        cols = 12
        nrows = (len(order) + cols - 1) // cols
        S = Image.new("RGBA", (cols * 18 * s + 8, nrows * 18 * s + 8), (198, 198, 198, 255))
        for n, iid in enumerate(order):
            x = 4 + (n % cols) * 18 * s
            y = 4 + (n // cols) * 18 * s
            S.paste((139, 139, 139, 255), (x, y, x + 18 * s, y + 18 * s))
            S.paste((55, 55, 55, 255), (x, y, x + 18 * s, y + s))
            S.paste((55, 55, 55, 255), (x, y, x + s, y + 18 * s))
            S.paste((255, 255, 255, 255), (x + s, y + 17 * s, x + 18 * s, y + 18 * s))
            S.paste((255, 255, 255, 255), (x + 17 * s, y + s, x + 18 * s, y + 18 * s))
            S.alpha_composite(up(imgs[iid], s), (x + s, y + s))
        S = up(S, 2 if s == 1 else 1)
        p = PREVIEW / f"inventory_x{s}.png"
        S.save(p)
        out.append(p)

    # Badges: x8 on dark / mid / sky, then the nameplate mock at x1 and x3 (badge + "Lv.12 name" + frame).
    gimg = {d.id: render(d, pal) for d in glyphs}
    k = 8
    S = Image.new("RGBA", (len(gimg) * (9 * k * 3 + 24) + 10, 8 * k + 40), (20, 18, 20, 255))
    for n, (gid, im) in enumerate(gimg.items()):
        x0 = 6 + n * (9 * k * 3 + 24)
        for j, bg in enumerate((DARK, MID, WORLD_BG[0])):
            xx = x0 + j * (9 * k + 4)
            S.paste(bg, (xx, 6, xx + 9 * k, 6 + 8 * k))
            S.alpha_composite(up(im, k), (xx, 6))
        S.alpha_composite(up(label(gid.replace("icon.mob.", "")), 2), (x0, 8 * k + 12))
    p = PREVIEW / "badges.png"
    S.save(p)
    out.append(p)

    try:
        frames = {}
        from rpack.sprite import parse_sprite  # noqa: F401
        import build
        ctx = build.run(check=True)
        for n in ("hud.mob.frame", "hud.mob.frame_elite", "hud.mob.frame_rare", "hud.mob.hostile_32",
                  "hud.mob.hostile_4"):
            if n in ctx.gen_images:
                frames[n] = ctx.gen_images[n].convert("RGBA")
    except Exception:  # preview only: frames are optional
        frames = {}
    plates = [("icon.mob.rank_elite", "Lv.11 들판 도적 두목", "hud.mob.frame_elite", (245, 168, 75)),
              ("icon.mob.rank_champion", "Lv.24 녹슨 골렘", "hud.mob.frame_elite", (245, 168, 75)),
              ("icon.mob.rank_boss", "Lv.12 도적왕 브란", "hud.mob.frame_rare", (255, 154, 46)),
              ("icon.mob.rank_world_boss", "Lv.60 적막의 전령", "hud.mob.frame_rare", (240, 96, 90)),
              ("icon.mob.enraged", "Lv.38 거울 여왕 이세라", "hud.mob.frame_rare", (240, 96, 90))]
    for s in (1, 3):
        W, H = 150, len(plates) * 24 + 8
        S = Image.new("RGBA", (W * 3, H), (0, 0, 0, 255))
        for j, bg in enumerate(WORLD_BG[:3]):
            S.paste(bg, (j * W, 0, j * W + W, H))
            for n, (gid, text, frame, col) in enumerate(plates):
                y = 6 + n * 24
                x = j * W + 8
                S.alpha_composite(gimg[gid], (x, y + 7 - 7))
                tl = label(text, col)
                shadow = label(text, (col[0] // 4, col[1] // 4, col[2] // 4))
                xx = x + gimg[gid].width + 2
                S.alpha_composite(shadow, (xx + 1, y + 1))
                S.alpha_composite(tl, (xx, y))
                if frame in frames:
                    S.alpha_composite(frames[frame], (x + 20, y + 10))
        S = up(S, s)
        p = PREVIEW / f"nameplates_x{s}.png"
        S.save(p)
        out.append(p)
    return out


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview", action="store_true", help="previews only")
    a = ap.parse_args(argv)
    items, decls, glyphs, gdecls = collect()
    for dr in items + glyphs:
        dr.pixels()
    ids = [d.id for d in items]
    missing = [i for i in EXPECTED_ITEMS if i not in ids] + \
              [g for g in EXPECTED_GLYPHS if g not in [d.id for d in glyphs]]
    if not a.preview:
        write(items, decls, glyphs, gdecls)
        print(f"wrote {len(items)} item sprites, {len(glyphs)} badge sprites, {ITEMS.relative_to(ROOT)}, "
              f"{GLYPHS.relative_to(ROOT)}")
    if missing:
        print(f"MISSING {len(missing)}: {missing}")
    for p in previews(items, glyphs):
        print(p.relative_to(ROOT))
    return 1 if missing else 0


if __name__ == "__main__":
    sys.exit(main())
