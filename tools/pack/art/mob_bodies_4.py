#!/usr/bin/env python3
"""Mob bodies batch 4: the Fallen Belfry (band B) + the world boss (docs/modules/mob_bodies.md §5.7, §6 배치 4).

    python3 tools/pack/art/mob_bodies_4.py            # models, atlases, shells, hand sprites, item + equipment yml, previews
    python3 tools/pack/art/mob_bodies_4.py --check    # build in memory only
    python3 tools/pack/art/mob_bodies_4.py --preview  # review sheets only
    python3 tools/pack/build.py --strict              # then rebuild the plugin jar (bundled pack) and --deploy-plugin

Writes (file ownership §6.2, batch 4 only)
    resourcepack/models/mob_body/<name>[_<frame>].json, resourcepack/textures/item/mob_body/<name>.png
        3D heads (mob_bodies_4_cult.py, worn as content `head: {material: paper, model: mob_body/<name>}`),
        robe / cloak parts (P, `body: {hide_base: false, parts}`) and rigs (R, mob_bodies_4_rigs.py)
    resourcepack/sprites/equipment/mob_hush_executioner*.yml, mob_hush_vanguard*.yml (piglin-brute shells)
    resourcepack/sprites/item/mob_body/<hand>.yml (hand models, item ids mob/<hand>)
    resourcepack/items/mob_bodies_4.yml, resourcepack/equipment/mob_bodies_4.yml
    resourcepack/build/previews/mob_bodies/4/*.png

The illager-bodied cultists (vindicator, illusioner, evoker, pillager) keep their vanilla entity: the base-entity swap
of §4.5 needs a main-session decision that has not been made, so they take the documented alternative H+P - a 3D head
that hides the whole illager head and nose, and a robe part over the body and crossed arms.
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))

import mob_bodies_common as mb  # noqa: E402

RP = ROOT / "resourcepack"
ITEMS = RP / "items" / "mob_bodies_4.yml"
EQUIP = RP / "equipment" / "mob_bodies_4.yml"
HAND_SPRITES = RP / "sprites" / "item" / "mob_body"
PREV = mb.PREVIEWS / "4"

ITEMS_HEADER = """Mob bodies batch 4 (docs/modules/mob_bodies.md §5.7, the Fallen Belfry + Herald of Silence). Written by
tools/pack/art/mob_bodies_4.py: edit there. Every face carries tintindex 0 + the custom_model_data tint (rig hurt
flash). 3D heads are worn in the mob head slot (equipment.head.model); robe parts and rigs are body.parts models;
hand models mob/<name> use the vanilla handheld pose like items/mob.yml."""

EQUIP_HEADER = """Mob shells batch 4 (docs/modules/mob_bodies.md §2.2, §5.7): equipment assets resona:mob_<id> worn by the
piglin-brute cultists (equipment.<slot>.asset). chest = body + arms, feet = boots, legs = waist + legs, wings = cloak;
the head is a 3D model. Sprites resourcepack/sprites/equipment/mob_<id>*.yml, written by tools/pack/art/mob_bodies_4.py
(drawn in mob_bodies_4_cult.py)."""


def collect():
    import mob_bodies_4_cult as cult
    import mob_bodies_4_rigs as rigs
    return cult.all_heads(), cult.all_parts(), rigs.all_rigs(), cult.all_shells(), cult.hands()


def write(heads, parts, rigs, shells, hands):
    mb.write_bodies(heads + parts + rigs, ITEMS, ITEMS_HEADER)
    HAND_SPRITES.mkdir(parents=True, exist_ok=True)
    lines = []
    for h in hands:
        (HAND_SPRITES / f"{h.name}.yml").write_text(
            h.yaml().replace("mob_bodies_2_hands.py", "mob_bodies_4_cult.py"), encoding="utf-8")
        lines.append(f"  mob/{h.name}: {{type: handheld, texture: {{sprite: item/mob_body/{h.name}}}}}")
    with ITEMS.open("a", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")
    mb.write_shells(shells, EQUIP, EQUIP_HEADER)


def previews(heads, parts, rigs, shells, hands):
    pal = mb.palette()
    PREV.mkdir(parents=True, exist_ok=True)
    mb.body_sheet(heads[:4], PREV / "heads_1.png", scale=9)
    mb.body_sheet(heads[4:], PREV / "heads_2.png", scale=9)
    mb.body_sheet(parts[:5], PREV / "robes_1.png")
    mb.body_sheet(parts[5:], PREV / "robes_2.png")
    for i in range(0, len(rigs), 3):
        mb.body_sheet(rigs[i:i + 3], PREV / f"rigs_{i // 3 + 1}.png")
    by = {h.id: h for h in heads}
    mb.humanoid_sheet(shells, pal, {"hush_executioner": by["executioner_hood"], "hush_vanguard": by["vanguard_helm"]},
                      PREV / "shells.png", base="piglin/piglin_brute.png")
    import mob_bodies_2_hands as h2
    h2.sheet(pal, hands).save(PREV / "hands.png")
    print(f"previews -> {PREV.relative_to(ROOT)}")


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--preview", action="store_true")
    a = ap.parse_args(argv)
    heads, parts, rigs, shells, hands = collect()
    for s in shells:
        for layer in s.grid:
            s.sprite_yaml(layer)
    for h in hands:
        h.pixels()
    n = f"{len(heads)} heads, {len(parts)} robe parts, {len(rigs)} rigs, {len(shells)} shells, {len(hands)} hand models"
    if a.check:
        print("OK (check): " + n)
        return 0
    if not a.preview:
        write(heads, parts, rigs, shells, hands)
        print("wrote " + n)
    previews(heads, parts, rigs, shells, hands)
    return 0


if __name__ == "__main__":
    sys.exit(main())
