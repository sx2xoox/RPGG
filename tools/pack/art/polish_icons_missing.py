"""GUI models referenced dynamically but missing from the pack (static audit 2026-12-19, HANDOFF §7-3):

  gui/rift/modifier/<id>   rift modifier tiles (ModifierParser default icon), one per content/rift_modifiers id
  gui/rift/theme/<id>      rift theme tiles (RiftIcons.theme), one per content/rifts theme id
  gui/rift/party_<1..5>    leaderboard party-size tabs (LeaderboardMenu)
  gui/zone/<subzone>       codex places tab draws every zone; misc_gui only drew the 8 regions

Same object-icon grammar as polish_icons_rift.py: 16x16, ink.1 outline added by misc_items.outline,
light from the top-left, one accent per icon. Rift art keeps the vio discord crystal; zone emblems
reuse their parent region's material language (docs/modules/mob_bodies.md §3.1).
"""


def icons(add, K):
    PARCH, GOLD, STEEL, RED, CYAN, VIO, WOOD = (K["PARCH"], K["GOLD"], K["STEEL"], K["RED"],
                                                K["CYAN"], K["VIO"], K["WOOD"])
    FIRE = {"A": "fire.2", "B": "fire.1", "C": "fire.0"}
    FROST = {"A": "frost.2", "B": "frost.1", "C": "frost.0"}
    GREEN = {"A": "uncommon.3", "B": "uncommon.2", "C": "uncommon.1", "D": "uncommon.0"}
    RUST = {"A": "rust.3", "B": "rust.2", "C": "rust.1", "D": "rust.0"}
    ASH = {"A": "ash.4", "B": "ash.3", "C": "ash.2", "D": "ash.1"}
    BRONZE = {"A": "bronze.3", "B": "bronze.2", "C": "bronze.1", "D": "bronze.0"}
    LEATHER = {"A": "leather.3", "B": "leather.2", "C": "leather.1", "D": "leather.0"}

    # ------------------------------------------------------------------ rift modifiers
    add("rift/modifier/fire_zones", [
        "",
        ".......A........",
        "......ABA.......",
        "......ABB.......",
        ".....ABBC.......",
        ".....ABBC..A....",
        "..A..ABBC.ABA...",
        ".ABA.ABBC.ABB...",
        ".ABB.ABBCABBC...",
        ".ABBCABBCCBBC...",
        "..CCCCCCCCCC....",
        ".CCCCCCCCCCCC...",
    ], FIRE, "Fire zones modifier: three flame tongues rising off a scorched ground line.")

    add("rift/modifier/splitting", [
        "",
        "....BB....BB....",
        "...BAAB..BAAB...",
        "..BAAAAB.BAAAAB.",
        "..BAACAB.BAACAB.",
        "..BAAAAB.BAAAAB.",
        "...BAAB..BAAB...",
        "....BB....BB....",
        ".......VV.......",
        "......VvvV......",
        ".....VvUUvV.....",
        "......VvvV......",
        ".......VV.......",
    ], dict(GREEN, **VIO), "Splitting modifier: one vio rift mote below, already doubled into two green motes above.")

    add("rift/modifier/iron_skin", [
        "",
        ".....WWWWWW.....",
        "...WWSSSSSSss...",
        "..WSSSSSSSSSSs..",
        "..WSSWWWWWWSSs..",
        "..WSSWSSSSsSSs..",
        "..WSSWSSSSsSSs..",
        "...SSWSSSSsSs...",
        "...sSSWWWWsSs...",
        "....sSSSSSSs....",
        ".....sSSSSs.....",
        "......sSSs......",
        ".......ss.......",
    ], STEEL, "Iron skin modifier: a riveted steel shield plate, lit top-left, tapering to a point.")

    add("rift/modifier/haste", [
        "",
        ".......AAA......",
        "......AAA.......",
        ".....AAA........",
        "....AAAAAAA.....",
        "...AAAAAA.......",
        "......AAA.......",
        ".....AAA........",
        "....AAA.........",
        "...AAA..........",
        "..AA............",
    ], {"A": "lightning.1"}, "Haste modifier: a single lightning bolt leaning into its run.", noline="A")

    add("rift/modifier/cursed_healing", [
        "",
        "......AAAA......",
        "......AAAA......",
        "......ABBA......",
        "..AAAAAB BAAAA..".replace(" ", "B"),
        "..AAAAAAAAAAA...",
        "..AAAABBBAAAA...",
        "......ABBA......",
        "......AAAA......",
        "......AAAA......",
        ".....V....V.....",
        "....Vv....vV....",
    ], dict(GREEN, **VIO), "Cursed healing modifier: a green mending cross with a vio crack through its heart.")

    add("rift/modifier/frenzy", [
        "",
        "...A........A...",
        "...AA......AA...",
        "....AA....AA....",
        ".....AAAAAA.....",
        "....AABBBBAA....",
        "...ABBBCCBBBA...",
        "...ABCCCCCCBA...",
        "....ABCCCCBA....",
        ".....AAAAAA.....",
        "....A.A..A.A....",
        "...A...AA...A...",
    ], dict(RED, A="hp.3", B="hp.2", C="hp.1"), "Frenzy modifier: a snarling red maw, fangs top and bottom, dark throat.")

    add("rift/modifier/bloodthirst", [
        "",
        ".......AA.......",
        "......ABBA......",
        "......ABBA......",
        ".....ABBCCA.....",
        ".....ABCCCA.....",
        "....ABCCCCCA....",
        "....ABCCCCCA....",
        "....ACCCCCCA....",
        ".....ACCCCA.....",
        "......AAAA......",
        "....A..AA..A....",
    ], {"A": "hp.3", "B": "hp.2", "C": "hp.1"}, "Bloodthirst modifier: one fat blood drop, highlight on its lit side.")

    add("rift/modifier/thorns", [
        "",
        "..A....AA....A..",
        "..AA..ABBA..AA..",
        "...ABABCCBABA...",
        "...ABCCCCCCBA...",
        "..ABCCDDDDCCBA..",
        "..ABCCDDDDCCBA..",
        "...ABCCCCCCBA...",
        "...ABABCCBABA...",
        "..AA..ABBA..AA..",
        "..A....AA....A..",
    ], dict(GREEN, A="uncommon.3", B="uncommon.2", C="uncommon.1", D="uncommon.0"),
        "Thorns modifier: a dark green husk bristling with pale thorns on every side.")

    # ------------------------------------------------------------------ rift themes
    def portal(mid, motif, keys, note):
        """Vio rift arch with the theme's motif standing in the opening."""
        rows = [
            "",
            "....VVVVVVVV....",
            "...Vv......vV...",
            "..Vv........vV..",
            "..V..........V..",
            "..V..........V..",
            "..V..........V..",
            "..V..........V..",
            "..V..........V..",
            "..V..........V..",
            "...Vv......vV...",
            "....VVVVVVVV....",
        ]
        for i, m in enumerate(motif):
            r = list(rows[3 + i])
            for j, ch in enumerate(m[:8]):
                if ch != ".":
                    r[4 + j] = ch
            rows[3 + i] = "".join(r)
        add(mid, rows, dict(VIO, **keys), note)

    portal("rift/theme/meadow_ruins", [
        "...AA...",
        "..ABBA..",
        "..ABBA..",
        ".ABBBBA.",
        ".AB..BA.",
        ".AB..BA.",
        "ABBBBBBA",
    ], {"A": "parch.4", "B": "parch.2"}, "Meadow ruins theme: a broken parchment arch standing in the rift portal.")

    portal("rift/theme/rusted_grove", [
        "...AA...",
        "..ABBA..",
        ".ABCCBA.",
        "ABCCCCBA",
        ".ABCCBA.",
        "...CC...",
        "...CC...",
    ], RUST, "Rusted grove theme: a rust-iron tree crown on a short trunk inside the rift portal.")

    portal("rift/theme/glass_halls", [
        "...AA...",
        "...AB...",
        "..ABBA..",
        "..ABBA..",
        ".ABBCCA.",
        ".ABCCCA.",
        "ABCCCCCA",
    ], FROST, "Glass halls theme: a tall glass shard spire inside the rift portal.")

    portal("rift/theme/frozen_crypt", [
        ".A....A.",
        ".AA..AA.",
        "..AAAA..",
        "...AA...",
        "...BB...",
        "...BB...",
        "..BBBB..",
    ], FROST, "Frozen crypt theme: a frost crystal cross over a crypt slab inside the rift portal.")

    portal("rift/theme/ash_marsh", [
        "........",
        ".A....A.",
        ".A.AA.A.",
        ".ABBBBA.",
        "ABBBBBBA",
        "BBBBBBBB",
        ".C.CC.C.",
    ], ASH, "Ash marsh theme: a sunken sluice gate in ash water inside the rift portal.")

    portal("rift/theme/void_cathedral", [
        "...AA...",
        "..ABBA..",
        "..ABBA..",
        ".ABBBBA.",
        ".AB..BA.",
        ".AB..BA.",
        "ABBBBBBA",
    ], {"A": "vio.4", "B": "vio.1"}, "Void cathedral theme: a vio cathedral arch, brighter than the portal around it.")

    portal("rift/theme/belfry", [
        "...AA...",
        "..ABBA..",
        "..ABBA..",
        ".ABBBBA.",
        ".ABBBBA.",
        "ABBBBBBA",
        "...CC...",
    ], dict(BRONZE, C="gold.3"), "Belfry theme: a bronze bell with a gold clapper inside the rift portal.")

    # ------------------------------------------------------------------ party-size tabs
    def busts(n):
        """n traveller busts grouped like a party photo (back row higher); gold for the leader in front."""
        rows = [["."] * 16 for _ in range(14)]
        # (centre x, head top y) per party size; leader first (front centre)
        spots = {
            1: [(8, 3)],
            2: [(5, 4), (11, 4)],
            3: [(8, 5), (4, 3), (12, 3)],
            4: [(5, 6), (11, 6), (4, 2), (12, 2)],
            5: [(8, 6), (3, 5), (13, 5), (5, 1), (11, 1)],
        }[n]
        for i, (cx, y) in reversed(list(enumerate(spots))):
            head, body = ("G", "g") if i == 0 else (("P", "q") if i % 2 else ("p", "r"))
            for dy, w in ((0, 1), (1, 3), (2, 3), (3, 1)):
                for dx in range(-(w // 2), w // 2 + 1):
                    rows[y + dy][cx + dx] = head
            for dy, w in ((5, 3), (6, 5), (7, 5)):
                if y + dy < 14:
                    for dx in range(-(w // 2), w // 2 + 1):
                        if 0 <= cx + dx < 16:
                            rows[y + dy][cx + dx] = body
        return [""] + ["".join(r) for r in rows]

    for n in range(1, 6):
        add(f"rift/party_{n}", busts(n), dict(PARCH, **GOLD),
            f"Party of {n} tab: {n} traveller bust{'s' if n > 1 else ''} grouped, the leader in gold in front.")

    # ------------------------------------------------------------------ subzone emblems
    add("zone/lumen_training_yard", [
        "",
        ".......AA.......",
        "......ABBA......",
        ".......AA.......",
        "..CCCCCCCCCCCC..",
        ".......CC.......",
        "......DDDD......",
        "......DDDD......",
        ".......CC.......",
        "......DDDD......",
        ".....DDDDDD.....",
        ".......CC.......",
    ], dict(PARCH, A="parch.5", B="parch.3", C="wood.2", D="parch.3"),
        "Training yard: a straw practice dummy on a cross post, sack head.")

    add("zone/lumen_rift_court", [
        "",
        "....VVVVVVVV....",
        "...Vv......vV...",
        "..Vv...EE...vV..",
        "..V...EeeE....V.",
        "..V...EeeE....V.",
        "..V....EE.....V.",
        "..V..........V..",
        "...Vv......vV...",
        "....VVVVVVVV....",
        "..AAAAAAAAAAAA..",
        ".BBBBBBBBBBBBBB.",
    ], dict(VIO, **CYAN, A="ash.3", B="ash.2"),
        "Rift court: the vio rift ring over its stone plaza, a cyan shard at its heart.")

    add("zone/lumen_lantern_point", [
        "",
        ".......AA.......",
        "......ABBA......",
        ".....ABCCBA.....",
        ".....ABCCBA.....",
        "......ABBA......",
        ".......DD.......",
        ".......DD.......",
        "......DDDD......",
        ".....DDDDDD.....",
        "..EEEEEEEEEEEE..",
        ".FFFFFFFFFFFFFF.",
    ], dict(GOLD, A="gold.4", B="gold.3", C="lightning.2", D="steel.1", E="mp.1", F="mp.0"),
        "Lantern point: a lit harbour lantern on its post over dark water.")

    add("zone/reedpipe_village", [
        "",
        "..A...B...C.....",
        "..A...B...C.....",
        "..A...B...C.....",
        "..A...B...C..D..",
        "..A...B...C..D..",
        "..A...B...C..D..",
        "..AAAAABBBBCCC..",
        "..AAAAABBBBCCC..",
        "...AAAAAAAAAA...",
    ], {"A": "uncommon.2", "B": "uncommon.1", "C": "gold.3", "D": "uncommon.2"},
        "Reedpipe village: bound reed pipes of uneven length, a gold band at their foot.")

    add("zone/cogvale", [
        "",
        "....A..AA..A....",
        ".....AAAAAA.....",
        "..A.AABBBBAA.A..",
        "...ABBBCCBBBA...",
        "...ABBCCCCBBA...",
        "...ABBCCCCBBA...",
        "...ABBBCCBBBA...",
        "..A.AABBBBAA.A..",
        ".....AAAAAA.....",
        "....A..AA..A....",
    ], dict(RUST, A="bronze.2", B="bronze.3", C="ink.2"),
        "Cogvale: a bronze cog with eight teeth and a dark axle hole.")

    add("zone/oasis_caravanserai", [
        "",
        "....A...A.......",
        "..A..AAA..A.....",
        "...A.ABA.A......",
        "......B.........",
        "......B....CC...",
        "......B...CCCC..",
        ".....BBB..CCCC..",
        "..DDDDDDDDDDDD..",
        ".EEEEEEEEEEEEEE.",
    ], dict(GREEN, A="uncommon.2", B="wood.2", C="parch.4", D="cyan.3", E="cyan.2"),
        "Oasis caravanserai: a palm over cyan water, a parchment tent beside it.")

    add("zone/shattered_mirror_palace", [
        "",
        "...AA...........",
        "..ABBA....CC....",
        "..ABBA...CDDC...",
        ".ABBBBA..CDDC...",
        ".AB..BA.CDDDC...",
        ".AB..BA..CDDC...",
        "ABBBBBBA..CC....",
        "ABBBBBBA........",
    ], dict(FROST, A="frost.2", B="frost.0", C="vio.4", D="vio.2"),
        "Shattered mirror palace: a frost palace arch, a vio mirror shard fallen beside it.")

    add("zone/bellwarden_camp", [
        "",
        ".......AA.......",
        "......ABBA......",
        "......ABBA......",
        ".....ABBBBA.....",
        ".....ABBBBA.....",
        "....ABBBBBBA....",
        "....ABBBBBBA....",
        "...ABBBBBBBBA...",
        "...CCCCCCCCCC...",
        "..CDDD....DDDC..",
        ".CDDDD....DDDDC.",
    ], dict(BRONZE, A="bronze.3", B="bronze.2", C="wood.2", D="cloth.2"),
        "Bellwarden camp: a big bronze bell hung over two cloth tents.")

    add("zone/orvins_ice_throne", [
        "",
        "..A....AA....A..",
        "..AA..ABBA..AA..",
        "...ABABBBBABA...",
        "...ABBBBBBBBA...",
        "....ABBBBBBA....",
        "....ABBBBBBA....",
        "...ABBBBBBBBA...",
        "..ABBBBBBBBBBA..",
        ".ABBBBBBBBBBBBA.",
    ], FROST, "Orvin's ice throne: a high-backed throne of frost crystal, spiked crest.")

    add("zone/ember_ferry", [
        "",
        ".......AA.......",
        "......ABBA......",
        ".......AA.......",
        ".......CC.......",
        "..CCCCCCCCCCCC..",
        "...CDDDDDDDDC...",
        "....DDDDDDDD....",
        "..EEEEEEEEEEEE..",
        ".FFFFFFFFFFFFFF.",
    ], dict(FIRE, C="wood.2", D="wood.1", E="ash.2", F="ash.1"),
        "Ember ferry: a wooden ferry boat with a flame lantern at its mast, on ash water.")

    add("zone/hessas_brood", [
        "",
        "....AAAAAAAA....",
        "..AABBBBBBBBAA..",
        ".ABBBCCCCCCBBBA.",
        ".ABBCCCCCCCCBBA.",
        ".ABBCCCCCCCCBBA.",
        "..ABBBCCCCBBBA..",
        "....AAAAAAAA....",
        "...D..D..D..D...",
    ], dict(GREEN, A="uncommon.2", B="uncommon.1", C="uncommon.3", D="ash.2"),
        "Hessa's brood: a translucent green egg sac, bright eggs inside, dripping below.")

    add("zone/hanging_village", [
        "",
        "..A....A....A...",
        "..A....A....A...",
        ".BBB..CCC..DDD..",
        ".BBB..CCC..DDD..",
        ".BBB..CCC..DDD..",
        "..A....A....A...",
        "..A....A....A...",
    ], {"A": "wood.1", "B": "cloth.2", "C": "parch.3", "D": "leather.2"},
        "Hanging village: three huts of cloth, parchment and leather slung on ropes.")

    add("zone/the_clapper", [
        "",
        ".......AA.......",
        ".......AA.......",
        ".......BB.......",
        ".......BB.......",
        "......CCCC......",
        ".....CCCCCC.....",
        ".....CCCCCC.....",
        "......CCCC......",
        ".......DD.......",
    ], dict(STEEL, A="steel.2", B="bronze.1", C="ink.3", D="gold.3"),
        "The clapper: a great iron clapper ball on its bronze shank, gold strike mark below.")

    add("zone/last_landing", [
        "",
        "..AAAAAAAAAAAA..",
        "..ABBBBBBBBBBA..",
        "..AB........BA..",
        "..AB...CC...BA..",
        "..AB..CDDC..BA..",
        "..AB...CC...BA..",
        "..AB........BA..",
        "..ABBBBBBBBBBA..",
        "..AAAAAAAAAAAA..",
    ], dict(ASH, A="ash.3", B="ash.1", C="gold.4", D="gold.2"),
        "Last landing: an ash stone landing frame with one gold bell-mark at its centre.")

    add("zone/serbans_cathedral", [
        "",
        ".......AA.......",
        ".......AA.......",
        "......ABBA......",
        ".....ABBBBA.....",
        ".....ABCCBA.....",
        "....ABBCCBBA....",
        "....ABBBBBBA....",
        "...ABBBBBBBBA...",
        "..ABBBBBBBBBBA..",
    ], {"A": "vio.3", "B": "ink.4", "C": "vio.4"},
        "Serban's cathedral: a black spire with a vio rose window.")

    add("zone/velkar_spire", [
        "",
        ".......AA.......",
        "......ABBA......",
        "......ABBA......",
        ".....ABBBBA.....",
        ".....ABBBBA.....",
        "....ABBBBBBA....",
        "....ABBBBBBA....",
        "...ABBBBBBBBA...",
        "..ABBBBBBBBBBA..",
    ], {"A": "frost.2", "B": "ink.4"},
        "Velkar's spire: a black needle spire tipped with frost.")

    add("zone/uncharted", [
        "",
        "..AAAAAAAAAAAA..",
        ".ABBBBBBBBBBBBA.",
        ".ABCCCCCCCCCCBA.",
        ".ABCCDDDDDDCCBA.",
        ".ABCCDDDDDDCCBA.",
        ".ABCCCCCCCCCCBA.",
        ".ABBBBBBBBBBBBA.",
        "..AAAAAAAAAAAA..",
    ], dict(PARCH, A="parch.3", B="parch.4", C="parch.5", D="cyan.2"),
        "Uncharted sea: a blank parchment chart, only open cyan water drawn on it.")

    add("zone/arena", [
        "",
        "..GG........GG..",
        "...GG......GG...",
        "....GG....GG....",
        ".....WWWWWW.....",
        "...WWSSSSSSss...",
        "..WSSAAAAAAss...",
        "..WSSAAAAAAss...",
        "...SSAAAAAAs....",
        "...sSSAAAAs.....",
        "....sSSSSs......",
        ".....sSSs.......",
        "......ss........",
    ], dict(STEEL, A="hp.1", G="gold.3"),
        "Arena: crossed gold blades behind a steel shield with a red field.")
