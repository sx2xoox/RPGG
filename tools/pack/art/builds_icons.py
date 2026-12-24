#!/usr/bin/env python3
"""Build-diversity art (docs/modules/diversity_builds.md): item icons, engraving menu icons, summon sprites and the
element orbs that element engravings put on projectiles.

    python3 tools/pack/art/builds_icons.py            # sprites + resourcepack/items/builds_icons.yml + previews
    python3 tools/pack/art/builds_icons.py --preview  # previews only

Same drawing language as tools/pack/art/misc_items.py: 16x16 rows of role letters with a per-icon key map,
1 px ink.1 outline added automatically (4-neighbour; '*' forces an outline pixel, '_' keeps a pixel empty, keys
in ``noline`` never spawn an outline), light from the top-left, ramps written lit -> dark.

    material/builds/rubbing*         3 resonance rubbings: charcoal rubbing on paper, glowing glyph, gold vellum
    relic/builds/mythic_<class>      6 mythic relics (one per class), mythic rose glow on each
    accessory/builds/<id>            6 legendary accessories, 12 accessory-set pieces (rings, amulets), 3 masterworks
    relic/builds/<id>                set relics and masterwork curios
    gui/engrave/{element,form,extra,clear}, gui/cross_socket    engraving / crossing menu icons
    fx/summon/<id>                   5 billboard summon sprites (SummonController, ItemDisplay, Billboard.CENTER)
    fx/element/<element>             6 element orbs (ElementFx.display: projectile model after an element engraving)

Sprites: resourcepack/sprites/item/builds/. Preview sheet: resourcepack/build/previews/diversity_builds.png.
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

import misc_items  # noqa: E402
from misc_accessories import BAND, ov, ramp  # noqa: E402

SPRITES = ROOT / "resourcepack" / "sprites" / "item" / "builds"
ITEMS = ROOT / "resourcepack" / "items" / "builds_icons.yml"
SHEET = ROOT / "resourcepack" / "build" / "previews" / "diversity_builds.png"


class Icon(misc_items.Icon):
    @property
    def sprite(self):
        return "item/builds/" + self.id.replace("/", "_")


def pad(rows):
    rows = list(rows) + ["................"] * (16 - len(rows))
    out = []
    for r in rows:
        assert len(r) <= 16, r
        out.append(r.ljust(16, "."))
    assert len(out) == 16, len(out)
    return out


MYTH = dict(m="mythic.3", M="mythic.2", n="mythic.1")          # rose glow, lit -> dark
LEG = dict(l="legendary.3", L="legendary.2", j="legendary.1")
SETC = dict(t="set.3", T="set.2", u="set.1")


# =================================================================================================== rubbings
RUB = [
    "................",
    "..PPPPPPPPPPPP..",
    "..Ppppppppppqq..",
    "..Ppcc1111ccpq..",
    "..Ppc1cccc1cpq..",
    "..Pp1cc11cc1pq..",
    "..Pp1cc1ccc1pq..",
    "..Pp1cc1c1c1pq..",
    "..Ppc1c11c1cpq..",
    "..Ppcc1111ccpq..",
    "..Ppkccccccpq...",
    "..Pppppppppqrr..",
    "..PqqqqqqqqrRr..",
    "...QQQQQQQQQr...",
]


def rubbings():
    out = []
    k = dict(P="parch.5", p="parch.4", q="parch.3", Q="parch.2", r="parch.2", R="parch.1",
             c="ink.4", k="ink.3", **{"1": "parch.4"})
    out.append(Icon("material/builds/rubbing", pad(RUB), k,
                    "Resonance rubbing: a paper sheet with a charcoal rubbing of a shrine glyph (ring around a hooked\n"
                    "stroke) left in paper colour; the bottom-right corner curls up showing the darker back."))
    k = dict(k, **{"1": "cyan.4", "c": "ink.3", "k": "cyan.2"})
    rows = pad(RUB)
    rows[0] = ".......y........"
    rows[14] = "....y......y...."
    out.append(Icon("material/builds/rubbing_vivid", rows, dict(k, y="cyan.5"),
                    "Vivid rubbing: same sheet, the glyph lines glow resonance cyan out of dark charcoal; two stray\n"
                    "sparks.", noline="y"))
    k = dict(P="ui.3", p="parch.5", q="parch.4", Q="parch.3", r="parch.3", R="parch.2", c="ink.2", k="gold.3",
             **{"1": "gold.4"}, w="hp.1", W="hp.2", y="gold.5")
    rows = pad(RUB)
    rows[0] = "..y..........y.."
    rows[11] = "..Pppppppppqrr.."
    rows[12] = ".WWqqqqqqqqrRr.."
    rows[13] = ".wWQQQQQQQQQr..."
    rows[14] = "..w............."
    out.append(Icon("material/builds/rubbing_pristine", rows, k,
                    "Pristine rubbing: pale vellum, glyph traced in gold on ink, a red wax seal with a ribbon tail at\n"
                    "the lower-left, gold glints at the top corners.", noline="y"))
    return out


# =================================================================================================== mythic relics
def mythics():
    out = []
    # vanguard: iron wedge from the fallen belfry, bell-bronze bands, mythic crack glow
    out.append(Icon("relic/builds/mythic_vanguard", pad([
        "................",
        ".......S........",
        "......SWs.......",
        "......SWs.......",
        ".....SWWss......",
        ".....GgggD......",
        ".....SWmss......",
        "....SWWMsss.....",
        "....SWmWsss.....",
        "....GggggdD.....",
        "...SWWWMssss....",
        "...SWWmWssss....",
        "...SWWMWsssn....",
        "..GgggggggdDD...",
        "..sssssssssss...",
    ]), dict(S="steel.3", W="steel.2", s="steel.1", G="bronze.3", g="bronze.2", d="bronze.1", D="bronze.0", **MYTH),
        "Wedge of the fallen belfry: a tall iron wedge, point up, girdled by three bell-bronze bands; a rose\n"
        "mythic crack runs down its lit face."))
    # seeker: fletching split into five glowing strands
    out.append(Icon("relic/builds/mythic_seeker", pad([
        "m...m..m........",
        ".m..m.m..m......",
        "..m.mmm.m.......",
        "..mMMMMm........",
        "..FFffff........",
        "...FFffff.......",
        "....FFffff......",
        ".....FFfffw.....",
        "......FFffw.....",
        ".......Ffww.....",
        "........wkk.....",
        ".........kk.....",
        "..........kk....",
        "...........kk...",
        "............b...",
    ]), dict(F="parch.5", f="parch.3", w="cloth.2", k="wood.2", b="steel.2", **MYTH),
        "Split fletching: a white goose feather on a stub of shaft; its tip frays into five rose strands that\n"
        "fan out to the top-left.", noline="m"))
    # arcanist: the warm meteorite that never cools
    out.append(Icon("relic/builds/mythic_arcanist", pad([
        "................",
        "......m.........",
        ".....mMm........",
        "......m...m.....",
        "....aaab........",
        "...aYYyab.......",
        "..aYHHyyab......",
        "..aYHyymbb......",
        "..ayyymMbbb.....",
        "..abymMnbbbm....",
        "...abbnbbbb.....",
        "....abbbbb......",
        ".....bbbb.......",
    ]), dict(a="ash.3", b="ash.1", Y="gold.4", y="gold.3", H="gold.5", **MYTH),
        "Unfading star: a lump of meteoric stone whose broken face glows warm gold fading into a rose core;\n"
        "two small star glints above.", noline="m"))
    # cantor: cracked bell clapper
    out.append(Icon("relic/builds/mythic_cantor", pad([
        "......GGg.......",
        "......G.g.......",
        "......GGg.......",
        ".......Gd.......",
        ".......Gd.......",
        ".......Gd.......",
        ".......Gd.......",
        "......GGdd......",
        ".....GgggdD.....",
        "....GgmggddD....",
        "....GgMmgddD....",
        "....GggnMgdD....",
        ".....GggmdD.....",
        "......dddD......",
        ".......m........",
    ]), dict(G="bronze.3", g="bronze.2", d="bronze.1", D="bronze.0", **MYTH),
        "Cracked clapper: a bronze bell clapper (hanging loop, shaft, heavy ball); a rose crack splits the\n"
        "ball and a drop of glow falls from it."))
    # lasher: knotted iron cord
    out.append(Icon("relic/builds/mythic_lasher", pad([
        "................",
        ".....SSSSs......",
        "...SSs....ss....",
        "..Ss........s...",
        ".Ss..........s..",
        ".S...........s..",
        ".S...........s..",
        ".Ss.........ss..",
        "..Ss.......ss...",
        "...SSs...sss....",
        ".....mMMMn......",
        "....Ss.mn.ss....",
        "...Ss.....ss....",
        "..Ss.......s....",
        "..s........s....",
    ]), dict(S="steel.3", s="steel.1", **MYTH),
        "Knotted cord: an iron cable bent into a loop whose two ends cross in an overhand knot; the knot glows\n"
        "rose where the strands bite."))
    # dancer: the thirteenth fan rib with a tassel
    out.append(Icon("relic/builds/mythic_dancer", pad([
        "...........mM...",
        "..........mWw...",
        ".........mWw....",
        "........WWw.....",
        ".......WWw......",
        "......WWw.......",
        ".....WWw........",
        "....WWw.........",
        "...kWw..........",
        "...kk...........",
        "..GgG...........",
        "..ccc...........",
        "..cCc...........",
        "...C............",
    ]), dict(W="parch.5", w="parch.3", k="wood.1", G="gold.4", g="gold.2", c="mythic.2", C="mythic.1", m="mythic.3",
             M="mythic.2"),
        "Thirteenth rib: one long ivory fan rib, rose-lacquered tip, gold pivot ring and a rose tassel at the\n"
        "butt."))
    return out


# =================================================================================================== rings
def ring(mid, band, setting, keys, note, tweak=None):
    k = ramp(band[0], band[1], offset=band[2] if len(band) > 2 else 0)
    k.update(keys)
    rows = ov(BAND, setting)
    if tweak:
        rows = tweak(rows)
    return Icon(mid, rows, k, note)


def rings():
    out = []
    out.append(ring("accessory/builds/echo_collector_ring", ("steel", "steel.3"), [
        ".......a........",
        "......aba.......",
        ".....abccb......",
        ".....bcwcb......",
        "......bcb.......",
        ".....5bbb6......",
        ".....56667......",
    ], dict(a="cyan.5", b="cyan.4", c="cyan.3", w="physical.2", **{"5": "legendary.3", "6": "legendary.2",
                                                                    "7": "legendary.1"}),
        "Echo collector's ring: silver band, legendary-orange bezel holding a pale cyan wisp-shaped gem with a\n"
        "white heart."))
    out.append(ring("accessory/builds/keen_eye_ring", ("gold", "gold.5"), [
        "................",
        "................",
        "......5556......",
        ".....5abbc6.....",
        ".....abkkcc.....",
        ".....5bccc7.....",
        "......5677......",
    ], dict(a="uncommon.3", b="uncommon.2", c="uncommon.1", k="ink.0", **{"5": "legendary.3", "6": "legendary.2",
                                                                       "7": "legendary.1"}),
        "Keen-eye ring: gold band, almond bezel with a green stone whose black slit pupil reads as an eye."))

    def thorns(rows):
        rows = list(rows)
        rows[7] = "...12..x...34..."
        rows[8] = "..12..x.x...34.."
        rows[10] = "..h12..x...344.."
        return rows
    out.append(ring("accessory/builds/festering_ring", ("ash", None, 1), [
        "................",
        "................",
        "......x..x......",
        ".....xhhhhx.....",
        ".....hHHHHj.....",
        "......jjjj......",
        "......5667......",
    ], dict(h="hp.2", H="hp.1", j="hp.0", x="ash.4", **{"5": "legendary.3", "6": "legendary.2", "7": "legendary.1"}),
        "Festering ring: soot-iron band with thorns pointing inwards, a blood-red cabochon flanked by two\n"
        "thorn tips.", tweak=thorns))
    # echo keeper set: silver (a) and copper (b) rings with a tiny bell charm
    for mid, band, name in (("echo_keeper_ring_a", ("steel", "steel.3"), "silver"),
                            ("echo_keeper_ring_b", ("bronze", "gold.5"), "copper")):
        out.append(ring("accessory/builds/" + mid, band, [
            "................",
            "................",
            "................",
            "......tTTu......",
            ".....tGGgu......",
            ".....tGggu......",
            "......dDD.......",
        ], dict(G="bronze.3", g="bronze.2", d="bronze.1", D="bronze.0", **SETC),
            f"Echo keeper {name} ring: {name} band, set-teal bezel holding a tiny bronze bell."))
    # edge tempo set: mirrored blade-rings
    out.append(ring("accessory/builds/edge_tempo_ring_a", ("steel", "steel.3"), [
        "................",
        "................",
        "...WW...........",
        "....WWs.........",
        ".....Wst........",
        "......tTu.......",
        "......5uu6......",
    ], dict(W="physical.2", s="steel.2", **SETC, **{"5": "steel.3", "6": "steel.1"}),
        "Edge-tempo left ring: steel band with a small blade fin sweeping up to the left from a teal stud."))
    out.append(ring("accessory/builds/edge_tempo_ring_b", ("steel", "steel.3"), [
        "................",
        "................",
        "...........WW...",
        ".........sWW....",
        "........tsW.....",
        ".......tTu......",
        "......5tu6......",
    ], dict(W="physical.2", s="steel.2", **SETC, **{"5": "steel.3", "6": "steel.1"}),
        "Edge-tempo right ring: the mirror twin, blade fin sweeping up to the right."))
    # pilgrim chord set: wooden and brass rings with a note
    out.append(ring("accessory/builds/pilgrim_chord_ring_a", ("wood", "wood.3"), [
        "................",
        "........k.......",
        "........kk......",
        "........k.k.....",
        "......ttk.......",
        ".....tTTu.......",
        "......uu........",
    ], dict(k="ink.2", **SETC),
        "Pilgrim chord first ring: carved wood band, a teal bead with a black eighth-note flag rising from it."))
    out.append(ring("accessory/builds/pilgrim_chord_ring_b", ("gold", "gold.5"), [
        "................",
        "......k...k.....",
        "......kk..kk....",
        "......k...k.....",
        "....ttk.ttk.....",
        "...tTTutTTu.....",
        "....uu..uu......",
    ], dict(k="ink.2", **SETC),
        "Pilgrim chord second ring: brass band, two teal beads joined as a pair of notes (the chord)."))
    # masterworks
    out.append(ring("accessory/builds/mw_steel_oath_ring", ("steel", "steel.3"), [
        "................",
        "................",
        "................",
        ".....556667.....",
        "....5WWsss67....",
        "....5WkkWs67....",
        ".....566677.....",
    ], dict(W="steel.3", s="steel.2", k="gold.4", **{"5": "steel.3", "6": "steel.2", "7": "steel.0"}),
        "Steel oath ring: a heavy steel band with a flat signet plate and the guild's gold mark struck into it.",
        tweak=lambda r: r[:11] + ["...1122223344...", "...1222233334...", "....22333344...."] + r[14:]))
    out.append(ring("accessory/builds/mw_star_lens_ring", ("gold", "gold.5"), [
        "................",
        "......5566......",
        ".....5abbc6.....",
        "....5abwbcc6....",
        "....5bbbccd6....",
        ".....5ccdd6.....",
        "......5667......",
    ], dict(a="frost.2", b="frost.1", c="cyan.3", d="cyan.2", w="holy.2",
            **{"5": "gold.4", "6": "gold.2", "7": "gold.1"}),
        "Star-lens ring: brass band carrying a round observatory lens, a white star glint on its lit edge."))
    return out


# =================================================================================================== amulets
CHAIN = [
    "..c.........c...",
    "..d........d....",
    "...c......c.....",
    "...d......d.....",
    "....c....c......",
    ".....d..d.......",
]


def amulet(mid, chain_keys, pendant, keys, note, noline="cd"):
    rows = pad(CHAIN + pendant)
    k = dict(chain_keys)
    k.update(keys)
    return Icon(mid, rows, k, note, noline=noline)


def amulets():
    out = []
    GOLDCH = dict(c="gold.4", d="gold.2")
    LEATH = dict(c="leather.3", d="leather.1")
    STEELCH = dict(c="steel.3", d="steel.1")
    out.append(amulet("accessory/builds/pilgrim_handbell", LEATH, [
        "......kk........",
        "......kk........",
        ".....GGGg.......",
        "....GGggdD......",
        "....GggddD......",
        "...GGggdddD.....",
        "...LllllljL.....",
        ".....dD.........",
        "......D.........",
    ], dict(k="wood.2", G="bronze.3", g="bronze.2", d="bronze.1", D="bronze.0", **LEG),
        "Pilgrim's handbell: leather cord, short wooden handle, bronze handbell with a legendary-orange lip band\n"
        "and the clapper peeking out."))
    out.append(amulet("accessory/builds/rampart_stone", LEATH, [
        "......ll........",
        ".....1222.......",
        "....112223......",
        "....12k223......",
        "....12k2333.....",
        "....122k333.....",
        "....2223334.....",
        ".....33344......",
        "......44........",
    ], dict(l="legendary.3", k="ash.2", **{"1": "steel.3", "2": "ash.4", "3": "ash.3", "4": "ash.2"}),
        "Rampart stone: leather cord through an orange bead into a ground slab of grey wall stone, a hairline\n"
        "mortar crack across it."))
    out.append(amulet("accessory/builds/falconer_plume", LEATH, [
        "......lL........",
        "......FF........",
        ".....FbFf.......",
        ".....FFff.......",
        ".....bbbb.......",
        ".....FFff.......",
        ".....FFff.......",
        ".....bbbb.......",
        "......Ff........",
        "......b.........",
    ], dict(F="parch.4", f="parch.2", b="leather.1", l="legendary.3", L="legendary.1"),
        "Falconer's plume: a barred falcon tail feather (cream and brown bands) hung from an orange bead."))
    out.append(amulet("accessory/builds/echo_keeper_amulet", dict(c="set.2", d="set.1"), [
        "......tt........",
        ".....GGGg.......",
        "....GGggdD......",
        "....GgkkdD......",
        ".....GddD.......",
        "......kk........",
    ], dict(G="steel.3", g="steel.2", d="steel.1", D="steel.0", k="ink.2", **SETC),
        "Echo keeper bell: teal cord, a round silver jingle bell with its dark slot.", noline="cd"))
    out.append(amulet("accessory/builds/edge_tempo_amulet", STEELCH, [
        "......t.........",
        "......S.........",
        "......S.........",
        "......S.........",
        ".....GGg........",
        "....GGggd.......",
        "....GgggdD......",
        ".....gddD.......",
    ], dict(S="steel.2", G="steel.3", g="steel.2", d="steel.1", D="steel.0", t="set.3"),
        "Edge-tempo metronome weight: steel chain, teal clip, a slim rod ending in a faceted steel bob."))
    out.append(amulet("accessory/builds/pilgrim_chord_amulet", GOLDCH, [
        "......t.........",
        ".....G.G........",
        ".....G.g........",
        ".....G.g........",
        ".....G.g........",
        ".....GGg........",
        "......g.........",
        "......g.........",
        "......d.........",
    ], dict(G="gold.4", g="gold.3", d="gold.2", t="set.3"),
        "Pilgrim chord tuning fork: thin gold chain, teal bead, a brass tuning fork hanging prongs-up."))
    out.append(amulet("accessory/builds/mw_twin_pendulum", GOLDCH, [
        ".....GG.........",
        "....G..G........",
        "...G....G.......",
        "..G......G......",
        ".aab....ccd.....",
        ".abb....cdd.....",
    ], dict(G="gold.3", a="frost.2", b="frost.0", c="fire.2", d="fire.0"),
        "Twin pendulum: one gold chain splitting into two rods, a cold blue bob and a warm red bob swung apart."))
    return out


# =================================================================================================== relics
def relics():
    out = []
    out.append(Icon("relic/builds/echo_keeper_relic", pad([
        "................",
        ".......tt.......",
        "......GGGg......",
        ".....GgggdD.....",
        "....GGg..ddD....",
        "....Gg....dD....",
        "....Gg....dD....",
        "...GGg....ddD...",
        "...Gg......dD...",
        "..GGgggggggddD..",
        "..TTTTTTTTTTTu..",
        "................",
        "...w.......w....",
    ]), dict(G="bronze.3", g="bronze.2", d="bronze.1", D="bronze.0", T="set.2", u="set.1", t="set.3", w="set.3"),
        "Echo keeper empty bell: a hollow bronze bell with no clapper (open inside), teal lip band; faint teal\n"
        "echoes below.", noline="w"))
    out.append(Icon("relic/builds/edge_tempo_relic", pad([
        "................",
        "................",
        "................",
        "...........y....",
        "....11111111.y..",
        "...111111112....",
        "..222222222233..",
        "..222222222233..",
        "..ttttttttttuu..",
        "..444444444455..",
        "..444444444455..",
        "..444444444455..",
    ]), {"1": "steel.3", "2": "physical.0", "3": "steel.2", "4": "steel.1", "5": "steel.0", "t": "set.3",
         "u": "set.2", "y": "set.3"},
        "Edge-tempo whetstone: a two-grit combination stone (pale fine half over a dark coarse half) bound by a\n"
        "teal cord, a teal spark above.", noline="y"))
    out.append(Icon("relic/builds/pilgrim_chord_relic", pad([
        "......ggg.......",
        ".....g...g......",
        "....gt...tg.....",
        "....g.....g.....",
        "....gt...tg.....",
        ".....g...g......",
        "......gkg.......",
        ".......k........",
        ".......k........",
        ".......k........",
        ".......k........",
        ".......k........",
        ".......k........",
        ".......K........",
    ]), dict(g="gold.3", t="set.3", k="wood.3", K="wood.1"),
        "Pilgrim chord staff bell: the head of a pilgrim staff, a brass loop with four teal jingles threaded on it."))
    out.append(Icon("relic/builds/mw_clockwork_finch", pad([
        "................",
        "................",
        ".......GGg......",
        "......GwkgG.....",
        "....bbGggg......",
        ".....GGgggd.....",
        "...GGGgggddd....",
        "..GgggggdddD....",
        "...ggrrgddD.....",
        "....gr.rdD.SS...",
        ".....dDDD..sS...",
        "......s.s...S...",
        ".....ss.ss......",
    ]), dict(G="bronze.3", g="bronze.2", d="bronze.1", D="bronze.0", w="physical.2", k="ink.0", b="gold.4",
             r="rust.2", S="steel.3", s="steel.1"),
        "Clockwork finch: a brass toy finch (gold beak, bright eye), rust-red gear in its belly, steel winding\n"
        "key at its tail, wire feet."))
    out.append(Icon("relic/builds/mw_bell_charm", pad([
        "................",
        ".......aa.......",
        "......a..a......",
        ".......aa.......",
        "......GGg.......",
        ".....GGggd......",
        ".....GgggdG.....",
        "....GGggddDg....",
        "....GggkkdD.....",
        "...GGgggddDDg...",
        "....GgdgddD.....",
        "....g..gdD.d....",
        ".........d......",
    ]), dict(a="gold.3", G="bronze.3", g="bronze.2", d="bronze.1", D="bronze.0", k="ink.1"),
        "Bell-metal charm: a lump of spilled bell bronze roughly bell-shaped, with drips running off its rim,\n"
        "hung from a little gold loop."))
    out.append(Icon("relic/builds/mw_tempered_whetstone", pad([
        "................",
        "...........c....",
        "..........c.c...",
        "...........c....",
        ".......1122.....",
        ".....112222.....",
        "...11222233.....",
        "..1222223333....",
        "..22223333344...",
        "...233334444....",
        ".....3444.......",
    ]), {"1": "mp.3", "2": "mp.2", "3": "mp.1", "4": "mp.0", "c": "cyan.5"},
        "Tempered whetstone: a blue-steel whetstone with a blue spark cross flying off its tip.", noline="c"))
    return out


# =================================================================================================== gui
def attributes():
    """Resonance attribute seats (AttributeMenu): one bold emblem per element, plus the five-facet gem of the button."""
    A = [
        ("fire", dict(a="fire.0", b="fire.1", c="fire.2", w="holy.2"), "a broad flame, pale at the heart", [
            "................",
            "........a.......",
            ".......ab.......",
            "......abb...a...",
            ".....abbb...ab..",
            "..a..abbba.abb..",
            "..ba.abbbbabbb..",
            "..bbabbcbbbbba..",
            "..abbbbccbbbba..",
            "..abbbccccbbba..",
            "..abbccwwccbba..",
            "...abccwwwcba...",
            "...aabcwwcbaa...",
            ".....aabbaa.....",
            "................",
        ]),
        ("frost", dict(a="frost.0", b="frost.1", w="frost.2"), "a six-armed snow crystal", [
            "................",
            ".......bb.......",
            ".....b.ww.b.....",
            "..b...bwwb...b..",
            "..bb...ww...bb..",
            "...wwb.ww.bww...",
            ".....wwwwww.....",
            "......wbbw......",
            "......wbbw......",
            ".....wwwwww.....",
            "...wwb.ww.bww...",
            "..ab...ww...ba..",
            "..a...awwa...a..",
            ".....a.bb.a.....",
            ".......aa.......",
        ]),
        ("lightning", dict(a="lightning.0", b="lightning.1", w="lightning.2"), "a forked bolt", [
            "................",
            ".......wwbb.....",
            "......wwbb......",
            ".....wwbb.......",
            "....wwbb........",
            "...wwbbbbbb.....",
            "...wbbbbbba.....",
            ".......bba......",
            "......wbba......",
            ".....wbba..b....",
            ".....bba..bb....",
            "....wba...ba....",
            "....ba...ba.....",
            "...ba....a......",
            "...a............",
        ]),
        ("void", dict(a="void.0", b="void.1", w="void.2", d="vio.0", e="vio.1"), "a dark eye inside a torn violet ring", [
            "................",
            ".....bbbbb......",
            "...bbwwwbbba....",
            "..bbw....aabb...",
            "..bw..ee...ab...",
            ".bb..edde...aa..",
            ".bw.eddwde..aa..",
            ".bb.eddwde..aa..",
            ".bb.edwwde..ba..",
            ".ab..eddde.bba..",
            "..ab..eee..ba...",
            "..aab.....ba....",
            "...aabb.bba...b.",
            ".....aaaa....b..",
            "................",
        ]),
        ("holy", dict(a="holy.0", b="holy.1", w="holy.2", g="gold.4"), "a rayed sun disc", [
            ".......bb.......",
            ".......bb.......",
            "..b....ww....b..",
            "...b........b...",
            ".....gbbbbg.....",
            "....gbwwwwbg....",
            "....bwwwwwba....",
            "bbw.bwwwwwba.wbb",
            "aaw.bwwwwbba.waa",
            "....bwwwbbba....",
            "....gbbbbbag....",
            ".....gaaaag.....",
            "...a........a...",
            "..a....ww....a..",
            ".......aa.......",
            ".......aa.......",
        ]),
        ("physical", dict(w="steel.3", s="steel.2", t="steel.1", g="gold.4", G="gold.2", h="leather.2", r="hp.2"),
         "a plain blade over a slash of red", [
            "................",
            "............ww..",
            "...........wws..",
            "..r.......wws...",
            "...rr....wws....",
            "....rr..wws.....",
            ".....rrwws......",
            "......wwsr......",
            "...g.wws.rr.....",
            "...ggws...rr....",
            "....ggt....rr...",
            "...hGgg.....r...",
            "..hh..gg........",
            ".gh.............",
            ".gg.............",
        ]),
        ("open", dict(f="fire.1", i="frost.1", l="lightning.1", v="void.1", h="holy.1", w="physical.2", F="fire.0",
                      I="frost.0", L="lightning.0", V="void.0"),
         "a cut gem with one facet per element (nothing chosen yet)", [
            "................",
            ".......ff.......",
            "......ffff......",
            ".....ffffFF.....",
            "....iffffFFl....",
            "...iiiffFFlll...",
            "..iiiiiwwlllll..",
            "..iiiiwwwwlllL..",
            "..IiiivwwhlllL..",
            "...IivvvhhhlL...",
            "...IvvvvhhhhL...",
            "....vvvvhhhh....",
            ".....VvvhhL.....",
            "......VvhL......",
            ".......VL.......",
        ]),
    ]
    return [Icon("gui/attribute/" + n, pad(r), k, "Resonance attribute: " + d + ".") for n, k, d, r in A]


def gui():
    out = []
    out.append(Icon("gui/engrave/element", pad([
        "................",
        ".......f........",
        "......fF........",
        ".....fFY........",
        "....fFYY..i.....",
        "....FYYH.iI.....",
        "...fFYHHiIIi....",
        "...FYYHHIIji....",
        "...FYHHwIjji....",
        "...fFYHwIjji....",
        "....FYYwIjji....",
        "....fFYwjjI.....",
        ".....fFwjI......",
        "......fwi.......",
    ]), dict(f="fire.0", F="fire.1", Y="fire.2", H="holy.2", w="physical.2", i="frost.0", I="frost.1", j="frost.2"),
        "Element engraving badge: a flame and an ice shard grown together along a white seam."))
    out.append(Icon("gui/engrave/form", pad([
        "................",
        "................",
        "................",
        "................",
        "............b...",
        "............b...",
        ".aa...e...b.b.b.",
        "aWWa..ee...bWb..",
        "aWsaeeeee.bbsbbb",
        "aWWa..ee...bWb..",
        ".aa...e...b.b.b.",
        "............b...",
        "............b...",
    ]), dict(a="cyan.2", W="cyan.4", s="cyan.5", e="gold.4", b="cyan.4"),
        "Form engraving badge: a round orb, a gold arrow, and the same orb burst into rays (a skill changing\n"
        "shape).", noline="b"))
    out.append(Icon("gui/engrave/extra", pad([
        "................",
        "......GG........",
        "......Gg........",
        "......Gg........",
        "..GGGGGggggg....",
        "..Gggggggggd....",
        "......Gd....y...",
        "......Gd...yYy..",
        "......dd....y...",
        "................",
    ]), dict(G="gold.5", g="gold.4", d="gold.2", y="cyan.5", Y="physical.2"),
        "Extra engraving badge: a gold plus sign with a small cyan spark at its lower right.", noline="yY"))
    out.append(Icon("gui/engrave/clear", pad([
        "................",
        "..........ww....",
        ".........wWWs...",
        "........wWWs....",
        ".......wWWs.....",
        "......kWWs......",
        ".....kkks.......",
        "..h.kkk.....h...",
        "...hkk.....h....",
        "....h.....h.....",
        ".....h...h......",
        "......h.h.......",
        ".......h........",
        "......h.h.......",
        ".....h...h......",
    ]), dict(w="steel.3", W="steel.2", s="steel.1", k="wood.2", h="hp.2"),
        "Clear engraving: a chisel laid diagonally over a red cross (take the engraving out)."))
    out += attributes()
    out.append(Icon("gui/cross_socket", pad([
        "................",
        "...aaaa.........",
        "..a....a........",
        ".a......a.......",
        ".a...bbbbab.....",
        ".a..b...a..b....",
        ".a.b....a...b...",
        "..ab...a....b...",
        "...bbaa.....b...",
        "...b........b...",
        "....b......b....",
        ".....bbbbbb.....",
    ]), dict(a="gold.4", b="vio.4"),
        "Resonance crossing socket: a gold ring and a violet ring interlocked (my class and a borrowed one)."))
    return out


# =================================================================================================== summons
def summons():
    out = []
    out.append(Icon("fx/summon/echo_arrow", pad([
        "................",
        "............wW..",
        "...........wWW..",
        "..........cWWc..",
        ".........cWc....",
        "........cWc.....",
        ".......cWc......",
        "......cWc.......",
        ".....cWc........",
        "...aacc.........",
        "..aaac..........",
        "..aa.a..........",
        "..a.............",
    ]), dict(w="physical.2", W="cyan.5", c="cyan.3@200", a="cyan.4@170"),
        "Echo arrow: a ghostly cyan arrow flying up-right, white-hot head, translucent fletching.", noline="ca"))
    out.append(Icon("fx/summon/snow_fan", pad([
        "................",
        "......w..w......",
        "...w.aWbaWb.w...",
        "....aWWbWWbb....",
        "..waWWbbWbbbw...",
        "...aWbbWWbbb....",
        "....aWbWbbb.....",
        ".....aWWbb......",
        "......abb.......",
        ".......k........",
        ".......k........",
    ]), dict(w="physical.2", W="frost.2", b="frost.1", a="frost.0", k="cyan.2"),
        "Snow fan: a small open fan of packed snow ribs with snowflake specks, floating handle-down.", noline="w"))
    out.append(Icon("fx/summon/echo_wisp", pad([
        "................",
        "......aaa.......",
        ".....aWWWa......",
        "....aWwwWWa.....",
        "....aWwWWWa.....",
        "....aWWWWba.....",
        ".....aWWba......",
        "......abba......",
        ".......ab.a.....",
        "........ab......",
        ".........a.a....",
        "..........a.....",
    ]), dict(a="cyan.3@190", W="cyan.4", w="physical.2", b="cyan.3"),
        "Echo wisp: a teardrop of cyan light with a white core and a curling tail.", noline="a"))
    out.append(Icon("fx/summon/bell_spirit", pad([
        "......l.l.......",
        ".....l...l......",
        "...l...GG..l....",
        "......GGgg......",
        ".....GGggd......",
        ".....GgggdD.....",
        "....GGgggddD....",
        "....HHHHHHHD....",
        ".......dd.......",
        "...l........l...",
        ".....l....l.....",
    ]), dict(G="holy.2", g="gold.4", d="gold.3", D="gold.2", H="holy.1", l="holy.2@170"),
        "Bell spirit: a small glowing golden bell with arcs of sound rippling around it.", noline="l"))
    out.append(Icon("fx/summon/clockwork_finch", pad([
        "................",
        "................",
        ".......GGg......",
        "......GwkgGb....",
        "......Gggg......",
        "..WW.GGgggd.....",
        "...WWWgggddd....",
        "....WGgggddD....",
        ".....ggrgddD.SS.",
        "......gddD..sS..",
        "........DD...S..",
    ]), dict(G="bronze.3", g="bronze.2", d="bronze.1", D="bronze.0", w="physical.2", k="ink.0", b="gold.4",
             r="rust.2", S="steel.3", s="steel.1", W="steel.3"),
        "Clockwork finch in flight: the brass toy bird with a steel wing raised and its winding key spinning."))
    return out


# =================================================================================================== element orbs
ORB = [
    "................",
    "......5555......",
    "....55444455....",
    "...5443333445...",
    "...4332222334...",
    "..543211122345..",
    "..432110012345..",
    "..432100012345..",
    "..432211122345..",
    "..543222223345..",
    "...4333333445...",
    "...5444444455...",
    "....55555555....",
    "......5555......",
]


def orbs():
    out = []
    for el, outer in (("physical", "steel.2"), ("fire", "fire.0"), ("frost", "frost.0"), ("lightning", "lightning.0"),
                      ("void", "vio.2"), ("holy", "holy.0")):
        k = {"0": "physical.2" if el != "void" else "void.2", "1": f"{el}.2", "2": f"{el}.1", "3": f"{el}.0",
             "4": f"{el}.0@190", "5": outer + "@110"}
        if el == "physical":
            k.update({"1": "physical.1", "2": "physical.0", "3": "steel.2", "4": "steel.2@190"})
        out.append(Icon("fx/element/" + el, pad(ORB), k,
                        f"{el} orb: camera-facing glowing ball for projectiles after an element engraving; white core\n"
                        "low-left of centre, translucent rim.", noline="45"))
    return out


# =================================================================================================== assembly
def all_icons():
    return rubbings() + mythics() + rings() + amulets() + relics() + gui() + summons() + orbs()


def write(icons):
    if SPRITES.exists():
        shutil.rmtree(SPRITES)
    SPRITES.mkdir(parents=True, exist_ok=True)
    lines = [
        "# Build diversity art (docs/modules/diversity_builds.md): rubbings, mythic relics, legendary accessories,",
        "# accessory sets, masterworks, engraving menu icons, summon sprites, element orbs. Sprites:",
        "# resourcepack/sprites/item/builds/ (authored with tools/pack/art/builds_icons.py; edit there and re-run).",
        "defaults: {type: generated}",
        "items:",
    ]
    for ic in icons:
        name = ic.id.replace("/", "_")
        (SPRITES / f"{name}.yml").write_text(ic.yaml().replace("misc_items.py (hand-drawn rows)", "builds_icons.py"),
                                             encoding="utf-8")
        lines.append(f"  {ic.id}: {{texture: {{sprite: item/builds/{name}}}}}")
    ITEMS.write_text("\n".join(lines) + "\n", encoding="utf-8")


def preview(icons):
    from PIL import Image, ImageDraw
    from rpack.palette import Palette
    pal = Palette(ROOT / "resourcepack" / "palette.yml")
    k = 5
    cell = 16 * k + 12
    groups = [("rubbings", "material/builds/"), ("mythic relics", "relic/builds/mythic_"),
              ("accessories", "accessory/builds/"), ("relics", "relic/builds/"), ("menu", "gui/"),
              ("summons", "fx/summon/"), ("element orbs", "fx/element/")]
    rows = []
    used = set()
    for name, pre in groups:
        ids = [ic for ic in icons if ic.id.startswith(pre) and ic.id not in used]
        used.update(ic.id for ic in ids)
        for i in range(0, len(ids), 10):
            rows.append((name if i == 0 else "", ids[i:i + 10]))
    W = 150 + 10 * cell
    H = len(rows) * (cell + 4) + 16
    S = Image.new("RGBA", (W, H), (20, 18, 20, 255))
    d = ImageDraw.Draw(S)
    WELL = (36, 29, 25, 255)
    for r, (name, ids) in enumerate(rows):
        y = 8 + r * (cell + 4)
        d.text((8, y + cell // 2 - 6), name, fill=(230, 220, 200, 255))
        for n, ic in enumerate(ids):
            x = 150 + n * cell
            S.paste(WELL, (x - 2, y - 2, x + 16 * k + 2, y + 16 * k + 2))
            S.alpha_composite(misc_items.render(ic, pal).resize((16 * k, 16 * k), Image.NEAREST), (x, y))
    SHEET.parent.mkdir(parents=True, exist_ok=True)
    S.save(SHEET)
    print("preview ->", SHEET.relative_to(ROOT))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview", action="store_true")
    a = ap.parse_args()
    icons = all_icons()
    for ic in icons:
        ic.pixels()
    if not a.preview:
        write(icons)
        print(f"wrote {len(icons)} sprites -> {ITEMS.relative_to(ROOT)}")
    preview(icons)


if __name__ == "__main__":
    main()
