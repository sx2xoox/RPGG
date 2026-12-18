"""gui/rift/* - rift gate and leaderboard buttons (docs/modules/dungeon.md §11.2). Rift = vio (discord) crystal;
medals use the gold / steel / bronze ramps; stone plaque = ink."""


def medal(metal, digit):
    """Medal: a V of ribbon from the top edge into a struck disc carrying the place number."""
    rows = [
        "..AAB.....AAB...",
        "...AAB...AAB....",
        "....AAB.AAB.....",
        ".....AABAB......",
        "......MMMm......",
        "....MMNNNNmm....",
        "...MNN----Nnm...",
        "...MNN----Nnm...",
        "..MNNN----NNnm..",
        "..MNNN----NNnm..",
        "...MNNNNNNNnm...",
        "...mNNNNNNnnm...",
        "....mmnnnnmm....",
        "......mmmm......",
    ]
    glyph = {
        1: ["..#.", ".##.", "..#.", ".###"],
        2: [".##.", "...#", "..#.", ".###"],
        3: [".##.", "..#.", "...#", ".##."],
    }[digit]
    out = []
    gi = 0
    for r in rows:
        if "----" in r:
            g = glyph[gi].replace("#", "D").replace(".", "N")
            gi += 1
            r = r.replace("----", g)
        out.append(r)
    keys = {"A": "hp.2", "B": "hp.1"}
    keys.update(metal)
    return out, keys


def icons(add, K):
    PARCH, GOLD, STEEL, CYAN, VIO, WOOD = K["PARCH"], K["GOLD"], K["STEEL"], K["CYAN"], K["VIO"], K["WOOD"]
    STONE = {"T": "ink.6", "t": "ink.5", "O": "ink.4", "Q": "ink.3"}

    add("rift/keystone", [
        "",
        "......TTTt......",
        ".....TtttOQ.....",
        "....TtVvvuOQ....",
        "...TtVvUUvuOQ...",
        "...TtvUVvUuOQ...",
        "...TtvVvvvuOQ...",
        "...TtuvvvuuOQ...",
        "....TtuuuuOQ....",
        ".....TtOOOQ.....",
        "......tOOQ......",
        "......tOQ.......",
        "......tOQQ......",
        "......tOQ.......",
        "......tOQQ......",
    ], dict(STONE, **VIO),
        "Keystone: a carved grey key-stone, a violet rift crystal set in its head, notched bit below.")

    add("rift/season", [
        "",
        "...wwwwwwwwww...",
        "...xxxxxxxxxy...",
        "....q......q....",
        "....qVvvvvuq....",
        ".....qvvvuq.....",
        "......quuq......",
        ".......qq.......",
        "......q.Vq......",
        ".....q.vVuq.....",
        "....q.vvVuuq....",
        "....qVvvvuuq....",
        "...wwwwwwwwww...",
        "...xxxxxxxxxy...",
    ], dict(WOOD, **VIO, q="cyan.2"),
        "Season: an hourglass in a dark wood frame, running with violet rift-crystal sand.")

    add("rift/leaderboard", [
        "",
        "......GggD......",
        "......gddk......",
        ".......dk.......",
        "......dddk......",
        ".....TTTTTt.....",
        ".....Tt11tO.....",
        ".....TttttO.....",
        "TTTTtTttttOTTTTt",
        "Tt22tTttttOTt33O",
        "TttttTttttOTtttO",
        "TttttTttttOTtttO",
        "TOOOOTOOOOOTOOOO",
        "QQQQQQQQQQQQQQQQ",
    ], dict(STONE, **GOLD, **{"1": "gold.4", "2": "steel.3", "3": "bronze.3"}),
        "Leaderboard: a three-step stone podium with gold, silver and bronze marks, a gold cup on the top step.")

    add("rift/record", [
        "",
        "...TTTTTTTTTT...",
        "..TQOOOOOOOOQP..",
        "..TQOOOOOOOOQP..",
        "..TQOOVvOOOOQP..",
        "..TQOVvuuOOOQq..",
        "..TQOOuuOOOOQq..",
        "..TQOOOOOOOOQq..",
        "..TQOOOOOOOOdG..",
        "..TQOOOOOOOdDg..",
        "..TQOOOOOOOOdG..",
        "..TQOOOOOOOOQq..",
        "...QQQQQQQQQQr..",
    ], dict(STONE, **VIO, **GOLD, **PARCH),
        "Record: a dark-bound record book, a violet crystal set in the cover and a gold crystal clasp at the edge.")

    add("rift/start", [
        "",
        "......TTTTt.....",
        "....TTtOOOOQ....",
        "...TtOO.V.OOQ...",
        "...TtO.VEv.OQ...",
        "..TtO..VEv..OQ..",
        "..TtO..VEv..OQ..",
        "..TtO.VVEvu.OQ..",
        "..TtO.VEEvu.OQ..",
        "..TtO.VEEvu.OQ..",
        "..TtO..VEv..OQ..",
        "..TtO..VEv..OQ..",
        "..TtTTTTTTTTOQ..",
        "..QQQQQQQQQQQQ..",
    ], dict(STONE, **VIO, E="parch.5"),
        "Start: a stone gate arch with a violet rift tearing open down the middle, white light at its core.")

    for n, metal in ((1, {"M": "gold.5", "N": "gold.4", "m": "gold.3", "n": "gold.2", "D": "gold.1"}),
                     (2, {"M": "ui.3", "N": "steel.3", "m": "steel.2", "n": "steel.1", "D": "steel.0"}),
                     (3, {"M": "gold.4", "N": "bronze.3", "m": "bronze.2", "n": "bronze.1", "D": "bronze.0"})):
        rows, keys = medal(metal, n)
        add(f"rift/rank_{n}", rows, keys,
            f"Rank {n}: a {'gold' if n == 1 else 'silver' if n == 2 else 'bronze'} medal with the place number, in a laurel\n"
            "wreath with a red ribbon.", noline="")

    add("rift/rank", [
        "",
        "",
        "................",
        "..TTTTTTTTTTTt..",
        "..TttttttttttQ..",
        "..TtOOOOOOOOtQ..",
        "..TtOttttttOtQ..",
        "..TtOOOOOOOOtQ..",
        "..TtOttttOOOtQ..",
        "..TtOOOOOOOOtQ..",
        "..TttttttttttQ..",
        "..tQQQQQQQQQQQ..",
    ], STONE,
        "Rank: a plain carved stone plaque with two engraved lines - an unranked entry.")

    add("rift/theme/random", [
        "",
        "....VVVVVV......",
        "...VvvvvvvV.....",
        "..Vvu....uvV....",
        "..vu......vV....",
        "..........vV....",
        ".........vu.....",
        "......VVvu......",
        ".....Vvu........",
        ".....vu.........",
        ".....vu.........",
        "................",
        ".....VV.........",
        ".....vu.........",
    ], VIO,
        "Random theme: a violet rift tear curled into a question mark.")
