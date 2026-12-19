#!/usr/bin/env python3
"""Skill and spec icons for the lasher (브레이커) and dancer (블레이드 댄서) classes.

    python3 tools/pack/art/skill_icons_c.py             # write sprites
    python3 tools/pack/art/skill_icons_c.py --preview   # + resourcepack/build/previews/skill_icons_c.png
    python3 tools/pack/art/skill_icons_c.py --followup  # advanced-kit review sheets only (build/previews/followup/advanced_art/)

The advanced kit (spec skills + the two ultimates) is drawn in skill_icons_c_adv.py; ultimates use the gold
ultimate plate of the core classes (skill_icons.ult_plate).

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
    # advanced kit (spec skills + ultimates): mana blue, stone ground
    "1": "mp.3", "2": "mp.2", "3": "mp.1", "4": "ash.2", "5": "ash.1",
}

import skill_icons as core  # noqa: E402  (plate / medallion / compose shared with the core classes)

core.CLASS_RIM.setdefault("lasher", ("legendary.3", "legendary.2", "legendary.1"))
core.CLASS_RIM.setdefault("dancer", ("mythic.3", "mythic.2", "mythic.1"))


def build(kind, cls, motif, noline=""):
    if kind == "spec":
        base, bk = core.medallion(cls)
    elif kind == "ult":
        base, bk = core.ult_plate()
    else:
        base, bk = core.plate(cls)
    return core.compose(base, bk, motif, KEYS, noline)


def fliph(m):
    return [r[::-1] for r in m]


# ================================================================ lasher skills (12x12 motifs)
SKILLS = {}
SPECS = {}


ULTS = set()     # skill ids drawn on the gold ultimate plate (skill_icons.ult_plate)


def skill(cls, sid, comment, noline=""):
    def deco(fn):
        SKILLS[sid] = (cls, comment, fn, noline)
        return fn
    return deco


def ult(cls, sid, comment, noline=""):
    ULTS.add(sid)
    return skill(cls, sid, comment, noline)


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


# ================================================================ advanced kit (spec skills + ultimates)
import skill_icons_c_adv  # noqa: E402

for _kind, _cls, _sid, _comment, _noline, _rows in skill_icons_c_adv.MOTIFS:
    (ult if _kind == "ult" else skill)(_cls, _sid, _comment, _noline)(lambda rows=_rows: rows)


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
            k = "ult" if sid in ULTS else kind
            px, keys = build(k, cls, motif, noline)
            label = {"skill": "Skill icon", "ult": "Ultimate skill icon", "spec": "Spec crest"}[k]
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


def followup_previews():
    """Review sheets of the advanced kit (resourcepack/build/previews/followup/advanced_art/):
    icons_review.png   the 14 advanced icons x7 + x1 / x2 strips on grass, sky and dark
    icons_lineup.png   every lasher / dancer icon (base kit, advanced kit, spec crests) x4, one row per spec
    icons_hud_x3.png   each spec's bar as the player sees it (icons inside the built hud.skill.slot), x3"""
    from PIL import Image, ImageDraw
    from wb_common import load_palette, to_image
    import io
    import zipfile
    out_dir = PREVIEW / "followup" / "advanced_art"
    out_dir.mkdir(parents=True, exist_ok=True)
    pal = load_palette()
    imgs = {}
    for rel, (comment, keys, px) in build_all().items():
        k = dict(keys)
        k["o"] = "ink.1"
        imgs[rel.split("/")[-1]] = to_image(px, k, pal)
    adv = [m[2] for m in skill_icons_c_adv.MOTIFS]
    paths = []
    # review
    scale, cols = 7, 7
    cw, ch = 16 * scale + 12, 16 * scale + 22
    rows = (len(adv) + cols - 1) // cols
    W = cols * cw + 10
    sh = Image.new("RGBA", (W, rows * ch + 120), (32, 30, 34, 255))
    d = ImageDraw.Draw(sh)
    for i, sid in enumerate(adv):
        x, y = 6 + (i % cols) * cw, 4 + (i // cols) * ch
        sh.alpha_composite(imgs[sid].resize((16 * scale, 16 * scale), Image.NEAREST), (x, y))
        d.text((x, y + 16 * scale + 4), sid, fill=(237, 230, 214, 255))
    y0 = rows * ch + 8
    for k, bg in enumerate([(91, 135, 58, 255), (150, 190, 240, 255), (20, 18, 20, 255)]):
        d.rectangle([0, y0 + k * 36, W, y0 + k * 36 + 35], fill=bg)
        for i, sid in enumerate(adv):
            sh.alpha_composite(imgs[sid], (6 + i * 18, y0 + k * 36 + 10))
            sh.alpha_composite(imgs[sid].resize((32, 32), Image.NEAREST), (6 + len(adv) * 18 + 8 + i * 34, y0 + k * 36 + 2))
    p = out_dir / "icons_review.png"
    sh.save(p)
    paths.append(p)
    # lineup: base kit + each spec's three + ultimate + crest
    base = {"lasher": [s for s, v in SKILLS.items() if v[0] == "lasher" and s not in adv],
            "dancer": [s for s, v in SKILLS.items() if v[0] == "dancer" and s not in adv]}
    groups = [("lasher base", base["lasher"]), ("binder", ["binder", "lashing_snare", "tether", "cinch", "first_crack"]),
              ("thunderlash", ["thunderlash", "lightning_lash", "shock_burst", "finisher", "first_crack"]),
              ("dancer base", base["dancer"]), ("bladedancer", ["bladedancer", "gust_cut", "counter_dance", "gale_flurry",
                                                                 "twelve_fans"]),
              ("rhythmist", ["rhythmist", "keep_time", "rhythm_cheer", "onrush", "twelve_fans"])]
    S4 = 64
    sh = Image.new("RGBA", (130 + 8 * (S4 + 8), len(groups) * (S4 + 22) + 8), (32, 30, 34, 255))
    d = ImageDraw.Draw(sh)
    for r, (name, ids) in enumerate(groups):
        y = 6 + r * (S4 + 22)
        d.text((6, y + S4 // 2 - 6), name, fill=(237, 230, 214, 255))
        for i, sid in enumerate(ids):
            x = 130 + i * (S4 + 8)
            sh.alpha_composite(imgs[sid].resize((S4, S4), Image.NEAREST), (x, y))
            d.text((x, y + S4 + 3), sid[:11], fill=(170, 160, 150, 255))
    p = out_dir / "icons_lineup.png"
    sh.save(p)
    paths.append(p)
    # HUD bar mock in the built slot frame
    slot = None
    try:
        z = zipfile.ZipFile(ROOT / "resourcepack" / "build" / "resona-pack.zip")
        slot = Image.open(io.BytesIO(z.read("assets/resona/textures/font/hud/hud/skill/slot.png"))).convert("RGBA")
    except Exception:
        pass
    bars = [("binder", ["lashing_snare", "tether", "cinch", "first_crack", "air_crack"]),
            ("thunderlash", ["lightning_lash", "shock_burst", "finisher", "first_crack", "thunderclap"]),
            ("bladedancer", ["gust_cut", "counter_dance", "gale_flurry", "twelve_fans", "wind_blade"]),
            ("rhythmist", ["keep_time", "rhythm_cheer", "onrush", "twelve_fans", "gale_verse"])]
    bgs = [(91, 135, 58, 255), (150, 190, 240, 255), (30, 28, 32, 255)]
    small = Image.new("RGBA", (4 + 22 * 5 + 4, len(bars) * len(bgs) * 24 + 8), (0, 0, 0, 255))
    dr = ImageDraw.Draw(small)
    y = 4
    for name, ids in bars:
        for bg in bgs:
            dr.rectangle([0, y - 2, small.width, y + 21], fill=bg)
            for i, sid in enumerate(ids):
                x = 4 + 22 * i
                if slot is not None:
                    small.alpha_composite(slot, (x, y))
                small.alpha_composite(imgs[sid], (x + 2, y + 2))
            y += 24
    p = out_dir / "icons_hud_x3.png"
    small.resize((small.width * 3, small.height * 3), Image.NEAREST).save(p)
    paths.append(p)
    return paths


def main(argv):
    if "--followup" in argv:
        for p in followup_previews():
            print(p)
        return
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
