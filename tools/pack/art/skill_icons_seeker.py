"""Seeker (윈드체이서) skill motifs - 12x12 grids on the uncommon-green plate (keys: skill_icons.py KEYS).

Visual language: ash-wood arrows (wood 8/9) with steel heads and green fletching (xp E/e), red targets,
leather / steel trap hardware, poison = xp green.
"""
from skill_icons_reg import icon, ult

C = "seeker"


@icon(C, "piercing_shot", "Piercing Shot - a glowing arrow run clean through three red targets.", noline="")
def _():
    return [
        "............",
        "............",
        "............",
        "..P...P...P.",
        ".PRP.PRP.P2.",
        "WLLLLLLLLL11",
        ".pPd.pPd.p3.",
        "..d...d...d.",
        "............",
        "............",
        "............",
        "............",
    ]


@icon(C, "rapid_volley", "Rapid Volley - three arrows loosed side by side.")
def _():
    return [
        "............",
        ".w......2...",
        "W8888888811.",
        ".w......3...",
        "............",
        "..w......2..",
        ".W8888888811",
        "..w......3..",
        "............",
        ".w......2...",
        "W8888888811.",
        ".w......3...",
    ]


@icon(C, "shadow_leap", "Shadow Leap - a cloaked figure vaulting backwards out of a smoke burst, motion arc overhead.",
      keys={"D": "steel.1", "S": "steel.2", "B": "ash.4"}, noline="w")
def _():
    return [
        "....wwwww...",
        "..ww.....w..",
        ".w..SS....w.",
        "w..SDDS.....",
        "....DD......",
        "..SDDDDDS2..",
        ".eeDD3......",
        "eue.DD..B...",
        "u..DD.DD.BB.",
        "..DD..BaBaaB",
        ".....BaaaaaA",
        "......a5555a",
    ]


@icon(C, "venom_arrow", "Venom Arrow - a steel broadhead flying up-right, beaded and dripping with green venom.",
      keys={"B": "xp.3"}, noline="")
def _():
    return [
        "........111W",
        ".........E11",
        "........E.E2",
        ".......9...2",
        "......9..E..",
        ".....9...u..",
        "....9.......",
        "...9...E....",
        "..9....u....",
        "WW..........",
        ".WW.........",
        "............",
    ]


@icon(C, "arrow_rain", "Arrow Rain - a slanting shower of arrows falling from above.")
def _():
    return [
        ".e....e.....",
        "..9....9..e.",
        "...9....9..9",
        "....3....3..",
        ".e...2....2.",
        "..9..e....e.",
        "...9..9.....",
        "....3..9....",
        ".....2..3...",
        "........2...",
        "AAaAAAAaAAAA",
        "aa5aaaa5aaa5",
    ]


@icon(C, "snare_trap", "Snare Trap - a steel jaw trap sprung open, teeth bared.")
def _():
    return [
        "............",
        "....2323....",
        "...2W.W.3...",
        "..2W....W3..",
        ".22......33.",
        "12W.4144.W34",
        "23..4334..34",
        ".22W.....33.",
        "..3W.W.W.3..",
        "...333333...",
        "......4.....",
        "......3.4...",
    ]


@icon(C, "hunters_mark", "Hunter's Mark - an eye whose iris is a yellow target.", noline="")
def _():
    return [
        ".....l......",
        ".....l......",
        "...wwwww....",
        "..wWlllWw...",
        ".wWlLrLlWw..",
        "llWlrPrlWwll",
        ".wWlLrLlWw..",
        "..wwlllww...",
        "...wwwww....",
        ".....l......",
        ".....l......",
        "............",
    ]


@icon(C, "explosive_arrow", "Explosive Arrow - an arrow carrying a powder keg, its fuse sparking.", noline="YL")
def _():
    return [
        "........L...",
        ".......Y.L..",
        "........F...",
        ".......0....",
        ".....RPP.12.",
        "....RPPpd23.",
        "....GgGgG...",
        "....PPpdd...",
        "...8.ppd....",
        "..8.........",
        "Ee..........",
        ".e..........",
    ]


@icon(C, "deadeye_shot", "Deadeye Shot - a bright arrow through the heart of an eye-shaped scope.", noline="L")
def _():
    return [
        "............",
        "....3333....",
        "..33....33L.",
        ".3...ii..L3.",
        "3...iIIiL..3",
        "3..iIW.L...3",
        "3...iLLi...3",
        "3..LLIi...3.",
        ".3L..i...3..",
        ".L33....33..",
        "E...3333....",
        "............",
    ]


@icon(C, "crippling_shot", "Crippling Shot - an arrow in the hamstring, a chain dragging below.", keys={"B": "leather.2"})
def _():
    return [
        "...WW.......",
        "...BB.......",
        "...BB...21..",
        "...BB..9.3..",
        "...BBP9.....",
        "...BPd......",
        "..9BB.......",
        ".9.BBB......",
        "...0BBBB....",
        "...0000.33..",
        "......3..3..",
        ".......33...",
    ]


@icon(C, "killshot", "Killshot - an arrow in the dead centre of a red skull target.")
def _():
    return [
        "...pPPPp....",
        "..pPddPPp...",
        ".pPdWWWdPp..",
        ".PdWWWWWdP..",
        ".PdWrWrWdP..",
        ".PdWWWWWdP..",
        ".pPdWwWdPp..",
        "..pPdddPp...",
        "...pPPPp....",
        ".......99...",
        ".........99E",
        "...........e",
    ]


@icon(C, "caltrops", "Caltrops - five four-pronged iron spikes strewn on the ground.")
def _():
    return [
        "............",
        "..1.....1...",
        ".121...121..",
        "..3.....3...",
        ".....1......",
        "....121.....",
        ".1...3...1..",
        "121.....121.",
        ".3...1...3..",
        "....121.....",
        ".....3......",
        "............",
    ]


@icon(C, "poison_cloud", "Poison Cloud - a swollen green cloud with skull bubbles.", noline="")
def _():
    return [
        "........E...",
        "...EE..E.e..",
        "..EeeE..e...",
        ".EeEeeeEe...",
        "EeeeWWeeeEe.",
        "EeeWrWreeeeu",
        "eeeWWWWeeeuu",
        "euueWwWeeuuu",
        ".uuuueeuuuu.",
        "..muuumuum..",
        "....mm.m....",
        "............",
    ]


@icon(C, "blast_trap", "Blast Trap - powder kegs on a pressure plate, the fuse spitting sparks.", noline="YL")
def _():
    return [
        "........L...",
        ".......Y.L..",
        "........F...",
        ".......9....",
        "...RP.RP....",
        "..RPpRPpd...",
        "..PpdPpdd...",
        "..Gpdgpdg...",
        "..PpdPpdd...",
        "1222222223..",
        "2PPPPPPPP3..",
        ".33333333...",
    ]


@ult(C, "storm_of_arrows", "Storm of Arrows - a green sky bow loosing arrows straight down, one yellow lightning stroke.",
     noline="")
def _():
    return [
        "...EEEEEE...",
        ".EEe....eEE.",
        "u.WWWWWWWW.u",
        ".w.w........",
        "..9.....w.w.",
        "..9..L...9..",
        "..9...L..9..",
        ".121.L...9..",
        "..2.L...121.",
        ".....L...2..",
        "....L.......",
        "............",
    ]