"""Menu button models still missing from the pack (docs/modules/quest.md §10.2, economy.md §10.2):
gui/quest/*, gui/journal/tab_*, gui/shop/*, gui/mail/*, gui/bank/shared, gui/market/*.

These are object icons (no enamel plate - the plates belong to gui/feature/* navigation): each is the thing the
spec names, drawn as an item would be (ink outline, light from the top-left), so they read on the dark menu
wells. Shared materials keep the set coherent: parchment notes and letters (parch ramp, faint ink text
lines), red leather for main-story books (hp ramp, gold corners), gold for currency and badges, steel for
weapons and pins. Journal tabs are the same motifs drawn inside the centre 12x12 so they sit in tab seats.
Badges ("ready" ?, "available" !) sit in the top-right 7x7 over a quest note, as the spec places them.
"""
from __future__ import annotations

PARCH = {"P": "parch.5", "p": "parch.4", "q": "parch.3", "r": "parch.2", "l": "parch.1"}
GOLD = {"G": "gold.5", "g": "gold.4", "d": "gold.3", "D": "gold.2", "k": "gold.1"}
RED = {"A": "hp.2", "B": "hp.1", "C": "hp.0"}
STEEL = {"W": "steel.3", "S": "steel.2", "s": "steel.1", "z": "steel.0"}


def pad(rows):
    rows = list(rows) + [""] * (16 - len(rows))
    assert len(rows) == 16, rows
    out = []
    for r in rows:
        assert len(r) <= 16, r
        out.append(r.ljust(16, "."))
    return out


def icons(Icon):
    out = []

    def add(mid, rows, keys, note, **kw):
        out.append(Icon("gui/" + mid, pad(rows), keys, note, **kw))

    # ------------------------------------------------------------------------------------------ quests
    add("quest/main", [
        "",
        "...gAAAAAAAAg...",
        "..CgBBBBBBBBgp..",
        "..CABBBBBBBBBp..",
        "..CABBBBgBBBBp..",
        "..CABBBggdBBBp..",
        "..CABBBggdBBBp..",
        "..CABBggggdBBp..",
        "..CABBBBkBBBBp..",
        "..CABBBBBBBBBp..",
        "..CABBBBBBBBBp..",
        "..CgBBBBBBBBgp..",
        "...gCCCCCCCCgp..",
        "....qqqqqqqqqq..",
    ], dict(RED, **GOLD, **PARCH),
        "Main quest: a red leather book with gilt corners and a small gold bell tooled on its cover, page\n"
        "block showing at the fore-edge.")

    add("quest/side", [
        "",
        "",
        "..........qPp...",
        ".........qPPpr..",
        "........qPPPpr..",
        ".......qPPPpr...",
        "......wwvPpr....",
        ".....qPwwvr.....",
        "....qPPPwr......",
        "...qPPPpr.......",
        "..qrPPpr........",
        "..rqrpr.........",
        "...rqr..........",
        "....r...........",
    ], dict(PARCH, w="hp.2", v="hp.1", P="parch.3", p="parch.2", q="parch.4", r="parch.1"),
        "Side quest: a rolled brown scroll lying on the diagonal, tied round the middle with a twine string.")

    add("quest/tutorial", [
        "",
        "",
        "....hhhhhhh.....",
        "...HhLLLLLLp....",
        "...HhLLLLLLp....",
        "...HhLLbbLLp....",
        "...HhLLbbLLp....",
        "...HhLLLLLLp....",
        "...HhLLLLLLp....",
        "...HhLLLLLLp....",
        "...HHHHHHHHp....",
        "....qqqqqqbq....",
        "..........bc....",
        "..........c.....",
    ], dict(PARCH, h="leather.3", L="leather.2", H="leather.1", b="frost.1", c="frost.0"),
        "Tutorial quest: a small pocket notebook in tan leather with a sky-blue ribbon bookmark hanging out\n"
        "of the bottom.")

    note_k = dict(PARCH, **STEEL, e="uncommon.2", f="uncommon.1", t="hp.2")
    add("quest/daily", [
        "",
        "......W.........",
        "......Ss........",
        "..eeeeseeeee....",
        "..ePPPPPPPPf....",
        "..ePplllllpf....",
        "..ePPPPPPPPf....",
        "..ePpllllPpf....",
        "..ePPPPPPPPf....",
        "..ePplllllpf....",
        "..ePPPPPPPPf....",
        "..ePpppppppf....",
        "..efffffffff....",
    ], note_k, "Daily quest: a parchment note with a green border, pinned up by a single steel pin.")

    add("quest/weekly", [
        "",
        "...W.......W....",
        "...Ss......Ss...",
        ".eeeseeeeeeesee.",
        ".ePPPPPPPPPPPPf.",
        ".ePplllllllllpf.",
        ".ePPPPPPPPPPPPf.",
        ".ePplllllllPPpf.",
        ".ePPPPPPPPPPPPf.",
        ".ePplllllPPttpf.",
        ".ePPPPPPPPtAAtf.",
        ".ePpppppppttBpf.",
        ".efffffffffBfff.",
    ], dict(PARCH, **STEEL, **RED, e="epic.2", f="epic.1", t="hp.2"),
        "Weekly quest: a larger parchment notice pinned at both corners, a violet border and a red wax seal\n"
        "at the bottom right.")

    badge_note = [
        "",
        "",
        "...W............",
        "..eeseeee.......",
        "..ePPPPPf.......",
        "..ePlllpf.......",
        "..ePPPPPf.......",
        "..ePllPpf.......",
        "..ePPPPPf.......",
        "..ePllllf.......",
        "..ePPPPPf.......",
        "..efffff........",
    ]

    def badge(rows, mark):
        g = [list(r.ljust(16, ".")) for r in pad(rows)]
        disc = [
            ".dggg..",
            "dgGGgD.",
            "gGmmGgD",
            "gG.mgdD",
            "gGgmgdD",
            "dgg.gD.",
            ".dDmD..",
        ] if mark == "?" else [
            ".dggg..",
            "dgGmgD.",
            "gGGmgdD",
            "gGGmgdD",
            "gGgggdD",
            "dggmgD.",
            ".dDDD..",
        ]
        for y, r in enumerate(disc):
            for x, ch in enumerate(r):
                if ch != ".":
                    g[1 + y][8 + x] = ch
                elif ch == "." and 0 < x < 6 and 0 < y < 6:
                    g[1 + y][8 + x] = "g"
        return ["".join(r) for r in g]

    bk = dict(PARCH, **STEEL, **GOLD, e="ui.2", f="ui.1", m="ink.1")
    add("quest/ready", badge(badge_note, "?"), bk,
        "Quest ready to turn in: a quest note with a round gold badge in its top-right corner bearing a dark\n"
        "question mark.")
    add("quest/available", badge(badge_note, "!"), bk,
        "Quest available: a quest note with a round gold badge in its top-right corner bearing a dark\n"
        "exclamation mark.")

    add("quest/completed", [
        "",
        "",
        "....hhhhhhhh....",
        "...HhLLLLLLLp...",
        "...HhLLLLLLLp...",
        "...HhLLLLLuup...",
        "...HhLLLLLuxp...",
        "...HhuLLLuxLp...",
        "...HhxuLuxLLp...",
        "...HhLxuxLLLp...",
        "...HhLLxLLLLp...",
        "...HHHHHHHHHp...",
        "....qqqqqqqqq...",
    ], dict(PARCH, h="leather.3", L="leather.2", H="leather.1", u="uncommon.3", x="uncommon.1"),
        "Completed quest: a closed tan book stamped across the cover with a big green check mark.")

    add("quest/turnin", [
        "",
        "..........G.....",
        "......cc.GgG....",
        ".....ccbc.G.....",
        "....cbbbbc......",
        "....bhbbbc...G..",
        "....bhbbbc......",
        "....cbbbcc......",
        ".mmm.cccc.mmm...",
        "mnnnmmmmmmnnnm..",
        "mnnnnnnnnnnnnm..",
        ".mnnnnnnnnnnm...",
        "..mmnnnnnnmm....",
        "....mmmmmm......",
    ], dict(GOLD, b="leather.2", c="leather.1", h="leather.3", m="cloth.2", n="cloth.3"),
        "Turn in: a small leather coin pouch held in an open, cupped palm, two gold glints above it.")

    add("quest/progress", [
        "",
        "...wwwwwwwww....",
        "...vvvvvvvvv....",
        "....e.....f.....",
        "....eggggdf.....",
        ".....egddf......",
        "......edf.......",
        "......edf.......",
        ".....e.d.f......",
        "....e..d..f.....",
        "....e.gdd.f.....",
        "....egggddf.....",
        "...wwwwwwwww....",
        "...vvvvvvvvv....",
    ], dict(GOLD, w="wood.3", v="wood.1", e="frost.1@150", f="frost.0@170"),
        "In progress: an hourglass in a wooden frame with its gold sand half run through.")

    add("quest/reroll", [
        "",
        "....cccccc......",
        "...c......c.....",
        "..c........cc...",
        ".cc...........c.",
        "..c...dggd...ccc",
        "......gGGgD...c.",
        ".....dgGggD.....",
        ".....dggggD.....",
        "......dDDD......",
        ".c..............",
        "ccc...........c.",
        ".c...........c..",
        "..cc........c...",
        "....cccccccc....",
    ], dict(GOLD, c="cyan.3"),
        "Reroll: two cyan arrows chasing each other round a gold coin.")

    add("quest/rewards", [
        "",
        "....G...G.......",
        ".....G.G........",
        "...hhhhhhhhh....",
        "..hLLLLLLLLLh...",
        "..hddddddddddH..",
        "..GGGGGGGGGGG...",
        "..HLLLLSSLLLLH..",
        "..HLLLLWsLLLLH..",
        "..HLLLLLLLLLLH..",
        "..dddddddddddd..",
        "..HLLLLLLLLLLH..",
        "..HHHHHHHHHHHH..",
    ], dict(GOLD, **STEEL, h="wood.3", L="wood.2", H="wood.1"),
        "Quest rewards: a small iron-banded wooden treasure chest with its lid lifted a crack, golden light\n"
        "spilling out of the gap.")

    # ------------------------------------------------------------------------------------------ journal tabs
    add("journal/tab_main", [
        "", "", "",
        "....gAAAAAg.....",
        "...CABBBBBBp....",
        "...CABBgBBBp....",
        "...CABggdBBp....",
        "...CABggdBBp....",
        "...CAggggdBp....",
        "...CABBBBBBp....",
        "...CgBBBBBgp....",
        "....gCCCCCgp....",
        ".....qqqqqqq....",
    ], dict(RED, **GOLD, **PARCH), "Journal tab - main story: a small red book with a gold bell.")

    add("journal/tab_side", [
        "", "", "",
        "..........qPp...",
        ".........qPPpr..",
        "........qPPpr...",
        ".......wwvpr....",
        "......qPwvr.....",
        ".....qPPpr......",
        "....qrPpr.......",
        "....rqrr........",
        ".....r..........",
    ], dict(PARCH, w="hp.2", v="hp.1", P="parch.3", p="parch.2", q="parch.4", r="parch.1"),
        "Journal tab - side stories: a small tied scroll.")

    add("journal/tab_bounty", [
        "", "",
        "......W.........",
        "......Ss........",
        "....eeseee......",
        "....ePPPPf......",
        "....ePllpf......",
        "....ePPPPf......",
        "....ePlllf......",
        "....ePPPPf......",
        "....efffff......",
    ], note_k, "Journal tab - bounties: a small pinned notice with a green border.")

    add("journal/tab_completed", [
        "", "",
        ".....xxxxx......",
        "....xuuuuux.....",
        "...xuuuuuPux....",
        "...xuuuuPPux....",
        "...xuPuuPuux....",
        "...xuPPPPuux....",
        "...xuuPPuuux....",
        "....xuuuuux.....",
        ".....xxxxx......",
    ], dict(PARCH, u="uncommon.2", x="uncommon.1"),
        "Journal tab - completed: a round green stamp with an ivory check mark.")

    add("journal/tab_available", [
        "", "",
        "....dGGGGG......",
        "....dgggmgG.....",
        "....dgggmggG....",
        "....dgggmgg.....",
        "....dgggggG.....",
        "....dgggmG......",
        "....d...........",
        "....d...........",
        "....d...........",
        "...wdw..........",
    ], dict(GOLD, m="ink.1", w="wood.2"),
        "Journal tab - available: a little gold pennant flag on a pole with a dark exclamation mark.")

    # ------------------------------------------------------------------------------------------ shop
    add("shop/buyback", [
        "",
        ".....cccccc.....",
        "...cc......c....",
        "..c.........c...",
        ".ccc....hh...c..",
        "..c....hddh..c..",
        "......hLLLLh.c..",
        ".....hLLLLLLh...",
        ".....LLLgLLLH...",
        ".....LLgGgLLH.c.",
        "......LLgLLH..c.",
        ".......HHHH..c..",
        "...c........c...",
        "....cc....cc....",
        "......cccc......",
    ], dict(GOLD, c="cyan.3", h="leather.3", L="leather.2", H="leather.1"),
        "Buyback: a leather coin purse (gold clasp) wrapped by a cyan arrow turning backwards.")

    add("shop/sell_junk", [
        "",
        "",
        "......W.........",
        ".....WSs........",
        "....WSs..r......",
        "...WSs..rRr.....",
        "..sSs..rRr......",
        "...s..rRr..WS...",
        ".......r..WSs...",
        "..dgggD..WSs....",
        ".dgGGgDdgggD....",
        ".dggggDgGGgDD...",
        "..dDDDdggggD....",
        "......dDDDD.....",
    ], dict(GOLD, **STEEL, r="rust.2", R="rust.3"),
        "Sell junk: a heap of broken blade pieces - steel shards and a rusted one - lying on gold coins.")

    # ------------------------------------------------------------------------------------------ mail
    add("mail/seal", [
        "",
        "",
        "................",
        ".ppppppppppppp..",
        ".pPPPPPPPPPPPq..",
        ".pqPPPPPPPPPqq..",
        ".pPqPPPPPPPqPq..",
        ".pPPqPAABBqPPq..",
        ".pPPPABBBBCPPq..",
        ".pPPABBkBBBCPq..",
        ".pPPABkkkBBCPq..",
        ".pPPABkkkBBCPq..",
        ".pPPPBkBkBCPPq..",
        ".qqqqqBBCCCqqr..",
        "......CCCC......",
    ], dict(RED, **PARCH, k="hp.0"),
        "Unread mail: a sealed letter - a round red wax seal pressed with a bell closes the envelope flap.")

    add("mail/seal_open", [
        "",
        "..pp........pp..",
        "..pPq......pPq..",
        "...pPq....pPq...",
        "....pPq..pPq....",
        ".ppppaab.abbpp..",
        ".pPPPabb.bbcPq..",
        ".pPPab.bb.bbcq..",
        ".pPPabb.b.bbcq..",
        ".pPPPbbb..bcPq..",
        ".pPPPPcc.ccPPq..",
        ".pPPPPPPPPPPPq..",
        ".pPPPPPPPPPPPq..",
        ".qqqqqqqqqqqqr..",
    ], dict(PARCH, a="leather.3", b="leather.2", c="leather.1"),
        "Read mail: the opened envelope, flap thrown back, its grey-brown wax seal cracked in two.")

    add("mail/letter", [
        "",
        "",
        "",
        ".gddddddddddddD.",
        ".dPPqPPPPPPqPPD.",
        ".dPPPqPPPPqPPPD.",
        ".dPPPPqPPqPPPPD.",
        ".dPPPPPqqPPPPPD.",
        ".dPPPPPPPPPPPpD.",
        ".dPPPPPPPPPPPpD.",
        ".dpppppppppppqD.",
        ".DDDDDDDDDDDDDD.",
    ], dict(PARCH, **GOLD), "New letter: a folded parchment letter with a gold border, the fold making a\n"
                            "shallow V.")

    add("mail/letter_open", [
        "",
        "..pPPPPPPPPPq...",
        "..pPllllPPPPq...",
        "..pPPPPPPPPPq...",
        "..pPlllllllPq...",
        "..pPPPPPPPPPq...",
        "..pPllllllPPq...",
        "..pPPPPPPPPPq...",
        "..pPlllllllPq...",
        "..pPPPPPPPPPq...",
        "..pPllllPPPPq...",
        "..pPPPPPPPPPq...",
        "..pqqqqqqqqqr...",
        "..qqqqqqqqqqr...",
    ], PARCH, "Opened letter: an unfolded parchment page covered in lines of ink, the old fold lines still\n"
              "showing at the bottom.")

    add("mail/claim", [
        "",
        "......cc........",
        "......cc........",
        "......cc........",
        "....cccccc......",
        ".....cccc.......",
        "......cc........",
        "",
        "..dddddddddd....",
        "..dPPqPPqPPd....",
        "..dPPPqqPPPd....",
        "..dPPPPPPPPd....",
        "..dpppppppqd....",
        "..DDDDDDDDDD....",
    ], dict(PARCH, **GOLD, c="cyan.3"), "Claim: a cyan arrow pointing down into a gold-bordered letter.")

    add("mail/claim_all", [
        "",
        "..........cc....",
        "..........cc....",
        "........cccccc..",
        ".........cccc...",
        "....hh....cc....",
        "...hLLh.........",
        "..hLLLLLhhh.....",
        ".hLLLLLLLLLh....",
        ".hLLyyyyyLLH....",
        ".hLLyPPPyLLH....",
        ".hLLyyyyyLLH....",
        ".hLLLLLLLLLH....",
        "..HHHHHHHHH.....",
    ], dict(PARCH, c="cyan.3", h="leather.3", L="leather.2", H="leather.1", y="gold.3"),
        "Claim all: a fat leather mail satchel with a brass-framed label, a cyan arrow dropping into it.")

    add("mail/discard", [
        "",
        "........f.......",
        ".......ff..f....",
        "......fef.ff....",
        ".....feyeffef...",
        "....feyyyeeyf...",
        "...lfeyyyyyef...",
        "..lqqPPeyyePP...",
        "..lqPPPPPPPPP...",
        "..lqPPPPPPPPq...",
        "..lqPPPPPPPqq...",
        "..lqqqqqqqqqr...",
        "...rrrrrrrrr....",
    ], dict(PARCH, f="fire.1", e="fire.2", y="lightning.2"),
        "Discard: a folded letter with its top edge blackening and burning in an orange flame.")

    add("mail/compose", [
        "",
        "............ww..",
        "...........wvw..",
        "..........wvw...",
        ".........wvw....",
        "........wvw.....",
        ".......wvw......",
        "..pPPPkvPPPq....",
        "..pPPkPPPPPq....",
        "..pPllllPPPq....",
        "..pPPPPPPPPq....",
        "..pPlllllPPq....",
        "..pPPPPPPPPq....",
        "..qqqqqqqqqr....",
    ], dict(PARCH, w="common.3", v="common.1", k="ink.0"),
        "Compose: a white quill pen writing on a sheet of parchment, its nib touching the first line.")

    # ------------------------------------------------------------------------------------------ bank
    add("bank/shared", [
        "",
        ".....hhhhhhhhh..",
        "....hLLLLLLLLLh.",
        "....SSSSSSSSSSs.",
        "....HLLLWsLLLLH.",
        ".hhhhhhhhh.LLLH.",
        "hLLLLLLLLLhHHHH.",
        "SSSSSSSSSSs.....",
        "HLLLLWsLLLH.....",
        "HLLLLLLLLLH.....",
        "SSSSSSSSSSs.....",
        "HLLLLLLLLLH.....",
        "HHHHHHHHHHH.....",
    ], dict(STEEL, h="wood.3", L="wood.2", H="wood.1"),
        "Shared vault: two wooden chests bound with iron bands, one stacked behind the other.")

    # ------------------------------------------------------------------------------------------ market
    add("market/tab_all", [
        "",
        ".......G........",
        "......gGd.......",
        ".gggggggggggggD.",
        ".d.....d.....D..",
        ".d.....d.....D..",
        "d.D....d....d.D.",
        "dddD...d...dddD.",
        "DDD....d...DDD..",
        ".......d........",
        ".......d........",
        ".....dgggD......",
        "....dgggggD.....",
    ], GOLD, "Market - all: a gold balance scale, two pans hanging level.")

    add("market/tab_weapon", [
        "",
        ".W...........W..",
        ".WS.........WS..",
        "..WS.......WS...",
        "...WS.....WS....",
        "....WS...WS.....",
        ".....WS.WS......",
        "......WSs.......",
        ".....WSsWs......",
        "..gd.Ss.sS.gd...",
        "...gdS...gdS....",
        "...hgd...hgd....",
        "..hh.......hh...",
        ".dh.........hd..",
    ], dict(GOLD, **STEEL, h="leather.2"), "Market - weapons: two crossed steel swords with gold guards.")

    add("market/tab_armor", [
        "",
        "..gSS.....SSg...",
        ".gWSSs...SSSsD..",
        ".WSSSSsssSSSSs..",
        ".WSSSSSSSSSSSs..",
        "..WSSgggggSSs...",
        "..WSSSSSSSSSs...",
        "..WSSSSSSSSSs...",
        "...WSSSSSSSs....",
        "...WSSSSSSSs....",
        "....WSSSSSs.....",
        "....gdddddD.....",
    ], dict(GOLD, **STEEL), "Market - armour: a steel breastplate with gold trim at the shoulders and waist.")

    add("market/tab_accessory", [
        "",
        "",
        "......rrr.......",
        ".....rWRRt......",
        "......ttt.......",
        "....ggddddD.....",
        "...gG.....dD....",
        "..gG.......dD...",
        "..g.........D...",
        "..g.........D...",
        "..dg.......dD...",
        "...dd.....dD....",
        "....ddDDDDD.....",
    ], dict(GOLD, **STEEL, r="rare.3", R="rare.2", t="rare.1"),
        "Market - accessories: a gold ring set with a blue stone.")

    add("market/tab_other", [
        "",
        "......t..t......",
        ".......tt.......",
        "......aaaa......",
        ".....abbbbc.....",
        "....abbbbbbc....",
        "...abbbbbbbbc...",
        "..abbbbbbbbbbc..",
        "..abbbbbbbbbbc..",
        "..abbbbbbbbbcc..",
        "...bbbbbbbbcc...",
        "....cccccccc....",
    ], {"a": "cloth.3", "b": "cloth.2", "c": "cloth.1", "t": "wood.2"},
        "Market - other goods: a tied cloth bundle, knot and twine at the top.")

    add("market/my_listings", [
        "",
        "...hhhhhhhhh....",
        "..HhPPPPPPPPp...",
        "..HhPllllPPPp...",
        "..HhPPPPPPPPp...",
        "..HhPlllllPPp...",
        "..HhPPPPPPPPp...",
        "..HhPllllPPPp...",
        "..HhPPPPPPPPp...",
        "..HhPlllPPPPp...",
        "..HHHHHHHHHHp...",
        "........mD......",
        ".......mGgD.....",
        ".......mggD.....",
        "........DD......",
    ], dict(PARCH, **GOLD, h="leather.3", H="leather.1", m="gold.3"),
        "My listings: a leather-bound ledger of written lines with a brass name tag hanging from its spine.")

    add("market/sell", [
        "",
        "..........cc....",
        ".........cccc...",
        "........cccccc..",
        "..........cc....",
        "...ppppp..cc....",
        "..pPPPPPq.......",
        ".pPP.PPPPq......",
        ".pPPPPPPPPq.....",
        "..pPPlllPPPq....",
        "...pPPPPPPPPq...",
        "....pPPlllPPq...",
        ".....pPPPPPq....",
        "......qqqqq.....",
    ], dict(PARCH, c="xp.2"), "Sell: a parchment price tag with a punched hole, a green arrow pointing up.")

    add("market/filter", [
        "",
        "..ttttttttt.....",
        "...uuuuuuu......",
        "....uuuuu.......",
        ".....uuu........",
        "......u.........",
        "......u....SSs..",
        "......u...S...s.",
        "..........S.e.s.",
        "..........S...s.",
        "...........sss..",
        "..........ww....",
        ".........ww.....",
        "........ww......",
    ], dict(STEEL, t="bronze.3", u="bronze.2", e="frost.2@140", w="wood.2"),
        "Filter: a bronze funnel beside a steel magnifying glass with a glass lens.")
    return out + talents(Icon)


# ---------------------------------------------------------------------------------------------- talent nodes
# gui/talent_<category>[_available|_locked] (docs/modules/clazz.md §8.1): a round socket ring (outer 2 px, faceted:
# lit upper-left arc, shaded lower-right arc) around a dark well holding the category glyph.
#   learned   = bright gold ring, glyph in full colour
#   available = cyan ring (art bible §1: cyan = resonance / progress; the module doc's "accent" is the dissonant
#               violet, which is reserved for enemies), glyph one ramp step dimmer
#   locked    = grey ash ring and glyph, no colour at all
# keystone gets a 1 px thicker ring (tree crown).
TALENT_RAMP = {"offense": "hp", "defense": "rare", "utility": "mp", "mastery": "epic", "keystone": "legendary",
               "synergy": "set"}
TALENT_GLYPH = {
    "offense": [
        "1........1",
        "21......12",
        ".21....12.",
        "..21..12..",
        "...2ww2...",
        "...2ww2...",
        ".dd2..2dd.",
        "..d....d..",
        ".3......3.",
        "3........3",
    ],
    "defense": [
        "111111112",
        "1222w2223",
        "1222w2223",
        "1222w2223",
        ".122w223.",
        ".122w223.",
        "..12w23..",
        "...123...",
    ],
    "utility": [
        "..11122..",
        ".1.....3.",
        "1.w...w.3",
        "1w.w.w.w3",
        "2...w...3",
        ".2.....3.",
        "..23333..",
    ],
    "mastery": [
        "....1....",
        "...1.2...",
        "..1.w.2..",
        ".1.www.3.",
        "1.wwwww.3",
        ".2.www.3.",
        "..2.w.3..",
        "...2.3...",
        "....3....",
    ],
    "keystone": [
        "..1112..",
        ".1ww1223",
        "1w112223",
        "11122223",
        "12222333",
        "12223333",
        ".223333.",
        "..3333..",
    ],
    "synergy": [
        ".111.....",
        "1...1....",
        "1...1222.",
        "1...1...3",
        ".1112...3",
        "....2...3",
        ".....333.",
    ],
}


RING = [
    ".....oooooo.....",
    "...ooRRRRRRoo...",
    "..oRRRRRRRRRRo..",
    ".oRRRffffffRRRo.",
    ".oRRffffffffRRo.",
    "oRRffffffffffRRo",
    "oRRffffffffffRRo",
    "oRRffffffffffRRo",
    "oRRffffffffffRRo",
    "oRRffffffffffRRo",
    "oRRffffffffffRRo",
    ".oRRffffffffRRo.",
    ".oRRRffffffRRRo.",
    "..oRRRRRRRRRRo..",
    "...ooRRRRRRoo...",
    ".....oooooo.....",
]


def talent_icon(category, state):
    import math
    ramp = TALENT_RAMP[category]
    if state == "learned":
        ring = ("gold.5", "gold.4", "gold.2")
        tone = {"1": f"{ramp}.3", "2": f"{ramp}.2", "3": f"{ramp}.1", "w": "holy.2", "d": "gold.4"}
    elif state == "available":
        ring = ("cyan.4", "cyan.3", "cyan.1")
        tone = {"1": f"{ramp}.2", "2": f"{ramp}.1", "3": f"{ramp}.1", "w": f"{ramp}.3", "d": "gold.3"}
    else:
        ring = ("ash.3", "ash.2", "ash.1")
        tone = {"1": "ash.3", "2": "ash.2", "3": "ash.2", "w": "ash.4", "d": "ash.2"}
    keys = {"o": "ink.1", "L": ring[0], "M": ring[1], "N": ring[2], "f": "ink.2", "g": f"{ramp}.1@100"}
    keys.update(tone)
    grid = [list(r) for r in RING]
    for y in range(16):
        for x in range(16):
            ch = grid[y][x]
            if ch == "R":
                dx, dy = x - 7.5, y - 7.5
                a = (dx + dy) / math.hypot(dx, dy)
                grid[y][x] = "L" if a < -0.75 else "N" if a > 0.75 else "M"
            elif ch == "f":
                near_ring = any(0 <= y + j < 16 and 0 <= x + i < 16 and RING[y + j][x + i] == "R"
                                for j, i in ((-1, 0), (1, 0), (0, -1), (0, 1)))
                if category == "keystone" and near_ring:
                    dx, dy = x - 7.5, y - 7.5
                    grid[y][x] = "M" if abs(dx + dy) < 6 else ("L" if dx + dy < 0 else "N")
    rows = TALENT_GLYPH[category]
    h, w = len(rows), max(len(r) for r in rows)
    ox, oy = (16 - w + 1) // 2, (16 - h + 1) // 2
    for j, r in enumerate(rows):
        for i, ch in enumerate(r):
            if ch != ".":
                grid[oy + j][ox + i] = ch
    return ["".join(r) for r in grid], keys


def talents(Icon):
    out = []
    for cat in TALENT_RAMP:
        for state, suffix in (("learned", ""), ("available", "_available"), ("locked", "_locked")):
            rows, keys = talent_icon(cat, state)
            out.append(Icon(f"gui/talent_{cat}{suffix}", rows, keys,
                            f"Talent node ({cat}, {state}): round socket ring around the {cat} glyph.", raw=True))
    return out
