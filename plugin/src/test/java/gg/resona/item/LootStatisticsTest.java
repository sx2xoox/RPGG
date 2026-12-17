package gg.resona.item;

import gg.resona.item.loot.LootCondition;
import gg.resona.item.loot.LootContext;
import gg.resona.item.loot.LootEntry;
import gg.resona.item.loot.LootOutcome;
import gg.resona.item.loot.LootPool;
import gg.resona.item.loot.LootRoller;
import gg.resona.item.loot.LootTable;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.roll.ItemBalance;
import gg.resona.item.roll.RarityRoller;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LootStatisticsTest {

    private final BundledContent c = BundledContent.get();
    private final LootRoller roller = new LootRoller(c.tables::get);

    @Test
    void normalMobGearRateMatchesTable() {
        SplittableRandom rng = new SplittableRandom(42);
        int runs = 40_000, gear = 0, goldDrops = 0;
        long gold = 0;
        for (int i = 0; i < runs; i++) {
            for (LootOutcome o : roller.roll("zone_fields_normal", new LootContext(6, 0, "vanguard", rng))) {
                if (o instanceof LootOutcome.GearOutcome) gear++;
                if (o instanceof LootOutcome.CurrencyOutcome co) {
                    goldDrops++;
                    gold += co.amount();
                }
            }
        }
        double rate = (double) gear / runs;
        assertTrue(Math.abs(rate - 0.08) < 0.006, "gear rate " + rate);
        assertTrue(Math.abs((double) goldDrops / runs - 0.65) < 0.01, "gold rate");
        double avg = (double) gold / goldDrops;
        assertTrue(avg > 3.5 && avg < 8, "avg gold " + avg);
    }

    @Test
    void bossAlwaysDropsGearAtOrAboveRare() {
        SplittableRandom rng = new SplittableRandom(4);
        for (int i = 0; i < 3000; i++) {
            List<LootOutcome> out = roller.roll("zone_tundra_boss", new LootContext(52, 0, "seeker", rng));
            long gear = out.stream().filter(o -> o instanceof LootOutcome.GearOutcome).count();
            assertTrue(gear >= 2, "boss gear " + gear);
            out.stream().filter(o -> o instanceof LootOutcome.GearOutcome).map(o -> (LootOutcome.GearOutcome) o)
                    .forEach(g -> {
                        assertTrue(g.minRarity() != null && g.minRarity().atLeast(Rarity.RARE));
                        assertEquals(54, g.itemLevel());
                    });
        }
    }

    @Test
    void levelGatedEntriesRespectConditions() {
        SplittableRandom rng = new SplittableRandom(8);
        for (int i = 0; i < 2000; i++) {
            assertTrue(roller.roll("legendary_named", new LootContext(10, 0, null, rng)).isEmpty());
            for (LootOutcome o : roller.roll("legendary_named", new LootContext(30, 0, null, rng))) {
                ItemDef d = c.items.get(((LootOutcome.ItemOutcome) o).itemId());
                assertTrue(d.itemLevelMin() <= 30, d.id());
            }
            for (LootOutcome o : roller.roll("shared_potions", new LootContext(45, 0, null, rng))) {
                ItemDef d = c.items.get(((LootOutcome.ItemOutcome) o).itemId());
                assertEquals(40, d.baseRequiredLevel(), d.id());
            }
        }
    }

    @Test
    void nestedTablesAndCyclesAreBounded() {
        LootPool loop = new LootPool(1, 1, 1, LootCondition.NONE, List.of(
                new LootEntry.TableEntry("a", 1, LootCondition.NONE)));
        LootPool gold = new LootPool(1, 1, 1, LootCondition.NONE, List.of(
                new LootEntry.CurrencyEntry(gg.resona.core.economy.Currency.GOLD, 1, 1, 0, 1, LootCondition.NONE)));
        Map<String, LootTable> t = Map.of("a", new LootTable("a", List.of(loop, gold)));
        List<LootOutcome> out = new LootRoller(t::get).roll("a", new LootContext(1, 0, null, new SplittableRandom(1)));
        assertEquals(LootRoller.MAX_DEPTH, out.size());
    }

    @Test
    void itemFindRaisesRareOddsButIsCapped() {
        double base = rareShare(0), more = rareShare(1.0), capped = rareShare(2.5), over = rareShare(50);
        assertTrue(more > base * 1.6, more + " vs " + base);
        assertEquals(capped, over, 0.0001);
        double[] w0 = ItemBalance.rarityWeights(0, 0, 50);
        assertEquals(0, w0[Rarity.MYTHIC.ordinal()]);
        assertTrue(ItemBalance.rarityWeights(0, 0, 60)[Rarity.MYTHIC.ordinal()] > 0);
    }

    private static double rareShare(double find) {
        double[] w = ItemBalance.rarityWeights(0, find, 80);
        double tot = 0, rare = 0;
        for (int i = 0; i < w.length; i++) {
            tot += w[i];
            if (i >= Rarity.RARE.ordinal()) rare += w[i];
        }
        return rare / tot;
    }

    @Test
    void rarityRollerDistribution() {
        SplittableRandom rng = new SplittableRandom(99);
        int[] n = new int[Rarity.VALUES.length];
        int runs = 200_000;
        for (int i = 0; i < runs; i++) n[RarityRoller.roll(0, 0, null, null, 80, rng).ordinal()]++;
        assertTrue(Math.abs(n[0] / (double) runs - 0.60) < 0.01);
        assertTrue(Math.abs(n[2] / (double) runs - 0.09) < 0.005);
        assertTrue(n[5] > 0 && n[5] < n[4]);
        for (int i = 0; i < 5000; i++) {
            assertTrue(RarityRoller.roll(0, 0, Rarity.EPIC, null, 80, rng).atLeast(Rarity.EPIC));
        }
    }
}
