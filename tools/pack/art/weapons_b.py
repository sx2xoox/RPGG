#!/usr/bin/env python3
"""Weapons batch B - flat 16x16 item sprites (staff, tome, bellhammer, bellstaff x 8 bands,
resonant quiver, and the inventory icons of the 3D legendary / set weapons).

Source of truth: resourcepack/sprites/item/weapon_b/*.yml (palette-indexed). This script holds
the hand-placed drawings (shaft rows + pasted heads) and rewrites those files with the standard
ink.1 outline. Re-run only when redesigning:

    python3 tools/pack/art/weapons_b.py            # write sprites + preview sheets
    python3 tools/pack/art/weapons_b.py --preview  # preview sheets only

Preview: resourcepack/build/previews/weapons_b/<family>.png (x8 on dark/mid + x1/x2 tiles).
Light from the top-left everywhere; 2 px rods are lit on their upper-left pixel.
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from wb_common import PREVIEW, check, load_palette, outline, sheet, to_image, write_sprite  # noqa: E402

SPRITE_DIR = "item/weapon_b"


# ---------------------------------------------------------------------------- canvas helpers
def canvas(n=16):
    return [["."] * n for _ in range(n)]


def rod(g, rows, x_of, spec):
    """Paints a 45-degree rod: for each row r in rows, spec(r) gives the pixel keys placed from
    x_of(r) to the right (e.g. 'bc' = lit pixel then shaded pixel)."""
    for r in rows:
        s = spec(r)
        x = x_of(r)
        for i, ch in enumerate(s):
            if ch != " ":
                g[r][x + i] = ch


def paste(g, x0, y0, block):
    """block rows; ' ' leaves the canvas untouched, '.' clears."""
    for dy, row in enumerate(block):
        for dx, ch in enumerate(row):
            if ch != " ":
                g[y0 + dy][x0 + dx] = ch


def rows_of(g):
    return ["".join(r) for r in g]


def diag(r):          # standard rod position: bottom-left (1,13) -> top-right
    return 14 - r


# ---------------------------------------------------------------------------- STAFF (handheld_rod)
def staff_fields():
    # apprentice's staff: an ash branch that forks into two prongs (one up, one out) cupping a small
    # ember in the crotch; a leaf pair still sprouts from the living wood; twine grip, iron ferrule
    g = canvas()
    rod(g, range(7, 13), diag, lambda r: "tu" if r in (9, 10, 11) else "bc")
    rod(g, [13], diag, lambda r: "sS")
    paste(g, 5, 0, [
        "           ",
        "    a      ",
        " Ll ab  y  ",
        "  lmab fYr ",
        "    ab rfr ",
        "    abbbbbc",
        "   abbbcccc",
    ])
    g[10][4] = "u"  # twine binding: dark turn in the middle of the grip
    return rows_of(g)


def staff_rustwood():
    # dark iron rod with rust saw-teeth on its lit edge, crowned by a corroded cog with a spark hub
    g = canvas()
    rod(g, range(7, 14), diag, lambda r: "ij")
    for r in (8, 10, 12):          # saw teeth on the lit edge
        g[r][diag(r) - 1] = "b"
    paste(g, 6, 0, [
        "           ",
        "    a b    ",
        "   abbbc   ",
        "  abbcbbc  ",
        "   bcYcc   ",
        "  bbbcbcc  ",
        "   bccdc   ",
        "    c d    ",
    ])
    return rows_of(g)


def staff_dunes():
    g = canvas()
    rod(g, range(7, 14), diag, lambda r: "tu" if r in (10, 11) else "bc")
    paste(g, 8, 1, [
        "     W ",
        "    Wwk",
        "   Wwkm",
        "  Wwkmn",
        " gwkmn ",
        "ghgd   ",
    ])
    return rows_of(g)


def staff_tundra():
    g = canvas()
    rod(g, range(7, 14), diag, lambda r: "wc" if r in (8, 11) else "bc")
    paste(g, 6, 0, [
        "     W   ",
        " W   Wf  ",
        " Wf  WfF ",
        "  WF WfFW",
        "  WfFWfWF",
        "   rRRRR ",
        "   bR    ",
    ])
    return rows_of(g)


def staff_mire():
    g = canvas()
    rod(g, range(7, 14), diag, lambda r: "be" if r in (9, 12) else "bc")
    paste(g, 7, 0, [
        "    A    ",
        "    Aa   ",
        "   Aar   ",
        "   arfr  ",
        "  rfyYr  ",
        " hjjjjji ",
        "  bjjii  ",
    ])
    return rows_of(g)


def staff_deep():
    # abyss priest's staff: a jagged shard of the Hollow (glowing void seam) wedged in the rod's split
    # top, held by two void tentacles that curl out from the binding - shard + tentacles, no eye
    # (the eye belongs to the legendary Eye of Hollow)
    g = canvas()
    rod(g, range(7, 14), diag, lambda r: "ae" if r in (10,) else "de")
    paste(g, 5, 0, [
        "           ",
        "         W ",
        "        lWc",
        "  t    llbc",
        " t    lVbc ",
        " t   lVbcT ",
        "  tt aVc  T",
        "    tKkTTT ",
    ])
    return rows_of(g)


def staff_belfry():
    g = canvas()
    rod(g, range(7, 14), diag, lambda r: "gh" if r in (9, 12) else "bc")
    paste(g, 7, 0, [
        "     G   ",
        "    GgH  ",
        "   GvVhH ",
        "  GgVvVhH",
        "   gvVhH ",
        "  bbgHh  ",
        "   bcH   ",
    ])
    return rows_of(g)


def staff_resonant():
    g = canvas()
    rod(g, range(7, 14), diag, lambda r: "kc" if r in (10,) else "bc")
    paste(g, 7, 0, [
        "    W    ",
        " G WCk h ",
        " G WCk h ",
        " g  k  h ",
        "  g   h  ",
        "   gbh   ",
        "   bc    ",
    ])
    return rows_of(g)


STAFF = {
    "staff_fields": ("Apprentice's staff - forked ash-wood branch cupping a small ember, twine grip, iron ferrule.",
                     {"a": "wood.3", "b": "wood.2", "c": "wood.1", "t": "parch.3", "u": "parch.1",
                      "f": "fire.1", "r": "fire.0", "y": "fire.2", "Y": "gold.5", "s": "steel.2", "S": "steel.1",
                      "l": "xp.2", "L": "xp.1", "m": "wood.2"},
                     staff_fields),
    "staff_rustwood": ("Sawtooth-branch staff - corroded iron branch with saw teeth, rusted cog head, spark at the hub.",
                       {"a": "rust.3", "b": "rust.2", "c": "rust.1", "d": "rust.0", "Y": "gold.5", "i": "steel.2",
                        "j": "steel.1"},
                       staff_rustwood),
    "staff_dunes": ("Prism staff - brass rod with sand-cloth grip, gold claw holding a long glass prism that splits light.",
                    {"b": "bronze.2", "c": "bronze.1", "t": "parch.3", "u": "parch.2", "g": "gold.4", "h": "gold.2",
                     "d": "gold.3", "W": "frost.2", "w": "frost.1", "k": "cyan.3", "m": "lightning.1", "n": "fire.1"},
                    staff_dunes),
    "staff_tundra": ("Silent crystal staff - pale frost-steel rod with rime, three-shard ice crystal crown.",
                     {"b": "steel.2", "c": "steel.1", "w": "frost.2", "W": "frost.2", "f": "frost.1", "r": "steel.3",
                      "R": "steel.2", "F": "frost.0"},
                     staff_tundra),
    "staff_mire": ("Ashflame staff - charred rod with glowing cracks, soot-iron brazier, grey ash flame with an orange heart.",
                   {"b": "ash.2", "c": "ash.1", "e": "fire.0", "A": "ash.4", "f": "fire.1", "y": "fire.2", "Y": "gold.5",
                    "h": "ash.3", "i": "ash.1", "a": "ash.3", "r": "fire.0",
                    "j": "ash.2"},
                   staff_mire),
    "staff_deep": ("Abyss priest's staff - void-steel rod split around a jagged shard of the Hollow (glowing seam), gripped by two curling void tentacles.",
                   {"a": "vio.3", "b": "vio.2", "c": "vio.1", "d": "vio.1", "e": "vio.0", "l": "vio.4",
                    "W": "void.2", "V": "void.1", "t": "vio.3", "T": "vio.2", "k": "steel.1", "K": "steel.2"},
                   staff_deep),
    "staff_belfry": ("Order of Hush staff - black iron rod with gold bands, gold diamond sceptre around a violet hush gem.",
                     {"b": "ink.5", "c": "ink.3", "g": "gold.3", "h": "gold.1", "G": "gold.4", "H": "gold.2",
                      "v": "vio.3", "V": "vio.4"},
                     staff_belfry),
    "staff_resonant": ("Resonance staff - gold rod with a cyan inlay, gold ripple ring around a floating resonance crystal.",
                       {"b": "gold.3", "c": "gold.1", "k": "cyan.3", "G": "gold.4", "g": "gold.3", "h": "gold.2",
                        "W": "cyan.5", "C": "cyan.4"},
                       staff_resonant),
}


# ---------------------------------------------------------------------------- BELLSTAFF (handheld_rod)
# Shared layout: rod from the bottom-left up to (8,6); the top bends into a hanger above the bell.
# Bell keys: 1 lit, 2 base, 3 shadow, 4 lip (darkest), k clapper.
BELL5 = [          # 5 wide, rows 5..9 at x 10..14
    " 123 ",
    " 123 ",
    "11223",
    "44444",
    "  k  ",
]


def bellstaff_fields():
    g = canvas()
    rod(g, range(6, 14), diag, lambda r: "tu" if r in (10, 11) else "bc")
    paste(g, 9, 2, [
        "  a   ",
        "abbbc ",
        "b  h c",
        "b     ",
    ])
    paste(g, 10, 5, BELL5)
    return rows_of(g)


def bellstaff_rustwood():
    # dark iron branch with rust saw-teeth, a bronze cog at the bend (spark at the hub), iron
    # hanger, squat rust bell with an iron rim - iron vs rust so the bell separates from the staff
    g = canvas()
    rod(g, range(6, 14), diag, lambda r: "bc")
    for r in (8, 11):
        g[r][diag(r) - 1] = "a"
    paste(g, 7, 1, [
        " gG     ",
        "gYGbbbc ",
        " GG  h  ",
        "  b     ",
    ])
    paste(g, 10, 5, [
        " 123 ",
        "12223",
        "12233",
        "44444",
        "  k  ",
    ])
    return rows_of(g)


def bellstaff_dunes():
    g = canvas()
    rod(g, range(6, 14), diag, lambda r: "tu" if r in (10, 11) else "bc")
    paste(g, 9, 2, [
        "  a   ",
        "abbbct",
        "b  h u",
        "b    t",
    ])
    paste(g, 10, 5, [
        " 523 ",
        " 123 ",
        "11223",
        "44444",
        "  k  ",
    ])
    return rows_of(g)


def bellstaff_tundra():
    g = canvas()
    rod(g, range(6, 14), diag, lambda r: "wc" if r in (8, 11) else "bc")
    paste(g, 9, 2, [
        "  w    ",
        "abbbbc ",
        "b  h i ",
        "b 121  ",
        " 11223 ",
        " 14443 ",
        " 12233 ",
        "  233  ",
    ])
    return rows_of(g)


def bellstaff_mire():
    g = canvas()
    rod(g, range(6, 14), diag, lambda r: "be" if r in (9, 12) else "bc")
    paste(g, 9, 2, [
        "      ",
        "abbbc ",
        "b  h  ",
        "b     ",
    ])
    paste(g, 10, 5, [
        " 1e3 ",
        " 12e ",
        "12233",
        "44444",
        "  k  ",
    ])
    return rows_of(g)


def bellstaff_deep():
    g = canvas()
    rod(g, range(6, 14), diag, lambda r: "de" if r != 10 else "ae")
    paste(g, 9, 1, [
        "  bbc  ",
        " b   c ",
        "b    c ",
        "b   h  ",
    ])
    paste(g, 10, 5, [
        " 123 ",
        "11223",
        "44444",
        " gGg ",
        "  g  ",
    ])
    return rows_of(g)


def bellstaff_belfry():
    g = canvas()
    rod(g, range(6, 14), diag, lambda r: "gh" if r in (9, 12) else "bc")
    paste(g, 9, 0, [
        "   G   ",
        "  GgH  ",
        " Gg hH ",
        "G  H  H",
        "b      ",
    ])
    paste(g, 10, 5, BELL5)
    return rows_of(g)


def bellstaff_resonant():
    g = canvas()
    rod(g, range(6, 14), diag, lambda r: "kc" if r == 10 else "bc")
    paste(g, 9, 0, [
        "   W   ",
        "  GCh  ",
        " G   h ",
        "G  y  h",
        "b     h",
    ])
    paste(g, 10, 5, [
        " 523 ",
        " 123 ",
        "11223",
        "44444",
        "  k  ",
    ])
    return rows_of(g)


BELLSTAFF = {
    "bellstaff_fields": ("Novice cantor's bellstaff - ash-wood staff bent into a hanger, twine grip, small bronze bell.",
                         {"a": "wood.3", "b": "wood.2", "c": "wood.1", "t": "parch.3", "u": "parch.1", "h": "steel.2",
                          "1": "bronze.3", "2": "bronze.2", "3": "bronze.1", "4": "bronze.0", "k": "steel.1"},
                         bellstaff_fields),
    "bellstaff_rustwood": ("Rust-iron bellstaff - toothed iron branch, cog joint with a spark, squat corroded bell.",
                           {"a": "rust.2", "b": "steel.2", "c": "steel.1", "Y": "gold.5", "h": "steel.1", "g": "bronze.3",
                            "G": "bronze.2", "1": "rust.3", "2": "rust.2", "3": "rust.1", "4": "steel.1", "k": "ash.1"},
                           bellstaff_rustwood),
    "bellstaff_dunes": ("Sandglass bellstaff - brass rod and hanger with a sand-cloth tassel, sky-glazed glass bell on a brass lip.",
                        {"a": "gold.4", "b": "bronze.2", "c": "bronze.1", "t": "parch.3", "u": "parch.1", "h": "gold.3",
                         "5": "parch.5", "1": "frost.2", "2": "frost.1", "3": "frost.0", "4": "gold.3", "k": "gold.2"},
                        bellstaff_dunes),
    "bellstaff_tundra": ("Frostdrop bellstaff - frost-steel rod with rime, crossbar with an icicle, a round ice jingle-bell (bangul) with a dark slit.",
                         {"a": "steel.3", "b": "steel.2", "c": "steel.1", "w": "frost.2", "h": "steel.1", "i": "frost.1",
                          "1": "frost.2", "2": "frost.1", "3": "frost.0", "4": "cyan.1"},
                         bellstaff_tundra),
    "bellstaff_mire": ("Ashen hymn bellstaff - charred staff with ember cracks, soot-black bell with a glowing crack that kept its gold lip.",
                       {"a": "ash.4", "b": "ash.3", "c": "ash.2", "e": "fire.1", "h": "ash.2",
                        "1": "ash.4", "2": "ash.3", "3": "ash.2", "4": "gold.3", "k": "ash.1"},
                       bellstaff_mire),
    "bellstaff_deep": ("Deep-lantern bellstaff - void-steel crook, dark bell whose mouth spills a guiding cyan light.",
                       {"a": "vio.2", "b": "vio.1", "c": "vio.0", "d": "vio.1", "e": "vio.0", "h": "vio.2",
                        "1": "vio.4", "2": "vio.3", "3": "vio.2", "4": "vio.1", "g": "cyan.3", "G": "cyan.5"},
                       bellstaff_deep),
    "bellstaff_belfry": ("High priest's bellstaff - black iron rod with gold bands, gold belfry roof sheltering a gold bell.",
                         {"b": "ink.5", "c": "ink.3", "g": "gold.3", "h": "gold.1", "G": "gold.4", "H": "gold.2",
                          "1": "gold.5", "2": "gold.4", "3": "gold.2", "4": "gold.1", "k": "gold.1"},
                         bellstaff_belfry),
    "bellstaff_resonant": ("Resonance bellstaff - gold rod with a cyan inlay, gold crescent hanger crowned by a crystal, cyan crystal bell.",
                           {"b": "gold.3", "c": "gold.1", "k": "cyan.2", "G": "gold.4", "h": "gold.2", "y": "gold.2",
                            "5": "cyan.5", "1": "cyan.4", "2": "cyan.3", "3": "cyan.2", "4": "gold.2",
                            "W": "cyan.5", "C": "cyan.3"},
                           bellstaff_resonant),
}


# ---------------------------------------------------------------------------- BELLHAMMER (handheld)
# The head is a bell set on the haft like a mace head (upright in the icon, so the bell profile reads
# at 1x; in hand it sits at 45 degrees). Keys: k crown, 1 lit, 2 base, 3 shadow, 4 lip shadow,
# 5 lip highlight, m mouth, x clapper, h/H haft lit/shade, s pommel.
BELLHEAD = [
    "          kk    ",
    "         1223   ",
    "        112223  ",
    "        122223  ",
    "        122233  ",
    "        122233  ",
    "       11222334 ",
    "      h55554444 ",
    "           x    ",
]


def hammer_base(spec=lambda r: "hH"):
    g = canvas()
    paste(g, 0, 1, BELLHEAD)
    rod(g, range(9, 14), lambda r: 14 - r, spec)
    g[14][1] = "s"
    return g


def bellhammer_fields():
    # plain bronze bell lashed with twine: twine knot on the crown, riveted iron band round the
    # shoulder (honest materials, visible fixings), twine wraps on the ash haft
    g = canvas()
    paste(g, 0, 1, [
        "          tu    ",
        "         1223   ",
        "        112223  ",
        "        AaAaAc  ",
        "        122233  ",
        "        122233  ",
        "       11222334 ",
        "      h55554444 ",
        "           x    ",
    ])
    rod(g, range(9, 14), lambda r: 14 - r, lambda r: "tu" if r in (10, 12) else "hH")
    g[14][1] = "s"
    return rows_of(g)


def bellhammer_rustwood():
    # band sprite kept as the particle texture of the hero model (hero/bellhammer_rustwood)
    g = hammer_base()
    for y, x in ((5, 12), (6, 12), (7, 13), (3, 9)):
        g[y][x] = "r"
    return rows_of(g)


def bellhammer_dunes():
    # sand-glass bell: brass cap and lip framing a glass hourglass body - sand still in the upper
    # bulb, a trickle through the brass waist ring, amber sand heaped in the flared mouth
    g = canvas()
    paste(g, 0, 1, [
        "        gGGGh   ",
        "        wppqq   ",
        "        pyyYq   ",
        "         pyq    ",
        "         GyH    ",
        "        wpypq   ",
        "       wpyYYZq  ",
        "      h55GGGHH  ",
        "           x    ",
    ])
    rod(g, range(9, 14), lambda r: 14 - r, lambda r: "tu" if r in (11, 12) else "hH")
    g[14][1] = "s"
    return rows_of(g)


def bellhammer_tundra():
    # ice bell with snow settled on the crown and shoulder; two icicles hang from the frost-steel rim
    g = canvas()
    paste(g, 0, 1, [
        "          wW    ",
        "         wwwW   ",
        "        w1W223  ",
        "        122223  ",
        "        122233  ",
        "        122233  ",
        "       11222334 ",
        "      h55554444 ",
        "         i x  i ",
        "         j    j ",
    ])
    rod(g, range(9, 14), lambda r: 14 - r, lambda r: "hH")
    g[14][1] = "s"
    return rows_of(g)


def bellhammer_mire():
    # soot bell split crown-to-lip by a glowing ember crack, its gold rim chipped away on the right
    g = canvas()
    paste(g, 0, 1, [
        "          kk    ",
        "         1e23   ",
        "        11E223  ",
        "        122e23  ",
        "        122E33  ",
        "        1222e3  ",
        "       11222E3  ",
        "      h5555 44  ",
        "           x    ",
    ])
    rod(g, range(9, 14), lambda r: 14 - r, lambda r: "he" if r == 11 else "hH")
    g[14][1] = "s"
    return rows_of(g)


def bellhammer_deep():
    # violet bell with two void-steel barbs hooking up off its shoulders (deep = hooks and barbs);
    # void light pools out of the mouth (unoutlined)
    g = canvas()
    paste(g, 0, 1, [
        "          kk    ",
        "       k 1223 k ",
        "       kk12223k ",
        "        122223  ",
        "        122233  ",
        "        122233  ",
        "       11222334 ",
        "      h55554444 ",
        "        vVVVv   ",
        "         vvv    ",
    ])
    rod(g, range(9, 14), lambda r: 14 - r, lambda r: "hH")
    g[14][1] = "s"
    return rows_of(g)


def bellhammer_belfry():
    g = hammer_base(lambda r: "gG" if r in (10, 12) else "hH")
    paste(g, 10, 0, ["kk"])
    g[1][10] = "S"
    g[1][11] = "S"
    g[0][10] = "S"
    paste(g, 8, 5, ["gggg", "    "])
    g[5][12] = "G"
    return rows_of(g)


def bellhammer_resonant():
    g = canvas()
    paste(g, 0, 0, [
        "          W     ",
        "         WC3    ",
        "        1WC23   ",
        "        1W223   ",
        "        GGGGG4  ",
        "        122233  ",
        "        122233  ",
        "       11222334 ",
        "      h55554444 ",
        "           x    ",
    ])
    rod(g, range(9, 14), lambda r: 14 - r, lambda r: "cH" if r == 11 else "hH")
    g[14][1] = "s"
    return rows_of(g)


def _bh_keys(bell, haft, extra=None):
    k = dict(zip("k12345mx", bell))
    k.update(dict(zip("hHs", haft)))
    k.update(extra or {})
    return k


BELLHAMMER = {
    "bellhammer_fields": ("Novice cantor's bellhammer - ash-wood haft lashed with twine, bronze bell with a twine knot on the crown and a riveted iron band.",
                          _bh_keys(["bronze.1", "bronze.3", "bronze.2", "bronze.1", "bronze.0", "bronze.3", "ink.0", "steel.1"],
                                   ["wood.3", "wood.2", "steel.2"],
                                   {"t": "parch.3", "u": "parch.1", "a": "steel.2", "A": "steel.3", "c": "steel.1"}),
                          bellhammer_fields),
    "bellhammer_rustwood": ("Rust-iron bellhammer - iron haft, corroded bell streaked with rust runs.",
                            _bh_keys(["steel.1", "rust.3", "rust.2", "rust.1", "rust.0", "rust.3", "ink.0", "ash.2"],
                                     ["steel.1", "steel.0", "rust.1"], {"a": "steel.2", "r": "rust.0"}),
                            bellhammer_rustwood),
    "bellhammer_dunes": ("Sandglass bellhammer - brass haft with sand cloth, an hourglass-waisted glass bell (brass cap, waist ring and lip) with amber sand running down into its mouth.",
                         _bh_keys(["gold.3", "parch.4", "parch.3", "gold.3", "gold.2", "gold.4", "ink.0", "gold.2"],
                                  ["bronze.2", "bronze.1", "gold.3"],
                                  {"t": "parch.3", "u": "parch.2", "g": "gold.4", "G": "gold.3", "H": "gold.2",
                                   "w": "holy.2", "p": "frost.2", "q": "steel.3", "y": "gold.4", "Y": "gold.3",
                                   "Z": "gold.2"}),
                         bellhammer_dunes),
    "bellhammer_tundra": ("Frostbell hammer - frost-steel haft, ice-blue bell with snow on its crown and shoulder, two icicles off the frost-steel rim.",
                          _bh_keys(["steel.2", "frost.2", "frost.1", "frost.0", "steel.1", "steel.3", "cyan.0", "frost.1"],
                                   ["steel.2", "steel.1", "frost.1"],
                                   {"i": "frost.2", "j": "frost.1", "w": "physical.2", "W": "physical.1"}),
                          bellhammer_tundra),
    "bellhammer_mire": ("Scorched bellhammer - charred haft, soot bell split crown to lip by a glowing ember crack, its gold rim chipped away.",
                        _bh_keys(["ash.1", "ash.3", "ash.2", "ash.1", "gold.1", "gold.3", "ink.0", "fire.0"],
                                 ["ash.3", "ash.2", "ash.3"], {"e": "fire.1", "E": "fire.2"}),
                        bellhammer_mire),
    "bellhammer_deep": ("Void-echo bellhammer - void-steel haft, violet bell with two void-steel barbs on its shoulders, void light pooling out of its mouth.",
                        _bh_keys(["steel.2", "vio.3", "vio.2", "vio.1", "vio.0", "vio.4", "void.1", "void.1"],
                                 ["vio.2", "vio.1", "vio.3"], {"v": "void.0", "V": "void.1"}),
                        bellhammer_deep, "vV"),
    "bellhammer_belfry": ("Belfry judgment hammer - black iron haft with gold bands, gilded bell with an engraved band and steel crown spike.",
                          _bh_keys(["gold.2", "gold.5", "gold.4", "gold.2", "gold.1", "gold.5", "ink.0", "gold.3"],
                                   ["ink.5", "ink.3", "gold.3"], {"g": "gold.2", "G": "gold.1", "S": "steel.3"}),
                          bellhammer_belfry),
    "bellhammer_resonant": ("Resonance bellhammer - gold haft with a cyan inlay, faceted cyan crystal bell (pointed crown) with a gold band and lip.",
                            _bh_keys(["gold.3", "cyan.5", "cyan.4", "cyan.2", "gold.1", "gold.4", "cyan.0", "cyan.5"],
                                     ["gold.3", "gold.1", "gold.4"], {"c": "cyan.3", "W": "cyan.5", "C": "cyan.3",
                                                                       "G": "gold.4"}),
                            bellhammer_resonant),
}


# ---------------------------------------------------------------------------- TOME (handheld)
# Closed thick book seen slightly from the right: lit spine edge on the left, page block and back
# cover on the right, strap + buckle across the fore-edge. Keys: 1/2/3 cover lit/base/shade,
# 4 back cover, p/q pages, k/K corner fittings lit/dark, b/B buckle lit/dark, c strap.
TOME = [
    "................",
    "..kk111111kK....",
    "..k22222222Kp...",
    "..1222222223pq..",
    "..1222222223pq4.",
    "..1222222223pq4.",
    "..12222222b3pq4.",
    "..1222222bBcccc.",
    "..12222222B3pq4.",
    "..1222222223pq4.",
    "..1222222223pq4.",
    "..1222222223pq4.",
    "..k2222222K3pq4.",
    "..kK333333KKq4..",
    "...44444444444..",
    "................",
]


def tome_base():
    return [list(r) for r in TOME]


def tome_fields():
    g = tome_base()
    paste(g, 5, 4, [" F ", "FFr", "fFr", "rfr", " r "])
    return rows_of(g)


def tome_rustwood():
    g = tome_base()
    paste(g, 4, 4, [" e e ", "eeYee", " eYe ", "eeeee", " e e "])
    for y in (3, 11):
        g[y][3] = "k"
    paste(g, 9, 6, ["bb", "bBB", "BB"])
    g[7][12] = "b"
    return rows_of(g)


def tome_dunes():
    g = tome_base()
    paste(g, 4, 4, ["  w  ", " wwi ", " wii ", "wiinm", "nnnmm"])
    return rows_of(g)


def tome_tundra():
    # frozen score: a stave ruled across the frost cover with one eighth note on it, snow lying
    # along the top edge and rime on the corner fittings
    g = tome_base()
    for y in (5, 7, 9):
        for x in range(3, 11):
            g[y][x] = "l"
    paste(g, 5, 4, [" nn ", " n n", " n  ", " n  ", "nn  ", "nn  "])
    paste(g, 2, 1, ["wwwww"])
    g[2][2] = "w"
    return rows_of(g)


def tome_mire():
    g = tome_base()
    g[1][10] = "."
    g[1][11] = "."
    g[1][9] = "e"
    g[2][11] = "e"
    paste(g, 4, 4, ["  gG  ", " ggGG ", " gzgG ", " ggzG ", "gggGzG"])
    g[14][6] = "x"
    g[15][6] = "x"
    return rows_of(g)


def tome_deep():
    g = tome_base()
    paste(g, 3, 4, [" lll ", "lwvwl", "wv0vw", "lwvwl", " lll "])
    for x in range(10, 15):
        g[7][x] = "c" if x % 2 else "C"
    paste(g, 9, 6, ["bb", "bB", "BB"])
    return rows_of(g)


def tome_belfry():
    g = tome_base()
    for y in range(3, 12):
        g[y][3] = "g"
    for x in range(3, 10):
        g[3][x] = "g"
    paste(g, 5, 5, [" g ", "ggG", "gvG", "GGG"])
    g[9][6] = "G"
    paste(g, 9, 6, ["vv", "vVV", "VV"])
    return rows_of(g)


def tome_resonant():
    g = tome_base()
    paste(g, 3, 4, [" a   a ", "a  W  a", "a WCj a", "a  j  a", " a   a "])
    for y in range(3, 12):
        g[y][3] = "g"
    for x in range(3, 10):
        g[11][x] = "g"
    return rows_of(g)


def _tome_keys(cover, back, fit, buckle, strap, extra=None):
    k = dict(zip("123", cover))
    k["4"] = back
    k.update({"p": "parch.4", "q": "parch.2"})
    k.update(dict(zip("kK", fit)))
    k.update(dict(zip("bB", buckle)))
    k["c"] = strap
    k.update(extra or {})
    return k


TOMES = {
    "tome_fields": ("Apprentice's tome - brown leather cover, iron corners and buckle, a stamped ember on the cover.",
                    _tome_keys(["leather.3", "leather.2", "leather.1"], "leather.0", ["steel.3", "steel.1"],
                               ["steel.3", "steel.1"], "leather.1", {"f": "fire.1", "F": "fire.2", "r": "fire.0"}),
                    tome_fields),
    "tome_rustwood": ("Rust-clasp tome - rust-stained iron-bound boards, cog emblem with a spark, a heavy rusted clasp.",
                      _tome_keys(["rust.3", "rust.2", "rust.1"], "rust.0", ["steel.2", "steel.1"],
                                 ["rust.3", "rust.0"], "rust.1", {"e": "steel.1", "Y": "gold.5"}),
                      tome_rustwood),
    "tome_dunes": ("Prism tome - sun-browned sand vellum cover, gold corners, an inset prism that throws a small spectrum.",
                   _tome_keys(["parch.3", "parch.2", "parch.1"], "parch.0", ["gold.4", "gold.2"],
                              ["gold.4", "gold.2"], "gold.2",
                              {"w": "frost.2", "i": "frost.1", "n": "cyan.3", "m": "fire.1"}),
                   tome_dunes),
    "tome_tundra": ("Frozen score - frost-blue cover ruled with a stave and two notes, rime on the corner, icicles below.",
                    _tome_keys(["frost.2", "frost.1", "frost.0"], "cyan.1", ["steel.3", "steel.1"],
                               ["steel.3", "steel.1"], "steel.1",
                               {"l": "frost.0", "n": "ink.3", "w": "parch.5", "i": "frost.1"}),
                    tome_tundra),
    "tome_mire": ("Ashen requiem - grey cloth cover with a burnt-away corner, dull gold bell split by an ember crack, mourning ribbon.",
                  _tome_keys(["ash.3", "ash.2", "ash.1"], "ash.0", ["ash.4", "ash.1"],
                             ["ash.4", "ash.1"], "ash.1",
                             {"e": "fire.0", "g": "gold.3", "G": "gold.1", "z": "fire.0", "x": "cloth.1"}),
                  tome_mire),
    "tome_deep": ("Forbidden abyssal tome - violet hide chained shut, a void eye open on the cover.",
                  _tome_keys(["vio.2", "vio.1", "vio.0"], "ink.2", ["steel.2", "steel.0"],
                             ["steel.3", "steel.1"], "steel.2",
                             {"l": "vio.3", "w": "vio.4", "v": "void.2", "0": "ink.0", "C": "steel.1"}),
                  tome_deep),
    "tome_belfry": ("Hush scripture - black cover with a gold border, a gold bell sealed by a violet hush lock.",
                    _tome_keys(["ink.5", "ink.4", "ink.3"], "ink.2", ["gold.4", "gold.2"],
                               ["gold.4", "gold.2"], "gold.2",
                               {"g": "gold.3", "G": "gold.2", "v": "vio.3", "V": "vio.1"}),
                    tome_belfry),
    "tome_resonant": ("Resonance tome - cream cover framed in gold, a cyan crystal between two resonance arcs.",
                      _tome_keys(["parch.5", "parch.4", "parch.3"], "parch.2", ["gold.4", "gold.2"],
                                 ["gold.4", "gold.2"], "gold.2",
                                 {"a": "cyan.3", "W": "cyan.5", "C": "cyan.4", "j": "cyan.2", "g": "gold.3"}),
                      tome_resonant),
}


# ---------------------------------------------------------------------------- AMMO
def resonant_quiver():
    # leather tube from (0,13) up to (8,6) with gold bands and a cyan stud; the cyan mouth rim holds three
    # echo arrows whose wooden shafts and crystal fletchings rise out of it
    g = canvas()
    rod(g, range(6, 14), lambda r: 14 - r,
        lambda r: "gGGh" if r in (7, 11) else ("1223" if r != 9 else "1c23"))
    g[13][0] = "4"
    g[13][1] = "4"
    g[12][1] = "1"
    paste(g, 7, 0, [
        "    W   W",
        "   WCk Wk",
        "  W.s.Ws ",
        "   s  s  ",
        "  s  s   ",
        " yyyh    ",
    ])
    return rows_of(g)


AMMO = {
    "resonant_quiver": ("Resonant quiver - leather quiver with gold bands and a cyan stud; three 'echo arrows' with wooden "
                        "shafts and crystal fletchings rise from its glowing cyan mouth.",
                        {"1": "leather.3", "2": "leather.2", "3": "leather.1", "4": "leather.0", "c": "cyan.3",
                         "g": "gold.4", "G": "gold.3", "h": "gold.1", "y": "cyan.4", "W": "cyan.5", "C": "cyan.3",
                         "w": "cyan.4", "k": "cyan.2", "s": "wood.3"},
                        resonant_quiver),
}

# ---------------------------------------------------------------------------- LEGENDARY / SET ICONS
# 16x16 inventory icons for the 3D (Blockbench) weapons. In hand these items use the 3D model; the
# icon is shown in the GUI, item frames and on shelves. Each mirrors its model's silhouette.
# Staff icons put the head (centre x=9) in rows 1..7 and the rod from (8,8) down to (2,14).
def _staff_icon(head, rod_spec, butt="s"):
    g = canvas()
    paste(g, 0, 0, head)
    rod(g, range(8, 14), lambda r: 16 - r, rod_spec)
    g[14][2] = butt
    return rows_of(g)


def icon_prism_heart():
    return _staff_icon([
        "                ",
        "         W      ",
        "      G kWw G   ",
        "      gkkWrwg   ",
        "      gkkWmwg   ",
        "       gkWvg    ",
        "        gWg     ",
        "        hdh     ",
    ], lambda r: "tu" if r in (10, 11) else "bc")


def icon_ashen_hymn():
    return _staff_icon([
        "                ",
        "         k      ",
        "        I i     ",
        "       I A i    ",
        "       IAfAi    ",
        "       Ifyfi    ",
        "       gGGGG    ",
        "        jJJ     ",
    ], lambda r: "tu" if r in (10, 11) else ("be" if r in (9, 13) else "bc"))


def icon_eye_of_hollow():
    return _staff_icon([
        "                ",
        "      a     a   ",
        "     a  LLL  a  ",
        "     b LlvlL b  ",
        "     b Lv0vD b  ",
        "     c LlvlD c  ",
        "      c DDD c   ",
        "       cdddc    ",
    ], lambda r: "tu" if r in (10, 11) else ("ab" if r == 9 else "bc"), butt="a")


def icon_prism_sage_weapon():
    return _staff_icon([
        "         G      ",
        "        GGG     ",
        "       G   h    ",
        "      G  W  h   ",
        "      G WwK h   ",
        "      g ryv h   ",
        "       g   h    ",
        "        hdh     ",
    ], lambda r: "tu" if r in (10, 11) else ("Gh" if r in (9, 12) else "bc"), butt="G")


# Bellhammer icons: bell head upright like the family icons, haft from (5,9) down to (1,13).
def _hammer_icon(head, haft_spec, pommel="s", y0=1):
    g = canvas()
    paste(g, 0, y0, head)
    rod(g, range(9, 14), lambda r: 14 - r, haft_spec)
    g[14][1] = pommel
    return rows_of(g)


def icon_dawn_bell():
    # gilded bell head (shared bell-mace layout) with unoutlined dawn rays fanning from the crown
    g = hammer_base(lambda r: "tu" if r in (10, 11) else ("gG" if r == 12 else "hH"))
    g[14][1] = "g"
    for x, y, k in ((10, 0, "Y"), (11, 0, "Y"), (8, 1, "y"), (13, 1, "y"), (6, 4, "y"), (15, 4, "y"),
                    (7, 2, "Y"), (14, 2, "Y")):
        g[y][x] = k
    return rows_of(g)


def icon_mire_requiem():
    g = canvas()
    paste(g, 0, 1, [
        "          kk    ",
        "         1223   ",
        "        112223  ",
        "        122223  ",
        "        122233  ",
        "        122233  ",
        "       11222334 ",
        "      h55554444 ",
        "           x  n ",
        "              n ",
        "             1d3",
        "             444",
    ])
    rod(g, range(9, 14), lambda r: 14 - r, lambda r: "tu" if r in (10, 11) else ("rR" if r == 12 else "hH"))
    g[14][1] = "s"
    return rows_of(g)


def icon_last_toll():
    # the biggest, darkest bell of the family: antique-gold bell (one value step below dawn_bell) under a gold
    # spire, split from shoulder to lip by a glowing cyan zigzag crack with a dark-gold far wall, so at 1x it
    # reads as "the cracked bell" next to dawn_bell's sunrise and mire_requiem's rust
    g = canvas()
    paste(g, 0, 0, [
        "           p    ",
        "          kk    ",
        "         1223   ",
        "        112233  ",
        "       11222334 ",
        "       11222334 ",
        "       12222334 ",
        "       12222334 ",
        "      112222334 ",
        "     h5555554444",
        "          x     ",
    ])
    for x, y in ((11, 2), (11, 3), (10, 4), (10, 5), (11, 6), (12, 7), (11, 8), (11, 9)):
        g[y][x] = "C"
        if g[y][x + 1] not in (".", " "):
            g[y][x + 1] = "e"
    g[2][11], g[9][11] = "c", "c"
    rod(g, range(10, 14), lambda r: 14 - r, lambda r: "gG" if r == 12 else "hH")
    g[14][0] = "."
    g[14][1] = "s"
    return rows_of(g)


def icon_ashen_choir_weapon():
    return _hammer_icon([
        "          y     ",
        "         yYy    ",
        "          kk    ",
        "         1223   ",
        "        122223  ",
        "        GGGGG4  ",
        "        122233  ",
        "       11222334 ",
        "      h55554444 ",
        "           x    ",
    ], lambda r: "tu" if r in (10, 11) else "hH", pommel="s", y0=0)


ICONS = {
    "icon/prism_heart": ("Prism Heart (legendary staff) - brass rod, four gold prongs clasping an upright prism crystal that "
                         "splits light into colour.",
                         {"b": "bronze.2", "c": "bronze.1", "t": "parch.3", "u": "parch.2", "s": "gold.3",
                          "G": "gold.4", "g": "gold.3", "h": "gold.2", "d": "gold.4", "W": "frost.2", "w": "frost.1",
                          "k": "cyan.3", "m": "lightning.1", "r": "hp.2", "v": "mp.2"},
                         icon_prism_heart),
    "icon/ashen_hymn": ("Ashen Hymn (legendary staff) - charred rod with ember seams, soot-iron censer under a lancet "
                        "arch, grey-tipped hymn flame.",
                        {"b": "ash.3", "c": "ash.2", "e": "fire.0", "t": "cloth.2", "u": "cloth.1", "s": "ash.3",
                         "k": "gold.4", "I": "ash.3", "i": "ash.2", "A": "ash.4", "f": "fire.1", "y": "fire.2",
                         "g": "gold.4", "G": "gold.2", "j": "ash.3", "J": "ash.2"},
                        icon_ashen_hymn),
    "icon/eye_of_hollow": ("Eye of Hollow (legendary staff) - twisted void-steel rod, violet claws holding a glowing eye.",
                           {"a": "vio.3", "b": "vio.2", "c": "vio.1", "d": "vio.0", "t": "ink.4", "u": "ink.2",
                            "L": "vio.4", "D": "vio.2", "l": "void.1", "v": "void.2", "0": "ink.0"},
                           icon_eye_of_hollow),
    "icon/prism_sage_weapon": ("Prism Sage staff (set) - white-gold rod, gold astrolabe ring around a prism spilling a "
                               "spectrum.",
                               {"b": "parch.4", "c": "parch.3", "t": "cloth.2", "u": "cloth.1", "G": "gold.4",
                                "g": "gold.3", "h": "gold.2", "d": "gold.3", "W": "frost.2", "w": "frost.1",
                                "K": "cyan.3", "r": "hp.2", "y": "lightning.1", "v": "mp.2"},
                               icon_prism_sage_weapon),
    "icon/dawn_bell": ("Dawn Bell (legendary bellhammer) - pale ash haft, gilded bell rising like the sun with dawn rays.",
                       _bh_keys(["gold.3", "gold.5", "gold.4", "gold.3", "gold.1", "holy.1", "gold.0", "gold.2"],
                                ["parch.3", "wood.2", "gold.3"],
                                {"t": "parch.4", "u": "parch.2", "g": "gold.4", "G": "gold.2", "y": "holy.1",
                                 "Y": "holy.2"}),
                       icon_dawn_bell, "yY"),
    "icon/mire_requiem": ("Mire Requiem (legendary bellhammer) - black iron haft, rusted funeral bell with a small dead "
                          "bell hanging on a chain.",
                          _bh_keys(["ink.4", "rust.3", "rust.2", "rust.1", "ink.3", "ash.3", "ink.0", "ink.5"],
                                   ["ink.5", "ink.3", "rust.2"],
                                   {"t": "leather.1", "u": "leather.0", "r": "rust.0", "R": "rust.1", "n": "ink.4",
                                    "d": "rust.2"}),
                          icon_mire_requiem),
    "icon/last_toll": ("Last Toll (legendary bellhammer) - black iron and gold haft, great gilded bell split by a "
                       "glowing resonance crack.",
                       _bh_keys(["gold.3", "gold.4", "gold.3", "gold.2", "gold.1", "gold.4", "ink.0", "ink.5"],
                                ["ink.5", "ink.3", "gold.4"],
                                {"C": "cyan.5", "c": "cyan.3", "e": "gold.0", "p": "gold.4", "g": "gold.4",
                                 "G": "gold.2"}),
                       icon_last_toll),
    "icon/ashen_choir_weapon": ("Ashen Choir bellhammer (set) - soot-steel bell with a white-gold band and a holy flame "
                                "at the crown.",
                                _bh_keys(["ash.1", "ash.3", "ash.2", "ash.1", "gold.2", "holy.1", "ink.0", "gold.3"],
                                         ["ash.2", "ash.1", "ash.3"],
                                         {"t": "parch.4", "u": "parch.2", "G": "holy.1", "y": "holy.1", "Y": "holy.2"}),
                                icon_ashen_choir_weapon),
}


FAMILIES = {"staff": STAFF, "bellstaff": BELLSTAFF, "bellhammer": BELLHAMMER, "tome": TOMES, "ammo": AMMO,
            "icons": ICONS}


def build(write=True):
    pal = load_palette()
    out = {}
    for fam, table in FAMILIES.items():
        ims = []
        for sid, (comment, keys, fn, *rest) in table.items():
            rows = fn() if callable(fn) else fn
            check(sid, rows)
            px = outline(rows, noline=rest[0] if rest else "")
            if write:
                write_sprite(f"{SPRITE_DIR}/{sid}", f"weapon/{sid} - {comment}", keys, px,
                             "16x16, light from the top-left, ink.1 outline (tools/pack/art/weapons_b.py).")
            ims.append((sid, to_image(px, keys, pal)))
        out[fam] = sheet(ims, PREVIEW / f"{fam}.png", f"weapons_b / {fam}", scale=8, cols=4)
    return out


if __name__ == "__main__":
    for fam, p in build(write="--preview" not in sys.argv).items():
        print(p)
