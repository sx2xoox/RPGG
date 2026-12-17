package gg.resona.profession;

import gg.resona.profession.gather.FishingController;
import gg.resona.profession.gather.FishingController.Catch;
import gg.resona.profession.gather.GatherController;
import gg.resona.profession.model.FishEntry;
import gg.resona.profession.model.FishTableDef;
import gg.resona.profession.model.NodeDef;
import gg.resona.profession.model.PerkEffect;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.Yield;
import gg.resona.profession.progress.Mastery;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RollTest {

    private static final int N = 100_000;

    private static NodeDef node() {
        return Fixtures.node("n", 0.1, true, List.of(
                new Yield(List.of("copper_ore"), 1, 2, 1, false),
                new Yield(List.of("pine_resin"), 1, 1, 0.3, false),
                new Yield(List.of("rough_ruby", "rough_topaz"), 1, 1, 0.05, true)));
    }

    @Test
    void gatherYieldsFollowChances() {
        SplittableRandom rng = new SplittableRandom(1);
        long ore = 0, resin = 0, gems = 0;
        for (int i = 0; i < N; i++) {
            Map<String, Integer> r = GatherController.roll(node(), Mastery.NONE, rng);
            int o = r.getOrDefault("copper_ore", 0);
            assertTrue(o >= 1 && o <= 2);
            ore += o;
            resin += r.getOrDefault("pine_resin", 0);
            gems += r.getOrDefault("rough_ruby", 0) + r.getOrDefault("rough_topaz", 0);
        }
        assertEquals(1.5, ore / (double) N, 0.01);
        assertEquals(0.3, resin / (double) N, 0.006);
        assertEquals(0.05, gems / (double) N, 0.003);
    }

    @Test
    void yieldPerksScaleCommonAndRareSeparately() {
        SplittableRandom rng = new SplittableRandom(2);
        Mastery twice = Fixtures.mastery(Profession.MINING, 100, PerkEffect.YIELD_DOUBLE, 1.0);
        Mastery lucky = Fixtures.mastery(Profession.MINING, 100, PerkEffect.RARE_FIND, 1.0);
        long ore = 0, gems = 0, luckyOre = 0;
        for (int i = 0; i < N; i++) {
            Map<String, Integer> a = GatherController.roll(node(), twice, rng);
            ore += a.getOrDefault("copper_ore", 0);
            Map<String, Integer> b = GatherController.roll(node(), lucky, rng);
            gems += b.getOrDefault("rough_ruby", 0) + b.getOrDefault("rough_topaz", 0);
            luckyOre += b.getOrDefault("copper_ore", 0);
        }
        assertEquals(3.0, ore / (double) N, 0.02, "always doubled");
        assertEquals(0.10, gems / (double) N, 0.004, "rare chance doubled");
        assertEquals(1.5, luckyOre / (double) N, 0.01, "rare find leaves common yields alone");
    }

    private static FishTableDef table() {
        return new FishTableDef("fish_test", "rustwood", 2, 10,
                List.of(new FishEntry("catfish", null, 1, 1, 6, 10, 72), new FishEntry("mandarin_fish", null, 1, 1, 3, 15, 72)),
                List.of(new FishEntry("old_boot", null, 1, 1, 1, 1, 0)),
                List.of(new FishEntry(null, "forge_gems", 1, 1, 1, 1, 0)),
                0.12, 0.02);
    }

    @Test
    void fishingRollRespectsLevelsAndChances() {
        SplittableRandom rng = new SplittableRandom(3);
        Map<Catch.Kind, Integer> kinds = new EnumMap<>(Catch.Kind.class);
        int mandarin = 0;
        for (int i = 0; i < N; i++) {
            Catch c = FishingController.roll(table(), 10, Mastery.NONE, rng);
            kinds.merge(c.kind(), 1, Integer::sum);
            if (c.kind() == Catch.Kind.FISH && c.entry().item().equals("mandarin_fish")) mandarin++;
        }
        assertEquals(0, mandarin, "level 15 fish is out of reach at level 10");
        assertEquals(0.02, kinds.getOrDefault(Catch.Kind.TREASURE, 0) / (double) N, 0.002);
        // junk 12 % reduced by 0.75 % per level: 0.12 * 0.925 of the non-treasure casts
        assertEquals(0.98 * 0.12 * 0.925, kinds.getOrDefault(Catch.Kind.JUNK, 0) / (double) N, 0.004);

        int high = 0;
        for (int i = 0; i < N; i++) {
            Catch c = FishingController.roll(table(), 40, Mastery.NONE, rng);
            if (c.kind() == Catch.Kind.FISH && c.entry().item().equals("mandarin_fish")) high++;
        }
        double fishShare = 0.98 * (1 - 0.12 * 0.7);
        assertEquals(fishShare / 3, high / (double) N, 0.006, "weights 6:3 once both are in reach");
    }

    @Test
    void rareFindRaisesTreasure() {
        SplittableRandom rng = new SplittableRandom(4);
        Mastery m = Fixtures.mastery(Profession.FISHING, 100, PerkEffect.RARE_FIND, 1.0);
        int t = 0;
        for (int i = 0; i < N; i++) if (FishingController.roll(table(), 10, m, rng).kind() == Catch.Kind.TREASURE) t++;
        assertEquals(0.04, t / (double) N, 0.003);
    }

    @Test
    void tableWithoutReachableFishGivesJunkOrNothing() {
        FishTableDef deep = new FishTableDef("t", "z", 5, 48, List.of(new FishEntry("eel", null, 1, 1, 1, 60, 10)),
                List.of(), List.of(), 0, 0);
        SplittableRandom rng = new SplittableRandom(5);
        for (int i = 0; i < 100; i++) assertEquals(Catch.Kind.NOTHING, FishingController.roll(deep, 1, Mastery.NONE, rng).kind());
    }
}
