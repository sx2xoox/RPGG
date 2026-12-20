#!/usr/bin/env python3
"""Mob base-entity swap shells (docs/modules/mob_bodies.md §4.5, approved 2026-12-19).

    python3 tools/pack/art/mob_bodies_swap.py            # shell sprites + equipment declaration + preview
    python3 tools/pack/art/mob_bodies_swap.py --check    # build in memory only

The 15 approved swaps keep their existing 3D heads and robe/cape parts; these equipment shells cover the new
piglin_brute / zombie_villager torso, arms, hands and legs so no vanilla skin, sleeve or trouser shows.
mirror_queen_isera is the one exception: her full hidden rig already covers the body, so she swaps entity only
(an equipment layer would draw over the rig even on an invisible base).
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))

import mob_bodies_common as mb  # noqa: E402
from mob_bodies_common import Shell  # noqa: E402

RP = ROOT / "resourcepack"
EQUIP = RP / "equipment" / "mob_bodies_swap.yml"
PREV = mb.PREVIEWS / "swap"
HEADER = """Mob shells for the approved base-entity swap (docs/modules/mob_bodies.md §4.5): equipment assets
resona:mob_<id> worn on piglin_brute (melee) / zombie_villager (casters) bases. chest = torso + arms,
legs = waist + legs, feet = boots/shoes; the head stays the existing 3D model and robe/cape parts stay on top.
Sprites resourcepack/sprites/equipment/mob_<id>*.yml, written by tools/pack/art/mob_bodies_swap.py."""


def _all(s, layer, part, fn):
    for f in ("front", "back", "right", "left"):
        s.face(layer, part, f, fn)


def make(ident, note, *, front, back=None, side=None, sleeve, cuff, hand, waist, legs, boot_from=7, boot=None):
    """One full humanoid shell. Painters fn(x, y, w, h) -> palette ref | None (y = 0 top)."""
    s = Shell(ident, note)
    s.face("humanoid", "body", "front", front)
    s.face("humanoid", "body", "back", back or front)
    for f in ("right", "left"):
        s.face("humanoid", "body", f, side or back or front)
    s.face("humanoid", "body", "top", lambda x, y, w, h: sleeve(x, 0, 4, 12))
    s.face("humanoid", "body", "bottom", lambda x, y, w, h: waist(x, 11, 8, 12))

    def arm(x, y, w, h):
        if y <= 7:
            return sleeve(x, y, w, h)
        if y == 8:
            return cuff
        return hand
    _all(s, "humanoid", "arm", arm)
    s.face("humanoid", "arm", "top", lambda x, y, w, h: sleeve(x, 0, 4, 12))
    s.face("humanoid", "arm", "bottom", lambda x, y, w, h: hand)

    def boot_fn(x, y, w, h):
        if y < boot_from:
            return None
        return (boot or legs)(x, y, w, h)
    _all(s, "humanoid", "leg", boot_fn)
    s.face("humanoid", "leg", "bottom", lambda x, y, w, h: (boot or legs)(x, 11, 4, 12))

    _all(s, "humanoid_leggings", "leg", legs)
    s.face("humanoid_leggings", "leg", "bottom", lambda x, y, w, h: legs(x, 11, 4, 12))
    _all(s, "humanoid_leggings", "body",
         lambda x, y, w, h: waist(x, y, w, h) if y >= 8 else None)
    return s


def cloth(base, lit, dark, fold=None):
    def f(x, y, w, h):
        if y == 0:
            return lit
        if y == h - 1:
            return dark
        if fold and x % 3 == 1:
            return fold
        return base
    return f


def bandit_shells():
    out = []

    def field_front(x, y, w, h):
        if y <= 1:
            return "cloth.2" if y == 0 else "cloth.1"          # red scarf knot row
        if y in (9, 10):
            return "leather.0" if y == 10 else "leather.1"     # belt
        if x in (3, 4):
            return "dye_linen.1" if y % 2 else "dye_linen.2"   # shirt showing through the vest
        if (x, y) in ((1, 5), (6, 7)):
            return "parch.1"                                   # patches
        return "leather.2" if x in (1, 6) else "leather.1"
    out.append(make(
        "field_bandit", "Field bandit (piglin brute): patched brown vest over a linen shirt, red scarf,\n"
        "linen sleeves, leather gloves, mud-grey trousers, wrapped boots.",
        front=field_front,
        back=lambda x, y, w, h: "cloth.1" if y <= 1 else ("leather.0" if y in (9, 10) else "leather.1"),
        sleeve=cloth("dye_linen.1", "dye_linen.2", "dye_linen.0", "dye_linen.0"),
        cuff="leather.1", hand="leather.0",
        waist=lambda x, y, w, h: "leather.0" if y >= 10 else "ash.1",
        legs=cloth("ash.1", "ash.2", "ash.0", "ash.0"),
        boot=lambda x, y, w, h: "parch.1" if y in (7, 9) else "leather.0"))

    def duelist_front(x, y, w, h):
        if y <= 1:
            return "cloth.2" if y == 0 else "cloth.1"
        if y in (9, 10):
            return "leather.0" if y == 10 else "leather.1"
        if x in (3, 4) and y <= 6:
            return "skin_a.2"                                  # open shirt front
        return "dye_linen.2" if x % 3 else "dye_linen.1"
    out.append(make(
        "bandit_duelist", "Bandit duelist (piglin brute): open white shirt, red scarf, linen sleeves with\n"
        "leather bracers, moss trousers, wrapped boots.",
        front=duelist_front,
        back=lambda x, y, w, h: "cloth.1" if y <= 1 else ("leather.0" if y in (9, 10) else "dye_linen.1"),
        sleeve=cloth("dye_linen.2", "dye_linen.3", "dye_linen.1"),
        cuff="leather.2", hand="skin_a.2",
        waist=lambda x, y, w, h: "leather.0" if y >= 10 else "dye_moss.1",
        legs=cloth("dye_moss.1", "dye_moss.2", "dye_moss.0", "dye_moss.0"),
        boot=lambda x, y, w, h: "parch.1" if y in (7, 9) else "leather.0"))

    def captain_front(x, y, w, h):
        if y <= 1:
            return "hair_grey.2" if (x + y) % 2 else "hair_grey.1"   # wolf-pelt collar
        if y in (9, 10):
            return "gold.3" if x in (3, 4) and y == 9 else "leather.0"
        if x in (3, 4):
            return "gold.3" if y % 2 else "leather.0"          # gold buttons
        return "leather.2" if x in (1, 6) else "leather.1"
    out.append(make(
        "bandit_captain", "Bandit captain (piglin brute): leather breastplate with a row of gold buttons,\n"
        "wolf-pelt collar, leather sleeves and gloves, dark trousers, buckled boots.",
        front=captain_front,
        back=lambda x, y, w, h: "hair_grey.1" if y <= 2 else ("leather.0" if y in (9, 10) else "leather.1"),
        sleeve=cloth("leather.1", "leather.2", "leather.0"),
        cuff="gold.2", hand="leather.0",
        waist=lambda x, y, w, h: "leather.0" if y >= 10 else "ink.3",
        legs=cloth("ink.3", "ink.4", "ink.2", "ink.2"),
        boot=lambda x, y, w, h: "gold.3" if y == 7 and x in (1, 2) else "leather.0"))

    def bran_front(x, y, w, h):
        if y in (9, 10):
            return "cloth.2" if y == 9 else "cloth.1"          # red sash
        if x in (1, 6):
            return "leather.1"                                 # porter suspenders
        if y <= 1:
            return "skin_a.3"
        return "skin_a.2" if x % 3 else "skin_a.1"
    out.append(make(
        "bandit_king_bran", "Bandit king Bran (piglin brute): bare chest under leather porter suspenders,\n"
        "red sash, bare arms wrapped in hauling rope, brown trousers, heavy boots.",
        front=bran_front,
        back=lambda x, y, w, h: "cloth.1" if y in (9, 10) else ("leather.1" if x in (1, 6) else "skin_a.1"),
        sleeve=lambda x, y, w, h: "parch.2" if y in (3, 4, 6, 7) else ("skin_a.3" if y == 0 else "skin_a.2"),
        cuff="parch.1", hand="skin_a.2",
        waist=lambda x, y, w, h: "cloth.1" if y >= 9 else "leather.1",
        legs=cloth("leather.1", "leather.2", "leather.0", "leather.0"),
        boot=lambda x, y, w, h: "ink.2" if y >= 10 else "leather.0"))
    return out


def cult_shells():
    out = []

    def robe_front(stole, button, sash):
        def f(x, y, w, h):
            if y in (9, 10):
                return sash
            if x in (2, 5):
                return stole
            if x in (3, 4) and y % 2 == 0 and y <= 8:
                return button
            return "ink.3" if x in (1, 6) else "ink.2"
        return f

    def robe_back(sash):
        return lambda x, y, w, h: sash if y in (9, 10) else ("ink.1" if x in (3, 4) else "ink.2")

    sleeve = cloth("ink.2", "ink.3", "ink.1", "ink.1")
    skirt = cloth("ink.2", "ink.3", "ink.1", "ink.1")
    shoe = lambda x, y, w, h: "ink.1"  # noqa: E731

    out.append(make(
        "hush_zealot", "Hush zealot (piglin brute): matte black cult robe, gold button line, violet sash,\n"
        "black sleeves with gold cuffs, black gloves, robe skirt to the ankles.",
        front=robe_front("ink.2", "gold.3", "vio.2"), back=robe_back("vio.1"),
        sleeve=sleeve, cuff="gold.2", hand="ink.1",
        waist=lambda x, y, w, h: "vio.1" if y >= 9 else "ink.2",
        legs=skirt, boot_from=10, boot=shoe))

    def flag_back(x, y, w, h):
        if y in (9, 10):
            return "vio.1"
        if 2 <= x <= 5 and 2 <= y <= 8 and (x + y) % 3 == 0:
            return "hp.1"                                      # scourge wounds through the robe
        return "ink.2"
    out.append(make(
        "zealot_flagellant", "Zealot flagellant (piglin brute): torn black cult robe, scourge wounds showing\n"
        "on the back, violet sash, torn sleeves, black gloves, robe skirt.",
        front=robe_front("ink.2", "gold.2", "vio.2"), back=flag_back,
        sleeve=lambda x, y, w, h: "hp.1" if (x + y) % 5 == 0 else sleeve(x, y, w, h),
        cuff="ink.3", hand="ink.1",
        waist=lambda x, y, w, h: "vio.1" if y >= 9 else "ink.2",
        legs=skirt, boot_from=10, boot=shoe))

    def thief_front(x, y, w, h):
        if y in (9, 10):
            return "gold.3" if x in (1, 3, 5) and y == 10 else "leather.0"   # stolen clappers at the belt
        if 4 <= x <= 6 and 4 <= y <= 6:
            return "vio.2" if x in (4, 6) or y in (4, 6) else "vio.1"          # violet patch
        return "ash.2" if x in (1, 6) else "ash.1"
    out.append(make(
        "bell_thief", "Bell thief (piglin brute): grey thief tunic with a violet patch, stolen bell\n"
        "clappers at the belt, grey sleeves, dark gloves, grey trousers, soft boots.",
        front=thief_front,
        back=lambda x, y, w, h: "leather.0" if y in (9, 10) else "ash.1",
        sleeve=cloth("ash.1", "ash.2", "ash.0", "ash.0"),
        cuff="ash.3", hand="ink.2",
        waist=lambda x, y, w, h: "leather.0" if y >= 10 else "ash.1",
        legs=cloth("ash.1", "ash.2", "ash.0", "ash.0"),
        boot=lambda x, y, w, h: "ink.2"))
    return out


def caster_shells():
    out = []
    shoe = lambda x, y, w, h: "ink.1"  # noqa: E731

    def witch_front(x, y, w, h):
        if y <= 2:
            return "dye_moss.2" if y == 0 else "dye_moss.1"    # moss shawl
        if y in (8, 9):
            return "parch.2" if (x + y) % 2 else "parch.1"     # rope belt
        if 2 <= x <= 5:
            return "dye_linen.0" if x in (2, 5) else "dye_linen.1"   # dirty apron
        return "ink.3" if x % 3 else "ink.2"
    out.append(make(
        "mire_witch", "Mire witch (zombie villager): moss shawl over a mud-dark dress, dirty linen apron,\n"
        "rope belt, moss sleeves, bare hands, dress skirt to the ankles.",
        front=witch_front,
        back=lambda x, y, w, h: "dye_moss.1" if y <= 2 else ("parch.1" if y in (8, 9) else "ink.2"),
        sleeve=cloth("dye_moss.1", "dye_moss.2", "dye_moss.0", "dye_moss.0"),
        cuff="dye_linen.1", hand="skin_a.1",
        waist=lambda x, y, w, h: "parch.1" if y >= 9 else "ink.2",
        legs=lambda x, y, w, h: ("dye_linen.1" if 1 <= x <= 2 else "ink.2") if y < 9
        else ("leather.1" if (x + y) % 3 else "dye_moss.1"),
        boot_from=10, boot=lambda x, y, w, h: "leather.0"))

    def hessa_front(x, y, w, h):
        if y <= 2:
            return "ink.4" if y == 0 else "ink.3"              # black wool shawl
        if y in (8, 9):
            return "leather.1" if y == 8 else "leather.0"
        if 2 <= x <= 5:
            if (x, y) in ((4, 6), (4, 7), (3, 7)):
                return "hp.1"                                  # old stain on the apron
            return "dye_linen.1" if x in (2, 5) else "dye_linen.2"
        return "ink.3" if x % 3 else "ink.2"
    out.append(make(
        "hessa", "Bog matron Hessa (zombie villager): black wool shawl, ash-white apron with an\n"
        "old stain, black sleeves, bare hands, dress skirt to the ankles.",
        front=hessa_front,
        back=lambda x, y, w, h: "ink.3" if y <= 2 else ("leather.0" if y in (8, 9) else "ink.2"),
        sleeve=cloth("ink.2", "ink.3", "ink.1", "ink.1"),
        cuff="dye_linen.1", hand="skin_a.1",
        waist=lambda x, y, w, h: "leather.0" if y >= 9 else "ink.2",
        legs=lambda x, y, w, h: ("dye_linen.2" if 1 <= x <= 2 else "ink.2") if y < 9 else "dye_linen.1",
        boot_from=10, boot=lambda x, y, w, h: "leather.0"))

    def priest_front(accent):
        def f(x, y, w, h):
            if x in (1, 6):
                return "dye_slate.2" if y == 0 else "dye_slate.1"   # slate stole
            dx, dy = abs(x - 3.5), abs(y - 4)
            r = max(dx, dy)
            if r <= 0.5:
                return "ink.0"                                 # the hole
            if r == 1.5:
                return accent
            if r == 3.5 and y <= 8:
                return "steel.2"
            return "ink.3" if x in (2, 5) else "ink.2"
        return f
    for ident, note, accent, cuff in (
            ("abyss_priest", "Abyss priest (zombie villager): black robe, silver ringed-hole embroidery,\n"
             "slate stole and cuffs, black gloves, robe skirt.", "steel.3", "dye_slate.2"),
            ("abyss_hierarch", "Abyss hierarch (zombie villager): black robe, silver ringed hole with a gold\n"
             "heart, slate stole, silver-edged cape back, robe skirt.", "gold.3", "steel.2")):
        out.append(make(
            ident, note, front=priest_front(accent),
            back=lambda x, y, w, h: "steel.2" if x in (0, w - 1) else "ink.1",
            sleeve=cloth("ink.2", "ink.3", "ink.1", "ink.1"),
            cuff=cuff, hand="ink.1",
            waist=lambda x, y, w, h: "dye_slate.1" if y >= 10 else "ink.2",
            legs=cloth("ink.2", "ink.3", "ink.1", "ink.1"), boot_from=10, boot=shoe))

    def cantor_front(grand):
        def f(x, y, w, h):
            if x in (1, 6):
                return "vio.3" if y == 0 else "vio.2"          # violet stole
            if x in (3, 4) and y % 2 == 0:
                return "gold.3"                                # gold bell buttons
            if grand and y in (9, 10):
                return "gold.2" if y == 9 else "vio.1"
            return "ink.3" if x in (2, 5) else "ink.2"
        return f
    for ident, note, grand in (
            ("hush_cantor", "Hush cantor (zombie villager): black choir robe, violet stole, gold bell\n"
             "buttons, black sleeves with gold cuffs, robe skirt.", False),
            ("grand_cantor", "Grand cantor (zombie villager): black choir robe, violet stole, gold bell\n"
             "buttons and sash, gold cuffs, robe skirt.", True)):
        out.append(make(
            ident, note, front=cantor_front(grand),
            back=lambda x, y, w, h: "vio.1" if x in (3, 4) else "ink.2",
            sleeve=cloth("ink.2", "ink.3", "ink.1", "ink.1"),
            cuff="gold.3" if grand else "gold.2", hand="ink.1",
            waist=lambda x, y, w, h: "vio.1" if y >= 10 else "ink.2",
            legs=cloth("ink.2", "ink.3", "ink.1", "ink.1"), boot_from=10, boot=shoe))

    def serban_front(x, y, w, h):
        if x in (3, 4):
            return "gold.3" if y % 3 else "gold.2"             # gold orphrey band
        if y <= 2:
            return "vio.3" if y == 0 else "vio.2"
        if (x, y) in ((1, 5), (6, 5), (1, 6), (6, 6)):
            return "ash.3"                                     # half-erased bell emblem
        return "vio.2" if x in (1, 6) else "vio.1"
    out.append(make(
        "serban", "Archbishop Serban (zombie villager): violet vestment with a gold orphrey band\n"
        "and a half-erased bell emblem, violet sleeves with gold cuffs, vestment skirt.",
        front=serban_front,
        back=lambda x, y, w, h: "gold.2" if x in (3, 4) else "vio.1",
        sleeve=cloth("vio.1", "vio.2", "vio.0", "vio.0"),
        cuff="gold.3", hand="skin_a.2",
        waist=lambda x, y, w, h: "gold.2" if y >= 10 else "vio.1",
        legs=cloth("vio.1", "vio.2", "vio.0", "vio.0"), boot_from=10, boot=shoe))
    return out


def all_shells():
    return bandit_shells() + cult_shells() + caster_shells()


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    a = ap.parse_args(argv)
    shells = all_shells()
    for s in shells:
        for layer in s.grid:
            s.sprite_yaml(layer)
    if a.check:
        print(f"OK (check): {len(shells)} swap shells")
        return 0
    mb.write_shells(shells, EQUIP, HEADER)
    PREV.mkdir(parents=True, exist_ok=True)
    mb.humanoid_sheet(shells, mb.palette(), {}, PREV / "shells.png")
    print(f"wrote {len(shells)} swap shells -> {EQUIP.relative_to(ROOT)}, preview {PREV.relative_to(ROOT)}/shells.png")
    return 0


if __name__ == "__main__":
    sys.exit(main())
