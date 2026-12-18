package gg.resona.dungeon;

import gg.resona.core.balance.Balance;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.dungeon.content.ModifierDef;
import gg.resona.dungeon.content.ModifierEffect;
import gg.resona.dungeon.layout.RoomType;
import gg.resona.dungeon.logic.KeystoneRules;
import gg.resona.dungeon.logic.ModifierPicker;
import gg.resona.dungeon.logic.RiftScaling;
import gg.resona.dungeon.logic.RiftSeason;
import gg.resona.dungeon.logic.SlotAllocator;
import gg.resona.dungeon.logic.WavePlanner;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogicTest {

    // ------------------------------------------------------------------ scaling

    @Test
    void tierScalingCompounds() {
        assertEquals(1.0, RiftScaling.health(1, 1, 0.35, 1), 1e-9);
        assertEquals(Balance.riftTierMultiplier(10), RiftScaling.health(10, 1, 0.35, 1), 1e-9);
        assertEquals(Math.pow(1.08, 9), RiftScaling.damage(10, 1), 1e-9);
        assertEquals(1.0 + 0.35 * 4, RiftScaling.health(1, 5, 0.35, 1), 1e-9);
        // party size is clamped to 1..5
        assertEquals(RiftScaling.health(3, 5, 0.35, 1), RiftScaling.health(3, 9, 0.35, 1), 1e-9);
        assertEquals(RiftScaling.health(4, 3, 0.35, 0.9) * (1 + 0.5 * 2), RiftScaling.bossHealth(4, 3, 0.35, 0.5, 0.9), 1e-9);
        for (int t = 1; t < 50; t++) assertTrue(RiftScaling.health(t + 1, 2, 0.3, 1) > RiftScaling.health(t, 2, 0.3, 1));
    }

    @Test
    void rewardItemLevels() {
        assertEquals(30, RiftScaling.rewardItemLevel(30, 1, 10, 150));
        assertEquals(33, RiftScaling.rewardItemLevel(30, 10, 10, 150));
        assertEquals(35, RiftScaling.rewardItemLevel(30, 60, 10, 150), "tier bonus caps at +5");
        assertEquals(100, RiftScaling.rewardItemLevel(98, 30, 10, 150), "never above 100 below the cap");
        assertEquals(100, RiftScaling.rewardItemLevel(100, 10, 10, 150), "threshold itself is not ascended");
        assertEquals(102, RiftScaling.rewardItemLevel(100, 11, 10, 150));
        assertEquals(150, RiftScaling.rewardItemLevel(100, 200, 10, 150));
    }

    @Test
    void lootRarityRisesWithTier() {
        assertEquals(0, RiftScaling.itemFindBonus(1), 1e-9);
        assertEquals(0.27, RiftScaling.itemFindBonus(10), 1e-9);
        assertEquals(0.75, RiftScaling.itemFindBonus(500), 1e-9, "capped");
        for (int t = 1; t < 26; t++) assertTrue(RiftScaling.itemFindBonus(t + 1) > RiftScaling.itemFindBonus(t));
    }

    @Test
    void currenciesAndTime() {
        assertEquals(20, RiftScaling.crystals(1, 20, 4, true));
        assertEquals(56, RiftScaling.crystals(10, 20, 4, true));
        assertEquals(28, RiftScaling.crystals(10, 20, 4, false));
        assertEquals(1, RiftScaling.crystals(1, 1, 0, false));
        assertEquals(0, RiftScaling.shards(1, 1, 0, false));
        assertEquals(60, RiftScaling.timeLimitSeconds(10, 1, 2));
        assertEquals(540 + 70 * 8, RiftScaling.timeLimitSeconds(540, 70, 8));
        assertEquals(0.5, RiftScaling.remaining(500, 1000), 1e-9);
        assertEquals(0, RiftScaling.remaining(1500, 1000), 1e-9);
        assertEquals(1, RiftScaling.mobLevel(-3));
        assertEquals(Balance.MAX_LEVEL, RiftScaling.mobLevel(500));
    }

    // ------------------------------------------------------------------ keystones

    @Test
    void keystoneSelection() {
        assertTrue(KeystoneRules.selectable(1, 1, 200));
        assertFalse(KeystoneRules.selectable(2, 1, 200));
        assertTrue(KeystoneRules.selectable(7, 7, 200));
        assertFalse(KeystoneRules.selectable(0, 7, 200));
        assertFalse(KeystoneRules.selectable(201, 500, 200), "cap applies");
        assertTrue(KeystoneRules.selectable(1, 0, 200), "a broken keystone still opens tier 1");
    }

    @Test
    void keystoneUpgradeByMargin() {
        assertEquals(3, KeystoneRules.upgrade(0.4));
        assertEquals(2, KeystoneRules.upgrade(0.39));
        assertEquals(2, KeystoneRules.upgrade(0.2));
        assertEquals(1, KeystoneRules.upgrade(0.19));
        assertEquals(1, KeystoneRules.upgrade(0));
        assertEquals(8, KeystoneRules.afterTimed(5, 5, 3, 200));
        assertEquals(12, KeystoneRules.afterTimed(12, 5, 3, 200), "never lowers a higher keystone");
        assertEquals(4, KeystoneRules.afterTimed(1, 3, 1, 200), "a carried member climbs to the run tier + upgrade");
        assertEquals(200, KeystoneRules.afterTimed(199, 199, 3, 200));
    }

    @Test
    void overtimeDepletesOnlyTheOpenerAtTheirKey() {
        assertEquals(4, KeystoneRules.afterOvertime(5, 5, true));
        assertEquals(5, KeystoneRules.afterOvertime(5, 3, true), "lower runs cost nothing");
        assertEquals(5, KeystoneRules.afterOvertime(5, 5, false));
        assertEquals(1, KeystoneRules.afterOvertime(1, 1, true), "never below 1");
    }

    // ------------------------------------------------------------------ slots

    @Test
    void slotAllocationAndRecycling() {
        SlotAllocator s = new SlotAllocator(3);
        assertEquals(OptionalInt.of(0), s.acquire());
        assertEquals(OptionalInt.of(1), s.acquire());
        assertEquals(OptionalInt.of(2), s.acquire());
        assertTrue(s.acquire().isEmpty());
        s.startCleaning(1);
        assertEquals(SlotAllocator.State.CLEANING, s.state(1));
        assertTrue(s.acquire().isEmpty(), "cleaning slots are not reused");
        s.release(1);
        assertEquals(OptionalInt.of(1), s.acquire(), "lowest free first");
        s.release(0); // nothing built: ACTIVE -> FREE
        assertEquals(SlotAllocator.State.FREE, s.state(0));
        assertThrows(IllegalStateException.class, () -> s.release(0));
        assertThrows(IllegalStateException.class, () -> s.startCleaning(0));
        assertEquals(2, s.count(SlotAllocator.State.ACTIVE));
        assertThrows(IllegalArgumentException.class, () -> new SlotAllocator(0));
    }

    @Test
    void slotOriginsAreDistinctAndSpaced() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 64; i++) {
            int[] o = SlotAllocator.origin(i, 1024, 8);
            assertTrue(seen.add(o[0] + "," + o[1]));
            assertEquals(0, o[0] % 1024);
            assertEquals(0, o[1] % 1024);
            assertTrue(o[0] >= 1024 && o[1] >= 1024);
        }
        assertEquals(1024 * 2, SlotAllocator.origin(1, 1024, 8)[0]);
        assertEquals(1024 * 2, SlotAllocator.origin(8, 1024, 8)[1]);
    }

    // ------------------------------------------------------------------ season

    @Test
    void weeklySeasons() {
        ZoneId kst = ZoneId.of("Asia/Seoul");
        LocalTime six = LocalTime.of(6, 0);
        long first = ZonedDateTime.of(2026, 1, 5, 6, 0, 0, 0, kst).toInstant().toEpochMilli(); // first Monday
        assertEquals(0, RiftSeason.at(first - 1, kst, DayOfWeek.MONDAY, six).index());
        RiftSeason s1 = RiftSeason.at(first, kst, DayOfWeek.MONDAY, six);
        assertEquals(1, s1.index());
        assertEquals(first, s1.startMillis());
        assertEquals(first + 7L * 24 * 3600 * 1000, s1.endMillis());
        assertEquals(1, RiftSeason.at(s1.endMillis() - 1, kst, DayOfWeek.MONDAY, six).index());
        assertEquals(2, RiftSeason.at(s1.endMillis(), kst, DayOfWeek.MONDAY, six).index());
        long later = ZonedDateTime.of(2026, 12, 17, 12, 0, 0, 0, kst).toInstant().toEpochMilli();
        RiftSeason s = RiftSeason.at(later, kst, DayOfWeek.MONDAY, six);
        assertTrue(s.startMillis() <= later && later < s.endMillis());
        assertEquals(s.endMillis() - later, s.remainingMillis(later));
    }

    // ------------------------------------------------------------------ modifiers

    private static ModifierDef mod(String id, int weight, String... excludes) {
        return new ModifierDef(id, id, "warning", "gui/rift/modifier/" + id, "paper", List.of("x"), weight, List.of(excludes),
                List.of(new ModifierEffect.MobHealth(1.1)));
    }

    @Test
    void modifierRotation() {
        Map<String, ModifierDef> defs = new LinkedHashMap<>();
        for (ModifierDef d : List.of(mod("a", 1), mod("b", 1, "c"), mod("c", 1), mod("d", 1), mod("e", 0))) defs.put(d.id(), d);
        Set<String> seenAll = new HashSet<>();
        for (int season = 1; season < 200; season++) {
            List<String> p = ModifierPicker.pick(defs, season, 7919, 2, List.of());
            assertEquals(2, p.size());
            assertEquals(p, ModifierPicker.pick(defs, season, 7919, 2, List.of()), "deterministic");
            assertFalse(p.get(0).equals(p.get(1)));
            assertFalse(p.contains("b") && p.contains("c"), "exclusions apply both ways");
            assertFalse(p.contains("e"), "weight 0 only by force");
            seenAll.addAll(p);
        }
        assertEquals(Set.of("a", "b", "c", "d"), seenAll);
        assertEquals("e", ModifierPicker.pick(defs, 3, 7919, 2, List.of("e")).getFirst());
        assertFalse(ModifierPicker.pick(defs, 3, 7919, 2, List.of("b", "c")).contains("c"));
        assertEquals(3, ModifierPicker.pick(defs, 3, 7919, 9, List.of()).size(), "a, d and one of b/c: the compatible pool");
    }

    // ------------------------------------------------------------------ waves

    @Test
    void wavesScaleWithPartyAndAlwaysHaveAnElite() {
        List<String> normals = List.of("n1", "n2", "n3", "n4");
        List<String> elites = List.of("e1");
        WavePlanner.Tuning t = WavePlanner.Tuning.defaults();
        for (RoomType type : List.of(RoomType.COMBAT, RoomType.CORRIDOR, RoomType.ELITE)) {
            for (int n = 1; n <= 5; n++) {
                List<WavePlanner.Wave> waves = WavePlanner.plan(type, n, 1, normals, elites, new SplittableRandom(n), t);
                assertFalse(waves.isEmpty());
                long elitesIn = waves.stream().flatMap(w -> w.mobs().stream()).filter(e -> e.rank() != MobRank.NORMAL).count();
                assertTrue(elitesIn >= 1, type + " has an elite");
                for (WavePlanner.Wave w : waves) {
                    assertTrue(w.mobs().size() <= t.maxPerWave() + 2);
                    Set<String> kinds = new HashSet<>();
                    for (WavePlanner.SpawnEntry e : w.mobs()) if (e.rank() == MobRank.NORMAL) kinds.add(e.mobId());
                    assertTrue(kinds.size() >= 1 && kinds.size() <= 3, "a wave mixes up to three kinds");
                }
            }
        }
        int solo = WavePlanner.plan(RoomType.COMBAT, 1, 1, normals, elites, new SplittableRandom(1), t).stream().mapToInt(WavePlanner.Wave::points).sum();
        int five = WavePlanner.plan(RoomType.COMBAT, 5, 1, normals, elites, new SplittableRandom(1), t).stream().mapToInt(WavePlanner.Wave::points).sum();
        assertTrue(five > solo);
        assertEquals(t.waves() + 1, WavePlanner.plan(RoomType.COMBAT, 1, t.extraWaveTier(), normals, elites, new SplittableRandom(1), t).size());
        assertEquals(MobRank.CHAMPION, WavePlanner.plan(RoomType.ELITE, 1, t.championTier(), normals, elites, new SplittableRandom(1), t)
                .getFirst().mobs().getFirst().rank());
        for (RoomType quiet : List.of(RoomType.START, RoomType.TREASURE, RoomType.PUZZLE, RoomType.BOSS)) {
            assertTrue(WavePlanner.plan(quiet, 3, 5, normals, elites, new SplittableRandom(1), t).isEmpty());
        }
        assertEquals(WavePlanner.plan(RoomType.COMBAT, 3, 4, normals, elites, new SplittableRandom(9), t),
                WavePlanner.plan(RoomType.COMBAT, 3, 4, normals, elites, new SplittableRandom(9), t));
    }

    // ------------------------------------------------------------------ leaderboard identity

    @Test
    void partyGroupKeyIgnoresOrderAndFallsBackToNames() {
        var a = new gg.resona.dungeon.data.LeaderboardRepo.Member(42, "acc", "Mira", "cantor");
        var b = new gg.resona.dungeon.data.LeaderboardRepo.Member(7, "acc2", "Bran", "vanguard");
        String ids = gg.resona.dungeon.data.LeaderboardRepo.memberIds(List.of(a, b));
        assertEquals("7,42", ids);
        assertEquals(ids, gg.resona.dungeon.data.LeaderboardRepo.memberIds(List.of(b, a)));
        String k1 = gg.resona.dungeon.data.LeaderboardRepo.groupKey(ids, "Mira, Bran");
        String k2 = gg.resona.dungeon.data.LeaderboardRepo.groupKey("42,7", "Bran, Mira");
        assertEquals(k1, k2, "same characters, any order");
        // rows written before character ids were stored group by names
        assertEquals(gg.resona.dungeon.data.LeaderboardRepo.groupKey("", "Mira, Bran"),
                gg.resona.dungeon.data.LeaderboardRepo.groupKey(null, "Bran, Mira"));
        assertFalse(gg.resona.dungeon.data.LeaderboardRepo.groupKey("", "Mira, Bran").equals(k1));
        assertFalse(gg.resona.dungeon.data.LeaderboardRepo.groupKey("7,43", null).equals(k1));
    }
}
