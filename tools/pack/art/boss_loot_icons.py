#!/usr/bin/env python3
"""Flat 16x16 icons of what the region bosses leave (docs/modules/region_bosses.md): one material each and the piece
that is made of it. Hand-drawn rows in the misc_items language; legendary pieces carry the orange accent.

    python3 tools/pack/art/boss_loot_icons.py             # sprites + resourcepack/items/boss_loot.yml + preview
"""
from __future__ import annotations

import sys

import misc_items
from builds_icons import CHAIN, LEG, amulet, pad, ring
from wb_common import ROOT, SPRITES

ITEMS = ROOT / "resourcepack" / "items" / "boss_loot.yml"
DIR = SPRITES / "item" / "boss_loot"
SHEET = ROOT / "resourcepack" / "build" / "previews" / "boss_loot.png"
Icon = misc_items.Icon
R = dict(r="rust.3", R="rust.2", q="rust.1", Q="rust.0")
B = dict(G="bronze.3", g="bronze.2", d="bronze.1", D="bronze.0")


def materials():
    M = "material/boss/"
    return [
        Icon(M + "broken_share", pad([
            "................",
            "...........sr...",
            ".........ssRr...",
            "........sRRRr...",
            ".......sRRqR....",
            "......srRRqR....",
            ".....srRRqRq....",
            "....srRRqRq.....",
            "...srRRRqRq.....",
            "..srRRkRRq......",
            "..rRRRRRqq......",
            "...rRRqRq.......",
            "....qRq.q.......",
            ".....q..........",
        ]), dict(s="steel.3", k="ink.1", **R),
            "Broken ploughshare: a curved rusty blade snapped at the bottom, bright worn edge, one bolt hole."),
        Icon(M + "iron_quill", pad([
            "................",
            "...........ss...",
            "..........sSSt..",
            "..........tSSt..",
            ".........wktt...",
            "........wkb.....",
            ".......wkb......",
            "......wkbq......",
            ".....ckbq.......",
            "....ckbq........",
            "...ckb..........",
            "...kb...........",
            "..kb............",
            "..b.............",
        ]), dict(s="steel.3", S="steel.2", t="steel.1", w="steel.3", k="steel.1", b="steel.0", q="rust.2", c="parch.3"),
            "Iron quill: a porcupine quill that has grown a nail's head, pale at the root, rust where it bent."),
        Icon(M + "glass_whisker", pad([
            "................",
            "..w.............",
            "..aw.........w..",
            "..aaw......waa..",
            "...aaw....waAa..",
            "...aAaw..waAa...",
            "....aAa..aAa....",
            "....aAAw.aAa....",
            ".....aAa.aAa....",
            ".....aAAaAa.....",
            "......aAaAa.....",
            "......aAAaa.....",
            ".......aAa......",
            ".......sRs......",
            "........R.......",
        ]), dict(w="holy.2", a="gold.5", A="gold.4", s="rust.3", R="rust.2"),
            "Glass whiskers: two amber glass blades on one root of red sand, bright ground edges."),
        Icon(M + "wrapped_bell", pad([
            "................",
            ".......kk.......",
            "......k..k......",
            ".......kk.......",
            "......GGgd......",
            ".....GGgggd.....",
            "....WGggggdw....",
            "...WWwGggdWWw...",
            "..WWWwwWWwwWWw..",
            "..WwWWWwwWWWww..",
            "...wwWWWwWWww...",
            "....GwwWWwwd....",
            "...GGgggggddd...",
            "......dDD.......",
        ]), dict(k="ash.2", W="holy.2", w="chart_tundra.2", **B),
            "Bell wrapped in down: a small brass bell bound in white owl down so that it cannot ring."),
        Icon(M + "live_charcoal", pad([
            "................",
            "................",
            "......4433......",
            "....44333322....",
            "...4433f33222...",
            "...433fF332221..",
            "..4433f3322f21..",
            "..433fF22ffF21..",
            "..33fFFfff2211..",
            "..322fF22f2211..",
            "...222f2222211..",
            "....2211F111....",
            "......1111......",
        ]), dict(f="fire.1", F="fire.2", **{"4": "ash.3", "3": "ash.2", "2": "ash.1", "1": "ash.0"}),
            "Charcoal that never went out: a black lump with one branching ember crack."),
        Icon(M + "false_plank", pad([
            "................",
            "..........PPb...",
            "........PPppbc..",
            "......PPpppbbcc.",
            "....PPpkpppb..c.",
            "..PPppppppb..cc.",
            ".PpppppPpb..cc..",
            ".PppPPppb.......",
            ".bpppppbb.......",
            ".Bbpkpbb........",
            "..BbbbB.........",
            "...vBv..........",
            "................",
        ]), dict(P="parch.4", p="parch.3", b="parch.2", B="parch.1", k="ink.4", c="steel.1", v="vio.4"),
            "False plank: a back plate of the Spare Leg, grained like a bridge board, a chain link in one end and\n"
            "two violet eye spots on the underside."),
        Icon(M + "wet_rooftile", pad([
            "................",
            "....VVVVVVV.....",
            "...VvvvvvvvV....",
            "..VvvvuuuvvvV...",
            "..VvvuUUUuvvV...",
            "..vvvuUUUuvvu...",
            "..vvvvuuuvvvu...",
            "..vvwvvvvvvuu...",
            "..vwvvvvvvvuu...",
            "..uvvvvvvvuuU...",
            "...uuvvvuuuU....",
            ".....uuuuU......",
            ".......c........",
            "......cCc.......",
            ".......c........",
        ]), dict(V="dye_indigo.3", v="dye_indigo.2", u="dye_indigo.1", U="dye_indigo.0", w="frost.2", c="frost.1", C="frost.2"),
            "Wet roof tile: a faded indigo round tile with a boss in the middle, a drop always about to fall."),
    ]


def gear():
    LEATH, STEELCH = dict(c="leather.3", d="leather.1"), dict(c="steel.3", d="steel.1")
    A = "accessory/boss/"
    return [
        ring(A + "furrow_ring", ("rust", "rust.3"), [
            "................",
            "................",
            ".......Ww.......",
            "......Wrrq......",
            ".....WrlLrq.....",
            "....WrrLjrrq....",
            ".....qqrrqq.....",
        ], dict(W="steel.3", w="steel.2", r="rust.3", q="rust.1", **LEG),
            "Furrow ring: rusted iron band, a slip of ploughshare standing on it with an orange seed set in."),
        amulet(A + "quill_amulet", LEATH, [
            "...sS.sS.sS.....",
            "...tt.tt.tt.....",
            "....klklk.......",
            "....kLkjk.......",
            "....k.k.k.......",
            ".....k.k........",
            ".....kkk........",
            "......k.........",
            "......b.........",
        ], dict(s="steel.3", S="steel.2", t="steel.1", k="steel.2", b="steel.1", **LEG),
            "Quill amulet: three nail-headed quills bound together with orange cord, points down."),
        ring(A + "noon_ring", ("gold", "gold.5"), [
            "................",
            "......waaA......",
            ".....waaaAA.....",
            ".....aalLAk.....",
            ".....aAjjkk.....",
            "......AAkk......",
            ".......kk.......",
        ], dict(w="holy.2", a="gold.5", A="gold.4", k="ink.3", **LEG),
            "Noon ring: brass band with a glass drop; the shadow in the glass is darker than the stone."),
        amulet(A + "mute_bell_amulet", STEELCH, [
            "......GG........",
            ".....Gggd.......",
            "....Ggggdd......",
            "....WwWWww......",
            "...WWwwWWWw.....",
            "...LlLLllLj.....",
            "...GgggggdD.....",
            "......ww........",
            ".......w........",
        ], dict(W="holy.2", w="chart_tundra.2", **B, **LEG),
            "The bell that does not ring: brass bell stuffed with down, an orange ribbon round it, one feather for a clapper."),
        ring(A + "banked_ring", ("ash", "ash.4"), [
            "................",
            "................",
            "......4433......",
            ".....43fF32.....",
            ".....3FllF2.....",
            ".....2fLf21.....",
            "......2211......",
        ], dict(f="fire.0", F="fire.1", **{"4": "ash.4", "3": "ash.3", "2": "ash.1", "1": "ash.0"}, **LEG),
            "Banked ring: a charcoal band; under the ash of its stone the ember is still orange."),
        Icon("relic/boss/spare_plank", pad([
            "................",
            "...cc......cc...",
            "..c..c....c..c..",
            "...cc......cc...",
            "...c........c...",
            "..PPPPPPPPPPPP..",
            "..PppkpppppkpB..",
            "..ppppPPppppbB..",
            "..plLljlLljlbB..",
            "..ppppppPppbbB..",
            "..bpkpppbbbkbB..",
            "..BBBBBBBBBBBB..",
            "....v.v..v.v....",
        ]), dict(P="parch.4", p="parch.3", b="parch.2", B="parch.1", k="ink.4", c="steel.2", v="vio.4", **LEG),
            "The plank left over: a short bone-coloured board on two chain links, an orange cord painted across,\n"
            "violet eyes underneath."),
        Icon("relic/boss/eaves_tile", pad([
            "................",
            "...VVVVVVVVVV...",
            "..VvvvvvvvvvvV..",
            "..VvvVVVVVVvvu..",
            "...vvvvvvvvuu...",
            "....VVVVVVVV....",
            "...VvvuuuuvvV...",
            "...vvulLLluvu...",
            "...vvuLWWjuvu...",
            "...vvulLjjuvu...",
            "...uvvuuuuvuU...",
            "....uuvvvuuU....",
            "......UUUU......",
            "...c.....c......",
            "...C.....C...c..",
        ]), dict(V="dye_indigo.3", v="dye_indigo.2", u="dye_indigo.1", U="dye_indigo.0", W="lightning.2", c="frost.1", C="frost.2", **LEG),
            "The tile at the end of the eaves: an indigo roof-end tile with an orange sun on its face, rain dripping off."),
    ]


def main():
    icons = materials() + gear()
    DIR.mkdir(parents=True, exist_ok=True)
    lines = ["# Region boss materials and gear (tools/pack/art/boss_loot_icons.py). Generated.", "defaults: {type: generated}", "items:"]
    for ic in icons:
        name = ic.id.rsplit("/", 1)[1]
        (DIR / f"{name}.yml").write_text(ic.yaml().replace("misc_items.py (hand-drawn rows)", "boss_loot_icons.py"), encoding="utf-8")
        lines.append(f"  {ic.id}: {{texture: {{sprite: item/boss_loot/{name}}}}}")
    ITEMS.write_text("\n".join(lines) + "\n", encoding="utf-8")
    from PIL import Image
    from rpack.palette import Palette
    pal, k = Palette(ROOT / "resourcepack" / "palette.yml"), 10
    im = Image.new("RGBA", (7 * 172 + 12, 2 * 172 + 12), (36, 29, 25, 255))
    for i, ic in enumerate(icons):
        im.alpha_composite(misc_items.render(ic, pal).resize((16 * k, 16 * k), Image.NEAREST), (12 + 172 * (i % 7), 12 + 172 * (i // 7)))
    im.save(SHEET)
    print("preview", SHEET)


if __name__ == "__main__":
    sys.exit(main())
