#!/usr/bin/env python3
"""Renders docs/world/palettes.png: per-region block palettes (flat swatches of each block's average texture colour,
read from the vanilla client assets for reference only — no texture is copied). Order inside a row = the region's
gradient (dark/low -> light/high). Source of truth for the lists: docs/WORLD.md §3 (keep in sync)."""
import glob
import os

from PIL import Image, ImageDraw, ImageFont

TEX = "/home/user/mcclient/assets/assets/minecraft/textures/block"
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
PAL = {
    "Lumen Harbor (statue)": ["andesite", "stone", "tuff", "dead_brain_coral_block", "calcite", "polished_calcite_bricks",
                                         "polished_calcite", "smooth_quartz", "oxidized_copper", "weathered_copper", "prismarine", "sea_lantern"],
    "Whispering Fields": ["coarse_dirt", "dirt_path", "mossy_cobblestone", "andesite", "stone_bricks", "spruce_planks", "stripped_spruce_log",
                          "hay_block_side", "moss_block", "diorite", "calcite", "weathered_copper", "wildflowers", "golden_dandelion"],
    "Rustwood": ["dark_oak_log", "poplar_log", "packed_mud", "rooted_dirt", "granite", "cinnabar_bricks", "raw_copper_block",
                 "copper_block", "exposed_copper", "weathered_copper", "oxidized_copper", "red_poplar_leaves", "orange_poplar_leaves", "yellow_poplar_leaves"],
    "Glass Dunes": ["red_sandstone", "cut_red_sandstone", "orange_terracotta", "sandstone", "cut_sandstone", "smooth_sandstone",
                    "chiseled_sandstone", "sulfur_bricks", "calcite", "gold_block", "light_blue_stained_glass", "white_stained_glass", "cyan_stained_glass"],
    "Hushed Tundra": ["spruce_log", "tuff", "stone", "diorite", "polished_diorite", "calcite", "polished_calcite_bricks", "snow_bricks",
                      "snow", "packed_ice_bricks", "packed_ice", "blue_ice", "pale_oak_log", "stripped_pale_oak_log"],
    "Ashen Mire": ["blackstone", "polished_blackstone_bricks", "basalt_side", "smooth_basalt", "mud", "muddy_mangrove_roots_side", "packed_mud",
                   "mud_bricks", "tuff", "gravel", "gilded_blackstone", "magma", "shroomlight", "sulfur", "potent_sulfur"],
    "Hollow Deep": ["sculk", "obsidian", "crying_obsidian", "deepslate_tiles", "polished_deepslate", "cobbled_deepslate", "tuff_bricks",
                    "dripstone_block", "amethyst_block", "glow_lichen", "verdant_froglight_side", "prismarine", "sea_lantern"],
    "Fallen Belfry": ["blackstone", "polished_blackstone_bricks", "gilded_blackstone", "deepslate_bricks", "tuff_bricks", "chiseled_tuff_bricks",
                      "polished_tuff", "oxidized_copper", "weathered_copper", "raw_gold_block", "gold_block", "purple_stained_glass", "pearlescent_froglight_side"],
}


ALIAS = {"smooth_quartz": "quartz_block_bottom", "smooth_sandstone": "sandstone_top"}


def avg(name):
    name = ALIAS.get(name, name)
    cands = [os.path.join(TEX, name + ".png")] + sorted(glob.glob(os.path.join(TEX, name + "*.png")))
    for p in cands:
        if os.path.exists(p):
            im = Image.open(p).convert("RGBA")
            im = im.crop((0, 0, im.width, min(im.width, im.height)))
            px = [q for q in im.get_flattened_data() if q[3] > 128]
            if px:
                return tuple(sum(q[i] for q in px) // len(px) for i in range(3))
    return (255, 0, 255)


def main():
    sw, pad, lab = 64, 6, 230
    rows = len(PAL)
    cols = max(len(v) for v in PAL.values())
    W, H = lab + cols * (sw + pad) + pad, rows * (sw + 34) + 20
    img = Image.new("RGB", (W, H), (24, 20, 18))
    d = ImageDraw.Draw(img)
    f = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 14)
    fs = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 9)
    for r, (title, blocks) in enumerate(PAL.items()):
        y = 10 + r * (sw + 34)
        d.text((10, y + sw // 2), title, font=f, fill=(240, 225, 190), anchor="lm")
        for c, b in enumerate(blocks):
            x = lab + pad + c * (sw + pad)
            d.rectangle([x, y, x + sw, y + sw], fill=avg(b), outline=(10, 8, 6))
            d.text((x + sw // 2, y + sw + 4), b.replace("_side", "")[:16], font=fs, fill=(200, 190, 170), anchor="mt")
    img.save(os.path.join(ROOT, "docs/world/palettes.png"))


if __name__ == "__main__":
    main()
