"""Vanguard (워리어) skill motifs - 12x12 grids on the hp-red plate (keys: tools/pack/art/skill_icons.py KEYS).

Visual language: steel greatsword / heater shield, red resonance energy (hp ramp), stone ground (ash ramp).
"""
from skill_icons_reg import icon, ult

C = "vanguard"


@icon(C, "earth_cleave", "Earth Cleave - a red crescent swept flat across split ground.")
def _():
    return [
        "..........1.",
        ".........12.",
        "W.......123.",
        "Rp.....G23..",
        ".RPp..pGG...",
        "..RRPPPq....",
        "...WRRR.....",
        "............",
        "AAAAAdPAAAAA",
        "aaaa5pRd5aaa",
        "55556dPp6555",
        "66667.pd7666",
    ]


@icon(C, "charge_slash", "Charge Slash - a greatsword thrust forward, dust streaming behind.", noline="wa")
def _():
    return [
        "............",
        "............",
        "..........11",
        ".........112",
        ".....G.11223",
        "ww...G11223.",
        ".....G2233..",
        "www99G33....",
        "...Q0g......",
        "............",
        ".a.a.aa.....",
        "aaaaaa......",
    ]


@icon(C, "resonant_guard", "Resonant Guard - a heater shield girdled by a cyan resonance ring.")
def _():
    return [
        "............",
        "...111123...",
        "...1RPPp3...",
        ".n.1PPPp3.n.",
        "n..1PPpp3..n",
        "b..1Pppd3..b",
        "b..2ppdd3..b",
        "c...2pd3...c",
        ".cC.2dd3.cc.",
        "..cCCCCCcc..",
        "......3.....",
        "............",
    ]


@icon(C, "whirlwind", "Whirlwind - two blades leaving a ring of afterimages.", noline="PRW")
def _():
    return [
        "............",
        "...PRRWW....",
        "..PR.....1..",
        ".PR.....12..",
        ".P.....123..",
        "......123...",
        "....G123....",
        ".....G....P.",
        "....9.g..RP.",
        "...0....RP..",
        "..QWWRRP....",
        "............",
    ]


@icon(C, "taunting_roar", "Taunting Roar - a great helm bellowing red sound waves.")
def _():
    return [
        "............",
        ".1112.......",
        "112223...P..",
        "1222223.P.P.",
        "1rrrrr3.P..P",
        "1222223.P..P",
        "12rrr23.P..P",
        "1rpPpr3.P..P",
        "12rrr23.P.P.",
        ".12223...P..",
        "..333.......",
        "............",
    ]


@icon(C, "leap_slam", "Leap Slam - a greatsword driven point-first into cracking ground.")
def _():
    return [
        ".....90.....",
        ".....Q0.....",
        "...GGGGgq...",
        ".....12.....",
        ".w...12...w.",
        ".w...12...w.",
        ".....12.....",
        "..A..12..A..",
        ".....12.....",
        ".a...23...a.",
        "AAAAd3.dAAAA",
        "5556Pp.P6555",
    ]


@icon(C, "fissure", "Fissure - a glowing crack racing forward, stones thrown up.")
def _():
    return [
        "............",
        "..AA.....A..",
        "..a5....Aa..",
        ".........5..",
        "....a.......",
        "......p.....",
        "AAAAAAPdAAAA",
        "aaaaaaRpaaaa",
        "aaaaaPRaaaaa",
        "5555dRPd5555",
        "55555pRPd555",
        "6666dPRRPd66",
    ]


@icon(C, "wardens_resolve", "Warden's Resolve - a golden bell with light rising from it.", noline="Hh")
def _():
    return [
        "..h..H..h...",
        "..h..H..h...",
        ".....H......",
        ".....GG.....",
        "....GGGg....",
        "...GGggQ....",
        "...GggQQ....",
        "...GggQq....",
        "..GGggQQq...",
        ".GGgggQQqq..",
        ".qQQQQQqqq..",
        ".....q......",
    ]


@icon(C, "shatter_strike", "Shatter Strike - a hammer head splitting a boulder, shards flying.")
def _():
    return [
        "..........89",
        ".........89.",
        ".111112.89..",
        ".1222238....",
        ".1222230....",
        ".2333334....",
        ".A...W...A..",
        "..AaaPAAa...",
        ".AAa5dR55a..",
        ".Aa55.P555a.",
        ".a556dP5556.",
        "..666...666.",
    ]


@icon(C, "quake", "Quake - stone pillars thrust up through ground split by two concentric red cracks.")
def _():
    return [
        "............",
        ".....1......",
        "....1A5.....",
        ".1..Aa5..1..",
        ".A5.Aa5.1A5.",
        ".a5.Aa5.Aa5.",
        ".a5.Aa5.Aa5.",
        "..aa5aa5aa..",
        ".a5pPRRPp5a.",
        "a5P5a55a5P5a",
        "a5ppPPPPpp56",
        ".5566556665.",
    ]


@icon(C, "cataclysm", "Cataclysm - a red lava pillar erupting from a great rift.", noline="")
def _():
    return [
        "..p..Y..p...",
        ".P.FYYYF.P..",
        "..PFYLYYFP..",
        "...PFYYFP...",
        "....FYYF....",
        "....pFYF....",
        "....FYFp..A.",
        ".A..FYYF....",
        "AAAAApYpAAAA",
        "aaaa5FYF5aaa",
        "5555dPYPd555",
        "6666dpFpd666",
    ]


@icon(C, "bulwark_bash", "Bulwark Bash - a shield rim slammed forward into an impact burst.", noline="wW")
def _():
    return [
        "............",
        "...1112.....",
        "..1RPP23..W.",
        "w.1PPp23.W..",
        ".1RPpp23W...",
        "w1PPpd23WWW.",
        ".1Ppdd23W...",
        "w.2pdd3..W..",
        "..2dd3....W.",
        "...23.......",
        "............",
        "............",
    ]


@icon(C, "aegis_wall", "Aegis Wall - three translucent cyan barrier panes standing one behind another.")
def _():
    return [
        "nnnnn.......",
        "nNNNN.......",
        "nNNbbbbb....",
        "nNNbnNnN....",
        "nNNbnNCCCCCC",
        "nNNbnNCCbbbn",
        "nNNbnNCbCbbn",
        "nNNbnnCbbbbn",
        "...bnnCbbbbn",
        "...bNNCbbbcn",
        "......Cbbbbn",
        "......Cnnnnn",
    ]


@icon(C, "retribution", "Retribution - a golden counter-wave bursting out from behind a shield.", noline="GgQ")
def _():
    return [
        "G....G....G.",
        ".g...g...g..",
        "..g..g..g...",
        "...1112.....",
        "GggRPP23ggG.",
        "...1PPp3....",
        "...1Ppp3....",
        "..g2ppd3g...",
        ".g..2d3..g..",
        "G...g3g...G.",
        ".....g......",
        ".....G......",
    ]


@ult(C, "titans_fall", "Titan's Fall - a colossal greatsword plunging point-first, a red shock ring below.")
def _():
    return [
        ".....90.....",
        "..QGGGGGGq..",
        "....1223....",
        "....1P23....",
        "....12P3....",
        "....1P23....",
        "....12P3....",
        "....1223....",
        ".....12.....",
        "..PPP12PPP..",
        ".P...3....P.",
        "..RRRRRRRR..",
    ]
