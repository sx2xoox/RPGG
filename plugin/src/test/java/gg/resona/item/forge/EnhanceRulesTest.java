package gg.resona.item.forge;

import gg.resona.item.model.Rarity;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnhanceRulesTest {

    private final ForgeConfig.Enhance cfg = ForgeConfig.defaults().enhance();

    @Test
    void chanceTableFollowsBalance() {
        for (int current = 0; current < 6; current++) assertEquals(1.0, EnhanceRules.baseChance(current), 1e-12, "+" + current);
        double[] expected = {0.9, 0.8, 0.7, 0.6, 0.5, 0.4, 0.3, 0.2, 0.1};
        for (int i = 0; i < expected.length; i++) assertEquals(expected[i], EnhanceRules.baseChance(6 + i), 1e-12);
        assertNull(EnhanceRules.quote(cfg, 50, Rarity.RARE, EnhanceRules.MAX, false, false), "no attempt beyond +15");
        assertNotNull(EnhanceRules.quote(cfg, 50, Rarity.RARE, EnhanceRules.MAX - 1, false, false));
    }

    @Test
    void failuresStartAtPlusSevenAndDropsAtPlusTen() {
        for (int current = 0; current < EnhanceRules.MAX; current++) {
            EnhanceRules.Quote q = EnhanceRules.quote(cfg, 40, Rarity.EPIC, current, false, false);
            assertEquals(q.target() >= 7, q.canFail(), "target +" + q.target());
            assertEquals(q.target() >= 10, q.dropsOnFail(), "target +" + q.target());
        }
    }

    @Test
    void outcomesAndProtection() {
        EnhanceRules.Quote seven = EnhanceRules.quote(cfg, 40, Rarity.RARE, 6, false, true);
        assertFalse(seven.protectionApplies(), "protection is never consumed where nothing can drop");
        assertEquals(new EnhanceRules.Outcome(EnhanceRules.Result.SUCCESS, 7), EnhanceRules.resolve(seven, 0.0));
        assertEquals(new EnhanceRules.Outcome(EnhanceRules.Result.FAIL_KEEP, 6), EnhanceRules.resolve(seven, 0.95));

        EnhanceRules.Quote ten = EnhanceRules.quote(cfg, 40, Rarity.RARE, 9, false, false);
        assertEquals(new EnhanceRules.Outcome(EnhanceRules.Result.FAIL_DROP, 8), EnhanceRules.resolve(ten, 0.99));
        assertEquals(8, ten.failLevel());

        EnhanceRules.Quote tenProtected = EnhanceRules.quote(cfg, 40, Rarity.RARE, 9, false, true);
        assertTrue(tenProtected.protectionApplies());
        assertEquals(new EnhanceRules.Outcome(EnhanceRules.Result.FAIL_PROTECTED, 9), EnhanceRules.resolve(tenProtected, 0.99));
        assertEquals(new EnhanceRules.Outcome(EnhanceRules.Result.SUCCESS, 10), EnhanceRules.resolve(tenProtected, 0.1));

        EnhanceRules.Quote fifteen = EnhanceRules.quote(cfg, 40, Rarity.RARE, 14, false, false);
        assertEquals(13, EnhanceRules.resolve(fifteen, 0.5).level());
    }

    @Test
    void blessingAddsTenPointsOnlyWhereFailurePossible() {
        EnhanceRules.Quote sure = EnhanceRules.quote(cfg, 10, Rarity.COMMON, 3, true, false);
        assertFalse(sure.blessingApplies(), "blessing is not consumed on a 100% attempt");
        assertEquals(1.0, sure.chance(), 1e-12);

        EnhanceRules.Quote blessed = EnhanceRules.quote(cfg, 10, Rarity.COMMON, 12, true, false);
        assertTrue(blessed.blessingApplies());
        assertEquals(0.3 + 0.1, blessed.chance(), 1e-12);
        assertEquals(0.3, blessed.baseChance(), 1e-12);

        EnhanceRules.Quote seven = EnhanceRules.quote(cfg, 10, Rarity.COMMON, 6, true, false);
        assertEquals(1.0, seven.chance(), 1e-12, "capped at 100%");
    }

    @Test
    void protectionIsNotConsumedWhenBlessingMakesTheAttemptSafe() {
        ForgeConfig.Enhance generous = new ForgeConfig.Enhance(25, 0.1, 1.25, 0.15, 4, 0.03, 1.3, 0.5, 7, 0);
        EnhanceRules.Quote q = EnhanceRules.quote(generous, 10, Rarity.COMMON, 6, true, true);
        assertEquals(1.0, q.chance(), 1e-12);
        assertTrue(q.dropsOnFail());
        assertFalse(q.protectionApplies());
    }

    @Test
    void outcomeDistributionMatchesChances() {
        SplittableRandom rng = new SplittableRandom(7);
        int runs = 200_000;
        int success = 0, drop = 0, prot = 0;
        EnhanceRules.Quote plain = EnhanceRules.quote(cfg, 60, Rarity.LEGENDARY, 9, false, false);
        EnhanceRules.Quote guarded = EnhanceRules.quote(cfg, 60, Rarity.LEGENDARY, 9, false, true);
        for (int i = 0; i < runs; i++) {
            EnhanceRules.Outcome a = EnhanceRules.resolve(plain, rng.nextDouble());
            if (a.success()) success++;
            if (a.result() == EnhanceRules.Result.FAIL_DROP) drop++;
            EnhanceRules.Outcome b = EnhanceRules.resolve(guarded, rng.nextDouble());
            assertTrue(b.result() != EnhanceRules.Result.FAIL_DROP, "protected attempts never drop");
            if (b.result() == EnhanceRules.Result.FAIL_PROTECTED) prot++;
        }
        assertEquals(0.6, success / (double) runs, 0.005);
        assertEquals(0.4, drop / (double) runs, 0.005);
        assertEquals(0.4, prot / (double) runs, 0.005);
    }

    @Test
    void costsGrowWithLevelItemLevelAndRarity() {
        assertEquals(28, EnhanceRules.gold(cfg, 1, Rarity.COMMON, 1)); // 25 × 1.1 = 27.5 → 28
        for (int t = 2; t <= EnhanceRules.MAX; t++) {
            assertTrue(EnhanceRules.gold(cfg, 50, Rarity.RARE, t) > EnhanceRules.gold(cfg, 50, Rarity.RARE, t - 1));
            assertTrue(EnhanceRules.shards(cfg, 50, t) >= EnhanceRules.shards(cfg, 50, t - 1));
        }
        assertTrue(EnhanceRules.gold(cfg, 100, Rarity.RARE, 5) > EnhanceRules.gold(cfg, 10, Rarity.RARE, 5));
        assertTrue(EnhanceRules.gold(cfg, 50, Rarity.MYTHIC, 5) > EnhanceRules.gold(cfg, 50, Rarity.COMMON, 5));
        for (int t = 1; t < cfg.shardStart(); t++) assertEquals(0, EnhanceRules.shards(cfg, 80, t));
        assertTrue(EnhanceRules.shards(cfg, 80, cfg.shardStart()) > 0);
        assertEquals(EnhanceRules.shards(cfg, 30, 4) + EnhanceRules.shards(cfg, 30, 5), EnhanceRules.shardsInvested(cfg, 30, 5));
    }

    @Test
    void simulationMatchesExpectations() {
        EnhanceRules.Simulation safe = EnhanceRules.simulate(cfg, 20, Rarity.RARE, 0, 6, false, false, 100, new SplittableRandom(1));
        assertEquals(6, safe.attempts(), 1e-12, "+1..+6 never fail");
        long gold = 0;
        for (int t = 1; t <= 6; t++) gold += EnhanceRules.gold(cfg, 20, Rarity.RARE, t);
        assertEquals(gold, safe.gold(), 1e-9);

        EnhanceRules.Simulation ten = EnhanceRules.simulate(cfg, 20, Rarity.RARE, 9, 10, true, false, 50_000, new SplittableRandom(2));
        assertEquals(1 / 0.6, ten.attempts(), 0.03, "geometric with p = 0.6 when protected");
        assertEquals(ten.attempts(), ten.protections(), 1e-9, "a protection scroll on every protected attempt");
    }
}
