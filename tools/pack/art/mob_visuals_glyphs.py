"""Nameplate badges (batch mob-visuals, docs/modules/mob.md 9.1). Font resona:icons, ascent 7 (like a capital
letter in front of "Lv.12"), full ink.1 outline (added automatically), light from the top-left.

    icon.mob.rank_elite        8x8  small gold heater shield + one orange (legendary) gem
    icon.mob.rank_champion     8x8  the elite shield crossed corner to corner by two blades, two orange pommel gems
    icon.mob.rank_boss         9x8  three-pointed crown, violet band + violet gem (vio + gold)
    icon.mob.rank_world_boss   9x8  cracked gold bell (Fallen Belfry motif) with a red rim (gold + hp)
    icon.mob.enraged           8x8  red horned skull with bright orange eyes
"""
from __future__ import annotations

GOLD = {"5": "gold.5", "4": "gold.4", "3": "gold.3", "2": "gold.2", "1": "gold.1"}


def drawings(Drawing):
    d = []
    # Rows include the ink outline (o) so every badge edge is placed by hand.
    d.append(Drawing("icon.mob.rank_elite", [
        ".oooooo.",
        "o554443o",
        "o4kLlk2o",
        "o4klmk2o",
        "o3kkkk2o",
        ".o3kk2o.",
        "..o21o..",
        "...oo...",
    ], {**GOLD, "k": "ink.3", "L": "legendary.3", "l": "legendary.2", "m": "legendary.1"},
        "Elite badge: small gold heater shield, dark field, one orange gem.", size=(8, 8), kind="icon", line=False))
    d.append(Drawing("icon.mob.rank_champion", [
        ".oooooo.",
        "oA5444co",
        "o4AkkB2o",
        "o4kABk2o",
        "o3kBAk2o",
        ".oLkkLo.",
        "..o21o..",
        "...oo...",
    ], {**GOLD, "k": "ink.3", "A": "steel.3", "B": "steel.2", "c": "steel.1", "L": "legendary.2"},
        "Champion badge: the elite shield crossed corner to corner by two blades (tips on the rim, orange gem\n"
        "pommels at the foot) - a full X, not a 2 px cross that read as a mask.",
        size=(8, 8), kind="icon", line=False))
    d.append(Drawing("icon.mob.rank_boss", [
        ".o..o..o.",
        "o5oo5oo4o",
        "o4544443o",
        "o454v432o",
        "o443V322o",
        "oxxxxXXXo",
        "o3322211o",
        ".ooooooo.",
    ], {**GOLD, "v": "vio.4", "V": "vio.2", "x": "vio.3", "X": "vio.2"},
        "Boss badge: three-pointed gold crown, violet band, violet gem.", size=(9, 8), kind="icon", line=False))
    d.append(Drawing("icon.mob.rank_world_boss", [
        "...rrr...",
        "..r554r..",
        ".r54433r.",
        ".r54k32r.",
        ".r443k2r.",
        "r44432k2r",
        "r1111111r",
        ".rrrrrrr.",
    ], {**GOLD, "r": "hp.0", "k": "gold.0"},
        "World boss badge: cracked gold bell (Fallen Belfry) inside a dark-red border.", size=(9, 8), kind="icon",
        line=False))
    d.append(Drawing("icon.mob.enraged", [
        ".o....o.",
        "oho..oho",
        "ohHHHHdo",
        "oHHHHHdo",
        "oHeHHedo",
        "oHHkkHdo",
        ".oHdHdo.",
        "..oooo..",
    ], {"h": "hp.3", "H": "hp.2", "d": "hp.1", "e": "legendary.2", "k": "hp.0"},
        "Enraged mark: red horned skull, bright orange eyes.", size=(8, 8), kind="icon", line=False))
    lines = [
        "# Batch mob-visuals: nameplate rank badges and the enraged mark (docs/modules/mob.md 9.1).",
        "# Sprites: resourcepack/sprites/icon/mob/ (authored with tools/pack/art/mob_visuals.py). Font resona:icons,",
        "# ascent 7 = sits on the text baseline like a capital letter before \"Lv.<n>\" on the mob nameplate.",
        "font: icons",
        "glyphs:",
    ]
    for dr in d:
        lines.append(f"  {dr.id}: {{sprite: {dr.sprite}, ascent: 7}}")
    return d, "\n".join(lines) + "\n"
