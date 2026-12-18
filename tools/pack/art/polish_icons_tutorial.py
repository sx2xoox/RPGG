"""gui/tutorial/* - tutorial menu buttons (docs/modules/tutorial.md §8.1). The voyage log (brown leather book) is
the tutorial's own object: open = start, closed with a check = done. Step icons gui/tutorial/<step>."""


def radar():
    """Pentagon stat chart rows (already outlined: the frame is the outline)."""
    import math
    g = [["."] * 16 for _ in range(16)]
    cx, cy, R = 7.5, 8.2, 7.0
    ang = [math.radians(-90 + 72 * i) for i in range(5)]
    vt = [(cx + R * math.cos(a), cy + R * math.sin(a)) for a in ang]

    def inside(px, py, poly):
        c = False
        for i in range(len(poly)):
            (x1, y1), (x2, y2) = poly[i], poly[(i + 1) % len(poly)]
            if (y1 > py) != (y2 > py) and px < (x2 - x1) * (py - y1) / (y2 - y1) + x1:
                c = not c
        return c
    stat = [0.9, 0.4, 0.75, 0.35, 0.62]
    sp = [(cx + R * r * math.cos(a), cy + R * r * math.sin(a)) for r, a in zip(stat, ang)]
    for y in range(16):
        for x in range(16):
            if inside(x + 0.5, y + 0.5, vt):
                g[y][x] = "o"
    # ink body, cyan shape, gold frame ring = outermost ring of the pentagon
    body = [[g[y][x] == "o" for x in range(16)] for y in range(16)]
    for y in range(16):
        for x in range(16):
            if not body[y][x]:
                continue
            edge = any(not (0 <= y + dy < 16 and 0 <= x + dx < 16 and body[y + dy][x + dx])
                       for dy, dx in ((0, 1), (1, 0), (0, -1), (-1, 0)))
            if edge:
                g[y][x] = "q" if (x + y) < 15 else "Q"
            elif inside(x + 0.5, y + 0.5, sp):
                g[y][x] = "E" if (x - cx) + (y - cy) < 0 else "e"
            elif any(abs((x + 0.5 - cx) * math.sin(a) - (y + 0.5 - cy) * math.cos(a)) < 0.5
                     and (x + 0.5 - cx) * math.cos(a) + (y + 0.5 - cy) * math.sin(a) > 0 for a in ang):
                g[y][x] = "s"
            else:
                g[y][x] = "o"
    # outer ink outline round the frame
    out = [r[:] for r in g]
    for y in range(16):
        for x in range(16):
            if g[y][x] == "." and any(0 <= y + dy < 16 and 0 <= x + dx < 16 and g[y + dy][x + dx] in "qQ"
                                      for dy, dx in ((0, 1), (1, 0), (0, -1), (-1, 0))):
                out[y][x] = "o"
    out[int(cy)][int(cx)] = "c"
    return ["".join(r) for r in out]


def icons(add, K):
    PARCH, GOLD, STEEL, RED, CYAN, WOOD = K["PARCH"], K["GOLD"], K["STEEL"], K["RED"], K["CYAN"], K["WOOD"]
    LEATHER = {"h": "leather.3", "i": "leather.2", "j": "leather.1", "J": "leather.0"}
    XP = {"X": "xp.3", "Y": "xp.2", "Z": "xp.1"}
    MP = {"M": "mp.3", "m": "mp.2", "N": "mp.1", "n": "mp.0"}

    add("tutorial/start", [
        "",
        "",
        "..PP........Pq..",
        ".PPPPq....qPPPr.",
        ".PPPPPqqqqPzPPr.",
        ".PlllPPqqPzPzPr.",
        ".PPPPPPqqPPzPPr.",
        ".PlllPPqqzzzzzr.",
        ".PPPPPPqqPPzPPr.",
        ".PlllPPqqzPzPzr.",
        ".PPPPPPqqPzzzqr.",
        ".hhhhhhhiiiiiij.",
        "..hhhhhhiiiijj..",
    ], dict(PARCH, **LEATHER, **STEEL),
        "Start: the voyage log lying open, brown leather boards, script on the left page and a small iron anchor\n"
        "drawn on the right.")

    add("tutorial/intro", [
        "........z.......",
        "ff.....zzz....ff",
        "..ff..zzzzz.ff..",
        "....ffsGGgsf....",
        "......sGGgs.....",
        "......kkkkk.....",
        ".......AAB......",
        ".......PPq......",
        ".......AAB......",
        "......PPPqq.....",
        "......AAABB.....",
        "......PPPqq.....",
        ".....AAAABBB....",
        "....wwwwwwwxx...",
        "...wwxxxxxxyyy..",
    ], dict(GOLD, **RED, **PARCH, **WOOD, **STEEL, f="cyan.3"),
        "Intro: the Lumen lighthouse, red and white bands on a rock, its lamp lit and a beam reaching both ways.",
        noline="f")

    add("tutorial/class", [
        "",
        "W.............W.",
        "WW...........WW.",
        ".sW.........Ws..",
        "..sW.......Ws...",
        "...sW.....Ws....",
        "....sW...Ws.....",
        ".....sW.Ws......",
        "......sGs.......",
        ".....dWsWd......",
        "....dWs.sWd.....",
        "...dd.....dd....",
        "..AB.......AB...",
        ".AB.........AB..",
        ".kk.........kk..",
    ], dict(STEEL, **GOLD, **RED),
        "Class: two blades crossed over a small red heater shield with a gold rim - the choice of a fighting style.")

    add("tutorial/guide", [
        "",
        ".....dddddd...G.",
        "...ddPPPPPPdd.g.",
        "..dPPPPAPPPPkdd.",
        "..dPPPPAAPPPPk..",
        ".dPPPPPAAPPPPPk.",
        ".dPPPPPAAPPPPPk.",
        ".dPPPPPgGPPPPPk.",
        ".dPPPPPssPPPPPk.",
        ".dPPPPPssPPPPPk.",
        "..dPPPPssPPPPk..",
        "..dPPPPPsPPPPk..",
        "...ddPPPPPPkk...",
        ".....kkkkkk.....",
    ], dict(GOLD, **PARCH, **RED, **STEEL),
        "Guide: a brass compass, red needle swung up to the top-right where a tiny lighthouse light glints.")

    add("tutorial/training", [
        "",
        "....wwwwwwww....",
        "...wwwwwwwwwx...",
        "..PPPPPPPPPPPq..",
        "..PqPPPPPPPPqq..",
        "..PPllPPPlPPqq..",
        "..PPlCPPPlCPqq..",
        "..PPPPPPPPPPqq..",
        "..PPlPlPlPlPqq..",
        "..PPPlPlPlPPqq..",
        "...PPPPPPPPqq...",
        "....qqqqqqqq....",
        ".......xx.......",
        ".......xx.......",
        ".......yy.......",
    ], dict(PARCH, **WOOD, C="ink.1"),
        "Training: a straw-sack scarecrow head with a straw hat brim, button eyes and a stitched mouth, on its pole.")

    add("tutorial/growth", [
        "",
        "......dddd......",
        ".....dG..gd.....",
        ".....d.EE.d.....",
        ".....d....k.....",
        "......dkkk......",
        "................",
        ".......XX.......",
        "......XXYZ......",
        ".....XXYYZZ.....",
        "....XXXYYZZZ....",
        "......XYZ.......",
        "......XYZ.......",
        "......XYZ.......",
        "......XZZ.......",
    ], dict(GOLD, **XP, E="cyan.4"),
        "Growth: a gold ring set with a cyan stone floating above a green arrow pointing up.")

    add("tutorial/quest", [
        "",
        "...........Y....",
        "..........YZ....",
        ".........YZ.....",
        "..PPPPPPPZPPPq..",
        "..PqPPPPZPPPqq..",
        "..PPqPPZPPPqPq..",
        "..PPPqZPPPqPPq..",
        "..PPPPqAAqPPPq..",
        "..PPPPAHABPPPq..",
        "..PPPPABBBPPPq..",
        "..PPPPPBBPPPPq..",
        "..qqqqqqqqqqqq..",
    ], dict(PARCH, **XP, H="hp.3", A="hp.2", B="hp.1"),
        "Quest: a folded letter with a red wax seal and a green reed tucked under it.")

    add("tutorial/done", [
        "",
        "...hhhhhhhhhh...",
        "..hiiiiiiiiiijP.",
        "..hiiiiiiiiXjjP.",
        "..hiiiiiiiXXjjq.",
        "..hiiiiiiXXijjq.",
        "..hiXiiiXXiijjq.",
        "..hiXXiXXiiijjq.",
        "..hiiXXXiiiijjq.",
        "..hiiiXiiiiijjq.",
        "..hiiiiiiiiiijq.",
        "..hiiiiiiiiiijq.",
        "...jjjjjjjjjjJr.",
    ], dict(LEATHER, **PARCH, X="xp.3"),
        "Done: the voyage log closed, a green check pressed into its leather cover.")

    add("tutorial/steps", [
        "",
        "...........AA...",
        "...........ABB..",
        "......AA...w....",
        "......ABB..w....",
        "......w...qqq...",
        "..AA..w..qq.....",
        "..ABB.wqq.......",
        "..w..qqq........",
        "..w.qq..........",
        ".qqqq...........",
        "qq..............",
    ], dict(RED, **WOOD, q="parch.3"),
        "Steps: a winding parchment road climbing to the right with three red pennants planted along it.")


    add("tutorial/tip", [
        "",
        "...PPPPPPPPq....",
        "...PPPPPPPPqq...",
        "...PPPdddPPPq...",
        "...PPdkPkdPPq...",
        "...PPPPPkdPPq...",
        "...PPPPdkPPPq...",
        "...PPPPdkPPPq...",
        "...PPPPPPPPPq...",
        "...PPPPdkPPPq...",
        "...PPPPPPPPPq...",
        "...qqqqqqqqqq...",
    ], dict(PARCH, **GOLD),
        "Tip: a parchment note with a gold question mark.")

    add("tutorial/tip_locked", [
        "......WWWW......",
        ".....Ws..sW.....",
        "...qqWqqqqWqr...",
        "...qPWPPPPWqrr..",
        "...qPWlllPWPqr..",
        "...qdddddddddr..",
        "...qdGggggggdr..",
        "...qdgggCgggdr..",
        "...qdgggCgggdr..",
        "...qdggggggkdr..",
        "...qPkkkkkkkkr..",
        "...qPlllPPPPPr..",
        "...rrrrrrrrrrr..",
    ], dict(PARCH, **GOLD, **STEEL, C="ink.1"),
        "Tip (locked): a folded note with a brass padlock across it, steel shackle rising over the top edge.")


    add("tutorial/attributes", radar(), dict(E="cyan.3", e="cyan.2", q="gold.3", Q="gold.1", c="cyan.4", s="ink.4"),
        "Attributes: a five-point stat chart - gold pentagon frame with spokes, the cyan filled shape uneven like a\n"
        "real build.", raw=True)

    add("tutorial/skip", [
        "",
        "",
        "...WW....WW.....",
        "...WSs...WSs....",
        "....WSs...WSs...",
        ".....WSs...WSs..",
        "......WSs...WSs.",
        "......sSs...sSs.",
        ".....sSs...sSs..",
        "....sSs...sSs...",
        "...sSs...sSs....",
        "...ss....ss.....",
    ], STEEL,
        "Skip: a double chevron pointing right.")
