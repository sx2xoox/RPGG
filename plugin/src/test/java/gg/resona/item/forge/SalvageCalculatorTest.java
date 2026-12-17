package gg.resona.item.forge;

import gg.resona.item.model.Rarity;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SalvageCalculatorTest {

    private final ForgeConfig cfg = ForgeConfig.defaults();
    private final Map<Rarity, SalvageRule> rules = new EnumMap<>(Rarity.class);

    SalvageCalculatorTest() {
        rules.put(Rarity.COMMON, new SalvageRule("c", Rarity.COMMON, 1, 0.02, List.of()));
        rules.put(Rarity.RARE, new SalvageRule("r", Rarity.RARE, 4, 0.02, List.of(
                new SalvageRule.Extra("stone_low", 0.5, 1, 1, 1, 50),
                new SalvageRule.Extra("stone_high", 0.25, 1, 3, 51, 150))));
    }

    @Test
    void shardsScaleWithItemLevelAndEnhancement() {
        SalvageRule common = rules.get(Rarity.COMMON);
        assertEquals(1, SalvageCalculator.shards(common, cfg, 1, 0));        // floor(1 × 1.02)
        assertEquals(3, SalvageCalculator.shards(common, cfg, 100, 0));      // floor(1 × 3.0)
        long invested = EnhanceRules.shardsInvested(cfg.enhance(), 100, 10);
        assertEquals(3 + (long) Math.floor(0.3 * invested + 1e-9), SalvageCalculator.shards(common, cfg, 100, 10));
        assertTrue(SalvageCalculator.shards(rules.get(Rarity.RARE), cfg, 50, 0) > SalvageCalculator.shards(common, cfg, 50, 0));
        assertEquals(0, SalvageCalculator.shards(null, cfg, 50, 5), "no rule, no shards");
    }

    @Test
    void previewSumsShardsGemsAndEligibleExtras() {
        List<SalvageCalculator.Input> batch = List.of(
                new SalvageCalculator.Input("a", Rarity.RARE, 40, 0, List.of("gem_ruby_3")),
                new SalvageCalculator.Input("b", Rarity.RARE, 45, 7, List.of("gem_ruby_3", "gem_topaz_1")),
                new SalvageCalculator.Input("c", Rarity.RARE, 90, 0, List.of()),
                new SalvageCalculator.Input("d", Rarity.COMMON, 10, 0, List.of()));
        SalvageCalculator.Preview p = SalvageCalculator.preview(batch, rules::get, cfg);
        long expected = 0;
        for (SalvageCalculator.Input in : batch) expected += SalvageCalculator.shards(rules.get(in.rarity()), cfg, in.itemLevel(), in.enhance());
        assertEquals(expected, p.shards());
        assertEquals(Map.of("gem_ruby_3", 2, "gem_topaz_1", 1), p.gems());
        assertEquals(2, p.extras().size());
        SalvageCalculator.ExtraChance low = p.extras().stream().filter(x -> x.item().equals("stone_low")).findFirst().orElseThrow();
        SalvageCalculator.ExtraChance high = p.extras().stream().filter(x -> x.item().equals("stone_high")).findFirst().orElseThrow();
        assertEquals(2, low.eligible());
        assertEquals(1, high.eligible());
    }

    @Test
    void rollReturnsEveryGemAndRespectsChances() {
        List<SalvageCalculator.Input> one = List.of(new SalvageCalculator.Input("a", Rarity.RARE, 40, 0, List.of("gem_ruby_3")));
        SplittableRandom rng = new SplittableRandom(5);
        int n = 100_000, stones = 0;
        for (int i = 0; i < n; i++) {
            SalvageCalculator.Result r = SalvageCalculator.roll(one, rules::get, cfg, rng);
            assertEquals(1, r.items().get("gem_ruby_3"), "socketed gems always come back");
            assertEquals(SalvageCalculator.shards(rules.get(Rarity.RARE), cfg, 40, 0), r.shards());
            stones += r.items().getOrDefault("stone_low", 0);
            assertEquals(0, r.items().getOrDefault("stone_high", 0), "outside the item-level range");
        }
        assertEquals(0.5, stones / (double) n, 0.006);
    }

    @Test
    void extraAmountsStayInRange() {
        List<SalvageCalculator.Input> one = List.of(new SalvageCalculator.Input("a", Rarity.RARE, 120, 0, List.of()));
        SplittableRandom rng = new SplittableRandom(9);
        boolean sawMax = false;
        for (int i = 0; i < 20_000; i++) {
            int got = SalvageCalculator.roll(one, rules::get, cfg, rng).items().getOrDefault("stone_high", 0);
            assertTrue(got == 0 || (got >= 1 && got <= 3));
            sawMax |= got == 3;
        }
        assertTrue(sawMax);
    }
}
