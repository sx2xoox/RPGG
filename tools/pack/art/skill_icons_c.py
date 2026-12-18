#!/usr/bin/env python3
"""Skill and spec icons for the lasher (파공자) and dancer (선무사) classes.

    python3 tools/pack/art/skill_icons_c.py             # write sprites
    python3 tools/pack/art/skill_icons_c.py --preview   # + resourcepack/build/previews/skill_icons_c.png

Outputs (palette-indexed sprites; the build turns them into item models and glyphs):
    resourcepack/sprites/item/skills/<lasher|dancer>/<skill id>.yml   16x16  item model resona:skill/<id>
                                                    (skill window) + glyph icon.skill.<id> (HUD skill bar, ascent -1)
    resourcepack/sprites/item/specs/<spec id>.yml   16x16  item model resona:gui/spec/<id> (spec choice)
    Declarations: resourcepack/items/skill_icons_c.yml, resourcepack/glyphs/skill_icons_c.yml.

Plate, spec medallion and motif outlining are the ones of the four core classes (tools/pack/art/skill_icons.py:
clipped-corner square, ink.1 outline, class-colour rim lit .2 / shaded .1 / glint .3, sunken ink.2 field with
an ink.1 cast-shadow row, every motif pixel outlined in ink.1 inside the field; specs = round medallion with
the class-colour rim). Rim colour = class colour (docs/modules/clazz_new_classes.md 11.3): lasher `legendary`,
dancer `mythic`.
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

import skill_icons as core  # noqa: E402  (plate / medallion / compose shared with the core classes)

core.CLASS_RIM.setdefault("lasher", ("legendary.3", "legendary.2", "legendary.1"))
core.CLASS_RIM.setdefault("dancer", ("mythic.3", "mythic.2", "mythic.1"))


def build(kind, cls, motif, noline=""):
    base, bk = core.medallion(cls) if kind == "spec" else core.plate(cls)
    return core.compose(base, bk, motif, KEYS, noline)


def fliph(m):
    return [r[::-1] for r in m]


# ================================================================ lasher skills (12x12 motifs)
SKILLS = {}
SPECS = {}


def skill(cls, sid, comment, noline=""):
    def deco(fn):
        SKILLS[sid] = (cls, comment, fn, noline)
        return fn
    return deco


def spec(cls, sid, comment, noline=""):
    def deco(fn):
        SPECS[sid] = (cls, comment, fn, noline)
        return fn
    return deco


@skill("lasher", "air_crack", "Air Crack - a leather lash snapping forward into a white crack star, a spark under it.")
def _():
    return [
        ".......W.W.W",
        "........WWW.",
        ".......WWYWW",
        "......hHWWW.",
        ".....h.w.W.w",
        "....h.......",
        "...h......Y.",
        "...h.....Y..",
        "....h.....y.",
        "...hH.......",
        "..jH........",
        ".Jj.........",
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


@skill("lasher", "snapback", "Snapback - an arrow leaping back over the lash that cracks forward under it.")
def _():
    return [
        "............",
        "..W.........",
        ".Ww.........",
        "WwwwwwwwW...",
        ".Ww.........",
        "..W.........",
        "............",
        "..........W.",
        "...hh....WYW",
        "jHh..h..h.W.",
        "......hh....",
        "............",
    ]


@skill("lasher", "lash_flurry", "Lash Flurry - three lashes struck one after another along the same line.")
def _():
    return [
        "............",
        "......w..w..",
        "......Ww.Www",
        ".....H..H..W",
        "....H..H..H.",
        "...H..H..H..",
        "..H..H..H...",
        ".h..H..H....",
        "j..h..h.....",
        "..j..j......",
        "............",
        "............",
    ]


@skill("lasher", "thunderclap", "Thunderclap - a lash cracked overhead, a lightning bolt and a sound wave thrown from it.")
def _():
    return [
        "......hhW...",
        "jHhhhh..W...",
        ".......Yy...",
        "......Yyy...",
        ".....YYyyy..",
        ".......yy...",
        "......Yy..c.",
        ".....Yyy...c",
        "....YYyyy..c",
        "......yz..c.",
        ".....yz.....",
        "....y.......",
    ]


@skill("lasher", "hook_and_reel", "Hook and Reel - an iron hook on its lash, two marks dragged in toward it from the sides.")
def _():
    return [
        "......hH....",
        "......h.....",
        ".....sSs....",
        "......S.....",
        "......S.....",
        "..S...S.....",
        ".SSs..S.....",
        "..S...S.....",
        "..s..sS.....",
        "...tSSt.....",
        "RR.W....W.RR",
        "Pr..W..W..Pr",
    ]


@skill("lasher", "shatter_echo", "Shatter Echo - a white crack star, its echo coming back in cyan rings on both sides.")
def _():
    return [
        "............",
        ".....WW.....",
        "..c..WW..c..",
        ".c.W.WW.W.c.",
        "c.C.WWWW.C.c",
        "c.C.WYYWWC.c",
        "c.C.WYYWWC.c",
        "c.C.WWWW.C.c",
        ".c.W.WW.W.c.",
        "..c..WW..c..",
        ".....WW.....",
        "............",
    ]


@skill("lasher", "sonic_cage", "Sonic Cage - a cage of cyan sound bars shut round a single mark.")
def _():
    return [
        ".....CC.....",
        "...cCKKCc...",
        "..c......c..",
        ".c........c.",
        ".C..C..C..C.",
        ".C..CRRC..C.",
        ".C..CPrC..C.",
        ".C..CrrC..C.",
        ".c..c..c..c.",
        ".c..c..c..c.",
        ".CCCCCCCCCCc",
        "............",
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


@skill("dancer", "fan_step", "Fan Step - a half-open fan gliding forward, speed lines behind it.")
def _():
    return [
        "............",
        "....mmnn....",
        "....mmMMn...",
        "www.mMMmmn..",
        "....mMMmmMn.",
        "wwwwmMmmMMmn",
        "....JmmMmmmn",
        "ww.J.JMmmmMM",
        "...JJ.JMMMMM",
        "..JJJJ......",
        "..GJ........",
        "............",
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


@skill("dancer", "whirling_petals", "Whirling Petals - three white wind arms turning round, a petal at the end of each.")
def _():
    return [
        "............",
        "............",
        ".....wwww...",
        ".Mm.ww...Mm.",
        ".mn.w.WW.mn.",
        ".w..W..Ww...",
        ".ww.W.W.ww..",
        "..ww..W..w..",
        "...www..w...",
        ".......ww...",
        ".....mn.....",
        "............",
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
@spec("lasher", "binder", "Binder - an iron cuff chained to a heavy ball.")
def _():
    return [
        "............",
        "..SSS.......",
        ".SS.tt......",
        ".S...t......",
        ".St.ts......",
        "..tttSt.....",
        ".......SSs..",
        "......SWsss.",
        "......Sssst.",
        "......ssstt.",
        ".......stt..",
        "............",
    ]


@spec("lasher", "thunderlash", "Thunderlash - the end of a leather lash with lightning coiled round it.")
def _():
    return [
        "............",
        "........W...",
        ".......yWy..",
        "......yh.Y..",
        ".....Y.hy...",
        "......yh....",
        ".....hY.....",
        "....h.......",
        "...h........",
        "..Hh........",
        ".jH.........",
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


@spec("dancer", "rhythmist", "Rhythmist - a sogo hand drum with a three-colour swirl, a stick striking its head.")
def _():
    return [
        "...........E",
        "..........D.",
        "...JGJJG.E..",
        "..JGyyyJe...",
        "..GyyycyG...",
        ".GRyyccccJ..",
        ".JRRRRcccG..",
        "..GRRRccG...",
        "..JJRRcGJ...",
        "...GJJGJ....",
        "............",
        "............",
    ]


def sprite_rel(kind, cls, sid):
    return f"item/specs/{sid}" if kind == "spec" else f"item/skills/{cls}/{sid}"


def build_all():
    out = {}
    for kind, table in (("skill", SKILLS), ("spec", SPECS)):
        for sid, (cls, comment, fn, noline) in table.items():
            motif = fn()
            assert len(motif) == 12 and all(len(r) == 12 for r in motif), (sid, [len(r) for r in motif])
            px, keys = build(kind, cls, motif, noline)
            label = "Skill icon" if kind == "skill" else "Spec crest"
            out[sprite_rel(kind, cls, sid)] = (f"{comment} {label} ({cls}).", keys, px)
    return out


def declarations():
    items = ["# GENERATED by tools/pack/art/skill_icons_c.py - skill icons (skill/<id>, SkillParser default icon) and",
             "# spec crests (gui/spec/<id>, ClassParser default icon; spec/<id> = the same crest under the id",
             "# clazz_new_classes.md 11.4 uses) of lasher / dancer. Same pictures as the HUD glyphs icon.skill.<id>.",
             "defaults: {type: generated}", "items:"]
    items += [f"  skill/{sid}: {{texture: {{sprite: {sprite_rel('skill', v[0], sid)}}}}}" for sid, v in SKILLS.items()]
    items += [f"  gui/spec/{sid}: {{texture: {{sprite: {sprite_rel('spec', v[0], sid)}}}}}" for sid, v in SPECS.items()]
    items += [f"  spec/{sid}: {{texture: {{sprite: {sprite_rel('spec', v[0], sid)}}}}}" for sid, v in SPECS.items()]
    (ROOT / "resourcepack" / "items" / "skill_icons_c.yml").write_text("\n".join(items) + "\n", encoding="utf-8")
    gl = ["# GENERATED by tools/pack/art/skill_icons_c.py - HUD skill-bar icons icon.skill.<id> of lasher / dancer",
          "# (16x16, ascent -1: drawn at slot x + 2, ART.md 13.1). Same sprites as the skill/<id> item models.",
          "font: icons", "defaults: {ascent: -1}", "glyphs:"]
    gl += [f"  icon.skill.{sid}: {{sprite: {sprite_rel('skill', v[0], sid)}, preview_group: icon.skill}}"
           for sid, v in SKILLS.items()]
    (ROOT / "resourcepack" / "glyphs" / "skill_icons_c.yml").write_text("\n".join(gl) + "\n", encoding="utf-8")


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
    declarations()
    print(f"wrote {len(icons)} sprites + items/skill_icons_c.yml + glyphs/skill_icons_c.yml")


if __name__ == "__main__":
    main(sys.argv[1:])
