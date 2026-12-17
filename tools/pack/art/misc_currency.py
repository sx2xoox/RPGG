"""Ground currency piles: currency/<gold|shard|bounty_token|rift_crystal>_<small|medium|large>.

GroundDrops picks the size by amount (< 50 small, < 1000 medium, else large); the forge menus show the
_large piles as cost icons. Piles are composed from hand-drawn unit stamps (a lying coin, a standing coin,
a crystal shard, a medal) placed back to front; each front stamp gets an ink.1 separation line where it
overlaps the ones behind it, so every coin / crystal reads as its own object at 1x. Motifs match the inline
icons (icon.currency.*): gold coin, cyan hexagonal resonance shard, gold shield medal with a ruby, violet rift
crystal cluster growing from dark rock.
"""
from __future__ import annotations


def comp(stamps):
    g = [["."] * 16 for _ in range(16)]
    for st, x, y in stamps:
        pts = {(x + i, y + j) for j, r in enumerate(st) for i, c in enumerate(r) if c != "."}
        for px, py in pts:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                qx, qy = px + dx, py + dy
                if (qx, qy) not in pts and 0 <= qx < 16 and 0 <= qy < 16 and g[qy][qx] != ".":
                    g[qy][qx] = "o"
        for j, r in enumerate(st):
            for i, c in enumerate(r):
                if c != "." and 0 <= y + j < 16 and 0 <= x + i < 16:
                    g[y + j][x + i] = c
    return ["".join(r) for r in g]


# gold: lying coin (lit / shaded variant) and a standing coin with an engraved ring
COIN_A = [".1222.", "122223", "555556"]
COIN_B = [".2223.", "223334", "555566"]
COIN_UP = [".1223.", "125553", "152235", "153345", "134456", ".5666."]
K_GOLD = {"1": "gold.5", "2": "gold.4", "3": "gold.3", "4": "gold.2", "5": "gold.1", "6": "gold.0"}

# shard: upright hexagonal crystal, a shaded upright one, and two leaning ones
SH_UP = [".w1.", "w112", "w123", "1123", "1223", "1233", ".23."]
SH_UPB = [".1..", "112.", "1223", "1233", "1233", ".33."]
SH_LR = ["...w1", "..w12", ".w123", "1123.", "123..", "23..."]
SH_LL = ["12...", "1w2..", "1122.", ".1233", "..233", "...3."]
K_SHARD = {"w": "cyan.5", "1": "cyan.4", "2": "cyan.3", "3": "cyan.2"}

# rift crystal: tall point, short point, leaning points, dark rock bases
RC_TALL = ["..w..", ".w12.", ".w12.", ".112.", ".122.", ".123.", ".123.", "1223."]
RC_SHORT = ["..1..", ".113.", ".123.", ".123.", "1233."]
RC_LL = ["w....", ".w1..", ".112.", "..123", "..123"]
RC_LR = ["....1", "...13", "..123", ".1233", ".123."]
ROCK = ["..rrrsss..", ".rrssssst.", "rrsssssttt"]
K_RIFT = {"w": "vio.5", "1": "vio.4", "2": "vio.3", "3": "vio.2", "r": "ink.4", "s": "ink.3", "t": "ink.2"}

# bounty token: gold shield medal with a ruby boss (lit and shaded variants)
TOK = ["1222223", "1233332", "123rq32", "123qp32", "1233322", ".12322.", "..122..", "...2..."]
TOK_B = ["2333334", "2344443", "234qp43", "234pp43", "2344433", ".23433.", "..233..", "...3..."]
K_TOK = {"1": "gold.5", "2": "gold.4", "3": "gold.3", "4": "gold.2", "r": "hp.3", "q": "hp.2", "p": "hp.1"}

PILES = {
    "gold": (K_GOLD, {
        "small": ([(COIN_A, 2, 11), (COIN_B, 7, 12), (COIN_UP, 8, 6)], "two coins lying and one on its edge"),
        "medium": ([(COIN_B, 4, 5), (COIN_A, 4, 7), (COIN_B, 4, 9), (COIN_A, 1, 11), (COIN_B, 10, 11),
                    (COIN_A, 5, 12), (COIN_UP, 10, 5)], "a short coin stack, a coin on edge, a few spilled"),
        "large": ([(COIN_A, 5, 2), (COIN_B, 3, 4), (COIN_A, 8, 4), (COIN_B, 1, 6), (COIN_A, 6, 6),
                   (COIN_B, 10, 6), (COIN_A, 3, 8), (COIN_B, 8, 8), (COIN_B, 0, 10), (COIN_A, 5, 10),
                   (COIN_B, 10, 10), (COIN_A, 2, 12), (COIN_B, 7, 12), (COIN_A, 11, 13), (COIN_B, 0, 13),
                   (COIN_UP, 6, 7)], "a heaped mound of coins, one standing at the front"),
    }),
    "shard": (K_SHARD, {
        "small": ([(SH_LL, 4, 8), (SH_UP, 7, 4)], "two resonance shards"),
        "medium": ([(SH_LL, 2, 7), (SH_LR, 9, 6), (SH_UP, 6, 3), (SH_UPB, 4, 10)], "a fan of four shards"),
        "large": ([(SH_LL, 1, 6), (SH_LR, 10, 4), (SH_UP, 6, 1), (SH_UPB, 3, 9), (SH_LR, 8, 9),
                   (SH_UP, 9, 7), (SH_LL, 5, 10)], "a heap of seven shards"),
    }),
    "bounty_token": (K_TOK, {
        "small": ([(TOK, 4, 4)], "one gold shield medal"),
        "medium": ([(TOK_B, 2, 4), (TOK, 7, 6)], "two medals overlapping"),
        "large": ([(TOK_B, 1, 2), (TOK_B, 8, 1), (TOK_B, 0, 8), (TOK, 4, 6)], "four medals heaped"),
    }),
    "rift_crystal": (K_RIFT, {
        "small": ([(RC_SHORT, 8, 7), (RC_TALL, 5, 4), (ROCK, 3, 11)], "a crystal pair on a rock"),
        "medium": ([(RC_LL, 2, 6), (RC_LR, 9, 6), (RC_TALL, 6, 3), (ROCK, 3, 11)], "a three-point cluster"),
        "large": ([(RC_LL, 1, 5), (RC_LR, 10, 4), (RC_TALL, 5, 1), (RC_SHORT, 9, 6), (RC_TALL, 7, 4),
                   (ROCK, 1, 11), (ROCK, 6, 12)], "a dense cluster on two rocks"),
    }),
}

NAMES = {"gold": "Gold", "shard": "Resonance shards", "bounty_token": "Bounty tokens", "rift_crystal": "Rift crystals"}


def icons(Icon):
    out = []
    for cur, (keys, sizes) in PILES.items():
        for size, (stamps, desc) in sizes.items():
            rows = comp(stamps)
            out.append(Icon(f"currency/{cur}_{size}", rows, keys, f"{NAMES[cur]} ({size} pile): {desc}."))
    return out
