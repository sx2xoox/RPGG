"""Arcanist (아르카나) skill motifs - 12x12 grids on the rare-blue plate (keys: skill_icons.py KEYS).

Visual language: element ramps (fire / frost / lightning / void), resonance crystal (cyan + mp), time magic =
void-element violet with gold clockwork.
"""
from skill_icons_reg import icon, ult

C = "arcanist"


@icon(C, "fireball", "Fireball - a white-hot fire orb trailing flame.", noline="f")
def _():
    return [
        "............",
        ".......fFf..",
        "......FYYFf.",
        ".....FYLLYF.",
        "....fYLLLYF.",
        "...fFYLLYFf.",
        "..fFFYYYFf..",
        ".fF.fFFFf...",
        ".F..f.ff....",
        "f..f........",
        ".f..........",
        "............",
    ]


@icon(C, "frost_lance", "Frost Lance - a faceted ice spear flying point first.", noline="W")
def _():
    return [
        "...........W",
        "........IIW.",
        ".......IIIi.",
        "......IIiij.",
        "....W.iIij..",
        ".....Iiij...",
        "....j.ij.j..",
        "....ij......",
        "...ij.......",
        "..ij....W...",
        ".Ij.........",
        ".jj.........",
    ]


@icon(C, "chain_lightning", "Chain Lightning - a forked bolt leaping between three struck marks.", noline="")
def _():
    return [
        "............",
        ".....L......",
        "....LWL.....",
        "....lLLl....",
        "...ll..ll...",
        "...l....ll..",
        "...ll..lL.L.",
        "..ll.....LWL",
        "..l.......L.",
        ".L..........",
        "LWL.........",
        ".L..........",
    ]


@icon(C, "blink", "Blink - two violet afterimages with an arrow leaping between them.", noline="")
def _():
    return [
        "............",
        ".x.......V..",
        "xzx.....VvV.",
        ".x...C...v..",
        "xzx..CC.vVv.",
        "x.xCCCCCvVv.",
        "x.x..CC.vVv.",
        "z.z..C..v.v.",
        "x.x.....v.v.",
        "z.z.....V.V.",
        "............",
        "............",
    ]


@icon(C, "arcane_burst", "Arcane Burst - a violet shockwave bursting from a bright core.", noline="v")
def _():
    return [
        ".....v......",
        "..v..v..v...",
        "...vVVVVv...",
        "..vVx..xVv..",
        "..Vx.WW.xV..",
        "vvV.WVVW.Vvv",
        "..Vx.WW.xV..",
        "..vVx..xVv..",
        "...vVVVVv...",
        "..v..v..v...",
        ".....v......",
        "............",
    ]


@icon(C, "time_warp", "Time Warp - a clock face twisted into a violet spiral.", noline="")
def _():
    return [
        "....vvvv....",
        "..vvzWzzvv..",
        ".vzzzzzzzzx.",
        ".vzzVVVzzzx.",
        "vzzVzzzVzzzx",
        "vWzVzWVzVzWx",
        "vzzzVVzzVzzx",
        "vzzzzzzVzzzx",
        ".vzVzzzVzzx.",
        ".xzzVVVzzzx.",
        "..xxzWzzxx..",
        "....xxxx....",
    ]


@icon(C, "meteor", "Meteor - a burning boulder plunging at a slant.", noline="f")
def _():
    return [
        ".........f.f",
        "........fFf.",
        ".......fFYF.",
        "......fFYYf.",
        ".....fFYYF..",
        "...AAAFYF...",
        "..AaaPaFf...",
        ".Aaa5Pa5....",
        ".a5PP556....",
        ".556d566....",
        "..5666......",
        "............",
    ]


@icon(C, "resonance_beam", "Resonance Beam - a white-blue ray streaming from a resonance crystal.", noline="MIX")
def _():
    return [
        "............",
        "............",
        ".C......MXXM",
        ".Cc...MMIIIM",
        "CCbcMMIWWWWI",
        "CbbnIWWWWWWW",
        "bbnnMIWWWWWI",
        "bnN..MMIIIIM",
        ".nN.....MXXM",
        ".N..........",
        "............",
        "............",
    ]


@icon(C, "flame_wave", "Flame Wave - a fan of fire sweeping forward.", noline="f")
def _():
    return [
        "........f...",
        ".......fFf.f",
        "......fFYFfF",
        ".....fFYYFYF",
        "....fFYLYFYF",
        "...fFYLLYYF.",
        "..fFYLLYYF..",
        "...fFYLLYYF.",
        "....fFYLYFYF",
        ".....fFYYFYF",
        "......fFYFfF",
        ".......fFf.f",
    ]


@icon(C, "glacial_spike", "Glacial Spike - a great sky-blue ice spike thrust slantwise from the ground.", noline="W")
def _():
    return [
        "..........W.",
        ".........Ii.",
        "........IIj.",
        ".......IIij.",
        "......IIijj.",
        ".....IIiij..",
        "....IIiijj..",
        "..I.IiijjI..",
        ".Ii.IijjIij.",
        "AIiAIijAIijA",
        "aaaaaaaaaaaa",
        "555555555555",
    ]


@icon(C, "storm_call", "Storm Call - three bolts falling from a dark storm cloud.", noline="")
def _():
    return [
        "...aaaa.....",
        "..a5555a.a..",
        ".a5566655a5.",
        "a556666665a.",
        ".a66666666..",
        "..L..L..L...",
        "..l..lL.l...",
        ".L..L..L.L..",
        ".l..l..l.l..",
        "..L..L..L...",
        "..l..l...l..",
        "............",
    ]


@icon(C, "temporal_lance", "Temporal Lance - a violet lance forged as an ornate clock hand: pierced moon ring, spade tip, gold pivot.",
      noline="")
def _():
    return [
        ".........VV.",
        "........VVvV",
        ".......Vv.vx",
        "........vvx.",
        ".......vx...",
        "......vx....",
        ".....vx.....",
        "....vx......",
        "..GGx.......",
        ".GgzG.......",
        ".GzqG.......",
        "x.GG........",
    ]


@icon(C, "accelerate", "Accelerate - a clock face tilted forward, three speed lines behind.", noline="c")
def _():
    return [
        "............",
        "......GGGG..",
        ".....GWWWWG.",
        "cc..GWWzWWWg",
        "...GWWWzWWWg",
        "ccc.GWWzWWg.",
        "...GWWWWzxWg",
        "cc.GWWWWWWg.",
        "...GWWWWWg..",
        "....ggWWg...",
        "......gg....",
        "............",
    ]


@icon(C, "time_collapse", "Time Collapse - a clock face caving in on itself along violet cracks.", noline="")
def _():
    return [
        "....GGGG....",
        "..GgWWWWgG..",
        ".GWWWWxWWWg.",
        ".gWxWWxWxWg.",
        "GWWWxVxxWWWg",
        "gWxxVrrVxxWg",
        "gWWWVrrVWWWg",
        "gWWxxVVxxWWg",
        ".gWxWWxWxWg.",
        ".gWWWWxWWWg.",
        "..qgWWWWgq..",
        "....qqqq....",
    ]


@ult(C, "singularity", "Singularity - a black core wrapped in a violet accretion disc, matter spiralling in.", noline="V")
def _():
    return [
        "..V......V..",
        "....vvvv....",
        "...vrrrrx...",
        "..vrrrrrrx..",
        ".VvrrrrrrxV.",
        "VvVrrrrrrxvV",
        "vVVVVWWVVVVv",
        ".vxxrrrrxxv.",
        "...xrrrrx...",
        "....xxxx....",
        ".V........V.",
        "............",
    ]
