#!/usr/bin/env python3
"""Preview of the vanilla GUI reskin (gen/vanilla_gui.py): python3 tools/pack/preview_vanilla_gui.py

Writes resourcepack/build/previews/vanilla_gui/:
  inventory_x4.png         survival inventory with the "Crafting" label (vanilla #404040) and recipe button
  chest_<rows>_x3.png      chest GUI assembled exactly like ContainerScreen (two-part blit) + labels
  hotbar_x6_<bg>.png       hotbar + selection + off-hand on mid / dark / sand backgrounds
  sprites_x8.png           slot highlight, armour ghosts, recipe button, effect boxes
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from PIL import Image  # noqa: E402

import build  # noqa: E402
from rpack.mock import McFont, nine_slice  # noqa: E402

OUT = HERE.parents[1] / "resourcepack/build/previews/vanilla_gui"
LABEL = (0x40, 0x40, 0x40)
BGS = {"mid": (110, 110, 110, 255), "dark": (14, 12, 12, 255), "sand": (219, 207, 163, 255)}


def img(ctx, path):
    return ctx.images["assets/minecraft/textures/gui/" + path]


def up(im, k):
    return im.resize((im.width * k, im.height * k), Image.NEAREST)


def on(bg, im, pad=8):
    out = Image.new("RGBA", (im.width + 2 * pad, im.height + 2 * pad), BGS[bg])
    out.alpha_composite(im, (pad, pad))
    return out


def main():
    ctx = build.run(check=True)
    font = McFont()
    OUT.mkdir(parents=True, exist_ok=True)

    inv = img(ctx, "container/inventory.png").crop((0, 0, 176, 166)).copy()
    font.draw(inv, 97, 6, "Crafting", LABEL, shadow=False)
    inv.alpha_composite(img(ctx, "sprites/recipe_book/button.png"), (104, 61))
    for k, n in enumerate(("helmet", "chestplate", "leggings", "boots")):
        inv.alpha_composite(img(ctx, f"sprites/container/slot/{n}.png"), (8, 8 + 18 * k))
    inv.alpha_composite(img(ctx, "sprites/container/slot/shield.png"), (77, 62))
    hl_b, hl_f = img(ctx, "sprites/container/slot_highlight_back.png"), img(ctx, "sprites/container/slot_highlight_front.png")
    inv.alpha_composite(hl_b, (8 + 18 * 2 - 4, 84 - 4))
    inv.alpha_composite(hl_f, (8 + 18 * 2 - 4, 84 - 4))
    for bg in ("mid", "dark"):
        up(on(bg, inv), 4).save(OUT / f"inventory_x4_{bg}.png")

    ct = img(ctx, "container/crafting_table.png").crop((0, 0, 176, 166)).copy()
    font.draw(ct, 29, 6, "Crafting", LABEL, shadow=False)
    font.draw(ct, 8, 72, "Inventory", LABEL, shadow=False)
    ct.alpha_composite(img(ctx, "sprites/recipe_book/button.png"), (5, 34))
    fu = img(ctx, "container/furnace.png").crop((0, 0, 176, 166)).copy()
    t = "Furnace"
    font.draw(fu, (176 - font.width(t)) // 2, 6, t, LABEL, shadow=False)
    font.draw(fu, 8, 72, "Inventory", LABEL, shadow=False)
    fu.alpha_composite(img(ctx, "sprites/recipe_book/button.png"), (20, 34))
    flame = img(ctx, "sprites/container/furnace/lit_progress.png")
    fu.alpha_composite(flame.crop((0, 5, 14, 14)), (56, 41))          # 9/14 fuel left
    arrow = img(ctx, "sprites/container/furnace/burn_progress.png")
    fu.alpha_composite(arrow.crop((0, 0, 15, 16)), (79, 34))          # 15/24 cooked
    for name, im in (("crafting_table", ct), ("furnace", fu)):
        up(on("mid", im), 4).save(OUT / f"{name}_x4.png")

    tex = img(ctx, "container/generic_54.png")
    for rows in (1, 3, 6):
        h = rows * 18 + 17
        im = Image.new("RGBA", (176, h + 96), (0, 0, 0, 0))
        im.alpha_composite(tex.crop((0, 0, 176, h)), (0, 0))
        im.alpha_composite(tex.crop((0, 126, 176, 222)), (0, h))
        font.draw(im, 8, 6, "Large Chest" if rows == 6 else "Chest", LABEL, shadow=False)
        font.draw(im, 8, rows * 18 + 20, "Inventory", LABEL, shadow=False)
        up(on("mid", im), 3).save(OUT / f"chest_{rows}_x3.png")

    hb = img(ctx, "sprites/hud/hotbar.png")
    sel = img(ctx, "sprites/hud/hotbar_selection.png")
    off = img(ctx, "sprites/hud/hotbar_offhand_left.png")
    strip = Image.new("RGBA", (182 + 40, 24), (0, 0, 0, 0))
    strip.alpha_composite(off, (0, 0))
    strip.alpha_composite(hb, (36, 1))
    strip.alpha_composite(sel, (36 - 1 + 20 * 2, 0))
    for bg in BGS:
        up(on(bg, strip), 6).save(OUT / f"hotbar_x6_{bg}.png")

    sprites = [img(ctx, p) for p in (
        "sprites/container/slot_highlight_back.png", "sprites/container/slot_highlight_front.png",
        "sprites/container/slot/helmet.png", "sprites/container/slot/chestplate.png",
        "sprites/container/slot/leggings.png", "sprites/container/slot/boots.png", "sprites/container/slot/shield.png",
        "sprites/recipe_book/button.png", "sprites/recipe_book/button_highlighted.png",
        "sprites/hud/effect_background.png", "sprites/hud/effect_background_ambient.png")]
    eff = nine_slice(img(ctx, "sprites/container/inventory/effect_background.png"), 120, 32, 4)
    w = sum(s.width + 4 for s in sprites) + eff.width + 4
    sheet = Image.new("RGBA", (w + 8, 40), BGS["mid"])
    x = 4
    for s in sprites + [eff]:
        sheet.alpha_composite(s, (x, 4))
        x += s.width + 4
    up(sheet, 6).save(OUT / "sprites_x6.png")
    # widgets: mock pause-menu column + slider, checkboxes, tabs, toasts
    def ns(path, w, h):
        raw = ctx.files.get("assets/minecraft/textures/gui/" + path + ".mcmeta")
        meta = json.loads(raw) if raw else None
        im = img(ctx, path)
        b = 4
        if meta:
            b = meta["gui"]["scaling"]["border"]
        if isinstance(b, dict):
            b = max(b.values())
        return nine_slice(im, w, h, b)
    W2, H2 = 420, 260
    sc = Image.new("RGBA", (W2, H2), (40, 52, 70, 255))
    y = 8
    for label, spr in (("Back to Game", "sprites/widget/button.png"), ("Advancements", "sprites/widget/button_highlighted.png"),
                       ("Options...", "sprites/widget/button.png"), ("Disabled", "sprites/widget/button_disabled.png")):
        b = ns(spr, 204, 20)
        sc.alpha_composite(b, (8, y))
        font.draw(sc, 8 + (204 - font.width(label)) // 2, y + 6, label, (255, 255, 255) if "disabled" not in spr else (160, 160, 160))
        y += 24
    sl = ns("sprites/widget/slider.png", 204, 20)
    sc.alpha_composite(sl, (8, y))
    sc.alpha_composite(img(ctx, "sprites/widget/slider_handle_highlighted.png"), (8 + 120, y))
    font.draw(sc, 8 + (204 - font.width("FOV: 70")) // 2, y + 6, "FOV: 70", (255, 255, 255))
    y += 24
    for k, n in enumerate(("checkbox", "checkbox_highlighted", "checkbox_selected", "checkbox_selected_highlighted")):
        sc.alpha_composite(img(ctx, f"sprites/widget/{n}.png"), (8 + 24 * k, y))
    y += 24
    for k, n in enumerate(("tab", "tab_highlighted", "tab_selected")):
        sc.alpha_composite(ns(f"sprites/widget/{n}.png", 64, 24), (8 + 66 * k, y))
    sc.alpha_composite(ns("sprites/widget/text_field_highlighted.png", 150, 20), (8, y + 30))
    sc.alpha_composite(ns("sprites/widget/scroller_background.png", 6, 90), (230, 8))
    sc.alpha_composite(ns("sprites/widget/scroller.png", 6, 30), (230, 30))
    t = img(ctx, "sprites/toast/advancement.png")
    sc.alpha_composite(t, (250, 8))
    font.draw(sc, 280, 15, "Goal Reached!", (255, 255, 0), shadow=False)
    font.draw(sc, 280, 26, "Bell Keeper", (255, 255, 255), shadow=False)
    sc.alpha_composite(ns("sprites/toast/tutorial.png", 160, 32), (250, 48))
    sc.alpha_composite(ns("sprites/toast/system.png", 160, 64), (250, 88))
    up(sc, 3).save(OUT / "widgets_x3.png")
    print(f"wrote {OUT}")


if __name__ == "__main__":
    main()
