#!/usr/bin/env python3
"""Authoring script for the appearance & collection icons (docs/modules/diversity_cosmetics.md §9).

    python3 tools/pack/art/cosmetic_icons.py            # writes sprites + resourcepack/items/cosmetic_icons.yml + preview

Hand-drawn 16x16 palette-indexed rows (same conventions as misc_items.py: '.' empty, 'o' ink.1, the 1 px
ink outline is added automatically, keys in ``noline`` never spawn an outline). Light comes from the top-left.

* GUI icons: wardrobe / dye / pet / mount / exchange tabs, empty and locked states, eye toggles, mirror.
* Dye bottles: one per dye in content/dyes/dyes.yml. The liquid is the dye's own palette ramp around its
  ``tone`` (so the bottle shows exactly the colour the dye paints); the bottle shape follows rarity
  (common flask, uncommon tall bottle, rare sealed jar, epic crystal vial).
* Pet / mount unlock items use the 3D creature models (tools/pack/art/cosmetic_models.py), not sprites here.

Icons that already exist elsewhere in the pack (title tag, exchange token, equipment slot silhouettes, the
locked slot, the sort arrows) are aliased in the items file so a concept looks the same everywhere.
"""
from __future__ import annotations

import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(ROOT / "tools" / "pack"))

from misc_items import Icon, render  # noqa: E402

SPRITES = ROOT / "resourcepack" / "sprites" / "item" / "cosmetic"
ITEMS = ROOT / "resourcepack" / "items" / "cosmetic_icons.yml"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "cosmetics"
DYES = ROOT / "plugin" / "src" / "main" / "resources" / "content" / "dyes" / "dyes.yml"
PALETTE = ROOT / "resourcepack" / "palette.yml"


class CIcon(Icon):
    @property
    def sprite(self):
        return "item/cosmetic/" + self.id


# ------------------------------------------------------------------------------------------ bottles
GLASS = {"g": "ui.3@150", "e": "ui.3@45", "h": "physical.2"}

BOTTLES = {
    "common": ([
        "................",
        "......cccC......",
        "......cCCC......",
        ".....gggggg.....",
        "......geeg......",
        "......geeg......",
        ".....geeeeg.....",
        "....gLLLLLLg....",
        "...gLhLMMMMSg...",
        "...gLhMMMMMSg...",
        "...gLMMMMMMSg...",
        "...gMMMMMMSSg...",
        "...gMMMMMSSDg...",
        "....gSSSSSDg....",
        ".....gggggg.....",
        "................",
    ], {"c": "wood.3", "C": "wood.2"}, ""),
    "uncommon": ([
        "................",
        "......ccCC......",
        "......cCCC......",
        ".....tTTTTt.....",
        "......geeg......",
        ".....geeeeg.....",
        "....geeeeeeg....",
        "....gLLLLLLg....",
        "....gLhMMMSg....",
        "....gLhMMMSg....",
        "....gLMMMMSg....",
        "....gMMMMMSg....",
        "....gMMMMSSg....",
        "....gDSSSSDg....",
        ".....gggggg.....",
        "................",
    ], {"c": "wood.3", "C": "wood.2", "t": "leather.3", "T": "leather.2"}, ""),
    "rare": ([
        "................",
        "................",
        ".....wwwwww.....",
        "....wWWWWWWw....",
        "....aAAAAAAB....",
        ".....geeeeg.....",
        "....gLLLLLLg....",
        "...gLhLMMMMSg...",
        "...gLhMMMMMSg...",
        "..gLMMMMMMMSSg..",
        "..gLMMMMMMMSSg..",
        "..gMMMMMMMSSDg..",
        "..gMMMMMMSSSDg..",
        "...gSSSSSSDDg...",
        "....gggggggg....",
        "................",
    ], {"w": "parch.4", "W": "parch.3", "a": "gold.4", "A": "gold.3", "B": "gold.2"}, ""),
    "epic": ([
        ".......aA.....s.",
        "......aAAB......",
        "......ABBB......",
        ".......gg.......",
        "......gLLg......",
        ".....gLhMSg.....",
        "....gLhMMMSg....",
        "...gLhMMMMMSg...",
        "...gLMMMMMMSg...",
        "...gLMMMMMSSg...",
        "....gMMMMSSg....",
        ".....gMMSDg.....",
        "......gSDg......",
        ".......gg.......",
        ".....aAAAAB.....",
        "................",
    ], {"a": "gold.4", "A": "gold.3", "B": "gold.2", "s": "gold.5"}, "s"),
}
BOTTLES["legendary"] = BOTTLES["epic"]


def ramp_len(pal, ramp):
    n = 0
    while True:
        try:
            pal.rgba(f"{ramp}.{n}")
        except Exception:
            return n
        n += 1


def liquid(pal, ramp, tone):
    n = ramp_len(pal, ramp)
    c = lambda i: f"{ramp}.{max(0, min(n - 1, i))}"
    hi = f"{ramp}.{tone + 1}" if tone + 1 < n else "physical.2"
    return {"L": hi, "M": c(tone), "S": c(tone - 1), "D": c(tone - 2)}


def bottle(mid, rarity, liq, note):
    rows, keys, noline = BOTTLES[rarity]
    k = dict(GLASS)
    k.update(keys)
    k.update(liq)
    return CIcon(mid, rows, k, note, noline=noline)


def empty_liquid():
    return {"L": "ui.3@45", "M": "ui.3@45", "S": "ui.3@45", "D": "ui.3@45", "h": "ui.3@90"}


def shadow(icon_rows, keys, tone="ink.4", deep="ink.3"):
    """Silhouette version of a drawing: every painted key becomes a dim stone tone (locked states)."""
    out = {}
    for ch in {c for r in icon_rows for c in r if c not in ".*_o"}:
        out[ch] = deep if ch in "SDdBn" else tone
    return out


LOCK = [  # 5x6 padlock, drawn over the bottom-right corner
    ".kkk.",
    "k...k",
    "k...k",
    "PPPPP",
    "PPqPP",
    "QQQQQ",
]
LOCK_KEYS = {"k": "steel.3", "P": "gold.3", "Q": "gold.2", "q": "ink.1"}


def with_lock(rows, x0=10, y0=9):
    rows = [list(r) for r in rows]
    for dy, line in enumerate(LOCK):
        for dx, ch in enumerate(line):
            if ch != ".":
                rows[y0 + dy][x0 + dx] = ch
            elif line[0] == "k" and 0 < dx < 4:
                rows[y0 + dy][x0 + dx] = "_"     # hole of the shackle stays see-through
    # clear one pixel of breathing room left of the lock body
    for dy in range(3, 6):
        if rows[y0 + dy][x0 - 1] not in ".":
            rows[y0 + dy][x0 - 1] = "*"
    return ["".join(r) for r in rows]


# ------------------------------------------------------------------------------------------ gui drawings
TUNIC = [
    "................",
    "................",
    "....LLa..aSS....",
    "...LLLaaaaSSS...",
    "..LLLMMMMMMSSS..",
    ".LLLMMMMMMMMSSS.",
    ".LLMMMMMMMMMMSS.",
    ".DDLMMMMMMMMSDD.",
    "...LMMMMMMMMS...",
    "...LMMMMMMMMS...",
    "...bbbbBbbbbb...",
    "...LMMMMMMMMS...",
    "...LMMMMMMMMS...",
    "...LMMMMMMMMS...",
    "...DDDDDDDDDD...",
    "................",
]
TUNIC_KEYS = {"L": "cloth.3", "M": "cloth.2", "S": "cloth.1", "D": "cloth.0", "a": "gold.4",
              "b": "leather.2", "B": "gold.3"}

POT = [
    "................",
    "...........wW...",
    "..........wW....",
    ".........wW.....",
    "..aaaaaawWaaaa..",
    ".aRRrrYYwWybbcA.",
    ".ARrrYYyWyybccB.",
    ".AAAAAAAAAAAAAB.",
    "..AAAAAAAAAAAB..",
    "..ApAAAAAAAAAB..",
    "..AAAAAAAAAAAB..",
    "...AAAAAAAAABB..",
    "...BAAAAAAAABB..",
    "....BBBBBBBBB...",
    "................",
    "................",
]
POT_KEYS = {"w": "wood.3", "W": "wood.2", "a": "bronze.3", "A": "bronze.2", "B": "bronze.1", "p": "bronze.3",
            "R": "hp.2", "r": "hp.1", "Y": "lightning.1", "y": "lightning.0", "b": "mp.2", "c": "mp.1"}

PAW = [
    "................",
    "....LL....LL....",
    "...LMML..LMML...",
    "...LMMS..LMMS...",
    "....SS....SS....",
    ".LL..........LL.",
    "LMML........LMML",
    "LMMS..LLLL..LMMS",
    ".SS..LMMMML..SS.",
    "....LMMMMMMS....",
    "...LMMMMMMMMS...",
    "...LMMMMMMMMS...",
    "...MMMMMMMMMS...",
    "....SMMSSMMS....",
    ".....SS..SS.....",
    "................",
]
PAW_KEYS = {"L": "leather.3", "M": "leather.2", "S": "leather.1"}

SHOE = [
    "................",
    ".....LLLLLL.....",
    "...LLMMMMMMSS...",
    "..LMMSSSSSSMMS..",
    ".LMMS......SMMS.",
    ".LMS........MMS.",
    "LMMS........SMMS",
    "LMn..........nMS",
    "LMS..........SMS",
    "LMn..........nMS",
    "LMS..........SMS",
    ".LMS........SMS.",
    ".LMn........nMS.",
    ".LLM........SSD.",
    ".DDD........DDD.",
    "................",
]
SHOE_KEYS = {"L": "steel.3", "M": "steel.2", "S": "steel.1", "D": "steel.0", "n": "ink.3"}

SWAP = [
    "................",
    ".........a......",
    ".........aa.....",
    "..aaaaaaaaAa....",
    "..AAAAAAAAAAB...",
    "..BBBBBBBBBB....",
    ".........BB.....",
    ".........B......",
    "......L.........",
    ".....LL.........",
    "....LLMMMMMMMM..",
    "...LMMMMMMMMMM..",
    "....SSSSSSSSSS..",
    ".....SS.........",
    "......S.........",
    "................",
]
SWAP_KEYS = {"a": "gold.4", "A": "gold.3", "B": "gold.2", "L": "parch.5", "M": "parch.4", "S": "parch.2"}

MIRROR = [
    "................",
    ".....aAAAB......",
    "....aCCCcCB.....",
    "...aCcccccCB....",
    "...ACccccCcB....",
    "...ACcccCccB....",
    "...AcccCcccB....",
    "....AcCcccB.....",
    ".....BBBBB......",
    ".......aB.......",
    ".......wW.......",
    ".......wW.......",
    ".......wW.......",
    ".......wW.......",
    ".......WD.......",
    "................",
]
MIRROR_KEYS = {"a": "gold.4", "A": "gold.3", "B": "gold.2", "C": "cyan.4", "c": "cyan.3",
               "w": "wood.3", "W": "wood.2", "D": "wood.1"}

EYE = [
    "................",
    "................",
    "................",
    "................",
    ".....wwwwww.....",
    "...wwwIIIIwww...",
    "..wwwIippHIwww..",
    "..wwwIippIIwww..",
    "...wwwIIIIwww...",
    ".....wwwwww.....",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
]
EYE_KEYS = {"w": "parch.5", "I": "cyan.3", "i": "cyan.2", "p": "ink.1", "H": "physical.2"}

EYE_SHUT = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "..w..........w..",
    "...ww......ww...",
    ".....wwwwww.....",
    "....w..w..w.....",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
]

HELM = [
    "................",
    "..............x.",
    ".....LLLLLL..xX.",
    "....LMMMMMMSxX..",
    "...LMMMMMMMxX...",
    "...LMMMMMMxXS...",
    "...LMddddxXdS...",
    "...LMMMdxXMMS...",
    "...LMMMxXMMMS...",
    "...SMMxXMMMMS...",
    "...SSxXMMMMSS...",
    "....xXSSSSSS....",
    "...xX...........",
    "..xX............",
    "..X.............",
    "................",
]
HELM_KEYS = {"L": "steel.3", "M": "steel.2", "S": "steel.1", "d": "ink.2", "x": "hp.2", "X": "hp.1"}


def gui_icons():
    out = []
    add = lambda mid, rows, keys, note, noline="": out.append(CIcon("gui/" + mid, rows, keys, note, noline))
    add("tab_appearance", TUNIC, TUNIC_KEYS, "Wardrobe tab: a dyed tunic with a gold collar and belt.")
    add("tab_dye", POT, POT_KEYS,
        "Dye tab: a bronze dye pot holding three colours, a stirring stick.")
    add("tab_pet", PAW, PAW_KEYS, "Companion tab: a paw print.")
    add("tab_mount", SHOE, SHOE_KEYS, "Mount tab: an iron horseshoe with nail holes.")
    add("tab_exchange", SWAP, SWAP_KEYS, "Exchange tab: a gold arrow and a parchment arrow trading places.")
    add("own_look", MIRROR, MIRROR_KEYS, "'Own look' choice: a hand mirror.")
    add("eye_open", EYE, EYE_KEYS, "Visible toggle: an open eye.")
    add("eye_closed", EYE_SHUT, {"w": "parch.4"}, "Hidden toggle: a closed eye with lashes.")
    add("hidden_helmet", HELM, HELM_KEYS, "Hidden helmet look: a helm struck through.")
    pet_dim = shadow(PAW, PAW_KEYS, "ink.5", "ink.4")
    shoe_dim = shadow(SHOE, SHOE_KEYS, "ink.5", "ink.4")
    add("pet_empty", PAW, pet_dim, "No companion out: a paw print pressed into stone.")
    add("mount_empty", SHOE, shoe_dim, "No favourite mount: a horseshoe outline in stone.")
    lock_pet = dict(shadow(PAW, PAW_KEYS))
    lock_pet.update(LOCK_KEYS)
    add("locked_pet", with_lock(PAW), lock_pet, "Companion not collected: a stone paw with a padlock.")
    lock_shoe = dict(shadow(SHOE, SHOE_KEYS))
    lock_shoe.update(LOCK_KEYS)
    add("locked_mount", with_lock(SHOE), lock_shoe, "Mount not collected: a stone horseshoe with a padlock.")
    rows, keys, _ = BOTTLES["common"]
    k = dict(GLASS)
    k.update(keys)
    k.update(empty_liquid())
    add("well_empty", rows, k, "Empty dye well: the common flask with nothing in it.")
    kd = {ch: v for ch, v in shadow(rows, {**keys, **GLASS, **empty_liquid()}).items()}
    kd.update(LOCK_KEYS)
    add("dye_locked", with_lock(rows, 10, 9), kd, "Dye not collected: a stone flask with a padlock.")
    return out


def dye_icons(pal):
    import yaml
    dyes = yaml.safe_load(DYES.read_text(encoding="utf-8"))
    out = []
    for did, d in dyes.items():
        liq = liquid(pal, d["ramp"], int(d["tone"]))
        out.append(bottle(f"dye/{did}", d.get("rarity", "common"), liq,
                          f"{d['name']} ({d['rarity']}): liquid {d['ramp']} around tone {d['tone']}."))
    return out


ALIASES = {
    "gui/cosmetic/tab_title": {"sprite": "item/progression/title/worn"},
    "gui/cosmetic/token": {"sprite": "item/progression/title/exchange"},
    "gui/cosmetic/locked_look": {"gen": "gui/slot_locked"},
    "gui/cosmetic/weapon_switch": {"gen": "gui/sort"},
    "gui/cosmetic/slot_main_hand": {"gen": "gui/slot_main_hand"},
    "gui/cosmetic/slot_helmet": {"gen": "gui/slot_helmet"},
    "gui/cosmetic/slot_chest": {"gen": "gui/slot_chest"},
    "gui/cosmetic/slot_legs": {"gen": "gui/slot_legs"},
    "gui/cosmetic/slot_boots": {"gen": "gui/slot_boots"},
    "gui/achievement/wardrobe": {"sprite": "item/cosmetic/gui/tab_appearance"},
    "gui/achievement/dyes": {"sprite": "item/cosmetic/gui/tab_dye"},
    "gui/achievement/pets": {"sprite": "item/cosmetic/gui/tab_pet"},
    "gui/achievement/mounts": {"sprite": "item/cosmetic/gui/tab_mount"},
}

# every context except the head: a hidden helmet draws nothing when worn
NOT_HEAD = ["gui", "fixed", "ground", "on_shelf", "firstperson_righthand", "firstperson_lefthand",
            "thirdperson_righthand", "thirdperson_lefthand"]


def write(icons):
    import shutil
    if SPRITES.exists():
        shutil.rmtree(SPRITES)
    for ic in icons:
        p = SPRITES / f"{ic.id}.yml"
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(ic.yaml().replace("tools/pack/art/misc_items.py", "tools/pack/art/cosmetic_icons.py"),
                     encoding="utf-8")
    empty = ROOT / "resourcepack" / "models" / "cosmetic" / "empty.json"
    empty.parent.mkdir(parents=True, exist_ok=True)
    empty.write_text('{"elements": []}\n', encoding="utf-8")
    lines = [
        "# Appearance & collection icons (docs/modules/diversity_cosmetics.md §9). Sprites: resourcepack/sprites/item/cosmetic/",
        "# (authored with tools/pack/art/cosmetic_icons.py; do not edit by hand). Pet / mount unlock icons are the 3D",
        "# creature models in cosmetic_models.yml.",
        "defaults: {type: generated}",
        "items:",
    ]
    for ic in icons:
        if ic.id == "gui/hidden_helmet":
            continue
        mid = ("gui/cosmetic/" + ic.id[4:]) if ic.id.startswith("gui/") else "cosmetic/" + ic.id
        lines.append(f"  {mid}: {{texture: {{sprite: {ic.sprite}}}}}")
    for mid, spec in ALIASES.items():
        k, v = next(iter(spec.items()))
        lines.append(f"  {mid}: {{texture: {{{k}: {v}}}}}")
    lines.append("  # worn: draws nothing (no equipment asset either, see ItemStacks.applyLook); elsewhere: the icon")
    lines.append("  cosmetic/hidden_helmet:")
    lines.append("    type: model")
    lines.append("    model: cosmetic/empty")
    lines.append("    icon: {sprite: item/cosmetic/gui/hidden_helmet}")
    lines.append(f"    icon_contexts: [{', '.join(NOT_HEAD)}]")
    ITEMS.write_text("\n".join(lines) + "\n", encoding="utf-8")


def preview(icons, pal):
    from PIL import Image, ImageDraw
    k = 6
    cols = 10
    cell = 16 * k + 12
    rows = (len(icons) + cols - 1) // cols
    sheet = Image.new("RGBA", (cols * cell + 12, rows * (cell + 12) + 12), (36, 32, 30, 255))
    dr = ImageDraw.Draw(sheet)
    for i, ic in enumerate(icons):
        x = 12 + (i % cols) * cell
        y = 12 + (i // cols) * (cell + 12)
        dr.rectangle([x - 2, y - 2, x + 16 * k + 1, y + 16 * k + 1], fill=(52, 46, 42, 255))
        im = render(ic, pal).resize((16 * k, 16 * k), Image.NEAREST)
        sheet.alpha_composite(im, (x, y))
        dr.text((x, y + 16 * k + 2), ic.id.split("/")[-1][:16], fill=(200, 190, 170, 255))
    PREVIEW.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW / "icons.png")
    return sheet


def main():
    from rpack.palette import Palette
    pal = Palette(str(PALETTE))
    icons = gui_icons() + dye_icons(pal)
    for ic in icons:
        ic.pixels()
    write(icons)
    preview(icons, pal)
    print(f"wrote {len(icons)} icons, {len(ALIASES)} aliases")


if __name__ == "__main__":
    main()
