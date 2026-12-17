package gg.resona.item.forge;

import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GemRulesTest {

    private final ForgeConfig.Gems cfg = ForgeConfig.defaults().gems();

    @Test
    void combineLadder() {
        for (int rank = 1; rank <= 9; rank++) {
            GemRules.CombineQuote q = GemRules.combine(cfg, rank, 10);
            assertEquals(rank + 1, q.toRank());
            assertEquals(cfg.combineGold().get(rank - 1), q.gold());
            assertEquals(rank >= 8 ? 0.7 : 1.0, q.chance(), 1e-12, "rank " + rank + " → " + (rank + 1));
        }
        assertNull(GemRules.combine(cfg, 10, 10), "top rank cannot be combined");
        assertNull(GemRules.combine(cfg, 4, 4), "a shorter family tops out earlier");
        assertNull(GemRules.combine(cfg, 0, 10));
    }

    @Test
    void batchConsumesThreePerSuccessAndFailLosePerFailure() {
        GemRules.CombineQuote sure = GemRules.combine(cfg, 2, 10);
        GemRules.BatchResult r = GemRules.combineBatch(cfg, sure, 10, 1_000_000, 64, () -> 0.0);
        assertEquals(new GemRules.BatchResult(3, 3, 0, 9, 3 * sure.gold()), r);

        GemRules.CombineQuote risky = GemRules.combine(cfg, 8, 10);
        GemRules.BatchResult fails = GemRules.combineBatch(cfg, risky, 5, 1_000_000, 64, () -> 0.99);
        // 5 → 4 → 3 → 2: three failures, one gem lost each, two gems kept
        assertEquals(new GemRules.BatchResult(3, 0, 3, 3, 3 * risky.gold()), fails);
    }

    @Test
    void batchStopsAtGoldAndAttemptCap() {
        GemRules.CombineQuote q = GemRules.combine(cfg, 1, 10);
        GemRules.BatchResult poor = GemRules.combineBatch(cfg, q, 30, q.gold() * 2 + 1, 64, () -> 0.0);
        assertEquals(2, poor.attempts());
        assertTrue(poor.goldSpent() <= q.gold() * 2 + 1);
        GemRules.BatchResult capped = GemRules.combineBatch(cfg, q, 300, Long.MAX_VALUE / 4, 5, () -> 0.0);
        assertEquals(5, capped.attempts());
        assertEquals(2, GemRules.affordableAttempts(q, 30, q.gold() * 2 + 1, 64));
        assertEquals(0, GemRules.affordableAttempts(q, 2, Long.MAX_VALUE, 64), "fewer than three gems");
    }

    @Test
    void seventyPercentCombineRate() {
        GemRules.CombineQuote q = GemRules.combine(cfg, 9, 10);
        SplittableRandom rng = new SplittableRandom(3);
        int ok = 0, n = 100_000;
        for (int i = 0; i < n; i++) ok += GemRules.combineBatch(cfg, q, 3, q.gold(), 1, rng::nextDouble).successes();
        assertEquals(0.7, ok / (double) n, 0.006);
    }

    @Test
    void removeAndSocketCosts() {
        assertEquals(25, GemRules.removeGold(cfg, 1));
        assertEquals(12800, GemRules.removeGold(cfg, 10));
        assertEquals(12800, GemRules.removeGold(cfg, 99), "clamped to the last rank");
        assertEquals(300, GemRules.socketGold(cfg, 0, 0));
        assertEquals(Math.round(1200 * (1 + 0.02 * 50)), GemRules.socketGold(cfg, 50, 1));
        assertEquals(Math.round(40 * (1 + 0.02 * 100)), GemRules.socketShards(cfg, 100, 2));
        assertTrue(GemRules.socketGold(cfg, 80, 2) > GemRules.socketGold(cfg, 80, 1));
    }
}
