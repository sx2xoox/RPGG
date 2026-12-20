"""Flat 16x16 icons for the endgame accessories of commit 8ecbcc4 that pointed at shared region icons
(misc_items drawing language: hand-drawn rows, automatic 1 px ink outline).

Tier marks: the seasonal legendaries and the loose ring carry a legendary-orange accent (builds_icons.LEG); the
deep-miner set pieces carry the set teal (builds_icons.SETC). The mythic relics are 3D (gear_unique_relics.py).
"""
from __future__ import annotations

import misc_items
from wb_common import SPRITES

ICON_DIR = "item/gear_unique"
LEG = dict(l="legendary.3", L="legendary.2", j="legendary.1")
SETC = dict(t="set.3", T="set.2", u="set.1")


class Icon(misc_items.Icon):
    @property
    def sprite(self):
        return f"{ICON_DIR}/{self.id}"


ICONS = [
    # ------------------------------------------------------------------ seasonal legendaries
    ("accessory", "wet_prayer_beads", [
        "................",
        ".....bBbBb......",
        "...bB.....Bb....",
        "..B.........b...",
        "..b.........B...",
        ".B...........b..",
        ".b...........B..",
        "..B.........b...",
        "..bB.......Bb...",
        "....bBbGGbBb....",
        ".......GG.......",
        ".......ll.....w.",
        "......lLLj......",
        "......lLLj...w..",
        "......lLjj......",
        ".......w........",
    ], dict(b="wood.1", B="wood.2", G="bronze.3", w="frost.2", **LEG),
        "Wet prayer beads: a loop of dark wooden beads around a bronze guru bead, a legendary-orange tassel, and the\n"
        "mire water that never stops dripping off it.", "w"),
    ("accessory", "caravan_guide_ring", [
        "................",
        "......ssss......",
        ".....sAAaAs.....",
        ".....sAcAas.....",
        ".....sacAAs.....",
        "......ssss......",
        "....G5lLl6Go....",
        "...G1.......3o..",
        "..G1.........3..",
        "..G1.........3..",
        "..Gh1.......34..",
        "...G11222333o...",
        "....oo2233oo....",
        "................",
        "................",
        "................",
    ], dict(s="gold.4", A="legendary.2", a="legendary.1", c="cyan.4", G="gold.3", h="gold.5", **{"1": "gold.3",
            "2": "gold.2", "3": "gold.1", "4": "gold.0", "5": "gold.4", "6": "gold.3"}, **LEG),
        "Caravan guide's ring: a worn brass band in a gold bezel holding an amber stone; a thin sky-blue mirage\n"
        "shimmers across the stone.", "o"),
    ("accessory", "windup_key_amulet", [
        "..c..........c..",
        "...c........c...",
        "....c......c....",
        ".....cc..cc.....",
        ".......cc.......",
        "......GGGG......",
        ".....GghhgG.....",
        ".....Gh..gG.....",
        ".....GghhgG.....",
        "......GGGG......",
        ".......Gg.......",
        ".......Gg..y....",
        ".......GgyYl....",
        ".......GgGG.....",
        ".......GgG......",
        "........gGG.....",
    ], dict(c="steel.2", G="gold.3", g="gold.1", h="gold.4", y="gold.5", Y="lightning.1", **LEG),
        "Windup key amulet: a brass clock key on a fine steel chain - round bow, long shaft, stepped bit - with the\n"
        "little yellow songbird that pops out when bumped peeking from the shaft.", "c"),
    ("accessory", "founder_ring", [
        "................",
        "................",
        ".......LlL......",
        "....DDdlLjdD....",
        "...Dd.....dD....",
        "..Dd.......dD...",
        "..D.........D...",
        "..Dd........dD..",
        "..dD........D...",
        "...Dd......dD...",
        "...dDDd..dDD....",
        "......dDDd.d....",
        "...........D....",
        "...........j....",
        "................",
        "................",
    ], dict(D="ash.3", d="ash.1", **LEG),
        "Founder's ring: a lumpy, lopsided iron ring cast from the spill round a bell mould, a drip of metal set\n"
        "hard on one side and a legendary-orange spot still glowing in the pour seam."),
    ("accessory", "loose_ring", [
        "................",
        "................",
        "......vVVv......",
        ".....vVhVVv.....",
        ".....GvVVvG.....",
        "....G5llLL6G....",
        "...G1......3G...",
        "..G1........3G..",
        "..G1.........3..",
        "..G1.........3..",
        "..Gh1.......33..",
        "...G1.....2333..",
        "....G11222333...",
        ".....GG2233.....",
        "................",
        "................",
    ], dict(v="vio.1", V="vio.2", h="vio.4", G="gold.3", **{"1": "gold.3", "2": "gold.2", "3": "gold.1",
            "5": "gold.4", "6": "gold.3"}, **LEG),
        "Loose ring: Velkar's ring, too big for any finger - a wide gold band worn thin on one side only, a dull\n"
        "violet stone and a legendary-orange setting."),
    # ------------------------------------------------------------------ deep miner set
    ("accessory", "deep_miner_ring_a", [
        "................",
        "................",
        "....SSSSSSSS....",
        "...SrsTTTTsrS...",
        "..SsTT....TTsS..",
        "..ST........TS..",
        ".Ss..........sS.",
        ".Sr..........rS.",
        ".Ss..........sS.",
        ".Sr..........rS.",
        "..Ss........sS..",
        "..SsT......TsS..",
        "...SrsTTTTsrS...",
        "....SSSSSSSS....",
        "................",
        "................",
    ], dict(S="steel.1", s="steel.2", r="steel.3", **SETC),
        "Deep miner's iron ring: a thick riveted iron band like a pit-prop collar, a set-teal lamp-oil stripe\n"
        "round it."),
    ("accessory", "deep_miner_ring_b", [
        "................",
        "................",
        "................",
        "......tTTt......",
        "....CccTTccC....",
        "...Cc......cC...",
        "..Cc........cC..",
        "..C..........C..",
        "..Cv.........C..",
        "..vC........Cv..",
        "...Cc......cC...",
        "....CvcccccC....",
        "......CCvC......",
        "................",
        "................",
        "................",
    ], dict(C="rust.2", c="bronze.3", v="uncommon.1", **SETC),
        "Deep miner's copper ring: a plain copper band gone green in the damp, a set-teal enamel tally mark on top."),
    ("accessory", "deep_miner_amulet", [
        "..k..........k..",
        "...k........k...",
        "....k......k....",
        ".....k....k.....",
        "......k..k......",
        ".......kk.......",
        ".......tT.......",
        ".......GGG......",
        "..GGGGGGhhG.....",
        ".GhhhhhhhggGG...",
        ".GgggggggbbggG..",
        ".GGGGGGGgggggG..",
        "........GggggG..",
        "........GGggGG..",
        ".........GGGG...",
    ], dict(k="leather.1", G="bronze.2", g="bronze.1", h="bronze.3", b="ink.1", **SETC),
        "Deep miner's whistle: a dented brass pea whistle on a leather cord, a set-teal bead at the loop.", "kb"),
    ("relic", "deep_miner_relic", [
        ".......GG.......",
        "......G..G......",
        ".......GG.......",
        ".....GGGGGG.....",
        "....GhggggGG....",
        ".....mMmMmM.....",
        ".....Mm..mM.....",
        ".....mM.fMm.....",
        ".....MmfYmM.....",
        ".....mMfYMm.....",
        ".....MmMmMm.....",
        "....TTTTTTTT....",
        "....GhgggggG....",
        "....GhgggggG....",
        "....GGGGGGGG....",
        "................",
    ], dict(G="bronze.2", g="bronze.1", h="bronze.3", m="steel.2", M="steel.1", f="fire.1", Y="fire.2", T="set.2"),
        "Deep miner's safety lamp: a brass Davy lamp - hanging hook, brass cap, wire gauze chimney round a small\n"
        "flame, set-teal band over the brass oil pot."),
]


def icons():
    out = []
    for cat, ident, rows, keys, note, *noline in ICONS:
        rows = list(rows) + ["................"] * (16 - len(rows))
        out.append(Icon(f"{cat}/{ident}", rows, keys, note, noline=noline[0] if noline else ""))
    return out


def build_all(pal, preview_only, preview):
    out = []
    for ic in icons():
        px = ic.pixels()
        if not preview_only:
            p = SPRITES / f"{ic.sprite}.yml"
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(ic.yaml().replace("misc_items.py (hand-drawn rows)", "gear_unique.py (gear_unique_icons.py)"),
                         encoding="utf-8")
        out.append((ic.id, px, ic.keys))
    return out


def yml_entries():
    return [f"  {ic.id.split('/')[0]}/{ic.id.split('/')[1]}: {{texture: {{sprite: {ic.sprite}}}}}" for ic in icons()]
