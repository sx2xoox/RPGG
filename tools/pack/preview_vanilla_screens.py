#!/usr/bin/env python3
"""Preview of the vanilla-rest reskin (gen/vanilla_stations.py, gen/vanilla_panels.py).

    python3 tools/pack/preview_vanilla_screens.py

Writes resourcepack/build/previews/vanilla_screens/<screen>_<bg>.png: each screen assembled the way the
26.4 client draws it (background texture, sub-sprites at their blit positions, mock items, labels in the
#404040 vanilla label ink, Korean label text from the pack's lang override rendered with Unifont at GUI
scale 2), on a dark and a mid world colour. Text is rendered at 2x (one GUI pixel = 2x2 image pixels),
exactly like the client at GUI scale 2.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from PIL import Image, ImageDraw, ImageFont  # noqa: E402

import build  # noqa: E402
from rpack.mock import nine_slice  # noqa: E402

OUT = HERE.parents[1] / "resourcepack/build/previews/vanilla_screens"
UNIFONT = "/usr/share/fonts/opentype/unifont/unifont.otf"
LABEL = (0x40, 0x40, 0x40)
BGS = {"dark": (22, 20, 24, 255), "mid": (96, 104, 92, 255)}
S = 2


class Shot:
    """A screen being assembled at GUI scale 2."""

    def __init__(self, ctx, w, h, pad=40):
        self.ctx, self.pad = ctx, pad
        self.gui = Image.new("RGBA", (w + 2 * pad, h + 2 * pad), (0, 0, 0, 0))
        self.texts = []
        self.font = ImageFont.truetype(UNIFONT, 16)
        self.ox = self.oy = pad

    def blit(self, img, x, y, crop=None):
        if crop:
            img = img.crop(crop)
        self.gui.alpha_composite(img.convert("RGBA"), (self.ox + x, self.oy + y))

    def tex(self, path):
        return self.ctx.images["assets/minecraft/textures/gui/" + path]

    def spr(self, path, x, y, w=None, h=None, border=None):
        im = self.tex("sprites/" + path + ".png")
        if w and (w, h) != im.size:
            im = nine_slice(im, w, h, border) if border else im.resize((w, h), Image.NEAREST)
        self.blit(im, x, y)

    def item(self, name, x, y):
        key = f"assets/resona/textures/item/{name}.png"
        if key in self.ctx.images:
            self.blit(self.ctx.images[key], x, y)

    def text(self, x, y, s, color=LABEL, shadow=False):
        self.texts.append((x, y, s, color, shadow))

    def width(self, s):
        return int(round(self.font.getlength(s) / 2)) + len(s) * 0

    def render(self, bg):
        base = Image.new("RGBA", self.gui.size, BGS[bg])
        base.alpha_composite(self.gui)
        big = base.resize((base.width * S, base.height * S), Image.NEAREST)
        d = ImageDraw.Draw(big)
        for x, y, s, color, shadow in self.texts:
            X, Y = (self.ox + x) * S, (self.oy + y) * S - 2
            if shadow:
                d.text((X + 2, Y + 2), s, font=self.font, fill=tuple(int(c * 0.25) for c in color[:3]))
            d.text((X, Y), s, font=self.font, fill=color[:3])
        return big


def lang():
    p = HERE.parents[1] / "resourcepack/src/assets/minecraft/lang/ko_kr.json"
    return json.loads(p.read_text(encoding="utf-8")) if p.exists() else {}


def tw(sh, s):
    """Approximate client width: Unifont glyph advance / 2 (Hangul 8 px, ASCII ~5-6 px)."""
    return int(sh.font.getlength(s) / 2)


def screen(ctx, name, w, h, tex_w=None):
    sh = Shot(ctx, w, h)
    sh.blit(sh.tex(f"container/{name}.png"), 0, 0, crop=(0, 0, w, h))
    return sh


def inv_items(sh, x, y):
    for k, n in enumerate(("gem/ruby_9", "gem/sapphire_7", "gem/topaz_5", "consumable/health_potion_5",
                           "consumable/mana_potion_5", "currency/shard_medium")):
        sh.item(n, x + 18 * k, y + 58)


def main():
    ctx = build.run(check=True)
    L = lang()
    g = lambda k, d: L.get(k, d)  # noqa: E731
    OUT.mkdir(parents=True, exist_ok=True)
    shots = {}

    # anvil
    sh = screen(ctx, "anvil", 176, 166)
    sh.spr("container/anvil/text_field", 59, 20)
    sh.text(60, 6, g("container.repair", "Repair & Name"))
    sh.text(62, 24, "울림 깃든 장검", (255, 255, 255), True)
    sh.item("mob/orvin_blade", 27, 47)
    sh.item("material/reforge_stone_2", 76, 47)
    sh.item("mob/orvin_blade", 134, 47)
    cost = g("container.repair.cost", "Enchantment Cost: %1$s").replace("%1$s", "7")
    cw = tw(sh, cost)
    tx = 176 - 8 - cw - 2
    sh.gui.alpha_composite(Image.new("RGBA", (176 - 8 - tx + 2, 12), (0, 0, 0, 0x4F)), (sh.ox + tx - 2, sh.oy + 67))
    sh.text(tx, 69, cost, (0x80, 0xFF, 0x20), True)
    sh.text(8, 72, g("container.inventory", "Inventory"))
    inv_items(sh, 8, 84)
    shots["anvil"] = sh
    sh = screen(ctx, "anvil", 176, 166)
    sh.spr("container/anvil/text_field_disabled", 59, 20)
    sh.spr("container/anvil/error", 99, 45)
    sh.text(60, 6, g("container.repair", "Repair & Name"))
    sh.text(8, 72, g("container.inventory", "Inventory"))
    shots["anvil_error"] = sh

    # smithing
    sh = screen(ctx, "smithing", 176, 166)
    sh.text(44, 15, g("container.upgrade", "Upgrade Gear"))
    for x, n in ((8, "smithing_template_armor_trim"), (26, "sword"), (44, "ingot")):
        sh.spr(f"container/slot/{n}", x, 48)
    sh.text(8, 72, g("container.inventory", "Inventory"))
    inv_items(sh, 8, 84)
    shots["smithing"] = sh
    sh = screen(ctx, "smithing", 176, 166)
    sh.text(44, 15, g("container.upgrade", "Upgrade Gear"))
    sh.item("armor/heavy_helmet_fields", 26, 48)
    sh.spr("container/smithing/error", 65, 46)
    sh.text(8, 72, g("container.inventory", "Inventory"))
    shots["smithing_error"] = sh

    # grindstone
    sh = screen(ctx, "grindstone", 176, 166)
    sh.text(8, 6, g("container.grindstone_title", "Repair & Disenchant"))
    sh.item("mob/orvin_blade", 49, 19)
    sh.item("mob/orvin_blade", 129, 34)
    sh.text(8, 72, g("container.inventory", "Inventory"))
    inv_items(sh, 8, 84)
    shots["grindstone"] = sh
    sh = screen(ctx, "grindstone", 176, 166)
    sh.text(8, 6, g("container.grindstone_title", "Repair & Disenchant"))
    sh.spr("container/grindstone/error", 92, 31)
    sh.text(8, 72, g("container.inventory", "Inventory"))
    shots["grindstone_error"] = sh

    # enchanting
    sh = screen(ctx, "enchanting_table", 176, 166)
    sh.text(8, 6, g("container.enchant", "Enchant"))
    sh.item("mob/orvin_blade", 15, 47)
    sh.spr("container/slot/lapis_lazuli", 35, 47)
    for i, (state, lvl, cost) in enumerate((("", True, "5"), ("_highlighted", True, "14"), ("_disabled", False, "30"))):
        y = 14 + 19 * i
        sh.spr(f"container/enchanting_table/enchantment_slot{state}", 60, y)
        sh.spr(f"container/enchanting_table/level_{i + 1}{'' if lvl else '_disabled'}", 61, y)
        col = (0x68, 0x5E, 0x4A) if state == "" else (0xFF, 0xFF, 0x80) if lvl else (0x34, 0x2F, 0x25)
        sh.text(80, y + 2, "ᔑᒷ ⍑ᔑ∷ᓭ ᓵ", col)
        sh.text(80 + 86 - tw(sh, cost), y + 9, cost, (0x80, 0xFF, 0x20) if lvl else (0x40, 0x7F, 0x10), True)
    sh.text(8, 72, g("container.inventory", "Inventory"))
    inv_items(sh, 8, 84)
    shots["enchanting"] = sh

    # brewing
    sh = screen(ctx, "brewing_stand", 176, 166)
    t = g("container.brewing", "Brewing Stand")
    sh.text((176 - tw(sh, t)) // 2, 6, t)
    sh.spr("container/slot/brewing_fuel", 17, 17)
    sh.item("material/void_tendril", 79, 17)
    sh.item("consumable/health_potion_5", 56, 51)
    sh.spr("container/slot/potion", 79, 58)
    sh.item("consumable/mana_potion_5", 102, 51)
    sh.blit(sh.tex("sprites/container/brewing_stand/fuel_length.png").crop((0, 0, 12, 4)), 60, 44)
    sh.blit(sh.tex("sprites/container/brewing_stand/brew_progress.png").crop((0, 0, 9, 17)), 97, 16)
    sh.blit(sh.tex("sprites/container/brewing_stand/bubbles.png").crop((0, 9, 12, 29)), 63, 14 + 9)
    sh.text(8, 72, g("container.inventory", "Inventory"))
    inv_items(sh, 8, 84)
    shots["brewing"] = sh

    # beacon
    sh = screen(ctx, "beacon", 230, 219)
    for t, cx in ((g("block.minecraft.beacon.primary", "Primary Power"), 62),
                  (g("block.minecraft.beacon.secondary", "Secondary Power"), 169)):
        sh.text(cx - tw(sh, t) // 2, 10, t, (0xE0, 0xE0, 0xE0))
    pos = [(53, 22, "button_selected"), (77, 22, "button"), (53, 47, "button_highlighted"), (77, 47, "button"),
           (65, 72, "button_disabled"), (144, 47, "button"), (168, 47, "button_disabled")]
    for x, y, s in pos:
        sh.spr(f"container/beacon/{s}", x, y)
    sh.spr("container/beacon/button", 164, 107)
    sh.spr("container/beacon/confirm", 166, 109)
    sh.spr("container/beacon/button_highlighted", 190, 107)
    sh.spr("container/beacon/cancel", 192, 109)
    for x in (20, 41, 63, 86, 108):
        sh.item("gem/diamond_7", x, 109)
    inv_items(sh, 36, 137)
    shots["beacon"] = sh

    # merchant
    sh = screen(ctx, "villager", 276, 166)
    t = g("merchant.trades", "Trades")
    sh.text(5 - tw(sh, t) // 2 + 48, 6, t)
    title = "떠돌이 상인 - " + g("merchant.level.3", "기능공")
    sh.text(49 + 138 - tw(sh, title) // 2, 6, title)
    sh.spr("container/villager/experience_bar_background", 136, 16)
    sh.blit(sh.tex("sprites/container/villager/experience_bar_current.png").crop((0, 0, 40, 5)), 136, 16)
    sh.blit(sh.tex("sprites/container/villager/experience_bar_result.png").crop((40, 0, 62, 5)), 176, 16)
    for i in range(7):
        y = 18 + 20 * i
        state = "button_highlighted" if i == 1 else "button"
        sh.spr(f"widget/{state}", 5, y, 88, 20, border=4)
        sh.item("currency/shard_medium", 10, y + 2)
        if i % 2:
            sh.item("gem/topaz_5", 40, y + 2)
        sh.spr("container/villager/trade_arrow" + ("_out_of_stock" if i == 4 else ""), 60, y + 4)
        sh.item("consumable/health_potion_5", 73, y + 2)
    sh.spr("container/villager/scroller", 94, 18)
    sh.item("currency/shard_medium", 136, 37)
    sh.item("consumable/health_potion_5", 220, 37)
    sh.text(107, 72, g("container.inventory", "Inventory"))
    inv_items(sh, 108, 84)
    shots["merchant"] = sh

    # loom
    sh = screen(ctx, "loom", 176, 166)
    sh.text(8, 4, g("container.loom", "Loom"))
    sh.spr("container/slot/banner", 13, 26)
    sh.spr("container/slot/dye", 33, 26)
    sh.spr("container/slot/banner_pattern", 23, 45)
    for k in range(16):
        st = "pattern_selected" if k == 5 else "pattern_highlighted" if k == 2 else "pattern"
        sh.spr(f"container/loom/{st}", 60 + 14 * (k % 4), 13 + 14 * (k // 4))
    sh.spr("container/loom/scroller", 119, 13)
    sh.text(8, 72, g("container.inventory", "Inventory"))
    inv_items(sh, 8, 84)
    shots["loom"] = sh

    # stonecutter
    sh = screen(ctx, "stonecutter", 176, 166)
    sh.text(8, 5, g("container.stonecutter", "Stonecutter"))
    sh.item("material/reforge_stone_2", 20, 33)
    for k in range(12):
        st = "recipe_selected" if k == 1 else "recipe_highlighted" if k == 6 else "recipe"
        x, y = 52 + 16 * (k % 4), 15 + 18 * (k // 4)
        sh.spr(f"container/stonecutter/{st}", x, y)
        sh.item("material/reforge_stone_2", x, y + 1)
    sh.spr("container/stonecutter/scroller", 119, 15)
    sh.item("material/reforge_stone_2", 143, 33)
    sh.text(8, 72, g("container.inventory", "Inventory"))
    inv_items(sh, 8, 84)
    shots["stonecutter"] = sh

    # cartography: empty desk and with a map
    for variant in ("empty", "map"):
        sh = screen(ctx, "cartography_table", 176, 166)
        sh.text(8, 4, g("container.cartography_table", "Cartography Table"))
        if variant == "map":
            sh.spr("container/cartography_table/map", 67, 13)
            sh.spr("container/cartography_table/locked", 118, 60)
        else:
            sh.spr("container/cartography_table/error", 35, 31)
        sh.text(8, 72, g("container.inventory", "Inventory"))
        shots[f"cartography_{variant}"] = sh

    panel_shots(ctx, g, shots)

    for name, sh in shots.items():
        for bg in BGS:
            sh.render(bg).save(OUT / f"{name}_{bg}.png")
    # contact sheet (dark)
    ims = [Image.open(OUT / f"{n}_dark.png") for n in shots]
    cols = 3
    cw = max(i.width for i in ims)
    ch = max(i.height for i in ims)
    rows = (len(ims) + cols - 1) // cols
    sheet = Image.new("RGBA", (cw * cols, ch * rows), BGS["dark"])
    for k, im in enumerate(ims):
        sheet.alpha_composite(im, ((k % cols) * cw, (k // cols) * ch))
    sheet.save(OUT / "sheet_dark.png")
    print(f"wrote {len(shots) * 2 + 1} previews to {OUT}")


ICONS = ["material/rust_bark", "gem/ruby_9", "material/prism_shard", "material/rusted_gear", "gem/sapphire_7",
         "consumable/health_potion_5", "material/bell_fragment", "material/frost_fang", "gem/topaz_5",
         "material/song_grass", "consumable/mana_potion_5", "material/abyss_pearl", "material/wind_feather",
         "gem/emerald_9"]


def outline_text(sh, x, y, s, color):
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        sh.text(x + dx, y + dy, s, (0, 0, 0))
    sh.text(x, y, s, color)


def panel_shots(ctx, g, shots):
    """Creative inventory, recipe book, advancements, menu chrome, popup, XP bar (gen/vanilla_panels.py)."""
    # ------------------------------------------------------------ creative: items / search / inventory
    for kind, tex, title in (("creative_items", "tab_items", "건축 블록"), ("creative_search", "tab_item_search",
                                                                         "아이템 검색"),
                             ("creative_inventory", "tab_inventory", None)):
        sh = Shot(ctx, 195, 136, pad=44)
        sel_top = 7 if kind == "creative_search" else 1
        sel_bot = 7 if kind == "creative_inventory" else 0

        def tabx(i):
            return 169 if i == 7 else 27 * (i - 1)
        for i in range(1, 8):
            if i != sel_top:
                sh.spr(f"container/creative_inventory/tab_top_unselected_{i}", tabx(i), -28)
            if i != sel_bot:
                sh.spr(f"container/creative_inventory/tab_bottom_unselected_{i}", tabx(i), 132)
        sh.blit(sh.tex(f"container/creative_inventory/{tex}.png"), 0, 0, crop=(0, 0, 195, 136))
        if sel_top:
            sh.spr(f"container/creative_inventory/tab_top_selected_{sel_top}", tabx(sel_top), -28)
        if sel_bot:
            sh.spr(f"container/creative_inventory/tab_bottom_selected_{sel_bot}", tabx(sel_bot), 132)
        for i in range(1, 8):
            sh.item(ICONS[i - 1], tabx(i) + 5, -28 + 9)
            sh.item(ICONS[7 + i - 1], tabx(i) + 5, 132 + 7)
        if title:
            sh.text(8, 6, title)
        if kind == "creative_search":
            sh.text(82, 6, "종", (255, 255, 255))
        if kind != "creative_inventory":
            for k in range(30):
                sh.item(ICONS[k % len(ICONS)], 9 + 18 * (k % 9), 18 + 18 * (k // 9))
            sh.spr("container/creative_inventory/scroller", 175, 18)
        else:
            sh.item("consumable/health_potion_5", 35, 20)
            for k in range(6):
                sh.item(ICONS[k], 9 + 18 * k, 54)
        for k in range(5):
            sh.item(ICONS[k + 3], 9 + 18 * k, 112)
        shots[kind] = sh

    # ------------------------------------------------------------ recipe book beside the inventory
    sh = Shot(ctx, 149 + 176, 166, pad=44)
    sh.blit(sh.tex("recipe_book.png"), 0, 0, crop=(1, 1, 148, 167))
    for i in range(4):
        if i == 0:
            sh.spr("recipe_book/tab_selected", -32, 3 + 27 * i)
            sh.item(ICONS[i], -32 + 9, 3 + 27 * i + 5)
        else:
            sh.spr("recipe_book/tab", -30, 3 + 27 * i)
            sh.item(ICONS[i + 4], -30 + 9, 3 + 27 * i + 5)
    sh.spr("widget/text_field", 25, 13, 81, 14, border=1)
    sh.text(29, 16, "검색...", (0x80, 0x80, 0x80), True)
    sh.spr("recipe_book/filter_enabled", 110, 12)
    for k in range(20):
        x, y = 11 + 25 * (k % 5), 31 + 25 * (k // 5)
        kind = "craftable" if k % 3 != 2 else "uncraftable"
        sh.spr(f"recipe_book/slot_{'many_' if k % 4 == 1 else ''}{kind}", x, y)
        sh.item(ICONS[k % len(ICONS)], x + 4, y + 4)
    sh.spr("recipe_book/slot_highlight_back", 11 + 25, 31)
    sh.spr("recipe_book/slot_highlight_front", 11 + 25, 31)
    sh.spr("recipe_book/page_backward", 38, 137)
    sh.spr("recipe_book/page_forward_highlighted", 93, 137)
    sh.text(63, 141, "1/3", (255, 255, 255), True)
    inv = sh.tex("container/inventory.png")
    sh.blit(inv, 149, 0, crop=(0, 0, 176, 166))
    sh.spr("recipe_book/button_highlighted", 149 + 104, 61)
    # overlay popup with alternatives, over the grid
    ox, oy = 30, 60
    sh.spr("recipe_book/overlay_recipe", ox, oy, 4 + 25 * 3 + 4, 4 + 25 + 4 + 1, border=4)
    for j, st in enumerate(("crafting_overlay", "crafting_overlay_highlighted", "crafting_overlay_disabled")):
        sh.spr(f"recipe_book/{st}", ox + 4 + 25 * j, oy + 5)
    shots["recipe_book"] = sh

    sh = Shot(ctx, 200, 40, pad=20)
    names = ["filter_enabled", "filter_enabled_highlighted", "filter_disabled", "filter_disabled_highlighted",
             "furnace_filter_enabled", "furnace_filter_disabled"]
    for k, n in enumerate(names):
        sh.spr(f"recipe_book/{n}", 30 * k, 0)
    for k, n in enumerate(("furnace_overlay", "furnace_overlay_highlighted", "furnace_overlay_disabled",
                           "crafting_overlay_disabled_highlighted")):
        sh.spr(f"recipe_book/{n}", 28 * k, 20)
    for k, n in enumerate(("page_backward", "page_backward_highlighted", "page_forward",
                           "page_forward_highlighted")):
        sh.spr(f"recipe_book/{n}", 120 + 15 * k, 20)
    shots["recipe_bits"] = sh

    # ------------------------------------------------------------ advancements
    sh = Shot(ctx, 252, 140, pad=44)
    for i in range(5):
        place = "left" if i == 0 else "middle"
        if i != 1:
            sh.spr(f"advancements/tab_above_{place}", 32 * i, -28)
    vp = Image.new("RGBA", (234, 113), (46, 52, 58, 255))
    sh.blit(vp, 9, 18)
    # connection lines (client: white core, black outline)
    from PIL import ImageDraw as _D
    d = _D.Draw(sh.gui)
    pts = [(40, 60), (90, 60), (90, 100), (140, 60), (190, 60)]
    for a, b in ((0, 1), (1, 2), (1, 3), (3, 4)):
        (x0, y0), (x1, y1) = pts[a], pts[b]
        d.line([(sh.ox + x0, sh.oy + y0), (sh.ox + x1, sh.oy + y1)], fill=(0, 0, 0, 255), width=3)
        d.line([(sh.ox + x0, sh.oy + y0), (sh.ox + x1, sh.oy + y1)], fill=(255, 255, 255, 255), width=1)
    frames = [("task", True), ("goal", True), ("task", False), ("challenge", True), ("challenge", False)]
    for k, ((x, y), (fk, ob)) in enumerate(zip(pts, frames)):
        if k == 1:
            sh.spr("advancements/box_obtained", x - 13, y - 13, 150, 26, border=10)
            sh.spr("advancements/title_box", x - 13, y + 10, 150, 32, border=10)
            sh.text(x + 18, y - 4, "첫 울림", (255, 255, 255), True)
            sh.text(x - 6, y + 18, "종을 처음 울리세요.", (0x55, 0xFF, 0x55))
        sh.spr(f"advancements/{fk}_frame_{'obtained' if ob else 'unobtained'}", x - 13, y - 13)
        sh.item(ICONS[k], x - 8, y - 8)
    sh.blit(sh.tex("advancements/window.png"), 0, 0, crop=(0, 0, 252, 140))
    sh.spr("advancements/tab_above_middle_selected", 32, -28)
    for i in range(5):
        sh.item(ICONS[i + 6], 32 * i + 6, -28 + 9 + (0 if i == 1 else 2))
    sh.text(8, 6, g("gui.advancements", "Advancements"))
    shots["advancements"] = sh

    sh = Shot(ctx, 260, 70, pad=20)
    x = 0
    for side, places, w, h in (("above", ("left", "middle", "right"), 28, 32),
                               ("below", ("left", "middle", "right"), 28, 32),
                               ("left", ("top", "middle", "bottom"), 32, 28)):
        for pl in places:
            for sel in ("", "_selected"):
                sh.spr(f"advancements/tab_{side}_{pl}{sel}", x, 0)
                x += w + 2 if side != "left" else 0
                if side == "left":
                    x += w + 2
    for k, (fk, ob) in enumerate([(a, b) for a in ("task", "goal", "challenge") for b in (True, False)]):
        sh.spr(f"advancements/{fk}_frame_{'obtained' if ob else 'unobtained'}", 30 * k, 40)
    sh.spr("advancements/box_unobtained", 185, 40, 80, 26, border=10)
    shots["advancement_bits"] = sh

    # ------------------------------------------------------------ options screen (in-world) + popup
    W, H = 320, 200
    sh = Shot(ctx, W, H, pad=0)
    bg = sh.tex("inworld_menu_background.png")
    for y in range(0, H, 32):
        for x in range(0, W, 32):
            sh.blit(bg, x, y)
    lst = sh.tex("inworld_menu_list_background.png")
    for y in range(33, H - 33, 32):
        for x in range(0, W, 32):
            sh.blit(lst.crop((0, 0, 32, min(32, H - 33 - y))), x, y)
    for x in range(0, W, 32):
        sh.blit(sh.tex("inworld_header_separator.png"), x, 31)
        sh.blit(sh.tex("inworld_footer_separator.png"), x, H - 33)
    sh.text(W // 2 - 10, 12, "설정", (255, 255, 255), True)
    labels = ["시야 거리: 12청크", "밝기: 보통", "GUI 크기: 2", "언어...", "음악 및 소리...", "조작..."]
    for k, lb in enumerate(labels):
        col, row = k % 2, k // 2
        x, y = W // 2 - 155 + 160 * col, 44 + 24 * row
        st = "button_highlighted" if k == 3 else "button"
        if k == 0:
            sh.spr("widget/slider", x, y, 150, 20, border=4)
            sh.spr("widget/slider_handle", x + 70, y)
        else:
            sh.spr(f"widget/{st}", x, y, 150, 20, border=4)
        sh.text(x + 75 - tw(sh, lb) // 2, y + 6, lb, (255, 255, 255), True)
    sh.spr("widget/button", W // 2 - 100, H - 27, 200, 20, border=4)
    sh.text(W // 2 - 8, H - 21, "완료", (255, 255, 255), True)
    # popup
    sh.spr("popup/background", W // 2 - 118 + 20, 116, 196, 46, border=6)
    sh.text(W // 2 - 60, 124, "연결을 끊으시겠습니까?", (255, 255, 255), True)
    sh.spr("widget/button", W // 2 - 60, 138, 56, 20, border=4)
    sh.spr("dialog/warning_button", W // 2 + 4, 138)
    sh.spr("dialog/warning_button_highlighted", W // 2 + 28, 138)
    sh.spr("widget/cross_button", W // 2 + 64, 120)
    sh.spr("widget/cross_button_highlighted", W // 2 + 80, 120)
    sh.spr("widget/page_backward", 6, H - 26)
    sh.spr("widget/page_forward_highlighted", 34, H - 26)
    shots["options_popup"] = sh

    # ------------------------------------------------------------ hotbar + xp level
    sh = Shot(ctx, 240, 50, pad=10)
    ox = (240 - 182) // 2
    Hh = 50
    sh.spr("hud/hotbar", ox, Hh - 22)
    sh.spr("hud/hotbar_selection", ox - 1, Hh - 23)
    sh.spr("hud/experience_bar_background", ox, Hh - 29)
    prog = sh.tex("sprites/hud/experience_bar_progress.png").crop((0, 0, 120, 5))
    sh.blit(prog, ox, Hh - 29)
    lvl = "27"
    outline_text(sh, 120 - tw(sh, lvl) // 2, Hh - 35, lvl, (0x80, 0xFF, 0x20))
    shots["xp_level"] = sh


if __name__ == "__main__":
    main()
