"""Spec crests (gui/spec/<id>) - 12x12 motifs inside the round class-colour medallion (skill_icons.medallion).

Metal crest on the dark field: steel / gold / bronze emblems, one accent colour each. Keep the motif inside the
circle (radius ~5 from the centre 5.5, 5.5): the 12x12 corners sit on the rim.
"""
from skill_icons_reg import spec

V, S, A, K = "vanguard", "seeker", "arcanist", "cantor"


@spec(V, "breaker", "Breaker - a great hammer driving into a cracked boulder, three shards thrown off.")
def _():
    return [
        "............",
        "...1111.....",
        "..122223.98.",
        "..122223980.",
        "..23333498..",
        "...4..980...",
        ".A...980..A.",
        "..AaaPA.....",
        ".AAa5dP5a.A.",
        ".Aa55dR55a..",
        "..a55dP56...",
        "....666.....",
    ]


@spec(V, "guardian", "Guardian - a tower shield seen face on, a resonance ring at its heart.")
def _():
    return [
        "............",
        "...111112...",
        "..1RRPPPp3..",
        "..1RPccPp3..",
        "..1PcPPbp3..",
        "..1PcPPbp3..",
        "..1PPbbpd3..",
        "..2Ppppdd3..",
        "..2ppppdd3..",
        "...2pddd3...",
        "....2333....",
        "............",
    ]


@spec(S, "sniper", "Sniper - an arrowhead held in the cross-hairs of a scope.")
def _():
    return [
        ".....3......",
        "...33333....",
        "..3..3..3...",
        ".3...1...3..",
        ".3..121..3..",
        "3333121.3333",
        ".3..2W3..3..",
        ".3...8...3..",
        "..3..8..3...",
        "...33333....",
        ".....3......",
        "............",
    ]


@spec(S, "trapper", "Trapper - a sprung iron trap beside a green poison vial.")
def _():
    return [
        "............",
        ".......WW...",
        "........0...",
        "......IEEI..",
        "..1..IEEeuI.",
        ".12W.IEeeuI.",
        ".2W..IeuumI.",
        ".2W2..IIII..",
        ".3W.W.W.3...",
        "..3W.W.W3...",
        "...334333...",
        "............",
    ]


@spec(A, "elementalist", "Elementalist - flame, ice crystal and lightning set in a triangle.", noline="")
def _():
    return [
        ".....F......",
        "....FYF.....",
        "....FYLF....",
        "...fFYYFf...",
        "....fFFf....",
        "............",
        ".I.......l..",
        "IIi.....lL..",
        "Iij....lLl..",
        ".ij.....lL..",
        "..j.....l...",
        "............",
    ]


@spec(A, "chronomancer", "Chronomancer - a tilted hourglass, violet sand running down.", noline="")
def _():
    return [
        "............",
        "...UGGGGGg..",
        "...Q.wwww.q.",
        "...QwVVVwq..",
        "...Q.wVw.q..",
        "...Q..V..q..",
        "..Q..wVw.q..",
        "..Q.w.v.wq..",
        "..QwVVVVwq..",
        "..QwVVVVwq..",
        "..UGGGGGg...",
        "............",
    ]


@spec(K, "hymnist", "Hymnist - a small gold bell over an open hymn book.")
def _():
    return [
        "............",
        ".....GG.....",
        "....GUGg....",
        "....GggQ....",
        "...GGggQq...",
        "...qQQQqq...",
        ".WWWWW.WWwww",
        ".WaaaaWaaaw.",
        ".WWWWWWwwww.",
        ".WaaaaWaaaw.",
        ".WWWWWWwwww.",
        "...KKKKKK...",
    ]


@spec(K, "judicator", "Judicator - a pair of scales whose post is an upright bellhammer, its head the fulcrum.")
def _():
    return [
        "....UGGg....",
        "....GggQ....",
        ".GggggQQqqQ.",
        "..q..89..q..",
        ".q.q.89.q.q.",
        "q...q89q...q",
        "GgggQ89GgggQ",
        ".qqq.89.qqq.",
        ".....89.....",
        ".....89.....",
        "...GGggQQ...",
        "..qqqqqqqq..",
    ]
