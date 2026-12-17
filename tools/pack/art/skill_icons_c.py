#!/usr/bin/env python3
"""Skill and spec icons for the lasher (파공자) and dancer (선무사) classes.

    python3 tools/pack/art/skill_icons_c.py             # write sprites
    python3 tools/pack/art/skill_icons_c.py --preview   # + resourcepack/build/previews/skill_icons_c.png

Outputs (palette-indexed sprites; the build turns them into item models and glyphs):
    resourcepack/sprites/item/skill/<skill id>.yml   16x16  item model resona:skill/<id> (skill window)
                                                            + glyph icon.skill.<id> (HUD skill bar, ascent -1)
    resourcepack/sprites/item/spec/<spec id>.yml     16x16  item model resona:gui/spec/<id> (spec choice)

Skill icon convention (docs/modules/clazz.md 8.2): a square plate with clipped corners, ink.1 outline,
a one-texel rim in the class colour (lit top/left, shaded bottom/right) and a flat ink.2 field; the
motif is drawn inside the 12x12 field without its own outline so it stays legible at 1x in the HUD slot.
Rim colour = class colour: lasher `legendary`, dancer `mythic`.

Spec icon convention: a round gold-rimmed medallion with an enamel field in the class colour's darkest
tone, so a spec is never mistaken for a skill (square) or a class badge (shield).
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from wb_common import ROOT, write_sprite  # noqa: E402

PREVIEW = ROOT / "resourcepack" / "build" / "previews"

KEYS = {
    "W": "physical.2", "w": "physical.1", "g": "physical.0",
    "A": "legendary.3", "a": "legendary.2", "b": "legendary.1", "B": "legendary.0",
    "h": "leather.2", "H": "leather.3", "j": "leather.1",
    "Y": "lightning.2", "y": "lightning.1", "z": "lightning.0",
    "R": "hp.2", "r": "hp.1", "P": "hp.3",
    "S": "steel.3", "s": "steel.2", "t": "steel.1",
    "C": "cyan.4", "c": "cyan.3", "K": "cyan.5",
    "M": "mythic.3", "m": "mythic.2", "n": "mythic.1", "N": "mythic.0",
    "G": "gold.4", "J": "gold.3", "Q": "gold.2", "U": "gold.5",
    "F": "frost.2", "f": "frost.1", "d": "frost.0",
    "X": "xp.3", "x": "xp.2", "v": "xp.1",
    "p": "ash.4", "q": "ash.3",
    "D": "wood.2", "E": "wood.3", "e": "parch.4", "i": "parch.3",
    "k": "ink.4",
}
FIELD = "ink.2"
RIM = {"lasher": ("legendary.2", "legendary.1", "legendary.0"), "dancer": ("mythic.2", "mythic.1", "mythic.0")}   # glint, lit, shade


def plate(cls):
    """16x16 skill plate: returns (rows, keys) with the 12x12 field at (2, 2)."""
    hi, mid, lo = RIM[cls]
    rows = []
    for y in range(16):
        r = []
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            corner = (x in (0, 15) and y in (0, 15))
            if corner:
                r.append(".")
            elif edge or (x in (1, 14) and y in (1, 14)):
                r.append("o")
            elif (x, y) in ((2, 1), (1, 2), (3, 1), (1, 3)):
                r.append("1")                      # glint on the lit corner
            elif x == 1 or y == 1:
                r.append("2")
            elif x == 14 or y == 14:
                r.append("3")
            else:
                r.append("_")
        rows.append(r)
    # rim: light on top/left, shaded bottom/right, mid tone where they meet
    return rows, {"1": hi, "2": mid, "3": lo, "_": FIELD}


def medallion(cls):
    """16x16 round spec medallion: gold rim, enamel field in the class colour's darkest tone."""
    lo = RIM[cls][2]
    mask = [
        "....oooooooo....",
        "..ooGGGGGGGGoo..",
        ".oGGJ______JQQo.",
        ".oGJ________JQo.",
        "oGJ__________JQo",
        "oG____________Qo",
        "oG____________Qo",
        "oG____________Qo",
        "oG____________Qo",
        "oG____________Qo",
        "oG____________Qo",
        "oGJ__________JQo",
        ".oQJ________JQo.",
        ".oQQJ______JQQo.",
        "..ooQQQQQQQQoo..",
        "....oooooooo....",
    ]
    return [list(r) for r in mask], {"G": "gold.4", "J": "gold.3", "Q": "gold.2", "_": lo}


def compose(base, keys, motif, x0=2, y0=2):
    rows = [r[:] for r in base]
    for y, line in enumerate(motif):
        for x, ch in enumerate(line):
            if ch != ".":
                rows[y0 + y][x0 + x] = ch
    k = dict(KEYS)
    k.update(keys)
    return ["".join(r) for r in rows], k


def fliph(m):
    return [r[::-1] for r in m]


# ================================================================ lasher skills (12x12 motifs)
SKILLS = {}
SPECS = {}


def skill(cls, sid, comment):
    def deco(fn):
        SKILLS[sid] = (cls, comment, fn)
        return fn
    return deco


def spec(cls, sid, comment):
    def deco(fn):
        SPECS[sid] = (cls, comment, fn)
        return fn
    return deco


@skill("lasher", "air_crack", "Air Crack - a straight lash ending in a white crack star.")
def _():
    return [
        "............",
        "........W...",
        "......w.W.w.",
        ".......WWW..",
        ".....WWWYWWW",
        "......aWWW..",
        ".....ab.W.w.",
        "....ab..W...",
        "...ab.......",
        "..ab........",
        ".ab.........",
        "Hj..........",
    ]


@skill("lasher", "binding_lash", "Binding Lash - an amber cord wound round a figure.")
def _():
    return [
        ".....pp.....",
        "....pppq....",
        ".....pq.....",
        "...ppppqq...",
        "..Aappppqab.",
        "....aappab..",
        "...ppqaaqq..",
        "..AappppqAb.",
        "....aappab..",
        "....pq.aab..",
        "...ppq.ppq..",
        "............",
    ]


@skill("lasher", "snapback", "Snapback - a lash cracking back over a boot kicking off.")
def _():
    return [
        "...aaaaaa...",
        "..a......a..",
        ".a........b.",
        "a.........b.",
        "W.........b.",
        ".W.......Hj.",
        "W.W.........",
        "............",
        "..W...ii....",
        ".W....ie....",
        "W.W...ieeee.",
        ".....jjjjjj.",
    ]


@skill("lasher", "lash_flurry", "Lash Flurry - three whip arcs stacked one over another.")
def _():
    return [
        "............",
        "....AAAAA...",
        "..AA.....A..",
        ".A..aaaaa.A.",
        "...a.....a..",
        "..a.bbbbb.a.",
        ".a.b.....b..",
        "...b......b.",
        "..b.........",
        ".b..........",
        "Hj..........",
        "............",
    ]


@skill("lasher", "thunderclap", "Thunderclap - a lash cracked overhead and yellow sound waves falling from it.")
def _():
    return [
        "...aaaaa.W..",
        "..a.....aWW.",
        ".a........W.",
        "Hj..........",
        "............",
        "...yyyyyy...",
        "..y......y..",
        ".y..YYYY..y.",
        "...Y....Y...",
        "..Y..pp..Y..",
        ".....pq.....",
        "....ppqq....",
    ]


@skill("lasher", "hook_and_reel", "Hook and Reel - a hook dragging three marks along its cord.")
def _():
    return [
        "............",
        "..sSS.......",
        ".s...S......",
        ".t...Sa.....",
        "..t..s.a....",
        "...tt...a...",
        ".........a..",
        "..RR......a.",
        "..rr.ww.RR..",
        ".....RR.rr..",
        ".....rr..www",
        "...www......",
    ]


@skill("lasher", "shatter_echo", "Shatter Echo - a cracked ring and the arc coming back to it.")
def _():
    return [
        "...wwww.....",
        "..w..W.w....",
        ".w..W...w...",
        ".w...W..w...",
        ".w..W...w...",
        "..w..W.w....",
        "...ww.ww....",
        "........b...",
        "..a......b..",
        ".aa......b..",
        "aaaaaaaabb..",
        ".aa.........",
    ]


@skill("lasher", "sonic_cage", "Sonic Cage - a round wall of sound around a single mark.")
def _():
    return [
        "....aaaa....",
        "..aa....aa..",
        ".a..yyyy..a.",
        ".a.y....y.a.",
        "a.y......y.a",
        "a.y..RR..y.a",
        "a.y..rr..y.a",
        "a.y......y.a",
        ".a.y....y.a.",
        ".a..yyyy..a.",
        "..aa....aa..",
        "....aaaa....",
    ]


# ================================================================ dancer skills
@skill("dancer", "wind_blade", "Wind Blade - a crescent blade of wind with two streaks inside its curve.")
def _():
    return fliph([
        "......FFF...",
        "....FFfd....",
        "...Ffd......",
        "..Ffd.......",
        "..Fd........",
        ".Ff.....ww..",
        ".Ff...www...",
        ".Fd.........",
        "..Fd....ww..",
        "..Ffd.......",
        "...FFfd.....",
        ".....FFF....",
    ])


@skill("dancer", "fan_step", "Fan Step - a folded fan darting forward, a line of petals trailing behind.")
def _():
    return [
        "..........GJ",
        ".........mnJ",
        "........mn..",
        ".......mn...",
        "......mn....",
        ".....mn.....",
        "....Jn......",
        "..M.JJ......",
        ".Mm.........",
        "....M.......",
        "...Mm..M....",
        "......Mm....",
    ]


@skill("dancer", "deflect", "Deflect - an arrow glancing off a folded iron fan.")
def _():
    return [
        "W...........",
        ".w.......SS.",
        "..w......St.",
        "...w....St..",
        "....w...St..",
        ".....Y.St...",
        "....YWYSt...",
        "...wwYSt....",
        "..ww..St....",
        ".Ww..St.....",
        "....JJ......",
        "....J.......",
    ]


@skill("dancer", "whirling_petals", "Whirling Petals - pink petals turning in a ring.")
def _():
    return [
        ".....MM.....",
        "....Mmm.....",
        ".m.......Mm.",
        "Mm......w.M.",
        "Mm..........",
        ".w..........",
        "..........w.",
        "..........mM",
        ".M.w......mM",
        ".mM.......m.",
        ".....mmM....",
        ".....MM.....",
    ]


@skill("dancer", "gale_verse", "Gale Verse - a beamed note riding a green gust.")
def _():
    return [
        ".....GGGGGG.",
        ".....G....G.",
        ".....G....G.",
        ".....G....G.",
        "...GGG..GGG.",
        "..GJJG.GJJG.",
        "..QJQ..QJQ..",
        "............",
        "xxxxxx......",
        "......xxx...",
        "..vvvvv..xX.",
        ".......vv...",
    ]


@skill("dancer", "north_wind", "North Wind - a cone of sky-blue cold wind with a snowflake in it.")
def _():
    return [
        "..........fF",
        "........fF..",
        "......fF....",
        "....fF......",
        "..fF........",
        "fF..........",
        "FFffff......",
        "dd......W.W.",
        "..dd.....W..",
        "....dd.WWFWW",
        "......d..W..",
        "........W.W.",
    ]


@skill("dancer", "rhythm_circle", "Rhythm Circle - a drum and a note inside a circle on the ground.")
def _():
    return [
        "........G...",
        "........GG..",
        "...eee..G.G.",
        "..eiiie.G...",
        "..DeeeD.GG..",
        "..DEDED.Q...",
        "..DEDED.....",
        "...DDD......",
        ".mmm....mmm.",
        "m..........m",
        ".nnn....nnn.",
        "....nnnn....",
    ]


@skill("dancer", "grand_finale", "Grand Finale - a fully open fan before a halo of five points.")
def _():
    return [
        ".....GG.....",
        "..G......G..",
        "G..........G",
        "...MMMMMM...",
        ".MmMmMmMmMM.",
        "mMmMmMmMmMmM",
        ".nMmMmMmMmn.",
        "..nMmMmMmn..",
        "...nMmMmn...",
        "....nJJn....",
        ".....JJ.....",
        ".....QJ.....",
    ]


# ================================================================ specs (12x12 inside the medallion at 2,2)
@spec("lasher", "binder", "Binder - two marks bound together by a chain.")
def _():
    return [
        "............",
        "............",
        "..RR....RR..",
        ".RPRr..RPRr.",
        ".RRRr..RRRr.",
        "..rr.ss.rr..",
        "...sS..Ss...",
        "..sS....Ss..",
        "...sS..Ss...",
        "....sSSs....",
        "............",
        "............",
    ]


@spec("lasher", "thunderlash", "Thunderlash - the tip of a lash wrapped in lightning.")
def _():
    return [
        "............",
        ".........YY.",
        "......y.YW..",
        ".....yYaY...",
        "......aY....",
        ".....ay.....",
        "....aYy.....",
        "...ab.y.....",
        "..ab........",
        ".ab.........",
        ".j..........",
        "............",
    ]


@spec("dancer", "bladedancer", "Bladedancer - a folded iron fan crossed with a blade.")
def _():
    return [
        "............",
        ".SS......WW.",
        ".StS....Ww..",
        "..StS..Ww...",
        "...StSWw....",
        "....SWw.....",
        "....WwS.....",
        "...Ww.StS...",
        "..JJ...StS..",
        ".JJ.....JJ..",
        ".J.......J..",
        "............",
    ]


@spec("dancer", "rhythmist", "Rhythmist - a drumstick inside a ring of notes.")
def _():
    return [
        "....G.......",
        "..G.GG...G..",
        "..GGG....GG.",
        ".........G..",
        ".G.....EGGG.",
        ".GG...ED....",
        ".G...ED.....",
        "GG..ED......",
        "...ED.......",
        "..ED......G.",
        "..D.....GGG.",
        "........G...",
    ]


def build_all():
    out = {}
    for sid, (cls, comment, fn) in SKILLS.items():
        motif = fn()
        assert len(motif) == 12 and all(len(r) == 12 for r in motif), (sid, [len(r) for r in motif])
        base, k = plate(cls)
        px, keys = compose(base, k, motif)
        out[f"item/skill/{sid}"] = (comment + f" Skill icon ({cls}).", keys, px)
    for sid, (cls, comment, fn) in SPECS.items():
        motif = fn()
        assert len(motif) == 12 and all(len(r) == 12 for r in motif), (sid, [len(r) for r in motif])
        base, k = medallion(cls)
        px, keys = compose(base, k, motif)
        out[f"item/spec/{sid}"] = (comment + f" Spec medallion ({cls}).", keys, px)
    return out


def main(argv):
    icons = build_all()
    for rel, (comment, keys, px) in icons.items():
        used = set("".join(px)) - {".", "o"}
        write_sprite(rel, comment, {k: v for k, v in keys.items() if k in used}, px,
                     "Generated by tools/pack/art/skill_icons_c.py; edit there and re-run.")
    if "--preview" in argv:
        from wb_common import load_palette, sheet, to_image
        pal = load_palette()
        imgs = []
        for rel, (comment, keys, px) in icons.items():
            k = {kk: v for kk, v in keys.items()}
            k["o"] = "ink.1"
            imgs.append((rel.split("/")[-1], to_image(px, k, pal)))
        p = sheet(imgs, PREVIEW / "skill_icons_c.png", title="lasher / dancer skill + spec icons", cols=5)
        print(p)
    print(f"wrote {len(icons)} sprites")


if __name__ == "__main__":
    main(sys.argv[1:])
