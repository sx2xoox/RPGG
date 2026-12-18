#!/usr/bin/env python3
"""Adventure module 2D icons (docs/modules/diversity_world.md §10): variant trophies, treasure maps and the
모험 수첩 menu icons.

    python3 tools/pack/art/adventure_icons.py            # sprites + resourcepack/items/adventure_icons.yml + previews
    python3 tools/pack/art/adventure_icons.py --preview  # previews only

Same drawing language as the misc-items and progression batches (tools/pack/art/misc_items.py): 16x16 rows of
role letters with a per-icon key map, 1 px ink.1 outline added automatically (4-neighbour; '*' forces an
outline pixel, '_' keeps a pixel empty, keys in ``noline`` never spawn an outline), light from the top-left,
ramps written lit -> dark.

    material/adventure/<id>          21 variant trophies (one per monster variant, content/items/adventure.yml)
    scroll/treasure_map_<zone>       7 treasure maps; one rolled parchment family, each zone with its own seal,
                                     cord and the mark its owner left on it (flour hand, tree numbers, water drops,
                                     frost ripples, ink bleed, mine arrows, bell plan)
    gui/adventure/*                  journal tabs (+ _on with the gold border), event kinds, puzzle kinds,
                                     variant kinds, unknown entry, journal summary, treasure how-to

Sprites: resourcepack/sprites/item/adventure/.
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
from progression_icons import bright_rim  # noqa: E402

SPRITES = ROOT / "resourcepack" / "sprites" / "item" / "adventure"
ITEMS = ROOT / "resourcepack" / "items" / "adventure_icons.yml"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "adventure"


class Icon(misc_items.Icon):
    @property
    def sprite(self):
        return "item/adventure/" + self.id.replace("/", "_")


def pad(rows):
    rows = list(rows) + ["................"] * (16 - len(rows))
    out = []
    for r in rows:
        assert len(r) <= 16, r
        out.append(r.ljust(16, "."))
    assert len(out) == 16, len(out)
    return out


# ------------------------------------------------------------------------------------------- shared ramps
GOLD = dict(G="gold.5", g="gold.4", d="gold.3", D="gold.2")
STEEL = dict(W="steel.3", S="steel.2", s="steel.1")
PARCH = dict(P="parch.5", p="parch.4", q="parch.3", Q="parch.2")


# =================================================================================================== trophies
def trophies():
    t = []

    def add(mid, rows, keys, note, noline=""):
        t.append(Icon("material/adventure/" + mid, pad(rows), keys, note, noline=noline))

    add("white_rat_whisker", [
        "................",
        "..a.........a...",
        "...a.......a....",
        "...ba.....ab....",
        "....ba...ab.....",
        "..a..ba.ab..a...",
        "...a..bab..a....",
        "....ba.b..ab....",
        "......bab.......",
        ".....tTTt.......",
        ".....tTTt.......",
        "......bb........",
        ".....b..b.......",
        "....b....b......",
        "...b......b.....",
        "................",
    ], dict(a="parch.5", b="parch.3", T="hp.2", t="hp.1"),
        "White rat whiskers: a fan of long pale whiskers bound with a red thread, curling ends.", noline="ab")

    add("gilded_bristle", [
        "................",
        ".....G..G.......",
        "...G.Gg.Gg.G....",
        "...GgGgGgGgG....",
        "....gGgGgGgg....",
        "....GgGgGgGd....",
        "....gGgGgGgd....",
        "....dgdgdgdd....",
        "....dddddddD....",
        ".....DDDDDD.....",
        "....wwwwwwww....",
        "....WwwwwwwV....",
        ".....wVVVVV.....",
        "................",
    ], dict(GOLD, w="wood.3", W="wood.3", V="wood.1"),
        "Gilded bristles: a stiff tuft of golden boar bristle, bound in a wooden brush ferrule.")

    add("duelist_glove", [
        "................",
        "......L.........",
        "....L.Ll.L......",
        "....LlLlLl......",
        "....LlLlLl.L....",
        "....LlLlLlLl....",
        "....LllllllL....",
        "....Llllllll....",
        "....lllllllm....",
        ".....lllllmm....",
        ".....cCCCCcm....",
        ".....CGCCGCm....",
        ".....cCCCCcc....",
        "......cccc......",
    ], dict(L="leather.3", l="leather.2", m="leather.1", C="cloth.2", c="cloth.1", G="gold.4"),
        "Duelist's single glove: a worn tan left-hand glove, crimson cuff with two gold studs.")

    add("soot_collar", [
        "................",
        "....LLLLLLL.....",
        "...Ll.....lL....",
        "..Ll.......lL...",
        "..L.........m...",
        "..L.........m...",
        "..l.........m...",
        "..lm.......mm...",
        "...lm.....mm....",
        "....lmmGgmm.....",
        "......GgdD......",
        ".....kkkkkk.....",
        ".....kSssSk.....",
        ".....kssssk.....",
        "......kkkk......",
    ], dict(L="leather.3", l="leather.2", m="leather.1", G="gold.5", g="gold.4", d="gold.3", D="gold.2",
             k="ash.2", S="ash.4", s="ash.3"),
        "Sooty collar: a leather dog collar with a brass buckle and a charcoal-smudged tin tag.")

    add("verdigris_lump", [
        "................",
        "................",
        "......VVv.......",
        "....VVVvvvC.....",
        "...VVvvvvCCc....",
        "..VVvVvvCCcc....",
        "..VvvvCvCccr....",
        "..vvVvCCcccr....",
        "..vvvCCcrcrr....",
        "...vCCcccrrr....",
        "...CCcrcrrr.....",
        "....crrrrr......",
        "......rr........",
    ], dict(V="xp.3", v="cyan.4", C="cyan.3", c="cyan.2", r="rust.2"),
        "Verdigris lump: a knobbly mass of blue-green copper crust with rusty copper showing underneath.")

    add("notched_axehead", [
        "................",
        "...WW...........",
        "..WWSW..........",
        ".WSSSSW.........",
        ".WS.SSSW........",
        "..WSSSSSWs......",
        "...WSSSSSkks....",
        "....SSSSSkkks...",
        "...W.SSSSkkks...",
        "..WSSSSSSskks...",
        ".WSS.SSs..ss....",
        ".WSSSSs.........",
        "..WsSs..........",
        "...ss...........",
    ], dict(W="steel.3", S="steel.2", s="steel.1", k="wood.1"),
        "Notched axe-head: a bearded iron axe head, two chips knocked out of the edge, the stub of the haft in the eye.")

    add("spotted_hide", [
        "................",
        "...1.......1....",
        "...12.....12....",
        "....1222222.....",
        "..1122k2222233..",
        "...12222k22233..",
        "...1k222222k23..",
        "...1222k222233..",
        "...122222k2233..",
        "...1k22222k233..",
        "..112222k22233..",
        "...2.222k333.3..",
        "......3.33......",
        "................",
    ], {"1": "parch.4", "2": "parch.3", "3": "parch.2", "k": "leather.1"},
        "Spotted hide: a stretched sandy jackal hide covered in dark brown spots.")

    add("dusk_carapace", [
        "................",
        "......FFFF......",
        "....FFffffF.....",
        "...FfffVfffr....",
        "..Fff.vV.fffr...",
        "..ffffvVvfffr...",
        "..Ffff.v.fffr...",
        "..ffffffffffr...",
        "..frrffffffrr...",
        "...frrrrrrrr....",
        "....frr..rr.....",
        "................",
    ], dict(F="fire.2", f="fire.1", r="fire.0", V="vio.4", v="vio.3"),
        "Dusk carapace: an orange scorpion back-plate with a violet dusk eye in the middle.")

    add("bottomless_flask", [
        "................",
        "......kkk.......",
        "......WSs.......",
        ".....LLLLL......",
        "....LllllmL.....",
        "...LlWWWWSml....",
        "...lWSSSSSsm....",
        "...lWSccCSsm....",
        "...lWSCcCSsm....",
        "...lWSSSSSsm....",
        "...lmSsssssm....",
        "....mmsssmm.....",
        ".....mmmmm......",
    ], dict(k="wood.2", L="leather.3", l="leather.2", m="leather.1", W="steel.3", S="steel.2", s="steel.1",
            C="cyan.4", c="cyan.3"),
        "Bottomless flask: a round steel canteen in a leather sling, wooden stopper, a blue water mark on its face.")

    add("black_wolf_fang", [
        "................",
        ".....kk.........",
        "....kKKk........",
        "....KKkkk.......",
        "....KKkkk.......",
        ".....Kkkkb......",
        ".....Kkkkb......",
        "......Kkkb......",
        "......Kkbb......",
        ".......Kkb......",
        ".......Kkb......",
        "........kb......",
        "........b.......",
    ], dict(K="ink.5", k="ink.3", b="ink.2"),
        "Black wolf fang: a long curved fang, black from root to tip, a sheen along the lit edge.")

    add("screaming_horn", [
        "................",
        "..........HH....",
        ".........Hhh....",
        "........Hhh.....",
        ".......Hhhm.....",
        "......Hhhm..H...",
        ".....Hhhm..Hh...",
        "....Hhhm..Hhm...",
        "....HhhmHHhm....",
        "...Hhhh_hhm.....",
        "...Hhhhhhm......",
        "...hhhhmm.......",
        "....mmmm........",
    ], dict(H="ash.4", h="ash.3", m="ash.2"),
        "Screaming horn: a ridged goat horn split in two along its length, two tips curling apart.")

    add("grizzled_claw", [
        "................",
        "......W.........",
        ".....Ww.........",
        "....Www.........",
        "....Wwwg........",
        "....Wwwg..W.....",
        "....wwgg.Wwg....",
        ".....wgg.Wwg....",
        "....LLLLLLwgg...",
        "...LlllllllL....",
        "...lllllllll....",
        "....mmmmmmm.....",
    ], dict(W="parch.5", w="parch.4", g="parch.2", L="leather.3", l="leather.2", m="leather.1"),
        "Grizzled claw: two blunt old bear claws, greyed white, still set in a scrap of brown pad.")

    add("pale_toad_skin", [
        "................",
        "...1........1...",
        "...12......12...",
        "....122222211...",
        "....1g22g2223...",
        "...112222222333.",
        "...12222222233..",
        "...122g2222g23..",
        "...12222222233..",
        "....122g222233..",
        "...1122222223333",
        "...1..2.2.3...3.",
        "................",
    ], {"1": "parch.5", "2": "parch.4", "3": "parch.3", "g": "xp.1"},
        "Pale toad skin: a thin creamy hide with small green warts, the four legs splayed.")

    add("scarlet_plume", [
        "................",
        "...........HH...",
        "..........HHh...",
        ".........HHhh...",
        "........HHhhr...",
        ".......HHhhr....",
        "......HHhhr.....",
        ".....HHhhr......",
        "....HHhhr.......",
        "....Hhhr........",
        "...Hhhr.........",
        "...hrr..........",
        "..qq............",
        ".q..............",
    ], dict(H="hp.3", h="hp.2", r="hp.1", q="parch.3"),
        "Scarlet plume: a long red crest feather on the diagonal, cream quill.")

    add("boiling_drop", [
        "................",
        "........Y.......",
        ".......YF.......",
        "......YFFf......",
        ".....YFFFff.....",
        "....YFYFFfff....",
        "...YFYYFFfffr...",
        "...FFYFFFfffr...",
        "...FFFFFFffrr...",
        "...FFFFFfffrr...",
        "....FFfffffr....",
        ".....frrrrr.....",
        "..b...........b.",
        "...b.b....b.b...",
    ], dict(Y="fire.2", F="fire.1", f="fire.0", r="rust.1", b="fire.2"),
        "Boiling drop: a fat drop of glowing amber oil, little bubbles spitting off its sides.", noline="b")

    add("clear_core", [
        "................",
        ".....AAAAA......",
        "....AwW...A.....",
        "...AwW.....A....",
        "...AW...c..a....",
        "...A...cCc.a....",
        "...A....c..a....",
        "...A.......a....",
        "....a.....a.....",
        ".....aaaaa......",
        "................",
    ], dict(A="frost.2", a="frost.0", W="parch.5", w="frost.2", c="frost.1", C="frost.0"),
        "Clear core: a glassy slime core, a highlight at the top-left and an upside-down speck inside.")

    add("pale_tusk", [
        "................",
        "............TT..",
        "...........Ttt..",
        "..........Tttg..",
        ".........Tttg...",
        "........Tttg....",
        ".......Tttg.....",
        "......Tttg......",
        ".....Tttg.......",
        "....LTtg........",
        "...Llltg........",
        "...lllm.........",
        "....mm..........",
    ], dict(T="parch.5", t="parch.4", g="parch.2", L="leather.3", l="leather.2", m="leather.1"),
        "Pale tusk: a long white boar tusk from a leather-wrapped root, curving up and to the right.")

    add("foreman_whistle", [
        "................",
        ".k..............",
        "..k.............",
        "...k............",
        "....k...........",
        ".....kRRRRRR....",
        ".....RrrrrrRr...",
        "....rRrrr.rrrr..",
        "....rRrrr.rrrr..",
        ".....rrrrrrrr...",
        "......rrrrrrr...",
        "........DD......",
    ], dict(k="steel.2", R="rust.3", r="rust.2", D="rust.1"),
        "Foreman's whistle: a pea whistle eaten by rust, a short chain running off to the top-left.")

    add("cooled_bell_shard", [
        "................",
        ".....CCCC.......",
        "....CccccC......",
        "....ccdcccc.....",
        "...Cccdcccce....",
        "...cccdccccee...",
        "...ccccdccee....",
        "....cccccee.....",
        "....ecceee......",
        ".....eee........",
        "................",
    ], dict(C="cyan.4", c="cyan.3", d="cyan.5", e="cyan.2"),
        "Cooled bell shard: a curved fragment of bronze bell gone blue-green, a pale crack along its face.")

    add("mossy_wing", [
        "................",
        "...........AA...",
        "..........AAa...",
        ".........AAaa...",
        "....M...AAaaa...",
        "...MmM.AAaaaa...",
        "...mMmAAaaaa....",
        "....MAAaaaaa....",
        "...MAAaaaaaa....",
        "..MmAaaaaaa.....",
        "..mmaaaaaa......",
        "...aaaaa........",
    ], dict(A="ash.4", a="ash.3", M="xp.2", m="xp.1"),
        "Mossy wing: the tip of a stone gargoyle wing, carved feathers, a clump of living moss at the root.")

    add("penance_cord", [
        "................",
        ".....cCCc.......",
        "....c....c......",
        "...C......C.....",
        "...K......c.....",
        "...C......K.....",
        "...c......C.....",
        "...K......c.....",
        "....c....K......",
        ".....cKCc.......",
        "......C.........",
        "......K.........",
        "......c.........",
        ".....K.k........",
        ".....c..........",
    ], dict(C="cloth.3", c="cloth.2", K="cloth.1", k="cloth.2"),
        "Penance cord: a loop of red cord thick with knots, one loose end trailing with an undone knot.", noline="")
    return t


# ================================================================================================ treasure maps
MAP_BASE = [
    "................",
    "..cRRRRRRRRRRc..",
    "..RPPPPPPPPPPq..",
    "..rPPPPPPPPPpq..",
    "...PPPPPPPPPpq..",
    "...PPPPPPPPPpq..",
    "...PPPPPPPPPpq..",
    "...PPPPPPPPPpq..",
    "...PPPPPPPPPpq..",
    "...PPPPPPPPPpq..",
    "...ppppppppppq..",
    "..cRRRRRRRRRRc..",
    "..rrrrrrrrrrrr..",
    "................",
]


def map_icon(zone, marks, keys, note):
    rows = [list(r) for r in MAP_BASE]
    for y, r in enumerate(marks):
        for x, ch in enumerate(r):
            if ch != "." and 0 <= y < 16 and 0 <= x < 16:
                rows[y][x] = ch
    k = dict(P="parch.5", p="parch.4", q="parch.3", R="parch.3", r="parch.2", c="parch.1",
             x="hp.1", X="hp.2")
    k.update(keys)
    return Icon("scroll/treasure_map_" + zone, pad(["".join(r) for r in rows]), k, note)


def maps():
    out = []
    out.append(map_icon("fields", [
        "",
        "",
        "",
        "....hh..........",
        "...hhhh....g....",
        "...hhhh...ggg...",
        "...hhh.....l....",
        ".......l.l.l....",
        "......l....xX...",
        "....l......Xx...",
        "",
        "....s...........",
        "...sSs..........",
    ], dict(h="parch.4", g="xp.2", l="parch.2", s="xp.2", S="xp.3"),
        "Fields treasure map: rolled parchment, a floury handprint at the corner, a tree, a dotted path to a red X,\n"
        "a green wax seal on the lower roll."))
    out.append(map_icon("rustwood", [
        "",
        "",
        "",
        "....t...t.......",
        "...ttt.ttt..t...",
        "....w...w..ttt..",
        "....1...2...w...",
        "............3...",
        "......l.l.......",
        "....xX....l.....",
        "....Xx..........",
        "...........s....",
        "..........sSs...",
    ], dict(t="xp.1", w="wood.1", l="parch.2", s="rust.2", S="rust.3", **{"1": "ink.3", "2": "ink.3", "3": "ink.3"}),
        "Rustwood treasure map: numbered pines, a red X in the clearing, a rust-brown wax seal."))
    out.append(map_icon("dunes", [
        "",
        "..cBBBBBBBBBBc..",
        "",
        "",
        "....dd....w.....",
        "...dddd..wW.....",
        "..dd..dd........",
        "........dd...xX.",
        "...w...dddd..Xx.",
        "..wW..dd..dd....",
        "",
        "..cBBBBBBBBBBc..",
        "..bbbbbbbbbbbb..",
    ], dict(B="leather.3", b="leather.2", d="parch.3", w="mp.2", W="mp.3", P="parch.4", p="parch.3"),
        "Dunes treasure map: camel-leather rolls, dune curves, blue water drops at the oases, a red X past the\n"
        "last dune."))
    out.append(map_icon("tundra", [
        "",
        "",
        "",
        "....f.f.f.f.....",
        "...f.f.f.f.f....",
        "",
        "....m...........",
        "...mmm.....xX...",
        "..mmmmm....Xx...",
        "",
        "...f.f.f.f.f....",
        "...........s....",
        "..........sSs...",
    ], dict(f="frost.0", m="steel.2", s="mp.1", S="mp.2"),
        "Tundra treasure map: paper puckered by frost into blue ripples, a grey mountain, a red X, navy seal."))
    out.append(map_icon("mire", [
        "",
        "",
        "",
        "...kk...........",
        "..kKKk.....xX...",
        "..kKk......Xx...",
        "...k....l.......",
        ".....l.l........",
        "...g............",
        "..ggg...w.w.w...",
        ".........w.w....",
        "...s............",
        "..sSs...........",
    ], dict(k="ink.4", K="ink.5", l="parch.2", g="xp.1", w="mp.1", s="ash.2", S="ash.3"),
        "Mire treasure map: an ink bleed at the corner, reeds and water lines, a red X, an ash-grey seal."))
    out.append(map_icon("deep", [
        "",
        "",
        "",
        "...a......a.....",
        "...aaa....a.....",
        "...a....aaa.....",
        "...a....a.......",
        "...aaaaaa.......",
        "........a...xX..",
        "........aaaaXx..",
        "",
        "...........s....",
        "..........sSs...",
    ], dict(a="ink.3", s="steel.1", S="steel.2", P="parch.4", p="parch.3"),
        "Deep treasure map: greyer paper, mine tunnels drawn as hard lines, a red X at a dead end, an iron seal."))
    out.append(map_icon("belfry", [
        "",
        "",
        "",
        "......vv........",
        ".....vVVv.......",
        ".....vVVv...xX..",
        "....vVVVVv..Xx..",
        "....vvvvvv......",
        ".......v........",
        "...v.v...v.v....",
        "",
        "....s...........",
        "...sSs..........",
    ], dict(v="vio.2", V="vio.3", s="gold.3", S="gold.4"),
        "Belfry treasure map: a violet bell plan on the back of a tower drawing, a red X, a gold seal."))
    return out


# ===================================================================================================== gui icons
def gui():
    out = []

    def add(mid, rows, keys, note, noline=""):
        out.append(Icon("gui/adventure/" + mid, pad(rows), keys, note, noline=noline))

    # ------------------------------------------------------------------------- tabs
    add("tab_events", [
        "................",
        ".......Y........",
        "......YyY.......",
        ".......c........",
        "......cCc.......",
        ".....cCCCc......",
        ".....CCCCc......",
        "....cCCvCCc.....",
        "....CCCvCCc.....",
        "...cCCCCCCCc....",
        "...CCCCCCCCe....",
        "..aaaaaaaaaaa...",
        "..aAAAAAAAAAa...",
        "...aaaaaaaaa....",
    ], dict(Y="holy.2", y="holy.1", C="cyan.4", c="cyan.3", v="cyan.5", e="cyan.2", A="ash.3", a="ash.2"),
        "Events tab: a resonance shard standing on a stone base, a white glint at its tip.", noline="Yy")
    add("tab_treasure", [
        "................",
        "................",
        "..cRRRRRRRRRc...",
        "..RPPPPPPPPpq...",
        "..rPPPPxPPPpq...",
        "...PPPPPPPPpq...",
        "...PPlPPPPPpq...",
        "...PPPlPxXPpq...",
        "...PPPPlXxPpq...",
        "...ppppppppq....",
        "..cRRRRRRRRRc...",
        "..rrrrrrrrrrr...",
    ], dict(P="parch.5", p="parch.4", q="parch.3", R="parch.3", r="parch.2", c="parch.1", l="parch.2",
            x="hp.1", X="hp.2"),
        "Treasure tab: a small rolled map with a dotted path and a red X.")
    add("tab_puzzles", [
        "................",
        ".......d........",
        "......dGd.......",
        ".....dGGgd......",
        ".....GGGgd......",
        ".....GGggd......",
        "....dGGggDd.....",
        "...dGGGgggDd....",
        "...DDDDDDDDD....",
        "......DkD.......",
        "................",
        "..n..n.....n....",
        "...n..n...n.n...",
    ], dict(G="gold.5", g="gold.4", d="gold.3", D="gold.2", k="gold.1", n="cyan.4"),
        "Puzzles tab: a gold bell with cyan notes ringing out under it.", noline="n")
    add("tab_variants", [
        "................",
        "....E......E....",
        "...EeE....EeE...",
        "...eEeE..EeEe...",
        "...eeFFFFFFee...",
        "....FfFFFFfF....",
        "...FFkFFFFkFF...",
        "...FFFFFFFFFF...",
        "....FFFwwFFF....",
        ".....FwWWwF.....",
        "......ffff......",
    ], dict(E="vio.4", e="vio.3", F="vio.2", f="vio.1", k="parch.5", w="parch.4", W="parch.5"),
        "Variants tab: a violet beast mask with pale eyes and tufted ears, the odd colour of a variant.")

    # ------------------------------------------------------------------------- event kinds
    add("event_shard_fall", [
        "...........y....",
        "..........yY....",
        ".........yY.....",
        "........cC......",
        ".......cCCc.....",
        "......cCvCc.....",
        "......CCvCe.....",
        ".....cCCCCe.....",
        ".....CCCCee.....",
        "......eeee......",
        "...b..........b.",
        "..bab.aaaaa.bab.",
        "...aaaAAAAAaa...",
        "..aaAAAAAAAAAa..",
    ], dict(y="holy.1", Y="holy.2", C="cyan.4", c="cyan.3", v="cyan.5", e="cyan.2", A="ash.3", a="ash.2",
            b="cyan.3"),
        "Shard fall: a cyan resonance shard streaking down onto a rocky crater, sparks thrown up.", noline="yYb")
    add("event_discord_invasion", [
        "................",
        "......vV........",
        ".....vVv........",
        ".....VEv........",
        "....vVEVv.......",
        "....VEeEv.......",
        "...vVEeEVv......",
        "...VEeeEVv......",
        "...vVEeEVv......",
        "....VEEVv.......",
        "....vVVv........",
        ".....vv.........",
        "..aaaaaaaaaaa...",
        "..AaaaaaaaaaA...",
    ], dict(v="vio.2", V="vio.3", E="vio.4", e="vio.5", a="ash.2", A="ash.3"),
        "Discord invasion: a jagged violet rift tearing open above cracked ground.")
    add("event_caravan_escort", [
        "................",
        "....ccccccc.....",
        "...cCCCCCCCc....",
        "...CCCCCCCCC....",
        "...WWWWWWWWW....",
        "...wwbbwwbbw....",
        "...wwwwwwwww....",
        "..LwwwwwwwwwL...",
        "..LLLLLLLLLLL...",
        "...kKk...kKk....",
        "..kKsKk.kKsKk...",
        "...kKk...kKk....",
    ], dict(c="cloth.3", C="cloth.2", W="wood.3", w="wood.2", b="wood.1", L="wood.1", k="wood.1", K="wood.2",
            s="steel.2"),
        "Caravan escort: a covered merchant wagon with a red canvas hood and two spoked wheels.")
    add("event_rare_monster", [
        "................",
        "...g.......g....",
        "...gG.....Gg....",
        "...gGGRRRGGg....",
        "....RrrrrrR.....",
        "...RrkrrrkrR....",
        "...RrrrrrrrR....",
        "...RrrrrrrrR....",
        "....RwwwwwR.....",
        "....rwWrWwr.....",
        ".....rrrrr......",
        "................",
        "..s.s.s.s.s.s...",
    ], dict(g="gold.5", G="gold.4", R="hp.2", r="hp.1", k="holy.2", w="parch.5", W="parch.4", s="gold.3"),
        "Rare monster: a red horned beast head with glowing eyes and bared fangs, a gold crown line below.", noline="s")
    add("event_wandering_merchant", [
        "................",
        ".....kkkkk......",
        "....kKKKKKk.....",
        "...kKKKKKKKk....",
        "..kkkkkkkkkkk...",
        "....sssss.......",
        "....sSsSs.......",
        ".....sss........",
        "...BBBBBBb......",
        "..BBbBBBBbbG....",
        "..BbbbbBbbbgG...",
        "..BbbbbbbbbbG...",
        "...bbbbbbbb.....",
    ], dict(k="leather.1", K="leather.2", s="skin_b.2", S="ink.2", B="cloth.3", b="cloth.2", G="gold.4", g="gold.3"),
        "Wandering merchant: a broad-brimmed travelling hat over a face, a red pack with a brass buckle.")

    # ------------------------------------------------------------------------- puzzle kinds
    add("puzzle_bell_sequence", [
        "................",
        "..H........H....",
        "..HHHHHHHHHH....",
        "..W..d..d..W....",
        "..W.dGd.dGd.....",
        "..WdGGgdGGgd....",
        "..WGGggGGggd....",
        "..WDDDDDDDDD....",
        "..W..k...k......",
        "..W.............",
        "..W...n...n.....",
        ".www.n.n.n.n....",
    ], dict(H="wood.3", W="wood.2", w="wood.1", G="gold.5", g="gold.4", d="gold.3", D="gold.2", k="gold.1",
            n="cyan.4"),
        "Bell sequence: two gold bells hung from a wooden gallows, notes ringing below.", noline="n")
    add("puzzle_light_beam", [
        "................",
        "............TT..",
        "...........TtT..",
        "...........tTt..",
        "...........YY...",
        "...........Y....",
        "...........Y....",
        "....YYYYYYYM....",
        "....Y.....mM....",
        "....Y......m....",
        "...EE...........",
        "..EeeE..........",
        "..EeeE..........",
        "...ss...........",
    ], dict(T="cyan.5", t="cyan.4", Y="holy.2", M="steel.3", m="steel.1", E="gold.4", e="holy.1", s="ash.2"),
        "Light beam: a brass lantern throws a beam that bounces off a mirror up into a crystal.", noline="Y")
    add("puzzle_pressure_plates", [
        "................",
        "................",
        "..SSSS....SSSS..",
        "..SccS....SssS..",
        "..ScCS....SssS..",
        "..SSSS....SSSS..",
        "................",
        "......SSSS......",
        "......SwwS......",
        "......SwWS......",
        "......SSSS......",
        "................",
        "..SSSS....SSSS..",
        "..SssS....SssS..",
        "..SssS....SssS..",
        "..SSSS....SSSS..",
    ], dict(S="ash.3", s="ash.2", c="cyan.3", C="cyan.4", w="xp.2", W="xp.3"),
        "Pressure plates: five stone plates in a cross, the first glowing cyan, the next one green.")

    # ------------------------------------------------------------------------- variant kinds
    add("variant_colour", [
        "................",
        "......A.........",
        ".....ABb........",
        "....ABBbb.......",
        "...ABBBbbC......",
        "..ABBBBbCCc.....",
        "...BBBbCCcc.....",
        "....BbCCcc......",
        ".....CCcc.......",
        "......cc........",
        "................",
        "..d...d...d.....",
    ], dict(A="vio.5", B="vio.4", b="vio.3", C="xp.3", c="xp.2", d="holy.2"),
        "Rare colour: a two-tone gem split violet and green, the odd hide of a colour variant.", noline="d")
    add("variant_empowered", [
        "................",
        ".......F........",
        "......FfF.......",
        "......FfF.......",
        ".....FfYfF......",
        ".....fYYYf......",
        "....FfYHYfF.....",
        "....fYYHYYf.....",
        "....fYHHHYf.....",
        ".....fYYYf......",
        "......fff.......",
        "...r.......r....",
        "..rRr.....rRr...",
    ], dict(F="fire.1", f="fire.0", Y="fire.2", H="holy.2", r="fire.0", R="fire.1"),
        "Empowered: a tall flame with a white-hot core, two embers at its feet.")

    # ------------------------------------------------------------------------- misc
    add("unknown", [
        "................",
        "....aaaaaa......",
        "...aAAAAAAa.....",
        "...AAa..aAAa....",
        "...aa....AAa....",
        ".........AAa....",
        "........AAa.....",
        ".......AAa......",
        "......AAa.......",
        "......AAa.......",
        "................",
        "......AAa.......",
        "......aaa.......",
    ], dict(A="ash.3", a="ash.2"),
        "Unknown entry: a chiselled grey question mark.")
    add("journal", [
        "................",
        "...LLLLLLLLL....",
        "...LllllllllP...",
        "...LlGllllllP...",
        "...LlGllllllP...",
        "...LlllcClllP...",
        "...LllcCCcllP...",
        "...LlllcClllP...",
        "...LllllllllP...",
        "...LlGllllllP...",
        "...LlGllllllP...",
        "...LllllllllP...",
        "...mmmmmmmmmP...",
        "....PPPPPPPPP...",
    ], dict(L="leather.3", l="leather.2", m="leather.1", G="gold.4", c="cyan.3", C="cyan.4", P="parch.4"),
        "Adventure journal: a brown leather notebook with gold corner stitching and a small compass rose.")
    add("treasure_help", [
        "................",
        "..cRRRRRRRc.....",
        "..RPPPPPPpq.....",
        "..rPPPPPPpq.....",
        "...PPxXPPpq.....",
        "...PPXxPPpq.....",
        "...pppppppq.....",
        "..cRRRRRRRc.....",
        "..rrrrrrrrr.W...",
        "...........WS...",
        "..........WSs...",
        ".........kS.....",
        "........kk......",
        ".......kk.......",
        "......kk........",
    ], dict(P="parch.5", p="parch.4", q="parch.3", R="parch.3", r="parch.2", c="parch.1", x="hp.1", X="hp.2",
            W="steel.3", S="steel.2", s="steel.1", k="wood.2"),
        "Treasure how-to: a small map with a red X and a spade leaning beside it.")
    return out


# =================================================================================================== assembly
def all_icons():
    icons = trophies() + maps() + gui()
    for ic in [i for i in icons if i.id.startswith("gui/adventure/tab_")]:
        icons.append(Icon(ic.id + "_on", bright_rim(ic.pixels()), dict(ic.keys, Y="gold.4"),
                          ic.note + " Selected: gold border.", raw=True))
    return icons


def write(icons):
    if SPRITES.exists():
        shutil.rmtree(SPRITES)
    SPRITES.mkdir(parents=True, exist_ok=True)
    lines = [
        "# Adventure module icons (docs/modules/diversity_world.md §10): variant trophies, treasure maps and the",
        "# 모험 수첩 menu icons. Sprites: resourcepack/sprites/item/adventure/ (authored with",
        "# tools/pack/art/adventure_icons.py; edit there and re-run).",
        "defaults: {type: generated}",
        "items:",
    ]
    for ic in icons:
        name = ic.id.replace("/", "_")
        (SPRITES / f"{name}.yml").write_text(ic.yaml().replace("misc_items.py (hand-drawn rows)", "adventure_icons.py"),
                                             encoding="utf-8")
        lines.append(f"  {ic.id}: {{texture: {{sprite: item/adventure/{name}}}}}")
    ITEMS.write_text("\n".join(lines) + "\n", encoding="utf-8")


def previews(icons, sheet_path=None):
    from PIL import Image
    from rpack.palette import Palette
    pal = Palette(ROOT / "resourcepack" / "palette.yml")
    PREVIEW.mkdir(parents=True, exist_ok=True)
    k = 6
    WELL = (36, 29, 25, 255)
    groups = [("trophies", "material/adventure/"), ("maps", "scroll/"), ("gui", "gui/adventure/")]
    out = {}
    for name, pre in groups:
        ids = [ic for ic in icons if ic.id.startswith(pre)]
        cols = 8
        rows = (len(ids) + cols - 1) // cols
        S = Image.new("RGBA", (cols * (16 * k + 12) + 8, rows * (16 * k + 12) + 8), (20, 18, 20, 255))
        for n, ic in enumerate(ids):
            x, y = 8 + (n % cols) * (16 * k + 12), 8 + (n // cols) * (16 * k + 12)
            S.paste(WELL, (x - 2, y - 2, x + 16 * k + 2, y + 16 * k + 2))
            S.alpha_composite(misc_items.render(ic, pal).resize((16 * k, 16 * k), Image.NEAREST), (x, y))
        S.save(PREVIEW / f"icons_{name}.png")
        (PREVIEW / f"icons_{name}.txt").write_text("\n".join(i.id for i in ids) + "\n")
        out[name] = S
    print("previews ->", PREVIEW)
    return out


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
    previews(icons)


if __name__ == "__main__":
    main()
