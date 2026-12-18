"""Cantor (울림사제) skill motifs - 12x12 grids on the set-teal plate (keys: skill_icons.py KEYS).

Visual language: gold bells (gold ramp, lit left), holy light (holy ramp, no outline), teal resonance rings
(set ramp), healing = xp green, judgment = gold chains / blades.
"""
from skill_icons_reg import icon, ult

C = "cantor"


@icon(C, "holy_smite", "Holy Smite - a bellhammer wreathed in holy light.", noline="Hh")
def _():
    return [
        "......h.h...",
        "....h.UG..h.",
        ".....GGGg...",
        "...hGGggQh..",
        "....GggQq...",
        "...GGgQQqq..",
        "..h.qQQqq.h.",
        "....8..q....",
        "...8..h.h...",
        "..8.........",
        ".8..........",
        "Q...........",
    ]


@icon(C, "healing_chant", "Healing Chant - a sung note over a green healing cross.", noline="")
def _():
    return [
        "............",
        "..EE...G....",
        "..Ee...GG...",
        "EEEEeu.G.G..",
        "Eeeeuu.G..G.",
        "..eu...G..g.",
        "..uu...G....",
        ".....UGG....",
        "....GGgQ....",
        "....QgQq....",
        ".....qq.....",
        "............",
    ]


@icon(C, "bell_of_judgment", "Bell of Judgment - a golden bell high in the sky, three shafts of light striking the ground below.",
      noline="Hh")
def _():
    return [
        ".....GG.....",
        "....GGGg....",
        "...GGggQ....",
        "...GgggQq...",
        "..qQQQQQqq..",
        ".....qq.....",
        "..h..H..h...",
        "..H..H..H...",
        "..h..H..h...",
        "..H..h..H...",
        ".hWh.H.hWh..",
        "..h.hWh.h...",
    ]


@icon(C, "warding_toll", "Warding Toll - a bell held inside a teal ward ring.", noline="")
def _():
    return [
        "....TTTT....",
        "..TT....tt..",
        ".T...GG...t.",
        ".T..GGGg..t.",
        "T..GGggQ...s",
        "T..GggQq...s",
        "T.GGggQQq..s",
        "t.qQQQQqq..s",
        ".t...q....s.",
        ".t........s.",
        "..ss....ss..",
        "....ssss....",
    ]


@icon(C, "purify", "Purify - a clear droplet shaking off blots of violet taint, flecks of light where they were.",
      keys={"B": "vio.3", "D": "vio.2", "S": "vio.1"}, noline="")
def _():
    return [
        ".....W......",
        ".....I......",
        "....IIi...BD",
        "...IWIii..DS",
        "..IWIiiij...",
        "BD.IiiiijW..",
        "DS.iiiijj...",
        "...iiijjj...",
        "....jjjj....",
        "..W.......BD",
        "BD........DS",
        "DS..........",
    ]


@icon(C, "resonance_hymn", "Resonance Hymn - notes turning in a teal ring.", noline="bHh")
def _():
    return [
        ".....G......",
        ".....G......",
        "...UGGbb....",
        "..bQqQ..bb..",
        ".b........G.",
        ".b........G.",
        ".b..H...UGG.",
        ".b.hHh..QgQ.",
        "..G.H..bqqb.",
        "..G......b..",
        "UGG.bbbbb...",
        "QgQ.........",
    ]


@icon(C, "echo_wave", "Echo Wave - a bell sending three arcs of sound forward.", noline="")
def _():
    return [
        "............",
        "........t...",
        "..GG..t..t..",
        ".GGGg..t..t.",
        ".GggQ..T..T.",
        ".GggQq.T..T.",
        "GGggQQ.T..T.",
        "qQQQqq.t..t.",
        "...q..t..t..",
        "........t...",
        "............",
        "............",
    ]


@icon(C, "guardian_totem", "Guardian Totem - a little bell tower on a stone plinth, teal rune glowing.", noline="")
def _():
    return [
        ".....Q......",
        "....QgQ.....",
        "...QgggQ....",
        "...AaaaA....",
        "...Ar.rA....",
        "...ArGra....",
        "...AqQqa....",
        "...AAaaa....",
        "...AtTta....",
        "...Aaaa5....",
        "..AAaa555...",
        "..aa5555....",
    ]


@icon(C, "hymn_of_valor", "Hymn of Valor - a golden note before a red sword.", noline="")
def _():
    return [
        "..........R.",
        ".........RP.",
        "........RPp.",
        ".......RPp..",
        "..GGGGRPp...",
        "..G..GPp....",
        "..G..Gp.....",
        "..G.qGGq....",
        "UGG.UGGQ....",
        "GgQ.GgQq....",
        "Qqq.Qqq.....",
        "............",
    ]


@icon(C, "sanctuary", "Sanctuary - a golden circle on the ground, a pillar of light rising from it.", noline="Hh")
def _():
    return [
        "....hHHh....",
        "....hHHh....",
        "....hHHh....",
        "....hHHh....",
        "....hHHh....",
        "...hHHHHh...",
        "..GGGHHGGG..",
        ".G..hHHh..g.",
        "G...hhhh...Q",
        ".Q........Q.",
        "..QQqqqqQQ..",
        "............",
    ]


@icon(C, "choir_of_light", "Choir of Light - five small bells in a ring round a white light.", noline="Hh")
def _():
    return [
        ".....G......",
        "....GgQ.....",
        "....qQq.....",
        ".G...h...G..",
        "GgQ.hHh.GgQ.",
        "qQqhHHHhqQq.",
        "....hHh.....",
        "..G..h..G...",
        ".GgQ...GgQ..",
        ".qQq...qQq..",
        "............",
        "............",
    ]


@icon(C, "verdict", "Verdict - a bellhammer coming down on a golden cross sigil, light flaring at the blow.", noline="Hh")
def _():
    return [
        "..........98",
        ".........89.",
        "..UGgQ..89..",
        ".UGggQq89...",
        ".GggQQq9....",
        "..qQQqq.....",
        ".h..HH..h...",
        "....UG......",
        ".UUUUGGGgg..",
        ".gGGGGgggQ..",
        "....Gg......",
        "....gQ......",
    ]


@icon(C, "chains_of_judgment", "Chains of Judgment - two golden chains crossed tight over a bound ring.", noline="")
def _():
    return [
        "G.........G.",
        ".g..tttt.g..",
        "..Gt....Gt..",
        ".t.g...g..t.",
        ".t..G.G...t.",
        ".t...g....t.",
        ".t..G.G...t.",
        ".t.g...g..t.",
        "..Gt....Gt..",
        ".g..tttt.g..",
        "G.........G.",
        "............",
    ]


@icon(C, "final_sentence", "Final Sentence - a golden blade falling on a cracked bell.", noline="")
def _():
    return [
        ".....UG.....",
        "...qGUGgq...",
        ".....Hh.....",
        ".....Hh.....",
        ".....Hh.....",
        ".....Hh.....",
        "......h.....",
        "....GU.QQ...",
        "...GUgrgQq..",
        "...GggrQQq..",
        "..GGgQQrQQq.",
        ".qQQQQrQQqq.",
    ]


@ult(C, "grand_toll", "Grand Toll - a great bell in the sky, three golden sound rings spreading below.", noline="")
def _():
    return [
        ".....GG.....",
        "....GUGg....",
        "...GGggQ....",
        "...GgggQ....",
        "..GGgggQq...",
        "..qQQQQqq...",
        "....q.......",
        "..g......g..",
        "...gGGGGg...",
        "Q..........Q",
        ".QqqGGGGqqQ.",
        "............",
    ]
