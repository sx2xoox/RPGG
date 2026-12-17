package gg.resona.item.forge;

import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.roll.ItemBalance;

import java.util.function.DoubleSupplier;

/**
 * Sockets and gem combining. Pure; unit-tested.
 * <ul>
 *   <li>Combine: three gems of rank r (same family) → one of rank r+1 for {@code combineGold[r−1]} gold at
 *       {@code combineChance[r−1]}. A failure spends the gold and destroys {@code failLose} gems; the rest are kept.</li>
 *   <li>Sockets: an item can have at most {@code min(def.max_sockets, 3, rarityCap(rarity))} sockets (never fewer
 *       than it already has). Opening socket n costs one resonant drill plus gold and shards scaled by item level.</li>
 *   <li>Removing a gem costs {@code removeGold[rank−1]}; the gem is returned intact.</li>
 * </ul>
 */
public final class GemRules {
    private GemRules() {
    }

    public static final int COMBINE_INPUT = 3;
    /** Attempts one shift-click may perform. */
    public static final int MAX_BATCH = 64;

    public record CombineQuote(int fromRank, int toRank, long gold, double chance) {
    }

    /** Quote for combining rank {@code rank} gems of a family with {@code familyRanks} ranks; null at the top rank. */
    public static CombineQuote combine(ForgeConfig.Gems c, int rank, int familyRanks) {
        if (rank < 1 || rank >= familyRanks || rank > c.combineGold().size()) return null;
        return new CombineQuote(rank, rank + 1, c.combineGold().get(rank - 1), c.combineChance().get(rank - 1));
    }

    /**
     * Result of a combine batch.
     *
     * @param gemsConsumed gems of the source rank removed (successes × 3 + failures × failLose)
     */
    public record BatchResult(int attempts, int successes, int failures, int gemsConsumed, long goldSpent) {
    }

    /** How many attempts can be paid for with {@code gems} source gems and {@code gold}, capped at {@code max}. */
    public static int affordableAttempts(CombineQuote q, int gems, long gold, int max) {
        if (q == null || gems < COMBINE_INPUT) return 0;
        long byGold = q.gold() <= 0 ? Long.MAX_VALUE : gold / q.gold();
        return (int) Math.max(0, Math.min(max, Math.min(byGold, Integer.MAX_VALUE)));
    }

    /**
     * Runs up to {@code maxAttempts} attempts while at least three gems and the gold for one attempt remain.
     * {@code roll} supplies uniform values in [0, 1).
     */
    public static BatchResult combineBatch(ForgeConfig.Gems c, CombineQuote q, int gems, long gold, int maxAttempts,
                                           DoubleSupplier roll) {
        int attempts = 0, ok = 0, fail = 0, used = 0;
        long spent = 0;
        int left = gems;
        long purse = gold;
        while (attempts < maxAttempts && left >= COMBINE_INPUT && purse >= q.gold()) {
            attempts++;
            purse -= q.gold();
            spent += q.gold();
            if (roll.getAsDouble() < q.chance()) {
                ok++;
                left -= COMBINE_INPUT;
                used += COMBINE_INPUT;
            } else {
                fail++;
                int lose = Math.min(c.failLose(), COMBINE_INPUT);
                left -= lose;
                used += lose;
            }
        }
        return new BatchResult(attempts, ok, fail, used, spent);
    }

    public static long removeGold(ForgeConfig.Gems c, int rank) {
        int i = Math.clamp(rank, 1, c.removeGold().size()) - 1;
        return c.removeGold().get(i);
    }

    /** Socket limit of an instance (never below the sockets it already has). */
    public static int socketCap(ForgeConfig.Gems c, ItemDef def, Rarity rarity, int current) {
        int cap = Math.min(Math.min(def.maxSockets(), ItemBalance.MAX_SOCKETS), c.rarityCap(rarity));
        return Math.max(cap, current);
    }

    public static boolean canOpenSocket(ForgeConfig.Gems c, ItemDef def, Rarity rarity, int current) {
        return current < ItemBalance.MAX_SOCKETS && current < socketCap(c, def, rarity, current);
    }

    /** Gold to open socket number {@code index} (0-based: the new socket). */
    public static long socketGold(ForgeConfig.Gems c, int itemLevel, int index) {
        int i = Math.clamp(index, 0, c.socketGold().size() - 1);
        return Math.round(c.socketGold().get(i) * (1 + c.socketIlvlScale() * itemLevel));
    }

    public static long socketShards(ForgeConfig.Gems c, int itemLevel, int index) {
        int i = Math.clamp(index, 0, c.socketShards().size() - 1);
        return Math.round(c.socketShards().get(i) * (1 + c.socketIlvlScale() * itemLevel));
    }
}
